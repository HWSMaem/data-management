package de.hsbo.kommonitor.datamanagement.spatialaccess.consistency;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire;
import de.hsbo.kommonitor.datamanagement.api.impl.metadata.references.ReferenceManager;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.JwtTokenParser;
import de.hsbo.kommonitor.datamanagement.auth.token.TokenParserFactory;
import de.hsbo.kommonitor.datamanagement.auth.AuthHelperService;
import de.hsbo.kommonitor.datamanagement.auth.CustomMethodSecurityExpressionHandler;
import de.hsbo.kommonitor.datamanagement.export.*;
import de.hsbo.kommonitor.datamanagement.features.management.DatabaseHelperUtil;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Modifier;
import java.util.*;

/** Only database and synthetic principal adapters. No application/IdP configuration is loaded. */
final class ConsistencyHarness implements AutoCloseable {
    final PostgisFixture database = new PostgisFixture();
    final Map<Class<?>, Object> beans = new HashMap<>();
    LocalContainerEntityManagerFactoryBean factory;
    EntityManager em;
    PlatformTransactionManager transactions;
    MockMvc mvc;
    AuthInfoProvider provider;
    Object previousAuthHelper;

    @SuppressWarnings({"unchecked", "rawtypes"})
    void start() throws Exception {
        database.start();
        database.migrate(PostgisFixture.ROOT_CHANGELOG);
        String url;
        try (var connection = database.connection()) {
            SyntheticCircle.install(connection);
            url = connection.getMetaData().getURL();
            try (var s = connection.createStatement()) {
                s.execute("INSERT INTO spatialunithierarchies (id,name,ispublic,mandant_organizationalunitid) VALUES ('b3-hierarchy','Synthetic hierarchy',true,'kreis')");
            }
        }
        var ds = new DriverManagerDataSource(url, "b3_fixture", "synthetic-test-only");
        beans.put(PrivateResultAccess.class, new PrivateResultAccess(ds));
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(ds);
        factory.setPackagesToScan("de.hsbo.kommonitor.datamanagement.api.impl");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        // Match existing physical names without reading application properties.
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none",
                "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"));
        factory.afterPropertiesSet();
        transactions = new JpaTransactionManager(Objects.requireNonNull(factory.getObject()));
        em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
        beans.put(PlatformTransactionManager.class, transactions);
        beans.put(SpatialAccessResolver.class, new SpatialAccessResolver());
        beans.put(ObjectMapper.class, new ObjectMapper());
        var request = new MockHttpServletRequest();
        request.addHeader("Accept", "application/json");
        beans.put(jakarta.servlet.http.HttpServletRequest.class, request);
        beans.put(PrivateResultWire.class, new PrivateResultWire(request));
        var authFactory = org.mockito.Mockito.mock(AuthInfoProviderFactory.class);
        org.mockito.Mockito.when(authFactory.createAuthInfoProvider()).thenAnswer(i -> provider);
        org.mockito.Mockito.when(authFactory.createAuthInfoProvider(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenAnswer(i -> provider);
        beans.put(AuthInfoProviderFactory.class, authFactory);
        beans.put(TokenParserFactory.class, new TokenParserFactory());
        // Real product readers, mappers, permission provider and exporter. Unused write-only
        // collaborators are mocks; strict request checks reject infrastructure errors below.
        for (Class<?> c : List.of(IndicatorsManager.class, GeoresourcesManager.class,
                SpatialUnitsManager.class, SpatialUnitHierarchyManager.class, OrganizationalUnitManager.class,
                ExportManager.class, ExportServiceRepository.class)) beans.put(c, c.getConstructor().newInstance());
        for (Object bean : List.copyOf(beans.values())) wire(bean);
        ReflectionTestUtils.setField(beans.get(ExportServiceRepository.class), "exportServices", Map.of("gpkg", new GeoPackageService()));
        beans.put(IndicatorsMapper.class, construct(IndicatorsMapper.class));
        wire(beans.get(IndicatorsMapper.class));
        wire(beans.get(IndicatorsManager.class));
        construct(ReferenceManager.class);
        var uri = java.net.URI.create(url.substring(5));
        var env = new MockEnvironment().withProperty("database.host", uri.getHost())
                .withProperty("database.port", Integer.toString(uri.getPort()))
                .withProperty("database.name", "b3_fixture").withProperty("spring.datasource.url", url)
                .withProperty("spring.datasource.username", "b3_fixture")
                .withProperty("spring.datasource.password", "synthetic-test-only");
        beans.put(org.springframework.core.env.Environment.class, env);
        construct(DatabaseHelperUtil.class);
        previousAuthHelper = ReflectionTestUtils.getField(AuthHelperService.class, "Instance");
        var helperConstructor = AuthHelperService.class.getDeclaredConstructor();
        helperConstructor.setAccessible(true);
        var helper = helperConstructor.newInstance(); wire(helper);
        ReflectionTestUtils.setField(AuthHelperService.class, "Instance", helper);
        var authorization = new org.springframework.security.authorization.method.PreAuthorizeAuthorizationManager();
        authorization.setExpressionHandler(new CustomMethodSecurityExpressionHandler());
        var advice = org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor.preAuthorize(authorization);
        List<Object> controllers = new ArrayList<>();
        for (Class<?> c : List.of(IndicatorsController.class, IndicatorsPublicController.class,
                GeoresourcesController.class, GeorecourcesPublicController.class,
                SpatialUnitsController.class, SpatialUnitsPublicController.class)) {
            Object controller = construct(c);
            wire(controller);
            var proxy = new org.springframework.aop.framework.ProxyFactory(controller);
            proxy.setProxyTargetClass(true);
            proxy.addAdvisor(advice);
            controllers.add(proxy.getProxy());
        }
        var exceptionTranslation = new org.springframework.security.web.access.ExceptionTranslationFilter(
                new org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint());
        exceptionTranslation.setAccessDeniedHandler(new org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler());
        mvc = MockMvcBuilders.standaloneSetup(controllers.toArray()).addFilters(exceptionTranslation).build();
        principal("kommune_a");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    <T> T dependency(Class<T> type) throws Exception {
        if (!beans.containsKey(type)) {
            Object bean = Repository.class.isAssignableFrom(type)
                    ? new JpaRepositoryFactory(em).getRepository(type)
                    : org.mockito.Mockito.mock(type);
            beans.put(type, bean);
        }
        return (T) beans.get(type);
    }

    Object construct(Class<?> type) throws Exception {
        var constructor = type.getConstructors()[0];
        Object[] arguments = new Object[constructor.getParameterCount()];
        for (int i = 0; i < arguments.length; i++) arguments[i] = dependency(constructor.getParameterTypes()[i]);
        return constructor.newInstance(arguments);
    }

    void wire(Object bean) throws Exception {
        for (var field : bean.getClass().getDeclaredFields()) {
            if (field.isAnnotationPresent(Autowired.class) && !Modifier.isStatic(field.getModifiers()))
                ReflectionTestUtils.setField(bean, field.getName(), dependency(field.getType()));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    void principal(String... groups) {
        var token = SyntheticCircle.token(groups);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(token);
        provider = new GroupBasedAuthInfoProvider(token, (de.hsbo.kommonitor.datamanagement.auth.token.TokenParser) new JwtTokenParser());
    }

    void flags(String flag) throws Exception {
        em.clear();
        try (var c = database.connection(); var s = c.createStatement()) {
            for (String table : List.of("metadataindicators", "indicatorspatialunits", "metadataspatialunits", "metadatageoresources"))
                s.executeUpdate("UPDATE " + table + " SET ispublic=" + switch (flag) {
                    case "true" -> "true"; case "false" -> "false"; case "null" -> "null";
                    default -> throw new IllegalArgumentException(flag);
                });
        }
    }

    @Override public void close() {
        ReflectionTestUtils.setField(AuthHelperService.class, "Instance", previousAuthHelper);
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        if (em != null) em.close();
        if (factory != null) factory.destroy();
        database.close();
    }
}
