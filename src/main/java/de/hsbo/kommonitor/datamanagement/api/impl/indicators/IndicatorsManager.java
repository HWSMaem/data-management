package de.hsbo.kommonitor.datamanagement.api.impl.indicators;

import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.ResultType;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialAccessFilter;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler.FeatureFilter;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.classification.CategoricalMappingItemEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.classification.DefaultClassificationMappingItemEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.topics.TopicsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.topics.TopicsRepository;
import de.hsbo.kommonitor.datamanagement.model.*;
import org.apache.commons.collections4.CollectionUtils;
import org.geotools.api.data.DataStore;
import org.geotools.feature.FeatureCollection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;

import de.hsbo.kommonitor.datamanagement.api.impl.database.LastModificationManager;
import de.hsbo.kommonitor.datamanagement.api.impl.exception.ResourceNotFoundException;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataIndicatorsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.RegionalReferenceValueEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.ReferenceManager;
import de.hsbo.kommonitor.datamanagement.api.impl.scripts.ScriptManager;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.util.DateTimeUtil;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultRecoveryFence;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWriteContext;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWriteCoordinator;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import de.hsbo.kommonitor.datamanagement.features.management.IndicatorDatabaseHandler;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.msg.MessageResolver;
import jakarta.transaction.Transactional;

@Transactional
@Repository
@Component
public class IndicatorsManager {
    @Autowired private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;
    @Autowired private PrivateResultWriteCoordinator privateResultWriter;
    @Autowired private TokenParserFactory recoveryTokenParsers;
    @Autowired private org.springframework.transaction.PlatformTransactionManager privateResultTransactionManager;


    @Autowired
    private SpatialAccessGrantRepository spatialAccessGrants;

    private static final Logger LOG = LoggerFactory.getLogger(IndicatorsManager.class);

    private static final String MSG_INDICATOR_EXISTS_ERROR = "indicator-exists-error";
    private static final String MSG_CLASSIFICATION_MAPPING_ITEM_ERROR = "invalid-classification-mapping-item-error";
    private static final String MSG_CLASSIFICATION_MAPPING_ERROR = "invalid-classification-mapping-error";
    private static final String MSG_INVALID_INDICATOR_TYPE = "conflicting-indicator-value-type-error";
    private static final String MSG_CONFLICTING_CLASSIFICATION = "conflicting-classification-value-type-error";
    private static final String MSG_INVALID_TIMESTAMP_ERROR = "invalid_timestamp_error";

    @Autowired
    private IndicatorsMetadataRepository indicatorsMetadataRepo;

    @Autowired
    private OrganizationalUnitRepository organizationalUnitRepository;

    @Autowired
    private IndicatorSpatialUnitsRepository indicatorsSpatialUnitsRepo;

    @Autowired
    private TopicsRepository topicsRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    OGCWebServiceManager ogcServiceManager;

    @Autowired
    ScriptManager scriptManager;

    @Autowired
    SpatialUnitsMetadataRepository spatialUnitsMetadataRepo;

    @Autowired
    OrganizationalUnitManager orgaManager;

    @Autowired
    PermissionManager permissionManager;

    @Autowired
    IndicatorsMapper indicatorsMapper;

    @Autowired
    MessageResolver messageResolver;

    @Autowired
    private LastModificationManager lastModManager;

    @Autowired
    private AuthInfoProviderFactory authInfoProviderFactory;

    public String updateMetadata(IndicatorMetadataPATCHInputType metadata, String indicatorId) throws Exception {
        LOG.info("Trying to update indicator metadata for datasetId '{}'", indicatorId);
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            MetadataIndicatorsEntity metadataEntity = indicatorsMetadataRepo.findByDatasetId(indicatorId);

            String indicatorName = metadata.getDatasetName();
            String characteristicValue = metadata.getCharacteristicValue();
            IndicatorTypeEnum indicatorType = metadata.getIndicatorType();
            CreationTypeEnum creationType = metadata.getCreationType();

            LOG.info("Trying to update indicator using following parameters: name '{}', characteristicValue '{}', indicatorType '{}', creationType '{}'", indicatorName, characteristicValue, indicatorType, creationType.toString());

            /*
             * check if there are changes to key-properties
             *
             * if there are changes then we must check, if the combination of three key properties already exists!
             */
            if (keyPropertiesHaveChanged(metadataEntity, indicatorName, characteristicValue, indicatorType)) {
                if (indicatorsMetadataRepo.existsByDatasetNameAndCharacteristicValueAndIndicatorType(indicatorName, characteristicValue, indicatorType)) {
                    MetadataIndicatorsEntity existingIndicator = indicatorsMetadataRepo.findByDatasetName(indicatorName);
                    LOG.error(
                            "The indicator metadataset with datasetName '{}', characteristicValue '{}' and indicatorType '{}' already exists. Thus aborting update indicator request.",
                            indicatorName, characteristicValue, indicatorType);
                    String errMsg = messageResolver.getMessage(MSG_INDICATOR_EXISTS_ERROR);
                    throw new Exception(String.format(errMsg, indicatorName, existingIndicator.getOwner().getMandant().getName()));
                }
            }

            /*
             * call DB tool to update features
             */
            updateMetadata(metadata, metadataEntity);

            indicatorsMetadataRepo.saveAndFlush(metadataEntity);
            ReferenceManager.updateReferences(metadata.getRefrencesToGeoresources(),
                    metadata.getRefrencesToOtherIndicators(), metadataEntity.getDatasetId());

            List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnits = indicatorsSpatialUnitsRepo
                    .findByIndicatorMetadataId(indicatorId);

            for (IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity : indicatorSpatialUnits) {
                if(privateResults.hasMarker(indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(),indicatorSpatialUnitJoinEntity.getSpatialUnitId()))continue;

                try {
                    String datasetTitle = createTitleForWebService(indicatorSpatialUnitJoinEntity.getSpatialUnitName(),
                            indicatorSpatialUnitJoinEntity.getIndicatorName());

                    String styleName = publishStyleForWebServices(metadata.getDefaultClassificationMapping(),
                            datasetTitle, metadataEntity, indicatorSpatialUnitJoinEntity);

                    ogcServiceManager.publishDbLayerAsOgcService(
                            indicatorSpatialUnitJoinEntity.getIndicatorViewTableName(), datasetTitle, styleName,
                            ResourceTypeEnum.INDICATOR);

                    List<String> allowedRoles = indicatorSpatialUnitJoinEntity.getPermissions().stream()
                            .map(PermissionEntity::getPermissionId).collect(Collectors.toList());

                    persistNamesOfIndicatorTablesAndServicesInJoinTable(indicatorId,
                            metadataEntity.getDatasetName(),
                            indicatorSpatialUnitJoinEntity.getSpatialUnitName(),
                            indicatorSpatialUnitJoinEntity.getIndicatorViewTableName(),
                            styleName,
                            allowedRoles,
                            indicatorSpatialUnitJoinEntity.getOwner().getOrganizationalUnitId(),
                            Boolean.TRUE.equals(indicatorSpatialUnitJoinEntity.isPublic()));
                } catch (Exception e) {
                    LOG.error("An error occurred while trying to publish data layer for indicator with id {} and spatial unit with id {}.", indicatorId, indicatorSpatialUnitJoinEntity.getSpatialUnitId());
                    LOG.debug("Error was: {}", e.getMessage());
                }

            }

            return indicatorId;
        } else {
            LOG.error(
                    "No indicator dataset with datasetId '{}' was found in database. Update metadata request has no effect.",
                    indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator metadata, but no dataset exists with datasetId " + indicatorId);
        }
    }

