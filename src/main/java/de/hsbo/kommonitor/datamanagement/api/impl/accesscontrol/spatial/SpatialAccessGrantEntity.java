package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.*;

/** The one stored feature-ID set is shared by list and boundary assignments. */
@Entity
@Table(name = "b3_spatial_access_grant")
public class SpatialAccessGrantEntity {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(name = "spatial_unit_id", nullable = false, updatable = false)
    private String spatialUnitId;
    @Column(name = "organizational_unit_id", nullable = false)
    private String organizationalUnitId;
    @Column(nullable = false)
    private String name;
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = createdAt;
    // Deliberately scalar identifiers: retain them after reference deletion.
    @Column(name = "reference_spatial_unit_id")
    private String referenceSpatialUnitId;
    @Column(name = "reference_feature_id")
    private String referenceFeatureId;
    @Column(name = "assignment_status")
    private String assignmentStatus;
    @Column(name = "assignment_computed_at")
    private OffsetDateTime assignmentComputedAt;
    @Column(name = "assignment_message")
    private String assignmentMessage;
    @ElementCollection
    @CollectionTable(name = "b3_spatial_access_grant_feature", joinColumns = @JoinColumn(name = "grant_id"))
    @Column(name = "feature_id", nullable = false)
    private Set<String> featureIds = new LinkedHashSet<>();
    @OneToMany(mappedBy = "grant", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<SpatialAccessGrantGeoresourceEntity> georesources = new LinkedHashSet<>();

    public UUID getId() { return id; }
    public String getSpatialUnitId() { return spatialUnitId; }
    public void setSpatialUnitId(String value) { spatialUnitId = value; }
    public String getOrganizationalUnitId() { return organizationalUnitId; }
    public void setOrganizationalUnitId(String value) { organizationalUnitId = value; }
    public String getName() { return name; }
    public void setName(String value) { name = value; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime value) { updatedAt = value; }
    public String getReferenceSpatialUnitId() { return referenceSpatialUnitId; }
    public void setReferenceSpatialUnitId(String value) { referenceSpatialUnitId = value; }
    public String getReferenceFeatureId() { return referenceFeatureId; }
    public void setReferenceFeatureId(String value) { referenceFeatureId = value; }
    public String getAssignmentStatus() { return assignmentStatus; }
    public void setAssignmentStatus(String value) { assignmentStatus = value; }
    public OffsetDateTime getAssignmentComputedAt() { return assignmentComputedAt; }
    public void setAssignmentComputedAt(OffsetDateTime value) { assignmentComputedAt = value; }
    public String getAssignmentMessage() { return assignmentMessage; }
    public void setAssignmentMessage(String value) { assignmentMessage = value; }
    public Set<String> getFeatureIds() { return featureIds; }
    public void setFeatureIds(Set<String> values) { featureIds.clear(); featureIds.addAll(values); }
    public Set<String> getGeoresourceIds() {
        Set<String> ids = new LinkedHashSet<>();
        georesources.forEach(link -> ids.add(link.getGeoresourceId()));
        return ids;
    }
    public void removeGeoresourcesExcept(Set<String> ids) {
        georesources.removeIf(link -> !ids.contains(link.getGeoresourceId()));
    }
    public void addGeoresource(String id) {
        if (!getGeoresourceIds().contains(id)) georesources.add(new SpatialAccessGrantGeoresourceEntity(this, id));
    }
}
