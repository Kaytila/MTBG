package net.ck.mtbg.backend.save;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * JSON codec for save snapshots only; does not capture or restore the live game.
 * Reference and gameplay validation must run separately before restoring a snapshot.
 */
public final class SaveGameJsonIO
{
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(JsonParser.Feature.AUTO_CLOSE_SOURCE)
            .build();

    private SaveGameJsonIO()
    {
    }

    public static String toJson(SaveGame save) throws IOException
    {
        requireSupportedVersion(Objects.requireNonNull(save, "save").schemaVersion());
        return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(save);
    }

    public static SaveGame fromJson(String json) throws IOException
    {
        return fromTree(MAPPER.readTree(Objects.requireNonNull(json, "json")));
    }

    /**
     * The caller retains ownership of the writer.
     */
    public static void write(SaveGame save, Writer writer) throws IOException
    {
        Objects.requireNonNull(writer, "writer").write(toJson(save));
    }

    /**
     * The caller retains ownership of the reader.
     */
    public static SaveGame read(Reader reader) throws IOException
    {
        return fromTree(MAPPER.readTree(Objects.requireNonNull(reader, "reader")));
    }

    /**
     * Writes directly to the requested path; atomic save replacement belongs to the save service.
     */
    public static void writeToFile(SaveGame save, Path path) throws IOException
    {
        String json = toJson(save);
        Files.writeString(path, json, StandardCharsets.UTF_8);
    }

    public static SaveGame readFromFile(Path path) throws IOException
    {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8))
        {
            return read(reader);
        }
    }

    private static SaveGame fromTree(JsonNode root) throws IOException
    {
        if (root == null || !root.isObject())
        {
            throw new IOException("Save game JSON must contain an object");
        }
        JsonNode version = root.get("schemaVersion");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToInt())
        {
            throw new IOException("Save game requires an integer schemaVersion");
        }
        requireSupportedVersion(version.intValue());
        return MAPPER.treeToValue(root, SaveGame.class);
    }

    private static void requireSupportedVersion(int version) throws IOException
    {
        if (version != SaveGame.CURRENT_SCHEMA_VERSION)
        {
            throw new IOException("Unsupported save game schema version: " + version);
        }
    }
}
