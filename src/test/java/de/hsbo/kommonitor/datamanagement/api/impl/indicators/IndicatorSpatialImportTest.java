package de.hsbo.kommonitor.datamanagement.api.impl.indicators;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.features.management.*;
import de.hsbo.kommonitor.datamanagement.model.*;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IndicatorSpatialImportTest {
    private final IndicatorsManager manager = new IndicatorsManager();
    private final IndicatorsMetadataRepository metadata = mock(IndicatorsMetadataRepository.class);
    private final IndicatorSpatialUnitsRepository joins = mock(IndicatorSpatialUnitsRepository.class);
    private final SpatialUnitsMetadataRepository spatial = mock(SpatialUnitsMetadataRepository.class);
    private final AuthInfoProvider provider = mock(AuthInfoProvider.class);
    private final AuthInfoProviderFactory factory = mock(AuthInfoProviderFactory.class);
    private final OrganizationalUnitManager organizations = mock(OrganizationalUnitManager.class);
    private final OrganizationalUnitEntity tenant = tenant("local");
    private final IndicatorPUTInputType input = new IndicatorPUTInputType();
    private MockedStatic<IndicatorDatabaseHandler> database;
    private MockedStatic<DatabaseHelperUtil> helper;
    private MockedStatic<IndicatorsMapper> mapper;

    @BeforeEach void setup() throws Exception {
        // This suite isolates unmarked legacy import selection. Actual private
        // locking/transactions are covered by the PostGIS HTTP suites.
        ReflectionTestUtils.setField(manager,"privateResults",mock(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class));
        var transactions=mock(org.springframework.transaction.PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(i->new org.springframework.transaction.support.SimpleTransactionStatus());
        ReflectionTestUtils.setField(manager,"privateResultTransactionManager",transactions);
        ReflectionTestUtils.setField(manager, "indicatorsMetadataRepo", metadata);
        ReflectionTestUtils.setField(manager, "indicatorsSpatialUnitsRepo", joins);
        manager.spatialUnitsMetadataRepo = spatial;
        manager.orgaManager = organizations;
        manager.permissionManager = mock(PermissionManager.class);
        manager.ogcServiceManager = mock(OGCWebServiceManager.class);
        // The repaired manager must obtain the same access policy as catalogue reads.
        ReflectionTestUtils.setField(manager, "authInfoProviderFactory", factory);
        when(factory.createAuthInfoProvider()).thenReturn(provider);
        MetadataIndicatorsEntity indicator = new MetadataIndicatorsEntity();
        ReflectionTestUtils.setField(indicator, "datasetId", "indicator"); indicator.setDatasetName("Population"); indicator.setOwner(tenant);
        when(metadata.existsByDatasetId("indicator")).thenReturn(true);
        when(metadata.findByDatasetId("indicator")).thenReturn(indicator);
        when(organizations.getOrganizationalUnitEntity("local")).thenReturn(tenant);
        when(provider.checkPermissions(any(), eq(PermissionLevelType.VIEWER))).thenAnswer(i -> ((MetadataSpatialUnitsEntity)i.getArgument(0)).isPublic());
        input.setApplicableSpatialUnit("Districts"); input.setOwnerId("local");
        input.setIsPublic(false); input.setPermissions(List.of()); input.setIndicatorValues(List.of());
        database = mockStatic(IndicatorDatabaseHandler.class);
        database.when(() -> IndicatorDatabaseHandler.createIndicatorValueTable(any(), any())).thenReturn("synthetic_VALUES");
        database.when(() -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName(anyString(), any(MetadataSpatialUnitsEntity.class))).thenReturn("synthetic_VIEW");
        database.when(() -> IndicatorDatabaseHandler.getViewTableNameFromValueTableName("synthetic_VALUES")).thenReturn("synthetic_VIEW");
        helper = mockStatic(DatabaseHelperUtil.class);
        mapper = mockStatic(IndicatorsMapper.class);
        mapper.when(() -> IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(any())).thenReturn(new DefaultClassificationMappingType());
    }
    @AfterEach void close() { mapper.close(); helper.close(); database.close(); }

    @Test void missingSpatialUnitFailsBeforeAnyDatabaseWrite() { reject(List.of(), 404); }
    @Test void privateForeignSpatialUnitIsNotReadable() { reject(List.of(unit("private", "foreign", false)), 404); }
    @Test void duplicatePublicNamesAreRejected() { reject(List.of(unit("one", "a", true), unit("two", "b", true)), 400); }
    @Test void duplicateLocalNamesAreRejected() { reject(List.of(unit("one", "local", true), unit("two", "local", true)), 400); }
    @Test void spatialUnitWithoutFeatureTableFailsBeforeWrites() {
        MetadataSpatialUnitsEntity incomplete = unit("incomplete", "foreign", true);
        incomplete.setDbTableName(null);
        reject(List.of(incomplete), 400);
    }

    private void reject(List<MetadataSpatialUnitsEntity> candidates, int code) {
        when(spatial.findAll()).thenReturn(candidates);
        ApiException error = assertThrows(ApiException.class, () -> manager.updateFeatures(input, "indicator"));
        assertEquals(code, error.getCode());
        database.verifyNoInteractions();
        verify(metadata, never()).saveAndFlush(any()); verify(joins, never()).saveAndFlush(any());
    }

    @Test void publicForeignUnitIsBoundToActualId() throws Exception { accepted(unit("public-id", "foreign", true)); }
    @Test void sameTenantLookupWinsOverPublicForeignDuplicate() throws Exception {
        MetadataSpatialUnitsEntity local = unit("local-id", "local", true);
        when(spatial.findAll()).thenReturn(List.of(local, unit("foreign-id", "foreign", true)));
        accepted(local);
    }
    @Test void explicitlySharedPrivateUnitIsAllowed() throws Exception {
        MetadataSpatialUnitsEntity shared = unit("shared-id", "foreign", false);
        when(provider.checkPermissions(shared, PermissionLevelType.VIEWER)).thenReturn(true);
        accepted(shared);
    }
    private void accepted(MetadataSpatialUnitsEntity selected) throws Exception {
        if (spatial.findAll().isEmpty()) when(spatial.findAll()).thenReturn(List.of(selected));
        assertEquals("indicator", manager.updateFeatures(input, "indicator"));
        database.verify(() -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName("synthetic_VALUES", selected));
        helper.verifyNoInteractions();
        verify(joins).saveAndFlush(argThat(j -> selected.getDatasetId().equals(j.getSpatialUnitId()) && tenant == j.getOwner() && !j.isPublic()));
    }

    @Test void existingBindingWinsOverNewLocalNameCollision() throws Exception {
        MetadataSpatialUnitsEntity bound = unit("original-id", "foreign", true);
        IndicatorSpatialUnitJoinEntity join = new IndicatorSpatialUnitJoinEntity();
        join.setSpatialUnitName("Districts"); join.setSpatialUnitId("original-id");
        MetadataIndicatorsEntity classification = new MetadataIndicatorsEntity();
        classification.setClassificationType(ClassificationTypeEnum.QUANTITATIVE);
        join.setMetadataIndicatorsEntity(classification);
        join.setIndicatorValueTableName("synthetic_VIEW");
        when(joins.findByIndicatorMetadataId("indicator")).thenReturn(List.of(join));
        when(joins.existsByIndicatorMetadataIdAndSpatialUnitId("indicator", "original-id")).thenReturn(true);
        when(joins.findByIndicatorMetadataIdAndSpatialUnitId("indicator", "original-id")).thenReturn(join);
        when(spatial.findByDatasetId("original-id")).thenReturn(bound);
        IndicatorPOSTInputTypeIndicatorValues value = new IndicatorPOSTInputTypeIndicatorValues();
        value.setValueType(IndicatorValueTypeEnum.NUMERIC); value.setValueMapping(List.of());
        input.setIndicatorValues(List.of(value));
        manager.updateFeatures(input, "indicator");
        database.verify(() -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(anyString(), eq(bound)));
        verify(spatial, never()).findAll();
        verify(joins).saveAndFlush(argThat(j -> "original-id".equals(j.getSpatialUnitId())));
    }

    @Test void revokedBoundSpatialUnitCannotBeReplacedByPublicNamesake() {
        IndicatorSpatialUnitJoinEntity join = new IndicatorSpatialUnitJoinEntity();
        join.setSpatialUnitName("Districts"); join.setSpatialUnitId("revoked");
        when(joins.findByIndicatorMetadataId("indicator")).thenReturn(List.of(join));
        when(spatial.findByDatasetId("revoked")).thenReturn(unit("revoked", "foreign", false));
        reject(List.of(unit("other", "local", true)), 404);
        verify(spatial, never()).findAll();
    }

    @Test void recordMaintenanceRebuildsViewUsingStoredSpatialId() throws Exception {
        MetadataSpatialUnitsEntity bound = unit("bound-id", "foreign", true);
        IndicatorSpatialUnitJoinEntity join = new IndicatorSpatialUnitJoinEntity();
        join.setSpatialUnitId("bound-id"); join.setSpatialUnitName("Districts");
        join.setIndicatorValueTableName("synthetic_VIEW");
        when(joins.findByIndicatorMetadataIdAndSpatialUnitId("indicator", "bound-id")).thenReturn(join);
        when(spatial.findByDatasetId("bound-id")).thenReturn(bound);
        manager.updateFeatureRecordByRecordId(new IndicatorPropertiesWithoutGeomType(), "indicator", "bound-id", "feature", "record");
        database.verify(() -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName("synthetic_VIEW", bound));
        helper.verifyNoInteractions();
        verify(spatial, never()).findAll();
    }

    @Test void metadataRepublishKeepsBoundSpatialIdAndInputOwnership() {
        MetadataSpatialUnitsEntity bound = unit("bound-id", "foreign", true);
        IndicatorSpatialUnitJoinEntity join = new IndicatorSpatialUnitJoinEntity();
        join.setSpatialUnitId("bound-id"); join.setSpatialUnitName("Districts");
        when(joins.findByIndicatorMetadataIdAndSpatialUnitName("indicator", "Districts")).thenReturn(join);
        when(spatial.findByDatasetId("bound-id")).thenReturn(bound);
        ReflectionTestUtils.invokeMethod(manager, "persistNamesOfIndicatorTablesAndServicesInJoinTable",
                "indicator", "Population", "Districts", "synthetic_VIEW", "style", List.of(), "local", false);
        verify(joins).saveAndFlush(argThat(j -> "bound-id".equals(j.getSpatialUnitId()) && tenant == j.getOwner()));
        helper.verifyNoInteractions();
    }

    @Test void laterFailureCleansAllocatedValueTableAndKeepsOriginalError() throws Exception {
        when(spatial.findAll()).thenReturn(List.of(unit("public-id", "foreign", true)));
        IllegalStateException failure = new IllegalStateException("synthetic join persistence failure");
        when(joins.saveAndFlush(any(IndicatorSpatialUnitJoinEntity.class))).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> manager.updateFeatures(input, "indicator")));
        database.verify(() -> IndicatorDatabaseHandler.deleteIndicatorValueTable(anyString()));
    }

    @Test void failedViewCreationStillCleansValueTableAndPreservesOriginalFailure() throws Exception {
        MetadataSpatialUnitsEntity unit = unit("public-id", "foreign", true);
        when(spatial.findAll()).thenReturn(List.of(unit));
        IOException failure = new IOException("synthetic view failure");
        IOException cleanup = new IOException("synthetic cleanup failure");
        database.when(() -> IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName("synthetic_VALUES", unit)).thenThrow(failure);
        database.when(() -> IndicatorDatabaseHandler.deleteIndicatorValueTable("synthetic_VIEW")).thenThrow(cleanup);
        assertSame(failure, assertThrows(IOException.class, () -> manager.updateFeatures(input, "indicator")));
        assertArrayEquals(new Throwable[]{cleanup}, failure.getSuppressed());
        database.verify(() -> IndicatorDatabaseHandler.deleteIndicatorValueTable("synthetic_VIEW"));
        verify(manager.ogcServiceManager, never()).publishDbLayerAsOgcService(any(), any(), any(), any());
    }
    private static OrganizationalUnitEntity tenant(String id) {
        OrganizationalUnitEntity t = new OrganizationalUnitEntity(); t.setOrganizationalUnitId(id); t.setIsMandant(true); return t;
    }
    private static MetadataSpatialUnitsEntity unit(String id, String tenantId, boolean visible) {
        MetadataSpatialUnitsEntity u = new MetadataSpatialUnitsEntity(); ReflectionTestUtils.setField(u, "datasetId", id); u.setDatasetName("Districts");
        u.setMandant(tenant(tenantId)); u.setPublic(visible); u.setDbTableName("geometry_" + id); return u;
    }
}
