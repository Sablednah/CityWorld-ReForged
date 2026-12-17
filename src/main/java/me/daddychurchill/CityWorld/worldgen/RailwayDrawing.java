package me.daddychurchill.CityWorld.worldgen;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.Railway;

/**
 * Draws the {@link Railways} through a chunk of vanilla land, after the city's ground and the
 * highways: per column, by the nearest cell of the nearest line. The cross-section: a three-wide gravel bed on a solid
 * base, a shoulder each side, headroom over it; on the ground cut through what stands higher and banked up on what lies
 * lower (1:1, dressed with the ground's own top block); across a highway on the level, the rail on the road's own deck
 * with a signal post each side; a viaduct of stone bricks with parapets and piers over water,
 * deep drops and highways; a lined bore through hills, lit along its crown. Vanilla rails from the subway's rail kit
 * ({@code Support/Railway}: a rail mod that fills its pools lays its own), a powered one over a redstone block where
 * the plan says. At each end a station: a platform three wide beside the track, a canopy on posts, a name board, and
 * a buffer past the last rail.
 */
public final class RailwayDrawing {

    private RailwayDrawing() {
    }

    /** How far from a cell anything of its line is drawn (the bed, its shoulders and slopes, a bore's wall). */
    private static final double REACH = 2.5 + Railways.SIDE + 1;
    /** Piers under a viaduct every this many cells; lamps in a bore every this many. */
    private static final int PIER_EVERY = 16, LAMP_EVERY = 12;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState(),
            GRAVEL = Blocks.GRAVEL.defaultBlockState(), BRICKS = Blocks.STONE_BRICKS.defaultBlockState(),
            WALL = Blocks.STONE_BRICK_WALL.defaultBlockState(), REDSTONE = Blocks.REDSTONE_BLOCK.defaultBlockState(),
            LINING = Blocks.STONE_BRICKS.defaultBlockState(), LAMP = Blocks.SEA_LANTERN.defaultBlockState(),
            PLATFORM = Blocks.POLISHED_ANDESITE.defaultBlockState(),
            ROOF = Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), IRON = Blocks.IRON_BLOCK.defaultBlockState(),
            POST = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), SIGNAL = Blocks.LANTERN.defaultBlockState();

    /** Draws every line through this chunk. */
    public static void draw(Railways railways, CityWorldGenerator context, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        int r = (int) Math.ceil(REACH);
        List<Railways.Link> links = railways.linksTouching(minX - r, minZ - r, minX + 15 + r, minZ + 15 + r);
        if (links.isEmpty())
            return;
        // the nearest cell of any line, per column
        double[] dist = new double[256];
        int[] whichLink = new int[256], whichCell = new int[256];
        java.util.Arrays.fill(dist, Double.MAX_VALUE);
        for (int l = 0; l < links.size(); l++) {
            Railways.Link link = links.get(l);
            for (int i = 0; i < link.cells(); i++) {
                int cx = link.x()[i], cz = link.z()[i];
                if (cx < minX - r || cx > minX + 15 + r || cz < minZ - r || cz > minZ + 15 + r)
                    continue;
                for (int x = Math.max(0, cx - minX - r); x <= Math.min(15, cx - minX + r); x++)
                    for (int z = Math.max(0, cz - minZ - r); z <= Math.min(15, cz - minZ + r); z++) {
                        double d = Math.hypot(minX + x - cx, minZ + z - cz);
                        int k = x << 4 | z;
                        if (d <= REACH && d < dist[k]) {
                            dist[k] = d;
                            whichLink[k] = l;
                            whichCell[k] = i;
                        }
                    }
            }
        }
        int floor = chunk.getMinY(), ceiling = chunk.getMaxY();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        net.minecraft.world.level.chunk.CarvingMask carving = chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto
                ? proto.getOrCreateCarvingMask() : null;
        int[] tops = new int[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                tops[x << 4 | z] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int k = x << 4 | z;
                if (dist[k] == Double.MAX_VALUE)
                    continue;
                Railways.Link link = links.get(whichLink[k]);
                int i = whichCell[k];
                double d = dist[k];
                int bx = minX + x, bz = minZ + z;
                int y = link.bed()[i];
                if (y - 2 <= floor || y + 8 >= ceiling)
                    continue;
                int sky = Math.max(tops[k], chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                int top = groundTop(chunk, cursor, bx, tops[k], bz, floor);
                BlockState dressing = dressing(chunk.getBlockState(cursor.set(bx, top, bz)));
                Railways.Kind kind = link.kind()[i];
                if (kind == Railways.Kind.BORE && hill(tops, x, z) < y + 8)
                    kind = Railways.Kind.GROUND; // the hill does not reach over the crown here: a cut
                if (carving != null && d <= 3.5)
                    for (int yy = Math.max(floor, y - 2); yy <= Math.min(ceiling - 1, y + 7); yy++)
                        carving.set(x, yy, z);
                boolean rail = d < 0.01;
                if (kind == Railways.Kind.BORE) {
                    if (d > 3.5)
                        continue;
                    boolean wall = d > 2.5, shoulder = d > 1.5;
                    if (wall) {
                        for (int yy = y - 1; yy <= y + 6; yy++)
                            chunk.setBlockState(cursor.set(bx, yy, bz), LINING);
                    } else {
                        int roof = shoulder ? y + 5 : y + 6;
                        for (int yy = y + 1; yy < roof; yy++)
                            chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
                        chunk.setBlockState(cursor.set(bx, roof, bz), d < 0.5 && i % LAMP_EVERY == 0 ? LAMP : LINING);
                        chunk.setBlockState(cursor.set(bx, roof + 1, bz), LINING);
                        if (shoulder)
                            chunk.setBlockState(cursor.set(bx, y, bz), LINING);
                        else
                            bed(chunk, cursor, link, i, bx, y, bz, rail);
                        solidify(chunk, cursor, bx, y - 1, bz, LINING);
                    }
                } else if (kind == Railways.Kind.VIADUCT) {
                    if (d > 2.5) {
                        if (link.stationCell(i))
                            station(context, chunk, cursor, link, i, bx, bz, y, kind, top);
                        continue;
                    }
                    for (int yy = Math.max(sky, y + 5); yy > y; yy--)
                        chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
                    chunk.setBlockState(cursor.set(bx, y - 1, bz), BRICKS);
                    if (d <= 1.5) {
                        bed(chunk, cursor, link, i, bx, y, bz, rail);
                        // a pier under the middle every PIER_EVERY cells, down to the ground or the sea bed; never on a road
                        if (i % PIER_EVERY == 0 && !link.overRoad()[i])
                            for (int yy = y - 2; yy > floor; yy--) {
                                BlockState was = chunk.getBlockState(cursor.set(bx, yy, bz));
                                if (!was.isAir() && was.getFluidState().isEmpty() && !was.canBeReplaced()
                                        && !was.is(BlockTags.LEAVES) && !was.is(BlockTags.LOGS))
                                    break;
                                chunk.setBlockState(cursor, BRICKS);
                            }
                    } else {
                        chunk.setBlockState(cursor.set(bx, y, bz), BRICKS);
                        chunk.setBlockState(cursor.set(bx, y + 1, bz), WALL);
                    }
                } else if (kind == Railways.Kind.LEVEL) {
                    // across a highway on its own deck: the road stays under the rail; the kerb, a half-block step (a
                    // slab: a rail cannot stand on one) and anything standing on the deck within the line's width are
                    // cleared
                    if (d <= 2.5) {
                        for (int yy = y + 1; yy <= y + 5; yy++)
                            chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
                        solidify(chunk, cursor, bx, y, bz, STONE);
                        if (rail)
                            chunk.setBlockState(cursor.set(bx, y + 1, bz), railState(link, i));
                    }
                } else {
                    if (d <= 2.5) {
                        for (int yy = Math.max(sky, y + 5); yy > y; yy--)
                            chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
                        for (int yy = top + 1; yy < y; yy++)
                            chunk.setBlockState(cursor.set(bx, yy, bz), STONE);
                        if (d <= 1.5) {
                            bed(chunk, cursor, link, i, bx, y, bz, rail);
                            solidify(chunk, cursor, bx, y - 1, bz, STONE);
                        } else
                            chunk.setBlockState(cursor.set(bx, y, bz), dressing);
                    } else {
                        // the slopes: 1:1 down to the bed through higher ground, up to it from lower
                        double e = d - 2.5;
                        int cutTo = y + (int) Math.ceil(e), bankTo = y - (int) Math.ceil(e);
                        if (top > cutTo) {
                            for (int yy = sky; yy > cutTo; yy--)
                                chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
                            chunk.setBlockState(cursor.set(bx, cutTo, bz), dressing);
                        } else if (top < bankTo && bankTo - top <= Railways.FILL_MAX + Railways.SIDE) {
                            for (int yy = top + 1; yy < bankTo; yy++)
                                chunk.setBlockState(cursor.set(bx, yy, bz), STONE);
                            chunk.setBlockState(cursor.set(bx, bankTo, bz), dressing);
                        }
                    }
                }
                if (link.stationCell(i))
                    station(context, chunk, cursor, link, i, bx, bz, y, kind, top);
                buffer(chunk, cursor, link, bx, bz);
            }
        for (Railways.Link link : links) {
            signals(railways, chunk, cursor, link, minX, minZ);
            for (int end = 0; end < 2; end++)
                path(context, railways.sitesForSurvey(), chunk, cursor, link, end, minX, minZ);
        }
    }

    /** How far a station's path looks along the city's edge for a street to meet, either way, in blocks. */
    private static final int PATH_SEARCH = 48;

    /**
     * A footpath from a station's platform to its town: from the platform's city end straight on toward the city to
     * its edge, then along the edge to the nearest street chunk there (a road lot of the city's plan), three wide,
     * on the ground (dirt path on grass and dirt, gravel on anything else). Only outside the city: the street meets it.
     */
    private static void path(CityWorldGenerator context, CitySites sites, ChunkAccess chunk, BlockPos.MutableBlockPos cursor,
            Railways.Link link, int end, int minX, int minZ) {
        int n = link.cells();
        int c = end == 0 ? 0 : n - 1;
        int sx0 = link.x()[c], sz0 = link.z()[c];
        if (Math.abs(sx0 - (minX + 8)) > 96 || Math.abs(sz0 - (minZ + 8)) > 96)
            return; // nowhere near this chunk
        int move = end == 0 ? Railways.moveOf(link.x()[1] - link.x()[0], link.z()[1] - link.z()[0])
                : Railways.moveOf(link.x()[n - 1] - link.x()[n - 2], link.z()[n - 1] - link.z()[n - 2]);
        int toward = end == 0 ? (move + 2) % 4 : move; // from the station toward its city
        int p = end == 0 ? link.platformA() : link.platformB();
        int x = sx0 + Railways.DX[p] * 3, z = sz0 + Railways.DZ[p] * 3;
        List<int[]> legs = new java.util.ArrayList<>(); // each column of the path's middle, and the leg's heading
        for (int k = 0; k < 48; k++) {
            x += Railways.DX[toward];
            z += Railways.DZ[toward];
            if (sites.isCityChunk(x >> 4, z >> 4))
                break;
            legs.add(new int[] { x, z, toward });
        }
        if (!sites.isCityChunk(x >> 4, z >> 4) || legs.isEmpty())
            return; // the city is not straight on from here
        // the nearest street chunk along the edge, either way: the path turns along the edge to meet it
        int target = Integer.MIN_VALUE;
        for (int off = 0; off <= PATH_SEARCH && target == Integer.MIN_VALUE; off += 16)
            for (int sign = 1; sign >= -1 && target == Integer.MIN_VALUE; sign -= 2) {
                int lx = x + Railways.DX[p] * off * sign, lz = z + Railways.DZ[p] * off * sign;
                if (!sites.isCityChunk(lx >> 4, lz >> 4))
                    continue;
                var lot = context.getPlatMap(lx >> 4, lz >> 4).getMapLot(lx >> 4, lz >> 4);
                if (lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot)
                    target = Railways.DX[p] != 0 ? (lx & ~15) + 8 : (lz & ~15) + 8;
            }
        int[] edge = legs.get(legs.size() - 1);
        if (target != Integer.MIN_VALUE) {
            int at = Railways.DX[p] != 0 ? edge[0] : edge[1];
            int step = target > at ? 1 : -1;
            int side = Railways.DX[p] != 0 ? (step > 0 ? 0 : 2) : (step > 0 ? 1 : 3);
            int ex = edge[0], ez = edge[1];
            for (int k = 0; k < Math.abs(target - at); k++) {
                ex += Railways.DX[side];
                ez += Railways.DZ[side];
                if (sites.isCityChunk(ex >> 4, ez >> 4))
                    break;
                legs.add(new int[] { ex, ez, side });
            }
        }
        for (int[] leg : legs)
            for (int w = -1; w <= 1; w++) {
                int bx = leg[0] - Railways.DZ[leg[2]] * w, bz = leg[1] + Railways.DX[leg[2]] * w;
                if (bx < minX || bx > minX + 15 || bz < minZ || bz > minZ + 15 || sites.isCityChunk(bx >> 4, bz >> 4))
                    continue;
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx & 15, bz & 15);
                y = groundTop(chunk, cursor, bx, Math.max(y, link.bed()[c] + Railways.SIDE + 2), bz, chunk.getMinY());
                BlockState top = chunk.getBlockState(cursor.set(bx, y, bz));
                if (!top.getFluidState().isEmpty() || top.is(Blocks.RAIL) || top.is(Blocks.POWERED_RAIL))
                    continue;
                boolean earth = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.DIRT) || top.is(Blocks.PODZOL)
                        || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.MYCELIUM) || top.is(Blocks.DIRT_PATH);
                if (top.is(Blocks.GRAVEL) || top.is(PLATFORM.getBlock()) || top.is(BRICKS.getBlock()))
                    continue; // the line's own bed, platform or viaduct
                chunk.setBlockState(cursor, earth ? Blocks.DIRT_PATH.defaultBlockState() : GRAVEL);
                for (int yy = y + 1; yy <= y + 3; yy++) {
                    BlockState over = chunk.getBlockState(cursor.set(bx, yy, bz));
                    if (!over.isAir() && (over.canBeReplaced() || over.is(BlockTags.LEAVES)))
                        chunk.setBlockState(cursor, AIR);
                }
            }
    }

    /**
     * A signal each side of the line on both approaches to a level crossing, just past the cells kept at the deck's
     * height: a post of polished blackstone wall with a lantern on it, three blocks off the track.
     */
    private static void signals(Railways railways, ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link,
            int minX, int minZ) {
        int n = link.cells();
        for (int i = 0; i < n; i++) {
            if (link.kind()[i] != Railways.Kind.LEVEL)
                continue;
            if (i == 0 || link.kind()[i - 1] != Railways.Kind.LEVEL)
                post(railways, chunk, cursor, link, i - Railways.LEVEL_APRON - 1, -1, minX, minZ);
            if (i == n - 1 || link.kind()[i + 1] != Railways.Kind.LEVEL)
                post(railways, chunk, cursor, link, i + Railways.LEVEL_APRON + 1, 1, minX, minZ);
        }
    }

    /**
     * A post with a lantern each side of the track, three blocks out, at cell {@code j} of the line; a side whose spot is
     * on the road (a road crossed on the slant) moves out along the line, {@code step} a cell, until it is off it.
     */
    private static void post(Railways railways, ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link,
            int j0, int step, int minX, int minZ) {
        for (int sign = -1; sign <= 1; sign += 2) {
            int j = j0, bx = 0, bz = 0;
            for (int k = 0; k < 24; k++, j += step) {
                if (j < 1 || j >= link.cells() - 1)
                    break;
                int move = Railways.moveOf(link.x()[j + 1] - link.x()[j], link.z()[j + 1] - link.z()[j]);
                bx = link.x()[j] - sign * 3 * Railways.DZ[move];
                bz = link.z()[j] + sign * 3 * Railways.DX[move];
                if (!railways.onRoad(bx, bz, 1))
                    break;
            }
            if (j < 1 || j >= link.cells() - 1 || railways.onRoad(bx, bz, 1))
                continue;
            int y = link.bed()[j];
            if (bx < minX || bx > minX + 15 || bz < minZ || bz > minZ + 15)
                continue;
            solidify(chunk, cursor, bx, y, bz, STONE);
            chunk.setBlockState(cursor.set(bx, y + 1, bz), POST);
            chunk.setBlockState(cursor.set(bx, y + 2, bz), POST);
            chunk.setBlockState(cursor.set(bx, y + 3, bz), SIGNAL);
        }
    }

    /** The bed at one column: gravel, or under a powered rail a redstone block; and the rail on its own cell. */
    private static void bed(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link, int i, int bx, int y,
            int bz, boolean rail) {
        boolean powered = rail && link.powered()[i];
        chunk.setBlockState(cursor.set(bx, y, bz), powered ? REDSTONE : GRAVEL);
        if (rail)
            chunk.setBlockState(cursor.set(bx, y + 1, bz), railState(link, i));
    }

    /** The rail of cell {@code i}: the subway's kit (a rail mod's track where its pools hold one), shaped. */
    public static BlockState railState(Railways.Link link, int i) {
        boolean powered = link.powered()[i];
        BlockState state = (powered ? Railway.booster() : Railway.track(false)).getBlockState();
        state = withRailShape(state, link.shape()[i]);
        if (state.hasProperty(BlockStateProperties.POWERED))
            state = state.setValue(BlockStateProperties.POWERED, powered);
        return state;
    }

    /** As {@code SupportBlocks.withRailShape}: a modded track names its own shape property. */
    private static BlockState withRailShape(BlockState state, RailShape shape) {
        if (state.getBlock() instanceof BaseRailBlock rail) {
            Property<RailShape> p = rail.getShapeProperty();
            return state.hasProperty(p) && p.getPossibleValues().contains(shape) ? state.setValue(p, shape) : state;
        }
        return state;
    }

    /** A base under the bed where there is none (a cave, water). */
    private static void solidify(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int y, int bz, BlockState with) {
        BlockState was = chunk.getBlockState(cursor.set(bx, y, bz));
        if (was.isAir() || !was.getFluidState().isEmpty() || was.canBeReplaced())
            chunk.setBlockState(cursor, with);
    }

    /** The ground's top block under any tree or plant on it. */
    private static int groundTop(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, int bx, int top, int bz, int floor) {
        int y = top;
        while (y > floor + 1) {
            BlockState s = chunk.getBlockState(cursor.set(bx, y, bz));
            if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.canBeReplaced() || !s.getFluidState().isEmpty()
                    && s.getFluidState().isSource() && false)
                y--;
            else
                break;
        }
        return y;
    }

    /** What a cut's or bank's new top is dressed with: the ground's own top block where it is a whole block, else stone. */
    private static BlockState dressing(BlockState top) {
        if (top.isAir() || !top.getFluidState().isEmpty() || top.is(BlockTags.LEAVES) || top.is(BlockTags.LOGS)
                || top.canBeReplaced() || top.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
            return STONE;
        return top;
    }

    /** The highest ground among a column and the columns beside it in the chunk (a bore's say, as a highway tunnel's). */
    private static int hill(int[] tops, int x, int z) {
        int best = tops[x << 4 | z];
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16)
                    best = Math.max(best, tops[nx << 4 | nz]);
            }
        return best;
    }

    /**
     * A station's platform beside a station cell: three wide on the side away from the highway, its top a block over
     * the bed (level with a cart's floor), a slab canopy on posts every eight cells, and two cells from the city end a
     * name board: the city, "Station", "to", the other city.
     */
    private static void station(CityWorldGenerator context, ChunkAccess chunk, BlockPos.MutableBlockPos cursor,
            Railways.Link link, int i, int bx, int bz, int y, Railways.Kind kind, int top) {
        boolean atA = i < Railways.STATION_LEN;
        int p = atA ? link.platformA() : link.platformB();
        int dx = bx - link.x()[i], dz = bz - link.z()[i];
        int across = dx * Railways.DX[p] + dz * Railways.DZ[p];
        int alongOff = Math.abs(dx * Railways.DZ[p]) + Math.abs(dz * Railways.DX[p]);
        if (alongOff != 0 || across < 2 || across > 4)
            return;
        int fromEnd = atA ? i : link.cells() - 1 - i;
        for (int yy = y + 2; yy <= y + 5; yy++)
            chunk.setBlockState(cursor.set(bx, yy, bz), AIR);
        chunk.setBlockState(cursor.set(bx, y + 1, bz), PLATFORM);
        // held up: to the ground on land (a few blocks), on bricks over a viaduct
        if (kind == Railways.Kind.VIADUCT)
            chunk.setBlockState(cursor.set(bx, y, bz), BRICKS);
        else
            for (int yy = y; yy > Math.max(top, y - 12); yy--)
                chunk.setBlockState(cursor.set(bx, yy, bz), STONE);
        if (across == 4 && fromEnd % 8 == 3)
            for (int yy = y + 2; yy <= y + 4; yy++)
                chunk.setBlockState(cursor.set(bx, yy, bz), WALL);
        chunk.setBlockState(cursor.set(bx, y + 5, bz), ROOF);
        if (across == 3 && fromEnd == 2) {
            CitySites.Site here = atA ? link.a() : link.b(), there = atA ? link.b() : link.a();
            String name = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context, here.centreX() >> 4, here.centreZ() >> 4);
            String other = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context, there.centreX() >> 4, there.centreZ() >> 4);
            sign(chunk, cursor.set(bx, y + 2, bz).immutable(), (p + 2) % 4, name, "Station", "to", other);
        }
    }

    /** An oak sign standing at {@code pos}, facing the track (side {@code facing}), the same text both faces. */
    private static void sign(ChunkAccess chunk, BlockPos pos, int facing, String... lines) {
        // the sign's rotation: 0 faces south, 4 west, 8 north, 12 east
        int rotation = switch (facing) {
            case 0 -> 12;
            case 1 -> 0;
            case 2 -> 4;
            default -> 8;
        };
        BlockState state = Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, rotation);
        chunk.setBlockState(pos, state);
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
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
        chunk.setBlockEntity(sign);
    }

    /** The buffer past each end of the line: a rail mod's buffer stop where its pool has one, else an iron block. */
    private static void buffer(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link, int bx, int bz) {
        for (int end = 0; end < 2; end++) {
            int[] at = end == 0 ? link.bufferA() : link.bufferB();
            if (at[0] != bx || at[1] != bz)
                continue;
            int i = end == 0 ? 0 : link.cells() - 1;
            int y = link.bed()[i] + 1;
            var stop = Railway.bufferStop();
            if (stop == null)
                chunk.setBlockState(cursor.set(bx, y, bz), IRON);
            else {
                boolean ew = link.shape()[i] == RailShape.EAST_WEST;
                chunk.setBlockState(cursor.set(bx, y, bz), withRailShape(stop.getBlockState(),
                        ew ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
            }
        }
    }

    /**
     * After vanilla's decoration: the line is cleared of what grew on it (a tree over the track, a plant on a rail),
     * water or lava in its headroom, and a rail a feature took is laid again. Swept across the 3x3 chunks decoration can
     * write to, as the highways are.
     */
    public static void sweep(Railways railways, WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int x0 = pos.getMinBlockX() - 16, z0 = pos.getMinBlockZ() - 16;
        List<Railways.Link> links = railways.linksTouching(x0, z0, x0 + 47, z0 + 47);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Railways.Link link : links)
            for (int i = 0; i < link.cells(); i++) {
                int bx = link.x()[i], bz = link.z()[i];
                if (bx < x0 || bx > x0 + 47 || bz < z0 || bz > z0 + 47 || !level.hasChunk(bx >> 4, bz >> 4))
                    continue;
                int y = link.bed()[i];
                for (int yy = y + 2; yy <= y + 5; yy++) {
                    BlockState there = level.getBlockState(cursor.set(bx, yy, bz));
                    if (!there.isAir())
                        level.setBlock(cursor, AIR, 2);
                }
                // the bed and the rail as planned (a highway's own sweep clears its headroom, which at a low crossing
                // took the bed from under the rail: measured, link 9 of the test seed), and a deck under a viaduct's bed
                BlockState bedWant = link.powered()[i] ? REDSTONE : GRAVEL;
                if (link.kind()[i] != Railways.Kind.LEVEL && level.getBlockState(cursor.set(bx, y, bz)) != bedWant)
                    level.setBlock(cursor, bedWant, 2); // (on a level crossing the road's own deck)
                if (link.kind()[i] == Railways.Kind.VIADUCT && level.getBlockState(cursor.set(bx, y - 1, bz)).isAir())
                    level.setBlock(cursor, BRICKS, 2);
                BlockState want = railState(link, i);
                if (level.getBlockState(cursor.set(bx, y + 1, bz)) != want)
                    level.setBlock(cursor, want, 2);
                // a viaduct's parapets are walls, written a post at a time as the chunk was shaped: joined here
                // into a wall (this chunk's own: every neighbour one could join is inside the region). Not a
                // station's, whose posts hold its roof
                if (link.kind()[i] == Railways.Kind.VIADUCT && !link.stationCell(i))
                    for (int dx = -3; dx <= 3; dx++)
                        for (int dz = -3; dz <= 3; dz++) {
                            int wx = bx + dx, wz = bz + dz;
                            if (wx >> 4 != pos.x || wz >> 4 != pos.z || Math.max(Math.abs(dx), Math.abs(dz)) < 2)
                                continue;
                            for (int yy = y; yy <= y + 2; yy++) {
                                BlockState post = level.getBlockState(cursor.set(wx, yy, wz));
                                if (post != WALL)
                                    continue;
                                BlockState joined = me.daddychurchill.CityWorld.Support.SupportBlocks
                                        .shapedByNeighbours(post, level, cursor);
                                if (joined != post && !joined.isAir())
                                    level.setBlock(cursor, joined, 2);
                            }
                        }
            }
    }
}
