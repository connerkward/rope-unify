package io.github.connerkward.ropeunify;

import com.enzonic.aeronauticswinds.block.CleatBlock;
import com.enzonic.aeronauticswinds.block.YardBlock;
import com.enzonic.aeronauticswinds.item.TarredRopeItem;
import com.enzonic.aeronauticswinds.registry.AWBlocks;
import com.enzonic.aeronauticswinds.registry.AWDataComponents;
import com.enzonic.aeronauticswinds.sail.rigging.RigAnchors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The rope as Create Atmospherics' rigging. Only touched when that mod is there. */
public final class RigRope {
    private RigRope() {}

    private static Item tarred() { return AWBlocks.TARRED_ROPE.get(); }

    public static boolean started(ItemStack s) { return TarredRopeItem.start(s) != null; }
    static void clear(ItemStack s) { s.remove(AWDataComponents.RIG_START.get()); }
    static void startAt(Level l, ItemStack s, BlockPos at) { s.set(AWDataComponents.RIG_START.get(), new TarredRopeItem.Start(GlobalPos.of(l.dimension(), at), new Vec3(0.5, 0.5, 0.5))); }

    /** Where a rope begins a rig. Not at a fence or wall, where it hangs as anywhere else; those are only a shroud's far end. */
    public static boolean starts(BlockState s) {
        return RigAnchors.mast(s) || RigAnchors.fitting(s) || s.getBlock() instanceof CleatBlock || s.getBlock() instanceof YardBlock;
    }

    static InteractionResult useOn(UseOnContext c) { return tarred().useOn(c); }
    /** forgets a first end left far behind */
    public static void tick(ItemStack s, Level l, Entity e, int slot, boolean selected) { tarred().inventoryTick(s, l, e, slot, selected); }
}
