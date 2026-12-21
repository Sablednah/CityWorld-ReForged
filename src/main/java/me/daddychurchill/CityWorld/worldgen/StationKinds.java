package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The kinds of railway station a world builds (8.0): {@code data/<namespace>/cityworld/station/<name>.json}.
 *
 * <pre>
 * {
 *   "where": { "min_districts": 3, "max_districts": 3, "tracks": [2], "ends": ["terminus"],
 *              "biomes": ["#c:is_desert", "desert"], "styles": ["modern"], "looks": [] },
 *   "weight": 1,
 *   "platform": { "surface": "minecraft:polished_andesite", "edge": "minecraft:smooth_stone", "base": "minecraft:stone_bricks",
 *                 "head": false },
 *   "canopy": { "type": "flat", "length": 24, "roof": "minecraft:smooth_stone_slab", "posts": "minecraft:iron_bars",
 *               "frame": "minecraft:polished_deepslate", "glass": "minecraft:glass", "post_every": 8 },
 *   "building": { "type": "house", "length": 15, "depth": 7, "height": 4,
 *                 "walls": { "minecraft:bricks": 5, "minecraft:granite": 1 }, "base": "minecraft:stone_bricks",
 *                 "trim": "minecraft:stone_bricks", "floor": "minecraft:spruce_planks", "ceiling": "minecraft:spruce_planks",
 *                 "roof": "pitched", "roof_block": "minecraft:deepslate_tiles", "roof_stairs": "minecraft:deepslate_tile_stairs",
 *                 "roof_slab": "minecraft:deepslate_tile_slab", "windows": "minecraft:glass_pane",
 *                 "door": "minecraft:spruce_door", "clock": true, "rooms": true },
 *   "forecourt": { "depth": 5, "surface": "minecraft:stone_bricks", "edge": "minecraft:smooth_stone", "lamps": true, "benches": true },
 *   "footbridge": { "type": "open", "deck": "minecraft:stone_bricks", "stairs": "minecraft:stone_brick_stairs",
 *                   "rail": "minecraft:iron_bars", "roof": "minecraft:smooth_stone_slab" },
 *   "fittings": { "lamp": "minecraft:lantern", "lamp_post": "minecraft:spruce_fence", "lamp_every": 8,
 *                 "bench": "minecraft:spruce_stairs", "sign": "minecraft:spruce_sign", "buffer": "minecraft:iron_block" }
 * }
 * </pre>
 *
 * A station was one thing everywhere: a platform of polished andesite, a slab roof, a sign. A station kind says what
 * a station is <em>somewhere</em>: beside a city of a size ({@code min_districts}, {@code max_districts}: the city's
 * width in districts), on a line of one track or two ({@code tracks}), where the line ends or runs through
 * ({@code ends}: {@code terminus}, {@code through}), in a biome ({@code biomes}, named as a road kind names them,
 * {@link BiomeMatch}: the station's own ground), in a world style or look. An empty list is "any". Of the kinds that
 * fit a station the ones that ask for most win (a look before a biome, a biome before a style, a style before a
 * size, a size before tracks and ends), and among those one is drawn by {@code weight}, by the seed and the
 * station's place: the same every time. A pack takes a built-in kind out with a file of the same name whose
 * {@code weight} is 0, and changes one by writing it again.
 *
 * <p>Every part may be left out, and every block of a part: a block left out is CityWorld's own for that part. A
 * block is an id, a tag ({@code "#namespace:path"}: one block of it for the station) or, where the example shows a
 * map, a map of ids to weights laid cell by cell as a mix. {@code canopy.type}: {@code none}, {@code flat} (a roof
 * on posts over the platform), {@code pitched} (a gabled one) or {@code shed} (a glazed train shed over the tracks
 * and both platforms). {@code building.type}: {@code none}, {@code shelter} (an open-fronted hut behind the
 * platform) or {@code house} (a station building on the city's side, a door to the platform and one to the
 * forecourt, a waiting room and a ticket office). {@code footbridge.type}: {@code none}, {@code crossing} (boards
 * laid across the tracks), {@code open} or {@code covered} (a bridge over them): between the two platforms of a line
 * of two tracks. {@code platform.head}: a platform across the end of the line, behind the buffers.
 *
 * <p>The owner, 2026-12-18: "improved stations (and of course datapack options for people to configure them)".
 */
public final class StationKinds {

    private StationKinds() {}

    private static final Codec<List<String>> NAMES = Codec.STRING.listOf();
    /** A block, a tag, or blocks by weight. */
    private static final Codec<Either<String, Map<String, Integer>>> MIX = Codec.either(Codec.STRING,
            Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1000)));

    /** The longest and deepest a station building may be asked for, and the deepest forecourt. */
    public static final int MAX_LENGTH = 36, MAX_DEPTH = 9, MAX_FORECOURT = 8;

    public record Where(int minDistricts, int maxDistricts, List<Integer> tracks, List<String> ends, List<String> biomes,
            List<String> styles, List<String> looks) {
        public static final Where ANY = new Where(0, 99, List.of(), List.of(), List.of(), List.of(), List.of());
        public static final Codec<Where> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 99).optionalFieldOf("min_districts", 0).forGetter(Where::minDistricts),
                Codec.intRange(0, 99).optionalFieldOf("max_districts", 99).forGetter(Where::maxDistricts),
                Codec.intRange(1, 2).listOf().optionalFieldOf("tracks", List.of()).forGetter(Where::tracks),
                NAMES.optionalFieldOf("ends", List.of()).forGetter(Where::ends),
                NAMES.optionalFieldOf("biomes", List.of()).forGetter(Where::biomes),
                NAMES.optionalFieldOf("styles", List.of()).forGetter(Where::styles),
                NAMES.optionalFieldOf("looks", List.of()).forGetter(Where::looks))
                .apply(i, Where::new));

        /** How much this asks for: the more, the sooner it is chosen over a kind that asks for less. */
        int rank() {
            return (looks.isEmpty() ? 0 : 32) + (biomes.isEmpty() ? 0 : 8) + (styles.isEmpty() ? 0 : 4)
                    + (minDistricts > 0 || maxDistricts < 99 ? 2 : 0) + (tracks.isEmpty() ? 0 : 1)
                    + (ends.isEmpty() ? 0 : 1);
        }
    }

    public record Platform(Optional<Either<String, Map<String, Integer>>> surface, Optional<String> edge,
            Optional<String> base, boolean head) {
        public static final Platform DEFAULT = new Platform(Optional.empty(), Optional.empty(), Optional.empty(), false);
        public static final Codec<Platform> CODEC = RecordCodecBuilder.create(i -> i.group(
                MIX.optionalFieldOf("surface").forGetter(Platform::surface),
                Codec.STRING.optionalFieldOf("edge").forGetter(Platform::edge),
                Codec.STRING.optionalFieldOf("base").forGetter(Platform::base),
                // a platform across the end of the line, behind the buffers, from one side platform to the other
                Codec.BOOL.optionalFieldOf("head", false).forGetter(Platform::head))
                .apply(i, Platform::new));
    }

    public record Canopy(String type, int length, Optional<String> roof, Optional<String> posts, Optional<String> frame,
            Optional<String> glass, int postEvery) {
        public static final Canopy DEFAULT = new Canopy("flat", Railways.STATION_LEN, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), 8);
        public static final Codec<Canopy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("type", "flat").forGetter(Canopy::type),
                Codec.intRange(4, Railways.STATION_LEN).optionalFieldOf("length", Railways.STATION_LEN).forGetter(Canopy::length),
                Codec.STRING.optionalFieldOf("roof").forGetter(Canopy::roof),
                Codec.STRING.optionalFieldOf("posts").forGetter(Canopy::posts),
                Codec.STRING.optionalFieldOf("frame").forGetter(Canopy::frame),
                Codec.STRING.optionalFieldOf("glass").forGetter(Canopy::glass),
                Codec.intRange(3, 16).optionalFieldOf("post_every", 8).forGetter(Canopy::postEvery))
                .apply(i, Canopy::new));
    }

    public record Building(String type, int length, int depth, int height,
            Optional<Either<String, Map<String, Integer>>> walls, Optional<String> base, Optional<String> trim,
            Optional<Either<String, Map<String, Integer>>> floor, Optional<String> ceiling, String roof,
            Optional<String> roofBlock, Optional<String> roofStairs, Optional<String> roofSlab, Optional<String> windows,
            Optional<String> door, Details details) {
        public static final Building NONE = new Building("none", 15, 7, 4, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), "pitched", Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Details.DEFAULT);
        public static final Codec<Building> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("type", "house").forGetter(Building::type),
                Codec.intRange(5, MAX_LENGTH).optionalFieldOf("length", 15).forGetter(Building::length),
                Codec.intRange(2, MAX_DEPTH).optionalFieldOf("depth", 7).forGetter(Building::depth),
                Codec.intRange(3, 6).optionalFieldOf("height", 4).forGetter(Building::height),
                MIX.optionalFieldOf("walls").forGetter(Building::walls),
                Codec.STRING.optionalFieldOf("base").forGetter(Building::base),
                Codec.STRING.optionalFieldOf("trim").forGetter(Building::trim),
                MIX.optionalFieldOf("floor").forGetter(Building::floor),
                Codec.STRING.optionalFieldOf("ceiling").forGetter(Building::ceiling),
                Codec.STRING.optionalFieldOf("roof", "pitched").forGetter(Building::roof),
                Codec.STRING.optionalFieldOf("roof_block").forGetter(Building::roofBlock),
                Codec.STRING.optionalFieldOf("roof_stairs").forGetter(Building::roofStairs),
                Codec.STRING.optionalFieldOf("roof_slab").forGetter(Building::roofSlab),
                Codec.STRING.optionalFieldOf("windows").forGetter(Building::windows),
                Codec.STRING.optionalFieldOf("door").forGetter(Building::door),
                Details.MAP_CODEC.forGetter(Building::details))
                .apply(i, Building::new));
    }

    /** The rest of a building (its codec is at sixteen fields): a clock over the door, furnished rooms. */
    public record Details(boolean clock, boolean rooms) {
        public static final Details DEFAULT = new Details(true, true);
        public static final com.mojang.serialization.MapCodec<Details> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.optionalFieldOf("clock", true).forGetter(Details::clock),
                Codec.BOOL.optionalFieldOf("rooms", true).forGetter(Details::rooms))
                .apply(i, Details::new));
    }

    public record Forecourt(int depth, Optional<Either<String, Map<String, Integer>>> surface, Optional<String> edge,
            boolean lamps, boolean benches) {
        public static final Forecourt NONE = new Forecourt(0, Optional.empty(), Optional.empty(), false, false);
        public static final Codec<Forecourt> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, MAX_FORECOURT).optionalFieldOf("depth", 4).forGetter(Forecourt::depth),
                MIX.optionalFieldOf("surface").forGetter(Forecourt::surface),
                Codec.STRING.optionalFieldOf("edge").forGetter(Forecourt::edge),
                Codec.BOOL.optionalFieldOf("lamps", true).forGetter(Forecourt::lamps),
                Codec.BOOL.optionalFieldOf("benches", true).forGetter(Forecourt::benches))
                .apply(i, Forecourt::new));
    }

    public record Footbridge(String type, Optional<String> deck, Optional<String> stairs, Optional<String> rail,
            Optional<String> roof) {
        public static final Footbridge NONE = new Footbridge("none", Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty());
        public static final Codec<Footbridge> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("type", "open").forGetter(Footbridge::type),
                Codec.STRING.optionalFieldOf("deck").forGetter(Footbridge::deck),
                Codec.STRING.optionalFieldOf("stairs").forGetter(Footbridge::stairs),
                Codec.STRING.optionalFieldOf("rail").forGetter(Footbridge::rail),
                Codec.STRING.optionalFieldOf("roof").forGetter(Footbridge::roof))
                .apply(i, Footbridge::new));
    }

    public record Fittings(Optional<String> lamp, Optional<String> lampPost, int lampEvery, Optional<String> bench,
            Optional<String> sign, Optional<String> buffer) {
        public static final Fittings DEFAULT = new Fittings(Optional.empty(), Optional.empty(), 8, Optional.empty(),
                Optional.empty(), Optional.empty());
        public static final Codec<Fittings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("lamp").forGetter(Fittings::lamp),
                Codec.STRING.optionalFieldOf("lamp_post").forGetter(Fittings::lampPost),
                Codec.intRange(0, 40).optionalFieldOf("lamp_every", 8).forGetter(Fittings::lampEvery),
                Codec.STRING.optionalFieldOf("bench").forGetter(Fittings::bench),
                Codec.STRING.optionalFieldOf("sign").forGetter(Fittings::sign),
                Codec.STRING.optionalFieldOf("buffer").forGetter(Fittings::buffer))
                .apply(i, Fittings::new));
    }

    public record Kind(Where where, double weight, Platform platform, Canopy canopy, Building building,
            Forecourt forecourt, Footbridge footbridge, Fittings fittings) {
        public static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Where.CODEC.optionalFieldOf("where", Where.ANY).forGetter(Kind::where),
                Codec.doubleRange(0.0, 1000.0).optionalFieldOf("weight", 1.0).forGetter(Kind::weight),
                Platform.CODEC.optionalFieldOf("platform", Platform.DEFAULT).forGetter(Kind::platform),
                Canopy.CODEC.optionalFieldOf("canopy", Canopy.DEFAULT).forGetter(Kind::canopy),
                Building.CODEC.optionalFieldOf("building", Building.NONE).forGetter(Kind::building),
                Forecourt.CODEC.optionalFieldOf("forecourt", Forecourt.NONE).forGetter(Kind::forecourt),
                Footbridge.CODEC.optionalFieldOf("footbridge", Footbridge.NONE).forGetter(Kind::footbridge),
                Fittings.CODEC.optionalFieldOf("fittings", Fittings.DEFAULT).forGetter(Kind::fittings))
                .apply(i, Kind::new));
    }

    public static final ResourceKey<Registry<Kind>> STATIONS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "station"));

    // ------------------------------------------------------------------------------------------- a kind, found

    /** One block, or several laid cell by cell by their weights. */
    public static final class Mix {
        private final BlockState[] blocks;
        private final int[] upTo; // running totals of the weights
        private final int total;

        Mix(List<BlockState> blocks, List<Integer> weights) {
            this.blocks = blocks.toArray(new BlockState[0]);
            this.upTo = new int[this.blocks.length];
            int sum = 0;
            for (int n = 0; n < upTo.length; n++)
                upTo[n] = sum += weights.get(n);
            this.total = sum;
        }

        static Mix of(BlockState one) {
            return new Mix(List.of(one), List.of(1));
        }

        /** The block of the cell at these world coordinates: the same every time it is asked. */
        public BlockState at(long worldSeed, int x, int y, int z) {
            if (blocks.length == 1)
                return blocks[0];
            long h = worldSeed ^ 0x73746174696F6EL; // "station"
            h ^= x * 0xC2B2AE3D27D4EB4FL;
            h ^= y * 0x9E3779B97F4A7C15L;
            h ^= z * 0x165667B19E3779F9L;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            int roll = (int) Math.floorMod(h, (long) total);
            for (int n = 0; n < upTo.length; n++)
                if (roll < upTo[n])
                    return blocks[n];
            return blocks[blocks.length - 1];
        }

        public BlockState main() {
            int best = 0;
            for (int n = 1; n < blocks.length; n++)
                if (upTo[n] - upTo[n - 1] > (best == 0 ? upTo[0] : upTo[best] - upTo[best - 1]))
                    best = n;
            return blocks[best];
        }
    }

    /**
     * A kind with its blocks found: every block is there (the kind's, or CityWorld's own where the kind names none
     * or names nothing this game has). The numbers are the kind's own.
     */
    public record Station(String id, Kind kind, Mix platform, BlockState platformEdge, BlockState platformBase,
            BlockState canopyRoof, BlockState canopyPosts, BlockState canopyFrame, BlockState canopyGlass, Mix walls,
            BlockState base, BlockState trim, Mix floor, BlockState ceiling, BlockState roofBlock, BlockState roofStairs,
            BlockState roofSlab, BlockState windows, BlockState door, Mix forecourt, BlockState forecourtEdge,
            BlockState bridgeDeck, BlockState bridgeStairs, BlockState bridgeRail, BlockState bridgeRoof, BlockState lamp,
            BlockState lampPost, BlockState bench, BlockState sign, BlockState buffer) {

        public boolean house() {
            return kind.building().type().equalsIgnoreCase("house");
        }

        public boolean shelter() {
            return kind.building().type().equalsIgnoreCase("shelter");
        }

        public String canopy() {
            return kind.canopy().type().toLowerCase(java.util.Locale.ROOT);
        }

        public boolean bridge() {
            return !kind.footbridge().type().equalsIgnoreCase("none");
        }
    }

    private record Bound(String id, Kind kind) {}

    /** The files of this game, each one's blocks as they are first asked for, and its biomes. */
    private record Loaded(List<Bound> kinds, Map<String, Station> found, Map<String, BiomeMatch> biomes) {}

    private static volatile Loaded loaded = new Loaded(List.of(), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());

    /** Reads the registry off a loaded level. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Kind> registry = access.registryOrThrow(STATIONS);
            List<Bound> kinds = new ArrayList<>();
            for (var e : registry.entrySet())
                kinds.add(new Bound(e.getKey().location().toString(), e.getValue()));
            kinds.sort(Comparator.comparing(Bound::id));
            loaded = new Loaded(List.copyOf(kinds), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
            if (!kinds.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld stations: {} kind(s)", kinds.size());
        } catch (RuntimeException e) {
            loaded = new Loaded(List.of(), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
            CityWorldMod.LOGGER.warn("CityWorld stations: could not read the registry: {}", e.toString());
        }
    }

    /** How many station kinds are known, and how many of them a station may be given (the self-test). */
    public static int count() {
        return loaded.kinds().size();
    }

    public static int offered() {
        int n = 0;
        for (Bound b : loaded.kinds())
            if (b.kind().weight() > 0.0)
                n++;
        return n;
    }

    /** The ids of every kind that is offered, in order (the self-test, the survey). */
    public static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (Bound b : loaded.kinds())
            if (b.kind().weight() > 0.0)
                out.add(b.id());
        return out;
    }

    /** A kind by its id with its blocks found, or null (the self-test). */
    public static Station named(String id, long seed) {
        Loaded now = loaded;
        for (Bound b : now.kinds())
            if (b.id().equals(id))
                return find(id, b.kind(), seed);
        return null;
    }

    // ---------------------------------------------------------------------------------------------- the choice

    /**
     * The kind of the station here, or null: none fits (the plain platform is built). From the seed, the settings
     * and the place alone: every chunk of a station is given the same answer.
     *
     * @param districts the city's width in districts
     * @param tracks    1 or 2
     * @param terminus  whether the line ends at this station
     * @param x         the station's own place (its city-end cell): the biome is read over its chunk, and the
     * @param z         draw among equal kinds is by it
     */
    public static Station at(CityWorldGenerator generator, int districts, int tracks, boolean terminus, int x, int z) {
        Loaded now = loaded;
        if (now.kinds().isEmpty())
            return null;
        String style = generator.styleHere().name();
        String look = Palettes.lookOf(generator);
        String end = terminus ? "terminus" : "through";
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome = null;
        boolean biomeAsked = false;
        List<Bound> fit = new ArrayList<>();
        int best = -1;
        for (Bound b : now.kinds()) {
            Where w = b.kind().where();
            if (b.kind().weight() <= 0.0 || districts < w.minDistricts() || districts > w.maxDistricts()
                    || !w.tracks().isEmpty() && !w.tracks().contains(tracks) || !has(w.ends(), end)
                    || !has(w.styles(), style) || !has(w.looks(), look))
                continue;
            if (!w.biomes().isEmpty()) {
                if (!biomeAsked) {
                    biome = generator.landBiomeAt(x, z); // the station's own ground, not its city's
                    biomeAsked = true;
                }
                if (biome == null || !now.biomes().computeIfAbsent(b.id(), id -> BiomeMatch.parse(w.biomes())).matches(biome))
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
        Bound chosen = fit.get(0);
        if (fit.size() > 1) {
            double total = 0;
            for (Bound b : fit)
                total += b.kind().weight();
            long h = generator.getWorldSeed() ^ 0x73746B696E64L; // "stkind"
            h ^= x * 0xC2B2AE3D27D4EB4FL;
            h ^= z * 0x165667B19E3779F9L;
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
        Bound it = chosen;
        long seed = generator.getWorldSeed();
        return now.found().computeIfAbsent(it.id(), id -> find(id, it.kind(), seed));
    }

    /** An empty list is "any"; a station with no value for it (no look) fits only "any". */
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

    // ---------------------------------------------------------------------------------------------- the blocks

    private static Station find(String id, Kind k, long seed) {
        BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
        Mix platform = mix(id, "platform surface", k.platform().surface(), seed, Blocks.POLISHED_ANDESITE.defaultBlockState());
        BlockState roofBlock = one(id, "roof_block", k.building().roofBlock(), seed, Blocks.STONE_BRICKS.defaultBlockState());
        Mix walls = mix(id, "walls", k.building().walls(), seed, Blocks.BRICKS.defaultBlockState());
        Mix floor = mix(id, "floor", k.building().floor(), seed, Blocks.SPRUCE_PLANKS.defaultBlockState());
        BlockState deck = one(id, "footbridge deck", k.footbridge().deck(), seed, stoneBricks);
        return new Station(id, k, platform,
                one(id, "platform edge", k.platform().edge(), seed, Blocks.SMOOTH_STONE.defaultBlockState()),
                one(id, "platform base", k.platform().base(), seed, Blocks.STONE.defaultBlockState()),
                one(id, "canopy roof", k.canopy().roof(), seed, Blocks.SMOOTH_STONE_SLAB.defaultBlockState()),
                one(id, "canopy posts", k.canopy().posts(), seed, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState()),
                one(id, "canopy frame", k.canopy().frame(), seed, Blocks.POLISHED_DEEPSLATE.defaultBlockState()),
                one(id, "canopy glass", k.canopy().glass(), seed, Blocks.GLASS.defaultBlockState()),
                walls, one(id, "base", k.building().base(), seed, stoneBricks),
                one(id, "trim", k.building().trim(), seed, walls.main()), floor,
                one(id, "ceiling", k.building().ceiling(), seed, floor.main()), roofBlock,
                one(id, "roof_stairs", k.building().roofStairs(), seed, null),
                one(id, "roof_slab", k.building().roofSlab(), seed, null),
                one(id, "windows", k.building().windows(), seed, Blocks.GLASS_PANE.defaultBlockState()),
                one(id, "door", k.building().door(), seed, null),
                mix(id, "forecourt surface", k.forecourt().surface(), seed, stoneBricks),
                one(id, "forecourt edge", k.forecourt().edge(), seed, Blocks.SMOOTH_STONE.defaultBlockState()),
                deck, one(id, "footbridge stairs", k.footbridge().stairs(), seed, Blocks.STONE_BRICK_STAIRS.defaultBlockState()),
                one(id, "footbridge rail", k.footbridge().rail(), seed, Blocks.IRON_BARS.defaultBlockState()),
                one(id, "footbridge roof", k.footbridge().roof(), seed, Blocks.SMOOTH_STONE_SLAB.defaultBlockState()),
                one(id, "lamp", k.fittings().lamp(), seed, Blocks.LANTERN.defaultBlockState()),
                one(id, "lamp_post", k.fittings().lampPost(), seed, Blocks.SPRUCE_FENCE.defaultBlockState()),
                one(id, "bench", k.fittings().bench(), seed, Blocks.SPRUCE_STAIRS.defaultBlockState()),
                one(id, "sign", k.fittings().sign(), seed, Blocks.OAK_SIGN.defaultBlockState()),
                one(id, "buffer", k.fittings().buffer(), seed, Blocks.IRON_BLOCK.defaultBlockState()));
    }

    private static Mix mix(String id, String part, Optional<Either<String, Map<String, Integer>>> named, long seed,
            BlockState fallback) {
        List<BlockState> blocks = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        if (named.isPresent())
            named.get().ifLeft(name -> {
                BlockState s = one(id, part, Optional.of(name), seed, null);
                if (s != null) {
                    blocks.add(s);
                    weights.add(1);
                }
            }).ifRight(many -> many.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
                BlockState s = one(id, part, Optional.of(e.getKey()), seed, null);
                if (s != null) {
                    blocks.add(s);
                    weights.add(e.getValue());
                }
            }));
        return blocks.isEmpty() ? Mix.of(fallback) : new Mix(blocks, weights);
    }

    /** A block by id, or one of a tag's ({@code #namespace:path}) for the world; the fallback (and a line in the log) for neither. */
    private static BlockState one(String id, String part, Optional<String> named, long seed, BlockState fallback) {
        if (named.isEmpty())
            return fallback;
        String name = named.get().trim();
        if (name.startsWith("#")) {
            List<Material> pool = ResourceLocation.tryParse(name.substring(1)) == null ? List.of()
                    : MaterialTags.resolve(MaterialTags.key(name.substring(1)));
            if (pool.isEmpty())
                return fallback; // an empty tag is how a pack leaves a part to a mod that may not be there: no warning
            long h = seed ^ (id.hashCode() * 0x9E3779B97F4A7C15L) ^ part.hashCode();
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h ^= h >>> 31;
            return pool.get((int) Math.floorMod(h, (long) pool.size())).getBlockState();
        }
        Material m = ResourceLocation.tryParse(name) == null ? null : Material.of(name);
        if (m == null || m == Material.AIR || m.getBlock() == null) {
            CityWorldMod.LOGGER.warn("CityWorld stations: {} names {} \"{}\", which is no block here: CityWorld's own is used",
                    id, part, name);
            return fallback;
        }
        return m.getBlockState();
    }
}
