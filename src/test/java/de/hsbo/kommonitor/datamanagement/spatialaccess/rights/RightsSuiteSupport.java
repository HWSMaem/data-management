package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.spatialaccess.baseline.BaselineRightsProbe;
import org.junit.jupiter.api.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class RightsSuiteSupport {
    static final String GRANTS = "/v1/spatial-access-grants";
    BaselineRightsProbe probe;
    RightsHarness system;

    @BeforeAll void startIntegratedSystem() throws Exception {
        String adapter = System.getProperty("b3.rights.harness", "");
        if (Boolean.getBoolean("b3.rights.required"))
            assertFalse(adapter.isBlank(), "Rights integration requires a real b3.rights.harness adapter, never a skipped acceptance run");
        assumeTrue(!adapter.isBlank(), "requires-grant-administration/requires-spatial-filters: active grants await the integrated Rights integration adapter");
        system = RightsHarness.class.cast(Class.forName(adapter).getConstructor().newInstance());
        probe = new BaselineRightsProbe();
        probe.start();
        system.start(probe);
    }

    @AfterAll void stopIntegratedSystem() throws Exception {
        try { if (system != null) system.close(); }
        finally { if (probe != null) probe.close(); }
    }

    void reset(String flag) throws Exception { system.reset(); probe.flags(flag); }

    static ObjectNode input(String group, List<String> ids, List<String> georesources) {
        ObjectNode input = RightsMatrix.JSON.createObjectNode();
        input.put("spatialUnitId", "b3-circle").put("organizationalUnitId", group).put("name", "Synthetic rights grant");
        input.set("featureIds", RightsMatrix.JSON.valueToTree(ids));
        input.set("georesourceIds", RightsMatrix.JSON.valueToTree(georesources));
        return input;
    }

    JsonNode create(String group, List<String> ids, List<String> georesources) throws Exception {
        JsonNode reply = system.grant("POST", GRANTS, input(group, ids, georesources), RightsActor.creator());
        assertEquals(201, reply.path("status").asInt(), reply::toPrettyString);
        JsonNode grant = reply.path("body");
        assertFalse(grant.path("id").asText().isBlank());
        assertEquals("b3-circle", grant.path("spatialUnitId").asText());
        assertEquals(group, grant.path("organizationalUnitId").asText());
        assertEquals(java.util.Set.copyOf(ids), textSet(grant.path("featureIds")));
        return grant;
    }

    void standardGrants() throws Exception {
        create("kommune_a", List.of("SR1", "SR2"), List.of("b3-geo-a"));
        create("kommune_b", List.of("SR3"), List.of("b3-geo-a"));
        // A grant to a group with no resource permission must never create a read right.
        create("untergruppe", List.of("SR4"), List.of("b3-geo-a"));
    }

    static java.util.Set<String> textSet(JsonNode array) {
        assertTrue(array.isArray());
        java.util.Set<String> result = new java.util.HashSet<>();
        array.forEach(value -> result.add(value.asText()));
        return java.util.Set.copyOf(result);
    }

    JsonNode read(RightsMatrix.Endpoint endpoint, RightsActor actor) throws Exception {
        return system.read(endpoint, endpoint.path(), actor);
    }

    static void sameResponse(JsonNode expected, JsonNode actual, String context) {
        BaselineRightsProbe.assertReference(expected, actual, context);
    }

    /** Missing-resource comparison excludes only the filename echoing the requested ID. */
    static void hiddenLikeMissing(JsonNode missing, JsonNode hidden, String context) {
        ObjectNode expected = missing.deepCopy(); expected.remove("contentDisposition");
        ObjectNode actual = hidden.deepCopy(); actual.remove("contentDisposition");
        sameResponse(expected, actual, context);
    }
}
