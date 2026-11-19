package de.hsbo.kommonitor.datamanagement.spatialaccess.ogc;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.GeoserverPropertiesConstants;
import de.hsbo.kommonitor.datamanagement.config.OgcGrantStartupCheck;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.env.MapPropertySource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OgcGrantStartupCheckTest {
    private static final String SWITCH = GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION;
    private final SpatialAccessGrantRepository grants = mock(SpatialAccessGrantRepository.class);
    private final Logger logger = (Logger) LoggerFactory.getLogger(OgcGrantStartupCheck.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private Level previousLevel;

    @BeforeEach
    void captureWarnings() {
        previousLevel = logger.getLevel();
        logger.setLevel(Level.WARN);
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void releaseLogger() {
        logger.detachAppender(logs);
        logger.setLevel(previousLevel);
        logs.stop();
    }

    @ParameterizedTest
    @CsvSource({"true,1", "TRUE,17", "true,2147483648"})
    void contextStartupWarnsWithOnlyTheGrantCount(String value, long count) {
        when(grants.count()).thenReturn(count);
        try (var context = context(Map.of(SWITCH, value))) {
            context.refresh();
            assertEquals(1, logs.list.size());
            var warning = logs.list.get(0);
            assertEquals(Level.WARN, warning.getLevel());
            assertEquals("OGC publication is enabled while " + count + " spatial access grants exist. "
                    + "OGC services do not enforce spatial access grants.", warning.getFormattedMessage());
            assertArrayEquals(new Object[]{count}, warning.getArgumentArray());
            assertNull(warning.getThrowableProxy());
            verify(grants).count();
            verifyNoMoreInteractions(grants);
        }
    }

    @Test
    void activePublicationWithoutGrantsDoesNotWarn() {
        try (var context = context(Map.of(SWITCH, "true"))) {
            context.refresh();
            assertTrue(logs.list.isEmpty());
            verify(grants).count();
            verifyNoMoreInteractions(grants);
        }
    }

    @ParameterizedTest
    @CsvSource({"false", "false;", "true;", "invalid"})
    void inactivePublicationDoesNotReadGrantsOrWarn(String value) {
        try (var context = context(Map.of(SWITCH, value))) {
            context.refresh();
            assertTrue(logs.list.isEmpty());
            verifyNoInteractions(grants);
        }
    }

    @Test
    void missingSwitchDefaultsToInactive() {
        try (var context = context(Map.of())) {
            context.refresh();
            assertTrue(logs.list.isEmpty());
            verifyNoInteractions(grants);
        }
    }

    @Test
    void childRefreshDoesNotTriggerParentCheckAgain() {
        when(grants.count()).thenReturn(2L);
        try (var parent = context(Map.of(SWITCH, "true"));
             var child = new AnnotationConfigApplicationContext()) {
            parent.refresh();
            child.setParent(parent);
            child.refresh();
            parent.publishEvent(new ContextRefreshedEvent(parent));
            assertEquals(1, logs.list.size());
            verify(grants).count();
            verifyNoMoreInteractions(grants);
        }
    }

    @ParameterizedTest
    @CsvSource({"application.properties,absent", "application.properties,true",
            "application-docker.properties,absent", "application-docker.properties,false",
            "application-docker.properties,true"})
    void shippedConfigurationKeepsPublicationInactive(String resource, String publicationOverride) throws Exception {
        String value = publicationProperty(resource);
        // The shipped semicolon is literal. Even ENABLE_OGC_PUBLISHMENT=true
        // resolves to true; and Boolean.parseBoolean remains false. Do not fix it here.
        assertEquals(resource.equals("application.properties") ? "false;"
                : "${ENABLE_OGC_PUBLISHMENT:false};", value);
        try (var context = context(publicationOverride.equals("absent") ? Map.of(SWITCH, value)
                : Map.of(SWITCH, value, "ENABLE_OGC_PUBLISHMENT", publicationOverride))) {
            assertFalse(Boolean.parseBoolean(context.getEnvironment().getProperty(SWITCH)));
            context.refresh();
            assertTrue(logs.list.isEmpty());
            verifyNoInteractions(grants);
        }
        // No warning is evidence only about this switch, never about existing OGC layers.
    }

    private AnnotationConfigApplicationContext context(Map<String, Object> properties) {
        var context = new AnnotationConfigApplicationContext();
        // Make default/placeholder checks independent of developer environment variables.
        context.getEnvironment().getPropertySources().remove("systemProperties");
        context.getEnvironment().getPropertySources().remove("systemEnvironment");
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("ogc-test", properties));
        context.registerBean(SpatialAccessGrantRepository.class, () -> grants);
        context.register(OgcGrantStartupCheck.class);
        return context;
    }

    private String publicationProperty(String resource) throws Exception {
        // Read only the relevant property, without loading unrelated connection settings.
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                getClass().getClassLoader().getResourceAsStream(resource)), StandardCharsets.UTF_8))) {
            String line = reader.lines().filter(candidate -> candidate.startsWith(SWITCH + " ")
                    || candidate.startsWith(SWITCH + "=")).findFirst().orElseThrow();
            var properties = new Properties();
            properties.load(new java.io.StringReader(line));
            return properties.getProperty(SWITCH);
        }
    }
}
