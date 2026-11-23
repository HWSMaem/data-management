package de.hsbo.kommonitor.datamanagement.model;

// Generator 7.23.0 drops this import when normalizing enum-bearing oneOf models.
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
 * IndicatorSpatialUnitJoinItem
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", comments = "Generator version: 7.23.0")
public class IndicatorSpatialUnitJoinItem implements Serializable {

  private static final long serialVersionUID = 1L;

  private List<String> permissions = new ArrayList<>();

  private @Nullable String ownerId;

  private String spatialUnitId;

  private String spatialUnitName;

  private List<PermissionLevelType> userPermissions = new ArrayList<>();

  private @Nullable Boolean isPublic;

  @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  private @Nullable Long privateResultGeneration;

  /**
   * Read-only guard state only; no provenance/source IDs. BLOCKED and FAILED never deliver regional values.
   */
  public enum PrivateResultStateEnum {
    ACTIVE("ACTIVE"),
    
    BLOCKED("BLOCKED"),
    
    FAILED("FAILED");

    private final String value;

    PrivateResultStateEnum(String value) {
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
    public static PrivateResultStateEnum fromValue(String value) {
      for (PrivateResultStateEnum b : PrivateResultStateEnum.values()) {
        if (b.value.equals(value)) {
          return b;
        }
      }
      throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
  }

  @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  private @Nullable PrivateResultStateEnum privateResultState;

  public IndicatorSpatialUnitJoinItem() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public IndicatorSpatialUnitJoinItem(String spatialUnitId, String spatialUnitName) {
    this.spatialUnitId = spatialUnitId;
    this.spatialUnitName = spatialUnitName;
  }

  public IndicatorSpatialUnitJoinItem permissions(List<String> permissions) {
    this.permissions = permissions;
    return this;
  }

  public IndicatorSpatialUnitJoinItem addPermissionsItem(String permissionsItem) {
    if (this.permissions == null) {
      this.permissions = new ArrayList<>();
    }
    this.permissions.add(permissionsItem);
    return this;
  }

  /**
   * list of permissions on this entity
   * @return permissions
   */
  
  @Schema(name = "permissions", description = "list of permissions on this entity", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("permissions")
  public List<String> getPermissions() {
    return permissions;
  }

  @JsonProperty("permissions")
  public void setPermissions(List<String> permissions) {
    this.permissions = permissions;
  }

  public IndicatorSpatialUnitJoinItem ownerId(@Nullable String ownerId) {
    this.ownerId = ownerId;
    return this;
  }

  /**
   * identifier of the owning group
   * @return ownerId
   */
  
  @Schema(name = "ownerId", description = "identifier of the owning group", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("ownerId")
  public @Nullable String getOwnerId() {
    return ownerId;
  }

  @JsonProperty("ownerId")
  public void setOwnerId(@Nullable String ownerId) {
    this.ownerId = ownerId;
  }

  public IndicatorSpatialUnitJoinItem spatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
    return this;
  }

  /**
   * ID of the applicable spatial unit
   * @return spatialUnitId
   */
  @NotNull 
  @Schema(name = "spatialUnitId", description = "ID of the applicable spatial unit", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("spatialUnitId")
  public String getSpatialUnitId() {
    return spatialUnitId;
  }

  @JsonProperty("spatialUnitId")
  public void setSpatialUnitId(String spatialUnitId) {
    this.spatialUnitId = spatialUnitId;
  }

  public IndicatorSpatialUnitJoinItem spatialUnitName(String spatialUnitName) {
    this.spatialUnitName = spatialUnitName;
    return this;
  }

  /**
   * name of the applicable spatial unit
   * @return spatialUnitName
   */
  @NotNull 
  @Schema(name = "spatialUnitName", description = "name of the applicable spatial unit", requiredMode = Schema.RequiredMode.REQUIRED)
  @JsonProperty("spatialUnitName")
  public String getSpatialUnitName() {
    return spatialUnitName;
  }

  @JsonProperty("spatialUnitName")
  public void setSpatialUnitName(String spatialUnitName) {
    this.spatialUnitName = spatialUnitName;
  }

  public IndicatorSpatialUnitJoinItem userPermissions(List<PermissionLevelType> userPermissions) {
    this.userPermissions = userPermissions;
    return this;
  }

  public IndicatorSpatialUnitJoinItem addUserPermissionsItem(PermissionLevelType userPermissionsItem) {
    if (this.userPermissions == null) {
      this.userPermissions = new ArrayList<>();
    }
    this.userPermissions.add(userPermissionsItem);
    return this;
  }

  /**
   * list of permissions that are effective on this dataset for the current user
   * @return userPermissions
   */
  @Valid 
  @Schema(name = "userPermissions", description = "list of permissions that are effective on this dataset for the current user", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("userPermissions")
  public List<PermissionLevelType> getUserPermissions() {
    return userPermissions;
  }

  @JsonProperty("userPermissions")
  public void setUserPermissions(List<PermissionLevelType> userPermissions) {
    this.userPermissions = userPermissions;
  }

  public IndicatorSpatialUnitJoinItem isPublic(@Nullable Boolean isPublic) {
    this.isPublic = isPublic;
    return this;
  }

  /**
   * flag whether the resource is publicly accessible
   * @return isPublic
   */
  
  @Schema(name = "isPublic", description = "flag whether the resource is publicly accessible", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("isPublic")
  public @Nullable Boolean getIsPublic() {
    return isPublic;
  }

  @JsonProperty("isPublic")
  public void setIsPublic(@Nullable Boolean isPublic) {
    this.isPublic = isPublic;
  }

  public IndicatorSpatialUnitJoinItem privateResultGeneration(@Nullable Long privateResultGeneration) {
    this.privateResultGeneration = privateResultGeneration;
    return this;
  }

  /**
   * Only for already visible marked joins. Current generation for expectedGeneration. Absence does not authorize legacy-join conversion.
   * minimum: 1
   * @return privateResultGeneration
   */
  @Min(value = 1L) 
  @Schema(name = "privateResultGeneration", accessMode = Schema.AccessMode.READ_ONLY, description = "Only for already visible marked joins. Current generation for expectedGeneration. Absence does not authorize legacy-join conversion.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("privateResultGeneration")
  public @Nullable Long getPrivateResultGeneration() {
    return privateResultGeneration;
  }

  @JsonProperty("privateResultGeneration")
  public void setPrivateResultGeneration(@Nullable Long privateResultGeneration) {
    this.privateResultGeneration = privateResultGeneration;
  }

  public IndicatorSpatialUnitJoinItem privateResultState(@Nullable PrivateResultStateEnum privateResultState) {
    this.privateResultState = privateResultState;
    return this;
  }

  /**
   * Read-only guard state only; no provenance/source IDs. BLOCKED and FAILED never deliver regional values.
   * @return privateResultState
   */
  
  @Schema(name = "privateResultState", accessMode = Schema.AccessMode.READ_ONLY, description = "Read-only guard state only; no provenance/source IDs. BLOCKED and FAILED never deliver regional values.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
  @JsonProperty("privateResultState")
  public @Nullable PrivateResultStateEnum getPrivateResultState() {
    return privateResultState;
  }

  @JsonProperty("privateResultState")
  public void setPrivateResultState(@Nullable PrivateResultStateEnum privateResultState) {
    this.privateResultState = privateResultState;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    IndicatorSpatialUnitJoinItem indicatorSpatialUnitJoinItem = (IndicatorSpatialUnitJoinItem) o;
    return Objects.equals(this.permissions, indicatorSpatialUnitJoinItem.permissions) &&
        Objects.equals(this.ownerId, indicatorSpatialUnitJoinItem.ownerId) &&
        Objects.equals(this.spatialUnitId, indicatorSpatialUnitJoinItem.spatialUnitId) &&
        Objects.equals(this.spatialUnitName, indicatorSpatialUnitJoinItem.spatialUnitName) &&
        Objects.equals(this.userPermissions, indicatorSpatialUnitJoinItem.userPermissions) &&
        Objects.equals(this.isPublic, indicatorSpatialUnitJoinItem.isPublic) &&
        Objects.equals(this.privateResultGeneration, indicatorSpatialUnitJoinItem.privateResultGeneration) &&
        Objects.equals(this.privateResultState, indicatorSpatialUnitJoinItem.privateResultState);
  }

  @Override
  public int hashCode() {
    return Objects.hash(permissions, ownerId, spatialUnitId, spatialUnitName, userPermissions, isPublic, privateResultGeneration, privateResultState);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class IndicatorSpatialUnitJoinItem {\n");
    sb.append("    permissions: ").append(toIndentedString(permissions)).append("\n");
    sb.append("    ownerId: ").append(toIndentedString(ownerId)).append("\n");
    sb.append("    spatialUnitId: ").append(toIndentedString(spatialUnitId)).append("\n");
    sb.append("    spatialUnitName: ").append(toIndentedString(spatialUnitName)).append("\n");
    sb.append("    userPermissions: ").append(toIndentedString(userPermissions)).append("\n");
    sb.append("    isPublic: ").append(toIndentedString(isPublic)).append("\n");
    sb.append("    privateResultGeneration: ").append(toIndentedString(privateResultGeneration)).append("\n");
    sb.append("    privateResultState: ").append(toIndentedString(privateResultState)).append("\n");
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

