package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import de.hsbo.kommonitor.datamanagement.features.management.KomMonitorFeaturePropertyConstants;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Plans only protected indicator/level associations. Shared sources, indicator
 * metadata and rights are outside this internal operation. */
@Component
@Profile("internal-maintenance")
public class PrivateResultDeletion {
    private static final int MAX_REVISIONS=4096;
    private static final String PREPARED="DELETE_PREPARED";

    public record Key(String indicatorId,String spatialUnitId) {}
    public record Storage(String view,String values,long viewOid,long valuesOid) {}
    public record Target(Key key,String joinId,String state,long generation,UUID revisionId,UUID pendingWriteId,
                         String errorCode,List<UUID> revisions,Storage storage,int joinPermissions) {}
    public record Plan(String digest,List<Target> targets) {}
    public record CatalogTarget(Key key,String view) {}
    public record Result(boolean databaseCommitted,List<CatalogTarget> catalogPending) {}
    private record CatalogWork(Key key,String view,String values) {}
    private record Revision(UUID id,Key key,long generation) {}

    private final PrivateResultAccess access;
    private final ProducerAuthentication authentication;
    private final AuthInfoProviderFactory identities;
    private final TokenParserFactory parsers;
    private final IndicatorsMetadataRepository indicators;
    private final IndicatorSpatialUnitsRepository joins;
    private final SpatialUnitsMetadataRepository units;
    private final OGCWebServiceManager catalog;
    private final JdbcTemplate db;
    private final TransactionTemplate transaction;

