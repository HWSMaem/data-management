package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessLocks;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/** Requirement-derived HTTP checks against real guards, joins, values and PostgreSQL DDL. */
class PrivateResultSpatialMetadataTest {
    static void prepare(PrivateResultHarness h, String state) throws Exception {
        var container=(org.testcontainers.postgresql.PostgreSQLContainer)ReflectionTestUtils.getField(h.database,"container");
        container.withCreateContainerCmdModifier(cmd->cmd.getHostConfig().withMemory(512L*1024*1024).withNanoCPUs(1_000_000_000L));
        h.start();
        if(!state.equals("UNMARKED")) {h.seedPrivateTarget();ok(h.putPrivate(h.privateBody("2021-01-01",0,701)));}
        sql(h,"UPDATE permissions SET permissionlevel=1 WHERE permissionid='b3-spatial-a'");
        sql(h,"UPDATE metadataspatialunits SET contact='Original contact',datasource='Original source',description='Original description',literature='Original literature',updateintervall='YEARLY' WHERE datasetid='b3-circle'");
        if(!state.equals("ACTIVE")&&!state.equals("UNMARKED")) {
            db(h).update("UPDATE b3_private_result_guard SET state=?,pending_revision=active_revision,pending_write_id='77777777-7777-7777-7777-777777777777',active_revision=NULL,error_code='synthetic-maintenance' WHERE indicator_id='N'",state);
        }
        // The fixture's write collaborators are normally mocks. Install the actual
        // grant and row locks so these HTTP checks exercise the production lock boundary.
        var locks=new SpatialAccessLocks();ReflectionTestUtils.setField(locks,"entityManager",h.em);
        ReflectionTestUtils.setField(h.beans.get(SpatialUnitsManager.class),"spatialAccessLocks",h.transactional(locks));
        // A sequence records every CREATE VIEW attempt even if a transaction aborts
        // or a legacy handler catches the resulting exception. OID/definition alone
        // cannot distinguish CREATE OR REPLACE from no DDL.
        db(h).execute("CREATE SEQUENCE r9_metadata_view_ddl");
        db(h).execute("CREATE FUNCTION r9_metadata_count_view_ddl() RETURNS event_trigger LANGUAGE plpgsql AS $$ BEGIN PERFORM nextval('r9_metadata_view_ddl'); END $$");
        db(h).execute("CREATE EVENT TRIGGER r9_metadata_view_ddl ON ddl_command_start WHEN TAG IN ('CREATE VIEW') EXECUTE FUNCTION r9_metadata_count_view_ddl()");
        // Prove the DDL observer detects the operation we forbid, then reset it.
        db(h).execute("CREATE VIEW r9_metadata_ddl_control AS SELECT 1 AS value");
        assertTrue(db(h).queryForObject("SELECT is_called FROM r9_metadata_view_ddl",Boolean.class));
        db(h).execute("DROP VIEW r9_metadata_ddl_control");
        db(h).execute("SELECT setval('r9_metadata_view_ddl',1,false)");
        actor(h,"kommune_a");
    }

    static void actor(PrivateResultHarness h,String group) {
        var token=new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(
                org.springframework.security.oauth2.jwt.Jwt.withTokenValue("synthetic-editor").header("alg","none").subject("synthetic-editor")
                        .claim("groups",java.util.List.of("/"+group)).claim("realm_access",Map.of("roles",java.util.List.of(group+".client-resources-creator"))).build());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(token);
        h.provider=new de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider(token,(de.hsbo.kommonitor.datamanagement.auth.token.TokenParser)new de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser());
        h.threadProvider.set(h.provider);
    }

