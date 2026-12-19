package me.daddychurchill.CityWorld.worldgen;

import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.RailLot;
import me.daddychurchill.CityWorld.Support.HeightInfo;
import me.daddychurchill.CityWorld.Support.PlatMap;

/**
 * The railways of CityWorld's own land (8.0; {@code roads.kinds.railways}, off by default, worlds stamped 78 only):
 * where the lines are, which towns have a station and which stations are joined. Vanilla land ("Cities apart") has
 * its own planner, {@link Railways}; this one is for the land that is one great grid of districts.
 *
 * <p><b>Everything here is a pure function of the seed, the settings and the land's shape</b>
 * ({@link HeightInfo}): no platmap's plan is read, so a platmap may ask while it is being planned and every platmap
 * a line passes through gives the same answer, in any order, on any thread. The memos only remember answers.
 *
 * <ul>
 * <li><b>Lines</b> run along the grid, west to east in chunk row {@link #ROW_WE} of a row of districts (platmaps)
 * and north to south in chunk column {@link #COL_NS} of a column of them: a strip one chunk wide that no street
 * runs along, crossed by the grid's streets every five chunks. About one row and one column in every
 * {@code every} has a line ({@link #lineAt}).</li>
 * <li><b>Stations</b>: along a line the districts are taken {@code stationEvery} at a time, and the most built-up
 * district of each group that is a town (by the land alone: the share of its chunks that are flat building
 * ground, which is what a district's kind is decided from) has a station, two chunks long, just past the street
 * it stands beside ({@link #stationOf}).</li>
 * <li><b>Segments</b>: a station is joined to the next along its line where they are no more than
 * {@code longestRun} districts apart, the open water between them is no wider than {@code longestViaduct}, and
 * the way does not meet the ramp of a street's bridge ({@link #segmentFrom}). A line through several joined stations is one
 * track end to end; where a segment is not built the track ends in a buffer at the station.</li>
 * <li><b>Double track</b>: a segment with a town of {@code doubleTrack} districts or more at either end.</li>
 * <li><b>Two lines crossing</b>: the north-south line goes over the west-east one, on a bridge in the open and in a
 * bore of its own through a hill ({@link CountryRailDrawing}).</li>
 * </ul>
 *
 * What a chunk of a line is (track, station, which ends are built) is {@link #pieceOn}; the drawing is
 * {@link CountryRailDrawing}, the plan's lots {@link RailLot} ({@link #claim}).
 */
public final class CountryRail {

    /** The chunk row of a platmap a west-east line runs in: clear of the streets (2 and 7) and their roundabouts. */
    public static final int ROW_WE = 4;
    /** The chunk column of a platmap a north-south line runs in. */
    public static final int COL_NS = 9;
    /** The first of a station's two chunks along its line, within its platmap: just past the street at 2 (or 7). */
    public static final int STATION_WE = 3, STATION_NS = 8;
    /** How many chunks a station is long. */
    public static final int STATION_CHUNKS = 2;
    /** A district with less than this share of its chunks wild is a town (a neighbourhood or denser). */
    public static final double TOWN_NATURE = 0.55;

    private final CityWorldGenerator generator;
    private final long seed;
    private final CityWorldSettingsData.CountryRailways settings;

    private final ConcurrentHashMap<Long, Float> natures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Integer> stations = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Segment> segments = new ConcurrentHashMap<>();

    private static final int NONE = Integer.MIN_VALUE;
    private static final Segment NO_SEGMENT = new Segment(NONE, NONE, false, false, "no station beyond");

    private CountryRail(CityWorldGenerator generator, CityWorldSettingsData.CountryRailways settings) {
        this.generator = generator;
        this.seed = generator.getWorldSeed();
        this.settings = settings;
    }

    /**
     * The railways of this world, or null: off, a world made before road kinds (stamp 78), vanilla land (which has
     * {@link Railways}), another realm than the overworld, or a style whose land is not the plain ground (the
     * floating, flooded, dune, maze and astral worlds, and the metro and nature ones).
     */
    public static CountryRail of(CityWorldGenerator generator) {
        var settings = generator.getSettings().countryRailways;
        if (settings == null || !settings.enabled() || !generator.roadKinds || generator.vanillaTerrain
                || generator.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL
                || generator.shapeProvider == null
                || generator.shapeProvider.getClass() != me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal.class
                || !generator.getSettings().includeRoads)
            return null;
        return new CountryRail(generator, settings);
    }

