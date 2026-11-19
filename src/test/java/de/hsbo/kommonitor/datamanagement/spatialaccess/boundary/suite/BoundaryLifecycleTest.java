package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite.BoundaryHarness.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("requires-boundary-update")
class BoundaryLifecycleTest extends BoundarySuiteSupport {
    @ParameterizedTest @EnumSource(WritePath.class)
    void allFiveTargetWritePathsRecompute(WritePath path) throws Exception {
        moveLatestToG1();
        var grant = create("G1");
        assertTrue(grant.featureIds().contains("MOVED"));
        Change change = switch (path) {
            case DELETE_ALL_FEATURES -> Change.DELETE_ALL_TARGETS;
            case DELETE_FEATURE_ID -> Change.DELETE_MOVED;
            case DELETE_RECORD_ID -> Change.DELETE_LATEST_MOVED;
            default -> Change.MOVE_TO_G2;
        };
        system.write(path, change, Fault.NONE);
        var expected = new HashSet<>(G1);
        if (path == WritePath.DELETE_ALL_FEATURES) expected.clear();
        if (path == WritePath.DELETE_RECORD_ID) expected.add("MOVED");
        assigned(system.persisted(grant.id()), expected, "AKTUELL");
    }

    @Test void latestReferenceRevisionRecomputes() throws Exception {
        var grant = create("G1");
        assertFalse(grant.featureIds().contains("INSIDE_G2"));
        system.write(WritePath.UPDATE_FEATURES, Change.EXPAND_G1, Fault.NONE);
        assigned(system.persisted(grant.id()), Set.of("INSIDE_G1", "INSIDE_G2", "CROSS", "BORDER", "GAP",
                "NORTH", "MOVED", "REPAIRABLE", "HISTORICAL_ONLY"), "AKTUELL");
    }

    @ParameterizedTest @EnumSource(WritePath.class)
    void allFiveReferenceWritePathsRecompute(WritePath path) throws Exception {
        var grant = create("G1");
        Change change = switch (path) {
            case DELETE_ALL_FEATURES -> Change.DELETE_ALL_REFERENCES;
            case DELETE_FEATURE_ID -> Change.DELETE_G1;
            case DELETE_RECORD_ID -> Change.DELETE_LATEST_G1;
            default -> Change.EXPAND_G1;
        };
        system.write(path, change, Fault.NONE);
        if (path == WritePath.DELETE_ALL_FEATURES || path == WritePath.DELETE_FEATURE_ID) {
            assigned(system.persisted(grant.id()), Set.of(), "REFERENZ_FEHLT");
        } else if (path == WritePath.DELETE_RECORD_ID) {
            var expected = new HashSet<>(G1);
            expected.remove("NORTH");
            assigned(system.persisted(grant.id()), expected, "AKTUELL");
        } else {
            assigned(system.persisted(grant.id()), Set.of("INSIDE_G1", "INSIDE_G2", "CROSS", "BORDER", "GAP",
                    "NORTH", "MOVED", "REPAIRABLE", "HISTORICAL_ONLY"), "AKTUELL");
        }
    }

    @Test void deletingLatestRevisionRevealsHistoricalVersion() throws Exception {
        var grant = create("G1");
        assertFalse(grant.featureIds().contains("MOVED"));
        system.write(WritePath.DELETE_RECORD_ID, Change.DELETE_LATEST_MOVED, Fault.NONE);
        var expected = new HashSet<>(G1);
        expected.add("MOVED");
        assigned(system.persisted(grant.id()), expected, "AKTUELL");
    }

    @Test void startupRepairsStaleAssignment() throws Exception {
        moveLatestToG1();
        var grant = create("G1");
        assertTrue(grant.featureIds().contains("MOVED"));
        // Simulate feature commit then process death before its afterCompletion calculation.
        sql("""
            UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.14,51.06,7.16,51.08,4326)
            WHERE "ID"='MOVED' AND "validStartDate"='2023-01-01'
            """);
        system.restart();
        assigned(system.persisted(grant.id()), G1, "AKTUELL");
    }

    @ParameterizedTest @EnumSource(value = Fault.class, names = {"AFTER_FIRST_FEATURE_COMMIT", "OGC", "VIEW"})
    void failuresAfterFeatureCommitStillRecompute(Fault fault) throws Exception {
        moveLatestToG1();
        var grant = create("G1");
        // Adapter returns only after the outer request has finished, including its failure path.
        system.write(WritePath.UPDATE_FEATURES, Change.MOVE_TO_G2, fault);
        assigned(system.persisted(grant.id()), G1, "AKTUELL");
        try (var c = database.connection(); var s = c.createStatement(); var r = s.executeQuery("""
                SELECT ST_XMin(geometry) FROM b3_boundary_social WHERE "ID"='MOVED'
                ORDER BY "validStartDate" DESC LIMIT 1
                """)) {
            assertTrue(r.next());
            assertTrue(r.getDouble(1) > 7.1, "Feature commit must survive the outer failure");
        }
    }

