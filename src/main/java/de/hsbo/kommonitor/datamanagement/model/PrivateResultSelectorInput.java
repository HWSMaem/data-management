package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultQueryParametersInput;
import org.springframework.lang.Nullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * Closed v1 read selector. Collection/values have no feature identifiers; SINGLE_FEATURE requires featureId; SINGLE_FEATURE_RECORD requires both featureId and featureRecordId. RESOURCE is the exact non-feature script/metadata read, with empty parameters and usedRecords. These cross-field checks are mandatory in Data Management before the write.
 */

@Schema(name = "PrivateResultSelectorInput", description = "Closed v1 read selector. Collection/values have no feature identifiers; SINGLE_FEATURE requires featureId; SINGLE_FEATURE_RECORD requires both featureId and featureRecordId. RESOURCE is the exact non-feature script/metadata read, with empty parameters and usedRecords. These cross-field checks are mandatory in Data Management before the write.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultSelectorInput implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets type
   */
  public enum TypeEnum {
    FEATURE_COLLECTION("FEATURE_COLLECTION"),
    
    VALUES_WITHOUT_GEOMETRY("VALUES_WITHOUT_GEOMETRY"),
    
    SINGLE_FEATURE("SINGLE_FEATURE"),
    
    SINGLE_FEATURE_RECORD("SINGLE_FEATURE_RECORD"),
    
    RESOURCE("RESOURCE");

    private final String value;

    TypeEnum(String value) {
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
    public static TypeEnum fromValue(String value) {
      for (TypeEnum b : TypeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private TypeEnum type;

  private PrivateResultQueryParametersInput parameters;

  public PrivateResultSelectorInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultSelectorInput(TypeEnum type, PrivateResultQueryParametersInput parameters) {
    this.type = type;
    this.parameters = parameters;
  }

  public PrivateResultSelectorInput type(TypeEnum type) {
    this.type = type;
    return this;
  }

  /**
   * Get type
   * @return type
   */
  @NotNull 
  @Schema(name = "type", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("type")
  public TypeEnum getType() {
    return type;
  }

  @JsonProperty("type")
  public void setType(TypeEnum type) {
    this.type = type;
  }

  public PrivateResultSelectorInput parameters(PrivateResultQueryParametersInput parameters) {
    this.parameters = parameters;
    return this;
  }

  /**
   * Get parameters
   * @return parameters
   */
  @NotNull @Valid 
  @Schema(name = "parameters", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("parameters")
  public PrivateResultQueryParametersInput getParameters() {
    return parameters;
  }

  @JsonProperty("parameters")
  public void setParameters(PrivateResultQueryParametersInput parameters) {
    this.parameters = parameters;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultSelectorInput privateResultSelectorInput = (PrivateResultSelectorInput) o;
    return Objects.equals(this.type, privateResultSelectorInput.type) &&
        Objects.equals(this.parameters, privateResultSelectorInput.parameters);
  }

  @Override
  public int hashCode() {
    return Objects.hash(type, parameters);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultSelectorInput {\n");
    sb.append("    type: ").append(toIndentedString(type)).append("\n");
    sb.append("    parameters: ").append(toIndentedString(parameters)).append("\n");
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

