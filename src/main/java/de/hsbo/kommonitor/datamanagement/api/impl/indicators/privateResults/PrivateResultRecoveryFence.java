package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

/** A binding to the central operator's mounted fence observation. The operator
 * must retain exclusive control of normal writers for the entire operation. */
public final class PrivateResultRecoveryFence {
    private final Path proof;
    private final JsonNode observation;

    private PrivateResultRecoveryFence(Path proof, JsonNode observation) {
        this.proof = proof;
        this.observation = observation;
    }

    static PrivateResultRecoveryFence open(Path proof, Connection connection) {
        if (!proof.isAbsolute()) throw PrivateResultWire.error(409);
        var fence = new PrivateResultRecoveryFence(proof, readProof(proof));
        fence.verifyDatabase(connection);
        return fence;
    }

    void verifyDatabase(Connection connection) {
        try (var statement = connection.createStatement();
             var row = statement.executeQuery("SELECT current_database(),current_schema(),host(inet_server_addr()),inet_server_port()")) {
            if (!row.next()) throw PrivateResultWire.error(409);
            var observed = PrivateResultWire.JSON.createObjectNode();
            observed.put("name", row.getString(1));
            observed.put("schema", row.getString(2));
            observed.put("address", row.getString(3));
            observed.put("port", row.getInt(4));
            if (!observation.path("database").equals(observed)) throw PrivateResultWire.error(409);
        } catch (SQLException failure) {
            throw PrivateResultWire.error(503);
        }
    }

    private static JsonNode readProof(Path path) {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw PrivateResultWire.error(409);
        try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            var bytes = stream.readNBytes(8193);
            if (bytes.length > 8192) throw PrivateResultWire.error(409);
            var proof = PrivateResultWire.JSON.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .<JsonNode>readTree(bytes);
            requireFields(proof, Set.of("schemaVersion", "reservationId", "writerFenceDigest", "database"));
            if (!proof.path("schemaVersion").isInt() || proof.path("schemaVersion").intValue() != 1
                    || !text(proof, "reservationId").matches("[a-f0-9]{32}")
                    || !text(proof, "writerFenceDigest").matches("[a-f0-9]{64}")) throw PrivateResultWire.error(409);
            var db = proof.path("database");
            requireFields(db, Set.of("name", "schema", "address", "port"));
            for (var key : Set.of("name", "schema", "address")) text(db, key);
            var port = db.path("port");
            if (!port.isInt() || port.intValue() < 1 || port.intValue() > 65535) throw PrivateResultWire.error(409);
            return proof;
        } catch (IOException failure) {
            throw PrivateResultWire.error(409);
        }
    }

    static void requireFields(JsonNode node, Set<String> fields) {
        if (node == null || !node.isObject() || node.size() != fields.size() || fields.stream().anyMatch(key -> !node.has(key)))
            throw PrivateResultWire.error(409);
    }

    static String text(JsonNode node, String key) {
        var value = node.path(key);
        if (!value.isTextual() || value.textValue().isBlank()) throw PrivateResultWire.error(409);
        return value.textValue();
    }

    void requireCurrent() {
        if (!observation.equals(readProof(proof))) throw PrivateResultWire.error(409);
    }

    UUID ticket(String indicator, String spatial, UUID revision, long generation, String actor) {
        var binding = PrivateResultWire.JSON.createArrayNode();
        binding.add(observation).add(indicator).add(spatial).add(revision.toString()).add(generation).add(actor);
        var hash = ByteBuffer.wrap(HexFormat.of().parseHex(PrivateResultWire.digest(binding)));
        return new UUID(hash.getLong(), hash.getLong());
    }
}
