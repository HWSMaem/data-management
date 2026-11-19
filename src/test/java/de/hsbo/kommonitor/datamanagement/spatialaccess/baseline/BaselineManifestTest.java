package de.hsbo.kommonitor.datamanagement.spatialaccess.baseline;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BaselineManifestTest {
    @Test void frozenReferencesBindAllRoutesAndRepairedRevision() throws Exception {
        var manifest = EndpointBaselineTest.JSON.readTree(Files.readString(EndpointBaselineTest.ROOT.resolve("manifest.json")));
        assertEquals("ea36030d1ca371f7e263a8701278a3ab611c1818", manifest.path("securityFix").asText());
        assertEquals("92673f649565b088ef66f99d82c0bf74a9663151", manifest.path("sourceRevision").asText());
        var routes = EndpointBaselineTest.endpoints();
        assertEquals(16, routes.stream().filter(e -> e.category().equals("feature") && e.template().contains("/indicators/")).count());
        assertEquals(16, routes.stream().filter(e -> e.category().equals("feature") && e.template().contains("/georesources/")).count());
        assertEquals(8, routes.stream().filter(e -> e.category().equals("feature") && e.template().contains("/spatial-units/")).count());
        assertEquals(sha256(EndpointBaselineTest.ROOT.resolve("endpoints.tsv")), manifest.path("matrixSha256").asText());
        assertEquals(420, manifest.path("responses").size());
        var covered = new HashSet<String>();
        var entries = manifest.path("responses").fields();
        while (entries.hasNext()) {
            var entry = entries.next();
            assertTrue(entry.getKey().matches("(true|false|null)-(reader|unrelated|groupless)-[0-9]{2}\\.json"));
            Path file = EndpointBaselineTest.ROOT.resolve("responses").resolve(entry.getKey());
            assertEquals(entry.getValue().asText(), sha256(file), file.toString());
            var response = EndpointBaselineTest.JSON.readTree(Files.readString(file));
            covered.add(response.path("route").asText());
        }
        assertEquals(new HashSet<>(routes.stream().map(EndpointBaselineTest.Endpoint::key).toList()), covered);
        try (var files = Files.list(EndpointBaselineTest.ROOT.resolve("responses"))) {
            assertEquals(420, files.filter(p -> p.toString().endsWith(".json")).count());
        }
    }

    static String sha256(Path path) throws Exception {
        byte[] bytes = Files.readAllBytes(path);
        String name = path.getFileName().toString();
        boolean responseJson = name.endsWith(".json") && path.getParent().endsWith("responses");
        boolean endpointMatrix = name.equals("endpoints.tsv");
        if (responseJson || endpointMatrix) {
            String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8)
                    .replace("\r\n", "\n").replace("\r", "\n");
            if (responseJson) {
                // The frozen recorder used Windows Jackson indentation plus an appended LF.
                // Reconstruct that exact representation on every checkout platform.
                boolean finalNewline = text.endsWith("\n");
                if (finalNewline) text = text.substring(0, text.length() - 1);
                text = text.replace("\n", "\r\n") + (finalNewline ? "\n" : "");
            } else {
                // The frozen TSV was written entirely with Windows line endings.
                text = text.replace("\n", "\r\n");
            }
            bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
