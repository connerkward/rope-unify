package io.github.connerkward.ropeunify;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import com.yyon.grapplinghook.content.registry.internal.ModGamerules;
import com.yyon.grapplinghook.physics.attach.HookAttachment;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineProvider;
import io.github.connerkward.ropeunify.line.LineSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Skybound's hook catches on a line it flies into (MM-163), moves with it if the line moves, and lets go when the line is cut. One per hook, server side. */
public final class HookOnLine {
    /** How near the hook must pass. Aimed straight at a line 9 blocks off it falls 0.7 on the way: that is a hit. */
    static final double CATCH = 0.8;
    /** Not the line the thrower stands at. */
    static final double CLEAR = 1.5;

    private Line line;
    private double s;

    public void tick(GrapplinghookEntity hook) {
        if (hook.attachment() == null) {
            line = null;
            if (hook.shootingEntity != null && hook.shootingEntity.isAlive() && hook.shootingEntityID != 0) fly(hook);
        } else if (line != null) hold(hook);
    }

    private void fly(GrapplinghookEntity hook) {
        if (!RopeUnifyConfig.HOOK_CATCHES_LINES.get() || hook.level().getGameRules().getBoolean(ModGamerules.USE_LIMITED_HOOK)) return;
        Vec3 from = hook.position(), move = hook.getDeltaMovement();
        var wall = hook.level().clip(new ClipContext(from, from.add(move), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, hook));
        if (wall.getType() != HitResult.Type.MISS) move = wall.getLocation().subtract(from);
        Vec3 eye = hook.shootingEntity.getEyePosition();
        double len = move.length();
        int n = Math.max(1, (int) Math.ceil(len / 0.25));
        double bestT = 2, bestS = 0;
        Line best = null;
        for (LineProvider p : LineSystem.providers()) for (Line l : p.near(hook.level(), from.add(move.scale(0.5)), len / 2 + CATCH)) {
            for (int i = 0; i <= n && (double) i / n < bestT; i++) {
                Vec3 at = from.add(move.scale((double) i / n));
                double on = l.closest(at);
                Vec3 point = l.point(on);
                if (point.distanceToSqr(at) > CATCH * CATCH || point.distanceToSqr(eye) < CLEAR * CLEAR) continue;
                bestT = (double) i / n; best = l; bestS = on;
            }
        }
        if (best == null) return;
        Vec3 at = best.point(bestS);
        hook.serverAttach(new HookAttachment.Block(BlockPos.containing(at), at, null), true);
        if (hook.attachment() == null) return;
        line = best;
        s = bestS;
    }

    private void hold(GrapplinghookEntity hook) {
        if (!line.valid()) {
            if (!line.unloaded()) { line = null; hook.releaseAndRemove(); }
            return;
        }
        Vec3 at = line.point(s);
        if (at.distanceToSqr(hook.position()) > 0.01) hook.reattachToBlock(BlockPos.containing(at), at);
    }
}