    public String updateIndicatorPermissions(PermissionLevelInputType indicatorData, String indicatorId, String spatialUnitId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        if(Boolean.TRUE.equals(indicatorData.getIsPublic()))privateResults.rejectMutation(indicatorId,spatialUnitId);
        LOG.info("Trying to update indicator roles for indicatorId '{}' and spatialUnitId '{}'", indicatorId, spatialUnitId);
        if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId)) {
            IndicatorSpatialUnitJoinEntity indicatorEntity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);

            if (keyPropertiesHaveChanged(indicatorEntity, indicatorData)) {
                indicatorEntity.setPermissions(permissionManager.retrievePermissions(indicatorData.getPermissions()));
                indicatorEntity.setPublic(indicatorData.getIsPublic());

                indicatorsSpatialUnitsRepo.saveAndFlush(indicatorEntity);
                LOG.info(
                        "Successfully updated the roles for indicator dataset with indicatorId '{}' and spatialUnitId '{}'.",
                        indicatorId, spatialUnitId);
                return indicatorEntity.getEntryId();
            }else{
                LOG.info(
                        "The roles for indicator dataset with indicatorId '{}' and spatialUnitId '{}' have not changed. Update has no effect.",
                        indicatorId, spatialUnitId);
                return "";
            }


        } else {
            LOG.error(
                    "No indicator dataset with indicatorId '{}' and spatialUnitId '{}' was found in database." +
                            " Update indicator permissions request has no effect.", indicatorId, spatialUnitId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator metadata, but no dataset exists with datasetId " + indicatorId);
        }
    
        }
    }

    public String updateIndicatorPermissions(PermissionLevelInputType indicatorData, String indicatorId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        LOG.info("Trying to update indicator roles for indicatorId '{}'", indicatorId);
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            var indicatorEntity = indicatorsMetadataRepo.findByDatasetId(indicatorId);

            if (keyPropertiesHaveChanged(indicatorEntity, indicatorData)) {
                indicatorEntity.setPermissions(permissionManager.retrievePermissions(indicatorData.getPermissions()));
                indicatorEntity.setPublic(indicatorData.getIsPublic());
                indicatorsMetadataRepo.saveAndFlush(indicatorEntity);
                LOG.info(
                        "Successfully updated the roles for indicator dataset with indicatorId '{}'.",
                        indicatorId);
                return indicatorEntity.getDatasetId();
            } else {
                LOG.info(
                        "The roles for indicator dataset with indicatorId '{}' have not changed. Update has no effect.",
                        indicatorId);
                return "";
            }


        } else {
            LOG.error(
                    "No indicator dataset with indicatorId '{}' was found in database. Update request has no effect.",
                    indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator permissions, but no dataset exists with datasetId " + indicatorId);
        }
    
        }
    }

    public String updateOwnership(OwnerInputType owner, String indicatorId, String spatialUnitId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        LOG.info("Trying to update indicator ownership for indicatorId '{}' and spatialUnitId '{}'", indicatorId, spatialUnitId);
        if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId)) {
            IndicatorSpatialUnitJoinEntity indicatorEntity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
            indicatorEntity.setOwner(orgaManager.getOrganizationalUnitEntity(owner.getOwnerId()));

            indicatorsSpatialUnitsRepo.saveAndFlush(indicatorEntity);
            LOG.info("Successfully updated the ownership for indicator dataset with indicatorId '{}' and spatialUnitId '{}'.",
                        indicatorId, spatialUnitId);
            return indicatorEntity.getEntryId();

        } else {
            LOG.error(
                    "No indicator dataset with indicatorId '{}' and spatialUnitId '{}' was found in database. Update request has no effect.",
                    indicatorId, spatialUnitId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator permissions, but no dataset exists with datasetId " + indicatorId);
        }
    
        }
    }

    public String updateOwnership(OwnerInputType owner, String indicatorId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        LOG.info("Trying to update indicator metadata ownership for datasetId '{}'", indicatorId);
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            MetadataIndicatorsEntity metadataEntity = indicatorsMetadataRepo.findByDatasetId(indicatorId);
            metadataEntity.setOwner(orgaManager.getOrganizationalUnitEntity(owner.getOwnerId()));

            indicatorsMetadataRepo.saveAndFlush(metadataEntity);
            LOG.info("Successfully updated the ownership for indicator dataset with indicatorId '{}'.", indicatorId);
            return indicatorId;
        } else {
            LOG.error("No indicator dataset with datasetId '{}' was found in database. Update ownership request has no effect.", indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator ownership, but no dataset exists with datasetId " + indicatorId);
        }
    
        }
    }

    private boolean keyPropertiesHaveChanged(RestrictedEntity indicatorEntity, PermissionLevelInputType indicatorData) {
        List<String> oldRoleIds = indicatorEntity.getPermissions().stream().map(PermissionEntity::getPermissionId).collect(Collectors.toList());
        HashSet<String> newRoleIds = new HashSet<>(indicatorData.getPermissions());

        return !CollectionUtils.isEqualCollection(oldRoleIds, newRoleIds) || indicatorEntity.isPublic() != indicatorData.getIsPublic();
    }

    private boolean keyPropertiesHaveChanged(MetadataIndicatorsEntity metadataEntity, String indicatorName,
                                             String characteristicValue, IndicatorTypeEnum indicatorType) {

        if (!metadataEntity.getDatasetName().equalsIgnoreCase(indicatorName)) {
            return true;
        }
        // characteristic value might be null, so check for that first
        if (metadataEntity.getCharacteristicValue() != null) {
            if (!metadataEntity.getCharacteristicValue().equalsIgnoreCase(characteristicValue)) {
                return true;
            }
        }

        return !metadataEntity.getIndicatorType().equals(indicatorType);
    }

    private void updateMetadata(IndicatorMetadataPATCHInputType metadata, MetadataIndicatorsEntity entity) throws Exception {
        entity.setDatasetName(metadata.getDatasetName());
        entity.setCharacteristicValue(metadata.getCharacteristicValue());
        entity.setIndicatorType(metadata.getIndicatorType());
        entity.setCreationType(metadata.getCreationType());

        if (metadata.getDisplayOrder() != null) {
            entity.setDisplayOrder(metadata.getDisplayOrder().intValue());
        }
        entity.setReferenceDateNote(metadata.getReferenceDateNote());

        CommonMetadataType genericMetadata = metadata.getMetadata();
        entity.setContact(genericMetadata.getContact());
        entity.setDataSource(genericMetadata.getDatasource());
        entity.setDescription(genericMetadata.getDescription());
        entity.setDataBasis(genericMetadata.getDatabasis());
        entity.setNote(genericMetadata.getNote());
        entity.setLiterature(genericMetadata.getLiterature());

        java.util.Date lastUpdate = DateTimeUtil.fromLocalDate(genericMetadata.getLastUpdate());
        entity.setLastUpdate(lastUpdate);
        entity.setUpdateIntervall(genericMetadata.getUpdateInterval());
        entity.setProcessDescription(metadata.getProcessDescription());
        entity.setUnit(metadata.getUnit());
        entity.setLowestSpatialUnitForComputation(metadata.getLowestSpatialUnitForComputation());

        if (metadata.getDefaultClassificationMapping() != null) {
            setClassificationMapping(entity, metadata.getDefaultClassificationMapping());
        }

        /*
         * add topic to referenced topics, but only if topic is not yet included!
         */
        entity.setTopicReference(metadata.getTopicReference());

        entity.setAbbreviation(metadata.getAbbreviation());
        entity.setHeadlineIndicator(metadata.getIsHeadlineIndicator());
        entity.setInterpretation(metadata.getInterpretation());
        entity.setTags(new HashSet<>(metadata.getTags()));

        if(entity.getPrecision() != null && metadata.getPrecision() != null && !entity.getPrecision().equals(metadata.getPrecision())) {
            LOG.warn("Precision changed for existing indicator from {} to {}. This may affect the representation of " +
                            "indicator values.",
                    entity.getPrecision(), metadata.getPrecision());
        }
        entity.setPrecision(metadata.getPrecision());

        Collection<RegionalReferenceValueEntity> regRefValues = new ArrayList<>();

        for (RegionalReferenceValueType regionalReferenceValueType : metadata.getRegionalReferenceValues()) {
        	RegionalReferenceValueEntity regRefEntity = new RegionalReferenceValueEntity();

        	regRefEntity.setReferenceDate(regionalReferenceValueType.getReferenceDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        	regRefEntity.setRegionalAverage(regionalReferenceValueType.getRegionalAverage());
        	regRefEntity.setRegionalSum(regionalReferenceValueType.getRegionalSum());
        	regRefEntity.setSpatiallyUnassignable(regionalReferenceValueType.getSpatiallyUnassignable());

        	regRefValues.add(regRefEntity);
		}

        entity.setRegionalReferenceValues(regRefValues);

        // persist in db
        indicatorsMetadataRepo.saveAndFlush(entity);
    }

    public void updateJoinedSpatialUnitName(String spatialUnitId, String newName) {
        try(var privateResultLease=privateResults.writeLock()) {
    	List<IndicatorSpatialUnitJoinEntity> affectedIndicatorEntries = indicatorsSpatialUnitsRepo.findBySpatialUnitId(spatialUnitId);

        for (IndicatorSpatialUnitJoinEntity affectedIndicatorEntry : affectedIndicatorEntries) {
            affectedIndicatorEntry.setSpatialUnitName(newName);

        }

        // flush all changes to database
        indicatorsSpatialUnitsRepo.saveAllAndFlush(affectedIndicatorEntries);

        // Views bind the stable spatialUnitId and feature table, not this display
        // name. Name maintenance must not recreate private-result views.

        lastModManager.updateLastDatabaseModificationIndicators();

    
        }
    }

    @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public String updateFeatures(IndicatorPUTInputType indicatorData, String indicatorId) throws Exception {
        try (var lease=privateResults.writeLock()) {
            var tx=new org.springframework.transaction.support.TransactionTemplate(privateResultTransactionManager);
            if(indicatorData.getPrivateResult()==null) {
                return inTransaction(tx,()->{
                    var meta=indicatorsMetadataRepo.findByDatasetId(indicatorId);
                    if(meta!=null) {
                        var spatial=resolveSpatialUnitForImport(indicatorData.getApplicableSpatialUnit(),meta);
                        privateResults.rejectMutation(indicatorId,spatial.getDatasetId());
                    }
                    return updateFeaturesUnprotected(indicatorData,indicatorId);
                });
            }
            var target=inTransaction(tx,()->{
                var metadata=requireIndicator(indicatorId);
                return loadPrivateTarget(metadata,resolveSpatialUnitForImport(indicatorData.getApplicableSpatialUnit(),metadata));
            });
            return privateResultWriter.execute(indicatorId,target.spatial(),target.metadata(),target.join(),indicatorData,
                    authInfoProviderFactory.createAuthInfoProvider(),()->inTransaction(tx,()->{
                        updateFeaturesUnprotected(indicatorData,indicatorId);
                        return indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId,target.spatial().getDatasetId());
                    }));
        }
    }

    /** Internal maintenance methods used by the command adapter, with no controller mapping. */
    @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public PrivateResultWriteCoordinator.RecoveryTarget preparePrivateResultRecovery(PrivateResultRecoveryFence fence,
            String indicatorId,String spatialId,String actorAuthorization) throws Exception {
        try(var lease=privateResults.writeLock()) {
            var tx=new org.springframework.transaction.support.TransactionTemplate(privateResultTransactionManager);
            var target=inTransaction(tx,()->loadRecoveryTarget(indicatorId,spatialId));
            return privateResultWriter.prepareRecovery(fence,target.spatial(),target.metadata(),target.join(),actorAuthorization,
                    authInfoProviderFactory,recoveryTokenParsers);
        }
    }

    @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public String recoverPrivateResult(PrivateResultRecoveryFence fence,UUID ticket,String indicatorId,String spatialId,
            PrivateResultWriteContext context) throws Exception {
        var input=context.input();
        try(var lease=privateResults.writeLock()) {
            var tx=new org.springframework.transaction.support.TransactionTemplate(privateResultTransactionManager);
            var target=inTransaction(tx,()->loadRecoveryTarget(indicatorId,spatialId));
            if(!target.spatial().getDatasetName().equals(input.getApplicableSpatialUnit()))throw PrivateResultWire.error(409);
            return privateResultWriter.recover(fence,ticket,indicatorId,target.spatial(),target.metadata(),target.join(),input,
                    authInfoProviderFactory,recoveryTokenParsers,()->inTransaction(tx,()->{
                        writeRecoveredFeatures(input,indicatorId,target.spatial());
                        return indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId,spatialId);
                    }),context);
        }
    }

    private record PrivateTarget(MetadataIndicatorsEntity metadata,MetadataSpatialUnitsEntity spatial,IndicatorSpatialUnitJoinEntity join){}
    private MetadataIndicatorsEntity requireIndicator(String indicatorId) {
        var metadata=indicatorsMetadataRepo.findByDatasetId(indicatorId);
        if(metadata==null)throw PrivateResultWire.error(404);
        return metadata;
    }
    private PrivateTarget loadRecoveryTarget(String indicatorId,String spatialId) {
        var spatial=spatialUnitsMetadataRepo.findByDatasetId(spatialId);
        if(spatial==null)throw PrivateResultWire.error(404);
        initializePolicy(spatial);
        return loadPrivateTarget(requireIndicator(indicatorId),spatial);
    }
    private PrivateTarget loadPrivateTarget(MetadataIndicatorsEntity metadata,MetadataSpatialUnitsEntity spatial) {
        var join=indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(metadata.getDatasetId(),spatial.getDatasetId());
        initializePolicy(join==null?metadata:join);
        metadata.getAvailableTimestamps();
        return new PrivateTarget(metadata,spatial,join);
    }
    private void initializePolicy(RestrictedEntity policy) {
        for(var permission:policy.getPermissions())if(permission.getOrganizationalUnit()!=null)permission.getOrganizationalUnit().getName();
        if(policy.getOwner()!=null)policy.getOwner().getOrganizationalUnitId();
    }
    @FunctionalInterface private interface CheckedWork<T>{T run() throws Exception;}
    private <T> T inTransaction(org.springframework.transaction.support.TransactionTemplate tx,CheckedWork<T> work) throws Exception {
        try{return tx.execute(status->{try{return work.run();}catch(Exception e){throw new PrivateResultWorkException(e);}});}
        catch(PrivateResultWorkException e){throw (Exception)e.getCause();}
    }
    private static class PrivateResultWorkException extends RuntimeException {PrivateResultWorkException(Exception cause){super(cause);}}
    private void writeRecoveredFeatures(IndicatorPUTInputType input,String indicator,MetadataSpatialUnitsEntity spatial) throws Exception {
        var existing=indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicator,spatial.getDatasetId());
        if(existing!=null)IndicatorDatabaseHandler.deleteIndicatorValueTable(existing.getIndicatorViewTableName());
        String values=createIndicatorValueTable(input.getIndicatorValues(),indicator,checkInputData(input));
        String view=IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName(values,spatial);
        var metadata=indicatorsMetadataRepo.findByDatasetId(indicator);
        persistNamesOfIndicatorTablesAndServicesInJoinTable(indicator,metadata.getDatasetName(),spatial.getDatasetName(),view,null,input.getPermissions(),input.getOwnerId(),false,spatial);
        metadata=addNewTimestampsToMetadataEntry(input.getIndicatorValues(),metadata);metadata.setLastUpdate(java.util.Calendar.getInstance().getTime());indicatorsMetadataRepo.saveAndFlush(metadata);
        lastModManager.updateLastDatabaseModificationIndicators();
    }
    private String updateFeaturesUnprotected(IndicatorPUTInputType indicatorData, String indicatorId) throws Exception {
        LOG.info("Trying to update indicator features for datasetId '{}'", indicatorId);
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            String spatialUnitName = indicatorData.getApplicableSpatialUnit();

            MetadataIndicatorsEntity indicatorMetadataEntry = indicatorsMetadataRepo.findByDatasetId(indicatorId);
            MetadataSpatialUnitsEntity spatialUnit = resolveSpatialUnitForImport(spatialUnitName, indicatorMetadataEntry);
            String datasetTitle = createTitleForWebService(spatialUnitName, indicatorMetadataEntry.getDatasetName());

			IndicatorValueTypeEnum valueType = checkInputData(indicatorData);

            if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitName(indicatorId, spatialUnitName)) {
                IndicatorSpatialUnitJoinEntity indicatorSpatialsUnitsEntity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitName(indicatorId, spatialUnitName);
                // First check, if indicator values have the proper type regard to the classification type from metadata
                ClassificationTypeEnum classification = indicatorSpatialsUnitsEntity.getMetadataIndicatorsEntity().getClassificationType();
                if (ClassificationTypeEnum.QUALITATIVE.equals(classification) && !IndicatorValueTypeEnum.CATEGORICAL.equals(valueType)) {
                    String errMsg = messageResolver.getMessage(MSG_CONFLICTING_CLASSIFICATION);
                    throw new ApiException(400, String.format(errMsg, ClassificationTypeEnum.QUALITATIVE.getValue(), IndicatorValueTypeEnum.CATEGORICAL.getValue()));
                }

                if (ClassificationTypeEnum.QUANTITATIVE.equals(classification) && !IndicatorValueTypeEnum.NUMERIC.equals(valueType)) {
                    String errMsg = messageResolver.getMessage(MSG_CONFLICTING_CLASSIFICATION);
                    throw new ApiException(400, String.format(errMsg, ClassificationTypeEnum.QUANTITATIVE.getValue(), IndicatorValueTypeEnum.NUMERIC.getValue()));
                }

                String indicatorViewTableName = indicatorSpatialsUnitsEntity.getIndicatorViewTableName();

                /*
                 * call DB tool to update features
                 */
                IndicatorDatabaseHandler.updateIndicatorFeatures(indicatorData, indicatorViewTableName);

                indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, spatialUnit);

                // handle OGC web service
                String styleName;

                DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
                styleName = indicatorData.getPrivateResult()!=null ? null : publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);


                if(indicatorData.getPrivateResult()==null) ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);

                /*
                 * set wms and wfs urls within metadata
                 */
                persistNamesOfIndicatorTablesAndServicesInJoinTable(indicatorId, indicatorMetadataEntry.getDatasetName(),
                        spatialUnitName, indicatorViewTableName, styleName,
                        indicatorData.getPermissions(), indicatorData.getOwnerId(), indicatorData.getIsPublic(), spatialUnit);

            } else {
                LOG.info(
                        "No indicator dataset for the given indicatorId '{}' and spatialUnitName '{}' was found in database. Update request will create associated feature table for the first time. Also OGC publishment will be done",
                        indicatorId, spatialUnitName);

                String indicatorViewTableName = null;
                String indicatorValueTable = null;
                boolean publishedAsService = false;
                try {
                    indicatorValueTable = indicatorData.getPrivateResult()==null
                            ? createIndicatorValueTable(indicatorData.getIndicatorValues(), indicatorId, valueType)
                            : IndicatorDatabaseHandler.createPrivateIndicatorValueTable(indicatorData.getIndicatorValues(), valueType);
                    indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName(indicatorValueTable, spatialUnit);
//					deleteIndicatorValueTable(indicatorValueTable);

                    // handle OGC web service
                    String styleName;

                    DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
                    styleName = indicatorData.getPrivateResult()!=null ? null : publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);

                    publishedAsService = indicatorData.getPrivateResult()==null && ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);

                    persistNamesOfIndicatorTablesAndServicesInJoinTable(indicatorId, indicatorMetadataEntry.getDatasetName(),
                            spatialUnitName, indicatorViewTableName, styleName,
                            indicatorData.getPermissions(), indicatorData.getOwnerId(), indicatorData.getIsPublic(), spatialUnit);
                } catch (Exception e) {
                    /*
                     * remove partially created resources and thrwo error
                     */
                    LOG.error("Error while creating indicator with id {} for spatialUnit {}.", indicatorId, spatialUnitName, e);

                    LOG.info("Deleting partially created resources");

                    try {

                        // The value table exists even if view creation never returned.
                        String cleanupView = indicatorViewTableName != null ? indicatorViewTableName
                                : (indicatorValueTable != null ? IndicatorDatabaseHandler.getViewTableNameFromValueTableName(indicatorValueTable) : null);
                        clearPartialResources(cleanupView, publishedAsService, indicatorId, spatialUnitName);

                    } catch (Exception e2) {
                        LOG.error("Error while deleting partially created georesource.", e2);
                        e.addSuppressed(e2);
                    }
                    throw e;
                }

            }
            indicatorMetadataEntry = addNewTimestampsToMetadataEntry(indicatorData.getIndicatorValues(), indicatorMetadataEntry);
            indicatorMetadataEntry.setLastUpdate(java.util.Calendar.getInstance().getTime());
            indicatorsMetadataRepo.saveAndFlush(indicatorMetadataEntry);

            return indicatorId;

        } else {
            LOG.error(
                    "No indicator dataset with datasetId '{}' was found in database. Update request has no effect.",
                    indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator features, but no dataset exists with datasetId " + indicatorId);
        }
    }

    /** Maintenance of an existing association must retain its identity, even across mandants. */
    private MetadataSpatialUnitsEntity getBoundSpatialUnit(IndicatorSpatialUnitJoinEntity binding) {
        MetadataSpatialUnitsEntity unit = spatialUnitsMetadataRepo.findByDatasetId(binding.getSpatialUnitId());
        if (unit == null) {
            throw new IllegalArgumentException("Bound spatial unit no longer exists");
        }
        return unit;
    }

    /** Resolve once before any value write, using the catalogue's existing VIEWER policy. */
    private MetadataSpatialUnitsEntity resolveSpatialUnitForImport(String name, MetadataIndicatorsEntity indicator) throws ApiException {
        AuthInfoProvider provider = authInfoProviderFactory.createAuthInfoProvider();
        List<IndicatorSpatialUnitJoinEntity> bindings = indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(indicator.getDatasetId())
                .stream().filter(j -> java.util.Objects.equals(name, j.getSpatialUnitName())).toList();
        if (bindings.size() > 1) {
            throw new ApiException(400, "Ambiguous spatial unit name for indicator: " + name);
        }
        if (!bindings.isEmpty()) {
            MetadataSpatialUnitsEntity bound = spatialUnitsMetadataRepo.findByDatasetId(bindings.get(0).getSpatialUnitId());
            return requireReadableSpatialUnit(bound, provider, name);
        }
        List<MetadataSpatialUnitsEntity> readable = spatialUnitsMetadataRepo.findAll().stream()
                .filter(u -> java.util.Objects.equals(name, u.getDatasetName()))
                .filter(u -> provider.checkPermissions(u, PermissionLevelType.VIEWER)).toList();
        String mandantId = resolveMandantId(indicator.getOwner());
        List<MetadataSpatialUnitsEntity> local = mandantId == null ? List.of() : readable.stream()
                .filter(u -> u.getMandant() != null && mandantId.equals(u.getMandant().getOrganizationalUnitId())).toList();
        List<MetadataSpatialUnitsEntity> candidates = local.isEmpty() ? readable : local;
        if (candidates.isEmpty()) {
            throw new ApiException(404, "No readable spatial unit found: " + name);
        }
        if (candidates.size() != 1) {
            throw new ApiException(400, "Ambiguous spatial unit name: " + name);
        }
        return requireReadableSpatialUnit(candidates.get(0), provider, name);
    }

    private MetadataSpatialUnitsEntity requireReadableSpatialUnit(MetadataSpatialUnitsEntity unit, AuthInfoProvider provider, String name) throws ApiException {
        if (unit == null || !provider.checkPermissions(unit, PermissionLevelType.VIEWER)) {
            throw new ApiException(404, "No readable spatial unit found: " + name);
        }
        if (unit.getDbTableName() == null || unit.getDbTableName().isBlank()) {
            throw new ApiException(400, "Spatial unit has no feature table: " + name);
        }
        return unit;
    }

    private IndicatorValueTypeEnum checkInputData(IndicatorPUTInputType indicatorData) throws Exception {
        List<IndicatorPOSTInputTypeIndicatorValues> indicatorValues = indicatorData.getIndicatorValues();
        IndicatorValueTypeEnum valueType;
        if(!indicatorValues.isEmpty()) {
            valueType = indicatorValues.get(0).getValueType();
        }
        else {
            return null;
        }

        boolean sameValueType = indicatorValues.stream().allMatch(i -> i.getValueType().equals(valueType));
        if(!sameValueType) {
            String errMsg = messageResolver.getMessage(MSG_INVALID_INDICATOR_TYPE);
            throw new ApiException(400, String.format(errMsg, valueType.getValue()));
        }

        if (valueType.equals(IndicatorValueTypeEnum.NUMERIC)) {
            checkIndicatorValueTypes(indicatorValues, IndicatorPOSTInputTypeNumericalValueMapping.class, IndicatorValueTypeEnum.NUMERIC);
        } else if (valueType.equals(IndicatorValueTypeEnum.CATEGORICAL)){
            checkIndicatorValueTypes(indicatorValues, IndicatorPOSTInputTypeCategoricalValueMapping.class, IndicatorValueTypeEnum.CATEGORICAL);
        } else {
            throw new ApiException(400, String.format("Unsupported indicator value type '%s'", valueType.getValue()));
        }
        return valueType;
    }

    private void checkIndicatorValueTypes(List<IndicatorPOSTInputTypeIndicatorValues> indicatorValues, Class<? extends IndicatorPOSTInputTypeValueMapping> expectedClass, IndicatorValueTypeEnum valueType) throws ApiException {
        for (IndicatorPOSTInputTypeIndicatorValues indicatorPOSTInputTypeIndicatorValues : indicatorValues) {
            List<IndicatorPOSTInputTypeValueMapping> valueMapping = indicatorPOSTInputTypeIndicatorValues.getValueMapping();
            for (IndicatorPOSTInputTypeValueMapping indicatorPOSTInputTypeValueMapping : valueMapping) {
                // Ensure that all mappings have numeric  indicator type
                if (!expectedClass.isInstance(indicatorPOSTInputTypeValueMapping)) {
                    String errMsg = messageResolver.getMessage(MSG_INVALID_INDICATOR_TYPE);
                    throw new ApiException(400, String.format(errMsg, valueType.getValue()));
                }
            }
        }
    }

    public void clearPartialResources(String indicatorViewTableName, boolean publishedAsService, String indicatorId, String spatialUnitName) throws Exception {
        try {

            LOG.info("Delete indicatorValue table if exists for tableName '{}'", indicatorViewTableName);
            if (indicatorViewTableName != null) {
                IndicatorDatabaseHandler.deleteIndicatorValueTable(indicatorViewTableName);
            }

            LOG.info("Unpublish OGC services if exists");
            if (publishedAsService) {
                ogcServiceManager.unpublishDbLayer(indicatorViewTableName, ResourceTypeEnum.INDICATOR);
            }


            LOG.info("Delete indicatorSpatialUnitJoinEntities if exists for metadataId '{}'", indicatorId);
            if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitName(indicatorId, spatialUnitName))
                indicatorsSpatialUnitsRepo.deleteByIndicatorMetadataIdAndSpatialUnitName(indicatorId, spatialUnitName);

        } catch (Exception e) {
            LOG.error("Error while deleting partially created georesource.", e);
            throw e;
        }
    }


    private String publishStyleForWebServices(AbstractClassificationMappingType classificationMapping,
                                              String datasetTitle,
                                              MetadataIndicatorsEntity metadataEntity,
                                              IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity) throws Exception {
        if (classificationMapping instanceof DefaultClassificationMappingType defaultClassificationMapping) {
            String styleName;
            if (classificationMapping == null
                    || defaultClassificationMapping.getItems() == null
                    || defaultClassificationMapping.getItems().isEmpty()) {
                defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(metadataEntity);
            }
            styleName = publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle,
                    indicatorSpatialUnitJoinEntity.getIndicatorViewTableName());
            return styleName;
        } else {
            throw new UnsupportedOperationException(String.format("Updating classification of type '%s' not supported.",
                    classificationMapping.getClass().getSimpleName()));
        }
    }

    private String publishDefaultStyleForWebServices(DefaultClassificationMappingType defaultClassificationMappingType, String datasetTitle,
                                                     String indicatorViewTableName) throws Exception {
        // sorted list of ascending dates
        List<String> availableDates = IndicatorDatabaseHandler.getAvailableDates(indicatorViewTableName);

        if (!availableDates.isEmpty()) {
            //pick the most current date and use its property for default style
            String mostCurrentDate = availableDates.get(availableDates.size() - 1);
//			mostCurrentDate = IndicatorDatabaseHandler.DATE_PREFIX + mostCurrentDate;
//
//
//			List<Float> indicatorValues = IndicatorDatabaseHandler.getAllIndicatorValues(indicatorValueTableName, mostCurrentDate);
//
            // year-month-day
            String[] dateComponents = mostCurrentDate.split("-");

            DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();
            FeatureCollection validFeatures = IndicatorDatabaseHandler.getValidFeaturesAsFeatureCollection(dataStore, indicatorViewTableName, new BigDecimal(dateComponents[0]), new BigDecimal(dateComponents[1]), new BigDecimal(dateComponents[2]));

            String targetPropertyName = IndicatorDatabaseHandler.DATE_PREFIX + mostCurrentDate;

            // handle OGC web service
            String styleName = ogcServiceManager.createAndPublishStyle(datasetTitle, validFeatures, defaultClassificationMappingType, targetPropertyName);

            DatabaseHelperUtil.disposePostGisDataStore(dataStore);
            return styleName;
        }


        return null;
    }

    private String createTitleForWebService(String spatialUnitName, String indicatorName) {
        return indicatorName + "_" + spatialUnitName;
    }

    public IndicatorOverviewType getIndicatorById(String indicatorId) throws Exception {
        return getIndicatorById(indicatorId, null);
    }

    public IndicatorOverviewType getIndicatorById(String indicatorId, AuthInfoProvider provider) throws Exception {
        LOG.info("Retrieving indicator metadata for datasetId '{}'", indicatorId);
        MetadataIndicatorsEntity indicatorsMetadataEntity = fetchMetadataIndicatorsEntity(provider, indicatorId);

        List<IndicatorReferenceType> indicatorReferences = ReferenceManager.getIndicatorReferences(indicatorsMetadataEntity.getDatasetId());
        List<GeoresourceReferenceType> georesourcesReferences = ReferenceManager.getGeoresourcesReferences(indicatorsMetadataEntity.getDatasetId());

        List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnits = indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(indicatorId);

        IndicatorOverviewType output = indicatorsMapper
                .mapToSwaggerIndicator(indicatorsMetadataEntity, indicatorReferences, georesourcesReferences, indicatorSpatialUnits);
        suppressRestrictedReferenceValues(output, indicatorsMetadataEntity, provider);
        return output;
    }

    public List<IndicatorOverviewType> getAllIndicatorsMetadata() {
        return getAllIndicatorsMetadata(null);
    }

    public List<IndicatorOverviewType> getAllIndicatorsMetadata(AuthInfoProvider provider) {
        LOG.info("Retrieving all indicators metadata from db");

        List<MetadataIndicatorsEntity> indicatorsMeatadataEntities = fetchIndicatorMetadataEntities(provider);

        List<IndicatorOverviewType> swaggerIndicatorsMetadata = indicatorsMapper.mapToSwaggerIndicators(indicatorsMeatadataEntities);
        suppressRestrictedReferenceValues(swaggerIndicatorsMetadata, indicatorsMeatadataEntities, provider);

        swaggerIndicatorsMetadata.sort(Comparator.comparing(IndicatorOverviewType::getIndicatorName));

        return swaggerIndicatorsMetadata;
    }

    public List<IndicatorOverviewType> filterIndicatorsMetadata(AuthInfoProvider provider, ResourceFilterType resourceFilterType) {
        List<MetadataIndicatorsEntity> indicatorsMeatadataEntities = fetchIndicatorMetadataEntities(provider);
        List<String> topicFilterList = gatherTopics(resourceFilterType.getTopicIds());

        List<MetadataIndicatorsEntity> idFilteredList = indicatorsMeatadataEntities.stream()
                .filter(i -> resourceFilterType.getIds().stream()
                        .anyMatch(r -> r.equals(i.getDatasetId()))).toList();

        List<MetadataIndicatorsEntity> topicFilteredList = indicatorsMeatadataEntities.stream()
                .filter(i -> topicFilterList.stream()
                        .anyMatch(r -> r.equals(i.getTopicReference()))).toList();

        List<MetadataIndicatorsEntity> filterResults = Stream.concat(idFilteredList.stream(), topicFilteredList.stream()).distinct().toList();

        List<IndicatorOverviewType> swaggerIndicatorsMetadata = indicatorsMapper.mapToSwaggerIndicators(filterResults);
        suppressRestrictedReferenceValues(swaggerIndicatorsMetadata, filterResults, provider);

        swaggerIndicatorsMetadata.sort(Comparator.comparing(IndicatorOverviewType::getIndicatorName));

        return swaggerIndicatorsMetadata;
    }

    private List<String> gatherTopics(List<String> georesourceIds) {
        List<String> result = new ArrayList<>();
        georesourceIds.forEach(t -> {
            TopicsEntity topic = topicsRepository.findByTopicId(t);
            result.add(t);
            result.addAll(topic.getSubTopics().stream().map(TopicsEntity::getTopicId).toList());
        });
        return result.stream().distinct().toList();
    }

    private List<MetadataIndicatorsEntity> fetchIndicatorMetadataEntities(AuthInfoProvider provider) {
        List<MetadataIndicatorsEntity> indicatorsMeatadataEntities;

        if (provider == null) {
            indicatorsMeatadataEntities = indicatorsMetadataRepo.findAll().stream()
                    .filter(entity -> Boolean.TRUE.equals(entity.isPublic()))
                    .collect(Collectors.toList());
        } else {
            indicatorsMeatadataEntities = indicatorsMetadataRepo.findAll().stream()
                    .filter(entity -> provider.checkPermissions(entity, PermissionLevelType.VIEWER))
                    .collect(Collectors.toList());

            // Iterate over the indicators and add the current user permissions. Iterator is used here in order to
            // safely remove an entity form the collection if no permissions have been found. Actually, this should
            // never happen, however, it is meant as an additional security check.
            Iterator<MetadataIndicatorsEntity> iter = indicatorsMeatadataEntities.iterator();
            while (iter.hasNext()) {
                MetadataIndicatorsEntity i = iter.next();
                try {
                    i.setUserPermissions(provider.getPermissions(i));
                } catch (NoSuchElementException ex) {
                    LOG.error("No permissions found for indicator '{}'. Entity will be removed" +
                            " from resulting list.", i.getDatasetId());
                    iter.remove();
                }
            }
        }
        return indicatorsMeatadataEntities;
    }

    public String getValidIndicatorFeatures(String indicatorId, String spatialUnitId, BigDecimal year,
                                            BigDecimal month, BigDecimal day, String simplifyGeometries) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        return getValidIndicatorFeatures(indicatorId, spatialUnitId, year, month, day, simplifyGeometries, null);
    
        }
    }

    public String getValidIndicatorFeatures(String indicatorId, String spatialUnitId, BigDecimal year,
                                            BigDecimal month, BigDecimal day, String simplifyGeometries, AuthInfoProvider provider) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving valid indicator features from Dataset with id '{}'for spatialUnit '{}' for date '{}-{}-{}'", indicatorId, spatialUnitId,
                year, month, day);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();

        if(privateResults.hasMarker(indicatorId,spatialUnitId)) {
            DataStore store=DatabaseHelperUtil.getPostGisDataStore();
            try{return privateResults.json(IndicatorDatabaseHandler.getValidIndicatorFeatures(indicatorViewTableName,store,year,month,day,simplifyGeometries,read.filter()));}
            finally{store.dispose();}
        }
        return IndicatorDatabaseHandler.getValidFeatures(indicatorViewTableName, year, month, day, simplifyGeometries, read.filter());
    
        }
    }

    public String getIndicatorFeatures(String indicatorId, String spatialUnitId, String simplifyGeometries) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        return getIndicatorFeatures(indicatorId, spatialUnitId, simplifyGeometries, null);
    
        }
    }

    public String getIndicatorFeatures(String indicatorId, String spatialUnitId, String simplifyGeometries, AuthInfoProvider provider) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving all indicator features from Dataset with id '{}'for spatialUnitId '{}' ", indicatorId, spatialUnitId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();

        if(privateResults.hasMarker(indicatorId,spatialUnitId)) {
            DataStore store=DatabaseHelperUtil.getPostGisDataStore();
            try{return privateResults.json(IndicatorDatabaseHandler.getIndicatorsFeatures(indicatorViewTableName,store,simplifyGeometries,read.filter()));}
            finally{store.dispose();}
        }
        return IndicatorDatabaseHandler.getIndicatorFeatures(indicatorViewTableName, simplifyGeometries, read.filter());
    
        }
    }

    public FeatureCollection getIndicatorFeatureCollection(String indicatorId, String spatialUnitId, String simplifyGeometries, DataStore dataStore) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving all public indicator features from Dataset with id '{}'for spatialUnitId '{}' as FeatureCollection", indicatorId, spatialUnitId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, null);
        String indicatorViewTableName = read.view();

        return privateResults.materialize(IndicatorDatabaseHandler.getIndicatorsFeatures(indicatorViewTableName, dataStore, simplifyGeometries, read.filter()), dataStore.getSchema(indicatorViewTableName));
    
        }
    }

    public FeatureCollection getIndicatorFeatureCollection(String indicatorId, String spatialUnitId, String simplifyGeometries, AuthInfoProvider provider, DataStore dataStore) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving all indicator features from Dataset with id '{}'for spatialUnitId '{}' as FeatureCollection", indicatorId, spatialUnitId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();

        return privateResults.materialize(IndicatorDatabaseHandler.getIndicatorsFeatures(indicatorViewTableName, dataStore, simplifyGeometries, read.filter()), dataStore.getSchema(indicatorViewTableName));
    
        }
    }

    public FeatureCollection getValidIndicatorFeatureCollection(String indicatorId, String spatialUnitId, BigDecimal year,
                                            BigDecimal month, BigDecimal day, String simplifyGeometries, DataStore datastore) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving valid public indicator features from Dataset with id '{}'for spatialUnit '{}' for date '{}-{}-{}'", indicatorId, spatialUnitId,
                year, month, day);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, null);
        String indicatorViewTableName = read.view();

        return privateResults.materialize(IndicatorDatabaseHandler.getValidIndicatorFeatures(indicatorViewTableName, datastore, year, month, day, simplifyGeometries, read.filter()), datastore.getSchema(indicatorViewTableName));
    
        }
    }

    public FeatureCollection getValidIndicatorFeatureCollection(String indicatorId, String spatialUnitId, BigDecimal year,
                                            BigDecimal month, BigDecimal day, String simplifyGeometries, DataStore datastore, AuthInfoProvider provider) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving valid indicator features from Dataset with id '{}'for spatialUnit '{}' for date '{}-{}-{}'", indicatorId, spatialUnitId,
                year, month, day);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();

        return privateResults.materialize(IndicatorDatabaseHandler.getValidIndicatorFeatures(indicatorViewTableName, datastore, year, month, day, simplifyGeometries, read.filter()), datastore.getSchema(indicatorViewTableName));
    
        }
    }

    private record IndicatorReadContext(String view, FeatureFilter filter) { }

    private IndicatorReadContext resolveIndicatorRead(String indicatorId, String spatialUnitId,
            AuthInfoProvider provider) throws ResourceNotFoundException {
        String view = getIndicatorViewTableName(indicatorId, spatialUnitId, provider);
        IndicatorSpatialUnitJoinEntity join = indicatorsSpatialUnitsRepo
                .findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
        privateResults.requireReadable(join,provider);
        privateResults.rememberHeaders(join);
        return new IndicatorReadContext(view, SpatialAccessFilter.ids(SpatialAccessFilter.indicator(
                join, provider, SpatialAccessFilter.snapshot(spatialAccessGrants))));
    }

    private void suppressRestrictedReferenceValues(IndicatorOverviewType output,
            MetadataIndicatorsEntity metadata, AuthInfoProvider provider) {
        try(var lease=privateResults.readLock()) {
            for(var join:indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(metadata.getDatasetId())) {
                if(privateResults.hasMarker(join.getIndicatorMetadataId(),join.getSpatialUnitId())) {
                    try {privateResults.requireReadable(join,provider);}
                    catch(Exception e){IndicatorsMapper.clearRegionalReferenceValues(output);return;}
                }
            }
        } catch(Exception e){IndicatorsMapper.clearRegionalReferenceValues(output);return;}
        // This check concerns non-public metadata; feature decisions always use each join.
        if (Boolean.TRUE.equals(metadata.isPublic())) return;
        var grants = SpatialAccessFilter.snapshot(spatialAccessGrants);
        boolean restricted = indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(metadata.getDatasetId()).stream()
                .anyMatch(join -> SpatialAccessFilter.indicator(join, provider, grants).resultType() == ResultType.TEILMENGE);
        if (restricted) IndicatorsMapper.clearRegionalReferenceValues(output);
    }

    private void suppressRestrictedReferenceValues(List<IndicatorOverviewType> outputs,
            List<MetadataIndicatorsEntity> metadata, AuthInfoProvider provider) {
        for (IndicatorOverviewType output : outputs) {
            metadata.stream().filter(entity -> entity.getDatasetId().equals(output.getIndicatorId())).findFirst()
                    .ifPresent(entity -> suppressRestrictedReferenceValues(output, entity, provider));
        }
    }

    private String getIndicatorViewTableName(String indicatorId, String spatialUnitId, AuthInfoProvider provider) throws ResourceNotFoundException {
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId)) {
                IndicatorSpatialUnitJoinEntity indicatorSpatialsUnitsEntity = fetchIndicatorSpatialUnitJoinEntity(provider, indicatorId, spatialUnitId);

                return indicatorSpatialsUnitsEntity.getIndicatorViewTableName();

            } else {
                LOG.error(
                        "No indicator dataset for the given indicatorId '{}' and spatialUnitId '{}' was found in database.",
                        indicatorId, spatialUnitId);
                throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                        "Tried to get valid indicator features, but there is no table for the combination of indicatorId "
                                + indicatorId + " and spatialUnitId " + spatialUnitId);
            }

        } else {
            LOG.error(
                    "No indicator dataset with datasetId '{}' was found in database.", indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to get indicator features, but no dataset exists with datasetId " + indicatorId);
        }

    }



    public boolean deleteIndicatorDatasetById(String indicatorId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,null);
		LOG.info("Trying to delete indicator dataset with datasetId '{}'", indicatorId);
		boolean success = true;
		if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {

            ReferenceManager.removeReferences(indicatorId);

			try {
				scriptManager.deleteScriptsByIndicatorsId(indicatorId);
			} catch (Exception e) {
				LOG.error("Error while deleting scripts for indicator with id {}", indicatorId);
				LOG.trace("Error was: {}", e.getMessage());
			}

            List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnits = indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(indicatorId);

			/*
			 * delete featureTables and views for each spatial unit
			 */
			for (IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity : indicatorSpatialUnits) {
				String indicatorViewTableName = indicatorSpatialUnitJoinEntity.getIndicatorViewTableName();
				// delete any linked roles first
				try {
					indicatorSpatialUnitJoinEntity = removeAnyLinkedRoles_indicatorSpatialUnit(indicatorSpatialUnitJoinEntity);
				} catch (Exception e) {
					LOG.error("Error while deleting roles for indicator spatial unit", e);
				}

				try {
//					IndicatorDatabaseHandler.deleteIndicatorFeatureView(featureViewTableName);
					
					IndicatorDatabaseHandler.deleteIndicatorValueTable(indicatorSpatialUnitJoinEntity.getIndicatorViewTableName());
				} catch (Exception e) {
					LOG.error("Error while deleting spatialUnitLayers for indicator with id {}", indicatorId, e);
				}

				try {
					// handle OGC web service
					ogcServiceManager.unpublishDbLayer(indicatorViewTableName, ResourceTypeEnum.INDICATOR);
				} catch (Exception e) {
					LOG.error("Error while unpublishing spatialUnitLayers in OGSService for indicator with id {}", indicatorId, e);
				}
			}

			try {
				/*
				 * delete entries from indicatorsMetadataRepo
				 */
				indicatorsSpatialUnitsRepo.deleteByIndicatorMetadataId(indicatorId);
			} catch (Exception e) {
				LOG.error("Error while deleting entries from indicatorSpatialUnitsRepo for indicator with id {}", indicatorId, e);
				success = false;
			}

			// delete any linked roles first
			try {
				removeAnyLinkedRoles_indicator(indicatorsMetadataRepo.findByDatasetId(indicatorId));
			} catch (Exception e) {
				LOG.error("Error while deleting roles for indicator spatial unit", e);
			}

            // remove user favorites
            try {
               MetadataIndicatorsEntity indicatorMetadata = indicatorsMetadataRepo.findByDatasetId(indicatorId);
               indicatorMetadata.getUserFavorites().forEach(u -> u.removeIndicatorFavourite(indicatorMetadata));
               indicatorsMetadataRepo.saveAndFlush(indicatorMetadata);
            } catch (Exception e) {
                LOG.error("Error while deleting user favorites for indicator", e);
            }

			try {
				/*
				 * delete metadata entry
				 */
				indicatorsMetadataRepo.deleteByDatasetId(indicatorId);
			} catch (Exception e) {
				LOG.error("Error while deleting metadata entry for indicator with id {}", indicatorId, e);
				success = false;
			}

			return success;
		} else {
			LOG.error(
					"No indicator dataset with datasetName '{}' was found in database. Delete request has no effect.",
					indicatorId);
			throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
					"Tried to delete indicator dataset, but no dataset exists with datasetId " + indicatorId);
		}
	
        }
    }

    private void removeAnyLinkedRoles_indicator(MetadataIndicatorsEntity indicatorEntity) {
        indicatorEntity.setPermissions(new ArrayList<>());

        indicatorsMetadataRepo.saveAndFlush(indicatorEntity);

    }

    private IndicatorSpatialUnitJoinEntity removeAnyLinkedRoles_indicatorSpatialUnit(
            IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity) {

        indicatorSpatialUnitJoinEntity.setPermissions(new ArrayList<>());

        indicatorsSpatialUnitsRepo.saveAndFlush(indicatorSpatialUnitJoinEntity);

        return indicatorSpatialUnitJoinEntity;
    }

	public boolean deleteIndicatorDatasetByIdAndSpatialUnitId(String indicatorId, String spatialUnitId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,spatialUnitId);
		LOG.info("Trying to delete indicator dataset with datasetId '{}' and spatialUnitId '{}'", indicatorId, spatialUnitId);
		if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
			boolean success = true;
			IndicatorSpatialUnitJoinEntity indicatorForSpatialUnit = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
			String indicatorViewTableName = indicatorForSpatialUnit.getIndicatorViewTableName();

			// delete any linked roles first
			try {
				indicatorForSpatialUnit = removeAnyLinkedRoles_indicatorSpatialUnit(indicatorForSpatialUnit);
			} catch (Exception e) {
				LOG.error("Error while deleting roles for indicator spatial unit", e);
			}

            try {
				/*
				 * delete featureTable and views for each spatial unit
				 */

                IndicatorDatabaseHandler.deleteIndicatorValueTable(indicatorForSpatialUnit.getIndicatorViewTableName());

			} catch (Exception e) {
				LOG.error("Error while deleting spatialUnitLayer for indicator with id {}", indicatorId, e);
			}

			try {
				// handle OGC web service
				ogcServiceManager.unpublishDbLayer(indicatorViewTableName, ResourceTypeEnum.INDICATOR);
			} catch (Exception e) {
				LOG.error("Error while unpublishing spatialUnitLayer as OGC service for indicator with id {}", indicatorId, e);
			}

			try {
				/*
				 * delete entry from indicatorsMetadataRepo
				 */
				indicatorsSpatialUnitsRepo.deleteByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
			} catch (Exception e) {
				LOG.error("Error while deleting entry from indicatorSpatialUnitsRepo for indicator with id {} and spatialUnit with id {}" , indicatorId, spatialUnitId, e);
				success = false;
			}

			return success;
		} else {
			LOG.error(
					"No indicator dataset with datasetId '{}' was found in database. Delete indicator request has no effect.",
					indicatorId);
			throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
					"Tried to delete indicator dataset, but no dataset exists with datasetId " + indicatorId);
		}
	
        }
    }

    public boolean deleteIndicatorLayersForSpatialUnitId(String spatialUnitId) {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectSpatialMutation(spatialUnitId);
		LOG.info("Trying to delete all indicator layers associated with the spatialUnitId '{}'", spatialUnitId);
		if (indicatorsSpatialUnitsRepo.existsBySpatialUnitId(spatialUnitId)) {
			List<IndicatorSpatialUnitJoinEntity> indicatorDatasetsForSpatialUnit = indicatorsSpatialUnitsRepo.findBySpatialUnitId(spatialUnitId);
			int numberOfIndicatorLayersToDelete = indicatorDatasetsForSpatialUnit.size();

			List<String> indicatorNames = new ArrayList<>();

            /*
             * delete featureTables and views for each indicator dataset
             */
            for (IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity : indicatorDatasetsForSpatialUnit) {
                String indicatorViewTableName = indicatorSpatialUnitJoinEntity.getIndicatorViewTableName();
//				IndicatorDatabaseHandler.deleteIndicatorFeatureView(featureViewTableName);

				// delete any linked roles first
				try {
					indicatorSpatialUnitJoinEntity = removeAnyLinkedRoles_indicatorSpatialUnit(indicatorSpatialUnitJoinEntity);
				} catch (Exception e) {
					LOG.error("Error while deleting roles for indicator spatial unit", e);
				}

                try {
					/*
					 * delete featureTable and views for each spatial unit
					 */

					IndicatorDatabaseHandler.deleteIndicatorValueTable(indicatorSpatialUnitJoinEntity.getIndicatorViewTableName());
				} catch (Exception e) {
					LOG.error("Error while deleting spatialUnitLayer for indicator with id {}", indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(), e);
				}

				try {
					// handle OGC web service
					ogcServiceManager.unpublishDbLayer(indicatorViewTableName, ResourceTypeEnum.INDICATOR);
				} catch (Exception e) {
					LOG.error("Error while unpublishing spatialUnitLayer as OGC service for indicator with id {}", indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(), e);
				}

                try {
                    /*
                     * delete entry from indicatorsMetadataRepo
                     */
                    indicatorsSpatialUnitsRepo.deleteByIndicatorMetadataIdAndSpatialUnitId(indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(), spatialUnitId);

				} catch (Exception e) {
					LOG.error("Error while deleting entry from indicatorSpatialUnitsRepo for indicator with id {} and spatialUnit with id {}",
                            indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(), spatialUnitId, e);
				}

				indicatorNames.add(indicatorSpatialUnitJoinEntity.getIndicatorName());
			}

			LOG.info("Deleted indicator layers associated to spatialUnitId '{}' for a total number of {} indicator datasets", spatialUnitId, numberOfIndicatorLayersToDelete);
			LOG.info("The names of the affected indicators are: {}", indicatorNames);

			return true;
		} else {
			LOG.error(
					"No indicator dataset associated to a spatial unit with id '{}' was found in database. Delete indicator layers request has no effect.",
					spatialUnitId);
            return false;
        }

    
        }
    }

    public boolean deleteIndicatorDatasetByIdAndDate(String indicatorId, String spatialUnitId, BigDecimal year, BigDecimal month,
			BigDecimal day) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,spatialUnitId);
		LOG.info("Trying to delete indicator dataset with datasetId '{}' and spatialUnitId '{}' and date '{}-{}-{}'", indicatorId, spatialUnitId, year, month, day);
		if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
			MetadataIndicatorsEntity indicatorMetadataEntry = indicatorsMetadataRepo.findByDatasetId(indicatorId);
			IndicatorSpatialUnitJoinEntity indicatorForSpatialUnit = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);

            boolean success = true;
            /*
             * delete featureTable and views for each spatial unit
             */
            String indicatorViewTableName = indicatorForSpatialUnit.getIndicatorViewTableName();
