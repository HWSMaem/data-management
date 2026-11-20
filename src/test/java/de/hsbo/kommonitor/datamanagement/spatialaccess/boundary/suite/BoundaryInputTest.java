package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite.BoundaryHarness.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("requires-boundary-calculation")
class BoundaryInputTest extends BoundarySuiteSupport {
    static Stream<Input> malformed() {
        String target = BoundaryFixture.TARGET;
        String ref = BoundaryFixture.REFERENCE;
        return Stream.of(
                new Input(target, "kommune_a", "mixed", List.of("INSIDE_G1"), ref, "G1"),
                new Input(target, "kommune_a", "mixed empty", List.of(), ref, "G1"),
                new Input(target, "kommune_a", "only level", null, ref, null),
                new Input(target, "kommune_a", "only id", null, null, "G1"),
                new Input(target, "kommune_a", "empty level", null, "", "G1"),
                new Input(target, "kommune_a", "empty id", null, ref, ""),
                new Input(target, "kommune_a", "self reference", null, target, "INSIDE_G1"),
                new Input(target, "kommune_a", "unknown level", null, "synthetic-unknown", "G1"),
                new Input(target, "kommune_a", "unknown id", null, ref, "synthetic-unknown"));
    }

    @ParameterizedTest @MethodSource("malformed")
    void invalidCreateSavesNothing(Input input) throws Exception {
        var before = Set.copyOf(snapshot());
        assertEquals(400, system.save(null, input, SyntheticCircle.token("kreis")).status());
        assertEquals(before, Set.copyOf(snapshot()));
    }

    @ParameterizedTest @MethodSource("malformed")
    void invalidUpdateLeavesStoredGrantUnchanged(Input input) throws Exception {
        var existing = create("G1");
        var before = Set.copyOf(snapshot());
        assertEquals(400, system.save(existing.id(), input, SyntheticCircle.token("kreis")).status());
        assertEquals(before, Set.copyOf(snapshot()));
    }

    @Test void unreadableReferenceReturns403WithoutSaving() throws Exception {
        // Keep the actor creator of TARGET but remove all its read paths on REFERENCE.
        sql("DELETE FROM metadataspatialunits_permissions WHERE metadataspatialunits_id=?", BoundaryFixture.REFERENCE);
        sql("UPDATE metadataspatialunits SET owner_organizationalunitid='kommune_b' WHERE datasetid=?", BoundaryFixture.REFERENCE);
        var before = Set.copyOf(snapshot());
        assertEquals(403, system.save(null, reference(BoundaryFixture.TARGET, "G1"), SyntheticCircle.token("kreis")).status());
        assertEquals(before, Set.copyOf(snapshot()));
    }

    @ParameterizedTest @ValueSource(strings = {"TARGET", "REFERENCE"})
    void zeroPhysicalSridIsRejectedBeforePersistence(String level) throws Exception {
        String table = level.equals("TARGET") ? BoundaryFixture.TARGET_TABLE : BoundaryFixture.REFERENCE_TABLE;
        // The integrated adapter's auxiliary indicator view depends on the target geometry type.
        sql("DROP VIEW IF EXISTS \"b3_suite_VIEW\"");
        sql("ALTER TABLE " + table + " ALTER COLUMN geometry TYPE geometry(Geometry) USING ST_SetSRID(geometry,0)");
        var before = Set.copyOf(snapshot());
        assertEquals(400, system.save(null, reference(BoundaryFixture.TARGET, "G1"), SyntheticCircle.token("kreis")).status());
        assertEquals(before, Set.copyOf(snapshot()));
    }

    @Test void modeSwitchReplacesIdsAndRemovesServerFields() throws Exception {
        var grant = create("G1");
        var asList = system.save(grant.id(), new Input(BoundaryFixture.TARGET, "kommune_a", "list",
                List.of("MOVED"), null, null), SyntheticCircle.token("kreis"));
        assertEquals(200, asList.status());
        listGrant(asList.grant(), Set.of("MOVED"));
        listGrant(system.persisted(grant.id()), Set.of("MOVED"));
        var asReference = system.save(grant.id(), reference(BoundaryFixture.TARGET, "G2"), SyntheticCircle.token("kreis"));
        assertEquals(200, asReference.status());
        assigned(asReference.grant(), G2, "AKTUELL");
        assigned(system.persisted(grant.id()), G2, "AKTUELL");
    }

    @Test void emptyListRemainsAnExplicitListMode() throws Exception {
        var response = system.save(null, new Input(BoundaryFixture.TARGET, "kommune_a", "empty list",
                List.of(), null, null), SyntheticCircle.token("kreis"));
        assertEquals(201, response.status());
        listGrant(response.grant(), Set.of());
    }

    @Test void failedErrorStatusSaveCannotClaimSuccessfulPut() throws Exception {
        var grant = create("G1");
        system.fault(Fault.ERROR_STATUS_SAVE);
        var response = system.save(grant.id(), reference(BoundaryFixture.TARGET, "G2"), SyntheticCircle.token("kreis"));
        assertTrue(response.status() >= 500 && response.status() <= 599, "r6 leaves exact 5xx transport open");
        assertTrue(system.blocked(grant.id()));
        assigned(system.overview(grant.id()), Set.of(), "FEHLER");
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void calculationFailureHasSuccessfulCreateOrUpdateWithError(boolean update) throws Exception {
        var id = update ? create("G2").id() : null;
        system.fault(Fault.CALCULATION);
        var response = system.save(id, reference(BoundaryFixture.TARGET, "G1"), SyntheticCircle.token("kreis"));
        assertEquals(update ? 200 : 201, response.status());
        assigned(response.grant(), Set.of(), "FEHLER");
        assigned(system.persisted(response.grant().id()), Set.of(), "FEHLER");
    }
}
