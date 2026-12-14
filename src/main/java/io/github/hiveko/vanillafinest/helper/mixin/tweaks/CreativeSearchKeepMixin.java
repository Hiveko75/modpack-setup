package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keep searches, creative inventory: the search tab keeps its text when the inventory is closed or another tab is
 * chosen. Minecraft empties the field whenever the search tab is selected; the kept text is put back right after.
 * While a tab is being selected the text is not saved, so that emptying does not overwrite it.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeSearchKeepMixin {
    @Shadow private EditBox searchBox;
    @Shadow private static CreativeModeTab selectedTab;

    @Shadow
    private void refreshSearchResults() {
        throw new AssertionError(); // replaced by the game's own method
    }

    @Unique private boolean vanillaFinest$selectingTab;

    @Inject(method = "selectTab", at = @At("HEAD"))
    private void vanillaFinest$selectStart(CreativeModeTab tab, CallbackInfo ci) {
        vanillaFinest$selectingTab = true;
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void vanillaFinest$restore(CreativeModeTab tab, CallbackInfo ci) {
        try {
            if (!Tweaks.keepSearches() || tab == null || tab.getType() != CreativeModeTab.Type.SEARCH
                    || searchBox == null) {
                return;
            }
            String kept = Tweaks.creativeSearch;
            if (kept != null && !kept.isBlank() && !kept.equals(searchBox.getValue())) {
                searchBox.setValue(kept);
                refreshSearchResults();
            }
        } finally {
            vanillaFinest$selectingTab = false; // also when something above failed
        }
    }

    @Inject(method = "refreshSearchResults", at = @At("HEAD"))
    private void vanillaFinest$save(CallbackInfo ci) {
        if (!Tweaks.keepSearches() || vanillaFinest$selectingTab || searchBox == null || selectedTab == null
                || selectedTab.getType() != CreativeModeTab.Type.SEARCH) {
            return;
        }
        Tweaks.creativeSearch = searchBox.getValue();
    }
}
