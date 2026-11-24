package de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;

/** Isolated local-only database. No application configuration or shared service is read. */
public final class PostgisFixture implements AutoCloseable {
    public static final String IMAGE = "postgis/postgis@sha256:c1288c91f8671521bb7c7d3f08a3e2b537d48cdd1725c78bdf8fa34ac81225f4";
    public static final String ROOT_CHANGELOG = "db/changelog/kommonitor-changelog-root.xml";
    public static final String LEGACY_CHANGELOG = "spatialaccess/fixtures/legacy-changelog.xml";
    private final PostgreSQLContainer container;
    private Duration startupDuration;

    public PostgisFixture() {
        // Ryuk and the startup helper otherwise may pull unrelated images. Explicit close
        // owns cleanup here; callers must use try-with-resources / an afterAll hook.
        if (!"true".equalsIgnoreCase(System.getenv("TESTCONTAINERS_RYUK_DISABLED"))
                || !"true".equalsIgnoreCase(System.getenv("TESTCONTAINERS_CHECKS_DISABLE"))
                || !"{}".equals(System.getenv("DOCKER_AUTH_CONFIG"))) {
            throw new IllegalStateException("Set TESTCONTAINERS_RYUK_DISABLED=true, TESTCONTAINERS_CHECKS_DISABLE=true and DOCKER_AUTH_CONFIG={} for local-only fixtures");
        }
        container = new PostgreSQLContainer(DockerImageName.parse(IMAGE).asCompatibleSubstituteFor("postgres"))
                .withDatabaseName("b3_fixture")
                .withUsername("b3_fixture")
                .withPassword("synthetic-test-only")
                .withCreateContainerCmdModifier(command -> command.getHostConfig()
                        .withMemory(512L*1024*1024).withNanoCPUs(1_000_000_000L))
                .withImagePullPolicy(image -> false)
                .withStartupTimeout(Duration.ofSeconds(110))
                .withStartupAttempts(1)
                .withReuse(false);
    }

    public void start() {
        long before = System.nanoTime();
        try {
            container.start();
            startupDuration = Duration.ofNanos(System.nanoTime() - before);
        } catch (RuntimeException failure) {
            container.close();
            throw failure;
        }
    }

    public Duration startupDuration() { return startupDuration; }

    public Connection connection() throws SQLException {
        return DriverManager.getConnection(container.getJdbcUrl(), container.getUsername(), container.getPassword());
    }

    public void migrate(String changelog) throws Exception {
        try (Connection connection = connection()) {
            var database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase(changelog, new ClassLoaderResourceAccessor(), database)) {
                liquibase.update(new Contexts(), new LabelExpression());
            }
        }
    }

    @Override public void close() { container.close(); }
}
