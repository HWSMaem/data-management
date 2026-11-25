package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import java.awt.Color;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;

import javax.xml.transform.TransformerException;

import org.geotools.api.filter.FilterFactory;
import org.geotools.api.filter.expression.Function;
import org.geotools.api.filter.expression.PropertyName;
import org.geotools.api.style.*;
import org.geotools.brewer.color.StyleGenerator;
import org.geotools.factory.CommonFactoryFinder;
import org.geotools.feature.FeatureCollection;
import org.geotools.filter.IllegalFilterException;
import org.geotools.filter.function.Classifier;
import org.geotools.util.factory.FactoryRegistryException;
import org.geotools.xml.styling.SLDTransformer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import de.hsbo.kommonitor.datamanagement.features.management.IndicatorDatabaseHandler;
import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.model.DefaultClassificationMappingItemType;
import de.hsbo.kommonitor.datamanagement.model.DefaultClassificationMappingType;
import it.geosolutions.geoserver.rest.GeoServerRESTManager;
import it.geosolutions.geoserver.rest.GeoServerRESTPublisher;
import it.geosolutions.geoserver.rest.GeoServerRESTReader;
import it.geosolutions.geoserver.rest.encoder.GSLayerEncoder;
import it.geosolutions.geoserver.rest.encoder.GSResourceEncoder.ProjectionPolicy;
import org.geotools.api.feature.simple.SimpleFeatureType;
import it.geosolutions.geoserver.rest.encoder.feature.GSFeatureTypeEncoder;
import it.geosolutions.geoserver.rest.manager.GeoServerRESTStoreManager;

/**
 * Implementation of {@link OGCWebServiceManager} that publishes spatial
 * datasets using an instance of GeoServer
 * 
 * @author CDB
 *
 */
@Component
public class GeoserverManager implements OGCWebServiceManager {

	public static final String STYLE_PREFIX = "STYLE_";

	private static Logger logger = LoggerFactory.getLogger(GeoserverManager.class);

//	private static Properties env = null;
	
	private final Environment env;
	
	public GeoserverManager(Environment environment) {
		env = environment;
	}

