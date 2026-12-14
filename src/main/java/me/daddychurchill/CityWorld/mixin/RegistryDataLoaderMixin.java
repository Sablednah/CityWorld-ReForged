package me.daddychurchill.CityWorld.mixin;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import me.daddychurchill.CityWorld.CityWorldMod;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * FABRIC 1.20.1: {@code fabric:load_conditions} on a worldgen registry file (a datapack registry: features, biomes,
 * structures, CityWorld's own registries). Fabric API 0.92 honours conditions on loot tables, recipes, tags and other
 * JSON data but not on these; from 1.20.5 it does. CityWorld ships one such file, its override of Biomes O' Plenty's
 * {@code large_rose_quartz} placed feature: without BoP its feature reference is unbound, and an unbound reference
 * fails the whole registry load, so the server does not start (measured 2026-12-14, the self-test with no BoP:
 * "Unbound values in registry ... [biomesoplenty:large_rose_quartz]").
 *
 * <p>A file whose conditions fail is left out of the listing, as Fabric API's later versions do; a file with no
 * conditions, or one that cannot be read here, is kept (vanilla's own load reports what is wrong with it).</p>
 */
@Mixin(RegistryDataLoader.class)
public abstract class RegistryDataLoaderMixin {

    @ModifyExpressionValue(method = "loadRegistryContents", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/resources/FileToIdConverter;listMatchingResources(Lnet/minecraft/server/packs/resources/ResourceManager;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> cityworld$loadConditions(Map<ResourceLocation, Resource> files) {
        Map<ResourceLocation, Resource> kept = null;
        for (var file : files.entrySet()) {
            if (passes(file.getKey(), file.getValue()))
                continue;
            if (kept == null)
                kept = new LinkedHashMap<>(files);
            kept.remove(file.getKey());
        }
        return kept == null ? files : kept;
    }

    private static boolean passes(ResourceLocation id, Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            if (!(json instanceof JsonObject object) || !object.has(ResourceConditions.CONDITIONS_KEY))
                return true;
            boolean pass = ResourceConditions.objectMatchesConditions(object);
            if (!pass)
                CityWorldMod.LOGGER.debug("CityWorld: {} left out: its load conditions fail", id);
            return pass;
        } catch (Exception e) {
            return true;
        }
    }
}
