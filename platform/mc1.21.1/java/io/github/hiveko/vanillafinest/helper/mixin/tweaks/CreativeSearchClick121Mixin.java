package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep searches, creative inventory, 1.21.1: a right click on the visible search field empties it. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeSearchClick121Mixin {
    @Shadow private EditBox searchBox;

    @Shadow
    private void refreshSearchResults() {
        throw new AssertionError(); // replaced by the game's own method
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$rightClickClears(double mouseX, double mouseY, int button,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (Tweaks.keepSearches() && button == InputConstants.MOUSE_BUTTON_RIGHT && searchBox != null
                && searchBox.isVisible() && searchBox.isMouseOver(mouseX, mouseY)) {
            searchBox.setValue("");
            refreshSearchResults();
            cir.setReturnValue(true);
        }
    }
}
