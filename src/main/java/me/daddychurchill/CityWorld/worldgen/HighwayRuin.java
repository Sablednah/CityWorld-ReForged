package me.daddychurchill.CityWorld.worldgen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The highways between cities apart, where nobody has looked after them (8.2, {@code decay.highways}): the surface
 * broken up and coming up green, its lines faded, pieces out of the sides of its bridges, railings and the middle's
 * barrier down in places, its tunnels' lining and lamps falling, half its signs gone. A stretch in so many is spared
 * ({@code decay.oddsOfPristineRoad}), as a city's streets are. On CityWorld's own land a highway is made of streets
 * ({@code Plats/RoadLot}) and has always decayed as they do; on vanilla land it was as new in an Apocalypse.
 *
 * <p>As on the railways every answer is by the place alone ({@link RailRuin}): a highway is swept again from each chunk
 * beside the one it lies in, in whatever order they come, and must find the same pieces gone every time.
 */
public final class HighwayRuin {

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), COBBLE = Blocks.COBBLESTONE.defaultBlockState(),
            HALF = Blocks.COBBLESTONE_SLAB.defaultBlockState();
    /** One piece at most is out of a bridge in this many blocks of it; and how long a stretch is that is spared or is not. */
    private static final int BITE_EVERY = 40, STRETCH = 48;

    private final int minX, minZ;
    private final List<Highways.Link> links;
    private final double reach;
    /** What has become of the nine chunks round (and with) the one being decorated; null: roads are whole there. */
    private final RailRuin[] ruins = new RailRuin[9];
    private final double[] whole = new double[9];
    /** The columns of a bridge that are gone: 1 its surface only, 2 all of it. */
    private final Map<Long, Integer> bites = new HashMap<>();

    private HighwayRuin(List<Highways.Link> links, double reach, int chunkX, int chunkZ) {
        this.links = links;
        this.reach = reach;
        this.minX = (chunkX - 1) << 4;
        this.minZ = (chunkZ - 1) << 4;
    }

    /** The ruin round a chunk, or null where all nine chunks' roads are as built. */
    static HighwayRuin of(CityWorldGenerator context, List<Highways.Link> links, double reach, int chunkX, int chunkZ) {
        HighwayRuin made = new HighwayRuin(links, reach, chunkX, chunkZ);
        boolean any = false;
        for (int k = 0; k < 9; k++) {
            int cx = chunkX + k / 3 - 1, cz = chunkZ + k % 3 - 1;
            made.ruins[k] = RailRuin.road(context, cx, cz);
            made.whole[k] = context.oddsOfPristineRoadAt(cx, cz);
            any |= made.ruins[k] != null;
        }
        if (!any)
            return null;
        for (Highways.Link link : links)
            made.bite(context, link);
        return made;
    }

    /** Whether one of a highway's signs or gantries at this place has gone. */
    static boolean signGone(CityWorldGenerator context, int x, int z) {
        RailRuin ruin = RailRuin.road(context, x >> 4, z >> 4);
        return ruin != null && ruin.lost(x, 0, z, 0.5);
    }

    private static long id(Highways.Link link) {
        int last = link.x().length - 1;
        return BlockPos.asLong((int) Math.floor(link.x()[0]), 0, (int) Math.floor(link.z()[0])) * 31
                + BlockPos.asLong((int) Math.floor(link.x()[last]), 0, (int) Math.floor(link.z()[last]));
    }

    private static boolean spared(RailRuin ruin, double whole, Highways.Link link, double along) {
        return ruin.spared(id(link), (int) Math.floor(along / STRETCH), whole);
    }

    /** The pieces out of the sides of one highway's bridges near these chunks: never past its middle, so there is a way by. */
    private void bite(CityWorldGenerator context, Highways.Link link) {
        long id = id(link);
        int n = link.x().length, clear = 8 / Highways.STEP;
        for (int s = 0; (s + 1) * BITE_EVERY < link.length(); s++) {
            int c = (s * BITE_EVERY + BITE_EVERY / 2) / Highways.STEP;
            if (link.x()[c] < minX - 40 || link.x()[c] > minX + 87 || link.z()[c] < minZ - 40 || link.z()[c] > minZ + 87
                    || link.kind()[c] != Highways.Kind.BRIDGE)
                continue;
            int cx = (int) Math.floor(link.x()[c]) >> 4, cz = (int) Math.floor(link.z()[c]) >> 4;
            RailRuin ruin = RailRuin.road(context, cx, cz);
            int[] bite = ruin == null ? null : ruin.bite(id, s, BITE_EVERY - 16);
            if (bite == null)
                continue;
            int along = s * BITE_EVERY + 8 + bite[0], i = along / Highways.STEP;
            boolean bridge = i >= clear && i < n - clear && !spared(ruin, context.oddsOfPristineRoadAt(cx, cz), link, along);
            for (int j = i - clear; bridge && j <= i + clear; j++)
                bridge = link.kind()[j] == Highways.Kind.BRIDGE;
            if (!bridge)
                continue;
            double hx = link.x()[i + 2] - link.x()[i - 2], hz = link.z()[i + 2] - link.z()[i - 2], l = Math.hypot(hx, hz);
            if (l == 0)
                continue;
            double nx = (bite[1] == 0 ? -hz : hz) / l, nz = (bite[1] == 0 ? hx : -hx) / l, out = link.halfAt(along) + 0.5;
            double mx = link.x()[i] + nx * out, mz = link.z()[i] + nz * out;
            int deep = bite[2] + 1 + (link.dualAt(along) ? 1 : 0);
            for (int x = (int) Math.floor(mx) - deep - 1; x <= mx + deep + 1; x++)
                for (int z = (int) Math.floor(mz) - deep - 1; z <= mz + deep + 1; z++) {
                    double away = Math.hypot(x + 0.5 - mx, z + 0.5 - mz);
                    if (!ruin.bitten(away, deep, x, z)
                            || (x + 0.5 - link.x()[i]) * nx + (z + 0.5 - link.z()[i]) * nz < 0.75)
                        continue;
                    var near = Highways.nearestDeck(links, x + 0.5, z + 0.5, reach);
                    if (near != null && near.link() == link && near.kind() == Highways.Kind.BRIDGE)
                        bites.put(BlockPos.asLong(x, 0, z), away > deep - 1 ? 1 : 2);
                }
        }
    }

    /** What has become of the road in the chunk of this column (one of the nine); null: it is as built. */
    RailRuin at(int x, int z) {
        return ruins[((x - minX) >> 4) * 3 + ((z - minZ) >> 4)];
    }

    /** Whether the trees are left over the road at this column ({@link RailRuin#overgrown}). */
    boolean overgrown(int x, int z) {
        RailRuin ruin = at(x, z);
        return ruin != null && ruin.overgrown();
    }

    /** How many of the places where a tree may stand have one in a wood: at the road's edges, down its middle, in a lane. */
    private static final double TREES_BESIDE = 0.75, TREES_BETWEEN = 0.6, TREES_IN_LANE = 0.18;

    /** Notes the trees that have come up through the road, once this column of it is worn ({@link RailRuin#sprout}). */
    void sprout(WorldGenLevel level, int x, int z, Highways.Near near, int deck, boolean step, double deckEdge, boolean median,
            List<BlockPos> into) {
        RailRuin ruin = at(x, z);
        double d = near.distance();
        if (ruin == null || near.kind() != Highways.Kind.GROUND || d > deckEdge + 1)
            return;
        BlockPos foot = new BlockPos(x, deck + 1, z);
        // (a half block on the road is lifted out of its way)
        boolean half = step && level.getBlockState(foot).getBlock() instanceof SlabBlock;
        int noted = into.size();
        ruin.sprout(level, half ? foot.above() : foot, median ? TREES_BETWEEN : d > deckEdge - 2 ? TREES_BESIDE : TREES_IN_LANE, into);
        if (half && into.size() > noted) {
            level.setBlock(foot, AIR, 2);
            into.set(noted, foot);
        }
    }

    /** Whether the deck of a bridge is gone at this column: it is not laid again. */
    boolean gone(int x, int z) {
        return bites.containsKey(BlockPos.asLong(x, 0, z));
    }

    /** Whether what lies on the road at this column stays when the road is swept: what grows there, rubble, snow. */
    boolean stays(BlockState there, Highways.Kind kind, int x, int z) {
        RailRuin ruin = at(x, z);
        return ruin != null && (RailRuin.mayStand(there) || kind == Highways.Kind.TUNNEL && littered(ruin, x, z)
                && (there.is(COBBLE.getBlock()) || there.is(HALF.getBlock()) || there.is(Blocks.MOSSY_COBBLESTONE)));
    }

    private static boolean littered(RailRuin ruin, int x, int z) {
        return ruin.lost(x, 1, z, 0.04);
    }

    /** Whether the railing or the barrier at this column is down. */
    private boolean railGone(int x, int z) {
        if (gone(x, z))
            return true;
        RailRuin ruin = at(x, z);
        if (ruin == null || !ruin.edgeGoneAt(x, z))
            return false;
        var near = Highways.nearestDeck(links, x + 0.5, z + 0.5, reach);
        return near == null || !spared(ruin, whole[((x - minX) >> 4) * 3 + ((z - minZ) >> 4)], near.link(), near.along());
    }

    private static boolean clear(BlockState above) {
        return above.isAir() || above.canBeReplaced() && above.getFluidState().isEmpty();
    }

    /**
     * What the years have left of one column of the finished road, in the chunk being decorated.
     *
     * @param deck      the y of its deck's whole block, {@code step} whether a slab lies on that
     * @param deckEdge  how far from the middle the roadway ends and the kerb begins
     * @param roof      in a tunnel or a tube, the y of the first block over the road here
     * @param median    the kerb down the middle of a wide road, {@code barrier} where the barrier stands on it
     */
    void wear(WorldGenLevel level, int x, int z, Highways.Near near, int deck, boolean step, double deckEdge, int roof,
            boolean median, boolean barrier, BlockState pavement, BlockState slab, BlockState lines, BlockState lineSlab) {
        RailRuin ruin = at(x, z);
        if (ruin == null)
            return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double d = near.distance();
        Highways.Kind kind = near.kind();
        int top = deck + (step ? 1 : 0);
        boolean onRoad = d <= deckEdge + 1, kerb = d > deckEdge || median, bridge = kind == Highways.Kind.BRIDGE;
        Integer bite = bites.get(BlockPos.asLong(x, 0, z));
        if (bite != null) {
            for (int y = top + 1; y >= deck - (bite == 2 ? 1 : 0); y--)
                if (!level.getBlockState(cursor.set(x, y, z)).isAir())
                    level.setBlock(cursor, AIR, 2);
            return;
        }
        // the railing and the barrier first: one that stands in a stretch that was spared may have lost its neighbour
        if (onRoad && (bridge && d > deckEdge || barrier)) {
            BlockState post = level.getBlockState(cursor.set(x, top + 1, z));
            if (post.getBlock() instanceof WallBlock) {
                BlockState now = post;
                if (railGone(x, z))
                    now = AIR;
                else {
                    for (Direction side : Direction.Plane.HORIZONTAL)
                        if (railGone(x + side.getStepX(), z + side.getStepZ()))
                            now = RailRuin.endAt(now, side);
                    now = ruin.aged(now, x, top + 1, z);
                }
                if (now != post)
                    level.setBlock(cursor, now, 2);
            }
        }
        if (spared(ruin, whole[4], near.link(), near.along()))
            return;
        boolean covered = false;
        if (kind == Highways.Kind.TUNNEL || kind == Highways.Kind.TUBE) {
            covered = !level.getBlockState(cursor.set(x, d > deckEdge + 1 ? deck + 1 : roof, z)).isAir();
            if (covered)
                lining(level, cursor, ruin, x, z, deck, top, onRoad ? roof : Integer.MAX_VALUE, kind == Highways.Kind.TUNNEL);
        }
        if (bridge)
            under(level, cursor, ruin, x, z, deck, onRoad);
        if (!onRoad)
            return;

        BlockState on = level.getBlockState(cursor.set(x, deck, z));
        BlockState over = level.getBlockState(cursor.set(x, deck + 1, z));
        boolean ground = kind == Highways.Kind.GROUND || kind == Highways.Kind.TUNNEL && !covered;
        BlockPos at = new BlockPos(x, deck, z);
        if (kerb) {
            if (!on.is(Blocks.SMOOTH_STONE) || barrier || !step && !clear(over) || bridge && !median)
                return;
            if (!covered && !step && ruin.overgrown(x, z, median ? 1.6 : 0.8)) {
                BlockState[] tuft = ruin.tuft(x, z);
                level.setBlock(at, tuft[0], 2);
                if (over.isAir() && !tuft[1].isAir())
                    level.setBlock(at.above(), tuft[1], 2);
            } else if (ground && ruin.lost(x, deck, z, 0.12)) {
                if (step && over.is(Blocks.SMOOTH_STONE) && clear(level.getBlockState(cursor.set(x, deck + 2, z))))
                    level.setBlock(at.above(), AIR, 2);
                else if (!step)
                    lay(level, at, HALF);
            }
            return;
        }
        // only what is the road's own: not the rails of a crossing, nor what somebody else laid in it
        boolean painted = on.is(lines.getBlock()) || step && lineSlab != null && over.is(lineSlab.getBlock()) && lineSlab.getBlock() != slab.getBlock();
        if (!on.is(pavement.getBlock()) && !on.is(lines.getBlock())
                || (step ? !(over.getBlock() instanceof SlabBlock) && !over.is(pavement.getBlock())
                        || !clear(level.getBlockState(cursor.set(x, deck + 2, z))) : !clear(over)))
            return;
        boolean broken = ruin.broken(x, z);
        BlockState soil = covered ? null : ground ? ruin.soil(level, at, broken)
                : bridge && ruin.overgrown(x, z, 0.5) ? ruin.tuft(x, z)[0] : null;
        if (soil != null && soil.is(BlockTags.BASE_STONE_OVERWORLD))
            soil = COBBLE; // (bare rock in a deck is taken for a hole a lake dug, and the deck laid again)
        if (soil != null) {
            level.setBlock(at, soil, 2);
            if (step)
                level.setBlock(at.above(), AIR, 2);
            ruin.plant(level, at.above(), true);
        } else if (broken) {
            double how = ruin.how(x, z);
            BlockState worn = ruin.aged(pavement, x, deck, z);
            if (how < 0.4) { // a pothole
                if (step)
                    level.setBlock(at.above(), AIR, 2);
                else
                    lay(level, at, HALF);
            } else if (step)
                level.setBlock(at.above(), HALF, 2);
            else
                level.setBlock(at, worn != pavement ? worn : how < 0.65 && ground ? Blocks.GRAVEL.defaultBlockState() : COBBLE, 2);
        } else {
            if (painted && ruin.faded(x, z)) {
                if (step)
                    level.setBlock(at.above(), slab, 2);
                else
                    level.setBlock(at, pavement, 2);
            }
            if (!step && !covered)
                ruin.plant(level, at.above(), false);
        }
        if (covered && !broken && littered(ruin, x, z) && level.getBlockState(cursor.set(x, top + 1, z)).isAir())
            level.setBlock(cursor, ruin.rubble(null, x, top + 1, z), 2);
    }

    /** Lays a half block in the road; a layer of snow on what was there does not stay in the air over it. */
    private static void lay(WorldGenLevel level, BlockPos at, BlockState half) {
        level.setBlock(at, half, 2);
        if (!level.getBlockState(at.above()).isAir())
            level.setBlock(at.above(), AIR, 2);
    }

    /** A tunnel's arch: bricks cracked, mossy or fallen, lamps out, cobwebs. A tube holds the sea back: only its lamps. */
    private static void lining(WorldGenLevel level, BlockPos.MutableBlockPos cursor, RailRuin ruin, int x, int z, int deck, int top,
            int roof, boolean tunnel) {
        for (int y = top + 1; y <= deck + 10; y++) {
            BlockState was = level.getBlockState(cursor.set(x, y, z));
            boolean brick = was.is(Blocks.STONE_BRICKS);
            if (!brick && !was.is(Blocks.SEA_LANTERN))
                continue;
            BlockState now = !brick ? ruin.lamp(was, x, y, z) : tunnel && y == roof && ruin.sheetLost(x, y, z, 0.12) ? AIR
                    : tunnel ? ruin.aged(was, x, y, z) : was;
            if (now != was)
                level.setBlock(cursor, now, 2);
        }
        // (over what is swept off the road: five blocks of it)
        if (tunnel && roof != Integer.MAX_VALUE && roof - 1 > deck + 5 && ruin.lost(x, roof, z, 0.05)
                && level.getBlockState(cursor.set(x, roof - 1, z)).isAir() && !level.getBlockState(cursor.set(x, roof, z)).isAir())
            level.setBlock(cursor.set(x, roof - 1, z), Blocks.COBWEB.defaultBlockState(), 2);
    }

    /** A bridge from below: its piers' bricks, and vines down its sides from the column beside the deck. */
    private void under(WorldGenLevel level, BlockPos.MutableBlockPos cursor, RailRuin ruin, int x, int z, int deck, boolean onRoad) {
        if (onRoad) {
            for (int y = deck - 2; y > level.getMinBuildHeight(); y--) {
                BlockState was = level.getBlockState(cursor.set(x, y, z));
                if (!was.is(Blocks.STONE_BRICKS))
                    return;
                BlockState now = ruin.aged(was, x, y, z);
                if (now != was)
                    level.setBlock(cursor, now, 2);
            }
            return;
        }
        if (ruin.vine(x, z) == 0 || !level.getBlockState(cursor.set(x, deck, z)).isAir())
            return;
        for (Direction side : Direction.Plane.HORIZONTAL)
            if (!gone(x + side.getStepX(), z + side.getStepZ())
                    && level.getBlockState(cursor.set(x + side.getStepX(), deck, z + side.getStepZ())).is(Blocks.SMOOTH_STONE)) {
                ruin.hang(level, new BlockPos(x, deck, z), side);
                return;
            }
    }

    // ------------------------------------------------------------------------------ a street's bridge over water

    /**
     * What the years have left of a bridge that a street, or a highway on CityWorld's own land, crosses water by
     * ({@code Plats/RoadLot}: sixteen blocks wide, an edge and a railing down each side, its roadway of slabs on beams).
     * Beyond the one small hole a chunk that it always had: a piece out of its side, the roadway worn and broken, the
     * railing down in places.
     */
    public static void street(CityWorldGenerator context, SupportBlocks chunk, int chunkX, int chunkZ, boolean alongX, int low, int high) {
        RailRuin ruin = RailRuin.road(context, chunkX, chunkZ);
        if (ruin == null)
            return;
        int[] bite = ruin.bite(BlockPos.asLong(alongX ? 1 : 0, 0, alongX ? chunkZ : chunkX), alongX ? chunkX : chunkZ, 8);
        int deep = bite == null ? 0 : bite[2] + 1; // (never as far as the middle: there is a way by)
        for (int along = 0; along < 16; along++)
            for (int across = 0; across < 16; across++) {
                int x = alongX ? along : across, z = alongX ? across : along, wx = (chunkX << 4) + x, wz = (chunkZ << 4) + z;
                int top = high;
                while (top >= low && !isDeck(chunk.getActualBlock(x, top, z).getBlockData()))
                    top--;
                if (top < low)
                    continue;
                double away = bite == null ? 99 : Math.hypot(along - 4 - bite[0], across - (bite[1] == 0 ? 0 : 15));
                if (bite != null && ruin.bitten(away, deep, wx, wz)) {
                    for (int y = top + 1; y >= top - (away > deep - 1 ? 0 : 1); y--)
                        if (y == top + 1 || isDeck(chunk.getActualBlock(x, y, z).getBlockData()))
                            chunk.clearBlock(x, y, z);
                    continue;
                }
                if (across == 0 || across == 15) {
                    rail(chunk, ruin, x, top + 1, z, wx, wz, alongX, across, bite, deep, along);
                    continue;
                }
                BlockState deck = chunk.getActualBlock(x, top, z).getBlockData();
                if (!deck.hasProperty(BlockStateProperties.SLAB_TYPE) || !chunk.isEmpty(x, top + 1, z))
                    continue;
                boolean whole = deck.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE;
                if (whole && ruin.overgrown(wx, wz, 0.8)) {
                    BlockState[] tuft = ruin.tuft(wx, wz);
                    chunk.setBlockState(x, top, z, tuft[0]);
                    if (!tuft[1].isAir())
                        chunk.setBlockState(x, top + 1, z, tuft[1]);
                } else if (ruin.broken(wx, wz)) {
                    double how = ruin.how(wx, wz);
                    if (how < 0.3 && !whole && isDeck(chunk.getActualBlock(x, top - 1, z).getBlockData()))
                        chunk.clearBlock(x, top, z); // down to the beams
                    else
                        chunk.setBlockState(x, top, z, (how < 0.7 ? Blocks.COBBLESTONE_SLAB : Blocks.MOSSY_COBBLESTONE_SLAB)
                                .withPropertiesOf(deck));
                }
            }
    }

    private static boolean isDeck(BlockState there) {
        return there.getBlock() instanceof SlabBlock || there.is(Blocks.SMOOTH_STONE);
    }

    /** One post of a bridge's railing: down with its stretch, or its arm toward one that is taken in. */
    private static void rail(SupportBlocks chunk, RailRuin ruin, int x, int y, int z, int wx, int wz, boolean alongX, int across,
            int[] bite, int deep, int along) {
        BlockState post = chunk.getActualBlock(x, y, z).getBlockData();
        if (post.isAir() || post.canBeReplaced() || isDeck(post) || post.getLightEmission() > 0)
            return;
        if (ruin.edgeGoneAt(wx, wz)) {
            chunk.clearBlock(x, y, z);
            return;
        }
        BlockState now = post;
        for (int way = -1; way <= 1; way += 2) {
            int nx = wx + (alongX ? way : 0), nz = wz + (alongX ? 0 : way);
            boolean bitten = bite != null && (bite[1] == 0 ? 0 : 15) == across && along + way >= 0 && along + way <= 15
                    && ruin.bitten(Math.abs(along + way - 4 - bite[0]), deep, nx, nz);
            if (bitten || ruin.edgeGoneAt(nx, nz))
                now = RailRuin.endAt(now, alongX ? way < 0 ? Direction.WEST : Direction.EAST : way < 0 ? Direction.NORTH : Direction.SOUTH);
        }
        if (now != post)
            chunk.setBlockState(x, y, z, now);
    }
}
