package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentBlocklist;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.scoped.GroupScopedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.features.management.IndicatorDatabaseHandler;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Internal spatial-write protocol. Prepare runs inside the existing grant, layer and private-result lock
 * transaction. Complete runs only AFTER its physical completion and boundary callbacks.
 * Ordinary geometry routes stay closed until their separate integration. */
@Component
public class PrivateResultSpatialMaintenance {
    private final PrivateResultAccess access;
    private final PrivateResultTransactions transitions;
    private final SpatialAccessLocks locks;
    private final IndicatorSpatialUnitsRepository joins;
    private final SpatialUnitsMetadataRepository units;
    private final SpatialAccessGrantRepository grants;
    private final JdbcTemplate db;
    private final TransactionTemplate transaction;

    public PrivateResultSpatialMaintenance(PrivateResultAccess access,PrivateResultTransactions transitions,SpatialAccessLocks locks,
            IndicatorSpatialUnitsRepository joins,SpatialUnitsMetadataRepository units,SpatialAccessGrantRepository grants,
            DataSource dataSource,PlatformTransactionManager manager) {
        this.access=access;this.transitions=transitions;this.locks=locks;this.joins=joins;this.units=units;this.grants=grants;db=new JdbcTemplate(dataSource);
        transaction=new TransactionTemplate(manager);transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    private record Binding(PrivateResultTransactions.MaintenanceTarget target,String view,String values,long valueOid,String fingerprint,String manifestDigest,String geometry){}
    private record GrantBinding(String spatial,String group,String reference,String feature,Set<String> georesources){}
    /** The before-image proof is intentionally ephemeral. Restart retains the durable
     * closed guard; it cannot manufacture this proof from already changed data. */
    public static final class Ticket {
        private final UUID id=UUID.randomUUID();
        private final String spatial;
        private final List<Binding> bindings;
        private final Map<UUID,GrantBinding> references;
        private volatile boolean spatialCommitted;
        private boolean leaseIntact;
        private TransactionSynchronization preparation;
        private de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater.Registration boundary;
        private Ticket(String spatial,List<Binding> bindings,Map<UUID,GrantBinding> references){this.spatial=spatial;this.bindings=List.copyOf(bindings);this.references=Map.copyOf(references);}
        public UUID id(){return id;}
        public List<PrivateResultTransactions.MaintenanceTarget> targets(){return bindings.stream().map(Binding::target).toList();}
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void rejectUnrecoverableChange(String spatial,AuthInfoProvider actor) {
        access.requireWriteLock();
        if(!access.maintenanceSelection(spatial,actor).targets().isEmpty())throw PrivateResultWire.error(409);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public Ticket prepare(String spatial,AuthInfoProvider actor) {
        locks.acquireGlobal();if(locks.lockTargetRow(spatial)==null)throw PrivateResultWire.error(409);
        try(var lease=access.writeLock()) {
            var selection=access.maintenanceSelection(spatial,actor);
            var bindings=new ArrayList<Binding>();
            for(var target:selection.targets())bindings.add(capture(target));
            var references=new HashMap<UUID,GrantBinding>();
            for(UUID id:selection.referenceGrants())references.put(id,grantBinding(grants.findById(id).orElseThrow(()->PrivateResultWire.error(409)),false));
            var ticket=new Ticket(spatial,bindings,references);
            lease.verify();transitions.prepareMaintenance(ticket.targets(),ticket.id);
            ticket.preparation=new TransactionSynchronization(){
                @Override public int getOrder(){return PrivateResultAccess.COMPLETION_RELEASE_ORDER-1;}
                @Override public void afterCompletion(int status){try{access.requireWriteLock();ticket.leaseIntact=true;}catch(Exception ignored){ticket.leaseIntact=false;}}
            };
            TransactionSynchronizationManager.registerSynchronization(ticket.preparation);
            // A method return is not a commit. Rollback or caller death leaves the
            // durable ticket closed and never satisfies completion's success gate.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                @Override public int getOrder(){return PrivateResultAccess.COMPLETION_RELEASE_ORDER+2;}
                @Override public void afterCompletion(int status){ticket.spatialCommitted=status==STATUS_COMMITTED&&ticket.leaseIntact;}
            });
            return ticket;
        }
    }

    /** No ambient transaction may still own the old layer or lease. This explicit
     * precondition also rejects accidental calls from beforeCommit or a suspended scope. */
    public void complete(Ticket ticket,AuthInfoProvider actor) {
        if(ticket.boundary!=null)throw PrivateResultWire.error(409);
        completeVerified(ticket,actor,()->{});
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void bindBoundary(Ticket ticket,de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater.Registration boundary) {
        if(ticket.boundary!=null||ticket.preparation==null||!TransactionSynchronizationManager.getSynchronizations().contains(ticket.preparation))throw PrivateResultWire.error(409);
        boundary.requireRegisteredCurrent(ticket.spatial);
        ticket.boundary=boundary;
    }

    /** The write protocol requires an observed callback. It is verified under the same newly acquired grant and private-result locks. */
    public void completeAfterBoundary(Ticket ticket,AuthInfoProvider actor,de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater.Registration boundary) {
        Objects.requireNonNull(boundary);
        if(ticket.boundary!=boundary)throw PrivateResultWire.error(409);
        completeVerified(ticket,actor,()->boundary.requireSuccessfulCurrent(ticket.spatial));
    }

    private void completeVerified(Ticket ticket,AuthInfoProvider actor,Runnable completionProof) {
        Objects.requireNonNull(ticket);
        if(TransactionSynchronizationManager.isActualTransactionActive()||!ticket.spatialCommitted)throw PrivateResultWire.error(409);
        try {
            transaction.executeWithoutResult(status->{
                locks.acquireGlobal();if(locks.lockTargetRow(ticket.spatial)==null)throw PrivateResultWire.error(409);
                try(var lease=access.writeLock()) {
                    completionProof.run();
                    for(var target:ticket.targets())access.requireMaintenance(target,ticket.id);
                    for(var entry:ticket.references.entrySet()) {
                        var current=grants.findById(entry.getKey()).orElseThrow(()->PrivateResultWire.error(409));
                        if(!entry.getValue().equals(grantBinding(current,true)))throw PrivateResultWire.error(409);
                    }
                    for(var binding:ticket.bindings)verifyBinding(binding);
                    for(var binding:ticket.bindings) {
                        // Reuse the existing strict builder directly. The bulk manager
                        // catches exceptions and therefore is unsuitable for this gate.
                        try{IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(binding.view,units.findByDatasetId(binding.target.spatial()));}
                        catch(Exception e){throw PrivateResultWire.error(503);}
                    }
                    // Only read views after ALL independent DROP/CREATE operations.
                    // Otherwise our own transaction's AccessShareLock blocks the
                    // next builder connection when a source is another ticket member.
                    for(var binding:ticket.bindings) {
                        var join=join(binding.target());
                        verifyBinding(binding);verifyView(binding);
                        var manifest=access.revision(binding.target.revision(),binding.target.indicator(),binding.target.spatial(),binding.target.generation());
                        access.requireMaintenanceSources(manifest,actor,ticket.targets(),ticket.id);
                        for(String group:PrivateResultWriteCoordinator.audienceGroups(join))access.requireMaintenanceSources(manifest,new GroupScopedAuthInfoProvider(group),ticket.targets(),ticket.id);
                    }
                    lease.verify();transitions.restoreMaintenance(ticket.targets(),ticket.id);
                }
            });
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger(PrivateResultSpatialMaintenance.class).warn("Spatial maintenance proof failed before activation",e);transitions.failMaintenance(ticket.targets(),ticket.id);throw PrivateResultWire.error(503);}
    }
    public void fail(Ticket ticket) {transitions.failMaintenance(ticket.targets(),ticket.id);}

    private IndicatorSpatialUnitJoinEntity join(PrivateResultTransactions.MaintenanceTarget target) {
        var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(target.indicator(),target.spatial());
        if(join==null||!target.join().equals(join.getEntryId())||join.getWmsUrl()!=null||join.getWfsUrl()!=null||join.getDefaultStyleName()!=null||join.getIndicatorViewTableName()==null)throw PrivateResultWire.error(409);
        return join;
    }
    private Binding capture(PrivateResultTransactions.MaintenanceTarget target) {
        var join=join(target);String view=join.getIndicatorViewTableName();
        var tables=dependencies(view);
        var values=tables.stream().filter(t->t.endsWith("_VALUES")).toList();
        var unit=units.findByDatasetId(target.spatial());
        if(values.size()!=1||unit==null||!tables.equals(Set.of(values.get(0),unit.getDbTableName())))throw PrivateResultWire.error(409);
        String table=values.get(0);
        var manifest=access.revision(target.revision(),target.indicator(),target.spatial(),target.generation());
        return new Binding(target,view,table,oid(table),fingerprint(table),PrivateResultWire.digest(manifest),unit.getDbTableName());
    }
    private void verifyBinding(Binding before) {
        var current=capture(before.target);
        if(!before.equals(current))throw PrivateResultWire.error(409);
    }
    private Set<String> dependencies(String view) {
        if(db.queryForObject("SELECT count(*) FROM pg_class v JOIN pg_namespace n ON n.oid=v.relnamespace WHERE n.nspname=current_schema() AND v.relname=? AND v.relkind='v'",Integer.class,view)!=1)throw PrivateResultWire.error(409);
        return new HashSet<>(db.queryForList("SELECT DISTINCT c.relname FROM pg_class v JOIN pg_namespace n ON n.oid=v.relnamespace JOIN pg_rewrite r ON r.ev_class=v.oid JOIN pg_depend d ON d.objid=r.oid JOIN pg_class c ON c.oid=d.refobjid WHERE n.nspname=current_schema() AND v.relname=? AND c.relkind IN ('r','p')",String.class,view));
    }
    private long oid(String table){return db.queryForObject("SELECT c.oid::bigint FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relname=? AND c.relkind IN ('r','p')",Long.class,table);}
    private String fingerprint(String table) {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            for(String column:db.queryForList("SELECT format('%s:%s:%s:%s:%s:%s:%s',a.attnum,a.attname,format_type(a.atttypid,a.atttypmod),a.attnotnull,a.attidentity,a.attgenerated,coalesce(pg_get_expr(d.adbin,d.adrelid),'')) FROM pg_attribute a JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum WHERE n.nspname=current_schema() AND c.relname=? AND a.attnum>0 AND NOT a.attisdropped ORDER BY a.attnum",String.class,table))feed(digest,column);
            for(String constraint:db.queryForList("SELECT con.conname||':'||pg_get_constraintdef(con.oid,true) FROM pg_constraint con JOIN pg_class c ON c.oid=con.conrelid JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relname=? ORDER BY con.conname",String.class,table))feed(digest,constraint);
            db.query("SELECT row_to_json(v)::text FROM "+quote(table)+" v ORDER BY row_to_json(v)::text",(org.springframework.jdbc.core.RowCallbackHandler)row->feed(digest,row.getString(1)));
            return HexFormat.of().formatHex(digest.digest());
        }catch(Exception e){throw PrivateResultWire.error(503);}
    }
    private static void feed(MessageDigest digest,String value){byte[] bytes=value.getBytes(StandardCharsets.UTF_8);digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);}
    private void verifyView(Binding binding) {
        var manifest=access.revision(binding.target.revision(),binding.target.indicator(),binding.target.spatial(),binding.target.generation());
        Set<String> expected=new HashSet<>();for(var time:manifest.path("targetTimes"))expected.add("DATE_"+time.path("timestamp").asText());
        var columns=new HashSet<>(db.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name=? AND column_name LIKE 'DATE_%'",String.class,binding.view));
        if(!columns.equals(expected))throw PrivateResultWire.error(409);
        for(String column:columns)if(db.queryForObject("SELECT EXISTS(SELECT 1 FROM "+quote(binding.view)+" v WHERE NOT EXISTS(SELECT 1 FROM "+quote(binding.values)+" x WHERE x.\"ID\"=v.\"ID\" AND x."+quote(column)+" IS NOT DISTINCT FROM v."+quote(column)+"))",Boolean.class))throw PrivateResultWire.error(409);
    }
    private GrantBinding grantBinding(SpatialAccessGrantEntity grant,boolean completed) {
        if(grant.getReferenceSpatialUnitId()==null||(completed&&(!"AKTUELL".equals(grant.getAssignmentStatus())||grant.getAssignmentComputedAt()==null||BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()))))throw PrivateResultWire.error(409);
        return new GrantBinding(grant.getSpatialUnitId(),grant.getOrganizationalUnitId(),grant.getReferenceSpatialUnitId(),grant.getReferenceFeatureId(),Set.copyOf(grant.getGeoresourceIds()));
    }
    private static String quote(String id){return "\""+id.replace("\"","\"\"")+"\"";}
}
