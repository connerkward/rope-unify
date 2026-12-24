package io.github.connerkward.ropeunify.test;

import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.event.RideInteraction;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ropes and ships with the real Sable, Create and Create Aeronautics (MM-658): {@code ./gw -Paero runGameTestServer}. */
@GameTestHolder("ropeunify_ships")
@PrefixGameTestTemplate(false)
public class ShipTests {
    private static final Logger LOG = LoggerFactory.getLogger("ships");
    static final String T = "empty";   // 30 x 24 x 12

    /** The framework's own timer breaks when a step adds steps: one clock per test, which may. */
    static final class Clock {
        private final List<Runnable> each = new ArrayList<>();
        private final List<Object[]> later = new ArrayList<>();
        private long now;
        Clock(GameTestHelper t) {
            t.onEachTick(() -> {
                now = t.getTick();
                for (int i = 0; i < each.size(); i++) each.get(i).run();
                for (Object[] l : List.copyOf(later)) if ((long) l[0] <= now) { later.remove(l); ((Runnable) l[1]).run(); }
            });
        }
        void each(Runnable r) { each.add(r); }
        void after(long ticks, Runnable r) { later.add(new Object[] {now + ticks, r}); }
    }

    static BlockState state(ServerLevel l, String s) {
        try { return BlockStateParser.parseForBlock(l.holderLookup(Registries.BLOCK), s, false).blockState(); }
        catch (Exception e) { throw new IllegalStateException(s, e); }
    }

