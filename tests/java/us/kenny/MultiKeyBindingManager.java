package us.kenny;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import us.kenny.core.MultiKeyBinding;

/** Stands in for Multi Key Bindings; see {@link ModifierManager}. */
public final class MultiKeyBindingManager {
    private static Map<String, List<MultiKeyBinding>> bindings = Map.of();

    private MultiKeyBindingManager() {}

    /** The extra keys of each action from now on. */
    public static void use(Map<String, List<MultiKeyBinding>> all) {
        bindings = Map.copyOf(all);
    }

    public static Collection<MultiKeyBinding> getKeyBindings(String action) {
        return bindings.getOrDefault(action, List.of());
    }
}
