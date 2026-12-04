package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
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
 * SpatialAccessGrantError
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class SpatialAccessGrantError implements Serializable {

  private static final long serialVersionUID = 1L;

  private String code;

  private String message;

  public SpatialAccessGrantError() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public SpatialAccessGrantError(String code, String message) {
    this.code = code;
    this.message = message;
  }

  public SpatialAccessGrantError code(String code) {
    this.code = code;
    return this;
  }

  /**
   * Get code
   * @return code
   */
  @NotNull 
  @Schema(name = "code", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("code")
  public String getCode() {
    return code;
  }

  @JsonProperty("code")
  public void setCode(String code) {
    this.code = code;
  }

  public SpatialAccessGrantError message(String message) {
    this.message = message;
    return this;
  }

  /**
   * Safe message that omits details of other resources
   * @return message
   */
  @NotNull 
  @Schema(name = "message", description = "Safe message that omits details of other resources", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("message")
  public String getMessage() {
    return message;
  }

  @JsonProperty("message")
  public void setMessage(String message) {
    this.message = message;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SpatialAccessGrantError spatialAccessGrantError = (SpatialAccessGrantError) o;
    return Objects.equals(this.code, spatialAccessGrantError.code) &&
        Objects.equals(this.message, spatialAccessGrantError.message);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, message);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SpatialAccessGrantError {\n");
    sb.append("    code: ").append(toIndentedString(code)).append("\n");
    sb.append("    message: ").append(toIndentedString(message)).append("\n");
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

