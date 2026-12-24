package io.github.connerkward.ropeunify.line;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** One rideable line, seen through the same few questions whichever mod owns it. s runs 0..length() along the line. */
public interface Line {
    /** Provider id (see {@link LineProvider#id()}). */
    String provider();
    /** Equal lines (same two ends) compare equal even when the object was rebuilt. */
    Object identity();
    double length();
    Vec3 point(double s);
    /** Unit direction of increasing s. */
    Vec3 tangent(double s);
    /** s of the point of the line closest to p. */
    double closest(Vec3 p);
    boolean valid();
    /** The line is not cut, only out of loaded land: look for it again later. */
    default boolean unloaded() { return false; }
    /** What must stay loaded for the line to be there and its winch to pull. */
    default java.util.List<net.minecraft.core.BlockPos> supports() { return java.util.List.of(); }
    /** Another line that starts at this one's far end (end = 1) or near end (-1): where on it, and which way is away from the joint. */
    record Hop(Line line, double s, int sign) {}
    default java.util.List<Hop> next(net.minecraft.world.level.Level level, int end) { return java.util.List.of(); }
    /** Which way a powered winch pulls along the line: 1 to its far end, -1 to its near end, 0 none. */
    default int winch(net.minecraft.world.level.Level level) { return 0; }
    /** Enough to find the same line again after a reload (provider id is stored by the caller). */
    CompoundTag save();
    /** Has play enough to swing on (a rope); a line strung taut between posts has not. */
    default boolean loose() { return false; }
}
