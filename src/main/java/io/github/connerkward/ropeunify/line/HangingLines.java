// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.line;

import io.github.pozzitiv4ik.ropeway.v1_21_1.block.RopeBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Ropeway's unrolled rope: a column of rope blocks, held at the top and free below. On ships too, with Sable. s = 0 at the top. */
public final class HangingLines implements LineProvider {
    public static final HangingLines INSTANCE = new HangingLines();
    public static final String ID = "hanging";
    private static final boolean SABLE = ModList.get().isLoaded("sable");

    @Override public String id() { return ID; }

    @Override public List<Line> near(Level level, Vec3 c, double r) {
        Set<BlockPos> tops = new HashSet<>();
        List<Vec3> at = new ArrayList<>(List.of(c));
        if (SABLE) Ships.places(level, c, r, at);
        for (Vec3 q : at) {
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(q.x - r, q.y - r, q.z - r), BlockPos.containing(q.x + r, q.y + r, q.z + r))) {
                if (rope(level, p)) tops.add(top(level, p));
            }
        }
        List<Line> out = new ArrayList<>();
        for (BlockPos t : tops) out.add(new Column(level, t));
        return out;
    }

    @Override public Line load(Level level, CompoundTag tag) {
        BlockPos p = BlockPos.of(tag.getLong("top"));
        return tag.contains("top") && rope(level, p) ? new Column(level, p) : null;
    }

    public static boolean rope(Level level, BlockPos p) { return level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof RopeBlock; }

    private static BlockPos top(Level level, BlockPos p) {
        BlockPos t = p.immutable();
        while (rope(level, t.above())) t = t.above();
        return t;
    }

    static Vec3 world(Level level, Vec3 p) { return SABLE ? Ships.world(level, p) : p; }

    private static final class Column extends Path {
        final Level level;
        final BlockPos top;
        final int blocks;

        Column(Level level, BlockPos top) {
            this.level = level;
            this.top = top;
            int n = 1;
            while (rope(level, top.below(n))) n++;
            blocks = n;
        }

        @Override protected List<Vec3> points() {
            Vec3 a = new Vec3(top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5);
            return List.of(world(level, a), world(level, a.subtract(0, blocks - 0.25, 0)));
        }
        @Override public String provider() { return ID; }
        @Override public Object identity() { return top; }
        @Override public boolean valid() { return rope(level, top); }
        @Override public CompoundTag save() { CompoundTag t = new CompoundTag(); t.putLong("top", top.asLong()); return t; }
    }
}
