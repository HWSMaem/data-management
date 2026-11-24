package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.scoped.GroupScopedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import de.hsbo.kommonitor.datamanagement.model.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import javax.sql.DataSource;
import java.util.*;

/** Owns the prepare/block/write/verify/activate sequence. The actual value writer
 * is synchronous and supplied by the existing manager; no producer grant bypass. */
@Component
@Transactional(propagation=Propagation.NOT_SUPPORTED)
public class PrivateResultWriteCoordinator {
    private final PrivateResultAccess access;
    private final PrivateResultTransactions transactions;
    private final ProducerAuthentication authentication;
    private final HttpServletRequest request;
    private final Environment environment;
    private final JdbcTemplate db;
    public PrivateResultWriteCoordinator(PrivateResultAccess access,PrivateResultTransactions transactions,ProducerAuthentication authentication,HttpServletRequest request,Environment environment,DataSource source) {
        this.access=access;this.transactions=transactions;this.authentication=authentication;this.request=request;this.environment=environment;this.db=new JdbcTemplate(source);
    }
    @FunctionalInterface public interface Writer {IndicatorSpatialUnitJoinEntity write() throws Exception;}
    public record RecoveryTarget(UUID ticketId,String indicatorId,String spatialUnitId,String spatialUnitName,
            long generation,UUID pendingRevision,Set<String> targetTimes,String actorSubject,String ownerId,List<String> permissions) {}

    private record Recovery(PrivateResultRecoveryFence fence,UUID ticket) {}

    /** The guard stays closed when Prepare commits. This method returns without
     * retaining a Lease, so the external calculation can use normal shared reads. */
    public RecoveryTarget prepareRecovery(PrivateResultRecoveryFence fence,MetadataSpatialUnitsEntity spatial,
            MetadataIndicatorsEntity metadata,IndicatorSpatialUnitJoinEntity join,String actorAuthorization,
            AuthInfoProviderFactory factory,TokenParserFactory parsers) {
        var identity=authentication.authenticateActor(actorAuthorization);
        var actor=PrivateResultWriteContext.actorProvider(identity,factory,parsers);
        String indicator=metadata.getDatasetId(),spatialId=spatial.getDatasetId();
        try(var lease=access.writeLock()) {
            requireRecoverySpatialAccess(spatial,actor);
            var policy=requireTargetPermission(metadata,join,actor);
            var guard=access.guard(indicator,spatialId);
            UUID revision=requireRecoveryGuard(guard);
            String ownerId=requireOwner(policy);
            List<String> permissions=policy.getPermissions().stream().map(permission->permission.getPermissionId()).sorted().toList();
            long generation=((Number)guard.get("generation")).longValue();
            Set<String> times=recoveryTimes(revision,indicator,spatialId,generation);
            UUID ticket=fence.ticket(indicator,spatialId,revision,generation,identity.getSubject());
            fence.requireCurrent();
            lease.verify();
            transactions.prepareRecovery(indicator,spatialId,generation,revision,ticket);
            return new RecoveryTarget(ticket,indicator,spatialId,spatial.getDatasetName(),generation,revision,times,
                    identity.getSubject(),ownerId,permissions);
        }
    }

    public String execute(String indicator,MetadataSpatialUnitsEntity spatial,MetadataIndicatorsEntity metadata,IndicatorSpatialUnitJoinEntity join,IndicatorPUTInputType input,AuthInfoProvider actor,Writer writer) throws Exception {
        return executeInternal(null,indicator,spatial,metadata,join,input,actor,writer,httpContext(input));
    }

