package de.hsbo.kommonitor.datamanagement.api.impl.indicators;

import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import de.hsbo.kommonitor.datamanagement.features.management.IndicatorDatabaseHandler;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import java.sql.Connection;
import java.sql.Statement;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IndicatorSpatialDatabaseTest {
    @Test void onlyTheTerminalTableSuffixChanges() {
        assertEquals("P_x_VIEW_y_VIEW",IndicatorDatabaseHandler.getViewTableNameFromValueTableName("P_x_VIEW_y_VALUES"));
        assertEquals("P_x_VALUES_y_VIEW",IndicatorDatabaseHandler.getViewTableNameFromValueTableName("P_x_VALUES_y_VALUES"));
    }
    @Test void cleanupDropsTableEvenWhenViewWasNeverCreated() throws Exception {
        Connection connection = mock(Connection.class); Statement statement = mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);
        try (MockedStatic<DatabaseHelperUtil> helper = mockStatic(DatabaseHelperUtil.class)) {
            helper.when(DatabaseHelperUtil::getJdbcConnection).thenReturn(connection);
            String view = IndicatorDatabaseHandler.getViewTableNameFromValueTableName("synthetic_VALUES");
            IndicatorDatabaseHandler.deleteIndicatorValueTable(view);
            verify(statement).executeUpdate("drop view if exists \"" + view + "\" CASCADE;drop table if exists \"synthetic_VALUES\" CASCADE");
            verify(connection).close();
        }
    }

    @Test void viewUsesResolvedEntityWithoutRepeatingNameLookup() throws Exception {
        Connection connection = mock(Connection.class); Statement statement = mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);
        MetadataSpatialUnitsEntity selected = new MetadataSpatialUnitsEntity(); selected.setDbTableName("authorized_geometry");
        try (MockedStatic<DatabaseHelperUtil> helper = mockStatic(DatabaseHelperUtil.class)) {
            helper.when(DatabaseHelperUtil::getJdbcConnection).thenReturn(connection);
            IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName("synthetic_VALUES", selected);
            verify(statement).execute(argThat(sql -> sql.contains("join \"authorized_geometry\"") && !sql.contains("null" + "\" spatialunit")));
            helper.verify(DatabaseHelperUtil::getJdbcConnection);
            helper.verifyNoMoreInteractions();
        }
    }

    @Test void missingLegacyLookupFailsBeforeOpeningConnection() {
        try (MockedStatic<DatabaseHelperUtil> helper = mockStatic(DatabaseHelperUtil.class)) {
            assertThrows(IllegalArgumentException.class, () -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName("synthetic_VALUES", "missing", "tenant"));
            helper.verify(() -> DatabaseHelperUtil.getSpatialUnitMetadataEntityByName("missing", "tenant"));
            helper.verifyNoMoreInteractions();
        }
    }
}
