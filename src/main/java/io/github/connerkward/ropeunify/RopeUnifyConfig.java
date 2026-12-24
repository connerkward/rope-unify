package io.github.connerkward.ropeunify;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RopeUnifyConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue REPLACE_REZIPPED_RIDING;
    public static final ModConfigSpec.BooleanValue HAND_PULL, ORE_LINES, CARTS_LOAD_CHUNKS, HOOK_CATCHES_LINES, JUMP_KEEPS_ROPE;
    public static final ModConfigSpec.IntValue MAX_LOADING_CARTS;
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
        ORE_LINES = b.comment("Old ore lines appear in new land: a mine in a hillside, its cable down to a loading tower, carts still on it.")
            .define("oreLines", true);
        CARTS_LOAD_CHUNKS = b.comment("A rolling zipline cart keeps the land just ahead of it loaded, so cargo arrives with nobody near. A few seconds after it stops it holds nothing. false: it waits at the edge of loaded land.")
            .define("cartsLoadChunks", true);
        MAX_LOADING_CARTS = b.comment("At most this many carts on the whole server keep land loaded at once; any more wait at the edge of loaded land.")
            .defineInRange("maxLoadingCarts", 16, 0, 256);
        HOOK_CATCHES_LINES = b.comment("With Skybound: a thrown grappling hook catches on any line it flies into, and you swing from there.")
            .define("hookCatchesLines", true);
        JUMP_KEEPS_ROPE = b.comment("With Skybound: jump in mid-swing keeps the rope (use the hook again to let go). At a ledge or on the ground jump still lets go, and so does a key set for \"Jump and Detach\". false: Skybound's own way, jump always lets go.")
            .define("jumpKeepsRope", true);
        SPEC = b.build();
    }

    private RopeUnifyConfig() {}
}
