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

    private record Outcome(Set<UUID> grants, boolean successful) { }
    private Outcome lastOutcome;

    /** Only register constructs this proof; callers cannot supply a permissive implementation. */
    public static final class Registration implements AutoCloseable {
        private final BoundaryAssignmentUpdater updater;
        private final String level;
        private final boolean synchronous;
        private volatile Outcome outcome;
        private TransactionSynchronization synchronization;
        private boolean closed;
        private Registration(BoundaryAssignmentUpdater updater,String level,boolean synchronous) { this.updater=updater;this.level=level;this.synchronous=synchronous; }
        void update() { outcome=updater.observe(level); }
        @Override public void close() { if(synchronous&&!closed){closed=true;update();} }
        public boolean completedSuccessfully() { return outcome!=null&&outcome.successful(); }
        public void requireRegisteredCurrent(String expectedLevel) {
            if(!level.equals(expectedLevel)||synchronization==null||outcome!=null||!TransactionSynchronizationManager.isSynchronizationActive()||!TransactionSynchronizationManager.getSynchronizations().contains(synchronization))throw new IllegalStateException("Boundary registration belongs to another spatial transaction");
        }
        public void requireSuccessfulCurrent(String expectedLevel) {
            if(!level.equals(expectedLevel))throw new IllegalStateException("Boundary registration belongs to another level");
            if(!completedSuccessfully())throw new IllegalStateException("Boundary completion failed or did not run");
            updater.transactions.requireSuccessfulCurrent(level,outcome.grants());
        }
    }

    /** Without a transaction the scope closes in finally, including failures after partial commits. */
    public static Registration register(BoundaryAssignmentUpdater updater, String level) {
        // Optional provider permits existing isolated list-only contexts without boundary beans.
        if (updater == null) return new Registration(null,level,false);
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            var completion=new Registration(updater,level,false);
            completion.synchronization=new TransactionSynchronization() {
                @Override public int getOrder() {
                    // The old write has physically completed and released its session
                    // lease before this callback enters the updater monitor/new grant-lock transaction.
                    return de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.COMPLETION_RELEASE_ORDER + 1;
                }
                @Override public void afterCompletion(int status) { completion.update(); }
            };
            TransactionSynchronizationManager.registerSynchronization(completion.synchronization);
            return completion;
        }
        return new Registration(updater,level,true);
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
        lastOutcome=discoverOutcome(level);
        if (lastOutcome!=null) pendingLevels.remove(level);
        BoundaryAssignmentBlocklist.discoveryFailed(!pendingLevels.isEmpty());
    }

    private synchronized Outcome observe(String level) {
        lastOutcome=null;
        try { updateFor(level);return lastOutcome; }
        catch(RuntimeException failure) { BoundaryAssignmentBlocklist.discoveryFailed(true);return null; }
    }

    public synchronized void retryPending() {
        if (!initialized) synchronizeAll();
        for (String level : Set.copyOf(pendingLevels)) updateFor(level);
        for (UUID id : BoundaryAssignmentBlocklist.pending()) updateOne(id);
    }

    private boolean discoverAndUpdate(String level) {
        return discoverOutcome(level)!=null;
    }

    private Outcome discoverOutcome(String level) {
        try {
            Set<UUID> ids=new LinkedHashSet<>(transactions.affected(level));
            boolean successful=true;
            for (UUID id : ids) successful=updateOne(id)&&successful;
            return new Outcome(Set.copyOf(ids),successful);
        } catch (RuntimeException failure) {
            BoundaryAssignmentBlocklist.discoveryFailed(true);
            LOG.error("Die räumlichen Zuordnungen konnten nicht ermittelt werden. Wiederholung ist vorgemerkt.");
            return null;
        }
    }

    private boolean updateOne(UUID id) {
        try {
            boolean current=transactions.recompute(id);
            BoundaryAssignmentBlocklist.persisted(id);
            return current;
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
        return false;
    }
}
