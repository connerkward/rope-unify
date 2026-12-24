// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.connerkward.ropeunify.entity.RopeHang;
import io.github.connerkward.ropeunify.line.HangingLines;
import io.github.connerkward.ropeunify.line.Line;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** The rope goes with whoever swings on it. A physics rope is bent through the hands; a column of rope blocks is put aside and drawn from its top through the hands. */
public final class HangRope extends EntityRenderer<RopeHang> {
    /** What stood where a rope swings now, client only. */
    private static final Map<Integer, Map<BlockPos, BlockState>> ASIDE = new HashMap<>();
    private static ClientLevel in;

    public HangRope(EntityRendererProvider.Context c) { super(c); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        ClientLevel l = Minecraft.getInstance().level;
        if (l != in) { ASIDE.clear(); in = l; }
        if (l == null) return;
        Set<Integer> now = new HashSet<>();
        for (Entity x : l.entitiesForRendering()) {
            if (!(x instanceof RopeHang h) || !h.swings()) continue;
            if (ASIDE.containsKey(h.getId())) { now.add(h.getId()); continue; }
            Line line = h.line();
            if (line == null) continue;
            if (line.provider().equals(HangingLines.ID)) { ASIDE.put(h.getId(), aside(l, (BlockPos) line.identity())); now.add(h.getId()); }
            else if (ModList.get().isLoaded("simulated")) StrandBend.bend(h, line);
        }
        ASIDE.entrySet().removeIf(a -> {
            if (now.contains(a.getKey())) return false;
            a.getValue().forEach((p, s) -> { if (l.getBlockState(p).isAir() || l.getBlockState(p).is(Blocks.WATER)) l.setBlock(p, s, 18); });
            return true;
        });
    }

    private static Map<BlockPos, BlockState> aside(ClientLevel l, BlockPos top) {
        Map<BlockPos, BlockState> was = new HashMap<>();
        for (BlockPos p = top; HangingLines.rope(l, p); p = p.below()) was.put(p, l.getBlockState(p));
        was.forEach((p, s) -> l.setBlock(p, s.getFluidState().isEmpty() ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), 18));
        return was;
    }

    @Override public boolean shouldRender(RopeHang e, Frustum f, double x, double y, double z) { return true; }
    @Override public ResourceLocation getTextureLocation(RopeHang e) { return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS; }

    @Override public void render(RopeHang e, float yaw, float part, PoseStack ps, MultiBufferSource buf, int light) {
        Line line = e.line();
        if (!e.swings() || line == null || !line.provider().equals(HangingLines.ID)) return;
        Vec3 at = e.getPosition(part);
        List<Vec3> p = new ArrayList<>(List.of(line.point(0).subtract(at), Vec3.ZERO));
        double rest = Math.max(0, line.length() - e.held());
        Vec3 back = e.position().subtract(e.xo, e.yo, e.zo).scale(-1.5);
        for (double d = 1; d < rest + 1; d++) { double n = Math.min(d, rest); p.add(new Vec3(back.x * Math.sqrt(n), -n, back.z * Math.sqrt(n))); }
        VertexConsumer b = buf.getBuffer(RenderType.leash());
        var m = ps.last().pose();
        for (int side = 0; side < 2; side++) for (int k = 0; k < p.size(); k++) {
            int i = side == 0 ? k : p.size() - 1 - k;
            Vec3 q = p.get(i);
            float dx = side == 0 ? 0.06f : 0, dz = side == 0 ? 0 : 0.06f, c = i % 2 == 0 ? 0.8f : 1;
            b.addVertex(m, (float) q.x - dx, (float) q.y, (float) q.z - dz).setColor(0.62f * c, 0.49f * c, 0.31f * c, 1).setLight(light);
            b.addVertex(m, (float) q.x + dx, (float) q.y, (float) q.z + dz).setColor(0.62f * c, 0.49f * c, 0.31f * c, 1).setLight(light);
        }
    }
}
