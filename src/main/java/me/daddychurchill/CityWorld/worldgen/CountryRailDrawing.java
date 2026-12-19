package me.daddychurchill.CityWorld.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkAccess;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.RailLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.Railway;

/**
 * Draws the railways of CityWorld's own land ({@link CountryRail}) into a chunk, after everything else of the chunk
 * is made (its lot, the wild's trees, a structure's pieces): the line is laid over whatever is there.
 *
 * <p>The land's streets are all at one level, so the track is too: the bed is the street's own level
 * ({@code streetLevel}) and the rails lie on it, which is what lets a line cross a street on the level. Along a line
 * each cross-section is one of:
 * <ul>
 * <li><b>a level crossing</b> in a street's chunk: the rails on the street's own surface, the pavement cut through,
 * a lamp post at each corner;</li>
 * <li><b>a bore</b> where the hill stands {@link #BORE_ABOVE} or more over the bed: lined in stone brick, lit;</li>
 * <li><b>open</b> everywhere else: a gravel bed at grade, in a cutting with sloped sides through a low rise, on a
 * stone-brick viaduct with piers over water or a hollow;</li>
 * <li><b>the bridge</b> by which a north-south line goes over a west-east one: brick ramps of one in two, powered
 * all the way up, and a deck over the lower line's bed.</li>
 * </ul>
 * Track is the subway's kit ({@link Railway}: vanilla rails, or a rail mod's where its pools hold one), a powered
 * rail on a redstone block every {@code poweredEvery} rails and either side of each street.
 *
 * <p>A station's platforms are {@link #drawStation}, one method, for a station kind to replace; a level crossing is
 * {@link #level} and {@link #signals}, for a crossing drawn from data to replace.
 */
public final class CountryRailDrawing {

    private CountryRailDrawing() {
    }

