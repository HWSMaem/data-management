package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** HTTP rights/validation oracles only. Separate tests cover lifecycle, database races and deletion side effects. */
@Tag("requires-grant-administration")
class GrantAdministrationRightsTest extends RightsSuiteSupport {
    @ParameterizedTest(name = "viewer cannot {0}") @ValueSource(strings = {"POST", "PUT", "DELETE"})
    void viewerCannotManageGrantsAndStoredStateRemainsUnchanged(String method) throws Exception {
        reset("false");
        JsonNode existing = create("kommune_a", List.of("SR1"), List.of());
        String idPath = GRANTS + "/" + existing.path("id").asText();
        JsonNode before = system.grant("GET", idPath, null, RightsActor.creator());
        JsonNode response = system.grant(method, method.equals("POST") ? GRANTS : idPath,
                method.equals("DELETE") ? null : input("kommune_a", List.of("SR3"), List.of()), RightsActor.groups("kommune_a"));
        assertEquals(403, response.path("status").asInt());
        assertSafeError(response);
        assertEquals(before, system.grant("GET", idPath, null, RightsActor.creator()));
        JsonNode list = system.grant("GET", GRANTS, null, RightsActor.creator());
        assertEquals(200, list.path("status").asInt()); assertEquals(1, list.path("body").size());
    }

    @Test void unreadableAndUnknownGrantHaveIdentical404Bodies() throws Exception {
        reset("false");
        var existing = create("kommune_a", List.of("SR1"), List.of());
        RightsActor viewer = RightsActor.groups("kommune_a");
        var hidden = system.grant("GET", GRANTS + "/" + existing.path("id").asText(), null, viewer);
        var missing = system.grant("GET", GRANTS + "/00000000-0000-0000-0000-000000000099", null, viewer);
        assertEquals(404, hidden.path("status").asInt());
        assertEquals(hidden, missing); assertSafeError(hidden);
        for (String filter : List.of("", "?spatialUnitId=b3-circle", "?organizationalUnitId=kommune_a")) {
            var list = system.grant("GET", GRANTS + filter, null, viewer);
            assertEquals(200, list.path("status").asInt());
            assertEquals(RightsMatrix.JSON.createArrayNode(), list.path("body"));
        }
    }

    static Stream<RightsActor> administrators() { return Stream.of(RightsActor.creator(), RightsActor.groups("kreis")); }
    @ParameterizedTest(name = "authorized CRUD / {0}") @MethodSource("administrators")
    void authorizedAdministratorsCanCreateReplaceAndDelete(RightsActor actor) throws Exception {
        reset("false");
        // the fixture's read-only fixture is flat and omits the tenant's self-reference.
        // Real group creation stores both, which real tenant-scoped grant CRUD needs.
        try (var c = probe.database().connection(); var sql = c.createStatement()) {
            sql.executeUpdate("UPDATE organizationalunits SET mandant='kreis' WHERE organizationalunitid='kreis'");
            sql.executeUpdate("UPDATE organizationalunits SET parent='kreis' WHERE organizationalunitid IN ('kommune_a','kommune_b','weitere')");
        }
        probe.entityManager().clear();
        var input = input("kommune_a", List.of("SR1", "SR2"), List.of());
        var created = system.grant("POST", GRANTS, input, actor);
        assertEquals(201, created.path("status").asInt());
        String path = GRANTS + "/" + created.path("body").path("id").asText();
        var fetched = system.grant("GET", path, null, actor);
        assertEquals(200, fetched.path("status").asInt()); samePersistedGrant(created.path("body"), fetched.path("body"));
        input.set("featureIds", RightsMatrix.JSON.valueToTree(List.of("SR3")));
        var changed = system.grant("PUT", path, input, actor);
        assertEquals(200, changed.path("status").asInt());
        assertEquals(java.util.Set.of("SR3"), textSet(changed.path("body").path("featureIds")));
        samePersistedGrant(changed.path("body"), system.grant("GET", path, null, actor).path("body"));
        assertEquals(204, system.grant("DELETE", path, null, actor).path("status").asInt());
        assertEquals(404, system.grant("GET", path, null, actor).path("status").asInt());
    }

