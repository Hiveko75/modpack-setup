package io.github.hiveko.vanillafinest.helper.mixin.flight;

import io.github.hiveko.vanillafinest.helper.tweaks.Tweaks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Keep flying on the ground: in creative mode your own player does not count as standing on the ground while
 * flying. The game ends flying when the player touches the ground (end of {@code LocalPlayer.aiStep}), and on the
 * ground it moves with walking speed instead of flying speed; both read {@code onGround()}, so with this flying
 * goes on along the floor until you switch it off (double jump). Only your own player on your side is changed, the
 * same thing A Minor Convenience's "Seamless creative flight" does for every player. Not applied when that mod is
 * installed ({@code MixinPlugin}).
 */
@Mixin(LocalPlayer.class)
public abstract class KeepFlyingMixin extends Entity {
    protected KeepFlyingMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean onGround() {
        Abilities abilities = ((LocalPlayer) (Object) this).getAbilities();
        if (abilities != null && abilities.flying && abilities.instabuild && Tweaks.keepFlyingOnGround()) {
            return false;
        }
        return super.onGround();
    }
}
