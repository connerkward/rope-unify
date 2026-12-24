// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.client;

import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.entity.RopeHang;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Both hands over the head, one above the other on a rope, side by side on a pulley; the legs trail. */
public final class HangPose {
    private HangPose() {}

    public static void pose(HumanoidModel<?> m, LivingEntity e, float age) {
        boolean rope = e.getVehicle() instanceof RopeHang;
        if (!rope && !(e.getVehicle() instanceof LineCart c && c.kind == LineCart.Kind.PULLEY)) return;
        double moved = rope ? Math.abs(e.getVehicle().getY() - e.getVehicle().yo) : 0;
        float reach = moved > 0.02 && !((RopeHang) e.getVehicle()).swings() ? Mth.sin(age * 0.5f) * 0.35f : 0.12f, sway = Mth.sin(age * 0.09f) * 0.08f;
        m.rightArm.xRot = -Mth.PI + 0.1f + reach; m.leftArm.xRot = -Mth.PI + 0.1f - reach;
        m.rightArm.yRot = m.leftArm.yRot = 0;
        m.rightArm.zRot = rope ? 0.22f : 0.05f; m.leftArm.zRot = rope ? -0.22f : -0.05f;
        m.rightLeg.xRot = 0.15f + sway; m.leftLeg.xRot = -0.1f - sway;
        m.rightLeg.zRot = 0.03f; m.leftLeg.zRot = -0.03f;
    }
}
