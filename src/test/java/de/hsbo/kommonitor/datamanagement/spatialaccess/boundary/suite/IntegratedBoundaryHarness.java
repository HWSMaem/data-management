package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.*;
import de.hsbo.kommonitor.datamanagement.api.impl.spatialunits.*;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager;
import de.hsbo.kommonitor.datamanagement.auth.*;
import de.hsbo.kommonitor.datamanagement.auth.provider.*;
import de.hsbo.kommonitor.datamanagement.auth.token.*;
import de.hsbo.kommonitor.datamanagement.config.BoundaryAssignmentStartupSync;
import de.hsbo.kommonitor.datamanagement.features.management.*;
import de.hsbo.kommonitor.datamanagement.export.*;
import de.hsbo.kommonitor.datamanagement.model.*;
import de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.fixtures.BoundaryFixture;
import de.hsbo.kommonitor.datamanagement.spatialaccess.fixtures.*;
import jakarta.persistence.*;
import org.aopalliance.intercept.MethodInterceptor;
import org.geotools.geopkg.GeoPackage;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.*;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.interceptor.*;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Principal;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Actual product adapter. JDBC wrappers observe or inject faults; they never calculate membership. */
public class IntegratedBoundaryHarness implements BoundaryHarness {
    static final String ROOT = "/management/v1/spatial-access-grants";
    final ObjectMapper json = new ObjectMapper();
    final Map<Class<?>, Object> beans = new HashMap<>();
    final List<Event> events = new CopyOnWriteArrayList<>();
    final AtomicReference<Gate> gate = new AtomicReference<>();
    final AtomicReference<Gate> completionGate = new AtomicReference<>();
    final ThreadLocal<Boolean> featureWrite = ThreadLocal.withInitial(() -> false);
    final ThreadLocal<Boolean> intermediateGeometry = ThreadLocal.withInitial(() -> false);
    final ExecutorService workers = Executors.newFixedThreadPool(3);
    volatile Fault fault = Fault.NONE;
    PostgisFixture database;
    LocalContainerEntityManagerFactoryBean factory;
    AnnotationConfigApplicationContext context;
    EntityManager em;
    TransactionTemplate tx;
    SpatialAccessGrantManager manager;
    BoundaryAssignmentUpdater updater;
    SpatialUnitsManager units;
    BoundaryAssignmentStartupSync startup;
    MockMvc grantsMvc, readsMvc;
    Object previousAuthHelper;
    TimeZone previousZone;

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Transactions { }

