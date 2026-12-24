package io.github.connerkward.ropeunify.oreline;

import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * The land's shape without its detail, some hundred times cheaper than a true height: the noise router's depth falls evenly with y, and the ground
 * lies about where it crosses zero. good enough to pass over the places that cannot hold a line.
 */
record Rough(DensityFunction depth) implements Heights {
    private static final int LOW = 0, HIGH = 200;

    @Override public int at(int x, int z) {
        double a = depth.compute(new DensityFunction.SinglePointContext(x, LOW, z)), b = depth.compute(new DensityFunction.SinglePointContext(x, HIGH, z));
        if (!(a > b)) return LOW; // not a world of this kind
        return (int) Math.round(LOW + (HIGH - LOW) * Math.clamp(a / (a - b), -1, 2));
    }
}
