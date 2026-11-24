package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol;

import de.hsbo.kommonitor.datamanagement.api.AccessControlApi;
import de.hsbo.kommonitor.datamanagement.api.impl.BasePathController;
import de.hsbo.kommonitor.datamanagement.api.impl.database.LastModificationManager;
import de.hsbo.kommonitor.datamanagement.api.impl.util.ApiUtils;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.model.*;
import jakarta.servlet.http.HttpServletRequest;
import org.keycloak.admin.client.Keycloak;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Controller;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URISyntaxException;
import java.sql.SQLException;
import java.util.List;

@Controller
public class OrganizationalUnitController extends BasePathController implements AccessControlApi {

    private static final Logger LOG = LoggerFactory.getLogger(OrganizationalUnitController.class);

    private final ObjectMapper objectMapper;

    private final HttpServletRequest request;

    @Autowired
    OrganizationalUnitManager organizationalUnitManager;

    @Autowired
    private LastModificationManager lastModManager;

    @Autowired
    private Keycloak keycloak;

    @Autowired
    AuthInfoProviderFactory authInfoProviderFactory;

    @Autowired
    public OrganizationalUnitController(ObjectMapper objectMapper, HttpServletRequest request) {
        this.objectMapper = objectMapper;
        this.request = request;
    }

