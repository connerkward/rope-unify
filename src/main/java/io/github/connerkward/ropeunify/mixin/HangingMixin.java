package io.github.connerkward.ropeunify.mixin;

import io.github.connerkward.ropeunify.ShipSide;
import io.github.pozzitiv4ik.ropeway.v1_21_1.block.Hanging;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** How far Ropeway's hanging rope and rope ladder let out: over a ship's side, down to the water or the quay. */
@Mixin(value = Hanging.class, remap = false)
public abstract class HangingMixin {
    @Inject(method = "freeBelow", at = @At("RETURN"), cancellable = true)
    private static void ropeunify$ship(LevelReader reader, BlockPos from, int max, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() > 0 && reader instanceof Level level && ModList.get().isLoaded("sable")) cir.setReturnValue(ShipSide.reach(level, from, cir.getReturnValue()));
    }
}
