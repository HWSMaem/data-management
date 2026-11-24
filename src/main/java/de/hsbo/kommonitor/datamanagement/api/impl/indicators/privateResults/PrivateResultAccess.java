package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.JsonNode;
import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver;
import de.hsbo.kommonitor.datamanagement.auth.provider.scoped.GroupScopedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.features.management.*;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler.FeatureFilter;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

/** One global session lock covers authorization, actual values and materialization.
 * Nested source decisions reuse it. The provenance graph follows historical edges,
 * while current readability is resolved by the existing permission/filter owners. */
@Component
public class PrivateResultAccess {
    /** Release after physical completion, before a boundary callback enters a new transaction. */
    public static final int COMPLETION_RELEASE_ORDER = 1000;
    private final DataSource source;
    private final JdbcTemplate db;
    @Autowired private IndicatorSpatialUnitsRepository joins;
    @Autowired private SpatialUnitsMetadataRepository units;
    @Autowired private GeoresourcesMetadataRepository georesources;
    @Autowired private de.hsbo.kommonitor.datamanagement.api.impl.scripts.ScriptMetadataRepository scripts;
    @Autowired private SpatialAccessGrantRepository grants;
    @Autowired private PrivateResultWire wireValidator;
    private final ThreadLocal<LockContext> locks=new ThreadLocal<>();