    public CityWorldSettingsData.CountryRailways settings() {
        return settings;
    }

    // ------------------------------------------------------------------------------------------------ lines

    private static long mix(long h) {
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    /**
     * Whether a line runs along this row of platmaps ({@code northSouth} false; {@code index} = the platmaps' z) or
     * this column of them. One in every {@code every} on average, moved by the seed, and never two side by side
     * (from 3 up: with 2 it is every other one, with 1 every one).
     */
    public boolean lineAt(boolean northSouth, int index) {
        if (northSouth && !settings.northSouth())
            return false;
        int every = Math.max(1, settings.every());
        if (every == 1)
            return true;
        int group = Math.floorDiv(index, every), offset = index - group * every;
        long h = mix(seed ^ (northSouth ? 0x7261696C4E53L : 0x7261696C5745L) ^ group * 0x9E3779B97F4A7C15L); // "railNS" / "railWE"
        return offset == (int) Math.floorMod(h, (long) Math.max(1, every - 1));
    }

    /** The chunk of a line at {@code along} chunks along it: {x, z}. */
    public static int[] chunkOf(boolean northSouth, int line, int along) {
        return northSouth ? new int[] { line * PlatMap.Width + COL_NS, along } : new int[] { along, line * PlatMap.Width + ROW_WE };
    }

    private static int stationFrom(boolean northSouth) {
        return northSouth ? STATION_NS : STATION_WE;
    }

    private static long key(boolean northSouth, int line, int index) {
        return (northSouth ? 1L << 62 : 0L) | ((long) (line + (1 << 29)) & 0x3FFFFFFFL) << 31 | ((long) (index + (1 << 29)) & 0x7FFFFFFFL);
    }

    // ---------------------------------------------------------------------------------------------- the land

    private boolean buildable(int chunkX, int chunkZ) {
        return HeightInfo.isBuildableAt(generator, chunkX << 4, chunkZ << 4);
    }

    /**
     * How wild the platmap at ({@code px}, {@code pz}) is, near enough: the share of its chunks that are not flat
     * building ground, with the world's ruralness, which is what {@code ShapeProvider_Normal.getContext} grades a
     * district by (under 0.55 a neighbourhood or denser, under 0.4 a low-rise town, and so on down to a city centre).
     * <p>An estimate, on purpose: one chunk in four, by the height at its middle alone ({@link #SAMPLED} heights a
     * platmap where the plan itself reads five in each of its hundred chunks). A line asks this of every district
     * from one station to the next the first time any of them is planned, and the exact count made that first
     * asking take seconds (measured: 6 to 15 s for a platmap; this is a twentieth of the heights).
     */
    public float nature(int px, int pz) {
        long k = (long) px << 32 ^ (pz & 0xFFFFFFFFL);
        Float known = natures.get(k);
        if (known != null)
            return known;
        int wild = 0;
        for (int x = 1; x < PlatMap.Width; x += 2)
            for (int z = 1; z < PlatMap.Width; z += 2)
                if (generator.getFarBlockY(((px * PlatMap.Width + x) << 4) + 8, ((pz * PlatMap.Width + z) << 4) + 8) != generator.structureLevel)
                    wild++;
        float nature = (float) (wild / (double) SAMPLED + generator.getSettings().ruralnessLevel);
        natures.put(k, nature);
        return nature;
    }

    /** How many chunks of a platmap {@link #nature} looks at. */
    private static final int SAMPLED = (PlatMap.Width / 2) * (PlatMap.Width / 2);

    /** Whether the platmap is a town: a neighbourhood or denser, by the land. */
    public boolean town(int px, int pz) {
        return nature(px, pz) < TOWN_NATURE
                && generator.getSettings().inCityRange(px * PlatMap.Width + PlatMap.Width / 2, pz * PlatMap.Width + PlatMap.Width / 2);
    }

    /** How many of the nine platmaps round this one are towns: the size of the town a station serves. */
    public int townSize(int px, int pz) {
        int size = 0;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (town(px + dx, pz + dz))
                    size++;
        return size;
    }

    // -------------------------------------------------------------------------------------------- stations

    /** Whether platmap {@code p} along a line could hold a station: a town, with flat ground for it and its street. */
    private boolean stationFits(boolean northSouth, int line, int p) {
        int px = northSouth ? line : p, pz = northSouth ? p : line;
        if (!town(px, pz))
            return false;
        int from = stationFrom(northSouth);
        for (int l = from - 1; l < from + STATION_CHUNKS; l++) {
            int[] c = chunkOf(northSouth, line, p * PlatMap.Width + l);
            // (not whether a structure has the ground reserved: that answer changes while a plan is being tried out,
            // CityWorldGenerator.DRY_PLAN, and what is remembered here must not; a structure on a line is dropped)
            if (!buildable(c[0], c[1]))
                return false;
        }
        return true;
    }

    /** The most built-up platmap of a group that could hold a station, from {@code from} on; {@link #NONE} for none. */
    private int pick(boolean northSouth, int line, int group, int from) {
        int every = Math.max(2, settings.stationEvery());
        int best = NONE;
        float bestNature = Float.MAX_VALUE;
        for (int p = Math.max(from, group * every); p < (group + 1) * every; p++) {
            if (!stationFits(northSouth, line, p))
                continue;
            float n = northSouth ? nature(line, p) : nature(p, line);
            if (n < bestNature) {
                bestNature = n;
                best = p;
            }
        }
        return best;
    }

    /**
     * The platmap that has the station of group {@code group} of a line (the platmaps {@code group * stationEvery}
     * on), or {@link #NONE}. Where the group before chose its last platmap and this one its first, this one takes
     * its next best: two stations are never in neighbouring districts.
     */
    private int stationOfGroup(boolean northSouth, int line, int group) {
        return stationOfGroup(northSouth, line, group, 0);
    }

    private int stationOfGroup(boolean northSouth, int line, int group, int depth) {
        long k = key(northSouth, line, group);
        Integer known = stations.get(k);
        if (known != null)
            return known;
        int every = Math.max(2, settings.stationEvery());
        int first = group * every;
        int found = pick(northSouth, line, group, first);
        // (the group before is asked only where this one chose its first platmap, and so on back: a chain that ends
        // at the first group that did not; it is cut off after eight, where the answer is the plain choice)
        if (found == first && depth < 8 && stationOfGroup(northSouth, line, group - 1, depth + 1) == first - 1)
            found = pick(northSouth, line, group, first + 1);
        if (depth == 0)
            stations.put(k, found);
        return found;
    }

    /** Whether platmap {@code p} along a line has a station planned (built only if a segment reaches it). */
    public boolean stationOf(boolean northSouth, int line, int p) {
        return lineAt(northSouth, line) && stationOfGroup(northSouth, line, Math.floorDiv(p, Math.max(2, settings.stationEvery()))) == p;
    }

    /** The next station along a line strictly beyond platmap {@code p} ({@code dir} 1) or before it (-1), within reach. */
    private int nextStation(boolean northSouth, int line, int p, int dir) {
        int every = Math.max(2, settings.stationEvery()), reach = settings.longestRun();
        for (int group = Math.floorDiv(p, every);; group += dir) {
            int s = stationOfGroup(northSouth, line, group);
            if (s != NONE && (dir > 0 ? s > p : s < p))
                return Math.abs(s - p) <= reach ? s : NONE;
            int edge = dir > 0 ? (group + 1) * every : group * every - 1; // the nearest platmap of the next group
            if (Math.abs(edge - p) > reach)
                return NONE;
        }
    }

    // -------------------------------------------------------------------------------------------- segments

    /**
     * One stretch of a line, from the station in platmap {@code from} to the next along, in {@code to}.
     *
     * @param built whether it is laid; {@code why} says why not
     * @param twin  two tracks
     */
    public record Segment(int from, int to, boolean built, boolean twin, String why) {
    }

    /** The segment from the station in platmap {@code a} to the next one along (east or south), or null: none in reach. */
    public Segment segmentFrom(boolean northSouth, int line, int a) {
        long k = key(northSouth, line, a);
        Segment known = segments.get(k);
        if (known == null) {
            int b = nextStation(northSouth, line, a, 1);
            known = b == NONE ? NO_SEGMENT : judge(northSouth, line, a, b);
            segments.put(k, known);
        }
        return known == NO_SEGMENT ? null : known;
    }

    /** The segment that arrives at the station in platmap {@code b} from the one before, or null. */
    public Segment segmentTo(boolean northSouth, int line, int b) {
        int a = nextStation(northSouth, line, b, -1);
        if (a == NONE)
            return null;
        Segment s = segmentFrom(northSouth, line, a);
        return s != null && s.to() == b ? s : null;
    }

    private boolean sea(int chunkX, int chunkZ) {
        return HeightInfo.getHeightsFaster(generator, chunkX << 4, chunkZ << 4).isSea();
    }

    /**
     * Whether the grid lays a street across a line in this chunk of one of its street lines, by the land alone: what
     * {@code PlatMap.placeIntersection} decides for the crossroads the stretch is paved from (the one two chunks
     * north of a west-east line, or west of a north-south one), without a district's missing streets or a
     * structure's reservation, so it may say yes where the plan has none. Never no where the plan has one.
     */
    private boolean streetAcross(boolean northSouth, int chunkX, int chunkZ) {
        int nodeX = northSouth ? chunkX - 2 : chunkX, nodeZ = northSouth ? chunkZ : chunkZ - 2;
        int dx = northSouth ? 5 : 0, dz = northSouth ? 0 : 5;
        if (buildable(nodeX, nodeZ))
            return buildable(nodeX + dx, nodeZ + dz) || bridgeDistance(nodeX, nodeZ, dx, dz) >= 0;
        int back = bridgeDistance(nodeX, nodeZ, -dx, -dz), on = bridgeDistance(nodeX, nodeZ, dx, dz);
        return back >= 0 && on >= 0 && (long) back + on <= generator.shapeProvider.getMaxBridgeReach();
    }

    /** As {@code PlatMap.bridgeDistance}: chunks to the far bank of a street's bridge or tunnel that way, or -1. */
    private int bridgeDistance(int chunkX, int chunkZ, int dx, int dz) {
        boolean polarity = generator.shapeProvider.getBridgePolarityAt(chunkX << 4, chunkZ << 4);
        if (polarity ? dx != 0 : dz != 0)
            return -1;
        int reach = Math.min(generator.shapeProvider.getMaxBridgeReach(), 480), travelled = 0;
        while (true) {
            chunkX += dx;
            chunkZ += dz;
            travelled += Math.abs(dx) + Math.abs(dz);
            if (travelled > reach || generator.shapeProvider.getBridgePolarityAt(chunkX << 4, chunkZ << 4) != polarity)
                return -1;
            if (buildable(chunkX, chunkZ))
                return travelled;
        }
    }

    private Segment judge(boolean northSouth, int line, int a, int b) {
        int from = stationFrom(northSouth);
        int first = a * PlatMap.Width + from + STATION_CHUNKS, last = b * PlatMap.Width + from - 1;
        int wet = 0, widest = 0;
        String why = null;
        for (int along = first; along <= last && why == null; along++) {
            int[] c = chunkOf(northSouth, line, along);
            boolean water = sea(c[0], c[1]);
            wet = water ? wet + 1 : 0;
            widest = Math.max(widest, wet);
            if (wet * 16 > settings.longestViaduct())
                why = "open water wider than " + settings.longestViaduct() + " blocks at chunk " + c[0] + "," + c[1];
            // a street over water here: a raised bridge ramps up from each shore, and a line at street level
            // would run through the ramp (under the level span between the ramps it passes)
            else if (water && Math.floorMod(along, 5) == 2 && !(northSouth
                    ? sea(c[0] - 1, c[1]) && sea(c[0] + 1, c[1])
                    : sea(c[0], c[1] - 1) && sea(c[0], c[1] + 1)) && streetAcross(northSouth, c[0], c[1]))
                why = "a road bridge's ramp at chunk " + c[0] + "," + c[1];
        }
        int doubleTrack = settings.doubleTrack();
        boolean twin = doubleTrack > 0 && (townSize(northSouth ? line : a, northSouth ? a : line) >= doubleTrack
                || townSize(northSouth ? line : b, northSouth ? b : line) >= doubleTrack);
        return new Segment(a, b, why == null, twin, why);
    }

    // ---------------------------------------------------------------------------------------------- pieces

    /**
     * What one chunk of a line holds.
     *
     * @param northSouth the line's axis
     * @param line       the line (its platmaps' z, or x for a north-south one)
     * @param tracks     1 or 2
     * @param station    a station's chunk; then {@code platmap} is its platmap along the line, {@code half} 0 or 1
     *                   (its first or second chunk), and {@code low}/{@code high} the segments each way (null or not
     *                   built: the track ends here that way)
     */
    public record Piece(boolean northSouth, int line, int tracks, boolean station, int platmap, int half, Segment low,
            Segment high) {

        public boolean builtLow() {
            return low != null && low.built();
        }

        public boolean builtHigh() {
            return high != null && high.built();
        }
    }

    /** The piece of a line of this axis in this chunk, or null: no line here, or nothing of it is built here. */
    public Piece pieceOn(boolean northSouth, int chunkX, int chunkZ) {
        int across = northSouth ? chunkX : chunkZ, along = northSouth ? chunkZ : chunkX;
        if (Math.floorMod(across, PlatMap.Width) != (northSouth ? COL_NS : ROW_WE))
            return null;
        int line = Math.floorDiv(across, PlatMap.Width);
        if (!lineAt(northSouth, line))
            return null;
        int p = Math.floorDiv(along, PlatMap.Width), l = along - p * PlatMap.Width, from = stationFrom(northSouth);
        boolean here = stationOf(northSouth, line, p);
        if (here && l >= from && l < from + STATION_CHUNKS) {
            Segment low = segmentTo(northSouth, line, p), high = segmentFrom(northSouth, line, p);
            boolean builtLow = low != null && low.built(), builtHigh = high != null && high.built();
            if (!builtLow && !builtHigh)
                return null;
            return new Piece(northSouth, line, builtLow && low.twin() || builtHigh && high.twin() ? 2 : 1, true, p, l - from,
                    low, high);
        }
        // the station this chunk lies after: its own platmap's where it is past it, else the one before
        int a = here && l >= from + STATION_CHUNKS ? p : nextStation(northSouth, line, here || l < from ? p : p + 1, -1);
        if (a == NONE)
            return null;
        Segment segment = segmentFrom(northSouth, line, a);
        if (segment == null || !segment.built() || p > segment.to())
            return null;
        return new Piece(northSouth, line, segment.twin() ? 2 : 1, false, NONE, 0, segment, segment);
    }

    /** Whether any built line has a chunk in this square of blocks (a structure keeps clear, as of a highway). */
    public boolean crosses(int x0, int z0, int x1, int z1) {
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++)
                if (pieceOn(false, cx, cz) != null || pieceOn(true, cx, cz) != null)
                    return true;
        return false;
    }

