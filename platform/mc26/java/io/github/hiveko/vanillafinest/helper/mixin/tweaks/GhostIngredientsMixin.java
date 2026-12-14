package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import java.util.ArrayDeque;
import java.util.Deque;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.tweaks.GhostIngredients;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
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
 * Ghost ingredient recipes (1.21.11 to 26.3): a left click on a missing ingredient in the crafting grid places that
 * ingredient's recipe, the same as clicking it in the recipe book (Shift places as many as possible). Backspace goes
 * back to the recipe before, while the recipe book's search field is not being typed in. The way back is kept per
 * screen, so it starts empty each time a crafting screen opens. 26.4 has its own version.
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class GhostIngredientsMixin {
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
        Minecraft mc = Minecraft.getInstance();
        GhostIngredients.Found found = GhostIngredients.recipeForGhostIn(book,
                ((HoveredSlotAccessor) this).vanillaFinest$hoveredSlot(), mc.level);
        if (found == null) {
            return;
        }
        RecipeDisplayId current = ((RecipeBookComponentAccessor) book).vanillaFinest$lastPlacedRecipe();
        if (current != null && !current.equals(found.id())) {
            vanillaFinest$history.push(current);
        }
        ((RecipePlaceInvoker) book).vanillaFinest$tryPlaceRecipe(found.collection(), found.id(), event.hasShiftDown());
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
            ((RecipePlaceInvoker) book).vanillaFinest$tryPlaceRecipe(previous.collection(), previous.id(), false);
            cir.setReturnValue(true);
        }
    }

    /** The recipe book of this screen when it is open and usable, else null. */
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
