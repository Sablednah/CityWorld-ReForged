package me.daddychurchill.CityWorld.worldgen;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** CityWorld's registrations on Fabric: the generator and biome sources, and its datapack registries. */
public final class CityWorldRegistries {

    private CityWorldRegistries() {
    }

    public static final ResourceKey<Registry<CityWorldSettingsData>> WORLD_SETTINGS =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "world_settings"));

    public static final ResourceKey<CityWorldSettingsData> DEFAULT_SETTINGS =
            ResourceKey.create(WORLD_SETTINGS, ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "default"));

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, path);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("city"), CityWorldChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("terrain"), CityWorldBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("climate"), CityWorldClimateBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("nether"), CityWorldNetherBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("vanilla"), CityWorldVanillaBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("end"), CityWorldEndBiomeSource.CODEC);
        // cityworld:linked_table: the NeoForge lines' loot modifier files, read and rolled by CityWorld on Fabric
        me.daddychurchill.CityWorld.Support.LinkedTableLoot.register();

        DynamicRegistries.register(WORLD_SETTINGS, CityWorldSettingsData.CODEC);
        DynamicRegistries.register(ZooCatalog.ANIMALS, ZooCatalog.Animal.CODEC);
        DynamicRegistries.register(ZooCatalog.HABITATS, ZooCatalog.Habitat.CODEC);
        DynamicRegistries.register(SchematicFitOuts.FIT_OUTS, SchematicFitOuts.FitOut.CODEC);
        DynamicRegistries.register(Vehicles.VEHICLES, Vehicles.Vehicle.CODEC);
        DynamicRegistries.register(Spawns.SPAWNS, Spawns.Spawn.CODEC);
        DynamicRegistries.register(PoleSigns.POLE_SIGNS, PoleSigns.SignSet.CODEC);
        DynamicRegistries.register(BiomeThemes.THEMES, BiomeThemes.Theme.CODEC);
        DynamicRegistries.register(BuildingCatalog.BUILDINGS, BuildingCatalog.Kind.CODEC);
        DynamicRegistries.register(ShopKinds.KINDS, ShopKinds.Kind.CODEC);
        DynamicRegistries.register(Wraps.WRAPS, Wraps.Wrap.CODEC);
        DynamicRegistries.register(RoomFiles.ROOMS, RoomFiles.Room.CODEC);
        DynamicRegistries.register(Airborne.CRAFT, Airborne.Craft.CODEC);
        DynamicRegistries.register(LookSwaps.SWAPS, LookSwaps.File.CODEC);
        DynamicRegistries.register(ZoneKinds.ZONES, ZoneKinds.Kind.CODEC);
        // kinds of road (RoadKinds): what a road is made of by district, tier, look and zone
        DynamicRegistries.register(RoadKinds.ROADS, RoadKinds.Kind.CODEC);
        // kinds of railway station (StationKinds): platform, canopy, building, forecourt, by city size and biome
        DynamicRegistries.register(StationKinds.STATIONS, StationKinds.Kind.CODEC);
        // how a building's name is lettered on its wall (SignStyles, 8.2)
        DynamicRegistries.register(SignStyles.STYLES, SignStyles.Style.CODEC);
        // what a world is written in (WorldLanguages): the words on its signs and the lists its names come from
        DynamicRegistries.register(WorldLanguages.LANGUAGES, WorldLanguages.Language.CODEC);
    }
}
