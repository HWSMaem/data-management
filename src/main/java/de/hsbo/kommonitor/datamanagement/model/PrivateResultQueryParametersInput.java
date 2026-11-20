package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.lang.Nullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * Only normalized parameters of existing DM feature/value routes. Effective geometry simplification is explicit for feature routes. No URL, SQL, credential, grant or arbitrary query map.
 */

@Schema(name = "PrivateResultQueryParametersInput", description = "Only normalized parameters of existing DM feature/value routes. Effective geometry simplification is explicit for feature routes. No URL, SQL, credential, grant or arbitrary query map.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
public class PrivateResultQueryParametersInput implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets simplifyGeometries
   */
  public enum SimplifyGeometriesEnum {
    ORIGINAL("original"),
    
    WEAK("weak"),
    
    MEDIUM("medium"),
    
    STRONG("strong");

    private final String value;

    SimplifyGeometriesEnum(String value) {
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
    public static SimplifyGeometriesEnum fromValue(String value) {
      for (SimplifyGeometriesEnum b : SimplifyGeometriesEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private @Nullable SimplifyGeometriesEnum simplifyGeometries;

  private @Nullable String featureId;

  private @Nullable String featureRecordId;

  public PrivateResultQueryParametersInput simplifyGeometries(@Nullable SimplifyGeometriesEnum simplifyGeometries) {
    this.simplifyGeometries = simplifyGeometries;
    return this;
  }

  /**
   * Get simplifyGeometries
   * @return simplifyGeometries
   */
  
  @Schema(name = "simplifyGeometries", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("simplifyGeometries")
  public @Nullable SimplifyGeometriesEnum getSimplifyGeometries() {
    return simplifyGeometries;
  }

  @JsonProperty("simplifyGeometries")
  public void setSimplifyGeometries(@Nullable SimplifyGeometriesEnum simplifyGeometries) {
    this.simplifyGeometries = simplifyGeometries;
  }

  public PrivateResultQueryParametersInput featureId(@Nullable String featureId) {
    this.featureId = featureId;
    return this;
  }

  /**
   * Get featureId
   * @return featureId
   */
  @Size(min = 1, max = 255) 
  @Schema(name = "featureId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("featureId")
  public @Nullable String getFeatureId() {
    return featureId;
  }

  @JsonProperty("featureId")
  public void setFeatureId(@Nullable String featureId) {
    this.featureId = featureId;
  }

  public PrivateResultQueryParametersInput featureRecordId(@Nullable String featureRecordId) {
    this.featureRecordId = featureRecordId;
    return this;
  }

  /**
   * Get featureRecordId
   * @return featureRecordId
   */
  @Size(min = 1, max = 255) 
  @Schema(name = "featureRecordId", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("featureRecordId")
  public @Nullable String getFeatureRecordId() {
    return featureRecordId;
  }

  @JsonProperty("featureRecordId")
  public void setFeatureRecordId(@Nullable String featureRecordId) {
    this.featureRecordId = featureRecordId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultQueryParametersInput privateResultQueryParametersInput = (PrivateResultQueryParametersInput) o;
    return Objects.equals(this.simplifyGeometries, privateResultQueryParametersInput.simplifyGeometries) &&
        Objects.equals(this.featureId, privateResultQueryParametersInput.featureId) &&
        Objects.equals(this.featureRecordId, privateResultQueryParametersInput.featureRecordId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(simplifyGeometries, featureId, featureRecordId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultQueryParametersInput {\n");
    sb.append("    simplifyGeometries: ").append(toIndentedString(simplifyGeometries)).append("\n");
    sb.append("    featureId: ").append(toIndentedString(featureId)).append("\n");
    sb.append("    featureRecordId: ").append(toIndentedString(featureRecordId)).append("\n");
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

