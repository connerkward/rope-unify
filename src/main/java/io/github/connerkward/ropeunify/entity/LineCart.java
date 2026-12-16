package io.github.connerkward.ropeunify.entity;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineSystem;
import io.github.connerkward.ropeunify.mixin.LivingEntityAccessor;
import io.github.pozzitiv4ik.ropeway.common.Ride;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/**
 * The one vehicle that rides a line, in three forms: the zipline cart (a player may sit in it), the chest cart (27 slots) and the
 * pulley (invisible; what a player rides when they right-click a Reconnectible Chains line with a pickaxe). Works on any
 * {@link Line}. Physics are Ropeway's own {@link Ride#step}, so everything on every line speeds up, brakes and stops the same.
 */
public class LineCart extends Entity {
    public enum Kind { CART, CHEST, PULLEY }

    public static final double CART_HANG = 0.8;
    public static final double PULLEY_HANG = 2.15; // Ropeway's HANG: where a rider's feet are below the line

    public final Kind kind;
    private Line line;
    private String provider = "";
    private CompoundTag lineTag = new CompoundTag();
    public double s;
    public double v;
    private int unresolved;
    private int age;
    private int bumpCooldown;
    public final SimpleContainer inventory = new SimpleContainer(27) {
        @Override public boolean stillValid(Player p) { return !LineCart.this.isRemoved() && p.distanceToSqr(LineCart.this) < 64; }
    };

    // client interpolation
    private double lx, ly, lz;
    private int lSteps;

    public LineCart(EntityType<? extends LineCart> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.noPhysics = true;
    }

    public Line line() { return line; }

    /** Put this cart on a line at s. Does not add it to the level. */
    public void attach(Line l, double at) {
        this.line = l;
        this.provider = l.provider();
        this.lineTag = l.save();
        this.s = Math.max(0, Math.min(l.length(), at));
        this.v = 0;
        Vec3 p = anchor(this.s);
        setPos(p);
        updateYaw();
    }

    /** Trolley rider: the speed cap is raised by the config multiplier. */
    public boolean fast;

    public double hang() { return kind == Kind.PULLEY ? 0 : CART_HANG; }

    private Vec3 anchor(double at) { return line.point(at).subtract(0, hang(), 0); }

    private void updateYaw() {
        Vec3 t = line.tangent(s);
        setYRot((float) (Math.toDegrees(Math.atan2(-t.x, t.z))));
        yRotO = getYRot();
    }

