package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.model.IndicatorPUTInputType;
import jakarta.servlet.http.HttpServletRequest;
import org.erdtman.jcs.JsonCanonicalizer;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Type;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;

/** Validates the raw private extension before DTO conversion can discard unknown fields.
 * The generated API schema remains the owner of field/shape rules. Legacy bodies use
 * their unchanged converter. The raw tree is retained for the RFC8785 wire digest. */
@ControllerAdvice
public class PrivateResultWire extends RequestBodyAdviceAdapter {
    public static final String RAW_BYTES = PrivateResultWire.class.getName()+".bytes";
    public static final String RAW_BODY = PrivateResultWire.class.getName()+".body";
    static final ObjectMapper JSON = new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    private final HttpServletRequest request;
    private final JsonNode schemas;

    public PrivateResultWire(HttpServletRequest request) throws IOException {
        this.request=request;
        var options=new LoaderOptions(); options.setMaxAliasesForCollections(0); options.setCodePointLimit(4000000);
        try(var stream=PrivateResultWire.class.getResourceAsStream("/specs/data-management/kommonitor_dataAccessAPI.yaml")) {
            schemas=JSON.valueToTree(new Yaml(new SafeConstructor(options)).load(stream)).path("components").path("schemas");
        }
    }
    @Override public boolean supports(MethodParameter parameter, Type type, Class<? extends HttpMessageConverter<?>> converter) {
        return parameter.getParameterType()==IndicatorPUTInputType.class;
    }
    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage input,MethodParameter p,Type t,Class<? extends HttpMessageConverter<?>> c) throws IOException {
        byte[] bytes=input.getBody().readAllBytes();
        JsonNode body=validateBody(bytes);
        if(body!=null && body.has("privateResult")) {
            request.setAttribute(RAW_BODY,body);
            // Read-only backing bytes, independent of the mutable diagnostic tree.
            request.setAttribute(RAW_BYTES,java.nio.ByteBuffer.wrap(bytes.clone()).asReadOnlyBuffer());
        }
        return new HttpInputMessage() {
            public HttpHeaders getHeaders(){ return input.getHeaders(); }
            public java.io.InputStream getBody(){return new ByteArrayInputStream(bytes);}
        };
    }
    /** Shared raw validator. It has no servlet or authentication effects. */
    public JsonNode validateBody(byte[] bytes) {
        if(privateWireLength(bytes)>8388608)throw error(413);
        JsonNode body;
        try { body=new ObjectMapper().readTree(bytes); }
        catch(Exception e) { throw error(400); }
        if(body!=null && body.has("privateResult")) {
            try{body=JSON.readTree(bytes);}catch(Exception e){throw error(400);}
            JsonNode extension=body.get("privateResult");
            if(extension==null || extension.isNull()) throw error(400);
            if(extension.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>8388608) throw error(413);
            int sources=0,records=0;
            for(JsonNode time:extension.path("targetTimes")) for(JsonNode source:time.path("sources")) {
                sources++; records+=source.path("usedRecords").size();
            }
            if(sources>256 || records>100000 || extension.path("targetTimes").size()>256) throw error(413);
            validateManifest(extension);
        }
        return body;
    }
    /** Jackson byte locations refer to the original UTF8 input, including whitespace
     * inside the value. No normalization or Java character count reduces this size. */
    private static long privateWireLength(byte[] bytes) {
        long largest=-1;
        try(var parser=new ObjectMapper().getFactory().createParser(bytes)) {
            if(parser.nextToken()!=com.fasterxml.jackson.core.JsonToken.START_OBJECT)return -1;
            while(parser.nextToken()!=com.fasterxml.jackson.core.JsonToken.END_OBJECT) {
                if(parser.currentToken()!=com.fasterxml.jackson.core.JsonToken.FIELD_NAME)throw error(400);
                String name=parser.currentName();if(parser.nextToken()==null)throw error(400);
                long start=parser.currentTokenLocation().getByteOffset();parser.skipChildren();
                if("privateResult".equals(name))largest=Math.max(largest,parser.currentLocation().getByteOffset()-start);
            }
            return largest;
        }catch(PrivateResultException e){throw e;}catch(Exception e){throw error(400);}
    }
    public void validateManifest(JsonNode extension) {
        try {
            long sources=0,records=0;
            for(JsonNode time:extension.path("targetTimes"))for(JsonNode source:time.path("sources")){sources++;records+=source.path("usedRecords").size();}
            if(sources>256||records>100000||extension.path("targetTimes").size()>256||extension.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>8388608)throw error(413);
            validate(extension,schemas.path("PrivateResultWriteInput"),0);
            for(JsonNode time:extension.path("targetTimes"))for(JsonNode source:time.path("sources")) {
                JsonNode date=source.path("date");
                if(date.isObject())LocalDate.of(date.path("year").asInt(),date.path("month").asInt(),date.path("day").asInt());
                for(JsonNode record:source.path("usedRecords")) {
                    if(!record.path("validStartDate").isNull()&&!record.path("validEndDate").isNull())
                        require(!LocalDate.parse(record.path("validEndDate").asText()).isBefore(LocalDate.parse(record.path("validStartDate").asText())));
                }
            }
        }catch(PrivateResultException e){throw e;}catch(Exception e){throw error(400);}
    }
    void validate(JsonNode value,JsonNode schema,int depth) {
        if(depth>40 || schema.isMissingNode()) throw new IllegalArgumentException();
        if(schema.has("$ref")) { validate(value,schemas.path(schema.get("$ref").asText().replace("#/components/schemas/","")),depth+1); return; }
        if(value.isNull()) { if(schema.path("nullable").asBoolean()) return; throw new IllegalArgumentException(); }
        String type=schema.path("type").asText();
        if(!type.isEmpty()) require(switch(type) {
            case "object" -> value.isObject(); case "array" -> value.isArray(); case "string" -> value.isTextual();
            case "integer" -> value.isIntegralNumber(); case "number" -> value.isNumber(); case "boolean" -> value.isBoolean(); default -> false;
        });
        if(schema.has("enum")) { boolean found=false; for(JsonNode v:schema.get("enum")) if(v.equals(value)) found=true; require(found); }
        if(value.isObject()) {
            for(JsonNode key:schema.path("required")) require(value.has(key.asText()));
            var fields=value.fields();
            while(fields.hasNext()) {
                var field=fields.next(); JsonNode property=schema.path("properties").path(field.getKey());
                if(property.isMissingNode()) require(!schema.has("additionalProperties") || schema.path("additionalProperties").asBoolean());
                else validate(field.getValue(),property,depth+1);
            }
        }
        if(value.isArray()) {
            if(schema.has("minItems")) require(value.size()>=schema.get("minItems").asInt());
            if(schema.has("maxItems")) require(value.size()<=schema.get("maxItems").asInt());
            if(schema.path("uniqueItems").asBoolean()) { Set<JsonNode> unique=new HashSet<>(); for(JsonNode v:value) require(unique.add(v)); }
            for(JsonNode v:value) if(schema.has("items")) validate(v,schema.get("items"),depth+1);
        }
        if(value.isTextual()) {
            String text=value.asText();
            if(schema.has("minLength")) require(text.codePointCount(0,text.length())>=schema.get("minLength").asInt());
            if(schema.has("maxLength")) require(text.codePointCount(0,text.length())<=schema.get("maxLength").asInt());
            if(schema.has("pattern")) require(java.util.regex.Pattern.compile(schema.get("pattern").asText()).matcher(text).find());
            try { if("date".equals(schema.path("format").asText())) LocalDate.parse(text); if("uuid".equals(schema.path("format").asText())) require(UUID.fromString(text).toString().equalsIgnoreCase(text)); }
            catch(Exception e) {throw new IllegalArgumentException();}
        }
        if(value.isNumber()) {
            if(schema.has("minimum")) require(value.decimalValue().compareTo(schema.get("minimum").decimalValue())>=0);
            if(schema.has("maximum")) require(value.decimalValue().compareTo(schema.get("maximum").decimalValue())<=0);
        }
        for(JsonNode child:schema.path("allOf")) validate(value,child,depth+1);
        if(schema.has("anyOf")) { boolean found=false; for(JsonNode child:schema.get("anyOf")) if(matches(value,child,depth+1)) found=true; require(found); }
        if(schema.has("not")) require(!matches(value,schema.get("not"),depth+1));
    }
    private boolean matches(JsonNode value,JsonNode schema,int depth) {try {validate(value,schema,depth);return true;}catch(IllegalArgumentException e){return false;}}
    private static void require(boolean condition){if(!condition)throw new IllegalArgumentException();}
    public static final class PrivateResultException extends ResponseStatusException {
        PrivateResultException(int status){super(HttpStatus.valueOf(status),"Private result unavailable.");}
    }
    public static PrivateResultException error(int status){return new PrivateResultException(status);}
    @SuppressWarnings("rawtypes")
    public static org.springframework.http.ResponseEntity response(Exception error) {
        if(!(error instanceof PrivateResultException)) {
            var attributes=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if(attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet) {
                Object headers=servlet.getRequest().getAttribute(PrivateResultHeaders.ATTRIBUTE);
                if(servlet.getRequest().getAttribute(RAW_BODY)!=null)error=error(503);
                else if(headers instanceof Map<?,?> map && map.containsKey("X-Kommonitor-Private-Result-Generation"))error=error(404);
            }
        }
        if(!(error instanceof PrivateResultException failure))return de.hsbo.kommonitor.datamanagement.api.impl.util.ApiUtils.createResponseEntityFromException(error);
        int status=failure.getStatusCode().value();
        String[] fields=switch(status){
            case 400 -> new String[]{"INVALID_PRIVATE_RESULT","Invalid private-result wire contract or digest."};
            case 401 -> new String[]{"UNAUTHORIZED","Authentication required or invalid."};
            case 403 -> new String[]{"FORBIDDEN","Private-result write forbidden."};
            case 404 -> new String[]{"NOT_FOUND","Resource not available."};
            case 409 -> new String[]{"CONFLICT","Private-result target or generation conflict."};
            case 413 -> new String[]{"PAYLOAD_TOO_LARGE","Private-result wire limits exceeded."};
            default -> new String[]{"VALIDATION_UNAVAILABLE","Private-result validation unavailable; no activation."};
        };
        return org.springframework.http.ResponseEntity.status(status).contentType(org.springframework.http.MediaType.APPLICATION_JSON).body(Map.of("code",fields[0],"message",fields[1]));
    }
    @org.springframework.web.bind.annotation.ExceptionHandler(PrivateResultException.class)
    public org.springframework.http.ResponseEntity<?> handle(PrivateResultException failure){return response(failure);}
    public static String canonical(JsonNode tree) {
        // Version 1.1 accepts container roots. An array wrapper uses precisely the
        // same JCS primitive serializer and supports RFC8785 primitive-root vectors.
        try{String wrapped=new JsonCanonicalizer("["+tree.toString()+"]").getEncodedString();return wrapped.substring(1,wrapped.length()-1);}catch(Exception e){throw error(400);}
    }
    public static String digest(JsonNode tree) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical(tree).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
        catch(ResponseStatusException e){throw e;}catch(Exception e){throw error(503);}
    }
    public static String outputDigest(JsonNode body,String indicator,String spatial) {
        ObjectNode data=((ObjectNode)body).deepCopy();data.remove("privateResult");
        ObjectNode envelope=JSON.createObjectNode(); envelope.put("indicatorId",indicator); envelope.put("targetSpatialUnitId",spatial); envelope.set("indicatorData",data);
        return digest(envelope);
    }
}
