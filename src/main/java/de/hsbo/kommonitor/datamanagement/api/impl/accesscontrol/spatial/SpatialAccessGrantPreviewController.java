package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.api.SpatialAccessGrantPreviewApi;
import de.hsbo.kommonitor.datamanagement.api.impl.BasePathController;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantEffectiveType;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantError;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** The preview operation is disjoint from the five CRUD operations. */
@RestController
public class SpatialAccessGrantPreviewController extends BasePathController implements SpatialAccessGrantPreviewApi {
    private final SpatialAccessGrantManager manager;
    private final AuthInfoProviderFactory providers;
    private final SpatialAccessResolver resolver;

    public SpatialAccessGrantPreviewController(SpatialAccessGrantManager manager, AuthInfoProviderFactory providers,
                                               SpatialAccessResolver resolver) {
        this.manager = manager;
        this.providers = providers;
        this.resolver = resolver;
    }

    @Override
    public ResponseEntity<SpatialAccessGrantEffectiveType> getEffectiveSpatialAccessGrant(String spatialUnitId,
                                                                                       String organizationalUnitId) {
        return ResponseEntity.ok(manager.effective(spatialUnitId, organizationalUnitId,
                providers.createAuthInfoProvider(), resolver));
    }

    @ExceptionHandler(SpatialAccessGrantException.class)
    public ResponseEntity<SpatialAccessGrantError> grantError(SpatialAccessGrantException exception) {
        return ResponseEntity.status(exception.getStatus()).body(exception.body());
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<SpatialAccessGrantError> malformedInput(Exception exception) {
        return grantError(SpatialAccessGrantException.invalid());
    }
}
