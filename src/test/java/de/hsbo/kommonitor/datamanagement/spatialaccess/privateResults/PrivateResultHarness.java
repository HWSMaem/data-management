package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.OrganizationalUnitManager;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessResolver;
import de.hsbo.kommonitor.datamanagement.api.impl.georesources.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.*;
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
final class PrivateResultHarness implements AutoCloseable {
    private final String externalUrl;
    PrivateResultHarness(){this(null);}
    PrivateResultHarness(String externalUrl){this.externalUrl=externalUrl;}
    final PostgisFixture database = new PostgisFixture();
    final Map<Class<?>, Object> beans = new HashMap<>();
    LocalContainerEntityManagerFactoryBean factory;
    EntityManager em;
    PlatformTransactionManager transactions;
    MockMvc mvc;
    AuthInfoProvider provider;
    final ThreadLocal<AuthInfoProvider> threadProvider=new ThreadLocal<>();
    Object previousAuthHelper;

    @SuppressWarnings({"unchecked", "rawtypes"})
    void start() throws Exception {
        String url=externalUrl;
        if(externalUrl==null) {
          var container=(org.testcontainers.postgresql.PostgreSQLContainer)ReflectionTestUtils.getField(database,"container");
          container.withCreateContainerCmdModifier(cmd->cmd.getHostConfig().withMemory(512L*1024*1024).withNanoCPUs(1_000_000_000L));
          database.start();
          database.migrate(PostgisFixture.ROOT_CHANGELOG);
          try (var connection = database.connection()) {
            SyntheticCircle.install(connection);
            url = connection.getMetaData().getURL();
            try (var s = connection.createStatement()) {
                s.execute("INSERT INTO spatialunithierarchies (id,name,ispublic,mandant_organizationalunitid) VALUES ('b3-hierarchy','Synthetic hierarchy',true,'kreis')");
            }
          }
        }
        var ds = new DriverManagerDataSource(url, "b3_fixture", "synthetic-test-only");
        beans.put(javax.sql.DataSource.class,ds);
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
        var requestBacking = new MockHttpServletRequest();
        requestBacking.addHeader("Accept", "application/json");
        var request=(jakarta.servlet.http.HttpServletRequest)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletRequest.class},(proxy,method,arguments)->{
            var attributes=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            Object actual=attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet?servlet.getRequest():requestBacking;
            try{return method.invoke(actual,arguments);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
        });
        beans.put(jakarta.servlet.http.HttpServletRequest.class, request);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire.class,new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire(request));
        var privateAccess=new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess(ds);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class,privateAccess);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions.class,
                transactional(new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions(ds)));
        var authFactory = org.mockito.Mockito.mock(AuthInfoProviderFactory.class);
        org.mockito.Mockito.when(authFactory.createAuthInfoProvider()).thenAnswer(i -> threadProvider.get()==null?provider:threadProvider.get());
        org.mockito.Mockito.when(authFactory.createAuthInfoProvider(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenAnswer(i -> threadProvider.get()==null?provider:threadProvider.get());
        beans.put(AuthInfoProviderFactory.class, authFactory);
        beans.put(TokenParserFactory.class, new TokenParserFactory());
        // Real product readers, mappers, permission provider and exporter. Unused write-only
        // collaborators are mocks; strict request checks reject infrastructure errors below.
        for (Class<?> c : List.of(IndicatorsManager.class, GeoresourcesManager.class,de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.PermissionManager.class,
                SpatialUnitsManager.class, SpatialUnitHierarchyManager.class, OrganizationalUnitManager.class,
                ExportManager.class, ExportServiceRepository.class)) beans.put(c, c.getConstructor().newInstance());
        for (Object bean : List.copyOf(beans.values())) wire(bean);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class,transactional(privateAccess));
        wire(beans.get(IndicatorsManager.class));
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
        env.withProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri","https://issuer.example.test")
                .withProperty("keycloak.resource","dm")
                .withProperty("DM_PRIVATE_RESULT_PRODUCERS","{\"kommonitor-private-result-pe\":\"synthetic-producer\"}")
                .withProperty("DM_PRIVATE_RESULT_CODE_BINDINGS","{\"kommonitor-private-result-pe\":{\"synthetic-script\":\""+"a".repeat(64)+"\"}}");
        var decoder=org.mockito.Mockito.mock(org.springframework.security.oauth2.jwt.JwtDecoder.class);
        org.mockito.Mockito.when(decoder.decode("actor")).thenReturn(org.springframework.security.oauth2.jwt.Jwt.withTokenValue("actor").header("alg","RS256")
                .issuer("https://issuer.example.test").subject("synthetic-b3-user").audience(List.of("dm")).expiresAt(java.time.Instant.now().plusSeconds(300)).claim("azp","web").build());
        org.mockito.Mockito.when(decoder.decode("producer")).thenReturn(org.springframework.security.oauth2.jwt.Jwt.withTokenValue("producer").header("alg","RS256")
                .issuer("https://issuer.example.test").subject("synthetic-producer").audience(List.of("dm")).expiresAt(java.time.Instant.now().plusSeconds(300))
                .claim("azp","kommonitor-private-result-pe").claim("resource_access",Map.of("dm",Map.of("roles",List.of("private-result-producer")))).build());
        var auth=new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.ProducerAuthentication(decoder,env);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.ProducerAuthentication.class,auth);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWriteCoordinator.class,
                new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWriteCoordinator(
                        (de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess)beans.get(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class),
                        (de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions)beans.get(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions.class),auth,request,env,ds));
        wire(beans.get(IndicatorsManager.class));
        requestBacking.addHeader("Authorization","Bearer actor");requestBacking.addHeader("X-Kommonitor-Producer-Authorization","Bearer producer");
        construct(DatabaseHelperUtil.class);
        previousAuthHelper = ReflectionTestUtils.getField(AuthHelperService.class, "Instance");
        var helperConstructor = AuthHelperService.class.getDeclaredConstructor();
        helperConstructor.setAccessible(true);
        var helper = helperConstructor.newInstance(); wire(helper);
        ReflectionTestUtils.setField(AuthHelperService.class, "Instance", helper);
        var authorization = new org.springframework.security.authorization.method.PreAuthorizeAuthorizationManager();
        authorization.setExpressionHandler(new CustomMethodSecurityExpressionHandler());
        var advice = org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor.preAuthorize(authorization);
        beans.put(IndicatorsManager.class,transactional(beans.get(IndicatorsManager.class)));
        // Ordinary spatial writes now use the real existing durable maintenance and
        // ordered Boundary proxies, rather than mocked write-only collaborators.
        var spatialComponents=new PrivateResultLockOrderTest.Components(this);
        spatialComponents.updater.retryPending();
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessLocks.class,spatialComponents.locks);
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultSpatialMaintenance.class,PrivateResultSpatialMaintenanceTest.maintenance(this));
        wire(beans.get(SpatialUnitsManager.class));
        ReflectionTestUtils.setField(beans.get(SpatialUnitsManager.class),"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of("updater",spatialComponents.updater)).getBeanProvider(de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater.class));
        beans.put(SpatialUnitsManager.class,transactional(beans.get(SpatialUnitsManager.class)));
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
        mvc = MockMvcBuilders.standaloneSetup(controllers.toArray()).setControllerAdvice(
                new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire(request),
                new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultHeaders())
                .setMessageConverters(new org.springframework.http.converter.ByteArrayHttpMessageConverter(),
                        new org.springframework.http.converter.StringHttpMessageConverter(java.nio.charset.StandardCharsets.UTF_8),
                        new org.springframework.http.converter.ResourceHttpMessageConverter(),
                        new org.springframework.http.converter.json.JacksonJsonHttpMessageConverter(
                        tools.jackson.databind.json.JsonMapper.builder().addMixIn(de.hsbo.kommonitor.datamanagement.model.IndicatorPOSTInputTypeIndicatorValues.class,
                                de.hsbo.kommonitor.datamanagement.config.JacksonConfig.IndicatorPOSTInputTypeIndicatorValuesMixin.class).build()))
                .addFilters(exceptionTranslation).build();
        principal("kommune_a");
    }

    Object transactional(Object bean) {
        var factory=new org.springframework.aop.framework.ProxyFactory(bean);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new org.springframework.transaction.interceptor.TransactionInterceptor(transactions,
                new org.springframework.transaction.annotation.AnnotationTransactionAttributeSource()));
        return factory.getProxy();
    }

    void seedPrivateTarget() throws Exception {
        try(var c=database.connection();var s=c.createStatement()) {
            s.executeUpdate("UPDATE \"b3_population_VALUES\" SET \"DATE_2021-01-01\"=90 WHERE \"ID\"='SR2'");
            s.executeUpdate("INSERT INTO permissions(permissionid,organizationalunit,permissionlevel,permissiontype) VALUES ('r7-create-a','kommune_a',0,'resources')");
            s.executeUpdate("INSERT INTO metadataindicators(datasetid,datasetname,displayorder,isheadlineindicator,classificationtype,ispublic,owner_organizationalunitid,lastupdate) VALUES ('N','Private N',20,false,0,false,'kommune_a',now())");
            s.executeUpdate("INSERT INTO metadataindicators_permissions VALUES ('N','r7-create-a'),('N','b3-read-more')");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant VALUES ('11111111-1111-1111-1111-111111111111','b3-circle','kommune_a','A',now(),now())");
            s.executeUpdate("INSERT INTO b3_spatial_access_grant_feature VALUES ('11111111-1111-1111-1111-111111111111','SR1'),('11111111-1111-1111-1111-111111111111','SR2')");
        }
        writerPrincipal();
    }
    void writerPrincipal() {
        var token=new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(
                org.springframework.security.oauth2.jwt.Jwt.withTokenValue("synthetic-writer").header("alg","none").subject("synthetic-b3-user")
                    .claim("groups",List.of("/kommune_a")).claim("realm_access",Map.of("roles",List.of("kommune_a.client-resources-creator"))).build());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(token);
        provider=new GroupBasedAuthInfoProvider(token,(de.hsbo.kommonitor.datamanagement.auth.token.TokenParser)new JwtTokenParser());
        threadProvider.set(provider);
    }
    com.fasterxml.jackson.databind.node.ObjectNode privateBody(String date,long generation,int write) throws Exception {
        var json=new com.fasterxml.jackson.databind.ObjectMapper();
        com.fasterxml.jackson.databind.node.ObjectNode body;
        try(var input=getClass().getResourceAsStream("/specs/data-management/private-result-wire-v1.json")){body=(com.fasterxml.jackson.databind.node.ObjectNode)json.readTree(input).path("cases").get(0).path("body").deepCopy();}
        body.put("applicableSpatialUnit","Synthetic circle");body.put("ownerId","kommune_a");body.putArray("permissions").add("r7-create-a").add("b3-read-more");
        var record=(com.fasterxml.jackson.databind.node.ObjectNode)body.path("indicatorValues").get(0);record.put("spatialReferenceKey","SR1");
        ((com.fasterxml.jackson.databind.node.ObjectNode)record.path("valueMapping").get(0)).put("timestamp",date);
        var wire=(com.fasterxml.jackson.databind.node.ObjectNode)body.path("privateResult");wire.put("actorSubject","synthetic-b3-user");wire.put("targetSpatialUnitId","b3-circle");wire.put("expectedGeneration",generation);
        wire.put("writeId",String.format("00000000-0000-4000-8000-%012d",write));
        var time=(com.fasterxml.jackson.databind.node.ObjectNode)wire.path("targetTimes").get(0);time.put("timestamp",date);
        var source=(com.fasterxml.jackson.databind.node.ObjectNode)time.path("sources").get(0);source.put("resourceId","b3-population");source.put("sourceJoinId","b3-join-population");source.put("spatialUnitId","b3-circle");
        source.putObject("date").put("year",2021).put("month",1).put("day",1);
        var used=source.putArray("usedRecords");
        for(int i=1;i<=2;i++) {var r=used.addObject();r.put("featureId","SR"+i);r.put("recordId",Integer.toString(i));r.put("validStartDate","2020-01-01");r.putNull("validEndDate");r.put("geometryDate","2021-01-01");r.putArray("valueTimes").add("2021-01-01");}
        wire.put("outputDigest",de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire.outputDigest(body,"N","b3-circle"));
        return body;
    }
    org.springframework.test.web.servlet.MvcResult putPrivate(com.fasterxml.jackson.databind.JsonNode body) throws Exception {
        return putPrivate(body,"N");
    }

    org.springframework.test.web.servlet.MvcResult putPrivate(com.fasterxml.jackson.databind.JsonNode body,String indicatorId) throws Exception {
        return new org.springframework.transaction.support.TransactionTemplate(transactions).execute(status->{
            try{return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/management/indicators/"+indicatorId)
                .contentType("application/json").header("Authorization","Bearer actor").header("X-Kommonitor-Producer-Authorization","Bearer producer").content(body.toString())).andReturn();}
            catch(Exception e){throw new IllegalStateException(e);}
        });
    }

    void bindTarget() throws Exception {
        var json=new com.fasterxml.jackson.databind.ObjectMapper();
        var wire=json.createObjectNode();
        wire.put("version",1);wire.put("policy","PRIVATE_SOURCE_BOUND");wire.put("producerId","kommonitor-private-result-pe");
        wire.put("actorSubject","synthetic-b3-user");wire.put("executionId","synthetic-job");wire.put("executionType","PERSONAL");
        wire.put("writeId","00000000-0000-4000-8000-000000000001");
        wire.put("targetSpatialUnitId","K");wire.put("expectedGeneration",0);wire.put("outputDigest","a".repeat(64));
        wire.putArray("codeBindings").addObject().put("resourceId","synthetic-script").put("sha256","a".repeat(64));
        var time=wire.putArray("targetTimes").addObject();time.put("timestamp","2021-01-01");
        var input=time.putArray("sources").addObject();input.put("resourceType","INDICATOR");input.put("resourceId","b3-population");
        input.put("sourceJoinId","b3-join-population");input.put("spatialUnitId","b3-circle");input.put("readMode","DATED");
        input.putObject("date").put("year",2021).put("month",1).put("day",1);
        input.putObject("selector").put("type","FEATURE_COLLECTION").putObject("parameters").put("simplifyGeometries","original");
        input.putNull("privateResultGeneration");input.putNull("privateResultRevision");
        var records=input.putArray("usedRecords");
        for(int i=1;i<=2;i++) {
            var record=records.addObject();record.put("featureId","SR"+i);record.put("recordId",Integer.toString(i));
            record.put("validStartDate","2020-01-01");record.putNull("validEndDate");record.put("geometryDate","2021-01-01");record.putArray("valueTimes").add("2021-01-01");
        }
        var access=(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess)beans.get(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class);
        var tx=(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions)beans.get(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions.class);
        try(var lock=access.writeLock()) {
            var pending=tx.block("T","K",wire,wire,"a".repeat(64),0);
            tx.activate(pending,"T-K");
        }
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
        threadProvider.set(provider);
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
        if(externalUrl==null)database.close();
    }
}
