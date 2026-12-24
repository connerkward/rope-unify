// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.test;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** The player's own keys on {@link RopeLook}'s ropes, seen from the side. */
@EventBusSubscriber(modid = "tradewind_ropeway_carts", value = Dist.CLIENT)
public class RopeLookClient {
    private static int t = -1;
    private static Entity eye;
    private static double lastZ;

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        Minecraft m = Minecraft.getInstance();
        if (!RopeLook.ON || m.player == null || m.level == null) return;
        if (++t == 0) { m.options.hideGui = true; m.options.renderDistance().set(6); m.options.pauseOnLostFocus = false; eye = new Marker(EntityType.MARKER, m.level); }
        if (m.screen != null) m.setScreen(null);
        int s = t >= RopeLook.C ? t - RopeLook.C : t >= RopeLook.B ? t - RopeLook.B : t, z = t >= RopeLook.C ? 54 : t >= RopeLook.B ? 25 : 0;
        boolean slide = t >= RopeLook.C;
        eye.moveTo(slide ? 13 : 9.5, slide ? 67 : 67.5, z + 0.5, 90, 0);
        eye.xo = eye.xOld = eye.getX(); eye.yo = eye.yOld = eye.getY(); eye.zo = eye.zOld = eye.getZ(); eye.yRotO = 90; eye.xRotO = 0;
        double dz = m.player.getZ() - lastZ;
        lastZ = m.player.getZ();
        if (slide && s > 30 && s < 50) m.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(1.5, 73.1, 52.4));
        m.options.keyUse.setDown(s == 45);
        boolean climb = !slide && s > 60 && s < 110, swing = !slide && s >= 115 && s < 215;
        if (!slide && s > 30) { m.player.setYRot(0); m.player.setXRot(climb ? -80 : s <= 60 ? (z == 0 ? -10 : -30) : 0); }
        m.options.keyUp.setDown(climb || swing && (s < 125 || dz > 0));
        m.options.keyDown.setDown(swing && s >= 125 && dz <= 0);
        m.options.keyJump.setDown(!slide && s > 190 && s < 220 && dz > 0.15);
        if (s > 40 && s % 4 == 0) Screenshot.grab(m.gameDirectory, String.format("%s%04d.png", slide ? "c" : z == 0 ? "a" : "b", s), m.getMainRenderTarget(), c -> {});
    }

    @SubscribeEvent public static void before(RenderFrameEvent.Pre e) { if (eye != null && t > 30) Minecraft.getInstance().setCameraEntity(eye); }
    @SubscribeEvent public static void after(RenderFrameEvent.Post e) { Minecraft m = Minecraft.getInstance(); if (eye != null && m.player != null) m.setCameraEntity(m.player); }
}
