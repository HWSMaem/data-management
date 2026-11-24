package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import org.geotools.jdbc.JDBCDataStore;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Reads only from stdin. The operator proof comes from protected runtime
 * configuration, never from the operation input. There is no HTTP adapter. */
@Component
@Profile("internal-maintenance")
public class PrivateResultMaintenanceCommand {
    private static final Set<String> PREPARE_FIELDS=Set.of("action","indicatorId","spatialUnitId","actorAuthorization");
    private static final Set<String> FINALIZE_FIELDS=Set.of("action","indicatorId","spatialUnitId","actorAuthorization","producerAuthorization","ticketId");
    private static final Set<String> DELETE_FIELDS=Set.of("action","indicatorId","spatialUnitId","actorAuthorization","planDigest");
    private static final Set<String> TARGET_FIELDS=Set.of("indicatorId","spatialUnitId");
    private static final int MAX_HEADER_BYTES=32768;

    private final IndicatorsManager indicators;
    private final PrivateResultWriteCoordinator writes;
    private final PrivateResultDeletion deletion;
    private final DataSource dataSource;
    private final Environment environment;

    public PrivateResultMaintenanceCommand(IndicatorsManager indicators,PrivateResultWriteCoordinator writes,PrivateResultDeletion deletion,
            DataSource dataSource,Environment environment) {
        this.indicators=indicators;
        this.writes=writes;
        this.deletion=deletion;
        this.dataSource=dataSource;
        this.environment=environment;
    }

    public int execute(InputStream input,PrintStream output) {
        var response=PrivateResultWire.JSON.createObjectNode();
        try {
            run(new BufferedInputStream(input),response);
            if(!response.has("status"))response.put("status",200);
        } catch(PrivateResultWire.PrivateResultException failure) {
            response.put("status",failure.getStatusCode().value());
        } catch(Exception failure) {
            // Parsing and transport failures may contain bearer input. No raw exception escapes.
            response.put("status",503);
        }
        output.writeBytes(("KOMMONITOR_MAINTENANCE_RESULT "+response+"\n").getBytes(StandardCharsets.UTF_8));
        output.flush();
        return response.path("status").asInt()==200?0:1;
    }

    private void run(InputStream input,ObjectNode response) throws Exception {
        var header=readHeader(input);
        var action=PrivateResultRecoveryFence.text(header,"action");
        PrivateResultRecoveryFence.requireFields(header,switch(action) {
            case "prepare","plan-delete" -> PREPARE_FIELDS;
            case "finalize" -> FINALIZE_FIELDS;
            case "delete","cleanup-delete-catalog" -> DELETE_FIELDS;
            default -> throw PrivateResultWire.error(400);
        });
        var indicatorId=identifier(header,"indicatorId");
        var spatialId=identifier(header,"spatialUnitId");
        var actor=PrivateResultRecoveryFence.text(header,"actorAuthorization");
        switch(action) {
            case "prepare" -> {
                if(input.read()!=-1)throw PrivateResultWire.error(400);
                var target=indicators.preparePrivateResultRecovery(fence(),indicatorId,spatialId,actor);
                response.set("target",PrivateResultWire.JSON.valueToTree(target));
            }
            case "finalize" -> {
                UUID ticket=readTicket(header);
                var producer=PrivateResultRecoveryFence.text(header,"producerAuthorization");
                var context=writes.prepare(input.readAllBytes(),actor,producer);
                response.put("indicatorId",indicators.recoverPrivateResult(fence(),ticket,indicatorId,spatialId,context));
            }
            case "plan-delete" -> {
                if(input.read()!=-1)throw PrivateResultWire.error(400);
                response.set("plan",PrivateResultWire.JSON.valueToTree(deletion.plan(fence(),new PrivateResultDeletion.Key(indicatorId,spatialId),actor)));
            }
            case "delete" -> {
                String digest=PrivateResultRecoveryFence.text(header,"planDigest");
                if(!digest.matches("[a-f0-9]{64}"))throw PrivateResultWire.error(400);
                var expected=readDeletionTargets(input);
                var result=deletion.delete(fence(),new PrivateResultDeletion.Key(indicatorId,spatialId),actor,digest,expected);
                response.set("deletion",PrivateResultWire.JSON.valueToTree(result));
                if(!result.catalogPending().isEmpty())response.put("status",503);
            }
            case "cleanup-delete-catalog" -> {
                String digest=PrivateResultRecoveryFence.text(header,"planDigest");
                if(!digest.matches("[a-f0-9]{64}")||input.read()!=-1)throw PrivateResultWire.error(400);
                var pending=deletion.retryCatalog(fence(),new PrivateResultDeletion.Key(indicatorId,spatialId),actor,digest);
                response.set("catalogPending",PrivateResultWire.JSON.valueToTree(pending));
                if(!pending.isEmpty())response.put("status",503);
            }
        }
    }

