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

@Tag("requires-spatial-filters")
class RightsScenariosTest extends RightsSuiteSupport {
    static Stream<RightsMatrix.Endpoint> signedFeatures() throws Exception {
        return RightsMatrix.endpoints().stream().filter(e -> e.feature() && !e.publicRoute());
    }
    static Stream<RightsMatrix.Endpoint> singles() throws Exception { return signedFeatures().filter(RightsMatrix.Endpoint::single); }
    static Stream<RightsMatrix.Endpoint> indicatorFeatures() throws Exception { return signedFeatures().filter(e -> e.rights().equals("Join")); }
    static Stream<RightsMatrix.Endpoint> geoFeatures() throws Exception { return signedFeatures().filter(e -> e.rights().equals("Georessource")); }
    static Stream<RightsMatrix.Endpoint> metadata() throws Exception {
        return RightsMatrix.endpoints().stream().filter(e -> !e.publicRoute() && e.rights().equals("Indikatormetadaten")
                && !e.template().endsWith("/permissions"));
    }

    @ParameterizedTest(name = "empty grant / {0}") @MethodSource("signedFeatures")
    void emptyGrantIsAnEmptySubsetIncludingValidEmptyExports(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        JsonNode control = read(endpoint, RightsActor.groups("kommune_a"));
        assertEquals(200, control.path("status").asInt());
        create("kommune_a", List.of(), List.of("b3-geo-a"));
        JsonNode missing = endpoint.single() ? system.read(endpoint,
                endpoint.path("b3-population", "b3-geo-a", "missing-rights-probe", "1"), RightsActor.groups("kommune_a")) : null;
        JsonNode actual = read(endpoint, RightsActor.groups("kommune_a"));
        if (missing != null) hiddenLikeMissing(missing, actual, endpoint.key());
        else {
            assertEquals(200, actual.path("status").asInt(), "Empty export is a valid readable GeoPackage");
            assertEquals(Set.of(), ids(actual.path("body")));
            sameResponse(subset(control, Set.of()), actual, endpoint.key());
        }
    }

    @ParameterizedTest(name = "hidden single / {0}") @MethodSource("singles")
    void hiddenSingleAndHiddenRecordAreIndistinguishableFromMissing(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        RightsActor actor = RightsActor.groups("kommune_a");
        String hiddenId = endpoint.rights().equals("Georessource") ? "inside-sr3" : "SR3";
        String hiddenPath = endpoint.path("b3-population", "b3-geo-a", hiddenId, "3");
        // Georesource fid 2 belongs to inside-sr3; indicator/spatial fid 3 belongs to SR3.
        if (endpoint.rights().equals("Georessource")) hiddenPath = endpoint.path("b3-population", "b3-geo-a", hiddenId, "2");
        JsonNode positive = system.read(endpoint, hiddenPath, actor);
        assertEquals(200, positive.path("status").asInt());
        assertEquals(Set.of(hiddenId), ids(positive.path("body")), "Probe must address an existing, readable record");
        standardGrants();
        JsonNode missing = system.read(endpoint, endpoint.path("b3-population", "b3-geo-a", "missing-rights-probe", "999999"), actor);
        hiddenLikeMissing(missing, system.read(endpoint, hiddenPath, actor), endpoint.key());
    }

    @ParameterizedTest(name = "same-group union / {0}") @MethodSource("signedFeatures")
    void multipleGrantsOfTheSameGroupAreUnited(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        JsonNode control = read(endpoint, RightsActor.groups("kommune_a"));
        create("kommune_a", List.of("SR1"), List.of("b3-geo-a"));
        create("kommune_a", List.of("SR3"), List.of("b3-geo-a"));
        Set<String> allowed = endpoint.rights().equals("Georessource")
                ? Set.of("inside-sr1", "inside-sr3", "border-sr1-sr2") : Set.of("SR1", "SR3");
        JsonNode actual = read(endpoint, RightsActor.groups("kommune_a"));
        assertEquals(200, actual.path("status").asInt());
        sameResponse(subset(control, allowed), actual, endpoint.key());
    }

    @ParameterizedTest(name = "separate links / {0}") @MethodSource("geoFeatures")
    void onlyGrantsLinkingThisGeoResourceContribute(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        RightsActor actor = RightsActor.groups("kommune_a");
        JsonNode control = read(endpoint, actor);
        String bPath = endpoint.path("b3-population", "b3-geo-b", "inside-sr3", "2");
        String unlinkedPath = endpoint.path("b3-population", "b3-geo-unlinked", "inside-sr1", "1");
        JsonNode bControl = system.read(endpoint, bPath, actor);
        JsonNode unlinked = system.read(endpoint, unlinkedPath, actor);
        create("kommune_a", List.of("SR1"), List.of("b3-geo-a"));
        create("kommune_a", List.of("SR3"), List.of("b3-geo-b"));
        sameResponse(subset(control, A_GEO), read(endpoint, actor), "A may use only SR1 / " + endpoint);
        sameResponse(subset(bControl, B_GEO), system.read(endpoint, bPath, actor), "B may use only SR3 / " + endpoint);
        sameResponse(unlinked, system.read(endpoint, unlinkedPath, actor), "Unlinked resource remains complete / " + endpoint);
    }

