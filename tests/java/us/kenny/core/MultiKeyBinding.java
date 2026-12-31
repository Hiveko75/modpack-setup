package us.kenny.core;

import com.mojang.blaze3d.platform.InputConstants;

/** Stands in for Multi Key Bindings; see {@link us.kenny.ModifierManager}. */
public record MultiKeyBinding(InputConstants.Key key) {
    public boolean isUnbound() {
        return key == null;
    }

    public InputConstants.Key getKey() {
        return key;
    }
}
