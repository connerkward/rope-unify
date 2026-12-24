package io.github.connerkward.ropeunify.test;

import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.LoggerFactory;

/** {@code ./gw -Paero runClientAudit}: loads the classes the client mixins change, which fails if one no longer fits. */
@EventBusSubscriber(modid = "tradewind_ropeway_carts", value = Dist.CLIENT)
public class ClientAudit {
    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("ropeunify.audit")) return;
        int bad = 0;
        for (String c : List.of("com.enzonic.aeronauticswinds.client.RiggingClient", "com.enzonic.aeronauticswinds.client.SailClothClient", "com.enzonic.aeronauticswinds.client.SailPlacementClient",
            "dev.simulated_team.simulated.content.items.rope.RopeItem.ClientRopeItemHandler", "dev.simulated_team.simulated.content.blocks.rope.strand.client.ZiplineClientManager")) {
            try {
                long ours = java.util.Arrays.stream(Class.forName(c).getDeclaredMethods()).filter(m -> m.getName().contains("ropeunify$")).count();
                LoggerFactory.getLogger("audit").info("AUDIT {}: {} of our methods", c, ours);
                if (ours == 0) bad++;
            } catch (Throwable t) { bad++; LoggerFactory.getLogger("audit").error("AUDIT " + c, t); }
        }
        LoggerFactory.getLogger("audit").info("AUDIT {}", bad == 0 ? "ok" : bad + " BAD");
        Runtime.getRuntime().halt(bad == 0 ? 0 : 1);
    }
}