    /** Old table-only callers cannot express a safe O1 identity. */
    @Override
    @Deprecated
    public boolean publishDbLayerAsOgcService(String table, String title, String style, ResourceTypeEnum type) throws Exception {
        if (!Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))) return false;
        throw new IllegalStateException("OGC publication requires a logical resource and authoritative native schema");
    }

    @Override
    public synchronized boolean publishLogicalLayer(String layer, String title, LogicalOgcResource resource,
            SimpleFeatureType nativeSchema) throws Exception {
        if (!logicalPublicationEnabled()) return false;
        String base = env.getRequiredProperty(GeoserverPropertiesConstants.DM_MANAGEMENT_BASE_URL);
        LogicalOgcPublisher.publish(initializeGeoserverRestManager(), base,
                env.getRequiredProperty(GeoserverPropertiesConstants.WORKSPACE), layer, title, resource, nativeSchema);
        return true;
    }

    @Override
    public boolean logicalPublicationEnabled() {
        return Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION));
    }

    @Override
    public String getVerifiedLogicalLayerStyle(String layer, LogicalOgcResource resource) {
        if (!logicalPublicationEnabled()) return null;
        try {
            String workspace = env.getRequiredProperty(GeoserverPropertiesConstants.WORKSPACE);
            String storeName = LogicalOgcPublisher.storeName(layer);
            var reader = initializeGeoserverRestManager().getReader();
            var store = reader.getDatastore(workspace, storeName);
            if (store == null || !store.isEnabled()) return null;
            if (!LogicalOgcPublisher.matchesBinding(store.getConnectionParameters(),
                    env.getRequiredProperty(GeoserverPropertiesConstants.DM_MANAGEMENT_BASE_URL), layer, resource)) return null;
            var catalogLayer = reader.getLayer(workspace, layer);
            if (catalogLayer == null || !catalogLayer.getEnabled()) return null;
            var feature = reader.getFeatureType(catalogLayer);
            if (feature == null || !storeName.equals(feature.getStoreName())
                    || !layer.equals(feature.getNativeName())) return null;
            String style = catalogLayer.getDefaultStyle();
            return style != null && java.util.Set.of("point", "line", "polygon").contains(style) ? style : null;
        } catch (Exception unavailable) {
            logger.debug("Verified OGC catalog metadata unavailable", unavailable);
            return null;
        }
    }

    @Override
    public synchronized boolean verifyPrivateResultRemoval(String view, String indicatorId, String spatialUnitId) throws Exception {
        if (!logicalPublicationEnabled()) throw new java.io.IOException("Private OGC catalog is not configured");
        return LogicalOgcPublisher.verifyPrivateRemoval(initializeGeoserverRestManager().getReader(),
                env.getRequiredProperty(GeoserverPropertiesConstants.DM_MANAGEMENT_BASE_URL),
                env.getRequiredProperty(GeoserverPropertiesConstants.WORKSPACE), view,
                new LogicalOgcResource(ResourceTypeEnum.INDICATOR, indicatorId, spatialUnitId, false));
    }

    @Override
    public synchronized void removeVerifiedPrivateResult(String view, String indicatorId, String spatialUnitId) throws Exception {
        if (!logicalPublicationEnabled()) throw new java.io.IOException("Private OGC catalog is not configured");
        LogicalOgcPublisher.removePrivate(initializeGeoserverRestManager(),
                env.getRequiredProperty(GeoserverPropertiesConstants.DM_MANAGEMENT_BASE_URL),
                env.getRequiredProperty(GeoserverPropertiesConstants.WORKSPACE), view,
                new LogicalOgcResource(ResourceTypeEnum.INDICATOR, indicatorId, spatialUnitId, false));
    }

    @Override
    public synchronized boolean unpublishDbLayer(String layer, ResourceTypeEnum type) throws Exception {
        if (!Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))) return false;
        LogicalOgcResource.requireSegment(layer);
        String workspace = env.getRequiredProperty(GeoserverPropertiesConstants.WORKSPACE);
        var manager = initializeGeoserverRestManager();
        var reader = manager.getReader();
        var publisher = manager.getPublisher();
        if (!reader.existsWorkspace(workspace)) throw new java.io.IOException("Configured OGC workspace unavailable");
        String store = LogicalOgcPublisher.storeName(layer);
        var logicalStore = reader.getDatastore(workspace, store);
        if (logicalStore != null) {
            var parameters = logicalStore.getConnectionParameters();
            if (!KommonitorHttpStoreEncoder.TYPE.equals(parameters.get("dbtype"))
                    || !layer.equals(parameters.get("typeName")) || !type.name().equals(parameters.get("resourceType")))
                throw new java.io.IOException("Conflicting OGC datastore binding");
        } else {
            // Remove a known legacy feature type only, never its shared category store.
            String property = switch (type) {
                case SPATIAL_UNIT -> GeoserverPropertiesConstants.DATASTORE_SPATIALUNITS;
                case GEORESOURCE -> GeoserverPropertiesConstants.DATASTORE_GEORESOURCES;
                case INDICATOR -> GeoserverPropertiesConstants.DATASTORE_INDICATORS;
            };
            store = env.getRequiredProperty(property);
        }
        var existingLayer = reader.getLayer(workspace, layer);
        if (existingLayer != null) {
            var feature = reader.getFeatureType(existingLayer);
            if (feature == null || !store.equals(feature.getStoreName()))
                throw new java.io.IOException("Conflicting OGC layer binding");
            if (!publisher.removeLayer(workspace, layer)) throw new java.io.IOException("OGC layer removal failed");
        }
        if (reader.existsFeatureType(workspace, store, layer)
                && !publisher.unpublishFeatureType(workspace, store, layer))
            throw new java.io.IOException("OGC feature type removal failed");
        if (logicalStore != null && !publisher.removeDatastore(workspace, store))
            throw new java.io.IOException("OGC datastore removal failed");
        return true;
    }

	@Override
	public String getWmsUrl(String dbTableName) {
		
		
		if(Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))){
			// example: http://localhost:8080/geoserver/kommonitor/SPATIAL_UNIT_5/ows?service=WMS&request=GetCapabilities
			String targetWorkspace = env.getProperty(GeoserverPropertiesConstants.WORKSPACE);
			String wmsUrl = publicOgcBaseUrl() + "/" + targetWorkspace + "/"+ dbTableName + "/wms?service=WMS&request=GetCapabilities";
			
			logger.info("created WMS URL '{}' for dbTable '{}'", wmsUrl, dbTableName);
			
			return wmsUrl;
		}
		else{
			logger.info("OGC service management will be skipped according to service configuration. No OGC service layer can exist.");
			return "";
		}
	}

	@Override
	public String getWfsUrl(String dbTableName) {	
		
		if(Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))){
			// example: http://localhost:8080/geoserver/kommonitor/SPATIAL_UNIT_5/ows?service=WFS&request=GetCapabilities
			String targetWorkspace = env.getProperty(GeoserverPropertiesConstants.WORKSPACE);
			String wfsUrl = publicOgcBaseUrl() + "/" + targetWorkspace + "/"+ dbTableName + "/wfs?service=WFS&request=GetCapabilities";
			
			logger.info("created WFS URL '{}' for dbTable '{}'", wfsUrl, dbTableName);
			
			return wfsUrl;
		}
		else{
			logger.info("OGC service management will be skipped according to service configuration. No OGC service layer can exist.");
			return "";
		}
	}

    @Override
    public String getWcsUrl(String layer) {
        // These resources are vector feature types, never WCS coverages.
        return null;
    }

    private String publicOgcBaseUrl() {
        String base = env.getProperty(GeoserverPropertiesConstants.OGC_PUBLIC_BASE_URL);
        if (base == null || base.isBlank()) {
            base = env.getRequiredProperty(GeoserverPropertiesConstants.REST_URL);
        }
        return base.replaceAll("/+$", "");
    }

