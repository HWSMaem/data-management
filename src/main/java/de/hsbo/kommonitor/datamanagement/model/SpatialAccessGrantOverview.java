package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.lang.Nullable;
import org.openapitools.jackson.nullable.JsonNullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * SpatialAccessGrantOverview
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
public class SpatialAccessGrantOverview implements Serializable {

  private static final long serialVersionUID = 1L;

  private UUID id;

  private String spatialUnitId;

  private String organizationalUnitId;

  private String name;

  private Set<String> featureIds;

  private Set<String> georesourceIds;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
  private OffsetDateTime createdAt;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
  private OffsetDateTime updatedAt;

  private @Nullable String referenceSpatialUnitId;

  private @Nullable String referenceFeatureId;

  /**
   * Gets or Sets assignmentStatus
   */
  public enum AssignmentStatusEnum {
    AKTUELL("AKTUELL"),
    
    FEHLER("FEHLER"),
    
    REFERENZ_FEHLT("REFERENZ_FEHLT");

    private final String value;

    AssignmentStatusEnum(String value) {
      this.value = value;
    }

    @JsonValue
    public String getValue() {
      return value;
    }

    @Override
    public String toString() {
      return String.valueOf(value);
    }

    @JsonCreator
    public static AssignmentStatusEnum fromValue(String value) {
      for (AssignmentStatusEnum b : AssignmentStatusEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private @Nullable AssignmentStatusEnum assignmentStatus;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
  private @Nullable OffsetDateTime assignmentComputedAt;

  private @Nullable String assignmentMessage;

  public SpatialAccessGrantOverview() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public SpatialAccessGrantOverview(UUID id, String spatialUnitId, String organizationalUnitId, String name, Set<String> featureIds, Set<String> georesourceIds, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    this.id = id;
    this.spatialUnitId = spatialUnitId;
    this.organizationalUnitId = organizationalUnitId;
    this.name = name;
    this.featureIds = featureIds;
    this.georesourceIds = georesourceIds;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public SpatialAccessGrantOverview id(UUID id) {
    this.id = id;
    return this;
  }

  /**
   * Get id
   * @return id
   */
  @Valid 
  @Schema(name = "id", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("id")
  public UUID getId() {
    return id;
  }

  @JsonProperty("id")
  public void setId(UUID id) {
    this.id = id;
  }

  public SpatialAccessGrantOverview spatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
    return this;
  }

  /**
   * Get spatialUnitId
   * @return spatialUnitId
   */
  @NotNull 
  @Schema(name = "spatialUnitId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("spatialUnitId")
  public String getSpatialUnitId() {
    return spatialUnitId;
  }

  @JsonProperty("spatialUnitId")
  public void setSpatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
  }

  public SpatialAccessGrantOverview organizationalUnitId(String organizationalUnitId) {
    this.organizationalUnitId = organizationalUnitId;
    return this;
  }

  /**
   * Get organizationalUnitId
   * @return organizationalUnitId
   */
  @NotNull 
  @Schema(name = "organizationalUnitId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("organizationalUnitId")
  public String getOrganizationalUnitId() {
    return organizationalUnitId;
  }

  @JsonProperty("organizationalUnitId")
  public void setOrganizationalUnitId(String organizationalUnitId) {
    this.organizationalUnitId = organizationalUnitId;
  }

  public SpatialAccessGrantOverview name(String name) {
    this.name = name;
    return this;
  }

  /**
   * Get name
   * @return name
   */
  @NotNull 
  @Schema(name = "name", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("name")
  public String getName() {
    return name;
  }

  @JsonProperty("name")
  public void setName(String name) {
    this.name = name;
  }

  public SpatialAccessGrantOverview featureIds(Set<String> featureIds) {
    this.featureIds = featureIds;
    return this;
  }

  public SpatialAccessGrantOverview addFeatureIdsItem(String featureIdsItem) {
    if (this.featureIds == null) {
      this.featureIds = new LinkedHashSet<>();
    }
    this.featureIds.add(featureIdsItem);
    return this;
  }

  /**
   * Get featureIds
   * @return featureIds
   */
  @NotNull 
  @Schema(name = "featureIds", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("featureIds")
  public Set<String> getFeatureIds() {
    return featureIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("featureIds")
  public void setFeatureIds(Set<String> featureIds) {
    this.featureIds = featureIds;
  }

  public SpatialAccessGrantOverview georesourceIds(Set<String> georesourceIds) {
    this.georesourceIds = georesourceIds;
    return this;
  }

  public SpatialAccessGrantOverview addGeoresourceIdsItem(String georesourceIdsItem) {
    if (this.georesourceIds == null) {
      this.georesourceIds = new LinkedHashSet<>();
    }
    this.georesourceIds.add(georesourceIdsItem);
    return this;
  }

  /**
   * Get georesourceIds
   * @return georesourceIds
   */
  @NotNull 
  @Schema(name = "georesourceIds", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("georesourceIds")
  public Set<String> getGeoresourceIds() {
    return georesourceIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("georesourceIds")
  public void setGeoresourceIds(Set<String> georesourceIds) {
    this.georesourceIds = georesourceIds;
  }

  public SpatialAccessGrantOverview createdAt(OffsetDateTime createdAt) {
    this.createdAt = createdAt;
    return this;
  }

  /**
   * Get createdAt
   * @return createdAt
   */
  @Valid 
  @Schema(name = "createdAt", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("createdAt")
  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  @JsonProperty("createdAt")
  public void setCreatedAt(OffsetDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public SpatialAccessGrantOverview updatedAt(OffsetDateTime updatedAt) {
    this.updatedAt = updatedAt;
    return this;
  }

  /**
   * Get updatedAt
   * @return updatedAt
   */
  @Valid 
  @Schema(name = "updatedAt", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("updatedAt")
  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  @JsonProperty("updatedAt")
  public void setUpdatedAt(OffsetDateTime updatedAt) {
    this.updatedAt = updatedAt;
  }

  public SpatialAccessGrantOverview referenceSpatialUnitId(@Nullable String referenceSpatialUnitId) {
    this.referenceSpatialUnitId = referenceSpatialUnitId;
    return this;
  }

  /**
   * Get referenceSpatialUnitId
   * @return referenceSpatialUnitId
   */
  
  @Schema(name = "referenceSpatialUnitId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("referenceSpatialUnitId")
  public @Nullable String getReferenceSpatialUnitId() {
    return referenceSpatialUnitId;
  }

  @JsonProperty("referenceSpatialUnitId")
  public void setReferenceSpatialUnitId(@Nullable String referenceSpatialUnitId) {
    this.referenceSpatialUnitId = referenceSpatialUnitId;
  }

  public SpatialAccessGrantOverview referenceFeatureId(@Nullable String referenceFeatureId) {
    this.referenceFeatureId = referenceFeatureId;
    return this;
  }

  /**
   * Get referenceFeatureId
   * @return referenceFeatureId
   */
  
  @Schema(name = "referenceFeatureId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("referenceFeatureId")
  public @Nullable String getReferenceFeatureId() {
    return referenceFeatureId;
  }

  @JsonProperty("referenceFeatureId")
  public void setReferenceFeatureId(@Nullable String referenceFeatureId) {
    this.referenceFeatureId = referenceFeatureId;
  }

  public SpatialAccessGrantOverview assignmentStatus(@Nullable AssignmentStatusEnum assignmentStatus) {
    this.assignmentStatus = assignmentStatus;
    return this;
  }

  /**
   * Get assignmentStatus
   * @return assignmentStatus
   */
  
  @Schema(name = "assignmentStatus", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("assignmentStatus")
  public @Nullable AssignmentStatusEnum getAssignmentStatus() {
    return assignmentStatus;
  }

  @JsonProperty("assignmentStatus")
  public void setAssignmentStatus(@Nullable AssignmentStatusEnum assignmentStatus) {
    this.assignmentStatus = assignmentStatus;
  }

  public SpatialAccessGrantOverview assignmentComputedAt(@Nullable OffsetDateTime assignmentComputedAt) {
    this.assignmentComputedAt = assignmentComputedAt;
    return this;
  }

  /**
   * Get assignmentComputedAt
   * @return assignmentComputedAt
   */
  @Valid 
  @Schema(name = "assignmentComputedAt", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("assignmentComputedAt")
  public @Nullable OffsetDateTime getAssignmentComputedAt() {
    return assignmentComputedAt;
  }

  @JsonProperty("assignmentComputedAt")
  public void setAssignmentComputedAt(@Nullable OffsetDateTime assignmentComputedAt) {
    this.assignmentComputedAt = assignmentComputedAt;
  }

  public SpatialAccessGrantOverview assignmentMessage(@Nullable String assignmentMessage) {
    this.assignmentMessage = assignmentMessage;
    return this;
  }

  /**
   * Get assignmentMessage
   * @return assignmentMessage
   */
  
  @Schema(name = "assignmentMessage", accessMode = Schema.AccessMode.READ_ONLY, requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("assignmentMessage")
  public @Nullable String getAssignmentMessage() {
    return assignmentMessage;
  }

  @JsonProperty("assignmentMessage")
  public void setAssignmentMessage(@Nullable String assignmentMessage) {
    this.assignmentMessage = assignmentMessage;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SpatialAccessGrantOverview spatialAccessGrantOverview = (SpatialAccessGrantOverview) o;
    return Objects.equals(this.id, spatialAccessGrantOverview.id) &&
        Objects.equals(this.spatialUnitId, spatialAccessGrantOverview.spatialUnitId) &&
        Objects.equals(this.organizationalUnitId, spatialAccessGrantOverview.organizationalUnitId) &&
        Objects.equals(this.name, spatialAccessGrantOverview.name) &&
        Objects.equals(this.featureIds, spatialAccessGrantOverview.featureIds) &&
        Objects.equals(this.georesourceIds, spatialAccessGrantOverview.georesourceIds) &&
        Objects.equals(this.createdAt, spatialAccessGrantOverview.createdAt) &&
        Objects.equals(this.updatedAt, spatialAccessGrantOverview.updatedAt) &&
        Objects.equals(this.referenceSpatialUnitId, spatialAccessGrantOverview.referenceSpatialUnitId) &&
        Objects.equals(this.referenceFeatureId, spatialAccessGrantOverview.referenceFeatureId) &&
        Objects.equals(this.assignmentStatus, spatialAccessGrantOverview.assignmentStatus) &&
        Objects.equals(this.assignmentComputedAt, spatialAccessGrantOverview.assignmentComputedAt) &&
        Objects.equals(this.assignmentMessage, spatialAccessGrantOverview.assignmentMessage);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, spatialUnitId, organizationalUnitId, name, featureIds, georesourceIds, createdAt, updatedAt, referenceSpatialUnitId, referenceFeatureId, assignmentStatus, assignmentComputedAt, assignmentMessage);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SpatialAccessGrantOverview {\n");
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    spatialUnitId: ").append(toIndentedString(spatialUnitId)).append("\n");
    sb.append("    organizationalUnitId: ").append(toIndentedString(organizationalUnitId)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    featureIds: ").append(toIndentedString(featureIds)).append("\n");
    sb.append("    georesourceIds: ").append(toIndentedString(georesourceIds)).append("\n");
    sb.append("    createdAt: ").append(toIndentedString(createdAt)).append("\n");
    sb.append("    updatedAt: ").append(toIndentedString(updatedAt)).append("\n");
    sb.append("    referenceSpatialUnitId: ").append(toIndentedString(referenceSpatialUnitId)).append("\n");
    sb.append("    referenceFeatureId: ").append(toIndentedString(referenceFeatureId)).append("\n");
    sb.append("    assignmentStatus: ").append(toIndentedString(assignmentStatus)).append("\n");
    sb.append("    assignmentComputedAt: ").append(toIndentedString(assignmentComputedAt)).append("\n");
    sb.append("    assignmentMessage: ").append(toIndentedString(assignmentMessage)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(@Nullable Object o) {
    return o == null ? "null" : o.toString().replace("\n", "\n    ");
  }
}

