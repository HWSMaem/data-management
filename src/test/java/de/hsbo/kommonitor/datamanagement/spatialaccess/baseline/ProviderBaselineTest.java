package de.hsbo.kommonitor.datamanagement.spatialaccess.baseline;

import de.hsbo.kommonitor.datamanagement.api.impl.RestrictedEntity;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitJoinEntity;
import de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.*;
import de.hsbo.kommonitor.datamanagement.model.PermissionLevelType;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.SyntheticCircle;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Separates the provider's VIEWER decision from the getPermissions projection. */
class ProviderBaselineTest {
    @TestFactory Stream<DynamicTest> fourRightsObjectsAndThreePublicStates() {
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<? extends RestrictedEntity> type : List.of(MetadataIndicatorsEntity.class,
                IndicatorSpatialUnitJoinEntity.class, MetadataSpatialUnitsEntity.class, MetadataGeoresourcesEntity.class)) {
            for (String flag : List.of("true", "false", "null")) {
                for (String actor : List.of("reader", "unrelated", "groupless", "owner", "multiple")) {
                    tests.add(DynamicTest.dynamicTest(type.getSimpleName() + "/" + flag + "/" + actor, () -> {
                        var entity = type.getConstructor().newInstance();
                        var owner = new OrganizationalUnitEntity(); owner.setName("kreis");
                        var reader = new OrganizationalUnitEntity(); reader.setName("kommune_a");
                        var permission = new PermissionEntity();
                        permission.setOrganizationalUnit(reader); permission.setPermissionLevel(PermissionLevelType.VIEWER);
                        ReflectionTestUtils.setField(entity, "permissions", new HashSet<>(Set.of(permission)));
                        ReflectionTestUtils.setField(entity, "owner", owner);
                        ReflectionTestUtils.setField(entity, "isPublic", flag.equals("null") ? null : Boolean.valueOf(flag));
                        var provider = provider(switch (actor) {
                            case "reader" -> new String[]{"kommune_a"};
                            case "multiple" -> new String[]{"kommune_b", "kommune_a"};
                            case "owner" -> new String[]{"kreis"};
                            case "unrelated" -> new String[]{"untergruppe"};
                            default -> new String[]{};
                        });
                        boolean member = List.of("reader", "multiple", "owner").contains(actor);
                        assertEquals(flag.equals("true") || member, provider.checkPermissions(entity, PermissionLevelType.VIEWER));
                        if (actor.equals("groupless")) assertEquals(List.of(), provider.getPermissions(entity));
                        else if (actor.equals("owner")) assertEquals(List.of(PermissionLevelType.CREATOR, PermissionLevelType.EDITOR, PermissionLevelType.VIEWER), provider.getPermissions(entity));
                        else if (member || flag.equals("true")) assertEquals(List.of(PermissionLevelType.VIEWER), provider.getPermissions(entity));
                        else if (flag.equals("false")) assertThrows(NoSuchElementException.class, () -> provider.getPermissions(entity));
                        else {
                            // Record the old technical defect, but do not require an NPE forever.
                            try { assertTrue(provider.getPermissions(entity).isEmpty()); }
                            catch (NoSuchElementException | NullPointerException observedBaselineFailure) { }
                        }
                    }));
                }
            }
        }
        return tests.stream();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static GroupBasedAuthInfoProvider provider(String... groups) {
        return new GroupBasedAuthInfoProvider(SyntheticCircle.token(groups), (TokenParser) new JwtTokenParser());
    }
}
