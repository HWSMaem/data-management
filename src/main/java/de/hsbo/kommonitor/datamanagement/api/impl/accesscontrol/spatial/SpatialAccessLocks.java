package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The global grant lock must precede target-row locks, grant reads and every delete side effect. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class SpatialAccessLocks {
    public static final long G7_ADVISORY_LOCK_KEY = 0x42335F4737L;
    private final EntityManager entityManager;
    public SpatialAccessLocks(EntityManager entityManager) { this.entityManager = entityManager; }

    public void acquireGlobal() {
        entityManager.unwrap(Session.class).doReturningWork(connection -> {
            try (var statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                statement.setLong(1, G7_ADVISORY_LOCK_KEY);
                statement.execute();
            }
            return null;
        });
    }

    /** Caller holds the global grant lock. The row lock lasts until the outer JPA transaction ends. */
    public MetadataSpatialUnitsEntity lockTargetRow(String spatialUnitId) {
        return entityManager.createQuery("select s from MetadataSpatialUnits s where s.datasetId = :id", MetadataSpatialUnitsEntity.class)
                .setParameter("id", spatialUnitId).setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().findFirst().orElse(null);
    }
}
