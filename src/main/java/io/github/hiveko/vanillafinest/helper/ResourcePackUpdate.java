package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
 * <ul>
 *   <li>Packs the player added stay on, above the same pack as before or at the very top. Packs that came with an earlier version of the
 *       modpack go: they are in {@link #OLD_PACKS}, or in {@link #KNOWN_PACKS}, written at every start.</li>
 *   <li>A list that fits no profile of the modpack, or fits a profile of the player's own better, is not changed.</li>
 *   <li>Without a list in options.txt (a new instance) nothing is done, and Packed Packs applies the default.</li>
 * </ul>
 */
public final class ResourcePackUpdate {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    /** In the jar: every resource pack the profiles of the modpacks named up to 24 December 2026. */
    private static final String OLD_PACKS = "/modpack-setup.old-resource-packs.txt";
    /** In the config folder: the packs the modpack's profiles named at the last start. */
    private static final String KNOWN_PACKS = "modpack-setup/known-resource-packs.txt";
    private static final String KEY = "resourcePacks:";
    private static final String SUFFIX = ".profile.json";
    /** At least this much of a list must be the same as a profile to count as that profile. */
    private static final double CLOSE_ENOUGH = 0.5;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Pattern LAST_VIEWED =
            Pattern.compile("(\"resourcepacks\"\\s*:\\s*\\{[^{}]*?\"lastViewedProfile\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"");

    /** A resource pack profile; the packs are in the order of options.txt, lowest first. */
    private record Profile(String id, boolean fromModpack, List<String> packs) {}

    private ResourcePackUpdate() {}

    /** Called before the game reads options.txt. */
    public static void run(Path game, Path config) {
        Path packedPacks = config.resolve("packed_packs");
        List<Profile> profiles = profiles(packedPacks.resolve("profiles/resourcepacks"), game.resolve("resourcepacks"));
        Set<String> known = new TreeSet<>();
        for (Profile p : profiles) if (p.fromModpack()) known.addAll(p.packs());
        if (known.isEmpty()) return;
        Path version = packedPacks.resolve("__version.json");
        Path remembered = config.resolve(KNOWN_PACKS);
        try {
            if (isUpdate(version) && !update(game.resolve("options.txt"), packedPacks, profiles, known, remembered)) return;
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Resource pack profile: not updated, the list stays as it is", e);
        }
        try {
            if (isUpdate(version)) write(version, "{\n  \"version\": 1\n}");
            String list = String.join("\n", known) + "\n";
            if (!Files.isRegularFile(remembered) || !Files.readString(remembered).equals(list)) write(remembered, list);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Resource pack profile: could not write in {}", config, e);
        }
    }

    /** True when the modpack was installed or updated since the last start. */
    private static boolean isUpdate(Path version) {
        JsonObject json = readJson(version);
        JsonElement number = json == null ? null : json.get("version");
        return number == null || !number.isJsonPrimitive() || !number.getAsJsonPrimitive().isNumber() || number.getAsInt() == 0;
    }

    /** False when options.txt has no list of resource packs yet. */
    private static boolean update(Path options, Path packedPacks, List<Profile> profiles, Set<String> known, Path remembered)
            throws IOException {
        if (!Files.isRegularFile(options)) return false;
        String text = Files.readString(options);
        int start = text.startsWith(KEY) ? 0 : text.indexOf("\n" + KEY) + 1;
        if (start == 0 && !text.startsWith(KEY)) return false;
        int from = start + KEY.length();
        int to = from;
        while (to < text.length() && text.charAt(to) != '\n' && text.charAt(to) != '\r') to++;
        Set<String> now = new LinkedHashSet<>();
        for (JsonElement e : JsonParser.parseString(text.substring(from, to)).getAsJsonArray()) now.add(e.getAsString());

        Profile best = null;
        double bestScore = 0;
        for (Profile p : profiles) {
            double score = likeness(now, p, known);
            if (score > bestScore) {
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
        if (!packs.equals(new ArrayList<>(now))) {
            write(options, text.substring(0, from) + GSON.toJson(packs) + text.substring(to));
        }
        Path settings = packedPacks.resolve("config.json");
        if (Files.isRegularFile(settings)) { // Packed Packs opens with this profile
            String json = Files.readString(settings);
            String changed = LAST_VIEWED.matcher(json).replaceFirst("$1" + Matcher.quoteReplacement(GSON.toJson(best.id())));
            if (!changed.equals(json)) write(settings, changed);
        }
        LOGGER.info("Resource pack profile: \"{}\" applied again after an update of the modpack", best.id());
        return true;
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

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".modpack-setup.tmp");
        Files.writeString(temp, text);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
