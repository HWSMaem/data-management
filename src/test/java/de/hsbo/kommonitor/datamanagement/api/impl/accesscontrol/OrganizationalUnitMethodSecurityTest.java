package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.parameters.DefaultSecurityParameterNameDiscoverer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class OrganizationalUnitMethodSecurityTest {
    @Test void bindsTheRequestedOrganizationInTheReadPermissionExpression() throws Exception {
        var endpoint = OrganizationalUnitController.class.getMethod("getOrganizationalUnitById", String.class);
        var names = new DefaultSecurityParameterNameDiscoverer().getParameterNames(endpoint);
        assertArrayEquals(new String[]{"organizationalUnitId"}, names);
    }
}
