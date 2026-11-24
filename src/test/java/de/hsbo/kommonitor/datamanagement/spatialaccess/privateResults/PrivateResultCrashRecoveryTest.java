package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPUTInputType;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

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
                var permit=PrivateResultWriteCoordinator.RecoveryPermit.observeStoppedWriters("N","b3-circle",(UUID)guard.get("pending_revision"),generation,List.of(crashed,restart));
                Files.writeString(evidence.resolve("exit-"+phase+".json"),json.writeValueAsString(permit.evidence().stream().map(e->Map.of("pid",e.pid(),"exitCode",e.exitCode(),"observedAt",e.observedAt().toString())).toList()));
                // This is a fresh complete calculation from actual current sources,
                // not reuse of the possibly damaged target bytes.
                float recomputed;
                try(var c=h.database.connection();var s=c.createStatement();var r=s.executeQuery("SELECT sum(\"DATE_2021-01-01\") FROM \"b3_population_VALUES\" WHERE \"ID\" IN ('SR1','SR2')")){r.next();recomputed=r.getFloat(1);}
                assertEquals(100,recomputed);
                var recovered=body(h,generation,(int)(70+generation),recomputed);
                h.writerPrincipal();
                ((jakarta.servlet.http.HttpServletRequest)h.beans.get(jakarta.servlet.http.HttpServletRequest.class)).setAttribute(PrivateResultWire.RAW_BODY,recovered);
                var input=tools.jackson.databind.json.JsonMapper.builder().addMixIn(de.hsbo.kommonitor.datamanagement.model.IndicatorPOSTInputTypeIndicatorValues.class,de.hsbo.kommonitor.datamanagement.config.JacksonConfig.IndicatorPOSTInputTypeIndicatorValuesMixin.class).build().readValue(recovered.toString(),IndicatorPUTInputType.class);
                ((IndicatorsManager)h.beans.get(IndicatorsManager.class)).recoverPrivateResult(permit,input,"N");
                generation++;assertEquals("ACTIVE",guard(h).get("state"));assertEquals(generation,((Number)guard(h).get("generation")).longValue());
                new TransactionTemplate(h.transactions).execute(status->{
                    try {String result=((IndicatorsManager)h.beans.get(IndicatorsManager.class)).getValidIndicatorFeatures("N","b3-circle",java.math.BigDecimal.valueOf(2021),java.math.BigDecimal.ONE,java.math.BigDecimal.ONE,"original",h.provider);assertTrue(result.contains("100.0"));return null;}
                    catch(Exception e){throw new IllegalStateException(e);}
                });
            }
        }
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
