package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep searches, recipe book, 1.21.1 (the old recipe book): as {@code RecipeSearchMixin} of the newer versions. */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeSearch121Mixin {
    @Shadow private EditBox searchBox;
    @Shadow protected RecipeBookMenu<?, ?> menu;

    @Shadow
    private void checkSearchStringUpdate() {
        throw new AssertionError(); // replaced by the game's own method
    }

    @Shadow
    public abstract boolean isVisible();

    @Inject(method = "initVisuals", at = @At("TAIL"))
    private void vanillaFinest$restore(CallbackInfo ci) {
        RecipeBookType type = vanillaFinest$type();
        if (!Tweaks.keepSearches() || searchBox == null || type == null) {
            return;
        }
        String kept = Tweaks.RECIPE_SEARCHES.get(type);
        if (kept != null && !kept.equals(searchBox.getValue())) {
            searchBox.setValue(kept);
            checkSearchStringUpdate();
        }
    }

    @Inject(method = "checkSearchStringUpdate", at = @At("TAIL"))
    private void vanillaFinest$save(CallbackInfo ci) {
        RecipeBookType type = vanillaFinest$type();
        if (Tweaks.keepSearches() && searchBox != null && type != null) {
            Tweaks.RECIPE_SEARCHES.put(type, searchBox.getValue());
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$rightClickClears(double mouseX, double mouseY, int button,
                                               CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (Tweaks.keepSearches() && button == InputConstants.MOUSE_BUTTON_RIGHT && isVisible()
                && mc.player != null && !mc.player.isSpectator() && searchBox != null && searchBox.isVisible()
                && searchBox.isMouseOver(mouseX, mouseY)) {
            searchBox.setValue("");
            searchBox.setFocused(true);
            checkSearchStringUpdate();
            cir.setReturnValue(true);
        }
    }

    private RecipeBookType vanillaFinest$type() {
        return menu == null ? null : menu.getRecipeBookType();
    }
}
