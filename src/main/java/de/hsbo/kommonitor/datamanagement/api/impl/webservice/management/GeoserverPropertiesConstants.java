package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

public class GeoserverPropertiesConstants {
	
	public static final String OGC_ENABLE_SERVICE_PUBLICATION = "ogc.enable_service_publication";
    /** Trusted operator binding, including /management, e.g. http://api:8085/management. */
    public static final String DM_MANAGEMENT_BASE_URL = "ogc.dm.management_base_url";
    public static final String OGC_PUBLIC_BASE_URL = "ogc.public_base_url";
	public static final String REST_URL = "rest.url";
	public static final String REST_USER = "rest.user";
	public static final String REST_PASSWORD = "rest.password";
	
	public static final String WORKSPACE = "workspace";
	public static final String DATASTORE_SPATIALUNITS = "datastore_spatialunits";
	public static final String DATASTORE_GEORESOURCES = "datastore_georesources";
	public static final String DATASTORE_INDICATORS = "datastore_indicators";
	public static final String EPSG_DEFAULT = "defaultEPSG";
	
	public static final String DB_URL = "spring.datasource.url";
	public static final String DB_HOST = "database.host";
	public static final String DB_PORT = "database.port";
	public static final String DB_USERNAME = "spring.datasource.username";
	public static final String DB_PASSWORD = "spring.datasource.password";
	public static final String DB_DATABASE = "database.name";
	public static final String DB_SCHEMA_SPATIALUNITS = "db.schema_spatialunits_name";
	public static final String DB_SCHEMA_GEORESOURCES = "db.schema_georesources_name";
	public static final String DB_SCHEMA_INDICATORS = "db.schema_indicators_name";
	

}
