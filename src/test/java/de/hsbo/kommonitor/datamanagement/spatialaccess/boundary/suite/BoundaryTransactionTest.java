package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite.BoundaryHarness.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("requires-boundary-update")
class BoundaryTransactionTest extends BoundarySuiteSupport {
    static Stream<Arguments> orders() {
        return Stream.of(Race.values()).flatMap(race -> Stream.of(Arguments.of(race, 0), Arguments.of(race, 1)));
    }

    @ParameterizedTest(name = "{0}, first contender {1}") @MethodSource("orders") @Timeout(30)
    void deterministicInterleavingsEndAtLatestFeatureState(Race race, int first) throws Exception {
        var result = system.race(race, first);
        assertTrue(result.bothCompleted(), "Both requests must finish without a lock cycle");
        assertTrue(result.newestMovedInG2(), "Race must actually commit the newer feature geometry");
        assigned(result.grant(), G1, "AKTUELL");
        assertFalse(result.events().isEmpty(), "No vacuous ordering proof");
        Map<String, List<String>> operations = new LinkedHashMap<>();
        for (Event event : result.events()) {
            assertNotNull(event.transaction());
            assertFalse(event.transaction().isBlank());
            operations.computeIfAbsent(event.transaction(), key -> new ArrayList<>()).add(event.operation());
        }
        assertTrue(operations.size() >= 2, "Use independent competing transactions");
        boolean sawReadAndSaveTogether = false;
        for (var transaction : operations.values()) {
            assertEquals("LOCK_G7", transaction.get(0), "G7 precedes grant/feature reads, row locks and writes");
            if (transaction.contains("SAVE")) {
                assertTrue(transaction.contains("READ_FEATURES"), "Save and assignment read use one JPA transaction");
                assertTrue(transaction.indexOf("READ_FEATURES") < transaction.indexOf("SAVE"));
                sawReadAndSaveTogether = true;
            }
        }
        assertTrue(sawReadAndSaveTogether);
    }

    @ParameterizedTest(name = "outer rollback={0}") @ValueSource(booleans = {false, true}) @Timeout(30)
    void g7LivesUntilOuterCommitOrRollback(boolean rollback) throws Exception {
        var observed = system.lockLifetime(rollback);
        assertTrue(observed.blockedAfterCallback(), "JDBC callback completion must not release G7");
        assertTrue(observed.blockedAfterFlush(), "JPA flush must not release G7");
        assertTrue(observed.acquiredAfterFinish(), "Outer completion releases G7 for the waiting connection");
        assertNotNull(observed.lockTransaction());
        assertFalse(observed.lockTransaction().isBlank());
        assertEquals(observed.lockTransaction(), observed.featureReadTransaction());
        assertEquals(observed.lockTransaction(), observed.grantSaveTransaction());
    }
}
