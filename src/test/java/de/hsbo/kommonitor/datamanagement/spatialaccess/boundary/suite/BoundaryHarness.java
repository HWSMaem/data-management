package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.PostgisFixture;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Test-owned integration seam for integration, not a product implementation or an oracle.
 * The public no-arg adapter is selected with -Db3.boundary.harness=fully.qualified.Class.
 * Every method must invoke/observe the integrated product on the supplied disposable DB.
 * No mocks, expected-set lookup, copied assignment SQL, real IdP or shared services.
 */
public interface BoundaryHarness extends AutoCloseable {
    /** Wire the actual Spring/JPA/GeoTools components to this DB, without starting shared services. */
    void start(PostgisFixture database) throws Exception;

    /** Restore BoundaryFixture's original features/permissions and remove all grants/faults/blocks. */
    void reset() throws Exception;

    record Input(String target, String group, String name, List<String> featureIds,
                 String referenceLevel, String referenceId) { }

    /** Absent fields must remain null; do not normalize a list response to a reference response. */
    record Grant(UUID id, Set<String> featureIds, String referenceLevel, String referenceId,
                 String status, Instant computedAt, String message) { }

    record Reply(int status, Grant grant) { }

    /** Null id means POST, otherwise PUT; preserve omitted versus explicit empty featureIds. */
    Reply save(UUID id, Input input, JwtAuthenticationToken actor) throws Exception;
    Grant overview(UUID id) throws Exception;
    Grant persisted(UUID id) throws Exception;
    List<Grant> persistedGrants() throws Exception;

    enum WritePath { UPDATE_FEATURES, DELETE_ALL_FEATURES, DELETE_FEATURE_ID, DELETE_RECORD_ID, UPDATE_RECORD_ID }
    enum Fault { NONE, AFTER_FIRST_FEATURE_COMMIT, OGC, VIEW, CALCULATION, ERROR_STATUS_SAVE }

    /**
     * MOVE_TO_G2 writes a newer MOVED polygon (7.14,51.06)-(7.16,51.08).
     * EXPAND_G1 writes a newer G1 envelope (7,51)-(7.2,51.2), covering INSIDE_G2.
     * DELETE_LATEST_MOVED removes only its 2023 record, exposing the 2020 G1 record.
     * DELETE_G1 removes every version of G1. EMPTY_G1 writes an empty latest polygon.
     * DELETE_MOVED removes every MOVED version; DELETE_ALL_TARGETS clears the target table.
     * DELETE_ALL_REFERENCES clears the reference table; DELETE_LATEST_G1 removes only G1's
     * 2023 record, exposing its smaller 2020 polygon. EXPAND_G1 on UPDATE_RECORD_ID updates
     * the 2023 record in place, on UPDATE_FEATURES it adds a newer version.
     * The change must be submitted through the selected real SpatialUnitsManager path.
     */
    enum Change { MOVE_TO_G2, EXPAND_G1, DELETE_LATEST_MOVED, DELETE_G1, EMPTY_G1,
        DELETE_MOVED, DELETE_ALL_TARGETS, DELETE_ALL_REFERENCES, DELETE_LATEST_G1 }
    void write(WritePath path, Change change, Fault fault) throws Exception;
    void deleteReferenceLevel() throws Exception;

    /** Use the real updater, including its Spring proxy, not a direct calculation shortcut. */
    void recompute(UUID id) throws Exception;
    void restart() throws Exception;
    void fault(Fault fault) throws Exception;
    void retry() throws Exception;
    boolean blocked(UUID id) throws Exception;

    enum ReadPath { ALL_FEATURES, DATE_FEATURES, WITHOUT_GEOMETRY, SINGLE_FEATURE,
        SINGLE_RECORD, INDICATOR_VALUES, GEOPACKAGE }
    /**
     * Exercise real HTTP controller/filter paths, with restricted kommune_a read rights.
     * INDICATOR_VALUES/GEOPACKAGE use an adapter-created synthetic indicator joined to TARGET.
     * Single probes request featureId (technical fid resolved from its newest fixture record).
     * Collections report decoded IDs (GeoPackage decoded too), ignoring featureId.
     */
    record Read(int status, Set<String> featureIds) { }
    Read read(ReadPath path, JwtAuthenticationToken actor, String featureId) throws Exception;

    enum Race { TWO_FEATURE_WRITES, CREATE_VS_WRITE, LIST_TO_REFERENCE_VS_WRITE,
        UPDATE_VS_RECOMPUTE, UPDATE_VS_STARTUP }
    record Event(String transaction, String operation) { }
    /**
     * Deterministic barriers, bounded waits, two independent DB connections; no sleep-based race.
     * Each run ends with a newest MOVED version in G2. first=0/1 forces each winning order.
     * events are actual LOCK_G7, ROW_LOCK, READ_FEATURES, READ_GRANT, SAVE observations.
     * Transaction labels must be actual DB transaction IDs, never invented test labels.
     */
    record RaceResult(Grant grant, boolean newestMovedInG2, List<Event> events,
                      boolean bothCompleted) { }
    RaceResult race(Race race, int first) throws Exception;

    /** Observe a second connection trying the global grant lock after callback, after flush, and after outer finish. */
    record LockLifetime(boolean blockedAfterCallback, boolean blockedAfterFlush,
                        boolean acquiredAfterFinish, String lockTransaction,
                        String featureReadTransaction, String grantSaveTransaction) { }
    LockLifetime lockLifetime(boolean rollback) throws Exception;

    /** Restart with old persisted IDs and failed status storage; probe reads before releasing fault. */
    record Startup(boolean readsReleasedBeforeSync, Set<String> visibleDuringFailure,
                   boolean blockedDuringFailure, Grant recovered) { }
    Startup restartWithStorageFailure(UUID id) throws Exception;

    @Override void close() throws Exception;
}
