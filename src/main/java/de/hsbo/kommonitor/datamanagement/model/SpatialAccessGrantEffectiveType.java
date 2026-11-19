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
import java.util.UUID;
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
 * SpatialAccessGrantEffectiveType
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
public class SpatialAccessGrantEffectiveType implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets resultType
   */
  public enum ResultTypeEnum {
    UNBESCHRAENKT("UNBESCHRAENKT"),
    
    TEILMENGE("TEILMENGE"),
    
    KEIN_LESERECHT("KEIN_LESERECHT");

    private final String value;

    ResultTypeEnum(String value) {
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
    public static ResultTypeEnum fromValue(String value) {
      for (ResultTypeEnum b : ResultTypeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private ResultTypeEnum resultType;

  private @Nullable Set<String> featureIds;

  private Set<UUID> contributingGrantIds;

  public SpatialAccessGrantEffectiveType() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public SpatialAccessGrantEffectiveType(ResultTypeEnum resultType, Set<UUID> contributingGrantIds) {
    this.resultType = resultType;
    this.contributingGrantIds = contributingGrantIds;
  }

  public SpatialAccessGrantEffectiveType resultType(ResultTypeEnum resultType) {
    this.resultType = resultType;
    return this;
  }

  /**
   * Get resultType
   * @return resultType
   */
  @NotNull 
  @Schema(name = "resultType", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("resultType")
  public ResultTypeEnum getResultType() {
    return resultType;
  }

  @JsonProperty("resultType")
  public void setResultType(ResultTypeEnum resultType) {
    this.resultType = resultType;
  }

  public SpatialAccessGrantEffectiveType featureIds(@Nullable Set<String> featureIds) {
    this.featureIds = featureIds;
    return this;
  }

  public SpatialAccessGrantEffectiveType addFeatureIdsItem(String featureIdsItem) {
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
  public @Nullable Set<String> getFeatureIds() {
    return featureIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("featureIds")
  public void setFeatureIds(@Nullable Set<String> featureIds) {
    this.featureIds = featureIds;
  }

  public SpatialAccessGrantEffectiveType contributingGrantIds(Set<UUID> contributingGrantIds) {
    this.contributingGrantIds = contributingGrantIds;
    return this;
  }

  public SpatialAccessGrantEffectiveType addContributingGrantIdsItem(UUID contributingGrantIdsItem) {
    if (this.contributingGrantIds == null) {
      this.contributingGrantIds = new LinkedHashSet<>();
    }
    this.contributingGrantIds.add(contributingGrantIdsItem);
    return this;
  }

  /**
   * Get contributingGrantIds
   * @return contributingGrantIds
   */
  @NotNull @Valid 
  @Schema(name = "contributingGrantIds", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("contributingGrantIds")
  public Set<UUID> getContributingGrantIds() {
    return contributingGrantIds;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("contributingGrantIds")
  public void setContributingGrantIds(Set<UUID> contributingGrantIds) {
    this.contributingGrantIds = contributingGrantIds;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SpatialAccessGrantEffectiveType spatialAccessGrantEffectiveType = (SpatialAccessGrantEffectiveType) o;
    return Objects.equals(this.resultType, spatialAccessGrantEffectiveType.resultType) &&
        Objects.equals(this.featureIds, spatialAccessGrantEffectiveType.featureIds) &&
        Objects.equals(this.contributingGrantIds, spatialAccessGrantEffectiveType.contributingGrantIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(resultType, featureIds, contributingGrantIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SpatialAccessGrantEffectiveType {\n");
    sb.append("    resultType: ").append(toIndentedString(resultType)).append("\n");
    sb.append("    featureIds: ").append(toIndentedString(featureIds)).append("\n");
    sb.append("    contributingGrantIds: ").append(toIndentedString(contributingGrantIds)).append("\n");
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

