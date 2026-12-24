package io.github.connerkward.ropeunify.entity;

import io.github.connerkward.ropeunify.RopeUnifyConfig;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * A rolling cart keeps the land it needs loaded: where it is, a little ahead, and the ends of its line. The tickets run out by themselves
 * {@link #KEEP} ticks after the last renewal, so a cart that rests, breaks or is taken down holds nothing, and nothing is saved.
 */
final class CartChunks {
    static final int KEEP = 60, RENEW = 10;
    static final double AHEAD = 24;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("tradewind_zipline_cart", Comparator.comparingLong(ChunkPos::toLong), KEEP);
    /** Carts that hold land now, and the server tick each last asked. */
    private static final Map<UUID, Integer> HOLDING = new HashMap<>();

    private CartChunks() {}

    /** Land straight on from the line's end, where a next line's middle may lie: a line is only known while its middle is loaded. */
    private static Vec3 beyond(LineCart cart, double d) {
        int end = cart.v >= 0 ? 1 : -1;
        double s = end > 0 ? cart.line().length() : 0;
        Vec3 t = cart.line().tangent(s).multiply(end, 0, end).normalize();
        return cart.line().point(s).add(t.scale(d));
    }

    /** False while the land that would show a next line is still loading. */
    static boolean knowsBeyond(LineCart cart, ServerLevel level) {
        if (!HOLDING.containsKey(cart.getUUID()) || !RopeUnifyConfig.CARTS_LOAD_CHUNKS.get()) return true;   // it cannot load land: what is loaded has to do
        for (int d = 16; d <= 64; d += 16) if (!level.areEntitiesLoaded(new ChunkPos(BlockPos.containing(beyond(cart, d))).toLong())) return false;
        return true;
    }

    static void renew(LineCart cart, ServerLevel level, CompoundTag lineTag) {
        if (!RopeUnifyConfig.CARTS_LOAD_CHUNKS.get()) return;
        int now = level.getServer().getTickCount();
        HOLDING.values().removeIf(t -> Math.abs(now - t) > KEEP);
        if (!HOLDING.containsKey(cart.getUUID()) && HOLDING.size() >= RopeUnifyConfig.MAX_LOADING_CARTS.get()) return;
        HOLDING.put(cart.getUUID(), now);
        hold(level, cart.blockPosition(), 2);
        if (cart.line() == null) {
            for (String end : LineCart.LINE_AT) if (lineTag.contains(end)) hold(level, BlockPos.of(lineTag.getLong(end)), 1);
            return;
        }
        for (double d = 8; d <= AHEAD; d += 8) {   // no chunk on the way may be missed: a chunk next to a held one does not tick its entities
            Vec3 ahead = cart.line().point(Math.max(0, Math.min(cart.line().length(), cart.s + Math.signum(cart.v) * d)));
            hold(level, BlockPos.containing(ahead), 2);
        }
        double left = cart.v >= 0 ? cart.line().length() - cart.s : cart.s;
        if (left < 48 && "ropeway".equals(cart.line().provider())) hold(level, BlockPos.containing(beyond(cart, 40)), 3);
        for (BlockPos p : cart.line().supports()) hold(level, p, 1);
    }

    /** Radius 2 makes the middle chunk tick its entities, 1 only its blocks. */
    private static void hold(ServerLevel level, BlockPos at, int radius) {
        ChunkPos c = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, c, radius, c);
    }
}
