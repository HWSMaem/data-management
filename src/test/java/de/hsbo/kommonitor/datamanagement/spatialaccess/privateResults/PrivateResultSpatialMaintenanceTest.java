package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.features.management.IndicatorDatabaseHandler;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

class PrivateResultSpatialMaintenanceTest {
    @Test void changedTypeModifierWithIdenticalValuesCannotActivate() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,750)));
            var service=maintenance(h);var ticket=prepare(h,service,"b3-circle",false);
            String view=db(h).queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class);
            db(h).execute("DROP VIEW \""+view+"\"");
            db(h).execute("ALTER TABLE \""+view.replace("_VIEW","_VALUES")+"\" ALTER COLUMN \"ID\" TYPE varchar(1024)");
            new TransactionTemplate(h.transactions).executeWithoutResult(status->{try{IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(view,h.dependency(SpatialUnitsMetadataRepository.class).findByDatasetId("b3-circle"));}catch(Exception e){throw new IllegalStateException(e);}});
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider),"A changed value-table type modifier must invalidate the before-proof");
        }
    }
    @ParameterizedTest @ValueSource(strings={"maintenance-before-write","maintenance-after-write"})
    void realCallerDeathAndRestartNeverReopenDurableMaintenance(String phase) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,740)));
            String url;try(var c=h.database.connection()){url=c.getMetaData().getURL();}
            var directory=Path.of("target/private-result-maintenance");Files.createDirectories(directory);
            var crashed=launch(directory,url,phase);
            assertTrue(crashed.waitFor(35,TimeUnit.SECONDS));assertEquals(phase.equals("maintenance-before-write")?43:44,crashed.exitValue());
            var guard=((PrivateResultAccess)h.beans.get(PrivateResultAccess.class)).guard("N","b3-circle");
            assertEquals("BLOCKED",guard.get("state"));assertEquals(1,((Number)guard.get("generation")).longValue());assertEquals("SPATIAL_MAINTENANCE",guard.get("error_code"));
            if(phase.equals("maintenance-after-write"))assertEquals("partial-maintenance",db(h).queryForObject("SELECT \"NAME\" FROM b3_circle_features WHERE \"ID\"='SR1'",String.class));
            var restart=launch(directory,url,"restart-read-"+phase);
            assertTrue(restart.waitFor(35,TimeUnit.SECONDS));assertEquals(0,restart.exitValue());
            assertTrue(Files.readString(directory.resolve("restart-read-"+phase+".log")).contains("RESTART_CLOSED=404"));
            assertEquals(guard,((PrivateResultAccess)h.beans.get(PrivateResultAccess.class)).guard("N","b3-circle"));
        }
    }
    private static Process launch(Path directory,String url,String phase) throws Exception {
        String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        Path arguments=directory.resolve(phase+".args");
        String mode=phase.startsWith("restart-read")?"restart-read":phase;
        Files.writeString(arguments,"-Xmx256m\n-cp\n\""+classpath.replace('\\','/')+"\"\n"+PrivateResultCrashWriter.class.getName()+"\n\""+url+"\"\n"+mode+"\nunused\n");
        return new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"@"+arguments).redirectErrorStream(true).redirectOutput(directory.resolve(phase+".log").toFile()).start();
    }
    static PrivateResultSpatialMaintenance maintenance(PrivateResultHarness h) throws Exception {
        var locks=new SpatialAccessLocks();ReflectionTestUtils.setField(locks,"entityManager",h.em);
        var raw=new PrivateResultSpatialMaintenance((PrivateResultAccess)h.beans.get(PrivateResultAccess.class),(PrivateResultTransactions)h.beans.get(PrivateResultTransactions.class),
                (SpatialAccessLocks)h.transactional(locks),h.dependency(IndicatorSpatialUnitsRepository.class),h.dependency(SpatialUnitsMetadataRepository.class),h.dependency(SpatialAccessGrantRepository.class),
                (javax.sql.DataSource)h.beans.get(javax.sql.DataSource.class),h.transactions);
        return (PrivateResultSpatialMaintenance)h.transactional(raw);
    }
    static PrivateResultSpatialMaintenance.Ticket prepare(PrivateResultHarness h,PrivateResultSpatialMaintenance service,String level,boolean rollback) {
        return new TransactionTemplate(h.transactions).execute(status->{
            var ticket=service.prepare(level,h.provider);
            try(var independent=h.database.connection();var statement=independent.createStatement();var rows=statement.executeQuery("SELECT state,pending_write_id FROM b3_private_result_guard WHERE indicator_id='N'")) {
                assertTrue(rows.next());assertEquals("BLOCKED",rows.getString(1));assertEquals(ticket.id(),rows.getObject(2));
                // This independent commit occurs only after the durable guard is visible.
                statement.executeUpdate("UPDATE b3_circle_features SET \"NAME\"=\"NAME\" WHERE \"ID\"='SR1'");
            }catch(Exception e){throw new IllegalStateException(e);}
            if(rollback)status.setRollbackOnly();return ticket;
        });
    }
    static void level(PrivateResultHarness h,String id) {
        db(h).execute("CREATE TABLE "+id+"_features AS SELECT * FROM b3_circle_features");
        db(h).update("INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,lastupdate,owner_organizationalunitid) SELECT ?,?,?,false,false,sridepsg,lastupdate,owner_organizationalunitid FROM metadataspatialunits WHERE datasetid='b3-circle'",id,id,id+"_features");
        db(h).update("INSERT INTO metadataspatialunits_permissions SELECT ?,permission_id FROM metadataspatialunits_permissions WHERE metadataspatialunits_id='b3-circle'",id);
        db(h).update("INSERT INTO metadataspatialunits_permissions VALUES (?,'b3-read-more')",id);
        db(h).update("INSERT INTO gt_pk_metadata(table_schema,table_name,pk_column,pk_column_idx,pk_policy) VALUES ('public',?,'fid',1,'autogenerated')",id+"_features");h.em.clear();
    }
    static ObjectNode geometryOrigin(PrivateResultHarness h,String level,int write) throws Exception {
        var manifest=wire(h.privateBody("2021-01-01",0,write)).deepCopy();
        var input=(ObjectNode)manifest.path("targetTimes").get(0).path("sources").get(0);
        input.put("resourceType","SPATIAL_UNIT").put("resourceId",level).put("spatialUnitId",level).putNull("sourceJoinId");
        for(var used:input.path("usedRecords"))((ObjectNode)used).putArray("valueTimes");return manifest;
    }
    static PrivateResultTransactions.Pending marked(PrivateResultHarness h,String id,String level,String join,ObjectNode manifest,long expected) {
        manifest.put("targetSpatialUnitId",level).put("expectedGeneration",expected);
        var tx=(PrivateResultTransactions)h.beans.get(PrivateResultTransactions.class);
        var pending=tx.block(id,level,manifest,manifest,PrivateResultWire.digest(manifest),expected);tx.activate(pending,join);return pending;
    }
    @Test void referenceSelectionUsesContributingGrantAndRejectsFailedBoundaryProof() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();level(h,"used_reference");level(h,"unrelated_reference");
            db(h).execute("UPDATE b3_spatial_access_grant SET reference_spatial_unit_id='used_reference',reference_feature_id='SR1',assignment_status='AKTUELL',assignment_computed_at=now(),assignment_message='' WHERE organizational_unit_id='kommune_a'");
            db(h).execute("INSERT INTO b3_spatial_access_grant(id,spatial_unit_id,organizational_unit_id,name,created_at,updated_at,reference_spatial_unit_id,reference_feature_id,assignment_status,assignment_computed_at,assignment_message) VALUES ('22222222-2222-2222-2222-222222222222','b3-circle','kommune_b','Unrelated reference',now(),now(),'unrelated_reference','SR1','AKTUELL',now(),'')");
            db(h).execute("INSERT INTO b3_spatial_access_grant_feature VALUES ('22222222-2222-2222-2222-222222222222','SR1')");
            ok(h.putPrivate(h.privateBody("2021-01-01",0,721)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var service=maintenance(h);var before=access.guard("N","b3-circle");
            var unaffected=new TransactionTemplate(h.transactions).execute(status->service.prepare("unrelated_reference",h.provider));
            assertTrue(unaffected.targets().isEmpty());assertEquals(before,access.guard("N","b3-circle"));service.complete(unaffected,h.provider);
            var affected=prepare(h,service,"used_reference",false);assertEquals(1,affected.targets().size());
            db(h).execute("UPDATE b3_spatial_access_grant SET assignment_status='FEHLER' WHERE organizational_unit_id='kommune_a'");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(affected,h.provider));
            assertEquals("FAILED",access.guard("N","b3-circle").get("state"));
        }
    }
    @Test void missingHistoricalAttributionAbortsBeforeAnyGuardChange() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,722)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var before=access.guard("N","b3-circle");
            var bad=(ObjectNode)manifest(h);var input=(ObjectNode)bad.path("targetTimes").get(0).path("sources").get(0);input.put("sourceJoinId","missing-original-join");
            db(h).update("UPDATE b3_private_result_revision SET manifest=?::jsonb,manifest_digest=? WHERE indicator_id='N'",PrivateResultWire.canonical(bad),PrivateResultWire.digest(bad));
            var service=maintenance(h);
            assertThrows(PrivateResultWire.PrivateResultException.class,()->new TransactionTemplate(h.transactions).execute(status->service.prepare("b3-circle",h.provider)));
            assertEquals(before,access.guard("N","b3-circle"));
        }
    }
    static void target(PrivateResultHarness h,String id,String spatial) throws Exception {
        db(h).update("INSERT INTO metadataindicators(datasetid,datasetname,displayorder,isheadlineindicator,classificationtype,ispublic,owner_organizationalunitid,lastupdate) SELECT ?,?,20,false,0,false,'kommune_a',now()",id,id);
        db(h).execute("CREATE TABLE \""+id+"_VALUES\" AS SELECT fid,\"ID\",\"DATE_2021-01-01\" FROM \"b3_population_VALUES\"");
        new TransactionTemplate(h.transactions).executeWithoutResult(status->{try{IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName(id+"_VALUES",h.dependency(SpatialUnitsMetadataRepository.class).findByDatasetId(spatial));}catch(Exception e){throw new IllegalStateException(e);}});
        db(h).update("INSERT INTO indicatorspatialunits(entryid,indicatormetadataid,indicatorname,indicatorvaluetablename,spatialunitid,spatialunitname,owner_organizationalunitid,ispublic) VALUES (?,?,?,?,?,?,'kommune_a',false)",id+"-join",id,id,id+"_VIEW",spatial,spatial);
        db(h).update("INSERT INTO indicatorspatialunits_permissions VALUES (?,'r7-create-a'),(?,'b3-read-more')",id+"-join",id+"-join");h.em.clear();
    }
    @Test void historicalTransitiveSelectionPreservesUninvolvedCurrentSourceAndControl() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();level(h,"old_level");level(h,"control_level");
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var origin=geometryOrigin(h,"old_level",710);
            var old=marked(h,"b3-population","b3-circle","b3-join-population",origin,0);
            var next=geometryOrigin(h,"b3-circle",711);next.put("expectedGeneration",1);marked(h,"b3-population","b3-circle","b3-join-population",next,1);
            var body=h.privateBody("2021-01-01",0,712);source(body).put("privateResultRevision",old.revision().toString()).put("privateResultGeneration",1);digest(body);ok(h.putPrivate(body));
            var n=access.guard("N","b3-circle");target(h,"V","b3-circle");
            var v=wire(h.privateBody("2021-01-01",0,713)).deepCopy();var input=(ObjectNode)v.path("targetTimes").get(0).path("sources").get(0);
            input.put("resourceId","N").put("sourceJoinId",n.get("join_entry_id").toString()).put("privateResultRevision",n.get("active_revision").toString()).put("privateResultGeneration",1);
            var first=input.path("usedRecords").get(0).deepCopy();input.putArray("usedRecords").add(first);
            marked(h,"V","b3-circle","V-join",v,0);
            target(h,"U","control_level");marked(h,"U","control_level","U-join",geometryOrigin(h,"control_level",714),0);
            var control=access.guard("U","control_level");var current=access.guard("b3-population","b3-circle");
            var service=maintenance(h);var ticket=prepare(h,service,"old_level",false);
            assertEquals(Set.of("N","V"),ticket.targets().stream().map(PrivateResultTransactions.MaintenanceTarget::indicator).collect(java.util.stream.Collectors.toSet()));
            assertEquals(control,access.guard("U","control_level"));assertEquals(current,access.guard("b3-population","b3-circle"));
            var tx=(PrivateResultTransactions)h.beans.get(PrivateResultTransactions.class);var wrong=new ArrayList<>(ticket.targets());var last=wrong.get(1);
            wrong.set(1,new PrivateResultTransactions.MaintenanceTarget(last.indicator(),last.spatial(),"wrong-join",last.generation(),last.revision()));
            var closedN=access.guard("N","b3-circle");var closedV=access.guard("V","b3-circle");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->tx.restoreMaintenance(wrong,ticket.id()));
            assertEquals(closedN,access.guard("N","b3-circle"));assertEquals(closedV,access.guard("V","b3-circle"));
            service.complete(ticket,h.provider);
            assertEquals("ACTIVE",access.guard("N","b3-circle").get("state"));assertEquals("ACTIVE",access.guard("V","b3-circle").get("state"));
            assertEquals(control,access.guard("U","control_level"));assertEquals(current,access.guard("b3-population","b3-circle"));
        }
    }
    @Test void lostOriginalLeaseAndCompletionInsideTransactionRemainClosed() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,720)));
            var service=maintenance(h);
            var ticket=new TransactionTemplate(h.transactions).execute(status->{
                var pending=service.prepare("b3-circle",h.provider);
                assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(pending,h.provider));
                var pids=db(h).queryForList("SELECT pid FROM pg_locks WHERE locktype='advisory' AND classid=17321 AND objid=7001 AND granted",Integer.class);assertEquals(1,pids.size());
                db(h).queryForObject("SELECT pg_terminate_backend(?)",Boolean.class,pids.get(0));return pending;
            });
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider));
            assertEquals("BLOCKED",db(h).queryForObject("SELECT state FROM b3_private_result_guard WHERE indicator_id='N'",String.class));
        }
    }
    @Test void prepareCommitsBeforeIndependentWriteAndSurvivesCallerRollbackAndFreshContext() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,702)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var service=maintenance(h);
            var before=access.guard("N","b3-circle");
            var ticket=prepare(h,service,"b3-circle",true);
            var after=access.guard("N","b3-circle");
            assertEquals(before.get("generation"),after.get("generation"));assertEquals(before.get("active_revision"),after.get("pending_revision"));
            assertEquals("BLOCKED",after.get("state"));assertNotEquals(UUID.fromString("00000000-0000-4000-8000-000000000702"),ticket.id());
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider));
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            var restarted=new PrivateResultAccess((javax.sql.DataSource)h.beans.get(javax.sql.DataSource.class));
            assertEquals(ticket.id(),restarted.guard("N","b3-circle").get("pending_write_id"));
            assertThrows(PrivateResultWire.PrivateResultException.class,()->prepare(h,service,"b3-circle",false));
        }
    }
    @Test void strictRebuildRestoresUnchangedValuesAndOriginsAndRejectsOldTicket() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,703)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);var service=maintenance(h);var before=access.guard("N","b3-circle");
            String original=manifest(h).toString();
            var ticket=prepare(h,service,"b3-circle",false);
            service.complete(ticket,h.provider);
            var after=access.guard("N","b3-circle");assertEquals("ACTIVE",after.get("state"));assertEquals(before.get("generation"),after.get("generation"));assertEquals(before.get("active_revision"),after.get("active_revision"));assertEquals(original,manifest(h).toString());
            ok(get(h,"/management/indicators/N/b3-circle"));
            var newer=prepare(h,service,"b3-circle",false);var pending=access.guard("N","b3-circle");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider));service.fail(ticket);
            assertEquals(pending,access.guard("N","b3-circle"));
            service.complete(newer,h.provider);assertEquals("ACTIVE",access.guard("N","b3-circle").get("state"));
        }
    }
    @ParameterizedTest @ValueSource(strings={"values","origin","structure","viewFailure","referenceFailure"})
    void independentPartialChangesOrFailedProofNeverActivate(String fault) throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,704)));
            var service=maintenance(h);var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            String view=db(h).queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class);
            var ticket=prepare(h,service,"b3-circle",false);
            if(fault.equals("values"))db(h).execute("UPDATE \""+view.replace("_VIEW","_VALUES")+"\" SET \"DATE_2021-01-01\"=999");
            if(fault.equals("structure"))db(h).execute("ALTER TABLE \""+view.replace("_VIEW","_VALUES")+"\" ADD COLUMN unapproved text");
            if(fault.equals("origin"))db(h).execute("UPDATE b3_private_result_revision SET manifest_digest=repeat('b',64) WHERE indicator_id='N'");
            if(fault.equals("viewFailure"))db(h).execute("CREATE VIEW maintenance_blocker AS SELECT * FROM \""+view+"\"");
            if(fault.equals("referenceFailure"))db(h).execute("DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR1'");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->service.complete(ticket,h.provider));
            assertEquals("FAILED",access.guard("N","b3-circle").get("state"));
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
        }
    }
    @Test void staleProducerFailureCannotChangeMaintenanceWithSameRevisionAndGeneration() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,701)));
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var tx=(PrivateResultTransactions)h.beans.get(PrivateResultTransactions.class);
            var old=access.guard("N","b3-circle");
            var producer=new PrivateResultTransactions.Pending("N","b3-circle",((Number)old.get("generation")).longValue(),
                    (UUID)old.get("active_revision"),UUID.fromString("00000000-0000-4000-8000-000000000701"));
            UUID maintenance=UUID.randomUUID();
            db(h).update("UPDATE b3_private_result_guard SET state='BLOCKED',active_revision=null,pending_revision=?,pending_write_id=?,error_code='SPATIAL_MAINTENANCE' WHERE indicator_id='N'",producer.revision(),maintenance);
            var before=access.guard("N","b3-circle");
            tx.fail(producer);
            assertEquals(before,access.guard("N","b3-circle"),"A stale producer callback must not mutate another durable ticket");
            assertThrows(PrivateResultWire.PrivateResultException.class,()->tx.activate(producer,old.get("join_entry_id").toString()));
            var fresh=wire(h.privateBody("2021-01-01",1,731));
            assertThrows(PrivateResultWire.PrivateResultException.class,()->tx.blockRecovery("N","b3-circle",fresh,fresh,PrivateResultWire.digest(fresh),1,producer.revision(),java.util.UUID.randomUUID()));
            assertEquals(before,access.guard("N","b3-circle"));
        }
    }
}
