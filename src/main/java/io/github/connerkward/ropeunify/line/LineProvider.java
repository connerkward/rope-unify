package io.github.connerkward.ropeunify.line;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Adapter from one mod's lines to {@link Line}. Two exist: Ropeway (ropeway rope/cable lines) and Chains (Reconnectible Chains / Ziplines: Rezipped lines). */
public interface LineProvider {
    String id();
    /** Lines that may pass within r blocks of c. */
    List<Line> near(Level level, Vec3 c, double r);
    /** Rebuild a line from {@link Line#save()}; null if it is gone or not loaded yet. */
    Line load(Level level, CompoundTag tag);
}
