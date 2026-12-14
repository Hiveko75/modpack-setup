package io.github.hiveko.vanillafinest.helper.tweaks;

import java.util.EnumMap;
import java.util.Map;

import io.github.hiveko.vanillafinest.helper.HelperSettings;
import net.minecraft.world.inventory.RecipeBookType;

/**
 * Small gameplay tweaks, each with its own switch in config/vanilla-finest-helper.properties (all on by default):
 * <ul>
 *   <li>{@code tweaks.keep_searches}: the creative inventory's and the recipe book's search keep their text
 *       until the game closes, and a right click on the search field empties it;</li>
 *   <li>{@code tweaks.hide_own_effect_particles}: your own potion effect particles are not drawn in first
 *       person;</li>
 *   <li>{@code tweaks.strip_logs_only_with_shift}: an axe strips a log (or wood, stem, hyphae, bamboo block)
 *       only while Shift is held;</li>
 *   <li>{@code tweaks.ghost_ingredient_recipes}: clicking a missing ("ghost") ingredient in the crafting grid
 *       shows its recipe; Backspace goes back;</li>
 *   <li>{@code tweaks.keep_flying_on_ground}: in creative mode, touching the ground does not end flying;</li>
 *   <li>{@code tweaks.no_hotbar_wrap}: scrolling the hotbar stops at the first and last slot;</li>
 *   <li>{@code tweaks.no_experimental_warnings}: no warning screens about experimental settings when creating or
 *       opening a world.</li>
 * </ul>
 * The switches are read once and kept in memory, so the checks in the game cost one field read. The first
 * four are left off when Client Tweaks is installed, which has the same tweaks; each of the others is left off when
 * the mod it replaces is installed: A Minor Convenience ("Seamless creative flight"), Disable Hotbar Wrap and Yeetus
 * Experimentus ({@code MixinPlugin}).
 */
public final class Tweaks {
    public static final String KEEP_SEARCHES = "tweaks.keep_searches";
    public static final String HIDE_OWN_EFFECT_PARTICLES = "tweaks.hide_own_effect_particles";
    public static final String STRIP_LOGS_ONLY_WITH_SHIFT = "tweaks.strip_logs_only_with_shift";
    public static final String GHOST_INGREDIENT_RECIPES = "tweaks.ghost_ingredient_recipes";
    public static final String KEEP_FLYING_ON_GROUND = "tweaks.keep_flying_on_ground";
    public static final String NO_HOTBAR_WRAP = "tweaks.no_hotbar_wrap";
    public static final String NO_EXPERIMENTAL_WARNINGS = "tweaks.no_experimental_warnings";

    private static volatile boolean keepSearches;
    private static volatile boolean hideOwnEffectParticles;
    private static volatile boolean stripLogsOnlyWithShift;
    private static volatile boolean ghostIngredientRecipes;
    private static volatile boolean keepFlyingOnGround;
    private static volatile boolean noHotbarWrap;
    private static volatile boolean noExperimentalWarnings;
    private static volatile boolean loaded;

    /** The last creative search, kept while the game runs. */
    public static String creativeSearch = "";
    /** The last recipe book search per book (crafting, furnace, blast furnace, smoker). */
    public static final Map<RecipeBookType, String> RECIPE_SEARCHES = new EnumMap<>(RecipeBookType.class);

    private Tweaks() {}

    public static boolean keepSearches() {
        ensureLoaded();
        return keepSearches;
    }

    public static boolean hideOwnEffectParticles() {
        ensureLoaded();
        return hideOwnEffectParticles;
    }

    public static boolean stripLogsOnlyWithShift() {
        ensureLoaded();
        return stripLogsOnlyWithShift;
    }

    public static boolean ghostIngredientRecipes() {
        ensureLoaded();
        return ghostIngredientRecipes;
    }

    public static boolean keepFlyingOnGround() {
        ensureLoaded();
        return keepFlyingOnGround;
    }

    public static boolean noHotbarWrap() {
        ensureLoaded();
        return noHotbarWrap;
    }

    public static boolean noExperimentalWarnings() {
        ensureLoaded();
        return noExperimentalWarnings;
    }

    /** Sets a switch, writes it to the settings file and uses it at once. */
    public static void set(String key, boolean on) {
        HelperSettings.set(key, Boolean.toString(on));
        reload();
    }

    /** Reads the switches from the settings file again. */
    public static synchronized void reload() {
        keepSearches = read(KEEP_SEARCHES);
        hideOwnEffectParticles = read(HIDE_OWN_EFFECT_PARTICLES);
        stripLogsOnlyWithShift = read(STRIP_LOGS_ONLY_WITH_SHIFT);
        ghostIngredientRecipes = read(GHOST_INGREDIENT_RECIPES);
        keepFlyingOnGround = read(KEEP_FLYING_ON_GROUND);
        noHotbarWrap = read(NO_HOTBAR_WRAP);
        noExperimentalWarnings = read(NO_EXPERIMENTAL_WARNINGS);
        loaded = true;
        if (!keepSearches) {
            creativeSearch = "";
            RECIPE_SEARCHES.clear();
        }
    }

    private static void ensureLoaded() {
        if (!loaded) {
            reload();
        }
    }

    private static boolean read(String key) {
        return !"false".equalsIgnoreCase(HelperSettings.get(key, "true").trim());
    }
}
