package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "b3_spatial_access_grant_georesource")
@IdClass(SpatialAccessGrantGeoresourceEntity.Key.class)
public class SpatialAccessGrantGeoresourceEntity {
    @Id @Column(name = "grant_id")
    private UUID grantId;
    @Id @Column(name = "georesource_id")
    private String georesourceId;
    @Column(name = "spatial_unit_id", nullable = false)
    private String spatialUnitId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grant_id", insertable = false, updatable = false)
    private SpatialAccessGrantEntity grant;

    protected SpatialAccessGrantGeoresourceEntity() { }
    SpatialAccessGrantGeoresourceEntity(SpatialAccessGrantEntity grant, String georesourceId) {
        this.grant = grant;
        this.grantId = grant.getId();
        this.spatialUnitId = grant.getSpatialUnitId();
        this.georesourceId = georesourceId;
    }
    public String getGeoresourceId() { return georesourceId; }

    public static class Key implements Serializable {
        public UUID grantId;
        public String georesourceId;
        public Key() { }
        @Override public boolean equals(Object other) {
            return other instanceof Key k && Objects.equals(grantId, k.grantId)
                    && Objects.equals(georesourceId, k.georesourceId);
        }
        @Override public int hashCode() { return Objects.hash(grantId, georesourceId); }
    }
}
