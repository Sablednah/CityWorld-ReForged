package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * The kinds of road a world lays (7.8): {@code data/<namespace>/cityworld/road/<name>.json}.
 *
 * <pre>
 * {
 *   "where": { "tiers": ["side"], "districts": ["farm"], "styles": ["modern"], "looks": [], "states": [], "land": "any",
 *              "biomes": ["#c:is_desert", "desert"] },
 *   "weight": 1,
 *   "surface": { "minecraft:dirt_path": 6, "minecraft:coarse_dirt": 2 },
 *   "sidewalk": "minecraft:grass_block",
 *   "lines": "minecraft:quartz_block",
 *   "bridge": "minecraft:spruce_slab", "bridge_rail": "minecraft:spruce_fence",
 *   "markings": false, "lamps": false, "signals": false,
 *   "width": 6, "verge": "minecraft:grass_block"
 * }
 * </pre>
 *
 * Until 7.8 every road of a world was the same road: one surface, one line, one pavement, picked once
 * ({@code #cityworld:palette/street/*}). A road kind says what a road is made of <em>somewhere</em>: in a district
 * ({@code districts}, the names palettes use: {@code highrise}, {@code farm}, {@code neighborhood}…), on a tier of
 * the road grid ({@code tiers}: {@code main} or {@code side}, see {@link #tier}), in a world style or look
 * ({@code styles}, {@code looks}), in a zone's state ({@code states}: {@code standing}, {@code abandoned},
 * {@code ruined}), on CityWorld's own land or vanilla's ({@code land}), in a biome ({@code biomes}: the road
 * chunk's own, named as a palette theme names them, {@link BiomeMatch}: ids, {@code #tags}, words, so a track is
 * sandstone where the ground is sand). An empty list is "any". Of the kinds that fit a road chunk, the ones that ask
 * for most win (a look before a state, a state before a biome, a biome before a style, a style before a district, a
 * district before a tier), and among those one is drawn by {@code weight}, the same for a whole district.
 *
 * <p>Each part is optional, and a part left out is the world's own, as it always was. {@code surface} is the
 * roadway: a block, a tag ({@code "#namespace:path"}: one block of it for the world) or a map of blocks to weights,
 * laid cell by cell as a mix (a gravel track of three stones). {@code sidewalk}, {@code lines}, {@code bridge} (a
 * slab) and {@code bridge_rail} are a block or a tag. {@code markings} (the centre line, crossings, manholes, a road
 * mod's kerb lip), {@code lamps} and {@code signals} (traffic lights) switch that dressing off for a track.
 *
 * <p>{@code width} (7.9) is the roadway in blocks, 4 to 10; the ten every road had is the default. A narrower road
 * lies in the middle of its chunk and leaves a {@code verge} each side between it and the pavement (a block, a tag or
 * a mix like {@code surface}; grass where the kind names none), level with the roadway. An odd width is the next
 * even one. {@code flush} lays the pavement itself level with the road instead of a step above it: the grass edge
 * of a country road. At a junction each arm keeps its own width to the junction's box, the pavement stepping out to meet a
 * narrow arm, and the box is as wide as its widest arm. A bridge, a tunnel, a roundabout and a street on a deck over
 * water keep the full width: there the kind gives materials only.
 *
 * <p>A look that fills a street palette of its own ({@code palette/look/<look>/street/surface}) keeps that part
 * against any kind that does not name the look: what a pack said of its own world outranks what was said of every
 * world.
 *
 * <p>Asked for on GitHub issue #16 ("three tiers of roads ... each tier should be able to look different depending
 * on the city style, look or zone"), and by the owner: "farm = dirt path".
 */
public final class RoadKinds {

    private RoadKinds() {}

    private static final Codec<List<String>> NAMES = Codec.STRING.listOf();

    /** A street's roadway as every world had it: ten blocks, between two pavements of three. */
    public static final int FULL_WIDTH = 10;
    /** The narrowest roadway a kind may ask for (7.9): a single track. */
    public static final int MIN_WIDTH = 4;

    public record Where(List<String> tiers, List<String> districts, List<String> styles, List<String> looks,
            List<String> states, String land, List<String> biomes) {
        public static final Where ANY = new Where(List.of(), List.of(), List.of(), List.of(), List.of(), "any", List.of());
        public static final Codec<Where> CODEC = RecordCodecBuilder.create(i -> i.group(
                NAMES.optionalFieldOf("tiers", List.of()).forGetter(Where::tiers),
                NAMES.optionalFieldOf("districts", List.of()).forGetter(Where::districts),
                NAMES.optionalFieldOf("styles", List.of()).forGetter(Where::styles),
                NAMES.optionalFieldOf("looks", List.of()).forGetter(Where::looks),
                NAMES.optionalFieldOf("states", List.of()).forGetter(Where::states),
                Codec.STRING.optionalFieldOf("land", "any").forGetter(Where::land),
                NAMES.optionalFieldOf("biomes", List.of()).forGetter(Where::biomes))
                .apply(i, Where::new));

        /** How much this asks for: the more, the sooner it is chosen over a kind that asks for less. */
        int rank() {
            return (looks.isEmpty() ? 0 : 32) + (states.isEmpty() ? 0 : 16) + (biomes.isEmpty() ? 0 : 8)
                    + (styles.isEmpty() ? 0 : 4) + (districts.isEmpty() ? 0 : 2) + (tiers.isEmpty() ? 0 : 1);
        }
    }

    public record Kind(Where where, double weight, Optional<Either<String, Map<String, Integer>>> surface,
            Optional<String> sidewalk, Optional<String> lines, Optional<String> bridge, Optional<String> bridgeRail,
            boolean markings, boolean lamps, boolean signals, int width,
            Optional<Either<String, Map<String, Integer>>> verge, boolean flush, Optional<Median> median,
            Optional<Either<String, Map<String, Integer>>> parking) {
        public static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Where.CODEC.optionalFieldOf("where", Where.ANY).forGetter(Kind::where),
                Codec.doubleRange(0.0, 1000.0).optionalFieldOf("weight", 1.0).forGetter(Kind::weight),
                Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1000)))
                        .optionalFieldOf("surface").forGetter(Kind::surface),
                Codec.STRING.optionalFieldOf("sidewalk").forGetter(Kind::sidewalk),
                Codec.STRING.optionalFieldOf("lines").forGetter(Kind::lines),
                Codec.STRING.optionalFieldOf("bridge").forGetter(Kind::bridge),
                Codec.STRING.optionalFieldOf("bridge_rail").forGetter(Kind::bridgeRail),
                Codec.BOOL.optionalFieldOf("markings", true).forGetter(Kind::markings),
                Codec.BOOL.optionalFieldOf("lamps", true).forGetter(Kind::lamps),
                Codec.BOOL.optionalFieldOf("signals", true).forGetter(Kind::signals),
                Codec.intRange(MIN_WIDTH, WIDEST).optionalFieldOf("width", FULL_WIDTH).forGetter(Kind::width),
                Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1000)))
                        .optionalFieldOf("verge").forGetter(Kind::verge),
                Codec.BOOL.optionalFieldOf("flush", false).forGetter(Kind::flush),
                Median.CODEC.optionalFieldOf("median").forGetter(Kind::median),
                Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1000)))
                        .optionalFieldOf("parking").forGetter(Kind::parking))
                .apply(i, Kind::new));
    }

    /**
     * The strip down the middle of a dual carriageway (7.10): {@code width} cells of {@code block} (a block, a tag
     * or a mix; grass where it names none) level with the road, a {@code rail} standing on it (a wall, a fence, a
     * barrier), and a lamp post in it in every chunk unless {@code lamps} is false.
     */
    public record Median(int width, Optional<Either<String, Map<String, Integer>>> block, Optional<String> rail,
            boolean lamps) {
        public static final Codec<Median> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 4).optionalFieldOf("width", 2).forGetter(Median::width),
                Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1000)))
                        .optionalFieldOf("block").forGetter(Median::block),
                Codec.STRING.optionalFieldOf("rail").forGetter(Median::rail),
                Codec.BOOL.optionalFieldOf("lamps", true).forGetter(Median::lamps))
                .apply(i, Median::new));
    }

    /** A kind's median as it is drawn: its width in cells, what it is made of, its rail (or null), its lamps. */
    public record Strip(int width, Surface mix, Material rail, boolean lamps) {}

    public static final ResourceKey<Registry<Kind>> ROADS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "road"));

    /** A roadway: one block, or several laid cell by cell by their weights. */
    public static final class Surface {
        private final Material[] blocks;
        private final int[] upTo; // running totals of the weights
        private final int total;

        private Surface(List<Material> blocks, List<Integer> weights) {
            this.blocks = blocks.toArray(new Material[0]);
            this.upTo = new int[this.blocks.length];
            int sum = 0;
            for (int n = 0; n < upTo.length; n++)
                upTo[n] = sum += weights.get(n);
            this.total = sum;
        }

        /** The block there is most of: what a drive across the pavement or a car park that meets the road is laid in. */
        public Material main() {
            int best = 0;
            for (int n = 1; n < blocks.length; n++)
                if (upTo[n] - upTo[n - 1] > (best == 0 ? upTo[0] : upTo[best] - upTo[best - 1]))
                    best = n;
            return blocks[best];
        }

        public boolean mixed() {
            return blocks.length > 1;
        }

        /** Every block it lays, each once. */
        public List<Material> blocks() {
            return List.of(blocks);
        }

        /** The same without its unpaved blocks ({@link RoadKinds#UNPAVED}), by the same weights; null if none is left. */
        Surface paved() {
            List<Material> kept = new ArrayList<>();
            List<Integer> weights = new ArrayList<>();
            for (int n = 0; n < blocks.length; n++)
                if (blocks[n].getBlock() != null && !blocks[n].getBlockState().is(UNPAVED)) {
                    kept.add(blocks[n]);
                    weights.add(upTo[n] - (n == 0 ? 0 : upTo[n - 1]));
                }
            return kept.isEmpty() ? null : kept.size() == blocks.length ? this : new Surface(kept, weights);
        }

        /** The block of the cell at these world coordinates: the same every time it is asked. */
        public Material at(long worldSeed, int blockX, int blockZ) {
            if (blocks.length == 1)
                return blocks[0];
            long h = worldSeed ^ 0x726F61646D6978L; // "roadmix"
            h ^= blockX * 0xC2B2AE3D27D4EB4FL;
            h ^= blockZ * 0x165667B19E3779F9L;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            int roll = (int) Math.floorMod(h, (long) total);
            for (int n = 0; n < upTo.length; n++)
                if (roll < upTo[n])
                    return blocks[n];
            return blocks[blocks.length - 1];
        }
    }

    /**
     * A road chunk's kind, with its blocks found: every part null where the kind leaves it out (or names nothing
     * this game has), and the road then keeps the world's own.
     */
    public record Road(String id, String tier, Surface surface, Material sidewalk, Material lines, Material bridge,
            Material bridgeRail, boolean markings, boolean lamps, boolean signals, int verge, Surface vergeMix,
            boolean flush, Strip median, Surface parking) {}

    private record Bound(String id, Kind kind) {}

    /** The files of this game, and each one's blocks as they are first asked for (a tag is read when the world is up). */
    private record Loaded(List<Bound> kinds, Map<String, Object[]> parts, Map<String, BiomeMatch> biomes) {}

    private static volatile Loaded loaded = new Loaded(List.of(), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());

    /** Reads the registry off a loaded level. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Kind> registry = access.registryOrThrow(ROADS);
            List<Bound> kinds = new ArrayList<>();
            for (var e : registry.entrySet())
                kinds.add(new Bound(e.getKey().location().toString(), e.getValue()));
            kinds.sort(Comparator.comparing(Bound::id));
            loaded = new Loaded(List.copyOf(kinds), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
            if (!kinds.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld roads: {} kind(s)", kinds.size());
        } catch (RuntimeException e) {
            loaded = new Loaded(List.of(), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
            CityWorldMod.LOGGER.warn("CityWorld roads: could not read the registry: {}", e.toString());
        }
    }

    /** How many road kinds are known (the self-test). */
    public static int count() {
        return loaded.kinds().size();
    }

    // ---------------------------------------------------------------------------------------------- the tiers

    /** A road of the grid that carries traffic through: every few lines of the grid, the same for its whole length. */
    public static final String MAIN = "main";
    /** A highway: one of the main roads ({@link #highwayLine}); a kind for {@code main} is its kind where none names it. */
    public static final String HIGHWAY = "highway";
    /** The widest a kind's roadway may be: the street less a cell each side. */
    public static final int WIDEST = 14;
    /** Every other road of the grid: the streets between the main roads. */
    public static final String SIDE = "side";

    /**
     * Whether line {@code index} of the road grid is a main road. The grid's lines lie five chunks apart
     * (chunk 5n + 2); along each axis the main roads lie {@code spacing} lines apart on average, each moved up to
     * {@code jitter} lines on by the seed, so they come 2 to 4 lines apart with the defaults (3 and 1) and no two
     * side by side. A pure function of the seed: every chunk of a line gives the same answer, in any order, and a
     * main road runs unbroken across the world.
     */
    public static boolean mainLine(long worldSeed, boolean northSouth, int index, int spacing, int jitter) {
        spacing = Math.max(1, spacing);
        if (spacing == 1)
            return true;
        jitter = Math.max(0, Math.min(jitter, spacing - 1));
        int group = Math.floorDiv(index, spacing), offset = index - group * spacing;
        long h = worldSeed ^ (northSouth ? 0x6D61696E4E53L : 0x6D61696E5745L); // "mainNS" / "mainWE"
        h ^= group * 0x9E3779B97F4A7C15L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return offset == (int) Math.floorMod(h, (long) (jitter + 1));
    }

    /**
     * The tier of the road chunk here: {@link #MAIN} on a main line of the grid ({@link #mainLine}), at a junction
     * either of whose roads is one, and on the street a highway leaves a city by; {@link #SIDE} everywhere else.
     * From the seed and the chunk alone: no plan is read.
     */
    public static String tier(CityWorldGenerator generator, int chunkX, int chunkZ) {
        // the grid's lines are at chunk 5n + 2 (2 and 7 of every platmap); a chunk off them answers for the nearest
        boolean onNS = Math.floorMod(chunkX, 5) == 2, onWE = Math.floorMod(chunkZ, 5) == 2;
        int ns = lineLevel(generator, true, Math.floorDiv(chunkX, 5)), we = lineLevel(generator, false, Math.floorDiv(chunkZ, 5));
        int level = onNS == onWE ? Math.max(ns, we) : onNS ? ns : we;
        if (level < 1 && generator.highways != null && generator.highways.exitRoadAt(chunkX, chunkZ))
            level = 1;
        return tierOf(level);
    }

    /** A tier by its level: 0 a side street, 1 a main road, 2 a highway. */
    public static String tierOf(int level) {
        return level >= 2 ? HIGHWAY : level == 1 ? MAIN : SIDE;
    }

    /** The level ({@link #tierOf}) of one line of the road grid, from the seed and the settings alone. */
    public static int lineLevel(CityWorldGenerator generator, boolean northSouth, int index) {
        var settings = generator.getSettings();
        long seed = generator.getWorldSeed();
        if (!mainLine(seed, northSouth, index, settings.mainRoadSpacing, settings.mainRoadJitter))
            return 0;
        return highwayLine(seed, northSouth, index, settings.mainRoadSpacing, settings.highwayEvery) ? 2 : 1;
    }

    /**
     * Whether a MAIN line of the grid is a highway (7.10): one main road in every {@code every}, evenly, begun where
     * the seed says (0: none). On CityWorld's own land that is a dual carriageway across the country about every
     * {@code 5 * mainSpacing * every} chunks; a kind for the {@code highway} tier says what it is made of and where.
     */
    public static boolean highwayLine(long worldSeed, boolean northSouth, int index, int spacing, int every) {
        if (every <= 0)
            return false;
        int group = Math.floorDiv(index, Math.max(1, spacing));
        long h = worldSeed ^ (northSouth ? 0x687761794E53L : 0x687761795745L); // "hwayNS" / "hwayWE"
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return Math.floorMod(group + Math.floorMod(h, (long) every), (long) every) == 0;
    }

    /**
     * {@link #tier(CityWorldGenerator, int, int)} as the chunk's platmap has it ({@code PlatMap.roadTier}): a line
     * that runs through a tunnel or over a bridge is a main road, and where two lines of the grid cross with only
     * one of them built, the road there is of the built line's tier.
     */
    public static String tier(CityWorldGenerator generator, PlatMap platmap, int chunkX, int chunkZ) {
        String planned = platmap == null ? null : platmap.roadTier(chunkX, chunkZ);
        return planned != null ? planned : tier(generator, chunkX, chunkZ);
    }

    /**
     * For F3: the kind and tier of the road chunk here ("cityworld:lane (side)", or the tier alone where the world's
     * own road is laid), or null: not a road, or its platmap is not planned yet (nothing is planned to answer).
     */
    public static String describe(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!generator.roadKinds)
            return null;
        PlatMap map = generator.peekPlatMap(chunkX, chunkZ);
        if (map == null)
            return null;
        return map.getMapLot(chunkX, chunkZ) instanceof me.daddychurchill.CityWorld.Plats.RoadLot road
                ? road.roadKindName(generator) : null;
    }

    // ---------------------------------------------------------------------------------------------- the choice

    /**
     * The kind of the road chunk here, or null: the world lays no kinds (one made before 7.8, or
     * {@code roads.kinds.enabled: false}), or none fits. Asked while the chunk's platmap is planned or drawn, so
     * the zone on the thread is the chunk's.
     */
    public static Road at(CityWorldGenerator generator, PlatMap platmap, int chunkX, int chunkZ) {
        Loaded now = loaded;
        if (!generator.roadKinds || now.kinds().isEmpty())
            return null;
        String tier = tier(generator, platmap, chunkX, chunkZ);
        String district = Palettes.districtOf(platmap);
        CityWorldGenerator.Zone zone = CityWorldGenerator.drawingZone();
        String state = zone == null || zone == CityWorldGenerator.Zone.WORLD ? null : zone.name();
        // the biome is the road chunk's own (as a building's palette theme is its own chunk's): asked only where a
        // kind names biomes at all
        // (one draw a district and tier: every road of the tier in a platmap is the same kind)
        Bound chosen = choose(now, generator, tier, district, state, () -> generator.buildingBiomeAt(chunkX, chunkZ),
                tier.hashCode() ^ platmap.originX * 0xC2B2AE3D27D4EB4FL ^ platmap.originZ * 0x165667B19E3779F9L);
        if (chosen == null)
            return null;
        return road(now, generator, chosen, tier);
    }

    /**
     * The kind of an open highway of vanilla land between two cities (8.0: {@code worldgen/Highways}' deck), or
     * null: the world lays no kinds, or none fits. A kind for the {@code highway} tier (or, where none is, for
     * {@code main}) in the {@code outland} district, on vanilla land, by the land's {@code biome} where the deck runs;
     * of several that fit alike, one by weight for the whole road ({@code salt}: the road's own).
     */
    public static Road forOpenHighway(CityWorldGenerator generator,
            net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, long salt) {
        Loaded now = loaded;
        if (!generator.roadKinds || now.kinds().isEmpty())
            return null;
        Bound chosen = choose(now, generator, HIGHWAY, OUTLAND, null, () -> biome, HIGHWAY.hashCode() ^ salt);
        return chosen == null ? null : road(now, generator, chosen, HIGHWAY);
    }

    /** The district an open highway between two cities is in, for its kind: the land beyond the towns. */
    public static final String OUTLAND = "outland";

    /**
     * Of the kinds that fit a road, the one it is: those that ask for most, a kind written for highways before one
     * for main roads on a highway, and among those one by weight, drawn from {@code salt}. Null: none fits.
     */
    private static Bound choose(Loaded now, CityWorldGenerator generator, String tier, String district, String state,
            java.util.function.Supplier<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> biomeHere,
            long salt) {
        String style = generator.styleHere().name();
        String look = Palettes.lookOf(generator);
        boolean vanillaLand = generator.citySites != null;
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome = null;
        boolean biomeAsked = false;

        boolean highway = HIGHWAY.equals(tier);
        List<Bound> fit = new ArrayList<>();
        int best = -1;
        for (Bound b : now.kinds()) {
            Where w = b.kind().where();
            // (a highway is a main road too: a kind for main roads is its kind where none is written for highways)
            if (b.kind().weight() <= 0.0 || !(has(w.tiers(), tier) || highway && has(w.tiers(), MAIN))
                    || !has(w.districts(), district)
                    || !has(w.styles(), style) || !has(w.looks(), look) || !has(w.states(), state))
                continue;
            String land = w.land().toLowerCase(Locale.ROOT);
            if (land.equals("cityworld") && vanillaLand || land.equals("vanilla") && !vanillaLand)
                continue;
            if (!w.biomes().isEmpty()) {
                if (!biomeAsked) {
                    biome = biomeHere.get();
                    biomeAsked = true;
                }
                if (!now.biomes().computeIfAbsent(b.id(), id -> BiomeMatch.parse(w.biomes())).matches(biome))
                    continue;
            }
            int rank = w.rank();
            if (rank > best) {
                best = rank;
                fit.clear();
            }
            if (rank == best)
                fit.add(b);
        }
        if (fit.isEmpty())
            return null;
        if (highway && fit.size() > 1 && fit.stream().anyMatch(b -> names(b.kind().where().tiers(), HIGHWAY)))
            fit.removeIf(b -> !names(b.kind().where().tiers(), HIGHWAY));
        Bound chosen = fit.get(0);
        if (fit.size() > 1) {
            double total = 0;
            for (Bound b : fit)
                total += b.kind().weight();
            long h = generator.getWorldSeed() ^ 0x726F61646B696E64L ^ salt; // "roadkind"
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            double roll = (h >>> 11) * 0x1.0p-53 * total;
            for (Bound b : fit) {
                chosen = b;
                if ((roll -= b.kind().weight()) < 0)
                    break;
            }
        }
        return chosen;
    }

    /** A chosen kind as it is laid, its blocks found. */
    private static Road road(Loaded now, CityWorldGenerator generator, Bound chosen, String tier) {
        Kind k = chosen.kind();
        // a look's own street palette outranks a kind that was not written for the look
        boolean named = !k.where().looks().isEmpty();
        Object[] parts = now.parts().computeIfAbsent(chosen.id(), id -> find(id, k, generator.getWorldSeed()));
        return new Road(chosen.id(), tier,
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_SURFACE) ? (Surface) parts[0] : null,
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_SIDEWALK) ? (Material) parts[1] : null,
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_LINES) ? (Material) parts[2] : null,
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_BRIDGE) ? (Material) parts[3] : null,
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_BRIDGE_RAIL) ? (Material) parts[4] : null,
                k.markings(), k.lamps(), k.signals(),
                // a roadway narrower than the ten blocks (7.9) leaves a verge each side, between it and the pavement
                // (and one wider, 7.10, takes them from the pavements: a negative verge)
                Math.floorDiv(FULL_WIDTH - k.width(), 2), (Surface) parts[5], k.flush(), (Strip) parts[6],
                named || !Palettes.lookFills(generator, Palettes.Part.STREET_SURFACE) ? (Surface) parts[7] : null);
    }

    /** Whether a list names this value itself (an empty list, "any", does not). */
    private static boolean names(List<String> names, String value) {
        return !names.isEmpty() && has(names, value);
    }

    /** An empty list is "any"; a road with no value for it (no district, no look) fits only "any". */
    private static boolean has(List<String> names, String value) {
        if (names.isEmpty())
            return true;
        if (value == null)
            return false;
        for (String n : names)
            if (n.trim().equalsIgnoreCase(value))
                return true;
        return false;
    }

    /** A kind's blocks: {surface, sidewalk, lines, bridge, bridge rail, verge, median}, each null where it names none. */
    private static Object[] find(String id, Kind k, long worldSeed) {
        Surface verge = mix(id, "verge", k.verge(), worldSeed);
        if (verge == null) // a narrow road that names no verge is edged with grass
            verge = new Surface(List.of(Material.GRASS_BLOCK), List.of(1));
        return new Object[] { mix(id, "surface", k.surface(), worldSeed),
                k.sidewalk().map(n -> one(id, "sidewalk", n, worldSeed)).orElse(null),
                k.lines().map(n -> one(id, "lines", n, worldSeed)).orElse(null),
                k.bridge().map(n -> one(id, "bridge", n, worldSeed)).orElse(null),
                k.bridgeRail().map(n -> one(id, "bridge_rail", n, worldSeed)).orElse(null), verge,
                k.median().map(m -> {
                    Surface block = mix(id, "median", m.block(), worldSeed);
                    // (an even number of cells: the road is an even width, and a median of one or three would leave
                    // one carriageway a cell wider than the other and the old centre line beside it)
                    return new Strip((m.width() + 1) & ~1, block != null ? block : new Surface(List.of(Material.GRASS_BLOCK), List.of(1)),
                            m.rail().map(n -> one(id, "median rail", n, worldSeed)).orElse(null), m.lamps());
                }).orElse(null), parking(id, k, worldSeed) };
    }

    /**
     * What a car park or a drive that opens onto a road of this kind is paved in (8.0): the kind's {@code parking}
     * where it names one; else the paved blocks of its {@code surface} (those not in {@code #cityworld:road/unpaved},
     * the blocks dug with a shovel: dirt, a dirt path, gravel, sand), by their weights, so a car park off an
     * industrial road is its concrete and one off a construction site's road leaves the mud out; null where that
     * leaves nothing (a farm track's dirt path: no car park of dirt) or the kind names no surface, and the car park
     * is the world's paving as it always was.
     */
    private static Surface parking(String id, Kind k, long worldSeed) {
        if (k.parking().isPresent())
            return mix(id, "parking", k.parking(), worldSeed);
        Surface surface = mix(id, "surface", k.surface(), worldSeed);
        return surface == null ? null : surface.paved();
    }

    /** The blocks a road's surface may hold that are ground, not paving ({@link #parking}). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> UNPAVED = MaterialTags
            .key(CityWorldMod.MODID + ":road/unpaved");

    /** A part that is one block or several by weight: null where it is left out, or names nothing this game has. */
    private static Surface mix(String id, String part, Optional<Either<String, Map<String, Integer>>> named,
            long worldSeed) {
        if (named.isEmpty())
            return null;
        List<Material> blocks = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        named.get().ifLeft(name -> {
            Material m = one(id, part, name, worldSeed);
            if (m != null) {
                blocks.add(m);
                weights.add(1);
            }
        }).ifRight(mix -> mix.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            Material m = one(id, part, e.getKey(), worldSeed);
            if (m != null) {
                blocks.add(m);
                weights.add(e.getValue());
            }
        }));
        return blocks.isEmpty() ? null : new Surface(blocks, weights);
    }

    /** A block by id, or one of a tag's ({@code #namespace:path}) for the world; null (and a line in the log) for neither. */
    private static Material one(String id, String part, String name, long worldSeed) {
        name = name.trim();
        if (name.startsWith("#")) {
            List<Material> pool = ResourceLocation.tryParse(name.substring(1)) == null ? List.of()
                    : MaterialTags.resolve(MaterialTags.key(name.substring(1)));
            if (pool.isEmpty())
                return null; // an empty tag is how a pack leaves a part to a mod that may not be there: no warning
            long h = worldSeed ^ (id.hashCode() * 0x9E3779B97F4A7C15L) ^ part.hashCode();
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h ^= h >>> 31;
            return pool.get((int) Math.floorMod(h, (long) pool.size()));
        }
        Material m = ResourceLocation.tryParse(name) == null ? null : Material.of(name);
        if (m == null || m == Material.AIR || m.getBlock() == null) {
            CityWorldMod.LOGGER.warn("CityWorld roads: {} names {} \"{}\", which is no block here: left out", id, part, name);
            return null;
        }
        return m;
    }
}
