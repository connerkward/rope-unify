// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.test;

import com.mojang.logging.LogUtils;
import io.github.connerkward.ropeunify.entity.RopeHang;
import io.github.connerkward.ropeunify.event.RideInteraction;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.connerkward.ropeunify.mixin.LivingEntityAccessor;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.GrappleHook;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModBlocks;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModItems;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bare hands on a rope: up, down, along, swinging, off again; and a hook sent with a bow. */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class HangTests {
    /** A ledge at y 12 with {@code n} blocks of unrolled Ropeway rope under its edge at x 5, z 5. Returns the rope's top block. */
    static BlockPos rope(GameTestHelper h, int n) {
        for (int x = 2; x <= 5; x++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, 12, z), Blocks.OAK_PLANKS);
        for (int i = 0; i < n; i++) h.getLevel().setBlock(h.absolutePos(new BlockPos(5, 11 - i, 5)), ModBlocks.ROPE.get().defaultBlockState(), 2);
        return h.absolutePos(new BlockPos(5, 11, 5));
    }

    static Player bare(GameTestHelper h, Vec3 feet, Vec3 at) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(feet);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, at);
        return p;
    }

    static RopeHang grab(GameTestHelper h, Player p) {
        h.assertTrue(RideInteraction.handle(p, ItemStack.EMPTY), "no rope taken hold of");
        h.assertTrue(p.getVehicle() instanceof RopeHang, "bare hands do not hang on the rope: " + p.getVehicle());
        return (RopeHang) p.getVehicle();
    }

    static void each(GameTestHelper h, Consumer<Long> c) { h.onEachTick(() -> c.accept(h.getTick())); }

    static void log(String s, Object... a) { LogUtils.getLogger().info("[hang] " + String.format(java.util.Locale.ROOT, s, a)); }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void climbsUpAndStepsOff(GameTestHelper h) {
        BlockPos top = rope(h, 8);
        Vec3 r = Vec3.atCenterOf(top.below(6));
        Player p = bare(h, r.add(1.5, -1.6, 0), r);
        RopeHang g = grab(h, p);
        double from = g.getY();
        p.setXRot(-80);
        p.zza = 1;
        h.succeedWhen(() -> {
            h.assertTrue(p.getVehicle() == null, "still on the rope at " + g.getY() + " from " + from);
            log("off the top at %s, ledge top %d", p.position(), top.getY() + 2);
            h.assertTrue(p.getY() >= top.getY() + 2 - 0.01, "not up on the ledge: " + p.position());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void climbsDownAndHangsAtTheEnd(GameTestHelper h) {
        BlockPos top = rope(h, 6);
        Vec3 r = Vec3.atCenterOf(top.below(1));
        Player p = bare(h, r.add(1.5, -1.6, 0), r);
        RopeHang g = grab(h, p);
        p.setXRot(80);
        p.zza = 1;
        h.runAfterDelay(60, () -> {
            h.assertTrue(p.getVehicle() == g, "fell off the low end");
            h.assertTrue(Math.abs(g.getY() - (top.getY() - 4.75)) < 0.3, "not at the low end: " + (top.getY() - g.getY()));
            h.succeed();
        });
    }

    /** Down a rope that reaches the ground: stood on it, not in it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void climbsDownToTheGround(GameTestHelper h) {
        BlockPos top = rope(h, 8);
        h.setBlock(new BlockPos(5, 3, 5), Blocks.STONE);
        Vec3 r = Vec3.atCenterOf(top.below(3));
        Player p = bare(h, r.add(1.5, -1.6, 0), r);
        grab(h, p);
        p.setXRot(80);
        p.zza = 1;
        double floor = h.absolutePos(new BlockPos(0, 4, 0)).getY();
        h.succeedWhen(() -> h.assertTrue(p.getVehicle() == null && Math.abs(p.getY() - floor) < 0.2, "at " + (p.getY() - floor) + " over the ground, on " + p.getVehicle()));
    }

    /** Pushed in time with the swing it goes wide, stays on the rope's length, and jump carries the speed away. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void swingsAndLeaps(GameTestHelper h) {
        BlockPos top = rope(h, 8);
        Vec3 pivot = new Vec3(top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5), r = Vec3.atCenterOf(top.below(5));
        Player p = bare(h, r.add(1.5, -1.6, 0), r);
        RopeHang g = grab(h, p);
        p.setXRot(0);
        p.setYRot(0);   // to +z
        double[] m = {0, 0, 0};
        each(h, k -> {
            if (p.getVehicle() != g) return;
            double dz = g.getZ() - g.zo;
            m[0] = Math.max(m[0], Math.abs(g.getZ() - pivot.z));
            if (g.swings()) m[1] = Math.max(m[1], Math.abs(g.position().distanceTo(pivot) - g.held()));
            p.zza = k < 10 || dz > 0 ? 1 : -1;
            if (k > 120 && dz > 0.2 && Math.abs(g.getZ() - pivot.z) < 0.6) { m[2] = dz; ((LivingEntityAccessor) p).ropeunify$setJumping(true); }
        });
        h.succeedWhen(() -> {
            h.assertTrue(m[2] > 0 && p.getVehicle() == null, "no leap; widest " + m[0]);
            log("swing on %.1f of rope: widest %.1f, off the arc by %.2f, let go at %.2f, flies %s", g.held(), m[0], m[1], m[2], p.getDeltaMovement());
            h.assertTrue(m[0] > 2 && m[1] < 0.1, "swing too small or the rope stretches: " + m[0] + " " + m[1]);
            h.assertTrue(p.getDeltaMovement().z > m[2] * 0.8, "the leap loses the swing: " + p.getDeltaMovement());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWallStopsTheSwing(GameTestHelper h) {
        BlockPos top = rope(h, 8);
        for (int x = 3; x <= 8; x++) for (int y = 2; y <= 11; y++) h.setBlock(new BlockPos(x, y, 7), Blocks.STONE);
        Vec3 r = Vec3.atCenterOf(top.below(5));
        Player p = bare(h, r.add(1.5, -1.6, 0), r);
        RopeHang g = grab(h, p);
        p.setXRot(0);
        p.setYRot(0);
        p.zza = 1;
        double wall = h.absolutePos(new BlockPos(0, 0, 7)).getZ();
        each(h, k -> h.assertTrue(g.getZ() < wall - 0.2, "into the wall"));
        h.runAfterDelay(100, () -> { h.assertTrue(g.swings(), "does not swing"); h.succeed(); });
    }

    /** A cable between posts is hung on and gone along, not swung on. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void alongACable(GameTestHelper h) {
        RopeLine rl = RopeUnifyTests.ropewayLine(h, 14, 8, 8);
        h.runAfterDelay(3, () -> {
            Line l = RopewayLines.wrap(rl);
            Player p = RopeUnifyTests.playerLooking(h, l, ItemStack.EMPTY);
            RopeHang g = grab(h, p);
            double x = g.getX();
            p.setYRot(-90);   // to +x
            p.setXRot(0);
            p.zza = 1;
            h.runAfterDelay(30, () -> {
                h.assertTrue(p.getVehicle() == g && !g.swings(), "off the cable, or swinging on it");
                h.assertTrue(g.getX() - x > 2 && g.getX() - x < 4, "went along " + (g.getX() - x));
                p.setYRot(0);
                h.runAfterDelay(10, () -> { h.assertTrue(!g.swings(), "swings on a taut cable"); h.succeed(); });
            });
        });
    }

    /** With a grappling hook in the other hand, a bow sends the hook and not the arrow; without one, the arrow flies as ever. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hookFromABow(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        Player p = bare(h, h.absoluteVec(new Vec3(2.5, 6, 2.5)), h.absoluteVec(new Vec3(12, 10, 2.5)));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        Arrow plain = arrow(l, p);
        h.assertTrue(l.addFreshEntity(plain) && !plain.isRemoved(), "a bow alone no longer shoots");
        plain.discard();
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.GRAPPLING_HOOK.get()));
        Arrow a = arrow(l, p);
        h.assertTrue(!l.addFreshEntity(a), "the arrow flies along with the hook");
        GrappleHook hook = GrappleHook.of(p);
        h.assertTrue(hook != null, "no hook in the air");
        log("hook leaves at %.2f", hook.getDeltaMovement().length());
        h.assertTrue(hook.getDeltaMovement().length() > 2.8, "no faster than by hand: " + hook.getDeltaMovement().length());
        hook.discard();
        h.succeed();
    }

    static Arrow arrow(ServerLevel l, Player p) {
        Arrow a = new Arrow(EntityType.ARROW, l);
        a.setOwner(p);
        a.setPos(p.getEyePosition());
        a.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 3, 0);
        return a;
    }
}
