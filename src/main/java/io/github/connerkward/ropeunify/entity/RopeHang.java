// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.entity;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineSystem;
import io.github.connerkward.ropeunify.mixin.LivingEntityAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Two bare hands on a rope, any rope ({@link Line}): what a player rides who grabs one without a tool. One rule for every slope: forward takes you along
 * the rope the way you look, so up it, down it or across it; look away from a rope that hangs steep and forward swings you on it. Sneak lets go, jump lets
 * go with a leap that keeps the swing.
 */
public class RopeHang extends Entity {
    /** Hands above feet. */
    public static final double REACH = 2.0;
    public static final double UP = 0.12, DOWN = 0.25, ACROSS = 0.1, PUSH = 0.012, GRAVITY = 0.08, TOP_SPEED = 1.3, SHORTEST = 1.5;
    private static final EntityDataAccessor<Boolean> SWINGS = SynchedEntityData.defineId(RopeHang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FROM_START = SynchedEntityData.defineId(RopeHang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> HELD = SynchedEntityData.defineId(RopeHang.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> PROVIDER = SynchedEntityData.defineId(RopeHang.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<CompoundTag> LINE = SynchedEntityData.defineId(RopeHang.class, EntityDataSerializers.COMPOUND_TAG);

    private Line line;
    public double s;
    private Vec3 v = Vec3.ZERO, pivot;
    private int age, still;
    private boolean jumpReady;
    private double lift;
    private double lx, ly, lz;
    private int lSteps;

    public RopeHang(EntityType<? extends RopeHang> t, Level l) { super(t, l); noPhysics = true; }

    /** Puts {@code who} on the rope at s. Server side. */
    public static boolean grab(Entity who, Line line, double s) {
        if (!(who.level() instanceof ServerLevel l) || line.length() < 1) return false;
        RopeHang h = RopeUnify.HANG_ENTITY.get().create(l);
        if (h == null) return false;
        h.line = line;
        h.s = Mth.clamp(s, 0, line.length());
        h.entityData.set(PROVIDER, line.provider());
        h.entityData.set(LINE, line.save());
        h.setPos(line.point(h.s));
        Vec3 came = who.getDeltaMovement();
        l.addFreshEntity(h);
        if (!who.startRiding(h, true)) { h.discard(); return false; }
        if (line.loose() && h.steep() && h.above() >= SHORTEST && came.horizontalDistance() > 0.15 && !who.onGround()) h.swing(came);   // caught in flight
        l.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 0.8f, 1.1f);
        return true;
    }

    public boolean swings() { return entityData.get(SWINGS); }

    /** The rope held, on either side; null while it is not known. */
    public Line line() {
        if (line == null && level().isClientSide && !entityData.get(PROVIDER).isEmpty()) line = LineSystem.load(level(), entityData.get(PROVIDER), entityData.get(LINE));
        return line;
    }

    /** Whether the rope is held up at its s = 0 end, while swinging. */
    public boolean fromStart() { return entityData.get(FROM_START); }

    /** Rope between the hands and the end it hangs from, while swinging. */
    public float held() { return entityData.get(HELD); }

    private boolean startIsUp() { return line.point(0).y >= line.point(line.length()).y; }
    private double above() { return startIsUp() ? s : line.length() - s; }
    private boolean steep() { return Math.abs(line.tangent(s).y) > 0.7; }

    private void swing(Vec3 with) {
        pivot = line.point(startIsUp() ? 0 : line.length());
        entityData.set(FROM_START, startIsUp());
        entityData.set(HELD, (float) Math.max(SHORTEST, position().distanceTo(pivot)));
        entityData.set(SWINGS, true);
        v = with;
        still = 0;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (lSteps > 0) { setPos(getX() + (lx - getX()) / lSteps, getY() + (ly - getY()) / lSteps, getZ() + (lz - getZ()) / lSteps); lSteps--; }
            return;
        }
        age++;
        if (!(getFirstPassenger() instanceof LivingEntity who)) { if (age > 2) discard(); return; }
        if (line == null || !line.valid()) { ejectPassengers(); discard(); return; }
        boolean jump = ((LivingEntityAccessor) who).ropeunify$isJumping();
        if (!jump) jumpReady = true;
        else if (jumpReady && age > 5) { leap(who); return; }
        float w = Math.abs(who.zza) > 0.1f ? Math.signum(who.zza) : 0, side = Math.abs(who.xxa) > 0.1f ? Math.signum(who.xxa) : 0;
        if (swings()) swinging(who, w, side); else climbing(who, w, side);
        who.resetFallDistance();
    }

    private void climbing(LivingEntity who, float w, float side) {
        double n = line.length();
        s = Mth.clamp(s, 0, n);
        Vec3 t = line.tangent(s);
        double along = who.getLookAngle().dot(t);
        if (w != 0 && Math.abs(along) > 0.35) {
            double way = Math.signum(along) * w, rise = t.y * way, speed = rise > 0.3 ? UP : rise < -0.3 ? DOWN : ACROSS;
            if (rise < -0.3 && setDown(who, line.point(Mth.clamp(s + way * speed, 0, n)).subtract(0, REACH, 0))) return;
            s += way * speed;
            if (age % 9 == 0) level().playSound(null, getX(), getY(), getZ(), SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 0.4f, 0.8f);
            if (s <= 0 || s >= n) {
                s = Mth.clamp(s, 0, n);
                if (rise > -0.3) { stepOff(who); return; }   // the low end of a steep rope: hang there
            }
        } else if ((w != 0 || side != 0) && line.loose() && steep() && above() >= SHORTEST) {
            swing(Vec3.ZERO);
            return;
        }
        // the last stretch below the end the body comes up beside it
        double top = above();
        lift = steep() ? Mth.clamp(1.8 - top, 0, 1.8) : 0;
        setPos(line.point(s));
    }

    private void swinging(LivingEntity who, float w, float side) {
        Vec3 q = line.point(fromStart() ? 0 : line.length()), moved = pivot == null || q.distanceToSqr(pivot) > 16 ? Vec3.ZERO : q.subtract(pivot);
        pivot = q;
        Vec3 at = position().add(moved), up = q.subtract(at).normalize(), look = who.getLookAngle();
        double held = held(), along = look.dot(up);
        if (w != 0 && Math.abs(along) > 0.75) {   // up or down the rope while it swings
            double way = Math.signum(along) * w;
            held = Mth.clamp(held - way * (way > 0 ? UP : DOWN), SHORTEST, Math.max(SHORTEST, line.length()));
            entityData.set(HELD, (float) held);
        } else if (w != 0 || side != 0) {
            Vec3 ahead = Vec3.directionFromRotation(0, who.getYRot()), left = new Vec3(ahead.z, 0, -ahead.x);
            v = v.add(ahead.scale(w * PUSH)).add(left.scale(side * PUSH * 0.4));
        }
        v = v.add(0, -GRAVITY, 0);
        Vec3 next = at.add(v), r = next.subtract(q);
        if (r.length() > held) next = q.add(r.scale(held / r.length()));
        if (free(who, at) && !free(who, next)) { v = v.scale(-0.25); next = at; }   // against a wall or a mast
        else v = next.subtract(at).scale(0.995);
        if (v.length() > TOP_SPEED) v = v.scale(TOP_SPEED / v.length());
        setPos(next);
        still = w == 0 && side == 0 && v.length() < 0.03 && next.subtract(q).horizontalDistance() < 0.4 ? still + 1 : 0;
        if (still > 10) {
            double back = fromStart() ? held : line.length() - held;
            if (line.point(Mth.clamp(back, 0, line.length())).distanceTo(next) < 0.7) { s = Mth.clamp(back, 0, line.length()); entityData.set(SWINGS, false); }
        }
    }

    /** At the foot of a rope: where the feet at {@code to} would go into the ground, the rider is stood on it instead. False when there is no ground there. */
    static boolean setDown(LivingEntity who, Vec3 to) {
        var size = who.getDimensions(who.getPose());
        if (who.level().noBlockCollision(who, size.makeBoundingBox(to).deflate(0.05))) return false;
        for (double up = 0; up <= 1.5; up += 0.125) {
            Vec3 at = to.add(0, up, 0);
            if (!who.level().noBlockCollision(who, size.makeBoundingBox(at).deflate(0.01))) continue;
            who.stopRiding();
            who.teleportTo(at.x, at.y, at.z);
            who.resetFallDistance();
            return true;
        }
        return false;
    }

    private boolean free(LivingEntity who, Vec3 hands) {
        AABB b = who.getDimensions(who.getPose()).makeBoundingBox(hands.subtract(0, REACH, 0)).deflate(0.05);
        return level().noBlockCollision(who, b);
    }

    /** Lets go forward: with what the swing gives, or a small hop off a rope at rest. */
    private void leap(LivingEntity who) {
        Vec3 look = who.getLookAngle();
        Vec3 out = swings() ? v.add(0, 0.25, 0) : new Vec3(look.x * 0.25, 0.42, look.z * 0.25);
        who.stopRiding();
        fling(who, out);
    }

    /** At the rope's end: onto the nearest footing by it, else a hop over the edge. */
    private void stepOff(LivingEntity who) {
        Vec3 end = line.point(s), look = who.getLookAngle();
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (int dy = 1; dy >= -1; dy--) for (int i = 0; i < 8; i++) for (double out : new double[]{0.7, 1.2}) {
            double a = i * Math.PI / 4;
            Vec3 f = new Vec3(end.x + Math.cos(a) * out, Math.floor(end.y) + dy, end.z + Math.sin(a) * out);
            AABB b = who.getDimensions(who.getPose()).makeBoundingBox(f);
            if (!level().noBlockCollision(who, b) || level().noBlockCollision(who, b.move(0, -0.3, 0))) continue;
            double cost = out - 0.6 * (Math.cos(a) * look.x + Math.sin(a) * look.z) + (dy < 0 ? 1 : 0);
            if (cost < least) { least = cost; best = f; }
        }
        lift = 1.8;
        setPos(end);
        who.stopRiding();
        if (best != null) who.teleportTo(best.x, best.y, best.z);
        else fling(who, new Vec3(look.x * 0.3, 0.42, look.z * 0.3));
    }

    private static void fling(LivingEntity who, Vec3 out) {
        who.setDeltaMovement(out);
        who.hurtMarked = true;
        who.resetFallDistance();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(SWINGS, false).define(FROM_START, true).define(HELD, 0f).define(PROVIDER, "").define(LINE, new CompoundTag());
    }
    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) { lx = x; ly = y; lz = z; lSteps = steps + 1; }
    @Override protected boolean canAddPassenger(Entity p) { return getPassengers().isEmpty(); }
    @Override protected void positionRider(Entity p, MoveFunction f) { f.accept(p, getX(), getY() - REACH + lift, getZ()); }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity p) { return new Vec3(getX(), getY() - REACH + lift, getZ()); }
    @Override protected void removePassenger(Entity p) { super.removePassenger(p); if (!level().isClientSide) discard(); }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
