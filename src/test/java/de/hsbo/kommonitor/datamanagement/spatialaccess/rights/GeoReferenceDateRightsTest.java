package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.rights.RightsOracle.*;
import static org.junit.jupiter.api.Assertions.*;

/** Uses the fixture version boundary (2022/2023), not the illustrative spec dates. */
@Tag("requires-spatial-filters")
class GeoReferenceDateRightsTest extends RightsSuiteSupport {
    static Stream<Arguments> dates() throws Exception {
        return RightsScenariosTest.geoFeatures().filter(e -> !e.single()).flatMap(endpoint ->
                (endpoint.template().contains("{year}")
                        ? Stream.of("2022/12/31", "2023/1/1", "2019/12/31") : Stream.of("current"))
                        .map(date -> Arguments.of(endpoint, date)));
    }

    @ParameterizedTest(name = "geometry reference date / {0} / {1}") @MethodSource("dates")
    void oneReferenceGeometryVersionIsUsedForTheWholeRead(RightsMatrix.Endpoint endpoint, String date) throws Exception {
        reset("false");
        // X already exists in the fixture at (7.11,51.15). Y is strictly inside only the newer SR4.
        // Y predates all SR4 versions, so the pre-first-version negative control is nonempty.
        try (var c = probe.database().connection(); var s = c.createStatement()) {
            s.executeUpdate("INSERT INTO b3_geo_a (\"ID\",\"validStartDate\",geometry) "
                    + "VALUES ('sr4-current-only','2018-01-01',ST_SetSRID(ST_Point(7.21,51.15),4326))");
        }
        String path = endpoint.path().replace("/2024/1/1", date.equals("current") ? "/2024/1/1" : "/" + date);
        var actor = RightsActor.groups("kommune_a");
        var control = system.read(endpoint, path, actor);
        assertEquals(200, control.path("status").asInt());
        if (date.equals("2019/12/31")) assertEquals(Set.of("sr4-current-only"), ids(control.path("body")),
                "A nonempty control must prove the missing reference geometry actually filters an existing object");
        create("kommune_a", List.of("SR4"), List.of("b3-geo-a"));
        Set<String> expected = switch (date) {
            case "2022/12/31" -> Set.of("sr4-old-only");
            case "2019/12/31" -> Set.of();
            default -> Set.of("sr4-current-only");
        };
        var actual = system.read(endpoint, path, actor);
        assertEquals(200, actual.path("status").asInt());
        assertEquals(expected, ids(actual.path("body")));
        sameResponse(subset(control, expected), actual, endpoint.key() + " / " + date);
    }
}
