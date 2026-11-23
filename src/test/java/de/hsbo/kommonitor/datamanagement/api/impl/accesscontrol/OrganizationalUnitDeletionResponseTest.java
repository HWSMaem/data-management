package de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol;

import de.hsbo.kommonitor.datamanagement.api.impl.database.LastModificationManager;
import de.hsbo.kommonitor.datamanagement.api.impl.exception.ApiException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.sql.SQLException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OrganizationalUnitDeletionResponseTest {
    @ParameterizedTest
    @ValueSource(strings = {"permissions", "owner", "children", "mandant"})
    void foreignKeyBlockerReturnsSafeConflict(String blocker) throws Exception {
        check(new DataIntegrityViolationException("internal table " + blocker,
                        new SQLException("private constraint and identifier", "23503")), 409,
                "The organizational unit cannot be deleted while dependent resources or organizational units exist.");
    }

    @Test void unrelatedIntegrityFailureRemains500() throws Exception {
        check(new DataIntegrityViolationException("other integrity failure", new SQLException("unique", "23505")),
                500, "other integrity failure");
    }

    @Test void unrelatedFailureRemains500() throws Exception {
        check(new IllegalStateException("unexpected"), 500, "unexpected");
    }

    @Test void missingGroupRemains404() throws Exception {
        check(new ApiException(404, "unavailable"), 404, "unavailable");
    }

    @Test void successfulDeletionKeeps200AndModificationUpdate() throws Exception {
        var manager = mock(OrganizationalUnitManager.class);
        var lastModification = mock(LastModificationManager.class);
        when(manager.deleteOrganizationalUnitAndRolesById("group")).thenReturn(true);
        var controller = controller(manager, lastModification);
        MockMvcBuilders.standaloneSetup(controller).build()
                .perform(delete("/management/organizationalUnits/group")).andExpect(status().isOk());
        verify(lastModification).updateLastDatabaseModificationAccessControl();
    }

    private void check(Exception failure, int expectedStatus, String message) throws Exception {
        var manager = mock(OrganizationalUnitManager.class);
        var lastModification = mock(LastModificationManager.class);
        when(manager.deleteOrganizationalUnitAndRolesById("group")).thenThrow(failure);
        var result = MockMvcBuilders.standaloneSetup(controller(manager, lastModification)).build()
                .perform(delete("/management/organizationalUnits/group"))
                .andExpect(status().is(expectedStatus)).andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.message").value(message));
        if (expectedStatus == 409) {
            result.andExpect(jsonPath("$.type").value("CONFLICT"))
                    .andExpect(jsonPath("$.label").value("Organizational unit deletion conflict"));
        }
        verifyNoInteractions(lastModification);
    }

    private OrganizationalUnitController controller(OrganizationalUnitManager manager, LastModificationManager lastModification) {
        var controller = new OrganizationalUnitController(new ObjectMapper(), new MockHttpServletRequest());
        controller.organizationalUnitManager = manager;
        ReflectionTestUtils.setField(controller, "lastModManager", lastModification);
        return controller;
    }
}
