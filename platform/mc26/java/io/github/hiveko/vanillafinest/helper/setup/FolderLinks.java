package io.github.hiveko.vanillafinest.helper.setup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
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
 * points to. The file the helper made is remembered in its settings, so it is replaced or removed when the
 * folder changes again (also back to the modpack's own folder). A file of the player's with the same name is never
 * replaced or removed: only a file that reads exactly as the helper writes it counts as the helper's.
 */
final class FolderLinks {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");

    private FolderLinks() {}

    /** After {@code row} was set to {@code value} ("" = the modpack's own folder). */
    static void update(FolderSetup.Row row, String value) {
        String key = "setup.folders.link." + row.name().toLowerCase(Locale.ROOT);
        Path own = FolderSetup.effective(row, "");
        String old = HelperSettings.get(key, "");
        if (!old.isEmpty()) {
            try {
                boolean plainName = !old.contains("/") && !old.contains("\\");
                if (plainName && ours(own.resolve(old), old)) Files.deleteIfExists(own.resolve(old));
            } catch (IOException | InvalidPathException | SecurityException e) {
                LOGGER.warn("Setup screen: cannot remove the old shortcut {} ({})", old, e.toString());
            }
            HelperSettings.set(key, "");
        }
        if (value == null || value.isBlank()) return;
        Path target;
        try {
            target = Paths.get(value.trim()).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            return;
        }
        if (FolderSetup.same(own, target)) return;
        String name = safe(SetupTexts.format("folders.link.name", SetupTexts.format("folders.row." + row.textKey)));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String file = name + (os.contains("win") ? ".url" : os.contains("mac") ? ".webloc" : ".desktop");
        String[] parts = around(file);
        String body = parts[0] + xml(file, target.toUri().toString()) + parts[1];
        try {
            Files.createDirectories(own);
            if (Files.exists(own.resolve(file), LinkOption.NOFOLLOW_LINKS) && !ours(own.resolve(file), file)) {
                LOGGER.info("Setup screen: no shortcut in {}, another file is called {}", own, file);
                return;
            }
            Files.writeString(own.resolve(file), body, StandardCharsets.UTF_8);
            HelperSettings.set(key, file);
            LOGGER.info("Setup screen: shortcut {} in {} points to {}", file, own, target);
        } catch (IOException | InvalidPathException | SecurityException e) {
            LOGGER.warn("Setup screen: cannot write the shortcut {} in {} ({})", file, own, e.toString());
        }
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

    /** True when the file is a shortcut to a folder exactly as the helper writes it, and nothing more. */
    private static boolean ours(Path path, String file) {
        try {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 65536) return false;
            String text = Files.readString(path, StandardCharsets.UTF_8);
            String[] parts = around(file);
            if (text.length() < parts[0].length() + parts[1].length() || !text.startsWith(parts[0]) || !text.endsWith(parts[1])) return false;
            String uri = text.substring(parts[0].length(), text.length() - parts[1].length());
            return uri.startsWith("file:") && uri.indexOf('\n') < 0 && uri.indexOf('\r') < 0;
        } catch (IOException | RuntimeException e) {
            return false;
        }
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
