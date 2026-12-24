package io.github.connerkward.ropeunify;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;

/**
 * Ropes and ladders let down from a ship (MM-658, Conner 2026-12-24: "stopping just under the water or at the quay"). A ship's blocks live in a place of their own
 * where there is neither sea nor quay, so Ropeway would let out all 64 blocks. Needs Sable.
 */
public final class ShipSide {
    private ShipSide() {}
    /** How deep the end hangs, so that a ship riding a swell keeps it in the water. */
    static final int WET = 2;

    /** @return how many of the {@code count} blocks from {@code from} down hang clear in the world as the ship lies now; {@code count} for anything not on a ship */
    public static int reach(Level level, BlockPos from, int count) {
        SubLevel ship = Sable.HELPER.getContaining(level, from);
        if (ship == null) return count;
        int wet = 0;
        for (int i = 0; i < count; i++) {
            BlockPos p = from.below(i);
            Vector3d w = ship.logicalPose().transformPosition(new Vector3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
            BlockPos at = BlockPos.containing(w.x, w.y, w.z);
            if (!level.isLoaded(at)) return i;
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return i;
            if (!level.getFluidState(at).isEmpty() && ++wet == WET) return i + 1;
        }
        return count;
    }
}
