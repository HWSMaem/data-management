package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantError;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = SpatialAccessGrantsController.class)
public class SpatialAccessGrantErrorAdvice {
    @ExceptionHandler(SpatialAccessGrantException.class)
    public ResponseEntity<SpatialAccessGrantError> grantError(SpatialAccessGrantException exception) {
        return ResponseEntity.status(exception.getStatus()).body(exception.body());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<SpatialAccessGrantError> malformedInput(Exception exception) {
        return grantError(SpatialAccessGrantException.invalid());
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConstraintViolationException.class})
    public ResponseEntity<SpatialAccessGrantError> constraintFailure(RuntimeException exception) {
        // This advice applies exclusively to the new grant CRUD operations. Transaction rollback has completed.
        return grantError(SpatialAccessGrantException.invalid());
    }
}
