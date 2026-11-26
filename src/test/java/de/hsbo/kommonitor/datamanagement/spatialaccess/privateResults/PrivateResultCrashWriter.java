package de.hsbo.kommonitor.datamanagement.spatialaccess.privateResults;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.IndicatorsManager;
import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.*;
import org.springframework.aop.framework.ProxyFactory;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.*;
import java.math.BigDecimal;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Separate JVM crash fixture. No test hook exists in product code. The interceptor
 * wraps only the actual coordinator's real synchronous GeoTools writer callback. */
public class PrivateResultCrashWriter {
    static String testClasspath() {
        return System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
    }

    static Process launchMaintenance(Path directory, String url, String phase) throws IOException {
        String mode = phase.startsWith("restart-read") ? "restart-read" : phase;
        return launch(directory, phase, url, mode, "unused", "-Xmx256m");
    }

    static Process launch(Path directory, String name, String url, String phase, String input,
                          String... vmOptions) throws IOException {
        var options = new ArrayList<>(List.of(vmOptions));
        options.addAll(List.of("-cp", testClasspath(), PrivateResultCrashWriter.class.getName(), url, phase, input));
        Path argfile = directory.resolve(name + ".args");
        Files.write(argfile, options.stream().map(PrivateResultCrashWriter::quoteArgument).toList());
        String java = ProcessHandle.current().info().command().orElseThrow();
        return new ProcessBuilder(java, "@" + argfile)
                .redirectErrorStream(true).redirectOutput(directory.resolve(name + ".log").toFile()).start();
    }

    private static String quoteArgument(String argument) {
        return '"' + argument.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + '"';
    }

    public static void main(String[] args) throws Exception {
        try(var h=new PrivateResultHarness(args[0])) {
            h.start();h.writerPrincipal();
            if(args[1].startsWith("geometry-")) {
                var units=PrivateResultGeometryIntegrationTest.manager(h);
                var components=new PrivateResultLockOrderTest.Components(h);
                var service=(PrivateResultSpatialMaintenance)h.beans.get(PrivateResultSpatialMaintenance.class);
                var maintenanceProxy=new ProxyFactory(service);maintenanceProxy.setProxyTargetClass(true);
                maintenanceProxy.addAdvice((MethodInterceptor)call->{
                    var result=call.proceed();
                    if("prepare".equals(call.getMethod().getName())&&"geometry-before-write".equals(args[1]))Runtime.getRuntime().halt(45);
                    return result;
                });
                ReflectionTestUtils.setField(units,"spatialMaintenance",maintenanceProxy.getProxy());
                var ogc=org.mockito.Mockito.mock(de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.OGCWebServiceManager.class);
                org.mockito.Mockito.when(ogc.logicalPublicationEnabled()).thenAnswer(call->{
                    if("geometry-after-write".equals(args[1]))Runtime.getRuntime().halt(46);return false;
                });
                ReflectionTestUtils.setField(units,"ogcServiceManager",ogc);
                var updater=new de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater(components.boundary) {
                    @Override public synchronized void updateFor(String level) { super.updateFor(level);if("geometry-before-rebind".equals(args[1]))Runtime.getRuntime().halt(47); }
                };
                ReflectionTestUtils.setField(units,"boundaryAssignments",new org.springframework.beans.factory.support.StaticListableBeanFactory(java.util.Map.of("updater",updater)).getBeanProvider(de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater.class));
                String geometry=PrivateResultGeometryIntegrationTest.geometry(h,"b3_circle_features","SR1");
                units.updateFeatureRecordByRecordId(PrivateResultGeometryIntegrationTest.record("SR1","geometry-crash",geometry),"b3-circle","SR1","b3_circle_features.1");
                throw new AssertionError("Geometry crash point not reached");
            }
            if(args[1].startsWith("maintenance-")) {
                var service=PrivateResultSpatialMaintenanceTest.maintenance(h);
                new org.springframework.transaction.support.TransactionTemplate(h.transactions).executeWithoutResult(status->{
                    service.prepare("b3-circle",h.provider);
                    if("maintenance-before-write".equals(args[1]))Runtime.getRuntime().halt(43);
                    try(var independent=java.sql.DriverManager.getConnection(args[0],"b3_fixture","synthetic-test-only");var s=independent.createStatement()) {
                        s.executeUpdate("UPDATE b3_circle_features SET \"NAME\"='partial-maintenance' WHERE \"ID\"='SR1'");
                    }catch(Exception e){throw new IllegalStateException(e);}
                    Runtime.getRuntime().halt(44);
                });
                throw new AssertionError("Maintenance crash point not reached");
            }
            if("restart-read".equals(args[1])) {
                for(String group:java.util.List.of("kommune_a","weitere")) {
                    h.principal(group);
                    new org.springframework.transaction.support.TransactionTemplate(h.transactions).execute(status->{
                        try {
                            ((IndicatorsManager)h.beans.get(IndicatorsManager.class)).getValidIndicatorFeatures("N","b3-circle",BigDecimal.valueOf(2021),BigDecimal.ONE,BigDecimal.ONE,"original",h.provider);
                            throw new AssertionError("Restart opened blocked result");
                        }catch(PrivateResultWire.PrivateResultException e){if(e.getStatusCode().value()!=404)throw new AssertionError(e);status.setRollbackOnly();return null;}
                        catch(Exception e){throw new IllegalStateException(e);}
                    });
                }
                System.out.println("RESTART_CLOSED=404");return;
            }
            Object target=h.beans.get(PrivateResultWriteCoordinator.class);
            var proxy=new ProxyFactory(target);proxy.setProxyTargetClass(true);
            proxy.addAdvice((MethodInterceptor)invocation->{
                if("execute".equals(invocation.getMethod().getName())) {
                    if("before-block".equals(args[1]))Runtime.getRuntime().halt(40);
                    Object[] parameters=invocation.getArguments();
                    var writer=(PrivateResultWriteCoordinator.Writer)parameters[parameters.length-1];
                    parameters[parameters.length-1]=(PrivateResultWriteCoordinator.Writer)()->{
                        if("before-write".equals(args[1]))Runtime.getRuntime().halt(41);
                        var written=writer.write();
                        if("after-write".equals(args[1]))Runtime.getRuntime().halt(42);
                        return written;
                    };
                }
                return invocation.proceed();
            });
            ReflectionTestUtils.setField(h.beans.get(IndicatorsManager.class),"privateResultWriter",proxy.getProxy());
            var body=new com.fasterxml.jackson.databind.ObjectMapper().readTree(Files.readString(Path.of(args[2])));
            var response=h.putPrivate(body).getResponse();
            throw new AssertionError("Crash point not reached, status="+response.getStatus());
        }
    }
}
