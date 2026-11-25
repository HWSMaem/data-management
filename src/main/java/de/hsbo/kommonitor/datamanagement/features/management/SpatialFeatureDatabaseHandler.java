package de.hsbo.kommonitor.datamanagement.features.management;

import java.io.IOException;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.*;

import org.geotools.api.data.DataStore;
import org.geotools.api.data.SimpleFeatureSource;
import org.geotools.api.data.SimpleFeatureStore;
import org.geotools.api.data.Transaction;
import org.geotools.api.feature.Feature;
import org.geotools.api.feature.Property;
import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.feature.type.AttributeDescriptor;
import org.geotools.api.feature.type.AttributeType;
import org.geotools.api.feature.type.Name;
import org.geotools.api.feature.type.PropertyType;
import org.geotools.api.filter.And;
import org.geotools.api.filter.Filter;
import org.geotools.api.filter.FilterFactory;
import org.geotools.api.filter.Or;
import org.geotools.api.filter.identity.FeatureId;
import org.geotools.api.filter.identity.Identifier;
import org.geotools.data.DataUtilities;
import org.geotools.data.DefaultTransaction;
import org.geotools.data.collection.ListFeatureCollection;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.factory.CommonFactoryFinder;
import org.geotools.feature.AttributeTypeBuilder;
import org.geotools.feature.FeatureCollection;
import org.geotools.feature.FeatureIterator;
import org.geotools.feature.NameImpl;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.feature.type.AttributeDescriptorImpl;
import org.geotools.feature.type.GeometryDescriptorImpl;
import org.geotools.filter.FilterFactoryImpl;
import org.geotools.filter.text.cql2.CQL;
import org.geotools.filter.text.cql2.CQLException;
import org.geotools.geojson.feature.FeatureJSON;
import org.geotools.geojson.geom.GeometryJSON;
import org.geotools.util.factory.GeoTools;
import org.jspecify.annotations.NonNull;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.PrecisionModel;
import org.locationtech.jts.precision.GeometryPrecisionReducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.codec.DecodingException;

import de.hsbo.kommonitor.datamanagement.api.impl.util.DateTimeUtil;
import de.hsbo.kommonitor.datamanagement.api.impl.util.GeometrySimplifierUtil;
import de.hsbo.kommonitor.datamanagement.api.impl.util.SimplifyGeometriesEnum;
import de.hsbo.kommonitor.datamanagement.model.AvailablePeriodsOfValidityType;
import de.hsbo.kommonitor.datamanagement.model.PeriodOfValidityType;
import de.hsbo.kommonitor.datamanagement.model.GeoresourcePUTInputType;
import de.hsbo.kommonitor.datamanagement.model.SpatialUnitPUTInputType;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

public class SpatialFeatureDatabaseHandler {

    /** Explicit per-read constraint. Values are GeoTools literals or JDBC parameters. */
    public record FeatureFilter(boolean restricted, Set<String> featureIds, Filter predicate) {
        public FeatureFilter {
            featureIds = Set.copyOf(featureIds);
            Objects.requireNonNull(predicate);
        }

        public static FeatureFilter unrestricted() {
            return new FeatureFilter(false, Set.of(), Filter.INCLUDE);
        }

        public static FeatureFilter ids(Set<String> ids) {
            FilterFactory ff = new FilterFactoryImpl();
            List<Filter> terms = ids.stream().map(id -> (Filter) ff.equals(
                    ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME), ff.literal(id))).toList();
            return new FeatureFilter(true, ids, terms.isEmpty() ? Filter.EXCLUDE : ff.or(terms));
        }

        public static FeatureFilter records(Set<String> records) {
            FilterFactory ff = new FilterFactoryImpl();
            Set<FeatureId> ids = new HashSet<>();
            records.forEach(id -> ids.add(ff.featureId(id)));
            return new FeatureFilter(true, Set.of(), ids.isEmpty() ? Filter.EXCLUDE : ff.id(ids));
        }

        public Filter and(Filter existing) {
            return restricted ? new FilterFactoryImpl().and(existing, predicate) : existing;
        }

        public String sqlPredicate() {
            if (!restricted) return "TRUE";
            return featureIds.isEmpty() ? "FALSE" : "\"ID\" IN ("
                    + String.join(",", Collections.nCopies(featureIds.size(), "?")) + ")";
        }

        public void bind(java.sql.PreparedStatement statement, int index) throws SQLException {
            for (String id : featureIds) statement.setString(index++, id);
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(SpatialFeatureDatabaseHandler.class);
    private static int numberOfModifiedEntries;
    private static int numberOfInsertedEntries;
    private static int numberOfEntriesMarkedAsOutdated;
    private static boolean inputFeaturesHaveArisonFromAttribute;

    private static boolean ADDITIONAL_PROPERTIES_WERE_SET = false;
    private static boolean MISSING_PROPERTIES_DETECTED = false;

    private static final ObjectMapper GEOJSON_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** Existing converters infer schema from rows. Preserve it for a restricted empty result. */
    public static FeatureCollection prepareReadFeatures(FeatureCollection features, String simplifyGeometries,
            FeatureFilter access) {
        if (access.restricted() && features.isEmpty()) {
            return new ListFeatureCollection((SimpleFeatureType) features.getSchema());
        }
        features = DateTimeUtil.fixDateResonseTypes(features);
        return GeometrySimplifierUtil.simplifyGeometriesAccordingToParameter(features, simplifyGeometries);
    }

    public static String writeGeoJSONFeaturesToDatabase(ResourceTypeEnum resourceType, String geoJSONFeatures,
                                                        PeriodOfValidityType periodOfValidity, String correspondingMetadataDatasetId)
            throws IOException {

        LOG.info("Parsing GeoJSON into features and schema");

        FeatureJSON featureJSON = instantiateFeatureJSON();
        SimpleFeatureType featureSchema = featureJSON.readFeatureCollectionSchema(geoJSONFeatures, false);

        org.geojson.FeatureCollection featureCollection_jackson = GEOJSON_MAPPER.readValue(geoJSONFeatures,
                org.geojson.FeatureCollection.class);

        FeatureCollection featureCollection = toGeoToolsFeatureCollection(featureCollection_jackson, featureSchema);

        LOG.info("Enriching featureSchema with KomMonitor specific properties");

        DataStore postGisStore = DatabaseHelperUtil.getPostGisDataStore();
        featureSchema = enrichWithKomMonitorProperties(featureSchema, postGisStore, resourceType);

        // ensure that submitted inputFeatureCollection contains KomMonitor relevant
        // properties (periodOfValidity and arisenFrom)
        // add them here otherwise!
        Date startDate = DateTimeUtil.fromLocalDate(periodOfValidity.getStartDate());
        Date endDate = null;

        if (periodOfValidity.getEndDate() != null) {
            endDate = DateTimeUtil.fromLocalDate(periodOfValidity.getEndDate());
        }
        featureCollection = retypeFeatureCollectionWithKomMonitorPropertiesIfNecessary(featureSchema, featureCollection,
                startDate, endDate);

        LOG.info("create new Table from featureSchema using table name {}", featureSchema.getTypeName());
        postGisStore.createSchema(featureSchema);

        LOG.info("Start to add the actual features to table with name {}", featureSchema.getTypeName());
        persistSpatialResource(featureSchema, featureCollection, postGisStore);

        /*
         * after writing to DB set the unique db tableName within the corresponding
         * MetadataEntry
         */

        LOG.info(
                "Modifying the metadata entry to set the name of the formerly created feature database table. MetadataId for resourceType {} is {}",
                resourceType.name(), correspondingMetadataDatasetId);
        DatabaseHelperUtil.updateResourceMetadataEntry(resourceType, featureSchema.getTypeName(),
                correspondingMetadataDatasetId);

        postGisStore.dispose();

        return featureSchema.getTypeName();
    }

    private static FeatureCollection toGeoToolsFeatureCollection(
            org.geojson.FeatureCollection featureCollection_jackson, SimpleFeatureType featureSchema)
            throws IOException {
        Iterator<org.geojson.Feature> featureIterator = featureCollection_jackson.iterator();

        FeatureJSON featureJSON = new FeatureJSON();

        List<SimpleFeature> geotoolsFeatures = new ArrayList<>(featureCollection_jackson.getFeatures().size());

        // Each SimpleFeature will be then read by the use of GeoTools and
        // handled separately, in order to avoid
        // parsing issues.
        while (featureIterator.hasNext()) {
            org.geojson.Feature jakcsonFeature = featureIterator.next();
            SimpleFeature simpleFeature = featureJSON.readFeature(GEOJSON_MAPPER.writeValueAsString(jakcsonFeature));

            /*
             * modify period of validity entries if present, to set hours/minutes/seconds to
             * 0
             */
            Object startDate = simpleFeature.getAttribute(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
            Object endDate = simpleFeature.getAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME);
            if (startDate != null) {
                Date startDate_date = DateTimeUtil.fromISO8601UTC((String) startDate);

                simpleFeature.setAttribute(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, startDate_date);
            }
            if (endDate != null) {
                Date endDate_date = DateTimeUtil.fromISO8601UTC((String) endDate);

                simpleFeature.setAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, endDate_date);
            }

            try {
                geotoolsFeatures.add(simpleFeature);
            } catch (DecodingException ex) {
                LOG.error("Decoding failed for feature {}", simpleFeature.getID());
                LOG.debug("Failed feature decoding attributes: {}", simpleFeature.getAttributes());
            }
        }

        return new ListFeatureCollection(featureSchema, geotoolsFeatures);

    }

    private static void persistSpatialResource(SimpleFeatureType featureSchema, FeatureCollection featureCollection,
                                               DataStore postGisStore) throws IOException {
        SimpleFeatureSource featureSource = postGisStore.getFeatureSource(featureSchema.getTypeName());
        if (featureSource instanceof SimpleFeatureStore store) {
            // write
            // access!
            addFeatureCollectionToTable(featureSchema, featureCollection, store);

            LOG.info("Features should have been added to table with name {}", featureSchema.getTypeName());

            LOG.info("Start to modify the features (set periodOfValidity) in table with name {}",
                    featureSchema.getTypeName());

            LOG.info("Modification of features finished  for table with name {}", featureSchema.getTypeName());
        }
    }

    private static void addFeatureCollectionToTable(SimpleFeatureType featureSchema,
                                                    FeatureCollection featureCollection, SimpleFeatureStore store) throws IOException {
        Transaction transaction = new DefaultTransaction("Add features in Table " + featureSchema.getTypeName());
        store.setTransaction(transaction);
        try {
            store.addFeatures(featureCollection);
            transaction.commit(); // actually writes out the features in one
            // go
        } catch (Exception eek) {
            LOG.error("Error while trying to add feature to store. Rolling back transaction.", eek);
            transaction.rollback();
            throw eek;
        }

        transaction.close();
    }

