package de.hsbo.kommonitor.datamanagement.api.impl.indicators;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.classification.CategoricalMappingItemEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.classification.DefaultClassificationMappingItemEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.LogicalOgcResource;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.PermissionEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataIndicatorsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.RegionalReferenceValueEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.GeoresourceReferenceEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.GeoresourceReferenceMapper;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.IndicatorReferenceEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.IndicatorReferenceMapper;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.ReferenceManager;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.topics.TopicsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.util.DateTimeUtil;

@Component
public class IndicatorsMapper {
    @Autowired private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;

    @Autowired private OGCWebServiceManager ogcServiceManager;

    /** Preserve the established response shape without mutating persisted reference values. */
    public static void clearRegionalReferenceValues(IndicatorOverviewType output) {
        output.setRegionalReferenceValues(new ArrayList<>());
    }


	@Autowired
	private IndicatorSpatialUnitsRepository indicatorSpatialUnitsRepo;

	@Autowired
	private IndicatorsMetadataRepository indicatorMetadataRepo;

	@Autowired
	private SpatialUnitsMetadataRepository spatialUnitsRepo;

	public IndicatorsMapper(IndicatorSpatialUnitsRepository indicatorSpatialUnitsRepository,
			IndicatorsMetadataRepository indicatorMetadataRepository,
			SpatialUnitsMetadataRepository spatialUnitsRepository) {
		indicatorSpatialUnitsRepo = indicatorSpatialUnitsRepository;
		indicatorMetadataRepo = indicatorMetadataRepository;
		spatialUnitsRepo = spatialUnitsRepository;
	}

	public List<IndicatorOverviewType> mapToSwaggerIndicators(
			List<MetadataIndicatorsEntity> indicatorsMetadataEntity) {
        return mapToSwaggerIndicators(indicatorsMetadataEntity, null);
    }

    List<IndicatorOverviewType> mapToSwaggerIndicators(List<MetadataIndicatorsEntity> indicatorsMetadataEntity,
            AuthInfoProvider provider) {
		List<IndicatorOverviewType> indicatorOverviews = new ArrayList<>(
                indicatorsMetadataEntity.size());
		
		
		/*
		 * TODO: improve fetching of references for each indicator metadata object as this is time consuming 
		 * due to the fact that for each metadata entry and each reference fetching process a new database query and connection is established
		 * 
		 * --> fetch ALL references one time and then put them into a map to have O(1) access to the required references
		 */
		
		Map<String, List<IndicatorReferenceType>> indicatorReferenceMap = getIndicatorReferencesMap();
		Map<String, List<GeoresourceReferenceType>> georesourceReferenceMap = getGeoresourceReferencesMap();
		Map<String, List<IndicatorSpatialUnitJoinEntity>> indicatorSpatialUnitEntitiesMap = getIndicatorSpatialUnitsMap();
		
		for (MetadataIndicatorsEntity metadataIndicatorsEntity : indicatorsMetadataEntity) {

			indicatorOverviews
					.add(mapToSwaggerIndicator(metadataIndicatorsEntity, indicatorReferenceMap.get(metadataIndicatorsEntity.getDatasetId()), georesourceReferenceMap.get(metadataIndicatorsEntity.getDatasetId()), indicatorSpatialUnitEntitiesMap.get(metadataIndicatorsEntity.getDatasetId()), provider));
		}
		return indicatorOverviews;
	}

	private Map<String, List<IndicatorSpatialUnitJoinEntity>> getIndicatorSpatialUnitsMap() {
		Map<String, List<IndicatorSpatialUnitJoinEntity>> indicatorSpatialUnitsMap = new HashMap<>();
		
		List<IndicatorSpatialUnitJoinEntity> allEntities = indicatorSpatialUnitsRepo.findAll();

		for (IndicatorSpatialUnitJoinEntity indicatorSpatialUnitEntity : allEntities) {
			if(indicatorSpatialUnitEntity == null) {
				continue;
			}
			if (indicatorSpatialUnitsMap.containsKey(indicatorSpatialUnitEntity.getIndicatorMetadataId())) {
				List<IndicatorSpatialUnitJoinEntity> modifiedEntry = indicatorSpatialUnitsMap.get(indicatorSpatialUnitEntity.getIndicatorMetadataId());
				modifiedEntry.add(indicatorSpatialUnitEntity);
				indicatorSpatialUnitsMap.put(indicatorSpatialUnitEntity.getIndicatorMetadataId(), modifiedEntry);
			}
			else {
				List<IndicatorSpatialUnitJoinEntity> newEntry = new ArrayList<>();
				newEntry.add(indicatorSpatialUnitEntity);
				indicatorSpatialUnitsMap.put(indicatorSpatialUnitEntity.getIndicatorMetadataId(), newEntry);
			}	
		}
		
		return indicatorSpatialUnitsMap;
	}

