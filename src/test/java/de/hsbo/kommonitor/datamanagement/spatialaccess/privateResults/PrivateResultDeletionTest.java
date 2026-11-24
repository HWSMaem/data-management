package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PrivateResultDeletionTest {
    @TempDir Path temporary;
    private final ObjectMapper json=new ObjectMapper();

    @Test void requiresHistoricalClosureAndRollsBackObjectsBeforeSeparateCatalogCleanup() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            ok(h.putPrivate(h.privateBody("2021-01-01",0,501)));
            sql(h,"""
                    INSERT INTO metadataindicators(datasetid,datasetname,displayorder,isheadlineindicator,classificationtype,ispublic,owner_organizationalunitid,lastupdate)
                    VALUES ('B','Dependent B',21,false,0,false,'kommune_a',now());
                    INSERT INTO metadataindicators_permissions VALUES ('B','r7-create-a'),('B','b3-read-more');
                    """);
            for(int generation=0;generation<=1;generation++) {
                var body=h.privateBody("2021-01-01",generation,502+generation);
                wire(body).put("outputDigest",PrivateResultWire.outputDigest(body,"B","b3-circle"));
                ok(h.putPrivate(body,"B"));
            }
            var active=db(h).queryForMap("SELECT join_entry_id,active_revision FROM b3_private_result_guard WHERE indicator_id='N'");
            var historical=(ObjectNode)json.readTree(db(h).queryForObject("SELECT manifest::text FROM b3_private_result_revision WHERE indicator_id='B' AND generation=1",String.class));
            ((ObjectNode)historical.path("targetTimes").get(0).path("sources").get(0)).put("resourceId","N")
                    .put("sourceJoinId",active.get("join_entry_id").toString()).put("privateResultGeneration",1)
                    .put("privateResultRevision",active.get("active_revision").toString());
            db(h).update("UPDATE b3_private_result_revision SET manifest=?::jsonb,manifest_digest=? WHERE indicator_id='B' AND generation=1",
                    historical.toString(),PrivateResultWire.digest(historical));

            Path proof=createProof(h);
            var catalog=mock(OGCWebServiceManager.class);
            var directLayer=new AtomicBoolean(true);
            when(catalog.verifyPrivateResultRemoval(anyString(),eq("N"),eq("b3-circle"))).thenAnswer(call->{
                if(directLayer.get())throw new IOException("synthetic direct layer");
                return true;
            });
            var commands=command(h,catalog,proof);
            var plan=invoke(commands,header("plan-delete"),null).path("plan");
            assertEquals(2,plan.path("targets").size(),plan.toString());
            var explicit=json.createArrayNode();
            explicit.add(json.createObjectNode().put("indicatorId","N").put("spatialUnitId","b3-circle"));
            var delete=header("delete").put("planDigest",plan.path("digest").asText());
            assertEquals(409,invoke(commands,delete,explicit).path("status").asInt());
            explicit.add(json.createObjectNode().put("indicatorId","B").put("spatialUnitId","b3-circle"));
            assertEquals(503,invoke(commands,delete,explicit).path("status").asInt());
            assertEquals(2,count(h,"SELECT count(*) FROM b3_private_result_guard WHERE state='ACTIVE'"));
            directLayer.set(false);

            sql(h,"""
                    CREATE FUNCTION k5_abort_delete() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic rollback'; END; $$;
                    CREATE TRIGGER k5_abort BEFORE DELETE ON indicatorspatialunits FOR EACH ROW EXECUTE FUNCTION k5_abort_delete();
                    """);
            assertEquals(503,invoke(commands,delete,explicit).path("status").asInt());
            assertEquals(2,count(h,"SELECT count(*) FROM b3_private_result_guard WHERE state='BLOCKED' AND error_code='DELETE_PREPARED'"));
            assertEquals(3,count(h,"SELECT count(*) FROM b3_private_result_revision"));
            assertEquals(0,count(h,"SELECT count(*) FROM b3_private_result_catalog_cleanup"));
            assertEquals(2,count(h,"SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid IN ('B','N')"));
            for(var target:plan.path("targets")) {
                assertTrue(tableExists(h,target.path("storage").path("view").asText()));
                assertTrue(tableExists(h,target.path("storage").path("values").asText()));
                assertEquals(1,db(h).queryForObject("SELECT count(*) FROM gt_pk_metadata WHERE table_name=?",Integer.class,target.path("storage").path("view").asText()));
            }
            verify(catalog,never()).removeVerifiedPrivateResult(anyString(),anyString(),anyString());
            sql(h,"DROP TRIGGER k5_abort ON indicatorspatialunits; DROP FUNCTION k5_abort_delete();");
            assertEquals(409,invoke(commands,delete,explicit).path("status").asInt(),"Old active-plan digest may not be replayed");
            var retry=invoke(commands,header("plan-delete"),null).path("plan");
            doAnswer(call->{
                assertEquals(0,count(h,"SELECT count(*) FROM b3_private_result_guard"));
                assertFalse(tableExists(h,call.getArgument(0)));
                throw new IOException("synthetic catalog cleanup failure");
            }).when(catalog).removeVerifiedPrivateResult(anyString(),eq("N"),eq("b3-circle"));
            var result=invoke(commands,delete.put("planDigest",retry.path("digest").asText()),explicit);
            assertEquals(503,result.path("status").asInt(),result.toString());
            assertTrue(result.path("deletion").path("databaseCommitted").asBoolean(),result.toString());
            assertEquals("N",result.path("deletion").path("catalogPending").get(0).path("key").path("indicatorId").asText());
            assertEquals(0,count(h,"SELECT count(*) FROM b3_private_result_revision"));
            assertEquals(0,count(h,"SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid IN ('B','N')"));
            for(var target:plan.path("targets")) {
                assertFalse(tableExists(h,target.path("storage").path("view").asText()));
                assertFalse(tableExists(h,target.path("storage").path("values").asText()));
                assertEquals(0,db(h).queryForObject("SELECT count(*) FROM gt_pk_metadata WHERE table_name=?",Integer.class,target.path("storage").path("view").asText()));
            }
            assertTrue(tableExists(h,"b3_population_VALUES"));
            assertTrue(tableExists(h,"b3_circle_features"));
            assertEquals(2,count(h,"SELECT count(*) FROM metadataindicators WHERE datasetid IN ('B','N')"));

            String view=result.path("deletion").path("catalogPending").get(0).path("view").asText();
            var cleanup=header("cleanup-delete-catalog").put("planDigest",retry.path("digest").asText());
            assertEquals(1,count(h,"SELECT count(*) FROM b3_private_result_catalog_cleanup"));
            var nextProcess=command(h,catalog,proof);
            String quotedView="\"" + view.replace("\"","\"\"") + "\"";
            sql(h,"CREATE TABLE public."+quotedView+" (id integer)");
            assertEquals(503,invoke(nextProcess,cleanup,null).path("status").asInt());
            verify(catalog,times(1)).removeVerifiedPrivateResult(view,"N","b3-circle");
            sql(h,"DROP TABLE public."+quotedView);

            doNothing().when(catalog).removeVerifiedPrivateResult(view,"N","b3-circle");
            var completed=invoke(nextProcess,cleanup,null);
            assertEquals(200,completed.path("status").asInt(),completed.toString());
            assertEquals(0,completed.path("catalogPending").size());
            assertEquals(0,count(h,"SELECT count(*) FROM b3_private_result_catalog_cleanup"));
            assertEquals(200,invoke(nextProcess,cleanup,null).path("status").asInt());
            verify(catalog,times(2)).removeVerifiedPrivateResult(view,"N","b3-circle");
        }
    }

    private Path createProof(PrivateResultHarness h) throws IOException {
        var proof=json.createObjectNode().put("schemaVersion",1).put("reservationId",UUID.randomUUID().toString().replace("-",""))
                .put("writerFenceDigest","4".repeat(64));
        db(h).query("SELECT current_database(),current_schema(),host(inet_server_addr()),inet_server_port()",row->{
            proof.putObject("database").put("name",row.getString(1)).put("schema",row.getString(2))
                    .put("address",row.getString(3)).put("port",row.getInt(4));
        });
        return Files.writeString(temporary.resolve("proof.json"),proof.toString());
    }

    private PrivateResultMaintenanceCommand command(PrivateResultHarness h,OGCWebServiceManager catalog,Path proof) {
        var environment=(MockEnvironment)h.beans.get(Environment.class);
        environment.setProperty("DM_PRIVATE_RESULT_FENCE_FILE",proof.toString());
        var source=(DataSource)h.beans.get(DataSource.class);
        var deletion=new PrivateResultDeletion((PrivateResultAccess)h.beans.get(PrivateResultAccess.class),
                (ProducerAuthentication)h.beans.get(ProducerAuthentication.class),(AuthInfoProviderFactory)h.beans.get(AuthInfoProviderFactory.class),
                (TokenParserFactory)h.beans.get(TokenParserFactory.class),(IndicatorsMetadataRepository)h.beans.get(IndicatorsMetadataRepository.class),
                (IndicatorSpatialUnitsRepository)h.beans.get(IndicatorSpatialUnitsRepository.class),(SpatialUnitsMetadataRepository)h.beans.get(SpatialUnitsMetadataRepository.class),
                catalog,source,h.transactions);
        return new PrivateResultMaintenanceCommand((IndicatorsManager)h.beans.get(IndicatorsManager.class),
                (PrivateResultWriteCoordinator)h.beans.get(PrivateResultWriteCoordinator.class),deletion,source,environment);
    }

    private ObjectNode header(String action) {
        return json.createObjectNode().put("action",action).put("indicatorId","N").put("spatialUnitId","b3-circle")
                .put("actorAuthorization","Bearer actor");
    }
    private JsonNode invoke(PrivateResultMaintenanceCommand commands,ObjectNode header,JsonNode payload) throws IOException {
        var input=(header+"\n"+(payload==null?"":payload.toString())).getBytes(StandardCharsets.UTF_8);
        var output=new ByteArrayOutputStream();
        commands.execute(new ByteArrayInputStream(input),new PrintStream(output));
        String response=output.toString(StandardCharsets.UTF_8);
        assertFalse(response.contains("Bearer"));
        return json.readTree(response.substring("KOMMONITOR_MAINTENANCE_RESULT ".length()));
    }
    private boolean tableExists(PrivateResultHarness h,String name) {
        return db(h).queryForObject("SELECT count(*) FROM pg_class WHERE relname=?",Integer.class,name)==1;
    }
    private int count(PrivateResultHarness h,String sql) {return db(h).queryForObject(sql,Integer.class);}
}
