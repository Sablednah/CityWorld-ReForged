package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.BlockFace;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * Kinds of building, from data (7.4): the datapack registry {@code cityworld:building}, one file per kind at
 * {@code data/<namespace>/cityworld/building/<name>.json}. A kind says where it goes (districts, world styles,
 * looks), how it is placed (a {@code site} claimed beside a road before the district is filled in, or
 * {@code infill}: a share of the district's ordinary building picks), and what it is: floors and their heights,
 * the walls' and roof's choices, a palette for any of its parts, what furnishes each floor, an optional ground-floor
 * hall drawn facing the road (an engine bay, a police front desk), its loot and its name. Everything a kind does not
 * say is rolled as the district rolls it for any building. The lot is
 * {@link DataBuildingLot}; the format is BUILDINGS.md.
 *
 * <p>CityWorld ships a fire station and a police station this way. A pack removes one by shipping the same file
 * with {@code "placement": {"odds": 0}}, or changes it by shipping its own copy.
 *
 * <p>Read once per world load ({@link #bind}) into a list sorted by id, so the same seed plans the same city whatever
 * order the packs loaded in. Kinds are planned only in a world made with 7.4 or later
 * ({@link CityWorldGenerator#buildingKinds}): a new kind changes how a district is filled in, and an older world's
 * half-built districts were planned without them.
 */
public final class BuildingCatalog {

    private BuildingCatalog() {
    }

    /** A whole-number range, written {@code [min, max]} or as one number. */
    public record Span(int min, int max) {
        public static final Codec<Span> CODEC = Codec.either(Codec.INT, Codec.INT.listOf()).xmap(
                e -> e.map(n -> new Span(n, n), l -> l.isEmpty() ? new Span(1, 1)
                        : new Span(l.get(0), l.size() > 1 ? Math.max(l.get(0), l.get(1)) : l.get(0))),
                s -> s.min == s.max ? com.mojang.datafixers.util.Either.left(s.min)
                        : com.mojang.datafixers.util.Either.right(List.of(s.min, s.max)));

        public int roll(Odds odds) {
            return max <= min ? min : min + odds.getRandomInt(max - min + 1);
        }
    }

    /**
     * Where and how often. {@code kind} {@code site}: {@code odds} is the chance a district (a platmap of one of its
     * districts) gets it, {@code count} how many then, {@code width} how many chunks it runs along its road.
     * {@code infill}: {@code odds} is its share of the district's building picks, and {@code floods} lets it spread
     * over neighbouring lots as an ordinary building does. {@code group} (sites): kinds that name the same group are
     * one choice. A district rolls once for the group, at the highest {@code odds} among the members that may stand
     * there, and stands one of them, each member's own {@code odds} its weight: a place of worship is a church, a
     * synagogue, a mosque or a temple, never two of them in a district.
     */
    public record Placement(String kind, double odds, Span count, Span width, boolean besideRoad, boolean floods,
            Optional<String> group) {
        public static final Placement DEFAULT = new Placement("site", 0.1, new Span(1, 1), new Span(1, 1), true, false,
                Optional.empty());
        public static final Codec<Placement> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("kind", "site").forGetter(Placement::kind),
                Codec.DOUBLE.optionalFieldOf("odds", 0.1).forGetter(Placement::odds),
                Span.CODEC.optionalFieldOf("count", new Span(1, 1)).forGetter(Placement::count),
                Span.CODEC.optionalFieldOf("width", new Span(1, 1)).forGetter(Placement::width),
                Codec.BOOL.optionalFieldOf("beside_road", true).forGetter(Placement::besideRoad),
                Codec.BOOL.optionalFieldOf("floods", false).forGetter(Placement::floods),
                Codec.STRING.optionalFieldOf("group").forGetter(Placement::group))
                .apply(i, Placement::new));

        public boolean site() {
            return !"infill".equalsIgnoreCase(kind);
        }
    }

    /** Storeys above and below the street, the height of one, and of the ground floor when it is taller. */
    public record Floors(Optional<Span> above, Optional<Span> below, int height, Optional<Integer> groundHeight) {
        public static final Floors DEFAULT = new Floors(Optional.empty(), Optional.empty(), 4, Optional.empty());
        public static final Codec<Floors> CODEC = RecordCodecBuilder.create(i -> i.group(
                Span.CODEC.optionalFieldOf("above").forGetter(Floors::above),
                Span.CODEC.optionalFieldOf("below").forGetter(Floors::below),
                Codec.intRange(4, 8).optionalFieldOf("height", 4).forGetter(Floors::height),
                Codec.intRange(4, 12).optionalFieldOf("ground_height").forGetter(Floors::groundHeight))
                .apply(i, Floors::new));
    }

    /**
     * The walls: how far in from the lot's edge they stand ({@code inset}), whether the floor slabs stop flush with
     * them ({@code flat}; unset or false lets them run past, the ribbed look), {@code rounded} corners, and three
     * lists a building picks one of: {@code corners}, {@code taper} (how the tower steps as it rises),
     * {@code pattern} (how the wall's two rhythms alternate), and the windows' rhythm {@code across} a wall and
     * {@code up} a storey. Anything unset is the district's own roll. {@code dressed: false} keeps the district's
     * spawn files off it (signs, wall kit, roof clutter): only a file that names the kind in its {@code lots}
     * places anything on or in it.
     */
    public record Walls(Optional<Span> inset, Optional<Boolean> flat, Optional<Boolean> rounded, List<String> corners,
            List<String> taper, List<String> pattern, List<String> across, List<String> up, boolean dressed) {
        public static final Walls DEFAULT = new Walls(Optional.empty(), Optional.empty(), Optional.empty(), List.of(),
                List.of(), List.of(), List.of(), List.of(), true);
        public static final Codec<Walls> CODEC = RecordCodecBuilder.create(i -> i.group(
                Span.CODEC.optionalFieldOf("inset").forGetter(Walls::inset),
                Codec.BOOL.optionalFieldOf("flat").forGetter(Walls::flat),
                Codec.BOOL.optionalFieldOf("rounded").forGetter(Walls::rounded),
                Codec.STRING.listOf().optionalFieldOf("corners", List.of()).forGetter(Walls::corners),
                Codec.STRING.listOf().optionalFieldOf("taper", List.of()).forGetter(Walls::taper),
                Codec.STRING.listOf().optionalFieldOf("pattern", List.of()).forGetter(Walls::pattern),
                Codec.STRING.listOf().optionalFieldOf("across", List.of()).forGetter(Walls::across),
                Codec.STRING.listOf().optionalFieldOf("up", List.of()).forGetter(Walls::up),
                Codec.BOOL.optionalFieldOf("dressed", true).forGetter(Walls::dressed))
                .apply(i, Walls::new));
    }

    /** The roof: its shape and what is on it (each a list to pick from), and named extras stood on it. */
    public record Roof(List<String> styles, List<String> features, List<String> extras) {
        public static final Roof DEFAULT = new Roof(List.of(), List.of(), List.of());
        public static final Codec<Roof> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Roof::styles),
                Codec.STRING.listOf().optionalFieldOf("features", List.of()).forGetter(Roof::features),
                Codec.STRING.listOf().optionalFieldOf("extras", List.of()).forGetter(Roof::extras))
                .apply(i, Roof::new));
    }

    /** A ground floor drawn whole, facing the road: its {@code type} and whatever that type reads. */
    public record Hall(String type, Map<String, String> options) {
        public static final Codec<Hall> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("type").forGetter(Hall::type),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("options", Map.of()).forGetter(Hall::options))
                .apply(i, Hall::new));

        public String option(String key, String fallback) {
            return options.getOrDefault(key, fallback);
        }
    }

    /**
     * What is inside: a {@code hall} for the ground floor, or the furnishers (by name) each floor picks one of:
     * {@code ground}, {@code floors} (every floor that has no list of its own), {@code top}, {@code basement}; and
     * the {@code layout} of a floor ({@code walls}, {@code columns}, {@code open}).
     */
    public record Interior(Optional<Hall> hall, List<String> ground, List<String> floors, List<String> top,
            List<String> basement, Optional<String> layout, boolean planned) {
        public static final Interior DEFAULT = new Interior(Optional.empty(), List.of(), List.of(), List.of(), List.of(),
                Optional.empty(), true);
        public static final Codec<Interior> CODEC = RecordCodecBuilder.create(i -> i.group(
                Hall.CODEC.optionalFieldOf("hall").forGetter(Interior::hall),
                Codec.STRING.listOf().optionalFieldOf("ground", List.of()).forGetter(Interior::ground),
                Codec.STRING.listOf().optionalFieldOf("floors", List.of()).forGetter(Interior::floors),
                Codec.STRING.listOf().optionalFieldOf("top", List.of()).forGetter(Interior::top),
                Codec.STRING.listOf().optionalFieldOf("basement", List.of()).forGetter(Interior::basement),
                Codec.STRING.optionalFieldOf("layout").forGetter(Interior::layout),
                Codec.BOOL.optionalFieldOf("planned", true).forGetter(Interior::planned))
                .apply(i, Interior::new));
    }

    public record Kind(String type, String title, List<String> districts, List<String> styles, List<String> looks,
            Optional<String> requiresMod, Placement placement, Floors floors, Walls walls, Roof roof,
            Map<String, List<String>> palette, Interior interior, Optional<String> loot, Optional<String> name,
            boolean ruins) {
        public static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("type", "cityworld:tower").forGetter(Kind::type),
                Codec.STRING.fieldOf("title").forGetter(Kind::title),
                Codec.STRING.listOf().fieldOf("districts").forGetter(Kind::districts),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Kind::styles),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Kind::looks),
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(Kind::requiresMod),
                Placement.CODEC.optionalFieldOf("placement", Placement.DEFAULT).forGetter(Kind::placement),
                Floors.CODEC.optionalFieldOf("floors", Floors.DEFAULT).forGetter(Kind::floors),
                Walls.CODEC.optionalFieldOf("walls", Walls.DEFAULT).forGetter(Kind::walls),
                Roof.CODEC.optionalFieldOf("roof", Roof.DEFAULT).forGetter(Kind::roof),
                Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("palette", Map.of())
                        .forGetter(Kind::palette),
                Interior.CODEC.optionalFieldOf("interior", Interior.DEFAULT).forGetter(Kind::interior),
                Codec.STRING.optionalFieldOf("loot").forGetter(Kind::loot),
                Codec.STRING.optionalFieldOf("name").forGetter(Kind::name),
                Codec.BOOL.optionalFieldOf("ruins", true).forGetter(Kind::ruins))
                .apply(i, Kind::new));
    }

    /** A kind with the id of its file. */
    public record Entry(String id, Kind kind) {
        /** The id as a file-safe word, for a loot table or a probe: {@code cityworld:fire_station} is fire_station. */
        public String path() {
            return id.substring(id.indexOf(':') + 1);
        }
    }

    public static final ResourceKey<Registry<Kind>> BUILDINGS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "building"));

    /** The type of a kind that is no building: an open paved square (Plats/Urban/SquareLot). */
    public static final String SQUARE = "cityworld:square";

    /** The type of a kind that is a stepped pyramid over a square of chunks (Plats/Urban/PyramidLot). */
    public static final String PYRAMID = "cityworld:pyramid";

    /** The kind a lot was planned from (a building's, a square's), or null for any other lot. */
    public static Entry entryOf(PlatLot lot) {
        if (lot instanceof DataBuildingLot data)
            return data.entry();
        if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.PyramidLot pyramid)
            return pyramid.entry();
        if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.SquareLot square)
            return square.entry();
        return null;
    }

    private static volatile List<Entry> kinds = List.of();
    private static final java.util.Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Reads the registry off a loaded level: the kinds whose mod is here and whose odds are above nothing. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Kind> registry = access.registryOrThrow(BUILDINGS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            List<Entry> kept = new ArrayList<>();
            List<String> notes = new ArrayList<>();
            for (var e : files) {
                String id = e.getKey().location().toString();
                Kind k = e.getValue();
                if (!k.requiresMod().map(m -> me.daddychurchill.CityWorld.platform.Platform.isModLoaded(m)).orElse(true)
                        || k.placement().odds() <= 0)
                    continue;
                boolean square = SQUARE.equals(k.type()), pyramid = PYRAMID.equals(k.type());
                if (!"cityworld:tower".equals(k.type()) && !square && !pyramid) {
                    notes.add(id + ": unknown type " + k.type());
                    continue;
                }
                if ((square || pyramid) && !k.placement().site()) {
                    notes.add(id + ": a " + (square ? "square" : "pyramid") + " is placed as a site, not as infill");
                    continue;
                }
                if (!square && !pyramid)
                    notes.addAll(DataBuildingLot.problems(id, k));
                kept.add(new Entry(id, k));
            }
            kinds = List.copyOf(kept);
            String said = kept.stream().map(Entry::id).toList() + " " + notes;
            if (LOGGED.add(said)) {
                CityWorldMod.LOGGER.info("CityWorld buildings: {} kinds {}", kept.size(), kept.stream().map(Entry::id).toList());
                for (String note : notes)
                    CityWorldMod.LOGGER.warn("CityWorld buildings: {}", note);
            }
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld buildings: could not read the registry: {}", e.toString());
        }
    }

    /** Every kind in play, sorted by id. */
    public static List<Entry> all() {
        return kinds;
    }

    public static Entry get(String id) {
        for (Entry e : kinds)
            if (e.id().equalsIgnoreCase(id) || e.path().equalsIgnoreCase(id))
                return e;
        return null;
    }

    /** For a test: these kinds in place of the registry's; run the result to put the registry's back. */
    public static Runnable bindForTest(Map<String, Kind> test) {
        List<Entry> before = kinds;
        List<Entry> now = new ArrayList<>();
        test.forEach((id, k) -> now.add(new Entry(id, k)));
        now.sort(Comparator.comparing(Entry::id));
        kinds = List.copyOf(now);
        return () -> kinds = before;
    }

    private static boolean listed(List<String> list, String value) {
        if (list.isEmpty())
            return true;
        if (value != null)
            for (String s : list)
                if (s.equalsIgnoreCase(value))
                    return true;
        return false;
    }

    private static boolean eligible(CityWorldGenerator generator, PlatMap platmap, Kind k) {
        String district = Palettes.districtOf(platmap);
        if (district == null || k.districts().stream().noneMatch(district::equalsIgnoreCase))
            return false;
        if (!listed(k.styles(), generator.worldStyle.name().toLowerCase(Locale.ROOT)))
            return false;
        return listed(k.looks(), Palettes.lookOf(generator));
    }

    private static long salt(CityWorldGenerator generator, PlatMap platmap, String id) {
        long h = generator.getWorldSeed() ^ (id.hashCode() * 0x9E3779B97F4A7C15L);
        h ^= platmap.originX * 0xC2B2AE3D27D4EB4FL;
        h ^= platmap.originZ * 0x165667B19E3779F9L;
        return h;
    }

    private static final int[][] SIDES = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };
    private static final BlockFace[] FACES = { BlockFace.SOUTH, BlockFace.NORTH, BlockFace.EAST, BlockFace.WEST };

    /**
     * The sites: each kind placed that way claims its chunks, before the district's ordinary buildings fill what is
     * left. Each kind rolls on dice of its own (the world's seed, the platmap, its id), so one kind's odds never
     * move another's.
     */
    public static void placeSites(CityWorldGenerator generator, PlatMap platmap) {
        if (!generator.buildingKinds || kinds.isEmpty() || !generator.getSettings().includeBuildings)
            return;
        // kinds in a group: one roll for the group, then one member by weight (its dice are the group's own)
        java.util.Map<String, List<Entry>> groups = new java.util.TreeMap<>();
        for (Entry e : kinds)
            if (e.kind().placement().site() && e.kind().placement().group().isPresent() && eligible(generator, platmap, e.kind()))
                groups.computeIfAbsent(e.kind().placement().group().get(), g -> new ArrayList<>()).add(e);
        for (var group : groups.entrySet()) {
            List<Entry> members = group.getValue();
            double most = 0, total = 0;
            for (Entry e : members) {
                most = Math.max(most, e.kind().placement().odds());
                total += e.kind().placement().odds();
            }
            Odds odds = new Odds(salt(generator, platmap, "group:" + group.getKey()));
            if (!odds.playOdds(most))
                continue;
            double pick = odds.getRandomDouble() * total;
            Entry chosen = members.get(members.size() - 1);
            for (Entry e : members) {
                pick -= e.kind().placement().odds();
                if (pick < 0) {
                    chosen = e;
                    break;
                }
            }
            int count = chosen.kind().placement().count().roll(odds);
            for (int n = 0; n < count; n++)
                placeSite(generator, platmap, chosen, odds);
        }
        for (Entry e : kinds) {
            Kind k = e.kind();
            if (!k.placement().site() || k.placement().group().isPresent() || !eligible(generator, platmap, k))
                continue;
            Odds odds = new Odds(salt(generator, platmap, e.id()));
            if (!odds.playOdds(k.placement().odds()))
                continue;
            int count = k.placement().count().roll(odds);
            for (int n = 0; n < count; n++)
                placeSite(generator, platmap, e, odds);
        }
    }

    private static void placeSite(CityWorldGenerator generator, PlatMap platmap, Entry e, Odds odds) {
        Placement p = e.kind().placement();
        int width = Math.max(1, Math.min(4, p.width().roll(odds)));
        // a pyramid stands on a square of chunks, as deep as it is wide and never under two
        if (PYRAMID.equals(e.kind().type())) {
            // the width rolled wherever in the district it fits, before anything narrower is tried (most places
            // beside a road have room for two chunks back from it and few for three), and never narrower than
            // the kind's least: "width": 3 is three or nothing
            for (int w = Math.max(2, width); w >= Math.max(2, p.width().min()); w--)
                for (int tries = 0; tries < 40; tries++) {
                    int x = odds.getRandomInt(PlatMap.Width), z = odds.getRandomInt(PlatMap.Width);
                    int first = odds.getRandomInt(4);
                    for (int s = 0; s < 4; s++) {
                        int side = (first + s) % 4;
                        if (p.besideRoad() && !platmap.isExistingRoad(x + SIDES[side][0], z + SIDES[side][1]))
                            continue;
                        int rx = SIDES[side][0] == 0 ? 1 : 0, rz = 1 - rx;
                        // back from the road (or, with no road asked for, the other way from the side tried)
                        int bx = -SIDES[side][0], bz = -SIDES[side][1];
                        if (freeSquare(generator, platmap, x, z, rx, rz, bx, bz, w, p.besideRoad() ? SIDES[side] : null)) {
                            claimSquare(platmap, e, x, z, rx, rz, bx, bz, w, FACES[side]);
                            return;
                        }
                    }
                }
            return;
        }
        for (int tries = 0; tries < 60; tries++) {
            int x = odds.getRandomInt(PlatMap.Width), z = odds.getRandomInt(PlatMap.Width);
            int first = odds.getRandomInt(4);
            for (int s = 0; s < 4; s++) {
                int side = (first + s) % 4;
                if (p.besideRoad() && !platmap.isExistingRoad(x + SIDES[side][0], z + SIDES[side][1]))
                    continue;
                // the run goes along the road: across the way the building faces
                int rx = SIDES[side][0] == 0 ? 1 : 0, rz = 1 - rx;
                for (int w = width; w >= 1; w--)
                    if (free(generator, platmap, x, z, rx, rz, w, p.besideRoad() ? SIDES[side] : null)) {
                        claim(platmap, e, x, z, rx, rz, w, FACES[side]);
                        return;
                    }
                if (!p.besideRoad())
                    break;
            }
        }
    }

    private static boolean free(CityWorldGenerator generator, PlatMap platmap, int x, int z, int rx, int rz, int w,
            int[] road) {
        for (int i = 0; i < w; i++) {
            int cx = x + rx * i, cz = z + rz * i;
            if (!platmap.inBounds(cx, cz) || !platmap.isEmptyLot(cx, cz)
                    || generator.isStructureReserved(platmap.originX + cx, platmap.originZ + cz))
                return false;
            if (road != null && !platmap.isExistingRoad(cx + road[0], cz + road[1]))
                return false;
        }
        return true;
    }

    /** A square of free chunks: {@code w} along the road from (x, z) and {@code w} back from it. */
    private static boolean freeSquare(CityWorldGenerator generator, PlatMap platmap, int x, int z, int rx, int rz, int bx,
            int bz, int w, int[] road) {
        for (int j = 0; j < w; j++)
            if (!free(generator, platmap, x + bx * j, z + bz * j, rx, rz, w, j == 0 ? road : null))
                return false;
        return true;
    }

    private static void claimSquare(PlatMap platmap, Entry e, int x, int z, int rx, int rz, int bx, int bz, int w,
            BlockFace front) {
        // the square's north-west chunk: every chunk of the pyramid counts from it
        int x0 = x + Math.min(0, bx * (w - 1)), z0 = z + Math.min(0, bz * (w - 1));
        me.daddychurchill.CityWorld.Plats.Urban.PyramidLot first = null;
        for (int i = 0; i < w; i++)
            for (int j = 0; j < w; j++) {
                int cx = x0 + i, cz = z0 + j;
                var lot = new me.daddychurchill.CityWorld.Plats.Urban.PyramidLot(platmap, platmap.originX + cx,
                        platmap.originZ + cz, e, front, i, j, w);
                if (first == null)
                    first = lot;
                else
                    lot.makeConnected(first);
                platmap.setLot(cx, cz, lot);
            }
    }

    private static void claim(PlatMap platmap, Entry e, int x, int z, int rx, int rz, int w, BlockFace front) {
        if (SQUARE.equals(e.kind().type())) {
            for (int i = 0; i < w; i++)
                platmap.setLot(x + rx * i, z + rz * i, new me.daddychurchill.CityWorld.Plats.Urban.SquareLot(platmap,
                        platmap.originX + x + rx * i, platmap.originZ + z + rz * i, e, front));
            return;
        }
        DataBuildingLot first = null;
        for (int i = 0; i < w; i++) {
            int cx = x + rx * i, cz = z + rz * i;
            // "left" is the building's own left as it looks out at the road
            boolean reversed = front == BlockFace.SOUTH || front == BlockFace.WEST;
            int part = reversed ? w - 1 - i : i;
            DataBuildingLot lot = DataBuildingLot.of(platmap, platmap.originX + cx, platmap.originZ + cz, e, front,
                    part, w);
            if (first == null)
                first = lot;
            else
                lot.makeConnected(first);
            platmap.setLot(cx, cz, lot);
        }
    }

    /**
     * A kind for one of the district's ordinary building picks, or null for the district's own choice. One roll
     * from the district's dice while any kind is in the running here, and none at all otherwise: a world with no
     * infill kind for a district plans that district as it always did.
     */
    public static PlatLot infill(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
        if (!generator.buildingKinds || kinds.isEmpty())
            return null;
        List<Entry> running = null;
        for (Entry e : kinds)
            if (!e.kind().placement().site() && eligible(generator, platmap, e.kind())) {
                if (running == null)
                    running = new ArrayList<>();
                running.add(e);
            }
        if (running == null)
            return null;
        double roll = odds.getRandomDouble();
        boolean road = platmap.frontsRoad(chunkX - platmap.originX, chunkZ - platmap.originZ);
        for (Entry e : running) {
            roll -= e.kind().placement().odds();
            if (roll < 0)
                return e.kind().placement().besideRoad() && !road ? null
                        : DataBuildingLot.of(platmap, chunkX, chunkZ, e, null, 0, 1);
        }
        return null;
    }
}
