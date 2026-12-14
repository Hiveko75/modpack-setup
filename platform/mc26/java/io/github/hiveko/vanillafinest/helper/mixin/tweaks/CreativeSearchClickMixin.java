package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keep searches, creative inventory: a right click on the visible search field empties it. The right mouse button
 * is the game's own constant: Minecraft numbers the buttons differently from 26.3 on (right is 1 before, 3 after).
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeSearchClickMixin {
    @Shadow private EditBox searchBox;

    @Shadow
    private void refreshSearchResults() {
        throw new AssertionError(); // replaced by the game's own method
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$rightClickClears(MouseButtonEvent event, boolean doubleClick,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (Tweaks.keepSearches() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && searchBox != null
                && searchBox.isVisible() && searchBox.isMouseOver(event.x(), event.y())) {
            searchBox.setValue("");
            refreshSearchResults();
            cir.setReturnValue(true);
        }
    }
}