    /** Called only by the internal command with fresh actor and producer bearers. */
    public String recover(PrivateResultRecoveryFence fence,UUID ticket,String indicator,MetadataSpatialUnitsEntity spatial,
            MetadataIndicatorsEntity metadata,IndicatorSpatialUnitJoinEntity join,IndicatorPUTInputType input,
            AuthInfoProviderFactory factory,TokenParserFactory parsers,Writer completeReplacement,PrivateResultWriteContext context) throws Exception {
        var recovery=new Recovery(Objects.requireNonNull(fence),Objects.requireNonNull(ticket));
        return executeInternal(recovery,indicator,spatial,metadata,join,input,context.actorProvider(factory,parsers),completeReplacement,context);
    }
    /** Authentication/validation seam shared by the real HTTP and maintenance
     * adapters. It does not write, reserve, or authorize blocked targets. */
    public PrivateResultWriteContext prepare(byte[] original,String authorization,String producerAuthorization) throws java.io.IOException {
        return PrivateResultWriteContext.authenticate(original,new PrivateResultWire(null),authentication,authorization,producerAuthorization);
    }
    private PrivateResultWriteContext httpContext(IndicatorPUTInputType input) throws java.io.IOException {
        if(input.getPrivateResult()==null)throw PrivateResultWire.error(409);
        byte[] bytes;
        Object raw=request.getAttribute(PrivateResultWire.RAW_BYTES);
        if(raw instanceof java.nio.ByteBuffer buffer) {
            var copy=buffer.asReadOnlyBuffer();copy.rewind();bytes=new byte[copy.remaining()];copy.get(bytes);
        } else {
            // Compatibility for existing non-HTTP Java/recovery callers. A tree is
            // not evidence of original transport bytes; it is revalidated here.
            Object body=request.getAttribute(PrivateResultWire.RAW_BODY);
            if(!(body instanceof JsonNode tree))throw PrivateResultWire.error(409);
            bytes=tree.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        var context=prepare(bytes,request.getHeader("Authorization"),request.getHeader("X-Kommonitor-Producer-Authorization"));
        context.requireInput(input);
        return context;
    }
    private String executeInternal(Recovery recovery,String indicator,MetadataSpatialUnitsEntity spatial,MetadataIndicatorsEntity metadata,IndicatorSpatialUnitJoinEntity join,IndicatorPUTInputType input,AuthInfoProvider actor,Writer writer,PrivateResultWriteContext context) throws Exception {
        try(var lease=access.writeLock()) {
            JsonNode body=context.body();
            JsonNode wire=body.path("privateResult");
            String spatialId=spatial.getDatasetId();
            if(!context.actorSubject().equals(wire.path("actorSubject").asText()) || !context.producerId().equals(wire.path("producerId").asText()))throw PrivateResultWire.error(403);
            if(!spatialId.equals(wire.path("targetSpatialUnitId").asText()) || !context.outputDigest(indicator,spatialId).equals(wire.path("outputDigest").asText()))throw PrivateResultWire.error(400);
            if(!Boolean.FALSE.equals(input.getIsPublic()))throw PrivateResultWire.error(409);
            if(recovery!=null)requireRecoverySpatialAccess(spatial,actor);
            RestrictedEntity policy=requireTargetPermission(metadata,join,actor);
            Set<String> stored=new HashSet<>();for(var permission:policy.getPermissions())stored.add(permission.getPermissionId());
            if(input.getPermissions()==null || !stored.equals(new HashSet<>(input.getPermissions())) || !requireOwner(policy).equals(input.getOwnerId()))throw PrivateResultWire.error(409);
            verifyCodeBindings(wire);
            String requestDigest=context.requestDigest();
            var seen=db.queryForList("SELECT * FROM b3_private_result_revision WHERE producer_id=? AND write_id=?::uuid",context.producerId(),wire.path("writeId").asText());
            var guard=access.guard(indicator,spatialId);
            UUID recoveryRevision=recovery==null?null:requireRecoveryGuard(guard);
            if(!seen.isEmpty()) {
                if(recovery!=null)throw PrivateResultWire.error(409);
                if(seen.size()!=1 || !requestDigest.equals(seen.get(0).get("request_digest")) || !indicator.equals(seen.get(0).get("indicator_id")) || !spatialId.equals(seen.get(0).get("spatial_unit_id")) || guard==null || !"ACTIVE".equals(guard.get("state")) || !seen.get(0).get("id").equals(guard.get("active_revision")))throw PrivateResultWire.error(409);
                return indicator;
            }
            long expected=wire.path("expectedGeneration").asLong();
            if(guard==null) {
                if(expected!=0 || join!=null)throw PrivateResultWire.error(409);
                // First binding is per natural target, independent of other levels' timestamps.
                if(db.queryForObject("SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid=? AND spatialunitid=?",Integer.class,indicator,spatialId)!=0)throw PrivateResultWire.error(409);
                access.requireUnusedTarget(indicator,spatial);
            } else if(expected!=((Number)guard.get("generation")).longValue() || (recovery==null&&!"ACTIVE".equals(guard.get("state"))) || (join==null&&(recovery==null||guard.get("join_entry_id")!=null)) || (guard.get("join_entry_id")!=null&&!join.getEntryId().equals(guard.get("join_entry_id"))))throw PrivateResultWire.error(409);
            JsonNode manifest;
            if(recovery==null)manifest=mergeManifest(wire,body,guard,indicator,spatialId);
            else {
                requireRecoveryTicket(recovery,indicator,spatialId,guard,recoveryRevision,expected,context.actorSubject());
                if(!recovery.ticket().toString().equals(wire.path("writeId").asText()))throw PrivateResultWire.error(409);
                Set<String> required=recoveryTimes(recoveryRevision,indicator,spatialId,expected),actual=new HashSet<>();
                for(JsonNode time:wire.path("targetTimes"))actual.add(time.path("timestamp").asText());
                if(!required.equals(actual))throw PrivateResultWire.error(409);
                manifest=mergeManifest(wire,body,null,indicator,spatialId);
            }
            new PrivateResultWire(null).validateManifest(manifest);
            checkAudiences(manifest,actor,policy);
            if(recovery!=null)recovery.fence().requireCurrent();
            lease.verify();
            var pending=recovery==null?transactions.block(indicator,spatialId,wire,manifest,requestDigest,expected)
                    :transactions.blockRecovery(indicator,spatialId,wire,manifest,requestDigest,expected,recoveryRevision,recovery.ticket());
            try {
                context.requireInput(input);
                var written=writer.write();
                context.requireInput(input);
                lease.verify();
                verifyStoredValues(written,body,manifest);
                checkAudiences(manifest,actor,policy);
                if(recovery!=null) {
                    context.requireCurrent();
                    recovery.fence().requireCurrent();
                }
                lease.verify();
                transactions.activate(pending,written.getEntryId());
                return indicator;
            }catch(Exception e){try{transactions.fail(pending);}catch(Exception ignored){}throw PrivateResultWire.error(503);}
        }
    }
    private static RestrictedEntity requireTargetPermission(MetadataIndicatorsEntity metadata,IndicatorSpatialUnitJoinEntity join,AuthInfoProvider actor) {
        RestrictedEntity policy=join==null?metadata:join;
        if(actor==null || !actor.checkPermissions(policy,join==null?PermissionLevelType.CREATOR:PermissionLevelType.EDITOR))throw PrivateResultWire.error(403);
        return policy;
    }
    private static void requireRecoverySpatialAccess(MetadataSpatialUnitsEntity spatial,AuthInfoProvider actor) {
        if(actor==null || !actor.checkPermissions(spatial,PermissionLevelType.VIEWER))throw PrivateResultWire.error(404);
        if(spatial.getDbTableName()==null || spatial.getDbTableName().isBlank())throw PrivateResultWire.error(409);
    }
    private static String requireOwner(RestrictedEntity policy) {
        if(policy.getOwner()==null || policy.getOwner().getOrganizationalUnitId()==null)throw PrivateResultWire.error(409);
        return policy.getOwner().getOrganizationalUnitId();
    }
    private static UUID requireRecoveryGuard(Map<String,Object> guard) {
        if(guard==null || !(guard.get("pending_revision") instanceof UUID revision)
                || !Set.of("BLOCKED","FAILED").contains(guard.get("state")))throw PrivateResultWire.error(409);
        return revision;
    }
    private static void requireRecoveryTicket(Recovery recovery,String indicator,String spatial,Map<String,Object> guard,
            UUID revision,long generation,String actor) {
        if(!PrivateResultTransactions.RECOVERY_PREPARED.equals(guard.get("error_code"))
                || !recovery.ticket().equals(guard.get("pending_write_id"))
                || !recovery.ticket().equals(recovery.fence().ticket(indicator,spatial,revision,generation,actor)))throw PrivateResultWire.error(409);
    }
    private Set<String> recoveryTimes(UUID revision,String indicator,String spatial,long generation) {
        var stored=access.revision(revision,indicator,spatial,generation);
        Set<String> times=new TreeSet<>();
        for(JsonNode time:stored.path("targetTimes"))times.add(time.path("timestamp").asText());
        return Collections.unmodifiableSet(times);
    }
    private void checkAudiences(JsonNode manifest,AuthInfoProvider actor,RestrictedEntity policy) {
        access.requireSources(manifest,actor);
        for(String group:audienceGroups(policy))access.requireSources(manifest,new GroupScopedAuthInfoProvider(group));
    }
    static Set<String> audienceGroups(RestrictedEntity policy) {
        Set<String> groups=new HashSet<>();
        if(policy.getOwner()==null||policy.getOwner().getName()==null)throw PrivateResultWire.error(503);
        groups.add(policy.getOwner().getName());
        for(var permission:policy.getPermissions()) {
            var group=permission.getOrganizationalUnit();if(group==null || group.getName()==null)throw PrivateResultWire.error(503);
            groups.add(group.getName());
        }
        return groups;
    }
    private void verifyCodeBindings(JsonNode wire) {
        String configured=environment.getProperty("DM_PRIVATE_RESULT_CODE_BINDINGS");
        if(configured==null || configured.isBlank())throw PrivateResultWire.error(503);
        try {
            JsonNode configuration=PrivateResultWire.JSON.readTree(configured);
            if(!configuration.isObject() || configured.length()>65536)throw PrivateResultWire.error(503);
            var producers=configuration.fields();
            while(producers.hasNext()) {
                var producer=producers.next();
                if(!Set.of("kommonitor-private-result-pe","kommonitor-private-result-pa").contains(producer.getKey()) || !producer.getValue().isObject() || producer.getValue().isEmpty())throw PrivateResultWire.error(503);
                var bindings=producer.getValue().fields();while(bindings.hasNext()) {
                    var binding=bindings.next();
                    if(binding.getKey().isBlank()||binding.getKey().length()>255||binding.getKey().contains("*")||!binding.getValue().isTextual()||!binding.getValue().asText().matches("[0-9a-f]{64}"))throw PrivateResultWire.error(503);
                }
            }
            JsonNode allowed=configuration.path(wire.path("producerId").asText());
            if(!allowed.isObject() || allowed.isEmpty())throw PrivateResultWire.error(503);
            for(JsonNode code:wire.path("codeBindings"))if(!code.path("sha256").asText().equals(allowed.path(code.path("resourceId").asText()).asText()))throw PrivateResultWire.error(403);
            for(JsonNode time:wire.path("targetTimes"))for(JsonNode source:time.path("sources"))if("PROCESS_SCRIPT".equals(source.path("resourceType").asText())) {
                boolean bound=false;for(JsonNode code:wire.path("codeBindings"))if(code.path("resourceId").equals(source.path("resourceId")))bound=true;
                if(!bound)throw PrivateResultWire.error(400);
            }
        }catch(org.springframework.web.server.ResponseStatusException e){throw e;}catch(Exception e){throw PrivateResultWire.error(503);}
    }
    private JsonNode mergeManifest(JsonNode wire,JsonNode body,Map<String,Object> guard,String indicator,String spatial) {
        var times=new TreeMap<String,JsonNode>();
        JsonNode previous=guard==null?null:access.revision(guard.get("active_revision"),indicator,spatial,null);
        if(previous!=null)for(JsonNode time:previous.path("targetTimes"))times.put(time.path("timestamp").asText(),time.deepCopy());
        Set<String> actual=new HashSet<>();
        for(JsonNode record:body.path("indicatorValues"))for(JsonNode value:record.path("valueMapping"))actual.add(value.path("timestamp").asText());
        Set<String> supplied=new HashSet<>();
        for(JsonNode time:wire.path("targetTimes")) {
            String date=time.path("timestamp").asText();if(!supplied.add(date))throw PrivateResultWire.error(400);
            ObjectNode merged=time.deepCopy();
            if(times.containsKey(date) && !completeTimeReplacement(body,date,guard)) {var sources=merged.putArray("sources");for(JsonNode old:times.get(date).path("sources"))sources.add(old);for(JsonNode fresh:time.path("sources"))if(!contains(sources,fresh))sources.add(fresh);}
            times.put(date,merged);
        }
        if(!actual.equals(supplied))throw PrivateResultWire.error(400);
        ObjectNode manifest=wire.deepCopy();var array=manifest.putArray("targetTimes");times.values().forEach(array::add);
        if(previous!=null) {
            var codes=manifest.putArray("codeBindings");
            for(JsonNode code:previous.path("codeBindings"))codes.add(code);
            for(JsonNode code:wire.path("codeBindings"))if(!contains(codes,code))codes.add(code);
        }
        return manifest;
    }
    private boolean completeTimeReplacement(JsonNode body,String date,Map<String,Object> guard) {
        if(guard==null||guard.get("join_entry_id")==null)return false;
        String view=db.queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE entryid=?",String.class,guard.get("join_entry_id"));
        var tables=db.queryForList("SELECT DISTINCT c.relname FROM pg_class v JOIN pg_namespace n ON n.oid=v.relnamespace JOIN pg_rewrite r ON r.ev_class=v.oid JOIN pg_depend d ON d.objid=r.oid JOIN pg_class c ON c.oid=d.refobjid WHERE n.nspname=current_schema() AND v.relname=? AND c.relkind IN ('r','p') AND right(c.relname,7)='_VALUES'",String.class,view);
        if(tables.size()!=1)throw PrivateResultWire.error(409);
        String table=tables.get(0);
        Set<String> stored=new HashSet<>(db.queryForList("SELECT DISTINCT \"ID\" FROM "+quote(table),String.class));
        Set<String> replaced=new HashSet<>();
        for(JsonNode record:body.path("indicatorValues"))for(JsonNode value:record.path("valueMapping"))if(date.equals(value.path("timestamp").asText()))replaced.add(record.path("spatialReferenceKey").asText());
        return !stored.isEmpty()&&replaced.containsAll(stored);
    }
    private static boolean contains(JsonNode array,JsonNode value){for(JsonNode item:array)if(item.equals(value))return true;return false;}
    private void verifyStoredValues(IndicatorSpatialUnitJoinEntity join,JsonNode body,JsonNode manifest) {
        if(join.getWmsUrl()!=null || join.getWfsUrl()!=null || join.getDefaultStyleName()!=null || join.getIndicatorViewTableName()==null)throw PrivateResultWire.error(503);
        String view=join.getIndicatorViewTableName();
        if(db.queryForObject("SELECT count(*) FROM pg_class WHERE relname=? AND relkind='v'",Integer.class,view)!=1)throw PrivateResultWire.error(503);
        Set<String> columns=new HashSet<>(db.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name=? AND column_name LIKE 'DATE_%'",String.class,view));
        Set<String> expected=new HashSet<>();for(JsonNode time:manifest.path("targetTimes"))expected.add("DATE_"+time.path("timestamp").asText());
        if(!columns.equals(expected))throw PrivateResultWire.error(503);
        for(JsonNode record:body.path("indicatorValues"))for(JsonNode value:record.path("valueMapping")) {
            String column="DATE_"+value.path("timestamp").asText();
            var rows=db.queryForList("SELECT "+quote(column)+" FROM "+quote(view)+" WHERE \"ID\"=?",record.path("spatialReferenceKey").asText());
            if(rows.isEmpty())throw PrivateResultWire.error(503);
            for(var row:rows) {
                Object stored=row.get(column);JsonNode input=value.path("indicatorValue");
                if(input.isNull()?(stored!=null):(input.isNumber()?!(stored instanceof Number n)||Float.compare(n.floatValue(),input.floatValue())!=0:!input.asText().equals(String.valueOf(stored))))throw PrivateResultWire.error(503);
            }
        }
    }
    private static String quote(String id){return "\""+id.replace("\"","\"\"")+"\"";}
}
