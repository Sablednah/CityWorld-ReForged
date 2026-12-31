package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConnectedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SurroundingLots;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A multi-storey car park. Two layouts, by the world's age.
 *
 * <p><b>A world made with 7.4 or later</b> ({@code generator.buildingKinds}): decks {@link #RISE} blocks apart, laid
 * out for a real vehicle (a car some two and a quarter blocks wide and four and a quarter long), which the first
 * layout was not. North to south each deck is two ramp lanes three cells wide, an aisle five wide and one row of
 * four bays five deep, nose to the south edge. The way up from an even deck is the outer lane, rising east; from an
 * odd deck the inner lane, rising west: so a car climbing goes up one lane, moves across at the end and comes back up
 * the other, and never crosses the aisle. A ramp is half a block a cell for seven cells and level with the deck
 * above at the eighth, which leaves four or five flat cells at each end to turn in. Every edge a car could go over
 * has a rail on the very edge of its cell (an iron trapdoor stood open), because there is no cell to spare for a
 * parapet: the ramps' sides, the wells the ramps come up through, the open sides of each deck. Pillars stand on
 * the bay lines. The ways in at street level: the aisle's end on an east or west road, the foot of the outer lane
 * on a north one, the first bay (kept empty) on a south one. A ladder by the third bay line runs from street to roof.</p>
 *
 * <p><b>An older world</b> keeps the layout it was begun with, so a car park half built is finished the same:
 * {@code levels} decks {@link #PITCH} blocks apart, each two rows of bays with painted
 * lines either side of an aisle, joined by slab ramps a vehicle can drive (half a block a cell, ten cells a deck,
 * up the north strip from an even deck and the south strip from an odd one, so a ramp never arrives under the
 * next one). Pillars on the bay lines carry each deck; the open sides stand behind a one-block parapet with the
 * entrances cut through it at street level on the sides that front a road; a ladder up the east wall is the
 * stairwell. Its bays are four cells deep and its aisle two wide, sized for the block-built car: a real vehicle
 * overhangs its bay and cannot pass along the aisle beside another (the cyberpunk mod's hover cars, 2026-12-02).</p>
 *
 * <p>Either way it flood-fills into its neighbours like any building ({@link ConnectedLot}), and vehicles stand in
 * some bays by the {@code vehicles} rules, a chunk's worth spread over its decks; a ruin keeps block wrecks and
 * decays like a building.</p>
 */
public class MultiStoreyCarParkLot extends ConnectedLot {

    /** Deck to deck in an older world: four blocks of headroom under each deck. */
    public static final int PITCH = 5;
    /** Deck to deck in a world made with 7.4: three blocks of headroom, and a ramp eight cells long. */
    public static final int RISE = 4;
    /** The bands of a deck made with 7.4, north to south: the last row of each ramp lane, of the aisle; the bays' first. */
    static final int LANE1_END = 2, LANE2_END = 5, AISLE_END = 10, BAYS = 11;
    /** A ramp's cells: its foot's x in the outer lane (it rises east) and in the inner (it rises west). */
    static final int RAMP_CELLS = RISE * 2, FOOT1 = 4, FOOT2 = 11;

    /** Deck to deck in this world. */
    static int pitch(CityWorldGenerator generator) {
        return generator.buildingKinds ? RISE : PITCH;
    }
    /** Ramp cells a deck apart, half a block of rise each. */
    static final int RAMP = PITCH * 2;

    private final int levels;

    public MultiStoreyCarParkLot(PlatMap platmap, int chunkX, int chunkZ, int levels) {
        super(platmap, chunkX, chunkZ);
        style = LotStyle.STRUCTURE;
        this.levels = Math.max(2, levels);
    }

    public int getLevels() {
        return levels;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new MultiStoreyCarParkLot(platmap, chunkX, chunkZ, levels);
    }

    private static final boolean[] WHOLE_EDGE = new boolean[16];
    static {
        java.util.Arrays.fill(WHOLE_EDGE, true);
    }

    @Override
    public boolean[] roadOpening(CityWorldGenerator generator, BlockFace toward) {
        // the entrance cut through the parapet on that side (generateActualBlocks), and nothing else: an inner chunk of
        // a big one keeps its parapet-less sides but has no road there, so the mask is the same either way
        boolean[] mask = new boolean[16];
        boolean wide = generator.buildingKinds;
        int from = switch (toward) {
            case NORTH -> wide ? 0 : 1; // before the outer ramp's foot
            case SOUTH -> wide ? 1 : 6; // the first bay, kept empty
            default -> wide ? LANE2_END + 1 : 7; // the aisle
        };
        int to = switch (toward) {
            case NORTH -> 3;
            case SOUTH -> wide ? 3 : 9;
            default -> wide ? AISLE_END : 8;
        };
        for (int i = from; i <= to; i++)
            mask[i] = true;
        return mask;
    }

    @Override
    public String getInteriorDescription() {
        return "Multi-storey car park";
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
        return generator.streetLevel + 2 + (levels - 1) * pitch(generator);
    }

    @Override
    protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
            BiomeGrid biomes, DataContext context, int platX, int platZ) {
        chunk.airoutLayer(generator, generator.streetLevel + 1, (levels - 1) * pitch(generator) + 3, 0, true);
        // (8.0: of the road it opens onto, by its kind; the world's paving where that gives none, as it always was)
        var paving = RoadLot.parkingFor(generator, platmap, platX, platZ);
        if (paving == null)
            chunk.setLayer(generator.streetLevel, RoadLot.cityPavement(generator));
        else
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    chunk.setBlock(x, generator.streetLevel, z, RoadLot.parkingAt(generator, paving,
                            RoadLot.cityPavement(generator), chunk.getBlockX(x), chunk.getBlockZ(z)));
        chunk.setLayer(generator.streetLevel - 3, 3, Material.DIRT);
    }

    /** The strip (rows 0..2 north, 13..15 south) that deck {@code k}'s up-ramp climbs. */
    private static boolean rampNorth(int k) {
        return k % 2 == 0;
    }

    /**
     * The x of ramp cell {@code i} (0 = foot) on the north strip (eastward) or the south (westward). The foot
     * stands three cells off its wall (1..3 free on the north strip, 12..14 on the south), room for a car to turn
     * onto it; it was one cell off (the owner's 1.20.1 look: no space to turn).
     */
    private static int rampX(boolean north, int i) {
        return north ? 4 + i : 11 - i;
    }

    private static boolean inStrip(boolean north, int z) {
        return north ? z <= 2 : z >= 13;
    }

    // ---- the decks of a world made with 7.4 -------------------------------------------------------------------

    /** The lane a deck's way up is in: 1, the outer (rows 0 to 2), from an even deck; 2, the inner, from an odd one. */
    private static int laneUp(int k) {
        return k % 2 == 0 ? 1 : 2;
    }

    /** The x of cell {@code i} of a lane's ramp, its foot first. */
    private static int laneX(int lane, int i) {
        return lane == 1 ? FOOT1 + i : FOOT2 - i;
    }

    private static int laneFirstRow(int lane) {
        return lane == 1 ? 0 : LANE1_END + 1;
    }

    /** A rail on one side of a cell: an iron trapdoor stood open against that side, where the cell is empty. */
    private static void rail(RealBlocks chunk, int x, int y, int z, BlockFace side) {
        if (!chunk.isEmpty(x, y, z))
            return;
        // an open trapdoor stands on the side away from the way it faces
        BlockFace facing = side == BlockFace.NORTH ? BlockFace.SOUTH : side == BlockFace.SOUTH ? BlockFace.NORTH
                : side == BlockFace.WEST ? BlockFace.EAST : BlockFace.WEST;
        chunk.setOpenTrapdoor(x, y, z, Material.IRON_TRAPDOOR, facing);
    }

    /** A rail on a side of a cell, or ({@code outside}) on the facing side of the cell beyond it: the same line. */
    private static void railBeside(RealBlocks chunk, int x, int y, int z, BlockFace side, boolean outside) {
        if (!outside)
            rail(chunk, x, y, z, side);
        else if (side == BlockFace.NORTH)
            rail(chunk, x, y, z - 1, BlockFace.SOUTH);
        else
            rail(chunk, x, y, z + 1, BlockFace.NORTH);
    }

    private void generateWideDecks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
        int street = generator.streetLevel;
        boolean ruined = generator.isApocalypseStyle();
        Odds odds = chunkOdds;
        Material deckMat = RoadLot.cityPavement(generator), line = Material.WHITE_CONCRETE,
                frame = Material.LIGHT_GRAY_CONCRETE, ramp = Material.SMOOTH_STONE, rampSlab = Material.SMOOTH_STONE_SLAB;
        var paving = RoadLot.parkingFor(generator, platmap, platX, platZ); // (8.0: the decks as the ground, by the road's kind)
        SurroundingLots joined = new SurroundingLots(platmap, platX, platZ);
        boolean openN = !joined.toNorth(), openS = !joined.toSouth(), openE = !joined.toEast(), openW = !joined.toWest();
        boolean roadN = platmap.isExistingRoad(platX, platZ - 1), roadS = platmap.isExistingRoad(platX, platZ + 1),
                roadE = platmap.isExistingRoad(platX + 1, platZ), roadW = platmap.isExistingRoad(platX - 1, platZ);
        if (!(roadN || roadS || roadE || roadW) && openN && openS && openE && openW)
            roadS = true; // nothing joined and no road (never, since the pick wants a road): a way in anyway
        int roof = street + (levels - 1) * RISE + 1;

        for (int k = 0; k < levels; k++) {
            int deck = street + k * RISE, stand = deck + 1;
            boolean top = k == levels - 1, ground = k == 0;
            int up = top ? 0 : laneUp(k), well = ground ? 0 : laneUp(k - 1); // the lane its ramp is in; the lane a ramp comes up through
            // the floor: laid here above the ground, with the well the ramp from below comes up through and a hole
            // for the ladder. The well is over the ramp's first seven cells (the eighth is level with this deck) and
            // over the two cells before its foot: a vehicle is longer than a cell, and stands as high as the step
            // under its tail while its nose is still under this floor (the mod's car, its box 2.2 long, stuck at
            // the foot going up and at the foot coming down until the well was made that much longer)
            if (!ground)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        if (x == 12 && z == 14)
                            continue;
                        if (inLane(well, z) && inWell(well, x))
                            continue;
                        Material m = RoadLot.parkingAt(generator, paving, deckMat, chunk.getBlockX(x), chunk.getBlockZ(z));
                        if (ruined && odds.playOdds(0.06))
                            m = odds.flipCoin() ? Material.GRAVEL : Material.MOSS_BLOCK;
                        chunk.setBlock(x, deck, z, m);
                    }
            else if (ruined)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        if (odds.playOdds(0.06))
                            chunk.setBlock(x, deck, z, odds.flipCoin() ? Material.GRAVEL : Material.MOSS_BLOCK);
            // the bays' lines, and marks down the middle of the aisle. On the ground with a road to the south the
            // first bay is the way in: it has no line on its street side
            for (int z = BAYS; z < 16; z++)
                for (int x = 0; x < 16; x += 4)
                    if (!(x == 12 && z == 14) && !(ground && roadS && x == 0))
                        chunk.setBlock(x, deck, z, line);
            for (int x = 1; x < 16; x += 3)
                chunk.setBlock(x, deck, 8, Material.YELLOW_CONCRETE);
            // the way up: cell i stands (i + 1) / 2 blocks over this deck, full blocks and then a slab; a rail
            // down each side of it, a step at a time
            if (!top)
                for (int i = 0; i < RAMP_CELLS; i++) {
                    int x = laneX(up, i), rise = (i + 1) / 2, z0 = laneFirstRow(up);
                    boolean half = (i + 1) % 2 == 1;
                    for (int z = z0; z <= z0 + 2; z++) {
                        if (rise > 0)
                            chunk.setBlocks(x, stand, stand + rise, z, ramp);
                        if (half)
                            chunk.setBlock(x, stand + rise, z, rampSlab, SlabType.BOTTOM);
                    }
                    if (i < RAMP_CELLS - 1) {
                        int y = stand + rise + (half ? 1 : 0);
                        rail(chunk, x, y, z0, BlockFace.NORTH);
                        rail(chunk, x, y, z0 + 2, BlockFace.SOUTH);
                    }
                }
            // the well: a rail along the sides of it that have a deck beside them, and across its low end. A cell
            // holds one rail, so at the low end's corner the side rail stands in the cell beside the well instead
            if (well != 0) {
                int z0 = laneFirstRow(well);
                for (int i = -WELL_BEFORE; i < RAMP_CELLS - 1; i++) {
                    int x = laneX(well, i);
                    // the inner lane's south side is the aisle; its north side, and the outer lane's south, is the
                    // other lane: flat on the top deck, and flat beside the cells before the ramp's foot on any
                    // deck (further along it is this deck's own way up, which has its rail)
                    if (well == 2)
                        railBeside(chunk, x, stand, z0 + 2, BlockFace.SOUTH, i == -WELL_BEFORE);
                    if (top || i < 0)
                        railBeside(chunk, x, stand, well == 2 ? z0 : z0 + 2, well == 2 ? BlockFace.NORTH : BlockFace.SOUTH, i == -WELL_BEFORE);
                }
                for (int z = z0; z <= z0 + 2; z++)
                    rail(chunk, laneX(well, -WELL_BEFORE), stand, z, well == 1 ? BlockFace.WEST : BlockFace.EAST);
            }
            // the open sides: a rail round the deck, but for the ways in at street level, the ramp (which has its
            // own) and the well (which has no floor). A joined side has none, but for the middle of a joined south
            // side, where the next chunk's ramp lanes begin
            for (int i = 0; i < 16; i++) {
                boolean rampCells = i >= FOOT1 && i <= FOOT2;
                if (openN && !(ground && roadN && i <= 3) && !(rampCells && up == 1) && !(well == 1 && inWell(1, i)))
                    rail(chunk, i, stand, 0, BlockFace.NORTH);
                if ((openS || rampCells) && !(ground && roadS && i >= 1 && i <= 3))
                    rail(chunk, i, stand, 15, BlockFace.SOUTH);
                if (openE && !(ground && roadE && i > LANE2_END && i <= AISLE_END))
                    rail(chunk, 15, stand, i, BlockFace.EAST);
                if (openW && !(ground && roadW && i > LANE2_END && i <= AISLE_END))
                    rail(chunk, 0, stand, i, BlockFace.WEST);
            }
            if (!top) {
                // pillars on the bay lines, at the bays' mouths and heads, up to the deck above
                int to = deck + RISE;
                for (int x = 0; x < 16; x += 4) {
                    chunk.setBlocks(x, stand, to, BAYS, frame);
                    chunk.setBlocks(x, stand, to, 15, frame);
                }
            } else
                for (int x : new int[] { 4, 8 }) { // the roof deck: lamp posts on the lines
                    chunk.setBlocks(x, stand, stand + 4, 15, Material.COBBLESTONE_WALL);
                    chunk.setBlock(x, stand + 4, 15, Material.SEA_LANTERN);
                }
        }
        // lights over the aisle, set into each deck from below (once every floor is laid: a floor laid after would
        // cover them, as it did in the first layout)
        for (int k = 1; k < levels; k++)
            for (int x : new int[] { 5, 10 })
                chunk.setBlock(x, street + k * RISE, 8, Material.SEA_LANTERN);
        // the stairwell: a ladder on the third bay line's pillar, street to roof, through a hole in every deck
        chunk.setBlocks(12, street + 1, roof + 2, 15, frame);
        chunk.setLadder(12, street + 1, roof + 1, 14, BlockFace.NORTH);
        // vehicles in some bays, a chunk's worth spread over the decks, nose to the south edge; a ruin keeps block
        // wrecks instead. Never in the bay that is the way in
        var settings = generator.getSettings();
        boolean real = !ruined && settings.includeVehicles && me.daddychurchill.CityWorld.worldgen.Vehicles.any("car");
        java.util.Set<Integer> taken = new java.util.HashSet<>();
        if (real) {
            for (int slot = 0; slot < settings.carParkVehicles; slot++) {
                if (!odds.playOdds(settings.oddsOfParkedVehicle))
                    continue;
                int k = odds.getRandomInt(levels), bay = odds.getRandomInt(4);
                Odds car = odds.fork();
                if (k == 0 && roadS && bay == 0 || !taken.add(k * 4 + bay))
                    continue;
                double cx = chunk.getBlockX(bay * 4 + 1) + 1.5, cz = chunk.getBlockZ(BAYS) + 2.5;
                me.daddychurchill.CityWorld.worldgen.Vehicles.park(chunk.getWorld(), "car", cx, street + 1 + k * RISE, cz,
                        0, settings.vehicleFuelFor(car), car);
            }
        } else if (ruined)
            for (int k = 0; k < levels; k++)
                for (int bay = 0; bay < 4; bay++)
                    if (!(k == 0 && roadS && bay == 0) && odds.playOdds(0.3)
                            && !(generator.flatWalls && ParkingLot.deckCar(chunk, odds, bay * 4 + 1, street + 1 + k * RISE, 14, false, true)))
                        ParkingLot.car(chunk, odds, bay * 4 + 1, street + 1 + k * RISE, BAYS + 1,
                                ParkingLot.CAR_PAINT[odds.getRandomInt(ParkingLot.CAR_PAINT.length)], true);
        // (the bays left take cars of blocks where a pack has some, as a car park on the ground does: their own dice)
        if (!ruined && generator.flatWalls && !MaterialTags.resolve(MaterialTags.FITTINGS_BLOCK_CAR).isEmpty()) {
            Odds blocks = odds.fork();
            for (int k = 0; k < levels; k++)
                for (int bay = 0; bay < 4; bay++)
                    if (!(k == 0 && roadS && bay == 0) && blocks.playOdds(0.5) && !taken.contains(k * 4 + bay))
                        ParkingLot.deckCar(chunk, blocks, bay * 4 + 1, street + 1 + k * RISE, 14, false, false);
        }
        // a sign by the way in on a south road, on the line beside it
        if (openS && roadS)
            chunk.setSignPost(4, street + 1, 13, Material.OAK_SIGN, BlockFace.SOUTH, new String[] { "Car Park", "", "Pay & Display" });
        chunk.reconnect(0, 16, street + 1, roof + 2, 0, 16);
        if (ruined)
            destroyLot(generator, street + 1, roof + 2);
    }

    /** How many cells before a ramp's foot the well over it begins. */
    static final int WELL_BEFORE = 2;

    /** Is {@code x} under the well over a lane's ramp: the cells before its foot and all of it but its last. */
    private static boolean inWell(int lane, int x) {
        if (lane == 0)
            return false;
        int i = lane == 1 ? x - FOOT1 : FOOT2 - x;
        return i >= -WELL_BEFORE && i < RAMP_CELLS - 1;
    }

    private static boolean inLane(int lane, int z) {
        return lane == 1 ? z <= LANE1_END : lane == 2 && z > LANE1_END && z <= LANE2_END;
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        if (generator.buildingKinds) {
            generateWideDecks(generator, platmap, chunk, platX, platZ);
            return;
        }
        int street = generator.streetLevel;
        boolean ruined = generator.isApocalypseStyle();
        Odds odds = chunkOdds;
        Material deckMat = RoadLot.cityPavement(generator), line = Material.WHITE_CONCRETE,
                frame = Material.LIGHT_GRAY_CONCRETE, ramp = Material.SMOOTH_STONE, rampSlab = Material.SMOOTH_STONE_SLAB;
        SurroundingLots joined = new SurroundingLots(platmap, platX, platZ);
        boolean openN = !joined.toNorth(), openS = !joined.toSouth(), openE = !joined.toEast(), openW = !joined.toWest();
        boolean roadN = platmap.isExistingRoad(platX, platZ - 1), roadS = platmap.isExistingRoad(platX, platZ + 1),
                roadE = platmap.isExistingRoad(platX + 1, platZ), roadW = platmap.isExistingRoad(platX - 1, platZ);
        if (!(roadN || roadS || roadE || roadW) && openN && openS && openE && openW)
            roadS = true; // nothing joined and no road (never, since the pick wants a road): a way in anyway

        for (int k = 0; k < levels; k++) {
            int deck = street + k * PITCH, stand = deck + 1;
            boolean top = k == levels - 1;
            boolean upNorth = rampNorth(k), holeNorth = rampNorth(k - 1); // the hole is over the ramp below, on ITS strip
            // the deck: bays in rows 3..6 and 9..12 with a line every four cells, the aisle between, the strips
            // plain; above the ground the layer is laid here, with the hole the ramp from below comes up through
            if (k > 0)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        boolean bayRow = z >= 3 && z <= 6 || z >= 9 && z <= 12;
                        Material m = bayRow && x % 4 == 0 ? line : deckMat;
                        if (inStrip(holeNorth, z) && isRampCell(holeNorth, x, RAMP - 1))
                            continue; // the hole: cells 0..8 of the ramp below end under this deck
                        if (ruined && odds.playOdds(0.06))
                            m = odds.flipCoin() ? Material.GRAVEL : Material.MOSS_BLOCK;
                        chunk.setBlock(x, deck, z, m);
                    }
            else if (ruined)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        if (odds.playOdds(0.06))
                            chunk.setBlock(x, deck, z, odds.flipCoin() ? Material.GRAVEL : Material.MOSS_BLOCK);
            // bay lines on the ground deck (the pavement layer is the chunk's)
            if (k == 0)
                for (int x = 0; x < 16; x += 4)
                    for (int z = 0; z < 16; z++)
                        if (z >= 3 && z <= 6 || z >= 9 && z <= 12)
                            chunk.setBlock(x, deck, z, line);
            // the up-ramp: cell i rises (i + 1) / 2 blocks above this deck's surface, full blocks then a slab
            if (!top)
                for (int i = 0; i < RAMP; i++) {
                    int x = rampX(upNorth, i), rise = (i + 1) / 2;
                    boolean half = (i + 1) % 2 == 1;
                    for (int z = upNorth ? 0 : 13; z <= (upNorth ? 2 : 15); z++) {
                        if (rise > 0)
                            chunk.setBlocks(x, deck + 1, deck + 1 + rise, z, ramp);
                        if (half)
                            chunk.setBlock(x, deck + 1 + rise, z, rampSlab, SlabType.BOTTOM);
                    }
                }
            // the parapet round the open sides, one block, with the entrances cut through at street level: the
            // aisle on an east or west road, before the ramp's foot on a north one, mid-side on a south one
            for (int i = 0; i < 16; i++) {
                if (openN && !(k == 0 && roadN && i >= 1 && i <= 3))
                    chunk.setBlock(i, stand, 0, frame);
                if (openS && !(k == 0 && roadS && i >= 6 && i <= 9))
                    chunk.setBlock(i, stand, 15, frame);
                if (openE && !(k == 0 && roadE && i >= 7 && i <= 8))
                    chunk.setBlock(15, stand, i, frame);
                if (openW && !(k == 0 && roadW && i >= 7 && i <= 8))
                    chunk.setBlock(0, stand, i, frame);
            }
            // pillars: on the bay lines at the strips' inner rows, and the open corners; up to the deck above
            if (!top) {
                int to = deck + PITCH;
                for (int x = 4; x <= 12; x += 4) {
                    chunk.setBlocks(x, stand, to, 3, frame);
                    chunk.setBlocks(x, stand, to, 12, frame);
                }
                if (openN || openW)
                    chunk.setBlocks(0, stand, to, 0, frame);
                if (openN || openE)
                    chunk.setBlocks(15, stand, to, 0, frame);
                if (openS || openW)
                    chunk.setBlocks(0, stand, to, 15, frame);
                if (openS || openE)
                    chunk.setBlocks(15, stand, to, 15, frame);
                // light under the deck above, set into it
                chunk.setBlock(7, to, 7, Material.SEA_LANTERN);
                chunk.setBlock(8, to, 8, Material.SEA_LANTERN);
            } else
                for (int x : new int[] { 4, 12 }) { // the roof deck: lamp posts
                    chunk.setBlocks(x, stand, stand + 4, x == 4 ? 3 : 12, Material.COBBLESTONE_WALL);
                    chunk.setBlock(x, stand + 4, x == 4 ? 3 : 12, Material.SEA_LANTERN);
                }
        }
        // the stairwell: a wall column on the east edge with a ladder up it, from the street to the roof deck —
        // at the south strip's end (z 14), clear of the ramp (x 2..11 there), the east entrance (z 7..8, where it
        // stood in the owner's way, 2026-11-11) and the corner pillar
        int roof = street + (levels - 1) * PITCH + 1;
        if (openE) {
            chunk.setBlocks(15, street + 1, roof + 2, 14, frame);
            chunk.setLadder(14, street + 1, roof + 1, 14, BlockFace.WEST);
        }
        // vehicles in some bays, a chunk's worth spread over the decks; a ruin keeps block wrecks instead
        var settings = generator.getSettings();
        boolean real = !ruined && settings.includeVehicles && me.daddychurchill.CityWorld.worldgen.Vehicles.any("car");
        if (real) {
            for (int slot = 0; slot < settings.carParkVehicles; slot++) {
                if (!odds.playOdds(settings.oddsOfParkedVehicle))
                    continue;
                int k = odds.getRandomInt(levels), bay = odds.getRandomInt(4), row = odds.getRandomInt(2);
                Odds car = odds.fork();
                double cx = chunk.getBlockX(bay * 4 + 1) + 1.5, cz = chunk.getBlockZ(row == 0 ? 3 : 9) + 2.0;
                me.daddychurchill.CityWorld.worldgen.Vehicles.park(chunk.getWorld(), "car", cx, street + 1 + k * PITCH, cz,
                        row == 0 ? 180 : 0, settings.vehicleFuelFor(car), car);
            }
        } else if (ruined)
            for (int k = 0; k < levels; k++)
                for (int bay = 0; bay < 4; bay++)
                    for (int row = 0; row < 2; row++)
                        if (odds.playOdds(0.2))
                            ParkingLot.car(chunk, odds, bay * 4 + 1, street + 1 + k * PITCH, row == 0 ? 3 : 9,
                                    ParkingLot.CAR_PAINT[odds.getRandomInt(ParkingLot.CAR_PAINT.length)], true);
        // a sign by the entrance on the ground floor
        if (openS && roadS)
            chunk.setSignPost(5, street + 1, 14, Material.OAK_SIGN, BlockFace.SOUTH, new String[] { "Car Park", "", "Pay & Display" });
        chunk.reconnect(0, 16, street + 1, roof + 2, 0, 16);
        if (ruined)
            destroyLot(generator, street + 1, roof + 2);
    }

    /** Is {@code x} one of ramp cells 0..{@code last} of the strip. */
    private static boolean isRampCell(boolean north, int x, int last) {
        for (int i = 0; i < last; i++)
            if (rampX(north, i) == x)
                return true;
        return false;
    }
}
