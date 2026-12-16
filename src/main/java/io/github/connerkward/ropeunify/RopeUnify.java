package io.github.connerkward.ropeunify;

import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.event.RideInteraction;
import io.github.connerkward.ropeunify.item.LineCartItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RopeUnify.ID)
public final class RopeUnify {
    public static final String ID = "tradewind_ropeway_carts";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);

    public static final DeferredHolder<EntityType<?>, EntityType<LineCart>> CART_ENTITY = ENTITIES.register("zipline_cart", () -> type(LineCart.Kind.CART, "zipline_cart"));
    public static final DeferredHolder<EntityType<?>, EntityType<LineCart>> CHEST_ENTITY = ENTITIES.register("zipline_cart_chest", () -> type(LineCart.Kind.CHEST, "zipline_cart_chest"));
    public static final DeferredHolder<EntityType<?>, EntityType<LineCart>> PULLEY_ENTITY = ENTITIES.register("pulley", () -> type(LineCart.Kind.PULLEY, "pulley"));

    public static final DeferredItem<Item> ZIPLINE_CART = ITEMS.register("zipline_cart", () -> new LineCartItem(new Item.Properties().stacksTo(16), LineCart.Kind.CART));
    public static final DeferredItem<Item> ZIPLINE_CART_CHEST = ITEMS.register("zipline_cart_chest", () -> new LineCartItem(new Item.Properties().stacksTo(16), LineCart.Kind.CHEST));

    private static EntityType<LineCart> type(LineCart.Kind kind, String name) {
        return EntityType.Builder.<LineCart>of((t, l) -> new LineCart(t, l, kind), MobCategory.MISC)
            .sized(kind == LineCart.Kind.PULLEY ? 0.4f : 0.98f, kind == LineCart.Kind.PULLEY ? 0.4f : 0.7f)
            .clientTrackingRange(10).updateInterval(1).noSummon().build(ID + ":" + name);
    }

    public RopeUnify(IEventBus bus, ModContainer container) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, RopeUnifyConfig.SPEC);
        bus.addListener(RopeUnify::tabs);
        NeoForge.EVENT_BUS.register(RideInteraction.class);
        NeoForge.EVENT_BUS.register(RopeUnifyCommands.class);
    }

    private static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(ZIPLINE_CART);
            e.accept(ZIPLINE_CART_CHEST);
        }
    }
}
