package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * After an update of the modpack, switches to the updated version of the resource pack profile the player uses.
 *
 * <p>An update replaces Packed Packs' profiles, but the packs that are switched on are in the game's options.txt, which
 * belongs to the player. The modpack therefore ships {@code config/packed_packs/__version.json} with version 0. Packed
 * Packs would answer that (or a missing file) by applying the modpack's <i>default</i> profile. This class runs before
 * it: it finds the profile closest to the player's list, writes that profile's packs into options.txt and sets the
 * version to 1, so that Packed Packs leaves the list alone.
 *
 * <p>Only a version file that says 0 means an update. When it is missing or damaged, the player's list stays as it is, and
 * the version is set to 1 as well: Packed Packs would otherwise replace the list by the default profile.
 *
 * <ul>
 *   <li>Packs the player added stay on, above the same pack as before or at the very top. Packs that came with an earlier version of the
 *       modpack go: they are in {@link #OLD_PACKS}, or in {@link #KNOWN_PACKS}, written at every start.</li>
 *   <li>When an update fails, or is missed because the version file is damaged, the list stays as it is until the next
 *       update of the modpack. The packs of the version before
 *       are kept in {@link #KNOWN_PACKS} until then: otherwise they would count as the player's own.</li>
 *   <li>A list that fits no profile of the modpack, or fits a profile of the player's own at least as well, is not changed.</li>
 *   <li>The game drops a pack made for another Minecraft version from the list, unless options.txt also names it as
 *       accepted. The profile's packs are therefore all named there; the game itself takes the ones that fit off again.</li>
 *   <li>Without a list in options.txt (a new instance) nothing is done, and Packed Packs applies the default.</li>
 * </ul>
 */
public final class ResourcePackUpdate {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    /** In the jar: every resource pack the profiles of the modpacks named up to 24 December 2026. */
    private static final String OLD_PACKS = "/modpack-setup.old-resource-packs.txt";
    /** In the config folder: the packs the modpack's profiles named at the last start. */
    private static final String KNOWN_PACKS = "modpack-setup/known-resource-packs.txt";
    /** First line of {@link #KNOWN_PACKS} after an update that failed. */
    private static final String FAILED = "# The last update of the resource pack list failed; packs of earlier versions are kept here";
    private static final String KEY = "resourcePacks:";
    /** In options.txt: the packs that stay on although they are made for another Minecraft version. */
    private static final String ACCEPTED_KEY = "incompatibleResourcePacks:";
    private static final String SUFFIX = ".profile.json";
    /** At least this much of a list must be the same as a profile to count as that profile. */
    private static final double CLOSE_ENOUGH = 0.5;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Pattern LAST_VIEWED =
            Pattern.compile("(\"resourcepacks\"\\s*+:\\s*+\\{[^{}]*?\"lastViewedProfile\"\\s*+:\\s*+)\"(?:[^\"\\\\]++|\\\\.)*+\"");

    /** A resource pack profile; the packs are in the order of options.txt, lowest first. */
    private record Profile(String id, boolean fromModpack, List<String> packs) {}

    /** What {@code __version.json} says: 0 (the modpack was installed or updated), a later version, or nothing (missing, damaged). */
    private enum Version { UPDATED, KNOWN, UNREADABLE }

    private ResourcePackUpdate() {}

    /** Called before the game reads options.txt. */
    public static void run(Path game, Path config) {
        Path packedPacks = config.resolve("packed_packs");
        List<Profile> profiles = profiles(packedPacks.resolve("profiles/resourcepacks"), game.resolve("resourcepacks"));
        Set<String> known = new TreeSet<>();
        for (Profile p : profiles) if (p.fromModpack()) known.addAll(p.packs());
        if (known.isEmpty()) return;
        Path file = packedPacks.resolve("__version.json");
        Path options = game.resolve("options.txt");
        Path remembered = config.resolve(KNOWN_PACKS);
        Version version = version(file);
        boolean failed = false;
        if (version == Version.UPDATED) {
            try {
                if (!update(options, packedPacks, profiles, known, remembered)) return;
            } catch (IOException | RuntimeException e) {
                failed = true;
                LOGGER.warn("Resource pack profile: not updated, the list stays as it is", e);
            }
        } else if (version == Version.UNREADABLE) {
            if (!hasList(options)) return;
            LOGGER.warn("Resource pack profile: {} is missing or damaged, the list stays as it is", file);
        }
        remember(file, version, remembered, known, failed);
    }

    /** Marks the update as done in the version file, and keeps the names of the modpack's packs for the next one. */
    private static void remember(Path file, Version version, Path remembered, Set<String> known, boolean updateFailed) {
        boolean failed = updateFailed;
        try {
            if (version != Version.KNOWN) write(file, "{\n  \"version\": 1\n}");
            String before = Files.isRegularFile(remembered) ? Files.readString(remembered) : "";
            if (version != Version.UPDATED && before.startsWith(FAILED)) return; // kept until an update works
            List<String> earlier = before.lines().filter(line -> !line.startsWith("#")).toList();
            // a damaged version file can hide an update: then the list still has packs of the version before
            if (version == Version.UNREADABLE && !known.containsAll(earlier)) failed = true;
            if (failed) known.addAll(earlier);
            String list = (failed ? FAILED + "\n" : "") + String.join("\n", known) + "\n";
            if (!before.equals(list)) write(remembered, list);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Resource pack profile: could not read or write {} or {}", file, remembered, e);
        }
    }

    private static Version version(Path file) {
        JsonObject json = readJson(file);
        JsonElement number = json == null ? null : json.get("version");
        if (number == null || !number.isJsonPrimitive() || !number.getAsJsonPrimitive().isNumber()) return Version.UNREADABLE;
        try {
            if (number.getAsInt() != 0) return Version.KNOWN;
            // 0.5 and numbers that are too large can also come out as 0 above
            return number.getAsBigDecimal().signum() == 0 ? Version.UPDATED : Version.UNREADABLE;
        } catch (NumberFormatException e) { // far out of range (1e10000)
            return Version.UNREADABLE;
        }
    }

    /** False in a new instance: options.txt is not there, or has no list of resource packs yet. */
    private static boolean hasList(Path options) {
        if (!Files.exists(options)) return false;
        try {
            return valueStart(Files.readString(options), KEY) >= 0;
        } catch (IOException e) {
            return true; // there is one, it only cannot be read now
        }
    }

    /** False when options.txt has no list of resource packs yet. */
    private static boolean update(Path options, Path packedPacks, List<Profile> profiles, Set<String> known, Path remembered)
            throws IOException {
        if (!Files.isRegularFile(options)) return false;
        String text = Files.readString(options);
        Set<String> now = list(text, KEY);
        if (now == null) return false;

        Profile best = null;
        double bestScore = 0;
        for (Profile p : profiles) {
            double score = likeness(now, p, known);
            // as close to a profile of the player's own (a copy in another order, for example): it is theirs
            boolean own = best != null && score == bestScore && best.fromModpack() && !p.fromModpack();
            if (score > bestScore || own) {
                best = p;
                bestScore = score;
            }
        }
        if (best == null || bestScore < CLOSE_ENOUGH || !best.fromModpack()) {
            LOGGER.info("Resource pack profile: the list is the player's own, not changed");
            return true;
        }

        Set<String> earlier = new HashSet<>(known);
        earlier.addAll(oldPacks());
        if (Files.isRegularFile(remembered)) earlier.addAll(Files.readAllLines(remembered));
        List<String> packs = withOwnPacks(now, best.packs(), earlier);
        String updated = packs.equals(new ArrayList<>(now)) ? text : withList(text, KEY, packs);
        Set<String> before = list(text, ACCEPTED_KEY);
        Set<String> accepted = before == null ? new LinkedHashSet<>() : new LinkedHashSet<>(before);
        for (String id : best.packs()) if (id.startsWith("file/")) accepted.add(id);
        if (!accepted.equals(before)) updated = withList(updated, ACCEPTED_KEY, accepted);
        if (!updated.equals(text)) write(options, updated);
        LOGGER.info("Resource pack profile: \"{}\" applied again after an update of the modpack", best.id());
        showInPackedPacks(packedPacks.resolve("config.json"), best.id());
        return true;
    }

    /** Packed Packs opens with this profile. The list is updated by then, so a failure here is no failed update. */
    private static void showInPackedPacks(Path settings, String profile) {
        if (!Files.isRegularFile(settings)) return;
        try {
            String json = Files.readString(settings);
            String changed = LAST_VIEWED.matcher(json).replaceFirst("$1" + Matcher.quoteReplacement(GSON.toJson(profile)));
            if (!changed.equals(json)) write(settings, changed);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Resource pack profile: the list is updated, but Packed Packs may open with another profile", e);
        }
    }

    /** Where the value of a key starts in options.txt, or -1 without the key. */
    private static int valueStart(String text, String key) {
        if (text.startsWith(key)) return key.length();
        int line = text.indexOf("\n" + key);
        return line < 0 ? -1 : line + 1 + key.length();
    }

    private static int lineEnd(String text, int from) {
        int to = from;
        while (to < text.length() && text.charAt(to) != '\n' && text.charAt(to) != '\r') to++;
        return to;
    }

    /** A list in options.txt, in its order; null without the key. */
    private static Set<String> list(String text, String key) {
        int from = valueStart(text, key);
        if (from < 0) return null;
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement e : JsonParser.parseString(text.substring(from, lineEnd(text, from))).getAsJsonArray()) out.add(e.getAsString());
        return out;
    }

    /** options.txt with another value for a list; a key that is not there yet goes above the first line. */
    private static String withList(String text, String key, Collection<String> value) {
        int from = valueStart(text, key);
        if (from < 0) return key + GSON.toJson(value) + "\n" + text;
        return text.substring(0, from) + GSON.toJson(value) + text.substring(lineEnd(text, from));
    }

    /** 1 when both have the same packs, 0 when none; packs the profiles do not know don't count for the modpack's. */
    private static double likeness(Set<String> now, Profile profile, Set<String> known) {
        Set<String> all = new HashSet<>(profile.packs());
        int same = 0;
        for (String id : now) {
            if (all.contains(id)) same++;
        }
        for (String id : now) {
            if (known.contains(id) || !profile.fromModpack()) all.add(id);
        }
        return all.isEmpty() ? 0 : (double) same / all.size();
    }

    /**
     * The profile's packs, with the player's own ones above the pack they were above before. Own packs that were above
     * all of the modpack's stay at the very top, also when the update adds packs there.
     */
    private static List<String> withOwnPacks(Set<String> now, List<String> profile, Set<String> earlier) {
        List<String> out = new ArrayList<>(profile);
        List<String> top = new ArrayList<>();
        for (String id : now) {
            if (profile.contains(id) || earlier.contains(id)) top.clear(); else top.add(id);
        }
        int above = 0;
        for (String id : now) {
            if (top.contains(id)) continue;
            int at = out.indexOf(id);
            if (at >= 0) {
                above = at + 1;
            } else if (!earlier.contains(id)) {
                out.add(above++, id);
            }
        }
        out.addAll(top);
        return out;
    }

    private static List<Profile> profiles(Path folder, Path resourcePacks) {
        List<Profile> out = new ArrayList<>();
        if (!Files.isDirectory(folder)) return out;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + SUFFIX)) {
            for (Path file : files) {
                JsonObject json = readJson(file);
                if (json == null || isTrue(json.get("inactive")) || !(json.get("packIds") != null && json.get("packIds").isJsonArray())) continue;
                LinkedHashSet<String> packs = new LinkedHashSet<>();
                for (JsonElement e : json.getAsJsonArray("packIds")) {
                    String id = e.getAsString();
                    // the shared profiles also name packs that only another edition has
                    if (!id.startsWith("file/") || Files.exists(resourcePacks.resolve(id.substring(5)))) packs.add(id);
                }
                List<String> lowestFirst = new ArrayList<>(packs);
                java.util.Collections.reverse(lowestFirst);
                String name = file.getFileName().toString();
                out.add(new Profile(name.substring(0, name.length() - SUFFIX.length()), isTrue(json.get("locked")), lowestFirst));
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Resource pack profile: could not read the profiles", e);
            out.clear();
        }
        out.sort(java.util.Comparator.comparing(Profile::id));
        return out;
    }

    private static List<String> oldPacks() throws IOException {
        try (InputStream in = ResourcePackUpdate.class.getResourceAsStream(OLD_PACKS)) {
            return in == null ? List.of() : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    private static boolean isTrue(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    private static JsonObject readJson(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try {
            JsonElement json = JsonParser.parseString(Files.readString(file));
            return json.isJsonObject() ? json.getAsJsonObject() : null;
        } catch (IOException | JsonParseException e) {
            return null;
        }
    }

    /** Through a file next to it, so that a write that fails half way leaves the old file whole. */
    public static void write(Path file, String text) throws IOException {
        write(file, text, () -> true);
    }

    /**
     * True only when it is certain that there is no such file. A link that leads nowhere, or a folder above it that cannot be
     * reached (on a drive that is not connected, for example), says nothing about the file.
     */
    public static boolean absent(Path file) {
        Path path = file.toAbsolutePath();
        if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return false;
        Path folder = path.getParent();
        while (folder != null && Files.notExists(folder, LinkOption.NOFOLLOW_LINKS)) folder = folder.getParent();
        return folder != null && Files.isDirectory(folder);
    }

    /**
     * The same, but only when {@code allowed} still says yes right before the old file is replaced; otherwise the old file
     * stays and the answer is false. The file next to it has a name of its own each time, so two games never share one,
     * and only that file is removed. A link is kept: the file it leads to is replaced. When that one cannot be found (on a
     * drive that is not connected, for example), nothing is written.
     */
    public static boolean write(Path file, String text, BooleanSupplier allowed) throws IOException {
        // fails for a link that leads nowhere
        return replace(Files.isSymbolicLink(file) ? file.toRealPath() : file, text, allowed);
    }

    /**
     * Where this file really is: with every link followed, in the folders above it too. That also works for a file that is
     * not there yet. Without a link it is the path as it is.
     *
     * @throws IOException when that cannot be told, for a link that leads nowhere for example
     */
    public static Path target(Path file) throws IOException {
        Path path = file.toAbsolutePath();
        Path there = path; // the file, or the closest folder above it that exists
        while (there.getParent() != null && Files.notExists(there, LinkOption.NOFOLLOW_LINKS)) there = there.getParent();
        return hasLink(there) ? there.toRealPath().resolve(there.relativize(path)) : path;
    }

    /** True only when it is certain that this file is still at {@code target}. */
    public static boolean leadsTo(Path file, Path target) {
        try {
            return target(file).equals(target);
        } catch (IOException e) {
            return false;
        }
    }

    /** True when this or a folder above it is a link (on Windows also a junction), or when that cannot be told. */
    private static boolean hasLink(Path path) {
        try {
            for (Path part = path; part != null; part = part.getParent()) {
                BasicFileAttributes is = Files.readAttributes(part, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (is.isSymbolicLink() || is.isOther()) return true;
            }
            return false;
        } catch (IOException e) {
            return true;
        }
    }

    /** {@link #write(Path, String, BooleanSupplier)} for exactly this file, looked up with {@link #target} before. */
    public static boolean replace(Path target, String text, BooleanSupplier allowed) throws IOException {
        ByteBuffer bytes = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(text));
        Files.createDirectories(target.getParent());
        Set<PosixFilePermission> rights = null;
        if (Files.exists(target) && target.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            // replacing needs no right to write the file itself there, so a write-protected one is left alone here
            if (!Files.isWritable(target)) throw new AccessDeniedException(target.toString());
            rights = Files.getPosixFilePermissions(target);
        }
        Path temp = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".modpack-setup.tmp");
        FileChannel out = FileChannel.open(temp, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try {
            try (out) {
                while (bytes.hasRemaining()) out.write(bytes);
                out.force(true);
            }
            if (rights != null) Files.setPosixFilePermissions(temp, rights);
            if (!allowed.getAsBoolean()) return false;
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } finally {
            try {
                Files.deleteIfExists(temp); // gone already when it took the old file's place
            } catch (IOException e) {
                LOGGER.warn("Could not remove {} ({})", temp, e.toString());
            }
        }
    }
}