	private Map<String, List<GeoresourceReferenceType>> getGeoresourceReferencesMap() {
		Map<String, List<GeoresourceReferenceType>> georesourceReferencesMap = new HashMap<>();
		
		List<GeoresourceReferenceEntity> allReferences = ReferenceManager.getAllGeoresourceReferences();
		
		for (GeoresourceReferenceEntity georesourceReferenceEntity : allReferences) {
			if (georesourceReferencesMap.containsKey(georesourceReferenceEntity.getMainIndicatorId())) {
				List<GeoresourceReferenceType> modifiedEntry = georesourceReferencesMap.get(georesourceReferenceEntity.getMainIndicatorId());
				modifiedEntry.add(GeoresourceReferenceMapper.mapToSwaggerModel(georesourceReferenceEntity));
				georesourceReferencesMap.put(georesourceReferenceEntity.getMainIndicatorId(), modifiedEntry);
			}
			else {
				List<GeoresourceReferenceType> newEntry = new ArrayList<>();
				newEntry.add(GeoresourceReferenceMapper.mapToSwaggerModel(georesourceReferenceEntity));
				georesourceReferencesMap.put(georesourceReferenceEntity.getMainIndicatorId(), newEntry);
			}	
		}
		
		return georesourceReferencesMap;
	}

	private Map<String, List<IndicatorReferenceType>> getIndicatorReferencesMap() {
		Map<String, List<IndicatorReferenceType>> indicatorReferencesMap = new HashMap<>();
		
		List<IndicatorReferenceEntity> allReferences = ReferenceManager.getAllIndicatorReferences();
		
		for (IndicatorReferenceEntity indicatorReferenceEntity : allReferences) {
			if (indicatorReferencesMap.containsKey(indicatorReferenceEntity.getIndicatorId())) {
				List<IndicatorReferenceType> modifiedEntry = indicatorReferencesMap.get(indicatorReferenceEntity.getIndicatorId());
				modifiedEntry.add(IndicatorReferenceMapper.mapToSwaggerModel(indicatorReferenceEntity));
				indicatorReferencesMap.put(indicatorReferenceEntity.getIndicatorId(), modifiedEntry);
			}
			else {
				List<IndicatorReferenceType> newEntry = new ArrayList<>();
				newEntry.add(IndicatorReferenceMapper.mapToSwaggerModel(indicatorReferenceEntity));
				indicatorReferencesMap.put(indicatorReferenceEntity.getIndicatorId(), newEntry);
			}	
		}
		
		return indicatorReferencesMap;
	}

	public IndicatorOverviewType mapToSwaggerIndicator(MetadataIndicatorsEntity indicatorsMetadataEntity,
			List<IndicatorReferenceType> indicatorReferences, List<GeoresourceReferenceType> georesourcesReferences, List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnitEntities) {
        return mapToSwaggerIndicator(indicatorsMetadataEntity, indicatorReferences, georesourcesReferences,
                indicatorSpatialUnitEntities, null);
    }

