package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import it.geosolutions.geoserver.rest.*;
import it.geosolutions.geoserver.rest.decoder.*;
import it.geosolutions.geoserver.rest.encoder.*;
import it.geosolutions.geoserver.rest.manager.GeoServerRESTStoreManager;
import java.net.URI;
import java.util.*;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.data.DataUtilities;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LogicalOgcPublisherTest {
    static final String BASE = "http://api:8085/management";
    static final String NAMESPACE = "https://synthetic.invalid/kommonitor";
    static final String LAYER = "INDICATOR_42_VIEW";
    static final String STORE = LogicalOgcPublisher.storeName(LAYER);

    private SimpleFeatureType schema() throws Exception {
        return DataUtilities.createType(NAMESPACE, LAYER,
                "*geometry:Polygon:srid=25832,ID:String,validStartDate:Date,DATE_2020-01-01:Double");
    }
    private LogicalOgcResource indicator() {
        return new LogicalOgcResource(ResourceTypeEnum.INDICATOR, "indicator-id", "spatial-id", false);
    }

    @Test void allResourceBindingsRoundtripTheirNativeSchemaWithoutFeatures() throws Exception {
        for (var type : ResourceTypeEnum.values()) {
            var resource = new LogicalOgcResource(type, "logical-id", type == ResourceTypeEnum.INDICATOR ? "exact-spatial-id" : null, true);
            var parameters = LogicalOgcPublisher.parameters(BASE, NAMESPACE, LAYER, resource, schema());
            assertEquals(type.name(), parameters.get("resourceType"));
            assertEquals("logical-id", parameters.get("resourceId"));
            assertEquals("true", parameters.get("publicResource"));
            assertEquals(type == ResourceTypeEnum.INDICATOR ? "exact-spatial-id" : null, parameters.get("spatialUnitId"));
            assertEquals("EPSG:25832", parameters.get("nativeCrs"));
            var decoded = DataUtilities.createType(NAMESPACE, LAYER, parameters.get("nativeSpec"));
            assertEquals(schema().getAttributeCount(), decoded.getAttributeCount());
            assertEquals(Date.class, decoded.getDescriptor("validStartDate").getType().getBinding());
            assertEquals(Double.class, decoded.getDescriptor("DATE_2020-01-01").getType().getBinding());
            assertEquals("geometry", decoded.getGeometryDescriptor().getLocalName());
            String xml = new KommonitorHttpStoreEncoder(STORE, parameters, false).toString();
            assertTrue(xml.contains("kommonitor-http"));
            assertFalse(xml.contains("password")); assertFalse(xml.contains("postgis"));
            assertFalse(xml.contains("user")); assertFalse(xml.contains("token"));
            for (var entry : parameters.entrySet()) {
                var root = new KommonitorHttpStoreEncoder(STORE, parameters, false).getRoot();
                assertTrue(((List<org.jdom.Element>)root.getChild("connectionParameters").getChildren("entry"))
                        .stream().anyMatch(e -> entry.getKey().equals(e.getAttributeValue("key")) && entry.getValue().equals(e.getText())));
            }
        }
    }

    @Test void badIdentityBaseAndSchemaFailBeforeCatalogMutation() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new LogicalOgcResource(ResourceTypeEnum.INDICATOR,"id",null,false));
        assertThrows(IllegalArgumentException.class, () -> new LogicalOgcResource(ResourceTypeEnum.GEORESOURCE,"../id",null,false));
        assertThrows(IllegalArgumentException.class, () -> new LogicalOgcResource(ResourceTypeEnum.SPATIAL_UNIT,"id","extra",false));
        for (String base : List.of("http://user:password@api/management", "http://api/management?token=x", "http://api/management#x", "file:///management", "http://api/other"))
            assertThrows(IllegalArgumentException.class, () -> LogicalOgcPublisher.parameters(base,NAMESPACE,LAYER,indicator(),schema()));
        assertThrows(IllegalArgumentException.class, () -> LogicalOgcPublisher.parameters(BASE,NAMESPACE,LAYER,indicator(),DataUtilities.createType("empty","ID:String")));
    }

    @Test void geometryStylesAndSchemaRefreshUseOnlyDescriptors() throws Exception {
        for (String geometry : List.of("Point","MultiPoint","LineString","MultiLineString","Polygon","MultiPolygon")) {
            var type = DataUtilities.createType("native", "*g:"+geometry+":srid=4326,ID:String");
            String expected = geometry.contains("Point") ? "point" : geometry.contains("Line") ? "line" : "polygon";
            assertEquals(expected,LogicalOgcPublisher.standardStyle(type));
        }
        var generic = DataUtilities.createType("native", "*g:Geometry:srid=4326,ID:String");
        assertEquals("generic", LogicalOgcPublisher.standardStyle(generic));
        var collection = DataUtilities.createType("native", "*g:GeometryCollection:srid=4326,ID:String");
        assertThrows(IllegalArgumentException.class, () -> LogicalOgcPublisher.standardStyle(collection));
        var changed = DataUtilities.createType("native", "*geometry:Polygon:srid=25832,ID:String,DATE_2021-01-01:Double");
        var params = LogicalOgcPublisher.parameters(BASE,NAMESPACE,LAYER,indicator(),changed);
        assertTrue(params.get("nativeSpec").contains("DATE_2021-01-01"));
        assertFalse(params.get("nativeSpec").contains("DATE_2020-01-01"));
    }

    @Test void availableWorkspaceSupportsPublicationAndRetryWithoutRestRootProbe() throws Exception {
        var fixture = new Catalog();
        fixture.publish(); fixture.publish();
        assertTrue(fixture.storeEnabled); assertTrue(fixture.layerEnabled);
        assertEquals("indicator-id", fixture.parameters.get("resourceId"));
        assertEquals("spatial-id", fixture.parameters.get("spatialUnitId"));
        verify(fixture.stores,times(1)).create(eq("kommonitor"),any());
        verify(fixture.publisher,times(2)).publishDBLayer(eq("kommonitor"),eq(STORE),argThat(f -> LAYER.equals(f.getNativeName()) && LAYER.equals(f.getName())),any());
    }

    @Test void partialPublicationFailureDisablesBothAndIdenticalRetrySucceeds() throws Exception {
        var fixture = new Catalog(); fixture.partialFailure = true;
        assertThrows(Exception.class, fixture::publish);
        assertFalse(fixture.storeEnabled); assertFalse(fixture.layerEnabled);
        fixture.partialFailure = false; fixture.publish();
        assertTrue(fixture.storeEnabled); assertTrue(fixture.layerEnabled);
    }

    @Test void activationVerifiesTheFeatureTypeWhenLayerXmlOmitsItsStatus() throws Exception {
        var fixture = new Catalog();
        when(fixture.layer.getEnabled()).thenReturn(false);
        fixture.publish();
        assertTrue(fixture.storeEnabled);
        when(fixture.feature.isEnabled()).thenReturn(false);
        assertThrows(java.io.IOException.class, fixture::publish);
        assertFalse(fixture.storeEnabled);
    }

    @Test void unreachableCatalogFalseStoreAndMissingStyleAreErrors() throws Exception {
        var fixture = new Catalog(); when(fixture.reader.existsWorkspace("kommonitor")).thenReturn(false);
        assertThrows(Exception.class,fixture::publish); verifyNoInteractions(fixture.stores,fixture.publisher);
        fixture = new Catalog(); when(fixture.reader.existsStyle("polygon")).thenReturn(false);
        assertThrows(Exception.class,fixture::publish); verifyNoInteractions(fixture.stores,fixture.publisher);
        fixture = new Catalog(); when(fixture.stores.create(anyString(),any())).thenReturn(false);
        assertThrows(Exception.class,fixture::publish); assertFalse(fixture.storeEnabled); assertFalse(fixture.layerEnabled);
    }

    @Test void unboundLegacyLayerRequiresOperatorMigrationBeforeAnyMutation() throws Exception {
        var fixture = new Catalog(); fixture.layerPresent = true; fixture.layerEnabled = true;
        when(fixture.manager.getBoundFeatureType(fixture.layer, "kommonitor", STORE, LAYER)).thenReturn(null);
        assertThrows(Exception.class,fixture::publish);
        verifyNoInteractions(fixture.publisher, fixture.stores);
    }

    @Test void failedActivationRemovalAndVerificationLeaveCatalogClosed() throws Exception {
        var fixture=new Catalog();
        when(fixture.publisher.configureLayer(anyString(),anyString(),any())).thenReturn(false);
        assertThrows(Exception.class,fixture::publish);assertFalse(fixture.storeEnabled);
        fixture=new Catalog(); fixture.publish();
        when(fixture.publisher.unpublishFeatureType(anyString(),anyString(),anyString())).thenReturn(false);
        assertThrows(Exception.class,fixture::publish);assertFalse(fixture.storeEnabled);assertFalse(fixture.layerEnabled);
        fixture=new Catalog();
        when(fixture.stores.update(anyString(),any())).thenReturn(false);
        assertThrows(Exception.class,fixture::publish);assertFalse(fixture.storeEnabled);assertFalse(fixture.layerEnabled);
        fixture=new Catalog();when(fixture.feature.getNativeName()).thenReturn("foreign");
        assertThrows(Exception.class,fixture::publish);assertFalse(fixture.storeEnabled);assertFalse(fixture.layerEnabled);
    }

    @Test void publicationCannotRunInsideUncompletedTransaction() throws Exception {
        var fixture = new Catalog();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try { assertThrows(IllegalStateException.class,fixture::publish); }
        finally { TransactionSynchronizationManager.setActualTransactionActive(false); }
        verifyNoInteractions(fixture.reader,fixture.publisher,fixture.stores);
    }

    @Test void guardedRemovalRechecksIdentityAndRemovesLayerFeatureAndStoreWithoutRecursion() throws Exception {
        var fixture = new Catalog();
        fixture.publish();
        var featurePresent = removalInventory(fixture);
        doAnswer(call -> {
            featurePresent.set(false);
            return true;
        }).when(fixture.publisher).unpublishFeatureType("kommonitor", STORE, LAYER);
        when(fixture.publisher.removeDatastore("kommonitor", STORE, false)).thenAnswer(call -> {
            fixture.parameters = null;
            return true;
        });
        assertTrue(LogicalOgcPublisher.verifyPrivateRemoval(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        clearInvocations(fixture.publisher);
        LogicalOgcPublisher.removePrivate(fixture.manager, BASE, "kommonitor", LAYER, indicator());
        var order = inOrder(fixture.publisher);
        order.verify(fixture.publisher).removeLayer("kommonitor", LAYER);
        order.verify(fixture.publisher).unpublishFeatureType("kommonitor", STORE, LAYER);
        order.verify(fixture.publisher).removeDatastore("kommonitor", STORE, false);
        assertFalse(LogicalOgcPublisher.verifyPrivateRemoval(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        clearInvocations(fixture.publisher);
        LogicalOgcPublisher.removePrivate(fixture.manager, BASE, "kommonitor", LAYER, indicator());
        verifyNoInteractions(fixture.publisher);
    }

    @Test void privateRemovalDoesNotTouchUnknownOrDirectCatalogObjects() throws Exception {
        var fixture = new Catalog();
        fixture.publish();
        removalInventory(fixture);
        clearInvocations(fixture.publisher);
        fixture.parameters.put("resourceId", "foreign");
        assertThrows(java.io.IOException.class,
                () -> LogicalOgcPublisher.removePrivate(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        fixture.parameters = null; // same published name in a direct or unknown store
        assertThrows(java.io.IOException.class,
                () -> LogicalOgcPublisher.removePrivate(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        when(fixture.reader.getLayers()).thenReturn(null);
        assertThrows(java.io.IOException.class,
                () -> LogicalOgcPublisher.verifyPrivateRemoval(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        verifyNoInteractions(fixture.publisher);
    }

    @Test void privateRemovalFailsClosedIfWorkspaceIsUnavailable() throws Exception {
        var fixture = new Catalog();
        when(fixture.reader.existsWorkspace("kommonitor")).thenReturn(false);
        assertThrows(java.io.IOException.class,
                () -> LogicalOgcPublisher.removePrivate(fixture.manager, BASE, "kommonitor", LAYER, indicator()));
        verify(fixture.reader, never()).getDatastores("kommonitor");
        verifyNoInteractions(fixture.publisher);
    }

    private java.util.concurrent.atomic.AtomicBoolean removalInventory(Catalog fixture) {
        var featurePresent = new java.util.concurrent.atomic.AtomicBoolean(fixture.layerPresent);
        var stores = mock(RESTDataStoreList.class);
        var layers = mock(RESTLayerList.class);
        var features = mock(RESTFeatureTypeList.class);
        when(stores.getNames()).thenAnswer(call -> fixture.parameters == null ? List.of() : List.of(STORE));
        when(layers.getNames()).thenAnswer(call -> fixture.layerPresent ? List.of("kommonitor:" + LAYER) : List.of());
        when(features.getNames()).thenAnswer(call -> featurePresent.get() ? List.of(LAYER) : List.of());
        when(fixture.reader.getDatastores("kommonitor")).thenReturn(stores);
        when(fixture.reader.getLayers()).thenReturn(layers);
        when(fixture.reader.getFeatureTypes("kommonitor")).thenReturn(features);
        when(fixture.reader.existsFeatureType("kommonitor", STORE, LAYER)).thenAnswer(call -> featurePresent.get());
        return featurePresent;
    }

    @Test void realManagerSerializesHttpStoreAndNativeLayerThroughExistingRestClient() throws Exception {
        var requests = new ArrayList<String>();
        var bodies = new ArrayList<String>();
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod()+" "+exchange.getRequestURI().getPath());
            bodies.add(new String(exchange.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            byte[] response="ok".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(exchange.getRequestMethod().equals("POST")?201:200,response.length);
            exchange.getResponseBody().write(response); exchange.close();
        });
        server.start();
        try {
            var manager = new GeoServerRESTManager(new java.net.URL("http://127.0.0.1:"+server.getAddress().getPort()+"/geoserver"),"synthetic","synthetic");
            var params=LogicalOgcPublisher.parameters(BASE,NAMESPACE,LAYER,indicator(),schema());
            assertTrue(manager.getStoreManager().create("kommonitor",new KommonitorHttpStoreEncoder(STORE,params,false)));
            var feature = LogicalOgcPublisher.featureDefinition(LAYER, "Title & <safe>", params.get("nativeCrs"));
            var layer=new GSLayerEncoder();layer.setDefaultStyle("polygon");layer.setEnabled(false);
            assertTrue(manager.getPublisher().publishDBLayer("kommonitor",STORE,feature,layer));
            assertTrue(manager.getStoreManager().update("kommonitor", new KommonitorHttpStoreEncoder(STORE, params, true)));
            assertEquals(4,requests.size());
            assertTrue(requests.get(0).startsWith("POST /geoserver/rest/workspaces/kommonitor/datastores"));
            assertTrue(requests.get(1).contains(STORE+"/featuretypes"));
            assertTrue(requests.get(2).startsWith("PUT /geoserver/rest/layers/"));
            assertTrue(bodies.get(0).contains("kommonitor-http")); assertFalse(bodies.get(0).contains("password"));
            assertEquals("PUT /geoserver/rest/workspaces/kommonitor/datastores/" + STORE + ".xml", requests.get(3));
            assertTrue(bodies.get(0).contains("<dataStore>"));
            assertTrue(bodies.get(0).contains("<name>" + STORE + "</name>"));
            assertTrue(bodies.get(1).contains("<nativeName>"+LAYER+"</nativeName>"));
            assertTrue(bodies.get(1).contains("Title &amp; &lt;safe&gt;"));
            var featureBody = new org.jdom.input.SAXBuilder().build(new java.io.StringReader(bodies.get(1))).getRootElement();
            for (var expected : Map.of("nativeBoundingBox", "EPSG:25832", "latLonBoundingBox", "EPSG:4326").entrySet()) {
                var box = featureBody.getChild(expected.getKey());
                assertNotNull(box, expected.getKey());
                assertEquals(expected.getValue(), box.getChildText("crs"));
                for (String axis : List.of("minx", "miny", "maxx", "maxy")) {
                    assertEquals("0.0", box.getChildText(axis));
                }
            }
            assertTrue(bodies.get(2).contains("<enabled>false</enabled>"));
            assertTrue(bodies.get(3).contains("<name>" + STORE + "</name>"));
            assertTrue(bodies.get(3).contains("<enabled>true</enabled>"));
        } finally { server.stop(0); }
    }

    @Test void featureTypeReadUsesPrivateRestAndChecksTheLayerResourceIdentity() throws Exception {
        var remoteCalls = new java.util.concurrent.atomic.AtomicInteger();
        var privateCalls = new java.util.concurrent.atomic.AtomicInteger();
        var redirect = new java.util.concurrent.atomic.AtomicBoolean();
        var authHeader = new java.util.concurrent.atomic.AtomicReference<String>();
        String path = "/rest/workspaces/kommonitor/datastores/" + STORE + "/featuretypes/" + LAYER + ".xml";
        var privateServer = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var publicServer = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        String publicOrigin = "http://127.0.0.1:" + publicServer.getAddress().getPort();
        publicServer.createContext("/", exchange -> {
            remoteCalls.incrementAndGet();
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        privateServer.createContext("/geoserver" + path, exchange -> {
            privateCalls.incrementAndGet();
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (redirect.get()) {
                exchange.getResponseHeaders().set("Location", publicOrigin + "/geoserver" + path);
                exchange.sendResponseHeaders(302, -1);
            } else {
                String xml = "<featureType><name>" + LAYER + "</name><nativeName>" + LAYER
                        + "</nativeName><enabled>true</enabled><store><name>kommonitor:" + STORE + "</name></store></featureType>";
                byte[] body = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        privateServer.start();
        publicServer.start();
        try {
            var manager = new GeoServerCatalogClient(new java.net.URL("http://127.0.0.1:"
                    + privateServer.getAddress().getPort() + "/geoserver/"), "synthetic", "synthetic");
            var validLayer = catalogLayer(publicOrigin + "/public-geoserver" + path);
            var feature = manager.getBoundFeatureType(validLayer, "kommonitor", STORE, LAYER);
            assertNotNull(feature);
            assertEquals(LAYER, feature.getNativeName());
            assertTrue(feature.isEnabled());
            assertEquals("kommonitor:" + STORE, feature.getStoreName());
            assertEquals("Basic c3ludGhldGljOnN5bnRoZXRpYw==", authHeader.get());
            assertNull(manager.getBoundFeatureType(catalogLayer(publicOrigin + "/geoserver"
                    + path.replace(STORE, "other_store")), "kommonitor", STORE, LAYER));
            assertEquals(1, privateCalls.get());
            redirect.set(true);
            assertNull(manager.getBoundFeatureType(validLayer, "kommonitor", STORE, LAYER));
            assertEquals(2, privateCalls.get());
            assertEquals(0, remoteCalls.get());
        } finally {
            privateServer.stop(0);
            publicServer.stop(0);
        }
    }

    private static RESTLayer catalogLayer(String href) {
        return RESTLayer.build("<layer xmlns:atom=\"http://www.w3.org/2005/Atom\"><name>" + LAYER
                + "</name><type>VECTOR</type><resource><atom:link href=\"" + href + "\"/></resource></layer>");
    }

    final class Catalog {
        final GeoServerCatalogClient manager=mock(GeoServerCatalogClient.class);
        final GeoServerRESTReader reader=mock(GeoServerRESTReader.class);
        final GeoServerRESTPublisher publisher=mock(GeoServerRESTPublisher.class);
        final GeoServerRESTStoreManager stores=mock(GeoServerRESTStoreManager.class);
        final GeoServerCatalogClient.BoundFeatureType feature=mock(GeoServerCatalogClient.BoundFeatureType.class);
        final RESTLayer layer=mock(RESTLayer.class);
        Map<String,String> parameters;
        boolean storeEnabled,layerEnabled,layerPresent,partialFailure;
        Catalog() throws Exception {
            when(manager.getReader()).thenReturn(reader); when(manager.getPublisher()).thenReturn(publisher); when(manager.getStoreManager()).thenReturn(stores);
            when(reader.existsWorkspace("kommonitor")).thenReturn(true);
            var namespace=mock(RESTNamespace.class); when(namespace.getURI()).thenReturn(URI.create(NAMESPACE)); when(reader.getNamespace("kommonitor")).thenReturn(namespace);
            when(reader.existsStyle("polygon")).thenReturn(true);
            when(reader.getDatastore("kommonitor",STORE)).thenAnswer(i -> {
                if(parameters==null)return null;
                var store=mock(RESTDataStore.class); when(store.getConnectionParameters()).thenReturn(parameters);
                when(store.isEnabled()).thenReturn(storeEnabled); return store;
            });
            when(reader.getLayer("kommonitor",LAYER)).thenAnswer(i -> layerPresent?layer:null);
            when(reader.existsLayer("kommonitor",LAYER)).thenAnswer(i -> layerPresent);
            when(reader.existsFeatureType("kommonitor",STORE,LAYER)).thenAnswer(i -> layerPresent);
            when(manager.getBoundFeatureType(layer, "kommonitor", STORE, LAYER)).thenReturn(feature);
            when(feature.getNativeName()).thenReturn(LAYER);
            when(feature.isEnabled()).thenReturn(true);
            when(layer.getDefaultStyle()).thenReturn("polygon"); when(layer.getEnabled()).thenAnswer(i -> layerEnabled);
            when(stores.create(eq("kommonitor"),any())).thenAnswer(i -> store(i.getArgument(1)));
            when(stores.update(eq("kommonitor"),any())).thenAnswer(i -> store(i.getArgument(1)));
            when(publisher.publishDBLayer(eq("kommonitor"),eq(STORE),any(),any())).thenAnswer(i -> {layerPresent=true; layerEnabled=false; return !partialFailure;});
            when(publisher.unpublishFeatureType("kommonitor",STORE,LAYER)).thenAnswer(i -> {layerPresent=false; return true;});
            when(publisher.removeLayer("kommonitor",LAYER)).thenAnswer(i -> {layerPresent=false; return true;});
            when(publisher.configureLayer(eq("kommonitor"),eq(LAYER),any())).thenAnswer(i -> {
                GSLayerEncoder encoder=i.getArgument(2); layerEnabled=Boolean.parseBoolean(encoder.getRoot().getChildText("enabled")); return true;
            });
        }
        boolean store(GSAbstractStoreEncoder encoded) {
            parameters=new HashMap<>();
            for(Object child:encoded.getRoot().getChild("connectionParameters").getChildren("entry")) {
                var entry=(org.jdom.Element)child; parameters.put(entry.getAttributeValue("key"),entry.getText());
            }
            // geoserver-manager 1.7.0 getEnabled reads "name"; the wire XML is the oracle.
            storeEnabled=Boolean.parseBoolean(encoded.getRoot().getChildText("enabled")); return true;
        }
        void publish() throws Exception { LogicalOgcPublisher.publish(manager,BASE,"kommonitor",LAYER,"Title",indicator(),schema()); }
    }
}
