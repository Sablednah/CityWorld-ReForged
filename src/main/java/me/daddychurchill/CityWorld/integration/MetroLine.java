package me.daddychurchill.CityWorld.integration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.level.ChunkPos;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot;
import me.daddychurchill.CityWorld.Support.Subway;

/**
 * One line of the subway ({@link Subway.Line}) set out for a train mod's own track ({@link MetroKit}): its two tracks
 * cell by cell, from the first chunk of it to the last, and its station halls. Pure arithmetic on the subway's plan,
 * so it is the same on every thread and in a game without the mod. The tracks run at 5 and 10 across a chunk
 * ({@link Subway#KIT_TRACKS}: a train three wide on each, clear of the platforms and of each other).
 * <p>A line from one row (column) of the city to another leaves its row in two long bends ({@link #swept}): a curve of
 * an eighth of a turn, radius {@code subways.bendRadius} along the line's middle, a diagonal, and a curve back, set
 * anywhere between the two halls where every chunk it passes under is clear ({@link Subway#clearFor}) and nearest the
 * plan's own jog; its tunnel is drawn round it ({@link #tunnelIn}) in place of the plan's. Where there is not the room
 * for one of at least {@link #RADIUS_LEAST}, the line keeps the plan's jog: a bend in one chunk, a quarter circle.
 * <p>A track is a list of {@link Cell}s in the line's order. On a straight (and a diagonal) every cell is there; round a
 * bend, and round an interchange's loop, only the cells at its two ends, with a curve from the first to the second (a
 * mod that lays curves lays one there). At a hall's closed end the track stops two cells short of the wall, where the
 * subway's buffer block stands.
 */
public final class MetroLine {

    /** Headings, as the compass's eighths: east, south-east, south, south-west, west, north-west, north, north-east. */
    public static final int EAST = 0, SOUTH = 2, WEST = 4, NORTH = 6;
    public static final int[] DX = { 1, 1, 0, -1, -1, -1, 0, 1 }, DZ = { 0, 1, 1, 1, 0, -1, -1, -1 };

    /** The heading of the step {@code (dx, dz)} (each -1, 0 or 1). */
    public static int heading(int dx, int dz) {
        for (int d = 0; d < 8; d++)
            if (DX[d] == dx && DZ[d] == dz)
                return d;
        throw new IllegalArgumentException("no heading " + dx + "," + dz);
    }

    public static boolean diagonal(int dir) {
        return (dir & 1) != 0;
    }

    /** The long bends' least radius along the line's middle: a line with no room for that keeps the plan's jog. */
    public static final int RADIUS_LEAST = 12;
    /** How the radius is cut down, a try at a time, where the bends do not fit. */
    static final int RADIUS_STEP = 2;
    /** The two tracks' offsets from the line's middle, and the tracks' vertices along (the inner track's bend begins
     *  this much sooner, so its diagonal is seven cells over from the other's: 4.95 apart). */
    static final double HALF_GAP = 2.5;
    static final int INNER_SOONER = 2, DIAGONAL_APART = 7;
    /** The kit tunnel's interior: a column any of whose square is nearer the line's middle than this, full height (on a
     *  straight, eight across: 4 to 11), and the crown (six: 5 to 10); and how much wider round a bend of radius R
     *  ({@code WIDER / R}: a car twenty long swings its ends out and its middle in). */
    static final double WIDE = 4.0, CROWN = 3.0, WIDER = 44;
    /** How far before and after a curve its tunnel is already wider (a car half in the curve). */
    static final double WIDER_REACH = 10;
    /** The straight between a hall's end and a curve: half a car, so no car is in a curve with its end at a platform;
     *  where no bend fits with that, the least (a car's end swings a little over the platform's last blocks). */
    static final int HALL_LEAD = 10, HALL_LEAD_LEAST = 4;
    /** The car's half width, for the setting out's own check that the tunnel holds it, and its swing round a curve of
     *  radius R ({@code SWING / R}). */
    static final double CAR_HALF = 1.5, SWING = 32;

    /**
     * One cell of a track: where, the rail's height (the cell the rail stands in), the heading toward the line's far
     * end, whether a curve starts here (to the next cell: 1) or ends here (from the cell before: 2) or neither (0), and
     * which of the line's halls it is in (-1: none).
     */
    public record Cell(int x, int y, int z, int dir, int curve, int hall) {
    }

    /**
     * A station's hall on this line: the station's chunk, the hall's chunks (world blocks, inclusive), whether it runs
     * east-west, the rails' height, the station's name, which end of the line it is (0 the first), and whether the way
     * on to the line's other end is toward +x (or +z).
     */
    public record Hall(int stationX, int stationZ, int x0, int z0, int x1, int z1, boolean alongX, int y, String name, int end,
            boolean onwardPositive) {
    }

    public final String key;
    public final boolean loop;
    /** The blocks of an MTR siding asked on each track ({@code subways.trains.siding}; 0 = none). */
    public int siding;
    /** The level: the east-west one, else the north-south one (a loop: both, and this is false). */
    public final boolean eastWest;
    public final List<List<Cell>> tracks = new ArrayList<>(2);
    public final List<Hall> halls = new ArrayList<>(2);
    /**
     * For each hall, whether another line runs on from the station on the hall's level (a through hall: each line's
     * train stands in its own half, so the two never meet); else the hall is the end of the level (buffers, or a loop).
     */
    public final List<Boolean> through = new ArrayList<>(2);
    /** Every chunk the line runs through ({@code ChunkPos.asLong}). */
    public final Set<Long> chunks = new HashSet<>();
    /** Set out along its own long bends (not the plan's jog): then its tunnel is its own ({@link #tunnelIn}). */
    public boolean swept;
    /** The long bends' radius along the line's middle (0: none, a straight or the plan's jog). */
    public int radius;
    /** The plan's route chunks the long bends leave (their plan's tunnel is not drawn), and the chunks its own tunnel
     *  is in. */
    private final Set<Long> replaced = new HashSet<>();
    public final Set<Long> sweep = new HashSet<>();
    /** The long bends' along range (blocks, inclusive: the tunnel between the halls), and the line's middle sampled
     *  along it: {x, z, how much wider there, 1 where a lamp hangs over it}. */
    private int sweepFrom, sweepTo;
    private final List<double[]> middle = new ArrayList<>();
    private final Map<Long, Tunnel> tunnels = new ConcurrentHashMap<>();

    /** The tunnel in one chunk: the interior at each height ({@code [dy][x + 2][z + 2]}), lamps and rods {x, z, axis}. */
    public record Tunnel(boolean[][][] inside, List<int[]> lamps, List<int[]> rods) {
    }

    private MetroLine(Subway.Line line) {
        this.key = line.key();
        this.loop = line.loop();
        this.eastWest = line.ew() && !line.loop();
    }

