package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import java.util.List;

import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The recipe book's ghost slots, recipes, tabs, search field and last placed recipe (1.21.11 and 26.x). */
@Mixin(RecipeBookComponent.class)
public interface RecipeBookComponentAccessor {
    @Accessor("ghostSlots")
    GhostSlots vanillaFinest$ghostSlots();

    @Accessor("book")
    ClientRecipeBook vanillaFinest$book();

    @Accessor("tabInfos")
    List<RecipeBookComponent.TabInfo> vanillaFinest$tabInfos();

    @Accessor("searchBox")
    EditBox vanillaFinest$searchBox();

    @Accessor("lastPlacedRecipe")
    RecipeDisplayId vanillaFinest$lastPlacedRecipe();
}