    /** The first track's column across its chunk (counted from the north for a west-east line, the west otherwise). */
    public static final int TRACK = 6;
    /** How far the second track is from the first, as on vanilla land ({@code Railways.TWIN}). */
    public static final int TWIN = 4;
    /** Ground this far over the bed, or more, is bored through; lower is cut open. */
    public static final int BORE_ABOVE = 7;
    /** Blocks of air kept over the bed. */
    private static final int CLEAR = 4;
    /** How far over the ground a cutting is cleared of what stands on it (a tree). */
    private static final int TREE = 14;
    private static final int PIER_EVERY = 8, LAMP_EVERY = 8;
    /** How far a north-south line's bed rises to cross a west-east line, and how far each side of the middle of the
     *  crossing's chunk it stays level before it starts down (one in two). */
    public static final int BRIDGE_RISE = 5, BRIDGE_HALF = 7;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState(),
            GRAVEL = Blocks.GRAVEL.defaultBlockState(), BRICKS = Blocks.STONE_BRICKS.defaultBlockState(),
            REDSTONE = Blocks.REDSTONE_BLOCK.defaultBlockState(), LAMP = Blocks.SEA_LANTERN.defaultBlockState(),
            PLATFORM = Blocks.POLISHED_ANDESITE.defaultBlockState(), EDGE = Blocks.SMOOTH_STONE.defaultBlockState(),
            ROOF = Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), IRON = Blocks.IRON_BLOCK.defaultBlockState(),
            POST = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), SIGNAL = Blocks.LANTERN.defaultBlockState(),
            HEDGE = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true),
            COARSE = Blocks.COARSE_DIRT.defaultBlockState();

    /** One chunk in a line's own terms: {@code a} blocks along the line, {@code c} across it. */
    private record Frame(WorldGenLevel level, ChunkAccess chunk, int minX, int minZ, boolean northSouth,
            BlockPos.MutableBlockPos cursor) {

        BlockPos.MutableBlockPos at(int a, int c, int y) {
            return cursor.set(northSouth ? minX + c : minX + a, y, northSouth ? minZ + a : minZ + c);
        }

        BlockState get(int a, int c, int y) {
            return level.getBlockState(at(a, c, y));
        }

        void set(int a, int c, int y, BlockState state) {
            level.setBlock(at(a, c, y), state, 2);
        }

        void clear(int a, int c, int from, int to) {
            for (int y = from; y <= to; y++)
                if (!level.getBlockState(at(a, c, y)).isAir())
                    level.setBlock(cursor, AIR, 2);
        }

        /** Whether the block here holds up what is laid on it: not air, water, a plant or a tree. */
        boolean solid(int a, int c, int y) {
            return ground(get(a, c, y));
        }
    }

    private static boolean ground(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS);
    }

    /**
     * Draws what the lines hold of this chunk (nothing where no built line passes), and keeps the way clear in the
     * chunks beside this one: a tree this chunk has just grown may hang over a neighbour's track.
     */
    public static void draw(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        CountryRail.Piece westEast = rail.pieceOn(false, pos.x, pos.z), northSouth = rail.pieceOn(true, pos.x, pos.z);
        try {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0)
                        for (int axis = 0; axis < 2; axis++) {
                            CountryRail.Piece beside = rail.pieceOn(axis == 1, pos.x + dx, pos.z + dz);
                            if (beside != null)
                                trim(rail, generator, level, pos.x + dx, pos.z + dz, beside);
                        }
        } catch (RuntimeException e) {
            generator.reportException("CountryRailDrawing.trim FAILED", e);
        }
        if (westEast == null && northSouth == null)
            return;
        try {
            // the lower line first: the bridge of the other goes over what it clears
            if (westEast != null)
                drawPiece(rail, generator, level, chunk, westEast, null);
            if (northSouth != null)
                drawPiece(rail, generator, level, chunk, northSouth, westEast);
        } catch (RuntimeException e) {
            generator.reportException("CountryRailDrawing.draw FAILED", e);
        }
    }

    /** Takes a tree's leaves, logs and vines out of the way over the track of a chunk (a neighbour of the one being made). */
    private static void trim(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, int chunkX, int chunkZ,
            CountryRail.Piece piece) {
        boolean ns = piece.northSouth();
        Frame f = new Frame(level, null, chunkX << 4, chunkZ << 4, ns, new BlockPos.MutableBlockPos());
        int lo = TRACK - 1, hi = piece.tracks() == 2 ? TRACK + TWIN + 1 : TRACK + 1, w0 = (ns ? chunkZ : chunkX) << 4;
        for (int a = 0; a < 16; a++) {
            int bed = generator.streetLevel + rise(rail, ns, piece.line(), w0 + a);
            for (int c = lo; c <= hi; c++)
                for (int yy = bed + 1; yy <= bed + CLEAR; yy++) {
                    BlockState s = f.get(a, c, yy);
                    if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.VINE))
                        f.set(a, c, yy, AIR);
                }
        }
    }

    /** The lot of a chunk, as planned (reads the plan: for drawing only). */
    private static PlatLot lotOf(CityWorldGenerator generator, int chunkX, int chunkZ) {
        PlatMap platmap = generator.getPlatMap(chunkX, chunkZ);
        return platmap.getMapLot(chunkX, chunkZ);
    }

    private static boolean street(PlatLot lot) {
        return lot != null && (lot.style == LotStyle.ROAD || lot.style == LotStyle.ROUNDABOUT);
    }

    /**
     * How far the bed of a line stands over the streets' level at block {@code w} along it: 0, but for a north-south
     * line where it bridges a west-east one that is built (level across that line's chunk, then down one in two).
     */
    public static int rise(CountryRail rail, boolean northSouth, int line, int w) {
        if (!northSouth)
            return 0;
        int chunk = w >> 4, local = Math.floorMod(chunk, PlatMap.Width);
        if (local < CountryRail.ROW_WE - 1 || local > CountryRail.ROW_WE + 1)
            return 0;
        int crossing = chunk - local + CountryRail.ROW_WE;
        if (rail.pieceOn(false, line * PlatMap.Width + CountryRail.COL_NS, crossing) == null)
            return 0;
        int d = w < crossing * 16 + 8 ? crossing * 16 + 7 - w : w - (crossing * 16 + 8); // 0..7 within the crossing's chunk
        int over = d - BRIDGE_HALF;
        return over <= 0 ? BRIDGE_RISE : Math.max(0, BRIDGE_RISE - (over + 1) / 2);
    }

    /** Whether the rail at block {@code w} along a line is a powered one. */
    public static boolean powered(CountryRail rail, boolean northSouth, int line, int w) {
        int chunk = w >> 4, a = w & 15;
        // on the bridge's ramps every rail is: a cart climbs them either way
        int rise = rise(rail, northSouth, line, w);
        if (rise > 0 && rise < BRIDGE_RISE || rise == 0 && (rise(rail, northSouth, line, w - 1) > 0 || rise(rail, northSouth, line, w + 1) > 0))
            return true;
        // never in a street's chunk (a redstone block in the road), so one either side of it instead
        if (Math.floorMod(chunk, 5) == 2)
            return false;
        return Math.floorMod(w, rail.settings().poweredEvery()) == 0 || a == 15 && Math.floorMod(chunk + 1, 5) == 2
                || a == 0 && Math.floorMod(chunk - 1, 5) == 2;
    }

    /** The shape of the rail at block {@code w} along a line: flat, or climbing to the next rail where that is higher. */
    public static RailShape shape(CountryRail rail, boolean northSouth, int line, int w) {
        int here = rise(rail, northSouth, line, w);
        if (rise(rail, northSouth, line, w + 1) > here)
            return northSouth ? RailShape.ASCENDING_SOUTH : RailShape.ASCENDING_EAST;
        if (rise(rail, northSouth, line, w - 1) > here)
            return northSouth ? RailShape.ASCENDING_NORTH : RailShape.ASCENDING_WEST;
        return northSouth ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
    }

    /** The first and last block along its chunk ({@code a}) that track {@code t} of a piece is laid on. */
    public static int[] laid(CountryRail.Piece piece, int t) {
        if (!piece.station())
            return new int[] { 0, 15 };
        boolean low = t == 0 ? piece.builtLow() : piece.builtLow() && piece.low().twin();
        boolean high = t == 0 ? piece.builtHigh() : piece.builtHigh() && piece.high().twin();
        // where the track does not go on, a buffer stands on the station's last block that way
        return new int[] { piece.half() == 0 && !low ? 1 : 0, piece.half() == CountryRail.STATION_CHUNKS - 1 && !high ? 14 : 15 };
    }

    private static void drawPiece(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk,
            CountryRail.Piece piece, CountryRail.Piece under) {
        ChunkPos pos = chunk.getPos();
        boolean ns = piece.northSouth();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        int y = generator.streetLevel;
        int lo = TRACK - 1, hi = piece.tracks() == 2 ? TRACK + TWIN + 1 : TRACK + 1;
        PlatLot lot = lotOf(generator, pos.x, pos.z);
        boolean road = street(lot);
        AbstractCachedYs ys = lot == null ? null : lot.getCachedYs();
        int alongChunk = ns ? pos.z : pos.x, w0 = alongChunk << 4;
        int floor = level.getMinY() + 2;
        boolean[] bore = new boolean[18]; // the sections of this chunk and the one beyond each end, from -1
        for (int a = -1; a <= 16; a++)
            bore[a + 1] = boreAt(generator, rail, piece, lot, ys, road, pos, a, lo, hi, y + rise(rail, ns, piece.line(), w0 + a));
        for (int a = 0; a < 16; a++) {
            int w = w0 + a, rise = rise(rail, ns, piece.line(), w), bed = y + rise;
            // (over the lower line's bed and its shoulders, the deck alone)
            boolean span = rise > 0 && under != null && Math.floorMod(alongChunk, PlatMap.Width) == CountryRail.ROW_WE
                    && a >= TRACK - 2 && a <= (under.tracks() == 2 ? TRACK + TWIN + 2 : TRACK + 2);
            if (road)
                level(f, ys, a, lo, hi, y);
            else if (bore[a + 1])
                bore(f, a, w, lo, hi, bed, !bore[a] || !bore[a + 2], rise > 0, span);
            else if (rise > 0)
                bridge(f, a, w, lo, hi, y, bed, span, floor);
            else
                open(f, ys, a, w, lo, hi, y, floor);
            // the rails, on the bed
            for (int t = 0; t < piece.tracks(); t++) {
                int c = TRACK + t * TWIN;
                int[] laid = laid(piece, t);
                if (a < laid[0] || a > laid[1]) {
                    // the end of the line: a rail mod's buffer stop where its pool has one, else an iron block
                    var stop = Railway.bufferStop();
                    f.set(a, c, bed + 1, stop == null ? IRON
                            : withRailShape(stop.getBlockState(), ns ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST));
                    continue;
                }
                // (the rail next to a buffer is a powered one: a cart set down on it rolls away from the buffer)
                boolean powered = powered(rail, ns, piece.line(), w) || laid[0] == 1 && a == 1 || laid[1] == 14 && a == 14;
                if (powered)
                    f.set(a, c, bed, REDSTONE);
                BlockState state = (powered ? Railway.booster() : Railway.track(false)).getBlockState();
                state = withRailShape(state, shape(rail, ns, piece.line(), w));
                if (state.hasProperty(BlockStateProperties.POWERED))
                    state = state.setValue(BlockStateProperties.POWERED, powered);
                f.set(a, c, bed + 1, state);
            }
        }
        if (road && !(ys != null && ys.getMaxHeight() >= y + CLEAR + 1))
            signals(f, lo, hi, y);
        if (lot instanceof RailLot && !piece.station() && rise(rail, ns, piece.line(), w0) == 0 && rise(rail, ns, piece.line(), w0 + 15) == 0)
            hedges(f, lo, hi, y);
        if (piece.station()) {
            int[] at = CountryRail.chunkOf(ns, piece.line(), piece.platmap() * PlatMap.Width);
            String name = me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, at[0], at[1]);
            drawStation(level, chunk, ns, piece.half(), piece.tracks(), y, -1, name, null);
        }
    }

    /** Whether the cross-section at {@code a} of a chunk (or just beyond either end: -1, 16) is under a hill to bore. */
    private static boolean boreAt(CityWorldGenerator generator, CountryRail rail, CountryRail.Piece piece, PlatLot lot,
            AbstractCachedYs ys, boolean road, ChunkPos pos, int a, int lo, int hi, int y) {
        boolean ns = piece.northSouth();
        if (a < 0 || a > 15) {
            int cx = pos.x + (ns ? 0 : a < 0 ? -1 : 1), cz = pos.z + (ns ? a < 0 ? -1 : 1 : 0);
            lot = lotOf(generator, cx, cz);
            road = street(lot);
            ys = lot == null ? null : lot.getCachedYs();
            a = a < 0 ? 15 : 0;
        }
        if (ys == null)
            return false;
        if (road) // a street in a hill is in a tunnel: the line meets it underground
            return ys.getMaxHeight() >= y + BORE_ABOVE;
        for (int c = lo - 1; c <= hi + 1; c++)
            if (ys.getBlockY(ns ? c : a, ns ? a : c) >= y + BORE_ABOVE)
                return true;
        return false;
    }

    private static int top(Frame f, AbstractCachedYs ys, int a, int c, int y) {
        return ys == null ? y : ys.getBlockY(f.northSouth() ? c : a, f.northSouth() ? a : c);
    }

    /** The bed in the open: at grade, cut through a low rise, or carried on a viaduct over water or a hollow. */
    private static void open(Frame f, AbstractCachedYs ys, int a, int w, int lo, int hi, int y, int floor) {
        boolean viaduct = false;
        for (int c = lo; c <= hi; c++) {
            int g = top(f, ys, a, c, y);
            f.clear(a, c, y + 1, Math.max(g, y + CLEAR) + TREE);
            if (!f.solid(a, c, y - 1)) {
                if (g < y - 2 || !f.get(a, c, y - 1).getFluidState().isEmpty()) {
                    viaduct = true;
                    f.set(a, c, y - 1, BRICKS);
                    int m = Math.floorMod(w, PIER_EVERY);
                    if (m == 0) { // a pier, down to the ground or the sea bed
                        for (int yy = y - 2; yy > floor && !f.solid(a, c, yy); yy--)
                            f.set(a, c, yy, BRICKS);
                    } else if (m == 1 || m == PIER_EVERY - 1) // and the spring of an arch either side of it
                        f.set(a, c, y - 2, BRICKS);
                } else
                    for (int yy = y - 1; yy > floor && !f.solid(a, c, yy); yy--)
                        f.set(a, c, yy, STONE);
            }
            f.set(a, c, y, GRAVEL);
        }
        // the shoulders, then the sides of a cutting, one up for each block out
        for (int side = -1; side <= 1; side += 2)
            for (int e = 0;; e++) {
                int c = (side < 0 ? lo - 1 : hi + 1) + side * e;
                if (c < 0 || c > 15)
                    break;
                int g = top(f, ys, a, c, y), to = y + e;
                if (g > to) {
                    BlockState cover = cover(f, a, c, g);
                    f.clear(a, c, to + 1, g + TREE);
                    f.set(a, c, to, cover);
                } else if (e == 0) {
                    f.clear(a, c, y + 1, y + CLEAR + TREE);
                    if (viaduct && !f.solid(a, c, y)) { // the parapet
                        f.set(a, c, y - 1, BRICKS);
                        f.set(a, c, y, BRICKS);
                        f.set(a, c, y + 1, parapet(f.northSouth()));
                    }
                } else
                    break;
            }
    }

    /** What a cutting's new slope is covered with: the ground's own top block, or stone. */
    private static BlockState cover(Frame f, int a, int c, int g) {
        for (int yy = g + 1; yy >= g - 2; yy--) {
            BlockState s = f.get(a, c, yy);
            if (ground(s))
                return s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() ? STONE : s;
        }
        return STONE;
    }

    private static BlockState parapet(boolean northSouth) {
        BlockState wall = Blocks.STONE_BRICK_WALL.defaultBlockState().setValue(WallBlock.UP, false);
        return northSouth ? wall.setValue(WallBlock.NORTH, WallSide.LOW).setValue(WallBlock.SOUTH, WallSide.LOW)
                : wall.setValue(WallBlock.EAST, WallSide.LOW).setValue(WallBlock.WEST, WallSide.LOW);
    }

    /**
     * Through a hill: a lined bore, {@link #CLEAR} high, a lamp in its roof now and then; {@code mouth}: its portal.
     * {@code raised}: the bed is above the streets' level (the way over another line), so its floor is brick;
     * {@code span}: right over the other line's bore, whose roof this floor is, and nothing is put below it.
     */
    private static void bore(Frame f, int a, int w, int lo, int hi, int y, boolean mouth, boolean raised, boolean span) {
        int roof = y + CLEAR + 1;
        for (int c = lo - 1; c <= hi + 1; c++) {
            if (c == lo - 1 || c == hi + 1) {
                for (int yy = span ? y : y - 1; yy <= roof; yy++)
                    f.set(a, c, yy, BRICKS);
                continue;
            }
            if (!span && !f.solid(a, c, y - 1))
                f.set(a, c, y - 1, BRICKS);
            f.set(a, c, y, raised ? BRICKS : GRAVEL);
            f.clear(a, c, y + 1, roof - 1);
            f.set(a, c, roof, c == TRACK && Math.floorMod(w, LAMP_EVERY) == 0 ? LAMP : BRICKS);
            // nothing loose or wet lies on the roof
            BlockState over = f.get(a, c, roof + 1);
            if (!over.getFluidState().isEmpty() || over.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
                f.set(a, c, roof + 1, BRICKS);
        }
        if (mouth) // the portal: a ring of brick round the mouth, one block proud of the lining
            for (int c = Math.max(0, lo - 2); c <= Math.min(15, hi + 2); c++) {
                if (c == lo - 2 || c == hi + 2)
                    for (int yy = y; yy <= roof; yy++)
                        f.set(a, c, yy, BRICKS);
                f.set(a, c, roof + 1, BRICKS);
            }
    }

    // ----------------------------------------------------------------------------------- the level crossing
    // (these two, level and signals, are all of a level crossing: the place to call a crossing drawn from data)

    /**
     * <b>The level crossing, one cross-section of it.</b> Across a street, on the street's own surface: the pavement
     * and anything standing in the way are cut through, and a block that cannot hold a rail (a path, a slab,
     * nothing at all under a bridge) is made one that can.
     */
    private static void level(Frame f, AbstractCachedYs ys, int a, int lo, int hi, int y) {
        for (int c = lo; c <= hi; c++) {
            f.clear(a, c, y + 1, y + CLEAR);
            // (through the rock beside a street's tunnel: nothing loose or wet is left overhead)
            BlockState over = f.get(a, c, y + CLEAR + 1);
            if (!over.getFluidState().isEmpty() || over.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
                f.set(a, c, y + CLEAR + 1, BRICKS);
            BlockState on = f.get(a, c, y);
            if (on.isFaceSturdy(f.level(), f.at(a, c, y), Direction.UP))
                continue;
            boolean nothing = on.isAir() || !on.getFluidState().isEmpty() || on.canBeReplaced();
            if (!f.solid(a, c, y - 1))
                f.set(a, c, y - 1, BRICKS);
            f.set(a, c, y, nothing ? GRAVEL : on.is(Blocks.DIRT_PATH) || on.is(BlockTags.DIRT) ? COARSE : STONE);
        }
    }

    /**
     * <b>The level crossing's furniture</b>, once a street's chunk: a lamp on a post at each corner, on the pavement
     * two blocks clear of the track.
     */
    private static void signals(Frame f, int lo, int hi, int y) {
        for (int a : new int[] { 1, 14 })
            for (int c : new int[] { lo - 2, hi + 2 }) {
                int stand = y + 1;
                while (stand < y + 3 && f.solid(a, c, stand))
                    stand++;
                if (!f.solid(a, c, stand - 1) || !f.get(a, c, stand).isAir())
                    continue;
                f.set(a, c, stand, POST);
                f.set(a, c, stand + 1, POST);
                f.set(a, c, stand + 2, SIGNAL);
            }
    }

    /** A hedge along each side of the line where it runs through flat ground kept for it. */
    private static void hedges(Frame f, int lo, int hi, int y) {
        for (int a = 0; a < 16; a++)
            for (int c : new int[] { 1, 14 })
                if (f.solid(a, c, y) && f.get(a, c, y + 1).canBeReplaced())
                    f.set(a, c, y + 1, HEDGE);
    }

    /**
     * The bridge that takes a north-south line over a west-east one: solid brick up to the bed (the ramps and the
     * abutments), a parapet each side, and over the lower line ({@code span}) the deck alone. Over water or a
     * hollow the brick stands on piers, as a viaduct's.
     */
    private static void bridge(Frame f, int a, int w, int lo, int hi, int y, int bed, boolean span, int floor) {
        for (int c = lo - 1; c <= hi + 1; c++) {
            for (int yy = span ? bed : y - 1; yy <= bed; yy++)
                f.set(a, c, yy, BRICKS);
            if (!span && Math.floorMod(w, PIER_EVERY) == 0)
                for (int yy = y - 2; yy > floor && !f.solid(a, c, yy); yy--)
                    f.set(a, c, yy, BRICKS);
            if (c == lo - 1 || c == hi + 1) {
                f.set(a, c, bed + 1, parapet(f.northSouth()));
                f.clear(a, c, bed + 2, bed + CLEAR + TREE);
            } else
                f.clear(a, c, bed + 1, bed + CLEAR + TREE);
        }
    }

    // ---------------------------------------------------------------------------------------------- the station

    /**
     * <b>The station: the one method to replace when stations become kinds from data.</b> Draws what stands beside
     * the track in one of a station's chunks: a platform against each track (one track: on the low side only), a
     * roof on posts over it, lamps, and the station's name. The track and its buffers are already laid.
     *
     * @param level      the world being made (write within {@code chunk} only)
     * @param chunk      the chunk
     * @param northSouth the line's heading: false, it runs west to east and "across" counts from the north; true,
     *                   north to south and across counts from the west
     * @param half       which of the station's chunks along the line this is, from 0
     * @param tracks     1 or 2: the first at column {@link #TRACK} across the chunk, the second {@link #TWIN} on
     * @param level0     the bed's level: the rails lie on it, a platform's top is one above
     * @param townSide   which side the town's street is reached from: -1, the low end of the line (the street runs
     *                   beside the station's first chunk)
     * @param name       the station's name
     * @param kind       the station kind's id, when there are kinds (null: this plain one)
     */
    public static void drawStation(WorldGenLevel level, ChunkAccess chunk, boolean northSouth, int half, int tracks, int level0,
            int townSide, String name, String kind) {
        ChunkPos pos = chunk.getPos();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), northSouth, new BlockPos.MutableBlockPos());
        int y = level0;
        for (int side = 0; side < tracks; side++) {
            // the platform's rows across the chunk, its edge against the track, its back row, and its roof
            int edge = side == 0 ? TRACK - 1 : TRACK + TWIN + 1, back = side == 0 ? 2 : 14, out = side == 0 ? -1 : 1;
            for (int a = 0; a < 16; a++) {
                for (int c = Math.min(edge, back); c <= Math.max(edge, back); c++) {
                    f.set(a, c, y, BRICKS);
                    f.set(a, c, y + 1, c == edge ? EDGE : PLATFORM);
                    f.clear(a, c, y + 2, y + 5);
                    f.set(a, c, y + 5, ROOF);
                }
                f.set(a, back + out, y + 5, ROOF);
                if (a % 5 == 2) {
                    for (int yy = y + 2; yy <= y + 4; yy++)
                        f.set(a, back, yy, POST);
                    f.set(a, edge + out, y + 4, SIGNAL.setValue(LanternBlock.HANGING, true));
                }
            }
            // the name, on a sign standing on the platform, read from the track
            int a = half == 0 ? 5 : 10, c = back - out;
            sign(f, a, c, y + 2, northSouth ? (side == 0 ? 12 : 4) : (side == 0 ? 0 : 8),
                    me.daddychurchill.CityWorld.Support.PlaceNames.fit(name == null ? "" : name, 15), "Station");
        }
    }

    /** An oak sign standing at a block, turned to {@code rotation} (0 faces south, 4 west, 8 north, 12 east). */
    private static void sign(Frame f, int a, int c, int y, int rotation, String... lines) {
        BlockState state = Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, rotation);
        BlockPos pos = f.at(a, c, y).immutable();
        f.level().setBlock(pos, state, 2);
        if (f.chunk() instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
            return;
        SignBlockEntity sign = new SignBlockEntity(pos, state);
        SignText front = sign.getFrontText(), back = sign.getText(false);
        for (int k = 0; k < lines.length && k < SignText.LINES; k++) {
            Component line = Component.literal(lines[k] == null ? "" : lines[k]);
            front = front.setMessage(k, line);
            back = back.setMessage(k, line);
        }
        sign.frontText = front;
        sign.backText = back;
        f.chunk().setBlockEntity(sign);
    }

    /** As {@code SupportBlocks.withRailShape}: a modded track names its own shape property. */
    private static BlockState withRailShape(BlockState state, RailShape shape) {
        if (state.getBlock() instanceof BaseRailBlock rail) {
            Property<RailShape> p = rail.getShapeProperty();
            return state.hasProperty(p) && p.getPossibleValues().contains(shape) ? state.setValue(p, shape) : state;
        }
        return state;
    }
}
