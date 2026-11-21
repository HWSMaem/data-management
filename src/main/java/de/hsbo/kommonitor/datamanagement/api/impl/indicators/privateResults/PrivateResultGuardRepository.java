package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;
import org.springframework.data.repository.Repository;
import java.util.Optional;
/** Read-only repository surface. Fresh writer reads use JDBC, never cached JPA state. */
public interface PrivateResultGuardRepository extends Repository<PrivateResultGuardEntity,PrivateResultGuardEntity.Key> {
    Optional<PrivateResultGuardEntity> findByIndicatorIdAndSpatialUnitId(String indicatorId,String spatialUnitId);
}
