package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import java.util.List;

/** Synthetic groups/roles, not credentials accepted by an external identity provider. */
public record RightsActor(List<String> groups, List<String> roles) {
    public RightsActor { groups = List.copyOf(groups); roles = List.copyOf(roles); }
    public static RightsActor groups(String... groups) { return new RightsActor(List.of(groups), List.of()); }
    public static RightsActor groupless() { return new RightsActor(List.of(), List.of()); }
    public static RightsActor creator() { return new RightsActor(List.of(), List.of("kommonitor-creator")); }
}