    IndicatorOverviewType mapToSwaggerIndicator(MetadataIndicatorsEntity indicatorsMetadataEntity,
            List<IndicatorReferenceType> indicatorReferences, List<GeoresourceReferenceType> georesourcesReferences,
            List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnitEntities, AuthInfoProvider provider) {
		IndicatorOverviewType indicatorOverviewType = new IndicatorOverviewType();

		/*
		 * FIXME here we simply assume that the indicator has the same
		 * timestamps for each spatial unit
		 */
		
		/*
		 * TODO: improve fetching of associated spatial units for each indicator metadata object as this is time consuming 
		 * due to the fact that for each metadata entry and each spatial unit fetching process a new database query and connection is established
		 * 
		 * --> fetch ALL associated spatial units entries one time and then put them into a map to have O(1) access to the required references
		 */
		
		
		if (indicatorSpatialUnitEntities != null && !indicatorSpatialUnitEntities.isEmpty()) {
			/*
			 * TODO FIXME quick and dirty database modification of indicator
			 * timestamps
			 *
			 * here a quick and dirty way is commented out that can reset
			 * indicator timestamps by accessing an exemplar indicator layer and
			 * inspecting the available timestamps it can be reenabled to
			 * quickly overwrite/reset the associated metadata within indicator
			 * metadata entity
			 */
			// List<String> availableDates =
			// IndicatorDatabaseHandler.getAvailableDates(indicatorSpatialUnitEntities.get(0).getIndicatorValueTableName());
			// indicatorsMetadataEntity.setAvailableTimestamps(availableDates);
			// indicatorMetadataRepo.saveAndFlush(indicatorsMetadataEntity);

			Collection<String> availableTimestamps_collection = indicatorsMetadataEntity.getAvailableTimestamps();
			List<String> availableTimestamps = new ArrayList<>(availableTimestamps_collection);
			availableTimestamps.sort(Comparator.naturalOrder());
			indicatorOverviewType.setApplicableDates(availableTimestamps);

			indicatorOverviewType
					.setApplicableSpatialUnits(getApplicableSpatialUnitsNames(indicatorSpatialUnitEntities));
		}

		indicatorOverviewType.setTopicReference(indicatorsMetadataEntity.getTopicReference());
		indicatorOverviewType.setIndicatorId(indicatorsMetadataEntity.getDatasetId());
		indicatorOverviewType.setIndicatorName(indicatorsMetadataEntity.getDatasetName());
		
		indicatorOverviewType.setDisplayOrder(BigDecimal.valueOf(indicatorsMetadataEntity.getDisplayOrder()));
		indicatorOverviewType.setReferenceDateNote(indicatorsMetadataEntity.getReferenceDateNote());

		CommonMetadataType metadata = new CommonMetadataType();
		metadata.setContact(indicatorsMetadataEntity.getContact());
		metadata.setDatasource(indicatorsMetadataEntity.getDataSource());
		metadata.setDescription(indicatorsMetadataEntity.getDescription());
		metadata.setLastUpdate(DateTimeUtil.toLocalDate(indicatorsMetadataEntity.getLastUpdate()));
		metadata.setSridEPSG(null);
		metadata.setUpdateInterval(indicatorsMetadataEntity.getUpdateIntervall());
		metadata.setDatabasis(indicatorsMetadataEntity.getDataBasis());
		metadata.setNote(indicatorsMetadataEntity.getNote());
		metadata.setLiterature(indicatorsMetadataEntity.getLiterature());

		indicatorOverviewType.setMetadata(metadata);

		indicatorOverviewType.setProcessDescription(indicatorsMetadataEntity.getProcessDescription());
		indicatorOverviewType.setReferencedGeoresources(georesourcesReferences);
		indicatorOverviewType.setReferencedIndicators(indicatorReferences);
		indicatorOverviewType.setUnit(indicatorsMetadataEntity.getUnit());
		indicatorOverviewType.setCreationType(indicatorsMetadataEntity.getCreationType());
		indicatorOverviewType.setIndicatorType(indicatorsMetadataEntity.getIndicatorType());
		indicatorOverviewType.setCharacteristicValue(indicatorsMetadataEntity.getCharacteristicValue());
		indicatorOverviewType
				.setLowestSpatialUnitForComputation(indicatorsMetadataEntity.getLowestSpatialUnitForComputation());

		indicatorOverviewType.setOgcServices(generateOgcServiceOverview(indicatorSpatialUnitEntities, provider));

		AbstractClassificationMappingType classification = extractClassificationMappingFromMetadata(indicatorsMetadataEntity);

		indicatorOverviewType.setDefaultClassificationMapping(classification);

		indicatorOverviewType.setAbbreviation(indicatorsMetadataEntity.getAbbreviation());
		indicatorOverviewType.setIsHeadlineIndicator(indicatorsMetadataEntity.isHeadlineIndicator());
		indicatorOverviewType.setInterpretation(indicatorsMetadataEntity.getInterpretation());
		indicatorOverviewType.setTags(new ArrayList<>(indicatorsMetadataEntity.getTags()));
		indicatorOverviewType.setPrecision(indicatorsMetadataEntity.getPrecision());

		indicatorOverviewType.setUserPermissions(indicatorsMetadataEntity.getUserPermissions());

		List<RegionalReferenceValueType> refValues = new ArrayList<>();
		for (RegionalReferenceValueEntity regionalReferenceValueEntity : indicatorsMetadataEntity.getRegionalReferenceValues()) {
			RegionalReferenceValueType regRefValueType = new RegionalReferenceValueType();

			DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
//			formatter = formatter.withLocale( putAppropriateLocaleHere );  // Locale specifies human language for translating, and cultural norms for lowercase/uppercase and abbreviations and such. Example: Locale.US or Locale.CANADA_FRENCH
			LocalDate date = LocalDate.parse(regionalReferenceValueEntity.getReferenceDate(), formatter);

			regRefValueType.setReferenceDate(date);
			regRefValueType.setRegionalAverage(regionalReferenceValueEntity.getRegionalAverage());
			regRefValueType.setRegionalSum(regionalReferenceValueEntity.getRegionalSum());
			regRefValueType.setSpatiallyUnassignable(regionalReferenceValueEntity.getSpatiallyUnassignable());
			refValues.add(regRefValueType);
		}
		indicatorOverviewType.setRegionalReferenceValues(refValues);


		indicatorOverviewType.setPermissions(getAllowedRoleIds(indicatorsMetadataEntity.getPermissions()));
		if (indicatorsMetadataEntity.getOwner() != null) {
			indicatorOverviewType.setOwnerId(indicatorsMetadataEntity.getOwner().getOrganizationalUnitId());
		}
		indicatorOverviewType.setIsPublic(indicatorsMetadataEntity.isPublic());

		return indicatorOverviewType;
	}

