// Deliberately shares the baseline package to reuse its package-private harness without
// reflection, visibility changes, copied readers or any writes to the fixture source files.
package de.hsbo.kommonitor.datamanagement.spatialaccess.baseline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.rights.RightsActor;
import de.hsbo.kommonitor.datamanagement.spatialaccess.rights.RightsMatrix;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import org.springframework.test.web.servlet.MockMvc;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** A thin access adapter to the baseline. The real controllers, repositories and exporters remain the fixture's. */
public final class BaselineRightsProbe implements AutoCloseable {
    private final EndpointBaselineTest baseline = new EndpointBaselineTest();

    public void start() throws Exception {
        baseline.start();
    }
    public PostgisFixture database() { return baseline.harness.database; }
    public jakarta.persistence.EntityManager entityManager() { return baseline.harness.em; }
    public jakarta.persistence.EntityManagerFactory entityManagerFactory() { return baseline.harness.factory.getObject(); }
    public Map<Class<?>, Object> beans() { return baseline.harness.beans; }
    public MockMvc mvc() { return baseline.harness.mvc; }
    public void mvc(MockMvc mvc) { baseline.harness.mvc = mvc; }

    public void flags(String value) throws Exception { baseline.harness.flags(value); }

    /** Four independently controllable rights objects, with bound values and fixed table names. */
    public void flags(String metadata, String join, String spatial, String geo) throws Exception {
        List<String> tables = List.of("metadataindicators", "indicatorspatialunits", "metadataspatialunits", "metadatageoresources");
        List<String> values = List.of(metadata, join, spatial, geo);
        entityManager().clear();
        try (var c = database().connection()) {
            for (int i = 0; i < tables.size(); i++) {
                try (var statement = c.prepareStatement("UPDATE " + tables.get(i) + " SET ispublic=?")) {
                    String flag = values.get(i);
                    assertTrue(List.of("true", "false", "null").contains(flag));
                    statement.setObject(1, flag.equals("null") ? null : Boolean.valueOf(flag), java.sql.Types.BOOLEAN);
                    statement.executeUpdate();
                }
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void actor(RightsActor actor) {
        var jwt = Jwt.withTokenValue("synthetic-b3-rights-only").header("alg", "none")
                .subject("synthetic-rights-user").issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2099-01-01T00:00:00Z"))
                .claim("groups", actor.groups().stream().map(g -> g.equals("untergruppe") ? "/kreis/untergruppe" : "/" + g).toList())
                .claim("realm_access", Map.of("roles", actor.roles())).build();
        var token = new JwtAuthenticationToken(jwt, actor.roles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
        SecurityContextHolder.getContext().setAuthentication(token);
        baseline.harness.provider = new GroupBasedAuthInfoProvider(token,
                (de.hsbo.kommonitor.datamanagement.auth.token.TokenParser) new JwtTokenParser());
    }

    /** Returns the fixture's normalized actual response, including parsed GeoPackage rows and headers. */
    public JsonNode read(RightsMatrix.Endpoint endpoint, String path, RightsActor actor) throws Exception {
        actor(actor);
        var route = new EndpointBaselineTest.Endpoint(endpoint.category(), endpoint.method(), path, endpoint.rights());
        ObjectNode result = RightsMatrix.JSON.valueToTree(baseline.response(route));
        result.put("route", endpoint.key());
        return result;
    }

    public static void assertReference(JsonNode expected, JsonNode actual, String route) {
        assertEquals(expected, actual, route);
    }

    public static void assertBaselineReference(JsonNode expected, JsonNode actual, String file, String route) throws Exception {
        EndpointBaselineTest.assertReference(expected, actual, file, route);
    }

    @Override public void close() { baseline.stop(); }
}
