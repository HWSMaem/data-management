package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.*;

/** Two independently decoded bearers. Producer claims never enter the business provider. */
@Component
public class ProducerAuthentication {
    private final JwtDecoder decoder;
    private final Environment environment;
    public ProducerAuthentication(JwtDecoder decoder,Environment environment){this.decoder=decoder;this.environment=environment;}
    public record Identities(Jwt actor,Jwt producer,String producerId){}
    public Identities authenticate(String authorization,String producerAuthorization) {
        if(authorization==null || !authorization.startsWith("Bearer ") || producerAuthorization==null || !producerAuthorization.startsWith("Bearer "))throw PrivateResultWire.error(401);
        String issuer=environment.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri");
        String audience=environment.getProperty("kommonitor.keycloak.client-id");
        if(audience==null || audience.isBlank()) audience=environment.getProperty("keycloak.resource");
        String mapping=environment.getProperty("DM_PRIVATE_RESULT_PRODUCERS");
        if(issuer==null || issuer.isBlank() || audience==null || audience.isBlank() || mapping==null || mapping.isBlank()) throw PrivateResultWire.error(503);
        Map<String,String> allowed=new HashMap<>();
        try {
            var configured=PrivateResultWire.JSON.readTree(mapping);
            if(mapping.length()>65536||!configured.isObject())throw new IllegalArgumentException();
            var fields=configured.fields();
            while(fields.hasNext()){var pair=fields.next();if(!pair.getValue().isTextual()||pair.getValue().asText().isBlank())throw new IllegalArgumentException();allowed.put(pair.getKey(),pair.getValue().asText());}
            if(allowed.isEmpty() || !Set.of("kommonitor-private-result-pe","kommonitor-private-result-pa").containsAll(allowed.keySet()))throw new IllegalArgumentException();
        }catch(Exception e){throw PrivateResultWire.error(503);}
        Jwt actor=decodeActor(authorization,issuer,audience);
        Jwt producer=decode(producerAuthorization,issuer,audience);
        String client=client(producer,true);
        if(!Objects.equals(allowed.get(client),producer.getSubject()))throw PrivateResultWire.error(403);
        Object access=producer.getClaim("resource_access");
        if(!(access instanceof Map<?,?> clients) || !(clients.get(audience) instanceof Map<?,?> roles) || !(roles.get("roles") instanceof Collection<?> list) || !list.contains("private-result-producer"))throw PrivateResultWire.error(403);
        return new Identities(actor,producer,client);
    }
    Jwt authenticateActor(String authorization) {
        String issuer=environment.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri");
        String audience=environment.getProperty("kommonitor.keycloak.client-id");
        if(audience==null || audience.isBlank()) audience=environment.getProperty("keycloak.resource");
        if(issuer==null || issuer.isBlank() || audience==null || audience.isBlank()) throw PrivateResultWire.error(503);
        return decodeActor(authorization,issuer,audience);
    }
    private Jwt decodeActor(String authorization,String issuer,String audience) {
        Jwt actor=decode(authorization,issuer,audience);
        client(actor,false);
        return actor;
    }
    private static String client(Jwt jwt,boolean required) {
        Object azp=jwt.getClaims().get("azp"),id=jwt.getClaims().get("client_id");
        if((azp!=null&&(!(azp instanceof String)||((String)azp).isBlank()))||(id!=null&&(!(id instanceof String)||((String)id).isBlank()))||(azp!=null&&id!=null&&!azp.equals(id)))throw PrivateResultWire.error(403);
        String result=(String)(azp==null?id:azp);
        if(required&&result==null)throw PrivateResultWire.error(403);
        return result;
    }
    private Jwt decode(String header,String issuer,String audience) {
        if(header==null || !header.startsWith("Bearer ") || header.length()<8)throw PrivateResultWire.error(401);
        final Jwt jwt;
        try {jwt=decoder.decode(header.substring(7));}
        catch(BadJwtException e){throw PrivateResultWire.error(401);}
        catch(JwtException e){throw PrivateResultWire.error(503);}
        catch(RuntimeException e){throw PrivateResultWire.error(503);}
        try {
        Instant now=Instant.now();
        if(jwt.getIssuer()==null || !issuer.equals(jwt.getIssuer().toString()) || jwt.getExpiresAt()==null || !jwt.getExpiresAt().isAfter(now)
            || (jwt.getNotBefore()!=null&&jwt.getNotBefore().isAfter(now)) || jwt.getSubject()==null || jwt.getSubject().isBlank())throw PrivateResultWire.error(401);
        if(!jwt.getAudience().contains(audience))throw PrivateResultWire.error(403);
        return jwt;
        }catch(PrivateResultWire.PrivateResultException e){throw e;}catch(RuntimeException e){throw PrivateResultWire.error(401);}
    }
}
