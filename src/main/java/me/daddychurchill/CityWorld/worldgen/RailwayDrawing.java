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
        draw(railways, context, chunk, false);
    }

    /**
     * {@code again}: drawn a second time, after the carvers, over a terrain mod that puts its own ground back at the
     * end of that stage (Terrarium Expanded, as the highways are: {@code CityWorldChunkGenerator.applyCarvers}). Every
     * bank and viaduct that stood over the mod's ground was cleared, and the sweep after the features, which lays the
     * track whatever is under it, hung it in the air (GitHub issue #17). The surface pass is over by then: a bank is
     * dressed in the ground's own block here, sand too, since what it stands on is filled.
     */
    public static void draw(Railways railways, CityWorldGenerator context, ChunkAccess chunk, boolean again) {
        me.daddychurchill.CityWorld.Support.WorldText.writing(context.text()); // the signs below are written in this world's language
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ();
        int r = (int) Math.ceil(REACH);
        List<Railways.Link> links = railways.linksTouching(minX - r, minZ - r, minX + 15 + r, minZ + 15 + r);
        if (links.isEmpty())
            return;
        // the nearest cell of any line, per column
        double[] dist = new double[256];
        // and how near each track of a two-track line comes: the columns between the two are bed, not shoulder
        double[][][] tracks = new double[links.size()][2][];
        int[] whichLink = new int[256], whichCell = new int[256];
        java.util.Arrays.fill(dist, Double.MAX_VALUE);
        boolean[] near = new boolean[links.size()];
        // and of each line by itself: where two cross, each is drawn (RailCrossingDrawing.Columns)
        double[][] nearOf = new double[links.size()][];
        int[][] cellOf = new int[links.size()][];
        double[] none = new double[256];
        java.util.Arrays.fill(none, Double.MAX_VALUE);
        for (int l = 0; l < links.size(); l++) {
            Railways.Link link = links.get(l);
            double[][] track = tracks[l];
            track[0] = track[1] = none;
            if (link.twin()) {
                track[0] = none.clone();
                track[1] = none.clone();
            }
            // a main line's second track is the first again, a few blocks to the side: the same cell, drawn twice
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int cx = link.x()[i] + t * link.twinX(), cz = link.z()[i] + t * link.twinZ();
                    if (cx < minX - r || cx > minX + 15 + r || cz < minZ - r || cz > minZ + 15 + r)
                        continue;
                    near[l] = true;
                    for (int x = Math.max(0, cx - minX - r); x <= Math.min(15, cx - minX + r); x++)
                        for (int z = Math.max(0, cz - minZ - r); z <= Math.min(15, cz - minZ + r); z++) {
                            double d = Math.hypot(minX + x - cx, minZ + z - cz);
                            int k = x << 4 | z;
                            if (link.twin())
                                track[t][k] = Math.min(track[t][k], d);
                            if (d <= REACH && d < dist[k]) {
                                dist[k] = d;
                                whichLink[k] = l;
                                whichCell[k] = i;
                            }
                            if (d <= REACH) {
                                if (nearOf[l] == null) {
                                    nearOf[l] = none.clone();
                                    cellOf[l] = new int[256];
                                }
                                if (d < nearOf[l][k]) {
                                    nearOf[l][k] = d;
                                    cellOf[l][k] = i;
                                }
                            }
                        }
                }
        }
        // a train mod's own track in place of rails (integration/TrackKit), by line: the bed is drawn as ever, without
        // rails, powered rails or the redstone under them, and the kit lays its track on it afterwards
        me.daddychurchill.CityWorld.integration.TrackKit[] kits = new me.daddychurchill.CityWorld.integration.TrackKit[links.size()];
        for (int l = 0; l < kits.length; l++)
            if (near[l])
                kits[l] = me.daddychurchill.CityWorld.integration.TrackKits.of(context, railways, links.get(l));
        RailCrossingDrawing.Columns columns = new RailCrossingDrawing.Columns(railways, links, nearOf, cellOf, dist,
                whichLink, minX, minZ);
        BlockState stopLine = railways.gates() ? RailCrossingDrawing.lines(context) : null;
        int floor = chunk.getMinBuildHeight(), ceiling = (chunk.getMaxBuildHeight() - 1);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        net.minecraft.world.level.chunk.CarvingMask carving = chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto
                ? proto.getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR) : null;
        // a station built by kind (StationKinds) is drawn whole by StationDrawing, after the lines: not the platform here
        boolean[][] byKind = new boolean[links.size()][];
        for (int l = 0; l < links.size(); l++)
            byKind[l] = StationDrawing.replaces(context, railways, links.get(l));
        int[] tops = new int[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                tops[x << 4 | z] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        // (a second pass only where one line passes under another: the upper is drawn, then the lower under it)
        for (int pass = 0; pass < columns.passes(); pass++)
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int k = x << 4 | z;
                if (!columns.at(pass, k))
                    continue;
                Railways.Link link = links.get(columns.link);
                double[][] track = tracks[columns.link];
                int i = columns.cellIndex;
                double d = columns.d;
                int bx = minX + x, bz = minZ + z;
                int y = link.bed()[i];
                if (y - 2 <= floor || y + 8 >= ceiling)
                    continue;
                // what is over the line here and not its to clear: a road's deck, a line that crosses over it
                int limit = columns.limit(pass, k, bx, bz, y);
                int sky = Math.min(limit, Math.max(tops[k], chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z)));
                int top = groundTop(chunk, cursor, bx, Math.min(limit, tops[k]), bz, floor);
                BlockState dressing = dressing(chunk.getBlockState(cursor.set(bx, top, bz)), again);
                Railways.Kind kind = link.kind()[i];
                if (kind == Railways.Kind.BORE && hill(tops, x, z) < y + 8 && !link.stats().made().covered()[i])
                    kind = Railways.Kind.GROUND; // the hill does not reach over the crown here: a cut
                if (carving != null && d <= 3.5)
                    for (int yy = Math.max(floor, y - 2); yy <= Math.min(ceiling - 1, y + 7); yy++)
                        carving.set(x, yy, z);
                boolean rail = d < 0.01 && kits[columns.link] == null;
                // the bed proper: beside a rail, and all the way across between a main line's two tracks
                boolean inner = d <= 1.5 || track[0][k] <= 2.5 && track[1][k] <= 2.5;
                if (kind == Railways.Kind.BORE) {
                    if (d > 3.5)
                        continue;
                    boolean wall = d > 2.5, shoulder = !inner;
                    if (wall) {
                        for (int yy = y - 1; yy <= Math.min(y + 6, limit + 1); yy++)
                            Drawn.set(chunk, cursor.set(bx, yy, bz), LINING);
                    } else {
                        int roof = Math.min(shoulder ? y + 5 : y + 6, limit);
                        for (int yy = y + 1; yy < roof; yy++)
                            Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                        Drawn.set(chunk, cursor.set(bx, roof, bz), d < 0.5 && i % LAMP_EVERY == 0 ? LAMP : LINING);
                        Drawn.set(chunk, cursor.set(bx, roof + 1, bz), LINING);
                        if (shoulder)
                            Drawn.set(chunk, cursor.set(bx, y, bz), LINING);
                        else
                            bed(chunk, cursor, link, i, bx, y, bz, rail);
                        solidify(chunk, cursor, bx, y - 1, bz, LINING);
                    }
                } else if (kind == Railways.Kind.VIADUCT) {
                    if (d > 2.5) {
                        if (link.stationCell(i) && !byKind[whichLink[k]][i < Railways.STATION_LEN ? 0 : 1])
                            station(context, chunk, cursor, link, i, bx, bz, y, kind, top);
                        continue;
                    }
                    for (int yy = Math.min(limit, Math.max(sky, y + 5)); yy > y; yy--)
                        Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                    Drawn.set(chunk, cursor.set(bx, y - 1, bz), BRICKS);
                    if (inner) {
                        bed(chunk, cursor, link, i, bx, y, bz, rail);
                        // a pier under the middle every PIER_EVERY cells, down to the ground or the sea bed; never on a
                        // road: at a crossing one outside each kerb, and one in a dual carriageway's median
                        if (columns.pier(PIER_EVERY, k, bx, bz, y))
                            for (int yy = y - 2; yy > floor; yy--) {
                                BlockState was = chunk.getBlockState(cursor.set(bx, yy, bz));
                                if (!was.isAir() && was.getFluidState().isEmpty() && !was.canBeReplaced()
                                        && !was.is(BlockTags.LEAVES) && !was.is(BlockTags.LOGS))
                                    break;
                                Drawn.set(chunk, cursor, BRICKS);
                            }
                    } else {
                        Drawn.set(chunk, cursor.set(bx, y, bz), BRICKS);
                        Drawn.set(chunk, cursor.set(bx, y + 1, bz), WALL);
                    }
                } else if (kind == Railways.Kind.LEVEL) {
                    // across a highway on its own deck: the road stays under the rail; the kerb, a half-block step (a
                    // slab: a rail cannot stand on one) and anything standing on the deck within the line's width are
                    // cleared
                    if (d <= 2.5) {
                        for (int yy = y + 1; yy <= y + 5; yy++)
                            Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                        if (!link.twin() || railways.onRoad(bx, bz, 0)) {
                            solidify(chunk, cursor, bx, y, bz, STONE);
                            if (rail)
                                Drawn.set(chunk, cursor.set(bx, y + 1, bz), railState(link, i));
                        } else {
                            // a main line's level run is longer than the road is wide (its second track crosses a
                            // few cells along): off the deck, the bed as on the ground
                            for (int yy = top + 1; yy < y; yy++)
                                Drawn.set(chunk, cursor.set(bx, yy, bz), STONE);
                            if (inner) {
                                bed(chunk, cursor, link, i, bx, y, bz, rail);
                                solidify(chunk, cursor, bx, y - 1, bz, STONE);
                            } else
                                Drawn.set(chunk, cursor.set(bx, y, bz), dressing);
                        }
                    } else if (stopLine != null && d >= 3 && d < 4 && columns.carriageway(bx, bz, y))
                        RailCrossingDrawing.stopLine(chunk, cursor, bx, y, bz, stopLine); // where the traffic waits
                } else {
                    if (d <= 2.5) {
                        for (int yy = Math.min(limit, Math.max(sky, y + 5)); yy > y; yy--)
                            Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                        for (int yy = top + 1; yy < y; yy++)
                            Drawn.set(chunk, cursor.set(bx, yy, bz), STONE);
                        if (inner) {
                            bed(chunk, cursor, link, i, bx, y, bz, rail);
                            solidify(chunk, cursor, bx, y - 1, bz, STONE);
                        } else
                            Drawn.set(chunk, cursor.set(bx, y, bz), dressing);
                    } else {
                        // the slopes: 1:1 down to the bed through higher ground, up to it from lower
                        double e = d - 2.5;
                        int cutTo = y + (int) Math.ceil(e), bankTo = y - (int) Math.ceil(e);
                        boolean kept = columns.keepsOff(pass, k, bx, bz);
                        // the terrain mod has refilled its lakes to the level of the ground it remembers: a cutting is
                        // drained down its slopes, and its outermost row holds back what lies beyond (as a highway's)
                        for (int yy = sky; again && !kept && yy > Math.max(cutTo, top); yy--) {
                            var fluid = chunk.getFluidState(cursor.set(bx, yy, bz));
                            if (!fluid.isEmpty())
                                Drawn.set(chunk, cursor, e > Railways.SIDE - 0.5 && fluid.isSource() ? STONE : AIR);
                        }
                        if (kept) {
                            // a road's, or another line's: not this line's to cut or bank
                        } else if (top > cutTo) {
                            for (int yy = sky; yy > cutTo; yy--)
                                Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
                            Drawn.set(chunk, cursor.set(bx, cutTo, bz), dressing);
                        } else if (top < bankTo && bankTo - top <= Railways.FILL_MAX + Railways.SIDE) {
                            for (int yy = top + 1; yy < bankTo; yy++)
                                Drawn.set(chunk, cursor.set(bx, yy, bz), STONE);
                            Drawn.set(chunk, cursor.set(bx, bankTo, bz), dressing);
                        }
                    }
                }
                if (link.stationCell(i) && !byKind[whichLink[k]][i < Railways.STATION_LEN ? 0 : 1])
                    station(context, chunk, cursor, link, i, bx, bz, y, kind, top);
                buffer(chunk, cursor, link, bx, bz);
            }
        for (Railways.Link link : links) {
            RailCrossingDrawing.furnish(railways, chunk, cursor, link, minX, minZ, railways.gates(),
                    RailRuin.at(context, pos.x, pos.z));
            for (int end = 0; end < 2; end++)
                path(context, railways, chunk, cursor, link, end, minX, minZ);
        }
        StationDrawing.draw(context, railways, chunk, links);
        // (a kit after the stations: its station block stands ON a station kind's platform and its platform edge IN
        // it, and the kind's drawing, coming second, took both away: read back 2026-12-20, four of four gone)
        for (int l = 0; l < kits.length; l++)
            if (kits[l] != null)
                kits[l].draw(railways, context, chunk, links.get(l));
        trainMods(context, railways, chunk, cursor, links, false, !again); // (a train is an entity: parked once)
    }

    /** How far from a station's buffer its stop is looked for first (the rail a train waits on), in cells. */
    private static final int STOP_FROM = 3;

    /**
     * The train mods at a station (both its ends are termini), after its platforms are drawn, as the subway's
     * ({@code Support/Railway}): with Improvement Minecarts and {@code cities.railways.stops}, each track's stop near
     * the buffers, a gold block under a vanilla rail (a terminus: the train waits there, then goes back), and a sign
     * beside that rail, on the side away from its platform, whose first line the mod announces; with a train mod that
     * has a train to stand on rails (Choo Choo), at the odds {@code cities.railways.oddsOfTrain}, a train waiting on
     * one track, facing out of the station, its carriages behind it toward the buffers.
     */
    private static void trainMods(CityWorldGenerator context, Railways railways, ChunkAccess chunk, BlockPos.MutableBlockPos cursor,
            List<Railways.Link> links, boolean signs, boolean park) {
        var settings = context.getSettings().cities == null ? null : context.getSettings().cities.railways();
        if (settings == null)
            return;
        boolean stops = Railway.marksStops(settings.stops());
        boolean trains = settings.oddsOfTrain() > 0 && Railway.anyTrain();
        if (!stops && !trains)
            return;
        ChunkPos pos = chunk.getPos();
        int carriages = context.getSettings().trainCarriages;
        for (Railways.Link link : links)
            for (int end = 0; end < 2; end++) {
                int n = link.cells();
                // (on vanilla rails only: a line in a train mod's own track has that mod's stations and trains)
                if (n < 2 * Railways.STATION_LEN
                        || me.daddychurchill.CityWorld.integration.TrackKits.of(context, railways, link) != null)
                    continue;
                boolean atA = end == 0;
                java.util.function.IntUnaryOperator cell = f -> atA ? f : n - 1 - f;
                CitySites.Site here = end == 0 ? link.a() : link.b();
                if (stops) {
                    int f = STOP_FROM;
                    while (f < Railways.STATION_LEN / 2 && link.powered()[cell.applyAsInt(f)])
                        f++;
                    int i = cell.applyAsInt(f);
                    String name = me.daddychurchill.CityWorld.Support.PlaceNames.cityAt(context, here.centreX() >> 4,
                            here.centreZ() >> 4);
                    for (int t = 0; t < (link.twin() ? 2 : 1); t++) {
                        int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ(), y = link.bed()[i];
                        if (!signs && x >> 4 == pos.x && z >> 4 == pos.z) {
                            Drawn.set(chunk, cursor.set(x, y, z), Railway.terminusBlock().getBlockState());
                            Drawn.set(chunk, cursor.set(x, y + 1, z), withRailShape(Railway.stopRail().getBlockState(),
                                    link.shape()[i]));
                        }
                        // the sign once the station is cleared and swept (at the fill stage the cell is still ground)
                        if (!signs)
                            continue;
                        // the sign: toward the other track on a main line, else on the side away from the platform
                        int p = end == 0 ? link.platformA() : link.platformB();
                        int sx = link.twin() ? Integer.signum(link.twinX()) * (t == 0 ? 1 : -1) : -Railways.DX[p];
                        int sz = link.twin() ? Integer.signum(link.twinZ()) * (t == 0 ? 1 : -1) : -Railways.DZ[p];
                        int bx = x + sx, bz = z + sz;
                        if (bx >> 4 != pos.x || bz >> 4 != pos.z || !chunk.getBlockState(cursor.set(bx, y + 1, bz)).isAir()
                                || !chunk.getBlockState(cursor.set(bx, y, bz)).isSolid())
                            continue;
                        int facing = 0;
                        for (int k = 0; k < 4; k++)
                            if (Railways.DX[k] == -sx && Railways.DZ[k] == -sz)
                                facing = k;
                        sign(chunk, new BlockPos(bx, y + 1, bz), facing, name, "terminus");
                    }
                }
                if (trains && park) {
                    int i0 = cell.applyAsInt(0);
                    me.daddychurchill.CityWorld.Support.Odds odds = new me.daddychurchill.CityWorld.Support.Odds(
                            context.getWorldSeed() ^ (0x7A1A5L * link.x()[i0] + 0x51EDL * link.z()[i0] + end));
                    if (!odds.playOdds(settings.oddsOfTrain()))
                        continue;
                    int t = link.twin() && odds.flipCoin() ? 1 : 0;
                    // the locomotive with room behind it for its carriages, down to the cell by the buffer
                    int head = 1 + (int) Math.ceil(Railway.SPACING * carriages);
                    int i = cell.applyAsInt(head), next = cell.applyAsInt(head + 1);
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    if (x >> 4 != pos.x || z >> 4 != pos.z)
                        continue;
                    int dx = Integer.signum(link.x()[next] - link.x()[i]), dz = Integer.signum(link.z()[next] - link.z()[i]);
                    Railway.parkTrain(chunk, 0, x, link.bed()[i] + 1, z, dx, dz, carriages, head, odds,
                            RailRuin.stands(context, pos.x, pos.z));
                }
            }
    }

    /** How far a station's path looks along the city's edge for a street to meet, either way, in blocks. */
    private static final int PATH_SEARCH = 64;
    /** How far a station's path goes to reach its city's edge. */
    private static final int PATH_REACH = 64;

    /**
     * The columns of a station's footpath, each with its heading: from the platform on the city's side to the nearest
     * street of the city that has an open side (a road lot of the city's plan on the city's edge), as two straight legs,
     * by dry land where there is any and never across the track. Outside the city only: the street meets it. Reads
     * the city's plan: for drawing, and once a station ({@code Link.memo}).
     */
    @SuppressWarnings("unchecked")
    private static List<int[]> pathOf(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        Object known = link.memo().get(end);
        if (known != null)
            return (List<int[]>) known;
        synchronized (link.memo()) {
            known = link.memo().get(end);
            if (known == null)
                link.memo().set(end, known = planPath(context, railways, link, end));
        }
        return (List<int[]>) known;
    }

    /** Where a station's footpath leaves the platform: its first column {x, z, heading}, or null where it has none. */
    static int[] pathStart(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        List<int[]> legs = pathOf(context, railways, link, end);
        return legs.isEmpty() ? null : legs.get(0);
    }

    /** A station's footpath for the survey: its columns as {@code x,z,y,kind} (kind 1: across a street's verge). */
    static String pathForSurvey(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        StringBuilder out = new StringBuilder();
        for (int[] leg : pathOf(context, railways, link, end))
            out.append(leg[0]).append(',').append(leg[1]).append(',').append(leg[Y]).append(',').append(leg[KIND]).append(' ');
        return out.toString().trim();
    }

    /** Whether the city's plan builds on this chunk: a path goes round it, and across the city's open ground. */
    private static boolean built(CityWorldGenerator context, CitySites sites, java.util.Map<Long, Boolean> known, int cx, int cz) {
        return known.computeIfAbsent(columnKey(cx, cz), key -> {
            if (!sites.isCityChunk(cx, cz))
                return false;
            me.daddychurchill.CityWorld.Plats.PlatLot lot = context.getPlatMap(cx, cz).getMapLot(cx, cz);
            return lot != null && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
        });
    }

    /** A lot people walk on: a street, a paved square, a park. A station's footpath may end at any of them. */
    private static boolean walkedOn(me.daddychurchill.CityWorld.Plats.PlatLot lot) {
        return lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ConcreteLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ParkLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.PlazaLot;
    }

    private static long columnKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** A footpath's column: where it is, its heading, the y of the block walked on, and which kind of cell it is. */
    private static final int Y = 3, KIND = 4;
    /** A cell laid at its planned height on open ground; and one across the soft edge of a street's own lot. */
    private static final int OPEN = 0, VERGE = 1;
    /** The exact ground is read once in this many cells of a path, and the rest lie between. */
    private static final int PATH_EXACT = 4;
    /** A path is cut into the ground no deeper than this, and banked up no higher; past it, it is a walk on piles. */
    private static final int PATH_CUT = 6, PATH_FILL = 3;
    /** A road's bridge this far over the ground is walked under, not onto. */
    private static final int PATH_UNDER = 4;

    private static List<int[]> planPath(CityWorldGenerator context, Railways railways, Railways.Link link, int end) {
        CitySites sites = railways.sitesForSurvey();
        int n = link.cells();
        int c = end == 0 ? 0 : n - 1;
        int move = end == 0 ? Railways.moveOf(link.x()[1] - link.x()[0], link.z()[1] - link.z()[0])
                : Railways.moveOf(link.x()[n - 1] - link.x()[n - 2], link.z()[n - 1] - link.z()[n - 2]);
        int toward = end == 0 ? (move + 2) % 4 : move; // along the track, from the station toward its city end
        int p = end == 0 ? link.platformA() : link.platformB();
        // the platform's outer edge: past the second track where that is on the city's side
        int out = 5 + Math.max(0, link.twinX() * Railways.DX[p] + link.twinZ() * Railways.DZ[p]);
        // where the path may begin: across from the platform (its city end, its middle, its far end), or on from its
        // city end
        int inward = end == 0 ? 1 : -1; // cells from the city end into the station
        int[][] starts = { { c + inward * 3, p }, { c + inward * (Railways.STATION_LEN / 2), p },
                { c + inward * (Railways.STATION_LEN - 4), p }, { c, toward } };
        java.util.Map<Long, Boolean> known = new java.util.HashMap<>();
        // where it may end: beside a street chunk with open ground on one side (outside the city, or a lot of the
        // city's that nothing is built on), at the middle of that side; or at a square or a park the same way
        // (owner, 2026-12-18: "could have connected to the park/plaza lot nearby ... ok to connect to pedestrian areas")
        int mid = c + inward * (Railways.STATION_LEN / 2);
        List<int[]> doors = new java.util.ArrayList<>();
        int reach = PATH_REACH / 16 + 1;
        for (int cx = (link.x()[mid] >> 4) - reach; cx <= (link.x()[mid] >> 4) + reach; cx++)
            for (int cz = (link.z()[mid] >> 4) - reach; cz <= (link.z()[mid] >> 4) + reach; cz++) {
                if (!sites.isCityChunk(cx, cz) || sites.isRiverChunk(cx, cz) || !walkedOn(context.getPlatMap(cx, cz).getMapLot(cx, cz)))
                    continue;
                for (int side = 0; side < 4; side++)
                    if (!built(context, sites, known, cx + Railways.DX[side], cz + Railways.DZ[side]))
                        doors.add(new int[] { cx * 16 + (Railways.DX[side] > 0 ? 16 : Railways.DX[side] < 0 ? -1 : 8),
                                cz * 16 + (Railways.DZ[side] > 0 ? 16 : Railways.DZ[side] < 0 ? -1 : 8), cx, cz, side });
            }
        // the line's own columns near the station: a path does not cross the track
        java.util.Set<Long> track = new java.util.HashSet<>();
        for (int t = 0; t < (link.twin() ? 2 : 1); t++)
            for (int k = 0; k < Math.min(n, 320); k++) {
                int i = c + inward * k;
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        track.add(columnKey(link.x()[i] + t * link.twinX() + dx, link.z()[i] + t * link.twinZ() + dz));
            }
        // every start to every street end, as two straight legs either way round: the shortest, a block over water
        // counted as eight (a path that had dry land to go by went into the sea: owner, 2026-12-17). A path that
        // comes to a highway on the way has arrived: it ends at the kerb (one was laid across the carriageway to a
        // street's end in the middle of it: owner, 2026-12-18, "path over the road").
        java.util.Map<Long, Integer> decks = new java.util.HashMap<>();
        List<int[]> legs = List.of();
        double bestCost = Double.MAX_VALUE;
        int[] bestDoor = null;
        int bestDeck = Integer.MIN_VALUE, bestStart = c, bestHeld = 0;
        // a station with a building or a forecourt (StationKinds): the path leaves by its door and across its
        // forecourt, level, and begins past them; by the platform's end only where there is no other way
        boolean front = StationDrawing.hasFront(context, railways, link, end);
        for (int[] start : starts) {
            int head = start[1];
            int[] inside = StationDrawing.leadAndHeld(context, railways, link, end, start[0], head == p);
            int lead = inside[0];
            int off = head == p ? out - 1 : out - 2; // from the platform's edge, or along its middle
            int sx = link.x()[start[0]] + Railways.DX[p] * off, sz = link.z()[start[0]] + Railways.DZ[p] * off;
            for (int[] door : doors) {
                if (Math.max(Math.abs(door[0] - sx), Math.abs(door[1] - sz)) > PATH_REACH + PATH_SEARCH)
                    continue;
                for (int order = 0; order < 2; order++) {
                    List<int[]> way = new java.util.ArrayList<>();
                    int x = sx, z = sz, deck = Integer.MIN_VALUE;
                    boolean good = true;
                    // clear of the platform first, the way the start faces
                    for (int k = 0; k < lead; k++)
                        way.add(new int[] { x += Railways.DX[head], z += Railways.DZ[head], head });
                    for (int leg = 0; leg < 2 && good && deck == Integer.MIN_VALUE; leg++) {
                        boolean alongX = (leg == 0) == (order == 0);
                        int to = alongX ? door[0] : door[1];
                        int heading = alongX ? (to > x ? 0 : 2) : (to > z ? 1 : 3);
                        while (good && (alongX ? x : z) != to) {
                            int nx = x + Railways.DX[heading], nz = z + Railways.DZ[heading];
                            deck = deckAt(railways, decks, nx, nz);
                            if (deck == Integer.MAX_VALUE)
                                good = false; // a bridge's parapet in the way
                            if (deck != Integer.MIN_VALUE)
                                break;
                            way.add(new int[] { x = nx, z = nz, heading });
                            good = !track.contains(columnKey(x, z)) && !built(context, sites, known, x >> 4, z >> 4);
                        }
                    }
                    if (!good || way.size() >= bestCost)
                        continue;
                    // (and a way out where the station's building has room before one where it has none)
                    double cost = way.size() + (front && head != p ? 1000 : 0) + inside[2] * 500;
                    if (cost >= bestCost)
                        continue;
                    for (int k = 0; k < way.size() && cost < bestCost; k += 4)
                        if (railways.wetAt(way.get(k)[0], way.get(k)[1]))
                            cost += 4 * 8;
                    if (cost < bestCost) {
                        bestCost = cost;
                        legs = way;
                        bestDoor = deck == Integer.MIN_VALUE ? door : null;
                        bestDeck = deck;
                        bestStart = start[0];
                        bestHeld = inside[1];
                    }
                }
            }
        }
        // no street's end near: straight to the city's edge from the platform, where the city is that way
        for (int s = 0; s < starts.length && legs.isEmpty(); s++) {
            int head = starts[s][1];
            int[] inside = StationDrawing.leadAndHeld(context, railways, link, end, starts[s][0], head == p);
            int lead = inside[0];
            int off = head == p ? out - 1 : out - 2;
            int x = link.x()[starts[s][0]] + Railways.DX[p] * off, z = link.z()[starts[s][0]] + Railways.DZ[p] * off;
            List<int[]> way = new java.util.ArrayList<>();
            boolean met = false;
            int deck = Integer.MIN_VALUE;
            for (int k = 0; k < PATH_REACH + lead && !met; k++) {
                x += Railways.DX[head];
                z += Railways.DZ[head];
                deck = k < lead ? Integer.MIN_VALUE : deckAt(railways, decks, x, z);
                if (deck == Integer.MAX_VALUE)
                    break; // a bridge's parapet in the way
                met = deck != Integer.MIN_VALUE || k >= lead && built(context, sites, known, x >> 4, z >> 4);
                if (!met)
                    way.add(new int[] { x, z, head });
            }
            if (met) {
                legs = way;
                bestDeck = deck;
                bestStart = starts[s][0];
                bestHeld = inside[1];
            }
        }
        if (legs.isEmpty())
            return legs;
        CitySites.Site town = end == 0 ? link.a() : link.b();
        int from = link.bed()[Math.max(0, Math.min(n - 1, bestStart))] + 1; // the platform's own block
        List<int[]> graded = grade(railways, legs, from, bestDeck != Integer.MIN_VALUE ? bestDeck : town.level(),
                Math.min(bestHeld, legs.size()));
        // at a narrow street the roadway is some way in from the lot's edge, across its verge: the path goes on to it
        // (owner, 2026-12-18: "doesnt go over verge")
        if (bestDoor != null) {
            int cx = bestDoor[2], cz = bestDoor[3], side = bestDoor[4], in = (side + 2) % 4;
            me.daddychurchill.CityWorld.Support.PlatMap map = context.getPlatMap(cx, cz);
            if (map.getMapLot(cx, cz) instanceof me.daddychurchill.CityWorld.Plats.RoadLot road) {
                int deep = road.softEdge(context, map, cx - map.originX, cz - map.originZ, Railways.DX[side], Railways.DZ[side]);
                int x = cx * 16 + (Railways.DX[side] > 0 ? 15 : Railways.DX[side] < 0 ? 0 : 8);
                int z = cz * 16 + (Railways.DZ[side] > 0 ? 15 : Railways.DZ[side] < 0 ? 0 : 8);
                for (int k = 0; k < deep; k++, x += Railways.DX[in], z += Railways.DZ[in])
                    graded.add(new int[] { x, z, in, town.level(), VERGE });
            }
        }
        return graded;
    }

    /** The deck of a highway a path's column would be on ({@code Railways.deckMet}), or {@code Integer.MIN_VALUE}. */
    private static int deckAt(Railways railways, java.util.Map<Long, Integer> known, int x, int z) {
        return known.computeIfAbsent(columnKey(x, z), key -> railways.deckMet(x, z, Integer.MIN_VALUE, PATH_UNDER));
    }

    /**
     * A path's columns with the height each is laid at: the ground's own (read exactly every {@link #PATH_EXACT}
     * cells; over water, a block above it), but never more than a block up or down from one column to the next, from
     * the platform's level at one end to the street's at the other. Where the ground steps more than that the path
     * is cut into the high side. It followed the ground block for block, and ended in a drop of two or three at a
     * platform on a bank and at a city's edge (owner, 2026-12-18: "struggles with elevations").
     */
    private static List<int[]> grade(Railways railways, List<int[]> way, int from, int to, int held) {
        int n = way.size();
        int[] h = new int[n];
        int last = -1, sea = railways.seaLevel();
        for (int i = 0; i < n; i++) {
            if (i % PATH_EXACT != 0 && i != n - 1)
                continue;
            int top = railways.exactGround(way.get(i)[0], way.get(i)[1]);
            h[i] = top < sea - 1 ? sea : top;
            for (int j = last + 1; j < i && last >= 0; j++)
                h[j] = (int) Math.round(h[last] + (h[i] - h[last]) * ((j - last) / (double) (i - last)));
            last = i;
        }
        // within reach of both ends: a step a column from the platform's level and from the street's ({@code held}:
        // the first cells that lie on a station's own floor, through its building and across its forecourt: level)
        for (int i = 0; i < n; i++) {
            int out = i - held;
            int lo = Math.max(from - (out + 1), to - (n - i)), hi = Math.min(from + (out + 1), to + (n - i));
            h[i] = out < 0 ? from
                    : lo > hi ? (int) Math.round(from + (to - from) * ((i + 1) / (double) (n + 1))) : Math.max(lo, Math.min(hi, h[i]));
        }
        // and no step of more than one: the highest such line under the ground's
        for (int i = 1; i < n; i++)
            h[i] = Math.min(h[i], h[i - 1] + 1);
        for (int i = n - 2; i >= 0; i--)
            h[i] = Math.min(h[i], h[i + 1] + 1);
        List<int[]> out = new java.util.ArrayList<>(n + 8);
        for (int i = 0; i < n; i++)
            out.add(new int[] { way.get(i)[0], way.get(i)[1], way.get(i)[2], h[i], OPEN });
        return out;
    }

    /**
     * A footpath from a station's platform to its town ({@link #pathOf}), three wide. Here, as the chunk is filled,
     * only the caves are kept from under it (the carving mask: one had cut a gap through a path). The path itself is
     * laid after the land has its surface ({@link #layPath}): at this stage the ground is bare rock everywhere.
     */
    private static void path(CityWorldGenerator context, Railways railways, ChunkAccess chunk, BlockPos.MutableBlockPos cursor,
            Railways.Link link, int end, int minX, int minZ) {
        if (!(chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto) || tooFar(link, end, minX, minZ))
            return;
        net.minecraft.world.level.chunk.CarvingMask carving = proto.getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving.AIR);
        int floor = chunk.getMinBuildHeight(), roof = (chunk.getMaxBuildHeight() - 1) - 1;
        for (int[] leg : pathOf(context, railways, link, end))
            for (int w = -1; w <= 1; w++) {
                int bx = leg[0] - Railways.DZ[leg[2]] * w, bz = leg[1] + Railways.DX[leg[2]] * w;
                if (leg[KIND] != OPEN || bx < minX || bx > minX + 15 || bz < minZ || bz > minZ + 15)
                    continue;
                for (int yy = Math.max(floor, leg[Y] - 6); yy <= Math.min(roof, leg[Y] + 3); yy++)
                    carving.set(bx & 15, yy, bz & 15);
            }
    }

    /** Whether a station is too far from a chunk for its path to reach it. */
    private static boolean tooFar(Railways.Link link, int end, int minX, int minZ) {
        int c = end == 0 ? 0 : link.cells() - 1;
        int reach = Railways.STATION_LEN + PATH_REACH + PATH_SEARCH + 32;
        return Math.abs(link.x()[c] - (minX + 8)) > reach || Math.abs(link.z()[c] - (minZ + 8)) > reach;
    }

    /** What a path may dig through and clear from over itself: the land's own blocks and what grows on it. */
    private static boolean pathClears(BlockState state) {
        return state.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)
                || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE) || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** The block a path is made of over this ground: dirt path on earth, sandstone on sand, cobblestone on rock. */
    private static BlockState pathBlock(BlockState ground) {
        return ground.is(Blocks.GRASS_BLOCK) || ground.is(BlockTags.DIRT) || ground.is(Blocks.DIRT_PATH)
                ? Blocks.DIRT_PATH.defaultBlockState()
                : ground.is(Blocks.SAND) || ground.is(Blocks.SANDSTONE) ? Blocks.SANDSTONE.defaultBlockState()
                : ground.is(Blocks.RED_SAND) || ground.is(Blocks.RED_SANDSTONE) ? Blocks.RED_SANDSTONE.defaultBlockState()
                : Blocks.COBBLESTONE.defaultBlockState();
    }

    /**
     * Lays a station's footpath across the 3x3 chunks of a sweep, each column at its planned height
     * ({@link #grade}): dirt path on grass and earth, sandstone on sand, cobblestone on anything else, a plank walk
     * on piles over water and over a drop. Where the ground is higher the path is cut into it, where it is a little
     * lower the path is banked up. Never gravel: that is the track's bed, and a path of it read as a line running
     * into the street (owner, 2026-12-17). Never on a highway's deck, and not in a built lot.
     */
    private static void layPath(CityWorldGenerator context, Railways railways, WorldGenLevel level, BlockPos.MutableBlockPos cursor,
            Railways.Link link, int end, int x0, int z0) {
        if (tooFar(link, end, x0 + 16, z0 + 16))
            return;
        CitySites sites = railways.sitesForSurvey();
        List<int[]> legs = pathOf(context, railways, link, end);
        java.util.Map<Long, Boolean> known = new java.util.HashMap<>();
        int floor = level.getMinBuildHeight();
        for (int l = 0; l < legs.size(); l++) {
            int[] leg = legs.get(l);
            if (leg[KIND] != OPEN)
                continue;
            for (int w = -1; w <= 1; w++) {
                int bx = leg[0] - Railways.DZ[leg[2]] * w, bz = leg[1] + Railways.DX[leg[2]] * w;
                if (bx < x0 || bx > x0 + 47 || bz < z0 || bz > z0 + 47 || !level.hasChunk(bx >> 4, bz >> 4)
                        || built(context, sites, known, bx >> 4, bz >> 4)
                        || StationDrawing.owns(context, railways, link, end, bx, bz))
                    continue;
                // the ground under any tree, plant or water
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz) - 1;
                BlockState top = level.getBlockState(cursor.set(bx, y, bz));
                while (y > floor + 1 && (top.isAir() || top.is(BlockTags.LEAVES) || top.is(BlockTags.LOGS) || top.canBeReplaced()))
                    top = level.getBlockState(cursor.set(bx, --y, bz));
                if (top.is(BlockTags.RAILS) || top.is(GRAVEL.getBlock()) && nearTrack(link, bx, bz) || top.is(PLATFORM.getBlock())
                        || top.is(BRICKS.getBlock()) || top.is(REDSTONE.getBlock()) || top.is(Blocks.SPRUCE_PLANKS)
                        || top.is(Blocks.SPRUCE_LOG))
                    continue; // the line's own bed, platform or viaduct; a walk laid by the sweep of another chunk
                int at = leg[Y];
                if (railways.deckMet(bx, bz, y, PATH_UNDER) != Integer.MIN_VALUE)
                    continue; // a road's deck or kerb
                int water = y;
                while (water < y + 48 && !level.getBlockState(cursor.set(bx, water + 1, bz)).getFluidState().isEmpty())
                    water++;
                // where the plan read the ground wrongly by a long way (it reads one column in four), the ground's own
                if (water == y && (y - at > PATH_CUT || at - y > 24))
                    at = y;
                if (water > y || at - y > PATH_FILL) {
                    // over water, or over a drop: planks (a block over the water at the least), on a pile under the
                    // middle every few steps
                    at = Math.max(at, water + 1);
                    level.setBlock(cursor.set(bx, at, bz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                    if (w == 0 && l % 5 == 0)
                        for (int yy = at - 1; yy > y; yy--)
                            level.setBlock(cursor.set(bx, yy, bz), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
                } else if (at >= y) {
                    // level with the ground, or banked up a little on its own kind of block
                    BlockState with = pathBlock(top);
                    BlockState under = with.is(Blocks.DIRT_PATH) ? Blocks.DIRT.defaultBlockState() : with;
                    for (int yy = y + (at > y && top.is(Blocks.GRASS_BLOCK) ? 0 : 1); yy < at; yy++)
                        level.setBlock(cursor.set(bx, yy, bz), under, 2);
                    if (at > y || top != with)
                        level.setBlock(cursor.set(bx, at, bz), with, 2);
                } else {
                    // cut into the ground: only through the land's own blocks
                    boolean land = true;
                    for (int yy = at + 1; yy <= y && land; yy++)
                        land = pathClears(level.getBlockState(cursor.set(bx, yy, bz)));
                    if (!land)
                        continue;
                    for (int yy = y; yy > at; yy--)
                        level.setBlock(cursor.set(bx, yy, bz), AIR, 2);
                    level.setBlock(cursor.set(bx, at, bz), pathBlock(level.getBlockState(cursor.set(bx, at, bz))), 2);
                }
                // headroom: what grows over it, and a tree's trunk all the way up
                for (int yy = at + 1; yy <= at + 3 || yy <= at + 24 && level.getBlockState(cursor.set(bx, yy, bz)).is(BlockTags.LOGS); yy++) {
                    BlockState over = level.getBlockState(cursor.set(bx, yy, bz));
                    if (!over.isAir() && over.getFluidState().isEmpty()
                            && (over.canBeReplaced() || over.is(BlockTags.LEAVES) || over.is(BlockTags.LOGS)))
                        level.setBlock(cursor, AIR, 2);
                }
            }
        }
    }

    /**
     * In a street's own chunk, after the street is drawn: the last blocks of a station's footpath, across the
     * street's verge to its roadway. Only on soft ground (grass, earth, sand): a pavement is the path's end already.
     */
    public static void stepIn(Railways railways, CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
        me.daddychurchill.CityWorld.Support.WorldText.writing(context.text());
        ChunkPos pos = chunk.getPos();
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ(), floor = level.getMinBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Railways.Link link : railways.linksTouching(x0, z0, x0 + 15, z0 + 15))
            for (int end = 0; end < 2; end++) {
                if (tooFar(link, end, x0, z0))
                    continue;
                for (int[] leg : pathOf(context, railways, link, end)) {
                    if (leg[KIND] != VERGE)
                        continue;
                    for (int w = -1; w <= 1; w++) {
                        int bx = leg[0] - Railways.DZ[leg[2]] * w, bz = leg[1] + Railways.DX[leg[2]] * w;
                        if (bx < x0 || bx > x0 + 15 || bz < z0 || bz > z0 + 15)
                            continue;
                        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz) - 1;
                        BlockState top = level.getBlockState(cursor.set(bx, y, bz));
                        while (y > floor + 1 && (top.isAir() || top.canBeReplaced()))
                            top = level.getBlockState(cursor.set(bx, --y, bz));
                        if (!(top.is(Blocks.GRASS_BLOCK) || top.is(BlockTags.DIRT) || top.is(Blocks.SAND) || top.is(Blocks.RED_SAND)))
                            continue;
                        level.setBlock(cursor.set(bx, y, bz), pathBlock(top), 2);
                        for (int yy = y + 1; yy <= y + 2; yy++)
                            if (level.getBlockState(cursor.set(bx, yy, bz)).canBeReplaced()
                                    && level.getBlockState(cursor).getFluidState().isEmpty())
                                level.setBlock(cursor, AIR, 2);
                    }
                }
            }
    }

    /** Whether a column is on a line's own bed (within its shoulders). */
    private static boolean nearTrack(Railways.Link link, int bx, int bz) {
        for (int t = 0; t < (link.twin() ? 2 : 1); t++)
            for (int end = 0; end < 2; end++) {
                int from = end == 0 ? 0 : link.cells() - Railways.STATION_LEN - 8;
                for (int i = Math.max(0, from); i < Math.min(link.cells(), from + Railways.STATION_LEN + 8); i++)
                    if (Math.abs(link.x()[i] + t * link.twinX() - bx) <= 2 && Math.abs(link.z()[i] + t * link.twinZ() - bz) <= 2)
                        return true;
            }
        return false;
    }

    /** The bed at one column: gravel, or under a powered rail a redstone block; and the rail on its own cell. */
    private static void bed(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link, int i, int bx, int y,
            int bz, boolean rail) {
        boolean powered = rail && link.powered()[i];
        Drawn.set(chunk, cursor.set(bx, y, bz), powered ? REDSTONE : GRAVEL);
        if (rail)
            Drawn.set(chunk, cursor.set(bx, y + 1, bz), railState(link, i));
    }

    /** The rail of cell {@code i}: the subway's kit (a rail mod's track where its pools hold one), shaped. */
    public static BlockState railState(Railways.Link link, int i) {
        return railState(link, i, link.powered()[i], false);
    }

    private static BlockState railState(Railways.Link link, int i, boolean powered, boolean worn) {
        BlockState state = (powered ? Railway.booster() : Railway.track(worn)).getBlockState();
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
            Drawn.set(chunk, cursor, with);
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
    private static BlockState dressing(BlockState top, boolean again) {
        if (top.isAir() || !top.getFluidState().isEmpty() || top.is(BlockTags.LEAVES) || top.is(BlockTags.LOGS)
                || top.canBeReplaced() || !again && top.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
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
        int alongOff = Math.abs(dx * Railways.DZ[p]) + Math.abs(dz * Railways.DX[p]);
        if (alongOff != 0)
            return;
        // blocks out from the outer track on the city's side; on a main line, also from the outer track on the other
        int toCity = dx * Railways.DX[p] + dz * Railways.DZ[p];
        int twinToCity = link.twinX() * Railways.DX[p] + link.twinZ() * Railways.DZ[p];
        int across = toCity - Math.max(0, twinToCity);
        if (across < 2 || across > 4) {
            if (!link.twin())
                return;
            across = -toCity - Math.max(0, -twinToCity);
            if (across < 2 || across > 4)
                return;
            p = (p + 2) % 4;
        }
        int fromEnd = atA ? i : link.cells() - 1 - i;
        for (int yy = y + 2; yy <= y + 5; yy++)
            Drawn.set(chunk, cursor.set(bx, yy, bz), AIR);
        Drawn.set(chunk, cursor.set(bx, y + 1, bz), PLATFORM);
        // held up: to the ground on land (a few blocks), on bricks over a viaduct
        if (kind == Railways.Kind.VIADUCT)
            Drawn.set(chunk, cursor.set(bx, y, bz), BRICKS);
        else
            for (int yy = y; yy > Math.max(top, y - 12); yy--)
                Drawn.set(chunk, cursor.set(bx, yy, bz), STONE);
        if (across == 4 && fromEnd % 8 == 3)
            for (int yy = y + 2; yy <= y + 4; yy++)
                Drawn.set(chunk, cursor.set(bx, yy, bz), WALL);
        Drawn.set(chunk, cursor.set(bx, y + 5, bz), ROOF);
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
        Drawn.set(chunk, pos, state);
        if (chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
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
        chunk.setBlockEntity(sign);
    }

    /** The buffer past each end of the line: a rail mod's buffer stop where its pool has one, else an iron block. */
    private static void buffer(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link, int bx, int bz) {
        for (int end = 0; end < 2; end++) {
            int[] at = end == 0 ? link.bufferA() : link.bufferB();
            if ((at[0] != bx || at[1] != bz)
                    && (!link.twin() || at[0] + link.twinX() != bx || at[1] + link.twinZ() != bz))
                continue;
            int i = end == 0 ? 0 : link.cells() - 1;
            int y = link.bed()[i] + 1;
            var stop = Railway.bufferStop();
            if (stop == null)
                Drawn.set(chunk, cursor.set(bx, y, bz), IRON);
            else {
                boolean ew = link.shape()[i] == RailShape.EAST_WEST;
                Drawn.set(chunk, cursor.set(bx, y, bz), withRailShape(stop.getBlockState(),
                        ew ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
            }
        }
    }

    /**
     * After vanilla's decoration: the line is cleared of what grew or was dropped on it (a tree over the track, a
     * plant on a rail, a boulder on the bed), a rail a feature took is laid again, and a cutting is kept dry: water
     * in it is taken out and water standing against its side is walled off with stone (a pond cut in half ran down
     * the slope onto the track: owner, 2026-12-17). Swept across the 3x3 chunks decoration can write to, as the
     * highways are.
     */
    public static void sweep(Railways railways, CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk) {
        me.daddychurchill.CityWorld.Support.WorldText.writing(context.text());
        ChunkPos pos = chunk.getPos();
        int x0 = pos.getMinBlockX() - 16, z0 = pos.getMinBlockZ() - 16;
        List<Railways.Link> links = railways.linksTouching(x0, z0, x0 + 47, z0 + 47);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        final int w = 48, r = (int) Math.ceil(REACH);
        double[] dist = new double[w * w];
        int[] cell = new int[w * w], bedTop = new int[w * w], railBed = new int[w * w];
        java.util.ArrayList<Railways.Link> kitLinks = new java.util.ArrayList<>();
        java.util.ArrayList<me.daddychurchill.CityWorld.integration.TrackKit> kitsHere = new java.util.ArrayList<>();
        // what of a tree was cut off the line, for the leaves it held (owner, 2026-12-21: "tree remnants", a
        // trunk's foot left on the bed and its top over the track)
        int[] cut = { Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE };
        // (8.2) what the years have left of the lines here, by chunk: the sweep lays a line again from every chunk beside
        // it, so whatever is missing is missing by its place, the same each time (RailRuin)
        RailRuin[] ruins = new RailRuin[9];
        boolean ruined = false;
        for (int k = 0; k < 9; k++)
            ruined |= (ruins[k] = RailRuin.at(context, pos.x + k / 3 - 1, pos.z + k % 3 - 1)) != null;
        for (Railways.Link link : links) {
            // (a train mod's track stays whole in a ruin: no hole under it, nothing grown on it)
            boolean kitHere = ruined && me.daddychurchill.CityWorld.integration.TrackKits.of(context, railways, link) != null;
            java.util.Map<Long, int[]> holes = ruined && !kitHere ? holes(context, link, x0, z0) : java.util.Map.of();
            for (int end = 0; end < 2; end++)
                layPath(context, railways, level, cursor, link, end, x0, z0);
            RailCrossingDrawing.sweep(railways, level, cursor, link, x0, z0);
            java.util.Arrays.fill(dist, Double.MAX_VALUE);
            java.util.Arrays.fill(bedTop, Integer.MIN_VALUE);
            java.util.Arrays.fill(railBed, Integer.MIN_VALUE);
            int tracks = link.twin() ? 2 : 1;
            // a train mod's track on this line (integration/TrackKit): it keeps its own track as planned
            me.daddychurchill.CityWorld.integration.TrackKit kit = null;
            boolean kitAsked = false;
            for (int t = 0; t < tracks; t++)
                for (int i = 0; i < link.cells(); i++) {
                    int bx = link.x()[i] + t * link.twinX(), bz = link.z()[i] + t * link.twinZ();
                    if (bx < x0 - r || bx > x0 + 47 + r || bz < z0 - r || bz > z0 + 47 + r)
                        continue;
                    if (!kitAsked) {
                        kit = me.daddychurchill.CityWorld.integration.TrackKits.of(context, railways, link);
                        kitAsked = true;
                    }
                    int y = link.bed()[i];
                    // the columns this cell is the nearest of, and the bed's own (the cell and the eight round it)
                    for (int x = Math.max(0, bx - x0 - r); x <= Math.min(w - 1, bx - x0 + r); x++)
                        for (int z = Math.max(0, bz - z0 - r); z <= Math.min(w - 1, bz - z0 + r); z++) {
                            double d = Math.hypot(x0 + x - bx, z0 + z - bz);
                            int k = x * w + z;
                            if (d <= REACH && d < dist[k]) {
                                dist[k] = d;
                                cell[k] = i;
                            }
                            if (d < 1.5)
                                bedTop[k] = Math.max(bedTop[k], y);
                            if (d < 0.01)
                                railBed[k] = y;
                        }
                    if (bx < x0 || bx > x0 + 47 || bz < z0 || bz > z0 + 47 || !level.hasChunk(bx >> 4, bz >> 4))
                        continue;
                    // (8.2: over a ruin that is overgrown the trees stay)
                    RailRuin wild = link.stationCell(i) ? null : ruins[((bx - x0) >> 4) * 3 + ((bz - z0) >> 4)];
                    for (int yy = y + 2; yy <= y + 5; yy++) {
                        BlockState there = level.getBlockState(cursor.set(bx, yy, bz));
                        if (!there.isAir() && !(wild != null && wild.overgrown() && CountryRailDrawing.grows(there)))
                            level.setBlock(cursor, AIR, 2);
                    }
                    // the bed and the rail as planned (a highway's own sweep clears its headroom, which at a low crossing
                    // took the bed from under the rail: measured, link 9 of the test seed), and a deck under a viaduct's bed
                    RailRuin ruin = link.stationCell(i) ? null : ruins[((bx - x0) >> 4) * 3 + ((bz - z0) >> 4)];
                    if (ruin != null && kit == null) {
                        worn(level, cursor, link, i, t, bx, y, bz, ruin, holes.containsKey(columnKey(bx, bz)));
                        continue;
                    }
                    BlockState bedWant = link.powered()[i] ? REDSTONE : GRAVEL;
                    // (a station's stop for Improvement Minecarts, trainMods: its block and vanilla rail kept)
                    BlockState bedHas = level.getBlockState(cursor.set(bx, y, bz));
                    boolean stop = link.stationCell(i) && Railway.isStopMarker(bedHas);
                    if (kit == null && link.kind()[i] != Railways.Kind.LEVEL && bedHas != bedWant && !stop)
                        level.setBlock(cursor, bedWant, 2); // (on a level crossing the road's own deck)
                    if (link.kind()[i] == Railways.Kind.VIADUCT && level.getBlockState(cursor.set(bx, y - 1, bz)).isAir())
                        level.setBlock(cursor, BRICKS, 2);
                    BlockState want = railState(link, i);
                    if (kit == null && !stop && level.getBlockState(cursor.set(bx, y + 1, bz)) != want)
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
            if (kit != null) {
                kit.sweep(railways, context, level, chunk, link);
                kitLinks.add(link);
                kitsHere.add(kit);
            }
            final me.daddychurchill.CityWorld.integration.TrackKit keeper = kit;
            // the buffers stand on the bed: not swept off it
            for (int t = 0; t < tracks; t++)
                for (int[] at : new int[][] { link.bufferA(), link.bufferB() }) {
                    int x = at[0] + t * link.twinX() - x0, z = at[1] + t * link.twinZ() - z0;
                    if (x >= 0 && x < w && z >= 0 && z < w)
                        bedTop[x * w + z] = Integer.MIN_VALUE;
                }
            for (int x = 0; x < w; x++)
                for (int z = 0; z < w; z++) {
                    int k = x * w + z;
                    if (dist[k] == Double.MAX_VALUE || !level.hasChunk((x0 + x) >> 4, (z0 + z) >> 4))
                        continue;
                    int bx = x0 + x, bz = z0 + z;
                    RailRuin years = ruins[(x >> 4) * 3 + (z >> 4)];
                    boolean overgrown = years != null && years.overgrown() && !link.stationCell(cell[k]); // (8.2)
                    // the bed, shoulder to shoulder: nothing stands on it but the rails (a forest's mossy boulders did)
                    if (bedTop[k] != Integer.MIN_VALUE) {
                        // (a kit's track is not on every cell, a curve has no blocks at all, and what a kit lays it keeps)
                        int from = keeper == null && railBed[k] != Integer.MIN_VALUE ? Math.max(railBed[k] + 2, bedTop[k] + 1)
                                : bedTop[k] + 1;
                        // (a tree in the bed itself: where a train mod's track runs below the line's height its bed
                        // gives way, and a spruce grew in the hole)
                        if (CountryRailDrawing.grows(level.getBlockState(cursor.set(bx, bedTop[k], bz))))
                            from = bedTop[k];
                        for (int yy = from; yy <= bedTop[k] + 4; yy++) {
                            BlockState there = level.getBlockState(cursor.set(bx, yy, bz));
                            // (a station's stop sign stands on its bed, trainMods: a neighbour's sweep took it)
                            if (!there.isAir() && !there.is(BlockTags.RAILS) && !(overgrown && CountryRailDrawing.grows(there))
                                    && !(yy == bedTop[k] + 1 && ruins[(x >> 4) * 3 + (z >> 4)] != null && RailRuin.mayStand(there))
                                    && !(there.is(BlockTags.STANDING_SIGNS) && link.stationCell(cell[k]))
                                    && (keeper == null || !keeper.keeps(there)))
                                cutOff(level, cursor, there, cut);
                        }
                    }
                    // a cutting, kept dry
                    Railways.Kind kind = link.kind()[cell[k]];
                    if (kind != Railways.Kind.GROUND)
                        continue;
                    // the bed's shoulders too, away from a station's platform
                    int near = cell[k];
                    if (dist[k] <= 2.5 && bedTop[k] == Integer.MIN_VALUE && !link.stationCell(near)
                            && !link.stationCell(Math.max(0, near - 2)) && !link.stationCell(Math.min(link.cells() - 1, near + 2)))
                        for (int yy = link.bed()[near] + 1; yy <= link.bed()[near] + 4; yy++) {
                            BlockState there = level.getBlockState(cursor.set(bx, yy, bz));
                            if (!there.isAir() && !there.is(BlockTags.RAILS) && !there.is(GRAVEL.getBlock())
                                    && !(overgrown && CountryRailDrawing.grows(there))
                                    && !(ruins[(x >> 4) * 3 + (z >> 4)] != null && RailRuin.mayStand(there))
                                    && (keeper == null || !keeper.keeps(there)))
                                cutOff(level, cursor, there, cut);
                        }
                    int surface = link.bed()[cell[k]] + (dist[k] <= 2.5 ? 0 : (int) Math.ceil(dist[k] - 2.5));
                    for (int yy = surface + 1; yy <= surface + 14; yy++) {
                        if (!level.getBlockState(cursor.set(bx, yy, bz)).getFluidState().isEmpty())
                            level.setBlock(cursor, AIR, 2);
                        for (int side = 0; side < 4; side++) {
                            int nx = x + Railways.DX[side], nz = z + Railways.DZ[side];
                            if (nx < 0 || nx >= w || nz < 0 || nz >= w || dist[nx * w + nz] != Double.MAX_VALUE
                                    || !level.hasChunk((x0 + nx) >> 4, (z0 + nz) >> 4))
                                continue; // (a column of the cutting itself is dried above)
                            if (!level.getBlockState(cursor.set(x0 + nx, yy, z0 + nz)).getFluidState().isEmpty())
                                level.setBlock(cursor, STONE, 2);
                        }
                    }
                }
            if (ruined)
                wear(level, chunk, cursor, link, ruins, holes, dist, cell, railBed, x0, z0, kitHere);
        }
        if (cut[0] <= cut[1])
            CountryRailDrawing.unhang(level, pos, cut[0], cut[1], cut[2], cut[3], cut[4], cut[5]);
        StationDrawing.sweep(context, railways, level, chunk, links);
        // (and the kits once more: a station kind's sweep makes its platform whole again, the kit's platform edge
        // with it. Read back 2026-12-20: 160 of 160 Transit Railway platform blocks were the kind's own stone)
        for (int k = 0; k < kitsHere.size(); k++)
            kitsHere.get(k).sweep(railways, context, level, chunk, kitLinks.get(k));
        trainMods(context, railways, chunk, cursor, links, true, false);
    }

    /** How many cells of a line there may be one hole in the edge of a viaduct ({@link #holes}). */
    private static final int HOLE_EVERY = 24;

    /**
     * (8.2) The columns a ruined viaduct has lost, near these 3x3 chunks: a piece out of one of its edges in so many cells,
     * as far in as the track or nearly. By column: {the bed's y there, how many blocks down it goes}. Worked out from
     * the line alone, whichever chunk asks.
     */
    private static java.util.Map<Long, int[]> holes(CityWorldGenerator context, Railways.Link link, int x0, int z0) {
        java.util.Map<Long, int[]> out = new java.util.HashMap<>();
        int n = link.cells();
        long id = columnKey(link.x()[0], link.z()[0]);
        stretch: for (int s = 0; (s + 1) * HOLE_EVERY < n; s++) {
            int c = s * HOLE_EVERY + HOLE_EVERY / 2;
            if (link.x()[c] < x0 - 40 || link.x()[c] > x0 + 87 || link.z()[c] < z0 - 40 || link.z()[c] > z0 + 87)
                continue;
            RailRuin ruin = RailRuin.at(context, link.x()[c] >> 4, link.z()[c] >> 4);
            int[] bite = ruin == null ? null : ruin.bite(id, s, HOLE_EVERY - 10);
            if (bite == null)
                continue;
            int at = s * HOLE_EVERY + 5 + bite[0];
            for (int i = at - 4; i <= at + 4; i++)
                if (link.kind()[i] != Railways.Kind.VIADUCT || link.stationCell(i) || link.bed()[i] != link.bed()[at])
                    continue stretch;
            double hx = link.x()[at + 3] - link.x()[at - 3], hz = link.z()[at + 3] - link.z()[at - 3], l = Math.hypot(hx, hz);
            if (l < 1)
                continue;
            double nx = (bite[1] == 0 ? -hz : hz) / l, nz = (bite[1] == 0 ? hx : -hx) / l;
            boolean other = link.twin() && link.twinX() * nx + link.twinZ() * nz > 0;
            double mx = link.x()[at] + (other ? link.twinX() : 0) + nx * 2.3, mz = link.z()[at] + (other ? link.twinZ() : 0) + nz * 2.3;
            for (int x = (int) Math.floor(mx) - 4; x <= mx + 4; x++)
                for (int z = (int) Math.floor(mz) - 4; z <= mz + 4; z++) {
                    double away = Math.hypot(x - mx, z - mz);
                    if (ruin.bitten(away, bite[2], x, z))
                        out.put(columnKey(x, z), new int[] { link.bed()[at], away > bite[2] - 0.8 ? 0 : 1 });
                }
            out.put(columnKey(Integer.MIN_VALUE, s), new int[] { (int) Math.round(mx), link.bed()[at], (int) Math.round(mz) }); // (its middle)
        }
        return out;
    }

    /** (8.2) A cell of a ruined line as the sweep lays it: its rail or the gap where one was, its bed or what that has turned to. */
    private static void worn(WorldGenLevel level, BlockPos.MutableBlockPos cursor, Railways.Link link, int i, int t, int bx, int y,
            int bz, RailRuin ruin, boolean hole) {
        boolean gone = hole || ruin.gap(columnKey(link.x()[0], link.z()[0]) * 2 + t, i);
        BlockPos at = new BlockPos(bx, y, bz);
        if (!hole && link.kind()[i] != Railways.Kind.LEVEL) {
            BlockState has = level.getBlockState(at), want = ruin.soil(level, at, gone);
            if (want == null)
                want = GRAVEL;
            if (has.getBlock() != want.getBlock())
                level.setBlock(at, want, 2);
        }
        if (!hole && link.kind()[i] == Railways.Kind.VIADUCT && level.getBlockState(cursor.set(bx, y - 1, bz)).isAir())
            level.setBlock(cursor, BRICKS, 2);
        BlockState there = level.getBlockState(cursor.set(bx, y + 1, bz));
        BlockState want = gone ? AIR : railState(link, i, false, ruin.lost(bx, y, bz, 0.6));
        if (there != want && !(gone && RailRuin.mayStand(there)))
            level.setBlock(cursor, want, 2);
    }

    /**
     * (8.2) What years with nobody to look after it have left of a line on wild land, as {@code CountryRailDrawing.wear}
     * for one on CityWorld's own: over the finished line, in the chunk being decorated ({@code ruins}, by chunk; null: not
     * a ruin), and in all nine the holes ({@link #holes}), because the sweep has just laid their decks again, and the gaps
     * in the parapets, so that what is left of one in this chunk is not joined to a piece that goes later.
     */
    private static void wear(WorldGenLevel level, ChunkAccess chunk, BlockPos.MutableBlockPos cursor, Railways.Link link,
            RailRuin[] ruins, java.util.Map<Long, int[]> holes, double[] dist, int[] cell, int[] railBed, int x0, int z0, boolean kit) {
        ChunkPos pos = chunk.getPos();
        RailRuin ruin = ruins[4];
        final int w = 48;
        for (var e : holes.entrySet()) {
            int bx = (int) (e.getKey() >> 32), bz = (int) (long) e.getKey();
            if (bx < x0 || bx > x0 + 47 || bz < z0 || bz > z0 + 47 || !level.hasChunk(bx >> 4, bz >> 4))
                continue;
            int y = e.getValue()[0];
            for (int yy = y + 1; yy >= y - e.getValue()[1]; yy--)
                if (!level.getBlockState(cursor.set(bx, yy, bz)).isAir())
                    level.setBlock(cursor, AIR, 2);
        }
        for (int x = 0; x < w; x++)
            for (int z = 0; z < w; z++) {
                int k = x * w + z, bx = x0 + x, bz = z0 + z;
                RailRuin here = ruins[(x >> 4) * 3 + (z >> 4)];
                if (here != null && dist[k] > 1.5 && dist[k] <= 2.5 && link.kind()[cell[k]] == Railways.Kind.VIADUCT
                        && !link.stationCell(cell[k]) && here.edgeGoneAt(bx, bz) && level.hasChunk(bx >> 4, bz >> 4)
                        && level.getBlockState(cursor.set(bx, link.bed()[cell[k]] + 1, bz)).getBlock() instanceof net.minecraft.world.level.block.WallBlock)
                    level.setBlock(cursor, AIR, 2);
            }
        if (ruin == null)
            return;
        for (var e : holes.entrySet())
            if (e.getValue().length == 3 && e.getValue()[0] >> 4 == pos.x && e.getValue()[2] >> 4 == pos.z)
                ruin.drop(level, e.getValue()[0], e.getValue()[1] - 3, e.getValue()[2], 3, 7, BRICKS,
                        p -> level.hasChunk(BlockPos.getX(p) >> 4, BlockPos.getZ(p) >> 4));
        java.util.List<BlockPos> trees = new java.util.ArrayList<>();
        for (int x = 16; x < 32; x++)
            for (int z = 16; z < 32; z++) {
                int k = x * w + z, bx = x0 + x, bz = z0 + z;
                if (dist[k] > 3.5 || link.stationCell(cell[k]) || holes.containsKey(columnKey(bx, bz)))
                    continue;
                int i = cell[k], y = link.bed()[i];
                Railways.Kind kind = link.kind()[i];
                BlockPos at = new BlockPos(bx, y, bz);
                boolean covered = kind == Railways.Kind.BORE && level.getBlockState(cursor.set(bx, y + 6, bz)).canOcclude();
                if (dist[k] <= 2.5 && !covered && kind != Railways.Kind.LEVEL) {
                    BlockState on = level.getBlockState(at);
                    boolean rail = kit || level.getBlockState(cursor.set(bx, y + 1, bz)).getBlock() instanceof BaseRailBlock;
                    BlockState soil = on.is(GRAVEL.getBlock()) && railBed[k] == Integer.MIN_VALUE ? ruin.soil(level, at, false) : null;
                    if (soil != null)
                        level.setBlock(at, soil, 2);
                    if (!rail && (on.is(GRAVEL.getBlock()) || on.is(BlockTags.DIRT)))
                        ruin.plant(level, at.above(), soil != null || on.is(BlockTags.DIRT));
                    if (!rail && kind == Railways.Kind.GROUND)
                        ruin.sprout(level, at.above(), RailRuin.TREES_ON_BED, trees);
                }
                BlockState post = level.getBlockState(cursor.set(bx, y + 1, bz));
                if (post == WALL) {
                    BlockState joined = me.daddychurchill.CityWorld.Support.SupportBlocks.shapedByNeighbours(post, level, cursor);
                    if (joined != post && !joined.isAir())
                        level.setBlock(cursor, joined, 2);
                }
                // its bricks and its lamps (not the top of a pier: the sweep of a road beside it knows it by its brick)
                for (int yy = y - (kind == Railways.Kind.VIADUCT ? 1 : 2); yy <= y + 7; yy++) {
                    BlockState s = level.getBlockState(cursor.set(bx, yy, bz));
                    if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity())
                        continue;
                    BlockState now = covered ? ruin.lamp(s, bx, yy, bz) : s;
                    if (now == s)
                        now = ruin.aged(s, bx, yy, bz);
                    if (now != s)
                        level.setBlock(cursor, now, 2);
                }
                if (covered) {
                    if (railBed[k] == Integer.MIN_VALUE && level.getBlockState(cursor.set(bx, y + 1, bz)).isAir() && ruin.lost(bx, y, bz, 0.07))
                        level.setBlock(cursor, ruin.rubble(null, bx, y + 1, bz), 2);
                    for (int yy = y + 3; yy <= y + 5; yy++)
                        if (level.getBlockState(cursor.set(bx, yy, bz)).isAir()
                                && level.getBlockState(cursor.set(bx, yy + 1, bz)).canOcclude() && ruin.lost(bx, yy, bz, 0.08))
                            level.setBlock(cursor.set(bx, yy, bz), Blocks.COBWEB.defaultBlockState(), 2);
                }
                // vines down the faces of a viaduct
                if (kind == Railways.Kind.VIADUCT && dist[k] > 2.5)
                    for (int side = 0; side < 4; side++)
                        if (dist[(x + Railways.DX[side]) * w + z + Railways.DZ[side]] <= 2.5) {
                            ruin.hang(level, at, StationDrawing.dir(side));
                            break;
                        }
            }
        ruin.grow(level, trees);
    }

    /**
     * Takes a block off the line. A tree's trunk goes all the way up (a spruce stands taller than the line's
     * headroom, and its top was left over the track), and what was cut is kept in {@code cut} (x, z and y, low and
     * high) for the leaves it held.
     */
    private static void cutOff(WorldGenLevel level, BlockPos.MutableBlockPos cursor, BlockState there, int[] cut) {
        boolean tree = CountryRailDrawing.grows(there);
        level.setBlock(cursor, AIR, 2);
        if (!tree)
            return;
        int x = cursor.getX(), y = cursor.getY(), z = cursor.getZ(), top = y;
        for (int yy = y + 1; yy <= y + 32 && yy < (level.getMaxBuildHeight() - 1); yy++) {
            BlockState up = level.getBlockState(cursor.set(x, yy, z));
            if (!up.is(BlockTags.LOGS) || !CountryRailDrawing.grows(up))
                break;
            level.setBlock(cursor, AIR, 2);
            top = yy;
        }
        cursor.set(x, y, z);
        cut[0] = Math.min(cut[0], x);
        cut[1] = Math.max(cut[1], x);
        cut[2] = Math.min(cut[2], z);
        cut[3] = Math.max(cut[3], z);
        cut[4] = Math.min(cut[4], y);
        cut[5] = Math.max(cut[5], top);
    }
}
