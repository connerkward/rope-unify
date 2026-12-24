package io.github.connerkward.ropeunify.mixin;

import com.enzonic.aeronauticswinds.item.TarredRopeItem;
import com.enzonic.aeronauticswinds.sail.rigging.RiggingActions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.connerkward.ropeunify.OneRope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;

/** Atmospherics counts, takes and works its lines with the one rope. */
@Pseudo
@Mixin(value = RiggingActions.class, remap = false)
public abstract class RiggingActionsMixin {
    @WrapOperation(method = {"countRope", "takeRope", "clickHolder", "relevant", "use"}, constant = @Constant(classValue = TarredRopeItem.class), require = 8)
    private static boolean ropeunify$rope(Object item, Operation<Boolean> original) { return OneRope.is(item) || original.call(item); }
}