//			IndicatorDatabaseHandler.deleteIndicatorFeatureView(featureViewTableName);


            try {
                /*
                 * delete timestamp for indicator and spatial unit
                 */
                IndicatorDatabaseHandler.deleteIndicatorTimeStamp(indicatorForSpatialUnit.getIndicatorViewTableName(), year, month, day);

			} catch (Exception e) {
				LOG.error("Error while deleting timestamp in value table for indicator with id {}", indicatorId, e);
			}

			try {
				indicatorMetadataEntry = deleteTimestampInMetadataEntry(year, month, day, indicatorMetadataEntry);
				indicatorsMetadataRepo.saveAndFlush(indicatorMetadataEntry);
			} catch (Exception e) {
				LOG.error("Error while deleting timestamp in metadata entry for indicator with id {}", indicatorId, e);
				success = false;
			}

            indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(indicatorForSpatialUnit));

            /*
             * republish indicator layer as OGC service
             */
            String spatialUnitName = indicatorForSpatialUnit.getSpatialUnitName();

            String datasetTitle = createTitleForWebService(spatialUnitName, indicatorMetadataEntry.getDatasetName());

            String styleName;

            try {
                DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
                styleName = publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);

				// handle OGC web service
				ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);
			} catch (Exception e) {
				LOG.error("Error while publishing as OGC service.", e);
			}
			return success;
		} else {
			LOG.error(
					"No indicator dataset with datasetId '{}' was found in database. Delete request has no effect.",
					indicatorId);
			throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
					"Tried to delete indicator dataset, but no dataset exists with datasetId " + indicatorId);
		}
	
        }
    }

    public IndicatorOverviewType addIndicator(IndicatorPOSTInputType indicatorData) throws Exception {
        String spatialUnitName = null;
        String indicatorViewTableName = null;
        boolean publishedAsService = false;
        MetadataIndicatorsEntity indicatorMetadataEntity;
        String metadataId = null;
        try {
            /*
             * addIndicator can be called multiple times, i.e. for each spatialUnitName!
             * (there is only 1 metadata entry for the indicator, but for each spatial unit there is one indicator value table
             * and one feature view. Thus add will be called for each combination of indicator and spatial unit)
             */
            String indicatorName = indicatorData.getDatasetName();
            CreationTypeEnum creationType = indicatorData.getCreationType();
            String characteristicValue = indicatorData.getCharacteristicValue();
            IndicatorTypeEnum indicatorType = indicatorData.getIndicatorType();
            LOG.info("Trying to persist indicator with name '{}', characteristicValue '{}', indicatorType '{}', creationType '{}' and associated spatialUnitName '{}'", indicatorName, characteristicValue, indicatorType, creationType.toString(), spatialUnitName);

            /*
             * analyze input type
             *
             * store metadata entry for indicator
             *
             * create db table and view for actual values and features
             *
             * return metadata id
             */

            if (indicatorsMetadataRepo.existsByDatasetNameAndCharacteristicValueAndIndicatorType(indicatorName, characteristicValue, indicatorType)) {
                MetadataIndicatorsEntity existingIndicator = indicatorsMetadataRepo.findByDatasetName(indicatorName);
                LOG.error(
                        "The indicator metadataset with datasetName '{}', characteristicValue '{}' and indicatorType '{}' already exists. Thus aborting add indicator request.",
                        indicatorName, characteristicValue, indicatorType);

                String errMsg = messageResolver.getMessage(MSG_INDICATOR_EXISTS_ERROR);
                throw new Exception(String.format(errMsg, indicatorName, existingIndicator.getOwner().getMandant().getName()));
            }

            indicatorMetadataEntity = createMetadata(indicatorData);

            metadataId = indicatorMetadataEntity.getDatasetId();
            ReferenceManager.createReferences(indicatorData.getRefrencesToGeoresources(),
                    indicatorData.getRefrencesToOtherIndicators(), metadataId);

            /*
             * only if creationType == INSERTION then create table and view
             */

//            if (creationType.equals(CreationTypeEnum.INSERTION)) {
//
//                logger.info("As creationType is set to '{}', a featureTable and featureView will be created from indicator values. Also OGC publishing will be done.", creationType.toString());
//                String indicatorValueTableName = createIndicatorValueTable(indicatorData.getIndicatorValues(), metadataId);
//                indicatorViewTableName = createOrReplaceIndicatorView_fromValueTableName(indicatorValueTableName, spatialUnitName, metadataId);
////				deleteIndicatorValueTable(indicatorTempTableName);
//
//                // handle OGC web service
//                String styleName = publishDefaultStyleForWebServices(indicatorData.getDefaultClassificationMapping(), createTitleForWebService(spatialUnitName, indicatorName), indicatorViewTableName);
//                publishedAsService = ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, createTitleForWebService(spatialUnitName, indicatorName), styleName, ResourceTypeEnum.INDICATOR);
//
//                persistNamesOfIndicatorTablesAndServicesInJoinTable(metadataId, indicatorName, spatialUnitName, indicatorViewTableName, styleName, indicatorData.getPermissions());
//
//            } else {
//                logger.info("As creationType is set to '{}', Only the metadata entry was created. No featureTable and view have been created..", creationType.toString());
//            }
        } catch (Exception e) {
            /*
             * remove partially created resources and throw error
             */
            LOG.error("Error while creating indicator. Error message: ", e);
            LOG.info("Deleting partially created resources while trying to creator indicator.");

            try {
                LOG.info("Delete metadata entry if exists for id '{}'", metadataId);
                if (metadataId != null) {
                    if (indicatorsMetadataRepo.existsByDatasetId(metadataId))
                        indicatorsMetadataRepo.deleteByDatasetId(metadataId);
                }

                clearPartialResources(indicatorViewTableName, publishedAsService, metadataId, spatialUnitName);

                LOG.info("Delete references to other indicators and georesources if exists for metadataId '{}'", metadataId);
                ReferenceManager.removeReferences(metadataId);

            } catch (Exception e2) {
                LOG.error("Error while deleting partially created georesource. Error message: ", e);
                throw e;
            }
            throw e;
        }

        List<IndicatorReferenceType> indicatorReferences = ReferenceManager.getIndicatorReferences(metadataId);
        List<GeoresourceReferenceType> georesourcesReferences = ReferenceManager.getGeoresourcesReferences(metadataId);

        List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnits = indicatorsSpatialUnitsRepo.findByIndicatorMetadataId(metadataId);

        return indicatorsMapper
                .mapToSwaggerIndicator(indicatorsMetadataRepo.findByDatasetId(metadataId), indicatorReferences, georesourcesReferences, indicatorSpatialUnits);

    }

