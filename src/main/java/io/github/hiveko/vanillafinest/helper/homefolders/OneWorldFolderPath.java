package io.github.hiveko.vanillafinest.helper.homefolders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * One World Folder shows the worlds of the launcher's Minecraft folder, which it looks for under Java's home folder.
 * When the launcher has moved that home folder ({@link RealHome}), its search ends in a folder that does not exist
 * and its button only opens "Cannot find custom saves location".
 *
 * <p>In that case its own setting for the worlds folder ({@value #KEY} in
 * {@code config/oneworldfolder/oneworldfolder.json}) gets the real folder, {@code <Minecraft folder>/saves}. That
 * happens only while the setting is not there or still says {@value #AUTOMATIC}; a folder the player wrote is never
 * touched. Nothing is written when the home folder was not moved, when the launcher's Minecraft folder does not
 * exist, or when the settings file cannot be read. It runs before One World Folder reads the file (preLaunch).
 */
final class OneWorldFolderPath {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    static final String KEY = "external_saves_directory";
    static final String AUTOMATIC = "--auto-detect";
    /** Settings without a value ({@code null}) are written too; Gson leaves them out otherwise. */
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();

    private OneWorldFolderPath() {}

    /**
     * @param config          the instance's config folder
     * @param moved           whether the launcher moved the home folder ({@link RealHome#redirected()})
     * @param minecraftFolder the launcher's Minecraft folder under the real home folder, or null
     * @return true when the setting was written
     */
    static boolean run(Path config, boolean moved, Path minecraftFolder) {
        if (!moved || minecraftFolder == null || !Files.isDirectory(minecraftFolder)) return false;
        Path file = config.resolve("oneworldfolder").resolve("oneworldfolder.json");
        try {
            JsonObject json = new JsonObject();
            if (Files.exists(file)) {
                JsonElement read = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (!read.isJsonObject()) return false;
                json = read.getAsJsonObject();
            }
            JsonElement value = json.get(KEY);
            if (value != null && !value.isJsonNull()) {
                if (!value.isJsonPrimitive()) return false;
                String text = value.getAsString().trim();
                if (!text.isEmpty() && !text.equals(AUTOMATIC)) return false;
            }
            Path worlds = minecraftFolder.resolve("saves");
            JsonObject out = new JsonObject();
            out.addProperty(KEY, worlds.toString());
            for (var entry : json.entrySet()) {
                if (!entry.getKey().equals(KEY)) out.add(entry.getKey(), entry.getValue());
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(out) + "\n", StandardCharsets.UTF_8);
            LOGGER.info("The launcher moved the game's home folder, so One World Folder's worlds folder is set to {}", worlds);
            return true;
        } catch (IOException | JsonParseException | IllegalStateException | SecurityException e) {
            LOGGER.warn("One World Folder's settings ({}) could not be read or written; left as they are: {}", file, e.toString());
            return false;
        }
    }
}