    /**
     * Drops a surface structure one of whose pieces would stand on a built line (a village across the track), as a
     * vanilla-land world keeps them off its highways; one underground (a mineshaft, a stronghold) passes beneath.
     */
    public void dropStarts(net.minecraft.world.level.chunk.ChunkAccess chunk) {
        for (var entry : java.util.List.copyOf(chunk.getAllStarts().entrySet())) {
            var start = entry.getValue();
            if (!start.isValid() || entry.getKey().step()
                    != net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES)
                continue;
            var whole = start.getBoundingBox();
            if (!crosses(whole.minX(), whole.minZ(), whole.maxX(), whole.maxZ()))
                continue;
            for (var piece : start.getPieces()) {
                var box = piece.getBoundingBox();
                if (crosses(box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
                    chunk.setStartForStructure(entry.getKey(),
                            net.minecraft.world.level.levelgen.structure.StructureStart.INVALID_START);
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------- the plan

    /**
     * Gives a platmap's plan the lots of the lines through it: called while the platmap is planned, after its roads
     * and before its buildings. A chunk of flat ground becomes a {@link RailLot} (nothing else is built there); a
     * street the line crosses stays a street (a level crossing, drawn over it); hill or water is left as plain wild
     * land, without whatever stood there, for the bore or the viaduct.
     */
    public void claim(PlatMap platmap) {
        for (int axis = 0; axis < 2; axis++) {
            boolean northSouth = axis == 1;
            int line = Math.floorDiv(northSouth ? platmap.originX : platmap.originZ, PlatMap.Width);
            if (!lineAt(northSouth, line))
                continue;
            for (int i = 0; i < PlatMap.Width; i++) {
                int x = northSouth ? COL_NS : i, z = northSouth ? i : ROW_WE;
                int chunkX = platmap.originX + x, chunkZ = platmap.originZ + z;
                Piece piece = pieceOn(northSouth, chunkX, chunkZ);
                if (piece == null)
                    continue;
                PlatLot lot = platmap.getLot(x, z);
                if (lot instanceof RailLot || lot != null && (lot.style == LotStyle.ROAD || lot.style == LotStyle.ROUNDABOUT))
                    continue;
                if (buildable(chunkX, chunkZ)) {
                    platmap.setLot(x, z, new RailLot(platmap, chunkX, chunkZ));
                } else {
                    platmap.emptyLot(x, z);
                    platmap.recycleLot(x, z);
                }
            }
        }
    }
}
