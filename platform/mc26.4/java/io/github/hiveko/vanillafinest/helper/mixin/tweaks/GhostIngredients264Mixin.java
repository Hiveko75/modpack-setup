package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import java.util.ArrayDeque;
import java.util.Deque;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.GhostIngredients;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ghost ingredient recipes, 26.4: as {@code GhostIngredientsMixin}, but 26.4 finds the slot under the mouse through a
 * slot widget, and placing a recipe returns nothing.
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class GhostIngredients264Mixin {
    @Unique private final Deque<RecipeDisplayId> vanillaFinest$history = new ArrayDeque<>();

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$clickGhost(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!Tweaks.ghostIngredientRecipes() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return;
        }
        RecipeBookComponent<?> book = vanillaFinest$book();
        if (book == null) {
            return;
        }
        SlotWidget hovered = ((HoveredSlot264Invoker) this).vanillaFinest$getHoveredSlot();
        GhostIngredients.Found found = GhostIngredients.recipeForGhostIn(book,
                hovered == null ? null : hovered.slot(), Minecraft.getInstance().level);
        if (found == null) {
            return;
        }
        RecipeDisplayId current = ((RecipeBookComponentAccessor) book).vanillaFinest$lastPlacedRecipe();
        if (current != null && !current.equals(found.id())) {
            vanillaFinest$history.push(current);
        }
        ((RecipePlace264Invoker) book).vanillaFinest$tryPlaceRecipe(found.collection(), found.id(), event.hasShiftDown());
        cir.setReturnValue(true);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$back(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!Tweaks.ghostIngredientRecipes() || event.key() != InputConstants.KEY_BACKSPACE
                || vanillaFinest$history.isEmpty()) {
            return;
        }
        RecipeBookComponent<?> book = vanillaFinest$book();
        if (book == null) {
            return;
        }
        EditBox search = ((RecipeBookComponentAccessor) book).vanillaFinest$searchBox();
        if (search != null && search.isFocused()) {
            return; // Backspace edits the search text
        }
        GhostIngredients.Found previous = GhostIngredients.find(book, vanillaFinest$history.pop());
        if (previous != null) {
            ((RecipePlace264Invoker) book).vanillaFinest$tryPlaceRecipe(previous.collection(), previous.id(), false);
            cir.setReturnValue(true);
        }
    }

    @Unique
    private RecipeBookComponent<?> vanillaFinest$book() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.isSpectator()) {
            return null;
        }
        RecipeBookComponent<?> book = ((AbstractRecipeBookScreenAccessor) this).vanillaFinest$recipeBook();
        return book != null && book.isVisible() ? book : null;
    }
}
