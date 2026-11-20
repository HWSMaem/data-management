package de.hsbo.kommonitor.datamanagement.spatialaccess.preview.api;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentService;
import de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.auth.KeycloakAdminService;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.features.management.*;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.keycloak.representations.idm.GroupRepresentation;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real PostGIS, persistence, tenant visibility and JWT parsing; no shared service or IdP. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpatialAccessGrantPreviewTest {
    private static final String ROOT = "/management/v1/spatial-access-grants";
    private final ObjectMapper json = new ObjectMapper();
    private final SpatialAccessResolver resolver = new SpatialAccessResolver();
    private final ObjectProvider<BoundaryAssignmentService> boundaries =
            new DefaultListableBeanFactory().getBeanProvider(BoundaryAssignmentService.class);
    private PostgisFixture fixture;
    private LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;
    private TransactionTemplate tx;
    private JpaTransactionManager transactions;
    private SpatialAccessGrantManager manager;
    private SpatialUnitsMetadataRepository units;
    private SpatialAccessGrantRepository grants;
    private OrganizationalUnitManager organizations;
    private AuthInfoProviderFactory providers;
    private MockMvc mvc;
    private UUID aGrant;

    @BeforeAll void start() throws Exception {
        fixture = new PostgisFixture();
        fixture.start();
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return fixture.connection(); }
            @Override public Connection getConnection(String u, String p) throws SQLException { return getConnection(); }
        });
        factory.setPackagesToScan("de.hsbo.kommonitor.datamanagement.api.impl");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none",
                "hibernate.implicit_naming_strategy", "org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl",
                "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"));
        factory.afterPropertiesSet();
        var emf = Objects.requireNonNull(factory.getObject());
        em = SharedEntityManagerCreator.createSharedEntityManager(emf);
        transactions = new JpaTransactionManager(emf);
        tx = new TransactionTemplate(transactions);
        var repositories = new JpaRepositoryFactory(em);
        units = repositories.getRepository(SpatialUnitsMetadataRepository.class);
        grants = repositories.getRepository(SpatialAccessGrantRepository.class);
        var geos = repositories.getRepository(GeoresourcesMetadataRepository.class);
        var groupRepository = repositories.getRepository(OrganizationalUnitRepository.class);
        organizations = spy(new OrganizationalUnitManager());
        ReflectionTestUtils.setField(organizations, "organizationalUnitRepository", groupRepository);
        var keycloak = mock(KeycloakAdminService.class);
        when(keycloak.getGroupByName(anyString())).thenAnswer(call -> {
            String name = call.getArgument(0);
            var group = new GroupRepresentation();
            group.setId(tx.execute(s -> groupRepository.findByName(name).getKeycloakId().toString()));
            return group;
        });
        ReflectionTestUtils.setField(organizations, "keycloakAdminService", keycloak);
        var locks = new SpatialAccessLocks();
        ReflectionTestUtils.setField(locks, "entityManager", em);
        var grantManager = new SpatialAccessGrantManager(grants, units, geos, organizations, locks, boundaries);
        ReflectionTestUtils.setField(grantManager, "entityManager", em);
        manager = transactional(grantManager);
        providers = mock(AuthInfoProviderFactory.class);
        mvc = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantPreviewController(manager, providers, resolver),
                        new SpatialAccessGrantsController(manager, providers))
                .setControllerAdvice(new SpatialAccessGrantErrorAdvice(), new SpatialAccessGrantRequestAdvice()).build();
        // Only synthetic fixture connection data enters the legacy static helper.
        try (var connection = fixture.connection()) {
            URI uri = URI.create(connection.getMetaData().getURL().substring(5));
            new DatabaseHelperUtil(units, geos, null, new MockEnvironment()
                    .withProperty("database.host", uri.getHost()).withProperty("database.port", "" + uri.getPort())
                    .withProperty("database.name", uri.getPath().substring(1))
                    .withProperty("spring.datasource.username", "b3_fixture")
                    .withProperty("spring.datasource.password", "synthetic-test-only"));
        }
    }

    @AfterAll void stop() {
        if (factory != null) factory.destroy();
        if (fixture != null) fixture.close();
    }

    @BeforeEach void seed() throws Exception {
        sql("""
                TRUNCATE organizationalunits, gt_pk_metadata, regionalreferencevaluetype CASCADE;
                DROP TABLE IF EXISTS b3_circle_features, "b3_population_VALUES", "b3_rights_VALUES",
                    "b3_public_VALUES", b3_geo_a, b3_geo_unlinked, b3_geo_b CASCADE;
                """);
        try (var connection = fixture.connection()) { SyntheticCircle.install(connection); }
        sql("""
                UPDATE organizationalunits SET mandant='kreis' WHERE organizationalunitid='kreis';
                UPDATE organizationalunits SET parent='kreis' WHERE organizationalunitid IN ('kommune_a','kommune_b','weitere');
                INSERT INTO metadataspatialunits_permissions VALUES ('b3-circle','b3-read-more');
                INSERT INTO organizationalunits(organizationalunitid,name,contact,keycloakid,ismandant,mandant,parent) VALUES
                    ('other','other','synthetic','00000000-0000-0000-0000-000000000011',true,'other',null),
                    ('foreign','foreign','synthetic','00000000-0000-0000-0000-000000000012',false,'other','other');
                """);
        when(providers.createAuthInfoProvider()).thenReturn(auth(List.of("kreis"), List.of("kommonitor-creator")));
        aGrant = create("kommune_a", "SR1", "SR4");
        create("kommune_b", "SR3");
        clearInvocations(organizations);
    }

    static Stream<Arguments> groupPublicity() {
        return SyntheticCircle.GROUPS.stream().flatMap(g -> Stream.of("true", "false", "null").map(p -> Arguments.of(g, p)));
    }

    @ParameterizedTest @MethodSource("groupPublicity")
    void previewEqualsCanonicalRolelessTokenForEveryFixtureGroupAndPublicity(String group, String publicity) throws Exception {
        sql("UPDATE metadataspatialunits SET ispublic=" + publicity + " WHERE datasetid='b3-circle'");
        JsonNode body = effective("b3-circle", group);
        var token = auth(List.of(group), List.of());
        var expected = tx.execute(s -> {
            var target = units.findByDatasetId("b3-circle");
            return resolver.resolveSpatialUnits(target, token, SpatialAccessResolver.ReadAccess.fromProvider(target, token),
                    SpatialAccessFilter.snapshot(grants));
        });
        assertEquals(expected.resultType().name(), body.path("resultType").asText());
        assertEquals(expected.contributingGrantIds(), strings(body.path("contributingGrantIds")));
        if (expected.resultType() == SpatialAccessResolver.ResultType.TEILMENGE) {
            assertTrue(body.has("featureIds"));
            assertEquals(expected.featureIds(), strings(body.get("featureIds")));
        } else assertFalse(body.has("featureIds"));
        if (group.equals("kommune_a") && !publicity.equals("true")) {
            assertEquals(Set.of("SR1", "SR4"), strings(body.get("featureIds")));
            assertEquals(Set.of(aGrant.toString()), strings(body.get("contributingGrantIds")));
        }
        if (group.equals("untergruppe") && !publicity.equals("true")) assertEquals("KEIN_LESERECHT", body.path("resultType").asText());
        if (group.equals("weitere") || group.equals("kreis") || publicity.equals("true"))
            assertEquals("UNBESCHRAENKT", body.path("resultType").asText());
    }

    @Test void callerAdministrationNeverEntersPreviewAndMemberAdministrationCanSeeMore() throws Exception {
        var baseline = effective("b3-circle", "kommune_a");
        sql("UPDATE permissions SET permissionlevel=0 WHERE permissionid='b3-spatial-b'");
        when(providers.createAuthInfoProvider()).thenReturn(auth(List.of("kommune_b"), List.of()));
        assertEquals(baseline, effective("b3-circle", "kommune_a"));
        var regular = auth(List.of("kommune_a"), List.of());
        var administrator = auth(List.of("kommune_a"), List.of("kreis.client-resources-creator"));
        tx.executeWithoutResult(s -> {
            var target = units.findByDatasetId("b3-circle");
            var snapshot = SpatialAccessFilter.snapshot(grants);
            assertEquals(SpatialAccessResolver.ResultType.TEILMENGE,
                    resolver.resolveSpatialUnits(target, regular, SpatialAccessResolver.ReadAccess.fromProvider(target, regular), snapshot).resultType());
            assertEquals(SpatialAccessResolver.ResultType.UNBESCHRAENKT,
                    resolver.resolveSpatialUnits(target, administrator, SpatialAccessResolver.ReadAccess.fromProvider(target, administrator), snapshot).resultType());
        });
        assertEquals(baseline, effective("b3-circle", "kommune_a"));
    }

    @Test void unknownAndForeignGroupsHaveIdentical404EvenForTheTargetsOwner() throws Exception {
        when(providers.createAuthInfoProvider()).thenReturn(auth(List.of("kreis"), List.of()));
        var missing = mvc.perform(get(ROOT + "/effective").param("spatialUnitId", "b3-circle")
                .param("organizationalUnitId", "missing")).andExpect(status().isNotFound()).andReturn().getResponse();
        var foreign = mvc.perform(get(ROOT + "/effective").param("spatialUnitId", "b3-circle")
                .param("organizationalUnitId", "foreign")).andExpect(status().isNotFound()).andReturn().getResponse();
        assertEquals(missing.getContentAsString(), foreign.getContentAsString());
        assertFalse(foreign.getContentAsString().contains("foreign"));
    }

    @Test void targetAuthorizationPrecedesTenantLookupAndUnknownTargetIs404() throws Exception {
        when(providers.createAuthInfoProvider()).thenReturn(auth(List.of("kommune_a"), List.of()));
        mvc.perform(get(ROOT + "/effective").param("spatialUnitId", "b3-circle").param("organizationalUnitId", "foreign"))
                .andExpect(status().isForbidden());
        verify(organizations, never()).getOrganizationalUnits(any());
        mvc.perform(get(ROOT + "/effective").param("spatialUnitId", "missing").param("organizationalUnitId", "kommune_a"))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest @ValueSource(strings = {"spatialUnitId", "organizationalUnitId"})
    void missingOrEmptyRequiredQueryIsSafe400(String parameter) throws Exception {
        var request = get(ROOT + "/effective");
        request.param(parameter.equals("spatialUnitId") ? "organizationalUnitId" : "spatialUnitId",
                parameter.equals("spatialUnitId") ? "kommune_a" : "b3-circle");
        mvc.perform(request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        mvc.perform(request.param(parameter, "")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
    }

    @Test void emptyGrantIsSubsetAndRemovingAllGrantsRestoresUnrestrictedReadableStock() throws Exception {
        manager.update(aGrant, new SpatialAccessGrantInput("b3-circle", "kommune_a", "empty").featureIds(Set.of()),
                providers.createAuthInfoProvider());
        assertEquals(Set.of(), strings(effective("b3-circle", "kommune_a").get("featureIds")));
        tx.executeWithoutResult(s -> grants.deleteAll());
        var body = effective("b3-circle", "kommune_a");
        assertEquals("UNBESCHRAENKT", body.path("resultType").asText());
        assertFalse(body.has("featureIds"));
        assertEquals("KEIN_LESERECHT", effective("b3-circle", "untergruppe").path("resultType").asText());
    }

    @Test void failedSnapshotLookupCannotBecomeAnUnrestrictedPreview() {
        var failedRepository = mock(SpatialAccessGrantRepository.class);
        when(failedRepository.findAll()).thenThrow(new IllegalStateException("synthetic lookup failure"));
        var preview = new SpatialAccessGrantManager(failedRepository, units, null, organizations, null, boundaries);
        ReflectionTestUtils.setField(preview, "entityManager", em);
        var failure = assertThrows(IllegalStateException.class, () -> tx.execute(s ->
                preview.effective("b3-circle", "kommune_a", providers.createAuthInfoProvider(), resolver)));
        assertEquals("synthetic lookup failure", failure.getMessage());
    }

    @Test void fixedPreviewPathIsRegisteredExactlyOnceAndCrudStillHasFiveOperations() throws Exception {
        assertEquals(1, de.hsbo.kommonitor.datamanagement.api.SpatialAccessGrantPreviewApi.class.getDeclaredMethods().length);
        assertEquals(5, de.hsbo.kommonitor.datamanagement.api.SpatialAccessGrantsApi.class.getDeclaredMethods().length);
        mvc.perform(get(ROOT + "/effective").param("spatialUnitId", "b3-circle").param("organizationalUnitId", "kommune_a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultType").value("TEILMENGE"));
        mvc.perform(get(ROOT)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(ROOT + "/" + aGrant)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(aGrant.toString()));
        mvc.perform(get("/management/spatial-access-grants/effective")).andExpect(status().isNotFound());
    }

    @ParameterizedTest @CsvSource({"4326,9,51", "25832,500000,5649824.888131557", "4258,9,51", "3857,1001875.4171394621,6621293.722740169"})
    void postgisControlPointsPreserveIdentifiersPropertiesAndTime(int source, double x, double y) throws Exception {
        String input = point(x, y);
        assertSame(input, SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(input, source, null));
        var result = json.readTree(SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(input, source, 4326));
        assertEquals("urn:ogc:def:crs:EPSG::4326", result.path("crs").path("properties").path("name").asText());
        assertEquals(json.readTree(input).path("features").get(0).get("properties"), result.path("features").get(0).get("properties"));
        assertEquals("record-7", result.path("features").get(0).path("id").asText());
        var coordinates = result.path("features").get(0).path("geometry").path("coordinates");
        assertEquals(9, coordinates.get(0).asDouble(), 0.0000001);
        assertEquals(51, coordinates.get(1).asDouble(), 0.0000001);
    }

    @Test void invalidUnknownSourceUnsupportedTargetAndTransformationFailureAreSafe400() throws Exception {
        for (int source : new int[]{0, -1, 999999}) assertProjection400(point(9, 51), source, 4326);
        assertProjection400(point(9, 51), 4326, 3857);
        assertProjection400(point(1e100, 1e100), 25832, 4326);
        assertProjection400(point(9, 51).replace("Point", "UnknownGeometry"), 4326, 4326);
        String original = point(9, 51);
        assertSame(original, SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(original, 0, null));
    }

    @Test void projectionPreservesEmptyCollectionsNullGeometryAndClearsObsoleteBounds() throws Exception {
        var empty = json.readTree(SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(
                "{\"type\":\"FeatureCollection\",\"features\":[]}", 3857, 4326));
        assertTrue(empty.path("features").isEmpty());
        var input = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(point(9, 51));
        input.putArray("bbox").add(9).add(51).add(9).add(51);
        var feature = (com.fasterxml.jackson.databind.node.ObjectNode) input.path("features").get(0);
        feature.set("geometry", json.nullNode());
        feature.putArray("bbox").add(9).add(51).add(9).add(51);
        var output = json.readTree(SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(input.toString(), 4326, 4326));
        assertTrue(output.path("features").get(0).path("geometry").isNull());
        assertFalse(output.has("bbox"));
        assertFalse(output.path("features").get(0).has("bbox"));
    }

    @ParameterizedTest @ValueSource(ints = {4326, 25832, 4258, 3857})
    void authenticatedAllFeaturesProjectsOnlyAuthorizedRecordsAndRetainsSourceWhenOmitted(int sourceSrid) throws Exception {
        var manager = spatialManager();
        var provider = auth(List.of("kommune_a"), List.of());
        var expectedGeometry = json.readTree(manager.getAllSpatialUnitFeatures("b3-circle", "original", provider));
        if (sourceSrid != 4326) {
            // Finite test-controlled CRS constants, not request values.
            sql("DROP VIEW \"b3_population_VIEW\", \"b3_rights_VIEW\", \"b3_public_VIEW\";"
                    + "ALTER TABLE b3_circle_features ALTER COLUMN geometry TYPE geometry(Polygon," + sourceSrid
                    + ") USING ST_Transform(geometry," + sourceSrid + ");"
                    + "UPDATE metadataspatialunits SET sridepsg=" + sourceSrid + " WHERE datasetid='b3-circle'");
        }
        String source = manager.getAllSpatialUnitFeatures("b3-circle", "original", provider);
        String explicitOmission = manager.getAllSpatialUnitFeatures("b3-circle", "original", provider, null);
        assertEquals(source, explicitOmission);
        var original = json.readTree(source);
        var projected = json.readTree(manager.getAllSpatialUnitFeatures("b3-circle", "original", provider, 4326));
        assertEquals(3, original.path("features").size()); // SR1 plus both time records of SR4.
        assertEquals(Set.of("SR1", "SR4"), featureIds(original));
        assertEquals(featureIds(original), featureIds(projected));
        for (int index = 0; index < original.path("features").size(); index++) {
            var before = original.path("features").get(index);
            var after = projected.path("features").get(index);
            assertEquals(before.get("id"), after.get("id"));
            assertEquals(before.get("properties"), after.get("properties"));
            assertEquals(before.path("geometry").path("type"), after.path("geometry").path("type"));
            assertCoordinatesEqual(expectedGeometry.path("features").get(index).path("geometry").path("coordinates"),
                    after.path("geometry").path("coordinates"));
        }
        assertNotEquals(0, original.path("features").get(0).path("properties").size());
        var controller = new SpatialUnitsController(tools.jackson.databind.json.JsonMapper.builder().build(),
                mock(jakarta.servlet.http.HttpServletRequest.class));
        ReflectionTestUtils.setField(controller, "spatialUnitsManager", manager);
        ReflectionTestUtils.setField(controller, "authInfoProviderFactory", providers);
        when(providers.createAuthInfoProvider()).thenReturn(provider);
        var endpoint = MockMvcBuilders.standaloneSetup(controller).build();
        endpoint.perform(get("/management/spatial-units/b3-circle/allFeatures").param("targetSrid", "4326"))
                .andExpect(status().isOk());
        endpoint.perform(get("/management/spatial-units/b3-circle/allFeatures").param("targetSrid", "3857"))
                .andExpect(status().isBadRequest());
        endpoint.perform(get("/management/spatial-units/b3-circle/allFeatures").param("targetSrid", "invalid"))
                .andExpect(status().isBadRequest());
        sql("UPDATE metadataspatialunits SET sridepsg=0 WHERE datasetid='b3-circle'");
        endpoint.perform(get("/management/spatial-units/b3-circle/allFeatures").param("targetSrid", "4326"))
                .andExpect(status().isBadRequest());
        assertEquals(source, manager.getAllSpatialUnitFeatures("b3-circle", "original", provider));
    }

    @ParameterizedTest @CsvSource({"0,original", "0,medium", "3857,original", "3857,medium"})
    void requestedProjectionRejectsUnknownOrContradictoryPhysicalCrs(int physicalSrid, String simplification) throws Exception {
        // Deliberately corrupt only the disposable fixture, keeping metadata at 4326.
        sql("DROP VIEW \"b3_population_VIEW\", \"b3_rights_VIEW\", \"b3_public_VIEW\";"
                + "ALTER TABLE b3_circle_features ALTER COLUMN geometry TYPE geometry(Polygon," + physicalSrid
                + ") USING " + (physicalSrid == 0 ? "ST_SetSRID(geometry,0)" : "ST_Transform(geometry,3857)"));
        try (var connection = fixture.connection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DISTINCT ST_SRID(geometry) FROM b3_circle_features")) {
            assertTrue(rows.next());
            assertEquals(physicalSrid, rows.getInt(1));
            assertFalse(rows.next());
        }
        var manager = spatialManager();
        var provider = auth(List.of("kommune_a"), List.of());
        String original = manager.getAllSpatialUnitFeatures("b3-circle", simplification, provider);
        assertEquals(original, manager.getAllSpatialUnitFeatures("b3-circle", simplification, provider, null));
        assertEquals(Set.of("SR1", "SR4"), featureIds(json.readTree(original)));
        var controller = new SpatialUnitsController(tools.jackson.databind.json.JsonMapper.builder().build(),
                mock(jakarta.servlet.http.HttpServletRequest.class));
        ReflectionTestUtils.setField(controller, "spatialUnitsManager", manager);
        ReflectionTestUtils.setField(controller, "authInfoProviderFactory", providers);
        when(providers.createAuthInfoProvider()).thenReturn(provider);
        var endpoint = MockMvcBuilders.standaloneSetup(controller).build();
        endpoint.perform(get("/management/spatial-units/b3-circle/allFeatures")
                        .param("simplifyGeometries", simplification).param("targetSrid", "4326"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The requested map projection is unavailable for this spatial unit."))
                .andExpect(jsonPath("$.type").value("ApiException"))
                .andExpect(jsonPath("$.label").value(ApiException.class.getName()));
        assertEquals(original, manager.getAllSpatialUnitFeatures("b3-circle", simplification, provider));
    }

    @ParameterizedTest @ValueSource(ints = {4326, 25832, 4258, 3857})
    void requestedProjectionPreservesAuthorizedEmptyCollectionWithKnownPhysicalCrs(int sourceSrid) throws Exception {
        if (sourceSrid != 4326) {
            sql("DROP VIEW \"b3_population_VIEW\", \"b3_rights_VIEW\", \"b3_public_VIEW\";"
                    + "ALTER TABLE b3_circle_features ALTER COLUMN geometry TYPE geometry(Polygon," + sourceSrid
                    + ") USING ST_Transform(geometry," + sourceSrid + ");"
                    + "UPDATE metadataspatialunits SET sridepsg=" + sourceSrid + " WHERE datasetid='b3-circle'");
        }
        manager.update(aGrant, new SpatialAccessGrantInput("b3-circle", "kommune_a", "empty").featureIds(Set.of()),
                providers.createAuthInfoProvider());
        var provider = auth(List.of("kommune_a"), List.of());
        var spatial = spatialManager();
        for (String simplification : List.of("original", "medium")) {
            String original = spatial.getAllSpatialUnitFeatures("b3-circle", simplification, provider);
            var projected = json.readTree(spatial.getAllSpatialUnitFeatures("b3-circle", simplification, provider, 4326));
            assertTrue(projected.path("features").isEmpty());
            assertEquals("urn:ogc:def:crs:EPSG::4326", projected.path("crs").path("properties").path("name").asText());
            assertEquals(original, spatial.getAllSpatialUnitFeatures("b3-circle", simplification, provider, null));
        }
    }

    @ParameterizedTest @ValueSource(ints = {0, 3857})
    void projectionChecksOnlyAuthorizedPhysicalRecordsIncludingHistoricVersions(int invalidSrid) throws Exception {
        var spatial = spatialManager();
        var provider = auth(List.of("kommune_a"), List.of());
        var expected = json.readTree(spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider, 4326));
        // An unconstrained geometry column may contain mixed physical SRIDs. The unrelated
        // private record must neither enter the projection nor poison the caller's subset.
        sql("DROP VIEW \"b3_population_VIEW\", \"b3_rights_VIEW\", \"b3_public_VIEW\";"
                + "ALTER TABLE b3_circle_features ALTER COLUMN geometry TYPE geometry(Polygon) USING geometry;"
                + "UPDATE b3_circle_features SET geometry=ST_SetSRID(geometry," + invalidSrid + ") WHERE \"ID\"='SR3'");
        var projected = json.readTree(spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider, 4326));
        assertEquals(expected, projected);
        assertEquals(3, projected.path("features").size());
        assertEquals(Set.of("SR1", "SR4"), featureIds(projected));
        // Validate every authorized time record, including the old SR4 version.
        sql("UPDATE b3_circle_features SET geometry=ST_SetSRID(geometry," + invalidSrid
                + ") WHERE \"ID\"='SR4' AND \"validStartDate\"='2020-01-01'");
        var failure = assertThrows(ApiException.class,
                () -> spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider, 4326));
        assertEquals(400, failure.getCode());
        assertEquals("The requested map projection is unavailable for this spatial unit.", failure.getMessage());
        assertEquals(3, json.readTree(spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider))
                .path("features").size());
    }

    @Test void emptyProjectionCannotInferUnknownPhysicalCrsFromMetadata() throws Exception {
        sql("DROP VIEW \"b3_population_VIEW\", \"b3_rights_VIEW\", \"b3_public_VIEW\";"
                + "ALTER TABLE b3_circle_features ALTER COLUMN geometry TYPE geometry(Polygon) USING geometry");
        manager.update(aGrant, new SpatialAccessGrantInput("b3-circle", "kommune_a", "empty").featureIds(Set.of()),
                providers.createAuthInfoProvider());
        var spatial = spatialManager();
        var provider = auth(List.of("kommune_a"), List.of());
        assertTrue(json.readTree(spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider))
                .path("features").isEmpty());
        var failure = assertThrows(ApiException.class,
                () -> spatial.getAllSpatialUnitFeatures("b3-circle", "original", provider, 4326));
        assertEquals(400, failure.getCode());
        assertEquals("The requested map projection is unavailable for this spatial unit.", failure.getMessage());
    }

    private SpatialUnitsManager spatialManager() {
        var result = new SpatialUnitsManager();
        ReflectionTestUtils.setField(result, "spatialUnitsMetadataRepo", units);
        ReflectionTestUtils.setField(result, "spatialAccessGrants", grants);
        return transactional(result);
    }
    @SuppressWarnings("unchecked") private <T> T transactional(T object) {
        var proxy = new ProxyFactory(object);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        return (T) proxy.getProxy();
    }
    private UUID create(String group, String... ids) {
        return manager.create(new SpatialAccessGrantInput("b3-circle", group, "synthetic")
                .featureIds(new LinkedHashSet<>(List.of(ids))), providers.createAuthInfoProvider()).getId();
    }
    private JsonNode effective(String unit, String group) throws Exception {
        return json.readTree(mvc.perform(get(ROOT + "/effective").param("spatialUnitId", unit).param("organizationalUnitId", group))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    private AuthInfoProvider auth(List<String> groups, List<String> roles) {
        var jwt = Jwt.withTokenValue("synthetic-b3-preview-only").header("alg", "none").subject("synthetic")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z")).expiresAt(Instant.parse("2099-01-01T00:00:00Z"))
                .claim("groups", groups.stream().map(g -> g.equals("untergruppe") ? "/kreis/untergruppe" : "/" + g).toList())
                .claim("realm_access", Map.of("roles", roles)).build();
        return new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(new JwtAuthenticationToken(jwt), new JwtTokenParser());
    }
    private void sql(String sql) throws SQLException {
        try (var c = fixture.connection(); var statement = c.createStatement()) { statement.execute(sql); }
    }
    private static Set<String> strings(JsonNode array) {
        Set<String> result = new HashSet<>();
        array.forEach(v -> result.add(v.asText()));
        return result;
    }
    private static Set<String> featureIds(JsonNode collection) {
        Set<String> result = new HashSet<>();
        collection.path("features").forEach(f -> result.add(f.path("properties").path("ID").asText()));
        return result;
    }
    private static void assertCoordinatesEqual(JsonNode before, JsonNode after) {
        if (before.isArray()) {
            assertTrue(after.isArray());
            assertEquals(before.size(), after.size());
            for (int i = 0; i < before.size(); i++) assertCoordinatesEqual(before.get(i), after.get(i));
        } else assertEquals(before.asDouble(), after.asDouble(), 0.000001);
    }
    private String point(double x, double y) {
        return "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"id\":\"record-7\","
                + "\"properties\":{\"ID\":\"authorized-only\",\"validStartDate\":\"2020-01-01\",\"validEndDate\":null,\"value\":7.25},"
                + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[" + x + "," + y + "]}}]}";
    }
    private void assertProjection400(String input, int source, int target) {
        var exception = assertThrows(ApiException.class,
                () -> SpatialFeatureDatabaseHandler.projectAuthorizedFeatures(input, source, target));
        assertEquals(400, exception.getCode());
        assertEquals("The requested map projection is unavailable for this spatial unit.", exception.getMessage());
    }
}
