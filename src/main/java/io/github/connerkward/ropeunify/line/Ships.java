// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.line;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Sable's ships. Loaded only with it. */
final class Ships {
    private Ships() {}

    /** Where {@code c} is among the blocks of every ship near it. */
    static void places(Level level, Vec3 c, double r, List<Vec3> out) {
        for (SubLevel s : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(AABB.ofSize(c, 2 * r, 2 * r, 2 * r)))) {
            Vector3d q = s.logicalPose().transformPositionInverse(new Vector3d(c.x, c.y, c.z));
            out.add(new Vec3(q.x, q.y, q.z));
        }
    }

    static Vec3 world(Level level, Vec3 p) { return Sable.HELPER.projectOutOfSubLevel(level, p); }
}
