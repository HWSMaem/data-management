package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import de.hsbo.kommonitor.datamanagement.model.PrivateResultSourceInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
 * Exactly one entry for every actually written valueMapping.timestamp, using its existing ISO date type. Complete inputs for that time; an explicitly captured empty inputs list is allowed. No duplicate or unwritten target timestamp. Global per-PUT limits apply across all times.
 */

@Schema(name = "PrivateResultTargetTimeInput", description = "Exactly one entry for every actually written valueMapping.timestamp, using its existing ISO date type. Complete inputs for that time; an explicitly captured empty inputs list is allowed. No duplicate or unwritten target timestamp. Global per-PUT limits apply across all times.")
@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class PrivateResultTargetTimeInput implements Serializable {

  private static final long serialVersionUID = 1L;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate timestamp;

  private List<@Valid PrivateResultSourceInput> sources = new ArrayList<>();

  public PrivateResultTargetTimeInput() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PrivateResultTargetTimeInput(LocalDate timestamp, List<@Valid PrivateResultSourceInput> sources) {
    this.timestamp = timestamp;
    this.sources = sources;
  }

  public PrivateResultTargetTimeInput timestamp(LocalDate timestamp) {
    this.timestamp = timestamp;
    return this;
  }

  /**
   * Get timestamp
   * @return timestamp
   */
  @NotNull @Valid 
  @Schema(name = "timestamp", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("timestamp")
  public LocalDate getTimestamp() {
    return timestamp;
  }

  @JsonProperty("timestamp")
  public void setTimestamp(LocalDate timestamp) {
    this.timestamp = timestamp;
  }

  public PrivateResultTargetTimeInput sources(List<@Valid PrivateResultSourceInput> sources) {
    this.sources = sources;
    return this;
  }

  public PrivateResultTargetTimeInput addSourcesItem(PrivateResultSourceInput sourcesItem) {
    if (this.sources == null) {
      this.sources = new ArrayList<>();
    }
    this.sources.add(sourcesItem);
    return this;
  }

  /**
   * Get sources
   * @return sources
   */
  @NotNull @Valid @Size(max = 256) 
  @Schema(name = "sources", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("sources")
  public List<@Valid PrivateResultSourceInput> getSources() {
    return sources;
  }

  @JsonProperty("sources")
  public void setSources(List<@Valid PrivateResultSourceInput> sources) {
    this.sources = sources;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PrivateResultTargetTimeInput privateResultTargetTimeInput = (PrivateResultTargetTimeInput) o;
    return Objects.equals(this.timestamp, privateResultTargetTimeInput.timestamp) &&
        Objects.equals(this.sources, privateResultTargetTimeInput.sources);
  }

  @Override
  public int hashCode() {
    return Objects.hash(timestamp, sources);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PrivateResultTargetTimeInput {\n");
    sb.append("    timestamp: ").append(toIndentedString(timestamp)).append("\n");
    sb.append("    sources: ").append(toIndentedString(sources)).append("\n");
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

