// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.event;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import com.yyon.grapplinghook.content.item.GrapplehookItem;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.GrappleHook;
import io.github.pozzitiv4ik.ropeway.v1_21_1.item.GrapplingHookItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** A grappling hook in the other hand goes out on the shot of a bow, crossbow or gun in place of the arrow or ball: faster, so flatter. The rope is as long as thrown. */
public final class HookShot {
    /** Shots that can take a hook. */
    public static final TagKey<EntityType<?>> CARRIES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(RopeUnify.ID, "carries_hook"));
    public static final double SPEED = 3.0;
    private static final java.util.Map<Player, Long> LAST = new java.util.WeakHashMap<>();

    private HookShot() {}

    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof Player p)) return;
        if (!shot.getType().is(CARRIES) || shot.tickCount > 0) return;
        if (Long.valueOf(l.getGameTime()).equals(LAST.get(p))) { e.setCanceled(true); return; }   // the rest of a charge of shot
        ItemStack off = p.getOffhandItem();
        Vec3 v = shot.getDeltaMovement();
        double speed = Math.min(SPEED, v.length());
        if (speed < 0.3) return;
        boolean gone = off.getItem() instanceof GrapplingHookItem ? ropeway(l, p, v.normalize().scale(speed)) : ModList.get().isLoaded("grapplemod") && Skybound.shoot(l, p, off, v.normalize().scale(speed));
        if (!gone) return;
        off.hurtAndBreak(1, p, LivingEntity.getSlotForHand(InteractionHand.OFF_HAND));
        LAST.put(p, l.getGameTime());
        e.setCanceled(true);
    }

    private static boolean ropeway(ServerLevel l, Player p, Vec3 v) {
        if (GrappleHook.of(p) != null) return false;
        GrappleHook.throwFrom(l, p);
        GrappleHook h = GrappleHook.of(p);
        if (h == null) return false;
        h.setDeltaMovement(v);
        return true;
    }

    private static final class Skybound {
        static boolean shoot(ServerLevel l, Player p, ItemStack off, Vec3 v) {
            if (!(off.getItem() instanceof GrapplehookItem hook) || hook.hasHookEntity(p)) return false;
            hook.throwOffHand(off, l, p, false);
            GrapplinghookEntity h = hook.getHookEntityOffHand(p);
            if (h == null) return false;
            h.setVelocity(v.x, v.y, v.z);
            return true;
        }
    }
}
