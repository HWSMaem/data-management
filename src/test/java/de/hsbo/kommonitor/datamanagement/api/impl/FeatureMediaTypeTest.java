package de.hsbo.kommonitor.datamanagement.api.impl;

import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.export.ExportManager;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import org.geotools.api.data.DataStore;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Exercises Spring's real generated-interface mappings, with only endpoint bodies stubbed. */
class FeatureMediaTypeTest {
    @Test
    void publicExportReturnsRealDownloadHeadersForStandardAccept() throws Exception {
        var manager = mock(GeoresourcesManager.class);
        var exporter = mock(ExportManager.class);
        var dataStore = mock(DataStore.class);
        var collection = mock(SimpleFeatureCollection.class);
        var controller = new GeorecourcesPublicController(new ObjectMapper(), new MockHttpServletRequest());
        ReflectionTestUtils.setField(controller, "georesourcesManager", manager);
        ReflectionTestUtils.setField(controller, "exportManager", exporter);
        Path file = Files.createTempFile(Path.of("target"), "media-type-", ".gpkg");
        byte[] bytes = {1, 2, 3};
        Files.write(file, bytes);
        when(manager.getGeoresourceFeatureCollection(eq("geo"), anyString(), same(dataStore))).thenReturn(collection);
        when(exporter.exportFeatureCollection(collection, "gpkg")).thenReturn(file.toFile());
        try (var database = mockStatic(DatabaseHelperUtil.class)) {
            database.when(DatabaseHelperUtil::getPostGisDataStore).thenReturn(dataStore);
            MockMvcBuilders.standaloneSetup(controller).build()
                    .perform(get("/management/public/georesources/geo/allFeatures/export")
                            .param("format", "gpkg").accept(MediaType.APPLICATION_OCTET_STREAM))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
                    .andExpect(header().string("Content-Disposition", "attachment; filename=kommonitor-export-geo.gpkg"))
                    .andExpect(content().bytes(bytes));
            verify(dataStore).dispose();
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/indicators/indicator/level", "/public/indicators/indicator/level",
            "/indicators/indicator/level/2024/1/1", "/public/indicators/indicator/level/2024/1/1",
            "/indicators/indicator/level/export", "/public/indicators/indicator/level/export",
            "/indicators/indicator/level/2024/1/1/export", "/public/indicators/indicator/level/2024/1/1/export",
            "/georesources/geo/2024/1/1/without-geometry", "/public/georesources/geo/2024/1/1/without-geometry",
            "/georesources/geo/2024/1/1", "/public/georesources/geo/2024/1/1",
            "/georesources/geo/allFeatures/export", "/public/georesources/geo/allFeatures/export",
            "/georesources/geo/2024/1/1/export", "/public/georesources/geo/2024/1/1/export",
            "/spatial-units/level/2024/1/1", "/public/spatial-units/level/2024/1/1"
    })
    void standardBinaryMediaTypeReachesTheFeatureOperation(String path) throws Exception {
        boolean publicRoute = path.startsWith("/public/");
        Class<?> type = path.contains("/indicators/")
                ? (publicRoute ? IndicatorsPublicController.class : IndicatorsController.class)
                : path.contains("/georesources/")
                ? (publicRoute ? GeorecourcesPublicController.class : GeoresourcesController.class)
                : (publicRoute ? SpatialUnitsPublicController.class : SpatialUnitsController.class);
        Object controller = mock(type, invocation -> invocation.getMethod().getReturnType() == ResponseEntity.class
                ? ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).body(new byte[]{1, 2, 3})
                : RETURNS_DEFAULTS.answer(invocation));
        MockMvcBuilders.standaloneSetup(controller).build()
                .perform(get("/management" + path).param("format", "gpkg").accept(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
    }
}
