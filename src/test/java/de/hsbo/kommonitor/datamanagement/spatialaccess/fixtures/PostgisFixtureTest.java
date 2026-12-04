package de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures;

import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.sql.Connection;
import java.time.Duration;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgisFixtureTest {
    private PostgisFixture fixture;

    @BeforeAll void start() {
        fixture = new PostgisFixture();
        fixture.start();
        assertTrue(fixture.startupDuration().compareTo(Duration.ofMinutes(2)) < 0,
                "PostGIS startup must take less than two minutes");
        System.out.println("B3_POSTGIS_STARTUP_MS=" + fixture.startupDuration().toMillis());
        System.out.println("B3_POSTGIS_IMAGE=" + PostgisFixture.IMAGE);
    }

    @AfterAll void stop() { if (fixture != null) fixture.close(); }

    @BeforeEach void resetIsolatedSchema() throws Exception {
        try (Connection c = fixture.connection(); var s = c.createStatement()) {
            s.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public; CREATE EXTENSION postgis");
        }
    }

    @Test void emptyDatabaseMigratesAndSecondUpdatePreservesSeededData() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (Connection c = fixture.connection()) {
            assertTrue(scalar(c, "SELECT count(*) FROM databasechangelog") > 0);
            SyntheticCircle.install(c);
            long changesets = scalar(c, "SELECT count(*) FROM databasechangelog");
            fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
            assertEquals(changesets, scalar(c, "SELECT count(*) FROM databasechangelog"));
            assertEquals(5, scalar(c, "SELECT count(*) FROM b3_circle_features"));
            assertEquals(5, scalar(c, "SELECT count(*) FROM organizationalunits"));
            assertEquals(3, scalar(c, "SELECT count(*) FROM metadatageoresources"));
        }
    }

    @Test void populatedV6DatabaseUpgradesWithoutLosingFeaturesOrRights() throws Exception {
        fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
        fixture.migrate("db/changelog/kommonitor-changelog-6.0.0.xml");
        try (Connection c = fixture.connection(); var s = c.createStatement()) {
            s.execute("""
                INSERT INTO organizationalunits (organizationalunitid,name,contact,keycloakid,ismandant)
                VALUES ('legacy-owner','legacy-owner','synthetic','00000000-0000-0000-0000-000000000099',true);
                INSERT INTO metadataspatialunits (datasetid,datasetname,dbtablename,isoutlinelayer,sridepsg,
                ispublic,owner_organizationalunitid,mandant_organizationalunitid) VALUES
                ('legacy-circle','legacy-circle','legacy_features',false,4326,null,'legacy-owner','legacy-owner'),
                ('legacy-parts','legacy-parts','legacy_parts',false,4326,false,'legacy-owner','legacy-owner');
                INSERT INTO spatialunithierarchies (id,name,mandant_organizationalunitid)
                VALUES ('legacy-levels','Synthetic hierarchy','legacy-owner');
                INSERT INTO spatialunithierarchy_memberships
                (id,hierarchy_id,spatialunit_datasetid,hierarchylevel,nextlower_spatialunit_datasetid,nextupper_spatialunit_datasetid)
                VALUES ('member-1','legacy-levels','legacy-circle',1,'legacy-parts',null),
                       ('member-2','legacy-levels','legacy-parts',2,null,'legacy-circle');
                INSERT INTO permissions (permissionid,organizationalunit,permissionlevel,permissiontype)
                VALUES ('legacy-read','legacy-owner',2,'resources');
                INSERT INTO metadataspatialunits_permissions VALUES ('legacy-circle','legacy-read');
                CREATE TABLE legacy_features (fid bigserial PRIMARY KEY, "ID" text, geometry geometry(Point,4326));
                INSERT INTO legacy_features ("ID", geometry) VALUES ('legacy-feature',ST_SetSRID(ST_Point(7,51),4326));
                """
            );
        }
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (Connection c = fixture.connection()) {
            assertEquals(1, scalar(c, "SELECT count(*) FROM legacy_features WHERE \"ID\"='legacy-feature' AND ST_SRID(geometry)=4326"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataspatialunits_permissions WHERE permission_id='legacy-read'"));
            assertEquals(2, scalar(c, "SELECT count(*) FROM metadataspatialunits WHERE mandant_organizationalunitid='legacy-owner'"));
            assertEquals(2, scalar(c, "SELECT count(*) FROM spatialunithierarchy_memberships"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataspatialunits WHERE datasetid='legacy-circle' AND ispublic IS NULL"));
            assertEquals(0, scalar(c, "SELECT count(*) FROM information_schema.columns WHERE table_name='metadataspatialunits' AND column_name='nextlowerhierarchylevel'"));
        }
    }

    @Test void circleSeparatesTemporalBoundaryAndMetadataJoinRights() throws Exception {
        fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
        try (Connection c = fixture.connection()) {
            SyntheticCircle.install(c);
            assertEquals(4, scalar(c, "SELECT count(DISTINCT \"ID\") FROM b3_circle_features"));
            assertEquals(2, scalar(c, "SELECT count(*) FROM b3_circle_features WHERE \"ID\"='SR4'"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM b3_circle_features WHERE \"ID\"='SR4' AND \"validEndDate\" IS NULL"));
            assertEquals(5, scalar(c, "SELECT count(*) FROM b3_circle_features WHERE ST_IsValid(geometry) AND ST_SRID(geometry)=4326"));
            assertEquals(2, scalar(c, "SELECT count(*) FROM b3_circle_features s, b3_geo_a g WHERE g.\"ID\"='border-sr1-sr2' AND ST_Covers(s.geometry,g.geometry)"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM b3_circle_features s, b3_geo_a g WHERE g.\"ID\"='sr4-old-only' AND s.\"ID\"='SR4' AND ST_Covers(s.geometry,g.geometry)"));
            assertEquals(100, scalar(c, "SELECT sum(\"DATE_2021-01-01\") FROM \"b3_population_VALUES\""));
            assertEquals(110, scalar(c, "SELECT sum(\"DATE_2024-01-01\") FROM \"b3_population_VALUES\""));
            assertEquals(2, scalar(c, "SELECT count(*) FROM regionalreferencevaluetype r WHERE r.regionalsum=(SELECT sum(CASE r.referencedate WHEN '2021-01-01' THEN \"DATE_2021-01-01\" ELSE \"DATE_2024-01-01\" END) FROM \"b3_population_VALUES\")"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataindicators_permissions m JOIN permissions p ON p.permissionid=m.permission_id WHERE m.metadataindicators_id='b3-different-rights' AND p.organizationalunit='kommune_a'"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM indicatorspatialunits_permissions m JOIN permissions p ON p.permissionid=m.permission_id WHERE m.indicatorspatialunit_id='b3-join-rights' AND p.organizationalunit='kommune_b'"));
            assertEquals(1, scalar(c, "SELECT count(*) FROM metadataindicators i JOIN indicatorspatialunits j ON j.indicatormetadataid=i.datasetid WHERE i.datasetid='b3-public-metadata' AND i.ispublic AND NOT j.ispublic"));
            assertEquals(2, SyntheticCircle.PLANNED_GEORESOURCE_FEATURES.size());
            assertFalse(SyntheticCircle.PLANNED_GEORESOURCE_FEATURES.containsKey(SyntheticCircle.UNLINKED_GEORESOURCE));
        }
    }

    @Test void syntheticJwtClaimsUseTheRealGroupParserIncludingHierarchy() {
        var parser = new JwtTokenParser();
        for (String group : SyntheticCircle.GROUPS) {
            var memberships = parser.getGroupMemberships(SyntheticCircle.token(group));
            assertEquals(1, memberships.size());
            var member = memberships.iterator().next();
            assertEquals(group, member.getName());
            if (group.equals("untergruppe")) assertEquals("kreis", member.getParentGroup().getName());
        }
        assertEquals(Set.of("/kommune_a", "/kommune_b"), parser.getGroupsClaim(SyntheticCircle.token("kommune_a", "kommune_b")));
        assertTrue(parser.getGroupsClaim(SyntheticCircle.token()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> SyntheticCircle.token("unknown"));
    }

    private static long scalar(Connection connection, String sql) throws Exception {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }
}