    /** Whether this chunk is on the plan's route and the line's long bends leave it (its plan's tunnel is not drawn). */
    public boolean replaces(int chunkX, int chunkZ) {
        return replaced.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    /** The line's own tunnel in this chunk, or null where it has none. */
    public Tunnel tunnelIn(int chunkX, int chunkZ) {
        long at = ChunkPos.asLong(chunkX, chunkZ);
        if (!swept || !sweep.contains(at))
            return null;
        return tunnels.computeIfAbsent(at, k -> makeTunnel(chunkX, chunkZ));
    }

    public boolean touches(int chunkX, int chunkZ) {
        return chunks.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    /** The side of a chunk that faces its neighbour {@code (dx, dz)} away (one of Subway's W, E, N, S). */
    private static int sideToward(int dx, int dz) {
        return dx > 0 ? Subway.E : dx < 0 ? Subway.W : dz > 0 ? Subway.S : Subway.N;
    }

    /** The heading out of a chunk through this side. */
    private static int headingOut(int side) {
        return side == Subway.E ? EAST : side == Subway.W ? WEST : side == Subway.S ? SOUTH : NORTH;
    }

    private static boolean eastWest(int side) {
        return side == Subway.E || side == Subway.W;
    }

    /** The cell on a chunk's edge on {@code side} at {@code across} (z for an east or west side, x for north or south). */
    private static int[] edgeCell(int side, int across) {
        return side == Subway.W ? new int[] { 0, across } : side == Subway.E ? new int[] { 15, across }
                : side == Subway.N ? new int[] { across, 0 } : new int[] { across, 15 };
    }

    /** The line set out, or null where its chunks do not join up as the plan says they should (it is then not laid). */
    public static MetroLine of(CityWorldGenerator generator, Subway.Line line) {
        try {
            MetroLine made = new MetroLine(line);
            // an MTR siding for each track's train, unless the line was handed to MTR by a build that gave it none (it
            // is laid as it was: its nodes are where that build put them)
            var trains = generator.getSettings().subwayTrains;
            made.siding = trains == null || line.loop() || "none".equals(trains.service())
                    || TrackKits.handed(line.key()) && !TrackKits.withTrains(line.key()) ? 0 : trains.siding();
            return made.build(generator, line) == null ? made : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Why a line is not set out ({@link #of} answers null), or null where it is: for the survey. */
    public static String whyNot(CityWorldGenerator generator, Subway.Line line) {
        try {
            return new MetroLine(line).build(generator, line);
        } catch (RuntimeException e) {
            return e.toString();
        }
    }

    private String build(CityWorldGenerator generator, Subway.Line line) {
        List<Subway.Step> steps = Subway.stepsOf(generator, line);
        int n = steps.size();
        if (n < 2)
            return "fewer than two chunks";
        int ewRail = Subway.ewFloor(generator) + 1, nsRail = Subway.nsFloor(generator) + 1, top = Subway.ewFloor(generator);
        Subway.Piece[] pieces = new Subway.Piece[n];
        int[] mask = new int[n], back = new int[n], fwd = new int[n];
        boolean[] hall = new boolean[n];
        for (int k = 0; k < n; k++) {
            Subway.Step s = steps.get(k);
            Subway.Piece p = Subway.at(generator, s.x(), s.z());
            pieces[k] = p;
            mask[k] = switch (s.level()) {
                case Subway.LEVEL_EW -> p.ewMask();
                case Subway.LEVEL_NS -> p.nsMask();
                default -> p.ramp() == null ? 0 : p.ramp().in() | p.ramp().out();
            };
            hall[k] = s.level() == Subway.LEVEL_EW ? p.station() || p.ewPlatform()
                    : s.level() == Subway.LEVEL_NS && (p.station() || p.nsPlatform());
            chunks.add(ChunkPos.asLong(s.x(), s.z()));
        }
        for (int k = 0; k < n; k++) {
            Subway.Step s = steps.get(k);
            if (k < n - 1) {
                Subway.Step t = steps.get(k + 1);
                if (Math.abs(t.x() - s.x()) + Math.abs(t.z() - s.z()) != 1)
                    return "chunk " + t.x() + "," + t.z() + " is not beside " + s.x() + "," + s.z();
                fwd[k] = sideToward(t.x() - s.x(), t.z() - s.z());
            }
            if (k > 0) {
                Subway.Step t = steps.get(k - 1);
                back[k] = sideToward(t.x() - s.x(), t.z() - s.z());
            }
        }
        back[0] = Subway.opposite(fwd[0]);
        fwd[n - 1] = Subway.opposite(back[n - 1]);
        for (int k = 0; k < n; k++) {
            boolean straight = back[k] == Subway.opposite(fwd[k]);
            String at = "chunk " + steps.get(k).x() + "," + steps.get(k).z() + " (" + k + " of " + n + ", level "
                    + steps.get(k).level() + ", mask " + mask[k] + ", back " + back[k] + ", on " + fwd[k] + ")";
            if (k > 0 && (mask[k] & back[k]) == 0 || k < n - 1 && (mask[k] & fwd[k]) == 0)
                return at + ": the plan does not open that way";
            if (!straight && (mask[k] != (back[k] | fwd[k]) || !Subway.isBend(mask[k])))
                return at + ": not a bend";
            if ((k == 0 && (mask[k] & back[k]) == 0 || k == n - 1 && (mask[k] & fwd[k]) == 0) && !(straight && hall[k]))
                return at + ": a closed end that is not a hall's";
        }
        // the halls: each run of hall chunks (one at each end of a line)
        int[] hallOf = new int[n];
        java.util.Arrays.fill(hallOf, -1);
        for (int k = 0; k < n;) {
            if (!hall[k]) {
                k++;
                continue;
            }
            int from = k;
            while (k < n && hall[k] && steps.get(k).level() == steps.get(from).level())
                k++;
            int to = k - 1;
            // two stations' halls side by side (stations three or four chunks apart, their platforms meeting): each
            // station's own, split half way between them
            int firstStation = -1;
            for (int j = from; j <= to; j++)
                if (pieces[j].station()) {
                    if (firstStation < 0)
                        firstStation = j;
                    else {
                        to = (firstStation + j) / 2;
                        k = to + 1;
                        break;
                    }
                }
            Subway.Step station = null;
            int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            for (int j = from; j <= to; j++) {
                Subway.Step s = steps.get(j);
                if (pieces[j].station())
                    station = s;
                x0 = Math.min(x0, s.x() << 4);
                z0 = Math.min(z0, s.z() << 4);
                x1 = Math.max(x1, (s.x() << 4) + 15);
                z1 = Math.max(z1, (s.z() << 4) + 15);
            }
            if (station == null)
                station = steps.get(from);
            boolean alongX = steps.get(from).level() == Subway.LEVEL_EW;
            int end = from == 0 ? 0 : 1;
            // the way on: toward the line's other end
            int onward = end == 0 ? fwd[to] : back[from];
            boolean positive = onward == Subway.E || onward == Subway.S;
            for (int j = from; j <= to; j++)
                hallOf[j] = halls.size();
            boolean on = false;
            if (!loop)
                for (Subway.Line other : Subway.linesAt(generator, station.x(), station.z()))
                    on |= !other.loop() && other.ew() == alongX && !other.key().equals(line.key());
            through.add(on);
            halls.add(new Hall(station.x(), station.z(), x0, z0, x1, z1, alongX, alongX ? ewRail : nsRail,
                    nameOf(generator, station.x(), station.z()), end, positive));
        }
        // an interchange's loop in a train mod's track: out round the eight chunks beside the station's corner, where
        // the subway's plan found them clear (Subway.wideLoopFits); else (subways.loops "tight") the plan's three chunks
        if (loop && Subway.wideLoops(generator) && Subway.wideLoopFits(generator, line.a(), line.b()[0], line.b()[1]))
            return setOutWideLoop(generator, line, steps, mask, back, fwd, hallOf, ewRail, nsRail, top);
        // the long bends, where the line changes rows and has the room; else the plan's own route
        if (!loop && setOutAlongBends(generator, line, steps, pieces, mask, back, fwd, hall, hallOf, line.ew() ? ewRail : nsRail))
            return null;
        // the two tracks, cell by cell: the one at 5 across on the first chunk's entry, and the one at 10
        for (int t = 0; t < 2; t++) {
            List<Cell> cells = new ArrayList<>();
            int across = Subway.KIT_TRACKS[t];
            for (int k = 0; k < n; k++) {
                Subway.Step s = steps.get(k);
                int ox = s.x() << 4, oz = s.z() << 4;
                Subway.Ramp ramp = s.level() == Subway.LEVEL_LOOP ? pieces[k].ramp() : null;
                int level = s.level() == Subway.LEVEL_EW ? ewRail : s.level() == Subway.LEVEL_NS ? nsRail : 0;
                if (back[k] == Subway.opposite(fwd[k])) {
                    straightCells(cells, k, n, s, mask[k], back[k], fwd[k], across, ramp, level, top, hallOf[k]);
                    continue;
                }
                // a bend: the quarter circle whose end on the entry side is this track's
                int m = mask[k];
                int[] in = edgeCell(back[k], across), out = null;
                for (int line2 : Subway.KIT_TRACKS) {
                    List<int[]> arc = Subway.arc(m, line2);
                    int[] ew = arc.get(0), ns = arc.get(arc.size() - 1);
                    int[] mine = eastWest(back[k]) ? ew : ns, other = eastWest(back[k]) ? ns : ew;
                    if (mine[0] == in[0] && mine[1] == in[1])
                        out = other;
                }
                if (out == null)
                    return "chunk " + s.x() + "," + s.z() + ": no curve from the entry at " + in[0] + "," + in[1];
                int yIn = ramp == null ? level : top - ramp.drop(in[0], in[1]) + 1;
                int yOut = ramp == null ? level : top - ramp.drop(out[0], out[1]) + 1;
                cells.add(new Cell(ox + in[0], yIn, oz + in[1], headingOut(Subway.opposite(back[k])), 1, hallOf[k]));
                cells.add(new Cell(ox + out[0], yOut, oz + out[1], headingOut(fwd[k]), 2, hallOf[k]));
                across = eastWest(fwd[k]) ? out[1] : out[0];
            }
            tracks.add(cells);
        }
        return null;
    }

    /** One track's cells across a straight chunk ({@code k} of {@code n}), at {@code across}. */
    private static void straightCells(List<Cell> cells, int k, int n, Subway.Step s, int mask, int back, int fwd, int across,
            Subway.Ramp ramp, int level, int top, int hallOf) {
        int ox = s.x() << 4, oz = s.z() << 4;
        int heading = headingOut(fwd);
        int[] start = edgeCell(back, across);
        boolean closedBack = k == 0 && (mask & back) == 0, closedFwd = k == n - 1 && (mask & fwd) == 0;
        for (int i = 0; i < 16; i++) {
            int x = start[0] + DX[heading] * i, z = start[1] + DZ[heading] * i;
            if (closedBack && i < 2 || closedFwd && i > 13)
                continue;
            int y = ramp == null ? level : top - ramp.drop(x, z) + 1;
            cells.add(new Cell(ox + x, y, oz + z, heading, 0, hallOf));
        }
    }

    // ---- an interchange's wide loop -------------------------------------------------------------------------------

    /**
     * Set out round a wide loop ({@link Subway#wideLoopFits}): the line's halls as the plan has them, and between them, in
     * the frame where the upper hall's dead end is east and the lower's south (mirrored to the station's own), each
     * track out of the upper hall along its row, round three quarter turns of radius 15.5 (the track at 5 across, the
     * outer) or 10.5 (at 10), with five blocks of straight between the turns, and back in along the lower hall's column:
     * eight chunks round the station's corner. The eight blocks between the levels are taken on the curves and on the
     * straights next to each hall (1, 2, 2, 2, 1), as Create eases a curve from one height to another; the level
     * stretches between the turns are level. Its tunnel ({@link #loopTunnelIn}) is the room a train three wide needs
     * round it ({@link #CAR_HALF}, {@link #SWING}), floored at the track's own height.
     */
    private String setOutWideLoop(CityWorldGenerator generator, Subway.Line line, List<Subway.Step> steps, int[] mask,
            int[] back, int[] fwd, int[] hallOf, int ewRail, int nsRail, int top) {
        int n = steps.size(), k0 = -1, k1 = -1;
        for (int k = 0; k < n; k++)
            if (steps.get(k).level() == Subway.LEVEL_LOOP) {
                if (k0 < 0)
                    k0 = k;
                k1 = k;
            }
        if (k0 < 1 || k1 != k0 + 2 || k1 >= n - 1)
            return "a loop without its three chunks between two halls";
        int sx = line.a()[0], sz = line.a()[1], e = line.b()[0], nd = line.b()[1];
        int ox = e == Subway.E ? 1 : -1, oz = nd == Subway.S ? 1 : -1;
        for (int t = 0; t < 2; t++) {
            List<Cell> cells = new ArrayList<>();
            int across = Subway.KIT_TRACKS[t];
            for (int k = 0; k < k0; k++)
                straightCells(cells, k, n, steps.get(k), mask[k], back[k], fwd[k], across, null, ewRail, top, hallOf[k]);
            int c = oz > 0 ? across : 15 - across;
            for (int[] q : wideLoopCells(c)) {
                int u = q[0], v = q[1];
                int x = (sx << 4) + (ox > 0 ? u : 15 - u), z = (sz << 4) + (oz > 0 ? v : 15 - v);
                int dir = switch (q[2]) {
                    case EAST -> heading(ox, 0);
                    case SOUTH -> heading(0, oz);
                    case WEST -> heading(-ox, 0);
                    default -> heading(0, -oz);
                };
                cells.add(new Cell(x, ewRail + q[4], z, dir, q[3], -1));
            }
            int acrossNs = ox > 0 ? c : 15 - c;
            for (int k = k1 + 1; k < n; k++)
                straightCells(cells, k, n, steps.get(k), mask[k], back[k], fwd[k], acrossNs, null, nsRail, top, hallOf[k]);
            tracks.add(cells);
        }
        wideLoop = true;
        for (int i = 0; i <= 2; i++)
            for (int j = 0; j <= 2; j++)
                if (i != 0 || j != 0)
                    sweep.add(ChunkPos.asLong(sx + i * ox, sz + j * oz));
        chunks.addAll(sweep);
        loopRail = new int[] { ewRail, nsRail };
        for (List<Cell> cells : tracks)
            loopPaths.add(pathWithHeights(cells));
        return null;
    }

    /** Set out round a wide loop ({@link #setOutWideLoop}); then its tunnel is its own ({@link #loopTunnelIn}). */
    public boolean wideLoop;
    private int[] loopRail;
    private final List<List<double[]>> loopPaths = new ArrayList<>(2);
    private final Map<Long, LoopTunnel> loopTunnels = new ConcurrentHashMap<>();

    /** The wide loop's straight between two turns, in blocks. */
    static final int LOOP_STRAIGHT = 5;

    /**
     * One track's cells round a wide loop in its own frame (the upper hall's dead end east, the lower's south, the
     * station chunk at 0..15): {u, v, heading (EAST, SOUTH, WEST, NORTH), curve, height under the upper hall's rails}.
     * {@code c}: the track's place across, 5 (the outer track, radius 15.5) or 10 (the inner, 10.5). The turns' middles
     * are at (26, 21), (26, 26) and (21, 26).
     */
    static List<int[]> wideLoopCells(int c) {
        double r = 20.5 - c;
        int far = (int) Math.round(25.5 + r);
        List<int[]> out = new ArrayList<>();
        out.add(new int[] { 16, c, EAST, 1, 0 }); // down a block to the first turn
        out.add(new int[] { 24, c, EAST, 2, -1 });
        out.add(new int[] { 25, c, EAST, 1, -1 }); // the first turn, two down
        out.add(new int[] { far, 21, SOUTH, 2, -3 });
        for (int v = 22; v <= 21 + LOOP_STRAIGHT - 2; v++)
            out.add(new int[] { far, v, SOUTH, 0, -3 });
        out.add(new int[] { far, 21 + LOOP_STRAIGHT - 1, SOUTH, 1, -3 }); // the second, two down
        out.add(new int[] { 25, far, WEST, 2, -5 });
        for (int u = 24; u >= 26 - LOOP_STRAIGHT + 1; u--)
            out.add(new int[] { u, far, WEST, 0, -5 });
        out.add(new int[] { 26 - LOOP_STRAIGHT, far, WEST, 1, -5 }); // the third, two down
        out.add(new int[] { c, 25, NORTH, 2, -7 });
        out.add(new int[] { c, 24, NORTH, 1, -7 }); // a block down into the lower hall
        out.add(new int[] { c, 16, NORTH, 2, -8 });
        return out;
    }

    /**
     * One track's path with its height, about every quarter block: {x, z, radius (0 on a straight), the height as Create
     * eases it from one end of a curve to the other, the height straight from one to the other, 1 for a point of a curve}.
     */
    public static List<double[]> pathWithHeights(List<Cell> cells) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            out.add(new double[] { c.x() + 0.5, c.z() + 0.5, 0, c.y(), c.y(), 0 });
            if (c.curve() == 1 && i + 1 < cells.size()) {
                Cell d = cells.get(i + 1);
                double sx = c.x() + 0.5 + 0.5 * DX[c.dir()], sz = c.z() + 0.5 + 0.5 * DZ[c.dir()];
                double tx = d.x() + 0.5 - 0.5 * DX[d.dir()], tz = d.z() + 0.5 - 0.5 * DZ[d.dir()];
                int k = Math.max(8, (int) Math.ceil(Math.hypot(tx - sx, tz - sz) * 4));
                double rad = radiusOf(c, d);
                for (int j = 0; j <= k; j++) {
                    double u = j / (double) k, v = 1 - u;
                    double[] p = curvePoint(c, d, u);
                    double eased = (v * v * v + 3 * v * v * u) * c.y() + (3 * v * u * u + u * u * u) * d.y();
                    out.add(new double[] { p[0], p[1], rad, eased, c.y() + (d.y() - c.y()) * u, 1 });
                }
            }
        }
        return out;
    }

    /**
     * A wide loop's tunnel in one chunk: {@code in[x + 2][y - y0][z + 2]} the room (this chunk's columns and two each side,
     * for the lining at its edge), and the lamps {x, y, z} (in the chunk, world height).
     */
    public record LoopTunnel(int y0, boolean[][][] in, List<int[]> lamps) {

        /** Whether a block (world coordinates, in this chunk) is in the room. */
        public boolean holds(int x, int y, int z) {
            int k = y - y0;
            return k >= 0 && k < in[0].length && in[(x & 15) + 2][k][(z & 15) + 2];
        }
    }

    /** How much wider than the train's envelope the room is (a mod's own curve is not quite Create's). */
    static final double LOOP_MARGIN = 0.3;
    /** Where the crown is a block higher: this near a track's middle. */
    static final double LOOP_CROWN = 2.0;

    /** The wide loop's own tunnel in this chunk, or null where it has none. */
    public LoopTunnel loopTunnelIn(int chunkX, int chunkZ) {
        long at = ChunkPos.asLong(chunkX, chunkZ);
        if (!wideLoop || !sweep.contains(at))
            return null;
        return loopTunnels.computeIfAbsent(at, k -> makeLoopTunnel(chunkX, chunkZ));
    }

    /**
     * The room: every block a car three wide may pass through, from its rail's height to four over (and a crown over the
     * track's middle), at both the height Create eases a curve to and the straight one between its ends; so the floor
     * under a climbing curve and beside it is never over the track. Lamps over each track every six blocks.
     */
    private LoopTunnel makeLoopTunnel(int chunkX, int chunkZ) {
        int x0 = (chunkX << 4) - 2, z0 = (chunkZ << 4) - 2;
        int y0 = loopRail[1] - 2, y1 = loopRail[0] + 7;
        boolean[][][] in = new boolean[20][y1 - y0 + 1][20];
        List<int[]> lamps = new ArrayList<>();
        for (List<double[]> path : loopPaths) {
            double walked = 0;
            double[] was = null;
            for (double[] p : path) {
                if (was != null)
                    walked += Math.hypot(p[0] - was[0], p[1] - was[1]);
                was = p;
                // (a point of a curve may lie a hair inside a cell's edge, as a readback's own arithmetic puts it)
                double reach = CAR_HALF + (p[2] > 0 ? SWING / p[2] + LOOP_MARGIN : 0) + (p[5] > 0 ? 1e-6 : 0);
                if (p[0] < x0 - reach || p[0] > x0 + 20 + reach || p[1] < z0 - reach || p[1] > z0 + 20 + reach)
                    continue;
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                for (int h = 3; h <= 4; h++) {
                    int fy = (int) Math.floor(p[h] + 0.0625);
                    lo = Math.min(lo, fy);
                    hi = Math.max(hi, fy + 4);
                }
                for (int x = (int) Math.floor(p[0] - reach); x <= (int) Math.floor(p[0] + reach); x++)
                    for (int z = (int) Math.floor(p[1] - reach); z <= (int) Math.floor(p[1] + reach); z++) {
                        int i = x - x0, j = z - z0;
                        if (i < 0 || i >= 20 || j < 0 || j >= 20)
                            continue;
                        double nx = Math.max(x, Math.min(x + 1, p[0])), nz = Math.max(z, Math.min(z + 1, p[1]));
                        double d = Math.hypot(nx - p[0], nz - p[1]);
                        if (d >= reach)
                            continue;
                        int top = hi + (d < LOOP_CROWN ? 1 : 0);
                        for (int y = Math.max(lo, y0); y <= Math.min(top, y1); y++)
                            in[i][y - y0][j] = true;
                    }
                // a lamp in the ceiling over the track every six blocks along it
                if ((int) Math.floor(walked / 6) != (int) Math.floor((walked - 0.3) / 6)) {
                    int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]);
                    if (x >> 4 == chunkX && z >> 4 == chunkZ)
                        lamps.add(new int[] { x & 15, Integer.MIN_VALUE, z & 15 });
                }
            }
        }
        // the room between the two tracks too (each track's room alone leaves a wall between them on a straight): from
        // each point of the first track to the nearest of the second, a block either side, at the lower's height
        if (loopPaths.size() == 2)
            for (double[] p : loopPaths.get(0)) {
                if (p[0] < x0 - 8 || p[0] > x0 + 28 || p[1] < z0 - 8 || p[1] > z0 + 28)
                    continue;
                double[] q = null;
                double best = 7;
                for (double[] o : loopPaths.get(1)) {
                    double d = Math.hypot(o[0] - p[0], o[1] - p[1]);
                    if (d < best) {
                        best = d;
                        q = o;
                    }
                }
                if (q == null)
                    continue;
                int lo = (int) Math.floor(Math.min(Math.min(p[3], p[4]), Math.min(q[3], q[4])) + 0.0625);
                int hi = (int) Math.floor(Math.max(Math.max(p[3], p[4]), Math.max(q[3], q[4])) + 0.0625) + 4;
                int steps = (int) Math.ceil(best * 4);
                for (int k = 0; k <= steps; k++) {
                    double mx = p[0] + (q[0] - p[0]) * k / steps, mz = p[1] + (q[1] - p[1]) * k / steps;
                    for (int x = (int) Math.floor(mx - 1); x <= (int) Math.floor(mx + 1); x++)
                        for (int z = (int) Math.floor(mz - 1); z <= (int) Math.floor(mz + 1); z++) {
                            int i = x - x0, j = z - z0;
                            if (i < 0 || i >= 20 || j < 0 || j >= 20)
                                continue;
                            double nx = Math.max(x, Math.min(x + 1, mx)), nz = Math.max(z, Math.min(z + 1, mz));
                            if (Math.hypot(nx - mx, nz - mz) >= 1)
                                continue;
                            for (int y = Math.max(lo, y0); y <= Math.min(hi, y1); y++)
                                in[i][y - y0][j] = true;
                        }
                }
            }
        // each lamp in the first block over the room
        List<int[]> placed = new ArrayList<>();
        for (int[] l : lamps)
            for (int y = y1; y > y0; y--)
                if (in[l[0] + 2][y - 1 - y0][l[2] + 2]) {
                    if (y <= y1 && !in[l[0] + 2][y - y0][l[2] + 2])
                        placed.add(new int[] { l[0], y, l[2] });
                    break;
                }
        return new LoopTunnel(y0, in, placed);
    }

    /** The tracks' paths round a wide loop, with their heights ({@link #pathWithHeights}), for the survey. */
    public List<List<double[]>> loopPaths() {
        return loopPaths;
    }

    // ---- the long bends -------------------------------------------------------------------------------------------

    /** One way of setting out the long bends: the radius, and the outer track's first vertex along (blocks). */
    private record Bends(int r, int u) {
    }

    /**
     * Sets the line out along its own long bends ({@link #swept}), or answers false (then the plan's route is set out):
     * a line between two stations on different rows, its two halls whole at its ends with at least one chunk between.
     * The radius from {@code subways.bendRadius} down by {@link #RADIUS_STEP} to {@link #RADIUS_LEAST}; at each, every
     * place between the halls in turn from the plan's jog outward, the first whose curves Create can keep (each within
     * the chunks beside one of its ends) and whose every chunk is clear ({@link Subway#clearFor}).
     */
    private boolean setOutAlongBends(CityWorldGenerator generator, Subway.Line line, List<Subway.Step> steps,
            Subway.Piece[] pieces, int[] mask, int[] back, int[] fwd, boolean[] hall, int[] hallOf, int rail) {
        int n = steps.size();
        if (!hall[0] || !hall[n - 1])
            return false;
        int h0 = 0, h1 = n - 1;
        while (h0 + 1 < n && hall[h0 + 1] && hallOf[h0 + 1] == hallOf[0])
            h0++;
        while (h1 - 1 > h0 && hall[h1 - 1] && hallOf[h1 - 1] == hallOf[n - 1])
            h1--;
        if (h1 - h0 < 2)
            return false;
        boolean ax = line.ew();
        Subway.Step a = steps.get(0), b = steps.get(n - 1);
        int rowA = ax ? a.z() : a.x(), rowB = ax ? b.z() : b.x();
        for (int k = 0; k <= h0; k++)
            if ((ax ? steps.get(k).z() : steps.get(k).x()) != rowA)
                return false;
        for (int k = h1; k < n; k++)
            if ((ax ? steps.get(k).z() : steps.get(k).x()) != rowB)
                return false;
        int L = 16 * (rowB - rowA);
        if (L == 0)
            return false;
        int from = 16 * ((ax ? steps.get(h0).x() : steps.get(h0).z()) + 1);
        int to = 16 * (ax ? steps.get(h1).x() : steps.get(h1).z()) - 1;
        // the plan's jog: the first chunk where the route turns
        int jog = (from + to) / 2;
        for (int k = h0 + 1; k < h1; k++)
            if (back[k] != Subway.opposite(fwd[k])) {
                jog = 16 * (ax ? steps.get(k).x() : steps.get(k).z()) + 8;
                break;
            }
        int rMax = Math.max(RADIUS_LEAST, Math.min(me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Subways.BEND_RADIUS_MAX,
                generator.getSettings().subwayBendRadius));
        Map<Long, Boolean> clear = new HashMap<>();
        Map<Long, Integer> blockers = new HashMap<>();
        int tried = 0, refused = 0;
        Bends found = null;
        for (int pass = 0; pass < 2 * ((rMax - RADIUS_LEAST) / RADIUS_STEP + 1) && found == null; pass++) {
            // every radius with half a car of straight beside each hall first; then with less (better than the jog)
            int r = rMax - RADIUS_STEP * (pass % ((rMax - RADIUS_LEAST) / RADIUS_STEP + 1));
            int lead = pass <= (rMax - RADIUS_LEAST) / RADIUS_STEP ? HALL_LEAD : HALL_LEAD_LEAST;
            int[][] g = geometry(r, L);
            if (g == null)
                continue;
            int uMin = Integer.MIN_VALUE, uMax = Integer.MAX_VALUE;
            for (int t = 0; t < 2; t++) {
                uMin = Math.max(uMin, from + lead + g[t][1] - g[t][0]);
                uMax = Math.min(uMax, to - lead - g[t][4] - Math.abs(L) - g[t][0]);
            }
            int want = jog - Math.abs(L) / 2;
            for (int d = 0; uMin + d <= uMax || want - d >= uMin; d++) {
                for (int u : d == 0 ? new int[] { want } : new int[] { want - d, want + d }) {
                    if (u < uMin || u > uMax)
                        continue;
                    Bends bends = new Bends(r, u);
                    tried++;
                    if (!keptByCreate(bends, g, ax, rowA, L)) {
                        refused++;
                        continue;
                    }
                    long blocker = cleared(generator, bends, ax, rowA, L, from, to, clear);
                    if (blocker == NONE) {
                        found = bends;
                        break;
                    }
                    blockers.merge(blocker, 1, Integer::sum);
                }
                if (found != null || d > to - from)
                    break;
            }
        }
        if (found == null) {
            long worst = NONE;
            for (var e : blockers.entrySet())
                if (worst == NONE || e.getValue() > blockers.get(worst))
                    worst = e.getKey();
            bendsRefused = tried == 0 ? (to - from + 1) + " blocks between the halls: no room"
                    : tried + " places tried, " + refused + " too long a curve for Create"
                            + (worst == NONE ? "" : ", the most often in the way chunk " + ChunkPos.getX(worst) + ","
                                    + ChunkPos.getZ(worst) + " (" + blockers.get(worst) + " times, " + Subway.whyNotClear(
                                            generator, ChunkPos.getX(worst), ChunkPos.getZ(worst), ax) + ")");
            return false;
        }
        // the cells: the first halls', the bends', the last halls'
        int[][] g = geometry(found.r(), L);
        int sm = Integer.signum(L), M = Math.abs(L);
        int top = 0;
        for (int t = 0; t < 2; t++) {
            List<Cell> cells = new ArrayList<>();
            int across = Subway.KIT_TRACKS[t];
            for (int k = 0; k <= h0; k++)
                straightCells(cells, k, n, steps.get(k), mask[k], back[k], fwd[k], across, null, rail, top, hallOf[k]);
            int va = 16 * rowA + across, vb = va + L;
            int v1 = found.u() + g[t][0], v2 = v1 + M;
            int axisDir = ax ? EAST : SOUTH, diagDir = ax ? heading(1, sm) : heading(sm, 1);
            for (int u = from; u <= v1 - g[t][1]; u++)
                cells.add(cell(ax, u, va, rail, axisDir, u == v1 - g[t][1] ? 1 : 0));
            for (int k = g[t][2]; k <= M - g[t][3]; k++)
                cells.add(cell(ax, v1 + k, va + sm * k, rail, diagDir, k == g[t][2] ? 2 : k == M - g[t][3] ? 1 : 0));
            for (int u = v2 + g[t][4]; u <= to; u++)
                cells.add(cell(ax, u, vb, rail, axisDir, u == v2 + g[t][4] ? 2 : 0));
            for (int k = h1; k < n; k++)
                straightCells(cells, k, n, steps.get(k), mask[k], back[k], fwd[k], across, null, rail, top, hallOf[k]);
            tracks.add(cells);
        }
        swept = true;
        radius = found.r();
        sweepFrom = from;
        sweepTo = to;
        for (int k = h0 + 1; k < h1; k++)
            replaced.add(ChunkPos.asLong(steps.get(k).x(), steps.get(k).z()));
        chunks.removeAll(replaced);
        for (List<Cell> cells : tracks)
            for (Cell c : cells)
                chunks.add(ChunkPos.asLong(c.x() >> 4, c.z() >> 4));
        middle.addAll(middle(found, ax, rowA, L, from, to, g));
        sweep.addAll(footprint(middle, ax, from, to));
        return true;
    }

    /** How far past the interior the tunnel's chunks are counted: its lining and half a block over. */
    static final double FOOT = 1.5;

    /**
     * The chunks the tunnel round the middle is in between the halls: its interior (up to {@link #WIDE} and the bend's
     * widening out from the middle) and its lining, by sixteen points round each block of the middle.
     */
    private static Set<Long> footprint(List<double[]> middle, boolean ax, int from, int to) {
        Set<Long> out = new java.util.LinkedHashSet<>();
        for (int i = 0; i < middle.size(); i += 4) {
            double[] p = middle.get(i);
            double reach = WIDE + p[2] + FOOT;
            for (int k = -1; k < 16; k++) {
                double a = k * Math.PI / 8, rr = k < 0 ? 0 : reach;
                int x = (int) Math.floor(p[0] + rr * Math.cos(a)), z = (int) Math.floor(p[1] + rr * Math.sin(a));
                int along = ax ? x : z;
                if (along >= from && along <= to)
                    out.add(ChunkPos.asLong(x >> 4, z >> 4));
            }
        }
        return out;
    }

    private static Cell cell(boolean alongX, int u, int v, int y, int dir, int curve) {
        return alongX ? new Cell(u, y, v, dir, curve, -1) : new Cell(v, y, u, dir, curve, -1);
    }

    /**
     * Each track's bends for a radius along the middle and a change of row of {@code L} blocks, or null where they do
     * not fit in it: per track {its first vertex's offset from the outer track's, the first curve's cells back from it
     * along the row, the cells along the diagonal from it, the second curve's cells along the diagonal back from its
     * vertex, the cells on along the row from it}. A curve of an eighth of a turn and radius R touches its two straights
     * R tan 22.5 from their meeting; the inner track's radius is the middle's less 2.5, the outer's more.
     */
    static int[][] geometry(int r, int L) {
        int sm = Integer.signum(L), M = Math.abs(L);
        int inner = sm > 0 ? 1 : 0; // (the track on the side the line turns to first)
        double t225 = Math.tan(Math.PI / 8);
        int[][] g = new int[2][];
        for (int t = 0; t < 2; t++) {
            double r1 = r + (t == inner ? -HALF_GAP : HALF_GAP), r2 = r + (t == inner ? HALF_GAP : -HALF_GAP);
            // (a curve begins at its cell's far edge, half a block on from the cell counted back from the vertex)
            int n1 = (int) Math.round(r1 * t225 + 0.5), m1 = (int) Math.round(r1 * t225 / Math.sqrt(2) + 0.5);
            int m2 = (int) Math.round(r2 * t225 / Math.sqrt(2) + 0.5), n2 = (int) Math.round(r2 * t225 + 0.5);
            if (M - m1 - m2 < 1 || n1 < 1 || m1 < 1 || n2 < 1 || m2 < 1)
                return null;
            g[t] = new int[] { t == inner ? -INNER_SOONER : 0, n1, m1, m2, n2 };
        }
        return g;
    }

    /** Whether each of the four curves lies within the chunks beside one of its ends (Create reads the rest). */
    private static boolean keptByCreate(Bends bends, int[][] g, boolean ax, int rowA, int L) {
        int sm = Integer.signum(L), M = Math.abs(L);
        for (int t = 0; t < 2; t++) {
            int va = 16 * rowA + Subway.KIT_TRACKS[t], v1 = bends.u() + g[t][0], v2 = v1 + M;
            // first: from the row's cell back from the vertex to the diagonal's; second: the diagonal's to the row's
            if (!keptAtAnEnd(v1 - g[t][1], va, 1, 0, v1 + g[t][2], va + sm * g[t][2], 1, sm)
                    || !keptAtAnEnd(v2 - g[t][3], va + L - sm * g[t][3], 1, sm, v2 + g[t][4], va + L, 1, 0))
                return false;
        }
        return true;
    }

    /** A curve from cell (au, av) heading (adu, adv) out to cell (bu, bv) arrived at heading (bdu, bdv). */
    private static boolean keptAtAnEnd(int au, int av, int adu, int adv, int bu, int bv, int bdu, int bdv) {
        double su = au + 0.5 + 0.5 * adu, sv = av + 0.5 + 0.5 * adv, tu = bu + 0.5 - 0.5 * bdu, tv = bv + 0.5 - 0.5 * bdv;
        return keptBy(au, av, su, sv, tu, tv) || keptBy(bu, bv, su, sv, tu, tv);
    }

    /** Create's rule, as {@code CreateTrackLayout.check} reads it: the curve's box inside the chunks beside (u, v)'s. */
    public static boolean keptBy(int u, int v, double su, double sv, double tu, double tv) {
        double u0 = Math.min(su, tu), u1 = Math.max(su, tu) - 1e-6, v0 = Math.min(sv, tv), v1 = Math.max(sv, tv) - 1e-6;
        return ((int) Math.floor(u0) >> 4) >= (u >> 4) - 1 && ((int) Math.floor(u1) >> 4) <= (u >> 4) + 1
                && ((int) Math.floor(v0) >> 4) >= (v >> 4) - 1 && ((int) Math.floor(v1) >> 4) <= (v >> 4) + 1;
    }

    private static final long NONE = Long.MIN_VALUE;

    /** Why a line that changes rows keeps the plan's jog (for the survey), or null. */
    public String bendsRefused;

    /** The first chunk the bends' tunnel would be in, between the halls, that is not clear ({@link Subway#clearFor}), or
     *  {@link #NONE}. */
    private long cleared(CityWorldGenerator generator, Bends bends, boolean ax, int rowA, int L, int from, int to,
            Map<Long, Boolean> clear) {
        int[][] g = geometry(bends.r(), L);
        for (long c : footprint(middle(bends, ax, rowA, L, from, to, g), ax, from, to)) {
            Boolean ok = clear.get(c);
            if (ok == null) {
                ok = Subway.clearFor(generator, ChunkPos.getX(c), ChunkPos.getZ(c), ax);
                clear.put(c, ok);
            }
            if (!ok)
                return c;
        }
        return NONE;
    }

    /**
     * The line's middle between the halls, sampled every quarter block: {x, z, how much wider the tunnel is there, 1
     * where a lamp hangs}. Midway between the two tracks: along the row 3 in from the chunk's edge past the first track's
     * cell, an arc of the bends' radius, the diagonal midway between the tracks' own, an arc, the row again.
     */
    private static List<double[]> middle(Bends bends, boolean ax, int rowA, int L, int from, int to, int[][] g) {
        int sm = Integer.signum(L);
        double r = bends.r(), T = r * Math.tan(Math.PI / 8), q = Math.sqrt(0.5);
        double vA = 16 * rowA + 8, vB = vA + L;
        // the diagonal's middle: midway between the tracks' (v - sm u = c through their cells' centres)
        double c = 0;
        for (int t = 0; t < 2; t++) {
            double va = 16 * rowA + Subway.KIT_TRACKS[t] + 0.5, v1 = bends.u() + g[t][0] + 0.5;
            c += (va - sm * v1) / 2;
        }
        double u1 = sm * (vA - c), u2 = sm * (vB - c);
        double[] p1 = { u1 - T, vA }, p2 = { u1 + T * q, vA + sm * T * q }, q1 = { u2 - T * q, vB - sm * T * q },
                q2 = { u2 + T, vB };
        double[] c1 = { p1[0], vA + sm * r }, c2 = { q2[0], vB - sm * r };
        List<double[]> uv = new ArrayList<>();
        double step = 0.25;
        for (double u = from; u < p1[0]; u += step)
            uv.add(new double[] { u, vA, 0 });
        arc(uv, c1, r, p1, p2, step, 1);
        double len = Math.hypot(q1[0] - p2[0], q1[1] - p2[1]);
        for (double s = step; s < len; s += step)
            uv.add(new double[] { p2[0] + (q1[0] - p2[0]) * s / len, p2[1] + (q1[1] - p2[1]) * s / len, 0 });
        arc(uv, c2, r, q1, q2, step, 1);
        for (double u = q2[0]; u <= to + 1; u += step)
            uv.add(new double[] { u, vB, 0 });
        // how much wider: on the arcs, and for WIDER_REACH either side; and a lamp every four blocks along
        double wider = WIDER / r, s = 0;
        double[] ends = { p1[0] - WIDER_REACH, p2[0] + WIDER_REACH, q1[0] - WIDER_REACH, q2[0] + WIDER_REACH };
        List<double[]> out = new ArrayList<>(uv.size());
        int lamp = -1;
        double[] was = null;
        for (double[] p : uv) {
            if (was != null)
                s += Math.hypot(p[0] - was[0], p[1] - was[1]);
            was = p;
            boolean near = p[0] >= ends[0] && p[0] <= ends[1] || p[0] >= ends[2] && p[0] <= ends[3];
            int l = (int) Math.floor((s + 2) / 4);
            double lit = l != lamp ? 1 : 0;
            lamp = l;
            out.add(ax ? new double[] { p[0], p[1], near ? wider : 0, lit } : new double[] { p[1], p[0], near ? wider : 0, lit });
        }
        return out;
    }

    /** An arc about {@code centre} from {@code a} to {@code b} (less than half a turn), every {@code step} along it. */
    private static void arc(List<double[]> out, double[] centre, double r, double[] a, double[] b, double step, int unused) {
        double t0 = Math.atan2(a[1] - centre[1], a[0] - centre[0]), t1 = Math.atan2(b[1] - centre[1], b[0] - centre[0]);
        double d = t1 - t0;
        while (d > Math.PI)
            d -= 2 * Math.PI;
        while (d < -Math.PI)
            d += 2 * Math.PI;
        int k = Math.max(1, (int) Math.ceil(Math.abs(d) * r / step));
        for (int i = 0; i <= k; i++) {
            double t = t0 + d * i / k;
            out.add(new double[] { centre[0] + r * Math.cos(t), centre[1] + r * Math.sin(t), 0 });
        }
    }

    /** The tunnel round the line's middle in one chunk (and two blocks each side, for the lining at its edges). */
    private Tunnel makeTunnel(int chunkX, int chunkZ) {
        int x0 = (chunkX << 4) - 2, z0 = (chunkZ << 4) - 2;
        boolean[][][] inside = new boolean[Subway.HEIGHT + 2][20][20];
        List<double[]> near = new ArrayList<>();
        for (double[] p : middle)
            if (p[0] >= x0 - 10 && p[0] <= x0 + 30 && p[1] >= z0 - 10 && p[1] <= z0 + 30)
                near.add(p);
        for (int i = 0; i < 20; i++)
            for (int j = 0; j < 20; j++) {
                int x = x0 + i, z = z0 + j, along = eastWest ? x : z;
                if (along < sweepFrom || along > sweepTo)
                    continue;
                // by the nearest point of the column's square: a car's corner clips a block it only just reaches
                double best = Double.MAX_VALUE;
                for (double[] p : near) {
                    double nx = Math.max(x, Math.min(x + 1, p[0])), nz = Math.max(z, Math.min(z + 1, p[1]));
                    best = Math.min(best, Math.hypot(nx - p[0], nz - p[1]) - p[2]);
                }
                if (best < WIDE)
                    for (int dy = 1; dy <= Subway.KIT_TOP; dy++)
                        inside[dy][i][j] = true;
                if (best < CROWN)
                    inside[Subway.HEIGHT][i][j] = true;
            }
        List<int[]> lamps = new ArrayList<>(), rods = new ArrayList<>();
        for (double[] p : near)
            if (p[3] > 0) {
                int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]);
                if (x >> 4 == chunkX && z >> 4 == chunkZ)
                    lamps.add(new int[] { x & 15, z & 15 });
            }
        for (List<Cell> cells : tracks)
            for (Cell c : cells)
                if (c.hall() < 0 && c.curve() == 0 && !diagonal(c.dir()) && c.x() >> 4 == chunkX && c.z() >> 4 == chunkZ)
                    rods.add(new int[] { c.x() & 15, c.z() & 15, c.dir() % 4 == 0 ? 0 : 1 });
        return new Tunnel(inside, lamps, rods);
    }

