package io.github.connerkward.ropeunify;

import io.github.pozzitiv4ik.ropeway.v1_21_1.block.AnchorBlock;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Ropeway's rope is the only rope (Conner, MM-D878): what it does depends on what is clicked. A mast, yard, stay fitting or cleat of Create Atmospherics: the rigging
 * its tarred rope made. A rope connector or winch of Create Aeronautics: the rope its coupling strung. Anything else: Ropeway's own. The tarred rope and the coupling
 * have no recipe, are in no creative tab, and turn into rope in a player's inventory.
 */
public final class OneRope {
    public static final ResourceLocation ROPE = ResourceLocation.parse("ropeway:rope");
    /** items that are rope now, and how much: what they were made of */
    private static final Map<ResourceLocation, Integer> WAS = Map.of(ResourceLocation.parse("aeronauticswinds:tarred_rope"), 1, ResourceLocation.parse("simulated:rope_coupling"), ShipRope.COST);

    private OneRope() {}

    static boolean rigging() { return ModList.get().isLoaded("aeronauticswinds"); }
    static boolean ships() { return ModList.get().isLoaded("simulated"); }

    public static Item rope() { return BuiltInRegistries.ITEM.get(ROPE); }
    public static boolean is(Object item) { return item == rope(); }

    /** null: Ropeway's own use of its rope */
    public static InteractionResult useOn(UseOnContext c) {
        ItemStack stack = c.getItemInHand();
        BlockState at = c.getLevel().getBlockState(c.getClickedPos());
        boolean sneaks = c.getPlayer() != null && c.getPlayer().isShiftKeyDown();
        if (rigging() && RigRope.started(stack)) return RigRope.useOn(c);
        if (ships()) {
            boolean first = ShipRope.started(stack);
            if (first && !sneaks && rigging() && RigRope.starts(at)) {   // a shroud begun at the rail, which is a rope connector
                RigRope.startAt(c.getLevel(), stack, ShipRope.takeStart(stack));
                return RigRope.useOn(c);
            }
            if (first || !sneaks && ShipRope.holds(c.getLevel(), c.getClickedPos())) return ShipRope.useOn(c);
        }
        if (!sneaks && rigging() && RigRope.starts(at) && !(at.getBlock() instanceof AnchorBlock)) return RigRope.useOn(c);
        return null;
    }

    /** sneaking in the air lets go of a first end */
    public static boolean letGo(Player p, ItemStack stack) {
        if (!p.isShiftKeyDown()) return false;
        boolean had = false;
        if (rigging() && RigRope.started(stack)) { RigRope.clear(stack); had = true; }
        if (ships() && ShipRope.started(stack)) { ShipRope.takeStart(stack); had = true; }
        return had;
    }

    public static void tooltip(ItemStack stack, List<Component> lines) {
        if (rigging() && RigRope.started(stack) || ships() && ShipRope.started(stack)) lines.add(Component.translatable("item.tradewind_ropeway_carts.rope.started").withStyle(ChatFormatting.GOLD));
        if (rigging()) lines.add(Component.translatable("item.tradewind_ropeway_carts.rope.rigging").withStyle(ChatFormatting.GRAY));
        if (ships()) lines.add(Component.translatable("item.tradewind_ropeway_carts.rope.ships", ShipRope.COST).withStyle(ChatFormatting.GRAY));
    }

    /** Tarred ropes and couplings somebody still has become rope. */
    public static void convert(Player p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            Integer each = WAS.get(BuiltInRegistries.ITEM.getKey(s.getItem()));
            if (each == null) continue;
            int n = s.getCount() * each, max = rope().getDefaultMaxStackSize();
            inv.setItem(i, new ItemStack(rope(), Math.min(n, max)));
            for (n -= max; n > 0; n -= max) inv.placeItemBackInInventory(new ItemStack(rope(), Math.min(n, max)));
        }
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post e) {
        if (!e.getEntity().level().isClientSide && e.getEntity().tickCount % 20 == 0) convert(e.getEntity());
    }

    static void hide(BuildCreativeModeTabContentsEvent e) {
        for (ResourceLocation id : WAS.keySet())
            if (BuiltInRegistries.ITEM.containsKey(id)) e.remove(new ItemStack(BuiltInRegistries.ITEM.get(id)), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }
}
