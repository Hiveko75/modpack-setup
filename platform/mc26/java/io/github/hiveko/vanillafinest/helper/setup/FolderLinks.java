package io.github.hiveko.vanillafinest.helper.setup;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

import io.github.hiveko.vanillafinest.helper.HelperSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * When a folder (screenshots, schematics, replays, blueprints) is moved out of the modpack, a shortcut to
 * the new place is left in the modpack's own folder, so a player who looks there still finds the files.
 *
 * <p>The shortcut is an ordinary file that opens the folder (Windows: .url, macOS: .webloc, Linux: .desktop),
 * not a folder link: removing the modpack then deletes only the shortcut and never anything in the folder it
 * points to. The file the helper made is remembered in its settings with the folder it leads to, so it is removed when the
 * folder changes again (also back to the modpack's own folder). A file of the player's with the same name is never
 * replaced, and only a file with exactly the content the helper gave it is removed. A file the player made with the very
 * same name and content in place of the helper's cannot be told from it.
 *
 * <p>In the settings, {@code made|name|address} stands for a shortcut that was made here. While one is being made or removed
 * it is {@code |time-code|name|address}, with a code of its own each time, so one game never finishes or clears what another
 * one began. Whatever goes wrong then, no file is taken for the helper's because of it. Neither do the notes of earlier
 * versions count: a name alone (before 30 December 2026) does not say what was in the file, and {@code name|address} (test
 * builds of that day) could also stand for a shortcut that was never finished. Such a shortcut stays.
 */
final class FolderLinks {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    /** Between the file name and the address in the settings; neither can have it ({@link #safe}). */
    private static final char SEPARATOR = '|';
    /** Starts the note of a finished shortcut. No earlier note starts like this: a file name there has an ending. */
    private static final String MADE = "made" + SEPARATOR;
    /** For so many seconds an unfinished note may belong to another game that is at it right now; then it is a leftover. */
    private static final long BUSY_SECONDS = 60;

    private FolderLinks() {}

    /** After {@code row} was changed to {@code value} ("" = the modpack's own folder). */
    static void update(FolderSetup.Row row, String value) {
        String key = "setup.folders.link." + row.name().toLowerCase(Locale.ROOT);
        Path own = FolderSetup.effective(row, "");
        String tracked = HelperSettings.get(key, "");
        if (!tracked.isEmpty() && !release(key, own, tracked)) return;
        String address = address(value);
        if (address == null || FolderSetup.same(own, Paths.get(value.trim()))) return;
        String name = safe(SetupTexts.format("folders.link.name", SetupTexts.format("folders.row." + row.textKey)));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String file = name + (os.contains("win") ? ".url" : os.contains("mac") ? ".webloc" : ".desktop");
        try {
            Files.createDirectories(own);
            Path link = own.resolve(file);
            if (Files.exists(link, LinkOption.NOFOLLOW_LINKS)) {
                LOGGER.info("Setup screen: no shortcut in {}, another file is called {}", own, file);
                return;
            }
            make(key, link, file + SEPARATOR + address, body(file, address));
            LOGGER.info("Setup screen: shortcut {} in {} points to {}", file, own, value.trim());
        } catch (IOException | InvalidPathException | SecurityException e) {
            LOGGER.warn("Setup screen: cannot write the shortcut {} in {} ({})", file, own, e.toString());
        }
    }

    /** Makes the shortcut. It counts as the helper's only once it is whole and the settings say so. */
    private static void make(String key, Path link, String record, byte[] body) throws IOException {
        String pending = pending(record);
        // remembered first: when the settings cannot be saved, no shortcut is made that nobody knows of
        if (!HelperSettings.setIfStill(key, "", pending)) throw new IOException("it could not be noted in the settings");
        try {
            create(link, body);
        } catch (IOException | SecurityException e) {
            HelperSettings.setIfStill(key, pending, ""); // when this fails too, a pending one still claims no file
            throw e;
        }
        if (!HelperSettings.setIfStill(key, pending, MADE + record)) {
            LOGGER.warn("Setup screen: the shortcut {} could not be noted in the settings; it will not be removed by itself", link);
        }
    }

    /**
     * Removes the remembered shortcut if it is still as the helper made it, and forgets it; anything else is left alone. When
     * the file cannot be read or removed, it is forgotten too: later it could be one of the player's. False then, and when
     * another game changed the note or is at it: no new shortcut is made this time.
     */
    private static boolean release(String key, Path own, String tracked) {
        if (busy(tracked)) {
            LOGGER.info("Setup screen: no shortcut in {}, another game may be making or removing one right now", own);
            return false;
        }
        String record = tracked.startsWith(MADE) ? tracked.substring(MADE.length()) : "";
        int end = record.indexOf(SEPARATOR);
        if (end <= 0) return HelperSettings.setIfStill(key, tracked, ""); // an earlier version's, or never finished
        String file = record.substring(0, end);
        String pending = pending(record);
        // first the note, then the file: the other way round it could outlive the file and claim a later one
        if (!HelperSettings.setIfStill(key, tracked, pending)) {
            LOGGER.warn("Setup screen: the old shortcut in {} stays, the settings could not be changed", own);
            return false;
        }
        try {
            if (!file.contains("/") && !file.contains("\\")) {
                Path link = own.resolve(file);
                if (reads(link, body(file, record.substring(end + 1)))) Files.delete(link);
            }
        } catch (InvalidPathException e) {
            // not a file name on this system: nothing of the helper's to remove
        } catch (IOException | SecurityException e) {
            HelperSettings.setIfStill(key, pending, ""); // when this fails too, a pending one still claims no file
            LOGGER.warn("Setup screen: cannot remove the old shortcut {} in {} ({}); it stays there and can be deleted by hand",
                    file, own, e.toString());
            return false;
        }
        return HelperSettings.setIfStill(key, pending, "");
    }

    /** The note while a shortcut is being made or removed; never the same twice. */
    private static String pending(String record) {
        return SEPARATOR + Long.toString(Instant.now().getEpochSecond()) + '-' + UUID.randomUUID() + SEPARATOR + record;
    }

    /** True for an unfinished note that is so new that another game may still be at it. */
    private static boolean busy(String tracked) {
        int end = tracked.indexOf('-');
        if (end < 2 || tracked.charAt(0) != SEPARATOR) return false;
        try {
            return Math.abs(Instant.now().getEpochSecond() - Long.parseLong(tracked.substring(1, end))) < BUSY_SECONDS;
        } catch (NumberFormatException e) {
            return false; // the start of a file name, from a test build
        }
    }

    /** The folder as an address (file:///…); null for the modpack's own folder and for a text that is no path. */
    private static String address(String folder) {
        if (folder == null || folder.isBlank()) return null;
        try {
            return Paths.get(folder.trim()).toAbsolutePath().normalize().toUri().toString();
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /**
     * Writes a new file; one that came in the meantime is not replaced. Half a file is not left behind, unless something
     * else has changed it since.
     */
    private static void create(Path link, byte[] body) throws IOException {
        ByteBuffer bytes = ByteBuffer.wrap(body);
        FileChannel out = FileChannel.open(link, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (out) {
            while (bytes.hasRemaining()) out.write(bytes);
        } catch (IOException e) {
            try {
                if (reads(link, Arrays.copyOf(body, bytes.position()))) Files.delete(link);
            } catch (IOException | SecurityException again) {
                e.addSuppressed(again);
            }
            throw e;
        }
    }

    /** The whole shortcut with this file name to this address. */
    private static byte[] body(String file, String address) {
        String[] parts = around(file);
        return (parts[0] + xml(file, address) + parts[1]).getBytes(StandardCharsets.UTF_8);
    }

    /** What the shortcut with this file name says before and after the address of the folder. */
    private static String[] around(String file) {
        if (file.endsWith(".url")) return new String[]{"[InternetShortcut]\r\nURL=", "\r\n"};
        if (file.endsWith(".webloc")) {
            return new String[]{"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                    + "<plist version=\"1.0\">\n<dict>\n\t<key>URL</key>\n\t<string>", "</string>\n</dict>\n</plist>\n"};
        }
        String name = file.endsWith(".desktop") ? file.substring(0, file.length() - ".desktop".length()) : file;
        return new String[]{"[Desktop Entry]\nType=Link\nName=" + name + "\nIcon=folder\nURL=", "\n"};
    }

    /** True when this is an ordinary file with exactly this content. */
    private static boolean reads(Path path, byte[] body) throws IOException {
        return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) == body.length
                && Arrays.equals(Files.readAllBytes(path), body);
    }

    /** A file name without characters that Windows, macOS or Linux refuse. */
    private static String safe(String name) {
        String s = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
        return s.isEmpty() ? "Folder" : s;
    }

    /** The address as it stands in the file: macOS' shortcut is XML. */
    private static String xml(String file, String s) {
        if (!file.endsWith(".webloc")) return s;
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