    /**
     * One track's path, sampled about every quarter block: the cells' middles along its straights, and round each curve
     * the curve Create lays between its two ends ({@link #curvePoint}). For the setting out's own check.
     */
    public static List<double[]> pathOf(List<Cell> cells) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            out.add(new double[] { c.x() + 0.5, c.z() + 0.5, 0 });
            if (c.curve() == 1 && i + 1 < cells.size()) {
                Cell d = cells.get(i + 1);
                double sx = c.x() + 0.5 + 0.5 * DX[c.dir()], sz = c.z() + 0.5 + 0.5 * DZ[c.dir()];
                double tx = d.x() + 0.5 - 0.5 * DX[d.dir()], tz = d.z() + 0.5 - 0.5 * DZ[d.dir()];
                double span = Math.hypot(tx - sx, tz - sz);
                int k = Math.max(4, (int) Math.ceil(span * 4));
                double rad = radiusOf(c, d);
                for (int j = 0; j <= k; j++) {
                    double[] p = curvePoint(c, d, j / (double) k);
                    out.add(new double[] { p[0], p[1], rad });
                }
            }
        }
        return out;
    }

    /**
     * A point {@code u} (0..1) along the curve Create lays from cell {@code a}'s end facing its heading to cell
     * {@code b}'s end facing back along its own: a cubic whose handles are as Create works them out (BezierConnection:
     * by the radius of the turn, where the two ends' normals meet).
     */
    public static double[] curvePoint(Cell a, Cell b, double u) {
        double al = Math.hypot(DX[a.dir()], DZ[a.dir()]), bl = Math.hypot(DX[b.dir()], DZ[b.dir()]);
        double ax = DX[a.dir()] / al, az = DZ[a.dir()] / al, bx = -DX[b.dir()] / bl, bz = -DZ[b.dir()] / bl;
        double sx = a.x() + 0.5 + 0.5 * DX[a.dir()], sz = a.z() + 0.5 + 0.5 * DZ[a.dir()];
        double tx = b.x() + 0.5 - 0.5 * DX[b.dir()], tz = b.z() + 0.5 - 0.5 * DZ[b.dir()];
        double handle = handle(sx, sz, ax, az, tx, tz, bx, bz, b.y() - a.y());
        double c1x = sx + ax * handle, c1z = sz + az * handle, c2x = tx + bx * handle, c2z = tz + bz * handle;
        double v = 1 - u;
        return new double[] { v * v * v * sx + 3 * v * v * u * c1x + 3 * v * u * u * c2x + u * u * u * tx,
                v * v * v * sz + 3 * v * v * u * c1z + 3 * v * u * u * c2z + u * u * u * tz };
    }

    /** Create's handle length for a curve from s heading (ax, az) to t whose own end heads (bx, bz) (back into it). */
    public static double handle(double sx, double sz, double ax, double az, double tx, double tz, double bx, double bz, double dy) {
        double turn = Math.acos(Math.max(-1, Math.min(1, -(ax * bx + az * bz))));
        double span = Math.sqrt((tx - sx) * (tx - sx) + dy * dy + (tz - sz) * (tz - sz));
        if (turn < 1e-3)
            return span / 3;
        double det = az * bx - bz * ax;
        double rx = tx - sx, rz = tz - sz;
        double q = Math.abs(det) < 1e-9 ? span : (-az * rz - ax * rx) / det;
        return Math.abs(q) * 4 / 3 * Math.tan(turn / 4);
    }

    /** The radius of the circle a curve from cell a to cell b most nearly is (its chord over twice the sine of half its turn). */
    static double radiusOf(Cell a, Cell b) {
        double turn = Math.abs(Math.atan2(DZ[b.dir()], DX[b.dir()]) - Math.atan2(DZ[a.dir()], DX[a.dir()]));
        if (turn > Math.PI)
            turn = 2 * Math.PI - turn;
        double sx = a.x() + 0.5 + 0.5 * DX[a.dir()], sz = a.z() + 0.5 + 0.5 * DZ[a.dir()];
        double tx = b.x() + 0.5 - 0.5 * DX[b.dir()], tz = b.z() + 0.5 - 0.5 * DZ[b.dir()];
        return turn < 1e-6 ? 0 : Math.hypot(tx - sx, tz - sz) / (2 * Math.sin(turn / 2));
    }

    /** A station's name, as its hall's signs give it (the street over it), or "Subway". */
    private static String nameOf(CityWorldGenerator generator, int chunkX, int chunkZ) {
        PlatLot lot = generator.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        return lot instanceof SubwayStationLot station ? station.stationName(generator) : "Subway";
    }

    /**
     * What is wrong with this line's setting out, or null: each track one unbroken run (each cell beside the one
     * before it on its heading, or a curve's two ends), the two tracks never within a block of each other, each
     * track's ends where a line's ends should be, and a hall at each end of a line between two stations.
     */
    public String check() {
        List<String> wrong = new ArrayList<>();
        if (tracks.size() != 2)
            return tracks.size() + " tracks";
        Set<Long> first = new HashSet<>();
        for (Cell c : tracks.get(0))
            first.add(net.minecraft.core.BlockPos.asLong(c.x(), c.y(), c.z()));
        int touching = 0;
        for (Cell c : tracks.get(1))
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dy = -1; dy <= 1; dy++)
                        if (first.contains(net.minecraft.core.BlockPos.asLong(c.x() + dx, c.y() + dy, c.z() + dz)))
                            touching++;
        if (touching > 0)
            wrong.add(touching + " cells of one track beside the other");
        for (int t = 0; t < 2; t++) {
            List<Cell> cells = tracks.get(t);
            int gaps = 0, curves = 0;
            for (int i = 1; i < cells.size(); i++) {
                Cell a = cells.get(i - 1), b = cells.get(i);
                if (b.curve() == 2) {
                    if (a.curve() != 1)
                        gaps++;
                    else
                        curves++;
                    continue;
                }
                // (a straight step is level: the line climbs between the levels only along a loop's curves)
                if (a.x() + DX[a.dir()] != b.x() || a.z() + DZ[a.dir()] != b.z() || a.y() != b.y()
                        || b.curve() == 0 && b.dir() != a.dir() && a.curve() != 2)
                    gaps++;
            }
            if (gaps > 0)
                wrong.add("track " + t + " broken in " + gaps + " places (" + curves + " curves)");
            int off = 0;
            for (Cell c : cells)
                if (c.hall() >= 0 && (c.hall() >= halls.size() || c.y() != halls.get(c.hall()).y()))
                    off++;
            if (off > 0)
                wrong.add("track " + t + ": " + off + " cells in a hall off its platforms' height");
        }
        if (!loop && halls.size() != 2)
            wrong.add(halls.size() + " halls for a line between two stations");
        if (swept) {
            String bends = checkBends();
            if (bends != null)
                wrong.add(bends);
        }
        if (wideLoop) {
            String room = checkLoopRoom();
            if (room != null)
                wrong.add(room);
        }
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }

    /**
     * A wide loop's tunnel against its tracks: the track's own column open from the rail up three more (a car's height)
     * at every sample of both paths, by Create's eased height and by the straight one; and the floor beside it laid to
     * the track (the tunnel's floor, under each column the track passes over, no more than {@code LOOP_FLOAT} below the
     * rail: the floor follows the track down the curves, not a level box under them).
     */
    String checkLoopRoom() {
        int shut = 0, deep = 0, samples = 0;
        double worst = 0;
        for (List<double[]> path : loopPaths)
            for (double[] p : path) {
                int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]);
                LoopTunnel room = loopTunnelIn(x >> 4, z >> 4);
                if (room == null) {
                    if (sweep.contains(ChunkPos.asLong(x >> 4, z >> 4)))
                        shut++; // (a chunk of the loop without its tunnel; the halls' chunks are the stations')
                    continue;
                }
                samples++;
                for (int h = 3; h <= 4; h++) {
                    int rail = (int) Math.floor(p[h] + 0.0625);
                    for (int y = rail; y <= rail + 3; y++)
                        if (!room.holds(x, y, z))
                            shut++;
                }
                int floor = Integer.MAX_VALUE;
                for (int y = room.y0(); y <= (int) Math.floor(Math.min(p[3], p[4]) + 0.0625); y++)
                    if (room.holds(x, y, z)) {
                        floor = y;
                        break;
                    }
                double under = Math.min(p[3], p[4]) - floor;
                worst = Math.max(worst, under);
                if (under > LOOP_FLOAT)
                    deep++;
            }
        loopFloat = worst;
        if (samples == 0)
            return "a wide loop with no tunnel round its tracks";
        return shut == 0 && deep == 0 ? null : "a wide loop's tunnel: " + shut + " cells of a car's column shut, " + deep
                + " samples with the floor more than " + LOOP_FLOAT + " under the track";
    }

    /** Where this line's Create trains stand at its halls ({@link CreateTrack#metroTrainSpans}): for the self-test. */
    public List<int[]> createTrainSpans(int carriages) {
        return CreateTrack.metroTrainSpans(this, carriages);
    }

    /** The most the floor of a wide loop's tunnel may lie under its track, in blocks (a curve's fall in a car's reach). */
    static final double LOOP_FLOAT = 2.0;
    /** The most the floor of this wide loop's tunnel lies under its track (worked out by {@link #checkLoopRoom}). */
    public double loopFloat = Double.NaN;

    /** The least distance between the two tracks' paths round the long bends, and how many of the car's cells are out
     *  of the tunnel, last worked out by {@link #checkBends}. */
    public double leastApart = Double.NaN;
    public int outOfTunnel;

    /**
     * What is wrong with the long bends: each curve no tighter than the radius asked less the track's offset (and the
     * cells' rounding: half a block of tangent), the two tracks' paths (as Create lays them) never under 4.5 apart, and every cell
     * a car three wide may pass over (its half width and its swing round the curve, {@code SWING / R}) inside the
     * tunnel's full-height interior where the tunnel is the line's own.
     */
    private String checkBends() {
        List<String> wrong = new ArrayList<>();
        List<List<double[]>> paths = new ArrayList<>();
        for (List<Cell> cells : tracks)
            paths.add(pathOf(cells));
        int tight = 0;
        for (List<Cell> cells : tracks)
            for (int i = 0; i + 1 < cells.size(); i++)
                if (cells.get(i).curve() == 1 && cells.get(i).hall() < 0) {
                    double r = radiusOf(cells.get(i), cells.get(i + 1));
                    // (a curve's ends are whole cells: its tangent may be half a block short, its radius 1.21 less)
                    if (r < radius - HALF_GAP - 0.5 / Math.tan(Math.PI / 8) - 0.05)
                        tight++;
                }
        if (tight > 0)
            wrong.add(tight + " curves tighter than " + radius + " less " + HALF_GAP);
        double least = Double.MAX_VALUE;
        for (double[] p : paths.get(0)) {
            int along = (int) Math.floor(eastWest ? p[0] : p[1]);
            if (along < sweepFrom || along > sweepTo)
                continue;
            for (double[] q : paths.get(1))
                if (Math.abs(q[0] - p[0]) < 8 && Math.abs(q[1] - p[1]) < 8)
                    least = Math.min(least, Math.hypot(q[0] - p[0], q[1] - p[1]));
        }
        leastApart = least;
        if (least < 4.5)
            wrong.add(String.format(java.util.Locale.ROOT, "the tracks %.2f apart round the bends", least));
        int out = 0;
        Set<Long> counted = new HashSet<>();
        for (List<double[]> path : paths)
            for (double[] p : path) {
                double reach = CAR_HALF + (p[2] > 0 ? SWING / p[2] : 0);
                for (int x = (int) Math.floor(p[0] - reach); x <= (int) Math.floor(p[0] + reach); x++)
                    for (int z = (int) Math.floor(p[1] - reach); z <= (int) Math.floor(p[1] + reach); z++) {
                        // (the cell's square within the reach of the path)
                        double nx = Math.max(x, Math.min(x + 1, p[0])), nz = Math.max(z, Math.min(z + 1, p[1]));
                        if (Math.hypot(nx - p[0], nz - p[1]) >= reach)
                            continue;
                        Tunnel tunnel = tunnelIn(x >> 4, z >> 4);
                        int along = eastWest ? x : z;
                        if (tunnel == null || along < sweepFrom || along > sweepTo)
                            continue; // (a hall's, or the plan's: theirs)
                        if (!tunnel.inside()[1][(x & 15) + 2][(z & 15) + 2] && counted.add(net.minecraft.core.BlockPos.asLong(x, 0, z)))
                            out++;
                    }
            }
        outOfTunnel = out;
        if (out > 0)
            wrong.add(out + " columns a car passes over outside the tunnel");
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }

    public String summary() {
        int cells = 0, curves = 0;
        for (List<Cell> t : tracks)
            for (Cell c : t) {
                cells++;
                curves += c.curve() == 1 ? 1 : 0;
            }
        StringBuilder names = new StringBuilder();
        for (Hall h : halls)
            names.append(names.length() == 0 ? "" : ", ").append(h.name()).append(" (").append(h.stationX()).append(',')
                    .append(h.stationZ()).append(')');
        String how = swept ? "long bends of radius " + radius + " (tracks " + (radius - HALF_GAP) + " and " + (radius + HALF_GAP)
                + ")" : wideLoop ? "a wide loop (curves of 15.5 and 10.5)" : loop ? "a tight loop" : curves > 0 ? "the plan's jog (bends in a chunk" + (bendsRefused == null ? ""
                        : ": " + bendsRefused) + ")" : "straight";
        return key + ": " + chunks.size() + " chunks, " + cells + " cells on two tracks, " + curves + " curves, " + how
                + ", halls " + names;
    }
}
