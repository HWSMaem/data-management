package de.hsbo.kommonitor.datamanagement.spatialaccess.crud;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.auth.KeycloakAdminService;
import de.hsbo.kommonitor.datamanagement.api.impl.database.LastModificationManager;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real migrated PostGIS + JPA transactions + HTTP mapping, no application/IdP configuration. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpatialAccessGrantCrudTest {
    private PostgisFixture fixture;
    private AnnotationConfigApplicationContext context;
    private LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;
    private TransactionTemplate tx;
    private SpatialAccessGrantManager manager;
    private SpatialAccessTargetGuard guard;
    private SpatialAccessLocks locks;
    private SpatialUnitsMetadataRepository spatialUnits;
    private AuthInfoProviderFactory providers;
    private AuthInfoProvider admin;
    private OrganizationalUnitManager organizations;
    private MockMvc mvc;
    private final JsonMapper json = JsonMapper.builder().build();
    private static final String ROOT = "/management/v1/spatial-access-grants";

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Transactions { }

    @BeforeAll void start() throws Exception {
        fixture = new PostgisFixture();
        fixture.start();
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return fixture.connection(); }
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
        var transactionManager = new JpaTransactionManager(emf);
        tx = new TransactionTemplate(transactionManager);
        var repositories = new JpaRepositoryFactory(em);
        spatialUnits = repositories.getRepository(SpatialUnitsMetadataRepository.class);
        organizations = mock(OrganizationalUnitManager.class);
        when(organizations.getOrganizationalUnits(any())).thenAnswer(call -> SyntheticCircle.GROUPS.stream()
                .map(id -> new OrganizationalUnitOverviewType().organizationalUnitId(id)).toList());
        providers = mock(AuthInfoProviderFactory.class);
        admin = mock(AuthInfoProvider.class);
        when(admin.hasGlobalAdminPermissions()).thenReturn(true);
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean("transactionManager", JpaTransactionManager.class, () -> transactionManager);
        context.registerBean(EntityManagerFactory.class, () -> emf);
        context.registerBean(SpatialAccessGrantRepository.class, () -> repositories.getRepository(SpatialAccessGrantRepository.class));
        context.registerBean(SpatialUnitsMetadataRepository.class, () -> spatialUnits);
        context.registerBean(GeoresourcesMetadataRepository.class, () -> repositories.getRepository(GeoresourcesMetadataRepository.class));
        context.getBeanFactory().registerSingleton("organizations", organizations);
        context.register(SpatialAccessLocks.class, SpatialAccessTargetGuard.class, SpatialAccessGrantManager.class);
        context.refresh();
        manager = context.getBean(SpatialAccessGrantManager.class);
        guard = context.getBean(SpatialAccessTargetGuard.class);
        locks = context.getBean(SpatialAccessLocks.class);
        mvc = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantsController(manager, providers))
                .setControllerAdvice(new SpatialAccessGrantRequestAdvice(), new SpatialAccessGrantErrorAdvice()).build();
    }

    @AfterAll void stop() {
        if (context != null) context.close();
        if (factory != null) factory.destroy();
        if (fixture != null) fixture.close();
    }

    @BeforeEach void seed() throws Exception {
        sql("""
            TRUNCATE organizationalunits, gt_pk_metadata, regionalreferencevaluetype CASCADE;
            DROP TABLE IF EXISTS b3_circle_features, "b3_population_VALUES", "b3_rights_VALUES",
                "b3_public_VALUES", b3_geo_a, b3_geo_unlinked, b3_geo_b CASCADE;
            """);
        try (var c = fixture.connection()) { SyntheticCircle.install(c); }
        when(providers.createAuthInfoProvider()).thenReturn(admin);
        clearInvocations(organizations);
    }

    @Test void fiveHttpOperationsPersistAndFullyReplaceTheGrant() throws Exception {
        var result = mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON)
                        .content(body("b3-circle", "[\"SR1\",\"SR4\"]", "[\"b3-geo-a\"]")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.featureIds.length()").value(2))
                .andExpect(jsonPath("$.referenceSpatialUnitId").doesNotExist()).andReturn();
        String id = json.readTree(result.getResponse().getContentAsString()).get("id").asString();
        mvc.perform(get(ROOT + "/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Test"));
        mvc.perform(get(ROOT).param("spatialUnitId", "b3-circle").param("organizationalUnitId", "kommune_a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spatialUnitId\":\"b3-circle\",\"organizationalUnitId\":\"kommune_b\",\"name\":\"Replaced\",\"featureIds\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.featureIds.length()").value(0))
                .andExpect(jsonPath("$.georesourceIds.length()").value(0));
        assertEquals(0, count("b3_georesource_spatial_binding"));
        mvc.perform(delete(ROOT + "/" + id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertEquals(0, count("b3_spatial_access_grant"));
        assertEquals(0, count("b3_spatial_access_grant_feature"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}", "null", "[]",
        "{\"spatialUnitId\":\"b3-circle\",\"organizationalUnitId\":\"kommune_a\",\"name\":\"Test\"}",
        "{\"featureIds\":null}", "{\"georesourceIds\":null}", "{\"referenceSpatialUnitId\":null}",
        "{\"referenceFeatureId\":null}", "{\"extra\":true}", "{\"id\":\"forged\"}",
        "{\"featureIds\":[\"SR1\",\"SR1\"]}", "{\"georesourceIds\":[\"b3-geo-a\",\"b3-geo-a\"]}",
        "{\"featureIds\":[null]}", "{\"featureIds\":[1]}", "{\"featureIds\":[\"\"]}",
        "{\"name\":1}", "{\"name\":null}", "{\"name\":\"\"}",
        "{\"referenceFeatureId\":\"SR1\"}", "{\"referenceSpatialUnitId\":\"other\"}",
        "{\"referenceSpatialUnitId\":\"other\",\"referenceFeatureId\":\"SR1\"}"
    })
    void malformedJsonIsRejectedBeforeLossyModelDeserialization(String changes) throws Exception {
        String input = changes;
        if (!Set.of("{}", "null", "[]").contains(changes) && !changes.contains("\"spatialUnitId\"")) {
            var tree = json.readTree(body("b3-circle", "[\"SR1\"]", "[]")).deepCopy();
            var object = (tools.jackson.databind.node.ObjectNode) tree;
            json.readTree(changes).properties().forEach(e -> object.set(e.getKey(), e.getValue()));
            input = json.writeValueAsString(object);
        }
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(input))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        assertEquals(0, count("b3_spatial_access_grant"));
        assertEquals(0, count("b3_georesource_spatial_binding"));
    }

    @Test void duplicateObjectKeysTrailingJsonInvalidUuidAndEmptyFiltersUseSafe400() throws Exception {
        String valid = body("b3-circle", "[]", "[]");
        for (String invalid : List.of(valid.substring(0, valid.length() - 1) + ",\"name\":\"again\"}", valid + " {}")) {
            mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        }
        mvc.perform(get(ROOT + "/bad-uuid")).andExpect(status().isBadRequest());
        mvc.perform(get(ROOT).param("spatialUnitId", "")).andExpect(status().isBadRequest());
    }

    @Test void listAndSingleRetrievalUseCreatorVisibilityAndIndistinguishable404() throws Exception {
        UUID id = manager.create(input("b3-circle", "SR1"), admin).getId();
        AuthInfoProvider viewer = provider("kommune_a");
        when(providers.createAuthInfoProvider()).thenReturn(viewer);
        mvc.perform(get(ROOT)).andExpect(status().isOk()).andExpect(content().json("[]"));
        String hidden = mvc.perform(get(ROOT + "/" + id)).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        String absent = mvc.perform(get(ROOT + "/" + UUID.randomUUID())).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertEquals(hidden, absent);
        when(providers.createAuthInfoProvider()).thenReturn(provider("kreis"));
        mvc.perform(get(ROOT)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(ROOT).param("spatialUnitId", "other")).andExpect(content().json("[]"));
    }

    @Test void writesAuthorizePersistedTargetBeforeRejectingTargetChanges() throws Exception {
        UUID id = manager.create(input("b3-circle", "SR1"), admin).getId();
        when(providers.createAuthInfoProvider()).thenReturn(provider("kommune_a"));
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body("b3-circle", "[]", "[]")))
                .andExpect(status().isForbidden());
        mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body("other", "[]", "[]")))
                .andExpect(status().isForbidden());
        mvc.perform(delete(ROOT + "/" + id)).andExpect(status().isForbidden());
        when(providers.createAuthInfoProvider()).thenReturn(admin);
        mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body("other", "[]", "[]")))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(ROOT + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
        assertEquals(Set.of("SR1"), manager.get(id, admin).getFeatureIds());
    }

    @Test void unknownIdsGroupsOutsideTheTenantAndNonCreatorGeoReferencesAre400WithoutChanges() throws Exception {
        sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid) VALUES ('foreign','foreign','synthetic',true,'00000000-0000-0000-0000-000000000066')");
        for (String input : List.of(body("missing", "[]", "[]"), body("b3-circle", "[\"unknown\"]", "[]"),
                body("b3-circle", "[\"SR1' OR '1'='1\"]", "[]"),
                body("b3-circle", "[]", "[\"unknown\"]"),
                body("b3-circle", "[]", "[]").replace("kommune_a", "foreign"),
                body("b3-circle", "[]", "[]").replace("kommune_a", "unknown-group"))) {
            mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(input)).andExpect(status().isBadRequest());
        }
        sql("UPDATE metadatageoresources SET owner_organizationalunitid='kommune_b' WHERE datasetid='b3-geo-a'");
        when(providers.createAuthInfoProvider()).thenReturn(provider("kreis"));
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body("b3-circle", "[]", "[\"b3-geo-a\"]")))
                .andExpect(status().isBadRequest());
        assertEquals(0, count("b3_spatial_access_grant"));
        assertEquals(0, count("b3_georesource_spatial_binding"));
        verify(organizations, atLeastOnce()).getOrganizationalUnits(any());
    }

    @Test void savedInvisibleGeoReferenceCanBePreservedAndRemovedButNotNewlyAdded() throws Exception {
        var grant = manager.create(input("b3-circle", "SR1").georesourceIds(Set.of("b3-geo-a")), admin);
        sql("UPDATE metadatageoresources SET owner_organizationalunitid='kommune_b' WHERE datasetid='b3-geo-a'; DELETE FROM metadatageoresources_permissions WHERE metadatageoresources_id='b3-geo-a'");
        AuthInfoProvider owner = provider("kreis");
        var replacement = input("b3-circle", "SR2").georesourceIds(Set.of("b3-geo-a"));
        assertEquals(Set.of("b3-geo-a"), manager.update(grant.getId(), replacement, owner).getGeoresourceIds());
        manager.update(grant.getId(), input("b3-circle", "SR2"), owner);
        assertEquals(0, count("b3_georesource_spatial_binding"));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(SpatialAccessGrantException.class,
                () -> manager.update(grant.getId(), replacement, owner)).getStatus());
        assertEquals(Set.of(), manager.get(grant.getId(), admin).getGeoresourceIds());
    }

    @Test void conflictingPutPreservesEveryGrantFeatureLinkAndBinding() throws Exception {
        addTarget("second");
        manager.create(input("b3-circle", "SR1", "SR2").georesourceIds(Set.of("b3-geo-a")), admin);
        var loser = manager.create(input("second", "SR3").georesourceIds(Set.of("b3-geo-b")), admin);
        var before = grantState();
        mvc.perform(put(ROOT + "/" + loser.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("second", "[\"SR1\",\"SR4\"]", "[\"b3-geo-a\"]")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        assertEquals(before, grantState(), "Rejected PUT must preserve full rows, including timestamps and the old link");
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown-group", "foreign-group", "unknown-geo", "invisible-geo", "viewer-geo"})
    void invalidPutPreservesEveryGrantFeatureLinkAndBinding(String variant) throws Exception {
        sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid) VALUES ('foreign','foreign','synthetic',true,'00000000-0000-0000-0000-000000000066')");
        var stored = manager.create(input("b3-circle", "SR1", "SR4").georesourceIds(Set.of("b3-geo-b")), admin);
        manager.create(input("b3-circle", "SR2").georesourceIds(Set.of("b3-geo-b")), admin);
        String payload = body("b3-circle", "[\"SR3\"]", "[\"b3-geo-b\"]");
        if (variant.equals("unknown-group")) payload = payload.replace("kommune_a", "unknown-group");
        if (variant.equals("foreign-group")) payload = payload.replace("kommune_a", "foreign");
        if (variant.equals("unknown-geo")) payload = payload.replace("b3-geo-b", "unknown-geo");
        if (variant.endsWith("-geo") && !variant.equals("unknown-geo")) {
            sql("UPDATE metadatageoresources SET owner_organizationalunitid='kommune_b' WHERE datasetid='b3-geo-a'");
            if (variant.equals("invisible-geo")) sql("DELETE FROM metadatageoresources_permissions WHERE metadatageoresources_id='b3-geo-a'");
            // A has a viewer permission on geo-a, while kreis still owns the target.
            when(providers.createAuthInfoProvider()).thenReturn(provider("kreis", "kommune_a"));
            payload = payload.replace("b3-geo-b", "b3-geo-a");
        }
        var before = grantState();
        String safeError = mvc.perform(put(ROOT + "/" + stored.getId()).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(safeError.contains("Linked A"), "Errors must not disclose foreign resource metadata");
        assertFalse(safeError.contains("00000000-0000-0000-0000-000000000066"));
        assertEquals(before, grantState(), "Rejected PUT must preserve all grants, IDs, links and bindings");
    }

    @Test void actualGeoresourceDeletePreservesMultipleGrantsAndUnrelatedLinks() throws Exception {
        // LIKE INCLUDING ALL copied geo-a's serial default into unrelated synthetic
        // tables. Confirm that fixture-only dependency, then detach the two defaults.
        // Otherwise dropping geo-a's owned sequence fails for an artificial reason.
        try (var c = fixture.connection(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                SQLException dependency = assertThrows(SQLException.class, () -> s.execute("DROP TABLE b3_geo_a"));
                assertEquals("2BP01", dependency.getSQLState());
                assertTrue(dependency.getMessage().contains("b3_geo_a_fid_seq"));
                System.out.println("B3_DELETE_FIXTURE_DEPENDENCY " + dependency.getMessage());
            } finally { c.rollback(); }
        }
        sql("ALTER TABLE b3_geo_b ALTER COLUMN fid DROP DEFAULT; ALTER TABLE b3_geo_unlinked ALTER COLUMN fid DROP DEFAULT");
        var first = manager.create(input("b3-circle", "SR1", "SR2")
                .georesourceIds(Set.of("b3-geo-a", "b3-geo-b")), admin);
        var second = manager.create(input("b3-circle", "SR3").organizationalUnitId("kommune_b")
                .georesourceIds(Set.of("b3-geo-a")), admin);
        var before = grantState();
        var repositories = new JpaRepositoryFactory(em);
        var deleteManager = new GeoresourcesManager();
        ReflectionTestUtils.setField(deleteManager, "georesourcesMetadataRepo", repositories.getRepository(GeoresourcesMetadataRepository.class));
        ReflectionTestUtils.setField(deleteManager, "indicatorsManager", mock(IndicatorsManager.class));
        ReflectionTestUtils.setField(deleteManager, "scriptManager", mock(de.hsbo.kommonitor.datamanagement.api.impl.scripts.ScriptManager.class));
        ReflectionTestUtils.setField(deleteManager, "ogcServiceManager", mock(OGCWebServiceManager.class));
        var proxy = new ProxyFactory(deleteManager);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(context.getBean(JpaTransactionManager.class), new AnnotationTransactionAttributeSource()));
        var controller = new GeoresourcesController(JsonMapper.builder().build(), mock(jakarta.servlet.http.HttpServletRequest.class));
        ReflectionTestUtils.setField(controller, "georesourcesManager", proxy.getProxy());
        ReflectionTestUtils.setField(controller, "lastModManager", mock(LastModificationManager.class));
        String url;
        try (var c = fixture.connection()) { url = c.getMetaData().getURL(); }
        var uri = java.net.URI.create(url.substring(5));
        var env = new org.springframework.mock.env.MockEnvironment().withProperty("database.host", uri.getHost())
                .withProperty("database.port", Integer.toString(uri.getPort())).withProperty("database.name", "b3_fixture")
                .withProperty("spring.datasource.url", url).withProperty("spring.datasource.username", "b3_fixture")
                .withProperty("spring.datasource.password", "synthetic-test-only");
        new de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil(spatialUnits,
                repositories.getRepository(GeoresourcesMetadataRepository.class),
                repositories.getRepository(de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsMetadataRepository.class), env);
        var deleteMvc = MockMvcBuilders.standaloneSetup(controller).build();
        deleteMvc.perform(delete("/management/georesources/b3-geo-a")).andExpect(status().isOk());
        var after = grantState();
        assertEquals(before.get("b3_spatial_access_grant"), after.get("b3_spatial_access_grant"));
        assertEquals(before.get("b3_spatial_access_grant_feature"), after.get("b3_spatial_access_grant_feature"));
        assertEquals(Set.of("SR1", "SR2"), manager.get(first.getId(), admin).getFeatureIds());
        assertEquals(Set.of("SR3"), manager.get(second.getId(), admin).getFeatureIds());
        assertEquals(Set.of("b3-geo-b"), manager.get(first.getId(), admin).getGeoresourceIds());
        assertEquals(Set.of(), manager.get(second.getId(), admin).getGeoresourceIds());
        assertEquals(1, count("b3_spatial_access_grant_georesource"));
        assertEquals(1, count("b3_georesource_spatial_binding"));
        assertEquals(0, scalar("SELECT count(*) FROM metadatageoresources WHERE datasetid='b3-geo-a'"));
        assertEquals(0, scalar("SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_name='b3_geo_a'"));
        assertEquals(4, count("b3_geo_b"));
    }

    @Test void bindingAllowsSameTargetRejectsAnotherAndReleasesAfterLastLink() throws Exception {
        addTarget("second");
        var first = manager.create(input("b3-circle", "SR1").georesourceIds(Set.of("b3-geo-a")), admin);
        var same = manager.create(input("b3-circle", "SR2").georesourceIds(Set.of("b3-geo-a")), admin);
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body("second", "[]", "[\"b3-geo-a\"]")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_GRANT"));
        assertEquals(2, count("b3_spatial_access_grant"));
        manager.delete(first.getId(), admin);
        assertEquals(1, count("b3_georesource_spatial_binding"));
        manager.delete(same.getId(), admin);
        assertEquals(0, count("b3_georesource_spatial_binding"));
        assertNotNull(manager.create(input("second").georesourceIds(Set.of("b3-geo-a")), admin).getId());
    }

    @Test void successfulGroupDeletionCascadesGrantsFeaturesLinksAndUnusedBindings() throws Exception {
        var issuedToken = provider("untergruppe");
        manager.create(input("b3-circle", "SR1").organizationalUnitId("untergruppe").georesourceIds(Set.of("b3-geo-a")), admin);
        boolean readable = inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER));
        sql("DELETE FROM organizationalunits WHERE organizationalunitid='untergruppe'");
        assertEquals(0, count("b3_spatial_access_grant"));
        assertEquals(0, count("b3_spatial_access_grant_feature"));
        assertEquals(0, count("b3_spatial_access_grant_georesource"));
        assertEquals(0, count("b3_georesource_spatial_binding"));
        assertEquals(readable, inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER)));
        assertEquals(0, scalar("SELECT count(*) FROM organizationalunits WHERE organizationalunitid='untergruppe'"));
    }

    @ParameterizedTest @ValueSource(strings = {"permissions", "owner", "children", "mandant"})
    void failedGroupDeletionRollsBackGrantsAndAllFourRightsTables(String blocker) throws Exception {
        sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid) VALUES ('blocked','blocked','synthetic',true,'00000000-0000-0000-0000-000000000088')");
        if (blocker.equals("permissions")) {
            sql("""
                INSERT INTO permissions(permissionid,organizationalunit,permissionlevel,permissiontype) VALUES ('blocked-read','blocked',2,'resources');
                INSERT INTO metadataindicators_permissions VALUES ('b3-population','blocked-read');
                INSERT INTO indicatorspatialunits_permissions VALUES ('b3-join-population','blocked-read');
                INSERT INTO metadataspatialunits_permissions VALUES ('b3-circle','blocked-read');
                INSERT INTO metadatageoresources_permissions VALUES ('b3-geo-a','blocked-read');
                """);
        } else if (blocker.equals("owner")) {
            sql("UPDATE metadatageoresources SET owner_organizationalunitid='blocked' WHERE datasetid='b3-geo-a'");
        } else {
            sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid," +
                    (blocker.equals("children") ? "parent" : "mandant") + ") VALUES ('dependent','dependent','synthetic',false,'00000000-0000-0000-0000-000000000089','blocked')");
        }
        // Create through the normal visible group, then point at the isolated FK test group.
        var grant = manager.create(input("b3-circle", "SR1").georesourceIds(Set.of("b3-geo-a")), admin);
        sql("UPDATE b3_spatial_access_grant SET organizational_unit_id='blocked'");
        Map<String, Long> before = rightsSnapshot();
        try (var c = fixture.connection()) {
            c.setAutoCommit(false);
            try (var statement = c.createStatement()) {
                SQLException failure = assertThrows(SQLException.class, () -> statement.execute("DELETE FROM organizationalunits WHERE organizationalunitid='blocked'"));
                assertEquals("23503", failure.getSQLState());
                c.rollback();
            }
        }
        assertEquals(before, rightsSnapshot());
        assertEquals(1, scalar("SELECT count(*) FROM organizationalunits WHERE organizationalunitid='blocked'"));
        assertEquals(1, count("b3_spatial_access_grant"));
        assertEquals(1, count("b3_spatial_access_grant_feature"));
        assertEquals(1, count("b3_spatial_access_grant_georesource"));
        assertEquals(1, count("b3_georesource_spatial_binding"));
        assertEquals(grant.getId(), manager.get(grant.getId(), admin).getId());
    }

    @Test void georesourceDeletionRemovesOnlyReferencesAndBinding() throws Exception {
        var grant = manager.create(input("b3-circle", "SR1").georesourceIds(Set.of("b3-geo-a")), admin);
        sql("DELETE FROM metadatageoresources_permissions WHERE metadatageoresources_id='b3-geo-a'; DELETE FROM metadatageoresources WHERE datasetid='b3-geo-a'");
        assertEquals(1, count("b3_spatial_access_grant"));
        assertEquals(1, count("b3_spatial_access_grant_feature"));
        assertEquals(0, count("b3_georesource_spatial_binding"));
        assertEquals(Set.of(), manager.get(grant.getId(), admin).getGeoresourceIds());
    }

    @Test void actualGroupControllerReturns200AndRemovesDescendantGrantsWithoutAddingTokenRights() throws Exception {
        sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid,parent) VALUES ('child','child','synthetic',false,'00000000-0000-0000-0000-000000000099','untergruppe')");
        manager.create(input("b3-circle", "SR1").organizationalUnitId("untergruppe").georesourceIds(Set.of("b3-geo-a")), admin);
        var childGrant = manager.create(input("b3-circle", "SR2").georesourceIds(Set.of("b3-geo-a")), admin);
        sql("UPDATE b3_spatial_access_grant SET organizational_unit_id='child' WHERE id='" + childGrant.getId() + "'");
        AuthInfoProvider issuedToken = provider("untergruppe");
        assertFalse(inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER)));
        Map<String, Long> before = rightsSnapshot();
        assertEquals(HttpStatus.OK, groupController().deleteOrganizationalUnit("untergruppe").getStatusCode());
        assertEquals(0, scalar("SELECT count(*) FROM organizationalunits WHERE organizationalunitid IN ('untergruppe','child')"));
        assertEquals(0, count("b3_spatial_access_grant"));
        assertEquals(0, count("b3_spatial_access_grant_feature"));
        assertEquals(0, count("b3_spatial_access_grant_georesource"));
        assertEquals(0, count("b3_georesource_spatial_binding"));
        before.remove("organizationalunits");
        Map<String, Long> after = rightsSnapshot(); after.remove("organizationalunits");
        assertEquals(before, after);
        assertFalse(inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER)));
    }

    @ParameterizedTest @ValueSource(strings = {"permissions", "owner", "mandant"})
    void actualGroupControllerReturns409AndRollsBackAllDatabaseEffects(String blocker) throws Exception {
        String group = blocker.equals("permissions") ? "kommune_a" : "untergruppe";
        if (blocker.equals("owner")) sql("UPDATE metadatageoresources SET owner_organizationalunitid='untergruppe' WHERE datasetid='b3-geo-a'");
        if (blocker.equals("mandant")) sql("UPDATE organizationalunits SET mandant='untergruppe' WHERE organizationalunitid='weitere'");
        manager.create(input("b3-circle", "SR1").organizationalUnitId(group).georesourceIds(Set.of("b3-geo-a")), admin);
        AuthInfoProvider issuedToken = provider(group);
        boolean beforeToken = inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER));
        Map<String, Long> before = rightsSnapshot();
        var response = groupController().deleteOrganizationalUnit(group);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertInstanceOf(ErrorType.class, response.getBody());
        assertEquals("The organizational unit cannot be deleted while dependent resources or organizational units exist.",
                ((ErrorType) response.getBody()).getMessage());
        assertEquals(before, rightsSnapshot());
        assertEquals(1, count("b3_spatial_access_grant"));
        assertEquals(1, count("b3_spatial_access_grant_feature"));
        assertEquals(1, count("b3_spatial_access_grant_georesource"));
        assertEquals(1, count("b3_georesource_spatial_binding"));
        assertEquals(beforeToken, inTx(() -> issuedToken.checkPermissions(spatialUnits.findByDatasetId("b3-circle"), PermissionLevelType.VIEWER)));
    }

    @Test void targetDelete409PrecedesEveryExistingDeleteSideEffectAndPreservesAllData() throws Exception {
        manager.create(input("b3-circle", "SR1").georesourceIds(Set.of("b3-geo-a")), admin);
        SpatialUnitsManager realDelete = deleteManager();
        var deleteController = new SpatialUnitsController(JsonMapper.builder().build(), mock(jakarta.servlet.http.HttpServletRequest.class));
        ReflectionTestUtils.setField(deleteController, "spatialUnitsManager", realDelete);
        Map<String, Long> before = rightsSnapshot();
        try (var features = mockStatic(SpatialFeatureDatabaseHandler.class)) {
            var response = deleteController.deleteSpatialUnitById("b3-circle");
            assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
            assertEquals("TARGET_HAS_GRANTS", ((SpatialAccessGrantError) response.getBody()).getCode());
            features.verifyNoInteractions();
        }
        assertEquals(before, rightsSnapshot());
        assertEquals(5, count("b3_circle_features"));
        assertEquals(5, count("\"b3_population_VIEW\""));
        assertEquals(1, count("b3_spatial_access_grant"));
        assertEquals(1, count("b3_spatial_access_grant_georesource"));
    }

    @ParameterizedTest @ValueSource(booleans = {true, false})
    void listCreationAndTargetDeletionSerializeUntilTheOuterCommit(boolean creationFirst) throws Exception {
        addTarget("race-target");
        var pool = Executors.newSingleThreadExecutor();
        var started = new CountDownLatch(1);
        var worker = new CompletableFuture<Future<HttpStatus>>();
        try {
            tx.executeWithoutResult(status -> {
                if (creationFirst) manager.create(input("race-target"), admin);
                else {
                    guard.assertDeletable("race-target");
                    em.createNativeQuery("DELETE FROM metadataspatialunits WHERE datasetid='race-target'").executeUpdate();
                }
                worker.complete(pool.submit(() -> {
                    started.countDown();
                    try {
                        if (creationFirst) tx.executeWithoutResult(s -> guard.assertDeletable("race-target"));
                        else manager.create(input("race-target"), admin);
                        return HttpStatus.OK;
                    } catch (SpatialAccessGrantException failure) { return failure.getStatus(); }
                }));
                try {
                    assertTrue(started.await(5, TimeUnit.SECONDS));
                    awaitAdvisoryWaiter();
                    assertFalse(worker.join().isDone(), "JPA flush/callback completion must not release G7");
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            assertEquals(creationFirst ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST, worker.join().get(10, TimeUnit.SECONDS));
            assertEquals(creationFirst ? 1 : 0, scalar("SELECT count(*) FROM b3_spatial_access_grant WHERE spatial_unit_id='race-target'"));
            assertEquals(5, count("b3_circle_features"));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS)); }
    }

    @Test void concurrentConflictingApiBindingsProduceOne400AndNoPartialGrant() throws Exception {
        addTarget("second");
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (String target : List.of("b3-circle", "second")) {
                results.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body(target, "[]", "[\"b3-geo-a\"]")))
                            .andReturn().getResponse().getStatus();
                }));
            }
            List<Integer> statuses = List.of(results.get(0).get(15, TimeUnit.SECONDS), results.get(1).get(15, TimeUnit.SECONDS));
            assertTrue(statuses.containsAll(List.of(201, 400)), statuses.toString());
            assertEquals(1, count("b3_spatial_access_grant"));
            assertEquals(1, count("b3_georesource_spatial_binding"));
            assertEquals(1, count("b3_spatial_access_grant_georesource"));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS)); }
    }

    @Test void databaseCompositeForeignKeysAndImmutableTargetEnforceTheContract() throws Exception {
        addTarget("second");
        var first = manager.create(input("b3-circle").georesourceIds(Set.of("b3-geo-a")), admin);
        var second = manager.create(input("second"), admin);
        for (String statement : List.of(
                "UPDATE b3_spatial_access_grant SET spatial_unit_id='second' WHERE id='" + first.getId() + "'",
                "INSERT INTO b3_spatial_access_grant_georesource VALUES ('" + second.getId() + "','b3-geo-a','b3-circle')",
                "INSERT INTO b3_spatial_access_grant_georesource VALUES ('" + second.getId() + "','b3-geo-a','second')",
                "INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','second')")) {
            SQLException failure = assertThrows(SQLException.class, () -> sql(statement));
            assertTrue(Set.of("23503", "23505", "23514").contains(failure.getSQLState()));
        }
        assertEquals(2, count("b3_spatial_access_grant"));
        assertEquals(1, count("b3_spatial_access_grant_georesource"));
    }

    private void awaitAdvisoryWaiter() throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < until) {
            if (scalar("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND NOT granted AND objid=" + (SpatialAccessLocks.G7_ADVISORY_LOCK_KEY & 0xffffffffL)) > 0) return;
            Thread.sleep(20);
        }
        fail("Expected a database-observed G7 lock waiter");
    }

    private SpatialUnitsManager deleteManager() {
        var result = new SpatialUnitsManager();
        // This suite isolates existing grant deletion precedence for unmarked data.
        ReflectionTestUtils.setField(result,"privateResults",mock(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class));
        ReflectionTestUtils.setField(result, "spatialAccessTargetGuard", guard);
        ReflectionTestUtils.setField(result, "spatialUnitsMetadataRepo", spatialUnits);
        ReflectionTestUtils.setField(result, "indicatorsManager", mock(IndicatorsManager.class));
        ReflectionTestUtils.setField(result, "ogcServiceManager", mock(OGCWebServiceManager.class));
        ReflectionTestUtils.setField(result, "spatialUnitHierarchyManager", mock(SpatialUnitHierarchyManager.class));
        var proxy = new ProxyFactory(result);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(context.getBean(JpaTransactionManager.class), new AnnotationTransactionAttributeSource()));
        return (SpatialUnitsManager) proxy.getProxy();
    }
    private AuthInfoProvider provider(String... groups) {
        return new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(SyntheticCircle.token(groups), new JwtTokenParser());
    }
    private OrganizationalUnitController groupController() {
        var realManager = new OrganizationalUnitManager();
        ReflectionTestUtils.setField(realManager, "organizationalUnitRepository", new JpaRepositoryFactory(em).getRepository(OrganizationalUnitRepository.class));
        ReflectionTestUtils.setField(realManager, "keycloakAdminService", mock(KeycloakAdminService.class));
        ReflectionTestUtils.setField(realManager, "defaultAnonymousOUname", "public");
        ReflectionTestUtils.setField(realManager, "defaultAuthenticatedOUname", "kommonitor");
        var proxy = new ProxyFactory(realManager);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(context.getBean(JpaTransactionManager.class), new AnnotationTransactionAttributeSource()));
        var controller = new OrganizationalUnitController(JsonMapper.builder().build(), mock(jakarta.servlet.http.HttpServletRequest.class));
        ReflectionTestUtils.setField(controller, "organizationalUnitManager", proxy.getProxy());
        ReflectionTestUtils.setField(controller, "lastModManager", mock(LastModificationManager.class));
        return controller;
    }
    private static SpatialAccessGrantInput input(String target, String... ids) {
        return new SpatialAccessGrantInput(target, "kommune_a", "Test").featureIds(new LinkedHashSet<>(List.of(ids)));
    }
    private static String body(String target, String ids, String geos) {
        return "{\"spatialUnitId\":\"" + target + "\",\"organizationalUnitId\":\"kommune_a\",\"name\":\"Test\",\"featureIds\":" + ids + ",\"georesourceIds\":" + geos + "}";
    }
    private void addTarget(String id) throws Exception {
        sql("INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,owner_organizationalunitid,mandant_organizationalunitid) VALUES ('" + id + "','" + id + "','b3_circle_features',false,false,4326,'kreis','kreis')");
    }
    private <T> T inTx(Supplier<T> work) { return tx.execute(status -> work.get()); }
    private void sql(String sql) throws Exception {
        try (var c = fixture.connection(); var s = c.createStatement()) { s.execute(sql); }
    }
    private long count(String table) throws Exception { return scalar("SELECT count(*) FROM " + table); }
    private long scalar(String sql) throws Exception {
        try (var c = fixture.connection(); var s = c.createStatement(); var r = s.executeQuery(sql)) {
            assertTrue(r.next()); return r.getLong(1);
        }
    }
    private Map<String, Long> rightsSnapshot() throws Exception {
        Map<String, Long> result = new TreeMap<>();
        for (String table : List.of("organizationalunits", "permissions", "metadataspatialunits", "metadataindicators",
                "indicatorspatialunits", "metadatageoresources", "metadataindicators_permissions", "indicatorspatialunits_permissions",
                "metadataspatialunits_permissions", "metadatageoresources_permissions")) result.put(table, count(table));
        return result;
    }

    /** Database rows, not a reimplementation of the grant update algorithm. */
    private Map<String, List<String>> grantState() throws Exception {
        Map<String, List<String>> snapshot = new TreeMap<>();
        for (String table : List.of("b3_spatial_access_grant", "b3_spatial_access_grant_feature",
                "b3_spatial_access_grant_georesource", "b3_georesource_spatial_binding")) {
            List<String> rows = new ArrayList<>();
            try (var c = fixture.connection(); var s = c.createStatement();
                 var r = s.executeQuery("SELECT row_to_json(t)::text FROM " + table + " t ORDER BY row_to_json(t)::text")) {
                while (r.next()) rows.add(r.getString(1));
            }
            snapshot.put(table, rows);
        }
        return snapshot;
    }
}
