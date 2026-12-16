package io.github.connerkward.ropeunify.mixin;

import io.github.connerkward.ropeunify.RopeUnifyConfig;
import io.github.pozzitiv4ik.ropeway.common.Ride;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Ropeway lets W pull the rider along the line (Ride.step's pull arg). Zeroed: gravity only, like Rezipped's realistic physics. The winch is separate and stays. */
@Mixin(value = Ride.class, remap = false)
public abstract class RideMixin {
    @ModifyVariable(method = "step", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static double ropeunify$noHandPull(double pull) {
        return RopeUnifyConfig.HAND_PULL.get() ? pull : 0.0;
    }
}