    @Override
    public ResponseEntity<List<OrganizationalUnitOverviewType>> getOrganizationalUnits() {
        LOG.debug("Received request to get all organizationalUnits");

        AuthInfoProvider authInfo = authInfoProviderFactory.createAuthInfoProvider();
        String accept = request.getHeader("Accept");

        if (accept != null && accept.contains("application/json")) {
            List<OrganizationalUnitOverviewType> roles = organizationalUnitManager.getOrganizationalUnits(authInfo);
            return new ResponseEntity<>(roles, HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    public ResponseEntity<OrganizationalUnitOverviewType> getOrganizationalUnitById(
            @P("organizationalUnitId") String organizationalUnitId) {
        LOG.debug("Received request to get organizationalUnit with id '{}'", organizationalUnitId);

        AuthInfoProvider authInfo = authInfoProviderFactory.createAuthInfoProvider();
        String accept = request.getHeader("Accept");
        try {
            if (accept != null && accept.contains("application/json")) {
                OrganizationalUnitOverviewType unit =
                        organizationalUnitManager.getOrganizationalUnitById(organizationalUnitId, authInfo);
                return new ResponseEntity<>(unit, HttpStatus.OK);
            } else {
                return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @Override
    @PreAuthorize("hasRequiredPermissionLevel('creator', 'users')")
    public ResponseEntity<Void> addOrganizationalUnit(OrganizationalUnitInputType organizationalUnitData) {
        LOG.info("Received request to insert new organizationalUnit with associated Roles");
        AuthInfoProvider provider = authInfoProviderFactory.createAuthInfoProvider();

        OrganizationalUnitOverviewType persisted;
        try {
            persisted = organizationalUnitManager.addOrganizationalUnit(organizationalUnitData, provider);
            lastModManager.updateLastDatabaseModificationAccessControl();
        } catch (Exception e1) {
            return ApiUtils.createResponseEntityFromException(e1);
        }

        if (persisted != null) {
            HttpHeaders responseHeaders = new HttpHeaders();

            String location = persisted.getOrganizationalUnitId();
            try {
                responseHeaders.setLocation(new URI(location));
            } catch (URISyntaxException e) {
                // return ApiResponseUtil.createResponseEntityFromException(e);
            }
            return new ResponseEntity<>(responseHeaders, HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override public ResponseEntity<Void> updateOrganizationalUnit(
            @P("organizationalUnitId") String organizationalUnitId,
            OrganizationalUnitInputType inputData) {
        LOG.info("Received request to update new organizationalUnit with associated Roles");
        String accept = request.getHeader("Accept");

        String persistedId;
        try {
            persistedId = organizationalUnitManager.updateOrganizationalUnit(inputData, organizationalUnitId);
            lastModManager.updateLastDatabaseModificationAccessControl();
        } catch (Exception e1) {
            return ApiUtils.createResponseEntityFromException(e1);
        }

        if (persistedId != null) {
            HttpHeaders responseHeaders = new HttpHeaders();
            try {
                responseHeaders.setLocation(new URI(persistedId));
            } catch (URISyntaxException e) {
                // return ApiResponseUtil.createResponseEntityFromException(e);
            }
            return new ResponseEntity<>(responseHeaders, HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override public ResponseEntity deleteOrganizationalUnit(@P("organizationalUnitId") String organizationalUnitId) {
        LOG.info("Received request to delete organizationalUnit and associated roles for id '{}'",
                    organizationalUnitId);
        try {
            boolean isDeleted = organizationalUnitManager.deleteOrganizationalUnitAndRolesById(organizationalUnitId);
            lastModManager.updateLastDatabaseModificationAccessControl();

            if (isDeleted) {
                return new ResponseEntity<>(HttpStatus.OK);
            } else {
                return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            }

        } catch (DataIntegrityViolationException e) {
            // PostgreSQL foreign-key rejection after transaction rollback. Preserve other failures.
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException sql && "23503".equals(sql.getSQLState())) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                            .body(new ErrorType().type("CONFLICT").label("Organizational unit deletion conflict")
                                    .message("The organizational unit cannot be deleted while dependent resources or organizational units exist."));
                }
            }
            return ApiUtils.createResponseEntityFromException(e);
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override public ResponseEntity<OrganizationalUnitPermissionOverviewType> getOrganizationalUnitPermissions(
            @P("organizationalUnitId") String organizationalUnitId,
            String resourceType) {
        LOG.info("Received request to get organizationalUnit permissions for id '{}' and resourceType '{}'",
                organizationalUnitId, resourceType);
        String accept = request.getHeader("Accept");

        ResourceType parsedResourceType = null;
        if (resourceType != null) {
            try {
                parsedResourceType = ResourceType.fromValue(resourceType);
            } catch (IllegalArgumentException e) {
                LOG.warn("Invalid resourceType '{}' requested for organizationalUnit permissions", resourceType);
                return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
            }
        }

        try {
            if (accept != null && accept.contains("application/json")) {
                OrganizationalUnitPermissionOverviewType permissions =
                        organizationalUnitManager.getOrganizationalUnitPermissionsById(
                                organizationalUnitId, parsedResourceType);
                return new ResponseEntity<>(permissions, HttpStatus.OK);
            } else {
                return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override
    public ResponseEntity<OrganizationalUnitRoleAuthorityType> getOrganizationalUnitRoleAuthorities(
            @P("organizationalUnitId") String organizationalUnitId) {
        LOG.info("Received request to get organizationalUnit role authorities for id '{}'", organizationalUnitId);
        String accept = request.getHeader("Accept");
        try {
            if (accept != null && accept.contains("application/json")) {
                OrganizationalUnitRoleAuthorityType roleAuthority = new OrganizationalUnitRoleAuthorityType(
                        organizationalUnitManager.getGroupAdminRoles(organizationalUnitId)
                );
                        ;
                return new ResponseEntity<>(roleAuthority, HttpStatus.OK);
            } else {
                return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override
    public ResponseEntity<OrganizationalUnitRoleDelegateType> getOrganizationalUnitRoleDelegates(
            @P("organizationalUnitId")String organizationalUnitId) {
        LOG.info("Received request to get organizationalUnit role delegates for id '{}'", organizationalUnitId);
        String accept = request.getHeader("Accept");
        try {
            if (accept != null && accept.contains("application/json")) {
                OrganizationalUnitRoleDelegateType roleAuthority = new OrganizationalUnitRoleDelegateType(
                        organizationalUnitManager.getDelegatedGroupAdminRoles(organizationalUnitId)
                );
                return new ResponseEntity<>(roleAuthority, HttpStatus.OK);
            } else {
                return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForOrganization(#organizationalUnitId)")
    @Override
    public ResponseEntity<Void> updateRoleDelegates(@P("organizationalUnitId")String organizationalUnitId,
                                                    List<GroupAdminRolesPUTInputType> organizationalUnitData) {
        LOG.info("Received request to update organizationalUnit role delegates for id '{}'", organizationalUnitId);
        try {
            organizationalUnitManager.updateDelegatedGroupAdminRoles(organizationalUnitId, organizationalUnitData);
            return new ResponseEntity<>(HttpStatus.OK);
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForAdminOperations()")
    @Override
    public ResponseEntity<List<OrganizationalUnitPermissionOverviewType>> updateOrganizationalUnitPermissions(
            List<OrganizationalUnitPermissionInputType> organizationalUnitPermissionData) {
        LOG.info("Received request to update dataset permissions for {} organizationalUnit(s)",
                organizationalUnitPermissionData != null ? organizationalUnitPermissionData.size() : 0);
        try {
            List<OrganizationalUnitPermissionOverviewType> updated =
                    organizationalUnitManager.updateOrganizationalUnitPermissions(organizationalUnitPermissionData);
            lastModManager.updateLastDatabaseModificationAccessControl();
            lastModManager.updateLastDatabaseModificationResources();
            return new ResponseEntity<>(updated, HttpStatus.OK);
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

    @PreAuthorize("isAuthorizedForAdminOperations()")
    @Override
    public ResponseEntity<Void> syncAllOrganizationalUnits() {
        LOG.debug("Received request to synchronize all organizationalUnits");
        organizationalUnitManager.syncAllOrganizationalUnits();
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @PreAuthorize("isAuthorizedForAdminOperations()")
    @Override
    public ResponseEntity<Void> syncOrganizationalUnit(String organizationalUnitId) {
        LOG.debug("Received request to synchronize organizationalUnit with ID '{}'.", organizationalUnitId);
        try {
            organizationalUnitManager.syncOrganizationalUnit(organizationalUnitId);
            return new ResponseEntity<>(HttpStatus.OK);
        } catch (Exception e) {
            return ApiUtils.createResponseEntityFromException(e);
        }
    }

}