    static ObjectNode body(PrivateResultHarness h) {
        var row=db(h).queryForMap("SELECT * FROM metadataspatialunits WHERE datasetid='b3-circle'");
        var body=JSON.createObjectNode().put("datasetName",(String)row.get("datasetname")).put("isOutlineLayer",false);
        body.putObject("metadata").put("contact",(String)row.get("contact")).put("datasource",(String)row.get("datasource"))
                .put("description",(String)row.get("description")).put("literature",(String)row.get("literature"))
                .put("lastUpdate","2026-01-01").put("updateInterval","YEARLY").put("sridEPSG",((Number)row.get("sridepsg")).intValue());
        return body;
    }

    static Map<String,Object> protectedState(PrivateResultHarness h) {
        Map<String,Object> state=new LinkedHashMap<>();
        for(String table:new String[]{"b3_private_result_guard","b3_private_result_revision"})
            state.put(table,db(h).queryForObject("SELECT jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text)::text FROM "+table+" t",String.class));
        state.put("joins",db(h).queryForObject("SELECT jsonb_agg(to_jsonb(t)-'spatialunitname' ORDER BY entryid)::text FROM indicatorspatialunits t",String.class));
        state.put("spatialBinding",db(h).queryForMap("SELECT datasetid,dbtablename,sridepsg FROM metadataspatialunits WHERE datasetid='b3-circle'"));
        state.put("spatialFeatures",db(h).queryForObject("SELECT jsonb_agg(to_jsonb(t) ORDER BY fid)::text FROM b3_circle_features t",String.class));
        state.put("technicalRegistrations",db(h).queryForObject("SELECT jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text)::text FROM gt_pk_metadata t",String.class));
        state.put("values",db(h).queryForList("SELECT c.relname FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relkind='r' AND right(c.relname,7)='_VALUES' ORDER BY c.relname",String.class).stream()
                .map(table->db(h).queryForObject("SELECT jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text)::text FROM \""+table+"\" t",String.class)).toList());
        state.put("views",db(h).queryForList("SELECT c.oid,c.relname,pg_get_viewdef(c.oid) definition FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relkind='v' ORDER BY c.relname"));
        return state;
    }

    static int patchStatus(PrivateResultHarness h,ObjectNode body) {
        return new TransactionTemplate(h.transactions).execute(tx->{
            try {
                int response=h.mvc.perform(patch("/management/spatial-units/b3-circle").contentType("application/json").content(body.toString())).andReturn().getResponse().getStatus();
                // A caught expected controller error has marked the real manager
                // proxy's enclosing fixture transaction rollback-only.
                if(response>=400)tx.setRollbackOnly();
                return response;
            }
            catch(Exception e){throw new IllegalStateException(e);}
        });
    }

    @ParameterizedTest @ValueSource(strings={"ACTIVE","BLOCKED","FAILED"})
    void editorCanMaintainDescriptionContactAndLiteratureWithoutChangingProtectedResults(String state) throws Exception {
        try(var h=new PrivateResultHarness()) {
            prepare(h,state);var before=protectedState(h);
            for(String field:new String[]{"description","contact","datasource","literature"}) {
                var input=body(h);((ObjectNode)input.path("metadata")).put(field,"Updated "+field);
                assertEquals(200,patchStatus(h,input),state+" "+field+" must remain editable");
                assertEquals("Updated "+field,db(h).queryForObject("SELECT "+field+" FROM metadataspatialunits WHERE datasetid='b3-circle'",String.class));
                assertEquals(before,protectedState(h),state+" protected data changed after "+field);
            }
            // Omitted optional SRID preserves the stored binding instead of throwing
            // or accidentally classifying the PATCH as a structural change.
            var omitted=body(h);((ObjectNode)omitted.path("metadata")).remove("sridEPSG");
            assertEquals(200,patchStatus(h,omitted));assertEquals(before,protectedState(h));
        }
    }

