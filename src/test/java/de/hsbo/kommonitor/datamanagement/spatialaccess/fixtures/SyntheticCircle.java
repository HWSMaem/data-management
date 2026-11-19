package de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.sql.Connection;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Stable IDs shared by B3 tests; no grants or baseline HTTP responses are installed. */
public final class SyntheticCircle {
    public static final String SPATIAL_UNIT = "b3-circle";
    public static final String INDICATOR = "b3-population";
    public static final String DIFFERENT_RIGHTS = "b3-different-rights";
    public static final String PUBLIC_METADATA = "b3-public-metadata";
    public static final String LINKED_GEORESOURCE = "b3-geo-a";
    public static final String UNLINKED_GEORESOURCE = "b3-geo-unlinked";
    public static final String OTHER_LINKED_GEORESOURCE = "b3-geo-b";
    public static final List<String> GROUPS = List.of("kreis", "kommune_a", "kommune_b", "untergruppe", "weitere");
    public static final Map<String, List<String>> PLANNED_GEORESOURCE_FEATURES = Map.of(
            LINKED_GEORESOURCE, List.of("SR1", "SR2"), OTHER_LINKED_GEORESOURCE, List.of("SR3", "SR4"));

    private SyntheticCircle() { }

    public static void install(Connection connection) {
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("spatialaccess/fixtures/circle.sql"));
    }

    /** Synthetic preauthenticated JWT principal. Never a signed token accepted by a real IdP. */
    public static JwtAuthenticationToken token(String... groups) {
        if (!GROUPS.containsAll(Arrays.asList(groups))) {
            throw new IllegalArgumentException("Unknown synthetic group");
        }
        var paths = Arrays.stream(groups).map(g -> g.equals("untergruppe") ? "/kreis/untergruppe" : "/" + g).toList();
        return new JwtAuthenticationToken(Jwt.withTokenValue("synthetic-b3-test-only")
                .header("alg", "none").subject("synthetic-b3-user")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2099-01-01T00:00:00Z"))
                .claim("groups", paths).claim("realm_access", Map.of("roles", List.of())).build());
    }
}
