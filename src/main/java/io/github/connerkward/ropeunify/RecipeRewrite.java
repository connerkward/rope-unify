package io.github.connerkward.ropeunify;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One rope and one chain in every recipe (Conner, MM-D870), patched as the recipes load. The rope is Ropeway's (tag c:ropes), the only one made of string or vine:
 * any other mod's rope, coil, railing or coupling takes it where it took string, one for one, and wherever another mod's rope was asked for this one does. The chain
 * is the game's own. Ropeway's trolley recipe stays: the trolley is a ride tool like a pickaxe, only faster (see RideInteraction).
 */
public final class RecipeRewrite {
    private static final String ROPE = "ropeway:rope";
    private static final Set<String> ROPES = Set.of(ROPE, "pirates_n_ships:rope", "rope:rope", "axiomata:rope", "aeronauticswinds:tarred_rope", "simulated:rope_coupling");
    private static final Set<String> STRING = Set.of("minecraft:string", "#c:strings");
    private static final Set<String> CHAINS = Set.of("magistuarmory:steel_chain", "#magistuarmory:chains/steel");
    /** what nothing asks for any more: the steel chain, and the two ropes that Ropeway's does the work of (see OneRope) */
    private static final Set<ResourceLocation> GONE = Set.of(ResourceLocation.parse("magistuarmory:steel_chain"), ResourceLocation.parse("aeronauticswinds:tarred_rope"),
        ResourceLocation.parse("aeronauticswinds:mixing/tarred_rope"), ResourceLocation.parse("simulated:rope_coupling"));
    /** left alone: arrow and rope is already Ropeway's rope arrow */
    private static final String BOLT = "rope:rope_bolt";

    private RecipeRewrite() {}

    public static int apply(Map<ResourceLocation, JsonElement> recipes) {
        int changed = 0;
        try {
            for (ResourceLocation id : GONE) if (recipes.remove(id) != null) changed++;
            for (JsonElement recipe : recipes.values()) {
                if (!recipe.isJsonObject() || makes(recipe.getAsJsonObject()).contains(BOLT)) continue;
                boolean ch = swap(recipe, ROPES::contains, "tag", "c:ropes");
                if (makesRope(recipe.getAsJsonObject())) ch |= swap(recipe, STRING::contains, "tag", "c:ropes");
                ch |= swap(recipe, CHAINS::contains, "item", "minecraft:chain");
                if (makes(recipe.getAsJsonObject()).contains("block_factorys_bosses:big_chain")) ch |= swap(recipe, "#c:ingots/iron"::equals, "item", "minecraft:chain");
                if (ch) changed++;
            }
        } catch (UnsupportedOperationException ignored) { /* immutable map: leave the recipes as they are */ }
        return changed;
    }

    /** some mod's rope thing (rope, rope_coil, oak_rope_railing, tarred_rope, rope_coupling), other than the rope itself */
    private static boolean makesRope(JsonObject recipe) {
        return makes(recipe).stream().anyMatch(id -> !id.equals(ROPE) && Arrays.asList(id.substring(id.indexOf(':') + 1).split("[_/]")).contains("rope"));
    }

    private static List<String> makes(JsonObject recipe) {
        List<String> out = new java.util.ArrayList<>();
        for (String key : new String[] {"result", "results"}) if (recipe.has(key)) {
            JsonElement r = recipe.get(key);
            for (JsonElement one : r.isJsonArray() ? r.getAsJsonArray() : List.of(r)) {
                JsonElement id = one.isJsonObject() ? one.getAsJsonObject().get("id") : one;
                if (id != null && id.isJsonPrimitive()) out.add(id.getAsString());
            }
        }
        return out;
    }

    /** Replaces the ingredients {"item": id} and {"tag": id} ("#id" to the test) anywhere in the recipe; the result uses "id", so it is not touched. */
    private static boolean swap(JsonElement e, Predicate<String> which, String kind, String with) {
        boolean ch = false;
        if (e.isJsonArray()) { for (JsonElement x : e.getAsJsonArray()) ch |= swap(x, which, kind, with); return ch; }
        if (!e.isJsonObject()) return false;
        JsonObject o = e.getAsJsonObject();
        for (String key : new String[] {"item", "tag"}) {
            if (!(o.get(key) instanceof JsonPrimitive p) || !which.test((key.equals("tag") ? "#" : "") + p.getAsString())) continue;
            if (o.has("id")) continue;
            o.remove(key);
            o.addProperty(kind, with);
            return true;
        }
        for (Map.Entry<String, JsonElement> en : o.entrySet()) if (!en.getKey().equals("result") && !en.getKey().equals("results")) ch |= swap(en.getValue(), which, kind, with);
        return ch;
    }
}
