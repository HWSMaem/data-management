package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;

/** Actual Spring/JPA/PostGIS exclusion, without manually pre-acquiring the mutation's r7 lease. */
class PrivateResultLockOrderTest {
    static final UUID GRANT=UUID.fromString("11111111-1111-1111-1111-111111111111");
    static void await(CountDownLatch latch) {
        try { assertTrue(latch.await(15,TimeUnit.SECONDS),"Regular gate timed out"); }
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    static void optionalAccess(Object bean,PrivateResultAccess access) {
        if(org.springframework.util.ReflectionUtils.findField(bean.getClass(),"privateResults")!=null)
            ReflectionTestUtils.setField(bean,"privateResults",access);
    }
    static class Components {
        final PrivateResultHarness h;
        final PrivateResultAccess access;
        final SpatialAccessLocks locks;
        final SpatialAccessGrantManager grants;
        final BoundaryAssignmentService assignments;
        final BoundaryAssignmentTransactions boundary;
        final BoundaryAssignmentUpdater updater;
        final AuthInfoProvider actor=new GroupBasedAuthInfoProvider(SyntheticCircle.token("kreis"),(de.hsbo.kommonitor.datamanagement.auth.token.TokenParser)new JwtTokenParser());
        Components(PrivateResultHarness h) throws Exception {
            this.h=h;access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var rawLocks=new SpatialAccessLocks();ReflectionTestUtils.setField(rawLocks,"entityManager",h.em);optionalAccess(rawLocks,access);locks=(SpatialAccessLocks)h.transactional(rawLocks);
            var rawAssignments=new BoundaryAssignmentService(locks,h.dependency(SpatialUnitsMetadataRepository.class));ReflectionTestUtils.setField(rawAssignments,"entityManager",h.em);optionalAccess(rawAssignments,access);assignments=(BoundaryAssignmentService)h.transactional(rawAssignments);
            var rawBoundary=new BoundaryAssignmentTransactions(locks,assignments);ReflectionTestUtils.setField(rawBoundary,"entityManager",h.em);optionalAccess(rawBoundary,access);boundary=(BoundaryAssignmentTransactions)h.transactional(rawBoundary);updater=new BoundaryAssignmentUpdater(boundary);
            var organizations=mock(OrganizationalUnitManager.class);when(organizations.getOrganizationalUnits(any())).thenReturn(List.of(new OrganizationalUnitOverviewType().organizationalUnitId("kommune_a")));
            var provider=new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("assignments",assignments)).getBeanProvider(BoundaryAssignmentService.class);
            var rawGrants=new SpatialAccessGrantManager(h.dependency(SpatialAccessGrantRepository.class),h.dependency(SpatialUnitsMetadataRepository.class),h.dependency(GeoresourcesMetadataRepository.class),organizations,locks,provider);
            ReflectionTestUtils.setField(rawGrants,"entityManager",h.em);optionalAccess(rawGrants,access);grants=(SpatialAccessGrantManager)h.transactional(rawGrants);
        }
        void update(){grants.update(GRANT,new SpatialAccessGrantInput("b3-circle","kommune_a","A").featureIds(Set.of("SR1")),actor);}
    }
    static void waitForR7Waiter(PrivateResultHarness h) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(System.nanoTime()<end){if(db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND NOT granted",Integer.class)>0)return;Thread.sleep(20);}
        fail("No actual r7 waiter");
    }
    static void assertG7AndTargetHeldBeforeR7(PrivateResultHarness h) throws Exception {
        try(var c=h.database.connection()) {
            c.setAutoCommit(false);
            try(var s=c.createStatement();var r=s.executeQuery("SELECT pg_try_advisory_xact_lock("+SpatialAccessLocks.G7_ADVISORY_LOCK_KEY+")")) {assertTrue(r.next());assertFalse(r.getBoolean(1),"G7 must already be held while first r7 acquisition waits");}
            c.rollback();
            var e=assertThrows(java.sql.SQLException.class,()->{try(var s=c.createStatement()){s.executeQuery("SELECT datasetid FROM metadataspatialunits WHERE datasetid='b3-circle' FOR UPDATE NOWAIT");}});
            assertEquals("55P03",e.getSQLState(),"Target row must precede r7 too");c.rollback();
            System.out.println("R7_ORDER_EVENT G7_AND_TARGET_HELD_BEFORE_FIRST_R7");
        }
    }
    static void seedReference(PrivateResultHarness h) {
        db(h).update("INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,lastupdate,owner_organizationalunitid) SELECT 'r7-reference','R7 reference',dbtablename,false,true,sridepsg,lastupdate,owner_organizationalunitid FROM metadataspatialunits WHERE datasetid='b3-circle'");
        db(h).update("UPDATE b3_spatial_access_grant SET reference_spatial_unit_id='r7-reference',reference_feature_id='SR1',assignment_status='AKTUELL',assignment_computed_at=now(),assignment_message='' WHERE id=?",GRANT);
    }
    @Test void grantFirstAcquisitionIsG7ThenTargetThenR7AndLastsUntilOuterCommit() throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newFixedThreadPool(2);
        var methodDone=new CountDownLatch(1);var commit=new CountDownLatch(1);
        PrivateResultAccess.Lease read=null;
        try {
            h.start();h.seedPrivateTarget();var c=new Components(h);read=c.access.readLock();
            var change=workers.submit(()->new TransactionTemplate(h.transactions).execute(status->{c.update();methodDone.countDown();await(commit);return true;}));
            waitForR7Waiter(h);assertG7AndTargetHeldBeforeR7(h);read.close();read=null;
            await(methodDone);assertFalse(change.isDone());
            var after=workers.submit(()->{try(var ignored=c.access.readLock()){return db(h).queryForObject("SELECT count(*) FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'",Integer.class);}});
            waitForR7Waiter(h);assertFalse(after.isDone());assertEquals(1,db(h).queryForObject("SELECT count(*) FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'",Integer.class));
            commit.countDown();assertTrue(change.get(20,TimeUnit.SECONDS));assertEquals(0,after.get(20,TimeUnit.SECONDS));
        } finally {if(read!=null)read.close();commit.countDown();workers.shutdown();if(workers.awaitTermination(30,TimeUnit.SECONDS))h.close();else fail("Regular workers unresolved; fixture retained");}
    }

