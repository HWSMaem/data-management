package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import it.geosolutions.geoserver.rest.GeoServerRESTReader;

class LogicalPublicationTest {
    private MockEnvironment environment() {
        return new MockEnvironment().withProperty("ogc.enable_service_publication", "true")
                .withProperty("rest.url", "http://127.0.0.1:1/geoserver")
                .withProperty("rest.user", "synthetic").withProperty("rest.password", "synthetic")
                .withProperty("workspace", "kommonitor");
    }

    @Test void vectorResourcesHaveNoCoverageService() {
        assertNull(new GeoserverManager(environment()).getWcsUrl("stable_layer"));
    }

    @Test void tableNameAloneCannotAuthorizePublication() {
        var reader = mock(GeoServerRESTReader.class);
        try (var construction = mockConstruction(GeoServerCatalogClient.class, (manager, context) -> {
            when(manager.getReader()).thenReturn(reader);
        })) {
        assertThrows(Exception.class, () -> new GeoserverManager(environment())
                .publishDbLayerAsOgcService("stable_layer", "Title", null, ResourceTypeEnum.INDICATOR));
        }
    }

    @Test void serviceUrlsKeepTheirExistingNames() {
        var manager = new GeoserverManager(environment());
        assertEquals("http://127.0.0.1:1/geoserver/kommonitor/stable_layer/wms?service=WMS&request=GetCapabilities", manager.getWmsUrl("stable_layer"));
        assertEquals("http://127.0.0.1:1/geoserver/kommonitor/stable_layer/wfs?service=WFS&request=GetCapabilities", manager.getWfsUrl("stable_layer"));
    }

    @Test void advertisedUrlsCanUseThePublicProxyInsteadOfTheRestOrigin() {
        var manager = new GeoserverManager(environment().withProperty("ogc.public_base_url", "/geoserver/"));
        assertEquals("/geoserver/kommonitor/stable_layer/wms?service=WMS&request=GetCapabilities",
                manager.getWmsUrl("stable_layer"));
        assertEquals("/geoserver/kommonitor/stable_layer/wfs?service=WFS&request=GetCapabilities",
                manager.getWfsUrl("stable_layer"));
    }

    @Test void aProtectedLinkRequiresAnActiveCatalogLayerWithTheExactNonPublicJoin() throws Exception {
        var reader = mock(GeoServerRESTReader.class);
        var store = mock(it.geosolutions.geoserver.rest.decoder.RESTDataStore.class);
        var layer = mock(it.geosolutions.geoserver.rest.decoder.RESTLayer.class);
        var feature = mock(GeoServerCatalogClient.BoundFeatureType.class);
        String name = "stable_layer";
        String storeName = LogicalOgcPublisher.storeName(name);
        String base = "http://api:8085/management";
        var binding = new HashMap<>(Map.of(
                "dbtype", "kommonitor-http", "typeName", name, "baseUrl", base, "resourceType", "INDICATOR",
                "resourceId", "indicator", "spatialUnitId", "district", "publicResource", "false"));
        when(reader.getDatastore("kommonitor", storeName)).thenReturn(store);
        when(store.isEnabled()).thenReturn(true);
        when(store.getConnectionParameters()).thenReturn(binding);
        when(reader.getLayer("kommonitor", name)).thenReturn(layer);
        when(layer.getEnabled()).thenReturn(false);
        when(layer.getDefaultStyle()).thenReturn("polygon");
        when(feature.getNativeName()).thenReturn(name);
        when(feature.isEnabled()).thenReturn(true);
        var manager = new GeoserverManager(environment().withProperty("ogc.dm.management_base_url", base));
        var identity = new LogicalOgcResource(ResourceTypeEnum.INDICATOR, "indicator", "district", false);
        try (var construction = mockConstruction(GeoServerCatalogClient.class, (rest, context) -> {
            when(rest.getReader()).thenReturn(reader);
            when(rest.getBoundFeatureType(layer, "kommonitor", storeName, name)).thenReturn(feature);
        })) {
            assertEquals("polygon", manager.getVerifiedLogicalLayerStyle(name, identity));
            when(layer.getDefaultStyle()).thenReturn("generic");
            assertEquals("generic", manager.getVerifiedLogicalLayerStyle(name, identity));
            when(layer.getDefaultStyle()).thenReturn("custom-style");
            assertNull(manager.getVerifiedLogicalLayerStyle(name, identity));
            when(layer.getDefaultStyle()).thenReturn("generic");
            binding.put("publicResource", "true");
            assertNull(manager.getVerifiedLogicalLayerStyle(name, identity));
            binding.put("publicResource", "false");
            binding.put("spatialUnitId", "wrong-district");
            assertNull(manager.getVerifiedLogicalLayerStyle(name, identity));
            binding.put("spatialUnitId", "district");
            when(feature.isEnabled()).thenReturn(false);
            assertNull(manager.getVerifiedLogicalLayerStyle(name, identity));
            when(feature.isEnabled()).thenReturn(true);
            when(store.isEnabled()).thenReturn(false);
            assertNull(manager.getVerifiedLogicalLayerStyle(name, identity));
        }
    }

