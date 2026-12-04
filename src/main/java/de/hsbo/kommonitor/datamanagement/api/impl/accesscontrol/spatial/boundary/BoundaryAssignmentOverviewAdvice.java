package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantsController;
import de.hsbo.kommonitor.datamanagement.model.SpatialAccessGrantOverview;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.Collection;
import java.util.Set;

/** Boundary assignment response projection. Never alter the persisted entity or claim a successful calculation. */
@RestControllerAdvice(assignableTypes = SpatialAccessGrantsController.class)
public class BoundaryAssignmentOverviewAdvice implements ResponseBodyAdvice<Object> {
    @Override public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType mediaType,
            Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof SpatialAccessGrantOverview overview) project(overview);
        else if (body instanceof Collection<?> overviews) overviews.forEach(value -> {
            if (value instanceof SpatialAccessGrantOverview overview) project(overview);
        });
        return body;
    }

    private void project(SpatialAccessGrantOverview overview) {
        if (overview.getId() != null && overview.getReferenceSpatialUnitId() != null
                && BoundaryAssignmentBlocklist.isBlocked(overview.getId().toString())) {
            overview.setFeatureIds(Set.of());
            overview.setAssignmentStatus(SpatialAccessGrantOverview.AssignmentStatusEnum.FEHLER);
            overview.setAssignmentMessage("Die räumliche Zuordnung ist gesperrt. Die Speicherung wird wiederholt.");
        }
    }
}
