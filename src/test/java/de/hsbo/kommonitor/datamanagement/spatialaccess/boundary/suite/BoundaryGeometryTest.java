package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@Tag("requires-boundary-calculation")
class BoundaryGeometryTest extends BoundarySuiteSupport {
    @ParameterizedTest(name = "exact latest-version assignment for {0}")
    @ValueSource(strings = {"G1", "G2"})
    void exactLatestSets(String reference) throws Exception {
        var grant = create(reference);
        assigned(grant, reference.equals("G1") ? G1 : G2, "AKTUELL");
        assigned(system.persisted(grant.id()), grant.featureIds(), "AKTUELL");
    }

    @ParameterizedTest(name = "{0}: G1={1}, G2={2}")
    @CsvSource({"INSIDE_G1,true,false", "INSIDE_G2,false,true", "CROSS,true,false",
            "BORDER,true,true", "GAP,false,false", "NORTH,true,false", "MOVED,false,true",
            "REPAIRABLE,true,false", "COLLAPSED,false,false", "EMPTY,false,false",
            "MISSING,false,false", "HISTORICAL_ONLY,true,false"})
    void individualGeometryCases(String id, boolean inG1, boolean inG2) throws Exception {
        // Isolate each case: a failure must not be hidden by other fixture members.
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> ?", id);
        assigned(create("G1"), inG1 ? Set.of(id) : Set.of(), "AKTUELL");
        assigned(create("G2"), inG2 ? Set.of(id) : Set.of(), "AKTUELL");
    }

    @Test void exactScenarioHasTwoInsideAndOneOutside() throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" NOT IN ('INSIDE_G1','INSIDE_G2','NORTH')");
        assigned(create("G1"), Set.of("INSIDE_G1", "NORTH"), "AKTUELL");
    }

    @Test void crossingInG2MatchesSpecDirection() throws Exception {
        // Original CROSS has its inner point in G1. Mirror the fixture's deliberate asymmetry.
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> 'CROSS'");
        sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.09,51.02,7.13,51.04,4326)");
        assigned(create("G1"), Set.of(), "AKTUELL");
        assigned(create("G2"), Set.of("CROSS"), "AKTUELL");
    }

    @Test void concaveSurfacePointDistinguishesCentroid() throws Exception {
        // C-shaped area: centroid is in its notch (G2), PointOnSurface in left bar (G1).
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> 'CROSS'");
        sql("""
            UPDATE b3_boundary_social SET geometry=ST_GeomFromText(
            'POLYGON((7.08 51.02,7.18 51.02,7.18 51.04,7.10 51.04,7.10 51.08,7.18 51.08,7.18 51.10,7.08 51.10,7.08 51.02))',4326)
            """);
        assigned(create("G1"), Set.of("CROSS"), "AKTUELL");
        assigned(create("G2"), Set.of(), "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"G1", "G2"})
    void differentSridPreservesUnambiguousMembership(String reference) throws Exception {
        // Exact-border round trips can move a point across the boundary by floating precision.
        // The CRS scenario uses the same fully interior/outside geometries in both calculations.
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" NOT IN ('INSIDE_G1','INSIDE_G2','GAP','NORTH','MOVED','HISTORICAL_ONLY')");
        sql("DELETE FROM b3_boundary_social_utm WHERE \"ID\" NOT IN ('INSIDE_G1','INSIDE_G2','GAP','NORTH','MOVED','HISTORICAL_ONLY')");
        Set<String> expected = reference.equals("G1") ? Set.of("INSIDE_G1", "NORTH", "HISTORICAL_ONLY") : Set.of("INSIDE_G2", "MOVED");
        assigned(create(reference), expected, "AKTUELL");
        var projected = system.save(null, reference(BoundaryFixture.PROJECTED_TARGET, reference), SyntheticCircle.token("kreis"));
        assertEquals(201, projected.status());
        assigned(projected.grant(), expected, "AKTUELL");
    }

    @ParameterizedTest @ValueSource(strings = {"EMPTY", "MISSING", "COLLAPSED"})
    void unusableReferenceIsAnEmptyError(String kind) throws Exception {
        String geometry = switch (kind) {
            case "EMPTY" -> "ST_GeomFromText('POLYGON EMPTY',4326)";
            case "MISSING" -> "NULL";
            default -> "ST_GeomFromText('POLYGON((7.02 51.09,7.03 51.09,7.04 51.09,7.02 51.09))',4326)";
        };
        // Expression comes from the closed test enum, never external data.
        sql("UPDATE b3_boundary_municipalities SET geometry=" + geometry + " WHERE \"ID\"='G1'");
        assigned(create("G1"), Set.of(), "FEHLER");
    }

    @Test void invalidReferenceIsRepairedAsAnArea() throws Exception {
        sql("DELETE FROM b3_boundary_social WHERE \"ID\" <> 'INSIDE_G1'");
        sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.02,51.01,7.03,51.02,4326)");
        sql("""
            UPDATE b3_boundary_municipalities SET geometry=ST_GeomFromText(
            'POLYGON((7 51,7.1 51.1,7 51.1,7.1 51,7 51))',4326) WHERE "ID"='G1'
            """);
        assigned(create("G1"), Set.of("INSIDE_G1"), "AKTUELL");
    }
}
