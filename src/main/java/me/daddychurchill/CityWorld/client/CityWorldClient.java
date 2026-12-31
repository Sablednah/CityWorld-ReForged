package me.daddychurchill.CityWorld.client;

import java.util.Locale;
import java.util.Optional;

import me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.worldgen.CityWorldBiomeSource;
import me.daddychurchill.CityWorld.worldgen.CityWorldClimateBiomeSource;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldRegistries;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterPresetEditorsEvent;

/**
 * Client-only wiring: registers the {@link CityWorldCustomizeScreen} as the preset editor for the
 * {@code cityworld:city} world preset, so the create-world screen shows a <em>Customize</em> button
 * for the CityWorld world type (exactly as Superflat/Single-Biome do). Loaded only on the client —
 * {@link CityWorldMod} calls {@link #init} behind a {@code Dist.CLIENT} guard, so on a dedicated
 * server this class (and the client-only types it touches) is never loaded. No {@code @OnlyIn} is
 * used: that annotation is for vanilla-patched code, and NeoForge warns when a mod applies it; the
 * dist guard is the supported way to keep client code off the server.
 */
public final class CityWorldClient {

    private CityWorldClient() {}

    /** The world preset key whose Customize button opens {@link CityWorldCustomizeScreen}. */
    private static final ResourceKey<WorldPreset> CITY = ResourceKey.create(Registries.WORLD_PRESET,
            Identifier.fromNamespaceAndPath(CityWorldMod.MODID, "city"));