//	private void handleInitialIndicatorPersistanceAndPublishing(List<IndicatorPOSTInputTypeIndicatorValues> indicatorValues, String indicatorName,
//			String spatialUnitName, String metadataId) throws CQLException, IOException, SQLException, Exception {
//		String indicatorValueTableName = createIndicatorValueTable(indicatorValues, metadataId);
//		String indicatorFeatureViewName = createOrReplaceIndicatorFeatureView(indicatorValueTableName, spatialUnitName, metadataId);
//
//		// handle OGC web service
//		ogcServiceManager.publishDbLayerAsOgcService(indicatorFeatureViewName, ResourceTypeEnum.INDICATOR);
//
//		persistNamesOfIndicatorTablesAndServicesInJoinTable(metadataId, indicatorName, spatialUnitName, indicatorValueTableName, indicatorFeatureViewName);
//
//	}
//
//	private void updateJoinTableWithOgcServiceUrls(String metadataId, String indicatorViewName, String indicatorValueTableName) {
////		MetadataIndicatorsEntity metadata = indicatorsMetadataRepo.findByDatasetId(metadataId);
////
////		metadata.setWmsUrl(ogcServiceManager.getWmsUrl(indicatorViewName));
////		metadata.setWfsUrl(ogcServiceManager.getWfsUrl(indicatorViewName));
////
////		indicatorsMetadataRepo.saveAndFlush(metadata);
//
////		indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(metadataId, spatialUnitId)
//	}

    private MetadataIndicatorsEntity addNewTimestampsToMetadataEntry(List<IndicatorPOSTInputTypeIndicatorValues> indicatorValues,
                                                                     MetadataIndicatorsEntity indicatorMetadataEntity) throws Exception {

        List<String> timestamps = new ArrayList<>();

        if (indicatorValues != null && !indicatorValues.isEmpty()) {
            List<IndicatorPOSTInputTypeValueMapping> exampleValueMapping = indicatorValues.get(0).getValueMapping();

            for (IndicatorPOSTInputTypeValueMapping indicatorPOSTInputTypeValueMapping : exampleValueMapping) {
                LocalDate timestamp_localDate = indicatorPOSTInputTypeValueMapping.getTimestamp();
                if (timestamp_localDate == null) {
                    String errMsg = messageResolver.getMessage(MSG_INVALID_TIMESTAMP_ERROR);
                    throw new ApiException(400, errMsg);
                }
                Date timestamp_date = DateTimeUtil.fromLocalDate(timestamp_localDate);

                String timestamp_propertyName = IndicatorDatabaseHandler.createDateStringForDbProperty(timestamp_date);
                // replace Date prefix!!!!!! we only require the date itself here
                timestamp_propertyName = timestamp_propertyName.replace(IndicatorDatabaseHandler.DATE_PREFIX, "");
                timestamps.add(timestamp_propertyName);
            }

            indicatorMetadataEntity.addTimestampsIfNotExist(timestamps);
        }

        return indicatorMetadataEntity;
    }

    private MetadataIndicatorsEntity deleteTimestampInMetadataEntry(BigDecimal year, BigDecimal month, BigDecimal day,
                                                                    MetadataIndicatorsEntity indicatorMetadataEntry) throws Exception {
        Date date = new GregorianCalendar(year.intValue(), month.intValue() - 1, day.intValue()).getTime();
        LOG.info("parsing date from submitted date components. Submitted components were 'year: {}, month: {}, day: {}'. As Java time treats month 0-based, the following date will be used: 'year-month(-1)-day {}-{}-{}'", year, month, day, year, month.intValue() - 1, day);
        String datePropertyName = IndicatorDatabaseHandler.createDateStringForDbProperty(date);
        datePropertyName = datePropertyName.replace(IndicatorDatabaseHandler.DATE_PREFIX, "");

        indicatorMetadataEntry.removeTimestampIfExists(datePropertyName);

        return indicatorMetadataEntry;
    }

    private void deleteIndicatorValueTable(String indicatorTempTableName) throws IOException, SQLException {
        LOG.info("Deleting indicator table with name {}.", indicatorTempTableName);

        IndicatorDatabaseHandler.deleteIndicatorValueTable(indicatorTempTableName);

        LOG.info("Completed deletion.");

    }

    private String createOrReplaceIndicatorView_fromValueTableName(String indicatorValueableName, String spatialUnitName,
                                                                   String metadataId) throws IOException, SQLException {
        /*
         * create view joining indicator values and spatial unit features
         */
        LOG.info("Trying to create unique table joining indicator values and spatial unit features from table name.");

        String dbViewName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromValueTableName(indicatorValueableName,
                spatialUnitName, resolveMandantIdForIndicator(metadataId));

        LOG.info("Completed creation of indicator feature table corresponding to datasetId {} from table name. Table name is {}.",
                metadataId, dbViewName);

        return dbViewName;
    }

    private String createOrReplaceIndicatorView_fromViewName(String indicatorViewTableName, String spatialUnitName,
                                                             String metadataId) throws IOException, SQLException {
        /*
         * create view joining indicator values and spatial unit features
         */
        LOG.info("Trying to create unique table joining indicator values and spatial unit features from view name.");

        String dbViewName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName,
                spatialUnitName, resolveMandantIdForIndicator(metadataId));

        LOG.info("Completed creation of indicator feature table corresponding to datasetId {} from view name. Table name is {}.",
                metadataId, dbViewName);

        return dbViewName;
    }

    private String createIndicatorValueTable(List<IndicatorPOSTInputTypeIndicatorValues> indicatorValues,
                                             String metadataId,
                                             IndicatorValueTypeEnum valueType
    ) throws IOException, ApiException {
        /*
         * write indicator values to a new unique db table
         */
        LOG.info("Trying to create unique table for indicator values.");

        String dbTableName = IndicatorDatabaseHandler.createIndicatorValueTable(indicatorValues, valueType);

        LOG.info("Completed creation of indicator values table corresponding to datasetId {}. Table name is {}.",
                metadataId, dbTableName);

        return dbTableName;
    }

    private void persistNamesOfIndicatorTablesAndServicesInJoinTable(String indicatorMetadataId, String indicatorName,
                                                                     String spatialUnitName, String indicatorViewTableName,
                                                                     String styleName, List<String> permissions, String ownerId,
                                                                     boolean istPublic) throws ResourceNotFoundException {
        LOG.info(
                "Create or modify entry in indicator spatial units join table for indicatorId '{}', and spatialUnitName '{}'. Set indicatorValueTable with name '{}'.",
                indicatorMetadataId, spatialUnitName, indicatorViewTableName);

        OrganizationalUnitEntity owner = orgaManager.getOrganizationalUnitEntity(ownerId);
        IndicatorSpatialUnitJoinEntity existing = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitName(indicatorMetadataId, spatialUnitName);
        MetadataSpatialUnitsEntity spatialUnit = existing != null ? getBoundSpatialUnit(existing)
                : DatabaseHelperUtil.getSpatialUnitMetadataEntityByName(spatialUnitName, resolveMandantId(owner));
        persistNamesOfIndicatorTablesAndServicesInJoinTable(indicatorMetadataId, indicatorName, spatialUnitName,
                indicatorViewTableName, styleName, permissions, ownerId, istPublic, spatialUnit);
    }

    private void persistNamesOfIndicatorTablesAndServicesInJoinTable(String indicatorMetadataId, String indicatorName,
            String spatialUnitName, String indicatorViewTableName, String styleName, List<String> permissions,
            String ownerId, boolean istPublic, MetadataSpatialUnitsEntity spatialUnitMetadataEntity) throws ResourceNotFoundException {
        OrganizationalUnitEntity owner = orgaManager.getOrganizationalUnitEntity(ownerId);
        String spatialUnitId = spatialUnitMetadataEntity.getDatasetId();

        IndicatorSpatialUnitJoinEntity entity = new IndicatorSpatialUnitJoinEntity();

        /*
         * if an entity already exists for this combination of indicator and spatial until then only modify those values
         */
        if (indicatorsSpatialUnitsRepo.existsByIndicatorMetadataIdAndSpatialUnitId(indicatorMetadataId, spatialUnitId))
            entity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorMetadataId, spatialUnitId);

        entity.setIndicatorMetadataId(indicatorMetadataId);
        entity.setIndicatorName(indicatorName);
        entity.setIndicatorValueTableName(indicatorViewTableName);
        entity.setSpatialUnitId(spatialUnitId);
        entity.setSpatialUnitName(spatialUnitName);
        entity.setWmsUrl(privateResults.hasMarker(indicatorMetadataId,spatialUnitId) ? null : ogcServiceManager.getWmsUrl(indicatorViewTableName));
        entity.setWfsUrl(privateResults.hasMarker(indicatorMetadataId,spatialUnitId) ? null : ogcServiceManager.getWfsUrl(indicatorViewTableName));
        entity.setDefaultStyleName(styleName);

        entity.setPermissions(permissionManager.retrievePermissions(permissions));
        entity.setOwner(owner);
        entity.setPublic(istPublic);

        indicatorsSpatialUnitsRepo.saveAndFlush(entity);

        LOG.info("Creation or modification of join entry successful.");

    }

    /**
     * Resolves the id of the mandant an owning organizational unit belongs to: the owner's mandant if set, otherwise
     * the owner itself when it is a mandant, otherwise {@code null}.
     */
    private String resolveMandantId(OrganizationalUnitEntity owner) {
        if (owner == null) {
            return null;
        }
        OrganizationalUnitEntity mandant = owner.getMandant() != null
                ? owner.getMandant()
                : (owner.isMandant() ? owner : null);
        return mandant != null ? mandant.getOrganizationalUnitId() : null;
    }

    /**
     * Resolves the mandant id of an indicator from its owner. Used to scope name-based spatial unit lookups, since
     * spatial unit names are unique only within a mandant.
     */
    private String resolveMandantIdForIndicator(String indicatorMetadataId) {
        MetadataIndicatorsEntity indicator = indicatorsMetadataRepo.findByDatasetId(indicatorMetadataId);
        return indicator != null ? resolveMandantId(indicator.getOwner()) : null;
    }

    private MetadataIndicatorsEntity createMetadata(IndicatorPOSTInputType indicatorData) throws Exception {
        /*
         * create instance of MetadataIndicatorEntity
         *
         * persist in db
         */
        LOG.info("Trying to add indicator metadata entry.");

        MetadataIndicatorsEntity entity = new MetadataIndicatorsEntity();

        CommonMetadataType genericMetadata = indicatorData.getMetadata();
        entity.setContact(genericMetadata.getContact());
        entity.setDatasetName(indicatorData.getDatasetName());
        entity.setDataSource(genericMetadata.getDatasource());
        entity.setDescription(genericMetadata.getDescription());
        entity.setDataBasis(genericMetadata.getDatabasis());
        entity.setNote(genericMetadata.getNote());
        entity.setLiterature(genericMetadata.getLiterature());
        Date lastUpdate;
        if (genericMetadata.getLastUpdate() == null) {
            lastUpdate = DateTimeUtil.fromLocalDate(genericMetadata.getLastUpdate());
        } else {
            lastUpdate = java.util.Calendar.getInstance().getTime();
        }
        entity.setLastUpdate(lastUpdate);
        entity.setUpdateIntervall(genericMetadata.getUpdateInterval());

        if (indicatorData.getDisplayOrder() != null) {
            entity.setDisplayOrder(indicatorData.getDisplayOrder().intValue());
        }
        entity.setReferenceDateNote(indicatorData.getReferenceDateNote());

        /*
         * add topic to referenced topics, but only if topic is not yet included!
         */
        entity.setTopicReference(indicatorData.getTopicReference());
        entity.setProcessDescription(indicatorData.getProcessDescription());
        entity.setUnit(indicatorData.getUnit());
        entity.setCreationType(indicatorData.getCreationType());
        entity.setIndicatorType(indicatorData.getIndicatorType());
        entity.setCharacteristicValue(indicatorData.getCharacteristicValue());
        entity.setLowestSpatialUnitForComputation(indicatorData.getLowestSpatialUnitForComputation());

        setClassificationMapping(entity, indicatorData.getDefaultClassificationMapping());

        entity.setAbbreviation(indicatorData.getAbbreviation());
        entity.setHeadlineIndicator(indicatorData.getIsHeadlineIndicator());
        entity.setInterpretation(indicatorData.getInterpretation());
        entity.setTags(new HashSet<>(indicatorData.getTags()));
        entity.setPrecision(indicatorData.getPrecision());


        /*
         * the remaining properties cannot be set initially!
         */
        entity.setDbTableName(null);
        entity.setWfsUrl(null);
        entity.setWmsUrl(null);

        entity.setPermissions(permissionManager.retrievePermissions(indicatorData.getPermissions()));
        entity.setOwner(orgaManager.getOrganizationalUnitEntity(indicatorData.getOwnerId()));
        entity.setPublic(indicatorData.getIsPublic());

        entity.setRegionalReferenceValues(new ArrayList<>());

        /*
         * process availableTimestamps property for indicator metadata entity
         */
//        entity = addNewTimestampsToMetadataEntry(indicatorData.getIndicatorValues(), entity);

        // persist in db
        indicatorsMetadataRepo.saveAndFlush(entity);
        LOG.info("Completed to add indicator metadata entry for indicator dataset with id {}.",
                entity.getDatasetId());

        return entity;
    }

    public void setClassificationMapping(MetadataIndicatorsEntity entity, AbstractClassificationMappingType classificationMapping) throws ApiException {
        if (classificationMapping == null) {
            entity.setDefaultClassificationMappingItems(new ArrayList<>());
            entity.setQualitativeClassificationMappingItems(new ArrayList<>());
            return;
        }

        if (classificationMapping instanceof DefaultClassificationMappingType defaultClassification) {
            setClassificationMapping(entity, defaultClassification);
        } else if (classificationMapping instanceof  QualitativeClassificationMappingType qualitativeClassification) {
            setClassificationMapping(entity, qualitativeClassification);
        }
        else {
            throw new UnsupportedOperationException(String.format("Updating classification of type '%s' not supported.",
                    classificationMapping.getClass().getSimpleName()));
        }
    }

    public void setClassificationMapping(MetadataIndicatorsEntity entity, DefaultClassificationMappingType classificationMapping) throws ApiException {
        // If there is a change from qualitative to default classification, remove qualitative classification items first
        if (entity.getQualitativeClassificationMappingItems() != null) {
            entity.getQualitativeClassificationMappingItems().clear();
        }
        entity.setClassificationType(ClassificationTypeEnum.QUANTITATIVE);

        BigDecimal numClasses = classificationMapping.getNumClasses();
        if (numClasses == null) {
            numClasses = new BigDecimal(5);
        }

        checkClassificationMapping(classificationMapping, numClasses.intValue());

        List<DefaultClassificationMappingItemEntity> classificationItems = classificationMapping.getItems().stream().map(i -> {
            DefaultClassificationMappingItemEntity e = new DefaultClassificationMappingItemEntity();
            e.setBreaks(i.getBreaks());
            e.setSpatialUnitId(i.getSpatialUnitId());
            return e;
        }).toList();

        if (entity.getDefaultClassificationMappingItems() != null) {
            entity.getDefaultClassificationMappingItems().clear();
            entity.getDefaultClassificationMappingItems().addAll(classificationItems);
        }
        else {
            entity.setDefaultClassificationMappingItems(classificationItems);
        }

        entity.setColorBrewerSchemeName(classificationMapping.getColorBrewerSchemeName());

        for (DefaultClassificationMappingItemType item : classificationMapping.getItems()) {
            checkClassificationMapping(item, numClasses.intValue());
        }
        entity.setNumClasses(numClasses.intValue());
        entity.setClassificationMethod(classificationMapping.getClassificationMethod());
        entity.setLabels(classificationMapping.getLabels());
        entity.setIndividualColors(classificationMapping.getIndividualColors());
    }

    public void setClassificationMapping(MetadataIndicatorsEntity entity, QualitativeClassificationMappingType classificationMapping) throws ApiException {
        // If there is a change from default to qualitative classification, remove default classification items first
        if (entity.getDefaultClassificationMappingItems() != null) {
            entity.getDefaultClassificationMappingItems().clear();
        }
        entity.setClassificationType(ClassificationTypeEnum.QUALITATIVE);

        List<CategoricalMappingItemEntity> classificationItems = classificationMapping.getCategoricalData().stream()
                .map(d -> {
                    CategoricalMappingItemEntity item = new CategoricalMappingItemEntity();
                    item.setCategoricalValue(d.getCategoricalValue());
                    item.setColor(d.getColor());
                    item.setLabel(d.getLabel());
                    item.setIndicator(entity);
                    return item;
                })
                .toList();

        if (entity.getQualitativeClassificationMappingItems() != null) {
            entity.getQualitativeClassificationMappingItems().clear();
            entity.getQualitativeClassificationMappingItems().addAll(classificationItems);
        } else {
            entity.setQualitativeClassificationMappingItems(classificationItems);
            entity.setColorBrewerSchemeName(classificationMapping.getColorBrewerSchemeName());
        }

        BigDecimal numClasses = classificationMapping.getNumClasses();
        if (numClasses == null) {
            numClasses = new BigDecimal(5);
        }

        checkClassificationMapping(classificationMapping, numClasses.intValue());

        entity.setNumClasses(numClasses.intValue());
        entity.setClassificationMethod(null);

    }

    private void checkClassificationMapping(DefaultClassificationMappingType classificationMapping, int numClasses) throws ApiException {
        if (classificationMapping.getColorBrewerSchemeName().equals("INDIVIDUAL")) {
            if (classificationMapping.getIndividualColors() == null || numClasses != classificationMapping.getIndividualColors().size()) {
                String errMsg = messageResolver.getMessage(MSG_CLASSIFICATION_MAPPING_ERROR);
                throw new ApiException(400, String.format(errMsg, "individualColors"));
            }
        }
        if (classificationMapping.getLabels() != null && !classificationMapping.getLabels().isEmpty()) {
            if (classificationMapping.getLabels().size() != numClasses) {
                String errMsg = messageResolver.getMessage(MSG_CLASSIFICATION_MAPPING_ERROR);
                throw new ApiException(400, String.format(errMsg, "labels"));
            }
        }
    }

    private void checkClassificationMapping(DefaultClassificationMappingItemType item, int numClasses) throws ApiException {
        if (item.getBreaks().size() != (numClasses - 1)) {
            String errMsg = messageResolver.getMessage(MSG_CLASSIFICATION_MAPPING_ITEM_ERROR);
            throw new ApiException(400, String.format(errMsg, "breaks", item.getSpatialUnitId()));
        }
    }

    private void checkClassificationMapping(QualitativeClassificationMappingType classificationMapping, int numClasses) throws ApiException {
        if (classificationMapping.getCategoricalData().size() != numClasses) {
            String errMsg = messageResolver.getMessage(MSG_CLASSIFICATION_MAPPING_ERROR);
            throw new ApiException(400, String.format(errMsg, "categoricalData"));
        }
    }



    public List<IndicatorPropertiesWithoutGeomType> getIndicatorFeaturePropertiesWithoutGeometry(String indicatorId,
                                                                                                 String spatialUnitId) throws SQLException, IOException, ResourceNotFoundException {
        try(var privateResultLease=privateResults.readLock()) {
        return getIndicatorFeaturePropertiesWithoutGeometry(indicatorId, spatialUnitId, null);
    
        }
    }

    public List<IndicatorPropertiesWithoutGeomType> getIndicatorFeaturePropertiesWithoutGeometry(String indicatorId,
                                                                                                 String spatialUnitId,
                                                                                                 AuthInfoProvider provider) throws SQLException, IOException, ResourceNotFoundException {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving all indicator feature properties without geometries from dataset with id '{}'for spatialUnitId '{}' ", indicatorId, spatialUnitId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();
        return IndicatorDatabaseHandler.getIndicatorFeaturePropertiesWithoutGeometries(indicatorViewTableName, read.filter());
    
        }
    }

    public List<IndicatorPropertiesWithoutGeomType> getValidIndicatorFeaturePropertiesWithoutGeometry(
            String indicatorId, String spatialUnitId, BigDecimal year, BigDecimal month, BigDecimal day) throws ResourceNotFoundException, IOException, SQLException {
        try(var privateResultLease=privateResults.readLock()) {
        return getValidIndicatorFeaturePropertiesWithoutGeometry(indicatorId, spatialUnitId, year, month, day, null);
    
        }
    }

    public List<IndicatorPropertiesWithoutGeomType> getValidIndicatorFeaturePropertiesWithoutGeometry(
            String indicatorId, String spatialUnitId, BigDecimal year, BigDecimal month, BigDecimal day, AuthInfoProvider provider) throws ResourceNotFoundException, IOException, SQLException {
        try(var privateResultLease=privateResults.readLock()) {
        LOG.info("Retrieving valid indicator feature properties without geometries from dataset with id '{}'for spatialUnit '{}' for date '{}-{}-{}'", indicatorId, spatialUnitId,
                year, month, day);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();
        return IndicatorDatabaseHandler.getValidFeaturePropertiesWithoutGeometries(indicatorViewTableName, year, month, day, read.filter());
    
        }
    }

    public boolean deleteIndicatorReferencesByGeoresource(String georesourceId) {
        return ReferenceManager.removeReferencesByGeoresourceId(georesourceId);
    }

    private MetadataIndicatorsEntity fetchMetadataIndicatorsEntity(AuthInfoProvider provider, String indicatorsId) throws ResourceNotFoundException {
        MetadataIndicatorsEntity metadataEntity = indicatorsMetadataRepo.findByDatasetId(indicatorsId);
        if (provider == null) {
            if (metadataEntity == null || Boolean.FALSE.equals(metadataEntity.isPublic())) {
                throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource '%s' " +
                        "was not found.", indicatorsId));
            }
        } else {
            if (metadataEntity == null || !provider.checkPermissions(metadataEntity, PermissionLevelType.VIEWER)) {
                throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource '%s' " +
                        "was not found.", indicatorsId));
            }
            try {
                metadataEntity.setUserPermissions(provider.getPermissions(metadataEntity));
            } catch (NoSuchElementException ex) {
                LOG.error("No permissions found for indicator '{}'", metadataEntity.getDatasetId());
            }
        }
        return metadataEntity;
    }

    private IndicatorSpatialUnitJoinEntity fetchIndicatorSpatialUnitJoinEntity(AuthInfoProvider provider, String indicatorId, String spatialUnitId) throws ResourceNotFoundException {
        IndicatorSpatialUnitJoinEntity entity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
        if (provider == null) {
            if (entity == null || Boolean.FALSE.equals(entity.isPublic())) {
                throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource " +
                        "for indicator '%s' and spatial unit '%s' was not found.", indicatorId, spatialUnitId));
            }
        } else {
            if (entity == null || !provider.checkPermissions(entity, PermissionLevelType.VIEWER)) {
                throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource " +
                        "for indicator '%s' and spatial unit '%s' was not found.", indicatorId, spatialUnitId));
            }
            try {
                entity.setUserPermissions(provider.getPermissions(entity));
            } catch (NoSuchElementException ex) {
                LOG.error("No permissions found for indicator '{}' and spatial unit '{}'",
                        entity.getIndicatorMetadataId(), entity.getSpatialUnitId());
            }
        }
        return entity;
    }

    public List<PermissionLevelType> getIndicatorPermissionsByDatasetId(String indicatorId, AuthInfoProvider provider) throws Exception {
        LOG.info("Retrieving indicator permissions for datasetId '{}'", indicatorId);

        MetadataIndicatorsEntity indicatorMetadataEntity = indicatorsMetadataRepo.findByDatasetId(indicatorId);

        if (indicatorMetadataEntity == null || !provider.checkPermissions(indicatorMetadataEntity, PermissionLevelType.VIEWER)) {
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource '%s' was not found.", indicatorId));
        }

        return provider.getPermissions(indicatorMetadataEntity);
    }

    public List<PermissionLevelType> getIndicatorPermissionsBySpatialUnitIdAndId(String indicatorId, String spatialUnitId, AuthInfoProvider provider) throws Exception {
        LOG.info("Retrieving indicator permissions for indicator '{}' and spatial unit {}", indicatorId, spatialUnitId);

        IndicatorSpatialUnitJoinEntity entity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);

        if (entity == null || !provider.checkPermissions(entity, PermissionLevelType.VIEWER)) {
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(), String.format("The requested resource '%s' was not found.", indicatorId));
        }

        return provider.getPermissions(entity);
    }

    //TODO: should strict be the default mode?
    /*
    private boolean hasAllowedRoleStrict(AuthInfoProvider authInfoProvider, IndicatorSpatialUnitJoinEntity entity) {
        return (entity.getRoles() == null ||
                entity.getRoles().isEmpty() ||
                authInfoProvider.hasRealmAdminRole() ||
                entity.getRoles().stream()
                        .anyMatch(r -> authInfoProvider.hasRealmRole(r.getOrganizationalUnit()))) &&
                (entity.getMetadataIndicatorsEntity().getRoles() == null ||
                        entity.getMetadataIndicatorsEntity().getRoles().isEmpty() ||
                        entity.getMetadataIndicatorsEntity().getRoles().stream()
                                .anyMatch(r -> authInfoProvider.hasRealmRole(r.getOrganizationalUnit()))) &&
                (entity.getMetadataSpatialUnitsEntity().getRoles() == null ||
                        entity.getMetadataSpatialUnitsEntity().getRoles().isEmpty() ||
                        entity.getMetadataSpatialUnitsEntity().getRoles().stream()
                                .anyMatch(r -> authInfoProvider.hasRealmRole(r.getOrganizationalUnit())));
    }
    */

    public boolean updateIndicatorOrder(List<IndicatorPATCHDisplayOrderInputType> indicatorOrderArray) {
        for (IndicatorPATCHDisplayOrderInputType indicatorPATCHDisplayOrderInputType : indicatorOrderArray) {
            if (this.indicatorsMetadataRepo.existsByDatasetId(indicatorPATCHDisplayOrderInputType.getIndicatorId())) {
                MetadataIndicatorsEntity indicatorMetadataEntity = this.indicatorsMetadataRepo.findByDatasetId(indicatorPATCHDisplayOrderInputType.getIndicatorId());
                indicatorMetadataEntity.setDisplayOrder(indicatorPATCHDisplayOrderInputType.getDisplayOrder().intValue());

                this.indicatorsMetadataRepo.save(indicatorMetadataEntity);
            }
        }
        this.indicatorsMetadataRepo.flush();
        return true;
    }

    public void recreateAllViewsForSpatialUnitById(String spatialUnitId) {
        try(var privateResultLease=privateResults.writeLock()) {


        List<IndicatorSpatialUnitJoinEntity> affectedIndicatorEntries = indicatorsSpatialUnitsRepo.findBySpatialUnitId(spatialUnitId);

        for (IndicatorSpatialUnitJoinEntity affectedIndicatorEntry : affectedIndicatorEntries) {
            // Protected views are rebuilt strictly by the matching maintenance ticket,
            // after real spatial completion and the ordered Boundary callback.
            if(privateResults.hasMarker(affectedIndicatorEntry.getIndicatorMetadataId(),affectedIndicatorEntry.getSpatialUnitId()))continue;
            String indicatorViewTableName = affectedIndicatorEntry.getIndicatorViewTableName();

	        try {
				indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(affectedIndicatorEntry));
			} catch (IOException | SQLException e) {
				// TODO Auto-generated catch block
				throw new IllegalStateException("Error while recreating spatial indicator views", e);
			}
		}

    
        }
    }

    public void recreateAllViews() {
        try(var privateResultLease=privateResults.writeLock()) {

        List<IndicatorSpatialUnitJoinEntity> affectedIndicatorEntries = indicatorsSpatialUnitsRepo.findAll();

        for (IndicatorSpatialUnitJoinEntity affectedIndicatorEntry : affectedIndicatorEntries) {
            if(privateResults.hasMarker(affectedIndicatorEntry.getIndicatorMetadataId(),affectedIndicatorEntry.getSpatialUnitId()))continue;
            String indicatorViewTableName = affectedIndicatorEntry.getIndicatorViewTableName();

	        try {
				indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(affectedIndicatorEntry));
			} catch (IOException | SQLException e) {
				LOG.error("Error while recreating views", e);
			}
		}		        
		
	
        }
    }

    public List<IndicatorPropertiesWithoutGeomType> getSingleIndicatorFeatureRecords(String indicatorId,
                                                                                     String spatialUnitId, String featureId) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
        return getSingleIndicatorFeatureRecords(indicatorId,
                spatialUnitId, featureId, null);
    
        }
    }

	public List<IndicatorPropertiesWithoutGeomType> getSingleIndicatorFeatureRecord(String indicatorId,
			String spatialUnitId, String featureId, String featureRecordId) throws Exception{
        try(var privateResultLease=privateResults.readLock()) {
		// TODO Auto-generated method stub
		return getSingleIndicatorFeatureRecord(indicatorId, spatialUnitId, featureId, featureRecordId, null);
	
        }
    }
	
	public List<IndicatorPropertiesWithoutGeomType> getSingleIndicatorFeatureRecords(String indicatorId,
			String spatialUnitId, String featureId, AuthInfoProvider provider) throws Exception{
        try(var privateResultLease=privateResults.readLock()) {
		LOG.debug("Retrieving single indicator feature database records for dataset with id '{}' and spatialUnitId '{}' and featureId '{}'", indicatorId, spatialUnitId,
                featureId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();
        return IndicatorDatabaseHandler.getSingleIndicatorFeatureRecords(indicatorViewTableName, featureId, read.filter());
    
        }
    }

	public List<IndicatorPropertiesWithoutGeomType> getSingleIndicatorFeatureRecord(String indicatorId,
			String spatialUnitId, String featureId, String featureRecordId, AuthInfoProvider provider) throws Exception {
        try(var privateResultLease=privateResults.readLock()) {
		LOG.debug("Retrieving single indicator feature database record for dataset with id '{}' and spatialUnitId '{}' and featureId '{}' and recordId '{}'", indicatorId, spatialUnitId,
                featureId, featureRecordId);

        IndicatorReadContext read = resolveIndicatorRead(indicatorId, spatialUnitId, provider);
        String indicatorViewTableName = read.view();
        return IndicatorDatabaseHandler.getSingleIndicatorFeatureRecord(indicatorViewTableName, featureId, featureRecordId, read.filter());
    
        }
    }

	public boolean deleteSingleIndicatorFeatureRecordsByFeatureId(String indicatorId, String spatialUnitId,
			String featureId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,spatialUnitId);
		LOG.info("Trying to delete single indicator feature records for dataset with indicatorId '{}' and spatialUnitId '{}' and featureId '{}'", indicatorId, spatialUnitId, featureId);
		if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
			MetadataIndicatorsEntity indicatorMetadataEntry = indicatorsMetadataRepo.findByDatasetId(indicatorId);
			IndicatorSpatialUnitJoinEntity indicatorForSpatialUnit = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
		
			boolean success = true;
			/*
			 * delete featureTable and views for each spatial unit
			 */
			String indicatorViewTableName = indicatorForSpatialUnit.getIndicatorViewTableName();
//			IndicatorDatabaseHandler.deleteIndicatorFeatureView(featureViewTableName);


			try {
				/*
				 * delete timestamp for indicator and spatial unit
				 */
				IndicatorDatabaseHandler.deleteSingleFeatureRecordsForFeatureId(indicatorViewTableName, featureId);
				indicatorMetadataEntry.setLastUpdate(java.util.Calendar.getInstance().getTime());	
				indicatorsMetadataRepo.saveAndFlush(indicatorMetadataEntry);
				
			} catch (Exception e) {
				LOG.error("Error while deleting features in value table for indicator with id {}", indicatorId, e);
			}

			indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(indicatorForSpatialUnit));

			/*
			 * republish indicator layer as OGC service
			 */
			String spatialUnitName = indicatorForSpatialUnit.getSpatialUnitName();

			String datasetTitle = createTitleForWebService(spatialUnitName, indicatorMetadataEntry.getDatasetName());

			String styleName;

			try {
				DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
				styleName = publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);

				// handle OGC web service
				ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);
			} catch (Exception e) {
				LOG.error("Error while publishing as OGC service.", e);
			}
			return success;
		} else {
			LOG.error(
					"No indicator dataset with datasetId '{}' was found in database. Delete single indicator feature records request has no effect.",
					indicatorId);
			throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
					"Tried to delete indicator dataset, but no dataset exists with datasetId " + indicatorId);
		}
	
        }
    }

	public boolean deleteSingleIndicatorFeatureRecordByFeatureId(String indicatorId, String spatialUnitId,
			String featureId, String featureRecordId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,spatialUnitId);
		LOG.info("Trying to delete single indicator feature record for dataset with indicatorId '{}' and spatialUnitId '{}' and featureId '{}' and recordId '{}'", indicatorId, spatialUnitId, featureId, featureRecordId);
		if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
			MetadataIndicatorsEntity indicatorMetadataEntry = indicatorsMetadataRepo.findByDatasetId(indicatorId);
			IndicatorSpatialUnitJoinEntity indicatorForSpatialUnit = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
		
			boolean success = true;
			/*
			 * delete featureTable and views for each spatial unit
			 */
			String indicatorViewTableName = indicatorForSpatialUnit.getIndicatorViewTableName();
