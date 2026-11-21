package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentService;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentBlocklist;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.model.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
@Transactional
public class SpatialAccessGrantManager {
    private final SpatialAccessGrantRepository grants;
    private final SpatialUnitsMetadataRepository spatialUnits;
    private final GeoresourcesMetadataRepository georesources;
    private final OrganizationalUnitManager organizations;
    private final SpatialAccessLocks locks;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;
    @PersistenceContext
    private EntityManager entityManager;
    private final ObjectProvider<BoundaryAssignmentService> boundaryAssignments;

    public SpatialAccessGrantManager(SpatialAccessGrantRepository grants, SpatialUnitsMetadataRepository spatialUnits,
                                    GeoresourcesMetadataRepository georesources, OrganizationalUnitManager organizations,
                                    SpatialAccessLocks locks,
                                    ObjectProvider<BoundaryAssignmentService> boundaryAssignments) {
        this.grants = grants;
        this.spatialUnits = spatialUnits;
        this.georesources = georesources;
        this.organizations = organizations;
        this.locks = locks;
        this.boundaryAssignments = boundaryAssignments;
    }

    @Transactional(readOnly = true)
    public List<SpatialAccessGrantOverview> list(String spatialUnitId, String organizationalUnitId, AuthInfoProvider provider) {
        if (spatialUnitId != null) requireText(spatialUnitId);
        if (organizationalUnitId != null) requireText(organizationalUnitId);
        return grants.findAll().stream()
                .filter(g -> spatialUnitId == null || spatialUnitId.equals(g.getSpatialUnitId()))
                .filter(g -> organizationalUnitId == null || organizationalUnitId.equals(g.getOrganizationalUnitId()))
                .filter(g -> canManage(spatialUnits.findByDatasetId(g.getSpatialUnitId()), provider))
                .sorted(Comparator.comparing(g -> g.getId().toString()))
                .map(this::overview).toList();
    }

    @Transactional(readOnly = true)
    public SpatialAccessGrantOverview get(UUID id, AuthInfoProvider provider) {
        SpatialAccessGrantEntity grant = find(id);
        if (!canManage(spatialUnits.findByDatasetId(grant.getSpatialUnitId()), provider)) {
            throw SpatialAccessGrantException.notFound();
        }
        return overview(grant);
    }

