package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Carries the choices of a player over when files of the modpack get a new name. Runs before the game reads them:
 * <ul>
 *   <li><b>Resource packs:</b> the game (options.txt) and Packed Packs' profiles remember a pack by its file name. The
 *       old name is replaced only when the pack with the new name is in the resourcepacks folder.</li>
 *   <li><b>Key binding profile:</b> Multi Key Bindings would take the first profile of its list when the active one is
 *       gone. When the pack's old profile is gone and the new one is there, the new one is made active. An old profile
 *       that is still there stays active: it can hold the player's own keys.</li>
 * </ul>
 * A file without an old name is not written.
 */
public final class OldPackNames {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    private static final Map<String, String> RESOURCE_PACKS = new LinkedHashMap<>();
    private static final String OLD_KEYS = "Vanilla_Finest";
    private static final String NEW_KEYS = "Modpack_Default";

    static {
        RESOURCE_PACKS.put("Vanilla Finest.zip", "Vanilla Tweaks.zip");
        RESOURCE_PACKS.put("Vanilla Finest Bare Bones.zip", "Vanilla Tweaks Bare Bones.zip");
        RESOURCE_PACKS.put("Vanilla Finest Atmosphere.zip", "Atmosphere.zip");
    }

    private OldPackNames() {}

    public static void replace(Path game, Path config) {
        Map<String, String> packs = new LinkedHashMap<>();
        RESOURCE_PACKS.forEach((old, now) -> {
            if (Files.isRegularFile(game.resolve("resourcepacks").resolve(now))) {
                packs.put("\"file/" + old + "\"", "\"file/" + now + "\"");
            }
        });
        if (!packs.isEmpty()) {
            replace(game.resolve("options.txt"), packs);
            replaceAll(config.resolve("packed_packs/profiles/resourcepacks"), packs);
        }
        Path keys = config.resolve("multi-key-bindings");
        Path profiles = keys.resolve("profiles");
        if (!Files.exists(profiles.resolve(OLD_KEYS + ".json")) && Files.isRegularFile(profiles.resolve(NEW_KEYS + ".json"))) {
            replace(keys.resolve("config.json"), Map.of("\"" + OLD_KEYS + "\"", "\"" + NEW_KEYS + "\""));
        }
    }

    private static void replaceAll(Path folder, Map<String, String> names) {
        if (!Files.isDirectory(folder)) return;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) replace(file, names);
        } catch (IOException e) {
            LOGGER.warn("Old pack names: could not read {} ({})", folder, e.toString());
        }
    }

    private static void replace(Path file, Map<String, String> names) {
        if (!Files.isRegularFile(file)) return;
        try {
            // Latin 1 keeps every byte as it is, whatever the file's encoding
            String text = Files.readString(file, StandardCharsets.ISO_8859_1);
            String changed = text;
            for (Map.Entry<String, String> name : names.entrySet()) changed = changed.replace(name.getKey(), name.getValue());
            if (changed.equals(text)) return;
            Path temp = file.resolveSibling(file.getFileName() + ".modpack-setup.tmp");
            Files.writeString(temp, changed, StandardCharsets.ISO_8859_1);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Old pack names replaced in {}", file.getFileName());
        } catch (IOException | SecurityException e) {
            LOGGER.warn("Old pack names: could not change {} ({})", file, e.toString());
        }
    }
}
