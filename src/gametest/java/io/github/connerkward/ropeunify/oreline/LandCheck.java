package io.github.connerkward.ropeunify.oreline;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Ore lines on real land, no test: {@code ./gw runLandServer -Pland_seed=1 [-Pland_count]}. What it finds is in the log as "LAND"; the blocks go to {@code build/land-out} for tools/build-view. */
@EventBusSubscriber(modid = RopeUnify.ID)
public final class LandCheck {
    private static final Logger LOG = LoggerFactory.getLogger("oreline");
    private static final boolean ON = Boolean.getBoolean("oreline.landcheck");
    private static final List<OreLinePiece> found = new ArrayList<>();
    private static OreLinePiece now;
    private static int ticks, waited;

    private static void say(String s, Object... a) { LOG.info("LAND " + s, a); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!ON || ++ticks < 20) return;
        ServerLevel level = e.getServer().overworld();
        level.resetEmptyTime();   // with nobody on, a server stops ticking entities after a while
        try {
            if (ticks == 20) { search(level); }
            else if (now == null) {
                if (found.isEmpty()) { say("done"); Runtime.getRuntime().halt(0); }
                now = found.remove(0); waited = 0;
                hold(level, now, true);
            } else if (++waited == 200) {
                look(level, now);
                hold(level, now, false);
                now = null;
            }
        } catch (RuntimeException | IOException ex) { LOG.error("LAND broke", ex); Runtime.getRuntime().halt(1); }
    }

    private static void search(ServerLevel level) {
        var gen = level.getChunkSource().getGenerator(); var state = level.getChunkSource().randomState();
        int tried = 0, asked = 0, stood = 0; long spent = 0, t0 = System.nanoTime();
        Rough rough = new Rough(state.router().depth());
        for (int cx = -156; System.getProperty("oreline.count") != null && cx < 156; cx += 12) for (int cz = -156; cz < 156 && System.nanoTime() - t0 < 25_000_000_000L; cz += 12) {
            tried++;
            if (!Site.promising(rough, cx * 16 + 8, cz * 16 + 8, gen.getSeaLevel())) continue;
            asked++;
            long t = System.nanoTime();
            Site s = Site.find(new Ground(state.router(), -64), cx * 16 + 8, cz * 16 + 8, gen.getSeaLevel());
            spent += System.nanoTime() - t;
            if (s != null) { stood++; say("site {} drop {} masts {}", s, s.top() - s.foot(), s.masts().stream().map(java.util.Arrays::toString).toList()); }
        }
        say("{} places, {} promising, {} hold a line; {} ms each on true heights", tried, asked, stood, spent / 1_000_000 / Math.max(1, asked));
        var town = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceLocation.parse("tradewind_cliff_villages:mine_line"));   // with -Preal_mods: mining towns' lines instead
        var h = town.isPresent() ? town.get() : level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(RopeUnify.ID, "ore_line")));
        if (town.isPresent()) { towns(level, town.get().value()); return; }
        for (int[] o : new int[][] {{0, 0}, {-3000, 0}, {3000, 3000}}) {
            long t = System.nanoTime();
            var f = gen.findNearestMapStructure(level, HolderSet.direct(h), new BlockPos(o[0], 64, o[1]), 30, false);
            say("nearest from {},{}: {} in {} ms", o[0], o[1], f == null ? null : f.getFirst(), (System.nanoTime() - t) / 1_000_000);
            if (f == null) continue;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                var s = level.getChunk((f.getFirst().getX() >> 4) + a, (f.getFirst().getZ() >> 4) + b, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(h.value());
                if (s != null && s.isValid() && s.getPieces().get(0) instanceof OreLinePiece p && found.stream().noneMatch(q -> q.site.ox() == p.site.ox() && q.site.oz() == p.site.oz())) found.add(p);
            }
        }
    }

    /** Every spot where a mining town may stand, nearest first, for 45 seconds or until three have a line. */
    private static void towns(ServerLevel level, net.minecraft.world.level.levelgen.structure.Structure line) {
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.parse("tradewind_cliff_villages:mine_line"));
        var spots = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        List<ChunkPos> at = new ArrayList<>();
        for (int a = -12; a <= 12; a++) for (int b = -12; b <= 12; b++) at.add(spots.getPotentialStructureChunk(level.getSeed(), a * spots.spacing(), b * spots.spacing()));
        String only = System.getProperty("oreline.at");   // known towns: "37,0 -24,-30"
        if (only != null) { at.clear(); for (String o : only.split(" ")) at.add(new ChunkPos(Integer.parseInt(o.split(",")[0]), Integer.parseInt(o.split(",")[1]))); }
        at.sort(java.util.Comparator.comparingInt(c -> c.x * c.x + c.z * c.z));
        var src = level.getChunkSource(); var gen = src.getGenerator();
        try { line.generate(level.registryAccess(), gen, gen.getBiomeSource(), src.randomState(), level.getStructureManager(), level.getSeed(), at.get(0), 0, level, line.biomes()::contains); } catch (RuntimeException ex) { say("broke {}", ex); }   // the first is slow whatever it does
        long t0 = System.nanoTime(); int asked = 0;
        for (ChunkPos c : at) {
            if (System.nanoTime() - t0 > 45_000_000_000L || found.size() == 3) break;
            asked++;
            var s = line.generate(level.registryAccess(), gen, gen.getBiomeSource(), src.randomState(), level.getStructureManager(), level.getSeed(), c, 0, level, line.biomes()::contains);
            if (!OreLines.story.isEmpty()) { say("town at {}: {}", c, OreLines.story); OreLines.story = ""; }
            if (s.isValid() && s.getPieces().get(0) instanceof OreLinePiece p) { found.add(p); }
        }
        say("{} of {} spots asked in {} s, {} towns with a line", asked, at.size(), (System.nanoTime() - t0) / 1_000_000_000, found.size());
    }

    private static void hold(ServerLevel level, OreLinePiece p, boolean on) {
        for (int u = -40; u <= p.site.length() + 40; u += 16) for (int v = -48; v <= 48; v += 16) {
            ChunkPos c = new ChunkPos(p.pos(u, 0, v));
            if (on) { level.getChunkSource().addRegionTicket(TicketType.FORCED, c, 3, c); level.getChunk(c.x, c.z); } else level.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 3, c);
        }
    }

    private static void look(ServerLevel level, OreLinePiece p) throws IOException {
        Site s = p.site;
        AABB all = new AABB(Vec3.atLowerCornerOf(p.pos(-40, s.foot() - 20, -20)), Vec3.atLowerCornerOf(p.pos(s.length() + 40, s.top() + 60, 20)));
        List<RopeLine> lines = level.getEntitiesOfClass(RopeLine.class, all);
        List<LineCart> carts = level.getEntitiesOfClass(LineCart.class, all);
        int blocked = 0; java.util.Set<String> by = new java.util.TreeSet<>();
        for (RopeLine l : lines) for (double at = 2; at < l.span().pathLength() - 2; at += 0.5) {
            double[] q = new double[3]; l.span().pathPoint(at, q);
            for (int d = 0; d <= 3; d++) if (!level.getBlockState(BlockPos.containing(q[0], q[1] - d, q[2])).getCollisionShape(level, BlockPos.containing(q[0], q[1] - d, q[2])).isEmpty()) { blocked++; by.add(level.getBlockState(BlockPos.containing(q[0], q[1] - d, q[2])).getBlock() + "@" + BlockPos.containing(q[0], q[1] - d, q[2]).toShortString()); break; }
        }
        say("{} at {}: {} cables of {}, {} carts {}, {} half-blocks of the way blocked {}", s, p.pos(0, s.top(), 0), lines.size(), s.masts().size() + 1, carts.size(), carts.stream().map(c -> c.kind + "@" + c.blockPosition().toShortString() + (c.line() == null ? " LOOSE" : "")).toList(), blocked, by);
        if (!p.tunnel.isEmpty()) say("tunnel of {} from {} (y {}) to y {}: {}", p.tunnel.size(), p.pos(p.tunnel.get(0)[0], p.tunnel.get(0)[1], p.tunnel.get(0)[2]).toShortString(), p.tunnel.get(0)[1], s.top(), walk(level, p));
        List<String> out = new ArrayList<>();
        int u0 = -36, u1 = s.length() + 26, v0 = -26, v1 = 26, y0 = s.foot() - 24, y1 = s.top() + 42;
        var open = new ArrayDeque<int[]>(); var been = new HashSet<Long>(); var seen = new HashSet<Long>();
        for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) open.add(new int[] {u, y1, v});
        Rotation back = Rotation.values()[(4 - s.turn()) % 4];
        while (!open.isEmpty()) {
            int[] c = open.poll();
            if (c[0] < u0 || c[0] > u1 || c[2] < v0 || c[2] > v1 || c[1] < y0 || c[1] > y1) continue;
            BlockPos at = p.pos(c[0], c[1], c[2]);
            BlockState st = level.getBlockState(at);
            boolean water = !st.getFluidState().isEmpty();
            if (!st.isAir() && seen.add(at.asLong())) out.add(c[0] + " " + (c[1] - s.foot()) + " " + c[2] + " " + BlockStateParser.serialize(st.rotate(level, at, back)));
            if (st.isSolidRender(level, at) || water || !been.add(at.asLong())) continue;
            for (int[] o : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) open.add(new int[] {c[0] + o[0], c[1] + o[1], c[2] + o[2]});
        }
        // cables and carts are no blocks: their points, for the page
        for (RopeLine l : lines) for (double at = 0; at <= l.span().pathLength(); at += 0.25) { double[] q = new double[3]; l.span().pathPoint(at, q); double[] w = local(p, q[0], q[2]); out.add(w[0] + " " + (q[1] - s.foot()) + " " + w[1] + " mc-cable"); }
        for (Entity c : carts) { double[] w = local(p, c.getX(), c.getZ()); out.add(w[0] + " " + (c.getY() - s.foot()) + " " + w[1] + " mc-cart"); }
        Path dir = Files.createDirectories(Path.of("../land-out"));
        Files.write(dir.resolve("line" + (p.tunnel.isEmpty() ? "" : "town") + s.ox() + "_" + s.oz() + ".txt"), out);
        if (p.tunnel.isEmpty()) return;
        // the same with the hill taken away: what was built, over and under the ground, with the other mine and its town
        List<String> bare = new ArrayList<>(out.stream().filter(o -> o.contains(" mc-")).toList());
        int a0 = p.tunnel.stream().mapToInt(c -> c[0]).min().orElse(0) - 30, b0 = Math.min(-8, p.tunnel.stream().mapToInt(c -> c[2]).min().orElse(0) - 24), b1 = Math.max(8, p.tunnel.stream().mapToInt(c -> c[2]).max().orElse(0) + 24);
        for (int u = a0; u <= u1; u++) for (int v = b0; v <= b1; v++) for (int y = p.tunnel.get(0)[1] - 30; y <= y1; y++) {
            BlockPos at = p.pos(u, y, v);
            BlockState st = level.getBlockState(at);
            if (st.isAir() || !st.getFluidState().isEmpty() || !BUILT.matcher(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString()).find()) continue;
            if (st.is(net.minecraft.tags.BlockTags.LOGS) && !near(p, u, y, v)) continue;   // a tree
            bare.add(u + " " + (y - s.foot()) + " " + v + " " + BlockStateParser.serialize(st.rotate(level, at, back)));
        }
        Files.write(dir.resolve("bare" + s.ox() + "_" + s.oz() + ".txt"), bare);
    }

    private static final java.util.regex.Pattern BUILT = java.util.regex.Pattern.compile("plank|stairs|slab|fence|cobble|_log|rail|lantern|barrel|chest|chain|ropeway:|create:|stripped|blackstone|brick|door|glass|wool|carpet|torch|ladder|raw_iron|gravel|campfire|bed$|wall|scaffold|anvil|furnace");
    private static boolean near(OreLinePiece p, int u, int y, int v) { return p.works().cells.containsKey(new Works.P(u, y, v)); }

    /** On foot from the station's deck through the hill into the other mine: steps up of one block, two of headroom. */
    private static String walk(ServerLevel level, OreLinePiece p) {
        int[] m = p.tunnel.get(0), n = p.tunnel.get(1);
        BlockPos goal = p.pos(2 * m[0] - n[0], m[1], 2 * m[2] - n[2]), from = p.pos(-7, p.site.top(), 1);
        var todo = new ArrayDeque<BlockPos>(); var been = new HashSet<BlockPos>();
        todo.add(from); been.add(from);
        while (!todo.isEmpty() && been.size() < 60000) {
            BlockPos at = todo.poll();
            if (at.distManhattan(goal) <= 1) return "walked, " + been.size() + " cells seen";
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int up = 1; up >= -2; up--) {
                BlockPos q = at.relative(d).above(up);
                if (free(level, q) && free(level, q.above()) && !free(level, q.below()) && (up < 1 || free(level, at.above(2))) && been.add(q)) todo.add(q);
            }
        }
        return "NO WAY THROUGH, " + been.size() + " cells seen";
    }
    private static boolean free(ServerLevel level, BlockPos q) { BlockState st = level.getBlockState(q); return st.getFluidState().isEmpty() && st.getCollisionShape(level, q).isEmpty(); }

    /** World x, z as u, v with block corners where the page has them. */
    private static double[] local(OreLinePiece p, double x, double z) {
        double dx = x - 0.5 - p.site.ox(), dz = z - 0.5 - p.site.oz();
        return switch (p.site.turn() & 3) { case 0 -> new double[] {dx + 0.5, dz + 0.5}; case 1 -> new double[] {dz + 0.5, -dx + 0.5}; case 2 -> new double[] {-dx + 0.5, -dz + 0.5}; default -> new double[] {-dz + 0.5, dx + 0.5}; };
    }
}
