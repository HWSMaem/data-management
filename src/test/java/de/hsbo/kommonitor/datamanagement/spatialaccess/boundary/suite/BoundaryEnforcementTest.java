package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite.BoundaryHarness.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("requires-boundary-update")
@Tag("requires-spatial-filters")
class BoundaryEnforcementTest extends BoundarySuiteSupport {
    @ParameterizedTest @EnumSource(ReadPath.class)
    void referenceGrantFiltersActualReadAndExportPaths(ReadPath path) throws Exception {
        var grant = create("G1");
        assigned(grant, G1, "AKTUELL");
        var observed = system.read(path, SyntheticCircle.token("kommune_a"), "MOVED");
        boolean single = path == ReadPath.SINGLE_FEATURE || path == ReadPath.SINGLE_RECORD;
        // Existing feature endpoints return a successful empty collection for excluded IDs.
        // The uniform 404 contract applies to grant management, not these feature endpoints.
        assertEquals(200, observed.status());
        var expected = new java.util.HashSet<>(G1);
        if (path == ReadPath.DATE_FEATURES) expected.remove("HISTORICAL_ONLY");
        assertEquals(single ? java.util.Set.of() : expected, observed.featureIds());
        if (single) {
            var allowed = system.read(path, SyntheticCircle.token("kommune_a"), "INSIDE_G1");
            assertEquals(200, allowed.status());
            assertEquals(java.util.Set.of("INSIDE_G1"), allowed.featureIds());
        }
    }
}
