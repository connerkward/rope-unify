package io.github.connerkward.ropeunify;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RopeUnifyConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue REPLACE_REZIPPED_RIDING;
    public static final ModConfigSpec.BooleanValue HAND_PULL;
    public static final ModConfigSpec.DoubleValue MAX_SPEED;
    public static final ModConfigSpec.DoubleValue TROLLEY_SPEED_MULT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        REPLACE_REZIPPED_RIDING = b.comment("true: Rezipped's own hold-use-and-jump ride is switched off and this mod rides every line (Ropeway and Chains) the one way. false: Rezipped keeps its own ride on Chains lines too.")
            .define("replaceRezippedRiding", true);
        HAND_PULL = b.comment("false: W does not pull a rider along a Ropeway line (gravity only, as with Rezipped realisticPhysics). The winch still hauls uphill.")
            .define("handPull", false);
        MAX_SPEED = b.comment("Top speed in blocks per tick for carts and Chains-line riders (Ropeway's own riders are capped at 1.1 by Ropeway).")
            .defineInRange("maxSpeed", 1.1, 0.2, 3.0);
        TROLLEY_SPEED_MULT = b.comment("Speed cap multiplier for a rider who mounted with the Ropeway trolley (pulley) instead of a pickaxe, on Chains lines. Ropeway's own lines keep Ropeway's cap.")
            .defineInRange("trolleySpeedMultiplier", 1.5, 1.0, 3.0);
        SPEC = b.build();
    }

    private RopeUnifyConfig() {}
}
