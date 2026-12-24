package io.github.connerkward.ropeunify;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Setup commands (permission 2, so tour functions can use them):
 *   /tradewind_ropeway_carts line cable|rope &lt;anchorA&gt; &lt;anchorB&gt;   string a Ropeway line between two placed anchors
 *   /tradewind_ropeway_carts line chain &lt;postA&gt; &lt;postB&gt;           link two blocks with a Reconnectible Chains chain (knots made as needed)
 */
public final class RopeUnifyCommands {
    private RopeUnifyCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tradewind_ropeway_carts").requires(s -> s.hasPermission(2));
        for (String kind : new String[] {"cable", "rope"}) {
            root.then(Commands.literal("line").then(Commands.literal(kind)
                .then(Commands.argument("a", BlockPosArgument.blockPos()).then(Commands.argument("b", BlockPosArgument.blockPos()).executes(c -> {
                    BlockPos a = BlockPosArgument.getBlockPos(c, "a"), b = BlockPosArgument.getBlockPos(c, "b");
                    var l = LineBuilders.ropeway(c.getSource().getLevel(), a, b, kind.equals("rope"));
                    if (l == null) { c.getSource().sendFailure(Component.literal("both ends must be ropeway:anchor blocks")); return 0; }
                    return 1;
                })))));
        }
        root.then(Commands.literal("line").then(Commands.literal("chain")
            .then(Commands.argument("a", BlockPosArgument.blockPos()).then(Commands.argument("b", BlockPosArgument.blockPos()).executes(c -> {
                boolean ok = LineBuilders.chain(c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "a"), BlockPosArgument.getBlockPos(c, "b"));
                if (!ok) c.getSource().sendFailure(Component.literal("could not link (already linked, or a position is not a block)"));
                return ok ? 1 : 0;
            })))));
        e.getDispatcher().register(root);
    }
}