//	private static void parseResourceFiles() throws IOException, FileNotFoundException {
//
//		if (env == null)
//			;
//		env = parseProperties(ResourceFileConstants.geoserverPropertiesFileLocation);
//	}

//	private static Properties parseProperties(String filename) throws IOException, FileNotFoundException {
//		String rootPath = Thread.currentThread().getContextClassLoader().getResource("").getPath();
//		String resourcePath = rootPath + filename;
//
//		Properties props = new Properties();
//		props.load(new FileInputStream(resourcePath));
//		return props;
//	}

	private GeoServerRESTManager initializeGeoserverRestManager() throws MalformedURLException {
		String RESTURL = env.getProperty(GeoserverPropertiesConstants.REST_URL);
		String RESTUSER = env.getProperty(GeoserverPropertiesConstants.REST_USER);
		String RESTPW = env.getProperty(GeoserverPropertiesConstants.REST_PASSWORD);
		
		logger.debug("Initialize configured GeoServer REST manager");

		GeoServerRESTManager geoserverManager = new GeoServerRESTManager(new URL(RESTURL), RESTUSER, RESTPW);
		return geoserverManager;
	}


	@Override
	public String createAndPublishStyle(String datasetTitle, FeatureCollection features,
			DefaultClassificationMappingType defaultClassificationMappingType, String targetPropertyName) throws TransformerException, FactoryRegistryException, IllegalFilterException, MalformedURLException {
		
		if(Boolean.parseBoolean(env.getProperty(GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))){
			if(! targetPropertyName.startsWith(IndicatorDatabaseHandler.DATE_PREFIX))
				targetPropertyName = IndicatorDatabaseHandler.DATE_PREFIX + targetPropertyName;
			
			String styleName = STYLE_PREFIX + datasetTitle + "_" + targetPropertyName;
			
			// execute classifiation using colorBrewer to classify the indicator values
			
			List<DefaultClassificationMappingItemType> classificationItems = defaultClassificationMappingType.getItems();
			int numberOfClasses = classificationItems.size();
			
			// STEP 0 Set up Color Brewer
//	        ColorBrewer brewer = ColorBrewer.instance();

	        // STEP 1 - call a classifier function to summarise your content
	        FilterFactory ff = CommonFactoryFinder.getFilterFactory();
	        PropertyName propertyExpression = ff.property(targetPropertyName);

	        // classify into five categories using natural breaks (jenks)
	        Function classify = ff.function("Jenks", propertyExpression, ff.literal(numberOfClasses));
	        Classifier groups = (Classifier) classify.evaluate(features);

	        // STEP 2 - look up a predefined palette from color brewer
//	        String paletteName = "GrBu";
//	        Color[] colors = brewer.getPalette(paletteName).getColors(5);
	        Color[] colors = getColorsFromClassification(classificationItems);
	        
	        // STEP 3 - ask StyleGenerator to make a set of rules for the Classifier
	        // assigning features the correct color based on height
	        FeatureTypeStyle style =
	                StyleGenerator.createFeatureTypeStyle(
	                        groups,
	                        propertyExpression,
	                        colors,
	                        "Generated FeatureTypeStyle",
	                        features.getSchema().getGeometryDescriptor(),
	                        StyleGenerator.ELSEMODE_IGNORE,
	                        0.95,
	                        null);
	        
	        
			
			// create SLD from classes and colors for target date property
			String sld = generateSLD(datasetTitle, targetPropertyName, style);
			
			// publish style

			GeoServerRESTManager geoserverManager = initializeGeoserverRestManager();

			GeoServerRESTReader reader = geoserverManager.getReader();
			GeoServerRESTPublisher publisher = geoserverManager.getPublisher();
			GeoServerRESTStoreManager storeManager = geoserverManager.getStoreManager();

			String targetWorkspace = env.getProperty(GeoserverPropertiesConstants.WORKSPACE);

			publishOrModifySldOnGeoserver(reader, publisher, targetWorkspace, styleName, sld);
			
			// return styleName
			
			return styleName;
		}
		else{
			logger.info("OGC service management will be skipped according to service configuration. No publishing/unpublishing of styles is possible.");
			return "";
		}
	}
	
	private String generateSLD(String datasetTitle, String mostCurrentDate, FeatureTypeStyle featureTypeStyle) throws TransformerException {
		StyleFactory styleFactory = CommonFactoryFinder.getStyleFactory();

        StyledLayerDescriptor sld = styleFactory.createStyledLayerDescriptor();
        sld.setName(datasetTitle + "_" + mostCurrentDate);
        sld.setTitle(datasetTitle + "_" + mostCurrentDate);
        sld.setAbstract(datasetTitle + "_" + mostCurrentDate);

        UserLayer layer = styleFactory.createUserLayer();
        layer.setName(datasetTitle + "_" + mostCurrentDate);

//        FeatureTypeConstraint constraint =
//                styleFactory.createFeatureTypeConstraint("Feature", Filter.INCLUDE, null);
//
//        layer.layerFeatureConstraints().add(constraint);

        Style style = styleFactory.createStyle();
        style.setName(datasetTitle + "_" + mostCurrentDate);
        style.getDescription().setTitle(datasetTitle + "_" + mostCurrentDate);
        style.getDescription().setAbstract(datasetTitle + "_" + mostCurrentDate);
        
        style.featureTypeStyles().add(featureTypeStyle);

        // define feature type styles used to actually
        // define how features are rendered
        //
        layer.userStyles().add(style);

        sld.layers().add(layer);
        
        SLDTransformer styleTransform = new SLDTransformer();
        String xml = styleTransform.transform(sld);
        
        logger.info("Generated the following SLD document: {}", xml);
        
        return xml;
	}

	private Color[] getColorsFromClassification(List<DefaultClassificationMappingItemType> classificationItems) {
		Color[] colors = new Color[classificationItems.size()];
		
		//TODO FIXME since April 2023, a changed model for classification is no longer declaring explicit color values.
		// However, GeroServer funcionality was never really used and deployed anyway
//		for (int i=0; i<classificationItems.size(); i++) {
//			colors[i] = Color.decode(classificationItems.get(i).getDefaultColorAsHex());
//		}
		return colors;
	}

