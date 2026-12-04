package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.Date;
import java.time.LocalDate;

/** Installs into an empty, migrated PostgisFixture database. No grants are precomputed. */
public final class BoundaryFixture {
    public static final String REFERENCE = "b3-municipalities";
    public static final String TARGET = "b3-social-areas";
    public static final String PROJECTED_TARGET = "b3-social-areas-utm";
    public static final String DISTRICTS = "b3-districts";
    public static final String REFERENCE_TABLE = "b3_boundary_municipalities";
    public static final String TARGET_TABLE = "b3_boundary_social";
    public static final String PROJECTED_TARGET_TABLE = "b3_boundary_social_utm";
    public static final String DISTRICTS_TABLE = "b3_boundary_districts";
    public static final LocalDate OLD_START = LocalDate.of(2020, 1, 1);
    public static final LocalDate CURRENT_START = LocalDate.of(2023, 1, 1);

    private BoundaryFixture() { }

    public static void install(Connection connection) throws Exception {
        SyntheticCircle.install(connection);
        ScriptUtils.executeSqlScript(connection,
                new ClassPathResource("spatialaccess/boundary/fixtures/boundary.sql"));
        installDistricts(connection, "spatialaccess/boundary/fixtures/districts-old.geojson", OLD_START,
                CURRENT_START.minusDays(1));
        installDistricts(connection, "spatialaccess/boundary/fixtures/districts-current.geojson", CURRENT_START, null);
    }

    private static void installDistricts(Connection connection, String resource,
                                             LocalDate start, LocalDate end) throws Exception {
        var mapper = new ObjectMapper();
        try (var stream = new ClassPathResource(resource).getInputStream();
             var statement = connection.prepareStatement("""
                 INSERT INTO b3_boundary_districts
                 ("ID","NAME","validStartDate","validEndDate",geometry)
                 VALUES (?,?,?,?,ST_SetSRID(ST_GeomFromGeoJSON(?),3044))
                 """)) {
            var source = mapper.readTree(stream);
            if (!"urn:ogc:def:crs:EPSG::3044".equals(source.path("crs").path("properties").path("name").asText())) {
                throw new IllegalArgumentException("Unexpected Districts source CRS");
            }
            for (var feature : source.path("features")) {
                var properties = feature.path("properties");
                var id = properties.path("id").asText("");
                if (id.isBlank()) {
                    // The updated source deliberately replaces grid-17 with an unnamed feature.
                    // Keep it, giving the missing source ID a documented test-only mapping.
                    var spatialId = properties.path("spatialUnitId").asText("");
                    if (spatialId.isBlank()) throw new IllegalArgumentException("Source has no usable test identifier");
                    id = "source-spatial-unit-" + spatialId;
                }
                var name = properties.path("name").asText("");
                statement.setString(1, id);
                statement.setString(2, name.isBlank() ? id : name);
                statement.setDate(3, Date.valueOf(start));
                statement.setDate(4, end == null ? null : Date.valueOf(end));
                statement.setString(5, mapper.writeValueAsString(feature.path("geometry")));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
