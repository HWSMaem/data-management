package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

/** Immutable historical provenance, never a permission store. */
@Entity @Table(name="b3_private_result_revision") @Immutable
public class PrivateResultRevisionEntity {
    @Id public UUID id;
    @Column(name="indicator_id") public String indicatorId;
    @Column(name="spatial_unit_id") public String spatialUnitId;
    public long generation;
    @Column(name="producer_id") public String producerId;
    @Column(name="actor_subject") public String actorSubject;
    @Column(name="execution_id") public String executionId;
    @Column(name="execution_type") public String executionType;
    @Column(name="write_id") public UUID writeId;
    @Column(name="request_digest") public String requestDigest;
    @JdbcTypeCode(SqlTypes.JSON) public String manifest;
    @Column(name="manifest_digest") public String manifestDigest;
    @Column(name="created_at") public Instant createdAt;
}
