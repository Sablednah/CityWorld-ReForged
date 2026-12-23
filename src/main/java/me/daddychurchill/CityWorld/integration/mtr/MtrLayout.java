package me.daddychurchill.CityWorld.integration.mtr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * A railway line set out for Minecraft Transit Railway: the nodes its rails run between, the rails, and the few
 * blocks the line needs in the world for them ({@link MtrTrack} lays both). Pure arithmetic on the planner's line
 * ({@link Railways.Link}: its cells for the heights, its {@link Railways.Runs} for the straights and the corners), so
 * it is the same on every thread and in a game without the mod.
 * <p>MTR's rails are not blocks. A rail is a piece of data joining two nodes (a block position and a compass angle
 * each) and MTR draws it, and runs its trains, along the straight or the arc between them; the only blocks are the
 * node blocks at its ends. So a line here is a chain of nodes:
 * <ul>
 * <li>each station's forty cells are one platform rail (MTR makes a platform of a platform rail, and a train stops
 * at its middle);</li>
 * <li>a straight has a node every {@link #SPLIT} blocks at most;</li>
 * <li>each 45-degree bend is one rail from a node {@link #TANGENT} blocks before the corner to a node
 * {@link #TANGENT_DIAGONAL} diagonal steps after it, which MTR draws as an arc of about the planner's radius;</li>
 * <li>where the bed climbs a block, the rail climbs over the {@link #RAMP} blocks before the step (MTR eases a rail
 * between two heights), with ballast under it where it leaves the bed: a slab under the upper half.</li>
 * </ul>
 * A main line's second track is the first again, {@code twinX, twinZ} to the side.
 * <p>The idea of laying a planned line as MTR nodes and rails, and the form of MTR's own rail and station records,
 * come from bnair123's fork of CityWorld ReForged (github.com/bnair123/CityWorld-ReForged, GPL-3.0, its
 * {@code integration/mtr/MtrRails}); the layout here is written for this planner.
 */
public final class MtrLayout {

    /** The longest rail of a straight, in blocks. */
    public static final int SPLIT = 32;
    /** How many blocks a rail takes to climb one. */
    public static final int RAMP = 8;
    /** A bend's nodes: this far from its corner along the compass, and this many diagonal steps from it. */
    public static final int TANGENT = 14, TANGENT_DIAGONAL = 10;

    /** What a block of the layout is. */
    public static final byte NODE = 0, SLAB = 1, BALLAST = 2, PLATFORM = 3, BED = 4;
    /** A rail's {@code platform} where it is a siding: where a train is kept (integration/mtr/MtrTrains). */
    public static final int SIDING = -2;
    /**
     * The least plain track between a platform's end and a siding: MTR finds no way from a siding joined straight on to
     * a platform's own rail.
     */
    public static final int SIDING_GAP = 4;
    /** How far past a platform's end a siding may begin, at most: further, and the line has no siding at that end. */
    public static final int SIDING_REACH = 96;

    /** The compass, by eighths: east, south-east, south, south-west, west, north-west, north, north-east. */
    public static final int[] STEP_X = { 1, 1, 0, -1, -1, -1, 0, 1 }, STEP_Z = { 0, 1, 1, 1, 0, -1, -1, -1 };

    /** A rail's end: a block position, and the heading of the track through it (toward the line's far end). */
    public record Node(int x, int y, int z, int dir) {
    }

    /**
     * A rail from {@code a} to {@code b}, of the first track. {@code platform}: a station's (0 the first city's, 1
     * the other's), else -1. {@code bend}: an arc.
     */
    public record Rail(Node a, Node b, int platform, boolean bend) {

        public double length() {
            return Math.hypot(b.x - a.x, b.z - a.z);
        }
    }

    /** A block the line needs: {@code what} one of the constants above, {@code dir} a node's heading or a platform's facing. */
    public record Put(int x, int y, int z, byte what, byte dir) {
    }

    private final Railways.Link link;
    /** Or a straight track of CityWorld's own land ({@link #ofStraight}): then {@code link} is null. */
    public final me.daddychurchill.CityWorld.integration.StraightTrack straight;
    /** How many tracks, and the second's offset from the first. */
    public final int tracks, twinX, twinZ;
    private final Map<Long, Integer> cellAt = new HashMap<>();
    /** The first track's nodes in order, and its rails in order. */
    public final List<Node> nodes = new ArrayList<>();
    public final List<Rail> rails = new ArrayList<>();
    /** Every block of both tracks, by chunk ({@code ChunkPos.asLong}). */
    public final Map<Long, List<Put>> byChunk = new HashMap<>();
    /**
     * Each station's ground, both tracks and their platforms: {minX, minZ, maxX, maxZ}; the first city's and the
     * other's, or a straight track's platforms' in order.
     */
    public final int[][] station;
    /** The siding's length asked for (0: none), and where it is: its rail's index in {@link #rails}, or -1. */
    public final int sidingLength;
    public int sidingRail = -1;
    /** The station the siding is beside (0 the first city's, 1 the other's; a straight track's platform's index). */
    public int sidingEnd = -1;
    /** The most a rail stands over the bed and the most it is under it, anywhere: for the check. */
    double highest, lowest;
    int puts;

    private MtrLayout(Railways.Link link, int sidingLength) {
        this.link = link;
        this.straight = null;
        this.sidingLength = sidingLength;
        this.tracks = link.twin() ? 2 : 1;
        this.twinX = link.twinX();
        this.twinZ = link.twinZ();
        this.station = new int[2][];
        for (int i = 0; i < link.cells(); i++)
            cellAt.putIfAbsent(column(link.x()[i], link.z()[i]), i);
    }

    private static long column(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** The layout of this line, or null where it cannot be set out (such a line is laid in rails). */
    public static MtrLayout of(Railways.Link link) {
        return of(link, 0);
    }

    /**
     * As {@link #of(Railways.Link)}, with a siding {@code siding} blocks long on the line's own track a little past one
     * station's platform (where a level stretch of the line has room for it: {@link #sidingRail} is -1 where none has).
     * The rest of the line is laid out as without it.
     */
    public static MtrLayout of(Railways.Link link, int siding) {
        try {
            MtrLayout layout = new MtrLayout(link, siding);
            return layout.build() ? layout : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // --- the ground under a rail ---------------------------------------------------------------------------------------

    /** The cell at this column, or the nearest of the eight round it (the lowest index), or -1. */
    private int cellNear(int x, int z) {
        Integer at = cellAt.get(column(x, z));
        if (at != null)
            return at;
        int best = -1;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                Integer c = cellAt.get(column(x + dx, z + dz));
                if (c != null && (best < 0 || c < best))
                    best = c;
            }
        return best;
    }

    /**
     * The bed under a rail at this column: the cell's own, or between cells (a diagonal's centreline at a kink) the
     * highest of the cells round it, which the layout then makes sure of ({@link #BED}).
     */
    private int support(int x, int z) {
        Integer at = cellAt.get(column(x, z));
        if (at != null)
            return link.bed()[at];
        int best = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                Integer c = cellAt.get(column(x + dx, z + dz));
                if (c != null)
                    best = Math.max(best, link.bed()[c]);
            }
        if (best == Integer.MIN_VALUE)
            throw new IllegalStateException("no bed at " + x + "," + z);
        return best;
    }

    // --- setting out ---------------------------------------------------------------------------------------------------

    /** A straight: {@code count + 1} columns from {@code (x, z)} by {@code dir}. */
    private record Straight(int x, int z, int dir, int count, int platform) {

        int xAt(int k) {
            return x + STEP_X[dir] * k;
        }

        int zAt(int k) {
            return z + STEP_Z[dir] * k;
        }
    }

    private boolean build() {
        Railways.Runs r = link.runs();
        int n = link.cells(), len = Railways.STATION_LEN;
        if (r == null || n < 2 * len + 2)
            return false;
        boolean ax = r.alongX();
        int su = r.su(), m = r.shift(), sm = Integer.signum(m);
        int axis = ax ? (su > 0 ? 0 : 4) : (su > 0 ? 2 : 6);
        // the planner's (along, across) in the world
        int x0 = ax ? r.startA() : r.acrossA(), z0 = ax ? r.acrossA() : r.startA();
        int x1 = ax ? r.startB() : r.acrossB(), z1 = ax ? r.acrossB() : r.startB();
        if (x0 != link.x()[0] || z0 != link.z()[0] || x1 != link.x()[n - 1] || z1 != link.z()[n - 1])
            return false;
        List<Straight> straights = new ArrayList<>();
        straights.add(new Straight(x0, z0, axis, len - 1, 0));
        int afterA = r.startA() + su * (len - 1), beforeB = r.startB() - su * (len - 1);
        if (m == 0) {
            int mid = su * (beforeB - afterA);
            if (mid < 1)
                return false;
            straights.add(new Straight(x0 + STEP_X[axis] * (len - 1), z0 + STEP_Z[axis] * (len - 1), axis, mid, -1));
        } else {
            int t1 = r.corner1() - su * TANGENT, t4 = r.corner2() + su * TANGENT;
            int first = su * (t1 - afterA), last = su * (beforeB - t4), slant = Math.abs(m) - 2 * TANGENT_DIAGONAL;
            if (first < 1 || last < 1 || slant < 0)
                return false;
            straights.add(new Straight(x0 + STEP_X[axis] * (len - 1), z0 + STEP_Z[axis] * (len - 1), axis, first, -1));
            // the diagonal: one along and one across at a step
            int dx = ax ? su : sm, dz = ax ? sm : su;
            int diagonal = dx > 0 ? (dz > 0 ? 1 : 7) : (dz > 0 ? 3 : 5);
            int cx = ax ? r.corner1() : r.acrossA(), cz = ax ? r.acrossA() : r.corner1();
            straights.add(new Straight(cx + dx * TANGENT_DIAGONAL, cz + dz * TANGENT_DIAGONAL, diagonal, slant, -1));
            int ex = ax ? t4 : r.acrossB(), ez = ax ? r.acrossB() : t4;
            straights.add(new Straight(ex, ez, axis, last, -1));
        }
        straights.add(new Straight(x1 - STEP_X[axis] * (len - 1), z1 - STEP_Z[axis] * (len - 1), axis, len - 1, 1));
        // the height each straight begins and ends at: the bed's, but a bend is level, at the highest bed in it
        int[] startY = new int[straights.size()], endY = new int[straights.size()];
        for (int s = 0; s < straights.size(); s++) {
            Straight a = straights.get(s);
            startY[s] = support(a.x, a.z) + 1;
            endY[s] = support(a.xAt(a.count), a.zAt(a.count)) + 1;
        }
        List<int[]> bends = new ArrayList<>(); // {the straight before it, its level, first cell, last cell}
        for (int s = 0; s + 1 < straights.size(); s++) {
            Straight a = straights.get(s), b = straights.get(s + 1);
            if (a.dir == b.dir)
                continue; // (they share a node: a platform's end)
            int from = cellNear(a.xAt(a.count), a.zAt(a.count)), to = cellNear(b.x, b.z);
            if (from < 0 || to < 0 || to < from)
                return false;
            int level = Math.max(endY[s], startY[s + 1]);
            for (int c = from; c <= to; c++)
                level = Math.max(level, link.bed()[c] + 1);
            endY[s] = startY[s + 1] = level;
            bends.add(new int[] { s, level, from, to });
        }
        // the nodes and the rails, a straight at a time
        Node last = null;
        for (int s = 0; s < straights.size(); s++) {
            Straight a = straights.get(s);
            int[] top = new int[a.count + 1], want = new int[a.count + 1];
            for (int k = 0; k <= a.count; k++)
                want[k] = top[k] = support(a.xAt(k), a.zAt(k)) + 1;
            want[0] = startY[s];
            want[a.count] = endY[s];
            if (want[0] < top[0] || want[a.count] < top[a.count])
                return false;
            TreeSet<Integer> at = stops(want, a.platform < 0, true);
            if (!sound(at, want, top)) {
                at = stops(want, a.platform < 0, false);
                if (!sound(at, want, top))
                    return false;
            }
            // a siding: past station A's platform on the straight that leaves it, else before station B's
            int[] window = null;
            if (sidingLength > 0 && sidingRail < 0 && a.platform < 0 && (s == 1 || s == straights.size() - 2)) {
                TreeSet<Integer> with = null;
                int end = -1;
                if (s == 1) {
                    window = sidingWindow(want, top, false);
                    end = 0;
                }
                if (window == null && s == straights.size() - 2) {
                    window = sidingWindow(want, top, true);
                    end = 1;
                }
                if (window != null) {
                    with = withSiding(want, window[0], window[1]);
                    at = with;
                    sidingEnd = end;
                }
            }
            Integer before = null;
            for (int k : at) {
                Node node = new Node(a.xAt(k), want[k], a.zAt(k), a.dir);
                if (before == null) {
                    if (last != null && last.x == node.x && last.z == node.z) {
                        if (last.y != node.y)
                            return false;
                        node = last; // the node two straights share
                    } else {
                        if (last != null)
                            rails.add(new Rail(last, node, -1, true));
                        nodes.add(node);
                    }
                } else {
                    nodes.add(node);
                    if (window != null && before == window[0] && k == window[1])
                        sidingRail = rails.size();
                    rails.add(new Rail(last, node, window != null && before == window[0] && k == window[1] ? SIDING : a.platform,
                            false));
                    // what stands under the rail between the two
                    for (int j = before; j < k; j++)
                        under(a.xAt(j), a.zAt(j), top[j], eased(want[before], want[k], j - before, k - before));
                }
                before = k;
                last = node;
            }
            under(a.xAt(a.count), a.zAt(a.count), top[a.count], want[a.count]);
        }
        // under each bend, the columns its arc passes over (MTR's arc between the two nodes, near enough: the curve
        // that leaves each node along its heading by way of the corner where the two headings meet)
        for (int[] bend : bends) {
            Straight a = straights.get(bend[0]), b = straights.get(bend[0] + 1);
            int fx = a.xAt(a.count), fz = a.zAt(a.count);
            double ux = STEP_X[a.dir], uz = STEP_Z[a.dir], vx = STEP_X[b.dir], vz = STEP_Z[b.dir];
            double s = ((b.x - fx) * vz - (b.z - fz) * vx) / (ux * vz - uz * vx);
            double mx = fx + s * ux, mz = fz + s * uz;
            java.util.Set<Long> seen = new java.util.HashSet<>();
            seen.add(column(fx, fz));
            seen.add(column(b.x, b.z));
            for (int k = 1; k < 128; k++) {
                double v = k / 128.0, w = 1 - v;
                int x = (int) Math.floor(w * w * fx + 2 * v * w * mx + v * v * b.x + 0.5);
                int z = (int) Math.floor(w * w * fz + 2 * v * w * mz + v * v * b.z + 0.5);
                if (seen.add(column(x, z)) && cellNear(x, z) >= 0)
                    under(x, z, support(x, z) + 1, bend[1]);
            }
        }
        for (Node node : nodes)
            both(node.x, node.y, node.z, NODE, (byte) node.dir);
        stations();
        return rails.size() == nodes.size() - 1 && !rails.isEmpty();
    }

    /**
     * Where on a straight a siding of {@link #sidingLength} can lie: a level stretch at least {@link #SIDING_GAP} from
     * the straight's station end (the low end, or the high end where {@code fromHigh}) and within
     * {@link #SIDING_REACH} of it, the rails round it still sound. {from, to} along the straight, or null.
     */
    private int[] sidingWindow(int[] want, int[] top, boolean fromHigh) {
        int n = want.length - 1, len = sidingLength;
        for (int g = SIDING_GAP; g <= SIDING_REACH && g + len <= n - (fromHigh ? 0 : 1); g++) {
            int a = fromHigh ? n - g - len : g, b = a + len;
            if (a < (fromHigh ? 1 : 0))
                break;
            boolean level = true;
            for (int k = a; k <= b && level; k++)
                level = want[k] == want[a];
            if (!level)
                continue;
            if (sound(withSiding(want, a, b), want, top))
                return new int[] { a, b };
        }
        return null;
    }

    /** A straight's nodes with a siding from {@code a} to {@code b}: no node between, the rest split as ever. */
    private static TreeSet<Integer> withSiding(int[] want, int a, int b) {
        TreeSet<Integer> at = stops(want, false, true);
        at.removeIf(k -> k > a && k < b);
        at.add(a);
        at.add(b);
        List<Integer> more = new ArrayList<>();
        Integer before = null;
        for (int k : at) {
            if (before != null && k - before > SPLIT && !(before == a && k == b)) {
                int pieces = (k - before + SPLIT - 1) / SPLIT;
                for (int p = 1; p < pieces; p++)
                    more.add(before + (int) Math.round((double) (k - before) * p / pieces));
            }
            before = k;
        }
        at.addAll(more);
        return at;
    }

    /** The siding's two nodes, of the first track, or null. */
    public Node[] siding() {
        return sidingRail < 0 ? null : new Node[] { rails.get(sidingRail).a, rails.get(sidingRail).b };
    }

    /**
     * Where a straight's nodes stand, by its columns' heights: its two ends, the upper side of every step, the foot
     * of each step's ramp (where {@code ramps}), and enough between for no rail to be longer than {@link #SPLIT}.
     */
    private static TreeSet<Integer> stops(int[] want, boolean split, boolean ramps) {
        int n = want.length - 1;
        TreeSet<Integer> at = new TreeSet<>();
        at.add(0);
        at.add(n);
        for (int k = 0; k < n; k++) {
            if (want[k + 1] > want[k]) {
                at.add(k + 1);
                int foot = k;
                while (ramps && foot > 0 && k + 1 - foot < RAMP && want[foot - 1] == want[k])
                    foot--;
                at.add(foot);
            } else if (want[k + 1] < want[k]) {
                at.add(k);
                int foot = k + 1;
                while (ramps && foot < n && foot - k < RAMP && want[foot + 1] == want[k + 1])
                    foot++;
                at.add(foot);
            }
        }
        if (split) {
            List<Integer> more = new ArrayList<>();
            Integer before = null;
            for (int k : at) {
                if (before != null && k - before > SPLIT) {
                    int pieces = (k - before + SPLIT - 1) / SPLIT;
                    for (int p = 1; p < pieces; p++)
                        more.add(before + (int) Math.round((double) (k - before) * p / pieces));
                }
                before = k;
            }
            // (a node between two at one height stands at that height: every column between them is at it too,
            // or there would be a step, and a step has a node)
            at.addAll(more);
        }
        return at;
    }

    /** MTR's own easing of a rail between two heights (its RailMath, the quadratic shape): level at both ends. */
    static double eased(double from, double to, double along, double length) {
        if (from == to || length <= 0)
            return from;
        double v = along / length;
        return v < 0.5 ? from + (to - from) * 2 * v * v : to - (to - from) * 2 * (1 - v) * (1 - v);
    }

    /** Whether no rail between these nodes runs under the bed, or more than a block and a bit over it. */
    private boolean sound(TreeSet<Integer> at, int[] want, int[] top) {
        Integer before = null;
        for (int k : at) {
            if (before != null)
                for (int j = before; j <= k; j++) {
                    double lift = eased(want[before], want[k], j - before, k - before) - top[j];
                    if (lift < -0.05)
                        return false;
                }
            before = k;
        }
        return true;
    }

    /** What stands between the bed and a rail {@code rail} high over a column whose first free block is {@code top}. */
    private void under(int x, int z, int top, double rail) {
        double lift = rail - top;
        highest = Math.max(highest, lift);
        lowest = Math.min(lowest, lift);
        if (straight == null && !cellAt.containsKey(column(x, z)))
            both(x, top - 1, z, BED, (byte) 0); // (between cells: the bed may be a block lower here)
        int whole = (int) Math.floor(lift + 0.01);
        for (int j = 0; j < whole; j++)
            both(x, top + j, z, BALLAST, (byte) 0);
        if (lift - whole >= 0.49)
            both(x, top + whole, z, SLAB, (byte) 0);
    }

    private void both(int x, int y, int z, byte what, byte dir) {
        for (int t = 0; t < tracks; t++)
            put(x + t * twinX, y, z + t * twinZ, what, dir);
    }

    private void put(int x, int y, int z, byte what, byte dir) {
        byChunk.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4), k -> new ArrayList<>())
                .add(new Put(x, y, z, what, dir));
        puts++;
    }

    /**
     * Each platform's edge, the row of blocks beside the track: MTR opens a train's doors only beside its own
     * platform blocks. And each station's ground, for the station MTR is told of.
     */
    private void stations() {
        int n = link.cells(), len = Railways.STATION_LEN, tracks = link.twin() ? 2 : 1;
        for (int end = 0; end < 2; end++) {
            int p = end == 0 ? link.platformA() : link.platformB();
            int twinToCity = link.twinX() * Railways.DX[p] + link.twinZ() * Railways.DZ[p];
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (int f = 0; f < len; f++) {
                int i = end == 0 ? f : n - 1 - f;
                for (int t = 0; t < tracks; t++) {
                    // the platform of a single line is on the city's side; a main line has one outside each track
                    int side = !link.twin() ? 1 : (t == 1) == (twinToCity > 0) ? 1 : -1;
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    int ex = x + 2 * side * Railways.DX[p], ez = z + 2 * side * Railways.DZ[p];
                    put(ex, link.bed()[i] + 1, ez, PLATFORM, (byte) (side > 0 ? p : (p + 2) % 4));
                    int fx = x + 4 * side * Railways.DX[p], fz = z + 4 * side * Railways.DZ[p];
                    minX = Math.min(minX, Math.min(x, fx));
                    maxX = Math.max(maxX, Math.max(x, fx));
                    minZ = Math.min(minZ, Math.min(z, fz));
                    maxZ = Math.max(maxZ, Math.max(z, fz));
                }
            }
            station[end] = new int[] { minX - 2, minZ - 2, maxX + 2, maxZ + 2 };
        }
    }

    /** Every platform rail of a station (a subway hall's: one a track, the first track's first), its two nodes. */
    public List<Node[]> platforms(int end) {
        List<Node[]> out = new ArrayList<>();
        for (Rail rail : rails)
            if (rail.platform == end)
                out.add(new Node[] { rail.a, rail.b });
        return out;
    }

    /** The first track's two nodes of a station's platform rail, in the line's order. */
    public Node[] platform(int end) {
        for (Rail rail : rails)
            if (rail.platform == end)
                return new Node[] { rail.a, rail.b };
        return null;
    }

    // --- the check -----------------------------------------------------------------------------------------------------

    /**
     * What is wrong with this line's layout, or null: one unbroken chain of rails from the first cell to the last,
     * every straight rail along its nodes' heading and no longer than MTR is asked to draw, every bend a turn of 45
     * degrees between two level nodes, a level platform rail the station's length at each end, every node on the bed
     * or a block over it, no rail under the bed, and the same layout made twice.
     */
    public static String check(Railways.Link link) {
        return check(link, 0);
    }

    /** As {@link #check(Railways.Link)}, laid out with a siding of this length (and the siding checked too). */
    public static String check(Railways.Link link, int siding) {
        MtrLayout layout = of(link, siding), again = of(link, siding);
        if (layout == null)
            return "no layout";
        if (again == null || !layout.rails.equals(again.rails) || layout.puts != again.puts)
            return "laid out twice, two layouts";
        int n = link.cells();
        List<String> wrong = new ArrayList<>();
        Node first = layout.nodes.get(0), last = layout.nodes.get(layout.nodes.size() - 1);
        if (first.x != link.x()[0] || first.z != link.z()[0] || last.x != link.x()[n - 1] || last.z != link.z()[n - 1])
            wrong.add("does not run from the line's first cell to its last");
        int broken = 0, askew = 0, longer = 0, turns = 0, platforms = 0, off = 0, far = 0;
        for (int k = 0; k < layout.rails.size(); k++) {
            Rail rail = layout.rails.get(k);
            if (k > 0 && layout.rails.get(k - 1).b != rail.a)
                broken++;
            int dx = rail.b.x - rail.a.x, dz = rail.b.z - rail.a.z;
            if (rail.bend) {
                int turn = Math.floorMod(rail.b.dir - rail.a.dir, 8);
                if (turn != 1 && turn != 7 || rail.a.y != rail.b.y)
                    turns++;
                // both nodes ahead of each other, as their headings have it
                if (dx * STEP_X[rail.a.dir] + dz * STEP_Z[rail.a.dir] <= 0 || dx * STEP_X[rail.b.dir] + dz * STEP_Z[rail.b.dir] <= 0)
                    turns++;
            } else {
                int steps = Math.max(Math.abs(dx), Math.abs(dz));
                if (rail.a.dir != rail.b.dir || steps < 1 || dx != STEP_X[rail.a.dir] * steps || dz != STEP_Z[rail.a.dir] * steps)
                    askew++;
                if (rail.platform < 0 && rail.platform != SIDING && steps > SPLIT)
                    longer++;
                if (rail.platform >= 0) {
                    platforms++;
                    if (steps != Railways.STATION_LEN - 1 || rail.a.y != rail.b.y)
                        wrong.add("a platform rail of " + steps + " blocks from y " + rail.a.y + " to " + rail.b.y);
                }
            }
        }
        for (Node node : layout.nodes) {
            int c = layout.cellNear(node.x, node.z);
            if (c < 0)
                far++;
            else if (node.y < link.bed()[c] + 1 || node.y > link.bed()[c] + 3)
                off++;
        }
        if (broken > 0)
            wrong.add(broken + " rails that do not begin where the one before ends");
        if (askew > 0)
            wrong.add(askew + " straight rails off their heading");
        if (longer > 0)
            wrong.add(longer + " rails longer than " + SPLIT);
        if (turns > 0)
            wrong.add(turns + " bends that are not a level turn of 45 degrees");
        if (platforms != 2 || layout.platform(0) == null || layout.platform(1) == null)
            wrong.add(platforms + " platform rails");
        if (far > 0)
            wrong.add(far + " nodes off the line");
        if (off > 0)
            wrong.add(off + " nodes off the bed's height");
        if (layout.lowest < -0.05)
            wrong.add("a rail " + (-layout.lowest) + " under the bed");
        if (layout.highest > 2.05)
            wrong.add("a rail " + layout.highest + " over the bed");
        layout.checkSiding(wrong);
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }

    /**
     * A siding is one straight level rail of the length asked, a plain rail at least between it and a platform's rail,
     * and no other rail of the line is a siding.
     */
    private void checkSiding(List<String> wrong) {
        int sidings = 0;
        for (Rail rail : rails)
            sidings += rail.platform == SIDING ? 1 : 0;
        if (sidingLength <= 0 || sidingRail < 0) {
            if (sidings > 0)
                wrong.add(sidings + " sidings where none was asked or found");
            return;
        }
        Rail rail = rails.get(sidingRail);
        int steps = Math.max(Math.abs(rail.b.x - rail.a.x), Math.abs(rail.b.z - rail.a.z));
        if (sidings != 1 || rail.platform != SIDING)
            wrong.add(sidings + " sidings");
        if (steps != sidingLength || rail.a.y != rail.b.y || rail.a.dir != rail.b.dir || rail.bend)
            wrong.add("a siding of " + steps + " blocks from y " + rail.a.y + " to " + rail.b.y);
        boolean besidePlatform = sidingRail > 0 && rails.get(sidingRail - 1).platform >= 0
                || sidingRail + 1 < rails.size() && rails.get(sidingRail + 1).platform >= 0;
        if (besidePlatform)
            wrong.add("a siding joined straight on to a platform");
    }

    /** For the survey: the layout in a line. */
    public String summary() {
        int platforms = 0, bends = 0, slabs = 0, ballast = 0, edge = 0;
        for (Rail rail : rails) {
            platforms += rail.platform >= 0 ? 1 : 0;
            bends += rail.bend ? 1 : 0;
        }
        for (List<Put> list : byChunk.values())
            for (Put put : list) {
                slabs += put.what == SLAB ? 1 : 0;
                ballast += put.what == BALLAST ? 1 : 0;
                edge += put.what == PLATFORM ? 1 : 0;
            }
        return nodes.size() * tracks + " nodes, " + rails.size() * tracks + " rails (" + platforms * tracks + " platform, "
                + bends * tracks + " bends), " + slabs + " slabs and " + ballast + " blocks of ballast under ramps, " + edge
                + " platform edge blocks; a rail at most " + String.format(java.util.Locale.ROOT, "%.2f", highest)
                + " over the bed";
    }

    // --- a subway line (integration/MetroLine) -----------------------------------------------------------------------

    /** For a subway line: both tracks' rails in {@link #rails} ({@code tracks} is 1), a station for each hall. */
    private MtrLayout(int halls) {
        this.link = null;
        this.straight = null;
        this.tracks = 1;
        this.twinX = 0;
        this.twinZ = 0;
        this.station = new int[halls][];
        this.sidingLength = 0;
    }

    /** What each hall's MTR station is: the station's chunk, for an id the hall's lines agree on. */
    public int[][] metroStations;
    /** What a subway line's platforms are called, track by track, from: 1 and 2 west-east, 3 and 4 north-south; 0 = a
     *  loop's, which are the two lines' own platforms and are left as they named them. */
    public int metroNumber;

    /**
     * A subway line's layout, or null: on each track a node at each end, at each end of each curve (a bend's quarter
     * circle, an interchange loop's curve and its fall between the levels), at each end of each hall (a platform rail
     * from one to the other, with no node between, as both of the hall's lines give it), and enough between for no rail
     * to be longer than {@link #SPLIT}; a rail from each node to the next. MTR's platform blocks along both of each
     * hall's platform edges; each hall's station the three by three chunks round the station's own (every height: a
     * station of two levels is one station), so the lines into it agree on it.
     */
    public static MtrLayout ofMetro(me.daddychurchill.CityWorld.integration.MetroLine line) {
        try {
            MtrLayout layout = new MtrLayout(line.halls.size());
            layout.metroStations = new int[line.halls.size()][];
            layout.metroNumber = line.loop ? 0 : line.key.startsWith("metro:ew") ? 1 : 3;
            for (int h = 0; h < line.halls.size(); h++) {
                var hall = line.halls.get(h);
                int sx = hall.stationX(), sz = hall.stationZ();
                layout.station[h] = new int[] { (sx - 1) << 4, (sz - 1) << 4, ((sx + 2) << 4) - 1, ((sz + 2) << 4) - 1 };
                layout.metroStations[h] = new int[] { sx, sz };
                // the platform edges, facing away from the track
                for (int x = hall.x0(); x <= hall.x1(); x++)
                    for (int z = hall.z0(); z <= hall.z1(); z++) {
                        int across = hall.alongX() ? z & 15 : x & 15;
                        // (the yellow edges, a block out from each track's car: Subway.KIT_TRACKS)
                        int low = me.daddychurchill.CityWorld.Support.Subway.KIT_TRACKS[0] - 2,
                                high = me.daddychurchill.CityWorld.Support.Subway.KIT_TRACKS[1] + 2;
                        if (across != low && across != high)
                            continue;
                        byte dir = (byte) (hall.alongX() ? (across == low ? 3 : 1) : (across == low ? 2 : 0));
                        layout.put(x, hall.y(), z, PLATFORM, dir);
                    }
            }
            layout.metroSidingAsked = !line.loop && line.siding > 0;
            layout.metroSidings = new int[line.tracks.size()];
            for (int t = 0; t < line.tracks.size(); t++) {
                layout.metroSidings[t] = -1;
                if (!layout.metroTrack(line.tracks.get(t), line.loop ? 0 : line.siding, t))
                    return null;
            }
            return layout;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private boolean metroTrack(List<me.daddychurchill.CityWorld.integration.MetroLine.Cell> cells, int siding, int track) {
        int n = cells.size();
        if (n < 2)
            return false;
        boolean[] node = new boolean[n];
        node[0] = node[n - 1] = true;
        for (int i = 0; i < n; i++) {
            var c = cells.get(i);
            if (c.curve() != 0)
                node[i] = true;
            if (i > 0 && cells.get(i - 1).hall() != c.hall() || i < n - 1 && cells.get(i + 1).hall() != c.hall())
                node[i] = true; // (a hall's two ends)
            if (i > 0 && cells.get(i - 1).y() != c.y())
                node[i] = node[i - 1] = true;
        }
        // the siding where the track's train is kept: the first level straight run of `siding` blocks past the first
        // hall, a plain rail of SIDING_GAP at least either side of it (no platform, curve or step), so a train in it
        // stands on its own line's track only, and leaves it for a platform either way
        int[] window = siding > 0 ? metroSidingWindow(cells, siding) : null;
        if (window != null) {
            for (int i = window[0] + 1; i < window[1]; i++)
                node[i] = false;
            node[window[0]] = node[window[1]] = true;
        }
        // no rail longer than SPLIT, outside a hall (its platform is one rail) and the siding
        int last = 0;
        for (int i = 1; i < n; i++) {
            if (node[i]) {
                last = i;
                continue;
            }
            if (window != null && i > window[0] && i < window[1])
                continue;
            var a = cells.get(last);
            var c = cells.get(i);
            if (Math.hypot(c.x() - a.x(), c.z() - a.z()) >= SPLIT - 1 && c.hall() < 0) {
                node[i] = true;
                last = i;
            }
        }
        Node before = null;
        int beforeAt = -1;
        for (int i = 0; i < n; i++) {
            if (!node[i])
                continue;
            var c = cells.get(i);
            Node here = new Node(c.x(), c.y(), c.z(), c.dir());
            nodes.add(here);
            put(c.x(), c.y(), c.z(), NODE, (byte) here.dir());
            if (before != null) {
                var b = cells.get(beforeAt);
                boolean bend = c.curve() == 2 && b.curve() == 1 || b.y() != c.y();
                // a platform rail: both ends in the same hall, and every cell between
                int hall = b.hall() == c.hall() && b.hall() >= 0 && i - beforeAt > 1 ? c.hall() : -1;
                if (window != null && beforeAt == window[0] && i == window[1]) {
                    hall = SIDING;
                    metroSidings[track] = rails.size();
                }
                rails.add(new Rail(before, here, hall, bend));
            }
            before = here;
            beforeAt = i;
        }
        return true;
    }

    /** Whether a subway line was laid out with sidings asked (found or not): so it is recorded as with trains. */
    public boolean metroSidingAsked;
    /** Each track's siding rail of a subway line ({@link #rails}), -1 for none. */
    public int[] metroSidings = new int[0];

    /** A subway track's siding: {from, to} in its cells (to = from + length), or null where no stretch has room. */
    private static int[] metroSidingWindow(List<me.daddychurchill.CityWorld.integration.MetroLine.Cell> cells, int length) {
        int n = cells.size(), first = -1;
        for (int i = 0; i < n && first < 0; i++)
            if (cells.get(i).hall() < 0)
                first = i; // (past the first hall)
        if (first < 0)
            return null;
        for (int a = first + SIDING_GAP; a + length + SIDING_GAP < n; a++) {
            boolean plain = true;
            var start = cells.get(a);
            for (int k = a - SIDING_GAP; k <= a + length + SIDING_GAP && plain; k++) {
                var c = cells.get(k);
                plain = c.hall() < 0 && c.curve() == 0 && c.y() == start.y() && c.dir() == start.dir()
                        && Math.abs(c.x() - start.x()) + Math.abs(c.z() - start.z()) == Math.abs(k - a);
            }
            if (plain)
                return new int[] { a, a + length };
        }
        return null;
    }

    /** A subway track's siding nodes, or null. */
    public Node[] metroSiding(int track) {
        int r = track < metroSidings.length ? metroSidings[track] : -1;
        return r < 0 ? null : new Node[] { rails.get(r).a, rails.get(r).b };
    }

    // --- a straight track: the railways of CityWorld's own land ---------------------------------------------------------

    private MtrLayout(me.daddychurchill.CityWorld.integration.StraightTrack straight, int sidingLength) {
        this.link = null;
        this.straight = straight;
        this.sidingLength = sidingLength;
        this.tracks = 1;
        this.twinX = 0;
        this.twinZ = 0;
        this.station = new int[straight.platforms().size()][];
    }

    /** A straight track's layout, or null where it cannot be set out (such a track is laid in rails). */
    public static MtrLayout ofStraight(me.daddychurchill.CityWorld.integration.StraightTrack track) {
        return ofStraight(track, 0);
    }

    /**
     * As {@link #ofStraight(me.daddychurchill.CityWorld.integration.StraightTrack)}, with a siding {@code siding}
     * blocks long on the track a little past one of its end platforms, where a level stretch has room for it.
     */
    public static MtrLayout ofStraight(me.daddychurchill.CityWorld.integration.StraightTrack track, int siding) {
        try {
            MtrLayout layout = new MtrLayout(track, siding);
            return layout.buildStraight() ? layout : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * As {@link #build}, for one straight track: a node at each end, at each step's top and its ramp's foot, at each end
     * of each platform (a platform rail from one to the other, with no node between), and enough between for no rail
     * to be longer than {@link #SPLIT}.
     */
    private boolean buildStraight() {
        var s = straight;
        int n = s.length() - 1, dir = s.alongX() ? 0 : 2;
        if (n < 8)
            return false;
        int[] want = s.rail().clone(), top = s.rail().clone();
        TreeSet<Integer> at = stops(want, true, true);
        if (!sound(at, want, top)) {
            at = stops(want, true, false);
            if (!sound(at, want, top))
                return false;
        }
        int[] platformOf = new int[n + 1];
        java.util.Arrays.fill(platformOf, -1);
        for (int p = 0; p < s.platforms().size(); p++) {
            var platform = s.platforms().get(p);
            int a = platform.from() - s.from(), b = platform.to() - s.from();
            if (a < 0 || b > n || b <= a)
                return false;
            for (int k = a; k <= b; k++)
                if (want[k] != want[a])
                    return false; // (a platform is level)
            at.removeIf(k -> k > a && k < b);
            at.add(a);
            at.add(b);
            for (int k = a; k < b; k++)
                platformOf[k] = p;
            station[p] = platform.box();
        }
        // a siding, where a train is kept: on a level stretch past the first platform or the last, clear of every one
        int[] window = null;
        if (sidingLength > 0 && s.platforms().size() >= 2) {
            int last = s.platforms().size() - 1;
            int[][] tries = { { 0, 1 }, { 0, -1 }, { last, -1 }, { last, 1 } };
            for (int[] t : tries) {
                var platform = s.platforms().get(t[0]);
                int edge = (t[1] > 0 ? platform.to() : platform.from()) - s.from();
                for (int g = SIDING_GAP; g <= SIDING_REACH && window == null; g++) {
                    int a = t[1] > 0 ? edge + g : edge - g - sidingLength, b = a + sidingLength;
                    if (a < 1 || b > n - 1)
                        break;
                    boolean clear = true;
                    for (int k = a - SIDING_GAP; k <= b + SIDING_GAP && clear; k++)
                        clear = k < 0 || k > n || platformOf[k] < 0 && (k < a || k > b || want[k] == want[a]);
                    if (!clear)
                        continue;
                    TreeSet<Integer> with = new TreeSet<>(at);
                    with.removeIf(k -> k > a && k < b);
                    with.add(a);
                    with.add(b);
                    if (sound(with, want, top)) {
                        window = new int[] { a, b };
                        at = with;
                        sidingEnd = t[0];
                    }
                }
                if (window != null)
                    break;
            }
        }
        // (a node taken out of a platform may leave a rail longer than SPLIT beside it: split it again)
        List<Integer> more = new ArrayList<>();
        Integer before = null;
        final int[] sw = window;
        for (int k : at) {
            if (before != null && sw != null && before == sw[0] && k == sw[1]) {
                before = k;
                continue;
            }
            if (before != null && k - before > SPLIT && platformOf[before] < 0) {
                int pieces = (k - before + SPLIT - 1) / SPLIT;
                for (int q = 1; q < pieces; q++)
                    more.add(before + (int) Math.round((double) (k - before) * q / pieces));
            }
            before = k;
        }
        at.addAll(more);
        before = null;
        Node last = null;
        for (int k : at) {
            Node node = new Node(s.x(s.from() + k), want[k], s.z(s.from() + k), dir);
            nodes.add(node);
            if (before != null) {
                boolean siding = window != null && before == window[0] && k == window[1];
                if (siding)
                    sidingRail = rails.size();
                rails.add(new Rail(last, node, siding ? SIDING : platformOf[before], false));
                for (int j = before; j < k; j++)
                    under(s.x(s.from() + j), s.z(s.from() + j), top[j], eased(want[before], want[k], j - before, k - before));
            }
            before = k;
            last = node;
        }
        for (Node node : nodes)
            put(node.x, node.y, node.z, NODE, (byte) node.dir);
        // each platform's edge, beside the track on its side
        for (int p = 0; p < s.platforms().size(); p++) {
            var platform = s.platforms().get(p);
            int facing = s.alongX() ? (platform.side() > 0 ? 1 : 3) : (platform.side() > 0 ? 0 : 2);
            for (int w = platform.from(); w <= platform.to(); w++) {
                int c = s.across() + platform.side() * 2;
                put(s.alongX() ? w : c, s.railAt(w), s.alongX() ? c : w, PLATFORM, (byte) facing);
            }
        }
        return rails.size() == nodes.size() - 1 && !rails.isEmpty();
    }

    /** What is wrong with a straight track's layout, or null (as {@link #check}). */
    public static String checkStraight(me.daddychurchill.CityWorld.integration.StraightTrack track) {
        return checkStraight(track, 0);
    }

    /** As {@link #checkStraight(me.daddychurchill.CityWorld.integration.StraightTrack)}, laid out with a siding. */
    public static String checkStraight(me.daddychurchill.CityWorld.integration.StraightTrack track, int siding) {
        MtrLayout layout = ofStraight(track, siding), again = ofStraight(track, siding);
        if (layout == null)
            return "no layout";
        if (again == null || !layout.rails.equals(again.rails) || layout.puts != again.puts)
            return "laid out twice, two layouts";
        List<String> wrong = new ArrayList<>();
        Node first = layout.nodes.get(0), last = layout.nodes.get(layout.nodes.size() - 1);
        if (track.alongOf(first.x, first.z) != track.from() || track.alongOf(last.x, last.z) != track.to())
            wrong.add("does not run from the track's first block to its last");
        int broken = 0, longer = 0, platforms = 0, off = 0;
        for (int k = 0; k < layout.rails.size(); k++) {
            Rail rail = layout.rails.get(k);
            if (k > 0 && layout.rails.get(k - 1).b != rail.a)
                broken++;
            int steps = Math.abs(rail.b.x - rail.a.x) + Math.abs(rail.b.z - rail.a.z);
            if (rail.platform < 0 && rail.platform != SIDING && steps > SPLIT)
                longer++;
            if (rail.platform >= 0) {
                platforms++;
                var p = track.platforms().get(rail.platform);
                if (steps != p.to() - p.from() || rail.a.y != rail.b.y)
                    wrong.add("a platform rail of " + steps + " blocks from y " + rail.a.y + " to " + rail.b.y);
            }
        }
        for (Node node : layout.nodes) {
            int rail = track.railAt(track.alongOf(node.x, node.z));
            if (rail == Integer.MIN_VALUE || node.y < rail || node.y > rail + 2)
                off++;
        }
        if (broken > 0)
            wrong.add(broken + " rails that do not begin where the one before ends");
        if (longer > 0)
            wrong.add(longer + " rails longer than " + SPLIT);
        if (platforms != track.platforms().size())
            wrong.add(platforms + " platform rails for " + track.platforms().size() + " platforms");
        if (off > 0)
            wrong.add(off + " nodes off the bed's height");
        if (layout.lowest < -0.05)
            wrong.add("a rail " + (-layout.lowest) + " under the bed");
        if (layout.highest > 2.05)
            wrong.add("a rail " + layout.highest + " over the bed");
        layout.checkSiding(wrong);
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }
}
