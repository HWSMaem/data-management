package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import org.junit.jupiter.api.Test;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

class PrivateResultMigrationTest {
    @Test void migrationIsAdditiveAndConstraintsRejectInvalidGuardStatesAndForeignRevision() throws Exception {
        try(var fixture=new PostgisFixture()) {
            fixture.start();fixture.migrate(PostgisFixture.ROOT_CHANGELOG);
            try(var c=fixture.connection()){SyntheticCircle.install(c);}
            try(var c=fixture.connection();var s=c.createStatement()) {
                try(var r=s.executeQuery("SELECT count(*) FROM b3_private_result_guard")){r.next();assertEquals(0,r.getInt(1));}
                try(var r=s.executeQuery("SELECT count(*) FROM indicatorspatialunits")){r.next();assertEquals(3,r.getInt(1));}
            }
            String base="INSERT INTO b3_private_result_guard(indicator_id,spatial_unit_id,policy,state,generation,active_revision,pending_write_id,pending_revision,updated_at) VALUES ('b3-population','b3-circle','PRIVATE_SOURCE_BOUND',";
            assertRejected(fixture,base+"'ACTIVE',1,null,null,null,now())");
            assertRejected(fixture,base+"'BLOCKED',1,null,null,null,now())");
            assertRejected(fixture,base+"'FAILED',0,null,null,null,now())");
            assertRejected(fixture,base+"'UNKNOWN',1,null,null,null,now())");
            assertRejected(fixture,base+"'BLOCKED',1,null,'00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000002',now())");
            try(var c=fixture.connection();var s=c.createStatement()) {
                s.executeUpdate(base+"'FAILED',1,null,null,null,now())");
                assertThrows(SQLException.class,()->s.executeUpdate("DELETE FROM metadataindicators WHERE datasetid='b3-population'"));
                // Execute the exact rollback body from the product migration, no test-only substitute.
                var xml=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(getClass().getResourceAsStream("/db/changelog/kommonitor-changelog-b3-private-results.xml"));
                String rollback=xml.getElementsByTagName("rollback").item(0).getTextContent();
                assertThrows(SQLException.class,()->s.execute(rollback));
                try(var r=s.executeQuery("SELECT count(*) FROM b3_private_result_guard")){r.next();assertEquals(1,r.getInt(1));}
                s.executeUpdate("DELETE FROM b3_private_result_guard");s.execute(rollback);
            }
        }
    }
    private void assertRejected(PostgisFixture fixture,String sql)throws Exception {
        try(var c=fixture.connection();var s=c.createStatement()) {
            c.setAutoCommit(false);
            assertThrows(SQLException.class,()->{s.executeUpdate(sql);c.commit();});c.rollback();
            try(var r=s.executeQuery("SELECT count(*) FROM b3_private_result_guard")){r.next();assertEquals(0,r.getInt(1));}
        }
    }
}
