package io.github.connerkward.ropeunify.mixin.client;

import com.enzonic.aeronauticswinds.client.RiggingClient;
import com.enzonic.aeronauticswinds.client.SailClothClient;
import com.enzonic.aeronauticswinds.client.SailPlacementClient;
import com.enzonic.aeronauticswinds.item.TarredRopeItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.connerkward.ropeunify.OneRope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;

/** The ghost line, the gauge wheel and the clicks on a line, with the one rope in hand. */
@Pseudo
@Mixin(value = {RiggingClient.class, SailClothClient.class, SailPlacementClient.class}, remap = false)
public abstract class RigClientMixin {
    @WrapOperation(method = {"onScroll", "onInteract", "picksCloth", "tick"}, constant = @Constant(classValue = TarredRopeItem.class), require = 1)
    private static boolean ropeunify$rope(Object item, Operation<Boolean> original) { return OneRope.is(item) || original.call(item); }
}
