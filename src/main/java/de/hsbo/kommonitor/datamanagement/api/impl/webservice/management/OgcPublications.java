package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Runs catalog changes synchronously after a data operation and its physical leases finish. */
public final class OgcPublications {
    private static final Logger LOG = LoggerFactory.getLogger(OgcPublications.class);
    private static final ThreadLocal<List<Publication>> REQUEST = new ThreadLocal<>();

    private OgcPublications() { }

    @FunctionalInterface
    public interface DataWrite<T> {
        T run() throws Exception;
    }

    public record Binding(String layer, String title, LogicalOgcResource resource) { }

    public static <T> T complete(DataWrite<T> write) throws Exception {
        if (REQUEST.get() != null) {
            return write.run();
        }
        List<Publication> publications = new ArrayList<>();
        T result;
        REQUEST.set(publications);
        try {
            result = write.run();
        } finally {
            REQUEST.remove();
        }
        OgcPublicationException publicationFailure = null;
        for (Publication publication : publications) {
            if (!publication.committed) {
                continue;
            }
            try {
                publication.run();
            } catch (Exception failure) {
                LOG.warn("Committed data could not be reconciled with the OGC catalog", failure);
                if (publicationFailure == null) {
                    publicationFailure = OgcPublicationException.committedData();
                }
                publicationFailure.addSuppressed(failure);
            }
        }
        if (publicationFailure != null) {
            throw publicationFailure;
        }
        return result;
    }

    public static void schedule(OGCWebServiceManager manager, Supplier<Binding> latestBinding) {
        if (!manager.logicalPublicationEnabled()) {
            return;
        }
        var publications = REQUEST.get();
        if (publications == null || !TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Logical OGC publication requires a managed data write");
        }
        var publication = new Publication(manager, latestBinding);
        TransactionSynchronizationManager.registerSynchronization(publication);
        publications.add(publication);
    }

    private static final class Publication implements TransactionSynchronization {
        private final OGCWebServiceManager manager;
        private final Supplier<Binding> latestBinding;
        private boolean committed;

        private Publication(OGCWebServiceManager manager, Supplier<Binding> latestBinding) {
            this.manager = manager;
            this.latestBinding = latestBinding;
        }

        @Override
        public void afterCompletion(int status) {
            committed = status == STATUS_COMMITTED;
        }

        private void run() throws Exception {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                throw new IllegalStateException("OGC publication requires completed data transaction");
            }
            Binding binding = latestBinding.get();
            if (binding == null) {
                return; // Another committed operation removed or closed the resource.
            }
            var store = DatabaseHelperUtil.getPostGisDataStore();
            if (store == null) {
                throw new IOException("Native OGC schema unavailable");
            }
            try {
                if (!manager.publishLogicalLayer(binding.layer(), binding.title(), binding.resource(),
                        store.getSchema(binding.layer()))) {
                    throw new IOException("Logical OGC publication did not complete");
                }
            } finally {
                store.dispose();
            }
        }
    }
}
