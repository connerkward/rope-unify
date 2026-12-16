package io.github.connerkward.ropeunify.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.connerkward.ropeunify.entity.LineCart;
import net.minecraft.client.model.MinecartModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/** Placeholder look: the vanilla minecart model hung under the line (chest cart carries a vanilla chest). The pulley draws nothing. */
public class LineCartRenderer extends EntityRenderer<LineCart> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/minecart.png");
    private final MinecartModel<LineCart> model;
    private final EntityRendererProvider.Context ctx;

    public LineCartRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.ctx = ctx;
        this.shadowRadius = 0.0f;
        this.model = new MinecartModel<>(ctx.bakeLayer(ModelLayers.MINECART));
    }

    @Override public void render(LineCart e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.kind == LineCart.Kind.PULLEY) return;
        ps.pushPose();
        ps.translate(0.0, 0.375, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
        ps.scale(-1.0f, -1.0f, 1.0f);
        model.setupAnim(e, 0.0f, 0.0f, -0.1f, 0.0f, 0.0f);
        model.renderToBuffer(ps, buf.getBuffer(model.renderType(TEXTURE)), light, OverlayTexture.NO_OVERLAY, -1);
        ps.popPose();
        if (e.kind == LineCart.Kind.CHEST) {
            ps.pushPose();
            ps.translate(0.0, 0.375, 0.0);
            ps.mulPose(Axis.YP.rotationDegrees(90.0f - yaw));
            ps.scale(0.75f, 0.75f, 0.75f);
            ps.translate(-0.5f, 0.0f, 0.5f);
            ps.mulPose(Axis.YP.rotationDegrees(-90.0f));
            ctx.getBlockRenderDispatcher().renderSingleBlock(Blocks.CHEST.defaultBlockState(), ps, buf, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }

    @Override public ResourceLocation getTextureLocation(LineCart e) { return TEXTURE; }
}