    static FakePlayer hand(GameTestHelper t, String item, int n) {
        FakePlayer p = FakePlayerFactory.get(t.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(t.absolutePos(BlockPos.ZERO).toString().getBytes()), "sailor"));
        p.setPos(Vec3.atCenterOf(t.absolutePos(new BlockPos(6, 14, 6))));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)), n));
        return p;
    }

    static void use(FakePlayer p, BlockPos at, Direction face) {
        ItemStack s = p.getMainHandItem();
        s.getItem().useOn(new UseOnContext(p.serverLevel(), p, InteractionHand.MAIN_HAND, s, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false)));
    }

    /** A deck of planks, 5 x 5, as a ship; its middle at (x, y, 6). */
    static ServerSubLevel deck(GameTestHelper t, int x, int y) {
        List<BlockPos> b = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(x - 2, y, 4, x + 2, y, 8)) { t.setBlock(p.immutable(), Blocks.OAK_PLANKS); b.add(t.absolutePos(p)); }
        BlockPos lo = b.getFirst(), hi = b.getLast();
        return SubLevelAssemblyHelper.assembleBlocks(t.getLevel(), t.absolutePos(new BlockPos(x, y, 6)), b, new BoundingBox3i(lo.getX(), lo.getY(), lo.getZ(), hi.getX(), hi.getY(), hi.getZ()));
    }

    /** Held as the sea would, moved by {@link #sail}. */
    static GenericConstraintHandle hold(GameTestHelper t, ServerSubLevel s) {
        BlockPos c = s.getPlot().getCenterBlock();
        Vector3d in = new Vector3d(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5);
        return SubLevelContainer.getContainer(t.getLevel()).physicsSystem().getPipeline().addConstraint(null, s, new GenericConstraintConfiguration(s.logicalPose().transformPosition(new Vector3d(in)), in, new Quaterniond(), new Quaterniond()));
    }

    static void sail(GenericConstraintHandle j, double... w) { for (int i = 0; i < 6; i++) j.setMotor(ConstraintJointAxis.ALL[i], w[i], i < 3 ? 60000 : 200000, i < 3 ? 6000 : 20000, false, 0); }

    static Vec3 out(ServerSubLevel s, BlockPos p) { Vector3d w = s.logicalPose().transformPosition(new Vector3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)); return new Vec3(w.x, w.y, w.z); }

    /** Aeronautics' rope between two of its connectors, tied with the one rope. */
    static void tie(GameTestHelper t, BlockPos a, BlockPos b) {
        FakePlayer p = hand(t, "ropeway:rope", 5);
        use(p, a, Direction.UP); use(p, b, Direction.UP);
        t.assertTrue(p.getMainHandItem().getCount() == 2, "tying took " + (5 - p.getMainHandItem().getCount()) + " rope, not 3");
    }

    static Line lineAt(GameTestHelper t, Vec3 at) {
        LineSystem.Hit h = LineSystem.nearest(t.getLevel(), at, 3);
        if (h == null) t.fail("no line there");
        t.assertTrue(h.line().provider().equals("strands"), "that is a " + h.line().provider());
        return h.line();
    }

    static Husk rider(GameTestHelper t, Line l, double s) {
        Husk m = EntityType.HUSK.create(t.getLevel());
        Vec3 p = l.point(s);
        m.setPos(p.x, p.y - 2, p.z);
        t.getLevel().addFreshEntity(m);
        t.assertTrue(RideInteraction.mount(m, l, p, s), "could not take hold");
        return m;
    }

    /** From a post down to a lower one. */
    @GameTest(template = T, timeoutTicks = 500)
    public static void ridesAnAeronauticsRope(GameTestHelper t) {
        Clock clock = new Clock(t);
        BlockPos a = new BlockPos(3, 18, 6), b = new BlockPos(24, 8, 6);
        for (BlockPos p : new BlockPos[] {a, b}) { t.setBlock(p.below(), Blocks.STONE); t.getLevel().setBlock(t.absolutePos(p), state(t.getLevel(), "simulated:rope_connector[facing=up]"), 3); }
        clock.after(5, () -> tie(t, t.absolutePos(a), t.absolutePos(b)));
        clock.after(80, () -> {
            Line l = lineAt(t, Vec3.atCenterOf(t.absolutePos(a)));
            boolean down = l.point(0).y > l.point(l.length()).y;
            ItemStack pick = hand(t, "minecraft:iron_pickaxe", 1).getMainHandItem();
            t.assertTrue(RideInteraction.isRideTool(pick), "a pickaxe is no ride tool");
            Husk m = rider(t, l, down ? 1.5 : l.length() - 1.5);
            LineCart c = (LineCart) m.getVehicle();
            double[] r = {0, 0};
            Vec3[] last = {m.position()};
            clock.each(() -> {
                if (m.getVehicle() == null) return;
                r[0] = Math.max(r[0], last[0].distanceTo(m.position())); last[0] = m.position();
                r[1] = Math.max(r[1], Math.abs(l.point(l.closest(c.position())).distanceTo(c.position())));
            });
            clock.after(300, () -> {
                double x = m.getX() - t.absolutePos(BlockPos.ZERO).getX();
                LOG.info("SHIPS rope {} long, {} pieces' sag to y {}; rider got to x {} s {}, fastest {} a tick, furthest off the rope {}", l.length(), 0, l.point(l.length() / 2).y - t.absolutePos(BlockPos.ZERO).getY(), x, c.s, r[0], r[1]);
                t.assertTrue(x > 18, "the rider only got to x " + x);
                t.assertTrue(r[0] < 1.6, "a jolt of " + r[0]);
                t.assertTrue(r[1] < 0.2, "off the rope by " + r[1]);
                m.discard(); t.succeed();
            });
        });
    }

    /** From a rolling ship's side down to the quay, while the ship moves; and the rope is cut under the rider. */
    @GameTest(template = T, timeoutTicks = 600)
    public static void ridesFromARollingShip(GameTestHelper t) {
        Clock clock = new Clock(t);
        ServerLevel lv = t.getLevel();
        ServerSubLevel ship = deck(t, 5, 17);
        GenericConstraintHandle j = hold(t, ship);
        BlockPos on = ship.getPlot().getCenterBlock().above(), quay = new BlockPos(24, 8, 6);
        t.setBlock(quay.below(), Blocks.STONE);
        lv.setBlock(on, state(lv, "simulated:rope_connector[facing=up]"), 3);
        lv.setBlock(t.absolutePos(quay), state(lv, "simulated:rope_connector[facing=up]"), 3);
        clock.each(() -> {
            if (!j.isValid() || ship.isRemoved()) return;
            double k = t.getTick() / 20.0;
            sail(j, 0.8 * Math.sin(k * 0.5), 0.6 * Math.sin(k * 1.2), 0.8 * Math.sin(k * 0.7), Math.toRadians(8) * Math.sin(k), 0, Math.toRadians(5) * Math.sin(k * 0.8));
        });
        clock.after(5, () -> tie(t, on, t.absolutePos(quay)));
        clock.after(80, () -> {
            Line l = lineAt(t, out(ship, on));
            Husk m = rider(t, l, l.closest(out(ship, on)) < 1 ? 1.5 : l.length() - 1.5);
            LineCart c = (LineCart) m.getVehicle();
            double[] r = {0, 0};
            Vec3[] last = {m.position()};
            clock.each(() -> {
                if (m.getVehicle() == null) return;
                r[0] = Math.max(r[0], last[0].distanceTo(m.position())); last[0] = m.position();
                r[1] = Math.max(r[1], l.point(l.closest(c.position())).distanceTo(c.position()));
            });
            clock.after(300, () -> {
                double x = m.getX() - t.absolutePos(BlockPos.ZERO).getX();
                LOG.info("SHIPS from a ship: rope {} long, rider got to x {}, fastest {} a tick, furthest off the rope {}", l.length(), x, r[0], r[1]);
                t.assertTrue(x > 18, "the rider only got to x " + x);
                t.assertTrue(r[0] < 1.6, "a jolt of " + r[0]);
                lv.setBlock(t.absolutePos(quay), Blocks.AIR.defaultBlockState(), 3);
            });
            clock.after(330, () -> { t.assertTrue(m.getVehicle() == null, "still hangs on a rope that is gone"); m.discard(); t.succeed(); });
        });
    }

    static int count(ServerLevel l, BlockPos from, String id) { int n = 0; while (BuiltInRegistries.BLOCK.getKey(l.getBlockState(from.below(n)).getBlock()).toString().equals(id)) n++; return n; }

    /** Ladder and rope over the side end just under the water, or on the quay; and the ladder can be climbed while the ship rolls. */
    @GameTest(template = T, timeoutTicks = 400)
    public static void overTheSideToTheWater(GameTestHelper t) {
        Clock clock = new Clock(t);
        ServerLevel lv = t.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 14, 5, 11)) t.setBlock(p.immutable(), p.getY() == 0 || p.getX() == 0 || p.getX() == 14 || p.getZ() == 0 || p.getZ() == 11 ? Blocks.STONE : Blocks.WATER);
        for (BlockPos p : BlockPos.betweenClosed(15, 0, 0, 28, 7, 11)) t.setBlock(p.immutable(), Blocks.STONE);
        ServerSubLevel ship = deck(t, 7, 14), other = deck(t, 21, 14);
        GenericConstraintHandle j = hold(t, ship), k = hold(t, other);
        clock.each(() -> { if (j.isValid()) sail(j, 0, 0, 0, t.getTick() > 120 ? Math.toRadians(6) * Math.sin(t.getTick() / 20.0) : 0, 0, 0); if (k.isValid()) sail(k, 0, 0, 0, 0, 0, 0); });
        clock.after(30, () -> {
            BlockPos side = ship.getPlot().getCenterBlock().west(2), quayside = other.getPlot().getCenterBlock().west(2);
            use(hand(t, "ropeway:rope_ladder", 64), side, Direction.WEST);
            use(hand(t, "ropeway:rope_ladder", 64), quayside, Direction.WEST);
            BlockPos under = ship.getPlot().getCenterBlock().east(1);
            use(hand(t, "ropeway:rope", 64), under, Direction.DOWN);
        });
        clock.after(120, () -> {
            BlockPos l = ship.getPlot().getCenterBlock().west(3), q = other.getPlot().getCenterBlock().west(3), r = ship.getPlot().getCenterBlock().east(1).below();
            int a = count(lv, l, "ropeway:rope_ladder"), b = count(lv, q, "ropeway:rope_ladder"), c = count(lv, r, "ropeway:rope");
            LOG.info("SHIPS deck at y 14, water to y 5, quay to y 7: ladder over water {}, over the quay {}, rope over water {}", a, b, c);
            t.assertTrue(a == 11, "ladder over water is " + a + " long, not 11 (y 14 to 4)");
            t.assertTrue(b == 7, "ladder over the quay is " + b + " long, not 7 (y 14 to 8)");
            t.assertTrue(c == 10, "rope over water is " + c + " long, not 10 (y 13 to 4)");
            Husk m = EntityType.HUSK.create(lv);
            Vec3 at = out(ship, l.below(8));
            m.setPos(at.x, at.y, at.z); m.setNoAi(true); lv.addFreshEntity(m);
            int[] on = {0, 0};
            clock.each(() -> {
                if (m.isRemoved()) return;
                Vec3 p = out(ship, l.below(8));
                m.setPos(p.x, p.y, p.z); on[1]++; if (m.onClimbable()) on[0]++;
            });
            clock.after(150, () -> { LOG.info("SHIPS on the rolling ladder: {} of {} ticks holding", on[0], on[1]); t.assertTrue(on[0] >= on[1] - 2, "held only " + on[0] + " of " + on[1]); m.discard(); t.succeed(); });
        });
    }

    static int lying(GameTestHelper t, String id) {
        return t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(t.absolutePos(BlockPos.ZERO)).expandTowards(30, 24, 12)).stream()
            .map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(i -> BuiltInRegistries.ITEM.getKey(i.getItem()).toString().equals(id)).mapToInt(ItemStack::getCount).sum();
    }

    /** The whole click, with the block's own say first, as a player makes it. */
    static void click(FakePlayer p, BlockPos at, Direction face) {
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
    }

    /** Two rope string nothing, three do, and the rope taken down gives the three back. */
    @GameTest(template = T, timeoutTicks = 200)
    public static void aShipsRopeGivesItsRopeBack(GameTestHelper t) {
        Clock clock = new Clock(t);
        BlockPos a = new BlockPos(5, 10, 6), b = new BlockPos(14, 10, 6);
        for (BlockPos p : new BlockPos[] {a, b}) { t.setBlock(p.below(), Blocks.STONE); t.getLevel().setBlock(t.absolutePos(p), state(t.getLevel(), "simulated:rope_connector[facing=up]"), 3); }
        clock.after(5, () -> {
            FakePlayer p = hand(t, "ropeway:rope", 2);
            click(p, t.absolutePos(a), Direction.UP); click(p, t.absolutePos(b), Direction.UP);
            t.assertTrue(p.getMainHandItem().getCount() == 2, "two rope tied something");
            tie(t, t.absolutePos(a), t.absolutePos(b));
        });
        clock.after(40, () -> { lineAt(t, Vec3.atCenterOf(t.absolutePos(a))); t.getLevel().destroyBlock(t.absolutePos(a), false); });
        clock.after(60, () -> {
            t.assertTrue(lying(t, "simulated:rope_coupling") == 0, "a coupling came back");
            t.assertTrue(lying(t, "ropeway:rope") == 3, lying(t, "ropeway:rope") + " rope came back, not 3");
            t.succeed();
        });
    }

    /** The one rope strung from a winch is the same rope of Aeronautics: the winch lets it out and hauls it in again. */
    @GameTest(template = T, timeoutTicks = 400)
    public static void aWinchHaulsTheOneRope(GameTestHelper t) {
        Clock clock = new Clock(t);
        ServerLevel lv = t.getLevel();
        BlockPos w = new BlockPos(6, 14, 6), b = new BlockPos(16, 14, 6);
        for (BlockPos p : new BlockPos[] {w, b}) t.setBlock(p.below(), Blocks.STONE);
        lv.setBlock(t.absolutePos(w), state(lv, "simulated:rope_winch[facing=up]"), 3);
        lv.setBlock(t.absolutePos(b), state(lv, "simulated:rope_connector[facing=up]"), 3);
        java.util.function.IntSupplier pieces = () -> dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem.getRopeHolder(lv, t.absolutePos(w)).getOwnedStrand().getPoints().size();
        // a motor on one side turns the shaft one way, on the other side the other way
        java.util.function.Consumer<Direction> motor = side -> {
            for (Direction d : Direction.Plane.HORIZONTAL) t.setBlock(w.relative(d), Blocks.AIR);
            for (Direction d : new Direction[] {side, side.getClockWise()}) lv.setBlock(t.absolutePos(w.relative(d)), state(lv, "create:creative_motor[facing=" + d.getOpposite() + "]"), 3);
        };
        int[] n = new int[3];
        clock.after(5, () -> tie(t, t.absolutePos(b), t.absolutePos(w)));
        clock.after(40, () -> { n[0] = pieces.getAsInt(); motor.accept(Direction.WEST); });
        clock.after(120, () -> { n[1] = pieces.getAsInt(); motor.accept(Direction.EAST); });
        clock.after(200, () -> {
            n[2] = pieces.getAsInt();
            LOG.info("SHIPS winch: {} pieces, then {}, then {}", n[0], n[1], n[2]);
            t.assertTrue(n[0] != n[1] && n[1] != n[2] && (n[1] > n[0]) != (n[2] > n[1]), "the winch did not let out and haul in: " + n[0] + ", " + n[1] + ", " + n[2]);
            t.succeed();
        });
    }

    /** Atmospherics' rigging with the one rope: a stay between two masts, a shroud from a mast to a fence, and what it gives back; a fence alone begins no rig. */
    @GameTest(template = T, timeoutTicks = 200)
    public static void theOneRopeRigsAShip(GameTestHelper t) {
        Clock clock = new Clock(t);
        ServerLevel lv = t.getLevel();
        BlockPos m1 = new BlockPos(5, 10, 6), m2 = new BlockPos(15, 10, 6), rail = new BlockPos(5, 6, 10);
        for (BlockPos m : new BlockPos[] {m1, m2}) for (int i = 0; i < 4; i++) lv.setBlock(t.absolutePos(m.below(i)), state(lv, "aeronauticswinds:mast"), 3);
        t.setBlock(rail, Blocks.OAK_FENCE);
        clock.after(5, () -> {
            FakePlayer p = hand(t, "ropeway:rope", 20);
            click(p, t.absolutePos(m1), Direction.EAST); click(p, t.absolutePos(m2), Direction.WEST);
            int stay = 20 - p.getMainHandItem().getCount();
            t.assertTrue(stay == 3, "a stay of 10 blocks took " + stay + " rope, not 3");
            t.assertTrue(BuiltInRegistries.BLOCK.getKey(lv.getBlockState(t.absolutePos(m1).east()).getBlock()).getPath().equals("air"), "a rope hangs at the mast");
            click(p, t.absolutePos(m1.below(2)), Direction.SOUTH); click(p, t.absolutePos(rail), Direction.NORTH);
            int all = 20 - p.getMainHandItem().getCount();
            t.assertTrue(all > stay, "no shroud to the fence");
            p.gameMode.destroyBlock(t.absolutePos(m1)); p.gameMode.destroyBlock(t.absolutePos(m1.below(2)));   // the two that hold the lines
            clock.after(10, () -> {
                t.assertTrue(lying(t, "aeronauticswinds:tarred_rope") == 0, "tarred rope came back");
                t.assertTrue(lying(t, "ropeway:rope") == all, lying(t, "ropeway:rope") + " rope came back, not " + all);
                FakePlayer q = hand(t, "ropeway:rope", 20);
                click(q, t.absolutePos(rail), Direction.EAST);
                t.assertTrue(!io.github.connerkward.ropeunify.RigRope.started(q.getMainHandItem()), "a fence alone began a rig");
                t.succeed();
            });
        });
    }

    /** The two ropes it replaces: no recipe, and what is left of them turns into rope. */
    @GameTest(template = T)
    public static void noOtherRopeIsLeft(GameTestHelper t) {
        for (String id : new String[] {"simulated:rope_coupling", "aeronauticswinds:tarred_rope", "aeronauticswinds:mixing/tarred_rope"})
            t.assertTrue(t.getLevel().getServer().getRecipeManager().byKey(ResourceLocation.parse(id)).isEmpty(), id + " can still be made");
        FakePlayer p = hand(t, "aeronauticswinds:tarred_rope", 7);
        p.getInventory().clearContent();
        p.getInventory().setItem(4, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("aeronauticswinds:tarred_rope")), 7));
        p.getInventory().setItem(9, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("simulated:rope_coupling")), 30));
        io.github.connerkward.ropeunify.OneRope.convert(p);
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty()) { t.assertTrue(BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals("ropeway:rope"), "still " + s); n += s.getCount(); }
        t.assertTrue(n == 97, n + " rope, not 7 + 90");
        p.getInventory().clearContent();
        t.succeed();
    }
}
