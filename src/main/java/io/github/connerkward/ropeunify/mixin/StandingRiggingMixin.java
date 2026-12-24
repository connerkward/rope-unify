package io.github.connerkward.ropeunify.mixin;

import com.enzonic.aeronauticswinds.sail.rigging.StandingRigging;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.connerkward.ropeunify.OneRope;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** A line taken down gives back the one rope. */
@Pseudo
@Mixin(value = StandingRigging.class, remap = false)
public abstract class StandingRiggingMixin {
    @WrapOperation(method = "drops", at = @At(value = "NEW", target = "(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/item/ItemStack;"), require = 1)
    private static ItemStack ropeunify$rope(ItemLike tarred, int n, Operation<ItemStack> original) { return original.call(OneRope.rope(), n); }
}
