package me.daddychurchill.CityWorld;

import me.daddychurchill.CityWorld.api.MapMarkers;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;

/**
 * Server-side registrations on the NeoForge game event bus. Registered from {@link CityWorldMod}.
 */
public final class CityWorldServerEvents {

    private CityWorldServerEvents() {}

    /**
     * Declare CityWorld's permission nodes. Must happen here rather than at command registration:
     * NeoForge gathers nodes once, before a permissions handler is chosen.
     */
    @SubscribeEvent
    public static void onGatherPermissionNodes(PermissionGatherEvent.Nodes event) {
        CityWorldPermissions.onGatherNodes(event);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CityWorldCommands.register(event.getDispatcher());
    }

    /** {@code -Dcityworld.maptest=true}: send one synthetic landmark to the map at startup. */
    private static final String MAPTEST_PROPERTY = "cityworld.maptest";

    /**
     * Reports whether a map mod has hooked {@link MapMarkers}, and — under {@code -Dcityworld.maptest}
     * — drops a test landmark at the world origin.
     *
     * <p>Both exist because map integration is otherwise only observable by exploring until a rare
     * landmark generates, which is exactly the "looks like working software while doing nothing"
     * shape that has cost this project playtest rounds before. This makes "is the hook wired up?" a
     * question a headless server answers in one run.
     */
    /** Tags were (re)bound — a server start, a datapack reload, or a client sync — so every resolved
     *  palette pool may have changed. Forget them all; they rebuild on first use. */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        me.daddychurchill.CityWorld.Support.MaterialTags.invalidate();
    }

    /** Bind any reserved sites (CityWorldAPI.reserveSite) and the zoo catalog to a level as it loads, before it
     *  plans a chunk. */
    /**
     * Schematics shipped as datapack files (a mod's jar, a world's datapack) are read off the server before it makes
     * its levels: a new world picks its spawn, and so may plan, before the first level-load event.
     */
    @SubscribeEvent
    public static void onServerAboutToStartSchematics(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
        me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.bindDatapack(event.getServer().getResourceManager());
        me.daddychurchill.CityWorld.worldgen.WorldLanguages.bind(event.getServer().registryAccess());
    }

    @SubscribeEvent
    public static void onLevelLoad(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            me.daddychurchill.CityWorld.worldgen.ReservedSites.bind(level);
            me.daddychurchill.CityWorld.integration.TrackKits.bind(level);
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
    }

    /** A player's map-plan choices last for their session only (their map mod sends them again on joining). */
    /** A parked train's carriages couple once loaded (Support/TrainCouplings). */
    @SubscribeEvent
    public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide())
            me.daddychurchill.CityWorld.Support.TrainCouplings.joined(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        me.daddychurchill.CityWorld.Support.TrainCouplings.tick(event.getServer());
        me.daddychurchill.CityWorld.Support.RailSmoothing.tick(event.getServer());
        me.daddychurchill.CityWorld.Support.Substations.tick(event.getServer());
        me.daddychurchill.CityWorld.integration.TrackKits.tick(event.getServer());
        me.daddychurchill.CityWorld.Support.SignTools.tick(event.getServer());
    }

    /** A chunk come in at full: its subway bends, and its neighbours', are smoothed (Support/RailSmoothing).
     *  Any chunk: a station's batteries are fed while it is loaded (Support/Substations). */
    @SubscribeEvent
    public static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level))
            return;
        if (event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk) {
            me.daddychurchill.CityWorld.Support.RailSmoothing.loaded(level, event.getChunk().getPos().x,
                    event.getChunk().getPos().z, event.isNewChunk());
            me.daddychurchill.CityWorld.integration.TrackKits.loaded(level, event.getChunk().getPos().x,
                    event.getChunk().getPos().z);
        }
        me.daddychurchill.CityWorld.Support.Substations.loaded(level, event.getChunk());
    }

    @SubscribeEvent
    public static void onChunkUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
            me.daddychurchill.CityWorld.Support.Substations.unloaded(level, event.getChunk());
    }

    @SubscribeEvent
    public static void onLoggedOut(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        MapMarkers.forgetCityPlan(event.getEntity().getUUID());
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            me.daddychurchill.CityWorld.Support.SignTools.left(player);
    }

    // ---- the big signs in a player's hands (8.2, Support/SignTools): last of all listeners, and not where another
    // mod has said no; the server's own side only, in the server's own levels

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onSignHit(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() == net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START
                && event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && me.daddychurchill.CityWorld.Support.SignTools.hit(player, event.getPos(), event.getFace()))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onSignUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player))
            return;
        if (me.daddychurchill.CityWorld.Support.SignTools.use(player, event.getHand(), event.getPos(),
                event.getHitVec().getDirection(), event.getHitVec().getLocation())) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS); // (the arm swings)
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onSignWallGone(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
            me.daddychurchill.CityWorld.Support.SignTools.gone(level, event.getPos(), event.getState());
    }

    /** (a piston tells the blocks beside it in a way that the event above does not see) */
    @SubscribeEvent
    public static void onSignWallPushed(net.neoforged.neoforge.event.level.PistonEvent.Post event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
            me.daddychurchill.CityWorld.Support.SignTools.moved(level, event.getPos(),
                    event.getPistonMoveType().isExtend ? event.getDirection() : event.getDirection().getOpposite());
    }

    @SubscribeEvent
    public static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        me.daddychurchill.CityWorld.Support.SignTools.stop();
    }

    /** Whether no other mod minds a player hitting this entity, as a claim's or a region's guard would. */
    public static boolean mayHit(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity) {
        return !net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(player, entity)).isCanceled();
    }

    /** The same for using a hand on it. */
    public static boolean mayUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity,
            net.minecraft.world.InteractionHand hand) {
        return net.neoforged.neoforge.common.CommonHooks.onInteractEntity(player, entity, hand) == null;
    }

    /** The same for a player setting a block in this cell, against the one behind it. */
    public static boolean mayPlace(net.minecraft.world.entity.player.Player player, net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos cell, net.minecraft.core.Direction side) {
        return !net.neoforged.neoforge.event.EventHooks.onBlockPlace(player,
                net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, cell), side);
    }

    /** Nothing per-player outlives its server: single player opens the next world in the same game. */
    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        MapMarkers.forgetCityPlan(null);
        me.daddychurchill.CityWorld.Support.TrainCouplings.clear();
        me.daddychurchill.CityWorld.Support.RailSmoothing.clear();
        me.daddychurchill.CityWorld.Support.Substations.clear();
        me.daddychurchill.CityWorld.integration.TrackKits.clear();
    }

    /** The record of which track each railway line was begun in is saved with the overworld (integration/TrackKits). */
    @SubscribeEvent
    public static void onLevelSave(net.neoforged.neoforge.event.level.LevelEvent.Save event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
            me.daddychurchill.CityWorld.integration.TrackKits.save(level);
    }

    @SubscribeEvent
    public static void onServerAboutToStart(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
        // Cobblemon's detector set is static, so this installs once per game; a second server in the same game
        // (single player, world after world) finds it installed already
        me.daddychurchill.CityWorld.worldgen.CobblemonBridge.install();
    }

    /**
     * A new world on Terrarium Expanded's Earth under vanilla land: spawn at its preset's point from the start, so
     * the area prepared first is where players arrive (vanilla's own search starts at block 0, 0, which is open sea
     * there, and finds nothing).
     */
    @SubscribeEvent
    public static void onCreateSpawn(net.neoforged.neoforge.event.level.LevelEvent.CreateSpawnPosition event) {
        try {
            if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                    || level.dimension() != net.minecraft.world.level.Level.OVERWORLD || !(level.getChunkSource()
                            .getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
                return;
            net.minecraft.core.BlockPos earth = me.daddychurchill.CityWorld.worldgen.TerrariumBridge
                    .spawnOf(cw.vanillaLandSource());
            if (earth == null)
                return;
            event.getSettings().setSpawn(earth, 0.0F);
            event.setCanceled(true);
            CityWorldMod.LOGGER.info("CityWorld: a new world on Terrarium Expanded's Earth spawns at its own point, {} {} {}",
                    earth.getX(), earth.getY(), earth.getZ());
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not choose the spawn for Terrarium Expanded: {}", e.toString());
        }
    }

    /**
     * Terrarium Expanded's Earth under vanilla land: put the spawn where its own preset would (TerrariumBridge).
     * After Terrarium's own listeners, which move it to block 0, 0 on every start of a world they do not know;
     * only from there, so a spawn someone has set since is left alone.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onServerStartedSpawn(ServerStartedEvent event) {
        try {
            net.minecraft.server.level.ServerLevel level = event.getServer().overworld();
            if (level == null || !(level.getChunkSource()
                    .getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
                return;
            net.minecraft.core.BlockPos earth = me.daddychurchill.CityWorld.worldgen.TerrariumBridge
                    .spawnOf(cw.vanillaLandSource());
            if (earth == null)
                return;
            net.minecraft.core.BlockPos now = level.getSharedSpawnPos();
            if (now.getX() != 0 || now.getZ() != 0)
                return;
            level.setDefaultSpawnPos(earth, level.getSharedSpawnAngle());
            CityWorldMod.LOGGER.info("CityWorld: spawn moved to Terrarium Expanded's own point, {} {} {} (it was at 0, 0)",
                    earth.getX(), earth.getY(), earth.getZ());
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not place the spawn for Terrarium Expanded: {}", e.toString());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!MapMarkers.hasListeners())
            return;
        CityWorldMod.LOGGER.info("CityWorld: map integration active — landmarks will be sent to the map");
        if (!Boolean.getBoolean(MAPTEST_PROPERTY))
            return;
        MinecraftServer server = event.getServer();
        // The origin, not the world spawn: a fixed point needs no level data and reads the same on
        // every Minecraft version this mod builds against.
        MapMarkers.landmark(new MapMarkers.Landmark(server.overworld().dimension(), "schematic",
                "CityWorld map test", 0, 64, 0));
        CityWorldMod.LOGGER.info("CityWorld: -D{} sent a test landmark at 0, 0", MAPTEST_PROPERTY);
        sampleHoverText(server);
    }

    /**
     * Logs the hover captions a sweep of chunks would produce — the exact strings a map mod shows
     * when the mouse crosses them. Cheap way to see where the plan has nothing to say: an entry with
     * no third part is a lot kind whose interior is unnamed, which is how farms were found answering
     * with nothing at all.
     */
    private static void sampleHoverText(MinecraftServer server) {
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (int cx = -96; cx <= 96 && seen.size() < 40; cx += 3)
            for (int cz = -96; cz <= 96 && seen.size() < 40; cz += 3) {
                String summary = me.daddychurchill.CityWorld.network.CityWorldNetwork
                        .describe(server.overworld(), cx, cz);
                if (!summary.isEmpty())
                    seen.add(summary);
            }
        CityWorldMod.LOGGER.info("CityWorld: hover captions near spawn ({} distinct)", seen.size());
        for (String summary : seen)
            CityWorldMod.LOGGER.info("CityWorld:   {}", summary);
    }
}
