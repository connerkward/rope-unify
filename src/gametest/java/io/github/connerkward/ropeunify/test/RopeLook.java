// Conner Ward via Opus 5.6 2026
package io.github.connerkward.ropeunify.test;

import dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** tools/look.sh: the stage for a real player on ropes. {@link RopeLookClient} presses the keys. A: Ropeway's hanging rope. B: Create Aeronautics' rope, steep. C: the same, as a slide. */
@EventBusSubscriber(modid = "tradewind_ropeway_carts")
public class RopeLook {
    static final boolean ON = Boolean.getBoolean("ropes.look");
    static final int B = 240, C = 480, END = 640;
    private static int t = -1;

    private static void box(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, Block b) { for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) l.setBlock(p, b.defaultBlockState(), 2); }

    private static void strand(ServerLevel l, BlockPos a, BlockPos b) {
        for (BlockPos p : new BlockPos[]{a, b}) l.setBlock(p, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("simulated:rope_connector")).defaultBlockState(), 3);
        RopeItem.getRopeHolder(l, a).createRope(RopeItem.getRopeHolder(l, b), false);
    }

    private static void mast(ServerLevel l, int z) {
        box(l, 0, 61, z, 0, 78, z, Blocks.STRIPPED_SPRUCE_LOG);
        box(l, 1, 76, z, 5, 76, z, Blocks.SPRUCE_PLANKS);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        if (!ON || e.getServer().getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer p = e.getServer().getPlayerList().getPlayers().getFirst();
        ServerLevel l = p.serverLevel();
        if (++t == 0) {
            l.setDayTime(3000);
            box(l, -14, 60, -10, 24, 60, 64, Blocks.GRASS_BLOCK);
            mast(l, 0); mast(l, 25);
            for (int y = 75; y >= 63; y--) l.setBlock(new BlockPos(4, y, 0), ModBlocks.ROPE.get().defaultBlockState(), 2);
            strand(l, new BlockPos(4, 75, 25), new BlockPos(4, 61, 28));
            box(l, 0, 61, 50, 0, 70, 50, Blocks.STONE_BRICKS); box(l, -2, 70, 46, 2, 70, 50, Blocks.STONE_BRICKS);
            strand(l, new BlockPos(1, 74, 51), new BlockPos(1, 62, 63));
            p.setGameMode(GameType.SURVIVAL);
        }
        if (t < 30) p.teleportTo(l, 4.5, 61, -1.2, 0, -10);
        if (t == B + 20) { p.stopRiding(); p.teleportTo(l, 4.5, 61, 24.2, 0, -30); }
        if (t == C + 20) { p.stopRiding(); p.teleportTo(l, 0.6, 71, 50.4, 0, 25); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE)); }
        if (t % 5 == 0) HangTests.log("look t%d at %.1f %.1f %.1f on %s hp %.0f", t, p.getX(), p.getY(), p.getZ(), p.getVehicle(), p.getHealth());
        if (t == END) e.getServer().halt(false);
    }
}
