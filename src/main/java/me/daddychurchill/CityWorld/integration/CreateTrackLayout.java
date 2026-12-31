package me.daddychurchill.CityWorld.integration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * One line as Create lays track: straights of track blocks along the compass and at 45 degrees, and a curve (a
 * bezier that Create keeps in the block entity of the track block at each of its ends) for every bend and for every
 * change of height. Pure geometry from the line's plan ({@link Railways.Runs} and its cells' beds): no Create class,
 * no block, no world.
 * <p><b>Bends.</b> The planner's bend is an arc of radius 32, which is 23 blocks along the line's first heading.
 * Create's track block entity looks at every column of its curve from the block at the curve's first end, every few
 * seconds, through the real level: a column in a chunk that is not loaded would be loaded on the server thread. A
 * chunk that ticks has its eight neighbours loaded, so a curve that reaches no further than 16 blocks from that block
 * is always safe, and the bend here is the largest that is: {@link #BEND_AXIS} and {@link #BEND_DIAG} put its ends
 * 9.5 blocks before the corner and 6.5 diagonal steps (9.2 blocks) after it, a radius of about 23, and it lies within
 * a block of the planner's arc, on the bed. The end on the compass heading is the curve's first.
 * <p><b>Heights.</b> The plan climbs a block at a time (a vanilla rail's slope). Each step becomes a curve between two
 * level track blocks, {@link #RAMP_AXIS} blocks either side of the step ({@link #RAMP_DIAG} on a diagonal), so the
 * track is never more than half a block off the bed the line was given. A step too near a bend for that is moved to
 * the side where the track runs under the plan's height, never over it (the climb comes late, the descent early, or
 * the bend carries it), and the bed there is taken down to the track ({@link Ballast}).
 * <p>A main line's second track is the first again, {@code twinX, twinZ} to the side, as the rails are.
 */
final class CreateTrackLayout {

    /** A bend's end on the compass heading: the last track block's middle is this far before the corner. */
    static final int BEND_AXIS = 10;
    /** A bend's end on the diagonal: the first diagonal track block is this many steps past the corner. */
    static final int BEND_DIAG = 7;
    /** A ramp's reach either side of a step in the bed, in track blocks. */
    static final int RAMP_AXIS = 5, RAMP_DIAG = 4;
    /** The longest curve, in blocks along either axis: see the class comment. */
    static final int CURVE_MAX = 16;
    /**
     * How far either side of a track its bed and shoulders reach, in blocks: where the track runs under the line's own
     * height, the bed (and the shoulders' ground, and between a main line's two tracks) gives way this far across, so
     * nothing of it stands over the track (the owner's "excess gravels" on a bend that climbs).
     */
    static final int BED_REACH = 2;

    /** One track block. {@code shape}: Create's own name of it ("xo", "zo", "pd", "nd"). */
    static final class Piece {
        final int x, y, z, track;
        /** Its place along its track, counted from station A. */
        int index;
        final String shape;
        final List<Curve> curves = new ArrayList<>(2);
        /** Filled in by the kit: the block state, and the block entity's NBT where it has curves. */
        Object state, tag;

        Piece(int x, int y, int z, String shape, int track) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.shape = shape;
            this.track = track;
        }

        boolean turn() {
            return !curves.isEmpty();
        }

        BlockPos pos() {
            return new BlockPos(x, y, z);
        }
    }

    /**
     * A curve as one of its two ends keeps it: the block at its other end, where it starts here and there, and the
     * heading into the curve from each end (level, unit length).
     */
    record Curve(BlockPos other, double sx, double sy, double sz, double tx, double ty, double tz, double ax, double az,
            double bx, double bz, boolean primary) {
    }

    /**
     * The bed where the track is not at the line's own height: the bed's block at x, y, z is taken out
     * ({@link #AIR}: the track a block under) or made a slab ({@link #SLAB}: half a block under), or a slab is laid
     * on the bed at x, y, z ({@link #FILL}: the track more than half a block over it, in a bend that carries a step).
     */
    record Ballast(int x, int y, int z, int how) {
    }

    static final int AIR = 0, SLAB = 1, FILL = 2;
    /** As {@link #SLAB}, with the track more than half a block under the bed's top: a shoulder's ground gives way whole. */
    static final int DEEP = 3;

    /** A station block: where it stands, the track block it marks, and which way a train is built from there. */
    record Stop(int x, int y, int z, int tx, int ty, int tz, boolean positive, int end, int track, String name, int room) {

        /** A stop whose platform's room is not counted (a main line's: its platform holds its train). */
        Stop(int x, int y, int z, int tx, int ty, int tz, boolean positive, int end, int track, String name) {
            this(x, y, z, tx, ty, tz, positive, end, track, name, -1);
        }
    }

    /** A place Create will put a node of its graph: the track block there, and the node's place. */
    record Anchor(Piece piece, double x, double y, double z) {
    }

    final Map<Long, Piece> pieces = new HashMap<>();
    final Map<Long, List<Piece>> byChunk = new HashMap<>();
    final Map<Long, List<Ballast>> ballast = new HashMap<>();
    final List<Stop> stops = new ArrayList<>();
    /** Each track's blocks in order from station A, and the places of its graph's nodes in the same order. */
    final List<List<Piece>> tracks = new ArrayList<>();
    final List<List<Anchor>> anchors = new ArrayList<>();
    int bends, ramps, pushed, raised, filled, lowered, slabs;
    double length;

    private final Railways.Link link;
    /** Or a straight track of CityWorld's own land ({@link #ofStraight}): then {@code link} is null. */
    final StraightTrack straight;
    private final Map<Long, Integer> cellAt = new HashMap<>();

    private static long column(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    /** One straight run of track blocks, in order: world columns, the step from one to the next, heights. */
    private static final class Run {
        final List<int[]> at = new ArrayList<>();
        int dx, dz;
        int[] h;
        final List<int[]> windows = new ArrayList<>();

        boolean diagonal() {
            return dx != 0 && dz != 0;
        }
    }

    /** The line's layout, or null where it has not the room for one (a line that short is not planned). */
    static CreateTrackLayout of(Railways.Link link) {
        CreateTrackLayout layout = new CreateTrackLayout(link);
        for (int t = 0; t < (link.twin() ? 2 : 1); t++)
            if (!layout.track(t))
                return null;
        layout.stations();
        return layout;
    }

    private CreateTrackLayout(Railways.Link link) {
        this.link = link;
        this.straight = null;
        for (int i = 0; i < link.cells(); i++)
            cellAt.putIfAbsent(column(link.x()[i], link.z()[i]), i);
    }

    /**
     * What is wrong with this line's layout, or null: each track one unbroken run of blocks and curves from the first
     * cell to the last, no curve reaching past the chunks beside its first end's, no track block off its bed's height
     * by more than a block or over it at all, the two tracks clear of each other, a station block for each track at
     * each end, and the same layout made twice.
     */
    static String check(Railways.Link link) {
        CreateTrackLayout layout = of(link), again = of(link);
        if (layout == null)
            return "no layout";
        if (again == null || !layout.pieces.keySet().equals(again.pieces.keySet()))
            return "laid out twice, two layouts";
        int n = link.cells(), tracks = link.twin() ? 2 : 1;
        if (layout.tracks.size() != tracks)
            return layout.tracks.size() + " tracks for a line of " + tracks;
        List<String> wrong = new ArrayList<>();
        for (int t = 0; t < tracks; t++) {
            List<Piece> order = layout.tracks.get(t);
            int ox = t * link.twinX(), oz = t * link.twinZ();
            Piece first = order.get(0), last = order.get(order.size() - 1);
            if (first.x != link.x()[0] + ox || first.z != link.z()[0] + oz || last.x != link.x()[n - 1] + ox
                    || last.z != link.z()[n - 1] + oz)
                wrong.add("track " + t + " does not run from the line's first cell to its last");
            int gaps = 0, far = 0, off = 0, over = 0, lone = 0;
            for (int k = 0; k < order.size(); k++) {
                Piece p = order.get(k);
                int bed = layout.bedAt(p.x - ox, p.z - oz);
                if (Math.abs(p.y - (bed + 1)) > 1)
                    off++;
                if (p.y > bed + 1)
                    over++;
                for (Curve c : p.curves) {
                    Piece q = layout.pieces.get(c.other().asLong());
                    boolean back = false;
                    if (q != null)
                        for (Curve r : q.curves)
                            back |= r.other().equals(p.pos()) && r.primary() != c.primary();
                    if (!back)
                        lone++;
                    // Create reads every column of a curve from its first end's block: none past the chunks beside it
                    if (c.primary()) {
                        double x0 = Math.min(c.sx(), c.tx()), x1 = Math.max(c.sx(), c.tx()) - 1e-6;
                        double z0 = Math.min(c.sz(), c.tz()), z1 = Math.max(c.sz(), c.tz()) - 1e-6;
                        if (((int) Math.floor(x0) >> 4) < (p.x >> 4) - 1 || ((int) Math.floor(x1) >> 4) > (p.x >> 4) + 1
                                || ((int) Math.floor(z0) >> 4) < (p.z >> 4) - 1 || ((int) Math.floor(z1) >> 4) > (p.z >> 4) + 1)
                            far++;
                    }
                }
                if (k == 0)
                    continue;
                Piece b = order.get(k - 1);
                boolean beside = b.y == p.y && b.shape.equals(p.shape) && Math.abs(b.x - p.x) <= 1 && Math.abs(b.z - p.z) <= 1
                        && (p.shape.equals("xo") ? b.z == p.z && b.x != p.x
                                : p.shape.equals("zo") ? b.x == p.x && b.z != p.z
                                        : (p.x - b.x) * (p.z - b.z) == (p.shape.equals("pd") ? 1 : -1));
                boolean curved = false;
                for (Curve c : b.curves)
                    curved |= c.other().equals(p.pos());
                if (!beside && !curved)
                    gaps++;
            }
            if (gaps > 0 || lone > 0)
                wrong.add("track " + t + " is not one track: " + gaps + " blocks joined to the one before by nothing, " + lone
                        + " curves kept at one end only");
            if (far > 0)
                wrong.add("track " + t + ": " + far + " curves reach past the chunks beside their first end");
            if (off > 0 || over > 0)
                wrong.add("track " + t + ": " + off + " track blocks more than a block off the bed, " + over + " over it");
            int stops = 0;
            for (Stop stop : layout.stops)
                if (stop.track() == t && layout.pieces.containsKey(BlockPos.asLong(stop.tx(), stop.ty(), stop.tz())))
                    stops++;
            if (stops != 2)
                wrong.add("track " + t + " has " + stops + " station blocks that mark a track block, not 2");
        }
        if (tracks == 2) {
            int touching = 0;
            for (Piece p : layout.tracks.get(1))
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        for (int dy = -1; dy <= 1; dy++) {
                            Piece q = layout.pieces.get(BlockPos.asLong(p.x + dx, p.y + dy, p.z + dz));
                            if (q != null && q.track == 0)
                                touching++;
                        }
            if (touching > 0)
                wrong.add(touching + " track blocks of the second track touch the first");
        }
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }

    /** Whether this column of the FIRST track is a cell of the plan or beside one. */
    private boolean onBed(int x, int z) {
        if (straight != null)
            return Math.abs(straight.acrossOf(x, z)) <= 1 && straight.railAt(straight.alongOf(x, z)) != Integer.MIN_VALUE;
        for (int ox = -1; ox <= 1; ox++)
            for (int oz = -1; oz <= 1; oz++)
                if (cellAt.containsKey(column(x + ox, z + oz)))
                    return true;
        return false;
    }

    /** The bed of the plan's cell at, or nearest to, this column of the FIRST track; MIN_VALUE where there is none near. */
    private int bedAt(int x, int z) {
        if (straight != null) {
            int rail = Math.abs(straight.acrossOf(x, z)) > 3 ? Integer.MIN_VALUE : straight.railAt(straight.alongOf(x, z));
            return rail == Integer.MIN_VALUE ? rail : rail - 1;
        }
        Integer i = cellAt.get(column(x, z));
        for (int r = 1; i == null && r <= 2; r++)
            for (int ox = -r; ox <= r && i == null; ox++)
                for (int oz = -r; oz <= r && i == null; oz++)
                    if (Math.abs(ox) + Math.abs(oz) == r)
                        i = cellAt.get(column(x + ox, z + oz));
        for (int r = 2; i == null && r <= 3; r++)
            for (int ox = -r; ox <= r && i == null; ox++)
                for (int oz = -r; oz <= r && i == null; oz++)
                    i = cellAt.get(column(x + ox, z + oz));
        return i == null ? Integer.MIN_VALUE : link.bed()[i];
    }

    private boolean track(int t) {
        Railways.Runs plan = link.runs();
        int ox = t * link.twinX(), oz = t * link.twinZ();
        boolean ax = plan.alongX();
        int su = plan.su(), m = plan.shift(), sm = Integer.signum(m);
        List<Run> runs = new ArrayList<>();
        if (m == 0) {
            runs.add(straight(ax, plan.startA(), plan.startB(), su, plan.acrossA()));
        } else {
            if (Math.abs(m) < 2 * BEND_DIAG)
                return false;
            runs.add(straight(ax, plan.startA(), plan.corner1() - su * BEND_AXIS, su, plan.acrossA()));
            Run diagonal = new Run();
            diagonal.dx = ax ? su : sm;
            diagonal.dz = ax ? sm : su;
            for (int k = BEND_DIAG; k <= Math.abs(m) - BEND_DIAG; k++) {
                int al = plan.corner1() + su * k, ac = plan.acrossA() + sm * k;
                diagonal.at.add(ax ? new int[] { al, ac } : new int[] { ac, al });
            }
            runs.add(diagonal);
            runs.add(straight(ax, plan.corner2() + su * BEND_AXIS, plan.startB(), su, plan.acrossB()));
        }
        for (Run run : runs) {
            if (run.at.size() < 2)
                return false;
            run.h = new int[run.at.size()];
            for (int k = 0; k < run.h.length; k++) {
                int bed = bedAt(run.at.get(k)[0], run.at.get(k)[1]);
                if (bed == Integer.MIN_VALUE)
                    return false;
                run.h[k] = bed + 1;
            }
            ramps(run);
        }
        // the track blocks, in order, and the curves between them
        List<Piece> order = new ArrayList<>();
        List<Anchor> nodes = new ArrayList<>();
        Piece before = null;
        Run beforeRun = null;
        for (Run run : runs) {
            String shape = !run.diagonal() ? (run.dx != 0 ? "xo" : "zo") : (run.dx * run.dz > 0 ? "pd" : "nd");
            int n = run.at.size(), w = 0;
            Piece[] made = new Piece[n];
            for (int k = 0; k < n; k++) {
                while (w < run.windows.size() && run.windows.get(w)[1] <= k)
                    w++;
                if (w < run.windows.size() && k > run.windows.get(w)[0] && k < run.windows.get(w)[1])
                    continue; // under a ramp's curve
                Piece piece = new Piece(run.at.get(k)[0] + ox, run.h[k], run.at.get(k)[1] + oz, shape, t);
                made[k] = piece;
                int bed = bedAt(run.at.get(k)[0], run.at.get(k)[1]);
                if (piece.y < bed + 1) {
                    // a block of track under the plan's height: the bed's own block gives way to it, and the bed and
                    // shoulders across from it, each column by its own bed
                    for (int side = 0; side < 4; side++)
                        ballast(piece.x + Railways.DX[side], bed, piece.z + Railways.DZ[side], 1);
                    for (int dx = -BED_REACH; dx <= BED_REACH; dx++)
                        for (int dz = -BED_REACH; dz <= BED_REACH; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= 1)
                                continue;
                            int there = bedAt(piece.x + dx - ox, piece.z + dz - oz);
                            if (there != Integer.MIN_VALUE && there + 1 > piece.y)
                                ballast(piece.x + dx, there, piece.z + dz, there + 1 - piece.y);
                        }
                } else if (piece.y > bed + 1)
                    raised++;
            }
            Piece first = made[0], last = made[n - 1];
            if (before != null) {
                // the bend: its first end is the one on the compass heading
                curve(before, beforeRun.dx, beforeRun.dz, first, -run.dx, -run.dz, !beforeRun.diagonal(), ox, oz);
                bends++;
            } else
                nodes.add(new Anchor(first, first.x + 0.5 - 0.5 * run.dx, first.y, first.z + 0.5 - 0.5 * run.dz));
            for (int[] window : run.windows) {
                curve(made[window[0]], run.dx, run.dz, made[window[1]], -run.dx, -run.dz, true, ox, oz);
                ramps++;
            }
            for (int k = 0; k < n; k++) {
                Piece piece = made[k];
                if (piece == null)
                    continue;
                piece.index = order.size();
                order.add(piece);
                length += run.diagonal() ? Math.sqrt(2) : 1;
                // where Create puts a node of its own on a straight: every sixteenth block's low face (a diagonal's
                // low-x corner); and at each end of a curve
                if (!piece.turn()) {
                    if (shape.equals("xo") && (piece.x & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x, piece.y, piece.z + 0.5));
                    else if (shape.equals("zo") && (piece.z & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x + 0.5, piece.y, piece.z));
                    else if (run.diagonal() && (piece.x & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x, piece.y, shape.equals("pd") ? piece.z : piece.z + 1));
                } else
                    for (Curve c : piece.curves)
                        nodes.add(new Anchor(piece, c.sx, c.sy, c.sz));
            }
            before = last;
            beforeRun = run;
        }
        Run end = runs.get(runs.size() - 1);
        nodes.add(new Anchor(before, before.x + 0.5 + 0.5 * end.dx, before.y, before.z + 0.5 + 0.5 * end.dz));
        for (Piece piece : order) {
            pieces.put(BlockPos.asLong(piece.x, piece.y, piece.z), piece);
            byChunk.computeIfAbsent(ChunkPos.asLong(piece.x >> 4, piece.z >> 4), k -> new ArrayList<>()).add(piece);
        }
        tracks.add(order);
        anchors.add(nodes);
        return true;
    }

    private static Run straight(boolean alongX, int from, int to, int su, int across) {
        Run run = new Run();
        run.dx = alongX ? su : 0;
        run.dz = alongX ? 0 : su;
        for (int al = from; su > 0 ? al <= to : al >= to; al += su)
            run.at.add(alongX ? new int[] { al, across } : new int[] { across, al });
        return run;
    }

    /** The curves that take a run up and down its steps: {@code run.windows}, each from one level block to another. */
    private void ramps(Run run) {
        int[] h = run.h;
        int n = h.length;
        for (int half = run.diagonal() ? RAMP_DIAG : RAMP_AXIS; half >= 1; half--) {
            List<int[]> windows = run.windows;
            again: while (true) {
                windows.clear();
                for (int j = 0; j < n - 1; j++) {
                    if (h[j] == h[j + 1])
                        continue;
                    boolean up = h[j + 1] > h[j];
                    int s = j - half, e = j + 1 + half, len = e - s;
                    if (s < 0 || e > n - 1) {
                        if (up && s < 0 && len <= n - 1) {
                            s = 0; // the climb comes late: the track under the bed's height meanwhile
                            e = len;
                        } else if (!up && e > n - 1 && len <= n - 1) {
                            e = n - 1; // the descent comes early
                            s = e - len;
                        } else if (up) {
                            // no room: the run stays low to its end, and the bend after it climbs
                            for (int k = j + 1; k < n; k++)
                                h[k] = h[j];
                            pushed++;
                            continue again;
                        } else {
                            for (int k = 0; k <= j; k++)
                                h[k] = h[j + 1];
                            pushed++;
                            continue again;
                        }
                    }
                    if (!windows.isEmpty() && s <= windows.get(windows.size() - 1)[1])
                        windows.get(windows.size() - 1)[1] = Math.max(windows.get(windows.size() - 1)[1], e);
                    else
                        windows.add(new int[] { s, e });
                }
                break;
            }
            boolean fits = true;
            for (int[] w : windows)
                fits &= w[1] - w[0] - 1 <= CURVE_MAX;
            if (fits)
                break;
        }
    }

    /**
     * A curve from the end of {@code a} that faces {@code (adx, adz)} to the end of {@code b} that faces
     * {@code (bdx, bdz)}, kept at both; {@code aFirst}: which end is the curve's first. And the bed under it, where
     * the curve runs below the line's own.
     */
    private void curve(Piece a, int adx, int adz, Piece b, int bdx, int bdz, boolean aFirst, int ox, int oz) {
        double sx = a.x + 0.5 + 0.5 * adx, sz = a.z + 0.5 + 0.5 * adz, tx = b.x + 0.5 + 0.5 * bdx, tz = b.z + 0.5 + 0.5 * bdz;
        double al = Math.hypot(adx, adz), bl = Math.hypot(bdx, bdz);
        double ax = adx / al, az = adz / al, bx = bdx / bl, bz = bdz / bl;
        a.curves.add(new Curve(b.pos(), sx, a.y, sz, tx, b.y, tz, ax, az, bx, bz, aFirst));
        b.curves.add(new Curve(a.pos(), tx, b.y, tz, sx, a.y, sz, bx, bz, ax, az, !aFirst));
        // the handles, as Create works them out (BezierConnection: a third of the way for two ends in line, else by
        // the radius of the turn)
        double handle;
        double turn = Math.acos(Math.max(-1, Math.min(1, -(ax * bx + az * bz))));
        double span = Math.sqrt((tx - sx) * (tx - sx) + (b.y - a.y) * (b.y - a.y) + (tz - sz) * (tz - sz));
        if (turn < 1e-3)
            handle = span / 3;
        else {
            // where the two ends' normals meet: s + p * (-az, ax) = t + q * (-bz, bx)
            double det = az * bx - bz * ax;
            double rx = tx - sx, rz = tz - sz;
            double q = Math.abs(det) < 1e-9 ? span : (-az * rz - ax * rx) / det;
            handle = Math.abs(q) * 4 / 3 * Math.tan(turn / 4);
        }
        double c1x = sx + ax * handle, c1z = sz + az * handle, c2x = tx + bx * handle, c2z = tz + bz * handle;
        int samples = Math.max(8, (int) Math.ceil(span * 4));
        Map<Long, double[]> under = new HashMap<>();
        for (int i = 0; i <= samples; i++) {
            double u = i / (double) samples, v = 1 - u;
            double px = v * v * v * sx + 3 * v * v * u * c1x + 3 * v * u * u * c2x + u * u * u * tx;
            double pz = v * v * v * sz + 3 * v * v * u * c1z + 3 * v * u * u * c2z + u * u * u * tz;
            double py = v * v * v * a.y + 3 * v * v * u * a.y + 3 * v * u * u * b.y + u * u * u * b.y;
            double dx = 3 * v * v * (c1x - sx) + 6 * v * u * (c2x - c1x) + 3 * u * u * (tx - c2x);
            double dz = 3 * v * v * (c1z - sz) + 6 * v * u * (c2z - c1z) + 3 * u * u * (tz - c2z);
            double dl = Math.max(1e-9, Math.hypot(dx, dz));
            int fx = (int) Math.floor(px), fz = (int) Math.floor(pz);
            for (int cx = fx - BED_REACH; cx <= fx + BED_REACH; cx++)
                for (int cz = fz - BED_REACH; cz <= fz + BED_REACH; cz++) {
                // each column by the bed of the plan's cell nearest to it (a step in the bed lies across the track);
                // the bed itself (a cell and the column each side of it: within a block and a half of the curve), and
                // out to the shoulders (two and a half), which give way only where they would stand over the track
                // (the kit leaves a viaduct's parapet and a bore's lining)
                double off = Math.hypot(cx + 0.5 - px, cz + 0.5 - pz);
                boolean inner = off <= 1.5;
                if (off > BED_REACH + 0.5 || inner && !onBed(cx - ox, cz - oz))
                    continue;
                int bed = bedAt(cx - ox, cz - oz);
                if (bed == Integer.MIN_VALUE)
                    continue;
                double below = bed + 1 - py;
                if (!inner && below < 0.25)
                    continue; // (out on the shoulder, only where it would stand over the track)
                double[] was = under.get(column(cx, cz));
                if (was == null || below > was[0])
                    under.put(column(cx, cz), new double[] { below, bed, cx, cz });
            }
        }
        for (double[] col : under.values())
            ballast((int) col[2], (int) col[1], (int) col[3], col[0]);
    }

    /** The bed's block at x, y, z with the track {@code below} the line's own height over it (negative: above it). */
    private void ballast(int x, int y, int z, double below) {
        if (below < 0.25 && below > -0.6)
            return;
        int how = below >= 0.75 ? AIR : below >= 0.5 ? DEEP : below >= 0.25 ? SLAB : FILL;
        if (how == FILL)
            y++;
        List<Ballast> list = ballast.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            Ballast was = list.get(i);
            if (was.x() == x && was.z() == z && was.y() == y) {
                if ((was.how() == SLAB || was.how() == DEEP) && how != FILL && deeper(how) > deeper(was.how()))
                    list.set(i, new Ballast(x, y, z, how));
                return;
            }
        }
        list.add(new Ballast(x, y, z, how));
        if (how == SLAB || how == DEEP)
            slabs++;
        else if (how == AIR)
            lowered++;
        else
            filled++;
    }

    private static int deeper(int how) {
        return how == AIR ? 3 : how == DEEP ? 2 : how == SLAB ? 1 : 0;
    }

    /**
     * A station block for each track at each end: on the platform's edge, three cells in from the buffer, marking the
     * track block beside it; a train is built from there away from the buffer, so one that arrives stops with its
     * front at the mark.
     */
    private void stations() {
        int n = link.cells();
        Railways.Runs plan = link.runs();
        for (int end = 0; end < 2; end++) {
            int i = end == 0 ? 3 : n - 4;
            int p = end == 0 ? link.platformA() : link.platformB();
            int twinToCity = link.twinX() * Railways.DX[p] + link.twinZ() * Railways.DZ[p];
            for (int t = 0; t < tracks.size(); t++) {
                int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ(), y = link.bed()[i] + 1;
                if (!pieces.containsKey(BlockPos.asLong(x, y, z)))
                    continue;
                // the platform on this track's own outer side: the city's for a single track
                int side = !link.twin() || (twinToCity > 0) == (t == 1) ? p : (p + 2) % 4;
                int sx = x + 2 * Railways.DX[side], sz = z + 2 * Railways.DZ[side];
                boolean positive = end == 0 ? plan.su() > 0 : plan.su() < 0;
                stops.add(new Stop(sx, y + 1, sz, x, y, z, positive, end, t, null));
            }
        }
    }

    // --- a subway line (MetroLine) -----------------------------------------------------------------------------------

    /**
     * A subway line's layout: a track block on every cell of a straight, and round a bend (and an interchange's loop)
     * a curve from the edge block where the bend begins to the edge block where it ends, inside the one chunk, so Create
     * never reads past the chunks beside a curve's first end. Where a loop's curve runs under the floor it was given
     * (it eases from one height to the other) the floor gives way ({@link Ballast}). A station block on the platform,
     * two from each track, a third and two thirds of the way along each hall (the line's first hall's facing on toward
     * the other end, its last's back toward the first).
     */
    /**
     * A subway hall's name for Create (its stations, and a timetable, go by name): the station's own, but where both
     * halls of a line are called the same (two stations on one street) each is told apart by its side: "West" and "East"
     * (or "North" and "South"), so the line's timetable has two places to go to.
     */
    static String stopName(MetroLine line, int h) {
        MetroLine.Hall hall = line.halls.get(h);
        if (line.halls.size() != 2 || !line.halls.get(0).name().equals(line.halls.get(1).name()))
            return hall.name();
        MetroLine.Hall other = line.halls.get(1 - h);
        boolean low = hall.alongX() ? hall.stationX() < other.stationX() : hall.stationZ() < other.stationZ();
        return hall.name() + (hall.alongX() ? low ? " West" : " East" : low ? " North" : " South");
    }

    static CreateTrackLayout ofMetro(MetroLine line) {
        CreateTrackLayout layout = new CreateTrackLayout((StraightTrack) null);
        for (int t = 0; t < line.tracks.size(); t++) {
            List<MetroLine.Cell> cells = line.tracks.get(t);
            if (cells.size() < 2)
                return null;
            List<Piece> order = new ArrayList<>();
            List<Anchor> nodes = new ArrayList<>();
            Piece before = null;
            MetroLine.Cell was = null;
            for (MetroLine.Cell c : cells) {
                int dx = MetroLine.DX[c.dir()], dz = MetroLine.DZ[c.dir()];
                Piece piece = new Piece(c.x(), c.y(), c.z(), !MetroLine.diagonal(c.dir()) ? (dx != 0 ? "xo" : "zo")
                        : dx * dz > 0 ? "pd" : "nd", t);
                if (c.curve() == 2 && before != null)
                    layout.metroCurve(before, MetroLine.DX[was.dir()], MetroLine.DZ[was.dir()], piece, -dx, -dz);
                piece.index = order.size();
                order.add(piece);
                layout.length += MetroLine.diagonal(c.dir()) ? Math.sqrt(2) : 1;
                before = piece;
                was = c;
            }
            for (int k = 0; k < order.size(); k++) {
                Piece piece = order.get(k);
                MetroLine.Cell c = cells.get(k);
                if (k == 0)
                    nodes.add(new Anchor(piece, piece.x + 0.5 - 0.5 * MetroLine.DX[c.dir()], piece.y,
                            piece.z + 0.5 - 0.5 * MetroLine.DZ[c.dir()]));
                if (!piece.turn()) {
                    if (piece.shape.equals("xo") && (piece.x & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x, piece.y, piece.z + 0.5));
                    else if (piece.shape.equals("zo") && (piece.z & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x + 0.5, piece.y, piece.z));
                    else if ((piece.shape.equals("pd") || piece.shape.equals("nd")) && (piece.x & 15) == 0)
                        nodes.add(new Anchor(piece, piece.x, piece.y, piece.shape.equals("pd") ? piece.z : piece.z + 1));
                } else
                    for (Curve curve : piece.curves)
                        nodes.add(new Anchor(piece, curve.sx(), curve.sy(), curve.sz()));
                if (k == order.size() - 1)
                    nodes.add(new Anchor(piece, piece.x + 0.5 + 0.5 * MetroLine.DX[c.dir()], piece.y,
                            piece.z + 0.5 + 0.5 * MetroLine.DZ[c.dir()]));
            }
            for (Piece piece : order) {
                layout.pieces.put(BlockPos.asLong(piece.x, piece.y, piece.z), piece);
                layout.byChunk.computeIfAbsent(ChunkPos.asLong(piece.x >> 4, piece.z >> 4), k -> new ArrayList<>()).add(piece);
            }
            layout.tracks.add(order);
            layout.anchors.add(nodes);
        }
        if (!line.loop)
            for (int h = 0; h < line.halls.size(); h++) {
                MetroLine.Hall hall = line.halls.get(h);
                for (int t = 0; t < layout.tracks.size(); t++) {
                    List<MetroLine.Cell> in = new ArrayList<>();
                    for (MetroLine.Cell c : line.tracks.get(t))
                        if (c.hall() == h)
                            in.add(c);
                    if (in.isEmpty())
                        continue;
                    // the mark: a train arriving stops with its front there, its cars standing back toward the line
                    // (as one is built: Stop.positive); a through hall's two lines each in their own half of it, the mark
                    // two in from the hall's middle (so two lines' trains never stand on the same blocks), an end hall's three in
                    // from its outer end (the buffers, or the loop)
                    int sign = hall.onwardPositive() ? 1 : -1;
                    boolean ax = hall.alongX();
                    int markAlong;
                    if (h < line.through.size() && line.through.get(h)) {
                        // (both lines of a through hall run its whole length: its middle divides it between them)
                        int mid = ((ax ? hall.x0() : hall.z0()) + (ax ? hall.x1() : hall.z1()) + 1) / 2;
                        markAlong = sign > 0 ? mid + 2 : mid - 3;
                    } else {
                        int outer = sign > 0 ? Integer.MAX_VALUE : Integer.MIN_VALUE;
                        for (MetroLine.Cell k : in)
                            outer = sign > 0 ? Math.min(outer, ax ? k.x() : k.z()) : Math.max(outer, ax ? k.x() : k.z());
                        markAlong = outer + 2 * sign;
                    }
                    MetroLine.Cell c = null;
                    int room = 0;
                    for (MetroLine.Cell k : in) {
                        int along = ax ? k.x() : k.z();
                        if (along == markAlong)
                            c = k;
                        else if ((along - markAlong) * sign > 0)
                            room++;
                    }
                    if (c == null) // (as before: a third of the way along, or two thirds)
                        c = in.get(Math.min(in.size() - 1, in.size() * (hall.end() == 0 ? 1 : 2) / 3));
                    int across = hall.alongX() ? c.z() & 15 : c.x() & 15;
                    int out = across < 8 ? -2 : 2;
                    int sx = c.x() + (hall.alongX() ? 0 : out), sz = c.z() + (hall.alongX() ? out : 0);
                    layout.stops.add(new Stop(sx, c.y() + 1, sz, c.x(), c.y(), c.z(), hall.onwardPositive(), hall.end(), t,
                            stopName(line, h), room));
                }
            }
        return layout;
    }

    /**
     * A curve kept at both ends, from {@code a}'s end facing {@code (adx, adz)} to {@code b}'s facing {@code (bdx, bdz)},
     * {@code a}'s end the first; and where it runs under the floor between two heights, the floor given way under it.
     */
    private void metroCurve(Piece a, int adx, int adz, Piece b, int bdx, int bdz) {
        double sx = a.x + 0.5 + 0.5 * adx, sz = a.z + 0.5 + 0.5 * adz, tx = b.x + 0.5 + 0.5 * bdx, tz = b.z + 0.5 + 0.5 * bdz;
        double al = Math.hypot(adx, adz), bl = Math.hypot(bdx, bdz);
        double ax = adx / al, az = adz / al, bx = bdx / bl, bz = bdz / bl;
        // its first end: the earlier, unless only the later keeps it within the chunks beside it (a long bend's curve
        // crosses a chunk or two; Create reads every column of a curve from its first end's block)
        boolean aFirst = MetroLine.keptBy(a.x, a.z, sx, sz, tx, tz) || !MetroLine.keptBy(b.x, b.z, sx, sz, tx, tz);
        a.curves.add(new Curve(b.pos(), sx, a.y, sz, tx, b.y, tz, ax, az, bx, bz, aFirst));
        b.curves.add(new Curve(a.pos(), tx, b.y, tz, sx, a.y, sz, bx, bz, ax, az, !aFirst));
        bends++;
        if (a.y == b.y)
            return;
        ramps++;
        // the floor under it: a straight track's height eased from one end to the other, as Create draws it; the floor
        // between was the rails' staircase, a block at a time on the curve's two arms
        double handle = MetroLine.handle(sx, sz, ax, az, tx, tz, bx, bz, b.y - a.y);
        double c1x = sx + ax * handle, c1z = sz + az * handle, c2x = tx + bx * handle, c2z = tz + bz * handle;
        Map<Long, int[]> cut = new HashMap<>();
        int samples = 64;
        for (int i = 0; i <= samples; i++) {
            double u = i / (double) samples, v = 1 - u;
            double px = v * v * v * sx + 3 * v * v * u * c1x + 3 * v * u * u * c2x + u * u * u * tx;
            double pz = v * v * v * sz + 3 * v * v * u * c1z + 3 * v * u * u * c2z + u * u * u * tz;
            double py = v * v * v * a.y + 3 * v * v * u * a.y + 3 * v * u * u * b.y + u * u * u * b.y;
            int fx = (int) Math.floor(px), fz = (int) Math.floor(pz), fy = (int) Math.floor(py + 0.0625);
            int[] was = cut.get(BlockPos.asLong(fx, 0, fz));
            if (was == null || fy < was[2])
                cut.put(BlockPos.asLong(fx, 0, fz), new int[] { fx, fz, fy });
        }
        for (int[] c : cut.values())
            ballast.computeIfAbsent(ChunkPos.asLong(c[0] >> 4, c[1] >> 4), k -> new ArrayList<>())
                    .add(new Ballast(c[0], c[2], c[1], AIR));
    }

    // --- a straight track: the railways of CityWorld's own land ---------------------------------------------------------

    /**
     * How far either side of a step in a straight track's bed its ramp reaches, in track blocks; steps closer than
     * twice this are one ramp, which is laid as one curve, or as a few of at most {@link #CURVE_MAX} blocks end to end
     * (a viaduct's ramp climbs a block in four over one or two chunks).
     */
    static final int RAMP_STRAIGHT = RAMP_AXIS;

    private CreateTrackLayout(StraightTrack straight) {
        this.link = null;
        this.straight = straight;
    }

    /** A straight track's layout, or null where it is too short for one. */
    static CreateTrackLayout ofStraight(StraightTrack track) {
        if (track.length() < 8)
            return null;
        CreateTrackLayout layout = new CreateTrackLayout(track);
        layout.straightTrack();
        layout.straightStations();
        return layout;
    }

    private void straightTrack() {
        StraightTrack s = straight;
        Run run = straight(s.alongX(), s.from(), s.to(), 1, s.across());
        run.h = s.rail().clone();
        straightRamps(run);
        String shape = s.alongX() ? "xo" : "zo";
        int n = run.at.size(), w = 0;
        Piece[] made = new Piece[n];
        for (int k = 0; k < n; k++) {
            while (w < run.windows.size() && run.windows.get(w)[1] <= k)
                w++;
            if (w < run.windows.size() && k > run.windows.get(w)[0] && k < run.windows.get(w)[1])
                continue; // under a ramp's curve
            made[k] = new Piece(run.at.get(k)[0], run.h[k], run.at.get(k)[1], shape, 0);
        }
        List<Anchor> nodes = new ArrayList<>();
        Piece first = made[0], last = made[n - 1];
        nodes.add(new Anchor(first, first.x + 0.5 - 0.5 * run.dx, first.y, first.z + 0.5 - 0.5 * run.dz));
        for (int[] window : run.windows) {
            curve(made[window[0]], run.dx, run.dz, made[window[1]], -run.dx, -run.dz, true, 0, 0);
            ramps++;
        }
        List<Piece> order = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            Piece piece = made[k];
            if (piece == null)
                continue;
            piece.index = order.size();
            order.add(piece);
            length++;
            if (!piece.turn()) {
                if (shape.equals("xo") && (piece.x & 15) == 0)
                    nodes.add(new Anchor(piece, piece.x, piece.y, piece.z + 0.5));
                else if (shape.equals("zo") && (piece.z & 15) == 0)
                    nodes.add(new Anchor(piece, piece.x + 0.5, piece.y, piece.z));
            } else
                for (Curve c : piece.curves)
                    nodes.add(new Anchor(piece, c.sx, c.sy, c.sz));
        }
        nodes.add(new Anchor(last, last.x + 0.5 + 0.5 * run.dx, last.y, last.z + 0.5 + 0.5 * run.dz));
        for (Piece piece : order) {
            pieces.put(BlockPos.asLong(piece.x, piece.y, piece.z), piece);
            byChunk.computeIfAbsent(ChunkPos.asLong(piece.x >> 4, piece.z >> 4), k -> new ArrayList<>()).add(piece);
        }
        tracks.add(order);
        anchors.add(nodes);
    }

    /**
     * A straight track's ramps: its steps in runs of one way (up or down) with less than twice
     * {@link #RAMP_STRAIGHT} level blocks between them, each run from {@link #RAMP_STRAIGHT} before its first step to as
     * far after its last, cut into curves of at most {@link #CURVE_MAX} blocks end to end; where two runs come closer
     * than that, they part in the middle of the level stretch between them. Never past either end of the track.
     */
    private void straightRamps(Run run) {
        int[] h = run.h;
        int n = h.length, pad = RAMP_STRAIGHT;
        List<int[]> zones = new ArrayList<>(); // {first step, last step, way}
        for (int j = 0; j < n - 1; j++) {
            if (h[j] == h[j + 1])
                continue;
            int way = Integer.signum(h[j + 1] - h[j]);
            int[] last = zones.isEmpty() ? null : zones.get(zones.size() - 1);
            if (last != null && last[2] == way && j - last[1] <= 2 * pad)
                last[1] = j;
            else
                zones.add(new int[] { j, j, way });
        }
        for (int i = 0; i < zones.size(); i++) {
            int[] z = zones.get(i);
            int s = Math.max(0, z[0] - pad), e = Math.min(n - 1, z[1] + 1 + pad);
            if (i > 0) {
                int[] before = zones.get(i - 1);
                s = Math.max(s, (before[1] + 1 + z[0] + 1) / 2);
            }
            if (i + 1 < zones.size()) {
                int[] after = zones.get(i + 1);
                e = Math.min(e, (z[1] + 1 + after[0]) / 2);
            }
            if (s > z[0])
                s = z[0];
            if (e < z[1] + 1)
                e = z[1] + 1;
            int parts = Math.max(1, (int) Math.ceil((e - s) / (double) (CURVE_MAX + 1)));
            int from = s;
            for (int k = 1; k <= parts; k++) {
                int to = k == parts ? e : s + (int) Math.round(k * (e - s) / (double) parts);
                if (to - from >= 2)
                    run.windows.add(new int[] { from, to });
                from = to;
            }
        }
    }

    /** A station block where each platform of a straight track wants one: its edge, three blocks in from the end the train stops at. */
    private void straightStations() {
        StraightTrack s = straight;
        for (int k = 0; k < s.platforms().size(); k++) {
            StraightTrack.Platform p = s.platforms().get(k);
            for (int way = 0; way < 2; way++) {
                if (way == 0 ? !p.stopLow() : !p.stopHigh())
                    continue;
                // (a train running toward the low end stops with its front three in from it: the mark faces the high)
                int along = way == 0 ? p.from() + 3 : p.to() - 3;
                int y = s.railAt(along);
                if (y == Integer.MIN_VALUE || !pieces.containsKey(BlockPos.asLong(s.x(along), y, s.z(along))))
                    continue;
                int ac = s.across() + p.side() * StraightTrack.EDGE;
                int sx = s.alongX() ? along : ac, sz = s.alongX() ? ac : along;
                stops.add(new Stop(sx, y + 1, sz, s.x(along), y, s.z(along), way == 0, k, 0, p.name()));
            }
        }
    }

    /**
     * What is wrong with a straight track's layout, or null: one unbroken run of blocks and curves from its first
     * block to its last, no curve reaching past the chunks beside its first end's, no track block more than a block
     * off the bed or over it, a station block wherever a platform wants one, and the same layout made twice.
     */
    static String checkStraight(StraightTrack track) {
        CreateTrackLayout layout = ofStraight(track), again = ofStraight(track);
        if (layout == null)
            return "no layout";
        if (again == null || !layout.pieces.keySet().equals(again.pieces.keySet()))
            return "laid out twice, two layouts";
        List<String> wrong = new ArrayList<>();
        List<Piece> order = layout.tracks.get(0);
        Piece first = order.get(0), last = order.get(order.size() - 1);
        if (track.alongOf(first.x, first.z) != track.from() || track.alongOf(last.x, last.z) != track.to())
            wrong.add("the track does not run from its first block to its last");
        int gaps = 0, far = 0, off = 0, over = 0, lone = 0;
        for (int k = 0; k < order.size(); k++) {
            Piece p = order.get(k);
            int bed = layout.bedAt(p.x, p.z);
            if (Math.abs(p.y - (bed + 1)) > 1)
                off++;
            if (p.y > bed + 1)
                over++;
            for (Curve c : p.curves) {
                Piece q = layout.pieces.get(c.other().asLong());
                boolean back = false;
                if (q != null)
                    for (Curve r : q.curves)
                        back |= r.other().equals(p.pos()) && r.primary() != c.primary();
                if (!back)
                    lone++;
                if (c.primary()) {
                    double x0 = Math.min(c.sx(), c.tx()), x1 = Math.max(c.sx(), c.tx()) - 1e-6;
                    double z0 = Math.min(c.sz(), c.tz()), z1 = Math.max(c.sz(), c.tz()) - 1e-6;
                    if (((int) Math.floor(x0) >> 4) < (p.x >> 4) - 1 || ((int) Math.floor(x1) >> 4) > (p.x >> 4) + 1
                            || ((int) Math.floor(z0) >> 4) < (p.z >> 4) - 1 || ((int) Math.floor(z1) >> 4) > (p.z >> 4) + 1)
                        far++;
                }
            }
            if (k == 0)
                continue;
            Piece b = order.get(k - 1);
            boolean beside = b.y == p.y && Math.abs(b.x - p.x) + Math.abs(b.z - p.z) == 1;
            boolean curved = false;
            for (Curve c : b.curves)
                curved |= c.other().equals(p.pos());
            if (!beside && !curved)
                gaps++;
        }
        if (gaps > 0 || lone > 0)
            wrong.add("not one track: " + gaps + " blocks joined to the one before by nothing, " + lone + " curves kept at one end only");
        if (far > 0)
            wrong.add(far + " curves reach past the chunks beside their first end");
        if (off > 0 || over > 0)
            wrong.add(off + " track blocks more than a block off the bed, " + over + " over it");
        int wanted = 0;
        for (StraightTrack.Platform p : track.platforms())
            wanted += (p.stopLow() ? 1 : 0) + (p.stopHigh() ? 1 : 0);
        if (layout.stops.size() != wanted)
            wrong.add(layout.stops.size() + " station blocks, not " + wanted);
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }
}