	private List<String> getAllowedRoleIds(HashSet<PermissionEntity> roles) {
		return roles
				.stream()
				.map(PermissionEntity::getPermissionId)
				.collect(Collectors.toList());
	}

	public static DefaultClassificationMappingType extractDefaultClassificationMappingFromMetadata(
			MetadataIndicatorsEntity indicatorsMetadataEntity) {
		DefaultClassificationMappingType defaultClassification = new DefaultClassificationMappingType();
		defaultClassification.setColorBrewerSchemeName(indicatorsMetadataEntity.getColorBrewerSchemeName());
		defaultClassification.setNumClasses(new BigDecimal(indicatorsMetadataEntity.getNumClasses()));
		defaultClassification.setClassificationMethod(indicatorsMetadataEntity.getClassificationMethod());
		defaultClassification.setClassificationType(ClassificationTypeEnum.QUANTITATIVE);
		defaultClassification.setIndividualColors(indicatorsMetadataEntity.getIndividualColors());
		defaultClassification.setLabels(indicatorsMetadataEntity.getLabels());

//		List<String> individualColors = new ArrayList<>();
//		Optional<DefaultClassificationMappingItemEntity> mappingItem = indicatorsMetadataEntity.getDefaultClassificationMappingItems().stream().findAny();
//		if(mappingItem.isPresent()) {
//			individualColors = mappingItem.get().getIndividualColors();
//		}
//		defaultClassification.setIndividualColors(individualColors);

		List<DefaultClassificationMappingItemType> defaultClassificationMappingItems =
				indicatorsMetadataEntity.getDefaultClassificationMappingItems().stream().map(i -> {
					DefaultClassificationMappingItemType item =new DefaultClassificationMappingItemType();
					item.setBreaks(i.getBreaks());
					item.setSpatialUnitId(i.getSpatialUnitId());
					return item;
				}).toList();

		defaultClassification.setItems(defaultClassificationMappingItems);

		return defaultClassification;
	}


	private static AbstractClassificationMappingType extractQualitativeClassificationMappingFromMetadata(MetadataIndicatorsEntity indicatorsMetadataEntity) {
		QualitativeClassificationMappingType defaultClassification = new QualitativeClassificationMappingType();
		defaultClassification.setColorBrewerSchemeName(indicatorsMetadataEntity.getColorBrewerSchemeName());
		defaultClassification.setNumClasses(new BigDecimal(indicatorsMetadataEntity.getNumClasses()));
		defaultClassification.setClassificationType(ClassificationTypeEnum.QUALITATIVE);

		List<CategoricalMappingType> categoricalData = indicatorsMetadataEntity.getQualitativeClassificationMappingItems().stream()
				.map(i -> {
					CategoricalMappingType catMapping = new CategoricalMappingType();
					catMapping.setCategoricalValue(i.getCategoricalValue());
					catMapping.setColor(i.getColor());
					catMapping.setLabel(i.getLabel());
					return catMapping;
				}).toList();

		defaultClassification.setCategoricalData(categoricalData);
		return defaultClassification;
	}

	public static AbstractClassificationMappingType extractClassificationMappingFromMetadata(MetadataIndicatorsEntity indicatorsMetadataEntity) {
		ClassificationTypeEnum classificationType = indicatorsMetadataEntity.getClassificationType();

		if (classificationType.equals(ClassificationTypeEnum.QUANTITATIVE)) {
			return extractDefaultClassificationMappingFromMetadata(indicatorsMetadataEntity);
		} else if (classificationType.equals(ClassificationTypeEnum.QUALITATIVE)) {
			return extractQualitativeClassificationMappingFromMetadata(indicatorsMetadataEntity);
		}
		else {
			throw new UnsupportedOperationException(String.format("Classification of type '%s' not supported.",
					classificationType.getValue()));
		}
	}

