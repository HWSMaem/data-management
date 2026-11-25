package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import it.geosolutions.geoserver.rest.GeoServerRESTManager;
import it.geosolutions.geoserver.rest.GeoServerRESTPublisher;
import it.geosolutions.geoserver.rest.GeoServerRESTReader;
import it.geosolutions.geoserver.rest.encoder.GSLayerEncoder;
import it.geosolutions.geoserver.rest.encoder.GSResourceEncoder.ProjectionPolicy;
import it.geosolutions.geoserver.rest.encoder.feature.GSFeatureTypeEncoder;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.data.DataUtilities;
import org.geotools.referencing.CRS;
import org.locationtech.jts.geom.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Bounded deterministic catalog reconciliation. No feature read or grant evaluation. */
final class LogicalOgcPublisher {
    private static final String POINT_STYLE = "point";
    private static final String LINE_STYLE = "line";
    private static final String POLYGON_STYLE = "polygon";
    private static final String GENERIC_STYLE = "generic";
    private static final Set<String> STANDARD_STYLES = Set.of(POINT_STYLE, LINE_STYLE, POLYGON_STYLE, GENERIC_STYLE);

    private LogicalOgcPublisher() { }

    static String storeName(String layer) {
        return "kommonitor_http_" + LogicalOgcResource.requireSegment(layer);
    }

    static boolean matchesBinding(Map<String,String> binding, String base, String layer, LogicalOgcResource resource) {
        return KommonitorHttpStoreEncoder.TYPE.equals(binding.get("dbtype"))
                && layer.equals(binding.get("typeName"))
                && resource.resourceType().name().equals(binding.get("resourceType"))
                && resource.resourceId().equals(binding.get("resourceId"))
                && Objects.equals(resource.spatialUnitId(), binding.get("spatialUnitId"))
                && Boolean.toString(resource.publicResource()).equals(binding.get("publicResource"))
                && base.replaceAll("/+$", "").equals(binding.get("baseUrl"));
    }

    private record Removal(String storeName, boolean layer, boolean feature) {}

    static boolean verifyPrivateRemoval(GeoServerRESTReader reader, String base, String workspace, String view,
            LogicalOgcResource resource) throws IOException {
        return inspectPrivateRemoval(reader, base, workspace, view, resource) != null;
    }

    static void removePrivate(GeoServerRESTManager manager, String base, String workspace, String view,
            LogicalOgcResource resource) throws IOException {
        var reader = manager.getReader();
        var removal = inspectPrivateRemoval(reader, base, workspace, view, resource);
        if (removal == null) return;
        var publisher = manager.getPublisher();
        if (removal.layer()) require(publisher.removeLayer(workspace, view), "Private layer removal failed");
        if (removal.feature() && reader.existsFeatureType(workspace, removal.storeName(), view))
            require(publisher.unpublishFeatureType(workspace, removal.storeName(), view), "Private feature type removal failed");
        require(publisher.removeDatastore(workspace, removal.storeName(), false), "Private datastore removal failed");
        require(inspectPrivateRemoval(reader, base, workspace, view, resource) == null,
                "Private publication remains after removal");
    }

    private static Removal inspectPrivateRemoval(GeoServerRESTReader reader, String base, String workspace, String view,
            LogicalOgcResource resource) throws IOException {
        LogicalOgcResource.requireSegment(workspace);
        require(resource.resourceType() == ResourceTypeEnum.INDICATOR
                && !resource.publicResource(), "Private indicator binding required");
        String storeName = storeName(view);
        require(reader.existsWorkspace(workspace), "Configured OGC workspace unavailable");
        var stores = reader.getDatastores(workspace);
        var layers = reader.getLayers();
        var features = reader.getFeatureTypes(workspace);
        require(stores != null && layers != null && features != null, "OGC catalog inventory unavailable");

        var store = reader.getDatastore(workspace, storeName);
        var layer = reader.getLayer(workspace, view);
        boolean featureListed = features.getNames().contains(view) || features.getNames().contains(workspace + ":" + view);
        boolean layerListed = layers.getNames().contains(view) || layers.getNames().contains(workspace + ":" + view);
        require(stores.getNames().contains(storeName) == (store != null) && layerListed == (layer != null),
                "Inconsistent OGC catalog inventory");
        if (store == null) {
            require(layer == null && !featureListed, "Unbound private-result publication");
            return null;
        }

        var namespace = reader.getNamespace(workspace);
        var binding = store.getConnectionParameters();
        require(namespace != null && namespace.getURI() != null && namespace.getURI().toString().equals(binding.get("namespace"))
                && matchesBinding(binding, base, view, resource), "Conflicting private datastore binding");
        boolean feature = reader.existsFeatureType(workspace, storeName, view);
        require(feature == featureListed, "Conflicting private feature type binding");
        if (layer != null) {
            var nativeFeature = reader.getFeatureType(layer);
            require(feature && nativeFeature != null && storeName.equals(nativeFeature.getStoreName())
                    && view.equals(nativeFeature.getNativeName()), "Conflicting private layer binding");
        }
        return new Removal(storeName, layer != null, feature);
    }

