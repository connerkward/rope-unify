// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.line;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A line given by its points, read anew each time: the rope may move. */
abstract class Path implements Line {
    /** At least two, in the order of s. */
    protected abstract List<Vec3> points();

    @Override public double length() {
        List<Vec3> p = points();
        double n = 0;
        for (int i = 1; i < p.size(); i++) n += p.get(i - 1).distanceTo(p.get(i));
        return n;
    }

    @Override public Vec3 point(double s) {
        List<Vec3> p = points();
        for (int i = 1; i < p.size(); i++) {
            Vec3 a = p.get(i - 1), d = p.get(i).subtract(a);
            double n = d.length();
            if (s <= n && n > 1e-9) return a.add(d.scale(Math.max(0, s) / n));
            s -= n;
        }
        return p.getLast();
    }

    @Override public Vec3 tangent(double s) {
        double n = length(), at = Math.clamp(s, 0, n);
        Vec3 d = point(Math.min(n, at + 0.5)).subtract(point(Math.max(0, at - 0.5)));
        return d.lengthSqr() < 1e-9 ? new Vec3(0, -1, 0) : d.normalize();
    }

    @Override public double closest(Vec3 q) {
        List<Vec3> p = points();
        double best = Double.MAX_VALUE, at = 0, run = 0;
        for (int i = 1; i < p.size(); i++) {
            Vec3 a = p.get(i - 1), d = p.get(i).subtract(a);
            double n = d.length(), t = n < 1e-9 ? 0 : Math.clamp(q.subtract(a).dot(d) / n, 0, n);
            double far = n < 1e-9 ? a.distanceToSqr(q) : a.add(d.scale(t / n)).distanceToSqr(q);
            if (far < best) { best = far; at = run + t; }
            run += n;
        }
        return at;
    }

    @Override public boolean loose() { return true; }
}
