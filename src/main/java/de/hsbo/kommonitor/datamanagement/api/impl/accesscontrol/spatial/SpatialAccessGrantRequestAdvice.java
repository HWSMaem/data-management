package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantInput;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.HashSet;
import java.util.Set;

/** Runs before Set deserialization loses duplicates and optional-null presence. */
@ControllerAdvice(assignableTypes = SpatialAccessGrantsController.class)
public class SpatialAccessGrantRequestAdvice extends RequestBodyAdviceAdapter {
    private static final Set<String> FIELDS = Set.of("spatialUnitId", "organizationalUnitId", "name", "featureIds",
            "georesourceIds", "referenceSpatialUnitId", "referenceFeatureId");
    private static final Set<String> ARRAYS = Set.of("featureIds", "georesourceIds");
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Override public boolean supports(MethodParameter parameter, Type targetType,
                                      Class<? extends HttpMessageConverter<?>> converterType) {
        return targetType == SpatialAccessGrantInput.class;
    }

    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage message, MethodParameter parameter,
            Type targetType, Class<? extends HttpMessageConverter<?>> converterType) throws IOException {
        byte[] bytes = message.getBody().readAllBytes();
        validateJson(bytes);
        return new HttpInputMessage() {
            @Override public InputStream getBody() { return new ByteArrayInputStream(bytes); }
            @Override public HttpHeaders getHeaders() { return message.getHeaders(); }
        };
    }

    void validateJson(byte[] bytes) {
        JsonNode body;
        try {
            body = mapper.readTree(bytes);
        } catch (IOException failure) {
            throw SpatialAccessGrantException.invalid();
        }
        if (body == null || !body.isObject()) throw SpatialAccessGrantException.invalid();
        var fields = body.fields();
        while (fields.hasNext()) {
            var field = fields.next();
            JsonNode value = field.getValue();
            if (!FIELDS.contains(field.getKey()) || value.isNull()) throw SpatialAccessGrantException.invalid();
            if (ARRAYS.contains(field.getKey())) {
                if (!value.isArray()) throw SpatialAccessGrantException.invalid();
                Set<String> seen = new HashSet<>();
                for (JsonNode element : value) {
                    if (!element.isTextual() || element.textValue().isEmpty() || !seen.add(element.textValue())) {
                        throw SpatialAccessGrantException.invalid();
                    }
                }
            } else if (!value.isTextual() || value.textValue().isEmpty()) {
                throw SpatialAccessGrantException.invalid();
            }
        }
        if (!body.has("spatialUnitId") || !body.has("organizationalUnitId") || !body.has("name")) {
            throw SpatialAccessGrantException.invalid();
        }
        boolean list = body.has("featureIds");
        boolean reference = body.has("referenceSpatialUnitId") || body.has("referenceFeatureId");
        if (list == reference || (reference && (!body.has("referenceSpatialUnitId") || !body.has("referenceFeatureId")))) {
            throw SpatialAccessGrantException.invalid();
        }
    }
}