    public Item dropItem() {
        return kind == Kind.CHEST ? RopeUnify.ZIPLINE_CART_CHEST.get() : kind == Kind.CART ? RopeUnify.ZIPLINE_CART.get() : net.minecraft.world.item.Items.AIR;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        age++;
        if (kind == Kind.PULLEY && getPassengers().isEmpty()) { if (age > 2) discard(); return; }
        if (line == null) {
            line = LineSystem.load(level(), provider, lineTag);
            if (line == null) {
                if (++unresolved > 100) breakCart(false);
                return;
            }
        }
        if (age % 10 == 0 && !line.valid()) { breakCart(false); return; }
        Entity rider = getFirstPassenger();
        if (rider instanceof ServerPlayer sp && age > 5 && kind != Kind.CHEST && ((LivingEntityAccessor) sp).ropeunify$isJumping()) { letGo(sp); return; }
        boolean brake = rider instanceof Player p && p.zza < -0.1f;
        double len = line.length();
        double ahead = v >= 0 ? len - s : s;
        double slope = line.tangent(s).y;
        v = Ride.step(v, slope, 0.0, brake, ahead);
        double cap = RopeUnifyConfig.MAX_SPEED.get() * (fast ? RopeUnifyConfig.TROLLEY_SPEED_MULT.get() : 1.0);
        v = Math.max(-cap, Math.min(cap, v));
        double next = s + v;
        boolean blocked = kind != Kind.PULLEY && Math.abs(v) > 1e-4 && blockedAt(next);
        if (next <= 0 || next >= len || blocked) {
            double hit = Math.abs(v);
            if (!blocked) s = Math.max(0, Math.min(len, next));
            if (hit > 0.06 && bumpCooldown <= 0) {
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, (float) Math.min(0.6, hit), 1.6f);
                bumpCooldown = 6;
            }
            v = hit < 0.08 ? 0 : -Math.signum(v) * hit * 0.3; // the bump: a little rebound, then rest
        } else {
            s = next;
        }
        if (bumpCooldown > 0) bumpCooldown--;
        setPos(anchor(s));
        updateYaw();
        resetFallDistance();
        for (Entity p : getPassengers()) p.resetFallDistance();
    }

    /** A solid block in the cart's path stops it like a buffer stop. */
    private boolean blockedAt(double at) {
        Vec3 c = line.point(Math.max(0, Math.min(line.length(), at))).subtract(0, hang() - 0.35, 0);
        Vec3 t = line.tangent(s).scale(Math.signum(v) * 0.55);
        BlockPos pos = BlockPos.containing(c.add(t));
        return !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty();
    }

    private void letGo(ServerPlayer sp) {
        Vec3 fling = line.tangent(s).scale(v).add(0, 0.5, 0);
        sp.stopRiding();
        sp.setDeltaMovement(fling);
        sp.hurtMarked = true;
    }

    private void clientTick() {
        if (lSteps > 0) {
            setPos(getX() + (lx - getX()) / lSteps, getY() + (ly - getY()) / lSteps, getZ() + (lz - getZ()) / lSteps);
            lSteps--;
        }
    }

    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lx = x; ly = y; lz = z;
        setYRot(yRot); setXRot(xRot);
        lSteps = steps + 2;
    }

    public void breakCart(boolean drop) {
        if (level() instanceof ServerLevel) {
            ejectPassengers();
            if (kind == Kind.CHEST) Containers.dropContents(level(), this, inventory);
            Item item = dropItem();
            if (drop && item != net.minecraft.world.item.Items.AIR) spawnAtLocation(new ItemStack(item));
            else if (!drop && item != net.minecraft.world.item.Items.AIR) spawnAtLocation(new ItemStack(item));
        }
        discard();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isRemoved() || kind == Kind.PULLEY || level().isClientSide) return true;
        if (source.getEntity() instanceof Player || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) {
            boolean creative = source.getEntity() instanceof Player p && p.getAbilities().instabuild;
            if (kind == Kind.CHEST) Containers.dropContents(level(), this, inventory);
            ejectPassengers();
            if (!creative) spawnAtLocation(new ItemStack(dropItem()));
            discard();
        }
        return true;
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (kind == Kind.PULLEY) return InteractionResult.PASS;
        if (kind == Kind.CHEST) {
            if (!level().isClientSide) {
                player.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, inventory), Component.translatable("entity.tradewind_ropeway_carts.zipline_cart_chest")));
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (player.isSecondaryUseActive() || !getPassengers().isEmpty()) return InteractionResult.PASS;
        if (!level().isClientSide) return player.startRiding(this, true) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    @Override protected boolean canAddPassenger(Entity p) { return kind != Kind.CHEST && getPassengers().isEmpty(); }
    @Override protected void positionRider(Entity p, MoveFunction f) {
        f.accept(p, getX(), getY() + (kind == Kind.PULLEY ? -PULLEY_HANG : 0.1), getZ());
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity p) {
        return new Vec3(getX(), getY() + (kind == Kind.PULLEY ? -PULLEY_HANG : 0.0), getZ());
    }
    @Override protected void removePassenger(Entity p) {
        super.removePassenger(p);
        if (kind == Kind.PULLEY && getPassengers().isEmpty() && !level().isClientSide) discard();
    }
    @Override public boolean isPickable() { return kind != Kind.PULLEY && !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion e) { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public ItemStack getPickResult() { return kind == Kind.PULLEY ? ItemStack.EMPTY : new ItemStack(dropItem()); }
    @Override protected double getDefaultGravity() { return 0; }

    @Override protected void readAdditionalSaveData(CompoundTag t) {
        provider = t.getString("provider");
        lineTag = t.getCompound("line");
        s = t.getDouble("s");
        v = t.getDouble("v");
        if (kind == Kind.CHEST) {
            net.minecraft.core.NonNullList<ItemStack> l = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(t, l, registryAccess());
            for (int i = 0; i < 27; i++) inventory.setItem(i, l.get(i));
        }
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.putString("provider", provider);
        t.put("line", lineTag);
        t.putDouble("s", s);
        t.putDouble("v", v);
        if (kind == Kind.CHEST) {
            net.minecraft.core.NonNullList<ItemStack> l = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
            for (int i = 0; i < 27; i++) l.set(i, inventory.getItem(i));
            net.minecraft.world.ContainerHelper.saveAllItems(t, l, registryAccess());
        }
    }

    @Override public boolean shouldBeSaved() { return kind != Kind.PULLEY && super.shouldBeSaved(); }
}
