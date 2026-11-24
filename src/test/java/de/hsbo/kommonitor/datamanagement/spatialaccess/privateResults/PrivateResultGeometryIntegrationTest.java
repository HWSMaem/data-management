package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.model.*;
import java.time.LocalDate;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;

class PrivateResultGeometryIntegrationTest {
    static String record(String id,String name,String geometry) {
        return "{\"type\":\"Feature\",\"geometry\":"+geometry+",\"properties\":{\"ID\":\""+id+"\",\"NAME\":\""+name+"\",\"validStartDate\":\"2020-01-01\",\"validEndDate\":null}}";
    }
    static String geometry(PrivateResultHarness h,String table,String id) {
        return db(h).queryForObject("SELECT ST_AsGeoJSON(geometry) FROM "+table+" WHERE \"ID\"=? ORDER BY fid LIMIT 1",String.class,id);
    }
    static SpatialUnitsManager manager(PrivateResultHarness h) throws Exception {
        var components=new PrivateResultLockOrderTest.Components(h);
        h.beans.put(PrivateResultSpatialMaintenance.class,PrivateResultSpatialMaintenanceTest.maintenance(h));
        var units=(SpatialUnitsManager)h.beans.get(SpatialUnitsManager.class);h.wire(units);
        ReflectionTestUtils.setField(units,"spatialAccessLocks",components.locks);
        ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",components.updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
        return (SpatialUnitsManager)h.transactional(units);
    }
    @Test void normalRecordUpdateRebindsProtectedResultWithoutChangingValuesOrHistory() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,810)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var before=access.guard("N","b3-circle");
            var history=db(h).queryForList("SELECT * FROM b3_private_result_revision ORDER BY id");
            var values=db(h).queryForList("SELECT * FROM \""+db(h).queryForObject("SELECT replace(indicatorvaluetablename,'_VIEW','_VALUES') FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class)+"\" ORDER BY fid");
            var units=manager(h);
            // The real manager and independently committing GeoTools record handler.
            String record="{\"type\":\"Feature\",\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[0,0],[1,0],[1,1],[0,1],[0,0]]]},\"properties\":{\"ID\":\"SR1\",\"NAME\":\"changed by G1\",\"validStartDate\":\"2020-01-01\",\"validEndDate\":null}}";
            assertDoesNotThrow(()->units.updateFeatureRecordByRecordId(record,"b3-circle","SR1","b3_circle_features.1"),"An authorized ordinary geometry write must use durable maintenance instead of the blanket guard");
            assertEquals("changed by G1",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
            var after=access.guard("N","b3-circle");
            for(String key:java.util.List.of("generation","active_revision","join_entry_id"))assertEquals(before.get(key),after.get(key));
            assertEquals("ACTIVE",after.get("state"));
            assertEquals(history,db(h).queryForList("SELECT * FROM b3_private_result_revision ORDER BY id"));
            assertEquals(values,db(h).queryForList("SELECT * FROM \""+db(h).queryForObject("SELECT replace(indicatorvaluetablename,'_VIEW','_VALUES') FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class)+"\" ORDER BY fid"));
        }
    }

    @ParameterizedTest @ValueSource(strings={"partial","full","deleteFeature","deleteRecord","deleteAll","reference","nullPartial"})
    void ordinaryVariantsUseDurableMaintenance(String path) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            String level="b3-circle",table="b3_circle_features";
            if(path.equals("reference")) {
                PrivateResultSpatialMaintenanceTest.level(h,"used_reference");
                db(h).execute("UPDATE used_reference_features SET geometry=ST_MakeEnvelope(6,50,9,53,4326) WHERE \"ID\"='SR1'");
                db(h).execute("UPDATE b3_spatial_access_grant SET reference_spatial_unit_id='used_reference',reference_feature_id='SR1',assignment_status='AKTUELL',assignment_computed_at=now(),assignment_message='' WHERE organizational_unit_id='kommune_a'");
                level="used_reference";table="used_reference_features";
            }
            ok(h.putPrivate(h.privateBody("2021-01-01",0,811)));
            var units=manager(h);var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var before=access.guard("N","b3-circle");
            var ogc=mock(OGCWebServiceManager.class);
            when(ogc.publishDbLayerAsOgcService(any(),any(),any(),any())).thenAnswer(call->{
                assertEquals("BLOCKED",db(h).queryForObject("SELECT state FROM b3_private_result_guard WHERE indicator_id='N'",String.class),"Prepare must already be durably visible after the independent feature commit");
                assertEquals("SPATIAL_MAINTENANCE",db(h).queryForObject("SELECT error_code FROM b3_private_result_guard WHERE indicator_id='N'",String.class));return false;
            });
            ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
            String chosen=level;
            switch(path) {
                case "partial","full","nullPartial" -> {
                    String features=record("SR1","G1 PUT",geometry(h,table,"SR1"))+","+record("SR2","SR2",geometry(h,table,"SR2"));
                    var input=new SpatialUnitPUTInputType().geoJsonString("{\"type\":\"FeatureCollection\",\"features\":["+features+"]}").isPartialUpdate(path.equals("partial")).periodOfValidity(new PeriodOfValidityType().startDate(LocalDate.of(2020,1,1)));
                    if(path.equals("nullPartial")) {
                        input.setIsPartialUpdate(null);assertThrows(Exception.class,()->units.updateFeatures(input,chosen));
                        assertEquals("FAILED",access.guard("N","b3-circle").get("state"));return;
                    }
                    assertEquals(chosen,units.updateFeatures(input,chosen));
                    assertEquals("G1 PUT",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
                }
                case "deleteFeature" -> assertTrue(units.deleteSingleSpatialUnitFeatureRecordsByFeatureId(chosen,"SR3"));
                case "deleteRecord" -> assertTrue(units.deleteSingleSpatialUnitFeatureRecordByRecordId(chosen,"SR3","b3_circle_features.3"));
                case "reference" -> units.updateFeatureRecordByRecordId(record("SR1","reference G1",geometry(h,table,"SR1")),chosen,"SR1",table+".1");
                case "deleteAll" -> {
                    assertThrows(Exception.class,()->units.deleteAllSpatialUnitFeaturesByDatasetById(chosen));
                    assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_circle_features",Integer.class));
                    assertEquals("FAILED",access.guard("N","b3-circle").get("state"));return;
                }
            }
            var after=access.guard("N","b3-circle");assertEquals("ACTIVE",after.get("state"));
            for(String key:List.of("generation","active_revision","join_entry_id"))assertEquals(before.get(key),after.get(key));
            if(path.startsWith("delete"))assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_circle_features WHERE \"ID\"='SR3'",Integer.class));
        }
    }

    @ParameterizedTest @ValueSource(strings={"ogc","checked","discovery","storage","missing","view","revoked","stale"})
    void failuresAfterIndependentFeatureCommitNeverReactivate(String fault) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,812)));
            var units=manager(h);var components=new PrivateResultLockOrderTest.Components(h);
            var raw=spy(new BoundaryAssignmentTransactions(components.locks,components.assignments));
            ReflectionTestUtils.setField(raw,"entityManager",h.em);PrivateResultLockOrderTest.optionalAccess(raw,components.access);
            if(fault.equals("discovery"))doThrow(new IllegalStateException("G1 discovery fault")).when(raw).affected(any());
            if(fault.equals("storage")) {
                doThrow(new IllegalStateException("G1 recompute fault")).when(raw).recompute(any());
                doThrow(new IllegalStateException("G1 status storage fault")).when(raw).markFailed(any());
                PrivateResultLockOrderTest.seedReference(h);
            }
            var updater=new BoundaryAssignmentUpdater((BoundaryAssignmentTransactions)h.transactional(raw));
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(fault.equals("missing")?Map.of():Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            var ogc=mock(OGCWebServiceManager.class);
            when(ogc.publishDbLayerAsOgcService(any(),any(),any(),any())).thenAnswer(call->{
                assertEquals("BLOCKED",db(h).queryForObject("SELECT state FROM b3_private_result_guard WHERE indicator_id='N'",String.class));
                if(fault.equals("ogc"))throw new IllegalStateException("G1 OGC failure");
                if(fault.equals("checked"))throw new java.io.IOException("G1 checked failure after actual feature commit");
                if(fault.equals("revoked"))db(h).execute("DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR1'");
                if(fault.equals("stale"))db(h).execute("UPDATE b3_private_result_guard SET pending_write_id='99999999-9999-4999-8999-999999999999' WHERE indicator_id='N'");
                return false;
            });
            ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
            if(fault.equals("view"))db(h).execute("CREATE VIEW g1_builder_blocker AS SELECT * FROM \""+db(h).queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class)+"\"");
            String original=geometry(h,"b3_circle_features","SR1");
            assertThrows(Exception.class,()->units.updateFeatureRecordByRecordId(record("SR1","partial G1",original),"b3-circle","SR1","b3_circle_features.1"));
            assertEquals(fault.equals("missing")?"SR1":"partial G1",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class),"Missing callback is rejected before write; later aborts retain the independent GeoTools commit");
            assertEquals(fault.equals("stale")?"BLOCKED":"FAILED",components.access.guard("N","b3-circle").get("state"));
            updater.retryPending();
            assertNotEquals("ACTIVE",components.access.guard("N","b3-circle").get("state"),"A later Boundary retry cannot complete an old private ticket");
        }
    }

    @ParameterizedTest @ValueSource(booleans={true,false})
    void actualHttpPutUsesTheSameManagerAsImporter(boolean partial) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,813)));
            manager(h);db(h).execute("UPDATE permissions SET permissionlevel=1 WHERE permissionid='b3-spatial-a'");
            PrivateResultSpatialMetadataTest.actor(h,"kommune_a");
            String features=record("SR1","HTTP G1",geometry(h,"b3_circle_features","SR1"))+","+record("SR2","SR2",geometry(h,"b3_circle_features","SR2"));
            var body=JSON.createObjectNode().put("geoJsonString","{\"type\":\"FeatureCollection\",\"features\":["+features+"]}").put("isPartialUpdate",partial);
            body.putObject("periodOfValidity").put("startDate","2020-01-01");
            int response=new org.springframework.transaction.support.TransactionTemplate(h.transactions).execute(status->{
                try{return h.mvc.perform(put("/management/spatial-units/b3-circle").contentType("application/json").content(body.toString())).andReturn().getResponse().getStatus();}
                catch(Exception e){throw new IllegalStateException(e);}
            });
            assertEquals(200,response);
            assertEquals("HTTP G1",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
            assertEquals("ACTIVE",((PrivateResultAccess)h.beans.get(PrivateResultAccess.class)).guard("N","b3-circle").get("state"));
        }
    }

    @ParameterizedTest @ValueSource(strings={"geometry-before-write","geometry-after-write","geometry-before-rebind"})
    void realGeometryCallerDeathRemainsClosedAfterRestart(String phase) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,814)));
            String url;try(var c=h.database.connection()){url=c.getMetaData().getURL();}
            var directory=java.nio.file.Path.of("target/geometry-recovery");java.nio.file.Files.createDirectories(directory);
            var crashed=launch(directory,url,phase);
            assertTrue(crashed.waitFor(40,java.util.concurrent.TimeUnit.SECONDS));assertEquals(phase.equals("geometry-before-write")?45:phase.equals("geometry-after-write")?46:47,crashed.exitValue());
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var guard=access.guard("N","b3-circle");
            assertEquals("BLOCKED",guard.get("state"));assertEquals("SPATIAL_MAINTENANCE",guard.get("error_code"));
            assertEquals(phase.equals("geometry-before-write")?"SR1":"geometry-crash",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
            var restart=launch(directory,url,"restart-read-"+phase);
            assertTrue(restart.waitFor(40,java.util.concurrent.TimeUnit.SECONDS));assertEquals(0,restart.exitValue());
            assertTrue(java.nio.file.Files.readString(directory.resolve("restart-read-"+phase+".log")).contains("RESTART_CLOSED=404"));
            assertEquals(guard,access.guard("N","b3-circle"));
        }
    }
    static Process launch(java.nio.file.Path directory,String url,String phase) throws Exception {
        String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        var arguments=directory.resolve(phase+".args");
        java.nio.file.Files.writeString(arguments,"-Xmx256m\n-cp\n\""+classpath.replace('\\','/')+"\"\n"+PrivateResultCrashWriter.class.getName()+"\n\""+url+"\"\n"+(phase.startsWith("restart-read")?"restart-read":phase)+"\nunused\n");
        return new ProcessBuilder(java.nio.file.Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"@"+arguments).redirectErrorStream(true).redirectOutput(directory.resolve(phase+".log").toFile()).start();
    }

    @Test void concurrentGrantAndProducerWaitThenObserveClosedMaintenance() throws Exception {
        var h=new PrivateResultHarness();var workers=java.util.concurrent.Executors.newFixedThreadPool(3);
        var inWriter=new java.util.concurrent.CountDownLatch(1);var releaseWriter=new java.util.concurrent.CountDownLatch(1);
        var inBoundary=new java.util.concurrent.CountDownLatch(1);var releaseBoundary=new java.util.concurrent.CountDownLatch(1);
        var oldLeasePid=new java.util.concurrent.atomic.AtomicInteger();
        try {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,815)));
            var units=manager(h);var components=new PrivateResultLockOrderTest.Components(h);
            var updater=new BoundaryAssignmentUpdater(components.boundary) {
                @Override public synchronized void updateFor(String level) {
                    super.updateFor(level);
                    assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND pid=? AND granted",Integer.class,oldLeasePid.get()));
                    inBoundary.countDown();PrivateResultLockOrderTest.await(releaseBoundary);
                }
            };
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            var ogc=mock(OGCWebServiceManager.class);
            when(ogc.publishDbLayerAsOgcService(any(),any(),any(),any())).thenAnswer(call->{oldLeasePid.set(db(h).queryForObject("SELECT pid FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND granted AND mode='ExclusiveLock'",Integer.class));inWriter.countDown();PrivateResultLockOrderTest.await(releaseWriter);return false;});
            ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
            String original=geometry(h,"b3_circle_features","SR1");
            var write=workers.submit(()->{h.writerPrincipal();return units.updateFeatureRecordByRecordId(record("SR1","concurrent G1",original),"b3-circle","SR1","b3_circle_features.1");});
            PrivateResultLockOrderTest.await(inWriter);
            var producer=workers.submit(()->{h.writerPrincipal();return h.putPrivate(h.privateBody("2021-01-01",1,816)).getResponse().getStatus();});
            PrivateResultLockOrderTest.waitForR7Waiter(h);assertFalse(producer.isDone());
            var grant=workers.submit(()->components.grants.update(PrivateResultLockOrderTest.GRANT,new SpatialAccessGrantInput("b3-circle","kommune_a","A").featureIds(java.util.Set.of("SR1","SR2")),components.actor));
            PrivateResultLockOrderTest.waitForG7Waiter(h);assertFalse(grant.isDone());
            releaseWriter.countDown();PrivateResultLockOrderTest.await(inBoundary);
            assertEquals(409,producer.get(25,java.util.concurrent.TimeUnit.SECONDS));
            grant.get(25,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals("BLOCKED",components.access.guard("N","b3-circle").get("state"));
            releaseBoundary.countDown();assertEquals("b3-circle",write.get(25,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("ACTIVE",components.access.guard("N","b3-circle").get("state"));
            assertEquals(1,((Number)components.access.guard("N","b3-circle").get("generation")).intValue());
        } finally {
            releaseWriter.countDown();releaseBoundary.countDown();workers.shutdown();
            if(workers.awaitTermination(35,java.util.concurrent.TimeUnit.SECONDS))h.close();else fail("G1 workers unresolved; fixture retained");
        }
    }

    @ParameterizedTest @ValueSource(booleans={true,false})
    void noPrivateMarkerPreservesOrdinaryWriteWithAndWithoutGrants(boolean grants) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();if(grants)h.seedPrivateTarget();var units=manager(h);
            String original=geometry(h,"b3_circle_features","SR1");
            assertEquals("b3-circle",units.updateFeatureRecordByRecordId(record("SR1","unmarked G1",original),"b3-circle","SR1","b3_circle_features.1"));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_private_result_guard",Integer.class));
            assertEquals("unmarked G1",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
        }
    }

    @Test void startupViewSetupCannotReactivateOrRebuildProtectedViews() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,817)));
            var service=(PrivateResultSpatialMaintenance)h.beans.get(PrivateResultSpatialMaintenance.class);
            var ticket=PrivateResultSpatialMaintenanceTest.prepare(h,service,"b3-circle",true);
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var before=access.guard("N","b3-circle");
            String view=db(h).queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class);
            long oid=db(h).queryForObject("SELECT oid::bigint FROM pg_class WHERE relname=?",Long.class,view);
            var startup=new de.hsbo.kommonitor.datamanagement.config.InitialIndicatorViewSetup();
            ReflectionTestUtils.setField(startup,"indicatorsManager",h.beans.get(de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager.class));
            ReflectionTestUtils.setField(startup,"isRecreateAllViewsOnStartup",true);
            startup.onApplicationEvent(new org.springframework.context.event.ContextRefreshedEvent(new org.springframework.context.support.StaticApplicationContext()));
            assertEquals(before,access.guard("N","b3-circle"));assertEquals(oid,db(h).queryForObject("SELECT oid::bigint FROM pg_class WHERE relname=?",Long.class,view));
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider));
        }
    }

    @Test void oldBoundaryProofAndPureK2CompletionCannotActivateNewGeometryTicket() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,818)));
            var components=new PrivateResultLockOrderTest.Components(h);
            var service=(PrivateResultSpatialMaintenance)h.beans.get(PrivateResultSpatialMaintenance.class);
            var boundary=new BoundaryAssignmentUpdater.Registration[1];
            var transaction=new org.springframework.transaction.support.TransactionTemplate(h.transactions);
            var first=transaction.execute(status->{
                var ticket=service.prepare("b3-circle",h.provider);
                boundary[0]=BoundaryAssignmentUpdater.register(components.updater,"b3-circle");service.bindBoundary(ticket,boundary[0]);return ticket;
            });
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(first,h.provider));
            var oldBoundary=boundary[0];service.completeAfterBoundary(first,h.provider,oldBoundary);
            var next=transaction.execute(status->{
                var ticket=service.prepare("b3-circle",h.provider);
                assertThrows(IllegalStateException.class,()->oldBoundary.requireRegisteredCurrent("b3-circle"));
                boundary[0]=BoundaryAssignmentUpdater.register(components.updater,"b3-circle");service.bindBoundary(ticket,boundary[0]);return ticket;
            });
            var before=components.access.guard("N","b3-circle");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.completeAfterBoundary(next,h.provider,oldBoundary));
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(next,h.provider));
            assertEquals(before,components.access.guard("N","b3-circle"));
            service.completeAfterBoundary(next,h.provider,boundary[0]);assertEquals("ACTIVE",components.access.guard("N","b3-circle").get("state"));
        }
    }

    @ParameterizedTest @ValueSource(strings={"status","set"})
    void freshRebindRejectsFailedStatusOrChangedCallbackGrantSet(String fault) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();PrivateResultSpatialMaintenanceTest.level(h,"used_reference");
            db(h).execute("UPDATE used_reference_features SET geometry=ST_MakeEnvelope(6,50,9,53,4326) WHERE \"ID\"='SR1'");
            db(h).execute("UPDATE b3_spatial_access_grant SET reference_spatial_unit_id='used_reference',reference_feature_id='SR1',assignment_status='AKTUELL',assignment_computed_at=now(),assignment_message='' WHERE organizational_unit_id='kommune_a'");
            ok(h.putPrivate(h.privateBody("2021-01-01",0,819)));
            var units=manager(h);var components=new PrivateResultLockOrderTest.Components(h);
            var updater=new BoundaryAssignmentUpdater(components.boundary) {
                @Override public synchronized void updateFor(String level) {
                    super.updateFor(level);
                    if(fault.equals("status"))db(h).execute("UPDATE b3_spatial_access_grant SET assignment_status='FEHLER' WHERE id='11111111-1111-1111-1111-111111111111'");
                    else db(h).execute("INSERT INTO b3_spatial_access_grant(id,spatial_unit_id,organizational_unit_id,name,created_at,updated_at,reference_spatial_unit_id,reference_feature_id,assignment_status,assignment_computed_at,assignment_message) VALUES ('22222222-2222-2222-2222-222222222222','b3-circle','kommune_b','late grant',now(),now(),'used_reference','SR1','AKTUELL',now(),'')");
                }
            };
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            String original=geometry(h,"b3_circle_features","SR1");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->units.updateFeatureRecordByRecordId(record("SR1","fresh gate G1",original),"b3-circle","SR1","b3_circle_features.1"));
            assertEquals("fresh gate G1",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
            assertEquals("FAILED",components.access.guard("N","b3-circle").get("state"));
        }
    }

    @ParameterizedTest @ValueSource(booleans={true,false})
    void destructiveReferenceDeletionAndCrsPatchRejectBeforeAnyMutation(boolean delete) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();PrivateResultSpatialMaintenanceTest.level(h,"used_reference");
            db(h).execute("UPDATE b3_spatial_access_grant SET reference_spatial_unit_id='used_reference',reference_feature_id='SR1',assignment_status='AKTUELL',assignment_computed_at=now(),assignment_message='' WHERE organizational_unit_id='kommune_a'");
            ok(h.putPrivate(h.privateBody("2021-01-01",0,820)));
            var units=manager(h);var components=new PrivateResultLockOrderTest.Components(h);
            var guard=new de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessTargetGuard(components.locks,h.dependency(de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository.class));
            PrivateResultLockOrderTest.optionalAccess(guard,components.access);ReflectionTestUtils.setField(units,"spatialAccessTargetGuard",h.transactional(guard));
            var before=components.access.guard("N","b3-circle");
            if(delete)assertThrows(PrivateResultWire.PrivateResultException.class,()->units.deleteSpatialUnitDatasetById("used_reference"));
            else assertThrows(PrivateResultWire.PrivateResultException.class,()->units.updateMetadata(new SpatialUnitPATCHInputType("used_reference",new CommonMetadataType("contact","source","description",CommonMetadataType.UpdateIntervalEnum.YEARLY).sridEPSG(java.math.BigDecimal.valueOf(3857))),"used_reference"));
            assertEquals(before,components.access.guard("N","b3-circle"));
            assertEquals(4326,db(h).queryForObject("SELECT sridepsg FROM metadataspatialunits WHERE datasetid='used_reference'",Integer.class));
            assertEquals(5,db(h).queryForObject("SELECT count(*) FROM used_reference_features",Integer.class));
        }
    }
}
