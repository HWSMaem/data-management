package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentService;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesController;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.SpatialUnitsMetadataRepository;
import de.hsbo.kommonitor.datamanagement.auth.provider.AuthInfoProviderFactory;
import de.hsbo.kommonitor.datamanagement.spatialaccess.baseline.BaselineRightsProbe;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** Real CRUD on the probe's database. Product readers retain their actual JPA repositories
 * and SpatialAccessFilter/Resolver; only preauthenticated principal construction is synthetic.
 * Separate persistence contexts model committed HTTP requests and avoid stale grant snapshots.
 */
public final class IntegratedRightsHarness implements RightsHarness {
    private BaselineRightsProbe probe;
    private AnnotationConfigApplicationContext context;
    private MockMvc grants;

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Transactions { }

    @Override public void start(BaselineRightsProbe baseline) throws Exception {
        probe = baseline;
        // The fixture mocks non-repository dependencies. Empty georesource exports need the
        // real export resolver as well as the real resolver used by the manager filter.
        var resolver = new SpatialAccessResolver();
        probe.beans().put(SpatialAccessResolver.class, resolver);
        var readers = java.util.Objects.requireNonNull(probe.mvc().getDispatcherServlet().getWebApplicationContext());
        ReflectionTestUtils.setField(readers.getBean(GeoresourcesController.class), "spatialAccessResolver", resolver);
        var emf = probe.entityManagerFactory();
        EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(emf);
        var repositories = new JpaRepositoryFactory(em);
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean("transactionManager", JpaTransactionManager.class, () -> new JpaTransactionManager(emf));
        context.registerBean(jakarta.persistence.EntityManagerFactory.class, () -> emf);
        context.registerBean(SpatialAccessGrantRepository.class, () -> repositories.getRepository(SpatialAccessGrantRepository.class));
        context.registerBean(SpatialUnitsMetadataRepository.class, () -> repositories.getRepository(SpatialUnitsMetadataRepository.class));
        context.registerBean(GeoresourcesMetadataRepository.class, () -> repositories.getRepository(GeoresourcesMetadataRepository.class));
        context.getBeanFactory().registerSingleton("organizations", probe.beans().get(OrganizationalUnitManager.class));
        context.register(SpatialAccessLocks.class, BoundaryAssignmentService.class, SpatialAccessGrantManager.class);
        context.refresh();
        var manager = context.getBean(SpatialAccessGrantManager.class);
        if (!org.springframework.aop.support.AopUtils.isAopProxy(manager))
            throw new IllegalStateException("The real grant manager must have Spring transaction advice");
        var providers = (AuthInfoProviderFactory) probe.beans().get(AuthInfoProviderFactory.class);
        // IdP is outside this isolated test. Bind its group IDs to the actual fixture rows;
        // tenant visibility itself remains the real OrganizationalUnitManager/JPA behavior.
        var idp = (de.hsbo.kommonitor.datamanagement.auth.KeycloakAdminService)
                probe.beans().get(de.hsbo.kommonitor.datamanagement.auth.KeycloakAdminService.class);
        org.mockito.Mockito.when(idp.getGroupByName(org.mockito.ArgumentMatchers.anyString())).thenAnswer(call -> {
            String name = call.getArgument(0);
            try (var c = probe.database().connection(); var s = c.prepareStatement(
                    "SELECT keycloakid FROM organizationalunits WHERE name=?")) {
                s.setString(1, name);
                try (var rows = s.executeQuery()) {
                    if (!rows.next()) throw new IllegalArgumentException("Unknown synthetic IdP group");
                    var group = new org.keycloak.representations.idm.GroupRepresentation();
                    group.setName(name); group.setId(rows.getString(1)); return group;
                }
            }
        });
        grants = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantsController(manager, providers))
                .setControllerAdvice(new SpatialAccessGrantRequestAdvice(), new SpatialAccessGrantErrorAdvice()).build();
        for (Class<?> type : java.util.List.of(SpatialAccessGrantRepository.class, SpatialUnitsMetadataRepository.class)) {
            if (org.mockito.Mockito.mockingDetails(probe.beans().get(type)).isMock())
                throw new IllegalStateException("Product readers require real repositories: " + type);
        }
    }

    @Override public void reset() throws Exception {
        probe.entityManager().clear();
        // Restore all mutations used by this suite. Shared fixture sources remain untouched.
        try (var c = probe.database().connection(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            s.executeUpdate("DELETE FROM b3_spatial_access_grant");
            s.executeUpdate("DELETE FROM b3_georesource_spatial_binding");
            s.executeUpdate("DELETE FROM metadataspatialunits WHERE datasetid='b3-other'");
            s.executeUpdate("UPDATE organizationalunits SET parent=NULL WHERE organizationalunitid='kreis'");
            s.executeUpdate("UPDATE organizationalunits SET mandant=NULL WHERE organizationalunitid='kreis'");
            s.executeUpdate("UPDATE organizationalunits SET parent=NULL WHERE organizationalunitid IN ('kommune_a','kommune_b','weitere')");
            s.executeUpdate("DELETE FROM organizationalunits WHERE organizationalunitid='b3-parent'");
            s.executeUpdate("DELETE FROM b3_geo_a WHERE \"ID\"='sr4-current-only'");
            s.executeUpdate("DELETE FROM b3_geo_a WHERE \"ID\" LIKE 'load-%'");
            s.executeUpdate("DELETE FROM b3_circle_features WHERE \"ID\" LIKE 'load-%'");
            s.executeUpdate("DELETE FROM \"b3_population_VALUES\" WHERE \"ID\" LIKE 'load-%'");
            c.commit();
        }
    }

    @Override public JsonNode read(RightsMatrix.Endpoint endpoint, String path, RightsActor actor) throws Exception {
        return probe.read(endpoint, path, actor);
    }

    @Override public JsonNode grant(String method, String path, JsonNode body, RightsActor actor) throws Exception {
        probe.actor(actor);
        var request = MockMvcRequestBuilders.request(org.springframework.http.HttpMethod.valueOf(method), "/management" + path)
                .accept("application/json");
        if (body != null) request.contentType("application/json").content(body.toString());
        var result = grants.perform(request).andReturn();
        if (result.getHandler() == null) throw new IllegalStateException("Missing real grant controller");
        var response = RightsMatrix.JSON.createObjectNode().put("status", result.getResponse().getStatus());
        byte[] bytes = result.getResponse().getContentAsByteArray();
        response.set("body", bytes.length == 0 ? RightsMatrix.JSON.getNodeFactory().textNode("") : RightsMatrix.JSON.readTree(bytes));
        probe.entityManager().clear();
        return response;
    }

    @Override public void close() { if (context != null) context.close(); }
}
