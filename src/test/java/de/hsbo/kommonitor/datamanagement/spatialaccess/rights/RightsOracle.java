package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Assertions/projections over observed wire representations. No product resolver, permission
 * decision or spatial predicate is duplicated here. Callers supply hand-derived fixture sets.
 */
final class RightsOracle {
    static final Set<String> ALL_AREAS = Set.of("SR1", "SR2", "SR3", "SR4");
    static final Set<String> ALL_GEO = Set.of("inside-sr1", "inside-sr3", "border-sr1-sr2", "sr4-old-only");
    static final Set<String> A_AREAS = Set.of("SR1", "SR2");
    static final Set<String> A_GEO = Set.of("inside-sr1", "border-sr1-sr2");
    static final Set<String> B_AREAS = Set.of("SR3");
    static final Set<String> B_GEO = Set.of("inside-sr3");
    private RightsOracle() { }

    static String id(JsonNode record) {
        if (record.has("properties")) return record.path("properties").path("ID").asText();
        return record.path("ID").asText();
    }

    static Set<String> ids(JsonNode body) {
        Set<String> result = new HashSet<>();
        if (body.isObject() && body.has("features")) return ids(body.get("features"));
        assertTrue(body.isArray(), "Expected actual GeoJSON, values array or decoded GeoPackage, got " + body);
        for (JsonNode record : body) {
            if (record.has("features")) result.addAll(ids(record.get("features")));
            else {
                assertFalse(id(record).isBlank(), "Every returned feature needs its business ID");
                result.add(id(record));
            }
        }
        return Set.copyOf(result);
    }

    static JsonNode subset(JsonNode response, Set<String> ids) {
        ObjectNode result = response.deepCopy();
        result.set("body", subsetBody(response.path("body"), ids));
        return result;
    }

    private static JsonNode subsetBody(JsonNode body, Set<String> ids) {
        if (body.isObject() && body.has("features")) {
            ObjectNode result = body.deepCopy();
            result.set("features", subsetBody(body.get("features"), ids));
            return result;
        }
        assertTrue(body.isArray(), "Unknown feature representation " + body);
        ArrayNode result = RightsMatrix.JSON.createArrayNode();
        for (JsonNode record : body) {
            if (record.has("features")) {
                ObjectNode table = record.deepCopy();
                table.set("features", subsetBody(record.get("features"), ids)); result.add(table);
            } else if (ids.contains(id(record))) result.add(record.deepCopy());
        }
        return result;
    }

    static JsonNode withoutPopulationReferences(JsonNode response) {
        ObjectNode result = response.deepCopy();
        JsonNode body = result.path("body");
        if (body.isArray()) body.forEach(RightsOracle::clearPopulationReferences);
        else clearPopulationReferences(body);
        return result;
    }

    private static void clearPopulationReferences(JsonNode indicator) {
        if (!indicator.path("indicatorId").asText().equals("b3-population")) return;
        assertTrue(indicator.path("regionalReferenceValues").isArray(), "The reference response contains an array");
        ((ObjectNode) indicator).set("regionalReferenceValues", RightsMatrix.JSON.createArrayNode());
    }
}
