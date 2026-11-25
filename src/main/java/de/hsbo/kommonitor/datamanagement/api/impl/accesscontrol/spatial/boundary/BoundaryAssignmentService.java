package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantException;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessLocks;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/** Boundary calculation on the same Hibernate connection as the global grant lock and grant persistence. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class BoundaryAssignmentService {
    private static final Logger LOG = LoggerFactory.getLogger(BoundaryAssignmentService.class);
    private static final String CURRENT = "AKTUELL";
    private static final String ERROR = "FEHLER";
    private static final String MISSING = "REFERENZ_FEHLT";
    private static final String INVALID_SRID = "INVALID_SRID";
    @PersistenceContext
    private EntityManager entityManager;
    private final SpatialAccessLocks locks;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess privateResults;
    private final SpatialUnitsMetadataRepository spatialUnits;

    public BoundaryAssignmentService(SpatialAccessLocks locks,
                                     SpatialUnitsMetadataRepository spatialUnits) {
        this.locks = locks;
        this.spatialUnits = spatialUnits;
    }

    /**
     * The manager holds the global grant lock before resolving/authorizing both metadata entities. Validate
     * unknown references and physical SRIDs before changing any managed grant fields.
     * Other calculation failures are successful, persisted fail-closed assignments.
     */
    public void assignInput(SpatialAccessGrantEntity grant, MetadataSpatialUnitsEntity target,
                            MetadataSpatialUnitsEntity reference, String referenceFeatureId) {
        locks.acquireGlobal();
        locks.lockTargetRow(target.getDatasetId());
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        Calculation result = calculate(target, reference, referenceFeatureId);
        if (INVALID_SRID.equals(result.status())) throw SpatialAccessGrantException.invalidSpatialReference();
        if (MISSING.equals(result.status())) throw SpatialAccessGrantException.invalid();
        grant.setReferenceSpatialUnitId(reference.getDatasetId());
        grant.setReferenceFeatureId(referenceFeatureId);
        apply(grant, result);
        }
    }

    /**
     * The assignment updater calls this through the Spring bean within its new transaction, after acquiring
     * the global grant lock and loading the grant. No flush or transaction completion is hidden here.
     * Lists are deliberately untouched; deleted reference identifiers remain diagnostic.
     */
    public void recompute(SpatialAccessGrantEntity grant) {
        locks.acquireGlobal();
        if (grant.getReferenceSpatialUnitId() == null) return;
        MetadataSpatialUnitsEntity target = locks.lockTargetRow(grant.getSpatialUnitId());
        try (var privateResultLease = privateResults == null ? null : privateResults.writeLock()) {
        MetadataSpatialUnitsEntity reference = spatialUnits.findByDatasetId(grant.getReferenceSpatialUnitId());
        Calculation result;
        if (reference == null) result = missing();
        else if (target == null) result = failure();
        else result = calculate(target, reference, grant.getReferenceFeatureId());
        if (INVALID_SRID.equals(result.status())) result = failure();
        apply(grant, result);
        }
    }

    private void apply(SpatialAccessGrantEntity grant, Calculation result) {
        if (!CURRENT.equals(result.status())) {
            LOG.warn("Die räumliche Zuordnung ist nicht verfügbar. Die Kennungsmenge wird geleert.");
        }
        grant.setFeatureIds(result.ids());
        grant.setAssignmentStatus(result.status());
        grant.setAssignmentComputedAt(OffsetDateTime.now());
        grant.setAssignmentMessage(result.message());
        grant.setUpdatedAt(grant.getAssignmentComputedAt());
    }

    private Calculation calculate(MetadataSpatialUnitsEntity target, MetadataSpatialUnitsEntity reference,
                                  String referenceFeatureId) {
        return entityManager.unwrap(Session.class).doReturningWork(connection -> {
            // PostgreSQL otherwise aborts the complete request transaction on an SQL error,
            // making even the required FEHLER persistence impossible. No JPA writes occur
            // inside this savepoint, and the outer transaction and the global grant lock remain owned by Spring.
            var savepoint = connection.setSavepoint();
            try {
                var targetGeometry = geometry(connection, target.getDbTableName());
                var referenceGeometry = geometry(connection, reference.getDbTableName());
                if (targetGeometry == null || referenceGeometry == null) return invalidSrid();
                return query(connection, targetGeometry, referenceGeometry, referenceFeatureId);
            } catch (SQLException failure) {
                connection.rollback(savepoint);
                return failure();
            } finally {
                connection.releaseSavepoint(savepoint);
            }
        });
    }

    private GeometryColumn geometry(Connection connection, String table) throws SQLException {
        if (table == null || table.isEmpty()) return null;
        // Feature tables use public in DatabaseHelperUtil. Read the physical descriptor,
        // never the sridEpsg metadata or an assumed geometry column name.
        try (var statement = connection.prepareStatement("""
                SELECT g.f_geometry_column, g.srid
                FROM public.geometry_columns g
                WHERE g.f_table_schema = 'public' AND g.f_table_name = ?
                  AND g.srid > 0 AND EXISTS (SELECT 1 FROM public.spatial_ref_sys s WHERE s.srid = g.srid)
                """)) {
            statement.setString(1, table);
            try (var result = statement.executeQuery()) {
                if (!result.next()) return null;
                var column = new GeometryColumn(table, result.getString(1), result.getInt(2));
                if (result.next()) throw new SQLException("Ambiguous geometry descriptor");
                return column;
            }
        }
    }

    private Calculation query(Connection connection, GeometryColumn target, GeometryColumn reference,
                              String referenceFeatureId) throws SQLException {
        // Only metadata-derived identifiers enter the statement text. The reference ID
        // and descriptor SRIDs are bound values. DISTINCT ON includes historical-only IDs.
        String sql = """
                WITH reference_latest AS MATERIALIZED (
                    SELECT %s AS geom FROM %s WHERE "ID" = ?
                    ORDER BY "validStartDate" DESC NULLS LAST LIMIT 1
                ), target_latest AS MATERIALIZED (
                    SELECT DISTINCT ON ("ID") "ID" AS id, %s AS geom FROM %s
                    WHERE "ID" IS NOT NULL AND "ID" <> ''
                    ORDER BY "ID", "validStartDate" DESC NULLS LAST
                ), reference_area AS MATERIALIZED (
                    SELECT ST_CollectionExtract(ST_MakeValid(geom), 3) AS area FROM reference_latest
                ), state AS MATERIALIZED (
                    SELECT CASE
                      WHEN NOT EXISTS (SELECT 1 FROM reference_latest) THEN 'REFERENZ_FEHLT'
                      WHEN EXISTS (SELECT 1 FROM reference_latest WHERE geom IS NOT NULL AND ST_SRID(geom) <> ?)
                        OR EXISTS (SELECT 1 FROM target_latest WHERE geom IS NOT NULL AND ST_SRID(geom) <> ?)
                        THEN 'INVALID_SRID'
                      WHEN COALESCE((SELECT ST_IsEmpty(area) FROM reference_area), TRUE) THEN 'FEHLER'
                      ELSE 'AKTUELL' END AS status
                ), target_areas AS MATERIALIZED (
                    SELECT id, ST_CollectionExtract(ST_MakeValid(geom), 3) AS area FROM target_latest
                )
                SELECT state.status, assigned.id FROM state LEFT JOIN LATERAL (
                    SELECT t.id FROM target_areas t CROSS JOIN reference_area r
                    WHERE CASE WHEN state.status <> 'AKTUELL' OR t.area IS NULL OR ST_IsEmpty(t.area)
                      THEN FALSE ELSE ST_Covers(r.area, ST_PointOnSurface(
                        CASE WHEN ST_SRID(t.area) = ST_SRID(r.area) THEN t.area
                             ELSE ST_Transform(t.area, ST_SRID(r.area)) END)) END
                ) assigned ON TRUE ORDER BY assigned.id
                """.formatted(quote(reference.column()), reference.quotedTable(),
                quote(target.column()), target.quotedTable());
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, referenceFeatureId);
            statement.setInt(2, reference.srid());
            statement.setInt(3, target.srid());
            try (var result = statement.executeQuery()) {
                Set<String> ids = new LinkedHashSet<>();
                String status = ERROR;
                while (result.next()) {
                    status = result.getString(1);
                    String id = result.getString(2);
                    if (id != null) ids.add(id);
                }
                return switch (status) {
                    case CURRENT -> new Calculation(CURRENT, ids, "");
                    case MISSING -> missing();
                    case INVALID_SRID -> invalidSrid();
                    default -> failure();
                };
            }
        }
    }

    private static Calculation failure() {
        return new Calculation(ERROR, Set.of(), "Die räumliche Zuordnung konnte nicht berechnet werden.");
    }
    private static Calculation missing() {
        return new Calculation(MISSING, Set.of(), "Die Referenz ist nicht mehr verfügbar.");
    }
    private static Calculation invalidSrid() {
        return new Calculation(INVALID_SRID, Set.of(), "Das Koordinatensystem ist nicht verwendbar.");
    }
    private static String quote(String identifier) { return "\"" + identifier.replace("\"", "\"\"") + "\""; }
    private record GeometryColumn(String table, String column, int srid) {
        String quotedTable() { return "\"public\"." + quote(table); }
    }
    private record Calculation(String status, Set<String> ids, String message) { }
}
