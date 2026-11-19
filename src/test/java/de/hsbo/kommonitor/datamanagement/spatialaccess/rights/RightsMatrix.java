package de.hsbo.kommonitor.datamanagement.spatialaccess.rights;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The existing fixture matrix is the inventory, never a second manually maintained route list. */
public final class RightsMatrix {
    public static final Path ROOT = Path.of("src/test/resources/spatialaccess/baseline");
    public static final ObjectMapper JSON = new ObjectMapper();
    private RightsMatrix() { }

    public record Endpoint(int index, String category, String method, String template, String rights) {
        public boolean feature() { return category.equals("feature"); }
        public boolean publicRoute() { return template.contains("/public/"); }
        public boolean single() { return template.contains("/singleFeature/"); }
        public boolean export() { return template.endsWith("/export"); }
        public String key() { return method + " " + template; }
        public String path() {
            return path("b3-population", "b3-geo-a", rights.equals("Georessource") ? "inside-sr1" : "SR1", "1");
        }
        public String path(String indicator, String geo, String feature, String record) {
            return template.replace("{indicatorId}", indicator).replace("{spatialUnitId}", "b3-circle")
                    .replace("{georesourceId}", geo).replace("{hierarchyId}", "b3-hierarchy")
                    .replace("{year}", "2024").replace("{month}", "1").replace("{day}", "1")
                    .replace("{featureId}", feature).replace("{featureRecordId}", record);
        }
        @Override public String toString() { return index + " / " + key(); }
    }

    public static List<Endpoint> endpoints() throws Exception {
        List<String> lines = Files.readAllLines(ROOT.resolve("endpoints.tsv"));
        var result = new java.util.ArrayList<Endpoint>();
        for (int i = 1; i < lines.size(); i++) {
            String[] fields = lines.get(i).split("\t");
            result.add(new Endpoint(i - 1, fields[0], fields[1], fields[2], fields[3]));
        }
        return List.copyOf(result);
    }

    public static JsonNode reference(String flag, String actor, Endpoint endpoint) throws Exception {
        return JSON.readTree(Files.readString(ROOT.resolve("responses")
                .resolve(flag + "-" + actor + "-" + String.format("%02d", endpoint.index()) + ".json")));
    }
}
