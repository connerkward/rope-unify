package io.github.connerkward.ropeunify.mixin;

import com.evandev.zipline.Cable;
import com.evandev.zipline.Cables;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rezipped starts a ride by "hold use, jump up to a cable" through Cables.getClosestCable (client-side movement). With the unified ride
 * (RideInteraction) the same click is handled once, for every line, by this mod; so Rezipped's own attach finds no cable.
 * Config replaceRezippedRiding=false gives Rezipped's native ride back (and then Chains lines are ridden twice, so only for A/B).
 */
@Mixin(value = Cables.class, remap = false)
public abstract class CablesMixin {
    @Inject(method = "getClosestCable", at = @At("HEAD"), cancellable = true)
    private static void ropeunify$noNativeRide(Level level, Vec3 pos, double radius, CallbackInfoReturnable<Cable> cir) {
        if (RopeUnifyConfig.REPLACE_REZIPPED_RIDING.get()) cir.setReturnValue(null);
    }
}
