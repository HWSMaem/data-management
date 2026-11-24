package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException;

/** Data is already committed. A retry must reconcile the catalog, never replay the write. */
public final class OgcPublicationException extends ApiException {
    public OgcPublicationException() {
        this("Data commit completed; OGC publication failed. Retry the identical writeId.");
    }

    private OgcPublicationException(String message) {
        super(503, message);
    }

    static OgcPublicationException committedData() {
        return new OgcPublicationException("Data commit completed; OGC publication failed. Reconcile the OGC catalog.");
    }
}
