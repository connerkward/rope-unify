// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.client;

import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import io.github.connerkward.ropeunify.entity.RopeHang;
import io.github.connerkward.ropeunify.line.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Draws a Create Aeronautics rope through the hands that swing on it: straight from its upper end, and on to its lower end, or hanging if that is too far. Loaded only with that mod. */
final class StrandBend {
    private StrandBend() {}

    static void bend(RopeHang h, Line line) {
        ClientRopeStrand r = ClientLevelRopeManager.getOrCreate(h.level()).getStrand((UUID) line.identity());
        if (r == null || r.getPoints().size() < 2) return;
        List<Vector3d> p = new ArrayList<>();
        for (var q : r.getPoints()) p.add(q.position());
        if (!h.fromStart()) java.util.Collections.reverse(p);
        double run = 0;
        double[] at = new double[p.size()];
        for (int i = 1; i < at.length; i++) at[i] = run += p.get(i).distance(p.get(i - 1));
        Vector3d top = new Vector3d(p.getFirst()), low = new Vector3d(p.getLast());
        Vec3 hand = h.position();
        double held = Math.max(0.01, h.held()), rest = Math.max(0.01, run - held);
        boolean tied = low.distance(hand.x, hand.y, hand.z) < rest * 1.3;
        int grip = 1;   // the rope's own point nearest the hands goes into them, the others share out the rope on either side
        for (int i = 2; i < at.length - 1; i++) if (Math.abs(at[i] - held) < Math.abs(at[grip] - held)) grip = i;
        for (int i = 1; i < at.length; i++) {
            if (i == at.length - 1 && tied && i != grip) break;   // made fast
            if (i <= grip) p.get(i).set(top).lerp(new Vector3d(hand.x, hand.y, hand.z), at[i] / at[grip]);
            else if (tied) p.get(i).set(hand.x, hand.y, hand.z).lerp(low, (at[i] - at[grip]) / (run - at[grip]));
            else p.get(i).set(hand.x, hand.y - (at[i] - at[grip]), hand.z);
        }
    }
}