//			IndicatorDatabaseHandler.deleteIndicatorFeatureView(featureViewTableName);


			try {
				/*
				 * delete timestamp for indicator and spatial unit
				 */
				IndicatorDatabaseHandler.deleteSingleFeatureRecordForFeatureId(indicatorViewTableName, featureId, featureRecordId);
				indicatorMetadataEntry.setLastUpdate(java.util.Calendar.getInstance().getTime());	
				indicatorsMetadataRepo.saveAndFlush(indicatorMetadataEntry);
				
			} catch (Exception e) {
				LOG.error("Error while deleting features in value table for indicator with id {}", indicatorId, e);
			}

			indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(indicatorForSpatialUnit));

			/*
			 * republish indicator layer as OGC service
			 */
			String spatialUnitName = indicatorForSpatialUnit.getSpatialUnitName();

			String datasetTitle = createTitleForWebService(spatialUnitName, indicatorMetadataEntry.getDatasetName());

			String styleName;

			try {
				DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
				styleName = publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);

				// handle OGC web service
				ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);
			} catch (Exception e) {
				LOG.error("Error while publishing as OGC service.", e);
			}
			return success;
		} else {
			LOG.error(
					"No indicator dataset with datasetId '{}' was found in database. Delete single indicator request has no effect.",
					indicatorId);
			throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
					"Tried to delete indicator dataset, but no dataset exists with datasetId " + indicatorId);
		}
	
        }
    }

	public String updateFeatureRecordByRecordId(IndicatorPropertiesWithoutGeomType indicatorFeatureRecordData,
			String indicatorId, String spatialUnitId, String featureId, String featureRecordId) throws Exception {
        try(var privateResultLease=privateResults.writeLock()) {
        privateResults.rejectMutation(indicatorId,spatialUnitId);
		LOG.info("Trying to update indicator single feature record for indicatorId '{}' and spatialUnitId '{}' and featureId '{}' and recordId '{}'", indicatorId, spatialUnitId, featureId, featureRecordId);
        if (indicatorsMetadataRepo.existsByDatasetId(indicatorId)) {
            MetadataIndicatorsEntity indicatorMetadataEntry = indicatorsMetadataRepo.findByDatasetId(indicatorId);

            IndicatorSpatialUnitJoinEntity indicatorSpatialsUnitsEntity = indicatorsSpatialUnitsRepo.findByIndicatorMetadataIdAndSpatialUnitId(indicatorId, spatialUnitId);
            String indicatorViewTableName = indicatorSpatialsUnitsEntity.getIndicatorViewTableName();

            /*
             * call DB tool to update features
             */
            IndicatorDatabaseHandler.updateSpatialResourceFeatureRecordByRecordId(indicatorFeatureRecordData, indicatorViewTableName, featureId, featureRecordId);
            indicatorMetadataEntry.setLastUpdate(java.util.Calendar.getInstance().getTime());
            indicatorsMetadataRepo.saveAndFlush(indicatorMetadataEntry);

            indicatorViewTableName = IndicatorDatabaseHandler.createOrReplaceIndicatorView_fromViewTableName(indicatorViewTableName, getBoundSpatialUnit(indicatorSpatialsUnitsEntity));
			
			/*
			 * republish indicator layer as OGC service
			 */
			String spatialUnitName = indicatorSpatialsUnitsEntity.getSpatialUnitName();			
			
			String datasetTitle = createTitleForWebService(spatialUnitName, indicatorMetadataEntry.getDatasetName());
			
			String styleName;
			
			try {
				DefaultClassificationMappingType defaultClassificationMapping = IndicatorsMapper.extractDefaultClassificationMappingFromMetadata(indicatorMetadataEntry);
				styleName = publishDefaultStyleForWebServices(defaultClassificationMapping, datasetTitle, indicatorViewTableName);
				
				// handle OGC web service
				ogcServiceManager.publishDbLayerAsOgcService(indicatorViewTableName, datasetTitle, styleName, ResourceTypeEnum.INDICATOR);
			} catch (Exception e) {
				LOG.error("Error while publishing as OGC service. Error is: \n{}", e.getMessage());
			}	           

            return indicatorId;

        } else {
            LOG.error(
                    "No indicator dataset with datasetId '{}' was found in database. Update Feature Record request has no effect.",
                    indicatorId);
            throw new ResourceNotFoundException(HttpStatus.NOT_FOUND.value(),
                    "Tried to update indicator feature record, but no dataset exists with datasetId " + indicatorId);
        }
    
        }
    }
}
