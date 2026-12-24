package io.github.connerkward.ropeunify.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.connerkward.ropeunify.OneRope;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Aeronautics' preview of a rope being strung, with the one rope in hand. */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.content.items.rope.RopeItem.ClientRopeItemHandler", remap = false)
public abstract class ShipRopeClientMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean ropeunify$rope(boolean coupling, @Local ItemStack held) { return coupling || OneRope.is(held.getItem()); }
}
