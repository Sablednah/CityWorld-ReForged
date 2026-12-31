package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.BuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.Subway;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * The subway station: a one-storey ticket hall at street level (white tile, a band in the line's colour,
 * glass, a doorway onto every road it touches) with two switchback stairs down to the platforms of the
 * east-west hall twenty-four blocks below, and — where a north-south line also calls here — two more
 * from those platforms down to the lower hall, the interchange. The halls and tunnels themselves are
 * {@link Subway}'s; this lot draws them first, because the stairs cut through them.
 *
 * <p>One per urban platmap, claimed by {@link Subway#placeStation} beside a road before anything else
 * is placed. Never connects to a neighbour (a station is its own building) and never has a basement.
 */
public class SubwayStationLot extends BuildingLot {

    private final int lineColour;

    public SubwayStationLot(PlatMap platmap, int chunkX, int chunkZ, int lineColour) {
        super(platmap, chunkX, chunkZ);
        this.lineColour = lineColour;
        height = 1;
        depth = 0; // the platforms are the basement
    }

    /** The colour of the line this station is on: its wall stripe, above and below ground. */
    public Material lineColour() {
        return Subway.LINE_COLOURS[Math.floorMod(lineColour, Subway.LINE_COLOURS.length)];
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new SubwayStationLot(platmap, chunkX, chunkZ, lineColour);
    }

    @Override
    public boolean isConnectable(PlatLot relative) {
        return false;
    }

    @Override
    public boolean makeConnected(PlatLot relative) {
        return false;
    }

    @Override
    public boolean isConnected(PlatLot relative) {
        return false;
    }

    @Override
    protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
        return blockY < Subway.nsFloor(generator) - 20 && super.isShaftableLevel(generator, blockY);
    }

    @Override
    public int getBottomY(CityWorldGenerator generator) {
        return generator.streetLevel;
    }

    @Override
    public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
        return generator.streetLevel + 9;
    }

    @Override
    protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
            BiomeGrid biomes, DataContext context, int platX, int platZ) {
        chunk.setLayer(generator.streetLevel, 2, Material.SMOOTH_STONE);
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        int floor = generator.streetLevel + 1, stand = floor + 1;
        int ewY = Subway.ewFloor(generator), nsY = Subway.nsFloor(generator);
        boolean underground = Subway.drawsIn(generator, this);
        Subway.Piece piece = underground ? Subway.at(generator, chunkX, chunkZ) : Subway.Piece.NONE;
        if (underground)
            Subway.generate(generator, this, chunk, chunkOdds);

        String name = stationName(generator, platmap, platX, platZ);
        ticketHall(generator, chunk, platmap, platX, platZ, floor, stand, name);

        if (underground) {
            // down from the ticket hall to the east-west platforms: one stair per platform, at opposite ends of the hall,
            // four steps a flight (six long, three pairs for the 24 of rise), in the hall's two free corners
            int ewCeiling = ewY + Subway.HEIGHT + 1, nsCeiling = nsY + Subway.HEIGHT + 1;
            if (Subway.kitWorld(generator)) {
                kitStairs(generator, chunk, piece, stand, ewY, nsY, ewCeiling);
                Subway.layTrack(generator, chunk);
            } else {
                Subway.zigzag(chunk, 2, 2, true, true, ewY + 2, stand, ewCeiling, Subway.Door.ALONG, Subway.Door.ALONG, 4);
                Subway.zigzag(chunk, 8, 10, true, false, ewY + 2, stand, ewCeiling, Subway.Door.ALONG, Subway.Door.ALONG, 4);
                stairHeadRails(chunk, stand, 2, 2, 6, true, 4); // as the owner railed them by hand, 2026-09-26
                stairHeadRails(chunk, stand, 8, 10, 6, false, -1);
                if (piece.nsMask() != 0) { // the interchange: on down to the north-south hall
                    Subway.zigzag(chunk, 11, 1, false, true, nsY + 2, ewY + 2, nsCeiling, Subway.Door.ALONG, Subway.Door.ACROSS_LOW);
                    Subway.zigzag(chunk, 1, 11, false, false, nsY + 2, ewY + 2, nsCeiling, Subway.Door.ALONG, Subway.Door.ACROSS_HIGH);
                    interchangeRails(chunk, ewY + 1, 11, 1, true, 0);
                    interchangeRails(chunk, ewY + 1, 1, 11, false, 2);
                    signs(chunk, ewY + 3, "INTERCHANGE", "north - south", "line below");
                }
                Subway.layTrack(generator, chunk); // (a train mod's track, where the subway is laid in one: after the stairs)
            }
            Subway.nameHalls(generator, chunk); // (after the stairs: they stand before part of the walls)
        }
        // panes and bars only join up when told to
        chunk.reconnect(0, 16, stand, stand + 6, 0, 16);
        if (underground)
            chunk.reconnect(0, 16, ewY + 1, ewY + 4, 0, 16);
        generator.reportLocation("subway", name + " Station", chunk);
        if (buildingsDecay(generator))
            destroyLot(generator, stand, stand + 5);
        generator.spawnProvider.spawnBeing(generator, chunk, chunkOdds, 7, stand, 7);
    }

    /**
     * The stairs where the subway is in a train mod's track: its platforms are three wide (Subway.KIT_TRACKS), so the
     * surface stairs take flights of six, whose first turn is at the hall's ceiling: below it only the first flight, on
     * the platform's two cells beside its edge; and the interchange is a spiral stair round a pillar in the three by
     * three corner where the two halls' platforms lie over each other, a step a cell, eight of rise in one turn, from
     * the north-south platform up through the upper floor onto the east-west platform.
     */
    private static void kitStairs(CityWorldGenerator generator, RealBlocks chunk, Subway.Piece piece, int stand, int ewY,
            int nsY, int ewCeiling) {
        Subway.zigzag(chunk, 1, 2, true, true, ewY + 2, stand, ewCeiling, Subway.Door.ALONG, Subway.Door.ALONG, 6, 0);
        Subway.zigzag(chunk, 7, 10, true, false, ewY + 2, stand, ewCeiling, Subway.Door.ALONG, Subway.Door.ALONG, 6, 2);
        stairHeadRails(chunk, stand, 1, 2, 8, true, 4, 0);
        stairHeadRails(chunk, stand, 7, 10, 8, false, -1, 2);
        if (piece.nsMask() != 0) {
            spiral(chunk, nsY, ewY, false);
            spiral(chunk, nsY, ewY, true);
            signs(chunk, ewY + 3, "INTERCHANGE", "north - south", "line below");
        }
    }

    /** One spiral stair between the halls: in the corner x 12..14, z 1..3 (or turned half round: x 1..3, z 12..14). */
    private static void spiral(RealBlocks chunk, int nsY, int ewY, boolean turned) {
        // from the north-south platform (in from z 4) round to the east-west one (out to x 11), clockwise
        int[][] ring = { { 12, 3 }, { 13, 3 }, { 14, 3 }, { 14, 2 }, { 14, 1 }, { 13, 1 }, { 12, 1 }, { 12, 2 } };
        BlockFace[] up = { BlockFace.EAST, BlockFace.EAST, BlockFace.NORTH, BlockFace.NORTH, BlockFace.WEST, BlockFace.WEST,
                BlockFace.SOUTH, BlockFace.SOUTH };
        for (int k = 1; k <= ring.length; k++) {
            int x = turned ? 15 - ring[k - 1][0] : ring[k - 1][0], z = turned ? 15 - ring[k - 1][1] : ring[k - 1][1];
            int y = nsY + 1 + k;
            // three of headroom over each step, through the lower hall's ceiling and the upper floor
            for (int h = y + 1; h <= Math.min(y + 3, ewY + 1); h++)
                chunk.setBlock(x, h, z, Material.AIR);
            chunk.setStair(x, y, z, Material.POLISHED_ANDESITE_STAIRS, turned ? up[k - 1].getOppositeFace() : up[k - 1]);
        }
        int cx = turned ? 2 : 13, cz = turned ? 13 : 2;
        chunk.setBlocks(cx, nsY + 2, ewY + Subway.HEIGHT + 1, cz, Subway.RING);
        // the stair's well open at the upper floor beside the platform cell past its fifth step
        bar(chunk, turned ? 1 : 14, ewY + 2, turned ? 13 : 2);
    }

    /** The station's name (the road it stands beside), for the platforms' signs. */
    public String stationName(CityWorldGenerator generator) {
        PlatMap platmap = generator.getPlatMap(chunkX, chunkZ);
        return stationName(generator, platmap, chunkX - platmap.originX, chunkZ - platmap.originZ);
    }

    /** The name of the road this station stands beside, or "Subway" in a world without street names. */
    private String stationName(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
        String own = ownName(generator, platmap, platX, platZ);
        return own == null ? "Subway" : own;
    }

    /** The name of the road this station stands beside; null where it has none. */
    public String ownName(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
        if (generator.getSettings().includeNamedRoads)
            for (int[] d : new int[][] { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } }) {
                int rx = platX + d[0], rz = platZ + d[1];
                if (platmap.inBounds(rx, rz) && platmap.getLot(rx, rz) instanceof RoadLot road) {
                    boolean[] runs = road.getStreetDirections(platmap, rx, rz);
                    return road.getStreetName(generator, runs[0]);
                }
            }
        return null;
    }

    /** A road, or the ground of a railway station this station was planned beside (its square, the foot of its stairs). */
    private static boolean opensOnto(PlatMap platmap, int x, int z) {
        return platmap.isExistingRoad(x, z)
                || platmap.inBounds(x, z) && platmap.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.RailLot;
    }

    /** Which sides of this chunk face a road: {N, S, E, W}. */
    private static boolean[] roadSides(PlatMap platmap, int platX, int platZ) {
        return new boolean[] { opensOnto(platmap, platX, platZ - 1), opensOnto(platmap, platX, platZ + 1),
                opensOnto(platmap, platX + 1, platZ), opensOnto(platmap, platX - 1, platZ) };
    }

    /**
     * The hall at street level: a box inset one from the chunk edge (a pavement ring round it, and room
     * for the name on the outside), five high, white tile with a glass band and the line's stripe, brick
     * corners and pillars, a flat roof, a doorway in every road-facing wall (the south one if none), the
     * name over each door inside and out, lit, with a ticket booth in the middle. From 8.2 the name outside is in
     * big letters ({@link me.daddychurchill.CityWorld.Support.BuildingSigns}) wherever that side is to have them, and
     * the small signs are left off there.
     * <p>One building with a railway station ({@code CountryRailDrawing.wingOf}; the railway of CityWorld's own land,
     * where the two were planned together and the seed deals them so): the hall is built of the station kind's
     * walls, trim, windows and roof, the line's colour over its doors alone, and the railway station's name beside the
     * subway's outside. Where the station's own building stands against the hall's west side the hall has no
     * pavement and no wall of its own there: the building's end wall, with its doorway, is the wall between them.
     */
    private void ticketHall(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX, int platZ,
            int floor, int stand, String name) {
        Material stripe = lineColour();
        me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.Wing wing = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing
                .wingOf(generator, platmap, platX, platZ);
        me.daddychurchill.CityWorld.worldgen.StationKinds.Station kind = wing == null ? null : wing.kind();
        // against the station's building: the hall runs to the chunk's west edge, and from the building's front wall
        // south that edge is open to the building's end wall
        int west = wing != null && wing.depth() > 0 ? 0 : 1, shared = wing != null && wing.depth() > 0 ? 18 - wing.depth() : 99;
        Material trim = kind == null ? Subway.RING : Material.of(kind.trim().getBlock());
        Material glazing = kind == null ? Material.GLASS_PANE : Material.of(kind.windows().getBlock());
        chunk.setLayer(floor, Subway.PLATFORM);
        chunk.setBlocks(0, 16, stand, stand + 7, 0, 16, Material.AIR);
        for (int x = west; x <= 14; x++)
            for (int z = 1; z <= 14; z++) {
                boolean sideWall = x == west || x == 14;
                if (!sideWall && z != 1 && z != 14 || x == 0 && z >= shared && z < 14)
                    continue;
                int i = sideWall ? z : x;
                boolean pillar = sideWall && (z == 1 || z == 14) || i % 4 == 2;
                for (int y = stand; y <= stand + 4; y++) {
                    Material here;
                    if (pillar)
                        here = trim;
                    else if (y == stand + 1 || y == stand + 2)
                        here = glazing;
                    else if (kind == null)
                        here = y == stand + 3 ? stripe : Subway.HALL_WALL;
                    else
                        here = Material.of(kind.walls().at(generator.getWorldSeed(), chunk.getBlockX(x), y, chunk.getBlockZ(z)).getBlock());
                    chunk.setBlock(x, y, z, here);
                }
                // a low parapet
                Material parapet = kind == null ? Subway.RING : pillar ? trim
                        : kind.roofSlab() != null ? Material.of(kind.roofSlab().getBlock()) : null;
                if (parapet != null)
                    chunk.setBlock(x, stand + 6, z, parapet);
            }
        chunk.setBlocks(west, 15, stand + 5, stand + 6, 1, 15, kind == null ? Subway.SHELL : Material.of(kind.roofBlock().getBlock())); // the roof

        boolean[] roads = roadSides(platmap, platX, platZ);
        if (!roads[0] && !roads[1] && !roads[2] && !roads[3])
            roads[1] = true;
        for (int side = 0; side < 4; side++) {
            if (!roads[side])
                continue;
            BlockFace into = switch (side) { // the way in through that wall
            case 0 -> BlockFace.SOUTH;
            case 1 -> BlockFace.NORTH;
            case 2 -> BlockFace.WEST;
            default -> BlockFace.EAST;
            };
            int wall = side == 3 ? west : side == 0 ? 1 : 14; // where that wall stands
            for (int along = 7; along <= 9; along++) { // three wide, between the pillars at 6 and 10
                int x = side < 2 ? along : wall, z = side < 2 ? wall : along;
                chunk.setBlocks(x, stand, stand + 3, z, Material.AIR);
                if (kind != null) // one building with the railway's: the subway line's colour is over its doors
                    chunk.setBlock(x, stand + 3, z, stripe);
            }
            // the name over the door: inside, facing into the hall, and outside, facing the street
            for (int face = 0; face < 2; face++) {
                int d = face == 0 ? 1 : -1; // one cell in, or one cell out
                int sx = side < 2 ? 7 : wall + (side == 2 ? -d : d), sz = side < 2 ? wall + (side == 0 ? d : -d) : 7;
                int dx = side < 2 ? 1 : 0, dz = side < 2 ? 0 : 1;
                BlockFace facing = face == 0 ? into : into.getOppositeFace();
                if (sx < 0 || sx > 15 || sz < 0 || sz > 15)
                    continue; // (a wall on the chunk's edge: its outside is another chunk's)
                if (face == 1 && me.daddychurchill.CityWorld.Support.BuildingSigns.lettered(generator, platmap, platX, platZ,
                        into.getOppositeFace().getModX(), into.getOppositeFace().getModZ())) {
                    if (wing != null) // the railway station's name on the pillar beside the door, at eye height
                        chunk.setWallSign(sx + 3 * dx, stand + 1, sz + 3 * dz, facing,
                                me.daddychurchill.CityWorld.Support.PlaceNames.fit(wing.name() == null ? "" : wing.name(), 15), "Station");
                    continue;
                }
                chunk.setWallSign(sx, stand + 3, sz, facing, "SUBWAY", name, "Station");
                if (face == 1 && wing != null)
                    chunk.setWallSign(sx + dx, stand + 3, sz + dz, facing,
                            me.daddychurchill.CityWorld.Support.PlaceNames.fit(wing.name() == null ? "" : wing.name(), 15), "Station", "");
                else
                    chunk.setWallSign(sx + dx, stand + 3, sz + dz, facing, face == 0 ? "\u2193 platforms" : "SUBWAY", "", "");
            }
        }

        for (int[] p : new int[][] { { 4, 4 }, { 11, 4 }, { 4, 11 }, { 11, 11 }, { 7, 7 }, { 8, 8 } })
            chunk.setBlock(p[0], stand + 5, p[1], Subway.LIGHT);

        // the ticket booth, in the north-east corner (the stairs take the other two): a quartz counter
        // round a clerk's square, glass on top, the clerk's way in on the west side
        for (int x = 10; x <= 13; x++)
            for (int z = 2; z <= 5; z++)
                if (x == 10 || x == 13 || z == 2 || z == 5) {
                    chunk.setBlock(x, stand, z, Material.QUARTZ_BLOCK);
                    chunk.setBlock(x, stand + 1, z, Material.GLASS_PANE);
                }
        chunk.setBlocks(10, stand, stand + 2, 4, Material.AIR);
        chunk.setBlock(11, stand, 3, Material.LECTERN);
        chunk.setBlock(12, stand + 2, 4, Material.LANTERN);
    }

    /**
     * The top of an interchange stair on the upper platform, as the owner fixed one by hand in his 1.20.1
     * save (2026-09-28). The shaft fills the platform's whole width, so its end wall on the track side is
     * the platform edge again (yellow, no railing), the one way past it; you leave the stair straight
     * onto that edge from the last flight's lane. Bars stand along the landing lane's side, along the
     * other side except beside the exit, and on the landing lane's cell at the exit end (the hole behind
     * it). {@code x0, z0, entryPositive, laneA} are the shaft's, as passed to {@link Subway#zigzag}
     * (flights along z, four long); {@code floorY} is the platform's floor block.
     */
    private static void interchangeRails(RealBlocks chunk, int floorY, int x0, int z0, boolean entryPositive, int laneA) {
        int y = floorY + 1, aIn = entryPositive ? 3 : 0, edge = z0 + (entryPositive ? 4 : -1);
        for (int c = -1; c <= 4; c++) {
            int x = x0 + c;
            if (x >= 0 && x <= 15 && edge >= 0 && edge <= 15 && chunk.isEmpty(x, y, edge))
                chunk.setBlock(x, floorY, edge, Subway.EDGE);
        }
        int sideA = laneA == 0 ? -1 : 4, sideB = laneA == 0 ? 4 : -1;
        for (int a = 0; a < 4; a++) {
            bar(chunk, x0 + sideA, y, z0 + a);
            if (a != aIn)
                bar(chunk, x0 + sideB, y, z0 + a);
        }
        for (int c = laneA; c <= laneA + 1; c++)
            bar(chunk, x0 + c, y, z0 + aIn);
    }

    /**
     * The railing round a surface stair's opening, copied from the owner's hand fix in his 1.20.1 save
     * (2026-09-26): bars only where there is a drop — along the shaft's hall-side rim ({@code rimC}, -1 or
     * 4 across the lanes) for every cell but the stair head, and a two-cell bar across the landing lane's
     * ledge beside the exit. Nothing round the entry end (you walk in there) or over the hall walls.
     */
    private static void stairHeadRails(RealBlocks chunk, int y, int x0, int z0, int len, boolean entryPositive, int rimC) {
        stairHeadRails(chunk, y, x0, z0, len, entryPositive, rimC, 0);
    }

    /** As above, with the landing lane ({@code laneA}: 0 the low, 2 the high; Subway.zigzag's). */
    private static void stairHeadRails(RealBlocks chunk, int y, int x0, int z0, int len, boolean entryPositive, int rimC,
            int laneA) {
        int aIn = entryPositive ? len - 1 : 0, step = entryPositive ? -1 : 1;
        for (int a = 0; a < len; a++)
            if (a != aIn)
                bar(chunk, x0 + a, y, z0 + rimC);
        for (int c = laneA; c <= laneA + 1; c++)
            bar(chunk, x0 + aIn + step, y, z0 + c);
    }

    private static void bar(RealBlocks chunk, int x, int y, int z) {
        if (x >= 0 && x <= 15 && z >= 0 && z <= 15 && chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y - 1, z))
            chunk.setBlock(x, y, z, Material.IRON_BARS);
    }

    private static void signs(RealBlocks chunk, int y, String... lines) {
        chunk.setWallSign(7, y, 1, BlockFace.SOUTH, lines);
        chunk.setWallSign(8, y, 14, BlockFace.NORTH, lines);
    }
}
