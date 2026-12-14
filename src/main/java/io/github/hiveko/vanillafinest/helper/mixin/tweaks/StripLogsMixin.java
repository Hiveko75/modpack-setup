package io.github.hiveko.vanillafinest.helper.mixin.tweaks;

import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import io.github.hiveko.vanillafinest.helper.tweaks.AxeStrip;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Strip logs only with Shift: right-clicking a strippable block with an axe without Shift does nothing (FAIL, so the
 * game does not try the other hand either). Other axe uses (scraping and unwaxing copper) are not touched. Works on
 * the player's side, so on servers too.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class StripLogsMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void vanillaFinest$onlyWithShift(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                             CallbackInfoReturnable<InteractionResult> cir) {
        if (!Tweaks.stripLogsOnlyWithShift() || player == null || hit == null || player.isShiftKeyDown()) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.isEmpty() && AxeStrip.wouldStrip(stack, player.level(), hit.getBlockPos())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
