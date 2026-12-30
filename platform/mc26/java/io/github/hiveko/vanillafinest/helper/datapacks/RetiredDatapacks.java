package io.github.hiveko.vanillafinest.helper.datapacks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Data packs of another version of the modpack that do not load in this one.
 *
 * <p>The worlds live in one shared folder, so a world made with one Minecraft version can be opened with
 * another. Simple Datapacks copies this version's data packs into the world, replacing the files of the
 * same name, but a data pack that only the other version has (for example "DnT Stronghold Overhaul LITE"
 * of the 26.2 and older packs, where 26.3 has the full "DnT Stronghold Overhaul") stays in the world. If it
 * does not load in this Minecraft version, the world cannot be opened at all ("Failed to load registries"),
 * and the profile data pack that would switch it off never gets to run.
 *
 * <p>The names are listed in {@code config/modpack-setup/retired-datapacks.txt}, one per line. Right
 * before the game lists a world's data packs, every listed one in the world's {@code datapacks} folder is
 * moved to {@code datapacks-moved-by-vanilla-finest} in the world folder (kept, not deleted). The world then
 * opens with this version's data packs. A world that goes back and forth between versions gets the same data pack
 * again each time, so an identical copy there is replaced; a different one with the same name is kept beside it.
 */
public final class RetiredDatapacks {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    public static final String MOVED_DIR = "datapacks-moved-by-vanilla-finest";

    private RetiredDatapacks() {}

    /** Moves the listed data packs out of a world's data pack folder. */
    public static void moveOut(Path datapacks) {
        if (datapacks == null || !Files.isDirectory(datapacks)) return;
        for (String name : names()) {
            Path pack = datapacks.resolve(name);
            if (!Files.exists(pack)) continue;
            Path movedDir = datapacks.resolveSibling(MOVED_DIR);
            try {
                Files.createDirectories(movedDir);
                Path target = movedDir.resolve(name);
                for (int i = 2; Files.exists(target) && !identical(pack, target); i++) target = movedDir.resolve(numbered(name, i));
                Files.move(pack, target, StandardCopyOption.REPLACE_EXISTING); // replaces an identical copy at most
                LOGGER.info("Data packs: moved {} out of world \"{}\" (into {}): it belongs to another version of the "
                        + "modpack and does not load with this one", name, datapacks.getParent().getFileName(), MOVED_DIR);
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Data packs: could not move {} out of world \"{}\"", name, datapacks.getParent().getFileName(), e);
            }
        }
    }

    private static boolean identical(Path a, Path b) throws IOException {
        return Files.isRegularFile(a) && Files.isRegularFile(b) && Files.mismatch(a, b) == -1;
    }

    /** "Name.zip" as "Name (2).zip". */
    private static String numbered(String name, int number) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name + " (" + number + ")" : name.substring(0, dot) + " (" + number + ")" + name.substring(dot);
    }

    /** The names from the list file; an empty list when there is none. Only plain file names are used. */
    static List<String> names() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("modpack-setup").resolve("retired-datapacks.txt");
        List<String> out = new ArrayList<>();
        if (!Files.isRegularFile(file)) return out;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String name = line.strip();
                if (name.isEmpty() || name.startsWith("#")) continue;
                if (name.contains("/") || name.contains("\\") || name.equals(".") || name.equals("..")) continue;
                out.add(name);
            }
        } catch (IOException e) {
            LOGGER.warn("Data packs: could not read {}", file, e);
        }
        return out;
    }
}
