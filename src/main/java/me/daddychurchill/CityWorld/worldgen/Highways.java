package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Highways between the cities of a vanilla-terrain world: one road from each city to the nearest city east and the
 * nearest south (the next cell's, or up to {@code highways.reach} cells past empty ones: {@link #partner}),
 * a pure function of the seed and the {@link CitySites}, planned once per link and drawn chunk by chunk.
 *
 * <p><b>A link.</b> Each end leaves its city along one of the city's own road rows (chunk lines 2 and 7 of every
 * platmap, the rows {@code RoadLot.PlatMapRoadInset} puts streets on), at the city's own level, from the edge of its
 * city ground, and runs straight out for {@link #RUN_OUT} blocks. The gate is decided from the sites alone, and the
 * city's planner paves that street out to it ({@link #exitRoadAt}): nothing here reads a city's plan. Between the two run-outs the route is
 * picked from sideways offsets every {@link #WAYPOINT} blocks along the straight line, by the cheapest path over
 * vanilla's heights (how far the ground is from the level the road wants there, water dearer, turns dearer) — so it
 * goes round a hill or along a valley rather than over it. The chosen points are joined by a Catmull-Rom curve
 * sampled every {@link #STEP} blocks, and the deck follows the ground smoothed over {@link #SMOOTH} samples and held
 * to a {@link #GRADE} grade, pinned to each city's level at its gate.
 *
 * <p><b>Each sample is a kind:</b> {@link Kind#GROUND} (on the ground, cut through or banked up within
 * {@link #fillMax}), or {@link Kind#BRIDGE} over water or over a drop deeper than that. Short runs are merged, so a
 * bridge is a bridge from bank to bank.
 *
 * <p>The settings are {@code cities.highways} ({@link CityWorldSettingsData.Highways}): the deck's width, the grade,
 * how deep a bank may be and how high a bridge stands over water. The route search's own figures (waypoint spacing,
 * how far sideways, what a turn or water costs) are fixed: they shape how a road is found, not what it is.
 */
public final class Highways {

    /** Blocks between centreline samples. */
    public static final int STEP = 2;
    /** Blocks between route waypoints, and how far sideways each may move, in steps of {@link #OFFSET}. */
    static final int WAYPOINT = 192, OFFSET = 48, OFFSETS = 6;
    /** Blocks a link runs straight out of each city before it may turn. */
    public static final int RUN_OUT = 40;
    /** A wide highway leaves a gate at the street's width for this far, then widens a block every so many. */
    public static final int WIDEN_FROM = 32, WIDEN_EVERY = 8;
    /** What a dual carriageway and a motorway add to half the street's width (a lane is three), and the least they are. */
    public static final int DUAL_MORE = 3, DUAL_HALF = 7, MEDIAN = 3, LANE = 3;
    /** The run a climb is measured over for a STEEP sign, in samples (96 blocks). */
    public static final int STEEP_RUN_SAMPLES = 96 / STEP;
    /** Samples either side the ground is averaged over before the grade is applied. */
    static final int SMOOTH = 12;
    /** The shortest tunnel, in blocks. */
    static final int MIN_TUNNEL = 16;
    /** How far the cut and bank slopes reach past the deck's kerb. */
    public static final int SIDE = 14;
    /** Grid the route search reads heights on. */
    static final int GRID = 64;
    /** Every this many samples the ground under the centreline is read exactly; between, it is interpolated. */
    static final int EXACT = 4;

    /**
     * {@link #TUBE} (7.5): the road enclosed under water, in a glass tube where water stands outside it and masonry where
     * ground does, from the portal on one bank to the portal on the other.
     */
    public enum Kind { GROUND, BRIDGE, TUNNEL, TUBE }

    /** The shortest crossing of deep water that may go under it, in blocks; and how deep "deep" is. */
    static final int TUBE_MIN = 96, TUBE_DEPTH = 10;
    /**
     * How far the tube's top stands over its deck — the land tunnel's arch, crown and its two-block shell (the generator's
     * {@code TUNNEL_ROOF} + 1) — and how much water is kept over it.
     */
    public static final int TUBE_HEIGHT = 9, TUBE_COVER = 2;

    /**
     * One highway: the centreline as samples ({@code x}, {@code z}, deck {@code y}, {@link Kind}), and the box
     * (in blocks, the slopes included) it can change anything in.
     */
    public record Link(CitySites.Site a, CitySites.Site b, double[] x, double[] z, int[] y, double[] h, Kind[] kind,
            int minX, int minZ, int maxX, int maxZ, long planMs, int base, int half, boolean joinA, boolean joinB,
            double[] gates, boolean[] roofed) {
        public int length() {
            return (x.length - 1) * STEP;
        }

        /**
         * Where the road leaves city {@code a} ({@code end} 0) or {@code b} (1): its gate there, {x, z}. The road's
         * own first or last sample, unless that end {@link #joinA joins} a bigger road on its way in (8.0): then
         * the gate it would have had, which is where a railway's station still stands beside.
         */
        public double[] gate(int end) {
            return new double[] { gates[end * 2], gates[end * 2 + 1] };
        }

        /**
         * Half the deck's width this far along (7.10): the road's own ({@code half}: a dual carriageway's or a
         * motorway's) in the open, narrowing a block every {@link #WIDEN_EVERY} to the street's ({@code base}) by
         * {@link #WIDEN_FROM} blocks from each gate.
         */
        public int halfAt(double along) {
            if (half <= base)
                return half;
            // (only a gate narrows it: an end that joins another road keeps its width to the junction)
            double fromEnd = Math.min(joinA ? Double.MAX_VALUE : along, joinB ? Double.MAX_VALUE : length() - along);
            // (in doubles: an end that joins another road is infinitely far from a gate)
            return (int) Math.max(base, Math.min(half, base + Math.floor((fromEnd - WIDEN_FROM) / WIDEN_EVERY)));
        }

        /** Whether the road is two carriageways with a median here: where it is at its full width. */
        public boolean dualAt(double along) {
            return half > base && halfAt(along) == half;
        }

        public boolean touches(int x0, int z0, int x1, int z1) {
            return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
        }
    }

    private final CitySites sites;
    private final int seaLevel;
    private final ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<java.util.Optional<Link>>> links =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Integer> grid = new ConcurrentHashMap<>();

    /** A cheap estimate of the ground, for the route search only (vanilla's preliminary surface level). */
    private final CitySites.Heights rough;

    /**
     * @param rough a cheap estimate of vanilla's ground (its noise router's preliminary surface level), which the
     *              route search reads on its grid; or {@code sites.heights()} where a line has none (exact, slow)
     */
    /** The settings, unpacked: half the deck's width (it is 2 * this + 1 wide), the grade, the bank, the clearance. */
    private final int halfWidth, fillMax, clearance, tunnel;
    private final double grade;

    public Highways(CitySites sites, CitySites.Heights rough, CityWorldSettingsData.Highways settings) {
        this(sites, rough, settings, null, false);
    }

    /**
     * @param water     a terrain mod's lakes and rivers above the sea ({@link TerrariumBridge#waterOf}), or null
     * @param realWater a world made with 7.5 or later: water is bridged at its own height, by {@code water} where
     *                  there is one (a river biome no longer counts as sea-level water there), and a long crossing of
     *                  deep water may go under it ({@link Kind#TUBE}). Off, a world plans its highways as 7.4 did.
     */
    public Highways(CitySites sites, CitySites.Heights rough, CityWorldSettingsData.Highways settings,
            CitySites.Water water, boolean realWater) {
        this(sites, rough, settings, water, realWater, false);
    }

    /**
     * @param taut a world made with 7.10 or later: the deck is the tightest line within {@code highways.smoothing}
     *             blocks of the ground ({@link #taut}), not a rolling average of it. Off, a world plans its highways
     *             as it did, so a road half built when the game was updated goes on at the height it had.
     */
    public Highways(CitySites sites, CitySites.Heights rough, CityWorldSettingsData.Highways settings,
            CitySites.Water water, boolean realWater, boolean taut) {
        this.joinsRails = taut;
        this.gatesFromOutside = taut;
        this.straightRuns = taut;
        this.band = taut ? settings.smoothing() : 0;
        this.prune = taut && settings.prune();
        this.merges = taut && settings.merge();
        this.dualFrom = taut ? settings.dual() : 0;
        // (no dual carriageways, no motorways either: `dual: 0` alone gives the roads of 7.7)
        this.motorwayFrom = taut && settings.dual() > 0 ? settings.motorway() : 0;
        int base = Math.max(1, (settings.width() - 1) / 2), dual = Math.max(DUAL_HALF, base + DUAL_MORE);
        this.maxHalf = motorwayFrom > 0 ? dual + LANE : dualFrom > 0 ? dual : base;
        this.realWater = realWater;
        this.water = realWater ? water : null;
        this.underwater = realWater ? settings.underwater() : 0;
        this.sites = sites;
        this.seaLevel = sites.seaLevel();
        this.rough = rough != null ? rough : sites.heights();
        this.halfWidth = Math.max(1, (settings.width() - 1) / 2);
        this.grade = settings.grade();
        this.fillMax = settings.fillMax();
        this.clearance = settings.clearance();
        this.tunnel = settings.tunnel();
        this.reach = settings.reach();
    }

    /** How many cells a highway may reach past empty ones to the next city ({@code highways.reach}). */
    private final int reach;
    /** How far the deck may leave the ground to run straight ({@code highways.smoothing}, 7.10 worlds), or 0. */
    private final int band;
    /** The least districts across both a road's cities are for it to be a dual carriageway, a motorway (7.10); 0 never. */
    private final int dualFrom, motorwayFrom;
    /** Whether a road ends at a bigger road of the same city that it meets on its way in ({@code highways.merge}). */
    private final boolean merges;
    /** Whether the longest road of a triangle of roads is left out ({@code highways.prune}, 7.10 worlds). */
    private final boolean prune;
    /** Half the widest deck any road of this world has: what everything that asks "is a highway near" allows for. */
    private final int maxHalf;
    /** See the constructor: a 7.5 world's water, and the chance a long deep crossing is a tube. */
    private final boolean realWater;
    private final CitySites.Water water;
    private final double underwater;

    /**
     * Half the deck's width at its widest: the deck is {@code 2 * halfWidth() + 1} blocks wide, plus a kerb each side.
     * A road's own is {@link Link#halfAt}.
     */
    public int halfWidth() {
        return maxHalf;
    }

    private final boolean joinsRails;

    /** Whether a bridge's railing and a median's barrier are joined into a wall (worlds made with 7.10 or later). */
    public boolean joinsRails() {
        return joinsRails;
    }

    /** Half the deck's width for a road between these two cities (7.10): by the smaller of them. */
    private int halfBetween(CitySites.Site a, CitySites.Site b) {
        int size = Math.min(a.districts(), b.districts());
        int dual = Math.max(DUAL_HALF, halfWidth + DUAL_MORE);
        return motorwayFrom > 0 && size >= motorwayFrom ? dual + LANE : dualFrom > 0 && size >= dualFrom ? dual : halfWidth;
    }

    /** The deepest a road is banked up; deeper (or over water) it is a bridge. */
    public int fillMax() {
        return fillMax;
    }

    /**
     * How far the estimate sits below the real ground, measured once per world: vanilla's preliminary surface level
     * runs about twelve blocks under it (seed 1688298913692546204: 8 to 23 by link), and a terrain pack may move
     * that, so it is the median gap over sixteen exact heights near the origin rather than a constant.
     */
    private volatile Integer bias;

    /** The terrain mod's water the plan reads (null without one, or in a world made before 7.5), for the survey. */
    public CitySites.Water waterForSurvey() {
        return water;
    }

    public CitySites sitesForSurvey() {
        return sites;
    }

    public int biasForSurvey() {
        return bias();
    }

    private int bias() {
        Integer known = bias;
        if (known != null)
            return known;
        if (rough == sites.heights())
            return bias = 0;
        java.util.Random pick = new java.util.Random(sites.seed() ^ 0x5eedL);
        int[] gaps = new int[16];
        for (int i = 0; i < gaps.length; i++) {
            int x = pick.nextInt(4096) - 2048, z = pick.nextInt(4096) - 2048;
            gaps[i] = sites.heights().top(x, z) - rough.top(x, z);
        }
        java.util.Arrays.sort(gaps);
        return bias = gaps[gaps.length / 2];
    }

    /** Mean and worst gap between the estimate and the exact ground over this many points of a link: for the survey. */
    public int[] roughError(Link link, int points) {
        int n = link.x().length, worst = 0;
        long sum = 0;
        int count = 0;
        for (int k = 0; k < points; k++) {
            int i = (int) ((long) k * (n - 1) / Math.max(1, points - 1));
            int x = (int) Math.floor(link.x()[i]), z = (int) Math.floor(link.z()[i]);
            int gap = rough.top(x, z) + bias() - sites.heights().top(x, z);
            sum += gap;
            worst = Math.max(worst, Math.abs(gap));
            count++;
        }
        return new int[] { (int) (sum / Math.max(1, count)), worst };
    }

    /**
     * The city in the cell a site stands in (cells are {@code sites.cell()} blocks), or null.
     */
    private CitySites.Site site(int cx, int cz) {
        return sites.cellSite(cx, cz);
    }

    /** Cell + direction (0 east, 1 south) to the cell its highway runs to; an empty array for none. */
    private final ConcurrentHashMap<Long, int[]> partners = new ConcurrentHashMap<>();

    /**
     * The cell the city in cell {@code (cx, cz)} runs its highway to eastward ({@code dir} 0) or southward (1), or
     * null. The next cell's city when there is one (a world full of cities keeps its grid of roads); otherwise the
     * nearest city in that direction up to {@link #reach} cells away whose straight line passes no other city — so a
     * sparse world (big cities at a small spacing: the owner's, one cell in nine) still has roads between its towns.
     * <p>Eastward is every cell with {@code dx > |dz|}, southward every cell with {@code dz >= |dx|}: between them half
     * the plane, and the other half is the other city's, so every pair of cells is one city's to link and a road is
     * never planned twice.
     */
    int[] partner(int cx, int cz, int dir) {
        long key = ((long) cx << 33) ^ ((long) cz << 1) ^ dir;
        int[] known = partners.get(key);
        if (known == null) {
            int[] found = findPartner(cx, cz, dir);
            known = found == null ? new int[0] : found;
            int[] raced = partners.putIfAbsent(key, known);
            if (raced != null)
                known = raced;
        }
        return known.length == 0 ? null : known;
    }

    /** Whether each road a city would have ({@link #partner}) is left out as the longest side of a triangle. */
    private final ConcurrentHashMap<Long, Boolean> spared = new ConcurrentHashMap<>();

    /**
     * The cell the city in cell {@code (cx, cz)} BUILDS its highway to eastward or southward: its {@link #partner},
     * unless that road is the longest side of a triangle of roads (7.10, {@code highways.prune}). Three cities each
     * linked to the other two need only two of the roads, and the third was the long way round drawn straight.
     * Every city stays joined to every city it was joined to: a road left out is the longest of a ring of three,
     * and the other two still join its ends (the longest road of any ring is never needed to hold a network
     * together).
     */
    int[] built(int cx, int cz, int dir) {
        int[] to = partner(cx, cz, dir);
        if (to == null || !prune)
            return to;
        long key = linkKey(cx, cz, dir);
        Boolean known = spared.get(key);
        if (known == null) {
            known = longestOfATriangle(cx, cz, dir, to);
            spared.putIfAbsent(key, known);
        }
        return known ? null : to;
    }

    /**
     * A triangle of roads has one city whose own two roads (east and south) are two of its sides, the third joining
     * the two cities they run to: partners are only ever east or south, so no three roads close a ring another way.
     * So the road from {@code a} to {@code b} is in a triangle either with a's other road, or with the two roads of a
     * city to the west or north of a that runs one to each of them.
     */
    private boolean longestOfATriangle(int cx, int cz, int dir, int[] b) {
        int[] a = { cx, cz };
        int[] c = partner(cx, cz, 1 - dir);
        if (c != null && joined(b, c) && longest(a, b, c))
            return true;
        for (int k = 1; k <= reach; k++)
            for (int side = -k; side <= k; side++)
                for (int way = 0; way < 2; way++) {
                    if (way == 0 && Math.abs(side) >= k)
                        continue;
                    int[] x = way == 0 ? new int[] { cx - k, cz - side } : new int[] { cx - side, cz - k };
                    if (site(x[0], x[1]) == null)
                        continue;
                    int[] east = partner(x[0], x[1], 0), south = partner(x[0], x[1], 1);
                    if (east != null && south != null && (same(east, a) && same(south, b) || same(east, b) && same(south, a))
                            && longest(a, b, x))
                        return true;
                }
        return false;
    }

    private static boolean same(int[] p, int[] q) {
        return p[0] == q[0] && p[1] == q[1];
    }

    /** Whether either of two cells' cities would run a road to the other. */
    private boolean joined(int[] p, int[] q) {
        for (int dir = 0; dir < 2; dir++) {
            int[] from = partner(p[0], p[1], dir), back = partner(q[0], q[1], dir);
            if (from != null && same(from, q) || back != null && same(back, p))
                return true;
        }
        return false;
    }

    /** Whether the side from a to b is the longest of the triangle a, b, c: by the cities' centres, never a draw. */
    private boolean longest(int[] a, int[] b, int[] c) {
        return longer(a, b, a, c) && longer(a, b, b, c);
    }

    private boolean longer(int[] p, int[] q, int[] r, int[] s) {
        long one = span(p, q), two = span(r, s);
        if (one != two)
            return one > two;
        // a draw (two pairs of cities exactly as far apart): by the cells, so each side of it answers the same
        long k1 = Math.min(linkKey(p[0], p[1], 0), linkKey(q[0], q[1], 0)), k2 = Math.min(linkKey(r[0], r[1], 0), linkKey(s[0], s[1], 0));
        if (k1 != k2)
            return k1 > k2;
        return Math.max(linkKey(p[0], p[1], 0), linkKey(q[0], q[1], 0)) > Math.max(linkKey(r[0], r[1], 0), linkKey(s[0], s[1], 0));
    }

    private long span(int[] p, int[] q) {
        CitySites.Site one = site(p[0], p[1]), two = site(q[0], q[1]);
        long dx = one.centreX() - two.centreX(), dz = one.centreZ() - two.centreZ();
        return dx * dx + dz * dz;
    }

    private int[] findPartner(int cx, int cz, int dir) {
        CitySites.Site here = site(cx, cz);
        if (here == null)
            return null;
        int nx = cx + (dir == 0 ? 1 : 0), nz = cz + (dir == 0 ? 0 : 1);
        if (site(nx, nz) != null)
            return new int[] { nx, nz };
        int[] best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int k = 1; k <= reach; k++)
            for (int side = -k; side <= k; side++) {
                if (dir == 0 && Math.abs(side) >= k)
                    continue; // eastward: dx > |dz|
                int ox = dir == 0 ? k : side, oz = dir == 0 ? side : k;
                if (ox == nx - cx && oz == nz - cz)
                    continue;
                CitySites.Site there = site(cx + ox, cz + oz);
                if (there == null)
                    continue;
                double distance = Math.hypot(there.centreX() - here.centreX(), there.centreZ() - here.centreZ());
                if (distance < bestDistance && clearBetween(here, there, cx, cz, cx + ox, cz + oz)) {
                    best = new int[] { cx + ox, cz + oz };
                    bestDistance = distance;
                }
            }
        return best;
    }

    /** Whether the straight line between two cities passes clear of every other city near it. */
    private boolean clearBetween(CitySites.Site a, CitySites.Site b, int acx, int acz, int bcx, int bcz) {
        double lx = b.centreX() - a.centreX(), lz = b.centreZ() - a.centreZ(), length2 = lx * lx + lz * lz;
        for (int x = Math.min(acx, bcx) - 1; x <= Math.max(acx, bcx) + 1; x++)
            for (int z = Math.min(acz, bcz) - 1; z <= Math.max(acz, bcz) + 1; z++) {
                CitySites.Site other = site(x, z);
                if (other == null || other.equals(a) || other.equals(b))
                    continue;
                double t = Math.max(0, Math.min(1, ((other.centreX() - a.centreX()) * lx + (other.centreZ() - a.centreZ()) * lz)
                        / Math.max(1, length2)));
                double d = Math.hypot(a.centreX() + t * lx - other.centreX(), a.centreZ() + t * lz - other.centreZ());
                if (d < other.radius() * 1.2 + maxHalf + SIDE + 32)
                    return false;
            }
        return true;
    }

    /**
     * Judge, side by side, every cell the links of this square of cells can ask for: the square, then around each
     * city found in it the cells its partner search reads (its cones, {@link #reach} out, and a cell round them for
     * the line check). So no cell is judged one at a time on the thread that first wanted a road while the rest wait.
     */
    private void prejudge(int cx0, int cz0, int cx1, int cz1) {
        long began = System.nanoTime();
        sites.judgeAll(cx0, cz0, cx1, cz1);
        List<int[]> cones = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++)
                if (site(cx, cz) != null)
                    cones.add(new int[] { cx - reach - 1, cz - reach - 1, cx + reach + 1, cz + reach + 1 });
        if (!cones.isEmpty())
            sites.judgeAll(cones);
        // A terrain source that is slow to answer (one that fetches its map, as Terrarium Expanded does the first
        // time) makes this the long wait of a world's first start: say so once, and what shortens it.
        long seconds = (System.nanoTime() - began) / 1_000_000_000L;
        if (seconds >= SLOW_PREJUDGE_SECONDS && SLOW_LOGGED.compareAndSet(false, true))
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                    "CityWorld: finding the cities that highways run between took {} s ({}). This world's terrain is slow "
                            + "to read; if it loads its map from the internet it is quicker once that is stored. A lower "
                            + "cities.highways.reach (1), or cities.highways.enabled false, reads far less of it.",
                    seconds, sites.costs());
    }

    /** The cities whose triangles' cells have been judged ({@link #prejudgeBuilt}). */
    private final java.util.Set<Long> pruneJudged = ConcurrentHashMap.newKeySet();

    /**
     * Judge, side by side, the cells that {@link #built} reads for these cities' roads: the partners of each one's
     * partners and of the cities to its west and north (their cones). Only for the cities whose roads are wanted
     * here: asked for every city a chunk can see, a new world judged two thirds as many cells again before its
     * first chunk.
     */
    private void prejudgeBuilt(List<int[]> cities) {
        if (!prune)
            return;
        List<int[]> more = new ArrayList<>();
        for (int[] city : cities) {
            int cx = city[0], cz = city[1];
            if (site(cx, cz) == null || !pruneJudged.add(linkKey(cx, cz, 0)))
                continue;
            for (int dir = 0; dir < 2; dir++) {
                int[] to = partner(cx, cz, dir);
                if (to != null)
                    more.add(new int[] { to[0] - reach - 1, to[1] - reach - 1, to[0] + reach + 1, to[1] + reach + 1 });
            }
            for (int k = 1; k <= reach; k++)
                for (int side = -k; side <= k; side++)
                    for (int way = 0; way < 2; way++) {
                        if (way == 0 && Math.abs(side) >= k)
                            continue;
                        int x = way == 0 ? cx - k : cx - side, z = way == 0 ? cz - side : cz - k;
                        if (site(x, z) != null)
                            more.add(new int[] { x - reach - 1, z - reach - 1, x + reach + 1, z + reach + 1 });
                    }
        }
        if (!more.isEmpty())
            sites.judgeAll(more);
    }

    /**
     * The cells these cities BUILD their roads to, east (index 0) and south (1), {@link #built}: their cells judged side
     * by side first. For the railways, which run beside the roads that are built and no others.
     */
    List<int[][]> builtFrom(List<int[]> cities) {
        prejudgeBuilt(cities);
        List<int[][]> out = new ArrayList<>(cities.size());
        for (int[] city : cities)
            out.add(new int[][] { built(city[0], city[1], 0), built(city[0], city[1], 1) });
        return out;
    }

    private static final long SLOW_PREJUDGE_SECONDS = 30;
    private static final java.util.concurrent.atomic.AtomicBoolean SLOW_LOGGED = new java.util.concurrent.atomic.AtomicBoolean();

    /** The cities a city's highways run to, out of its cell and into it. */
    private List<CitySites.Site> linkedTo(int cx, int cz) {
        List<CitySites.Site> found = new ArrayList<>();
        prejudge(cx - reach, cz - reach, cx + reach, cz + reach);
        if (prune) {
            // this city's own roads, and those of each city to the west or north that would run one here
            List<int[]> ask = new ArrayList<>();
            ask.add(new int[] { cx, cz });
            for (int k = 1; k <= reach; k++)
                for (int side = -k; side <= k; side++) {
                    if (Math.abs(side) < k) {
                        int[] p = partner(cx - k, cz - side, 0);
                        if (p != null && p[0] == cx && p[1] == cz)
                            ask.add(new int[] { cx - k, cz - side });
                    }
                    int[] q = partner(cx - side, cz - k, 1);
                    if (q != null && q[0] == cx && q[1] == cz)
                        ask.add(new int[] { cx - side, cz - k });
                }
            prejudgeBuilt(ask);
        }
        for (int dir = 0; dir < 2; dir++) {
            int[] p = built(cx, cz, dir);
            if (p != null)
                found.add(site(p[0], p[1]));
        }
        // a city to the west whose eastward road comes here (dx > |dz| from it), or to the north whose southward does
        for (int k = 1; k <= reach; k++)
            for (int side = -k; side <= k; side++) {
                // (the raw partner first: built() of a road that does not come here would judge cells nobody needs)
                if (Math.abs(side) < k) {
                    int[] p = partner(cx - k, cz - side, 0);
                    if (p != null && p[0] == cx && p[1] == cz && built(cx - k, cz - side, 0) != null)
                        found.add(site(cx - k, cz - side));
                }
                int[] q = partner(cx - side, cz - k, 1);
                if (q != null && q[0] == cx && q[1] == cz && built(cx - side, cz - k, 1) != null)
                    found.add(site(cx - side, cz - k));
            }
        return found;
    }

    /**
     * Every link whose box reaches into this square of blocks. A link runs from a cell to its {@link #partner}, at
     * most {@link #reach} cells east or south (or either side of south), and its route stays within {@link #OFFSETS}
     * offsets of the line between them, so only the links of the cells that near the square need asking — and only
     * those whose rough box (from the two sites alone, before any height is read) reaches it are planned.
     */
    public List<Link> linksTouching(int x0, int z0, int x1, int z1) {
        List<Link> found = new ArrayList<>();
        int cell = sites.cell();
        // a link's far end may be `reach` cells off, and its pad (a site is only `margin` from its cell's edge, less
        // than the pad) one more
        int cx0 = Math.floorDiv(x0, cell) - reach - 1, cx1 = Math.floorDiv(x1, cell) + reach + 1;
        int cz0 = Math.floorDiv(z0, cell) - reach - 1, cz1 = Math.floorDiv(z1, cell) + reach;
        prejudge(cx0, cz0, cx1, cz1);
        List<Object[]> wanted = new ArrayList<>();
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++) {
                CitySites.Site here = site(cx, cz);
                if (here == null)
                    continue;
                for (int dir = 0; dir < 2; dir++) {
                    int[] p = partner(cx, cz, dir);
                    if (p == null)
                        continue;
                    CitySites.Site there = site(p[0], p[1]);
                    // the route swings up to OFFSETS offsets off the line between the GATES, and a gate stands up to
                    // the radius across from its centre, on a road line (half a chunk more); a box from the centres
                    // alone left a chunk asking nothing and a road ending at its edge
                    int pad = OFFSETS * OFFSET + maxHalf + SIDE + RUN_OUT + 64 + Math.max(here.radius(), there.radius());
                    int bx0 = Math.min(here.centreX(), there.centreX()) - pad, bx1 = Math.max(here.centreX(), there.centreX()) + pad;
                    int bz0 = Math.min(here.centreZ(), there.centreZ()) - pad, bz1 = Math.max(here.centreZ(), there.centreZ()) + pad;
                    if (x1 < bx0 || x0 > bx1 || z1 < bz0 || z0 > bz1)
                        continue;
                    wanted.add(new Object[] { cx, cz, dir, here, there });
                }
            }
        // of the roads that could reach here, the ones that are built (7.10: not a triangle's longest side); asked only
        // of these, so only their cities' triangles are worked out
        if (prune && !wanted.isEmpty()) {
            List<int[]> ask = new ArrayList<>();
            for (Object[] w : wanted)
                ask.add(new int[] { (int) w[0], (int) w[1] });
            prejudgeBuilt(ask);
            wanted.removeIf(w -> built((int) w[0], (int) w[1], (int) w[2]) == null);
        }
        // First plan every link nobody has started, this thread taking each in turn; then wait for the ones others are
        // planning. Taken in order and waited on one by one, a chunk wanting five links waited out the first while
        // every other worker did too, then queued behind the second: the owner's spawn area at the smallest spacing
        // planned its fourteen links one at a time.
        for (Object[] w : wanted)
            if (!links.containsKey(linkKey((int) w[0], (int) w[1], (int) w[2])))
                link((int) w[0], (int) w[1], (int) w[2], (CitySites.Site) w[3], (CitySites.Site) w[4]);
        for (Object[] w : wanted) {
            Link link = link((int) w[0], (int) w[1], (int) w[2], (CitySites.Site) w[3], (CitySites.Site) w[4]);
            if (link != null && link.touches(x0, z0, x1, z1))
                found.add(link);
        }
        return found;
    }

    private static long linkKey(int cx, int cz, int dir) {
        return ((long) cx << 33) ^ ((long) cz << 1) ^ dir;
    }

    /**
     * Whether a highway's deck, kerbs and the slopes beside them come within {@code margin} blocks of this square of
     * blocks: a village street laid across one turns its pavement to a dirt path, and a house stands on it.
     */
    public boolean crosses(int x0, int z0, int x1, int z1, int margin) {
        int reach = maxHalf + SIDE + 1 + margin;
        for (Link link : linksTouching(x0 - reach, z0 - reach, x1 + reach, z1 + reach)) {
            double[] xs = link.x(), zs = link.z();
            for (int i = 0; i < xs.length; i++)
                if (xs[i] >= x0 - reach && xs[i] <= x1 + 1 + reach && zs[i] >= z0 - reach && zs[i] <= z1 + 1 + reach)
                    return true;
        }
        return false;
    }

    /** Every link out of the cells in this square of cells, planned: for the survey. */
    public List<Link> linksOfCells(int cx0, int cz0, int cx1, int cz1) {
        List<Link> found = new ArrayList<>();
        int cell = sites.cell();
        if (prune) {
            List<int[]> ask = new ArrayList<>();
            for (int cx = cx0; cx <= cx1; cx++)
                for (int cz = cz0; cz <= cz1; cz++)
                    ask.add(new int[] { cx, cz });
            prejudgeBuilt(ask);
        }
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++) {
                CitySites.Site here = site(cx, cz);
                if (here == null)
                    continue;
                for (int dir = 0; dir < 2; dir++) {
                    int[] p = built(cx, cz, dir);
                    if (p == null)
                        continue;
                    CitySites.Site there = site(p[0], p[1]);
                    Link link = link(cx, cz, dir, here, there);
                    if (link != null)
                        found.add(link);
                }
            }
        return found;
    }

    private Link link(int cx, int cz, int dir, CitySites.Site here, CitySites.Site there) {
        long key = linkKey(cx, cz, dir);
        // one thread plans a link and the rest wait for it (every chunk along a new road asks at once); planned outside
        // any map lock, waited through Waiting.join (never a bare join on a worker)
        var mine = new java.util.concurrent.CompletableFuture<java.util.Optional<Link>>();
        var known = links.putIfAbsent(key, mine);
        if (known != null)
            return Waiting.join(known).orElse(null);
        try {
            Link planned = plan(here, there);
            mine.complete(java.util.Optional.ofNullable(planned));
            return planned;
        } catch (RuntimeException e) {
            // not remembered: a one-off failure must not leave this session's chunks roadless and a restart's paved
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CityWorld: highway {},{} dir {} FAILED", cx, cz, dir, e);
            links.remove(key, mine);
            mine.complete(java.util.Optional.empty());
            return null;
        }
    }

    // --- planning -------------------------------------------------------------------------------------------

    /**
     * Where a link leaves a city: the end of one of its streets, the unit direction it runs out in, and how far it runs
     * straight before the route may turn (through the city's open edge, then {@link #RUN_OUT} more).
     */
    private record Gate(double x, double z, double dx, double dz, double run) {
    }

    /** How far across from a city's centre a gate may be, as a share of its radius. */
    private static final double GATE_REACH = 0.8;

    /**
     * Each site's gate toward each city it is linked to, worked out once from the sites alone ({@link #gate}).
     */
    private final java.util.concurrent.ConcurrentHashMap<List<Integer>, Gate> gates = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The sides of a chunk a highway leaves from: bits {@link #EXIT_NORTH}, {@link #EXIT_EAST}, {@link #EXIT_SOUTH},
     * {@link #EXIT_WEST}; 0 for most. A street chunk with one carries its road on to that edge and signs it, where it
     * would have ended in a kerb and a DEAD END. From the gates alone (the city plan, no heights), so drawing a city's
     * street never waits on a route being planned.
     */
    public int exitsAt(int chunkX, int chunkZ) {
        CitySites.Site site = sites.influencing(chunkX, chunkZ);
        if (site == null || !sites.isCityChunk(chunkX, chunkZ))
            return 0;
        int cell = sites.cell();
        int cx = Math.floorDiv(site.centreX(), cell), cz = Math.floorDiv(site.centreZ(), cell);
        int bits = 0;
        for (CitySites.Site there : linkedTo(cx, cz)) {
            if (!reaches(site, there))
                continue; // it ends at a bigger road before it gets here (8.0): no street is run out to meet it
            Gate g = gateOf(site, there);
            int gx = Math.floorDiv((int) Math.floor(g.x - g.dx * 8), 16), gz = Math.floorDiv((int) Math.floor(g.z - g.dz * 8), 16);
            if (gx == chunkX && gz == chunkZ)
                bits |= g.dx > 0 ? EXIT_EAST : g.dx < 0 ? EXIT_WEST : g.dz > 0 ? EXIT_SOUTH : EXIT_NORTH;
        }
        return bits;
    }

    public static final int EXIT_NORTH = 1, EXIT_EAST = 2, EXIT_SOUTH = 4, EXIT_WEST = 8;

    /**
     * Whether a highway's street runs through this chunk of city ground: on the row of one of its city's gates, from
     * the city's centre line out to the gate ({@link #gate}). The city's planner paves these whatever the district
     * would have put there (a stretch left out, a farm, a house): the gate is decided from the sites alone and the
     * city conforms to it. From the gates alone (no plan, no heights), so planning a platmap never waits on a route.
     */
    public boolean exitRoadAt(int chunkX, int chunkZ) {
        CitySites.Site site = sites.influencing(chunkX, chunkZ);
        if (site == null || !sites.isCityChunk(chunkX, chunkZ))
            return false;
        int cell = sites.cell();
        int cx = Math.floorDiv(site.centreX(), cell), cz = Math.floorDiv(site.centreZ(), cell);
        for (CitySites.Site there : linkedTo(cx, cz)) {
            if (!reaches(site, there))
                continue; // it ends at a bigger road before it gets here (8.0): no street is run out to meet it
            Gate g = gateOf(site, there);
            int gx = Math.floorDiv((int) Math.floor(g.x - g.dx * 8), 16), gz = Math.floorDiv((int) Math.floor(g.z - g.dz * 8), 16);
            if (g.dz == 0) {
                int start = streetStart(Math.floorDiv(site.centreX(), 16), (int) g.dx);
                if (chunkZ == gz && chunkX >= Math.min(start, gx) && chunkX <= Math.max(start, gx))
                    return true;
            } else {
                int start = streetStart(Math.floorDiv(site.centreZ(), 16), (int) g.dz);
                if (chunkX == gx && chunkZ >= Math.min(start, gz) && chunkZ <= Math.max(start, gz))
                    return true;
            }
        }
        return false;
    }

    /**
     * A world made with 7.10 or later: a gate is found from outside the city inwards, and its street is paved on past
     * the city's centre line to the next line of streets. A city's edge wanders, and on a row near its rim the walk
     * out from the centre line met open ground at once: the gate stood short of the city, the highway then ran through
     * the city's last chunks, whose own street was drawn across it (owner, 2026-12-17: "highway road cut by farm
     * track"). And a street that stopped at the centre line could stop a chunk short of the streets it was to join
     * (his "bridge just ending": the next chunk was the city's river).
     */
    private final boolean gatesFromOutside;

    /**
     * Where a gate's street begins: the city's centre line, or (7.10) the line of streets next past it, away from the
     * gate, so the street always reaches a crossing.
     */
    private int streetStart(int centre, int outward) {
        if (!gatesFromOutside)
            return centre;
        int line = nearestRoadLine(centre);
        return (line - centre) * outward < 0 ? line : centre;
    }

    /** A site's gate toward another, worked out once (outside any map lock: it reads the city's plan). */
    private Gate gateOf(CitySites.Site site, CitySites.Site toward) {
        List<Integer> key = List.of(site.centreX(), site.centreZ(), toward.centreX(), toward.centreZ());
        Gate known = gates.get(key);
        if (known != null)
            return known;
        Gate made = gate(site, toward);
        Gate raced = gates.putIfAbsent(key, made);
        return raced != null ? raced : made;
    }

    /**
     * The gate on {@code site}'s side facing {@code toward}, from the sites alone: the road line (chunk index 2 or 7,
     * where a city may run a street) nearest where the straight line between the centres leaves the disc, within
     * {@link #GATE_REACH} of the centre; out from the centre along it to the last chunk of city ground before the
     * first that is not. The gate is that chunk's outer edge, and the highway runs straight out {@link #RUN_OUT} more.
     * <p>No plan is read. The city's planner paves that street from its centre line to the gate whatever the district
     * would have put there ({@link #exitRoadAt}), so a highway always leaves by a street. Before, the gate searched
     * the city's PLAN for a street with open ground beyond it, and planning the far city for that (its rim platmaps
     * judge the cells around them with exact vanilla heights) held a world's spawn area for a minute (the owner's
     * 1.20.1 world: 94 s against 29 s with highways off, at default settings).
     */
    private Gate gate(CitySites.Site site, CitySites.Site toward) {
        double dx = toward.centreX() - site.centreX(), dz = toward.centreZ() - site.centreZ();
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        int sign = alongX ? (dx >= 0 ? 1 : -1) : (dz >= 0 ? 1 : -1);
        double length = Math.hypot(dx, dz);
        // where the line leaves the disc, across the run of the road rows
        double across = alongX ? site.centreZ() + dz / length * site.radius() : site.centreX() + dx / length * site.radius();
        double centreAcross = alongX ? site.centreZ() : site.centreX();
        double limit = site.radius() * GATE_REACH;
        across = Math.max(centreAcross - limit, Math.min(centreAcross + limit, across));
        int start = Math.floorDiv(alongX ? site.centreX() : site.centreZ(), 16);
        int row = nearestRoadLine(Math.floorDiv((int) Math.round(across), 16));
        // walk out from the centre along the row to the first chunk that is not city ground
        int c = start;
        for (int i = 0; i < 64; i++) {
            boolean city = alongX ? sites.isCityChunk(c, row) : sites.isCityChunk(row, c);
            if (!city && i > 0)
                break;
            c += sign;
        }
        if (gatesFromOutside) {
            // from outside the city inwards: the chunk past the LAST city ground on the row (the walk above stays
            // where the row holds none)
            int far = site.reach() / 16 + 2;
            for (int k = start + sign * far, i = 0; i <= far; i++, k -= sign)
                if (alongX ? sites.isCityChunk(k, row) : sites.isCityChunk(row, k)) {
                    c = k + sign;
                    break;
                }
        }
        // the boundary between the last city chunk and the first that is not
        double edge = sign > 0 ? c * 16.0 : (c + 1) * 16.0;
        double rowCentre = row * 16.0 + 8.0;
        return alongX ? new Gate(edge, rowCentre, sign, 0, RUN_OUT) : new Gate(rowCentre, edge, 0, sign, RUN_OUT);
    }

    /** The road line (chunk index 2 or 7 within its platmap) nearest this chunk index. */
    static int nearestRoadLine(int chunk) {
        int base = Math.floorDiv(chunk - 2, 5) * 5 + 2;
        return chunk - base <= 2 ? base : base + 5;
    }

    /**
     * Make a band one a line no steeper than {@code perStep} can run in: its floor raised to the least such slope
     * over it, its roof lowered to the greatest under it, and where the two then cross (the band itself is steeper
     * than that, both ways) both set halfway between, which is such a slope too.
     */
    public static void slopes(double[] lo, double[] hi, double perStep) {
        int n = lo.length;
        for (int i = 1; i < n; i++) {
            lo[i] = Math.max(lo[i], lo[i - 1] - perStep);
            hi[i] = Math.min(hi[i], hi[i - 1] + perStep);
        }
        for (int i = n - 2; i >= 0; i--) {
            lo[i] = Math.max(lo[i], lo[i + 1] - perStep);
            hi[i] = Math.min(hi[i], hi[i + 1] + perStep);
        }
        for (int i = 0; i < n; i++)
            if (lo[i] > hi[i])
                lo[i] = hi[i] = (lo[i] + hi[i]) / 2;
    }

    /**
     * The taut string: the shortest line from {@code lo[0]} to {@code lo[n - 1]} that stays between {@code lo} and
     * {@code hi} at every sample: straight wherever the band lets it be, bending only round a point of the band.
     * It is no steeper than the band's own edges ({@link #slopes}), and a road laid on it has the fewest changes of
     * climb the band allows. The funnel walk: from the last corner, the steepest line the floor allows and the
     * least steep the roof allows are narrowed sample by sample, and when a new point of one edge lies beyond the
     * other, that other edge's point is the next corner.
     */
    public static double[] taut(double[] lo, double[] hi) {
        int n = lo.length;
        double[] out = new double[n];
        if (n == 0)
            return out;
        int[] cornerAt = new int[n + 1];
        double[] cornerY = new double[n + 1];
        int corners = 0;
        int apex = 0, roofAt = 0, floorAt = 0;
        double apexY = lo[0], roofY = apexY, floorY = apexY;
        cornerAt[corners] = 0;
        cornerY[corners++] = apexY;
        for (int i = 1; i < n; i++) {
            double floor = lo[i], roof = i == n - 1 ? lo[i] : hi[i];
            if (floorAt == apex || above(apex, apexY, floorAt, floorY, i, floor) >= 0) {
                if (roofAt == apex || above(apex, apexY, roofAt, roofY, i, floor) <= 0) {
                    floorAt = i;
                    floorY = floor;
                } else {
                    // the floor has come up over the roof's line: the roof's point is a corner
                    cornerAt[corners] = roofAt;
                    cornerY[corners++] = roofY;
                    apex = roofAt;
                    apexY = roofY;
                    floorAt = apex;
                    floorY = apexY;
                    i = apex;
                    continue;
                }
            }
            if (roofAt == apex || above(apex, apexY, roofAt, roofY, i, roof) <= 0) {
                if (floorAt == apex || above(apex, apexY, floorAt, floorY, i, roof) >= 0) {
                    roofAt = i;
                    roofY = roof;
                } else {
                    cornerAt[corners] = floorAt;
                    cornerY[corners++] = floorY;
                    apex = floorAt;
                    apexY = floorY;
                    roofAt = apex;
                    roofY = apexY;
                    i = apex;
                    continue;
                }
            }
        }
        cornerAt[corners] = n - 1;
        cornerY[corners++] = lo[n - 1];
        for (int c = 0; c + 1 < corners; c++) {
            int from = cornerAt[c], to = cornerAt[c + 1];
            for (int i = from; i <= to; i++)
                out[i] = to == from ? cornerY[c] : cornerY[c] + (cornerY[c + 1] - cornerY[c]) * (i - from) / (double) (to - from);
        }
        return out;
    }

    /** Over 0 where the point {@code (c, cy)} lies above the line from {@code a} through {@code b}, to its right. */
    private static double above(int a, double ay, int b, double by, int c, double cy) {
        return (double) (b - a) * (cy - ay) - (double) (c - a) * (by - ay);
    }

    private Link plan(CitySites.Site a, CitySites.Site b) {
        long started = System.nanoTime();
        double[][] line = lineOf(a, b);
        int n = line.length;
        double[] gates = { line[0][0], line[0][1], line[n - 1][0], line[n - 1][1] };
        Cut ca = cutOf(a, b, a), cb = cutOf(a, b, b);
        Near intoA = ca == null ? null : joined(ca), intoB = cb == null ? null : joined(cb);
        if (intoA == null)
            ca = null;
        if (intoB == null)
            cb = null;
        if (ca == null && cb == null)
            return finish(a, b, line, started, a.level(), b.level(), null, null, gates);
        // the road as it is built: out of the junction at a's end, along its own line, into the junction at b's
        List<double[]> built = new ArrayList<>();
        if (ca != null)
            for (int i = ca.stub.length - 1; i >= 0; i--)
                built.add(ca.stub[i]);
        for (int i = ca == null ? 0 : ca.keep; i <= (cb == null ? n - 1 : n - 1 - cb.keep); i++)
            built.add(line[i]);
        if (cb != null)
            built.addAll(java.util.Arrays.asList(cb.stub));
        return finish(a, b, built.toArray(new double[0][]), started, intoA != null ? intoA.height() : a.level(),
                intoB != null ? intoB.height() : b.level(), intoA != null ? intoA.kind() : null,
                intoB != null ? intoB.kind() : null, gates);
    }

    /** A road's line between its two gates, before any height is read: a sample every {@link #STEP} blocks. */
    private final ConcurrentHashMap<List<Integer>, double[][]> lines = new ConcurrentHashMap<>();

    private static List<Integer> pairKey(CitySites.Site a, CitySites.Site b) {
        return List.of(a.centreX(), a.centreZ(), b.centreX(), b.centreZ());
    }

    private double[][] lineOf(CitySites.Site a, CitySites.Site b) {
        List<Integer> key = pairKey(a, b);
        double[][] known = lines.get(key);
        if (known != null)
            return known;
        Gate ga = gateOf(a, b), gb = gateOf(b, a);
        List<double[]> dense = straightRuns ? straightRoute(a, b, ga, gb) : route(a, b, ga, gb);
        double[][] line = resample(dense, STEP);
        // A straight run's points are the same number to the last bit (7.8). A run along the compass lies on a
        // chunk's middle line, where a column at the deck's edge is exactly as far out as the deck is wide: with
        // the points a rounding error apart, that column was in the deck at one sample and out of it at the next,
        // and the kerb stepped a block in and out all along the road (owner, 2026-12-18: "still a bit jiggly").
        if (straightRuns)
            for (double[] p : line) {
                p[0] = Math.rint(p[0] * 64) / 64;
                p[1] = Math.rint(p[1] * 64) / 64;
            }
        double[][] raced = lines.putIfAbsent(key, line);
        return raced != null ? raced : line;
    }

    // --- roads that meet on their way into a city ------------------------------------------------------------

    /**
     * How near a bigger road's edge a road comes before it turns in to join it; the least of a road that must be
     * left for it to be cut at all, the least taken off it, and how far from either end of the bigger road a
     * junction may be (blocks): nearer its gate than that the two roads are simply at the city.
     */
    static final int MERGE_ROOM = 24, MERGE_LEAVES = 96, MERGE_TAKES = 64, MERGE_CLEAR = 96;

    /**
     * Where a road ends short of one of its cities, at a bigger road going there: the samples of its line (counted
     * OUT from that city) from {@code keep} on are built, then {@code stub} takes it from sample {@code keep} to the
     * other road's edge ({@code stub}'s last point) — which belongs to {@code into}, at ({@code atX}, {@code atZ})
     * on its centreline.
     */
    private record Cut(int keep, double[][] stub, CitySites.Site intoA, CitySites.Site intoB, double atX, double atZ) {
    }

    private final ConcurrentHashMap<List<Integer>, java.util.Map<List<Integer>, Cut>> cutsByCity = new ConcurrentHashMap<>();

    /** One of a city's roads, its line turned to run out from the city. */
    private record Spoke(CitySites.Site a, CitySites.Site b, double[][] out, int half) {
    }

    /**
     * The roads of a city that end short of it (8.0, {@code highways.merge}), by {@link #pairKey}. Two roads into
     * one city from much the same way each ran to its own gate: side by side for half a kilometre at different
     * heights, a column going to whichever was nearer, and one across the other where their gates lay the other
     * way round (owner, 2026-12-21: "crossings that clash"). Now the roads of a city are taken widest first, then
     * shortest: each is followed in from its far end, and where it first comes within {@link #MERGE_ROOM} of the
     * edge of a road taken before it, it turns in and ends at that road's kerb, a junction, and the bigger road
     * carries its traffic the rest of the way.
     * <p>From the lines alone (no height is read), so a city's street can ask whether its gate is still a gate
     * ({@link #exitsAt}) without a road being planned; and from this city's roads alone, so every chunk agrees.
     */
    private java.util.Map<List<Integer>, Cut> cuts(CitySites.Site city) {
        List<Integer> key = List.of(city.centreX(), city.centreZ());
        java.util.Map<List<Integer>, Cut> known = cutsByCity.get(key);
        if (known != null)
            return known;
        int cell = sites.cell();
        List<CitySites.Site[]> pairs = linksAt(Math.floorDiv(city.centreX(), cell), Math.floorDiv(city.centreZ(), cell));
        java.util.Map<List<Integer>, Cut> made = new java.util.HashMap<>();
        if (pairs.size() > 1) {
            List<Spoke> spokes = new ArrayList<>();
            for (CitySites.Site[] pair : pairs) {
                double[][] line = lineOf(pair[0], pair[1]);
                double[][] out = line;
                if (pair[1].equals(city)) {
                    out = new double[line.length][];
                    for (int i = 0; i < line.length; i++)
                        out[i] = line[line.length - 1 - i];
                }
                spokes.add(new Spoke(pair[0], pair[1], out, halfBetween(pair[0], pair[1])));
            }
            spokes.sort(java.util.Comparator.<Spoke>comparingInt(k -> -k.half).thenComparingInt(k -> k.out.length)
                    .thenComparingInt(k -> k.a.centreX()).thenComparingInt(k -> k.a.centreZ())
                    .thenComparingInt(k -> k.b.centreX()).thenComparingInt(k -> k.b.centreZ()));
            List<Spoke> taken = new ArrayList<>();
            List<Integer> takenFrom = new ArrayList<>();
            for (Spoke spoke : spokes) {
                Cut cut = meets(spoke, taken, takenFrom);
                if (cut != null)
                    made.put(pairKey(spoke.a, spoke.b), cut);
                taken.add(spoke);
                takenFrom.add(cut == null ? 0 : cut.keep);
            }
        }
        java.util.Map<List<Integer>, Cut> raced = cutsByCity.putIfAbsent(key, made);
        return raced != null ? raced : made;
    }

    /** Where {@code spoke}, followed in from its far end, first meets one of the roads {@code taken} before it. */
    private Cut meets(Spoke spoke, List<Spoke> taken, List<Integer> takenFrom) {
        double[][] mine = spoke.out;
        int n = mine.length, leaves = MERGE_LEAVES / STEP, takes = MERGE_TAKES / STEP, clear = MERGE_CLEAR / STEP;
        for (int i = n - 1 - leaves; i >= takes; i--) {
            Spoke best = null;
            int bestAt = -1, bestFrom = 0;
            double bestGap = Double.MAX_VALUE;
            for (int t = 0; t < taken.size(); t++) {
                Spoke other = taken.get(t);
                double[][] theirs = other.out;
                double room = spoke.half + other.half + 1 + MERGE_ROOM;
                for (int j = Math.max(takenFrom.get(t), clear); j < theirs.length - clear; j++) {
                    double dx = mine[i][0] - theirs[j][0], dz = mine[i][1] - theirs[j][1];
                    if (Math.abs(dx) > room || Math.abs(dz) > room)
                        continue;
                    double gap = Math.hypot(dx, dz) - spoke.half - other.half;
                    if (gap < MERGE_ROOM + 1 && gap < bestGap) {
                        best = other;
                        bestAt = j;
                        bestFrom = takenFrom.get(t);
                        bestGap = gap;
                    }
                }
            }
            if (best == null)
                continue;
            // turned in: the further along the other road the nearer it was running beside it, so the turn is one
            // sweep and the road arrives square to the kerb it ends at
            double[][] theirs = best.out;
            double[] heading = unit(mine[i - 1], mine[i]);
            double[] along = unit(theirs[Math.max(0, bestAt - 1)], theirs[Math.min(theirs.length - 1, bestAt + 1)]);
            double beside = Math.max(0, heading[0] * along[0] + heading[1] * along[1]);
            int at = Math.max(Math.max(Math.max(1, clear / 2), bestFrom), bestAt - (int) Math.round(beside * MERGE_ROOM / STEP));
            along = unit(theirs[at - 1], theirs[Math.min(theirs.length - 1, at + 1)]);
            double[] centre = theirs[at];
            double side = along[0] * (mine[i][1] - centre[1]) - along[1] * (mine[i][0] - centre[0]) >= 0 ? 1 : -1;
            double[] out = { -along[1] * side, along[0] * side };
            double[] kerb = { centre[0] + out[0] * (best.half + 0.5), centre[1] + out[1] * (best.half + 0.5) };
            List<double[]> curve = new ArrayList<>();
            cubic(curve, mine[i], heading, kerb, new double[] { -out[0], -out[1] });
            curve.add(kerb);
            double[][] stub = resample(curve, STEP);
            // (the road's own sample is the built line's; the curve goes on from it, and ends on the kerb itself)
            List<double[]> tail = new ArrayList<>(java.util.Arrays.asList(stub).subList(1, stub.length));
            if (tail.isEmpty() || Math.hypot(tail.get(tail.size() - 1)[0] - kerb[0], tail.get(tail.size() - 1)[1] - kerb[1]) > 1e-6)
                tail.add(kerb);
            return new Cut(i, tail.toArray(new double[0][]), best.a, best.b, centre[0], centre[1]);
        }
        return null;
    }

    /** The road a cut joins, where it joins it: its deck's height and kind there. Null if it is not built there. */
    private Near joined(Cut cut) {
        int cell = sites.cell();
        int cx = Math.floorDiv(cut.intoA.centreX(), cell), cz = Math.floorDiv(cut.intoA.centreZ(), cell);
        for (int dir = 0; dir < 2; dir++) {
            int[] to = built(cx, cz, dir);
            if (to == null || !cut.intoB.equals(site(to[0], to[1])))
                continue;
            Link into = link(cx, cz, dir, cut.intoA, cut.intoB);
            return into == null ? null : nearest(List.of(into), cut.atX, cut.atZ, 4);
        }
        return null;
    }

    /**
     * The cut at {@code end}'s end of the road from {@code a} to {@code b}, or null: from the lines alone, so the
     * city's street ({@link #reaches}) and the road's plan agree. A road cut at both ends until little is left of it
     * between is not cut at all.
     */
    private Cut cutOf(CitySites.Site a, CitySites.Site b, CitySites.Site end) {
        if (!merges)
            return null;
        List<Integer> key = pairKey(a, b);
        Cut ca = cuts(a).get(key), cb = cuts(b).get(key);
        if (ca != null && cb != null && ca.keep + cb.keep >= lineOf(a, b).length - 1 - MERGE_LEAVES / STEP)
            return null;
        return end.equals(a) ? ca : cb;
    }

    /** Whether a road still comes to this city's gate: false where it ends at a bigger road on its way in (8.0). */
    private boolean reaches(CitySites.Site city, CitySites.Site other) {
        if (!merges)
            return true;
        for (CitySites.Site[] pair : linksAt(Math.floorDiv(city.centreX(), sites.cell()), Math.floorDiv(city.centreZ(), sites.cell())))
            if (pair[0].equals(other) || pair[1].equals(other))
                return cutOf(pair[0], pair[1], city) == null;
        return true;
    }

    /** A city's roads, each as {from, to}: the city that plans it first. */
    private List<CitySites.Site[]> linksAt(int cx, int cz) {
        List<CitySites.Site[]> found = new ArrayList<>();
        CitySites.Site here = site(cx, cz);
        for (CitySites.Site there : linkedTo(cx, cz)) {
            boolean mine = false;
            for (int dir = 0; dir < 2 && !mine; dir++) {
                int[] p = built(cx, cz, dir);
                mine = p != null && there.equals(site(p[0], p[1]));
            }
            found.add(mine ? new CitySites.Site[] { here, there } : new CitySites.Site[] { there, here });
        }
        return found;
    }

    /** Whether a road is laid on straight runs and 45-degree runs (7.8): {@link #straightRoute}. */
    private final boolean straightRuns;

    /**
     * The line between two gates in a world made with 7.8 or later. {@link #route} sets its waypoints out along the
     * straight line from one city to the other, which lies at whatever angle the two cities happen to: a road a few
     * degrees off east ran for a kilometre with its kerbs stepping a block sideways every twenty (owner, 2026-12-18:
     * "ALMOST straight - but has these tiny 1 block wiggles"). Here the waypoints are set out along a line of runs
     * that blocks draw cleanly: along the compass where the two cities are furthest apart, and at 45 degrees for the
     * rest, the diagonal between two halves of the straight where the road leaves and arrives along it. A waypoint
     * still moves sideways to go round a hill; a stretch whose waypoints do not move is exactly straight, and the
     * whole sideways move is made between the two waypoints that differ.
     */
    private List<double[]> straightRoute(CitySites.Site a, CitySites.Site b, Gate ga, Gate gb) {
        double[] endA = { ga.x + ga.dx * ga.run, ga.z + ga.dz * ga.run }, endB = { gb.x + gb.dx * gb.run, gb.z + gb.dz * gb.run };
        double lx = endB[0] - endA[0], lz = endB[1] - endA[1];
        double sx = lx < 0 ? -1 : 1, sz = lz < 0 ? -1 : 1;
        double slant = Math.min(Math.abs(lx), Math.abs(lz)), along = Math.abs(Math.abs(lx) - Math.abs(lz));
        double[] axis = Math.abs(lx) >= Math.abs(lz) ? new double[] { sx, 0 } : new double[] { 0, sz };
        double half = Math.sqrt(0.5);
        boolean leaves = ga.dx * axis[0] + ga.dz * axis[1] > 0.9, arrives = -(gb.dx * axis[0] + gb.dz * axis[1]) > 0.9;
        double first = leaves == arrives ? along / 2 : leaves ? along : 0;
        // the runs: {from x, from z, heading x, heading z, length}
        List<double[]> runs = new ArrayList<>();
        double x = endA[0], z = endA[1];
        double[][] wanted = { { axis[0], axis[1], first }, { sx * half, sz * half, slant / half }, { axis[0], axis[1], along - first } };
        double total = 0;
        for (double[] run : wanted)
            if (run[2] >= 0.5) {
                runs.add(new double[] { x, z, run[0], run[1], run[2] });
                x += run[0] * run[2];
                z += run[1] * run[2];
                total += run[2];
            }
        if (runs.isEmpty())
            return route(a, b, ga, gb);
        int segments = Math.max(1, (int) Math.round(total / WAYPOINT));
        int states = 2 * OFFSETS + 1;
        // each waypoint on the runs, and the heading there: the runs' own, but for one within TURN of a corner
        double[][] base = new double[segments + 1][], heading = new double[segments + 1][];
        for (int i = 0; i <= segments; i++) {
            double at = total * i / segments;
            base[i] = i == 0 ? endA : i == segments ? endB : onRuns(runs, at);
            heading[i] = unit(onRuns(runs, Math.min(total, at + TURN)), onRuns(runs, Math.max(0, at - TURN)));
        }

        // the cheapest offsets: Viterbi over (previous offset, this offset), as route() does
        double[][][] cost = new double[segments + 1][states][states];
        int[][][] from = new int[segments + 1][states][states];
        for (double[][] plane : cost)
            for (double[] row : plane)
                java.util.Arrays.fill(row, Double.MAX_VALUE);
        for (int k = 0; k < states; k++) {
            int ok = k - OFFSETS;
            if (segments > 1 || ok == 0)
                cost[1][OFFSETS][k] = runCost(a, b, base, heading, 0, 0, 1, ok, segments);
        }
        for (int i = 2; i <= segments; i++)
            for (int p = 0; p < states; p++)
                for (int k = 0; k < states; k++) {
                    if (i == segments && k != OFFSETS)
                        continue;
                    double here = runCost(a, b, base, heading, i - 1, p - OFFSETS, i, k - OFFSETS, segments);
                    for (int pp = 0; pp < states; pp++) {
                        double before = cost[i - 1][pp][p];
                        if (before == Double.MAX_VALUE)
                            continue;
                        double total2 = before + here + Math.abs((k - p) - (p - pp)) * TURN_COST;
                        if (total2 < cost[i][p][k]) {
                            cost[i][p][k] = total2;
                            from[i][p][k] = pp;
                        }
                    }
                }
        int bestP = OFFSETS;
        double best = Double.MAX_VALUE;
        for (int p = 0; p < states; p++)
            if (cost[segments][p][OFFSETS] < best) {
                best = cost[segments][p][OFFSETS];
                bestP = p;
            }
        int[] offset = new int[segments + 1];
        int k = OFFSETS, p = bestP;
        for (int i = segments; i >= 1; i--) {
            offset[i] = k - OFFSETS;
            int pp = from[i][p][k];
            k = p;
            p = pp;
        }
        offset[0] = 0;

        List<double[]> stops = new ArrayList<>();
        for (int i = 0; i <= segments; i++)
            stops.add(new double[] { base[i][0] - heading[i][1] * offset[i] * OFFSET, base[i][1] + heading[i][0] * offset[i] * OFFSET });
        List<double[]> dense = new ArrayList<>();
        straight(dense, new double[] { ga.x, ga.z }, stops.get(0));
        double[] leaving = { ga.dx, ga.dz };
        for (int i = 0; i < segments; i++) {
            double[] arriving;
            if (i == segments - 1)
                arriving = new double[] { -gb.dx, -gb.dz };
            else if ((offset[i + 1] - offset[i]) * (offset[i + 2] - offset[i + 1]) > 0)
                arriving = unit(stops.get(i + 2), stops.get(i)); // moving the same way through it: on through
            else
                arriving = heading[i + 1];
            cubic(dense, stops.get(i), leaving, stops.get(i + 1), arriving);
            leaving = arriving;
        }
        straight(dense, stops.get(segments), new double[] { gb.x, gb.z });
        dense.add(new double[] { gb.x, gb.z });
        return dense;
    }

    /** How far either side of a waypoint its heading is read from the runs: a corner nearer than this turns it. */
    private static final double TURN = 48;

    /** The point {@code at} blocks along a line of runs ({from x, from z, heading x, heading z, length}). */
    private static double[] onRuns(List<double[]> runs, double at) {
        for (int i = 0; i < runs.size(); i++) {
            double[] run = runs.get(i);
            if (at <= run[4] || i == runs.size() - 1) {
                double along = Math.min(at, run[4]);
                return new double[] { run[0] + run[2] * along, run[1] + run[3] * along };
            }
            at -= run[4];
        }
        throw new IllegalStateException("no runs");
    }

    /** {@link #segmentCost} between two waypoints of {@link #straightRoute}, each at its offset. */
    private double runCost(CitySites.Site a, CitySites.Site b, double[][] base, double[][] heading, int i0, int k0, int i1,
            int k1, int segments) {
        double x0 = base[i0][0] - heading[i0][1] * k0 * OFFSET, z0 = base[i0][1] + heading[i0][0] * k0 * OFFSET;
        double x1 = base[i1][0] - heading[i1][1] * k1 * OFFSET, z1 = base[i1][1] + heading[i1][0] * k1 * OFFSET;
        return stretchCost(a, b, x0, z0, x1, z1, i0 / (double) segments, i1 / (double) segments);
    }

    /** The line between two gates: Viterbi waypoints, straight runs, one-way cubics (dense, about a block apart). */
    private List<double[]> route(CitySites.Site a, CitySites.Site b, Gate ga, Gate gb) {
        double[] endA = { ga.x + ga.dx * ga.run, ga.z + ga.dz * ga.run }, endB = { gb.x + gb.dx * gb.run, gb.z + gb.dz * gb.run };
        double ax = endA[0], az = endA[1];
        double bx = endB[0], bz = endB[1];
        double lx = bx - ax, lz = bz - az, length = Math.hypot(lx, lz);
        double ux = lx / length, uz = lz / length, nx = -uz, nz = ux;
        int segments = Math.max(1, (int) Math.round(length / WAYPOINT));
        int states = 2 * OFFSETS + 1;

        // the cheapest offsets: Viterbi over (previous offset, this offset), so a turn can be priced
        double[][][] cost = new double[segments + 1][states][states];
        int[][][] from = new int[segments + 1][states][states];
        for (double[][] plane : cost)
            for (double[] row : plane)
                java.util.Arrays.fill(row, Double.MAX_VALUE);
        // waypoint 0 and the last are the run-out ends, offset 0
        for (int k = 0; k < states; k++) {
            int ok = k - OFFSETS;
            if (segments > 1 || ok == 0)
                cost[1][OFFSETS][k] = segmentCost(a, b, length, ax, az, ux, uz, nx, nz, 0, 0, 1, ok, segments);
        }
        for (int i = 2; i <= segments; i++)
            for (int p = 0; p < states; p++)
                for (int k = 0; k < states; k++) {
                    if (i == segments && k != OFFSETS)
                        continue;
                    double here = segmentCost(a, b, length, ax, az, ux, uz, nx, nz, i - 1, p - OFFSETS, i, k - OFFSETS, segments);
                    for (int pp = 0; pp < states; pp++) {
                        double before = cost[i - 1][pp][p];
                        if (before == Double.MAX_VALUE)
                            continue;
                        double turn = Math.abs((k - p) - (p - pp)) * TURN_COST;
                        double total = before + here + turn;
                        if (total < cost[i][p][k]) {
                            cost[i][p][k] = total;
                            from[i][p][k] = pp;
                        }
                    }
                }
        int bestP = OFFSETS;
        double best = Double.MAX_VALUE;
        for (int p = 0; p < states; p++)
            if (cost[segments][p][OFFSETS] < best) {
                best = cost[segments][p][OFFSETS];
                bestP = p;
            }
        int[] offset = new int[segments + 1];
        offset[segments] = 0;
        int k = OFFSETS, p = bestP;
        for (int i = segments; i >= 1; i--) {
            offset[i] = k - OFFSETS;
            int pp = from[i][p][k];
            k = p;
            p = pp;
        }
        offset[0] = 0;

        // the line: straight along the street from the gate to the run-out end, then through the waypoints, then
        // straight in along the other street. Each span between them is a cubic leaving one point along the line's
        // heading there and arriving at the next along its heading: at a run-out end the street's own, so the road
        // leaves its city straight and turns one way only (the owner's look: a curve through all the points wiggled
        // out of a gate, overshot, and swung back)
        List<double[]> stops = new ArrayList<>();
        stops.add(endA);
        for (int i = 1; i < segments; i++) {
            double t = i / (double) segments;
            stops.add(new double[] { ax + lx * t + nx * offset[i] * OFFSET, az + lz * t + nz * offset[i] * OFFSET });
        }
        stops.add(endB);
        List<double[]> dense = new ArrayList<>();
        straight(dense, new double[] { ga.x, ga.z }, stops.get(0));
        for (int i = 0; i < stops.size() - 1; i++) {
            double[] p1 = stops.get(i), p2 = stops.get(i + 1);
            double[] t1 = i == 0 ? new double[] { ga.dx, ga.dz } : unit(p2, stops.get(i - 1));
            double[] t2 = i == stops.size() - 2 ? new double[] { -gb.dx, -gb.dz } : unit(stops.get(i + 2), p1);
            cubic(dense, p1, t1, p2, t2);
        }
        straight(dense, stops.get(stops.size() - 1), new double[] { gb.x, gb.z });
        dense.add(new double[] { gb.x, gb.z });
        return dense;
    }

    /** Heights, kinds and the bounds of a planned line: the link. */
    /**
     * @param levelA,levelB the deck's height at each end: the city's street level at a gate, the other road's deck
     *                      where the road ends at a junction with it ({@code joinA}, {@code joinB}: that road's kind
     *                      there, else null)
     */
    private Link finish(CitySites.Site a, CitySites.Site b, double[][] line, long started, double levelA, double levelB,
            Kind joinA, Kind joinB, double[] gates) {
        int n = line.length;
        double[] xs = new double[n], zs = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = line[i][0];
            zs[i] = line[i][1];
        }

        // the ground under the centreline: read exactly every EXACT samples (a vanilla height costs milliseconds) and
        // interpolated between; a river narrower than that is caught by its biome, which is cheap, on every sample
        // (level: where wet, the first y above the water — the sea's, or a terrain mod's lake at its own height; floor:
        // the ground itself, wet or not)
        double[] ground = new double[n], level = new double[n], floor = new double[n];
        boolean[] wet = new boolean[n];
        int last = -1;
        for (int i = 0; i < n; i++) {
            if (i % EXACT != 0 && i != n - 1)
                continue;
            int bx = (int) Math.floor(xs[i]), bz = (int) Math.floor(zs[i]);
            int top = shaped(bx, bz, sites.heights().top(bx, bz));
            int lake = water != null ? water.surface(bx, bz) : Integer.MIN_VALUE;
            floor[i] = top;
            if (lake > top + 1) {
                wet[i] = true;
                level[i] = lake;
            } else {
                wet[i] = top < seaLevel - 1;
                level[i] = seaLevel;
            }
            ground[i] = wet[i] ? level[i] + clearance : top;
            if (last >= 0)
                for (int j = last + 1; j < i; j++) {
                    double f = (j - last) / (double) (i - last);
                    ground[j] = ground[last] + (ground[i] - ground[last]) * f;
                    floor[j] = floor[last] + (floor[i] - floor[last]) * f;
                    level[j] = level[last] + (level[i] - level[last]) * f;
                    wet[j] = wet[last] && wet[i];
                }
            last = i;
        }
        for (int i = 0; i < n; i++) {
            if (wet[i])
                continue;
            int bx = (int) Math.floor(xs[i]), bz = (int) Math.floor(zs[i]);
            if (water != null) {
                // the terrain mod's own water is the truth: a river between two exact samples is caught by it, and a
                // river biome without water (its banks) is land; a river biome at y 150 is not the sea (issue #12)
                int lake = water.surface(bx, bz);
                if (lake != Integer.MIN_VALUE) {
                    wet[i] = true;
                    level[i] = lake;
                    ground[i] = lake + clearance;
                }
            } else if (sites.isRiverColumn(bx, bz)) {
                wet[i] = true;
                level[i] = seaLevel;
                ground[i] = seaLevel + clearance;
            }
        }
        // A long crossing of deep water may go under it (7.5): the deck follows the sea bed, held down to keep the tube's
        // roof under the water's lowest surface along it (it cuts through a shallow bank instead); the smoothing and the
        // grade below make the ramps down to it from the banks, and where they keep it above the bed the bed is built up under it
        boolean[] tube = new boolean[n];
        double[] tubeSurface = new double[n];
        if (underwater > 0)
            for (int i = 0; i < n;) {
                if (!wet[i]) {
                    i++;
                    continue;
                }
                int j = i, deep = 0;
                double surface = Double.MAX_VALUE;
                while (j < n && wet[j]) {
                    if (level[j] - floor[j] >= TUBE_DEPTH)
                        deep++;
                    surface = Math.min(surface, level[j]);
                    j++;
                }
                if ((j - i) * STEP >= TUBE_MIN && deep * 2 >= j - i && tubeRoll(a, b, i) < underwater) {
                    double bottom = surface - 1 - TUBE_COVER - TUBE_HEIGHT;
                    for (int t = i; t < j; t++) {
                        tube[t] = true;
                        tubeSurface[t] = surface;
                        ground[t] = Math.min(floor[t] + 1, bottom);
                    }
                }
                i = j;
            }
        // a road that ends at a junction in a tube goes down to it as a tube: the water it ends in is under water too
        for (int end = 0; end < 2; end++) {
            if ((end == 0 ? joinA : joinB) != Kind.TUBE)
                continue;
            int step = end == 0 ? 1 : -1, from = end == 0 ? 0 : n - 1, to = from;
            double surface = Double.MAX_VALUE;
            while (to >= 0 && to < n && wet[to] && !tube[to]) {
                surface = Math.min(surface, level[to]);
                to += step;
            }
            for (int t = from; t != to; t += step) {
                tube[t] = true;
                tubeSurface[t] = surface;
                ground[t] = Math.min(floor[t] + 1, surface - 1 - TUBE_COVER - TUBE_HEIGHT);
            }
        }
        // smoothed, then held to the grade and pinned to each city's level at its gate
        double perStep = grade * STEP;
        double[] deck = new double[n];
        if (band > 0) {
            // 7.10: the tightest line that stays within the band of the ground. What must hold comes first (the ends
            // at their gates, a bridge clear of its water, a tube under it), each made a slope the grade can follow;
            // the band is held inside that, and where the ground is steeper than the grade both ways (no line near
            // it can be driven) the line runs halfway between: part cut, part bank
            double[] mustLo = new double[n], mustHi = new double[n], lo = new double[n], hi = new double[n];
            for (int i = 0; i < n; i++) {
                double upper = Math.min(levelA + i * perStep, levelB + (n - 1 - i) * perStep);
                double lower = Math.max(levelA - i * perStep, levelB - (n - 1 - i) * perStep);
                mustLo[i] = wet[i] && !tube[i] ? Math.max(lower, Math.min(upper, ground[i])) : lower;
                mustHi[i] = tube[i] ? Math.max(lower, Math.min(upper, ground[i])) : upper;
            }
            slopes(mustLo, mustHi, perStep);
            for (int i = 0; i < n; i++) {
                lo[i] = Math.max(mustLo[i], Math.min(mustHi[i], wet[i] && !tube[i] ? ground[i] : ground[i] - band));
                hi[i] = Math.max(mustLo[i], Math.min(mustHi[i], tube[i] ? ground[i] : ground[i] + band));
            }
            slopes(lo, hi, perStep);
            deck = taut(lo, hi);
        } else
            for (int i = 0; i < n; i++) {
                double sum = 0;
                int count = 0;
                for (int j = Math.max(0, i - SMOOTH); j <= Math.min(n - 1, i + SMOOTH); j++) {
                    sum += ground[j];
                    count++;
                }
                deck[i] = sum / count;
            }
        for (int i = 0; i < n; i++) {
            double fromA = i * perStep, fromB = (n - 1 - i) * perStep;
            double upper = Math.min(levelA + fromA, levelB + fromB);
            double lower = Math.max(levelA - fromA, levelB - fromB);
            deck[i] = Math.max(lower, Math.min(upper, deck[i]));
        }
        for (int i = 1; i < n; i++)
            deck[i] = Math.max(deck[i - 1] - perStep, Math.min(deck[i - 1] + perStep, deck[i]));
        for (int i = n - 2; i >= 0; i--)
            deck[i] = Math.max(deck[i + 1] - perStep, Math.min(deck[i + 1] + perStep, deck[i]));
        // A 7.5 bridge stands clearance over its water: the smoothing averages a narrow river's banks into it, and a
        // river in the hills then had its deck at the water or a block under it (issue #12). Each crossing's floor is
        // raised with ramps at the grade either side of it; the gates' own levels still win.
        if (realWater) {
            double[] lift = new double[n];
            for (int i = 0; i < n; i++)
                lift[i] = wet[i] && !tube[i] ? level[i] + clearance : Double.NEGATIVE_INFINITY;
            for (int i = 1; i < n; i++)
                lift[i] = Math.max(lift[i], lift[i - 1] - perStep);
            for (int i = n - 2; i >= 0; i--)
                lift[i] = Math.max(lift[i], lift[i + 1] - perStep);
            for (int i = 0; i < n; i++) {
                double upper = Math.min(levelA + i * perStep, levelB + (n - 1 - i) * perStep);
                deck[i] = Math.max(deck[i], Math.min(lift[i], upper));
            }
        }
        int[] ys = new int[n];
        for (int i = 0; i < n; i++)
            ys[i] = (int) Math.round(deck[i]);

        // the kind of each sample, then runs shorter than a few samples merged into their neighbours
        boolean[] over = new boolean[n], under = new boolean[n];
        for (int i = 0; i < n; i++) {
            over[i] = !tube[i] && (wet[i] || ys[i] - ground[i] > fillMax);
            under[i] = !wet[i] && ground[i] - ys[i] > tunnel;
        }
        // a bridge reaches onto its banks: widened from the raw answer, never from its own output (which ran the
        // first bridge on to the end of the road)
        Kind[] kind = new Kind[n];
        for (int i = 0; i < n; i++) {
            boolean bridge = false;
            for (int j = Math.max(0, i - 3); j <= Math.min(n - 1, i + 3) && !bridge; j++)
                bridge = over[j];
            kind[i] = bridge ? Kind.BRIDGE : under[i] ? Kind.TUNNEL : Kind.GROUND;
        }
        // a tunnel shorter than this is a deep cut instead: a few blocks of roof over a road reads as a mistake
        for (int i = 0; i < n;) {
            if (kind[i] != Kind.TUNNEL) {
                i++;
                continue;
            }
            int j = i;
            while (j < n && kind[j] == Kind.TUNNEL)
                j++;
            if ((j - i) * STEP < MIN_TUNNEL)
                for (int t = i; t < j; t++)
                    kind[t] = Kind.GROUND;
            i = j;
        }
        // a tube runs on from its water for as long as its deck stays under the water's surface: those ramps are below
        // the lake beside them, and enclosed they cannot flood
        boolean[] roofed = new boolean[n];
        for (int i = 0; i < n;) {
            if (!tube[i]) {
                i++;
                continue;
            }
            int j = i;
            while (j < n && tube[j])
                j++;
            // (a stretch the grade could not take down, beside a city's gate, is a bridge over the same water)
            double surface = tubeSurface[i];
            for (int t = i; t < j; t++)
                kind[t] = ys[t] <= surface ? Kind.TUBE : Kind.BRIDGE;
            for (int t = i - 1; t >= 0 && ys[t] <= surface; t--)
                kind[t] = Kind.TUBE;
            for (int t = j; t < n && ys[t] <= surface; t++)
                kind[t] = Kind.TUBE;
            // (and where its roof is: wherever the water's top block stands over the deck, across the whole road)
            for (int t = Math.max(0, i - 1); t >= 0 && kind[t] == Kind.TUBE && t < i; t--)
                roofed[t] = ys[t] < surface - 1;
            for (int t = i; t < n && (t < j || kind[t] == Kind.TUBE); t++)
                roofed[t] = kind[t] == Kind.TUBE && ys[t] < surface - 1;
            i = j;
        }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int reach = maxHalf + SIDE + 2;
        for (int i = 0; i < n; i++) {
            minX = Math.min(minX, (int) Math.floor(xs[i]) - reach);
            maxX = Math.max(maxX, (int) Math.ceil(xs[i]) + reach);
            minZ = Math.min(minZ, (int) Math.floor(zs[i]) - reach);
            maxZ = Math.max(maxZ, (int) Math.ceil(zs[i]) + reach);
        }
        return new Link(a, b, xs, zs, ys, deck, kind, minX, minZ, maxX, maxZ, (System.nanoTime() - started) / 1_000_000,
                halfWidth, halfBetween(a, b), joinA != null, joinB != null, gates, roofed);
    }

    /** Whether the crossing that starts at sample {@code start} of the link from a to b goes under the water: [0, 1). */
    private double tubeRoll(CitySites.Site a, CitySites.Site b, int start) {
        long h = sites.seed() ^ 0x7475626573L; // "tubes"
        h = h * 31 + a.centreX();
        h = h * 31 + a.centreZ();
        h = h * 31 + b.centreX();
        h = h * 31 + b.centreZ();
        h = h * 31 + start;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** What a turn of one offset step costs, in the same units as a block of ground off the road's level. */
    private static final double TURN_COST = 1500;
    /** What a sample over water costs on top of its height difference. */
    private static final double WATER_COST = 60;
    /** What a route pays for each sample on a city's own ground: more than any detour around it. */
    private static final double CITY_COST = 2000;

    /** The cost of the stretch between waypoints {@code i0} (offset {@code k0}) and {@code i1} ({@code k1}). */
    private double segmentCost(CitySites.Site a, CitySites.Site b, double length, double ax, double az, double ux,
            double uz, double nx, double nz, int i0, int k0, int i1, int k1, int segments) {
        double t0 = i0 / (double) segments, t1 = i1 / (double) segments;
        double x0 = ax + ux * length * t0 + nx * k0 * OFFSET, z0 = az + uz * length * t0 + nz * k0 * OFFSET;
        double x1 = ax + ux * length * t1 + nx * k1 * OFFSET, z1 = az + uz * length * t1 + nz * k1 * OFFSET;
        return stretchCost(a, b, x0, z0, x1, z1, t0, t1);
    }

    /** The cost of the straight stretch between two points, {@code t0} and {@code t1} of the way from a to b. */
    private double stretchCost(CitySites.Site a, CitySites.Site b, double x0, double z0, double x1, double z1, double t0,
            double t1) {
        double run = Math.hypot(x1 - x0, z1 - z0);
        int samples = Math.max(1, (int) Math.ceil(run / 16));
        double cost = 0;
        for (int s = 0; s <= samples; s++) {
            double f = s / (double) samples;
            double x = x0 + (x1 - x0) * f, z = z0 + (z1 - z0) * f;
            double want = a.level() + (b.level() - a.level()) * (t0 + (t1 - t0) * f);
            int top = gridTop(x, z);
            int lake = water != null ? gridWater(x, z) : Integer.MIN_VALUE;
            // a city's ground is the city's: a route back across it is drawn under its buildings and trees
            if (sites.isCityChunk(Math.floorDiv((int) Math.floor(x), 16), Math.floorDiv((int) Math.floor(z), 16)))
                cost += CITY_COST;
            if (lake > top + 1)
                cost += WATER_COST + Math.abs(lake + clearance - want);
            else if (top < seaLevel - 1)
                cost += WATER_COST + Math.abs(seaLevel + clearance - want);
            else
                cost += Math.abs(top - want);
        }
        return cost * run / (samples + 1) + run;
    }

    private final ConcurrentHashMap<Long, Integer> gridWater = new ConcurrentHashMap<>();

    /** A terrain mod's water on the route search's grid ({@link #water}; only where there is one). */
    private int gridWater(double x, double z) {
        int gx = (int) Math.round(x / GRID), gz = (int) Math.round(z / GRID);
        long key = ((long) gx << 32) ^ (gz & 0xffffffffL);
        Integer known = gridWater.get(key);
        if (known != null)
            return known;
        int lake = water.surface(gx * GRID, gz * GRID);
        gridWater.putIfAbsent(key, lake);
        return lake;
    }

    private int gridTop(double x, double z) {
        int gx = (int) Math.round(x / GRID), gz = (int) Math.round(z / GRID);
        long key = ((long) gx << 32) ^ (gz & 0xffffffffL);
        Integer known = grid.get(key);
        if (known != null)
            return known;
        int top = shaped(gx * GRID, gz * GRID, rough.top(gx * GRID, gz * GRID) + bias());
        grid.putIfAbsent(key, top);
        return top;
    }

    /**
     * The ground as it will be when the highway is drawn: vanilla's, except where a city's patch and blend ring reach,
     * which bring it to the city's level first ({@link CitySites#groundAt}, the same easing the chunk gets). Reading
     * the raw height there put a "tunnel" at a gate, under a hill the city had already levelled away.
     */
    private int shaped(int x, int z, int top) {
        CitySites.Site site = sites.influencing(x >> 4, z >> 4);
        return site == null ? top : sites.groundAt(site, x, z, top);
    }

    /** A straight line from one point toward another, about a block apart (the end itself left to the next piece). */
    private static void straight(List<double[]> out, double[] a, double[] b) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1])));
        for (int s = 0; s < steps; s++) {
            double t = s / (double) steps;
            out.add(new double[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t });
        }
    }

    /**
     * A cubic from {@code a}, leaving along {@code ta}, to {@code b}, arriving along {@code tb} (unit headings, both
     * the way of travel), about a block apart: its handles a third of the span long, so it never loops.
     */
    private static void cubic(List<double[]> out, double[] a, double[] ta, double[] b, double[] tb) {
        double k = Math.hypot(b[0] - a[0], b[1] - a[1]) / 3;
        double[] c1 = { a[0] + ta[0] * k, a[1] + ta[1] * k }, c2 = { b[0] - tb[0] * k, b[1] - tb[1] * k };
        int steps = Math.max(1, (int) Math.ceil(3 * k));
        for (int s = 0; s < steps; s++) {
            double t = s / (double) steps, u = 1 - t;
            double[] q = new double[2];
            for (int c = 0; c < 2; c++)
                q[c] = u * u * u * a[c] + 3 * u * u * t * c1[c] + 3 * u * t * t * c2[c] + t * t * t * b[c];
            out.add(q);
        }
    }

    /** The unit heading from one point to another. */
    private static double[] unit(double[] to, double[] from) {
        double x = to[0] - from[0], z = to[1] - from[1], l = Math.max(1e-9, Math.hypot(x, z));
        return new double[] { x / l, z / l };
    }

    /** The polyline resampled every {@code step} blocks along its length. */
    private static double[][] resample(List<double[]> line, double step) {
        List<double[]> out = new ArrayList<>();
        out.add(line.get(0));
        double carried = 0;
        for (int i = 1; i < line.size(); i++) {
            double[] p = line.get(i - 1), q = line.get(i);
            double seg = Math.hypot(q[0] - p[0], q[1] - p[1]);
            double at = step - carried;
            while (at <= seg) {
                double f = at / seg;
                out.add(new double[] { p[0] + (q[0] - p[0]) * f, p[1] + (q[1] - p[1]) * f });
                at += step;
            }
            carried = seg - (at - step);
        }
        double[] last = line.get(line.size() - 1);
        double[] end = out.get(out.size() - 1);
        if (Math.hypot(last[0] - end[0], last[1] - end[1]) > 0.25)
            out.add(last);
        return out.toArray(new double[0][]);
    }

    // --- drawing -------------------------------------------------------------------------------------------

    /** Where a column stands against the nearest highway: how far from the centreline, the deck's y, its kind. */
    public record Near(double distance, double along, int deck, double height, Kind kind, int index, Link link) {
    }

    /** The nearest highway centreline to this column within {@code reach} blocks, among {@code candidates}; or null. */
    public static Near nearest(List<Link> candidates, double px, double pz, double reach) {
        return nearest(candidates, px, pz, reach, false);
    }

    /**
     * The road a column belongs to (7.10, where roads differ in width): the one whose deck's EDGE is nearest, and
     * of two decks it lies on, the one whose centreline is. By centrelines alone a column six blocks from a single
     * road and seven from a motorway's middle went to the single road, as its bank, in the motorway's carriageway.
     * Where every road is one width this is {@link #nearest(List, double, double, double)}.
     */
    public static Near nearestDeck(List<Link> candidates, double px, double pz, double reach) {
        return nearest(candidates, px, pz, reach, true);
    }

    private static Near nearest(List<Link> candidates, double px, double pz, double reach, boolean byEdge) {
        Near best = null;
        double bestPast = 0;
        for (Link link : candidates) {
            if (px < link.minX || px > link.maxX || pz < link.minZ || pz > link.maxZ)
                continue;
            double[] xs = link.x, zs = link.z;
            // an end that joins another road is cut square at that road's edge: a column behind it is the other
            // road's, where an end at a gate is rounded (and lies in its city's street)
            int last = xs.length - 1;
            if (last >= 1 && (link.joinA && (px - xs[0]) * (xs[1] - xs[0]) + (pz - zs[0]) * (zs[1] - zs[0]) < 0
                    || link.joinB && (px - xs[last]) * (xs[last - 1] - xs[last]) + (pz - zs[last]) * (zs[last - 1] - zs[last]) < 0))
                continue;
            for (int i = 0; i < xs.length - 1; i++) {
                double x0 = xs[i], z0 = zs[i];
                if (Math.abs(px - x0) > reach + STEP || Math.abs(pz - z0) > reach + STEP)
                    continue;
                double dx = xs[i + 1] - x0, dz = zs[i + 1] - z0;
                double len2 = dx * dx + dz * dz;
                double f = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - x0) * dx + (pz - z0) * dz) / len2));
                double cx = x0 + dx * f, cz = z0 + dz * f;
                double d = Math.hypot(px - cx, pz - cz);
                if (d > reach)
                    continue;
                double past = byEdge ? Math.max(0, d - link.halfAt((i + f) * STEP)) : 0;
                if (best == null || past < bestPast || (past == bestPast && d < best.distance)) {
                    bestPast = past;
                    int y = (int) Math.round(link.y[i] + (link.y[i + 1] - link.y[i]) * f);
                    double h = link.h[i] + (link.h[i + 1] - link.h[i]) * f;
                    Kind k = link.kind[f < 0.5 ? i : i + 1];
                    best = new Near(d, (i + f) * STEP, y, h, k, i, link);
                }
            }
        }
        return best;
    }
}
