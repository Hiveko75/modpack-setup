package io.github.hiveko.vanillafinest.helper.mixin.hotbar;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * No hotbar wrap on 1.21.1: here the mouse wheel moves the hotbar selection through {@code Inventory.swapPaint},
 * which wraps around; with the switch on the selection stops at the first and last slot instead. Not applied when
 * Disable Hotbar Wrap is installed ({@code MixinPlugin}).
 */
@Mixin(MouseHandler.class)
public abstract class HotbarNoWrap121Mixin {
    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
    private void vanillaFinest$stopAtEnds(Inventory inventory, double delta, Operation<Void> original) {
        if (!Tweaks.noHotbarWrap()) {
            original.call(inventory, delta);
            return;
        }
        int last = Inventory.getSelectionSize() - 1;
        inventory.selected = Math.max(0, Math.min(last, inventory.selected - (int) Math.signum(delta)));
    }
}
