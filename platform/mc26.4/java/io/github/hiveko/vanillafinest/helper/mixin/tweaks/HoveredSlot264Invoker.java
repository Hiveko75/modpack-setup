package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The slot widget under the mouse (26.4). */
@Mixin(AbstractContainerScreen.class)
public interface HoveredSlot264Invoker {
    @Invoker("getHoveredSlot")
    SlotWidget vanillaFinest$getHoveredSlot();
}
