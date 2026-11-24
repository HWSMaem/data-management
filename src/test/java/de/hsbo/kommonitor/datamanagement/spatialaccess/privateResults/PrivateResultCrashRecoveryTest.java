package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.LogicalOgcResource;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrivateResultCrashRecoveryTest {
    private final ObjectMapper json=new ObjectMapper();
    @Test void realProcessCrashesRemainClosedAfterRestartAndRequireBoundFullRecovery() throws Exception {
        Path evidence=Path.of(System.getProperty("r7.evidence.directory","target/private-result-recovery"));Files.createDirectories(evidence);
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();assertEquals(200,h.putPrivate(h.privateBody("2021-01-01",0,30)).getResponse().getStatus());
            String url;try(var c=h.database.connection()){url=c.getMetaData().getURL();}
            var before=body(h,1,31,200);Process untouched=launch(evidence,url,"before-block",before);
            assertTrue(untouched.waitFor(25,TimeUnit.SECONDS));assertEquals(40,untouched.exitValue());
            assertEquals("ACTIVE",guard(h).get("state"));
            long generation=1;
            for(String phase:List.of("before-write","after-write")) {
                var write=body(h,generation,(int)(40+generation),999);
                Process crashed=launch(evidence,url,phase,write);
                assertTrue(crashed.waitFor(25,TimeUnit.SECONDS));assertEquals(phase.equals("before-write")?41:42,crashed.exitValue());
                var guard=guard(h);assertEquals("BLOCKED",guard.get("state"));generation++;
                assertEquals(generation,((Number)guard.get("generation")).longValue());
                assertClosed(h);
                h.writerPrincipal();assertEquals(409,h.putPrivate(write).getResponse().getStatus(),"HTTP retry cannot activate BLOCKED");
                Process restart=launch(evidence,url,"restart-read",write);
                assertTrue(restart.waitFor(25,TimeUnit.SECONDS));assertEquals(0,restart.exitValue());
                assertTrue(Files.readString(evidence.resolve("restart-read-"+write.path("privateResult").path("writeId").asText()+".log")).contains("RESTART_CLOSED=404"));
                Path proof=evidence.resolve("fence-"+phase+".json").toAbsolutePath();
                var proofBody=proof(h,proof);
                h.writerPrincipal();
                var prepare=commandHeader("prepare");
                assertEquals(409,command(h,prepare.deepCopy().put("writersStopped",true),null).path("status").asInt());
                var noSpatialAccess=org.mockito.Mockito.mock(AuthInfoProvider.class,org.mockito.AdditionalAnswers.delegatesTo(h.provider));
                org.mockito.Mockito.doReturn(false).when(noSpatialAccess).checkPermissions(
                        org.mockito.ArgumentMatchers.any(MetadataSpatialUnitsEntity.class),org.mockito.ArgumentMatchers.eq(PermissionLevelType.VIEWER));
                h.threadProvider.set(noSpatialAccess);
                assertEquals(404,command(h,prepare,null).path("status").asInt());
                h.writerPrincipal();
                assertEquals(guard.get("pending_write_id"),guard(h).get("pending_write_id"));
                var prepared=command(h,prepare,null);
                assertEquals(200,prepared.path("status").asInt(),prepared.toString());
                var target=prepared.path("target");
                var ticket=target.path("ticketId").asText();
                assertEquals(generation,target.path("generation").asLong());
                assertEquals(guard.get("pending_revision").toString(),target.path("pendingRevision").asText());
                assertEquals("2021-01-01",target.path("targetTimes").get(0).asText());
                assertEquals(ticket,guard(h).get("pending_write_id").toString());
                assertEquals(ticket,command(h,prepare,null).path("target").path("ticketId").asText());
                assertClosed(h);
                // This is a fresh complete calculation from actual current sources,
                // not reuse of the possibly damaged target bytes.
                float recomputed;
                try(var c=h.database.connection();var s=c.createStatement()) {
                    try(var lock=s.executeQuery("SELECT pg_try_advisory_lock_shared(17321,7001)")) {
                        assertTrue(lock.next()&&lock.getBoolean(1),"Prepare must release the exclusive lease before source reads");
                    }
                    try(var r=s.executeQuery("SELECT sum(\"DATE_2021-01-01\") FROM \"b3_population_VALUES\" WHERE \"ID\" IN ('SR1','SR2')")) {
                        r.next();recomputed=r.getFloat(1);
                    }
                }
                assertEquals(100,recomputed);
                var recovered=body(h,generation,(int)(70+generation),recomputed);
                h.writerPrincipal();
                var finalize=commandHeader("finalize").put("producerAuthorization","Bearer producer");
                finalize.put("ticketId",ticket);
                assertEquals(409,command(h,finalize,recovered).path("status").asInt(),"An ordinary PUT body is not a recovery body");
                ((ObjectNode)recovered.path("privateResult")).put("writeId",ticket);
                assertEquals(409,command(h,finalize.put("ticketId",UUID.randomUUID().toString()),recovered).path("status").asInt());
                finalize.put("ticketId",ticket);
                var renewedProof=proofBody.deepCopy().put("writerFenceDigest","b".repeat(64));
                Files.writeString(proof,renewedProof.toString());
                assertEquals(409,command(h,finalize,recovered).path("status").asInt());
                assertEquals(ticket,guard(h).get("pending_write_id").toString());
                var renewedPrepare=command(h,prepare,null);
                assertEquals(200,renewedPrepare.path("status").asInt(),renewedPrepare.toString());
                String replacement=renewedPrepare.path("target").path("ticketId").asText();
                assertNotEquals(ticket,replacement);
                Files.writeString(proof,proofBody.toString());
                assertEquals(409,command(h,finalize,recovered).path("status").asInt());
                Files.writeString(proof,renewedProof.toString());
                finalize.put("ticketId",replacement);
                ((ObjectNode)recovered.path("privateResult")).put("writeId",replacement);
                try(var c=h.database.connection();var s=c.createStatement()) {
                    assertEquals(1,s.executeUpdate("DELETE FROM b3_spatial_access_grant_feature WHERE grant_id='11111111-1111-1111-1111-111111111111' AND feature_id='SR2'"));
                    assertEquals(403,command(h,finalize,recovered).path("status").asInt());
                    assertEquals(replacement,guard(h).get("pending_write_id").toString());
                    s.executeUpdate("INSERT INTO b3_spatial_access_grant_feature VALUES ('11111111-1111-1111-1111-111111111111','SR2')");
                }
                var catalog=(OGCWebServiceManager)h.beans.get(OGCWebServiceManager.class);
                var layer=new LogicalOgcResource(ResourceTypeEnum.INDICATOR,"N","b3-circle",false);
                when(catalog.logicalPublicationEnabled()).thenReturn(true);
                when(catalog.publishLogicalLayer(anyString(),anyString(),eq(layer),any())).thenAnswer(invocation->{
                    assertEquals("ACTIVE",guard(h).get("state"));
                    try(var connection=h.database.connection();var statement=connection.createStatement();
                            var row=statement.executeQuery("SELECT pg_try_advisory_lock(17321,7001)")) {
                        assertTrue(row.next()&&row.getBoolean(1),"Publication must follow physical lease release");
                    }
                    return true;
                });
                assertEquals(200,command(h,finalize,recovered).path("status").asInt());
                verify(catalog).publishLogicalLayer(anyString(),anyString(),eq(layer),any());
                clearInvocations(catalog);
                when(catalog.logicalPublicationEnabled()).thenReturn(false);
                generation++;assertEquals("ACTIVE",guard(h).get("state"));assertEquals(generation,((Number)guard(h).get("generation")).longValue());
                new TransactionTemplate(h.transactions).execute(status->{
                    try {String result=((IndicatorsManager)h.beans.get(IndicatorsManager.class)).getValidIndicatorFeatures("N","b3-circle",java.math.BigDecimal.valueOf(2021),java.math.BigDecimal.ONE,java.math.BigDecimal.ONE,"original",h.provider);assertTrue(result.contains("100.0"));return null;}
                    catch(Exception e){throw new IllegalStateException(e);}
                });
            }
        }
    }
    private ObjectNode proof(PrivateResultHarness h,Path path) throws Exception {
        var proof=json.createObjectNode().put("schemaVersion",1).put("reservationId",UUID.randomUUID().toString().replace("-",""))
                .put("writerFenceDigest","a".repeat(64));
        try(var c=h.database.connection();var s=c.createStatement();var row=s.executeQuery("SELECT current_database(),current_schema(),host(inet_server_addr()),inet_server_port()")) {
            assertTrue(row.next());
            proof.putObject("database").put("name",row.getString(1)).put("schema",row.getString(2)).put("address",row.getString(3)).put("port",row.getInt(4));
        }
        Files.writeString(path,proof.toString());
        ((org.springframework.mock.env.MockEnvironment)h.beans.get(org.springframework.core.env.Environment.class))
                .withProperty("DM_PRIVATE_RESULT_FENCE_FILE",path.toString());
        return proof;
    }
    private ObjectNode commandHeader(String action) {
        return json.createObjectNode().put("action",action).put("indicatorId","N").put("spatialUnitId","b3-circle")
                .put("actorAuthorization","Bearer actor");
    }
    private JsonNode command(PrivateResultHarness h,ObjectNode header,JsonNode body) throws IOException {
        var command=new PrivateResultMaintenanceCommand((IndicatorsManager)h.beans.get(IndicatorsManager.class),
                (PrivateResultWriteCoordinator)h.beans.get(PrivateResultWriteCoordinator.class),
                org.mockito.Mockito.mock(PrivateResultDeletion.class),
                (javax.sql.DataSource)h.beans.get(javax.sql.DataSource.class),
                (org.springframework.core.env.Environment)h.beans.get(org.springframework.core.env.Environment.class));
        var bytes=new ByteArrayOutputStream();
        String input=header+"\n"+(body==null?"":body.toString());
        int exit=command.execute(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),new PrintStream(bytes,true,StandardCharsets.UTF_8));
        String output=bytes.toString(StandardCharsets.UTF_8);
        assertFalse(output.contains("Bearer"));
        var result=json.readTree(output.substring("KOMMONITOR_MAINTENANCE_RESULT ".length()));
        assertEquals(result.path("status").asInt()==200?0:1,exit);
        return result;
    }
    private ObjectNode body(PrivateResultHarness h,long gen,int id,float value)throws Exception {
        var body=h.privateBody("2021-01-01",gen,id);((ObjectNode)body.path("indicatorValues").get(0).path("valueMapping").get(0)).put("indicatorValue",value);
        ((ObjectNode)body.path("privateResult")).put("outputDigest",PrivateResultWire.outputDigest(body,"N","b3-circle"));return body;
    }
    private Process launch(Path directory,String url,String phase,JsonNode body)throws Exception {
        String name=phase+"-"+body.path("privateResult").path("writeId").asText();Path input=directory.resolve(name+".json");Files.writeString(input,body.toString());
        String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        Files.writeString(directory.resolve("classpath.txt"),classpath);
        Path arguments=directory.resolve(name+".args");
        Files.writeString(arguments,"-cp\n\""+classpath.replace('\\','/')+"\"\n"+PrivateResultCrashWriter.class.getName()+"\n\""+url+"\"\n"+phase+"\n\""+input.toString().replace('\\','/')+"\"\n");
        return new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"@"+arguments).redirectErrorStream(true).redirectOutput(directory.resolve(name+".log").toFile()).start();
    }
    private Map<String,Object> guard(PrivateResultHarness h) {return ((PrivateResultAccess)h.beans.get(PrivateResultAccess.class)).guard("N","b3-circle");}
    private void assertClosed(PrivateResultHarness h) {
        for(String group:List.of("kommune_a","weitere")) {
            h.principal(group);
            new TransactionTemplate(h.transactions).execute(status->{
                    try {var result=h.mvc.perform(MockMvcRequestBuilders.get("/management/indicators/N/b3-circle/2021/1/1").param("simplifyGeometries","original")).andReturn();assertEquals(404,result.getResponse().getStatus());status.setRollbackOnly();return null;}
                catch(Exception e){throw new IllegalStateException(e);}
            });
        }
    }
}
