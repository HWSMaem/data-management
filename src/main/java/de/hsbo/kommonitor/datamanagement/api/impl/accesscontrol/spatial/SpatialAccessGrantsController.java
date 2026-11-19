package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.api.SpatialAccessGrantsApi;
import de.hsbo.kommonitor.datamanagement.api.impl.BasePathController;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantInput;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantOverview;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

@RestController
public class SpatialAccessGrantsController extends BasePathController implements SpatialAccessGrantsApi {
    private final SpatialAccessGrantManager manager;
    private final AuthInfoProviderFactory providers;
    public SpatialAccessGrantsController(SpatialAccessGrantManager manager, AuthInfoProviderFactory providers) {
        this.manager = manager;
        this.providers = providers;
    }
    @Override public ResponseEntity<SpatialAccessGrantOverview> addSpatialAccessGrant(SpatialAccessGrantInput input) {
        return ResponseEntity.status(201).body(manager.create(input, providers.createAuthInfoProvider()));
    }
    @Override public ResponseEntity<Void> deleteSpatialAccessGrant(UUID grantId) {
        manager.delete(grantId, providers.createAuthInfoProvider());
        return ResponseEntity.noContent().build();
    }
    @Override public ResponseEntity<SpatialAccessGrantOverview> getSpatialAccessGrantById(UUID grantId) {
        return ResponseEntity.ok(manager.get(grantId, providers.createAuthInfoProvider()));
    }
    @Override public ResponseEntity<List<SpatialAccessGrantOverview>> getSpatialAccessGrants(String spatialUnitId, String organizationalUnitId) {
        return ResponseEntity.ok(manager.list(spatialUnitId, organizationalUnitId, providers.createAuthInfoProvider()));
    }
    @Override public ResponseEntity<SpatialAccessGrantOverview> updateSpatialAccessGrant(UUID grantId, SpatialAccessGrantInput input) {
        return ResponseEntity.ok(manager.update(grantId, input, providers.createAuthInfoProvider()));
    }
}
