package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import it.geosolutions.geoserver.rest.GeoServerRESTPublisher.StoreType;
import it.geosolutions.geoserver.rest.encoder.GSAbstractStoreEncoder;
import java.util.Map;
import org.jdom.Element;

/** Uses the existing manager and JDOM escaping, without any database credentials. */
final class KommonitorHttpStoreEncoder extends GSAbstractStoreEncoder {
    static final String TYPE = "kommonitor-http";

    KommonitorHttpStoreEncoder(String name, Map<String, String> parameters, boolean enabled) {
        super(StoreType.DATASTORES, name);
        setName(name);
        setType(TYPE);
        setEnabled(enabled);
        Element connection = new Element("connectionParameters");
        parameters.forEach((key, value) -> connection.addContent(new Element("entry")
                .setAttribute("key", key).setText(value)));
        getRoot().addContent(connection);
    }

    @Override protected String getValidType() { return TYPE; }
}
