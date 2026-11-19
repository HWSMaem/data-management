package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

/** Task 5.3, one observed full-read sample per resource, no performance SLA invented. */
class FiveHundredIdsRightsTest extends RightsSuiteSupport {
    @Test void fullDatasetsWithFiveHundredReleasedIds() throws Exception {
        reset("false");
        try (var c = probe.database().connection(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            s.executeUpdate("""
                INSERT INTO b3_circle_features ("ID","NAME","validStartDate",geometry)
                SELECT 'load-' || lpad(i::text,4,'0'), 'Load ' || i, DATE '2020-01-01',
                    ST_MakeEnvelope(10+i*0.002,51,10+i*0.002+0.001,51.001,4326)
                FROM generate_series(1,1000) i
                """);
            s.executeUpdate("""
                INSERT INTO "b3_population_VALUES" ("ID","DATE_2021-01-01","DATE_2024-01-01")
                SELECT 'load-' || lpad(i::text,4,'0'),i,i+1 FROM generate_series(1,1000) i
                """);
            s.executeUpdate("""
                INSERT INTO b3_geo_a ("ID","validStartDate",geometry)
                SELECT 'load-' || lpad(i::text,4,'0'), DATE '2020-01-01',
                    ST_SetSRID(ST_Point(10+i*0.002+0.0005,51.0005),4326)
                FROM generate_series(1,1000) i
                """);
            c.commit();
        }
        Set<String> expected = IntStream.rangeClosed(1,500).mapToObj(i -> "load-" + String.format("%04d",i))
                .collect(Collectors.toUnmodifiableSet());
        var endpoints = RightsMatrix.endpoints().stream().filter(e -> List.of(0,16,32).contains(e.index())).toList();
        assertEquals(3, endpoints.size());
        var actor = RightsActor.groups("kommune_a");
        for (var endpoint : endpoints) {
            var control = read(endpoint,actor);
            assertEquals(200,control.path("status").asInt());
            assertEquals(1004,RightsOracle.ids(control.path("body")).size(),endpoint.key());
        }
        long createStart = System.nanoTime();
        create("kommune_a",expected.stream().sorted().toList(),List.of("b3-geo-a"));
        double createMs = (System.nanoTime()-createStart)/1_000_000.0;
        var evidence = RightsMatrix.JSON.createObjectNode();
        evidence.put("java",System.getProperty("java.runtime.version"));
        evidence.put("os",System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        evidence.put("availableProcessors",Runtime.getRuntime().availableProcessors());
        evidence.put("maxHeapBytes",Runtime.getRuntime().maxMemory());
        evidence.put("sourceIdsPerResource",1004).put("releasedIds",500).put("grantCreateMs",createMs);
        evidence.put("measurement","One full HTTP read per resource after untimed unrestricted control; includes response decoding and assertions only after timer");
        var samples = evidence.putArray("reads");
        for (var endpoint : endpoints) {
            long start = System.nanoTime();
            var actual = read(endpoint,actor);
            double millis = (System.nanoTime()-start)/1_000_000.0;
            assertEquals(200,actual.path("status").asInt(),endpoint.key());
            assertEquals(expected,RightsOracle.ids(actual.path("body")),endpoint.key());
            samples.addObject().put("route",endpoint.key()).put("elapsedMs",millis).put("returnedIds",500);
        }
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/spatial-access-500-ids.json"),evidence.toPrettyString()+"\n");
        System.out.println("Rights integration 500 IDs " + evidence);
    }
}
