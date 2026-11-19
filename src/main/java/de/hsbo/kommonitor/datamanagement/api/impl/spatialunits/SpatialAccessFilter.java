package de.hsbo.kommonitor.datamanagement.api.impl.spatialunits;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataGeoresourcesEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import de.hsbo.kommonitor.datamanagement.features.management.SpatialFeatureDatabaseHandler.FeatureFilter;

import java.sql.Date;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Adapts a complete persisted snapshot to the spatial access resolver. Call after the existing read check. */
public final class SpatialAccessFilter {
    private static final SpatialAccessResolver RESOLVER = new SpatialAccessResolver();

    private SpatialAccessFilter() { }

    /** Must run in the calling manager's transaction, including lazy grant collections.
     * Lookup failures propagate. Never turn a failed lookup into an absent grant.
     * The reference-assignment integration must project blocked grants here with empty IDs.
     */
    public static List<Grant> snapshot(SpatialAccessGrantRepository repository) {
        return repository.findAll().stream().map(grant -> new Grant(grant.getId().toString(),
                grant.getSpatialUnitId(), grant.getOrganizationalUnitId(),
                grant.getFeatureIds(), grant.getGeoresourceIds())).toList();
    }

    public static Resolution indicator(IndicatorSpatialUnitJoinEntity join, AuthInfoProvider auth,
            List<Grant> grants) {
        // The public join path historically rejects only FALSE, so NULL passes there.
        ReadAccess access = auth == null ? new ReadAccess(!Boolean.FALSE.equals(join.isPublic()), true)
                : ReadAccess.fromProvider(join, auth);
        return RESOLVER.resolveIndicatorFeatures(join, auth, access, grants);
    }

    public static FeatureFilter spatialUnit(MetadataSpatialUnitsEntity unit, AuthInfoProvider auth,
            SpatialAccessGrantRepository repository) {
        ReadAccess access = auth == null ? new ReadAccess(Boolean.TRUE.equals(unit.isPublic()), true)
                : ReadAccess.fromProvider(unit, auth);
        return ids(RESOLVER.resolveSpatialUnits(unit, auth, access, snapshot(repository)));
    }

    public static FeatureFilter ids(Resolution resolution) {
        return resolution.resultType() == ResultType.UNBESCHRAENKT ? FeatureFilter.unrestricted()
                : FeatureFilter.ids(resolution.featureIds());
    }

    /** Selects only explicit links and uses one date for every resource record.
     * PostGIS tests intersection with any allowed area, equivalent to their union.
     * Only database-owned table names are quoted into SQL; IDs and dates are bound.
     */
    public static FeatureFilter georesource(MetadataGeoresourcesEntity resource, AuthInfoProvider auth,
            SpatialAccessGrantRepository repository, SpatialUnitsMetadataRepository units,
            LocalDate referenceDate) throws Exception {
        List<Grant> grants = snapshot(repository);
        ReadAccess access = auth == null ? new ReadAccess(Boolean.TRUE.equals(resource.isPublic()), true)
                : ReadAccess.fromProvider(resource, auth);
        Resolution resolution = RESOLVER.resolveGeoresource(resource, auth, access, grants);
        if (resolution.resultType() == ResultType.UNBESCHRAENKT) return FeatureFilter.unrestricted();
        if (resolution.featureIds().isEmpty()) return FeatureFilter.ids(Set.of());
        String targetId = grants.stream().filter(g -> g.georesourceIds().contains(resource.getDatasetId()))
                .map(Grant::spatialUnitId).findFirst().orElseThrow();
        MetadataSpatialUnitsEntity target = units.findByDatasetId(targetId);
        if (target == null) throw new IllegalStateException("Missing spatial access target");
        String sql = "SELECT g.\"fid\" FROM " + quote(resource.getDbTableName()) + " g WHERE EXISTS (SELECT 1 FROM "
                + quote(target.getDbTableName()) + " s WHERE s.\"ID\" IN ("
                + String.join(",", java.util.Collections.nCopies(resolution.featureIds().size(), "?"))
                + ") AND s.\"validStartDate\"::date <= ? AND (s.\"validEndDate\" IS NULL OR s.\"validEndDate\"::date >= ?)"
                + " AND ST_Intersects(g.\"geometry\", ST_Transform(s.\"geometry\", ST_SRID(g.\"geometry\"))))";
        Set<String> records = new LinkedHashSet<>();
        try (var connection = DatabaseHelperUtil.getJdbcConnection(); var statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (String id : resolution.featureIds()) statement.setString(index++, id);
            Date date = Date.valueOf(referenceDate == null ? LocalDate.now() : referenceDate);
            statement.setDate(index++, date);
            statement.setDate(index, date);
            try (var result = statement.executeQuery()) {
                while (result.next()) records.add(resource.getDbTableName() + "." + result.getString(1));
            }
        }
        return FeatureFilter.records(records);
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
