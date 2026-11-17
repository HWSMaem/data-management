package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol;

import de.hsbo.kommonitor.datamanagement.api.impl.exception.KeycloakException;
import de.hsbo.kommonitor.datamanagement.api.impl.exception.ResourceNotFoundException;
import de.hsbo.kommonitor.datamanagement.auth.KeycloakAdminService;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProvider;
import de.hsbo.kommonitor.datamanagement.model.OrganizationalUnitOverviewType;
import jakarta.ws.rs.ProcessingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.idm.GroupRepresentation;
import org.springframework.dao.IncorrectResultSizeDataAccessException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrganizationalUnitManagerTest {
    private final OrganizationalUnitManager manager = new OrganizationalUnitManager();
    private final OrganizationalUnitRepository repository = mock(OrganizationalUnitRepository.class);
    private final KeycloakAdminService keycloak = mock(KeycloakAdminService.class);
    private final AuthInfoProvider provider = mock(AuthInfoProvider.class);
    private OrganizationalUnitEntity tenant;
    private OrganizationalUnitEntity child;

    @BeforeEach
    void setUp() throws Exception {
        manager.organizationalUnitRepository = repository;
        manager.keycloakAdminService = keycloak;
        tenant = unit("tenant");
        tenant.setIsMandant(true);
        tenant.setMandant(tenant);
        child = unit("child");
        child.setMandant(tenant);
        child.setParent(tenant);
        tenant.setChildren(List.of(child));
        membership("mapped", child);
        membership("unmapped", null);
        when(provider.getGroupNames()).thenReturn(new LinkedHashSet<>(List.of("unmapped", "mapped")));
        when(repository.findByKeycloakIdAndMandantOrganizationalUnitId(child.getKeycloakId(), "tenant"))
                .thenReturn(child);
    }

    @Test
    void mixedMembershipListsOnlyMappedTenantAndKeepsRolesEmpty() {
        List<OrganizationalUnitOverviewType> result = manager.getOrganizationalUnits(provider);
        assertEquals(List.of("tenant", "child"), result.stream()
                .map(OrganizationalUnitOverviewType::getOrganizationalUnitId).toList());
        assertTrue(result.stream().allMatch(unit -> unit.getUserAdminRoles().isEmpty()));
        verify(repository, never()).findAll();
    }

    @Test
    void mixedMembershipCanReadMappedTenantUnit() throws Exception {
        assertEquals("child", manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider)
                .getOrganizationalUnitId());
    }

    @Test
    void unmappedOnlyHasNoVisibilityAndCannotReadAnyTenant() {
        when(provider.getGroupNames()).thenReturn(java.util.Set.of("unmapped"));
        assertTrue(manager.getOrganizationalUnits(provider).isEmpty());
        assertThrows(ResourceNotFoundException.class,
                () -> manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider));
        verify(repository, never()).findByKeycloakIdAndMandantOrganizationalUnitId(any(), any());
        verify(provider, never()).getOrganizationalUnitCreationPermissions(any());
        verify(repository, never()).findAll();
    }

    @Test
    void mixedMembershipCannotReadForeignTenant() {
        UUID foreignId = UUID.randomUUID();
        assertThrows(ResourceNotFoundException.class,
                () -> manager.getOrganizationalUnitById(foreignId.toString(), provider));
        verify(repository).findByKeycloakIdAndMandantOrganizationalUnitId(foreignId, "tenant");
        verify(repository, never()).findByOrganizationalUnitId(any());
    }

    @Test
    void validMembershipAndDuplicateTenantMappingsPreserveVisibility() throws Exception {
        membership("same-tenant", tenant);
        when(provider.getGroupNames()).thenReturn(java.util.Set.of("mapped", "same-tenant"));
        assertEquals(2, manager.getOrganizationalUnits(provider).size());
        assertEquals("child", manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider)
                .getOrganizationalUnitId());
    }

    @Test
    void globalAdminUsesExistingUnrestrictedRepositoryPath() throws Exception {
        when(provider.hasGlobalAdminPermissions()).thenReturn(true);
        when(repository.findAll()).thenReturn(List.of(tenant, child));
        when(repository.findByOrganizationalUnitId("child")).thenReturn(child);
        assertEquals(2, manager.getOrganizationalUnits(provider).size());
        assertEquals("child", manager.getOrganizationalUnitById("child", provider).getOrganizationalUnitId());
        verifyNoInteractions(keycloak);
    }

    @Test
    void missingKeycloakGroupRemainsAnError() throws Exception {
        when(provider.getGroupNames()).thenReturn(java.util.Set.of("missing"));
        when(keycloak.getGroupByName("missing")).thenThrow(new KeycloakException("missing"));
        assertThrows(RuntimeException.class, () -> manager.getOrganizationalUnits(provider));
        assertThrows(RuntimeException.class, () -> manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider));
    }

    @Test
    void keycloakTransportErrorsAreNotSwallowed() throws Exception {
        when(provider.getGroupNames()).thenReturn(java.util.Set.of("mapped"));
        ProcessingException failure = new ProcessingException("synthetic transport failure");
        when(keycloak.getGroupByName("mapped")).thenThrow(failure);
        assertSame(failure, assertThrows(ProcessingException.class, () -> manager.getOrganizationalUnits(provider)));
        assertSame(failure, assertThrows(ProcessingException.class,
                () -> manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider)));
    }

    @Test
    void ambiguousDatabaseMappingRemainsAnError() {
        when(provider.getGroupNames()).thenReturn(java.util.Set.of("mapped"));
        when(repository.findByKeycloakId(child.getKeycloakId()))
                .thenThrow(new IncorrectResultSizeDataAccessException(1, 2));
        assertThrows(IncorrectResultSizeDataAccessException.class, () -> manager.getOrganizationalUnits(provider));
        assertThrows(IncorrectResultSizeDataAccessException.class,
                () -> manager.getOrganizationalUnitById(child.getKeycloakId().toString(), provider));
    }

    private void membership(String name, OrganizationalUnitEntity unit) throws Exception {
        UUID keycloakId = unit == null ? UUID.randomUUID() : unit.getKeycloakId();
        GroupRepresentation group = new GroupRepresentation();
        group.setId(keycloakId.toString());
        when(keycloak.getGroupByName(name)).thenReturn(group);
        when(repository.findByKeycloakId(keycloakId)).thenReturn(unit);
    }

    private OrganizationalUnitEntity unit(String id) {
        OrganizationalUnitEntity unit = new OrganizationalUnitEntity();
        unit.setOrganizationalUnitId(id);
        unit.setName(id);
        unit.setKeycloakId(UUID.randomUUID());
        unit.setPermissions(List.of());
        unit.setChildren(List.of());
        return unit;
    }
}
