package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures;

import org.geotools.api.data.DataStoreFinder;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.referencing.CRS;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.locationtech.jts.geom.Geometry;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;

import java.net.URI;
import java.sql.Connection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Validates the data prerequisites, not a replacement for the assignment service tests. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BoundaryFixtureTest {
    private PostgisFixture database;

    @BeforeAll void install() throws Exception {
        database = new PostgisFixture();
        database.start();
        database.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (var c = database.connection()) { BoundaryFixture.install(c); }
    }

    @AfterAll void stop() { if (database != null) database.close(); }

    @Test void metadataAndPhysicalSridAgreeAndFixtureTablesHaveSpatialIndexes() throws Exception {
        try (var c = database.connection()) {
            assertEquals(4, number(c, """
                SELECT count(*) FROM metadataspatialunits m JOIN geometry_columns g
                  ON g.f_table_name=m.dbtablename AND g.f_table_schema='public'
                WHERE m.datasetid IN ('b3-municipalities','b3-social-areas','b3-social-areas-utm','b3-gelsenkirchen')
                  AND g.f_geometry_column='geometry' AND g.srid=m.sridepsg
                """));
            assertEquals(4, number(c, """
                SELECT count(*) FROM pg_indexes WHERE schemaname='public'
                AND tablename IN ('b3_boundary_municipalities','b3_boundary_social',
                                  'b3_boundary_social_utm','b3_boundary_gelsenkirchen')
                AND indexdef LIKE '%USING gist (geometry)%'
                """));
            // The test fixture creates this table directly with SQL and does not promise an index.
            assertEquals(0, number(c, "SELECT count(*) FROM pg_indexes WHERE tablename='b3_circle_features' AND indexdef LIKE '%USING gist%'") );
        }
    }

    @Test void sharedBoundaryCrossingAndGapHaveDistinctTopologies() throws Exception {
        try (var c = database.connection()) {
            assertEquals(Set.of("G1"), coveringReferences(c, "INSIDE_G1"));
            assertEquals(Set.of("G2"), coveringReferences(c, "INSIDE_G2"));
            assertEquals(Set.of("G1"), coveringReferences(c, "CROSS"));
            assertEquals(Set.of("G1", "G2"), coveringReferences(c, "BORDER"));
            assertEquals(Set.of(), coveringReferences(c, "GAP"));
            assertEquals(2, number(c, """
                SELECT count(*) FROM b3_boundary_municipalities r, b3_boundary_social t
                WHERE r."validEndDate" IS NULL AND t."ID"='CROSS' AND t."validEndDate" IS NULL
                AND ST_Intersects(r.geometry,t.geometry) AND NOT ST_Covers(r.geometry,t.geometry)
                """));
            assertEquals(0, number(c, """
                SELECT count(*) FROM b3_boundary_municipalities r, b3_boundary_social t
                WHERE r."validEndDate" IS NULL AND t."ID"='GAP' AND t."validEndDate" IS NULL
                AND ST_Intersects(r.geometry,t.geometry)
                """));
        }
    }

    @Test void revisionsIncludeMovedTargetChangedReferenceAndHistoricalOnlyId() throws Exception {
        try (var c = database.connection()) {
            assertEquals(4, number(c, "SELECT count(*) FROM b3_boundary_municipalities"));
            assertEquals(11, number(c, "SELECT count(*) FROM (SELECT \"ID\" FROM b3_boundary_social GROUP BY \"ID\" HAVING count(*)=2) s"));
            assertEquals(23, number(c, "SELECT count(*) FROM b3_boundary_social"));
            assertEquals(Set.of("G2"), coveringReferences(c, "MOVED"));
            assertEquals(1, number(c, """
                SELECT count(*) FROM b3_boundary_social t, b3_boundary_municipalities r
                WHERE t."ID"='MOVED' AND t."validStartDate"='2020-01-01'
                AND r."ID"='G1' AND r."validEndDate" IS NULL AND ST_Covers(r.geometry,t.geometry)
                """));
            assertEquals(Set.of("G1"), coveringReferences(c, "NORTH"));
            assertEquals(0, number(c, """
                SELECT count(*) FROM b3_boundary_social t, b3_boundary_municipalities r
                WHERE t."ID"='NORTH' AND t."validEndDate" IS NULL
                AND r."ID"='G1' AND r."validStartDate"='2020-01-01' AND ST_Intersects(r.geometry,t.geometry)
                """));
            assertEquals(1, number(c, "SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='HISTORICAL_ONLY' AND \"validEndDate\" IS NOT NULL"));
            assertEquals(Set.of("G1"), coveringReferences(c, "HISTORICAL_ONLY"));
        }
    }

    @Test void emptyMissingRepairableAndCollapsedGeometriesAreRealBoundaryCases() throws Exception {
        try (var c = database.connection()) {
            assertEquals(2, number(c, "SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='MISSING' AND geometry IS NULL"));
            assertEquals(2, number(c, "SELECT count(*) FROM b3_boundary_social WHERE \"ID\"='EMPTY' AND ST_IsEmpty(geometry)"));
            assertEquals(2, number(c, """
                SELECT count(*) FROM b3_boundary_social WHERE "ID"='REPAIRABLE'
                AND NOT ST_IsValid(geometry) AND ST_IsValid(ST_MakeValid(geometry))
                AND ST_Area(ST_CollectionExtract(ST_MakeValid(geometry),3)) > 0
                """));
            assertEquals(2, number(c, """
                SELECT count(*) FROM b3_boundary_social WHERE "ID"='COLLAPSED'
                AND NOT ST_IsValid(geometry) AND ST_Dimension(ST_MakeValid(geometry))=1
                AND ST_IsEmpty(ST_CollectionExtract(ST_MakeValid(geometry),3))
                """));
        }
    }

    @Test void projectedTargetContainsBothRevisionsWithEquivalentCoordinates() throws Exception {
        try (var c = database.connection()) {
            assertEquals(23, number(c, "SELECT count(*) FROM b3_boundary_social_utm"));
            assertEquals(21, number(c, "SELECT count(*) FROM b3_boundary_social_utm WHERE ST_SRID(geometry)=25832"));
            assertEquals(15, number(c, """
                SELECT count(*) FROM b3_boundary_social s JOIN b3_boundary_social_utm u
                USING ("ID","validStartDate") WHERE NOT ST_IsEmpty(s.geometry) AND ST_IsValid(s.geometry)
                AND ST_HausdorffDistance(s.geometry,ST_Transform(u.geometry,4326)) < 0.00000001
                """));
            assertEquals(1, number(c, """
                SELECT count(*) FROM b3_boundary_social_utm t, b3_boundary_municipalities r
                WHERE t."ID"='INSIDE_G1' AND t."validEndDate" IS NULL
                AND r."ID"='G1' AND r."validEndDate" IS NULL
                AND ST_Covers(r.geometry,ST_PointOnSurface(ST_Transform(t.geometry,4326)))
                """));
        }
    }

    @Test void bothOriginalGelsenkirchenResourcesAreLoadedWithoutLosingTheirCrs() throws Exception {
        try (var c = database.connection()) {
            assertEquals(36, number(c, "SELECT count(*) FROM b3_boundary_gelsenkirchen WHERE ST_SRID(geometry)=3044"));
            assertEquals(17, number(c, "SELECT count(*) FROM (SELECT \"ID\" FROM b3_boundary_gelsenkirchen GROUP BY \"ID\" HAVING count(*)=2) s"));
            assertEquals(1, number(c, "SELECT count(*) FROM b3_boundary_gelsenkirchen WHERE \"ID\"='ST22' AND \"validEndDate\"='2022-12-31'"));
            assertEquals(1, number(c, "SELECT count(*) FROM b3_boundary_gelsenkirchen WHERE \"ID\"='source-spatial-unit-666' AND \"NAME\"='source-spatial-unit-666' AND \"validStartDate\"='2023-01-01'"));
            assertEquals(18, number(c, "SELECT count(*) FROM b3_boundary_gelsenkirchen WHERE \"validStartDate\"='2023-01-01' AND \"validEndDate\" IS NULL"));
            assertTrue(number(c, """
                SELECT count(*) FROM b3_boundary_gelsenkirchen a JOIN b3_boundary_gelsenkirchen b USING ("ID")
                WHERE a."validStartDate"='2020-01-01' AND b."validStartDate"='2023-01-01'
                AND NOT ST_Equals(a.geometry,b.geometry)
                """) > 0, "Updated source must actually differ");
        }
    }

    @Test void geotoolsSchemaRetainsGeometryDescriptorSridAndCreatesSpatialIndex() throws Exception {
        // Same createSchema entry point and default PostGIS parameters as the production writer,
        // with an isolated connection instead of DatabaseHelperUtil's application environment.
        try (var c = database.connection()) {
            var uri = URI.create(c.getMetaData().getURL().substring("jdbc:".length()));
            var store = DataStoreFinder.getDataStore(Map.of("dbtype", "postgis", "host", uri.getHost(),
                    "port", uri.getPort(), "database", "b3_fixture", "schema", "public",
                    "user", "b3_fixture", "passwd", "synthetic-test-only"));
            assertNotNull(store);
            try {
                var builder = new SimpleFeatureTypeBuilder();
                builder.setName("b3_boundary_geotools_probe");
                builder.setCRS(CRS.decode("EPSG:25832", true));
                builder.add("shape", Geometry.class);
                builder.setDefaultGeometry("shape");
                store.createSchema(builder.buildFeatureType());
                assertEquals("shape", store.getSchema("b3_boundary_geotools_probe").getGeometryDescriptor().getLocalName());
                assertEquals(1, number(c, "SELECT count(*) FROM geometry_columns WHERE f_table_name='b3_boundary_geotools_probe' AND f_geometry_column='shape' AND srid=25832"));
                assertEquals(1, number(c, "SELECT count(*) FROM pg_indexes WHERE tablename='b3_boundary_geotools_probe' AND indexdef LIKE '%USING gist (shape)%'"));
            } finally { store.dispose(); }
        }
    }

    private Set<String> coveringReferences(Connection c, String id) throws Exception {
        // Only well-formed test polygons reach this diagnostic. Expected sets above are manual.
        try (var s = c.prepareStatement("""
            SELECT r."ID" FROM b3_boundary_municipalities r, b3_boundary_social t
            WHERE r."validEndDate" IS NULL AND t."ID"=?
              AND t."validStartDate"=(SELECT max("validStartDate") FROM b3_boundary_social WHERE "ID"=?)
              AND ST_Covers(r.geometry,ST_PointOnSurface(t.geometry))
            """)) {
            s.setString(1, id); s.setString(2, id);
            try (var result = s.executeQuery()) {
                Set<String> ids = new HashSet<>();
                while (result.next()) ids.add(result.getString(1));
                return ids;
            }
        }
    }

    private long number(Connection c, String sql) throws Exception {
        try (var s = c.createStatement(); var result = s.executeQuery(sql)) {
            assertTrue(result.next()); return result.getLong(1);
        }
    }
}
