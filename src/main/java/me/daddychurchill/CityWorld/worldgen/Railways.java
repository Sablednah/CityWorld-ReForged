package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Railways between the cities of a vanilla-terrain world, a sibling of {@link Highways}: one line beside each highway
 * that is BUILT ({@link Highways#builtFrom}: a road left out of a triangle has no line either), a pure function of the
 * seed and the {@link CitySites} (and of the highways, which are one too), planned once per link and drawn chunk by
 * chunk ({@link RailwayDrawing}). Vanilla rails, taken through the subway's rail kit ({@code Support/Railway}) so a rail
 * mod that fills those pools upgrades them. On with {@code cities.railways.enabled}, in a world made with 8.0 or later.
 *
 * <p><b>A link.</b> At each end a station: a straight, level run of {@link #STATION_LEN} cells on a compass axis
 * (the axis the two cities lie further apart along), starting {@link #STATION_GAP} blocks past the city's edge, on a
 * row {@link #OFFSET} or twice that to one side of the highway's gate. Between the stations the line is three
 * straights: along the axis, diagonal (45 degrees), along the axis again, joined by 45 degree bends of radius
 * {@link #RADIUS} (the geometry Create and MTR can lay later: straights in 8 directions, bends of 45). Of the routes
 * those choices make (both sides, both offsets, five places for the diagonal), the cheapest few are laid in turn and
 * the first that can make every crossing is the line ({@link Crossings}: over, under, on the level, or refused).
 * Rasterised to a four-connected run of cells, a diagonal is a staircase of corner rails; every {@link #KINK} steps a
 * diagonal takes two steps the same way, which gives it straight cells to climb on (an ascending rail cannot be a
 * corner).
 *
 * <p><b>Profile.</b> The ground smoothed, held to {@link #PLAN_GRADE}, pinned to each city's level over its station
 * and to a road's deck across a level crossing, lifted over water ({@link #WATER_CLEARANCE}) and over every highway it
 * crosses over, then made whole blocks: one block up or down at a time, on a straight cell only, at least
 * {@link #CLIMB_SPACING} blocks of track apart (1 in 40), never on a station or a level crossing.
 */
public final class Railways {

    /** Bends: 45 degrees at this radius; the straight each eats either side of its corner. */
    static final double RADIUS = 32, TANGENT = RADIUS * Math.tan(Math.PI / 8);
    /** Blocks sideways from the highway's gate to the station's track. */
    static final int OFFSET = 48;
    /** Blocks from the city's edge to the station's first cell, and the station's length in cells. */
    static final int STATION_GAP = 8;
    public static final int STATION_LEN = 40;
    /** Straight track past a station before the line may bend (on top of the bend's own tangent). */
    static final int RUN_OUT = 16;
    /** The smallest sideways step the line makes with two bends; less, and station B moves onto A's row. */
    static final int MIN_SHIFT = (int) Math.ceil(2 * TANGENT / Math.sqrt(2)) + 1;
    /** The profile's grade while planning, and the least track between two one-block climbs (1 in 40). */
    static final double PLAN_GRADE = 1.0 / 48;
    /**
     * The grade a level crossing may be reached at from a station or another kept level: nearer the climbs' own 1 in
     * 40, the slack {@link #PLAN_GRADE} leaves dropped (whether the climbs can stand where they must is checked after).
     */
    static final double REACH_GRADE = 1.0 / 41;
    public static final double CLIMB_SPACING = 40;
    /** Every this many diagonal steps two are taken the same way (cells a climb or a booster can stand on). */
    static final int KINK = 10;
    /** Cells either side the ground is averaged over. */
    static final int SMOOTH = 24;
    /** The ground is read exactly every this many cells; interpolated between. */
    static final int EXACT = 8;
    /** The highest bank; higher, or over water, the line stands on a viaduct. */
    public static final int FILL_MAX = 10;
    /** Ground this far over the bed or more makes a bore; and the shortest bore, in cells. */
    public static final int BORE_DEPTH = 10, MIN_BORE = 16;
    /** The bed over the sea or a river. */
    static final int WATER_CLEARANCE = 5;
    /** How far past a road's kerb the line stands on a viaduct (its banks would bury the road), unless it crosses on the level. */
    static final int BESIDE_ROAD = 16;
    /** Cells either side of a level crossing held at the deck's height too (no climb against the kerb). */
    static final int LEVEL_APRON = 3;
    /** Cells either side of a level crossing whose line is not raised onto a viaduct for being beside the road. */
    static final int LEVEL_APPROACH = 24;
    /** How many of the cheapest routes are laid before a line is given up. */
    static final int TRIES = 10;
    /** How far the cut and bank slopes reach past the bed's shoulder. */
    public static final int SIDE = 10;

    public enum Kind { GROUND, VIADUCT, BORE, LEVEL }

    /** How far from a station's track its footpath may reach: a line is asked for in every chunk this near one. */
    public static final int STATION_REACH = 160;
    /**
     * A main line's second track, this many blocks to the side of the first. Four: a diagonal is a staircase with a
     * straight piece every few cells (a powered rail cannot be a corner), three cells in a row, and at three apart the
     * two tracks' straight pieces met end to end.
     */
    public static final int TWIN = 4;
    /** Moves between cells: east, south, west, north (+x, +z, -x, -z). */
    public static final int[] DX = { 1, 0, -1, 0 }, DZ = { 0, 1, 0, -1 };

    /**
     * One line, as cells: {@code x}, {@code z}, the bed's y ({@code bed}: gravel there, the rail one above; on a level
     * crossing the road's deck), the vanilla rail shape, whether it is a powered rail, the kind of track. Cells
     * {@code 0 .. STATION_LEN-1} are station A's, the last {@code STATION_LEN} station B's. {@code bufferA}/{@code bufferB}:
     * the cell past each end where the buffer stands; {@code platformA}/{@code platformB}: the platform's side, as a move.
     */
    public record Link(CitySites.Site a, CitySites.Site b, int[] x, int[] z, int[] bed, RailShape[] shape,
            boolean[] powered, Kind[] kind, boolean[] overRoad, int[] bufferA, int[] bufferB, int platformA,
            int platformB, int twinX, int twinZ, int minX, int minZ, int maxX, int maxZ, Stats stats, Runs runs,
            java.util.concurrent.atomic.AtomicReferenceArray<Object> memo) {

        public int cells() {
            return x.length;
        }

        /**
         * A main line: a second track beside the first, {@code twinX, twinZ} from it cell for cell (the same beds,
         * shapes and powered rails), on the side away from the highway. {@link #TWIN} blocks apart: on a diagonal
         * that leaves the two staircases clear of each other.
         */
        public boolean twin() {
            return twinX != 0 || twinZ != 0;
        }

        public boolean touches(int x0, int z0, int x1, int z1) {
            return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
        }

        public boolean stationCell(int i) {
            return i < STATION_LEN || i >= x.length - STATION_LEN;
        }
    }

    /**
     * The route as the planner set it out, before it was cut into cells: for a track kit that lays straights and
     * curves of its own (integration/TrackKit) and must not guess them back from a staircase of cells. In
     * (along, across): along is x where {@code alongX}, else z, and the line runs toward {@code su} (1 or -1) from
     * cell 0 at {@code (startA, acrossA)} to its last cell at {@code (startB, acrossB)}. Where the two rows differ
     * the line is three straights: along the first row to a bend whose corner (where the two centrelines meet) is the
     * middle of the cell {@code corner1} along, then at 45 degrees to the corner in the cell {@code corner2} along on
     * the second row, then along that row. Each bend is an arc of {@link #RADIUS}, {@link #TANGENT} from its corner
     * either way. Where the rows are the same the line is one straight and the corners mean nothing.
     */
    public record Runs(boolean alongX, int su, int startA, int acrossA, int startB, int acrossB, int corner1,
            int corner2) {

        /** How far the second row is from the first, signed. */
        public int shift() {
            return acrossB - acrossA;
        }
    }

    /**
     * What planning found, for the survey: the crossings by the way each was made, and how many leave the road with
     * less room than the table asks ({@code blocking}: 0 in any line that is built, the check of the check).
     */
    public record Stats(double length, int crossings, int over, int under, int level, int clear, int blocking,
            int cityCells, int endMismatch, double minClimbSpacing, int climbs, int moved, int tried, long planMs,
            double[] ground, String detail, Crossings.Made made) {
    }

    private final CitySites sites;
    private final Highways highways;
    private final CitySites.Heights rough;
    private final int reach, seaLevel, poweredEvery, doubleTrack;
    private final boolean levelCrossings;
    private final String track;
    private final CityWorldSettingsData.Railways settings;
    /** {@code cities.railways.stations}: whether a station is built by kind ({@link StationKinds}) or as the plain platform. */
    private final boolean stationKinds;
    /** {@code cities.railways.crossings}: how a crossing is made, how far apart two lines keep, what a crossing costs a route. */
    private final Crossings.Rules rules;
    private final int apart, detour;
    private final boolean gates;
    /** Each line's stations and the routes it may take between them, from the sites and its highway alone. */
    private final ConcurrentHashMap<Long, Frame> frames = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<java.util.Optional<Link>>> links =
            new ConcurrentHashMap<>();
    /** Why a link was not planned, for the survey. */
    private final ConcurrentHashMap<Long, String> refused = new ConcurrentHashMap<>();
    /** The routes laid and given up before the one a line was built on, and why: for the survey. */
    private final ConcurrentHashMap<Long, String> passedOver = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Integer> grid = new ConcurrentHashMap<>();

    /**
     * @param rough    the highways' cheap estimate of vanilla's ground, for the route choice only
     * @param reach    {@code highways.reach}: how many cells a link may span
     * @param settings {@code cities.railways}
     */
    public Railways(CitySites sites, Highways highways, CitySites.Heights rough, int reach,
            CityWorldSettingsData.Railways settings) {
        this.sites = sites;
        this.highways = highways;
        this.rough = rough != null ? rough : sites.heights();
        this.reach = reach;
        this.seaLevel = sites.seaLevel();
        this.poweredEvery = settings.poweredEvery();
        this.levelCrossings = settings.levelCrossings();
        this.doubleTrack = settings.doubleTrack();
        this.stationKinds = settings.stations();
        var crossing = settings.crossings();
        this.rules = new Crossings.Rules(settings.levelCrossings(), crossing.roadBridges(), crossing.overEachOther(),
                crossing.clearance());
        this.apart = crossing.apart();
        this.detour = crossing.detour();
        this.gates = crossing.gates();
        this.track = settings.track();
        this.settings = settings;
    }

    /** {@code cities.railways} as this world has it (a track kit's own numbers are in it). */
    public CityWorldSettingsData.Railways settings() {
        return settings;
    }

    /** {@code cities.railways.track}: which track the lines are laid in (integration/TrackKits). */
    public String track() {
        return track;
    }

    /** Whether a level crossing has its barriers and signs ({@code cities.railways.crossings.gates}). */
    public boolean gates() {
        return gates;
    }

    /** The rules this world's crossings are made by, for the survey and the drawing. */
    public Crossings.Rules rules() {
        return rules;
    }

    /** The least distance between the tracks of two lines that do not cross ({@code cities.railways.crossings.apart}). */
    public int apart() {
        return apart;
    }

    /** Whether this world's stations are built by kind ({@code cities.railways.stations}). */
    public boolean stationKinds() {
        return stationKinds;
    }

    /** Whether this column is on a highway's deck or kerb, or within {@code margin} of it. */
    boolean onRoad(int x, int z, double margin) {
        int r = (int) Math.ceil(highways.halfWidth() + 1.5 + margin) + 2;
        var near = Highways.nearest(highways.linksTouching(x - r, z - r, x + r, z + r), x + 0.5, z + 0.5, r);
        return near != null && near.distance() <= near.link().halfAt(near.along()) + 1.5 + margin;
    }

    /**
     * The y of a highway's deck where this column is on it or its kerb, at the land's own height: a road a footpath
     * may end at and must not be laid over. {@code Integer.MIN_VALUE} where there is none, where the road is in a
     * tunnel or a tube under the ground, and where it is a bridge more than {@code clear} blocks over {@code ground}
     * (a path goes under that). {@code Integer.MAX_VALUE} for a bridge lower than that: it has a parapet, so a path
     * can neither join it nor cross it.
     */
    int deckMet(int x, int z, int ground, int clear) {
        int r = (int) Math.ceil(highways.halfWidth() + 1.5) + 2;
        var near = Highways.nearestDeck(highways.linksTouching(x - r, z - r, x + r, z + r), x + 0.5, z + 0.5, r);
        if (near == null || near.distance() > near.link().halfAt(near.along()) + 1.5
                || near.kind() == Highways.Kind.TUNNEL || near.kind() == Highways.Kind.TUBE)
            return Integer.MIN_VALUE;
        if (near.kind() == Highways.Kind.BRIDGE)
            return near.deck() - (ground == Integer.MIN_VALUE ? exactGround(x, z) : ground) > clear ? Integer.MIN_VALUE
                    : Integer.MAX_VALUE;
        return near.deck();
    }

    /**
     * Where a column stands on a highway that is on the ground or a bridge here: {deck y, 0 carriageway / 1 kerb /
     * 2 a dual carriageway's median, 1 on a bridge / 0 on the ground}, or null off every road. For the drawing of a
     * crossing.
     */
    int[] roadAt(List<Highways.Link> roads, int x, int z) {
        if (roads.isEmpty())
            return null;
        var near = Highways.nearestDeck(roads, x + 0.5, z + 0.5, highways.halfWidth() + 3.5);
        if (near == null || near.kind() == Highways.Kind.TUNNEL || near.kind() == Highways.Kind.TUBE)
            return null;
        double edge = near.link().halfAt(near.along()) + 0.5;
        if (near.distance() > edge + 1)
            return null;
        boolean median = near.link().dualAt(near.along()) && near.distance() <= Highways.MEDIAN / 2.0;
        return new int[] { surface(near), near.distance() > edge ? 1 : median ? 2 : 0,
                near.kind() == Highways.Kind.BRIDGE ? 1 : 0 };
    }

    /**
     * How far a column is outside the kerb of the nearest highway on the ground or a bridge (0 or less on the road or
     * its kerb); NaN with none within a few blocks. For the corners of a level crossing.
     */
    double outsideKerb(List<Highways.Link> roads, int x, int z) {
        if (roads.isEmpty())
            return Double.NaN;
        var near = Highways.nearestDeck(roads, x + 0.5, z + 0.5, highways.halfWidth() + 8.5);
        if (near == null || near.kind() == Highways.Kind.TUNNEL || near.kind() == Highways.Kind.TUBE)
            return Double.NaN;
        return near.distance() - (near.link().halfAt(near.along()) + 1.5);
    }

    /** The highways that could reach into this square of blocks, for {@link #roadAt}. */
    List<Highways.Link> roadsTouching(int x0, int z0, int x1, int z1) {
        int r = highways.halfWidth() + 4;
        return highways.linksTouching(x0 - r, z0 - r, x1 + r, z1 + r);
    }

    /** The ground's top block here as the city leaves it: exact, and dear (4 to 5 ms a column). */
    int exactGround(int x, int z) {
        return shaped(x, z, sites.heights().top(x, z));
    }

    int seaLevel() {
        return seaLevel;
    }

    /** Whether the land is under water here, by the cheap estimate the routes are chosen by: a river or the sea. */
    public boolean wetAt(int x, int z) {
        return sites.isRiverColumn(x, z) || gridTop(x + 0.5, z + 0.5) < seaLevel - 1;
    }

    public CitySites sitesForSurvey() {
        return sites;
    }

    public Highways highwaysForSurvey() {
        return highways;
    }

    /** Every link whose box reaches into this square of blocks (planned as needed), as {@link Highways#linksTouching}. */
    public List<Link> linksTouching(int x0, int z0, int x1, int z1) {
        // the highways of the same square: judges the cells (and their partners) side by side first
        highways.linksTouching(x0, z0, x1, z1);
        int cell = sites.cell();
        int cx0 = Math.floorDiv(x0, cell) - reach - 1, cx1 = Math.floorDiv(x1, cell) + reach + 1;
        int cz0 = Math.floorDiv(z0, cell) - reach - 1, cz1 = Math.floorDiv(z1, cell) + reach;
        // the cities whose line could reach here (by the two sites' box), and then which of their roads are built
        List<int[]> cities = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++)
                if (sites.cellSite(cx, cz) != null)
                    cities.add(new int[] { cx, cz });
        List<Link> found = new ArrayList<>();
        List<int[][]> built = highways.builtFrom(cities);
        for (int c = 0; c < cities.size(); c++) {
            int cx = cities.get(c)[0], cz = cities.get(c)[1];
            CitySites.Site here = sites.cellSite(cx, cz);
            for (int dir = 0; dir < 2; dir++) {
                int[] p = built.get(c)[dir];
                if (p == null)
                    continue;
                CitySites.Site there = sites.cellSite(p[0], p[1]);
                if (there == null)
                    continue;
                int pad = 2 * OFFSET + STATION_GAP + 64 + SIDE + Math.max(here.radius(), there.radius()) * 2;
                int bx0 = Math.min(here.centreX(), there.centreX()) - pad, bx1 = Math.max(here.centreX(), there.centreX()) + pad;
                int bz0 = Math.min(here.centreZ(), there.centreZ()) - pad, bz1 = Math.max(here.centreZ(), there.centreZ()) + pad;
                if (x1 < bx0 || x0 > bx1 || z1 < bz0 || z0 > bz1)
                    continue;
                Link link = link(cx, cz, dir, here, there);
                if (link != null && link.touches(x0, z0, x1, z1))
                    found.add(link);
            }
        }
        return found;
    }

    /**
     * The lines ALREADY planned that reach into this square of blocks. Never plans one: for the server thread (a chunk
     * coming in), where a line's seconds of planning would be a pause. A chunk made in this session has its lines
     * planned, since drawing it asked for them.
     */
    public List<Link> plannedTouching(int x0, int z0, int x1, int z1) {
        List<Link> found = new ArrayList<>();
        for (var known : links.values()) {
            Link link = known.isDone() ? known.getNow(java.util.Optional.empty()).orElse(null) : null;
            if (link != null && link.touches(x0, z0, x1, z1))
                found.add(link);
        }
        return found;
    }

    /**
     * Whether a line's bed, its shoulders and the slopes beside them come within {@code margin} blocks of this square
     * of blocks ({@link LinearWorks}: a village, a mall).
     */
    public boolean crosses(int x0, int z0, int x1, int z1, int margin) {
        int r = (int) Math.ceil(2.5 + SIDE) + 1 + margin + TWIN;
        for (Link link : linksTouching(x0 - r, z0 - r, x1 + r, z1 + r)) {
            int[] xs = link.x(), zs = link.z();
            for (int i = 0; i < xs.length; i++)
                if (xs[i] >= x0 - r && xs[i] <= x1 + r && zs[i] >= z0 - r && zs[i] <= z1 + r)
                    return true;
            // a station's building and forecourt stand further from the track than the bed's slopes
            if (stationKinds && StationDrawing.mayReach(link, x0, z0, x1, z1, margin))
                return true;
        }
        return false;
    }

    /** Every link out of the cells in this square of cells, planned; and why the others were not: for the survey. */
    public List<Link> linksOfCells(int cx0, int cz0, int cx1, int cz1, List<String> refusals) {
        List<int[]> cities = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++)
                if (sites.cellSite(cx, cz) != null)
                    cities.add(new int[] { cx, cz });
        List<int[][]> built = highways.builtFrom(cities);
        List<Link> found = new ArrayList<>();
        for (int c = 0; c < cities.size(); c++) {
            int cx = cities.get(c)[0], cz = cities.get(c)[1];
            CitySites.Site here = sites.cellSite(cx, cz);
            for (int dir = 0; dir < 2; dir++) {
                int[] p = built.get(c)[dir];
                if (p == null)
                    continue;
                CitySites.Site there = sites.cellSite(p[0], p[1]);
                Link link = there == null ? null : link(cx, cz, dir, here, there);
                if (link != null && refusals != null && passedOver.containsKey(key(cx, cz, dir)))
                    refusals.add(String.format("PASSED OVER (%d,%d)->(%d,%d): %s", here.centreX(), here.centreZ(),
                            there.centreX(), there.centreZ(), passedOver.get(key(cx, cz, dir))));
                if (link != null)
                    found.add(link);
                else if (refusals != null)
                    refusals.add(String.format("(%d,%d)->(%d,%d): %s", here.centreX(), here.centreZ(),
                            there == null ? 0 : there.centreX(), there == null ? 0 : there.centreZ(),
                            refused.getOrDefault(key(cx, cz, dir), "?")));
            }
        }
        return found;
    }

    private static long key(int cx, int cz, int dir) {
        return ((long) cx << 33) ^ ((long) cz << 1) ^ dir;
    }

    private Link link(int cx, int cz, int dir, CitySites.Site here, CitySites.Site there) {
        long key = key(cx, cz, dir);
        var mine = new java.util.concurrent.CompletableFuture<java.util.Optional<Link>>();
        var known = links.putIfAbsent(key, mine);
        if (known != null)
            return Waiting.join(known).orElse(null);
        try {
            Link planned = plan(key, cx, cz, dir, here, there);
            mine.complete(java.util.Optional.ofNullable(planned));
            return planned;
        } catch (RuntimeException e) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CityWorld: railway {},{} dir {} FAILED", cx, cz, dir, e);
            refused.put(key, "FAILED " + e);
            links.remove(key, mine);
            mine.complete(java.util.Optional.empty());
            return null;
        }
    }

    // --- planning -------------------------------------------------------------------------------------------

    /** One way to lay a link: the stations' rows and where the diagonal goes, and what the route search made of it. */
    private record Route(double cost, int acrossA, int acrossB, int startA, int startB, int endA, int m, int moved,
            int a1, int side, int twin, int shape) {
    }

    /**
     * A pair of stations a link may have: each on its own side of the highway's gate ({@code sideA}, {@code sideB}:
     * on opposite sides the line crosses its own highway on the way), {@code offset} blocks from it.
     */
    private record Shape(int acrossA, int acrossB, int startA, int startB, int endA, int m, int moved, int along,
            int free, int sideA, int sideB, int offset, int twin) {
    }

    /**
     * What a link is laid out in, from the sites and its highway alone (no ground is read): its axis, its stations'
     * places, and every route it may take as a line of four points ({@code lines}: x0, z0 .. x3, z3) in a box.
     * Cheap, so one line can ask where another MIGHT go without planning it.
     */
    private record Frame(Highways.Link road, boolean alongX, int su, int side, boolean main, List<Shape> shapes,
            String why, List<double[]> lines, double minX, double minZ, double maxX, double maxZ) {
    }

    /** A line by its key: a city's cell, which of its two roads, and the two cities. */
    private record Line(long key, int cx, int cz, int dir, CitySites.Site a, CitySites.Site b) {
    }

    /** The lines this one keeps off or crosses: planned before it, each cell of each track in buckets of 16 blocks. */
    private record Others(List<Link> links, java.util.Map<Long, List<int[]>> buckets) {
    }

    /** How near one line's works stand to another's rail where they cross: within this they are one crossing's core. */
    private static final double CORE = 8.5;

    /** A main line: one of its cities is this big (most lines, with cities of two to four districts: owner, 2026-12-17). */
    private boolean main(CitySites.Site a, CitySites.Site b) {
        return doubleTrack > 0 && Math.max(a.districts(), b.districts()) >= doubleTrack;
    }

    /** The number of cells along one of the first cells from a station's end to where a bend may begin. */
    private static int firstBend(int free, int f) {
        return (int) Math.ceil(TANGENT + RUN_OUT) + (int) Math.round(free * f / 4.0);
    }

    private Frame frame(long key, int cx, int cz, CitySites.Site a, CitySites.Site b) {
        Frame known = frames.get(key);
        if (known != null)
            return known;
        // the highway between the same two cities: its gates are where the stations stand beside
        Highways.Link road = null;
        for (Highways.Link l : highways.linksOfCells(cx, cz, cx, cz))
            if (l.a().equals(a) && l.b().equals(b))
                road = l;
        double dx = b.centreX() - a.centreX(), dz = b.centreZ() - a.centreZ();
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        int su = alongX ? (dx >= 0 ? 1 : -1) : (dz >= 0 ? 1 : -1);
        double minor = alongX ? dz : dx;
        int side = minor >= 0 ? 1 : -1;
        double gateA = road == null ? (alongX ? a.centreZ() : a.centreX())
                : road.gate(0)[alongX ? 1 : 0];
        double gateB = road == null ? (alongX ? b.centreZ() : b.centreX())
                : road.gate(1)[alongX ? 1 : 0];
        // a main line has a second track, on the side away from the highway (at its first station)
        boolean main = main(a, b);
        List<Shape> shapes = new ArrayList<>();
        List<double[]> lines = new ArrayList<>();
        String why = "no candidate";
        // both sides of the road, and a station on each side of it (the line then crosses its own highway); two offsets
        for (int[] sides : new int[][] { { side, side }, { -side, -side }, { side, -side }, { -side, side } })
            for (int offsetTry : new int[] { OFFSET, 2 * OFFSET }) {
                int twin = main ? sides[0] * TWIN : 0;
                int lo = Math.min(0, twin) - CLEAR_OF_CITY, hi = Math.max(0, twin) + CLEAR_OF_CITY;
                int cA = (int) Math.floor(gateA) + sides[0] * offsetTry;
                int cB = (int) Math.floor(gateB) + sides[1] * offsetTry;
                int sA = stationStart(a, alongX, su, cA, lo, hi);
                int sB = stationStart(b, alongX, -su, cB, lo, hi);
                int eA = sA + su * (STATION_LEN - 1), eB = sB - su * (STATION_LEN - 1);
                int mm = cB - cA, mv = 0;
                if (mm != 0 && Math.abs(mm) < MIN_SHIFT) {
                    // too small a step for two bends: station B moves onto A's row
                    mv = Math.abs(mm);
                    cB = cA;
                    sB = stationStart(b, alongX, -su, cB, lo, hi);
                    eB = sB - su * (STATION_LEN - 1);
                    mm = 0;
                }
                int al = (eB - eA) * su; // the route's run along the axis, cell centre to cell centre
                double needed = mm == 0 ? 2 * RUN_OUT : Math.abs(mm) + 2 * (TANGENT + RUN_OUT);
                if (al < needed) {
                    why = String.format("no room: %d along for %d across (needs %.0f)", al, mm, needed);
                    continue;
                }
                int free = al - Math.abs(mm) - 2 * (int) Math.ceil(TANGENT + RUN_OUT);
                shapes.add(new Shape(cA, cB, sA, sB, eA, mm, mv, al, free, sides[0], sides[1], offsetTry, twin));
                for (int f = 0; f <= 4; f++) {
                    if (mm == 0 && f > 0)
                        break;
                    double c1 = eA + su * (mm == 0 ? 0 : firstBend(free, f)), c2 = c1 + su * Math.abs(mm);
                    double[] in = { sA, cA, c1, cA, c2, cB, sB, cB }; // along, across
                    double[] line = new double[8];
                    for (int k = 0; k < 4; k++) {
                        line[2 * k] = alongX ? in[2 * k] : in[2 * k + 1];
                        line[2 * k + 1] = alongX ? in[2 * k + 1] : in[2 * k];
                    }
                    lines.add(line);
                }
            }
        double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (double[] line : lines)
            for (int k = 0; k < 4; k++) {
                minX = Math.min(minX, line[2 * k]);
                maxX = Math.max(maxX, line[2 * k]);
                minZ = Math.min(minZ, line[2 * k + 1]);
                maxZ = Math.max(maxZ, line[2 * k + 1]);
            }
        Frame made = new Frame(road, alongX, su, side, main, shapes, why, lines, minX, minZ, maxX, maxZ);
        known = frames.putIfAbsent(key, made);
        return known != null ? known : made;
    }

    /** Whether any route of one line comes within {@code reach} blocks of any route of another. */
    private static boolean mayMeet(Frame a, Frame b, double reach) {
        if (a.lines().isEmpty() || b.lines().isEmpty() || a.minX() > b.maxX() + reach || b.minX() > a.maxX() + reach
                || a.minZ() > b.maxZ() + reach || b.minZ() > a.maxZ() + reach)
            return false;
        for (double[] p : a.lines())
            for (double[] q : b.lines())
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++)
                        if (segmentsWithin(p[2 * i], p[2 * i + 1], p[2 * i + 2], p[2 * i + 3], q[2 * j], q[2 * j + 1],
                                q[2 * j + 2], q[2 * j + 3], reach))
                            return true;
        return false;
    }

    private static boolean segmentsWithin(double ax, double az, double bx, double bz, double cx, double cz, double dx,
            double dz, double reach) {
        double d1 = (bx - ax) * (cz - az) - (bz - az) * (cx - ax), d2 = (bx - ax) * (dz - az) - (bz - az) * (dx - ax);
        double d3 = (dx - cx) * (az - cz) - (dz - cz) * (ax - cx), d4 = (dx - cx) * (bz - cz) - (dz - cz) * (bx - cx);
        if (d1 * d2 < 0 && d3 * d4 < 0)
            return true; // they cross
        double[] a = { ax, az }, b = { bx, bz }, c = { cx, cz }, d = { dx, dz };
        return Math.min(Math.min(distanceToSegment(ax, az, c, d), distanceToSegment(bx, bz, c, d)),
                Math.min(distanceToSegment(cx, cz, a, b), distanceToSegment(dx, dz, a, b))) <= reach;
    }

    /** Every line whose two cities' box, padded as {@link #linksTouching} pads it, reaches into this square: not planned. */
    private List<Line> linesNear(int x0, int z0, int x1, int z1) {
        int cell = sites.cell();
        int cx0 = Math.floorDiv(x0, cell) - reach - 1, cx1 = Math.floorDiv(x1, cell) + reach + 1;
        int cz0 = Math.floorDiv(z0, cell) - reach - 1, cz1 = Math.floorDiv(z1, cell) + reach;
        List<int[]> cities = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++)
                if (sites.cellSite(cx, cz) != null)
                    cities.add(new int[] { cx, cz });
        List<Line> found = new ArrayList<>();
        List<int[][]> built = highways.builtFrom(cities);
        for (int c = 0; c < cities.size(); c++) {
            int cx = cities.get(c)[0], cz = cities.get(c)[1];
            CitySites.Site here = sites.cellSite(cx, cz);
            for (int dir = 0; dir < 2; dir++) {
                int[] p = built.get(c)[dir];
                CitySites.Site there = p == null ? null : sites.cellSite(p[0], p[1]);
                if (there == null)
                    continue;
                int pad = boxPad(here, there);
                if (x1 < Math.min(here.centreX(), there.centreX()) - pad || x0 > Math.max(here.centreX(), there.centreX()) + pad
                        || z1 < Math.min(here.centreZ(), there.centreZ()) - pad
                        || z0 > Math.max(here.centreZ(), there.centreZ()) + pad)
                    continue;
                found.add(new Line(key(cx, cz, dir), cx, cz, dir, here, there));
            }
        }
        return found;
    }

    private static int boxPad(CitySites.Site here, CitySites.Site there) {
        return 2 * OFFSET + STATION_GAP + 64 + SIDE + Math.max(here.radius(), there.radius()) * 2;
    }

    /**
     * Which of two lines is planned first, the other keeping off it or crossing it: a main line before a lesser one,
     * then the longer, then by key. A strict order from the sites alone, so no two lines ever wait on each other.
     */
    private boolean before(Line first, Line second) {
        boolean m1 = main(first.a(), first.b()), m2 = main(second.a(), second.b());
        if (m1 != m2)
            return m1;
        long d1 = span(first), d2 = span(second);
        return d1 != d2 ? d1 > d2 : first.key() < second.key();
    }

    private static long span(Line line) {
        long dx = line.b().centreX() - line.a().centreX(), dz = line.b().centreZ() - line.a().centreZ();
        return dx * dx + dz * dz;
    }

    /**
     * The lines a line must know of before it is laid: every one planned before it ({@link #before}) one of whose
     * routes comes near one of its own. Each is planned here if it has not been (and the lines before it, the same
     * way): the order is strict, so this ends. A line that was refused is no line.
     */
    private Others others(Line me, Frame frame) {
        int pad = boxPad(me.a(), me.b());
        List<Link> found = new ArrayList<>();
        for (Line other : linesNear(Math.min(me.a().centreX(), me.b().centreX()) - pad,
                Math.min(me.a().centreZ(), me.b().centreZ()) - pad, Math.max(me.a().centreX(), me.b().centreX()) + pad,
                Math.max(me.a().centreZ(), me.b().centreZ()) + pad)) {
            if (other.key() == me.key() || !before(other, me))
                continue;
            if (!mayMeet(frame, frame(other.key(), other.cx(), other.cz(), other.a(), other.b()), apart + 2 * TWIN + 16))
                continue;
            Link built = link(other.cx(), other.cz(), other.dir(), other.a(), other.b());
            if (built != null)
                found.add(built);
        }
        java.util.Map<Long, List<int[]>> buckets = new java.util.HashMap<>();
        for (int o = 0; o < found.size(); o++) {
            Link link = found.get(o);
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    buckets.computeIfAbsent(bucket(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[] { o, i, x, z });
                }
        }
        return new Others(found, buckets);
    }

    /** A route refused before any ground was read (it runs beside another line): not one of a line's tries. */
    private record Early(String why) {
    }

    /**
     * Where a route meets a line planned before it, and crosses it: cells {@code ci..cj} of the route are within
     * {@link #CORE} of its rails (the crossing proper), {@code from..to} near enough for a bank to reach them; the
     * other line's bed there is {@code lo..hi}, in a bore or not, on the ground (or a viaduct).
     */
    private record Meeting(int ci, int cj, int from, int to, int lo, int hi, boolean bore, boolean onGround, String name) {
    }

    /**
     * The meetings of a route with the lines planned before it: a list of {@link Meeting}, or why the route is
     * refused. Two lines never run beside each other nearer than {@link #apart}: where they come that near they
     * cross, from one side to the other, clear of both lines' stations.
     */
    private Object meetings(Others others, int[] xs, int[] zs, int twinX, int twinZ, int tracks, int tried) {
        List<Meeting> found = new ArrayList<>();
        if (others.links().isEmpty())
            return found;
        int n = xs.length, lastA = STATION_LEN - 1, firstB = n - STATION_LEN;
        {
            int count = others.links().size();
            double[][] nearest = new double[count][];
            int[][] theirs = new int[count][];
            for (int i = 0; i < n; i++)
                for (int tr = 0; tr < tracks; tr++) {
                    int x = xs[i] + tr * twinX, z = zs[i] + tr * twinZ;
                    for (int bx = (x - apart) >> 4; bx <= (x + apart) >> 4; bx++)
                        for (int bz = (z - apart) >> 4; bz <= (z + apart) >> 4; bz++) {
                            List<int[]> there = others.buckets().get(bucket(bx, bz));
                            if (there == null)
                                continue;
                            for (int[] o : there) {
                                double d = Math.hypot(o[2] - x, o[3] - z);
                                if (d >= apart)
                                    continue;
                                if (nearest[o[0]] == null) {
                                    nearest[o[0]] = new double[n];
                                    java.util.Arrays.fill(nearest[o[0]], Double.MAX_VALUE);
                                    theirs[o[0]] = new int[n];
                                }
                                if (d < nearest[o[0]][i]) {
                                    nearest[o[0]][i] = d;
                                    theirs[o[0]][i] = o[1];
                                }
                            }
                        }
                }
            for (int o = 0; o < count; o++) {
                if (nearest[o] == null)
                    continue;
                Link other = others.links().get(o);
                String name = String.format("the line (%d,%d)->(%d,%d)", other.a().centreX(), other.a().centreZ(),
                        other.b().centreX(), other.b().centreZ());
                for (int i = 0; i < n;) {
                    if (nearest[o][i] == Double.MAX_VALUE) {
                        i++;
                        continue;
                    }
                    int j = i; // (a gap of a few cells is the same meeting)
                    for (int k = i + 1; k < n && k - j <= 4; k++)
                        if (nearest[o][k] != Double.MAX_VALUE)
                            j = k;
                    int ci = -1, cj = -1;
                    for (int k = i; k <= j; k++)
                        if (nearest[o][k] <= CORE) {
                            if (ci < 0)
                                ci = k;
                            cj = k;
                        }
                    // a crossing: from one side of it to the other, in no more cells than a line at 45 degrees takes
                    boolean crosses = ci >= 0 && i - 3 > lastA && j + 3 < firstB && j - i + 1 <= 4 * (apart + 2 * TWIN) + 8
                            && sideOf(other, xs[i - 3], zs[i - 3], theirs[o][i]) * sideOf(other, xs[j + 3], zs[j + 3], theirs[o][j]) < 0;
                    if (!crosses)
                        return String.format("route %d: beside %s at (%d,%d) for %d cells", tried, name, xs[(i + j) / 2],
                                zs[(i + j) / 2], j - i + 1);
                    int theirLo = Integer.MAX_VALUE, theirHi = Integer.MIN_VALUE;
                    boolean bore = false, onGround = false, station = false;
                    for (int k = ci; k <= cj; k++) {
                        if (nearest[o][k] > CORE)
                            continue;
                        for (int q = Math.max(0, theirs[o][k] - 6); q <= Math.min(other.cells() - 1, theirs[o][k] + 6); q++) {
                            theirLo = Math.min(theirLo, other.bed()[q]);
                            theirHi = Math.max(theirHi, other.bed()[q]);
                            bore |= other.kind()[q] == Kind.BORE;
                            onGround |= other.kind()[q] != Kind.VIADUCT;
                            station |= other.stationCell(q);
                        }
                    }
                    int mid = (ci + cj) / 2;
                    if (station)
                        return String.format("route %d: across a station of %s at (%d,%d)", tried, name, xs[mid], zs[mid]);
                    int from = ci, to = cj;
                    for (int k = i; k <= j; k++)
                        if (nearest[o][k] <= 2.5 + SIDE + 4) {
                            from = Math.min(from, k);
                            to = Math.max(to, k);
                        }
                    found.add(new Meeting(ci, cj, from, to, theirLo, theirHi, bore, onGround, name));
                    i = j + 1;
                }
            }
        }
        return found;
    }

    /**
     * Where two lines break the rule between lines: a rail of one nearer than {@code apart} to a rail of another away
     * from any crossing of the two, or within 8 blocks of one with less than {@code clearance} between their beds.
     * One entry a pair of lines; empty in a world planned right. For the survey and the self-test.
     */
    public static List<String> tooClose(List<Link> links, int apart, int clearance) {
        java.util.Map<Long, List<int[]>> buckets = new java.util.HashMap<>();
        for (int l = 0; l < links.size(); l++) {
            Link link = links.get(l);
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    buckets.computeIfAbsent(bucket(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[] { l, i, x, z });
                }
        }
        int round = 4 * (apart + 2 * TWIN) + 8; // as far along a line as one meeting of two lines reaches
        java.util.Map<String, int[]> found = new java.util.TreeMap<>();
        for (int l = 0; l < links.size(); l++) {
            Link link = links.get(l);
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    for (int bx = (x - apart) >> 4; bx <= (x + apart) >> 4; bx++)
                        for (int bz = (z - apart) >> 4; bz <= (z + apart) >> 4; bz++) {
                            List<int[]> there = buckets.get(bucket(bx, bz));
                            if (there == null)
                                continue;
                            for (int[] o : there) {
                                double d = Math.hypot(o[2] - x, o[3] - z);
                                if (o[0] <= l || d >= apart)
                                    continue;
                                Link other = links.get(o[0]);
                                boolean crossing = crossesARailwayNear(link, i, round) || crossesARailwayNear(other, o[1], round);
                                boolean low = d <= 8 && Math.abs(link.bed()[i] - other.bed()[o[1]]) < clearance;
                                if (crossing && !low)
                                    continue;
                                int[] f = found.computeIfAbsent(String.format("lines %d and %d", l, o[0]),
                                        k -> new int[] { 0, 0, x, z });
                                f[crossing ? 1 : 0]++;
                            }
                        }
                }
        }
        List<String> said = new ArrayList<>();
        for (var e : found.entrySet())
            said.add(String.format("%s near (%d,%d): %d pairs of rails nearer than %d with no crossing, %d within 8 blocks "
                    + "with less than %d between the beds", e.getKey(), e.getValue()[2], e.getValue()[3], e.getValue()[0],
                    apart, e.getValue()[1], clearance));
        return said;
    }

    private static boolean crossesARailwayNear(Link link, int i, int round) {
        for (Crossings.Crossing c : link.stats().made().list())
            if (!c.road() && i >= c.first() - round && i <= c.last() + round)
                return true;
        return false;
    }

    private static long bucket(int bx, int bz) {
        return ((long) bx << 32) ^ (bz & 0xffffffffL);
    }

    /**
     * Which side of another line's first track a point is on: by the track's heading at its nearest cell (looked for
     * round cell {@code q}), +1 or -1; 0 on it.
     */
    private static int sideOf(Link other, int x, int z, int q) {
        int n = other.cells(), best = q;
        long bestD = Long.MAX_VALUE;
        for (int k = Math.max(0, q - 96); k <= Math.min(n - 1, q + 96); k++) {
            long dx = other.x()[k] - x, dz = other.z()[k] - z, d = dx * dx + dz * dz;
            if (d < bestD) {
                bestD = d;
                best = k;
            }
        }
        int k0 = Math.max(0, best - 6), k1 = Math.min(n - 1, best + 6);
        long hx = other.x()[k1] - other.x()[k0], hz = other.z()[k1] - other.z()[k0];
        return Long.signum(hx * (z - other.z()[best]) - hz * (x - other.x()[best]));
    }

    private Link plan(long key, int cx, int cz, int dir, CitySites.Site a, CitySites.Site b) {
        Frame frame = frame(key, cx, cz, a, b);
        if (frame.shapes().isEmpty()) {
            refused.put(key, frame.why());
            return null;
        }
        // the lines planned before this one that it might meet: their time is theirs
        Others others = others(new Line(key, cx, cz, dir, a, b), frame);
        long started = System.nanoTime();
        boolean alongX = frame.alongX();
        int su = frame.su(), side = frame.side();
        // the highways near the pair: a line keeps off them, and crosses them by the table
        int padBox = 3 * OFFSET + Math.max(a.radius(), b.radius()) + 64;
        var roads = highways.linksTouching(Math.min(a.centreX(), b.centreX()) - padBox, Math.min(a.centreZ(), b.centreZ()) - padBox,
                Math.max(a.centreX(), b.centreX()) + padBox, Math.max(a.centreZ(), b.centreZ()) + padBox);
        int widest = highways.halfWidth();
        // the routes: every pair of stations, five places for the diagonal; cheapest first
        List<Route> routes = new ArrayList<>();
        for (int sh = 0; sh < frame.shapes().size(); sh++) {
            Shape shape = frame.shapes().get(sh);
            int cA = shape.acrossA(), cB = shape.acrossB(), sA = shape.startA(), sB = shape.startB(), mm = shape.m();
            // a station on (or beside) a highway is no station: its stretch must be clear of every road
            double stationClash = 0;
            for (int k = -1; k <= STATION_LEN; k += 3)
                for (int end = 0; end < 2; end++) {
                    int al0 = end == 0 ? sA + su * k : sB - su * k, ac0 = end == 0 ? cA : cB;
                    double px = (alongX ? al0 : ac0) + 0.5, pz = (alongX ? ac0 : al0) + 0.5;
                    var near = Highways.nearest(roads, px, pz, widest + Highways.SIDE + 6);
                    if (near != null && near.distance() <= near.link().halfAt(near.along()) + Highways.SIDE + 6)
                        stationClash += 50000;
                    // nor one standing in the water, where there is dry land for it (a platform over a river and a
                    // path into the sea: owner, 2026-12-17)
                    if (gridTop(px, pz) < seaLevel - 1 || sites.isRiverColumn((int) Math.floor(px), (int) Math.floor(pz)))
                        stationClash += 150;
                }
            for (int f = 0; f <= 4; f++) {
                if (mm == 0 && f > 0)
                    break;
                int a1 = firstBend(shape.free(), f);
                double cost = routeCost(a, b, alongX, su, mm >= 0 ? 1 : -1, shape.endA(), cA, a1, Math.abs(mm), shape.along(), roads)
                        + (shape.offset() - OFFSET) * 2 + (shape.sideA() != side ? 200 : 0) + stationClash;
                routes.add(new Route(cost, cA, cB, sA, sB, shape.endA(), mm, shape.moved(), a1, shape.sideA(), shape.twin(), sh));
            }
        }
        routes.sort(Comparator.comparingDouble(Route::cost)); // stable: a draw keeps the order above
        StringBuilder reasons = new StringBuilder();
        // the exact ground is the dear part (4 to 5 ms a column): what one route read, the next does not read again
        java.util.Map<Long, Integer> exact = new java.util.HashMap<>();
        // a pair of stations two of whose routes have failed is left: what stops them is most often at a station
        int[] failed = new int[frame.shapes().size()];
        // (and where there are few pairs of stations, the routes left over in a second round)
        boolean[] laid = new boolean[routes.size()];
        for (int round = 0, tried = 0; round < 2; round++)
            for (int t = 0; t < routes.size() && tried < TRIES; t++) {
                Route route = routes.get(t);
                if (laid[t] || round == 0 && failed[route.shape()] >= 2)
                    continue;
                laid[t] = true;
                Object made = lay(a, b, alongX, su, route, tried + 1, started, exact, others);
                if (made instanceof Early early) {
                    // (beside another line: known before any ground was read, so not one of the tries)
                    if (early.why().length() + reasons.length() < 1600)
                        reasons.append(early.why()).append("; ");
                    continue;
                }
                tried++;
                if (made instanceof Link link) {
                    if (reasons.length() > 0)
                        passedOver.put(key, reasons.toString());
                    return link;
                }
                failed[route.shape()]++;
                reasons.append(made).append("; ");
            }
        refused.put(key, "every route refused: " + reasons);
        return null;
    }

    /** Lays one route: the line, or why it cannot be laid (a crossing the table cannot make). */
    private Object lay(CitySites.Site a, CitySites.Site b, boolean alongX, int su, Route route, int tried, long started,
            java.util.Map<Long, Integer> exact, Others others) {
        int acrossA = route.acrossA(), acrossB = route.acrossB(), startA = route.startA(), startB = route.startB();
        int endA = route.endA(), m = route.m(), moved = route.moved(), bestA1 = route.a1(), side = route.side();
        int sm = m >= 0 ? 1 : -1;
        // the centreline, dense, in (along, across) at cell centres
        List<double[]> dense = new ArrayList<>();
        double[] p0 = { startA + 0.5, acrossA + 0.5 };
        double[] pEnd = { startB + 0.5, acrossB + 0.5 };
        if (m == 0) {
            straight(dense, p0, pEnd);
        } else {
            double[] c1 = { endA + 0.5 + su * bestA1, acrossA + 0.5 };
            double[] c2 = { c1[0] + su * Math.abs(m), c1[1] + m };
            double[] d0 = { su, 0 }, dd = { su / Math.sqrt(2), sm / Math.sqrt(2) };
            straight(dense, p0, minus(c1, d0, TANGENT));
            arc(dense, c1, d0, dd);
            straight(dense, plus(c1, dd, TANGENT), minus(c2, dd, TANGENT));
            arc(dense, c2, dd, d0);
            straight(dense, plus(c2, d0, TANGENT), pEnd);
        }
        dense.add(pEnd);
        // to world x, z
        List<double[]> world = new ArrayList<>(dense.size());
        for (double[] p : dense)
            world.add(alongX ? new double[] { p[0], p[1] } : new double[] { p[1], p[0] });
        int[][] cells = kinked(rasterise(world));
        int n = cells.length;
        int[] xs = new int[n], zs = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = cells[i][0];
            zs[i] = cells[i][1];
        }
        int[] move = new int[Math.max(0, n - 1)];
        for (int i = 0; i < n - 1; i++)
            move[i] = moveOf(xs[i + 1] - xs[i], zs[i + 1] - zs[i]);
        // nothing of a line stands on a city's ground: not its stations, not its track, not the slopes beside them
        int twinX = alongX ? 0 : route.twin(), twinZ = alongX ? route.twin() : 0;
        for (int i = 0; i < n; i += 4) {
            // the line's heading here, over a few cells (a diagonal is a staircase), and the points to each side of it
            int i0 = Math.max(0, i - 4), i1 = Math.min(n - 1, i + 4);
            double hx = xs[i1] - xs[i0], hz = zs[i1] - zs[i0], hl = Math.max(1e-9, Math.hypot(hx, hz));
            int px = (int) Math.round(-hz / hl * CLEAR_OF_CITY), pz = (int) Math.round(hx / hl * CLEAR_OF_CITY);
            boolean city = false;
            for (int t = 0; t < 2 && !city; t++) {
                int cx = xs[i] + t * twinX, cz = zs[i] + t * twinZ;
                city = sites.isCityChunk(cx >> 4, cz >> 4) || sites.isCityChunk((cx + px) >> 4, (cz + pz) >> 4)
                        || sites.isCityChunk((cx - px) >> 4, (cz - pz) >> 4);
            }
            if (city)
                return String.format("route %d: on a city's ground at (%d,%d)", tried, xs[i], zs[i]);
        }
        // the lines planned before this one: where it meets each (before the ground is read: this costs nothing)
        Object meet = meetings(others, xs, zs, twinX, twinZ, route.twin() != 0 ? 2 : 1, tried);
        if (meet instanceof String why)
            return new Early(why);
        @SuppressWarnings("unchecked")
        List<Meeting> meetings = (List<Meeting>) meet;
        // the path's length at each cell: a step the same way as the last is a block, a staircase step half a diagonal
        double[] s = new double[n];
        for (int i = 1; i < n; i++)
            s[i] = s[i - 1] + (i >= 2 && move[i - 1] != move[i - 2] ? Math.sqrt(0.5) : 1.0);
        boolean[] straightCell = new boolean[n];
        for (int i = 0; i < n; i++)
            straightCell[i] = i == 0 || i == n - 1 || move[i - 1] == move[i];

        // the ground under each cell: exact every EXACT cells, between them interpolated; rivers by their biome
        double[] ground = new double[n];
        boolean[] wet = new boolean[n];
        int last = -1;
        for (int i = 0; i < n; i++) {
            if (i % EXACT != 0 && i != n - 1)
                continue;
            final int ex = xs[i], ez = zs[i];
            int top = exact.computeIfAbsent(((long) ex << 32) ^ (ez & 0xffffffffL),
                    k -> shaped(ex, ez, sites.heights().top(ex, ez)));
            ground[i] = top;
            wet[i] = top < seaLevel - 1;
            if (last >= 0)
                for (int j = last + 1; j < i; j++) {
                    double f = (j - last) / (double) (i - last);
                    ground[j] = ground[last] + (ground[i] - ground[last]) * f;
                    wet[j] = wet[last] && wet[i];
                }
            last = i;
        }
        for (int i = 0; i < n; i++)
            if (!wet[i] && sites.isRiverColumn(xs[i], zs[i]))
                wet[i] = true;
        double[] want = new double[n];
        for (int i = 0; i < n; i++)
            want[i] = wet[i] ? seaLevel + WATER_CLEARANCE : ground[i];
        // smoothed, then pinned to each station and held to the grade from them
        double[] t = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            int count = 0;
            for (int j = Math.max(0, i - SMOOTH); j <= Math.min(n - 1, i + SMOOTH); j++) {
                sum += want[j];
                count++;
            }
            t[i] = sum / count;
        }
        int lastA = STATION_LEN - 1, firstB = n - STATION_LEN;
        double[] upper = new double[n], lower = new double[n], upperR = new double[n], lowerR = new double[n];
        for (int i = 0; i < n; i++) {
            double fromA = Math.max(0, s[i] - s[lastA]), fromB = Math.max(0, s[firstB] - s[i]);
            upper[i] = Math.min(a.level() + fromA * PLAN_GRADE, b.level() + fromB * PLAN_GRADE);
            lower[i] = Math.max(a.level() - fromA * PLAN_GRADE, b.level() - fromB * PLAN_GRADE);
            upperR[i] = Math.min(a.level() + fromA * REACH_GRADE, b.level() + fromB * REACH_GRADE);
            lowerR[i] = Math.max(a.level() - fromA * REACH_GRADE, b.level() - fromB * REACH_GRADE);
            t[i] = Math.max(lower[i], Math.min(upper[i], t[i]));
        }
        gradeClamp(t, s);

        // the highways it meets, cell by cell: on a road's deck (a crossing), or beside it (a viaduct, its banks would
        // bury the road); each road by its own width there
        int widest = highways.halfWidth();
        var roads = highways.linksTouching(minOf(xs) - 48, minOf(zs) - 48, maxOf(xs) + 48, maxOf(zs) + 48);
        Highways.Near[] near = new Highways.Near[n];
        boolean[] onDeck = new boolean[n], overRoad = new boolean[n];
        for (int i = 0; i < n; i++) {
            var nr = Highways.nearest(roads, xs[i] + 0.5, zs[i] + 0.5, widest + 1.5 + BESIDE_ROAD);
            if (nr == null)
                continue;
            double edge = nr.link().halfAt(nr.along()) + 1.5;
            if (nr.distance() > edge + BESIDE_ROAD)
                continue;
            near[i] = nr;
            overRoad[i] = true;
            onDeck[i] = nr.distance() <= edge;
        }
        // each crossing, by the table: of the ways it allows, the one that moves the line least first
        int[] pin = new int[n];
        java.util.Arrays.fill(pin, Integer.MIN_VALUE);
        for (int i = 0; i <= lastA; i++)
            pin[i] = a.level();
        for (int i = firstB; i < n; i++)
            pin[i] = b.level();
        double[] lift = new double[n];
        for (int i = 0; i < n; i++)
            lift[i] = wet[i] ? seaLevel + WATER_CLEARANCE : Double.NEGATIVE_INFINITY;
        // what the crossings made so far leave the line: the lowest and the highest it may be, at the plan's grade
        // (lo, hi) and at the steeper one a kept level is reached at (loR, hiR: the ones that count once a crossing
        // is made on the level)
        double[] lo = lower.clone(), hi = upper.clone(), loR = lowerR.clone(), hiR = upperR.clone();
        boolean steep = false;
        boolean[] covered = new boolean[n], pier = new boolean[n], noPier = new boolean[n], overRail = new boolean[n],
                dips = new boolean[n];
        List<Crossings.Crossing> crossings = new ArrayList<>();
        // a second track meets a road crossed on the slant a few cells along from the first: its level run is longer
        int more = route.twin() != 0 ? TWIN + 1 : 0;
        int apron = LEVEL_APRON + more;
        for (int i = 0; i < n;) {
            if (!onDeck[i]) {
                i++;
                continue;
            }
            Highways.Link which = near[i].link();
            int j = i;
            // (a line on the slant weaves on and off a deck's edge a cell at a time: one crossing, not three)
            for (int k = i + 1; k < n && k - j <= 6; k++)
                if (onDeck[k] && near[k].link() == which)
                    j = k;
                else if (near[k] == null || near[k].link() != which)
                    break;
            // the road as it is where the line is nearest its centreline
            int mid = i;
            int deckHi = Integer.MIN_VALUE, deckLo = Integer.MAX_VALUE;
            // the deck's block where the rail would lie on it (the generator's deckY): one height all the way across (a
            // half-block step on it, a slab, is taken up under the rail: RailwayDrawing)
            int surface = surface(near[i]);
            boolean flat = true;
            for (int k = i; k <= j; k++) {
                if (near[k].distance() < near[mid].distance())
                    mid = k;
                deckHi = Math.max(deckHi, near[k].deck());
                deckLo = Math.min(deckLo, near[k].deck());
                flat &= surface(near[k]) == surface;
            }
            // the deck's own block at its lowest (what a line under it must clear), under a second track too
            int deckBlock = Integer.MAX_VALUE;
            for (int k = i; k <= j; k++)
                deckBlock = Math.min(deckBlock, surface(near[k]));
            if (route.twin() != 0)
                for (int k = Math.max(0, i - more - 1); k <= Math.min(n - 1, j + more + 1); k++) {
                    var nr = Highways.nearest(List.of(which), xs[k] + twinX + 0.5, zs[k] + twinZ + 0.5, widest + 3);
                    if (nr == null || nr.distance() > nr.link().halfAt(nr.along()) + 1.5)
                        continue;
                    deckHi = Math.max(deckHi, nr.deck());
                    deckLo = Math.min(deckLo, nr.deck());
                    deckBlock = Math.min(deckBlock, surface(nr));
                    flat &= surface(nr) == surface;
                }
            Crossings.Meets meets = Crossings.of(near[mid]);
            // a crossing, not a run along the road: on the deck no longer than a line at 45 degrees to it would be
            double edge = near[mid].link().halfAt(near[mid].along()) + 1.5;
            boolean across = j - i + 1 <= (int) Math.ceil(4 * edge) + 2;
            // over it or under it the line may cross on the skew, down to some 15 degrees: three times as long
            boolean skew = j - i + 1 <= 3 * ((int) Math.ceil(4 * edge) + 2);
            int needOver = deckHi + rules.over(meets), needUnder = deckBlock - rules.clearance();
            Crossings.Way chosen = null;
            StringBuilder no = new StringBuilder();
            for (Crossings.Way way : Crossings.order(meets, rules, t[mid], deckLo, deckHi, surface)) {
                boolean can = true;
                double[] floor = steep ? loR : lo, roof = steep ? hiR : hi;
                switch (way) {
                    case CLEAR -> {
                    }
                    case UNDER -> {
                        // under a road's bridge; or under a road on the ground, which is then carried over the line's
                        // cutting: on dry land, clear of the stations
                        boolean roadOnGround = meets != Crossings.Meets.ROAD_BRIDGE;
                        int from = Math.max(0, i - more - 1), to = Math.min(n - 1, j + more + 1);
                        double least = Double.NEGATIVE_INFINITY;
                        boolean water = false;
                        for (int k = from; k <= to; k++) {
                            least = Math.max(least, Math.max(floor[k], wet[k] ? seaLevel + WATER_CLEARANCE : Double.NEGATIVE_INFINITY));
                            water |= wet[k];
                        }
                        boolean dry = !roadOnGround || !water && dryUnder(wet, ground, s, from, to, needUnder);
                        can = skew && needUnder >= least - 1e-9 && dry && (!roadOnGround || from > lastA + 1 && to < firstB - 1);
                        if (!can)
                            no.append(!skew ? " under: runs along it" : roadOnGround && water ? " under: in the water"
                                    : !dry ? String.format(" under: needs y%d, too far under the water's level", needUnder)
                                            : String.format(" under: needs y%d, gets down to y%.0f", needUnder, Math.ceil(least)));
                    }
                    case OVER -> {
                        double reach = Double.POSITIVE_INFINITY;
                        for (int k = i; k <= j; k++)
                            reach = Math.min(reach, roof[k]);
                        can = skew && needOver <= reach + 1e-9;
                        if (!can)
                            no.append(skew ? String.format(" over: needs y%d, reaches y%.0f", needOver, Math.floor(reach))
                                    : " over: runs along it");
                    }
                    case LEVEL -> {
                        // a deck the same height all the way across, reachable at the grade from the stations and
                        // from the crossings already made, clear of the stations
                        int from = i - apron, to = j + apron;
                        can = across && flat && from > lastA && to < firstB;
                        for (int k = Math.max(0, from); k <= Math.min(n - 1, to) && can; k++)
                            can = loR[k] <= surface + 1e-9 && surface <= hiR[k] + 1e-9 && pin[k] == Integer.MIN_VALUE;
                        if (!can)
                            no.append(!across ? " level: runs along it" : !flat ? " level: the deck is not one height"
                                    : from <= lastA || to >= firstB ? " level: at a station"
                                    : String.format(" level: y%d out of reach (y%.1f..%.1f)", surface,
                                            loR[Math.max(0, from)], hiR[Math.max(0, from)]));
                    }
                }
                if (can) {
                    chosen = way;
                    break;
                }
            }
            if (chosen == null)
                return String.format("route %d: %s at (%d,%d), deck y%d, %d cells:%s", tried, meets, xs[mid], zs[mid],
                        deckHi, j - i + 1, no);
            crossings.add(new Crossings.Crossing(i, j, mid, meets, chosen, chosen == Crossings.Way.LEVEL ? surface
                    : chosen == Crossings.Way.UNDER ? deckBlock : deckHi));
            switch (chosen) {
                case OVER -> {
                    keep(lo, loR, s, i, j, needOver, true, PLAN_GRADE);
                    // a pier outside each kerb, and one in a dual carriageway's median
                    if (meets != Crossings.Meets.ROAD_TUNNEL) {
                        for (int k = 2; k <= 2 + more; k++) {
                            if (i - k > lastA)
                                pier[i - k] = true;
                            if (j + k < firstB)
                                pier[j + k] = true;
                        }
                        if (near[mid].link().dualAt(near[mid].along()) && near[mid].distance() < 1.0)
                            pier[mid] = true;
                    }
                }
                case UNDER -> {
                    keep(hi, hiR, s, i, j, needUnder, false, PLAN_GRADE);
                    if (meets != Crossings.Meets.ROAD_BRIDGE) {
                        // a covered way under the deck; the approaches in a cutting (or a bore), not on a viaduct
                        // for being beside the road: they are under it, and their slopes keep off it
                        for (int k = Math.max(0, i - more - 1); k <= Math.min(n - 1, j + more + 1); k++)
                            covered[k] = true;
                        for (int k = Math.max(0, i - 4 * LEVEL_APPROACH); k <= Math.min(n - 1, j + 4 * LEVEL_APPROACH); k++)
                            if (near[k] != null && near[k].link() == which)
                                dips[k] = true;
                    }
                }
                case LEVEL -> {
                    steep = true;
                    for (int k = i - apron; k <= j + apron; k++)
                        pin[k] = surface;
                    keep(lo, loR, s, i - apron, j + apron, surface, true, REACH_GRADE);
                    keep(hi, hiR, s, i - apron, j + apron, surface, false, REACH_GRADE);
                    // the approaches are on the ground, not raised for being beside the road
                    for (int k = Math.max(0, i - LEVEL_APPROACH); k <= Math.min(n - 1, j + LEVEL_APPROACH); k++)
                        if (near[k] != null && near[k].link() == which)
                            overRoad[k] = false;
                }
                case CLEAR -> {
                }
            }
            i = j + 1;
        }
        // the lines planned before this one: crossed over or under, never on the level; and never run beside, nearer
        // than the two keep apart
        {
            {
                for (Meeting met : meetings) {
                    int ci = met.ci(), cj = met.cj(), theirLo = met.lo(), theirHi = met.hi(), mid = (ci + cj) / 2;
                    boolean bore = met.bore(), onGround = met.onGround();
                    String name = met.name();
                    Crossings.Meets meets = bore ? Crossings.Meets.RAILWAY_BORE : Crossings.Meets.RAILWAY;
                    int needOver = theirHi + rules.over(meets), needUnder = theirLo - rules.clearance();
                    Crossings.Way chosen = null;
                    StringBuilder no = new StringBuilder();
                    for (Crossings.Way way : Crossings.order(meets, rules, t[mid], theirLo, theirHi, theirHi)) {
                        double[] floor = steep ? loR : lo, roof = steep ? hiR : hi;
                        boolean can;
                        if (way == Crossings.Way.OVER) {
                            double reach = Double.POSITIVE_INFINITY;
                            for (int k = ci; k <= cj; k++)
                                reach = Math.min(reach, roof[k]);
                            can = needOver <= reach + 1e-9;
                            if (!can)
                                no.append(String.format(" over: needs y%d, reaches y%.0f", needOver, Math.floor(reach)));
                        } else {
                            double least = Double.NEGATIVE_INFINITY;
                            boolean water = false;
                            for (int k = Math.max(0, ci - 1); k <= Math.min(n - 1, cj + 1); k++) {
                                least = Math.max(least, floor[k]);
                                water |= wet[k];
                            }
                            boolean dry = !water && dryUnder(wet, ground, s, ci, cj, needUnder);
                            can = needUnder >= least - 1e-9 && dry;
                            if (!can)
                                no.append(water ? " under: in the water"
                                        : !dry ? String.format(" under: needs y%d, too far under the water's level", needUnder)
                                                : String.format(" under: needs y%d, gets down to y%.0f", needUnder, Math.ceil(least)));
                        }
                        if (can) {
                            chosen = way;
                            break;
                        }
                    }
                    if (chosen == null)
                        return String.format("route %d: %s at (%d,%d), bed y%d..%d:%s", tried, name, xs[mid], zs[mid],
                                theirLo, theirHi, no.length() == 0 ? " lines do not cross here" : no.toString());
                    crossings.add(new Crossings.Crossing(ci, cj, mid, meets, chosen,
                            chosen == Crossings.Way.OVER ? theirHi : theirLo));
                    if (chosen == Crossings.Way.OVER) {
                        keep(lo, loR, s, ci, cj, needOver, true, PLAN_GRADE);
                        // on a viaduct as far as its banks would reach the other line's, a pier each side of it
                        for (int k = met.from(); k <= met.to() && !bore; k++)
                            overRail[k] = true;
                        for (int k = ci; k <= cj; k++)
                            noPier[k] = true;
                        if (!bore) {
                            pier[ci - 1] = true;
                            pier[cj + 1] = true;
                        }
                    } else {
                        keep(hi, hiR, s, ci, cj, needUnder, false, PLAN_GRADE);
                        // under a line on the ground, a covered way; under a viaduct, as the ground has it
                        if (onGround)
                            for (int k = Math.max(0, ci - 1); k <= Math.min(n - 1, cj + 1); k++)
                                covered[k] = true;
                    }
                }
            }
        }
        // the levels the line must keep (stations, level crossings) bound it both ways at the grade; with a level
        // crossing, at the steeper grade it was found reachable at
        double grade = steep ? REACH_GRADE : PLAN_GRADE;
        upper = steep ? hiR : hi;
        lower = steep ? loR : lo;
        double[] pu = new double[n], pl = new double[n];
        for (int i = 0; i < n; i++) {
            pu[i] = pin[i] != Integer.MIN_VALUE ? pin[i] : Double.POSITIVE_INFINITY;
            pl[i] = pin[i] != Integer.MIN_VALUE ? pin[i] : Double.NEGATIVE_INFINITY;
        }
        for (int i = 1; i < n; i++) {
            double g = (s[i] - s[i - 1]) * grade;
            pu[i] = Math.min(pu[i], pu[i - 1] + g);
            pl[i] = Math.max(pl[i], pl[i - 1] - g);
        }
        for (int i = n - 2; i >= 0; i--) {
            double g = (s[i + 1] - s[i]) * grade;
            pu[i] = Math.min(pu[i], pu[i + 1] + g);
            pl[i] = Math.max(pl[i], pl[i + 1] - g);
        }
        for (int i = 0; i < n; i++) {
            upper[i] = Math.min(upper[i], pu[i]);
            lower[i] = Math.max(lower[i], pl[i]);
            if (lower[i] > upper[i] + 1e-9)
                return String.format("route %d: the levels it must keep cannot be joined at the grade near (%d,%d)", tried,
                        xs[i], zs[i]);
        }
        // lifted over water, as far as the grade and the crossings let it
        for (int i = 1; i < n; i++)
            lift[i] = Math.max(lift[i], lift[i - 1] - (s[i] - s[i - 1]) * PLAN_GRADE);
        for (int i = n - 2; i >= 0; i--)
            lift[i] = Math.max(lift[i], lift[i + 1] - (s[i + 1] - s[i]) * PLAN_GRADE);
        for (int i = 0; i < n; i++) {
            t[i] = Math.max(t[i], Math.min(lift[i], upper[i]));
            t[i] = Math.max(lower[i], Math.min(upper[i], t[i]));
            if (pin[i] != Integer.MIN_VALUE)
                t[i] = pin[i];
        }
        // whole blocks, climbing only on straight cells and CLIMB_SPACING apart, never on a kept level
        int[] bed = quantiseAll(t, s, straightCell, pin, n);
        int endMismatch = Math.abs(bed[n - 1] - b.level()) + Math.abs(bed[0] - a.level());
        if (endMismatch != 0)
            return String.format("route %d: the profile does not meet the stations' levels (off by %d)", tried, endMismatch);
        // each crossing as made: the room the table asks for, or the route is refused
        int blocking = 0, over = 0, under = 0, level = 0, clear = 0;
        StringBuilder detail = new StringBuilder();
        for (Crossings.Crossing c : crossings) {
            int worst = Integer.MAX_VALUE;
            boolean ok = true;
            for (int k = c.first(); k <= c.last(); k++) {
                // a road's deck where the line is on it; another line's bed, its highest or lowest in the crossing
                int d = !c.road() ? c.level() : c.way() == Crossings.Way.UNDER ? Math.min(c.level(), surface(near[k]))
                        : near[k].deck();
                switch (c.way()) {
                    case OVER -> {
                        worst = Math.min(worst, bed[k] - d);
                        ok &= bed[k] - d >= rules.over(c.meets());
                    }
                    case UNDER -> {
                        worst = Math.min(worst, d - bed[k]);
                        ok &= d - bed[k] >= rules.clearance();
                    }
                    case LEVEL -> {
                        worst = 0;
                        ok &= bed[k] == surface(near[k]);
                    }
                    case CLEAR -> worst = 0;
                }
            }
            if (!ok)
                return String.format("route %d: %s at (%d,%d) %s not made (%d)", tried, c.meets(), xs[c.first()],
                        zs[c.first()], c.way(), worst);
            switch (c.way()) {
                case OVER -> over++;
                case UNDER -> under++;
                case LEVEL -> level++;
                case CLEAR -> clear++;
            }
            detail.append(String.format("%s %s at (%d,%d) cells %d-%d bed %d deck %d; ", c.way(), c.meets(), xs[c.first()],
                    zs[c.first()], c.first(), c.last(), bed[c.mid()], c.level()));
        }

        // the kind of each cell
        Kind[] kind = new Kind[n];
        boolean[] high = new boolean[n], underground = new boolean[n];
        for (int i = 0; i < n; i++) {
            high[i] = wet[i] || bed[i] - ground[i] > FILL_MAX || overRail[i]
                    || overRoad[i] && !(dips[i] && bed[i] <= surface(near[i]) - 4);
            underground[i] = !wet[i] && ground[i] - bed[i] > BORE_DEPTH;
        }
        for (int i = 0; i < n; i++) {
            boolean v = false;
            for (int j = Math.max(0, i - 3); j <= Math.min(n - 1, i + 3) && !v; j++)
                v = high[j];
            kind[i] = v ? Kind.VIADUCT : underground[i] ? Kind.BORE : Kind.GROUND;
        }
        for (int i = 0; i < n;) {
            if (kind[i] != Kind.BORE) {
                i++;
                continue;
            }
            int j = i;
            while (j < n && kind[j] == Kind.BORE)
                j++;
            if (j - i < MIN_BORE)
                for (int k = i; k < j; k++)
                    kind[k] = Kind.GROUND;
            i = j;
        }
        // a covered way, whatever the ground: under a road's deck, under another line's bed
        for (int i = 0; i < n; i++)
            if (covered[i])
                kind[i] = Kind.BORE;
        boolean[] levelCell = new boolean[n];
        for (Crossings.Crossing c : crossings)
            if (c.way() == Crossings.Way.LEVEL) {
                for (int k = c.first() - more; k <= c.last() + more; k++)
                    kind[k] = Kind.LEVEL;
                for (int k = c.first() - apron; k <= c.last() + apron; k++)
                    levelCell[k] = true;
            }

        // the rail of each cell, and the powered ones
        RailShape[] shape = new RailShape[n];
        boolean[] powered = new boolean[n];
        int climbs = 0;
        double minSpacing = Double.MAX_VALUE, lastClimb = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            int in = i == 0 ? move[0] : move[i - 1], out = i == n - 1 ? move[n - 2] : move[i];
            if (in == out) {
                boolean ew = in == 0 || in == 2;
                shape[i] = ew ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
                if (i < n - 1 && bed[i + 1] > bed[i])
                    shape[i] = ascending(out); // up toward the next cell
                else if (i > 0 && bed[i - 1] > bed[i])
                    shape[i] = ascending((in + 2) % 4); // up toward the cell before
            } else
                shape[i] = corner((in + 2) % 4, out);
            if (i < n - 1 && bed[i + 1] != bed[i]) {
                climbs++;
                minSpacing = Math.min(minSpacing, s[i] - lastClimb);
                lastClimb = s[i];
            }
        }
        // a powered rail on every climb, and on a straight cell every poweredEvery rails (a powered rail cannot
        // be a corner). None against a buffer: one there sends an arriving cart straight back out (a rider starts a cart
        // standing at the buffer by walking it forward, as in vanilla, and the first powered rail takes it from there).
        // None on a level crossing: its redstone block would be in the road
        // Counted in rails, not blocks: on a diagonal a powered rail can only stand on the straight cells its kinks make,
        // so one is laid on the last such cell before the gap would pass poweredEvery rails (it ran to 36 rails by length)
        boolean[] canPower = new boolean[n];
        for (int i = 1; i < n - 1; i++)
            canPower[i] = !levelCell[i] && (shape[i] == RailShape.EAST_WEST || shape[i] == RailShape.NORTH_SOUTH
                    || shape[i].isAscending());
        int[] nextCan = new int[n + 1];
        nextCan[n] = Integer.MAX_VALUE;
        for (int i = n - 1; i >= 0; i--)
            nextCan[i] = canPower[i] ? i : nextCan[i + 1];
        int lastPowered = -poweredEvery / 2;
        for (int i = 1; i < n - 1; i++) {
            if (!canPower[i])
                continue;
            int next = nextCan[i + 1];
            if (shape[i].isAscending() || i - lastPowered >= poweredEvery
                    || next != Integer.MAX_VALUE && next - lastPowered > poweredEvery) {
                powered[i] = true;
                lastPowered = i;
            }
        }
        int cityCells = 0;
        for (int i = STATION_LEN; i < n - STATION_LEN; i++)
            if (sites.isCityChunk(xs[i] >> 4, zs[i] >> 4))
                cityCells++;
        // the buffers, one cell past each end; each station's platform on the side its city is (the highway's side
        // where the city is dead ahead): it was away from the highway, which beside a city is away from the city
        // too (owner, 2026-12-17: "station needs to work out which side is nearest city")
        int moveA = move[0], moveB = move[n - 2];
        int[] bufferA = { xs[0] - DX[moveA], zs[0] - DZ[moveA] };
        int[] bufferB = { xs[n - 1] + DX[moveB], zs[n - 1] + DZ[moveB] };
        int towardA = (int) Math.signum((alongX ? a.centreZ() : a.centreX()) - acrossA);
        int towardB = (int) Math.signum((alongX ? b.centreZ() : b.centreX()) - acrossB);
        if (towardA == 0)
            towardA = -side;
        if (towardB == 0)
            towardB = -side;
        int platformA = alongX ? (towardA > 0 ? 1 : 3) : (towardA > 0 ? 0 : 2);
        int platformB = alongX ? (towardB > 0 ? 1 : 3) : (towardB > 0 ? 0 : 2);
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            // round a station, as far as its footpath may go to reach a street (RailwayDrawing.pathOf)
            int pad = i < STATION_LEN || i >= n - STATION_LEN ? STATION_REACH : SIDE + 6 + TWIN;
            minX = Math.min(minX, xs[i] - pad);
            maxX = Math.max(maxX, xs[i] + pad);
            minZ = Math.min(minZ, zs[i] - pad);
            maxZ = Math.max(maxZ, zs[i] + pad);
        }
        Stats stats = new Stats(s[n - 1], crossings.size(), over, under, level, clear, blocking, cityCells, endMismatch,
                minSpacing == Double.MAX_VALUE ? -1 : minSpacing, climbs, moved, tried,
                (System.nanoTime() - started) / 1_000_000, ground, detail.toString(),
                new Crossings.Made(List.copyOf(crossings), covered, pier, noPier));
        return new Link(a, b, xs, zs, bed, shape, powered, kind, overRoad, bufferA, bufferB, platformA, platformB,
                twinX, twinZ, minX, minZ, maxX, maxZ, stats,
                new Runs(alongX, su, startA, acrossA, startB, acrossB, m == 0 ? startA : endA + su * bestA1,
                        m == 0 ? startA : endA + su * bestA1 + su * Math.abs(m)),
                new java.util.concurrent.atomic.AtomicReferenceArray<>(2));
    }

    /** The block a highway's deck is laid in here, as the generator draws it (its deckY: a slab step is the half above). */
    private static int surface(Highways.Near near) {
        return (int) Math.floor(near.height());
    }

    /** How far to each side of a track its works reach (the bed, a platform, the slopes): kept off a city's ground. */
    static final int CLEAR_OF_CITY = SIDE + 4;

    /**
     * The along coordinate of a station's city-end cell on row {@code across}: the first block past the LAST chunk
     * of city ground on that row and the rows its works reach (rows {@code across + lo .. across + hi}), looking in
     * direction {@code dir} from the city's centre, then {@link #STATION_GAP} blocks more. Found from outside the city
     * inwards: a city's edge wanders, and walking out from the centre took the first notch in it for the city's end
     * (a station across a street, a line through a farm: owner, 2026-12-17). A row that misses the city altogether
     * starts level with its centre: the station stands beside the city.
     */
    private int stationStart(CitySites.Site site, boolean alongX, int dir, int across, int lo, int hi) {
        int start = Math.floorDiv(alongX ? site.centreX() : site.centreZ(), 16);
        int r0 = Math.floorDiv(across + lo, 16), r1 = Math.floorDiv(across + hi, 16);
        int far = site.reach() / 16 + 2;
        int c = start + dir * far;
        for (int i = 0; i < far; i++, c -= dir) {
            boolean city = false;
            for (int r = r0; r <= r1 && !city; r++)
                city = alongX ? sites.isCityChunk(c, r) : sites.isCityChunk(r, c);
            if (city)
                break;
        }
        // c: the last city chunk that way, or the centre's own where the row misses the city
        int edge = dir > 0 ? (c + 1) * 16 : c * 16 - 1; // the first block past it
        return edge + dir * STATION_GAP;
    }


    /**
     * Whole-block beds from the continuous profile: every cell with a level it must keep ({@code pin}: the stations, a
     * level crossing and its apron) at it, and each stretch between two of them by {@link #quantise}.
     */
    private static int[] quantiseAll(double[] t, double[] s, boolean[] straight, int[] pin, int n) {
        int[] out = new int[n];
        int prevEnd = -1;
        for (int i = 0; i < n; i++) {
            if (pin[i] == Integer.MIN_VALUE)
                continue;
            out[i] = pin[i];
            if (prevEnd >= 0 && i > prevEnd + 1)
                quantise(t, s, straight, prevEnd, i, pin[prevEnd], pin[i], out);
            prevEnd = i;
        }
        return out;
    }

    /**
     * Whole-block beds for cells {@code lo..hi}, whose two ends keep their levels: the forward walk from lo's level and
     * the backward walk from hi's, each moving a block toward the target where a climb may stand (never touching either
     * end), joined where they agree (nearest the middle, with the climbs either side still {@link #CLIMB_SPACING} apart
     * if there is such a place).
     */
    private static void quantise(double[] t, double[] s, boolean[] straight, int lo, int hi, int levelLo, int levelHi,
            int[] out) {
        int len = hi - lo + 1;
        int[] f = new int[len], b = new int[len];
        double lastF = Double.NEGATIVE_INFINITY;
        f[0] = levelLo;
        for (int i = lo; i < hi; i++) {
            int y = f[i - lo], wantY = (int) Math.round(t[i + 1]);
            boolean kept = i <= lo || i + 1 >= hi;
            if (!kept && wantY > y && straight[i] && s[i] - lastF >= CLIMB_SPACING) {
                y++;
                lastF = s[i];
            } else if (!kept && wantY < y && straight[i + 1] && s[i] - lastF >= CLIMB_SPACING) {
                y--;
                lastF = s[i];
            }
            f[i + 1 - lo] = y;
        }
        double lastB = Double.POSITIVE_INFINITY;
        b[len - 1] = levelHi;
        for (int i = hi; i > lo; i--) {
            int y = b[i - lo], wantY = (int) Math.round(t[i - 1]);
            boolean kept = i - 1 <= lo || i >= hi;
            // the transition between i-1 and i: going back up means the forward way goes down (the ascending rail is
            // cell i, pointing back), going back down means the forward way climbs (cell i-1 ascends)
            if (!kept && wantY > y && straight[i] && lastB - s[i - 1] >= CLIMB_SPACING) {
                y++;
                lastB = s[i - 1];
            } else if (!kept && wantY < y && straight[i - 1] && lastB - s[i - 1] >= CLIMB_SPACING) {
                y--;
                lastB = s[i - 1];
            }
            b[i - 1 - lo] = y;
        }
        // splice: forward up to j, backward from j
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        for (int j = lo; j <= hi; j++) {
            if (f[j - lo] != b[j - lo])
                continue;
            double lastFwd = Double.NEGATIVE_INFINITY, nextBack = Double.POSITIVE_INFINITY;
            for (int i = j - 1; i >= lo; i--)
                if (f[i + 1 - lo] != f[i - lo]) {
                    lastFwd = s[i];
                    break;
                }
            for (int i = j; i < hi; i++)
                if (b[i + 1 - lo] != b[i - lo]) {
                    nextBack = s[i];
                    break;
                }
            boolean spaced = nextBack - lastFwd >= CLIMB_SPACING;
            double score = Math.abs(j - (lo + hi) / 2.0) + (spaced ? 0 : 1e6);
            if (score < bestScore) {
                bestScore = score;
                best = j;
            }
        }
        for (int i = lo; i <= hi; i++)
            out[i] = best < 0 || i <= best ? f[i - lo] : b[i - lo];
    }

    /** How far under the sea's level a line may go to pass under a road or another line, where the land over it is dry. */
    static final int UNDER_SEA = 5;

    /**
     * Whether a line may be taken down to {@code level} over cells {@code i..j} to pass under something: above the
     * sea's level anywhere on land; up to {@link #UNDER_SEA} below it where the ground over the whole dip (as far each
     * way as the line needs to climb back out) is dry land standing clear of the water, so that its cutting is cut in
     * earth and not beside a shore.
     */
    private boolean dryUnder(boolean[] wet, double[] ground, double[] s, int i, int j, int level) {
        if (level > seaLevel)
            return true;
        if (level < seaLevel - UNDER_SEA)
            return false;
        double out = (seaLevel + 2 - level) / PLAN_GRADE;
        for (int k = 0; k < s.length; k++)
            if (s[k] >= s[i] - out && s[k] <= s[j] + out && (wet[k] || ground[k] < seaLevel + 2))
                return false;
        return true;
    }

    /**
     * A level the line must stay at or over ({@code floor}), or at or under, over cells {@code i..j}: carried out both
     * ways along the line at the grade, into the bounds at the plan's grade and the ones at {@link #REACH_GRADE}.
     */
    private static void keep(double[] plan, double[] reach, double[] s, int i, int j, double level, boolean floor,
            double planGrade) {
        for (int x = 0; x < s.length; x++) {
            double d = x < i ? s[i] - s[x] : x > j ? s[x] - s[j] : 0;
            if (floor) {
                plan[x] = Math.max(plan[x], level - d * planGrade);
                reach[x] = Math.max(reach[x], level - d * REACH_GRADE);
            } else {
                plan[x] = Math.min(plan[x], level + d * planGrade);
                reach[x] = Math.min(reach[x], level + d * REACH_GRADE);
            }
        }
    }

    /** Held to {@link #PLAN_GRADE} both ways. */
    private static void gradeClamp(double[] t, double[] s) {
        int n = t.length;
        for (int i = 1; i < n; i++) {
            double g = (s[i] - s[i - 1]) * PLAN_GRADE;
            t[i] = Math.max(t[i - 1] - g, Math.min(t[i - 1] + g, t[i]));
        }
        for (int i = n - 2; i >= 0; i--) {
            double g = (s[i + 1] - s[i]) * PLAN_GRADE;
            t[i] = Math.max(t[i + 1] - g, Math.min(t[i + 1] + g, t[i]));
        }
    }

    /**
     * A route's cost: the ground's distance from the line's level, water, another city's ground, every 8 blocks; and
     * each highway it crosses, more where it cannot climb over it at the grade (a level crossing, where the table
     * allows one, or a refusal, where it does not).
     */
    private double routeCost(CitySites.Site a, CitySites.Site b, boolean alongX, int su, int sm, int endA, int acrossA,
            int a1, int m, int along, List<Highways.Link> roads) {
        int widest = highways.halfWidth();
        boolean onRoad = false;
        double cost = 0, onFor = 0;
        int samples = Math.max(2, along / 8);
        for (int k = 0; k <= samples; k++) {
            double f = k / (double) samples;
            double al = along * f; // along the axis from endA
            double ac;
            if (al <= a1)
                ac = 0;
            else if (al <= a1 + m)
                ac = (al - a1) * sm;
            else
                ac = m * sm;
            double pa = endA + 0.5 + su * al, pc = acrossA + 0.5 + ac;
            double x = alongX ? pa : pc, z = alongX ? pc : pa;
            double level = a.level() + (b.level() - a.level()) * f;
            int top = gridTop(x, z);
            if (top < seaLevel - 1)
                cost += 30 + Math.abs(seaLevel + WATER_CLEARANCE - level);
            else
                cost += Math.abs(top - level);
            if (sites.isCityChunk(Math.floorDiv((int) Math.floor(x), 16), Math.floorDiv((int) Math.floor(z), 16)))
                cost += 500;
            var near = Highways.nearest(roads, x, z, widest + 1.5 + BESIDE_ROAD);
            double edge = near == null ? 0 : near.link().halfAt(near.along()) + 1.5;
            boolean beside = near != null && near.distance() <= edge + BESIDE_ROAD;
            boolean crossing = near != null && near.distance() <= edge + 8;
            if (beside)
                cost += 20;
            if (crossing && !onRoad) {
                Crossings.Meets meets = Crossings.of(near);
                if (meets != Crossings.Meets.ROAD_TUBE) {
                    // a crossing is a work: worth some awkward ground to be spared, no more (cities.railways.crossings
                    // .detour); one that no way in the table could make here, by the stations' levels, is worth a lot
                    cost += detour;
                    double run = along * f + STATION_LEN, back = along * (1 - f) + STATION_LEN;
                    double up = Math.min(a.level() + run * PLAN_GRADE, b.level() + back * PLAN_GRADE);
                    double down = Math.max(a.level() - run * PLAN_GRADE, b.level() - back * PLAN_GRADE);
                    boolean can = false;
                    for (Crossings.Way way : Crossings.ways(meets, rules))
                        can |= switch (way) {
                            case OVER -> near.deck() + rules.over(meets) <= up;
                            case UNDER -> near.deck() - rules.clearance() >= down
                                    && (meets == Crossings.Meets.ROAD_BRIDGE || near.deck() - rules.clearance() >= seaLevel - UNDER_SEA);
                            case LEVEL -> near.deck() <= up + 1 && near.deck() >= down - 1;
                            case CLEAR -> true;
                        };
                    if (!can)
                        cost += 20000;
                }
            }
            // on one road for longer than a crossing at 45 degrees takes: a run along it, which no way can make
            onFor = crossing ? onFor + along / (double) samples : 0;
            if (crossing && onFor > 6 * (edge + 8) && onFor - along / (double) samples <= 6 * (edge + 8))
                cost += 20000;
            onRoad = crossing;
        }
        return cost;
    }

    private int gridTop(double x, double z) {
        int gx = (int) Math.round(x / 32), gz = (int) Math.round(z / 32);
        long k = ((long) gx << 32) ^ (gz & 0xffffffffL);
        Integer known = grid.get(k);
        if (known != null)
            return known;
        int top = shaped(gx * 32, gz * 32, rough.top(gx * 32, gz * 32) + highways.biasForSurvey());
        grid.putIfAbsent(k, top);
        return top;
    }

    /** The ground as the city leaves it: vanilla's but where a city's patch and ring reach (as {@code Highways.shaped}). */
    private int shaped(int x, int z, int top) {
        CitySites.Site site = sites.influencing(x >> 4, z >> 4);
        return site == null ? top : sites.groundAt(site, x, z, top);
    }

    // --- geometry -----------------------------------------------------------------------------------------------

    private static double[] plus(double[] p, double[] d, double k) {
        return new double[] { p[0] + d[0] * k, p[1] + d[1] * k };
    }

    private static double[] minus(double[] p, double[] d, double k) {
        return plus(p, d, -k);
    }

    /** A straight line, a quarter block apart, its end left to the next piece. */
    private static void straight(List<double[]> out, double[] a, double[] b) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) * 4));
        for (int k = 0; k < steps; k++) {
            double f = k / (double) steps;
            out.add(new double[] { a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f });
        }
    }

    /** The bend at corner {@code c} from heading {@code d1} to {@code d2} (unit vectors): an arc of {@link #RADIUS}. */
    private static void arc(List<double[]> out, double[] c, double[] d1, double[] d2) {
        double[] t1 = minus(c, d1, TANGENT), t2 = plus(c, d2, TANGENT);
        double[] nrm = { -d1[1], d1[0] };
        if (nrm[0] * d2[0] + nrm[1] * d2[1] < 0)
            nrm = new double[] { -nrm[0], -nrm[1] };
        double[] o = plus(t1, nrm, RADIUS);
        double a0 = Math.atan2(t1[1] - o[1], t1[0] - o[0]), a1 = Math.atan2(t2[1] - o[1], t2[0] - o[0]);
        double delta = a1 - a0;
        while (delta > Math.PI)
            delta -= 2 * Math.PI;
        while (delta < -Math.PI)
            delta += 2 * Math.PI;
        int steps = Math.max(1, (int) Math.ceil(Math.abs(delta) * RADIUS * 4));
        for (int k = 0; k < steps; k++) {
            double ang = a0 + delta * k / steps;
            out.add(new double[] { o[0] + RADIUS * Math.cos(ang), o[1] + RADIUS * Math.sin(ang) });
        }
    }

    /**
     * The cells a dense centreline runs through, each sharing a side with the last: where the line passes a corner, the
     * cell beside it nearer the line (on an exact diagonal, the step along x first). Back-steps are taken out.
     */
    static int[][] rasterise(List<double[]> line) {
        List<int[]> cells = new ArrayList<>();
        double[] prev = line.get(0);
        cells.add(new int[] { (int) Math.floor(prev[0]), (int) Math.floor(prev[1]) });
        for (int k = 1; k < line.size(); k++) {
            double[] p = line.get(k);
            int cx = (int) Math.floor(p[0]), cz = (int) Math.floor(p[1]);
            int[] last = cells.get(cells.size() - 1);
            if (cx == last[0] && cz == last[1]) {
                prev = p;
                continue;
            }
            if (cx != last[0] && cz != last[1]) {
                int[] viaX = { cx, last[1] }, viaZ = { last[0], cz };
                double ex = distanceToSegment(viaX[0] + 0.5, viaX[1] + 0.5, prev, p);
                double ez = distanceToSegment(viaZ[0] + 0.5, viaZ[1] + 0.5, prev, p);
                cells.add(ez < ex - 1e-9 ? viaZ : viaX);
            }
            cells.add(new int[] { cx, cz });
            prev = p;
        }
        // take out back-steps (a cell, its neighbour, the same cell again)
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 2; i < cells.size(); i++) {
                int[] p = cells.get(i - 2), q = cells.get(i);
                if (p[0] == q[0] && p[1] == q[1]) {
                    cells.remove(i);
                    cells.remove(i - 1);
                    changed = true;
                    break;
                }
            }
        }
        return cells.toArray(new int[0][]);
    }

    private static double distanceToSegment(double px, double pz, double[] a, double[] b) {
        double dx = b[0] - a[0], dz = b[1] - a[1], l2 = dx * dx + dz * dz;
        double f = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - a[0]) * dx + (pz - a[1]) * dz) / l2));
        return Math.hypot(px - a[0] - dx * f, pz - a[1] - dz * f);
    }

    /**
     * The staircase of a diagonal with, every {@link #KINK} steps, two steps the same way: ABAB becomes AABB, the
     * same cells before and after, and two straight cells between (a climb or a booster can stand on one).
     */
    static int[][] kinked(int[][] cells) {
        int n = cells.length;
        if (n < 6)
            return cells;
        int[] move = new int[n - 1];
        for (int i = 0; i < n - 1; i++)
            move[i] = moveOf(cells[i + 1][0] - cells[i][0], cells[i + 1][1] - cells[i][1]);
        int run = 0;
        for (int k = 1; k + 2 < move.length; k++) {
            boolean alternating = move[k] != move[k - 1] && move[k + 1] == move[k - 1] && move[k + 2] == move[k];
            run = alternating ? run + 1 : 0;
            if (alternating && run >= KINK) {
                // move[k-1..k+2] = A B A B -> A A B B
                int t = move[k];
                move[k] = move[k + 1];
                move[k + 1] = t;
                run = 0;
                k += 2;
            }
        }
        int[][] out = new int[n][];
        out[0] = cells[0];
        for (int i = 0; i < n - 1; i++)
            out[i + 1] = new int[] { out[i][0] + DX[move[i]], out[i][1] + DZ[move[i]] };
        return out;
    }

    static int moveOf(int dx, int dz) {
        if (dx == 1 && dz == 0)
            return 0;
        if (dx == 0 && dz == 1)
            return 1;
        if (dx == -1 && dz == 0)
            return 2;
        if (dx == 0 && dz == -1)
            return 3;
        throw new IllegalStateException("not a step: " + dx + "," + dz);
    }

    /** The rail climbing toward this side (0 east, 1 south, 2 west, 3 north). */
    static RailShape ascending(int toward) {
        return switch (toward) {
            case 0 -> RailShape.ASCENDING_EAST;
            case 1 -> RailShape.ASCENDING_SOUTH;
            case 2 -> RailShape.ASCENDING_WEST;
            default -> RailShape.ASCENDING_NORTH;
        };
    }

    /** The corner joining these two sides. */
    static RailShape corner(int sideA, int sideB) {
        boolean e = sideA == 0 || sideB == 0, s = sideA == 1 || sideB == 1, w = sideA == 2 || sideB == 2;
        if (s)
            return e ? RailShape.SOUTH_EAST : RailShape.SOUTH_WEST;
        return e ? RailShape.NORTH_EAST : (w ? RailShape.NORTH_WEST : RailShape.NORTH_EAST);
    }

    private static int minOf(int[] v) {
        int m = Integer.MAX_VALUE;
        for (int x : v)
            m = Math.min(m, x);
        return m;
    }

    private static int maxOf(int[] v) {
        int m = Integer.MIN_VALUE;
        for (int x : v)
            m = Math.max(m, x);
        return m;
    }

    // --- checking ------------------------------------------------------------------------------------------------

    /**
     * The two ends of a vanilla rail of this shape, each {dx, dy, dz} from the rail: where the next rail must stand
     * for a cart to run on (dy 1 at the high end of a slope). Vanilla's own exits.
     */
    public static int[][] exits(RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH -> new int[][] { { 0, 0, -1 }, { 0, 0, 1 } };
            case EAST_WEST -> new int[][] { { -1, 0, 0 }, { 1, 0, 0 } };
            case ASCENDING_EAST -> new int[][] { { -1, 0, 0 }, { 1, 1, 0 } };
            case ASCENDING_WEST -> new int[][] { { -1, 1, 0 }, { 1, 0, 0 } };
            case ASCENDING_NORTH -> new int[][] { { 0, 1, -1 }, { 0, 0, 1 } };
            case ASCENDING_SOUTH -> new int[][] { { 0, 0, -1 }, { 0, 1, 1 } };
            case SOUTH_EAST -> new int[][] { { 0, 0, 1 }, { 1, 0, 0 } };
            case SOUTH_WEST -> new int[][] { { 0, 0, 1 }, { -1, 0, 0 } };
            case NORTH_WEST -> new int[][] { { 0, 0, -1 }, { -1, 0, 0 } };
            case NORTH_EAST -> new int[][] { { 0, 0, -1 }, { 1, 0, 0 } };
        };
    }

    /**
     * Whether two rails join: each has an end pointing at the other's column, and the two ends meet at one height (a
     * slope's high end a block over its rail). {@code y} is each rail block's own y.
     */
    public static boolean joins(int x1, int y1, int z1, RailShape s1, int x2, int y2, int z2, RailShape s2) {
        Integer h1 = null, h2 = null;
        for (int[] e : exits(s1))
            if (x1 + e[0] == x2 && z1 + e[2] == z2)
                h1 = y1 + e[1];
        for (int[] e : exits(s2))
            if (x2 + e[0] == x1 && z2 + e[2] == z1)
                h2 = y2 + e[1];
        return h1 != null && h2 != null && h1.intValue() == h2.intValue();
    }

    /** The rail cells of a planned line that do not join both neighbours (a powered rail on a corner counts too). */
    public static int breaks(Link link) {
        int n = link.cells(), bad = 0;
        for (int i = 0; i < n - 1; i++)
            if (!joins(link.x()[i], link.bed()[i] + 1, link.z()[i], link.shape()[i], link.x()[i + 1], link.bed()[i + 1] + 1,
                    link.z()[i + 1], link.shape()[i + 1]))
                bad++;
        for (int i = 0; i < n; i++)
            if (link.powered()[i] && !(link.shape()[i] == RailShape.EAST_WEST || link.shape()[i] == RailShape.NORTH_SOUTH
                    || link.shape()[i].isAscending()))
                bad++;
        return bad;
    }
}
