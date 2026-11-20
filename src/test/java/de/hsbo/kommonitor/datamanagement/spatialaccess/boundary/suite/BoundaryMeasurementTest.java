package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentTransactions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Observation points, no invented latency threshold and no production capacity claim. */
@Tag("requires-boundary-update")
class BoundaryMeasurementTest extends BoundarySuiteSupport {
    @Test void fiveHundredAreasFiftyReferencesAndFiftyStartupGrants() throws Exception {
        assertInstanceOf(IntegratedBoundaryHarness.class,system);
        var adapter=(IntegratedBoundaryHarness)system;
        sql("DELETE FROM b3_boundary_social");
        sql("DELETE FROM b3_boundary_municipalities");
        sql("""
            INSERT INTO b3_boundary_social ("ID","NAME","validStartDate","validEndDate",geometry)
            SELECT 'AREA_'||n,'Area '||n,d,CASE WHEN d='2020-01-01'::date THEN '2022-12-31'::date END,
              ST_MakeEnvelope(7+(n%50)*0.002+0.0002,51+(n/50)*0.002+0.0002,
                              7+(n%50)*0.002+0.0018,51+(n/50)*0.002+0.0018,4326)
            FROM generate_series(0,499) n CROSS JOIN (VALUES('2020-01-01'::date),('2023-01-01'::date)) revisions(d)
            """);
        sql("""
            INSERT INTO b3_boundary_municipalities ("ID","NAME","validStartDate","validEndDate",geometry)
            SELECT 'REF_'||n,'Reference '||n,d,CASE WHEN d='2020-01-01'::date THEN '2022-12-31'::date END,
              ST_MakeEnvelope(7+n*0.002,51,7+(n+1)*0.002,51.02,4326)
            FROM generate_series(0,49) n CROSS JOIN (VALUES('2020-01-01'::date),('2023-01-01'::date)) revisions(d)
            """);
        var grants=new ArrayList<BoundaryHarness.Grant>();
        long createStart=System.nanoTime();
        for(int n=0;n<50;n++) {
            var response=system.save(null,reference(BoundaryFixture.TARGET,"REF_"+n),SyntheticCircle.token("kreis"));
            assertEquals(201,response.status());assertEquals("AKTUELL",response.grant().status());
            assertEquals(10,response.grant().featureIds().size());grants.add(response.grant());
        }
        double createMs=millis(createStart);
        long calculateStart=System.nanoTime();
        var transactions=adapter.context.getBean(BoundaryAssignmentTransactions.class);
        for(var grant:grants)transactions.recompute(grant.id());
        double calculateMs=millis(calculateStart);
        sql("DELETE FROM b3_spatial_access_grant_feature");
        long startupStart=System.nanoTime();system.restart();double startupMs=millis(startupStart);
        for(var grant:grants)assertEquals(10,system.persisted(grant.id()).featureIds().size());
        // One real GeoTools record update and the complete synchronous afterCompletion chain for 50 grants.
        String feature="{\"type\":\"Feature\",\"properties\":{\"ID\":\"AREA_0\",\"NAME\":\"Moved measurement area\","
                +"\"validStartDate\":\"2023-01-01\",\"validEndDate\":null},\"geometry\":{\"type\":\"Polygon\","
                +"\"coordinates\":[[[7.0022,51.0002],[7.0038,51.0002],[7.0038,51.0018],[7.0022,51.0018],[7.0022,51.0002]]]}}";
        long writeStart=System.nanoTime();
        adapter.units.updateFeatureRecordByRecordId(feature,BoundaryFixture.TARGET,"AREA_0",adapter.latestRecord(BoundaryFixture.TARGET_TABLE,"AREA_0"));
        double writeMs=millis(writeStart);
        assertEquals(9,system.persisted(grants.get(0).id()).featureIds().size());
        assertEquals(11,system.persisted(grants.get(1).id()).featureIds().size());
        var metrics=new LinkedHashMap<String,Object>();
        metrics.put("observedAt",Instant.now().toString());metrics.put("areas",500);metrics.put("references",50);
        metrics.put("startupGrants",50);metrics.put("versionsPerArea",2);metrics.put("versionsPerReference",2);
        try(var c=database.connection();var s=c.createStatement();var r=s.executeQuery("SELECT min(ST_NPoints(geometry)),max(ST_NPoints(geometry)),count(*) FROM b3_boundary_social")) {
            assertTrue(r.next());assertEquals(1000,r.getInt(3));
            metrics.put("verticesPerAreaMin",r.getInt(1));metrics.put("verticesPerAreaMax",r.getInt(2));metrics.put("areaRecords",r.getInt(3));
        }
        try(var c=database.connection();var s=c.createStatement();var r=s.executeQuery("SELECT version(),PostGIS_Full_Version()")) {
            assertTrue(r.next());metrics.put("postgresql",r.getString(1));metrics.put("postgis",r.getString(2));
        }
        metrics.put("create50RequestsMs",createMs);metrics.put("recompute500AreasFor50ReferencesMs",calculateMs);
        metrics.put("startup50GrantsMs",startupMs);metrics.put("completeTriggeringWriteRequestMs",writeMs);
        metrics.put("writeBoundary","proxied SpatialUnitsManager record update including real GeoTools commit and all synchronous grant recomputations; local OGC sink");
        metrics.put("os",System.getProperty("os.name"));metrics.put("osVersion",System.getProperty("os.version"));
        metrics.put("architecture",System.getProperty("os.arch"));metrics.put("java",System.getProperty("java.runtime.version"));
        metrics.put("availableProcessors",Runtime.getRuntime().availableProcessors());metrics.put("maxJvmHeapBytes",Runtime.getRuntime().maxMemory());
        metrics.put("method","one observation per point; no warmup series; fixture GiST indexes; all 50 memberships persisted and checked");
        Path output=Path.of("target","boundary-measurements.json");Files.createDirectories(output.getParent());
        adapter.json.writerWithDefaultPrettyPrinter().writeValue(output.toFile(),metrics);
        System.out.println("G6 measurement file "+output.toAbsolutePath());
    }
    static double millis(long start) { return (System.nanoTime()-start)/1_000_000.0; }
}
