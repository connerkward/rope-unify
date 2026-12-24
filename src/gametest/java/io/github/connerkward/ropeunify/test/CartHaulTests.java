package io.github.connerkward.ropeunify.test;

import io.github.connerkward.ropeunify.LineBuilders;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Carts on a winch, and carts that roll out of loaded land (MM-163). */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class CartHaulTests {
    static LineCart chestCart(ServerLevel lv, Line l, double at) {
        LineCart c = new LineCart(RopeUnify.CHEST_ENTITY.get(), lv, LineCart.Kind.CHEST);
        c.attach(l, at);
        c.inventory.setItem(0, new ItemStack(Items.IRON_INGOT, 32));
        lv.addFreshEntity(c);
        return c;
    }

    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 500)
    public static void winchHaulsCartUpAndLetsItDown(GameTestHelper h) {
        RopeLine rl = RopeUnifyTests.ropewayLine(h, 14, 14, 4);
        BlockPos lever = rl.anchorA().north();
        h.getLevel().setBlock(rl.anchorA().below(), Blocks.STONE.defaultBlockState(), 3);
        h.getLevel().setBlock(rl.anchorA(), ModBlocks.ANCHOR.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR), 3);
        h.runAfterDelay(3, () -> {
            Line l = RopewayLines.wrap(rl);
            LineCart c = chestCart(h.getLevel(), l, l.length() - 1);
            double[] top = {0}, still = {0};
            h.runAfterDelay(100, () -> { top[0] = c.s; h.getLevel().setBlock(lever, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3); });
            h.runAfterDelay(200, () -> still[0] = c.s);
            h.runAfterDelay(230, () -> {
                h.assertTrue(top[0] > l.length() * 0.7, "without power it rests low, s=" + top[0]);
                h.assertTrue(c.s < 2.5, "the powered anchor pulls it to the top, s=" + c.s);
                h.assertTrue(c.s == still[0] && c.v == 0, "and it stands still there, s=" + still[0] + " then " + c.s + " v=" + c.v);
                h.getLevel().setBlock(lever, Blocks.AIR.defaultBlockState(), 3);
            });
            h.runAfterDelay(400, () -> {
                h.assertTrue(c.s > l.length() * 0.7, "power off: it rolls down again, s=" + c.s);
                h.assertTrue(c.inventory.getItem(0).getCount() == 32, "cargo kept");
                h.succeed();
            });
        });
    }

    static BlockPos post(GameTestHelper h, int x, int y, int z) {
        BlockPos p = h.absolutePos(new BlockPos(x, y, z));
        h.getLevel().setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
        h.getLevel().setBlock(p, ModBlocks.ANCHOR.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR), 3);
        return p;
    }

    static void power(GameTestHelper h, BlockPos anchor, boolean on) { h.getLevel().setBlock(anchor.north(), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState(), 3); }

    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 400)
    public static void cartGoesOnToTheNextLineButNotRoundACorner(GameTestHelper h) {
        BlockPos a = post(h, 1, 14, 4), b = post(h, 9, 10, 4), c = post(h, 17, 6, 4), side = post(h, 9, 7, 12);
        ServerLevel lv = h.getLevel();
        LineBuilders.ropeway(lv, a, b, false);
        LineBuilders.ropeway(lv, b, side, false);
        h.runAfterDelay(3, () -> {
            LineCart first = chestCart(lv, RopewayLines.wrap(io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines.between(lv, a, b)), 2);
            h.runAfterDelay(120, () -> {
                h.assertTrue(RopewayLines.raw(first.line()).endsAt(a), "a line off to the side is not taken");
                first.discard();
                LineBuilders.ropeway(lv, b, c, false);
            });
            h.runAfterDelay(125, () -> {
                LineCart second = chestCart(lv, RopewayLines.wrap(io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines.between(lv, a, b)), 2);
                h.runAfterDelay(200, () -> {
                    h.assertTrue(RopewayLines.raw(second.line()).endsAt(c), "it passed the post onto the next line");
                    h.assertTrue(second.position().distanceTo(Vec3.atCenterOf(c)) < 3 && second.v == 0, "and came to rest at the far end, " + second.position());
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 500)
    public static void winchStopsAtItsAnchorAndCrossesARidgeWithTwo(GameTestHelper h) {
        BlockPos a = post(h, 1, 5, 4), top = post(h, 9, 12, 4), c = post(h, 17, 5, 4);
        ServerLevel lv = h.getLevel();
        LineBuilders.ropeway(lv, a, top, false);
        LineBuilders.ropeway(lv, top, c, false);
        power(h, top, true);
        h.runAfterDelay(3, () -> {
            LineCart cart = chestCart(lv, RopewayLines.wrap(io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines.between(lv, a, top)), 2);
            cart.v = 0.01;
            h.runAfterDelay(120, () -> {
                h.assertTrue(cart.v == 0 && cart.position().distanceTo(Vec3.atCenterOf(top)) < 3, "it stands at the powered anchor, " + cart.position() + " v=" + cart.v);
                power(h, top, false);
            });
            h.runAfterDelay(240, () -> {
                h.assertTrue(cart.position().distanceTo(Vec3.atCenterOf(a)) < 4, "power off: back down the side it came from, " + cart.position());
                power(h, top, true);
                power(h, c, true);
            });
            h.runAfterDelay(400, () -> {
                h.assertTrue(cart.position().distanceTo(Vec3.atCenterOf(c)) < 4, "both powered: over the ridge and down, " + cart.position());
                h.succeed();
            });
        });
    }

    /** Both ways, because either knot can hold the link. */
    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 400)
    public static void cartGoesOnAlongChains(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        LineCart[] carts = new LineCart[2];
        BlockPos[] ends = new BlockPos[2];
        for (int i = 0; i < 2; i++) {
            int z = 9 + i * 4;
            BlockPos a = h.absolutePos(new BlockPos(1, 14, z)), b = h.absolutePos(new BlockPos(8, 10, z)), c = h.absolutePos(new BlockPos(15, 6, z));
            for (BlockPos p : new BlockPos[] {a, b, c}) lv.setBlock(p, Blocks.OAK_FENCE.defaultBlockState(), 3);
            h.assertTrue(i == 0 ? LineBuilders.chain(lv, a, b) && LineBuilders.chain(lv, b, c) : LineBuilders.chain(lv, b, a) && LineBuilders.chain(lv, c, b), "two chains strung");
            Vec3 high = Vec3.atCenterOf(a);
            Line l = RopeUnifyTests.chainsAt(lv, a).get(0);
            boolean near = l.point(0).distanceTo(high) < l.point(l.length()).distanceTo(high);
            carts[i] = chestCart(lv, l, near ? 1.5 : l.length() - 1.5);
            ends[i] = c;
        }
        h.runAfterDelay(300, () -> {
            for (int i = 0; i < 2; i++) h.assertTrue(!carts[i].isRemoved() && carts[i].position().distanceTo(Vec3.atCenterOf(ends[i])) < 4, "cart " + i + " passed the middle post, at " + carts[i].position() + ", end " + ends[i]);
            h.succeed();
        });
    }

    /** A 110 block cable in land nobody has loaded. The start is held only until the cart is rolling. */
    static LineCart farRun(GameTestHelper h, int x, int z, int height, java.util.function.Consumer<BlockPos> end) {
        ServerLevel lv = h.getLevel();
        BlockPos a = new BlockPos(x, height, z), b = new BlockPos(x + 110, height - 30, z);
        h.assertTrue(!lv.isPositionEntityTicking(a) && !lv.isPositionEntityTicking(b), "the land must start unloaded");
        ChunkPos start = new ChunkPos(a);
        lv.setChunkForced(start.x, start.z, true);
        lv.setBlock(a, ModBlocks.ANCHOR.get().defaultBlockState(), 3);
        lv.setBlock(b, ModBlocks.ANCHOR.get().defaultBlockState(), 3);
        RopeLine rl = LineBuilders.ropeway(lv, a, b, false);
        LineCart c = chestCart(lv, RopewayLines.wrap(rl), 2);
        end.accept(b);
        h.onEachTick(() -> { try { Thread.sleep(20); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });   // the test server runs ticks as fast as it can; land needs real time to load
        return c;
    }

    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 1200, batch = "carts_far")
    public static void cartCarriesItsLandAlong(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        BlockPos[] b = {null};
        LineCart c = farRun(h, 4008, 4008, 150, p -> {   // and a second cable straight on
            b[0] = p.offset(110, -30, 0);
            lv.setBlock(b[0], ModBlocks.ANCHOR.get().defaultBlockState(), 3);
            LineBuilders.ropeway(lv, p, b[0], false);
        });
        ChunkPos start = new ChunkPos(BlockPos.containing(4008, 0, 4008));
        double[] len = {c.line().length()};
        h.runAfterDelay(40, () -> lv.setChunkForced(start.x, start.z, false));
        h.runAfterDelay(1000, () -> {
            h.assertTrue(!lv.isPositionEntityTicking(b[0]), "a resting cart holds nothing: " + c.position() + " v=" + c.v + " " + c.getRemovalReason());
            h.assertTrue(c.getRemovalReason() != null && !c.getRemovalReason().shouldDestroy(), "it went to sleep with its land, not broke: " + c.getRemovalReason());
            h.assertTrue(c.getX() > 4008 + 200, "it crossed the unloaded land over both cables, " + c.position() + " s=" + c.s + " of " + len[0]);
            h.assertTrue(c.inventory.getItem(0).getCount() == 32, "with its cargo");
            h.succeed();
        });
    }

    @GameTest(template = RopeUnifyTests.T, timeoutTicks = 900, batch = "carts_wait")
    public static void cartWaitsAtTheEdgeWhenSwitchedOff(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        RopeUnifyConfig.CARTS_LOAD_CHUNKS.set(false);
        LineCart c = farRun(h, 8008, 8008, 150, p -> {});
        ChunkPos start = new ChunkPos(BlockPos.containing(8008, 0, 8008));
        h.runAfterDelay(300, () -> {
            RopeUnifyConfig.CARTS_LOAD_CHUNKS.set(true);
            boolean here = c.chunkPosition().equals(start), whole = !c.isRemoved();
            double s = c.s, v = c.v;
            h.assertTrue(here && whole, "it waits in the last loaded chunk, whole: " + c.position() + " " + c.getRemovalReason());
            h.assertTrue(s > 4 && v > 0, "at the edge and ready to go on, s=" + s + " v=" + v);
        });
        h.runAfterDelay(420, () -> {
            h.assertTrue(c.s > 60, "switched on again it rolls on, s=" + c.s);
            lv.setChunkForced(start.x, start.z, false);
            h.succeed();
        });
    }
}
