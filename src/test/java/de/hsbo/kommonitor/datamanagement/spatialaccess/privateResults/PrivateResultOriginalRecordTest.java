package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Original source identity, not a replacement with today's newer geometry. */
class PrivateResultOriginalRecordTest {
    private void start(PrivateResultHarness h) throws Exception {
        h.start();h.seedPrivateTarget();
    }

    @Test void datedOriginalSurvivesLaterClosureButRemovalRevocationAndAmbiguityClose() throws Exception {
        try(var h=new PrivateResultHarness()) {
            start(h);
            var original=get(h,"/management/indicators/b3-population/b3-circle/2021/1/1");ok(original);
            Files.writeString(Path.of("target/dated-source.json"),original.getResponse().getContentAsString());
            ok(h.putPrivate(h.privateBody("2021-01-01",0,801)));
            String manifestBefore=manifest(h).toString();
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2023-12-31' WHERE \"ID\"='SR1'");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT \"ID\",'New geometry','2024-01-01',ST_Translate(geometry,100,100) FROM b3_circle_features WHERE \"ID\"='SR1'");
            var dated=get(h,"/management/indicators/b3-population/b3-circle/2021/1/1");ok(dated);
            assertTrue(dated.getResponse().getContentAsString().contains("2023-12-31"));
            assertFalse(dated.getResponse().getContentAsString().contains("New geometry"));
            ok(get(h,"/management/indicators/N/b3-circle/2021/1/1"));
            assertEquals(manifestBefore,manifest(h).toString(),"Historical manifest must stay unchanged");
            // Preserve the real indicator handler's exclusive closing-day selection.
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2021-01-01' WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            var boundary=get(h,"/management/indicators/b3-population/b3-circle/2021/1/1");ok(boundary);
            assertFalse(boundary.getResponse().getContentAsString().contains("SR1"));
            assertEquals(404,get(h,"/management/indicators/N/b3-circle/2021/1/1").getResponse().getStatus());
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2020-12-31' WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2023-12-31' WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            sql(h,"ALTER TABLE b3_circle_features DROP CONSTRAINT \"b3_circle_features_ID_validStartDate_key\"");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",\"validEndDate\",geometry) SELECT \"ID\",'Ambiguous original',\"validStartDate\",\"validEndDate\",ST_Translate(geometry,50,50) FROM b3_circle_features WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            sql(h,"DELETE FROM b3_circle_features WHERE \"NAME\"='Ambiguous original'");
            ok(get(h,"/management/indicators/N/b3-circle"));
            sql(h,"DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR2'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            sql(h,"INSERT INTO b3_spatial_access_grant_feature VALUES ('11111111-1111-1111-1111-111111111111','SR2')");
            ok(get(h,"/management/indicators/N/b3-circle"));
            sql(h,"DELETE FROM b3_circle_features WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus(),"Newer geometry cannot replace removed original");
        }
    }

    @Test void undatedClosedOriginalSurvivesNewerRowButNeverFallsBackToIt() throws Exception {
        try(var h=new PrivateResultHarness()) {
            start(h);
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2023-12-31' WHERE \"ID\"='SR1'");
            var original=get(h,"/management/indicators/b3-population/b3-circle");ok(original);
            Files.writeString(Path.of("target/undated-source.json"),original.getResponse().getContentAsString());
            var body=h.privateBody("2021-01-01",0,802);var input=source(body);
            input.put("readMode","UNDATED");input.putNull("date");
            for(var r:input.path("usedRecords"))((ObjectNode)r).putNull("geometryDate");
            ((ObjectNode)input.path("usedRecords").get(0)).put("validEndDate","2023-12-31");
            ok(h.putPrivate(body));String before=manifest(h).toString();
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT \"ID\",'New geometry','2024-01-01',ST_Translate(geometry,100,100) FROM b3_circle_features WHERE \"ID\"='SR1'");
            ok(get(h,"/management/indicators/N/b3-circle"));
            assertEquals(before,manifest(h).toString());
            sql(h,"ALTER TABLE b3_circle_features DROP CONSTRAINT \"b3_circle_features_ID_validStartDate_key\"");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",\"validEndDate\",geometry) SELECT \"ID\",'Ambiguous original',\"validStartDate\",\"validEndDate\",ST_Translate(geometry,50,50) FROM b3_circle_features WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            sql(h,"DELETE FROM b3_circle_features WHERE \"NAME\"='Ambiguous original'");
            ok(get(h,"/management/indicators/N/b3-circle"));
            sql(h,"DELETE FROM b3_circle_features WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
        }
    }

