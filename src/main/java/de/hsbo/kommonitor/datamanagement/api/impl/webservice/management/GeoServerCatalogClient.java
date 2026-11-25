package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import it.geosolutions.geoserver.rest.GeoServerRESTManager;
import it.geosolutions.geoserver.rest.decoder.RESTFeatureType;
import it.geosolutions.geoserver.rest.decoder.RESTLayer;
import it.geosolutions.geoserver.rest.decoder.utils.JDOMBuilder;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.jdom.Element;

final class GeoServerCatalogClient extends GeoServerRESTManager {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build();

    GeoServerCatalogClient(URL url, String username, String password) {
        super(url, username, password);
    }

    static final class BoundFeatureType extends RESTFeatureType {
        BoundFeatureType(Element element) {
            super(element);
        }

        boolean isEnabled() {
            return Boolean.parseBoolean(rootElem.getChildText("enabled"));
        }
    }

    BoundFeatureType getBoundFeatureType(RESTLayer layer, String workspace, String store, String name) {
        String path = "/rest/workspaces/" + LogicalOgcResource.requireSegment(workspace)
                + "/datastores/" + LogicalOgcResource.requireSegment(store)
                + "/featuretypes/" + LogicalOgcResource.requireSegment(name) + ".xml";
        try {
            if (layer.getType() != RESTLayer.Type.VECTOR) return null;
            // The atom link identifies a resource, possibly through the public proxy.
            // Own the actual request origin and path through the private REST configuration.
            URI href = URI.create(layer.getResourceUrl());
            String hrefPath = href.getRawPath();
            if (hrefPath == null || !hrefPath.endsWith(path)
                    || href.getRawQuery() != null || href.getRawFragment() != null) return null;
            URI endpoint = URI.create(gsBaseUrl.toExternalForm().replaceAll("/+$", "") + path);
            var request = HttpRequest.newBuilder(endpoint).timeout(TIMEOUT).header("Accept", "application/xml");
            if (gsuser != null && gspass != null) {
                String userPassword = gsuser + ":" + gspass;
                request.header("Authorization", "Basic "
                        + Base64.getEncoder().encodeToString(userPassword.getBytes(StandardCharsets.UTF_8)));
            }
            var response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;
            var xml = JDOMBuilder.buildElement(response.body());
            if (xml == null) return null;
            var feature = new BoundFeatureType(xml);
            if (!name.equals(feature.getName())) return null;
            String actualStore = feature.getStoreName();
            return store.equals(actualStore) || (workspace + ":" + store).equals(actualStore) ? feature : null;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }
}
