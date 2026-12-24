package io.github.connerkward.ropeunify.oreline;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.common.LineKind;
import io.github.pozzitiv4ik.ropeway.v1_21_1.block.AnchorBlock;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The whole of one ore line: both ends, the masts, the cables and what still hangs on them. */
public final class OreLinePiece extends StructurePiece {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(Works.LOOT));
    final Site site;
    private final String wood;
    private final long seed;
    final List<int[]> tunnel;
    private final boolean kept;
    private Works works;
    private final Map<String, BlockState> states = new HashMap<>();

    OreLinePiece(Site site, String wood, long seed) { this(site, wood, seed, List.of(), false); }

    OreLinePiece(Site site, String wood, long seed, List<int[]> tunnel, boolean kept) {
        super(RopeUnify.ORE_LINE_PIECE.get(), 0, new BoundingBox(0, 0, 0, 0, 0, 0));
        this.site = site; this.wood = wood; this.seed = seed; this.tunnel = tunnel; this.kept = kept;
        boundingBox = BoundingBox.encapsulatingPositions(works().cells.keySet().stream().map(p -> pos(p.u(), p.y(), p.v())).toList()).orElseThrow();
    }

    public OreLinePiece(StructurePieceSerializationContext c, CompoundTag t) {
        super(RopeUnify.ORE_LINE_PIECE.get(), t);
        int[] s = t.getIntArray("site"), m = t.getIntArray("masts");
        List<int[]> masts = new ArrayList<>();
        for (int i = 0; i + 1 < m.length; i += 2) masts.add(new int[] {m[i], m[i + 1]});
        site = new Site(s[0], s[1], s[2], s[3], s[4], s[5], masts); wood = t.getString("wood"); seed = t.getLong("seed"); kept = t.getBoolean("kept");
        int[] w = t.getIntArray("tunnel");
        tunnel = new ArrayList<>();
        for (int i = 0; i + 2 < w.length; i += 3) tunnel.add(new int[] {w[i], w[i + 1], w[i + 2]});
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
        t.putIntArray("site", new int[] {site.ox(), site.oz(), site.turn(), site.length(), site.top(), site.foot()});
        t.putIntArray("masts", site.masts().stream().flatMapToInt(java.util.Arrays::stream).toArray());
        t.putString("wood", wood); t.putLong("seed", seed); t.putBoolean("kept", kept);
        t.putIntArray("tunnel", tunnel.stream().flatMapToInt(java.util.Arrays::stream).toArray());
    }

    synchronized Works works() { if (works == null) works = new Works(site, seed, tunnel, kept); return works; }
    BlockPos pos(int u, int y, int v) { int[] p = site.at(u, v); return new BlockPos(p[0], y, p[1]); }

    private BlockState state(String text) {
        return states.computeIfAbsent(text, k -> {
            try { return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), Works.resolve(k, wood), false).blockState().rotate(Rotation.values()[site.turn() & 3]); }
            catch (CommandSyntaxException e) { throw new IllegalStateException(k, e); }
        });
    }

    private static boolean open(BlockState st) { return st.canBeReplaced() || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS) || st.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(); }

    @Override
    public synchronized void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
        Works all = works();
        clearWay(level, clip);
        List<BlockPos> joined = new ArrayList<>();
        all.cells.forEach((p, text) -> {
            BlockPos at = pos(p.u(), p.y(), p.v());
            if (!clip.isInside(at)) return;
            BlockState now = level.getBlockState(at);
            if (text.startsWith("?")) {
                if (!open(now) && now.getFluidState().isEmpty() && !(now.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)) return;
                text = text.substring(1);
            }
            int hash = text.indexOf('#');
            BlockState st = state(hash < 0 ? text : text.substring(0, hash));
            if (st.isAir() && now.isAir()) return;
            if (st.hasProperty(BlockStateProperties.WATERLOGGED)) st = st.setValue(BlockStateProperties.WATERLOGGED, false);
            level.setBlock(at, st, Block.UPDATE_CLIENTS);
            if (st.getBlock() instanceof CrossCollisionBlock || st.getBlock() instanceof StairBlock) joined.add(at);
            if (hash > 0 && level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity box) box.setLootTable(LOOT, seed ^ at.asLong());
        });
        all.footings.forEach((p, text) -> {
            BlockPos.MutableBlockPos at = pos(p.u(), p.y(), p.v()).mutable();
            if (!clip.isInside(at)) return;
            for (int i = 1; i <= 30; i++) {
                at.move(0, -1, 0);
                BlockState now = level.getBlockState(at);
                if (at.getY() <= level.getMinBuildHeight() || !open(now) && now.getFluidState().isEmpty()) break;
                level.setBlock(at, state(text), Block.UPDATE_CLIENTS);
            }
        });
        for (BlockPos at : joined) {   // fences and corner stairs look at their neighbours once those stand
            if (level.getChunk(at) instanceof ProtoChunk c) c.markPosForPostprocessing(at);
            else level.setBlock(at, Block.updateFromNeighbourShapes(level.getBlockState(at), level, at), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        cables(level, clip);
        BlockPos siding = pos(site.length() + 4, site.foot(), 0);
        var ore = clip.isInside(siding) ? EntityType.CHEST_MINECART.create(level.getLevel()) : null;
        if (ore != null) {
            ore.setPos(siding.getX() + 0.5, siding.getY() + 0.0625, siding.getZ() + 0.5);
            ore.setLootTable(LOOT, seed ^ 7);
            level.addFreshEntity(ore);
        }
    }

    /** The way the line was cut through the wood: no tree in it, and none over the works. */
    private void clearWay(WorldGenLevel level, BoundingBox clip) {
        for (int u = -10; u <= site.length() + Site.REACH_ON; u++) for (int v = -5; v <= 5; v++) {
            boolean between = u > 3 && u < site.length() - 6;
            if (between && Math.abs(v) > 3) continue;
            BlockPos at = pos(u, 0, v);
            if (!clip.isInside(at.atY(clip.minY()))) continue;
            BlockPos.MutableBlockPos p = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX(), at.getZ()) + 40).mutable();
            for (int i = 0; i < 70; i++, p.move(0, -1, 0)) {
                BlockState st = level.getBlockState(p);
                if (st.isAir()) continue;
                if (st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS) || st.is(Blocks.VINE) || st.is(Blocks.SNOW) && level.getBlockState(p.below()).is(BlockTags.LEAVES) || st.is(Blocks.BEE_NEST)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                else break;
            }
        }
    }

    /** Each cable goes in with the chunk of its upper anchor: Ropeway finds its own middle when it loads (docs/research/ropeway-integration.md). */
    private void cables(WorldGenLevel level, BoundingBox clip) {
        List<int[]> anchors = site.anchors();
        BlockState st = state("ropeway:anchor[face=ceiling,facing=east]");
        for (int i = 0; i + 1 < anchors.size(); i++) {
            BlockPos a = pos(anchors.get(i)[0], anchors.get(i)[1], 0), b = pos(anchors.get(i + 1)[0], anchors.get(i + 1)[1], 0);
            if (!clip.isInside(a)) continue;
            RopeLine rope = RopeLine.between(level.getLevel(), a, AnchorBlock.eye(st), b, AnchorBlock.eye(st), LineKind.CABLE, LineKind.CABLE.slack);
            Line line = RopewayLines.wrap(rope);
            // the full cart is on the first cable, an empty one on the last; both have long since rolled to the lower end
            boolean full = i == 0;
            LineCart cart = !full && i + 2 < anchors.size() ? null : (full ? RopeUnify.CHEST_ENTITY : RopeUnify.CART_ENTITY).get().create(level.getLevel());
            if (cart != null) {
                cart.attach(line, line.length() - 1.5);
                if (full) cart.setLoot(LOOT, seed ^ 11);
                cart.setPos(a.getX() + 0.5, a.getY() - 1, a.getZ() + 0.5);
            }
            rope.setPos(a.getX() + 0.5, a.getY(), a.getZ() + 0.5);
            level.addFreshEntity(rope);
            if (cart != null) level.addFreshEntity(cart);
        }
    }
}
