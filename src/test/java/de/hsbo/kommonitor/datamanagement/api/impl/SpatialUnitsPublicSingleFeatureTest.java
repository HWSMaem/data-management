package de.hsbo.kommonitor.datamanagement.api.impl;

import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SpatialUnitsPublicSingleFeatureTest {
    private static final String JSON = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"properties\":{\"ID\":\"area\"},\"geometry\":null}]}";

    @ParameterizedTest
    @CsvSource({"true,false", "true,true", "false,false", "false,true", "null,false", "null,true", "missing,false", "missing,true"})
    void singleRoutesBindDistinctIdsAndRespectPublicVisibility(String visibility, boolean record) throws Exception {
        var repository = mock(SpatialUnitsMetadataRepository.class);
        var manager = new SpatialUnitsManager();
        ReflectionTestUtils.setField(manager, "spatialUnitsMetadataRepo", repository);
        ReflectionTestUtils.setField(manager, "spatialAccessGrants", mock(SpatialAccessGrantRepository.class));
        when(repository.existsByDatasetId("level")).thenReturn(!visibility.equals("missing"));
        var metadata = new MetadataSpatialUnitsEntity();
        ReflectionTestUtils.setField(metadata, "datasetId", "level");
        metadata.setDbTableName("areas");
        ReflectionTestUtils.setField(metadata, "isPublic", visibility.equals("null") ? null : Boolean.valueOf(visibility));
        when(repository.findByDatasetId("level")).thenReturn(metadata);
        var controller = new SpatialUnitsPublicController(new ObjectMapper(), new MockHttpServletRequest());
        ReflectionTestUtils.setField(controller, "spatialUnitsManager", manager);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        try (var features = mockStatic(SpatialFeatureDatabaseHandler.class)) {
            features.when(() -> SpatialFeatureDatabaseHandler.getSingleFeatureRecordsByFeatureId(
                    eq("areas"), eq("area"), eq("original"), any())).thenReturn(JSON);
            features.when(() -> SpatialFeatureDatabaseHandler.getSingleFeatureRecordByRecordId(
                    eq("areas"), eq("area"), eq("17"), eq("original"), any())).thenReturn(JSON);
            var result = mvc.perform(get("/management/public/spatial-units/level/singleFeature/area"
                    + (record ? "/singleFeatureRecord/17" : "")).accept("*/*"));
            if (visibility.equals("true")) {
                result.andExpect(status().isOk()).andExpect(content().json(JSON));
            } else {
                result.andExpect(status().isNotFound());
                features.verifyNoInteractions();
            }
        }
    }
}