    static Map<String, String> parameters(String base, String namespace, String layer,
            LogicalOgcResource resource, SimpleFeatureType schema) throws Exception {
        LogicalOgcResource.requireSegment(layer);
        URI url = URI.create(base);
        if (!("http".equals(url.getScheme()) || "https".equals(url.getScheme()))
                || url.getHost() == null || url.getUserInfo() != null || url.getRawQuery() != null
                || url.getRawFragment() != null || !url.getPath().replaceAll("/+$", "").endsWith("/management"))
            throw new IllegalArgumentException("Invalid configured DM management base URL");
        if (namespace == null || namespace.isBlank() || !URI.create(namespace).isAbsolute())
            throw new IllegalArgumentException("Invalid existing workspace namespace");
        if (schema == null || schema.getGeometryDescriptor() == null || schema.getCoordinateReferenceSystem() == null)
            throw new IllegalArgumentException("Native geometry schema and CRS required");
        Integer epsg = CRS.lookupEpsgCode(schema.getCoordinateReferenceSystem(), true);
        if (epsg == null) throw new IllegalArgumentException("Native CRS requires an EPSG identifier");
        String crs = "EPSG:" + epsg;
        String spec = DataUtilities.encodeType(schema);
        // O1 reconstructs precisely this descriptor; reject lossy CRS serialization now.
        var decoded = DataUtilities.createType(namespace, layer, spec);
        if (decoded.getCoordinateReferenceSystem() == null
                || !CRS.equalsIgnoreMetadata(CRS.decode(crs), decoded.getCoordinateReferenceSystem()))
            throw new IllegalArgumentException("Native descriptor CRS does not roundtrip");
        Map<String, String> result = new LinkedHashMap<>();
        result.put("dbtype", KommonitorHttpStoreEncoder.TYPE);
        result.put("baseUrl", url.toASCIIString().replaceAll("/+$", ""));
        result.put("typeName", layer);
        result.put("namespace", namespace);
        result.put("resourceType", resource.resourceType().name());
        result.put("resourceId", resource.resourceId());
        if (resource.spatialUnitId() != null) result.put("spatialUnitId", resource.spatialUnitId());
        result.put("publicResource", Boolean.toString(resource.publicResource()));
        result.put("nativeSpec", spec);
        result.put("nativeCrs", crs);
        result.put("readMode", "UNDATED");
        return Map.copyOf(result);
    }

    static String standardStyle(SimpleFeatureType schema) {
        Class<?> geometry = schema.getGeometryDescriptor().getType().getBinding();
        if (Point.class.isAssignableFrom(geometry) || MultiPoint.class.isAssignableFrom(geometry)) return POINT_STYLE;
        if (LineString.class.isAssignableFrom(geometry) || MultiLineString.class.isAssignableFrom(geometry)) return LINE_STYLE;
        if (Polygon.class.isAssignableFrom(geometry) || MultiPolygon.class.isAssignableFrom(geometry)) return POLYGON_STYLE;
        if (geometry == Geometry.class) return GENERIC_STYLE;
        throw new IllegalArgumentException("No data-independent standard style for native geometry");
    }

    static boolean isStandardStyle(String style) {
        return style != null && STANDARD_STYLES.contains(style);
    }

    static GSFeatureTypeEncoder featureDefinition(String layer, String title, String nativeCrs) {
        var feature = new GSFeatureTypeEncoder();
        feature.setName(layer);
        feature.setNativeName(layer);
        feature.setTitle(title);
        feature.setSRS(nativeCrs);
        feature.setNativeCRS(nativeCrs);
        feature.setProjectionPolicy(ProjectionPolicy.NONE);
        feature.setEnabled(true);
        // Supply both catalog placeholders so GeoServer does not attempt a datastore
        // read outside OWS. CatalogProjection supplies authorized bounds at request time.
        feature.setNativeBoundingBox(0, 0, 0, 0, nativeCrs);
        feature.setLatLonBoundingBox(0, 0, 0, 0, "EPSG:4326");
        return feature;
    }

