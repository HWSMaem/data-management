package de.hsbo.kommonitor.datamanagement.spatialaccess.context;

import de.hsbo.kommonitor.datamanagement.KomMonitorManagementRunner;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Boots every production bean, real Liquibase and HTTP, without a hand-built Spring harness. */
class B3ApplicationContextTest {
    @TempDir Path temporary;

    @Test void emptyDatabaseReachesReadinessWithAllB3Beans() throws Exception {
        try (var fixture = new PostgisFixture()) {
            fixture.start();
            startAndVerify(fixture, "empty");
        }
    }

    @Test void populatedV6DatabaseMigratesAndReachesReadinessWithAllB3Beans() throws Exception {
        try (var fixture = new PostgisFixture()) {
            fixture.start();
            fixture.migrate(PostgisFixture.LEGACY_CHANGELOG);
            fixture.migrate("db/changelog/kommonitor-changelog-6.0.0.xml");
            try (var connection = fixture.connection(); var statement = connection.createStatement()) {
                statement.execute("""
                    INSERT INTO organizationalunits(organizationalunitid,name,contact,ismandant,keycloakid)
                    VALUES ('legacy','legacy','synthetic',true,'00000000-0000-0000-0000-000000000077');
                    INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,owner_organizationalunitid)
                    VALUES ('old','old','old_features',false,null,4326,'legacy');
                    INSERT INTO permissions(permissionid,organizationalunit,permissionlevel,permissiontype)
                    VALUES ('old-read','legacy',2,'resources');
                    INSERT INTO metadataspatialunits_permissions VALUES ('old','old-read');
                    CREATE TABLE old_features("ID" text, geometry geometry(Point,4326));
                    INSERT INTO old_features VALUES ('old-id',ST_SetSRID(ST_Point(7,51),4326));
                    INSERT INTO spatialunithierarchies(id,name,mandant_organizationalunitid,ispublic)
                    VALUES ('legacy-hierarchy','synthetic V6 hierarchy','legacy',false);
                    """);
                assertEquals(0, scalar(connection, "SELECT count(*) FROM databasechangelog WHERE id LIKE 'b3-%'"));
            }
            startAndVerify(fixture, "v6");
            try (var connection = fixture.connection()) {
                assertEquals(1, scalar(connection, "SELECT count(*) FROM old_features WHERE \"ID\"='old-id' AND ST_SRID(geometry)=4326"));
                assertEquals(1, scalar(connection, "SELECT count(*) FROM metadataspatialunits WHERE datasetid='old' AND ispublic IS NULL"));
                assertEquals(1, scalar(connection, "SELECT count(*) FROM metadataspatialunits_permissions WHERE permission_id='old-read'"));
                assertEquals(1, scalar(connection, "SELECT count(*) FROM spatialunithierarchies WHERE id='legacy-hierarchy' AND mandant_organizationalunitid='legacy'"));
            }
        }
    }

    @Test void maintenanceCommandStartsProductionApplicationAndFailsClosedWithoutFence() throws Exception {
        try(var fixture=new PostgisFixture()) {
            fixture.start();fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
            startAndVerify(fixture,"maintenance");
        }
    }

