package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentBlocklist;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.PermissionEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataGeoresourcesEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Spatial access resolution. Grants only restrict existing read access; this class does
 * not load grants, authorize an HTTP request or execute feature queries.
 *
 * The caller supplies the complete relevant grant snapshot, including grants for
 * other groups. An empty snapshot must mean no grants, never a failed lookup.
 * The persistence adapter must project the effective feature IDs (including an
 * empty contribution for a blocked/failed reference grant), not stale stored IDs.
 */
@Component
public class SpatialAccessResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(SpatialAccessResolver.class);

    /** The join, including its own permissions/owner/publicity, controls values. */
    public Resolution resolveIndicatorFeatures(IndicatorSpatialUnitJoinEntity join,
            AuthInfoProvider auth, ReadAccess access, Collection<Grant> grants) {
        Objects.requireNonNull(join, "join");
        return resolve(join.getSpatialUnitId(), join, auth, access, grants);
    }

    public Resolution resolveSpatialUnits(MetadataSpatialUnitsEntity spatialUnit,
            AuthInfoProvider auth, ReadAccess access, Collection<Grant> grants) {
        Objects.requireNonNull(spatialUnit, "spatialUnit");
        return resolve(spatialUnit.getDatasetId(), spatialUnit, auth, access, grants);
    }

    /** Only grants explicitly linking this georesource participate. */
    public Resolution resolveGeoresource(MetadataGeoresourcesEntity georesource,
            AuthInfoProvider auth, ReadAccess access, Collection<Grant> grants) {
        Objects.requireNonNull(georesource, "georesource");
        String georesourceId = requireId(georesource.getDatasetId());
        List<Grant> relevant = List.copyOf(grants).stream()
                .filter(grant -> grant.georesourceIds().contains(georesourceId))
                .toList();
        // The database enforces a single spatial-unit binding. Do not invent a union across conflicting levels
        // if an invalid snapshot is supplied by an adapter.
        Set<String> levels = new HashSet<>();
        relevant.forEach(grant -> levels.add(grant.spatialUnitId()));
        if (levels.size() > 1) {
            throw new IllegalArgumentException("Conflicting georesource spatial bindings");
        }
        String spatialUnitId = levels.stream().findFirst().orElse(null);
        return resolveRelevant(spatialUnitId, georesource, auth, access, relevant);
    }

    /**
     * Resolves a selected rights object on a target level. Feature callers should
     * prefer the typed entry points above to bind the correct rights object.
     * The group-name comparison deliberately matches GroupBasedAuthInfoProvider;
     * grants themselves are matched by the stable organizational unit ID.
     * auth may be null for an existing public read path. Without a public
     * exception, a missing provider contributes no groups.
     */
    public Resolution resolve(String spatialUnitId, RestrictedEntity rightsObject,
            AuthInfoProvider auth, ReadAccess access, Collection<Grant> grants) {
        requireId(spatialUnitId);
        List<Grant> relevant = List.copyOf(grants).stream()
                .filter(grant -> spatialUnitId.equals(grant.spatialUnitId()))
                .toList();
        return resolveRelevant(spatialUnitId, rightsObject, auth, access, relevant);
    }

    private Resolution resolveRelevant(String spatialUnitId, RestrictedEntity rightsObject,
            AuthInfoProvider auth, ReadAccess access, List<Grant> relevant) {
        Objects.requireNonNull(rightsObject, "rightsObject");
        Objects.requireNonNull(access, "access");
        Resolution result;
        if (!access.readable()) {
            result = new Resolution(ResultType.KEIN_LESERECHT, Set.of(), Set.of());
        } else if (relevant.isEmpty() || access.publicForReadPath()
                || (auth != null && (auth.hasGlobalAdminPermissions()
                || auth.checkPermissions(rightsObject, PermissionLevelType.CREATOR)))) {
            // CREATOR delegates ownership and parent-group administration to the
            // existing provider, instead of recreating its role/hierarchy rules.
            result = new Resolution(ResultType.UNBESCHRAENKT, Set.of(), Set.of());
        } else {
            result = resolveGroups(rightsObject, auth == null ? Set.of() : auth.getGroupNames(), relevant);
        }
        LOGGER.debug("Spatial access level={}, result={}, featureCount={}",
                spatialUnitId, result.resultType(), result.featureIds().size());
        return result;
    }

    private Resolution resolveGroups(RestrictedEntity rightsObject, Set<String> groupNames,
            List<Grant> relevant) {
        Set<String> readingGroups = new HashSet<>();
        for (PermissionEntity permission : rightsObject.getPermissions()) {
            if (permission.getPermissionLevel().compareTo(PermissionLevelType.VIEWER) <= 0
                    && groupNames.contains(permission.getOrganizationalUnit().getName())) {
                readingGroups.add(permission.getOrganizationalUnit().getOrganizationalUnitId());
            }
        }
        Set<String> featureIds = new HashSet<>();
        Set<String> grantIds = new HashSet<>();
        for (String groupId : readingGroups) {
            List<Grant> contributions = relevant.stream()
                    .filter(grant -> groupId.equals(grant.organizationalUnitId()))
                    .toList();
            if (contributions.isEmpty()) {
                return new Resolution(ResultType.UNBESCHRAENKT, Set.of(), Set.of());
            }
            for (Grant grant : contributions) {
                featureIds.addAll(BoundaryAssignmentBlocklist.effectiveFeatureIds(grant.id(), grant.featureIds()));
                grantIds.add(grant.id());
            }
        }
        // A readable object without a contributing group stays an empty subset.
        return new Resolution(ResultType.TEILMENGE, featureIds, grantIds);
    }

    /**
     * Decisions from the existing read path, on the SAME rights object supplied
     * to resolve. Resolution keeps nullable isPublic out of the algorithm.
     * Public paths must pass their existing public exception explicitly, including
     * any path-specific treatment of null; do not normalize null globally.
     */
    public record ReadAccess(boolean readable, boolean publicForReadPath) {
        /** Use only where the existing read path uses provider VIEWER checks. */
        public static ReadAccess fromProvider(RestrictedEntity rightsObject, AuthInfoProvider auth) {
            return new ReadAccess(auth.checkPermissions(rightsObject, PermissionLevelType.VIEWER),
                    Boolean.TRUE.equals(rightsObject.isPublic()));
        }
    }

    /** Persistence-independent value contract. Empty featureIds is a real grant. */
    public record Grant(String id, String spatialUnitId, String organizationalUnitId,
            Set<String> featureIds, Set<String> georesourceIds) {
        public Grant {
            requireId(id);
            requireId(spatialUnitId);
            requireId(organizationalUnitId);
            featureIds = Set.copyOf(BoundaryAssignmentBlocklist.effectiveFeatureIds(id, featureIds));
            georesourceIds = Set.copyOf(georesourceIds);
        }
    }

    public enum ResultType {
        UNBESCHRAENKT, TEILMENGE, KEIN_LESERECHT
    }

    /** No IDs on unrestricted/denied results; consumers must inspect resultType. */
    public record Resolution(ResultType resultType, Set<String> featureIds,
            Set<String> contributingGrantIds) {
        public Resolution {
            Objects.requireNonNull(resultType, "resultType");
            featureIds = Set.copyOf(featureIds);
            contributingGrantIds = Set.copyOf(contributingGrantIds);
            if (resultType != ResultType.TEILMENGE
                    && (!featureIds.isEmpty() || !contributingGrantIds.isEmpty())) {
                throw new IllegalArgumentException("Only subsets have contributing IDs");
            }
        }
    }

    private static String requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Missing identifier");
        }
        return id;
    }
}
