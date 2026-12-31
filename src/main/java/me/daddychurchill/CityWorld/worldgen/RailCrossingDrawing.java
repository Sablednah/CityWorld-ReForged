package me.daddychurchill.CityWorld.worldgen;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkAccess;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.Railway;

/**
 * The drawing of a railway's crossings ({@link Crossings}), beside {@link RailwayDrawing}'s track and earthworks:
 * <ul>
 * <li>where two lines cross, or a line passes under a road, which of them draws a column and how high it may clear
 * ({@link Columns}): the upper is drawn first, the lower under it, and neither takes the other's deck;</li>
 * <li>a viaduct's piers at a crossing: beside a road's kerbs and in a dual carriageway's median, never on a
 * carriageway or another line's bed;</li>
 * <li>a level crossing's lamps, raised barriers, warning signs and stop lines ({@link #furnish}), and a level
 * crossing drawn on its own for a street of CityWorld's own land ({@link #levelCrossing});</li>
 * <li>the parapets of a road carried over a line's cutting ({@link #sweep}).</li>
 * </ul>
 */
public final class RailCrossingDrawing {

    private RailCrossingDrawing() {
    }

    /** How far from a rail a line's own works stand: its bed and shoulders, a viaduct's parapets, a bore's walls. */
    private static final double WORKS = 3.5;
    /** Two lines' beds this far apart or more in one column are one over the other. */
    private static final int LAYERED = 6;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState(),
            WALL = Blocks.STONE_BRICK_WALL.defaultBlockState(), POST = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(),
            LAMP = Blocks.LANTERN.defaultBlockState(), RED = Blocks.RED_NETHER_BRICK_WALL.defaultBlockState(),
            WHITE = Blocks.DIORITE_WALL.defaultBlockState();

    /**
     * Which line draws each column of a chunk, pass by pass. Most columns are one line's, the nearest (pass 0). Where
     * two lines reach one column, one's bed well over the other's (they cross), the upper is pass 0 and the lower pass
     * 1: the upper's bed, bank or viaduct is laid first and the lower's way made under it.
     */
    static final class Columns {

        private final Railways railways;
        private final List<Railways.Link> links;
        private final double[][] near;
        private final int[][] cell;
        private final int[] upper = new int[256], lower = new int[256];
        private final List<Highways.Link> roads;
        private boolean layered;
        /** The line, its cell and the column's distance from it, as {@link #at} last answered. */
        int link, cellIndex;
        double d;

        /**
         * @param near  per line, each column's distance from its nearest cell (either track); {@code Double.MAX_VALUE}
         *              out of its reach; a null row for a line that comes nowhere near
         * @param cell  per line, that cell
         * @param dist  each column's distance from the nearest cell of any line, and {@code owner}, whose
         */
        Columns(Railways railways, List<Railways.Link> links, double[][] near, int[][] cell, double[] dist, int[] owner,
                int minX, int minZ) {
            this.railways = railways;
            this.links = links;
            this.near = near;
            this.cell = cell;
            this.roads = railways.roadsTouching(minX, minZ, minX + 15, minZ + 15);
            for (int k = 0; k < 256; k++) {
                upper[k] = dist[k] == Double.MAX_VALUE ? -1 : owner[k];
                lower[k] = -1;
                if (upper[k] < 0 || links.size() < 2)
                    continue;
                int mine = bed(upper[k], k), other = -1;
                for (int l = 0; l < links.size(); l++)
                    if (l != upper[k] && near[l] != null && near[l][k] != Double.MAX_VALUE
                            && Math.abs(bed(l, k) - mine) >= LAYERED && (other < 0 || near[l][k] < near[other][k]))
                        other = l;
                if (other < 0)
                    continue;
                if (bed(other, k) > mine) {
                    lower[k] = upper[k];
                    upper[k] = other;
                } else
                    lower[k] = other;
                layered = true;
            }
        }

        private int bed(int l, int k) {
            return links.get(l).bed()[cell[l][k]];
        }

        int passes() {
            return layered ? 2 : 1;
        }

