package me.daddychurchill.CityWorld.worldgen;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * Where the cities are in a vanilla-terrain world ({@code "terrain": "vanilla"}): a few, far apart, each on its own
 * patch of levelled ground, with vanilla's world everywhere else.
 *
 * <p><b>The idea.</b> The world is cut into square cells ({@code cities.spacing} blocks across) and each cell may hold one
 * city, the way a structure set's spread placement gives each cell one village. A city is a rough disc two to four
 * districts (platmaps, 160 blocks) across, standing on ONE level: the median of vanilla's ground under it, kept
 * within {@code cities.levelRange} of CityWorld's own street level. Ground inside the disc is brought to that level, and a
 * ring around it eases back into vanilla's terrain with the structure pad's taper arithmetic run the other way
 * (the land bends to the city, where the pad bends the plan to a structure).
 *
 * <p><b>Everything here is a pure function of the seed and vanilla's terrain.</b> A site is decided from vanilla's
 * own base heights (which the city never changes: {@code getBaseHeight} keeps answering raw terrain), so any thread
 * may ask about any column at any time and get the same answer; the memo below only saves the work.
 *
 * <p><b>The planner never sees a height here.</b> It is told "street level" for every chunk of the disc and "not
 * street level" for everything else ({@code ShapeProvider_Vanilla}); the real blocks are moved by the chunk
 * generator from the chunk vanilla filled. The city is planned and drawn at CityWorld's usual street level and
 * lifted to the site's own level at the block seam ({@code InitialBlocks.yShift}, {@code ShiftedRegion}).
 */
public final class CitySites {

    /** A platmap, in blocks: the unit a city's size is counted in. */
    private static final int DISTRICT = 160;
    /** Flat ground kept at city level beyond the disc's edge before the taper begins. */
    private static final int APRON = 6;
    /** Blocks of run per block of climb, the pad's own figure; and the taper's floor and cap. */
    private static final double SLOPE = 2.5;
    private static final int TAPER_MIN = 16, TAPER_MAX = 120;
    /** How far the disc's edge wanders in and out, as a share of its radius, and over what distance. */
    private static final double WOBBLE = 0.12;
    private static final double WOBBLE_SCALE = 1.0 / 72.0;
    /** Candidate positions tried per cell before the cell goes without a city. */
    private static final int TRIES = 3;
    /** A column counts as "near" the level when its ground is within this many blocks of it. */
    private static final int NEAR = 16;

    /** Vanilla's ground at a column: the y of the top solid block, water not counted. */
    public interface Heights {
        int top(int blockX, int blockZ);
    }

    /** Whether vanilla's biome at a column is a river (the biome, which is cheap, not the water, which is not). */
    public interface Rivers {
        boolean river(int blockX, int blockZ);
    }

    /**
     * Water a terrain mod keeps above the sea (Terrarium's lakes and rivers in the hills): at a column, the first y
     * above its surface, or {@link Integer#MIN_VALUE} where there is none. Read on the planning threads.
     */
    public interface Water {
        int surface(int blockX, int blockZ);
    }

    /**
     * One city: the centre and radius of its disc, and the y of its ground's top block.
     *
     * @param districts how many platmaps across it was rolled to be
     * @param water     share of sampled columns under the sea, for the survey
     * @param near      share of sampled columns within {@link #NEAR} of the level
     */
    public record Site(int centreX, int centreZ, int radius, int level, int districts, double water, double near) {

        /** Blocks from the centre past which this city changes nothing at all. */
        public int reach() {
            return (int) Math.ceil(radius * (1.0 + WOBBLE)) + APRON + TAPER_MAX;
        }
    }

    /** What a cell's candidates came to, kept for the survey: the site, or why each try was refused. */
    public record Verdict(Site site, String refusals) {
    }

    private final long seed;
    private final int streetLevel, seaLevel;
    private final Heights heights;
    private final Rivers rivers;
    /**
     * The world's dials (settings "cities"): one city per {@code spacing}-block cell; {@code districts} give or
     * take {@code districtsVariance} platmaps across; streets up to {@code levelRange} above street level; a
     * candidate refused for water over {@code maxWater} of its columns (a coastal city fills its shore in, as
     * CityWorld always has; seed 8675309 near the origin: 11 of 49 cells at 15%, 20 at 35%) or under
     * {@code minNear} of them within {@link #NEAR} of its level. Baked into the world: a change moves every city.
     */
    private final CityWorldSettingsData.Cities config;
    private final boolean fitToCell;
    /**
     * Whether a settlement map's towns are sized by the map alone and not by the cell they are centred in (a world
     * made with 7.7 or later): a city too big for its cell reaches into the cells beside it, and a town in its way
     * is built smaller or not at all. False keeps 7.5's rule, the biggest that fits the cell, so an older world's
     * cities stay as they are.
     */
    private final boolean spill;
    /**
     * Rivers a terrain mod pours itself, apart from vanilla's river biome (Terrarium's Earth: its rivers run through
     * any biome, at their own height), or null. A column on one is river and under water. Set once, before the
     * planner is handed out ({@link #withInlandRivers}).
     */
    private Rivers inland;
    private final SimplexNoiseGenerator wobble;
    private final ConcurrentHashMap<Long, Verdict> cells = new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong exactCalls = new java.util.concurrent.atomic.AtomicLong(),
            exactNanos = new java.util.concurrent.atomic.AtomicLong(), judgeNanos = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicInteger judged = new java.util.concurrent.atomic.AtomicInteger();

    /** What the sites have cost this world so far: cells judged, exact vanilla columns read, and their time. */
    public String costs() {
        long calls = exactCalls.get(), nanos = exactNanos.get();
        return judged.get() + " cells judged in " + judgeNanos.get() / 1_000_000 + " ms; " + calls + " exact columns in "
                + nanos / 1_000_000 + " ms (" + (calls == 0 ? 0 : nanos / calls / 1000) + " us each)";
    }

    /**
     * @param streetLevel CityWorld's own street level (the top block of buildable ground), the lowest a city stands
     * @param seaLevel    vanilla's sea level (the first y that is not water)
     */
    public CitySites(long seed, int streetLevel, int seaLevel, Heights heights, Rivers rivers,
            CityWorldSettingsData.Cities config) {
        this(seed, streetLevel, seaLevel, heights, rivers, config, true);
    }

    /**
     * @param fitToCell a size rolled too big for the cell is cut to the biggest that fits (a 7.0 world); false keeps
     *                  the older rule, which refused the try — so a world made before 7.0 places the same cities
     */
    public CitySites(long seed, int streetLevel, int seaLevel, Heights heights, Rivers rivers,
            CityWorldSettingsData.Cities config, boolean fitToCell) {
        this(seed, streetLevel, seaLevel, heights, rivers, config, fitToCell, null);
    }

