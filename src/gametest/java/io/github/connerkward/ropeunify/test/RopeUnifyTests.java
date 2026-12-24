package io.github.connerkward.ropeunify.test;

import com.evandev.connectiblechains.entity.ChainKnotEntity;
import com.evandev.connectiblechains.entity.Chainable;
import com.evandev.zipline.Cables;
import io.github.connerkward.ropeunify.RecipeRewrite;
import io.github.connerkward.ropeunify.RopeUnify;
import io.github.connerkward.ropeunify.entity.LineCart;
import io.github.connerkward.ropeunify.event.RideInteraction;
import io.github.connerkward.ropeunify.line.ChainLines;
import io.github.connerkward.ropeunify.line.Line;
import io.github.connerkward.ropeunify.line.RopewayLines;
import io.github.pozzitiv4ik.ropeway.common.LineKind;
import io.github.pozzitiv4ik.ropeway.common.Ride;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.RopeLine;
import io.github.pozzitiv4ik.ropeway.v1_21_1.entity.ZipRider;
import io.github.pozzitiv4ik.ropeway.v1_21_1.line.Lines;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModBlocks;
import io.github.pozzitiv4ik.ropeway.v1_21_1.registry.ModItems;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Server-side tests of the unified ride and the carts on REAL Ropeway and Chains lines (no client needed). */
@GameTestHolder("tradewind_ropeway_carts")
@PrefixGameTestTemplate(false)
public class RopeUnifyTests {
    static final String T = "empty";

