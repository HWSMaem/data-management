package de.hsbo.kommonitor.datamanagement.auth.provider.scoped;

import de.hsbo.kommonitor.datamanagement.auth.Group;
import de.hsbo.kommonitor.datamanagement.auth.provider.GroupBasedAuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParser;

import java.security.Principal;
import java.util.Objects;
import java.util.Set;

/**
 * Preview context for an ordinary member of exactly one group, without roles.
 * Uses the existing permission rules, including ownership and public access.
 * No requesting principal or token is accepted, so caller roles cannot leak in.
 */
public final class GroupScopedAuthInfoProvider extends GroupBasedAuthInfoProvider {

    /**
     * @param groupName exact organizational unit name, as used by token membership
     */
    public GroupScopedAuthInfoProvider(String groupName) {
        super(() -> "group-preview", new ScopedTokenParser(groupName));
    }

    private static final class ScopedTokenParser extends TokenParser<Principal> {
        private final String groupName;

        private ScopedTokenParser(String groupName) {
            this.groupName = Objects.requireNonNull(groupName, "groupName");
            if (groupName.isBlank()) {
                throw new IllegalArgumentException("groupName must not be blank");
            }
        }

        @Override
        public Set<String> getOwnedRoles(Principal principal) {
            return Set.of();
        }

        @Override
        public boolean hasRealmAdminRole(Principal principal, String adminRole) {
            return false;
        }

        @Override
        public Set<String> getGroupsClaim(Principal principal) {
            return Set.of("/" + groupName);
        }

        @Override
        public Set<Group> getGroupMemberships(Principal principal) {
            return Set.of(new Group(groupName));
        }

        @Override
        public String getUserId(Principal principal) {
            // A synthetic group context does not identify an actual user.
            return null;
        }
    }
}
