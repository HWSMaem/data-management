package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.LogicalOgcResource;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class PrivateResultOgcPublicationTest {
    @Test void activatedPrivatePutPublishesOnlyAfterPhysicalReleaseAndRetriesWithoutNewGeneration() throws Exception {
        try (var h = new PrivateResultHarness()) {
            h.start(); h.seedPrivateTarget();
            var ogc = (OGCWebServiceManager)h.beans.get(OGCWebServiceManager.class);
            when(ogc.logicalPublicationEnabled()).thenReturn(true);
            var calls = new AtomicInteger();
            when(ogc.publishLogicalLayer(anyString(),anyString(),any(),any())).thenAnswer(invocation -> {
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                // Spring NOT_SUPPORTED may own an empty synchronization scope.
                // Physical completion is proved by the separate advisory-lock probe below.
                var logical = (de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.LogicalOgcResource)invocation.getArgument(2);
                assertEquals(ResourceTypeEnum.INDICATOR,logical.resourceType());
                assertEquals("N",logical.resourceId()); assertEquals("b3-circle",logical.spatialUnitId());
                assertFalse(logical.publicResource());
                var schema = (org.geotools.api.feature.simple.SimpleFeatureType)invocation.getArgument(3);
                assertNotNull(schema.getGeometryDescriptor()); assertNotNull(schema.getDescriptor("DATE_2021-01-01"));
                try(var connection=h.database.connection(); var statement=connection.createStatement()) {
                    try(var lock=statement.executeQuery("SELECT pg_try_advisory_lock(17321,7001)")) {
                        assertTrue(lock.next()); assertTrue(lock.getBoolean(1),"All old leases must be physically released");
                    }
                    try(var state=statement.executeQuery("SELECT state,generation FROM b3_private_result_guard WHERE indicator_id='N'")) {
                        assertTrue(state.next()); assertEquals("ACTIVE",state.getString(1)); assertEquals(1,state.getLong(2));
                    }
                    statement.execute("SELECT pg_advisory_unlock(17321,7001)");
                }
                if(calls.incrementAndGet()==1)throw new IOException("Synthetic catalog failure");
                return true;
            });
            var body=h.privateBody("2021-01-01",0,10);
            var failed=h.putPrivate(body).getResponse();
            assertEquals(503,failed.getStatus(),"Committed data plus failed publication is a service error");
            assertTrue(failed.getContentAsString().contains("Data commit completed"));
            assertFalse(failed.getContentAsString().contains("no activation"));
            assertEquals(200,h.putPrivate(body).getResponse().getStatus(),"Identical write retries publication");
            assertEquals(2,calls.get());
            try(var connection=h.database.connection();var statement=connection.createStatement();var result=statement.executeQuery("SELECT count(*) FROM b3_private_result_revision WHERE indicator_id='N'")) {
                assertTrue(result.next());assertEquals(1,result.getLong(1));
            }
            var db = PrivateResultRegularPathsTest.db(h);
            String layer = db.queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'", String.class);
            var identity = new LogicalOgcResource(ResourceTypeEnum.INDICATOR, "N", "b3-circle", false);
            when(ogc.getWmsUrl(layer)).thenReturn("https://catalog.invalid/private/wms");
            when(ogc.getWfsUrl(layer)).thenReturn("https://catalog.invalid/private/wfs");
            assertFalse(metadata(h).contains("https://catalog.invalid/private"));

            when(ogc.getVerifiedLogicalLayerStyle(layer, identity)).thenReturn("polygon");
            assertTrue(metadata(h).contains("https://catalog.invalid/private/wms"));
            assertTrue(metadata(h).contains("https://catalog.invalid/private/wfs"));
            assertEquals(1, db.queryForObject("""
                    SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid='N'
                    AND wmsurl IS NULL AND wfsurl IS NULL AND defaultstylename IS NULL
                    """, Integer.class));
            PrivateResultRegularPathsTest.sql(h, "DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'");
            assertFalse(metadata(h).contains("https://catalog.invalid/private"));
        }
    }

    @Test void ordinaryIndicatorPutAndPermissionChangeUseCommittedJoinAndReturnCatalogFailure() throws Exception {
        try (var h = new PrivateResultHarness()) {
            h.start();
            h.seedPrivateTarget();
            var ogc = (OGCWebServiceManager) h.beans.get(OGCWebServiceManager.class);
            when(ogc.logicalPublicationEnabled()).thenReturn(true);
            var calls = new AtomicInteger();
            when(ogc.publishLogicalLayer(anyString(), anyString(), any(), any())).thenAnswer(invocation -> {
                int call = calls.incrementAndGet();
                var logical = (LogicalOgcResource) invocation.getArgument(2);
                assertEquals(new LogicalOgcResource(ResourceTypeEnum.INDICATOR, "N", "b3-circle", call == 2), logical);
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                var schema = (org.geotools.api.feature.simple.SimpleFeatureType) invocation.getArgument(3);
                assertNotNull(schema.getGeometryDescriptor());
                assertNotNull(schema.getDescriptor("DATE_2021-01-01"));
                try (var connection = h.database.connection(); var statement = connection.createStatement()) {
                    try (var result = statement.executeQuery("""
                            SELECT ispublic, indicatorvaluetablename FROM indicatorspatialunits
                            WHERE indicatormetadataid='N' AND spatialunitid='b3-circle'
                            """)) {
                        assertTrue(result.next());
                        assertEquals(logical.publicResource(), result.getBoolean(1));
                        assertEquals((String) invocation.getArgument(0), result.getString(2));
                    }
                    try (var result = statement.executeQuery("SELECT pg_try_advisory_lock(17321,7001)")) {
                        assertTrue(result.next());
                        assertTrue(result.getBoolean(1), "The old writer lease must be physically released");
                    }
                }
                if (call == 1) throw new IOException("Synthetic catalog failure");
                return true;
            });
            var body = h.privateBody("2021-01-01", 0, 11);
            body.remove("privateResult");
            var write = write(h, put("/management/indicators/N")
                    .contentType("application/json").content(body.toString())).andReturn().getResponse();
            assertEquals(503, write.getStatus(), write.getContentAsString());
            assertTrue(write.getContentAsString().contains("Data commit completed"));
            var permission = write(h, put("/management/indicators/N/b3-circle/permissions")
                    .contentType("application/json")
                    .content("""
                            {"isPublic":true,"permissions":["r7-create-a","b3-read-more"]}
                            """)).andReturn().getResponse();
            assertEquals(200, permission.getStatus(), permission.getContentAsString());
            assertEquals(2, calls.get());
        }
    }

    private org.springframework.test.web.servlet.ResultActions write(PrivateResultHarness h,
            org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        var emf = h.factory.getObject();
        // Bind the request EntityManager as OpenEntityManagerInView does, without an ambient transaction.
        try (var entityManager = emf.createEntityManager()) {
            var holder = new org.springframework.orm.jpa.EntityManagerHolder(entityManager);
            org.springframework.transaction.support.TransactionSynchronizationManager.bindResource(emf, holder);
            try {
                return h.mvc.perform(request);
            } finally {
                org.springframework.transaction.support.TransactionSynchronizationManager.unbindResource(emf);
            }
        }
    }

    private String metadata(PrivateResultHarness h) throws Exception {
        var response = PrivateResultRegularPathsTest.get(h, "/management/indicators/N").getResponse();
        assertEquals(200, response.getStatus(), response.getContentAsString());
        return response.getContentAsString();
    }
}
