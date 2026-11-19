package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import de.hsbo.kommonitor.datamanagement.spatialaccess.baseline.BaselineRightsProbe;
import org.junit.jupiter.api.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Covers all 68 routes and all 420 original responses, without recording or grants. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Tag("no-grants")
class NoGrantRightsMatrixTest {
    BaselineRightsProbe probe;
    @BeforeAll void start() throws Exception { probe = new BaselineRightsProbe(); probe.start(); }
    @AfterAll void stop() { if (probe != null) probe.close(); }

    @TestFactory Stream<DynamicTest> unchangedWithoutGrants() throws Exception {
        var endpoints = RightsMatrix.endpoints();
        assertEquals(68, endpoints.size());
        assertEquals(40, endpoints.stream().filter(RightsMatrix.Endpoint::feature).count());
        List<DynamicTest> tests = new ArrayList<>();
        for (String flag : List.of("true", "false", "null")) {
            for (String actor : List.of("reader", "unrelated", "groupless")) {
                for (var endpoint : endpoints) {
                    if (endpoint.publicRoute() && !actor.equals("reader")) continue;
                    tests.add(DynamicTest.dynamicTest(flag + " / " + actor + " / " + endpoint, () -> {
                        probe.flags(flag);
                        RightsActor principal = switch (actor) {
                            case "reader" -> RightsActor.groups("kommune_a");
                            case "unrelated" -> RightsActor.groups("untergruppe");
                            default -> RightsActor.groupless();
                        };
                        BaselineRightsProbe.assertBaselineReference(RightsMatrix.reference(flag, actor, endpoint),
                                probe.read(endpoint, endpoint.path(), principal),
                                flag + "-" + actor + "-" + String.format("%02d", endpoint.index()) + ".json", endpoint.key());
                    }));
                }
            }
        }
        assertEquals(420, tests.size());
        return tests.stream();
    }
}
