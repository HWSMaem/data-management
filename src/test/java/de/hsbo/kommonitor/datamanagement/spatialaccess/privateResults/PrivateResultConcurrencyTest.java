package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.export.*;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.concurrent.*;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Ordinary threads only. No process control, cancellation or replacement runtime. */
class PrivateResultConcurrencyTest {
    static void await(CountDownLatch gate) {try{if(!gate.await(45,TimeUnit.SECONDS))throw new AssertionError("Regular thread gate not reached");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}
    static void waitForPrivateWaiters(PrivateResultHarness h,int minimum) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(System.nanoTime()<end) {
            if(db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND NOT granted",Integer.class)>=minimum)return;
            Thread.sleep(20);
        }
        fail("No database-observed private-result waiter");
    }
    @Test void sameExpectedGenerationHasOneHttpWinnerAndValueNeutralConflictLoser() throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newFixedThreadPool(2);boolean complete=false;
        try {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,301)));
            var start=new CountDownLatch(1);var ready=new CountDownLatch(2);
            var bodies=new ArrayList<ObjectNode>();
            for(int i=0;i<2;i++){var b=h.privateBody("2021-01-01",1,302+i);((ObjectNode)b.path("indicatorValues").get(0).path("valueMapping").get(0)).put("indicatorValue",200+i);var second=((ObjectNode)b.path("indicatorValues").get(0)).deepCopy();second.put("spatialReferenceKey","SR2");((com.fasterxml.jackson.databind.node.ArrayNode)b.path("indicatorValues")).add(second);digest(b);bodies.add(b);}
            var futures=new ArrayList<Future<Integer>>();
            for(var body:bodies)futures.add(workers.submit(()->{h.writerPrincipal();ready.countDown();await(start);return h.putPrivate(body).getResponse().getStatus();}));
            await(ready);start.countDown();int a=futures.get(0).get(45,TimeUnit.SECONDS),b=futures.get(1).get(45,TimeUnit.SECONDS);
            assertEquals(Set.of(200,409),new HashSet<>(List.of(a,b)));
            assertEquals(2,db(h).queryForObject("SELECT generation FROM b3_private_result_guard WHERE indicator_id='N'",Integer.class));
            String write=db(h).queryForObject("SELECT write_id::text FROM b3_private_result_revision r JOIN b3_private_result_guard g ON r.id=g.active_revision WHERE g.indicator_id='N'",String.class);
            assertEquals(wire(bodies.get(a==200?0:1)).path("writeId").asText(),write);
            h.principal("kommune_a");var read=get(h,"/management/indicators/N/b3-circle/2021/1/1");ok(read);
            var rows=JSON.readTree(read.getResponse().getContentAsByteArray()).path("features");assertEquals(2,rows.size());for(var row:rows)assertEquals(a==200?200:201,row.path("properties").path("DATE_2021-01-01").asInt());
            var materializing=new CountDownLatch(1);var finish=new CountDownLatch(1);
            DataExportService real=new GeoPackageService();
            DataExportService delayed=collection->{materializing.countDown();await(finish);return real.createExportFile(collection);};
            ReflectionTestUtils.setField(h.beans.get(ExportServiceRepository.class),"exportServices",Map.of("gpkg",delayed));
            var oldExport=workers.submit(()->{h.principal("kommune_a");return get(h,"/management/indicators/N/b3-circle/export");});await(materializing);
            var fresh=bodies.get(0).deepCopy();wire(fresh).put("writeId","00000000-0000-4000-8000-000000000304").put("expectedGeneration",2);
            for(var value:fresh.path("indicatorValues"))((ObjectNode)value.path("valueMapping").get(0)).put("indicatorValue",400);digest(fresh);
            var writer=workers.submit(()->{h.writerPrincipal();return h.putPrivate(fresh);});
            try{waitForPrivateWaiters(h,1);}finally{finish.countDown();}
            var old=oldExport.get(45,TimeUnit.SECONDS);ok(old);assertEquals("2",old.getResponse().getHeader("X-Kommonitor-Private-Result-Generation"));ok(writer.get(45,TimeUnit.SECONDS));
            var file=java.nio.file.Files.createTempFile("r7-regular-generation-",".gpkg");
            try {
                java.nio.file.Files.write(file,old.getResponse().getContentAsByteArray());
                try(var c=java.sql.DriverManager.getConnection("jdbc:sqlite:"+file);var s=c.createStatement();var table=s.executeQuery("SELECT table_name FROM gpkg_contents WHERE data_type='features'")) {
                    assertTrue(table.next());try(var query=c.createStatement();var values=query.executeQuery("SELECT \"DATE_2021-01-01\" FROM \""+table.getString(1)+"\"")){int count=0;while(values.next()){assertEquals(a==200?200:201,values.getInt(1));count++;}assertEquals(2,count);}
                }
            } finally{java.nio.file.Files.deleteIfExists(file);}
            h.principal("kommune_a");var current=get(h,"/management/indicators/N/b3-circle");ok(current);assertEquals("3",current.getResponse().getHeader("X-Kommonitor-Private-Result-Generation"));
            rows=JSON.readTree(current.getResponse().getContentAsByteArray()).path("features");assertEquals(2,rows.size());for(var row:rows)assertEquals(400,row.path("properties").path("DATE_2021-01-01").asInt());
            complete=true;
        } finally {workers.shutdown();if(workers.awaitTermination(20,TimeUnit.SECONDS))h.close();else System.err.println("Regular workers unresolved; fixture retained for inspection");}
    }

    @Test void realExportRetainsItsDecisionThenGrantCommitClosesReadAndWriteWithoutLockCycle() throws Exception {
        var h=new PrivateResultHarness();var workers=Executors.newFixedThreadPool(3);boolean complete=false;
        var materializing=new CountDownLatch(1);var finishExport=new CountDownLatch(1);var methodReturned=new CountDownLatch(1);var commitGrant=new CountDownLatch(1);
        try {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,311)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var locks=new SpatialAccessLocks();ReflectionTestUtils.setField(locks,"entityManager",h.em);
            var lockProxy=(SpatialAccessLocks)h.transactional(locks);
            // Only the already seeded synthetic organization catalogue is adapted.
            // Authorization, repositories, grant manager, transactions and the global grant lock are real.
            var organizations=org.mockito.Mockito.mock(OrganizationalUnitManager.class);
            org.mockito.Mockito.when(organizations.getOrganizationalUnits(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(new OrganizationalUnitOverviewType().organizationalUnitId("kommune_a")));
            var boundaryProvider=new org.springframework.beans.factory.support.StaticListableBeanFactory().getBeanProvider(BoundaryAssignmentService.class);
            var grant=new SpatialAccessGrantManager(h.dependency(SpatialAccessGrantRepository.class),h.dependency(SpatialUnitsMetadataRepository.class),h.dependency(GeoresourcesMetadataRepository.class),organizations,lockProxy,boundaryProvider);
            ReflectionTestUtils.setField(grant,"entityManager",h.em);ReflectionTestUtils.setField(grant,"privateResults",access);var grantProxy=(SpatialAccessGrantManager)h.transactional(grant);
            var assignments=new BoundaryAssignmentService(lockProxy,h.dependency(SpatialUnitsMetadataRepository.class));ReflectionTestUtils.setField(assignments,"entityManager",h.em);
            var boundary=new BoundaryAssignmentTransactions(lockProxy,(BoundaryAssignmentService)h.transactional(assignments));ReflectionTestUtils.setField(boundary,"entityManager",h.em);
            var updater=new BoundaryAssignmentUpdater((BoundaryAssignmentTransactions)h.transactional(boundary));
            DataExportService real=new GeoPackageService();
            DataExportService delayed=collection->{materializing.countDown();await(finishExport);return real.createExportFile(collection);};
            ReflectionTestUtils.setField(h.beans.get(ExportServiceRepository.class),"exportServices",Map.of("gpkg",delayed));
            var export=workers.submit(()->{h.principal("kommune_a");return get(h,"/management/indicators/N/b3-circle/export");});await(materializing);
            var change=workers.submit(()->{
                var actor=new GroupBasedAuthInfoProvider(SyntheticCircle.token("kreis"),(de.hsbo.kommonitor.datamanagement.auth.token.TokenParser)new JwtTokenParser());
                return new TransactionTemplate(h.transactions).execute(status->{
                    // The product caller acquires the grant, target and private-result locks itself. No test lease
                    // may conceal a reversed first acquisition.
                    grantProxy.update(UUID.fromString("11111111-1111-1111-1111-111111111111"),new SpatialAccessGrantInput("b3-circle","kommune_a","A").featureIds(Set.of("SR1")),actor);
                    methodReturned.countDown();await(commitGrant);return true;
                });
            });
            waitForPrivateWaiters(h,1);
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM pg_locks WHERE locktype='advisory' AND objid="+(SpatialAccessLocks.G7_ADVISORY_LOCK_KEY&0xffffffffL)+" AND NOT granted",Integer.class));
            finishExport.countDown();var exported=export.get(45,TimeUnit.SECONDS);ok(exported);assertEquals("1",exported.getResponse().getHeader("X-Kommonitor-Private-Result-Generation"));
            assertTrue(exported.getResponse().getContentAsByteArray().length>1000);
            await(methodReturned);assertFalse(change.isDone());
            // The manager method has returned, but its enclosing transaction has
            // neither committed nor released its source-rights exclusion.
            assertEquals(1,db(h).queryForObject("SELECT count(*) FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'",Integer.class));
            var read=workers.submit(()->{h.principal("kommune_a");return get(h,"/management/indicators/N/b3-circle").getResponse().getStatus();});
            var body=h.privateBody("2024-01-01",1,312);
            var write=workers.submit(()->{h.writerPrincipal();return h.putPrivate(body).getResponse().getStatus();});
            waitForPrivateWaiters(h,2);commitGrant.countDown();assertTrue(change.get(45,TimeUnit.SECONDS));
            assertEquals(404,read.get(45,TimeUnit.SECONDS));assertEquals(403,write.get(45,TimeUnit.SECONDS));
            assertEquals(1,db(h).queryForObject("SELECT generation FROM b3_private_result_guard WHERE indicator_id='N'",Integer.class));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'",Integer.class));
            complete=true;
        } finally {finishExport.countDown();commitGrant.countDown();workers.shutdown();if(workers.awaitTermination(20,TimeUnit.SECONDS))h.close();else System.err.println("Regular workers unresolved; fixture retained for inspection");}
    }
}
