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
 * mod that fills those pools upgrades them. On with {@code cities.railways.enabled}, in a world made with 7.8 or later.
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
    static final int TRIES = 8;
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
            double[] ground, String detail) {
    }

    private final CitySites sites;
    private final Highways highways;
    private final CitySites.Heights rough;
    private final int reach, seaLevel, poweredEvery, doubleTrack;
    private final boolean levelCrossings;
    private final String track;
    private final CityWorldSettingsData.Railways settings;
    private final ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<java.util.Optional<Link>>> links =
            new ConcurrentHashMap<>();
    /** Why a link was not planned, for the survey. */
    private final ConcurrentHashMap<Long, String> refused = new ConcurrentHashMap<>();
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
            Link planned = plan(key, cx, cz, here, there);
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
            int a1, int side, int twin) {
    }

    private Link plan(long key, int cx, int cz, CitySites.Site a, CitySites.Site b) {
        long started = System.nanoTime();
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
                : (alongX ? road.z()[0] : road.x()[0]);
        double gateB = road == null ? (alongX ? b.centreZ() : b.centreX())
                : (alongX ? road.z()[road.z().length - 1] : road.x()[road.x().length - 1]);
        // the highways near the pair: a line keeps off them, and crosses them by the table
        int padBox = 3 * OFFSET + Math.max(a.radius(), b.radius()) + 64;
        var roads = highways.linksTouching(Math.min(a.centreX(), b.centreX()) - padBox, Math.min(a.centreZ(), b.centreZ()) - padBox,
                Math.max(a.centreX(), b.centreX()) + padBox, Math.max(a.centreZ(), b.centreZ()) + padBox);
        int widest = highways.halfWidth();
        // the routes: both sides of the road, two offsets, five places for the diagonal; cheapest first
        List<Route> routes = new ArrayList<>();
        String why = "no candidate";
        // a main line has a second track, on the side away from the highway
        // a main line: one of its cities is this big (most lines, with cities of two to four districts: owner, 2026-12-17)
        boolean main = doubleTrack > 0 && Math.max(a.districts(), b.districts()) >= doubleTrack;
        for (int sideTry : new int[] { side, -side })
            for (int offsetTry : new int[] { OFFSET, 2 * OFFSET }) {
                int twin = main ? sideTry * TWIN : 0;
                int lo = Math.min(0, twin) - CLEAR_OF_CITY, hi = Math.max(0, twin) + CLEAR_OF_CITY;
                int cA = (int) Math.floor(gateA) + sideTry * offsetTry;
                int cB = (int) Math.floor(gateB) + sideTry * offsetTry;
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
                    int a1 = (int) Math.ceil(TANGENT + RUN_OUT) + (int) Math.round(free * f / 4.0);
                    double cost = routeCost(a, b, alongX, su, mm >= 0 ? 1 : -1, eA, cA, a1, Math.abs(mm), al, roads)
                            + (offsetTry - OFFSET) * 2 + (sideTry != side ? 200 : 0) + stationClash;
                    routes.add(new Route(cost, cA, cB, sA, sB, eA, mm, mv, a1, sideTry, twin));
                }
            }
        if (routes.isEmpty()) {
            refused.put(key, why);
            return null;
        }
        routes.sort(Comparator.comparingDouble(Route::cost)); // stable: a draw keeps the order above
        StringBuilder reasons = new StringBuilder();
        // the exact ground is the dear part (4 to 5 ms a column): what one route read, the next does not read again
        java.util.Map<Long, Integer> exact = new java.util.HashMap<>();
        for (int t = 0; t < Math.min(TRIES, routes.size()); t++) {
            Object made = lay(a, b, alongX, su, routes.get(t), t + 1, started, exact);
            if (made instanceof Link link)
                return link;
            reasons.append(made).append("; ");
        }
        refused.put(key, "every route refused: " + reasons);
        return null;
    }

    /** One crossing: a run of cells on one road's deck, what it is and how it was made. */
    private record Crossing(int first, int last, Crossings.Meets meets, Crossings.Way way, int deck) {
    }

    /** Lays one route: the line, or why it cannot be laid (a crossing the table cannot make). */
    private Object lay(CitySites.Site a, CitySites.Site b, boolean alongX, int su, Route route, int tried, long started,
            java.util.Map<Long, Integer> exact) {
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
        // each crossing, by the table: the first way it can make
        int[] pin = new int[n];
        java.util.Arrays.fill(pin, Integer.MIN_VALUE);
        for (int i = 0; i <= lastA; i++)
            pin[i] = a.level();
        for (int i = firstB; i < n; i++)
            pin[i] = b.level();
        double[] lift = new double[n];
        for (int i = 0; i < n; i++)
            lift[i] = wet[i] ? seaLevel + WATER_CLEARANCE : Double.NEGATIVE_INFINITY;
        List<Crossing> crossings = new ArrayList<>();
        // a second track meets a road crossed on the slant a few cells along from the first: its level run is longer
        int apron = LEVEL_APRON + (route.twin() != 0 ? TWIN + 1 : 0);
        for (int i = 0; i < n;) {
            if (!onDeck[i]) {
                i++;
                continue;
            }
            Highways.Link which = near[i].link();
            int j = i;
            while (j + 1 < n && onDeck[j + 1] && near[j + 1].link() == which)
                j++;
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
            Crossings.Meets meets = Crossings.of(near[mid]);
            // a crossing, not a run along the road: on the deck no longer than a line at 45 degrees to it would be
            double edge = near[mid].link().halfAt(near[mid].along()) + 1.5;
            boolean across = j - i + 1 <= (int) Math.ceil(4 * edge) + 2;
            Crossings.Way chosen = null;
            StringBuilder no = new StringBuilder();
            for (Crossings.Way way : Crossings.ways(meets, levelCrossings)) {
                boolean can = true;
                switch (way) {
                    case CLEAR -> {
                    }
                    case UNDER -> {
                        for (int k = i; k <= j && can; k++)
                            can = t[k] <= deckLo - Crossings.UNDER;
                        if (!can)
                            no.append(" under: no room");
                    }
                    case OVER -> {
                        int need = deckHi + Crossings.over(meets);
                        double reach = Double.POSITIVE_INFINITY;
                        for (int k = i; k <= j; k++)
                            reach = Math.min(reach, upper[k]);
                        can = across && need <= reach + 1e-9;
                        if (!can)
                            no.append(across ? String.format(" over: needs y%d, reaches y%.0f", need, Math.floor(reach))
                                    : " over: runs along it");
                    }
                    case LEVEL -> {
                        // a deck the same height all the way across, reachable at the grade from the stations, clear of them
                        int from = i - apron, to = j + apron;
                        can = across && flat && from > lastA && to < firstB;
                        for (int k = Math.max(0, from); k <= Math.min(n - 1, to) && can; k++)
                            can = lowerR[k] <= surface + 1e-9 && surface <= upperR[k] + 1e-9 && pin[k] == Integer.MIN_VALUE;
                        if (!can)
                            no.append(!across ? " level: runs along it" : !flat ? " level: the deck is not one height"
                                    : from <= lastA || to >= firstB ? " level: at a station"
                                    : String.format(" level: y%d out of reach (y%.1f..%.1f)", surface,
                                            lowerR[Math.max(0, from)], upperR[Math.max(0, from)]));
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
            crossings.add(new Crossing(i, j, meets, chosen, chosen == Crossings.Way.LEVEL ? surface
                    : chosen == Crossings.Way.UNDER ? deckLo : deckHi));
            if (chosen == Crossings.Way.OVER)
                for (int k = i; k <= j; k++)
                    lift[k] = Math.max(lift[k], deckHi + Crossings.over(meets));
            else if (chosen == Crossings.Way.LEVEL) {
                for (int k = i - apron; k <= j + apron; k++)
                    pin[k] = surface;
                // the approaches are on the ground, not raised for being beside the road
                for (int k = Math.max(0, i - LEVEL_APPROACH); k <= Math.min(n - 1, j + LEVEL_APPROACH); k++)
                    if (near[k] != null && near[k].link() == which)
                        overRoad[k] = false;
            }
            i = j + 1;
        }
        // the levels the line must keep (stations, level crossings) bound it both ways at the grade; with a level
        // crossing, at the steeper grade it was found reachable at
        boolean steep = crossings.stream().anyMatch(c -> c.way() == Crossings.Way.LEVEL);
        double grade = steep ? REACH_GRADE : PLAN_GRADE;
        if (steep) {
            upper = upperR;
            lower = lowerR;
        }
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
        // lifted over water and the roads it crosses over, as far as the grade lets it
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
        for (Crossing c : crossings) {
            int worst = Integer.MAX_VALUE;
            boolean ok = true;
            for (int k = c.first(); k <= c.last(); k++) {
                int d = near[k].deck();
                switch (c.way()) {
                    case OVER -> {
                        worst = Math.min(worst, bed[k] - d);
                        ok &= bed[k] - d >= Crossings.over(c.meets());
                    }
                    case UNDER -> {
                        worst = Math.min(worst, d - bed[k]);
                        ok &= d - bed[k] >= Crossings.UNDER;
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
                    zs[c.first()], c.first(), c.last(), bed[c.first()], near[c.first()].deck()));
        }

        // the kind of each cell
        Kind[] kind = new Kind[n];
        boolean[] high = new boolean[n], underground = new boolean[n];
        for (int i = 0; i < n; i++) {
            high[i] = wet[i] || bed[i] - ground[i] > FILL_MAX || overRoad[i];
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
        boolean[] levelCell = new boolean[n];
        for (Crossing c : crossings)
            if (c.way() == Crossings.Way.LEVEL) {
                int more = apron - LEVEL_APRON; // the second track's cells on the deck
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
                (System.nanoTime() - started) / 1_000_000, ground, detail.toString());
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
        double cost = 0;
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
                    cost += 1500;
                    double run = along * f + STATION_LEN;
                    double reachable = Math.min(a.level() + run * PLAN_GRADE,
                            b.level() + (along * (1 - f) + STATION_LEN) * PLAN_GRADE);
                    boolean under = meets == Crossings.Meets.ROAD_BRIDGE && near.deck() - Crossings.UNDER >= level;
                    if (!under && near.deck() + Crossings.over(meets) > reachable)
                        cost += Crossings.ways(meets, levelCrossings).contains(Crossings.Way.LEVEL) ? 3000 : 20000;
                }
            }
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
