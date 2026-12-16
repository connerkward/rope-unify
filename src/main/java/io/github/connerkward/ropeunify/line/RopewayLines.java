package io.github.connerkward.ropeunify.line;

import io.github.pozzitiv4ik.ropeway.common.Span;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ropeway rope and cable lines (entity ropeway:line, geometry in Ropeway's Span). */
public final class RopewayLines implements LineProvider {
    public static final RopewayLines INSTANCE = new RopewayLines();

    public String id() { return "ropeway"; }

    public List<Line> near(Level level, Vec3 c, double r) {
        List<Line> out = new ArrayList<>();
        for (RopeLine l : Lines.around(level, c, r)) out.add(new Rl(l));
        return out;
    }

    public Line load(Level level, CompoundTag tag) {
        if (!tag.hasUUID("id") || !(level instanceof net.minecraft.server.level.ServerLevel sl)) return null;
        return sl.getEntity(tag.getUUID("id")) instanceof RopeLine l && l.isAlive() ? new Rl(l) : null;
    }

    /** The Ropeway entity behind a Line from this provider (null for other providers). */
    public static RopeLine raw(Line line) { return line instanceof Rl r ? r.rl : null; }

    public static Line wrap(RopeLine l) { return new Rl(l); }

    private static final class Rl implements Line {
        final RopeLine rl;
        Rl(RopeLine rl) { this.rl = rl; }
        Span span() { return rl.span(); }
        public String provider() { return "ropeway"; }
        public Object identity() { return rl.getUUID(); }
        public double length() { return span().pathLength(); }
        public Vec3 point(double s) { double[] a = new double[3]; span().pathPoint(s, a); return new Vec3(a[0], a[1], a[2]); }
        public Vec3 tangent(double s) { double[] a = new double[3]; span().pathTangent(s, a); return new Vec3(a[0], a[1], a[2]).normalize(); }
        public double closest(Vec3 p) { return span().closestPath(p.x, p.y, p.z); }
        public boolean valid() { return rl.isAlive(); }
        public CompoundTag save() { CompoundTag t = new CompoundTag(); t.putUUID("id", rl.getUUID()); return t; }
    }
}
