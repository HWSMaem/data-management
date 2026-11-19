package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessLocks;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.time.OffsetDateTime;

/** Separate Spring proxy: completion callbacks must never reuse their completed transaction. */
@Service
@Transactional(propagation = Propagation.REQUIRES_NEW)
public class BoundaryAssignmentTransactions {
    private final EntityManager entityManager;
    private final SpatialAccessLocks locks;
    private final BoundaryAssignmentService assignments;

    public BoundaryAssignmentTransactions(EntityManager entityManager, SpatialAccessLocks locks,
                                         BoundaryAssignmentService assignments) {
        this.entityManager = entityManager;
        this.locks = locks;
        this.assignments = assignments;
    }

    public List<UUID> affected(String spatialUnitId) {
        locks.acquireGlobal();
        String condition = spatialUnitId == null ? "" : " and (g.spatialUnitId = :level or g.referenceSpatialUnitId = :level)";
        var query = entityManager.createQuery("select g.id from SpatialAccessGrantEntity g"
                + " where g.referenceSpatialUnitId is not null" + condition + " order by g.id", UUID.class);
        if (spatialUnitId != null) query.setParameter("level", spatialUnitId);
        return query.getResultList();
    }

    public void recompute(UUID id) {
        locks.acquireGlobal();
        SpatialAccessGrantEntity grant = entityManager.find(SpatialAccessGrantEntity.class, id);
        if (grant != null && grant.getReferenceSpatialUnitId() != null) assignments.recompute(grant);
        entityManager.flush();
        // The caller removes the block only after this proxy has successfully committed.
    }

    public void markFailed(UUID id) {
        locks.acquireGlobal();
        SpatialAccessGrantEntity grant = entityManager.find(SpatialAccessGrantEntity.class, id);
        if (grant != null && grant.getReferenceSpatialUnitId() != null) {
            grant.setFeatureIds(Set.of());
            grant.setAssignmentStatus("FEHLER");
            grant.setAssignmentComputedAt(OffsetDateTime.now());
            grant.setUpdatedAt(grant.getAssignmentComputedAt());
            grant.setAssignmentMessage("Die räumliche Zuordnung konnte nicht berechnet werden.");
        }
        entityManager.flush();
    }
}