    public SpatialAccessGrantOverview create(SpatialAccessGrantInput input, AuthInfoProvider provider) {
        locks.acquireGlobal();
        validateInput(input);
        MetadataSpatialUnitsEntity target = locks.lockTargetRow(input.getSpatialUnitId());
        if (target == null) throw SpatialAccessGrantException.invalid();
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        requireManage(target, provider);
        SpatialAccessGrantEntity grant = new SpatialAccessGrantEntity();
        grant.setSpatialUnitId(target.getDatasetId());
        replace(grant, input, target, provider);
        entityManager.persist(grant);
        entityManager.flush();
        return overview(grant);
        }
    }

    public SpatialAccessGrantOverview update(UUID id, SpatialAccessGrantInput input, AuthInfoProvider provider) {
        locks.acquireGlobal();
        SpatialAccessGrantEntity grant = find(id);
        MetadataSpatialUnitsEntity target = locks.lockTargetRow(grant.getSpatialUnitId());
        // Rights are always checked against the persisted target, before the replacement input.
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        requireManage(target, provider);
        validateInput(input);
        if (!grant.getSpatialUnitId().equals(input.getSpatialUnitId())) throw SpatialAccessGrantException.invalid();
        replace(grant, input, target, provider);
        entityManager.flush();
        return overview(grant);
        }
    }

    public void delete(UUID id, AuthInfoProvider provider) {
        locks.acquireGlobal();
        SpatialAccessGrantEntity grant = find(id);
        var target = locks.lockTargetRow(grant.getSpatialUnitId());
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        requireManage(target, provider);
        entityManager.remove(grant);
        entityManager.flush();
        }
    }

    private SpatialAccessGrantEntity find(UUID id) {
        if (id == null) throw SpatialAccessGrantException.invalid();
        return grants.findById(id).orElseThrow(SpatialAccessGrantException::notFound);
    }

    /** Authorize the caller before constructing the separate, role-free group context. */
    @Transactional(readOnly = true)
    public SpatialAccessGrantEffectiveType effective(String spatialUnitId, String organizationalUnitId,
            AuthInfoProvider caller, SpatialAccessResolver resolver) {
        requireText(spatialUnitId);
        requireText(organizationalUnitId);
        MetadataSpatialUnitsEntity target = spatialUnits.findByDatasetId(spatialUnitId);
        if (target == null) throw SpatialAccessGrantException.notFound();
        requireManage(target, caller);
        var group = organizations.getOrganizationalUnits(caller).stream()
                .filter(o -> organizationalUnitId.equals(o.getOrganizationalUnitId()))
                .findFirst().orElseThrow(SpatialAccessGrantException::notFound);
        var context = new de.hsbo.kommonitor.datamanagement.auth.provider.scoped.GroupScopedAuthInfoProvider(group.getName());
        var resolution = resolver.resolveSpatialUnits(target, context,
                SpatialAccessResolver.ReadAccess.fromProvider(target, context),
                de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialAccessFilter.snapshot(grants));
        var result = new SpatialAccessGrantEffectiveType(
                SpatialAccessGrantEffectiveType.ResultTypeEnum.valueOf(resolution.resultType().name()),
                resolution.contributingGrantIds().stream().map(UUID::fromString)
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
        if (resolution.resultType() == SpatialAccessResolver.ResultType.TEILMENGE) {
            result.setFeatureIds(new LinkedHashSet<>(resolution.featureIds()));
        }
        return result;
    }

    private void replace(SpatialAccessGrantEntity grant, SpatialAccessGrantInput input,
                         MetadataSpatialUnitsEntity target, AuthInfoProvider provider) {
        if (organizations.getOrganizationalUnits(provider).stream()
                .noneMatch(o -> input.getOrganizationalUnitId().equals(o.getOrganizationalUnitId()))) {
            throw SpatialAccessGrantException.invalid();
        }
        Set<String> previous = grant.getGeoresourceIds();
        Set<String> requested = input.getGeoresourceIds() == null ? Set.of() : input.getGeoresourceIds();
        for (String id : new TreeSet<>(requested)) {
            if (!previous.contains(id)) {
                var resource = georesources.findByDatasetId(id);
                if (resource == null || !canManage(resource, provider)) throw SpatialAccessGrantException.invalid();
            }
        }
        applySelection(grant, input, target, provider);
        BoundaryAssignmentBlocklist.trackRequestPersistence(grant);
        grant.setOrganizationalUnitId(input.getOrganizationalUnitId());
        grant.setName(input.getName());
        grant.setUpdatedAt(OffsetDateTime.now());
        grant.removeGeoresourcesExcept(requested);
        // Flush removed links before reserving bindings. The cleanup trigger also covers group cascades.
        entityManager.flush();
        for (String id : new TreeSet<>(requested)) {
            reserveBinding(id, grant.getSpatialUnitId());
            grant.addGeoresource(id);
        }
    }

    /** Boundary package extends this single selection point in the existing request transaction. */
    protected void applySelection(SpatialAccessGrantEntity grant, SpatialAccessGrantInput input,
                                  MetadataSpatialUnitsEntity target, AuthInfoProvider provider) {
        if (input.getFeatureIds() == null) {
            MetadataSpatialUnitsEntity reference = spatialUnits.findByDatasetId(input.getReferenceSpatialUnitId());
            if (reference == null) throw SpatialAccessGrantException.invalid();
            if (!provider.hasGlobalAdminPermissions() && !provider.checkPermissions(reference, PermissionLevelType.VIEWER)) {
                throw SpatialAccessGrantException.forbidden();
            }
            boundaryAssignments.getObject().assignInput(grant, target, reference, input.getReferenceFeatureId());
            return;
        }
        validateFeatureIds(target, input.getFeatureIds());
        grant.setFeatureIds(input.getFeatureIds());
        grant.setReferenceSpatialUnitId(null);
        grant.setReferenceFeatureId(null);
        grant.setAssignmentStatus(null);
        grant.setAssignmentComputedAt(null);
        grant.setAssignmentMessage(null);
    }

    private void validateFeatureIds(MetadataSpatialUnitsEntity target, Set<String> ids) {
        if (ids.isEmpty()) return;
        String table = target.getDbTableName();
        if (table == null || table.isEmpty()) throw SpatialAccessGrantException.invalid();
        // Identifiers come exclusively from metadata. Every submitted feature ID is a bound value.
        String quotedTable = "\"" + table.replace("\"", "\"\"") + "\"";
        entityManager.unwrap(Session.class).doReturningWork(connection -> {
            try (var statement = connection.prepareStatement("SELECT 1 FROM " + quotedTable + " WHERE \"ID\" = ? LIMIT 1")) {
                for (String id : ids) {
                    statement.setString(1, id);
                    try (var result = statement.executeQuery()) {
                        if (!result.next()) throw SpatialAccessGrantException.invalid();
                    }
                }
            }
            return null;
        });
    }

    private void reserveBinding(String georesourceId, String spatialUnitId) {
        entityManager.unwrap(Session.class).doReturningWork(connection -> {
            try (var insert = connection.prepareStatement("INSERT INTO b3_georesource_spatial_binding(georesource_id, spatial_unit_id) VALUES (?, ?) ON CONFLICT (georesource_id) DO NOTHING")) {
                insert.setString(1, georesourceId);
                insert.setString(2, spatialUnitId);
                insert.executeUpdate();
            }
            try (var select = connection.prepareStatement("SELECT spatial_unit_id FROM b3_georesource_spatial_binding WHERE georesource_id = ? FOR UPDATE")) {
                select.setString(1, georesourceId);
                try (var result = select.executeQuery()) {
                    if (!result.next() || !spatialUnitId.equals(result.getString(1))) throw SpatialAccessGrantException.invalid();
                }
            }
            return null;
        });
    }

    protected SpatialAccessGrantOverview overview(SpatialAccessGrantEntity grant) {
        var result = new SpatialAccessGrantOverview(grant.getId(), grant.getSpatialUnitId(), grant.getOrganizationalUnitId(),
                grant.getName(), new LinkedHashSet<>(grant.getFeatureIds()), grant.getGeoresourceIds(),
                grant.getCreatedAt(), grant.getUpdatedAt());
        if (grant.getReferenceSpatialUnitId() != null) {
            result.referenceSpatialUnitId(grant.getReferenceSpatialUnitId())
                    .referenceFeatureId(grant.getReferenceFeatureId())
                    .assignmentStatus(SpatialAccessGrantOverview.AssignmentStatusEnum.fromValue(grant.getAssignmentStatus()))
                    .assignmentComputedAt(grant.getAssignmentComputedAt())
                    .assignmentMessage(grant.getAssignmentMessage());
        }
        return result;
    }

    private boolean canManage(de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity target, AuthInfoProvider provider) {
        return target != null && (provider.hasGlobalAdminPermissions() || provider.checkPermissions(target, PermissionLevelType.CREATOR));
    }
    private void requireManage(MetadataSpatialUnitsEntity target, AuthInfoProvider provider) {
        if (!canManage(target, provider)) throw SpatialAccessGrantException.forbidden();
    }

    /** Explicit validation is required: the generated oneOf and Bean Validation do not enforce this contract. */
    public static void validateInput(SpatialAccessGrantInput input) {
        if (input == null) throw SpatialAccessGrantException.invalid();
        requireText(input.getSpatialUnitId());
        requireText(input.getOrganizationalUnitId());
        requireText(input.getName());
        boolean list = input.getFeatureIds() != null;
        boolean reference = input.getReferenceSpatialUnitId() != null || input.getReferenceFeatureId() != null;
        if (list == reference) throw SpatialAccessGrantException.invalid();
        if (reference) {
            requireText(input.getReferenceSpatialUnitId());
            requireText(input.getReferenceFeatureId());
            if (input.getSpatialUnitId().equals(input.getReferenceSpatialUnitId())) throw SpatialAccessGrantException.invalid();
        }
        if (list) input.getFeatureIds().forEach(SpatialAccessGrantManager::requireText);
        if (input.getGeoresourceIds() == null) throw SpatialAccessGrantException.invalid();
        input.getGeoresourceIds().forEach(SpatialAccessGrantManager::requireText);
    }
    private static void requireText(String value) {
        if (value == null || value.isEmpty()) throw SpatialAccessGrantException.invalid();
    }
}