    private void startAndVerify(PostgisFixture fixture, String scenario) throws Exception {
        boolean maintenance=scenario.equals("maintenance");
        // Keep all other suites' nested @Configuration classes out of the production scan.
        // Only this plain main class is copied to the child JVM's additional directory.
        String resource = ContextApplicationProbe.class.getName().replace('.', '/') + ".class";
        Path probeRoot = temporary.resolve("probe");
        Path probeClass = probeRoot.resolve(resource);
        Files.createDirectories(probeClass.getParent());
        try (var input = ContextApplicationProbe.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            Files.copy(input, probeClass);
        }
        Path testClasses = Path.of(B3ApplicationContextTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        String[] entries = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"))
                .split(Pattern.quote(File.pathSeparator));
        var classpath = new ArrayList<String>();
        classpath.add(probeRoot.toString());
        Arrays.stream(entries).filter(entry -> !Path.of(entry).toAbsolutePath().normalize().equals(testClasses.toAbsolutePath().normalize()))
                .forEach(classpath::add);
        assertTrue(classpath.contains(Path.of(KomMonitorManagementRunner.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString()),
                "Production classes must be present");

        var properties = new Properties();
        try (var connection = fixture.connection()) {
            properties.setProperty("spring.datasource.url", connection.getMetaData().getURL());
            properties.setProperty("spring.datasource.username", connection.getMetaData().getUserName());
        }
        properties.setProperty("spring.datasource.password", "synthetic-test-only");
        if(maintenance) {
            properties.setProperty("spring.profiles.active","internal-maintenance");
            properties.setProperty("spring.liquibase.enabled","false");
            properties.setProperty("spring.sql.init.mode","never");
            var address=URI.create(properties.getProperty("spring.datasource.url").substring(5));
            properties.setProperty("database.host",address.getHost());
            properties.setProperty("database.port",Integer.toString(address.getPort()));
            properties.setProperty("database.name",address.getPath().substring(1));
            // These normal startup flags must not create a writer bean in the maintenance profile.
            properties.setProperty("kommonitor.migration.enabled","true");
            properties.setProperty("kommonitor.recreateAllViewsOnStartup","true");
        }
        properties.setProperty("spring.liquibase.change-log", "classpath:" + PostgisFixture.ROOT_CHANGELOG);
        properties.setProperty("spring.jpa.hibernate.ddl-auto", "none");
        properties.setProperty("spring.jpa.hibernate.naming.implicit-strategy", "org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl");
        properties.setProperty("spring.jpa.hibernate.naming.physical-strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl");
        properties.setProperty("spring.jpa.open-in-view", "false");
        properties.setProperty("spring.main.lazy-initialization", "false");
        properties.setProperty("server.address", "127.0.0.1");
        properties.setProperty("server.port", maintenance?"-1":"0");
        if(maintenance)properties.setProperty("management.server.port","-1");
        properties.setProperty("management.endpoints.web.base-path", "/management/public");
        properties.setProperty("management.endpoints.web.exposure.include", "health");
        properties.setProperty("management.endpoint.health.probes.enabled", "true");
        // Real auth beans, synthetic local configuration. Startup/health performs no IdP calls.
        properties.setProperty("keycloak.enabled", "false");
        properties.setProperty("keycloak.auth-server-url", "http://127.0.0.1:1");
        properties.setProperty("keycloak.realm", "synthetic-context-test");
        properties.setProperty("keycloak.cli-secret", "synthetic-context-test-only");
        properties.setProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", "http://127.0.0.1:1/jwks");
        properties.setProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri", "http://127.0.0.1:1");
        properties.setProperty("kommonitor.data-management.allowed-cors-origins", "http://127.0.0.1");
        properties.setProperty("kommonitor.swagger-ui.server", "http://127.0.0.1");
        properties.setProperty("encryption.symmetric.aes.password", "synthetic-context-test-only");
        if(!maintenance) {
            properties.setProperty("kommonitor.migration.enabled", "false");
            properties.setProperty("kommonitor.recreateAllViewsOnStartup", "false");
        }
        properties.setProperty("ogc.enable_service_publication", "false");
        Path configuration = temporary.resolve("application.properties");
        try (var output = Files.newOutputStream(configuration)) { properties.store(output, "Synthetic isolated context test"); }

        Path arguments = temporary.resolve("java.args");
        Files.write(arguments, List.of("-cp", quote(String.join(File.pathSeparator, classpath)),
                maintenance?KomMonitorManagementRunner.class.getName():ContextApplicationProbe.class.getName(),
                quote("--spring.config.location=" + configuration.toUri())));
        Path log = Path.of("target", "b3-context-" + scenario + ".log").toAbsolutePath();
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "@" + arguments)
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            if(maintenance) {
                try(var stdin=process.getOutputStream()) {
                    stdin.write(("{\"action\":\"prepare\",\"indicatorId\":\"target\",\"spatialUnitId\":\"level\","
                            +"\"actorAuthorization\":\"Bearer synthetic-maintenance-test-only\"}\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                assertTrue(process.waitFor(90,TimeUnit.SECONDS),"Maintenance command did not exit. See "+log);
                String output=Files.readString(log);
                assertEquals(1,process.exitValue(),output);
                assertTrue(output.contains("KOMMONITOR_MAINTENANCE_RESULT {\"status\":409}"),output);
                assertFalse(output.contains("synthetic-maintenance-test-only"),output);
                assertFalse(Pattern.compile("Tomcat started on port (\\d+)").matcher(output).find(),output);
                return;
            }
            var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
            long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
            while (System.nanoTime() < deadline) {
                String output = Files.readString(log);
                assertTrue(process.isAlive(), () -> "Real application exited before readiness. See " + log
                        + "\n" + output.substring(Math.max(0, output.length() - 6000)));
                var port = Pattern.compile("Tomcat started on port (\\d+)").matcher(output);
                if (output.contains("B3_CONTEXT_BEANS_RESOLVED_AND_READY") && port.find()) {
                    var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port.group(1)
                            + "/management/public/health/readiness")).timeout(Duration.ofSeconds(3)).build(), HttpResponse.BodyHandlers.ofString());
                    assertEquals(200, response.statusCode(), response.body());
                    assertTrue(response.body().contains("\"status\":\"UP\""), response.body());
                    try (var connection = fixture.connection()) {
                        assertEquals(1, scalar(connection, "SELECT count(*) FROM databasechangelog WHERE id='b3-core-grants-1' AND exectype='EXECUTED'"));
                        assertEquals(1, scalar(connection, "SELECT count(*) FROM databasechangelog WHERE id='b3-boundary-columns-1' AND exectype='EXECUTED'"));
                        assertEquals(0, scalar(connection, "SELECT count(*) FROM b3_spatial_access_grant"));
                    }
                    return;
                }
                process.waitFor(100, TimeUnit.MILLISECONDS);
            }
            fail("Real application readiness timed out. See " + log);
        } finally {
            process.destroy();
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue(process.waitFor(10, TimeUnit.SECONDS), "Application process must terminate before fixture cleanup");
            }
        }
    }

    private static String quote(String argument) { return '"' + argument.replace("\\", "\\\\").replace("\"", "\\\"") + '"'; }

    private static long scalar(Connection connection, String sql) throws Exception {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }
}
