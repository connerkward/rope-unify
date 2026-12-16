package io.github.connerkward.ropeunify.item;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.line.LineSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right-click a line (Ropeway or Chains) with the item to hang the cart on it where you point. */
public class LineCartItem extends Item {
    private final LineCart.Kind kind;

    public LineCartItem(Properties p, LineCart.Kind kind) {
        super(p);
        this.kind = kind;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        LineSystem.Hit hit = LineSystem.pick(player, player.blockInteractionRange());
        if (hit == null) return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel sl) {
            LineCart c = (kind == LineCart.Kind.CHEST ? RopeUnify.CHEST_ENTITY : RopeUnify.CART_ENTITY).get().create(sl);
            if (c == null) return InteractionResultHolder.fail(stack);
            c.attach(hit.line(), hit.s());
            sl.addFreshEntity(c);
            level.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 1.2f);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
