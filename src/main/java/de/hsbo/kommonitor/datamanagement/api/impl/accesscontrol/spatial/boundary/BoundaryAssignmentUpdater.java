package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Change registration, retry ownership and commit-aware fail-closed state. */
@Component
public class BoundaryAssignmentUpdater {
    private static final Logger LOG = LoggerFactory.getLogger(BoundaryAssignmentUpdater.class);
    private final BoundaryAssignmentTransactions transactions;
    private final Set<String> pendingLevels = new LinkedHashSet<>();
    private volatile boolean initialized;

    public BoundaryAssignmentUpdater(BoundaryAssignmentTransactions transactions) { this.transactions = transactions; }

    public interface Registration extends AutoCloseable { @Override void close(); }

    /** Without a transaction the scope closes in finally, including failures after partial commits. */
    public static Registration register(BoundaryAssignmentUpdater updater, String level) {
        // Optional provider permits existing isolated list-only contexts without boundary beans.
        if (updater == null) return () -> { };
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public int getOrder() {
                    // The old write has physically completed and released its session
                    // lease before this callback enters the updater monitor/new grant-lock transaction.
                    return de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.COMPLETION_RELEASE_ORDER + 1;
                }
                @Override public void afterCompletion(int status) { updater.updateFor(level); }
            });
            return () -> { };
        }
        return () -> updater.updateFor(level);
    }

    public boolean isInitialized() { return initialized; }

    public synchronized void synchronizeAll() {
        if (discoverAndUpdate(null)) {
            initialized = true;
            BoundaryAssignmentBlocklist.discoveryFailed(!pendingLevels.isEmpty());
        }
    }

    public synchronized void updateFor(String level) {
        pendingLevels.add(level);
        if (discoverAndUpdate(level)) pendingLevels.remove(level);
        BoundaryAssignmentBlocklist.discoveryFailed(!pendingLevels.isEmpty());
    }

    public synchronized void retryPending() {
        if (!initialized) synchronizeAll();
        for (String level : Set.copyOf(pendingLevels)) updateFor(level);
        for (UUID id : BoundaryAssignmentBlocklist.pending()) updateOne(id);
    }

    private boolean discoverAndUpdate(String level) {
        try {
            for (UUID id : transactions.affected(level)) updateOne(id);
            return true;
        } catch (RuntimeException failure) {
            BoundaryAssignmentBlocklist.discoveryFailed(true);
            LOG.error("Die räumlichen Zuordnungen konnten nicht ermittelt werden. Wiederholung ist vorgemerkt.");
            return false;
        }
    }

    private void updateOne(UUID id) {
        try {
            transactions.recompute(id);
            BoundaryAssignmentBlocklist.persisted(id);
        } catch (RuntimeException failure) {
            try {
                transactions.markFailed(id);
                BoundaryAssignmentBlocklist.persisted(id);
                LOG.warn("Die räumliche Zuordnung ist fehlgeschlagen. Der gespeicherte Beitrag ist leer.");
            } catch (RuntimeException storageFailure) {
                BoundaryAssignmentBlocklist.block(id);
                LOG.error("Die räumliche Zuordnung konnte nicht gespeichert werden. Der Beitrag bleibt gesperrt.");
            }
        }
    }
}