    public static void init(IEventBus modEventBus, net.neoforged.fml.ModContainer container) {
        // Modpack lock: config/cityworld-startup.toml. STARTUP so it is already loaded when the preset
        // editors below are registered (see CityWorldPackConfig).
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.STARTUP, CityWorldPackConfig.SPEC);
        WorldTypeLock.register();
        // Vanilla calls every CityWorld world "experimental" (it has more than the three vanilla dimensions);
        // skip that confirm when CityWorld is the only reason. See ExperimentalWarningSkip.
        ExperimentalWarningSkip.register();
        modEventBus.addListener(CityWorldClient::onRegisterPresetEditors);
        modEventBus.addListener(CityWorldClient::onRegisterDebugEntries);
        modEventBus.addListener(CityWorldClient::onBuildCreativeTab);
        // Hover text over a map mod's fullscreen map. Inert unless a map mod tells it where the
        // mouse is, so this costs nothing when none is installed.
        CityPlanHud.register();
    }

    /** Adds CityWorld's plan/technical readout to the F3 debug screen (see {@link CityWorldDebugEntry}). */
    private static void onRegisterDebugEntries(net.neoforged.neoforge.client.event.RegisterDebugEntriesEvent event) {
        Identifier id = Identifier.fromNamespaceAndPath(CityWorldMod.MODID, "cityinfo");
        event.register(id, new CityWorldDebugEntry());
        // IN_OVERLAY = shown while the F3 overlay is up (how PLAYER_POSITION and friends are set).
        event.includeInProfile(id, net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY);
    }

    /**
     * The blank building sign (8.2) in the creative inventory: in the game's own Functional Blocks tab, after its last
     * sign, and in the search. It is no item of ours but a paper with data on it ({@code SignTools.item}), so that a
     * player without the mod can have one; what a tab holds is the client's business, so that player finds it by the
     * recipe only. Not shown on a server without CityWorld, where it would be nothing but a paper.
     */
    private static void onBuildCreativeTab(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS))
            return;
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null && !connection.hasChannel(me.daddychurchill.CityWorld.network.LotInfoRequestPayload.TYPE))
            return;
        var sign = me.daddychurchill.CityWorld.Support.SignTools.item(null);
        var after = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WARPED_HANGING_SIGN);
        var both = net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        if (event.getParentEntries().contains(after) && event.getSearchEntries().contains(after))
            event.insertAfter(after, sign, both);
        else // (another mod has moved the signs)
            event.accept(sign, both);
    }

    private static void onRegisterPresetEditors(RegisterPresetEditorsEvent event) {
        // A pack's lockCustomize: register NO editor for the locked preset, and vanilla shows no Customize
        // button for a preset without one. The world then carries the preset's world_settings entry by
        // REFERENCE (Customize is what bakes an inline copy), so the datapack entry stays authoritative --
        // which is the point: a pack that replaces cityworld:apocalypse's settings wants them un-editable.
        if (CityWorldPackConfig.lockCustomize()) {
            CityWorldMod.LOGGER.info("CityWorld: lockCustomize is on -- no Customize button for the locked preset {}",
                    CityWorldPackConfig.lockedWorldPreset().map(k -> k.identifier().toString()).orElse("?"));
            if (CityWorldPackConfig.lockedWorldPreset().filter(CITY::equals).isPresent())
                return;
        }
        event.register(CITY, (parent, context) -> new CityWorldCustomizeScreen(
                parent,
                currentStyle(context),
                currentSettings(context),
                me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasRuinedNether(context.selectedDimensions()),
                me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasCityWorldEnd(context.selectedDimensions()),
                false,
                me.daddychurchill.CityWorld.worldgen.StructureChoices.list(context.worldgenLoadContext()),
                styleBases(context),
                result -> parent.getUiState().updateDimensions(configurator(result))).withTerrains(terrains(context))
                        .withLanguages(me.daddychurchill.CityWorld.worldgen.WorldLanguages.names(context.worldgenLoadContext()),
                                gameLanguage(context)));
        // A modpack lock onto another CityWorld preset (apocalypse, say) still gets a Customize button — only
        // cityworld:city has one otherwise — but with the style picker held on the preset's own style, so
        // "settings open, type locked" cannot be undone from inside the editor.
        CityWorldPackConfig.lockedWorldPreset()
                .filter(key -> !CityWorldPackConfig.lockCustomize())
                .filter(key -> key.identifier().getNamespace().equals(CityWorldMod.MODID) && !key.equals(CITY))
                .ifPresent(key -> event.register(key, (parent, context) -> new CityWorldCustomizeScreen(
                        parent,
                        currentStyle(context),
                        currentSettings(context),
                        me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasRuinedNether(context.selectedDimensions()),
                        me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasCityWorldEnd(context.selectedDimensions()),
                        true,
                        me.daddychurchill.CityWorld.worldgen.StructureChoices.list(context.worldgenLoadContext()),
                        styleBases(context),
                        result -> parent.getUiState().updateDimensions(configurator(result))).withTerrains(terrains(context))
                        .withLanguages(me.daddychurchill.CityWorld.worldgen.WorldLanguages.names(context.worldgenLoadContext()),
                                gameLanguage(context))));
        // ...and another mod's world type, where it asks (declaredPresets): its own settings, the style held
        java.util.Optional<ResourceKey<WorldPreset>> locked = CityWorldPackConfig.lockedWorldPreset();
        for (ResourceKey<WorldPreset> key : declaredPresets()) {
            if (locked.filter(key::equals).isPresent())
                continue; // a pack's lock on that very preset is dealt with above, its way
            event.register(key, (parent, context) -> new CityWorldCustomizeScreen(
                    parent,
                    currentStyle(context),
                    currentSettings(context),
                    me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasRuinedNether(context.selectedDimensions()),
                    me.daddychurchill.CityWorld.worldgen.CityWorldRealms.hasCityWorldEnd(context.selectedDimensions()),
                    true,
                    me.daddychurchill.CityWorld.worldgen.StructureChoices.list(context.worldgenLoadContext()),
                    styleBases(context),
                    result -> parent.getUiState().updateDimensions(configurator(result))).withTerrains(terrains(context))
                        .withLanguages(me.daddychurchill.CityWorld.worldgen.WorldLanguages.names(context.worldgenLoadContext()),
                                gameLanguage(context)));
            CityWorldMod.LOGGER.info("CityWorld: Customize is offered for the world type {}", key.identifier());
        }
    }

    /**
     * Another mod's world type gets the Customize button too, where the mod says so (7.4): in its
     * {@code neoforge.mods.toml}, {@code [modproperties.<its mod id>]} with
     * {@code cityworld_customize = "itsmod:its_preset"} (or a list of them). The world type must be one built on
     * CityWorld's generator; the screen opens on the settings it names, with the style held on its own (a change
     * of style would load that style's settings in place of the mod's). Without it a mod's world type had no
     * Customize button at all (owner, 2026-12-01, of the cyberpunk world type: "customise button is locked ...
     * so can't adjust anything"). Read from the mods' declarations because presets are data, not loaded yet
     * when the game asks which world types have an editor.
     */
    private static java.util.List<ResourceKey<WorldPreset>> declaredPresets() {
        java.util.List<ResourceKey<WorldPreset>> out = new java.util.ArrayList<>();
        try {
            for (var mod : net.neoforged.fml.ModList.get().getMods()) {
                Object declared = mod.getModProperties().get("cityworld_customize");
                java.util.List<?> names = declared instanceof java.util.List<?> list ? list
                        : declared == null ? java.util.List.of() : java.util.List.of(declared);
                for (Object name : names) {
                    var id = net.minecraft.resources.Identifier.tryParse(String.valueOf(name).trim());
                    if (id == null) {
                        CityWorldMod.LOGGER.warn("CityWorld: {} names a world type for Customize that is no id: {}",
                                mod.getModId(), name);
                        continue;
                    }
                    ResourceKey<WorldPreset> key = ResourceKey.create(Registries.WORLD_PRESET, id);
                    if (!key.equals(CITY) && !out.contains(key))
                        out.add(key);
                }
            }
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not read the mods' world types for Customize: {}", e.toString());
        }
        return out;
    }

    /** Reads the style off whatever generator is currently selected, so the picker opens on it. */
    private static WorldStyle currentStyle(WorldCreationContext context) {
        if (context.selectedDimensions().overworld() instanceof CityWorldChunkGenerator cw)
            return cw.resolvedStyle();
        return WorldStyle.CLASSIC;
    }

    /**
     * Each style's settings as its CityWorld world preset carries them — {@code cityworld:apocalypse} for
     * Apocalypse, {@code cityworld:default} for Classic and the rest, or whatever a pack replaced them with — so a
     * style change in Customize gives what picking that world type would. Read once, when the screen opens.
     */
    private static java.util.Map<WorldStyle, CityWorldSettingsData> styleBases(WorldCreationContext context) {
        java.util.Map<WorldStyle, CityWorldSettingsData> bases = new java.util.EnumMap<>(WorldStyle.class);
        try {
            context.worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).listElements()
                    .filter(preset -> preset.key().identifier().getNamespace().equals(CityWorldMod.MODID))
                    .sorted(java.util.Comparator.comparing(preset -> preset.key().identifier().toString()))
                    .forEach(preset -> {
                        if (preset.value().createWorldDimensions().overworld() instanceof CityWorldChunkGenerator cw)
                            bases.putIfAbsent(cw.resolvedStyle(), cw.resolvedSettings());
                    });
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not read the world presets for Customize: {}", e.toString());
        }
        return bases;
    }

    /**
     * The world presets the land can follow, for Customize's "Terrain from" row: every installed one with a noise
     * overworld (vanilla's Default, Amplified and Large Biomes, a terrain mod's), vanilla's first. Named as the
     * world-type button names them. Single Biome is left out: it needs a biome picked for it.
     */
    private static java.util.List<CityWorldCustomizeScreen.Terrain> terrains(WorldCreationContext context) {
        java.util.List<CityWorldCustomizeScreen.Terrain> found = new java.util.ArrayList<>();
        try {
            context.worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).listElements()
                    .sorted(java.util.Comparator.comparing(preset -> preset.key().identifier().toString()))
                    .forEach(preset -> {
                        var id = preset.key().identifier();
                        if (id.getPath().startsWith("single_biome"))
                            return;
                        try {
                            var stem = preset.value().createWorldDimensions().dimensions()
                                    .get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD);
                            if (stem == null || !(stem
                                    .generator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise))
                                return;
                            var source = noise.getBiomeSource();
                            String key = id.toLanguageKey("generator");
                            net.minecraft.network.chat.Component name = net.minecraft.locale.Language.getInstance().has(key)
                                    ? net.minecraft.network.chat.Component.translatable(key)
                                    : net.minecraft.network.chat.Component.literal(id.toString());
                            found.add(new CityWorldCustomizeScreen.Terrain(id.toString(), name,
                                    source instanceof net.minecraft.world.level.biome.MultiNoiseBiomeSource,
                                    me.daddychurchill.CityWorld.worldgen.TerrariumBridge.isEarth(source)));
                        } catch (RuntimeException e) {
                            CityWorldMod.LOGGER.warn("CityWorld: could not read world preset {} for Customize: {}", id, e.toString());
                        }
                    });
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not list the world presets for Customize: {}", e.toString());
        }
        // vanilla's own first
        found.sort(java.util.Comparator.comparing(t -> !t.id().equals("minecraft:normal")));
        return found;
    }

    /** The language file a new world takes for this player's game language by itself; null for none (English). */
    private static String gameLanguage(WorldCreationContext context) {
        return me.daddychurchill.CityWorld.worldgen.WorldLanguages.forGameLanguage(context.worldgenLoadContext(),
                net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected());
    }

    /** Reads the settings off the selected generator so the screen opens on the current values. */
    private static CityWorldSettingsData currentSettings(WorldCreationContext context) {
        if (context.selectedDimensions().overworld() instanceof CityWorldChunkGenerator cw)
            return cw.resolvedSettings();
        return CityWorldSettingsData.DEFAULT;
    }

    /** Rewrites the overworld to a CityWorld generator carrying the chosen style + edited settings. */
    private static WorldCreationContext.DimensionsUpdater configurator(CityWorldCustomizeScreen.Result result) {
        return (registries, dimensions) -> me.daddychurchill.CityWorld.worldgen.CityWorldRealms.withEnd(registries,
                me.daddychurchill.CityWorld.worldgen.CityWorldRealms.withNether(registries,
                        dimensions.replaceOverworldGenerator(registries, buildGenerator(registries, result)),
                        result.ruinedNether()),
                result.cityWorldEnd());
    }

    private static ChunkGenerator buildGenerator(RegistryAccess.Frozen registries,
            CityWorldCustomizeScreen.Result result) {
        // A Customize-created world must get the SAME terrain-driven biomes the presets ship, not a
        // flat plains. MODERN uses the full climate source (matches the city preset); the others use
        // the elevation-only source with the standard palette (matches the classic preset).
        var biomeReg = registries.lookupOrThrow(Registries.BIOME);
        boolean modernFamily = result.style() == WorldStyle.MODERN || result.style() == WorldStyle.APOCALYPSE;
        net.minecraft.world.level.biome.BiomeSource biomeSource = modernFamily
                // Both arguments, and the second one matters: it is the registry the TerraBlender
                // bridge harvests from. Passing only the getter left it null, so a world created from
                // this screen had NO modded surface biomes until it was restarted — at which point it
                // reloads through the codec, which does supply it, and they appear. Cave biomes were
                // never affected (they use the getter), which is exactly how the bug presented.
                ? new CityWorldClimateBiomeSource(biomeReg, biomeReg)
                : new CityWorldBiomeSource(
                        biomeReg,
                        biomeReg.getOrThrow(Biomes.DEEP_OCEAN),
                        biomeReg.getOrThrow(Biomes.OCEAN),
                        biomeReg.getOrThrow(Biomes.BEACH),
                        biomeReg.getOrThrow(Biomes.PLAINS),
                        biomeReg.getOrThrow(Biomes.FOREST),
                        biomeReg.getOrThrow(Biomes.TAIGA),
                        biomeReg.getOrThrow(Biomes.SNOWY_SLOPES),
                        biomeReg.getOrThrow(Biomes.DESERT));
        // CLASSIC is the codec's default, so leave "style" absent for it and set it otherwise.
        Optional<String> styleField = result.style() == WorldStyle.CLASSIC
                ? Optional.empty()
                : Optional.of(result.style().name().toLowerCase(Locale.ROOT));
        // Bake the edited settings in as an INLINE (direct) holder — the world carries its own tuned
        // settings, needing no datapack. RegistryFileCodec encodes a direct holder inline into level.dat.
        Optional<Holder<CityWorldSettingsData>> settingsField =
                Optional.of(Holder.direct(result.settings()));
        // A world made here is stamped with this CityWorld's major version, so what its settings ask for since 7.0
        // (deep oceans, highways) is allowed.
        return new CityWorldChunkGenerator(biomeSource, Optional.empty(), styleField, settingsField,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(CityWorldChunkGenerator.MADE_WITH));
    }
}
