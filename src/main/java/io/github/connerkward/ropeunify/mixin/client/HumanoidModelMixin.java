// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.mixin.client;

import io.github.connerkward.ropeunify.client.HangPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arms up while hanging from a rope. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ropeunify$hang(LivingEntity e, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) { HangPose.pose((HumanoidModel<?>) (Object) this, e, age); }
}
