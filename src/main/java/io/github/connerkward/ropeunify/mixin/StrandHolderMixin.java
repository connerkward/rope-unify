package io.github.connerkward.ropeunify.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.connerkward.ropeunify.OneRope;
import io.github.connerkward.ropeunify.ShipRope;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** An Aeronautics rope taken down gives back the rope it was strung with. */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior", remap = false)
public abstract class StrandHolderMixin {
    @WrapOperation(method = "destroyRope", at = @At(value = "NEW", target = "(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack ropeunify$rope(ItemLike coupling, Operation<ItemStack> original) { return new ItemStack(OneRope.rope(), ShipRope.COST); }
}
