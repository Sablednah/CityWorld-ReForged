package me.daddychurchill.CityWorld.worldgen;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/**
 * The MODERN biome source — CityWorld's terrain <em>elevation</em> crossed with a slow
 * <em>temperature</em> and <em>humidity</em> field ({@link CityWorldGenerator#getTemperature}), so the
 * world grows the full spread of overworld biomes: deserts and savannas in warm-dry lowlands, jungles
 * and swamps in warm-wet, snowy plains and taiga where it's cold, cherry groves and dark forests in the
 * temperate hills, badlands and windswept peaks up high, and warm/lukewarm/cold/frozen oceans by
 * latitude. CLASSIC keeps the plain elevation-only {@link CityWorldBiomeSource}; this is the richer twin.
 *
 * <p>Like its sibling, the seeded classification (terrain height + climate noise) belongs to the
 * generator, which drives {@code createBiomes}; the source only holds the biome palette (resolved from
 * the registry via the codec) and the {@link #classify} matrix. Biomes it can't place from terrain —
 * mushroom fields, the cave biomes, deep dark — are left to a future "bio-dome" set-piece.
 */
public class CityWorldClimateBiomeSource extends BiomeSource implements CityWorldBiomes, VanillaHandover {

    private volatile BiomeSource vanilla;
    private volatile Climate.Sampler vanillaSampler;

    @Override
    public void bindVanilla(BiomeSource vanilla, Climate.Sampler sampler) {
        this.vanillaSampler = sampler;
        this.vanilla = vanilla;
    }

    /** The biome registry when the ops hold a real one, else empty — never an error. */
    private static final MapCodec<java.util.Optional<net.minecraft.core.HolderLookup.RegistryLookup<Biome>>> BIOME_REGISTRY_IF_ANY =
            net.minecraft.util.ExtraCodecs.retrieveContext(ops -> {
                if (!(ops instanceof RegistryOps<?> registryOps))
                    return com.mojang.serialization.DataResult.error(() -> "Not a registry ops");
                return com.mojang.serialization.DataResult.success(registryOps.<Biome>getter(Registries.BIOME)
                        .filter(g -> g instanceof net.minecraft.core.HolderLookup.RegistryLookup)
                        .map(g -> (net.minecraft.core.HolderLookup.RegistryLookup<Biome>) g));
            });

