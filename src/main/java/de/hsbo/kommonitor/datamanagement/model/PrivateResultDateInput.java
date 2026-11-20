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
 * Original DATED path components. Must form a real calendar date; no defaulting or date truncation.
 */

@Schema(name = "PrivateResultDateInput", description = "Original DATED path components. Must form a real calendar date; no defaulting or date truncation.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultDateInput implements Serializable {

  private static final long serialVersionUID = 1L;

  private Integer year;

  private Integer month;

  private Integer day;

  public PrivateResultDateInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultDateInput(Integer year, Integer month, Integer day) {
    this.year = year;
    this.month = month;
    this.day = day;
  }

  public PrivateResultDateInput year(Integer year) {
    this.year = year;
    return this;
  }

  /**
   * Get year
   * minimum: 1
   * maximum: 9999
   * @return year
   */
  @NotNull @Min(value = 1) @Max(value = 9999) 
  @Schema(name = "year", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("year")
  public Integer getYear() {
    return year;
  }

  @JsonProperty("year")
  public void setYear(Integer year) {
    this.year = year;
  }

  public PrivateResultDateInput month(Integer month) {
    this.month = month;
    return this;
  }

  /**
   * Get month
   * minimum: 1
   * maximum: 12
   * @return month
   */
  @NotNull @Min(value = 1) @Max(value = 12) 
  @Schema(name = "month", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("month")
  public Integer getMonth() {
    return month;
  }

  @JsonProperty("month")
  public void setMonth(Integer month) {
    this.month = month;
  }

  public PrivateResultDateInput day(Integer day) {
    this.day = day;
    return this;
  }

  /**
   * Get day
   * minimum: 1
   * maximum: 31
   * @return day
   */
  @NotNull @Min(value = 1) @Max(value = 31) 
  @Schema(name = "day", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("day")
  public Integer getDay() {
    return day;
  }

  @JsonProperty("day")
  public void setDay(Integer day) {
    this.day = day;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultDateInput privateResultDateInput = (PrivateResultDateInput) o;
    return Objects.equals(this.year, privateResultDateInput.year) &&
        Objects.equals(this.month, privateResultDateInput.month) &&
        Objects.equals(this.day, privateResultDateInput.day);
  }

  @Override
  public int hashCode() {
    return Objects.hash(year, month, day);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultDateInput {\n");
    sb.append("    year: ").append(toIndentedString(year)).append("\n");
    sb.append("    month: ").append(toIndentedString(month)).append("\n");
    sb.append("    day: ").append(toIndentedString(day)).append("\n");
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