    public PrivateResultDeletion(PrivateResultAccess access,ProducerAuthentication authentication,
            AuthInfoProviderFactory identities,TokenParserFactory parsers,IndicatorsMetadataRepository indicators,
            IndicatorSpatialUnitsRepository joins,SpatialUnitsMetadataRepository units,@Qualifier("ogcServiceManager") OGCWebServiceManager catalog,
            DataSource source,PlatformTransactionManager manager) {
        this.access=access;this.authentication=authentication;this.identities=identities;this.parsers=parsers;
        this.indicators=indicators;this.joins=joins;this.units=units;this.catalog=catalog;this.db=new JdbcTemplate(source);
        transaction=new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    Plan plan(PrivateResultRecoveryFence fence,Key root,String authorization) {
        var actor=authentication.authenticateActor(authorization);
        var provider=PrivateResultWriteContext.actorProvider(actor,identities,parsers);
        try(var lease=access.writeLock()) {
            fence.requireCurrent();
            var result=transaction.execute(status->capture(fence,root,actor.getSubject(),provider));
            lease.verify();
            return result;
        }
    }

    Result delete(PrivateResultRecoveryFence fence,Key root,String authorization,String digest,Set<Key> expected) throws Exception {
        var proposed=plan(fence,root,authorization);
        requirePlan(proposed,digest,expected);
        var published=new ArrayList<Target>();
        for(var target:proposed.targets()) {
            if(target.storage()!=null && catalog.verifyPrivateResultRemoval(target.storage().view(),target.key().indicatorId(),target.key().spatialUnitId()))
                published.add(target);
        }
        var actor=authentication.authenticateActor(authorization);
        var provider=PrivateResultWriteContext.actorProvider(actor,identities,parsers);
        var ticket=UUID.nameUUIDFromBytes(("delete:"+digest).getBytes(StandardCharsets.UTF_8));
        try(var lease=access.writeLock()) {
            fence.requireCurrent();
            transaction.executeWithoutResult(status->{
                requirePlan(capture(fence,root,actor.getSubject(),provider),digest,expected);
                for(var target:proposed.targets())prepare(target,ticket);
                fence.requireCurrent();
                lease.verify();
            });
            transaction.executeWithoutResult(status->{
                for(var target:proposed.targets())requirePrepared(target,ticket);
                for(var target:proposed.targets())removeStorage(target);
                for(var target:proposed.targets())removeBindings(target,ticket);
                for(var target:published)recordCatalogWork(root,actor.getSubject(),digest,target);
                fence.requireCurrent();
                lease.verify();
            });
        }
        return new Result(true,cleanup(fence,root,actor.getSubject(),digest));
    }

    List<CatalogTarget> retryCatalog(PrivateResultRecoveryFence fence,Key root,String authorization,String digest) {
        var actor=authentication.authenticateActor(authorization);
        return cleanup(fence,root,actor.getSubject(),digest);
    }

    private void recordCatalogWork(Key root,String actor,String digest,Target target) {
        requireCount(1,db.update("""
                INSERT INTO b3_private_result_catalog_cleanup
                (plan_digest,root_indicator_id,root_spatial_unit_id,actor_subject,indicator_id,spatial_unit_id,view_name,values_name)
                VALUES (?,?,?,?,?,?,?,?)
                """,digest,root.indicatorId(),root.spatialUnitId(),actor,target.key().indicatorId(),target.key().spatialUnitId(),
                target.storage().view(),target.storage().values()));
    }

    private List<CatalogTarget> cleanup(PrivateResultRecoveryFence fence,Key root,String actor,String digest) {
        fence.requireCurrent();
        var work=db.query("""
                SELECT indicator_id,spatial_unit_id,view_name,values_name FROM b3_private_result_catalog_cleanup
                WHERE plan_digest=? AND root_indicator_id=? AND root_spatial_unit_id=? AND actor_subject=?
                ORDER BY indicator_id,spatial_unit_id
                """,(row,n)->new CatalogWork(new Key(row.getString(1),row.getString(2)),row.getString(3),row.getString(4)),
                digest,root.indicatorId(),root.spatialUnitId(),actor);
        var pending=new ArrayList<CatalogTarget>();
        for(var target:work) {
            try {
                fence.requireCurrent();
                requireDeleted(target);
                catalog.removeVerifiedPrivateResult(target.view(),target.key().indicatorId(),target.key().spatialUnitId());
                requireCount(1,db.update("""
                        DELETE FROM b3_private_result_catalog_cleanup
                        WHERE plan_digest=? AND root_indicator_id=? AND root_spatial_unit_id=? AND actor_subject=?
                        AND indicator_id=? AND spatial_unit_id=? AND view_name=? AND values_name=?
                        """,digest,root.indicatorId(),root.spatialUnitId(),actor,target.key().indicatorId(),
                        target.key().spatialUnitId(),target.view(),target.values()));
            } catch(Exception failure) {
                pending.add(new CatalogTarget(target.key(),target.view()));
            }
        }
        return List.copyOf(pending);
    }

    private void requireDeleted(CatalogWork target) {
        String indicator=target.key().indicatorId(), spatial=target.key().spatialUnitId();
        boolean absent=Boolean.TRUE.equals(db.queryForObject("""
                SELECT NOT EXISTS (SELECT 1 FROM b3_private_result_guard WHERE indicator_id=? AND spatial_unit_id=?)
                   AND NOT EXISTS (SELECT 1 FROM b3_private_result_revision WHERE indicator_id=? AND spatial_unit_id=?)
                   AND NOT EXISTS (SELECT 1 FROM indicatorspatialunits
                                   WHERE (indicatormetadataid=? AND spatialunitid=?) OR indicatorvaluetablename IN (?,?))
                   AND NOT EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON c.relnamespace=n.oid
                                   WHERE n.nspname='public' AND c.relname IN (?,?))
                   AND NOT EXISTS (SELECT 1 FROM gt_pk_metadata WHERE table_schema='public' AND table_name IN (?,?))
                """,Boolean.class,indicator,spatial,indicator,spatial,indicator,spatial,
                target.view(),target.values(),target.view(),target.values(),target.view(),target.values()));
        if(!absent)throw PrivateResultWire.error(409);
    }

    private static void requirePlan(Plan plan,String digest,Set<Key> expected) {
        if(!plan.digest().equals(digest)||!expected.equals(Set.copyOf(plan.targets().stream().map(Target::key).toList())))
            throw PrivateResultWire.error(409);
    }

    private Plan capture(PrivateResultRecoveryFence fence,Key root,String actor,AuthInfoProvider provider) {
        var history=history();
        var affected=new LinkedHashSet<Key>();
        affected.add(root);
        for(boolean changed=true;changed;) {
            changed=false;
            for(var revision:history.keySet())
                if(history.get(revision).stream().anyMatch(dependency->affected.contains(dependency.key())))
                    changed|=affected.add(revision.key());
        }
        var targets=affected.stream().sorted(Comparator.comparing(Key::indicatorId).thenComparing(Key::spatialUnitId))
                .map(key->captureTarget(key,history.keySet().stream().filter(revision->key.equals(revision.key())).toList(),provider)).toList();
        var binding=PrivateResultWire.JSON.createArrayNode();
        for(var target:targets)binding.add(fence.ticket(target.key().indicatorId(),target.key().spatialUnitId(),
                target.revisionId(),target.generation(),actor).toString());
        binding.add(PrivateResultWire.JSON.valueToTree(targets));
        return new Plan(PrivateResultWire.digest(binding),targets);
    }

    private Map<Revision,List<Revision>> history() {
        var revisions=db.query("""
                SELECT id,indicator_id,spatial_unit_id,generation FROM b3_private_result_revision
                ORDER BY indicator_id,spatial_unit_id,generation LIMIT ?
                """,(row,n)->new Revision(row.getObject(1,UUID.class),new Key(row.getString(2),row.getString(3)),row.getLong(4)),MAX_REVISIONS+1);
        if(revisions.size()>MAX_REVISIONS)throw PrivateResultWire.error(409);
        var byId=new HashMap<UUID,Revision>();
        for(var revision:revisions)byId.put(revision.id(),revision);
        var history=new LinkedHashMap<Revision,List<Revision>>();
        for(var revision:revisions) {
            var key=revision.key();
            var manifest=access.revision(revision.id(),key.indicatorId(),key.spatialUnitId(),revision.generation());
            var dependencies=new LinkedHashSet<Revision>();
            for(var time:manifest.path("targetTimes"))for(var source:time.path("sources")) {
                if(!"INDICATOR".equals(source.path("resourceType").asText()))continue;
                var sourceKey=new Key(source.path("resourceId").asText(),source.path("spatialUnitId").asText());
                var guard=access.guard(sourceKey.indicatorId(),sourceKey.spatialUnitId());
                var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(sourceKey.indicatorId(),sourceKey.spatialUnitId());
                if(join==null || !join.getEntryId().equals(source.path("sourceJoinId").asText()))throw PrivateResultWire.error(409);
                if(guard==null) {
                    if(source.hasNonNull("privateResultRevision")||source.hasNonNull("privateResultGeneration"))throw PrivateResultWire.error(409);
                    continue;
                }
                if(!source.hasNonNull("privateResultRevision")||!source.hasNonNull("privateResultGeneration")
                        ||!join.getEntryId().equals(guard.get("join_entry_id")))throw PrivateResultWire.error(409);
                var dependency=byId.get(UUID.fromString(source.path("privateResultRevision").asText()));
                if(dependency==null||!dependency.key().equals(sourceKey)||dependency.generation()!=source.path("privateResultGeneration").asLong())
                    throw PrivateResultWire.error(409);
                dependencies.add(dependency);
            }
            history.put(revision,List.copyOf(dependencies));
        }
        var depth=new HashMap<Revision,Integer>();
        for(var revision:history.keySet())depth(revision,history,depth,new HashSet<>(),0);
        return history;
    }

    private int depth(Revision revision,Map<Revision,List<Revision>> history,Map<Revision,Integer> known,Set<Revision> visiting,int current) {
        if(current>16||!visiting.add(revision))throw PrivateResultWire.error(409);
        int result=known.getOrDefault(revision,-1);
        if(result==-1) {
            result=0;
            for(var dependency:history.get(revision))result=Math.max(result,1+depth(dependency,history,known,visiting,current+1));
            known.put(revision,result);
        }
        visiting.remove(revision);
        if(result+current>16)throw PrivateResultWire.error(409);
        return result;
    }

    private Target captureTarget(Key key,List<Revision> revisions,AuthInfoProvider provider) {
        var guard=access.guard(key.indicatorId(),key.spatialUnitId());
        var unit=units.findByDatasetId(key.spatialUnitId());
        var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(key.indicatorId(),key.spatialUnitId());
        if(guard==null||unit==null||!Objects.equals(guard.get("join_entry_id"),join==null?null:join.getEntryId()))throw PrivateResultWire.error(409);
        var policy=join==null?indicators.findByDatasetId(key.indicatorId()):join;
        if(provider==null||policy==null||!provider.checkPermissions(policy,join==null?PermissionLevelType.CREATOR:PermissionLevelType.EDITOR)
                ||!provider.checkPermissions(unit,PermissionLevelType.VIEWER))throw PrivateResultWire.error(403);
        String state=(String)guard.get("state");
        var revision=(UUID)guard.get("ACTIVE".equals(state)?"active_revision":"pending_revision");
        long generation=((Number)guard.get("generation")).longValue();
        if(revision==null||revisions.stream().noneMatch(item->revision.equals(item.id())&&generation==item.generation()))throw PrivateResultWire.error(409);
        Storage storage=null;
        if(join==null)access.requireUnusedTarget(key.indicatorId(),unit);
        else {
            if(join.getWmsUrl()!=null||join.getWfsUrl()!=null||join.getDefaultStyleName()!=null)throw PrivateResultWire.error(409);
            storage=storage(join.getIndicatorViewTableName(),unit.getDbTableName());
        }
        return new Target(key,join==null?null:join.getEntryId(),state,generation,revision,(UUID)guard.get("pending_write_id"),
                (String)guard.get("error_code"),revisions.stream().map(Revision::id).toList(),storage,join==null?0:join.getPermissions().size());
    }

    private Storage storage(String view,String geometry) {
        if(view==null||!view.endsWith("_VIEW")||geometry==null||!db.queryForObject("SELECT current_schema()='public'",Boolean.class))
            throw PrivateResultWire.error(409);
        String values=view.substring(0,view.length()-5)+"_VALUES";
        if(geometry.equals(values)||db.queryForObject("SELECT count(*) FROM indicatorspatialunits WHERE indicatorvaluetablename IN (?,?)",Integer.class,view,values)!=1)
            throw PrivateResultWire.error(409);
        long viewOid=relation(view,"v"),valueOid=relation(values,"r");
        var tables=db.queryForList("""
                SELECT DISTINCT n.nspname||'.'||c.relname FROM pg_rewrite r JOIN pg_depend d
                ON d.classid='pg_rewrite'::regclass AND d.objid=r.oid AND d.refclassid='pg_class'::regclass
                JOIN pg_class c ON c.oid=d.refobjid JOIN pg_namespace n ON n.oid=c.relnamespace
                WHERE r.ev_class=?::oid AND c.oid<>?::oid
                """,String.class,viewOid,viewOid);
        if(!Set.copyOf(tables).equals(Set.of("public."+geometry,"public."+values)))throw PrivateResultWire.error(409);
        int dependentViews=db.queryForObject("""
                SELECT count(DISTINCT r.ev_class) FROM pg_depend d JOIN pg_rewrite r
                ON d.classid='pg_rewrite'::regclass AND d.objid=r.oid WHERE d.refclassid='pg_class'::regclass
                AND d.refobjid IN (?::oid,?::oid) AND r.ev_class<>?::oid
                """,Integer.class,viewOid,valueOid,viewOid);
        int foreignKeys=db.queryForObject("SELECT count(*) FROM pg_constraint WHERE confrelid=?::oid OR (conrelid=?::oid AND contype='f')",Integer.class,valueOid,valueOid);
        int registered=db.queryForObject("SELECT count(*) FROM gt_pk_metadata WHERE table_schema='public' AND table_name=?",Integer.class,view);
        int expected=db.queryForObject("""
                SELECT count(*) FROM gt_pk_metadata WHERE table_schema='public' AND table_name=?
                AND pk_column=? AND pk_column_idx=1 AND pk_policy='autogenerated' AND pk_sequence IS NULL
                """,Integer.class,view,KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME);
        if(dependentViews!=0||foreignKeys!=0||registered!=1||expected!=1)throw PrivateResultWire.error(409);
        return new Storage(view,values,viewOid,valueOid);
    }

    private long relation(String name,String kind) {
        var ids=db.queryForList("""
                SELECT c.oid::bigint FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
                WHERE n.nspname='public' AND c.relname=? AND c.relkind::text=? AND pg_get_userbyid(c.relowner)=current_user
                """,Long.class,name,kind);
        if(ids.size()!=1)throw PrivateResultWire.error(409);
        return ids.get(0);
    }

    private void prepare(Target target,UUID ticket) {
        var key=target.key();
        requireCount(1,db.update("""
                UPDATE b3_private_result_guard SET state='BLOCKED',active_revision=NULL,pending_revision=?,pending_write_id=?,error_code=?,updated_at=now()
                WHERE indicator_id=? AND spatial_unit_id=? AND generation=? AND state=?
                AND coalesce(active_revision,pending_revision)=? AND pending_write_id IS NOT DISTINCT FROM ?::uuid
                AND join_entry_id IS NOT DISTINCT FROM ? AND error_code IS NOT DISTINCT FROM ?
                """,target.revisionId(),ticket,PREPARED,key.indicatorId(),key.spatialUnitId(),target.generation(),target.state(),
                target.revisionId(),target.pendingWriteId(),target.joinId(),target.errorCode()));
    }

    private void requirePrepared(Target target,UUID ticket) {
        var key=target.key();
        var guard=access.guard(key.indicatorId(),key.spatialUnitId());
        if(guard==null||!"BLOCKED".equals(guard.get("state"))||!PREPARED.equals(guard.get("error_code"))||!ticket.equals(guard.get("pending_write_id"))
                ||!target.revisionId().equals(guard.get("pending_revision"))||target.generation()!=((Number)guard.get("generation")).longValue()
                ||!Objects.equals(target.joinId(),guard.get("join_entry_id")))throw PrivateResultWire.error(409);
        if(target.storage()!=null) {
            var unit=units.findByDatasetId(key.spatialUnitId());
            var join=joins.findByIndicatorMetadataIdAndSpatialUnitId(key.indicatorId(),key.spatialUnitId());
            if(unit==null||join==null||!target.joinId().equals(join.getEntryId())
                    ||!target.storage().equals(storage(join.getIndicatorViewTableName(),unit.getDbTableName())))throw PrivateResultWire.error(409);
        }
    }

    private void removeStorage(Target target) {
        var storage=target.storage();
        if(storage==null)return;
        db.execute("DROP VIEW public."+quote(storage.view())+" RESTRICT");
        db.execute("DROP TABLE public."+quote(storage.values())+" RESTRICT");
        requireCount(1,db.update("DELETE FROM gt_pk_metadata WHERE table_schema='public' AND table_name=?",storage.view()));
    }

    private void removeBindings(Target target,UUID ticket) {
        var key=target.key();
        requireCount(target.revisions().size(),db.update("DELETE FROM b3_private_result_revision WHERE indicator_id=? AND spatial_unit_id=?",key.indicatorId(),key.spatialUnitId()));
        requireCount(1,db.update("DELETE FROM b3_private_result_guard WHERE indicator_id=? AND spatial_unit_id=? AND pending_write_id=? AND error_code=?",key.indicatorId(),key.spatialUnitId(),ticket,PREPARED));
        if(target.joinId()!=null) {
            requireCount(target.joinPermissions(),db.update("DELETE FROM indicatorspatialunits_permissions WHERE indicatorspatialunit_id=?",target.joinId()));
            requireCount(1,db.update("DELETE FROM indicatorspatialunits WHERE entryid=?",target.joinId()));
        }
    }

    private static void requireCount(int expected,int actual) {
        if(expected!=actual)throw PrivateResultWire.error(409);
    }
    private static String quote(String identifier) {return "\""+identifier.replace("\"","\"\"")+"\"";}
}
