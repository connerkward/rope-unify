package io.github.connerkward.ropeunify.line;

import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

/** Create Aeronautics' ropes (MM-658): physics bodies, tied to ships or the ground. The line asks for the rope's points every time, so whatever rides it moves with it. */
public final class StrandLines implements LineProvider {
    public static final StrandLines INSTANCE = new StrandLines();
    private StrandLines() {}

    public String id() { return "strands"; }

    public List<Line> near(Level level, Vec3 c, double r) {
        List<Line> out = new ArrayList<>();
        if (level.isClientSide) OnClient.add(level, out);
        else for (ServerRopeStrand s : ServerLevelRopeManager.getOrCreate(level).getAllStrands()) out.add(of(level, s));
        out.removeIf(l -> l.length() < 0.5 || l.point(l.closest(c)).distanceTo(c) > r + 1);
        return out;
    }

    public Line load(Level level, CompoundTag tag) {
        if (!tag.hasUUID("rope")) return null;
        if (level.isClientSide) return OnClient.of(level, tag.getUUID("rope"));
        ServerRopeStrand s = ServerLevelRopeManager.getOrCreate(level).getStrand(tag.getUUID("rope"));
        return s == null ? null : of(level, s);
    }

    private static Line of(Level level, ServerRopeStrand s) {
        UUID id = s.getUUID();
        return new Strand(id, s::getPoints, () -> ServerLevelRopeManager.getOrCreate(level).getStrand(id) == s);
    }

    /** Apart, so that a server never loads the client's classes. */
    private static final class OnClient {
        static void add(Level level, List<Line> out) {
            for (ClientRopeStrand s : ClientLevelRopeManager.getOrCreate(level).getAllStrands()) out.add(of(s));
        }

        static Line of(Level level, UUID id) { ClientRopeStrand s = ClientLevelRopeManager.getOrCreate(level).getStrand(id); return s == null ? null : of(s); }

        private static Line of(ClientRopeStrand s) { return new Strand(s.getUuid(), () -> s.getPoints().stream().map(ClientRopePoint::position).toList(), () -> true); }
    }

    private record Strand(UUID id, Supplier<List<? extends Vector3dc>> points, BooleanSupplier there) implements Line {
        public String provider() { return "strands"; }
        public Object identity() { return id; }
        public boolean loose() { return true; }
        public boolean valid() { return there.getAsBoolean(); }
        public CompoundTag save() { CompoundTag t = new CompoundTag(); t.putUUID("rope", id); t.putLong("at", net.minecraft.core.BlockPos.containing(point(0)).asLong()); return t; }

        public double length() {
            List<? extends Vector3dc> p = points.get();
            double l = 0;
            for (int i = 1; i < p.size(); i++) l += p.get(i).distance(p.get(i - 1));
            return l;
        }

        public Vec3 point(double s) {
            List<? extends Vector3dc> p = points.get();
            for (int i = 1; i < p.size(); i++) {
                double l = p.get(i).distance(p.get(i - 1));
                if (s <= l || i == p.size() - 1) return mix(p.get(i - 1), p.get(i), l < 1e-6 ? 0 : Math.clamp(s / l, 0, 1));
                s -= l;
            }
            return p.isEmpty() ? Vec3.ZERO : mix(p.get(0), p.get(0), 0);
        }

        /** Over a stretch longer than one piece of the rope: its joints would jolt a rider. */
        public Vec3 tangent(double s) {
            double l = length();
            Vec3 d = point(Math.min(l, s + 0.8)).subtract(point(Math.max(0, s - 0.8)));
            return d.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : d.normalize();
        }

        public double closest(Vec3 c) {
            List<? extends Vector3dc> p = points.get();
            double best = Double.MAX_VALUE, at = 0, run = 0;
            for (int i = 1; i < p.size(); i++) {
                Vec3 a = mix(p.get(i - 1), p.get(i), 0), d = mix(p.get(i - 1), p.get(i), 1).subtract(a);
                double l = d.length(), t = l < 1e-6 ? 0 : Math.clamp(c.subtract(a).dot(d) / (l * l), 0, 1), far = a.add(d.scale(t)).distanceToSqr(c);
                if (far < best) { best = far; at = run + t * l; }
                run += l;
            }
            return at;
        }

        private static Vec3 mix(Vector3dc a, Vector3dc b, double t) { return new Vec3(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t); }
    }
}
