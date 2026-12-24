package io.github.connerkward.ropeunify.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.yyon.grapplinghook.client.ModKeys;
import com.yyon.grapplinghook.client.physics.controller.GrapplingHookPhysicsController;
import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Jump in mid-swing keeps the rope. Against a ledge, at the top of the rope or on the ground it still jumps off; a key of its own for "Jump and Detach" always lets go. */
@Pseudo
@Mixin(value = GrapplingHookPhysicsController.class, remap = false)
public abstract class HookJumpMixin {
    @Shadow public LivingEntity holder;

    /** Time since the last rope jump: "just now" is Skybound's own way to say no. */
    @ModifyExpressionValue(method = "updatePlayerPos", at = @At(value = "INVOKE", target = "Lcom/yyon/grapplinghook/client/GrappleModClient;getTimeSinceLastRopeJump(Lnet/minecraft/world/level/Level;)J"))
    private long ropeunify$keepRope(long since, @Local GrapplinghookEntity hook) {
        if (!RopeUnifyConfig.JUMP_KEEPS_ROPE.get() || !ModKeys.DETACH.modMapping().isUnbound()) return since;
        boolean atLedge = holder.onGround() || holder.horizontalCollision || holder.verticalCollision || hook.ropeLength < 1 && holder.getY() < hook.getY();
        return atLedge ? since : Long.MIN_VALUE;
    }
}