//	private String createSldBody(String datasetTitle, List<Float> indicatorValues,
//			DefaultClassificationMappingType defaultClassificationMappingType, String mostCurrentDate) {
//		
//		StringBuilder builder = new StringBuilder();
//		
//		builder.append("<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>");
//				builder.append("<StyledLayerDescriptor version=\"1.0.0\" xsi:schemaLocation=\"http://www.opengis.net/sld http://schemas.opengis.net/sld/1.0.0/StyledLayerDescriptor.xsd\" xmlns=\"http://www.opengis.net/sld\" xmlns:ogc=\"http://www.opengis.net/ogc\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">");
//
//				builder.append("<NamedLayer>");
//				builder.append("<Name>" + datasetTitle + "_" + mostCurrentDate + "</Name>");
//				builder.append("<UserStyle>");
//				builder.append("<Title>" + datasetTitle + "_" + mostCurrentDate + "</Title>");
//				builder.append("<FeatureTypeStyle>");
//				   
//				/*
//				 * now create a SLD Rule for each class intervall with the corresponding color
//				 */
//				
//				
//				
//				builder.append("</FeatureTypeStyle>");
//				builder.append("</UserStyle>");
//				builder.append("</NamedLayer>");
//				builder.append("</StyledLayerDescriptor>");
//				
//			      
//			      
//			    
//			  
//		
//		String sldBody = builder.toString();
//		
//		
//		
//		return sldBody;
//	}

	private static void publishOrModifySldOnGeoserver(GeoServerRESTReader reader, GeoServerRESTPublisher publisher,
			String targetWorkspace, String styleName, String sld) {
		if (reader.existsStyle(targetWorkspace, styleName)) {
			logger.info("Updating existing style " + styleName);
			publisher.updateStyleInWorkspace(targetWorkspace, sld, styleName);
		} else {
			logger.info("Publishing new style " + styleName);
			publisher.publishStyleInWorkspace(targetWorkspace, sld, styleName);
		}
	}
}
