package io.github.hiveko.vanillafinest.helper.setup;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;

import io.github.hiveko.vanillafinest.helper.HelperSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * When a folder (screenshots, schematics, replays, blueprints) is moved out of the modpack, a shortcut to
 * the new place is left in the modpack's own folder, so a player who looks there still finds the files.
 *
 * <p>The shortcut is an ordinary file that opens the folder (Windows: .url, macOS: .webloc, Linux: .desktop),
 * not a folder link: removing the modpack then deletes only the shortcut and never anything in the folder it
 * points to. The file the helper made is remembered in its settings with the folder it leads to, so it is replaced or
 * removed when the folder changes again (also back to the modpack's own folder). A file of the player's with the same name is
 * never replaced or removed, nor is a shortcut the player changed: only the remembered file, with exactly the content the
 * helper gave it, counts as the helper's.
 */
final class FolderLinks {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    /** Between the file name and the address in the settings; neither can have it ({@link #safe}). */
    private static final char SEPARATOR = '|';

    private FolderLinks() {}

    /** After {@code row} was changed from {@code before} to {@code value} ("" = the modpack's own folder). */
    static void update(FolderSetup.Row row, String before, String value) {
        String key = "setup.folders.link." + row.name().toLowerCase(Locale.ROOT);
        Path own = FolderSetup.effective(row, "");
        String tracked = HelperSettings.get(key, "");
        if (!tracked.isEmpty()) {
            try {
                removeOld(own, tracked, before);
            } catch (InvalidPathException e) {
                // not a file name on this system: nothing of the helper's to remove
            } catch (IOException | SecurityException e) {
                // it stays the helper's: removed the next time, and no second one is made until then
                LOGGER.warn("Setup screen: cannot remove the old shortcut in {} ({})", own, e.toString());
                return;
            }
        }
        String address = address(value);
        if (address == null || FolderSetup.same(own, Paths.get(value.trim()))) {
            if (!tracked.isEmpty()) HelperSettings.setIfSaved(key, "");
            return;
        }
        String name = safe(SetupTexts.format("folders.link.name", SetupTexts.format("folders.row." + row.textKey)));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String file = name + (os.contains("win") ? ".url" : os.contains("mac") ? ".webloc" : ".desktop");
        try {
            Files.createDirectories(own);
            Path link = own.resolve(file);
            if (Files.exists(link, LinkOption.NOFOLLOW_LINKS)) {
                LOGGER.info("Setup screen: no shortcut in {}, another file is called {}", own, file);
                if (!tracked.isEmpty()) HelperSettings.setIfSaved(key, "");
                return;
            }
            // remembered first: a shortcut the helper does not know as its own would stay behind for good
            if (!HelperSettings.setIfSaved(key, file + SEPARATOR + address)) return;
            create(link, body(file, address));
            LOGGER.info("Setup screen: shortcut {} in {} points to {}", file, own, value.trim());
        } catch (IOException | InvalidPathException | SecurityException e) {
            LOGGER.warn("Setup screen: cannot write the shortcut {} in {} ({})", file, own, e.toString());
        }
    }

    /** Deletes the remembered shortcut if it is still the helper's; anything else with its name is left alone. */
    private static void removeOld(Path own, String tracked, String before) throws IOException {
        int end = tracked.indexOf(SEPARATOR);
        String file = end < 0 ? tracked : tracked.substring(0, end);
        // 1.1.0 remembered only the name: such a shortcut leads to the folder that was set until now
        String address = end < 0 ? address(before) : tracked.substring(end + 1);
        if (address == null || file.isEmpty() || file.contains("/") || file.contains("\\")) return;
        Path link = own.resolve(file);
        boolean ours = reads(link, body(file, address));
        if (!ours && end < 0) { // a folder's address ends with a slash only while the folder is there
            ours = reads(link, body(file, address.endsWith("/") ? address.substring(0, address.length() - 1) : address + "/"));
        }
        if (ours) Files.delete(link);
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

    /** Writes a new file; one that came in the meantime is not replaced, and half a file is not left behind. */
    private static void create(Path link, byte[] body) throws IOException {
        OutputStream out = Files.newOutputStream(link, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (out) {
            out.write(body);
        } catch (IOException e) {
            Files.deleteIfExists(link);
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
