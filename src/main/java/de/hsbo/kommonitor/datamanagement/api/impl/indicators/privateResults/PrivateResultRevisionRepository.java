package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;
import org.springframework.data.repository.Repository;
import java.util.Optional;
import java.util.UUID;
public interface PrivateResultRevisionRepository extends Repository<PrivateResultRevisionEntity,UUID> {
    Optional<PrivateResultRevisionEntity> findById(UUID id);
}
