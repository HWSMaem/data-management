package de.hsbo.kommonitor.datamanagement.spatialaccess.geopackage;

import de.hsbo.kommonitor.datamanagement.export.GeoPackageService;
import org.geotools.api.data.Transaction;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.data.collection.ListFeatureCollection;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.geometry.jts.Geometries;
import org.geotools.geopkg.GeoPackage;
import org.geotools.referencing.CRS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.locationtech.jts.geom.MultiPolygon;

import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class EmptyGeoPackageExportTest {

    // A regular empty export must retain its schema, not become a 204.
    // Controller status/permission checks belong to the separate consistency package.
    @ParameterizedTest(name = "{0} exports an empty GeoPackage with SRID {1}")
    @CsvSource({"EPSG:4326, 4326", "EPSG:25832, 25832", "NO_CRS, 4326"})
    void exportsReadableEmptyTableWithSchemaAndSrid(String sourceCrs, int expectedSrid) throws Exception {
        SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
        builder.setName("empty_areas");
        if (!"NO_CRS".equals(sourceCrs)) {
            builder.setCRS(CRS.decode(sourceCrs, true));
        }
        builder.add("geometry", MultiPolygon.class);
        builder.add("ID", String.class);
        builder.add("NAME", String.class);
        builder.add("value", Double.class);
        builder.add("valid_start", LocalDate.class);
        builder.add("valid_end", LocalDate.class);
        SimpleFeatureType inputSchema = builder.buildFeatureType();
        ListFeatureCollection input = new ListFeatureCollection(inputSchema);
        assertThat(input).isEmpty();
        if ("NO_CRS".equals(sourceCrs)) {
            assertThat(inputSchema.getCoordinateReferenceSystem()).isNull();
        }

        var file = new GeoPackageService().createExportFile(input).toPath();
        try {
            assertThat(Files.size(file)).isPositive();
            // GeoTools is already a product dependency; reading stays entirely in test scope.
            try (GeoPackage geoPackage = new GeoPackage(file.toFile())) {
                // GeoTools 32.4 contents() misreads the lowercase "features" enum value.
                // Inspect the standard contents table through its existing JDBC data source.
                try (var connection = geoPackage.getDataSource().getConnection();
                     var statement = connection.createStatement();
                     var rows = statement.executeQuery("SELECT table_name, data_type, srs_id FROM gpkg_contents")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString("table_name")).isEqualTo("empty_areas");
                    assertThat(rows.getString("data_type")).isEqualTo("features");
                    assertThat(rows.getInt("srs_id")).isEqualTo(expectedSrid);
                    assertThat(rows.next()).isFalse();
                }
                assertThat(geoPackage.features()).hasSize(1);
                var entry = geoPackage.features().get(0);
                assertThat(entry.getTableName()).isEqualTo("empty_areas");
                assertThat(entry.getGeometryColumn()).isEqualTo("geometry");
                assertThat(entry.getGeometryType()).isEqualTo(Geometries.MULTIPOLYGON);
                assertThat(entry.getSrid()).isEqualTo(expectedSrid);
                try (var reader = geoPackage.reader(entry, null, Transaction.AUTO_COMMIT)) {
                    SimpleFeatureType schema = reader.getFeatureType();
                    // Six GeoTools attributes, including geometry; the generated SQL PK is not one.
                    assertThat(schema.getAttributeCount()).isEqualTo(6);
                    assertThat(schema.getAttributeDescriptors()).extracting(d -> d.getLocalName())
                            .containsExactlyInAnyOrder("geometry", "ID", "NAME", "value", "valid_start", "valid_end");
                    assertThat(schema.getGeometryDescriptor().getType().getBinding()).isEqualTo(MultiPolygon.class);
                    assertThat(schema.getDescriptor("ID").getType().getBinding()).isEqualTo(String.class);
                    assertThat(schema.getDescriptor("NAME").getType().getBinding()).isEqualTo(String.class);
                    assertThat(schema.getDescriptor("value").getType().getBinding()).isEqualTo(Double.class);
                    assertThat(Date.class.isAssignableFrom(schema.getDescriptor("valid_start").getType().getBinding())).isTrue();
                    assertThat(Date.class.isAssignableFrom(schema.getDescriptor("valid_end").getType().getBinding())).isTrue();
                    assertThat(CRS.lookupEpsgCode(schema.getCoordinateReferenceSystem(), true)).isEqualTo(expectedSrid);
                    assertThat(reader.hasNext()).isFalse();
                }
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
