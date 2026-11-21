package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A read-only projection. Only PrivateResultTransactions writes guard state. */
@Entity @Table(name="b3_private_result_guard") @IdClass(PrivateResultGuardEntity.Key.class) @Immutable
public class PrivateResultGuardEntity {
    @Id @Column(name="indicator_id") public String indicatorId;
    @Id @Column(name="spatial_unit_id") public String spatialUnitId;
    @Column(name="join_entry_id") public String joinEntryId;
    public String policy;
    public String state;
    public long generation;
    @Column(name="active_revision") public UUID activeRevision;
    @Column(name="pending_write_id") public UUID pendingWriteId;
    @Column(name="pending_revision") public UUID pendingRevision;
    @Column(name="updated_at") public Instant updatedAt;
    @Column(name="error_code") public String errorCode;
    public static class Key implements Serializable {
        public String indicatorId; public String spatialUnitId;
        public Key(){}
        public Key(String indicatorId,String spatialUnitId){this.indicatorId=indicatorId;this.spatialUnitId=spatialUnitId;}
        @Override public boolean equals(Object o){return o instanceof Key k&&Objects.equals(k.indicatorId,indicatorId)&&Objects.equals(k.spatialUnitId,spatialUnitId);}
        @Override public int hashCode(){return Objects.hash(indicatorId,spatialUnitId);}
    }
}
