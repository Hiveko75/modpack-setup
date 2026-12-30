package io.github.hiveko.vanillafinest.helper.datapacks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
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
 * again each time, so one that is already there as an identical copy is not kept twice; a different one with the same name
 * is kept beside it. Nothing in that folder is ever replaced. When a link makes both folders one and the same, every data
 * pack stays where it is.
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
                if (Files.isSameFile(datapacks, movedDir)) { // the pack would be taken for its own copy, and deleted
                    LOGGER.warn("Data packs: {} stays in world \"{}\": {} leads to the same folder as its data packs",
                            name, datapacks.getParent().getFileName(), MOVED_DIR);
                    continue;
                }
                for (int i = 1; !movedTo(pack, movedDir.resolve(i == 1 ? name : numbered(name, i))); i++) {
                    // a different one has that name: the next number
                }
                LOGGER.info("Data packs: moved {} out of world \"{}\" (into {}): it belongs to another version of the "
                        + "modpack and does not load with this one", name, datapacks.getParent().getFileName(), MOVED_DIR);
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Data packs: could not move {} out of world \"{}\"", name, datapacks.getParent().getFileName(), e);
            }
        }
    }

    /** False when something else has the target's name, also when it only came there right now. */
    private static boolean movedTo(Path pack, Path target) throws IOException {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            if (!identical(pack, target)) return false;
            Files.delete(pack); // the copy that is there stays
            return true;
        }
        try {
            Files.move(pack, target); // without REPLACE_EXISTING
            return true;
        } catch (FileAlreadyExistsException e) {
            return false;
        }
    }

    /** True for two ordinary files (no links) with the same content; false when that cannot be checked. */
    private static boolean identical(Path a, Path b) {
        try {
            return Files.isRegularFile(a, LinkOption.NOFOLLOW_LINKS) && Files.isRegularFile(b, LinkOption.NOFOLLOW_LINKS)
                    && Files.mismatch(a, b) == -1;
        } catch (IOException e) {
            return false;
        }
    }

    /** "Name.zip" as "Name (2).zip". */
    private static String numbered(String name, int number) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name + " (" + number + ")" : name.substring(0, dot) + " (" + number + ")" + name.substring(dot);
    }

    /** False for a path, a name with a drive (D:pack.zip leads out of the world) and a name this system does not allow. */
    private static boolean isFileName(String name) {
        if (name.contains("/") || name.contains("\\") || name.equals(".") || name.equals("..")) return false;
        try {
            Path path = Path.of(name);
            return path.getRoot() == null && path.getNameCount() == 1;
        } catch (InvalidPathException e) {
            return false;
        }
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
                if (isFileName(name)) out.add(name);
                else LOGGER.warn("Data packs: \"{}\" in {} is not a plain file name; skipped", name, file);
            }
        } catch (IOException e) {
            LOGGER.warn("Data packs: could not read {}", file, e);
        }
        return out;
    }
}
