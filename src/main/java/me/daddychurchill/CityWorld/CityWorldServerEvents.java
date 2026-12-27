package me.daddychurchill.CityWorld;

import me.daddychurchill.CityWorld.api.MapMarkers;
import me.daddychurchill.CityWorld.platform.DataMap;
import me.daddychurchill.CityWorld.platform.Platform;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** The NeoForge lines' server events, on Fabric API's (SPIKE). */
public final class CityWorldServerEvents {

    private CityWorldServerEvents() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.fromNamespaceAndPath(CityWorldMod.MODID, "data_maps");
            }

            @Override
            public void onResourceManagerReload(ResourceManager resources) {
                DataMap.reloadAll(resources);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> CityWorldCommands.register(dispatcher));
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> me.daddychurchill.CityWorld.Support.MaterialTags.invalidate());

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            Platform.server(server);
            me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.bindDatapack(server.getResourceManager());
            me.daddychurchill.CityWorld.worldgen.WorldLanguages.bind(server.registryAccess());
            me.daddychurchill.CityWorld.worldgen.CobblemonBridge.install();
        });
        ServerLevelEvents.LOAD.register((server, level) -> onLevelLoad(level));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> me.daddychurchill.CityWorld.Support.TrainCouplings.joined(entity));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            me.daddychurchill.CityWorld.Support.TrainCouplings.tick(server);
            me.daddychurchill.CityWorld.Support.RailSmoothing.tick(server);
            me.daddychurchill.CityWorld.Support.Substations.tick(server);
        });
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, isNew) -> {
            // 26.1's Fabric API says whether the chunk is new, as NeoForge's ChunkEvent.Load does
            me.daddychurchill.CityWorld.Support.RailSmoothing.loaded(level, chunk.getPos().x(), chunk.getPos().z(), isNew);
            me.daddychurchill.CityWorld.Support.Substations.loaded(level, chunk);
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> me.daddychurchill.CityWorld.Support.Substations.unloaded(level, chunk));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> MapMarkers.forgetCityPlan(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STARTED.register(CityWorldServerEvents::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MapMarkers.forgetCityPlan(null);
            me.daddychurchill.CityWorld.Support.TrainCouplings.clear();
            me.daddychurchill.CityWorld.Support.RailSmoothing.clear();
            me.daddychurchill.CityWorld.Support.Substations.clear();
            Platform.server(null);
        });
    }

    private static void onLevelLoad(ServerLevel level) {
        me.daddychurchill.CityWorld.worldgen.ReservedSites.bind(level);
        me.daddychurchill.CityWorld.worldgen.ZooCatalog.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.Vehicles.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.Spawns.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.PoleSigns.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.BiomeThemes.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.LookSwaps.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.BuildingCatalog.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.ShopKinds.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.Wraps.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.ZoneKinds.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.RoadKinds.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.StationKinds.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.Airborne.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.RoomFiles.bind(level.registryAccess());
    }

    private static void onServerStarted(MinecraftServer server) {
        // The Terrarium spawn (NeoForge: CreateSpawnPosition, then this as the fallback) would go here; Terrarium
        // Expanded is not on Fabric, so the spike leaves it out.
        if (me.daddychurchill.CityWorld.Support.ChunkProbe.enabled())
            new me.daddychurchill.CityWorld.Support.ChunkProbe().onStarted(server);
        if (me.daddychurchill.CityWorld.Support.Diagnostics.enabled())
            new me.daddychurchill.CityWorld.Support.Diagnostics().onStarted(server);
        if (MapMarkers.hasListeners())
            CityWorldMod.LOGGER.info("CityWorld: map integration active — landmarks will be sent to the map");
    }
}
