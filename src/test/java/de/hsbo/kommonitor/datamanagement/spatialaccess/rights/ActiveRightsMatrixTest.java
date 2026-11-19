package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.rights.RightsOracle.*;
import static org.junit.jupiter.api.Assertions.*;

/** Spatial grant resolution, including every supplement with no new feature-filter mandate. */
@Tag("requires-spatial-filters")
class ActiveRightsMatrixTest extends RightsSuiteSupport {
    record Scenario(String name, RightsActor actor, Set<String> areas, Set<String> geo, boolean restrictedMetadata) {
        @Override public String toString() { return name; }
    }
    static List<Scenario> scenarios() {
        return List.of(
                new Scenario("kommune-a", RightsActor.groups("kommune_a"), A_AREAS, A_GEO, true),
                new Scenario("kommune-b", RightsActor.groups("kommune_b"), B_AREAS, B_GEO, true),
                new Scenario("two-restricted-groups", RightsActor.groups("kommune_a", "kommune_b"),
                        Set.of("SR1", "SR2", "SR3"), Set.of("inside-sr1", "inside-sr3", "border-sr1-sr2"), true),
                // weitere has join read permission only. It cannot widen spatial/geo reads.
                new Scenario("unrestricted-join-group", RightsActor.groups("kommune_a", "weitere"), ALL_AREAS, A_GEO, false),
                new Scenario("owner", RightsActor.groups("kreis"), ALL_AREAS, ALL_GEO, false),
                new Scenario("creator-role", RightsActor.creator(), ALL_AREAS, ALL_GEO, false),
                new Scenario("grant-without-read-right", RightsActor.groups("untergruppe"), Set.of(), Set.of(), false),
                new Scenario("no-groups", RightsActor.groupless(), Set.of(), Set.of(), false));
    }
    static Stream<Arguments> matrix() throws Exception {
        var endpoints = RightsMatrix.endpoints();
        assertEquals(68, endpoints.size());
        assertEquals(40, endpoints.stream().filter(RightsMatrix.Endpoint::feature).count());
        return Stream.of("true", "false", "null").flatMap(flag -> scenarios().stream()
                .flatMap(scenario -> endpoints.stream().map(endpoint -> Arguments.of(flag, scenario, endpoint))));
    }

    @ParameterizedTest(name = "{0} / {1} / {2}")
    @MethodSource("matrix")
    void activeGrantsOnlyApplyTheContractualDelta(String flag, Scenario scenario, RightsMatrix.Endpoint endpoint) throws Exception {
        reset(flag);
        JsonNode control = read(endpoint, scenario.actor());
        if (!endpoint.publicRoute() && endpoint.feature() && !scenario.name().equals("grant-without-read-right")
                && !scenario.name().equals("no-groups"))
            assertEquals(200, control.path("status").asInt(), "Readable positive control / " + scenario + " / " + endpoint);
        boolean success = control.path("status").asInt() == 200;
        Set<String> allowed = endpoint.rights().equals("Georessource") ? scenario.geo() : scenario.areas();
        if (scenario.name().equals("unrestricted-join-group") && endpoint.rights().equals("Raumebene")) allowed = A_AREAS;
        boolean filter = success && endpoint.feature() && !endpoint.publicRoute() && !flag.equals("true");
        standardGrants();
        JsonNode missing = null;
        if (filter && endpoint.single() && !allowed.contains(endpoint.rights().equals("Georessource") ? "inside-sr1" : "SR1"))
            missing = system.read(endpoint, endpoint.path("b3-population", "b3-geo-a", "missing-rights-probe", "1"), scenario.actor());
        JsonNode actual = read(endpoint, scenario.actor());
        String context = flag + " / " + scenario + " / " + endpoint;
        if (missing != null) { hiddenLikeMissing(missing, actual, context); return; }
        if (filter) {
            JsonNode expected = subset(control, allowed);
            assertEquals(200, actual.path("status").asInt(), context);
            assertEquals(ids(expected.path("body")), ids(actual.path("body")), context);
            sameResponse(expected, actual, context);
        } else if (success && !endpoint.publicRoute() && !flag.equals("true") && scenario.restrictedMetadata()
                && endpoint.rights().equals("Indikatormetadaten") && !endpoint.template().endsWith("/permissions")) {
            sameResponse(withoutPopulationReferences(control), actual, context);
        } else {
            // Includes existing public-null exceptions, denials, schemas, hierarchies and permissions.
            sameResponse(control, actual, context);
        }
    }
}
