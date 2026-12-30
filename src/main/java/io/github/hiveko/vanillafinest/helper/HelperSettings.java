package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The helper's own settings, in config/modpack-setup.properties. One file for all modules:
 * every write keeps the keys of the other modules. The file is read again when it changed on disk, so
 * an edit by hand counts without a restart where the module reads its setting each time.
 *
 * <p>In this file format a backslash starts an escape, so a Windows path has to be written with two of them (or with
 * /). A path written by hand with single ones ({@code C:\Games\me}) is read as it was meant: see {@link #parse}.
 * A file that cannot be read at all is never written over.
 */
public final class HelperSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    private static final String COMMENT = "Modpack Setup settings";
    private static Properties props;
    private static long loadedStamp = Long.MIN_VALUE;
    /** The file is there but could not be read: changes stay in memory, the file is left alone. */
    private static boolean unreadable;
    /** A line with a Windows path in single backslashes. The lines this class writes have the colon escaped as well. */
    private static final Pattern PLAIN_PATH = Pattern.compile("[^=:]*[=:]\\s*[A-Za-z]:\\\\(?!\\\\).*");
    /** A backslash and a u that is no character code: Properties refuses the whole file for it. */
    private static final Pattern BROKEN_CODE = Pattern.compile("(?<!\\\\)(?:\\\\\\\\)*\\\\u(?![0-9a-fA-F]{4})");

    static {
        OldFiles.takeOver(FabricLoader.getInstance().getConfigDir(), LOGGER);
    }

    private HelperSettings() {}

    /** Takes over the files of the mod's old name (by loading this class); before anything is written under the new one. */
    public static void takeOverOldFiles() {}

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("modpack-setup.properties");
    }

    /** The value of a key, or the fallback when the key is not in the file. */
    public static synchronized String get(String key, String fallback) {
        return load().getProperty(key, fallback);
    }

    /** True when the key is in the file (even with an empty value). */
    public static synchronized boolean has(String key) {
        return load().containsKey(key);
    }

    /** Sets a key and writes the file. */
    public static synchronized void set(String key, String value) {
        load().setProperty(key, value == null ? "" : value);
        save();
    }

    private static Properties load() {
        Path file = file();
        long stamp = stamp(file);
        if (props == null || stamp != loadedStamp) {
            Properties loaded = new Properties();
            unreadable = false;
            if (Files.isRegularFile(file)) {
                try {
                    loaded = parse(Files.readString(file, StandardCharsets.ISO_8859_1));
                } catch (IOException | IllegalArgumentException e) {
                    LOGGER.warn("Could not read {}; it is left as it is, and changes count until the game closes", file, e);
                    unreadable = true;
                    if (props != null) loaded = props;
                }
            }
            props = loaded;
            loadedStamp = stamp;
        }
        return props;
    }

    /** The settings in the text of a properties file; lines with a path in single backslashes are taken literally. */
    static Properties parse(String text) throws IOException {
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (String line : text.split("\r\n|\r|\n", -1)) {
            boolean literal = PLAIN_PATH.matcher(line).matches() || BROKEN_CODE.matcher(line).find();
            out.append(literal ? line.replace("\\", "\\\\") : line).append('\n');
        }
        Properties loaded = new Properties();
        loaded.load(new StringReader(out.toString()));
        return loaded;
    }

    private static void save() {
        if (unreadable) return;
        Path file = file();
        try {
            StringWriter out = new StringWriter();
            props.store(out, COMMENT);
            ResourcePackUpdate.write(file, ascii(out.toString()));
            loadedStamp = stamp(file);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file, e);
        }
    }

    /** Characters outside ASCII as codes, as Properties writes them into a stream. */
    private static String ascii(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c < 0x80) out.append(c); else out.append(String.format("\\u%04X", (int) c));
        }
        return out.toString();
    }

    private static long stamp(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.getLastModifiedTime(file).toMillis() ^ (Files.size(file) << 40) : -1;
        } catch (IOException e) {
            return -1;
        }
    }
}
