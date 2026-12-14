package io.github.hiveko.vanillafinest.helper.tweaks;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.hiveko.vanillafinest.helper.mixin.tweaks.GhostSlotAccessor;
import io.github.hiveko.vanillafinest.helper.mixin.tweaks.GhostSlotsAccessor;
import io.github.hiveko.vanillafinest.helper.mixin.tweaks.RecipeBookComponentAccessor;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.Level;

/**
 * Ghost ingredient recipes (1.21.11 and 26.x): finds the recipe for the missing ingredient shown in a slot of the
 * crafting grid. Only recipes this recipe book can place are searched (its own tabs), and a recipe the player can
 * craft right now is preferred over one that is missing ingredients itself. Same idea as Client Tweaks'
 * "Navigate to ghost ingredients" (BlayTheNinth), written here on its own.
 */
public final class GhostIngredients {
    private GhostIngredients() {}

    /** A recipe and the recipe book collection it belongs to. */
    public record Found(RecipeCollection collection, RecipeDisplayId id) {}

    /** The recipe for the ghost item in this slot, or null when the slot shows no ghost ingredient. */
    public static Found recipeForGhostIn(RecipeBookComponent<?> book, Slot slot, Level level) {
        if (book == null || slot == null || level == null || slot.hasItem()) {
            return null; // a real item covers the ghost one
        }
        RecipeBookComponentAccessor component = (RecipeBookComponentAccessor) book;
        GhostSlots ghostSlots = component.vanillaFinest$ghostSlots();
        if (ghostSlots == null) {
            return null;
        }
        GhostSlotsAccessor ghosts = (GhostSlotsAccessor) ghostSlots;
        Object ghost = ghosts.vanillaFinest$ingredients().get(slot);
        if (ghost == null || ((GhostSlotAccessor) ghost).vanillaFinest$isResultSlot()) {
            return null;
        }
        ItemStack shown = ((GhostSlotAccessor) ghost).vanillaFinest$getItem(ghosts.vanillaFinest$slotSelectTime().currentIndex());
        if (shown == null || shown.isEmpty()) {
            return null;
        }
        ClientRecipeBook recipes = component.vanillaFinest$book();
        if (recipes == null) {
            return null;
        }
        ContextMap context = SlotDisplayContext.fromLevel(level);
        Found firstMatch = null;
        for (RecipeCollection collection : collectionsOf(component, recipes)) {
            for (RecipeDisplayEntry entry : collection.getRecipes()) {
                for (ItemStack result : entry.resultItems(context)) {
                    if (ItemStack.isSameItemSameComponents(result, shown)) {
                        if (collection.isCraftable(entry.id())) {
                            return new Found(collection, entry.id());
                        }
                        if (firstMatch == null) {
                            firstMatch = new Found(collection, entry.id());
                        }
                        break;
                    }
                }
            }
        }
        return firstMatch;
    }

    /** The collection that holds a recipe, or null (for going back to a recipe placed earlier). */
    public static Found find(RecipeBookComponent<?> book, RecipeDisplayId id) {
        if (book == null || id == null) {
            return null;
        }
        RecipeBookComponentAccessor component = (RecipeBookComponentAccessor) book;
        ClientRecipeBook recipes = component.vanillaFinest$book();
        if (recipes == null) {
            return null;
        }
        for (RecipeCollection collection : collectionsOf(component, recipes)) {
            for (RecipeDisplayEntry entry : collection.getRecipes()) {
                if (id.equals(entry.id())) {
                    return new Found(collection, id);
                }
            }
        }
        return null;
    }

    private static Set<RecipeCollection> collectionsOf(RecipeBookComponentAccessor component, ClientRecipeBook recipes) {
        Set<RecipeCollection> all = new LinkedHashSet<>();
        List<RecipeBookComponent.TabInfo> tabs = component.vanillaFinest$tabInfos();
        if (tabs != null) {
            for (RecipeBookComponent.TabInfo tab : tabs) {
                all.addAll(recipes.getCollection(tab.category()));
            }
        }
        return all;
    }
}
