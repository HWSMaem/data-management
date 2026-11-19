package de.hsbo.kommonitor.datamanagement.spatialaccess.preview.provider;

import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.PermissionEntity;
import de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.scoped.GroupScopedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParser;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import de.hsbo.kommonitor.datamanagement.model.PermissionResourceType;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import static de.hsbo.kommonitor.datamanagement.model.PermissionLevelType.*;
import static org.junit.jupiter.api.Assertions.*;

class GroupScopedAuthInfoProviderTest {
    private final GroupScopedAuthInfoProvider scoped = new GroupScopedAuthInfoProvider("city");

    @Test
    void matchesRolelessTokenMembershipIncludingNestedGroupPath() {
        GroupBasedAuthInfoProvider token = tokenProvider("/district/city", List.of());
        for (Boolean publicAccess : new Boolean[]{true, false, null}) {
            for (String owner : new String[]{"city", "district", "other"}) {
                for (PermissionLevelType permission : PermissionLevelType.values()) {
                    RestrictedEntity entity = resource(owner, publicAccess, permission("city", permission));
                    assertEquals(token.getGroupNames(), scoped.getGroupNames());
                    for (PermissionLevelType needed : PermissionLevelType.values()) {
                        assertEquals(token.checkPermissions(entity, needed), scoped.checkPermissions(entity, needed));
                    }
                    assertEquals(token.getPermissions(entity), scoped.getPermissions(entity));
                }
            }
        }
    }

    @Test
    void preservesPublicAccessAndExistingNoPermissionErrors() {
        RestrictedEntity publicEntity = resource("other", true);
        assertTrue(scoped.checkPermissions(publicEntity, VIEWER));
        assertFalse(scoped.checkPermissions(publicEntity, EDITOR));
        assertEquals(List.of(VIEWER), scoped.getPermissions(publicEntity));
        RestrictedEntity privateEntity = resource("other", false);
        assertFalse(scoped.checkPermissions(privateEntity, VIEWER));
        assertThrows(NoSuchElementException.class, () -> scoped.getPermissions(privateEntity));
        RestrictedEntity legacyNullEntity = resource("other", null);
        assertFalse(scoped.checkPermissions(legacyNullEntity, VIEWER));
        assertThrows(NoSuchElementException.class, () -> scoped.getPermissions(legacyNullEntity));
    }

    @Test
    void ownershipStillGrantsFullResourcePermissionsWithoutAdminRoles() {
        RestrictedEntity owned = resource("city", false);
        for (PermissionLevelType level : PermissionLevelType.values()) {
            assertTrue(scoped.checkPermissions(owned, level));
        }
        assertEquals(List.of(CREATOR, EDITOR, VIEWER), scoped.getPermissions(owned));
        assertFalse(scoped.hasGlobalAdminPermissions());
    }

    @Test
    void otherGroupsAndTheirPermissionsAreExcluded() {
        assertEquals(Set.of("city"), scoped.getGroupNames());
        assertFalse(scoped.checkPermissions(resource("other", false, permission("district", EDITOR)), VIEWER));
        assertFalse(scoped.checkPermissions(resource("other", false, permission("city-extra", VIEWER)), VIEWER));
        Set<String> returned = scoped.getGroupNames();
        returned.clear();
        returned.add("other");
        assertEquals(Set.of("city"), scoped.getGroupNames());
    }

    @Test
    void adminTokenRightsCannotAffectTheScopedContext() {
        RestrictedEntity foreign = resource("other", false);
        GroupBasedAuthInfoProvider globalAdmin = tokenProvider("/other", List.of("kommonitor-creator"));
        GroupBasedAuthInfoProvider resourceAdmin = tokenProvider("/city", List.of("other.client-resources-creator"));
        assertTrue(globalAdmin.hasGlobalAdminPermissions());
        assertTrue(globalAdmin.checkPermissions(foreign, CREATOR));
        assertTrue(resourceAdmin.checkPermissions(foreign, CREATOR));
        assertFalse(scoped.hasGlobalAdminPermissions());
        assertFalse(scoped.checkPermissions(foreign, VIEWER));
        assertTrue(scoped.hasRequiredPermissionLevel(VIEWER));
        for (PermissionLevelType level : List.of(CREATOR, EDITOR)) {
            assertFalse(scoped.hasRequiredPermissionLevel(level));
            for (PermissionResourceType type : PermissionResourceType.values()) {
                assertFalse(scoped.hasRequiredPermissionLevel(level, type));
            }
        }
        assertTrue(scoped.getResourceAdminGroups().isEmpty());
        assertFalse(scoped.checkOrganizationalUnitPermissions(unit("city")));
        assertFalse(scoped.checkMandantOperationPermissions(unit("city")));
        assertFalse(scoped.checkOrganizationalUnitCreationPermissions(null));
        assertFalse(scoped.checkOrganizationalUnitCreationPermissions(unit("city")));
        assertTrue(scoped.getOrganizationalUnitCreationPermissions(unit("city")).isEmpty());
        assertNull(scoped.getUserId());
    }

    @Test
    void rejectsMissingGroupAndKeepsExactGroupName() {
        assertThrows(NullPointerException.class, () -> new GroupScopedAuthInfoProvider(null));
        assertThrows(IllegalArgumentException.class, () -> new GroupScopedAuthInfoProvider(""));
        assertThrows(IllegalArgumentException.class, () -> new GroupScopedAuthInfoProvider("  "));
        assertEquals(Set.of("Stadt Köln"), new GroupScopedAuthInfoProvider("Stadt Köln").getGroupNames());
    }

    private static OrganizationalUnitEntity unit(String name) {
        OrganizationalUnitEntity unit = new OrganizationalUnitEntity();
        unit.setName(name);
        return unit;
    }

    private static PermissionEntity permission(String group, PermissionLevelType level) {
        PermissionEntity permission = new PermissionEntity();
        permission.setOrganizationalUnit(unit(group));
        permission.setPermissionLevel(level);
        return permission;
    }

    private static RestrictedEntity resource(String owner, Boolean publicAccess, PermissionEntity... permissions) {
        return new RestrictedEntity() {
            public OrganizationalUnitEntity getOwner() { return unit(owner); }
            public Set<PermissionEntity> getPermissions() { return Set.of(permissions); }
            public Boolean isPublic() { return publicAccess; }
        };
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static GroupBasedAuthInfoProvider tokenProvider(String groupPath, List<String> roles) {
        Jwt jwt = Jwt.withTokenValue("synthetic-unit-test")
                .header("alg", "none")
                .subject("synthetic-user")
                .claim("groups", List.of(groupPath))
                .claim("realm_access", Map.of("roles", roles))
                .build();
        return new GroupBasedAuthInfoProvider(new JwtAuthenticationToken(jwt), (TokenParser) new JwtTokenParser());
    }
}
