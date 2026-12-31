package me.daddychurchill.CityWorld.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DataPackRegistryEvent;
import net.minecraftforge.registries.DeferredRegister;

/**
 * Registration of CityWorld's worldgen types:
 * <ul>
 *   <li>the custom {@link ChunkGenerator} codec, under {@code cityworld:city} — the id referenced by
 *       the dimension and world preset JSON in {@code src/main/resources/data/cityworld/...};
 *   <li>the {@code cityworld:world_settings} <b>datapack registry</b> whose entries are
 *       {@link CityWorldSettingsData} — the per-world settings a generator references by holder
 *       (PORTING.md P7 / top risk #4). Entries load from
 *       {@code data/<namespace>/cityworld/world_settings/<name>.json}; the bundled
 *       {@code cityworld:default} carries the upstream defaults.
 * </ul>
 */
public final class CityWorldRegistries {

    private CityWorldRegistries() {
    }

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, CityWorldMod.MODID);

    /** The terrain-driven biome source ({@code cityworld:terrain}) referenced by the dimension/preset JSON. */
    public static final DeferredRegister<Codec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, CityWorldMod.MODID);

    /** {@code cityworld:linked_table}: a loot modifier that rolls another table, its own modifiers and all
     *  ({@link me.daddychurchill.CityWorld.Support.LinkedTableLoot}); nothing uses it until a datapack does. */
    public static final DeferredRegister<Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, CityWorldMod.MODID);

    /** Root key of the per-world settings datapack registry. */
    public static final ResourceKey<Registry<CityWorldSettingsData>> WORLD_SETTINGS =
            ResourceKey.createRegistryKey(new ResourceLocation(CityWorldMod.MODID, "world_settings"));

    /** The bundled default profile — what {@code cityworld:city} and the presets reference. */
    public static final ResourceKey<CityWorldSettingsData> DEFAULT_SETTINGS =
            ResourceKey.create(WORLD_SETTINGS, new ResourceLocation(CityWorldMod.MODID, "default"));

    static {
        CHUNK_GENERATORS.register("city", () -> CityWorldChunkGenerator.DISPATCH);
        BIOME_SOURCES.register("terrain", () -> CityWorldBiomeSource.DISPATCH);   // CLASSIC — elevation only
        BIOME_SOURCES.register("climate", () -> CityWorldClimateBiomeSource.DISPATCH); // MODERN — elevation × climate
        BIOME_SOURCES.register("nether", () -> CityWorldNetherBiomeSource.DISPATCH); // ruined-city Nether — climate × #nether_pool
        BIOME_SOURCES.register("vanilla", () -> CityWorldVanillaBiomeSource.DISPATCH); // a vanilla-terrain world — another source, asked with the real climate
        BIOME_SOURCES.register("end", () -> CityWorldEndBiomeSource.DISPATCH); // the End — vanilla's biomes (+ TerraBlender's) on vanilla's islands
        LOOT_MODIFIERS.register("linked_table", () -> me.daddychurchill.CityWorld.Support.LinkedTableLoot.CODEC);
    }

    /** Wire the deferred registers and datapack-registry listener onto the mod event bus. */
    public static void register(IEventBus modEventBus) {
        CHUNK_GENERATORS.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);
        modEventBus.addListener(CityWorldRegistries::onNewDataPackRegistry);
    }

    private static void onNewDataPackRegistry(DataPackRegistryEvent.NewRegistry event) {
        // Unsynced (no network codec): the settings only drive server-side worldgen, so a client need
        // not carry them — and the mod itself is required on both sides for the custom generator.
        event.dataPackRegistry(WORLD_SETTINGS, CityWorldSettingsData.CODEC);
        // what lives in the zoos (ZooCatalog) — server-side worldgen data too
        event.dataPackRegistry(ZooCatalog.ANIMALS, ZooCatalog.Animal.CODEC);
        event.dataPackRegistry(ZooCatalog.HABITATS, ZooCatalog.Habitat.CODEC);
        // a pack's block swaps and item frames for a schematic building (SchematicFitOuts)
        event.dataPackRegistry(SchematicFitOuts.FIT_OUTS, SchematicFitOuts.FitOut.CODEC);
        // Immersive Vehicles' vehicles to park (Vehicles)
        event.dataPackRegistry(Vehicles.VEHICLES, Vehicles.Vehicle.CODEC);
        // anything a pack wants placed by lot, district, place or style (Spawns)
        event.dataPackRegistry(Spawns.SPAWNS, Spawns.Spawn.CODEC);
        // road signs on Immersive Vehicles' poles, one file per sign pack (PoleSigns)
        event.dataPackRegistry(PoleSigns.POLE_SIGNS, PoleSigns.SignSet.CODEC);
        // palettes by biome: one file per theme, naming its biomes (BiomeThemes)
        event.dataPackRegistry(BiomeThemes.THEMES, BiomeThemes.Theme.CODEC);
        // kinds of building (BuildingCatalog): the fire and police stations CityWorld ships, and a pack's own
        event.dataPackRegistry(BuildingCatalog.BUILDINGS, BuildingCatalog.Kind.CODEC);
        // kinds of shop (ShopKinds): a trade under another name, counter, stock and keeper
        event.dataPackRegistry(ShopKinds.KINDS, ShopKinds.Kind.CODEC);
        // things CityWorld draws, stood as a pack's block (Wraps): a tree or a sculpture as a hologram
        event.dataPackRegistry(Wraps.WRAPS, Wraps.Wrap.CODEC);
        event.dataPackRegistry(RoomFiles.ROOMS, RoomFiles.Room.CODEC);
        // what flies in place of CityWorld's balloon or saucer (Airborne): a pack's structure template
        event.dataPackRegistry(Airborne.CRAFT, Airborne.Craft.CODEC);
        // block swaps for one look (LookSwaps)
        event.dataPackRegistry(LookSwaps.SWAPS, LookSwaps.File.CODEC);
        // kinds of zone (ZoneKinds): a state and a look for a stretch of the world
        event.dataPackRegistry(ZoneKinds.ZONES, ZoneKinds.Kind.CODEC);
        // what a world is written in (WorldLanguages): the words on its signs and the lists its names come from
        event.dataPackRegistry(WorldLanguages.LANGUAGES, WorldLanguages.Language.CODEC);
        // kinds of road (RoadKinds): what a road is made of by district, tier, look and zone
        event.dataPackRegistry(RoadKinds.ROADS, RoadKinds.Kind.CODEC);
        // kinds of railway station (StationKinds): platform, canopy, building, forecourt, by city size and biome
        event.dataPackRegistry(StationKinds.STATIONS, StationKinds.Kind.CODEC);
        // how a building's name is lettered on its wall (SignStyles, 8.2)
        event.dataPackRegistry(SignStyles.STYLES, SignStyles.Style.CODEC);
    }
}
