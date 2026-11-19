package de.hsbo.kommonitor.datamanagement.features.management;

import de.hsbo.kommonitor.datamanagement.model.IndicatorPropertiesWithoutGeomType;
import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.filter.Filter;
import org.geotools.feature.simple.SimpleFeatureBuilder;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.filter.text.cql2.CQL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IndicatorDatabaseHandlerBindingTest {
    private static final String VIEW = "synthetic_VIEW";
    private static final String FEATURE = "feature-a";
    private static final String RECORD = "17";
    private static final String VALUE = "2.5";
    private static final String FEATURE_SELECT = "SELECT * FROM \"synthetic_VALUES\" WHERE \"ID\" = ?;";
    private static final String RECORD_SELECT = "SELECT * FROM \"synthetic_VALUES\" WHERE \"ID\" = ? AND \"fid\" = ?;";
    private static final String FEATURE_DELETE = "DELETE FROM \"synthetic_VALUES\" WHERE \"ID\" = ?;";
    private static final String RECORD_DELETE = "DELETE FROM \"synthetic_VALUES\" WHERE \"ID\" = ? AND \"fid\" = ?;";
    private static final String RECORD_UPDATE = "UPDATE \"synthetic_VALUES\" SET \"VALUE\" = ? WHERE \"ID\" = ? AND \"fid\" = ?;";
    private static final String DATE_SELECT = "SELECT * FROM \"synthetic_VIEW\" WHERE \"validStartDate\"::DATE <= ?::DATE AND (\"validEndDate\" is NULL OR \"validEndDate\"::DATE >= ?::DATE);";

    private Connection connection;
    private PreparedStatement prepared;
    private Statement legacy;
    private ResultSet result;
    private ResultSetMetaData metadata;
    private MockedStatic<DatabaseHelperUtil> helper;

    enum Operation {
        SELECT_FEATURE(FEATURE_SELECT, true), SELECT_RECORD(RECORD_SELECT, true),
        DELETE_FEATURE(FEATURE_DELETE, false), DELETE_RECORD(RECORD_DELETE, false),
        UPDATE(RECORD_UPDATE, false), DATE(DATE_SELECT, true);

        final String sql;
        final boolean query;

        Operation(String sql, boolean query) {
            this.sql = sql;
            this.query = query;
        }
    }

    @BeforeEach
    void setup() throws Exception {
        connection = mock(Connection.class);
        prepared = mock(PreparedStatement.class);
        legacy = mock(Statement.class);
        result = mock(ResultSet.class);
        metadata = mock(ResultSetMetaData.class);
        when(connection.prepareStatement(anyString())).thenReturn(prepared);
        // Also stub the original path, so red assertions cannot be caused by missing mocks.
        when(connection.createStatement()).thenReturn(legacy);
        when(prepared.executeQuery()).thenReturn(result);
        when(legacy.executeQuery(anyString())).thenReturn(result);
        when(result.getMetaData()).thenReturn(metadata);
        when(metadata.getColumnCount()).thenReturn(3);
        when(metadata.getColumnName(1)).thenReturn("ID");
        when(metadata.getColumnName(2)).thenReturn("geometry");
        when(metadata.getColumnName(3)).thenReturn("DATE_2026-11-19");
        when(result.next()).thenReturn(true, false);
        when(result.getString(1)).thenReturn(FEATURE);
        when(result.getString(3)).thenReturn(VALUE);
        helper = mockStatic(DatabaseHelperUtil.class);
        helper.when(DatabaseHelperUtil::getJdbcConnection).thenReturn(connection);
    }

    @AfterEach
    void closeStaticMock() {
        helper.close();
    }

    static Stream<Arguments> jdbcCases() {
        // Character classes only, without statement fragments or executable payloads.
        List<String> inputs = List.of("plain", "value'", "value;", "value--", "value\"", "");
        return Arrays.stream(Operation.values()).filter(op -> op != Operation.DATE)
                .flatMap(op -> inputs.stream().map(value -> Arguments.of(op, value)));
    }

    @ParameterizedTest(name = "{0} binds character case {index}")
    @MethodSource("jdbcCases")
    void jdbcInputsAreOnlyBoundData(Operation op, String input) throws Exception {
        invoke(op, input, input, input);

        verify(connection).prepareStatement(op.sql);
        if (op == Operation.UPDATE) {
            verify(prepared).setObject(1, input, Types.OTHER);
            verify(prepared).setString(2, input);
            verify(prepared).setObject(3, input, Types.OTHER);
        } else {
            verify(prepared).setString(1, input);
            if (op == Operation.SELECT_RECORD || op == Operation.DELETE_RECORD) {
                verify(prepared).setObject(2, input, Types.OTHER);
            }
        }
        verifyCompletion(op);
    }

    static Stream<Arguments> recordPairs() {
        return Stream.of(Operation.SELECT_RECORD, Operation.DELETE_RECORD, Operation.UPDATE)
                .flatMap(op -> Stream.of(Arguments.of(op, "feature-a", "17"),
                        Arguments.of(op, "feature-b", "17"), Arguments.of(op, "feature-a", "18")));
    }

    @ParameterizedTest(name = "{0} keeps both record conditions case {index}")
    @MethodSource("recordPairs")
    void recordIdentityAlwaysBindsBothConditions(Operation op, String feature, String record) throws Exception {
        invoke(op, feature, record, VALUE);
        verify(connection).prepareStatement(op.sql);
        int idIndex = op == Operation.UPDATE ? 2 : 1;
        verify(prepared).setString(idIndex, feature);
        verify(prepared).setObject(idIndex + 1, record, Types.OTHER);
        if (op == Operation.UPDATE) {
            verify(prepared).setObject(1, VALUE, Types.OTHER);
        }
        verifyCompletion(op);
    }

    @Test
    void updateQuotesEveryBodyKeyAndBindsNullInOneStatement() throws Exception {
        IndicatorPropertiesWithoutGeomType body = mock(IndicatorPropertiesWithoutGeomType.class);
        when(body.entrySet()).thenReturn(new LinkedHashSet<>(List.of(
                new SimpleImmutableEntry<>("numeric", "2.5"),
                new SimpleImmutableEntry<>("label\"part", "value'"),
                new SimpleImmutableEntry<String, String>("missing", null))));

        IndicatorDatabaseHandler.updateSpatialResourceFeatureRecordByRecordId(body, VIEW, FEATURE, RECORD);

        verify(connection).prepareStatement("UPDATE \"synthetic_VALUES\" SET \"numeric\" = ?, \"label\"\"part\" = ?, \"missing\" = ? WHERE \"ID\" = ? AND \"fid\" = ?;");
        verify(prepared).setObject(1, "2.5", Types.OTHER);
        verify(prepared).setObject(2, "value'", Types.OTHER);
        verify(prepared).setNull(3, Types.OTHER);
        verify(prepared).setString(4, FEATURE);
        verify(prepared).setObject(5, RECORD, Types.OTHER);
        verifyCompletion(Operation.UPDATE);
    }

    @Test
    void nullUpdateValueAndNullRecordUseSqlNull() throws Exception {
        invoke(Operation.UPDATE, FEATURE, null, null);
        verify(connection).prepareStatement(RECORD_UPDATE);
        verify(prepared).setNull(1, Types.OTHER);
        verify(prepared).setString(2, FEATURE);
        verify(prepared).setNull(3, Types.OTHER);
        verifyCompletion(Operation.UPDATE);
    }

    @Test
    void dateIsBoundTwiceWithInclusiveDateCasts() throws Exception {
        invoke(Operation.DATE, FEATURE, RECORD, VALUE);
        verify(connection).prepareStatement(DATE_SELECT);
        verify(prepared).setString(1, "2026-11-19");
        verify(prepared).setString(2, "2026-11-19");
        verifyCompletion(Operation.DATE);
    }

    static Stream<Operation> queries() {
        return Arrays.stream(Operation.values()).filter(op -> op.query);
    }

    @ParameterizedTest
    @MethodSource("queries")
    void queryStillMapsPropertiesAndSkipsGeometry(Operation op) throws Exception {
        List<IndicatorPropertiesWithoutGeomType> properties = invoke(op, FEATURE, RECORD, VALUE);
        assertEquals(1, properties.size());
        assertEquals(FEATURE, properties.get(0).get("ID"));
        assertEquals(VALUE, properties.get(0).get("DATE_2026-11-19"));
        assertFalse(properties.get(0).containsKey("geometry"));
        verify(result, never()).getString(2);
        verify(connection).prepareStatement(op.sql);
    }

    static Stream<Arguments> failureStages() {
        return Arrays.stream(Operation.values()).flatMap(op -> {
            Stream<String> stages = op.query
                    ? Stream.of("prepare", "bind", "execute", "metadata", "next", "value")
                    : Stream.of("prepare", "bind", "execute");
            return stages.map(stage -> Arguments.of(op, stage));
        });
    }

    @ParameterizedTest(name = "{0} preserves primary failure at {1}")
    @MethodSource("failureStages")
    void primaryFailureSurvivesAllCloseFailures(Operation op, String stage) throws Exception {
        SQLException primary = new SQLException("primary-" + stage);
        SQLException closing = new SQLException("closing");
        doThrow(closing).when(result).close();
        doThrow(closing).when(prepared).close();
        doThrow(closing).when(legacy).close();
        doThrow(closing).when(connection).close();
        switch (stage) {
            case "prepare" -> when(connection.prepareStatement(anyString())).thenThrow(primary);
            case "bind" -> {
                if (op == Operation.UPDATE) {
                    doThrow(primary).when(prepared).setObject(1, VALUE, Types.OTHER);
                } else {
                    doThrow(primary).when(prepared).setString(1, op == Operation.DATE ? "2026-11-19" : FEATURE);
                }
            }
            case "execute" -> {
                if (op.query) {
                    when(prepared.executeQuery()).thenThrow(primary);
                    when(legacy.executeQuery(anyString())).thenThrow(primary);
                } else {
                    when(prepared.executeUpdate()).thenThrow(primary);
                    when(legacy.executeUpdate(anyString())).thenThrow(primary);
                }
            }
            case "metadata" -> when(result.getMetaData()).thenThrow(primary);
            case "next" -> when(result.next()).thenThrow(primary);
            case "value" -> when(result.getString(1)).thenThrow(primary);
            default -> throw new AssertionError(stage);
        }

        SQLException actual = assertThrows(SQLException.class, () -> invoke(op, FEATURE, RECORD, VALUE));
        assertSame(primary, actual);
        assertEquals(0, actual.getSuppressed().length);
        verify(connection).close();
        if (!stage.equals("prepare")) {
            verify(prepared).close();
        }
        if (List.of("metadata", "next", "value").contains(stage)) {
            verify(result).close();
        }
    }

    static Stream<Arguments> closeFailures() {
        return Arrays.stream(Operation.values()).flatMap(op -> (op.query
                ? Stream.of("result", "statement", "connection")
                : Stream.of("statement", "connection")).map(resource -> Arguments.of(op, resource)));
    }

    @ParameterizedTest(name = "{0} swallows close failure of {1}")
    @MethodSource("closeFailures")
    void closeFailureDoesNotEscapeOrSkipOtherResources(Operation op, String resource) throws Exception {
        SQLException closing = new SQLException("closing");
        switch (resource) {
            case "result" -> doThrow(closing).when(result).close();
            case "statement" -> {
                doThrow(closing).when(prepared).close();
                doThrow(closing).when(legacy).close();
            }
            case "connection" -> doThrow(closing).when(connection).close();
            default -> throw new AssertionError(resource);
        }

        assertDoesNotThrow(() -> invoke(op, FEATURE, RECORD, VALUE));
        verify(connection).prepareStatement(op.sql);
        verify(prepared).close();
        verify(connection).close();
        if (op.query) {
            verify(result).close();
        }
    }

    static Stream<Arguments> filterInputs() {
        return Stream.of("plain", "value;", "value--", "value\"", "", "null", null, "CaseId")
                .map(input -> Arguments.of((Object) input));
    }

    @ParameterizedTest(name = "filter compatibility case {index}")
    @MethodSource("filterInputs")
    void filterMatchesLegacyForRepresentableIds(String input) throws Exception {
        Filter legacyFilter = CQL.toFilter("ID = '" + input + "'");
        Filter filter = spatialFilter(input);
        for (String candidate : Arrays.asList(String.valueOf(input), "other", "caseid", "CASEID", "", "null", null)) {
            SimpleFeature feature = feature(candidate);
            assertEquals(legacyFilter.evaluate(feature), filter.evaluate(feature));
        }
        assertTrue(filter.evaluate(feature(String.valueOf(input))));
    }

    @Test
    void filterTreatsApostropheAsLiteralData() throws Exception {
        Filter filter = assertDoesNotThrow(() -> spatialFilter("value'"));
        assertTrue(filter.evaluate(feature("value'")));
        assertFalse(filter.evaluate(feature("value")));
        assertFalse(filter.evaluate(feature("other")));
    }

    @Test
    void filterKeepsCaseSensitivityAndNullTextCompatibility() throws Exception {
        assertTrue(spatialFilter("CaseId").evaluate(feature("CaseId")));
        assertFalse(spatialFilter("CaseId").evaluate(feature("caseid")));
        assertTrue(spatialFilter(null).evaluate(feature("null")));
        assertFalse(spatialFilter(null).evaluate(feature(null)));
    }

    private static Filter spatialFilter(String input) throws Exception {
        Method method = IndicatorDatabaseHandler.class.getDeclaredMethod("createFilterForSpatialUnitId", String.class);
        method.setAccessible(true);
        try {
            return (Filter) method.invoke(null, input);
        } catch (InvocationTargetException error) {
            if (error.getCause() instanceof Exception cause) {
                throw cause;
            }
            throw error;
        }
    }

    private static SimpleFeature feature(String id) {
        SimpleFeatureTypeBuilder type = new SimpleFeatureTypeBuilder();
        type.setName("spatial");
        type.add("ID", String.class);
        SimpleFeatureBuilder builder = new SimpleFeatureBuilder(type.buildFeatureType());
        builder.set("ID", id);
        return builder.buildFeature("synthetic");
    }

    private List<IndicatorPropertiesWithoutGeomType> invoke(Operation op, String feature, String record, String value) throws Exception {
        switch (op) {
            case SELECT_FEATURE -> {
                return IndicatorDatabaseHandler.getSingleIndicatorFeatureRecords(VIEW, feature);
            }
            case SELECT_RECORD -> {
                return IndicatorDatabaseHandler.getSingleIndicatorFeatureRecord(VIEW, feature, record);
            }
            case DELETE_FEATURE -> IndicatorDatabaseHandler.deleteSingleFeatureRecordsForFeatureId(VIEW, feature);
            case DELETE_RECORD -> IndicatorDatabaseHandler.deleteSingleFeatureRecordForFeatureId(VIEW, feature, record);
            case UPDATE -> {
                IndicatorPropertiesWithoutGeomType body = new IndicatorPropertiesWithoutGeomType();
                body.put("VALUE", value);
                IndicatorDatabaseHandler.updateSpatialResourceFeatureRecordByRecordId(body, VIEW, feature, record);
            }
            case DATE -> {
                return IndicatorDatabaseHandler.getValidFeaturePropertiesWithoutGeometries(VIEW,
                        BigDecimal.valueOf(2026), BigDecimal.valueOf(11), BigDecimal.valueOf(19));
            }
        }
        return List.of();
    }

    private void verifyCompletion(Operation op) throws Exception {
        if (op.query) {
            verify(prepared).executeQuery();
            verify(result).close();
        } else {
            verify(prepared).executeUpdate();
        }
        verify(prepared).close();
        verify(connection).close();
        verifyNoInteractions(legacy);
        // Reject extra statements, alternative bind APIs, batch execution and transaction changes.
        verifyNoMoreInteractions(prepared, connection);
        helper.verify(DatabaseHelperUtil::getJdbcConnection);
        helper.verifyNoMoreInteractions();
    }
}
