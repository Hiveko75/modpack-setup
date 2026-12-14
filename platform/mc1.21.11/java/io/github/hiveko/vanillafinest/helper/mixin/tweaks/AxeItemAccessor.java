package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import java.util.Map;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads AxeItem's list of strippable blocks (up to 26.2). */
@Mixin(AxeItem.class)
public interface AxeItemAccessor {
    @Accessor("STRIPPABLES")
    static Map<Block, Block> vanillaFinest$strippables() {
        throw new AssertionError(); // replaced by Mixin
    }
}
