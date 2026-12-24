package io.github.connerkward.ropeunify.event;

import com.evandev.zipline.registry.ZiplineTags;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineSystem;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.ZipRider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * THE one rope interaction. With an empty hand on any rope you hang from it and climb or swing ({@link io.github.connerkward.ropeunify.entity.RopeHang}). Hold a pickaxe, hoe or wrench (item tag zipline:attachment) and right-click any line you look at, Ropeway
 * rope/cable or Reconnectible Chains/Rezipped, and you ride it. Ropeway lines are ridden by Ropeway's own rider entity (winch, line
 * hopping, sounds kept); Chains lines by {@link LineCart} in pulley form on Ropeway's physics. Controls on both: S brakes, sneak lets go,
 * jump lets go with a forward launch. Highest priority and cancelling, so exactly one thing handles the click.
 */
public final class RideInteraction {
    public static final ResourceLocation TROLLEY_ID = ResourceLocation.parse("ropeway:trolley");

    private RideInteraction() {}

    public static boolean isRideTool(ItemStack s) { return !s.isEmpty() && (s.is(ZiplineTags.ATTACHMENT) || isTrolley(s)); }

    /** The Ropeway trolley (the pulley): rides exactly like a pickaxe, but faster on Chains lines. */
    public static boolean isTrolley(ItemStack s) {
        return !s.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).equals(TROLLEY_ID);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onItem(PlayerInteractEvent.RightClickItem e) {
        if (handle(e.getEntity(), e.getItemStack())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide)); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND && !isRideTool(e.getItemStack())) return;
        if (handle(e.getEntity(), e.getItemStack())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide)); }
    }

    /** @return true if the click was on a line with a ride tool (handled, whether or not the mount worked). */
    public static boolean handle(Player p, ItemStack tool) {
        boolean hands = p.getMainHandItem().isEmpty() && tool.isEmpty() && !p.isShiftKeyDown() && !p.getAbilities().flying;
        if (!hands && !isRideTool(tool) || p.isSpectator() || p.isPassenger()) return false;
        LineSystem.Hit hit = LineSystem.pick(p, p.blockInteractionRange());
        if (hit == null) return false;
        if (hands) {
            if (p.level() instanceof ServerLevel) io.github.connerkward.ropeunify.entity.RopeHang.grab(p, hit.line(), hit.s());
            return true;
        }
        if (p.level() instanceof ServerLevel) mount(p, hit.line(), hit.point(), hit.s(), isTrolley(tool));
        return true;
    }

    /** Server side: put the entity on the line. Ropeway lines get Ropeway's rider, any other line the pulley. */
    public static boolean mount(net.minecraft.world.entity.Entity who, Line line, net.minecraft.world.phys.Vec3 point, double s) {
        return mount(who, line, point, s, false);
    }

    /** As above; fast = a trolley rider, whose Chains-line speed cap is multiplied by the config trolleySpeedMultiplier. */
    public static boolean mount(net.minecraft.world.entity.Entity who, Line line, net.minecraft.world.phys.Vec3 point, double s, boolean fast) {
        RopeLine rl = RopewayLines.raw(line);
        if (rl != null) return ZipRider.mount(who, rl, point);
        if (!(who.level() instanceof ServerLevel sl)) return false;
        if (line.length() < 2.0) return false;
        LineCart c = RopeUnify.PULLEY_ENTITY.get().create(sl);
        if (c == null) return false;
        c.attach(line, s);
        c.fast = fast;
        sl.addFreshEntity(c);
        if (!who.startRiding(c, true)) { c.discard(); return false; }
        sl.playSound(null, c.getX(), c.getY(), c.getZ(), net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    /** An empty hand used on nothing is known to the client alone, so it says so. */
    public record Grab() implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        public static final Type<Grab> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RopeUnify.ID, "grab"));
        @Override public Type<Grab> type() { return TYPE; }
    }

    public static void payloads(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(Grab.TYPE, net.minecraft.network.codec.StreamCodec.unit(new Grab()), (g, c) -> handle(c.player(), ItemStack.EMPTY));
    }

    @SubscribeEvent
    public static void onEmpty(PlayerInteractEvent.RightClickEmpty e) {
        if (e.getHand() == InteractionHand.MAIN_HAND && handle(e.getEntity(), ItemStack.EMPTY)) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Grab());
    }
}
