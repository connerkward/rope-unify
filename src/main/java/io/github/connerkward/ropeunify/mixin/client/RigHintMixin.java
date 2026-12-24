package io.github.connerkward.ropeunify.mixin.client;

import com.enzonic.aeronauticswinds.client.SailPlacementClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.connerkward.ropeunify.RigRope;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** No "click to make fast" at a fence or connector, where the rope does not begin a rig. */
@Pseudo
@Mixin(value = SailPlacementClient.class, remap = false)
public abstract class RigHintMixin {
    @WrapOperation(method = "rope", at = @At(value = "INVOKE", target = "Lcom/enzonic/aeronauticswinds/sail/rigging/RigAnchors;anything(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean ropeunify$starts(BlockState at, Operation<Boolean> original, @Local(argsOnly = true) ItemStack held) { return original.call(at) && (RigRope.started(held) || RigRope.starts(at)); }
}
