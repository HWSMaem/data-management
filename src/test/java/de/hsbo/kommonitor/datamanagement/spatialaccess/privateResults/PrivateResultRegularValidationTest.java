package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire;
import de.hsbo.kommonitor.datamanagement.config.JacksonConfig;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPUTInputType;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class PrivateResultRegularValidationTest {
    private com.fasterxml.jackson.databind.node.ObjectNode body()throws Exception {
        try(var stream=getClass().getResourceAsStream("/specs/data-management/private-result-wire-v1.json")){return (com.fasterxml.jackson.databind.node.ObjectNode)new com.fasterxml.jackson.databind.ObjectMapper().readTree(stream).path("cases").get(0).path("body");}
    }
    @Configuration(proxyBeanMethods=false) @Import({JacksonConfig.class,PrivateResultWire.class,Probe.class}) static class WireConfiguration {}
    @RestController static class Probe {
        int effects;
        @PutMapping("/regular-wire") Object accept(@RequestBody IndicatorPUTInputType body){effects++;return java.util.Map.of("accepted",true);}
    }
    @Test void originalPrivateWhitespaceCountsBeforeAnyControllerEffect() throws Exception {
        String base;
        try(var stream=getClass().getResourceAsStream("/specs/data-management/private-result-wire-v1.json")) {
            base=new com.fasterxml.jackson.databind.ObjectMapper().readTree(stream).path("cases").get(0).path("body").toString();
        }
        String oversized=base.replace("\"privateResult\":{","\"privateResult\":{"+" ".repeat(8388608));
        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class,WebMvcAutoConfiguration.class))
            .withUserConfiguration(WireConfiguration.class).run(context->{
                assertNull(context.getStartupFailure());var mvc=MockMvcBuilders.webAppContextSetup(context).build();
                var response=mvc.perform(put("/regular-wire").contentType("application/json").content(oversized.getBytes(java.nio.charset.StandardCharsets.UTF_8))).andReturn().getResponse();
                assertEquals(413,response.getStatus());assertEquals(0,context.getBean(Probe.class).effects);
                var body=new com.fasterxml.jackson.databind.ObjectMapper().readTree(base);
                ((com.fasterxml.jackson.databind.node.ObjectNode)body.path("privateResult")).put("executionId","ä-synthetic");
                String encoded=body.toString();
                int bytes=body.path("privateResult").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                for(int extra:new int[]{0,1}) {
                    String boundary=encoded.replace("\"privateResult\":{","\"privateResult\":{"+" ".repeat(8388608-bytes+extra));
                    var result=mvc.perform(put("/regular-wire").contentType("application/json").content(boundary.getBytes(java.nio.charset.StandardCharsets.UTF_8))).andReturn().getResponse();
                    assertEquals(extra==0?200:413,result.getStatus());
                }
                assertEquals(1,context.getBean(Probe.class).effects);
            });
    }
    @Test void realCalendarAndAggregateManifestLimitsFailClosed()throws Exception {
        var validator=new PrivateResultWire(new org.springframework.mock.web.MockHttpServletRequest());
        var valid=body().path("privateResult").deepCopy();
        var source=(com.fasterxml.jackson.databind.node.ObjectNode)valid.path("targetTimes").get(0).path("sources").get(0);
        source.putObject("date").put("year",2024).put("month",2).put("day",29);validator.validateManifest(valid);
        source.putObject("date").put("year",2023).put("month",2).put("day",29);
        assertEquals(400,assertThrows(PrivateResultWire.PrivateResultException.class,()->validator.validateManifest(valid)).getStatusCode().value());
        for(String limit:java.util.List.of("times","sources","records")) {
            var excessive=(com.fasterxml.jackson.databind.node.ObjectNode)body().path("privateResult");
            var time=excessive.path("targetTimes").get(0).deepCopy();
            if(limit.equals("times")){var times=excessive.putArray("targetTimes");for(int i=0;i<257;i++)times.add(time.deepCopy());}
            if(limit.equals("sources")){var sources=((com.fasterxml.jackson.databind.node.ObjectNode)excessive.path("targetTimes").get(0)).putArray("sources");for(int i=0;i<257;i++)sources.add(time.path("sources").get(0).deepCopy());}
            if(limit.equals("records")){var input=(com.fasterxml.jackson.databind.node.ObjectNode)excessive.path("targetTimes").get(0).path("sources").get(0);var r=input.path("usedRecords").get(0).deepCopy();var records=input.putArray("usedRecords");for(int i=0;i<100001;i++)records.add(r);}
            assertEquals(413,assertThrows(PrivateResultWire.PrivateResultException.class,()->validator.validateManifest(excessive)).getStatusCode().value(),limit);
        }
    }

    @Test void producerConfigurationAndDecodeFailuresHaveBoundedSafeStatuses() {
        var decoder=org.mockito.Mockito.mock(org.springframework.security.oauth2.jwt.JwtDecoder.class);
        var env=new org.springframework.mock.env.MockEnvironment().withProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri","https://issuer.example.test")
            .withProperty("kommonitor.keycloak.client-id","dm").withProperty("keycloak.resource","ignored-fallback")
            .withProperty("DM_PRIVATE_RESULT_PRODUCERS","{\"kommonitor-private-result-pe\":\"producer-sub\"}");
        java.util.function.Function<String,org.springframework.security.oauth2.jwt.Jwt> token=subject->org.springframework.security.oauth2.jwt.Jwt.withTokenValue(subject).header("alg","RS256").issuer("https://issuer.example.test").subject(subject)
            .audience(java.util.List.of("dm")).expiresAt(java.time.Instant.now().plusSeconds(120)).claim("azp",subject.equals("producer-sub")?"kommonitor-private-result-pe":"web")
            .claim("resource_access",java.util.Map.of("dm",java.util.Map.of("roles",java.util.List.of("private-result-producer")))).build();
        org.mockito.Mockito.when(decoder.decode("actor")).thenReturn(token.apply("actor-sub"));org.mockito.Mockito.when(decoder.decode("producer")).thenReturn(token.apply("producer-sub"));
        var auth=new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.ProducerAuthentication(decoder,env);
        assertEquals("actor-sub",auth.authenticate("Bearer actor","Bearer producer").actor().getSubject());
        for(String mapping:java.util.List.of("[]","null","{}","{\"unknown-client\":\"producer-sub\"}","{\"kommonitor-private-result-pe\":\"producer-sub\",\"kommonitor-private-result-pe\":\"other\"}")) {
            env.withProperty("DM_PRIVATE_RESULT_PRODUCERS",mapping);assertEquals(503,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        }
        env.withProperty("DM_PRIVATE_RESULT_PRODUCERS","{\"kommonitor-private-result-pe\":\"producer-sub\"}");
        org.mockito.Mockito.when(decoder.decode("producer")).thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException("synthetic-internal-detail"));
        assertEquals(401,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        org.mockito.Mockito.doThrow(new org.springframework.security.oauth2.jwt.JwtException("synthetic-internal-detail")).when(decoder).decode("producer");
        assertEquals(503,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        for(int status:new int[]{400,401,403,404,409,413,503}) {
            var response=PrivateResultWire.response(PrivateResultWire.error(status));assertEquals(status,response.getStatusCode().value());assertFalse(response.getBody().toString().contains("synthetic-internal-detail"));
        }
    }
}
