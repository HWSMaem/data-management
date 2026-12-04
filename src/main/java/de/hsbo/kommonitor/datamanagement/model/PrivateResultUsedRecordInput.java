package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.lang.Nullable;
import java.io.Serializable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * Actual used contribution, no source values. featureId is the existing business ID. recordId is the real record key if present, otherwise null; never invent per-cell IDs. Validity and geometry reference dates preserve the actual read, null only when absent. valueTimes lists all actually used value dates; empty for geometry-only reads. Actual interval/date consistency is checked by Data Management.
 */

@Schema(name = "PrivateResultUsedRecordInput", description = "Actual used contribution, no source values. featureId is the existing business ID. recordId is the real record key if present, otherwise null; never invent per-cell IDs. Validity and geometry reference dates preserve the actual read, null only when absent. valueTimes lists all actually used value dates; empty for geometry-only reads. Actual interval/date consistency is checked by Data Management.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultUsedRecordInput implements Serializable {

  private static final long serialVersionUID = 1L;

  private String featureId;

  private String recordId = null;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate validStartDate = null;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate validEndDate = null;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate geometryDate = null;

  private Set<LocalDate> valueTimes = new LinkedHashSet<>();

  public PrivateResultUsedRecordInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultUsedRecordInput(String featureId, String recordId, LocalDate validStartDate, LocalDate validEndDate, LocalDate geometryDate, Set<LocalDate> valueTimes) {
    this.featureId = featureId;
    this.recordId = recordId;
    this.validStartDate = validStartDate;
    this.validEndDate = validEndDate;
    this.geometryDate = geometryDate;
    this.valueTimes = valueTimes;
  }

  public PrivateResultUsedRecordInput featureId(String featureId) {
    this.featureId = featureId;
    return this;
  }

  /**
   * Get featureId
   * @return featureId
   */
  @NotNull @Size(min = 1, max = 255) 
  @Schema(name = "featureId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("featureId")
  public String getFeatureId() {
    return featureId;
  }

  @JsonProperty("featureId")
  public void setFeatureId(String featureId) {
    this.featureId = featureId;
  }

  public PrivateResultUsedRecordInput recordId(String recordId) {
    this.recordId = recordId;
    return this;
  }

  /**
   * Get recordId
   * @return recordId
   */
  @Size(min = 1, max = 255) 
  @Schema(name = "recordId", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("recordId")
  public String getRecordId() {
    return recordId;
  }

  @JsonProperty("recordId")
  public void setRecordId(String recordId) {
    this.recordId = recordId;
  }

  public PrivateResultUsedRecordInput validStartDate(LocalDate validStartDate) {
    this.validStartDate = validStartDate;
    return this;
  }

  /**
   * Get validStartDate
   * @return validStartDate
   */
  @Valid 
  @Schema(name = "validStartDate", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("validStartDate")
  public LocalDate getValidStartDate() {
    return validStartDate;
  }

  @JsonProperty("validStartDate")
  public void setValidStartDate(LocalDate validStartDate) {
    this.validStartDate = validStartDate;
  }

  public PrivateResultUsedRecordInput validEndDate(LocalDate validEndDate) {
    this.validEndDate = validEndDate;
    return this;
  }

  /**
   * Get validEndDate
   * @return validEndDate
   */
  @Valid 
  @Schema(name = "validEndDate", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("validEndDate")
  public LocalDate getValidEndDate() {
    return validEndDate;
  }

  @JsonProperty("validEndDate")
  public void setValidEndDate(LocalDate validEndDate) {
    this.validEndDate = validEndDate;
  }

  public PrivateResultUsedRecordInput geometryDate(LocalDate geometryDate) {
    this.geometryDate = geometryDate;
    return this;
  }

  /**
   * Get geometryDate
   * @return geometryDate
   */
  @Valid 
  @Schema(name = "geometryDate", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("geometryDate")
  public LocalDate getGeometryDate() {
    return geometryDate;
  }

  @JsonProperty("geometryDate")
  public void setGeometryDate(LocalDate geometryDate) {
    this.geometryDate = geometryDate;
  }

  public PrivateResultUsedRecordInput valueTimes(Set<LocalDate> valueTimes) {
    this.valueTimes = valueTimes;
    return this;
  }

  public PrivateResultUsedRecordInput addValueTimesItem(LocalDate valueTimesItem) {
    if (this.valueTimes == null) {
      this.valueTimes = new LinkedHashSet<>();
    }
    this.valueTimes.add(valueTimesItem);
    return this;
  }

  /**
   * Get valueTimes
   * @return valueTimes
   */
  @NotNull @Valid 
  @Schema(name = "valueTimes", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("valueTimes")
  public Set<LocalDate> getValueTimes() {
    return valueTimes;
  }

  @JsonDeserialize(as = LinkedHashSet.class)
  @JsonProperty("valueTimes")
  public void setValueTimes(Set<LocalDate> valueTimes) {
    this.valueTimes = valueTimes;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultUsedRecordInput privateResultUsedRecordInput = (PrivateResultUsedRecordInput) o;
    return Objects.equals(this.featureId, privateResultUsedRecordInput.featureId) &&
        Objects.equals(this.recordId, privateResultUsedRecordInput.recordId) &&
        Objects.equals(this.validStartDate, privateResultUsedRecordInput.validStartDate) &&
        Objects.equals(this.validEndDate, privateResultUsedRecordInput.validEndDate) &&
        Objects.equals(this.geometryDate, privateResultUsedRecordInput.geometryDate) &&
        Objects.equals(this.valueTimes, privateResultUsedRecordInput.valueTimes);
  }

  @Override
  public int hashCode() {
    return Objects.hash(featureId, recordId, validStartDate, validEndDate, geometryDate, valueTimes);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultUsedRecordInput {\n");
    sb.append("    featureId: ").append(toIndentedString(featureId)).append("\n");
    sb.append("    recordId: ").append(toIndentedString(recordId)).append("\n");
    sb.append("    validStartDate: ").append(toIndentedString(validStartDate)).append("\n");
    sb.append("    validEndDate: ").append(toIndentedString(validEndDate)).append("\n");
    sb.append("    geometryDate: ").append(toIndentedString(geometryDate)).append("\n");
    sb.append("    valueTimes: ").append(toIndentedString(valueTimes)).append("\n");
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

