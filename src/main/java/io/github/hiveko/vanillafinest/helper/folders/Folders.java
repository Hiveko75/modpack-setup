package io.github.hiveko.vanillafinest.helper.folders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.hiveko.vanillafinest.helper.HelperSettings;
import io.github.hiveko.vanillafinest.helper.JsonSettings;
import io.github.hiveko.vanillafinest.helper.ModuleCheck;
import io.github.hiveko.vanillafinest.helper.ResourcePackUpdate;
import io.github.hiveko.vanillafinest.helper.homefolders.HomeFolders;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Folders module: two more folders the helper sets, from config/modpack-setup.properties and
 * Axiom's own settings (the setup screen will set them too; the helper has no separate settings screen).
 * <ul>
 *   <li>{@link #FLASHBACK}: where Flashback saves and lists replays. Flashback has no setting for it, so
 *       the helper redirects it (FlashbackMixin); the value is one line in
 *       config/modpack-setup.properties. Not used when Flashback Settings is installed, which has
 *       its own setting for this.</li>
 *   <li>{@link #AXIOM}: Axiom's blueprint folder. Axiom has its own setting for it ("customPath" in the
 *       "blueprint" part of config/axiom/axiom.json, read once at start-up; the folder must exist), so the
 *       helper only writes that setting. Axiom's main class is loaded by its own mixin plugin before other
 *       mods' mixins are prepared, so it cannot be changed with a mixin (1.1.0 crashed trying).</li>
 *   <li>{@link #SCREENSHOTS}: where screenshots are saved, and the folder Essential's Screenshot Manager
 *       shows, when Screenshot Gallery is not installed (the Essential edition; with Screenshot Gallery its
 *       own setting is used). The game and Essential have no setting for it, so the helper redirects both
 *       (ScreenshotFolderMixin in every version, module key {@code minecraft.screenshots};
 *       EssentialScreenshotFolderMixin on 26.3, module key {@code essential}).</li>
 * </ul>
 * An empty value means the mod's own folder in the instance; any other value is used as the folder.
 * The Home folders module sets them to the shared Minecraft folder once.
 */
public final class Folders {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");

    public enum Folder {
        FLASHBACK("folder.flashback.replays", "flashback", "Flashback replays", "flashback/replays"),
        AXIOM("folder.axiom.blueprints", "axiom", "Axiom blueprints", "axiom/blueprints"),
        SCREENSHOTS("folder.screenshots", "minecraft.screenshots", "Screenshots", "screenshots");

        public final String key;
        public final String module;
        public final String title;
        public final String sharedSubfolder;

        Folder(String key, String module, String title, String sharedSubfolder) {
            this.key = key;
            this.module = module;
            this.title = title;
            this.sharedSubfolder = sharedSubfolder;
        }

        /** True when the helper redirects this folder in this game (mod installed, version checked). */
        public boolean active() {
            if (!ModuleCheck.inThisVersion(module) || !ModuleCheck.matches(module)) return false;
            if (this == SCREENSHOTS) return !FabricLoader.getInstance().isModLoaded("screenshotgallery");
            return this != FLASHBACK || !FabricLoader.getInstance().isModLoaded("flashback-settings");
        }

        /** The folder in the shared Minecraft folder, or null when there is no Minecraft folder. */
        public Path shared() {
            Path home = HomeFolders.minecraftFolder();
            if (home == null) return null;
            Path folder = home;
            for (String part : sharedSubfolder.split("/")) folder = folder.resolve(part);
            return folder;
        }
    }

    public static final Folder FLASHBACK = Folder.FLASHBACK;
    public static final Folder AXIOM = Folder.AXIOM;
    public static final Folder SCREENSHOTS = Folder.SCREENSHOTS;
    /** Settings without a value ({@code null}) are written too; Gson leaves them out otherwise. */
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();

    private Folders() {}

    /** The setting as written: an absolute path, or "" for the mod's own folder. */
    public static String value(Folder folder) {
        if (folder == AXIOM) return axiomCustomPath();
        return HelperSettings.get(folder.key, "").trim();
    }

    /**
     * The setting the mod uses right now, for the setup screen (the game is running then). For Axiom this
     * is the value in Axiom's settings in memory, so a change made in Axiom's own screen that Axiom has not
     * written to axiom.json yet is seen too; the file when Axiom's settings cannot be read. Not for use
     * before the game has started (it touches Axiom's main class).
     */
    public static String current(Folder folder) {
        if (folder == AXIOM) {
            String live = axiomLiveCustomPath();
            if (live != null) return live.trim();
        }
        return value(folder);
    }

    /** False when the setting could not be changed (the log says why). */
    public static boolean set(Folder folder, String value) {
        String text = value == null ? "" : value.trim();
        if (folder == AXIOM) return setAxiomCustomPath(text);
        return HelperSettings.setIfSaved(folder.key, text);
    }

    // ---- Axiom: its own "blueprint.customPath" setting in config/axiom/axiom.json ----

    private static Path axiomConfig() {
        return FabricLoader.getInstance().getConfigDir().resolve("axiom").resolve("axiom.json");
    }

    private static Path axiomDefault() {
        return FabricLoader.getInstance().getConfigDir().resolve("modpack_defaults").resolve("config")
                .resolve("axiom").resolve("axiom.json");
    }

    /** axiom.json, or the modpack's default for it when the instance has none yet; null when unreadable. */
    private static JsonObject readAxiomConfig() {
        Path file = axiomConfig();
        if (ResourcePackUpdate.absent(file)) {
            file = axiomDefault();
            if (ResourcePackUpdate.absent(file)) return new JsonObject();
        }
        try {
            return asObject(JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)));
        } catch (IOException | JsonParseException | IllegalStateException e) {
            LOGGER.warn("Axiom blueprints: {} is not readable ({}); left as it is", file, e.toString());
            return null;
        }
    }

    private static String axiomCustomPath() {
        JsonObject json = readAxiomConfig();
        if (json == null) return "";
        JsonElement part = json.get("blueprint");
        if (part == null || !part.isJsonObject()) return "";
        JsonElement path = part.getAsJsonObject().get("customPath");
        return path != null && path.isJsonPrimitive() ? path.getAsString().trim() : "";
    }

    /** Axiom's blueprint folder setting in memory, or null when Axiom is not running or is different. */
    private static String axiomLiveCustomPath() {
        if (!FabricLoader.getInstance().isModLoaded("axiom")) return null;
        try {
            Class<?> axiom = Class.forName("com.moulberry.axiom.Axiom", false, Folders.class.getClassLoader());
            Object config = axiom.getField("configuration").get(null);
            if (config == null) return null;
            Object settings = config.getClass().getField("blueprint").get(config);
            Object path = settings.getClass().getField("customPath").get(settings);
            return path instanceof String text ? text : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    /** What the Home folders module's automatic step came to. */
    public enum Seeded {
        /** The setting was not set and names the folder now. */
        SET,
        /** The setting is the player's choice and stays. */
        KEPT,
        /**
         * Nothing changed: the file could not be read, has something unexpected in it, or could not be written; or the step
         * is not open any more.
         */
        PENDING
    }

    /** What axiom.json says about the blueprint folder. */
    private enum AxiomSetting { EMPTY, FOLDER, UNKNOWN }

    /**
     * Sets Axiom's blueprint folder for the Home folders module, only when it is not set; {@link #set} is for what the
     * player chooses. A file that cannot be read, or with another kind of value in that place, does not count as not
     * set. The file is replaced only while it still has the text this was decided on; when it has changed, it is looked
     * at again. When it is a link that leads somewhere else meanwhile, the step stays open.
     *
     * @param open whether the step is still to be done; asked before each try and once more right before the file is replaced
     */
    public static Seeded seedAxiom(String folder, BooleanSupplier open) {
        Path file = axiomConfig();
        try {
            Path target = ResourcePackUpdate.target(file);
            for (int attempt = 0; attempt < 3; attempt++) {
                if (!open.getAsBoolean()) return Seeded.PENDING;
                String text = axiomText(target);
                JsonObject json = text == null ? readAxiomConfig() : asObject(JsonParser.parseString(text));
                AxiomSetting now = axiomSetting(json);
                if (!ResourcePackUpdate.leadsTo(file, target)) return axiomMoved(file, target);
                if (now == AxiomSetting.UNKNOWN) {
                    LOGGER.warn("Axiom blueprints: the folder setting in {} is not readable; left as it is", file);
                    return Seeded.PENDING;
                }
                if (now == AxiomSetting.FOLDER) return Seeded.KEPT;
                if (!createFolder(folder)) return Seeded.PENDING;
                putCustomPath(json, folder);
                boolean replaced = ResourcePackUpdate.replace(target, GSON.toJson(json) + "\n",
                        () -> ResourcePackUpdate.leadsTo(file, target) && axiomTextIs(target, text) && open.getAsBoolean());
                if (!ResourcePackUpdate.leadsTo(file, target)) return axiomMoved(file, target);
                if (replaced) {
                    setLiveCustomPath(folder);
                    return Seeded.SET;
                }
            }
            LOGGER.warn("Axiom blueprints: something else keeps changing {}; left as it is", file);
        } catch (IOException | JsonParseException | IllegalStateException e) {
            LOGGER.warn("Axiom blueprints: {} could not be read or written ({}); left as it is", file, e.toString());
        }
        return Seeded.PENDING;
    }

    private static Seeded axiomMoved(Path file, Path target) {
        LOGGER.warn("Axiom blueprints: {} no longer leads to {}; tried again at the next start", file, target);
        return Seeded.PENDING;
    }

    /** The text of the instance's own axiom.json; null only when it is certain that there is none. */
    private static String axiomText(Path file) throws IOException {
        return ResourcePackUpdate.absent(file) ? null : Files.readString(file, StandardCharsets.UTF_8);
    }

    private static boolean axiomTextIs(Path file, String text) {
        try {
            return Objects.equals(axiomText(file), text);
        } catch (IOException e) {
            return false;
        }
    }

    private static JsonObject asObject(JsonElement json) {
        return json.isJsonObject() ? json.getAsJsonObject() : null;
    }

    private static AxiomSetting axiomSetting(JsonObject json) {
        if (json == null) return AxiomSetting.UNKNOWN;
        JsonElement part = json.get("blueprint");
        if (part == null) return AxiomSetting.EMPTY;
        if (!part.isJsonObject()) return AxiomSetting.UNKNOWN;
        JsonElement path = part.getAsJsonObject().get("customPath");
        if (path == null) return AxiomSetting.EMPTY;
        if (!path.isJsonPrimitive() || !path.getAsJsonPrimitive().isString()) return AxiomSetting.UNKNOWN;
        return path.getAsString().isBlank() ? AxiomSetting.EMPTY : AxiomSetting.FOLDER;
    }

    /** Axiom's blueprint folder in axiom.json, "" for none; nothing when the file cannot be read or has something else there. */
    public static Optional<String> axiomSaved() {
        JsonObject json = readAxiomConfig();
        return switch (axiomSetting(json)) {
            case EMPTY -> Optional.of("");
            case FOLDER -> Optional.of(json.getAsJsonObject("blueprint").get("customPath").getAsString().trim());
            case UNKNOWN -> Optional.empty();
        };
    }

    /** Axiom only uses a folder that is there. */
    private static boolean createFolder(String folder) {
        try {
            Files.createDirectories(Paths.get(folder));
            return true;
        } catch (InvalidPathException | IOException | SecurityException e) {
            LOGGER.warn("Axiom blueprints: cannot create the folder \"{}\" ({}); not changed", folder, e.toString());
            return false;
        }
    }

    /** False, with nothing changed, when "blueprint" is something else than a group of settings. */
    private static boolean putCustomPath(JsonObject json, String text) {
        JsonElement part = json.get("blueprint");
        if (part != null && !part.isJsonObject()) return false;
        JsonObject blueprint = part == null ? new JsonObject() : part.getAsJsonObject();
        blueprint.addProperty("customPath", text);
        if (part == null) json.add("blueprint", blueprint);
        return true;
    }

    /**
     * What the player chose. Other settings that something else saves in axiom.json meanwhile are kept ({@link JsonSettings}).
     * Axiom's settings in memory only change once the file has the folder; when it could not be saved, the player can
     * choose again.
     */
    private static boolean setAxiomCustomPath(String text) {
        if (!text.isEmpty() && !createFolder(text)) return false;
        Path file = axiomConfig();
        try {
            if (!JsonSettings.change(file, axiomDefault(), json -> putCustomPath(json, text))) {
                LOGGER.warn("Axiom blueprints: \"blueprint\" in {} is not readable; left as it is", file);
                return false;
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Axiom blueprints: the folder could not be saved in {} ({})", file, e.toString());
            return false;
        }
        setLiveCustomPath(text);
        return true;
    }

    /**
     * When Axiom is already running, also changes its settings in memory, so it does not write the old value back when
     * it saves its settings. The folder itself changes after a restart.
     */
    private static void setLiveCustomPath(String text) {
        try {
            Class<?> axiom = Class.forName("com.moulberry.axiom.Axiom", false, Folders.class.getClassLoader());
            Object config = axiom.getField("configuration").get(null);
            if (config != null) {
                Object settings = config.getClass().getField("blueprint").get(config);
                settings.getClass().getField("customPath").set(settings, text);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // Axiom not there or different: the file is enough.
        }
    }

    /** Flashback and screenshots: the folder to use instead of the own one, created if needed; null for the own one. */
    public static Path override(Folder folder) {
        String text = value(folder);
        if (text.isEmpty()) return null;
        try {
            Path path = Paths.get(text);
            if (!path.isAbsolute()) return null;
            Files.createDirectories(path);
            return path;
        } catch (InvalidPathException | IOException | SecurityException e) {
            LOGGER.warn("{}: cannot use the folder \"{}\" ({}); the mod's own folder is used", folder.title, text, e.toString());
            return null;
        }
    }
}