    @Test void logicalUnpublishRemovesOnlyItsVerifiedSingleResourceStore() throws Exception {
        var reader=mock(GeoServerRESTReader.class);
        var publisher=mock(it.geosolutions.geoserver.rest.GeoServerRESTPublisher.class);
        String store=LogicalOgcPublisher.storeName("stable_layer");
        var decoded=mock(it.geosolutions.geoserver.rest.decoder.RESTDataStore.class);
        when(decoded.getConnectionParameters()).thenReturn(java.util.Map.of("dbtype","kommonitor-http","typeName","stable_layer","resourceType","INDICATOR"));
        when(reader.existsWorkspace("kommonitor")).thenReturn(true);
        when(reader.getDatastore("kommonitor",store)).thenReturn(decoded);
        when(reader.existsFeatureType("kommonitor",store,"stable_layer")).thenReturn(true);
        when(publisher.unpublishFeatureType("kommonitor",store,"stable_layer")).thenReturn(true);
        when(publisher.removeDatastore("kommonitor",store)).thenReturn(true);
        try(var construction=mockConstruction(GeoServerCatalogClient.class,(manager,context)->{
            when(manager.getReader()).thenReturn(reader);when(manager.getPublisher()).thenReturn(publisher);
        })) {
            assertTrue(new GeoserverManager(environment()).unpublishDbLayer("stable_layer",ResourceTypeEnum.INDICATOR));
            verify(publisher).removeDatastore("kommonitor",store);
            when(publisher.removeDatastore("kommonitor",store)).thenReturn(false);
            assertThrows(Exception.class,()->new GeoserverManager(environment()).unpublishDbLayer("stable_layer",ResourceTypeEnum.INDICATOR));
            clearInvocations(publisher);
            when(reader.existsWorkspace("kommonitor")).thenReturn(false);
            assertThrows(java.io.IOException.class,
                    () -> new GeoserverManager(environment()).unpublishDbLayer("stable_layer", ResourceTypeEnum.INDICATOR));
            verifyNoInteractions(publisher);
        }
    }

    @Test void disabledPublicationAndIndependentConfigurationDoNotInventServices() throws Exception {
        var active=new GeoserverManager(environment());
        var disabled=new GeoserverManager(environment().withProperty("ogc.enable_service_publication","false"));
        assertFalse(disabled.publishLogicalLayer(null,null,null,null));
        assertEquals("",disabled.getWmsUrl("stable_layer"));
        assertTrue(active.getWmsUrl("stable_layer").contains("stable_layer/wms"));
        assertNull(disabled.getWcsUrl("stable_layer"));
    }
}
