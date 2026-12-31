package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.IsolatedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * A car park, one chunk: asphalt at road level, two rows of bays with painted lines either side of
 * an aisle, lamp posts on the lines, a planted verge on any side that is not a road, the mall or more
 * car park — and cars in some of the bays, abandoned in a ruined world. Open to the road on every side
 * that fronts one, so the roads run straight in. A mall's ({@code mall} set) or a district's own (null:
 * {@code roads.carParks}, picked in place of a building and flood-filled like one).
 */
public class ParkingLot extends IsolatedLot {

    private final Mall mall;

    public ParkingLot(PlatMap platmap, int chunkX, int chunkZ, Mall mall) {
        super(platmap, chunkX, chunkZ);
        style = LotStyle.STRUCTURE;
        this.mall = mall;
    }

    @Override
    public boolean buildsBeyondCity() {
        return true;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new ParkingLot(platmap, chunkX, chunkZ, mall);
    }

    private static final boolean[] WHOLE_EDGE = new boolean[16];
    static {
        java.util.Arrays.fill(WHOLE_EDGE, true);
    }

    @Override
    public boolean[] roadOpening(CityWorldGenerator generator, BlockFace toward) {
        return WHOLE_EDGE; // open to the road on every side that fronts one
    }

    @Override
    public boolean makeConnected(PlatLot relative) {
        return relative instanceof ParkingLot; // a flood-filled copy joins by being the same kind (belongs)
    }

    @Override
    public String getInteriorDescription() {
        return mall == null ? "Car park" : mall.name + " car park";
    }

    @Override
    public boolean allowsWildDecoration() {
        return false;
    }

    @Override
    public int getBottomY(CityWorldGenerator generator) {
        return generator.streetLevel;
    }

