package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * Builds a railway station of a kind ({@link StationKinds}): its platforms, canopy or train shed, the station
 * building with its waiting room and ticket office, the forecourt the footpath begins at, the footbridge between the
 * platforms of a double line, lamps, benches, name boards and buffers.
 *
 * <p><b>How.</b> A station is laid out once, whole, from what it is told and nothing else ({@link #plan}: where it
 * stands, which way the line runs, which side the town is, how many tracks, the bed's level, a name, a kind): every
 * block of it, with the columns of ground it stands on. Chunks are made on many threads in any order, and each one
 * writes only its own share of that one layout, so they agree by construction. As a chunk is filled
 * ({@link #draw}) the ground is shaped under it (cut where the land is higher, built up where it is lower, a slope
 * round it, the caves kept out) and the blocks are written. After the land has its surface and its trees
 * ({@link #sweep}) anything that grew into it is cleared, what a feature took is put back, fences, panes and walls
 * are joined to their neighbours, and the rooms are furnished (the furniture pools and room files: a furniture mod's
 * benches and desks where one is installed).
 *
 * <p><b>The frame.</b> {@code u} runs along the track from the station's city end (cell 0 of {@code length}),
 * {@code w} across it, positive toward the town's side; y is counted from the bed (the rail is at 1, and so is a
 * platform's top block). The track nearest the town is at {@code w = max(0, twin)}, a second one {@code twin} from
 * the first.
 *
 * <p>For another planner (a network on CityWorld's own land): make a {@link Place}, choose a kind
 * ({@link StationKinds#at}), call {@link #plan} once and keep it, then {@link Plan#fill} in every chunk it
 * {@link Plan#touches} as the chunk is filled and {@link Plan#sweep} after decoration.
 */
public final class StationDrawing {

    private StationDrawing() {
    }

    /** How far round a station building and its forecourt the ground is sloped to meet the land. */
    static final int SKIRT = 6;
    /** The deepest a station's works are founded below their floor; a platform over a deeper drop stands as a deck. */
    static final int FOUNDED = 12;
    /** A building is not built where the land stands this much over its floor, or this much under it. */
    static final int MAX_CUT = 8, MAX_FILL = 6;
    /** The furthest any part of a station reaches from its track's cells, for a quick "not this chunk". */
    static final int REACH = 6 + StationKinds.MAX_DEPTH + StationKinds.MAX_FORECOURT + SKIRT + Railways.TWIN + 4;
    /** How far over a station's cleared height a tree's trunk and leaves are looked for. */
    private static final int TREE = 24;
    /** What a station's own furnishing of a room weighs against the room files offered for it. */
    private static final int OWN_ROOM_WEIGHT = 3;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState();

    /**
     * Where a station stands and what it serves. {@code x, z}: the city-end cell of the first track; {@code along}:
     * the move (0 east, 1 south, 2 west, 3 north) from that cell into the station; {@code side}: the move toward the
     * town's side, where the main platform and the building go; {@code twin}: the second track's offset from the
     * first along {@code side} (0: one track); {@code bed}: the y of the track's bed; {@code deck}: the cells that
     * stand on a viaduct (null: none); {@code terminus}: whether the line ends here; {@code behind}: how many blocks
     * past the line's end are free to build on (a platform across the end of the line wants three); {@code name}: the
     * place's, for its boards, and {@code to}: where the line goes (may be empty).
     */
    public record Place(int x, int z, int along, int side, int twin, int bed, int length, boolean[] deck,
            boolean terminus, int behind, String name, String to) {

        int near() {
            return Math.max(0, twin);
        }

        int far() {
            return Math.min(0, twin);
        }

        int wx(int u, int w) {
            return x + u * Railways.DX[along] + w * Railways.DX[side];
        }

        int wz(int u, int w) {
            return z + u * Railways.DZ[along] + w * Railways.DZ[side];
        }

        int u(int bx, int bz) {
            return (bx - x) * Railways.DX[along] + (bz - z) * Railways.DZ[along];
        }

        int w(int bx, int bz) {
            return (bx - x) * Railways.DX[side] + (bz - z) * Railways.DZ[side];
        }
    }

    /** A column of ground under the station: its top block at {@code floor}, founded {@code cap} deep, cleared to {@code clear}. */
    private record Col(int x, int z, int floor, int clear, int cap, BlockState fill) {
    }

    private record Cell(int x, int y, int z, BlockState state, boolean joins, String[] lines) {
    }

    /** A piece of furniture: from a pool where a mod fills it, else the block given. {@code look}: the move it faces. */
    private record Fitting(int x, int y, int z, TagKey<Block> pool, int look, BlockState fallback, int room) {
    }

    /**
     * A stretch of the station's wall to be lettered with its name (8.2): the cells of it, inclusive, and the way it
     * faces. {@code front}: the building's own, over the way in; else a name board on a platform.
     */
    public record Board(boolean front, int x0, int y0, int z0, int x1, int y1, int z1, Direction facing) {
    }

    /** A room's open floor (world coordinates, inclusive), what it is, and which sides are real walls. */
    private record Room(int x1, int z1, int x2, int z2, int y, int height, String use, Set<Long> keep) {
    }

    private static final class Part {
        final List<Col> columns = new ArrayList<>();
        final List<Cell> cells = new ArrayList<>();
        final List<Fitting> fittings = new ArrayList<>();
    }

    /** A station, laid out: every block of it by chunk. Immutable once made. */
    public static final class Plan {
        final Place place;
        final StationKinds.Station kind;
        private final Map<Long, Part> parts = new HashMap<>();
        private final Set<Long> owned = new HashSet<>(), explicit = new HashSet<>();
        private final List<Room> rooms = new ArrayList<>();
        /** Where its name is lettered (8.2); none in a world whose stations have the small signs only. */
        private final List<Board> boards = new ArrayList<>();
        /** The ground round the building and forecourt, in the station's frame (inclusive), or null: nothing sloped. */
        private int[] pad;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        /** What was built, for the survey and the self-test. */
        boolean house, shelter, bridge, shed, head, wing;
        /** Why it was laid out as it was, for the survey. */
        String note = "";
        /** (8.2) What has become of it, or null: as built; and where vines hang down it: {x, y, z, the move to their wall}. */
        private RailRuin ruin;
        private final List<int[]> vines = new ArrayList<>();
        int doorU, forecourt, lead, blocks;
        int[] door; // the forecourt door's cell {x, y, z}, or null

        Plan(Place place, StationKinds.Station kind) {
            this.place = place;
            this.kind = kind;
        }

        /** Whether any of the station, or the slope round it, is in this square of blocks. */
        public boolean touches(int x0, int z0, int x1, int z1) {
            return x1 >= minX - SKIRT && x0 <= maxX + SKIRT && z1 >= minZ - SKIRT && z0 <= maxZ + SKIRT;
        }

        /** Whether the station stands on this column (its platforms, building, forecourt): nothing else is laid there. */
        public boolean owns(int x, int z) {
            return owned.contains(columnKey(x, z));
        }

        /** How many cells of a footpath that leaves by the station's door lie inside the station, and are level. */
        public int lead() {
            return lead;
        }

        public String kindId() {
            return kind.id();
        }

        /** Whether a station building was built, and how many blocks the station is. */
        public boolean hasBuilding() {
            return house;
        }

        public boolean hasShelter() {
            return shelter;
        }

        /** Whether the building stands against a hall at the platform's far end, a doorway between them. */
        public boolean wing() {
            return wing;
        }

        public int blocks() {
            return blocks;
        }

        public List<Board> boards() {
            return List.copyOf(boards);
        }

        /** Every block of the station in one number: the same station laid out twice gives the same. */
        public long signature() {
            long h = 1125899906842597L;
            for (Long key : new java.util.TreeSet<>(parts.keySet())) {
                Part part = parts.get(key);
                for (Cell c : part.cells)
                    h = 31 * (31 * h + BlockPos.asLong(c.x, c.y, c.z)) + c.state.toString().hashCode();
                for (Col c : part.columns)
                    h = 31 * (31 * h + columnKey(c.x, c.z)) + c.floor * 131 + c.clear;
                h = 31 * h + part.fittings.size();
            }
            return h;
        }

        /**
         * What is wrong with the layout, or null: a block in a train's way (within a block of a track, from the rail
         * to four over it), or a building without its door. For the self-test.
         */
        public String fault() {
            int bed = place.bed(), near = place.near(), far = place.far();
            for (Part part : parts.values())
                for (Cell c : part.cells) {
                    int u = place.u(c.x, c.z), w = place.w(c.x, c.z), y = c.y - bed;
                    // over a rail: the rail's own block and four more; beside it: up to the top of a cart and its rider
                    int over = w == near || w == far ? 5 : Math.abs(w - near) <= 1 || Math.abs(w - far) <= 1 ? 4 : 0;
                    if (u >= 0 && u < place.length() && y >= 1 && y <= over)
                        return "a block (" + c.state.getBlock() + ") in the train's way at " + c.x + "," + c.y + "," + c.z;
                }
            if (house && door == null)
                return "a station building with no door to its forecourt";
            // a name hangs on whole wall, with nothing of the station's before it
            Map<Long, BlockState> stands = new HashMap<>();
            for (Part part : parts.values())
                for (Cell c : part.cells)
                    stands.put(BlockPos.asLong(c.x, c.y, c.z), c.state);
            for (Board b : boards)
                for (BlockPos at : BlockPos.betweenClosed(b.x0, b.y0, b.z0, b.x1, b.y1, b.z1)) {
                    BlockState wall = stands.get(at.asLong()), before = stands.get(at.relative(b.facing).asLong());
                    if (wall == null || !wall.canOcclude())
                        return "a name on no wall (" + (wall == null ? "nothing" : wall.getBlock()) + ") at " + at.toShortString();
                    if (before != null && !before.isAir())
                        return "a name behind " + before.getBlock() + " at " + at.toShortString();
                }
            return null;
        }

        /**
         * Every block and every column of the station, for the survey to print and a script to hold against the saved
         * world: {@code x,y,z,block[,j]} (j: joined to its neighbours after decoration) and {@code x,z,floor,clear,cap}.
         */
        public List<String> listing() {
            List<String> out = new ArrayList<>();
            for (Long key : new java.util.TreeSet<>(parts.keySet())) {
                Part part = parts.get(key);
                for (Cell c : part.cells)
                    out.add("b " + c.x + "," + c.y + "," + c.z + ","
                            + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(c.state.getBlock()).getPath()
                            + (c.joins ? ",j" : ""));
                for (Col c : part.columns)
                    out.add("c " + c.x + "," + c.z + "," + (place.bed() + c.floor) + "," + (place.bed() + c.clear) + "," + c.cap);
                for (Fitting f : part.fittings)
                    out.add("f " + f.x + "," + f.y + "," + f.z + "," + f.room);
            }
            return out;
        }

        /** One line for the survey. */
        public String describe() {
            return String.format("kind %s; place %d,%d along %d side %d twin %d bed %d length %d; %s%s%s%s; door u %d%s; "
                    + "forecourt %d deep; path leaves after %d cells; %d blocks; box %d,%d to %d,%d; %s", kind.id(), place.x(),
                    place.z(), place.along(), place.side(), place.twin(), place.bed(), place.length(),
                    house ? "building" : shelter ? "shelter" : "no building", bridge ? ", footbridge" : "",
                    shed ? ", train shed" : "", head ? ", head platform" : "", doorU,
                    door == null ? "" : " at " + door[0] + "," + door[1] + "," + door[2], forecourt, lead, blocks, minX,
                    minZ, maxX, maxZ, note);
        }

        // ------------------------------------------------------------------------------------- as a chunk is filled

        /**
         * This chunk's share, as the chunk is filled: the ground under the station (cut, built up, sloped round the
         * building and forecourt, kept from the carvers) and every block.
         */
        public void fill(ChunkAccess chunk) {
            fill(chunk, true);
        }

        /** {@code slopes}: false where the ground round the station is another's to shape (a city's own chunk). */
        public void fill(ChunkAccess chunk, boolean slopes) {
            fill(chunk, slopes, Integer.MAX_VALUE);
        }

        /**
         * {@code groundCap}: the highest the ground under the station can be, where the caller knows it (the street
         * level of CityWorld's own land); {@code Integer.MAX_VALUE} where the heightmap is the ground (a chunk
         * being filled). A station drawn while its chunk is DECORATED finds the heightmap already raised by what
         * was drawn before it (the viaduct's deck, a neighbouring chunk's share of this same platform and
         * canopy): it took that for the ground and built no base under a platform on a viaduct, in some runs and
         * not in others (fixed in 8.2; found 2026-12-28, released 8.1.0 does it too).
         */
        public void fill(ChunkAccess chunk, boolean slopes, int groundCap) {
            ChunkPos pos = chunk.getPos();
            int minBX = pos.getMinBlockX(), minBZ = pos.getMinBlockZ();
            if (!touches(minBX, minBZ, minBX + 15, minBZ + 15))
                return;
            Part part = parts.get(ChunkPos.asLong(minBX >> 4, minBZ >> 4));
            int floorY = chunk.getMinBuildHeight(), roof = (chunk.getMaxBuildHeight() - 1) - 1, bed = place.bed();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            net.minecraft.world.level.chunk.CarvingMask carving = chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto
                    ? proto.getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR) : null;
            if (part != null)
                for (Col c : part.columns) {
                    int lx = c.x & 15, lz = c.z & 15;
                    int sky = Math.max(chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, lx, lz),
                            chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, lx, lz));
                    int top = bed + c.floor;
                    int ground = groundTop(chunk, cursor, c.x, Math.min(sky, groundCap), c.z, floorY);
                    for (int y = Math.max(ground + 1, top - c.cap); y < top; y++)
                        Drawn.set(chunk, cursor.set(c.x, y, c.z), c.fill);
                    if (c.clear > c.floor)
                        for (int y = Math.min(roof, Math.max(sky, bed + c.clear)); y > top; y--)
                            if (!chunk.getBlockState(cursor.set(c.x, y, c.z)).isAir())
                                Drawn.set(chunk, cursor, AIR);
                    if (carving != null)
                        for (int y = Math.max(floorY, top - 6); y <= Math.min(roof, bed + Math.max(c.clear, c.floor + 3)); y++)
                            carving.set(lx, y, lz);
                }
            // the slope round the building and the forecourt, on the town's side of the platform
            if (pad != null && slopes)
                for (int lx = 0; lx < 16; lx++)
                    for (int lz = 0; lz < 16; lz++) {
                        int bx = minBX + lx, bz = minBZ + lz;
                        int u = place.u(bx, bz), w = place.w(bx, bz);
                        int d = Math.max(Math.max(pad[0] - u, u - pad[2]), Math.max(pad[1] - w, w - pad[3]));
                        if (d < 1 || d > SKIRT || w < pad[1] || owned.contains(columnKey(bx, bz)))
                            continue;
                        int sky = Math.max(chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, lx, lz),
                                chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, lx, lz));
                        int ground = groundTop(chunk, cursor, bx, sky, bz, floorY);
                        int level = bed + 1, cutTo = level + d, bankTo = level - d;
                        if (ground > cutTo) {
                            for (int y = Math.min(roof, sky); y > cutTo; y--)
                                if (!chunk.getBlockState(cursor.set(bx, y, bz)).isAir())
                                    Drawn.set(chunk, cursor, AIR);
                        } else if (ground < bankTo && bankTo - ground <= FOUNDED)
                            for (int y = ground + 1; y <= bankTo; y++)
                                Drawn.set(chunk, cursor.set(bx, y, bz), STONE);
                    }
            if (part != null)
                for (Cell c : part.cells) {
                    if (c.y <= floorY || c.y >= roof)
                        continue;
                    Drawn.set(chunk, cursor.set(c.x, c.y, c.z), c.state);
                    if (c.lines != null && !(chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk))
                        chunk.setBlockEntity(signOf(cursor.immutable(), c.state, c.lines));
                }
        }

        // ---------------------------------------------------------------------------------------- after decoration

        /**
         * After the land has its surface, trees and ores, across the 3x3 chunks decoration may write to: what grew
         * into the station is cleared and what a feature took is put back. In the middle chunk, which is the one
         * being decorated: fences, panes and walls are joined, the cut ground round the station is given the
         * biome's own top, and the rooms are furnished.
         */
        public void sweep(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
            sweep(context, level, chunk, true);
        }

        public void sweep(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, boolean slopes) {
            ChunkPos pos = chunk.getPos();
            int cx = pos.getMinBlockX() >> 4, cz = pos.getMinBlockZ() >> 4;
            if (!touches(cx * 16 - 16, cz * 16 - 16, cx * 16 + 31, cz * 16 + 31))
                return;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int bed = place.bed();
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    Part part = parts.get(ChunkPos.asLong(cx + dx, cz + dz));
                    if (part == null || !level.hasChunk(cx + dx, cz + dz))
                        continue;
                    for (Col c : part.columns) {
                        if (c.clear <= c.floor)
                            continue;
                        // a tree that took root on the station's floor goes whole, crown and all
                        int crown = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, c.x, c.z), bed + c.clear + TREE);
                        for (int y = bed + c.floor + 1; y <= Math.max(bed + c.clear, crown); y++) {
                            if (explicit.contains(BlockPos.asLong(c.x, y, c.z)))
                                continue;
                            BlockState there = level.getBlockState(cursor.set(c.x, y, c.z));
                            if (!(y <= bed + c.clear ? grewIn(there) : there.is(BlockTags.LEAVES) || there.is(BlockTags.LOGS)))
                                continue;
                            level.setBlock(cursor, AIR, 2);
                            if (!there.is(BlockTags.LOGS))
                                continue;
                            // its leaves beside the station too: they would hang there with no tree
                            for (int ox = -2; ox <= 2; ox++)
                                for (int oz = -2; oz <= 2; oz++)
                                    for (int oy = 0; oy <= 2; oy++) {
                                        int lx = c.x + ox, lz = c.z + oz;
                                        if ((lx >> 4) < cx - 1 || (lx >> 4) > cx + 1 || (lz >> 4) < cz - 1 || (lz >> 4) > cz + 1
                                                || !level.hasChunk(lx >> 4, lz >> 4))
                                            continue;
                                        if (level.getBlockState(cursor.set(lx, y + oy, lz)).is(BlockTags.LEAVES))
                                            level.setBlock(cursor, AIR, 2);
                                    }
                        }
                    }
                    for (Cell c : part.cells) {
                        BlockState there = level.getBlockState(cursor.set(c.x, c.y, c.z));
                        if (c.joins ? there.getBlock() == c.state.getBlock() : there == c.state)
                            continue;
                        level.setBlock(cursor, c.state, 2);
                        if (c.lines != null && level.getBlockEntity(cursor) instanceof SignBlockEntity sign)
                            write(sign, c.lines);
                    }
                }
            Part mine = parts.get(ChunkPos.asLong(cx, cz));
            if (mine != null)
                for (Cell c : mine.cells) {
                    if (!c.joins)
                        continue;
                    BlockState there = level.getBlockState(cursor.set(c.x, c.y, c.z));
                    if (there.getBlock() != c.state.getBlock())
                        continue;
                    BlockState joined = me.daddychurchill.CityWorld.Support.SupportBlocks.shapedByNeighbours(there, level, cursor);
                    if (joined != there && !joined.isAir())
                        level.setBlock(cursor, joined, 2);
                }
            if (slopes)
                dress(level, cursor, cx, cz);
            if (mine != null)
                furnish(context, level, pos, mine, cursor);
            for (int[] v : vines)
                if (v[0] >> 4 == cx && v[2] >> 4 == cz)
                    ruin.hang(level, new BlockPos(v[0], v[1], v[2]), dir(v[3]));
            for (int n = 0; n < boards.size(); n++) {
                Board b = boards.get(n); // by the chunk its middle is in, whichever is made first
                if (Math.floorDiv(b.x0 + b.x1 + 1, 2) >> 4 == cx && Math.floorDiv(b.z0 + b.z1 + 1, 2) >> 4 == cz)
                    me.daddychurchill.CityWorld.Support.BuildingSigns.railway(context, new RealBlocks(context, level, pos), place, b, n);
            }
        }

        /**
         * The slope cut round the station comes out of vanilla's surface rules as bare rock (they lay grass only near
         * where the land's own surface was): given the biome's own top here, as a city's cut ground is.
         */
        private void dress(WorldGenLevel level, BlockPos.MutableBlockPos cursor, int cx, int cz) {
            if (pad == null)
                return;
            int floorY = level.getMinBuildHeight();
            for (int lx = 0; lx < 16; lx++)
                for (int lz = 0; lz < 16; lz++) {
                    int bx = cx * 16 + lx, bz = cz * 16 + lz;
                    int u = place.u(bx, bz), w = place.w(bx, bz);
                    int d = Math.max(Math.max(pad[0] - u, u - pad[2]), Math.max(pad[1] - w, w - pad[3]));
                    if (d < 1 || d > SKIRT || w < pad[1] || owned.contains(columnKey(bx, bz)))
                        continue;
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz) - 1;
                    BlockState top = level.getBlockState(cursor.set(bx, y, bz));
                    while (y > floorY + 1 && (top.isAir() || top.is(BlockTags.LEAVES) || top.is(BlockTags.LOGS)
                            || top.canBeReplaced() && top.getFluidState().isEmpty()))
                        top = level.getBlockState(cursor.set(bx, --y, bz));
                    if (!top.is(BlockTags.BASE_STONE_OVERWORLD) || y != place.bed() + 1 + d && y != place.bed() + 1 - d
                            || !level.getBlockState(cursor.set(bx, y + 1, bz)).getFluidState().isEmpty())
                        continue;
                    var biome = level.getBiome(cursor.set(bx, y, bz));
                    var key = biome.unwrapKey().orElse(null);
                    Material top1 = me.daddychurchill.CityWorld.Support.BiomeSurface.surface(biome, key);
                    Material under1 = me.daddychurchill.CityWorld.Support.BiomeSurface.subsurface(biome, key);
                    level.setBlock(cursor.set(bx, y, bz), (top1 != null ? top1 : Material.GRASS_BLOCK).getBlockState(), 2);
                    for (int yy = y - 1; yy >= y - 2; yy--)
                        if (level.getBlockState(cursor.set(bx, yy, bz)).is(BlockTags.BASE_STONE_OVERWORLD))
                            level.setBlock(cursor, (under1 != null ? under1 : Material.DIRT).getBlockState(), 2);
                }
        }

        /** The rooms of the station in this chunk: from a room file where a pack offers one, else the station's own. */
        private void furnish(CityWorldGenerator context, WorldGenLevel level, ChunkPos pos, Part mine,
                BlockPos.MutableBlockPos cursor) {
            if (mine.fittings.isEmpty() && rooms.isEmpty())
                return;
            RealBlocks real = new RealBlocks(context, level, pos);
            int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ();
            boolean[] fromFile = new boolean[rooms.size()];
            for (int r = 0; r < rooms.size(); r++) {
                Room room = rooms.get(r);
                // the part of the room in this chunk, and which of its sides are the room's own walls
                int x1 = Math.max(room.x1, x0), x2 = Math.min(room.x2, x0 + 15), z1 = Math.max(room.z1, z0),
                        z2 = Math.min(room.z2, z0 + 15);
                if (x2 - x1 < 1 || z2 - z1 < 1)
                    continue;
                List<BlockFace> walls = new ArrayList<>();
                if (z1 == room.z1)
                    walls.add(BlockFace.NORTH);
                if (x2 == room.x2)
                    walls.add(BlockFace.EAST);
                if (z2 == room.z2)
                    walls.add(BlockFace.SOUTH);
                if (x1 == room.x1)
                    walls.add(BlockFace.WEST);
                try {
                    fromFile[r] = RoomFiles.drawNamedRoom(context, real, List.of("railway", "railway/" + room.use),
                            OWN_ROOM_WEIGHT, x1 - x0, x2 - x0, room.y, z1 - z0, z2 - z0, room.height + 1, walls, room.x1, room.z1,
                            (lx, lz) -> room.keep.contains(columnKey(x0 + lx, z0 + lz)));
                } catch (RuntimeException e) {
                    fromFile[r] = false; // a pack's room that cannot be drawn here: the station's own
                }
            }
            for (Fitting f : mine.fittings) {
                if (f.room >= 0 && fromFile[f.room] || !level.getBlockState(cursor.set(f.x, f.y, f.z)).isAir())
                    continue;
                Material piece = f.pool == null ? null
                        : FurnitureTags.pick(f.pool, new Odds(RoomFiles.mix(context.getWorldSeed(), f.x, f.y, f.z)), 1, 1, 2);
                Direction look = dir(f.look);
                boolean stood = false;
                if (piece != null)
                    try {
                        stood = real.setFurniture(f.x - x0, f.y, f.z - z0, piece,
                                FurnitureTags.facingFor(piece, BlockFace.fromDirection(look)));
                    } catch (RuntimeException e) {
                        stood = false;
                    }
                if (!stood && f.fallback != null && level.getBlockState(cursor.set(f.x, f.y, f.z)).isAir())
                    level.setBlock(cursor, f.fallback, 2);
            }
        }

        // ------------------------------------------------------------------------------------------ while it is made

        private Part part(int x, int z) {
            return parts.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new Part());
        }

        private void grow(int x, int z) {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
    }

    /** Whether the canopy over block {@code u} of platform {@code t} stands free: laid, and not against a building's or a shelter's wall. */
    private static boolean freeCanopy(int u, int t, int c0, int c1, int g0, int g1, boolean house, boolean shelter, int b0, int b1,
            int s0, int s1) {
        if (u < c0 || u > c1 || u >= g0 && u <= g1)
            return false;
        return !(t == 0 && (house && u >= b0 - 1 && u <= b1 + 1 || shelter && u >= s0 - 1 && u <= s1 + 1));
    }

    /**
     * Whether a canopy post may stand at ({@code u}, {@code w}): nothing of the station there yet, not in the way out
     * (the outer row at {@code doorU}, where there is one on this platform's level),
     * and nothing standing in the cell before or after it along its row (the foot or the head of a stair, whose
     * landing it would block; a bench; another post).
     */
    private static boolean postFits(Builder b, int u, int w, int row, int doorU) {
        if (row == 4 && doorU != Integer.MIN_VALUE && Math.abs(u - doorU) <= 1)
            return false;
        return !b.has(u, 2, w) && !b.has(u, 3, w) && !b.has(u, 4, w) && !b.has(u - 1, 2, w) && !b.has(u + 1, 2, w);
    }

    // ================================================================================================ the layout

    /** Lays a station out. Everything is put where nothing stands yet, so what is laid first wins a cell. */
    private static final class Builder {
        final Place p;
        final StationKinds.Station k;
        final long seed;
        final Plan plan;
        final Map<Long, Cell> cells = new HashMap<>();
        final Map<Long, Col> columns = new HashMap<>();
        final int near, far, len;
        /** What is laid now stands this much above the platforms' own level (a viaduct's station building: below). */
        int lift;
        /** For {@link #wreck}: that of the street's floor, where the roof behind the platform begins, and the stairs' block. */
        int lowest, roof;
        Block walked;

        Builder(Place p, StationKinds.Station k, long seed) {
            this.p = p;
            this.k = k;
            this.seed = seed;
            this.plan = new Plan(p, k);
            this.near = p.near();
            this.far = p.far();
            this.len = p.length();
        }

        boolean has(int u, int y, int w) {
            return cells.containsKey(BlockPos.asLong(p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
        }

        /** A block, where nothing of the station stands yet. */
        void put(int u, int y, int w, BlockState state) {
            put(u, y, w, state, joinsByItself(state), null);
        }

        void put(int u, int y, int w, BlockState state, boolean joins, String[] lines) {
            if (state == null)
                return;
            int x = p.wx(u, w), z = p.wz(u, w);
            cells.putIfAbsent(BlockPos.asLong(x, p.bed() + lift + y, z), new Cell(x, p.bed() + lift + y, z, state, joins, lines));
        }

        /** A block, whatever stands there. */
        void set(int u, int y, int w, BlockState state) {
            int x = p.wx(u, w), z = p.wz(u, w);
            cells.put(BlockPos.asLong(x, p.bed() + lift + y, z),
                    new Cell(x, p.bed() + lift + y, z, state, joinsByItself(state), null));
        }

        void mix(int u, int y, int w, StationKinds.Mix mix) {
            put(u, y, w, mix.at(seed, p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
        }

        /** A column the station stands on: the first to claim it keeps its floor; the highest clearing wins. */
        void column(int u, int w, int floor, int clear, int cap, BlockState fill) {
            int x = p.wx(u, w), z = p.wz(u, w);
            long key = columnKey(x, z);
            Col was = columns.get(key);
            columns.put(key, was == null ? new Col(x, z, floor + lift, clear + lift, cap, fill)
                    : new Col(x, z, was.floor, Math.max(was.clear, clear + lift), was.cap, was.fill));
        }

        /** Whether a cell has nothing of the station's in it, or air it keeps clear (the headroom of a stair). */
        boolean open(int u, int y, int w) {
            Cell c = cells.get(BlockPos.asLong(p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
            return c == null || c.state.isAir();
        }

        boolean is(int u, int y, int w, BlockState state) {
            Cell c = cells.get(BlockPos.asLong(p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
            return c != null && c.state == state;
        }

        /** Whether a cell is one of the station's with a whole block in it. */
        boolean whole(int u, int y, int w) {
            Cell c = cells.get(BlockPos.asLong(p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
            return c != null && c.state.canOcclude() && !c.state.hasProperty(BlockStateProperties.STAIRS_SHAPE);
        }

        /** A stretch of wall for the station's name, if all of it is whole wall: a kind may be built of anything. */
        boolean board(boolean front, int u0, int u1, int y0, int y1, int w, Direction facing) {
            for (int u = u0; u <= u1; u++)
                for (int y = y0; y <= y1; y++) {
                    Cell c = cells.get(BlockPos.asLong(p.wx(u, w), p.bed() + lift + y, p.wz(u, w)));
                    if (c != null && !c.state.canOcclude())
                        return false;
                }
            int xa = p.wx(u0, w), xb = p.wx(u1, w), za = p.wz(u0, w), zb = p.wz(u1, w), y = p.bed() + lift;
            plan.boards.add(new Board(front, Math.min(xa, xb), y + y0, Math.min(za, zb), Math.max(xa, xb), y + y1,
                    Math.max(za, zb), facing));
            return true;
        }

        void fitting(int u, int y, int w, TagKey<Block> pool, int look, BlockState fallback, int room) {
            int x = p.wx(u, w), z = p.wz(u, w);
            plan.part(x, z).fittings.add(new Fitting(x, p.bed() + lift + y, z, pool, look, fallback, room));
        }

        boolean deck(int u) {
            return p.deck() != null && u >= 0 && u < p.deck().length && p.deck()[u];
        }

        /**
         * (8.2) What the years have left of the station in a ruined place: holes in its roofs and its walls, its glass
         * and most of its lamps gone, posts down and what hung from them with them, blocks cracked and mossed over, what
         * fell lying on the floors, and green coming up through them. Its floors, its stairs, its footbridge's deck, its doors,
         * the wall behind its name and the way of its trains stay: it is a place to walk through, not a heap.
         */
        void wreck(RailRuin ruin) {
            plan.ruin = ruin;
            int bed = p.bed(), low = bed + lowest;
            boolean pier = plan.bridge;
            // what carries the station's name: the wall behind it, what is over it, and down to the floor at its two ends
            Set<Long> kept = new HashSet<>(), before = new HashSet<>();
            for (Board b : plan.boards) {
                for (BlockPos at : BlockPos.betweenClosed(b.x0, b.y0, b.z0, b.x1, b.y1, b.z1)) {
                    kept.add(at.asLong());
                    kept.add(at.above().asLong());
                    before.add(at.relative(b.facing).asLong());
                }
                for (int e = 0; e < 2; e++)
                    for (int y = b.y0 - 1; cells.containsKey(BlockPos.asLong(e == 0 ? b.x0 : b.x1, y, e == 0 ? b.z0 : b.z1)); y--)
                        kept.add(BlockPos.asLong(e == 0 ? b.x0 : b.x1, y, e == 0 ? b.z0 : b.z1));
            }
            List<Cell> all = new ArrayList<>(cells.values());
            all.sort(java.util.Comparator.<Cell>comparingInt(c -> c.y).thenComparingInt(c -> c.x).thenComparingInt(c -> c.z));
            Map<Long, BlockState> fell = new HashMap<>(); // by column: what came down there
            for (Cell c : all) {
                if (c.state.isAir())
                    continue;
                long key = BlockPos.asLong(c.x, c.y, c.z);
                BlockState now = left(c, ruin, bed, pier, kept.contains(key));
                if (now == c.state)
                    continue;
                if (now.isAir()) {
                    cells.remove(key);
                    if (c.state.canOcclude())
                        fell.put(columnKey(c.x, c.z), c.state);
                } else
                    cells.put(key, new Cell(c.x, c.y, c.z, now, c.joins, c.lines));
            }
            fall();
            plan.boards.removeIf(b -> {
                for (BlockPos at : BlockPos.betweenClosed(b.x0, b.y0, b.z0, b.x1, b.y1, b.z1))
                    if (!cells.containsKey(at.asLong()))
                        return true;
                return false;
            });
            for (Part part : plan.parts.values())
                part.fittings.removeIf(f -> ruin.lost(f.x, f.y, f.z, 0.5));
            // the highest of the station over each column: under the sky, more grows
            Map<Long, Integer> tops = new HashMap<>();
            for (Cell c : cells.values())
                if (!c.state.isAir())
                    tops.merge(columnKey(c.x, c.z), c.y, Math::max);
            for (Col c : columns.values()) {
                int u = p.u(c.x, c.z), w = p.w(c.x, c.z), y = bed + c.floor;
                long floor = BlockPos.asLong(c.x, y, c.z), over = BlockPos.asLong(c.x, y + 1, c.z);
                Cell on = cells.get(floor);
                // (never beside a track, where a train overhangs the platform, nor in a doorway or on a stair)
                if (on == null || !on.state.canOcclude() || on.state.hasProperty(BlockStateProperties.STAIRS_SHAPE) || cells.containsKey(over)
                        || w >= far - 2 && w <= near + 2 || w > near + 4 && Math.abs(u - plan.doorU) <= 1 || kept.contains(floor))
                    continue;
                BlockState down = fell.get(columnKey(c.x, c.z));
                boolean open = tops.getOrDefault(columnKey(c.x, c.z), y) <= y;
                // (the middle row of a platform is the way along it, and so is the way in from its door)
                boolean way = w == near + 3 || w == far - 3 || Math.abs(u - plan.doorU) <= 1;
                if (down != null && !way && ruin.lies(c.x, c.z))
                    put(new Cell(c.x, y + 1, c.z, ruin.rubble(down, c.x, y + 1, c.z), false, null));
                else if (ruin.overgrown(c.x, c.z, open ? 0.7 : 0.25)) {
                    BlockState[] tuft = ruin.tuft(c.x, c.z);
                    cells.put(floor, new Cell(c.x, y, c.z, tuft[0], false, null));
                    if (!tuft[1].isAir())
                        put(new Cell(c.x, y + 1, c.z, tuft[1], false, null));
                }
            }
            // vines down the outside of the walls, from where the wall's top is or a hole in it
            for (Cell c : all) {
                Cell wall = cells.get(BlockPos.asLong(c.x, c.y, c.z)), up = cells.get(BlockPos.asLong(c.x, c.y + 1, c.z));
                if (!block(wall) || block(up))
                    continue;
                for (int side = 0; side < 4; side++) {
                    int x = c.x + Railways.DX[side], z = c.z + Railways.DZ[side], u = p.u(x, z), w = p.w(x, z);
                    Col col = columns.get(columnKey(x, z));
                    int ground = col == null ? low : bed + col.floor, length = ruin.vine(x, z);
                    if (length == 0 || c.y < ground + 3 || w >= far - 2 && w <= near + 2 || tops.getOrDefault(columnKey(x, z), low) > c.y)
                        continue;
                    int n = 0;
                    while (n <= length && c.y - n > ground && block(cells.get(BlockPos.asLong(c.x, c.y - n, c.z)))
                            && !cells.containsKey(BlockPos.asLong(x, c.y - n, z)) && !before.contains(BlockPos.asLong(x, c.y - n, z)))
                        n++;
                    if (n < 2)
                        continue;
                    plan.vines.add(new int[] { x, c.y, z, (side + 2) % 4 });
                    for (int k = 0; k <= length; k++)
                        plan.explicit.add(BlockPos.asLong(x, c.y - k, z));
                    break;
                }
            }
        }

        private void put(Cell c) {
            cells.put(BlockPos.asLong(c.x, c.y, c.z), c);
        }

        private static boolean block(Cell c) {
            return c != null && c.state.canOcclude() && !c.state.hasProperty(BlockStateProperties.STAIRS_SHAPE)
                    && !c.state.hasProperty(BlockStateProperties.SLAB_TYPE);
        }

        /** What is left of one block of the station: air where it has gone. */
        private BlockState left(Cell c, RailRuin ruin, int bed, boolean bridge, boolean kept) {
            BlockState s = c.state;
            BlockState lamp = ruin.lamp(s, c.x, c.y, c.z);
            if (lamp != s)
                return lamp;
            int w = p.w(c.x, c.z);
            Col col = columns.get(columnKey(c.x, c.z));
            // floors and what is under them, a buffer, the crossing's boards
            boolean floor = c.y <= (col == null ? bed + 1 : bed + col.floor);
            // the stairs that are walked, what is under them, and the footbridge: its deck
            boolean steps = (w == near + 4 || w == far - 4) && (s.getBlock() == walked || bridge && s == k.bridgeDeck());
            boolean deck = bridge && c.y == bed + 6 && s == k.bridgeDeck();
            boolean door = s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
            if (floor || kept || steps || deck || door || s == k.buffer())
                return kept && glass(s) ? s : ruin.aged(s, c.x, c.y, c.z);
            if (c.lines != null)
                return ruin.lost(c.x, c.y, c.z, 0.4) ? AIR : s;
            if (glass(s))
                return ruin.lost(c.x, c.y, c.z, 0.7) ? AIR : s;
            if (s == k.canopyPosts() || s == k.lampPost())
                return ruin.lost(c.x, bed, c.z, 0.15) ? AIR : ruin.aged(s, c.x, c.y, c.z);
            // a roof goes right through, its ceiling with it; a wall in lumps, and the more the higher
            int over = w > near + 5 ? roof : bed + 5;
            boolean gone = c.y >= over ? ruin.sheetLost(c.x, 0, c.z, 0.3)
                    : ruin.lost(c.x >> 1, c.y >> 1, c.z >> 1, c.y >= over - 2 ? 0.16 : 0.07);
            return gone ? AIR : ruin.aged(s, c.x, c.y, c.z);
        }

        private static boolean glass(BlockState s) {
            return s.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock
                    || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("glass");
        }

        /** Takes away whatever nothing holds up any more: all that no longer reaches a floor by way of its neighbours. */
        private void fall() {
            java.util.ArrayDeque<Cell> queue = new java.util.ArrayDeque<>();
            Set<Long> stands = new HashSet<>();
            for (Cell c : cells.values()) {
                Col col = columns.get(columnKey(c.x, c.z));
                if (!c.state.isAir() && c.y <= p.bed() + (col == null ? 1 : col.floor) && stands.add(BlockPos.asLong(c.x, c.y, c.z)))
                    queue.add(c);
            }
            while (!queue.isEmpty()) {
                Cell c = queue.poll();
                for (Direction d : Direction.values()) {
                    Cell n = cells.get(BlockPos.asLong(c.x + d.getStepX(), c.y + d.getStepY(), c.z + d.getStepZ()));
                    if (n != null && !n.state.isAir() && stands.add(BlockPos.asLong(n.x, n.y, n.z)))
                        queue.add(n);
                }
            }
            cells.entrySet().removeIf(e -> !e.getValue().state.isAir() && !stands.contains(e.getKey()));
            // a lamp under a ceiling, a button on a wall: by the block it is on
            List<Long> loose = new ArrayList<>();
            for (Map.Entry<Long, Cell> e : cells.entrySet()) {
                Cell c = e.getValue();
                BlockState s = c.state;
                Direction to = s.hasProperty(BlockStateProperties.HANGING) ? s.getValue(BlockStateProperties.HANGING) ? Direction.UP : Direction.DOWN
                        : s.hasProperty(BlockStateProperties.ATTACH_FACE) && s.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.WALL
                                ? s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() : null;
                if (to == null)
                    continue;
                Cell on = cells.get(BlockPos.asLong(c.x + to.getStepX(), c.y + to.getStepY(), c.z + to.getStepZ()));
                if (on == null || on.state.isAir())
                    loose.add(e.getKey());
            }
            loose.forEach(cells::remove);
        }

        Plan done() {
            for (Col c : columns.values()) {
                plan.part(c.x, c.z).columns.add(c);
                plan.owned.add(columnKey(c.x, c.z));
                plan.grow(c.x, c.z);
            }
            for (Map.Entry<Long, Cell> e : cells.entrySet()) {
                Cell c = e.getValue();
                plan.part(c.x, c.z).cells.add(c);
                plan.explicit.add(e.getKey());
                plan.grow(c.x, c.z);
            }
            // (in a fixed order: a chunk writes them the same way every time)
            for (Part part : plan.parts.values()) {
                part.cells.sort(java.util.Comparator.<Cell>comparingInt(c -> c.y).thenComparingInt(c -> c.x).thenComparingInt(c -> c.z));
                part.columns.sort(java.util.Comparator.<Col>comparingInt(c -> c.x).thenComparingInt(c -> c.z));
            }
            plan.blocks = cells.size();
            return plan;
        }
    }

    /**
     * A station of {@code kind} at {@code place}, laid out whole. {@code doorU}: where along the platform the way out
     * is (the building's doors, the middle of the forecourt); {@code clearDepth}: how many rows behind the town-side
     * platform are free to build on (the building and the forecourt are cut to it; under 2, neither is built);
     * {@code building}: false leaves a building out whatever the kind says (the land will not take it).
     */
    public static Plan plan(long worldSeed, StationKinds.Station kind, Place place, int doorU, int clearDepth, boolean building) {
        return plan(worldSeed, kind, place, doorU, clearDepth, building, 0);
    }

    /**
     * As {@link #plan(long, StationKinds.Station, Place, int, int, boolean)}, for a station whose platforms are up on a
     * viaduct. {@code below}: how many blocks under the platforms the building, the shelter and the forecourt stand
     * (0: a station on the ground, laid out exactly as it always was). With any, they are at the street, their
     * platform door on the way that runs under the platform, and a stair goes up to each platform at its first end.
     */
    public static Plan plan(long worldSeed, StationKinds.Station kind, Place place, int doorU, int clearDepth, boolean building,
            int below) {
        return plan(worldSeed, kind, place, doorU, clearDepth, building, below, false);
    }

    /** The first row behind the track of a wing's doorway: the rows of the building's inside that a hall beside it shares. */
    public static final int WING_DOOR = 9;

    /**
     * As {@link #plan(long, StationKinds.Station, Place, int, int, boolean, int)}. {@code wing}: another hall is built
     * against the far end of the station's ground (a subway's ticket hall, on CityWorld's own land: one building
     * with this one). The station building then stands at that end, its end wall on the last block of the station's
     * ground, with a doorway through it into the hall (three high, from row {@link #WING_DOOR} to the building's back
     * wall). Whether it was built so is {@link Plan#wing()}.
     */
    public static Plan plan(long worldSeed, StationKinds.Station kind, Place place, int doorU, int clearDepth, boolean building,
            int below, boolean wing) {
        return plan(worldSeed, kind, place, doorU, clearDepth, building, below, wing, false);
    }

    /**
     * As {@link #plan(long, StationKinds.Station, Place, int, int, boolean, int, boolean)}. {@code named} (8.2): the
     * station has its name in big letters ({@link Plan#boards}): over the door of its building, for which a pitched
     * roof gets a gable with room for it, or along the back of its shelter, and on boards of its own at the ends of its
     * platforms, on posts, lettered on both sides. They stand in place of the small signs; one stays where a platform's
     * end has no room for a board.
     */
    public static Plan plan(long worldSeed, StationKinds.Station kind, Place place, int doorU, int clearDepth, boolean building,
            int below, boolean wing, boolean named) {
        return plan(worldSeed, kind, place, doorU, clearDepth, building, below, wing, named, null);
    }

    /** As above; {@code ruin} (8.2): what the years have made of it ({@link RailRuin}), or null: as it was built. */
    public static Plan plan(long worldSeed, StationKinds.Station kind, Place place, int doorU, int clearDepth, boolean building,
            int below, boolean wing, boolean named, RailRuin ruin) {
        Builder b = new Builder(place, kind, worldSeed);
        b.lift = b.lowest = -Math.max(0, below);
        StationKinds.Kind k = kind.kind();
        int len = place.length(), near = place.near(), far = place.far();
        boolean twin = place.twin() != 0;
        doorU = Math.max(3, Math.min(len - 4, doorU));
        int along = place.along(), side = place.side();
        Direction uPlus = dir(along), uMinus = uPlus.getOpposite(), wPlus = dir(side), wMinus = wPlus.getOpposite();

        // ---- what fits behind the platform
        int[] fits = behind(kind, clearDepth, building);
        boolean house = fits[0] == 1, shelter = fits[1] == 1;
        int depth = house ? k.building().depth() : shelter ? 2 : 0;
        int court = fits[2];
        int wall = k.building().height(); // the walls stand at y 2 .. wall + 1
        String canopy = kind.canopy();
        boolean shed = canopy.equals("shed");
        boolean head = k.platform().head() && place.terminus() && place.behind() >= 3;
        b.plan.house = house;
        b.plan.shelter = shelter;
        b.plan.shed = shed;
        b.plan.head = head;
        b.plan.doorU = doorU;
        b.plan.forecourt = court;
        b.plan.lead = fits[3];

        // ---- the building's place along the platform
        int length = Math.min(k.building().length(), len - 2);
        int b0 = firstOf(len, length, doorU), b1 = b0 + length - 1;
        int wb0 = near + 5, wb1 = wb0 + depth - 1;
        wing &= house && wb1 - 1 >= near + WING_DOOR;
        if (wing) {
            b1 = len;
            b0 = b1 - length + 1;
            doorU = Math.max(b0 + 2, Math.min(b1 - 3, doorU));
            b.plan.doorU = doorU;
            b.plan.wing = true;
        }
        // a shelter stands beside the way out, not across it
        int s0 = 0, s1 = 0;
        if (shelter) {
            int ls = Math.min(length, 9);
            s0 = doorU + 2 + ls - 1 <= len - 1 ? doorU + 2 : doorU - 2 - ls + 1;
            s1 = s0 + ls - 1;
            if (s0 < 0) {
                shelter = false;
                b.plan.shelter = false;
            }
        }
        int roofTop = wall + 2; // the highest block of the building's roof

        // ---- the station building
        boolean lettered = false; // whether its name is over the door in big letters
        if (house) {
            boolean pitched = !k.building().roof().equalsIgnoreCase("flat") && !shed;
            int rows = depth + 1; // the roof's rows, eave to eave, are 0 .. rows
            roofTop = pitched ? wall + 1 + rows / 2 : wall + 3;
            for (int u = b0; u <= b1; u++)
                for (int w = wb0; w <= wb1; w++) {
                    boolean edge = u == b0 || u == b1 || w == wb0 || w == wb1;
                    boolean corner = (u == b0 || u == b1) && (w == wb0 || w == wb1);
                    b.column(u, w, 1, roofTop + 1, FOUNDED, edge ? kind.base() : STONE);
                    if (edge)
                        b.put(u, 1, w, kind.base());
                    else
                        b.mix(u, 1, w, kind.floor());
                    if (!edge) {
                        b.put(u, wall + 2, w, pitched ? kind.ceiling() : kind.roofBlock());
                        continue;
                    }
                    // one building with the hall beside it: the doorway through the end wall
                    if (wing && u == b1 && w >= near + WING_DOOR && w < wb1) {
                        for (int y = 2; y <= 4; y++)
                            b.put(u, y, w, AIR);
                        for (int y = 5; y <= wall + 1; y++)
                            b.mix(u, y, w, kind.walls());
                        continue;
                    }
                    // the doors: one to the platform, one to the forecourt, in line
                    if (u == doorU && !corner && (w == wb0 || w == wb1)) {
                        Direction inward = w == wb0 ? wPlus : wMinus;
                        if (kind.door() != null && kind.door().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                            b.put(u, 2, w, door(kind.door(), inward, DoubleBlockHalf.LOWER));
                            b.put(u, 3, w, door(kind.door(), inward, DoubleBlockHalf.UPPER));
                        }
                        // a clock over the forecourt door: a dial set in the wall, its hub a button
                        if (w == wb1 && k.building().details().clock() && wall >= 4) {
                            b.put(u, 4, w, Blocks.SMOOTH_QUARTZ.defaultBlockState());
                            b.put(u, 4, w + 1, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
                                    .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                                    .setValue(BlockStateProperties.HORIZONTAL_FACING, wPlus));
                        }
                        for (int y = 4; y <= wall + 1; y++)
                            b.put(u, y, w, corner ? kind.trim() : kind.walls().at(b.seed, place.wx(u, w), place.bed() + y, place.wz(u, w)));
                        if (w == wb1)
                            b.plan.door = new int[] { place.wx(u, w), place.bed() + b.lift + 2, place.wz(u, w) };
                        continue;
                    }
                    boolean bay = !corner && ((w == wb0 || w == wb1)
                            ? (u - b0) % 2 == 0 && u - b0 >= 2 && b1 - u >= 2 && Math.abs(u - doorU) > 1
                            : (w - wb0) % 2 == 0 && w - wb0 >= 2 && wb1 - w >= 2);
                    for (int y = 2; y <= wall + 1; y++) {
                        boolean window = bay && y >= 3 && y <= (wall >= 6 ? 5 : wall >= 4 ? 4 : 3);
                        if (window)
                            b.put(u, y, w, kind.windows());
                        else if (corner)
                            b.put(u, y, w, kind.trim());
                        else
                            b.mix(u, y, w, kind.walls());
                    }
                }
            // its name over the door: on the courses over the windows and the clock; under a pitched roof the eaves are
            // there, and the wall goes on up through them as a gable
            if (named) {
                int half = Math.min(NAME_WIDE, length - 2) / 2;
                int mid = Math.max(b0 + 1 + half, Math.min(b1 - 1 - half, doorU)), p0 = mid - half, p1 = mid + half;
                if (pitched)
                    for (int u = p0; u <= p1; u++) {
                        b.put(u, wall + 1, wb1 + 1, AIR);
                        if (u == p0 || u == p1)
                            b.put(u, wall + 2, wb1, kind.trim());
                        else
                            b.mix(u, wall + 2, wb1, kind.walls());
                        b.put(u, wall + 3, wb1, kind.roofSlab() != null ? slab(kind.roofSlab(), false) : kind.trim());
                    }
                lettered = b.board(true, p0, p1, wall >= 6 ? 6 : wall >= 4 ? 5 : 4, wall + 2, wb1, wPlus);
            }
            // the roof
            if (pitched) {
                for (int u = b0 - 1; u <= b1 + 1; u++)
                    for (int q = 0; q <= rows; q++) {
                        int w = wb0 - 1 + q, h = Math.min(q, rows - q), y = wall + 1 + h;
                        boolean ridge = q * 2 == rows;
                        BlockState tile = ridge
                                ? (kind.roofSlab() != null ? slab(kind.roofSlab(), false) : kind.roofBlock())
                                : kind.roofStairs() != null ? stair(kind.roofStairs(), q * 2 < rows ? wPlus : wMinus)
                                        : kind.roofBlock();
                        b.put(u, y, w, tile);
                        // the gable ends, under the roof
                        if ((u == b0 || u == b1) && w >= wb0 && w <= wb1)
                            for (int yy = wall + 2; yy < y; yy++)
                                b.mix(u, yy, w, kind.walls());
                    }
            } else {
                for (int u = b0; u <= b1; u++)
                    for (int w = wb0; w <= wb1; w++) {
                        boolean edge = u == b0 || u == b1 || w == wb0 || w == wb1;
                        boolean corner = (u == b0 || u == b1) && (w == wb0 || w == wb1);
                        b.put(u, wall + 2, w, kind.roofBlock());
                        if (corner)
                            b.put(u, wall + 3, w, kind.trim());
                        else if (edge && kind.roofSlab() != null && !(shed && w == wb0))
                            b.put(u, wall + 3, w, slab(kind.roofSlab(), false));
                    }
            }
            rooms(b, kind, b0, b1, wb0, wb1, doorU, wall, k.building().details().rooms());
        }

        // ---- a shelter: three walls and a roof behind the platform, open to it, a bench along its back
        if (shelter) {
            for (int u = s0; u <= s1; u++)
                for (int w = wb0; w <= wb0 + 1; w++) {
                    boolean back = w == wb0 + 1, end = u == s0 || u == s1;
                    b.column(u, w, 1, 6, FOUNDED, kind.base());
                    b.mix(u, 1, w, kind.floor());
                    if (back || end)
                        for (int y = 2; y <= 4; y++)
                            if (back && !end && y == 3 && (u - s0) % 2 == 0)
                                b.put(u, y, w, kind.windows());
                            else if (back && end)
                                b.put(u, y, w, kind.trim());
                            else
                                b.mix(u, y, w, kind.walls());
                    else {
                        b.put(u, 2, w, stair(kind.bench(), wPlus));
                        if (u == (s0 + s1) / 2)
                            b.put(u, 4, w, hanging(kind.lamp()));
                    }
                }
            if (named) // its name along the back of it, to the way the path comes from: the course over the windows
                b.board(true, s0, s1, 4, 4, wb0 + 1, wPlus);
            BlockState roof = kind.roofSlab() != null ? slab(kind.roofSlab(), false) : kind.roofBlock();
            for (int u = s0 - 1; u <= s1 + 1; u++)
                for (int w = wb0 - 1; w <= wb0 + 2; w++)
                    b.put(u, 5, w, roof);
            roofTop = 5;
        }

        // ---- the forecourt, where the footpath begins
        int f0 = house ? Math.max(0, b0 - 2) : doorU - (shelter ? 1 : 3);
        int f1 = house ? Math.min(len - 1, b1 + 2) : doorU + (shelter ? 1 : 3);
        f0 = Math.max(0, f0);
        f1 = Math.min(len - 1, f1);
        int wf0 = house ? wb1 + 1 : wb0, wf1 = wf0 + court - 1;
        if (court > 0) {
            for (int u = f0; u <= f1; u++)
                for (int w = wf0; w <= wf1; w++) {
                    if (shelter && u >= s0 && u <= s1 && w <= wb0 + 1)
                        continue;
                    boolean edge = (u == f0 || u == f1 || w == wf1) && Math.abs(u - doorU) > 1;
                    b.column(u, w, 1, 6, FOUNDED, edge ? kind.base() : STONE);
                    if (edge)
                        b.put(u, 1, w, kind.forecourtEdge());
                    else
                        b.mix(u, 1, w, kind.forecourt());
                }
            if (k.forecourt().lamps() && court >= 2 && f1 - f0 >= 6) {
                lampPost(b, kind, f0, wf1);
                lampPost(b, kind, f1, wf1);
            }
            if (house) {
                // against the building's wall: a name board one side of the door, a bench the other
                String[] lines = { place.name(), "Station", "", "" };
                if (!lettered)
                    b.put(doorU - 2, 2, wf0, sign(kind.sign(), side), false, lines);
                if (k.forecourt().benches())
                    for (int u = doorU + 2; u <= Math.min(b1 - 1, doorU + 3); u++)
                        b.put(u, 2, wf0, stair(kind.bench(), wMinus));
            }
        }

        // ---- the platforms
        b.lift = 0;
        int platformClear = shed ? 10 : 6;
        for (int u = 0; u < len; u++)
            for (int r = 2; r <= 4; r++)
                for (int t = 0; t < (twin ? 2 : 1); t++) {
                    int w = t == 0 ? near + r : far - r;
                    b.column(u, w, 1, platformClear, b.deck(u) ? 1 : FOUNDED, kind.platformBase());
                    if (r == 2)
                        b.put(u, 1, w, kind.platformEdge());
                    else
                        b.mix(u, 1, w, kind.platform());
                }
        // a head platform: across the end of the line behind the buffers, from one side platform to the other
        if (head) {
            int from = twin ? far - 4 : -2;
            for (int u = -3; u <= -1; u++)
                for (int w = from; w <= near + 4; w++) {
                    if (u == -1 && !(w >= near + 2 || twin && w <= far - 2))
                        continue;
                    b.column(u, w, 1, platformClear, FOUNDED, kind.platformBase());
                    if (u == -2 && w < near + 2 && !(twin && w <= far - 2))
                        b.put(u, 1, w, kind.platformEdge());
                    else
                        b.mix(u, 1, w, kind.platform());
                }
        }

        // ---- a station over the street: a stair up to each platform at its first end, in the platform's outer row,
        // the three lowest steps solid under and the rest open, so that the way under the platform is walked beneath them
        // (at the platform's last end instead where the footbridge, below, takes the first for its own stairs)
        if (below > 0) {
            BlockState step = kind.bridgeStairs() != null ? kind.bridgeStairs() : Blocks.STONE_BRICK_STAIRS.defaultBlockState();
            int lo = house ? b0 : shelter ? Math.min(s0, doorU - 1) : doorU - 1;
            int hi = house ? b1 : shelter ? Math.max(s1, doorU + 1) : doorU + 1;
            boolean last = twin && kind.bridge() && !shed && !(hi + 3 + 6 <= len - 1 && len - 1 - hi >= lo) && lo - 3 - 6 >= 0;
            for (int t = 0; t < (twin ? 2 : 1); t++) {
                int w = t == 0 ? near + 4 : far - 4;
                for (int i = 0; i < below && i < len; i++) {
                    int u = last ? len - 1 - i : i, y = i + 2 - below;
                    b.set(u, y, w, stair(step, last ? uMinus : uPlus));
                    for (int yy = y + 1; yy <= 4; yy++)
                        b.set(u, yy, w, AIR);
                    if (i <= 2)
                        for (int yy = 2 - below; yy < y; yy++)
                            b.set(u, yy, w, kind.platformBase());
                }
            }
        }

        // ---- the footbridge between the two platforms of a double line (a train shed's arch is too low for one;
        // a terminus is walked round by its head platform)
        int g0 = Integer.MAX_VALUE, g1 = Integer.MIN_VALUE; // the canopy stands back from the bridge and its stairs
        if (twin && kind.bridge() && !shed) {
            int lo = house ? b0 : shelter ? Math.min(s0, doorU - 1) : doorU - 1;
            int hi = house ? b1 : shelter ? Math.max(s1, doorU + 1) : doorU + 1;
            int ub = 0, d = 0;
            if (hi + 3 + 6 <= len - 1 && len - 1 - hi >= lo) {
                ub = hi + 3;
                d = 1;
            } else if (lo - 3 - 6 >= 0) {
                ub = lo - 3;
                d = -1;
            } else if (hi + 3 + 6 <= len - 1) {
                ub = hi + 3;
                d = 1;
            }
            if (d != 0 && k.footbridge().type().equalsIgnoreCase("crossing")) {
                // a foot crossing: boards laid in the bed between the platforms, not under the rails themselves
                // (a powered rail keeps what powers it)
                b.plan.bridge = true;
                for (int u = ub; u != ub + 2 * d; u += d)
                    for (int w = far - 1; w <= near + 1; w++)
                        if (w != near && w != far)
                            b.set(u, 0, w, kind.bridgeDeck());
            } else if (d != 0) {
                b.plan.bridge = true;
                boolean covered = k.footbridge().type().equalsIgnoreCase("covered");
                g0 = Math.min(ub - 1, ub + 6 * d);
                g1 = Math.max(ub + 1, ub + 6 * d);
                int wl = far - 5, wr = near + 5;
                for (int w = wl; w <= wr; w++)
                    for (int u = ub - 1; u <= ub + 1; u++) {
                        b.put(u, 6, w, kind.bridgeDeck());
                        boolean rim = u != ub || w == wl || w == wr;
                        boolean opening = u == ub + d && (w == near + 4 || w == far - 4);
                        if (rim && !opening)
                            b.put(u, 7, w, kind.bridgeRail());
                        boolean post = (u != ub) && (w == wl || w == wr || w == (wl + wr) / 2);
                        if (covered) {
                            if (post)
                                for (int y = 8; y <= 9; y++)
                                    b.put(u, y, w, kind.bridgeRail());
                            b.put(u, 10, w, slabOrBlock(kind.bridgeRoof()));
                        }
                        // a pier at each end, outside the platforms, down to the ground
                        if (u != ub && (w == wl || w == wr)) {
                            for (int y = 1; y <= 5; y++)
                                b.put(u, y, w, kind.bridgeDeck());
                            b.column(u, w, 1, 0, FOUNDED, kind.bridgeDeck());
                        }
                    }
                // the stairs up from each platform's outer row, solid under
                for (int t = 0; t < 2; t++) {
                    int w = t == 0 ? near + 4 : far - 4;
                    for (int s = 1; s <= 5; s++) {
                        int u = ub + d * (s + 1), y = 7 - s;
                        b.set(u, y, w, stair(kind.bridgeStairs(), d > 0 ? uMinus : uPlus));
                        for (int yy = 2; yy < y; yy++)
                            b.set(u, yy, w, kind.bridgeDeck());
                    }
                }
                for (int u = g0; u <= g1; u++)
                    for (int r = 2; r <= 4; r++) {
                        b.column(u, near + r, 1, covered ? 11 : 10, FOUNDED, kind.platformBase());
                        b.column(u, far - r, 1, covered ? 11 : 10, FOUNDED, kind.platformBase());
                    }
            }
        }

        // ---- the canopy, or the train shed
        int cl = Math.min(k.canopy().length(), len);
        int centre = house ? (b0 + b1) / 2 : shelter ? (s0 + s1) / 2 : doorU;
        int c0 = Math.max(0, Math.min(centre - cl / 2, len - cl)), c1 = c0 + cl - 1;
        int every = k.canopy().postEvery();
        if (shed) {
            int wl = far - (twin ? 5 : 3), wr = near + 5, span = wr - wl;
            for (int u = c0; u <= c1; u++) {
                boolean rib = (u - c0) % 4 == 0 || u == c1;
                for (int q = 0; q <= span; q++) {
                    int w = wl + q, y = 6 + Math.min(3, Math.min(q, span - q));
                    boolean beam = q == 0 || q == span;
                    b.put(u, y, w, beam || rib || q * 2 == span ? kind.canopyFrame() : kind.canopyGlass());
                    // the step of the arch is closed: no gap between one row's glass and the next
                    if (!beam && y > 6 && y < 9)
                        b.put(u, y - 1, w, rib ? kind.canopyFrame() : kind.canopyGlass());
                    if (beam && rib && !(house && w == wr && u >= b0 && u <= b1)) {
                        for (int yy = 1; yy <= 5; yy++)
                            b.put(u, yy, w, kind.canopyFrame());
                        b.column(u, w, 1, 0, FOUNDED, kind.canopyFrame());
                    }
                }
            }
        } else if (!canopy.equals("none")) {
            boolean pitched = canopy.equals("pitched");
            boolean isSlab = kind.canopyRoof().hasProperty(BlockStateProperties.SLAB_TYPE);
            for (int t = 0; t < (twin ? 2 : 1); t++)
                for (int u = c0; u <= c1; u++) {
                    if (u >= g0 && u <= g1)
                        continue;
                    boolean byWall = t == 0 && (house && u >= b0 - 1 && u <= b1 + 1 || shelter && u >= s0 - 1 && u <= s1 + 1);
                    for (int r = pitched && !byWall ? 1 : 2; r <= (pitched && !byWall ? 5 : 4); r++) {
                        int w = t == 0 ? near + r : far - r;
                        if (!pitched || byWall)
                            b.put(u, 5, w, slab(kind.canopyRoof(), false));
                        else if (r == 3)
                            b.put(u, 6, w, slab(kind.canopyRoof(), false));
                        else if (isSlab)
                            b.put(u, 5, w, slab(kind.canopyRoof(), r == 2 || r == 4));
                        else
                            b.put(u, 5, w, kind.canopyRoof());
                    }
                }
            // its posts: down both edges of the platform (its edge row and its outer row; the row between is the way
            // along it), at each end of every stretch of canopy that stands free of a wall and no further apart than
            // the kind's spacing, evenly. A post gives way to what already stands in its cell (a stair, a bench) and
            // to the way out, and moves along to the nearest free cell of its stretch. (Up on a viaduct the building
            // is down at the street: its wall holds nothing up, and every stretch of the canopy stands free.)
            boolean leans = below == 0;
            for (int t = 0; t < (twin ? 2 : 1); t++)
                for (int u = c0; u <= c1; u++) {
                    if (!freeCanopy(u, t, c0, c1, g0, g1, house && leans, shelter && leans, b0, b1, s0, s1))
                        continue;
                    int r1 = u;
                    while (freeCanopy(r1 + 1, t, c0, c1, g0, g1, house && leans, shelter && leans, b0, b1, s0, s1))
                        r1++;
                    int n = Math.max(1, (r1 - u + every - 1) / every);
                    for (int row = 2; row <= 4; row += 2) {
                        int w = t == 0 ? near + row : far - row;
                        for (int i = 0; i <= n; i++) {
                            int want = u + (int) Math.round(i * (r1 - u) / (double) n);
                            for (int d = 0; d <= r1 - u; d++) {
                                int at = want + d <= r1 && postFits(b, want + d, w, row, leans && t == 0 ? doorU : Integer.MIN_VALUE) ? want + d
                                        : want - d >= u && postFits(b, want - d, w, row, leans && t == 0 ? doorU : Integer.MIN_VALUE) ? want - d : Integer.MIN_VALUE;
                                if (at == Integer.MIN_VALUE)
                                    continue;
                                for (int y = 2; y <= 4; y++)
                                    b.put(at, y, w, kind.canopyPosts());
                                break;
                            }
                            if (r1 == u)
                                break;
                        }
                    }
                    u = r1;
                }
        }

        // ---- lamps and benches along the platforms
        int lampEvery = k.fittings().lampEvery();
        boolean roofed = !shed && !canopy.equals("none");
        for (int t = 0; t < (twin ? 2 : 1); t++)
            for (int u = 0; u < len && lampEvery > 0; u++) {
                if (u >= g0 && u <= g1)
                    continue;
                int mid = t == 0 ? near + 3 : far - 3, outer = t == 0 ? near + 4 : far - 4;
                boolean byWall = t == 0 && (house && u >= b0 - 1 && u <= b1 + 1 || shelter && u >= s0 - 1 && u <= s1 + 1);
                int phase = Math.floorMod(u, lampEvery);
                if (phase == lampEvery / 2) {
                    boolean under = roofed && u >= c0 && u <= c1;
                    if (under) {
                        int y = canopy.equals("pitched") && !byWall ? 5 : 4;
                        if (b.has(u, y + 1, mid))
                            b.put(u, y, mid, hanging(kind.lamp()));
                    } else if (!byWall && !b.has(u, 2, outer)) {
                        b.put(u, 2, outer, kind.lampPost());
                        b.put(u, 3, outer, kind.lampPost());
                        b.put(u, 4, outer, kind.lamp());
                    }
                } else if (phase == lampEvery / 2 + 2 && lampEvery >= 6 && Math.abs(u - doorU) > 1 && u >= c0 && u <= c1
                        && !b.has(u, 2, outer) && !(t == 0 && shelter && u >= s0 - 1 && u <= s1 + 1))
                    b.put(u, 2, outer, stair(kind.bench(), t == 0 ? wPlus : wMinus));
            }

        // ---- name boards on the platforms, facing the track; the buffers
        String[] board = { place.name(), "Station", place.to() == null || place.to().isEmpty() ? "" : "to", place.to() };
        for (int t = 0; t < (twin ? 2 : 1); t++) {
            // the big ones first, as wide as the name wants, else a block less, else as wide as there is room: at the
            // platform's ends, and under its canopy where neither end has room; a small one at an end without
            boolean first = false, last = false;
            if (named)
                for (int least : new int[] { boardWide(b), Math.max(3, boardWide(b) - 1), 3 }) {
                    int[] front = house ? new int[] { b0 - 1, b1 + 1 } : shelter ? new int[] { s0 - 1, s1 + 1 } : null;
                    first = nameBoard(b, kind, t, false, doorU, below, front, g0, g1, least);
                    last = nameBoard(b, kind, t, true, doorU, below, front, g0, g1, least);
                    if (first || last || hungBoard(b, kind, t, least))
                        break;
                }
            for (int u : new int[] { 2, len - 3 }) {
                int w = t == 0 ? near + 3 : far - 3;
                if (!(u == 2 ? first : last) && !b.has(u, 2, w))
                    b.put(u, 2, w, sign(kind.sign(), t == 0 ? (side + 2) % 4 : side), false, board);
            }
        }
        if (place.terminus() && me.daddychurchill.CityWorld.Support.Railway.bufferStop() == null) {
            b.set(-1, 1, 0, kind.buffer());
            if (twin)
                b.set(-1, 1, place.twin(), kind.buffer());
        }

        // ---- the ground sloped round what stands behind the platform
        int deepest = house ? wb1 + court : shelter ? Math.max(wb0 + 1, wf1) : wf1;
        if (house || shelter || court > 0) {
            int lo = house ? Math.min(b0, f0) : shelter ? Math.min(s0, f0) : f0;
            int hi = house ? Math.max(b1, f1) : shelter ? Math.max(s1, f1) : f1;
            b.plan.pad = new int[] { lo, wb0, hi, deepest };
        }
        if (ruin != null) {
            b.roof = place.bed() + b.lowest + (house ? wall + 2 : 5);
            b.walked = kind.bridgeStairs() != null ? kind.bridgeStairs().getBlock() : Blocks.STONE_BRICK_STAIRS;
            b.wreck(ruin);
        }
        return b.done();
    }

    /** The widest a station's name over its door may be, in blocks, and a name board on a platform. */
    private static final int NAME_WIDE = 11, BOARD_WIDE = 6;

    /**
     * A name board on a platform: a row of the kind's trim, a block over the platform on a post at each end, in the row
     * furthest from the track, as near the platform's first or {@code last} end as there is room for it. Lettered on both
     * sides, but not on one that something of the station stands before. Not on a stair's landing, in the way out or
     * against the building ({@code front}: the cells it takes of the platform's back), and with a cell free on either
     * side of it where that can be had. False where it has no room for one {@code least} blocks wide.
     */
    private static boolean nameBoard(Builder b, StationKinds.Station kind, int t, boolean last, int doorU, int below, int[] front,
            int g0, int g1, int least) {
        int len = b.len, w = t == 0 ? b.near + 4 : b.far - 4, back = t == 0 ? w + 1 : w - 1;
        Direction out = t == 0 ? dir(b.p.side()) : dir(b.p.side()).getOpposite(); // away from the track
        BlockState bench = stair(kind.bench(), out);
        for (int n = boardWide(b); n >= least; n--)
            for (int apart = 1; apart >= 0; apart--)
                at: for (int i = 1; i + n <= len / 2; i++) {
                    int u0 = last ? len - i - n : i;
                    for (int u = u0 - 1; u <= u0 + n; u++) {
                        boolean beside = u < u0 || u == u0 + n;
                        if (u >= g0 - 1 && u <= g1 + 1 || below > 0 && !b.whole(u, 1, w) // (the stairs down to the street)
                                || t == 0 && below == 0 && Math.abs(u - doorU) <= 2) // (a viaduct's way out is its stairs)
                            continue at;
                        if (beside && apart == 0)
                            continue;
                        if (t == 0 && below == 0 && front != null && u >= front[0] && u <= front[1])
                            continue at;
                        boolean post = u == u0 || u == u0 + n - 1; // (between its posts, and beside it, a bench may stand)
                        for (int y = 2; y <= 4; y++)
                            if (b.has(u, y, w) && (post || y > 2 || !b.is(u, 2, w, bench)))
                                continue at;
                    }
                    b.put(u0, 2, w, kind.lampPost());
                    b.put(u0 + n - 1, 2, w, kind.lampPost());
                    boolean open = true;
                    for (int u = u0; u < u0 + n; u++) {
                        b.put(u, 3, w, kind.trim());
                        open &= !b.has(u, 3, back);
                    }
                    b.board(false, u0, u0 + n - 1, 3, 3, w, out.getOpposite());
                    if (open)
                        b.board(false, u0, u0 + n - 1, 3, 3, w, out);
                    return true;
                }
        return false;
    }

    /** How many blocks of board a station's name wants on a platform. */
    private static int boardWide(Builder b) {
        int pixels = me.daddychurchill.CityWorld.Support.GlyphWidths.of(b.p.name() == null ? "" : b.p.name(), false);
        return Math.max(3, Math.min(BOARD_WIDE, (int) Math.ceil((pixels + 8) * 0.5 / 7 + 0.1)));
    }

    /**
     * A platform whose ends have no room for a board (a footbridge's stairs at one, a viaduct's at the other) has it
     * under its canopy: a row of the kind's trim right under the roof of it, in the row furthest from the track, from
     * post to post where it can be, as near the platform's middle as that is. Not where a lamp hangs before it; over a
     * stair down it may be (the canopy is there already, a block higher, and there is room for a head under both).
     */
    private static boolean hungBoard(Builder b, StationKinds.Station kind, int t, int least) {
        int w = t == 0 ? b.near + 4 : b.far - 4, before = t == 0 ? w - 1 : w + 1, back = t == 0 ? w + 1 : w - 1;
        Direction out = t == 0 ? dir(b.p.side()) : dir(b.p.side()).getOpposite(); // away from the track
        for (int n = boardWide(b); n >= least; n--) {
            int best = -1, most = Integer.MIN_VALUE;
            at: for (int u0 = 1; u0 + n < b.len; u0++) {
                int posts = 0;
                for (int u = u0; u < u0 + n; u++) {
                    boolean post = b.is(u, 4, w, kind.canopyPosts()) && b.is(u, 3, w, kind.canopyPosts());
                    if (b.open(u, 5, w) || !b.open(u, 4, before) || !post && !(b.open(u, 4, w) && b.open(u, 3, w)))
                        continue at;
                    if (post)
                        posts++;
                }
                int worth = Math.min(posts, 2) * 100 - Math.abs(2 * u0 + n - b.len);
                if (worth > most) {
                    most = worth;
                    best = u0;
                }
            }
            if (best < 0)
                continue;
            boolean open = true;
            for (int u = best; u < best + n; u++) {
                b.set(u, 4, w, kind.trim());
                open &= b.open(u, 4, back);
            }
            b.board(false, best, best + n - 1, 4, 4, w, out.getOpposite());
            if (open)
                b.board(false, best, best + n - 1, 4, 4, w, out);
            return true;
        }
        return false;
    }

    /** Where a building {@code length} long begins along a platform of {@code len}, its doors at {@code doorU}. */
    private static int firstOf(int len, int length, int doorU) {
        int b0 = Math.max(1, Math.min(doorU - length / 2, len - 1 - length));
        if (doorU < b0 + 2)
            b0 = doorU - 2;
        if (doorU > b0 + length - 3)
            b0 = doorU + 3 - length;
        return b0;
    }

    /** The rooms of a station building: a ticket office walled off at the end further from the doors, the rest a waiting room. */
    private static void rooms(Builder b, StationKinds.Station kind, int b0, int b1, int wb0, int wb1, int doorU, int wall,
            boolean furnish) {
        Place p = b.p;
        int along = p.along(), side = p.side();
        Direction wPlus = dir(side), wMinus = wPlus.getOpposite(), uPlus = dir(along), uMinus = uPlus.getOpposite();
        int left = doorU - b0 - 1, right = b1 - doorU - 1; // open floor either side of the way through
        boolean officeRight = right >= left;
        int room = Math.max(left, right);
        int office = room >= 8 ? 4 : room >= 6 ? 3 : 0;
        int w0 = wb0 + 1, w1 = wb1 - 1, mid = (w0 + w1) / 2;
        int waiting0 = b0 + 1, waiting1 = b1 - 1, o0 = 0, o1 = -1;
        if (office > 0 && w1 - w0 >= 2) {
            int wallU = officeRight ? b1 - office - 1 : b0 + office + 1;
            for (int w = w0; w <= w1; w++)
                for (int y = 2; y <= wall + 1; y++) {
                    if (w == w0 && y <= 3)
                        continue; // the way in, beside the platform wall
                    if (w == mid && y == 3)
                        b.put(wallU, y, w, kind.windows()); // the ticket window
                    else
                        b.mix(wallU, y, w, kind.walls());
                }
            if (officeRight) {
                o0 = wallU + 1;
                o1 = b1 - 1;
                waiting1 = wallU - 1;
            } else {
                o0 = b0 + 1;
                o1 = wallU - 1;
                waiting0 = wallU + 1;
            }
        }
        // a lamp under the ceiling of each room
        b.put((waiting0 + waiting1) / 2 == doorU ? doorU + 1 : (waiting0 + waiting1) / 2, wall + 1, mid, hanging(kind.lamp()));
        if (o1 >= o0)
            b.put((o0 + o1) / 2, wall + 1, mid, hanging(kind.lamp()));
        if (!furnish)
            return;
        // the waiting room: kept clear down the way through; benches along the back and front walls
        Set<Long> keep = new HashSet<>();
        for (int w = w0; w <= w1; w++)
            for (int u = doorU - 1; u <= doorU + 1; u++)
                keep.add(columnKey(p.wx(u, w), p.wz(u, w)));
        if (o1 >= o0) // and the way into the office
            for (int u = officeRight ? waiting1 - 1 : waiting0; u <= (officeRight ? waiting1 : waiting0 + 1); u++)
                keep.add(columnKey(p.wx(u, w0), p.wz(u, w0)));
        int waitingRoom = addRoom(b, waiting0, w0, waiting1, w1, wall, "waiting_room", keep);
        for (int u = waiting0; u <= waiting1; u++) {
            if (Math.abs(u - doorU) <= 1)
                continue;
            boolean byOffice = o1 >= o0 && (officeRight ? u == waiting1 : u == waiting0);
            if (!byOffice)
                b.fitting(u, 2, w1, FurnitureTags.SOFA, (side + 2) % 4, stair(kind.bench(), wPlus), waitingRoom);
            if (!byOffice && Math.abs(u - doorU) >= 3 && (u - waiting0) % 3 != 2 && w1 - w0 >= 3)
                b.fitting(u, 2, w0, FurnitureTags.CHAIR, side, stair(kind.bench(), wMinus), waitingRoom);
        }
        if (o1 < o0)
            return;
        // the ticket office: a desk at its window with a seat behind it, shelves and a strongbox along the end wall
        Set<Long> clear = new HashSet<>();
        int doorSide = officeRight ? o0 : o1, end = officeRight ? o1 : o0, in = officeRight ? 1 : -1;
        clear.add(columnKey(p.wx(doorSide, w0), p.wz(doorSide, w0)));
        int officeRoom = addRoom(b, o0, w0, o1, w1, wall, "ticket_office", clear);
        int deskLook = officeRight ? (along + 2) % 4 : along; // toward the window
        b.fitting(doorSide, 2, mid, FurnitureTags.DESK, deskLook, Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), officeRoom);
        if (o1 - o0 >= 1)
            b.fitting(doorSide + in, 2, mid, FurnitureTags.CHAIR, deskLook,
                    stair(kind.bench(), officeRight ? uPlus : uMinus), officeRoom);
        for (int w = w0 + 1; w <= w1; w++)
            if (o1 - o0 >= 2 || w != mid)
                b.fitting(end, 2, w, w == w1 ? FurnitureTags.CABINET : FurnitureTags.BOOKSHELF, deskLook,
                        w == w1 ? Blocks.BARREL.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState(), officeRoom);
    }

    private static int addRoom(Builder b, int u0, int w0, int u1, int w1, int wall, String use, Set<Long> keep) {
        Place p = b.p;
        int xa = p.wx(u0, w0), xb = p.wx(u1, w1), za = p.wz(u0, w0), zb = p.wz(u1, w1);
        b.plan.rooms.add(new Room(Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb), p.bed() + b.lift + 2, wall,
                use, keep));
        return b.plan.rooms.size() - 1;
    }

    /** A lamp on the forecourt: a street lamp from the pool where a mod fills it, else the kind's lamp on its post. */
    private static void lampPost(Builder b, StationKinds.Station kind, int u, int w) {
        List<Material> pool = MaterialTags.resolve(MaterialTags.LIGHT_STREET_LAMP);
        if (!pool.isEmpty()) {
            Material lamp = pool.get((int) Math.floorMod(RoomFiles.mix(b.seed, b.p.wx(u, w), b.p.wz(u, w)), (long) pool.size()));
            Material post = me.daddychurchill.CityWorld.Support.RoadKit.lampPost(lamp);
            for (int y = 2; y <= 5; y++)
                b.put(u, y, w, post != null && y < 5 ? post.getBlockState() : lamp.getBlockState(), true, null);
            return;
        }
        for (int y = 2; y <= 4; y++)
            b.put(u, y, w, kind.lampPost());
        b.put(u, 5, w, kind.lamp());
    }

    // ============================================================================================= block states

    static Direction dir(int move) {
        return switch (move & 3) {
            case 0 -> Direction.EAST;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    private static boolean joinsByItself(BlockState state) {
        return state != null && (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock);
    }

    /** A stairs-like block with its high side toward {@code back}; any other block as it is. */
    private static BlockState stair(BlockState state, Direction back) {
        return state != null && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, back) : state;
    }

    private static BlockState slab(BlockState state, boolean top) {
        return state != null && state.hasProperty(BlockStateProperties.SLAB_TYPE)
                ? state.setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM) : state;
    }

    private static BlockState slabOrBlock(BlockState state) {
        return slab(state, false);
    }

    private static BlockState hanging(BlockState lamp) {
        return lamp != null && lamp.hasProperty(BlockStateProperties.HANGING)
                ? lamp.setValue(BlockStateProperties.HANGING, true) : lamp;
    }

    private static BlockState door(BlockState door, Direction inward, DoubleBlockHalf half) {
        BlockState state = door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, half);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, inward);
        if (state.hasProperty(BlockStateProperties.DOOR_HINGE))
            state = state.setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT);
        if (state.hasProperty(BlockStateProperties.OPEN))
            state = state.setValue(BlockStateProperties.OPEN, false);
        return state;
    }

    /** A standing sign facing the way of move {@code facing}; a block that is no standing sign as it is. */
    private static BlockState sign(BlockState sign, int facing) {
        // the sign's rotation: 0 faces south, 4 west, 8 north, 12 east
        int rotation = switch (facing & 3) {
            case 0 -> 12;
            case 1 -> 0;
            case 2 -> 4;
            default -> 8;
        };
        return sign.hasProperty(BlockStateProperties.ROTATION_16) ? sign.setValue(BlockStateProperties.ROTATION_16, rotation) : sign;
    }

    private static SignBlockEntity signOf(BlockPos pos, BlockState state, String[] lines) {
        SignBlockEntity sign = new SignBlockEntity(pos, state);
        write(sign, lines);
        return sign;
    }

    private static void write(SignBlockEntity sign, String[] lines) {
        SignText front = sign.getFrontText(), back = sign.getText(false);
        for (int n = 0; n < lines.length && n < SignText.LINES; n++) {
            Component line = Component.literal(lines[n] == null ? "" : me.daddychurchill.CityWorld.Support.WorldText.written().sign(lines[n]));
            front = front.setMessage(n, line);
            back = back.setMessage(n, line);
        }
        sign.frontText = front;
        sign.backText = back;
    }

    /** What may be cleared from inside a station: what grows, never what was placed (a furniture piece's light cell). */
    private static boolean grewIn(BlockState state) {
        if (state.isAir() || state.is(Blocks.LIGHT))
            return false;
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)
                || state.canBeReplaced() && state.getFluidState().isEmpty() || state.is(Blocks.SNOW)
                || state.getBlock() instanceof net.minecraft.world.level.block.BushBlock; // a mushroom, a flower
    }

    /** The ground's top block under any tree, plant or water on it. */
    private static int groundTop(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int top, int bz, int floor) {
        int y = top;
        while (y > floor + 1) {
            BlockState s = chunk.getBlockState(cursor.set(bx, y, bz));
            if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.canBeReplaced())
                y--;
            else
                break;
        }
        return y;
    }

    private static long columnKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    // ==================================================================================== the railways' stations

    /** A line's two stations as they are worked out: the plan of each, and what each way out would give. */
    private static final class Memo {
        final Object[] plan = new Object[2], kind = new Object[2];
        final Map<Integer, int[]> fits = new java.util.concurrent.ConcurrentHashMap<>();
    }

    /**
     * By line, and never the line's keeper: the entry goes when the line does (a world closed, its railways dropped),
     * and a plan holds nothing of the line.
     */
    private static final Map<Railways.Link, Memo> MEMO = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Object NONE = new Object();

    private static Memo memo(Railways.Link link) {
        return MEMO.computeIfAbsent(link, l -> new Memo());
    }

    /** Whether this world's stations are built by kind at all ({@code cities.railways.stations}, and a kind to build). */
    private static boolean on(CityWorldGenerator context, Railways railways) {
        return context != null && context.roadKinds && railways.stationKinds() && StationKinds.offered() > 0;
    }

    /** A station of a railway line, as a place: {@code end} 0 is the line's first station, 1 its last. */
    public static Place placeOf(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        int n = link.cells(), len = Railways.STATION_LEN;
        int c = end == 0 ? 0 : n - 1, in = end == 0 ? 1 : -1;
        int along = Railways.moveOf(link.x()[c + in] - link.x()[c], link.z()[c + in] - link.z()[c]);
        int side = end == 0 ? link.platformA() : link.platformB();
        int twin = link.twinX() * Railways.DX[side] + link.twinZ() * Railways.DZ[side];
        boolean[] deck = new boolean[len];
        for (int u = 0; u < len; u++)
            deck[u] = link.kind()[c + in * u] == Railways.Kind.VIADUCT;
        CitySites.Site here = end == 0 ? link.a() : link.b(), there = end == 0 ? link.b() : link.a();
        String name = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context, here.centreX() >> 4, here.centreZ() >> 4);
        String to = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context, there.centreX() >> 4, there.centreZ() >> 4);
        // the ground past the buffers: free where it is not the city's, a highway's or water
        int behind = 0;
        CitySites sites = railways.sitesForSurvey();
        int lo = Math.min(0, twin) - 4, hi = Math.max(0, twin) + 4;
        past: for (; behind < 3; behind++)
            for (int w = lo; w <= hi; w += 2) {
                int x = link.x()[c] - (behind + 1) * Railways.DX[along] + w * Railways.DX[side];
                int z = link.z()[c] - (behind + 1) * Railways.DZ[along] + w * Railways.DZ[side];
                if (sites.isCityChunk(x >> 4, z >> 4) || railways.wetAt(x, z) || railways.onRoad(x, z, 2))
                    break past;
            }
        return new Place(link.x()[c], link.z()[c], along, side, twin, link.bed()[c], len, deck, true, behind, name, to);
    }

    /** The kind dealt to a line's station, or null (the plain platform). */
    static StationKinds.Station kindOf(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        Memo memo = memo(link);
        Object known = memo.kind[end];
        if (known == null)
            memo.kind[end] = known = java.util.Objects.requireNonNullElse(dealt(context, railways, link, end), NONE);
        return known == NONE ? null : (StationKinds.Station) known;
    }

    private static StationKinds.Station dealt(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        if (!on(context, railways))
            return null;
        int n = link.cells(), c = end == 0 ? 0 : n - 1, in = end == 0 ? 1 : -1;
        // a station in a bore or across a road is none of these: the plain platform
        for (int u = 0; u < Railways.STATION_LEN; u++) {
            Railways.Kind kind = link.kind()[c + in * u];
            if (kind == Railways.Kind.BORE || kind == Railways.Kind.LEVEL || link.bed()[c + in * u] != link.bed()[c])
                return null;
        }
        CitySites.Site here = end == 0 ? link.a() : link.b();
        return StationKinds.at(context, here.districts(), link.twin() ? 2 : 1, true, link.x()[c], link.z()[c]);
    }

    /**
     * What stands behind the platform with the way out at {@code doorU}: {rows clear to build on, 1 where the land
     * takes a building}. The rows are free of the city's ground, of a highway and of water; a building wants land
     * within a few blocks of its floor at its corners and its middle (read exactly: five columns, 4 to 5 ms each,
     * once a station and way out).
     */
    private static int[] fit(CityWorldGenerator context, Railways railways, Railways.Link link, int end, Place place,
            StationKinds.Station kind, int doorU) {
        Memo memo = memo(link);
        int[] known = memo.fits.get(end * 1000 + doorU);
        if (known != null)
            return known;
        StationKinds.Kind k = kind.kind();
        int depth = kind.house() ? k.building().depth() : kind.shelter() ? 2 : 0;
        int want = depth + k.forecourt().depth();
        int length = kind.house() ? Math.min(k.building().length(), place.length() - 2) : 9;
        // along the platform: the building's own length, its forecourt's two more either side, and one for luck
        int first = kind.house() ? firstOf(place.length(), length, doorU) : doorU - length - 2;
        int u0 = Math.max(-2, first - 3), u1 = Math.min(place.length() + 1, (kind.house() ? first + length - 1 : doorU + length + 2) + 3);
        CitySites sites = railways.sitesForSurvey();
        int clear = 0, w0 = place.near() + 5;
        // (a highway's verge wants the slope's room too; in the city's own chunks the slope is simply not made)
        int why = 0;
        rows: for (; clear < want; clear++) {
            int w = w0 + clear;
            for (int u = u0; u <= u1; u += 3) {
                int x = place.wx(u, w), z = place.wz(u, w);
                why = sites.isCityChunk(x >> 4, z >> 4) ? 1 : railways.wetAt(x, z) ? 2 : railways.onRoad(x, z, SKIRT) ? 3 : 0;
                if (why != 0)
                    break rows;
            }
        }
        // the land under it, at its corners and its middle: within what is cut or built up for a station
        int ok = 1, worst = 0;
        int[] behind = behind(kind, clear, true);
        int deep = (behind[0] == 1 ? depth : behind[1] == 1 ? 2 : 0) + (behind[0] == 1 ? behind[2] : Math.max(0, behind[2] - 2));
        deep = Math.max(deep, behind[2]);
        if (deep > 0) {
            int b0 = kind.house() ? first : Math.max(0, doorU - 4), b1 = kind.house() ? b0 + length - 1 : Math.min(place.length() - 1, doorU + 10);
            int level = place.bed() + 1;
            for (int[] at : new int[][] { { b0, w0 }, { b1, w0 }, { b0, w0 + deep - 1 }, { b1, w0 + deep - 1 },
                    { (b0 + b1) / 2, w0 + deep / 2 } }) {
                int ground = railways.exactGround(place.wx(at[0], at[1]), place.wz(at[0], at[1]));
                if (Math.abs(ground - level) > Math.abs(worst))
                    worst = ground - level;
                if (ground > level + MAX_CUT || ground < level - MAX_FILL)
                    ok = 0;
            }
        }
        // {rows to build on, whether the land takes it, what stopped the rows, the land's furthest from the floor,
        // the rows that were free}; land that does not take it: neither a building nor a forecourt, the platforms alone
        int[] made = { ok == 0 ? 0 : clear, ok, why, worst, clear };
        memo.fits.putIfAbsent(end * 1000 + doorU, made);
        return made;
    }

    /**
     * How many cells a footpath that leaves this station at cell {@code start} of the line lies inside the station
     * before it is on open ground: through the building's doors and across the forecourt where it leaves across the
     * platform ({@code across}), past the head platform where it leaves by the platform's end. Two, as it always
     * was, for a plain platform.
     */
    static int lead(CityWorldGenerator context, Railways railways, Railways.Link link, int end, int start, boolean across) {
        return leadAndHeld(context, railways, link, end, start, across)[0];
    }

    /**
     * {cells of such a path before it may turn, how many of those lie on the station's own floor, 1 where the kind's
     * building has no room at this way out}: the second are level with the platform and are not laid (the station's
     * floor is there), and the path's grade begins after them; the third makes another way out the better one.
     */
    static int[] leadAndHeld(CityWorldGenerator context, Railways railways, Railways.Link link, int end, int start,
            boolean across) {
        StationKinds.Station kind = kindOf(context, railways, link, end);
        if (kind == null)
            return new int[] { 2, 0, 0 };
        Place place = placeOf(context, railways, link, end);
        if (!across)
            return kind.kind().platform().head() && place.behind() >= 3 ? new int[] { 4, 3, 0 } : new int[] { 2, 0, 0 };
        int doorU = Math.max(3, Math.min(place.length() - 4, Math.abs(start - (end == 0 ? 0 : link.cells() - 1))));
        int[] fit = fit(context, railways, link, end, place, kind, doorU);
        int[] behind = behind(kind, fit[0], fit[1] == 1);
        return new int[] { behind[3], behind[4], kind.house() && behind[0] == 0 || kind.shelter() && behind[1] == 0 ? 1 : 0 };
    }

    /** {house, shelter, forecourt depth, lead, held} for a kind with {@code clearDepth} rows free behind its platform. */
    private static int[] behind(StationKinds.Station kind, int clearDepth, boolean building) {
        StationKinds.Kind k = kind.kind();
        boolean house = kind.house() && building && clearDepth >= k.building().depth() + 1;
        boolean shelter = kind.shelter() && building && clearDepth >= 2;
        int court = Math.max(0, Math.min(k.forecourt().depth(), clearDepth - (house ? k.building().depth() : 0)));
        int held = house ? k.building().depth() + court : court;
        // (two cells past the station's floor before the path may turn, as it had two past a plain platform)
        return new int[] { house ? 1 : 0, shelter ? 1 : 0, court, held + 2, held };
    }

    private static int leadOf(StationKinds.Station kind, int clearDepth, boolean building) {
        return behind(kind, clearDepth, building)[3];
    }

    /** Whether a station of this kind has a building or a forecourt: its footpath then leaves by its door if it can. */
    static boolean hasFront(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        StationKinds.Station kind = kindOf(context, railways, link, end);
        return kind != null && (kind.house() || kind.kind().forecourt().depth() > 0);
    }

    /** The station at one end of a line, laid out; null where the plain platform is built. */
    static Plan planFor(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        Memo memo = memo(link);
        Object known = memo.plan[end];
        if (known != null)
            return known == NONE ? null : (Plan) known;
        Plan made = null;
        StationKinds.Station kind = kindOf(context, railways, link, end);
        if (kind != null) {
            Place place = placeOf(context, railways, link, end);
            // the way out is where the footpath leaves the platform (worked out first, and outside any lock of ours)
            int[] first = RailwayDrawing.pathStart(context, railways, link, end);
            int doorU = place.length() / 2;
            if (first != null && first[2] == place.side())
                doorU = place.u(first[0], first[1]);
            doorU = Math.max(3, Math.min(place.length() - 4, doorU));
            int[] fit = fit(context, railways, link, end, place, kind, doorU);
            made = plan(context.getWorldSeed(), kind, place, doorU, fit[0], fit[1] == 1, 0, false,
                    me.daddychurchill.CityWorld.Support.BuildingSigns.railwayNamed(context, place),
                    RailRuin.at(context, place.x() >> 4, place.z() >> 4));
            made.note = fit[4] + " rows free behind the platform"
                    + (fit[2] == 1 ? ", then the city's ground" : fit[2] == 2 ? ", then water" : fit[2] == 3 ? ", then a highway" : "")
                    + "; the land there " + (fit[3] == 0 ? "level with" : Math.abs(fit[3]) + (fit[3] > 0 ? " over" : " under"))
                    + " the floor" + (fit[1] == 0 ? " (too far: the platforms alone)" : "");
        }
        synchronized (memo) {
            if (memo.plan[end] == null)
                memo.plan[end] = made == null ? NONE : made;
            known = memo.plan[end];
        }
        return known == NONE ? null : (Plan) known;
    }

    /** Whether a chunk is near enough a line's station for any of it to be there. */
    private static boolean near(Railways.Link link, int end, int x0, int z0, int x1, int z1) {
        int n = link.cells();
        int a = end == 0 ? 0 : n - 1, b = end == 0 ? Railways.STATION_LEN - 1 : n - Railways.STATION_LEN;
        return x1 >= Math.min(link.x()[a], link.x()[b]) - REACH && x0 <= Math.max(link.x()[a], link.x()[b]) + REACH
                && z1 >= Math.min(link.z()[a], link.z()[b]) - REACH && z0 <= Math.max(link.z()[a], link.z()[b]) + REACH;
    }

    /** Which of a line's two stations are built by kind: the plain platform is not drawn for those. */
    static boolean[] replaces(CityWorldGenerator context, Railways railways, Railways.Link link) {
        return new boolean[] { kindOf(context, railways, link, 0) != null, kindOf(context, railways, link, 1) != null };
    }

    /** As a chunk is filled, after the lines are drawn through it: every station's share of it. */
    static void draw(CityWorldGenerator context, Railways railways, ChunkAccess chunk, List<Railways.Link> links) {
        ChunkPos pos = chunk.getPos();
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ();
        for (Railways.Link link : links)
            for (int end = 0; end < 2; end++) {
                if (!near(link, end, x0, z0, x0 + 15, z0 + 15))
                    continue;
                Plan plan = planFor(context, railways, link, end);
                if (plan != null)
                    plan.fill(chunk, !railways.sitesForSurvey().isCityChunk(x0 >> 4, z0 >> 4));
            }
    }

    /** After decoration, with the lines' own sweep. */
    static void sweep(CityWorldGenerator context, Railways railways, WorldGenLevel level, ChunkAccess chunk,
            List<Railways.Link> links) {
        ChunkPos pos = chunk.getPos();
        int x0 = pos.getMinBlockX() - 16, z0 = pos.getMinBlockZ() - 16;
        for (Railways.Link link : links)
            for (int end = 0; end < 2; end++) {
                if (!near(link, end, x0, z0, x0 + 47, z0 + 47))
                    continue;
                Plan plan = planFor(context, railways, link, end);
                if (plan != null)
                    plan.sweep(context, level, chunk, !railways.sitesForSurvey().isCityChunk(pos.getMinBlockX() >> 4, pos.getMinBlockZ() >> 4));
            }
    }

    /** Whether a station stands on this column: a footpath is not laid there. */
    static boolean owns(CityWorldGenerator context, Railways railways, Railways.Link link, int end, int x, int z) {
        if (!near(link, end, x, z, x, z))
            return false;
        Plan plan = planFor(context, railways, link, end);
        return plan != null && plan.owns(x, z);
    }

    /**
     * Whether a station of this line could reach into this square of blocks, by the most any kind may build
     * ({@link LinearWorks}: no kind is asked for, so nothing is planned to answer).
     */
    static boolean mayReach(Railways.Link link, int x0, int z0, int x1, int z1, int margin) {
        return near(link, 0, x0 - margin, z0 - margin, x1 + margin, z1 + margin)
                || near(link, 1, x0 - margin, z0 - margin, x1 + margin, z1 + margin);
    }
}
