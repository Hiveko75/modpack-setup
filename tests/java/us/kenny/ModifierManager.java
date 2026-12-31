package us.kenny;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;

/** Stands in for Multi Key Bindings, which this mod only looks up by name: the same names, none of its code. */
public final class ModifierManager {
    private static Map<String, List<InputConstants.Key>> modifiers = Map.of();

    private ModifierManager() {}

    /** The modifiers of each action from now on. */
    public static void use(Map<String, List<InputConstants.Key>> all) {
        modifiers = Map.copyOf(all);
    }

    /** From now on a version that cannot name them. */
    public static void different() {
        modifiers = null;
    }

    public static Map<String, List<InputConstants.Key>> getAllModifiers() {
        if (modifiers == null) throw new IllegalStateException("another version");
        return modifiers;
    }
}
