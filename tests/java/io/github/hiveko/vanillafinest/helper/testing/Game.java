package io.github.hiveko.vanillafinest.helper.testing;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.moulberry.axiom.Axiom;
import io.github.hiveko.vanillafinest.helper.HelperSettings;
import io.github.hiveko.vanillafinest.helper.homefolders.RealHome;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.mockito.Mockito;
import org.mockito.MockedStatic;

/**
 * An instance of the game for one test, in a temporary folder: Fabric Loader's answers, the mods that are installed, a home
 * folder of its own, and none of the values the classes kept from the test before.
 */
public final class Game implements AutoCloseable {
    static {
        // The game's libraries ask once which system they run on; that has to be the real one.
        org.lwjgl.system.Platform.get();
    }

    /** Everything of this test; removed at the end. */
    public final Path root;
    public final Path dir;
    public final Path config;
    public final Path home;
    private final Map<String, ModContainer> mods = new HashMap<>();
    private final Map<String, String> before = new HashMap<>();
    private final MockedStatic<FabricLoader> fabric;
    private final FabricLoader loader = mock(FabricLoader.class);

    public Game() {
        try {
            root = Files.createTempDirectory("modpack-setup-test").toRealPath();
            dir = Files.createDirectories(root.resolve("game"));
            config = Files.createDirectories(dir.resolve("config"));
            home = Files.createDirectories(root.resolve("home"));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        fabric = mockStatic(FabricLoader.class);
        fabric.when(FabricLoader::getInstance).thenReturn(loader);
        when(loader.getGameDir()).thenReturn(dir);
        when(loader.getConfigDir()).thenReturn(config);
        when(loader.isModLoaded(anyString())).thenAnswer(call -> mods.containsKey(call.<String>getArgument(0)));
        when(loader.getModContainer(anyString())).thenAnswer(call -> Optional.ofNullable(mods.get(call.<String>getArgument(0))));
        // The same on every computer: no test depends on the folders or the system of the one it runs on.
        system("Linux");
        property("user.home", home.toString());
        reset(RealHome.class, "found", null);
        Axiom.configuration = null;
        restart();
    }

    /** The next start of the game: the settings are read again. */
    public void restart() {
        reset(HelperSettings.class, "props", null);
        reset(HelperSettings.class, "loadedText", null);
        reset(HelperSettings.class, "loadedStamp", Long.MIN_VALUE);
        reset(HelperSettings.class, "unreadable", false);
    }

    /** What Java says the system is called ("Windows 11", "Mac OS X", "Linux"). */
    public Game system(String name) {
        property("os.name", name);
        return this;
    }

    private void property(String key, String value) {
        before.putIfAbsent(key, System.getProperty(key));
        System.setProperty(key, value);
    }

    public Game mod(String id, String version) {
        ModContainer mod = mock(ModContainer.class, Mockito.RETURNS_DEEP_STUBS);
        when(mod.getMetadata().getVersion().getFriendlyString()).thenReturn(version);
        when(mod.getMetadata().getName()).thenReturn("The " + id + " mod");
        mods.put(id, mod);
        return this;
    }

    /** From now on, {@code step} runs before each access of a file in this game's folders. */
    public Game during(StagedDisk.Step step) {
        when(loader.getGameDir()).thenReturn(StagedDisk.on(dir, step));
        when(loader.getConfigDir()).thenReturn(StagedDisk.on(config, step));
        return this;
    }

    /** The files are accessed the ordinary way again. */
    public Game undisturbed() {
        when(loader.getGameDir()).thenReturn(dir);
        when(loader.getConfigDir()).thenReturn(config);
        return this;
    }

    /** The launcher's Minecraft folder of this computer. */
    public Path minecraft() {
        return home.resolve(".minecraft");
    }

    public Path settings() {
        return config.resolve("modpack-setup.properties");
    }

    /** A key as it stands in the settings file, "" without it. */
    public String setting(String key) {
        Properties all = new Properties();
        try {
            if (Files.exists(settings())) all.load(new StringReader(Files.readString(settings(), StandardCharsets.ISO_8859_1)));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return all.getProperty(key, "");
    }

    public static Path write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            return Files.writeString(file, text);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    public static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** A version of this mod that the module was made for, from the list in this version's jar. */
    public static String testedVersion(String module) {
        Properties all = new Properties();
        try (InputStream in = Game.class.getResourceAsStream("/modpack-setup.modules.properties")) {
            all.load(in);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return all.getProperty(module).split(",")[0].replace("*", "0");
    }

    public static JsonObject json(Path file) {
        return JsonParser.parseString(read(file)).getAsJsonObject();
    }

    /** The names in a folder, sorted; none when it is not there. */
    public static List<String> names(Path folder) {
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** A value that a class keeps for as long as the game runs. */
    public static void reset(Class<?> owner, String name, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public void close() throws IOException {
        fabric.close();
        before.forEach((key, value) -> {
            if (value == null) System.clearProperty(key); else System.setProperty(key, value);
        });
        remove(root);
    }

    /** Links are removed, not followed. */
    private static void remove(Path path) throws IOException {
        if (!Links.is(path)) {
            for (String name : names(path)) remove(path.resolve(name));
            path.toFile().setWritable(true);
        }
        Files.delete(path);
    }
}
