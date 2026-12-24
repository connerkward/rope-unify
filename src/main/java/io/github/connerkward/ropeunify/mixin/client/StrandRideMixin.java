package io.github.connerkward.ropeunify.mixin.client;

import dev.simulated_team.simulated.content.blocks.rope.strand.client.ZiplineClientManager;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aeronautics' own rope ride (a wrench, held) is off: one click, one ride, on every line. Cutting a rope with shears is left as it is. */
@Pseudo
@Mixin(value = ZiplineClientManager.class, remap = false)
public abstract class StrandRideMixin {
    @Inject(method = "embark", at = @At("HEAD"), cancellable = true)
    private static void ropeunify$oneRide(UUID rope, CallbackInfo ci) { ci.cancel(); }
}
