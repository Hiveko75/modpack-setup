package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keep searches, recipe book, 26.4: as {@code RecipeSearchMixin}, but in 26.4 the search field tells the recipe book
 * about every change itself (its responder), so setting the text is enough, and the book is a widget whose
 * visibility comes from AbstractWidget.
 */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeSearch264Mixin {
    @Shadow private EditBox searchBox;
    @Shadow @Final protected RecipeBookMenu menu;

    @Inject(method = "initVisuals", at = @At("TAIL"))
    private void vanillaFinest$restore(CallbackInfo ci) {
        RecipeBookType type = vanillaFinest$type();
        if (!Tweaks.keepSearches() || searchBox == null || type == null) {
            return;
        }
        String kept = Tweaks.RECIPE_SEARCHES.get(type);
        if (kept != null && !kept.equals(searchBox.getValue())) {
            searchBox.setValue(kept); // the responder updates the recipe list
        }
    }

    @Inject(method = "checkSearchStringUpdate", at = @At("TAIL"))
    private void vanillaFinest$save(String text, CallbackInfo ci) {
        RecipeBookType type = vanillaFinest$type();
        if (Tweaks.keepSearches() && searchBox != null && type != null) {
            Tweaks.RECIPE_SEARCHES.put(type, searchBox.getValue());
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$rightClickClears(MouseButtonEvent event, boolean doubleClick,
                                               CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (Tweaks.keepSearches() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT
                && ((AbstractWidget) (Object) this).isVisible()
                && mc.player != null && !mc.player.isSpectator() && searchBox != null && searchBox.isVisible()
                && searchBox.isMouseOver(event.x(), event.y())) {
            searchBox.setValue("");
            searchBox.setFocused(true);
            cir.setReturnValue(true);
        }
    }

    private RecipeBookType vanillaFinest$type() {
        return menu == null ? null : menu.getRecipeBookType();
    }
}
