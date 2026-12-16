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
    /** Enough to find the same line again after a reload (provider id is stored by the caller). */
    CompoundTag save();
}
