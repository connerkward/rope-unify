package io.github.connerkward.ropeunify;

import dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem;
import dev.simulated_team.simulated.index.SimDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** The rope as Create Aeronautics' rope between connectors and winches. Only touched when that mod is there. */
public final class ShipRope {
    /** what the coupling was made of; a rope taken down gives it back */
    public static final int COST = 3;

    private ShipRope() {}

    public static boolean started(ItemStack s) { return s.has(SimDataComponents.ROPE_FIRST_CONNECTION); }
    static BlockPos takeStart(ItemStack s) { return s.remove(SimDataComponents.ROPE_FIRST_CONNECTION); }
    static boolean holds(Level l, BlockPos p) { return RopeItem.getRopeHolder(l, p) != null; }

    static InteractionResult useOn(UseOnContext c) {
        ItemStack s = c.getItemInHand();
        boolean free = c.getPlayer() == null || c.getPlayer().hasInfiniteMaterials();
        if (!free && s.getCount() < COST && RopeItem.isValidRopeAttachment(c.getLevel(), c.getClickedPos()) && !c.getPlayer().isShiftKeyDown()) {
            c.getPlayer().displayClientMessage(Component.translatable("message.tradewind_ropeway_carts.rope.needs", COST), true);
            return InteractionResult.FAIL;
        }
        int had = s.getCount();
        InteractionResult r = BuiltInRegistries.ITEM.get(ResourceLocation.parse("simulated:rope_coupling")).useOn(c);
        if (!free && s.getCount() == had - 1) s.shrink(COST - 1);
        return r;
    }
}