    private static SimpleFeatureType enrichWithKomMonitorProperties(SimpleFeatureType featureSchema,
                                                                    DataStore dataStore, ResourceTypeEnum resourceType) throws IOException {
        SimpleFeatureTypeBuilder tb = new SimpleFeatureTypeBuilder();
        tb.setName(DatabaseHelperUtil.createUniqueTableNameForResourceType(resourceType, dataStore, ""));
        tb.setNamespaceURI(featureSchema.getName().getNamespaceURI());
        tb.setCRS(featureSchema.getCoordinateReferenceSystem());
        List<AttributeDescriptor> attributeDescriptors = featureSchema.getAttributeDescriptors();
        List<AttributeDescriptor> usableAttributeDescriptors = new ArrayList<>();
        for (AttributeDescriptor attributeDescriptor : attributeDescriptors) {
            if (!(attributeDescriptor instanceof GeometryDescriptorImpl)) {
                if (attributeDescriptor.getLocalName().equals(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME)) {
                    LOG.debug("Features contain 'fid' property, which is reserved as PK. Will use 'fid_1' as property name instead.");
                    Name name = attributeDescriptor.getName();
                    attributeDescriptor = new AttributeDescriptorImpl(
                            attributeDescriptor.getType(),
                            new NameImpl(name.getNamespaceURI(), name.getSeparator(), KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_DUPLICATE_NAME),
                            attributeDescriptor.getMinOccurs(),
                            attributeDescriptor.getMaxOccurs(),
                            attributeDescriptor.isNillable(),
                            attributeDescriptor.getDefaultValue());

                }
                usableAttributeDescriptors.add(attributeDescriptor);
            }
        }
        tb.addAll(usableAttributeDescriptors);
//		tb.setDefaultGeometry(featureSchema.getGeometryDescriptor().getLocalName());
        tb.add(featureSchema.getGeometryDescriptor().getLocalName(), Geometry.class);
        tb.setDefaultGeometry(featureSchema.getGeometryDescriptor().getLocalName());

        /*
         * add KomMonitor specific properties!
         */

        /*
         * if property already exists then insert it as DATE!!!!!! so we must update the
         * property type to Date
         */

        AttributeDescriptor attributeDescriptor_name = tb
                .get(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME);
        AttributeDescriptor attributeDescriptor_id = tb
                .get(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME);
        AttributeDescriptor attributeDescriptor_startDate = tb
                .get(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
        AttributeDescriptor attributeDescriptor_endDate = tb
                .get(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME);
        AttributeDescriptor attributeDescriptor_arisenFrom = tb
                .get(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME);

        if (attributeDescriptor_id == null) {
            tb.add(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME, String.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("StringType");
            builder.setBinding(String.class);
            builder.setNillable(false);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_id = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_id.getName(), attributeDescriptor_id.getMinOccurs(),
                    attributeDescriptor_id.getMaxOccurs(), attributeDescriptor_id.isNillable(),
                    attributeDescriptor_id.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME, attributeDescriptor_id);
        }

        if (attributeDescriptor_name == null) {
            tb.add(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME, String.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("StringType");
            builder.setBinding(String.class);
            builder.setNillable(false);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_name = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_name.getName(), attributeDescriptor_name.getMinOccurs(),
                    attributeDescriptor_name.getMaxOccurs(), attributeDescriptor_name.isNillable(),
                    attributeDescriptor_name.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME, attributeDescriptor_name);
        }

        if (attributeDescriptor_startDate == null) {
            tb.add(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, java.sql.Date.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(java.sql.Date.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_startDate = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_startDate.getName(), attributeDescriptor_startDate.getMinOccurs(),
                    attributeDescriptor_startDate.getMaxOccurs(), attributeDescriptor_startDate.isNillable(),
                    attributeDescriptor_startDate.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, attributeDescriptor_startDate);
        }

        if (attributeDescriptor_endDate == null) {
            tb.add(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, java.sql.Date.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(java.sql.Date.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_endDate = new AttributeDescriptorImpl(buildType, attributeDescriptor_endDate.getName(),
                    attributeDescriptor_endDate.getMinOccurs(), attributeDescriptor_endDate.getMaxOccurs(),
                    attributeDescriptor_endDate.isNillable(), attributeDescriptor_endDate.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, attributeDescriptor_endDate);
        }

        if (attributeDescriptor_arisenFrom == null) {
            tb.add(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, String.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(String.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_arisenFrom = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_arisenFrom.getName(), attributeDescriptor_arisenFrom.getMinOccurs(),
                    attributeDescriptor_arisenFrom.getMaxOccurs(), attributeDescriptor_arisenFrom.isNillable(),
                    attributeDescriptor_arisenFrom.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, attributeDescriptor_arisenFrom);
        }

        return tb.buildFeatureType();
    }

    private static SimpleFeatureType retypeFeatureTypeWithKomMonitorProperties(SimpleFeatureType featureSchema) {
        SimpleFeatureTypeBuilder tb = new SimpleFeatureTypeBuilder();
        tb.setName(featureSchema.getName());
        tb.setNamespaceURI(featureSchema.getName().getNamespaceURI());
        tb.setCRS(featureSchema.getCoordinateReferenceSystem());
        List<AttributeDescriptor> attributeDescriptors = featureSchema.getAttributeDescriptors();
        List<AttributeDescriptor> usableAttributeDescriptors = new ArrayList<>();
        for (AttributeDescriptor attributeDescriptor : attributeDescriptors) {
            if (!(attributeDescriptor instanceof GeometryDescriptorImpl)) {
                if (attributeDescriptor.getLocalName().equals(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME)) {
                    LOG.debug("Features contain 'fid' property, which is reserved as PK. Will use 'fid_1' as property name instead.");
                    Name name = attributeDescriptor.getName();
                    attributeDescriptor = new AttributeDescriptorImpl(
                            attributeDescriptor.getType(),
                            new NameImpl(name.getNamespaceURI(), name.getSeparator(), KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_DUPLICATE_NAME),
                            attributeDescriptor.getMinOccurs(),
                            attributeDescriptor.getMaxOccurs(),
                            attributeDescriptor.isNillable(),
                            attributeDescriptor.getDefaultValue());

                }

                usableAttributeDescriptors.add(attributeDescriptor);
            }
        }
        tb.addAll(usableAttributeDescriptors);
//		tb.setDefaultGeometry(featureSchema.getGeometryDescriptor().getLocalName());
        tb.add(featureSchema.getGeometryDescriptor().getLocalName(), Geometry.class);
        tb.setDefaultGeometry(featureSchema.getGeometryDescriptor().getLocalName());

        /*
         * add KomMonitor specific properties!
         */

        /*
         * if property already exists then insert it as DATE!!!!!! so we must update the
         * property type to Date
         */

        AttributeDescriptor attributeDescriptor_startDate = tb
                .get(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
        AttributeDescriptor attributeDescriptor_endDate = tb
                .get(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME);
        AttributeDescriptor attributeDescriptor_arisenFrom = tb
                .get(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME);
        if (attributeDescriptor_startDate == null) {
            tb.add(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, java.sql.Date.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(java.sql.Date.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_startDate = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_startDate.getName(), attributeDescriptor_startDate.getMinOccurs(),
                    attributeDescriptor_startDate.getMaxOccurs(), attributeDescriptor_startDate.isNillable(),
                    attributeDescriptor_startDate.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, attributeDescriptor_startDate);
        }

        if (attributeDescriptor_endDate == null) {
            tb.add(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, java.sql.Date.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(java.sql.Date.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_endDate = new AttributeDescriptorImpl(buildType, attributeDescriptor_endDate.getName(),
                    attributeDescriptor_endDate.getMinOccurs(), attributeDescriptor_endDate.getMaxOccurs(),
                    attributeDescriptor_endDate.isNillable(), attributeDescriptor_endDate.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, attributeDescriptor_endDate);
        }

        if (attributeDescriptor_arisenFrom == null) {
            tb.add(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, String.class);
        } else {

            AttributeTypeBuilder builder = new AttributeTypeBuilder();
            builder.setName("DateType");
            builder.setBinding(String.class);
            builder.setNillable(true);
            AttributeType buildType = builder.buildType();
            attributeDescriptor_arisenFrom = new AttributeDescriptorImpl(buildType,
                    attributeDescriptor_arisenFrom.getName(), attributeDescriptor_arisenFrom.getMinOccurs(),
                    attributeDescriptor_arisenFrom.getMaxOccurs(), attributeDescriptor_arisenFrom.isNillable(),
                    attributeDescriptor_arisenFrom.getDefaultValue());

            tb.set(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, attributeDescriptor_arisenFrom);
        }

        return tb.buildFeatureType();
    }

    public static void deleteFeatureTable(ResourceTypeEnum resourceType, String dbTableName) throws IOException {
        LOG.info("Deleting feature table {}.", dbTableName);

        DataStore store = DatabaseHelperUtil.getPostGisDataStore();

        try {
            store.removeSchema(dbTableName);

            LOG.info("Deletion of table {} was successful.", dbTableName);
        } catch (Exception e) {
            LOG.error("Error while deleting database table with name '{}'", dbTableName);
        }

        store.dispose();
    }

    public static AvailablePeriodsOfValidityType getAvailablePeriodsOfValidity(String dbTableName)
            throws IOException, SQLException {

        Connection jdbcConnection = null;
        Statement statement = null;
        ResultSet rs = null;

        AvailablePeriodsOfValidityType validityPeriods;

        try {
            jdbcConnection = DatabaseHelperUtil.getJdbcConnection();
            statement = jdbcConnection.createStatement();

            // EXAMPLE SELECT DISTINCT "validStartDate","validEndDate" FROM
            // "GEORESOURCE_10";
            rs = statement.executeQuery("SELECT DISTINCT \"" + KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME
                    + "\", \"" + KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME + "\" FROM \"" + dbTableName
                    + "\"");

            validityPeriods = new AvailablePeriodsOfValidityType();
            while (rs.next()) { // check if a result was returned
                PeriodOfValidityType period = new PeriodOfValidityType();

                Date potentialStartDate = rs.getDate(1);
                Date potentialEndDate = rs.getDate(2);
                period.setStartDate(DateTimeUtil.toLocalDate(potentialStartDate));
                if (potentialEndDate != null) {
                    period.setEndDate(DateTimeUtil.toLocalDate(potentialEndDate));
                }
                validityPeriods.add(period);
            }
            rs.close();
        } catch (Exception e) {
            handleClose(statement, jdbcConnection, rs);
            throw e;
        } finally {
            handleClose(statement, jdbcConnection, rs);
        }
        return validityPeriods;
    }

    private static void handleClose(Statement stmt, Connection conn, ResultSet rs) {
        try {
            if (stmt != null) {
                stmt.close();
            }
            if (conn != null) {
                conn.close();
            }
            if (rs != null) {
                rs.close();
            }
        } catch (Exception e) {
            LOG.error("Error while closing database resource.", e);
        }
    }

    private static void handleClose(Statement stmt, Connection conn) {
        try {
            if (stmt != null) {
                stmt.close();
            }
            if (conn != null) {
                conn.close();
            }
        } catch (Exception e) {
            LOG.error("Error while closing database resource.", e);
        }
    }



    public static FeatureCollection getAllGeoresourceFeatures(String dbTableName, DataStore dataStore, String simplifyGeometries) throws IOException {
        return getAllGeoresourceFeatures(dbTableName, dataStore, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static FeatureCollection getAllGeoresourceFeatures(String dbTableName, DataStore dataStore, String simplifyGeometries, FeatureFilter access) throws IOException {
        SimpleFeatureSource featureSource = dataStore.getFeatureSource(dbTableName);
        FeatureCollection features = featureSource.getFeatures(access.predicate());

        features = prepareReadFeatures(features, simplifyGeometries, access);

        return features;
    }

    public static String getAllFeatures(String dbTableName, String simplifyGeometries) throws Exception {
        return getAllFeatures(dbTableName, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static String getAllFeatures(String dbTableName, String simplifyGeometries, FeatureFilter access) throws Exception {
        /*
         * fetch all features from table
         *
         * then transform the featureCollection to GeoJSON! return geojsonString
         */
        LOG.info("Fetch all features for from table with name {}", dbTableName);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        FeatureCollection features = getAllGeoresourceFeatures(dbTableName, dataStore, simplifyGeometries, access);

        int validFeaturesSize = features.size();
        LOG.info("Transform {} found features to GeoJSON", validFeaturesSize);

        String geoJson;

        if (validFeaturesSize > 0 || access.restricted()) {
            FeatureJSON toGeoJSON = instantiateFeatureJSON();
            StringWriter writer = new StringWriter();
            toGeoJSON.writeFeatureCollection(features, writer);
            geoJson = writer.toString();
        } else {
            dataStore.dispose();
            throw new Exception("No valid features could be retrieved for the specified date.");
        }

        dataStore.dispose();

        return geoJson;
    }

    /** Bind the physical CRS before simplification and GeoJSON discard that information. */
    public static String getAllFeatures(String dbTableName, String simplifyGeometries, FeatureFilter access,
                                        int metadataSrid, Integer targetSrid) throws Exception {
        if (targetSrid == null) return getAllFeatures(dbTableName, simplifyGeometries, access);
        if (targetSrid != 4326 || metadataSrid <= 0) throw projectionError();
        DataStore dataStore = null;
        try {
            dataStore = DatabaseHelperUtil.getPostGisDataStore();
            SimpleFeatureSource source = dataStore.getFeatureSource(dbTableName);
            SimpleFeatureType schema = source.getSchema();
            var descriptor = schema.getGeometryDescriptor();
            if (descriptor == null) throw projectionError();
            int schemaSrid;
            try (Connection connection = DatabaseHelperUtil.getJdbcConnection();
                 var check = connection.prepareStatement("""
                         SELECT srid FROM public.geometry_columns
                         WHERE f_table_schema = 'public' AND f_table_name = ? AND f_geometry_column = ?
                         """)) {
                check.setString(1, dbTableName);
                check.setString(2, descriptor.getLocalName());
                try (var rows = check.executeQuery()) {
                    if (!rows.next()) throw projectionError();
                    schemaSrid = rows.getInt(1);
                    if (rows.next() || schemaSrid < 0 || (schemaSrid > 0 && schemaSrid != metadataSrid)) {
                        throw projectionError();
                    }
                }
            }
            // Materialize exactly the authorized read once. Neither CRS checks nor serialization
            // may reopen an unrestricted query or validate different rows from those projected.
            var authorized = new ListFeatureCollection(schema);
            boolean physicalCrsKnown = false;
            try (var features = source.getFeatures(access.predicate()).features()) {
                while (features.hasNext()) {
                    SimpleFeature feature = features.next();
                    var value = feature.getDefaultGeometry();
                    if (value != null) {
                        if (!(value instanceof Geometry geometry) || geometry.getSRID() <= 0
                                || geometry.getSRID() != metadataSrid) throw projectionError();
                        physicalCrsKnown = true;
                    }
                    authorized.add(feature);
                }
            }
            // An empty or all-null authorized result needs a physical schema binding, never
            // a CRS inferred from GeoJSON defaults, coordinate plausibility or metadata alone.
            if (!physicalCrsKnown && schemaSrid <= 0) throw projectionError();
            FeatureCollection features = prepareReadFeatures(authorized, simplifyGeometries, access);
            StringWriter writer = new StringWriter();
            instantiateFeatureJSON().writeFeatureCollection(features, writer);
            return projectAuthorizedFeatures(writer.toString(), metadataSrid, targetSrid);
        } catch (Exception failure) {
            throw projectionError();
        } finally {
            if (dataStore != null) dataStore.dispose();
        }
    }

    /** Projects already authorized output using the physical CRS verified at its read boundary. */
    public static String projectAuthorizedFeatures(String geoJson, int sourceSrid, Integer targetSrid)
            throws de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException {
        if (targetSrid == null) return geoJson;
        if (targetSrid != 4326 || sourceSrid <= 0) throw projectionError();
        try (Connection connection = DatabaseHelperUtil.getJdbcConnection()) {
            try (var check = connection.prepareStatement("SELECT count(*) FROM spatial_ref_sys WHERE srid = ? OR srid = ?")) {
                check.setInt(1, sourceSrid);
                check.setInt(2, targetSrid);
                try (var rows = check.executeQuery()) {
                    if (!rows.next() || rows.getInt(1) != (sourceSrid == targetSrid ? 1 : 2)) throw projectionError();
                }
            }
            var collection = GEOJSON_MAPPER.readTree(geoJson);
            if (!collection.isObject() || !"FeatureCollection".equals(collection.path("type").asText())
                    || !collection.path("features").isArray()) throw projectionError();
            var geometries = GEOJSON_MAPPER.createArrayNode();
            for (var feature : collection.path("features")) {
                if (!feature.isObject() || !"Feature".equals(feature.path("type").asText())
                        || !feature.has("geometry")) throw projectionError();
                geometries.add(feature.get("geometry"));
            }
            // All inputs are bound values. Ordinality keeps features, IDs and time records in their original order.
            try (var transform = connection.prepareStatement("""
                    SELECT ordinal, ST_AsGeoJSON(ST_Transform(ST_SetSRID(
                        ST_GeomFromGeoJSON(NULLIF(geometry, 'null'::jsonb)), ?), ?), 15, 0)
                    FROM jsonb_array_elements(?::jsonb) WITH ORDINALITY AS input(geometry, ordinal)
                    ORDER BY ordinal
                    """)) {
                transform.setInt(1, sourceSrid);
                transform.setInt(2, targetSrid);
                transform.setString(3, GEOJSON_MAPPER.writeValueAsString(geometries));
                try (var rows = transform.executeQuery()) {
                    int index = 0;
                    while (rows.next()) {
                        if (rows.getInt(1) != index + 1 || index >= geometries.size()) throw projectionError();
                        var feature = (com.fasterxml.jackson.databind.node.ObjectNode) collection.path("features").get(index++);
                        String geometry = rows.getString(2);
                        feature.set("geometry", geometry == null ? GEOJSON_MAPPER.nullNode() : GEOJSON_MAPPER.readTree(geometry));
                        // Source bounds no longer describe the projected geometry.
                        feature.remove("bbox");
                    }
                    if (index != geometries.size()) throw projectionError();
                }
            }
            var result = (com.fasterxml.jackson.databind.node.ObjectNode) collection;
            result.remove("bbox");
            result.set("crs", GEOJSON_MAPPER.createObjectNode().put("type", "name")
                    .set("properties", GEOJSON_MAPPER.createObjectNode().put("name", "urn:ogc:def:crs:EPSG::4326")));
            return GEOJSON_MAPPER.writeValueAsString(result);
        } catch (Exception failure) {
            // No SQL, geometry, feature IDs or database diagnostics escape this output boundary.
            throw projectionError();
        }
    }

    private static de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException projectionError() {
        return new de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException(400,
                "The requested map projection is unavailable for this spatial unit.");
    }

    public static String getAllFeatures_withoutGeometry(String dbTableName) throws Exception {
        return getAllFeatures_withoutGeometry(dbTableName, FeatureFilter.unrestricted());
    }

    public static String getAllFeatures_withoutGeometry(String dbTableName, FeatureFilter access) throws Exception {

        String allGeoresourceFeatures = getAllFeatures(dbTableName, SimplifyGeometriesEnum.ORIGINAL.toString(), access);

        return getFeaturePropertiesArray(allGeoresourceFeatures);
    }

    private static String getFeaturePropertiesArray(String geoJsonFeatures)
            throws IOException {

        SpatialFeatureDatabaseHandler.instantiateFeatureJSON();

        ObjectMapper objectMapper = GEOJSON_MAPPER;

        org.geojson.FeatureCollection featureCollection_jackson = objectMapper.readValue(geoJsonFeatures,
                org.geojson.FeatureCollection.class);

        List<org.geojson.Feature> features = featureCollection_jackson.getFeatures();

        List<Map<String, Object>> featureProperties = new ArrayList<>();

        for (org.geojson.Feature feature : features) {
            featureProperties.add(feature.getProperties());
        }

        try {
            String json = objectMapper.writeValueAsString(featureProperties);

            return json;
        } catch (IOException e) {
            LOG.error("Error while parsing Feature property array.", e);
            throw e;
        }

    }

    public static String getValidFeatures(Date date, String dbTableName, String simplifyGeometries) throws Exception {
        return getValidFeatures(date, dbTableName, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static String getValidFeatures(Date date, String dbTableName, String simplifyGeometries, FeatureFilter access) throws Exception {
        /*
         * fetch all features from table where startDate <= date and (endDate >= date ||
         * endDate = null)
         *
         * then transform the featureCollection to GeoJSON! return geojsonString
         */
        LOG.info("Fetch features for validDate {} from table with name {}", date, dbTableName);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        FeatureCollection features;

        SimpleFeatureSource featureSource = dataStore.getFeatureSource(dbTableName);
        features = fetchFeaturesForDate(featureSource, date, access);

        features = prepareReadFeatures(features, simplifyGeometries, access);

        int validFeaturesSize = features.size();
        LOG.info("Transform {} found features to GeoJSON", validFeaturesSize);

        String geoJson;

        if (validFeaturesSize > 0 || access.restricted()) {
            FeatureJSON toGeoJSON = instantiateFeatureJSON();
            StringWriter writer = new StringWriter();
            toGeoJSON.writeFeatureCollection(features, writer);
            geoJson = writer.toString();
        } else {
            dataStore.dispose();
            throw new Exception("No valid features could be retrieved for the specified date.");
        }

        dataStore.dispose();

        return geoJson;
    }

    public static String getValidFeatures_withoutGeometry(Date date, String dbTableName) throws Exception {
        return getValidFeatures_withoutGeometry(date, dbTableName, FeatureFilter.unrestricted());
    }

    public static String getValidFeatures_withoutGeometry(Date date, String dbTableName, FeatureFilter access) throws Exception {
        String validGeoresourceFeatures = getValidFeatures(date, dbTableName,
                SimplifyGeometriesEnum.ORIGINAL.toString(), access);

        return getFeaturePropertiesArray(validGeoresourceFeatures);
    }

    private static FeatureCollection fetchFeaturesForDate(SimpleFeatureSource featureSource, Date date)
            throws CQLException, IOException {
        return fetchFeaturesForDate(featureSource, date, FeatureFilter.unrestricted());
    }

    /** Authorized dated rows before date/geometry conversion and fid de-duplication. */
    public static FeatureCollection fetchFeaturesForDate(SimpleFeatureSource featureSource, Date date, FeatureFilter access)
            throws CQLException, IOException {
        // fetch all features from table where startDate <= date and (endDate >=
        // date || endDate = null)

        LocalDate dateWithoutTime = DateTimeUtil.toLocalDate(date);

        FilterFactory ff = new FilterFactoryImpl();
        //
        // ff.before(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME,
        // date);ExpressionF
        // String iso8601utc = DateTimeUtil.toISO8601UTC(date);
        // System.out.println(iso8601utc);

//		Instant temporalInstant = new DefaultInstant(new DefaultPosition(date));

        // Simple check if property is after provided temporal instant
        Filter endDateAfterOrEqual = ff.greaterOrEqual(
                ff.property(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME), ff.literal(dateWithoutTime));
        Filter endDateNull = CQL.toFilter(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME + " is null");
        Filter startDateBeforeOrEqual = ff.lessOrEqual(
                ff.property(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME), ff.literal(dateWithoutTime));

        Or endDateNullOrAfter = ff.or(endDateNull, endDateAfterOrEqual);

        And andFilter = ff.and(startDateBeforeOrEqual, endDateNullOrAfter);

        return featureSource.getFeatures(access.and(andFilter));
    }

    public static void updateGeoresourceFeatures(GeoresourcePUTInputType featureData, String dbTableName)
            throws Exception {

        PeriodOfValidityType periodOfValidity = featureData.getPeriodOfValidity();
        String geoJsonString = featureData.getGeoJsonString();
        Boolean isPartialUpdate = featureData.getIsPartialUpdate();

        LOG.info("Start Georesource update");
        updateSpatialFeatureTable(dbTableName, periodOfValidity, geoJsonString, isPartialUpdate);
    }

    public static void updateSpatialUnitFeatures(SpatialUnitPUTInputType featureData, String dbTableName)
            throws Exception {

        PeriodOfValidityType periodOfValidity = featureData.getPeriodOfValidity();
        String geoJsonString = featureData.getGeoJsonString();
        Boolean isPartialUpdate = featureData.getIsPartialUpdate();

        updateSpatialFeatureTable(dbTableName, periodOfValidity, geoJsonString, isPartialUpdate);
    }

    private static void updateSpatialFeatureTable(String dbTableName, PeriodOfValidityType periodOfValidity,
                                                  String geoJsonString, Boolean isPartialUpdate) throws Exception {
        /*
         * idea: check all features from input:
         *
         * if (feature exists in db with the same geometry and identical property
         * values), then only update the validity period else (feature does not exist at
         * all or has different geometry or different property values) then if (only
         * geometry/propeties changed, id remains) then insert as new feature and set
         * validity period end date for the OLD feature else (completely new feature
         * with new id) then insert as new feature
         *
         * arisenFrom will be implemented as parameter within geoJSON dataset. Hence, no
         * geometric operations are required for now
         */

        LOG.info("Updating feature table {}.", dbTableName);

        numberOfModifiedEntries = 0;
        numberOfInsertedEntries = 0;
        numberOfEntriesMarkedAsOutdated = 0;
        inputFeaturesHaveArisonFromAttribute = false;
        ADDITIONAL_PROPERTIES_WERE_SET = false;
        MISSING_PROPERTIES_DETECTED = false;

        Date startDate_new = DateTimeUtil.fromLocalDate(periodOfValidity.getStartDate());
        Date endDate_new = null;
        if (periodOfValidity.getEndDate() != null)
            endDate_new = DateTimeUtil.fromLocalDate(periodOfValidity.getEndDate());

        FilterFactory ff = new FilterFactoryImpl();

        LOG.info("read input feature collection schema");

        FeatureJSON featureJSON = instantiateFeatureJSON();
        SimpleFeatureType inputFeatureSchema = featureJSON.readFeatureCollectionSchema(geoJsonString, false);

        LOG.info("parse feature collection as jackson collection");

        org.geojson.FeatureCollection inputFeatureCollection_jackson = GEOJSON_MAPPER.readValue(geoJsonString,
                org.geojson.FeatureCollection.class);

        LOG.info("to geotools collection");
        FeatureCollection inputFeatureCollection = toGeoToolsFeatureCollection(inputFeatureCollection_jackson,
                inputFeatureSchema);

        List<SimpleFeature> newFeaturesToBeAdded = new ArrayList<>();

        if (inputFeatureSchema.getDescriptor(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME) != null)
            inputFeaturesHaveArisonFromAttribute = true;

        handleUpdateProcess(dbTableName, startDate_new, endDate_new, ff, inputFeatureSchema, inputFeatureCollection,
                newFeaturesToBeAdded, isPartialUpdate);

        LOG.info("run vacuum analyse");
        DatabaseHelperUtil.runVacuumAnalyse(dbTableName);

        LOG.info(
                "Update of feature table {} was successful. Modified {} entries. Added {} new entries. Marked {} entries as outdated.",
                dbTableName, numberOfModifiedEntries, numberOfInsertedEntries, numberOfEntriesMarkedAsOutdated);
    }

    public static FeatureJSON instantiateFeatureJSON() {
        GeometryJSON geometryJSON = new GeometryJSON(
                KomMonitorFeaturePropertyConstants.NUMBER_OF_DECIMALS_FOR_GEOJSON_OUTPUT);

        return new FeatureJSON(geometryJSON);
    }

    private static void handleUpdateProcess(String dbTableName, Date startDate_new, Date endDate_new, FilterFactory ff,
                                            SimpleFeatureType inputFeatureSchema, FeatureCollection inputFeatureCollection,
                                            List<SimpleFeature> newFeaturesToBeAdded, Boolean isPartialUpdate) throws Exception {

        DataStore store = DatabaseHelperUtil.getPostGisDataStore();
        SimpleFeatureSource featureSource = store.getFeatureSource(dbTableName);

        // ensure that submitted inputFeatureCollection contains KomMonitor relevant
        // properties (periodOfValidity and arisenFrom)
        // add them here otherwise!
        inputFeatureSchema = retypeFeatureTypeWithKomMonitorProperties(inputFeatureSchema);
        inputFeatureCollection = retypeFeatureCollectionWithKomMonitorPropertiesIfNecessary(inputFeatureSchema,
                inputFeatureCollection, startDate_new, endDate_new);

        if (featureSource instanceof SimpleFeatureStore) {

            LOG.info("compare schemas");
            SimpleFeatureType dbSchema = featureSource.getSchema();
            compareSchemas(inputFeatureSchema, dbSchema, dbTableName);

            // reretrieve feature source if new properties were added
            if (ADDITIONAL_PROPERTIES_WERE_SET) {
                store.dispose();
                store = DatabaseHelperUtil.getPostGisDataStore();
                featureSource = store.getFeatureSource(dbTableName);
                featureSource.getSchema();
            }

            SimpleFeatureStore sfStore = (SimpleFeatureStore) featureSource; // write
            // access!
            SimpleFeatureCollection dbFeatures = featureSource.getFeatures();

            /*
             * check all dbEntries, if they might have to be assigned with a new endDate in
             * case they are no longer present in the inputFeatures
             */

            if (!isPartialUpdate) {
                LOG.info("Start compare db features to input features");
                compareDbFeaturesToInputFeatures(dbTableName, startDate_new, endDate_new, ff, inputFeatureCollection,
                        newFeaturesToBeAdded, dbFeatures, sfStore);
            }

            LOG.info("Start compare input features to db features");
            compareInputFeaturesToDbFeatures(dbTableName, startDate_new, endDate_new, ff, inputFeatureSchema,
                    inputFeatureCollection, newFeaturesToBeAdded, dbFeatures, sfStore);
        }
        store.dispose();
    }

    private static FeatureCollection retypeFeatureCollectionWithKomMonitorPropertiesIfNecessary(
            SimpleFeatureType targetSchema, FeatureCollection inputFeatureCollection, Date startDate_new,
            Date endDate_new) {

        SimpleFeatureCollection simpleFeatureCollection = (SimpleFeatureCollection) inputFeatureCollection;
        SimpleFeatureIterator featureIterator = simpleFeatureCollection.features();

        ArrayList<SimpleFeature> retypedFeaturesList = new ArrayList<>();

        while (featureIterator.hasNext()) {
            SimpleFeature feature = featureIterator.next();
            Property fid_property = feature.getProperty(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME);

            feature = reTypeFeature(feature, targetSchema);

            if (feature.getAttribute(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME) == null) {
                feature.setAttribute(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, startDate_new);
            }
            if (feature.getAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME) == null) {
                feature.setAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, endDate_new);
            }
            if (fid_property != null) {
                feature.setAttribute(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_DUPLICATE_NAME, fid_property.getValue());
            }

            retypedFeaturesList.add(feature);
        }

        featureIterator.close();

        return new ListFeatureCollection(targetSchema, retypedFeaturesList);
    }

    private static void compareSchemas(SimpleFeatureType inputFeatureSchema, SimpleFeatureType dbSchema,
                                       String dbTableName) throws SQLException, IOException {
        /*
         * Compare input schema to DB schema
         *
         * if input schema contains any property, that is not within db schema, then add
         * that property to DB schema (enrich feature table with new column)
         *
         * only inspect those properties that are not required by KomMonitor
         */

        List<AttributeDescriptor> inputAttributeDescriptors_original = inputFeatureSchema.getAttributeDescriptors();
        List<AttributeDescriptor> dbAttributeDescriptors_original = dbSchema.getAttributeDescriptors();

        List<AttributeDescriptor> inputAttributeDescriptors = new ArrayList<>();
        List<AttributeDescriptor> dbAttributeDescriptors = new ArrayList<>();

        // remove KomMonitor related properties prior to inspection
        for (AttributeDescriptor dbAttributeDescriptor : dbAttributeDescriptors_original) {
            if (!isKomMonitorAttributeDescriptor(dbAttributeDescriptor)) {
                dbAttributeDescriptors.add(dbAttributeDescriptor);
            }
        }

        for (AttributeDescriptor inputAttributeDescriptor : inputAttributeDescriptors_original) {
            if (!isKomMonitorAttributeDescriptor(inputAttributeDescriptor)) {
                inputAttributeDescriptors.add(inputAttributeDescriptor);
            }
        }

        int numberOfVerifiedDbProperties = 0;

        List<AttributeDescriptor> newProperties = new ArrayList<>();

        for (AttributeDescriptor inputAttributeDesc : inputAttributeDescriptors) {
            boolean dbTableContainsProperty = false;
            for (AttributeDescriptor dbAttributeDesc : dbAttributeDescriptors) {
                if (inputAttributeDesc.getName().equals(dbAttributeDesc.getName())) {
                    dbTableContainsProperty = true;
                    // to clarify at the end, whether all db properties are
                    // still present in inputFeatures schema
                    numberOfVerifiedDbProperties++;
                    break;
                }
            }

            if (!dbTableContainsProperty) {
                ADDITIONAL_PROPERTIES_WERE_SET = true;
                newProperties.add(inputAttributeDesc);
            }
        }

        if (numberOfVerifiedDbProperties < dbAttributeDescriptors.size()) {
            // check if the
            // obviously the inputFeatures do not have all previously defined
            // attributes
            MISSING_PROPERTIES_DETECTED = true;
        }

        // update schema in db to ensure all new columns are created
        if (ADDITIONAL_PROPERTIES_WERE_SET) {
            appendNewPropertyColumnsInDbTable(dbTableName, newProperties);
        }
    }

    private static boolean isKomMonitorAttributeDescriptor(AttributeDescriptor attributeDescriptor) {
        String name = attributeDescriptor.getName().toString();

        return name.equals(KomMonitorFeaturePropertyConstants.GEOMETRY_COLUMN_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME)
                || name.equals(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
    }

    private static void appendNewPropertyColumnsInDbTable(String dbTableName, List<AttributeDescriptor> newProperties)
            throws IOException, SQLException {

        Connection jdbcConnection = null;
        Statement statement = null;

        try {
            // establish JDBC connection
            jdbcConnection = DatabaseHelperUtil.getJdbcConnection();
            statement = jdbcConnection.createStatement();

            StringBuilder builder = new StringBuilder();

            builder.append("ALTER TABLE \"").append(dbTableName).append("\" ");

            Iterator<AttributeDescriptor> iterator = newProperties.iterator();

            while (iterator.hasNext()) {
                AttributeDescriptor property = iterator.next();

                // use dataType varchar, to import new columns as string
                builder.append("ADD COLUMN \"").append(property.getName()).append("\" varchar");

                if (iterator.hasNext()) {
                    builder.append(", ");
                } else {
                    builder.append(";");
                }
            }

            String alterTableCommand = builder.toString();

            LOG.info("Send following ALTER TABLE command to database: " + alterTableCommand);

            // TODO check if works
            statement.executeUpdate(alterTableCommand);
        } catch (Exception e) {
            handleClose(statement, jdbcConnection);
            throw e;
        } finally {
            handleClose(statement, jdbcConnection);
        }
    }

    private static void compareDbFeaturesToInputFeatures(String dbTableName, Date startDate_new, Date endDate_new,
                                                         FilterFactory ff, FeatureCollection inputFeatureCollection, List<SimpleFeature> newFeaturesToBeAdded,
                                                         SimpleFeatureCollection dbFeatures, SimpleFeatureStore sfStore) throws Exception {
        DefaultTransaction transaction = new DefaultTransaction(
                "Compare database features to inputFeatures and mark database features as outdated that are not valid anymore in Table "
                        + dbTableName);
        sfStore.setTransaction(transaction);
        try {

            /*
             * now compare each of the database features with the inputFeatures
             *
             * identify those database features, that are not within input features
             *
             * compare their starting dates and end dates
             *
             * only investigate features whose starting date lies within the time period of
             * the input features
             *
             * because
             *
             * if db feature is another time period (historical or future) then it is
             * irrelevant for the target time period of input features
             *
             * but if db feature with a starting date within time period of input feature is
             * found that is no longer within input collection then we must remove it from
             * db!
             *
             * --> always expect full datasets!!!!
             *
             * --> except: isPartialUpdate is set to true --> then leave critival values in
             * DB
             */

            FeatureIterator<SimpleFeature> dbFeaturesIterator = dbFeatures.features();

            while (dbFeaturesIterator.hasNext()) {
                Feature dbFeature = dbFeaturesIterator.next();

                Property dbFeatureIdProperty = dbFeature
                        .getProperty(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME);
                if (dbFeatureIdProperty != null) {
                    Object dbFeatureIdValue = dbFeatureIdProperty.getValue();
                    if (!dbFeatureIdIsWithinInputFeatures(String.valueOf(dbFeatureIdValue), inputFeatureCollection)) {

                        // compare db feature start date to input time period
                        boolean dbFeatureIsWithinInputTimePeriod = false;
                        Date dbFeatureStartDate = (Date) dbFeature
                                .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
                        Date dbFeatureEndDate = (Date) dbFeature
                                .getProperty(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME).getValue();

                        if (dbFeatureStartDate.equals(startDate_new) || dbFeatureStartDate.after(startDate_new)) {
                            // if no endDate was specified
                            if (endDate_new == null) {
                                dbFeatureIsWithinInputTimePeriod = true;
                            } else if (dbFeatureStartDate.before(endDate_new)) {
                                dbFeatureIsWithinInputTimePeriod = true;
                            }

                            if (dbFeatureIsWithinInputTimePeriod) {
                                // delete the feature from db as it is no longer present
                                // in the updated input feature collection for the
                                // target
                                // time period
                                Filter filterForDbFeatureId = createFilterForUniqueFeatureId(ff, dbFeature);
                                sfStore.removeFeatures(filterForDbFeatureId);
                            }
                        }

                        /*
                         * now check if there is any db feature not included in the input feature set
                         * whose startDate is before the inputTimePeriod! those we must check if their
                         * end date has to be adjusted to the new startDate
                         */
                        else if (dbFeatureStartDate.before(startDate_new)) {
                            if (dbFeatureEndDate == null || dbFeatureEndDate.after(startDate_new)) {
                                Filter filterForDbFeatureId = createFilterForUniqueFeatureId(ff, dbFeature);
                                sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                                        DateTimeUtil.getDateMinusOneDay(startDate_new), filterForDbFeatureId);
                                numberOfEntriesMarkedAsOutdated++;
                            }
                        }
                    }
                }

            }

            dbFeaturesIterator.close();

            transaction.commit(); // actually writes out the features in one
            // go
            transaction.close();
        } catch (Exception eek) {
            transaction.rollback();
            LOG.error("An error occured while updating the feature table with name '" + dbTableName
                    + "'. Update failed. Error message is: '" + eek.getMessage() + "'");
            throw new Exception("An error occured while updating the feature table with name '" + dbTableName
                    + "'. Update failed. Error message is: '" + eek.getMessage() + "'");
        }
    }

    private static boolean dbFeatureIdIsWithinInputFeatures(String dbFeatureId,
                                                            FeatureCollection inputFeatureCollection) {
        boolean exists = false;

        FeatureIterator inputFeatureIterator = inputFeatureCollection.features();

        while (inputFeatureIterator.hasNext()) {
            Feature inputFeature = inputFeatureIterator.next();
            String inputFeatureId = String.valueOf(inputFeature
                    .getProperty(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME).getValue());

            if (inputFeatureId.equals(dbFeatureId)) {
                inputFeatureIterator.close();
                return true;
            }
        }
        return exists;
    }

    private static void compareInputFeaturesToDbFeatures(String dbTableName, Date startDate_new, Date endDate_new,
                                                         FilterFactory ff, SimpleFeatureType inputFeatureSchema, FeatureCollection inputFeatureCollection,
                                                         List<SimpleFeature> newFeaturesToBeAdded, SimpleFeatureCollection dbFeatures, SimpleFeatureStore sfStore)
            throws Exception {
        DefaultTransaction transaction = new DefaultTransaction(
                "Compare inputFeatures to database features and modify database features where necessary in Table "
                        + dbTableName);
        sfStore.setTransaction(transaction);
        try {

            /*
             * now compare each of the input features with the dbFeatures
             *
             * modify elements of dbFeatures, if necessary and then replace db content with
             * modified features
             *
             * collect completetly new features separately in order to add them and
             * initialize their KomMonitor field in a second step
             */

            FeatureIterator inputFeaturesIterator = inputFeatureCollection.features();

            while (inputFeaturesIterator.hasNext()) {
                compareInputFeatureToDbFeatures(startDate_new, endDate_new, ff, newFeaturesToBeAdded, sfStore,
                        dbFeatures, inputFeaturesIterator);
            }

            inputFeaturesIterator.close();

            LOG.info("insert new features");

            /*
             * now deal with the completely new features and add them all to db
             *
             * they will have initial validStartDate = null, validEndDate = null hence we
             * have to modify this properties according to the input data
             */
            insertNewFeatures(startDate_new, endDate_new, ff, inputFeatureSchema, newFeaturesToBeAdded, sfStore);

            transaction.commit(); // actually writes out the features in one
            // go
            transaction.close();
        } catch (Exception eek) {
            transaction.rollback();
            LOG.error("An error occured while updating the feature table with name '" + dbTableName
                    + "'. Update failed. Error message is: '" + eek.getMessage() + "'");
            throw new Exception("An error occured while updating the feature table with name '" + dbTableName
                    + "'. Update failed. Error message is: '" + eek.getMessage() + "'");
        }
    }

    private static void insertNewFeatures(Date startDate_new, Date endDate_new, FilterFactory ff,
                                          SimpleFeatureType inputFeatureSchema, List<SimpleFeature> newFeaturesToBeAdded, SimpleFeatureStore sfStore)
            throws IOException {

        SimpleFeatureCollection collection = new ListFeatureCollection(inputFeatureSchema, newFeaturesToBeAdded);

        sfStore.addFeatures(collection);
        numberOfInsertedEntries = newFeaturesToBeAdded.size();
    }

    private static void compareInputFeatureToDbFeatures(Date startDate_new, Date endDate_new, FilterFactory ff,
                                                        List<SimpleFeature> newFeaturesToBeAdded, SimpleFeatureStore sfStore, SimpleFeatureCollection dbFeatures,
                                                        FeatureIterator inputFeaturesIterator) throws IOException {

        /*
         *
         * (how to ensure that there is always exactly one valid entry for each point in
         * time?) - endDate can only be null once - always sort all dbEntries according
         * to startTime, then identify where the inut feature is located and decide what
         * to do - if is most actual --> easy set as new most current, set endDate for
         * old feature - if it most former --> easy set as new most former, endDate (if
         * not present) cannot be further as the one of first dbEntry - if it is in the
         * middle --> if = any startDate --> modify that entry but take care of endDate
         * wjhich must only be as far as the next entry - if it is in the middle --> if
         * != any startDate --> new entry but take care of endDates of former and later
         * feature (adjust endDates and startDates if required)
         */

        Feature inputFeature = inputFeaturesIterator.next();

        List<Feature> correspondingDbFeatures = findCorrespondingDbFeaturesById(inputFeature, dbFeatures);

        if (!correspondingDbFeatures.isEmpty()) {
            // compare geometries, attributes and period of validty
            compareFeatures(startDate_new, endDate_new, ff, newFeaturesToBeAdded, sfStore, inputFeature,
                    correspondingDbFeatures);
        } else {
            /*
             * no corresponding db feature entry has been found. hence this feature is
             * completely new
             */
            newFeaturesToBeAdded.add((SimpleFeature) inputFeature);
        }
    }

    private static void compareFeatures(Date startDate_new, Date endDate_new, FilterFactory ff,
                                        List<SimpleFeature> newFeaturesToBeAdded, SimpleFeatureStore sfStore, Feature inputFeature,
                                        List<Feature> correspondingDbFeatures) throws IOException {

        /*
         *
         * (how to ensure that there is always exactly one valid entry for each point in
         * time?) - endDate can only be null once - always sort all dbEntries according
         * to startTime, then identify where the inut feature is located and decide what
         * to do - if is most actual --> easy set as new most current, set endDate for
         * old feature - if it most former --> easy set as new most former, endDate (if
         * not present) cannot be further as the one of first dbEntry - if it is in the
         * middle --> if = any startDate --> modify that entry but take care of endDate
         * wjhich must only be as far as the next entry - if it is in the middle --> if
         * != any startDate --> new entry but take care of endDates of former and later
         * feature (adjust endDates and startDates if required)
         */

        Date startDateInputFeature = null;
        Date endDateInputFeature = null;

        Property startDateProperty = inputFeature.getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
        boolean hasValidStartDateProperty = startDateProperty != null;
        if (hasValidStartDateProperty) {
            PropertyType type = startDateProperty.getType();
            Object startDateProperyValue = startDateProperty.getValue();
            if (startDateProperyValue instanceof String) {
                startDateInputFeature = DateTimeUtil.fromISO8601UTC((String) startDateProperyValue);

            } else if (startDateProperyValue instanceof Date) {
                startDateInputFeature = (Date) startDateProperyValue;
            } else {
                startDateInputFeature = (Date) startDateProperyValue;
            }
        }
        Property endDateProperty = inputFeature.getProperty(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME);
        boolean hasValidEndDateProperty = endDateProperty != null;
        if (hasValidEndDateProperty) {
            PropertyType type = endDateProperty.getType();
            Object endDateProperyValue = endDateProperty.getValue();
            if (endDateProperyValue instanceof String) {
                endDateInputFeature = DateTimeUtil.fromISO8601UTC((String) endDateProperyValue);

            } else if (endDateProperyValue instanceof Date) {
                endDateInputFeature = (Date) endDateProperyValue;
            } else {
                endDateInputFeature = (Date) endDateProperyValue;
            }
        }

        if (!hasValidEndDateProperty || !hasValidStartDateProperty) {
            inputFeature = reTypeFeatureToIncludeMissingKomMonitorProperties(inputFeature);
        }

        if (startDateInputFeature == null) {
            startDateInputFeature = startDate_new;

            ((SimpleFeature) inputFeature).setAttribute(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME,
                    startDateInputFeature);
        }
        if (endDateInputFeature == null) {
            endDateInputFeature = endDate_new;
            ((SimpleFeature) inputFeature).setAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                    endDateInputFeature);
        }

        // sort db features according to startDate ascending
        correspondingDbFeatures.sort((feat1, feat2) -> {
            Object startDate_feat1_object = feat1
                    .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
            Object startDate_feat2_object = feat2
                    .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
            return ((Date) startDate_feat1_object).compareTo((Date) startDate_feat2_object);
        });

        Feature latestDbFeature = correspondingDbFeatures.get(correspondingDbFeatures.size() - 1);
        Feature earliestDbFeature = correspondingDbFeatures.get(0);
        Date latestStartDateOfDBFeatures = (Date) latestDbFeature
                .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
        Date earliestStartDateOfDBFeatures = (Date) earliestDbFeature
                .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();

        // check against latest feature
        if (startDateInputFeature.after(latestStartDateOfDBFeatures)) {

            // compare geometry and properties
            // if same geometry and same properties then simply update the DB
            // feature to new endDate

            // if other geometry or other property values (or new properties)
            // then insert as new feature
            Filter filterForDbFeatureId = createFilterForUniqueFeatureId(ff, latestDbFeature);

            if (hasSameGeometry(inputFeature, latestDbFeature) && hasSameProperties(inputFeature, latestDbFeature)) {
                sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, endDateInputFeature,
                        filterForDbFeatureId);
                numberOfModifiedEntries++;
            } else {
                // modify endDate of dbFeature to new start date
                sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                        DateTimeUtil.getDateMinusOneDay(startDateInputFeature), filterForDbFeatureId);
                numberOfModifiedEntries++;
                numberOfEntriesMarkedAsOutdated++;
                newFeaturesToBeAdded.add((SimpleFeature) inputFeature);
            }
        }
        // check against earliest feature
        else if (startDateInputFeature.before(earliestStartDateOfDBFeatures)) {
            // compare geometry and properties
            // if same geometry and same properties then simply update the DB
            // feature to new startDate

            // if other geometry or other property values (or new properties)
            // then insert as new feature
            Filter filterForDbFeatureId = createFilterForUniqueFeatureId(ff, earliestDbFeature);

            if (hasSameGeometry(inputFeature, earliestDbFeature)
                    && hasSameProperties(inputFeature, earliestDbFeature)) {
                sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, startDateInputFeature,
                        filterForDbFeatureId);
                numberOfModifiedEntries++;
            } else {
                // if endDate of input feature is unset or after startDate of
                // dbFeature then use startDate of dbFeature as new endDate
                if (endDateInputFeature == null || endDateInputFeature.after(earliestStartDateOfDBFeatures)) {
                    ((SimpleFeature) inputFeature).setAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                            DateTimeUtil.getDateMinusOneDay(earliestStartDateOfDBFeatures));
                }
                newFeaturesToBeAdded.add((SimpleFeature) inputFeature);
            }
        }
        // must be somewhere in the middle along the timeline so there are
        // previous and later feature
        else {
            int indexOfPreviousDbFeature = -1;
            int indexOfLaterDbFeature = -1;
            int indexOfDbFeatureWithEqualStartDate = -1;

            for (int i = 0; i < correspondingDbFeatures.size(); i++) {
                Feature dbFeature = correspondingDbFeatures.get(i);
                Date dbFeatureStartDate = (Date) dbFeature
                        .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();

                // find the first dbFeature whose start date is equal to input
                // feature start date
                // or is after input features start date
                if (startDateInputFeature.equals(dbFeatureStartDate)) {
                    indexOfDbFeatureWithEqualStartDate = i;
                    break;
                }
                if (startDateInputFeature.before(dbFeatureStartDate)) {
                    indexOfLaterDbFeature = i;
                    indexOfPreviousDbFeature = i - 1;
                    break;
                }
            }

            if (indexOfDbFeatureWithEqualStartDate >= 0) {
                // perform an update of an existing db feature
                // make sanity checks on end date
                Feature dbFeatureToModify = correspondingDbFeatures.get(indexOfDbFeatureWithEqualStartDate);
                Filter filterForDbFeatureId = createFilterForUniqueFeatureId(ff, dbFeatureToModify);

                // sanity check on endDate
                // only if there is a subsequent feature
                if (correspondingDbFeatures.size() > (indexOfDbFeatureWithEqualStartDate + 1)) {
                    Date startDateOfNextDbFeature = (Date) correspondingDbFeatures
                            .get(indexOfDbFeatureWithEqualStartDate + 1)
                            .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
                    if (endDateInputFeature == null || endDateInputFeature.after(startDateOfNextDbFeature)) {
                        endDateInputFeature = startDateOfNextDbFeature;
                    }
                }

                if (hasSameGeometry(inputFeature, dbFeatureToModify)
                        && hasSameProperties(inputFeature, dbFeatureToModify)) {
                    sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, endDateInputFeature,
                            filterForDbFeatureId);
                } else {
                    // only if there is a subsequent feature
                    if (correspondingDbFeatures.size() > (indexOfDbFeatureWithEqualStartDate + 1)) {
                        Date startDateOfNextDbFeature = (Date) correspondingDbFeatures
                                .get(indexOfDbFeatureWithEqualStartDate + 1)
                                .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
                        ((SimpleFeature) inputFeature).setAttribute(
                                KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                                DateTimeUtil.getDateMinusOneDay(startDateOfNextDbFeature));
                    }
                    // modify each property

                    Collection<Property> properties = inputFeature.getProperties();

                    for (Property property : properties) {
                        sfStore.modifyFeatures(property.getName(), property.getValue(), filterForDbFeatureId);
                    }
                }
                numberOfModifiedEntries++;

            } else {
                Feature previousDbFeature = correspondingDbFeatures.get(indexOfPreviousDbFeature);
                Feature laterDbFeature = correspondingDbFeatures.get(indexOfLaterDbFeature);
                Filter filterForPreviousDbFeatureId = createFilterForUniqueFeatureId(ff, previousDbFeature);
                Filter filterForLaterDbFeatureId = createFilterForUniqueFeatureId(ff, laterDbFeature);

                Date previousDbFeatureEndDate = (Date) previousDbFeature
                        .getProperty(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME).getValue();
                Date laterDbFeatureStartDate = (Date) laterDbFeature
                        .getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME).getValue();
                Date laterDbFeatureEndDate = (Date) laterDbFeature
                        .getProperty(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME).getValue();

                // if end date overlaps with later start date then cut if off at
                // later start date
                if (endDateInputFeature.after(laterDbFeatureStartDate)) {
                    endDateInputFeature = laterDbFeatureStartDate;
                    ((SimpleFeature) inputFeature).setAttribute(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                            DateTimeUtil.getDateMinusOneDay(laterDbFeatureStartDate));
                }
                // it is a new feature insertion in the middle

                // now we know the neighbour features.
                // compare geometry and attributes to them

                // if equal then we might just update the timestamps of the
                // surrounding features

                // if not equqal, then insert as new feature and adjust
                // surrounding features

                boolean isSameGeomAndProperties_previousFeature = hasSameGeometry(inputFeature, previousDbFeature)
                        && hasSameProperties(inputFeature, previousDbFeature);
                boolean isSameGeomAndProperties_laterFeature = hasSameGeometry(inputFeature, laterDbFeature)
                        && hasSameProperties(inputFeature, laterDbFeature);

                // geom and properties are equal to both surrounding features
                if (isSameGeomAndProperties_previousFeature) {
                    // make timeLine fitting for input object
                    sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, endDateInputFeature,
                            filterForPreviousDbFeatureId);
                    numberOfModifiedEntries++;
                }
                if (isSameGeomAndProperties_laterFeature) {
                    // make timeLine fitting for input object
                    sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME,
                            DateTimeUtil.getDatePlusOneDay(endDateInputFeature), filterForLaterDbFeatureId);
                    numberOfModifiedEntries++;
                }

                // geom and props are not equal
                if (!isSameGeomAndProperties_previousFeature || !isSameGeomAndProperties_laterFeature) {
                    // insert as new feature
                    // adjust timeline of the others
                    sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME,
                            DateTimeUtil.getDateMinusOneDay(startDateInputFeature), filterForPreviousDbFeatureId);
                    numberOfModifiedEntries++;
                    sfStore.modifyFeatures(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME,
                            DateTimeUtil.getDatePlusOneDay(endDateInputFeature), filterForLaterDbFeatureId);
                    numberOfModifiedEntries++;

                    newFeaturesToBeAdded.add((SimpleFeature) inputFeature);
                    numberOfInsertedEntries++;
                }
            }
        }
    }

    private static Feature reTypeFeatureToIncludeMissingKomMonitorProperties(Feature inputFeature) {
        SimpleFeatureType featureType = ((SimpleFeature) inputFeature).getFeatureType();
        SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
        builder.setName(featureType.getName());
        builder.setNamespaceURI(featureType.getName().getNamespaceURI());
        builder.setCRS(featureType.getCoordinateReferenceSystem());
        builder.addAll(featureType.getAttributeDescriptors());
        builder.setDefaultGeometry(featureType.getGeometryDescriptor().getLocalName());

        AttributeDescriptor attributeDescriptor_startDate = builder
                .get(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME);
        AttributeDescriptor attributeDescriptor_endDate = builder
                .get(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME);
        AttributeDescriptor attributeDescriptor_arisenFrom = builder
                .get(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME);
        if (attributeDescriptor_startDate == null) {
            builder.add(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, Date.class);
        }
        if (attributeDescriptor_endDate == null) {
            builder.add(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, Date.class);
        }
        if (attributeDescriptor_arisenFrom == null) {
            builder.add(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, String.class);
        }

        SimpleFeatureType newFeatureType = builder.buildFeatureType();

        inputFeature = DataUtilities.reType(newFeatureType, (SimpleFeature) inputFeature);
        return inputFeature;
    }

    private static SimpleFeature reTypeFeature(Feature inputFeature, SimpleFeatureType targetSchema) {
        SimpleFeature simpleFeature = (SimpleFeature) inputFeature;
        simpleFeature = DataUtilities.reType(targetSchema, simpleFeature);
        return simpleFeature;
    }

    private static boolean hasSameProperties(Feature inputFeature, Feature dbFeature) {
        // check properties and propety values

        // input feature might contain new properties

        // ADDITIONAL_PROPERTIES_WERE_SET is set in compareSchemas()
        if (ADDITIONAL_PROPERTIES_WERE_SET || MISSING_PROPERTIES_DETECTED)
            return false;
        else {
            Collection<Property> inputProperties = inputFeature.getProperties();
            Collection<Property> dbProperties = dbFeature.getProperties();

            for (Property dbProperty : dbProperties) {
                // do not compare star and end date as they might be encoded
                // differently
                if (!dbProperty.getName().toString()
                        .equalsIgnoreCase(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME)
                        && !dbProperty.getName().toString()
                        .equalsIgnoreCase(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME)
                        && !dbProperty.getName().toString()
                        .equalsIgnoreCase(KomMonitorFeaturePropertyConstants.GEOMETRY_COLUMN_NAME)
                        && !dbProperty.getName().toString()
                        .equalsIgnoreCase(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME)
                        && !dbProperty.getName().toString()
                        .equalsIgnoreCase(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME)) {
                    for (Property inputProperty : inputProperties) {
                        if (dbProperty.getName().equals(inputProperty.getName())) {
                            if (dbProperty.getValue() != null
                                    && !dbProperty.getValue().equals(inputProperty.getValue())) {
                                return false;
                            }
                        }
                    }
                }

            }
        }

        // if code reaches this then assume that all properties were identical
        return true;
    }

    private static boolean hasSameGeometry(Feature inputFeature, Feature dbFeature) {
        Geometry dbGeometry = (Geometry) dbFeature.getDefaultGeometryProperty().getValue();
        Geometry inputGeometry = (Geometry) inputFeature.getDefaultGeometryProperty().getValue();

        if (dbGeometry == null || inputGeometry == null) {
            return dbGeometry == inputGeometry;
        }

        // 6 decimals precision for WGS 84 (approx. 0.11m)
        GeometryPrecisionReducer reducer = getGeometryPrecisionReducer();

        try {
            Geometry reducedDb = reducer.reduce(dbGeometry);
            Geometry reducedInput = reducer.reduce(inputGeometry);

            // compare using topological equality
            return reducedDb.equalsTopo(reducedInput);
        } catch (Exception e) {
            Property idProp = dbFeature.getProperty("ID");
            String idValue = "UNKNOWN";
            if (idProp != null && idProp.getValue() instanceof String value) {
                idValue = value;
            }
            LOG.error("Geometry comparison failed for Feature '{}' with error: {}", idValue, e.getMessage());
            try {
                LOG.info("Use exact geometry comparison instead of topological comparison for Feature '{}'", idValue);
                return dbGeometry.norm().equalsExact(inputGeometry.norm(), 1e-6);
            } catch (Exception ex) {
                LOG.error("All geometry comparison methods failed for Feature '{}': {}", idValue, ex.getMessage());
                return false;
            }

        }
    }

    private static @NonNull GeometryPrecisionReducer getGeometryPrecisionReducer() {
        PrecisionModel precisionModel = new PrecisionModel(1000000);
        GeometryPrecisionReducer reducer = new GeometryPrecisionReducer(precisionModel);
        // Removes polygons that become too small and prevents "Reduction failed"
        reducer.setRemoveCollapsedComponents(true);
        // Just round coordinates without rebuilding topology
        reducer.setPointwise(true);
        return reducer;
    }

    private static Filter createFilterForUniqueFeatureId(FilterFactory ff, Feature correspondingDbFeature) {
        String uniqueFeatureIdValue = correspondingDbFeature.getIdentifier().getID();
        String uniqueFeatureIdPropertyName = KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME;
        Set<Identifier> set = new HashSet<>();
        set.add(correspondingDbFeature.getIdentifier());
        return ff.id(set);
    }

    private static List<Feature> findCorrespondingDbFeaturesById(Feature inputFeature,
                                                                 SimpleFeatureCollection dbFeatures) {

        // find all db features that have the sme featureIF

        // then sort them according to validStartDate
        List<Feature> identifiedDbFeatures = new ArrayList<>();
        SimpleFeatureIterator dbFeatureIterator = dbFeatures.features();

        String inputFeatureId = String.valueOf(
                inputFeature.getProperty(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME).getValue());

        while (dbFeatureIterator.hasNext()) {
            SimpleFeature dbFeature = dbFeatureIterator.next();

            String dbFeatureId = String
                    .valueOf(dbFeature.getAttribute(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME));
            if (inputFeatureId.equals(dbFeatureId)) {
                identifiedDbFeatures.add(dbFeature);
            }
        }

        // sort if number is more than 1
        if (identifiedDbFeatures.size() > 1) {
            identifiedDbFeatures.sort((o1, o2) -> {
                // compare by validStartDate
                Date startDate1 = (Date) o1.getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME)
                        .getValue();
                Date startDate2 = (Date) o2.getProperty(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME)
                        .getValue();

                return startDate1.compareTo(startDate2);
            });
        }

        dbFeatureIterator.close();
        return identifiedDbFeatures;
    }

    public static void deleteAllFeaturesFromFeatureTable(ResourceTypeEnum georesource, String dbTableName)
            throws Exception {
        DataStore store = DatabaseHelperUtil.getPostGisDataStore();
        SimpleFeatureSource featureSource = store.getFeatureSource(dbTableName);

        SimpleFeatureType schema = featureSource.getSchema();

        List<AttributeDescriptor> dbAttributeDescriptors_original = schema.getAttributeDescriptors();

        List<AttributeDescriptor> dbAttributeDescriptors = new ArrayList<>();

        // remove KomMonitor related properties prior to inspection
        for (AttributeDescriptor dbAttributeDescriptor : dbAttributeDescriptors_original) {
            if (!isKomMonitorAttributeDescriptor(dbAttributeDescriptor)) {
                dbAttributeDescriptors.add(dbAttributeDescriptor);
            }
        }

        store.dispose();

        Connection jdbcConnection = null;
        Statement statement = null;

        try {
            // establish JDBC connection
            jdbcConnection = DatabaseHelperUtil.getJdbcConnection();
            statement = jdbcConnection.createStatement();

            StringBuilder builder = new StringBuilder();

            builder.append("DELETE FROM \"").append(dbTableName).append("\"; ");

            if (!dbAttributeDescriptors.isEmpty()) {
                builder.append("ALTER TABLE \"").append(dbTableName).append("\" ");

                Iterator<AttributeDescriptor> iterator = dbAttributeDescriptors.iterator();

                while (iterator.hasNext()) {
                    AttributeDescriptor property = iterator.next();

                    // use dataType varchar, to import new columns as string
                    builder.append("DROP COLUMN \"").append(property.getName()).append("\" CASCADE ");

                    if (iterator.hasNext()) {
                        builder.append(", ");
                    } else {
                        builder.append(";");
                    }
                }
            }

            String deleteCommand = builder.toString();

            LOG.info("Send following DELETE/ALTER TABLE command to database: " + deleteCommand);

            // TODO check if works
            statement.executeUpdate(deleteCommand);
        } catch (Exception e) {
            handleClose(statement, jdbcConnection);

            throw e;
        } finally {
            handleClose(statement, jdbcConnection);
        }

        LOG.info("rewrite table to get rid of dropped columns");
        DatabaseHelperUtil.rewriteSpatialFeatureTable(dbTableName);

        LOG.info("Deletion of all features and their properties from feature table {} was successful.", dbTableName);

    }

    public static SortedMap<String, String> guessSchemaFromFeatureValues(String allGeoresourceFeatures) {

        SortedMap<String, String> properties = new TreeMap<>();

        FeatureJSON featureJson = SpatialFeatureDatabaseHandler.instantiateFeatureJSON();

        org.geojson.FeatureCollection featureCollection_jackson;
        try {
            featureCollection_jackson = GEOJSON_MAPPER.readValue(allGeoresourceFeatures,
                    org.geojson.FeatureCollection.class);
        } catch (IOException e) {
            throw new RuntimeException("Failed to parse GeoJSON feature collection", e);
        }

        List<org.geojson.Feature> features = featureCollection_jackson.getFeatures();

        // set from first feature
        properties = setInitialSchemaPropertiesFromFeature(properties, features.get(0));

        int numberOfProperties_notSetYet = 0;
        int numberOfProperties_nonStringCandidates = 0;

        for (String key : properties.keySet()) {
            if (properties.get(key) == null) {
                numberOfProperties_notSetYet++;
            }
            if (!Objects.equals(properties.get(key), "String")) {
                numberOfProperties_nonStringCandidates++;
            }
        }

        if (features.size() > 1) {
            for (int i = 1; i < features.size()
                    && (numberOfProperties_notSetYet > 0 || numberOfProperties_nonStringCandidates > 0); i++) {
//				SortedMap<String, String> missingProperties = Collections.f
                properties = modifySchemaPropertiesFromFeature(properties, features.get(i),
                        numberOfProperties_notSetYet, numberOfProperties_nonStringCandidates);
            }
        }

        return properties;
    }

    static SortedMap<String, String> modifySchemaPropertiesFromFeature(SortedMap<String, String> properties,
                                                                       org.geojson.Feature feature, int numberOfProperties_notSetYet, int numberOfProperties_nonStringCandidates) {
        for (String key : properties.keySet()) {
            String dataType = properties.get(key);

            if (dataType == null) {
                dataType = guessDataTypeFromValue(feature.getProperty(key));
                if (dataType != null) {
                    properties.put(key, dataType);
                    numberOfProperties_notSetYet--;
                    if (!dataType.equalsIgnoreCase("String")) {
                        numberOfProperties_nonStringCandidates++;
                    }
                }
            } else if (!dataType.equalsIgnoreCase("String")) {
                String dataType_new = guessDataTypeFromValue(feature.getProperty(key));
                if (dataType_new != null) {
                    if (!dataType.equalsIgnoreCase(dataType_new)) {
                        // for different property values we have discovered different
                        // data type candidates
                        // hence set String as dataType

                        // except for numeric values!
                        if (dataType.equalsIgnoreCase("Double") && dataType_new.equalsIgnoreCase("Integer")) {
                            properties.put(key, "Double");
                        } else if (dataType.equalsIgnoreCase("Integer") && dataType_new.equalsIgnoreCase("Double")) {
                            properties.put(key, "Double");
                        } else {
                            properties.put(key, "String");
                            numberOfProperties_nonStringCandidates--;
                        }

                    }
                }
            }
        }

        return properties;
    }

    static SortedMap<String, String> setInitialSchemaPropertiesFromFeature(SortedMap<String, String> properties,
                                                                           org.geojson.Feature feature) {
        Map<String, Object> properties_feature = feature.getProperties();

        for (String key : properties_feature.keySet()) {
            Object value = properties_feature.get(key);
            if (value != null) {
                String dataType = guessDataTypeFromValue(value);
                if (dataType != null) {
                    properties.put(key, dataType);
                }
            }
        }

        /*
         * for KomMonitor specific properties NAME, lifecylce dates set appropriate
         * dataTypes
         */

        // comment out ID as it might actually be numeric or string
//		if (properties.containsKey(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME)) {
//			properties.put(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME, "String");
//		}
        if (properties.containsKey(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME)) {
            properties.put(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_NAME_NAME, "String");
        }
        if (properties.containsKey(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME)) {
            properties.put(KomMonitorFeaturePropertyConstants.ARISEN_FROM_NAME, "String");
        }
        if (properties.containsKey(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME)) {
            properties.put(KomMonitorFeaturePropertyConstants.VALID_START_DATE_NAME, "Date");
        }
        if (properties.containsKey(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME)) {
            properties.put(KomMonitorFeaturePropertyConstants.VALID_END_DATE_NAME, "Date");
        }

        return properties;
    }

    static String guessDataTypeFromValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean) {
            return "Boolean";
        }
        if (value instanceof Integer || value instanceof Long) {
            return "Integer";
        }
        if (value instanceof Number) {
            return "Double";
        }
        String s = value.toString();
        if (s.isEmpty()) {
            return null;
        }
        try {
            LocalDate.parse(s);
            return "Date";
        } catch (java.time.format.DateTimeParseException e) {
            // not a date
        }
        return "String";
    }

