package io.github.connerkward.ropeunify.mixin;

import io.github.connerkward.ropeunify.OneRope;
import io.github.connerkward.ropeunify.RigRope;
import io.github.pozzitiv4ik.ropeway.v1_21_1.item.RopeItem;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ropeway's rope also rigs ships, see {@link OneRope}. */
@Mixin(value = RopeItem.class, remap = false)
public abstract class RopeItemMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void ropeunify$ships(UseOnContext c, CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult r = OneRope.useOn(c);
        if (r != null) cir.setReturnValue(r);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void ropeunify$letGo(Level l, Player p, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack s = p.getItemInHand(hand);
        if (OneRope.letGo(p, s)) cir.setReturnValue(InteractionResultHolder.sidedSuccess(s, l.isClientSide));
    }

    @Inject(method = "inventoryTick", at = @At("TAIL"))
    private void ropeunify$forget(ItemStack s, Level l, Entity e, int slot, boolean selected, CallbackInfo ci) {
        if (ModList.get().isLoaded("aeronauticswinds")) RigRope.tick(s, l, e, slot, selected);
    }

    @Inject(method = "appendHoverText", at = @At("TAIL"))
    private void ropeunify$says(ItemStack s, Item.TooltipContext c, List<Component> lines, TooltipFlag flag, CallbackInfo ci) { OneRope.tooltip(s, lines); }
}
