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
 * Safe generic error only. Never include source IDs, payload fragments, token/producer headers or DB details. Closed reads all use the identical 404 envelope.
 */

@Schema(name = "PrivateResultError", description = "Safe generic error only. Never include source IDs, payload fragments, token/producer headers or DB details. Closed reads all use the identical 404 envelope.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultError implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets code
   */
  public enum CodeEnum {
    INVALID_PRIVATE_RESULT("INVALID_PRIVATE_RESULT"),
    
    UNAUTHORIZED("UNAUTHORIZED"),
    
    FORBIDDEN("FORBIDDEN"),
    
    NOT_FOUND("NOT_FOUND"),
    
    CONFLICT("CONFLICT"),
    
    PAYLOAD_TOO_LARGE("PAYLOAD_TOO_LARGE"),
    
    WRITE_FAILED("WRITE_FAILED"),
    
    VALIDATION_UNAVAILABLE("VALIDATION_UNAVAILABLE");

    private final String value;

    CodeEnum(String value) {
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
    public static CodeEnum fromValue(String value) {
      for (CodeEnum b : CodeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private CodeEnum code;

  /**
   * Gets or Sets message
   */
  public enum MessageEnum {
    INVALID_PRIVATE_RESULT_WIRE_CONTRACT_OR_DIGEST_("Invalid private-result wire contract or digest."),
    
    AUTHENTICATION_REQUIRED_OR_INVALID_("Authentication required or invalid."),
    
    PRIVATE_RESULT_WRITE_FORBIDDEN_("Private-result write forbidden."),
    
    RESOURCE_NOT_AVAILABLE_("Resource not available."),
    
    PRIVATE_RESULT_TARGET_OR_GENERATION_CONFLICT_("Private-result target or generation conflict."),
    
    PRIVATE_RESULT_WIRE_LIMITS_EXCEEDED_("Private-result wire limits exceeded."),
    
    PRIVATE_RESULT_WRITE_FAILED_TARGET_REMAINS_CLOSED_("Private-result write failed; target remains closed."),
    
    PRIVATE_RESULT_VALIDATION_UNAVAILABLE_NO_ACTIVATION_("Private-result validation unavailable; no activation.");

    private final String value;

    MessageEnum(String value) {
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
    public static MessageEnum fromValue(String value) {
      for (MessageEnum b : MessageEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private MessageEnum message;

  public PrivateResultError() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultError(CodeEnum code, MessageEnum message) {
    this.code = code;
    this.message = message;
  }

  public PrivateResultError code(CodeEnum code) {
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
  public CodeEnum getCode() {
    return code;
  }

  @JsonProperty("code")
  public void setCode(CodeEnum code) {
    this.code = code;
  }

  public PrivateResultError message(MessageEnum message) {
    this.message = message;
    return this;
  }

  /**
   * Get message
   * @return message
   */
  @NotNull 
  @Schema(name = "message", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("message")
  public MessageEnum getMessage() {
    return message;
  }

  @JsonProperty("message")
  public void setMessage(MessageEnum message) {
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
    PrivateResultError privateResultError = (PrivateResultError) o;
    return Objects.equals(this.code, privateResultError.code) &&
        Objects.equals(this.message, privateResultError.message);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, message);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultError {\n");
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

