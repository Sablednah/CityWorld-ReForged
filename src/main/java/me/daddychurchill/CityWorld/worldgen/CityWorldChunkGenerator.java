package me.daddychurchill.CityWorld.worldgen;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.OreProvider;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryFileCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * The CityWorld {@link ChunkGenerator} — the adapter between modern worldgen and the ported brain.
 *
 * <p><b>The work happens in two passes, and which one does what is the thing to know here:</b>
 * <ul>
 *   <li>{@link #fillFromNoise} shapes <em>terrain</em> through the ported {@link InitialBlocks} seam
 *       (raw {@code ChunkAccess}).
 *   <li>{@link #applyBiomeDecoration} builds the <em>city</em> through {@link RealBlocks} (a live
 *       {@code WorldGenLevel}). That split is upstream's own: its chunk generator only ever made
 *       terrain and a {@code BlockPopulator} drew the city afterwards.
 * </ul>
 *
 * <p>Two other seams worth knowing about:
 * <ul>
 *   <li><b>Vertical layout</b> — terrain scales against a 256 ceiling (upstream's shape) inside a
 *       {@code -64..319} world; see {@link #TERRAIN_CEILING} and {@code CityWorldGenerator.worldMinY}.
 *   <li><b>Biomes</b> — the shaper pushes them per column, modern gen pulls them from a
 *       {@code BiomeSource}; see {@link #IGNORE_BIOMES}.
 * </ul>
 *
 * <p>It also suppresses vanilla structures, carvers and decoration, so CityWorld owns the chunk.
 */
public class CityWorldChunkGenerator extends ChunkGenerator {

    public static final MapCodec<CityWorldChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
                    Codec.BOOL.optionalFieldOf("decayed").forGetter(g -> g.decayed),
                    Codec.STRING.optionalFieldOf("style").forGetter(g -> g.style),
                    RegistryFileCodec.create(CityWorldRegistries.WORLD_SETTINGS, CityWorldSettingsData.CODEC)
                            .optionalFieldOf("settings").forGetter(g -> g.settings),
                    net.minecraft.world.level.Level.RESOURCE_KEY_CODEC.optionalFieldOf("twin_of").forGetter(g -> g.twinOf),
                    Codec.STRING.optionalFieldOf("environment").forGetter(g -> g.environment),
                    Codec.STRING.optionalFieldOf("terrain").forGetter(g -> g.terrain),
                    Codec.INT.optionalFieldOf("made_with").forGetter(g -> g.madeWith),
                    Codec.STRING.optionalFieldOf("language").forGetter(g -> g.language)
            ).apply(instance, CityWorldChunkGenerator::new));

    /**
     * The ceiling terrain scales against, at its 1.14 value so the ported {@code ShapeProvider}
     * reproduces upstream's terrain exactly.
     *
     * <p><b>Not the world's ceiling</b> — the world is {@code -64..319}, taken from the level below.
     * Feeding the shaper 384 would not make the world taller, it would make *mountains* half again
     * as tall (it scales {@code landRange}) and throw away the shape the noise vendoring exists to
     * preserve. P4's modernization is downward: 64 blocks of new underground. See
     * {@code CityWorldGenerator.worldMinY}.
     */
    private static final int TERRAIN_CEILING = 256;

    /** Sea level — 63 in both 1.14 and modern Minecraft, so the surface band already lines up. */
    private static final int UPSTREAM_SEA_LEVEL = 63;

    /**
     * The per-world context, built once and lazily.
     *
     * <p>This generator instance is shared across the chunk pipeline's worker threads, so the
     * context has to be published safely — hence the volatile + double-checked locking rather than
     * a plain field. It cannot simply be built in the constructor because the codec does not carry
     * the world seed; {@link #createState} is the only place vanilla hands it to us.
     */
    private volatile CityWorldGenerator context;

    /** Captured in {@link #createState}; see {@link #context}. */
    private volatile long levelSeed;

    /**
     * Whether {@link #createState} has handed us the seed yet.
     *
     * <p>Tracked separately rather than sniffing for {@code levelSeed == 0} — zero is a perfectly
     * legal world seed.
     */
    private volatile boolean levelSeedKnown;

    /**
     * A per-dimension decay override, straight from the generator's JSON ({@code "decayed": true}).
     *
     * <p>Present {@code true}/{@code false} forces the ruined/pristine styles on for <em>this</em>
     * dimension regardless of the datapack {@link CityWorldSettingsData}; absent means "follow the
     * settings". It's what lets two same-seed dimensions be the same city intact and in ruins — the
     * overworld follows the settings, and the {@code cityworld:city} dimension ships {@code decayed: true}.
     *
     * <p>Deliberately scoped to buildings and roads, not {@code includeDecayedNature}: nature-decay
     * drains the seas and deserts the world, which is a whole-world mood, not "this city is ruined".
     * The twin should read as the same wet, green place with its buildings wrecked.
     */
    private final Optional<Boolean> decayed;

    /**
     * The world style, straight from the generator's JSON ({@code "style": "flooded"}).
     *
     * <p>Absent means {@link CityWorldGenerator.WorldStyle#CLASSIC}. Kept as the raw string (not a
     * parsed {@code WorldStyle}) purely so the codec round-trips exactly what was written; it is
     * resolved to an enum in {@link #context}. This is what a per-style world preset sets, what the
     * single-player Customize screen writes, and — eventually — what a per-world server config will
     * carry. See {@code CityWorldGenerator.parseStyle}.
     */
    private final Optional<String> style;

    /**
     * The per-world settings. Via {@link RegistryFileCodec} the JSON is <em>either</em> a reference
     * to a {@code cityworld:world_settings} registry entry ({@code "settings": "cityworld:default"})
     * <em>or</em> an inline object ({@code "settings": { "features": {...}, ... }}) — resolved at
     * codec-decode time, the one place registry access is clean ({@link #fillFromNoise} never gets a
     * {@code registryAccess()}). The reference form is what the bundled dimension/presets use and what
     * a server op overrides per save; the inline form is what the single-player Customize screen bakes
     * in, so a hand-tuned world carries its own settings without needing a datapack. Absent means the
     * compiled {@link CityWorldSettingsData#DEFAULT} — existing worlds (predating this field) and
     * plan-only probes.
     *
     * <p>This is the P7 per-world config seam (PORTING.md top risk #4). World-style validation and the
     * {@link #decayed} override still run last in {@code CityWorldSettings}, so their invariants win
     * over whatever the settings asked for.
     */
    private final Optional<Holder<CityWorldSettingsData>> settings;

    /**
     * Another dimension this one is the same city as ({@code "twin_of": "minecraft:overworld"}). When that
     * dimension runs a CityWorld generator, its style and settings are used <em>instead of</em> this
     * generator's own {@link #style}/{@link #settings} — read at runtime, because a Customize-made world
     * carries inline settings no static dimension file could name. Same seed + same style + same settings
     * = the same plan; {@link #decayed} then picks the era ({@code /cityworld} is {@code false}: the city
     * before the fall). The own fields remain the fallback when the source is not CityWorld.
     *
     * <p>Biomes still come from this generator's own biome source (a biome source binds to one context, so
     * the overworld's cannot be shared).
     */
    private final Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf;

    /**
     * The stamp a world made now carries ({@link #madeWith}): 78, for 8.0. The first stamp was a bare 7 (7.0 to
     * 7.2); from 7.3 it is major x 10 + minor, so every later one sorts after it.
     */
    public static final int MADE_WITH = 82;

    /** The first stamp whose apartment floors always have walls and rooms (8.2: {@code OfficeBuildingLot}). */
    public static final int MADE_WITH_FLAT_WALLS = 82;

    /**
     * The first stamp whose roads are laid by kind (8.0, {@link RoadKinds}): by district, tier, look and zone. Also
     * the first whose city streets cross water flat unless the run is a clean straight one.
     */
    public static final int MADE_WITH_ROAD_KINDS = 78;

    /**
     * The first stamp whose settlement-map cities are sized by the map and not cut to their spacing cell (7.7): a
     * big city reaches into the cells beside it ({@link CitySites}).
     */
    public static final int MADE_WITH_SPILL = 77;

    /** The first stamp whose ruined Nether gives its five biomes vanilla's shares (7.7, GitHub issue #15). */
    public static final int MADE_WITH_NETHER_SHARES = 77;

    /**
     * The first stamp whose highways meet water at its own height (7.5): a terrain mod's lakes and rivers and its own
     * sea level (Terrarium's, GitHub issue #12), and the glass tubes under long crossings.
     */
    public static final int MADE_WITH_REAL_WATER = 75;

    /** The first stamp whose worlds plan building kinds from data: 7.4. */
    public static final int MADE_WITH_BUILDING_KINDS = 74;

    /** The first stamp with deep oceans and highways (7.0). */
    public static final int MADE_WITH_OCEANS = 7;

    /** The first stamp with every structure set placed, and all of them kept to the wild (7.3). */
    public static final int MADE_WITH_WIDE_STRUCTURES = 73;

    /**
     * The world's stamp: the CityWorld version it was created with (the world presets and the Customize screen
     * write {@link #MADE_WITH}). Saved with the generator in the world, so a world made before 7.0 has none — and a
     * feature that would change the land under it (7.0's deep oceans and highways, 7.3's structure defaults) stays
     * off there, although the world re-reads its settings entry from the jar on every load: new chunks would
     * otherwise meet an ocean or a road that stops dead at the edge of the ones already made, or a platmap planned
     * around a structure in its made half and over it in the rest. A twin follows the dimension it copies.
     */
    private final Optional<Integer> madeWith;

    /** The stamp this world was made with (its own, or its twin source's); 0 before 7.0. */
    public int madeWith() {
        CityWorldChunkGenerator source = twinSource(false);
        return source != null ? source.madeWith() : madeWith.orElse(0);
    }

    /**
     * This generator stamped as made now: for the create-world screen, when its dimensions were copied from an
     * older world ("Re-Create"). The copy carries that world's stamp, and the world about to be made is a new one.
     */
    public CityWorldChunkGenerator restamped() {
        return new CityWorldChunkGenerator(this.biomeSource, decayed, style, settings, twinOf, environment, terrain,
                Optional.of(MADE_WITH), language);
    }

    /**
     * The language of the player who made the world ({@code "zh_cn"}), stamped by the create-world screen where
     * CityWorld has that language: what the world's signs and names are written in while its settings name none
     * ({@code naming.language}, which wins). Saved with the generator, so the world stays in it whoever opens it
     * later. A world from before 8.1, a dedicated server's and a world of a language CityWorld has no file for
     * carry none, and are written in English.
     */
    private final Optional<String> language;

    /** The language this world was stamped with at creation, if any. */
    public Optional<String> stampedLanguage() {
        return language;
    }

    /** This generator stamped as made by a player of this language: for the create-world screen. */
    public CityWorldChunkGenerator withLanguage(String language) {
        return new CityWorldChunkGenerator(this.biomeSource, decayed, style, settings, twinOf, environment, terrain,
                madeWith, language == null || language.isBlank() ? Optional.empty() : Optional.of(language));
    }

    /** Whether this world was made with 7.0 or later, so may have deep oceans and highways. */
    public boolean oceansStamped() {
        return madeWith() >= MADE_WITH_OCEANS;
    }

    /**
     * Whether this world takes 7.3's structure defaults where its settings do not say: made with 7.3 or later, in
     * a style that builds an ordinary city on ordinary ground ({@link CityWorldSettingsData.Structures#wideStyle}).
     * A twin answers for the dimension it copies.
     */
    public boolean wideStructures() {
        CityWorldChunkGenerator source = twinSource(false);
        if (source != null)
            return source.wideStructures();
        return madeWith() >= MADE_WITH_WIDE_STRUCTURES && CityWorldSettingsData.Structures.wideStyle(resolvedStyle());
    }

    /** Whether this world's roads are laid by kind: made with 8.0 or later. A twin answers for its source. */
    public boolean roadsByKind() {
        CityWorldChunkGenerator source = twinSource(false);
        return source != null ? source.roadsByKind() : madeWith() >= MADE_WITH_ROAD_KINDS;
    }

    /** Whether this world's flats are always walled: made with 8.2 or later. A twin answers for its source. */
    public boolean flatWalls() {
        CityWorldChunkGenerator source = twinSource(false);
        return source != null ? source.flatWalls() : madeWith() >= MADE_WITH_FLAT_WALLS;
    }

    /** Whether this world plans building kinds from data: made with 7.4 or later. A twin answers for its source. */
    public boolean buildingKinds() {
        CityWorldChunkGenerator source = twinSource(false);
        return source != null ? source.buildingKinds() : madeWith() >= MADE_WITH_BUILDING_KINDS;
    }

    /** The settings with the 7.0 oceans stamp folded in: no stamp, no oceans, whatever the settings say. */
    private static final java.util.concurrent.atomic.AtomicBoolean UNSTAMPED_SAID = new java.util.concurrent.atomic.AtomicBoolean();

    private CityWorldSettingsData stampOceans(CityWorldSettingsData data) {
        var c = data.cities();
        if (c.oceans().enabled() && !oceansStamped()) {
            // said once, because a pack that ships its own copy of a 6.x world preset makes 7.0 worlds without it
            if (UNSTAMPED_SAID.compareAndSet(false, true))
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info("CityWorld: this world's generator has no "
                        + "\"made_with\": {} — a world made before 7.0 (or from a world preset that lacks it), so it gets no "
                        + "deep oceans or highways", MADE_WITH_OCEANS);
            return data.withCities(c.withOceans(c.oceans().withEnabled(false)));
        }
        return data;
    }

    /**
     * The realm, straight from the JSON: {@code "nether"} for the ruined-city Nether; absent means the
     * overworld. Kept raw so the codec round-trips; resolved in {@link #context}.
     */
    private final Optional<String> environment;

    /**
     * Whose land this is, straight from the JSON: {@code "vanilla"} for a vanilla world with cities in it — every
     * chunk filled by a real vanilla overworld generator, and CityWorld building only on the patches
     * {@link CitySites} picks, each at its own level. Absent means CityWorld's own terrain. Kept raw so the codec
     * round-trips; resolved once into {@link #vanillaTerrain()}. Overworld only.
     */
    private final Optional<String> terrain;

    /** The {@link #terrain} field says vanilla (the way the first presets asked for it). */
    private final boolean vanillaByField;
    /** This is the overworld, so the mode may apply at all. */
    private final boolean overworld;
    /** {@link #vanillaTerrain()}'s answer, once settled. */
    private volatile Boolean vanillaTerrain;

    /**
     * Whether this is a vanilla world with cities in it: the overworld, and either the generator's own
     * {@code "terrain": "vanilla"} or the world's settings ({@code cities.vanillaTerrain}, what Customize writes
     * and a server's settings datapack sets). Read through the twin, as the style and settings are.
     */
    public boolean vanillaTerrain() {
        Boolean known = vanillaTerrain;
        if (known == null) {
            CityWorldChunkGenerator twin = overworld ? twinSource(false) : null;
            known = overworld && (vanillaByField
                    || (twin != null ? twin : this).resolvedSettings().cities().vanillaTerrain());
            vanillaTerrain = known;
        }
        return known;
    }

    /** The world's cities dials (spacing, size, level range); see {@code CityWorldSettingsData.Cities}. */
    private CityWorldSettingsData.Cities citiesConfig() {
        CityWorldChunkGenerator twin = twinSource(false);
        return (twin != null ? twin : this).resolvedSettings().cities();
    }

    public boolean isVanillaTerrain() {
        return vanillaTerrain();
    }

    /** The raw {@code terrain} field, for code that rebuilds this generator with other settings (Customize). */
    public Optional<String> terrainField() {
        return terrain;
    }

    private static me.daddychurchill.CityWorld.compat.Environment parseEnvironment(Optional<String> name) {
        return switch (name.map(n -> n.trim().toLowerCase(java.util.Locale.ROOT)).orElse("")) {
            case "nether", "the_nether" -> me.daddychurchill.CityWorld.compat.Environment.NETHER;
            case "end", "the_end" -> me.daddychurchill.CityWorld.compat.Environment.THE_END;
            default -> me.daddychurchill.CityWorld.compat.Environment.NORMAL;
        };
    }

    /** Whether the context was actually built from {@link #twinOf}'s generator — the self-test's handle. */
    private volatile boolean twinResolved;

    public boolean isTwinResolved() {
        return twinResolved;
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource) {
        this(biomeSource, Optional.empty(), Optional.empty(), Optional.empty());
    }

    /**
     * The world style this generator carries, resolved to the enum — for the single-player Customize
     * screen, which reads it off the currently-selected generator to seed its picker.
     */
    public CityWorldGenerator.WorldStyle resolvedStyle() {
        return CityWorldGenerator.parseStyle(style);
    }

    /**
     * Where this world's settings really come from, for {@code /cityexport}: the style, and the
     * {@code world_settings} entry as {@code namespace:path} — null when the settings are inline (a
     * Customize-made world) or absent. A twin answers for the dimension it copies, since that is whose
     * settings it plans with.
     */
    public CityWorldGenerator.WorldStyle effectiveStyle() {
        CityWorldChunkGenerator source = twinSource(false);
        return source != null ? source.effectiveStyle() : resolvedStyle();
    }

    /** See {@link #effectiveStyle()}. */
    public String effectiveSettingsEntry() {
        CityWorldChunkGenerator source = twinSource(false);
        if (source != null)
            return source.effectiveSettingsEntry();
        return settings.flatMap(Holder::unwrapKey).map(k -> k.location().toString()).orElse(null);
    }

    /**
     * The settings this generator carries, resolved to a value — for the single-player Customize
     * screen, which reads them off the currently-selected generator to seed its controls. Absent
     * holder → {@link CityWorldSettingsData#DEFAULT}.
     */
    public CityWorldSettingsData resolvedSettings() {
        return settings.map(Holder::value).orElse(CityWorldSettingsData.DEFAULT);
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings) {
        this(biomeSource, decayed, style, settings, Optional.empty());
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings,
            Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf) {
        this(biomeSource, decayed, style, settings, twinOf, Optional.empty());
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings,
            Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf,
            Optional<String> environment) {
        this(biomeSource, decayed, style, settings, twinOf, environment, Optional.empty());
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings,
            Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf,
            Optional<String> environment, Optional<String> terrain) {
        this(biomeSource, decayed, style, settings, twinOf, environment, terrain, Optional.empty());
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings,
            Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf,
            Optional<String> environment, Optional<String> terrain, Optional<Integer> madeWith) {
        this(biomeSource, decayed, style, settings, twinOf, environment, terrain, madeWith, Optional.empty());
    }

    public CityWorldChunkGenerator(BiomeSource biomeSource, Optional<Boolean> decayed, Optional<String> style,
            Optional<Holder<CityWorldSettingsData>> settings,
            Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> twinOf,
            Optional<String> environment, Optional<String> terrain, Optional<Integer> madeWith,
            Optional<String> language) {
        super(biomeSource);
        this.madeWith = madeWith;
        this.language = language;
        this.terrain = terrain;
        this.vanillaByField = terrain.map(t -> t.trim().equalsIgnoreCase("vanilla")).orElse(false);
        this.overworld = parseEnvironment(environment) == me.daddychurchill.CityWorld.compat.Environment.NORMAL;
        this.environment = environment;
        this.decayed = decayed;
        this.style = style;
        this.settings = settings;
        this.twinOf = twinOf;
    }

    /** The CityWorld generator {@link #twinOf} names, or null (none named, not loaded, or not CityWorld). */
    private CityWorldChunkGenerator twinSource() {
        return twinSource(true);
    }

    private CityWorldChunkGenerator twinSource(boolean warn) {
        if (twinOf.isEmpty())
            return null;
        net.minecraft.server.MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        net.minecraft.server.level.ServerLevel source = server == null ? null : server.getLevel(twinOf.get());
        if (source != null && source.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw && cw != this)
            return cw;
        if (!warn)
            return null;
        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                "CityWorld: twin_of {} is not a loaded CityWorld dimension — using this dimension's own style/settings",
                twinOf.get().location());
        return null;
    }

    /**
     * The per-world context, created on first use.
     *
     * @param level supplies the world's real vertical bounds; every caller is already generating
     *              for a chunk, so it has one to hand
     */
    private CityWorldGenerator context(LevelHeightAccessor level) {
        CityWorldGenerator local = context;
        if (local == null) {
            synchronized (this) {
                local = context;
                if (local == null) {
                    // In practice the level's structure state is built before any chunk generates,
                    // so the seed is always known by now. Fail loudly rather than trust it: the
                    // context is cached forever, so seeding it wrong would silently give this world
                    // the wrong terrain for its entire life — with no symptom to trace back.
                    if (!levelSeedKnown)
                        throw new IllegalStateException(
                                "CityWorld: chunk generation began before createState() supplied the world seed, "
                                        + "so the per-world context cannot be seeded. Terrain would be wrong for "
                                        + "this world. Find another way to obtain the seed.");
                    CityWorldSettingsData settingsData =
                            settings.map(Holder::value).orElse(CityWorldSettingsData.DEFAULT);
                    CityWorldGenerator.WorldStyle worldStyle = CityWorldGenerator.parseStyle(style);
                    // A twin plans with its source's style and settings, so both are the same city.
                    CityWorldChunkGenerator twin = twinSource();
                    if (twin != null) {
                        worldStyle = twin.resolvedStyle();
                        // ...but the world's state (lights, overgrowth, spawner mobs) is the twin's own, when its
                        // dimension names a settings entry of its own: the city before the fall has its lights on.
                        settingsData = settings.isPresent()
                                ? twin.resolvedSettings().withStateOf(settingsData)
                                : twin.resolvedSettings();
                        twinResolved = true;
                    }
                    settingsData = stampOceans(settingsData);
                    // the language the world was made in, where its settings name none (a twin's is its source's)
                    Optional<String> madeIn = twin != null ? twin.language : language;
                    if (madeIn.isPresent() && settingsData.naming().language().isBlank())
                        settingsData = settingsData.withNaming(settingsData.naming().withLanguage(madeIn.get()));
                    // The End is never ruined, whatever it mirrors: the dragon kept everyone away until it was
                    // killed, so its city stands as built while the overworld's fell (owner, 2026-09-17 — and why
                    // ZARP's voidlings only turn up afterwards). Applied here as well as in the presets, so an End
                    // created before the presets said so is pristine too. An explicit "decayed" still wins.
                    Optional<Boolean> decay = decayed.isEmpty() && isEnd() ? Optional.of(false) : decayed;
                    // A vanilla-terrain city is drawn at the usual street level and lifted to its site's own, up
                    // to the settings' levelRange: the planner is told a ceiling that much lower, so the tallest tower
                    // still fits under the real one once lifted.
                    local = new CityWorldGenerator(levelSeed, TERRAIN_CEILING, UPSTREAM_SEA_LEVEL,
                            worldStyle, level.getMinBuildHeight(), (level.getMaxBuildHeight() - 1) - (vanillaTerrain() ? citiesConfig().levelRange() : 0),
                            decay, settingsData, parseEnvironment(environment), vanillaTerrain());
                    if (vanillaTerrain()) {
                        vanillaOverworld();
                        local.citySites = citySites;
                        local.highways = highways;
                        local.works = works;
                    }
                    // The biome source answers getNoiseBiome from this context (terrain height + climate),
                    // so hand it over the moment it exists — this is the earliest point it can be had.
                    if (this.biomeSource instanceof CityWorldNetherBiomeSource nether)
                        nether.vanillaShares(madeWith() >= MADE_WITH_NETHER_SHARES);
                    if (this.biomeSource instanceof CityWorldBiomes cityBiomes)
                        cityBiomes.bindContext(local);
                    // palettes by biome and a schematic's Biome: line: the biome a chunk's building stands in
                    {
                        final CityWorldGenerator bound = local;
                        local.buildingBiomes = (cx, cz) -> buildingBiome(bound, cx, cz);
                        local.landBiomes = (x, z) -> landBiome(bound, x, z);
                        local.vanillaLand = vanillaTerrain();
                        local.buildingKinds = buildingKinds();
                        local.flatWalls = flatWalls();
                        if (local.flatWalls)
                            local.getSettings().takeOwnDecay(); // 8.2: an Apocalypse's damage is its settings' to say
                        local.roadKinds = local.getSettings().roadKindsEnabled.orElse(roadsByKind());
                        local.countryRail = CountryRail.of(local); // (null unless roads.kinds.railways is on)
                        local.countryHighways = CountryHighways.of(local); // (after the railway: it keeps off its viaducts)
                    }
                    // The End plans against vanilla's islands, so its planner needs vanilla's noise before the
                    // first platmap is asked for — and the biome source reads the same field for its biomes.
                    if (isEnd()) {
                        vanillaEnd();
                        local.endTerrain = endTerrain;
                        if (this.biomeSource instanceof CityWorldEndBiomeSource endBiomes)
                            endBiomes.bindTerrain(endTerrain, vanillaEnd.getBiomeSource());
                    }
                    // Where vanilla's structures are going, so the planner can leave them room. Built
                    // eagerly: this runs exactly once per world and provably after createState (the seed
                    // check above would have thrown otherwise), so there is nothing to defer.
                    // Not in a vanilla-terrain world: no structure starts inside a city's patch there at all
                    // (see createStructures), so there is nothing to leave room for.
                    if (!vanillaTerrain())
                        local.structureReservations = StructureReservations.of(structureState,
                                StructureReservations.DEFAULT_CLEARANCE, forecast);
                    context = local;
                }
            }
        }
        return local;
    }

    /**
     * The per-world CityWorld context, for read-only callers outside generation — the
     * {@code /cityinfo} and {@code /cityworld} commands. Same lazily-built, seed-checked context the
     * generation path uses, so it plans identically.
     */
    public CityWorldGenerator getContext(LevelHeightAccessor level) {
        return context(level);
    }

    /**
     * <b>One instance, because codec dispatch compares by identity.</b> {@code MapCodec.codec()} builds a
     * NEW wrapper every call, so returning {@code CODEC.codec()} from {@link #codec()} handed back an
     * object the registry had never seen, and encoding a dimension failed with "Unknown registry element".
     * It compiles fine and only shows up when something serialises a stem.
     */
    public static final Codec<CityWorldChunkGenerator> DISPATCH = CODEC.codec();

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        // 1.20.1's ChunkGenerator dispatches on a plain Codec; MapCodec arrived with 1.21.
        return DISPATCH;
    }

    /**
     * Biome sink for the shaper.
     *
     * <p>CityWorld pushes a biome per column while it shapes, but modern worldgen fills biomes in a
     * <em>separate</em> pass ({@link #createBiomes}) that runs before terrain, so this sink drops the
     * shaper's columns. That is no longer a loss: {@link #createBiomes} now reproduces the same
     * height-band classification against a {@link CityWorldBiomeSource}, so grass/water/foliage
     * colour and biome mobs vary with the land. The shaper's own biome push is kept only because
     * removing it would touch every {@code ShapeProvider}.
     */
    private static final BiomeGrid IGNORE_BIOMES = (x, z, biome) -> {
    };

    /**
     * The End's central zone — vanilla's own radius, 64 sections (1,024 blocks) around the origin, the same
     * test {@code TheEndBiomeSource} uses. Inside it the world is generated by a real vanilla End generator
     * ({@link #vanillaEnd()}), so the central island, the obsidian pillars, the exit podium and the void ring
     * are exactly what the dragon fight expects; CityWorld's islands start beyond it.
     */
    private boolean isEnd() {
        return parseEnvironment(environment) == me.daddychurchill.CityWorld.compat.Environment.THE_END;
    }

    private boolean inEndCentre(ChunkAccess chunk) {
        if (!isEnd())
            return false;
        long x = chunk.getPos().getMinBlockX() + 8, z = chunk.getPos().getMinBlockZ() + 8;
        return x * x + z * z <= 1024L * 1024L;
    }

    /** Vanilla's End generator, built once: {@code NoiseBasedChunkGenerator(TheEndBiomeSource, end noise)}. */
    private net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator vanillaEnd() {
        var local = vanillaEnd;
        if (local == null)
            synchronized (this) {
                local = vanillaEnd;
                if (local == null) {
                    var registries = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().registryAccess();
                    var biomes = registries.lookupOrThrow(Registries.BIOME);
                    var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                            .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.END);
                    vanillaEndRandom = RandomState.create(settings.value(),
                            registries.lookupOrThrow(Registries.NOISE), levelSeed); // 1.21.1: the Provider overload wants a HolderGetter.Provider
                    endTerrain = new EndTerrain(vanillaEndRandom, settings.value().noiseSettings());
                    local = new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(
                            net.minecraft.world.level.biome.TheEndBiomeSource.create(biomes), settings);
                    // As TerraBlender would have done for a vanilla End stem — see TerraBlenderBridge.initializeEnd.
                    // Before the field is published, so no thread meets a half-initialised biome source.
                    TerraBlenderBridge.initializeEnd(registries, registries.lookupOrThrow(Registries.DIMENSION_TYPE)
                            .getOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.END), local, levelSeed);
                    vanillaEnd = local;
                }
            }
        return local;
    }

    private volatile net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator vanillaEnd;
    /** The End noise's own random state — the one MC hands us is a dummy for a non-noise generator. */
    private volatile RandomState vanillaEndRandom;
    /** The same noise, asked for heights without generating — what the End's planner and biomes read. */
    private volatile EndTerrain endTerrain;

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        // The End's terrain is vanilla's everywhere: the dragon's island in the centre, and beyond the void ring
        // the outer islands exactly as vanilla grows them. CityWorld then builds on top of what is there
        // (ShapeProvider_TheEnd shapes nothing) — except in the centre, which stays the dragon's alone.
        if (isEnd()) {
            context(chunk);
            CompletableFuture<ChunkAccess> islands =
                    vanillaEnd().fillFromNoise(executor, blender, vanillaEndRandom, structureManager, chunk);
            return inEndCentre(chunk) ? islands : islands.thenApply(filled -> {
                if (!endStructureHere(structureManager, filled))
                    buildCity(structureManager, filled);
                return filled;
            });
        }
        // A vanilla world with cities in it: vanilla fills every chunk; inside a city's patch the ground is then
        // brought to the city's level (and eased back to the hills across the ring around it), and a built lot
        // draws on top. Everywhere else the chunk is vanilla's and CityWorld is not even asked for a plan.
        if (vanillaTerrain()) {
            CityWorldGenerator context = context(chunk);
            return vanillaOverworld().fillFromNoise(executor, blender, vanillaOverworldRandom, structureManager, chunk)
                    .thenApply(filled -> {
                        int chunkX = filled.getPos().getMinBlockX() >> 4, chunkZ = filled.getPos().getMinBlockZ() >> 4;
                        CitySites.Site site = citySites.influencing(chunkX, chunkZ);
                        boolean built = false;
                        if (site != null) {
                            shapeCityGround(context, filled, site);
                            built = isBuiltLot(context, chunkX, chunkZ);
                            if (built) {
                                InitialBlocks blocks = new InitialBlocks(context, filled, chunkX, chunkZ);
                                blocks.yShift = citySites.shift(site);
                                context.getPlatMap(chunkX, chunkZ).generateChunk(blocks, IGNORE_BIOMES);
                            }
                        }
                        // a highway reaches the end of one of the city's streets, across its open edge
                        if (highways != null && !built)
                            drawHighways(context, filled);
                        // and a railway beside a highway (cities.railways)
                        if (railways != null && !built)
                            RailwayDrawing.draw(railways, context, filled);
                        return filled;
                    });
        }
        // On the worker pool, as vanilla's own fill (and our vanilla-land and End fills above, which carry on from
        // vanilla's future): worked out in line, the chunk system could start no other chunk's step until this one's
        // city was built. A wide load of 1,024 chunks (2026-12-22): 42 s against 49 s, the same blocks.
        return CompletableFuture.supplyAsync(() -> {
            buildCity(structureManager, chunk);
            return chunk;
        }, net.minecraft.Util.backgroundExecutor());
    }

    /**
     * The biome a building at a chunk stands in ({@code CityWorldGenerator.buildingBiomeAt}). On CityWorld's land
     * the chunk's own biome at its natural ground; on vanilla land the biome at the centre of the chunk's city (as
     * a vanilla village takes its type from the biome at its centre), and outside every city the biome over the
     * chunk itself. A twin answers for the dimension it copies. Null where there is none to give (the End, a
     * Nether of its own).
     */
    private Holder<Biome> buildingBiome(CityWorldGenerator context, int chunkX, int chunkZ) {
        try {
            if (vanillaTerrain()) {
                CitySites sites = citySites;
                CitySites.Site site = sites == null ? null : sites.influencing(chunkX, chunkZ);
                // no city here: the sky over the chunk, where only surface biomes answer
                int x = site == null ? chunkX * 16 + 8 : site.centreX();
                int y = site == null ? context.height - 1 : site.level() + 1;
                int z = site == null ? chunkZ * 16 + 8 : site.centreZ();
                return vanillaOverworld().getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2,
                        vanillaOverworldRandom.sampler());
            }
            if (this.biomeSource instanceof CityWorldBiomes classifier) {
                int y = context.shapeProvider.getCachedYs(context, chunkX, chunkZ).getBlockY(8, 8) + 1;
                return CityWorldBiomeLookup.biomeAt(classifier, net.minecraft.core.QuartPos.fromBlock(chunkX * 16 + 8),
                        net.minecraft.core.QuartPos.fromBlock(y), net.minecraft.core.QuartPos.fromBlock(chunkZ * 16 + 8));
            }
            CityWorldChunkGenerator source = twinSource(false);
            CityWorldGenerator theirs = source == null ? null : source.context;
            return theirs == null ? null : theirs.buildingBiomeAt(chunkX, chunkZ);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The biome of the land over a block column ({@code CityWorldGenerator.landBiomeAt}): on vanilla land the
     * surface biome there, read at the sky as {@link #buildingBiome} does outside a city. Null elsewhere (the
     * building biome answers).
     */
    private Holder<Biome> landBiome(CityWorldGenerator context, int x, int z) {
        try {
            return vanillaTerrain() ? vanillaOverworld().getBiomeSource().getNoiseBiome(x >> 2, (context.height - 1) >> 2, z >> 2,
                    vanillaOverworldRandom.sampler()) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // --- a vanilla world with cities in it ("terrain": "vanilla") ---------------------------------------

    /** On vanilla land, the biome source of the world preset the land follows ({@code world.packPreset}); else null. */
    public BiomeSource vanillaLandSource() {
        return vanillaTerrain() ? vanillaOverworld().getBiomeSource() : null;
    }

    /** Vanilla's overworld generator for this world, built once; see {@link #vanillaEnd()} for the pattern. */
    private net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator vanillaOverworld() {
        var local = vanillaOverworld;
        if (local == null)
            synchronized (this) {
                local = vanillaOverworld;
                if (local == null) {
                    var registries = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().registryAccess();
                    Holder<net.minecraft.world.level.levelgen.NoiseGeneratorSettings> settings = registries
                            .lookupOrThrow(Registries.NOISE_SETTINGS)
                            .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
                    // The land the pack gave vanilla: its world preset's overworld generator carries the noise settings
                    // and the biome source the pack put there (PresetBiomes has the why). Blank keeps the registry
                    // entries, as every vanilla-land world before 6.11.
                    BiomeSource packSource = null;
                    // through the twin, as vanillaTerrain() is: a twin of a Customize-made vanilla-land overworld
                    // (the /cityworld dimension) otherwise took vanilla land from the overworld's settings and
                    // the preset from its own entry, and stood on vanilla's terrain beside a pack's
                    CityWorldChunkGenerator presetTwin = twinSource(false);
                    String presetId = (presetTwin != null ? presetTwin : this).resolvedSettings().world().packPreset();
                    // as the add-ons adjust it (api.LandPresets: Terrarium's zoom and spawn point, from their rows)
                    var packOverworld = PresetBiomes.overworldOf(registries, presetId).map(g -> PresetBiomes.adjusted(
                            registries, presetId, g, (presetTwin != null ? presetTwin : this).resolvedSettings().addons()));
                    if (packOverworld.isPresent()) {
                        settings = packOverworld.get().generatorSettings();
                        packSource = packOverworld.get().getBiomeSource();
                        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                                "CityWorld: vanilla land follows world preset {}: noise settings {}, {} with {} biomes",
                                presetId, settings.unwrapKey().map(k -> k.location().toString()).orElse("inline"),
                                packSource.getClass().getSimpleName(), packSource.possibleBiomes().size());
                    } else if (presetId != null && !presetId.isBlank())
                        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                                "CityWorld: world preset {} has no noise overworld; vanilla land uses vanilla's own", presetId);
                    RandomState random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), levelSeed);
                    // The preset wraps vanilla's biome source in ours, because the sampler a non-noise generator is
                    // handed is a dummy that answers zero everywhere; the wrapper asks with this world's real one.
                    // The first presets wrapped vanilla's source in cityworld:vanilla; a world made from Customize
                    // or a settings datapack keeps CityWorld's own source, which hands over to vanilla's from here.
                    BiomeSource inner = packSource != null ? packSource
                            : this.biomeSource instanceof CityWorldVanillaBiomeSource wrapped ? wrapped.source()
                            : net.minecraft.world.level.biome.MultiNoiseBiomeSource.createFromPreset(
                                    registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(
                                            net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists.OVERWORLD));
                    var built = new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(inner, settings);
                    // As TerraBlender would have done for a vanilla overworld stem (see TerraBlenderBridge.initializeOverworld),
                    // before anything asks the source for biomes...
                    Holder<net.minecraft.world.level.dimension.DimensionType> overworldType = registries
                            .lookupOrThrow(Registries.DIMENSION_TYPE)
                            .getOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD);
                    TerraBlenderBridge.initializeOverworld(registries, overworldType, built, levelSeed);
                    // ...and as Lithostitched (Regions Unexplored) would have: it may WRAP the source, so the source is
                    // read back from the generator before anything binds to it
                    LithostitchedBridge.initializeOverworld(registries, overworldType, built, levelSeed);
                    inner = built.getBiomeSource();
                    if (this.biomeSource instanceof CityWorldVanillaBiomeSource wrapped)
                        wrapped.bind(inner, random.sampler());
                    else if (this.biomeSource instanceof VanillaHandover handover)
                        handover.bindVanilla(inner, random.sampler());
                    else
                        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                                "CityWorld: vanilla terrain with a {} biome source — structures and features will "
                                        + "be judged by CityWorld's biomes, not the land's",
                                this.biomeSource.getClass().getSimpleName());
                    // ...and as Alex's Caves does for one at server start (see ModdedBiomeSources)
                    ModdedBiomeSources.prepareOverworld(inner, registries, levelSeed);
                    LevelHeightAccessor bounds = LevelHeightAccessor.create(settings.value().noiseSettings().minY(),
                            settings.value().noiseSettings().height());
                    vanillaOverworldRandom = random;
                    // Vanilla's raw ground, the one thing a site is judged by: the top solid block, water not counted.
                    BiomeSource land = inner;
                    net.minecraft.world.level.biome.Climate.Sampler climate = random.sampler();
                    // the land's own sea level: a terrain mod may move it (Terrarium's Earth answers its preset's)
                    boolean realWater = madeWith() >= MADE_WITH_REAL_WATER;
                    int landSea = realWater ? built.getSeaLevel() : settings.value().seaLevel();
                    CitySites sites = new CitySites(levelSeed, UPSTREAM_SEA_LEVEL + 1, landSea,
                            (x, z) -> built.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, bounds, random) - 1,
                            (x, z) -> {
                                var found = land.getNoiseBiome(x >> 2, UPSTREAM_SEA_LEVEL >> 2, z >> 2, climate);
                                var key = found == null ? null : found.unwrapKey().orElse(null);
                                return key == net.minecraft.world.level.biome.Biomes.RIVER
                                        || key == net.minecraft.world.level.biome.Biomes.FROZEN_RIVER;
                            },
                            citiesConfig(), oceansStamped(),
                            // where the towns are, if a mod knows (api.CitySettlements): read with the plan's settings
                            me.daddychurchill.CityWorld.api.CitySettlements.find(new me.daddychurchill.CityWorld.api.CitySettlements.Land(
                                    land, levelSeed, (presetTwin != null ? presetTwin : this).resolvedSettings().addons(),
                                    madeWith())),
                            madeWith() >= MADE_WITH_SPILL, madeWith() >= MADE_WITH_ROAD_KINDS);
                    // a terrain mod's own rivers (Terrarium's: in any biome, at their own height) run through its
                    // cities as vanilla's do, and are poured into the city's river chunks (7.7: an older world's
                    // cities keep their ground)
                    if (madeWith() >= MADE_WITH_SPILL) {
                        CitySites.Rivers inlandRivers = TerrariumBridge.riversOf(land);
                        if (inlandRivers != null) {
                            sites.withInlandRivers(inlandRivers);
                            cityWater = TerrariumBridge.waterOf(land);
                        }
                    }
                    citySites = sites; // handed out whole: set the rivers first
                    // the route search reads vanilla's own cheap estimate of the surface, microseconds a column where an
                    // exact height costs milliseconds
                    // (this line's router has no preliminarySurfaceLevel: the same estimate vanilla made then, the top of
                    // initialDensityWithoutJaggedness found a cell at a time down the column)
                    net.minecraft.world.level.levelgen.DensityFunction surface = random.router().initialDensityWithoutJaggedness();
                    var noise = built.generatorSettings().value().noiseSettings();
                    int cell = noise.getCellHeight(), lowest = noise.minY(),
                            highest = Math.floorDiv(noise.minY() + noise.height(), cell) * cell;
                    // a world made before 7.0 has none: new chunks would meet a road that stops at the ones already made
                    var roads = citiesConfig().highways();
                    highways = roads.enabled() && oceansStamped() && !Boolean.getBoolean("cityworld.highways.off")
                            ? new Highways(citySites, (x, z) -> {
                                for (int y = highest; y >= lowest; y -= cell)
                                    if (surface.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) > 0.390625)
                                        return y;
                                return lowest;
                            }, roads, TerrariumBridge.waterOf(land), realWater, madeWith() >= MADE_WITH_ROAD_KINDS)
                            : null;
                    // railways beside the highways that are built (cities.railways; off in a world made before 8.0,
                    // whose chunks already made would meet a line that stops at them)
                    var lines = citiesConfig().railways();
                    railways = highways != null && lines.enabled(flatWalls()) && madeWith() >= MADE_WITH_ROAD_KINDS
                            ? new Railways(citySites, highways, (x, z) -> {
                                for (int y = highest; y >= lowest; y -= cell)
                                    if (surface.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) > 0.390625)
                                        return y;
                                return lowest;
                            },
                                    roads.reach(), lines)
                            : null;
                    works = new LinearWorks(highways, railways);
                    vanillaOverworld = local = built;
                }
            }
        return local;
    }

    private volatile net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator vanillaOverworld;
    /** The overworld noise's own random state — the one MC hands us is a dummy for a non-noise generator. */
    private volatile RandomState vanillaOverworldRandom;
    /** Where the cities are; exists exactly when {@link #vanillaOverworld} does. */
    private volatile CitySites citySites;
    /** A terrain mod's own lakes and rivers, poured into a city's river chunks (7.7), or null. */
    private volatile CitySites.Water cityWater;

    /** The highways between the cities of a vanilla-terrain world, when they are on; else null. */
    private volatile Highways highways;

    /** The railways of a vanilla-terrain world, when they are on ({@code cities.railways}); else null. */
    private volatile Railways railways;

    /** Every linear work of a vanilla-terrain world, for what must keep clear of them; else null. */
    private volatile LinearWorks works;

    /** The railways if this world has built them already (never builds anything: asked as chunks come in). */
    public Railways railwaysIfBuilt() {
        return railways;
    }

    /** The railways (null unless on), for the probe. */
    public Railways railways() {
        citySites();
        return railways;
    }

    /** The highways of a vanilla-terrain world (null in any other, or with them off), for the probe. */
    public Highways highways() {
        citySites();
        return highways;
    }

    /**
     * Draws the highways through a chunk of vanilla land, after the city's own ground: the deck at its planned y,
     * cut through what stands higher and banked up on what lies lower (with 1:1 slopes either side, dressed with
     * the biome's ground like a city cut), or a bridge with railings and pillars over water and deep drops.
     */
    private void drawHighways(CityWorldGenerator context, ChunkAccess chunk) {
        drawHighways(context, chunk, false);
    }

    /**
     * @param again drawn a second time, after the carvers: for a terrain mod that puts its own ground back at the end
     *              of that stage (see {@link #applyCarvers}). The surface pass is over by then, so the columns cut
     *              or banked are not handed to it again.
     */
    private void drawHighways(CityWorldGenerator context, ChunkAccess chunk, boolean again) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        int widest = highways.halfWidth();
        int reach = widest + Highways.SIDE + 2;
        var links = highways.linksTouching(minX - reach, minZ - reach, minX + 15 + reach, minZ + 15 + reach);
        if (links.isEmpty())
            return;
        BlockState basePavement = highwayPavement(context);
        BlockState baseLines = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context,
                me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
                context.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1, Material.QUARTZ_BLOCK)).getBlockState();
        BlockState baseSlab = highwaySlab(basePavement);
        DeckKinds deckKinds = deckKinds(context);
        BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockState edge = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState rail = net.minecraft.world.level.block.Blocks.STONE_BRICK_WALL.defaultBlockState();
        BlockState masonry = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
        BlockState light = net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState();
        BlockState tubeGlass = net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();
        int floor = chunk.getMinBuildHeight(), ceiling = chunk.getMaxBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        java.util.BitSet cut = null;
        // Vanilla's carvers run after this and skip a block already in the chunk's carving mask: marking the road's own
        // volume keeps a ravine from cutting it (one did, at a gate: a road with a hole to y 49 under it).
        net.minecraft.world.level.chunk.CarvingMask carving = chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto
                ? proto.getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR) : null;
        int[] tops = new int[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                tops[x << 4 | z] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                var near = Highways.nearestDeck(links, minX + x + 0.5, minZ + z + 0.5, widest + Highways.SIDE + 1);
                if (near == null)
                    continue;
                // the road's own width here (8.0: a dual carriageway or a motorway in the open, the street's at a gate)
                int half = near.link().halfAt(near.along());
                if (near.distance() > half + Highways.SIDE + 1)
                    continue;
                boolean dual = near.link().dualAt(near.along());
                double deckEdge = half + 0.5;
                int bx = minX + x, bz = minZ + z;
                // (8.0: the deck's blocks by the highway's road kind where the land it crosses gives one)
                DeckBlocks here = deckKinds == null ? null : deckKinds.at(context, near, bx, bz);
                BlockState pavement = here == null ? basePavement : here.pavement();
                BlockState pavementSlab = here == null ? baseSlab : here.slab();
                BlockState lines = here == null ? baseLines : here.lines();
                int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                int sky = Math.max(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                // the deck: a whole block at its floor, and a slab on it where the climb is half a block or more past
                // (a pavement with no slab — terracotta — climbs in whole steps, rounded, kerb and all)
                int deck = deckY(near, floor, ceiling, pavementSlab != null);
                boolean halfStep = halfStep(near, floor, ceiling, deck, pavementSlab != null);
                var kind = near.kind();
                double d = near.distance();
                if (carving != null && d <= deckEdge + 2)
                    for (int y = Math.max(floor, deck - CARVE_GUARD); y <= Math.min(ceiling - 1, deck + TUNNEL_ROOF + 1); y++)
                        carving.set(x, y, z);
                // a tunnel only where the hill reaches its crown (the plan reads the ground every few blocks, and a roof
                // ran on into the open air past a hillside); elsewhere it is a cut like any other. Not the crown's own
                // height: a sinkhole down to the roof then opened a one-block slit in it to the sky
                if (kind == Highways.Kind.TUNNEL && hill(tops, x, z) < deck + TUNNEL_ROOF - 1)
                    kind = Highways.Kind.GROUND;
                if (kind == Highways.Kind.TUNNEL) {
                    // through the hill: an arch like a city road's tunnel, high enough for a truck down the middle,
                    // stepping down to the kerbs, two blocks thick, lit along its crown; the hill above is left be
                    if (d > deckEdge + 2)
                        continue;
                    boolean wall = d > deckEdge + 1;
                    int roof = wall ? deck + 1 : deck + tunnelRoof(d, deckEdge);
                    for (int y = deck + 1; y < roof; y++)
                        chunk.setBlockState(cursor.set(bx, y, bz), air, false);
                    int shellTop = wall ? deck + TUNNEL_ROOF - 2 : roof + 1;
                    for (int y = roof; y <= shellTop; y++)
                        chunk.setBlockState(cursor.set(bx, y, bz), masonry, false);
                    if (!wall && d < 0.75 && ((int) near.along()) % 12 < 2)
                        chunk.setBlockState(cursor.set(bx, roof, bz), light, false);
                    if (!wall)
                        drawDeck(chunk, cursor, bx, bz, deck, halfStep, d, deckEdge, near.along(), pavement, pavementSlab,
                                lines, edge, false, rail, dual);
                    roadBed(chunk, cursor, bx, bz, deck, stone);
                    continue;
                }
                if (kind == Highways.Kind.TUBE) {
                    // under the water (7.5): the land tunnel's arch (tunnelRoof: high enough for a truck down the middle,
                    // stepping down to the kerbs, a two-block shell), glass wherever water or air stood outside it and
                    // masonry where ground did, lit down its crown, on the sea bed
                    if (d > deckEdge + 2)
                        continue;
                    boolean wall = d > deckEdge + 1;
                    int roof = deck + Highways.TUBE_HEIGHT; // the top of the shell over the crown
                    // A ramp down to the water runs through its banks below the water's level, and a bank may be a flat
                    // a block above the sea (Terrarium's coast): with no water in this column and open air above its
                    // ground, the road is an open cut, held by a masonry wall to its ground, and only the water gets glass
                    // (in an 8.0 world the plan says, for the whole road across: roofed where the water's top stands over
                    // the deck. Column by column, a shore crossing the road at a slant roofed half its width, and a tide
                    // pool under a beach's deck made a strip of glass over an open road: owner, 2026-12-21)
                    boolean wetColumn = false;
                    if (madeWith() >= MADE_WITH_ROAD_KINDS) {
                        boolean[] roofed = near.link().roofed();
                        wetColumn = roofed[Math.max(0, Math.min(roofed.length - 1, (int) Math.round(near.along() / Highways.STEP)))];
                    } else
                        for (int y = deck - 1; y <= roof + Highways.TUBE_COVER && !wetColumn; y++) {
                            BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
                            wetColumn = !was.getFluidState().isEmpty() || was.is(tubeGlass.getBlock());
                        }
                    if (!wetColumn && top < roof) {
                        for (int y = Math.max(sky, deck + 6); y > deck; y--)
                            chunk.setBlockState(cursor.set(bx, y, bz), wall && y <= top ? masonry : air, false);
                        if (wall)
                            chunk.setBlockState(cursor.set(bx, deck, bz), masonry, false);
                        else
                            drawDeck(chunk, cursor, bx, bz, deck, halfStep, d, deckEdge, near.along(), pavement,
                                    pavementSlab, lines, edge, false, rail, dual);
                        roadBed(chunk, cursor, bx, bz, deck, stone);
                        continue;
                    }
                    // the arch: air under it, its shell to the tunnel's own thickness, the outer columns solid to their
                    // neighbour's shell; and a bed under it all
                    int arch = wall ? deck + 1 : deck + tunnelRoof(d, deckEdge);
                    int shellTop = wall ? deck + TUNNEL_ROOF - 2 : arch + 1;
                    for (int y = deck + 1; y < arch; y++)
                        chunk.setBlockState(cursor.set(bx, y, bz), air, false);
                    for (int y = deck - 1; y <= shellTop; y++) {
                        if (y > deck && y < arch)
                            continue;
                        if (!wall && y >= deck - 1 && y <= deck)
                            continue; // the deck and its bed: drawn below
                        BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
                        boolean open = was.isAir() || !was.getFluidState().isEmpty() || was.is(tubeGlass.getBlock());
                        chunk.setBlockState(cursor, open ? tubeGlass : masonry, false);
                    }
                    if (!wall && d < 0.75 && ((int) near.along()) % 12 < 2)
                        chunk.setBlockState(cursor.set(bx, arch, bz), light, false);
                    if (!wall) {
                        drawDeck(chunk, cursor, bx, bz, deck, halfStep, d, deckEdge, near.along(), pavement, pavementSlab,
                                lines, edge, false, rail, dual);
                        chunk.setBlockState(cursor.set(bx, deck - 1, bz), masonry, false);
                    }
                    // it lies on the sea bed: where the grade keeps it above the bed (its ramps, a trench), the bed is
                    // built up under it, as a road on land is banked; not a bridge on piers
                    // (down through the water to whatever is solid, not to the heightmap: on the pass after the carvers
                    // that counts the tube's own blocks)
                    for (int y = deck - 2; y > floor; y--) {
                        BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
                        if (!was.isAir() && was.getFluidState().isEmpty() && !was.canBeReplaced())
                            break;
                        chunk.setBlockState(cursor, stone, false);
                    }
                    continue;
                }
                boolean bridge = kind == Highways.Kind.BRIDGE;
                if (d <= deckEdge + 1) {
                    // the deck and its headroom; on a bridge the outer row is its kerb and railing
                    for (int y = Math.max(sky, deck + 6); y > deck; y--)
                        chunk.setBlockState(cursor.set(bx, y, bz), air, false);
                    drawDeck(chunk, cursor, bx, bz, deck, halfStep, d, deckEdge, near.along(), pavement, pavementSlab, lines,
                            edge, bridge, rail, dual);
                    if (!bridge) {
                        // banked up to the deck where the ground is lower (water too), on a bed over any cave
                        for (int y = top + 1; y < deck; y++)
                            chunk.setBlockState(cursor.set(bx, y, bz), stone, false);
                        roadBed(chunk, cursor, bx, bz, deck, stone);
                    } else {
                        chunk.setBlockState(cursor.set(bx, deck - 1, bz), edge, false);
                        // piers every sixteen blocks, under each side of the deck, down to the ground or sea bed
                        double m = near.along() % 16;
                        // (and under the median of a wide deck: its span is twice a street's)
                        if ((m < 1.0 || m > 15.0) && (d > half - 1.5 && d <= deckEdge || dual && d < 1.0))
                            for (int y = deck - 2; y > top && y > floor; y--)
                                chunk.setBlockState(cursor.set(bx, y, bz), masonry, false);
                    }
                    continue;
                }
                if (bridge)
                    continue;
                // the slopes beside a road on the ground: 1:1 down to it through higher ground, up to it from lower
                double e = d - (deckEdge + 1);
                int cutTo = deck + (int) Math.ceil(e);
                int bankTo = deck - (int) Math.ceil(e);
                // The second drawing: the terrain mod has refilled its lakes and rivers to the level of the ground it
                // remembers, which a cut has since lowered — a road in a trench of standing water (the owner's Earth:
                // a highway out of a valley city, under twenty blocks of it). The cut is drained down its slopes, and
                // its outermost row holds back what water lies beyond it.
                if (again) {
                    boolean rim = d > half + Highways.SIDE - 0.5;
                    for (int y = sky; y > Math.max(cutTo, top); y--) {
                        var fluid = chunk.getFluidState(cursor.set(bx, y, bz));
                        if (!fluid.isEmpty())
                            chunk.setBlockState(cursor, rim && fluid.isSource() ? stone : air, false);
                    }
                }
                if (top > cutTo) {
                    for (int y = sky; y > cutTo; y--)
                        chunk.setBlockState(cursor.set(bx, y, bz), air, false);
                    if (cut == null)
                        cut = new java.util.BitSet(256);
                    cut.set(x << 4 | z);
                } else if (top < bankTo && bankTo - top <= highways.fillMax() + Highways.SIDE) {
                    for (int y = top + 1; y <= bankTo; y++)
                        chunk.setBlockState(cursor.set(bx, y, bz), stone, false);
                    if (cut == null)
                        cut = new java.util.BitSet(256);
                    cut.set(x << 4 | z);
                }
            }
        if (cut != null && !again) {
            java.util.BitSet bits = cut;
            cutColumns.merge(ChunkPos.asLong(minX >> 4, minZ >> 4), bits, (old, add) -> {
                java.util.BitSet both = (java.util.BitSet) old.clone();
                both.or(add);
                return both;
            });
        }
        drawHighwaySigns(context, chunk, links);
    }

    /**
     * A road mod's signs along a highway (Macaw's Roads: the road kit's mod), each on a rod on the kerb at the driver's
     * side of the traffic it is for and facing it: MOTORWAY for the traffic leaving a city, a chunk past its edge;
     * TUNNEL before each portal, both ways; STEEP ASCENT / STEEP DESCENT at the foot and the top of a long climb
     * ({@link #STEEP_RISE} over {@link #STEEP_RUN} blocks), for the traffic about to climb or drop. None in a tunnel or
     * on a bridge (its kerb is a railing), and nothing without the mod.
     */
    private void drawHighwaySigns(CityWorldGenerator context, ChunkAccess chunk, List<Highways.Link> links) {
        me.daddychurchill.CityWorld.Support.RoadKit kit = me.daddychurchill.CityWorld.Support.RoadKit.forWorld(context);
        if (kit == null && !PoleSigns.any())
            return;
        boolean left = context.getSettings().driveOnLeft;
        int run = Highways.STEEP_RUN_SAMPLES;
        for (Highways.Link link : links) {
            int n = link.x().length;
            // {sample, direction of travel along the samples (+1 / -1), sign}
            List<Object[]> spots = new java.util.ArrayList<>();
            for (int end = 0; end < 2; end++) {
                if (end == 0 ? link.joinA() : link.joinB())
                    continue; // (8.0) it ends at a junction with a bigger road, which has the signs of its own gate
                int dir = end == 0 ? 1 : -1, k = end == 0 ? 0 : n - 1;
                while (k >= 0 && k < n && citySites.isCityChunk(Math.floorDiv((int) Math.floor(link.x()[k]), 16),
                        Math.floorDiv((int) Math.floor(link.z()[k]), 16)))
                    k += dir;
                spots.add(new Object[] { k + dir * 8, dir, "motorway" });
                // the traffic coming in: the end of the motorway (Immersive Vehicles' signs; Macaw's has none), and
                // further out a gantry over its lanes naming the city it is coming to
                spots.add(new Object[] { k + dir * 8, -dir, "motorway_end" });
                if (PoleSigns.has("gantry"))
                    highwayGantry(context, chunk, link, k + dir * 24, -dir, end == 0 ? 0 : n - 1,
                            link.halfAt((k + dir * 24) * (double) Highways.STEP) + 1, left);
            }
            for (int k = 0; k < n; ) {
                if (link.kind()[k] != Highways.Kind.TUNNEL && link.kind()[k] != Highways.Kind.TUBE) {
                    k++;
                    continue;
                }
                int e = k;
                while (e < n && (link.kind()[e] == Highways.Kind.TUNNEL || link.kind()[e] == Highways.Kind.TUBE))
                    e++;
                spots.add(new Object[] { k - 6, 1, "tunnel" });
                spots.add(new Object[] { e - 1 + 6, -1, "tunnel" });
                k = e;
            }
            for (int k = 0, last = -1; k + run < n; k += 4) {
                int rise = link.y()[k + run] - link.y()[k];
                if (k <= last || Math.abs(rise) < STEEP_RISE)
                    continue;
                int up = Integer.signum(rise), e = k + run;
                while (e + run / 2 < n && (link.y()[e + run / 2] - link.y()[e]) * up >= 2)
                    e += run / 2;
                spots.add(new Object[] { k, 1, up > 0 ? "steep_ascent" : "steep_descent" });
                spots.add(new Object[] { e, -1, up > 0 ? "steep_descent" : "steep_ascent" });
                last = e;
            }
            for (Object[] spot : spots)
                highwaySign(context, chunk, kit, link, (int) spot[0], (int) spot[1], (String) spot[2],
                        link.halfAt((int) spot[0] * (double) Highways.STEP) + 1, left);
        }
    }

    /** How much a highway climbs over {@link Highways#STEEP_RUN_SAMPLES} samples to be signed as steep. */
    private static final int STEEP_RISE = 8;

    /** One highway sign at a sample, if it falls in this chunk on open kerb (see {@link #drawHighwaySigns}). */
    private static void highwaySign(CityWorldGenerator context, ChunkAccess chunk, me.daddychurchill.CityWorld.Support.RoadKit kit, Highways.Link link,
            int k, int dir, String name, int side, boolean left) {
        int n = link.x().length;
        if (k < 1 || k >= n - 1 || link.kind()[k] != Highways.Kind.GROUND)
            return;
        Material sign = kit == null ? null : kit.sign(name);
        // (8.2 kits) a world that drives on the right is shown the kit's `<name>_us` sign where it has one
        if (kit != null && !left && kit.sign(name + "_us") != null)
            sign = kit.sign(name + "_us");
        if (sign == null && !PoleSigns.has(name))
            return;
        double tx = (link.x()[k + 1] - link.x()[k - 1]) * dir, tz = (link.z()[k + 1] - link.z()[k - 1]) * dir;
        double l = Math.hypot(tx, tz);
        if (l == 0)
            return;
        tx /= l;
        tz /= l;
        double sx = -tz, sz = tx; // the right of the traffic
        if (left) {
            sx = -sx;
            sz = -sz;
        }
        int x = (int) Math.floor(link.x()[k] + sx * side), z = (int) Math.floor(link.z()[k] + sz * side);
        ChunkPos pos = chunk.getPos();
        if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ()
                || HighwayRuin.signGone(context, x, z))
            return;
        // the kerb's top: the first solid block down from just above the deck
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int top = Integer.MIN_VALUE;
        for (int y = link.y()[k] + 3; y >= link.y()[k] - 3; y--)
            if (!chunk.getBlockState(cursor.set(x, y, z)).isAir()) {
                top = y;
                break;
            }
        if (top == Integer.MIN_VALUE)
            return;
        BlockState below = chunk.getBlockState(cursor.set(x, top, z));
        int base = below.getBlock() instanceof net.minecraft.world.level.block.SlabBlock ? top : top + 1;
        for (int y = base; y <= top + 3; y++)
            if (y > top && !chunk.getBlockState(cursor.set(x, y, z)).isAir())
                return;
        // a sign faces the way it is read from: against its traffic, snapped to the nearest side
        me.daddychurchill.CityWorld.compat.BlockFace facing = against(tx, tz);
        if (PoleSigns.place(chunk, name, "", x, base, top + 3, z, facing) || sign == null)
            return; // Immersive Vehicles' signs first, then Macaw's
        BlockState rod = (kit.rod != null ? kit.rod : Material.SPRUCE_FENCE).getBlockState();
        for (int y = base; y < top + 3; y++)
            chunk.setBlockState(cursor.set(x, y, z), rod, false);
        chunk.setBlockState(cursor.set(x, top + 3, z), sign.withFacing(facing), false);
    }

    /** The side a sign shows to the traffic travelling (tx, tz): against it, snapped to the nearest. */
    private static me.daddychurchill.CityWorld.compat.BlockFace against(double tx, double tz) {
        return Math.abs(tx) >= Math.abs(tz)
                ? (tx > 0 ? me.daddychurchill.CityWorld.compat.BlockFace.WEST : me.daddychurchill.CityWorld.compat.BlockFace.EAST)
                : (tz > 0 ? me.daddychurchill.CityWorld.compat.BlockFace.NORTH : me.daddychurchill.CityWorld.compat.BlockFace.SOUTH);
    }

    /** How high a gantry's bar runs over the deck: clear of a lorry. */
    private static final int GANTRY_CLEARANCE = 6;

    /**
     * An overhead gantry across the highway at sample {@code k} for the traffic travelling {@code dir}: a pole on each
     * kerb, a bar of poles over the deck, and on the bar over that traffic's lanes the name of the city at sample
     * {@code toward} (Immersive Vehicles' signs). Each chunk draws the cells that fall in it; open ground only.
     */
    private void highwayGantry(CityWorldGenerator context, ChunkAccess chunk, Highways.Link link, int k, int dir,
            int toward, int side, boolean left) {
        int n = link.x().length;
        if (k < 1 || k >= n - 1 || link.kind()[k] != Highways.Kind.GROUND
                || HighwayRuin.signGone(context, (int) Math.floor(link.x()[k]), (int) Math.floor(link.z()[k])))
            return;
        double tx = (link.x()[k + 1] - link.x()[k - 1]) * dir, tz = (link.z()[k + 1] - link.z()[k - 1]) * dir;
        double l = Math.hypot(tx, tz);
        if (l == 0)
            return;
        tx /= l;
        tz /= l;
        double sx = -tz, sz = tx; // the right of the traffic
        if (left) {
            sx = -sx;
            sz = -sz;
        }
        String city = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context,
                Math.floorDiv((int) Math.floor(link.x()[toward]), 16), Math.floorDiv((int) Math.floor(link.z()[toward]), 16));
        me.daddychurchill.CityWorld.compat.BlockFace facing = against(tx, tz);
        int deck = link.y()[k], bar = deck + GANTRY_CLEARANCE;
        ChunkPos pos = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int signAt = Math.max(1, side / 2);
        // the cells across, each touching the last by a side (IV joins poles only to their four neighbours, so a
        // diagonal highway's bar takes a corner cell between two diagonal steps)
        List<int[]> cells = new java.util.ArrayList<>(); // {x, z, t, kerb}
        for (int t = -side; t <= side; t++) {
            int x = (int) Math.floor(link.x()[k] + sx * t), z = (int) Math.floor(link.z()[k] + sz * t);
            if (!cells.isEmpty()) {
                int[] last = cells.get(cells.size() - 1);
                if (last[0] == x && last[1] == z)
                    continue;
                if (last[0] != x && last[1] != z)
                    cells.add(new int[] { x, last[1], Integer.MIN_VALUE, 0 });
            }
            cells.add(new int[] { x, z, t, Math.abs(t) == side ? 1 : 0 });
        }
        for (int[] cell : cells) {
            int x = cell[0], z = cell[1], t = cell[2];
            if (x < pos.getMinBlockX() || x > pos.getMaxBlockX() || z < pos.getMinBlockZ() || z > pos.getMaxBlockZ())
                continue;
            boolean kerb = cell[3] == 1;
            int base = bar;
            if (kerb) { // the post: from the kerb's top
                base = Integer.MIN_VALUE;
                for (int y = deck + 3; y >= deck - 3; y--)
                    if (!chunk.getBlockState(cursor.set(x, y, z)).isAir()) {
                        base = y + 1;
                        break;
                    }
                if (base == Integer.MIN_VALUE)
                    continue;
            }
            boolean clear = true;
            for (int y = base; y <= bar && clear; y++)
                clear = chunk.getBlockState(cursor.set(x, y, z)).isAir();
            if (!clear)
                continue;
            PoleSigns.place(chunk, t == signAt ? "gantry" : null, city, x, base, bar, z, facing);
        }
    }

    /**
     * The hill over a column for a tunnel's say: the highest ground among it and the columns beside it in the chunk. A
     * column's own height made a jagged mouth where a tunnel leaves a slanting hillside, down to a one-block slit in
     * the roof under a sinkhole.
     */
    private static int hill(int[] tops, int x, int z) {
        int best = tops[x << 4 | z];
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16)
                    best = Math.max(best, tops[nx << 4 | nz]);
            }
        return best;
    }

    /** Where a highway tunnel's arch begins over its middle lane: seven blocks of headroom, for a truck. */
    private static final int TUNNEL_ROOF = 8;

    /** How high over the deck a tunnel's arch is at this distance from the centreline: stepping down to the kerbs. */
    private static int tunnelRoof(double d, double deckEdge) {
        if (d <= deckEdge - 2)
            return TUNNEL_ROOF;
        if (d <= deckEdge - 1)
            return TUNNEL_ROOF - 1;
        if (d <= deckEdge)
            return TUNNEL_ROOF - 2;
        return TUNNEL_ROOF - 3; // the kerb
    }

    /** The y of a highway's deck block at a column: floored where a slab can take the half step, else rounded. */
    private static int deckY(Highways.Near near, int floor, int ceiling, boolean slabbed) {
        double height = Math.max(floor + 2, Math.min(ceiling - 11, near.height()));
        return slabbed ? (int) Math.floor(height) : (int) Math.round(height);
    }

    private static boolean halfStep(Highways.Near near, int floor, int ceiling, int deck, boolean slabbed) {
        double height = Math.max(floor + 2, Math.min(ceiling - 11, near.height()));
        return slabbed && height - deck >= 0.5;
    }

    /**
     * The highway's surface: a pack's street palette, else a road mod's (Macaw's), else the style's road — with white
     * terracotta (which looks pink) swapped for the cyan, grey to the eye, that a city street paves with
     * ({@link me.daddychurchill.CityWorld.Plats.RoadLot#cityPavement}).
     */
    /**
     * The deck: a road mod's street surface (Macaw's asphalt) where the world has one, else a pack's
     * {@code street/surface} palette, else {@code highways.surface} — a block with a slab, so the half-block climbs
     * match it (the street's terracotta has none, and the deepslate steps on it stood out: the owner's look) — and
     * only if that names no block, the street's own.
     */
    private BlockState highwayPavement(CityWorldGenerator context) {
        var streetPool = me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_SURFACE;
        boolean palette = !me.daddychurchill.CityWorld.Support.Palettes.poolFor(context, streetPool).isEmpty();
        var kit = palette ? null : me.daddychurchill.CityWorld.Support.RoadKit.forWorld(context);
        if (kit != null)
            return kit.surface.getBlockState();
        if (palette)
            return me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context, streetPool,
                    me.daddychurchill.CityWorld.Plats.RoadLot.cityPavement(context)).getBlockState();
        var id = net.minecraft.resources.ResourceLocation.tryParse(citiesConfig().highways().surface());
        var own = id == null ? java.util.Optional.<net.minecraft.world.level.block.Block>empty()
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id);
        return own.map(net.minecraft.world.level.block.Block::defaultBlockState)
                .orElseGet(() -> me.daddychurchill.CityWorld.Plats.RoadLot.cityPavement(context).getBlockState());
    }

    /**
     * After vanilla's decoration, the highway is cleared of what it grew there: plants and features on the deck, and
     * water or lava running onto it from a spring or an aquifer in a cut's face (a spring's source becomes stone in
     * the face; the run of it, air). Swept across the 3x3 chunks the decoration could write to, so a tree a
     * neighbour decorates later is cleared by the neighbour's own sweep.
     */
    private void sweepHighways(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int widest = highways.halfWidth();
        int reach = widest + Highways.SIDE + 2;
        int x0 = pos.getMinBlockX() - 16, z0 = pos.getMinBlockZ() - 16;
        var links = highways.linksTouching(x0 - reach, z0 - reach, x0 + 47 + reach, z0 + 47 + reach);
        if (links.isEmpty())
            return;
        BlockState pavement = highwayPavement(context);
        BlockState pavementSlab = highwaySlab(pavement);
        boolean slabbed = pavementSlab != null;
        BlockState lines = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context,
                me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
                context.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1, Material.QUARTZ_BLOCK)).getBlockState();
        DeckKinds deckKinds = deckKinds(context);
        BlockState edge = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState rail = net.minecraft.world.level.block.Blocks.STONE_BRICK_WALL.defaultBlockState();
        me.daddychurchill.CityWorld.Support.RoadKit kit = me.daddychurchill.CityWorld.Support.RoadKit.forWorld(context); // its signs stay
        BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        int floor = chunk.getMinBuildHeight(), ceiling = chunk.getMaxBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // (8.2) what the years have left of it, by the place: what is gone is not laid again, what grows there stays
        HighwayRuin ruin = HighwayRuin.of(context, links, reach, pos.x, pos.z);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                int chunkX = pos.x + dx, chunkZ = pos.z + dz;
                if (!level.hasChunk(chunkX, chunkZ) || isBuiltLot(context, chunkX, chunkZ))
                    continue;
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        int bx = (chunkX << 4) + x, bz = (chunkZ << 4) + z;
                        var near = Highways.nearestDeck(links, bx + 0.5, bz + 0.5, reach);
                        if (near == null)
                            continue;
                        int half = near.link().halfAt(near.along());
                        if (near.distance() > half + Highways.SIDE + 2)
                            continue;
                        boolean dual = near.link().dualAt(near.along());
                        double deckEdge = half + 0.5;
                        int deck = deckY(near, floor, ceiling, slabbed);
                        boolean step = halfStep(near, floor, ceiling, deck, slabbed);
                        double d = near.distance();
                        var kind = near.kind();
                        if (d <= deckEdge + 1) {
                            boolean kerb = d > deckEdge;
                            // a feature that cut the deck itself — a lava or water lake dug into the road's edge, its
                            // stone rim where the kerb was (and the diorite an ore blob then made of that) — is
                            // undone: the deck is laid again
                            BlockState on = level.getBlockState(cursor.set(bx, deck, bz));
                            if (kind != Highways.Kind.TUNNEL && (ruin == null || !ruin.gone(bx, bz)) && (on.isAir() || !on.getFluidState().isEmpty()
                                    || on.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD))) {
                                // (8.0: the column's own blocks, as it was drawn)
                                DeckBlocks here = deckKinds == null ? null : deckKinds.at(context, near, bx, bz);
                                drawDeck(level.getChunk(chunkX, chunkZ), cursor, bx, bz, deck, step, d, deckEdge, near.along(),
                                        here == null ? pavement : here.pavement(), here == null ? pavementSlab : here.slab(),
                                        here == null ? lines : here.lines(), edge, kind == Highways.Kind.BRIDGE, rail, dual);
                            }
                            // (the median's barrier stands, as a bridge's railing does)
                            int from = deck + 1 + (step ? 1 : 0)
                                    + (kerb && kind == Highways.Kind.BRIDGE || dual && d < MEDIAN_BARRIER ? 1 : 0);
                            // 8.0: a railing and a barrier are walls that join (they were written as the chunk was
                            // shaped, each a post on its own: a row of bollards down a motorway). This chunk's own
                            // only: every neighbour it could join is inside the region
                            if (dx == 0 && dz == 0 && from > deck + 1 + (step ? 1 : 0) && highways.joinsRails()) {
                                BlockState post = level.getBlockState(cursor.set(bx, from - 1, bz));
                                if (post.is(rail.getBlock())) {
                                    BlockState joined = me.daddychurchill.CityWorld.Support.SupportBlocks
                                            .shapedByNeighbours(post, level, cursor);
                                    if (joined != post && !joined.isAir())
                                        level.setBlock(cursor, joined, 2);
                                }
                            }
                            int to = deck + (kerb ? 4 : 5);
                            // (8.2: in a ruin that is overgrown nobody cuts them back, and they stay)
                            boolean wild = kind != Highways.Kind.TUNNEL && ruin != null && ruin.overgrown(bx, bz);
                            for (int y = from; y <= to; y++) {
                                BlockState there = level.getBlockState(cursor.set(bx, y, bz));
                                if (!there.isAir() && !(wild && treePart(there)) && (kit == null || !kit.owns(there)) && !PoleSigns.owns(there)
                                        && (ruin == null || y > from || !ruin.stays(there, kind, bx, bz)))
                                    level.setBlock(cursor, air, 2);
                            }
                            // and the trees over it, open to the sky: a canopy from beside the road hid it (the
                            // owner's look at a mangrove swamp)
                            if (kind != Highways.Kind.TUNNEL && !wild)
                                for (int y = to + 1; y <= Math.min(ceiling - 1, deck + CANOPY_CLEAR); y++)
                                    if (treePart(level.getBlockState(cursor.set(bx, y, bz))))
                                        level.setBlock(cursor, air, 2);
                        } else if (kind != Highways.Kind.BRIDGE && kind != Highways.Kind.TUBE) {
                            // (a tube holds its own water back: the sea beside it stays sea)
                            // lava level with the deck, right beside it (a lava lake against the kerb): stone
                            if (level.getFluidState(cursor.set(bx, deck, bz)).is(net.minecraft.tags.FluidTags.LAVA))
                                level.setBlock(cursor, stone, 2);
                            for (int y = deck + 1; y <= deck + Highways.SIDE + 2; y++) {
                                var fluid = level.getFluidState(cursor.set(bx, y, bz));
                                if (!fluid.isEmpty())
                                    level.setBlock(cursor, fluid.isSource() ? stone : air, 2);
                            }
                        }
                    }
            }
    }

    /**
     * (8.2) What is left of the highways in a chunk where roads decay, over the finished road: after its own sweep and
     * the railways', which lays the rails of a level crossing ({@link HighwayRuin}).
     */
    private void wearHighways(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        if (RailRuin.road(context, pos.x, pos.z) == null)
            return;
        int reach = highways.halfWidth() + Highways.SIDE + 2;
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ();
        var links = highways.linksTouching(x0 - 16 - reach, z0 - 16 - reach, x0 + 31 + reach, z0 + 31 + reach);
        if (links.isEmpty())
            return;
        HighwayRuin ruin = HighwayRuin.of(context, links, reach, pos.x, pos.z);
        BlockState pavement = highwayPavement(context), pavementSlab = highwaySlab(pavement);
        BlockState lines = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context,
                me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
                context.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1, Material.QUARTZ_BLOCK)).getBlockState();
        DeckKinds deckKinds = deckKinds(context);
        int floor = chunk.getMinBuildHeight(), ceiling = (chunk.getMaxBuildHeight() - 1);
        java.util.List<BlockPos> trees = new java.util.ArrayList<>();
        for (int bx = x0; bx < x0 + 16; bx++)
            for (int bz = z0; bz < z0 + 16; bz++) {
                var near = Highways.nearestDeck(links, bx + 0.5, bz + 0.5, reach);
                if (near == null)
                    continue;
                double deckEdge = near.link().halfAt(near.along()) + 0.5, d = near.distance();
                if (d > deckEdge + 2)
                    continue;
                boolean dual = near.link().dualAt(near.along());
                int deck = deckY(near, floor, ceiling, pavementSlab != null);
                DeckBlocks here = deckKinds == null ? null : deckKinds.at(context, near, bx, bz);
                BlockState line = here == null ? lines : here.lines();
                boolean step = halfStep(near, floor, ceiling, deck, pavementSlab != null), median = dual && d <= Highways.MEDIAN / 2.0;
                ruin.wear(level, bx, bz, near, deck, step, deckEdge,
                        deck + tunnelRoof(d, deckEdge), median, dual && d < MEDIAN_BARRIER,
                        here == null ? pavement : here.pavement(), here == null ? pavementSlab : here.slab(), line, slabOf(line));
                ruin.sprout(level, bx, bz, near, deck, step, deckEdge, median, trees);
            }
        if (!trees.isEmpty())
            RailRuin.road(context, pos.x, pos.z).grow(level, trees);
    }

    /** How high over a highway's deck the trees are cleared away. */
    private static final int CANOPY_CLEAR = 32;

    /** A tree's leaves, wood, vines, roots or fruit: what is cleared from over a highway. */
    private static boolean treePart(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.LOGS)
                || state.is(net.minecraft.world.level.block.Blocks.VINE) || state.is(net.minecraft.world.level.block.Blocks.MANGROVE_ROOTS)
                || state.is(net.minecraft.world.level.block.Blocks.MANGROVE_PROPAGULE) || state.is(net.minecraft.world.level.block.Blocks.BEE_NEST)
                || state.is(net.minecraft.world.level.block.Blocks.COCOA);
    }

    /**
     * Drops a surface structure that would stand on a highway — a village's street turns the pavement to a dirt path,
     * and its houses sit on the road. Underground ones (mineshafts, strongholds) pass beneath and stay.
     */
    private void dropStartsOnHighways(ChunkAccess chunk) {
        for (var entry : java.util.List.copyOf(chunk.getAllStarts().entrySet())) {
            var start = entry.getValue();
            if (!start.isValid() || entry.getKey().step()
                    != net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES)
                continue;
            var whole = start.getBoundingBox();
            if (!works.crosses(whole.minX(), whole.minZ(), whole.maxX(), whole.maxZ(), 2))
                continue;
            for (var piece : start.getPieces()) {
                var box = piece.getBoundingBox();
                if (works.crosses(box.minX(), box.minZ(), box.maxX(), box.maxZ(), 2)) {
                    chunk.setStartForStructure(entry.getKey(),
                            net.minecraft.world.level.levelgen.structure.StructureStart.INVALID_START);
                    me.daddychurchill.CityWorld.CityWorldMod.LOGGER.debug("CityWorld: kept {} off a highway at chunk {}",
                            entry.getKey().getClass().getSimpleName(), chunk.getPos());
                    break;
                }
            }
        }
    }

    /** How deep a road's bed is: air or water this close under the deck (a cave in vanilla's noise) is filled. */
    private static final int ROAD_BED = 4;

    private static void roadBed(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int bz, int deck, BlockState stone) {
        for (int y = deck - 1; y >= deck - ROAD_BED && y > chunk.getMinBuildHeight(); y--) {
            BlockState here = chunk.getBlockState(cursor.set(bx, y, bz));
            if (here.isAir() || !here.getFluidState().isEmpty())
                chunk.setBlockState(cursor, stone, false);
        }
    }

    /** How far under a highway's deck the carvers are kept out: a ravine may pass beneath, not through. */
    private static final int CARVE_GUARD = 16;

    /** How near the centreline a dual carriageway's median carries its barrier: a line a block thick that never breaks. */
    private static final double MEDIAN_BARRIER = 0.75;

    /** One column of a highway's deck: pavement (a dash on the centreline), or the kerb; a slab on it for a half step. */
    private static void drawDeck(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int bz, int deck,
            boolean halfStep, double d, double deckEdge, double along, BlockState pavement, BlockState pavementSlab,
            BlockState lines, BlockState edge, boolean railed, BlockState rail, boolean dual) {
        // 8.0, two carriageways: the median down the middle is kerb, with a barrier along its centre, and each
        // carriageway has a dashed line between its lanes (every Highways.LANE blocks out from the median)
        double medianEdge = Highways.MEDIAN / 2.0;
        boolean median = dual && d <= medianEdge;
        boolean kerb = d > deckEdge || median;
        boolean dash = ((int) (along / 4)) % 2 == 0;
        if (kerb)
            dash = false;
        else if (dual) {
            long lane = Math.round((d - medianEdge) / Highways.LANE);
            double at = medianEdge + lane * Highways.LANE;
            dash = dash && lane >= 1 && at < deckEdge - 1.5 && Math.abs(d - at) < 0.5;
        } else
            dash = dash && d < 0.75;
        railed = railed && !median || median && d < MEDIAN_BARRIER;
        chunk.setBlockState(cursor.set(bx, deck, bz), kerb ? edge : dash && !halfStep ? lines : pavement, false);
        if (halfStep) {
            BlockState lineSlab = dash ? slabOf(lines) : null;
            // the kerb climbs in whole blocks: a wall on a slab floats half a block above it (the owner's screenshot)
            chunk.setBlockState(cursor.set(bx, deck + 1, bz), kerb ? edge
                    : lineSlab != null ? lineSlab : pavementSlab != null ? pavementSlab : pavement, false);
        }
        if (kerb && railed)
            chunk.setBlockState(cursor.set(bx, deck + (halfStep ? 2 : 1), bz), rail, false);
    }

    /**
     * The half step on a highway, so a vehicle that cannot climb a whole block (Immersive Vehicles and most others)
     * can drive it: the surface's own slab where it has one (26.3's concrete, a pack's palette), else cobbled
     * deepslate, the nearest slab in colour to cyan terracotta that every version has, and all but identical to
     * Macaw's asphalt (which has none). Owner's pick, 2026-11-07.
     */
    private static BlockState highwaySlab(BlockState pavement) {
        BlockState own = slabOf(pavement);
        return own != null ? own : net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState();
    }

    /** A column of a highway's deck: its surface, the slab of its half steps and its dashes. */
    private record DeckBlocks(BlockState pavement, BlockState slab, BlockState lines) {}

    /**
     * How far along a highway one sample of the land's biome answers for its road kind ({@link DeckKinds}): the deck
     * changes kind only at a multiple of this along the road, square across the whole of it.
     */
    private static final int DECK_KIND_RUN = 16;

    /**
     * The deck by the highway's road kind (8.0, a world that lays road kinds, {@code worldgen/RoadKinds}): the kind
     * of the {@code highway} tier, {@code outland} district, of the land's biome under the middle of the road at
     * each {@link #DECK_KIND_RUN} blocks along it ({@link RoadKinds#forOpenHighway}). Where that kind names a
     * {@code surface} whose every block has a slab of its own (the half steps are its slab: a block with none would
     * climb on cobbled deepslate, the look the owner turned down), the deck is laid in it, cell by cell for a mix;
     * its {@code lines}, where it names them, are the dashes. A road mod's surface (Macaw's) and a pack's
     * {@code street/surface} palette still come first ({@link #highwayPavement}), and a pack's {@code street/lines}
     * palette before a kind's lines. A pure function of the seed and the plan: the fill and the sweep after the
     * decoration lay a column alike.
     */
    private final class DeckKinds {
        private final boolean lines; // whether a kind's lines may stand in for the world's
        private final java.util.Map<Object, Optional<RoadKinds.Road>> roads = new java.util.HashMap<>();

        DeckKinds(boolean lines) {
            this.lines = lines;
        }

        /** The column's blocks, or null: the world's deck there. */
        DeckBlocks at(CityWorldGenerator context, Highways.Near near, int bx, int bz) {
            Highways.Link link = near.link();
            long run = (long) Math.floor(near.along() / DECK_KIND_RUN);
            RoadKinds.Road road = roads.computeIfAbsent(java.util.List.of(link, run),
                    key -> Optional.ofNullable(deckRoad(context, link, run))).orElse(null);
            if (road == null || road.surface() == null || !slabbedSurface(road.surface()))
                return null;
            Material block = road.surface().at(context.getWorldSeed(), bx, bz);
            BlockState pavement = block.getBlockState();
            return new DeckBlocks(pavement, kindSlab(pavement),
                    lines && road.lines() != null ? road.lines().getBlockState()
                            : me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context,
                                    me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
                                    context.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1, Material.QUARTZ_BLOCK))
                                    .getBlockState());
        }
    }

    /**
     * The road kind of a highway's deck over run {@code run} ({@link #DECK_KIND_RUN} blocks) of its length: by the
     * land's biome under the middle of the road halfway along the run. Null: none fits.
     */
    private static RoadKinds.Road deckRoad(CityWorldGenerator context, Highways.Link link, long run) {
        // a biome's edge wanders: by one sample a run the deck changed kind in patches of 16 blocks where the road
        // ran along it (seed 8675309, a desert's edge). The kind that most of five runs round it (this one, two each
        // side) sample is this run's, and where none is most, this run's own: a stretch shorter than three runs
        // takes its neighbours'
        RoadKinds.Road[] seen = new RoadKinds.Road[2 * DECK_KIND_SPAN + 1];
        for (int k = 0; k < seen.length; k++)
            seen[k] = deckSample(context, link, run + k - DECK_KIND_SPAN);
        RoadKinds.Road own = seen[DECK_KIND_SPAN], best = own;
        int bestCount = 0;
        for (RoadKinds.Road candidate : seen) {
            int count = 0;
            for (RoadKinds.Road other : seen)
                count += java.util.Objects.equals(id(candidate), id(other)) ? 1 : 0;
            if (count > bestCount || count == bestCount && java.util.Objects.equals(id(candidate), id(own))) {
                best = candidate;
                bestCount = count;
            }
        }
        return best;
    }

    /** Runs each side of a run that vote on its deck's kind ({@link #deckRoad}). */
    private static final int DECK_KIND_SPAN = 2;

    private static String id(RoadKinds.Road road) {
        return road == null ? null : road.id();
    }

    /** The road kind of the land's biome under the middle of the road halfway along run {@code run}. */
    private static RoadKinds.Road deckSample(CityWorldGenerator context, Highways.Link link, long run) {
        int last = link.x().length - 1;
        int i = (int) Math.max(0, Math.min(last, Math.round((run * DECK_KIND_RUN + DECK_KIND_RUN / 2.0) / Highways.STEP)));
        var biome = context.landBiomeAt((int) Math.floor(link.x()[i]), (int) Math.floor(link.z()[i]));
        // (of kinds that fit alike, one for the whole road: drawn by its two ends)
        long salt = Double.doubleToLongBits(link.x()[0]) * 31 ^ Double.doubleToLongBits(link.z()[0]) * 17
                ^ Double.doubleToLongBits(link.x()[last]) * 7 ^ Double.doubleToLongBits(link.z()[last]);
        return RoadKinds.forOpenHighway(context, biome, salt);
    }

    /**
     * For the probe ({@code survey:parking}): the road kind a highway's deck takes this far along it and whether it is
     * laid in that kind's surface ("cityworld:highway", "... laid", "... (no slab)"), or null for the world's deck.
     */
    public String deckKindName(CityWorldGenerator context, Highways.Link link, double along) {
        DeckKinds kinds = deckKinds(context);
        if (kinds == null)
            return null;
        RoadKinds.Road road = deckRoad(context, link, (long) Math.floor(along / DECK_KIND_RUN));
        if (road == null)
            return null;
        return road.id() + (road.surface() == null ? "" : slabbedSurface(road.surface()) ? " laid" : " (no slab)");
    }

    /** Whether every block of a surface has a slab of its own (a highway's half steps). */
    private static boolean slabbedSurface(RoadKinds.Surface surface) {
        for (Material m : surface.blocks())
            if (m.getBlock() == null || kindSlab(m.getBlockState()) == null)
                return false;
        return true;
    }

    /** {@link #slabOf} a road kind's block, found once a block (it is asked for every column of a deck). */
    private static BlockState kindSlab(BlockState block) {
        return KIND_SLABS.computeIfAbsent(block.getBlock(), b -> Optional.ofNullable(slabOf(b.defaultBlockState()))).orElse(null);
    }

    private static final java.util.concurrent.ConcurrentHashMap<net.minecraft.world.level.block.Block, Optional<BlockState>> KIND_SLABS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The deck's road kinds for one drawing (8.0), or null: the world lays no kinds (one made before 8.0), or a road
     * mod's surface or a pack's {@code street/surface} palette decides the deck ({@link #highwayPavement}).
     */
    private DeckKinds deckKinds(CityWorldGenerator context) {
        if (!context.roadKinds)
            return null;
        var streetPool = me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_SURFACE;
        if (!me.daddychurchill.CityWorld.Support.Palettes.poolFor(context, streetPool).isEmpty()
                || me.daddychurchill.CityWorld.Support.RoadKit.forWorld(context) != null)
            return null;
        return new DeckKinds(me.daddychurchill.CityWorld.Support.Palettes
                .poolFor(context, me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES).isEmpty());
    }

    /**
     * The slab of a block, found by name ({@code stone_bricks} -> {@code stone_brick_slab}, {@code smooth_stone} ->
     * {@code smooth_stone_slab}, {@code mod:asphalt} -> {@code mod:asphalt_slab}); null when it has none.
     */
    private static BlockState slabOf(BlockState block) {
        var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock());
        String path = key.getPath();
        String[] tries = { path + "_slab", path.endsWith("s") ? path.substring(0, path.length() - 1) + "_slab" : null,
                path.endsWith("_block") ? path.substring(0, path.length() - "_block".length()) + "_slab" : null };
        for (String t : tries) {
            if (t == null)
                continue;
            var id = new net.minecraft.resources.ResourceLocation(key.getNamespace(), t);
            var found = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id);
            if (found.isPresent())
                return found.get().defaultBlockState();
        }
        return null;
    }

    /** The city sites of a vanilla-terrain world (null in any other), for the probe and commands. */
    public CitySites citySites() {
        if (vanillaTerrain() && levelSeedKnown
                && net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer() != null)
            vanillaOverworld();
        return citySites;
    }

    /**
     * Whether the plan puts something built on this chunk. Asks for a plan only inside a city's patch — and just
     * past its edge where a mall may stand ({@link #isSpillLot}).
     */
    private boolean isBuiltLot(CityWorldGenerator context, int chunkX, int chunkZ) {
        if (!citySites.isCityChunk(chunkX, chunkZ))
            return isSpillLot(context, chunkX, chunkZ);
        me.daddychurchill.CityWorld.Plats.PlatLot lot = context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        if (lot == null || lot.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE)
            return false;
        // a shoreline lot left as the natural bank draws nothing, and in a world made with 8.0 or later it is the
        // land's own at every stage: banked to the river, surfaced and planted by vanilla. Levelled as a built lot
        // it stood in the water as a bare square of grass (owner, 2026-12-20)
        return !(madeWith() >= MADE_WITH_ROAD_KINDS
                && lot instanceof me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot bank && bank.isNaturalBank());
    }

    /**
     * Whether this chunk, outside its city's disc, holds a lot that is built all the same: a mall or its car park
     * reaching past the edge ({@code PlatLot.buildsBeyondCity}), on ground the city may carry on under
     * ({@link CitySites#spillSite}). The city's ground is levelled under it and eased around it
     * ({@link #shapeCityGround}), and every stage that asks {@link #isBuiltLot} treats it as the city. The mall's
     * own cheap test comes first, so the ring of a city with no mall near is never planned for this.
     */
    private boolean isSpillLot(CityWorldGenerator context, int chunkX, int chunkZ) {
        if (!me.daddychurchill.CityWorld.Plats.Urban.Mall.couldStandNear(context, chunkX, chunkZ)
                || citySites.spillSite(chunkX, chunkZ) == null)
            return false;
        me.daddychurchill.CityWorld.Plats.PlatLot lot = context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        return lot != null && lot.buildsBeyondCity();
    }

    /**
     * Columns of a chunk whose ground {@link #shapeCityGround} LOWERED, kept from the noise stage to the surface
     * stage. Vanilla's surface rules lay grass and dirt only near where the noise said the surface would be, so a
     * hillside cut back for a city comes out of them as bare stone; {@link #coverCutGround} dresses those columns.
     * A chunk saved between the two stages loses its entry and keeps the bare stone — rare, and only cosmetic.
     */
    private final java.util.concurrent.ConcurrentHashMap<Long, java.util.BitSet> cutColumns =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Brings vanilla's ground to the city: flat at the site's level across the patch, eased back to the natural
     * height across the ring ({@link CitySites#groundAt}). The structure pad run the other way — there the plan
     * bends to a structure, here the land bends to the plan. Never digs below the city's level, which is never
     * below the sea, so it cannot open a pit for water to stand in.
     */
    private void shapeCityGround(CityWorldGenerator context, ChunkAccess chunk, CitySites.Site site) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ(), chunkX = minX >> 4, chunkZ = minZ >> 4;
        // a mall past the edge stands on the city's ground too (never a river chunk: spillSite refuses those)
        boolean cityChunk = citySites.isCityChunk(chunkX, chunkZ) || isSpillLot(context, chunkX, chunkZ);
        boolean riverChunk = citySites.isRiverChunk(chunkX, chunkZ);
        // The river is vanilla's, in the city and out of it (owner, 2026-10-04: "a complete navigable river flows
        // through — and rivers have banks — and in some places are swapped out with docks and moorings"). Nothing
        // is built on a river chunk but a bridge, and its ground is left alone — except a berth dredged in front of
        // a mooring or loading quay, so a boat can reach it.
        if (riverChunk) {
            if (cityChunk) {
                // a bridge: the land above its deck cleared, or the deck runs into the bank's hill
                if (isBuiltLot(context, chunkX, chunkZ))
                    clearAbove(chunk, site.level());
                else
                    easeRiverLand(context, chunk, site, chunkX, chunkZ);
                dredgeBerths(context, chunk);
            }
            // a terrain mod pours its rivers in at a later stage that a city's whole patch skips, its blend ring too
            // (on Terrarium's Earth, the end of the carvers): the river is poured here instead, to the mod's own
            // surface, in the city and in the ring, where a river chunk's ground is the land's own
            if (cityWater != null)
                pourRiver(chunk, cityWater);
            // and where the city stands high over the water, a retaining wall along it
            // (under a street's bridge too, where its end meets the city: the bridge's abutment)
            // (and where it stands only a little over it, a plain quay edge: cities.riverQuays)
            if (madeWith() >= MADE_WITH_ROAD_KINDS && (citiesConfig().riverWalls() > 0 || citiesConfig().riverQuays() > 0)) {
                boolean built = cityChunk && isBuiltLot(context, chunkX, chunkZ);
                boolean bridge = built && context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ)
                        instanceof me.daddychurchill.CityWorld.Plats.RoadLot;
                if (!built || bridge)
                    wallRiverside(context, chunk, site, chunkX, chunkZ, citiesConfig().riverQuays(),
                            citiesConfig().riverWalls(), bridge);
            }
            return;
        }
        int[] targets = new int[256];
        int[] tops = new int[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                tops[x << 4 | z] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        boolean[][] riverBeside = new boolean[3][3];
        boolean bank = false;
        // (a world made with 8.0 or later banks every unbuilt chunk near a river chunk, city or ring, further down)
        boolean banked = madeWith() >= MADE_WITH_ROAD_KINDS;
        boolean open = !(cityChunk && isBuiltLot(context, chunkX, chunkZ));
        if (cityChunk && open && !banked)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if ((dx != 0 || dz != 0) && citySites.isChannelChunk(chunkX + dx, chunkZ + dz)) {
                        riverBeside[dx + 1][dz + 1] = true;
                        bank = true;
                    }
        if (cityChunk && !bank) {
            // the city's ground, built on or not: flat at the city's level. Left unlevelled, a city in hills had
            // hill-high pillars among its streets and square pits where it built (owner, 2026-10-04).
            java.util.Arrays.fill(targets, site.level());
        } else if (cityChunk) {
            // a river bank left to nature: its natural ground at the river's edge, eased to the city's level over
            // BANK_EASE blocks inland. Keeping all of it stood a hill-high stone tower among flattened streets
            // where the bank was a hill (owner, 2026-10-04, "the big chunk").
            // ...and at its edges with the rest of the city, the city's level, or the bank stands a cliff above it
            boolean[][] cityBeside = new boolean[3][3];
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    cityBeside[dx + 1][dz + 1] = (dx != 0 || dz != 0) && !riverBeside[dx + 1][dz + 1]
                            && citySites.isCityChunk(chunkX + dx, chunkZ + dz);
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    int top = tops[x << 4 | z];
                    if (chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) > top) {
                        targets[x << 4 | z] = top; // the river's own water reaches into the bank: left alone
                        continue;
                    }
                    double t = Math.min(1.0, (edgeDistance(riverBeside, x, z) - 1) / (double) BANK_EASE);
                    double natural = 1.0 - t * t * (3.0 - 2.0 * t);
                    double c = Math.min(1.0, (edgeDistance(cityBeside, x, z) - 1) / (double) RIVER_EASE);
                    natural *= c * c * (3.0 - 2.0 * c);
                    targets[x << 4 | z] = site.level() + (int) Math.round((top - site.level()) * natural);
                }
        } else {
            // the ring: eased from the city's level back to the hills — but never at the river, which keeps its
            // natural banks outside the city (owner: "we kind of want the river bit left alone")
            int[] riverX = new int[RIVER_GRID * RIVER_GRID], riverZ = new int[RIVER_GRID * RIVER_GRID];
            int riverSamples = 0;
            for (int gx = 0; gx < RIVER_GRID; gx++)
                for (int gz = 0; gz < RIVER_GRID; gz++) {
                    int sx = minX - BANK + gx * RIVER_STEP, sz = minZ - BANK + gz * RIVER_STEP;
                    if (citySites.isRiverColumn(sx, sz)) {
                        riverX[riverSamples] = sx;
                        riverZ[riverSamples] = sz;
                        riverSamples++;
                    }
                }
            // ...and eased to a mall that stands past the edge as it is to the disc: the chunks of one near enough
            // to change this one's ground
            int spillReach = (CitySites.SPILL_REACH + 15) >> 4, spills = 0;
            int[] spillX = null, spillZ = null;
            for (int dx = -spillReach; dx <= spillReach; dx++)
                for (int dz = -spillReach; dz <= spillReach; dz++)
                    if ((dx != 0 || dz != 0) && (isSpillLot(context, chunkX + dx, chunkZ + dz)
                            || citySites.isClosedNotch(chunkX + dx, chunkZ + dz))) {
                        if (spillX == null) {
                            spillX = new int[(2 * spillReach + 1) * (2 * spillReach + 1)];
                            spillZ = new int[spillX.length];
                        }
                        spillX[spills] = (chunkX + dx) << 4;
                        spillZ[spills++] = (chunkZ + dz) << 4;
                    }
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    int top = tops[x << 4 | z];
                    int target = citySites.groundAt(site, minX + x, minZ + z, top);
                    if (spills > 0) {
                        double nearest = Double.MAX_VALUE;
                        for (int i = 0; i < spills; i++) {
                            int gapX = Math.max(0, Math.max(spillX[i] - (minX + x), minX + x - (spillX[i] + 15)));
                            int gapZ = Math.max(0, Math.max(spillZ[i] - (minZ + z), minZ + z - (spillZ[i] + 15)));
                            nearest = Math.min(nearest, Math.sqrt((double) gapX * gapX + (double) gapZ * gapZ));
                        }
                        int beside = citySites.groundBeside(site, nearest, minX + x, minZ + z, top);
                        if (Math.abs(beside - site.level()) < Math.abs(target - site.level()))
                            target = beside; // whichever of the two holds the ground nearer the city's level
                    }
                    if (riverSamples > 0) {
                        long nearest = Long.MAX_VALUE;
                        for (int i = 0; i < riverSamples; i++) {
                            long ddx = minX + x - riverX[i], ddz = minZ + z - riverZ[i];
                            nearest = Math.min(nearest, ddx * ddx + ddz * ddz);
                        }
                        double d = Math.sqrt(nearest);
                        if (d < BANK) {
                            double t = d / BANK, eased = t * t * (3.0 - 2.0 * t);
                            target = top + (int) Math.round((target - top) * eased);
                        }
                    }
                    targets[x << 4 | z] = target;
                }
        }
        if (banked && open)
            bankToRivers(context, chunk, chunkX, chunkZ, tops, targets);
        BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        java.util.BitSet cut = null;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = tops[x << 4 | z], target = targets[x << 4 | z];
                if (target > top) {
                    for (int y = top + 1; y <= target; y++)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), stone, false);
                } else if (target < top) {
                    int sky = Math.max(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                    for (int y = sky; y > target; y--)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), air, false);
                    if (cut == null)
                        cut = new java.util.BitSet(256);
                    cut.set(x << 4 | z);
                }
            }
        if (cut != null)
            cutColumns.put(ChunkPos.asLong(chunkX, chunkZ), cut);
        // open ground keeps the water that stands on it beside a river, and the ring keeps its river's banks: where
        // either lies under the edge of a built lot, the same wall or quay edge as a river chunk has
        if (banked && open && (citiesConfig().riverWalls() > 0 || citiesConfig().riverQuays() > 0))
            wallRiverside(context, chunk, site, chunkX, chunkZ, citiesConfig().riverQuays(), citiesConfig().riverWalls(),
                    false);
    }

    /**
     * A retaining wall along a river chunk's edge with the city, where the city's ground stands {@code least} blocks
     * or more above the river's bank or water there: the river is left as vanilla made it, the city beside it is flat at its own level,
     * and where the two meet at a chunk's edge the drop was a sheer face of bare rock, 36 blocks of it under one city
     * (owner, 2026-12-17: "extreme carving! ... curious if we can improve the look"; his pick: a retaining wall).
     * Stone brick, in the river chunk's own edge column, from the bank or the river's bed up to a coping a block and a
     * half over the city's ground, with a buttress every {@link #BUTTRESS_EVERY} blocks where it is tall. Only beside
     * a built lot, which is flat to its edge: open ground is a bank, and eases down to the water by itself.
     *
     * <p>A drop of {@code quay} blocks or more that is less than {@code wall} has a plain quay edge instead: the same
     * brick to the city's ground and no higher, no coping and no buttress (owner, 2026-12-20, of a car park two
     * blocks over its river with a face of bare earth: "when there IS something in the chunk can we pretty up the
     * exposed edge?"). Not beside a promenade or a mooring, which has a quay wall of its own. Either number 0: none
     * of that kind. Called for any chunk that is not built: a river chunk, open ground, the ring.
     */
    private void wallRiverside(CityWorldGenerator context, ChunkAccess chunk, CitySites.Site site, int chunkX, int chunkZ,
            int quay, int wall, boolean underBridge) {
        int minX = chunkX << 4, minZ = chunkZ << 4, level = site.level(), floor = chunk.getMinBuildHeight();
        if (level + 3 >= chunk.getMaxBuildHeight())
            return;
        net.minecraft.world.level.chunk.CarvingMask carving = chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto
                ? proto.getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR) : null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState coping = net.minecraft.world.level.block.Blocks.STONE_BRICK_SLAB.defaultBlockState();
        int mossTo = citySites.seaLevel() + 2;
        for (int side = 0; side < 4; side++) {
            int dx = side == 0 ? 1 : side == 2 ? -1 : 0, dz = side == 1 ? 1 : side == 3 ? -1 : 0;
            if (!retainsItsEdge(context, chunkX + dx, chunkZ + dz))
                continue;
            // a mooring or a loading quay keeps its open side: boats come to it ({north, south, west, east})
            boolean ownQuay = false;
            if (context.getPlatMap(chunkX + dx, chunkZ + dz).getMapLot(chunkX + dx, chunkZ + dz)
                    instanceof me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot shore) {
                int facing = dz > 0 ? 0 : dz < 0 ? 1 : dx > 0 ? 2 : 3;
                if (shore.berthsOn(facing))
                    continue;
                ownQuay = shore.wallsSide(facing);
            }
            BlockState cap = net.minecraft.world.level.block.Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(
                    net.minecraft.world.level.block.StairBlock.FACING, dx > 0 ? net.minecraft.core.Direction.EAST
                            : dx < 0 ? net.minecraft.core.Direction.WEST
                            : dz > 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
            for (int u = 0; u < 16; u++) {
                // the column against the city, and the one before it for a buttress
                int x = dx > 0 ? 15 : dx < 0 ? 0 : u, z = dz > 0 ? 15 : dz < 0 ? 0 : u;
                int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                // the drop that is seen: to the bank, or to the water over the river's bed
                int drop = level - Math.max(ground, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                boolean tall = wall > 0 && drop >= wall;
                if (!tall && (quay <= 0 || drop < quay || ownQuay))
                    continue;
                int from = Math.max(floor + 1, ground + 1);
                // under a bridge the wall stops below its deck (the lot draws that after), and has no coping;
                // a quay edge stops at the city's ground
                for (int y = from; y <= (underBridge ? level - 1 : tall ? level + 1 : level); y++)
                    chunk.setBlockState(cursor.set(minX + x, y, minZ + z), wallBrick(minX + x, y, minZ + z, mossTo), false);
                if (tall && !underBridge)
                    chunk.setBlockState(cursor.set(minX + x, level + 2, minZ + z), coping, false);
                if (carving != null)
                    for (int y = Math.max(floor, ground - 4); y <= level + 2; y++)
                        carving.set(x, y, z);
                if (!tall || drop < BUTTRESS_FROM || Math.floorMod(dx != 0 ? minZ + z : minX + x, BUTTRESS_EVERY) != 2)
                    continue;
                int bx = x - dx, bz = z - dz;
                int foot = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, bx, bz);
                if (level - Math.max(foot, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz)) < BUTTRESS_FROM)
                    continue;
                for (int y = Math.max(floor + 1, foot + 1); y <= level - 2; y++)
                    chunk.setBlockState(cursor.set(minX + bx, y, minZ + bz), wallBrick(minX + bx, y, minZ + bz, mossTo), false);
                chunk.setBlockState(cursor.set(minX + bx, level - 1, minZ + bz), cap, false);
                if (carving != null)
                    for (int y = Math.max(floor, foot - 4); y <= level - 1; y++)
                        carving.set(bx, y, bz);
            }
        }
    }

    /** A river wall is buttressed where it is this tall, every so many blocks along it. */
    private static final int BUTTRESS_FROM = 6, BUTTRESS_EVERY = 5;

    /** A river wall's brick: mossy as often as not near the water, now and then cracked. By place, not by chance. */
    private static BlockState wallBrick(int x, int y, int z, int mossTo) {
        long h = (x * 73428767L) ^ (y * 912931L) ^ (z * 42317861L);
        h ^= h >>> 13;
        h *= 0x9E3779B97F4A7C15L;
        int roll = (int) ((h >>> 40) % 12);
        if (y <= mossTo && roll < 6)
            return net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        return (roll == 11 ? net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS
                : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState();
    }

    /**
     * Whether a chunk is city ground that is flat at the city's level right to its edge with a river chunk: a built
     * lot. Open ground is a bank and comes down to the river by itself ({@link #bankToRivers}).
     */
    private boolean retainsItsEdge(CityWorldGenerator context, int chunkX, int chunkZ) {
        return citySites.isCityChunk(chunkX, chunkZ) && !citySites.isRiverChunk(chunkX, chunkZ)
                && isBuiltLot(context, chunkX, chunkZ);
    }

    /**
     * Open ground near a river chunk comes down (or up) to the land's own height at the river chunk's edge, in a
     * world made with 8.0 or later: the river chunk is left as vanilla made it, and ground brought to the city's level
     * beside it stood over it as a chunk-square cliff, wherever the two were not both city (owner, 2026-12-18: "flat
     * faced cliffs next to city - no city there - but they still carve a chunk out"). By column, from the distance to
     * the nearest river chunk within two chunks: the land's own height beside it, the chunk's target past
     * {@link #BANK_EASE} blocks (as many more as the difference is tall, up to 32), and the target always at an edge
     * with a built lot, which is flat. Water standing on it is banked the same way, its bed rising to the shore.
     */
    private void bankToRivers(CityWorldGenerator context, ChunkAccess chunk, int chunkX, int chunkZ, int[] tops, int[] targets) {
        int rivers = 0, builts = 0;
        int[] riverX = new int[24], riverZ = new int[24], builtX = new int[24], builtZ = new int[24];
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if ((dx != 0 || dz != 0) && citySites.isRiverChunk(chunkX + dx, chunkZ + dz)) {
                    riverX[rivers] = dx << 4;
                    riverZ[rivers++] = dz << 4;
                }
        if (rivers == 0)
            return;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if ((dx != 0 || dz != 0) && !citySites.isRiverChunk(chunkX + dx, chunkZ + dz)
                        && isBuiltLot(context, chunkX + dx, chunkZ + dz)) {
                    builtX[builts] = dx << 4;
                    builtZ[builts++] = dz << 4;
                }
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = tops[x << 4 | z], target = targets[x << 4 | z];
                if (top == target)
                    continue;
                double ease = Math.max(BANK_EASE, Math.min(32, Math.abs(top - target)));
                double t = Math.min(1.0, (gap(riverX, riverZ, rivers, x, z) - 1) / ease);
                double natural = 1.0 - t * t * (3.0 - 2.0 * t);
                if (natural <= 0)
                    continue;
                if (builts > 0) {
                    double c = Math.max(0.0, Math.min(1.0, (gap(builtX, builtZ, builts, x, z) - 1) / RIVER_EASE));
                    natural *= c * c * (3.0 - 2.0 * c);
                }
                if (top > target && chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) > top) {
                    targets[x << 4 | z] = top; // water standing over the city's level: left
                    continue;
                }
                // (water below the city's level is banked as the land is: its bed comes up with the distance, so the
                // water shallows and ends on a slope. Left whole to the end of the bank's reach, it met the ground
                // filled in beyond as a straight wall of earth a chunk long; owner, 2026-12-20)
                targets[x << 4 | z] = target + (int) Math.round((top - target) * natural);
            }
    }

    /** Blocks from a column of this chunk to the nearest of some chunks (their corners, relative to this chunk's). */
    private static double gap(int[] cornerX, int[] cornerZ, int count, int x, int z) {
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            int gapX = Math.max(0, Math.max(cornerX[i] - x, x - (cornerX[i] + 15)));
            int gapZ = Math.max(0, Math.max(cornerZ[i] - z, z - (cornerZ[i] + 15)));
            nearest = Math.min(nearest, Math.sqrt((double) gapX * gapX + (double) gapZ * gapZ));
        }
        return nearest;
    }

    /** How far a bank eases from its natural height at the river's edge to the city's level inland. */
    private static final int BANK_EASE = 12;
    /** How far a river chunk's land eases toward the city's level from a city edge, and how much water it keeps clear of. */
    private static final int RIVER_EASE = 8, WATER_MARGIN = 3;

    /** Blocks from a column to the nearest edge (or corner) this chunk shares with a flagged neighbour; huge if none. */
    private static int edgeDistance(boolean[][] beside, int x, int z) {
        int nearest = Integer.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (beside[dx + 1][dz + 1]) {
                    int gapX = dx < 0 ? x + 1 : dx > 0 ? 16 - x : 0, gapZ = dz < 0 ? z + 1 : dz > 0 ? 16 - z : 0;
                    nearest = Math.min(nearest, Math.max(gapX, gapZ));
                }
        return nearest;
    }

    /**
     * A river chunk's land, where it meets the city: eased toward the city's level near the edge it shares with
     * city ground, so a hill on the bank is not a sheer wall above the flattened streets (owner, 2026-10-04) — but
     * never the water, nor the land within {@link #WATER_MARGIN} of it: the river and its own edge stay vanilla's.
     */
    private void easeRiverLand(CityWorldGenerator context, ChunkAccess chunk, CitySites.Site site, int chunkX, int chunkZ) {
        boolean[][] cityBeside = new boolean[3][3];
        boolean any = false;
        // (8.0: toward what is built only; open ground beside the river comes down to the river: bankToRivers)
        boolean banked = madeWith() >= MADE_WITH_ROAD_KINDS;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if ((dx != 0 || dz != 0) && citySites.isCityChunk(chunkX + dx, chunkZ + dz)
                        && !citySites.isRiverChunk(chunkX + dx, chunkZ + dz)
                        && (!banked || isBuiltLot(context, chunkX + dx, chunkZ + dz))) {
                    cityBeside[dx + 1][dz + 1] = true;
                    any = true;
                }
        if (!any)
            return;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        int[] tops = new int[256];
        boolean[] water = new boolean[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                tops[x << 4 | z] = ground;
                water[x << 4 | z] = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) > ground;
            }
        BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        java.util.BitSet cut = null;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                if (water[x << 4 | z])
                    continue;
                int dWater = WATER_MARGIN + 1;
                for (int ax = Math.max(0, x - WATER_MARGIN); ax <= Math.min(15, x + WATER_MARGIN); ax++)
                    for (int az = Math.max(0, z - WATER_MARGIN); az <= Math.min(15, z + WATER_MARGIN); az++)
                        if (water[ax << 4 | az])
                            dWater = Math.min(dWater, Math.max(Math.abs(ax - x), Math.abs(az - z)));
                double t = Math.min(1.0, (edgeDistance(cityBeside, x, z) - 1) / (double) RIVER_EASE);
                double toCity = (1.0 - t * t * (3.0 - 2.0 * t)) * Math.min(1.0, (dWater - 1) / (double) WATER_MARGIN);
                int top = tops[x << 4 | z];
                int target = top + (int) Math.round((site.level() - top) * toCity);
                if (target > top) {
                    for (int y = top + 1; y <= target; y++)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), stone, false);
                } else if (target < top) {
                    int sky = Math.max(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                    for (int y = sky; y > target; y--)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), air, false);
                    if (cut == null)
                        cut = new java.util.BitSet(256);
                    cut.set(x << 4 | z);
                }
            }
        if (cut != null)
            cutColumns.put(ChunkPos.asLong(chunkX, chunkZ), cut);
    }

    /** Everything above {@code level} in a chunk's land columns, to air; water and what is under it untouched. */
    private static void clearAbove(ChunkAccess chunk, int level) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int sky = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                for (int y = sky; y > level; y--) {
                    cursor.set(minX + x, y, minZ + z);
                    if (chunk.getBlockState(cursor).getFluidState().isEmpty())
                        chunk.setBlockState(cursor, air, false);
                }
            }
    }

    /** How far city ground left to nature eases from a built neighbour's level back to its own. */
    private static final int APRON = 12;

    /**
     * A river chunk beside a mooring or loading quay: the bank between the quay and the water dredged to the
     * river's depth, row by row out from the quay until the row meets water (or {@link #BERTH_REACH} blocks), so the
     * quay's slip opens onto the river and not onto a lawn.
     */
    /**
     * Water from the ground up to a terrain mod's water surface, in every column of the chunk under one of its lakes
     * or rivers (the first y that is not water, {@link CitySites.Water#surface}): only into air, so a bridge's
     * pier or a quay already there stands in the river.
     */
    private static void pourRiver(ChunkAccess chunk, CitySites.Water water) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        net.minecraft.world.level.block.state.BlockState fluid = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int surface = water.surface(minX + x, minZ + z);
                if (surface == Integer.MIN_VALUE)
                    continue;
                int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                for (int y = ground + 1; y < surface; y++) {
                    at.set(minX + x, y, minZ + z);
                    if (chunk.getBlockState(at).isAir())
                        chunk.setBlockState(at, fluid, false);
                }
            }
    }

    private void dredgeBerths(CityWorldGenerator context, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ(), chunkX = minX >> 4, chunkZ = minZ >> 4;
        int top = citySites.seaLevel() - 1;
        int bed = top - me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot.BED_DEPTH;
        BlockState water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockState gravel = net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // {neighbour dx, dz, the neighbour's side that faces this chunk}; sides are north, south, west, east
        int[][] around = { { 0, -1, 1 }, { 0, 1, 0 }, { -1, 0, 3 }, { 1, 0, 2 } };
        for (int[] a : around) {
            int nx = chunkX + a[0], nz = chunkZ + a[1];
            if (!(context.getPlatMap(nx, nz).getMapLot(nx, nz) instanceof me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot quay)
                    || !quay.berthsOn(a[2]))
                continue;
            for (int u = 2; u <= 13; u++)
                for (int v = 0; v < BERTH_REACH; v++) {
                    // v counts away from the quay's edge, into this chunk
                    int x = a[0] == 0 ? u : a[0] < 0 ? v : 15 - v;
                    int z = a[1] == 0 ? u : a[1] < 0 ? v : 15 - v;
                    int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                    int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    if (surface > ground && ground < top)
                        break; // reached the river
                    for (int y = Math.max(surface, ground); y > top; y--)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), air, false);
                    for (int y = top; y > bed; y--)
                        chunk.setBlockState(cursor.set(minX + x, y, minZ + z), water, false);
                    chunk.setBlockState(cursor.set(minX + x, bed, minZ + z), gravel, false);
                }
        }
    }

    private static final int BERTH_REACH = 12;

    /** How far from a river its bank climbs to the city's level, and how the river is sampled for it. */
    private static final int BANK = 16, RIVER_STEP = 4, RIVER_GRID = (16 + 2 * BANK) / RIVER_STEP;

    /** The biome's own ground on the columns {@link #shapeCityGround} cut and vanilla's surface rules left as rock. */
    private void coverCutGround(ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        java.util.BitSet cut = cutColumns.remove(ChunkPos.asLong(minX >> 4, minZ >> 4));
        if (cut == null)
            return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = cut.nextSetBit(0); i >= 0; i = cut.nextSetBit(i + 1)) {
            int x = i >> 4, z = i & 15;
            int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (!chunk.getBlockState(cursor.set(minX + x, top, minZ + z)).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD))
                continue; // the rules reached it after all
            Holder<Biome> biome = chunk.getNoiseBiome((minX + x) >> 2, top >> 2, (minZ + z) >> 2);
            net.minecraft.resources.ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
            // null from either means "nothing special": grass on dirt, as most of the overworld is
            Material top1 = me.daddychurchill.CityWorld.Support.BiomeSurface.surface(biome, key);
            Material under1 = me.daddychurchill.CityWorld.Support.BiomeSurface.subsurface(biome, key);
            BlockState surface = (top1 != null ? top1 : Material.GRASS_BLOCK).getBlockState();
            BlockState under = (under1 != null ? under1 : Material.DIRT).getBlockState();
            chunk.setBlockState(cursor.set(minX + x, top, minZ + z), surface, false);
            for (int y = top - 1; y >= top - 3; y--)
                if (chunk.getBlockState(cursor.set(minX + x, y, minZ + z)).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD))
                    chunk.setBlockState(cursor, under, false);
        }
    }

    /**
     * Whether a vanilla structure (in practice an end city) has a piece over this End chunk. CityWorld then draws
     * nothing here and vanilla decorates it, so the two are never built through each other.
     *
     * <p>The planner cannot know: end cities are placed from the structure manager, which exists per chunk at
     * generation and not when a platmap is planned. Measured 2026-09-17, 2 of 7 located end cities started inside
     * a CityWorld lot (a store, a road). The plan still says "road" for such a chunk; the street simply stops at
     * the end city's foot, which is how a city that grew around one would look anyway.
     */
    private boolean endStructureHere(StructureManager structureManager, ChunkAccess chunk) {
        if (!isEnd())
            return false;
        try {
            ChunkPos pos = chunk.getPos();
            for (var start : structureManager.startsForStructure(pos, structure -> true))
                for (var piece : start.getPieces()) {
                    var box = piece.getBoundingBox();
                    if (box.maxX() >= pos.getMinBlockX() && box.minX() <= pos.getMaxBlockX()
                            && box.maxZ() >= pos.getMinBlockZ() && box.minZ() <= pos.getMaxBlockZ())
                        return true;
                }
        } catch (Throwable t) {
            // never let a structure lookup break chunk generation
        }
        return false;
    }

    /** CityWorld's half of {@link #fillFromNoise}: plan the chunk's lot and let it draw. */
    private void buildCity(StructureManager structureManager, ChunkAccess chunk) {
        CityWorldGenerator context = context(chunk);
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        InitialBlocks blocks = new InitialBlocks(context, chunk, chunkX, chunkZ);

        // Fetch (or plan) the city block this chunk belongs to, then let it drive. The platmap
        // routes to whichever lot owns this chunk, and the lot calls the shape provider itself —
        // so terrain and city come from one path rather than two.
        PlatMap platmap = context.getPlatMap(chunkX, chunkZ);

        // Smooth the PLANNED ground under any surface structure BEFORE terrain is drawn from it.
        // Order is the whole fix: the previous pad ran after this line and rewrote blocks, leaving the
        // planned heights untouched, so decoration later painted a surface at the old level over a void.
        // The missing half of vanilla's beard_thin contract: bend the planned ground to each piece.
        // Measured 745/745 columns seated exactly, 0 buried; with it off, 70.4% and 32.4%. PAD_ENABLED.
        if (PAD_ENABLED)
            padPlanForStructures(context, structureManager, chunk, platmap);
        // A reserved site (CityWorldAPI.reserveSite) levels its core after any structure has had its say.
        levelReservedSite(context, chunk, platmap);

        platmap.generateChunk(blocks, IGNORE_BIOMES);

        // Make room for any structure that expects the terrain to get out of its way. Vanilla does this
        // in the same pass, via the Beardifier density function — see carveForStructures.
        //
        // A BURIED structure needs terrain removed (a cavern); that is carveForStructures, and it is
        // correct because it only ever deletes blocks that the plan already considers underground.
        //
        // ⚠ The SURFACE half — padForSurfaceStructures — is DISABLED, and deliberately not called.
        // It rewrote blocks at this stage while AbstractCachedYs.blockYs (a final double[][] with no
        // mutator) kept the ORIGINAL planned heights. Decoration then painted grass, snow and biome
        // ground at those planned heights, so wherever the pad had shaved the ground away it laid a
        // floating lid over a void: measured at 28.5% of columns in one village's footprint, with
        // cavities up to 20 blocks tall (2026-09-21). Everything downstream of the plan — the surface
        // pass, getMaxYWithin, foundations, flood, the mine loops — trusts those cached heights, so
        // rewriting blocks behind their back desynchronises the world from its own plan.
        //
        // The rework is to smooth the PLAN: adjust the cached heights before terrain is drawn (and
        // recompute the min/max/average they derive), so terrain, surface and every other consumer
        // follow one agreed ground level. See padForSurfaceStructures for the parts worth keeping.
        carveForStructures(context, structureManager, chunk);
    }

    /**
     * Clears terrain out of the way of structures whose {@code terrain_adaptation} is a <em>beard</em>.
     *
     * <p><b>This is CityWorld's stand-in for vanilla's {@code Beardifier}, and without it ancient cities
     * generate buried.</b> Vanilla feeds {@code Beardifier.forStructuresInChunk} into the density
     * function that shapes terrain, so the ground is pushed away from a structure before a single block
     * is placed. CityWorld's terrain is not density-based — the ported shaper writes blocks directly —
     * so there is nothing to feed, and the structure ends up stamped into solid rock.
     *
     * <p>Which structures need it is exactly the {@code terrain_adaptation} field, and only the beards
     * carve:
     * <ul>
     *   <li>{@code stronghold} is {@code bury} — vanilla piles terrain <em>onto</em> it, and it already
     *       generates correctly here. Carving would be wrong.
     *   <li>{@code trial_chambers} is {@code encapsulate}, and likewise already correct.
     *   <li>{@code ancient_city} is {@code beard_box} — the one that was broken.
     * </ul>
     *
     * <p>Carving the piece's own bounding box is a fair stand-in: for {@code BEARD_BOX}, vanilla's
     * vertical offset is zero anywhere inside the box, so the beard is at full strength throughout it
     * and the 12-block kernel only softens the edges. We lose the soft edge, not the cavern.
     */
    private void carveForStructures(CityWorldGenerator context, StructureManager structureManager,
            ChunkAccess chunk) {
        try {
            int halo = Math.max(0, context.getSettings().caves.structureCarveHalo());
            int haloUp = Math.max(0, context.getSettings().caves.structureCarveHaloUp());
            ChunkPos pos = chunk.getPos();
            // Bearded structures, plus anything a datapack asks a cavern for (#cityworld:carve_cavern — bastions,
            // whose fixed start at y 33 buries them under a full-height city).
            var cavern = structureManager.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(CARVE_CAVERN);
            List<net.minecraft.world.level.levelgen.structure.StructureStart> starts =
                    structureManager.startsForStructure(pos, structure -> carvesTerrain(structure)
                            || cavern.map(set -> set.stream().anyMatch(h -> h.value() == structure)).orElse(false));
            if (starts.isEmpty())
                return;

            // ⚠ A cavern is right for something BURIED and catastrophic for something standing on the
            // ground. Vanilla never digs a pit: it runs Beardifier during noise generation, which SHAPES
            // terrain around a structure. We have no Beardifier — CityWorld lays its own terrain — so we
            // emulate by deleting, and deleting a surface structure's box plus a 10-block halo open-casts
            // a square quarry around it. BEARD_THIN is what vanilla villages, outposts and pillager towers
            // use, and Cataclysm's desert_site/abandoned_* too, so this disfigured every surface structure
            // anyone enabled. Owner, 2026-09-21: "to a non-tech regular player it reads as a chunk error".
            //
            // So carve only for a start that is genuinely underground — its whole box at or below the
            // natural ground at its own centre — or one a datapack explicitly asked a cavern for. That
            // keeps ancient cities, Cataclysm's ancient_factory (y -30) and tagged bastions carving,
            // and leaves anything standing on the surface to sit on the land as vanilla intends.
            // Ground comes from the shaper that laid the terrain, so it cannot disagree with it.
            starts = starts.stream().filter(start -> {
                if (cavern.map(set -> set.stream().anyMatch(h -> h.value() == start.getStructure())).orElse(false))
                    return true;
                var box = start.getBoundingBox();
                return box.maxY() <= context.shapeProvider.findBlockY(context,
                        (box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2);
            }).toList();
            if (starts.isEmpty())
                return;

            int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();

            // ⚠ A CAVERN-TAGGED STRUCTURE THAT IS NOT BURIED MUST NOT BE DUG OUT FROM UNDER.
            // The tag exists for something entombed -- a bastion sits at a fixed y 33 under a
            // full-height city -- and for those, deleting the whole box is exactly right. Cataclysm's
            // acropolis is tagged too, but it FLOATS: it wanted a clear rather than a fill (bearding
            // it built a column of strata up into it). Carving its box took the seabed with it,
            // because its pillars reach down through the water. Measured on the owner's save
            // 2026-09-23, x 2889 under the structure: ground at y47..y62 against y64 just outside it,
            // void from y35 up to y64, and the pit flooded -- "something is happening to ground for
            // the acropolipse, holes in the water".
            //
            // So: carve a buried start's box entirely, a standing one's only ABOVE natural ground.
            // Same principle as the pad's waterline clamp -- do not dig pits.
            java.util.Set<net.minecraft.world.level.levelgen.structure.StructureStart> buried =
                    java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (net.minecraft.world.level.levelgen.structure.StructureStart start : starts) {
                var whole = start.getBoundingBox();
                if (whole.maxY() <= context.shapeProvider.findBlockY(context,
                        (whole.minX() + whole.maxX()) / 2, (whole.minZ() + whole.maxZ()) / 2))
                    buried.add(start);
            }

            for (int pass = 0; pass < 2; pass++) {
                boolean keepGround = pass == 1;   // pass 0: buried, dig freely. pass 1: standing.
                // Only the piece boxes whose *halo* reaches this chunk matter.
                List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new java.util.ArrayList<>();
                for (net.minecraft.world.level.levelgen.structure.StructureStart start : starts) {
                    if (buried.contains(start) == keepGround)
                        continue;
                    for (net.minecraft.world.level.levelgen.structure.StructurePiece piece : start.getPieces()) {
                        net.minecraft.world.level.levelgen.structure.BoundingBox box = piece.getBoundingBox();
                        if (box.maxX() + halo < minX || box.minX() - halo > minX + 15
                                || box.maxZ() + halo < minZ || box.minZ() - halo > minZ + 15)
                            continue;
                        boxes.add(box);
                    }
                }
                if (boxes.isEmpty())
                    continue;
                // ⚠ NO HALO AROUND A STANDING STRUCTURE. The halo exists to make a buried
                // structure's cavern look like a cave rather than a box -- 10 blocks of ragged,
                // noise-driven wall. Around something that stands in the open it just eats the
                // landscape: the acropolis's pillars sit against a hillside and the halo chewed 10
                // blocks into it, which the owner saw as "acropalips it cutting hills nearby again".
                // Carve the pieces' own boxes and nothing more.
                int useHalo = keepGround ? 0 : halo;
                int useHaloUp = keepGround ? 0 : haloUp;

                net.minecraft.world.level.block.state.BlockState air =
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                net.minecraft.core.BlockPos.MutableBlockPos cursor = new net.minecraft.core.BlockPos.MutableBlockPos();
                me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator noise = carveNoise();
                List<net.minecraft.world.level.levelgen.structure.BoundingBox> column = new java.util.ArrayList<>();

                for (int x = minX; x <= minX + 15; x++)
                    for (int z = minZ; z <= minZ + 15; z++) {
                        // ⚠ NARROW TO THIS COLUMN BEFORE WALKING Y, and take the Y range from the
                        // boxes that survive. outsideness() is O(boxes) per BLOCK, so the old shape --
                        // every column x every level of the whole structure's Y span x every piece --
                        // is cubic in a big jigsaw. Cataclysm's acropolis spans ~85 levels with a large
                        // piece count, on every chunk its 10-block halo touches, which is the
                        // minute-long stall the owner kept hitting next to one: "the delay in
                        // generting city chunks near a cataclism struture is still ther".
                        column.clear();
                        int colMinY = Integer.MAX_VALUE, colMaxY = Integer.MIN_VALUE;
                        for (net.minecraft.world.level.levelgen.structure.BoundingBox box : boxes) {
                            if (box.maxX() + useHalo < x || box.minX() - useHalo > x
                                    || box.maxZ() + useHalo < z || box.minZ() - useHalo > z)
                                continue;
                            column.add(box);
                            colMinY = Math.min(colMinY, box.minY());
                            colMaxY = Math.max(colMaxY, box.maxY() + useHaloUp);
                        }
                        if (column.isEmpty())
                            continue;
                        // The ground the shaper actually laid, so this cannot disagree with it.
                        // ⚠ AND NEVER BELOW THE WATERLINE EITHER. Carving from ground+1 up in an
                        // ocean deletes the WATER COLUMN and leaves a dry rectangular hole in the sea
                        // -- the owner, standing under the acropolis in a warm ocean: "its stopped
                        // messin gland under it - but the water is gone still". Same rule the pad
                        // already follows.
                        int floor = keepGround
                                ? Math.max(context.shapeProvider.findBlockY(context, x, z),
                                        context.seaLevel) + 1
                                : Integer.MIN_VALUE;
                        // minY + 1 keeps the bedrock floor intact, as vanilla's writable area does.
                        int y0 = Math.max(Math.max(colMinY, chunk.getMinBuildHeight() + 1), floor);
                        int y1 = Math.min(colMaxY, (chunk.getMaxBuildHeight() - 1));
                        for (int y = y0; y <= y1; y++) {
                            double t = outsideness(column, x, y, z, useHalo, useHaloUp);
                            if (t >= 1.0)
                                continue;
                            // Inside a piece box, always carve. Outside, carve with a probability that
                            // falls off to nothing at the halo's edge -- driven by smooth noise rather
                            // than randomness so the result is a ragged cave wall, not static.
                            if (t > 0.0
                                    && noise.noise(x * CARVE_NOISE_SCALE, y * CARVE_NOISE_SCALE, z * CARVE_NOISE_SCALE)
                                            <= t * 2.0 - 1.0)
                                continue;
                            cursor.set(x, y, z);
                            if (!chunk.getBlockState(cursor).isAir())
                                chunk.setBlockState(cursor, air, false);
                        }
                    }
            }
        } catch (Throwable t) {
            // never let terrain adaptation break chunk generation
        }
    }

    /** How far a pad eases back to natural ground. Vanilla's beard falls off over roughly this much. */
    /**
     * Whether the beard runs. <b>ON by default; {@code -Dcityworld.structurepad=false} disables it.</b>
     *
     * <p>CityWorld lays its own terrain and never runs vanilla's {@code Beardifier}, so for a jigsaw
     * structure only half of vanilla's contract was ever honoured: villages declare
     * {@code terrain_adaptation: beard_thin} and {@code project_start_to_heightmap: WORLD_SURFACE_WG},
     * meaning "project the start once, then bend the terrain to each piece" — and nothing bent the
     * terrain. Hence houses in mid-air. This is that missing half.
     *
     * <p><b>Measured 2026-09-22, one taiga village, 31 RIGID pieces, 745 columns, judged against each
     * piece's OWN declared support level</b> ({@code scripts/region_pieceground.py}, the only metric
     * here that classifies nothing):
     * <table>
     *   <tr><th></th><th>beard OFF</th><th>beard ON</th></tr>
     *   <tr><td>seated exactly</td><td>499/709 (70.4%)</td><td><b>745/745 (100.0%)</b></td></tr>
     *   <tr><td>hanging</td><td>210 columns, tail to −17</td><td><b>0</b></td></tr>
     *   <tr><td>buried</td><td>230/709 (32.4%)</td><td><b>0</b></td></tr>
     *   <tr><td>lid-like crust</td><td>3.2%</td><td><b>0.0%</b></td></tr>
     *   <tr><td>enclosed natural air</td><td>37.0% / 623</td><td><b>34.7% / 552</b></td></tr>
     * </table>
     * The worst beard-OFF case is x1216..1220, z−769..−773: target 92, ground 75 — a path and house
     * seventeen blocks up. The metric fails in both directions on the control, so the 100% is a
     * result and not a tautology.
     *
     * <p><b>What made it work, after two failed attempts.</b> The reference level is
     * {@code box.minY() + getGroundLevelDelta()}, per PIECE — the delta is how far a piece's floor
     * sits above its box bottom, it is a field on {@code PoolElementStructurePiece}, and it was simply
     * missing. Aiming at {@code box.minY()} could not work for any constant, because the delta varies
     * per piece. Also from vanilla rather than from eye: only RIGID pieces ({@code TERRAIN_MATCHING}
     * carry a {@code GravityProcessor} and drop deliberately), and starts declaring {@code NONE}
     * excluded.
     *
     * <p><b>Three rules were added on 2026-09-23, each from something the owner saw in game</b>; the
     * 745/745 above was re-measured after all three and is unchanged. See each for the evidence:
     * the pad reaches one chunk past a structure's bounding box and no further ({@link #BLEND_CHUNKS});
     * it never lowers a column below the waterline, because CityWorld floods what it plans under sea
     * level and a "hollow" becomes a moat (WATERLINE, in {@code padPlanForStructures}); and under
     * overlapping pieces it takes the LOWEST floor, the building's base, not the highest — aiming at
     * the highest built terrain up to the roof of a 97-piece, 116-block-tall prison.
     *
     * <p>That exclusion matters: a desert pyramid is a {@code ScatteredFeaturePiece} and re-levels
     * ITSELF via {@code updateHeightPositionToLowestGroundHeight}. Beard on and off produced
     * layer-for-layer identical pyramids (140 cut_sandstone, 46 chiseled, 17 stairs both times), so
     * shaping for it was pointless and mildly harmful. It is skipped.
     *
     * <p><b>⚠ Do not compare any of this with figures quoted before {@code fd9ab12b}.</b> {@code is_solid}
     * substring-matched, so GRASS_BLOCK and SNOW_BLOCK counted as not solid — the two commonest ground
     * blocks in a snowy taiga. Every measurement before that fix is skewed the same way, including the
     * ones in {@code 413d525f} and {@code 6e0bfb83}.
     *
     * <p>Reservation is independent of this gate ({@link StructureReservations}): terrain is kept clear
     * around structures either way.
     */
    private static final boolean PAD_ENABLED =
            Boolean.parseBoolean(System.getProperty("cityworld.structurepad", "true"));

    /**
     * Blocks of taper: how far a bearded structure's ground eases back to natural terrain.
     *
     * <p>{@code clearanceChunks} is <b>deliberately ignored</b>, and the signature is kept only so a
     * per-structure taper can come back if {@link #BLEND_CHUNKS} ever rises. It briefly returned
     * {@code max(12, clearance * 16 - 4)} — 124 blocks for Cataclysm's frosted_prison — on the
     * reasoning that a big structure wants a longer run-out. That is backwards. The blend is
     * {@code smoothstep(dist / taper)}, so the taper is the LENGTH of the transition: at 124 a column
     * a whole chunk out is still held at 97% of the structure's level, which is a plateau rather than
     * a slope, and it is the flat dome the owner photographed under the prison. Worse, feeding the
     * DEFAULT clearance of 5 through gave 76 blocks for every undeclared structure, which put a
     * village's gather radius up from 12 to 76 and timed the self-test out.
     *
     * <p>One chunk, 16 blocks, is also all the ease can use: see {@link #BLEND_CHUNKS} for why the
     * pad can never reach further than one chunk outside a structure's bounding box.
     */
    private static int beardRadiusFor(int clearanceChunks) {
        return BLEND_CHUNKS * 16;
    }

    /**
     * How many chunks OUTSIDE its own footprint a structure may bend the ground. <b>One, and one is
     * the hard ceiling of the chunk pipeline, not a taste decision.</b>
     *
     * <p>The owner asked for two: <i>"i think we need to use at least one more chunk, maybe 2 for
     * bigger ones to blend around it"</i>. Two is not reachable from here. This runs inside
     * {@code fillFromNoise}, and {@code WorldGenRegion.getChunk} serves a neighbour only at the status
     * its step declared for that distance:
     * {@code ChunkPyramid} gives NOISE {@code STRUCTURE_STARTS} at radius 8 but {@code BIOMES} at
     * radius 1, and {@code StructureManager.startsForStructure} asks for
     * {@code STRUCTURE_REFERENCES}. At distance 0-1 the available status is BIOMES, which is AFTER
     * structure references, so the read succeeds; at distance 2+ it is only STRUCTURE_STARTS, which is
     * before, and the read throws {@code ReportedException: Exception generating new chunk}.
     * Measured, not reasoned: a first cut with a radius of 2 threw on every padded chunk, the whole
     * pad was swallowed by its own catch, and the probe logged 59 {@code PLANPAD ... FAILED} lines —
     * terrain came out completely unpadded while looking like a working build.
     *
     * <p>Reaching two chunks would mean padding at a later status, and padding after the terrain is
     * drawn from the plan is the exact bug this whole feature exists to fix.
     *
     * <p>One chunk is still the fix for what the owner saw. Before this, a chunk OUTSIDE a structure's
     * bounding box got no pad at all — which is what put a sheer drop at the box edge. Now the ring
     * around the box is padded too, and a 16-block taper eases fully to natural ground inside that
     * ring, so the ease reaches 1.0 before it runs out of chunks to work in. A LONGER taper here would
     * be worse, not better: the blend is {@code smoothstep(dist / taper)}, so taper is the LENGTH of
     * the transition — at 124 a column a whole chunk out still sits at 97% of the structure's level,
     * which is the flat dome the owner photographed under the frosted_prison.
     */
    private static final int BLEND_CHUNKS = 1;

    /**
     * How far the FORECAST path gathers starts, and so how long a beard's taper may run: 8 chunks. The
     * one-chunk ceiling above is the chunk pipeline's, and the forecast reads no chunk, so it does not
     * apply there. The taper itself is sized per column by {@link #PAD_SLOPE}, and 128 blocks is its cap.
     */
    private static final int BLEND_REACH_CHUNKS = 8;

    /**
     * Blocks of run per block of rise in a beard's taper, and the shortest taper regardless. The owner's
     * frosted prison stands ~40 blocks above the plain: forced through the 16-block taper that came out
     * as a terraced rectangular pyramid ("a pyramid itself", 2026-09-24). At 2.5:1 the same rise runs
     * out over 100 blocks, one step every two or three blocks -- a hill, not a ziggurat.
     */
    private static final double PAD_SLOPE = 2.5;
    private static final int PAD_TAPER_MIN = 16;

    /** Whether a structure's fit declares {@code reserve} (see {@link CityWorldDataMaps.StructureFit}). */
    public boolean fitReserves(net.minecraft.world.level.levelgen.structure.Structure structure) {
        StructureForecast fc = forecast;
        var registries = fc == null ? null : fc.registries();
        if (registries == null)
            return false;
        var fit = fitIndex(registries.lookupOrThrow(Registries.STRUCTURE)).byStructure().get(structure);
        return fit != null && fit.reserve();
    }

    /**
     * Whether any piece of this start that reaches the natural ground stands in, or one chunk from, this
     * chunk. For a buried structure with a surfacing part: reserve the doorstep, not the dungeon.
     */
    public boolean surfacesAt(net.minecraft.world.level.levelgen.structure.StructureStart start, int chunkX, int chunkZ) {
        CityWorldGenerator ctx = context();
        if (ctx == null)
            return true;   // cannot tell: keep the city off, the safe answer
        int natural = Math.max(ctx.shapeProvider.findBlockY(ctx, chunkX * 16 + 8, chunkZ * 16 + 8), ctx.seaLevel);
        int minX = chunkX * 16 - 16, maxX = chunkX * 16 + 31, minZ = chunkZ * 16 - 16, maxZ = chunkZ * 16 + 31;
        for (var piece : start.getPieces()) {
            var box = piece.getBoundingBox();
            if (box.maxX() < minX || box.minX() > maxX || box.maxZ() < minZ || box.minZ() > maxZ)
                continue;
            if (box.maxY() >= natural - 2)
                return true;
        }
        return false;
    }

    /** Per start: how many chunks past its box the reservation must cover, memoised by identity. */
    private final java.util.concurrent.ConcurrentHashMap<net.minecraft.world.level.levelgen.structure.StructureStart, Integer> reserveMargins =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * How far past a start's bounding box the city must keep off, in chunks: the reach of the beard's
     * blend for THAT start. One chunk for anything the pad leaves alone; otherwise the same taper
     * arithmetic the pad uses ({@link #PAD_SLOPE}, {@link #PAD_TAPER_MIN}), from the rise between the
     * structure's ground plane and the natural terrain sampled around its box. Pure -- the terrain is
     * the raw shaper's, the pieces are the forecast's -- so the plan cannot depend on timing.
     */
    public int reserveMarginChunks(net.minecraft.world.level.levelgen.structure.StructureStart start) {
        Integer got = reserveMargins.get(start);
        if (got != null)
            return got;
        int margin = StructureReservations.FOOTPRINT_MARGIN;
        try {
            CityWorldGenerator ctx = context();
            StructureForecast fc = forecast;
            var registries = fc == null ? null : fc.registries();
            if (ctx != null && registries != null) {
                var fits = fitIndex(registries.lookupOrThrow(Registries.STRUCTURE));
                var structure = start.getStructure();
                boolean shave = fits.shaving().contains(structure);
                boolean beard = structure.terrainAdaptation()
                        != net.minecraft.world.level.levelgen.structure.TerrainAdjustment.NONE
                        || fits.bearding().contains(structure);
                if (shave) {
                    margin = 2;   // its taper is the fixed 16 blocks, plus one chunk of grace
                } else if (beard) {
                    double plane = Double.POSITIVE_INFINITY;
                    for (var piece : start.getPieces()) {
                        int delta = 0;
                        if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool) {
                            if (pool.getElement().getProjection()
                                    != net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection.RIGID)
                                continue;
                            delta = pool.getGroundLevelDelta();
                        }
                        plane = Math.min(plane, piece.getBoundingBox().minY() + delta - 1);
                    }
                    if (plane != Double.POSITIVE_INFINITY) {
                        plane = Math.max(plane, ctx.seaLevel + 1);   // the pad never lowers the ring below this
                        var box = start.getBoundingBox();
                        int[] xs = { box.minX(), (box.minX() + box.maxX()) / 2, box.maxX() };
                        int[] zs = { box.minZ(), (box.minZ() + box.maxZ()) / 2, box.maxZ() };
                        double rise = 0;
                        for (int sx : xs)
                            for (int sz : zs) {
                                if (sx == xs[1] && sz == zs[1])
                                    continue;   // the centre is under the building
                                double natural = Math.max(ctx.shapeProvider.findBlockY(ctx, sx, sz), ctx.seaLevel);
                                rise = Math.max(rise, Math.abs(plane - natural));
                            }
                        double taper = Math.min(BLEND_REACH_CHUNKS * 16 - 8, Math.max(PAD_TAPER_MIN, rise * PAD_SLOPE));
                        margin = Math.max(StructureReservations.FOOTPRINT_MARGIN,
                                Math.min(BLEND_REACH_CHUNKS, (int) Math.ceil((taper + 8) / 16.0)));
                    }
                }
            }
        } catch (Throwable t) {
            margin = StructureReservations.FOOTPRINT_MARGIN;
        }
        Integer winner = reserveMargins.putIfAbsent(start, margin);
        return winner != null ? winner : margin;
    }

    /** Horizontal scale and amplitude of the noise that wobbles a beard's taper so its contours are not straight. */
    private static final double PAD_NOISE_SCALE = 1.0 / 24.0;
    private static final double PAD_NOISE_AMOUNT = 0.25;

    private static final int PAD_TAPER = 8;

    /**
     * Whether the pad narrates what it decides, per start and per chunk.
     *
     * <p><b>Why this exists.</b> Judging the pad from the finished world does not work: a height
     * transect through a desert pyramid showed flat sand at y64 butting straight into the structure with
     * no dish and no taper (2026-09-21), and that single observation is consistent with two completely
     * different faults — the start being skipped as buried, or the pad running and having nothing to do
     * because the ground was already at the target. Those want opposite fixes, and no amount of reading
     * blocks afterwards can separate them. So the pad says which branch it took.
     *
     * <p>Automatically on under a probe, because that is exactly when someone is asking. Off otherwise:
     * a line per start per chunk would be in every user's log forever for the sake of one afternoon.
     */
    private static final boolean PAD_LOG = System.getProperty("cityworld.padlog") != null
            || System.getProperty("cityworld.probe") != null
            || System.getProperty("cityworld.diagnostics") != null;

    /**
     * Smooths the <b>planned</b> ground under a surface structure, before terrain is drawn from it.
     *
     * <p>This is the replacement for the block-rewriting pad below, and the difference is the whole
     * point: it edits {@code AbstractCachedYs.blockYs}, which {@code PlatLot.generateChunk} hands to the
     * shape provider at the terrain stage AND {@code PlatLot.generateSurface} hands to the surface
     * provider at decoration. One source of truth, so terrain and surface cannot disagree. The old pad
     * moved blocks and left those heights alone, which put a floating lid over a cavity in 28.5% of one
     * village's columns.
     *
     * <p>Kept from the old one because they were right: buried and {@code #cityworld:carve_cavern}
     * starts belong to {@link #carveForStructures}, and the target is an inverse-square distance-weighted
     * blend of nearby piece bases rather than the nearest one — snapping to the nearest gave adjacent
     * columns targets up to 110 blocks apart on a mountainside village and built the step between them.
     *
     * <p>One-shot per chunk ({@code isPadded}): blending a second time would weigh ground this had
     * already moved. Heights are indexed 0..15 within the chunk while piece distances are world
     * coordinates — easy to conflate, and silently wrong if conflated.
     */
    /**
     * Whether a {@code terrain_adaptation: none} structure has opted in to being bearded.
     *
     * <p>Opt-in only, and nothing is opted in by default. Vanilla's {@code NONE} structures either
     * re-level themselves ({@code desert_pyramid}, {@code jungle_pyramid}, {@code swamp_hut} are
     * {@code ScatteredFeaturePiece}s) or are deliberately not sitting on the ground — a ruined portal
     * is half-buried on purpose, a bastion floats over lava, a shipwreck lies on the seabed. And
     * {@link #buildCity} runs in EVERY dimension, so a blanket rule would reach the Nether and the End.
     * A mod whose pieces are template-based and expect pre-existing terrain (Cataclysm's cursed pyramid
     * has no self-levelling call anywhere in its 1344 classes) declares itself in the data map instead.
     */
    /** The beard opt-ins AND the declared clearances, from ONE registry walk. */
    private record FitIndex(
            java.util.Map<net.minecraft.world.level.levelgen.structure.Structure,
                    me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.StructureFit> byStructure,
            java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> bearding,
            java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> shaving) {}

    private static final java.util.Map<Object, FitIndex> FIT_INDEX =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static FitIndex fitIndex(net.minecraft.core.HolderLookup.RegistryLookup<
            net.minecraft.world.level.levelgen.structure.Structure> lookup) {
        // ONE walk per world, cached on the lookup. This previously walked all 52 vanilla structures
        // plus 29 from Cataclysm on every chunk with a start; resolving clearance separately would
        // have reintroduced exactly that scan, so both answers come from the same pass. Keyed on the
        // lookup itself, so a datapack reload (which hands out a new one) cannot be served stale data.
        FitIndex cached = FIT_INDEX.get(lookup);
        if (cached != null)
            return cached;
        java.util.Map<net.minecraft.world.level.levelgen.structure.Structure,
                me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.StructureFit> byStructure =
                        new java.util.IdentityHashMap<>();
        java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> bearding =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> shaving =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        try {
            lookup.listElements().forEach(reference -> {
                var fit = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.fitFor(reference);
                if (fit == null)
                    return;
                byStructure.put(reference.value(), fit);
                if (fit.beard())
                    bearding.add(reference.value());
                if (fit.shave())
                    shaving.add(reference.value());
            });
        } catch (Throwable t) {
            return new FitIndex(java.util.Map.of(), java.util.Set.of(), java.util.Set.of());
        }
        FitIndex built = new FitIndex(byStructure, bearding, shaving);
        FIT_INDEX.put(lookup, built);
        return built;
    }

    /**
     * Level the planned ground over a reserved site's core to the site's height and ease it back to natural across
     * the reserved {@link ReservedSites#MARGIN} ring — the taper sized by the rise, as the structure pad sizes its
     * own ({@link #PAD_SLOPE}, never under {@link #PAD_TAPER_MIN}), and capped at the ring so it never reaches a
     * chunk the city may have built on. One-shot per chunk, for the reason {@code isPadded} is.
     */
    private void levelReservedSite(CityWorldGenerator context, ChunkAccess chunk, PlatMap platmap) {
        ReservedSites sites = context.reservedSites;
        if (sites == null || sites.isEmpty())
            return;
        try {
            ChunkPos pos = chunk.getPos();
            ReservedSites.Site site = sites.siteAt(pos.x, pos.z);
            if (site == null)
                return;
            me.daddychurchill.CityWorld.Plats.PlatLot lot = platmap.getMapLot(pos.x, pos.z);
            me.daddychurchill.CityWorld.Support.AbstractCachedYs ys = lot == null ? null : lot.getCachedYs();
            if (ys == null || ys.isSiteLevelled())
                return;
            int maxTaper = site.margin() * 16;
            int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    int wx = minX + x, wz = minZ + z;
                    int dx = Math.max(0, Math.max(site.minBlockX() - wx, wx - site.maxBlockX()));
                    int dz = Math.max(0, Math.max(site.minBlockZ() - wz, wz - site.maxBlockZ()));
                    double dist = Math.max(dx, dz);
                    double natural = ys.getPerciseY(x, z);
                    // A nature lot's planned height IS its top solid block, and so is a site's y. (5.15.1 planned
                    // y + 1 here, "measured" by a self-test that took one off ChunkAccess.getHeight — which already
                    // answers the top block, not the first air — so every pad came out one high. ZARP, 2026-09-29.)
                    double target = site.y();
                    if (dist > 0) {
                        double taper = Math.min(maxTaper, Math.max(PAD_TAPER_MIN, Math.abs(target - natural) * PAD_SLOPE));
                        // wobbled like a beard's taper, so the contours come out as a hillside, not a square — but in
                        // proportion to the distance, so the core edge stays put: a beard's added wobble put some edge
                        // columns a quarter of the way down the ring already, which on a big rise is a step
                        double n = carveNoise().noise(wx * PAD_NOISE_SCALE, 0.0, wz * PAD_NOISE_SCALE);
                        double d = dist * (1.0 + 2.0 * PAD_NOISE_AMOUNT * n) / taper;
                        if (d >= 1.0)
                            continue;
                        double ease = d * d * (3.0 - 2.0 * d);
                        // The block height is the FLOOR of this, so a pad one or two blocks above the ground lost
                        // its first block one column into the ring (64.99 -> 64): a sheer step at the core edge
                        // (ZARP, 5.15.3). Rounding instead, fading to nothing where the ring meets natural ground,
                        // puts each step part way down the slope and leaves the ring's outer edge seamless.
                        target = target + (natural - target) * ease + 0.5 * (1.0 - ease);
                    }
                    ys.setPerciseY(x, z, target);
                }
            ys.recompute(context);
            ys.markSiteLevelled();
        } catch (Throwable t) {
            // nothing here may break terrain generation
        }
    }

    private void padPlanForStructures(CityWorldGenerator context, StructureManager structureManager,
            ChunkAccess chunk, PlatMap platmap) {
        try {
            ChunkPos pos = chunk.getPos();
            me.daddychurchill.CityWorld.Plats.PlatLot lot = platmap.getMapLot(pos.x, pos.z);
            if (lot == null)
                return;
            me.daddychurchill.CityWorld.Support.AbstractCachedYs ys = lot.getCachedYs();
            if (ys == null || ys.isPadded())
                return;

            // Exactly vanilla's filter (Beardifier.forStructuresInChunk): a structure declaring NONE
            // wants no help. That is not laziness — a desert pyramid is a ScatteredFeaturePiece and
            // RE-LEVELS ITSELF at placement time via updateHeightPositionToLowestGroundHeight, which
            // moves its whole bounding box onto whatever ground it finds. Measured 2026-09-22: pad off
            // and pad on gave layer-for-layer identical pyramids, offset only by the 1 block the pad
            // had moved the ground. Shaping for it is pointless at best and fights it at worst.
            var structureLookup = structureManager.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            var fits = fitIndex(structureLookup);
            var optedIn = fits.bearding();
            if (PAD_LOG) {
                LOGGER_STRUCTURES.warn("PLANPAD: structures declaring a structure_fit: {}",
                        "(not listed on the 1.20.1 line)");
                // ⚠ CONTROL for the line above. declaredFits has only ever printed [] or one key, and a
                // detector that has never produced a real positive proves nothing. The GROUND map is
                // known-good (13 entries decoded on the Forge line), so counting biomes that carry it
                // says whether getData() works at all on a DATAPACK registry holder.
                try {
                    var biomes = structureManager.registryAccess()
                            .lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
                    int withGround = 0;
                    for (var ref : biomes.listElements().toList())
                        if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.groundFor(ref) != null)
                            withGround++;
                    LOGGER_STRUCTURES.warn("PLANPAD: CONTROL biomes carrying the ground data map: {}", withGround);
                } catch (Throwable t) {
                    LOGGER_STRUCTURES.warn("PLANPAD: CONTROL threw", t);
                }
            }
            java.util.function.Predicate<net.minecraft.world.level.levelgen.structure.Structure> wanted =
                    structure -> structure.terrainAdaptation()
                            != net.minecraft.world.level.levelgen.structure.TerrainAdjustment.NONE
                            || optedIn.contains(structure);
            // Where the starts come from. With a forecast: every start whose box comes within a chunk
            // of this one, from ANY origin -- no region read, so no 8-chunk ceiling, and the far side of
            // a 174-block prison is bearded like its near side (owner's screenshot, chunk -209,654,
            // 2026-09-23: a 30-block vertical face where the reach ran out). Without one (a harness,
            // or the level not yet registered): the old 3x3 region gather, which the chunk pipeline
            // serves at NOISE status -- see BLEND_CHUNKS for why it can reach no further.
            List<net.minecraft.world.level.levelgen.structure.StructureStart> starts =
                    new java.util.ArrayList<>();
            StructureForecast fc = forecast;
            boolean fromForecast = fc != null && fc.available();
            if (fromForecast) {
                for (var found : fc.startsCovering(pos.x, pos.z, BLEND_REACH_CHUNKS))
                    if (wanted.test(found.getStructure()) || fits.shaving().contains(found.getStructure()))
                        starts.add(found);
            } else {
                java.util.Set<net.minecraft.world.level.levelgen.structure.StructureStart> seen =
                        java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                int unreadable = 0;
                for (int ox = -BLEND_CHUNKS; ox <= BLEND_CHUNKS; ox++)
                    for (int oz = -BLEND_CHUNKS; oz <= BLEND_CHUNKS; oz++) {
                        ChunkPos near = (ox == 0 && oz == 0) ? pos : new ChunkPos(pos.x + ox, pos.z + oz);
                        try {
                            for (var found : structureManager.startsForStructure(near,
                                    st -> wanted.test(st) || fits.shaving().contains(st)))
                                if (seen.add(found))
                                    starts.add(found);
                        } catch (Exception e) {
                            unreadable++;
                        }
                    }
                if (unreadable > 0 && PAD_LOG)
                    LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: {} of 9 neighbours unreadable at this"
                            + " status — blend is narrower than one chunk here", pos.x, pos.z, unreadable);
            }
            if (starts.isEmpty())
                return;

            var cavern = structureLookup.get(CARVE_CAVERN);
            int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();

            // One entry per piece: its footprint, the ground level it wants underneath, and whether
            // it is a GROUND piece -- one no lower-floored piece of the same start overlaps in X/Z.
            record Beard(int minX, int minZ, int maxX, int maxZ, double top, int taper, boolean ground) {
            }
            List<Beard> beards = new java.util.ArrayList<>();
            // Shave entries: pieces of a structure that cuts its own volume; the plan is lowered to them.
            List<Beard> shaves = new java.util.ArrayList<>();

            for (net.minecraft.world.level.levelgen.structure.StructureStart start : starts) {
                String id = PAD_LOG ? String.valueOf(start.getStructure()) : "";
                boolean shave = fits.shaving().contains(start.getStructure());
                if (!shave && !wanted.test(start.getStructure()))
                    continue;
                if (PAD_LOG && optedIn.contains(start.getStructure()))
                    LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: OPT-IN beard (terrain_adaptation none) — {}",
                            pos.x, pos.z, id);
                // How far this structure's ground bends past its own pieces, in blocks. Small ON
                // PURPOSE: the blend is smoothstep(dist/taper), so a longer taper holds the ground near
                // the structure at its level for longer -- the flat dome under the prison at 124.
                int taper = beardRadiusFor(0);
                var whole = start.getBoundingBox();
                if (!shave && cavern.map(set -> set.stream().anyMatch(h -> h.value() == start.getStructure())).orElse(false)) {
                    if (PAD_LOG)
                        LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: SKIP cavern — {}", pos.x, pos.z, id);
                    continue;
                }
                int groundAtCentre = context.shapeProvider.findBlockY(context,
                        (whole.minX() + whole.maxX()) / 2, (whole.minZ() + whole.maxZ()) / 2);
                if (!shave && whole.maxY() <= groundAtCentre) {
                    if (PAD_LOG)
                        LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: SKIP buried — {} box y {}..{} vs ground {}",
                                pos.x, pos.z, id, whole.minY(), whole.maxY(), groundAtCentre);
                    continue;
                }
                // The whole start's pieces first, because ground-ness is a property of the start:
                // a piece is GROUND if no other piece with a lower floor overlaps its footprint.
                List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new java.util.ArrayList<>();
                List<Double> tops = new java.util.ArrayList<>();
                List<net.minecraft.world.level.levelgen.structure.StructurePiece> kept = new java.util.ArrayList<>();
                for (net.minecraft.world.level.levelgen.structure.StructurePiece piece : start.getPieces()) {
                    int delta = 0;
                    if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool) {
                        // TERRAIN_MATCHING pieces carry a GravityProcessor and drop onto the ground on
                        // purpose; vanilla beards only RIGID ones, and so do we.
                        if (pool.getElement().getProjection()
                                != net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection.RIGID)
                            continue;
                        // ⚠ THE FIELD THIS WHOLE FEATURE TURNED ON: the reference level is
                        // box.minY() + groundLevelDelta, per piece, not box.minY().
                        delta = pool.getGroundLevelDelta();
                    }
                    var b = piece.getBoundingBox();
                    boxes.add(b);
                    // A beard aims at the piece's FLOOR, box.minY() + groundLevelDelta - 1. A shave
                    // must not: for a rigid jigsaw that delta encodes the structure's ONE ground
                    // plane, so every acropolis piece reported y199 (its start height, 200) while the
                    // hill it cuts sits at y60-90 -- "0 shaved over 10 shave pieces", measured
                    // 2026-09-24. A structure that cuts removes everything from its box BOTTOM up, so
                    // the ground that survives inside the box is box.minY() - 1.
                    tops.add((double) (shave ? b.minY() - 1 : b.minY() + delta - 1));
                    kept.add(piece);
                }
                int reachBlocks = fromForecast ? BLEND_REACH_CHUNKS * 16 : taper;
                for (int i = 0; i < kept.size(); i++) {
                    var b = boxes.get(i);
                    if (!kept.get(i).isCloseToChunk(pos, shave ? taper : reachBlocks))
                        continue;
                    boolean ground = true;
                    for (int j = 0; j < kept.size() && ground; j++) {
                        if (j == i || tops.get(j) >= tops.get(i))
                            continue;
                        var o = boxes.get(j);
                        if (o.maxX() >= b.minX() && o.minX() <= b.maxX() && o.maxZ() >= b.minZ() && o.minZ() <= b.maxZ())
                            ground = false;
                    }
                    if (PAD_LOG)
                        LOGGER_STRUCTURES.warn(
                                "PLANPAD chunk {},{}: {} taper {} {} box x {}..{} z {}..{} y {}..{} -> top {} {}",
                                pos.x, pos.z, shave ? "SHAVE" : "BEARD", taper, kept.get(i).getClass().getSimpleName(),
                                b.minX(), b.maxX(), b.minZ(), b.maxZ(), b.minY(), b.maxY(), tops.get(i),
                                ground ? "GROUND" : "upper");
                    (shave ? shaves : beards).add(new Beard(b.minX(), b.minZ(), b.maxX(), b.maxZ(), tops.get(i), taper, ground));
                }
            }
            if (beards.isEmpty() && shaves.isEmpty())
                return;

            int moved = 0;
            double deltaMin = Double.MAX_VALUE, deltaMax = -Double.MAX_VALUE;
            me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator wobble = beards.isEmpty() ? null : carveNoise();
            double maxTaper = fromForecast ? BLEND_REACH_CHUNKS * 16 - 8 : PAD_TAPER_MIN;
            if (!beards.isEmpty())
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        int wx = minX + x, wz = minZ + z;   // plan is chunk-local, boxes are world coords
                        double nearestDist = Double.POSITIVE_INFINITY, weightSum = 0.0, baseSum = 0.0;
                        double insideBase = Double.POSITIVE_INFINITY;
                        for (Beard b : beards) {
                            int dx = Math.max(0, Math.max(b.minX() - wx, wx - b.maxX()));
                            int dz = Math.max(0, Math.max(b.minZ() - wz, wz - b.maxZ()));
                            double dist = Math.max(dx, dz);
                            if (dx == 0 && dz == 0)
                                // ⚠ Under a piece the LOWEST floor wins -- the building's BASE. max()
                                // aimed the ground at the ROOF of a 97-piece prison (2026-09-23).
                                insideBase = Math.min(insideBase, b.top());
                            // ⚠ Outside a footprint only GROUND pieces pull. Every piece used to: beside
                            // a wall with floors at y65/85/112/132 the average aimed at ~98, which is
                            // the ~y95 cliff top the owner stood on next to the prison (2026-09-23).
                            if (!b.ground())
                                continue;
                            if (dist < nearestDist)
                                nearestDist = dist;
                            // Squared inverse-square: at a box edge the piece you are standing beside
                            // must own the blend, or forty other ground pieces at 10-20 blocks pull
                            // the target a few blocks off its floor and leave a ridge along the edge
                            // (the owner's "a bit of a ridge", 2026-09-24). Further out the weights
                            // still cross over smoothly.
                            double q = dist * dist + 1.0;
                            double w = 1.0 / (q * q);
                            weightSum += w;
                            // ⚠ Outside a piece the ground can never go below seaLevel + 1 (the clamp
                            // below), so blend toward the plane the pad can REACH. The cursed pyramid's
                            // box bottom is its underground chambers, ~35 blocks under the desert:
                            // blending toward that sized an 88-block taper and sank the whole ring to
                            // the beach line -- the owner's barren sand sea with snaking edges
                            // (2026-09-24). Toward 64 the rise is zero and nothing outside moves.
                            baseSum += w * Math.max(b.top(), context.seaLevel + 1);
                        }
                        if (insideBase == Double.POSITIVE_INFINITY && (nearestDist > maxTaper || weightSum <= 0.0))
                            continue;

                        double natural = ys.getPerciseY(x, z);
                        double target;
                        if (insideBase != Double.POSITIVE_INFINITY) {
                            // Under a piece the ground is EXACTLY the block the building stands on.
                            target = insideBase;
                        } else {
                            // Outside every footprint: blend toward nearby ground floors and ease back to
                            // natural ground. The taper is sized by the RISE -- PAD_SLOPE blocks of run
                            // per block of climb, never shorter than PAD_TAPER_MIN -- and the distance
                            // is wobbled by seeded noise so the contours come out as a hillside rather
                            // than the straight terraces of the owner's "pyramid" (2026-09-24). Under a
                            // piece nothing changes: the seated-exactly metric stays 745/745.
                            double blended = baseSum / weightSum;
                            double rise = Math.abs(blended - natural);
                            double taperEff = Math.min(maxTaper, Math.max(PAD_TAPER_MIN, rise * PAD_SLOPE));
                            double n = wobble.noise(wx * PAD_NOISE_SCALE, 0.0, wz * PAD_NOISE_SCALE);
                            double d = Math.max(0.0, nearestDist + n * PAD_NOISE_AMOUNT * taperEff) / taperEff;
                            if (d >= 1.0)
                                continue;
                            double ease = d * d * (3.0 - 2.0 * d);
                            target = blended + (natural - blended) * ease;
                        }
                        // ⚠ WATERLINE: never dig BELOW sea level. CityWorld floods every column it plans
                        // under sea level, so lowering ground onto a buried piece's floor fills with
                        // water. A column AT sea level is a dry beach (ShapeProvider_Normal: "on the
                        // beach"), so that is the floor. It was seaLevel + 1, which left a structure that
                        // sinks itself below the surface (Cataclysm's desert village: start_height -3 off
                        // the heightmap) one block down in a trench (owner, 2026-09-24: "structures are
                        // 1 level lower ... they build at sea level and we build at sea level + 1").
                        if (target < natural)
                            target = Math.max(target, Math.min(natural,
                                    insideBase != Double.POSITIVE_INFINITY ? context.seaLevel : context.seaLevel + 1));
                        if (Math.abs(target - natural) >= 0.5) {
                            moved++;
                            deltaMin = Math.min(deltaMin, target - natural);
                            deltaMax = Math.max(deltaMax, target - natural);
                        }
                        ys.setPerciseY(x, z, target);
                    }

            // SHAVE: a structure that cuts its own volume (the acropolis's NBT is air where the hill
            // was) leaves a vertical face at its box edge and a raw strata cut inside it. Lower the PLAN
            // instead: inside the box, to the bottom of the lowest piece box that is below natural
            // ground (what the cut leaves); outside, feather from that level back to natural over the
            // taper. Only ever lowering (raising built a 40-block column of strata into it), never below
            // the waterline. Owner, 2026-09-23: "accept it's gonna cut -- so do our own feathering into it".
            int shaved = 0;
            if (!shaves.isEmpty())
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        int wx = minX + x, wz = minZ + z;
                        double natural = ys.getPerciseY(x, z);
                        // The LOWEST box bottom below natural ground among the pieces that reach this
                        // column: stacked pieces each clear their own box, so the hill goes down to the
                        // bottom of the lowest one, not to the storey nearest the surface.
                        double nearest = 1.0, storey = Double.POSITIVE_INFINITY;
                        for (Beard b : shaves) {
                            int dx = Math.max(0, Math.max(b.minX() - wx, wx - b.maxX()));
                            int dz = Math.max(0, Math.max(b.minZ() - wz, wz - b.maxZ()));
                            double d = Math.max(dx, dz) / (double) b.taper();
                            if (d >= 1.0 || b.top() >= natural)
                                continue;
                            if (d < nearest)
                                nearest = d;
                            if (b.top() < storey)
                                storey = b.top();
                        }
                        if (storey == Double.POSITIVE_INFINITY || nearest >= 1.0)
                            continue;
                        double ease = nearest * nearest * (3.0 - 2.0 * nearest);
                        double target = storey + (natural - storey) * ease;
                        target = Math.max(target, Math.min(natural, context.seaLevel + 1));
                        if (target < natural - 0.5) {
                            shaved++;
                            ys.setPerciseY(x, z, target);
                        }
                    }

            // Derived state must follow: calcMinMax only widens, and getMinHeight() drives the mine
            // level loops and calcState decides sea/buildable/peak.
            ys.recompute(context);
            ys.markPadded();
            if (PAD_LOG)
                LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: {} of 256 columns moved over {} beards, delta {} .. {}; {} shaved over {} shave pieces; starts from {}",
                        pos.x, pos.z, moved, beards.size(),
                        deltaMin == Double.MAX_VALUE ? 0 : Math.round(deltaMin),
                        deltaMax == -Double.MAX_VALUE ? 0 : Math.round(deltaMax), shaved, shaves.size(),
                        fromForecast ? "forecast" : "region");
        } catch (Throwable t) {
            // getMapLot can throw IndexOutOfBounds; nothing here may break terrain generation.
            if (PAD_LOG)
                LOGGER_STRUCTURES.warn("PLANPAD chunk {},{}: FAILED", chunk.getPos().x, chunk.getPos().z, t);
        }
    }

    /**
     * ⚠ <b>DISABLED — not called from {@link #buildCity}. Do not re-enable as-is.</b>
     *
     * <p>This approach is wrong at the root, not mis-tuned. It rewrites BLOCKS during terrain
     * generation, but the planned column heights live in {@code AbstractCachedYs.blockYs} — a
     * {@code final double[][]} built once from {@code shapeProvider.findPerciseY}, with no setter
     * anywhere — and this never updated them. {@code PlatLot.generateSurface} hands that same array to
     * the surface provider at DECORATION time, so grass, snow and biome ground were painted at the
     * original heights: wherever this had shaved ground away, the result was a floating lid over a
     * cavity. Measured on the owner's world, 2026-09-21: <b>28.5% of columns</b> in one village's
     * footprint had enclosed air within 25 blocks of the surface, 18,653 void blocks, runs up to 20
     * tall. It was invisible to a top-down render and to height transects, because both report the
     * topmost solid block — that is, the lid.
     *
     * <p>Kept, rather than deleted, because the parts worth reusing are here: the buried/cavern
     * classification, gathering piece boxes within a taper of the chunk, the inverse-square blend of
     * nearby piece bases, and the instrumentation. The rework should apply that blend to the PLAN —
     * the cached heights, before terrain is drawn, with the derived min/max/average recomputed — so
     * that terrain, the surface pass and every other {@code getBlockY} consumer agree on one ground.
     *
     * <p>Below is the original description, kept for the rework.
     *
     * <p>Levels the ground <em>under</em> a surface structure — our stand-in for vanilla's Beardifier.
     *
     * <p><b>Why this exists.</b> Vanilla shapes terrain around a {@code BEARD_THIN}/{@code BEARD_BOX}
     * structure inside noise generation, via {@code Beardifier}. CityWorld lays its own terrain and
     * never runs that, so before this a village simply sat at its own fixed Y with the hillside
     * stepping away underneath — houses on visible platforms, worst on slopes (owner, 2026-09-21).
     * The previous stand-in was {@link #carveForStructures}, which hollowed out the piece boxes plus a
     * 10-block halo; on a surface structure that open-casts a quarry, which is why it now runs only for
     * buried starts. This is the other half: buried structures get a cavern, surface ones get a pad.
     *
     * <p><b>It fills widely and shaves narrowly, and that asymmetry is the whole design.</b> Filling
     * outward across the taper is what removes the platform edge. Shaving outward is what produced the
     * quarry — so terrain is only ever removed <em>inside</em> a piece box, where the structure is about
     * to be built anyway, and never in the taper. The worst case is therefore a structure sitting on a
     * gentle mound, never a pit cut into the landscape.
     *
     * <p>Fill uses {@code oreProvider}'s own surface/subsurface materials, so a pad is snow on Astral,
     * end stone in the End, netherrack in the Nether and sandstone on dunes rather than a dirt scar.
     */
    private void padForSurfaceStructures(CityWorldGenerator context, StructureManager structureManager,
            ChunkAccess chunk) {
        try {
            ChunkPos pos = chunk.getPos();
            // EVERY start, not only the beard-declaring ones. terrain_adaptation describes what
            // vanilla's NOISE pass would have done, not what a structure needs from us — and CityWorld
            // never runs that pass at all. Cataclysm's cursed_pyramid declares "none", so gating on the
            // beard skipped it entirely and it sat in untouched terrain with a hard diagonal edge
            // (owner, 2026-09-21). Vanilla's own mansions, monuments, shipwrecks, desert pyramids and
            // end cities all declare "none" too, so the gate was excluding most of what people enable.
            List<net.minecraft.world.level.levelgen.structure.StructureStart> starts =
                    structureManager.startsForStructure(pos, structure -> true);
            if (starts.isEmpty())
                return;

            // Anything a datapack asked a cavern for is carveForStructures' business, not ours — a
            // bastion breaks the surface, so the buried test below would not catch it and it would get
            // a pad on top of its cavern.
            var cavern = structureManager.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(CARVE_CAVERN);

            int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
            List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new java.util.ArrayList<>();
            for (net.minecraft.world.level.levelgen.structure.StructureStart start : starts) {
                String id = PAD_LOG ? String.valueOf(start.getStructure()) : "";
                var whole = start.getBoundingBox();
                if (cavern.map(set -> set.stream().anyMatch(h -> h.value() == start.getStructure())).orElse(false)) {
                    if (PAD_LOG)
                        LOGGER_STRUCTURES.warn("PAD chunk {},{}: SKIP cavern — {} box y {}..{}",
                                pos.x, pos.z, id, whole.minY(), whole.maxY());
                    continue;
                }
                // Buried starts belong to carveForStructures; only the ones standing on the ground get a pad.
                int groundAtCentre = context.shapeProvider.findBlockY(context,
                        (whole.minX() + whole.maxX()) / 2, (whole.minZ() + whole.maxZ()) / 2);
                if (whole.maxY() <= groundAtCentre) {
                    if (PAD_LOG)
                        LOGGER_STRUCTURES.warn("PAD chunk {},{}: SKIP buried — {} box y {}..{} vs ground {}",
                                pos.x, pos.z, id, whole.minY(), whole.maxY(), groundAtCentre);
                    continue;
                }
                int before = boxes.size();
                for (net.minecraft.world.level.levelgen.structure.StructurePiece piece : start.getPieces()) {
                    net.minecraft.world.level.levelgen.structure.BoundingBox b = piece.getBoundingBox();
                    if (b.maxX() + PAD_TAPER < minX || b.minX() - PAD_TAPER > minX + 15
                            || b.maxZ() + PAD_TAPER < minZ || b.minZ() - PAD_TAPER > minZ + 15)
                        continue;
                    boxes.add(b);
                }
                if (PAD_LOG)
                    LOGGER_STRUCTURES.warn(
                            "PAD chunk {},{}: PAD — {} box y {}..{} vs ground {}, {} of {} pieces in range",
                            pos.x, pos.z, id, whole.minY(), whole.maxY(), groundAtCentre,
                            boxes.size() - before, start.getPieces().size());
            }
            if (boxes.isEmpty()) {
                if (PAD_LOG)
                    LOGGER_STRUCTURES.warn("PAD chunk {},{}: nothing to pad — {} start(s), no piece in range",
                            pos.x, pos.z, starts.size());
                return;
            }

            net.minecraft.world.level.block.state.BlockState surface =
                    context.oreProvider.surfaceMaterial.getBlockState();
            net.minecraft.world.level.block.state.BlockState subsurface =
                    context.oreProvider.subsurfaceMaterial.getBlockState();
            net.minecraft.world.level.block.state.BlockState air =
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            net.minecraft.core.BlockPos.MutableBlockPos cursor = new net.minecraft.core.BlockPos.MutableBlockPos();

            int floorLimit = chunk.getMinBuildHeight() + 1; // leave bedrock alone, as the carve does
            int roofLimit = chunk.getMaxBuildHeight() - 1;

            // Counted only to be reported (see PAD_LOG): "ran and moved nothing" and "never ran" look
            // identical in a finished world, and telling them apart is the whole point.
            int padFilled = 0, padShaved = 0, padUnchanged = 0;
            int padDeltaMin = Integer.MAX_VALUE, padDeltaMax = Integer.MIN_VALUE;

            for (int x = minX; x <= minX + 15; x++)
                for (int z = minZ; z <= minZ + 15; z++) {
                    // A distance-weighted BLEND of every nearby piece's base — not the nearest one's.
                    //
                    // Nearest-snap is what produced the cliffs. Measured on the owner's world
                    // (2026-09-21): village_taiga scatters 203 pieces with bases from y66 to y176 up a
                    // mountainside — a 110-block spread. Two adjacent columns nearest to different houses
                    // were therefore handed targets 110 blocks apart, and the pad dutifully built the
                    // step between them. Weighting by distance makes the ground RAMP between houses
                    // instead of stepping, which is the whole difference between terraces and terrain.
                    //
                    // Inverse-square, so the piece you are standing on dominates and distant ones only
                    // bend the result. The box list is already limited to pieces within PAD_TAPER of this
                    // chunk, which is exactly the set that can influence any column in it — so no column
                    // sees a different blend depending on which chunk computed it, and there is no seam.
                    double nearest = 1.0, weightSum = 0.0, baseSum = 0.0;
                    for (net.minecraft.world.level.levelgen.structure.BoundingBox b : boxes) {
                        int dx = Math.max(0, Math.max(b.minX() - x, x - b.maxX()));
                        int dz = Math.max(0, Math.max(b.minZ() - z, z - b.maxZ()));
                        double dist = Math.max(dx, dz);
                        double d = dist / (double) PAD_TAPER;
                        if (d < nearest)
                            nearest = d;
                        double w = 1.0 / (dist * dist + 1.0);
                        weightSum += w;
                        baseSum += w * (b.minY() - 1); // the block the structure stands ON
                    }
                    if (nearest >= 1.0 || weightSum <= 0.0)
                        continue;
                    double blended = baseSum / weightSum;

                    int natural = chunk.getHeight(
                            net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                    // Ease from the blended floor out to natural ground across the taper — smoothstep
                    // rather than linear, so the join has no crease where the pad meets the landscape.
                    double ease = nearest * nearest * (3.0 - 2.0 * nearest);
                    int target = (int) Math.round(blended + (natural - blended) * ease);

                    padDeltaMin = Math.min(padDeltaMin, target - natural);
                    padDeltaMax = Math.max(padDeltaMax, target - natural);

                    if (natural < target) {
                        padFilled++;
                        // FILL — everywhere in the taper. This is what removes the platform edge.
                        for (int y = Math.max(natural + 1, floorLimit); y <= Math.min(target, roofLimit); y++) {
                            cursor.set(x, y, z);
                            chunk.setBlockState(cursor, y == target ? surface : subsurface, false);
                        }
                    } else if (natural > target) {
                        padShaved++;
                        // SHAVE — across the taper too, not just under the piece, so the structure sits in
                        // ground that eases into the landscape instead of on a shelf cut out of it.
                        //
                        // This is only safe because the ground is RESERVED. Every structure that gets a pad
                        // declares a beard; a structure declaring a beard is in a set containing a surface
                        // structure; and StructureReservations keeps the city out of those. So there is
                        // nothing here to quarry. When the shave was last this generous it ran on
                        // unreserved land with a 10-block halo and open-cast a pit through a farm and a
                        // road grid — the difference is the reservation, not the radius.
                        for (int y = Math.max(target + 1, floorLimit); y <= Math.min(natural, roofLimit); y++) {
                            cursor.set(x, y, z);
                            if (!chunk.getBlockState(cursor).isAir())
                                chunk.setBlockState(cursor, air, false);
                        }
                    } else {
                        // Target already equals the natural surface. Counted, because a chunk full of
                        // these is a pad that ran and correctly had nothing to do — which is exactly what
                        // the flat-desert pyramid transect could not distinguish from a pad that never ran.
                        padUnchanged++;
                    }
                }
            if (PAD_LOG)
                LOGGER_STRUCTURES.warn(
                        "PAD chunk {},{}: {} filled, {} shaved, {} unchanged; target-natural {}..{}",
                        pos.x, pos.z, padFilled, padShaved, padUnchanged,
                        padDeltaMin == Integer.MAX_VALUE ? 0 : padDeltaMin,
                        padDeltaMax == Integer.MIN_VALUE ? 0 : padDeltaMax);
        } catch (Throwable t) {
            // A pad must never break chunk generation, exactly as the carve must not — but it must not
            // hide either. A silently swallowed throw is indistinguishable from "ran and did nothing",
            // which is the very ambiguity this instrumentation exists to remove, and this project has
            // already lost half a day to a caught exception reading as scarcity (populateLots FAILED).
            if (PAD_LOG)
                LOGGER_STRUCTURES.warn("PAD chunk {},{}: FAILED",
                        chunk.getPos().x, chunk.getPos().z, t);
        }
    }

    /**
     * How far outside the nearest piece box this point is, as {@code 0.0} (inside) to {@code 1.0} (at
     * or beyond the halo). Horizontal and upward distances are normalised separately, because the halo
     * is asymmetric.
     */
    private static double outsideness(List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes,
            int x, int y, int z, int halo, int haloUp) {
        double best = 1.0;
        for (net.minecraft.world.level.levelgen.structure.BoundingBox box : boxes) {
            int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
            int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
            // Below the box is never carved: vanilla's beard ADDS material underneath to support the
            // structure, so digging there would leave the city hanging over a void.
            if (y < box.minY())
                continue;
            int dy = Math.max(0, y - box.maxY());
            double t = Math.max(halo == 0 ? (dx + dz > 0 ? 1.0 : 0.0) : Math.max(dx, dz) / (double) halo,
                    haloUp == 0 ? (dy > 0 ? 1.0 : 0.0) : dy / (double) haloUp);
            if (t < best)
                best = t;
            if (best <= 0.0)
                return 0.0;
        }
        return best;
    }

    /** Wavelength of the raggedness on the carve's edge — small, so it reads as rock, not as hills. */
    private static final double CARVE_NOISE_SCALE = 1.0 / 9.0;

    private volatile me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator carveNoise;

    /** The carve's edge noise, built once per world so the taper is reproducible. */
    private me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator carveNoise() {
        me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator local = carveNoise;
        if (local == null)
            synchronized (this) {
                local = carveNoise;
                if (local == null)
                    carveNoise = local =
                            new me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator(levelSeed ^ 0xBEA5DL);
            }
        return local;
    }

    /** Whether this structure expects terrain to be carved away from it (a beard), rather than piled on. */
    /** Structures that get a carved cavern whatever their {@code terrain_adaptation}; see {@link #carveForStructures}. */
    public static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> CARVE_CAVERN = TagKey.create(
            Registries.STRUCTURE, new ResourceLocation("cityworld", "carve_cavern"));

    private static boolean carvesTerrain(net.minecraft.world.level.levelgen.structure.Structure structure) {
        net.minecraft.world.level.levelgen.structure.TerrainAdjustment adjustment = structure.terrainAdaptation();
        return adjustment == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.BEARD_BOX
                || adjustment == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.BEARD_THIN;
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager,
            RandomState randomState, ChunkAccess chunk) {
        // Nothing: the shaper lays its own surface down in fillFromNoise (that is what the
        // surfaceMaterial/subsurfaceMaterial strata are), so vanilla's surface pass has no job here —
        // except in the End's central zone, which vanilla generated and must surface itself.
        if (inEndCentre(chunk) || isEndWild(structureManager, chunk))
            vanillaEnd().buildSurface(region, structureManager, vanillaEndRandom, chunk);
        // A vanilla-terrain world: vanilla's surface on everything but a built lot, which laid its own
        // (ShapeProvider_Vanilla.preGenerateChunk) — the rules would turf every stone roof.
        if (vanillaTerrain()) {
            int chunkX = chunk.getPos().getMinBlockX() >> 4, chunkZ = chunk.getPos().getMinBlockZ() >> 4;
            if (citySites.influencing(chunkX, chunkZ) != null && isBuiltLot(context(chunk), chunkX, chunkZ)) {
                cutColumns.remove(ChunkPos.asLong(chunkX, chunkZ));
                return;
            }
            vanillaOverworld().buildSurface(region, structureManager, vanillaOverworldRandom, chunk);
            coverCutGround(chunk);
        }
    }

    /**
     * An End chunk CityWorld leaves to nature (or to an end city). It gets the End's own surface rules, which in a
     * vanilla game do nothing — end stone onto end stone — and with a biome mod lay that mod's ground (BoP's algal
     * and null end stone). City chunks are skipped: the rules repaint any exposed end stone, yards and all.
     */
    private boolean isEndWild(StructureManager structureManager, ChunkAccess chunk) {
        if (!isEnd())
            return false;
        if (endStructureHere(structureManager, chunk))
            return true;
        // Block coordinates, not pos.x: ChunkPos became a record on 26.1, and this line is the same on every branch.
        int chunkX = chunk.getPos().getMinBlockX() >> 4, chunkZ = chunk.getPos().getMinBlockZ() >> 4;
        CityWorldGenerator context = context(chunk);
        me.daddychurchill.CityWorld.Plats.PlatLot lot = context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        return lot == null || lot.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState,
            BiomeManager biomeManager, StructureManager structureManager, ChunkAccess chunk,
            net.minecraft.world.level.levelgen.GenerationStep.Carving step) {
        // No vanilla carvers (caves/ravines) — CityWorld carves its own mines/sewers.
        // Except in a vanilla-terrain world, where every chunk but a built lot is vanilla's (a ravine through a
        // street is the one thing vanilla's underground is not allowed to do to a city).
        if (vanillaTerrain()) {
            int chunkX = chunk.getPos().getMinBlockX() >> 4, chunkZ = chunk.getPos().getMinBlockZ() >> 4;
            boolean earth = TerrariumBridge.isEarth(vanillaOverworld().getBiomeSource());
            // On Terrarium's Earth no chunk of a city's patch is carved, built or not: the mod ends this stage by
            // refilling its lakes and rivers to the level of the ground it remembers, and where the city's patch has
            // lowered that ground a whole chunk stood full of water on the hillside (the owner's Earth).
            if (earth && citySites.influencing(chunkX, chunkZ) != null)
                return;
            if (citySites.influencing(chunkX, chunkZ) == null || !isBuiltLot(context(chunk), chunkX, chunkZ)) {
                vanillaOverworld().applyCarvers(region, seed, vanillaOverworldRandom, biomeManager, structureManager, chunk, step);
                // Terrarium Expanded ends this stage by putting its Earth back: every block above its ground cleared,
                // then its lakes, swamps and rivers filled. That took the highway drawn at the fill stage with it —
                // half-step slabs gone (a pitted road), bridge decks deleted over the sea, roads through wetland
                // under water (the owner's first Earth, 2026-11-23). The road is drawn again over what it left.
                if (highways != null && earth)
                    drawHighways(context(chunk), chunk, true);
                // and the railway beside it, whose banks and viaducts went the same way: the track was left hanging
                // over the mod's ground (GitHub issue #17)
                if (railways != null && earth)
                    RailwayDrawing.draw(railways, context(chunk), chunk, true);
            }
        }
    }

    /**
     * Fills the chunk's biomes from CityWorld's own terrain instead of the flat plains a fixed source
     * would give — ocean in the deeps, beaches at the waterline, forest/hills/snowy peaks up the
     * mountains, and the cave pool underground — so grass, water and foliage colour follow the land.
     *
     * <p><b>This used to do the classifying itself, and that was the bug.</b> Vanilla's own
     * {@code createBiomes} is nothing but {@code fillBiomesFromNoise(biomeSource, sampler)}, so a
     * hand-rolled resolver here produced the right chunk and left {@code getNoiseBiome} a constant stub
     * — which is the method the <em>structure</em> pipeline consults, at an earlier chunk stage. Every
     * structure therefore saw "plains, at every height". Classification now lives in the biome source
     * where vanilla looks for it ({@link CityWorldBiomeLookup}), and this override does nothing but
     * make sure the context is built — and so handed to the source — before the fill runs.
     */
    @Override
    public CompletableFuture<ChunkAccess> createBiomes(Executor executor, RandomState randomState,
            Blender blender, StructureManager structureManager, ChunkAccess chunk) {
        context(chunk);
        if (vanillaTerrain())
            return vanillaOverworld().createBiomes(executor, vanillaOverworldRandom, blender, structureManager, chunk);
        return super.createBiomes(executor, randomState, blender, structureManager, chunk);
    }

    /**
     * Places structure starts — overridden only to build the context first.
     *
     * <p>This is the <em>earliest</em> chunk stage ({@code STRUCTURE_STARTS} runs before
     * {@code BIOMES}), and it is where {@code Structure.isValidBiome} calls
     * {@code getBiomeSource().getNoiseBiome(...)}. Without the context bound by now, the source would
     * answer with its fallback constant and every structure would be biome-gated against plains — which
     * is precisely the state this wave exists to fix. The chunk doubles as the {@code LevelHeightAccessor}
     * the context needs, which is why binding can happen here and not in {@link #createState}.
     */
    @Override
    public void createStructures(RegistryAccess registryAccess, ChunkGeneratorStructureState structureState,
            StructureManager structureManager, ChunkAccess chunk, StructureTemplateManager templateManager) {
        context(chunk);
        // In a vanilla-terrain world a city's patch (and the ring its ground blends across) starts no structure:
        // vanilla would seat a village on the raw land, and the land there is about to be moved. A structure that
        // starts outside and reaches in still places its pieces. Everything, for now — an underground structure
        // could be let through, and one stronghold in a ring of them may be lost to a city.
        if (vanillaTerrain() && citySites.influencing(chunk.getPos().getMinBlockX() >> 4,
                chunk.getPos().getMinBlockZ() >> 4) != null)
            return;
        StructureForecast local = forecast;
        if (local != null)
            local.bind();
        super.createStructures(registryAccess, structureState, structureManager, chunk, templateManager);
        if (vanillaTerrain() && works != null && !works.isEmpty())
            dropStartsOnHighways(chunk);
        // (as off the railways of CityWorld's own land: worldgen/CountryRail)
        CountryRail countryRail = context(chunk).countryRail;
        if (countryRail != null)
            countryRail.dropStarts(chunk);
        CountryHighways countryHighways = context(chunk).countryHighways; // (and off its highways between towns)
        if (countryHighways != null)
            countryHighways.dropStarts(chunk);
        // A set kept to the wild (settings structures.wildernessOnly, or #cityworld:wilderness_only) is taken back out
        // of a chunk the city would build: Arboria's ponds are structures, and every one of them cut a city in two
        // (a player's report, 2026-10-29). Done after vanilla's placement, with its own public setter, so the start
        // is INVALID where the planner's forecast (StructureForecast.compute) never offered it either, and neither
        // reserves nor builds. The plan's "would build" is judged from the terrain alone (CityWorldGenerator
        // .isWildernessAt), since the plan itself asks the forecast.
        // The judgement is asked only for a chunk that has such a start: it is a dry plan of the whole platmap, and asked
        // first, every platmap that generated paid for one beside its real plan (a wide load, 2026-12-22).
        if (!wildernessOnlyStructures.isEmpty()) {
            Boolean wild = null;
            for (var start : java.util.List.copyOf(chunk.getAllStarts().entrySet()))
                if (start.getValue().isValid() && wildernessOnlyStructures.contains(start.getKey())) {
                    if (wild == null)
                        wild = isWildernessAt(chunk, chunk.getPos().x, chunk.getPos().z);
                    if (wild) { // the measurement's control: a tagged start born where it may stay
                        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.debug("CityWorld: {} stays, the wild at chunk {}",
                                start.getKey().getClass().getSimpleName(), chunk.getPos());
                        continue;
                    }
                    chunk.setStartForStructure(start.getKey(),
                            net.minecraft.world.level.levelgen.structure.StructureStart.INVALID_START);
                    me.daddychurchill.CityWorld.CityWorldMod.LOGGER.debug("CityWorld: kept {} out of the city at chunk {}",
                            start.getKey().getClass().getSimpleName(), chunk.getPos());
                }
        }
    }

    /** Structure sets kept to the wild, set by set; {@code structures.wildernessOnly} keeps every placed set there. */
    public static final TagKey<StructureSet> WILDERNESS_ONLY_STRUCTURE_SETS = TagKey.create(Registries.STRUCTURE_SET,
            new ResourceLocation("cityworld", "wilderness_only"));
    private volatile boolean wildernessOnlyAll;
    private volatile java.util.Set<ResourceKey<StructureSet>> wildernessOnlySets = java.util.Set.of();
    private volatile java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> wildernessOnlyStructures = java.util.Set.of();

    /** Whether this set may only start in the wild (the forecast asks before it computes a start). */
    public boolean keepsOutOfCities(Holder<StructureSet> set) {
        return wildernessOnlyAll || set.unwrapKey().map(wildernessOnlySets::contains).orElse(false);
    }

    /** Whether the land at this chunk is wild to the planner. On vanilla land everything outside a city site is (and
     *  a site starts no structure at all, above). */
    public boolean isWildernessAt(LevelHeightAccessor level, int chunkX, int chunkZ) {
        if (vanillaTerrain())
            return true;
        return context(level).isWildernessAt(chunkX, chunkZ);
    }

    /**
     * The structure-set tag that says which vanilla and mod structures a CityWorld world keeps by default;
     * a world's own {@link CityWorldSettingsData.Structures} lists (the Customize screen's Structures page)
     * add to it and take from it, set by set — see {@link #onlyAllowed}.
     *
     * <p>Shipped as {@code data/cityworld/tags/worldgen/structure_set/allowed.json} with strongholds,
     * trial chambers, ancient cities, the Nether's and the End's sets and several mods' as optional
     * entries. A datapack can widen it — including to a <em>mod's</em> structure set — with no code
     * change, which is the same seam the block palettes use.
     *
     * <p><b>Absent means none.</b> If the tag is missing, no vanilla structure places: an empty tag
     * fails to today's behaviour rather than silently letting villages and mineshafts loose in a world
     * that builds its own.
     */
    public static final TagKey<StructureSet> ALLOWED_STRUCTURE_SETS = TagKey.create(Registries.STRUCTURE_SET,
            new ResourceLocation("cityworld", "allowed"));

    /**
     * Selectively re-enables vanilla structures — CityWorld builds its own cities, but it has no
     * stronghold, and no stronghold means no End portal and nothing for an eye of ender to find.
     *
     * <p><b>Why {@code createForNormal} and not the {@code createForFlat} this used to call.</b> The
     * flat factory takes a stream of sets, which looks like the natural way to pass a chosen few — but
     * it also hardcodes {@code 0L} as the <em>concentric-rings seed</em>, where the normal factory
     * passes the level seed. That seed is exactly what positions strongholds, so the flat path would
     * put every CityWorld world's strongholds in identical places. The constructor taking both seeds is
     * private, so the selective-and-correctly-seeded combination has to come from somewhere else.
     *
     * <p>It comes from {@link #onlyAllowed}: {@code createForNormal} reads the lookup through
     * {@code listElements()} and nothing else, so a filtering delegate gives us both halves with no
     * access transformer. Vanilla then does the rest of the work itself — both factories drop any set
     * whose biomes the biome source cannot produce, so a structure we allow but cannot host (ancient
     * cities, before the biome source could emit {@code deep_dark}) excludes itself.
     */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> lookup,
            RandomState randomState, long seed) {
        // Doubles as the one place vanilla tells a ChunkGenerator its world seed — see context().
        if (this.levelSeedKnown && this.levelSeed != seed) {
            this.vanillaEnd = null; // a different world: its End noise is not this one's
            this.vanillaOverworld = null; // ...nor its overworld noise, nor its cities
        }
        this.levelSeed = seed;
        this.levelSeedKnown = true;
        // The End's biomes come from its noise, and structure placement asks for biomes before any chunk exists:
        // a /locate (or the probe's) on a dimension nobody has visited found no end city in 87,000 candidate
        // cells, because an unbound source answers "barrens" and barrens hold none. Bind now, not at first chunk.
        if (isEnd() && net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer() != null) {
            var vanilla = vanillaEnd();
            if (this.biomeSource instanceof CityWorldEndBiomeSource endBiomes)
                endBiomes.bindTerrain(endTerrain, vanilla.getBiomeSource());
        }
        // A twin places what its source places: the Customize screen edits one settings object, the overworld's,
        // and its Structures page lists the Nether's and the End's sets beside the overworld's.
        CityWorldChunkGenerator twin = twinSource(false);
        CityWorldSettingsData.Structures choice = (twin != null ? twin : this).resolvedSettings().structures();
        // A world with deep oceans places vanilla's ocean structures in them (a deny in the settings still wins).
        // Added here rather than to #cityworld:allowed, which every world reads, so a world made before 7.0 keeps
        // placing exactly what it did.
        if (deepOceansHere(twin))
            choice = choice.alsoAllowing(OCEAN_STRUCTURE_SETS);
        // A vanilla-terrain world places vanilla's structures by vanilla's own noise (strongholds search biomes
        // through the random state), and keeps every structure set its settings do not turn off: the wild is a
        // normal world. The noise must exist now, not at first chunk — see the End above.
        boolean vanillaNow = vanillaTerrain() && net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer() != null;
        if (vanillaNow)
            vanillaOverworld();
        // The pack's overworld biomes for CityWorld's own land, offered before possibleBiomes() memoises (createForNormal
        // asks it): Terralith's and Grand Terrain's biomes live inline in the minecraft:normal preset, nowhere else.
        if (!vanillaTerrain() && this.biomeSource instanceof CityWorldClimateBiomeSource climate
                && net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer() != null)
            climate.offerPreset(PresetBiomes.points(
                    net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().registryAccess(),
                    resolvedSettings().world().packPreset()));
        // A world made with 7.3 or later places every installed set but #cityworld:off_by_default's, and keeps them
        // all to the wild (below), where its settings do not say otherwise; an older one keeps to #cityworld:allowed.
        boolean fresh = wideStructures();
        StructureBase base = vanillaTerrain() ? StructureBase.EVERY
                : choice.placesAll(fresh) ? StructureBase.WIDE : StructureBase.TAG;
        boolean wildOnly = choice.wildOnly(fresh);
        ChunkGeneratorStructureState state = ChunkGeneratorStructureState.createForNormal(
                vanillaNow ? vanillaOverworldRandom : randomState, seed, this.biomeSource,
                onlyAllowed(lookup, choice, base));
        // which of the placed sets keep to the wild (see createStructures): all of them, or the tag's
        {
            HolderSet<StructureSet> tagged = lookup.get(WILDERNESS_ONLY_STRUCTURE_SETS)
                    .<HolderSet<StructureSet>>map(named -> named).orElseGet(HolderSet::direct);
            java.util.Set<ResourceKey<StructureSet>> keys = new java.util.HashSet<>();
            java.util.Set<net.minecraft.world.level.levelgen.structure.Structure> kept = new java.util.HashSet<>();
            for (Holder<StructureSet> set : state.possibleStructureSets())
                // never a concentric-ring set (strongholds): vanilla's /locate and the eyes of ender answer from the
                // ring layout whether or not the start exists, so removing one would send a player to nothing
                if ((wildOnly || tagged.contains(set)
                        || me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.wildByData(set)) && !(set.value().placement()
                        instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement)) {
                    set.unwrapKey().ifPresent(keys::add);
                    for (StructureSet.StructureSelectionEntry e : set.value().structures())
                        kept.add(e.structure().value());
                }
            wildernessOnlyAll = wildOnly;
            wildernessOnlySets = java.util.Set.copyOf(keys);
            wildernessOnlyStructures = java.util.Set.copyOf(kept);
            if (!kept.isEmpty())
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info("CityWorld: {} structure set(s) keep to the wild{}",
                        keys.size(), wildOnly ? choice.wildernessOnly().isPresent() ? " (structures.wildernessOnly)"
                                : " (every set: a world made with 7.3 or later)"
                                : " (#cityworld:wilderness_only, cityworld:placed_sets)");
            // what the data map decided, once per world: a server log should say where villages came from
            java.util.List<String> byData = new java.util.ArrayList<>();
            for (Holder<StructureSet> set : state.possibleStructureSets()) {
                var placed = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.placedSetFor(set);
                if (placed != null && placed.allow() && !tagged.contains(set))
                    set.unwrapKey().ifPresent(k -> byData.add(k.location().toString()));
            }
            if (!byData.isEmpty())
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                        "CityWorld: {} structure set(s) placed by the cityworld:placed_sets data map ({}): {}",
                        byData.size(), environment.orElse("overworld"), byData);
        }
        if (!choice.allow().isEmpty() || !choice.deny().isEmpty()) {
            // What a server owner needs to see once: the lists were read, and which ids name nothing here
            // (a set of a mod that is not installed is normal in a shared settings file, and ignored).
            List<String> absent = Stream.concat(choice.allow().stream(), choice.deny().stream())
                    .filter(id -> {
                        ResourceLocation parsed = ResourceLocation.tryParse(id);
                        return parsed == null
                                || lookup.get(ResourceKey.create(Registries.STRUCTURE_SET, parsed)).isEmpty();
                    }).toList();
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                    "CityWorld: structure settings ({}) allow {} deny {} -> {} structure sets placed{}",
                    environment.orElse("overworld"), choice.allow(), choice.deny(), state.possibleStructureSets().size(),
                    absent.isEmpty() ? "" : "; not installed: " + absent);
        }
        this.structureState = state;
        this.forecast = new StructureForecast(this, state);
        return state;
    }

    /**
     * The world's structure placements, kept so the <em>planner</em> can ask where structures are going
     * before it lays a city on one. Vanilla hands this out exactly once per world, here, and never
     * offers it to a {@code ChunkGenerator} again — so catching it on the way past is the only way the
     * planning side can ever see it. Read by {@link StructureReservations}; see there for why the
     * question is answerable with no chunk, no terrain and no biomes.
     */
    private volatile ChunkGeneratorStructureState structureState;

    /** SPIKE: the world's structure state, for {@link StructureForecast}. */
    public ChunkGeneratorStructureState structureState() {
        return structureState;
    }

    /**
     * What vanilla will place, computed ahead of any chunk -- see {@link StructureForecast}. Built with
     * the structure state in {@link #createState}, so it exists before the first platmap is planned.
     */
    private volatile StructureForecast forecast;

    public StructureForecast forecast() {
        return forecast;
    }

    /**
     * The structure-set registry as seen through {@link #ALLOWED_STRUCTURE_SETS} — every element not in
     * the tag simply isn't there.
     *
     * <p>Only {@code listElements()} actually needs filtering ({@code createForNormal} calls nothing
     * else), but {@code get(ResourceKey)} is filtered too so the view can't answer inconsistently if a
     * future vanilla version starts asking that way instead.
     */
    public static HolderLookup<StructureSet> onlyAllowed(HolderLookup<StructureSet> all,
            CityWorldSettingsData.Structures choice) {
        return onlyAllowed(all, choice, StructureBase.TAG);
    }

    /**
     * What a world places before its own allow and deny lists: {@link #TAG} only the sets in
     * {@code #cityworld:allowed} (every world made before 7.3, and the styles that are a terrain); {@link #WIDE}
     * every installed set but those in {@code #cityworld:off_by_default} (mineshafts: CityWorld digs its own mines,
     * and vanilla's cut through sewers, subways and basements) that {@code #cityworld:allowed} does not hold; {@link #EVERY} every set (a vanilla-terrain world).
     */
    public enum StructureBase {
        TAG, WIDE, EVERY
    }

    /** The structure sets a {@link StructureBase#WIDE} world leaves out until its settings allow them. */
    public static final TagKey<StructureSet> OFF_BY_DEFAULT_STRUCTURE_SETS = TagKey.create(Registries.STRUCTURE_SET,
            new ResourceLocation("cityworld", "off_by_default"));

    /**
     * Whether {@code base} holds this set, the {@code cityworld:placed_sets} data map having the last word
     * ({@code CityWorldDataMaps.placedByData}).
     */
    public static boolean inBase(HolderLookup<StructureSet> all, Holder<StructureSet> set, StructureBase base) {
        boolean in = switch (base) {
            case EVERY -> true;
            // a set a pack tags as allowed is placed although it is off by default: the pack said so
            case WIDE -> !all.get(OFF_BY_DEFAULT_STRUCTURE_SETS).map(off -> off.contains(set)).orElse(false)
                    || all.get(ALLOWED_STRUCTURE_SETS).map(tag -> tag.contains(set)).orElse(false);
            case TAG -> all.get(ALLOWED_STRUCTURE_SETS).map(tag -> tag.contains(set)).orElse(false);
        };
        return me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.placedByData(set, in);
    }

    /** The structure sets a world with deep oceans adds: the ones vanilla puts in and beside its oceans. */
    public static final java.util.List<String> OCEAN_STRUCTURE_SETS = java.util.List.of(
            "minecraft:ocean_monuments", "minecraft:ocean_ruins", "minecraft:shipwrecks", "minecraft:buried_treasures");

    /**
     * Whether this dimension has 7.0's deep oceans, decided without the per-world context (which does not exist yet
     * when the structure state is made): the overworld of a CityWorld-land world stamped with oceans, whose settings
     * leave them on, in a style built on the plain terrain that keeps its seas (Destroyed drains them). The shaper's
     * own test ({@code ShapeProvider_Normal.oceansWanted}) also checks the seas toggle; with seas off there is no
     * ocean for the sets to find, and vanilla's biome checks place nothing.
     */
    private boolean deepOceansHere(CityWorldChunkGenerator twin) {
        // a twin (the /cityworld city before the fall) is judged by the world it copies, as its terrain is
        CityWorldChunkGenerator source = twin != null ? twin : this;
        if (!overworld || vanillaTerrain() || !oceansStamped() || Boolean.getBoolean("cityworld.oceans.off")
                || !source.resolvedSettings().cities().oceans().enabled())
            return false;
        return switch (source.resolvedStyle()) {
            case MODERN, APOCALYPSE, CLASSIC, SPARSE -> true;
            default -> false;
        };
    }

    /** @param base what counts as placed before the world's own lists, see {@link StructureBase} */
    public static HolderLookup<StructureSet> onlyAllowed(HolderLookup<StructureSet> all,
            CityWorldSettingsData.Structures choice, StructureBase base) {
        // The world's own allow/deny lists (settings "structures") overrule the base, set by set. An absent tag is
        // an empty one: no vanilla structures under TAG, nothing left out under WIDE.
        // The cityworld:placed_sets data map adds to the base (or takes from it) under a condition — villages
        // when Cobblemon is installed (CityWorldDataMaps.PlacedSet); the world's own lists still win.
        java.util.function.Predicate<Holder.Reference<StructureSet>> allowed = set -> choice
                .allows(set.key().location().toString(), inBase(all, set, base));
        return new HolderLookup<>() {
            @Override
            public Stream<Holder.Reference<StructureSet>> listElements() {
                return all.listElements().filter(allowed);
            }

            @Override
            public Stream<HolderSet.Named<StructureSet>> listTags() {
                return all.listTags();
            }

            @Override
            public Optional<Holder.Reference<StructureSet>> get(ResourceKey<StructureSet> key) {
                return all.get(key).filter(allowed);
            }

            @Override
            public Optional<HolderSet.Named<StructureSet>> get(TagKey<StructureSet> key) {
                return all.get(key);
            }
        };
    }

    /**
     * Draws the city.
     *
     * <p>This is the decoration pass, and it is where CityWorld actually builds — not
     * {@link #fillFromNoise}. The split is upstream's own: its {@code ChunkGenerator} only ever
     * shaped terrain, and a separate {@code BlockPopulator} laid down the roads, buildings, sewers
     * and bridges afterwards. {@code RoadLot.generateActualChunk} is literally empty, with the
     * comment "moved to other chunk generator"; all 1,600-odd lines of road live in
     * {@code generateActualBlocks}, which needs a <em>live</em> level rather than a raw chunk.
     * {@code applyBiomeDecoration} is the modern equivalent: it runs at the decoration stage and
     * hands us a {@link WorldGenLevel}, which is exactly what {@link RealBlocks} was built to take.
     *
     * <p>Vanilla's own biome decoration (trees, flowers, ores, lakes) is suppressed by not calling
     * {@code super} — CityWorld places its own.
     *
     * <p>Neighbour access is the constraint to respect here (PORTING.md, top risk #2): a
     * {@code WorldGenRegion} only permits writes within a small radius of the chunk being decorated.
     * {@code RealBlocks} already refuses to look past its own chunk edge, which is what makes this
     * legal — and is why the {@code RealBlocks}/{@code RelativeBlocks} split matters more now than
     * it did under Bukkit.
     */
    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk,
            StructureManager structureManager) {
        // The central zone decorates as vanilla's End: the obsidian pillars (an end_spike feature of the
        // the_end biome) and the spawn platform, which the dragon fight looks for.
        if (inEndCentre(chunk) || endStructureHere(structureManager, chunk)) {
            super.applyBiomeDecoration(level, chunk, structureManager);
            return;
        }
        CityWorldGenerator context = context(level);
        ChunkPos pos = chunk.getPos();

        // A vanilla-terrain world: vanilla decorates every chunk but a built lot — trees, lakes, ores, structures —
        // and a built lot is drawn through a level raised to its city's own height (ShiftedRegion), then given
        // the two slices of vanilla's pass a city wants: structure pieces reaching in from outside, and ore.
        if (vanillaTerrain()) {
            int chunkX = pos.getMinBlockX() >> 4, chunkZ = pos.getMinBlockZ() >> 4;
            CitySites.Site site = citySites.influencing(chunkX, chunkZ);
            if (site == null || !isBuiltLot(context, chunkX, chunkZ)) {
                super.applyBiomeDecoration(SubwayFence.of(level, subwayBand(context)), chunk, structureManager);
                // a natural bank's one plank jetty, where the bank as it now stands has water for one
                if (site != null && citySites.isCityChunk(chunkX, chunkZ)
                        && context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ)
                                instanceof me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot bank && bank.isNaturalBank())
                    bank.drawJetty(context, new RealBlocks(context, ShiftedRegion.of(level, citySites.shift(site)), pos));
                if (highways != null)
                    sweepHighways(context, level, chunk);
                if (railways != null)
                    RailwayDrawing.sweep(railways, context, level, chunk);
                if (highways != null)
                    wearHighways(context, level, chunk);
                return;
            }
            WorldGenLevel raised = ShiftedRegion.of(level, citySites.shift(site));
            context.beginDecoration(raised, pos);
            try {
                context.getPlatMap(chunkX, chunkZ).generateBlocks(new RealBlocks(context, raised, pos));
            } finally {
                context.endDecoration();
            }
            // a station's footpath that arrives at a narrow street walks on across its verge: laid here, after the
            // street is
            if (railways != null)
                RailwayDrawing.stepIn(railways, context, level, chunk);
            placeStructures(level, chunk, structureManager);
            placeUndergroundOres(level, chunk);
            return;
        }

        PlatMap platmap = context.getPlatMap(pos.x, pos.z);

        // Bind the thread-local demolition tool to this chunk's live level for the duration of the
        // pass, so lots that call generator.destroyWithin/destroyArea (castles, radio towers, oil
        // platforms, unfinished/decayed styles) actually chew holes. Released in finally so a worker
        // never carries a stale level into the next chunk.
        context.beginDecoration(level, pos);
        try {
            platmap.generateBlocks(new RealBlocks(context, level, pos));
        } finally {
            context.endDecoration();
        }

        // MODERN hybrid (trial): let vanilla decorate the WILD chunks — biome-appropriate trees,
        // flowers, coral, sugar cane, etc. for the biome CityWorld assigned — while city/road/structure
        // chunks stay wholly CityWorld-owned (no super). Each chunk is one lot, so a single NATURE-lot
        // check gates it; runs after CityWorld's own pass so vanilla's features sit on the finished
        // terrain. Vanilla's decoration respects the WorldGenRegion radius, so top risk #2 is its own
        // problem here, not ours.
        // Paint cave rock BEFORE any decoration — vanilla's sulfur spikes can only replace sulfur, so
        // the walls have to exist before either branch below tries to grow anything on them.
        paintCaveWalls(context, level, chunk);

        me.daddychurchill.CityWorld.Plats.PlatLot lot = platmap.getMapLot(pos.x, pos.z);
        // In the End the wild is vanilla's outright — its islands, so its chorus plants too — whatever the style.
        // (the same gate a lot asks through PlatLot.vanillaDecoratesHere, plus the End)
        boolean wild = lot != null && (lot.vanillaDecoratesHere(context)
                || isEnd() && lot.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE
                        && lot.allowsWildDecoration() && !context.isSiteCore(pos.x, pos.z)); // a reserved site is bare level ground for its owner

        if (wild) {
            // The full vanilla pass: biome-appropriate trees, flowers, coral, sugar cane — and the
            // structure pieces, which vanilla interleaves into the same step loop.
            super.applyBiomeDecoration(SubwayFence.of(level, subwayBand(context)), chunk, structureManager);
            // On iced peaks, vanilla's cold-biome decoration drops snow layers onto our packed/blue
            // ice — the illegal, cascading state the MODERN icecap exists to avoid. Strip any that
            // landed on ice. Only peak lots pay for the scan.
            if (lot != null && lot.getMaxTerrainY() > context.snowLevel)
                stripSnowOnIce(chunk);
        } else {
            // City / road / structure / construct chunks skip the full wild pass (no trees, lakes or
            // springs carving into the build) — but they must still get the two slices of it that a
            // city wants: the vanilla structures allowed by the tag, and ore.
            placeStructures(level, chunk, structureManager);
            // Ore: just the UNDERGROUND_ORES step of the chunk's biome, so vanilla ore veins fill the
            // stone beneath the city exactly as they do in the wild. MODERN only, as before.
            if (context.isModernStyle())
                placeUndergroundOres(level, chunk);
            // Cave biomes decorate themselves — moss and glow berries in lush, dripstone clusters,
            // sculk in the deep dark, sulfur on 26.2. See placeCaveDecoration.
            placeCaveDecoration(SubwayFence.of(level, subwayBand(context)), chunk);
        }

        // A buried structure that got a cavern (#cityworld:carve_cavern — bastions) gets a way down to it.
        drawCavernShafts(context, level, chunk, structureManager);

        // the railways of CityWorld's own land, over everything else of the chunk (worldgen/CountryRail)
        if (context.countryRail != null)
            CountryRailDrawing.draw(context.countryRail, context, level, chunk);
    }

    /**
     * The subway's depth in a chunk, {lowest, highest} y as built (its city's lift added in a vanilla-terrain world),
     * or null where the chunk carries none: what {@link SubwayFence} keeps vanilla's decoration out of. From two below
     * the lower level's floor to five over the upper level's roof, the whole chunk, the loops between the levels
     * included. Asks only what is worked out already ({@code Subway.known}): never plans. Null (no fence at all) in a
     * world with no subway.
     */
    private java.util.function.LongFunction<int[]> subwayBand(CityWorldGenerator context) {
        if (!me.daddychurchill.CityWorld.Support.Subway.planned(context)
                || context.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return null;
        return key -> {
            int cx = ChunkPos.getX(key), cz = ChunkPos.getZ(key);
            // only a chunk already worked out (never plans: one not yet drawn draws its tunnel over a neighbour's
            // feature itself, and asking would plan platmaps six away each way for every wild chunk)
            if (!context.getSettings().inCityRange(cx, cz))
                return null;
            var piece = me.daddychurchill.CityWorld.Support.Subway.known(context, cx, cz);
            if (piece == null)
                return null;
            // a train mod's metro: its long bends draw tunnel in chunks the plan has no piece in (the chunk was
            // drawn, so its lines are set out already)
            if (!piece.any() && (me.daddychurchill.CityWorld.integration.MetroKits.of(context) == null
                    || me.daddychurchill.CityWorld.integration.MetroKits.sweptThrough(context, cx, cz).isEmpty()))
                return null;
            int lift = 0;
            if (vanillaTerrain()) {
                CitySites.Site site = citySites.influencing(cx, cz);
                if (site == null)
                    return null;
                lift = citySites.shift(site);
            }
            return new int[] { me.daddychurchill.CityWorld.Support.Subway.nsFloor(context) - 2 + lift,
                    me.daddychurchill.CityWorld.Support.Subway.ewFloor(context) + me.daddychurchill.CityWorld.Support.Subway.HEIGHT + 5 + lift };
        };
    }

    /**
     * The surface tell for a structure buried in a carved cavern: a ruined blackstone shaft from the street down onto
     * its highest roof, drawn in the structure's start chunk after the city and the structure are both in place.
     *
     * <p>Why it exists: a bastion starts at absolute y 33 whatever the terrain, which in a full-height ruined-city
     * Nether is well under the streets. {@link #carveForStructures} gives it a cavern; this gives a player a reason
     * to find it — a broken 5x5 blackstone collar with a soul campfire at street level, and a ladder down.
     *
     * <p>Self-sizing: the bottom is the highest piece box under the shaft column, so nothing here assumes where a
     * structure sits. No shaft when that roof is within four blocks of the street (nothing to dig down to), or when
     * no piece lies under the column.
     */
    private void drawCavernShafts(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk,
            StructureManager structureManager) {
        try {
            var cavern = structureManager.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(CARVE_CAVERN);
            if (cavern.isEmpty())
                return;
            ChunkPos pos = chunk.getPos();
            List<net.minecraft.world.level.levelgen.structure.StructureStart> starts = structureManager.startsForStructure(pos,
                    structure -> cavern.get().stream().anyMatch(h -> h.value() == structure));
            for (net.minecraft.world.level.levelgen.structure.StructureStart start : starts) {
                if (!start.isValid())
                    continue;
                int street = context.streetLevel + 1;
                // Measured over 12 bastions: every one breaks the surface — start boxes y 29..32 up to y 75..102
                // against a y 64 street — because a tower or two punches up while the bulk (treasure, bridges,
                // stables) lies at y 33..55. So the shaft is not about finding the bastion; it is the way down to
                // that bulk. Of a 3x3 grid of columns over the start chunk, it takes the highest roof still four
                // under the street (the shortest climb, and never onto a tower).
                //
                // Searched over the whole footprint, not just the start chunk: in the start chunk alone only 2 of 12
                // sampled bastions found a low roof. The choice depends only on the start's pieces, so every chunk the
                // bastion touches picks the same column, and only the chunk that owns it draws — one shaft per
                // bastion. Candidate columns keep two blocks inside their chunk so the 5x5 never crosses a chunk edge.
                var footprint = start.getBoundingBox();
                int bestX = 0, bestZ = 0, roof = Integer.MIN_VALUE;
                for (int cx = footprint.minX() + 2; cx <= footprint.maxX() - 2; cx += 4)
                    for (int cz = footprint.minZ() + 2; cz <= footprint.maxZ() - 2; cz += 4) {
                        int inX = Math.floorMod(cx, 16), inZ = Math.floorMod(cz, 16);
                        if (inX < 2 || inX > 13 || inZ < 2 || inZ > 13)
                            continue;
                        int top = Integer.MIN_VALUE;
                        for (net.minecraft.world.level.levelgen.structure.StructurePiece piece : start.getPieces()) {
                            var box = piece.getBoundingBox();
                            // The ladder's 3x3 core must land on the piece; bastion pieces are often too narrow to
                            // hold the whole 5x5 collar, and demanding that left 5 of 12 sampled bastions shaftless.
                            if (box.minX() <= cx - 1 && box.maxX() >= cx + 1 && box.minZ() <= cz - 1 && box.maxZ() >= cz + 1)
                                top = Math.max(top, box.maxY());
                        }
                        if (top > roof && top < street - 4) {
                            roof = top;
                            bestX = cx;
                            bestZ = cz;
                        }
                    }
                if (roof == Integer.MIN_VALUE || (bestX >> 4) != (pos.getMinBlockX() >> 4) || (bestZ >> 4) != (pos.getMinBlockZ() >> 4))
                    continue;
                // Nothing to climb to if the surface sits at or under the roof we would land on.
                if (surfaceAt(level, bestX, bestZ, street) <= roof + 4)
                    continue;
                drawShaft(level, net.minecraft.util.RandomSource.create(level.getSeed()
                        ^ (((long) pos.getMinBlockX() << 32) ^ (pos.getMinBlockZ() & 0xffffffffL)) * 31L), bestX, bestZ,
                        roof + 1, street);
            }
        } catch (Throwable t) {
            // decoration must never break chunk generation
            LOGGER_STRUCTURES.error("CityWorld: cavern shaft failed for chunk {}", chunk.getPos(), t);
        }
    }

    /**
     * The real surface at a column: scan UP from below the planned street for the first two-tall air gap and take
     * the solid block under it. {@code streetLevel} is a planned datum, not this column's ground — building to it
     * left the bastion shaft short of the surface (owner, 2026-09-16). Same technique as the vault's entrance hut
     * ({@code VaultLot.groundedHutFloor}), and scanning up rather than down means an overhang cannot fool it.
     */
    private static int surfaceAt(WorldGenLevel level, int x, int z, int street) {
        // The heightmap, not a scan: scanning up from under the street (the vault hut's trick, which works
        // because its column is solid rock) stopped inside this bastion's own cavern — campfires landed at y 50
        // under a y 76 surface (measured 2026-09-16). WORLD_SURFACE is the first free Y above the column, so the
        // top solid block is one below it.
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        return top > level.getMinBuildHeight() ? top : street;
    }

    private static void drawShaft(WorldGenLevel level, net.minecraft.util.RandomSource random, int cx, int cz, int bottom,
            int street) {
        var bricks = net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        var cracked = net.minecraft.world.level.block.Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        var gilded = net.minecraft.world.level.block.Blocks.GILDED_BLACKSTONE.defaultBlockState();
        var light = net.minecraft.world.level.block.Blocks.SHROOMLIGHT.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var ladder = net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.SOUTH);
        net.minecraft.core.BlockPos.MutableBlockPos at = new net.minecraft.core.BlockPos.MutableBlockPos();
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS;
        // Build to this column's real ground, not the planned street.
        street = surfaceAt(level, cx, cz, street);
        for (int y = bottom; y <= street + 1; y++)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    at.set(cx + dx, y, cz + dz);
                    boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    if (!wall) {
                        // the ladder hangs on the north wall's inner face, down the middle
                        level.setBlock(at, dx == 0 && dz == -1 && y <= street ? ladder : air, flags);
                    } else if (y > street) {
                        // a broken collar above the street: about half the ring stands
                        if (random.nextBoolean())
                            level.setBlock(at, random.nextInt(6) == 0 ? cracked : bricks, flags);
                    } else if (dx == 0 && dz == -2) {
                        level.setBlock(at, bricks, flags); // the ladder's backing, never missing
                    } else {
                        int roll = random.nextInt(40);
                        level.setBlock(at, (y - bottom) % 8 == 4 && roll < 10 ? light
                                : roll < 12 ? cracked : roll == 12 ? gilded : bricks, flags);
                    }
                }
        // the tell: a soul campfire burning on the collar's north corner
        at.set(cx - 2, street + 2, cz - 2);
        level.setBlock(at.below(), bricks, flags);
        level.setBlock(at, net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE.defaultBlockState(), flags);
    }

    /**
     * Lets a cave biome under a city grow its own character — the decoration half of the cave pool.
     *
     * <p>Once the biome map became 3D, this is nearly free: {@code PlacedFeature.placeWithBiomeCheck}
     * asks whether the biome <em>at the position</em> has the feature, so vanilla's own lush/dripstone/
     * sculk/sulfur features confine themselves to the patches without CityWorld knowing anything about
     * what they place. A new cave type — vanilla's or a mod's — decorates itself the moment it joins
     * {@code #cityworld:cave_pool}.
     *
     * <p><b>⚠ Why this cannot simply run a generation step.</b> The obvious implementation — run
     * {@code UNDERGROUND_DECORATION} the way {@link #placeUndergroundOres} runs {@code UNDERGROUND_ORES}
     * — gets lush caves wrong and cities badly wrong:
     * <ul>
     *   <li>Lush caves put <em>nothing</em> in {@code UNDERGROUND_DECORATION}. Their whole vocabulary
     *       ({@code lush_caves_vegetation}, {@code cave_vines}, {@code spore_blossom},
     *       {@code rooted_azalea_tree}) is in {@code VEGETAL_DECORATION}.
     *   <li>But {@code VEGETAL_DECORATION} is also the step that plants <em>trees</em> — and
     *       {@code dripstone_caves} and {@code deep_dark} both list {@code trees_plains},
     *       {@code flower_plains} and {@code patch_pumpkin} in it. Vanilla gets away with that because
     *       those biomes are never at the surface. Running the step on a city chunk would sprout trees
     *       on the roads.
     * </ul>
     *
     * <p>So the pass is keyed on <em>features</em>, not steps: {@link #caveOnlyFeatures} keeps only the
     * features that no non-cave biome in this world also has. {@code lush_caves_vegetation} survives
     * (only lush caves has it); {@code trees_plains} does not (plains has it too). The biome check then
     * confines what is left to the patches.
     */
    private void placeCaveDecoration(WorldGenLevel level, ChunkAccess chunk) {
        try {
            List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> features = caveOnlyFeatures();
            // A realm with no cave pool (the Nether, the End) still has underground to fill: run what the
            // chunk's OWN biomes put underground. Without this the Nether's caves were bare and — because the
            // same two steps carry them — BoP's orpiment buds, blackstone spines, flesh tendons, willow trees
            // and rose quartz never appeared anywhere but a wild nature lot (owner, in game, 2026-09-16).
            if (features.isEmpty())
                features = ownBiomeUndergroundFeatures(chunk);
            else if (!containsCaveBiome(chunk))
                return;
            if (features.isEmpty())
                return;

            net.minecraft.core.SectionPos sectionPos = net.minecraft.core.SectionPos.of(chunk.getPos(),
                    level.getMinSection());
            BlockPos origin = sectionPos.origin();
            net.minecraft.world.level.levelgen.WorldgenRandom random =
                    new net.minecraft.world.level.levelgen.WorldgenRandom(
                            new net.minecraft.world.level.levelgen.XoroshiroRandomSource(level.getSeed()));
            long decoSeed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());

            int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal();
            int index = 0;
            for (Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature> feature : features) {
                random.setFeatureSeed(decoSeed, index++, step);
                feature.value().placeWithBiomeCheck(level, this, random, origin);
            }
        } catch (Throwable t) {
            // cave decoration must never break chunk generation
        }
    }

    /**
     * Skins the cave walls of a patch whose biome needs its rock painted rather than decorated —
     * sulfur caves, today. See {@link CaveRegions#wallRockFor} for why that is a real distinction and not
     * an optimisation.
     *
     * <p>Only stone that is actually <em>exposed to the cave</em> is replaced, so this reads as a lining
     * on the walls, floor and ceiling rather than a solid block of sulfur buried in the rock. Restricted
     * to {@code #base_stone_overworld} so it can never eat a CityWorld build, an ore vein, or bedrock.
     *
     * <p>Runs before both decoration branches: vanilla's sulfur spikes only replace sulfur, so the rock
     * must be there first or the features silently no-op — which is exactly how this bug presented, as a
     * biome with fog and water colour and nothing else.
     */
    private void paintCaveWalls(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
        if (!(this.biomeSource instanceof CityWorldBiomes cityBiomes))
            return;
        try {
            CaveRegions.Pool pool = cityBiomes.cavePool();
            if (pool.isEmpty())
                return;
            ChunkPos pos = chunk.getPos();
            int originX = pos.getMinBlockX(), originZ = pos.getMinBlockZ();
            long seed = context.getWorldSeed();
            int bottom = chunk.getMinBuildHeight() + 1;
            int top = Math.min((chunk.getMaxBuildHeight() - 1), context.seaLevel);
            net.minecraft.core.BlockPos.MutableBlockPos cursor = new net.minecraft.core.BlockPos.MutableBlockPos();
            java.util.Map<String, net.minecraft.world.level.block.state.BlockState> rocks = new java.util.HashMap<>();

            for (int dx = 0; dx < 16; dx++)
                for (int dz = 0; dz < 16; dz++) {
                    int x = originX + dx, z = originZ + dz;
                    // Cheap reject: the column's cave type is fixed, so one question answers the column.
                    // (the same deep-ocean answer the biome lookup gives, so paint and biome agree on the owner)
                    boolean deepOcean = CaveRegions.underDeepOcean(context, context.getNaturalBlockY(x, z));
                    if (!pool.paintsWalls(seed, x, z, deepOcean))
                        continue;
                    // Alex's Caves' rock is the whole column (its surface rules replace every stone in the
                    // biome), vanilla's sulfur is a lining; see CaveRegions.SOLID_ROCK.
                    boolean solid = pool.paintsSolid(seed, x, z, deepOcean);
                    for (int y = bottom; y <= top; y++) {
                        String rockId = pool.wallRockAt(seed, x, y, z, deepOcean);
                        if (rockId == null)
                            continue;
                        cursor.set(x, y, z);
                        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(cursor);
                        if (!state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD))
                            continue;
                        if (!solid && !touchesCaveAir(level, cursor))
                            continue;
                        net.minecraft.world.level.block.state.BlockState rock = rocks.computeIfAbsent(rockId,
                                id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                        .getOptional(ResourceLocation.parse(id))
                                        .map(net.minecraft.world.level.block.Block::defaultBlockState)
                                        .orElse(null));
                        if (rock == null)
                            continue; // this version has no such block (sulfur/cinnabar before 26.2)
                        level.setBlock(cursor, rock, net.minecraft.world.level.block.Block.UPDATE_NONE);
                    }
                }
        } catch (Throwable t) {
            // cave skinning must never break chunk generation
        }
    }

    /** Whether this solid block has cave air (or water) against any face — i.e. it is a cave surface. */
    private static boolean touchesCaveAir(WorldGenLevel level,
            net.minecraft.core.BlockPos.MutableBlockPos cursor) {
        int x = cursor.getX(), y = cursor.getY(), z = cursor.getZ();
        for (net.minecraft.core.Direction face : net.minecraft.core.Direction.values()) {
            cursor.set(x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
            net.minecraft.world.level.block.state.BlockState neighbour = level.getBlockState(cursor);
            if (neighbour.isAir() || neighbour.getFluidState().is(net.minecraft.world.level.material.Fluids.WATER)) {
                cursor.set(x, y, z);
                return true;
            }
        }
        cursor.set(x, y, z);
        return false;
    }

    /** Whether any section of this chunk carries a cave-pool biome — cheap gate before doing the work. */
    private boolean containsCaveBiome(ChunkAccess chunk) {
        if (!(this.biomeSource instanceof CityWorldBiomes cityBiomes))
            return false;
        java.util.Set<Holder<Biome>> pool = cityBiomes.cavePool().biomes()
                .collect(java.util.stream.Collectors.toSet());
        if (pool.isEmpty())
            return false;
        boolean[] found = { false };
        for (net.minecraft.world.level.chunk.LevelChunkSection section : chunk.getSections()) {
            section.getBiomes().getAll(b -> {
                if (pool.contains(b))
                    found[0] = true;
            });
            if (found[0])
                return true;
        }
        return false;
    }

    /**
     * The underground features of the biomes actually present in this chunk — for a dimension with no cave
     * pool of its own.
     *
     * <p><b>Two steps only.</b> {@code UNDERGROUND_DECORATION} and {@code LOCAL_MODIFICATIONS} are where the
     * Nether keeps its character (vanilla's glowstone and magma; BoP's orpiment fumaroles, obsidian splatter,
     * blackstone spines, flesh tendons, willow undergrowth, large rose quartz). {@code VEGETAL_DECORATION} is
     * deliberately left out here: those features anchor to the heightmap, so running them on a city chunk
     * would decorate its rooftops.
     */
    private List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> ownBiomeUndergroundFeatures(
            ChunkAccess chunk) {
        java.util.LinkedHashSet<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> found =
                new java.util.LinkedHashSet<>();
        java.util.Set<Holder<Biome>> seen = new java.util.HashSet<>();
        for (net.minecraft.world.level.chunk.LevelChunkSection section : chunk.getSections())
            section.getBiomes().getAll(seen::add);
        for (Holder<Biome> biome : seen) {
            List<net.minecraft.core.HolderSet<net.minecraft.world.level.levelgen.placement.PlacedFeature>> byStep =
                    biome.value().getGenerationSettings().features();
            for (int step : UNDERGROUND_STEPS)
                if (step < byStep.size())
                    byStep.get(step).forEach(found::add);
        }
        return List.copyOf(found);
    }

    /** See {@link #ownBiomeUndergroundFeatures}: the two steps that are safe to run on any chunk. */
    private static final int[] UNDERGROUND_STEPS = {
            net.minecraft.world.level.levelgen.GenerationStep.Decoration.LOCAL_MODIFICATIONS.ordinal(),
            net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal() };

    /** Memoized; see {@link #caveOnlyFeatures}. */
    private volatile List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> caveOnlyFeatures;

    /**
     * The features that belong to cave-pool biomes and to <em>nothing else this world can generate</em>.
     *
     * <p>The exclusion is what makes the pass safe on a city chunk (see {@link #placeCaveDecoration}),
     * and it is computed against {@code possibleBiomes()} rather than a hardcoded list, so it stays
     * correct as the palette or the pool changes. Shared features are the deliberate cost:
     * {@code glow_lichen} and {@code amethyst_geode} are in half the overworld, so they are dropped
     * here — the wild pass still places them normally.
     */
    public List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> caveOnlyFeatures() {
        List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> local = caveOnlyFeatures;
        if (local != null)
            return local;
        synchronized (this) {
            if (caveOnlyFeatures != null)
                return caveOnlyFeatures;
            List<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> built = List.of();
            if (this.biomeSource instanceof CityWorldBiomes cityBiomes) {
                java.util.Set<Holder<Biome>> pool = cityBiomes.cavePool().biomes()
                        .collect(java.util.stream.Collectors.toSet());
                // Everything a non-cave biome of this world can place, in the three steps a cave biome
                // keeps its character in.
                java.util.Set<net.minecraft.world.level.levelgen.placement.PlacedFeature> elsewhere =
                        new java.util.HashSet<>();
                for (Holder<Biome> biome : this.biomeSource.possibleBiomes())
                    if (!pool.contains(biome))
                        collectStepHolders(biome, CAVE_POOL_STEPS, h -> elsewhere.add(h.value()));
                java.util.LinkedHashSet<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> keep =
                        new java.util.LinkedHashSet<>();
                for (Holder<Biome> biome : pool)
                    collectStepHolders(biome, CAVE_POOL_STEPS, h -> {
                        if (!elsewhere.contains(h.value()))
                            keep.add(h);
                    });
                built = List.copyOf(keep);
            }
            caveOnlyFeatures = built;
            return built;
        }
    }

    /**
     * The steps the cave-pool pass reads: every decoration step but {@code UNDERGROUND_ORES}, which
     * {@link #placeUndergroundOres} already runs for the chunk's bottom biome (a cave band that reaches
     * bedrock, as Alex's Caves' do, is that biome).
     *
     * <p>Until 2026-09-24 this was three steps -- LOCAL_MODIFICATIONS (large dripstone),
     * UNDERGROUND_DECORATION (dripstone clusters, sculk) and VEGETAL_DECORATION (all of lush caves) --
     * with fluid springs deliberately excluded because they carve water into whatever is above them.
     * Wider now because a modded cave biome keeps its character wherever its author put it. Alex's Caves spreads its look across LAKES (acid lakes), UNDERGROUND_STRUCTURES
     * (magnetic ruins), SURFACE_STRUCTURES (ice-cream scoops, the subterranodon roost), STRONGHOLDS
     * (lollipops, thornwood trees, the caveman house -- yes, the strongholds step), FLUID_SPRINGS
     * (magnetic nodes, acid vents, the amber monolith) and TOP_LAYER_MODIFICATION (sulfur stacks, the
     * nuclear siren); on the three steps alone magnetic caves would have kept one feature (tesla bulb)
     * and toxic caves one (underweed). Safe for the same reason the narrow set was: only features NO
     * surface biome can place survive the filter, and every survivor is still biome-checked at its
     * position, so a surface-height placement under a city lands in the surface biome and skips.
     * The springs are safe for the same reason. The Nether and End keep {@link #UNDERGROUND_STEPS}: their
     * own-biome pass was tuned in a playtest and fluid springs there would flood the ruined city.
     */
    private static final int[] CAVE_POOL_STEPS = java.util.stream.IntStream
            .range(0, net.minecraft.world.level.levelgen.GenerationStep.Decoration.values().length)
            .filter(step -> step != net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal())
            .toArray();

    private static void collectStepHolders(Holder<Biome> biome, int[] steps,
            java.util.function.Consumer<Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature>> sink) {
        List<net.minecraft.core.HolderSet<net.minecraft.world.level.levelgen.placement.PlacedFeature>> byStep =
                biome.value().getGenerationSettings().features();
        for (int step : steps)
            if (step < byStep.size())
                byStep.get(step).forEach(sink);
    }

    /**
     * Places the pieces of any allowed vanilla structure that reaches into this chunk — the structure
     * half of {@code ChunkGenerator.applyBiomeDecoration}, on its own.
     *
     * <p><b>This is the half that was silently missing.</b> Structure <em>starts</em> are decided at the
     * {@code STRUCTURE_STARTS} chunk stage, but the blocks are laid down here, inside
     * {@code applyBiomeDecoration} — the method CityWorld overrides and, for anything but a MODERN
     * nature lot, does not call {@code super} on. So re-enabling structures without this would have
     * produced strongholds sliced down to whichever chunks happened to be wild: a bug that looks like
     * corrupt worldgen and reads like a vanilla fault.
     *
     * <p>It mirrors vanilla's seeding exactly — {@code setDecorationSeed} on the chunk origin, then
     * {@code setFeatureSeed(seed, indexWithinStep, step)} — so a structure lands in the same place
     * whether it was placed here or by {@code super} on a neighbouring wild chunk. That equivalence is
     * the point: without it, a structure straddling a city/wild boundary would generate as two
     * mismatched halves.
     *
     * <p>Runs <em>after</em> CityWorld's own build, which is exactly where {@code super} sits in the
     * wild branch — so both branches order the world the same way, and the city wins where the two
     * overlap. Wrapped so a structure can never take chunk generation down, the same as ore.
     */
    private void placeStructures(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        if (!structureManager.shouldGenerateStructures())
            return;
        try {
            ChunkPos pos = chunk.getPos();
            net.minecraft.core.SectionPos sectionPos = net.minecraft.core.SectionPos.of(pos, level.getMinSection());
            BlockPos origin = sectionPos.origin();
            net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.Structure> structures =
                    level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);

            net.minecraft.world.level.levelgen.WorldgenRandom random =
                    new net.minecraft.world.level.levelgen.WorldgenRandom(
                            new net.minecraft.world.level.levelgen.XoroshiroRandomSource(
                                    net.minecraft.world.level.levelgen.RandomSupport.generateUniqueSeed()));
            long decoSeed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());

            // Vanilla groups structures by their generation step and numbers them within it; both feed
            // the feature seed, so the grouping has to be reproduced, not flattened.
            java.util.Map<Integer, java.util.List<net.minecraft.world.level.levelgen.structure.Structure>> byStep =
                    structures.stream().collect(java.util.stream.Collectors.groupingBy(s -> s.step().ordinal()));

            net.minecraft.world.level.levelgen.structure.BoundingBox writable = writableArea(chunk);

            for (int step = 0; step < net.minecraft.world.level.levelgen.GenerationStep.Decoration.values().length;
                    step++) {
                int index = 0;
                for (net.minecraft.world.level.levelgen.structure.Structure structure :
                        byStep.getOrDefault(step, java.util.List.of())) {
                    random.setFeatureSeed(decoSeed, index++, step);
                    for (net.minecraft.world.level.levelgen.structure.StructureStart start :
                            structureManager.startsForStructure(sectionPos, structure))
                        start.placeInChunk(level, structureManager, this, random, writable, pos);
                }
            }
        } catch (Throwable t) {
            // a structure must never break chunk generation
            LOGGER_STRUCTURES.error("CityWorld: structure placement failed for chunk {}", chunk.getPos(), t);
        }
    }

    /**
     * The box a structure may write into for this chunk — the chunk's own columns, full height.
     * Vanilla's equivalent ({@code ChunkGenerator.getWritableArea}) is private, and it is four lines.
     */
    private static net.minecraft.world.level.levelgen.structure.BoundingBox writableArea(ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        LevelHeightAccessor height = chunk.getHeightAccessorForGeneration();
        int x = pos.getMinBlockX(), z = pos.getMinBlockZ();
        return new net.minecraft.world.level.levelgen.structure.BoundingBox(
                x, height.getMinBuildHeight() + 1, z, x + 15, (height.getMaxBuildHeight() - 1), z + 15);
    }

    private static final org.slf4j.Logger LOGGER_STRUCTURES =
            com.mojang.logging.LogUtils.getLogger();

    /**
     * Run only vanilla's {@code UNDERGROUND_ORES} decoration step for the chunk's biome — the ore and
     * stone-blob placed features — so the stone under cities/roads/structures gets the same veins the
     * wild does, without any of the surface/fluid features that would damage a build. Mirrors the
     * seeding {@code ChunkGenerator.applyBiomeDecoration} uses so placement is deterministic. Wrapped so
     * an ore feature can never take chunk generation down.
     */
    private void placeUndergroundOres(WorldGenLevel level, ChunkAccess chunk) {
        try {
            net.minecraft.core.SectionPos sp = net.minecraft.core.SectionPos.of(chunk.getPos(), level.getMinSection());
            net.minecraft.core.BlockPos origin = sp.origin();
            net.minecraft.world.level.biome.BiomeGenerationSettings settings = level.getBiome(origin).value()
                    .getGenerationSettings();
            int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
            if (step >= settings.features().size())
                return;
            net.minecraft.world.level.levelgen.WorldgenRandom random = new net.minecraft.world.level.levelgen.WorldgenRandom(
                    new net.minecraft.world.level.levelgen.XoroshiroRandomSource(level.getSeed()));
            long decoSeed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());
            int index = 0;
            for (net.minecraft.core.Holder<net.minecraft.world.level.levelgen.placement.PlacedFeature> pf : settings
                    .features().get(step)) {
                random.setFeatureSeed(decoSeed, index++, step);
                pf.value().placeWithBiomeCheck(level, this, random, origin);
            }
        } catch (Throwable t) {
            // ore decoration must never break chunk generation
        }
    }

    /** Remove snow layers that vanilla decoration left sitting directly on ice (an illegal, cascading
     *  state). Scans the chunk's own columns only — safe within the decoration write radius. */
    private static void stripSnowOnIce(ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(pos.getMinBlockX() + x, top,
                        pos.getMinBlockZ() + z);
                if (!chunk.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SNOW))
                    continue;
                net.minecraft.world.level.block.state.BlockState below = chunk.getBlockState(p.below());
                if (below.is(net.minecraft.world.level.block.Blocks.ICE)
                        || below.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)
                        || below.is(net.minecraft.world.level.block.Blocks.BLUE_ICE))
                    chunk.setBlockState(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
            }
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        // Vanilla's own animals, by biome, as a vanilla chunk gets them when its land is made: in the wild unless
        // spawns.wildAnimals is off, and in a city's open ground when spawns.cityAnimals is on. A built lot otherwise
        // gets only what the lot spawns. The overworld only: the twins keep their own rules.
        if (parseEnvironment(environment) != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return;
        CityWorldGenerator context = context();
        if (context == null)
            return;
        me.daddychurchill.CityWorld.CityWorldSettings settings = context.getSettings();
        if (settings.spawnAnimals <= 0)
            return; // Animals: Never
        int chunkX = region.getCenter().getMinBlockX() >> 4, chunkZ = region.getCenter().getMinBlockZ() >> 4;
        if (vanillaTerrain()) {
            CitySites.Site site = citySites.influencing(chunkX, chunkZ);
            boolean built = site != null && isBuiltLot(context, chunkX, chunkZ);
            if (built ? settings.cityAnimals && openGround(region, context.streetLevel + citySites.shift(site))
                    : settings.wildAnimals)
                vanillaOverworld().spawnOriginalMobs(region);
            return;
        }
        me.daddychurchill.CityWorld.Plats.PlatLot lot = context.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        boolean built = lot != null && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
        if (built ? settings.cityAnimals && openGround(region, context.streetLevel) : settings.wildAnimals)
            spawnBiomeAnimals(region);
    }

    /**
     * Whether vanilla's animals may come to a city chunk: none of it is ground an animal could stand on above the
     * street. Vanilla puts each animal on the top block of its column, and an animal needs {@code
     * #animals_spawnable_on} (grass) under it, so a street lamp, a bare roof or the ruin's moss takes none; a roof
     * garden would, and keeps the chunk out. In practice the animals come to parks, gardens and verges.
     */
    private static boolean openGround(WorldGenRegion region, int streetY) {
        int minX = region.getCenter().getMinBlockX(), minZ = region.getCenter().getMinBlockZ();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = region.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, minX + x, minZ + z);
                if (top <= streetY + 4)
                    continue;
                BlockState under = region.getBlockState(new BlockPos(minX + x, top - 1, minZ + z));
                if (under.is(net.minecraft.tags.BlockTags.ANIMALS_SPAWNABLE_ON))
                    return false;
            }
        return true;
    }

    /**
     * Vanilla's generation-time animals for this chunk on CityWorld's own land: the same call
     * {@code NoiseBasedChunkGenerator.spawnOriginalMobs} makes, with the biome at the chunk's ground (CityWorld's
     * biomes are real, so a biome mod's herds come too). Not through {@link #vanillaOverworld()}, which would hand
     * this world's biome source over to vanilla's.
     */
    private static void spawnBiomeAnimals(WorldGenRegion region) {
        int minX = region.getCenter().getMinBlockX(), minZ = region.getCenter().getMinBlockZ();
        int groundY = region.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, minX + 8, minZ + 8);
        Holder<Biome> biome = region.getBiome(new BlockPos(minX + 8, groundY, minZ + 8));
        net.minecraft.world.level.levelgen.WorldgenRandom random = new net.minecraft.world.level.levelgen.WorldgenRandom(
                new net.minecraft.world.level.levelgen.LegacyRandomSource(
                        net.minecraft.world.level.levelgen.RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), minX, minZ);
        net.minecraft.world.level.NaturalSpawner.spawnMobsForChunkGeneration(region, biome, region.getCenter(), random);
    }

    @Override
    public int getGenDepth() {
        // The End is vanilla's 0..256, not the overworld's -64..319: these two feed structure placement and
        // the heightmaps, so claiming overworld bounds in the End would have structures probe outside the world.
        return parseEnvironment(environment) == me.daddychurchill.CityWorld.compat.Environment.THE_END ? 256 : 384;
    }

    /**
     * The first Y that is <em>not</em> water — which is what vanilla means by "sea level"
     * ({@code Aquifer.FluidStatus.at} gives fluid only where {@code y < fluidLevel}).
     *
     * <p><b>That is one above {@link #UPSTREAM_SEA_LEVEL}, and deliberately so.</b> CityWorld fills
     * water <em>through</em> its sea level inclusive ({@code for (y = subsurfaceY + 1; y <= coverY; y++)}
     * with {@code coverY = seaLevel}), so with a sea level of 63 the topmost water block is at 63 and
     * the surface plane is 64.0 — a block higher than vanilla would put it for the same number. Its
     * beaches sit flush with that waterline (sand at 63, dry), which is what makes them read as
     * beaches. So the terrain is right and it is upstream's; it is only the number reported to
     * vanilla that has to be translated, or vanilla thinks our oceans are a block deeper than they
     * are.
     */
    @Override
    public int getSeaLevel() {
        if (vanillaTerrain())
            return UPSTREAM_SEA_LEVEL; // vanilla's own number, for vanilla's own sea
        return UPSTREAM_SEA_LEVEL + 1;
    }

    @Override
    public int getMinY() {
        // The signature carries no level to ask, and this is consulted before one exists. It must
        // agree with the dimension's own min_y (minecraft:overworld => -64, minecraft:the_end => 0).
        return parseEnvironment(environment) == me.daddychurchill.CityWorld.compat.Environment.THE_END ? 0 : -64;
    }

    /**
     * The first free Y above the column — vanilla uses this to place spawn and to decide where
     * structures sit, so it has to agree with what {@link #fillFromNoise} actually builds. A flat
     * constant here would strand spawn in the air or inside a mountain.
     *
     * <p>Derived from {@link #getBaseColumn} and the heightmap's own predicate, exactly as vanilla
     * does, so the two can never drift apart. That matters more than it looks: {@code WORLD_SURFACE}
     * counts water as surface while {@code OCEAN_FLOOR} does not, so simply returning the terrain
     * height answers wrong for every sea column — by up to the sea's depth, which would drop spawn
     * under the water.
     */
    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level,
            RandomState randomState) {
        // The End's terrain is vanilla's, so vanilla answers for it (end cities ask this for their y >= 60 rule).
        if (isEnd())
            return vanillaEnd().getBaseHeight(x, z, type, level, vanillaEndRandom);
        // Raw vanilla terrain, city or not: structures are seated by it, and a city's patch starts none.
        if (vanillaTerrain())
            return vanillaOverworld().getBaseHeight(x, z, type, level, vanillaOverworldRandom);
        // The height straight from the shaper, by the same rules getBaseColumn fills its column with: the top
        // solid block is the terrain's surface, and a flooded column is water up to sea level, which a heightmap
        // that counts fluid (WORLD_SURFACE) sees and one that does not (OCEAN_FLOOR) does not. Building the whole
        // 384-block column to scan it back down cost ~760 µs a call (a stratum noise sample per block) — and
        // vanilla asks this on the server thread for /locate, explorer maps and dolphins (measured 2026-11-02).
        CityWorldGenerator context = context(level);
        int terrainY = context.shapeProvider.findBlockY(context, x, z);
        boolean flooded = terrainY < context.seaLevel && context.getSettings().includeAbovegroundFluids;
        boolean countsFluid = type.isOpaque().test(net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        int top = flooded && countsFluid ? Math.max(terrainY, context.seaLevel) : terrainY;
        return Math.max(level.getMinBuildHeight(), Math.min(top, (level.getMaxBuildHeight() - 1))) + 1;
    }

    /**
     * The block column at a position, without generating the chunk.
     *
     * <p>Reproduces the shaper's height and its broad vertical profile — bedrock, the
     * deepslate/stone strata, the surface, and the sea fill above a submerged column — but not the
     * detail that needs a whole chunk to compute (caves, lava fields, the exact beach/snow
     * banding). Vanilla asks this to find somewhere solid to stand, so what has to be right is
     * where solid ends and where water sits.
     */
    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
        if (isEnd())
            return vanillaEnd().getBaseColumn(x, z, level, vanillaEndRandom);
        if (vanillaTerrain())
            return vanillaOverworld().getBaseColumn(x, z, level, vanillaOverworldRandom);
        CityWorldGenerator context = context(level);
        OreProvider ores = context.oreProvider;
        int terrainY = context.shapeProvider.findBlockY(context, x, z);

        // Mirrors preGenerateChunk: a column at or below sea level gets the fluid palette, and one
        // below sea level is flooded to sea level when the world has aboveground fluids.
        boolean submerged = terrainY < context.seaLevel;
        boolean flooded = submerged && context.getSettings().includeAbovegroundFluids;
        Material surface = (submerged || terrainY == context.seaLevel)
                ? ores.fluidSurfaceMaterial
                : ores.surfaceMaterial;

        int minY = level.getMinBuildHeight();
        int height = level.getHeight();
        BlockState[] column = new BlockState[height];
        for (int i = 0; i < height; i++) {
            int y = minY + i;
            Material material;
            if (y == minY)
                material = ores.substratumMaterial;
            else if (y < terrainY)
                material = ores.stratumMaterialAt(ores.stratumMaterial, x, y, z);
            else if (y == terrainY)
                material = surface;
            else if (flooded && y <= context.seaLevel)
                material = ores.fluidMaterial;
            else
                material = Material.AIR;
            column[i] = material.getBlockState();
        }
        return new NoiseColumn(minY, column);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState randomState, BlockPos pos) {
        CityWorldGenerator context = context();
        if (context == null) {
            info.add("CityWorld: context not built yet");
            return;
        }
        info.add(String.format("CityWorld: %s, terrainY=%d, street=%d, sea=%d",
                context.shapeProvider.getCollectionName(),
                context.shapeProvider.findBlockY(context, pos.getX(), pos.getZ()),
                context.streetLevel, context.seaLevel));
        for (String line : cityLines(pos.getX(), pos.getZ()))
            info.add("CityWorld: " + line);
    }

    /**
     * Which city a column belongs to, for F3 (the client's {@code CityWorldDebugEntry} and the generator's own debug
     * hook): its name, middle, size, streets' level and how far the column is from its edge; on land that follows
     * a settlement map ({@code api.CitySettlements}), what the map says is here too. Only what is already known —
     * this runs on the render thread, and judging a cell costs ~0.5 s — so an unjudged cell says so. On CityWorld's
     * own land, the place's name. Empty before the generator has its context.
     */
    public List<String> cityLines(int blockX, int blockZ) {
        CityWorldGenerator context = context();
        if (context == null)
            return List.of();
        CitySites sites = citySites;
        if (sites == null)
            return List.of(me.daddychurchill.CityWorld.Support.PlaceNames.at(context, blockX >> 4, blockZ >> 4));
        List<String> lines = new java.util.ArrayList<>(2);
        CitySites.Verdict verdict = sites.knownVerdictAt(blockX, blockZ);
        CitySites.Site site = sites.knownSiteAt(blockX, blockZ);
        if (site != null) {
            lines.add(String.format("city %s at %d, %d: %d district%s, streets y %d, edge %+d",
                    me.daddychurchill.CityWorld.Support.PlaceNames.ofCity(context, site), site.centreX(), site.centreZ(),
                    site.districts(), site.districts() == 1 ? "" : "s", site.level() + 1,
                    (int) sites.edgeDistance(site, blockX, blockZ)));
            int width = me.daddychurchill.CityWorld.Support.PlatMap.Width;
            String district = sites.realDistrictName(site, Math.floorDiv(blockX >> 4, width) * width,
                    Math.floorDiv(blockZ >> 4, width) * width);
            if (district != null)
                lines.add("district " + district);
        } else
            lines.add(verdict == null ? "city: this cell is not judged yet" : "city: none in this cell");
        if (sites.followsSettlements())
            lines.add("real place here: " + sites.settlementAt(blockX, blockZ).name().toLowerCase(java.util.Locale.ROOT));
        return lines;
    }

    /** The context if it has been built, else null — for diagnostics that must not force creation. */
    private CityWorldGenerator context() {
        return context;
    }
}