    static Stream<Arguments> invalidInputs() {
        ObjectNode missingName = input("kommune_a", List.of("SR1"), List.of()); missingName.remove("name");
        ObjectNode wrongType = input("kommune_a", List.of("SR1"), List.of()); wrongType.put("featureIds", "SR1");
        ObjectNode halfPair = input("kommune_a", List.of("SR1"), List.of()); halfPair.remove("featureIds"); halfPair.put("referenceFeatureId", "SR1");
        ObjectNode mixed = input("kommune_a", List.of("SR1"), List.of());
        mixed.put("referenceSpatialUnitId", "b3-circle").put("referenceFeatureId", "SR1");
        return Stream.of(Arguments.of("missing required name", missingName), Arguments.of("wrong field type", wrongType),
                Arguments.of("incomplete reference pair", halfPair), Arguments.of("mixed input modes", mixed),
                Arguments.of("unknown area", input("kommune_a", List.of("XX"), List.of())),
                Arguments.of("unknown target group", input("unknown-group", List.of("SR1"), List.of())),
                Arguments.of("unknown georesource", input("kommune_a", List.of("SR1"), List.of("unknown-geo"))));
    }

    @ParameterizedTest(name = "invalid grant / {0}") @MethodSource("invalidInputs")
    void invalidInputCannotCreateAnyGrant(String name, JsonNode input) throws Exception {
        reset("false");
        var response = system.grant("POST", GRANTS, input, RightsActor.creator());
        assertEquals(400, response.path("status").asInt(), name); assertSafeError(response);
        assertEquals(RightsMatrix.JSON.createArrayNode(), system.grant("GET", GRANTS, null, RightsActor.creator()).path("body"));
    }

    @Test void storedTargetControlsPermissionBeforeRejectingTargetChange() throws Exception {
        reset("false");
        // A second known target owned by A: changing the payload must not bypass rights on circle.
        try (var c = probe.database().connection(); var sql = c.createStatement()) {
            sql.executeUpdate("INSERT INTO metadataspatialunits (datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,owner_organizationalunitid,mandant_organizationalunitid) "
                    + "VALUES ('b3-other','Synthetic other','b3_circle_features',false,false,4326,'kommune_a','kreis')");
        }
        probe.entityManager().clear();
        var existing = create("kommune_a", List.of("SR1"), List.of());
        var path = GRANTS + "/" + existing.path("id").asText();
        var replacement = input("kommune_a", List.of("SR1"), List.of()); replacement.put("spatialUnitId", "b3-other");
        var viewer = system.grant("PUT", path, replacement, RightsActor.groups("kommune_a"));
        assertEquals(403, viewer.path("status").asInt());
        var creator = system.grant("PUT", path, replacement, RightsActor.creator());
        assertEquals(400, creator.path("status").asInt());
        samePersistedGrant(existing, system.grant("GET", path, null, RightsActor.creator()).path("body"));
    }

    static void samePersistedGrant(JsonNode expected, JsonNode actual) {
        ObjectNode left = expected.deepCopy(), right = actual.deepCopy();
        for (String field : List.of("createdAt", "updatedAt")) {
            var a = java.time.OffsetDateTime.parse(left.path(field).asText());
            var b = java.time.OffsetDateTime.parse(right.path(field).asText());
            assertTrue(java.time.Duration.between(a, b).abs().toNanos() <= 1000,
                    "Only PostgreSQL timestamp microsecond precision may differ: " + field);
            left.remove(field); right.remove(field);
        }
        for (String field : List.of("featureIds", "georesourceIds")) {
            assertEquals(textSet(left.path(field)), textSet(right.path(field)), field);
            left.remove(field); right.remove(field);
        }
        assertEquals(left, right);
    }

    static void assertSafeError(JsonNode response) {
        var error = response.path("body");
        assertTrue(error.path("code").isTextual()); assertFalse(error.path("message").asText().isBlank());
        String text = error.toString();
        for (String forbidden : List.of("unknown-group", "unknown-geo", "b3-circle", "b3-other", "b3_spatial", "PSQL", "constraint", "SQLException"))
            assertFalse(text.contains(forbidden), "Error must not disclose resource identifiers or DB details");
    }
}
