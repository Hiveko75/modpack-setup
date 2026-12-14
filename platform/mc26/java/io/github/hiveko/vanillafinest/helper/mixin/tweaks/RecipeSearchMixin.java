package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.Minecraft;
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
 * Keep searches, recipe book (1.21.11 to 26.3): each book (crafting, furnace, blast furnace, smoker) keeps its own
 * search while the game runs, and a right click on the search field empties it. The game builds a new recipe book
 * for every screen; the kept text is put back when its search field is made. 26.4 has its own version.
 */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeSearchMixin {
    @Shadow private EditBox searchBox;
    @Shadow @Final protected RecipeBookMenu menu;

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
    private void vanillaFinest$rightClickClears(MouseButtonEvent event, boolean doubleClick,
                                               CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (Tweaks.keepSearches() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && isVisible()
                && mc.player != null && !mc.player.isSpectator() && searchBox != null && searchBox.isVisible()
                && searchBox.isMouseOver(event.x(), event.y())) {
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
