package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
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
 * /). A path written by hand with single ones ({@code C:\Games\me}, or {@code \\server\share} for a folder setting) is
 * read as it was meant: see {@link #parse}.
 * A file that cannot be read at all is never written over, and an edit made by someone else at the same moment is kept:
 * see {@link #change}.
 */
public final class HelperSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    private static final String COMMENT = "Modpack Setup settings";
    private static Properties props;
    private static long loadedStamp = Long.MIN_VALUE;
    /** The file as it was read or written last; null without a file. */
    private static String loadedText;
    /** The file is there but could not be read: changes stay in memory, the file is left alone. */
    private static boolean unreadable = false;
    /** A line with a Windows path in single backslashes. The lines this class writes have the colon escaped as well. */
    private static final Pattern PLAIN_PATH = Pattern.compile("[^=:]*[=:]\\s*[A-Za-z]:\\\\(?!\\\\).*");
    /**
     * A folder setting with a network path in single backslashes ({@code \\server\share}). A value this class wrote is not
     * taken for one: after its first name come two backslashes, or one with a character code or an escaped sign.
     */
    private static final Pattern NETWORK_PATH = Pattern.compile(
            "\\s*folder\\.[^=:\\s]*\\s*[=:]\\s*\\\\\\\\[^\\\\]+\\\\(?![\\\\:=#!]|u[0-9a-fA-F]{4}).*");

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

    /**
     * True only when it is certain that this key is not set: neither in this game nor in the file as it is now. The file is
     * read each time, so a change by another game counts also when it left the size and the time of the file the same.
     */
    public static synchronized boolean missing(String key) {
        if (load().containsKey(key) || unreadable) return false;
        Path file = file();
        try {
            return ResourcePackUpdate.absent(file)
                    || !parse(Files.readString(file, StandardCharsets.ISO_8859_1)).containsKey(key);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Could not read {} again ({})", file, e.toString());
            return false;
        }
    }

    /** Sets a key and writes the file. When it cannot be written, the change counts until the game closes. */
    public static synchronized void set(String key, String value) {
        String text = value == null ? "" : value;
        if (!change(key, null, text)) load().setProperty(key, text);
    }

    /** Sets a key and writes the file; when it cannot be written, the key stays as it was and the answer is false. */
    public static synchronized boolean setIfSaved(String key, String value) {
        if (change(key, null, value == null ? "" : value)) return true;
        LOGGER.warn("{} is not changed: {} could not be read or written", key, file());
        return false;
    }

    /**
     * Sets a key only while it still has the value {@code expected} ("" also stands for a key that is not there), and writes
     * the file. False, with nothing changed, when it has another value by now or the file cannot be read or written.
     */
    public static synchronized boolean setIfStill(String key, String expected, String value) {
        return change(key, expected, value);
    }

    private static Properties load() {
        Path file = file();
        long stamp = stamp(file);
        if (props == null || stamp != loadedStamp) {
            Properties loaded = new Properties();
            loadedText = null;
            unreadable = false;
            if (Files.isRegularFile(file)) {
                try {
                    loadedText = Files.readString(file, StandardCharsets.ISO_8859_1);
                    loaded = parse(loadedText);
                } catch (IOException | IllegalArgumentException e) {
                    LOGGER.warn("Could not read {}; it is left as it is, and changes are not saved", file, e);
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
            boolean literal = PLAIN_PATH.matcher(line).matches() || NETWORK_PATH.matcher(line).matches()
                    || hasBrokenCode(line);
            out.append(literal ? line.replace("\\", "\\\\") : line).append('\n');
        }
        Properties loaded = new Properties();
        loaded.load(new StringReader(out.toString()));
        return loaded;
    }

    /** A backslash and a u that is no character code: Properties refuses the whole file for it. */
    private static boolean hasBrokenCode(String line) {
        // a backslash and the character after it belong together, so an escaped backslash is passed over whole
        for (int i = line.indexOf('\\'); i >= 0 && i + 1 < line.length(); i = line.indexOf('\\', i + 2)) {
            if (line.charAt(i + 1) == 'u' && !isCode(line, i + 2)) return true;
        }
        return false;
    }

    /** True for four hexadecimal digits from this position on. */
    private static boolean isCode(String line, int start) {
        return line.length() >= start + 4
                && line.substring(start, start + 4).chars().allMatch(c -> "0123456789abcdefABCDEF".indexOf(c) >= 0);
    }

    /**
     * Writes the file with this key changed. False, with nothing changed, when it could not be written or is left alone
     * because it could not be read. When the file is no longer the one that was read, it is read again and the key is
     * changed in that one, so an edit by hand or by a second game is not lost.
     *
     * @param expected the value the key must have for that, or null for any
     */
    private static boolean change(String key, String expected, String value) {
        Path file = file();
        for (int attempt = 0; attempt < 3; attempt++) {
            Properties now = new Properties();
            now.putAll(load());
            if (unreadable || expected != null && !expected.equals(now.getProperty(key, ""))) return false;
            now.setProperty(key, value);
            try {
                StringWriter out = new StringWriter();
                now.store(out, COMMENT);
                String text = ascii(out.toString());
                if (ResourcePackUpdate.write(file, text, () -> asLoaded(file))) {
                    props = now;
                    loadedText = text;
                    loadedStamp = stamp(file);
                    return true;
                }
            } catch (IOException e) {
                LOGGER.warn("Could not write {}", file, e);
                return false;
            }
            loadedStamp = Long.MIN_VALUE; // read it again
        }
        LOGGER.warn("Could not write {}: something else keeps changing it", file);
        return false;
    }

    /** True when the file still has the text that was read or written last. */
    private static boolean asLoaded(Path file) {
        try {
            String text = Files.exists(file) ? Files.readString(file, StandardCharsets.ISO_8859_1) : null;
            return Objects.equals(text, loadedText);
        } catch (IOException e) {
            return false;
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
