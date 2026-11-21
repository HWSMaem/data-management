package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class SpatialAccessTargetGuard {
    private final SpatialAccessLocks locks;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;
    private final SpatialAccessGrantRepository grants;
    public SpatialAccessTargetGuard(SpatialAccessLocks locks, SpatialAccessGrantRepository grants) {
        this.locks = locks;
        this.grants = grants;
    }
    public void assertDeletable(String spatialUnitId) {
        locks.acquireGlobal();
        locks.lockTargetRow(spatialUnitId);
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
            if (grants.existsBySpatialUnitId(spatialUnitId)) throw SpatialAccessGrantException.targetHasGrants();
        }
    }
}
