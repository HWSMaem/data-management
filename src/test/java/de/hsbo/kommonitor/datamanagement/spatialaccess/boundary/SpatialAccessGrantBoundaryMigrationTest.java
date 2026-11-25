package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantEntity;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import java.sql.*;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Real root installation and populated grant-schema upgrade, without application or IdP configuration. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpatialAccessGrantBoundaryMigrationTest {
    private static final UUID GRANT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
    private static final String GRANT = "b3_spatial_access_grant";
    private PostgisFixture fixture;

    @BeforeAll void start() { fixture = new PostgisFixture(); fixture.start(); }
    @AfterAll void stop() { if (fixture != null) fixture.close(); }
    @BeforeEach void reset() throws Exception {
        sql("DROP SCHEMA public CASCADE; CREATE SCHEMA public; CREATE EXTENSION postgis");
    }

    @Test void emptyRootInstallationIsRepeatableAndMatchesTheBestandReferenceIdType() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        long changes = scalar("SELECT count(*) FROM databasechangelog");
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        assertEquals(changes, scalar("SELECT count(*) FROM databasechangelog"));
        assertEquals(0, scalar("SELECT count(*) FROM " + GRANT));
        assertEquals(5, scalar("SELECT count(*) FROM information_schema.columns WHERE table_name='" + GRANT
                + "' AND column_name IN ('reference_spatial_unit_id','reference_feature_id','assignment_status',"
                + "'assignment_computed_at','assignment_message') AND is_nullable='YES' AND column_default IS NULL"));
        assertEquals(1, scalar("SELECT count(*) FROM information_schema.columns r JOIN information_schema.columns b "
                + "ON r.data_type=b.data_type AND r.character_maximum_length=b.character_maximum_length "
                + "WHERE r.table_name='" + GRANT + "' AND r.column_name='reference_spatial_unit_id' "
                + "AND b.table_name='metadataspatialunits' AND b.column_name='datasetid'"));
        assertEquals(1, scalar("SELECT count(*) FROM information_schema.columns WHERE table_name='" + GRANT
                + "' AND column_name='assignment_computed_at' AND data_type='timestamp with time zone'"));
        assertEquals(1, scalar("SELECT count(*) FROM databasechangelog WHERE id='b3-boundary-columns-1'"));
    }

    @Test void populatedCoreUpgradePreservesGrantsFeaturesLinksBindingsAndRights() throws Exception {
        fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
        fixture.migrate("db/changelog/kommonitor-changelog-6.0.0.xml");
        fixture.migrate("db/changelog/kommonitor-changelog-b3-core.xml");
        seedList();
        sql("""
            INSERT INTO b3_spatial_access_grant_feature VALUES ('%s','SR1');
            INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle');
            INSERT INTO b3_spatial_access_grant_georesource VALUES ('%s','b3-geo-a','b3-circle');
            """.formatted(GRANT_ID, GRANT_ID));
        String before = text("SELECT row_to_json(g)::text FROM " + GRANT + " g");
        long rights = scalar("SELECT count(*) FROM permissions");
        long features = scalar("SELECT count(*) FROM b3_circle_features");
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        String after = text("SELECT row_to_json(g)::text FROM (SELECT id,spatial_unit_id,organizational_unit_id,name,"
                + "created_at,updated_at FROM " + GRANT + ") g");
        assertEquals(before, after);
        assertEquals(1, scalar("SELECT count(*) FROM " + GRANT + " WHERE reference_spatial_unit_id IS NULL "
                + "AND reference_feature_id IS NULL AND assignment_status IS NULL "
                + "AND assignment_computed_at IS NULL AND assignment_message IS NULL"));
        assertEquals(1, scalar("SELECT count(*) FROM b3_spatial_access_grant_feature WHERE feature_id='SR1'"));
        assertEquals(1, scalar("SELECT count(*) FROM b3_spatial_access_grant_georesource"));
        assertEquals(1, scalar("SELECT count(*) FROM b3_georesource_spatial_binding"));
        assertEquals(rights, scalar("SELECT count(*) FROM permissions"));
        assertEquals(features, scalar("SELECT count(*) FROM b3_circle_features"));
    }

    @Test void databaseRejectsPartialPairsSelfReferenceInvalidStatusAndMixedCalculationFields() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        seedList();
        // Each rejected UPDATE must leave the existing list grant unchanged.
        var invalid = Map.ofEntries(
                Map.entry(reference("reference", "AKTUELL").replace(", reference_feature_id='REF1'", ""), "b3_reference_pair"),
                Map.entry("reference_feature_id='REF1'", "b3_reference_pair"),
                Map.entry(reference("b3-circle", "AKTUELL"), "b3_reference_not_target"),
                Map.entry(reference("reference", "UNKNOWN"), "b3_assignment_status"),
                Map.entry(reference("reference", "AKTUELL").replace("assignment_status='AKTUELL'", "assignment_status=NULL"), "b3_assignment_mode"),
                Map.entry(reference("reference", "AKTUELL").replace("assignment_computed_at=now()", "assignment_computed_at=NULL"), "b3_assignment_mode"),
                Map.entry(reference("reference", "AKTUELL").replace("assignment_message=''", "assignment_message=NULL"), "b3_assignment_mode"),
                Map.entry("assignment_status='AKTUELL'", "b3_assignment_mode"),
                Map.entry("assignment_computed_at=now()", "b3_assignment_mode"),
                Map.entry("assignment_message=''", "b3_assignment_mode"));
        for (var entry : invalid.entrySet()) {
            String update = "UPDATE " + GRANT + " SET " + entry.getKey();
            SQLException failure = assertThrows(SQLException.class, () -> sql(update), entry.getKey());
            assertEquals("23514", failure.getSQLState(), entry.getKey());
            assertTrue(failure.getMessage().contains(entry.getValue()), failure.getMessage());
            assertEquals(1, scalar("SELECT count(*) FROM " + GRANT + " WHERE reference_spatial_unit_id IS NULL "
                    + "AND reference_feature_id IS NULL AND assignment_status IS NULL "
                    + "AND assignment_computed_at IS NULL AND assignment_message IS NULL"));
        }
        for (String status : List.of("AKTUELL", "FEHLER", "REFERENZ_FEHLT")) {
            sql("UPDATE " + GRANT + " SET " + reference("reference", status));
            assertEquals(status, text("SELECT assignment_status FROM " + GRANT));
        }
        sql("UPDATE " + GRANT + " SET reference_spatial_unit_id=NULL, reference_feature_id=NULL, "
                + "assignment_status=NULL, assignment_computed_at=NULL, assignment_message=NULL");
    }

    @Test void referenceDeletionRetainsDiagnosisWhileTargetAndGroupRulesStayIntact() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        seedList();
        sql("INSERT INTO metadataspatialunits(datasetid,datasetname,isoutlinelayer,ispublic,sridepsg) "
                + "VALUES ('reference','reference',false,false,4326)");
        sql("UPDATE " + GRANT + " SET " + reference("reference", "AKTUELL"));
        sql("DELETE FROM metadataspatialunits WHERE datasetid='reference'");
        assertEquals("reference/REF1", text("SELECT reference_spatial_unit_id || '/' || reference_feature_id FROM " + GRANT));
        // The updater performs this transition; the schema must permit retaining deleted identifiers.
        sql("UPDATE " + GRANT + " SET assignment_status='REFERENZ_FEHLT', assignment_message='Reference missing'");
        SQLException protectedTarget = assertThrows(SQLException.class,
                () -> sql("DELETE FROM metadataspatialunits WHERE datasetid='b3-circle'"));
        assertEquals("23503", protectedTarget.getSQLState());
        assertEquals(1, scalar("SELECT count(*) FROM " + GRANT));
        // A dedicated group has no legacy permissions, so the existing FK permits its deletion.
        sql("INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid) "
                + "VALUES ('grant-only','grant-only','synthetic',false,'00000000-0000-0000-0000-0000000000b2')");
        sql("UPDATE " + GRANT + " SET organizational_unit_id='grant-only'");
        sql("DELETE FROM organizationalunits WHERE organizationalunitid='grant-only'");
        assertEquals(0, scalar("SELECT count(*) FROM " + GRANT));
    }

    @Test void entityRoundTripPersistsReferenceStatusTimestampMessageAndTheSingleFeatureSet() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (var c = fixture.connection()) { SyntheticCircle.install(c); }
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return fixture.connection(); }
            @Override public Connection getConnection(String user, String password) throws SQLException { return getConnection(); }
        });
        factory.setPackagesToScan("de.hsbo.kommonitor.datamanagement.api.impl");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none",
                "hibernate.implicit_naming_strategy", "org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl",
                "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"));
        try {
            factory.afterPropertiesSet();
            try (var em = Objects.requireNonNull(factory.getObject()).createEntityManager()) {
                var grant = new SpatialAccessGrantEntity();
                var computedAt = OffsetDateTime.parse("2026-11-19T12:34:56.123456+01:00");
                grant.setSpatialUnitId("b3-circle");
                grant.setOrganizationalUnitId("kommune_a");
                grant.setName("Reference grant");
                grant.setReferenceSpatialUnitId("deleted-reference");
                grant.setReferenceFeatureId("REF1");
                grant.setAssignmentStatus("FEHLER");
                grant.setAssignmentComputedAt(computedAt);
                grant.setAssignmentMessage("Safe diagnostic");
                grant.setFeatureIds(Set.of("SR1", "SR2"));
                em.getTransaction().begin();
                em.persist(grant);
                em.getTransaction().commit();
                em.clear();
                em.getTransaction().begin();
                var stored = em.find(SpatialAccessGrantEntity.class, grant.getId());
                assertEquals("deleted-reference", stored.getReferenceSpatialUnitId());
                assertEquals("REF1", stored.getReferenceFeatureId());
                assertEquals("FEHLER", stored.getAssignmentStatus());
                assertEquals(computedAt.toInstant(), stored.getAssignmentComputedAt().toInstant());
                assertEquals("Safe diagnostic", stored.getAssignmentMessage());
                assertEquals(Set.of("SR1", "SR2"), stored.getFeatureIds());
                stored.setReferenceSpatialUnitId(null);
                stored.setReferenceFeatureId(null);
                stored.setAssignmentStatus(null);
                stored.setAssignmentComputedAt(null);
                stored.setAssignmentMessage(null);
                stored.setFeatureIds(Set.of());
                em.getTransaction().commit();
                em.clear();
                assertNull(em.find(SpatialAccessGrantEntity.class, grant.getId()).getAssignmentStatus());
            }
        } finally { factory.destroy(); }
        assertEquals(0, scalar("SELECT count(*) FROM b3_spatial_access_grant_feature"));
    }

    @Test void boundaryRollbackRemovesOnlyItsColumnsAndCanBeAppliedAgain() throws Exception {
        String boundaryChangelog = "db/changelog/kommonitor-changelog-b3-boundary.xml";
        fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
        fixture.migrate("db/changelog/kommonitor-changelog-6.0.0.xml");
        fixture.migrate("db/changelog/kommonitor-changelog-b3-core.xml");
        fixture.migrate(boundaryChangelog);
        seedList();
        try (var c = fixture.connection()) {
            var database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
            try (var liquibase = new Liquibase(boundaryChangelog, new ClassLoaderResourceAccessor(), database)) {
                liquibase.rollback(1, new Contexts(), new LabelExpression());
            }
        }
        assertEquals(0, scalar("SELECT count(*) FROM information_schema.columns WHERE table_name='" + GRANT
                + "' AND column_name='reference_spatial_unit_id'"));
        assertEquals(1, scalar("SELECT count(*) FROM " + GRANT));
        fixture.migrate(boundaryChangelog);
        assertEquals(1, scalar("SELECT count(*) FROM " + GRANT + " WHERE assignment_status IS NULL"));
    }

    private void seedList() throws Exception {
        try (var c = fixture.connection()) { SyntheticCircle.install(c); }
        sql("INSERT INTO " + GRANT + " (id,spatial_unit_id,organizational_unit_id,name,created_at,updated_at) "
                + "VALUES ('" + GRANT_ID + "','b3-circle','kommune_a','Preserved list',now(),now())");
    }

    private static String reference(String spatialUnitId, String status) {
        return "reference_spatial_unit_id='" + spatialUnitId + "', reference_feature_id='REF1', assignment_status='"
                + status + "', assignment_computed_at=now(), assignment_message=''";
    }

    private void sql(String sql) throws SQLException {
        try (var c = fixture.connection(); var s = c.createStatement()) { s.execute(sql); }
    }

    private long scalar(String sql) throws SQLException { return Long.parseLong(text(sql)); }

    private String text(String sql) throws SQLException {
        try (var c = fixture.connection(); var s = c.createStatement(); var result = s.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }
}
