package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.JsonNode;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import de.hsbo.kommonitor.datamanagement.config.JacksonConfig;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPUTInputType;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPOSTInputTypeIndicatorValues;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** One immutable invocation, issued only after raw validation and fresh independent
 * bearer authentication. It grants no recovery/maintenance capability. Never log or
 * persist the context: identities contain authentication material in memory only. */
public final class PrivateResultWriteContext {
    private static final tools.jackson.databind.json.JsonMapper DTO = tools.jackson.databind.json.JsonMapper.builder()
            .addMixIn(IndicatorPOSTInputTypeIndicatorValues.class,JacksonConfig.IndicatorPOSTInputTypeIndicatorValuesMixin.class).build();
    private final byte[] original;
    private final JsonNode body;
    private final ProducerAuthentication.Identities identities;
    private final String requestDigest;
    private final String manifestDigest;

    private PrivateResultWriteContext(byte[] bytes,JsonNode body,ProducerAuthentication.Identities identities) {
        this.original=bytes;this.body=body;this.identities=identities;
        requestDigest=PrivateResultWire.digest(body);
        manifestDigest=PrivateResultWire.digest(body.path("privateResult"));
    }
    static PrivateResultWriteContext authenticate(byte[] bytes,PrivateResultWire wire,ProducerAuthentication authentication,String actorAuthorization,String producerAuthorization) {
        byte[] original=bytes.clone();
        JsonNode body=wire.validateBody(original);
        if(body==null || !body.hasNonNull("privateResult"))throw PrivateResultWire.error(409);
        var identities=authentication.authenticate(actorAuthorization,producerAuthorization);
        JsonNode manifest=body.path("privateResult");
        if(!identities.actor().getSubject().equals(manifest.path("actorSubject").asText())
                || !identities.producerId().equals(manifest.path("producerId").asText()))throw PrivateResultWire.error(403);
        return new PrivateResultWriteContext(original,body,identities);
    }
    public byte[] originalBytes(){return original.clone();}
    public JsonNode body(){return body.deepCopy();}
    public String requestDigest(){return requestDigest;}
    public String manifestDigest(){return manifestDigest;}
    public String outputDigest(String indicator,String spatial){return PrivateResultWire.outputDigest(body,indicator,spatial);}
    public IndicatorPUTInputType input() {
        try{return DTO.readValue(original,IndicatorPUTInputType.class);}
        catch(Exception e){throw PrivateResultWire.error(400);}
    }
    void requireInput(IndicatorPUTInputType input) {
        if(!input().equals(input))throw PrivateResultWire.error(400);
    }
    String actorSubject(){return identities.actor().getSubject();}
    String producerId(){return identities.producerId();}
    /** An internal caller can only derive the provider from this freshly validated
     * actor. Producer claims and caller-supplied principals never enter the factory. */
    public AuthInfoProvider actorProvider(AuthInfoProviderFactory factory,TokenParserFactory parsers) {
        requireCurrent();
        return actorProvider(identities.actor(),factory,parsers);
    }
    void requireCurrent() {
        // This context is an invocation value, never a reusable bearer cache.
        var now=java.time.Instant.now();
        for(var identity:java.util.List.of(identities.actor(),identities.producer()))
            if(!identity.getExpiresAt().isAfter(now)||(identity.getNotBefore()!=null&&identity.getNotBefore().isAfter(now)))throw PrivateResultWire.error(401);
    }
    static AuthInfoProvider actorProvider(org.springframework.security.oauth2.jwt.Jwt actor,AuthInfoProviderFactory factory,TokenParserFactory parsers) {
        var principal=new JwtAuthenticationToken(actor);
        return factory.createAuthInfoProvider(principal,parsers.createTokenParser(principal));
    }
}
