package io.github.connerkward.ropeunify;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Patches Ropeway's recipes as they load: every ingredient ropeway:rope becomes the tag c:ropes (one rope item is the currency
 * everywhere). The trolley recipe stays: the trolley is a ride tool like a pickaxe, only faster (see RideInteraction).
 */
public final class RecipeRewrite {
    private RecipeRewrite() {}

    public static int apply(Map<ResourceLocation, JsonElement> recipes) {
        int changed = 0;
        try {
            Iterator<Map.Entry<ResourceLocation, JsonElement>> it = recipes.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<ResourceLocation, JsonElement> e = it.next();
                if (!e.getKey().getNamespace().equals("ropeway")) continue;
                if (rewrite(e.getValue())) changed++;
            }
        } catch (UnsupportedOperationException ignored) { /* immutable map: leave the recipes as they are */ }
        return changed;
    }

    private static boolean resultIs(JsonElement e, String id) {
        if (!e.isJsonObject()) return false;
        JsonElement r = e.getAsJsonObject().get("result");
        if (r == null || !r.isJsonObject()) return false;
        JsonElement i = r.getAsJsonObject().get("id");
        return i != null && i.isJsonPrimitive() && i.getAsString().equals(id);
    }

    /** Replaces {"item":"ropeway:rope"} ingredient objects anywhere in the recipe (the result uses "id", so it is not touched). */
    static boolean rewrite(JsonElement e) {
        boolean ch = false;
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            for (Map.Entry<String, JsonElement> en : o.entrySet()) {
                if (isRope(en.getValue())) { en.setValue(ropes()); ch = true; }
                else ch |= rewrite(en.getValue());
            }
        } else if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            for (int i = 0; i < a.size(); i++) {
                if (isRope(a.get(i))) { a.set(i, ropes()); ch = true; }
                else ch |= rewrite(a.get(i));
            }
        }
        return ch;
    }

    private static boolean isRope(JsonElement e) {
        if (!e.isJsonObject()) return false;
        JsonObject o = e.getAsJsonObject();
        return o.size() == 1 && o.has("item") && o.get("item").isJsonPrimitive() && o.get("item").getAsString().equals("ropeway:rope");
    }

    private static JsonObject ropes() { JsonObject o = new JsonObject(); o.addProperty("tag", "c:ropes"); return o; }
}