    /**
     * Takes the biome <em>registry lookup</em> as well as the getter, when the ops can offer one.
     * {@code Registry} implements {@code HolderLookup.RegistryLookup}, and before 26.3 a world preset
     * decoded against the real frozen biome registry — which is what {@link TerraBlenderBridge} needs
     * and could get no other way. <b>26.3 loads the datapack registries concurrently</b>, so a preset's
     * codec now sees biomes through a {@code ConcurrentHolderGetter} (references bound as the biomes
     * land), and {@code RegistryOps.retrieveRegistryLookup} fails the whole registry load with
     * "Found holder getter but was not a registry lookup" — measured, it stopped the server. So the
     * lookup is optional here, and {@link #terraBlender()} falls back to the running server's registry.
     */
    // Fabric: vanilla has no retrieveRegistryLookup (NeoForge adds it). On 1.21.1 the lookup it gave was never the
    // Registry the bridge wants anyway, so terraBlender() took the server's registry; it does the same here.
    public static final MapCodec<CityWorldClimateBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            RegistryOps.retrieveGetter(Registries.BIOME),
            BIOME_REGISTRY_IF_ANY.forGetter(s -> java.util.Optional.ofNullable(s.biomeLookup)))
            .apply(i, (getter, lookup) -> new CityWorldClimateBiomeSource(getter, lookup.orElse(null))));

    // Every biome the matrix below can return — also this source's possibleBiomes().
    private static final List<ResourceKey<Biome>> PALETTE = List.of(
            Biomes.DEEP_FROZEN_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.DEEP_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN,
            Biomes.FROZEN_OCEAN, Biomes.COLD_OCEAN, Biomes.OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.WARM_OCEAN,
            Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE, Biomes.MANGROVE_SWAMP,
            Biomes.DESERT, Biomes.SAVANNA, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.SWAMP,
            Biomes.JUNGLE, Biomes.FLOWER_FOREST, Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.MUSHROOM_FIELDS,
            Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.DARK_FOREST, Biomes.CHERRY_GROVE, Biomes.TAIGA,
            Biomes.SNOWY_TAIGA, Biomes.SAVANNA_PLATEAU, Biomes.BADLANDS, Biomes.WOODED_BADLANDS, Biomes.PALE_GARDEN,
            Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.OLD_GROWTH_BIRCH_FOREST,
            Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.WINDSWEPT_FOREST,
            Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_SAVANNA, Biomes.ERODED_BADLANDS,
            Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS, Biomes.STONY_PEAKS,
            Biomes.DAPPLED_FOREST); // 26.3: poplar country, the cool-and-dry variant of plains

    private final HolderGetter<Biome> biomes;
    private final List<Holder<Biome>> possible;

    /** The per-world context; see {@link CityWorldBiomes#bindContext}. */
    private volatile CityWorldGenerator context;

    /** The cave pool, resolved from the tag on first use; see {@link #cavePool()}. */
    private volatile CaveRegions.Pool cavePool;

    /**
     * <b>There is deliberately no getter-only constructor.</b> One existed, defaulting the lookup to
     * {@code null}, and the single caller that used it (the Customize screen) silently produced worlds
     * with no modded surface biomes — working only after a restart reloaded them through the codec.
     * A constructor whose omission costs a feature and reports nothing is a trap; requiring both
     * arguments makes the mistake impossible rather than merely documented.
     */
    public CityWorldClimateBiomeSource(HolderGetter<Biome> biomes,
            net.minecraft.core.HolderLookup.RegistryLookup<Biome> lookup) {
        this.biomes = biomes;
        this.biomeLookup = lookup;
        this.possible = PALETTE.stream().map(k -> (Holder<Biome>) biomes.getOrThrow(k)).toList();
    }

    /** See the codec — the real registry, needed by {@link TerraBlenderBridge}. May be null. */
    private final net.minecraft.core.HolderLookup.RegistryLookup<Biome> biomeLookup;

    /** Harvested once, on the first {@code possibleBiomes()}; null when TerraBlender is absent. */
    private volatile TerraBlenderBridge bridge;
    private volatile boolean bridgeHarvested;

    /**
     * Every biome installed TerraBlender mods can contribute, or {@code null} if none can.
     *
     * <p>Harvested lazily but <b>exactly once, before {@code possibleBiomes()} answers</b>: vanilla
     * memoizes that set, so a biome discovered later could never join it — and a biome outside it has
     * its features filtered and its structures dropped.
     */
    public TerraBlenderBridge terraBlender() {
        if (!bridgeHarvested)
            synchronized (this) {
                if (!bridgeHarvested) {
                    // ⚠ Per-version: on 1.21.11 and 26.x Registry implements HolderLookup.RegistryLookup, so the
                    // codec's lookup IS the frozen registry. On 1.21.1 and 1.20.1 it is MappedRegistry's separate
                    // lookup object, and this instanceof is false — which was the WHOLE bridge silently off on those
                    // two lines from the day they shipped (a player's biome mods "not working", 2026-10-29). The
                    // server's registry access is the fallback; before a server exists the answer is "not yet", not
                    // "never", so nothing is memoised.
                    net.minecraft.core.Registry<Biome> registry = biomeLookup instanceof net.minecraft.core.Registry<Biome> r
                            ? r : serverBiomeRegistry();
                    if (registry == null)
                        return null;
                    // Built before the chunk generator offered the pack's preset (offerPreset): read it here, where a
                    // server can answer, rather than build the bridge without it. In single player something asked
                    // first, and every such world went without its pack's biomes ("arrived after", 2026-12-15).
                    if (!presetOffered)
                        presetPoints = ownPresetPoints();
                    bridge = TerraBlenderBridge.harvest(registry, biomes, presetPoints);
                    bridgeHarvested = true;
                    long foreign = foreignPresetPoints();
                    if (foreign > 0)
                        me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                                "CityWorld: the pack's overworld offers {} climate point(s) of foreign biomes to CityWorld's land", foreign);
                }
            }
        return bridge;
    }

    private static net.minecraft.core.@org.jspecify.annotations.Nullable Registry<Biome> serverBiomeRegistry() {
        var server = me.daddychurchill.CityWorld.platform.Platform.server();
        return server == null ? null : server.registryAccess().lookupOrThrow(Registries.BIOME);
    }

    /** The pack's own overworld climate points ({@link PresetBiomes}), for CityWorld's land. May be empty. */
    private volatile List<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, Holder<Biome>>> presetPoints = List.of();

    /** Whether the chunk generator has offered the preset ({@link #offerPreset}); until then the bridge reads it itself. */
    private volatile boolean presetOffered;

    /** Set once vanilla has asked for {@code possibleBiomes()}: from then on the bridge's biomes are memoised. */
    private volatile boolean possibleCollected;

    /** The pack's preset points, read by this source itself: the bound world's {@code world.packPreset}, or the default. */
    private List<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, Holder<Biome>>> ownPresetPoints() {
        var server = me.daddychurchill.CityWorld.platform.Platform.server();
        if (server == null)
            return List.of();
        CityWorldGenerator bound = context;
        String preset = bound != null ? bound.getSettings().packPreset : CityWorldSettingsData.World.DEFAULT_PACK_PRESET;
        return PresetBiomes.points(server.registryAccess(), preset);
    }

    /** How many of the pack preset's points name a foreign biome (diagnostics: the self-test reports it). */
    public long foreignPresetPoints() {
        return presetPoints.stream().filter(p -> PresetBiomes.isForeign(p.getSecond())).count();
    }

    /**
     * Offers the pack's world-preset biomes to the bridge. Must come before the first {@link #terraBlender()}
     * — the chunk generator calls it at {@code createState}, ahead of vanilla's {@code possibleBiomes()} memo;
     * a later offer is logged and ignored rather than half-applied.
     */
    public void offerPreset(List<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, Holder<Biome>>> points) {
        synchronized (this) {
            presetOffered = true;
            if (bridgeHarvested && !points.equals(presetPoints)) {
                // Built without them, but nothing has memoised its biomes yet: build it again with them.
                if (!possibleCollected) {
                    presetPoints = List.copyOf(points);
                    bridge = null;
                    bridgeHarvested = false;
                    return;
                }
                if (!points.isEmpty())
                    me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                            "CityWorld: the pack's preset biomes arrived after the biome bridge was built; ignored");
                return;
            }
            if (!bridgeHarvested)
                presetPoints = List.copyOf(points);
        }
    }

    private volatile SurfaceRegions.@org.jspecify.annotations.Nullable Pools surfacePools;

    /** Lazily resolved — see {@link CityWorldBiomes#surfacePools()}. */
    @Override
    public SurfaceRegions.Pools surfacePools() {
        SurfaceRegions.Pools local = surfacePools;
        if (local == null) {
            synchronized (this) {
                local = surfacePools;
                if (local == null)
                    surfacePools = local = SurfaceRegions.of(biomes);
            }
        }
        return local;
    }

    /**
     * Lazily resolved — see {@link CityWorldBiomes#cavePool()}. Double-checked rather than
     * synchronized-on-every-call: {@code getNoiseBiome} runs on every worldgen worker.
     */
    @Override
    public CaveRegions.Pool cavePool() {
        CaveRegions.Pool local = cavePool;
        if (local == null) {
            synchronized (this) {
                local = cavePool;
                if (local == null)
                    cavePool = local = CaveRegions.of(biomes);
            }
        }
        return local;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    /**
     * The palette plus whatever the cave pool resolved to.
     *
     * <p>The pool has to be here: {@code possibleBiomes()} is what gates which structure sets survive
     * {@code ChunkGeneratorStructureState.hasBiomesForStructureSet} and which biomes' features vanilla
     * will consider at all — so {@code deep_dark} missing from this set means ancient cities are
     * filtered out before generation starts. Vanilla calls this lazily and memoizes it, which is late
     * enough for the tag to have bound.
     */
    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        possibleCollected = true;
        BiomeSource handed = vanilla;
        Stream<Holder<Biome>> all = Stream.concat(handed == null ? possible.stream()
                : Stream.concat(possible.stream(), handed.possibleBiomes().stream().filter(java.util.Objects::nonNull)),
                Stream.concat(Stream.concat(cavePool().biomes(), surfacePools().biomes()), riverBiomes()));
        TerraBlenderBridge tb = terraBlender();
        if (tb != null)
            all = Stream.concat(all, tb.biomes().stream());
        return all.distinct();
    }

    @Override
    public HolderGetter<Biome> biomeRegistry() {
        return biomes;
    }

    @Override
    public void bindContext(CityWorldGenerator context) {
        CityWorldGenerator bound = this.context;
        if (bound == context)
            return;
        if (bound != null)
            throw new IllegalStateException("CityWorld: this biome source is already bound to another world's "
                    + "context; rebinding would classify every biome against the wrong terrain.");
        this.context = context;
        // The pool's membership came from the tag before any settings were reachable; now that this
        // world's settings are, let them re-shape its geometry.
        cavePool().configure(context.getSettings().caves);
    }

    @Override
    public CityWorldGenerator boundContext() {
        return context;
    }

    /**
     * The real, three-dimensional answer — terrain height × climate at the surface, the cave pool
     * underground. Falls back to plains only in the pre-chunk window before the context is bound
     * (stronghold ring layout); see {@link CityWorldBiomeLookup}.
     */
    /**
     * 26.3: vanilla asks a biome source for a {@code BiomeResolver} per sampler rather than calling
     * {@code getNoiseBiome} on it; the resolver is the same per-quart answer, so it just delegates.
     */
    @Override
    public net.minecraft.world.level.biome.BiomeResolver createResolver(Climate.Sampler sampler) {
        return (x, y, z) -> getNoiseBiome(x, y, z, sampler);
    }

    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        BiomeSource handed = vanilla; // a vanilla-terrain world: the land is vanilla's, so its biomes are too
        if (handed != null) {
            // never null: an uninitialised TerraBlender source answered null and crashed stronghold placement
            Holder<Biome> fromVanilla = handed.createResolver(vanillaSampler).getNoiseBiome(x, y, z);
            if (fromVanilla != null)
                return fromVanilla;
        }
        Holder<Biome> biome = CityWorldBiomeLookup.biomeAt(this, x, y, z);
        return biome != null ? biome : b(Biomes.PLAINS);
    }

    private Holder<Biome> b(ResourceKey<Biome> key) {
        return biomes.getOrThrow(key);
    }

    // --- the matrix ---------------------------------------------------------------------------

    // Elevation bands (% of the land range above sea). MODERN widens the lowland band from the CLASSIC
    // source's thin 8% to 15% so the many lowland-only biomes (swamp, plains, meadow, flower forest,
    // sunflower plains, mushroom fields, snowy plains…) get a real shot instead of a coastal sliver.
    private static final int LOWLAND_PCT = 15;
    private static final int HILL_PCT = 45;
    private static final int HIGHLAND_PCT = 72;

    // how many blocks of shallow water below sea level read as swamp (marshy edges) at warm+wet columns
    private static final int SWAMP_SHALLOW = 4;

    /**
     * The biome for a column: oceans (by temperature) below sea, a shore at the waterline, then the
     * land tiers (lowland / hills / highland / peaks) each split by temperature and humidity.
     */
    @Override
    public Holder<Biome> classify(CityWorldGenerator g, int terrainY, double temp, double humid, boolean decayedNature) {
        if (terrainY < g.deepseaLevel)
            return vanillaOceans(g) ? vanillaDeepOcean(temp) : deepOcean(temp);
        if (terrainY < g.seaLevel) {
            // warm, humid, shallow water reads as swamp rather than open ocean — gives the lowland swamp
            // a watery edge (marsh) instead of a hard dry-land-meets-sea line.
            if (!decayedNature && temp >= 0.6 && humid > 0.5 && terrainY >= g.seaLevel - SWAMP_SHALLOW)
                return b(Biomes.SWAMP);
            return ocean(temp);
        }
        if (terrainY <= g.seaLevel)
            return shore(temp, humid, decayedNature);

        int range = Math.max(1, g.landRange);
        int aboveSea = terrainY - g.seaLevel;
        if (aboveSea <= range * LOWLAND_PCT / 100)
            return lowland(temp, humid, decayedNature);
        if (aboveSea <= range * HILL_PCT / 100)
            return hill(temp, humid, decayedNature);
        if (aboveSea <= range * HIGHLAND_PCT / 100)
            return highland(temp, humid, decayedNature);
        return peak(temp, humid);
    }

    // temperature buckets
    private static boolean cold(double t) { return t < 0.35; }
    private static boolean temperate(double t) { return t < 0.6; }
    private static boolean warm(double t) { return t < 0.8; }
    // humidity buckets
    private static boolean dry(double h) { return h < 0.4; }
    private static boolean wet(double h) { return h > 0.65; }

    private Holder<Biome> deepOcean(double t) {
        if (t < 0.2) return b(Biomes.DEEP_FROZEN_OCEAN);
        if (cold(t)) return b(Biomes.DEEP_COLD_OCEAN);
        if (warm(t)) return b(Biomes.DEEP_OCEAN);
        return b(Biomes.DEEP_LUKEWARM_OCEAN);
    }

    /**
     * A world with 7.0's deep oceans takes vanilla's deep row as {@code OverworldBiomeBuilder} lays it out (frozen,
     * cold, plain, lukewarm, then warm, which has no deep form), so its oceans have the biomes, and with them the
     * structures and mob spawns, that players and mods expect of a vanilla deep ocean. A world without them keeps
     * the row it always had, so its biomes never change under it.
     */
    private static boolean vanillaOceans(CityWorldGenerator g) {
        return g.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal n && n.hasOceans();
    }

    private Holder<Biome> vanillaDeepOcean(double t) {
        if (t < 0.2) return b(Biomes.DEEP_FROZEN_OCEAN);
        if (cold(t)) return b(Biomes.DEEP_COLD_OCEAN);
        if (temperate(t)) return b(Biomes.DEEP_OCEAN);
        if (warm(t)) return b(Biomes.DEEP_LUKEWARM_OCEAN);
        return b(Biomes.WARM_OCEAN);
    }

    private Holder<Biome> ocean(double t) {
        if (t < 0.2) return b(Biomes.FROZEN_OCEAN);
        if (cold(t)) return b(Biomes.COLD_OCEAN);
        if (temperate(t)) return b(Biomes.OCEAN);
        if (warm(t)) return b(Biomes.LUKEWARM_OCEAN);
        return b(Biomes.WARM_OCEAN);
    }

    private Holder<Biome> shore(double t, double h, boolean decayed) {
        if (decayed) return b(Biomes.DESERT);
        if (t >= 0.6 && h > 0.5) return b(Biomes.MANGROVE_SWAMP); // warm/hot + damp coast (widened for presence)
        if (cold(t)) return b(Biomes.SNOWY_BEACH);
        return b(Biomes.BEACH);
    }

    private Holder<Biome> lowland(double t, double h, boolean decayed) {
        if (decayed) return b(Biomes.DESERT);
        if (cold(t)) return t < 0.15 && dry(h) ? b(Biomes.ICE_SPIKES)
                : wet(h) ? b(Biomes.SNOWY_TAIGA) : b(Biomes.SNOWY_PLAINS);
        // mushroom fields kept genuinely rare (vanilla's rarest biome) — only the warm, very-humid
        // corner of temperate lowland; everything else damp stays flower forest.
        // 26.3's dappled forest is vanilla's variant of the cool, dry middle biome (plains): it takes the
        // damper quarter of the dry band, so plains -> dappled forest -> meadow as the humidity rises.
        if (temperate(t)) return dry(h) ? (h > 0.3 ? b(Biomes.DAPPLED_FOREST) : b(Biomes.PLAINS))
                : (t > 0.5 && h > 0.9) ? b(Biomes.MUSHROOM_FIELDS)
                : wet(h) ? b(Biomes.FLOWER_FOREST) : b(Biomes.MEADOW);
        // swamp widened (h>0.5, not just wet>0.65) so warm humid lowlands read as swamp more often
        if (warm(t)) return dry(h) ? b(Biomes.SAVANNA) : h > 0.5 ? b(Biomes.SWAMP) : b(Biomes.SUNFLOWER_PLAINS);
        return dry(h) ? b(Biomes.DESERT) : wet(h) ? b(Biomes.JUNGLE) : b(Biomes.SAVANNA); // hot
    }

    private Holder<Biome> hill(double t, double h, boolean decayed) {
        if (decayed) return b(Biomes.BADLANDS);
        if (cold(t)) return dry(h) ? b(Biomes.SNOWY_TAIGA) : b(Biomes.TAIGA);
        if (temperate(t)) return dry(h) ? b(Biomes.FOREST)
                : h > 0.8 ? b(Biomes.PALE_GARDEN) : wet(h) ? b(Biomes.DARK_FOREST) : b(Biomes.CHERRY_GROVE);
        if (warm(t)) return dry(h) ? b(Biomes.SAVANNA_PLATEAU) : wet(h) ? b(Biomes.SPARSE_JUNGLE) : b(Biomes.BIRCH_FOREST);
        return dry(h) ? b(Biomes.BADLANDS) : wet(h) ? b(Biomes.BAMBOO_JUNGLE) : b(Biomes.WOODED_BADLANDS); // hot
    }

    /**
     * The highland row follows vanilla's own tables ({@code OverworldBiomeBuilder}): the windswept hills and
     * forest, the grove and the snowy slopes belong to the frozen, cold and temperate climates only, and a
     * warm or hot mountain carries its plateau biomes — savanna, forest, jungle — up to stony peaks or
     * badlands. Until 6.1.0 the warm row was windswept hills and forest, which vanilla snows above about
     * y 120 by its height rule, so a sparse jungle at y 126 climbed straight into snow-capped spruce at
     * y 147: the "cold next to tropical with no transition" a player reported. Measured on that seed with
     * {@code survey:biomes} and {@code scripts/biome_matrix_sim.py}: 1,207 snow-to-hot borders became 126.
     */
    private Holder<Biome> highland(double t, double h, boolean decayed) {
        if (decayed) return b(Biomes.ERODED_BADLANDS);
        if (cold(t)) return dry(h) ? (h < 0.2 ? b(Biomes.WINDSWEPT_GRAVELLY_HILLS) : b(Biomes.WINDSWEPT_HILLS))
                : wet(h) ? b(Biomes.OLD_GROWTH_SPRUCE_TAIGA) : b(Biomes.OLD_GROWTH_PINE_TAIGA);
        if (temperate(t)) return dry(h) ? b(Biomes.WINDSWEPT_FOREST) : wet(h) ? b(Biomes.OLD_GROWTH_BIRCH_FOREST)
                : b(Biomes.GROVE);
        if (warm(t)) return dry(h) ? b(Biomes.WINDSWEPT_SAVANNA) : wet(h) ? b(Biomes.SPARSE_JUNGLE) : b(Biomes.FOREST);
        return dry(h) ? b(Biomes.ERODED_BADLANDS) : wet(h) ? b(Biomes.JUNGLE) : b(Biomes.WINDSWEPT_SAVANNA); // hot
    }

    /** Vanilla's peaks: frozen and jagged (and the snowy slopes) for cold and temperate, stony above warm ground. */
    private Holder<Biome> peak(double t, double h) {
        if (cold(t)) return b(Biomes.FROZEN_PEAKS);
        if (temperate(t)) return wet(h) ? b(Biomes.SNOWY_SLOPES) : b(Biomes.JAGGED_PEAKS);
        return b(Biomes.STONY_PEAKS);
    }
}
