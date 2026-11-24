package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessLocks;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
    @PersistenceContext
    private EntityManager entityManager;
    private final SpatialAccessLocks locks;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;
    private final BoundaryAssignmentService assignments;

    public BoundaryAssignmentTransactions(SpatialAccessLocks locks,
                                         BoundaryAssignmentService assignments) {
        this.locks = locks;
        this.assignments = assignments;
    }

    public List<UUID> affected(String spatialUnitId) {
        locks.acquireGlobal();
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        String condition = spatialUnitId == null ? "" : " and (g.spatialUnitId = :level or g.referenceSpatialUnitId = :level)";
        var query = entityManager.createQuery("select g.id from SpatialAccessGrantEntity g"
                + " where g.referenceSpatialUnitId is not null" + condition + " order by g.id", UUID.class);
        if (spatialUnitId != null) query.setParameter("level", spatialUnitId);
        return query.getResultList();
        }
    }

    public boolean recompute(UUID id) {
        locks.acquireGlobal();
        SpatialAccessGrantEntity grant = entityManager.find(SpatialAccessGrantEntity.class, id);
        if (grant != null && grant.getReferenceSpatialUnitId() != null) assignments.recompute(grant);
        entityManager.flush();
        // The caller removes the block only after this proxy has successfully committed.
        return grant!=null&&grant.getReferenceSpatialUnitId()!=null&&"AKTUELL".equals(grant.getAssignmentStatus())&&grant.getAssignmentComputedAt()!=null;
    }

    public void markFailed(UUID id) {
        locks.acquireGlobal();
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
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

    /** Joins the already locked short private rebind; never suspend its global grant lock lease. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireSuccessfulCurrent(String level,Set<UUID> expected) {
        locks.acquireGlobal();
        var query=entityManager.createQuery("select g from SpatialAccessGrantEntity g where g.referenceSpatialUnitId is not null and (g.spatialUnitId=:level or g.referenceSpatialUnitId=:level)",SpatialAccessGrantEntity.class);
        query.setParameter("level",level);
        var current=query.getResultList();
        if(!current.stream().map(SpatialAccessGrantEntity::getId).collect(java.util.stream.Collectors.toSet()).equals(expected))throw new IllegalStateException("Boundary grant set changed after callback");
        for(var grant:current)if(!"AKTUELL".equals(grant.getAssignmentStatus())||grant.getAssignmentComputedAt()==null||BoundaryAssignmentBlocklist.isBlocked(grant.getId().toString()))throw new IllegalStateException("Boundary assignment is not current");
    }
}
