package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

import net.minecraft.world.level.block.state.properties.RailShape;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Environment;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * The subway (a commenter's idea, via the owner, 2026-09-26): a station under every urban district, and
 * twin-track tunnels from each station to the first station each way along its row and column, up to
 * {@link #REACH} districts off. Two things make it plannable without
 * the planner ever looking past its own platmap:
 *
 * <ol>
 * <li><b>The station is a lot.</b> {@link #placeStation} claims one chunk of an urban platmap (a
 *     {@link SubwayStationLot}: the ticket hall at street level, the platforms below) before the
 *     buildings fill in — beside a road, inside the platmap's interior (plat 1..8 both ways, so the jog
 *     column below is never the station's own). Where it went is recorded on the platmap.</li>
 * <li><b>Every tunnel chunk is a pure function of two stations.</b> The link from a station {@code A}
 *     in platmap {@code P} to {@code B}, the first station east of it, runs east along A's row to the
 *     column just before B's platmap, jogs north or south along that column to B's row, and runs east
 *     into B. A link south runs the same way on the other axis. So a chunk asks: where is my platmap's
 *     station, and where is the first station each way along the row and column ({@link #at}) — and
 *     nothing else; a platmap with no station of its own carries the lines passing through it. Planning a platmap
 *     never asks its neighbours (that would be planning inside planning); drawing a chunk may, and does.</li>
 * </ol>
 *
 * <p><b>Two levels, so lines never junction.</b> East-west tunnels run on the upper level, north-south on
 * the lower (the interchange is the station itself: stairs between its two halls), the way a real metro
 * stacks its lines. A chunk can carry both. Vanilla has no crossing rail, which is why the rule is a level
 * per axis rather than a junction piece.
 *
 * <p><b>What is drawn</b> (all at decoration time, sealed boxes cut into whatever is there — walls all
 * round, so a cave or mine that crosses is closed off, and the mines are kept out of the band by
 * {@link #blocksMines}): a straight is a 6-wide bed with the two tracks, a bend curves both tracks
 * (outer-with-outer, so they never cross), the station hall is the bed flanked by platforms with the
 * chunk on either side along the line widened into platform too, and the tunnels take the road tunnels'
 * arch in white tile, lit in the crown, a glowing rod along each wall, with powered rails so a cart
 * actually runs. An interchange with one line each way joins its two dead ends in a sloped loop
 * ({@link Ramp}). An APOCALYPSE world
 * ruins it: dark lamps, missing rails, standing water, sewer-bag spawners in wall niches.
 */
public final class Subway {

    private Subway() {
    }

    /** Floor of the east-west level below street level: the rise to the ticket hall is 24: three pairs of four-step flights. */
    public static final int EW_DEPTH = 24;
    /** Floor of the north-south level: eight below the other, two pairs of the interchange's two-step flights; its ceiling slab lies directly under the upper floor. */
    public static final int NS_DEPTH = 32;
    /** Air above a floor slab; the ceiling slab sits at floor + HEIGHT + 1. (Six: the owner asked for a block
     *  taller than the first cut, with the road tunnels' arched profile.) */
    public static final int HEIGHT = 6;

    public static final int N = 1, S = 2, E = 4, W = 8;

    public static final Material SHELL = Material.SMOOTH_STONE;
    /** The tunnel lining: the road tunnels' sandstone tile, in white concrete (owner, 2026-09-26). */
    public static final Material TILE = Material.WHITE_CONCRETE;
    /** A glowing conduit run along the walls — end rods laid end to end, horizontal, read as one white rod. */
    public static final Material ROD = Material.END_ROD;
    public static final Material RING = Material.STONE_BRICKS;
    public static final Material BED = Material.GRAVEL;
    public static final Material PLATFORM = Material.POLISHED_ANDESITE;
    public static final Material EDGE = Material.YELLOW_CONCRETE;
    public static final Material HALL_WALL = Material.WHITE_CONCRETE;
    public static final Material LIGHT = Material.SEA_LANTERN;
    public static final Material DEAD_LIGHT = Material.COPPER_BULB;
    public static final Material[] LINE_COLOURS = { Material.LIGHT_BLUE_CONCRETE, Material.RED_CONCRETE,
            Material.LIME_CONCRETE, Material.ORANGE_CONCRETE, Material.PURPLE_CONCRETE, Material.YELLOW_CONCRETE };
    /** The same as colours, for a sign's board: each block's own texture, averaged. */
    private static final int[] LINE_RGB = { 0x2489C7, 0x8E2121, 0x5EA919, 0xE06101, 0x64209C, 0xF1AF16 };

    /** What colour a line's stripe is; -1 for a block that is no line's. */
    static int rgbOf(Material stripe) {
        for (int i = 0; i < LINE_COLOURS.length; i++)
            if (LINE_COLOURS[i] == stripe)
                return LINE_RGB[i];
        return -1;
    }

    // ---- what is where -------------------------------------------------------------------------

    /** Whether this world plans a subway at all. */
    public static boolean planned(CityWorldGenerator generator) {
        return generator.getSettings().includeSubways && generator.getSettings().includeRoads
                && generator.getSettings().includeBuildings && generator.shapeProvider.supportsSubways();
    }

    /** Whether this lot's chunk may carry subway blocks: a planned world, the overworld, inside the city. */
    public static boolean drawsIn(CityWorldGenerator generator, PlatLot lot) {
        return planned(generator) && generator.worldEnvironment == Environment.NORMAL
                && generator.getSettings().inCityRange(lot.getChunkX(), lot.getChunkZ());
    }

    public static int ewFloor(CityWorldGenerator generator) {
        return generator.streetLevel - EW_DEPTH;
    }

    public static int nsFloor(CityWorldGenerator generator) {
        return generator.streetLevel - NS_DEPTH;
    }

    /**
     * Whether a mine level starting at {@code mineY} would cut the subway band. Asked for every city chunk
     * rather than only the chunks with a piece, because the answer is needed while the chunk's terrain is
     * generated — before it may look at its neighbours. A level reaches from ten below its base (its lift
     * drops into the level under it) to nine above (its junction ceiling), and the first probe found a
     * lift from the level ABOVE the band dropping straight through the upper hall.
     */
    public static boolean blocksMines(CityWorldGenerator generator, PlatLot lot, int mineY) {
        return drawsIn(generator, lot) && mineY + 9 >= nsFloor(generator) && mineY - 10 <= ewFloor(generator) + HEIGHT + 1;
    }

    /**
     * Claim the station chunk of an urban platmap: inside the interior (1..8), empty, beside a road; the
     * first such cell from a seed-stable start. Runs before the schematics and the backfill, so it is
     * never refused for being built on — only for a structure reservation, in which case the next
     * candidate is tried. Its own dice, so the platmap's other rolls are the same as before it existed.
     */
    public static void placeStation(CityWorldGenerator generator, PlatMap platmap) {
        if (!planned(generator) || platmap.subwayStation != null)
            return;
        java.util.List<int[]> candidates = new java.util.ArrayList<>();
        for (int x = 1; x <= PlatMap.Width - 2; x++)
            for (int z = 1; z <= PlatMap.Width - 2; z++)
                // never ON a road line (the grid's rows/columns 2 and 7): the station's lines run along its
                // row and column, and a roundabout's centre digs thirty blocks down through the band
                if (x != RoadLot.PlatMapRoadInset - 1 && x != PlatMap.Width - RoadLot.PlatMapRoadInset
                        && z != RoadLot.PlatMapRoadInset - 1 && z != PlatMap.Width - RoadLot.PlatMapRoadInset
                        && platmap.isEmptyLot(x, z) && (platmap.isExistingRoad(x - 1, z) || platmap.isExistingRoad(x + 1, z)
                        || platmap.isExistingRoad(x, z - 1) || platmap.isExistingRoad(x, z + 1)))
                    candidates.add(new int[] { x, z });
        if (candidates.isEmpty())
            return;
        Odds odds = new Odds(platmap.originX * 341873128L + platmap.originZ * 132897987L + 7L);
        int start = odds.getRandomInt(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            int[] c = candidates.get((start + i) % candidates.size());
            SubwayStationLot lot = new SubwayStationLot(platmap, platmap.originX + c[0], platmap.originZ + c[1],
                    odds.getRandomInt(LINE_COLOURS.length));
            if (platmap.setLot(c[0], c[1], lot)) {
                platmap.subwayStation = c;
                return;
            }
        }
    }

    /**
     * Claim one given chunk of a platmap as its station, before {@link #placeStation} looks for one (which then
     * leaves the platmap alone): a railway station of CityWorld's own land has its district's subway station planned
     * beside it (worldgen/CountryRail). Asked while that platmap is planned, of that platmap alone; the tunnels
     * follow from the station's place as they do from any other. False: no subway here, the platmap has a station,
     * the chunk is on a road line or outside the interior, or it could not be set.
     */
    public static boolean placeStationAt(CityWorldGenerator generator, PlatMap platmap, int x, int z, int colour) {
        if (!planned(generator) || platmap.subwayStation != null || x < 1 || x > PlatMap.Width - 2 || z < 1
                || z > PlatMap.Width - 2 || x == RoadLot.PlatMapRoadInset - 1 || x == PlatMap.Width - RoadLot.PlatMapRoadInset
                || z == RoadLot.PlatMapRoadInset - 1 || z == PlatMap.Width - RoadLot.PlatMapRoadInset || !platmap.isEmptyLot(x, z))
            return false;
        SubwayStationLot lot = new SubwayStationLot(platmap, platmap.originX + x, platmap.originZ + z,
                Math.floorMod(colour, LINE_COLOURS.length));
        if (!platmap.setLot(x, z, lot))
            return false;
        platmap.subwayStation = new int[] { x, z };
        return true;
    }

    /** The station of the platmap holding chunk {@code (chunkX, chunkZ)}, as absolute chunk coords, or null. */
    public static int[] stationNear(CityWorldGenerator generator, int chunkX, int chunkZ) {
        return stationOf(generator.getPlatMap(chunkX, chunkZ));
    }

    /** The platmap's station as absolute chunk coords — if the lot there still IS the station (a later
     *  pass replacing it would otherwise leave halls with no stairs down to them). */
    private static int[] stationOf(PlatMap p) {
        if (p.subwayStation == null || !(p.getLot(p.subwayStation[0], p.subwayStation[1]) instanceof SubwayStationLot))
            return null;
        return new int[] { p.originX + p.subwayStation[0], p.originZ + p.subwayStation[1] };
    }

    /**
     * What one chunk carries. {@code ewMask}/{@code nsMask} are the open sides (N/S/E/W bits) of the
     * piece on each level, 0 for none. A station always has an east-west hall (both ends closed if it has
     * no link that way); {@code ewWide}/{@code nsWide} say which of that hall's two ends open into a
     * widened platform chunk rather than a plain tunnel; {@code ewPlatform}/{@code nsPlatform} mark that
     * widened chunk; {@code ramp} is set on a chunk of an interchange's loop (null otherwise).
     */
    public record Piece(int ewMask, int nsMask, boolean station, int ewWide, int nsWide, boolean ewPlatform,
            boolean nsPlatform, Ramp ramp) {

        public static final Piece NONE = new Piece(0, 0, false, 0, 0, false, false, null);

        public boolean any() {
            return station || ewMask != 0 || nsMask != 0 || ramp != null;
        }

        /** The open sides of this chunk's ramp, 0 if it has none. */
        public int rampMask() {
            return ramp == null ? 0 : ramp.in() | ramp.out();
        }
    }

    /**
     * One chunk of the loop that joins an interchange's two dead ends (owner, 2026-09-28: "when two
     * terminating subway stations join like this, can they instead use sloped tracks to join the two
     * tracks into a corner bend"). A station with one east-west line and one north-south line had a
     * buffer stop at the far end of each hall, one above the other. Instead the upper hall's dead end
     * runs on round the three chunks beside the station's corner — out, across, back — and down the
     * eight blocks between the levels, into the lower hall's dead end: a train through the station
     * rather than two terminuses. Every piece of it is a bend, turning the same way, so the two tracks
     * never cross; the descent is on the straight arms of each bend (sloped rails cannot curve), the
     * centre square stays level for the curve.
     *
     * <p>{@code in} is the side at the upper end, {@code out} the lower; {@code top} how far below the
     * upper level's floor the {@code in} edge is; {@code rIn}/{@code rOut} how many sloped rails each
     * arm carries (a block of descent each).
     */
    public record Ramp(int in, int out, int top, int rIn, int rOut) {

        /** How far below the upper level's floor the floor of column {@code (x, z)} lies. */
        public int drop(int x, int z) {
            int i = fromEdge(in, x, z);
            if (i < 5) // the upper arm: level at its edge, then a rail down per cell
                return top + Math.min(i, rIn);
            int j = fromEdge(out, x, z);
            int bottom = top + rIn + rOut;
            if (j < 5) // the lower arm: level at its edge and the cell inside it, then a rail up per cell
                return bottom - Math.max(0, Math.min(j - 1, rOut));
            return top + rIn;
        }
    }

    /** Cells from the chunk edge on {@code side} to {@code (x, z)}. */
    public static int fromEdge(int side, int x, int z) {
        return side == W ? x : side == E ? 15 - x : side == N ? z : 15 - z;
    }

    public static int opposite(int side) {
        return side == N ? S : side == S ? N : side == E ? W : E;
    }

    /**
     * How far a line reaches for the next station along its row or column, in platmaps. Beyond the
     * next-door platmap this is what joins one city cluster to the next across the countryside (owner,
     * 2026-09-27: "longer links and loops between city clusters"); the grid of such links is what makes
     * the loops. Tunable live with {@code -Dcityworld.subway.reach}.
     */
    static final int REACH = Integer.getInteger("cityworld.subway.reach", 6);

    /** How many platmaps a line may reach from its station each way (the API asks, to know what a query touches). */
    public static int reach() {
        return REACH;
    }

    /** No station within reach (memo value; a memo cannot hold null). */
    private static final int[] NO_STATION = new int[0];

    /** {@code (platmap origin, direction) -> first station}, per world (weak keys, as {@link #LINKS}). */
    private static final java.util.Map<CityWorldGenerator, java.util.concurrent.ConcurrentHashMap<Long, int[]>> FIRST =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** {@code chunk -> what it carries}, per world: {@link #at} is asked for every city chunk's decoration and by
     *  the API, and each ask walked up to six platmaps each way (the ZARP audit, 2026-11-02). */
    private static final java.util.Map<CityWorldGenerator, java.util.concurrent.ConcurrentHashMap<Long, Piece>> PIECES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Drop this world's station and piece memos: a platmap was re-planned (a reserved site), so they may be stale. */
    public static void forget(CityWorldGenerator generator) {
        var first = FIRST.get(generator);
        if (first != null)
            first.clear();
        var pieces = PIECES.get(generator);
        if (pieces != null)
            pieces.clear();
        var links = LINKS.get(generator);
        if (links != null)
            links.clear();
    }

    /** The first station east (dir 0), south (1), west (2) or north (3) of platmap {@code p}, within REACH. */
    private static int[] firstStation(CityWorldGenerator generator, PlatMap p, int dir) {
        java.util.concurrent.ConcurrentHashMap<Long, int[]> memo = FIRST.computeIfAbsent(generator,
                g -> new java.util.concurrent.ConcurrentHashMap<>());
        long key = (((long) p.originX << 34) ^ ((p.originZ & 0xFFFFFFFFL) << 2)) | dir;
        int[] known = memo.get(key);
        if (known != null)
            return known == NO_STATION ? null : known;
        int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
        int[] found = NO_STATION;
        for (int k = 1; k <= REACH; k++) {
            int[] st = stationNear(generator, p.originX + dx * k * PlatMap.Width, p.originZ + dz * k * PlatMap.Width);
            if (st != null) {
                found = st;
                break;
            }
        }
        memo.putIfAbsent(key, found); // computed outside the map's lock: it plans platmaps
        return found == NO_STATION ? null : found;
    }

    /**
     * Link validity, memoised per world: {@code (a, b, axis)} -> whether the route stays in rock and clear of
     * bunkers. Weak keys, so a closed world's answers go with its generator; it was one static map keyed by an
     * identity hash, which grew with every world opened and could hand a later world an earlier one's answers.
     */
    private static final java.util.Map<CityWorldGenerator, java.util.concurrent.ConcurrentHashMap<String, Boolean>> LINKS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Whether the line from station {@code a} to station {@code b} ({@code ew}: a west of b; else a north
     * of b) may be built: every chunk of its route must keep solid ground two blocks over the tunnel's
     * shell (so the roof never breaks out under a valley, a river or the sea), and must not be a bunker
     * or vault (which sit in exactly that band under the hills a long link crosses). A pure function of
     * the two stations; memoised, and filled outside the map (never compute a plan inside a map lock).
     */
    private static boolean linkOk(CityWorldGenerator generator, int[] a, int[] b, boolean ew) {
        java.util.concurrent.ConcurrentHashMap<String, Boolean> links =
                LINKS.computeIfAbsent(generator, g -> new java.util.concurrent.ConcurrentHashMap<>());
        String key = a[0] + "," + a[1] + (ew ? "e" : "s") + b[0] + "," + b[1];
        Boolean known = links.get(key);
        if (known != null)
            return known;
        int top = (ew ? ewFloor(generator) : nsFloor(generator)) + HEIGHT + 4;
        boolean ok = true;
        for (int[] c : route(generator, a, b, ew)) {
            PlatLot lot = generator.getPlatMap(c[0], c[1]).getMapLot(c[0], c[1]);
            if (lot == null || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.BunkerLot
                    || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughBunkerLot
                    || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughVaultLot
                    || lot.getCachedYs() != null && lot.getCachedYs().getMinHeight() < top) {
                ok = false;
                break;
            }
        }
        links.put(key, ok);
        return ok;
    }

    /** The chunks strictly between two linked stations: along a's row (column), the jog, along b's. */
    private static java.util.List<int[]> route(CityWorldGenerator generator, int[] a, int[] b, boolean ew) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        int i = ew ? 0 : 1, j = 1 - i; // i runs along the line, j across it
        int jog = originOf(b[i]) - 1;
        for (int v = a[i] + 1; v <= jog; v++)
            out.add(pt(ew, v, a[j]));
        for (int w = Math.min(a[j], b[j]); w <= Math.max(a[j], b[j]); w++)
            if (w != a[j])
                out.add(pt(ew, jog, w));
        for (int v = jog + 1; v < b[i]; v++)
            out.add(pt(ew, v, b[j]));
        return out;
    }

    private static int[] pt(boolean ew, int along, int across) {
        return ew ? new int[] { along, across } : new int[] { across, along };
    }

    /** The origin chunk of the platmap holding chunk coordinate {@code c} (the generator's calcOrigin). */
    private static int originOf(int c) {
        return Math.floorDiv(c, PlatMap.Width) * PlatMap.Width;
    }

    /**
     * The open sides the link {@code a -> b} gives chunk {@code (x, z)}: along a's row to the column just
     * before b's platmap, a jog there to b's row, then along b's row — the east-west case, with the
     * north-south one its transpose. Zero if the chunk is not on it. The two stations themselves are
     * not "on" the link (their masks are set from whether the link exists).
     */
    private static int linkMask(int x, int z, int[] a, int[] b, boolean ew) {
        int along = ew ? x : z, across = ew ? z : x;
        int ai = ew ? a[0] : a[1], aj = ew ? a[1] : a[0], bi = ew ? b[0] : b[1], bj = ew ? b[1] : b[0];
        int back = ew ? W : N, fwd = ew ? E : S, lo = ew ? N : W, hi = ew ? S : E;
        int jog = originOf(bi) - 1;
        if (across == aj && along > ai && along <= jog)
            return along < jog || bj == aj ? back | fwd : back | (bj > aj ? hi : lo);
        if (along == jog && bj != aj && between(across, aj, bj))
            return across == bj ? (aj < bj ? lo : hi) | fwd : lo | hi;
        if (across == bj && along > jog && along < bi)
            return back | fwd;
        return 0;
    }

    /** The last world asked and its piece memo: {@link #PIECES} is one lock for every thread, taken on every ask. */
    private record Memo(CityWorldGenerator generator, java.util.concurrent.ConcurrentHashMap<Long, Piece> pieces) {}
    private static volatile Memo lastPieces;

    private static java.util.concurrent.ConcurrentHashMap<Long, Piece> pieces(CityWorldGenerator generator) {
        Memo last = lastPieces;
        if (last != null && last.generator() == generator)
            return last.pieces();
        java.util.concurrent.ConcurrentHashMap<Long, Piece> memo = PIECES.computeIfAbsent(generator,
                g -> new java.util.concurrent.ConcurrentHashMap<>());
        lastPieces = new Memo(generator, memo);
        return memo;
    }

    /**
     * What a chunk carries if it has been worked out already (its own lot drew its subway, or something asked),
     * else null: nothing is planned here. For the decoration fence ({@code worldgen/SubwayFence}): a chunk not yet
     * worked out has not drawn its tunnel either, and draws it over whatever a neighbour's feature put there.
     */
    public static Piece known(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!planned(generator))
            return Piece.NONE;
        return pieces(generator).get(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
    }

    public static Piece at(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!planned(generator))
            return Piece.NONE;
        java.util.concurrent.ConcurrentHashMap<Long, Piece> memo = pieces(generator);
        long key = net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ);
        Piece known = memo.get(key);
        if (known != null)
            return known;
        Piece piece = compute(generator, chunkX, chunkZ);
        memo.putIfAbsent(key, piece); // computed outside the map's lock: it plans platmaps
        return piece;
    }

    /**
     * Find the first station each way from {@code p} side by side, before {@link #compute} asks for them one after
     * another: each is memoised, so the answers are the same, only sooner. Out in the country a search runs all six
     * platmaps each way and plans every one of them in full (a wide load of 1,024 chunks, 2026-12-22: 60 of the 79
     * platmaps it planned were first asked for here, 22 s of planning), on the thread that is decorating a chunk
     * its neighbours wait for. Three ways go to the chunk workers' own pool and are waited for by parking only
     * ({@link me.daddychurchill.CityWorld.worldgen.Waiting}); nothing waits on this thread meanwhile, as drawing is
     * never asked from inside a plan.
     */
    private static void searchSideBySide(CityWorldGenerator generator, PlatMap p) {
        java.util.concurrent.ConcurrentHashMap<Long, int[]> memo = FIRST.computeIfAbsent(generator,
                g -> new java.util.concurrent.ConcurrentHashMap<>());
        java.util.List<Integer> unknown = new java.util.ArrayList<>(4);
        for (int dir = 0; dir < 4; dir++)
            if (!memo.containsKey((((long) p.originX << 34) ^ ((p.originZ & 0xFFFFFFFFL) << 2)) | dir))
                unknown.add(dir);
        if (unknown.size() < 2)
            return;
        java.util.List<java.util.concurrent.CompletableFuture<int[]>> others = new java.util.ArrayList<>(3);
        for (int i = 1; i < unknown.size(); i++) {
            int dir = unknown.get(i);
            others.add(java.util.concurrent.CompletableFuture.supplyAsync(() -> firstStation(generator, p, dir),
                    net.minecraft.Util.backgroundExecutor()));
        }
        firstStation(generator, p, unknown.get(0));
        for (var f : others) {
            try {
                me.daddychurchill.CityWorld.worldgen.Waiting.join(f);
            } catch (RuntimeException e) {
                // asked again in line by compute, which reports it there as it always did
            }
        }
    }

    private static Piece compute(CityWorldGenerator generator, int chunkX, int chunkZ) {
        PlatMap p = generator.getPlatMap(chunkX, chunkZ);
        searchSideBySide(generator, p);
        int[] own = stationOf(p);
        int ew = 0, ns = 0;
        boolean station = false;
        int[] east = null, west = null, south = null, north = null;
        Ramp ramp = null;
        if (own != null) {
            // this platmap's station: its links out each way, if the far station is in reach and the route is good
            east = firstStation(generator, p, 0);
            if (east != null && !linkOk(generator, own, east, true))
                east = null;
            west = firstStation(generator, p, 2);
            if (west != null && !linkOk(generator, west, own, true))
                west = null;
            south = firstStation(generator, p, 1);
            if (south != null && !linkOk(generator, own, south, false))
                south = null;
            north = firstStation(generator, p, 3);
            if (north != null && !linkOk(generator, north, own, false))
                north = null;
            station = chunkX == own[0] && chunkZ == own[1];
            int[] loop = loopEnds(generator, p, own, (west != null ? W : 0) | (east != null ? E : 0),
                    (north != null ? N : 0) | (south != null ? S : 0));
            if (station) {
                ew = (west != null ? W : 0) | (east != null ? E : 0);
                ns = (north != null ? N : 0) | (south != null ? S : 0);
                if (loop != null) { // the dead ends open into the loop
                    ew |= loop[0];
                    ns |= loop[1];
                }
            } else {
                if (loop != null)
                    ramp = rampAt(chunkX - own[0], chunkZ - own[1], loop[0], loop[1]);
                if (east != null)
                    ew |= linkMask(chunkX, chunkZ, own, east, true);
                if (west != null)
                    ew |= linkMask(chunkX, chunkZ, west, own, true);
                if (south != null)
                    ns |= linkMask(chunkX, chunkZ, own, south, false);
                if (north != null)
                    ns |= linkMask(chunkX, chunkZ, north, own, false);
            }
        } else {
            // no station here: a line may pass through, between the first station each way along the axis
            int[] w = firstStation(generator, p, 2), e = firstStation(generator, p, 0);
            if (w != null && e != null && originOf(e[0]) - originOf(w[0]) <= REACH * PlatMap.Width
                    && linkOk(generator, w, e, true))
                ew = linkMask(chunkX, chunkZ, w, e, true);
            int[] n = firstStation(generator, p, 3), s2 = firstStation(generator, p, 1);
            if (n != null && s2 != null && originOf(s2[1]) - originOf(n[1]) <= REACH * PlatMap.Width
                    && linkOk(generator, n, s2, false))
                ns = linkMask(chunkX, chunkZ, n, s2, false);
        }
        if (!station && ew == 0 && ns == 0 && ramp == null)
            return Piece.NONE;

        // the chunk either side of the station along a line is a platform if it is a plain straight there
        boolean ewPlatform = own != null && !station && chunkZ == own[1] && Math.abs(chunkX - own[0]) == 1 && ew == (W | E);
        boolean nsPlatform = own != null && !station && chunkX == own[0] && Math.abs(chunkZ - own[1]) == 1 && ns == (N | S);
        int ewWide = 0, nsWide = 0;
        if (station) {
            if ((ew & W) != 0 && (west != null && linkMask(own[0] - 1, own[1], west, own, true) == (W | E)))
                ewWide |= W;
            if ((ew & E) != 0 && east != null && linkMask(own[0] + 1, own[1], own, east, true) == (W | E))
                ewWide |= E;
            if ((ns & N) != 0 && (north != null && linkMask(own[0], own[1] - 1, north, own, false) == (N | S)))
                nsWide |= N;
            if ((ns & S) != 0 && south != null && linkMask(own[0], own[1] + 1, own, south, false) == (N | S))
                nsWide |= S;
        }
        return new Piece(ew, ns, station, ewWide, nsWide, ewPlatform, nsPlatform, ramp);
    }

    /**
     * The interchange's two dead ends, {@code {ewEnd, nsEnd}}, if its station should close them into a
     * loop ({@link Ramp}): exactly one line each way, and the three chunks round the corner between
     * the dead ends clear — never a road crossing (a roundabout's centre digs down through the band),
     * a bunker or vault, or ground too low to roof the upper level. Those chunks are always inside the
     * station's own platmap (it sits in plat 1..8), where no other line runs: a platmap with a station
     * carries only that station's links, along its row and column, which the dead ends face away from.
     */
    private static int[] loopEnds(CityWorldGenerator generator, PlatMap p, int[] own, int ewOpen, int nsOpen) {
        if (Integer.bitCount(ewOpen) != 1 || Integer.bitCount(nsOpen) != 1)
            return null;
        int e = opposite(ewOpen), n = opposite(nsOpen);
        // a train mod's track (subways.loops): a wide loop where its eight chunks are clear, else (and with "none") the
        // two halls end in buffers; "tight" as rails have it. Rails' worlds as they always were.
        if (generator.roadKinds && kitWorld(generator)) {
            String loops = generator.getSettings().subwayLoops;
            if (CityWorldSettingsData.Subways.LOOPS_NONE.equals(loops)
                    || !CityWorldSettingsData.Subways.LOOPS_TIGHT.equals(loops) && !wideLoopFits(generator, own, e, n))
                return null;
        }
        int dx = e == E ? 1 : -1, dz = n == S ? 1 : -1;
        int top = ewFloor(generator) + HEIGHT + 4;
        for (int[] d : new int[][] { { dx, 0 }, { dx, dz }, { 0, dz } }) {
            int cx = own[0] + d[0], cz = own[1] + d[1];
            int px = cx - p.originX, pz = cz - p.originZ;
            if ((px == RoadLot.PlatMapRoadInset - 1 || px == PlatMap.Width - RoadLot.PlatMapRoadInset)
                    && (pz == RoadLot.PlatMapRoadInset - 1 || pz == PlatMap.Width - RoadLot.PlatMapRoadInset))
                return null;
            PlatLot lot = p.getMapLot(cx, cz);
            if (lot == null || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.BunkerLot
                    || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughBunkerLot
                    || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughVaultLot
                    || lot.getCachedYs() != null && lot.getCachedYs().getMinHeight() < top)
                return null;
        }
        return new int[] { e, n };
    }

    /** Whether a line set out for a train mod's track takes an interchange's wide loop ({@code subways.loops} "wide"). */
    public static boolean wideLoops(CityWorldGenerator generator) {
        return generator.roadKinds
                && CityWorldSettingsData.Subways.LOOPS_WIDE.equals(generator.getSettings().subwayLoops);
    }

    /**
     * Whether a wide loop ({@code integration/MetroLine}) fits round the corner of the station at {@code own} between its
     * dead ends {@code e} (east or west) and {@code n} (north or south): the eight chunks of the three by three with the
     * station in its corner all inside the station's own platmap (where no other line runs), none a road crossing's, a
     * bunker's or a vault's, and the ground over each high enough to roof the upper level. Reads only the station's
     * platmap: pure.
     */
    public static boolean wideLoopFits(CityWorldGenerator generator, int[] own, int e, int n) {
        return wideLoopWhyNot(generator, own, e, n) == null;
    }

    /** Why a wide loop does not fit ({@link #wideLoopFits}), or null where it does: for the survey. */
    public static String wideLoopWhyNot(CityWorldGenerator generator, int[] own, int e, int n) {
        int ox = e == E ? 1 : -1, oz = n == S ? 1 : -1;
        PlatMap p = generator.getPlatMap(own[0], own[1]);
        int top = ewFloor(generator) + HEIGHT + 4;
        for (int i = 0; i <= 2; i++)
            for (int j = 0; j <= 2; j++) {
                if (i == 0 && j == 0)
                    continue;
                int cx = own[0] + i * ox, cz = own[1] + j * oz;
                int px = cx - p.originX, pz = cz - p.originZ;
                String at = "chunk " + cx + "," + cz + ": ";
                if (px < 0 || px >= PlatMap.Width || pz < 0 || pz >= PlatMap.Width)
                    return at + "outside the station's platmap";
                if (!generator.getSettings().inCityRange(cx, cz))
                    return at + "out of the city's range";
                PlatLot lot = p.getMapLot(cx, cz);
                if (lot == null)
                    return at + "no lot";
                // (a plain crossing's sewer is far over the band; a roundabout's centre may dig a pit down through it)
                if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.RoundaboutCenterLot)
                    return at + "a roundabout's centre";
                if (lot instanceof me.daddychurchill.CityWorld.Plats.Nature.BunkerLot
                        || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughBunkerLot
                        || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughVaultLot)
                    return at + lot.getClass().getSimpleName();
                if (lot.getCachedYs() != null && lot.getCachedYs().getMinHeight() < top)
                    return at + "low ground (" + lot.getCachedYs().getMinHeight() + ", wants " + top + ")";
            }
        return null;
    }

    /**
     * An interchange's loop as this world has it, for the survey: null where the station at {@code (chunkX, chunkZ)} is
     * not one (exactly one line each way), else its dead ends and whether a wide loop fits there and why not.
     */
    public static String loopReport(CityWorldGenerator generator, int chunkX, int chunkZ) {
        PlatMap p = generator.getPlatMap(chunkX, chunkZ);
        int[] own = stationOf(p);
        if (own == null || own[0] != chunkX || own[1] != chunkZ)
            return null;
        Piece piece = at(generator, chunkX, chunkZ);
        boolean ewLoop = false;
        for (Line l : linesAt(generator, chunkX, chunkZ))
            ewLoop |= l.loop();
        int ew = 0, ns = 0;
        for (Line l : linesAt(generator, chunkX, chunkZ)) {
            if (l.loop())
                continue;
            if (l.ew())
                ew |= l.a()[0] == chunkX && l.a()[1] == chunkZ ? E : W;
            else
                ns |= l.a()[0] == chunkX && l.a()[1] == chunkZ ? S : N;
        }
        if (Integer.bitCount(ew) != 1 || Integer.bitCount(ns) != 1)
            return null;
        int e = opposite(ew), n = opposite(ns);
        String why = wideLoopWhyNot(generator, own, e, n);
        return "interchange " + chunkX + "," + chunkZ + " (dead ends " + (e == E ? "east" : "west") + " and "
                + (n == S ? "south" : "north") + "): " + (ewLoop ? "a loop" : "no loop (the halls end in buffers)")
                + "; a wide loop " + (why == null ? "fits" : "does not fit: " + why) + " (piece " + piece.ewMask() + "/"
                + piece.nsMask() + ")";
    }

    /**
     * A wide loop's tunnel in one chunk ({@code integration/MetroLine.LoopTunnel}): the room round both tracks at their
     * own heights, a bed under it, the white tile and smooth stone round it in three dimensions (as {@link #ramp}), and
     * the lamps over the tracks.
     */
    public static void loopTunnel(RealBlocks chunk, int y0, boolean[][][] in, java.util.List<int[]> lamps, boolean ruined) {
        int ny = in[0].length;
        for (int x = 0; x < 16; x++)
            for (int k = 0; k < ny; k++)
                for (int z = 0; z < 16; z++) {
                    int y = y0 + k, i = x + 2, j = z + 2;
                    if (in[i][k][j])
                        chunk.setBlock(x, y, z, Material.AIR);
                    else if (k + 1 < ny && in[i][k + 1][j])
                        chunk.setBlock(x, y, z, BED);
                    else if (k > 0 && in[i][k - 1][j])
                        chunk.setBlock(x, y, z, SHELL);
                    else if (near20(in, i, k, j, 1, 0))
                        chunk.setBlock(x, y, z, TILE);
                    else if (near20(in, i, k, j, 2, 1))
                        chunk.setBlock(x, y, z, SHELL);
                }
        for (int[] l : lamps)
            chunk.setBlock(l[0], l[1], l[2], ruined && Math.floorMod(l[0] * 7 + l[2] * 13 + chunk.sectionX + chunk.sectionZ, 5) < 3
                    ? DEAD_LIGHT : LIGHT);
    }

    /** As {@link #near}, on a room twenty columns across (a chunk and two each side). */
    private static boolean near20(boolean[][][] in, int x, int k, int z, int r, int v) {
        for (int dx = -r; dx <= r; dx++)
            for (int dk = -v; dk <= v; dk++)
                for (int dz = -r; dz <= r; dz++) {
                    int nx = x + dx, nk = k + dk, nz = z + dz;
                    if (nx >= 0 && nx < 20 && nz >= 0 && nz < 20 && nk >= 0 && nk < in[0].length && in[nx][nk][nz])
                        return true;
                }
        return false;
    }

    /**
     * The loop chunk at {@code (dx, dz)} from the station, closing dead ends {@code e} (east-west) and
     * {@code n} (north-south): out past the upper hall's end, across the corner, and back into the lower
     * hall's end, turning the same way each time. Eight of descent: 1+2, 1+1, 2+1 sloped rails.
     */
    private static Ramp rampAt(int dx, int dz, int e, int n) {
        int ox = e == E ? 1 : -1, oz = n == S ? 1 : -1;
        if (dx == ox && dz == 0)
            return new Ramp(opposite(e), n, 0, 1, 2);
        if (dx == ox && dz == oz)
            return new Ramp(opposite(n), opposite(e), 3, 1, 1);
        if (dx == 0 && dz == oz)
            return new Ramp(e, opposite(n), 5, 2, 1);
        return null;
    }

    /** {@code v} strictly past {@code from} on the way to {@code to}, up to and including {@code to}. */
    private static boolean between(int v, int from, int to) {
        return to > from ? v > from && v <= to : v < from && v >= to;
    }

    // ---- the lines, for a train mod's own track (integration/MetroKits) ----------------------------

    /** The levels a chunk of a line is on: the east-west one, the north-south one, an interchange's loop between. */
    public static final int LEVEL_EW = 0, LEVEL_NS = 1, LEVEL_LOOP = 2;

    /**
     * One line of the network, for a train mod that keeps a network of its own beside the blocks: the link from
     * station {@code a} to station {@code b} on one level ({@code ew}: a is west of b; else north of it), or an
     * interchange's loop at station {@code a} ({@code loop}; {@code b} is then its two dead ends, {ewEnd, nsEnd}).
     */
    public record Line(int[] a, int[] b, boolean ew, boolean loop) {

        /** The line's name in the world's record of what has been handed to a train mod. */
        public String key() {
            return loop ? "metro:loop:" + a[0] + "," + a[1]
                    : "metro:" + (ew ? "ew:" : "ns:") + a[0] + "," + a[1] + ">" + b[0] + "," + b[1];
        }
    }

    /** One chunk of a line, in the line's order, and which level of it the line is on. */
    public record Step(int x, int z, int level) {
    }

    /**
     * The lines through this chunk, or out of its platmap's station: what a train mod is handed when the chunk comes
     * in. The same lines {@link #at} draws (it asks the same stations and the same routes). Plans platmaps: never from
     * the server thread.
     */
    public static java.util.List<Line> linesAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
        java.util.List<Line> out = new java.util.ArrayList<>();
        if (!planned(generator))
            return out;
        PlatMap p = generator.getPlatMap(chunkX, chunkZ);
        int[] own = stationOf(p);
        if (own != null) {
            int[] east = firstStation(generator, p, 0), west = firstStation(generator, p, 2),
                    south = firstStation(generator, p, 1), north = firstStation(generator, p, 3);
            if (east != null && !linkOk(generator, own, east, true))
                east = null;
            if (west != null && !linkOk(generator, west, own, true))
                west = null;
            if (south != null && !linkOk(generator, own, south, false))
                south = null;
            if (north != null && !linkOk(generator, north, own, false))
                north = null;
            if (west != null)
                out.add(new Line(west, own, true, false));
            if (east != null)
                out.add(new Line(own, east, true, false));
            if (north != null)
                out.add(new Line(north, own, false, false));
            if (south != null)
                out.add(new Line(own, south, false, false));
            int[] loop = loopEnds(generator, p, own, (west != null ? W : 0) | (east != null ? E : 0),
                    (north != null ? N : 0) | (south != null ? S : 0));
            if (loop != null)
                out.add(new Line(own, loop, false, true));
        } else {
            Piece piece = at(generator, chunkX, chunkZ);
            int[] w = firstStation(generator, p, 2), e = firstStation(generator, p, 0);
            if (piece.ewMask() != 0 && w != null && e != null)
                out.add(new Line(w, e, true, false));
            int[] n = firstStation(generator, p, 3), s2 = firstStation(generator, p, 1);
            if (piece.nsMask() != 0 && n != null && s2 != null)
                out.add(new Line(n, s2, false, false));
        }
        return out;
    }

    /**
     * As {@link #linesAt}, and in a platmap with no station of its own the line along its row (column) between the
     * first stations each way whether or not the plan's route runs through this chunk: a line set out for a train mod's
     * track ({@code integration/MetroLine}) may leave its row for the next in long bends anywhere between its two halls.
     */
    public static java.util.List<Line> kitLinesAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!planned(generator))
            return new java.util.ArrayList<>();
        PlatMap p = generator.getPlatMap(chunkX, chunkZ);
        if (stationOf(p) != null)
            return linesAt(generator, chunkX, chunkZ);
        java.util.List<Line> out = new java.util.ArrayList<>();
        int[] w = firstStation(generator, p, 2), e = firstStation(generator, p, 0);
        if (w != null && e != null && originOf(e[0]) - originOf(w[0]) <= REACH * PlatMap.Width && linkOk(generator, w, e, true))
            out.add(new Line(w, e, true, false));
        int[] n = firstStation(generator, p, 3), s2 = firstStation(generator, p, 1);
        if (n != null && s2 != null && originOf(s2[1]) - originOf(n[1]) <= REACH * PlatMap.Width
                && linkOk(generator, n, s2, false))
            out.add(new Line(n, s2, false, false));
        return out;
    }

    /**
     * Whether a chunk off a line's planned route may carry it ({@code integration/MetroLine}'s long bends): as the
     * route's own chunks must ({@link #linkOk}: solid ground two over the tunnel's shell, no bunker or vault), inside the
     * city's range, and never a road crossing's (a roundabout's centre digs down through the band).
     */
    public static boolean clearFor(CityWorldGenerator generator, int chunkX, int chunkZ, boolean ew) {
        return whyNotClear(generator, chunkX, chunkZ, ew) == null;
    }

    /** What keeps a line's long bends out of a chunk ({@link #clearFor}), or null. */
    public static String whyNotClear(CityWorldGenerator generator, int chunkX, int chunkZ, boolean ew) {
        if (!generator.getSettings().inCityRange(chunkX, chunkZ))
            return "out of the city's range";
        PlatMap p = generator.getPlatMap(chunkX, chunkZ);
        int px = chunkX - p.originX, pz = chunkZ - p.originZ;
        if ((px == RoadLot.PlatMapRoadInset - 1 || px == PlatMap.Width - RoadLot.PlatMapRoadInset)
                && (pz == RoadLot.PlatMapRoadInset - 1 || pz == PlatMap.Width - RoadLot.PlatMapRoadInset))
            return "a road crossing";
        int[] own = stationOf(p);
        if (own != null && own[0] == chunkX && own[1] == chunkZ)
            return "a station";
        int top = (ew ? ewFloor(generator) : nsFloor(generator)) + HEIGHT + 4;
        PlatLot lot = p.getMapLot(chunkX, chunkZ);
        if (lot == null)
            return "no lot";
        if (lot instanceof me.daddychurchill.CityWorld.Plats.Nature.BunkerLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughBunkerLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.Nature.RoadThroughVaultLot)
            return lot.getClass().getSimpleName();
        if (lot.getCachedYs() != null && lot.getCachedYs().getMinHeight() < top)
            return "low ground (" + lot.getCachedYs().getMinHeight() + ")";
        return null;
    }

    /**
     * The chunks of a line in order, from {@code a} to {@code b}: each end's station with its platform chunks on
     * the line's axis (both sides: a station's platform reaches past the station chunk), and the route between; or
     * for a loop, the station's east-west hall, the three chunks of the loop, the station's north-south hall.
     */
    public static java.util.List<Step> stepsOf(CityWorldGenerator generator, Line line) {
        java.util.List<Step> out = new java.util.ArrayList<>();
        int[] a = line.a();
        if (line.loop()) {
            int e = line.b()[0], n = line.b()[1];
            int ox = e == E ? 1 : -1, oz = n == S ? 1 : -1;
            // (each hall whole: its platform chunk on the far side from the loop as well)
            Piece station = at(generator, a[0], a[1]);
            if ((station.ewWide() & opposite(e)) != 0)
                out.add(new Step(a[0] - ox, a[1], LEVEL_EW));
            out.add(new Step(a[0], a[1], LEVEL_EW));
            out.add(new Step(a[0] + ox, a[1], LEVEL_LOOP));
            out.add(new Step(a[0] + ox, a[1] + oz, LEVEL_LOOP));
            out.add(new Step(a[0], a[1] + oz, LEVEL_LOOP));
            out.add(new Step(a[0], a[1], LEVEL_NS));
            if ((station.nsWide() & opposite(n)) != 0)
                out.add(new Step(a[0], a[1] - oz, LEVEL_NS));
            return out;
        }
        boolean ew = line.ew();
        int level = ew ? LEVEL_EW : LEVEL_NS;
        int[] b = line.b();
        int back = ew ? W : N, fwd = ew ? E : S;
        Piece pa = at(generator, a[0], a[1]), pb = at(generator, b[0], b[1]);
        int aWide = ew ? pa.ewWide() : pa.nsWide(), bWide = ew ? pb.ewWide() : pb.nsWide();
        if ((aWide & back) != 0)
            out.add(new Step(a[0] - (ew ? 1 : 0), a[1] - (ew ? 0 : 1), level));
        out.add(new Step(a[0], a[1], level));
        // (the route's chunks in the order a train passes them: its jog is listed by coordinate, whichever way it goes)
        java.util.List<int[]> left = new java.util.ArrayList<>(route(generator, a, b, ew));
        int[] at = a;
        while (!left.isEmpty()) {
            int next = 0;
            for (int i = 0; i < left.size(); i++)
                if (Math.abs(left.get(i)[0] - at[0]) + Math.abs(left.get(i)[1] - at[1]) == 1) {
                    next = i;
                    break;
                }
            at = left.remove(next);
            out.add(new Step(at[0], at[1], level));
        }
        out.add(new Step(b[0], b[1], level));
        if ((bWide & fwd) != 0)
            out.add(new Step(b[0] + (ew ? 1 : 0), b[1] + (ew ? 0 : 1), level));
        return out;
    }

    // ---- drawing -------------------------------------------------------------------------------

    /**
     * Everything below street level for this chunk: called from the end of every city lot's decoration
     * (the station lot calls it itself, first, since its stairs cut through what this draws).
     */
    public static void generate(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Odds odds) {
        // a train mod's own track (integration/MetroKits): the tunnels and halls without rails, the mod's track after
        boolean kit = me.daddychurchill.CityWorld.integration.MetroKits.of(generator) != null;
        if (!kit) {
            // an electric line (Railcraft) lays every piece from the electric pools: see Railway
            // and the subway's own track and trains, where a pack gives it any (Railway.inSubway)
            Railway.inSubway(() -> Railway.electrified(Railway.electricLine(generator), () -> draw(generator, lot, chunk, odds)));
            return;
        }
        KIT.set(true);
        try {
            draw(generator, lot, chunk, odds);
        } finally {
            KIT.set(false);
        }
        if (!(lot instanceof SubwayStationLot)) // (the station lot lays it after its stairs: layTrack)
            me.daddychurchill.CityWorld.integration.MetroKits.draw(generator, chunk);
    }

    /** A station lot's own chunk, its stairs cut: a train mod's track, where the world's subway is laid in one. */
    public static void layTrack(CityWorldGenerator generator, RealBlocks chunk) {
        if (me.daddychurchill.CityWorld.integration.MetroKits.of(generator) != null)
            me.daddychurchill.CityWorld.integration.MetroKits.draw(generator, chunk);
    }

    /**
     * Whether the drawing in hand is for a train mod's own track ({@link #generate}): no rails, powered rails,
     * redstone, stops, batteries or parked trains of ours; no pillars between a hall's tracks and the arch a block
     * wider at the height of a car's roof, so a train two and a half blocks wide (a tube train's) runs clear.
     */
    private static final ThreadLocal<Boolean> KIT = ThreadLocal.withInitial(() -> false);

    private static void draw(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Odds odds) {
        Piece piece = at(generator, chunk.sectionX, chunk.sectionZ);
        // a train mod's track: the lines set out along their own long bends, which leave the plan's jog
        java.util.List<me.daddychurchill.CityWorld.integration.MetroLine> swept = KIT.get()
                ? me.daddychurchill.CityWorld.integration.MetroKits.sweptThrough(generator, chunk.sectionX, chunk.sectionZ)
                : java.util.List.of();
        if (!piece.any() && swept.isEmpty())
            return;
        boolean ruined = generator.isApocalypseStyle();
        int lineColour = Math.floorMod(chunk.sectionX / PlatMap.Width * 31 + chunk.sectionZ / PlatMap.Width * 17, LINE_COLOURS.length);
        Material stripe = lot instanceof SubwayStationLot s ? s.lineColour() : LINE_COLOURS[lineColour];
        if (piece.station()) {
            String name = lot instanceof SubwayStationLot s ? s.stationName(generator) : "Subway";
            hall(generator, chunk, odds, ewFloor(generator), true, piece.ewMask(), piece.ewWide(), stripe, ruined, name);
            if (piece.nsMask() != 0)
                hall(generator, chunk, odds, nsFloor(generator), false, piece.nsMask(), piece.nsWide(), stripe, ruined, name);
            return;
        }
        // an interchange's wide loop in a train mod's track: its own tunnel round the station's corner, not the plan's
        boolean wide = false;
        for (var line : swept) {
            var room = line.loopTunnelIn(chunk.sectionX, chunk.sectionZ);
            if (room != null) {
                loopTunnel(chunk, room.y0(), room.in(), room.lamps(), ruined);
                wide = true;
            }
        }
        if (piece.ramp() != null && !wide)
            ramp(chunk, odds, ewFloor(generator), piece.ramp(), ruined);
        boolean ewSwept = false, nsSwept = false;
        for (var line : swept) {
            if (line.loop)
                continue;
            var tunnel = line.tunnelIn(chunk.sectionX, chunk.sectionZ);
            if (tunnel != null)
                sweptTunnel(generator, chunk, odds, line.eastWest ? ewFloor(generator) : nsFloor(generator), tunnel.inside(),
                        tunnel.lamps(), tunnel.rods(), ruined);
            if (line.replaces(chunk.sectionX, chunk.sectionZ)) {
                ewSwept |= line.eastWest;
                nsSwept |= !line.eastWest;
            }
        }
        if (piece.ewMask() != 0 && !(ewSwept && !piece.ewPlatform())) {
            if (piece.ewPlatform())
                hall(generator, chunk, odds, ewFloor(generator), true, piece.ewMask(),
                        chunk.sectionX < stationNear(generator, chunk.sectionX, chunk.sectionZ)[0] ? E : W, stripe, ruined);
            else
                tunnel(generator, chunk, odds, ewFloor(generator), piece.ewMask(), ruined);
        }
        if (piece.nsMask() != 0 && !(nsSwept && !piece.nsPlatform())) {
            if (piece.nsPlatform())
                hall(generator, chunk, odds, nsFloor(generator), false, piece.nsMask(),
                        chunk.sectionZ < stationNear(generator, chunk.sectionX, chunk.sectionZ)[1] ? S : N, stripe, ruined);
            else
                tunnel(generator, chunk, odds, nsFloor(generator), piece.nsMask(), ruined);
        }
        nameHalls(generator, chunk);
    }

    /**
     * The station's name on the walls of the platforms in this chunk, in big letters (8.2). The station's own lot
     * calls it once its stairs are cut; a platform chunk beside it is named with the rest of its hall.
     */
    public static void nameHalls(CityWorldGenerator generator, RealBlocks chunk) {
        if (!BuildingSigns.enabled(generator))
            return;
        Piece piece = at(generator, chunk.sectionX, chunk.sectionZ);
        if (!piece.station() && !piece.ewPlatform() && !piece.nsPlatform())
            return;
        PlatMap platmap = generator.getPlatMap(chunk.sectionX, chunk.sectionZ);
        int[] own = stationOf(platmap);
        if (own == null || !(platmap.getMapLot(own[0], own[1]) instanceof SubwayStationLot station))
            return;
        String name = station.ownName(generator, platmap, own[0] - platmap.originX, own[1] - platmap.originZ);
        if (name == null)
            return; // a world without street names: there is nothing to tell this station from the next by
        int line = rgbOf(station.lineColour());
        if (piece.station() || piece.ewPlatform())
            BuildingSigns.platform(generator, chunk, ewFloor(generator), true, name, line, own);
        if (piece.station() ? piece.nsMask() != 0 : piece.nsPlatform())
            BuildingSigns.platform(generator, chunk, nsFloor(generator), false, name, line, own);
    }

    /**
     * The arched profile of a tunnel, the road tunnels' shape: full width for three blocks, then a step
     * in, then the crown. {@code lo}/{@code hi} are the interior's across-extent at height {@code dy}
     * above the floor (1-based; 0 and HEIGHT+1 are the floor and ceiling slabs).
     */
    static int lo(int dy) {
        if (KIT.get())
            return dy <= KIT_TOP ? 4 : 5;
        return dy <= 3 ? 5 : dy <= 5 ? 6 : 7;
    }

    /**
     * A train mod's track ({@link #KIT}): the two tracks at 5 and 10 across (five apart), the bed 4..11 and the yellow
     * edges at 3 and 12, so a train three wide on each track has a block between it and the edge's far side and two
     * between it and the train on the other track; the tunnel is eight wide up to {@link #KIT_TOP} over the floor (a
     * car's roof at four over its rail) and six in the crown above. Rails' worlds keep 6 and 9.
     */
    public static final int[] KIT_TRACKS = { 5, 10 }, RAIL_TRACKS = { 6, 9 };
    /** The highest interior height (over the floor) at the kit tunnel's full width: a car's roof. */
    public static final int KIT_TOP = 5;

    /** The two tracks' places across a straight, for the drawing in hand. */
    static int[] tracks() {
        return KIT.get() ? KIT_TRACKS : RAIL_TRACKS;
    }

    /** Whether this world's subway is laid in a train mod's track ({@code integration/MetroKits}). */
    public static boolean kitWorld(CityWorldGenerator generator) {
        return me.daddychurchill.CityWorld.integration.MetroKits.of(generator) != null;
    }

    static int hi(int dy) {
        return 15 - lo(dy);
    }

    /**
     * A running tunnel: at each height, the centre square plus an arm out to each open side, so a
     * straight, a bend and (never planned, but drawable) a junction are one shape; the profile narrows
     * with height ({@link #lo}) into the road tunnels' arch. Every cell beside the interior is lined
     * in white tile and the layer behind that in smooth stone, floor to ceiling, so the box is sealed
     * against whatever it cuts through. A glowing rod runs each wall at head height on a straight, and
     * lights sit in the crown every four blocks (dark, some of them, in a ruin).
     */
    static void tunnel(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floorY, int mask, boolean ruined) {
        boolean bend = isBend(mask);
        boolean[][][] inside = bend ? bendProfile(mask) : profile(mask);
        int ceilY = floorY + HEIGHT + 1;
        for (int dy = 0; dy <= HEIGHT + 1; dy++) {
            boolean[][] at = dy == 0 ? inside[1] : dy == HEIGHT + 1 ? inside[HEIGHT] : inside[dy];
            boolean slab = dy == 0 || dy == HEIGHT + 1;
            int y = floorY + dy;
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    if (at[x][z])
                        chunk.setBlock(x, y, z, slab ? (dy == 0 ? Railway.bed() : SHELL) : Material.AIR);
                    else if (nextToInside(at, x, z, 1))
                        chunk.setBlock(x, y, z, slab ? SHELL : TILE);
                    else if (nextToInside(at, x, z, 2))
                        chunk.setBlock(x, y, z, SHELL);
                }
        }
        // lights in the crown, dark in a ruin (round a bend, three along the crown's arc)
        int[][] lamps = bend ? bendLamps(mask) : null;
        for (int i = 2; i < 16; i += 4) {
            int x, z;
            if (bend) {
                if (i / 4 >= lamps.length)
                    break;
                x = lamps[i / 4][0];
                z = lamps[i / 4][1];
            } else {
                x = mask == (N | S) ? 7 + (i / 4 & 1) : i;
                z = mask == (N | S) ? i : 7 + (i / 4 & 1);
            }
            if (inside[HEIGHT][x][z])
                chunk.setBlock(x, ceilY, z, ruined && Math.floorMod(chunk.sectionX * 7 + chunk.sectionZ * 13 + i, 5) < 3
                        ? DEAD_LIGHT : LIGHT);
        }
        // the conduit: a rod along each wall at head height, the length of a straight (a train mod's track: in the
        // arch's shoulders over each track, clear of a car's side)
        if (mask == (W | E) || mask == (N | S))
            rods(generator, chunk, KIT.get() ? floorY + KIT_TOP + 1 : floorY + 3, mask == (W | E), ruined, KIT.get() ? KIT_TRACKS : new int[] { 5, 10 });
        if (!KIT.get())
            rails(chunk, odds, floorY, mask, ruined);
        if (ruined)
            ruin(generator, chunk, odds, floorY, mask, inside[1]);
    }

    /**
     * A tunnel of a line set out for a train mod's track along its own curves ({@code integration/MetroLine}, a line
     * that leaves one row for another in two long bends): {@code inside} is the interior at each height over the floor
     * (1..HEIGHT), {@code inside[dy][x + 2][z + 2]} for this chunk's columns and two each side (so the lining at the
     * chunk's edge sees its neighbour's interior); lined and lit as {@link #tunnel}, the lamps and rods where the line
     * gives them.
     */
    public static void sweptTunnel(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floorY, boolean[][][] inside,
            java.util.List<int[]> lamps, java.util.List<int[]> rods, boolean ruined) {
        {
            for (int dy = 0; dy <= HEIGHT + 1; dy++) {
                boolean[][] at = dy == 0 ? inside[1] : dy == HEIGHT + 1 ? inside[HEIGHT] : inside[dy];
                boolean slab = dy == 0 || dy == HEIGHT + 1;
                int y = floorY + dy;
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        if (at[x + 2][z + 2])
                            chunk.setBlock(x, y, z, slab ? (dy == 0 ? BED : SHELL) : Material.AIR);
                        else if (nextToInside(at, x + 2, z + 2, 1, 20))
                            chunk.setBlock(x, y, z, slab ? SHELL : TILE);
                        else if (nextToInside(at, x + 2, z + 2, 2, 20))
                            chunk.setBlock(x, y, z, SHELL);
                    }
            }
            int ceilY = floorY + HEIGHT + 1;
            for (int[] l : lamps)
                if (inside[HEIGHT][l[0] + 2][l[1] + 2])
                    chunk.setBlock(l[0], ceilY, l[1], ruined && Math.floorMod(l[0] * 7 + l[1] * 13 + chunk.sectionX + chunk.sectionZ, 5) < 3
                            ? DEAD_LIGHT : LIGHT);
            for (int[] r : rods)
                if (chunk.isEmpty(r[0], floorY + KIT_TOP + 1, r[1]))
                    chunk.setBlock(r[0], floorY + KIT_TOP + 1, r[1], ROD, r[2] == 0 ? BlockFace.EAST : BlockFace.SOUTH);
            if (ruined) {
                boolean[][] floor = new boolean[16][16];
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        floor[x][z] = inside[1][x + 2][z + 2];
                ruin(generator, chunk, odds, floorY, 0, floor);
            }
        }
    }

    /** The tunnel's interior at each height above the floor (1..HEIGHT): the arch, with an arm to each open side. */
    static boolean[][][] profile(int mask) {
        boolean[][][] inside = new boolean[HEIGHT + 2][16][16];
        for (int dy = 1; dy <= HEIGHT; dy++) {
            int l = lo(dy), h = hi(dy);
            for (int x = l; x <= h; x++)
                for (int z = l; z <= h; z++)
                    inside[dy][x][z] = true;
            for (int i = 0; i < l; i++)
                for (int j = l; j <= h; j++) {
                    if ((mask & W) != 0)
                        inside[dy][i][j] = true;
                    if ((mask & E) != 0)
                        inside[dy][15 - i][j] = true;
                    if ((mask & N) != 0)
                        inside[dy][j][i] = true;
                    if ((mask & S) != 0)
                        inside[dy][j][15 - i] = true;
                }
        }
        return inside;
    }

    /**
     * A chunk of the loop between an interchange's dead ends ({@link Ramp}): the tunnel's arch and
     * lining over a floor that steps down a block per sloped rail. Built as a solid of interior cells
     * and lined around in three dimensions, so the stepped ceiling and floor are sealed like the rest.
     * The sloped rails are powered, over redstone, so a cart climbs back up; a ruin's are plain.
     */
    static void ramp(RealBlocks chunk, Odds odds, int topFloor, Ramp r, boolean ruined) {
        int mask = r.in() | r.out();
        boolean[][][] prof = profile(mask);
        if (KIT.get()) // (a train mod's track: the curve's cars clear of the corner, as a bend's)
            for (int line : KIT_TRACKS)
                for (int[] c : arc(mask, line))
                    for (int dy = 1; dy <= KIT_TOP; dy++)
                        for (int dx = -1; dx <= 1; dx++)
                            for (int dz = -1; dz <= 1; dz++) {
                                int nx = c[0] + dx, nz = c[1] + dz;
                                if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16)
                                    prof[dy][nx][nz] = true;
                            }
        int y0 = topFloor - (r.top() + r.rIn() + r.rOut()) - 1, y1 = topFloor - r.top() + HEIGHT + 2;
        int ny = y1 - y0 + 1;
        boolean[][][] in = new boolean[16][ny][16];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int f = topFloor - r.drop(x, z);
                for (int dy = 1; dy <= HEIGHT; dy++)
                    if (prof[dy][x][z])
                        in[x][f + dy - y0][z] = true;
            }
        for (int x = 0; x < 16; x++)
            for (int k = 0; k < ny; k++)
                for (int z = 0; z < 16; z++) {
                    int y = y0 + k;
                    if (in[x][k][z])
                        chunk.setBlock(x, y, z, Material.AIR);
                    else if (k + 1 < ny && in[x][k + 1][z])
                        chunk.setBlock(x, y, z, Railway.bed());
                    else if (k > 0 && in[x][k - 1][z])
                        chunk.setBlock(x, y, z, SHELL);
                    else if (near(in, x, k, z, 1, 0))
                        chunk.setBlock(x, y, z, TILE);
                    else if (near(in, x, k, z, 2, 1))
                        chunk.setBlock(x, y, z, SHELL);
                }
        // lights in the crown: along each arm and over the curve
        int[][] lamps = new int[][] { armCell(r.in(), 2), armCell(r.out(), 2), { 7, 7 }, { 8, 8 } };
        for (int[] l : lamps) {
            int x = l[0], z = l[1];
            if (prof[HEIGHT][x][z])
                chunk.setBlock(x, topFloor - r.drop(x, z) + HEIGHT + 1, z,
                        ruined && Math.floorMod(chunk.sectionX * 7 + chunk.sectionZ * 13 + x + z, 5) < 3 ? DEAD_LIGHT : LIGHT);
        }
        // the tracks: the bend's two curves (see rails), each cell at its own floor, sloped on the arms
        int a = mask & (W | E), b = mask & (N | S);
        int zFar = b == S ? 6 : 9, zNear = 15 - zFar;
        int xFar = a == W ? 9 : 6, xNear = 15 - xFar;
        RailShape corner = a == W ? (b == S ? RailShape.SOUTH_WEST : RailShape.NORTH_WEST)
                : (b == S ? RailShape.SOUTH_EAST : RailShape.NORTH_EAST);
        for (int[] t : KIT.get() ? new int[0][] : new int[][] { { xFar, zFar }, { xNear, zNear } }) {
            int cx = t[0], cz = t[1];
            for (int x = a == W ? 0 : 15; x != cx; x += a == W ? 1 : -1)
                rampRail(chunk, odds, r, topFloor, x, cz, RailShape.EAST_WEST, ruined);
            for (int z = b == S ? 15 : 0; z != cz; z += b == S ? -1 : 1)
                rampRail(chunk, odds, r, topFloor, cx, z, RailShape.NORTH_SOUTH, ruined);
            chunk.setBlock(cx, topFloor - r.drop(cx, cz) + 1, cz, Railway.track(ruined), corner, false);
        }
    }

    /** One rail of a ramp: sloped where its arm descends (rising toward the higher neighbour), else {@code flat}. */
    private static void rampRail(RealBlocks chunk, Odds odds, Ramp r, int topFloor, int x, int z, RailShape flat,
            boolean ruined) {
        int i = fromEdge(r.in(), x, z), j = fromEdge(r.out(), x, z);
        RailShape shape = i >= 1 && i <= r.rIn() ? ascending(r.in())
                : i >= 5 && j >= 1 && j <= r.rOut() ? ascending(opposite(r.out())) : null;
        rail(chunk, odds, x, topFloor - r.drop(x, z), z, shape == null ? flat : shape, shape != null && !ruined, ruined, ruined);
    }

    private static RailShape ascending(int side) {
        return side == N ? RailShape.ASCENDING_NORTH : side == S ? RailShape.ASCENDING_SOUTH
                : side == E ? RailShape.ASCENDING_EAST : RailShape.ASCENDING_WEST;
    }

    /** The crown cell {@code d} in from the edge on {@code side}. */
    private static int[] armCell(int side, int d) {
        return side == W ? new int[] { d, 7 } : side == E ? new int[] { 15 - d, 8 }
                : side == N ? new int[] { 8, d } : new int[] { 7, 15 - d };
    }

    /** Whether any interior cell lies within {@code r} across and {@code v} up or down of {@code (x, k, z)}. */
    private static boolean near(boolean[][][] in, int x, int k, int z, int r, int v) {
        for (int dx = -r; dx <= r; dx++)
            for (int dk = -v; dk <= v; dk++)
                for (int dz = -r; dz <= r; dz++) {
                    int nx = x + dx, nk = k + dk, nz = z + dz;
                    if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16 && nk >= 0 && nk < in[0].length && in[nx][nk][nz])
                        return true;
                }
        return false;
    }

    /**
     * End rods laid end to end along the full chunk at {@code y}, on the two across lines given, pointing along.
     * (8.2) With a pack's strip light ({@code #cityworld:light/strip}) the line is of those, each mounted on the wall
     * it runs beside (else on the ceiling); now and then one is the broken, flickering one
     * ({@code #cityworld:light/strip_broken}, settings {@code treasures.interiors.lights.subwayFlickering}), and in a
     * ruined subway two in five are gone and two in five broken. Which is which is the place's, no dice thrown.
     */
    static void rods(CityWorldGenerator generator, RealBlocks chunk, int y, boolean alongX, boolean ruined,
            int... acrossLines) {
        java.util.List<Material> strips = MaterialTags.resolve(MaterialTags.LIGHT_STRIP);
        java.util.List<Material> broken = MaterialTags.resolve(MaterialTags.LIGHT_STRIP_BROKEN);
        double flicker = generator.getSettings().interiors.lights().subwayFlickering();
        for (int across : acrossLines)
            for (int along = 0; along < 16; along++) {
                int x = alongX ? along : across, z = alongX ? across : along;
                if (!chunk.isEmpty(x, y, z))
                    continue;
                if (strips.isEmpty()) {
                    chunk.setBlock(x, y, z, ROD, alongX ? BlockFace.EAST : BlockFace.SOUTH);
                    continue;
                }
                long h = me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x57219L, chunk.getBlockX(x), y, chunk.getBlockZ(z));
                double roll = (h >>> 11) * 0x1.0p-53;
                boolean dead = ruined ? roll >= 0.2 && roll < 0.6 : roll < flicker;
                if (ruined && roll >= 0.6 || dead && broken.isEmpty() && ruined)
                    continue; // gone
                java.util.List<Material> pool = dead && !broken.isEmpty() ? broken : strips;
                Material strip = pool.get((int) Math.floorMod(h >>> 3, (long) pool.size()));
                // the wall it runs beside: the side the line is nearer
                int sx = alongX ? 0 : across < 8 ? -1 : 1, sz = alongX ? across < 8 ? -1 : 1 : 0;
                boolean onWall = x + sx >= 0 && x + sx < 16 && z + sz >= 0 && z + sz < 16 && !chunk.isEmpty(x + sx, y, z + sz);
                net.minecraft.core.Direction out = alongX ? (sz < 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH)
                        : (sx < 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST);
                chunk.setBlockState(x, y, z, onWall
                        ? MaterialTags.mounted(strip, net.minecraft.world.level.block.state.properties.AttachFace.WALL, out)
                        : MaterialTags.mounted(strip, net.minecraft.world.level.block.state.properties.AttachFace.CEILING,
                                alongX ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.SOUTH));
            }
    }

    private static boolean nextToInside(boolean[][] inside, int x, int z, int r) {
        return nextToInside(inside, x, z, r, 16);
    }

    private static boolean nextToInside(boolean[][] inside, int x, int z, int r, int size) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nx < size && nz >= 0 && nz < size && inside[nx][nz])
                    return true;
            }
        return false;
    }

    /**
     * The two tracks through a piece. Straights run at 6 and 9; a bend pairs the line farther from the
     * turn with the line farther from the entry (outer with outer) so the two curves never cross — vanilla
     * has no crossing rail. Powered every eighth block over a redstone block, so a cart keeps going; a
     * ruin has plain rails with gaps.
     */
    static void rails(RealBlocks chunk, Odds odds, int floorY, int mask, boolean ruined) {
        rails(chunk, odds, floorY, mask, ruined, ruined);
    }

    /** As above; {@code worn}: a ruin's track ({@link Railway#track}), whether or not this piece has gaps. */
    static void rails(RealBlocks chunk, Odds odds, int floorY, int mask, boolean ruined, boolean worn) {
        int railY = floorY + 1;
        if (mask == (W | E) || mask == (N | S)) {
            boolean ew = mask == (W | E);
            for (int line : new int[] { 6, 9 })
                for (int i = 0; i < 16; i++)
                    rail(chunk, odds, ew ? i : line, floorY, ew ? line : i, ew ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH,
                            !ruined && i % 8 == 4, ruined, worn);
            return;
        }
        if (!isBend(mask))
            return; // a dead end has no track to lay
        // a bend: each track a quarter circle laid as a staircase (see arc)
        for (int line : new int[] { 6, 9 })
            for (int[] c : arc(mask, line))
                rail(chunk, odds, c[0], floorY, c[1], RailShape.values()[c[2]], false, ruined, worn);
    }

    /** Exactly one east-west side and one north-south side open: a bend. */
    public static boolean isBend(int mask) {
        return Integer.bitCount(mask) == 2 && (mask & (W | E)) != 0 && (mask & (N | S)) != 0;
    }

    /*
     * Bends (issue #7, 2026-11-14). A bend used to run each track straight to a single corner rail: a hard
     * 90-degree turn, which a cart snaps through and SlashRails (which turns a rail staircase into a real
     * curve) can only round a little. Now each track is a quarter circle about the chunk corner between the
     * two open sides, laid as a staircase of rails, and the tunnel follows it as an arched annulus. Worked in a
     * canonical frame (open west and south, the corner at the south-west edge point (0, 16)) and mirrored.
     * The radii are where the straights' tracks already run: the track at z 6 on the west edge is 9.5 from
     * the corner and comes out at x 9 on the south edge, the one at z 9 is 6.5 out and comes out at x 6, so
     * the two never cross and meet the straights either side unchanged.
     */

    /**
     * One track round a bend, in order from the east-west side to the north-south side: {@code {x, z,
     * shape ordinal}} per rail. {@code line} is where it crosses the east-west edge in the canonical frame (6
     * the outer track, 9 the inner). Each step goes to whichever of the two forward cells keeps closer to the
     * circle, so the rails make a staircase every cell of which connects to the next: what vanilla carts
     * already ride, and what SlashRails smooths into one curve.
     */
    public static java.util.List<int[]> arc(int mask, int line) {
        double r = 15.5 - line;
        int endX = 15 - line;
        java.util.List<int[]> cells = new java.util.ArrayList<>();
        int x = 0, z = line;
        cells.add(new int[] { x, z });
        while (x != endX || z != 15) {
            if (x == endX)
                z++;
            else if (z == 15)
                x++;
            else if (Math.abs(Math.hypot(x + 1.5, 15.5 - z) - r) <= Math.abs(Math.hypot(x + 0.5, 14.5 - z) - r))
                x++;
            else
                z++;
            cells.add(new int[] { x, z });
        }
        boolean flipX = (mask & E) != 0, flipZ = (mask & N) != 0;
        java.util.List<int[]> out = new java.util.ArrayList<>(cells.size());
        for (int i = 0; i < cells.size(); i++) {
            int[] c = cells.get(i);
            int from = i == 0 ? W : cells.get(i - 1)[0] < c[0] ? W : N; // where the track comes in
            int to = i == cells.size() - 1 ? S : cells.get(i + 1)[0] > c[0] ? E : S; // where it goes on
            if (flipX) {
                from = mirrorX(from);
                to = mirrorX(to);
            }
            if (flipZ) {
                from = mirrorZ(from);
                to = mirrorZ(to);
            }
            out.add(new int[] { flipX ? 15 - c[0] : c[0], flipZ ? 15 - c[1] : c[1], shapeOf(from | to).ordinal() });
        }
        return out;
    }

    private static int mirrorX(int side) {
        return side == W ? E : side == E ? W : side;
    }

    private static int mirrorZ(int side) {
        return side == N ? S : side == S ? N : side;
    }

    /** The flat rail joining two sides. */
    static RailShape shapeOf(int sides) {
        return switch (sides) {
        case W | E -> RailShape.EAST_WEST;
        case N | S -> RailShape.NORTH_SOUTH;
        case S | E -> RailShape.SOUTH_EAST;
        case S | W -> RailShape.SOUTH_WEST;
        case N | W -> RailShape.NORTH_WEST;
        default -> RailShape.NORTH_EAST;
        };
    }

    /**
     * A bend's interior at each height: the straights' arched profile swept round the corner (an annulus
     * whose radii at each height are the straight's across-extent there, so both edges match the straights
     * cell for cell), widened at cart height to clear every cell beside a rail. SlashRails only lets a cart
     * leave the vanilla line where nothing solid stands next to the track at rail or cart height, so a
     * curve with tile beside it would stay a staircase.
     */
    static boolean[][][] bendProfile(int mask) {
        boolean[][][] canon = new boolean[HEIGHT + 2][16][16];
        java.util.List<int[]> rails = new java.util.ArrayList<>(arc(W | S, tracks()[0]));
        rails.addAll(arc(W | S, tracks()[1]));
        for (int dy = 1; dy <= HEIGHT; dy++) {
            int l = lo(dy);
            double rIn = l + 0.2, rOut = 15.8 - l;
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    double d = Math.hypot(x + 0.5, 15.5 - z);
                    canon[dy][x][z] = d >= rIn && d <= rOut;
                }
            if (dy <= (KIT.get() ? KIT_TOP : 3))
                for (int[] c : rails)
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = c[0] + dx, nz = c[1] + dz;
                            if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16)
                                canon[dy][nx][nz] = true;
                        }
        }
        boolean flipX = (mask & E) != 0, flipZ = (mask & N) != 0;
        boolean[][][] inside = new boolean[HEIGHT + 2][16][16];
        for (int dy = 0; dy < HEIGHT + 2; dy++)
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    inside[dy][flipX ? 15 - x : x][flipZ ? 15 - z : z] = canon[dy][x][z];
        return inside;
    }

    /** Three crown cells round a bend, on the arc of the crown's middle (eight from the corner). */
    static int[][] bendLamps(int mask) {
        boolean flipX = (mask & E) != 0, flipZ = (mask & N) != 0;
        int[][] out = new int[3][];
        double[] angles = { Math.toRadians(20), Math.toRadians(45), Math.toRadians(70) };
        for (int i = 0; i < 3; i++) {
            int x = (int) Math.floor(8 * Math.sin(angles[i])), z = (int) Math.floor(16 - 8 * Math.cos(angles[i]));
            out[i] = new int[] { flipX ? 15 - x : x, flipZ ? 15 - z : z };
        }
        return out;
    }

    private static void rail(RealBlocks chunk, Odds odds, int x, int floorY, int z, RailShape shape, boolean powered,
            boolean ruined, boolean worn) {
        if (ruined && odds.playOdds(0.12))
            return; // a missing length of track
        if (powered) {
            chunk.setBlock(x, floorY, z, Material.REDSTONE_BLOCK);
            chunk.setBlock(x, floorY + 1, z, Railway.booster(), shape, true);
        } else
            chunk.setBlock(x, floorY + 1, z, Railway.track(worn), shape, false);
    }

    /** The ruin: puddles in the bed, rubble, and a sewer-bag spawner in a niche cut into one wall. */
    private static void ruin(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floorY, int mask,
            boolean[][] inside) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                if (inside[x][z] && chunk.isEmpty(x, floorY + 1, z)) {
                    if (odds.playOdds(0.05))
                        chunk.setBlock(x, floorY, z, Material.WATER);
                    else if (odds.playOdds(0.03) && !KIT.get()) // (never in a train mod's train's way)
                        chunk.setBlock(x, floorY + 1, z, Material.COBBLESTONE);
                    else if (odds.playOdds(0.02))
                        chunk.setBlock(x, floorY + HEIGHT, z, Material.COBWEB);
                }
        if (!generator.getSettings().spawnersInSubways || !odds.playOdds(Odds.oddsSomewhatUnlikely))
            return;
        // a niche in the wall beside the bed, on a straight only: two deep, the spawner at the back
        if (mask == (W | E)) {
            int z = odds.flipCoin() ? 3 : 12, x = 6 + odds.getRandomInt(4);
            chunk.setBlocks(x, x + 2, floorY + 1, floorY + 4, Math.min(z, 4), Math.max(z, 11) + 1, Material.AIR);
            generator.spawnProvider.setSpawnOrSpawner(generator, chunk, odds, x, floorY + 1, z, true,
                    generator.spawnProvider.itemsEntities_Sewers);
        } else if (mask == (N | S)) {
            int x = odds.flipCoin() ? 3 : 12, z = 6 + odds.getRandomInt(4);
            chunk.setBlocks(Math.min(x, 4), Math.max(x, 11) + 1, floorY + 1, floorY + 4, z, z + 2, Material.AIR);
            generator.spawnProvider.setSpawnOrSpawner(generator, chunk, odds, x, floorY + 1, z, true,
                    generator.spawnProvider.itemsEntities_Sewers);
        }
    }

    /** A column block joined to its neighbour on one side, where it is the kind that joins (a wall, a pane, a fence). */
    private static net.minecraft.world.level.block.state.BlockState joined(net.minecraft.world.level.block.state.BlockState column, net.minecraft.core.Direction side) {
        String name = side.getSerializedName();
        for (net.minecraft.world.level.block.state.properties.Property<?> p : column.getProperties()) {
            if (!p.getName().equals(name))
                continue;
            if (p instanceof net.minecraft.world.level.block.state.properties.BooleanProperty b)
                return column.setValue(b, true);
            if (p instanceof net.minecraft.world.level.block.state.properties.EnumProperty<?> e)
                return joinedTall(column, e);
        }
        return column;
    }

    private static <T extends Enum<T> & net.minecraft.util.StringRepresentable> net.minecraft.world.level.block.state.BlockState joinedTall(net.minecraft.world.level.block.state.BlockState column,
            net.minecraft.world.level.block.state.properties.EnumProperty<T> side) {
        for (T value : side.getPossibleValues())
            if (value.getSerializedName().equals("tall"))
                return column.setValue(side, value);
        return column;
    }

    /**
     * A station hall, or the widened platform chunk beside one: the bed with its two tracks down the
     * middle, a platform either side a block above it with a yellow edge, tiled walls with the line's
     * colour stripe, pillars between the tracks, lit. {@code alongX} is the line's axis; {@code mask}
     * says which ends are open (a closed end gets a wall and buffer stops), {@code wide} which open
     * ends continue into platform (no end wall at all) rather than narrowing to the tunnel.
     */
    static void hall(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floorY, boolean alongX, int mask,
            int wide, Material stripe, boolean ruined) {
        hall(generator, chunk, odds, floorY, alongX, mask, wide, stripe, ruined, null);
    }

    /** As above; {@code stationName} is set for a station's own hall (its stops and its parked train), null beside one. */
    static void hall(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floorY, boolean alongX, int mask,
            int wide, Material stripe, boolean ruined, String stationName) {
        int ceilY = floorY + HEIGHT + 1;
        int negSide = alongX ? W : N, posSide = alongX ? E : S;
        // the box: floor, ceiling, and the two long walls
        for (int along = 0; along < 16; along++)
            for (int across = 0; across < 16; across++) {
                int x = alongX ? along : across, z = alongX ? across : along;
                if (across == 0 || across == 15) {
                    chunk.setBlocks(x, floorY, ceilY + 1, z, along % 4 == 0 ? RING : HALL_WALL);
                    chunk.setBlock(x, floorY + 3, z, stripe);
                    continue;
                }
                boolean kit = KIT.get();
                boolean bed = kit ? across >= 4 && across <= 11 : across >= 6 && across <= 9;
                chunk.setBlock(x, floorY, z, bed ? Railway.bed() : PLATFORM);
                chunk.setBlocks(x, floorY + 1, ceilY, z, Material.AIR);
                if (!bed)
                    chunk.setBlock(x, floorY + 1, z, (kit ? across == 3 || across == 12 : across == 5 || across == 10) ? EDGE : PLATFORM);
                chunk.setBlock(x, ceilY, z, along % 4 == 0 ? RING : SHELL);
            }
        // the ends
        for (int end = 0; end < 2; end++) {
            int side = end == 0 ? negSide : posSide;
            int along = end == 0 ? 0 : 15;
            boolean open = (mask & side) != 0, continues = (wide & side) != 0;
            for (int across = 1; across <= 14; across++) {
                int x = alongX ? along : across, z = alongX ? across : along;
                if (KIT.get()) { // (the opening the kit tunnel's own profile: lo/hi at each height)
                    for (int dy = 1; dy <= HEIGHT; dy++)
                        if (!open || !continues && (across < lo(dy) || across > hi(dy)))
                            chunk.setBlock(x, floorY + dy, z, HALL_WALL);
                    continue;
                }
                boolean bed = across >= 5 && across <= 10;
                if (!open || (!bed && !continues))
                    chunk.setBlocks(x, floorY + 1, ceilY, z, HALL_WALL);
            }
        }
        // pillars between the tracks, and lights over the bed and both platforms. From 8.2 a pillar is a plinth the
        // height of the platform and a thin column above it (#cityworld:fittings/subway_pillar: a wall block as
        // shipped): a full block there stands 8 px from each track's middle, and a pack's train that is wider
        // than its rail above the platform passed through it. An empty pool is the full pillar, as before.
        java.util.List<Material> thinPool = generator.flatWalls ? MaterialTags.resolve(MaterialTags.FITTINGS_SUBWAY_PILLAR) : java.util.List.of();
        Material thin = thinPool.isEmpty() ? null : thinPool.get(0);
        for (int along = 2; along < 16 && !KIT.get(); along += 5)
            for (int across = 7; across <= 8; across++) {
                int x = alongX ? along : across, z = alongX ? across : along;
                if (thin == null) {
                    chunk.setBlocks(x, floorY + 1, ceilY, z, RING);
                    continue;
                }
                chunk.setBlock(x, floorY + 1, z, RING);
                // the pair's two columns joined to each other, across the hall and never toward a track
                net.minecraft.world.level.block.state.BlockState column = thin.getBlockState();
                net.minecraft.core.Direction mate = alongX ? (across == 7 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH)
                        : (across == 7 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST);
                column = joined(column, mate);
                for (int y = floorY + 2; y < ceilY; y++)
                    chunk.setBlockState(x, y, z, column);
            }
        Material battery = stationName != null && !KIT.get() ? Railway.battery() : null;
        if (battery != null) // the substation: a battery at the foot of the middle pillars, one against each track
            for (int across = 7; across <= 8; across++)
                chunk.setBlock(alongX ? 7 : across, floorY + 1, alongX ? across : 7, battery);
        for (int along = 1; along < 16; along += 4)
            for (int across : new int[] { 3, 7, 12 }) {
                boolean dead = ruined && Math.floorMod(chunk.sectionX * 7 + chunk.sectionZ * 13 + along * 3 + across, 5) < 2;
                chunk.setBlock(alongX ? along : across, ceilY, alongX ? across : along, dead ? DEAD_LIGHT : LIGHT);
            }
        // benches against the walls, and the conduit rods above them
        for (int along : new int[] { 5, 6, 9, 10 })
            for (int across : new int[] { 1, 14 })
                chunk.setBlock(alongX ? along : across, floorY + 2, alongX ? across : along, Material.SMOOTH_STONE_SLAB);
        rods(generator, chunk, floorY + 5, alongX, ruined, 1, 14);
        if (!KIT.get())
            rails(chunk, odds, floorY, negSide | posSide, ruined && odds.playOdds(0.5), ruined);
        Material buffer = KIT.get() ? null : Railway.bufferStop();
        for (int end = 0; end < 2; end++) { // no line that way: the track stops short at a pair of buffers
            if ((mask & (end == 0 ? negSide : posSide)) != 0)
                continue;
            for (int line : tracks()) {
                int wall = end == 0 ? 0 : 15, stop = end == 0 ? 1 : 14;
                chunk.setBlock(alongX ? wall : line, floorY + 1, alongX ? line : wall, HALL_WALL); // the rail took the wall cell
                if (buffer == null)
                    chunk.setBlock(alongX ? stop : line, floorY + 1, alongX ? line : stop, Material.IRON_BLOCK);
                else
                    bufferStop(chunk, buffer, alongX ? stop : line, floorY + 1, alongX ? line : stop, alongX, end == 1);
            }
        }
        if (stationName != null && !KIT.get())
            stops(generator, chunk, floorY, alongX, mask, negSide, posSide, stationName);
        // lost property: the odd chest at a platform's end
        if (odds.playOdds(Odds.oddsSomewhatLikely)) {
            int along = odds.flipCoin() ? 1 : 14, across = odds.flipCoin() ? 1 : 14;
            chunk.setChest(generator, alongX ? along : across, floorY + 2, alongX ? across : along, odds,
                    generator.lootProvider, LootLocation.BUILDING);
        }
        if (ruined) {
            for (int i = 0; i < 6; i++) {
                int along = odds.getRandomInt(16), across = odds.getRandomInt(16);
                int x = alongX ? along : across, z = alongX ? across : along;
                if (chunk.isEmpty(x, floorY + 2, z) && !chunk.isEmpty(x, floorY + 1, z))
                    chunk.setBlock(x, floorY + 2, z, odds.flipCoin() ? Material.MOSS_CARPET : Material.COBWEB);
            }
        }
        // a train waiting at the platform: rolled last, and only while a mod supplies one, so a world
        // without one draws exactly what it drew before
        if (stationName != null && !KIT.get() && (mask & (negSide | posSide)) != 0 && Railway.anyTrain()
                && odds.playOdds(generator.getSettings().oddsOfParkedTrain)) {
            boolean towardPos = (mask & posSide) != 0; // face an open end, out of the station
            int line = odds.flipCoin() ? 6 : 9;
            int head = towardPos ? 12 : 3, step = towardPos ? 1 : -1;
            int room = towardPos ? head - 1 : 14 - head; // track behind the locomotive, inside this hall
            int x = chunk.getBlockX(alongX ? head : line), z = chunk.getBlockZ(alongX ? line : head);
            Railway.parkTrain(chunk.getWorld(), x, floorY + 1, z, alongX ? step : 0, alongX ? 0 : step,
                    generator.getSettings().trainCarriages, room, odds,
                    me.daddychurchill.CityWorld.worldgen.RailRuin.stands(generator, x >> 4, z >> 4));
        }
    }

    /** A buffer-stop track (Railcraft's) at a dead end: its bumper on the wall side ({@code atPos}: the far end). */
    private static void bufferStop(RealBlocks chunk, Material buffer, int x, int y, int z, boolean alongX, boolean atPos) {
        chunk.setBlock(x, y, z, buffer, alongX ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH, false);
        // Railcraft's model: north-south unreversed has its bumper to the north, east-west unreversed to the east
        boolean reversed = alongX ? !atPos : atPos;
        chunk.setBlockProperty(x, y, z, "reversed", reversed);
    }

    /**
     * Each platform track's stop, for the train mods that stop at one. A through hall stops mid-platform; a
     * hall with one end closed is a terminus and stops near the buffers (a train waits there, then reverses
     * out). Improvement Minecarts (when installed): a lapis block under that rail (gold at a terminus), the
     * rail itself vanilla (the mod only follows vanilla rails), and a sign beside it between the tracks, on
     * the pillar, whose first line is the station's name: the mod announces it as the train pulls in.
     * Otherwise Railcraft's delayed locking track, if supplied, holds a cart there a while.
     */
    private static void stops(CityWorldGenerator generator, RealBlocks chunk, int floorY, boolean alongX, int mask,
            int negSide, int posSide, String stationName) {
        boolean negOpen = (mask & negSide) != 0, posOpen = (mask & posSide) != 0;
        if (!negOpen && !posOpen)
            return; // no line calls here
        boolean terminus = negOpen != posOpen;
        // beside a pillar (along 2, 7, 12), so the sign has a wall: mid-platform, or the end by the buffers
        int along = !terminus ? 8 : negOpen ? 13 : 3;
        int pillar = !terminus ? 7 : negOpen ? 12 : 2;
        boolean im = Railway.marksStops(generator);
        Material hold = im ? null : Railway.platformStop();
        if (!im && hold == null)
            return;
        for (int line : new int[] { 6, 9 }) {
            int x = alongX ? along : line, z = alongX ? line : along;
            RailShape shape = alongX ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
            if (im) {
                chunk.setBlock(x, floorY, z, terminus ? Railway.terminusBlock() : Railway.stopBlock());
                chunk.setBlock(x, floorY + 1, z, Railway.stopRail(), shape, false);
                int gap = line == 6 ? 7 : 8; // between the tracks, beside this one
                int sx = alongX ? along : gap, sz = alongX ? gap : along;
                BlockFace away = alongX ? (along > pillar ? BlockFace.EAST : BlockFace.WEST)
                        : (along > pillar ? BlockFace.SOUTH : BlockFace.NORTH);
                chunk.setWallSign(sx, floorY + 1, sz, away, stationName, terminus ? "terminus" : "", "", "");
            } else
                chunk.setBlock(x, floorY + 1, z, hold, shape, false);
        }
    }

    // ---- the stairs (used by the station lot) ----------------------------------------------------

    /** Where a switchback shaft opens: at the end of its flights, or through one of its long sides. */
    public enum Door {
        ALONG, ACROSS_LOW, ACROSS_HIGH
    }

    /**
     * A switchback stair in a 4x4 shaft whose corner is {@code (x0, z0)}: two 2-wide lanes side by side,
     * flights running along x ({@code alongX}) or z. Each pair of flights is a landing, two steps, a
     * landing, then the same back in the other lane — four of rise per pair, so the rise from
     * {@code standBottom} to {@code standTop} (the heights you stand at) must be a multiple of four; every
     * pair comes back to the entry end ({@code entryPositive}: the far end of the along axis).
     * {@code bottomDoor}/{@code topDoor} say which wall is opened there: the end wall, or a long side beside
     * the landing. An ACROSS door also picks which lane is the landing lane; the interchange's top is
     * railed afterwards by {@code SubwayStationLot.interchangeRails}, which closes that side and lets out
     * over the shaft's end onto the platform edge. Walls all round, from the floor below to the top.
     */
    public static void zigzag(RealBlocks chunk, int x0, int z0, boolean alongX, boolean entryPositive, int standBottom,
            int standTop, int wallsFrom, Door bottomDoor, Door topDoor) {
        zigzag(chunk, x0, z0, alongX, entryPositive, standBottom, standTop, wallsFrom, bottomDoor, topDoor, 2);
    }

    /**
     * As above with {@code flight} steps per run (the shaft is {@code flight + 2} long, a landing at each
     * end; the rise per pair is {@code 2 * flight}). The owner's "think escalators": the surface stairs
     * use four, the interchange keeps two.
     */
    public static void zigzag(RealBlocks chunk, int x0, int z0, boolean alongX, boolean entryPositive, int standBottom,
            int standTop, int wallsFrom, Door bottomDoor, Door topDoor, int flight) {
        zigzag(chunk, x0, z0, alongX, entryPositive, standBottom, standTop, wallsFrom, bottomDoor, topDoor, flight, -1);
    }

    /** As above, with the landing lane given ({@code laneA} 0 the low lane, 2 the high; -1: by the doors). */
    public static void zigzag(RealBlocks chunk, int x0, int z0, boolean alongX, boolean entryPositive, int standBottom,
            int standTop, int wallsFrom, Door bottomDoor, Door topDoor, int flight, int lane) {
        int len = flight + 2;
        // the lane beside the across-side door is lane A (the one the landings are in); else the low lane
        int laneA = lane >= 0 ? lane : topDoor == Door.ACROSS_HIGH || bottomDoor == Door.ACROSS_HIGH ? 2 : 0;
        int laneB = 2 - laneA;
        int aIn = entryPositive ? len - 1 : 0, aOut = len - 1 - aIn;
        int step = entryPositive ? -1 : 1;
        BlockFace away = alongX ? (entryPositive ? BlockFace.WEST : BlockFace.EAST)
                : (entryPositive ? BlockFace.NORTH : BlockFace.SOUTH);
        BlockFace back = away.getOppositeFace();

        // the shaft: air inside the 4x4 from the bottom stand (the floor there stays) to the top stand's
        // floor, walls one block outside it from wallsFrom up — the hall's ceiling, so the first flight
        // rises in the open off the platform and the shaft proper starts overhead
        for (int a = -1; a <= len; a++)
            for (int c = -1; c <= 4; c++) {
                int x = alongX ? x0 + a : x0 + c, z = alongX ? z0 + c : z0 + a;
                if (x < 0 || x > 15 || z < 0 || z > 15)
                    continue;
                boolean wall = a < 0 || a >= len || c < 0 || c > 3;
                if (wall)
                    chunk.setBlocks(x, wallsFrom, standTop, z, RING);
                else
                    chunk.setBlocks(x, standBottom, standTop, z, Material.AIR);
            }
        door(chunk, x0, z0, alongX, aIn, laneA, entryPositive, standBottom, bottomDoor, len);
        door(chunk, x0, z0, alongX, aIn, laneA, entryPositive, standTop, topDoor, len);

        for (int stand = standBottom; stand + 2 * flight <= standTop; stand += 2 * flight) {
            lane(chunk, x0, z0, alongX, aIn, laneA, stand - 1, PLATFORM, null); // landing
            for (int k = 1; k <= flight; k++)
                lane(chunk, x0, z0, alongX, aIn + k * step, laneA, stand + k - 1, Material.POLISHED_ANDESITE_STAIRS, away);
            lane(chunk, x0, z0, alongX, aOut, laneA, stand + flight - 1, PLATFORM, null); // turn
            lane(chunk, x0, z0, alongX, aOut, laneB, stand + flight - 1, PLATFORM, null);
            for (int k = 1; k <= flight; k++)
                lane(chunk, x0, z0, alongX, aOut - k * step, laneB, stand + flight - 1 + k, Material.POLISHED_ANDESITE_STAIRS, back);
            lane(chunk, x0, z0, alongX, aIn, laneB, stand + 2 * flight - 1, PLATFORM, null); // turn
            // a lamp in the end wall over each turn
            int lx = alongX ? x0 + (entryPositive ? len : -1) : x0 + 1, lz = alongX ? z0 + 1 : z0 + (entryPositive ? len : -1);
            if (lx >= 0 && lx <= 15 && lz >= 0 && lz <= 15 && stand + 2 >= wallsFrom)
                chunk.setBlock(lx, stand + 2, lz, LIGHT);
        }
        lane(chunk, x0, z0, alongX, aIn, laneA, standTop - 1, PLATFORM, null); // the exit landing, two cells
        // ...but not over a two-step flight: its second cell sits over the last pair's first step with only
        // two of air between, and a player walking DOWN hits his head on it (the owner's playtest, 2026-09-28)
        if (flight > 2)
            lane(chunk, x0, z0, alongX, aIn + step, laneA, standTop - 1, PLATFORM, null);
    }

    /** Open the wall beside the landing at {@code stand} on the {@code door} side, three high. */
    private static void door(RealBlocks chunk, int x0, int z0, boolean alongX, int aIn, int laneA, boolean entryPositive,
            int stand, Door door, int len) {
        for (int i = 0; i < 2; i++) {
            int a, c;
            switch (door) {
            case ALONG -> {
                a = entryPositive ? len : -1;
                c = laneA + i;
            }
            case ACROSS_LOW -> {
                a = aIn - i * (entryPositive ? 1 : -1);
                c = -1;
            }
            default -> {
                a = aIn - i * (entryPositive ? 1 : -1);
                c = 4;
            }
            }
            int x = alongX ? x0 + a : x0 + c, z = alongX ? z0 + c : z0 + a;
            if (x >= 0 && x <= 15 && z >= 0 && z <= 15)
                chunk.setBlocks(x, stand, stand + 3, z, Material.AIR);
        }
    }

    /** One 2-wide cell of a stair lane: a landing block, or a step facing {@code facing}. */
    private static void lane(RealBlocks chunk, int x0, int z0, boolean alongX, int a, int lane, int y, Material material,
            BlockFace facing) {
        for (int c = lane; c <= lane + 1; c++) {
            int x = alongX ? x0 + a : x0 + c, z = alongX ? z0 + c : z0 + a;
            if (facing == null)
                chunk.setBlock(x, y, z, material);
            else
                chunk.setStair(x, y, z, material, facing);
        }
    }
}
