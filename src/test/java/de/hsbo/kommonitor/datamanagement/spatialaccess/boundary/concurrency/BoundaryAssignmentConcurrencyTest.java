package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.concurrency;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultSpatialMaintenance;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire;
import de.hsbo.kommonitor.datamanagement.api.impl.scripts.ScriptMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.config.BoundaryAssignmentStartupSync;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.mock.web.*;
import javax.sql.DataSource;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.time.Duration;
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
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
class BoundaryAssignmentConcurrencyTest {
    private static final String ROOT = "/management/v1/spatial-access-grants";
    private static final Set<String> G1 = Set.of("INSIDE_G1", "CROSS", "BORDER", "NORTH", "REPAIRABLE", "HISTORICAL_ONLY");
    private static final Set<String> G2 = Set.of("INSIDE_G2", "BORDER", "MOVED");
    private final JsonMapper json = JsonMapper.builder().build();
    private final List<Event> events = new CopyOnWriteArrayList<>();
    private final AtomicBoolean failCalculation = new AtomicBoolean();
    private final AtomicBoolean failDiscovery = new AtomicBoolean();
    private final AtomicBoolean failAfterFlush = new AtomicBoolean();
    private final AtomicReference<Gate> gate = new AtomicReference<>();
    private final AtomicReference<Gate> commitGate = new AtomicReference<>();
    private final AtomicReference<UUID> attemptedInsert = new AtomicReference<>();
    private BoundaryAssignmentTransactions boundaryTransactions;
    private BoundaryAssignmentUpdater updater;
    private ExecutorService workers;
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
        var dataSource = new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return observed(database.connection()); }
            @Override public Connection getConnection(String user, String password) throws SQLException { return getConnection(); }
        };
        factory.setDataSource(dataSource);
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
        context.registerBean(DataSource.class, () -> dataSource);
        context.getBeanFactory().registerSingleton("privateResultWire", new PrivateResultWire(new MockHttpServletRequest()));
        context.registerBean(SpatialAccessGrantRepository.class, () -> repositories.getRepository(SpatialAccessGrantRepository.class));
        context.registerBean(SpatialUnitsMetadataRepository.class, () -> repositories.getRepository(SpatialUnitsMetadataRepository.class));
        context.registerBean(GeoresourcesMetadataRepository.class, () -> repositories.getRepository(GeoresourcesMetadataRepository.class));
        context.registerBean(IndicatorSpatialUnitsRepository.class, () -> repositories.getRepository(IndicatorSpatialUnitsRepository.class));
        context.registerBean(ScriptMetadataRepository.class, () -> repositories.getRepository(ScriptMetadataRepository.class));
        context.getBeanFactory().registerSingleton("organizations", organizations);
        context.register(SpatialAccessLocks.class, BoundaryAssignmentService.class, SpatialAccessGrantManager.class,
                BoundaryAssignmentTransactions.class, BoundaryAssignmentUpdater.class, SpatialAccessTargetGuard.class,
                PrivateResultAccess.class, PrivateResultTransactions.class, PrivateResultSpatialMaintenance.class);
        context.refresh();
        boundaryTransactions = context.getBean(BoundaryAssignmentTransactions.class);
        updater = context.getBean(BoundaryAssignmentUpdater.class);
        workers = Executors.newFixedThreadPool(3);
        manager = context.getBean(SpatialAccessGrantManager.class);
        assignments = context.getBean(BoundaryAssignmentService.class);
        locks = context.getBean(SpatialAccessLocks.class);
        actor = new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(SyntheticCircle.token("kreis"), new JwtTokenParser());
        providers = mock(AuthInfoProviderFactory.class);
        when(providers.createAuthInfoProvider()).thenReturn(actor);
        mvc = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantsController(manager, providers))
                .setControllerAdvice(new SpatialAccessGrantRequestAdvice(), new SpatialAccessGrantErrorAdvice(), new BoundaryAssignmentOverviewAdvice()).build();
    }

    @AfterAll void stop() {
        if (workers != null) workers.shutdownNow();
        if (context != null) context.close();
        if (factory != null) factory.destroy();
        if (database != null) database.close();
    }

    @BeforeEach void reset() throws Exception {
        failCalculation.set(false);
        failDiscovery.set(false);
        failAfterFlush.set(false);
        gate.set(null);
        commitGate.set(null);
        attemptedInsert.set(null);
        sql("DROP FUNCTION IF EXISTS b3_g4_fail_save() CASCADE");
        sql("""
                TRUNCATE organizationalunits, gt_pk_metadata, regionalreferencevaluetype CASCADE;
                DROP TABLE IF EXISTS b3_boundary_municipalities, b3_boundary_social, b3_boundary_social_utm,
                  b3_boundary_gelsenkirchen, b3_circle_features, "b3_population_VALUES", "b3_rights_VALUES",
                  "b3_public_VALUES", b3_geo_a, b3_geo_unlinked, b3_geo_b CASCADE;
                """);
        try (var c = database.connection()) { BoundaryFixture.install(c); }
        updater.synchronizeAll();
        updater.retryPending();
        events.clear();
    }

    @ParameterizedTest
    @CsvSource({"0,PARTIAL", "1,PARTIAL", "2,PARTIAL", "3,PARTIAL", "4,PARTIAL",
            "0,OGC", "1,OGC", "2,OGC", "3,OGC", "4,OGC",
            "0,VIEW", "1,VIEW", "2,VIEW", "3,VIEW", "4,VIEW",
            "0,NONE", "1,NONE", "2,NONE", "3,NONE", "4,NONE"})
    void allFiveRealManagerPathsRecomputeAfterCommitAndEveryFailure(int path, String failure) throws Exception {
        var grant = manager.create(input("G1"), actor);
        var list = manager.create(new SpatialAccessGrantInput(BoundaryFixture.TARGET, "kommune_a", "List")
                .featureIds(Set.of("MOVED")), actor);
        var ogc = mock(OGCWebServiceManager.class);
        var indicators = mock(IndicatorsManager.class);
        var injected = new IllegalStateException("Synthetic fault at " + failure);
        if (failure.equals("OGC")) doThrow(injected).when(ogc).logicalPublicationEnabled();
        if (failure.equals("VIEW")) doThrow(injected)
                .when(indicators).recreateAllViewsForSpatialUnitById(any());
        var units = spatialManager(ogc, indicators, true);
        try (var features = mockStatic(SpatialFeatureDatabaseHandler.class, call -> {
            // Independent connection commits the feature effect before the outer JPA result.
            // The real manager, registration, proxy, PostGIS calculation and persistence execute.
            assertTrue(TransactionSynchronizationManager.isSynchronizationActive());
            assertFalse(TransactionSynchronizationManager.getSynchronizations().isEmpty());
            sql("DELETE FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'");
            if (failure.equals("PARTIAL")) throw injected;
            return org.mockito.Answers.RETURNS_DEFAULTS.answer(call);
        })) {
            if (failure.equals("NONE")) invokePath(units, path);
            else assertSame(injected, assertThrowsExactly(IllegalStateException.class, () -> invokePath(units, path)));
        }
        var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
        assigned(manager.get(grant.getId(), actor), expected, "AKTUELL");
        assertEquals(Set.of("MOVED"), manager.get(list.getId(), actor).getFeatureIds());
        assertEquals(0, count("SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'"));
    }

    @Test void directManagerWithoutSpringProxyStillRecomputesAfterRollback() throws Exception {
        var grant = manager.create(input("G1"), actor);
        var units = spatialManager(mock(OGCWebServiceManager.class), mock(IndicatorsManager.class), false);
        var injected = new IllegalStateException("Synthetic fault after feature commit");
        try (var features = mockStatic(SpatialFeatureDatabaseHandler.class, call -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            sql("DELETE FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'");
            throw injected;
        })) {
            assertSame(injected, assertThrowsExactly(IllegalStateException.class,
                    () -> units.updateFeatures(new SpatialUnitPUTInputType().isPartialUpdate(true), BoundaryFixture.TARGET)));
        }
        assertEquals(0, count("SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'"));
        var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
        assigned(manager.get(grant.getId(), actor), expected, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"OGC", "VIEW"})
    void realGeoToolsCommitSurvivesOuterFailureAndIsRecomputed(String failure) throws Exception {
        var grant = manager.create(input("G1"), actor);
        var ogc = mock(OGCWebServiceManager.class);
        var indicators = mock(IndicatorsManager.class);
        var injected = new IllegalStateException("Synthetic fault at " + failure);
        if (failure.equals("OGC")) doThrow(injected).when(ogc).logicalPublicationEnabled();
        else doThrow(injected).when(indicators).recreateAllViewsForSpatialUnitById(any());
        String jdbcUrl;
        try (var connection = database.connection()) { jdbcUrl = connection.getMetaData().getURL(); }
        var address = java.net.URI.create(jdbcUrl.substring(5));
        var store = org.geotools.api.data.DataStoreFinder.getDataStore(Map.of("dbtype", "postgis",
                "host", address.getHost(), "port", address.getPort(), "schema", "public",
                "database", "b3_fixture", "user", "b3_fixture", "passwd", "synthetic-test-only"));
        assertNotNull(store);
        try (var helper = mockStatic(de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil.class)) {
            helper.when(de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil::getPostGisDataStore).thenReturn(store);
            var units = spatialManager(ogc, indicators, true);
            assertSame(injected, assertThrowsExactly(IllegalStateException.class,
                    () -> units.deleteSingleSpatialUnitFeatureRecordsByFeatureId(BoundaryFixture.TARGET, "INSIDE_G1")));
        } finally { store.dispose(); }
        assertEquals(0, count("SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'"));
        var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
        assigned(manager.get(grant.getId(), actor), expected, "AKTUELL");
    }

    @Test void actualReferenceLevelDeleteRecomputesAfterMetadataCommit() throws Exception {
        var grant = manager.create(input("G1"), actor);
        var units = spatialManager(mock(OGCWebServiceManager.class), mock(IndicatorsManager.class), true);
        try (var features = mockStatic(SpatialFeatureDatabaseHandler.class)) {
            assertTrue(units.deleteSpatialUnitDatasetById(BoundaryFixture.REFERENCE));
        }
        assigned(manager.get(grant.getId(), actor), Set.of(), "REFERENZ_FEHLT");
        assertEquals(0, count("SELECT count(*) FROM metadataspatialunits WHERE datasetid='" + BoundaryFixture.REFERENCE + "'"));
    }

    @Test void referenceChangeAndMissingFeatureAreRecomputedWhileListsRemainUntouched() throws Exception {
        var grant = manager.create(input("G1"), actor);
        sql("UPDATE b3_boundary_municipalities SET geometry=ST_MakeEnvelope(7,51,7.25,51.2,4326) WHERE \"ID\"='G1'");
        updater.updateFor(BoundaryFixture.REFERENCE);
        assertTrue(manager.get(grant.getId(), actor).getFeatureIds().contains("INSIDE_G2"));
        sql("DELETE FROM b3_boundary_municipalities WHERE \"ID\"='G1'");
        updater.updateFor(BoundaryFixture.REFERENCE);
        assigned(manager.get(grant.getId(), actor), Set.of(), "REFERENZ_FEHLT");
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void failedFlushOrCommitBlocksAllResolverPathsUntilSuccessfulCommit(boolean deferred) throws Exception {
        var grant = manager.create(input("G1").georesourceIds(Set.of(SyntheticCircle.LINKED_GEORESOURCE)), actor);
        sql("UPDATE b3_boundary_municipalities SET geometry=NULL WHERE \"ID\"='G1'");
        installStorageFailure(deferred);
        updater.updateFor(BoundaryFixture.TARGET);
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        assertEquals(G1, manager.get(grant.getId(), actor).getFeatureIds(), "Old persisted data remains for diagnosis");
        mvc.perform(get(ROOT + "/" + grant.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.featureIds.length()").value(0))
                .andExpect(jsonPath("$.assignmentStatus").value("FEHLER"));
        mvc.perform(get(ROOT)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].featureIds.length()").value(0))
                .andExpect(jsonPath("$[0].assignmentStatus").value("FEHLER"));
        assertEmptyContributions(grant.getId());
        updater.retryPending();
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        sql("DROP FUNCTION b3_g4_fail_save() CASCADE");
        Gate commit = new Gate("g4-commit"); commitGate.set(commit);
        Future<?> retry = submit("g4-commit", updater::retryPending);
        assertTrue(commit.entered.await(10, TimeUnit.SECONDS));
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()), "Flush is insufficient to unblock");
        commit.release.countDown(); retry.get(10, TimeUnit.SECONDS);
        assertFalse(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        assigned(manager.get(grant.getId(), actor), Set.of(), "FEHLER");
    }

    @Test void unexpectedCalculationFailurePersistsErrorInAnotherTransaction() throws Exception {
        var grant = manager.create(input("G1"), actor);
        failCalculation.set(true);
        updater.updateFor(BoundaryFixture.TARGET);
        assigned(manager.get(grant.getId(), actor), Set.of(), "FEHLER");
        assertFalse(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
    }

    @ParameterizedTest @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void requestErrorStatusStorageFailureBlocksUntilLaterCommittedPersistence(boolean update, boolean deferred) throws Exception {
        var existing = update ? manager.create(input("G1").georesourceIds(Set.of(SyntheticCircle.LINKED_GEORESOURCE)), actor) : null;
        sql("UPDATE b3_boundary_municipalities SET geometry=NULL WHERE \"ID\"='G2'");
        sql("CREATE FUNCTION b3_g4_fail_save() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic request storage failure'; END $$");
        sql(deferred ? "CREATE CONSTRAINT TRIGGER b3_g4_fail_save AFTER INSERT OR UPDATE ON b3_spatial_access_grant DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION b3_g4_fail_save()"
                : "CREATE TRIGGER b3_g4_fail_save BEFORE INSERT OR UPDATE ON b3_spatial_access_grant FOR EACH ROW EXECUTE FUNCTION b3_g4_fail_save()");
        var request = update ? put(ROOT + "/" + existing.getId()) : post(ROOT);
        // Standalone MockMvc has no servlet container error page. An unresolved storage
        // exception is the actual failed request; preserve it instead of creating a 2xx response.
        assertThrows(jakarta.servlet.ServletException.class, () -> mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(input("G2")))).andReturn());
        UUID id = update ? existing.getId() : attemptedInsert.get();
        assertNotNull(id, "Observe the real generated grant ID on the INSERT binding");
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(id.toString()));
        if (update) {
            assigned(manager.get(id, actor), G1, "AKTUELL");
            assertEmptyContributions(id);
            mvc.perform(get(ROOT + "/" + id)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.featureIds.length()").value(0))
                    .andExpect(jsonPath("$.assignmentStatus").value("FEHLER"));
            updater.retryPending();
            assertTrue(BoundaryAssignmentBlocklist.isBlocked(id.toString()), "Failed retries retain the request block");
        } else assertEquals(0, count("SELECT count(*) FROM b3_spatial_access_grant"));
        sql("DROP FUNCTION b3_g4_fail_save() CASCADE");
        if (update) {
            Gate commit = new Gate("g4-request-recovery"); commitGate.set(commit);
            Future<?> recovery = submit("g4-request-recovery", () -> manager.update(id, input("G1"), actor));
            try {
                assertTrue(commit.entered.await(10, TimeUnit.SECONDS));
                assertTrue(BoundaryAssignmentBlocklist.isBlocked(id.toString()), "Successful flush does not release the request block");
            } finally { commit.release.countDown(); }
            recovery.get(10, TimeUnit.SECONDS);
            assigned(manager.get(id, actor), G1, "AKTUELL");
        } else updater.retryPending(); // The rolled-back POST left no stored grant to recompute.
        assertFalse(BoundaryAssignmentBlocklist.isBlocked(id.toString()));
    }

    @Test void listReplacementClearsRequestBlockOnlyAfterCommitAndOuterRollbackRetainsIt() throws Exception {
        var grant = manager.create(input("G1"), actor);
        sql("UPDATE b3_boundary_municipalities SET geometry=NULL WHERE \"ID\"='G2'");
        tx.executeWithoutResult(status -> {
            assigned(manager.update(grant.getId(), input("G2"), actor), Set.of(), "FEHLER");
            status.setRollbackOnly();
        });
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        var list = new SpatialAccessGrantInput(BoundaryFixture.TARGET, "kommune_a", "List").featureIds(Set.of("MOVED"));
        tx.executeWithoutResult(status -> {
            manager.update(grant.getId(), list, actor);
            assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
            status.setRollbackOnly();
        });
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        tx.executeWithoutResult(status -> {
            manager.update(grant.getId(), list, actor);
            assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        });
        assertFalse(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        assertEquals(Set.of("MOVED"), manager.get(grant.getId(), actor).getFeatureIds());
    }

    @Test void failedDiscoveryKeepsGrantPresentAndRecoversOnRetry() throws Exception {
        var grant = manager.create(input("G1"), actor);
        var staleSnapshot = tx.execute(status -> SpatialAccessFilter.snapshot(context.getBean(SpatialAccessGrantRepository.class)));
        failDiscovery.set(true);
        updater.updateFor(BoundaryFixture.TARGET);
        assertTrue(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        tx.executeWithoutResult(status -> {
            var target = em.find(de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity.class, BoundaryFixture.TARGET);
            var reader = new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(SyntheticCircle.token("kommune_a"), new JwtTokenParser());
            var result = new SpatialAccessResolver().resolveSpatialUnits(target, reader,
                    new SpatialAccessResolver.ReadAccess(true, false), staleSnapshot);
            assertEquals(SpatialAccessResolver.ResultType.TEILMENGE, result.resultType());
            assertEquals(Set.of(), result.featureIds());
            assertEquals(Set.of(grant.getId().toString()), result.contributingGrantIds());
        });
        updater.retryPending();
        assertFalse(BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()));
        assigned(manager.get(grant.getId(), actor), G1, "AKTUELL");
    }

    @Test void startupGateRetriesDiscoveryAndRebuildsStaleStateOnFreshComponents() throws Exception {
        var grant = manager.create(input("G1"), actor);
        sql("DELETE FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'");
        var freshUpdater = new BoundaryAssignmentUpdater(boundaryTransactions);
        var startup = new BoundaryAssignmentStartupSync(freshUpdater, context);
        try {
            assertEquals(4, startup.getOrder());
            assertEquals(5, BoundaryAssignmentStartupSync.RETRY_SECONDS);
            assertEquals(503, filtered(startup));
            failDiscovery.set(true);
            startup.onApplicationEvent(new ContextRefreshedEvent(context));
            assertEquals(503, filtered(startup));
            // The actual five-second scheduled retry must make the startup ready.
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(9);
            while (!freshUpdater.isInitialized() && System.nanoTime() < deadline) Thread.sleep(25);
            assertTrue(freshUpdater.isInitialized());
            assertEquals(200, filtered(startup));
            var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
            assigned(manager.get(grant.getId(), actor), expected, "AKTUELL");
            var computed = manager.get(grant.getId(), actor).getAssignmentComputedAt();
            startup.onApplicationEvent(new ContextRefreshedEvent(context));
            assertEquals(computed, manager.get(grant.getId(), actor).getAssignmentComputedAt());
        } finally { startup.stopRetries(); }
    }

    @Test void newSpringContextRebuildsPersistedStateBeforeOpeningItsHttpGate() throws Exception {
        var grant = manager.create(input("G1"), actor);
        sql("DELETE FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'");
        var restarted = new AnnotationConfigApplicationContext();
        try {
            restarted.register(Transactions.class);
            restarted.registerBean("transactionManager", JpaTransactionManager.class, () -> context.getBean(JpaTransactionManager.class));
            // The original fixture owns the shared factory beyond this restart context.
            restarted.registerBean(EntityManagerFactory.class, () -> factory.getObject(), definition -> definition.setDestroyMethodName(""));
            restarted.registerBean(SpatialUnitsMetadataRepository.class, () -> context.getBean(SpatialUnitsMetadataRepository.class));
            restarted.register(SpatialAccessLocks.class, BoundaryAssignmentService.class,
                    BoundaryAssignmentTransactions.class, BoundaryAssignmentUpdater.class, BoundaryAssignmentStartupSync.class);
            restarted.refresh();
            assertEquals(200, filtered(restarted.getBean(BoundaryAssignmentStartupSync.class)));
            var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
            assigned(manager.get(grant.getId(), actor), expected, "AKTUELL");
        } finally { restarted.close(); }
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void newTransactionKeepsG7ThroughFlushUntilItsPhysicalCompletion(boolean rollback) throws Exception {
        var grant = manager.create(input("G1"), actor);
        var persistedBefore = manager.get(grant.getId(), actor).getAssignmentComputedAt();
        events.clear();
        Gate commit = new Gate("g4-lifetime");
        commit.completionMethod = rollback ? "rollback" : "commit";
        commitGate.set(commit);
        failAfterFlush.set(rollback);
        Future<?> future = submit("g4-lifetime", () -> boundaryTransactions.recompute(grant.getId()));
        try {
            assertTrue(commit.entered.await(10, TimeUnit.SECONDS));
            try (var contender = database.connection()) {
                contender.setAutoCommit(false);
                assertFalse(tryG7(contender), "Callback and flush have ended, physical completion has not");
                var writes = events.stream().filter(e -> e.thread().equals("g4-lifetime")).toList();
                assertEquals("LOCK_G7", writes.get(0).operation());
                assertTrue(writes.stream().anyMatch(e -> e.operation().equals("READ_FEATURES")));
                assertTrue(writes.stream().anyMatch(e -> e.operation().equals("SAVE")));
                assertEquals(1, writes.stream().map(Event::transaction).distinct().count());
                commit.release.countDown();
                if (rollback) assertThrows(ExecutionException.class, () -> future.get(10, TimeUnit.SECONDS));
                else future.get(10, TimeUnit.SECONDS);
                assertTrue(tryG7(contender)); contender.rollback();
            }
            if (rollback) assertEquals(persistedBefore, manager.get(grant.getId(), actor).getAssignmentComputedAt(),
                    "Physical rollback must preserve the previous persisted assignment");
        } finally { commit.release.countDown(); }
    }

    @ParameterizedTest @CsvSource({"CREATE,false", "CREATE,true", "SWITCH,false", "SWITCH,true", "UPDATE,false", "UPDATE,true", "STARTUP,false", "STARTUP,true"})
    void competingGrantWritesAndUpdatesAcquireG7FirstWithoutCycles(String operation, boolean updateFirst) throws Exception {
        var existing = operation.equals("SWITCH") ? manager.create(new SpatialAccessGrantInput(BoundaryFixture.TARGET,
                "kommune_a", "List").featureIds(Set.of("MOVED")), actor) : manager.create(input("G1"), actor);
        sql("DELETE FROM b3_boundary_social WHERE \"ID\"='INSIDE_G1'");
        AtomicReference<UUID> created = new AtomicReference<>();
        Runnable grantWrite = () -> {
            if (operation.equals("CREATE")) created.set(manager.create(input("G1"), actor).getId());
            else manager.update(existing.getId(), input("G1"), actor);
        };
        Runnable update = operation.equals("STARTUP") ? updater::synchronizeAll : () -> updater.updateFor(BoundaryFixture.TARGET);
        Gate first = new Gate("g4-first"); gate.set(first);
        events.clear();
        Future<?> one = submit("g4-first", updateFirst ? update : grantWrite);
        Future<?> two = null;
        try {
            assertTrue(first.entered.await(10, TimeUnit.SECONDS));
            two = submit("g4-second", updateFirst ? grantWrite : update);
            awaitDatabaseWaiter();
            first.release.countDown();
            one.get(15, TimeUnit.SECONDS); two.get(15, TimeUnit.SECONDS);
            var expected = new HashSet<>(G1); expected.remove("INSIDE_G1");
            assigned(manager.get(existing.getId(), actor), expected, "AKTUELL");
            if (created.get() != null) assigned(manager.get(created.get(), actor), expected, "AKTUELL");
            for (String thread : List.of("g4-first", "g4-second")) {
                var operations = events.stream().filter(e -> e.thread().equals(thread)).toList();
                assertFalse(operations.isEmpty());
                assertEquals("LOCK_G7", operations.get(0).operation());
            }
        } finally {
            first.release.countDown();
            one.get(15, TimeUnit.SECONDS);
            if (two != null) two.get(15, TimeUnit.SECONDS);
        }
    }

    @Test void twoIndependentFeatureCommitsFinishWithTheLastCommittedGeometry() throws Exception {
        var grant = manager.create(input("G1"), actor);
        CountDownLatch firstCommitted = new CountDownLatch(1), secondCommitted = new CountDownLatch(1);
        Future<?> first = submit("g4-feature-one", () -> {
            try (var registration = BoundaryAssignmentUpdater.register(updater, BoundaryFixture.TARGET)) {
                sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.12,51.02,7.14,51.04,4326) WHERE \"ID\"='INSIDE_G1'");
                firstCommitted.countDown();
                assertTrue(secondCommitted.await(10, TimeUnit.SECONDS));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        Future<?> second = submit("g4-feature-two", () -> {
            try {
                assertTrue(firstCommitted.await(10, TimeUnit.SECONDS));
                try (var registration = BoundaryAssignmentUpdater.register(updater, BoundaryFixture.TARGET)) {
                    sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.02,51.02,7.04,51.04,4326) WHERE \"ID\"='INSIDE_G1'");
                    secondCommitted.countDown();
                }
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        first.get(15, TimeUnit.SECONDS); second.get(15, TimeUnit.SECONDS);
        assigned(manager.get(grant.getId(), actor), G1, "AKTUELL");
    }

    private SpatialUnitsManager spatialManager(OGCWebServiceManager ogc, IndicatorsManager indicators, boolean proxied) {
        var units = new SpatialUnitsManager();
        var transactions = context.getBean(JpaTransactionManager.class);
        ReflectionTestUtils.setField(units, "privateResults", context.getBean(PrivateResultAccess.class));
        ReflectionTestUtils.setField(units, "spatialMaintenance", context.getBean(PrivateResultSpatialMaintenance.class));
        ReflectionTestUtils.setField(units, "spatialTransactionManager", transactions);
        ReflectionTestUtils.setField(units, "authInfoProviderFactory", providers);
        ReflectionTestUtils.setField(units, "spatialAccessLocks", locks);
        ReflectionTestUtils.setField(units, "boundaryAssignments", context.getBeanProvider(BoundaryAssignmentUpdater.class));
        ReflectionTestUtils.setField(units, "spatialUnitsMetadataRepo", context.getBean(SpatialUnitsMetadataRepository.class));
        ReflectionTestUtils.setField(units, "spatialAccessTargetGuard", context.getBean(SpatialAccessTargetGuard.class));
        ReflectionTestUtils.setField(units, "ogcServiceManager", ogc);
        ReflectionTestUtils.setField(units, "indicatorsManager", indicators);
        ReflectionTestUtils.setField(units, "spatialUnitHierarchyManager", mock(SpatialUnitHierarchyManager.class));
        if (!proxied) return units;
        var proxy = new ProxyFactory(units); proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        return (SpatialUnitsManager) proxy.getProxy();
    }

    private void invokePath(SpatialUnitsManager units, int path) throws Exception {
        switch (path) {
            case 0 -> units.deleteAllSpatialUnitFeaturesByDatasetById(BoundaryFixture.TARGET);
            case 1 -> units.updateFeatures(new SpatialUnitPUTInputType().isPartialUpdate(true), BoundaryFixture.TARGET);
            case 2 -> units.deleteSingleSpatialUnitFeatureRecordsByFeatureId(BoundaryFixture.TARGET, "INSIDE_G1");
            case 3 -> units.deleteSingleSpatialUnitFeatureRecordByRecordId(BoundaryFixture.TARGET, "INSIDE_G1", "1");
            case 4 -> units.updateFeatureRecordByRecordId("{}", BoundaryFixture.TARGET, "INSIDE_G1", "1");
            default -> throw new AssertionError();
        }
    }

    private int filtered(BoundaryAssignmentStartupSync startup) throws Exception {
        var response = new MockHttpServletResponse();
        startup.doFilter(new MockHttpServletRequest("GET", "/management/v1/spatial-units"), response,
                (request, reply) -> ((jakarta.servlet.http.HttpServletResponse) reply).setStatus(200));
        return response.getStatus();
    }

    private void installStorageFailure(boolean deferred) throws Exception {
        sql("CREATE FUNCTION b3_g4_fail_save() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic storage failure'; END $$");
        sql(deferred ? "CREATE CONSTRAINT TRIGGER b3_g4_fail_save AFTER UPDATE ON b3_spatial_access_grant DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION b3_g4_fail_save()"
                : "CREATE TRIGGER b3_g4_fail_save BEFORE UPDATE ON b3_spatial_access_grant FOR EACH ROW EXECUTE FUNCTION b3_g4_fail_save()");
    }

    private void assertEmptyContributions(UUID id) {
        tx.executeWithoutResult(status -> {
            var snapshot = SpatialAccessFilter.snapshot(context.getBean(SpatialAccessGrantRepository.class));
            var projected = snapshot.stream().filter(g -> g.id().equals(id.toString())).findFirst().orElseThrow();
            assertEquals(Set.of(), projected.featureIds());
            var target = em.find(de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity.class, BoundaryFixture.TARGET);
            var reader = new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(SyntheticCircle.token("kommune_a"), new JwtTokenParser());
            var resolver = new SpatialAccessResolver();
            var spatial = resolver.resolveSpatialUnits(target, reader, new SpatialAccessResolver.ReadAccess(true, false), snapshot);
            assertEquals(SpatialAccessResolver.ResultType.TEILMENGE, spatial.resultType());
            assertEquals(Set.of(), spatial.featureIds());
            assertEquals(Set.of(id.toString()), spatial.contributingGrantIds());
            var join = new de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity();
            join.setSpatialUnitId(BoundaryFixture.TARGET); join.setPermissions(target.getPermissions());
            var indicator = resolver.resolveIndicatorFeatures(join, reader, new SpatialAccessResolver.ReadAccess(true, false), snapshot);
            assertEquals(SpatialAccessResolver.ResultType.TEILMENGE, indicator.resultType());
            assertEquals(Set.of(), indicator.featureIds());
            var geo = em.find(de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataGeoresourcesEntity.class, SyntheticCircle.LINKED_GEORESOURCE);
            var georesource = resolver.resolveGeoresource(geo, reader, new SpatialAccessResolver.ReadAccess(true, false), snapshot);
            assertEquals(SpatialAccessResolver.ResultType.TEILMENGE, georesource.resultType());
            assertEquals(Set.of(), georesource.featureIds());
        });
    }

    private SpatialAccessGrantInput input(String reference) {
        return new SpatialAccessGrantInput(BoundaryFixture.TARGET, "kommune_a", "Boundary test")
                .referenceSpatialUnitId(BoundaryFixture.REFERENCE).referenceFeatureId(reference);
    }
    private void assigned(SpatialAccessGrantOverview actual, Set<String> expected, String status) {
        assertEquals(expected, actual.getFeatureIds());
        assertEquals(status, actual.getAssignmentStatus().getValue());
        assertNotNull(actual.getAssignmentComputedAt());
    }
    private void sql(String sql, Object... values) throws SQLException {
        try (var c = database.connection(); var s = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) s.setObject(i + 1, values[i]);
            s.execute();
        }
    }
    private int count(String sql) throws SQLException {
        try (var c = database.connection(); var s = c.createStatement(); var r = s.executeQuery(sql)) {
            assertTrue(r.next()); return r.getInt(1);
        }
    }
    private boolean tryG7(Connection connection) throws SQLException {
        try (var s = connection.prepareStatement("SELECT pg_try_advisory_xact_lock(?)")) {
            s.setLong(1, SpatialAccessLocks.G7_ADVISORY_LOCK_KEY);
            try (var r = s.executeQuery()) { assertTrue(r.next()); return r.getBoolean(1); }
        }
    }
    private Future<?> submit(String name, Runnable task) {
        return workers.submit(() -> { Thread.currentThread().setName(name); task.run(); });
    }
    private void awaitDatabaseWaiter() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (count("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND wait_event='advisory'") > 0) return;
            Thread.sleep(15);
        }
        fail("Expected a database-observed G7 waiter");
    }
    private static final class Gate {
        final String thread;
        final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        String completionMethod = "commit";
        Gate(String thread) { this.thread = thread; }
        void await() throws SQLException {
            entered.countDown();
            try { if (!release.await(20, TimeUnit.SECONDS)) throw new SQLException("Synthetic gate timeout"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new SQLException(e); }
        }
    }
    private record Event(String transaction, String operation, String thread) { }
    private Connection observed(Connection raw) {
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            try {
                Gate commit = commitGate.get();
                if (commit != null && method.getName().equals(commit.completionMethod) && (args == null || args.length == 0)
                        && commit.thread.equals(Thread.currentThread().getName())
                        && commitGate.compareAndSet(commit, null)) commit.await();
                Object value = method.invoke(raw, args);
                if (!method.getName().equals("prepareStatement")) return value;
                String sql = (String) args[0];
                PreparedStatement statement = (PreparedStatement) value;
                return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{PreparedStatement.class}, (p, m, a) -> {
                    try {
                        if (sql.toLowerCase(Locale.ROOT).startsWith("insert into b3_spatial_access_grant ")
                                && m.getName().equals("setObject") && a.length > 1 && a[1] instanceof UUID id) attemptedInsert.set(id);
                        if (m.getName().startsWith("execute")) {
                            if (sql.contains("WITH reference_latest") && failCalculation.compareAndSet(true, false)) throw new IllegalStateException("Synthetic calculation failure");
                            if (sql.toLowerCase(Locale.ROOT).contains("reference_spatial_unit_id is not null") && failDiscovery.compareAndSet(true, false)) throw new SQLException("Synthetic discovery failure");
                        }
                        Object result = m.invoke(statement, a);
                        if (m.getName().startsWith("execute")) {
                            observe(raw, sql);
                            if (sql.toLowerCase(Locale.ROOT).startsWith("update b3_spatial_access_grant ")
                                    && Thread.currentThread().getName().equals("g4-lifetime")
                                    && failAfterFlush.compareAndSet(true, false)) throw new SQLException("Synthetic failure after flush");
                            Gate selected = gate.get();
                            if (sql.contains("pg_advisory_xact_lock") && selected != null && selected.thread.equals(Thread.currentThread().getName())
                                    && gate.compareAndSet(selected, null)) selected.await();
                        }
                        return result;
                    } catch (InvocationTargetException e) { throw e.getCause(); }
                });
            } catch (InvocationTargetException e) { throw e.getCause(); }
        });
    }
    private void observe(Connection raw, String sql) throws SQLException {
        String operation = null, lower = sql.toLowerCase(Locale.ROOT);
        if (sql.contains("pg_advisory_xact_lock")) operation = "LOCK_G7";
        else if (sql.contains("WITH reference_latest")) operation = "READ_FEATURES";
        else if (lower.startsWith("update b3_spatial_access_grant ") || lower.startsWith("insert into b3_spatial_access_grant ")) operation = "SAVE";
        else if (lower.contains("b3_spatial_access_grant") || lower.contains("metadataspatialunits")) operation = "READ_OR_ROW_LOCK";
        if (operation != null) try (var s = raw.createStatement(); var r = s.executeQuery("SELECT pg_current_xact_id()::text")) {
            assertTrue(r.next()); events.add(new Event(r.getString(1), operation, Thread.currentThread().getName()));
        }
    }
}

