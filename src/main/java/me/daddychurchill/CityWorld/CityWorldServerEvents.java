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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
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
        ServerWorldEvents.LOAD.register((server, level) -> onLevelLoad(level));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> me.daddychurchill.CityWorld.Support.TrainCouplings.joined(entity));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            me.daddychurchill.CityWorld.Support.TrainCouplings.tick(server);
            me.daddychurchill.CityWorld.Support.RailSmoothing.tick(server);
            me.daddychurchill.CityWorld.Support.Substations.tick(server);
            me.daddychurchill.CityWorld.Support.SignTools.tick(server);
        });
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            // SPIKE: Fabric's chunk-load event does not say whether the chunk is new; RailSmoothing is told not.
            me.daddychurchill.CityWorld.Support.RailSmoothing.loaded(level, chunk.getPos().x, chunk.getPos().z, false);
            me.daddychurchill.CityWorld.Support.Substations.loaded(level, chunk);
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> me.daddychurchill.CityWorld.Support.Substations.unloaded(level, chunk));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MapMarkers.forgetCityPlan(handler.player.getUUID());
            me.daddychurchill.CityWorld.Support.SignTools.left(handler.player);
        });
        signEvents();
        ServerLifecycleEvents.SERVER_STARTED.register(CityWorldServerEvents::onServerStarted);
        // after every other mod's listener: Terrarium Expanded's own moves the spawn to block 0, 0
        ServerLifecycleEvents.SERVER_STARTED.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, AFTER_OTHERS);
        ServerLifecycleEvents.SERVER_STARTED.register(AFTER_OTHERS, CityWorldServerEvents::onServerStartedSpawn);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MapMarkers.forgetCityPlan(null);
            me.daddychurchill.CityWorld.Support.TrainCouplings.clear();
            me.daddychurchill.CityWorld.Support.RailSmoothing.clear();
            me.daddychurchill.CityWorld.Support.Substations.clear();
            Platform.server(null);
        });
    }

    // ---- signs put up by hand (Support/SignTools): hitting one, using one, and what it hangs on being gone. After every
    // other mod's listener, so that a guard of a claim has said its no; the server's own side only. A block gone from
    // behind a sign and a piston's push have no event on Fabric: mixin/ServerLevelMixin and PistonBaseBlockMixin ----

    private static void signEvents() {
        var after = net.minecraft.resources.Identifier.fromNamespaceAndPath("cityworld", "signs");
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, after);
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register(after, (player, level, hand, pos, side) ->
                player instanceof net.minecraft.server.level.ServerPlayer who && me.daddychurchill.CityWorld.Support.SignTools.hit(who, pos, side)
                        ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, after);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register(after, (player, level, hand, hit) ->
                player instanceof net.minecraft.server.level.ServerPlayer who
                        && me.daddychurchill.CityWorld.Support.SignTools.use(who, hand, hit.getBlockPos(), hit.getDirection(), hit.getLocation())
                        ? net.minecraft.world.InteractionResult.SUCCESS_SERVER : net.minecraft.world.InteractionResult.PASS);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> me.daddychurchill.CityWorld.Support.SignTools.stop());
    }

    /** Whether no other mod minds a player hitting this entity, as a claim's or a region's guard would. */
    public static boolean mayHit(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity) {
        return net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(player, player.level(),
                net.minecraft.world.InteractionHand.MAIN_HAND, entity, null) == net.minecraft.world.InteractionResult.PASS;
    }

    /** The same for using a hand on it. */
    public static boolean mayUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity,
            net.minecraft.world.InteractionHand hand) {
        return net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(player, player.level(), hand,
                entity, null) == net.minecraft.world.InteractionResult.PASS;
    }

    /** The same for a player setting a block in this cell: Fabric has no event for that, and its guards say no at the use. */
    public static boolean mayPlace(net.minecraft.world.entity.player.Player player, net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos cell, net.minecraft.core.Direction side) {
        return true;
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
        me.daddychurchill.CityWorld.worldgen.SignStyles.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.Airborne.bind(level.registryAccess());
        me.daddychurchill.CityWorld.worldgen.RoomFiles.bind(level.registryAccess());
    }

    /** A phase of the server-started event after the default one, where the other mods' listeners are. */
    private static final net.minecraft.resources.Identifier AFTER_OTHERS = net.minecraft.resources.Identifier.fromNamespaceAndPath(CityWorldMod.MODID, "after_others");

    /**
     * Terrarium Expanded's Earth under vanilla land: put the spawn where its own preset would (TerrariumBridge).
     * After Terrarium's own listener, which moves it to block 0, 0 (open sea, in the Gulf of Guinea) on every start
     * of a world it does not know; only from there, so a spawn someone has set since is left alone. NeoForge also
     * chooses the point before the spawn area is prepared (its CreateSpawnPosition event); Fabric has no such event,
     * so a new world prepares its first area at 0, 0 and the spawn moves when the server has started.
     */
    private static void onServerStartedSpawn(MinecraftServer server) {
        try {
            ServerLevel level = server.overworld();
            if (level == null || !(level.getChunkSource()
                    .getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
                return;
            net.minecraft.core.BlockPos earth = me.daddychurchill.CityWorld.worldgen.TerrariumBridge
                    .spawnOf(cw.vanillaLandSource());
            if (earth == null)
                return;
            var now = level.getRespawnData();
            if (now.pos().getX() != 0 || now.pos().getZ() != 0)
                return;
            level.setRespawnData(net.minecraft.world.level.storage.LevelData.RespawnData.of(now.dimension(), earth,
                    now.yaw(), now.pitch()));
            CityWorldMod.LOGGER.info("CityWorld: spawn moved to Terrarium Expanded's own point, {} {} {} (it was at 0, 0)",
                    earth.getX(), earth.getY(), earth.getZ());
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not place the spawn for Terrarium Expanded: {}", e.toString());
        }
    }

    private static void onServerStarted(MinecraftServer server) {
        if (me.daddychurchill.CityWorld.Support.ChunkProbe.enabled())
            new me.daddychurchill.CityWorld.Support.ChunkProbe().onStarted(server);
        if (me.daddychurchill.CityWorld.Support.Diagnostics.enabled())
            new me.daddychurchill.CityWorld.Support.Diagnostics().onStarted(server);
        if (MapMarkers.hasListeners())
            CityWorldMod.LOGGER.info("CityWorld: map integration active — landmarks will be sent to the map");
    }
}