    @ParameterizedTest(name = "join rights / {0}") @MethodSource("indicatorFeatures")
    void metadataReadingGroupCannotContributeAtTheJoin(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        RightsActor actor = RightsActor.groups("kommune_a", "kommune_b");
        // the fixture's different-rights fixture deliberately has metadata=A, join=B.
        String path = endpoint.path("b3-different-rights", "b3-geo-a", "SR3", "3");
        JsonNode control = system.read(endpoint, path, actor);
        assertEquals(200, control.path("status").asInt());
        standardGrants();
        JsonNode actual = system.read(endpoint, path, actor);
        sameResponse(subset(control, B_AREAS), actual, endpoint.key());
        assertEquals(Set.of("SR3"), ids(actual.path("body")));
    }

    @ParameterizedTest(name = "public metadata private join / {0}") @MethodSource("indicatorFeatures")
    void publicMetadataDoesNotOpenAPrivateJoin(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false"); probe.flags("true", "false", "false", "false");
        RightsActor actor = RightsActor.groups("kommune_a");
        String path = endpoint.path("b3-public-metadata", "b3-geo-a", "SR1", "1");
        JsonNode control = system.read(endpoint, path, actor);
        assertEquals(200, control.path("status").asInt());
        standardGrants();
        sameResponse(subset(control, A_AREAS), system.read(endpoint, path, actor), endpoint.key());
    }

    @ParameterizedTest(name = "public join private metadata / {0}") @MethodSource("indicatorFeatures")
    void publicJoinRemainsCompleteWithPrivateMetadata(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false"); probe.flags("false", "true", "false", "false");
        JsonNode control = read(endpoint, RightsActor.groups("kommune_a"));
        assertEquals(200, control.path("status").asInt());
        standardGrants();
        sameResponse(control, read(endpoint, RightsActor.groups("kommune_a")), endpoint.key());
    }

    @ParameterizedTest(name = "Empty grant / {0}") @MethodSource("metadata")
    void evenAnEmptySubsetSuppressesRegionalSums(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        JsonNode control = read(endpoint, RightsActor.groups("kommune_a"));
        assertEquals(200, control.path("status").asInt());
        create("kommune_a", List.of(), List.of());
        sameResponse(withoutPopulationReferences(control), read(endpoint, RightsActor.groups("kommune_a")), endpoint.key());
    }

    @ParameterizedTest(name = "parent administration / {0}") @MethodSource("signedFeatures")
    void parentOfOwnerIsUnrestricted(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("false");
        try (var connection = probe.database().connection(); var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO organizationalunits (organizationalunitid,name,contact,keycloakid,ismandant) "
                    + "VALUES ('b3-parent','b3-parent','synthetic','00000000-0000-0000-0000-000000000010',true)");
            sql.executeUpdate("UPDATE organizationalunits SET parent='b3-parent' WHERE organizationalunitid='kreis'");
        }
        probe.entityManager().clear();
        RightsActor actor = new RightsActor(List.of("b3-parent"), List.of("b3-parent.client-resources-creator"));
        JsonNode control = read(endpoint, actor);
        assertEquals(200, control.path("status").asInt());
        standardGrants();
        sameResponse(control, read(endpoint, actor), endpoint.key());
    }

    static Stream<Arguments> specialIdentifiers() throws Exception {
        return singles().filter(e -> !e.rights().equals("Georessource")).flatMap(endpoint -> Stream.of(
                "missing-rights-probe", "SR3' OR '1'='1", "SR3'); DROP TABLE b3_circle_features; --")
                .map(id -> Arguments.of(endpoint, id)));
    }
    @ParameterizedTest(name = "bound business ID / {0} / {1}") @MethodSource("specialIdentifiers")
    void specialIdentifierDoesNotEscapeTheSubset(RightsMatrix.Endpoint endpoint, String id) throws Exception {
        reset("false"); standardGrants();
        RightsActor actor = RightsActor.groups("kommune_a");
        JsonNode missing = system.read(endpoint, endpoint.path("b3-population", "b3-geo-a", "missing-rights-probe", "999999"), actor);
        hiddenLikeMissing(missing, system.read(endpoint, endpoint.path("b3-population", "b3-geo-a", id, "3"), actor), endpoint.key());
        assertEquals(200, read(endpoint, actor).path("status").asInt(), "Valid data must remain readable afterwards");
    }
}