    @ParameterizedTest @ValueSource(strings={"ACTIVE","BLOCKED","FAILED"})
    void nameOnlyUpdatesJoinDisplayWithoutViewDdl(String state) throws Exception {
        try(var h=new PrivateResultHarness()) {
            prepare(h,state);var before=protectedState(h);
            assertEquals(200,patchStatus(h,body(h).put("datasetName","Renamed circle")),state+" display name must remain editable");
            assertEquals("Renamed circle",db(h).queryForObject("SELECT datasetname FROM metadataspatialunits WHERE datasetid='b3-circle'",String.class));
            assertEquals(0,db(h).queryForObject("SELECT count(*) FROM indicatorspatialunits WHERE spatialunitid='b3-circle' AND spatialunitname<>'Renamed circle'",Integer.class));
            assertEquals(before,protectedState(h));
            assertFalse(db(h).queryForObject("SELECT is_called FROM r9_metadata_view_ddl",Boolean.class),"Name-only maintenance executed CREATE VIEW");
        }
    }

    @ParameterizedTest @ValueSource(strings={"ACTIVE","BLOCKED","FAILED"})
    void foreignEditorAndStructuralChangeRemainRejectedWithoutEffects(String state) throws Exception {
        try(var h=new PrivateResultHarness()) {
            prepare(h,state);var before=protectedState(h);var original=body(h);
            actor(h,"kommune_b");var foreign=original.deepCopy();((ObjectNode)foreign.path("metadata")).put("description","Forbidden");
            assertEquals(403,patchStatus(h,foreign));assertEquals(before,protectedState(h));
            actor(h,"kommune_a");var structural=original.deepCopy();((ObjectNode)structural.path("metadata")).put("sridEPSG",3857);
            assertEquals(409,patchStatus(h,structural));assertEquals(before,protectedState(h));
            assertEquals(original,body(h));
            assertFalse(db(h).queryForObject("SELECT is_called FROM r9_metadata_view_ddl",Boolean.class));
        }
    }

    @ParameterizedTest @CsvSource({"true,false,false","false,true,false","true,true,true"})
    void unmarkedLayerPreservesTheMixedStructuralCaller(boolean rename,boolean changeCrs,boolean rebuild) throws Exception {
        try(var h=new PrivateResultHarness()) {
            prepare(h,"UNMARKED");var before=protectedState(h);var input=body(h);
            var originalRows=unmarkedViewRows(h);
            if(rename)input.put("datasetName","Renamed circle");
            if(changeCrs)((ObjectNode)input.path("metadata")).put("sridEPSG",3857);
            assertEquals(200,patchStatus(h,input));
            assertEquals(rebuild,db(h).queryForObject("SELECT is_called FROM r9_metadata_view_ddl",Boolean.class),"Only the preexisting mixed CRS/name caller recreates views");
            var after=protectedState(h);
            before.remove("spatialBinding");after.remove("spatialBinding");
            if(rebuild){before.remove("views");after.remove("views");}
            assertEquals(before,after);
            assertEquals(originalRows,unmarkedViewRows(h),"Structural recreation must preserve the existing feature/value projection");
            assertEquals(changeCrs?3857:4326,db(h).queryForObject("SELECT sridepsg FROM metadataspatialunits WHERE datasetid='b3-circle'",Integer.class));
        }
    }

    static Map<String,String> unmarkedViewRows(PrivateResultHarness h) {
        Map<String,String> rows=new LinkedHashMap<>();
        // The legacy fixture and existing builder use different SQL aliases and
        // the builder adds an optional lineage column. Compare the established
        // feature/value projection, including both historical SR4 records.
        for(String view:new String[]{"b3_population_VIEW","b3_rights_VIEW","b3_public_VIEW"})
            rows.put(view,db(h).queryForObject("SELECT jsonb_agg(jsonb_build_array(\"ID\",\"DATE_2021-01-01\",\"DATE_2024-01-01\",\"NAME\",\"validStartDate\",\"validEndDate\",ST_AsEWKB(geometry)) ORDER BY \"ID\",\"validStartDate\")::text FROM \""+view+"\"",String.class));
        return rows;
    }
}
