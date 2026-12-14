package me.daddychurchill.CityWorld.mixin;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.fabricmc.fabric.impl.tag.TagRemovalInternals;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;

/**
 * FABRIC: a tag file's {@code "remove"} list, as NeoForge reads it. PALETTES.md promises a pack maker can take
 * blocks OUT of a CityWorld pool as well as add them, and the furniture generator writes removal lists for blocks a
 * mod puts in a tag they do not fit. Fabric API reads its own {@code "fabric:remove"}, and applies it in pack order
 * as each tag is built (so a tag that includes this one sees it without them), but it works out which tag a file is
 * from its path by guessing at the registry's folder, and it guesses that a second slash means a two-level registry
 * ({@code worldgen/biome}): {@code tags/block/build/planks.json} goes to {@code planks}, not {@code build/planks}
 * (Fabric API 0.116.19, the last for 1.21.1; measured 2026-12-14: a removal from {@code minecraft:planks} took,
 * the same from {@code cityworld:build/planks} did nothing). Every CityWorld pool is in a folder.
 *
 * <p>So the removals are read here with the tag's real id (this loader knows its folder) and handed to Fabric's own
 * machinery, which does the rest exactly as for its own: NeoForge's {@code "remove"} always (Fabric does not read
 * it), and {@code "fabric:remove"} where Fabric put it under the wrong id. A removal of a block that is not there
 * does nothing (Fabric's removal never fails a tag). {@code "replace": true} clears what earlier packs added, as on
 * NeoForge; Fabric's ordering keeps a pack's removals after its own additions.
 */
@Mixin(TagLoader.class)
public abstract class TagLoaderMixin {

    @Shadow
    @Final
    private String directory;

    @Inject(method = "load", at = @At("RETURN"))
    private void cityworld$readRemovals(ResourceManager resources,
            CallbackInfoReturnable<Map<Identifier, List<TagLoader.EntryWithSource>>> cir) {
        FileToIdConverter files = FileToIdConverter.json(directory);
        for (var stack : files.listMatchingResourceStacks(resources).entrySet()) {
            Identifier file = stack.getKey();
            Identifier tag = files.fileToId(file);
            // 26.1: Fabric API hands its tag codec the real id (TagRemovalInternals.TAG_ID_SCOPED_VALUE), so its own
            // "fabric:remove" lands on the right tag here; only NeoForge's "remove" needs reading (1.21.1/1.21.11
            // misfiled a foldered tag's "fabric:remove" and needed both)
            boolean fabricMisplaced = false;
            List<TagLoader.EntryWithSource> removals = new ArrayList<>();
            List<String> sources = new ArrayList<>();
            for (Resource resource : stack.getValue()) {
                String source = resource.sourcePackId();
                sources.add(source);
                try (Reader reader = resource.openAsReader()) {
                    JsonElement json = JsonParser.parseReader(reader);
                    if (!(json instanceof JsonObject object))
                        continue;
                    read(object, "remove", tag, source, removals);
                    if (fabricMisplaced)
                        read(object, "fabric:remove", tag, source, removals);
                } catch (Exception e) {
                    // vanilla's own load has reported an unreadable file
                }
            }
            if (removals.isEmpty())
                continue;
            for (String source : sources)
                TagRemovalInternals.addTagSource(tag, source);
            for (TagLoader.EntryWithSource removal : removals)
                TagRemovalInternals.addRemoveEntry(tag, removal);
        }
    }

    private static void read(JsonObject object, String key, Identifier tag, String source,
            List<TagLoader.EntryWithSource> into) {
        if (!object.has(key) || !object.get(key).isJsonArray())
            return;
        for (JsonElement each : object.getAsJsonArray(key))
            TagEntry.CODEC.parse(JsonOps.INSTANCE, each)
                    .resultOrPartial(error -> CityWorldMod.LOGGER.warn(
                            "CityWorld: a tag removal in {} ({}) is not a tag entry: {}", tag, source, error))
                    .ifPresent(entry -> into.add(new TagLoader.EntryWithSource(entry, source)));
    }
}