	private List<OgcServicesType> generateOgcServiceOverview(
			List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnitEntities, AuthInfoProvider provider) {
		List<OgcServicesType> ogcServices = new ArrayList<>();

		if  (indicatorSpatialUnitEntities == null) {
			return ogcServices;
		}
		
		for (IndicatorSpatialUnitJoinEntity entity : indicatorSpatialUnitEntities) {
			OgcServicesType ogcServicesInstance = new OgcServicesType();
			ogcServicesInstance.setSpatialUnit(entity.getSpatialUnitName());
            if (privateResults.hasMarker(entity.getIndicatorMetadataId(), entity.getSpatialUnitId())) {
                addProtectedOgcLinks(ogcServicesInstance, entity, provider);
            } else {
                ogcServicesInstance.setWfsUrl(entity.getWfsUrl());
                ogcServicesInstance.setWmsUrl(entity.getWmsUrl());
                ogcServicesInstance.setDefaultStyleName(entity.getDefaultStyleName());
            }

			ogcServices.add(ogcServicesInstance);
		}

		return ogcServices;
	}

    private void addProtectedOgcLinks(OgcServicesType output, IndicatorSpatialUnitJoinEntity join,
            AuthInfoProvider provider) {
        if (provider == null || !ogcServiceManager.logicalPublicationEnabled()) {
            return;
        }
        try (var lease = privateResults.readLock()) {
            if (privateResults.requireReadable(join, provider) == null) {
                return;
            }
        } catch (de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire.PrivateResultException denied) {
            return;
        }
        var identity = new LogicalOgcResource(ResourceTypeEnum.INDICATOR, join.getIndicatorMetadataId(),
                join.getSpatialUnitId(), false);
        String layer = join.getIndicatorViewTableName();
        String style = ogcServiceManager.getVerifiedLogicalLayerStyle(layer, identity);
        if (style != null) {
            output.setWmsUrl(ogcServiceManager.getWmsUrl(layer));
            output.setWfsUrl(ogcServiceManager.getWfsUrl(layer));
            output.setDefaultStyleName(style);
        }
    }

	private List<IndicatorSpatialUnitJoinItem> getApplicableSpatialUnitsNames(
			List<IndicatorSpatialUnitJoinEntity> indicatorSpatialUnits) {
		List<IndicatorSpatialUnitJoinItem> indicatorSpatialUnitJoinItems = new ArrayList<>(indicatorSpatialUnits.size());
		for (IndicatorSpatialUnitJoinEntity indicatorSpatialUnitJoinEntity : indicatorSpatialUnits) {
			IndicatorSpatialUnitJoinItem item = new IndicatorSpatialUnitJoinItem();
			item.setSpatialUnitId(indicatorSpatialUnitJoinEntity.getSpatialUnitId());
			item.setSpatialUnitName(indicatorSpatialUnitJoinEntity.getSpatialUnitName());

			List<String> allowedRoles = indicatorSpatialUnitJoinEntity.getPermissions().stream()
					.map(PermissionEntity::getPermissionId)
					.collect(Collectors.toList());
			item.setPermissions(allowedRoles);
			item.setUserPermissions(indicatorSpatialUnitJoinEntity.getUserPermissions());
			if (indicatorSpatialUnitJoinEntity.getOwner() != null) {
				item.setOwnerId(indicatorSpatialUnitJoinEntity.getOwner().getOrganizationalUnitId());
			}
			item.setIsPublic(indicatorSpatialUnitJoinEntity.isPublic());
            var marker=privateResults.guard(indicatorSpatialUnitJoinEntity.getIndicatorMetadataId(),indicatorSpatialUnitJoinEntity.getSpatialUnitId());
            if(marker!=null && !marker.isEmpty()) {
                item.setPrivateResultGeneration(((Number)marker.get("generation")).longValue());
                item.setPrivateResultState(IndicatorSpatialUnitJoinItem.PrivateResultStateEnum.fromValue((String)marker.get("state")));
            }

			indicatorSpatialUnitJoinItems.add(item);
			// This is a QAD to prevent shared collection references for spatial unit roles
			// within the IndicatorSpatialUnitJoinEntity and the below requested MetadataSpatialUnitsEntities
			// indicatorSpatialUnitJoinEntity.clearSpatialUnitRoles();
		}

		return indicatorSpatialUnitJoinItems;
	}

	private List<String> getTopicNames(Collection<TopicsEntity> indicatorTopics) {
		List<String> topicNames = new ArrayList<>(indicatorTopics.size());

		for (TopicsEntity topicEntity : indicatorTopics) {
			topicNames.add(topicEntity.getTopicName());
		}

		return topicNames;
	}

}
