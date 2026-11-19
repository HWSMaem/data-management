package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Logging checks for its controller/manager/handler logger families. */
@Tag("requires-spatial-filters")
class RightsLoggingTest extends RightsSuiteSupport {
    static Stream<RightsMatrix.Endpoint> singlePaths() throws Exception {
        return RightsMatrix.endpoints().stream().filter(e -> e.feature() && e.single());
    }
    @ParameterizedTest(name = "payload-free INFO / {0}") @MethodSource("singlePaths")
    void businessIdsRecordIdsAndSqlRemainDebugOnly(RightsMatrix.Endpoint endpoint) throws Exception {
        reset("true"); standardGrants();
        String featureMarker = "rights-log-feature-probe";
        String recordMarker = "991234567";
        String path = endpoint.path("b3-population", "b3-geo-a", featureMarker, recordMarker);
        Map<Logger, Level> previous = new LinkedHashMap<>();
        ListAppender<ILoggingEvent> capture = new ListAppender<>(); capture.start();
        // EntitySecurityExpressionRoot is deliberately outside the tested logger set.
        for (String suffix : List.of("features.management.SpatialFeatureDatabaseHandler", "features.management.IndicatorDatabaseHandler",
                "api.impl.indicators.IndicatorsController", "api.impl.indicators.IndicatorsPublicController", "api.impl.indicators.IndicatorsManager",
                "api.impl.georesources.GeoresourcesController", "api.impl.georesources.GeorecourcesPublicController", "api.impl.georesources.GeoresourcesManager",
                "api.impl.spatialunits.SpatialUnitsController", "api.impl.spatialunits.SpatialUnitsPublicController", "api.impl.spatialunits.SpatialUnitsManager")) {
            Logger logger = (Logger) LoggerFactory.getLogger("de.hsbo.kommonitor.datamanagement." + suffix);
            previous.put(logger, logger.getLevel()); logger.addAppender(capture);
        }
        try {
            for (Level level : List.of(Level.INFO, Level.DEBUG)) {
                capture.list.clear(); previous.keySet().forEach(logger -> logger.setLevel(level));
                system.read(endpoint, path, RightsActor.groups("kommune_a"));
                for (ILoggingEvent event : capture.list) {
                    // Redaction changes INFO payload logs, not existing ERROR diagnostics.
                    if (event.getLevel() != Level.INFO) continue;
                    String message = event.getFormattedMessage();
                    assertFalse(message.contains(featureMarker), message);
                    assertFalse(message.contains(recordMarker), message);
                    assertFalse(message.matches("(?is).*\\bSELECT\\b.*\\bFROM\\b.*"), message);
                }
                if (level == Level.DEBUG) {
                    assertTrue(capture.list.stream().anyMatch(event -> event.getLevel() == Level.DEBUG
                            && event.getFormattedMessage().contains(featureMarker)), "The diagnostic must remain available on DEBUG");
                    if (endpoint.template().contains("{featureRecordId}"))
                        assertTrue(capture.list.stream().anyMatch(event -> event.getLevel() == Level.DEBUG
                                && event.getFormattedMessage().contains(recordMarker)), "Record diagnostic must remain available on DEBUG");
                }
            }
        } finally {
            previous.forEach((logger, level) -> { logger.detachAppender(capture); logger.setLevel(level); }); capture.stop();
        }
    }
}