    public static String getSingleFeatureRecordsByFeatureId(String dbTableName, String featureId,
                                                            String simplifyGeometries) throws Exception {
        return getSingleFeatureRecordsByFeatureId(dbTableName, featureId, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static String getSingleFeatureRecordsByFeatureId(String dbTableName, String featureId,
                                                            String simplifyGeometries, FeatureFilter access) throws Exception {
        /*
         * fetch all feature records from table for feature ID
         *
         * then transform the featureCollection to GeoJSON! return geojsonString
         */
        LOG.debug("Fetch all feature records for table with name {} and featureId {}", dbTableName, featureId);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        FeatureCollection features;

        SimpleFeatureSource featureSource = dataStore.getFeatureSource(dbTableName);
        features = fetchFeaturesForFeatureId(featureSource, featureId, access);

        features = prepareReadFeatures(features, simplifyGeometries, access);

        int validFeaturesSize = features.size();
        LOG.info("Transform {} found features to GeoJSON", validFeaturesSize);

        String geoJson;

        if (validFeaturesSize > 0 || access.restricted()) {
            FeatureJSON toGeoJSON = instantiateFeatureJSON();
            StringWriter writer = new StringWriter();
            toGeoJSON.writeFeatureCollection(features, writer);
            geoJson = writer.toString();
        } else {
            dataStore.dispose();
            throw new Exception("No valid features could be retrieved for the specified date.");
        }

        dataStore.dispose();

        return geoJson;
    }

    public static String getSingleFeatureRecordByRecordId(String dbTableName, String featureId, String featureRecordId,
                                                          String simplifyGeometries) throws Exception {
        return getSingleFeatureRecordByRecordId(dbTableName, featureId, featureRecordId, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static String getSingleFeatureRecordByRecordId(String dbTableName, String featureId, String featureRecordId,
                                                          String simplifyGeometries, FeatureFilter access) throws Exception {
        /*
         * fetch all feature records from table for feature ID
         *
         * then transform the featureCollection to GeoJSON! return geojsonString
         */
        LOG.debug("Fetch single feature record for table with name {} and featureId {} and recordId {}", dbTableName,
                featureId, featureRecordId);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        FeatureCollection features;

        SimpleFeatureSource featureSource = dataStore.getFeatureSource(dbTableName);
        features = fetchFeaturesForFeatureIdAndRecordId(featureSource, featureId, featureRecordId, access);

        features = prepareReadFeatures(features, simplifyGeometries, access);

        int validFeaturesSize = features.size();
        LOG.info("Transform {} found features to GeoJSON", validFeaturesSize);

        String geoJson;

        if (validFeaturesSize > 0 || access.restricted()) {
            FeatureJSON toGeoJSON = instantiateFeatureJSON();
            StringWriter writer = new StringWriter();
            toGeoJSON.writeFeatureCollection(features, writer);
            geoJson = writer.toString();
        } else {
            dataStore.dispose();
            throw new Exception("No valid features could be retrieved for the specified date.");
        }

        dataStore.dispose();

        return geoJson;
    }

    private static FeatureCollection fetchFeaturesForFeatureIdAndRecordId(SimpleFeatureSource featureSource,
                                                                          String featureId, String featureRecordId) throws IOException {
        return fetchFeaturesForFeatureIdAndRecordId(featureSource, featureId, featureRecordId, FeatureFilter.unrestricted());
    }

    private static FeatureCollection fetchFeaturesForFeatureIdAndRecordId(SimpleFeatureSource featureSource,
                                                                          String featureId, String featureRecordId, FeatureFilter access) throws IOException {
        FilterFactory ff = new FilterFactoryImpl();

        Filter filter_featureId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME),
                ff.literal(featureId), false);
//		Filter filter_recordId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.UNIQUE_FEATURE_ID_PRIMARYKEY_NAME),
//				ff.literal(featureRecordId), false);
        Set<FeatureId> fids = new HashSet<>();
        fids.add(ff.featureId(featureRecordId));
        Filter filter_recordId = ff.id(fids);

        And andFilter = ff.and(filter_featureId, filter_recordId);

        return featureSource.getFeatures(access.and(andFilter));
    }

    private static FeatureCollection fetchFeaturesForFeatureId(SimpleFeatureSource featureSource, String featureId)
            throws IOException {
        return fetchFeaturesForFeatureId(featureSource, featureId, FeatureFilter.unrestricted());
    }

    private static FeatureCollection fetchFeaturesForFeatureId(SimpleFeatureSource featureSource, String featureId, FeatureFilter access)
            throws IOException {

        FilterFactory ff = new FilterFactoryImpl();

        Filter filter_featureId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME),
                ff.literal(featureId), false);

        return featureSource.getFeatures(access.and(filter_featureId));
    }

