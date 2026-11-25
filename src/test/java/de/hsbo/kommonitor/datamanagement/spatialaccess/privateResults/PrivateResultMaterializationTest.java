package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.LogicalOgcResource;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.config.JacksonConfig;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPUTInputType;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class PrivateResultMaterializationTest {
    private static final ObjectMapper JSON=new ObjectMapper();
    private JsonNode vectors() throws Exception {try(var input=getClass().getResourceAsStream("/specs/data-management/private-result-wire-v1.json")){return JSON.readTree(input);}}
    @Test void actualPrivatePutUsesRealGeoToolsAndRejectsTamperingBeforeAnyValueWrite() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            var ogc = (OGCWebServiceManager) h.beans.get(OGCWebServiceManager.class);
            var resource = new LogicalOgcResource(ResourceTypeEnum.INDICATOR, "N", "b3-circle", false);
            when(ogc.logicalPublicationEnabled()).thenReturn(true);
            when(ogc.publishLogicalLayer(anyString(), anyString(), eq(resource), any())).thenReturn(true);
            var first=h.privateBody("2021-01-01",0,10);
            var response=h.putPrivate(first).getResponse();assertEquals(200,response.getStatus(),response.getContentAsString());
            var second=h.privateBody("2024-01-01",1,11);
            response=h.putPrivate(second).getResponse();assertEquals(200,response.getStatus(),response.getContentAsString());
            assertEquals(200,h.putPrivate(second).getResponse().getStatus(),"Exact completed write is idempotent");
            var wrong=second.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)wrong.path("indicatorValues").get(0).path("valueMapping").get(0)).put("indicatorValue",999);
            assertEquals(400,h.putPrivate(wrong).getResponse().getStatus());
            ((com.fasterxml.jackson.databind.node.ObjectNode)wrong.path("privateResult")).put("outputDigest",PrivateResultWire.outputDigest(wrong,"N","b3-circle"));
            assertEquals(409,h.putPrivate(wrong).getResponse().getStatus(),"Same writeId cannot bind changed content");
            var stale=h.privateBody("2024-01-01",1,12);assertEquals(409,h.putPrivate(stale).getResponse().getStatus());
            try(var c=h.database.connection();var s=c.createStatement();var r=s.executeQuery("SELECT state,generation FROM b3_private_result_guard WHERE indicator_id='N'")) {assertTrue(r.next());assertEquals("ACTIVE",r.getString(1));assertEquals(2,r.getLong(2));}
            verify(ogc, times(3)).logicalPublicationEnabled();
            verify(ogc, times(3)).publishLogicalLayer(anyString(), anyString(), eq(resource), any());
            verifyNoMoreInteractions(ogc);
        }
    }
    @Test void canonicalizerMatchesAllSharedLiteralVectors() throws Exception {
        var fixtures=vectors();
        for(JsonNode vector:fixtures.path("rfc8785Vectors")) {
            JsonNode data=JSON.readTree(vector.path("inputJson").asText());
            assertEquals(vector.path("canonicalUtf8").asText(),PrivateResultWire.canonical(data),vector.path("id").asText());
            assertEquals(vector.path("sha256").asText(),PrivateResultWire.digest(data));
        }
        for(JsonNode vector:fixtures.path("outputDigestVectors")) {
            JsonNode body=null;for(JsonNode c:fixtures.path("cases"))if(c.path("id").equals(vector.path("caseId")))body=c.path("body");
            assertNotNull(body);assertEquals(vector.path("sha256").asText(),PrivateResultWire.outputDigest(body,"T","K"));
        }
    }
    @Test void actualBootHttpDecoderRejectsEveryClosedSchemaCaseBeforeControllerEffect() throws Exception {
        JsonNode fixtures=vectors();
        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class,WebMvcAutoConfiguration.class))
            .withUserConfiguration(WireConfiguration.class).run(context->{
                assertNull(context.getStartupFailure());var mvc=MockMvcBuilders.webAppContextSetup(context).build();
                int accepted=0;var controller=context.getBean(WireController.class);
                for(JsonNode c:fixtures.path("cases")) {
                    int before=controller.effects;
                    var response=mvc.perform(put("/wire").contentType(MediaType.APPLICATION_JSON).content(c.path("body").toString())).andReturn().getResponse();
                    if(c.path("schemaValid").asBoolean()) {assertEquals(200,response.getStatus(),c.path("id").asText());accepted++;}
                    else {assertEquals(400,response.getStatus(),c.path("id").asText());assertEquals(before,controller.effects,"No effect on invalid wire");}
                }
                assertEquals(accepted,controller.effects);
                mvc.perform(put("/wire").contentType(MediaType.APPLICATION_JSON).content("{\"applicableSpatialUnit\":\"K\",\"indicatorValues\":[],\"legacyUnknown\":true}")).andReturn();
            });
    }
    @Configuration(proxyBeanMethods=false) @Import({JacksonConfig.class,PrivateResultWire.class,WireController.class}) static class WireConfiguration {}
    @RestController static class WireController {
        int effects;
        @PutMapping("/wire") Object accept(@RequestBody IndicatorPUTInputType data){effects++;return Map.of("accepted",true);}
    }
    @Test void producerAndActorAreIndependentlyDecodedAndProducerClaimsStaySeparate() {
        var decoder=mock(JwtDecoder.class);
        var env=new MockEnvironment().withProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri","https://issuer.example.test")
                .withProperty("keycloak.resource","dm").withProperty("DM_PRIVATE_RESULT_PRODUCERS","{\"kommonitor-private-result-pe\":\"service-account-pe\"}");
        var normal=jwt("actor","person","web",List.of("dm"),Instant.now().plusSeconds(60));
        var producer=jwt("producer","service-account-pe","kommonitor-private-result-pe",List.of("dm"),Instant.now().plusSeconds(60));
        when(decoder.decode("actor")).thenReturn(normal);when(decoder.decode("producer")).thenReturn(producer);
        var auth=new ProducerAuthentication(decoder,env);
        assertEquals("person",auth.authenticate("Bearer actor","Bearer producer").actor().getSubject());
        verify(decoder).decode("actor");verify(decoder).decode("producer");
        when(decoder.decode("producer")).thenReturn(jwt("producer","other-subject","kommonitor-private-result-pe",List.of("dm"),Instant.now().plusSeconds(60)));
        assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        when(decoder.decode("producer")).thenReturn(jwt("producer","service-account-pe","kommonitor-private-result-pe",List.of("wrong"),Instant.now().plusSeconds(60)));
        assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        when(decoder.decode("producer")).thenReturn(jwt("producer","service-account-pe","kommonitor-private-result-pe",List.of("dm"),Instant.now().minusSeconds(1)));
        assertEquals(401,assertThrows(PrivateResultWire.PrivateResultException.class,()->auth.authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
        assertEquals(503,assertThrows(PrivateResultWire.PrivateResultException.class,()->new ProducerAuthentication(decoder,new MockEnvironment()).authenticate("Bearer actor","Bearer producer")).getStatusCode().value());
    }
    private Jwt jwt(String token,String subject,String client,List<String> audience,Instant expiry) {
        return Jwt.withTokenValue(token).header("alg","RS256").subject(subject).issuer("https://issuer.example.test").audience(audience)
                .expiresAt(expiry).notBefore(Instant.now().minusSeconds(5)).claim("azp",client)
                .claim("resource_access",Map.of("dm",Map.of("roles",List.of("private-result-producer")))).build();
    }
}