    @Test void listGrantsAreNotRecomputed() throws Exception {
        var response = system.save(null, new Input(BoundaryFixture.TARGET, "kommune_a", "fixed list",
                List.of("MOVED", "INSIDE_G1"), null, null), SyntheticCircle.token("kreis"));
        assertEquals(201, response.status());
        var before = system.persisted(response.grant().id());
        system.write(WritePath.UPDATE_FEATURES, Change.MOVE_TO_G2, Fault.NONE);
        assertEquals(before, system.persisted(before.id()));
        listGrant(system.overview(before.id()), Set.of("MOVED", "INSIDE_G1"));
    }

    @Test void emptyReferenceFailsClosedWithoutRollingBackFeatures() throws Exception {
        var grant = create("G1");
        system.write(WritePath.UPDATE_FEATURES, Change.EMPTY_G1, Fault.NONE);
        assigned(system.persisted(grant.id()), Set.of(), "FEHLER");
        var values = system.read(ReadPath.INDICATOR_VALUES, SyntheticCircle.token("kommune_a"), "INSIDE_G1");
        assertEquals(200, values.status());
        assertTrue(values.featureIds().isEmpty());
        try (var c = database.connection(); var s = c.createStatement(); var r = s.executeQuery("""
                SELECT ST_IsEmpty(geometry) FROM b3_boundary_municipalities WHERE "ID"='G1'
                ORDER BY "validStartDate" DESC LIMIT 1
                """)) {
            assertTrue(r.next()); assertTrue(r.getBoolean(1));
        }
    }

    @Test void deletingPureReferenceLevelPreservesDiagnosticPair() throws Exception {
        var grant = create("G1");
        system.deleteReferenceLevel();
        assigned(system.persisted(grant.id()), Set.of(), "REFERENZ_FEHLT");
        assertEquals("G1", system.overview(grant.id()).referenceId());
        try (var c = database.connection(); var s = c.prepareStatement("SELECT count(*) FROM metadataspatialunits WHERE datasetid=?")) {
            s.setString(1, BoundaryFixture.REFERENCE);
            try (var r = s.executeQuery()) { assertTrue(r.next()); assertEquals(0, r.getInt(1)); }
        }
    }

    @Test void deletingAllReferenceVersionsMarksReferenceMissing() throws Exception {
        var grant = create("G1");
        system.write(WritePath.DELETE_FEATURE_ID, Change.DELETE_G1, Fault.NONE);
        assigned(system.persisted(grant.id()), Set.of(), "REFERENZ_FEHLT");
        assertEquals("G1", system.overview(grant.id()).referenceId());
    }

    @Test void failedStatusSaveBlocksOldIdsUntilSuccessfulRetry() throws Exception {
        var grant = create("G1");
        system.fault(Fault.ERROR_STATUS_SAVE); // Also force calculation failure, then status-save failure.
        system.recompute(grant.id());
        assertTrue(system.blocked(grant.id()));
        assertEquals(G1, system.persisted(grant.id()).featureIds(), "Exercise stale nonempty DB state");
        assigned(system.overview(grant.id()), Set.of(), "FEHLER");
        for (ReadPath path : ReadPath.values()) {
            var read = system.read(path, SyntheticCircle.token("kommune_a"), "INSIDE_G1");
            assertTrue(read.featureIds().isEmpty(), path + " must not expose stale grant IDs");
            assertEquals(path == ReadPath.SINGLE_FEATURE || path == ReadPath.SINGLE_RECORD ? 404 : 200, read.status());
        }
        system.retry();
        assertTrue(system.blocked(grant.id()), "A failed retry must not remove the block");
        system.fault(Fault.NONE);
        system.retry();
        assertFalse(system.blocked(grant.id()));
        assigned(system.persisted(grant.id()), G1, "AKTUELL");
        assigned(system.overview(grant.id()), G1, "AKTUELL");
    }

    @Test void unusableSridDuringRecalculationFailsClosed() throws Exception {
        var grant = create("G1");
        sql("ALTER TABLE b3_boundary_social ALTER COLUMN geometry TYPE geometry(Geometry) USING ST_SetSRID(geometry,0)");
        system.recompute(grant.id());
        assigned(system.persisted(grant.id()), Set.of(), "FEHLER");
    }

    @Test void restartDoesNotReleaseReadsBeforeFailClosedSync() throws Exception {
        var grant = create("G1");
        var observed = system.restartWithStorageFailure(grant.id());
        assertFalse(observed.readsReleasedBeforeSync());
        assertTrue(observed.blockedDuringFailure());
        assertTrue(observed.visibleDuringFailure().isEmpty());
        assigned(observed.recovered(), G1, "AKTUELL");
    }
}
