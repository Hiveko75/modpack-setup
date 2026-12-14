package io.github.hiveko.vanillafinest.helper.tweaks;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * From 26.3 an axe is any item whose block transformer component is minecraft:axe. Its first transform is the
 * stripping one (then copper scraping and unwaxing); it strips the block when that transform gives a new state for
 * it. The list comes from the game's data, so it is checked for being empty first.
 */
public final class AxeStrip {
    private AxeStrip() {}

    public static boolean wouldStrip(ItemStack stack, Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        Holder<BlockTransformer> transformer = stack.get(DataComponents.BLOCK_TRANSFORMER);
        if (transformer == null || !transformer.is(BlockTransformers.AXE)) {
            return false;
        }
        List<BlockTransformer.BlockTransformData> transforms = transformer.value().transforms();
        if (transforms.isEmpty()) {
            return false;
        }
        BlockStateProvider provider = transforms.get(0).blockStateProvider().value();
        return provider != null && provider.getOptionalState(level, level.getRandom(), pos) != null;
    }
}
