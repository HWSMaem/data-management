package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import de.hsbo.kommonitor.datamanagement.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.*;
import java.sql.DriverManager;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Regular HTTP/manager paths only, with isolated synthetic data and normal shutdown. */
class PrivateResultRegularPathsTest {
    static final ObjectMapper JSON=new ObjectMapper();
    static JdbcTemplate db(PrivateResultHarness h){return new JdbcTemplate((javax.sql.DataSource)h.beans.get(javax.sql.DataSource.class));}
    static ObjectNode wire(ObjectNode b){return (ObjectNode)b.path("privateResult");}
    static ObjectNode source(ObjectNode b){return (ObjectNode)wire(b).path("targetTimes").get(0).path("sources").get(0);}
    static void digest(ObjectNode b){wire(b).put("outputDigest",PrivateResultWire.outputDigest(b,"N",wire(b).path("targetSpatialUnitId").asText()));}
    static void ok(MvcResult r)throws Exception{assertEquals(200,r.getResponse().getStatus(),r.getResponse().getContentAsString());}
    static MvcResult get(PrivateResultHarness h,String path) {
        return new TransactionTemplate(h.transactions).execute(tx->{
            try{return h.mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path).accept("application/json").param("simplifyGeometries","original").param("format","gpkg")).andReturn();}
            catch(Exception e){throw new IllegalStateException(e);}finally{tx.setRollbackOnly();}
        });
    }
    static JsonNode manifest(PrivateResultHarness h)throws Exception{return JSON.readTree(db(h).queryForObject("SELECT manifest::text FROM b3_private_result_revision r JOIN b3_private_result_guard g ON g.active_revision=r.id WHERE g.indicator_id='N'",String.class));}
    static void sql(PrivateResultHarness h,String text){db(h).execute(text);h.em.clear();}
    static void sourcesOnly(ObjectNode body,int... ids) {
        var all=source(body).path("usedRecords").deepCopy();var used=source(body).putArray("usedRecords");
        for(int id:ids)used.add(all.get(id-1));
    }

    @Test void realOutputPathsKeepEmptySchemaAndDenyRevokedResultsWithoutAFile() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            sql(h,"INSERT INTO metadataindicators(datasetid,datasetname,displayorder,isheadlineindicator,classificationtype,ispublic,owner_organizationalunitid,lastupdate) VALUES ('U','Uninvolved legacy metadata',30,false,0,false,'kommune_a',now())");
            ok(h.putPrivate(h.privateBody("2021-01-01",0,101)));
            var manager=(IndicatorsManager)h.beans.get(IndicatorsManager.class);
            var policy=new PermissionLevelInputType().isPublic(true).permissions(List.of("r7-create-a","b3-read-more"));
            assertEquals("N",manager.updateIndicatorPermissions(policy,"N"));
            assertEquals(409,assertThrows(PrivateResultWire.PrivateResultException.class,()->manager.updateIndicatorPermissions(policy,"N","b3-circle")).getStatusCode().value());
            var revision=db(h).queryForObject("SELECT active_revision::text FROM b3_private_result_guard WHERE indicator_id='N'",String.class);
            manager.updateIndicatorPermissions(new PermissionLevelInputType().isPublic(false).permissions(List.of("r7-create-a","b3-read-more","b3-read-b")),"N","b3-circle");
            manager.updateOwnership(new OwnerInputType().ownerId("weitere"),"N","b3-circle");
            assertEquals("weitere",db(h).queryForObject("SELECT owner_organizationalunitid FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class));
            assertEquals(revision,db(h).queryForObject("SELECT active_revision::text FROM b3_private_result_guard WHERE indicator_id='N'",String.class));
            for(var operation:List.<org.junit.jupiter.api.function.Executable>of(
                ()->manager.deleteIndicatorDatasetById("N"),()->manager.deleteIndicatorDatasetByIdAndSpatialUnitId("N","b3-circle"),
                ()->manager.deleteIndicatorDatasetByIdAndDate("N","b3-circle",java.math.BigDecimal.valueOf(2021),java.math.BigDecimal.ONE,java.math.BigDecimal.ONE),
                ()->manager.deleteSingleIndicatorFeatureRecordsByFeatureId("N","b3-circle","SR1"),
                ()->manager.deleteSingleIndicatorFeatureRecordByFeatureId("N","b3-circle","SR1","1")))
                assertEquals(409,assertThrows(PrivateResultWire.PrivateResultException.class,operation).getStatusCode().value());
            assertTrue(manager.deleteIndicatorDatasetById("U"));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM metadataindicators WHERE datasetid='U'",Integer.class));
            h.em.clear();h.principal("kommune_a");
            for(String suffix:List.of("","/2021/1/1","/without-geometry","/2021/1/1/without-geometry","/singleFeature/SR1","/singleFeature/SR1/singleFeatureRecord/1","/export","/2021/1/1/export"))ok(get(h,"/management/indicators/N/b3-circle"+suffix));
            de.hsbo.kommonitor.datamanagement.export.DataExportService unavailable=collection->{throw new java.io.IOException("synthetic-internal-storage-detail");};
            org.springframework.test.util.ReflectionTestUtils.setField(h.beans.get(de.hsbo.kommonitor.datamanagement.export.ExportServiceRepository.class),"exportServices",Map.of("gpkg",unavailable));
            var failed=get(h,"/management/indicators/N/b3-circle/export").getResponse();assertEquals(404,failed.getStatus());assertFalse(failed.getContentAsString().contains("synthetic-internal-storage-detail"));assertFalse(failed.containsHeader("Content-Disposition"));
            org.springframework.test.util.ReflectionTestUtils.setField(h.beans.get(de.hsbo.kommonitor.datamanagement.export.ExportServiceRepository.class),"exportServices",Map.of("gpkg",new de.hsbo.kommonitor.datamanagement.export.GeoPackageService()));
            assertEquals(404,get(h,"/management/public/indicators/N/b3-circle").getResponse().getStatus());
            String view=db(h).queryForObject("SELECT indicatorvaluetablename FROM indicatorspatialunits WHERE indicatormetadataid='N'",String.class);
            assertTrue(view.matches("P_[A-Za-z0-9_-]{22}_VIEW"));
            // Empty authorized target, with all source contributions still readable.
            sql(h,"DELETE FROM \""+view.replace("_VIEW","_VALUES")+"\"");
            for(String suffix:List.of("","/2021/1/1","/without-geometry","/2021/1/1/without-geometry")) {
                var r=get(h,"/management/indicators/N/b3-circle"+suffix);ok(r);assertEquals(0,JSON.readTree(r.getResponse().getContentAsByteArray()).path("features").size());
            }
            for(String suffix:List.of("/export","/2021/1/1/export")) {
                var r=get(h,"/management/indicators/N/b3-circle"+suffix);ok(r);
                Path file=Files.createTempFile("r7-regular-empty-",".gpkg");
                try {
                    Files.write(file,r.getResponse().getContentAsByteArray());
                    try(var c=DriverManager.getConnection("jdbc:sqlite:"+file);var s=c.createStatement()) {
                        try(var rows=s.executeQuery("SELECT table_name,srs_id FROM gpkg_contents WHERE data_type='features'")) {
                            assertTrue(rows.next());String table=rows.getString(1);assertEquals(4326,rows.getInt(2));
                            try(var count=c.createStatement();var empty=count.executeQuery("SELECT count(*) FROM \""+table+"\"")){assertTrue(empty.next());assertEquals(0,empty.getInt(1));}
                            assertFalse(rows.next());
                        }
                        try(var columns=s.executeQuery("SELECT column_name,srs_id FROM gpkg_geometry_columns")){assertTrue(columns.next());assertEquals(4326,columns.getInt(2));}
                    }
                } finally {Files.deleteIfExists(file);}
            }
            sql(h,"DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'");
            for(String suffix:List.of("","/2021/1/1","/without-geometry","/singleFeature/SR1","/singleFeature/SR1/singleFeatureRecord/1","/export","/2021/1/1/export")) {
                var r=get(h,"/management/indicators/N/b3-circle"+suffix).getResponse();assertEquals(404,r.getStatus());assertFalse(r.containsHeader("Content-Disposition"));assertFalse(r.getContentAsString().contains("sourceJoinId"));
            }
        }
    }

    @Test void partialIdsTimesAndCodeHistoryAreConservativeAndWholeTimeReplacementIsProven() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            var first=h.privateBody("2021-01-01",0,111);sourcesOnly(first,2);ok(h.putPrivate(first));
            var second=h.privateBody("2024-01-01",1,112);sourcesOnly(second,1);ok(h.putPrivate(second));
            var partial=h.privateBody("2021-01-01",2,113);sourcesOnly(partial,1);
            // Add a second physical target ID, then change only SR1.
            var value=((ObjectNode)partial.path("indicatorValues").get(0)).deepCopy();value.put("spatialReferenceKey","SR2");((ArrayNode)partial.path("indicatorValues")).add(value);digest(partial);ok(h.putPrivate(partial));
            // Previous full replacement covered the old SR1-only table. Next partial
            // update must retain its SR1 dependency and add the new SR2 dependency.
            var next=h.privateBody("2021-01-01",3,114);sourcesOnly(next,2);
            var env=(org.springframework.mock.env.MockEnvironment)h.beans.get(org.springframework.core.env.Environment.class);
            env.withProperty("DM_PRIVATE_RESULT_CODE_BINDINGS","{\"kommonitor-private-result-pe\":{\"synthetic-script\":\""+"b".repeat(64)+"\"}}");
            ((ObjectNode)wire(next).path("codeBindings").get(0)).put("sha256","b".repeat(64));
            ok(h.putPrivate(next));ok(h.putPrivate(next));
            var stored=manifest(h);assertEquals(2,stored.path("targetTimes").size());assertEquals(2,stored.path("codeBindings").size());
            var oldTime=stored.path("targetTimes").get(0);assertEquals(2,oldTime.path("sources").size());
            sql(h,"UPDATE \"b3_population_VALUES\" SET \"DATE_2021-01-01\"=123 WHERE \"ID\"='SR2'");ok(get(h,"/management/indicators/N/b3-circle/2024/1/1"));
            sql(h,"DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'");assertEquals(404,get(h,"/management/indicators/N/b3-circle/2024/1/1").getResponse().getStatus());
            sql(h,"INSERT INTO b3_spatial_access_grant_feature VALUES ('11111111-1111-1111-1111-111111111111','SR2')");h.writerPrincipal();
            var replacement=h.privateBody("2021-01-01",4,115);sourcesOnly(replacement,1);((ObjectNode)wire(replacement).path("codeBindings").get(0)).put("sha256","b".repeat(64));
            var other=((ObjectNode)replacement.path("indicatorValues").get(0)).deepCopy();other.put("spatialReferenceKey","SR2");((ArrayNode)replacement.path("indicatorValues")).add(other);digest(replacement);ok(h.putPrivate(replacement));
            assertEquals(1,manifest(h).path("targetTimes").get(0).path("sources").size());assertEquals(2,manifest(h).path("codeBindings").size());
            sql(h,"DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'");ok(get(h,"/management/indicators/N/b3-circle/2024/1/1"));
        }
    }

    @Test void firstBindingIsPerNaturalTargetAndPreservesOtherLevelsAndRejectsUnclassifiedRests() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,121)));
            sql(h,"INSERT INTO metadataspatialunits(datasetid,datasetname,dbtablename,isoutlinelayer,ispublic,sridepsg,owner_organizationalunitid,mandant_organizationalunitid,lastupdate) VALUES ('K','New synthetic level','b3_circle_features',false,true,4326,'kreis','kreis',now()),('L','Residual synthetic level','b3_circle_features',false,true,4326,'kreis','kreis',now())");
            var level=h.privateBody("2024-01-01",0,122);level.put("applicableSpatialUnit","New synthetic level");wire(level).put("targetSpatialUnitId","K");digest(level);
            ok(h.putPrivate(level));assertEquals(2,db(h).queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE indicator_id='N'",Integer.class));
            var existing=h.privateBody("2024-01-01",0,123);existing.put("applicableSpatialUnit","New synthetic level");wire(existing).put("targetSpatialUnitId","K");digest(existing);assertEquals(409,h.putPrivate(existing).getResponse().getStatus());
            sql(h,"CREATE TABLE \"synthetic_orphan_VALUES\"(\"ID\" text)");
            var rest=h.privateBody("2024-01-01",0,124);rest.put("applicableSpatialUnit","Residual synthetic level");wire(rest).put("targetSpatialUnitId","L");digest(rest);assertEquals(409,h.putPrivate(rest).getResponse().getStatus());
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE spatial_unit_id='L'",Integer.class));
            sql(h,"DROP TABLE \"synthetic_orphan_VALUES\"");
            sql(h,"CREATE VIEW \"synthetic_orphan_VIEW\" AS SELECT * FROM b3_circle_features");
            assertEquals(409,h.putPrivate(rest).getResponse().getStatus());sql(h,"DROP VIEW \"synthetic_orphan_VIEW\"");
            // A real preexisting unmarked join remains untouched and readable.
            sql(h,"INSERT INTO indicatorspatialunits(entryid,indicatormetadataid,indicatorname,indicatorvaluetablename,spatialunitid,spatialunitname,owner_organizationalunitid,ispublic) VALUES ('N-L','N','N','b3_rights_VIEW','L','Residual synthetic level','kommune_a',false)");
            assertEquals(409,h.putPrivate(rest).getResponse().getStatus());ok(get(h,"/management/indicators/N/L/2021/1/1"));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_private_result_guard WHERE spatial_unit_id='L'",Integer.class));
        }
    }

    @Test void actualSourceKindsSelectorsAndRecordBindingsAreCheckedWithExistingPolicies() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            sql(h,"INSERT INTO scriptmetadata(scriptid,name,indicatorid) VALUES ('synthetic-script','Synthetic','b3-population')");
            sql(h,"INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle')");
            sql(h,"INSERT INTO b3_spatial_access_grant_georesource VALUES ('11111111-1111-1111-1111-111111111111','b3-geo-a','b3-circle')");
            var manifest=wire(h.privateBody("2021-01-01",0,131));
            var original=(ObjectNode)manifest.path("targetTimes").get(0).path("sources").get(0);
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            for(String kind:List.of("INDICATOR","SPATIAL_UNIT","GEORESOURCE","PROCESS_SCRIPT")) {
                var candidate=manifest.deepCopy();var input=(ObjectNode)candidate.path("targetTimes").get(0).path("sources").get(0);input.put("resourceType",kind);
                if(!kind.equals("INDICATOR")){input.putNull("sourceJoinId");for(JsonNode r:input.path("usedRecords"))((ObjectNode)r).putArray("valueTimes");}
                if(kind.equals("SPATIAL_UNIT"))input.put("resourceId","b3-circle");
                if(kind.equals("GEORESOURCE")){input.put("resourceId","b3-geo-a");var records=input.putArray("usedRecords");var r=original.path("usedRecords").get(0).deepCopy();((ObjectNode)r).put("featureId","inside-sr1").putArray("valueTimes");records.add(r);}
                if(kind.equals("PROCESS_SCRIPT")){input.put("resourceId","synthetic-script");input.putNull("spatialUnitId");input.put("readMode","UNDATED");input.putNull("date");input.putObject("selector").put("type","RESOURCE").putObject("parameters");input.putArray("usedRecords");}
                try(var lock=access.readLock()){access.requireSources(candidate,h.provider);}
                input.put("resourceId","missing-synthetic-resource");
                try(var lock=access.readLock()){assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->access.requireSources(candidate,h.provider)).getStatusCode().value());}
            }
            for(String selector:List.of("FEATURE_COLLECTION","VALUES_WITHOUT_GEOMETRY","SINGLE_FEATURE","SINGLE_FEATURE_RECORD")) {
                var candidate=manifest.deepCopy();var input=(ObjectNode)candidate.path("targetTimes").get(0).path("sources").get(0);
                input.put("readMode","UNDATED");input.putNull("date");var selection=input.putObject("selector");selection.put("type",selector);var parameters=selection.putObject("parameters");
                if(!selector.equals("VALUES_WITHOUT_GEOMETRY"))parameters.put("simplifyGeometries","original");
                if(selector.startsWith("SINGLE")){parameters.put("featureId","SR1");input.putArray("usedRecords").add(original.path("usedRecords").get(0));}
                if(selector.equals("SINGLE_FEATURE_RECORD"))parameters.put("featureRecordId","1");
                try(var lock=access.readLock()){access.requireSources(candidate,h.provider);}
            }
            for(String field:List.of("recordId","validStartDate","geometryDate")) {
                var candidate=manifest.deepCopy();((ObjectNode)candidate.path("targetTimes").get(0).path("sources").get(0).path("usedRecords").get(0)).putNull(field);
                try(var lock=access.readLock()){assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->access.requireSources(candidate,h.provider)).getStatusCode().value(),field);}
            }
            var resource=manifest.deepCopy();var input=(ObjectNode)resource.path("targetTimes").get(0).path("sources").get(0);input.put("readMode","UNDATED");input.putNull("date");input.putObject("selector").put("type","RESOURCE").putObject("parameters");input.putArray("usedRecords");
            try(var lock=access.readLock()){assertThrows(PrivateResultWire.PrivateResultException.class,()->access.requireSources(resource,h.provider));}
            ((ArrayNode)resource.path("targetTimes").get(0).path("sources")).add(original);
            try(var lock=access.readLock()){access.requireSources(resource,h.provider);}
        }
    }
    @Test void publicMetadataDoesNotExposeRegionalValuesOfAPrivateJoinEvenWithPublicSources() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,141)));
            sql(h,"INSERT INTO regionalreferencevaluetype(mappingid,referencedate,regionalsum,regionalaverage,spatiallyunassignable) VALUES ('r7-public-reference','2021-01-01',100,100,0)");
            sql(h,"INSERT INTO metadataindicators_regionalreferencevalues VALUES ('N','r7-public-reference')");
            ((IndicatorsManager)h.beans.get(IndicatorsManager.class)).updateIndicatorPermissions(new PermissionLevelInputType().isPublic(true).permissions(List.of("r7-create-a","b3-read-more")),"N");
            sql(h,"UPDATE indicatorspatialunits SET ispublic=true WHERE entryid='b3-join-population'");
            sql(h,"UPDATE metadataindicators SET ispublic=true WHERE datasetid='b3-population'");
            var metadata=get(h,"/management/public/indicators/N");ok(metadata);
            var values=JSON.readTree(metadata.getResponse().getContentAsByteArray()).path("regionalReferenceValues");
            for(var value:values){assertTrue(value.path("regionalSum").isNull());assertTrue(value.path("regionalAverage").isNull());}
            assertEquals(404,get(h,"/management/public/indicators/N/b3-circle").getResponse().getStatus());
        }
    }
    @Test void identitySourceAndConfigurationErrorsHaveNoTargetEffects() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();var base=h.privateBody("2021-01-01",0,151);
            for(String field:List.of("actorSubject","producerId","targetSpatialUnitId","sourceJoinId","spatialUnitId","resourceId")) {
                var wrong=base.deepCopy();
                if(field.equals("producerId"))wire(wrong).put(field,"kommonitor-private-result-pa");
                else if(Set.of("sourceJoinId","spatialUnitId","resourceId").contains(field))source(wrong).put(field,"missing-synthetic-binding");
                else wire(wrong).put(field,"missing-synthetic-binding");
                var result=h.putPrivate(wrong).getResponse();assertEquals(field.equals("targetSpatialUnitId")?400:403,result.getStatus(),field+" "+result.getContentAsString());
                assertFalse(result.getContentAsString().contains("missing-synthetic-binding"));assertFalse(result.getContentAsString().contains("SELECT"));
            }
            var env=(org.springframework.mock.env.MockEnvironment)h.beans.get(org.springframework.core.env.Environment.class);
            String producers=env.getProperty("DM_PRIVATE_RESULT_PRODUCERS"),codes=env.getProperty("DM_PRIVATE_RESULT_CODE_BINDINGS");
            env.withProperty("DM_PRIVATE_RESULT_PRODUCERS","[]");assertEquals(503,h.putPrivate(base).getResponse().getStatus());env.withProperty("DM_PRIVATE_RESULT_PRODUCERS",producers);
            env.withProperty("DM_PRIVATE_RESULT_CODE_BINDINGS","{}");assertEquals(503,h.putPrivate(base).getResponse().getStatus());env.withProperty("DM_PRIVATE_RESULT_CODE_BINDINGS",codes);
            var missing=new TransactionTemplate(h.transactions).execute(status->{try{return h.mvc.perform(put("/management/indicators/N").contentType("application/json").content(base.toString())).andReturn().getResponse();}catch(Exception e){throw new IllegalStateException(e);}});assertEquals(401,missing.getStatus());
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM b3_private_result_guard",Integer.class));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM indicatorspatialunits WHERE indicatormetadataid='N'",Integer.class));
            ok(h.putPrivate(base));
        }
    }
    @Test void mergedLimitReturns413BeforeBlockingOrChangingAnyStoredValue() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();var first=h.privateBody("2021-01-01",0,161);
            var second=((ObjectNode)first.path("indicatorValues").get(0)).deepCopy();second.put("spatialReferenceKey","SR2");((ArrayNode)first.path("indicatorValues")).add(second);digest(first);ok(h.putPrivate(first));
            var previous=(ObjectNode)manifest(h);var original=previous.path("targetTimes").get(0).path("sources").get(0).deepCopy();var repeated=((ObjectNode)previous.path("targetTimes").get(0)).putArray("sources");for(int i=0;i<256;i++)repeated.add(original);
            db(h).update("UPDATE b3_private_result_revision SET manifest=?::jsonb,manifest_digest=? WHERE id=(SELECT active_revision FROM b3_private_result_guard WHERE indicator_id='N')",previous.toString(),PrivateResultWire.digest(previous));
            var partial=h.privateBody("2021-01-01",1,162);sourcesOnly(partial,1);
            assertEquals(413,h.putPrivate(partial).getResponse().getStatus());
            assertEquals(1,db(h).queryForObject("SELECT generation FROM b3_private_result_guard WHERE indicator_id='N'",Integer.class));
            assertEquals("ACTIVE",db(h).queryForObject("SELECT state FROM b3_private_result_guard WHERE indicator_id='N'",String.class));
            assertEquals(256,manifest(h).path("targetTimes").get(0).path("sources").size());
        }
    }
}
