package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import com.fasterxml.jackson.databind.node.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults.PrivateResultRegularPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

class PrivateResultHistoricalSourcesTest {
    @Test void oldRevisionSurvivesCurrentRecomputationButMissingCycleAndDepthFailClosed() throws Exception {
        try(var h=new PrivateResultHarness()) {
            h.start();h.seedPrivateTarget();
            sql(h,"INSERT INTO metadataspatialunits_permissions VALUES ('b3-circle','b3-read-more')");
            var access=(PrivateResultAccess)h.beans.get(PrivateResultAccess.class);
            var transactions=(PrivateResultTransactions)h.beans.get(PrivateResultTransactions.class);
            ObjectNode origin=wire(h.privateBody("2021-01-01",0,201)).deepCopy();
            var geometry=(ObjectNode)origin.path("targetTimes").get(0).path("sources").get(0);
            geometry.put("resourceType","SPATIAL_UNIT").put("resourceId","b3-circle").putNull("sourceJoinId");
            for(var used:geometry.path("usedRecords"))((ObjectNode)used).putArray("valueTimes");
            UUID first;
            try(var lease=access.writeLock()) {
                var pending=transactions.block("b3-population","b3-circle",origin,origin,PrivateResultWire.digest(origin),0);
                first=pending.revision();transactions.activate(pending,"b3-join-population");
            }
            var target=h.privateBody("2021-01-01",0,202);source(target).put("privateResultRevision",first.toString()).put("privateResultGeneration",1);
            ok(h.putPrivate(target));ok(get(h,"/management/indicators/N/b3-circle/2021/1/1"));
            var next=origin.deepCopy();next.put("expectedGeneration",1).put("writeId","00000000-0000-4000-8000-000000000203");
            try(var lease=access.writeLock()) {var pending=transactions.block("b3-population","b3-circle",next,next,PrivateResultWire.digest(next),1);transactions.activate(pending,"b3-join-population");}
            ok(get(h,"/management/indicators/N/b3-circle/2021/1/1"));
            assertEquals(first.toString(),manifest(h).path("targetTimes").get(0).path("sources").get(0).path("privateResultRevision").asText());
            // Independently remove precisely the historical record in this synthetic
            // database. Current source revision remains present and active.
            db(h).update("UPDATE b3_private_result_revision SET id=?::uuid WHERE id=?", "99999999-0000-4000-8000-000000000201",first);
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            db(h).update("UPDATE b3_private_result_revision SET id=? WHERE id=?::uuid",first,"99999999-0000-4000-8000-000000000201");
            var cyclic=origin.deepCopy();var cycle=(ObjectNode)cyclic.path("targetTimes").get(0).path("sources").get(0);
            cycle.put("resourceType","INDICATOR").put("resourceId","b3-population").put("sourceJoinId","b3-join-population").put("privateResultGeneration",1).put("privateResultRevision",first.toString());
            for(var used:cycle.path("usedRecords"))((ObjectNode)used).putArray("valueTimes").add("2021-01-01");
            db(h).update("UPDATE b3_private_result_revision SET manifest=?::jsonb,manifest_digest=? WHERE id=?",cyclic.toString(),PrivateResultWire.digest(cyclic),first);
            assertEquals(404,get(h,"/management/indicators/N/b3-circle").getResponse().getStatus());
            db(h).update("UPDATE b3_private_result_revision SET manifest=?::jsonb,manifest_digest=? WHERE id=?",origin.toString(),PrivateResultWire.digest(origin),first);
            ok(get(h,"/management/indicators/N/b3-circle"));
            UUID prior=first;long priorGeneration=1;
            for(int i=0;i<17;i++) {
                var chain=wire(h.privateBody("2021-01-01",0,220+i));var input=(ObjectNode)chain.path("targetTimes").get(0).path("sources").get(0);
                input.put("privateResultRevision",prior.toString()).put("privateResultGeneration",priorGeneration);
                long current=db(h).queryForObject("SELECT generation FROM b3_private_result_guard WHERE indicator_id='b3-population'",Long.class);
                chain.put("expectedGeneration",current);
                try(var lease=access.writeLock()) {var pending=transactions.block("b3-population","b3-circle",chain,chain,PrivateResultWire.digest(chain),current);transactions.activate(pending,"b3-join-population");prior=pending.revision();priorGeneration=current+1;}
            }
            var deep=wire(h.privateBody("2024-01-01",1,250));var input=(ObjectNode)deep.path("targetTimes").get(0).path("sources").get(0);input.put("privateResultRevision",prior.toString()).put("privateResultGeneration",priorGeneration);
            try(var lease=access.readLock()){assertEquals(403,assertThrows(PrivateResultWire.PrivateResultException.class,()->access.requireSources(deep,h.provider)).getStatusCode().value());}
        }
    }
}
