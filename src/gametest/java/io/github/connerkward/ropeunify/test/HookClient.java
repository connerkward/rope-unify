package io.github.connerkward.ropeunify.test;

import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import com.yyon.grapplinghook.content.registry.internal.ModItems;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import io.github.connerkward.ropeunify.line.LineSystem;
import io.github.pozzitiv4ik.ropeway.common.LineKind;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModBlocks;
import java.util.List;
import io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.LoggerFactory;

/** {@code xvfb-run ./gw runHookClient}: a real client throws Skybound's hook at a line, swings, presses jump (with the setting on, then off), climbs and rides off with a pickaxe. */
@EventBusSubscriber(modid = "tradewind_ropeway_carts", value = Dist.CLIENT)
public class HookClient {
    static final BlockPos A = new BlockPos(0, -44, 0), B = new BlockPos(24, -46, 0), STAND = new BlockPos(12, -50, 9);
    static int t = -1, round, bad;
    static boolean opening;

    static void say(String s, Object... a) { LoggerFactory.getLogger("hookclient").info("HOOK " + s, a); }
    static void check(boolean ok, String what) { say("{} {}", ok ? "ok  " : "BAD ", what); if (!ok) bad++; }

    static void key(KeyMapping k, boolean down) { KeyMapping.set(k.getKey(), down); if (down) KeyMapping.click(k.getKey()); }

    static List<GrapplinghookEntity> hooks(ServerLevel l) {
        return l.getEntitiesOfClass(GrapplinghookEntity.class, new net.minecraft.world.phys.AABB(-50, -64, -50, 80, 0, 50), e -> e.isAlive());
    }

    static void shot(Minecraft mc, String name) { Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {}); }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("ropeunify.hookclient")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opening && mc.getOverlay() == null && mc.screen != null) {
            opening = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(6);
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("hook", new LevelSettings("hook", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), new TitleScreen());
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen != null) mc.setScreen(null);
        t++;
        ServerLevel l = mc.getSingleplayerServer().overworld();
        ServerPlayer p = l.getServer().getPlayerList().getPlayers().get(0);
        Vec3 mid = new Vec3(12.5, -45.5, 0.5);
        if (t == 40 && round == 0) l.getServer().execute(() -> {
            l.setDayTime(3000);
            for (BlockPos x : List.of(A, B)) {
                for (int y = -60; y < x.getY(); y++) l.setBlock(x.atY(y), Blocks.OAK_LOG.defaultBlockState(), 3);
                l.setBlock(x, ModBlocks.ANCHOR.get().defaultBlockState(), 3);
            }
            Vec3 a = Lines.eye(l, A), b = Lines.eye(l, B);
            l.addFreshEntity(RopeLine.between(l, A, a.subtract(Vec3.atLowerCornerOf(A)), B, b.subtract(Vec3.atLowerCornerOf(B)), LineKind.CABLE, LineKind.CABLE.slack));
            p.getInventory().setItem(0, new ItemStack(ModItems.GRAPPLING_HOOK.get()));
            p.getInventory().setItem(1, new ItemStack(Items.IRON_PICKAXE));
        });
        if (t == 60) {
            RopeUnifyConfig.JUMP_KEEPS_ROPE.set(round != 1);
            say("round {}: jumpKeepsRope {}", round, round != 1);
            l.getServer().execute(() -> { l.setBlock(STAND, Blocks.OAK_PLANKS.defaultBlockState(), 3); p.teleportTo(l, 12.5, -49, 9.5, 180, 0); });
            mc.player.getInventory().selected = 0;
        }
        if (t == 80) mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, LineSystem.nearest(mc.level, mid, 3).point().add(0, 0.15, 0));
        if (t == 85) key(mc.options.keyUse, true);
        if (t == 87) key(mc.options.keyUse, false);
        if (t == 100) {
            check(hooks(l).size() == 1 && hooks(l).get(0).attachment() != null && LineSystem.nearest(l, hooks(l).get(0).position(), 0.2) != null, "the hook hangs on the line");
            l.getServer().execute(() -> l.setBlock(STAND, Blocks.AIR.defaultBlockState(), 3));
        }
        if (round == 2 && t == 114) {   // one look from the side
            var from = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, 25, -51, 9);
            from.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(12.5, -51, 2));
            from.setOldPosAndRot();
            mc.options.hideGui = true;
            mc.setCameraEntity(from);
        }
        if (round == 2 && t == 116) { shot(mc, "side"); mc.setCameraEntity(mc.player); mc.options.hideGui = false; }
        if (t == 125) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (t > 100 && t < 150 && t % 6 == 0) say("t {} at {} speed {}", t, mc.player.position(), String.format("%.2f", mc.player.getDeltaMovement().length()));
        if (t == 128) { check(!mc.player.onGround() && !hooks(l).isEmpty(), "swinging"); shot(mc, "swing" + round); key(mc.options.keyJump, true); }
        if (t == 131) key(mc.options.keyJump, false);
        if (t == 136) {
            boolean kept = !hooks(l).isEmpty();
            check(kept == (round != 1), "after jump the rope is " + (kept ? "kept" : "gone"));
            if (round == 1) { mc.options.setCameraType(CameraType.FIRST_PERSON); round = 2; t = 41; }
        }
        if (round == 0 && t == 145) key(mc.options.keyUse, true);
        if (round == 0 && t == 147) key(mc.options.keyUse, false);
        if (round == 0 && t == 155) { check(hooks(l).isEmpty(), "using the hook again lets go"); mc.options.setCameraType(CameraType.FIRST_PERSON); round = 1; t = 41; }
        if (round == 2 && t == 180) { key(mc.options.keyShift, true); key(mc.options.keyUp, true); }
        if (round == 2 && t > 180 && t < 400 && mc.player.getEyePosition().distanceTo(hooks(l).isEmpty() ? Vec3.ZERO : hooks(l).get(0).position()) < 3) {
            say("climbed by t {}", t);
            key(mc.options.keyShift, false); key(mc.options.keyUp, false);
            mc.player.getInventory().selected = 1;
            t = 400;
        }
        if (round == 2 && t == 399) { check(false, "climbed to the line, eye at " + mc.player.getEyePosition()); key(mc.options.keyShift, false); key(mc.options.keyUp, false); }
        if (t == 408) mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, LineSystem.nearest(mc.level, mc.player.getEyePosition(), 6).point());
        if (t == 410) key(mc.options.keyUse, true);
        if (t == 412) key(mc.options.keyUse, false);
        if (t == 430) {
            check(p.getVehicle() != null, "a pickaxe takes the line from the rope: rides " + p.getVehicle());
            check(hooks(l).isEmpty(), "and the hook is let go, hooks " + hooks(l).size());
            shot(mc, "ride");
        }
        if (t == 445) { say(bad == 0 ? "ALL OK" : bad + " BAD"); Runtime.getRuntime().halt(bad == 0 ? 0 : 1); }
    }
}
