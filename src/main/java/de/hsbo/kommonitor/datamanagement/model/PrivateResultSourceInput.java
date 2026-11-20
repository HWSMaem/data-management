package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultSelectorInput;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultSourceInputDate;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultUsedRecordInput;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
 * One actually performed input read, including an explicitly captured empty usedRecords list. INDICATOR requires actual sourceJoinId and spatialUnitId; linked GEORESOURCE binds its actual spatialUnitId. Other absent join/level bindings are null. DATED requires original date components, UNDATED requires date&#x3D;null. Derived indicator reads bind both returned origin headers, otherwise both are null. Historical revision is retained even if the source later recomputes. No source values, URLs, tokens or grants. RESOURCE also permits actually used non-feature metadata reads, always UNDATED with an explicit empty usedRecords list; resource/actual join bindings remain mandatory.
 */

@Schema(name = "PrivateResultSourceInput", description = "One actually performed input read, including an explicitly captured empty usedRecords list. INDICATOR requires actual sourceJoinId and spatialUnitId; linked GEORESOURCE binds its actual spatialUnitId. Other absent join/level bindings are null. DATED requires original date components, UNDATED requires date=null. Derived indicator reads bind both returned origin headers, otherwise both are null. Historical revision is retained even if the source later recomputes. No source values, URLs, tokens or grants. RESOURCE also permits actually used non-feature metadata reads, always UNDATED with an explicit empty usedRecords list; resource/actual join bindings remain mandatory.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultSourceInput implements Serializable {

  private static final long serialVersionUID = 1L;

  /**
   * Gets or Sets resourceType
   */
  public enum ResourceTypeEnum {
    INDICATOR("INDICATOR"),
    
    SPATIAL_UNIT("SPATIAL_UNIT"),
    
    GEORESOURCE("GEORESOURCE"),
    
    PROCESS_SCRIPT("PROCESS_SCRIPT");

    private final String value;

    ResourceTypeEnum(String value) {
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
    public static ResourceTypeEnum fromValue(String value) {
      for (ResourceTypeEnum b : ResourceTypeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private ResourceTypeEnum resourceType;

  private String resourceId;

  private String sourceJoinId = null;

  private String spatialUnitId = null;

  /**
   * Gets or Sets readMode
   */
  public enum ReadModeEnum {
    DATED("DATED"),
    
    UNDATED("UNDATED");

    private final String value;

    ReadModeEnum(String value) {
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
    public static ReadModeEnum fromValue(String value) {
      for (ReadModeEnum b : ReadModeEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  private ReadModeEnum readMode;

  private PrivateResultSourceInputDate date = null;

  private PrivateResultSelectorInput selector;

  private List<@Valid PrivateResultUsedRecordInput> usedRecords = new ArrayList<>();

  private Long privateResultGeneration = null;

  private UUID privateResultRevision = null;

  public PrivateResultSourceInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultSourceInput(ResourceTypeEnum resourceType, String resourceId, String sourceJoinId, String spatialUnitId, ReadModeEnum readMode, PrivateResultSourceInputDate date, PrivateResultSelectorInput selector, List<@Valid PrivateResultUsedRecordInput> usedRecords, Long privateResultGeneration, UUID privateResultRevision) {
    this.resourceType = resourceType;
    this.resourceId = resourceId;
    this.sourceJoinId = sourceJoinId;
    this.spatialUnitId = spatialUnitId;
    this.readMode = readMode;
    this.date = date;
    this.selector = selector;
    this.usedRecords = usedRecords;
    this.privateResultGeneration = privateResultGeneration;
    this.privateResultRevision = privateResultRevision;
  }

  public PrivateResultSourceInput resourceType(ResourceTypeEnum resourceType) {
    this.resourceType = resourceType;
    return this;
  }

  /**
   * Get resourceType
   * @return resourceType
   */
  @NotNull 
  @Schema(name = "resourceType", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("resourceType")
  public ResourceTypeEnum getResourceType() {
    return resourceType;
  }

  @JsonProperty("resourceType")
  public void setResourceType(ResourceTypeEnum resourceType) {
    this.resourceType = resourceType;
  }

  public PrivateResultSourceInput resourceId(String resourceId) {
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

  public PrivateResultSourceInput sourceJoinId(String sourceJoinId) {
    this.sourceJoinId = sourceJoinId;
    return this;
  }

  /**
   * Get sourceJoinId
   * @return sourceJoinId
   */
  @Size(min = 1, max = 255) 
  @Schema(name = "sourceJoinId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("sourceJoinId")
  public String getSourceJoinId() {
    return sourceJoinId;
  }

  @JsonProperty("sourceJoinId")
  public void setSourceJoinId(String sourceJoinId) {
    this.sourceJoinId = sourceJoinId;
  }

  public PrivateResultSourceInput spatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
    return this;
  }

  /**
   * Get spatialUnitId
   * @return spatialUnitId
   */
  @Size(min = 1, max = 255) 
  @Schema(name = "spatialUnitId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("spatialUnitId")
  public String getSpatialUnitId() {
    return spatialUnitId;
  }

  @JsonProperty("spatialUnitId")
  public void setSpatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
  }

  public PrivateResultSourceInput readMode(ReadModeEnum readMode) {
    this.readMode = readMode;
    return this;
  }

  /**
   * Get readMode
   * @return readMode
   */
  @NotNull 
  @Schema(name = "readMode", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("readMode")
  public ReadModeEnum getReadMode() {
    return readMode;
  }

  @JsonProperty("readMode")
  public void setReadMode(ReadModeEnum readMode) {
    this.readMode = readMode;
  }

  public PrivateResultSourceInput date(PrivateResultSourceInputDate date) {
    this.date = date;
    return this;
  }

  /**
   * Get date
   * @return date
   */
  @Valid 
  @Schema(name = "date", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("date")
  public PrivateResultSourceInputDate getDate() {
    return date;
  }

  @JsonProperty("date")
  public void setDate(PrivateResultSourceInputDate date) {
    this.date = date;
  }

  public PrivateResultSourceInput selector(PrivateResultSelectorInput selector) {
    this.selector = selector;
    return this;
  }

  /**
   * Get selector
   * @return selector
   */
  @NotNull @Valid 
  @Schema(name = "selector", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("selector")
  public PrivateResultSelectorInput getSelector() {
    return selector;
  }

  @JsonProperty("selector")
  public void setSelector(PrivateResultSelectorInput selector) {
    this.selector = selector;
  }

  public PrivateResultSourceInput usedRecords(List<@Valid PrivateResultUsedRecordInput> usedRecords) {
    this.usedRecords = usedRecords;
    return this;
  }

  public PrivateResultSourceInput addUsedRecordsItem(PrivateResultUsedRecordInput usedRecordsItem) {
    if (this.usedRecords == null) {
      this.usedRecords = new ArrayList<>();
    }
    this.usedRecords.add(usedRecordsItem);
    return this;
  }

  /**
   * Get usedRecords
   * @return usedRecords
   */
  @NotNull @Valid @Size(max = 100000) 
  @Schema(name = "usedRecords", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("usedRecords")
  public List<@Valid PrivateResultUsedRecordInput> getUsedRecords() {
    return usedRecords;
  }

  @JsonProperty("usedRecords")
  public void setUsedRecords(List<@Valid PrivateResultUsedRecordInput> usedRecords) {
    this.usedRecords = usedRecords;
  }

  public PrivateResultSourceInput privateResultGeneration(Long privateResultGeneration) {
    this.privateResultGeneration = privateResultGeneration;
    return this;
  }

  /**
   * Get privateResultGeneration
   * minimum: 1
   * @return privateResultGeneration
   */
  @Min(value = 1L) 
  @Schema(name = "privateResultGeneration", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("privateResultGeneration")
  public Long getPrivateResultGeneration() {
    return privateResultGeneration;
  }

  @JsonProperty("privateResultGeneration")
  public void setPrivateResultGeneration(Long privateResultGeneration) {
    this.privateResultGeneration = privateResultGeneration;
  }

  public PrivateResultSourceInput privateResultRevision(UUID privateResultRevision) {
    this.privateResultRevision = privateResultRevision;
    return this;
  }

  /**
   * Get privateResultRevision
   * @return privateResultRevision
   */
  @Valid 
  @Schema(name = "privateResultRevision", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("privateResultRevision")
  public UUID getPrivateResultRevision() {
    return privateResultRevision;
  }

  @JsonProperty("privateResultRevision")
  public void setPrivateResultRevision(UUID privateResultRevision) {
    this.privateResultRevision = privateResultRevision;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultSourceInput privateResultSourceInput = (PrivateResultSourceInput) o;
    return Objects.equals(this.resourceType, privateResultSourceInput.resourceType) &&
        Objects.equals(this.resourceId, privateResultSourceInput.resourceId) &&
        Objects.equals(this.sourceJoinId, privateResultSourceInput.sourceJoinId) &&
        Objects.equals(this.spatialUnitId, privateResultSourceInput.spatialUnitId) &&
        Objects.equals(this.readMode, privateResultSourceInput.readMode) &&
        Objects.equals(this.date, privateResultSourceInput.date) &&
        Objects.equals(this.selector, privateResultSourceInput.selector) &&
        Objects.equals(this.usedRecords, privateResultSourceInput.usedRecords) &&
        Objects.equals(this.privateResultGeneration, privateResultSourceInput.privateResultGeneration) &&
        Objects.equals(this.privateResultRevision, privateResultSourceInput.privateResultRevision);
  }

  @Override
  public int hashCode() {
    return Objects.hash(resourceType, resourceId, sourceJoinId, spatialUnitId, readMode, date, selector, usedRecords, privateResultGeneration, privateResultRevision);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultSourceInput {\n");
    sb.append("    resourceType: ").append(toIndentedString(resourceType)).append("\n");
    sb.append("    resourceId: ").append(toIndentedString(resourceId)).append("\n");
    sb.append("    sourceJoinId: ").append(toIndentedString(sourceJoinId)).append("\n");
    sb.append("    spatialUnitId: ").append(toIndentedString(spatialUnitId)).append("\n");
    sb.append("    readMode: ").append(toIndentedString(readMode)).append("\n");
    sb.append("    date: ").append(toIndentedString(date)).append("\n");
    sb.append("    selector: ").append(toIndentedString(selector)).append("\n");
    sb.append("    usedRecords: ").append(toIndentedString(usedRecords)).append("\n");
    sb.append("    privateResultGeneration: ").append(toIndentedString(privateResultGeneration)).append("\n");
    sb.append("    privateResultRevision: ").append(toIndentedString(privateResultRevision)).append("\n");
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

