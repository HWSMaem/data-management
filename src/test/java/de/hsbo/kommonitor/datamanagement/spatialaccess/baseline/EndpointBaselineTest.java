package de.hsbo.kommonitor.datamanagement.spatialaccess.baseline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.geotools.geopkg.GeoPackage;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Repaired pre-grant behavior. Recording is an explicit, revision-guarded operation. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndpointBaselineTest {
    static final Path ROOT = Path.of("src/test/resources/spatialaccess/baseline");
    static final ObjectMapper JSON = new ObjectMapper();
    BaselineHarness harness;
    TimeZone originalTimeZone;
    record Endpoint(String category, String method, String template, String rights) {
        String path() {
            return template.replace("{indicatorId}", "b3-population").replace("{spatialUnitId}", "b3-circle")
                    .replace("{georesourceId}", "b3-geo-a").replace("{hierarchyId}", "b3-hierarchy")
                    .replace("{year}", "2024").replace("{month}", "1").replace("{day}", "1")
                    .replace("{featureId}", template.contains("georesources") ? "inside-sr1" : "SR1")
                    .replace("{featureRecordId}", "1");
        }
        String key() { return method + " " + template; }
    }

    @BeforeAll void start() throws Exception {
        originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        harness = new BaselineHarness();
        harness.start();
    }

    @AfterAll void stop() {
        try { if (harness != null) harness.close(); }
        finally { if (originalTimeZone != null) TimeZone.setDefault(originalTimeZone); }
    }

    @Test void repairedSingleRecordReturnsOrdinaryIdentifier() throws Exception {
        harness.flags("true");
        var route = endpoints().get(14);
        var actual = (Map<?,?>) response(route);
        assertEquals(200, actual.get("status"));
        JsonNode body = JSON.valueToTree(actual.get("body"));
        assertEquals(1, body.size());
        assertEquals("SR1", body.get(0).path("ID").asText());
        assertEquals("11", body.get(0).path("DATE_2024-01-01").asText());
        for (String path : List.of(route.path().replace("/singleFeature/SR1/", "/singleFeature/missing/"),
                route.path().replace("/singleFeatureRecord/1", "/singleFeatureRecord/2"))) {
            var missing = (Map<?,?>) response(new Endpoint("feature", "GET", path, "Join"));
            assertEquals(200, missing.get("status"));
            assertEquals(JSON.createArrayNode(), JSON.valueToTree(missing.get("body")));
        }
    }

    @Test void metadataAndJoinUseTheirOwnRights() throws Exception {
        harness.flags("false");
        harness.principal("kommune_a");
        assertEquals(200, status("/management/indicators/b3-different-rights"));
        assertEquals(403, status("/management/indicators/b3-different-rights/b3-circle"));
        harness.principal("kommune_b");
        assertEquals(403, status("/management/indicators/b3-different-rights"));
        assertEquals(200, status("/management/indicators/b3-different-rights/b3-circle"));
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE metadataindicators SET ispublic=true WHERE datasetid='b3-public-metadata'");
        }
        harness.em.clear();
        assertEquals(200, status("/management/public/indicators/b3-public-metadata"));
        assertEquals(404, status("/management/public/indicators/b3-public-metadata/b3-circle"));
    }

    @Test void d10EmptyReferenceValuesArePresentAsAnArray() throws Exception {
        harness.flags("true"); harness.principal("kommune_a");
        for (var route : endpoints()) {
            if (!route.rights.equals("Indikatormetadaten") || route.template.endsWith("/permissions")) continue;
            JsonNode body = JSON.valueToTree(((Map<?,?>) response(route)).get("body"));
            JsonNode population = body.isArray() ? findIndicator(body, "b3-population") : body;
            assertEquals(2, population.path("regionalReferenceValues").size());
            if (body.isArray()) {
                JsonNode empty = findIndicator(body, "b3-different-rights");
                if (!empty.isMissingNode()) assertEquals(JSON.createArrayNode(), empty.get("regionalReferenceValues"));
            }
        }
        var empty = (Map<?,?>) response(new Endpoint("supplement", "GET", "/management/indicators/b3-different-rights", "Indikatormetadaten"));
        assertEquals(JSON.createArrayNode(), JSON.valueToTree(empty.get("body")).get("regionalReferenceValues"));
    }

    @Test void hierarchyVisibilityUsesPublicFlagAndTenantMembership() throws Exception {
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE spatialunithierarchies SET ispublic=false WHERE id='b3-hierarchy'");
        }
        try {
            harness.em.clear(); harness.principal("kommune_a");
            assertEquals(200, status("/management/spatial-unit-hierarchies/b3-hierarchy"));
            assertEquals(404, status("/management/public/spatial-unit-hierarchies/b3-hierarchy"));
            harness.principal();
            assertEquals(404, status("/management/spatial-unit-hierarchies/b3-hierarchy"));
            var list = (Map<?,?>) response(new Endpoint("supplement", "GET", "/management/spatial-unit-hierarchies", "Hierarchy"));
            assertEquals(JSON.createArrayNode(), JSON.valueToTree(list.get("body")));
        } finally {
            try (var c = harness.database.connection(); var s = c.createStatement()) {
                s.executeUpdate("UPDATE spatialunithierarchies SET ispublic=true WHERE id='b3-hierarchy'");
            }
            harness.em.clear();
        }
    }

    static JsonNode findIndicator(JsonNode list, String id) {
        for (JsonNode item : list) if (id.equals(item.path("indicatorId").asText())) return item;
        return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
    }

    int status(String path) throws Exception {
        return (int) ((Map<?,?>) response(new Endpoint("supplement", "GET", path, ""))).get("status");
    }

    static List<Endpoint> endpoints() throws Exception {
        return Files.readAllLines(ROOT.resolve("endpoints.tsv")).stream().skip(1).map(line -> {
            String[] p = line.split("\t"); return new Endpoint(p[0], p[1], p[2], p[3]);
        }).toList();
    }

    @TestFactory Stream<DynamicTest> referenceResponses() throws Exception {
        List<Endpoint> routes = endpoints();
        assertEquals(68, routes.size());
        assertEquals(40, routes.stream().filter(e -> e.category.equals("feature")).count());
        assertEquals(68, routes.stream().map(Endpoint::key).distinct().count());
        List<DynamicTest> tests = new ArrayList<>();
        for (String flag : List.of("true", "false", "null")) {
            for (String actor : List.of("reader", "unrelated", "groupless")) {
                // Public variants do not depend on an authenticated actor.
                for (Endpoint route : routes) {
                    if (route.template.contains("/public/") && !actor.equals("reader")) continue;
                    tests.add(DynamicTest.dynamicTest(flag + " / " + actor + " / " + route.key(), () -> {
                        harness.flags(flag);
                        switch (actor) {
                            case "reader" -> harness.principal("kommune_a");
                            case "unrelated" -> harness.principal("untergruppe");
                            default -> harness.principal();
                        }
                        Object actual = response(route);
                        if (flag.equals("true") && actor.equals("reader")) {
                            // Existing public spatial-unit controller/interface parameter mismatch.
                            int expected = Set.of(37, 39).contains(routes.indexOf(route)) ? 404 : 200;
                            assertEquals(expected, ((Map<?,?>) actual).get("status"), JSON.writeValueAsString(actual));
                        }
                        String name = flag + "-" + actor + "-" + String.format("%02d", routes.indexOf(route)) + ".json";
                        Path reference = ROOT.resolve("responses").resolve(name);
                        assertReference(JSON.readTree(Files.readString(reference)), JSON.valueToTree(actual), name, route.key());
                    }));
                }
            }
        }
        return tests.stream();
    }

    static boolean isNullFailure(JsonNode response) {
        return response.path("body").path("type").asText().equals("NullPointerException")
                || response.path("exception").path("type").asText().equals("java.lang.NullPointerException");
    }

    static void assertReference(JsonNode expected, JsonNode actual, String referenceFile, String route) throws Exception {
        // Null-visibility exceptions are explicit and limited to the accepted 18 technical failures.
        // Reuse a full, unchanged denied/empty baseline response for each replacement.
        JsonNode deviations = JSON.readTree(Files.readString(ROOT.resolve("null-visibility-exceptions.json")));
        for (JsonNode deviation : deviations) {
            if (!referenceFile.equals(deviation.path("referenceFile").asText())) continue;
            assertTrue(isNullFailure(expected), referenceFile);
            assertEquals(deviation.get("oldStatus"), expected.get("status"), referenceFile);
            String oldError = expected.has("exception") ? expected.path("exception").path("type").asText()
                    : expected.path("body").path("type").asText();
            assertEquals(deviation.path("oldError").asText(), oldError, referenceFile);
            JsonNode replacement = JSON.readTree(Files.readString(ROOT.resolve("responses")
                    .resolve(deviation.path("replacementReferenceFile").asText())));
            assertEquals(deviation.get("newStatus"), replacement.get("status"), referenceFile);
            assertEquals(replacement, actual, referenceFile + " / " + route);
            return;
        }
        assertEquals(expected, actual, referenceFile + " / " + route);
    }

    Object response(Endpoint route) throws Exception {
        MockHttpServletRequestBuilder request = route.method.equals("POST")
                ? MockMvcRequestBuilders.post(route.path()).contentType("application/json").content("{\"ids\":[\"b3-population\",\"b3-geo-a\"],\"topicIds\":[]}")
                : MockMvcRequestBuilders.get(route.path());
        request.accept("*/*").param("simplifyGeometries", "original").param("format", "gpkg");
        harness.em.getTransaction().begin();
        try {
            org.springframework.test.web.servlet.MvcResult result;
            try { result = harness.mvc.perform(request).andReturn(); }
            catch (jakarta.servlet.ServletException failure) {
                // No servlet-container error rendering is installed in standalone MockMvc.
                // Report the observed unhandled NPE, never invent an HTTP status/body.
                if (!(failure.getCause() instanceof NullPointerException cause)) throw failure;
                Map<String,Object> unhandled = new TreeMap<>();
                unhandled.put("route", route.key()); unhandled.put("status", null);
                unhandled.put("transport", "unhandled-exception");
                unhandled.put("exception", Map.of("type", cause.getClass().getName(), "message", cause.getMessage()));
                return unhandled;
            }
            assertNotNull(result.getHandler(), "Every matrix row must reach a real controller");
            int status = result.getResponse().getStatus();
            byte[] bytes = result.getResponse().getContentAsByteArray();
            Object body;
            if (route.template.endsWith("/export") && status == 200) body = geoPackage(bytes);
            else body = bytes.length == 0 ? "" : canonical(JSON.readTree(bytes));
            // A broken harness must never become a recorded reference response.
            String serialized = JSON.writeValueAsString(body);
            for (String forbidden : List.of("SQLGrammarException", "LazyInitializationException", "InvalidDataAccess", "JDBCConnectionException", "BeanCreationException", "PSQLException"))
                assertFalse(serialized.contains(forbidden), serialized);
            if (route.template.contains("/georesources/") && route.template.endsWith("/schema") && status == 200) {
                Object stored = harness.em.createNativeQuery("SELECT jsonschema FROM metadatageoresources WHERE datasetid='b3-geo-a'", String.class).getSingleResult();
                assertNotNull(stored, "The existing schema GET persists its derived schema inside this disposable transaction");
                assertEquals(JSON.valueToTree(body), JSON.valueToTree(canonical(JSON.readTree(stored.toString()))));
            }
            Map<String,Object> response = new TreeMap<>();
            response.put("route", route.key()); response.put("status", status); response.put("body", body);
            response.put("contentType", result.getResponse().getContentType());
            response.put("contentDisposition", result.getResponse().getHeader("Content-Disposition"));
            response.put("wwwAuthenticate", result.getResponse().getHeader("WWW-Authenticate"));
            return response;
        } finally {
            harness.em.getTransaction().rollback();
            harness.em.clear();
        }
    }

    static Object canonical(JsonNode node) {
        return canonical(node, "");
    }

    static Object canonical(JsonNode node, String field) {
        if (node.isObject()) {
            Map<String,Object> map = new TreeMap<>();
            node.fields().forEachRemaining(e -> map.put(e.getKey(), canonical(e.getValue(), e.getKey())));
            return map;
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            node.forEach(n -> list.add(canonical(n, field)));
            // Only unordered resource collections/sets are normalized. Coordinates,
            // bounding boxes, hierarchy members and other ordered arrays retain order.
            if (Set.of("", "features", "regionalReferenceValues", "permissions", "userPermissions", "tags", "applicableSpatialUnits", "ogcServices").contains(field))
                list.sort(Comparator.comparing(v -> { try { return JSON.writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); } }));
            return list;
        }
        return JSON.convertValue(node, Object.class);
    }

    static Object geoPackage(byte[] bytes) throws Exception {
        Path file = Files.createTempFile(ROOT, "gpkg-", ".gpkg");
        try {
            Files.write(file, bytes);
            try (var gpkg = new GeoPackage(file.toFile())) {
                List<Object> tables = new ArrayList<>();
                for (var entry : gpkg.features()) {
                    List<Object> features = new ArrayList<>();
                    try (var reader = gpkg.reader(entry, null, null)) {
                        while (reader.hasNext()) {
                            var feature = reader.next();
                            Map<String,Object> properties = new TreeMap<>();
                            for (var property : feature.getProperties()) {
                                Object value = property.getValue();
                                properties.put(property.getName().toString(), value == null ? null
                                        : value instanceof java.util.Date date ? java.time.Instant.ofEpochMilli(date.getTime()).toString() : value.toString());
                            }
                            features.add(properties);
                        }
                    }
                    features.sort(Comparator.comparing(Object::toString));
                    tables.add(Map.of("table", entry.getTableName(), "srid", entry.getSrid(), "features", features));
                }
                assertFalse(tables.isEmpty(), "A successful export must contain a readable feature table");
                return tables;
            }
        } finally { Files.deleteIfExists(file); }
    }
}
