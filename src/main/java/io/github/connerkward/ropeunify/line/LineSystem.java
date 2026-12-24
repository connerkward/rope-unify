package io.github.connerkward.ropeunify.line;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** All line providers behind one door: find the line a player points at, find a line near a point, reload a saved line. */
public final class LineSystem {
    public static final double PICK_RADIUS = 0.5;
    private static final List<LineProvider> PROVIDERS = new ArrayList<>(List.of(RopewayLines.INSTANCE, ChainLines.INSTANCE, HangingLines.INSTANCE));
    static { if (net.neoforged.fml.ModList.get().isLoaded("simulated")) PROVIDERS.add(StrandLines.INSTANCE); }   // Create Aeronautics


    private LineSystem() {}

    public record Hit(Line line, double s, Vec3 point, double distance) {}

    public static List<LineProvider> providers() { return PROVIDERS; }

    public static LineProvider provider(String id) {
        for (LineProvider p : PROVIDERS) if (p.id().equals(id)) return p;
        return null;
    }

    public static Line load(Level level, String provider, CompoundTag tag) {
        LineProvider p = provider(provider);
        return p == null ? null : p.load(level, tag);
    }

    /** Nearest line along the player's view ray (within reach, not behind a block) from any provider. */
    public static Hit pick(Player player, double reach) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        Hit best = null;
        for (LineProvider p : PROVIDERS) {
            for (Line l : p.near(player.level(), eye, reach)) {
                Hit h = along(l, eye, look, reach);
                if (h != null && (best == null || h.distance < best.distance)) best = h;
            }
        }
        if (best == null) return null;
        var clip = player.level().clip(new ClipContext(eye, best.point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (clip.getType() == HitResult.Type.BLOCK && clip.getLocation().distanceTo(best.point) > 0.3) return null;
        return best;
    }

    /** Ray against one line: sample the line, keep the nearest-to-the-eye sample that is within PICK_RADIUS of the ray. */
    public static Hit along(Line l, Vec3 eye, Vec3 look, double reach) {
        double len = l.length();
        int n = (int) Math.ceil(len / 0.35);
        Hit best = null;
        for (int i = 0; i <= n; i++) {
            double s = Math.min(len, i * len / n);
            Vec3 pt = l.point(s);
            double t = pt.subtract(eye).dot(look);
            if (t < 0 || t > reach) continue;
            if (eye.add(look.scale(t)).distanceTo(pt) <= PICK_RADIUS && (best == null || t < best.distance)) best = new Hit(l, s, pt, t);
        }
        return best;
    }

    /** Closest line to a point (any provider), or null. */
    public static Hit nearest(Level level, Vec3 c, double r) {
        Hit best = null;
        for (LineProvider p : PROVIDERS) {
            for (Line l : p.near(level, c, r)) {
                double s = l.closest(c);
                Vec3 pt = l.point(s);
                double d = pt.distanceTo(c);
                if (d <= r && (best == null || d < best.distance)) best = new Hit(l, s, pt, d);
            }
        }
        return best;
    }
}
