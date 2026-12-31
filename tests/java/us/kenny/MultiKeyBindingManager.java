package us.kenny;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import us.kenny.core.MultiKeyBinding;

/** Stands in for Multi Key Bindings; see {@link ModifierManager}. */
public final class MultiKeyBindingManager {
    public static Map<String, List<MultiKeyBinding>> bindings = Map.of();

    private MultiKeyBindingManager() {}

    public static Collection<MultiKeyBinding> getKeyBindings(String action) {
        return bindings.getOrDefault(action, List.of());
    }
}
