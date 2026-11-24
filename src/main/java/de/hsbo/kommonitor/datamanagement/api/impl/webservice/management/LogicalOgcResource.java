package de.hsbo.kommonitor.datamanagement.api.impl.webservice.management;

import de.hsbo.kommonitor.datamanagement.features.management.ResourceTypeEnum;
import java.util.Objects;

/** Internal identity only. The indicator public flag belongs to the exact join. */
public record LogicalOgcResource(ResourceTypeEnum resourceType, String resourceId,
                                 String spatialUnitId, boolean publicResource) {
    public LogicalOgcResource {
        Objects.requireNonNull(resourceType, "Logical resource type required");
        requireSegment(resourceId);
        if (resourceType == ResourceTypeEnum.INDICATOR) requireSegment(spatialUnitId);
        else if (spatialUnitId != null) throw new IllegalArgumentException("Unexpected spatial unit binding");
    }

    static String requireSegment(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]+"))
            throw new IllegalArgumentException("Invalid logical catalog identifier");
        return value;
    }
}
