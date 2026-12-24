package io.github.connerkward.ropeunify.test;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.line.ChainLines;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.ZipRider;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The playtest tour (tools/playtest-world/rope-config/unified/make_tour_stops.py) pre-places lines with /tradewind_ropeway_carts line (neither mod lets
 * /summon create its line entities). These tests run the same commands at test-local coordinates.
 */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class TourSetupTests {
    static long blockLong(BlockPos p) { return p.asLong(); }

    static void run(GameTestHelper h, String cmd) {
        var server = h.getLevel().getServer();
        var src = server.createCommandSourceStack().withLevel(h.getLevel()).withPermission(4).withSuppressedOutput();
        try { server.getCommands().getDispatcher().execute(cmd, src); }
        catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException("tour command failed: " + cmd + " -> " + e.getMessage(), e); }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tourSummonedRopewayLineIsRideableAndCartable(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 12, 3)), b = h.absolutePos(new BlockPos(14, 8, 3));
        run(h, "setblock " + a.getX() + " " + a.getY() + " " + a.getZ() + " ropeway:anchor[face=floor,facing=east,powered=false]");
        run(h, "setblock " + b.getX() + " " + b.getY() + " " + b.getZ() + " ropeway:anchor[face=floor,facing=east,powered=false]");
        run(h, "tradewind_ropeway_carts line cable " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ());
        var once = new java.util.concurrent.atomic.AtomicBoolean();
        h.runAfterDelay(3, () -> {
            if (!once.compareAndSet(false, true)) return;
            List<RopeLine> lines = h.getLevel().getEntitiesOfClass(RopeLine.class, new AABB(a).inflate(30), r -> r.anchorA().equals(a));
            h.assertTrue(lines.size() == 1, "one summoned Ropeway line, got " + lines.size());
            Line l = RopewayLines.wrap(lines.get(0));
            Player p = RopeUnifyTests.playerLooking(h, l, new ItemStack(Items.IRON_PICKAXE));
            RopeUnifyTests.rightClick(p);
            h.assertTrue(p.getVehicle() instanceof ZipRider, "pickaxe rides the summoned line, got " + p.getVehicle());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tourSummonedChainsLineIsRideableAndCartable(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 12, 5)), b = h.absolutePos(new BlockPos(14, 8, 5));
        run(h, "setblock " + a.getX() + " " + a.getY() + " " + a.getZ() + " minecraft:oak_fence");
        run(h, "setblock " + b.getX() + " " + b.getY() + " " + b.getZ() + " minecraft:oak_fence");
        run(h, "tradewind_ropeway_carts line chain " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ());
        h.runAfterDelay(3, () -> {
            List<Line> lines = RopeUnifyTests.chainsAt(h.getLevel(), a);
            h.assertTrue(lines.size() == 1, "one summoned Chains link, got " + lines.size());
            Player p = RopeUnifyTests.playerLooking(h, lines.get(0), new ItemStack(Items.IRON_PICKAXE));
            RopeUnifyTests.rightClick(p);
            h.assertTrue(p.getVehicle() instanceof LineCart c && c.kind == LineCart.Kind.PULLEY, "pickaxe rides the summoned chain, got " + p.getVehicle());
            h.succeed();
        });
    }

    /** A solid block under the line stops a cart like a buffer stop; removing it lets the cart go (the chest-cart tour stop). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void stopBlockHoldsCartUntilBroken(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 12, 3)), b = h.absolutePos(new BlockPos(14, 6, 3));
        BlockPos stop = h.absolutePos(new BlockPos(5, 10, 3));
        run(h, "setblock " + a.getX() + " " + a.getY() + " " + a.getZ() + " ropeway:anchor[face=floor,facing=east,powered=false]");
        run(h, "setblock " + b.getX() + " " + b.getY() + " " + b.getZ() + " ropeway:anchor[face=floor,facing=east,powered=false]");
        run(h, "tradewind_ropeway_carts line cable " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ());
        // three blocks wide: the GameTest area sits ~1e7 blocks out where Ropeway's float line positions are quantised to whole blocks, so the stop is a 3x3 wall
        for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++) h.getLevel().setBlock(stop.offset(0, dy, dz), Blocks.STONE_BRICKS.defaultBlockState(), 3);
        final LineCart[] cart = new LineCart[1];
        h.startSequence()
            .thenIdle(3)
            .thenExecute(() -> {
                Line l = RopewayLines.wrap(h.getLevel().getEntitiesOfClass(RopeLine.class, new AABB(a).inflate(30), r -> r.anchorA().equals(a)).get(0));
                Player p = RopeUnifyTests.playerLooking(h, l, new ItemStack(RopeUnify.ZIPLINE_CART_CHEST.get()));
                p.getItemInHand(InteractionHand.MAIN_HAND).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                cart[0] = RopeUnifyTests.cartNear(h, p);
                cart[0].s = 1.0;
                cart[0].v = 0;
            })
            .thenIdle(60)
            .thenExecute(() -> {
                LineCart c = cart[0];
                h.assertTrue(c.getX() < stop.getX() + 0.6 && Math.abs(c.v) < 0.05, "cart is held by the stop block, x=" + (c.getX() - stop.getX()) + " v=" + c.v + " s=" + c.s);
                for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++) h.getLevel().setBlock(stop.offset(0, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            })
            .thenIdle(80)
            .thenExecute(() -> h.assertTrue(cart[0].getX() > stop.getX() + 3, "after the block is gone the cart rolls on, x=" + (cart[0].getX() - stop.getX())))
            .thenSucceed();
    }
}
