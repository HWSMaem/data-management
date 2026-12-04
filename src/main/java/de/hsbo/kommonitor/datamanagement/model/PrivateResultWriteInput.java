package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultCodeBindingInput;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultTargetTimeInput;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.lang.Nullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * Trusted private-result provenance, version 1. Optional only for unmarked legacy imports. Mandatory together with the independently validated producer header for marked joins and every private PA/PE result. actorSubject must equal the validated normal bearer sub; producerId must equal the independently allowed producer client. Target level must equal resolveSpatialUnitForImport(applicableSpatialUnit). expectedGeneration&#x3D;0 only after server proof of a wholly new join. Retry with same producer/writeId and different body is 409. This schema is transport only, not activated product support.
 */

@Schema(name = "PrivateResultWriteInput", description = "Trusted private-result provenance, version 1. Optional only for unmarked legacy imports. Mandatory together with the independently validated producer header for marked joins and every private PA/PE result. actorSubject must equal the validated normal bearer sub; producerId must equal the independently allowed producer client. Target level must equal resolveSpatialUnitForImport(applicableSpatialUnit). expectedGeneration=0 only after server proof of a wholly new join. Retry with same producer/writeId and different body is 409. This schema is transport only, not activated product support.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultWriteInput implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets version
   */
  public enum VersionEnum {
    NUMBER_1(1);

    private final Integer value;

    VersionEnum(Integer value) {
      this.value = value;
    }

    @JsonValue
    public Integer getValue() {
      return value;
    }

    @Override
    public String toString() {
      return String.valueOf(value);
    }

    @JsonCreator
    public static VersionEnum fromValue(Integer value) {
      for (VersionEnum b : VersionEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private VersionEnum version;

  /**
   * Gets or Sets policy
   */
  public enum PolicyEnum {
    PRIVATE_SOURCE_BOUND("PRIVATE_SOURCE_BOUND");

    private final String value;

    PolicyEnum(String value) {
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
    public static PolicyEnum fromValue(String value) {
      for (PolicyEnum b : PolicyEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private PolicyEnum policy;

  private String executionId;

  /**
   * Gets or Sets executionType
   */
  public enum ExecutionTypeEnum {
    PERSONAL("PERSONAL"),
    
    TECHNICAL("TECHNICAL");

    private final String value;

    ExecutionTypeEnum(String value) {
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
    public static ExecutionTypeEnum fromValue(String value) {
      for (ExecutionTypeEnum b : ExecutionTypeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private ExecutionTypeEnum executionType;

  private String actorSubject;

  /**
   * Gets or Sets producerId
   */
  public enum ProducerIdEnum {
    KOMMONITOR_PRIVATE_RESULT_PE("kommonitor-private-result-pe"),
    
    KOMMONITOR_PRIVATE_RESULT_PA("kommonitor-private-result-pa");

    private final String value;

    ProducerIdEnum(String value) {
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
    public static ProducerIdEnum fromValue(String value) {
      for (ProducerIdEnum b : ProducerIdEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private ProducerIdEnum producerId;

  private String targetSpatialUnitId;

  private Long expectedGeneration;

  private UUID writeId;

  private String outputDigest;

  private Set<@Valid PrivateResultCodeBindingInput> codeBindings = new LinkedHashSet<>();

  private List<@Valid PrivateResultTargetTimeInput> targetTimes = new ArrayList<>();

  public PrivateResultWriteInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultWriteInput(VersionEnum version, PolicyEnum policy, String executionId, ExecutionTypeEnum executionType, String actorSubject, ProducerIdEnum producerId, String targetSpatialUnitId, Long expectedGeneration, UUID writeId, String outputDigest, Set<@Valid PrivateResultCodeBindingInput> codeBindings, List<@Valid PrivateResultTargetTimeInput> targetTimes) {
    this.version = version;
    this.policy = policy;
    this.executionId = executionId;
    this.executionType = executionType;
    this.actorSubject = actorSubject;
    this.producerId = producerId;
    this.targetSpatialUnitId = targetSpatialUnitId;
    this.expectedGeneration = expectedGeneration;
    this.writeId = writeId;
    this.outputDigest = outputDigest;
    this.codeBindings = codeBindings;
    this.targetTimes = targetTimes;
  }

  public PrivateResultWriteInput version(VersionEnum version) {
    this.version = version;
    return this;
  }

  /**
   * Get version
   * @return version
   */
  @NotNull 
  @Schema(name = "version", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("version")
  public VersionEnum getVersion() {
    return version;
  }

  @JsonProperty("version")
  public void setVersion(VersionEnum version) {
    this.version = version;
  }

  public PrivateResultWriteInput policy(PolicyEnum policy) {
    this.policy = policy;
    return this;
  }

  /**
   * Get policy
   * @return policy
   */
  @NotNull 
  @Schema(name = "policy", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("policy")
  public PolicyEnum getPolicy() {
    return policy;
  }

  @JsonProperty("policy")
  public void setPolicy(PolicyEnum policy) {
    this.policy = policy;
  }

  public PrivateResultWriteInput executionId(String executionId) {
    this.executionId = executionId;
    return this;
  }

  /**
   * Get executionId
   * @return executionId
   */
  @NotNull @Size(min = 1, max = 255) 
  @Schema(name = "executionId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("executionId")
  public String getExecutionId() {
    return executionId;
  }

  @JsonProperty("executionId")
  public void setExecutionId(String executionId) {
    this.executionId = executionId;
  }

  public PrivateResultWriteInput executionType(ExecutionTypeEnum executionType) {
    this.executionType = executionType;
    return this;
  }

  /**
   * Get executionType
   * @return executionType
   */
  @NotNull 
  @Schema(name = "executionType", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("executionType")
  public ExecutionTypeEnum getExecutionType() {
    return executionType;
  }

  @JsonProperty("executionType")
  public void setExecutionType(ExecutionTypeEnum executionType) {
    this.executionType = executionType;
  }

  public PrivateResultWriteInput actorSubject(String actorSubject) {
    this.actorSubject = actorSubject;
    return this;
  }

  /**
   * Get actorSubject
   * @return actorSubject
   */
  @NotNull @Size(min = 1, max = 255) 
  @Schema(name = "actorSubject", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("actorSubject")
  public String getActorSubject() {
    return actorSubject;
  }

  @JsonProperty("actorSubject")
  public void setActorSubject(String actorSubject) {
    this.actorSubject = actorSubject;
  }

  public PrivateResultWriteInput producerId(ProducerIdEnum producerId) {
    this.producerId = producerId;
    return this;
  }

  /**
   * Get producerId
   * @return producerId
   */
  @NotNull 
  @Schema(name = "producerId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("producerId")
  public ProducerIdEnum getProducerId() {
    return producerId;
  }

  @JsonProperty("producerId")
  public void setProducerId(ProducerIdEnum producerId) {
    this.producerId = producerId;
  }

  public PrivateResultWriteInput targetSpatialUnitId(String targetSpatialUnitId) {
    this.targetSpatialUnitId = targetSpatialUnitId;
    return this;
  }

  /**
   * Get targetSpatialUnitId
   * @return targetSpatialUnitId
   */
  @NotNull @Size(min = 1, max = 255) 
  @Schema(name = "targetSpatialUnitId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("targetSpatialUnitId")
  public String getTargetSpatialUnitId() {
    return targetSpatialUnitId;
  }

  @JsonProperty("targetSpatialUnitId")
  public void setTargetSpatialUnitId(String targetSpatialUnitId) {
    this.targetSpatialUnitId = targetSpatialUnitId;
  }

  public PrivateResultWriteInput expectedGeneration(Long expectedGeneration) {
    this.expectedGeneration = expectedGeneration;
    return this;
  }

  /**
   * Get expectedGeneration
   * minimum: 0
   * maximum: 9223372036854775807
   * @return expectedGeneration
   */
  @NotNull @Min(value = 0L) @Max(value = 9223372036854775807L) 
  @Schema(name = "expectedGeneration", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("expectedGeneration")
  public Long getExpectedGeneration() {
    return expectedGeneration;
  }

  @JsonProperty("expectedGeneration")
  public void setExpectedGeneration(Long expectedGeneration) {
    this.expectedGeneration = expectedGeneration;
  }

  public PrivateResultWriteInput writeId(UUID writeId) {
    this.writeId = writeId;
    return this;
  }

  /**
   * Get writeId
   * @return writeId
   */
  @NotNull @Valid 
  @Schema(name = "writeId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("writeId")
  public UUID getWriteId() {
    return writeId;
  }

  @JsonProperty("writeId")
  public void setWriteId(UUID writeId) {
    this.writeId = writeId;
  }

  public PrivateResultWriteInput outputDigest(String outputDigest) {
    this.outputDigest = outputDigest;
    return this;
  }

  /**
   * Get outputDigest
   * @return outputDigest
   */
  @NotNull @Pattern(regexp = "^[0-9a-f]{64}$") @Size(min = 64, max = 64) 
  @Schema(name = "outputDigest", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("outputDigest")
  public String getOutputDigest() {
    return outputDigest;
  }

  @JsonProperty("outputDigest")
  public void setOutputDigest(String outputDigest) {
    this.outputDigest = outputDigest;
  }

  public PrivateResultWriteInput codeBindings(Set<@Valid PrivateResultCodeBindingInput> codeBindings) {
    this.codeBindings = codeBindings;
    return this;
  }

  public PrivateResultWriteInput addCodeBindingsItem(PrivateResultCodeBindingInput codeBindingsItem) {
    if (this.codeBindings == null) {
      this.codeBindings = new LinkedHashSet<>();
    }
    this.codeBindings.add(codeBindingsItem);
    return this;
  }

  /**
   * Get codeBindings
   * @return codeBindings
   */
  @NotNull @Valid @Size(min = 1) 
  @Schema(name = "codeBindings", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("codeBindings")
  public Set<@Valid PrivateResultCodeBindingInput> getCodeBindings() {
    return codeBindings;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("codeBindings")
  public void setCodeBindings(Set<@Valid PrivateResultCodeBindingInput> codeBindings) {
    this.codeBindings = codeBindings;
  }

  public PrivateResultWriteInput targetTimes(List<@Valid PrivateResultTargetTimeInput> targetTimes) {
    this.targetTimes = targetTimes;
    return this;
  }

  public PrivateResultWriteInput addTargetTimesItem(PrivateResultTargetTimeInput targetTimesItem) {
    if (this.targetTimes == null) {
      this.targetTimes = new ArrayList<>();
    }
    this.targetTimes.add(targetTimesItem);
    return this;
  }

  /**
   * Get targetTimes
   * @return targetTimes
   */
  @NotNull @Valid @Size(max = 256) 
  @Schema(name = "targetTimes", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("targetTimes")
  public List<@Valid PrivateResultTargetTimeInput> getTargetTimes() {
    return targetTimes;
  }

  @JsonProperty("targetTimes")
  public void setTargetTimes(List<@Valid PrivateResultTargetTimeInput> targetTimes) {
    this.targetTimes = targetTimes;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultWriteInput privateResultWriteInput = (PrivateResultWriteInput) o;
    return Objects.equals(this.version, privateResultWriteInput.version) &&
        Objects.equals(this.policy, privateResultWriteInput.policy) &&
        Objects.equals(this.executionId, privateResultWriteInput.executionId) &&
        Objects.equals(this.executionType, privateResultWriteInput.executionType) &&
        Objects.equals(this.actorSubject, privateResultWriteInput.actorSubject) &&
        Objects.equals(this.producerId, privateResultWriteInput.producerId) &&
        Objects.equals(this.targetSpatialUnitId, privateResultWriteInput.targetSpatialUnitId) &&
        Objects.equals(this.expectedGeneration, privateResultWriteInput.expectedGeneration) &&
        Objects.equals(this.writeId, privateResultWriteInput.writeId) &&
        Objects.equals(this.outputDigest, privateResultWriteInput.outputDigest) &&
        Objects.equals(this.codeBindings, privateResultWriteInput.codeBindings) &&
        Objects.equals(this.targetTimes, privateResultWriteInput.targetTimes);
  }

  @Override
  public int hashCode() {
    return Objects.hash(version, policy, executionId, executionType, actorSubject, producerId, targetSpatialUnitId, expectedGeneration, writeId, outputDigest, codeBindings, targetTimes);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultWriteInput {\n");
    sb.append("    version: ").append(toIndentedString(version)).append("\n");
    sb.append("    policy: ").append(toIndentedString(policy)).append("\n");
    sb.append("    executionId: ").append(toIndentedString(executionId)).append("\n");
    sb.append("    executionType: ").append(toIndentedString(executionType)).append("\n");
    sb.append("    actorSubject: ").append(toIndentedString(actorSubject)).append("\n");
    sb.append("    producerId: ").append(toIndentedString(producerId)).append("\n");
    sb.append("    targetSpatialUnitId: ").append(toIndentedString(targetSpatialUnitId)).append("\n");
    sb.append("    expectedGeneration: ").append(toIndentedString(expectedGeneration)).append("\n");
    sb.append("    writeId: ").append(toIndentedString(writeId)).append("\n");
    sb.append("    outputDigest: ").append(toIndentedString(outputDigest)).append("\n");
    sb.append("    codeBindings: ").append(toIndentedString(codeBindings)).append("\n");
    sb.append("    targetTimes: ").append(toIndentedString(targetTimes)).append("\n");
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

