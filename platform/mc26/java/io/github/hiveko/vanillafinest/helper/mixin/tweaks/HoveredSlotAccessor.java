package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The slot under the mouse (1.21.11 to 26.3; 26.4 has a slot widget instead). */
@Mixin(AbstractContainerScreen.class)
public interface HoveredSlotAccessor {
    @Accessor("hoveredSlot")
    Slot vanillaFinest$hoveredSlot();
}
