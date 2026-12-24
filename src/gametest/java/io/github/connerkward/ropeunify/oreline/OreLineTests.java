package io.github.connerkward.ropeunify.oreline;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Old ore lines: where they may stand, and that one stands whole with its carts on it. */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class OreLineTests {
    static final String T = "empty";

    /** A hill to the west (shelf at 120, hillside behind it), down to a plain at 80 by x = 60. */
    private static int hill(int x, int z) { return x < -10 ? 127 : x < 0 ? 120 : x > 60 ? 80 : 120 - x * 40 / 60; }

    @GameTest(template = T)
    public static void oreLinesAreOnByDefault(GameTestHelper h) {
        h.assertTrue(io.github.connerkward.ropeunify.RopeUnifyConfig.ORE_LINES.getDefault(), "Conner turned them on, 2026-12-24 (MM-173)");
        h.succeed();
    }

    @GameTest(template = T)
    public static void oreLineFindsASlope(GameTestHelper h) {
        Site s = Site.here(OreLineTests::hill, 0, 0, 0, 84, 63);
        h.assertTrue(s != null && s.top() == 120 && s.foot() == 80, "no line down a plain hillside: " + s);
        for (int turn = 1; turn < 4; turn++) {
            int t = turn;
            Heights turned = (x, z) -> switch (t) { case 1 -> hill(z, 0); case 2 -> hill(-x, 0); default -> hill(-z, 0); };
            Site r = Site.here(turned, 0, 0, turn, 84, 63);
            h.assertTrue(r != null && r.top() == 120, "none when the slope is turned " + turn);
            h.assertTrue(Site.here(OreLineTests::hill, 0, 0, turn, 84, 63) == null, "a line across or up the slope, turn " + turn);
        }
        h.assertTrue(Site.here((x, z) -> 80, 0, 0, 0, 84, 63) == null, "a line on flat land");
        h.assertTrue(Site.here((x, z) -> hill(x, z) - 25, 0, 0, 0, 84, 63) == null, "a loading tower in the sea");
        h.assertTrue(Site.here((x, z) -> x < -10 ? 120 : hill(x, z), 0, 0, 0, 84, 63) == null, "a mine without a hillside to go into");
        h.succeed();
    }

    @GameTest(template = T)
    public static void oreLineClearsTheGround(GameTestHelper h) {
        // a ridge half way down: the straight cable would drag over it, so a mast has to carry it across
        Heights ridge = (x, z) -> x >= 36 && x <= 48 ? 104 : hill(x, z);
        Site s = Site.here(ridge, 0, 0, 0, 84, 63);
        h.assertTrue(s != null && !s.masts().isEmpty(), "no mast over a ridge: " + s);
        for (Heights land : List.<Heights>of(OreLineTests::hill, ridge)) {
            List<int[]> a = Site.here(land, 0, 0, 0, 84, 63).anchors();
            for (int i = 0; i + 1 < a.size(); i++) {
                int[] p = a.get(i), q = a.get(i + 1);
                double span = Math.hypot(q[0] - p[0], q[1] - p[1]);
                h.assertTrue(span <= 96, "longer than Ropeway's steel cable goes: " + span);
                for (int u = p[0] + 8; u < q[0] - 6; u++) {
                    double t = (u - p[0]) / (double) (q[0] - p[0]), y = p[1] + (q[1] - p[1]) * t - 4 * Site.sag(span) * t * (1 - t);
                    h.assertTrue(y >= land.at(u, 0) + 3, "a rider would hit the ground at " + u);
                }
            }
        }
        h.succeed();
    }

    /** The whole thing in a world: every cable strung, nothing in the way of it, both carts rolled down and still on, loot in them. */
    @GameTest(template = T, timeoutTicks = 500)
    public static void oreLineStandsWithItsCarts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO).offset(0, 0, 600);
        Site s = new Site(o.getX(), o.getZ(), 1, 120, 60, 10, List.of(new int[] {60, 40}));
        OreLinePiece p = new OreLinePiece(s, "spruce", 42);
        BoundingBox b = p.getBoundingBox();
        for (int cx = (b.minX() >> 4) - 1; cx <= (b.maxX() >> 4) + 1; cx++) for (int cz = (b.minZ() >> 4) - 1; cz <= (b.maxZ() >> 4) + 1; cz++) { level.getChunk(cx, cz); level.setChunkForced(cx, cz, true); }
        ChunkPos.rangeClosed(new ChunkPos(b.minX() >> 4, b.minZ() >> 4), new ChunkPos(b.maxX() >> 4, b.maxZ() >> 4)).forEach(c ->
            p.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c, BlockPos.ZERO));
        AABB all = AABB.of(b).inflate(4);
        h.runAfterDelay(300, () -> {
            List<RopeLine> lines = level.getEntitiesOfClass(RopeLine.class, all);
            h.assertTrue(lines.size() == 2, lines.size() + " cables, not 2");
            for (RopeLine l : lines) for (double at = 1.5; at < l.span().pathLength() - 1.5; at += 0.5) {
                double[] q = new double[3]; l.span().pathPoint(at, q);
                for (int d = 0; d <= 2; d++) {
                    BlockPos c = BlockPos.containing(q[0], q[1] - d, q[2]);
                    h.assertTrue(level.getBlockState(c).getCollisionShape(level, c).isEmpty(), "in the way of the line: " + level.getBlockState(c) + " at " + c);
                }
            }
            List<LineCart> carts = level.getEntitiesOfClass(LineCart.class, all);
            h.assertTrue(carts.size() == 2 && carts.stream().allMatch(c -> c.line() != null), "carts off the line: " + carts);
            LineCart full = carts.stream().filter(c -> c.kind == LineCart.Kind.CHEST).findFirst().orElseThrow();
            h.assertTrue(full.position().distanceTo(Vec3.atCenterOf(p.pos(60, 38, 0))) < 5, "the full cart did not come to rest at the mast but at " + full.position());
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            CompoundTag before = full.saveWithoutId(new CompoundTag());
            h.assertTrue(before.contains("LootTable"), "the cart's load was rolled before anyone looked");
            full.interact(player, InteractionHand.MAIN_HAND);
            CompoundTag after = full.saveWithoutId(new CompoundTag());
            h.assertTrue(!after.contains("LootTable") && !after.getList("Items", 10).isEmpty(), "nothing in the full cart: " + after);
            h.assertTrue(level.getEntitiesOfClass(MinecartChest.class, all).size() == 1, "no ore cart on the siding");
            for (int v : new int[] {-3, 3}) h.assertTrue(level.getBlockState(p.pos(0, 62, v)).is(Blocks.SPRUCE_LOG), "the mine's frame is not of the wood of the place");
            level.getEntities((Entity) null, all, e -> true).forEach(Entity::discard);
            for (int cx = (b.minX() >> 4) - 1; cx <= (b.maxX() >> 4) + 1; cx++) for (int cz = (b.minZ() >> 4) - 1; cz <= (b.maxZ() >> 4) + 1; cz++) level.setChunkForced(cx, cz, false);
            h.succeed();
        });
    }

    /** A cable is saved with the chunk its middle is in; a cart that loads first has to wait for it, and only falls when the line is really gone. */
    @GameTest(template = T, timeoutTicks = 200)
    public static void cartWaitsForALineInAChunkNotLoaded(GameTestHelper h) {
        LineCart waits = cart(h, 2, h.absolutePos(BlockPos.ZERO).offset(4000, 0, 4000)), falls = cart(h, 4, h.absolutePos(new BlockPos(4, 2, 2)));
        h.runAfterDelay(130, () -> {
            h.assertTrue(!waits.isRemoved(), "fell while its line was still to load");
            h.assertTrue(falls.isRemoved(), "still hangs from a line that is gone");
            waits.discard();
            h.succeed();
        });
    }

    private static void sound(GameTestHelper h, List<int[]> way, int[] mouth, int[] end, Heights land) {
        h.assertTrue(way != null, "no tunnel");
        int[] first = way.get(0), last = way.get(way.size() - 1);
        h.assertTrue(first[0] == mouth[0] && first[1] == mouth[1] && first[2] == mouth[2], "does not start at the mouth");
        h.assertTrue(last[0] == end[0] && last[1] == end[1] && last[2] == end[2], "does not end at the working");
        for (int i = 1; i < way.size(); i++) {
            int[] a = way.get(i - 1), b = way.get(i);
            h.assertTrue(Math.abs(a[0] - b[0]) + Math.abs(a[2] - b[2]) == 1 && Math.abs(a[1] - b[1]) <= 1, "a gap at cell " + i);
            h.assertTrue(land.at(b[0], b[2]) >= b[1] + Tunnel.ROCK, "out of the ground at cell " + i);
            if (i + 1 == way.size()) break;
            int[] c = way.get(i + 1);
            h.assertTrue(a[0] == c[0] || a[2] == c[2] || a[1] == b[1] && b[1] == c[1], "a step in a corner at cell " + i);
        }
    }

    @GameTest(template = T)
    public static void tunnelFindsItsWay(GameTestHelper h) {
        int[] mouth = {0, 80, 0, 1, 0}, end = {60, 88, 30}, into = {1, 0}, own = {60, 86, 25, 80, 93, 35};
        int[][] none = {};
        Heights flat = (x, z) -> 100;
        sound(h, new Tunnel(flat, new int[][] {mouth}, none).to(end, into, own), mouth, end, flat);
        // a valley between: down under it and up again
        Heights valley = (x, z) -> x > 20 && x < 30 ? 80 : 100;
        List<int[]> under = new Tunnel(valley, new int[][] {mouth}, none).to(end, into, own);
        sound(h, under, mouth, end, valley);
        h.assertTrue(under.stream().anyMatch(c -> c[1] <= 74), "went through the valley's air");
        // one too deep to dive under in the room there is
        h.assertTrue(new Tunnel((x, z) -> x > 20 && x < 30 ? 30 : 100, new int[][] {mouth}, none).to(end, into, own) == null, "crossed a gorge");
        // round what is in the way
        int[] wall = {20, 60, -5, 24, 110, 12};
        Tunnel past = new Tunnel(flat, new int[][] {mouth}, new int[][] {wall});
        List<int[]> round = past.to(end, into, own);
        h.assertTrue(round != null, "no way round a gallery in " + past.looked + " looks");
        h.assertTrue(past.looked < 20_000 && round.size() < 130, "a way of " + round.size() + " after " + past.looked + " looks");
        System.out.println("TUNNEL round " + round.size() + " looks " + past.looked);
        sound(h, round, mouth, end, flat);
        for (int[] c : round) h.assertTrue(!OreLines.hits(new int[] {c[0] - 2, c[1] - 2, c[2] - 2, c[0] + 2, c[1] + 4, c[2] + 2}, new int[][] {wall}), "through the mine's own gallery");
        // the mouth near the top of the stair, not the one at the bottom that is a little nearer
        int[] deep = {4, 40, 0, 1, 0};
        sound(h, new Tunnel(flat, new int[][] {deep, mouth}, none).to(end, into, own), mouth, end, flat);
        h.succeed();
    }

    /** A mine in the hill gets a line down the slope and a tunnel to it; without rock between them it gets none. */
    @GameTest(template = T)
    public static void mineGetsALine(GameTestHelper h) {
        int[][] mouths = {{-80, 118, 10, 1, 0}, {-80, 90, 10, 1, 0}};
        OreLines.Plan p = OreLines.plan(OreLineTests::hill, OreLineTests::hill, 63, 0, 0, mouths, (x, z) -> false, new int[][] {{-90, 60, 0, -81, 125, 20}});
        h.assertTrue(p != null, "none: " + OreLines.story);
        int[] first = p.tunnel().get(0), last = p.tunnel().get(p.tunnel().size() - 1), at = p.site().at(first[0], first[2]);
        h.assertTrue(at[0] == -80 && at[1] == 10 && first[1] == 118, "the tunnel starts at " + at[0] + " " + first[1] + " " + at[1]);
        h.assertTrue(last[0] == -30 && last[2] == 0 && last[1] == p.site().top(), "the tunnel ends at " + java.util.Arrays.toString(last));
        h.assertTrue(OreLines.plan(OreLineTests::hill, OreLineTests::hill, 63, 0, 0, mouths, (x, z) -> x > 0, new int[][] {}) == null, "a line through the town");
        h.assertTrue(OreLines.plan((x, z) -> 80, (x, z) -> 80, 63, 0, 0, mouths, (x, z) -> false, new int[][] {}) == null, "a line on flat land");
        h.succeed();
    }

    /** The tunnel as built: floor under every cell, room to stand over it, open into the working. */
    @GameTest(template = T)
    public static void tunnelCanBeWalked(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO).offset(0, 0, 1200);
        Site s = new Site(o.getX(), o.getZ(), 1, 84, 60, 20, List.of());
        int[] end = {-30, 60, 0};
        List<int[]> way = new Tunnel((x, z) -> 100, new int[][] {{-90, 66, 24, 1, 0}}, new int[][] {}).to(end, new int[] {1, 0}, new int[] {-30, 58, -5, -10, 65, 5});
        OreLinePiece p = new OreLinePiece(s, "oak", 5, way, true);
        BoundingBox b = p.getBoundingBox();
        ChunkPos.rangeClosed(new ChunkPos(b.minX() >> 4, b.minZ() >> 4), new ChunkPos(b.maxX() >> 4, b.maxZ() >> 4)).forEach(c -> { level.getChunk(c.x, c.z);
            p.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c, BlockPos.ZERO); });
        h.assertTrue(way.stream().anyMatch(c -> c[1] != 66) && way.stream().map(c -> c[2]).distinct().count() > 10, "nothing to test: no fall, no corner");
        for (int[] c : way) {
            BlockPos at = p.pos(c[0], c[1], c[2]);
            for (int up = 0; up < 2; up++) h.assertTrue(level.getBlockState(at.above(up)).getCollisionShape(level, at.above(up)).isEmpty(), level.getBlockState(at.above(up)) + " in the way at " + java.util.Arrays.toString(c));
            h.assertTrue(!level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(), "no floor at " + java.util.Arrays.toString(c));
        }
        for (int u = -30; u <= -26; u++) h.assertTrue(level.getBlockState(p.pos(u, 61, 0)).isAir(), "the working is shut at " + u);
        level.getEntities((Entity) null, AABB.of(b).inflate(4), e -> true).forEach(Entity::discard);
        h.succeed();
    }

    private static LineCart cart(GameTestHelper h, int x, BlockPos line) {
        LineCart c = RopeUnify.CART_ENTITY.get().create(h.getLevel());
        CompoundTag t = c.saveWithoutId(new CompoundTag()), l = new CompoundTag();
        l.putString("type", "ropeway"); l.putUUID("id", java.util.UUID.randomUUID()); l.putLong("at", line.asLong());
        t.put("line", l);
        c.load(t);
        c.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(x, 2, 2))));
        h.getLevel().addFreshEntity(c);
        return c;
    }
}
