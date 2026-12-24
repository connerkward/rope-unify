// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.test;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.entity.RopeHang;
import io.github.connerkward.ropeunify.event.RideInteraction;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.StrandLines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The same hands, tool and shot with the pack's Create Aeronautics and Skybound (gradle -Paero runGameTestServer). */
@GameTestHolder("ropeunify_aero")
@PrefixGameTestTemplate(false)
public class StrandTests {
    static final String T = "empty";

    /** Create Aeronautics' rope from (2, y1, 5) to (x2, y2, 5). */
    static void rope(GameTestHelper h, int y1, int x2, int y2) {
        ServerLevel l = h.getLevel();
        Block c = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("simulated:rope_connector"));
        BlockPos a = h.absolutePos(new BlockPos(2, y1, 5)), b = h.absolutePos(new BlockPos(x2, y2, 5));
        for (BlockPos p : new BlockPos[]{a, b}) l.setBlock(p, c.defaultBlockState(), 3);
        h.assertTrue(RopeItem.getRopeHolder(l, a).createRope(RopeItem.getRopeHolder(l, b), false), "no rope");
    }

    static Line line(GameTestHelper h) {
        var near = StrandLines.INSTANCE.near(h.getLevel(), h.absoluteVec(new Vec3(5, 8, 5.5)), 6);
        h.assertTrue(near.size() == 1, "ropes found: " + near.size());
        return near.getFirst();
    }

    @GameTest(template = T, timeoutTicks = 300, batch = "a")
    public static void climbAndSwing(GameTestHelper h) {
        rope(h, 14, 4, 4);
        h.runAfterDelay(20, () -> {
            Line l = line(h);
            Player p = RopeUnifyTests.playerLooking(h, l, ItemStack.EMPTY);
            RopeHang g = HangTests.grab(h, p);
            double y = g.getY();
            p.setXRot(-85);
            p.zza = 1;
            h.runAfterDelay(20, () -> {
                HangTests.log("strand %.1f long, up %.1f in 20 ticks", l.length(), g.getY() - y);
                h.assertTrue(p.getVehicle() == g && g.getY() - y > 1.5, "does not climb: " + (g.getY() - y));
                p.setXRot(0);
                p.setYRot(0);
                h.runAfterDelay(20, () -> { h.assertTrue(p.getVehicle() == g && g.swings(), "does not swing"); h.succeed(); });
            });
        });
    }

    @GameTest(template = T, timeoutTicks = 200, batch = "b")
    public static void pickaxeSlides(GameTestHelper h) {
        rope(h, 12, 15, 5);
        h.runAfterDelay(20, () -> {
            Line l = line(h);
            Player p = RopeUnifyTests.playerLooking(h, l, new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(RideInteraction.handle(p, p.getMainHandItem()), "no rope taken");
            h.assertTrue(p.getVehicle() instanceof LineCart c && c.kind == LineCart.Kind.PULLEY, "no slide: " + p.getVehicle());
            double y = p.getVehicle().getY();
            var ride = p.getVehicle();
            h.runAfterDelay(25, () -> { HangTests.log("slid %.1f down", y - ride.getY()); h.assertTrue(y - ride.getY() > 1, "slid " + (y - ride.getY())); h.succeed(); });
        });
    }

    @GameTest(template = T, timeoutTicks = 100, batch = "c")
    public static void skyboundHookFromABow(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        Player p = HangTests.bare(h, h.absoluteVec(new Vec3(2.5, 6, 2.5)), h.absoluteVec(new Vec3(12, 10, 2.5)));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("grapplemod:grappling_hook"))));
        h.assertTrue(!p.getOffhandItem().isEmpty(), "Skybound's hook has another id: " + BuiltInRegistries.ITEM.keySet().stream().filter(k -> k.getNamespace().equals("grapplemod")).toList());
        Arrow a = HangTests.arrow(l, p);
        h.assertTrue(!l.addFreshEntity(a), "the arrow flies along with the hook");
        var hooks = l.getEntitiesOfClass(GrapplinghookEntity.class, new AABB(p.blockPosition()).inflate(8));
        h.assertTrue(hooks.size() == 1, "hooks in the air: " + hooks.size());
        HangTests.log("Skybound's hook leaves at %.2f", hooks.getFirst().getDeltaMovement().length());
        h.assertTrue(hooks.getFirst().getDeltaMovement().length() > 2.5, "slow: " + hooks.getFirst().getDeltaMovement().length());
        h.succeed();
    }

    /** The Musket Mod's own guns: a musket sends the hook in place of its ball, a blunderbuss one hook in place of nine. */
    @GameTest(template = T, timeoutTicks = 100, batch = "d")
    public static void hookFromAGun(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        if (!net.neoforged.fml.ModList.get().isLoaded("musketmod")) { HangTests.log("no musketmod in libs: gun not tried"); h.succeed(); return; }
        for (String gun : new String[]{"musketmod:musket", "musketmod:blunderbuss"}) {
            Player p = HangTests.bare(h, h.absoluteVec(new Vec3(2.5, 6, 2.5)), h.absoluteVec(new Vec3(12, 10, 2.5)));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(gun))));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("grapplemod:grappling_hook"))));
            Object item = p.getMainHandItem().getItem();
            try { item.getClass().getMethod("fire", net.minecraft.world.entity.LivingEntity.class, Vec3.class).invoke(item, p, p.getLookAngle()); }
            catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
            AABB near = new AABB(p.blockPosition()).inflate(8);
            var hooks = l.getEntitiesOfClass(GrapplinghookEntity.class, near);
            int balls = l.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractHurtingProjectile.class, near).size() + l.getEntities((net.minecraft.world.entity.Entity) null, near, x -> BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).toString().equals("musketmod:bullet")).size();
            HangTests.log("%s: %d hook, %d balls, leaves at %.2f", gun, hooks.size(), balls, hooks.isEmpty() ? 0 : hooks.getFirst().getDeltaMovement().length());
            h.assertTrue(hooks.size() == 1 && balls == 0, gun + ": " + hooks.size() + " hooks, " + balls + " balls");
            hooks.getFirst().discard();
        }
        h.succeed();
    }
}
