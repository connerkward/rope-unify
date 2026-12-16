package io.github.connerkward.ropeunify.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("jumping") boolean ropeunify$isJumping();
    @Accessor("jumping") void ropeunify$setJumping(boolean b);
}
