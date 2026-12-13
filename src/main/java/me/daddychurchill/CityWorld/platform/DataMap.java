package me.daddychurchill.CityWorld.platform;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * A data map on Fabric: NeoForge's data map files, read by CityWorld itself (Fabric has no data maps). Same files,
 * same place: {@code data/<namespace>/data_maps/<registry>/<name>.json}, {@code replace} and {@code values}, an entry
 * either a value or {@code {"value": ..., "neoforge:conditions": [...]}}. Every pack's file is applied in pack order,
 * and {@code "replace": true} drops what the packs before it said. Only what CityWorld's own files use is read: ids
 * (not {@code #tags}), and the conditions {@code mod_loaded}, {@code not}, {@code and}, {@code or}, {@code true},
 * {@code false}.
 */
public final class DataMap<R, V> {

    private static final List<DataMap<?, ?>> ALL = new CopyOnWriteArrayList<>();

    private final ResourceLocation id;
    private final ResourceKey<? extends Registry<R>> registry;
    private final Codec<V> codec;
    private volatile Map<ResourceLocation, V> values = Map.of();

    private DataMap(ResourceLocation id, ResourceKey<? extends Registry<R>> registry, Codec<V> codec) {
        this.id = id;
        this.registry = registry;
        this.codec = codec;
    }

    public static <R, V> Builder<R, V> builder(ResourceLocation id, ResourceKey<? extends Registry<R>> registry,
            Codec<V> codec) {
        return new Builder<>(id, registry, codec);
    }

    public static final class Builder<R, V> {
        private final ResourceLocation id;
        private final ResourceKey<? extends Registry<R>> registry;
        private final Codec<V> codec;

        private Builder(ResourceLocation id, ResourceKey<? extends Registry<R>> registry, Codec<V> codec) {
            this.id = id;
            this.registry = registry;
            this.codec = codec;
        }

        public DataMap<R, V> build() {
            DataMap<R, V> map = new DataMap<>(id, registry, codec);
            ALL.add(map);
            return map;
        }
    }

    /** This holder's value, or {@code null} when no pack gives it one. */
    public @Nullable V get(@Nullable Holder<R> holder) {
        if (holder == null)
            return null;
        return holder.unwrapKey().map(key -> values.get(key.location())).orElse(null);
    }

    public int size() {
        return values.size();
    }

    /** The file this map is read from, as NeoForge names it: a vanilla registry's path, else namespace/path. */
    private ResourceLocation file() {
        ResourceLocation reg = registry.location();
        String regPath = reg.getNamespace().equals("minecraft") ? reg.getPath() : reg.getNamespace() + "/" + reg.getPath();
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "data_maps/" + regPath + "/" + id.getPath() + ".json");
    }

    /** Every map, from the server's data packs: on every (re)load. */
    public static void reloadAll(ResourceManager resources) {
        for (DataMap<?, ?> map : ALL)
            map.reload(resources);
    }

    private void reload(ResourceManager resources) {
        Map<ResourceLocation, V> read = new HashMap<>();
        for (Resource resource : resources.getResourceStack(file())) {
            try (Reader reader = resource.openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("replace") && root.get("replace").getAsBoolean())
                    read.clear();
                if (!root.has("values"))
                    continue;
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("values").entrySet()) {
                    if (entry.getKey().startsWith("#"))
                        continue;
                    JsonElement value = entry.getValue();
                    if (value.isJsonObject() && value.getAsJsonObject().has("value")) {
                        JsonObject wrapped = value.getAsJsonObject();
                        if (wrapped.has("neoforge:conditions") && !allHold(wrapped.get("neoforge:conditions")))
                            continue;
                        value = wrapped.get("value");
                    }
                    ResourceLocation key = ResourceLocation.parse(entry.getKey());
                    codec.parse(JsonOps.INSTANCE, value)
                            .ifSuccess(v -> read.put(key, v))
                            .ifError(e -> CityWorldMod.LOGGER.warn("CityWorld: data map {} entry {} in {}: {}", id, key,
                                    resource.sourcePackId(), e.message()));
                }
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("CityWorld: data map {} in {} could not be read: {}", id,
                        resource.sourcePackId(), e.toString());
            }
        }
        values = Map.copyOf(read);
        CityWorldMod.LOGGER.info("CityWorld: data map {}: {} entries", id, values.size());
    }

    private static boolean allHold(JsonElement conditions) {
        if (conditions.isJsonArray()) {
            for (JsonElement c : conditions.getAsJsonArray())
                if (!holds(c.getAsJsonObject()))
                    return false;
            return true;
        }
        return holds(conditions.getAsJsonObject());
    }

    private static boolean holds(JsonObject condition) {
        String type = condition.get("type").getAsString();
        switch (type) {
        case "neoforge:mod_loaded":
            return Platform.isModLoaded(condition.get("modid").getAsString());
        case "neoforge:not":
            return !holds(condition.getAsJsonObject("value"));
        case "neoforge:and":
            return allHold(condition.get("values"));
        case "neoforge:or":
            for (JsonElement c : condition.getAsJsonArray("values"))
                if (holds(c.getAsJsonObject()))
                    return true;
            return false;
        case "neoforge:true":
            return true;
        default:
            return false;
        }
    }
}