    private static Set<PrivateResultDeletion.Key> readDeletionTargets(InputStream input) throws IOException {
        // 4096 target keys with two bounded identifiers, including JSON escapes.
        var bytes=input.readNBytes(16_777_217);
        if(bytes.length>16_777_216)throw PrivateResultWire.error(413);
        JsonNode targets=readJson(bytes);
        if(targets==null||!targets.isArray()||targets.isEmpty()||targets.size()>4096)throw PrivateResultWire.error(400);
        var expected=new HashSet<PrivateResultDeletion.Key>();
        for(var item:targets) {
            PrivateResultRecoveryFence.requireFields(item,TARGET_FIELDS);
            if(!expected.add(new PrivateResultDeletion.Key(identifier(item,"indicatorId"),identifier(item,"spatialUnitId"))))
                throw PrivateResultWire.error(400);
        }
        return expected;
    }

    private static JsonNode readHeader(InputStream input) throws IOException {
        var bytes=new ByteArrayOutputStream();
        for(int next=input.read();next!='\n';next=input.read()) {
            if(next<0||bytes.size()==MAX_HEADER_BYTES)throw PrivateResultWire.error(400);
            bytes.write(next);
        }
        return readJson(bytes.toByteArray());
    }

    private static JsonNode readJson(byte[] bytes) {
        try {
            return PrivateResultWire.JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(bytes);
        } catch(IOException failure) {
            throw PrivateResultWire.error(400);
        }
    }

    private static String identifier(JsonNode header,String field) {
        String value=PrivateResultRecoveryFence.text(header,field);
        if(value.length()>255)throw PrivateResultWire.error(400);
        return value;
    }

    private static UUID readTicket(JsonNode header) {
        String value=PrivateResultRecoveryFence.text(header,"ticketId");
        try {
            UUID ticket=UUID.fromString(value);
            if(ticket.toString().equals(value))return ticket;
        } catch(IllegalArgumentException ignored) {
            // Also reject shortened or noncanonical UUID representations.
        }
        throw PrivateResultWire.error(400);
    }

    private PrivateResultRecoveryFence fence() throws Exception {
        String proofFile=environment.getProperty("DM_PRIVATE_RESULT_FENCE_FILE");
        if(proofFile==null || proofFile.isBlank())throw PrivateResultWire.error(409);
        try(var source=dataSource.getConnection();var direct=DatabaseHelperUtil.getJdbcConnection()) {
            var fence=PrivateResultRecoveryFence.open(Path.of(proofFile),source);
            fence.verifyDatabase(direct);
            var store=DatabaseHelperUtil.getPostGisDataStore();
            try {
                if(!(store instanceof JDBCDataStore jdbc))throw PrivateResultWire.error(503);
                try(var geo=jdbc.getDataSource().getConnection()) {fence.verifyDatabase(geo);}
            } finally {if(store!=null)store.dispose();}
            return fence;
        }
    }
}
