package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.assignment;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentService;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Actual PostGIS, Spring proxies, JPA and HTTP; only the tenant-list input is mocked. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BoundaryAssignmentTest {
    private static final String ROOT = "/management/v1/spatial-access-grants";
    private static final Set<String> G1 = Set.of("INSIDE_G1", "CROSS", "BORDER", "NORTH", "REPAIRABLE", "HISTORICAL_ONLY");
    private static final Set<String> G2 = Set.of("INSIDE_G2", "BORDER", "MOVED");
    private final JsonMapper json = JsonMapper.builder().build();
    private final List<Event> events = new CopyOnWriteArrayList<>();
    private final AtomicBoolean failCalculation = new AtomicBoolean();
    private PostgisFixture database;
    private LocalContainerEntityManagerFactoryBean factory;
    private AnnotationConfigApplicationContext context;
    private EntityManager em;
    private TransactionTemplate tx;
    private SpatialAccessGrantManager manager;
    private BoundaryAssignmentService assignments;
    private SpatialAccessLocks locks;
    private AuthInfoProvider actor;
    private AuthInfoProviderFactory providers;
    private MockMvc mvc;

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Transactions { }

    @BeforeAll void start() throws Exception {
        database = new PostgisFixture();
        database.start();
        database.migrate(PostgisFixture.ROOT_CHANGELOG);
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return observed(database.connection()); }
            @Override public Connection getConnection(String user, String password) throws SQLException { return getConnection(); }
        });
        factory.setPackagesToScan("de.hsbo.kommonitor.datamanagement.api.impl");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none",
                "hibernate.implicit_naming_strategy", "org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl",
                "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"));
        factory.afterPropertiesSet();
        EntityManagerFactory emf = Objects.requireNonNull(factory.getObject());
        em = SharedEntityManagerCreator.createSharedEntityManager(emf);
        var transactions = new JpaTransactionManager(emf);
        tx = new TransactionTemplate(transactions);
        var repositories = new JpaRepositoryFactory(em);
        var organizations = mock(OrganizationalUnitManager.class);
        when(organizations.getOrganizationalUnits(any())).thenAnswer(call -> SyntheticCircle.GROUPS.stream()
                .map(id -> new OrganizationalUnitOverviewType().organizationalUnitId(id)).toList());
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean("transactionManager", JpaTransactionManager.class, () -> transactions);
        context.registerBean(EntityManagerFactory.class, () -> emf);
        context.registerBean(SpatialAccessGrantRepository.class, () -> repositories.getRepository(SpatialAccessGrantRepository.class));
        context.registerBean(SpatialUnitsMetadataRepository.class, () -> repositories.getRepository(SpatialUnitsMetadataRepository.class));
        context.registerBean(GeoresourcesMetadataRepository.class, () -> repositories.getRepository(GeoresourcesMetadataRepository.class));
        context.getBeanFactory().registerSingleton("organizations", organizations);
        context.register(SpatialAccessLocks.class, BoundaryAssignmentService.class, SpatialAccessGrantManager.class);
        context.refresh();
        manager = context.getBean(SpatialAccessGrantManager.class);
        assignments = context.getBean(BoundaryAssignmentService.class);
        locks = context.getBean(SpatialAccessLocks.class);
        actor = new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(SyntheticCircle.token("kreis"), new JwtTokenParser());
        providers = mock(AuthInfoProviderFactory.class);
        when(providers.createAuthInfoProvider()).thenReturn(actor);
        mvc = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantsController(manager, providers))
                .setControllerAdvice(new SpatialAccessGrantRequestAdvice(), new SpatialAccessGrantErrorAdvice()).build();
    }

    @AfterAll void stop() {
        if (context != null) context.close();
        if (factory != null) factory.destroy();
        if (database != null) database.close();
    }

    @BeforeEach void reset() throws Exception {
        failCalculation.set(false);
        sql("""
                TRUNCATE organizationalunits, gt_pk_metadata, regionalreferencevaluetype CASCADE;
                DROP TABLE IF EXISTS b3_boundary_municipalities, b3_boundary_social, b3_boundary_social_utm,
                  b3_boundary_gelsenkirchen, b3_circle_features, "b3_population_VALUES", "b3_rights_VALUES",
                  "b3_public_VALUES", b3_geo_a, b3_geo_unlinked, b3_geo_b CASCADE;
                """);
        try (var c = database.connection()) { BoundaryFixture.install(c); }
        events.clear();
    }

    @ParameterizedTest @ValueSource(strings = {"G1", "G2"})
    void latestVersionsIncludeHistoricalOnlyIdsAndSharedBoundary(String reference) {
        var result = manager.create(input(reference), actor);
        assigned(result, reference.equals("G1") ? G1 : G2, "AKTUELL");
        sameGrant(result, manager.get(result.getId(), actor));
    }

    @ParameterizedTest @CsvSource({"INSIDE_G1,true,false", "INSIDE_G2,false,true", "CROSS,true,false",
            "BORDER,true,true", "GAP,false,false", "NORTH,true,false", "MOVED,false,true",
            "REPAIRABLE,true,false", "COLLAPSED,false,false", "EMPTY,false,false", "MISSING,false,false",
            "HISTORICAL_ONLY,true,false"})
    void individualGeometryCases(String id, boolean inG1, boolean inG2) throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> ?", id);
        assigned(manager.create(input("G1"), actor), inG1 ? Set.of(id) : Set.of(), "AKTUELL");
        assigned(manager.create(input("G2"), actor), inG2 ? Set.of(id) : Set.of(), "AKTUELL");
    }

    @Test void twoInsideAndOneOutsideMatchTheSpecification() throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" NOT IN ('INSIDE_G1','NORTH','INSIDE_G2')");
        assigned(manager.create(input("G1"), actor), Set.of("INSIDE_G1", "NORTH"), "AKTUELL");
    }

    @Test void crossingInG2AndConcavityDistinguishSurfacePointFromCentroid() throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> 'CROSS'");
        sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.09,51.02,7.13,51.04,4326)");
        assigned(manager.create(input("G1"), actor), Set.of(), "AKTUELL");
        assigned(manager.create(input("G2"), actor), Set.of("CROSS"), "AKTUELL");
        sql("""
                UPDATE b3_boundary_social SET geometry=ST_GeomFromText(
                'POLYGON((7.08 51.02,7.18 51.02,7.18 51.04,7.10 51.04,7.10 51.08,7.18 51.08,7.18 51.10,7.08 51.10,7.08 51.02))',4326)
                """);
        assigned(manager.create(input("G1"), actor), Set.of("CROSS"), "AKTUELL");
        assigned(manager.create(input("G2"), actor), Set.of(), "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"G1", "G2"})
    void transformsProjectedTargetsWithoutChangingUnambiguousMembership(String reference) throws Exception {
        for (String table : List.of(BoundaryFixture.TARGET_TABLE, BoundaryFixture.PROJECTED_TARGET_TABLE)) {
            sql("DELETE FROM " + table + " WHERE \"ID\" NOT IN ('INSIDE_G1','INSIDE_G2','GAP','NORTH','MOVED','HISTORICAL_ONLY')");
        }
        var expected = reference.equals("G1") ? Set.of("INSIDE_G1", "NORTH", "HISTORICAL_ONLY") : Set.of("INSIDE_G2", "MOVED");
        assigned(manager.create(input(reference), actor), expected, "AKTUELL");
        assigned(manager.create(input(reference).spatialUnitId(BoundaryFixture.PROJECTED_TARGET), actor), expected, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"EMPTY", "NULL", "COLLAPSED"})
    void unusableReferencePersistsErrorWithSuccessfulPostAndPut(String kind) throws Exception {
        var existing = manager.create(input("G2"), actor);
        String expression = switch (kind) {
            case "EMPTY" -> "ST_GeomFromText('POLYGON EMPTY',4326)";
            case "NULL" -> "NULL";
            default -> "ST_GeomFromText('POLYGON((7.02 51.09,7.03 51.09,7.04 51.09,7.02 51.09))',4326)";
        };
        sql("UPDATE b3_boundary_municipalities SET geometry=" + expression + " WHERE \"ID\"='G1'");
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input("G1"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.assignmentStatus").value("FEHLER"))
                .andExpect(jsonPath("$.featureIds.length()").value(0));
        mvc.perform(put(ROOT + "/" + existing.getId()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input("G1"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assignmentStatus").value("FEHLER"));
        assigned(manager.get(existing.getId(), actor), Set.of(), "FEHLER");
    }

    @Test void repairsReferenceArea() throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> 'INSIDE_G1'");
        sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.02,51.01,7.03,51.02,4326)");
        sql("UPDATE b3_boundary_municipalities SET geometry=ST_GeomFromText('POLYGON((7 51,7.1 51.1,7 51.1,7.1 51,7 51))',4326) WHERE \"ID\"='G1'");
        assigned(manager.create(input("G1"), actor), Set.of("INSIDE_G1"), "AKTUELL");
    }

    @Test void modeSwitchClearsAndReplacesEveryReferenceAndCalculationField() throws Exception {
        var result = manager.create(input("G1"), actor);
        var list = new SpatialAccessGrantInput(BoundaryFixture.TARGET, "kommune_a", "List").featureIds(Set.of("MOVED"));
        result = manager.update(result.getId(), list, actor);
        assertEquals(Set.of("MOVED"), result.getFeatureIds());
        assertNull(result.getReferenceSpatialUnitId());
        assertNull(result.getReferenceFeatureId());
        assertNull(result.getAssignmentStatus());
        assertNull(result.getAssignmentComputedAt());
        assertNull(result.getAssignmentMessage());
        sameGrant(result, manager.get(result.getId(), actor));
        mvc.perform(get(ROOT + "/" + result.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentStatus").doesNotExist()).andExpect(jsonPath("$.referenceFeatureId").doesNotExist());
        assigned(manager.update(result.getId(), input("G2"), actor), G2, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"MIXED", "EMPTY_LIST", "ONLY_LEVEL", "ONLY_ID", "EMPTY_LEVEL",
            "EMPTY_ID", "SELF", "UNKNOWN_LEVEL", "UNKNOWN_ID", "SQL_ID"})
    void invalidInputRejectsCreateAndPreservesExistingGrant(String kind) throws Exception {
        var existing = manager.create(input("G1"), actor);
        var invalid = input("G2");
        switch (kind) {
            case "MIXED" -> invalid.featureIds(Set.of("MOVED"));
            case "EMPTY_LIST" -> invalid.featureIds(Set.of());
            case "ONLY_LEVEL" -> invalid.referenceFeatureId(null);
            case "ONLY_ID" -> invalid.referenceSpatialUnitId(null);
            case "EMPTY_LEVEL" -> invalid.referenceSpatialUnitId("");
            case "EMPTY_ID" -> invalid.referenceFeatureId("");
            case "SELF" -> invalid.referenceSpatialUnitId(BoundaryFixture.TARGET);
            case "UNKNOWN_LEVEL" -> invalid.referenceSpatialUnitId("unknown");
            case "UNKNOWN_ID" -> invalid.referenceFeatureId("unknown");
            case "SQL_ID" -> invalid.referenceFeatureId("G1' OR '1'='1");
        }
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        mvc.perform(put(ROOT + "/" + existing.getId()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
        sameGrant(existing, manager.get(existing.getId(), actor));
        assertEquals(1, manager.list(null, null, actor).size());
    }

    @Test void unreadableReferenceIs403AndReadableNonHierarchyReferenceIsAllowed() throws Exception {
        sql("DELETE FROM metadataspatialunits_permissions WHERE metadataspatialunits_id=?", BoundaryFixture.REFERENCE);
        sql("UPDATE metadataspatialunits SET owner_organizationalunitid='kommune_b' WHERE datasetid=?", BoundaryFixture.REFERENCE);
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input("G1"))))
                .andExpect(status().isForbidden());
        assertTrue(manager.list(null, null, actor).isEmpty());
        sql("UPDATE metadataspatialunits SET ispublic=true WHERE datasetid=?", BoundaryFixture.REFERENCE);
        assigned(manager.create(input("G1"), actor), G1, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"b3_boundary_social", "b3_boundary_municipalities"})
    void physicalZeroSridRejectsBothWritesEvenWithValidMetadata(String table) throws Exception {
        var existing = manager.create(input("G1"), actor);
        sql("ALTER TABLE " + table + " ALTER COLUMN geometry TYPE geometry(Geometry) USING ST_SetSRID(geometry,0)");
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input("G2"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_SPATIAL_REFERENCE"));
        mvc.perform(put(ROOT + "/" + existing.getId()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input("G2"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_SPATIAL_REFERENCE"));
        sameGrant(existing, manager.get(existing.getId(), actor));
        recompute(existing.getId());
        assigned(manager.get(existing.getId(), actor), Set.of(), "FEHLER");
    }

    @Test void physicalDescriptorAndBoundIdsHandleQuotedNamesAndStaleMetadata() throws Exception {
        sql("ALTER TABLE b3_boundary_social RENAME COLUMN geometry TO \"shape\"\"value\"");
        sql("UPDATE metadataspatialunits SET sridepsg=0 WHERE datasetid=?", BoundaryFixture.TARGET);
        sql("UPDATE b3_boundary_municipalities SET \"ID\"=? WHERE \"ID\"='G1'", "ref' quoted");
        assigned(manager.create(input("ref' quoted"), actor), G1, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void realSqlErrorRollsBackOnlyCalculationAndPersistsEmptyError(boolean update) throws Exception {
        var existing = update ? manager.create(input("G2"), actor) : null;
        failCalculation.set(true);
        String body = json.writeValueAsString(input("G1"));
        var request = update ? put(ROOT + "/" + existing.getId()) : post(ROOT);
        var response = mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(update ? 200 : 201)).andExpect(jsonPath("$.assignmentStatus").value("FEHLER"))
                .andExpect(jsonPath("$.featureIds.length()").value(0)).andReturn();
        UUID id = UUID.fromString(json.readTree(response.getResponse().getContentAsString()).get("id").asString());
        assigned(manager.get(id, actor), Set.of(), "FEHLER");
        assertFalse(failCalculation.get());
        assertTrue(manager.get(id, actor).getAssignmentMessage().contains("nicht berechnet"));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void deletedReferenceFeatureOrLevelRetainsDiagnosticPair(boolean level) throws Exception {
        var grant = manager.create(input("G1"), actor);
        if (level) {
            sql("DELETE FROM metadataspatialunits_permissions WHERE metadataspatialunits_id=?", BoundaryFixture.REFERENCE);
            sql("DELETE FROM metadataspatialunits WHERE datasetid=?", BoundaryFixture.REFERENCE);
        }
        else sql("DELETE FROM b3_boundary_municipalities WHERE \"ID\"='G1'");
        recompute(grant.getId());
        var missing = manager.get(grant.getId(), actor);
        assigned(missing, Set.of(), "REFERENZ_FEHLT");
        assertEquals(BoundaryFixture.REFERENCE, missing.getReferenceSpatialUnitId());
        assertEquals("G1", missing.getReferenceFeatureId());
    }

    @Test void calculationRequiresAnExistingSpringTransaction() {
        assertThrows(IllegalTransactionStateException.class, () -> assignments.recompute(new SpatialAccessGrantEntity()));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void g7FeatureReadsAndJpaSaveShareTransactionUntilOuterCommitOrRollback(boolean rollback) throws Exception {
        try (var contender = database.connection()) {
            contender.setAutoCommit(false);
            tx.executeWithoutResult(status -> {
                var grant = manager.create(input("G1"), actor);
                assigned(grant, G1, "AKTUELL");
                assertFalse(tryG7(contender), "G7 remains held after the JDBC callback and manager return");
                em.flush();
                assertFalse(tryG7(contender), "JPA flush must not release G7");
                var writes = events.stream().filter(e -> Set.of("LOCK_G7", "ROW_LOCK", "READ_FEATURES", "SAVE").contains(e.operation())).toList();
                assertEquals("LOCK_G7", events.get(0).operation());
                assertTrue(writes.stream().anyMatch(e -> e.operation().equals("ROW_LOCK")));
                assertTrue(writes.stream().anyMatch(e -> e.operation().equals("READ_FEATURES")));
                assertTrue(writes.stream().anyMatch(e -> e.operation().equals("SAVE")));
                assertEquals(1, writes.stream().map(Event::transaction).distinct().count(), writes.toString());
                if (rollback) status.setRollbackOnly();
            });
            assertTrue(tryG7(contender), "Only outer completion releases G7");
            contender.rollback();
        }
        assertEquals(rollback ? 0 : 1, manager.list(null, null, actor).size());
    }

    private void recompute(UUID id) {
        tx.executeWithoutResult(status -> {
            locks.acquireGlobal();
            assignments.recompute(em.find(SpatialAccessGrantEntity.class, id));
            em.flush();
        });
    }
    private SpatialAccessGrantInput input(String id) {
        return new SpatialAccessGrantInput(BoundaryFixture.TARGET, "kommune_a", "Boundary test")
                .referenceSpatialUnitId(BoundaryFixture.REFERENCE).referenceFeatureId(id);
    }
    private void assigned(SpatialAccessGrantOverview grant, Set<String> expected, String status) {
        assertEquals(expected, grant.getFeatureIds());
        assertEquals(status, grant.getAssignmentStatus().getValue());
        assertNotNull(grant.getAssignmentComputedAt());
        assertNotNull(grant.getAssignmentMessage());
        assertEquals("AKTUELL".equals(status), grant.getAssignmentMessage().isEmpty());
    }
    private void sameGrant(SpatialAccessGrantOverview expected, SpatialAccessGrantOverview actual) {
        // PostgreSQL timestamptz rounds Java nanoseconds to microseconds. Compare every
        // field, allowing only that storage precision at the three timestamp boundaries.
        var expectedTime = List.of(expected.getCreatedAt(), expected.getUpdatedAt());
        var actualTime = List.of(actual.getCreatedAt(), actual.getUpdatedAt());
        for (int i = 0; i < expectedTime.size(); i++) {
            assertTrue(java.time.Duration.between(expectedTime.get(i), actualTime.get(i)).abs().toNanos() <= 1000);
        }
        if (expected.getAssignmentComputedAt() != null) {
            assertTrue(java.time.Duration.between(expected.getAssignmentComputedAt(), actual.getAssignmentComputedAt()).abs().toNanos() <= 1000);
        } else assertNull(actual.getAssignmentComputedAt());
        actual.setCreatedAt(expected.getCreatedAt());
        actual.setUpdatedAt(expected.getUpdatedAt());
        actual.setAssignmentComputedAt(expected.getAssignmentComputedAt());
        assertEquals(expected, actual);
    }
    private void sql(String sql, Object... values) throws SQLException {
        try (var c = database.connection(); var statement = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            statement.execute();
        }
    }
    private boolean tryG7(Connection connection) {
        try (var statement = connection.prepareStatement("SELECT pg_try_advisory_xact_lock(?)")) {
            statement.setLong(1, SpatialAccessLocks.G7_ADVISORY_LOCK_KEY);
            try (var result = statement.executeQuery()) { assertTrue(result.next()); return result.getBoolean(1); }
        } catch (SQLException e) { throw new AssertionError(e); }
    }

    private record Event(String transaction, String operation) { }

    /** Observe the actual SQL execution connection without substituting product behavior. */
    private Connection observed(Connection raw) {
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            try {
                Object result = method.invoke(raw, args);
                if (!method.getName().equals("prepareStatement")) return result;
                String sql = (String) args[0];
                PreparedStatement statement = (PreparedStatement) result;
                return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{PreparedStatement.class}, (p, m, a) -> {
                    try {
                        if (m.getName().startsWith("execute") && sql.contains("WITH reference_latest") && failCalculation.compareAndSet(true, false)) {
                            try (var fault = raw.createStatement()) { fault.execute("SELECT 1 / 0"); }
                        }
                        Object value = m.invoke(statement, a);
                        if (m.getName().startsWith("execute")) observe(raw, sql);
                        return value;
                    } catch (InvocationTargetException e) { throw e.getCause(); }
                });
            } catch (InvocationTargetException e) { throw e.getCause(); }
        });
    }

    private void observe(Connection raw, String sql) throws SQLException {
        String operation = null;
        String lower = sql.toLowerCase(Locale.ROOT);
        if (sql.contains("pg_advisory_xact_lock")) operation = "LOCK_G7";
        else if (lower.contains("for no key update") || lower.contains("for update")) operation = "ROW_LOCK";
        else if (sql.contains("WITH reference_latest")) operation = "READ_FEATURES";
        else if (lower.startsWith("insert into b3_spatial_access_grant ")) operation = "SAVE";
        else if (lower.contains("metadataspatialunits")) operation = "READ_METADATA";
        if (operation == null) return;
        try (var statement = raw.createStatement(); var result = statement.executeQuery("SELECT pg_current_xact_id()::text")) {
            assertTrue(result.next());
            events.add(new Event(result.getString(1), operation));
        }
    }
}
