package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import org.springframework.lang.Nullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * Existing process/script ID and SHA256 of actually executed, server-approved bytes. Never caller code approval.
 */

@Schema(name = "PrivateResultCodeBindingInput", description = "Existing process/script ID and SHA256 of actually executed, server-approved bytes. Never caller code approval.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultCodeBindingInput implements Serializable {

  private static final long serialVersionUID = 1L;

  private String resourceId;

  private String sha256;

  public PrivateResultCodeBindingInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultCodeBindingInput(String resourceId, String sha256) {
    this.resourceId = resourceId;
    this.sha256 = sha256;
  }

  public PrivateResultCodeBindingInput resourceId(String resourceId) {
    this.resourceId = resourceId;
    return this;
  }

  /**
   * Get resourceId
   * @return resourceId
   */
  @NotNull @Size(min = 1, max = 255) 
  @Schema(name = "resourceId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("resourceId")
  public String getResourceId() {
    return resourceId;
  }

  @JsonProperty("resourceId")
  public void setResourceId(String resourceId) {
    this.resourceId = resourceId;
  }

  public PrivateResultCodeBindingInput sha256(String sha256) {
    this.sha256 = sha256;
    return this;
  }

  /**
   * Get sha256
   * @return sha256
   */
  @NotNull @Pattern(regexp = "^[0-9a-f]{64}$") @Size(min = 64, max = 64) 
  @Schema(name = "sha256", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("sha256")
  public String getSha256() {
    return sha256;
  }

  @JsonProperty("sha256")
  public void setSha256(String sha256) {
    this.sha256 = sha256;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultCodeBindingInput privateResultCodeBindingInput = (PrivateResultCodeBindingInput) o;
    return Objects.equals(this.resourceId, privateResultCodeBindingInput.resourceId) &&
        Objects.equals(this.sha256, privateResultCodeBindingInput.sha256);
  }

  @Override
  public int hashCode() {
    return Objects.hash(resourceId, sha256);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultCodeBindingInput {\n");
    sb.append("    resourceId: ").append(toIndentedString(resourceId)).append("\n");
    sb.append("    sha256: ").append(toIndentedString(sha256)).append("\n");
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

