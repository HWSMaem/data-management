package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SpatialAccessGrantRepository extends JpaRepository<SpatialAccessGrantEntity, UUID> {
    boolean existsBySpatialUnitId(String spatialUnitId);
    List<SpatialAccessGrantEntity> findBySpatialUnitId(String spatialUnitId);
    List<SpatialAccessGrantEntity> findByOrganizationalUnitId(String organizationalUnitId);
}
