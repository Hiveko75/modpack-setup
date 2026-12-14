package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.SlotSelectTime;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The ghost items per slot and the clock that cycles through their alternatives. */
@Mixin(GhostSlots.class)
public interface GhostSlotsAccessor {
    @Accessor("ingredients")
    Reference2ObjectMap<Slot, ?> vanillaFinest$ingredients();

    @Accessor("slotSelectTime")
    SlotSelectTime vanillaFinest$slotSelectTime();
}