    public static void deleteSingleFeatureRecordsForFeatureId(ResourceTypeEnum georesource, String dbTableName,
                                                              String featureId) throws Exception {
        LOG.info("Trying to delete all feature records for table with name {} and featureId {}", dbTableName, featureId);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        try (Transaction transaction = new DefaultTransaction("removeFeatureRecords")) {
            SimpleFeatureStore store = (SimpleFeatureStore) dataStore.getFeatureSource(dbTableName);
            store.setTransaction(transaction);

            FilterFactory ff = CommonFactoryFinder.getFilterFactory(GeoTools.getDefaultHints());
            Filter filter_featureId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME),
                    ff.literal(featureId), false);
            try {
                store.removeFeatures(filter_featureId);
                transaction.commit();
            } catch (Exception eek) {
                transaction.rollback();
                throw new Exception("An error occurred during the removal of the features. Error message is: '" + eek.getMessage() + "'");
            }
        } finally {
            if (dataStore != null) dataStore.dispose();
        }

    }

    public static void deleteSingleFeatureRecordForRecordId(ResourceTypeEnum georesource, String dbTableName,
                                                            String featureId, String featureRecordId) throws Exception {
        LOG.info("Trying to delete single feature record for table with name {} and featureId {} and recordId {}", dbTableName, featureId, featureRecordId);
        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        try (Transaction transaction = new DefaultTransaction("removeFeatureRecord")) {
            SimpleFeatureStore store = (SimpleFeatureStore) dataStore.getFeatureSource(dbTableName);
            store.setTransaction(transaction);

            FilterFactory ff = CommonFactoryFinder.getFilterFactory(GeoTools.getDefaultHints());
            Filter filter_featureId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME),
                    ff.literal(featureId), false);
            Set<FeatureId> fids = new HashSet<>();
            fids.add(ff.featureId(featureRecordId));
            Filter filter_recordId = ff.id(fids);

            And andFilter = ff.and(filter_featureId, filter_recordId);

            try {
                store.removeFeatures(andFilter);
                transaction.commit();
            } catch (Exception eek) {
                transaction.rollback();
                throw new Exception("An error occurred during the removal of the features. Error message is: '" + eek.getMessage() + "'");
            }
        } finally {
            if (dataStore != null) dataStore.dispose();
        }

    }

    public static void updateSpatialResourceFeatureRecordByRecordId(String georesourceFeatureRecordData, String dbTableName,
                                                                    String featureId, String featureRecordId) throws Exception {
//		Boolean isPartialUpdate = true;

        /*
         * a backup period of validity which is only used if the submitted feature does not contain individual information
         * as feature attributes validStartDate and validEndDate
         *
         */
//		PeriodOfValidityType periodOfValidity = new PeriodOfValidityType();
//		periodOfValidity.setStartDate(DateTimeUtil.toLocalDate(new Date()));
//		periodOfValidity.setEndDate(null);
//
//		logger.info("Start Georesource single feature record update");
//		updateSpatialFeatureTable(dbTableName, periodOfValidity, georesourceFeatureRecordData, isPartialUpdate);


        DataStore dataStore = DatabaseHelperUtil.getPostGisDataStore();

        try (Transaction transaction = new DefaultTransaction("updateFeatureRecord")) {
            SimpleFeatureStore store = (SimpleFeatureStore) dataStore.getFeatureSource(dbTableName);
            store.setTransaction(transaction);

            FilterFactory ff = CommonFactoryFinder.getFilterFactory(GeoTools.getDefaultHints());
            Filter filter_featureId = ff.equal(ff.property(KomMonitorFeaturePropertyConstants.SPATIAL_UNIT_FEATURE_ID_NAME),
                    ff.literal(featureId), false);
            Set<FeatureId> fids = new HashSet<>();
            fids.add(ff.featureId(featureRecordId));
            Filter filter_recordId = ff.id(fids);

            And andFilter = ff.and(filter_featureId, filter_recordId);

            FeatureJSON featureJSON = instantiateFeatureJSON();
            SimpleFeatureType inputFeatureSchema = featureJSON.readFeatureCollectionSchema(georesourceFeatureRecordData, false);
            // FeatureCollection inputFeatureCollection =
            // featureJSON.readFeatureCollection(geoJsonString);

            LOG.info("parse feature collection as jackson collection");

            org.geojson.Feature inputFeature_jackson = GEOJSON_MAPPER.readValue(georesourceFeatureRecordData,
                    org.geojson.Feature.class);

            LOG.info("to geotools collection");
            Feature feature = toGeoToolsFeature(inputFeature_jackson,
                    inputFeatureSchema);

            List<String> names = new ArrayList<>();
            List<Object> values = new ArrayList<>();

            // properties
            Collection<Property> properties = feature.getProperties();
            for (Property property : properties) {
                names.add(property.getName().toString());
                values.add(property.getValue());
            }

            try {
                store.modifyFeatures(Arrays.copyOf(names.toArray(), names.size(), String[].class), values.toArray(), andFilter);
                transaction.commit();
            } catch (Exception eek) {
                transaction.rollback();
                throw new Exception("An error occurred during the removal of the features. Error message is: '" + eek.getMessage() + "'");
            }
        } finally {
            if (dataStore != null) dataStore.dispose();
        }
    }

    private static Feature toGeoToolsFeature(org.geojson.Feature inputFeature_jackson,
                                             SimpleFeatureType inputFeatureSchema) throws IOException {
        FeatureJSON featureJSON = new FeatureJSON();

        return featureJSON.readFeature(GEOJSON_MAPPER.writeValueAsString(inputFeature_jackson));
    }

    public static FeatureCollection getValidGeoresourceFeatures(Date date, DataStore dataStore, String dbTableName, String simplifyGeometries) throws CQLException, IOException {
        return getValidGeoresourceFeatures(date, dataStore, dbTableName, simplifyGeometries, FeatureFilter.unrestricted());
    }

    public static FeatureCollection getValidGeoresourceFeatures(Date date, DataStore dataStore, String dbTableName, String simplifyGeometries, FeatureFilter access) throws CQLException, IOException {
        SimpleFeatureSource featureSource = dataStore.getFeatureSource(dbTableName);
        FeatureCollection features = fetchFeaturesForDate(featureSource, date, access);

        features = prepareReadFeatures(features, simplifyGeometries, access);

        return features;
    }
}