    @Override
    public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
        return generator.streetLevel + 6;
    }

    @Override
    protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
            BiomeGrid biomes, DataContext context, int platX, int platZ) {
        chunk.airoutLayer(generator, generator.streetLevel + 1, 8, 0, true);
        // (8.0: of the road it opens onto, by its kind; the world's paving where that gives none, as it always was)
        var paving = me.daddychurchill.CityWorld.Plats.RoadLot.parkingFor(generator, platmap, platX, platZ);
        Material asphalt = me.daddychurchill.CityWorld.Plats.RoadLot.cityPavement(generator);
        if (paving == null)
            chunk.setLayer(generator.streetLevel, asphalt);
        else
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    chunk.setBlock(x, generator.streetLevel, z, me.daddychurchill.CityWorld.Plats.RoadLot.parkingAt(generator,
                            paving, asphalt, chunk.getBlockX(x), chunk.getBlockZ(z)));
        chunk.setLayer(generator.streetLevel - 3, 3, Material.DIRT);
    }

    private static boolean belongs(PlatMap platmap, int x, int z) {
        if (!platmap.inBounds(x, z))
            return false;
        PlatLot lot = platmap.getLot(x, z);
        return lot instanceof ParkingLot || lot instanceof MallLot || platmap.isExistingRoad(x, z);
    }

    /** Where the lamp posts stand: x, z in the chunk. On the bay lines (x a multiple of four), never in the aisle. */
    static final int[][] LAMP_POSTS = { { 4, 5 }, { 12, 10 } };

    static final Material[] CAR_PAINT = { Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.WHITE_CONCRETE,
            Material.BLACK_CONCRETE, Material.LIGHT_GRAY_CONCRETE, Material.GREEN_CONCRETE, Material.YELLOW_CONCRETE };

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        int y = generator.streetLevel, stand = y + 1;
        boolean ruined = generator.isApocalypseStyle();
        Odds odds = chunkOdds;
        Material asphalt = me.daddychurchill.CityWorld.Plats.RoadLot.cityPavement(generator);
        var paving = me.daddychurchill.CityWorld.Plats.RoadLot.parkingFor(generator, platmap, platX, platZ);
        // bays run north-south in two rows (z 1..5 and 10..14) either side of an aisle (z 6..9)
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                boolean bayRow = z >= 1 && z <= 5 || z >= 10 && z <= 14;
                boolean line = bayRow && x % 4 == 0;
                Material m = line ? Material.WHITE_CONCRETE : (z == 7 || z == 8) && x % 3 == 0 ? Material.YELLOW_CONCRETE
                        : paving == null ? asphalt
                        : me.daddychurchill.CityWorld.Plats.RoadLot.parkingAt(generator, paving, asphalt, chunk.getBlockX(x), chunk.getBlockZ(z));
                if (ruined && odds.playOdds(0.06))
                    m = odds.flipCoin() ? Material.GRAVEL : Material.MOSS_BLOCK;
                chunk.setBlock(x, y, z, m);
            }
        // verges on the sides with nothing to join to
        boolean[] open = { belongs(platmap, platX, platZ - 1), belongs(platmap, platX, platZ + 1),
                belongs(platmap, platX + 1, platZ), belongs(platmap, platX - 1, platZ) };
        for (int i = 0; i < 16; i++) {
            if (!open[0])
                verge(chunk, odds, i, stand, 0);
            if (!open[1])
                verge(chunk, odds, i, stand, 15);
        }
        for (int i = 0; i < 16; i++) {
            if (!open[2])
                vergeX(chunk, odds, 15, stand, i);
            if (!open[3])
                vergeX(chunk, odds, 0, stand, i);
        }
        // Lamp posts on the painted lines between bays, one by each row. They stood in the aisle (x 3 and 11, z 7),
        // which a two-wide block car passes; a real vehicle is wider, and one parked in the bay beside a post could
        // not back out past it, nor drive the aisle (the cyberpunk mod's hover cars, driven by villagers, 2026-12-02).
        // On a line a post is clear of both bays beside it and of the whole aisle.
        for (int[] post : LAMP_POSTS) {
            chunk.setBlocks(post[0], stand, stand + 4, post[1], Material.COBBLESTONE_WALL);
            chunk.setBlock(post[0], stand + 4, post[1], Material.SEA_LANTERN);
        }
        // cars in some bays, nose to the kerb: Immersive Vehicles' when a vehicle pack is installed (a ruin keeps its
        // wrecks), each centred in its bay (three cells between the lines, five long) with the brake on. Real
        // vehicles are few — up to vehicles.carParkVehicles a chunk, each in oddsOfParkedVehicle, the other bays
        // empty: every one costs the client frames (the owner's first mall, a bay in two filled: four a chunk, 1 fps)
        var settings = generator.getSettings();
        boolean real = !ruined && settings.includeVehicles && me.daddychurchill.CityWorld.worldgen.Vehicles.any("car");
        if (real) {
            boolean[] taken = new boolean[8];
            for (int slot = 0; slot < Math.min(settings.carParkVehicles, 8); slot++) {
                int at = odds.getRandomInt(8);
                while (taken[at])
                    at = (at + 1) % 8;
                taken[at] = true;
                if (!odds.playOdds(settings.oddsOfParkedVehicle))
                    continue;
                int bay = at % 4, row = at / 4, x0 = bay * 4 + 1;
                Odds car = odds.fork(); // its own stream: a vehicle's picks never shift the bays after it
                double cx = chunk.getBlockX(x0) + 1.5, cz = chunk.getBlockZ(row == 0 ? 1 : 10) + 2.5;
                if (!me.daddychurchill.CityWorld.worldgen.Vehicles.park(chunk.getWorld(), "car", cx, stand, cz,
                        row == 0 ? 180 : 0, settings.vehicleFuelFor(car), car))
                    car(chunk, odds, x0, stand, row == 0 ? 1 : 11, CAR_PAINT[odds.getRandomInt(CAR_PAINT.length)], false);
            }
            // the bays real vehicles leave empty take cars of blocks where a mod has some (7.4: they cost no frames);
            // their own dice, and none at all while the pool is empty, so a world without one draws as before
            if (!MaterialTags.resolve(MaterialTags.FITTINGS_BLOCK_CAR).isEmpty()) {
                Odds blocks = odds.fork();
                for (int at = 0; at < 8; at++)
                    if (!taken[at] && blocks.playOdds(0.5))
                        blockCar(chunk, blocks, (at % 4) * 4 + 1, stand, at / 4 == 0 ? 1 : 11);
            }
        } else
            for (int bay = 0; bay < 4; bay++)
                for (int row = 0; row < 2; row++) {
                    if (!odds.playOdds(ruined ? 0.35 : 0.5))
                        continue;
                    car(chunk, odds, bay * 4 + 1, stand, row == 0 ? 1 : 11, CAR_PAINT[odds.getRandomInt(CAR_PAINT.length)], ruined);
                }
        // a sign for the mall at one corner, on the verge (at 1,1 it stood in the first bay, inside a parked car)
        if (!open[3] && !open[0])
            chunk.setSignPost(0, stand, 1, Material.OAK_SIGN, BlockFace.SOUTH, mall == null
                    ? new String[] { "Public", "Car Park", "Pay & Display" } : new String[] { mall.name, "Customer", "Parking" });
        chunk.reconnect(0, 16, stand, stand + 4, 0, 16);
    }

    /** One cell of a verge along a north or south edge: grass, an azalea every five, tufts between. */
    private static void verge(RealBlocks chunk, Odds odds, int x, int stand, int z) {
        vergeCell(chunk, odds, x, stand, z, x);
    }

    /** The same along an east or west edge, spaced down z. */
    private static void vergeX(RealBlocks chunk, Odds odds, int x, int stand, int z) {
        vergeCell(chunk, odds, x, stand, z, z);
    }

    private static void vergeCell(RealBlocks chunk, Odds odds, int x, int stand, int z, int along) {
        chunk.setBlock(x, stand - 1, z, Material.GRASS_BLOCK);
        if (along % 5 == 2)
            chunk.setBlock(x, stand, z, Material.AZALEA);
        else if (odds.playOdds(0.4))
            chunk.setBlock(x, stand, z, Material.GRASS);
    }

    /** A mod's car of blocks from {@code fittings/block_car} in the bay whose corner is (x0, z0), nose to the
     *  kerb, laid out by the furniture map; false (nothing drawn) while the pool is empty or it does not fit.
     *  Yuushya's car is three wide and six long (each half a model three cells round its own block): its front
     *  block stands on the bay's first row, so its back ends at the aisle and its nose reaches over the edge cell. */
    static boolean blockCar(RealBlocks chunk, Odds odds, int x0, int stand, int z0) {
        return blockCar(chunk, odds, x0, stand, z0, false);
    }

    /** The same, from {@code fittings/block_car_wreck} when the car park is a ruin (7.6). */
    static boolean blockCar(RealBlocks chunk, Odds odds, int x0, int stand, int z0, boolean ruined) {
        Material model = MaterialTags.pick(ruined ? MaterialTags.FITTINGS_BLOCK_CAR_WRECK : MaterialTags.FITTINGS_BLOCK_CAR,
                odds, null);
        if (model == null)
            return false;
        boolean north = z0 < 8;
        int front = north ? z0 : z0 + 3, edge = north ? 0 : 15;
        // 8.2: a pack's car that keeps a cell clear on each side of it did not fit the bay beside a verge, for the
        // plants there: they are cut under it, as they are under its nose below
        if (chunk.madeFlatWalls() && x0 + 3 == 16)
            for (int[] c : chunk.furnitureCells(x0 + 1, stand, front, model, north ? BlockFace.NORTH : BlockFace.SOUTH))
                if (c[0] == 15 && c[2] >= 0 && c[2] < 16)
                    chunk.clearBlocks(15, 16, stand, stand + 2, c[2], c[2] + 1);
        if (!chunk.setFurniture(x0 + 1, stand, front, model, north ? BlockFace.NORTH : BlockFace.SOUTH))
            return false;
        // the nose over the edge cell, up to its roof: no verge plant (an azalea, a tree's leaves) through the bumper
        chunk.clearBlocks(x0, x0 + 3, stand, stand + 3, edge, edge + 1);
        return true;
    }

    /**
     * The same on a deck of a multi-storey car park (8.2), whose rows end at a parapet, or at the lane of a ramp: the
     * car's front block one cell in from the row's head ({@code head}, the row its nose is to stay in), nothing cleared
     * before it.
     */
    static boolean deckCar(RealBlocks chunk, Odds odds, int x0, int stand, int head, boolean north, boolean ruined) {
        Material model = MaterialTags.pick(ruined ? MaterialTags.FITTINGS_BLOCK_CAR_WRECK : MaterialTags.FITTINGS_BLOCK_CAR,
                odds, null);
        if (model == null)
            return false;
        BlockFace way = north ? BlockFace.NORTH : BlockFace.SOUTH;
        int front = north ? head + 1 : head - 1;
        // the bay at the deck's open side: its rail stands on the very edge of the cell the car keeps clear beside it,
        // and the car does not reach it. The rail is taken away while the car is stood, and put back
        java.util.Map<int[], net.minecraft.world.level.block.state.BlockState> rails = new java.util.LinkedHashMap<>();
        if (x0 + 3 == 16)
            for (int[] c : chunk.furnitureCells(x0 + 1, stand, front, model, way)) {
                if (c[0] != 15 || !chunk.insideXYZ(c[0], c[1], c[2]))
                    continue;
                var there = chunk.getActualBlock(c[0], c[1], c[2]);
                if (there.getBlockData().getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock) {
                    rails.put(c, there.getBlockData());
                    there.setBlockData(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
                }
            }
        boolean stood = chunk.setFurniture(x0 + 1, stand, front, model, way);
        for (var rail : rails.entrySet())
            chunk.getActualBlock(rail.getKey()[0], rail.getKey()[1], rail.getKey()[2]).setBlockData(rail.getValue(), false);
        return stood;
    }

    /** A little car, two wide and four long: body, glass cabin, dark wheels. Rusted and doorless in a ruin. */
    static void car(RealBlocks chunk, Odds odds, int x0, int stand, int z0, Material paint, boolean ruined) {
        // a mod's car of blocks, laid out by the furniture map, nose toward the bay's end (7.4); a ruin takes a
        // mod's wreck (7.6) or keeps the one below, and an empty pool draws nothing (MaterialTags.pick rolls only
        // for a pool with something in it)
        if (blockCar(chunk, odds, x0, stand, z0, ruined))
            return;
        for (int x = x0; x <= x0 + 1; x++)
            for (int z = z0; z <= z0 + 3; z++) {
                boolean wheel = z == z0 || z == z0 + 3;
                chunk.setBlock(x, stand, z, wheel ? Material.BLACK_CONCRETE : paint);
                if (z == z0 + 1 || z == z0 + 2)
                    chunk.setBlock(x, stand + 1, z, ruined && odds.flipCoin() ? Material.AIR : Material.GLASS);
                else
                    chunk.setBlock(x, stand + 1, z, ruined ? Material.of(net.minecraft.world.level.block.Blocks.GRANITE) : paint);
            }
    }
}