    static void publish(GeoServerRESTManager manager, String base, String workspace,
            String layer, String title, LogicalOgcResource resource, SimpleFeatureType schema) throws Exception {
        // A caller must complete all data transactions and private leases before entering.
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("OGC publication requires completed data transaction and lease release");
        LogicalOgcResource.requireSegment(workspace);
        var reader = manager.getReader();
        var publisher = manager.getPublisher();
        // GeoServer 3 does not serve the REST root used by existGeoserver().
        require(reader.existsWorkspace(workspace), "Configured OGC workspace unavailable");
        var namespace = reader.getNamespace(workspace);
        require(namespace != null && namespace.getURI() != null, "Configured OGC namespace missing");
        var parameters = parameters(base, namespace.getURI().toString(), layer, resource, schema);
        String style = standardStyle(schema);
        require(reader.existsStyle(style), "Required standard OGC style missing");
        String store = storeName(layer);
        var currentLayer = reader.getLayer(workspace, layer);
        if (currentLayer != null) {
            var feature = reader.getFeatureType(currentLayer);
            // No automatic adoption or restoration of a direct database/unknown layer.
            if (feature == null || !store.equals(feature.getStoreName())) {
                GSLayerEncoder disabled = new GSLayerEncoder(); disabled.setEnabled(false);
                require(publisher.configureLayer(workspace, layer, disabled), "Conflicting OGC layer could not be disabled");
                throw new IOException("Conflicting OGC layer disabled; explicit catalog migration required");
            }
        }
        var existing = reader.getDatastore(workspace, store);
        if (existing != null) {
            require(KommonitorHttpStoreEncoder.TYPE.equals(existing.getConnectionParameters().get("dbtype")),
                    "Conflicting OGC datastore binding");
            for (String key : new String[]{"resourceType", "resourceId", "spatialUnitId", "typeName", "baseUrl", "namespace"})
                require(java.util.Objects.equals(parameters.get(key), existing.getConnectionParameters().get(key)),
                        "Conflicting OGC logical identity");
        }
        boolean touched = false;
        try {
            var disabledStore = new KommonitorHttpStoreEncoder(store, parameters, false);
            touched = true;
            require(existing == null ? manager.getStoreManager().create(workspace, disabledStore)
                    : manager.getStoreManager().update(workspace, disabledStore), "OGC datastore reconciliation failed");
            // Rebuild only the feature type in the known one-resource HTTP store.
            if (reader.existsFeatureType(workspace, store, layer))
                require(publisher.unpublishFeatureType(workspace, store, layer), "OGC feature type removal failed");
            if (reader.existsLayer(workspace, layer))
                require(publisher.removeLayer(workspace, layer), "OGC layer removal failed");
            var feature = featureDefinition(layer, title, parameters.get("nativeCrs"));
            GSLayerEncoder encodedLayer = new GSLayerEncoder();
            encodedLayer.setDefaultStyle(style); encodedLayer.setEnabled(false);
            require(publisher.publishDBLayer(workspace, store, feature, encodedLayer), "OGC feature type publication failed");
            var actualStore = reader.getDatastore(workspace, store);
            require(actualStore != null && parameters.equals(actualStore.getConnectionParameters()), "OGC datastore verification failed");
            var actualLayer = reader.getLayer(workspace, layer);
            var actualFeature = actualLayer == null ? null : reader.getFeatureType(actualLayer);
            require(actualFeature != null && store.equals(actualFeature.getStoreName())
                    && layer.equals(actualFeature.getNativeName()) && style.equals(actualLayer.getDefaultStyle()),
                    "OGC layer verification failed");
            require(manager.getStoreManager().update(workspace, new KommonitorHttpStoreEncoder(store, parameters, true)),
                    "OGC datastore activation failed");
            encodedLayer.setEnabled(true);
            require(publisher.configureLayer(workspace, layer, encodedLayer), "OGC layer activation failed");
            var activeStore = reader.getDatastore(workspace, store);
            var activeLayer = reader.getLayer(workspace, layer);
            require(activeStore != null && activeStore.isEnabled() && parameters.equals(activeStore.getConnectionParameters())
                    && activeLayer != null && activeLayer.getEnabled(), "OGC activation verification failed");
        } catch (Exception failure) {
            if (touched) {
                // An uncertain REST outcome must remain closed, never restored to PostGIS.
                GSLayerEncoder disabled = new GSLayerEncoder(); disabled.setEnabled(false);
                try { require(publisher.configureLayer(workspace, layer, disabled), "OGC cleanup layer disable failed"); }
                catch (Exception cleanup) { failure.addSuppressed(cleanup); }
                try { require(manager.getStoreManager().update(workspace,
                        new KommonitorHttpStoreEncoder(store, parameters, false)), "OGC cleanup store disable failed"); }
                catch (Exception cleanup) { failure.addSuppressed(cleanup); }
            }
            throw failure;
        }
    }

    private static void require(boolean result, String message) throws IOException {
        if (!result) throw new IOException(message);
    }
}
