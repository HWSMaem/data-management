package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Process-local fallback for failed status persistence. Deployment requires exactly one API process. */
public final class BoundaryAssignmentBlocklist {
    private static final Logger LOG = LoggerFactory.getLogger(BoundaryAssignmentBlocklist.class);
    private static final Set<String> BLOCKED = ConcurrentHashMap.newKeySet();
    private static volatile boolean discoveryFailed;

    private BoundaryAssignmentBlocklist() { }

    static void block(UUID id) { BLOCKED.add(id.toString()); }
    static void persisted(UUID id) { BLOCKED.remove(id.toString()); }
    static void discoveryFailed(boolean failed) { discoveryFailed = failed; }
    static Set<UUID> pending() { return BLOCKED.stream().map(UUID::fromString).collect(java.util.stream.Collectors.toSet()); }

    /** Register before the first possible flush in POST/PUT, including the flush inside replacement. */
    public static void trackRequestPersistence(SpatialAccessGrantEntity grant) {
        UUID id = grant.getId();
        boolean failedAssignment = grant.getReferenceSpatialUnitId() != null && "FEHLER".equals(grant.getAssignmentStatus());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    persisted(id);
                } else if (failedAssignment) {
                    block(id);
                    LOG.error("Die räumliche Zuordnung der Anfrage konnte nicht gespeichert werden. Der Beitrag bleibt gesperrt.");
                }
            }
        });
    }

    public static boolean isBlocked(String id) { return discoveryFailed || BLOCKED.contains(id); }

    /** Keep the grant itself, including its group and links; only its contribution is empty. */
    public static Set<String> effectiveFeatureIds(String id, Set<String> stored) {
        return isBlocked(id) ? Set.of() : stored;
    }
}
