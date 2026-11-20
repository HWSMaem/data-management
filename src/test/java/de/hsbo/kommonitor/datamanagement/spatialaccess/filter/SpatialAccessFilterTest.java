package de.hsbo.kommonitor.datamanagement.spatialaccess.filter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialAccessFilter;
import org.geotools.geopkg.GeoPackage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Actual managers, HTTP bindings, exports and PostGIS. Baseline fixtures stay unchanged. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpatialAccessFilterTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String A = "11111111-1111-1111-1111-111111111111";
    private static final String B = "22222222-2222-2222-2222-222222222222";
    private FilterHarness harness;
    private TimeZone originalTimeZone;
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Map<Logger, Level> levels = new HashMap<>();

    @BeforeAll void start() throws Exception {
        originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        harness = new FilterHarness();
        harness.start();
        logs.start();
        String base = "de.hsbo.kommonitor.datamanagement.";
        for (String name : List.of("api.impl.indicators.IndicatorsManager", "api.impl.indicators.IndicatorsController",
                "api.impl.indicators.IndicatorsPublicController", "api.impl.georesources.GeoresourcesManager",
                "api.impl.georesources.GeoresourcesController", "api.impl.georesources.GeorecourcesPublicController",
                "api.impl.spatialunits.SpatialUnitsManager", "api.impl.spatialunits.SpatialUnitsController",
                "api.impl.spatialunits.SpatialUnitsPublicController", "features.management.IndicatorDatabaseHandler",
                "features.management.SpatialFeatureDatabaseHandler", "api.impl.accesscontrol.spatial.SpatialAccessResolver")) {
            Logger logger = (Logger) LoggerFactory.getLogger(base + name);
            levels.put(logger, logger.getLevel());
            logger.setLevel(Level.DEBUG);
            logger.addAppender(logs);
        }
    }

    @AfterAll void stop() {
        levels.forEach((logger, level) -> { logger.detachAppender(logs); logger.setLevel(level); });
        logs.stop();
        try { if (harness != null) harness.close(); }
        finally { if (originalTimeZone != null) TimeZone.setDefault(originalTimeZone); }
    }

    @BeforeEach void seed() throws Exception {
        harness.flags("false");
        harness.principal("kommune_a");
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_spatial_access_grant");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant(id,spatial_unit_id,organizational_unit_id,name,created_at,updated_at) VALUES "
                    + "('" + A + "','b3-circle','kommune_a','A',now(),now()),('" + B + "','b3-circle','kommune_b','B',now(),now())");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant_feature VALUES ('" + A + "','SR1'),('" + B + "','SR3')");
            s.executeUpdate("INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle'),('b3-geo-b','b3-circle')");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant_georesource VALUES ('" + A + "','b3-geo-a','b3-circle'),('" + B + "','b3-geo-b','b3-circle')");
        }
        harness.em.clear();
        logs.list.clear();
    }

    static Stream<Integer> fortyRoutes() { return IntStream.range(0, 40).boxed(); }

    @ParameterizedTest(name = "feature route {0}")
    @MethodSource("fortyRoutes")
    void allFortyRoutesAndTheirLogs(int index) throws Exception {
        String template = routes().get(index);
        boolean publicRoute = template.contains("/public/");
        if (publicRoute) harness.flags("true");
        MvcResult response = get(path(template));
        // Existing public spatial-unit single bindings remain deliberately unchanged.
        if (Set.of(37, 39).contains(index)) {
            assertEquals(404, response.getResponse().getStatus());
        } else {
            assertEquals(200, response.getResponse().getStatus(), response.getResponse().getContentAsString());
            Set<String> ids = ids(response, template.endsWith("/export"));
            boolean single = template.contains("singleFeature");
            if (template.contains("georesources")) {
                assertEquals(single ? Set.of("inside-sr1") : publicRoute
                        ? Set.of("inside-sr1", "inside-sr3", "border-sr1-sr2", "sr4-old-only")
                        : Set.of("inside-sr1", "border-sr1-sr2"), ids);
            } else {
                assertEquals(single || !publicRoute ? Set.of("SR1") : Set.of("SR1", "SR2", "SR3", "SR4"), ids);
            }
        }
        assertDataPoorInfoLogs();
        if (!publicRoute) assertTrue(logs.list.stream().anyMatch(event -> event.getLevel() == Level.DEBUG
                && event.getFormattedMessage().contains("result=TEILMENGE")), "Resolution must be observable on DEBUG");
    }

    @Test void d10ClearsOnlyResponseValuesInAllThreeMetadataPaths() throws Exception {
        for (String path : List.of("/management/indicators", "/management/indicators/filter", "/management/indicators/b3-population")) {
            JsonNode body = json(path.endsWith("/filter") ? post(path) : get(path));
            JsonNode indicator = body.isArray() ? find(body, "indicatorId", "b3-population") : body;
            assertEquals(JSON.createArrayNode(), indicator.get("regionalReferenceValues"));
        }
        try (var c = harness.database.connection(); var s = c.createStatement();
             var result = s.executeQuery("SELECT count(*) FROM metadataindicators_regionalreferencevalues")) {
            assertTrue(result.next()); assertEquals(2, result.getInt(1));
        }
        harness.principal("kreis");
        assertEquals(2, json(get("/management/indicators/b3-population")).path("regionalReferenceValues").size());
        harness.principal("kommune_a", "weitere");
        assertEquals(2, json(get("/management/indicators/b3-population")).path("regionalReferenceValues").size());
        harness.flags("true"); harness.principal("kommune_a");
        assertEquals(2, json(get("/management/indicators/b3-population")).path("regionalReferenceValues").size());
    }

    @Test void twoAreaSubtractionCaseHidesSum33AndTheBlockedValue22() throws Exception {
        // Exclusive TD04 variant. Restore all changed fixture rows for subsequent tests.
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_circle_features WHERE \"ID\" IN ('SR3','SR4')");
            s.executeUpdate("DELETE FROM \"b3_population_VALUES\" WHERE \"ID\" IN ('SR3','SR4')");
            s.executeUpdate("DELETE FROM metadataindicators_regionalreferencevalues WHERE dataset_id='b3-population'");
            s.executeUpdate("INSERT INTO metadataindicators_regionalreferencevalues VALUES ('b3-population','b3-sum-2024')");
            s.executeUpdate("UPDATE regionalreferencevaluetype SET regionalsum=33,regionalaverage=16.5 WHERE mappingid='b3-sum-2024'");
        }
        harness.em.clear();
        try {
            harness.principal("kreis");
            JsonNode control = json(get("/management/indicators/b3-population"));
            assertEquals(1, control.path("regionalReferenceValues").size());
            assertEquals(33.0, control.path("regionalReferenceValues").get(0).path("regionalSum").asDouble());
            JsonNode values = json(get("/management/indicators/b3-population/b3-circle/2024/6/30/without-geometry"));
            assertEquals(2, values.size());
            assertEquals(Set.of("SR1", "SR2"), ids(get("/management/indicators/b3-population/b3-circle/2024/6/30"), false));
            Map<String, Double> expected = Map.of("SR1", 11.0, "SR2", 22.0);
            for (JsonNode row : values) assertEquals(expected.get(row.path("ID").asText()), row.path("DATE_2024-01-01").asDouble());
            harness.principal("kommune_a");
            for (String path : List.of("/management/indicators", "/management/indicators/filter", "/management/indicators/b3-population")) {
                JsonNode body = json(path.endsWith("/filter") ? post(path) : get(path));
                JsonNode indicator = body.isArray() ? find(body, "indicatorId", "b3-population") : body;
                assertEquals(JSON.createArrayNode(), indicator.get("regionalReferenceValues"), path);
            }
            JsonNode restricted = json(get("/management/indicators/b3-population/b3-circle/2024/6/30/without-geometry"));
            assertEquals(1, restricted.size());
            assertEquals("SR1", restricted.get(0).path("ID").asText());
            assertEquals(11.0, restricted.get(0).path("DATE_2024-01-01").asDouble());
            assertEquals(Set.of("SR1"), ids(get("/management/indicators/b3-population/b3-circle/2024/6/30"), false));
            harness.principal("kreis");
            assertEquals(33.0, json(get("/management/indicators/b3-population")).path("regionalReferenceValues").get(0).path("regionalSum").asDouble(),
                    "Response filtering must leave the stored reference sum intact");
        } finally {
            try (var c = harness.database.connection(); var s = c.createStatement()) {
                s.executeUpdate("INSERT INTO \"b3_population_VALUES\" SELECT * FROM \"b3_rights_VALUES\" WHERE \"ID\" IN ('SR3','SR4')");
                s.executeUpdate("INSERT INTO b3_circle_features (fid,\"ID\",\"NAME\",\"validStartDate\",\"validEndDate\",geometry) VALUES "
                        + "(3,'SR3','SR3','2020-01-01',NULL,ST_MakeEnvelope(7.0,51.1,7.1,51.2,4326)),"
                        + "(4,'SR4','SR4 old','2020-01-01','2022-12-31',ST_MakeEnvelope(7.1,51.1,7.2,51.2,4326)),"
                        + "(5,'SR4','SR4 current','2023-01-01',NULL,ST_MakeEnvelope(7.12,51.1,7.22,51.2,4326))");
                s.executeUpdate("INSERT INTO metadataindicators_regionalreferencevalues VALUES ('b3-population','b3-sum-2021')");
                s.executeUpdate("UPDATE regionalreferencevaluetype SET regionalsum=110,regionalaverage=27.5 WHERE mappingid='b3-sum-2024'");
            }
            harness.em.clear();
        }
    }

    @Test void multipleGroupsUnionAndAnUnrestrictedReaderPreserveD3() throws Exception {
        harness.principal("kommune_a", "kommune_b");
        assertEquals(Set.of("SR1", "SR3"), ids(get("/management/indicators/b3-population/b3-circle"), false));
        assertEquals(Set.of("SR1", "SR3"), ids(get("/management/spatial-units/b3-circle/allFeatures"), false));
        harness.principal("kommune_a", "weitere");
        assertEquals(Set.of("SR1", "SR2", "SR3", "SR4"), ids(get("/management/indicators/b3-population/b3-circle"), false));
        harness.principal("kreis");
        assertEquals(Set.of("SR1", "SR2", "SR3", "SR4"), ids(get("/management/spatial-units/b3-circle/allFeatures"), false));
        harness.principal("untergruppe");
        assertEquals(403, get("/management/indicators/b3-population/b3-circle").getResponse().getStatus());
    }

    @Test void d5UsesOnlyExplicitResourceLinksAndKeepsTheSchemaOperation() throws Exception {
        Set<String> all = Set.of("inside-sr1", "inside-sr3", "border-sr1-sr2", "sr4-old-only");
        assertEquals(all, ids(get("/management/georesources/b3-geo-unlinked/allFeatures"), false));
        // A reads B, but only B has a relevant grant there: A's contribution is unrestricted.
        assertEquals(all, ids(get("/management/georesources/b3-geo-b/allFeatures"), false));
        harness.em.getTransaction().begin();
        try {
            MvcResult schema = harness.mvc.perform(MockMvcRequestBuilders.get("/management/georesources/b3-geo-a/schema").accept("*/*")).andReturn();
            assertEquals(200, schema.getResponse().getStatus());
            // The schema GET retains its established write effect in the disposable transaction.
            assertNotNull(harness.em.createNativeQuery("SELECT jsonschema FROM metadatageoresources WHERE datasetid='b3-geo-a'").getSingleResult());
        } finally { harness.em.getTransaction().rollback(); harness.em.clear(); }
    }

    @Test void d12UsesInclusiveAreaVersionsAndCurrentAreasForUndatedReads() throws Exception {
        replaceIds("SR4");
        assertEquals(Set.of("sr4-old-only"), ids(get("/management/georesources/b3-geo-a/2022/12/31"), false));
        assertEquals(Set.of(), ids(get("/management/georesources/b3-geo-a/2023/1/1"), false));
        assertEquals(Set.of(), ids(get("/management/georesources/b3-geo-a/allFeatures"), false));
        assertEquals(Set.of(), ids(get("/management/georesources/b3-geo-a/singleFeature/sr4-old-only"), false));
        assertEquals(Set.of(), ids(get("/management/georesources/b3-geo-a/singleFeature/sr4-old-only/singleFeatureRecord/4"), false));
        assertEquals(Set.of(), ids(get("/management/georesources/b3-geo-a/2019/1/1"), false));
        assertEquals(Set.of("sr4-old-only"), ids(get("/management/georesources/b3-geo-a/2022/12/31/export"), true));
    }

    @Test void deniedSinglesMatchUnknownAndAnEmptyGrantReturnsEmptyCollections() throws Exception {
        for (String route : List.of("/management/indicators/b3-population/b3-circle/singleFeature/",
                "/management/spatial-units/b3-circle/singleFeature/")) {
            assertEquals(json(get(route + "missing")), json(get(route + "SR3")));
            assertEquals(json(get(route + "missing/singleFeatureRecord/3")), json(get(route + "SR3/singleFeatureRecord/3")));
        }
        String geo = "/management/georesources/b3-geo-a/singleFeature/";
        assertEquals(json(get(geo + "missing")), json(get(geo + "inside-sr3")));
        assertEquals(json(get(geo + "missing/singleFeatureRecord/2")), json(get(geo + "inside-sr3/singleFeatureRecord/2")));
        replaceIds();
        for (String route : List.of("/management/indicators/b3-population/b3-circle",
                "/management/indicators/b3-population/b3-circle/2024/1/1/without-geometry",
                "/management/spatial-units/b3-circle/allFeatures", "/management/georesources/b3-geo-a/allFeatures")) {
            assertEquals(Set.of(), ids(get(route), false));
        }
    }

    @Test void idsAreLiteralsAcrossJdbcGeoToolsAndPostgis() throws Exception {
        replaceIds("SR1' OR '1'='1", "SR1\" OR TRUE --");
        for (String route : List.of("/management/indicators/b3-population/b3-circle",
                "/management/indicators/b3-population/b3-circle/without-geometry",
                "/management/indicators/b3-population/b3-circle/singleFeature/SR1",
                "/management/indicators/b3-population/b3-circle/singleFeature/SR1/singleFeatureRecord/1",
                "/management/spatial-units/b3-circle/allFeatures", "/management/georesources/b3-geo-a/allFeatures")) {
            assertEquals(Set.of(), ids(get(route), false));
        }
        assertDataPoorInfoLogs();
    }

    @Test void joinRightsAndPathSpecificNullPublicityRemainDistinct() throws Exception {
        assertEquals(200, get("/management/indicators/b3-different-rights").getResponse().getStatus());
        assertEquals(403, get("/management/indicators/b3-different-rights/b3-circle").getResponse().getStatus());
        harness.flags("null");
        assertEquals(Set.of("SR1"), ids(get("/management/indicators/b3-population/b3-circle"), false));
        assertEquals(Set.of("SR1", "SR2", "SR3", "SR4"), ids(get("/management/public/indicators/b3-population/b3-circle"), false));
        assertEquals(404, get("/management/public/georesources/b3-geo-a/allFeatures").getResponse().getStatus());
        assertEquals(404, get("/management/public/spatial-units/b3-circle/allFeatures").getResponse().getStatus());
    }

    @Test void validQuotedBusinessIdsRemainReadableThroughAllPredicateTypes() throws Exception {
        String id = "area'quoted\"";
        try (var c = harness.database.connection();
             var area = c.prepareStatement("INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT ?,?,'2020-01-01',geometry FROM b3_circle_features WHERE \"ID\"='SR1'");
             var value = c.prepareStatement("INSERT INTO \"b3_population_VALUES\"(\"ID\",\"DATE_2024-01-01\") VALUES (?,77)")) {
            area.setString(1, id); area.setString(2, id); area.executeUpdate();
            value.setString(1, id); value.executeUpdate();
        }
        try {
            replaceIds(id);
            for (String route : List.of("/management/indicators/b3-population/b3-circle",
                    "/management/indicators/b3-population/b3-circle/without-geometry",
                    "/management/indicators/b3-population/b3-circle/2024/1/1/without-geometry",
                    "/management/spatial-units/b3-circle/allFeatures")) assertEquals(Set.of(id), ids(get(route), false));
            assertEquals(Set.of("inside-sr1", "border-sr1-sr2"), ids(get("/management/georesources/b3-geo-a/allFeatures"), false));
        } finally {
            try (var c = harness.database.connection()) {
                for (String table : List.of("b3_circle_features", "b3_population_VALUES")) {
                    try (var delete = c.prepareStatement("DELETE FROM \"" + table + "\" WHERE \"ID\"=?")) {
                        delete.setString(1, id); delete.executeUpdate();
                    }
                }
            }
        }
    }

    @Test void georesourceFilteringSelectsEachRecordGeometryRatherThanItsBusinessId() throws Exception {
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("INSERT INTO b3_geo_a(\"ID\",\"validStartDate\",\"validEndDate\",geometry) VALUES "
                    + "('changing','2020-01-01','2022-12-31',ST_SetSRID(ST_Point(7.05,51.05),4326)),"
                    + "('changing','2023-01-01',NULL,ST_SetSRID(ST_Point(7.05,51.15),4326))");
        }
        try {
            JsonNode response = json(get("/management/georesources/b3-geo-a/singleFeature/changing"));
            assertEquals(1, response.path("features").size());
            assertEquals("2022-12-31", response.path("features").get(0).path("properties").path("validEndDate").asText());
        } finally {
            try (var c = harness.database.connection(); var s = c.createStatement()) {
                s.executeUpdate("DELETE FROM b3_geo_a WHERE \"ID\"='changing'");
            }
        }
    }

    @Test void snapshotLookupFailureIsNeverAnAbsentGrant() {
        SpatialAccessGrantRepository repository = mock(SpatialAccessGrantRepository.class);
        when(repository.findAll()).thenThrow(new IllegalStateException("synthetic lookup failure"));
        assertThrows(IllegalStateException.class, () -> SpatialAccessFilter.snapshot(repository));
    }

    @Test void technicalNullGuardsReportEveryChangedBaselineResponse() throws Exception {
        try (var c = harness.database.connection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM b3_spatial_access_grant");
        }
        Path root = Path.of("src/test/resources/spatialaccess/baseline/responses");
        int changes = 0;
        try (var files = Files.list(root)) {
            for (Path file : files.sorted().toList()) {
                JsonNode expected = JSON.readTree(file.toFile());
                if (!expected.path("body").path("type").asText().equals("NullPointerException")
                        && !expected.path("exception").path("type").asText().equals("java.lang.NullPointerException")) continue;
                harness.flags("null");
                String actor = file.getFileName().toString().split("-")[1];
                switch (actor) {
                    case "reader" -> harness.principal("kommune_a");
                    case "unrelated" -> harness.principal("untergruppe");
                    default -> harness.principal();
                }
                String route = expected.path("route").asText();
                String template = route.substring(route.indexOf(' ') + 1);
                MvcResult actual = request(path(template), route.startsWith("POST "));
                int status = actual.getResponse().getStatus();
                assertTrue(status == 403 || status == 404 || (status == 200 && json(actual).isArray()
                        && json(actual).isEmpty()), file.toString());
                System.out.println("NULL_GUARD " + file.getFileName() + " " + expected.path("status") + " -> " + status);
                changes++;
            }
        }
        assertEquals(18, changes);
    }

    private void replaceIds(String... ids) throws Exception {
        try (var c = harness.database.connection(); var delete = c.prepareStatement("DELETE FROM b3_spatial_access_grant_feature WHERE grant_id=?::uuid");
             var insert = c.prepareStatement("INSERT INTO b3_spatial_access_grant_feature VALUES (?::uuid,?)")) {
            delete.setString(1, A); delete.executeUpdate();
            for (String id : ids) { insert.setString(1, A); insert.setString(2, id); insert.executeUpdate(); }
        }
        harness.em.clear();
    }

    private MvcResult get(String path) throws Exception { return request(path, false); }
    private MvcResult post(String path) throws Exception { return request(path, true); }

    private MvcResult request(String path, boolean post) throws Exception {
        var request = post ? MockMvcRequestBuilders.post(path).contentType("application/json")
                .content("{\"ids\":[\"b3-population\"],\"topicIds\":[]}") : MockMvcRequestBuilders.get(path);
        request.accept("*/*").param("simplifyGeometries", "original").param("format", "gpkg");
        harness.em.getTransaction().begin();
        try { return harness.mvc.perform(request).andReturn(); }
        finally { harness.em.getTransaction().rollback(); harness.em.clear(); }
    }

    private static JsonNode json(MvcResult response) throws Exception {
        assertEquals(200, response.getResponse().getStatus(), response.getResponse().getContentAsString());
        return JSON.readTree(response.getResponse().getContentAsByteArray());
    }

    private static Set<String> ids(MvcResult response, boolean export) throws Exception {
        assertEquals(200, response.getResponse().getStatus(), response.getResponse().getContentAsString());
        Set<String> ids = new TreeSet<>();
        if (export) {
            Path file = Files.createTempFile("b3-filter-", ".gpkg");
            try {
                Files.write(file, response.getResponse().getContentAsByteArray());
                try (var gpkg = new GeoPackage(file.toFile())) {
                    assertEquals(1, gpkg.features().size());
                    try (var reader = gpkg.reader(gpkg.features().get(0), null, null)) {
                        while (reader.hasNext()) ids.add(reader.next().getAttribute("ID").toString());
                    }
                }
            } finally { Files.deleteIfExists(file); }
        } else {
            JsonNode body = json(response);
            for (JsonNode row : body.isArray() ? body : body.path("features"))
                ids.add((row.has("properties") ? row.path("properties") : row).path("ID").asText());
        }
        return ids;
    }

    private void assertDataPoorInfoLogs() {
        for (ILoggingEvent event : logs.list) {
            if (event.getLevel() != Level.INFO) continue;
            String message = event.getFormattedMessage();
            assertFalse(message.contains("featureId") || message.contains("recordId") || message.contains("SQL command")
                    || message.contains("SR1") || message.contains("inside-sr1"), message);
        }
    }

    private static JsonNode find(JsonNode array, String field, String value) {
        for (JsonNode row : array) if (value.equals(row.path(field).asText())) return row;
        fail("Missing expected metadata"); return null;
    }

    private static List<String> routes() throws Exception {
        return Files.readAllLines(Path.of("src/test/resources/spatialaccess/baseline/endpoints.tsv")).stream()
                .skip(1).filter(line -> line.startsWith("feature\t")).map(line -> line.split("\t")[2]).toList();
    }

    private static String path(String template) {
        return template.replace("{indicatorId}", "b3-population").replace("{spatialUnitId}", "b3-circle")
                .replace("{georesourceId}", "b3-geo-a").replace("{year}", "2024").replace("{month}", "1")
                .replace("{day}", "1").replace("{featureId}", template.contains("georesources") ? "inside-sr1" : "SR1")
                .replace("{featureRecordId}", "1");
    }
}
