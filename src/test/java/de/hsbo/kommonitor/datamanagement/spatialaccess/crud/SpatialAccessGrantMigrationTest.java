package de.hsbo.kommonitor.datamanagement.spatialaccess.crud;

import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.*;
import java.sql.Connection;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpatialAccessGrantMigrationTest {
    private PostgisFixture fixture;
    @BeforeAll void start() { fixture = new PostgisFixture(); fixture.start(); }
    @AfterAll void stop() { if (fixture != null) fixture.close(); }
    @BeforeEach void reset() throws Exception {
        try (var c = fixture.connection(); var s = c.createStatement()) {
            s.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public; CREATE EXTENSION postgis");
        }
    }

    @Test void emptyMigrationIsRepeatableAndUsesTheRealBestandIdTypes() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (var c = fixture.connection()) {
            SyntheticCircle.install(c);
            long changes = scalar(c, "SELECT count(*) FROM databasechangelog");
            fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
            assertEquals(changes, scalar(c, "SELECT count(*) FROM databasechangelog"));
            assertEquals(0, scalar(c, "SELECT count(*) FROM b3_spatial_access_grant"));
            assertEquals(5, scalar(c, "SELECT count(*) FROM b3_circle_features"));
            assertEquals(4, scalar(c, "SELECT count(*) FROM information_schema.tables WHERE table_name IN ('b3_spatial_access_grant','b3_spatial_access_grant_feature','b3_georesource_spatial_binding','b3_spatial_access_grant_georesource')"));
            assertEquals(4, scalar(c, "SELECT count(*) FROM information_schema.columns WHERE table_name IN ('b3_spatial_access_grant','b3_georesource_spatial_binding') AND column_name IN ('spatial_unit_id','organizational_unit_id','georesource_id') AND data_type='character varying' AND character_maximum_length=255"));
        }
    }

    @Test void populatedLegacyMigrationPreservesFeaturesRightsAndNullPublicValues() throws Exception {
        fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
        try (var c = fixture.connection(); var s = c.createStatement()) {
            s.execute("""
                INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid) VALUES ('legacy','legacy','synthetic',true,'00000000-0000-0000-0000-000000000077');
                INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,owner_organizationalunitid)
                VALUES ('old','old','old_features',false,null,4326,'legacy');
                INSERT INTO permissions(permissionid,organizationalunit,permissionlevel,permissiontype) VALUES ('old-read','legacy',2,'resources');
                INSERT INTO metadataspatialunits_permissions VALUES ('old','old-read');
                CREATE TABLE old_features("ID" text, geometry geometry(Point,4326));
                INSERT INTO old_features VALUES ('old-id',ST_SetSRID(ST_Point(7,51),4326));
                """);
        }
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (var c = fixture.connection()) {
            assertEquals(1, scalar(c, "SELECT count(*) FROM old_features WHERE \"ID\"='old-id' AND ST_SRID(geometry)=4326"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataspatialunits WHERE datasetid='old' AND ispublic IS NULL"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataspatialunits_permissions WHERE permission_id='old-read'"));
            assertEquals(0, scalar(c, "SELECT count(*) FROM b3_spatial_access_grant"));
        }
    }

    @Test void databaseAloneRejectsConcurrentSecondBindingAndRollsBackTheEntireLoser() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (var c = fixture.connection(); var s = c.createStatement()) {
            SyntheticCircle.install(c);
            s.execute("INSERT INTO metadataspatialunits(datasetid,datasetname,isoutlinelayer,ispublic,sridepsg) VALUES ('other','other',false,false,4326)");
        }
        var pool = Executors.newSingleThreadExecutor();
        var started = new CountDownLatch(1);
        try (var winner = fixture.connection()) {
            winner.setAutoCommit(false);
            try (var s = winner.createStatement()) {
                s.execute("INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle')");
            }
            Future<String> loser = pool.submit(() -> {
                try (var c = fixture.connection(); var s = c.createStatement()) {
                    c.setAutoCommit(false);
                    s.execute("INSERT INTO b3_spatial_access_grant VALUES ('00000000-0000-0000-0000-0000000000aa','other','kommune_a','loser',now(),now())");
                    started.countDown();
                    try {
                        s.execute("INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','other')");
                        c.commit(); return "unexpected-success";
                    } catch (java.sql.SQLException e) { c.rollback(); return e.getSQLState(); }
                }
            });
            assertTrue(started.await(5, TimeUnit.SECONDS));
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean blocked = false;
            while (System.nanoTime() < until) {
                try (var observation = fixture.connection()) {
                    if (scalar(observation, "SELECT count(*) FROM pg_locks WHERE locktype='transactionid' AND NOT granted") > 0) {
                        blocked = true; break;
                    }
                }
                Thread.sleep(20);
            }
            assertTrue(blocked, "The conflicting INSERT must wait on the actual database uniqueness lock");
            assertFalse(loser.isDone());
            winner.commit();
            assertEquals("23505", loser.get(10, TimeUnit.SECONDS));
            assertEquals(0, scalar(winner, "SELECT count(*) FROM b3_spatial_access_grant"));
            assertEquals(1, scalar(winner, "SELECT count(*) FROM b3_georesource_spatial_binding"));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS)); }
    }

    private static long scalar(Connection c, String sql) throws Exception {
        try (var s = c.createStatement(); var r = s.executeQuery(sql)) { assertTrue(r.next()); return r.getLong(1); }
    }
}
