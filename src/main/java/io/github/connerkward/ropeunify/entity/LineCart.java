package io.github.connerkward.ropeunify.entity;

import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.LineSystem;
import io.github.connerkward.ropeunify.mixin.LivingEntityAccessor;
import io.github.pozzitiv4ik.ropeway.common.Ride;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.ZipRider;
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
    /** Where a saved line's own parts are (see {@link Line#save}): they must be loaded before it can be found. */
    static final String[] LINE_AT = {"at", "at2"};
    private int age;
    private int bumpCooldown;
    public final SimpleContainer inventory = new SimpleContainer(27) {
        @Override public boolean stillValid(Player p) { return !LineCart.this.isRemoved() && p.distanceToSqr(LineCart.this) < 64; }
    };

    /** What a cart that hangs in the world from the start holds, rolled when somebody first looks; null for none. */
    private net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot;
    private long lootSeed;

    public void setLoot(net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table, long seed) { loot = table; lootSeed = seed; }

    private void rollLoot(Player who) {
        if (loot == null || !(level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        var table = sl.getServer().reloadableRegistries().getLootTable(loot);
        loot = null;
        var at = new net.minecraft.world.level.storage.loot.LootParams.Builder(sl).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, position());
        if (who != null) at.withLuck(who.getLuck()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, who);
        table.fill(inventory, at.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST), lootSeed);
    }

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
        ServerLevel land = (ServerLevel) level();
        if (kind != Kind.PULLEY && v != 0 && (age == 1 || age % CartChunks.RENEW == 0)) CartChunks.renew(this, land, lineTag);
        if (line != null && line.unloaded()) line = null;
        if (line == null) {
            line = LineSystem.load(level(), provider, lineTag);
            if (line == null) {
                for (String end : LINE_AT) if (lineTag.contains(end) && !land.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(BlockPos.of(lineTag.getLong(end))))) return;   // it hangs from a chunk that is not here yet: wait
                if (++unresolved > 100) breakCart(false);
                return;
            }
            unresolved = 0;
        }
        if (age % 10 == 0 && !line.valid()) { breakCart(false); return; }
        Entity rider = getFirstPassenger();
        if (rider instanceof ServerPlayer sp && age > 5 && kind != Kind.CHEST && ((LivingEntityAccessor) sp).ropeunify$isJumping()) { letGo(sp); return; }
        boolean brake = rider instanceof Player p && p.zza < -0.1f;
        double len = line.length();
        double ahead = v >= 0 ? len - s : s;
        double slope = line.tangent(s).y;
        double before = v;
        Line.Hop hop = kind != Kind.PULLEY && v != 0 && ahead < 3 ? straightOn(v > 0 ? 1 : -1, rider) : null;
        int winch = line.winch(level());
        if (winch != 0) {   // Ropeway's own winch, as it pulls a rider
            v += (ZipRider.WINCH_SPEED * winch - v) * 0.15;
            if (brake) v *= Ride.BRAKE;
        } else v = Ride.step(v, slope, 0.0, brake, hop != null ? Double.MAX_VALUE : ahead);
        double cap = RopeUnifyConfig.MAX_SPEED.get() * (fast ? RopeUnifyConfig.TROLLEY_SPEED_MULT.get() : 1.0);
        v = Math.max(-cap, Math.min(cap, v));
        double next = s + v;
        if (kind != Kind.PULLEY && v != 0 && !land.isPositionEntityTicking(BlockPos.containing(anchor(Math.max(0, Math.min(len, next)))))) {
            if (before != 0) v = before;   // the land ahead is not here yet: wait at its edge, then roll on as fast as before
            return;
        }
        if (kind != Kind.PULLEY && (next <= 0 || next >= len) && Math.abs(v) > 0.05) {
            if (hop != null) { moveOnto(hop, Math.abs(v)); return; }
            if (!CartChunks.knowsBeyond(this, land)) { v = before; return; }
        }
        boolean atPost = v > 0 ? next < 1.5 || hop != null && next > len - 1.5 : next > len - 1.5 || hop != null && next < 1.5;   // the post it hangs from is no buffer stop when it goes on past it
        boolean blocked = kind != Kind.PULLEY && !atPost && Math.abs(v) > 1e-4 && blockedAt(next);
        if (next <= 0 || next >= len || blocked) {
            double hit = Math.abs(v);
            if (!blocked) s = Math.max(0, Math.min(len, next));
            if (hit > 0.06 && bumpCooldown <= 0) {
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, (float) Math.min(0.6, hit), 1.6f);
                bumpCooldown = 6;
            }
            v = hit < 0.08 || winch != 0 ? 0 : -Math.signum(v) * hit * 0.3; // the bump: a little rebound, then rest
        } else {
            s = next;
        }
        if (bumpCooldown > 0) bumpCooldown--;
        setPos(anchor(s));
        if (kind == Kind.PULLEY && age > 5 && len - s < 3 == line.point(len).y < line.point(0).y && Math.min(s, len - s) < 3 && rider instanceof net.minecraft.world.entity.LivingEntity who && RopeHang.setDown(who, who.position())) return;   // the foot of the line
        updateYaw();
        resetFallDistance();
        for (Entity p : getPassengers()) p.resetFallDistance();
    }

    /** The line that goes on from this end the way the cart is going (or its rider looks); none when a winch would pull it straight back. */
    private Line.Hop straightOn(int end, Entity rider) {
        Vec3 way = line.tangent(end > 0 ? line.length() : 0).scale(end);
        if (rider instanceof Player p) way = p.getLookAngle();
        way = way.multiply(1, 0, 1).normalize();
        Line.Hop best = null;
        double score = 0.3;   // Ropeway's own limit for a rider
        for (Line.Hop h : line.next(level(), end)) {
            double sc = h.line().tangent(h.s()).scale(h.sign()).multiply(1, 0, 1).normalize().dot(way);
            if (sc > score && h.line().winch(level()) * h.sign() >= 0) { score = sc; best = h; }
        }
        return best;
    }

    private void moveOnto(Line.Hop h, double speed) {
        line = h.line();
        provider = line.provider();
        lineTag = line.save();
        s = h.s();
        v = speed * h.sign();
        setPos(anchor(s));
        updateYaw();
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
            rollLoot(null);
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
            rollLoot(null);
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
                rollLoot(player);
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
    @Override public boolean shouldRiderSit() { return kind != Kind.PULLEY; }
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
        if (t.contains("LootTable")) setLoot(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse(t.getString("LootTable"))), t.getLong("LootTableSeed"));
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
        if (loot != null) { t.putString("LootTable", loot.location().toString()); t.putLong("LootTableSeed", lootSeed); }
        if (kind == Kind.CHEST) {
            net.minecraft.core.NonNullList<ItemStack> l = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
            for (int i = 0; i < 27; i++) l.set(i, inventory.getItem(i));
            net.minecraft.world.ContainerHelper.saveAllItems(t, l, registryAccess());
        }
    }

    @Override public boolean shouldBeSaved() { return kind != Kind.PULLEY && super.shouldBeSaved(); }
}
