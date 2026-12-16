package io.github.connerkward.ropeunify;

import com.evandev.connectiblechains.entity.ChainKnotEntity;
import com.evandev.connectiblechains.entity.Chainable;
import io.github.pozzitiv4ik.ropeway.common.LineKind;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Make lines without a player (the tour's /ropeunify command and the GameTests): neither mod lets /summon create its line entities. */
public final class LineBuilders {
    private LineBuilders() {}

    /** A Ropeway line between two existing anchor blocks (steel cable unless rope = true). Returns null if an end is not an anchor. */
    public static RopeLine ropeway(ServerLevel lv, BlockPos a, BlockPos b, boolean rope) {
        if (!(lv.getBlockState(a).getBlock() instanceof io.github.pozzitiv4ik.ropeway.v1_21_1.block.AnchorBlock)
            || !(lv.getBlockState(b).getBlock() instanceof io.github.pozzitiv4ik.ropeway.v1_21_1.block.AnchorBlock)) return null;
        LineKind kind = rope ? LineKind.ROPE : LineKind.CABLE;
        RopeLine l = RopeLine.between(lv, a, Lines.eye(lv, a).subtract(Vec3.atLowerCornerOf(a)), b, Lines.eye(lv, b).subtract(Vec3.atLowerCornerOf(b)), kind, kind.slack);
        lv.addFreshEntity(l);
        return l;
    }

    /** A Reconnectible Chains link between knots on two existing blocks (a knot is created on each if needed). Returns false if already linked or too far. */
    public static boolean chain(ServerLevel lv, BlockPos a, BlockPos b) {
        ChainKnotEntity ka = ChainKnotEntity.getOrCreate(lv, a, Items.CHAIN, Direction.UP);
        ChainKnotEntity kb = ChainKnotEntity.getOrCreate(lv, b, Items.CHAIN, Direction.UP);
        if (ka == null || kb == null || ka == kb || ka.getChainData(kb) != null || kb.getChainData(ka) != null) return false;
        ka.attachChain(new Chainable.ChainData(kb, Items.CHAIN), kb, true);
        return true;
    }
}
