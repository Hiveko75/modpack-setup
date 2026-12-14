package io.github.hiveko.vanillafinest.helper.tweaks;

import io.github.hiveko.vanillafinest.helper.mixin.tweaks.AxeItemAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Up to 26.2 an axe is an AxeItem, and what it strips is its STRIPPABLES list (mods add to it through Fabric API). */
public final class AxeStrip {
    private AxeStrip() {}

    public static boolean wouldStrip(ItemStack stack, Level level, BlockPos pos) {
        if (level == null || pos == null || !(stack.getItem() instanceof AxeItem)) {
            return false;
        }
        var strippables = AxeItemAccessor.vanillaFinest$strippables();
        return strippables != null && strippables.containsKey(level.getBlockState(pos).getBlock());
    }
}
