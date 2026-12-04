package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import java.net.MalformedURLException;

import javax.xml.transform.TransformerException;

import org.geotools.feature.FeatureCollection;
import org.geotools.filter.IllegalFilterException;
import org.geotools.util.factory.FactoryRegistryException;
import org.springframework.stereotype.Component;

import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import de.hsbo.kommonitor.datamanagement.model.DefaultClassificationMappingType;

/**
 * Handles the publishment of spatial datasets as OGC web services such as WMS,
 * WFS, WCS.
 * 
 * It makes use of the name of a database table containig the spatial features.
 * 
 * @author CDB
 *
 */
@Component
public interface OGCWebServiceManager {

    default boolean logicalPublicationEnabled() {
        return false;
    }

    /** The configured data-independent style of an active, verified logical layer. */
    default String getVerifiedLogicalLayerStyle(String layerName, LogicalOgcResource resource) {
        return null;
    }

    /** Internal logical layer publication. Call only with the actual native schema after data commit and physical lease release. */
    default boolean publishLogicalLayer(String layerName, String title, LogicalOgcResource resource,
            org.geotools.api.feature.simple.SimpleFeatureType nativeSchema) throws Exception {
        throw new UnsupportedOperationException("Logical OGC publication is not implemented by this adapter");
    }

	/**
	 * publish the spatial features of the submitted database table as OGC web
	 * services.
	 * 
	 * @param dbTableName
	 *            the name of the database table that contains the spatial
	 *            features
	 * @param title
	 *            the title of the layer that will be created
	 * @param defaultStyleName the name of the published style that will be used as default style
	 * @param resourceType
	 *            the type of spatial features within the KomMonitor project
	 * @return true, if the publishing was successful
	 * @throws Exception
	 */
    @Deprecated
	public boolean publishDbLayerAsOgcService(String dbTableName, String title, String defaultStyleName, ResourceTypeEnum resourceType)
			throws Exception;

	/**
	 * Unpublish the spatial dataset. After calling this operation the dataset
	 * will no longer be available as OGC service.
	 * 
	 * @param dbTableName
	 *            the name of the database table that contains the spatial
	 *            features
	 * @param resourceType
	 *            the type of spatial features within the KomMonitor project
	 * @return
	 */
	public boolean unpublishDbLayer(String dbTableName, ResourceTypeEnum resourceType) throws Exception;

    /** True for the verified private HTTP adapter, false for verified absence.
     * Direct database layers, conflicts and unavailable inventory must throw. */
    default boolean verifyPrivateResultRemoval(String view,String indicatorId,String spatialUnitId) throws Exception {
        throw new UnsupportedOperationException("Private-result catalog verification unavailable");
    }

    /** After the database commit, remove only the adapter with that same identity. */
    default void removeVerifiedPrivateResult(String view,String indicatorId,String spatialUnitId) throws Exception {
        throw new UnsupportedOperationException("Private-result catalog removal unavailable");
    }

	/**
	 * Claim the URL of the WMS associated to the spatial dataset.
	 * 
	 * @param dbTableName
	 *            the name of the database table that contains the spatial
	 *            features
	 * @return the WMS URL or null if no such service exists
	 */
	public String getWmsUrl(String dbTableName);

	/**
	 * Claim the URL of the WFS associated to the spatial dataset.
	 * 
	 * @param dbTableName
	 *            the name of the database table that contains the spatial
	 *            features
	 * @return the WFS URL or null if no such service exists
	 */
	public String getWfsUrl(String dbTableName);

	/**
	 * Claim the URL of the WCS associated to the spatial dataset.
	 * 
	 * @param dbTableName
	 *            the name of the database table that contains the spatial
	 *            features
	 * @return the WCS URL or null if no such service exists
	 */
	public String getWcsUrl(String dbTableName);

	/**
	 * create a style (e.g. as SLD) for the combination of datasetTitle and
	 * mostCurrentDate with the help of the indicatorValues and
	 * defaultClassification parameters
	 * 
	 * @param datasetTitle
	 *            the title of the associated layer
	 * @param validFeatures
	 *            the features containing the numeric values for the specified year, which will be used
	 *            to compute the natural breaks classification
	 * @param defaultClassificationMappingType
	 *            parameters for classification process, i.e. number of classes
	 *            and colors
	 * @param targetPropertyName
	 *            the target property, which shall be used to apply the style.
	 *            it corresponds to the most current indicator date
	 * @return the name of the created and published style
	 * @throws TransformerException 
	 * @throws MalformedURLException 
	 * @throws IllegalFilterException 
	 * @throws FactoryRegistryException 
	 */
	public String createAndPublishStyle(String datasetTitle, FeatureCollection validFeatures,
			DefaultClassificationMappingType defaultClassificationMappingType, String targetPropertyName) throws TransformerException, FactoryRegistryException, IllegalFilterException, MalformedURLException;

}
