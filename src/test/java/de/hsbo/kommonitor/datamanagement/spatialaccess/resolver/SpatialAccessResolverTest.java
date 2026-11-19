package de.hsbo.kommonitor.datamanagement.spatialaccess.resolver;

import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.PermissionEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.Grant;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.ReadAccess;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.Resolution;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver.ResultType;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataGeoresourcesEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataIndicatorsEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.MetadataSpatialUnitsEntity;
import de.hsbo.kommonitor.datamanagement.auth.Group;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParser;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.security.Principal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SpatialAccessResolverTest {
    private static final String LEVEL = "level";
    private static final OrganizationalUnitEntity A = group("a-id", "a");
    private static final OrganizationalUnitEntity B = group("b-id", "b");
    private static final OrganizationalUnitEntity OTHER = group("other-id", "other");
    private final SpatialAccessResolver resolver = new SpatialAccessResolver();

    enum RightsKind { INDICATOR_METADATA, JOIN, SPATIAL_UNIT, GEORESOURCE }

    static Stream<Arguments> publicityMatrix() {
        return Arrays.stream(RightsKind.values()).flatMap(kind ->
                Stream.of(Boolean.TRUE, Boolean.FALSE, null).map(value -> Arguments.of(kind, value)));
    }

    @ParameterizedTest
    @MethodSource("publicityMatrix")
    void noGrantsPreserveProviderReadAccessForEveryRightsObject(RightsKind kind, Boolean publicity) {
        RestrictedEntity rights = rights(kind, publicity);
        AuthInfoProvider auth = auth(Set.of(), Set.of());
        ReadAccess access = ReadAccess.fromProvider(rights, auth);
        assertEquals(Boolean.TRUE.equals(publicity), access.readable());
        assertResult(resolve(kind, rights, auth, access, List.of()),
                access.readable() ? ResultType.UNBESCHRAENKT : ResultType.KEIN_LESERECHT,
                Set.of(), Set.of());

        // A normal group read remains unrestricted without grants, also at null.
        when(rights.getPermissions()).thenReturn(new HashSet<>(Set.of(permission(A, PermissionLevelType.VIEWER))));
        AuthInfoProvider member = auth(Set.of("a"), Set.of());
        assertResult(resolve(kind, rights, member, ReadAccess.fromProvider(rights, member), List.of()),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @ParameterizedTest
    @MethodSource("publicityMatrix")
    void activeGrantsPreserveProviderPublicExceptionsForEveryRightsObject(RightsKind kind, Boolean publicity) {
        RestrictedEntity rights = rights(kind, publicity, permission(A, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a"), Set.of());
        Resolution actual = resolve(kind, rights, member, ReadAccess.fromProvider(rights, member),
                List.of(grant("g-a", LEVEL, A, Set.of("SR1"), "geo")));
        if (Boolean.TRUE.equals(publicity)) {
            assertResult(actual, ResultType.UNBESCHRAENKT, Set.of(), Set.of());
        } else {
            assertResult(actual, ResultType.TEILMENGE, Set.of("SR1"), Set.of("g-a"));
        }

        AuthInfoProvider outsider = auth(Set.of(), Set.of());
        assertResult(resolve(kind, rights, outsider, ReadAccess.fromProvider(rights, outsider),
                        List.of(grant("g-a", LEVEL, A, Set.of("SR1"), "geo"))),
                Boolean.TRUE.equals(publicity) ? ResultType.UNBESCHRAENKT : ResultType.KEIN_LESERECHT,
                Set.of(), Set.of());
    }

    @Test
    void publicNullExceptionIsSuppliedByItsExistingReadPath() {
        // Existing IndicatorsManager public metadata and join fetches and
        // GeoresourcesManager public schema reject Boolean.FALSE only.
        for (RightsKind kind : List.of(RightsKind.INDICATOR_METADATA, RightsKind.JOIN, RightsKind.GEORESOURCE)) {
            for (Boolean publicity : Arrays.asList(true, false, null)) {
                RestrictedEntity rights = rights(kind, publicity);
                boolean legacyPublic = !Boolean.FALSE.equals(publicity);
                ReadAccess publicPath = new ReadAccess(legacyPublic, legacyPublic);
                for (List<Grant> grants : List.of(List.<Grant>of(),
                        List.of(grant("g", LEVEL, A, Set.of("SR1"), "geo")))) {
                    assertResult(resolve(kind, rights, null, publicPath, grants),
                            legacyPublic ? ResultType.UNBESCHRAENKT : ResultType.KEIN_LESERECHT,
                            Set.of(), Set.of());
                }
            }
        }
    }

    @Test
    void sameNullValueCanBeReadableWithoutBeingAPublicException() {
        RestrictedEntity rights = rights(RightsKind.SPATIAL_UNIT, null);
        List<Grant> grants = List.of(grant("g", LEVEL, A, Set.of("SR1")));
        assertResult(resolver.resolve(LEVEL, rights, null, new ReadAccess(true, false), grants),
                ResultType.TEILMENGE, Set.of(), Set.of());
        assertResult(resolver.resolve(LEVEL, rights, null, new ReadAccess(true, true), grants),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @Test
    void joinsUnionAllGrantsOfAllReadingGroupsAndIgnoreOtherGroupsAndLevels() {
        RestrictedEntity rights = rights(RightsKind.JOIN, false,
                permission(A, PermissionLevelType.VIEWER), permission(B, PermissionLevelType.EDITOR));
        AuthInfoProvider member = auth(Set.of("a", "b", "other"), Set.of());
        List<Grant> grants = List.of(grant("a-1", LEVEL, A, Set.of("SR1")),
                grant("a-2", LEVEL, A, Set.of("SR2")),
                grant("b-1", LEVEL, B, Set.of("SR2", "SR3")),
                grant("other", LEVEL, OTHER, Set.of("SECRET")),
                grant("other-level", "elsewhere", A, Set.of("WRONG")));
        assertResult(resolve(RightsKind.JOIN, rights, member, ReadAccess.fromProvider(rights, member), grants),
                ResultType.TEILMENGE, Set.of("SR1", "SR2", "SR3"), Set.of("a-1", "a-2", "b-1"));
    }

    @Test
    void additionalReadingGroupWithoutRelevantGrantMakesResultUnrestricted() {
        RestrictedEntity rights = rights(RightsKind.SPATIAL_UNIT, false,
                permission(A, PermissionLevelType.VIEWER), permission(B, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a", "b"), Set.of());
        assertResult(resolve(RightsKind.SPATIAL_UNIT, rights, member, ReadAccess.fromProvider(rights, member),
                        List.of(grant("a", LEVEL, A, Set.of("SR1")),
                                grant("b-elsewhere", "elsewhere", B, Set.of("SR2")))),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @Test
    void unreadableObjectCannotBeOpenedByAGrantOrBypassedReadDecision() {
        RestrictedEntity rights = rights(RightsKind.SPATIAL_UNIT, false);
        AuthInfoProvider creator = auth(Set.of("a"), Set.of("kommonitor-creator"));
        assertResult(resolve(RightsKind.SPATIAL_UNIT, rights, creator, new ReadAccess(false, true),
                        List.of(grant("a", LEVEL, A, Set.of("SR1")))),
                ResultType.KEIN_LESERECHT, Set.of(), Set.of());
    }

    @Test
    void emptyGrantIsARestrictionAndNotAnAbsentGrant() {
        RestrictedEntity rights = rights(RightsKind.JOIN, false, permission(A, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a"), Set.of());
        assertResult(resolve(RightsKind.JOIN, rights, member, ReadAccess.fromProvider(rights, member),
                        List.of(grant("empty", LEVEL, A, Set.of()))),
                ResultType.TEILMENGE, Set.of(), Set.of("empty"));
    }

    @Test
    void joinPermissionsAndPublicityAreIndependentOfIndicatorMetadataAndSpatialUnit() {
        MetadataIndicatorsEntity metadata = (MetadataIndicatorsEntity) rights(RightsKind.INDICATOR_METADATA,
                true, permission(B, PermissionLevelType.VIEWER));
        MetadataSpatialUnitsEntity level = (MetadataSpatialUnitsEntity) rights(RightsKind.SPATIAL_UNIT, true);
        IndicatorSpatialUnitJoinEntity join = (IndicatorSpatialUnitJoinEntity) rights(RightsKind.JOIN,
                false, permission(A, PermissionLevelType.VIEWER));
        when(join.getMetadataIndicatorsEntity()).thenReturn(metadata);
        when(join.getMetadataSpatialUnitsEntity()).thenReturn(level);
        AuthInfoProvider member = auth(Set.of("a", "b"), Set.of());
        List<Grant> grants = List.of(grant("a", LEVEL, A, Set.of("SR1")));
        assertTrue(ReadAccess.fromProvider(metadata, member).publicForReadPath());
        assertResult(resolver.resolveIndicatorFeatures(join, member, ReadAccess.fromProvider(join, member), grants),
                ResultType.TEILMENGE, Set.of("SR1"), Set.of("a"));

        // The converse also holds: private metadata never closes a public join.
        when(metadata.isPublic()).thenReturn(false);
        when(join.isPublic()).thenReturn(true);
        assertResult(resolver.resolveIndicatorFeatures(join, member, ReadAccess.fromProvider(join, member), grants),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());

        when(join.isPublic()).thenReturn(false);
        AuthInfoProvider metadataOnly = auth(Set.of("b"), Set.of());
        assertTrue(ReadAccess.fromProvider(metadata, metadataOnly).readable());
        assertResult(resolver.resolveIndicatorFeatures(join, metadataOnly,
                        ReadAccess.fromProvider(join, metadataOnly), grants),
                ResultType.KEIN_LESERECHT, Set.of(), Set.of());
    }

    @ParameterizedTest
    @EnumSource(RightsKind.class)
    void globalCreatorOwnerAndResourceAdministrationAreUnrestricted(RightsKind kind) {
        RestrictedEntity rights = rights(kind, false, permission(A, PermissionLevelType.VIEWER));
        OrganizationalUnitEntity parent = group("parent-id", "parent");
        OrganizationalUnitEntity owner = group("owner-id", "owner");
        owner.setParent(parent);
        when(rights.getOwner()).thenReturn(owner);
        for (AuthInfoProvider admin : List.of(
                auth(Set.of(), Set.of("kommonitor-creator")),
                auth(Set.of("owner"), Set.of()),
                auth(Set.of("a"), Set.of("owner.unit-resources-creator")),
                auth(Set.of("a"), Set.of("owner.client-resources-creator")),
                auth(Set.of("a"), Set.of("parent.client-resources-creator")))) {
            assertResult(resolve(kind, rights, admin, ReadAccess.fromProvider(rights, admin),
                            List.of(grant("a", LEVEL, A, Set.of("SR1"), "geo"))),
                    ResultType.UNBESCHRAENKT, Set.of(), Set.of());
        }
        // Unit administration at a parent is not client administration.
        AuthInfoProvider parentUnitAdmin = auth(Set.of("a"), Set.of("parent.unit-resources-creator"));
        assertResult(resolve(kind, rights, parentUnitAdmin, ReadAccess.fromProvider(rights, parentUnitAdmin),
                        List.of(grant("a", LEVEL, A, Set.of("SR1"), "geo"))),
                ResultType.TEILMENGE, Set.of("SR1"), Set.of("a"));
    }

    @Test
    void groupNameMatchingDoesNotIntroduceParentMembershipInheritance() {
        OrganizationalUnitEntity child = group("child-id", "child");
        child.setParent(A);
        RestrictedEntity rights = rights(RightsKind.SPATIAL_UNIT, false,
                permission(A, PermissionLevelType.VIEWER), permission(child, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("child"), Set.of());
        assertResult(resolve(RightsKind.SPATIAL_UNIT, rights, member, ReadAccess.fromProvider(rights, member),
                        List.of(grant("parent", LEVEL, A, Set.of("SR1")))),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @Test
    void georesourceUsesOnlyExplicitLinksToItsOwnIdAndDerivesTheLevel() {
        MetadataGeoresourcesEntity geo = (MetadataGeoresourcesEntity) rights(RightsKind.GEORESOURCE,
                false, permission(A, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a"), Set.of());
        List<Grant> grants = List.of(grant("geo-a", "derived-level", A, Set.of("SR1"), "geo"),
                grant("geo-b", "derived-level", A, Set.of("SR2"), "geo"),
                grant("different-resource", LEVEL, A, Set.of("SECRET"), "other-geo"),
                grant("unlinked", LEVEL, A, Set.of("WRONG")));
        assertResult(resolver.resolveGeoresource(geo, member, ReadAccess.fromProvider(geo, member), grants),
                ResultType.TEILMENGE, Set.of("SR1", "SR2"), Set.of("geo-a", "geo-b"));
        when(geo.getDatasetId()).thenReturn("unlinked-geo");
        assertResult(resolver.resolveGeoresource(geo, member, ReadAccess.fromProvider(geo, member), grants),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @Test
    void grantForAnotherGeoresourceDoesNotRestrictAnAdditionalReadingGroup() {
        MetadataGeoresourcesEntity geo = (MetadataGeoresourcesEntity) rights(RightsKind.GEORESOURCE,
                false, permission(A, PermissionLevelType.VIEWER), permission(B, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a", "b"), Set.of());
        assertResult(resolver.resolveGeoresource(geo, member, ReadAccess.fromProvider(geo, member),
                        List.of(grant("a", LEVEL, A, Set.of("SR1"), "geo"),
                                grant("b", LEVEL, B, Set.of("SR2"), "other-geo"))),
                ResultType.UNBESCHRAENKT, Set.of(), Set.of());
    }

    @Test
    void conflictingGeoresourceLevelsAreRejectedWithoutCombiningFeatureIds() {
        MetadataGeoresourcesEntity geo = (MetadataGeoresourcesEntity) rights(RightsKind.GEORESOURCE, false);
        assertThrows(IllegalArgumentException.class, () -> resolver.resolveGeoresource(geo, null,
                new ReadAccess(true, false), List.of(grant("a", LEVEL, A, Set.of("SR1"), "geo"),
                        grant("b", "other-level", B, Set.of("SR2"), "geo"))));
    }

    @Test
    void snapshotsCannotBeMutatedIntoAdditionalRights() {
        Set<String> ids = new HashSet<>(Set.of("SR1"));
        Grant grant = grant("a", LEVEL, A, ids);
        ids.add("SECRET");
        RestrictedEntity rights = rights(RightsKind.SPATIAL_UNIT, false, permission(A, PermissionLevelType.VIEWER));
        AuthInfoProvider member = auth(Set.of("a"), Set.of());
        Resolution result = resolve(RightsKind.SPATIAL_UNIT, rights, member,
                ReadAccess.fromProvider(rights, member), List.of(grant));
        assertEquals(Set.of("SR1"), result.featureIds());
        assertThrows(UnsupportedOperationException.class, () -> result.featureIds().add("SECRET"));
        assertThrows(UnsupportedOperationException.class, () -> result.contributingGrantIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> grant.georesourceIds().add("SECRET"));
    }

    private Resolution resolve(RightsKind kind, RestrictedEntity rights, AuthInfoProvider auth,
            ReadAccess access, List<Grant> grants) {
        return switch (kind) {
            case JOIN -> resolver.resolveIndicatorFeatures((IndicatorSpatialUnitJoinEntity) rights, auth, access, grants);
            case SPATIAL_UNIT -> resolver.resolveSpatialUnits((MetadataSpatialUnitsEntity) rights, auth, access, grants);
            case GEORESOURCE -> resolver.resolveGeoresource((MetadataGeoresourcesEntity) rights, auth, access, grants);
            // Metadata is checked separately by its existing read path. This generic
            // rights-object probe verifies that the resolver never normalizes null.
            case INDICATOR_METADATA -> resolver.resolve(LEVEL, rights, auth, access, grants);
        };
    }

    private static RestrictedEntity rights(RightsKind kind, Boolean publicity, PermissionEntity... permissions) {
        RestrictedEntity rights = switch (kind) {
            case INDICATOR_METADATA -> mock(MetadataIndicatorsEntity.class);
            case JOIN -> {
                IndicatorSpatialUnitJoinEntity join = mock(IndicatorSpatialUnitJoinEntity.class);
                when(join.getSpatialUnitId()).thenReturn(LEVEL);
                yield join;
            }
            case SPATIAL_UNIT -> {
                MetadataSpatialUnitsEntity level = mock(MetadataSpatialUnitsEntity.class);
                when(level.getDatasetId()).thenReturn(LEVEL);
                yield level;
            }
            case GEORESOURCE -> {
                MetadataGeoresourcesEntity geo = mock(MetadataGeoresourcesEntity.class);
                when(geo.getDatasetId()).thenReturn("geo");
                yield geo;
            }
        };
        when(rights.isPublic()).thenReturn(publicity);
        when(rights.getPermissions()).thenReturn(new HashSet<>(List.of(permissions)));
        return rights;
    }

    private static OrganizationalUnitEntity group(String id, String name) {
        OrganizationalUnitEntity group = new OrganizationalUnitEntity();
        group.setOrganizationalUnitId(id);
        group.setName(name);
        return group;
    }

    private static PermissionEntity permission(OrganizationalUnitEntity group, PermissionLevelType level) {
        PermissionEntity permission = new PermissionEntity();
        permission.setOrganizationalUnit(group);
        permission.setPermissionLevel(level);
        return permission;
    }

    private static Grant grant(String id, String level, OrganizationalUnitEntity group,
            Set<String> features, String... georesources) {
        return new Grant(id, level, group.getOrganizationalUnitId(), features, Set.of(georesources));
    }

    private static void assertResult(Resolution actual, ResultType type, Set<String> ids, Set<String> grants) {
        assertEquals(type, actual.resultType());
        assertEquals(ids, actual.featureIds());
        assertEquals(grants, actual.contributingGrantIds());
    }

    private static AuthInfoProvider auth(Set<String> groups, Set<String> roles) {
        return new GroupBasedAuthInfoProvider(() -> "synthetic", new SyntheticTokenParser(groups, roles));
    }

    private static class SyntheticTokenParser extends TokenParser<Principal> {
        private final Set<String> groups;
        private final Set<String> roles;

        SyntheticTokenParser(Set<String> groups, Set<String> roles) {
            this.groups = groups;
            this.roles = roles;
        }

        @Override public Set<String> getOwnedRoles(Principal principal) { return roles; }
        @Override public boolean hasRealmAdminRole(Principal principal, String role) { return roles.contains(role); }
        @Override public Set<String> getGroupsClaim(Principal principal) { return groups; }
        @Override public Set<Group> getGroupMemberships(Principal principal) {
            return groups.stream().map(Group::new).collect(Collectors.toSet());
        }
        @Override public String getUserId(Principal principal) { return "synthetic"; }
    }
}