    /**
     * @param settlements where the towns are (api.CitySettlements, 7.5), or null: each cell then takes its biggest
     *                    settlement for its city rather than rolling a spot
     */
    public CitySites(long seed, int streetLevel, int seaLevel, Heights heights, Rivers rivers,
            CityWorldSettingsData.Cities config, boolean fitToCell,
            me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap settlements) {
        this(seed, streetLevel, seaLevel, heights, rivers, config, fitToCell, settlements, false);
    }

    /**
     * @param spill a settlement map's towns are not cut to their cell (7.7): see {@link #spill}. Nothing to a world
     *              without a settlement map, whose cities are rolled to fit
     */
    public CitySites(long seed, int streetLevel, int seaLevel, Heights heights, Rivers rivers,
            CityWorldSettingsData.Cities config, boolean fitToCell,
            me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap settlements, boolean spill) {
        this(seed, streetLevel, seaLevel, heights, rivers, config, fitToCell, settlements, spill, false);
    }

    /**
     * @param closeNotches a city's ground has no notch one or two chunks wide (7.8): see {@link #isCityChunk}
     */
    public CitySites(long seed, int streetLevel, int seaLevel, Heights heights, Rivers rivers,
            CityWorldSettingsData.Cities config, boolean fitToCell,
            me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap settlements, boolean spill,
            boolean closeNotches) {
        this.closeNotches = closeNotches;
        this.settlements = settlements;
        this.spill = spill && settlements != null;
        this.fitToCell = fitToCell;
        this.seed = seed;
        this.config = config;
        this.rivers = rivers;
        this.streetLevel = streetLevel;
        this.seaLevel = seaLevel;
        // counted: how many exact columns the sites and highways cost a world is the figure that decides how they are
        // planned (the surveys print costs())
        this.heights = (x, z) -> {
            long t = System.nanoTime();
            int top = heights.top(x, z);
            exactNanos.addAndGet(System.nanoTime() - t);
            exactCalls.incrementAndGet();
            return top;
        };
        this.wobble = new SimplexNoiseGenerator(seed + 7411);
    }

    /**
     * Keeps a terrain mod's own rivers open through its cities, as vanilla's are (7.7): see {@link #inland}. Call it
     * before the planner is used; answers itself.
     */
    public CitySites withInlandRivers(Rivers rivers) {
        this.inland = rivers;
        return this;
    }

    /** On one of a terrain mod's own rivers ({@link #inland}). */
    private boolean inlandRiver(int blockX, int blockZ) {
        return inland != null && inland.river(blockX, blockZ);
    }

    /** Vanilla's raw ground, as the sites are judged by it (slow: about a millisecond a column). */
    public Heights heights() {
        return heights;
    }

    /** The seed the sites were picked from. */
    public long seed() {
        return seed;
    }

    /** Vanilla's sea level: the first y that is not water. */
    public int seaLevel() {
        return seaLevel;
    }

    /** Whether vanilla's biome at a column is a river. */
    public boolean isRiverColumn(int blockX, int blockZ) {
        return rivers.river(blockX, blockZ) || inlandRiver(blockX, blockZ);
    }

    /**
     * A chunk the river runs through: one of its sixteen biome cells (4x4 columns each) is river and under water at
     * its centre — or is river and borders a cell of the next chunk that is. Nothing is built on it but a bridge, so
     * the river runs through the city as vanilla made it, banks and all.
     *
     * <p>Two failures shaped it (owner, 2026-10-04). By river biome under most of five columns, a river crossing a
     * chunk's corner was filled in there, and two filled corners closed it off ("both diagonals are filled so you
     * can't get through"). By river biome anywhere, the city lost half its ground to dry banks the biome climbs. Wet
     * cells, and the cells beside a wet cell across a chunk edge, keep every chunk the water passes through.
     * Memoised: the planner asks per column, and a wet test is a vanilla height query.
     */
    public boolean isRiverChunk(int chunkX, int chunkZ) {
        if (isWetChunk(chunkX, chunkZ))
            return true;
        // A river passing diagonally between two dry chunks would be cut at the shared corner (water cannot pass a
        // corner point; owner, 2026-10-04: "one place where there's no way through"). For each 2x2 block this chunk
        // is in: wet on one diagonal and dry on the other, the dry chunk on the block's top row is kept for the river.
        for (int ox = -1; ox <= 0; ox++)
            for (int oz = -1; oz <= 0; oz++) {
                int x0 = chunkX + ox, z0 = chunkZ + oz;
                boolean a = isWetChunk(x0, z0), b = isWetChunk(x0 + 1, z0), c = isWetChunk(x0, z0 + 1),
                        d = isWetChunk(x0 + 1, z0 + 1);
                if (a && d && !b && !c && chunkX == x0 + 1 && chunkZ == z0)
                    return true; // the main diagonal: keep the top-right chunk
                if (b && c && !a && !d && chunkX == x0 && chunkZ == z0)
                    return true; // the other diagonal: keep the top-left chunk
            }
        return false;
    }

    /** The river's own chunks, before the corner rule of {@link #isRiverChunk}. */
    private boolean isWetChunk(int chunkX, int chunkZ) {
        long key = ((long) Math.floorDiv(chunkX, 10) << 32) ^ (Math.floorDiv(chunkZ, 10) & 0xffffffffL);
        int index = Math.floorMod(chunkX, 10) * 10 + Math.floorMod(chunkZ, 10);
        byte[] block = riverChunks.get(key);
        if (block != null && block[index] != 0)
            return block[index] == 2;
        boolean river = false;
        int x0 = chunkX * 16 + 2, z0 = chunkZ * 16 + 2;
        for (int i = 0; i < 4 && !river; i++)
            for (int j = 0; j < 4 && !river; j++) {
                int x = x0 + i * 4, z = z0 + j * 4;
                if (inlandRiver(x, z)) {
                    river = true;
                    break;
                }
                if (!rivers.river(x, z))
                    continue;
                if (wet(x, z)) {
                    river = true;
                    break;
                }
                // a border cell: the river may arrive from the next chunk through it
                for (int di = -1; di <= 1 && !river; di++)
                    for (int dj = -1; dj <= 1 && !river; dj++) {
                        int ni = i + di, nj = j + dj;
                        if (ni >= 0 && ni < 4 && nj >= 0 && nj < 4)
                            continue; // inside this chunk: judged on its own
                        int nx = x0 + ni * 4, nz = z0 + nj * 4;
                        river = rivers.river(nx, nz) && wet(nx, nz);
                    }
            }
        // a byte per chunk in a 10x10 block, never cleared: the clear() at 200,000 entries made every thread
        // rebuild at once, and the rebuild could land on the server thread (the ZARP audit, 2026-11-02)
        if (block == null) {
            byte[] fresh = new byte[100];
            block = riverChunks.putIfAbsent(key, fresh);
            if (block == null)
                block = fresh;
        }
        block[index] = (byte) (river ? 2 : 1);
        return river;
    }

    /** Under the river's water: vanilla's ground below its surface. */
    private boolean wet(int blockX, int blockZ) {
        return inlandRiver(blockX, blockZ) || heights.top(blockX, blockZ) < seaLevel - 1;
    }