    @Override public void start(PostgisFixture database) throws Exception {
        this.database = database;
        previousZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        factory = new LocalContainerEntityManagerFactoryBean();
        var dataSource=new AbstractDataSource() {
            @Override public Connection getConnection() throws SQLException { return observed(database.connection()); }
            @Override public Connection getConnection(String user, String password) throws SQLException { return getConnection(); }
        };
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("de.hsbo.kommonitor.datamanagement.api.impl");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none",
                "hibernate.implicit_naming_strategy", "org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl",
                "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"));
        factory.afterPropertiesSet();
        var emf = Objects.requireNonNull(factory.getObject());
        em = SharedEntityManagerCreator.createSharedEntityManager(emf);
        var transactions = new JpaTransactionManager(emf);
        tx = new TransactionTemplate(transactions);
        beans.put(EntityManager.class, em);
        beans.put(javax.sql.DataSource.class,dataSource);
        beans.put(org.springframework.transaction.PlatformTransactionManager.class, transactions);
        beans.put(AuthInfoProviderFactory.class, new AuthInfoProviderFactory() {
            @Override public AuthInfoProvider createAuthInfoProvider() {
                return createAuthInfoProvider(SecurityContextHolder.getContext().getAuthentication(), new JwtTokenParser());
            }
            @Override public AuthInfoProvider createAuthInfoProvider(Principal actor, TokenParser parser) {
                return new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(actor, parser);
            }
        });
        // Synthetic tenant visibility input replaces the external IdP only. Product grant validation remains real.
        beans.put(OrganizationalUnitManager.class, new OrganizationalUnitManager() {
            @Override public List<OrganizationalUnitOverviewType> getOrganizationalUnits(AuthInfoProvider actor) {
                return new JpaRepositoryFactory(em).getRepository(OrganizationalUnitRepository.class).findAll()
                        .stream().map(o -> new OrganizationalUnitOverviewType()
                                .organizationalUnitId(o.getOrganizationalUnitId())).toList();
            }
        });
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean("transactionManager", JpaTransactionManager.class, () -> transactions);
        context.registerBean(jakarta.persistence.EntityManagerFactory.class, () -> emf);
        for (Class<?> type : List.of(SpatialAccessGrantRepository.class, SpatialUnitsMetadataRepository.class,
                de.hsbo.kommonitor.datamanagement.api.impl.georesources.GeoresourcesMetadataRepository.class,
                de.hsbo.kommonitor.datamanagement.api.impl.indicators.joinspatialunits.IndicatorSpatialUnitsRepository.class,
                de.hsbo.kommonitor.datamanagement.api.impl.scripts.ScriptMetadataRepository.class)) {
            register(type, dependency(type));
        }
        context.getBeanFactory().registerSingleton("organizations", beans.get(OrganizationalUnitManager.class));
        context.getBeanFactory().registerSingleton("dataSource",dataSource);
        context.getBeanFactory().registerSingleton("privateWire",new de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultWire(new MockHttpServletRequest()));
        context.register(SpatialAccessLocks.class, BoundaryAssignmentService.class, SpatialAccessGrantManager.class,
                BoundaryAssignmentTransactions.class, BoundaryAssignmentUpdater.class, SpatialAccessTargetGuard.class,
                de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class,
                de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultTransactions.class,
                de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultSpatialMaintenance.class);
        context.refresh();
        manager = context.getBean(SpatialAccessGrantManager.class);
        updater = context.getBean(BoundaryAssignmentUpdater.class);
        beans.put(SpatialAccessTargetGuard.class, context.getBean(SpatialAccessTargetGuard.class));
        beans.put(SpatialAccessLocks.class,context.getBean(SpatialAccessLocks.class));
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class,context.getBean(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultAccess.class));
        beans.put(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultSpatialMaintenance.class,context.getBean(de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultSpatialMaintenance.class));
        beans.put(org.springframework.beans.factory.ObjectProvider.class, context.getBeanProvider(BoundaryAssignmentUpdater.class));
        configureFeatureDatabase();
        beans.put(TokenParserFactory.class, new TokenParserFactory());
        beans.put(tools.jackson.databind.ObjectMapper.class, new tools.jackson.databind.ObjectMapper());
        var request = new MockHttpServletRequest(); request.addHeader("Accept", "application/json");
        beans.put(jakarta.servlet.http.HttpServletRequest.class, request);
        beans.put(OGCWebServiceManager.class, new LocalOgc());
        var actualIndicators = new IndicatorsManager();
        beans.put(IndicatorsManager.class, actualIndicators);
        beans.put(ExportManager.class, new ExportManager());
        beans.put(ExportServiceRepository.class, new ExportServiceRepository());
        beans.put(SpatialUnitHierarchyManager.class, new SpatialUnitHierarchyManager());
        beans.put(IndicatorsMapper.class, construct(IndicatorsMapper.class));
        for (Object bean : List.copyOf(beans.values())) wire(bean);
        var indicatorProxy = new ProxyFactory(actualIndicators);
        indicatorProxy.setProxyTargetClass(true);
        indicatorProxy.addAdvice((MethodInterceptor) call -> {
            if (call.getMethod().getName().equals("recreateAllViewsForSpatialUnitById") && fault == Fault.VIEW)
                throw new InjectedFailure("view stage");
            return call.proceed();
        });
        beans.put(IndicatorsManager.class, indicatorProxy.getProxy());
        ReflectionTestUtils.setField(beans.get(ExportServiceRepository.class), "exportServices", Map.of("gpkg", new GeoPackageService()));
        var actualUnits = new SpatialUnitsManager(); wire(actualUnits);
        var unitProxy = new ProxyFactory(actualUnits); unitProxy.setProxyTargetClass(true);
        unitProxy.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        units = (SpatialUnitsManager) unitProxy.getProxy();
        beans.put(SpatialUnitsManager.class, units);
        previousAuthHelper = ReflectionTestUtils.getField(AuthHelperService.class, "Instance");
        var constructor = AuthHelperService.class.getDeclaredConstructor(); constructor.setAccessible(true);
        Object helper = constructor.newInstance(); wire(helper);
        ReflectionTestUtils.setField(AuthHelperService.class, "Instance", helper);
        grantsMvc = MockMvcBuilders.standaloneSetup(new SpatialAccessGrantsController(manager, dependency(AuthInfoProviderFactory.class)))
                .setControllerAdvice(new SpatialAccessGrantRequestAdvice(), new SpatialAccessGrantErrorAdvice(), new BoundaryAssignmentOverviewAdvice()).build();
        var auth = new org.springframework.security.authorization.method.PreAuthorizeAuthorizationManager();
        auth.setExpressionHandler(new CustomMethodSecurityExpressionHandler());
        var advice = org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor.preAuthorize(auth);
        List<Object> controllers = new ArrayList<>();
        for (Class<?> type : List.of(SpatialUnitsController.class, IndicatorsController.class)) {
            Object controller = construct(type); wire(controller);
            var proxy = new ProxyFactory(controller); proxy.setProxyTargetClass(true); proxy.addAdvisor(advice);
            controllers.add(proxy.getProxy());
        }
        var translation = new org.springframework.security.web.access.ExceptionTranslationFilter(
                new org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint());
        translation.setAccessDeniedHandler(new org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler());
        readsMvc = MockMvcBuilders.standaloneSetup(controllers.toArray()).addFilters(translation).build();
        restart();
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) void register(Class type, Object bean) { context.registerBean(type, () -> bean); }

    @SuppressWarnings("unchecked") <T> T dependency(Class<T> type) throws Exception {
        if (!beans.containsKey(type) && Repository.class.isAssignableFrom(type))
            beans.put(type, new JpaRepositoryFactory(em).getRepository(type));
        return (T) beans.get(type);
    }

    Object construct(Class<?> type) throws Exception {
        var constructor = type.getConstructors()[0];
        Object[] args = new Object[constructor.getParameterCount()];
        for (int i = 0; i < args.length; i++) args[i] = dependency(constructor.getParameterTypes()[i]);
        return constructor.newInstance(args);
    }

    void wire(Object bean) throws Exception {
        for (Class<?> type = bean.getClass(); type != Object.class && type != null; type = type.getSuperclass())
            for (var field : type.getDeclaredFields()) if (field.isAnnotationPresent(Autowired.class) && !Modifier.isStatic(field.getModifiers())) {
                Object value = dependency(field.getType());
                if (value != null) ReflectionTestUtils.setField(bean, field.getName(), value);
            }
    }

    void configureFeatureDatabase() throws Exception {
        String url; try (var c = database.connection()) { url = c.getMetaData().getURL(); }
        var uri = java.net.URI.create(url.substring(5));
        var env = new MockEnvironment().withProperty("database.host", uri.getHost())
                .withProperty("database.port", Integer.toString(uri.getPort())).withProperty("database.name", "b3_fixture")
                .withProperty("spring.datasource.url", url).withProperty("spring.datasource.username", "b3_fixture")
                .withProperty("spring.datasource.password", "synthetic-test-only");
        beans.put(org.springframework.core.env.Environment.class, env);
        construct(DatabaseHelperUtil.class);
    }

    @Override public void reset() throws Exception {
        fault(Fault.NONE); gate.set(null); completionGate.set(null);
        sql("TRUNCATE organizationalunits, gt_pk_metadata, regionalreferencevaluetype CASCADE");
        sql("DROP TABLE IF EXISTS b3_boundary_municipalities,b3_boundary_social,b3_boundary_social_utm,b3_boundary_gelsenkirchen,"
                + "b3_circle_features,\"b3_population_VALUES\",\"b3_rights_VALUES\",\"b3_public_VALUES\",b3_geo_a,b3_geo_unlinked,b3_geo_b,\"b3_suite_VALUES\" CASCADE");
        try (var c = database.connection()) { BoundaryFixture.install(c); }
        // LIKE INCLUDING ALL copies the municipality sequence default. Real delete-all expects
        // each feature table's own conventional sequence, as produced by the product importer.
        sql("CREATE SEQUENCE b3_boundary_social_fid_seq OWNED BY b3_boundary_social.fid");
        sql("SELECT setval('b3_boundary_social_fid_seq',(SELECT max(fid)+1 FROM b3_boundary_social),false)");
        sql("ALTER TABLE b3_boundary_social ALTER COLUMN fid SET DEFAULT nextval('b3_boundary_social_fid_seq')");
        installIndicator();
        // Deleted pending IDs are cleared by the real retry path, no reflective blocklist mutation.
        updater.synchronizeAll(); updater.retryPending(); events.clear();
    }

    void installIndicator() throws SQLException {
        sql("INSERT INTO metadataindicators(datasetid,datasetname,displayorder,isheadlineindicator,classificationtype,ispublic,owner_organizationalunitid) "
                + "VALUES('b3-suite','Boundary suite',0,false,0,false,'kreis')");
        sql("INSERT INTO indicator_timestamps VALUES('b3-suite','2024-01-01')");
        sql("CREATE TABLE \"b3_suite_VALUES\"(fid bigserial PRIMARY KEY,\"ID\" varchar(255),\"DATE_2024-01-01\" real)");
        sql("INSERT INTO \"b3_suite_VALUES\"(\"ID\",\"DATE_2024-01-01\") SELECT DISTINCT \"ID\",42 FROM b3_boundary_social");
        sql("CREATE VIEW \"b3_suite_VIEW\" AS SELECT i.*,s.\"NAME\",s.\"validStartDate\",s.\"validEndDate\",s.geometry FROM \"b3_suite_VALUES\" i JOIN b3_boundary_social s USING(\"ID\")");
        sql("INSERT INTO indicatorspatialunits(entryid,indicatormetadataid,indicatorname,indicatorvaluetablename,spatialunitid,spatialunitname,owner_organizationalunitid,ispublic) "
                + "VALUES('b3-suite-join','b3-suite','Boundary suite','b3_suite_VIEW','b3-social-areas','Synthetic social areas','kreis',false)");
        sql("INSERT INTO metadataindicators_permissions SELECT 'b3-suite',permissionid FROM permissions WHERE permissionid='b3-read-a'");
        sql("INSERT INTO indicatorspatialunits_permissions SELECT 'b3-suite-join',permissionid FROM permissions WHERE permissionid='b3-read-a'");
        sql("INSERT INTO gt_pk_metadata(table_schema,table_name,pk_column,pk_column_idx,pk_policy) VALUES('public','b3_suite_VIEW','fid',1,'assigned')");
    }

    void principal(JwtAuthenticationToken actor) { SecurityContextHolder.getContext().setAuthentication(actor); }

    @Override public Reply save(UUID id, Input input, JwtAuthenticationToken actor) throws Exception {
        principal(actor);
        var body = new LinkedHashMap<String,Object>();
        body.put("spatialUnitId", input.target()); body.put("organizationalUnitId", input.group()); body.put("name", input.name());
        if (input.featureIds() != null) body.put("featureIds", input.featureIds());
        if (input.referenceLevel() != null) body.put("referenceSpatialUnitId", input.referenceLevel());
        if (input.referenceId() != null) body.put("referenceFeatureId", input.referenceId());
        var request = id == null ? post(ROOT) : put(ROOT + "/" + id);
        try {
            var result = grantsMvc.perform(request.contentType("application/json").content(json.writeValueAsBytes(body))).andReturn().getResponse();
            return new Reply(result.getStatus(), result.getStatus() < 300 ? grant(json.readTree(result.getContentAsByteArray())) : null);
        } catch (jakarta.servlet.ServletException failure) {
            if (fault != Fault.ERROR_STATUS_SAVE) throw failure;
            // Preserve the actual failed request. No test-created block or successful response.
            return new Reply(500, null);
        }
    }

    @Override public Grant overview(UUID id) throws Exception {
        principal(SyntheticCircle.token("kreis"));
        var result = grantsMvc.perform(get(ROOT + "/" + id)).andReturn().getResponse();
        assertEquals(200, result.getStatus(), result.getContentAsString());
        return grant(json.readTree(result.getContentAsByteArray()));
    }

    Grant grant(JsonNode node) {
        var ids = new TreeSet<String>(); node.path("featureIds").forEach(id -> ids.add(id.asText()));
        return new Grant(UUID.fromString(node.path("id").asText()), Set.copyOf(ids), text(node,"referenceSpatialUnitId"),
                text(node,"referenceFeatureId"), text(node,"assignmentStatus"),
                text(node,"assignmentComputedAt") == null ? null : Instant.parse(text(node,"assignmentComputedAt")), text(node,"assignmentMessage"));
    }
    static String text(JsonNode node, String field) { return node.hasNonNull(field) ? node.get(field).asText() : null; }

    @Override public Grant persisted(UUID id) throws SQLException {
        try (var c = database.connection(); var s = c.prepareStatement("SELECT reference_spatial_unit_id,reference_feature_id,assignment_status,assignment_computed_at,assignment_message FROM b3_spatial_access_grant WHERE id=?")) {
            s.setObject(1,id);
            try (var r = s.executeQuery()) {
                if (!r.next()) return null;
                var ids = new TreeSet<String>();
                try (var q = c.prepareStatement("SELECT feature_id FROM b3_spatial_access_grant_feature WHERE grant_id=?")) {
                    q.setObject(1,id); try (var values = q.executeQuery()) { while (values.next()) ids.add(values.getString(1)); }
                }
                return new Grant(id,Set.copyOf(ids),r.getString(1),r.getString(2),r.getString(3),
                        r.getTimestamp(4) == null ? null : r.getTimestamp(4).toInstant(),r.getString(5));
            }
        }
    }
    @Override public List<Grant> persistedGrants() throws SQLException {
        var result = new ArrayList<Grant>();
        try (var c = database.connection(); var s = c.createStatement(); var r = s.executeQuery("SELECT id FROM b3_spatial_access_grant ORDER BY id")) {
            while (r.next()) result.add(persisted(r.getObject(1,UUID.class)));
        }
        return result;
    }

    @Override public void recompute(UUID id) { updater.updateFor(BoundaryFixture.TARGET); }
    @Override public boolean blocked(UUID id) { return BoundaryAssignmentBlocklist.isBlocked(id.toString()); }
    @Override public void retry() { updater.retryPending(); }
    @Override public void restart() {
        if (startup != null) startup.stopRetries();
        startup = new BoundaryAssignmentStartupSync(new BoundaryAssignmentUpdater(context.getBean(BoundaryAssignmentTransactions.class)), context);
        startup.onApplicationEvent(new ContextRefreshedEvent(context));
        // Retries are invoked explicitly by tests so a timer cannot change the observation window.
        startup.stopRetries();
    }
    @Override public void fault(Fault value) throws SQLException {
        fault = value;
        sql("DROP FUNCTION IF EXISTS b3_suite_fail_save() CASCADE");
        if (value == Fault.ERROR_STATUS_SAVE) {
            sql("CREATE FUNCTION b3_suite_fail_save() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic storage failure'; END $$");
            sql("CREATE TRIGGER b3_suite_fail_save BEFORE INSERT OR UPDATE ON b3_spatial_access_grant FOR EACH ROW EXECUTE FUNCTION b3_suite_fail_save()");
        }
    }

    @Override public void close() {
        workers.shutdownNow();
        if (startup != null) startup.stopRetries();
        ReflectionTestUtils.setField(AuthHelperService.class,"Instance",previousAuthHelper);
        SecurityContextHolder.clearContext();
        if (context != null) context.close();
        if (factory != null) factory.destroy();
        if (previousZone != null) TimeZone.setDefault(previousZone);
    }

    void sql(String sql, Object... values) throws SQLException {
        try (var c = database.connection(); var s = c.prepareStatement(sql)) {
            for (int i=0;i<values.length;i++) s.setObject(i+1,values[i]);
            s.execute();
        }
    }

    static final class InjectedFailure extends RuntimeException { InjectedFailure(String stage) { super("Synthetic failure at " + stage); } }
    final class LocalOgc implements OGCWebServiceManager {
        @Override public boolean publishDbLayerAsOgcService(String table,String title,String style,ResourceTypeEnum type) {
            throw new AssertionError("Legacy publisher must not be called");
        }
        @Override public boolean logicalPublicationEnabled() {
            if (fault == Fault.OGC) throw new InjectedFailure("OGC preparation"); return false;
        }
        @Override public boolean unpublishDbLayer(String table,ResourceTypeEnum type) { return true; }
        @Override public String getWmsUrl(String table) { return "https://synthetic.invalid/wms/"+table; }
        @Override public String getWfsUrl(String table) { return "https://synthetic.invalid/wfs/"+table; }
        @Override public String getWcsUrl(String table) { return "https://synthetic.invalid/wcs/"+table; }
        @Override public String createAndPublishStyle(String title,org.geotools.feature.FeatureCollection features,
                DefaultClassificationMappingType mapping,String property) { return "synthetic"; }
    }

    static final class Gate {
        final String thread, operation;
        final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        Gate(String thread,String operation) { this.thread=thread; this.operation=operation; }
        void await() throws SQLException {
            entered.countDown();
            try { if (!release.await(15,TimeUnit.SECONDS)) throw new SQLException("Gate timeout"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new SQLException(e); }
        }
    }

    Connection observed(Connection raw) {
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{Connection.class},(proxy,method,args)-> {
            try {
                Gate finish = completionGate.get();
                if (finish != null && method.getName().equals(finish.operation) && (args==null || args.length==0)
                        && finish.thread.equals(Thread.currentThread().getName()) && completionGate.compareAndSet(finish,null)) finish.await();
                Object result = method.invoke(raw,args);
                if (!method.getName().equals("prepareStatement")) return result;
                String sql = (String)args[0];
                PreparedStatement statement = (PreparedStatement) result;
                return Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{PreparedStatement.class},(p,m,a)-> {
                    try {
                        if (m.getName().startsWith("execute")) {
                            if (sql.contains("WITH reference_latest") && (fault==Fault.CALCULATION || fault==Fault.ERROR_STATUS_SAVE))
                                try (var fail = raw.createStatement()) { fail.execute("SELECT 1/0"); }
                            if (featureWrite.get() && fault==Fault.AFTER_FIRST_FEATURE_COMMIT && sql.toLowerCase(Locale.ROOT).startsWith("update metadataspatialunits "))
                                throw new InjectedFailure("metadata flush after feature commit");
                        }
                        Object value = m.invoke(statement,a);
                        if (m.getName().startsWith("execute")) {
                            String operation = operation(sql);
                            if (operation != null) {
                                try (var s = raw.createStatement();var r=s.executeQuery("SELECT pg_current_xact_id()::text")) {
                                    assertTrue(r.next()); events.add(new Event(r.getString(1),operation));
                                }
                                Gate selected=gate.get();
                                if (selected!=null && selected.thread.equals(Thread.currentThread().getName()) && selected.operation.equals(operation)
                                        && gate.compareAndSet(selected,null)) selected.await();
                            }
                        }
                        return value;
                    } catch (InvocationTargetException e) { throw e.getCause(); }
                });
            } catch (InvocationTargetException e) { throw e.getCause(); }
        });
    }
    static String operation(String sql) {
        String lower=sql.toLowerCase(Locale.ROOT);
        if (sql.contains("pg_advisory_xact_lock")) return "LOCK_G7";
        if (sql.contains("WITH reference_latest")) return "READ_FEATURES";
        if (lower.startsWith("update b3_spatial_access_grant ") || lower.startsWith("insert into b3_spatial_access_grant ")) return "SAVE";
        if (lower.contains("for no key update") || lower.contains("for update")) return "ROW_LOCK";
        if (lower.contains("b3_spatial_access_grant")) return "READ_GRANT";
        return null;
    }

    // Feature, read and concurrent adapters below all call integrated product entry points.
    @Override public void write(WritePath path,Change change,Fault failure) throws Exception {
        Fault previous = fault; fault = failure;
        featureWrite.set(true);
        try {
            boolean reference = switch(change) {
                case EXPAND_G1,DELETE_G1,EMPTY_G1,DELETE_ALL_REFERENCES,DELETE_LATEST_G1 -> true;
                default -> false;
            };
            String level = reference ? BoundaryFixture.REFERENCE : BoundaryFixture.TARGET;
            String table = reference ? BoundaryFixture.REFERENCE_TABLE : BoundaryFixture.TARGET_TABLE;
            String id = reference ? "G1" : "MOVED";
            String record = latestRecord(table,id);
            String feature = featureJson(id, change, path == WritePath.UPDATE_FEATURES ? "2024-01-01" : "2023-01-01");
            if(intermediateGeometry.get()) feature=feature.replace("7.14","7.06").replace("7.16","7.08");
            switch(path) {
                case UPDATE_FEATURES -> units.updateFeatures(new SpatialUnitPUTInputType().isPartialUpdate(true)
                        .geoJsonString("{\"type\":\"FeatureCollection\",\"features\":["+feature+"]}")
                        .periodOfValidity(new PeriodOfValidityType().startDate(LocalDate.of(2024,1,1))),level);
                case UPDATE_RECORD_ID -> units.updateFeatureRecordByRecordId(feature,level,id,record);
                case DELETE_ALL_FEATURES -> units.deleteAllSpatialUnitFeaturesByDatasetById(level);
                case DELETE_FEATURE_ID -> units.deleteSingleSpatialUnitFeatureRecordsByFeatureId(level,id);
                case DELETE_RECORD_ID -> units.deleteSingleSpatialUnitFeatureRecordByRecordId(level,id,record);
            }
            if (failure != Fault.NONE) fail("Fault did not reach its product stage: " + failure);
        } catch (RuntimeException error) {
            if (failure == Fault.NONE || !causedByInjected(error)) throw error;
        } finally { featureWrite.remove(); fault=previous; }
    }

    static boolean causedByInjected(Throwable error) {
        for (Throwable current=error;current!=null;current=current.getCause()) if (current instanceof InjectedFailure) return true;
        return false;
    }

    String latestRecord(String table,String id) throws SQLException {
        try (var c=database.connection();var s=c.prepareStatement("SELECT fid FROM "+table+" WHERE \"ID\"=? ORDER BY \"validStartDate\" DESC LIMIT 1")) {
            s.setString(1,id);try(var r=s.executeQuery()) { assertTrue(r.next());return r.getString(1); }
        }
    }

    String featureJson(String id,Change change,String start) {
        String coordinates = change==Change.EXPAND_G1 ? "[[[7,51],[7.2,51],[7.2,51.2],[7,51.2],[7,51]]]"
                : "[[[7.14,51.06],[7.16,51.06],[7.16,51.08],[7.14,51.08],[7.14,51.06]]]";
        if(change==Change.EMPTY_G1) coordinates="[]";
        return "{\"type\":\"Feature\",\"properties\":{\"ID\":\""+id+"\",\"NAME\":\"Synthetic write\",\"validStartDate\":\""+start
                +"\",\"validEndDate\":null},\"geometry\":{\"type\":\"Polygon\",\"coordinates\":"+coordinates+"}}";
    }
    @Override public void deleteReferenceLevel() throws Exception { units.deleteSpatialUnitDatasetById(BoundaryFixture.REFERENCE); }
    @Override public Read read(ReadPath path,JwtAuthenticationToken actor,String featureId) throws Exception {
        principal(actor);
        String spatial="/management/spatial-units/"+BoundaryFixture.TARGET;
        String indicator="/management/indicators/b3-suite/"+BoundaryFixture.TARGET;
        String route=switch(path) {
            case ALL_FEATURES -> spatial+"/allFeatures";
            case DATE_FEATURES -> spatial+"/2021/1/1";
            case WITHOUT_GEOMETRY -> indicator+"/without-geometry";
            case SINGLE_FEATURE -> spatial+"/singleFeature/"+featureId;
            case SINGLE_RECORD -> spatial+"/singleFeature/"+featureId+"/singleFeatureRecord/"+latestRecord(BoundaryFixture.TARGET_TABLE,featureId);
            case INDICATOR_VALUES -> indicator;
            case GEOPACKAGE -> indicator+"/export";
        };
        MvcResult response=tx.execute(status -> {
            try { return readsMvc.perform(get(route).accept("*/*").param("simplifyGeometries","original").param("format","gpkg")).andReturn(); }
            catch(Exception e) { throw new RuntimeException(e); }
        });
        int status=response.getResponse().getStatus();
        Set<String> ids=new TreeSet<>();
        if(status==200) {
            if(path==ReadPath.GEOPACKAGE) {
                Path file=Files.createTempFile("b3-boundary-", ".gpkg");
                try {
                    Files.write(file,response.getResponse().getContentAsByteArray());
                    try(var gpkg=new GeoPackage(file.toFile())) {
                        assertEquals(1,gpkg.features().size());
                        try(var reader=gpkg.reader(gpkg.features().get(0),null,null)) {
                            while(reader.hasNext()) ids.add(reader.next().getAttribute("ID").toString());
                        }
                    }
                } finally { Files.deleteIfExists(file); }
            } else {
                JsonNode body=json.readTree(response.getResponse().getContentAsByteArray());
                for(JsonNode row:body.isArray()?body:body.path("features"))
                    ids.add((row.has("properties")?row.path("properties"):row).path("ID").asText());
            }
        } else if(status!=404) fail(route+" returned "+status+" "+response.getResponse().getContentAsString());
        return new Read(status,Set.copyOf(ids));
    }
    @Override public RaceResult race(Race race,int first) throws Exception {
        sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.02,51.06,7.04,51.08,4326) WHERE \"ID\"='MOVED' AND \"validStartDate\"='2023-01-01'");
        var token = SyntheticCircle.token("kreis");
        var actor = new GroupBasedAuthInfoProviderFactory().createAuthInfoProvider(token, new JwtTokenParser());
        var input=new SpatialAccessGrantInput(BoundaryFixture.TARGET,"kommune_a","race")
                .referenceSpatialUnitId(BoundaryFixture.REFERENCE).referenceFeatureId("G1");
        AtomicReference<UUID> id=new AtomicReference<>();
        if(race!=Race.CREATE_VS_WRITE) id.set(manager.create(race==Race.LIST_TO_REFERENCE_VS_WRITE
                ?new SpatialAccessGrantInput(BoundaryFixture.TARGET,"kommune_a","list").featureIds(Set.of("MOVED")):input,actor).getId());
        if(race==Race.UPDATE_VS_RECOMPUTE || race==Race.UPDATE_VS_STARTUP)
            sql("UPDATE b3_boundary_social SET geometry=ST_MakeEnvelope(7.14,51.06,7.16,51.08,4326) WHERE \"ID\"='MOVED' AND \"validStartDate\"='2023-01-01'");
        events.clear();
        Gate held=new Gate("suite-first","LOCK_G7");gate.set(held);
        Checked grantWrite=()-> {
            if(race==Race.CREATE_VS_WRITE) id.set(manager.create(input,actor).getId());
            else manager.update(id.get(),input,actor);
        };
        Checked feature = () -> {
            principal(token);
            try {
                write(WritePath.UPDATE_RECORD_ID, Change.MOVE_TO_G2, Fault.NONE);
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
        Checked update=race==Race.UPDATE_VS_STARTUP ? updater::synchronizeAll : ()->updater.updateFor(BoundaryFixture.TARGET);
        Checked intermediate=()-> { intermediateGeometry.set(true);try {feature.run();}finally {intermediateGeometry.remove();} };
        Checked a=race==Race.TWO_FEATURE_WRITES?(first==0?intermediate:feature):grantWrite;
        Checked b=race==Race.TWO_FEATURE_WRITES?(first==0?feature:intermediate)
                :race==Race.UPDATE_VS_RECOMPUTE || race==Race.UPDATE_VS_STARTUP?update:feature;
        Future<?> one=submit("suite-first",first==0?a:b),two=null;
        Gate secondWriter = race == Race.TWO_FEATURE_WRITES ? new Gate("suite-second", "LOCK_G7") : null;
        try {
            assertTrue(held.entered.await(10,TimeUnit.SECONDS),"First contender acquired G7");
            if (secondWriter != null) gate.set(secondWriter);
            two=submit("suite-second",first==0?b:a);
            awaitWaiter();
            held.release.countDown();
            if (secondWriter != null) {
                assertTrue(secondWriter.entered.await(10, TimeUnit.SECONDS), "Second writer acquired G7");
                assertEquals(7.06, latestMovedX(), 0.00001, "First feature commit is visible before the second update");
                secondWriter.release.countDown();
            }
            one.get(12,TimeUnit.SECONDS);two.get(12,TimeUnit.SECONDS);
            return new RaceResult(persisted(id.get()), latestMovedX() > 7.1, List.copyOf(events), true);
        } finally {
            held.release.countDown();
            if (secondWriter != null) secondWriter.release.countDown();
            one.get(12,TimeUnit.SECONDS);if(two!=null)two.get(12,TimeUnit.SECONDS);
        }
    }

    private double latestMovedX() throws SQLException {
        try (var c = database.connection(); var s = c.createStatement();
             var r = s.executeQuery("SELECT ST_XMin(geometry) FROM b3_boundary_social WHERE \"ID\"='MOVED' ORDER BY \"validStartDate\" DESC LIMIT 1")) {
            assertTrue(r.next());
            return r.getDouble(1);
        }
    }

    void awaitWaiter() throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(System.nanoTime()<deadline) {
            try (var c = database.connection(); var s = c.prepareStatement("""
                    SELECT EXISTS (SELECT FROM pg_locks WHERE locktype='advisory' AND NOT granted
                        AND database=(SELECT oid FROM pg_database WHERE datname=current_database())
                        AND classid::bigint=? AND objid::bigint=? AND objsubid=1)
                    """)) {
                s.setLong(1, SpatialAccessLocks.G7_ADVISORY_LOCK_KEY >>> 32);
                s.setLong(2, SpatialAccessLocks.G7_ADVISORY_LOCK_KEY & 0xffffffffL);
                try (var r = s.executeQuery()) {
                    assertTrue(r.next());
                    if (r.getBoolean(1)) return;
                }
            }
            Thread.onSpinWait();
        }
        fail("Second contender did not reach a database-observed G7 wait");
    }
    @Override public LockLifetime lockLifetime(boolean rollback) throws Exception {
        var created=save(null,BoundarySuiteSupport.reference(BoundaryFixture.TARGET,"G1"),SyntheticCircle.token("kreis"));
        assertEquals(201,created.status());
        UUID id=created.grant().id();
        Grant before=persisted(id);
        events.clear();
        Gate callback=new Gate("suite-lifetime","CALLBACK_RETURNED");
        Gate finish=new Gate("suite-lifetime",rollback?"rollback":"commit"); completionGate.set(finish);
        Future<?> future=submit("suite-lifetime",()->tx.executeWithoutResult(status -> {
            context.getBean(SpatialAccessLocks.class).acquireGlobal();
            var entity=em.find(SpatialAccessGrantEntity.class,id);
            context.getBean(BoundaryAssignmentService.class).recompute(entity);
            try { callback.await(); } catch(SQLException e) { throw new RuntimeException(e); }
            em.flush();
            if(rollback)status.setRollbackOnly();
        }));
        try(var contender=database.connection()) {
            contender.setAutoCommit(false);
            assertTrue(callback.entered.await(10,TimeUnit.SECONDS));
            boolean afterCallback=!tryG7(contender);
            callback.release.countDown();
            assertTrue(finish.entered.await(10,TimeUnit.SECONDS));
            boolean afterFlush=!tryG7(contender);
            var writes=List.copyOf(events);
            finish.release.countDown(); future.get(10,TimeUnit.SECONDS);
            boolean afterFinish=tryG7(contender);contender.rollback();
            if(rollback)assertEquals(before,persisted(id),"Physical rollback preserves the previously stored assignment");
            return new LockLifetime(afterCallback,afterFlush,afterFinish,eventTransaction(writes,"LOCK_G7"),
                    eventTransaction(writes,"READ_FEATURES"),eventTransaction(writes,"SAVE"));
        } finally { callback.release.countDown();finish.release.countDown(); }
    }

    static String eventTransaction(List<Event> events,String operation) {
        return events.stream().filter(e->e.operation().equals(operation)).findFirst().orElseThrow().transaction();
    }

    boolean tryG7(Connection connection) throws SQLException {
        try(var s=connection.prepareStatement("SELECT pg_try_advisory_xact_lock(?)")) {
            s.setLong(1,SpatialAccessLocks.G7_ADVISORY_LOCK_KEY);
            try(var r=s.executeQuery()) { assertTrue(r.next());return r.getBoolean(1); }
        }
    }

    @FunctionalInterface interface Checked { void run() throws Exception; }
    Future<?> submit(String name,Checked task) {
        return workers.submit(()-> { Thread.currentThread().setName(name);try {task.run();}catch(Exception e){throw new RuntimeException(e);} });
    }

    @Override public Startup restartWithStorageFailure(UUID id) throws Exception {
        fault(Fault.ERROR_STATUS_SAVE);
        var fresh=new BoundaryAssignmentUpdater(context.getBean(BoundaryAssignmentTransactions.class));
        var sync=new BoundaryAssignmentStartupSync(fresh,context);
        Gate inProgress=new Gate("suite-startup","LOCK_G7");gate.set(inProgress);
        Future<?> starting=submit("suite-startup",()->sync.onApplicationEvent(new ContextRefreshedEvent(context)));
        try {
            assertTrue(inProgress.entered.await(10,TimeUnit.SECONDS));
            boolean before=gateStatus(sync)==200;
            inProgress.release.countDown();starting.get(10,TimeUnit.SECONDS);sync.stopRetries();
            boolean blocked=blocked(id);
            var visible=read(ReadPath.INDICATOR_VALUES,SyntheticCircle.token("kommune_a"),"INSIDE_G1").featureIds();
            fault(Fault.NONE);fresh.retryPending();
            return new Startup(before,visible,blocked,persisted(id));
        } finally { inProgress.release.countDown();starting.get(10,TimeUnit.SECONDS);sync.stopRetries();fault(Fault.NONE); }
    }

    int gateStatus(BoundaryAssignmentStartupSync sync) throws Exception {
        var response=new MockHttpServletResponse();
        sync.doFilter(new MockHttpServletRequest("GET","/management/spatial-units"),response,
                (request,reply)->((jakarta.servlet.http.HttpServletResponse)reply).setStatus(200));
        return response.getStatus();
    }
}
