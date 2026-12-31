package me.daddychurchill.CityWorld;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import me.daddychurchill.CityWorld.worldgen.CityWorldRegistries;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;

/**
 * CityWorld — main mod entrypoint (common: loaded on both client and dedicated server).
 *
 * <p>A modern NeoForge rewrite of the classic CityWorld Bukkit plugin, which procedurally
 * generates endless cities, roads, buildings, mines, sewers, farms and nature. The generation
 * "brain" (PlatMap / PlatLot / Context / providers) is being ported largely intact; the Bukkit
 * block-writing layer ({@code AbstractBlocks} and friends) is being reimplemented against modern
 * {@code ChunkAccess}/{@code BlockState}, and the whole thing is wrapped in a codec-registered
 * custom {@code ChunkGenerator} exposed as both a dimension and a world preset.
 *
 * <p>See {@code PORTING.md} in the reference (Bukkit) repo for the phased plan. This is Phase 0:
 * an empty, buildable NeoForge scaffold.
 */
@Mod(CityWorldMod.MODID)
public class CityWorldMod {

    /** The mod id — must match {@code mod_id} in gradle.properties and the modId in neoforge.mods.toml. */
    public static final String MODID = "cityworld";

    /** Shared logger. */
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * <b>No-arg, because FML 1.20.1 constructs a mod that way</b> — it does not inject the bus and
     * container the way NeoForge's constructor does, and a two-arg constructor fails at load with
     * {@code NoSuchMethodException: CityWorldMod.<init>()}. The same two values are fetched here
     * instead, so everything below is unchanged.
     */
    public CityWorldMod() {
        IEventBus modEventBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ModContainer modContainer = net.minecraftforge.fml.ModLoadingContext.get().getActiveContainer();
        // Register the custom ChunkGenerator codec (cityworld:city). The dimension and world
        // preset that reference it live in src/main/resources/data/cityworld/...
        CityWorldRegistries.register(modEventBus);
        // Biome -> ground block, so a mod's biome can name a block only that mod has. On this line it
        // is a datapack RELOAD listener on the game bus, not a mod-bus data-map event: Forge has no
        // data maps, so CityWorld reads the same JSON itself. See CityWorldDataMaps.
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps::register);
        // Minecraft Transit Railway's rails for the railways between cities, where that mod is installed (the kit
        // names none of its classes: integration/mtr)
        me.daddychurchill.CityWorld.integration.TrackKits.register(new me.daddychurchill.CityWorld.integration.mtr.MtrTrack());

        // Per-world settings are datapack-driven (the cityworld:world_settings registry, registered
        // above), not a per-instance config — see CityWorldSettingsData / PORTING.md top risk #4.

        // Networking: the two questions a map mod's client UI asks the server (the city-plan toggle,
        // and "what is planned in this chunk?" for map hover text). Optional channel — a client
        // without CityWorld connects fine and never asks.
        me.daddychurchill.CityWorld.network.CityWorldNetwork.register();

        // Server-side registrations on the game event bus (commands: /cityinfo, /cityworld).
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(CityWorldServerEvents.class);

        // Headless cross-version verification. Dormant unless -Dcityworld.selftest=true, so players
        // never pay for it; see scripts/selftest.sh and selftest/CityWorldSelfTest.
        if (me.daddychurchill.CityWorld.selftest.CityWorldSelfTest.enabled())
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(
                    new me.daddychurchill.CityWorld.selftest.CityWorldSelfTest());

        // The tag-pool diagnostics report: -Dcityworld.diagnostics=true (auto-on under the
        // self-test). Every worst bug here was a pool silently resolving empty; this makes them
        // shout at startup instead of costing a playtest round.
        if (me.daddychurchill.CityWorld.Support.ChunkProbe.enabled())
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(
                    new me.daddychurchill.CityWorld.Support.ChunkProbe());

        if (me.daddychurchill.CityWorld.Support.Diagnostics.enabled())
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(
                    new me.daddychurchill.CityWorld.Support.Diagnostics());

        // Client-only: the create-world "Customize" button for the CityWorld world type. Guarded so
        // the dedicated server never loads the @OnlyIn(CLIENT) preset-editor classes.
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT)
            me.daddychurchill.CityWorld.client.CityWorldClient.init(modEventBus, modContainer);

        // Create the drop-in folder (config/cityworld/schematics/) so players can add their own
        // schematics without a rebuild; the library scans it alongside the bundled set.
        me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.ensureExternalFolder();
        me.daddychurchill.CityWorld.Clipboard.SkinStatues.ensureFolder();

        // Drop a copy-and-edit settings example (config/cityworld/settings-example/) on first run:
        // a full default datapack + a plain-text reference explaining every knob (P7).
        me.daddychurchill.CityWorld.worldgen.SettingsExample.ensureExampleFolder();

        // The build stamp, not just the version: this is the line that says which bytes actually ran
        // when somebody reports a bug. See BuildInfo.
        LOGGER.info("CityWorld {} initialising (NeoForge port)", BuildInfo.describe());
    }
}
