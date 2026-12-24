package io.github.connerkward.ropeunify.oreline;

/** The ground before anything is built: y of the first block above solid ground (water does not count as ground). */
@FunctionalInterface
interface Heights { int at(int x, int z); }