    @Test void undatedOpenOriginalRemainsIdentifiableAfterEndOnlyClosure() throws Exception {
        try(var h=new PrivateResultHarness()) {
            start(h);var body=h.privateBody("2021-01-01",0,803);var input=source(body);
            input.put("readMode","UNDATED");input.putNull("date");
            for(var r:input.path("usedRecords"))((ObjectNode)r).putNull("geometryDate");
            ok(h.putPrivate(body));String before=manifest(h).toString();
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2023-12-31' WHERE \"ID\"='SR1'");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT \"ID\",'New geometry','2024-01-01',ST_Translate(geometry,100,100) FROM b3_circle_features WHERE \"ID\"='SR1'");
            ok(get(h,"/management/indicators/N/b3-circle"));
            assertEquals(before,manifest(h).toString());
            sql(h,"DELETE FROM b3_circle_features WHERE \"ID\"='SR1' AND \"validStartDate\"='2020-01-01'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
        }
    }

    @Test void datedGeoresourceAuthorizationKeepsOriginalSpatialDate() throws Exception {
        try(var h=new PrivateResultHarness()) {
            start(h);
            sql(h,"INSERT INTO b3_georesource_spatial_binding VALUES ('b3-geo-a','b3-circle')");
            sql(h,"INSERT INTO b3_spatial_access_grant_georesource VALUES ('11111111-1111-1111-1111-111111111111','b3-geo-a','b3-circle')");
            sql(h,"INSERT INTO metadatageoresources_permissions VALUES ('b3-geo-a','b3-read-more')");
            var body=h.privateBody("2021-01-01",0,804);var input=source(body);
            input.put("resourceType","GEORESOURCE").put("resourceId","b3-geo-a").putNull("sourceJoinId");
            sourcesOnly(body,1);var used=(ObjectNode)input.path("usedRecords").get(0);
            used.put("featureId","inside-sr1").putArray("valueTimes");
            ok(h.putPrivate(body));
            sql(h,"UPDATE b3_circle_features SET \"validEndDate\"='2023-12-31' WHERE \"ID\"='SR1'");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT \"ID\",'New geometry','2024-01-01',ST_Translate(geometry,100,100) FROM b3_circle_features WHERE \"ID\"='SR1'");
            var current=get(h,"/management/georesources/b3-geo-a/allFeatures");ok(current);
            assertFalse(current.getResponse().getContentAsString().contains("inside-sr1"));
            ok(get(h,"/management/indicators/N/b3-circle"));
            // Spatial/georesource handlers include the closing day, unlike indicators.
            sql(h,"UPDATE b3_geo_a SET \"validEndDate\"='2021-01-01' WHERE \"ID\"='inside-sr1'");
            ok(get(h,"/management/indicators/N/b3-circle"));
            sql(h,"DELETE FROM b3_spatial_access_grant_feature WHERE feature_id='SR1'");
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
        }
    }

    @Test void oldUndatedMissingOriginalStartIsNotAnIdentityProof() throws Exception {
        try(var h=new PrivateResultHarness()) {
            start(h);var body=h.privateBody("2021-01-01",0,805);var input=source(body);
            input.put("readMode","UNDATED");input.putNull("date");
            for(var r:input.path("usedRecords"))((ObjectNode)r).putNull("geometryDate");
            ((ObjectNode)input.path("usedRecords").get(0)).putNull("validStartDate");
            // Model an older/malformed table without the normal non-null identity.
            sql(h,"ALTER TABLE b3_circle_features ALTER COLUMN \"validStartDate\" DROP NOT NULL");
            sql(h,"UPDATE b3_circle_features SET \"validStartDate\"=NULL WHERE \"ID\"='SR1'");
            assertEquals(403,h.putPrivate(body).getResponse().getStatus());
        }
    }
}
