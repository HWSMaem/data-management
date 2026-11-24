package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import javax.sql.DataSource;
import java.util.*;

/** Every transition is a distinct proxy transaction, committed before return to the
 * nontransactional orchestrator. No JPA guard instance is ever merged back. */
@Component
public class PrivateResultTransactions {
    private final JdbcTemplate db;
    public PrivateResultTransactions(DataSource dataSource){db=new JdbcTemplate(dataSource);}
    public record Pending(String indicator,String spatial,long generation,UUID revision,UUID writeId){}
    static final String SPATIAL_MAINTENANCE="SPATIAL_MAINTENANCE";
    static final String RECOVERY_PREPARED="RECOVERY_PREPARED";
    public record MaintenanceTarget(String indicator,String spatial,String join,long generation,UUID revision){}

    /** Only guard updates: the suspended caller already owns the global grant lock and the layer row.
     * Reacquiring either here would deadlock with that caller. */
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void prepareMaintenance(List<MaintenanceTarget> targets,UUID ticket) {
        for(var t:targets)if(db.update("UPDATE b3_private_result_guard SET state='BLOCKED',active_revision=null,pending_revision=?,pending_write_id=?,error_code=?,updated_at=now() WHERE indicator_id=? AND spatial_unit_id=? AND join_entry_id=? AND generation=? AND active_revision=? AND state='ACTIVE'",t.revision(),ticket,SPATIAL_MAINTENANCE,t.indicator(),t.spatial(),t.join(),t.generation(),t.revision())!=1)throw PrivateResultWire.error(409);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void restoreMaintenance(List<MaintenanceTarget> targets,UUID ticket) {
        for(var t:targets)if(db.update("UPDATE b3_private_result_guard SET state='ACTIVE',active_revision=?,pending_revision=null,pending_write_id=null,error_code=null,updated_at=now() WHERE indicator_id=? AND spatial_unit_id=? AND join_entry_id=? AND generation=? AND pending_revision=? AND pending_write_id=? AND error_code=? AND state='BLOCKED'",t.revision(),t.indicator(),t.spatial(),t.join(),t.generation(),t.revision(),ticket,SPATIAL_MAINTENANCE)!=1)throw PrivateResultWire.error(409);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void failMaintenance(List<MaintenanceTarget> targets,UUID ticket) {
        for(var t:targets)db.update("UPDATE b3_private_result_guard SET state='FAILED',updated_at=now() WHERE indicator_id=? AND spatial_unit_id=? AND join_entry_id=? AND generation=? AND pending_revision=? AND pending_write_id=? AND error_code=? AND state='BLOCKED'",t.indicator(),t.spatial(),t.join(),t.generation(),t.revision(),ticket,SPATIAL_MAINTENANCE);
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public Pending block(String indicator,String spatial,JsonNode wire,JsonNode manifest,String requestDigest,long expectedGeneration) {
        return blockInternal(indicator,spatial,wire,manifest,requestDigest,expectedGeneration,null,null);
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void prepareRecovery(String indicator,String spatial,long generation,UUID revision,UUID ticket) {
        // A new verified fence can replace an abandoned Prepare without opening
        // the guard. Finalize must still compare the currently stored ticket.
        if(db.update("""
                UPDATE b3_private_result_guard SET pending_write_id=?,error_code=?,updated_at=now()
                WHERE indicator_id=? AND spatial_unit_id=? AND generation=? AND pending_revision=?
                AND state IN ('BLOCKED','FAILED') AND (error_code IS NULL OR error_code IN ('WRITE_UNCERTAIN',?))
                """,ticket,RECOVERY_PREPARED,indicator,spatial,generation,revision,RECOVERY_PREPARED)!=1)
            throw PrivateResultWire.error(409);
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public Pending blockRecovery(String indicator,String spatial,JsonNode wire,JsonNode manifest,String requestDigest,long expectedGeneration,UUID expectedPending,UUID ticket) {
        return blockInternal(indicator,spatial,wire,manifest,requestDigest,expectedGeneration,Objects.requireNonNull(expectedPending),Objects.requireNonNull(ticket));
    }
    private Pending blockInternal(String indicator,String spatial,JsonNode wire,JsonNode manifest,String requestDigest,long expectedGeneration,UUID recovery,UUID ticket) {
        UUID revision=UUID.randomUUID(),writeId=UUID.fromString(wire.path("writeId").asText());
        long generation=Math.addExact(expectedGeneration,1);
        if(expectedGeneration==0) {
            if(recovery!=null)throw PrivateResultWire.error(409);
            db.update("INSERT INTO b3_private_result_guard(indicator_id,spatial_unit_id,policy,state,generation,pending_write_id,pending_revision,updated_at) VALUES (?,?,'PRIVATE_SOURCE_BOUND','BLOCKED',?,?,?,now())",indicator,spatial,generation,writeId,revision);
        } else if(recovery==null) {
            if(db.update("UPDATE b3_private_result_guard SET state='BLOCKED',generation=?,active_revision=null,pending_write_id=?,pending_revision=?,updated_at=now(),error_code=null WHERE indicator_id=? AND spatial_unit_id=? AND state='ACTIVE' AND generation=?",generation,writeId,revision,indicator,spatial,expectedGeneration)!=1)throw PrivateResultWire.error(409);
        } else if(db.update("UPDATE b3_private_result_guard SET state='BLOCKED',generation=?,active_revision=null,pending_write_id=?,pending_revision=?,updated_at=now(),error_code=null WHERE indicator_id=? AND spatial_unit_id=? AND state IN ('BLOCKED','FAILED') AND generation=? AND pending_revision=? AND error_code=? AND pending_write_id=?",generation,writeId,revision,indicator,spatial,expectedGeneration,recovery,RECOVERY_PREPARED,ticket)!=1)throw PrivateResultWire.error(409);
        db.update("INSERT INTO b3_private_result_revision(id,indicator_id,spatial_unit_id,generation,producer_id,actor_subject,execution_id,execution_type,write_id,request_digest,manifest,manifest_digest,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?::jsonb,?,now())",revision,indicator,spatial,generation,wire.path("producerId").asText(),wire.path("actorSubject").asText(),wire.path("executionId").asText(),wire.path("executionType").asText(),writeId,requestDigest,PrivateResultWire.canonical(manifest),PrivateResultWire.digest(manifest));
        return new Pending(indicator,spatial,generation,revision,writeId);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void activate(Pending pending,String joinEntryId) {
        if(db.update("UPDATE b3_private_result_guard SET state='ACTIVE',join_entry_id=?,active_revision=?,pending_write_id=null,pending_revision=null,updated_at=now(),error_code=null WHERE indicator_id=? AND spatial_unit_id=? AND generation=? AND state='BLOCKED' AND pending_write_id=? AND pending_revision=? AND error_code IS NULL",joinEntryId,pending.revision(),pending.indicator(),pending.spatial(),pending.generation(),pending.writeId(),pending.revision())!=1)throw PrivateResultWire.error(409);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void fail(Pending pending) {
        db.update("UPDATE b3_private_result_guard SET state='FAILED',active_revision=null,updated_at=now(),error_code='WRITE_UNCERTAIN' WHERE indicator_id=? AND spatial_unit_id=? AND generation=? AND pending_revision=? AND pending_write_id=? AND error_code IS NULL AND state='BLOCKED'",pending.indicator(),pending.spatial(),pending.generation(),pending.revision(),pending.writeId());
    }
}
