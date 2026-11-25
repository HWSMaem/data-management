package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantError;
import org.springframework.http.HttpStatus;

/** Safe API errors never carry resource identifiers or database diagnostics. */
public class SpatialAccessGrantException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private SpatialAccessGrantException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
    public HttpStatus getStatus() { return status; }
    public SpatialAccessGrantError body() { return new SpatialAccessGrantError(code, getMessage()); }
    public static SpatialAccessGrantException invalid() {
        return new SpatialAccessGrantException(HttpStatus.BAD_REQUEST, "INVALID_GRANT", "Die Freigabe enthält unzulässige Angaben.");
    }
    public static SpatialAccessGrantException invalidSpatialReference() {
        return new SpatialAccessGrantException(HttpStatus.BAD_REQUEST, "INVALID_SPATIAL_REFERENCE",
                "Das Koordinatensystem der Raumebene oder des Referenzgebiets ist nicht verwendbar. Bitte die Koordinatenangaben der Raumebene prüfen.");
    }
    public static SpatialAccessGrantException forbidden() {
        return new SpatialAccessGrantException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Für diesen Vorgang fehlt die Berechtigung.");
    }
    public static SpatialAccessGrantException notFound() {
        return new SpatialAccessGrantException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Der angefragte Eintrag ist nicht verfügbar.");
    }
    public static SpatialAccessGrantException targetHasGrants() {
        return new SpatialAccessGrantException(HttpStatus.CONFLICT, "TARGET_HAS_GRANTS", "Vor dem Löschen der Raumebene müssen ihre Freigaben entfernt werden.");
    }
}
