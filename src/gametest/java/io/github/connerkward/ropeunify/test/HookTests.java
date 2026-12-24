package io.github.connerkward.ropeunify.test;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import com.yyon.grapplinghook.content.customization.data.HookCustomization;
import com.yyon.grapplinghook.util.Vec;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Skybound's hook thrown at our lines (MM-163). */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class HookTests {
    /** From 5 below and 2 beside the line's middle, straight at it (aside: that far past it). */
    static GrapplinghookEntity thrown(GameTestHelper h, Line l, double aside) {
        Vec3 mid = l.point(l.length() / 2), away = l.tangent(l.length() / 2).cross(new Vec3(0, 1, 0)).normalize();
        Player p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 feet = mid.add(away.scale(2)).add(0, -5 - p.getEyeHeight(), 0);
        p.moveTo(feet.x, feet.y, feet.z);
        h.getLevel().addFreshEntity(p);
        GrapplinghookEntity hook = new GrapplinghookEntity(h.getLevel(), p, true, new HookCustomization(), false);
        Vec3 dir = mid.add(away.scale(-aside)).add(0, 0.1, 0).subtract(p.getEyePosition());
        hook.shoot(new Vec(dir.x, dir.y, dir.z), 2, 0);
        h.getLevel().addFreshEntity(hook);
        return hook;
    }

    static void catches(GameTestHelper h, Line l, Runnable cut) {
        GrapplinghookEntity hook = thrown(h, l, 0);
        h.runAfterDelay(10, () -> {
            h.assertTrue(hook.isAlive() && hook.attachment() != null, "the hook holds");
            double off = l.point(l.closest(hook.position())).distanceTo(hook.position());
            h.assertTrue(off < 0.1, "on the line itself, off by " + off);
            cut.run();
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(hook.isRemoved(), "a cut line lets the hook go");
            hook.shootingEntity.discard();
            h.succeed();
        });
    }

    @GameTest(template = RopeUnifyTests.T)
    public static void hookCatchesRopewayLine(GameTestHelper h) {
        RopeLine rl = RopeUnifyTests.ropewayLine(h, 14, 12, 12);
        h.runAfterDelay(3, () -> catches(h, RopewayLines.wrap(rl), rl::discard));
    }

    @GameTest(template = RopeUnifyTests.T)
    public static void hookCatchesChainLine(GameTestHelper h) {
        Line l = RopeUnifyTests.chainLine(h, 14, 12, 12);
        h.runAfterDelay(3, () -> catches(h, l, () -> h.setBlock(new net.minecraft.core.BlockPos(1, 12, 5), Blocks.AIR)));
    }

    @GameTest(template = RopeUnifyTests.T)
    public static void hookThatMissesFliesOn(GameTestHelper h) {
        RopeLine rl = RopeUnifyTests.ropewayLine(h, 14, 12, 12);
        h.runAfterDelay(3, () -> {
            GrapplinghookEntity hook = thrown(h, RopewayLines.wrap(rl), 1.5);
            h.runAfterDelay(3, () -> {
                h.assertTrue(hook.attachment() == null, "1.5 beside the line is a miss");
                hook.shootingEntity.discard(); hook.discard(); rl.discard();
                h.succeed();
            });
        });
    }
}