    /**
     * Whether the river's water itself reaches this chunk's edge on {@code side} (0 north, 1 south, 2 west, 3 east):
     * along at least half of the edge, water within four blocks into the next chunk. A chunk of river biome can be
     * dry bank for two chunks before the water (owner, 2026-10-07: quays and their berths "2 chunks away from water").
     */
    public boolean waterAtEdge(int chunkX, int chunkZ, int side) {
        int reached = 0;
        for (int u = 1; u < 16; u += 2) {
            for (int d = 1; d <= 4; d++) {
                int x = chunkX * 16 + (side == 2 ? -d : side == 3 ? 15 + d : u);
                int z = chunkZ * 16 + (side == 0 ? -d : side == 1 ? 15 + d : u);
                if (wet(x, z)) {
                    reached++;
                    break;
                }
            }
        }
        return reached >= 4;
    }

    /** How much of a chunk is river: biome cells of sixteen, for picking which way a quay faces. */
    public int riverCells(int chunkX, int chunkZ) {
        int count = 0, x0 = chunkX * 16, z0 = chunkZ * 16;
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++)
                if (rivers.river(x0 + i * 5, z0 + j * 5) || inlandRiver(x0 + i * 5, z0 + j * 5))
                    count++;
        return count;
    }

    private final ConcurrentHashMap<Long, byte[]> riverChunks = new ConcurrentHashMap<>();

    /** A river chunk inside the city itself: the planner lets nothing but a bridge stand on it. */
    public boolean isChannelChunk(int chunkX, int chunkZ) {
        return isCityChunk(chunkX, chunkZ) && isRiverChunk(chunkX, chunkZ);
    }

    /** Blocks between one city's cell and the next ({@code cities.spacing}). */
    public int cell() {
        return config.spacing();
    }

    /** How far a site's streets stand above the level the city is planned and drawn at. */
    public int shift(Site site) {
        return site.level() - streetLevel;
    }

    /** A cell being judged right now, so two threads never judge the same one and anyone may wait for it. */
    private final ConcurrentHashMap<Long, Claim> pending = new ConcurrentHashMap<>();

    /**
     * A cell queued for judging, or being judged: its verdict to come, and whether a thread has started on it. Only a
     * started cell is ever waited for. One still in {@link me.daddychurchill.CityWorld.Support.Planners#BURST}'s queue
     * is judged by whoever needs it first — the queued task then finds it started and does nothing. Waiting for a
     * queued one starved the pool: a settlement map's cell asks its neighbours first ({@link #clash}), and with every
     * burst thread waiting on a neighbour still queued behind it, nothing ran again (the owner's zoom-12 Earth at
     * spacing 1024 hung at "Loading terrain", 2026-12-09: 20 burst threads in clash, 24 chunk workers behind them).
     * A started cell waits only on cells before it ({@link #before}), so a chain of waits always ends at a running one.
     */
    private static final class Claim {
        final java.util.concurrent.CompletableFuture<Verdict> verdict = new java.util.concurrent.CompletableFuture<>();
        private final java.util.concurrent.atomic.AtomicBoolean started = new java.util.concurrent.atomic.AtomicBoolean();

        /** Takes the judging of this cell on; false when another thread has. */
        boolean start() {
            return started.compareAndSet(false, true);
        }
    }

    private static long cellKey(int cellX, int cellZ) {
        return ((long) cellX << 32) ^ (cellZ & 0xffffffffL);
    }

    /**
     * Judge every cell of these squares of cells ({@code {cellX0, cellZ0, cellX1, cellZ1}} each, inclusive) not judged
     * yet, side by side on {@link me.daddychurchill.CityWorld.Support.Planners#BURST}, and wait for them. A highway asks
     * the cells for several cells around (its {@code reach}); each costs about half a second of exact vanilla heights,
     * and judged one after another on the thread that first asked they held a world's spawn area for 90 s (201 cells
     * at default settings) while 21 cores idled. A cell another thread is already judging is waited for, not judged
     * again.
     */
    public void judgeAll(List<int[]> squares) {
        List<long[]> waiting = new java.util.ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int[] sq : squares)
            for (int cx = sq[0]; cx <= sq[2]; cx++)
                for (int cz = sq[1]; cz <= sq[3]; cz++) {
                    long key = cellKey(cx, cz);
                    if (!seen.add(key) || cells.containsKey(key))
                        continue;
                    var known = pending.get(key);
                    if (known != null) {
                        waiting.add(new long[] { key, cx, cz });
                        continue;
                    }
                    var mine = new Claim();
                    var raced = pending.putIfAbsent(key, mine);
                    if (raced == null) {
                        int x = cx, z = cz;
                        me.daddychurchill.CityWorld.Support.Planners.BURST.execute(() -> {
                            if (mine.start())
                                judgeInto(key, x, z, mine);
                        });
                    }
                    waiting.add(new long[] { key, cx, cz });
                }
        // wait for each, judging here any the pool has not started yet
        for (long[] w : waiting)
            verdictOf(w[0], (int) w[1], (int) w[2]);
    }

    /** {@link #judgeAll(List)} for one square. */
    public void judgeAll(int cellX0, int cellZ0, int cellX1, int cellZ1) {
        judgeAll(List.of(new int[] { cellX0, cellZ0, cellX1, cellZ1 }));
    }

    /** Judge a claimed (started) cell, remember it, and release everyone waiting for it. */
    private void judgeInto(long key, int cellX, int cellZ, Claim claim) {
        java.util.concurrent.CompletableFuture<Verdict> mine = claim.verdict;
        try {
            long t = System.nanoTime();
            Verdict verdict = judge(cellX, cellZ);
            judgeNanos.addAndGet(System.nanoTime() - t);
            judged.incrementAndGet();
            cells.put(key, verdict);
            mine.complete(verdict);
        } catch (RuntimeException | Error e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            pending.remove(key, claim);
        }
    }

    /** The verdict for the cell holding this column (computed on first ask, on this thread unless another has it). */
    public Verdict verdictAt(int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX, config.spacing()), cellZ = Math.floorDiv(blockZ, config.spacing());
        return verdictOf(cellKey(cellX, cellZ), cellX, cellZ);
    }

    /**
     * One cell's verdict: known, or judged on this thread, or waited for while another thread judges it. Outside any
     * map lock: judging a site asks vanilla for heights, which is slow, and the answer is the same whichever thread
     * works it out — so one does, and the rest wait for it. A cell only queued (not started) is taken on here.
     */
    private Verdict verdictOf(long key, int cellX, int cellZ) {
        Verdict known = cells.get(key);
        if (known != null)
            return known;
        Claim claim = pending.get(key);
        if (claim == null) {
            Claim mine = new Claim();
            claim = pending.putIfAbsent(key, mine);
            if (claim == null)
                claim = mine;
        }
        if (claim.start()) {
            judgeInto(key, cellX, cellZ, claim);
            return claim.verdict.join();
        }
        return Waiting.join(claim.verdict); // started elsewhere: that thread is running it
    }

    /**
     * The verdict for this column's cell only if it has already been judged, else null — for the F3 line, which
     * runs on the render thread and must not spend half a second asking vanilla for heights.
     */
    public Verdict knownVerdictAt(int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX, config.spacing()), cellZ = Math.floorDiv(blockZ, config.spacing());
        return cells.get(((long) cellX << 32) ^ (cellZ & 0xffffffffL));
    }

    /** The city whose cell holds this column, or null. A city never reaches outside its own cell. */
    public Site siteAt(int blockX, int blockZ) {
        Site own = verdictAt(blockX, blockZ).site();
        if (settlements == null || own != null && covers(own, blockX, blockZ))
            return own;
        // A real town keeps its own middle, which may lie near its cell's edge: its ground then reaches into the next
        // cells (judgeBySettlements keeps two from meeting). Only a column within a city's reach of a neighbour is
        // checked against it.
        int spacing = config.spacing();
        int cellX = Math.floorDiv(blockX, spacing), cellZ = Math.floorDiv(blockZ, spacing);
        int inX = blockX - cellX * spacing, inZ = blockZ - cellZ * spacing;
        int far = maxReach(), rings = ringsFor(far);
        for (int dx = -rings; dx <= rings; dx++)
            for (int dz = -rings; dz <= rings; dz++) {
                if (dx == 0 && dz == 0)
                    continue;
                // blocks from the column to the nearest edge of that cell
                int gapX = dx < 0 ? inX + (-dx - 1) * spacing : dx > 0 ? spacing - 1 - inX + (dx - 1) * spacing : 0;
                int gapZ = dz < 0 ? inZ + (-dz - 1) * spacing : dz > 0 ? spacing - 1 - inZ + (dz - 1) * spacing : 0;
                if (gapX > far || gapZ > far)
                    continue;
                // judging a cell reads vanilla's heights: not for one none of whose towns could reach this column
                if (spill && (Math.abs(dx) > 1 || Math.abs(dz) > 1) && !couldMeet(cellX + dx, cellZ + dz, blockX, blockZ, 12))
                    continue;
                Site next = cellSite(cellX + dx, cellZ + dz);
                if (next != null && covers(next, blockX, blockZ))
                    return next;
            }
        return own;
    }

    /**
     * {@link #siteAt} from what is already judged, for the render thread: the column's own cell's city, or a judged
     * neighbour's whose ground reaches it; null when neither is known to cover it.
     */
    public Site knownSiteAt(int blockX, int blockZ) {
        Verdict own = knownVerdictAt(blockX, blockZ);
        if (own != null && own.site() != null && (settlements == null || covers(own.site(), blockX, blockZ)))
            return own.site();
        if (settlements != null) {
            int spacing = config.spacing(), rings = ringsFor(maxReach());
            for (int dx = -rings; dx <= rings; dx++)
                for (int dz = -rings; dz <= rings; dz++) {
                    if (dx == 0 && dz == 0)
                        continue;
                    Verdict next = knownVerdictAt(blockX + dx * spacing, blockZ + dz * spacing);
                    if (next != null && next.site() != null && covers(next.site(), blockX, blockZ))
                        return next.site();
                }
        }
        return own == null ? null : own.site();
    }

    /** The city a cell itself holds (at its centre or not), or null. */
    public Site cellSite(int cellX, int cellZ) {
        int spacing = config.spacing();
        return verdictAt(cellX * spacing + spacing / 2, cellZ * spacing + spacing / 2).site();
    }

    private static boolean covers(Site site, int blockX, int blockZ) {
        long dx = blockX - site.centreX(), dz = blockZ - site.centreZ();
        long reach = site.reach() + 12;
        return dx * dx + dz * dz <= reach * reach;
    }

    /** The most districts across a settlement map's town was built before 7.7 (and never more than fits its cell). */
    public static final int LARGEST_BEFORE_SPILL = 8;

    /**
     * The most districts across a town of the settlement map is built here: the setting {@code cities.settledLargest}
     * where cities may reach over their cell's edge (7.7), else the biggest that fits the cell, up to 8.
     */
    public int largestTown() {
        return spill ? config.settledLargest() : Math.min(LARGEST_BEFORE_SPILL, largestThatFits(config.spacing()));
    }

    /** The farthest any city's ground reaches from its middle, at the biggest size this world builds. */
    private int maxReach() {
        return reachOf(Math.max(1, largestTown())) + 12;
    }

    /** Blocks from its middle past which a city of this many districts across changes nothing ({@link Site#reach}). */
    private static int reachOf(int districts) {
        return (int) Math.ceil(districts * DISTRICT / 2 * (1.0 + WOBBLE)) + APRON + TAPER_MAX;
    }

    /** How many cells away a city's middle can be and its ground still come within {@code blocks} of a cell. */
    private int ringsFor(int blocks) {
        return Math.max(1, (blocks + config.spacing() - 1) / config.spacing());
    }

    /**
     * The nearest city to a column, looking {@code rings} cells out in every direction, or null. Slow the first
     * time a cell is asked about (each is judged from vanilla's heights); call it off the server thread.
     */
    public Site nearest(int blockX, int blockZ, int rings) {
        return nearest(blockX, blockZ, rings, Long.MAX_VALUE);
    }

    /** {@link #nearest(int, int, int)} that stops judging new cells past {@code deadlineNanos} (the best so far). */
    public Site nearest(int blockX, int blockZ, int rings, long deadlineNanos) {
        Site best = null;
        double bestDistance = Double.MAX_VALUE;
        int cellX = Math.floorDiv(blockX, config.spacing()), cellZ = Math.floorDiv(blockZ, config.spacing());
        for (int ring = 0; ring <= rings; ring++) {
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                        continue;
                    Site site = cellSite(cellX + dx, cellZ + dz);
                    if (site == null)
                        continue;
                    double distance = Math.hypot(site.centreX() - blockX, site.centreZ() - blockZ);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = site;
                    }
                }
            // a nearer one can still lie one ring further out, but not two
            if (best != null && bestDistance <= ring * (double) config.spacing())
                break;
            if (System.nanoTime() > deadlineNanos)
                break; // out of budget: the best so far, which may be none
        }
        return best;
    }

    /**
     * Whether any city's disc or ring reaches into the square of {@code size} blocks at {@code (x0, z0)}. The
     * square may straddle cells, so each distinct cell under its corners is asked.
     */
    public boolean touches(int x0, int z0, int size) {
        int x1 = x0 + size - 1, z1 = z0 + size - 1;
        int[][] corners = { { x0, z0 }, { x1, z0 }, { x0, z1 }, { x1, z1 } };
        long seenCells = Long.MIN_VALUE;
        for (int[] corner : corners) {
            long cell = ((long) Math.floorDiv(corner[0], config.spacing()) << 32) ^ (Math.floorDiv(corner[1], config.spacing()) & 0xffffffffL);
            if (cell == seenCells)
                continue;
            seenCells = cell;
            Site site = siteAt(corner[0], corner[1]);
            if (site == null)
                continue;
            // distance from the centre to the nearest point of the square
            double dx = Math.max(0, Math.max(x0 - site.centreX(), site.centreX() - x1));
            double dz = Math.max(0, Math.max(z0 - site.centreZ(), site.centreZ() - z1));
            if (dx * dx + dz * dz <= (double) site.reach() * site.reach())
                return true;
        }
        return false;
    }

    /** The city that changes anything in this chunk (its disc or its blend ring), or null. */
    public Site influencing(int chunkX, int chunkZ) {
        int x = chunkX * 16 + 8, z = chunkZ * 16 + 8;
        Site site = siteAt(x, z);
        if (site == null)
            return null;
        long dx = x - site.centreX(), dz = z - site.centreZ();
        long reach = site.reach() + 12; // a chunk's centre is at most 12 blocks from its far corner
        return dx * dx + dz * dz <= reach * reach ? site : null;
    }

    /**
     * Blocks from this column to the disc's edge: negative inside the city, positive outside. The edge wanders
     * with a slow noise so a city is not a compass-drawn circle.
     */
    public double edgeDistance(Site site, int blockX, int blockZ) {
        double dx = blockX - site.centreX(), dz = blockZ - site.centreZ();
        double edge = site.radius() * (1.0 + WOBBLE * wobble.noise(blockX * WOBBLE_SCALE, blockZ * WOBBLE_SCALE));
        return Math.sqrt(dx * dx + dz * dz) - edge;
    }

    /**
     * Whether a whole chunk is city ground: its centre and four corners inside the disc. The same five columns
     * {@code HeightInfo} samples, so "buildable" and "levelled" can never disagree about a chunk.
     *
     * <p>In a world made with 7.8 or later a notch in that ground is closed too: a chunk outside the wandering edge
     * with city ground one or two chunks away on both sides of it, along its row or its column, three chunks apart
     * at most. The edge's noise left such notches, and holes, all round a city, and a street planned across one was
     * drawn up to it and on from its far side with nothing between (owner, 2026-12-18: "missing road ... even if
     * right it looks like a bug if there's a clear gap like that").
     */
    public boolean isCityChunk(int chunkX, int chunkZ) {
        if (!closeNotches)
            return inDisc(chunkX, chunkZ);
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
        Boolean known = cityChunks.get(key);
        if (known == null) {
            known = inDisc(chunkX, chunkZ) || closesNotch(chunkX, chunkZ);
            cityChunks.put(key, known);
        }
        return known;
    }

    private final boolean closeNotches;
    private final ConcurrentHashMap<Long, Boolean> cityChunks = new ConcurrentHashMap<>();

    /**
     * A chunk outside the disc that counts as city ground all the same ({@link #isCityChunk}): the ring is eased
     * to it as it is to the disc ({@link #groundBeside}).
     */
    public boolean isClosedNotch(int chunkX, int chunkZ) {
        return closeNotches && isCityChunk(chunkX, chunkZ) && !inDisc(chunkX, chunkZ);
    }

    private boolean closesNotch(int chunkX, int chunkZ) {
        if (influencing(chunkX, chunkZ) == null)
            return false;
        for (int axis = 0; axis < 2; axis++) {
            int dx = axis == 0 ? 1 : 0, dz = 1 - dx;
            for (int before = 1; before <= 2; before++)
                for (int after = 1; before + after <= 3; after++)
                    if (inDisc(chunkX - dx * before, chunkZ - dz * before) && inDisc(chunkX + dx * after, chunkZ + dz * after))
                        return true;
        }
        return false;
    }

    /** A chunk wholly inside the disc and its wandering edge. */
    private boolean inDisc(int chunkX, int chunkZ) {
        int x = chunkX * 16, z = chunkZ * 16;
        Site site = siteAt(x + 8, z + 8);
        if (site == null)
            return false;
        long dx = x + 8 - site.centreX(), dz = z + 8 - site.centreZ();
        long outer = (long) (site.radius() * (1.0 + WOBBLE)) + 12;
        if (dx * dx + dz * dz > outer * outer)
            return false;
        return edgeDistance(site, x + 8, z + 8) <= 0 && edgeDistance(site, x, z) <= 0
                && edgeDistance(site, x + 15, z) <= 0 && edgeDistance(site, x, z + 15) <= 0
                && edgeDistance(site, x + 15, z + 15) <= 0;
    }

    private final ConcurrentHashMap<Long, Boolean> spillable = new ConcurrentHashMap<>();

    /**
     * The city whose ground may be carried on under this chunk, which lies outside its disc — for a lot that may
     * stand beyond the city (a mall and its car park, which are planned as one block and were cut off at the edge:
     * owner, 2026-11-23). As far out as the ring can still ease the ground back to vanilla's: the taper a rise
     * needs ({@link #SLOPE}) must fit between the chunk's furthest corner and the ring's end, so flat land takes
     * a mall {@code TAPER_MAX - TAPER_MIN} blocks out, a 24-block rise 60, a 48-block one none. Never a river
     * chunk, nor one whose middle is under water. Null for a city chunk (it needs no leave) and for anything
     * else. The planner asks this of a mall's footprint and the chunk generator of what the plan put there, so
     * the two cannot disagree.
     */
    public Site spillSite(int chunkX, int chunkZ) {
        Site site = influencing(chunkX, chunkZ);
        if (site == null || isCityChunk(chunkX, chunkZ))
            return null;
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
        Boolean known = spillable.get(key);
        if (known == null) {
            int x = chunkX * 16, z = chunkZ * 16;
            double out = Math.max(edgeDistance(site, x + 8, z + 8), Math.max(
                    Math.max(edgeDistance(site, x, z), edgeDistance(site, x + 15, z)),
                    Math.max(edgeDistance(site, x, z + 15), edgeDistance(site, x + 15, z + 15))));
            boolean can = out <= TAPER_MAX - TAPER_MIN && !isRiverChunk(chunkX, chunkZ);
            if (can) {
                int top = heights.top(x + 8, z + 8);
                can = top >= seaLevel - 1
                        && out <= TAPER_MAX - Math.max(TAPER_MIN, Math.abs(top - site.level()) * SLOPE);
            }
            known = can;
            spillable.put(key, known);
        }
        return known ? site : null;
    }

    /**
     * As {@link #groundAt}, for a column {@code distance} blocks from ground carried on past the edge
     * ({@link #spillSite}): the city's level beside it, eased back to vanilla's height over the same taper — and
     * always vanilla's by the ring's end, past which no chunk is shaped at all.
     */
    public int groundBeside(Site site, double distance, int blockX, int blockZ, int top) {
        double d = distance - APRON;
        if (d <= 0)
            return site.level();
        int rise = top - site.level();
        if (rise == 0)
            return top;
        double taper = Math.max(TAPER_MIN, Math.min(TAPER_MAX, Math.abs(rise) * SLOPE));
        double room = APRON + TAPER_MAX - edgeDistance(site, blockX, blockZ);
        double t = Math.max(d / taper, 1.0 - room / TAPER_MIN);
        if (t >= 1.0)
            return top;
        double eased = t * t * (3.0 - 2.0 * t);
        return site.level() + (int) Math.round(rise * eased);
    }

    /** How far from a column ground carried on past the edge can still change it. */
    public static final int SPILL_REACH = APRON + TAPER_MAX;

    /**
     * The y the ground's top block is brought to at a column whose vanilla top block is {@code top}: the city's
     * level across the disc and its apron, vanilla's own height past the taper, and an eased blend between.
     * The taper is as long as the rise is tall ({@link #SLOPE}), so a hill beside a city becomes a slope and not
     * a wall. Column-local, so it cannot leave a seam between chunks.
     */
    public int groundAt(Site site, int blockX, int blockZ, int top) {
        double d = edgeDistance(site, blockX, blockZ) - APRON;
        if (d <= 0)
            return site.level();
        int rise = top - site.level();
        if (rise == 0)
            return top;
        double taper = Math.max(TAPER_MIN, Math.min(TAPER_MAX, Math.abs(rise) * SLOPE));
        double t = d / taper;
        if (t >= 1.0)
            return top;
        double eased = t * t * (3.0 - 2.0 * t);
        return site.level() + (int) Math.round(rise * eased);
    }

    /**
     * How far inside its cell a city of this many districts across must stand: far enough that the disc, its wobble
     * and its blend ring all stay in the cell. Then a column belongs to at most one city, and its cell is the only one
     * that need be asked.
     */
    static int marginFor(int districts) {
        int radius = districts * DISTRICT / 2;
        return (int) Math.ceil(radius * (1.0 + WOBBLE)) + APRON + TAPER_MAX + 16;
    }

    /** The most districts across a city can be and still fit a cell of {@code spacing} blocks (0 when none can). */
    public static int largestThatFits(int spacing) {
        int districts = 0;
        while (spacing - 2 * marginFor(districts + 1) > 0)
            districts++;
        return districts;
    }

    /** The smallest spacing a city of this many districts across fits. */
    public static int spacingFor(int districts) {
        return 2 * marginFor(districts) + 1;
    }

    /** Where the towns are, when a mod knows ({@link #CitySites(long, int, int, Heights, Rivers, CityWorldSettingsData.Cities, boolean, me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap)}). */
    private final me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap settlements;

    /** Whether the cities follow a settlement map. */
    /** Each city's real name, by its centre: "" where the map has none. */
    private final java.util.concurrent.ConcurrentHashMap<Long, String> realNames = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The real place a city is named after, from the settlement map ({@code SettlementMap.placeName}); null when the
     * land follows none, or the map names nothing there (CityWorld then names it itself).
     */
    public String realName(Site site) {
        if (settlements == null || site == null)
            return null;
        long key = ((long) site.centreX() << 32) ^ (site.centreZ() & 0xffffffffL);
        String name = realNames.computeIfAbsent(key, k -> {
            try {
                String found = settlements.placeName(site.centreX(), site.centreZ(), site.radius());
                return found == null || found.isBlank() ? "" : found.strip();
            } catch (RuntimeException e) {
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CityWorld: the settlement map could not name the city at "
                        + "{}, {} ({})", site.centreX(), site.centreZ(), e.toString());
                return "";
            }
        });
        return name.isEmpty() ? null : name;
    }

    /** Each district's real name, by its platmap's origin chunk: "" where the map has none. */
    private final java.util.concurrent.ConcurrentHashMap<Long, String> districtNames = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The real place the district (platmap) at this origin chunk is named after ({@code SettlementMap.districtName}),
     * or null: no map, a one-district city (its district is the city), or nothing named there.
     */
    public String realDistrictName(Site site, int originChunkX, int originChunkZ) {
        if (settlements == null || site == null || site.districts() < 2)
            return null;
        String city = realName(site);
        if (city == null)
            return null;
        long key = ((long) originChunkX << 32) ^ (originChunkZ & 0xffffffffL);
        String name = districtNames.computeIfAbsent(key, k -> {
            int minX = originChunkX * 16, minZ = originChunkZ * 16;
            int width = me.daddychurchill.CityWorld.Support.PlatMap.Width * 16;
            try {
                String found = settlements.districtName(minX, minZ, minX + width - 1, minZ + width - 1, city);
                return found == null || found.isBlank() || found.strip().equalsIgnoreCase(city) ? "" : found.strip();
            } catch (RuntimeException e) {
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CityWorld: the settlement map could not name the "
                        + "district at chunk {}, {} ({})", originChunkX, originChunkZ, e.toString());
                return "";
            }
        });
        return name.isEmpty() ? null : name;
    }

    public boolean followsSettlements() {
        return settlements != null;
    }

    /** What the settlement map says is at a column; NONE without one. */
    public me.daddychurchill.CityWorld.api.CitySettlements.Settlement settlementAt(int blockX, int blockZ) {
        if (settlements == null)
            return me.daddychurchill.CityWorld.api.CitySettlements.Settlement.NONE;
        var found = settlements.at(blockX, blockZ);
        return found == null ? me.daddychurchill.CityWorld.api.CitySettlements.Settlement.NONE : found;
    }

    /** Sampling a cell's settlements: the step's bounds (blocks), the most samples across, towns tried per cell. */
    private static final int SETTLED_STEP_MIN = 4, SETTLED_STEP_MAX = 32, SETTLED_SAMPLES_MAX = 512, SETTLED_TRIES = 6;

    /**
     * A cell's city from the settlement map: its biggest town — the connected places of city size and up, weighed by
     * how dense they are (a class counts as its square, so a city's core outweighs a sprawl of small towns) — centred
     * on that core's densest ground and sized to it and the suburbs within twice its radius. A town whose middle lies
     * in the next cell is that cell's, so a city on a cell edge is planned once; a town's ground may still reach over
     * the edge ({@link #siteAt} looks next door), unless a higher-ranked neighbour's city is there ({@link #clash}).
     * The ground's own tests (sea, height, roughness) still stand: a refused town is tried a size smaller before the
     * next town is tried.
     */
    private Verdict judgeBySettlements(int cellX, int cellZ) {
        java.util.List<Town> towns = townsOf(cellX, cellZ);
        if (towns.isEmpty())
            return new Verdict(null, "no " + settlements.smallestCity().name().toLowerCase(java.util.Locale.ROOT)
                    + " or bigger in the cell; ");
        int spacing = config.spacing();
        StringBuilder refusals = new StringBuilder();
        for (int t = 0; t < Math.min(SETTLED_TRIES, towns.size()); t++) {
            Town town = towns.get(t);
            if (Math.floorDiv(town.centreX(), spacing) != cellX || Math.floorDiv(town.centreZ(), spacing) != cellZ) {
                refusals.append("a town centred in the next cell; ");
                continue;
            }
            for (int size = town.districts(); size >= 1; size--) {
                // where the town is, whatever its cell's edge: siteAt reads a neighbour's city where its ground reaches
                Site clash = clash(cellX, cellZ, town.centreX(), town.centreZ(), size);
                if (clash != null) {
                    refusals.append("(").append(town.centreX()).append(", ").append(town.centreZ()).append(") x")
                            .append(size).append(" meets the city at ").append(clash.centreX()).append(", ")
                            .append(clash.centreZ()).append("; ");
                    continue;
                }
                Site site = tryAt(town.centreX(), town.centreZ(), size, refusals);
                if (site != null)
                    return new Verdict(site, refusals.toString());
            }
        }
        return new Verdict(null, refusals.toString());
    }

    /** A town on the settlement map: its middle (blocks), how much dense ground it has, how many districts wide. */
    private record Town(int centreX, int centreZ, long mass, int districts) {}

    private final ConcurrentHashMap<Long, java.util.List<Town>> towns = new ConcurrentHashMap<>();

    /**
     * Every town with ground in a cell, biggest first: its core (connected places of city size and up) weighed by
     * how dense it is — a class counts as its square — centred on that core's densest ground, and sized to the core
     * and the suburbs within twice its radius, so a countryside settled far and wide does not join every town into
     * one. From the map alone (no heights), so it is worked out once per cell and kept.
     */
    private java.util.List<Town> townsOf(int cellX, int cellZ) {
        long key = cellKey(cellX, cellZ);
        java.util.List<Town> known = towns.get(key);
        if (known != null)
            return known;
        java.util.List<Town> found = findTowns(cellX, cellZ);
        java.util.List<Town> raced = towns.putIfAbsent(key, found);
        return raced != null ? raced : found;
    }

    private java.util.List<Town> findTowns(int cellX, int cellZ) {
        int spacing = config.spacing();
        int townClass = Math.max(1, settlements.smallestCity().ordinal());
        // a town's suburbs: down to suburbs, or to villages when villages are cities themselves
        int floor = Math.max(1, Math.min(townClass, me.daddychurchill.CityWorld.api.CitySettlements.Settlement.SUBURB.ordinal()));
        // the cell and half a cell round it, so a town across the cell's edge is seen whole; and where a town may be
        // bigger than its cell (7.7), at least as far round as the biggest town's radius, or its suburbs past the
        // window would go uncounted and it would be built small
        int margin = spill ? Math.max(spacing / 2, largestTown() * DISTRICT / 2) : spacing / 2;
        int window = spacing + 2 * margin;
        int step = Math.max(SETTLED_STEP_MIN, Math.min(SETTLED_STEP_MAX, settlements.resolution()));
        step = Math.max(step, (window + SETTLED_SAMPLES_MAX - 1) / SETTLED_SAMPLES_MAX); // a ceiling (Math.ceilDiv is Java 18)
        int n = window / step;
        int x0 = cellX * spacing - margin, z0 = cellZ * spacing - margin;
        byte[] grid = new byte[n * n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                grid[i * n + j] = (byte) settlementAt(x0 + i * step + step / 2,
                        z0 + j * step + step / 2).ordinal();
        record Found(int i, int j, long mass, int core, int firstI, int firstJ) {}
        java.util.List<Found> cores = new java.util.ArrayList<>();
        boolean[] seen = new boolean[n * n];
        // the cell itself: a town is found from its own cell's ground
        int inner0 = spill ? margin / step : n / 4, inner1 = spill ? Math.min(n, (margin + spacing) / step) : n / 4 + n / 2;
        for (int i0 = inner0; i0 < inner1; i0++)
            for (int j0 = inner0; j0 < inner1; j0++) {
                int start = i0 * n + j0;
                if (seen[start] || grid[start] < townClass)
                    continue;
                java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
                queue.add(start);
                seen[start] = true;
                int count = 0;
                long mass = 0;
                double sumI = 0, sumJ = 0;
                while (!queue.isEmpty()) {
                    int at = queue.poll(), i = at / n, j = at % n;
                    int c = grid[at];
                    count++;
                    mass += (long) c * c;
                    sumI += (double) i * c * c;
                    sumJ += (double) j * c * c;
                    for (int k = 0; k < 4; k++) {
                        int a = i + (k == 0 ? 1 : k == 1 ? -1 : 0), b = j + (k == 2 ? 1 : k == 3 ? -1 : 0);
                        if (a >= 0 && b >= 0 && a < n && b < n && !seen[a * n + b] && grid[a * n + b] >= townClass) {
                            seen[a * n + b] = true;
                            queue.add(a * n + b);
                        }
                    }
                }
                cores.add(new Found((int) Math.round(sumI / mass), (int) Math.round(sumJ / mass), mass, count, i0, j0));
            }
        cores.sort((p, q) -> p.mass() != q.mass() ? Long.compare(q.mass(), p.mass())
                : p.firstI() != q.firstI() ? Integer.compare(p.firstI(), q.firstI()) : Integer.compare(p.firstJ(), q.firstJ()));
        java.util.List<Town> out = new java.util.ArrayList<>(cores.size());
        int largest = largestTown();
        for (Found core : cores) {
            int reach = (int) Math.ceil(2 * Math.sqrt(core.core() / Math.PI)) + 1;
            int area = 0;
            for (int i = Math.max(0, core.i() - reach); i <= Math.min(n - 1, core.i() + reach); i++)
                for (int j = Math.max(0, core.j() - reach); j <= Math.min(n - 1, core.j() + reach); j++) {
                    int di = i - core.i(), dj = j - core.j();
                    if (di * di + dj * dj <= reach * reach && grid[i * n + j] >= floor)
                        area++;
                }
            double radius = Math.sqrt(Math.max(area, core.core()) * step * (double) step / Math.PI);
            int districts = Math.max(1, Math.min(largest, (int) Math.round(2 * radius / DISTRICT)));
            out.add(new Town(x0 + core.i() * step + step / 2, z0 + core.j() * step + step / 2, core.mass(), districts));
        }
        return java.util.List.copyOf(out);
    }

    /**
     * A neighbouring cell's city this one's ground would meet, if that cell comes first: the cell whose biggest town
     * is bigger (a seed hash breaks ties). A cell only ever waits on cells that come before it — whose own judging
     * never waits on it — so two towns either side of a cell edge are planned once, the bigger one's, and no judging
     * waits in a ring.
     */
    private Site clash(int cellX, int cellZ, int centreX, int centreZ, int districts) {
        double reach = reachOf(districts);
        // Two cities each inside their own cell meet only across one edge. Two that may reach over their edges (7.7)
        // can meet from two cells apart at the closest spacings: every cell either could reach from is asked.
        int rings = spill ? ringsFor((int) reach + maxReach()) : 1;
        if (spill) { // where the site would really stand (tryAt): on a chunk corner, up to 15 blocks from the town's middle
            centreX = Math.floorDiv(centreX, 16) * 16;
            centreZ = Math.floorDiv(centreZ, 16) * 16;
        }
        for (int dx = -rings; dx <= rings; dx++)
            for (int dz = -rings; dz <= rings; dz++) {
                if (dx == 0 && dz == 0 || !before(cellX + dx, cellZ + dz, cellX, cellZ))
                    continue;
                // judging a cell costs its ground's heights: not asked of one none of whose towns could come near
                if (spill && !couldMeet(cellX + dx, cellZ + dz, centreX, centreZ, reach))
                    continue;
                Site other = cellSite(cellX + dx, cellZ + dz);
                if (other != null && Math.hypot(other.centreX() - centreX, other.centreZ() - centreZ) < reach + other.reach())
                    return other;
            }
        return null;
    }

    /**
     * Whether any town a cell might build, at its full size, would come within {@code reach} of this middle: from
     * the map alone, so a far cell's ground is never read to learn it could not matter. (A site's middle is its
     * town's, moved to a chunk corner: the 32 is that, both ends.)
     */
    private boolean couldMeet(int cellX, int cellZ, int centreX, int centreZ, double reach) {
        java.util.List<Town> towns = townsOf(cellX, cellZ);
        int spacing = config.spacing();
        for (int t = 0; t < Math.min(SETTLED_TRIES, towns.size()); t++) {
            Town town = towns.get(t);
            if (Math.floorDiv(town.centreX(), spacing) != cellX || Math.floorDiv(town.centreZ(), spacing) != cellZ)
                continue;
            if (Math.hypot(town.centreX() - centreX, town.centreZ() - centreZ) < reach + reachOf(town.districts()) + 32)
                return true;
        }
        return false;
    }

    /** Whether cell a is judged before cell b when their towns meet: a bigger biggest town, then the seed's hash. */
    private boolean before(int ax, int az, int bx, int bz) {
        long ma = ownMass(ax, az), mb = ownMass(bx, bz);
        if (ma != mb)
            return ma > mb;
        return rank(ax, az) > rank(bx, bz);
    }

    /**
     * The mass of the biggest town a cell could build: the first of its towns centred in it. Not simply its biggest
     * town, which may be the neighbour's spilling over the edge — London's east end counted for the cell beside it,
     * and Southend-on-Sea there then outranked London and cut it from 4 districts to 2. One number per cell either
     * way, so the order stays strict and judging never waits in a cycle.
     */
    private long ownMass(int cellX, int cellZ) {
        java.util.List<Town> towns = townsOf(cellX, cellZ);
        int spacing = config.spacing();
        for (int t = 0; t < Math.min(SETTLED_TRIES, towns.size()); t++) {
            Town town = towns.get(t);
            if (Math.floorDiv(town.centreX(), spacing) == cellX && Math.floorDiv(town.centreZ(), spacing) == cellZ)
                return town.mass();
        }
        return -1;
    }

    private long rank(int cellX, int cellZ) {
        long h = seed ^ 0x72616e6bL; // "rank"
        h ^= cellX * 0xC2B2AE3D27D4EB4FL;
        h ^= cellZ * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private Verdict judge(int cellX, int cellZ) {
        if (settlements != null)
            return judgeBySettlements(cellX, cellZ);
        java.util.Random roll = new java.util.Random(seed * 31L + cellX * 341873128712L + cellZ * 132897987541L);
        StringBuilder refusals = new StringBuilder();
        for (int attempt = 0; attempt < TRIES; attempt++) {
            // districts across: the setting, give or take its variance — the middle twice as likely as either end
            // (owner: "3x3 districts, maybe +/- 1")
            int variance = config.districtsVariance();
            int span = 2 * variance + 1, pick = roll.nextInt(span + 1);
            int districts = Math.max(1, config.districts() + (pick == span ? 0 : pick - variance));
            // a size too big for the cell is cut to the biggest that fits (7.0: the owner's world at the smallest
            // spacing and the biggest sizes refused every try over 4 across, and had a city in one cell in nine)
            if (fitToCell)
                districts = Math.max(1, Math.min(districts, largestThatFits(config.spacing())));
            int radius = districts * DISTRICT / 2;
            int margin = marginFor(districts);
            int room = config.spacing() - 2 * margin;
            if (room <= 0) {
                refusals.append("cell too small for ").append(districts).append(" districts; ");
                continue;
            }
            int centreX = cellX * config.spacing() + margin + roll.nextInt(room);
            int centreZ = cellZ * config.spacing() + margin + roll.nextInt(room);
            Site site = tryAt(centreX, centreZ, districts, refusals);
            if (site != null)
                return new Verdict(site, refusals.toString());
        }
        return new Verdict(null, refusals.toString());
    }

    /**
     * A city of {@code districts} across centred here, if the ground takes it: not too much sea, not too high, level
     * enough; else null, with the reason added to {@code refusals}.
     */
    private Site tryAt(int centreX, int centreZ, int districts, StringBuilder refusals) {
        int radius = districts * DISTRICT / 2;
        // on a chunk corner, so the disc is symmetric about the chunk grid the city is planned on
        centreX = Math.floorDiv(centreX, 16) * 16;
        centreZ = Math.floorDiv(centreZ, 16) * 16;

        // Vanilla's ground under the disc, on a grid: enough columns to judge by, few enough to afford
        // (vanilla answers a column in a millisecond or so, and this is asked once per cell).
        int step = Math.max(16, radius / 4);
        java.util.List<Integer> tops = new java.util.ArrayList<>();
        int wet = 0;
        for (int dx = -radius; dx <= radius; dx += step)
            for (int dz = -radius; dz <= radius; dz += step) {
                if ((long) dx * dx + (long) dz * dz > (long) radius * radius)
                    continue;
                int top = heights.top(centreX + dx, centreZ + dz);
                tops.add(top);
                if (top < seaLevel - 1)
                    wet++;
            }
        double water = wet / (double) tops.size();
        java.util.List<Integer> sorted = new java.util.ArrayList<>(tops);
        java.util.Collections.sort(sorted);
        int median = sorted.get(sorted.size() / 2);
        String where = "(" + centreX + ", " + centreZ + ") x" + districts;
        if (water > config.maxWater()) {
            refusals.append(where).append(" water ").append(Math.round(water * 100)).append("%; ");
            return null;
        }
        if (median > streetLevel + config.levelRange()) {
            refusals.append(where).append(" too high (y ").append(median).append("); ");
            return null;
        }
        int level = Math.max(streetLevel, median);
        int close = 0;
        for (int top : tops)
            if (Math.abs(top - level) <= NEAR)
                close++;
        double near = close / (double) tops.size();
        if (near < config.minNear()) {
            refusals.append(where).append(" too rough (").append(Math.round(near * 100)).append("% near y ")
                    .append(level).append("); ");
            return null;
        }
        return new Site(centreX, centreZ, radius, level, districts, water, near);
    }
}
