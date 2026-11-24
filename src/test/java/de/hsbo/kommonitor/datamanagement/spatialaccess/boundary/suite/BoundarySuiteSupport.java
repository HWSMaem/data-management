package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;

import java.sql.Connection;
import java.util.List;
import java.util.Set;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite.BoundaryHarness.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class BoundarySuiteSupport {
    // Hand-derived from the fixed G1 fixture, never computed by copying the product's SQL.
    static final Set<String> G1 = Set.of("INSIDE_G1", "CROSS", "BORDER", "NORTH", "REPAIRABLE", "HISTORICAL_ONLY");
    static final Set<String> G2 = Set.of("INSIDE_G2", "BORDER", "MOVED");
    PostgisFixture database;
    BoundaryHarness system;

    @BeforeEach void prepare() throws Exception {
        String adapter = System.getProperty("b3.boundary.harness", "");
        // An explicitly requested integration run must have a concrete adapter.
        if (Boolean.getBoolean("b3.boundary.required")) {
            assertFalse(adapter.isBlank(), "Boundary integration requires a real b3.boundary.harness adapter");
        }
        assumeTrue(!adapter.isBlank(), "requires-boundary-calculation/requires-boundary-update: integrated product adapter required");
        if (system == null) {
            system = BoundaryHarness.class.cast(Class.forName(adapter).getConstructor().newInstance());
            database = new PostgisFixture();
            var container=(org.testcontainers.postgresql.PostgreSQLContainer)org.springframework.test.util.ReflectionTestUtils.getField(database,"container");
            container.withCreateContainerCmdModifier(cmd->cmd.getHostConfig().withMemory(512L*1024*1024).withNanoCPUs(1_000_000_000L));
            database.start();
            database.migrate(PostgisFixture.ROOT_CHANGELOG);
            try (var c = database.connection()) { BoundaryFixture.install(c); }
            system.start(database);
        }
        system.reset();
    }

    @AfterAll void stop() throws Exception {
        try { if (system != null) system.close(); }
        finally { if (database != null) database.close(); }
    }

    static Input reference(String target, String reference) {
        return new Input(target, "kommune_a", "Synthetic boundary grant", null, BoundaryFixture.REFERENCE, reference);
    }

    Grant create(String reference) throws Exception {
        Reply response = system.save(null, reference(BoundaryFixture.TARGET, reference), SyntheticCircle.token("kreis"));
        assertEquals(201, response.status());
        assertNotNull(response.grant());
        assertNotNull(response.grant().id());
        assertNotNull(system.persisted(response.grant().id()), "POST result must be committed");
        return response.grant();
    }

    static void assigned(Grant actual, Set<String> ids, String status) {
        assertNotNull(actual);
        assertEquals(ids, actual.featureIds());
        assertEquals(status, actual.status());
        assertEquals(BoundaryFixture.REFERENCE, actual.referenceLevel());
        assertNotNull(actual.referenceId());
        assertNotNull(actual.computedAt());
        assertNotNull(actual.message());
        if (!status.equals("AKTUELL")) assertFalse(actual.message().isBlank());
    }

    static void listGrant(Grant actual, Set<String> ids) {
        assertEquals(ids, actual.featureIds());
        assertNull(actual.referenceLevel());
        assertNull(actual.referenceId());
        assertNull(actual.status());
        assertNull(actual.computedAt());
        assertNull(actual.message());
    }

    void sql(String statement, String... parameters) throws Exception {
        try (Connection c = database.connection(); var s = c.prepareStatement(statement)) {
            for (int i = 0; i < parameters.length; i++) s.setString(i + 1, parameters[i]);
            s.executeUpdate();
        }
    }

    void moveLatestToG1() throws Exception {
        sql("""
            UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.02,51.06,7.04,51.08,4326)
            WHERE "ID"='MOVED' AND "validStartDate"='2023-01-01'
            """);
    }

    List<Grant> snapshot() throws Exception { return List.copyOf(system.persistedGrants()); }
}
