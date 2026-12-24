package io.github.connerkward.ropeunify.mixin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.connerkward.ropeunify.RecipeRewrite;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ropeway's recipes live in a built-in pack no datapack can override, and the rule covers every mod: rewrite them as they are read (see {@link RecipeRewrite}). */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void ropeunify$rewrite(Map<ResourceLocation, JsonElement> recipes, ResourceManager rm, ProfilerFiller p, CallbackInfo ci) {
        RecipeRewrite.apply(recipes);
    }
}
