package io.github.connerkward.ropeunify.oreline;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;

import java.util.HashMap;
import java.util.Map;

/**
 * The ground's height read from the density the land is made of, without making any of it. The game works density out at the corners of cells 4 wide
 * and 8 high and draws straight lines between them; this looks at the same corners, from above {@link Rough}'s guess downwards.
 */
final class Ground implements Heights {
    private static final int CELL = 8, ABOVE = 5, BELOW = 24;

    private final Rough rough;
    private final DensityFunction density;
    private final int bottom;
    private final Map<Long, Integer> known = new HashMap<>();

    Ground(NoiseRouter router, int bottom) { rough = new Rough(router.depth()); density = router.finalDensity(); this.bottom = bottom; }

    @Override public int at(int x, int z) { return known.computeIfAbsent((long) x << 32 | z & 0xffffffffL, k -> look(x, z)); }

    private int look(int x, int z) {
        int y = (Math.floorDiv(rough.at(x, z), CELL) + ABOVE) * CELL;
        double over = density(x, y, z);
        while (over > 0 && y < 400) over = density(x, y += CELL, z); // higher than thought
        for (int i = 0; i < BELOW + ABOVE && y > bottom; i++) {
            double here = density(x, y - CELL, z);
            y -= CELL;
            if (here > 0) return y + (int) Math.ceil(CELL * here / (here - over));
            over = here;
        }
        return y;
    }

    private double density(int x, int y, int z) { return density.compute(new DensityFunction.SinglePointContext(x, y, z)); }
}
