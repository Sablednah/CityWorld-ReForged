package me.daddychurchill.CityWorld.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkAccess;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.RailLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.Railway;

/**
 * Draws the railways of CityWorld's own land ({@link CountryRail}) into a chunk, after everything else of the chunk
 * is made (its lot, the wild's trees, a structure's pieces): the line is laid over whatever is there.
 *
 * <p>The land's streets are all at one level, so the track is too: in open country and thin districts the bed is the
 * street's own level ({@code streetLevel}) and the rails lie on it, which is what lets a line cross a street on the
 * level; through a built-up district ({@link CountryRail#raised}) it is {@code arches.rise} higher, on a viaduct.
 * Along a line each cross-section is one of:
 * <ul>
 * <li><b>an arch of the viaduct</b> on flat ground kept for the line in a raised district: brick piers two wide
 * every eight blocks, a round-headed arch between them with a vault through the viaduct, a parapet each side of
 * the deck, and a paved footway along its foot ({@link #arch}; what stands in an arch is {@link ArchUnits});</li>
 * <li><b>a girder span</b> where the viaduct crosses a street (or another line on the ground): a plate and its
 * sides, nothing standing in the street, whose surface, kerbs and lamps are left as they are ({@link #span});</li>
 * <li><b>a ramp</b> of brick, a block up in four and powered all the way, in the first two chunks of a district where the line
 * goes up to its viaduct or comes down from it;</li>
 * <li><b>a level crossing</b> in a street's chunk on the ground: the rails on the street's own surface, the
 * pavement cut through, and the barriers, lamps, signs and stop lines of
 * {@link RailCrossingDrawing#levelCrossing};</li>
 * <li><b>a bore</b> where the hill stands {@link #BORE_ABOVE} or more over the bed: lined in stone brick, lit;</li>
 * <li><b>open</b> everywhere else: a gravel bed at grade, in a cutting with sloped sides through a low rise, on a
 * stone-brick viaduct with piers over water or a hollow;</li>
 * <li><b>the bridge</b> by which a north-south line goes over a west-east one: brick ramps of a block in three, powered
 * all the way up, and a deck over the lower line's bed.</li>
 * </ul>
 * Track is the subway's kit ({@link Railway}: vanilla rails, or a rail mod's where its pools hold one), a powered
 * rail on a redstone block every {@code poweredEvery} rails and either side of each street.
 *
 * <p>A station's platforms are {@link #drawStation}, one method, for a station kind to replace.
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
    /** How far over the bed what grows is looked for and cut: the height of the tallest tree (a giant jungle tree or spruce). */
    private static final int GROWTH = 48;
    private static final int PIER_EVERY = 8, LAMP_EVERY = 8;
    /** How far a north-south line's bed rises to cross a west-east line, and how far each side of the middle of the
     *  crossing's chunk it stays level before it starts down (one in two). */
    public static final int BRIDGE_RISE = 5, BRIDGE_HALF = 7;
    /** A ramp of the bridge climbs a block in this many: its whole chunk for its {@link #BRIDGE_RISE}. */
    public static final int BRIDGE_STEP = 16 / BRIDGE_RISE;

    /** A viaduct's bays along the line: a pier two wide (the last block of one bay and the first of the next) and an
     *  arch six wide. Two bays a chunk, so a chunk's seams fall in the middle of a pier. */
    public static final int BAY = 8;
    /** The viaduct's faces across its chunk: the arches' fronts (the footway's side) and their backs. Its deck is
     *  this wide whether the line has one track or two. */
    public static final int FRONT = TRACK - 2, BACK = TRACK + TWIN + 2;
    /** The footway along the viaduct's foot: these columns across the chunk, on the front's side. */
    public static final int WALK_FROM = 1, WALK_TO = FRONT - 1;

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

        /** The compass direction of a step along the line ({@code sign} 1: east, or south) or back along it (-1). */
        Direction along(int sign) {
            return northSouth ? (sign > 0 ? Direction.SOUTH : Direction.NORTH) : (sign > 0 ? Direction.EAST : Direction.WEST);
        }

        /** The compass direction of a step across the line: toward higher columns (1: south, or east) or lower. */
        Direction across(int sign) {
            return northSouth ? (sign > 0 ? Direction.EAST : Direction.WEST) : (sign > 0 ? Direction.SOUTH : Direction.NORTH);
        }

        /** Takes what grows (leaves, logs, vines) out of these blocks and leaves everything else. */
        void prune(int a, int c, int from, int to) {
            for (int y = from; y <= to; y++) {
                BlockState s = level.getBlockState(at(a, c, y));
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.VINE))
                    level.setBlock(cursor, AIR, 2);
            }
        }
    }

    /**
     * What a viaduct is built of along one stretch of a line: the brick of its piers, arches and parapets (one block
     * of {@code #cityworld:rail/viaduct_brick}, with the stairs, wall and slab of the same name), the plate of its
     * girder spans ({@code #cityworld:rail/viaduct_girder}) and the paving of its footway
     * ({@code #cityworld:rail/arch_footway}). One choice for a whole run of raised districts, by the seed.
     */
    public record Kit(BlockState brick, BlockState stairs, BlockState wall, BlockState slab, BlockState girder, BlockState paving) {

        BlockState parapet(boolean northSouth) {
            BlockState state = wall;
            if (!(state.getBlock() instanceof WallBlock))
                return along(state, northSouth); // a district's fence in place of the wall
            state = state.setValue(WallBlock.UP, false);
            return northSouth ? state.setValue(WallBlock.NORTH_WALL, WallSide.LOW).setValue(WallBlock.SOUTH_WALL, WallSide.LOW)
                    : state.setValue(WallBlock.EAST_WALL, WallSide.LOW).setValue(WallBlock.WEST_WALL, WallSide.LOW);
        }

        /** The brick's stairs upside down, its full side toward {@code back}: the shoulder of an arch. */
        BlockState shoulder(Direction back) {
            if (!(stairs.getBlock() instanceof StairBlock))
                return stairs;
            return stairs.setValue(StairBlock.FACING, back).setValue(StairBlock.HALF, Half.TOP);
        }
    }

    private static final Kit STONE_KIT = new Kit(BRICKS, Blocks.STONE_BRICK_STAIRS.defaultBlockState(),
            Blocks.STONE_BRICK_WALL.defaultBlockState(), Blocks.STONE_BRICK_SLAB.defaultBlockState(),
            Blocks.GRAY_CONCRETE.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState());

    /** A block of the same name with another ending ({@code bricks} to {@code brick_stairs}), or the fallback. */
    private static BlockState variant(BlockState base, String ending, BlockState fallback) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(base.getBlock());
        String path = id.getPath();
        for (String stem : new String[] { path, path.endsWith("s") ? path.substring(0, path.length() - 1) : null,
                path.endsWith("_block") ? path.substring(0, path.length() - 6) : null,
                path.endsWith("_planks") ? path.substring(0, path.length() - 7) : null }) {
            if (stem == null)
                continue;
            var found = me.daddychurchill.CityWorld.compat.Material.of(id.getNamespace() + ":" + stem + ending);
            if (found != null && found.getBlock() != null && found.getBlock() != Blocks.AIR)
                return found.getBlockState();
        }
        return fallback;
    }

    private static BlockState oneOf(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag, long roll, BlockState fallback) {
        var pool = MaterialTags.resolve(tag);
        return pool.isEmpty() ? fallback : pool.get((int) Math.floorMod(roll, (long) pool.size())).getBlockState();
    }

    /**
     * The kit of the viaduct at block {@code w} along a line: chosen for the run of raised districts it belongs to
     * (the pools are read with the look and the district of the chunk being drawn, so a pack may give a district or
     * a look a brick of its own).
     */
    public static Kit kit(CountryRail rail, boolean northSouth, int line, int w) {
        int p = Math.floorDiv(w >> 4, PlatMap.Width);
        if (!rail.raised(northSouth, line, p) && rail.raised(northSouth, line, p - 1))
            p--; // a ramp down out of the district before: that viaduct's brick
        long roll = rail.roll(northSouth, line, rail.runStart(northSouth, line, p), 0x6b6974);
        BlockState brick = oneOf(MaterialTags.RAIL_VIADUCT_BRICK, roll, Blocks.BRICKS.defaultBlockState());
        return new Kit(brick, variant(brick, "_stairs", Blocks.BRICK_STAIRS.defaultBlockState()),
                variant(brick, "_wall", Blocks.BRICK_WALL.defaultBlockState()),
                variant(brick, "_slab", Blocks.BRICK_SLAB.defaultBlockState()),
                oneOf(MaterialTags.RAIL_VIADUCT_GIRDER, roll >>> 8, Blocks.GRAY_CONCRETE.defaultBlockState()),
                oneOf(MaterialTags.RAIL_ARCH_FOOTWAY, roll >>> 16, Blocks.SMOOTH_STONE.defaultBlockState()));
    }

    private static boolean ground(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS);
    }

    /**
     * Draws what the lines hold of this chunk (nothing where no built line passes), and keeps the way clear in the
     * chunks beside this one: a tree this chunk has just grown may hang over a neighbour's track.
     */
    public static void draw(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk) {
        me.daddychurchill.CityWorld.Support.WorldText.writing(generator.text()); // the signs below are written in this world's language
        ChunkPos pos = chunk.getPos();
        CountryRail.Piece westEast = rail.pieceOn(false, pos.x, pos.z), northSouth = rail.pieceOn(true, pos.x, pos.z);
        try {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0)
                        for (int axis = 0; axis < 2; axis++) {
                            CountryRail.Piece beside = rail.pieceOn(axis == 1, pos.x + dx, pos.z + dz);
                            if (beside != null)
                                trim(rail, generator, level, pos, pos.x + dx, pos.z + dz, beside);
                        }
        } catch (RuntimeException e) {
            generator.reportException("CountryRailDrawing.trim FAILED", e);
        }
        boolean[] stationHere = { stationChunk(rail, false, pos.x, pos.z), stationChunk(rail, true, pos.x, pos.z) };
        if (westEast == null && northSouth == null && !stationHere[0] && !stationHere[1])
            return;
        // (the zone, the look and the district of this chunk's platmap on the thread, as while its lot was drawn:
        // the pools the viaduct and its units draw from are read by them)
        PlatMap platmap = generator.getPlatMap(pos.x, pos.z);
        CityWorldGenerator.Dealt zone = CityWorldGenerator.enterZone(generator.kindAt(platmap.originX, platmap.originZ));
        String look = MaterialTags.enterLook(generator);
        String district = Palettes.enterDistrict(Palettes.districtOf(platmap));
        try {
            // the west-east line first: where the two meet, the other goes over what it clears or under what it lays
            if (westEast != null)
                drawPiece(rail, generator, level, chunk, westEast, null, null);
            if (northSouth != null)
                drawPiece(rail, generator, level, chunk, northSouth, westEast, null);
            // what this chunk's own trees left over the line (a station's chunk is cleared as it is laid)
            if (westEast != null && !westEast.station())
                trim(rail, generator, level, pos, pos.x, pos.z, westEast);
            if (northSouth != null && !northSouth.station())
                trim(rail, generator, level, pos, pos.x, pos.z, northSouth);
            // a station by kind: its share of this chunk, over the line's own and over the lot beside it
            for (int axis = 0; axis < 2; axis++)
                if (stationHere[axis]) {
                    boolean ns = axis == 1;
                    int line = Math.floorDiv(ns ? pos.x : pos.z, PlatMap.Width), p = Math.floorDiv(ns ? pos.z : pos.x, PlatMap.Width);
                    StationDrawing.Plan plan = stationPlan(rail, generator, ns, line, p);
                    if (plan == null)
                        continue;
                    if ((ns ? northSouth : westEast) == null)
                        square(rail, generator, level, chunk, ns, line, p, plan);
                    else
                        landing(rail, generator, level, chunk, ns, line, p, plan);
                    plan.fill(chunk, false, generator.streetLevel); // (the ground here is the street's: never the heightmap's word)
                    plan.sweep(generator, level, chunk, false);
                }
            // (8.2) what the years have left of it all, where the roads or the buildings are in ruins
            RailRuin ruin = RailRuin.at(generator, pos.x, pos.z);
            if (ruin != null)
                for (CountryRail.Piece piece : new CountryRail.Piece[] { westEast, northSouth })
                    if (piece != null)
                        wear(rail, generator, level, chunk, piece, ruin, CountryTrack.kitsOf(rail, generator, piece, null));
            // last, a train mod's track (the line, its stations and its crossings are drawn without its rails); from a
            // station's side chunks too, whose sweep lays the station's own platform edge again in the chunks beside
            for (int axis = 0; axis < 2; axis++) {
                CountryRail.Piece piece = axis == 1 ? northSouth : westEast;
                if (piece == null && stationHere[axis])
                    piece = rail.pieceOn(axis == 1, pos.x + axis, pos.z + 1 - axis);
                if (piece == null)
                    continue;
                me.daddychurchill.CityWorld.integration.StraightTrack[] tracks = new me.daddychurchill.CityWorld.integration.StraightTrack[2];
                me.daddychurchill.CityWorld.integration.TrackKit[] kits = CountryTrack.kitsOf(rail, generator, piece, tracks);
                for (int t = 0; t < 2; t++)
                    if (kits[t] != null)
                        kits[t].drawStraight(generator, level, chunk, tracks[t]);
            }
            // the train mods at a station, over whatever station was drawn
            if (westEast != null && westEast.station())
                trainMods(rail, generator, level, chunk, westEast);
            if (northSouth != null && northSouth.station())
                trainMods(rail, generator, level, chunk, northSouth);
        } catch (RuntimeException e) {
            generator.reportException("CountryRailDrawing.draw FAILED", e);
        } finally {
            MaterialTags.exitLook(look);
            Palettes.exitDistrict(district);
            CityWorldGenerator.exitZone(zone);
        }
    }

    // ------------------------------------------------------------------------------------------ stations by kind

    /** How long a station's platforms are: its two chunks, less a block at each end (the foot of its stairs). */
    public static final int PLATFORM_LENGTH = 30;
    /** Where along its platform a station's doors are. */
    private static final int DOORS = 19;
    private static final Object NO_STATION = new Object();

    /** Whether a chunk is one of the four a station of a line of this axis may stand in: the line's two and the two beside. */
    static boolean stationChunk(CountryRail rail, boolean ns, int chunkX, int chunkZ) {
        int lx = Math.floorMod(chunkX, PlatMap.Width), lz = Math.floorMod(chunkZ, PlatMap.Width);
        int across = ns ? lx : lz, along = ns ? lz : lx;
        int row = ns ? CountryRail.COL_NS : CountryRail.ROW_WE, first = ns ? CountryRail.STATION_NS : CountryRail.STATION_WE;
        if (across != row && across != row - 1 || along < first || along > first + 1)
            return false;
        CountryRail.Piece piece = rail.pieceOn(ns, ns ? chunkX - lx + row : chunkX, ns ? chunkZ : chunkZ - lz + row);
        return piece != null && piece.station();
    }

    /**
     * The station of a line in a district, laid out by its kind ({@link StationKinds}, the same files as a station on
     * vanilla land), or null: no station there, or no kind fits (the plain platform is built). Asked only while one
     * of its four chunks is drawn, all of them in the one district, whose plan is read: whether the two lots beside the
     * platform were taken for it ({@link CountryRail#claim}; if not, no building), and whether the district has a
     * subway station (then the station is dealt as a great city's is).
     */
    static StationDrawing.Plan stationPlan(CountryRail rail, CityWorldGenerator generator, boolean ns, int line, int p) {
        long key = CountryRail.stationKey(ns, line, p);
        Object got = rail.stationPlans.get(key);
        if (got == null) {
            StationDrawing.Plan made = layStation(rail, generator, ns, line, p);
            got = made == null ? NO_STATION : made;
            Object was = rail.stationPlans.putIfAbsent(key, got);
            if (was != null)
                got = was;
        }
        return got instanceof StationDrawing.Plan plan ? plan : null;
    }

    /** Whether the district of a station has a subway station of its own. */
    public static boolean subwayAt(PlatMap platmap) {
        return platmap.subwayStation != null && platmap.getLot(platmap.subwayStation[0],
                platmap.subwayStation[1]) instanceof me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot;
    }

    /** A district's subway station counts as the railway station's own when its hall is within this many chunks of the forecourt. */
    public static final int SUBWAY_NEAR = 3;

    /**
     * How far a district's subway station is from the lots beside its railway station, in chunks (0: it is one of
     * them), or -1: the district has none. {@code lx, lz}: the station's first chunk in the district.
     */
    public static int subwayDistance(PlatMap platmap, boolean ns, int lx, int lz) {
        if (!subwayAt(platmap))
            return -1;
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < 2; i++)
            best = Math.min(best, Math.abs(platmap.subwayStation[0] - (ns ? lx - 1 : lx + i))
                    + Math.abs(platmap.subwayStation[1] - (ns ? lz + i : lz - 1)));
        return best;
    }

    private static StationDrawing.Plan layStation(CountryRail rail, CityWorldGenerator generator, boolean ns, int line, int p) {
        int first = p * PlatMap.Width + (ns ? CountryRail.STATION_NS : CountryRail.STATION_WE);
        int[] at = CountryRail.chunkOf(ns, line, first);
        CountryRail.Piece piece = rail.pieceOn(ns, at[0], at[1]);
        if (piece == null || !piece.station())
            return null;
        PlatMap platmap = generator.getPlatMap(at[0], at[1]);
        int lx = at[0] - platmap.originX, lz = at[1] - platmap.originZ;
        boolean taken = true;
        for (int i = 0; i < 2; i++)
            taken &= platmap.getLot(ns ? lx - 1 : lx + i, ns ? lz + i : lz - 1) instanceof RailLot
                    && platmap.getLot(ns ? lx : lx + i, ns ? lz + i : lz) instanceof RailLot;
        int rise = rail.base(ns, line, first * 16);
        if (rise != rail.base(ns, line, first * 16 + 31))
            return null;
        int twin = piece.tracks() > 1 ? -TWIN : 0;
        boolean[] deck = null;
        if (rise > 0) {
            deck = new boolean[PLATFORM_LENGTH];
            java.util.Arrays.fill(deck, true);
        }
        String name = me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, at[0], at[1]);
        // (move 0 east, 1 south, 2 west, 3 north: a west-east line's town side is its north, a north-south line's its west)
        StationDrawing.Place place = ns
                ? new StationDrawing.Place(at[0] * 16 + TRACK, at[1] * 16 + 1, 1, 2, twin, generator.streetLevel + rise, PLATFORM_LENGTH, deck,
                        false, 0, name, "")
                : new StationDrawing.Place(at[0] * 16 + 1, at[1] * 16 + TRACK, 0, 3, twin, generator.streetLevel + rise, PLATFORM_LENGTH, deck,
                        false, 0, name, "");
        // (a station with the district's subway beside it is the interchange: dealt as a great city's station is)
        int subway = subwayDistance(platmap, ns, lx, lz);
        // its kind by the size of its town: a district for every three of the nine platmaps round it that are town (so
        // 2 to 4: a halt, a town's station, a city's), and a city's where the subway is near enough to walk to
        int size = ns ? rail.townSize(line, p) : rail.townSize(p, line);
        int districts = Math.max(2, Math.min(4, 2 + (size - 1) / 3));
        // (a station joined to its subway keeps the kind of its town: the join is what it has; one that is only near a
        // subway is the grander kind instead)
        boolean grander = subway >= 0 && subway <= SUBWAY_NEAR && !CountryRail.joined(platmap, ns);
        StationKinds.Station kind = StationKinds.at(generator, grander ? 4 : districts, piece.tracks(), false,
                place.x(), place.z());
        if (kind == null)
            return null;
        // one building with the subway's hall, where they are joined and dealt so: a west-east line's building stands
        // against the hall, which is the next lot along (a north-south line's hall is the building: wingOf)
        boolean wing = !ns && taken && CountryRail.joined(platmap, ns) && rail.oneBuilding(ns, line, p);
        // behind the platform: the two rows left of the line's own chunk and, where it was taken, the lot beside it
        return StationDrawing.plan(generator.getWorldSeed(), kind, place, DOORS, taken ? 18 : 2, taken, rise, wing,
                me.daddychurchill.CityWorld.Support.BuildingSigns.railwayNamed(generator, place),
                RailRuin.at(generator, at[0], at[1]));
    }

    /**
     * A subway's ticket hall that is one building with a railway station.
     *
     * @param kind       the station's kind: the hall is built of its walls, trim, windows and roof
     * @param northSouth the line's heading
     * @param depth      how deep the station's own building is where it stands against the hall's west side with a
     *                   doorway through (a west-east line's); 0: the station has no building but this hall
     * @param name       the railway station's name
     */
    public record Wing(StationKinds.Station kind, boolean northSouth, int depth, String name) {
    }

    /**
     * The railway station a subway's ticket hall in this chunk of a district is one building with, or null: no
     * railway, the hall was not planned beside a station ({@link CountryRail#joined}), the seed deals this one as two
     * buildings ({@code oneBuilding}), or the station has no kind. Reads the district's plan: for drawing only.
     */
    public static Wing wingOf(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
        CountryRail rail = generator.countryRail;
        if (rail == null)
            return null;
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            int[] cell = CountryRail.joinCell(ns);
            if (cell[0] != platX || cell[1] != platZ || !CountryRail.joined(platmap, ns))
                continue;
            int line = Math.floorDiv(ns ? platmap.originX : platmap.originZ, PlatMap.Width);
            int p = Math.floorDiv(ns ? platmap.originZ : platmap.originX, PlatMap.Width);
            if (!rail.lineAt(ns, line) || !rail.oneBuilding(ns, line, p))
                continue;
            StationDrawing.Plan plan = stationPlan(rail, generator, ns, line, p);
            if (plan == null)
                continue;
            return new Wing(plan.kind, ns, plan.wing() ? plan.kind.kind().building().depth() : 0, plan.place.name());
        }
        return null;
    }

    /** The lot beside a station: a paved square round its building and forecourt, from the line to the street. */
    private static void square(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk, boolean ns,
            int line, int p, StationDrawing.Plan plan) {
        PlatMap platmap = generator.getPlatMap(chunk.getPos().x, chunk.getPos().z);
        if (!(platmap.getLot(chunk.getPos().x - platmap.originX, chunk.getPos().z - platmap.originZ) instanceof RailLot))
            return;
        Frame f = new Frame(level, chunk, chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        int y = generator.streetLevel;
        Kit kit = kit(rail, ns, line, (p * PlatMap.Width + (ns ? CountryRail.STATION_NS : CountryRail.STATION_WE)) * 16);
        for (int a = 0; a < 16; a++)
            for (int c = 0; c < 16; c++) {
                if (plan.owns(ns ? f.minX() + c : f.minX() + a, ns ? f.minZ() + a : f.minZ() + c))
                    continue;
                f.set(a, c, y + 1, kit.paving());
                f.clear(a, c, y + 2, y + CLEAR + TREE);
            }
        // the way to the district's subway station, on a board at the street's edge of the square
        if (subwayAt(platmap) && !CountryRail.joined(platmap, ns) && platmap.getLot(platmap.subwayStation[0],
                platmap.subwayStation[1]) instanceof me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot subway) {
            int a = 8, c = 1;
            int bx = ns ? f.minX() + c : f.minX() + a, bz = ns ? f.minZ() + a : f.minZ() + c;
            if (!plan.owns(bx, bz)) {
                int dx = (platmap.originX + platmap.subwayStation[0]) * 16 + 8 - bx, dz = (platmap.originZ + platmap.subwayStation[1]) * 16 + 8 - bz;
                String way = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
                sign(f, a, c, y + 2, ns ? 4 : 8, "Subway", me.daddychurchill.CityWorld.Support.PlaceNames.fit(subway.stationName(generator), 15),
                        (Math.abs(dx) + Math.abs(dz)) + " blocks", way);
            }
        }
    }

    /** In a station's own chunks: the ground at the foot of the far platform's stair paved, as the footway is. */
    private static void landing(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk, boolean ns,
            int line, int p, StationDrawing.Plan plan) {
        int w0 = (ns ? chunk.getPos().z : chunk.getPos().x) * 16;
        if (rail.base(ns, line, w0) == 0)
            return;
        Frame f = new Frame(level, chunk, chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        int y = generator.streetLevel;
        Kit kit = kit(rail, ns, line, w0);
        for (int a = 0; a < 16; a++)
            for (int c = 0; c < 16; c++)
                if (c < WALK_FROM || c > BACK) {
                    // (under the far platform and its stair too: the stair's foot is this paving)
                    if (!f.solid(a, c, y + 1) || !plan.owns(ns ? f.minX() + c : f.minX() + a, ns ? f.minZ() + a : f.minZ() + c))
                        f.set(a, c, y + 1, kit.paving());
                    if (!plan.owns(ns ? f.minX() + c : f.minX() + a, ns ? f.minZ() + a : f.minZ() + c))
                        f.clear(a, c, y + 2, y + 4);
                }
    }

    /**
     * With the lot: what a {@code RailLot} builds as it is decorated, which is its stretch of viaduct on flat ground
     * (the arches, what stands in them, the deck, the rails). Everything else of a line is laid over the finished
     * chunk by {@link #draw}, which for such a chunk only makes the deck and the track good again.
     */
    public static void drawLot(CountryRail rail, CityWorldGenerator generator, me.daddychurchill.CityWorld.Support.RealBlocks real) {
        if (!(real.getServerLevel() instanceof WorldGenLevel level))
            return;
        me.daddychurchill.CityWorld.Support.WorldText.writing(generator.text());
        ChunkAccess chunk = level.getChunk(real.sectionX, real.sectionZ);
        CountryRail.Piece westEast = rail.pieceOn(false, real.sectionX, real.sectionZ),
                northSouth = rail.pieceOn(true, real.sectionX, real.sectionZ);
        try {
            if (westEast != null)
                drawPiece(rail, generator, level, chunk, westEast, null, real);
            if (northSouth != null)
                drawPiece(rail, generator, level, chunk, northSouth, westEast, real);
        } catch (RuntimeException e) {
            generator.reportException("CountryRailDrawing.drawLot FAILED", e);
        }
    }

    /**
     * Takes what grows (a tree's leaves, its trunk, vines) out of a line's envelope in one of its chunks: every
     * column of the line's strip (the viaduct's width), from the rails up as high as the tallest tree, as far
     * as the sky is open over the column (it stops under the first thing built: a bore's lining, another line's
     * deck, a lamp; in a station's own chunks it keeps to the track and its four blocks of air, as it always did).
     * Called at the end of a chunk's decoration for the chunk itself and for each line chunk beside it, so a tree that
     * any of them planted across the line is cut whichever is made last; and where anything was cut, the leaves that
     * are left with no trunk are taken too ({@link #unhang}).
     *
     * @param centre the chunk being made: the world is read and written no further than the chunks round it
     */
    private static void trim(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkPos centre, int chunkX,
            int chunkZ, CountryRail.Piece piece) {
        boolean ns = piece.northSouth(), station = piece.station();
        RailRuin years = station ? null : RailRuin.at(generator, chunkX, chunkZ);
        if (years != null && years.overgrown())
            return; // (8.2: nobody has cut them back, and nothing has gone by)
        Frame f = new Frame(level, null, chunkX << 4, chunkZ << 4, ns, new BlockPos.MutableBlockPos());
        int track0 = TRACK - 1, track1 = piece.tracks() == 2 ? TRACK + TWIN + 1 : TRACK + 1;
        int lo = station ? track0 : FRONT, hi = station ? track1 : BACK, w0 = (ns ? chunkZ : chunkX) << 4;
        int cut = 0, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        for (int a = 0; a < 16; a++) {
            int bed = generator.streetLevel + rise(rail, ns, piece.line(), w0 + a), top = bed + (station ? CLEAR : GROWTH);
            lowest = Math.min(lowest, bed);
            highest = Math.max(highest, bed + CLEAR);
            int sky = (level.getMaxBuildHeight() - 1) - 1;
            for (int c = lo; c <= hi; c++)
                // (past the tallest tree's height from the bed only while there is still tree: one on the side of a
                // cutting stands higher than the line does, and its top is not left in the air)
                for (int yy = bed + 1, bare = 0; yy <= sky && (yy <= top || !station && bare < LEAF_REACH + 2); yy++, bare++) {
                    BlockState s = f.get(a, c, yy);
                    if (grows(s)) {
                        f.set(a, c, yy, AIR);
                        cut++;
                        bare = 0;
                        highest = Math.max(highest, yy);
                    // (the first block over the bed is the line's own or a street's: a rail, a parapet, a pavement. A
                    // whole block over that is a roof: a hill over a bore, a bridge's deck, and nothing above a roof is
                    // the line's to cut. A post, a fence, a lamp or a sign is no roof: what hangs over it is cut)
                    } else if (!station && yy > bed + 1 && s.canOcclude()
                            && s.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
                        break;
                }
        }
        // (the chunk being made: its own trees were cut as the line was laid, whatever was counted here)
        if (cut > 0 || !station && centre.x == chunkX && centre.z == chunkZ)
            unhang(level, centre, f, lo, hi, lowest, Math.max(highest, lowest + CLEAR + TREE));
    }

    /** Whether a block is part of something growing wild: a tree's leaves (not a hedge's, which are set to stay), its trunk, roots or vines, a giant mushroom. */
    static boolean grows(BlockState s) {
        if (s.isAir())
            return false;
        if (s.is(BlockTags.LEAVES))
            return !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT));
        if (s.is(BlockTags.LOGS)) // (a stripped log is somebody's post or a platform's edge, never a tree)
            return !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("stripped_");
        return s.is(Blocks.VINE) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || s.is(Blocks.RED_MUSHROOM_BLOCK);
    }

    /** How far from its trunk a leaf lives (vanilla's rule), and so how far round a cut the leaves are looked at. */
    private static final int LEAF_REACH = 6;

    /**
     * After a cut: takes the leaves round a line chunk's envelope that no trunk holds any more (none within
     * {@link #LEAF_REACH} steps through leaves, which is when the game itself would let them fall, in its own time).
     * Leaves set to stay (a hedge, a planter) are left. Only what can be judged is touched: a leaf near the edge of
     * what this chunk's making may read is left for the chunk on that side, whose own making comes here again.
     */
    private static void unhang(WorldGenLevel level, ChunkPos centre, Frame f, int lo, int hi, int lowest, int highest) {
        boolean ns = f.northSouth();
        unhang(level, centre, f.minX() + (ns ? lo : 0), f.minX() + (ns ? hi : 15), f.minZ() + (ns ? 0 : lo),
                f.minZ() + (ns ? 15 : hi), lowest, highest);
    }

    /**
     * The same round any box that was cut in (a vanilla-land line's bed: {@link RailwayDrawing#sweep}): the leaves
     * within {@link #LEAF_REACH} of the box, from {@code lowest - LEAF_REACH} to {@code highest + LEAF_REACH + 2}.
     */
    static void unhang(WorldGenLevel level, ChunkPos centre, int cutX0, int cutX1, int cutZ0, int cutZ1, int lowest, int highest) {
        int readX0 = (centre.x - 1) << 4, readX1 = ((centre.x + 2) << 4) - 1, readZ0 = (centre.z - 1) << 4, readZ1 = ((centre.z + 2) << 4) - 1;
        int margin = LEAF_REACH + 1;
        // the leaves that may go: round the envelope, and far enough inside what may be read to see all their trunks
        int x0 = Math.max(readX0 + margin, cutX0 - LEAF_REACH), x1 = Math.min(readX1 - margin, cutX1 + LEAF_REACH);
        int z0 = Math.max(readZ0 + margin, cutZ0 - LEAF_REACH), z1 = Math.min(readZ1 - margin, cutZ1 + LEAF_REACH);
        int y0 = Math.max(level.getMinBuildHeight() + 1, lowest - LEAF_REACH), y1 = Math.min((level.getMaxBuildHeight() - 1) - 1, highest + LEAF_REACH + 2);
        if (x0 > x1 || z0 > z1)
            return;
        java.util.HashMap<Long, Integer> reach = new java.util.HashMap<>();
        java.util.HashSet<Long> leaves = new java.util.HashSet<>();
        java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<>();
        // (a giant mushroom's cap is held by its stem as leaves are by a trunk, but its skirt touches the rest of it
        // only at a corner: a cap is followed through corners too, and only a stem holds one)
        java.util.HashSet<Long> caps = new java.util.HashSet<>();
        java.util.ArrayDeque<Long> stems = new java.util.ArrayDeque<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0 - margin; x <= x1 + margin; x++)
            for (int z = z0 - margin; z <= z1 + margin; z++)
                for (int y = y0 - margin; y <= y1 + margin; y++) {
                    BlockState s = level.getBlockState(at.set(x, y, z));
                    if (s.isAir())
                        continue;
                    // (a giant mushroom is a tree here: its stem the trunk, its cap the leaves. Owner, 2026-12-20:
                    // "we need excess leaf trimming for mushrooms too", a cap left in the air beside a cut stem)
                    if (s.is(BlockTags.LOGS) || s.is(Blocks.MANGROVE_ROOTS)) {
                        reach.put(at.asLong(), 0);
                        queue.add(at.asLong());
                    } else if (s.is(Blocks.MUSHROOM_STEM)) {
                        reach.put(at.asLong(), 0);
                        stems.add(at.asLong());
                    } else if (s.is(BlockTags.LEAVES) && !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)))
                        leaves.add(at.asLong());
                    else if (s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK)) {
                        leaves.add(at.asLong());
                        caps.add(at.asLong());
                    }
                }
        if (leaves.isEmpty()) {
            dropLoose(level, at, x0, x1, z0, z1, y0, y1);
            return;
        }
        while (!queue.isEmpty()) {
            long p = queue.poll();
            int d = reach.get(p);
            if (d >= LEAF_REACH)
                continue;
            for (Direction dir : Direction.values()) {
                long n = BlockPos.offset(p, dir);
                if (leaves.contains(n) && !caps.contains(n) && !reach.containsKey(n)) {
                    reach.put(n, d + 1);
                    queue.add(n);
                }
            }
        }
        while (!stems.isEmpty()) {
            long p = stems.poll();
            int d = reach.get(p);
            if (d >= LEAF_REACH)
                continue;
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        long n = BlockPos.offset(p, dx, dy, dz);
                        if (caps.contains(n) && !reach.containsKey(n)) {
                            reach.put(n, d + 1);
                            stems.add(n);
                        }
                    }
        }
        for (long p : leaves) {
            if (reach.containsKey(p))
                continue;
            at.set(p);
            if (at.getX() < x0 || at.getX() > x1 || at.getZ() < z0 || at.getZ() > z1 || at.getY() < y0 || at.getY() > y1)
                continue;
            level.setBlock(at, AIR, 2);
            // (and the vines that hung from it)
            for (int below = 1; below <= 8 && level.getBlockState(at.move(Direction.DOWN)).is(Blocks.VINE); below++)
                level.setBlock(at, AIR, 2);
        }
        dropLoose(level, at, x0, x1, z0, z1, y0, y1);
    }

    /**
     * What a tree carried and that nothing holds now its tree is cut: a moss carpet or snow over air (a mangrove's
     * roots and leaves carry moss), a mangrove propagule hanging from nothing. Owner, 2026-12-22: "some mangrove
     * remnants above track" (a carpet and a propagule in the air over a line in a swamp, its tree gone).
     */
    private static void dropLoose(WorldGenLevel level, BlockPos.MutableBlockPos at, int x0, int x1, int z0, int z1, int y0, int y1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = y1; y >= y0; y--) {
                    BlockState s = level.getBlockState(at.set(x, y, z));
                    if (s.isAir())
                        continue;
                    boolean loose;
                    if (s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SNOW))
                        loose = level.getBlockState(at.set(x, y - 1, z)).isAir();
                    else if (s.is(Blocks.MANGROVE_PROPAGULE) && s.getValue(net.minecraft.world.level.block.MangrovePropaguleBlock.HANGING))
                        loose = !level.getBlockState(at.set(x, y + 1, z)).is(BlockTags.LEAVES);
                    else
                        continue;
                    if (loose)
                        level.setBlock(at.set(x, y, z), AIR, 2);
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
     * How far the bed of a line stands over the streets' level at block {@code w} along it: {@link CountryRail#base}
     * (the ground, the viaduct, or the ramp between them), and for a north-south line where it meets a west-east one
     * at its own height the hump that takes it over (level across that line's chunk, then down the whole length of the
     * chunk either side of it, a block in every {@link #BRIDGE_STEP}).
     */
    public static int rise(CountryRail rail, boolean northSouth, int line, int w) {
        int base = rail.base(northSouth, line, w);
        if (!northSouth)
            return base;
        int chunk = w >> 4, local = Math.floorMod(chunk, PlatMap.Width);
        if (local < CountryRail.ROW_WE - 1 || local > CountryRail.ROW_WE + 1)
            return base;
        int crossing = chunk - local + CountryRail.ROW_WE;
        if (rail.meeting(line, Math.floorDiv(crossing, PlatMap.Width)) != CountryRail.Meeting.HUMP)
            return base;
        int d = w < crossing * 16 + 8 ? crossing * 16 + 7 - w : w - (crossing * 16 + 8); // 0..7 within the crossing's chunk
        int over = d - BRIDGE_HALF;
        // (over 1..16 is the ramp's own chunk: the first climb is at its far edge, the top three blocks short of the bridge)
        return base + (over <= 0 ? BRIDGE_RISE : Math.max(0, Math.min(BRIDGE_RISE, (16 + BRIDGE_STEP - 1 - over) / BRIDGE_STEP)));
    }

    /** Whether the rail at block {@code w} along a line is a powered one. */
    public static boolean powered(CountryRail rail, boolean northSouth, int line, int w) {
        int chunk = w >> 4, a = w & 15;
        // on a ramp every rail is, and the level one at each end of it: a cart climbs either way
        int rise = rise(rail, northSouth, line, w);
        if (rise != rise(rail, northSouth, line, w - 1) || rise != rise(rail, northSouth, line, w + 1)
                || rise != rise(rail, northSouth, line, w - 2) || rise != rise(rail, northSouth, line, w + 2))
            return true;
        // never in a street's chunk on the ground (a redstone block in the road), so one either side of it instead
        if (rise == 0 && Math.floorMod(chunk, 5) == 2)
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

    /**
     * @param lotStage the lot's own blocks while its lot is being decorated (only a stretch of arches is drawn
     *                 then); null when the line is laid over the finished chunk
     */
    private static void drawPiece(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk,
            CountryRail.Piece piece, CountryRail.Piece under, me.daddychurchill.CityWorld.Support.RealBlocks lotStage) {
        ChunkPos pos = chunk.getPos();
        boolean ns = piece.northSouth();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        int y = generator.streetLevel, up = rail.viaductRise();
        // a train mod's track where the world's railways are laid in one (cities.railways.track): no rail of that
        // track here, and the kit lays its own once the line is drawn
        me.daddychurchill.CityWorld.integration.TrackKit[] kits = CountryTrack.kitsOf(rail, generator, piece, null);
        int lo = TRACK - 1, hi = piece.tracks() == 2 ? TRACK + TWIN + 1 : TRACK + 1;
        PlatLot lot = lotOf(generator, pos.x, pos.z);
        boolean road = street(lot);
        // (8.2, worlds stamped 82) the street is a bridge over water, its deck five blocks over the bed: the line runs
        // on beneath it, as it does over the water either side. It was given a level crossing, whose headroom took the
        // roadway out of the bridge (owner, 2026-12-29)
        boolean beneath = road && generator.flatWalls && lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot bridge
                && bridge.isBridge(generator, pos.x, pos.z);
        AbstractCachedYs ys = lot == null ? null : lot.getCachedYs();
        int alongChunk = ns ? pos.z : pos.x, w0 = alongChunk << 4, local = Math.floorMod(alongChunk, PlatMap.Width);
        int floor = level.getMinBuildHeight() + 2;
        int[] rises = new int[16];
        boolean viaduct = rail.base(ns, piece.line(), w0) == up && rail.base(ns, piece.line(), w0 + 15) == up; // level on it
        for (int a = 0; a < 16; a++) {
            rises[a] = rise(rail, ns, piece.line(), w0 + a);
            viaduct &= rises[a] == up;
        }
        // how this line meets the other in this chunk, if it does
        CountryRail.Meeting meeting = ns && local == CountryRail.ROW_WE
                ? rail.meeting(piece.line(), Math.floorDiv(alongChunk, PlatMap.Width))
                : !ns && local == CountryRail.COL_NS ? rail.meeting(Math.floorDiv(pos.x, PlatMap.Width), piece.line())
                        : CountryRail.Meeting.NONE;
        // on the viaduct: a span over a street, or over the other line where that is on the ground
        boolean spans = viaduct && (road || meeting == (ns ? CountryRail.Meeting.OVER : CountryRail.Meeting.UNDER));
        // ...solid under the other line's hump, and arches on the flat ground kept for the line
        boolean blind = viaduct && !ns && meeting == CountryRail.Meeting.HUMP;
        boolean arches = viaduct && !spans && lot instanceof RailLot;
        // on the ground under the other line's viaduct: nothing is cleared higher than its girders
        int ceiling = !ns && meeting == CountryRail.Meeting.OVER || ns && meeting == CountryRail.Meeting.UNDER ? y + up - 2
                : Integer.MAX_VALUE;
        Kit kit = rises[0] > 0 || rises[15] > 0 ? kit(rail, ns, piece.line(), rises[0] > rises[15] ? w0 - 1 : w0 + 15) : STONE_KIT;
        // (a hump on the ground is stone brick, as the country's viaducts and bores are; one on a viaduct is its brick)
        boolean stone = rail.base(ns, piece.line(), w0) == 0 && rail.base(ns, piece.line(), w0 + 15) == 0;
        if (stone)
            kit = STONE_KIT;
        else if (industrial(generator, pos)) // through an industrial district the viaduct's parapet is its metal fence
            kit = new Kit(kit.brick(), kit.stairs(), fenceOf(rail, ns, piece.line(), w0), kit.slab(), kit.girder(), kit.paving());
        if (lotStage != null && !arches)
            return;
        if (lotStage == null && arches) {
            // built with its lot: only the deck and the track are made good (what grew on them since, a hole a ruin made)
            for (int a = 0; a < 16; a++)
                deck(f, kit, a, y + up, piece.station() ? TRACK : FRONT, piece.station() ? TRACK + (piece.tracks() - 1) * TWIN : BACK);
            rails(f, rail, piece, w0, y, rises, kits);
            return;
        }
        boolean[] bore = new boolean[18]; // the sections of this chunk and the one beyond each end, from -1
        for (int a = -1; a <= 16; a++)
            bore[a + 1] = !arches && boreAt(generator, rail, piece, lot, ys, road, pos, a, lo, hi,
                    y + rise(rail, ns, piece.line(), w0 + a));
        for (int a = 0; a < 16; a++) {
            int w = w0 + a, rise = rises[a], bed = y + rise;
            // (over the lower line's bed and its shoulders, the deck alone)
            boolean span = rise > 0 && under != null && meeting == CountryRail.Meeting.HUMP
                    && a >= (under.tracks() == 2 || rise > BRIDGE_RISE ? FRONT : TRACK - 2)
                    && a <= (under.tracks() == 2 || rise > BRIDGE_RISE ? BACK : TRACK + 2);
            if (beneath && rise == 0)
                open(f, ys, a, w, lo, hi, y, floor, y + CLEAR);
            else if (road && rise == 0)
                level(f, ys, a, lo, hi, y);
            else if (bore[a + 1])
                bore(f, a, w, lo, hi, bed, !bore[a] || !bore[a + 2], rise > 0, span,
                        !ns && meeting == CountryRail.Meeting.HUMP);
            else if (spans)
                span(f, kit, a, y, bed);
            else if (arches)
                arch(f, kit, a, w, y, bed, blind, floor);
            else if (viaduct)
                open(f, ys, a, w, lo, hi, bed, floor, Integer.MAX_VALUE);
            else if (rise > 0)
                // (under a hump on a viaduct the other line's footway goes through the abutment)
                bridge(f, kit, a, w, lo, hi, y, bed, span, floor,
                        meeting == CountryRail.Meeting.HUMP && rise > up && a >= WALK_FROM && a <= WALK_TO);
            else
                open(f, ys, a, w, lo, hi, y, floor, ceiling);
        }
        // a street on the ground: the level crossing's road markings and furniture, before the rails go across it
        if (road && !beneath && rises[0] == 0 && !(ys != null && ys.getMaxHeight() >= y + CLEAR + 1)) {
            int half = 5 - (lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot street ? Math.max(0, street.verge(generator)) : 0);
            RailCrossingDrawing.levelCrossing(chunk, f.minX() + (ns ? TRACK : 8), y, f.minZ() + (ns ? 8 : TRACK), !ns,
                    piece.tracks(), TWIN, Math.max(2, half), null, RailCrossingDrawing.lines(generator), rail.settings().gates(),
                    RailRuin.at(generator, pos.x, pos.z),
                    (kits[0] != null ? 1 : 0) | (kits[1] != null ? 2 : 0));
        }
        if (arches && !blind && !piece.station())
            ArchUnits.draw(rail, generator, lotStage, level, ns, piece.line(), w0, y, y + up, kit);
        rails(f, rail, piece, w0, y, rises, kits);
        if (lot instanceof RailLot && !piece.station() && rises[0] == 0 && rises[15] == 0 && ceiling == Integer.MAX_VALUE)
            if (industrial(generator, pos))
                fences(f, rail, piece, w0, lo, hi, y);
            else
                hedges(f, lo, hi, y);
        if (piece.station() && stationPlan(rail, generator, ns, piece.line(), piece.platmap()) == null) {
            int[] at = CountryRail.chunkOf(ns, piece.line(), piece.platmap() * PlatMap.Width);
            String name = me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, at[0], at[1]);
            drawStation(level, chunk, ns, piece.half(), piece.tracks(), y + rises[0], -1, name, null, viaduct ? kit : null, y,
                    kits[0] != null || kits[1] != null);
        }
    }

    /** How far each side of a hole's middle it can reach along the line, and so how near a chunk's end one is made. */
    private static final int BITE_ROOM = 3;

    /**
     * (8.2) What years with nobody to look after it have left of a line's share of a chunk ({@link RailRuin}): the last
     * thing done to it, over the finished line, because laying the line makes every hole in it good. Rails missing by the
     * length and none of them powered, the ballast gone to earth and green, parapets and fences down in stretches,
     * hedges dead or grown out, a piece out of the edge of a viaduct with what fell lying under it, its brick
     * cracked and hung with vines, a bore's lamps out. A station's own blocks are not touched: its plan is a ruin's.
     */
    private static void wear(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk,
            CountryRail.Piece piece, RailRuin ruin, me.daddychurchill.CityWorld.integration.TrackKit[] kits) {
        // (a train mod's track stays whole, and nothing grows on its bed: with a gap in it no train of its could run)
        boolean kit = kits[0] != null || kits[1] != null;
        ChunkPos pos = chunk.getPos();
        boolean ns = piece.northSouth(), station = piece.station();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        StationDrawing.Plan plan = station ? stationPlan(rail, generator, ns, piece.line(), piece.platmap()) : null;
        int y = generator.streetLevel, w0 = (ns ? pos.z : pos.x) << 4;
        int lo = TRACK - 1, hi = piece.tracks() == 2 ? TRACK + TWIN + 1 : TRACK + 1;
        long id = piece.line() * 2L + (ns ? 1 : 0);
        Block ballast = bed().getBlock();
        int[] beds = new int[16];
        boolean[] covered = new boolean[16];
        int[][] edge = new int[2][16]; // the parapet each side, as a column across the chunk; -1: none there
        for (int a = 0; a < 16; a++) {
            beds[a] = y + rise(rail, ns, piece.line(), w0 + a);
            for (int yy = beds[a] + 3; yy <= beds[a] + CLEAR + 3; yy++)
                covered[a] |= f.get(a, TRACK, yy).canOcclude();
            for (int side = 0; side < 2; side++) {
                edge[side][a] = -1;
                for (int c = side == 0 ? lo - 1 : hi + 1; !covered[a] && (side == 0 ? c >= FRONT : c <= BACK); c += side == 0 ? -1 : 1)
                    if (!owned(plan, f, a, c) && upright(f.get(a, c, beds[a] + 1))) {
                        edge[side][a] = c;
                        break;
                    }
            }
        }
        // the track: worn, no longer powered, and a length here and there with a piece of it gone (never at a platform:
        // a train may be standing there)
        for (int t = 0; t < piece.tracks(); t++) {
            int c = TRACK + t * TWIN;
            for (int a = 0; a < 16; a++) {
                BlockState there = f.get(a, c, beds[a] + 1);
                if (!(there.getBlock() instanceof BaseRailBlock) || !there.is(BlockTags.RAILS))
                    continue;
                if (f.get(a, c, beds[a]).is(REDSTONE.getBlock()))
                    f.set(a, c, beds[a], bed());
                int x = f.at(a, c, beds[a]).getX(), z = f.at(a, c, beds[a]).getZ();
                f.set(a, c, beds[a] + 1, !station && ruin.gap(id * 2 + t, w0 + a) ? AIR
                        : withRailShape(Railway.track(ruin.lost(x, beds[a], z, 0.6)).getBlockState(), shape(rail, ns, piece.line(), w0 + a)));
            }
        }
        // a piece out of a viaduct's edge
        int[] bite = station || kit ? null : ruin.bite(id, pos.x * 31 + pos.z, 16 - 2 * BITE_ROOM - 2);
        if (bite != null) {
            int at = BITE_ROOM + 1 + bite[0], side = bite[1], deep = bite[2], from = edge[side][at];
            boolean fits = from >= 0;
            for (int a = Math.max(0, at - BITE_ROOM); a <= Math.min(15, at + BITE_ROOM); a++)
                fits &= edge[side][a] == from && beds[a] == beds[at];
            if (fits) {
                BlockState fell = f.get(at, from, beds[at] - 1);
                for (int a = Math.max(0, at - BITE_ROOM - 1); a <= Math.min(15, at + BITE_ROOM + 1); a++)
                    for (int e = 0; e <= deep + 1; e++) {
                        int c = side == 0 ? from + e : from - e;
                        double away = Math.hypot(a - at, e);
                        BlockPos here = f.at(a, c, 0).immutable();
                        if (c < FRONT || c > BACK || !ruin.bitten(away, deep, here.getX(), here.getZ()))
                            continue;
                        // (its rim is a ledge: the ballast gone and the brick under it still there)
                        int bottom = away > deep - 0.8 ? beds[a] : away < 1.2 && deep > 2 ? beds[a] - 2 : beds[a] - 1;
                        for (int yy = beds[a] + 1; yy >= bottom; yy--)
                            f.set(a, c, yy, AIR);
                        BlockState under = f.get(a, c, bottom - 1);
                        if (!under.isAir() && under.getFluidState().isEmpty() && !under.canSurvive(level, f.at(a, c, bottom - 1)))
                            f.set(a, c, bottom - 1, AIR); // a lamp that hung from it
                    }
                BlockPos mid = f.at(at, from, 0).immutable();
                ruin.drop(level, mid.getX(), beds[at] - 3, mid.getZ(), 3, 3 + 2 * deep, fell,
                        p -> BlockPos.getX(p) >> 4 == pos.x && BlockPos.getZ(p) >> 4 == pos.z);
            }
        }
        // the parapets, and through industry the fences each side of the bed
        for (int side = 0; side < 2; side++) {
            long mine = id * 8 + side;
            for (int a = 0; a < 16; a++)
                if (edge[side][a] >= 0 && ruin.edgeGone(mine, w0 + a) && joins(f.get(a, edge[side][a], beds[a] + 1)))
                    f.set(a, edge[side][a], beds[a] + 1, AIR);
            for (int a = 0; a < 16; a++)
                if (edge[side][a] >= 0)
                    ends(f, a, edge[side][a], beds[a] + 1, ruin, mine, w0);
            int c = side == 0 ? 1 : 14;
            if (beds[0] != y || beds[15] != y || station)
                continue;
            for (int a = 0; a < 16; a++) {
                BlockState there = f.get(a, c, y + 1);
                BlockPos here = f.at(a, c, y + 1).immutable();
                if (there == HEDGE) {
                    int grown = ruin.hedge(here.getX(), here.getZ());
                    if (grown < 0)
                        f.set(a, c, y + 1, AIR);
                    for (int k = 1; k <= grown && f.get(a, c, y + 1 + k).isAir(); k++)
                        f.set(a, c, y + 1 + k, HEDGE);
                } else if (joins(there) && ruin.edgeGone(mine + 4, w0 + a))
                    for (int yy = y + 1; yy <= y + 2; yy++)
                        if (joins(f.get(a, c, yy)))
                            f.set(a, c, yy, AIR);
            }
            for (int a = 0; a < 16; a++)
                for (int yy = y + 1; yy <= y + 2; yy++)
                    if (joins(f.get(a, c, yy)))
                        ends(f, a, c, yy, ruin, mine + 4, w0);
        }
        java.util.List<BlockPos> trees = new java.util.ArrayList<>();
        for (int a = 0; a < 16; a++)
            for (int c = FRONT - 1; c <= BACK + 1; c++) {
                if (owned(plan, f, a, c))
                    continue;
                // the bed: earth and what grows in it, but under a hill
                BlockState on = f.get(a, c, beds[a]);
                BlockPos here = f.at(a, c, beds[a]).immutable(), over = here.above();
                boolean track = (c - TRACK) % TWIN == 0 && c >= TRACK && c <= TRACK + (piece.tracks() - 1) * TWIN;
                if (on.is(ballast) && !covered[a]) {
                    boolean bare = !kit && !(level.getBlockState(over).getBlock() instanceof BaseRailBlock);
                    BlockState soil = ruin.soil(level, here, track && bare);
                    if (soil != null)
                        level.setBlock(here, soil, 2);
                    if (bare && !station)
                        ruin.plant(level, over, soil != null);
                    if (bare && !station && beds[a] <= y + 1) // (on the ground: not up on its arches)
                        ruin.sprout(level, over, RailRuin.TREES_ON_BED, trees);
                }
                // its bricks, from under the arches to the crown of a bore, and what lights it
                for (int yy = Math.min(y, beds[a]) - 1; yy <= beds[a] + (covered[a] ? CLEAR + 4 : 1); yy++) {
                    BlockState s = f.get(a, c, yy);
                    if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity())
                        continue;
                    BlockState worn = covered[a] ? ruin.lamp(s, here.getX(), yy, here.getZ()) : s;
                    if (worn == s)
                        worn = ruin.aged(s, here.getX(), yy, here.getZ());
                    if (worn != s)
                        f.set(a, c, yy, worn);
                }
                if (covered[a] && c >= lo && c <= hi && !station) {
                    if (!track && level.getBlockState(over).isAir() && ruin.lost(here.getX(), beds[a], here.getZ(), 0.07))
                        level.setBlock(over, ruin.rubble(null, here.getX(), over.getY(), here.getZ()), 2);
                    for (int yy = beds[a] + 3; yy <= beds[a] + CLEAR + 1; yy++)
                        if (f.get(a, c, yy).isAir() && f.get(a, c, yy + 1).canOcclude() && ruin.lost(here.getX(), yy, here.getZ(), 0.08))
                            f.set(a, c, yy, Blocks.COBWEB.defaultBlockState());
                }
            }
        ruin.grow(level, trees);
        // vines down the faces of a viaduct
        for (int side = 0; side < 2; side++)
            for (int a = 0; a < 16; a++) {
                int c = edge[side][a] + (side == 0 ? -1 : 1);
                if (edge[side][a] >= 0 && beds[a] >= y + 3 && c >= 0 && c <= 15 && !owned(plan, f, a, c))
                    ruin.hang(level, f.at(a, c, beds[a]).immutable(), f.across(side == 0 ? 1 : -1));
            }
    }

    private static boolean owned(StationDrawing.Plan plan, Frame f, int a, int c) {
        BlockPos at = f.at(a, c, 0);
        return plan != null && plan.owns(at.getX(), at.getZ());
    }

    /** A wall, a fence, a pane: what a parapet is made of but over a street, where it is a plate. */
    private static boolean joins(BlockState s) {
        return s.getBlock() instanceof WallBlock || s.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock;
    }

    private static boolean upright(BlockState s) {
        return joins(s) || s.canOcclude();
    }

    /** What is left of a wall or a fence at the end of a gap in it: its arm that way in. */
    private static void ends(Frame f, int a, int c, int y, RailRuin ruin, long line, int w0) {
        BlockState s = f.get(a, c, y);
        if (!joins(s))
            return;
        for (int step = -1; step <= 1; step += 2) {
            boolean open = a + step >= 0 && a + step <= 15 ? !upright(f.get(a + step, c, y)) : ruin.edgeGone(line, w0 + a + step);
            if (open)
                s = RailRuin.endAt(s, f.along(step));
        }
        f.set(a, c, y, s);
    }

    /** The deck of a stretch of arches made good from {@code from} to {@code to} across: its brick, its ballast, the air over it. */
    private static void deck(Frame f, Kit kit, int a, int bed, int from, int to) {
        for (int c = from; c <= to; c++) {
            if (!f.solid(a, c, bed - 1))
                f.set(a, c, bed - 1, kit.brick());
            if (c == FRONT || c == BACK) {
                f.set(a, c, bed, kit.brick());
                f.set(a, c, bed + 1, kit.parapet(f.northSouth()));
                f.clear(a, c, bed + 2, bed + CLEAR + TREE);
            } else {
                f.set(a, c, bed, bed());
                f.clear(a, c, bed + 1, bed + CLEAR + TREE);
            }
        }
    }

    /** The rails of a chunk on their bed, powered ones on their redstone, and a buffer where a track ends. */
    private static void rails(Frame f, CountryRail rail, CountryRail.Piece piece, int w0, int y, int[] rises,
            me.daddychurchill.CityWorld.integration.TrackKit[] kits) {
        boolean ns = piece.northSouth();
        for (int a = 0; a < 16; a++) {
            int w = w0 + a, bed = y + rises[a];
            for (int t = 0; t < piece.tracks(); t++) {
                int c = TRACK + t * TWIN;
                int[] laid = laid(piece, t);
                if (kits[t] != null) {
                    // a train mod's track: the kit lays it (no rail here, nor a powered rail's redstone), and an iron
                    // block is its buffer
                    if (a < laid[0] || a > laid[1])
                        f.set(a, c, bed + 1, IRON);
                    continue;
                }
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
    }

    /**
     * One cross-section of the viaduct on flat ground: a pier (two blocks of every {@link #BAY}; {@code blind}: all
     * of it), or an arch through it from front to back, round-headed, with the brick's stairs upside down for its
     * shoulders; over both the deck (brick, then the ballast between two parapets), and beside the front the
     * footway. What stands in an arch is laid afterwards ({@link ArchUnits}).
     */
    private static void arch(Frame f, Kit kit, int a, int w, int y, int bed, boolean blind, int floor) {
        int m = Math.floorMod(w, BAY), deck = bed - 1;
        boolean pier = blind || m == 0 || m == BAY - 1;
        // the highest block of air in the arch here: its sides, its shoulders, its crown
        int top = m == 1 || m == BAY - 2 ? bed - 4 : m == 2 || m == BAY - 3 ? bed - 3 : bed - 2;
        boolean shoulder = m == 1 || m == 2 || m == BAY - 2 || m == BAY - 3;
        for (int c = FRONT; c <= BACK; c++) {
            for (int yy = y; yy > floor && !f.solid(a, c, yy); yy--)
                f.set(a, c, yy, kit.brick());
            if (pier) {
                for (int yy = y + 1; yy <= deck; yy++)
                    f.set(a, c, yy, kit.brick());
            } else {
                f.set(a, c, y + 1, kit.paving());
                f.clear(a, c, y + 2, top);
                if (shoulder)
                    f.set(a, c, top + 1, kit.shoulder(f.along(m < BAY / 2 ? -1 : 1)));
                for (int yy = top + (shoulder ? 2 : 1); yy <= deck; yy++)
                    f.set(a, c, yy, kit.brick());
            }
            if (c == FRONT || c == BACK) {
                f.set(a, c, bed, kit.brick());
                f.set(a, c, bed + 1, kit.parapet(f.northSouth()));
                f.clear(a, c, bed + 2, bed + CLEAR + TREE);
            } else {
                f.set(a, c, bed, bed());
                f.clear(a, c, bed + 1, bed + CLEAR + TREE);
            }
        }
        // the footway along the arches' fronts
        for (int c = WALK_FROM; c <= WALK_TO; c++) {
            for (int yy = y; yy > floor && !f.solid(a, c, yy); yy--)
                f.set(a, c, yy, STONE);
            f.set(a, c, y + 1, kit.paving());
            f.clear(a, c, y + 2, bed + CLEAR);
        }
    }

    /**
     * One cross-section of a girder span: where the viaduct crosses a street, or the other line on the ground. A
     * plate under the ballast with a side plate each edge, nothing standing below it: the street's surface, kerbs,
     * pavements and lamps are as they were (a tree's crown under the deck is taken out).
     */
    private static void span(Frame f, Kit kit, int a, int y, int bed) {
        for (int c = FRONT; c <= BACK; c++) {
            f.prune(a, c, y + 1, bed - 2);
            f.set(a, c, bed - 1, kit.girder());
            if (c == FRONT || c == BACK) {
                f.set(a, c, bed, kit.girder());
                f.set(a, c, bed + 1, kit.girder());
                f.clear(a, c, bed + 2, bed + CLEAR + TREE);
            } else {
                f.set(a, c, bed, bed());
                f.clear(a, c, bed + 1, bed + CLEAR + TREE);
            }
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

    /**
     * The bed in the open: at grade, cut through a low rise, or carried on a viaduct over water or a hollow.
     * {@code ceiling}: nothing is cleared above it (the other line's viaduct is overhead).
     */
    private static void open(Frame f, AbstractCachedYs ys, int a, int w, int lo, int hi, int y, int floor, int ceiling) {
        boolean viaduct = false;
        for (int c = lo; c <= hi; c++) {
            int g = top(f, ys, a, c, y);
            f.clear(a, c, y + 1, Math.min(ceiling, Math.max(g, y + CLEAR) + TREE));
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
            f.set(a, c, y, bed());
        }
        // the shoulders, then the sides of a cutting, one up for each block out
        for (int side = -1; side <= 1; side += 2)
            for (int e = 0;; e++) {
                int c = (side < 0 ? lo - 1 : hi + 1) + side * e;
                if (c < 0 || c > 15)
                    break;
                int g = top(f, ys, a, c, y), to = y + e;
                if (g > to && to < ceiling) {
                    BlockState cover = cover(f, a, c, g);
                    f.clear(a, c, to + 1, Math.min(ceiling, g + TREE));
                    f.set(a, c, to, cover);
                } else if (e == 0) {
                    f.clear(a, c, y + 1, Math.min(ceiling, y + CLEAR + TREE));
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
        return northSouth ? wall.setValue(WallBlock.NORTH_WALL, WallSide.LOW).setValue(WallBlock.SOUTH_WALL, WallSide.LOW)
                : wall.setValue(WallBlock.EAST_WALL, WallSide.LOW).setValue(WallBlock.WEST_WALL, WallSide.LOW);
    }

    /**
     * Through a hill: a lined bore whose roof is an arch (the family of the other railway's bores: the crown
     * {@link #CLEAR} + 2 over the bed, a block lower beside it and two lower at the wall of a bore for two tracks,
     * each step an upturned stair), a lamp in its crown now and then; {@code mouth}: its portal, the same arch in
     * a ring of brick. {@code raised}: the bed is above the streets' level (the way over another line), so its floor
     * is brick; {@code span}: right over the other line's bore, whose roof this floor is, and nothing is put below
     * it; {@code low}: the other line's floor is right over this bore, so its crown is a block lower.
     */
    private static void bore(Frame f, int a, int w, int lo, int hi, int y, boolean mouth, boolean raised, boolean span,
            boolean low) {
        int crown = y + CLEAR + (low ? 1 : 2), deepest = (hi - lo) / 2, middle = (lo + hi) / 2;
        Direction toLow = f.northSouth() ? Direction.WEST : Direction.NORTH;
        for (int c = lo - 1; c <= hi + 1; c++) {
            if (c == lo - 1 || c == hi + 1) {
                for (int yy = span ? y : y - 1; yy <= crown; yy++)
                    f.set(a, c, yy, BRICKS);
                continue;
            }
            int in = Math.min(c - lo, hi - c), drop = Math.max(0, Math.min(low ? 1 : 2, deepest) - in), roof = crown - drop;
            if (!span && !f.solid(a, c, y - 1))
                f.set(a, c, y - 1, BRICKS);
            f.set(a, c, y, raised ? BRICKS : bed());
            f.clear(a, c, y + 1, roof - 1);
            if (drop > 0) { // the haunch: an upturned stair, its back to the wall, and brick over it
                f.set(a, c, roof, STONE_KIT.shoulder(c - lo < hi - c ? toLow : toLow.getOpposite()));
                for (int yy = roof + 1; yy <= crown; yy++)
                    f.set(a, c, yy, BRICKS);
            } else
                f.set(a, c, roof, c == middle && Math.floorMod(w, LAMP_EVERY) == 0 ? LAMP : BRICKS);
            // nothing loose or wet lies on the roof
            BlockState over = f.get(a, c, crown + 1);
            if (!over.getFluidState().isEmpty() || over.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
                f.set(a, c, crown + 1, BRICKS);
        }
        if (mouth) // the portal: a ring of brick round the mouth, one block proud of the lining
            for (int c = Math.max(0, lo - 2); c <= Math.min(15, hi + 2); c++) {
                if (c == lo - 2 || c == hi + 2)
                    for (int yy = y; yy <= crown; yy++)
                        f.set(a, c, yy, BRICKS);
                f.set(a, c, crown + 1, BRICKS);
            }
    }

    // ----------------------------------------------------------------------------------- the level crossing

    /**
     * One cross-section of the way across a street on the ground, kerb to kerb and through both pavements: the
     * pavement and anything standing in the way are cut through, and a block that cannot hold a rail (a path, a
     * slab, nothing at all under a bridge) is made one that can. The roadway's part of the crossing (its stop
     * lines, barriers, lamps and signs) is {@link RailCrossingDrawing#levelCrossing}, called after this.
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
            f.set(a, c, y, nothing ? bed() : on.is(Blocks.DIRT_PATH) || on.is(BlockTags.DIRT) ? COARSE : STONE);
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
     * Through an industrial district the line's edge is a metal fence, two high, not a hedge (one kind of fence for a
     * district, from {@code #cityworld:rail/industrial_fence}; now and then a panel from
     * {@code #cityworld:rail/industrial_panel}, where a pack has put anything in it), and the ground beside the bed
     * is bare: coarse dirt and gravel, nothing growing.
     */
    private static void fences(Frame f, CountryRail rail, CountryRail.Piece piece, int w0, int lo, int hi, int y) {
        boolean ns = f.northSouth();
        long roll = rail.roll(ns, piece.line(), Math.floorDiv(w0 >> 4, PlatMap.Width), 0x66656e63);
        BlockState fence = along(fenceOf(rail, ns, piece.line(), w0), ns);
        var panels = MaterialTags.resolve(MaterialTags.RAIL_INDUSTRIAL_PANEL);
        int every = rail.settings().panelEvery();
        for (int a = 0; a < 16; a++)
            for (int c = 0; c < 16; c++) {
                if (c >= lo - 1 && c <= hi + 1)
                    continue;
                long h = net.minecraft.util.Mth.getSeed(w0 + a, c, piece.line() * 2 + (ns ? 1 : 0)) ^ roll;
                BlockState on = f.get(a, c, y);
                if (on.is(BlockTags.DIRT) || on.is(Blocks.DIRT_PATH)) {
                    f.set(a, c, y, Math.floorMod(h >>> 8, 3) == 0 ? bed() : COARSE);
                    for (int yy = y + 1; yy <= y + 2; yy++) {
                        BlockState grown = f.get(a, c, yy);
                        if (!grown.isAir() && grown.canBeReplaced() && grown.getFluidState().isEmpty())
                            f.set(a, c, yy, AIR);
                    }
                }
                if ((c == 1 || c == 14) && f.solid(a, c, y) && f.get(a, c, y + 1).canBeReplaced()
                        && f.get(a, c, y + 2).canBeReplaced()) {
                    boolean panel = every > 0 && !panels.isEmpty() && Math.floorMod(h >>> 16, every) == 0;
                    BlockState post = panel ? along(panels.get((int) Math.floorMod(h >>> 24, (long) panels.size())).getBlockState(), ns)
                            : fence;
                    f.set(a, c, y + 1, post);
                    f.set(a, c, y + 2, post);
                }
            }
    }

    /** Whether the chunk is in an industrial district (the district being drawn: its own plan). */
    private static boolean industrial(CityWorldGenerator generator, ChunkPos pos) {
        return generator.getPlatMap(pos.x, pos.z).context instanceof me.daddychurchill.CityWorld.Context.IndustrialContext;
    }

    /** The metal fence of an industrial district along a line: one kind for the district, by the seed. */
    private static BlockState fenceOf(CountryRail rail, boolean northSouth, int line, int w0) {
        return oneOf(MaterialTags.RAIL_INDUSTRIAL_FENCE, rail.roll(northSouth, line, Math.floorDiv(w0 >> 4, PlatMap.Width), 0x66656e63),
                Blocks.IRON_BARS.defaultBlockState());
    }

    /** A fence, a pane or a wall block joined to its neighbours along the line (nothing joins them at generation). */
    private static BlockState along(BlockState s, boolean northSouth) {
        var one = northSouth ? net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH
                : net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST;
        var two = northSouth ? net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH
                : net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;
        if (s.hasProperty(one) && s.hasProperty(two))
            return s.setValue(one, true).setValue(two, true);
        if (s.getBlock() instanceof WallBlock)
            return northSouth ? s.setValue(WallBlock.NORTH_WALL, WallSide.TALL).setValue(WallBlock.SOUTH_WALL, WallSide.TALL)
                    : s.setValue(WallBlock.EAST_WALL, WallSide.TALL).setValue(WallBlock.WEST_WALL, WallSide.TALL);
        return s;
    }

    /**
     * The bridge that takes a north-south line over a west-east one: solid brick up to the bed (the ramps and the
     * abutments), a parapet each side, and over the lower line ({@code span}) the deck alone. Over water or a
     * hollow the brick stands on piers, as a viaduct's. The ramps of a town's viaduct are the same, in its brick.
     * {@code passage}: a way through at footway height (the other line's footway under this one's abutment).
     */
    private static void bridge(Frame f, Kit kit, int a, int w, int lo, int hi, int y, int bed, boolean span, int floor,
            boolean passage) {
        for (int c = lo - 1; c <= hi + 1; c++) {
            for (int yy = span ? bed : y - 1; yy <= bed; yy++)
                if (passage && yy >= y + 2 && yy <= y + 4)
                    f.set(a, c, yy, AIR);
                else
                    f.set(a, c, yy, passage && yy == y + 1 ? kit.paving() : kit.brick());
            if (!span && Math.floorMod(w, PIER_EVERY) == 0)
                for (int yy = y - 2; yy > floor && !f.solid(a, c, yy); yy--)
                    f.set(a, c, yy, kit.brick());
            if (c == lo - 1 || c == hi + 1) {
                f.set(a, c, bed + 1, kit.parapet(f.northSouth()));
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
     * @param viaduct    the viaduct's kit where the station is up on it (null: on the ground)
     * @param street     the streets' level
     */
    public static void drawStation(WorldGenLevel level, ChunkAccess chunk, boolean northSouth, int half, int tracks, int level0,
            int townSide, String name, String kind, Kit viaduct, int street) {
        drawStation(level, chunk, northSouth, half, tracks, level0, townSide, name, kind, viaduct, street, false);
    }

    /**
     * @param kit a train mod's track is laid on the line here: the platforms' edges stand a block further from the
     *            track ({@code StraightTrack.EDGE}, as on the other railway), out of its trains' way
     */
    public static void drawStation(WorldGenLevel level, ChunkAccess chunk, boolean northSouth, int half, int tracks, int level0,
            int townSide, String name, String kind, Kit viaduct, int street, boolean kit) {
        ChunkPos pos = chunk.getPos();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), northSouth, new BlockPos.MutableBlockPos());
        int y = level0;
        int gap = kit ? me.daddychurchill.CityWorld.integration.StraightTrack.EDGE : 1;
        for (int side = 0; side < tracks; side++) {
            // the platform's rows across the chunk, its edge against the track, its back row, and its roof
            int edge = side == 0 ? TRACK - gap : TRACK + TWIN + gap, back = side == 0 ? 2 : 14, out = side == 0 ? -1 : 1;
            for (int a = 0; a < 16; a++) {
                for (int c = Math.min(edge, back); c <= Math.max(edge, back); c++) {
                    f.set(a, c, y, viaduct == null ? BRICKS : viaduct.brick());
                    f.set(a, c, y + 1, c == edge ? EDGE : PLATFORM);
                    f.clear(a, c, y + 2, y + 5);
                    f.set(a, c, y + 5, ROOF);
                }
                f.set(a, back + out, y + 5, ROOF);
                // up on the viaduct: stairs from the ground beside it, in the station's first chunk
                if (viaduct != null && half == 0 && a >= 4 && a <= 3 + (y - street) + 2) {
                    int step = Math.min(a - 3, y - street), c = back + out;
                    for (int yy = street + 2; yy <= street + step; yy++)
                        f.set(a, c, yy, viaduct.brick());
                    f.set(a, c, street + 1 + step, a - 3 <= y - street && viaduct.stairs().getBlock() instanceof StairBlock
                            ? viaduct.stairs().setValue(StairBlock.FACING, f.along(1)) : PLATFORM);
                    f.clear(a, c, street + 2 + step, y + 4);
                }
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

    /**
     * The train mods at a station, as the subway's ({@code Support/Railway}) and the railways between cities': with
     * Improvement Minecarts and {@code cities.railways.stops}, each track's stop, a lapis block under a vanilla rail in
     * the middle of the platform (gold three in from the buffers where the track ends here: the train waits, then
     * goes back), and a sign beside that rail on the side away from its platform, whose first line the mod announces;
     * with a train mod that has a train to stand on rails (Choo Choo), at the odds {@code cities.railways.oddsOfTrain},
     * a train waiting where a track ends here, facing out of the station, its carriages behind it toward the buffers;
     * and, in a world made with 8.2, at the odds {@code roads.kinds.railways.throughTrains} one on each track of a
     * station the line runs on through.
     */
    private static void trainMods(CountryRail rail, CityWorldGenerator generator, WorldGenLevel level, ChunkAccess chunk,
            CountryRail.Piece piece) {
        var settings = generator.getSettings().cities == null ? null : generator.getSettings().cities.railways();
        if (settings == null)
            return;
        boolean stops = Railway.marksStops(settings.stops());
        double through = generator.flatWalls ? generator.getSettings().countryRailways.throughTrains() : 0;
        boolean trains = (settings.oddsOfTrain() > 0 || through > 0) && Railway.anyTrain();
        if (!stops && !trains)
            return;
        boolean ns = piece.northSouth();
        ChunkPos pos = chunk.getPos();
        Frame f = new Frame(level, chunk, pos.getMinBlockX(), pos.getMinBlockZ(), ns, new BlockPos.MutableBlockPos());
        int[] at = CountryRail.chunkOf(ns, piece.line(), piece.platmap() * PlatMap.Width);
        String name = me.daddychurchill.CityWorld.Support.PlaceNames.fit(
                me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, at[0], at[1]), 15);
        int carriages = Math.max(0, Math.min(4, generator.getSettings().trainCarriages));
        RailShape shape = ns ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        boolean stands = RailRuin.stands(generator, pos.x, pos.z); // (a ruin's train goes nowhere by itself)
        for (int t = 0; t < piece.tracks(); t++) {
            // (on vanilla rails only: a track in a train mod's own track has that mod's stations and trains)
            if (CountryTrack.kitFor(rail, generator, piece, t, null) != null)
                continue;
            int c = TRACK + t * TWIN;
            boolean low = t == 0 ? piece.builtLow() : piece.builtLow() && piece.low().twin();
            boolean high = t == 0 ? piece.builtHigh() : piece.builtHigh() && piece.high().twin();
            boolean terminus = !low || !high;
            if (stops && piece.half() == (terminus && !low ? 0 : 1)) {
                int a = !terminus ? 0 : !low ? 3 : 12, in = !low ? 1 : -1;
                int y = railAt(generator, f, a, c);
                // (not on a powered rail: the next one in)
                for (int k = 0; k < 3 && y != Integer.MIN_VALUE && f.get(a, c, y).is(Blocks.POWERED_RAIL); k++) {
                    a += terminus ? in : 1;
                    y = railAt(generator, f, a, c);
                }
                if (y != Integer.MIN_VALUE && a >= 0 && a < 16) {
                    f.set(a, c, y - 1, (terminus ? Railway.terminusBlock() : Railway.stopBlock()).getBlockState());
                    f.set(a, c, y, withRailShape(Railway.stopRail().getBlockState(), shape));
                    int sc = t == 0 ? c + 1 : c - 1;
                    if (f.get(a, sc, y).isAir() && f.solid(a, sc, y - 1))
                        sign(f, a, sc, y, ns ? (t == 0 ? 4 : 12) : (t == 0 ? 8 : 0), name, terminus ? "terminus" : "");
                }
            }
            if (trains && settings.oddsOfTrain() > 0 && terminus && piece.half() == (!low ? 0 : 1)) {
                me.daddychurchill.CityWorld.Support.Odds odds = new me.daddychurchill.CityWorld.Support.Odds(generator.getWorldSeed()
                        ^ (0x3C6EF372FE94F82BL * piece.line() + 0x1F83D9ABL * piece.platmap() + (ns ? 0x5BE0CD19L : 0) + t));
                if (!odds.playOdds(settings.oddsOfTrain()))
                    continue;
                int room = (int) Math.ceil(Railway.SPACING * carriages);
                int a = !low ? 1 + room : 14 - room, sign = !low ? 1 : -1;
                int y = railAt(generator, f, a, c);
                if (y == Integer.MIN_VALUE)
                    continue;
                BlockPos head = f.at(a, c, y).immutable();
                Railway.parkTrain(chunk, 0, head.getX(), y, head.getZ(), ns ? 0 : sign, ns ? sign : 0, carriages, room, odds, stands);
            }
            // A station the line runs on through (roads.kinds.railways.throughTrains, 8.2):
            // a train at the middle of the platform, the first track's facing up the line and the second's down it,
            // its carriages behind it. Its own draw, apart from the terminus's, so no world's trains move.
            if (trains && !terminus && through > 0 && piece.half() == (t == 0 ? 1 : 0)) {
                // (hashed, and the chance read from the hash: seeds a few bits apart give an Odds whose first draws
                // agree, and at 0.5 both tracks of two stations a line apart all came up empty together)
                long h = mix64(generator.getWorldSeed() ^ 0x510E527FADE682D1L * piece.line()
                        ^ mix64(0x9B05688CL * piece.platmap() + (ns ? 0x5BE0CD19L : 0) + t));
                if ((h >>> 11) * 0x1.0p-53 >= through)
                    continue;
                me.daddychurchill.CityWorld.Support.Odds odds = new me.daddychurchill.CityWorld.Support.Odds(h);
                int room = (int) Math.ceil(Railway.SPACING * carriages);
                int sign = t == 0 ? 1 : -1, a = t == 0 ? Math.min(room, 15) : 15 - Math.min(room, 15);
                int y = railAt(generator, f, a, c);
                if (y == Integer.MIN_VALUE)
                    continue;
                BlockPos head = f.at(a, c, y).immutable();
                Railway.parkTrain(chunk, 0, head.getX(), y, head.getZ(), ns ? 0 : sign, ns ? sign : 0, carriages, room, odds, stands);
            }
        }
    }

    /** What the rails lie on: gravel, or the bed a pack gives the look ({@code #cityworld:rail/bed}, 8.2). */
    private static BlockState bed() {
        return Railway.bed().getBlockState();
    }

    /** A 64-bit mix (splitmix64's finaliser): neighbouring inputs give unrelated outputs. */
    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** The height of the rail at a column of the line, or {@code Integer.MIN_VALUE}: none there. */
    private static int railAt(CityWorldGenerator generator, Frame f, int a, int c) {
        if (a < 0 || a > 15)
            return Integer.MIN_VALUE;
        for (int y = generator.streetLevel - 4; y <= generator.streetLevel + 48; y++)
            if (f.get(a, c, y).getBlock() instanceof BaseRailBlock)
                return y;
        return Integer.MIN_VALUE;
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
            Component line = Component.literal(lines[k] == null ? "" : me.daddychurchill.CityWorld.Support.WorldText.written().sign(lines[k]));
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
