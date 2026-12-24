package io.github.connerkward.ropeunify.mixin;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import io.github.connerkward.ropeunify.HookOnLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skybound's hook, only when Skybound is there: see {@link HookOnLine}. */
@Pseudo
@Mixin(value = GrapplinghookEntity.class, remap = false)
public abstract class GrapplinghookEntityMixin {
    @Unique private HookOnLine ropeunify$line;

    @Inject(method = "tick", at = @At("HEAD"))
    private void ropeunify$catchLine(CallbackInfo ci) {
        GrapplinghookEntity self = (GrapplinghookEntity) (Object) this;
        if (self.level().isClientSide) return;
        if (ropeunify$line == null) ropeunify$line = new HookOnLine();
        ropeunify$line.tick(self);
    }
}
