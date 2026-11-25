package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary;

import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacySridRepairMigrationTest {
    private static final String REPAIR_CHANGELOG = "db/changelog/kommonitor-changelog-b3-legacy-srid.xml";

    @Test void rootUpgradeRepairsOnlyPlausibleLegacyRowsAndRecordsOutcomesOnce() throws Exception {
        try (var fixture = new PostgisFixture()) {
            fixture.start();
            fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
            fixture.migrate("db/changelog/kommonitor-changelog-6.0.0.xml");
            sql(fixture, """
                INSERT INTO metadataspatialunits(datasetid,dbtablename,isoutlinelayer,sridepsg) VALUES
                    ('degrees','Legacy.Degrees',false,4326),
                    ('bad-degrees','bad_degrees',false,4326),
                    ('mixed','mixed_srids',false,4326),
                    ('unknown','unknown_srid',false,999999),
                    ('projected','projected',false,25832),
                    ('bad-projected','bad_projected',false,25832),
                    ('no-candidates','no_candidates',false,999999),
                    ('missing','missing_table',false,4326),
                    ('no-geometry','no_geometry',false,4326);
                INSERT INTO metadatageoresources(datasetid,dbtablename,isaoi,isloi,ispoi,sridepsg)
                    VALUES ('geo','geo',false,false,true,4326);

                CREATE TABLE "Legacy.Degrees"(id integer PRIMARY KEY, geometry geometry(Point));
                INSERT INTO "Legacy.Degrees" VALUES
                    (1,ST_Point(7,51)), (2,ST_Point(-180,-90)),
                    (3,ST_SetSRID(ST_Point(6,50),4326)), (4,NULL);
                CREATE VIEW legacy_degree_view AS SELECT geometry FROM "Legacy.Degrees";
                CREATE TABLE bad_degrees(geometry geometry);
                INSERT INTO bad_degrees VALUES
                    (ST_Point(7,51)), (ST_GeomFromText('LINESTRING(7 51,181 51)')), (ST_Point(7,91));
                CREATE TABLE mixed_srids(geometry geometry);
                INSERT INTO mixed_srids VALUES (ST_Point(7,51)), (ST_SetSRID(ST_Point(7,51),4258));
                CREATE TABLE unknown_srid(geometry geometry);
                INSERT INTO unknown_srid VALUES (ST_Point(7,51));
                CREATE TABLE projected(geometry geometry);
                INSERT INTO projected VALUES (ST_Point(361000,5702000));
                CREATE TABLE bad_projected(geometry geometry);
                INSERT INTO bad_projected VALUES (ST_Point(361000,5702000)), (ST_Point('Infinity',5702000));
                CREATE TABLE no_candidates(geometry geometry);
                INSERT INTO no_candidates VALUES (ST_SetSRID(ST_Point(7,51),4326)), (NULL);
                CREATE TABLE no_geometry(id integer);
                CREATE TABLE geo(geometry geometry);
                INSERT INTO geo VALUES (ST_Point(7,51));
                """);

            fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
            assertEquals(3, count(fixture, "SELECT count(*) FROM legacy_degree_view WHERE ST_SRID(geometry)=4326"));
            assertEquals(1, count(fixture, "SELECT count(*) FROM legacy_degree_view WHERE geometry IS NULL"));
            assertEquals(1, count(fixture, """
                SELECT count(*) FROM "Legacy.Degrees" WHERE id=1 AND ST_X(geometry)=7 AND ST_Y(geometry)=51
                """));
            assertEquals(1, count(fixture, """
                SELECT count(*) FROM pg_attribute
                WHERE attrelid='public."Legacy.Degrees"'::regclass AND attname='geometry'
                  AND format_type(atttypid,atttypmod)='geometry(Point)'
                """));
            assertEquals(1, count(fixture, "SELECT count(*) FROM projected WHERE ST_SRID(geometry)=25832"
                    + " AND ST_X(geometry)=361000 AND ST_Y(geometry)=5702000"));
            assertEquals(1, count(fixture, "SELECT count(*) FROM geo WHERE ST_SRID(geometry)=4326"));
            assertSkippedRowsAreUnchanged(fixture);

            var expected = List.of(
                    new Audit("SPATIAL_UNIT", "bad-degrees", "bad_degrees", 4326, "UEBERSPRUNGEN_KOORDINATEN", 0),
                    new Audit("SPATIAL_UNIT", "bad-projected", "bad_projected", 25832, "UEBERSPRUNGEN_KOORDINATEN", 0),
                    new Audit("SPATIAL_UNIT", "degrees", "Legacy.Degrees", 4326, "BEREINIGT", 2),
                    new Audit("GEORESOURCE", "geo", "geo", 4326, "BEREINIGT", 1),
                    new Audit("SPATIAL_UNIT", "missing", "missing_table", 4326, "UEBERSPRUNGEN_TABELLE", 0),
                    new Audit("SPATIAL_UNIT", "mixed", "mixed_srids", 4326, "UEBERSPRUNGEN_GEMISCHT", 0),
                    new Audit("SPATIAL_UNIT", "no-geometry", "no_geometry", 4326, "UEBERSPRUNGEN_TABELLE", 0),
                    new Audit("SPATIAL_UNIT", "projected", "projected", 25832, "BEREINIGT", 1),
                    new Audit("SPATIAL_UNIT", "unknown", "unknown_srid", 999999, "UEBERSPRUNGEN_UNBEKANNT", 0));
            assertEquals(expected, audit(fixture));

            // Replay the SQL itself, bypassing Liquibase's executed change history.
            var before = auditSnapshot(fixture);
            sql(fixture, repairSql());
            assertEquals(before, auditSnapshot(fixture));
            assertEquals(3, count(fixture, "SELECT count(*) FROM legacy_degree_view WHERE ST_SRID(geometry)=4326"));
            assertSkippedRowsAreUnchanged(fixture);
        }
    }

    private static void assertSkippedRowsAreUnchanged(PostgisFixture fixture) throws SQLException {
        assertEquals(3, count(fixture, "SELECT count(*) FROM bad_degrees WHERE ST_SRID(geometry)=0"));
        assertEquals(2, count(fixture, "SELECT count(*) FROM bad_projected WHERE ST_SRID(geometry)=0"));
        assertEquals(1, count(fixture, "SELECT count(*) FROM mixed_srids WHERE ST_SRID(geometry)=0"));
        assertEquals(1, count(fixture, "SELECT count(*) FROM mixed_srids WHERE ST_SRID(geometry)=4258"));
        assertEquals(1, count(fixture, "SELECT count(*) FROM unknown_srid WHERE ST_SRID(geometry)=0"));
    }

    private static String repairSql() throws Exception {
        try (var input = LegacySridRepairMigrationTest.class.getClassLoader().getResourceAsStream(REPAIR_CHANGELOG)) {
            assertNotNull(input);
            var xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input);
            return xml.getElementsByTagName("sql").item(0).getTextContent();
        }
    }

    private static List<Audit> audit(PostgisFixture fixture) throws SQLException {
        var rows = new ArrayList<Audit>();
        try (var connection = fixture.connection(); var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT * FROM b3_legacy_srid_repair ORDER BY dataset_id")) {
            while (result.next()) {
                assertNotNull(result.getObject("recorded_at"));
                rows.add(new Audit(result.getString("dataset_type"), result.getString("dataset_id"),
                        result.getString("table_name"), result.getInt("target_srid"), result.getString("status"),
                        result.getLong("row_count")));
            }
        }
        return rows;
    }

    private static String auditSnapshot(PostgisFixture fixture) throws SQLException {
        try (var connection = fixture.connection(); var statement = connection.createStatement();
             var result = statement.executeQuery("""
                 SELECT jsonb_agg(to_jsonb(repair) ORDER BY dataset_id)::text FROM b3_legacy_srid_repair repair
                 """)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private static void sql(PostgisFixture fixture, String sql) throws SQLException {
        try (var connection = fixture.connection(); var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static long count(PostgisFixture fixture, String sql) throws SQLException {
        try (var connection = fixture.connection(); var statement = connection.createStatement();
             var result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }

    private record Audit(String datasetType, String datasetId, String tableName, int targetSrid, String status,
                         long rowCount) { }
}