        /** Whether a line draws column {@code k} on this pass; which, by {@link #link}, {@link #cellIndex} and {@link #d}. */
        boolean at(int pass, int k) {
            int l = pass == 0 ? upper[k] : lower[k];
            if (l < 0)
                return false;
            link = l;
            cellIndex = cell[l][k];
            d = near[l][k];
            return true;
        }

        /**
         * The highest block the line drawing column {@code k} may clear or line over its bed at {@code y}: under the
         * works of a line that crosses over it, and under a road's deck that does, two below (each keeps its deck and
         * the block under it); {@code Integer.MAX_VALUE} under the open sky.
         */
        int limit(int pass, int k, int bx, int bz, int y) {
            int limit = Integer.MAX_VALUE;
            if (pass == 1 && near[upper[k]][k] <= WORKS)
                limit = bed(upper[k], k) - 2;
            int[] road = railways.roadAt(roads, bx, bz);
            if (road != null && road[0] >= y + 6)
                limit = Math.min(limit, road[0] - 2);
            return limit;
        }

        /**
         * Whether a column of the line's slopes is not its to cut or bank: a road's deck or kerb, another line's bed,
         * the ground under a line that crosses over it (which stands as that line's abutment, or holds its piers).
         */
        boolean keepsOff(int pass, int k, int bx, int bz) {
            int y = bed(link, k);
            // (a line well under this one is in its own covered way: this line's slopes pass over it)
            for (int l = 0; l < links.size(); l++)
                if (l != link && near[l] != null && near[l][k] <= WORKS && bed(l, k) > y - LAYERED)
                    return true;
            // (under a road's bridge the ground is the line's to shape: the deck is out of its reach)
            int[] road = railways.roadAt(roads, bx, bz);
            return road != null && !(road[2] == 1 && road[0] >= y + 6);
        }

        /**
         * Whether a viaduct's pier stands in this column of the cell being drawn: every {@code every} cells but over a
         * road and over another line, and at the cells a crossing asks for (outside a road's kerbs, in a dual
         * carriageway's median); never on a carriageway or its kerb, never on the bed of a line passing under.
         */
        boolean pier(int every, int k, int bx, int bz, int y) {
            Railways.Link line = links.get(link);
            Crossings.Made made = line.stats().made();
            int i = cellIndex;
            // (beside a road and over it too: the column's own test below keeps a pier off the carriageway)
            if (!(i % every == 0 && !made.noPier()[i]) && !made.pier()[i])
                return false;
            int[] road = railways.roadAt(roads, bx, bz);
            if (road != null && road[1] != 2 && road[0] < y)
                return false;
            for (int l = 0; l < links.size(); l++)
                if (l != link && near[l] != null && near[l][k] <= WORKS && bed(l, k) < y - 4)
                    return false;
            return true;
        }

        /** Whether a column is on a road's carriageway whose surface is at {@code y}: where a stop line may be painted. */
        boolean carriageway(int bx, int bz, int y) {
            int[] road = railways.roadAt(roads, bx, bz);
            return road != null && road[1] == 0 && road[0] == y;
        }
    }

