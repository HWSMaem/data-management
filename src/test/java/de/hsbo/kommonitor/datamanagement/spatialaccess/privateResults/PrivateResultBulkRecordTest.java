package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.ObjectNode;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import org.geotools.api.data.DataStore;
import org.geotools.api.data.SimpleFeatureSource;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Count delegated production reads against real PostGIS, without replacing rows or filters. */
class PrivateResultBulkRecordTest {
    @Test void sourceReadsStayBoundedWhenOriginalRecordCountGrows() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT 'SR'||n,'Bulk '||n,'2020-01-01',geometry FROM generate_series(101,118) n CROSS JOIN b3_circle_features WHERE \"ID\"='SR1'");
            sql(h,"INSERT INTO \"b3_population_VALUES\"(\"ID\",\"DATE_2021-01-01\") SELECT 'SR'||n,90 FROM generate_series(101,118) n");
            sql(h,"INSERT INTO b3_spatial_access_grant_feature SELECT '11111111-1111-1111-1111-111111111111','SR'||n FROM generate_series(101,118) n");
            var body=h.privateBody("2021-01-01",0,901);
            var input=source(body);sourcesOnly(body,1);
            var records=input.putArray("usedRecords");
            try(var c=h.database.connection();var s=c.createStatement();var rows=s.executeQuery("SELECT \"ID\",fid FROM \"b3_population_VIEW\" WHERE \"ID\" LIKE 'SR1__' ORDER BY \"ID\"")) {
                while(rows.next())records.addObject().put("featureId",rows.getString(1)).put("recordId",rows.getString(2))
                        .put("validStartDate","2020-01-01").putNull("validEndDate").put("geometryDate","2021-01-01")
                        .putArray("valueTimes").add("2021-01-01");
            }
            assertEquals(18,records.size());
            var first=(ObjectNode)records.get(0);
            first.put("recordId","b3_population_VIEW."+first.path("recordId").asText());
            // An authorized ambiguity outside the captured identities is irrelevant.
            sql(h,"ALTER TABLE b3_circle_features DROP CONSTRAINT \"b3_circle_features_ID_validStartDate_key\"");
            sql(h,"INSERT INTO b3_circle_features(\"ID\",\"NAME\",\"validStartDate\",geometry) SELECT \"ID\",'Uncaptured duplicate',\"validStartDate\",geometry FROM b3_circle_features WHERE \"ID\"='SR1'");
            var manifest=body.path("privateResult");
            for(boolean dated:new boolean[]{true,false}) {
                if(!dated){input.put("readMode","UNDATED");input.putNull("date");for(var r:records)((ObjectNode)r).putNull("geometryDate");}
                var small=manifest.deepCopy();((ObjectNode)small.path("targetTimes").get(0).path("sources").get(0)).putArray("usedRecords").add(records.get(0));
                int one=reads(h,small),many=reads(h,manifest);
                System.out.println("Delegated source reads dated="+dated+" records=1 reads="+one+" records=18 reads="+many);
                assertTrue(many<=2 && many<=one+1,"Source reads must be bounded independently of used-record count; one="+one+", eighteen="+many);
            }
            for(String field:new String[]{"featureId","recordId","validStartDate"}) {
                String original=first.path(field).asText();
                first.put(field,field.equals("validStartDate")?"2020-01-02":field.equals("featureId")?"SR1":"1");
                assertEquals(403,assertThrows(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire.PrivateResultException.class,()->reads(h,manifest)).getStatusCode().value());
                first.put(field,original);
            }
            input.putArray("usedRecords");
            assertEquals(0,reads(h,manifest),"An empty capture needs no feature query");
            sql(h,"DROP VIEW \"b3_population_VIEW\"");
            assertEquals(403,assertThrows(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire.PrivateResultException.class,()->reads(h,manifest)).getStatusCode().value(),"Even empty captures retain the original table lookup failure");
        }
    }

    private int reads(PrivateResultHarness h,com.fasterxml.jackson.databind.JsonNode manifest) throws Exception {
        var count=new AtomicInteger();
        var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
        try(var mocked=Mockito.mockStatic(DatabaseHelperUtil.class,Mockito.CALLS_REAL_METHODS)) {
            mocked.when(DatabaseHelperUtil::getPostGisDataStore).thenAnswer(call->{
                var actual=(DataStore)call.callRealMethod();
                return Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{DataStore.class},(p,m,a)->{
                    try {
                        Object result=m.invoke(actual,a);
                        if(m.getName().equals("getFeatureSource")) {
                            var source=(SimpleFeatureSource)result;
                            return Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{SimpleFeatureSource.class},(sp,sm,sa)->{
                                if(sm.getName().equals("getFeatures"))count.incrementAndGet();
                                try{return sm.invoke(source,sa);}catch(InvocationTargetException e){throw e.getCause();}
                            });
                        }
                        return result;
                    }catch(InvocationTargetException e){throw e.getCause();}
                });
            });
            try(var lock=access.readLock()){access.requireSources(manifest,h.provider);}
        }
        return count.get();
    }
}
