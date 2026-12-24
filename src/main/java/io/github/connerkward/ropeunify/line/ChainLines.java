package io.github.connerkward.ropeunify.line;

import com.evandev.connectiblechains.entity.Chainable;
import com.evandev.connectiblechains.entity.ChainKnotEntity;
import com.evandev.zipline.compat.connectiblechains.ChainCable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Reconnectible Chains links between two knots. The curve is Rezipped's own {@link ChainCable} (the catenary Chains draws), so the cart
 * rides exactly where the chain hangs.
 */
public final class ChainLines implements LineProvider {
    public static final ChainLines INSTANCE = new ChainLines();

    public String id() { return "chains"; }

    public List<Line> near(Level level, Vec3 c, double r) {
        double reach = r + Chainable.getMaxChainLength();
        List<Line> out = new ArrayList<>();
        for (ChainKnotEntity k : level.getEntitiesOfClass(ChainKnotEntity.class, new AABB(c, c).inflate(reach), Entity::isAlive)) {
            for (Chainable.ChainData d : new HashSet<>(k.getChainDataSet())) {
                Entity holder = k.getChainHolder(d);
                if (holder instanceof ChainKnotEntity h && h != k) out.add(new Cl(k, h, d.getSlack()));
            }
        }
        return out;
    }

    public Line load(Level level, CompoundTag tag) {
        if (!(level instanceof ServerLevel sl) || !tag.hasUUID("a") || !tag.hasUUID("b")) return null;
        if (!(sl.getEntity(tag.getUUID("a")) instanceof ChainKnotEntity a) || !(sl.getEntity(tag.getUUID("b")) instanceof ChainKnotEntity b)) return null;
        Chainable.ChainData d = a.getChainData(b);
        if (d == null) d = b.getChainData(a);
        return d == null ? null : new Cl(a, b, d.getSlack());
    }

    private static final class Cl implements Line {
        final ChainKnotEntity a, b;
        final ChainCable cable;
        final double len;
        Cl(ChainKnotEntity a, ChainKnotEntity b, double slack) {
            this.a = a; this.b = b;
            this.cable = ChainCable.from(a, b, slack);
            this.len = Math.max(0.1, cable.length());
        }
        public String provider() { return "chains"; }
        public Object identity() { UUID x = a.getUUID(), y = b.getUUID(); return x.compareTo(y) < 0 ? x + "|" + y : y + "|" + x; }
        public double length() { return len; }
        public Vec3 point(double s) { return cable.getPoint(Mth.clamp(s / len, 0, 1)); }
        public Vec3 tangent(double s) {
            double u = Mth.clamp(s / len, 0, 1), e = 0.4 / len;
            Vec3 d = cable.getPoint(Math.min(1, u + e)).subtract(cable.getPoint(Math.max(0, u - e)));
            return d.lengthSqr() < 1e-9 ? cable.direction(u) : d.normalize();
        }
        public double closest(Vec3 p) { return Mth.clamp(cable.getProgress(p), 0, 1) * len; }
        public boolean valid() { return a.isAlive() && b.isAlive() && (a.getChainData(b) != null || b.getChainData(a) != null); }
        public boolean unloaded() { return away(a) && !cut(b) || away(b) && !cut(a); }
        private static boolean away(Entity e) { return e.getRemovalReason() != null && !e.getRemovalReason().shouldDestroy(); }
        private static boolean cut(Entity e) { return e.getRemovalReason() != null && e.getRemovalReason().shouldDestroy(); }
        public List<Hop> next(Level level, int end) {
            boolean endIsB = cable.getPoint(1).distanceToSqr(b.position()) < cable.getPoint(1).distanceToSqr(a.position());
            ChainKnotEntity knot = end > 0 == endIsB ? b : a;
            List<Hop> out = new ArrayList<>();
            for (Line l : INSTANCE.near(level, knot.position(), 1)) {
                Cl o = (Cl) l;
                if (o.identity().equals(identity()) || o.a != knot && o.b != knot) continue;
                boolean start = o.point(0).distanceToSqr(knot.position()) < o.point(o.len).distanceToSqr(knot.position());
                out.add(new Hop(o, start ? 0 : o.len, start ? 1 : -1));
            }
            return out;
        }
        public List<net.minecraft.core.BlockPos> supports() { return List.of(a.blockPosition(), b.blockPosition()); }
        public CompoundTag save() { CompoundTag t = new CompoundTag(); t.putUUID("a", a.getUUID()); t.putUUID("b", b.getUUID()); t.putLong("at", a.blockPosition().asLong()); t.putLong("at2", b.blockPosition().asLong()); return t; }
    }
}