    /** The block a stop line is painted in: the world's street lines (a pack's palette, else the style's own). */
    static BlockState lines(CityWorldGenerator context) {
        // (8.2) a road kit's own stop-line block, where the world's road is the kit's and no pack palette names one
        if (context.flatWalls && me.daddychurchill.CityWorld.Support.Palettes.poolFor(context,
                me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES).isEmpty()) {
            me.daddychurchill.CityWorld.Support.RoadKit kit = me.daddychurchill.CityWorld.Support.RoadKit.forWorld(context);
            if (kit != null && kit.stopLine != null)
                return kit.stopLine.getBlockState();
        }
        return me.daddychurchill.CityWorld.Support.Palettes.pickWorld(context,
                me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
                context.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1,
                        me.daddychurchill.CityWorld.compat.Material.QUARTZ_BLOCK)).getBlockState();
    }

    /**
     * The furniture of each level crossing of a line, what of it stands in this chunk: at each of the four corners,
     * where the road's kerb meets the edge of the track's bed, a raised barrier (a red and white pole) with a lamp on
     * it; and for the traffic of each approach a warning sign on its near side. Nothing stands on the road or the
     * track: a cart passes, and so does a car.
     *
     * @param gates {@code cities.railways.crossings.gates}: off, only a lamp on a post at each corner
     * @param ruin  what the years have left of it (8.2), or null
     */
    static void furnish(Railways railways, ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link,
            int minX, int minZ, boolean gates, RailRuin ruin) {
        for (Crossings.Crossing c : link.stats().made().list()) {
            if (c.way() != Crossings.Way.LEVEL)
                continue;
            int mx = link.x()[c.mid()], mz = link.z()[c.mid()], span = c.last() - c.first() + 32;
            if (mx < minX - span || mx > minX + 15 + span || mz < minZ - span || mz > minZ + 15 + span)
                continue;
            for (int[] corner : corners(railways, link, c)) {
                if (corner == null)
                    continue;
                int bx = corner[0], bz = corner[1], y = corner[2];
                if (gates) {
                    stand(chunk, cursor, bx, y, bz, minX, minZ, ruin, POST, RED, WHITE, RED, LAMP);
                    // the sign of this approach: a block further from the track, facing the traffic that comes to it
                    if (corner[5] != 0 && inChunk(corner[6], corner[7], minX, minZ)
                            && (ruin == null || !ruin.lost(corner[6], y, corner[7], 0.4))) {
                        solidify(chunk, cursor, corner[6], y, corner[7]);
                        sign(chunk, new BlockPos(corner[6], y + 1, corner[7]), corner[3], corner[4], "Level crossing", "",
                                "Look out", "for trains");
                    }
                } else
                    stand(chunk, cursor, bx, y, bz, minX, minZ, ruin, POST, POST, LAMP);
            }
        }
    }

    /**
     * The four corners of a level crossing: on each side of the track and at each kerb of the road, the column just
     * outside the kerb and just outside the bed's shoulder (three blocks from the nearest rail). Each is {x, z, the
     * bed's y there, the way out from the track (x, z), 1 where the sign of that approach stands, the sign's own
     * column (x, z)}; null for a corner with no such column. From the plan alone, the same from whichever chunk asks.
     */
    private static int[][] corners(Railways railways, Railways.Link link, Crossings.Crossing c) {
        int tracks = link.twin() ? 2 : 1, n = link.cells();
        int from = Math.max(2, c.first() - 16), to = Math.min(n - 3, c.last() + 16);
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int i = from; i <= to; i++) {
            x0 = Math.min(x0, link.x()[i]);
            x1 = Math.max(x1, link.x()[i]);
            z0 = Math.min(z0, link.z()[i]);
            z1 = Math.max(z1, link.z()[i]);
        }
        List<Highways.Link> roads = railways.roadsTouching(x0 - 8, z0 - 8, x1 + 8, z1 + 8);
        // where each track crosses the road's middle
        int[] middle = new int[tracks];
        for (int t = 0; t < tracks; t++) {
            double best = Double.MAX_VALUE;
            middle[t] = c.mid();
            for (int i = from; i <= to; i++) {
                double d = railways.outsideKerb(roads, link.x()[i] + t * link.twinX(), link.z()[i] + t * link.twinZ());
                if (!Double.isNaN(d) && d < best) {
                    best = d;
                    middle[t] = i;
                }
            }
        }
        // each column near the line: how far from the nearest rail, and which
        java.util.Map<Long, double[]> near = new java.util.HashMap<>();
        for (int i = from; i <= to; i++)
            for (int t = 0; t < tracks; t++) {
                int cx = link.x()[i] + t * link.twinX(), cz = link.z()[i] + t * link.twinZ();
                for (int dx = -4; dx <= 4; dx++)
                    for (int dz = -4; dz <= 4; dz++) {
                        double d = Math.hypot(dx, dz);
                        if (d >= 4.5)
                            continue;
                        long key = BlockPos.asLong(cx + dx, 0, cz + dz);
                        double[] was = near.get(key);
                        if (was == null || d < was[0])
                            near.put(key, new double[] { d, i, t });
                    }
            }
        int[][] corners = new int[4][];
        double[] score = { Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE };
        for (var e : near.entrySet()) {
            double d = e.getValue()[0];
            if (d < 3 || d >= 4.5)
                continue;
            int x = BlockPos.getX(e.getKey()), z = BlockPos.getZ(e.getKey());
            double out = railways.outsideKerb(roads, x, z);
            if (Double.isNaN(out) || out <= 0 || out > 2.5)
                continue;
            int i = (int) e.getValue()[1], t = (int) e.getValue()[2];
            int cx = link.x()[i] + t * link.twinX(), cz = link.z()[i] + t * link.twinZ();
            // the side of the track it is on (by the line's heading there), and the kerb (before the road's middle or after)
            int hx = link.x()[i + 2] - link.x()[i - 2], hz = link.z()[i + 2] - link.z()[i - 2];
            int side = Integer.signum(hx * (z - cz) - hz * (x - cx));
            if (side == 0)
                continue;
            int q = (side > 0 ? 0 : 1) + (i < middle[t] ? 0 : 2);
            double s = out + (d - 3) + (x & 15) * 1e-4 + (z & 15) * 1e-6; // (nearest both; then one fixed order)
            if (s < score[q]) {
                score[q] = s;
                // the way out from the track: along the axis the column is furthest from its rail on
                int ox = Math.abs(x - cx) >= Math.abs(z - cz) ? Integer.signum(x - cx) : 0;
                int oz = ox == 0 ? Integer.signum(z - cz) : 0;
                // the roads here drive on the left: the sign is at the corner on a driver's left as he comes to the track
                // (its sign a block further from the track, or a step along the track, wherever is off the kerb and the bed:
                // where the road meets the line at a sharp angle the way out from the track is the road itself)
                int sx = 0, sz = 0;
                boolean signed = false;
                if (side > 0 == i < middle[t])
                    for (int[] step : new int[][] { { ox, oz }, { ox + oz, oz + ox }, { ox - oz, oz - ox }, { oz, ox }, { -oz, -ox },
                            { 2 * ox, 2 * oz } }) {
                        double[] bed = near.get(BlockPos.asLong(x + step[0], 0, z + step[1]));
                        if (railways.outsideKerb(roads, x + step[0], z + step[1]) > 0 && (bed == null || bed[0] >= 3)) {
                            sx = x + step[0];
                            sz = z + step[1];
                            signed = true;
                            break;
                        }
                    }
                corners[q] = new int[] { x, z, link.bed()[i], ox, oz, signed ? 1 : 0, sx, sz };
            }
        }
        return corners;
    }

    /**
     * A stop line's block across a carriageway at {@code y}: the line's block in the road's surface, and where the
     * road is half a block higher there (a slab on it) the line's own slab in its place.
     */
    static void stopLine(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int y, int bz, BlockState line) {
        // (8.2) a road kit's stop line is the one of the surface it is painted on: a road kind of another surface
        // of the same mod (worn asphalt on industry's roads) has its own, found by the surface's name, a damaged
        // or marked piece of it by the name it begins with (worn_asphalt_pothole -> worn_asphalt_stop_line)
        var kitLine = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(line.getBlock());
        if (kitLine.getPath().endsWith("_stop_line")) {
            var here = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(chunk.getBlockState(cursor.set(bx, y, bz)).getBlock());
            String stem = here.getPath();
            while (here.getNamespace().equals(kitLine.getNamespace())) {
                var own = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(here.getNamespace(), stem + "_stop_line"));
                if (own.isPresent()) {
                    line = own.get().defaultBlockState();
                    break;
                }
                int cut = stem.lastIndexOf('_');
                if (cut < 0)
                    break;
                stem = stem.substring(0, cut);
            }
        }
        Drawn.set(chunk, cursor.set(bx, y, bz), line);
        if (chunk.getBlockState(cursor.set(bx, y + 1, bz)).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(line.getBlock());
            String path = id.getPath();
            for (String name : new String[] { path + "_slab", path.endsWith("_block") ? path.substring(0, path.length() - 6) + "_slab" : null,
                    path.endsWith("s") ? path.substring(0, path.length() - 1) + "_slab" : null }) {
                var slab = name == null ? java.util.Optional.<net.minecraft.world.level.block.Block>empty()
                        : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(id.getNamespace(), name));
                if (slab.isPresent()) {
                    Drawn.set(chunk, cursor, slab.get().defaultBlockState());
                    break;
                }
            }
        }
    }

    private static boolean inChunk(int bx, int bz, int minX, int minZ) {
        return bx >= minX && bx <= minX + 15 && bz >= minZ && bz <= minZ + 15;
    }

    /** A column of blocks standing on the block at {@code y}, which is made whole under it. */
    private static void stand(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int y, int bz, int minX, int minZ,
            RailRuin ruin, BlockState... blocks) {
        if (!inChunk(bx, bz, minX, minZ))
            return;
        solidify(chunk, cursor, bx, y, bz);
        // (where nobody looks after it: snapped off short, gone, or whole with its lamp out)
        int tall = ruin == null ? blocks.length : ruin.post(bx, bz, blocks.length);
        for (int k = 0; k < tall; k++)
            Drawn.set(chunk, cursor.set(bx, y + 1 + k, bz), ruin == null ? blocks[k] : ruin.lamp(blocks[k], bx, y + 1 + k, bz));
    }

    private static void solidify(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int y, int bz) {
        BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
        if (was.isAir() || !was.getFluidState().isEmpty() || was.canBeReplaced())
            Drawn.set(chunk, cursor, STONE);
    }

    /** An oak sign standing at {@code pos}, read from the side {@code (ox, oz)} points to; the same text both faces. */
    private static void sign(ChunkAccess chunk, BlockPos pos, int ox, int oz, String... lines) {
        // a sign's rotation: 0 faces south, 4 west, 8 north, 12 east
        int rotation = oz > 0 ? 0 : ox < 0 ? 4 : oz < 0 ? 8 : 12;
        BlockState state = Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, rotation);
        // on a street's pavement the sign stands ON it, not in a hole in it (owner's screenshot, 2026-12-27: "level
        // crossing sign too low")
        BlockState here = chunk.getBlockState(pos);
        if (!here.isAir() && here.getFluidState().isEmpty() && !here.canBeReplaced()
                && chunk.getBlockState(pos.above()).isAir()) {
            // (a slab pavement gets a whole stone under the sign, as a lamp post's base is: no sign floats)
            if (here.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                    && here.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                            == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)
                Drawn.set(chunk, pos, Blocks.SMOOTH_STONE.defaultBlockState());
            pos = pos.above();
        }
        Drawn.set(chunk, pos, state);
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
            return;
        SignBlockEntity sign = new SignBlockEntity(pos, state);
        SignText front = sign.getFrontText(), back = sign.getText(false);
        for (int k = 0; k < lines.length && k < SignText.LINES; k++) {
            Component line = Component.literal(me.daddychurchill.CityWorld.Support.WorldText.written().sign(lines[k]));
            front = front.setMessage(k, line);
            back = back.setMessage(k, line);
        }
        sign.frontText = front;
        sign.backText = back;
        chunk.setBlockEntity(sign);
    }

    /**
     * A level crossing on its own, for a straight track across a straight street at a right angle (a street of
     * CityWorld's own grid): the street's surface kept (or laid) under the rails, plain rails across it at
     * {@code y + 1}, the headroom over them cleared, a stop line across the street each side, and at the four corners
     * the raised barriers, lamps and signs of {@link #furnish}. Only the columns of {@code chunk} are written: call it
     * for each chunk the crossing reaches (the street's width and five blocks more along the track, the tracks' and
     * four more along the street). A pure function of its arguments.
     *
     * @param x       where the first track's centreline meets the street's, in blocks
     * @param y       the street's surface (the rails lie on it)
     * @param alongX  whether the track runs east and west (the street north and south)
     * @param tracks  one or two
     * @param spacing blocks from the first track to the second (to the south, or the east), as {@link Railways#TWIN}
     * @param half    how far the street's roadway reaches each side of its centreline; the corners stand two past it
     * @param surface the street's surface, laid under the rails where there is none; null to leave what is there
     * @param lines   the block of the stop lines; null for none
     * @param gates   barriers and signs as well as lamps
     * @param ruin    what the years have left of its posts, lamps and signs (8.2), or null
     */
    public static void levelCrossing(ChunkAccess chunk, int x, int y, int z, boolean alongX, int tracks, int spacing,
            int half, BlockState surface, BlockState lines, boolean gates, RailRuin ruin) {
        levelCrossing(chunk, x, y, z, alongX, tracks, spacing, half, surface, lines, gates, ruin, 0);
    }

    /** @param kitTracks the tracks (bit 1 the first, 2 the second) a train mod's kit lays: no rail of theirs here */
    public static void levelCrossing(ChunkAccess chunk, int x, int y, int z, boolean alongX, int tracks, int spacing,
            int half, BlockState surface, BlockState lines, boolean gates, RailRuin ruin, int kitTracks) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState rail = Railway.track(false).getBlockState();
        if (rail.getBlock() instanceof BaseRailBlock block && rail.hasProperty(block.getShapeProperty()))
            rail = rail.setValue(block.getShapeProperty(), alongX ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
        int ax = alongX ? 1 : 0, az = alongX ? 0 : 1; // along the track
        int cx = alongX ? 0 : 1, cz = alongX ? 1 : 0; // across it: along the street
        int far = (tracks - 1) * spacing;
        for (int a = -half - 1; a <= half + 1; a++)
            for (int c = -3; c <= far + 3; c++) {
                int bx = x + a * ax + c * cx, bz = z + a * az + c * cz;
                if (!inChunk(bx, bz, minX, minZ))
                    continue;
                boolean track = c == 0 || tracks > 1 && c == far;
                if (c >= -1 && c <= far + 1) {
                    for (int yy = y + 1; yy <= y + 5; yy++)
                        Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                    BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
                    if (surface != null && !was.isFaceSturdy(chunk, cursor, net.minecraft.core.Direction.UP))
                        Drawn.set(chunk, cursor, surface);
                    if (track && (kitTracks & (c == 0 ? 1 : 2)) == 0)
                        Drawn.set(chunk, cursor.set(bx, y + 1, bz), rail);
                } else if (lines != null && Math.abs(a) <= half && (c == -3 || c == far + 3))
                    Drawn.set(chunk, cursor.set(bx, y, bz), lines);
            }
        for (int end = -1; end <= 1; end += 2)
            for (int side = -1; side <= 1; side += 2) {
                // off the roadway along the track, three blocks from the outer rail along the street
                int a = end * (half + 2), c = side < 0 ? -3 : far + 3;
                int bx = x + a * ax + c * cx, bz = z + a * az + c * cz;
                if (!gates) {
                    stand(chunk, cursor, bx, y, bz, minX, minZ, ruin, POST, POST, LAMP);
                    continue;
                }
                stand(chunk, cursor, bx, y, bz, minX, minZ, ruin, POST, RED, WHITE, RED, LAMP);
                int sx = bx + side * cx, sz = bz + side * cz;
                if (side == end && inChunk(sx, sz, minX, minZ) && (ruin == null || !ruin.lost(sx, y, sz, 0.4))) {
                    solidify(chunk, cursor, sx, y, sz);
                    sign(chunk, new BlockPos(sx, y + 1, sz), side * cx, side * cz, "Level crossing", "", "Look out", "for trains");
                }
            }
    }

    /**
     * After decoration, with the line's own sweep: where a road is carried over the line's cutting, a parapet along
     * each kerb over the way and a few blocks either side (a wall, joined when its chunk is finished). Laid here and
     * not as the chunk is filled: the highway's own sweep clears its kerbs, and comes before this one every time.
     */
    static void sweep(Railways railways, WorldGenLevel level, BlockPos.MutableBlockPos cursor, Railways.Link link, int x0,
            int z0) {
        Crossings.Made made = link.stats().made();
        boolean any = false;
        for (Crossings.Crossing c : made.list())
            any |= bridged(c) || c.road() && c.way() == Crossings.Way.OVER;
        if (!any)
            return;
        List<Highways.Link> roads = railways.roadsTouching(x0, z0, x0 + 47, z0 + 47);
        int tracks = link.twin() ? 2 : 1;
        for (Crossings.Crossing c : made.list()) {
            // a viaduct's pier in a dual carriageway's median: the highway's sweep clears the headroom over its
            // deck, the median's too, and took the pier's foot with it: laid again
            if (c.road() && c.way() == Crossings.Way.OVER) {
                // each column under the deck between the rails (a pier is as wide as the bed), with the bed of its nearest cell
                java.util.Map<Long, double[]> under = new java.util.HashMap<>();
                for (int i = c.first(); i <= c.last(); i++)
                    for (int t = 0; t < tracks; t++) {
                        int px = link.x()[i] + t * link.twinX(), pz = link.z()[i] + t * link.twinZ();
                        if (px < x0 - 2 || px > x0 + 49 || pz < z0 - 2 || pz > z0 + 49)
                            continue;
                        for (int dx = -2; dx <= 2; dx++)
                            for (int dz = -2; dz <= 2; dz++) {
                                double d = Math.hypot(dx, dz);
                                long key = BlockPos.asLong(px + dx, 0, pz + dz);
                                double[] was = under.get(key);
                                if (d <= 2.5 && (was == null || d < was[0]))
                                    under.put(key, new double[] { d, link.bed()[i] });
                            }
                    }
                for (var e : under.entrySet()) {
                    int wx = BlockPos.getX(e.getKey()), wz = BlockPos.getZ(e.getKey()), top = (int) e.getValue()[1] - 2;
                    if (wx < x0 || wx > x0 + 47 || wz < z0 || wz > z0 + 47 || !level.hasChunk(wx >> 4, wz >> 4))
                        continue;
                    int[] road = railways.roadAt(roads, wx, wz);
                    // (only under a pier that was laid as the chunk was shaped: bricks under the deck's own)
                    if (road == null || road[1] != 2 || !level.getBlockState(cursor.set(wx, top, wz)).is(Blocks.STONE_BRICKS))
                        continue;
                    for (int yy = top - 1; yy > road[0]; yy--) {
                        BlockState was = level.getBlockState(cursor.set(wx, yy, wz));
                        if (was.is(Blocks.STONE_BRICKS))
                            continue;
                        if (!was.isAir() && !was.canBeReplaced() && !was.is(Blocks.STONE_BRICK_WALL))
                            break;
                        level.setBlock(cursor, Blocks.STONE_BRICKS.defaultBlockState(), 2);
                    }
                }
            }
            if (!bridged(c))
                continue;
            int first = c.first(), last = c.last();
            while (first > 0 && made.covered()[first - 1])
                first--;
            while (last < link.cells() - 1 && made.covered()[last + 1])
                last++;
            for (int i = first; i <= last; i++)
                for (int t = 0; t < tracks; t++) {
                    int bx = link.x()[i] + t * link.twinX(), bz = link.z()[i] + t * link.twinZ();
                    if (bx < x0 - 6 || bx > x0 + 53 || bz < z0 - 6 || bz > z0 + 53)
                        continue;
                    for (int dx = -5; dx <= 5; dx++)
                        for (int dz = -5; dz <= 5; dz++) {
                            int wx = bx + dx, wz = bz + dz;
                            if (wx < x0 || wx > x0 + 47 || wz < z0 || wz > z0 + 47 || Math.hypot(dx, dz) > 5.2
                                    || !level.hasChunk(wx >> 4, wz >> 4))
                                continue;
                            int[] road = railways.roadAt(roads, wx, wz);
                            if (road == null || road[1] != 1 || road[0] < link.bed()[i] + 7)
                                continue;
                            // on the kerb: a block up where the road climbs half a block here
                            int top = road[0];
                            if (level.getBlockState(cursor.set(wx, top + 1, wz)).is(Blocks.SMOOTH_STONE))
                                top++;
                            if (!level.getBlockState(cursor.set(wx, top, wz)).is(Blocks.SMOOTH_STONE)
                                    || level.getBlockState(cursor.set(wx, top + 1, wz)).is(WALL.getBlock()))
                                continue;
                            level.setBlock(cursor, WALL, 2);
                            if (level.getChunk(wx >> 4, wz >> 4) instanceof net.minecraft.world.level.chunk.ProtoChunk making)
                                making.markPosForPostprocessing(cursor.immutable());
                        }
                }
        }
    }

    /** A road on the ground that a line passes under: carried over the line on a bridge. */
    private static boolean bridged(Crossings.Crossing c) {
        return c.way() == Crossings.Way.UNDER && (c.meets() == Crossings.Meets.ROAD || c.meets() == Crossings.Meets.WIDE_ROAD);
    }
}