    // ---- line builders ----
    /** Ropeway cable from (1,y1,3) to (x2,y2,3), two real anchor blocks. */
    static RopeLine ropewayLine(GameTestHelper h, int x2, int y1, int y2) {
        ServerLevel lv = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(1, y1, 3)), b = h.absolutePos(new BlockPos(x2, y2, 3));
        lv.setBlock(a, ModBlocks.ANCHOR.get().defaultBlockState(), 3);
        lv.setBlock(b, ModBlocks.ANCHOR.get().defaultBlockState(), 3);
        RopeLine l = RopeLine.between(lv, a, Lines.eye(lv, a).subtract(Vec3.atLowerCornerOf(a)), b, Lines.eye(lv, b).subtract(Vec3.atLowerCornerOf(b)), LineKind.CABLE, LineKind.CABLE.slack);
        lv.addFreshEntity(l);
        return l;
    }

    /** Chains link between two fence knots. */
    static Line chainLine(GameTestHelper h, int x2, int y1, int y2) {
        ServerLevel lv = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(1, y1, 5)), b = h.absolutePos(new BlockPos(x2, y2, 5));
        lv.setBlock(a, Blocks.OAK_FENCE.defaultBlockState(), 3);
        lv.setBlock(b, Blocks.OAK_FENCE.defaultBlockState(), 3);
        ChainKnotEntity ka = ChainKnotEntity.getOrCreate(lv, a, Items.CHAIN, Direction.UP);
        ChainKnotEntity kb = ChainKnotEntity.getOrCreate(lv, b, Items.CHAIN, Direction.UP);
        ka.attachChain(new Chainable.ChainData(kb, Items.CHAIN), kb, true);
        List<Line> near = chainsAt(lv, a);
        if (near.isEmpty()) throw new IllegalStateException("chain link not found");
        return near.get(0);
    }

    /** Chains that end at this post: the tests stand close enough together for one to see its neighbour's. */
    static List<Line> chainsAt(ServerLevel lv, BlockPos post) {
        Vec3 at = Vec3.atCenterOf(post);
        return ChainLines.INSTANCE.near(lv, at, 40).stream().filter(l -> Math.min(l.point(0).distanceTo(at), l.point(l.length()).distanceTo(at)) < 2).toList();
    }

    static Player playerLooking(GameTestHelper h, Line l, ItemStack tool) {
        Player p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 mid = l.point(l.length() * 0.5);
        p.setPos(mid.x, mid.y - 1.62 - 0.4, mid.z - 2.2);
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, mid);
        return p;
    }

    static LineCart cartNear(GameTestHelper h, Player p) {
        return h.getLevel().getEntitiesOfClass(LineCart.class, new AABB(p.blockPosition()).inflate(8)).stream()
            .min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElseThrow(() -> new IllegalStateException("no cart near the player"));
    }

    static void rightClick(Player p) {
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
    }

    // ---- tests ----
    @GameTest(template = T, timeoutTicks = 100)
    public static void pickaxeRidesRopewayLine(GameTestHelper h) {
        RopeLine rl = ropewayLine(h, 20, 8, 4);
        h.runAfterDelay(3, () -> pickaxeRidesRopewayLine2(h, rl));
    }

    static void pickaxeRidesRopewayLine2(GameTestHelper h, RopeLine rl) {
        Line l = RopewayLines.wrap(rl);
        Player p = playerLooking(h, l, new ItemStack(Items.IRON_PICKAXE));
        rightClick(p);
        h.assertTrue(p.getVehicle() instanceof ZipRider, "pickaxe click on a Ropeway line must mount a Ropeway ZipRider, got " + p.getVehicle());
        h.assertTrue(h.getLevel().getEntitiesOfClass(ZipRider.class, new AABB(p.blockPosition()).inflate(30)).size() == 1, "exactly one rider entity");
        h.assertTrue(h.getLevel().getEntitiesOfClass(LineCart.class, new AABB(p.blockPosition()).inflate(8)).isEmpty(), "no second (pulley) entity");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void pickaxeRidesChainsLine(GameTestHelper h) {
        Line l = chainLine(h, 20, 8, 4);
        Player p = playerLooking(h, l, new ItemStack(Items.IRON_PICKAXE));
        rightClick(p);
        h.assertTrue(p.getVehicle() instanceof LineCart c && c.kind == LineCart.Kind.PULLEY, "pickaxe click on a Chains line must mount the pulley, got " + p.getVehicle());
        h.assertTrue(h.getLevel().getEntitiesOfClass(ZipRider.class, new AABB(p.blockPosition()).inflate(30)).isEmpty(), "no Ropeway rider on a Chains line");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void hoeAndTrolleyRules(GameTestHelper h) {
        Line l = chainLine(h, 20, 8, 4);
        Player p = playerLooking(h, l, new ItemStack(Items.STONE_HOE));
        rightClick(p);
        h.assertTrue(p.getVehicle() instanceof LineCart, "a hoe rides too (tag zipline:attachment)");
        Player q = playerLooking(h, l, new ItemStack(Items.STICK));
        rightClick(q);
        h.assertTrue(q.getVehicle() == null, "a stick is not a ride tool");
        Player r = playerLooking(h, l, new ItemStack(ModItems.TROLLEY.get()));
        rightClick(r);
        h.assertTrue(r.getVehicle() instanceof LineCart c && c.fast, "the trolley rides like a pickaxe, in fast mode");
        h.assertTrue(!(p.getVehicle() instanceof LineCart pc && pc.fast), "a pickaxe/hoe ride is not fast");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 200)
    public static void chainsRiderRollsDownhillNotUp(GameTestHelper h) {
        Line l = chainLine(h, 14, 14, 4);
        Player p = playerLooking(h, l, new ItemStack(Items.IRON_PICKAXE));
        rightClick(p);
        LineCart c = (LineCart) p.getVehicle();
        h.assertTrue(c != null, "mounted");
        double s0 = c.s;
        // ride from the HIGH end's side: find which end is high
        boolean highAtStart = l.point(0).y > l.point(l.length()).y;
        h.runAfterDelay(30, () -> {
            double moved = highAtStart ? c.s - s0 : s0 - c.s;
            h.assertTrue(moved > 1.0, "gravity must carry the rider downhill, moved " + moved);
            // now put a rider at the LOW end, holding W: must not climb
            c.s = highAtStart ? l.length() - 0.5 : 0.5;
            c.v = 0;
            double before = c.s;
            p.zza = 1.0f;
            h.runAfterDelay(20, () -> {
                h.assertTrue(Math.abs(c.s - before) < 1.0 || (highAtStart ? c.s > before - 1.0 : c.s < before + 1.0), "W must not pull uphill");
                h.succeed();
            });
        });
    }

    @GameTest(template = T, timeoutTicks = 200)
    public static void handPullIsOffOnRopeway(GameTestHelper h) {
        double v = Ride.step(0.0, 0.0, 1.0, false, 99.0);
        h.assertTrue(Math.abs(v) < 1e-9, "Ride.step must ignore the pull arg (mixin), got " + v);
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void rezippedNativeRideIsOff(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        chainLine(h, 20, 8, 4);
        Vec3 near = h.absoluteVec(new Vec3(10, 6, 5));
        h.assertTrue(Cables.getClosestCable(lv, near, 30) == null, "Rezipped's own cable lookup must be off so only one handler rides");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 500)
    public static void cartOnRopewayLineRollsAndStopsAtEnd(GameTestHelper h) {
        RopeLine rl = ropewayLine(h, 14, 14, 4);
        var once = new java.util.concurrent.atomic.AtomicBoolean();
        h.runAfterDelay(3, () -> { if (once.compareAndSet(false, true)) cartRun(h, RopewayLines.wrap(rl)); }); // the framework can fire a delayed callback twice
    }

    @GameTest(template = T, timeoutTicks = 500)
    public static void cartOnChainsLineRollsAndSettles(GameTestHelper h) {
        Line l = chainLine(h, 14, 14, 4);
        cartRun(h, l);
    }

    /** Place the cart item on the line with the player's click, let it roll, check it came to rest at the low point with a bump. */
    static void cartRun(GameTestHelper h, Line l) {
        Player p = playerLooking(h, l, new ItemStack(RopeUnify.ZIPLINE_CART.get(), 2));
        p.getItemInHand(InteractionHand.MAIN_HAND).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        List<LineCart> carts = h.getLevel().getEntitiesOfClass(LineCart.class, new AABB(p.blockPosition()).inflate(8), c -> c.kind == LineCart.Kind.CART);
        h.assertTrue(carts.size() == 1, l.provider() + ": placing the item on a line makes one cart, got " + carts.size() + " " + carts.stream().map(x -> x.position() + "/" + x.line().provider() + "/" + x.s).toList() + " player=" + p.position());
        h.assertTrue(p.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1, "item consumed");
        LineCart c = carts.get(0);
        h.assertTrue(c.line().provider().equals(l.provider()), "cart sits on a " + l.provider() + " line");
        boolean highAtStart = l.point(0).y > l.point(l.length()).y;
        c.s = highAtStart ? l.length() * 0.15 : l.length() * 0.85;
        c.v = 0;
        double[] maxV = {0};
        for (int t = 1; t <= 220; t++) h.runAfterDelay(t, () -> maxV[0] = Math.max(maxV[0], Math.abs(c.v)));
        h.runAfterDelay(225, () -> {
            double minY = Double.MAX_VALUE;
            for (double x = 0; x <= l.length(); x += 0.25) minY = Math.min(minY, l.point(x).y);
            double y = l.point(c.s).y;
            h.assertTrue(maxV[0] > 0.3, l.provider() + ": gravity must get the cart rolling, top speed " + maxV[0]);
            h.assertTrue(Math.abs(c.v) < 0.05, l.provider() + ": cart must have come to rest, v=" + c.v);
            h.assertTrue(y < minY + 1.0, l.provider() + ": cart must rest at the low point, y=" + y + " min=" + minY);
            h.succeed();
        });
    }

    @GameTest(template = T, timeoutTicks = 200)
    public static void playerSitsInCartAndBrakes(GameTestHelper h) {
        Line l = chainLine(h, 14, 14, 4);
        Player p = playerLooking(h, l, new ItemStack(RopeUnify.ZIPLINE_CART.get()));
        p.getItemInHand(InteractionHand.MAIN_HAND).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        LineCart c = cartNear(h, p);
        h.assertTrue(c.interact(p, InteractionHand.MAIN_HAND).consumesAction(), "right-click sits the player in");
        h.assertTrue(p.getVehicle() == c, "player is the passenger");
        c.s = l.point(0).y > l.point(l.length()).y ? 2.0 : l.length() - 2.0;
        c.s = l.point(0).y > l.point(l.length()).y ? l.length() * 0.1 : l.length() * 0.9;
        c.v = 0;
        h.runAfterDelay(15, () -> {
            double fast = Math.abs(c.v);
            h.assertTrue(fast > 0.1, "cart accelerates, v=" + fast + " s=" + c.s + "/" + l.length() + " tan=" + l.tangent(c.s) + " y0=" + l.point(0).y + " yL=" + l.point(l.length()).y + " pos=" + c.position() + " passengers=" + c.getPassengers().size());
            p.zza = -1.0f; // S = brake
            h.runAfterDelay(25, () -> {
                h.assertTrue(Math.abs(c.v) < fast * 0.5, "S brakes the cart: " + fast + " -> " + Math.abs(c.v));
                h.succeed();
            });
        });
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void chestCartKeepsAndDropsInventory(GameTestHelper h) {
        Line l = chainLine(h, 20, 8, 4);
        Player p = playerLooking(h, l, new ItemStack(RopeUnify.ZIPLINE_CART_CHEST.get()));
        p.getItemInHand(InteractionHand.MAIN_HAND).use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        LineCart c = cartNear(h, p);
        h.assertTrue(c.kind == LineCart.Kind.CHEST && c.inventory.getContainerSize() == 27, "27-slot chest cart");
        c.inventory.setItem(0, new ItemStack(Items.DIAMOND, 7));
        c.inventory.setItem(26, new ItemStack(Items.APPLE, 3));
        // persists through a save/load (chunk unload)
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        c.saveWithoutId(tag);
        LineCart copy = RopeUnify.CHEST_ENTITY.get().create(h.getLevel());
        copy.load(tag);
        h.assertTrue(copy.inventory.getItem(0).is(Items.DIAMOND) && copy.inventory.getItem(0).getCount() == 7 && copy.inventory.getItem(26).is(Items.APPLE), "inventory survives save/load");
        // breaking it drops the contents and the cart item
        c.hurt(p.damageSources().playerAttack(p), 1f);
        h.assertTrue(c.isRemoved(), "attacking picks the cart up");
        List<net.minecraft.world.entity.item.ItemEntity> drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(c.blockPosition()).inflate(4));
        int diamonds = 0; boolean cartItem = false;
        for (var d : drops) { if (d.getItem().is(Items.DIAMOND)) diamonds += d.getItem().getCount(); if (d.getItem().is(RopeUnify.ZIPLINE_CART_CHEST.get())) cartItem = true; }
        h.assertTrue(diamonds == 7 && cartItem, "contents and cart drop, diamonds=" + diamonds + " cart=" + cartItem);
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void ropewayRecipesUseRopesTag(GameTestHelper h) {
        var rm = h.getLevel().getServer().getRecipeManager();
        boolean ladderTag = false, trolley = false, ladderFound = false; int cartRecipes = 0;
        for (RecipeHolder<?> r : rm.getRecipes()) {
            String id = r.id().toString();
            if (id.equals("ropeway:rope_ladder")) {
                ladderFound = true;
                for (var ing : r.value().getIngredients()) {
                    // an ingredient built from tag c:ropes accepts ANY item in it: check by tag membership, not by item
                    var tagKey = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ropes"));
                    for (ItemStack s : ing.getItems()) if (s.is(tagKey)) ladderTag = true;
                }
            }
            if (r.value().getResultItem(h.getLevel().registryAccess()).is(ModItems.TROLLEY.get())) trolley = true;
            if (id.equals("tradewind_ropeway_carts:zipline_cart") || id.equals("tradewind_ropeway_carts:zipline_cart_chest")) cartRecipes++;
        }
        h.assertTrue(ladderFound, "ropeway:rope_ladder recipe exists");
        h.assertTrue(ladderTag, "rope ladder takes the c:ropes tag");
        h.assertTrue(trolley, "a recipe still makes the trolley");
        h.assertTrue(cartRecipes == 2, "both cart recipes (minecart + rope) load, found " + cartRecipes);
        h.succeed();
    }

    /** The recipes as the mods ship them: one rope and one chain go in, nothing else about them changes. */
    @GameTest(template = T)
    public static void oneRopeAndOneChainInEveryRecipe(GameTestHelper h) {
        String[][] all = {   // id, as shipped, as it should be ("" = no longer there)
            {"ropeway:rope", "{'pattern':['S','S','S'],'key':{'S':{'item':'minecraft:string'}},'result':{'count':3,'id':'ropeway:rope'}}", null},
            {"ropeway:rope_ladder", "{'key':{'R':{'item':'ropeway:rope'},'S':{'item':'minecraft:stick'}},'result':{'id':'ropeway:rope_ladder'}}", "{'key':{'R':{'tag':'c:ropes'},'S':{'item':'minecraft:stick'}},'result':{'id':'ropeway:rope_ladder'}}"},
            {"simulated:rope_coupling", "{'key':{'N':{'tag':'c:nuggets/iron'},'S':{'tag':'c:strings'}},'result':{'id':'simulated:rope_coupling'}}", ""},
            {"aeronauticswinds:mixing/tarred_rope", "{'ingredients':[{'item':'minecraft:string'},{'tag':'minecraft:coals'}],'results':[{'id':'aeronauticswinds:tarred_rope','count':3}]}", ""},
            {"rope:rope_bolt", "{'ingredients':[{'item':'minecraft:arrow'},{'item':'rope:rope'}],'result':{'id':'rope:rope_bolt'}}", null},
            {"simulated:plunger_launcher", "{'key':{'R':{'item':'simulated:rope_coupling'}},'result':{'id':'simulated:plunger_launcher'}}", "{'key':{'R':{'tag':'c:ropes'}},'result':{'id':'simulated:plunger_launcher'}}"},
            {"pirates_n_ships:rope_coil", "{'key':{'R':{'item':'pirates_n_ships:rope'}},'result':{'id':'pirates_n_ships:rope_coil'}}", "{'key':{'R':{'tag':'c:ropes'}},'result':{'id':'pirates_n_ships:rope_coil'}}"},
            {"aeronauticswinds:canvas_sail", "{'ingredients':[{'item':'minecraft:string'},{'tag':'minecraft:wool'}],'result':{'id':'aeronauticswinds:canvas_sail'}}", null},
            {"minecraft:bow", "{'key':{'#':{'item':'minecraft:stick'},'X':{'item':'minecraft:string'}},'result':{'id':'minecraft:bow'}}", null},
            {"minecraft:stonecut", "{'ingredient':{'item':'minecraft:string'},'result':'minecraft:europe'}", null},
            {"magistuarmory:iron_chainmorgenstern", "{'key':{'c':{'tag':'magistuarmory:chains/steel'}},'result':{'id':'magistuarmory:iron_chainmorgenstern'}}", "{'key':{'c':{'item':'minecraft:chain'}},'result':{'id':'magistuarmory:iron_chainmorgenstern'}}"},
            {"magistuarmory:steel_chain", "{'key':{'r':{'tag':'magistuarmory:rings/steel'}},'result':{'id':'magistuarmory:steel_chain'}}", ""},
        };
        java.util.Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> map = new java.util.HashMap<>();
        for (String[] r : all) map.put(net.minecraft.resources.ResourceLocation.parse(r[0]), com.google.gson.JsonParser.parseString(r[1].replace('\'', '"')));
        io.github.connerkward.ropeunify.RecipeRewrite.apply(map);
        for (String[] r : all) {
            var got = map.get(net.minecraft.resources.ResourceLocation.parse(r[0]));
            String want = r[2] == null ? r[1] : r[2];
            h.assertTrue(want.isEmpty() ? got == null : com.google.gson.JsonParser.parseString(want.replace('\'', '"')).equals(got), r[0] + " became " + got);
        }
        h.succeed();
    }
}