    @ParameterizedTest @ValueSource(strings={"create","delete","guard","assignInput","serviceRecompute","affected","recompute","markFailed"})
    void otherG7CallersAcquireTheirFirstR7AfterExistingLocks(String operation) throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newSingleThreadExecutor();PrivateResultAccess.Lease read=null;
        try {
            h.start();h.seedPrivateTarget();var c=new Components(h);
            var grantRepository=h.dependency(SpatialAccessGrantRepository.class);var unitRepository=h.dependency(SpatialUnitsMetadataRepository.class);
            seedReference(h);
            read=c.access.readLock();
            var future=workers.submit(()->{
                if(operation.equals("affected"))return c.boundary.affected("b3-circle");
                if(operation.equals("recompute")){c.boundary.recompute(GRANT);return null;}
                if(operation.equals("markFailed")){c.boundary.markFailed(GRANT);return null;}
                return new TransactionTemplate(h.transactions).execute(status->{
                    switch(operation) {
                        case "create" -> c.grants.create(new SpatialAccessGrantInput("b3-circle","kommune_a","Another").featureIds(Set.of("SR1")),c.actor);
                        case "delete" -> c.grants.delete(GRANT,c.actor);
                        case "guard" -> {
                            var guard=new SpatialAccessTargetGuard(c.locks,grantRepository);optionalAccess(guard,c.access);
                            ((SpatialAccessTargetGuard)h.transactional(guard)).assertDeletable("b3-circle");
                        }
                        case "assignInput" -> c.assignments.assignInput(h.em.find(SpatialAccessGrantEntity.class,GRANT),unitRepository.findByDatasetId("b3-circle"),unitRepository.findByDatasetId("r7-reference"),"SR1");
                        case "serviceRecompute" -> c.assignments.recompute(h.em.find(SpatialAccessGrantEntity.class,GRANT));
                        default -> throw new AssertionError(operation);
                    }
                    return null;
                });
            });
            waitForR7Waiter(h);
            if(!operation.equals("affected")&&!operation.equals("markFailed"))assertG7AndTargetHeldBeforeR7(h);
            else try(var connection=h.database.connection();var s=connection.createStatement();var r=s.executeQuery("SELECT pg_try_advisory_xact_lock("+SpatialAccessLocks.G7_ADVISORY_LOCK_KEY+")")){assertTrue(r.next());assertFalse(r.getBoolean(1));}
            read.close();read=null;
            if(operation.equals("guard"))assertInstanceOf(SpatialAccessGrantException.class,assertThrows(ExecutionException.class,()->future.get(20,TimeUnit.SECONDS)).getCause());
            else future.get(20,TimeUnit.SECONDS);
        } finally {if(read!=null)read.close();workers.shutdown();if(workers.awaitTermination(30,TimeUnit.SECONDS))h.close();else fail("Regular workers unresolved; fixture retained");}
    }

    static long txid(PrivateResultHarness h) {
        return h.em.unwrap(org.hibernate.Session.class).doReturningWork(connection->{try(var s=connection.createStatement();var r=s.executeQuery("SELECT txid_current()")){r.next();return r.getLong(1);}});
    }
    static void waitForG7Waiter(PrivateResultHarness h) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(System.nanoTime()<end){if(db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND objid="+(SpatialAccessLocks.G7_ADVISORY_LOCK_KEY&0xffffffffL)+" AND NOT granted",Integer.class)>0)return;Thread.sleep(20);}
        fail("Pending retry must wait for G7, not r7, while mutation owns G7/target/r7");
    }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void pendingRetryAndActualSpatialCompletionUseSeparateOrderedScopes(boolean rollback) throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newFixedThreadPool(2);
        var inWriter=new CountDownLatch(1);var finishWriter=new CountDownLatch(1);var retryEntered=new CountDownLatch(1);var runRetry=new CountDownLatch(1);
        var armRetry=new AtomicBoolean();var failDiscovery=new AtomicBoolean();var callbackTx=new AtomicLong();var writerTx=new AtomicLong();var writerR7Pid=new AtomicInteger();
        var callbacks=new AtomicInteger();var callbackReleased=new AtomicBoolean();
        try {
            h.start();h.seedPrivateTarget();var c=new Components(h);
            // A normal database timeout bounds a failed pre-correction overlap too.
            // It never terminates a process, thread or container.
            db(h).execute("ALTER ROLE b3_fixture SET lock_timeout='5s'");
            seedReference(h);
            var raw=spy(new BoundaryAssignmentTransactions(c.locks,c.assignments));ReflectionTestUtils.setField(raw,"entityManager",h.em);optionalAccess(raw,c.access);
            doAnswer(call->{
                if(failDiscovery.getAndSet(false))throw new IllegalStateException("Synthetic discovery failure");
                if(armRetry.getAndSet(false)){retryEntered.countDown();await(runRetry);}
                if(Thread.currentThread().getName().equals("r7-spatial")) {
                    callbackTx.set(txid(h));callbacks.incrementAndGet();
                    callbackReleased.set(db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND pid=? AND granted",Integer.class,writerR7Pid.get())==0);
                }
                return call.callRealMethod();
            }).when(raw).affected(any());
            var updater=new BoundaryAssignmentUpdater((BoundaryAssignmentTransactions)h.transactional(raw));
            updater.synchronizeAll();assertTrue(updater.isInitialized());failDiscovery.set(true);updater.updateFor("b3-circle");
            var units=(SpatialUnitsManager)h.beans.get(SpatialUnitsManager.class);
            ReflectionTestUtils.setField(units,"spatialAccessLocks",c.locks);
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            var ogc=mock(OGCWebServiceManager.class);
            doAnswer(call->{writerTx.set(txid(h));writerR7Pid.set(db(h).queryForObject("SELECT pid FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND granted AND mode='ExclusiveLock'",Integer.class));inWriter.countDown();await(finishWriter);if(rollback)throw new IllegalStateException("Synthetic post-write failure");return false;}).when(ogc).publishDbLayerAsOgcService(any(),any(),any(),any());
            ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
            var spatial=(SpatialUnitsManager)h.transactional(units);
            var mutation=workers.submit(()->{Thread.currentThread().setName("r7-spatial");return spatial.deleteSingleSpatialUnitFeatureRecordsByFeatureId("b3-circle","SR2");});
            await(inWriter);armRetry.set(true);
            var retry=workers.submit(()->{Thread.currentThread().setName("r7-retry");updater.retryPending();return true;});
            await(retryEntered);runRetry.countDown();waitForG7Waiter(h);finishWriter.countDown();
            if(rollback)assertThrows(ExecutionException.class,()->mutation.get(20,TimeUnit.SECONDS));else assertTrue(mutation.get(20,TimeUnit.SECONDS));
            assertTrue(retry.get(20,TimeUnit.SECONDS));assertEquals(1,callbacks.get());assertNotEquals(writerTx.get(),callbackTx.get());assertTrue(callbackReleased.get(),"Old r7 must be gone before the new callback transaction");
            System.out.println("R7_ORDER_EVENT COMPLETION rollback="+rollback+" old_tx="+writerTx.get()+" callback_tx="+callbackTx.get()+" old_r7_pid="+writerR7Pid.get()+" old_r7_released="+callbackReleased.get());
            assertFalse(BoundaryAssignmentBlocklist.isBlocked(GRANT.toString()));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_circle_features WHERE \"ID\"='SR2'",Integer.class));
            h.principal("kommune_a");
            // Assert the actual manager materialization independently of URL routing.
            var json=spatial.getAllSpatialUnitFeatures("b3-circle","original",h.provider);assertFalse(JSON.readTree(json).path("features").isEmpty());
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001",Integer.class));
        } finally {finishWriter.countDown();runRetry.countDown();workers.shutdown();if(workers.awaitTermination(30,TimeUnit.SECONDS))h.close();else fail("Regular workers unresolved; fixture retained");}
    }

    @Test void noOuterTransactionClosesTheOldLeaseBeforeSynchronousBoundaryWorkEvenOnFailure() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();var c=new Components(h);var called=new AtomicInteger();
            var updater=new BoundaryAssignmentUpdater(c.boundary){@Override public synchronized void updateFor(String level){assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001",Integer.class));called.incrementAndGet();super.updateFor(level);}};
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            var units=(SpatialUnitsManager)h.beans.get(SpatialUnitsManager.class);
            // Only this non-Spring lexical test adapts the MANDATORY the global grant lock dependency.
            // Real first the global grant lock/row acquisitions are checked in the proxied tests above.
            ReflectionTestUtils.setField(units,"spatialAccessLocks",mock(SpatialAccessLocks.class));
            // JpaRepositoryFactory alone does not install Spring Data's usual
            // repository transaction advice. Supply that boundary for this raw caller.
            var repositoryProxy=new org.springframework.aop.framework.ProxyFactory(h.dependency(SpatialUnitsMetadataRepository.class));
            repositoryProxy.addAdvice(new org.springframework.transaction.interceptor.TransactionInterceptor(h.transactions,new org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource()));
            ReflectionTestUtils.setField(units,"spatialUnitsMetadataRepo",repositoryProxy.getProxy());
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            var ogc=mock(OGCWebServiceManager.class);when(ogc.publishDbLayerAsOgcService(any(),any(),any(),any())).thenThrow(new IllegalStateException("Synthetic partial independent write failure"));
            ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
            assertThrows(IllegalStateException.class,()->units.deleteSingleSpatialUnitFeatureRecordsByFeatureId("b3-circle","SR2"));
            assertEquals(1,called.get());
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_circle_features WHERE \"ID\"='SR2'",Integer.class));
            System.out.println("R7_ORDER_EVENT NO_OUTER_TRANSACTION actual_spatial_finally=true old_r7_released=true");
        }
    }

    @Test void failedBoundaryCallbackKeepsContributionsClosedUntilNormalPendingRetry() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();seedReference(h);var c=new Components(h);var failDiscovery=new AtomicBoolean();
            var raw=spy(new BoundaryAssignmentTransactions(c.locks,c.assignments));ReflectionTestUtils.setField(raw,"entityManager",h.em);optionalAccess(raw,c.access);
            doAnswer(call->{if(failDiscovery.get())throw new IllegalStateException("Synthetic callback discovery failure");return call.callRealMethod();}).when(raw).affected(any());
            var updater=new BoundaryAssignmentUpdater((BoundaryAssignmentTransactions)h.transactional(raw));updater.synchronizeAll();
            var units=(SpatialUnitsManager)h.beans.get(SpatialUnitsManager.class);ReflectionTestUtils.setField(units,"spatialAccessLocks",c.locks);
            ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",updater)).getBeanProvider(BoundaryAssignmentUpdater.class));
            ReflectionTestUtils.setField(units,"ogcServiceManager",mock(OGCWebServiceManager.class));
            var spatial=(SpatialUnitsManager)h.transactional(units);failDiscovery.set(true);
            try {
                assertTrue(spatial.deleteSingleSpatialUnitFeatureRecordsByFeatureId("b3-circle","SR2"));
                assertTrue(BoundaryAssignmentBlocklist.isBlocked(GRANT.toString()));
                h.principal("kommune_a");assertTrue(JSON.readTree(spatial.getAllSpatialUnitFeatures("b3-circle","original",h.provider)).path("features").isEmpty());
                assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001",Integer.class));
            } finally {failDiscovery.set(false);updater.retryPending();}
            assertFalse(BoundaryAssignmentBlocklist.isBlocked(GRANT.toString()));
            assertFalse(JSON.readTree(spatial.getAllSpatialUnitFeatures("b3-circle","original",h.provider)).path("features").isEmpty());
            System.out.println("R7_ORDER_EVENT CALLBACK_ERROR_CLOSED_AND_PENDING_RETRY_REOPENED");
        }
    }

    @ParameterizedTest @ValueSource(ints={0,1,2,3,4,5,6})
    void allSevenSpatialEntriesAcquireG7AndTargetBeforeR7AndRejectProtectedTargets(int path) throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newSingleThreadExecutor();PrivateResultAccess.Lease read=null;
        try {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,501+path)));var c=new Components(h);
            var units=(SpatialUnitsManager)h.beans.get(SpatialUnitsManager.class);ReflectionTestUtils.setField(units,"spatialAccessLocks",c.locks);
            var guard=new SpatialAccessTargetGuard(c.locks,h.dependency(SpatialAccessGrantRepository.class));optionalAccess(guard,c.access);ReflectionTestUtils.setField(units,"spatialAccessTargetGuard",h.transactional(guard));
            var spatial=(SpatialUnitsManager)h.transactional(units);read=c.access.readLock();
            var future=workers.submit(()->{
                switch(path) {
                    case 0 -> spatial.deleteAllSpatialUnitFeaturesByDatasetById("b3-circle");
                    case 1 -> spatial.deleteSpatialUnitDatasetById("b3-circle");
                    case 2 -> spatial.updateFeatures(new SpatialUnitPUTInputType(),"b3-circle");
                    case 3 -> spatial.updateMetadata(new SpatialUnitPATCHInputType("Synthetic circle",
                            new CommonMetadataType("contact","source","description",CommonMetadataType.UpdateIntervalEnum.YEARLY)
                                    .sridEPSG(java.math.BigDecimal.valueOf(3857))),"b3-circle");
                    case 4 -> spatial.deleteSingleSpatialUnitFeatureRecordsByFeatureId("b3-circle","SR1");
                    case 5 -> spatial.deleteSingleSpatialUnitFeatureRecordByRecordId("b3-circle","SR1","1");
                    case 6 -> spatial.updateFeatureRecordByRecordId("{}","b3-circle","SR1","1");
                    default -> throw new AssertionError(path);
                }
                return null;
            });
            waitForR7Waiter(h);assertG7AndTargetHeldBeforeR7(h);read.close();read=null;
            assertThrows(ExecutionException.class,()->future.get(20,TimeUnit.SECONDS));
            assertEquals(1,db(h).queryForObject("SELECT generation FROM b3_private_result_guard WHERE indicator_id='N'",Integer.class));
            assertEquals(2,db(h).queryForObject("SELECT count(*) FROM b3_circle_features WHERE \"ID\" IN ('SR1','SR2')",Integer.class));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001",Integer.class));
        } finally {if(read!=null)read.close();workers.shutdown();if(workers.awaitTermination(30,TimeUnit.SECONDS))h.close();else fail("Regular workers unresolved; fixture retained");}
    }
}
