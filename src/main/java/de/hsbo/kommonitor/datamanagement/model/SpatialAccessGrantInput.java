package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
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
 * PUT replaces the entire input and retains the stored target spatial unit. List mode specifies featureIds, which may be empty. Reference mode uses both reference fields and omits featureIds. Omitting georesourceIds means an empty list. The caller must be able to see and manage newly referenced georesources. Existing references to georesources the caller cannot see may be retained unchanged. A georesource may be bound to only one target spatial unit.
 */

@Schema(name = "SpatialAccessGrantInput", description = "PUT replaces the entire input and retains the stored target spatial unit. List mode specifies featureIds, which may be empty. Reference mode uses both reference fields and omits featureIds. Omitting georesourceIds means an empty list. The caller must be able to see and manage newly referenced georesources. Existing references to georesources the caller cannot see may be retained unchanged. A georesource may be bound to only one target spatial unit.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
public class SpatialAccessGrantInput implements Serializable {

  private static final long serialVersionUID = 1L;

  private String spatialUnitId;

  private String organizationalUnitId;

  private String name;

  private @Nullable Set<@Size(min = 1)String> featureIds;

  private Set<@Size(min = 1)String> georesourceIds = new LinkedHashSet<>();

  private @Nullable String referenceSpatialUnitId;

  private @Nullable String referenceFeatureId;

  public SpatialAccessGrantInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public SpatialAccessGrantInput(String spatialUnitId, String organizationalUnitId, String name) {
    this.spatialUnitId = spatialUnitId;
    this.organizationalUnitId = organizationalUnitId;
    this.name = name;
  }

  public SpatialAccessGrantInput spatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
    return this;
  }

  /**
   * Set on creation. A PUT must specify the stored target spatial unit.
   * @return spatialUnitId
   */
  @NotNull @Size(min = 1) 
  @Schema(name = "spatialUnitId", description = "Set on creation. A PUT must specify the stored target spatial unit.", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("spatialUnitId")
  public String getSpatialUnitId() {
    return spatialUnitId;
  }

  @JsonProperty("spatialUnitId")
  public void setSpatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
  }

  public SpatialAccessGrantInput organizationalUnitId(String organizationalUnitId) {
    this.organizationalUnitId = organizationalUnitId;
    return this;
  }

  /**
   * Get organizationalUnitId
   * @return organizationalUnitId
   */
  @NotNull @Size(min = 1) 
  @Schema(name = "organizationalUnitId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("organizationalUnitId")
  public String getOrganizationalUnitId() {
    return organizationalUnitId;
  }

  @JsonProperty("organizationalUnitId")
  public void setOrganizationalUnitId(String organizationalUnitId) {
    this.organizationalUnitId = organizationalUnitId;
  }

  public SpatialAccessGrantInput name(String name) {
    this.name = name;
    return this;
  }

  /**
   * Get name
   * @return name
   */
  @NotNull @Size(min = 1) 
  @Schema(name = "name", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("name")
  public String getName() {
    return name;
  }

  @JsonProperty("name")
  public void setName(String name) {
    this.name = name;
  }

  public SpatialAccessGrantInput featureIds(@Nullable Set<@Size(min = 1)String> featureIds) {
    this.featureIds = featureIds;
    return this;
  }

  public SpatialAccessGrantInput addFeatureIdsItem(String featureIdsItem) {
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
  
  @Schema(name = "featureIds", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("featureIds")
  public @Nullable Set<@Size(min = 1)String> getFeatureIds() {
    return featureIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("featureIds")
  public void setFeatureIds(@Nullable Set<@Size(min = 1)String> featureIds) {
    this.featureIds = featureIds;
  }

  public SpatialAccessGrantInput georesourceIds(Set<@Size(min = 1)String> georesourceIds) {
    this.georesourceIds = georesourceIds;
    return this;
  }

  public SpatialAccessGrantInput addGeoresourceIdsItem(String georesourceIdsItem) {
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
  
  @Schema(name = "georesourceIds", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("georesourceIds")
  public Set<@Size(min = 1)String> getGeoresourceIds() {
    return georesourceIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("georesourceIds")
  public void setGeoresourceIds(Set<@Size(min = 1)String> georesourceIds) {
    this.georesourceIds = georesourceIds;
  }

  public SpatialAccessGrantInput referenceSpatialUnitId(@Nullable String referenceSpatialUnitId) {
    this.referenceSpatialUnitId = referenceSpatialUnitId;
    return this;
  }

  /**
   * Get referenceSpatialUnitId
   * @return referenceSpatialUnitId
   */
  @Size(min = 1) 
  @Schema(name = "referenceSpatialUnitId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("referenceSpatialUnitId")
  public @Nullable String getReferenceSpatialUnitId() {
    return referenceSpatialUnitId;
  }

  @JsonProperty("referenceSpatialUnitId")
  public void setReferenceSpatialUnitId(@Nullable String referenceSpatialUnitId) {
    this.referenceSpatialUnitId = referenceSpatialUnitId;
  }

  public SpatialAccessGrantInput referenceFeatureId(@Nullable String referenceFeatureId) {
    this.referenceFeatureId = referenceFeatureId;
    return this;
  }

  /**
   * Get referenceFeatureId
   * @return referenceFeatureId
   */
  @Size(min = 1) 
  @Schema(name = "referenceFeatureId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("referenceFeatureId")
  public @Nullable String getReferenceFeatureId() {
    return referenceFeatureId;
  }

  @JsonProperty("referenceFeatureId")
  public void setReferenceFeatureId(@Nullable String referenceFeatureId) {
    this.referenceFeatureId = referenceFeatureId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SpatialAccessGrantInput spatialAccessGrantInput = (SpatialAccessGrantInput) o;
    return Objects.equals(this.spatialUnitId, spatialAccessGrantInput.spatialUnitId) &&
        Objects.equals(this.organizationalUnitId, spatialAccessGrantInput.organizationalUnitId) &&
        Objects.equals(this.name, spatialAccessGrantInput.name) &&
        Objects.equals(this.featureIds, spatialAccessGrantInput.featureIds) &&
        Objects.equals(this.georesourceIds, spatialAccessGrantInput.georesourceIds) &&
        Objects.equals(this.referenceSpatialUnitId, spatialAccessGrantInput.referenceSpatialUnitId) &&
        Objects.equals(this.referenceFeatureId, spatialAccessGrantInput.referenceFeatureId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(spatialUnitId, organizationalUnitId, name, featureIds, georesourceIds, referenceSpatialUnitId, referenceFeatureId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SpatialAccessGrantInput {\n");
    sb.append("    spatialUnitId: ").append(toIndentedString(spatialUnitId)).append("\n");
    sb.append("    organizationalUnitId: ").append(toIndentedString(organizationalUnitId)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    featureIds: ").append(toIndentedString(featureIds)).append("\n");
    sb.append("    georesourceIds: ").append(toIndentedString(georesourceIds)).append("\n");
    sb.append("    referenceSpatialUnitId: ").append(toIndentedString(referenceSpatialUnitId)).append("\n");
    sb.append("    referenceFeatureId: ").append(toIndentedString(referenceFeatureId)).append("\n");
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

