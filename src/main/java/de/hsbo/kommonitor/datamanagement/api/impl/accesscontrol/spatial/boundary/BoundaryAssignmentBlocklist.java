package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Process-local fallback for failed status persistence. Deployment requires exactly one API process. */
public final class BoundaryAssignmentBlocklist {
    private static final Set<String> BLOCKED = ConcurrentHashMap.newKeySet();
    private static volatile boolean discoveryFailed;

    private BoundaryAssignmentBlocklist() { }

    static void block(UUID id) { BLOCKED.add(id.toString()); }
    static void persisted(UUID id) { BLOCKED.remove(id.toString()); }
    static void discoveryFailed(boolean failed) { discoveryFailed = failed; }
    static Set<UUID> pending() { return BLOCKED.stream().map(UUID::fromString).collect(java.util.stream.Collectors.toSet()); }

    public static boolean isBlocked(String id) { return discoveryFailed || BLOCKED.contains(id); }

    /** Keep the grant itself, including its group and links; only its contribution is empty. */
    public static Set<String> effectiveFeatureIds(String id, Set<String> stored) {
        return isBlocked(id) ? Set.of() : stored;
    }
}
