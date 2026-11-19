package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import de.hsbo.kommonitor.datamanagement.spatialaccess.baseline.BaselineRightsProbe;

/**
 * Rights integration seam. Implement only wiring and real product calls, never expected sets.
 * Select a public no-arg implementation with -Db3.rights.harness=fully.qualified.Class.
 * The supplied fixture probe owns the only disposable PostGIS database and its cleanup.
 */
public interface RightsHarness extends AutoCloseable {
    /** Wire the grant controller, resolver, filters, Spring transactions and security to the fixture's DB.
     * No mocked resolver, grant repository, successful reader or response is permitted.
     * The adapter may replace the probe's component wiring and MockMvc, not its fixture sources.
     */
    void start(BaselineRightsProbe baseline) throws Exception;

    /** Restore SyntheticCircle data/rights and remove all grants/bindings/blocks/parent additions.
     * Preserve the fixture's synthetic hierarchy. Commit before returning and clear the persistence context.
     */
    void reset() throws Exception;

    /** Actual normalized HTTP response, same shape as the fixture (real GeoPackage decoding included).
     * route is endpoint.key(), even if path probes another feature. Observe the fixture's rollback for
     * schema GET side effects; never expose shared services or silently mock missing wiring.
     */
    JsonNode read(RightsMatrix.Endpoint endpoint, String path, RightsActor actor) throws Exception;

    /** Actual CRUD through secured /v1/spatial-access-grants routes, body may be null.
     * Return {status, body}; 2xx means committed DB state visible to the following read.
     * Missing fields remain missing. No save shortcut or direct SQL grant insertion.
     */
    JsonNode grant(String method, String path, JsonNode body, RightsActor actor) throws Exception;

    @Override void close() throws Exception;
}
