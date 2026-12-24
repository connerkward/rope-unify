package io.github.connerkward.ropeunify.oreline;

import com.mojang.serialization.MapCodec;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.RopeUnifyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** An old ore line where {@link Site} finds a slope for it. Heights only, so {@code /locate} finds them too. */
public final class OreLineStructure extends Structure {
    public static final MapCodec<OreLineStructure> CODEC = simpleCodec(OreLineStructure::new);

    public OreLineStructure(StructureSettings settings) { super(settings); }

    @Override public StructureType<?> type() { return RopeUnify.ORE_LINE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if (!RopeUnifyConfig.ORE_LINES.get()) return Optional.empty();
        var gen = c.chunkGenerator();
        var router = c.randomState().router();
        int x = c.chunkPos().getMiddleBlockX(), z = c.chunkPos().getMiddleBlockZ(), sea = gen.getSeaLevel();
        if (!Site.promising(new Rough(router.depth()), x, z, sea)) return Optional.empty();
        Site s = Site.find(new Ground(router, c.heightAccessor().getMinBuildHeight()), x, z, sea);
        if (s == null) return Optional.empty();
        int[] m = s.at(s.length() / 2, 0);
        BlockPos at = new BlockPos(m[0], (s.top() + s.foot()) / 2, m[1]);
        return Optional.of(new GenerationStub(at, b -> {
            int[] f = s.at(s.length(), 0);
            Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(f[0]), QuartPos.fromBlock(s.foot()), QuartPos.fromBlock(f[1]), c.randomState().sampler());
            b.addPiece(new OreLinePiece(s, wood(biome), c.random().nextLong()));
        }));
    }

    private static String wood(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_BADLANDS) || !b.value().hasPrecipitation()) return "acacia";
        return b.value().getBaseTemperature() < 0.45f ? "spruce" : "oak";
    }
}
