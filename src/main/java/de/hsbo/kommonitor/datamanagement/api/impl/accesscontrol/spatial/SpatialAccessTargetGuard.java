package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class SpatialAccessTargetGuard {
    private final SpatialAccessLocks locks;
    private final SpatialAccessGrantRepository grants;
    public SpatialAccessTargetGuard(SpatialAccessLocks locks, SpatialAccessGrantRepository grants) {
        this.locks = locks;
        this.grants = grants;
    }
    public void assertDeletable(String spatialUnitId) {
        locks.acquireGlobal();
        locks.lockTargetRow(spatialUnitId);
        if (grants.existsBySpatialUnitId(spatialUnitId)) throw SpatialAccessGrantException.targetHasGrants();
    }
}
