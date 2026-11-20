package de.hsbo.kommonitor.datamanagement.spatialaccess.consistency;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.geotools.api.data.Transaction;
import org.geotools.geopkg.GeoPackage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Compare business IDs only within one resource/principal/time context. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OutputConsistencyTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String A = "11111111-1111-1111-1111-111111111111";
    private static final String B = "22222222-2222-2222-2222-222222222222";
    private static final List<String> RESOURCES = List.of("indicator", "b3-geo-a", "b3-geo-b");
    private ConsistencyHarness harness;
    private TimeZone previousTimeZone;

    record Comparison(String resource, String principal, String date) { }

    @BeforeAll void start() throws Exception {
        previousTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        harness = new ConsistencyHarness();
        harness.start();
    }

    @AfterAll void stop() {
        try { if (harness != null) harness.close(); }
        finally { if (previousTimeZone != null) TimeZone.setDefault(previousTimeZone); }
    }

    @BeforeEach void seed() throws Exception {
        harness.flags("false");
        harness.principal("kommune_a");
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_spatial_access_grant");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant(id,spatial_unit_id,organizational_unit_id,name,created_at,updated_at) VALUES "
                    + "('" + A + "','b3-circle','kommune_a','A',now(),now()),('" + B + "','b3-circle','kommune_b','B',now(),now())");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant_feature VALUES ('" + A + "','SR1'),('" + A + "','SR2'),('" + B + "','SR3'),('" + B + "','SR4')");
            s.executeUpdate("INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle'),('b3-geo-b','b3-circle')");
            for (String id : List.of(A, B))
                s.executeUpdate("INSERT INTO b3_spatial_access_grant_georesource VALUES ('" + id + "','b3-geo-a','b3-circle'),('" + id + "','b3-geo-b','b3-circle')");
        }
        harness.em.clear();
    }

    static Stream<Comparison> comparisonGroups() {
        return RESOURCES.stream().flatMap(resource -> Stream.of("kommune_a", "kommune_b", "both")
                .flatMap(principal -> Stream.of("", "/2024/6/30")
                        .map(date -> new Comparison(resource, principal, date))));
    }

    @ParameterizedTest(name = "same resource/principal/time {0}")
    @MethodSource("comparisonGroups")
    void businessIdsMatchAcrossReadValuesSinglesAndExport(Comparison group) throws Exception {
        harness.principal(group.principal().equals("both") ? new String[]{"kommune_a", "kommune_b"}
                : new String[]{group.principal()});
        Set<String> expected = group.resource().equals("indicator")
                ? switch (group.principal()) {
                    case "kommune_a" -> Set.of("SR1", "SR2");
                    case "kommune_b" -> Set.of("SR3", "SR4");
                    default -> Set.of("SR1", "SR2", "SR3", "SR4");
                }
                : switch (group.principal()) {
                    case "kommune_a" -> Set.of("inside-sr1", "border-sr1-sr2");
                    case "kommune_b" -> Set.of("inside-sr3");
                    default -> Set.of("inside-sr1", "border-sr1-sr2", "inside-sr3");
                };
        assertGroup(group.resource(), group.date(), expected);
    }

    @ParameterizedTest(name = "Exact A/B allocation {0}")
    @MethodSource("exactMunicipalities")
    void exactMunicipalityAllocationMatchesAcrossIndicatorReadPaths(Comparison group) throws Exception {
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_spatial_access_grant_feature WHERE grant_id='" + B + "' AND feature_id='SR4'");
        }
        harness.em.clear();
        harness.principal(group.principal());
        assertGroup("indicator", group.date(), group.principal().equals("kommune_a")
                ? Set.of("SR1", "SR2") : Set.of("SR3"));
    }

    static Stream<Comparison> exactMunicipalities() {
        return Stream.of("kommune_a", "kommune_b").flatMap(principal -> Stream.of("", "/2024/6/30")
                .map(date -> new Comparison("indicator", principal, date)));
    }

    @ParameterizedTest(name = "Spatial singles {0}")
    @MethodSource("spatialPrincipals")
    void spatialSingleObjectsAndRecordsUniteToTheList(String principal) throws Exception {
        harness.principal(principal.equals("both") ? new String[]{"kommune_a", "kommune_b"} : new String[]{principal});
        Set<String> expected = switch (principal) {
            case "kommune_a" -> Set.of("SR1", "SR2");
            case "kommune_b" -> Set.of("SR3", "SR4");
            default -> Set.of("SR1", "SR2", "SR3", "SR4");
        };
        String prefix = "/management/spatial-units/b3-circle/singleFeature/";
        Set<String> singles = new TreeSet<>();
        Set<String> records = new TreeSet<>();
        JsonNode missing = json(get(prefix + "missing"));
        JsonNode missingRecord = json(get(prefix + "missing/singleFeatureRecord/999999"));
        try (var c = harness.database.connection(); var s = c.createStatement();
             var rows = s.executeQuery("SELECT fid,\"ID\" FROM b3_circle_features ORDER BY fid")) {
            while (rows.next()) {
                String id = rows.getString("ID");
                var single = get(prefix + id);
                var record = get(prefix + id + "/singleFeatureRecord/" + rows.getLong("fid"));
                Set<String> singleIds = jsonIds(single);
                Set<String> recordIds = jsonIds(record);
                assertEquals(expected.contains(id) ? Set.of(id) : Set.of(), singleIds);
                assertEquals(expected.contains(id) ? Set.of(id) : Set.of(), recordIds);
                singles.addAll(singleIds); records.addAll(recordIds);
                if (!expected.contains(id)) {
                    assertEquals(missing, json(single));
                    assertEquals(missingRecord, json(record));
                }
            }
        }
        Set<String> list = jsonIds(get("/management/spatial-units/b3-circle/allFeatures"));
        assertEquals(expected, list);
        assertEquals(list, singles, "Union of all allowed single objects");
        assertEquals(list, records, "Union includes both physical versions of SR4 once as a business ID");
        // There is no dated single API. Compare each list with records valid on that same date.
        Set<String> datedRecords = new TreeSet<>();
        try (var c = harness.database.connection(); var s = c.createStatement(); var rows = s.executeQuery(
                "SELECT fid,\"ID\" FROM b3_circle_features WHERE \"validStartDate\" <= DATE '2024-06-30' "
                        + "AND (\"validEndDate\" IS NULL OR \"validEndDate\" >= DATE '2024-06-30')")) {
            while (rows.next()) datedRecords.addAll(jsonIds(get(prefix + rows.getString("ID")
                    + "/singleFeatureRecord/" + rows.getLong("fid"))));
        }
        Set<String> dated = jsonIds(get("/management/spatial-units/b3-circle/2024/6/30"));
        assertEquals(expected, dated);
        assertEquals(dated, datedRecords, "Records selected by explicit validity match the dated list");
    }

    static Stream<String> spatialPrincipals() { return Stream.of("kommune_a", "kommune_b", "both"); }

    @Test void publicIndicatorIsCompleteForAnAnonymousRequestAndAMunicipalityDespiteGrants() throws Exception {
        // Metadata alone must not open the private join.
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE metadataindicators SET ispublic=true WHERE datasetid='b3-population'");
        }
        harness.em.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        harness.provider = null;
        assertEquals(404, get("/management/public/indicators/b3-population/b3-circle").getResponse().getStatus());
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE indicatorspatialunits SET ispublic=true WHERE entryid='b3-join-population'");
        }
        harness.em.clear();
        assertNull(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
        Set<String> all = Set.of("SR1", "SR2", "SR3", "SR4");
        for (String date : List.of("", "/2024/6/30")) {
            assertEquals(all, jsonIds(get("/management/public/indicators/b3-population/b3-circle" + date)));
        }
        harness.principal("kommune_a");
        for (String date : List.of("", "/2024/6/30")) {
            assertEquals(all, jsonIds(get("/management/indicators/b3-population/b3-circle" + date)));
        }
    }

    static Stream<Comparison> emptyGroups() {
        return RESOURCES.stream().flatMap(resource -> Stream.of("", "/2024/6/30")
                .map(date -> new Comparison(resource, "kommune_a", date)));
    }

    @ParameterizedTest(name = "empty subset {0}")
    @MethodSource("emptyGroups")
    void emptySubsetHas200AndAReadableGeoPackage(Comparison group) throws Exception {
        replaceAIds();
        assertGroup(group.resource(), group.date(), Set.of());
    }

    static Stream<String> geometryDates() {
        return Stream.of("/2024/6/30", "/2024/12/31", "/2025/1/1", "/2025/6/30", "", "/2019/1/1");
    }

    @ParameterizedTest(name = "SR4 X/Y reference geometry {0}")
    @MethodSource("geometryDates")
    void xyUsesTheSameReferenceGeometryWithinEachTimeGroup(String date) throws Exception {
        replaceAIds("SR4");
        // Isolated extension of SyntheticCircle, restored even after an assertion failure.
        // The last version stays open-ended, so the undated oracle stays Y in future runs.
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE b3_circle_features SET \"validEndDate\"='2024-12-31' WHERE \"ID\"='SR4' AND \"validStartDate\"='2020-01-01'");
            s.executeUpdate("UPDATE b3_circle_features SET \"validStartDate\"='2025-01-01' WHERE \"ID\"='SR4' AND \"validStartDate\"='2023-01-01'");
            s.executeUpdate("DELETE FROM b3_geo_a");
            s.executeUpdate("INSERT INTO b3_geo_a(\"ID\",\"validStartDate\",geometry) VALUES "
                    + "('X','2020-01-01',ST_SetSRID(ST_Point(7.11,51.15),4326)),"
                    + "('Y','2020-01-01',ST_SetSRID(ST_Point(7.21,51.15),4326))");
        }
        try {
            Set<String> expected = date.equals("/2019/1/1") ? Set.of()
                    : date.startsWith("/2024/") ? Set.of("X") : Set.of("Y");
            assertGroup("b3-geo-a", date, expected);
        } finally {
            try (var c = harness.database.connection(); var s = c.createStatement()) {
                s.executeUpdate("UPDATE b3_circle_features SET \"validEndDate\"='2022-12-31' WHERE \"ID\"='SR4' AND \"validStartDate\"='2020-01-01'");
                s.executeUpdate("UPDATE b3_circle_features SET \"validStartDate\"='2023-01-01' WHERE \"ID\"='SR4' AND \"validStartDate\"='2025-01-01'");
                s.executeUpdate("DELETE FROM b3_geo_a");
                s.executeUpdate("INSERT INTO b3_geo_a SELECT * FROM b3_geo_unlinked");
            }
            harness.em.clear();
        }
    }

    static Stream<Comparison> legacyEmptyExports() {
        return Stream.of("indicator", "b3-geo-a").flatMap(resource -> Stream.of("", "/2024/6/30")
                .map(date -> new Comparison(resource, "kommune_a", date)));
    }

    @ParameterizedTest(name = "no grant retains legacy error {0}")
    @MethodSource("legacyEmptyExports")
    void noGrantEmptyExportKeepsTheLegacyResponse(Comparison group) throws Exception {
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_spatial_access_grant");
        }
        assertLegacyEmpty(group);
    }

    @ParameterizedTest(name = "existing grants do not imply an effective restriction {0}")
    @MethodSource("legacyEmptyExports")
    void publicOwnerAndUnrestrictedGroupKeepTheLegacyEmptyError(Comparison group) throws Exception {
        // Presence of another user's grant is insufficient for a restricted export.
        harness.principal("kreis");
        assertLegacyEmpty(group);
        harness.flags("true");
        harness.principal("kommune_a");
        assertLegacyEmpty(group);
        harness.flags("false");
        if (group.resource().equals("indicator")) {
            harness.principal("kommune_a", "weitere");
            assertLegacyEmpty(group);
        } else {
            assertLegacyEmpty(new Comparison("b3-geo-unlinked", group.principal(), group.date()));
        }
    }

    private void assertLegacyEmpty(Comparison group) throws Exception {
        String table = table(group.resource());
        String backup = group.resource().equals("indicator") ? "b3_rights_VALUES"
                : group.resource().equals("b3-geo-unlinked") ? "b3_geo_b" : "b3_geo_unlinked";
        // Feature reads use a separate GeoTools connection, so the empty source must be committed.
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM \"" + table + "\"");
        }
        try {
            MvcResult result = get(readPath(group.resource(), group.date()) + "/export");
            assertEquals(500, result.getResponse().getStatus());
            JsonNode error = JSON.readTree(result.getResponse().getContentAsByteArray());
            String message = group.resource().equals("indicator")
                    ? "No valid features could be retrieved for indicator b3-population"
                        + (group.date().isEmpty() ? " and spatial unit b3-circle."
                            : ". and spatial unit b3-circle for date 2024-6-30.")
                    : "No valid features could be retrieved for georesource " + group.resource()
                        + (group.date().isEmpty() ? "." : " for date 2024-6-30.");
            // Pin the complete legacy ErrorType, not just a generic server-error status.
            assertEquals(JSON.valueToTree(Map.of("label", "java.lang.Exception", "type", "Exception",
                    "message", message)), error);
            assertEquals("application/json", result.getResponse().getContentType());
            assertFalse(result.getResponse().containsHeader("Content-Disposition"));
        } finally {
            try (var c = harness.database.connection(); var s = c.createStatement()) {
                s.executeUpdate("INSERT INTO \"" + table + "\" SELECT * FROM \"" + backup + "\"");
            }
            harness.em.clear();
        }
    }

    private void assertGroup(String resource, String date, Set<String> expected) throws Exception {
        String path = readPath(resource, date);
        Set<String> features = jsonIds(get(path));
        assertEquals(expected, features, path);
        Set<String> values = jsonIds(get(path + "/without-geometry"));
        assertEquals(features, values, "properties must have the same business IDs");
        assertEquals(features, exportIds(get(path + "/export")), "GeoPackage business IDs");
        if (resource.equals("indicator")) {
            String areaPath = "/management/spatial-units/b3-circle" + (date.isEmpty() ? "/allFeatures" : date);
            assertEquals(features, jsonIds(get(areaPath)), "same permitted spatial-unit IDs");
        }
        // The API has no dated single-object operation; do not mix time contexts.
        if (date.isEmpty()) assertSingles(resource, features);
    }

    private void assertSingles(String resource, Set<String> expected) throws Exception {
        String prefix = basePath(resource) + "/singleFeature/";
        Set<String> singles = new TreeSet<>();
        Set<String> records = new TreeSet<>();
        JsonNode missing = json(get(prefix + "missing"));
        JsonNode missingRecord = json(get(prefix + "missing/singleFeatureRecord/999999"));
        try (var c = harness.database.connection(); var s = c.createStatement();
             var rows = s.executeQuery("SELECT fid,\"ID\" FROM \"" + table(resource) + "\"")) {
            while (rows.next()) {
                String id = rows.getString("ID");
                MvcResult single = get(prefix + id);
                MvcResult record = get(prefix + id + "/singleFeatureRecord/" + rows.getLong("fid"));
                singles.addAll(jsonIds(single));
                records.addAll(jsonIds(record));
                if (!expected.contains(id)) {
                    assertEquals(missing, json(single), "outside subset equals missing object");
                    assertEquals(missingRecord, json(record), "outside subset equals missing record");
                }
            }
        }
        assertEquals(expected, singles, "union of single objects");
        assertEquals(expected, records, "union of single records");
    }

    private static String table(String resource) {
        return resource.equals("indicator") ? "b3_population_VALUES" : resource.replace('-', '_');
    }

    private static String basePath(String resource) {
        return resource.equals("indicator") ? "/management/indicators/b3-population/b3-circle"
                : "/management/georesources/" + resource;
    }

    private static String readPath(String resource, String date) {
        return basePath(resource) + (date.isEmpty() && !resource.equals("indicator") ? "/allFeatures" : date);
    }

    private void replaceAIds(String... ids) throws Exception {
        try (var c = harness.database.connection();
             var delete = c.prepareStatement("DELETE FROM b3_spatial_access_grant_feature WHERE grant_id=?::uuid");
             var insert = c.prepareStatement("INSERT INTO b3_spatial_access_grant_feature VALUES (?::uuid,?)")) {
            delete.setString(1, A); delete.executeUpdate();
            for (String id : ids) { insert.setString(1, A); insert.setString(2, id); insert.executeUpdate(); }
        }
        harness.em.clear();
    }

    private MvcResult perform(String path) throws Exception {
        return harness.mvc.perform(MockMvcRequestBuilders.get(path).accept("*/*")
                .param("simplifyGeometries", "original").param("format", "gpkg")).andReturn();
    }

    private MvcResult get(String path) throws Exception {
        return new TransactionTemplate(harness.transactions).execute(status -> {
            try { return perform(path); }
            catch (Exception e) { throw new IllegalStateException(e); }
            finally { status.setRollbackOnly(); }
        });
    }

    private static JsonNode json(MvcResult result) throws Exception {
        assertEquals(200, result.getResponse().getStatus(), result.getResponse().getContentAsString());
        return JSON.readTree(result.getResponse().getContentAsByteArray());
    }

    private static Set<String> jsonIds(MvcResult result) throws Exception {
        JsonNode body = json(result);
        JsonNode rows = body.isArray() ? body : body.get("features");
        assertNotNull(rows, "FeatureCollection or property array required");
        assertTrue(rows.isArray());
        Set<String> ids = new TreeSet<>();
        for (JsonNode row : rows) {
            JsonNode id = (row.has("properties") ? row.get("properties") : row).get("ID");
            assertNotNull(id, "business ID must be present, never use generated feature IDs");
            ids.add(id.asText());
        }
        return ids;
    }

    private static Set<String> exportIds(MvcResult result) throws Exception {
        assertEquals(200, result.getResponse().getStatus(), "The export returns a file, including an empty subset");
        assertEquals("application/octet-stream", result.getResponse().getContentType());
        assertTrue(Objects.requireNonNull(result.getResponse().getHeader("Content-Disposition")).contains(".gpkg"));
        var file = Files.createTempFile("b3-consistency-", ".gpkg");
        try {
            Files.write(file, result.getResponse().getContentAsByteArray());
            Set<String> ids = new TreeSet<>();
            try (var gpkg = new GeoPackage(file.toFile())) {
                // contents() cannot parse GeoTools 32.4's lowercase features value.
                try (var c = gpkg.getDataSource().getConnection(); var s = c.createStatement();
                     var rows = s.executeQuery("SELECT data_type, srs_id FROM gpkg_contents")) {
                    assertTrue(rows.next());
                    assertEquals("features", rows.getString(1));
                    assertEquals(4326, rows.getInt(2));
                    assertFalse(rows.next());
                }
                assertEquals(1, gpkg.features().size());
                var entry = gpkg.features().get(0);
                assertEquals(4326, entry.getSrid());
                try (var reader = gpkg.reader(entry, null, Transaction.AUTO_COMMIT)) {
                    assertNotNull(reader.getFeatureType().getDescriptor("ID"));
                    assertNotNull(reader.getFeatureType().getGeometryDescriptor());
                    while (reader.hasNext()) ids.add(reader.next().getAttribute("ID").toString());
                }
            }
            return ids;
        } finally { Files.deleteIfExists(file); }
    }
}