    public PrivateResultAccess(DataSource source){this.source=source;this.db=new JdbcTemplate(source);}
    private static class LockContext { Connection connection; boolean exclusive; int users; boolean deferred; }
    public final class Lease implements AutoCloseable {
        private LockContext context; private Lease(LockContext context){this.context=context;}
        public void verify(){verifyLock(context);}
        public void close(){
            if(context==null)return;LockContext value=context;context=null;
            if(--value.users!=0 || value.deferred)return;
            if(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() && org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                value.deferred=true;
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization(){
                    @Override public int getOrder(){return COMPLETION_RELEASE_ORDER;}
                    @Override public void afterCompletion(int status){release(value);}
                });
            } else release(value);
        }
    }
    private void release(LockContext value){locks.remove();try{try(var s=value.connection.createStatement()){s.execute("SELECT pg_advisory_unlock"+(value.exclusive?"":"_shared")+"(17321,7001)");}}catch(Exception e){throw PrivateResultWire.error(503);}finally{try{value.connection.close();}catch(Exception e){throw PrivateResultWire.error(503);}}}
    public Lease readLock(){try{return lock(false);}catch(Exception e){throw PrivateResultWire.error(404);}}
    public Lease writeLock(){return lock(true);}
    void requireWriteLock(){var current=locks.get();if(current==null||!current.exclusive)throw PrivateResultWire.error(409);verifyLock(current);}
    private Lease lock(boolean exclusive) {
        LockContext current=locks.get();
        if(current!=null){if(exclusive&&!current.exclusive)throw PrivateResultWire.error(409);current.users++;return new Lease(current);}
        var context=new LockContext();
        try {
            context.connection=source.getConnection();context.connection.setAutoCommit(true);
            try(var statement=context.connection.createStatement()){statement.execute("SELECT pg_advisory_lock"+(exclusive?"":"_shared")+"(17321,7001)");}
            context.exclusive=exclusive;context.users=1;locks.set(context);return new Lease(context);
        }catch(Exception e){try{if(context.connection!=null)context.connection.close();}catch(Exception ignored){}throw PrivateResultWire.error(503);}
    }
    private void verifyLock(LockContext context) {
        if(context==null || locks.get()!=context)throw PrivateResultWire.error(503);
        try(var s=context.connection.prepareStatement("SELECT EXISTS(SELECT 1 FROM pg_locks WHERE pid=pg_backend_pid() AND locktype='advisory' AND classid=17321 AND objid=7001 AND granted AND mode=?)")){
            s.setString(1,context.exclusive?"ExclusiveLock":"ShareLock");try(var r=s.executeQuery()){if(!r.next()||!r.getBoolean(1))throw PrivateResultWire.error(503);}
        }catch(Exception e){throw PrivateResultWire.error(503);}
    }
    public Map<String,Object> guard(String indicator,String spatial) {
        var rows=db.queryForList("SELECT * FROM b3_private_result_guard WHERE indicator_id=? AND spatial_unit_id=?",indicator,spatial);
        return rows.isEmpty()?null:rows.get(0);
    }
    public boolean hasMarker(String indicator,String spatial){return guard(indicator,spatial)!=null;}
    /** A new natural target may coexist with other already used joins. Unregistered
     * indicator artifacts have no trustworthy owner and therefore cannot be silently
     * repurposed. Their classification/cleanup remains an operator action. */
    public void requireUnusedTarget(String indicator,de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity spatial) {
        if(db.queryForObject("SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid=? AND spatialunitid=?",Integer.class,indicator,spatial.getDatasetId())!=0)throw PrivateResultWire.error(409);
        int views=db.queryForObject("SELECT count(DISTINCT v.oid) FROM pg_class v JOIN pg_namespace n ON n.oid=v.relnamespace JOIN pg_rewrite r ON r.ev_class=v.oid JOIN pg_depend d ON d.objid=r.oid JOIN pg_class s ON s.oid=d.refobjid WHERE n.nspname=current_schema() AND v.relkind='v' AND right(v.relname,5)='_VIEW' AND s.relname=? AND NOT EXISTS(SELECT 1 FROM indicatorspatialunits j WHERE j.indicatorvaluetablename=v.relname)",Integer.class,spatial.getDbTableName());
        int values=db.queryForObject("SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relkind IN ('r','p') AND right(c.relname,7)='_VALUES' AND NOT EXISTS(SELECT 1 FROM indicatorspatialunits j WHERE j.indicatorvaluetablename=left(c.relname,length(c.relname)-7)||'_VIEW')",Integer.class);
        if(views!=0||values!=0)throw PrivateResultWire.error(409);
    }
    public void rejectMutation(String indicator,String spatial) {
        int count=spatial==null?db.queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE indicator_id=?",Integer.class,indicator)
                : db.queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE indicator_id=? AND spatial_unit_id=?",Integer.class,indicator,spatial);
        if(count>0)throw PrivateResultWire.error(409);
    }
    public void rejectSpatialMutation(String spatial) {
        if(db.queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE spatial_unit_id=?",Integer.class,spatial)>0)throw PrivateResultWire.error(409);
    }
    public void rejectAnyViewMutation(){if(db.queryForObject("SELECT count(*) FROM b3_private_result_guard",Integer.class)>0)throw PrivateResultWire.error(409);}
    public org.geotools.feature.FeatureCollection materialize(org.geotools.feature.FeatureCollection source) {
        return materialize(source,(org.geotools.api.feature.simple.SimpleFeatureType)source.getSchema());
    }
    public org.geotools.feature.FeatureCollection materialize(org.geotools.feature.FeatureCollection source,org.geotools.api.feature.simple.SimpleFeatureType fallback) {
        var result=new org.geotools.feature.DefaultFeatureCollection(null,source.getSchema()==null?fallback:(org.geotools.api.feature.simple.SimpleFeatureType)source.getSchema());
        try(var iterator=source.features()){while(iterator.hasNext())result.add(org.geotools.feature.simple.SimpleFeatureBuilder.copy((org.geotools.api.feature.simple.SimpleFeature)iterator.next()));}
        return result;
    }
    public String json(org.geotools.feature.FeatureCollection features) throws java.io.IOException {
        if(features.isEmpty())return "{\"type\":\"FeatureCollection\",\"features\":[]}";
        var out=new java.io.StringWriter();new org.geotools.geojson.feature.FeatureJSON().writeFeatureCollection(features,out);return out.toString();
    }
    public void rememberHeaders(IndicatorSpatialUnitJoinEntity join) {
        var attributes=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet) {
            var headers=new HashMap<String,String>();headers.put("X-Kommonitor-Indicator-Join-Id",join.getEntryId());
            var marker=guard(join.getIndicatorMetadataId(),join.getSpatialUnitId());
            if(marker!=null){headers.put("X-Kommonitor-Private-Result-Generation",marker.get("generation").toString());headers.put("X-Kommonitor-Private-Result-Revision",marker.get("active_revision").toString());}
            servlet.getRequest().setAttribute(PrivateResultHeaders.ATTRIBUTE,headers);
        }
    }
    public Map<String,Object> requireReadable(IndicatorSpatialUnitJoinEntity join,AuthInfoProvider provider) {
        try {
            if(locks.get()==null)throw new IllegalStateException("Read lock missing");
            var guard=guard(join.getIndicatorMetadataId(),join.getSpatialUnitId());
            if(guard==null)return null;
            if(!readable(join,provider,false))throw PrivateResultWire.error(404);
            requireActive(join,guard);
            JsonNode manifest=revision(guard.get("active_revision"),join.getIndicatorMetadataId(),join.getSpatialUnitId(),null);
            var traversal=new Traversal();
            traverse(join.getIndicatorMetadataId(),join.getSpatialUnitId(),guard.get("active_revision").toString(),manifest,provider,traversal,0);
            return guard;
        }catch(Exception e){throw PrivateResultWire.error(404);}
    }
    @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,readOnly=true)
    public void requireSources(JsonNode manifest,AuthInfoProvider provider) {
        try{checkSources(manifest,provider,new Traversal(),0);}catch(Exception e){throw PrivateResultWire.error(403);}
    }
    private void requireActive(IndicatorSpatialUnitJoinEntity join,Map<String,Object> guard) {
        if(!"ACTIVE".equals(guard.get("state")) || !Objects.equals(join.getEntryId(),guard.get("join_entry_id")) || guard.get("active_revision")==null || join.getIndicatorViewTableName()==null)throw PrivateResultWire.error(404);
        // Verify that the bound object is still a real view, with no OGC publication.
        if(join.getWmsUrl()!=null || join.getWfsUrl()!=null)throw PrivateResultWire.error(404);
        if(db.queryForObject("SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relname=? AND c.relkind='v'",Integer.class,join.getIndicatorViewTableName())!=1)throw PrivateResultWire.error(404);
    }
    private void requireSourceActive(IndicatorSpatialUnitJoinEntity join,Map<String,Object> guard,Traversal traversal) {
        if("ACTIVE".equals(guard.get("state"))){requireActive(join,guard);return;}
        var target=traversal.maintenance.stream().filter(t->t.indicator().equals(join.getIndicatorMetadataId())&&t.spatial().equals(join.getSpatialUnitId())).findFirst().orElseThrow(()->PrivateResultWire.error(404));
        requireMaintenance(target,traversal.ticket);
        if(!target.join().equals(join.getEntryId())||join.getWmsUrl()!=null||join.getWfsUrl()!=null)throw PrivateResultWire.error(404);
    }
    void requireMaintenance(PrivateResultTransactions.MaintenanceTarget target,UUID ticket) {
        requireWriteLock();var g=guard(target.indicator(),target.spatial());
        if(g==null||!"BLOCKED".equals(g.get("state"))||!PrivateResultTransactions.SPATIAL_MAINTENANCE.equals(g.get("error_code"))
                ||!target.join().equals(g.get("join_entry_id"))||target.generation()!=((Number)g.get("generation")).longValue()
                ||!target.revision().equals(g.get("pending_revision"))||!Objects.equals(ticket,g.get("pending_write_id")))throw PrivateResultWire.error(409);
    }
    void requireMaintenanceSources(JsonNode manifest,AuthInfoProvider provider,List<PrivateResultTransactions.MaintenanceTarget> targets,UUID ticket) {
        requireWriteLock();var traversal=new Traversal();traversal.maintenance=List.copyOf(targets);traversal.ticket=Objects.requireNonNull(ticket);
        try{checkSources(manifest,provider,traversal,0);}catch(Exception e){throw PrivateResultWire.error(403);}
    }

    record MaintenanceSelection(List<PrivateResultTransactions.MaintenanceTarget> targets,Set<UUID> referenceGrants){}
    /** Walk every stored root through its historical revisions, never today's replacement
     * graph. Missing attribution aborts discovery before any guard is changed. */
    MaintenanceSelection maintenanceSelection(String changed,AuthInfoProvider actor) {
        requireWriteLock();var targets=new ArrayList<PrivateResultTransactions.MaintenanceTarget>();var relevant=new HashSet<UUID>();
        var snapshot=SpatialAccessFilter.snapshot(grants);
        Set<String> changedGrants=new HashSet<>();
        for(var g:grants.findAll())if(g.getReferenceSpatialUnitId()!=null&&(changed.equals(g.getReferenceSpatialUnitId())||changed.equals(g.getSpatialUnitId())))changedGrants.add(g.getId().toString());
        try {
            for(var root:db.queryForList("SELECT * FROM b3_private_result_guard ORDER BY indicator_id,spatial_unit_id")) {
                String id=root.get("indicator_id").toString(),spatial=root.get("spatial_unit_id").toString();
                Object revision="ACTIVE".equals(root.get("state"))?root.get("active_revision"):root.get("pending_revision");
                if(revision==null)throw PrivateResultWire.error(409);
                var manifest=revision(revision,id,spatial,((Number)root.get("generation")).longValue());
                var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(id,spatial);
                if(join==null||!Objects.equals(join.getEntryId(),root.get("join_entry_id")))throw PrivateResultWire.error(409);
                var audiences=new ArrayList<AuthInfoProvider>();audiences.add(actor);
                for(String group:PrivateResultWriteCoordinator.audienceGroups(join))audiences.add(new GroupScopedAuthInfoProvider(group));
                var used=new HashSet<String>();
                boolean affected=changed.equals(spatial)|referenceDependency(join,spatial,null,audiences,snapshot,changedGrants,used);
                affected|=maintenanceDependency(id,spatial,revision.toString(),manifest,changed,audiences,snapshot,changedGrants,used,new HashSet<>(),new HashSet<>(),0);
                if(affected) {
                    if(!"ACTIVE".equals(root.get("state")))throw PrivateResultWire.error(409);
                    requireActive(join,root);
                    for(var audience:audiences)requireSources(manifest,audience);
                    targets.add(new PrivateResultTransactions.MaintenanceTarget(id,spatial,join.getEntryId(),((Number)root.get("generation")).longValue(),(UUID)revision));
                    used.forEach(g->relevant.add(UUID.fromString(g)));
                }
            }
            return new MaintenanceSelection(List.copyOf(targets),Set.copyOf(relevant));
        }catch(Exception e){throw PrivateResultWire.error(409);}
    }
    private boolean maintenanceDependency(String id,String spatial,String revision,JsonNode manifest,String changed,List<AuthInfoProvider> audiences,
            List<SpatialAccessResolver.Grant> snapshot,Set<String> changedGrants,Set<String> used,Set<String> stack,Set<String> visited,int depth) {
        String key=id+"/"+spatial+"/"+revision;
        if(depth>16||stack.contains(key)||visited.size()>=256)throw PrivateResultWire.error(409);
        if(!visited.add(key))return false;
        stack.add(key);boolean affected=false;
        for(JsonNode time:manifest.path("targetTimes"))for(JsonNode input:time.path("sources")) {
            String type=input.path("resourceType").asText(),sourceId=input.path("resourceId").asText(),level=input.path("spatialUnitId").isNull()?null:input.path("spatialUnitId").asText();
            RestrictedEntity rights;
            if("PROCESS_SCRIPT".equals(type))continue;
            if("INDICATOR".equals(type)) {
                var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(sourceId,level);
                if(join==null||!join.getEntryId().equals(input.path("sourceJoinId").asText()))throw PrivateResultWire.error(409);
                rights=join;
                if(guard(sourceId,level)!=null) {
                    if(input.path("privateResultRevision").isNull()||input.path("privateResultGeneration").isNull())throw PrivateResultWire.error(409);
                    String historical=input.path("privateResultRevision").asText();
                    var old=revision(historical,sourceId,level,input.path("privateResultGeneration").asLong());
                    affected|=maintenanceDependency(sourceId,level,historical,old,changed,audiences,snapshot,changedGrants,used,stack,visited,depth+1);
                }else if(!input.path("privateResultRevision").isNull())throw PrivateResultWire.error(409);
            } else if("SPATIAL_UNIT".equals(type)) {
                if(!sourceId.equals(level))throw PrivateResultWire.error(409);rights=units.findByDatasetId(sourceId);
            } else if("GEORESOURCE".equals(type)) {
                rights=georesources.findByDatasetId(sourceId);
                var levels=db.queryForList("SELECT spatial_unit_id FROM b3_georesource_spatial_binding WHERE georesource_id=?",String.class,sourceId);
                if(levels.size()>1||!Objects.equals(levels.isEmpty()?null:levels.get(0),level))throw PrivateResultWire.error(409);
            } else throw PrivateResultWire.error(409);
            if(rights==null)throw PrivateResultWire.error(409);
            affected|=changed.equals(level);
            affected|=referenceDependency(rights,level,"GEORESOURCE".equals(type)?sourceId:null,audiences,snapshot,changedGrants,used);
        }
        stack.remove(key);return affected;
    }
    private boolean referenceDependency(RestrictedEntity rights,String spatial,String geo,List<AuthInfoProvider> audiences,List<SpatialAccessResolver.Grant> snapshot,Set<String> changedGrants,Set<String> used) {
        boolean result=false;var resolver=new SpatialAccessResolver();
        for(var audience:audiences) {
            var read=audience==null?new SpatialAccessResolver.ReadAccess(Boolean.TRUE.equals(rights.isPublic()),true):SpatialAccessResolver.ReadAccess.fromProvider(rights,audience);
            var resolution=geo==null?resolver.resolve(spatial,rights,audience,read,snapshot):resolver.resolveGeoresource((de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataGeoresourcesEntity)rights,audience,read,snapshot);
            for(String grant:resolution.contributingGrantIds())if(changedGrants.contains(grant)){used.add(grant);result=true;}
        }
        return result;
    }
    public JsonNode revision(Object id,String indicator,String spatial,Long generation) {
        var rows=db.queryForList("SELECT manifest::text,manifest_digest,generation FROM b3_private_result_revision WHERE id=?::uuid AND indicator_id=? AND spatial_unit_id=?",id.toString(),indicator,spatial);
        if(rows.size()!=1 || (generation!=null&&((Number)rows.get(0).get("generation")).longValue()!=generation))throw PrivateResultWire.error(404);
        try{var manifest=PrivateResultWire.JSON.readTree((String)rows.get(0).get("manifest"));wireValidator.validateManifest(manifest);if(!PrivateResultWire.digest(manifest).equals(rows.get(0).get("manifest_digest")))throw PrivateResultWire.error(404);return manifest;}
        catch(Exception e){throw PrivateResultWire.error(404);}
    }
    private static class Traversal {Set<String> stack=new HashSet<>(),visited=new HashSet<>();int records;List<PrivateResultTransactions.MaintenanceTarget> maintenance=List.of();UUID ticket;}
    private void traverse(String indicator,String spatial,String revision,JsonNode manifest,AuthInfoProvider provider,Traversal t,int depth) throws Exception {
        String key=indicator+"/"+spatial+"/"+revision;
        if(depth>16 || t.stack.contains(key))throw PrivateResultWire.error(404);
        if(t.visited.contains(key))return;
        if(t.visited.size()>=256)throw PrivateResultWire.error(404);
        t.visited.add(key);t.stack.add(key);checkSources(manifest,provider,t,depth);t.stack.remove(key);
    }
    private void checkSources(JsonNode manifest,AuthInfoProvider provider,Traversal traversal,int depth) throws Exception {
        if(!manifest.path("targetTimes").isArray())throw PrivateResultWire.error(404);
        for(JsonNode time:manifest.path("targetTimes"))for(JsonNode input:time.path("sources")) {
            String type=input.path("resourceType").asText(),id=input.path("resourceId").asText();
            if("PROCESS_SCRIPT".equals(type)) {
                // Script reads inherit their associated indicator's existing metadata
                // policy. A code allowlist is no substitute for current readability.
                var script=scripts.findByScriptId(id);
                if(script==null || script.getMetadataIndicatorsEntity()==null || (provider==null?!script.getMetadataIndicatorsEntity().getPermissions().isEmpty():!provider.checkPermissions(script.getMetadataIndicatorsEntity(),PermissionLevelType.VIEWER)))throw PrivateResultWire.error(404);
                continue;
            }
            String table;FeatureFilter filter;
            LocalDate date=input.path("date").isObject()?LocalDate.of(input.path("date").path("year").asInt(),input.path("date").path("month").asInt(),input.path("date").path("day").asInt()):null;
            if("INDICATOR".equals(type)) {
                var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(id,input.path("spatialUnitId").asText());
                if(join==null || !Objects.equals(join.getEntryId(),input.path("sourceJoinId").asText()) || !readable(join,provider,false))throw PrivateResultWire.error(404);
                table=join.getIndicatorViewTableName();filter=SpatialAccessFilter.ids(SpatialAccessFilter.indicator(join,provider,SpatialAccessFilter.snapshot(grants)));
                var marked=guard(id,join.getSpatialUnitId());
                if(marked!=null) {
                    requireSourceActive(join,marked,traversal);
                    if(input.path("privateResultRevision").isNull() || input.path("privateResultGeneration").isNull())throw PrivateResultWire.error(404);
                    var historical=revision(input.path("privateResultRevision").asText(),id,join.getSpatialUnitId(),input.path("privateResultGeneration").asLong());
                    traverse(id,join.getSpatialUnitId(),input.path("privateResultRevision").asText(),historical,provider,traversal,depth+1);
                }else if(!input.path("privateResultRevision").isNull())throw PrivateResultWire.error(404);
                // RESOURCE is only the metadata paired with an actual contribution read.
                if("RESOURCE".equals(input.path("selector").path("type").asText())) {
                    boolean bound=false;
                    for(JsonNode otherTime:manifest.path("targetTimes"))for(JsonNode other:otherTime.path("sources"))
                        if("INDICATOR".equals(other.path("resourceType").asText()) && id.equals(other.path("resourceId").asText()) && join.getEntryId().equals(other.path("sourceJoinId").asText()) && !"RESOURCE".equals(other.path("selector").path("type").asText()) && !other.path("usedRecords").isEmpty())bound=true;
                    if(!bound)throw PrivateResultWire.error(404);
                }
            } else if("SPATIAL_UNIT".equals(type)) {
                var unit=units.findByDatasetId(id);if(unit==null||!id.equals(input.path("spatialUnitId").asText())||!readable(unit,provider,true))throw PrivateResultWire.error(404);
                table=unit.getDbTableName();filter=SpatialAccessFilter.spatialUnit(unit,provider,grants);
            } else if("GEORESOURCE".equals(type)) {
                var geo=georesources.findByDatasetId(id);if(geo==null||!readable(geo,provider,true))throw PrivateResultWire.error(404);
                var bindings=db.queryForList("SELECT spatial_unit_id FROM b3_georesource_spatial_binding WHERE georesource_id=?",String.class,id);
                String actual=bindings.isEmpty()?null:bindings.get(0);
                if(!Objects.equals(actual,input.path("spatialUnitId").isNull()?null:input.path("spatialUnitId").asText()))throw PrivateResultWire.error(404);
                table=geo.getDbTableName();filter=SpatialAccessFilter.georesource(geo,provider,grants,units,date);
            } else throw PrivateResultWire.error(404);
            if("RESOURCE".equals(input.path("selector").path("type").asText()))continue;
            // Index raw identities before conversion can collapse shared indicator
            // fids. Reads are per source, independent of the number of used records.
            var originals=new HashMap<OriginalRecord,Integer>();
            for(JsonNode used:input.path("usedRecords")) {
                if(++traversal.records>100000 || used.path("recordId").isNull() || used.path("validStartDate").isNull())throw PrivateResultWire.error(404);
                originals.put(originalRecord(used,table),0);
            }
            var store=DatabaseHelperUtil.getPostGisDataStore();
            try {
                var featureSource=store.getFeatureSource(table);
                if(originals.isEmpty())continue;
                var selected=new HashMap<OriginalRecord,org.geotools.api.feature.simple.SimpleFeature>();
                try(var rows=featureSource.getFeatures(filter.predicate()).features()) {
                    while(rows.hasNext()) {
                        var row=rows.next();var key=originalRecord(row);
                        if(originals.containsKey(key)) {
                            originals.compute(key,(k,count)->count+1);
                            if(date==null)selected.put(key,org.geotools.feature.simple.SimpleFeatureBuilder.copy(row));
                        }
                    }
                }
                if(originals.values().stream().anyMatch(count->count!=1))throw PrivateResultWire.error(404);
                if(date!=null) {
                    // Keep each actual handler's SQL temporal literals and closing-day
                    // policy. Uniqueness above deliberately includes all intervals.
                    var dated="INDICATOR".equals(type)
                            ?IndicatorDatabaseHandler.getRawValidIndicatorFeatures(table,store,java.math.BigDecimal.valueOf(date.getYear()),java.math.BigDecimal.valueOf(date.getMonthValue()),java.math.BigDecimal.valueOf(date.getDayOfMonth()),filter)
                            :SpatialFeatureDatabaseHandler.fetchFeaturesForDate(featureSource,java.sql.Date.valueOf(date),filter);
                    try(var rows=dated.features()) {
                        while(rows.hasNext()) {
                            var row=(org.geotools.api.feature.simple.SimpleFeature)rows.next();var key=originalRecord(row);
                            if(originals.containsKey(key))selected.put(key,org.geotools.feature.simple.SimpleFeatureBuilder.copy(row));
                        }
                    }
                }
                for(JsonNode used:input.path("usedRecords")) {
                    var row=selected.get(originalRecord(used,table));
                    if(row==null)throw PrivateResultWire.error(404);
                    var singleton=new org.geotools.data.collection.ListFeatureCollection(row.getFeatureType(),List.of(row));
                    JsonNode rows=PrivateResultWire.JSON.readTree(json(SpatialFeatureDatabaseHandler.prepareReadFeatures(singleton,"original",filter))).path("features");
                    if(rows.size()!=1 || !matchesRecord(used,rows.get(0),input,date))throw PrivateResultWire.error(404);
                }
            } finally {store.dispose();}
        }
    }
    private record OriginalRecord(String featureId,String recordId,LocalDate start) {}
    private OriginalRecord originalRecord(JsonNode used,String table) {
        String record=used.path("recordId").asText();
        return new OriginalRecord(used.path("featureId").asText(),record.contains(".")?record:table+"."+record,LocalDate.parse(used.path("validStartDate").asText()));
    }
    private OriginalRecord originalRecord(org.geotools.api.feature.simple.SimpleFeature row) {
        Object start=row.getAttribute("validStartDate");
        LocalDate date=start instanceof java.util.Date value?de.hsbo.kommonitor.datamanagement.api.impl.util.DateTimeUtil.toLocalDate(value)
                :start instanceof LocalDate value?value:null;
        return new OriginalRecord(Objects.toString(row.getAttribute("ID"),null),row.getID(),date);
    }
    private boolean matchesRecord(JsonNode used,JsonNode feature,JsonNode input,LocalDate date) {
        JsonNode p=feature.path("properties");String id=used.path("featureId").asText();
        if(!id.equals(p.path("ID").asText()))return false;
        String actualRecord=feature.path("id").asText();int dot=actualRecord.lastIndexOf('.');String fid=actualRecord.substring(dot+1);
        if(actualRecord.isBlank()? !used.path("recordId").isNull() : used.path("recordId").isNull() || (!used.path("recordId").asText().equals(fid)&&!used.path("recordId").asText().equals(actualRecord)))return false;
        for(String property:List.of("validStartDate","validEndDate")) {
            JsonNode actual=p.path(property),claimed=used.path(property);
            // The exact non-null start and pre-conversion uniqueness bind the
            // original row even when its mutable end is closed later. A DATED
            // read keeps its bound date; an UNDATED all-row read invents none.
            if("validEndDate".equals(property)) {
                LocalDate anchor=date!=null?date:used.path("geometryDate").isNull()?null:LocalDate.parse(used.path("geometryDate").asText());
                if(!actual.isNull()&&!actual.isMissingNode()) {
                    LocalDate end=LocalDate.parse(actual.asText());
                    if(end.isBefore(LocalDate.parse(used.path("validStartDate").asText())) || (anchor!=null&&anchor.isAfter(end)))return false;
                }
                if(anchor!=null&&!claimed.isNull()&&anchor.isAfter(LocalDate.parse(claimed.asText())))return false;
                continue;
            }
            if(actual.isNull()||actual.isMissingNode()) {if(!claimed.isNull())return false;}
            else if(claimed.isNull()||!claimed.asText().equals(actual.asText()))return false;
        }
        if(date!=null && (used.path("geometryDate").isNull()||!date.toString().equals(used.path("geometryDate").asText())))return false;
        if(!used.path("geometryDate").isNull()) {
            LocalDate geometry=LocalDate.parse(used.path("geometryDate").asText());
            if(!used.path("validStartDate").isNull()&&geometry.isBefore(LocalDate.parse(used.path("validStartDate").asText())))return false;
            if(!used.path("validEndDate").isNull()&&geometry.isAfter(LocalDate.parse(used.path("validEndDate").asText())))return false;
        }
        JsonNode parameters=input.path("selector").path("parameters");
        if(parameters.has("featureId")&&!id.equals(parameters.path("featureId").asText()))return false;
        if(parameters.has("featureRecordId")&&!parameters.path("featureRecordId").asText().equals(fid)&&!parameters.path("featureRecordId").asText().equals(actualRecord))return false;
        for(JsonNode valueTime:used.path("valueTimes"))if(!p.has("DATE_"+valueTime.asText()))return false;
        return true;
    }
    private static boolean readable(RestrictedEntity resource,AuthInfoProvider provider,boolean strictPublic) {
        return provider==null?(strictPublic?Boolean.TRUE.equals(resource.isPublic()):!Boolean.FALSE.equals(resource.isPublic())):provider.checkPermissions(resource,PermissionLevelType.VIEWER);
    }
}
