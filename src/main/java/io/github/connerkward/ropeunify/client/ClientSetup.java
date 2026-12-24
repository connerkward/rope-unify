package io.github.connerkward.ropeunify.client;

import io.github.connerkward.ropeunify.RopeUnify;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = RopeUnify.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(RopeUnify.CART_ENTITY.get(), LineCartRenderer::new);
        e.registerEntityRenderer(RopeUnify.CHEST_ENTITY.get(), LineCartRenderer::new);
        e.registerEntityRenderer(RopeUnify.PULLEY_ENTITY.get(), LineCartRenderer::new);
        e.registerEntityRenderer(RopeUnify.HANG_ENTITY.get(), HangRope::new);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(HangRope.class);
    }
}
