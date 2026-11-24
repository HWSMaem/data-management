package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class PrivateResultWriteContextTest {
    @Test void httpWriteRemainsBoundToOriginalBytesDespiteMutableRequestTree() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            var proxy=new ProxyFactory(h.beans.get(PrivateResultWriteCoordinator.class));proxy.setProxyTargetClass(true);
            proxy.addAdvice((MethodInterceptor)call->{
                if("execute".equals(call.getMethod().getName())) {
                    var request=(jakarta.servlet.http.HttpServletRequest)h.beans.get(jakarta.servlet.http.HttpServletRequest.class);
                    var body=(ObjectNode)request.getAttribute(PrivateResultWire.RAW_BODY);
                    ((ObjectNode)body.path("indicatorValues").get(0).path("valueMapping").get(0)).put("indicatorValue",777);
                    ((ObjectNode)body.path("privateResult")).put("outputDigest",PrivateResultWire.outputDigest(body,"N","b3-circle"));
                }
                return call.proceed();
            });
            ReflectionTestUtils.setField(h.beans.get(IndicatorsManager.class),"privateResultWriter",proxy.getProxy());
            var response=h.putPrivate(h.privateBody("2021-01-01",0,901)).getResponse();
            assertEquals(200,response.getStatus(),"A mutable side reference must not replace the validated original wire: "+response.getContentAsString());
        }
    }

    private final com.fasterxml.jackson.databind.ObjectMapper json=new com.fasterxml.jackson.databind.ObjectMapper();
    private ObjectNode vector() throws Exception {
        try(var stream=getClass().getResourceAsStream("/specs/data-management/private-result-wire-v1.json")) {
            for(var value:json.readTree(stream).path("cases"))if(value.path("id").asText().equals("dated-indicator"))return (ObjectNode)value.path("body");
        }
        throw new AssertionError("Missing shared contract vector");
    }
    private org.springframework.security.oauth2.jwt.Jwt jwt(String token,String subject,String client,String group,java.time.Instant expires) {
        return org.springframework.security.oauth2.jwt.Jwt.withTokenValue(token).header("alg","RS256")
            .issuer("https://issuer.example.test").subject(subject).audience(java.util.List.of("dm")).expiresAt(expires)
            .claim("azp",client).claim("groups",java.util.List.of("/"+group))
            .claim("resource_access",java.util.Map.of("dm",java.util.Map.of("roles",java.util.List.of("private-result-producer")))).build();
    }
    private final org.springframework.security.oauth2.jwt.JwtDecoder decoder=org.mockito.Mockito.mock(org.springframework.security.oauth2.jwt.JwtDecoder.class);
    private PrivateResultWriteCoordinator coordinator() {
        var env=new org.springframework.mock.env.MockEnvironment()
            .withProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri","https://issuer.example.test")
            .withProperty("keycloak.resource","dm")
            .withProperty("DM_PRIVATE_RESULT_PRODUCERS","{\"kommonitor-private-result-pe\":\"synthetic-producer\"}");
        org.mockito.Mockito.when(decoder.decode("actor")).thenReturn(jwt("actor","synthetic-person-A","web","actor-group",java.time.Instant.now().plusSeconds(300)));
        org.mockito.Mockito.when(decoder.decode("producer")).thenReturn(jwt("producer","synthetic-producer","kommonitor-private-result-pe","producer-admin",java.time.Instant.now().plusSeconds(300)));
        return new PrivateResultWriteCoordinator(null,null,new ProducerAuthentication(decoder,env),null,env,org.mockito.Mockito.mock(javax.sql.DataSource.class));
    }
    @Test void detachedContextPreservesExactBytesDigestsDtoAndNoDataAgainstMutation() throws Exception {
        var coordinator=coordinator();var body=vector();
        ((ObjectNode)body.path("indicatorValues").get(0).path("valueMapping").get(0)).putNull("indicatorValue");
        ((ObjectNode)body.path("privateResult")).put("outputDigest",PrivateResultWire.outputDigest(body,"T","K"));
        byte[] bytes=(" \n"+body.toPrettyString()+" \n").getBytes(java.nio.charset.StandardCharsets.UTF_8),expected=bytes.clone();
        var context=coordinator.prepare(bytes,"Bearer actor","Bearer producer");
        java.util.Arrays.fill(bytes,(byte)'x');
        var tree=(ObjectNode)context.body();tree.remove("privateResult");
        var returned=context.originalBytes();java.util.Arrays.fill(returned,(byte)'y');
        context.input().setOwnerId("mutated");
        assertArrayEquals(expected,context.originalBytes());assertEquals(body,context.body());
        assertEquals(PrivateResultWire.digest(body),context.requestDigest());
        assertEquals(PrivateResultWire.digest(body.path("privateResult")),context.manifestDigest());
        assertEquals(body.path("privateResult").path("outputDigest").asText(),context.outputDigest("T","K"));
        assertEquals("test-owner",context.input().getOwnerId());
        var value=(de.hsbo.kommonitor.datamanagement.model.IndicatorPOSTInputTypeNumericalValueMapping)context.input().getIndicatorValues().get(0).getValueMapping().get(0);
        assertNull(value.getIndicatorValue());
    }
    @Test void detachedContextUsesSameClosedSchemaDuplicateAndOriginalByteLimits() throws Exception {
        var coordinator=coordinator();var body=vector();
        String wire=body.toString();
        String duplicate=wire.replace("\"version\":1","\"version\":1,\"version\":1");
        assertNotEquals(wire,duplicate);
        for(String invalid:java.util.List.of(duplicate,wire.replace("\"version\":1","\"unknown\":1,\"version\":1")))
            assertEquals(400,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(invalid.getBytes(java.nio.charset.StandardCharsets.UTF_8),"Bearer actor","Bearer producer")).getStatusCode().value());
        String large=wire.replace("\"privateResult\":{","\"privateResult\":{ "+" ".repeat(8388608));
        assertEquals(413,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(large.getBytes(java.nio.charset.StandardCharsets.UTF_8),"Bearer actor","Bearer producer")).getStatusCode().value());
    }
    @Test void detachedProviderUsesOnlyFreshlyDecodedActorDespiteDifferentSecurityContext() throws Exception {
        var coordinator=coordinator();
        var unrelated=new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt("other","other-person","web","other-admin",java.time.Instant.now().plusSeconds(60)));
        var security=org.springframework.security.core.context.SecurityContextHolder.getContext();var previous=security.getAuthentication();security.setAuthentication(unrelated);
        try {
            var factory=new de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProviderFactory();
            var parsers=new de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory();
            ReflectionTestUtils.setField(factory,"tokenParserFactory",parsers);
            var context=coordinator.prepare(vector().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),"Bearer actor","Bearer producer");
            var provider=(de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider)context.actorProvider(factory,parsers);
            var principal=(org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken)provider.getPrincipal();
            assertEquals("synthetic-person-A",principal.getName());
            assertEquals(java.util.List.of("/actor-group"),principal.getToken().getClaimAsStringList("groups"));
            assertSame(unrelated,security.getAuthentication());
            org.mockito.Mockito.verify(decoder).decode("actor");org.mockito.Mockito.verify(decoder).decode("producer");
        } finally {security.setAuthentication(previous);}
    }
    @Test void detachedPreparationReauthenticatesAndRejectsMissingSwappedExpiredAndMismatchedIdentities() throws Exception {
        var coordinator=coordinator();byte[] bytes=vector().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        coordinator.prepare(bytes,"Bearer actor","Bearer producer");coordinator.prepare(bytes,"Bearer actor","Bearer producer");
        org.mockito.Mockito.verify(decoder,org.mockito.Mockito.times(2)).decode("actor");
        assertEquals(401,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(bytes,null,"Bearer producer")).getStatusCode().value());
        assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(bytes,"Bearer producer","Bearer actor")).getStatusCode().value());
        org.mockito.Mockito.when(decoder.decode("actor")).thenReturn(jwt("actor","different","web","actor-group",java.time.Instant.now().plusSeconds(30)));
        assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(bytes,"Bearer actor","Bearer producer")).getStatusCode().value());
        org.mockito.Mockito.when(decoder.decode("actor")).thenReturn(jwt("actor","synthetic-person-A","web","actor-group",java.time.Instant.now().minusSeconds(1)));
        assertEquals(401,assertThrows(PrivateResultWire.PrivateResultException.class,()->coordinator.prepare(bytes,"Bearer actor","Bearer producer")).getStatusCode().value());
    }
}
