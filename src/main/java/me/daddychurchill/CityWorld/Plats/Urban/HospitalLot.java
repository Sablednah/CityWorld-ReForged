package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Loot;
import me.daddychurchill.CityWorld.compat.Material;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.IsolatedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.LootProvider;
import me.daddychurchill.CityWorld.Plugins.LootProvider_LootTable;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * One chunk-slice of a HOSPITAL building — the big multi-chunk sprawling general hospital (wings around
 * courtyards) or a small single-chunk ancillary department. Multi-chunk like {@link BigBiodomeLot}: the
 * placer picks size/floors/kind once and hands each chunk its offset; each chunk draws only the part of the
 * building in its own 0..15 columns from a shared, deterministic footprint mask (world-coord based, so the
 * slices join seamlessly). White NHS-ish palette, green medical crosses (the red cross is a protected
 * emblem), partitioned wards + labs, a stair core, recessed lighting, "Dr." clerics and a medicine chest.
 */
public class HospitalLot extends IsolatedLot {

	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.HOSPITAL;
	}

    private static final Material WALL = Material.WHITE_CONCRETE;
    private static final Material TRIM = Material.LIGHT_GRAY_CONCRETE;
    private static final Material WINDOW = Material.LIGHT_BLUE_STAINED_GLASS;
    private static final Material ROOF = Material.LIGHT_GRAY_CONCRETE;
    private static final Material CROSS = Material.GREEN_CONCRETE;
    private static final Material LIGHT = Material.SEA_LANTERN;

    private static final String[] PREFIX = { "St. Mary's", "St. Thomas'", "Royal", "King's", "Queen's",
            "Prince Edward", "St. James's", "Victoria", "General", "Trinity" };
    private static final String[] SUFFIX = { "General Hospital", "Royal Infirmary", "Memorial Hospital",
            "University Hospital", "Medical Centre", "Trust Hospital" };
    private static final String[] DEPT = { "A & E", "Radiology", "Maternity", "Outpatients", "Pharmacy",
            "Cardiology", "Pathology", "Physiotherapy", "Oncology", "Paediatrics" };
    private static final Material[] BEDS = { Material.WHITE_BED, Material.LIGHT_GRAY_BED, Material.LIGHT_BLUE_BED };

    private final int sizeX, sizeZ, offX, offZ, floors;
    private final boolean main;

    public HospitalLot(PlatMap platmap, int chunkX, int chunkZ, int sizeX, int sizeZ, int offX, int offZ,
            int floors, boolean main) {
        super(platmap, chunkX, chunkZ);
        style = LotStyle.STRUCTURE;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.offX = offX;
        this.offZ = offZ;
        this.floors = floors;
        this.main = main;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new HospitalLot(platmap, chunkX, chunkZ, sizeX, sizeZ, offX, offZ, floors, main);
    }

    public boolean isMainBuilding() {
        return main;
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
        return generator.streetLevel;
    }

    private int nwX() {
        return (getChunkX() - offX) * 16;
    }

    private int nwZ() {
        return (getChunkZ() - offZ) * 16;
    }

    /** Is this world column part of the building mass? Big hospitals are a perimeter ring of wings plus a
     *  central cross-corridor around courtyards; small ancillaries are a solid box. Inset 1 from the edge. */
    private boolean isSolid(int wx, int wz) {
        int rx = wx - nwX(), rz = wz - nwZ();
        int w = sizeX * 16, h = sizeZ * 16;
        if (rx < 1 || rx >= w - 1 || rz < 1 || rz >= h - 1)
            return false;
        if (!main)
            return true;
        int band = 6;
        boolean wing = rx < band || rx >= w - band || rz < band || rz >= h - band;
        boolean spine = Math.abs(rx - w / 2) < 3 || Math.abs(rz - h / 2) < 3;
        return wing || spine;
    }

    private boolean isWall(int wx, int wz) {
        return isSolid(wx, wz) && (!isSolid(wx - 1, wz) || !isSolid(wx + 1, wz) || !isSolid(wx, wz - 1)
                || !isSolid(wx, wz + 1));
    }

    @Override
    protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
            BiomeGrid biomes, DataContext context, int platX, int platZ) {
        chunk.airoutLayer(generator, generator.streetLevel + 1, floors * DataContext.FloorHeight + 4, 0, true);
        chunk.setLayer(generator.streetLevel, generator.oreProvider.surfaceMaterial);
        chunk.setLayer(generator.streetLevel - 3, 3, Material.DIRT);
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        int street = generator.streetLevel;
        int floorH = DataContext.FloorHeight;
        int roofY = street + floors * floorH;
        int oX = chunk.getOriginX(), oZ = chunk.getOriginZ();
        if (offX == 0 && offZ == 0)
            // only the main department is a chat-worthy landmark; the ancillary departments would turn one
            // campus into 4-7 chat lines, so they keep the debug-only "hospitaldept" key
            // sizeX/sizeZ is the department's footprint in chunks, so this lands in the middle of the
            // building rather than on its north-west corner
            generator.reportLocation(main ? "hospital" : "hospitaldept",
                    main ? "Hospital: " + name() : "Hospital dept: " + name(), chunk, sizeX, sizeZ);

        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                int wx = oX + lx, wz = oZ + lz;
                if (!isSolid(wx, wz))
                    continue;
                int rx = wx - nwX(), rz = wz - nwZ();
                boolean wall = isWall(wx, wz);
                chunk.setBlock(lx, street, lz, TRIM); // ground slab
                for (int k = 0; k < floors; k++) {
                    int fy = street + k * floorH;
                    // storey floor (= ceiling below); some become recessed glowing panels for lighting
                    boolean light = k >= 1 && rx % 5 == 2 && rz % 5 == 2;
                    chunk.setBlock(lx, fy, lz, k == 0 ? TRIM : (light ? LIGHT : WALL));
                    if (wall) {
                        for (int yy = fy + 1; yy < fy + floorH; yy++) {
                            boolean win = yy == fy + 2 && ((wx + wz) & 1) == 0;
                            chunk.setBlock(lx, yy, lz, win ? WINDOW : WALL);
                        }
                    } else if (main && corridor(rx, rz) && !overStairs(rx, rz)) {
                        chunk.setBlock(lx, fy + 1, lz, Material.LIGHT_GRAY_CARPET); // carpet runner
                    }
                }
                boolean skylight = !wall && rx % 6 == 3 && rz % 6 == 3;
                chunk.setBlock(lx, roofY, lz, skylight ? LIGHT : ROOF);
                if (wall)
                    chunk.setBlock(lx, roofY + 1, lz, TRIM); // parapet
            }

        stairCore(chunk, street, floorH, oX, oZ);
        if (main) {
            decorateWings(generator, chunk, street, floorH, oX, oZ); // wall-hugging beds/offices in the wings
            courtyardDoors(chunk, street, oX, oZ); // ground-floor ways out into the courtyards
        } else {
            interiorFeatures(generator, chunk, street, floorH, oX, oZ); // grid wards in the solid ancillary box
        }
        entrance(generator, chunk, street, oX, oZ);
        roofCross(chunk, roofY, oX, oZ);
        wallCrosses(chunk, street, oX, oZ);
    }

    /** A straight-run stair core near the front centre, climbing every storey (with the ceiling opened
     *  above each flight so you can reach the next floor). */
    private void stairCore(RealBlocks chunk, int street, int floorH, int oX, int oZ) {
        int cx = nwX() + sizeX * 8, cz = nwZ() + 3;
        if (!isSolid(cx, cz) || isWall(cx, cz))
            return;
        for (int k = 0; k < floors - 1; k++) { // between-floor flights only — don't climb into the roof
            int fy = street + k * floorH;
            for (int i = 0; i <= floorH; i++) {
                if (i < floorH)
                    air(chunk, cx, fy + floorH, cz + i, oX, oZ); // open the ceiling OVER the flight, but leave
                                                                 // the landing block (cz+floorH) solid to step onto
                air(chunk, cx, fy + 2 + i, cz + i, oX, oZ); // headroom
                air(chunk, cx, fy + 3 + i, cz + i, oX, oZ);
            }
            for (int i = 0; i < floorH; i++)
                stair(chunk, cx, fy + 1 + i, cz + i, oX, oZ);
        }
    }

    /** Decoration tuned to the courtyard hospital's narrow ring-wings: furniture hugs the walls (beds run
     *  parallel to the wall, little desk-and-chair nooks tuck along it) so the corridor down the middle of
     *  each wing stays clear. A mix of wards, offices, medics, medicine chests and lab stations, spaced out
     *  along the wings and deterministic by world position so multi-chunk slices agree. */
    private void decorateWings(CityWorldGenerator generator, RealBlocks chunk, int street, int floorH, int oX,
            int oZ) {
        int entX = sizeX * 8 - 1, entZ = sizeZ * 16 - 2; // keep the main doorway a clear reception space
        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                int wx = oX + lx, wz = oZ + lz;
                if (!isSolid(wx, wz) || isWall(wx, wz))
                    continue;
                BlockFace wall = wallSide(wx, wz);
                if (wall == null)
                    continue; // middle-of-corridor lane — leave it open to walk down
                int rx = wx - nwX(), rz = wz - nwZ();
                if (Math.abs(rx - entX) <= 1 && rz >= entZ - 3)
                    continue;
                boolean runZ = wall == BlockFace.EAST || wall == BlockFace.WEST; // wing runs N-S along this wall
                if (Math.floorMod(runZ ? wz : wx, 3) != 0)
                    continue; // one piece every three cells so nothing runs together
                for (int k = 0; k < floors; k++) {
                    int y = street + k * floorH + 1;
                    if (!chunk.isEmpty(lx, y, lz) || chunk.isEmpty(lx, y - 1, lz))
                        continue;
                    switch (Math.floorMod(wx * 13 + wz * 7 + k * 101, 10)) {
                    case 0, 1, 2, 3 -> wingBed(chunk, lx, y, lz, runZ);
                    case 4, 5 -> officeNook(chunk, lx, y, lz, runZ);
                    case 6 -> {
                        // (7.6) a drip stand, a wheelchair, a cabinet of samples against the wall, where a mod
                        // has them (`decor/ward`); the desk as before where none does
                        if (!wardPiece(chunk, lx, y, lz, wall))
                            officeNook(chunk, lx, y, lz, runZ);
                    }
                    case 7 -> generator.spawnProvider.spawnMedic(generator, chunk, chunkOdds, lx, y, lz);
                    case 8 -> medicineChest(generator, chunk, lx, y, lz);
                    default -> labStation(chunk, lx, y, lz, wall); // a little lab station
                    }
                }
            }
    }

    /** Direction to an adjacent wall/void, or null if this cell has open floor on all four sides (a corridor
     *  lane). Used so wing furniture only goes against a wall. */
    private BlockFace wallSide(int wx, int wz) {
        if (blocked(wx, wz - 1))
            return BlockFace.NORTH;
        if (blocked(wx, wz + 1))
            return BlockFace.SOUTH;
        if (blocked(wx - 1, wz))
            return BlockFace.WEST;
        if (blocked(wx + 1, wz))
            return BlockFace.EAST;
        return null;
    }

    private boolean blocked(int wx, int wz) {
        return !isSolid(wx, wz) || isWall(wx, wz);
    }

    /** A bed running parallel to the wall so it hugs it instead of poking across the corridor. */
    private void wingBed(RealBlocks chunk, int x, int y, int z, boolean runZ) {
        Material bed = BEDS[Math.floorMod(x + z, BEDS.length)];
        if (runZ) {
            if (z + 1 < 16 && chunk.isEmpty(x, y, z + 1) && !chunk.isEmpty(x, y - 1, z)
                    && !hospitalBed(chunk, x, y, z, x, z + 1))
                chunk.setBed(x, y, z, bed, BlockFace.SOUTH);
        } else if (x + 1 < 16 && chunk.isEmpty(x + 1, y, z) && !chunk.isEmpty(x, y - 1, z)
                && !hospitalBed(chunk, x, y, z, x + 1, z)) {
            chunk.setBed(x, y, z, bed, BlockFace.EAST);
        }
    }

    /** A mod's hospital beds (7.6): two cells long, the second behind the first, and the pillow in the second. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> HOSPITAL_BED =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:furniture/hospital_bed");
    /** What stands along a ward's wall beside the beds (7.6): a drip stand, a wheelchair, a cabinet. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> WARD =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:decor/ward");
    /** A laboratory's bench, and the machines and the glass that stand on one (7.6: as a room file's laboratory). */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LAB_BENCH =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:decor/lab_bench");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LAB_MACHINE =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:decor/lab_machine");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LAB_GLASS =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:decor/lab_glass");
    /** What a ward keeps on its desks (7.6): a first-aid kit, a box of medicine. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> SICK_BAY =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:decor/sick_bay");

    /**
     * 7.6: a hospital bed of a mod's ({@code #cityworld:furniture/hospital_bed}) with its head at
     * ({@code headX}, {@code headZ}) and its foot in the cell beside that; false where no mod has one (the caller
     * lays a plain bed), or it does not fit. Such a bed is one block in two cells, the second behind the first
     * and the pillow in the second: so the block is the foot's, and it looks away from the head. (Doomsday's lay
     * feet to the wall in a vault's sick bay: "hospital beds are wrong way round - can they and the other medical
     * lab stuff also go into hospitals", owner, 2026-12-11.) Which bed is by the place, not the dice: a world with
     * no such mod draws what it drew.
     */
    private boolean hospitalBed(RealBlocks chunk, int headX, int y, int headZ, int footX, int footZ) {
        var beds = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(HOSPITAL_BED);
        if (beds.isEmpty())
            return false;
        Material bed = beds.get(Math.floorMod(chunk.getBlockX(headX) * 31 + chunk.getBlockZ(headZ) * 17 + y, beds.size()));
        var cells = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(bed).cells();
        if (cells.size() != 2 || cells.get(1).right() != 0 || cells.get(1).up() != 0 || cells.get(1).back() != 1)
            return false;
        BlockFace look = footX > headX ? BlockFace.EAST : footX < headX ? BlockFace.WEST
                : footZ > headZ ? BlockFace.SOUTH : BlockFace.NORTH;
        // (the piece is turned by the way its front goes, as every pool piece is: its cells follow from that)
        return chunk.setFurniture(footX, y, footZ, bed, me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(bed, look));
    }

    /** 7.6: a ward's equipment against the wall on {@code wall}'s side, its front to the corridor. */
    private boolean wardPiece(RealBlocks chunk, int x, int y, int z, BlockFace wall) {
        if (!me.daddychurchill.CityWorld.Support.FurnitureTags.has(WARD))
            return false;
        Material piece = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(WARD, chunkOdds, 2, 1, 2);
        return piece != null && chunk.setFurniture(x, y, z, piece, me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(piece, wall.getOppositeFace()));
    }

    /**
     * A little lab station: a mod's laboratory bench with a machine or glassware on it (7.6), or the brewing stand
     * it always was where no mod has a bench.
     */
    private void labStation(RealBlocks chunk, int x, int y, int z, BlockFace wall) {
        if (!me.daddychurchill.CityWorld.Support.FurnitureTags.has(LAB_BENCH)) {
            chunk.setBlock(x, y, z, Material.BREWING_STAND);
            return;
        }
        Material bench = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(LAB_BENCH, chunkOdds, 1, 1, 1);
        if (bench == null || !chunk.setFurniture(x, y, z, bench, me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(bench, wall.getOppositeFace()))) {
            if (chunk.isEmpty(x, y, z))
                chunk.setBlock(x, y, z, Material.BREWING_STAND);
            return;
        }
        var top = chunkOdds.flipCoin() ? LAB_MACHINE : LAB_GLASS;
        Material on = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(top, chunkOdds, 1, 1, 1);
        if (on != null && chunk.isEmpty(x, y + 1, z))
            chunk.setFurniture(x, y + 1, z, on, me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(on, wall.getOppositeFace()));
    }

    /** A desk with a chair drawn up to it, both hugging the wall along the wing. */
    private void officeNook(RealBlocks chunk, int x, int y, int z, boolean runZ) {
        poolDesk(chunk, x, y, z, runZ ? BlockFace.SOUTH : BlockFace.EAST); // fronts its chair
        deskTopper(chunk, x, y + 1, z);
        if (runZ) {
            if (z + 1 < 16 && chunk.isEmpty(x, y, z + 1) && !chunk.isEmpty(x, y - 1, z + 1))
                poolChair(chunk, x, y, z + 1, BlockFace.SOUTH); // chair faces the desk
        } else if (x + 1 < 16 && chunk.isEmpty(x + 1, y, z) && !chunk.isEmpty(x + 1, y - 1, z)) {
            poolChair(chunk, x + 1, y, z, BlockFace.EAST); // chair faces the desk
        }
    }

    /** One quartered ward room per grid cell per storey, laid out around the cell centre. Deterministic by
     *  world position so multi-chunk slices agree. */
    private void interiorFeatures(CityWorldGenerator generator, RealBlocks chunk, int street, int floorH, int oX,
            int oZ) {
        int w = sizeX * 16, h = sizeZ * 16;
        for (int rx = 4; rx < w - 2; rx += 7)
            for (int rz = 5; rz < h - 2; rz += 7) {
                int wx = nwX() + rx, wz = nwZ() + rz;
                if (!owns(chunk, wx, wz) || !isSolid(wx, wz) || isWall(wx, wz))
                    continue;
                int lx = wx - oX, lz = wz - oZ;
                for (int k = 0; k < floors; k++) {
                    int y = street + k * floorH + 1;
                    if (chunk.isEmpty(lx, y - 1, lz))
                        continue;
                    wardRoom(generator, chunk, wx, wz, lx, y, lz);
                }
            }
    }

    /** A quartered ward room centred on the cell: three quarters get a bed with a privacy screen, the fourth
     *  is a little office (desk, chair, and a supply cabinet). Which quarter is the office rotates per room
     *  so the rooms don't all read the same. */
    private void wardRoom(CityWorldGenerator generator, RealBlocks chunk, int wx, int wz, int x, int y, int z) {
        int office = Math.floorMod(wx * 5 + wz * 3, 4);
        for (int q = 0; q < 4; q++) {
            int sx = (q == 0 || q == 2) ? -1 : 1; // NW/SW west, NE/SE east
            int sz = q < 2 ? -1 : 1; // NW/NE north, SW/SE south
            if (q == office)
                officeQuarter(generator, chunk, x, y, z, sx, sz);
            else
                bedQuarter(chunk, x, y, z, sx, sz);
        }
    }

    /** A bed in one quarter: the bed sits on the inner column (toward the aisle, so it's accessible) with
     *  the privacy screen on the outer column beside it. */
    private void bedQuarter(RealBlocks chunk, int x, int y, int z, int sx, int sz) {
        int col = x + sx; // inner column (toward the room centre) — the bed
        int z0 = sz < 0 ? z - 2 : z + 1; // lower of the bed's two rows
        BlockFace face = sz < 0 ? BlockFace.SOUTH : BlockFace.NORTH; // head to the outer (room) side
        if (inRange(col) && inRange(z0) && inRange(z0 + 1) && chunk.isEmpty(col, y, z0)
                && chunk.isEmpty(col, y, z0 + 1) && !chunk.isEmpty(col, y - 1, z0)
                // (7.6: a mod's hospital bed, its head where the plain bed's is)
                && !(sz < 0 ? hospitalBed(chunk, col, y, z0, col, z0 + 1) : hospitalBed(chunk, col, y, z0 + 1, col, z0)))
            chunk.setBed(col, y, z0, BEDS[Math.floorMod(col + z0, BEDS.length)], face);
        curtain(chunk, x + 2 * sx, y, z0); // screen on the outer side, beside the bed
    }

    /** A small office in one quarter: a desk with a chair drawn up to it and a supply cabinet beside it. */
    private void officeQuarter(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z, int sx,
            int sz) {
        int deskX = x + 2 * sx, deskZ = z + 2 * sz, chairX = x + sx, cabZ = z + sz;
        if (inRange(deskX) && inRange(deskZ) && chunk.isEmpty(deskX, y, deskZ) && !chunk.isEmpty(deskX, y - 1, deskZ)) {
            poolDesk(chunk, deskX, y, deskZ, sx > 0 ? BlockFace.WEST : BlockFace.EAST);
            deskTopper(chunk, deskX, y + 1, deskZ);
        }
        BlockFace chairFace = sx > 0 ? BlockFace.WEST : BlockFace.EAST; // sit facing the desk
        if (inRange(chairX) && inRange(deskZ) && chunk.isEmpty(chairX, y, deskZ) && !chunk.isEmpty(chairX, y - 1, deskZ))
            poolChair(chunk, chairX, y, deskZ, chairFace);
        if (inRange(deskX) && inRange(cabZ) && chunk.isEmpty(deskX, y, cabZ) && !chunk.isEmpty(deskX, y - 1, cabZ))
            medicineChest(generator, chunk, deskX, y, cabZ); // the cabinet = a supply chest (heal potions + bandages)
        if (Math.floorMod(x * 7 + z * 11, 3) == 0 && inRange(chairX) && inRange(cabZ) && chunk.isEmpty(chairX, y, cabZ)
                && !chunk.isEmpty(chairX, y - 1, cabZ))
            generator.spawnProvider.spawnMedic(generator, chunk, chunkOdds, chairX, y, cabZ); // a doctor on shift
    }

    /** The furniture-pool light pass (owner: hospitals are structurally fine, just want
     *  orientation-aware pool pieces). Fall back to the original quartz look without mods. */
    /** Something on the desk — or pointedly nothing. Every desk having a potted fern read as a
     *  hospital with a fern budget (playtested); now it draws from the surface pool. */
    private void deskTopper(RealBlocks chunk, int x, int y, int z) {
        if (chunkOdds.playOdds(0.4) || !chunk.isEmpty(x, y, z))
            return; // a clear desk is a valid desk
        // (7.6: half of them a ward's own, a first-aid kit or a box of medicine, where a mod has those)
        boolean wards = me.daddychurchill.CityWorld.Support.FurnitureTags.has(SICK_BAY) && chunkOdds.flipCoin();
        Material piece = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                wards ? SICK_BAY : me.daddychurchill.CityWorld.Support.FurnitureTags.SURFACE_DECOR, chunkOdds);
        chunk.setBlock(x, y, z, piece != null ? piece : Material.POTTED_FERN);
    }

    private void poolDesk(RealBlocks chunk, int x, int y, int z, BlockFace front) {
        Material desk = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                me.daddychurchill.CityWorld.Support.FurnitureTags.DESK, chunkOdds);
        if (desk != null)
            chunk.setBlock(x, y, z, desk,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(desk, front));
        else
            chunk.setBlock(x, y, z, Material.QUARTZ_BLOCK);
    }

    private void poolChair(RealBlocks chunk, int x, int y, int z, BlockFace stairBackrest) {
        Material chair = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR, chunkOdds);
        if (chair != null)
            chunk.setBlock(x, y, z, chair, me.daddychurchill.CityWorld.Support.FurnitureTags
                    .facingFor(chair, stairBackrest.getOppositeFace()));
        else
            chunk.setBlock(x, y, z, Material.QUARTZ_STAIRS, stairBackrest);
    }

    private static boolean inRange(int v) {
        return v >= 0 && v < 16;
    }

    private void curtain(RealBlocks chunk, int x, int y, int z) {
        for (int dz = 0; dz <= 1; dz++)
            for (int dy = 0; dy <= 1; dy++)
                if (x >= 0 && x < 16 && z + dz < 16 && chunk.isEmpty(x, y + dy, z + dz))
                    chunk.setBlock(x, y + dy, z + dz, Material.WHITE_WOOL);
    }

    private boolean corridor(int rx, int rz) {
        return Math.abs(rx - sizeX * 8) <= 1 || Math.abs(rz - sizeZ * 8) <= 1; // the central cross corridor
    }

    /** The footprint of the stair core (a 1-wide flight from {@code rz=3}); used to keep the corridor carpet
     *  from being laid across the open stairwell (it was floating over the stairs). */
    private boolean overStairs(int rx, int rz) {
        return rx == sizeX * 8 && rz >= 3 && rz <= 3 + DataContext.FloorHeight;
    }

    /** Ground-floor doorways from the wings into the inner courtyards. Any wall that faces a courtyard gets a
     *  door every so often, opening onto the light-well, so the courtyards are reachable. */
    private void courtyardDoors(RealBlocks chunk, int street, int oX, int oZ) {
        for (int lx = 0; lx < 16; lx++)
            for (int lz = 0; lz < 16; lz++) {
                int wx = oX + lx, wz = oZ + lz;
                if (!isWall(wx, wz))
                    continue;
                BlockFace toCourt = courtyardDir(wx, wz);
                if (toCourt == null || Math.floorMod((wx - nwX()) + (wz - nwZ()), 7) != 0)
                    continue;
                chunk.setBlocks(lx, street + 1, street + 2, lz, Material.AIR); // a 2-tall opening
                chunk.setDoor(lx, street + 1, lz, Material.OAK_DOOR, toCourt);
            }
    }

    /** Direction from this wall cell to an adjacent inner courtyard (an interior void), or null. */
    private BlockFace courtyardDir(int wx, int wz) {
        if (isCourtyard(wx, wz - 1))
            return BlockFace.NORTH;
        if (isCourtyard(wx, wz + 1))
            return BlockFace.SOUTH;
        if (isCourtyard(wx - 1, wz))
            return BlockFace.WEST;
        if (isCourtyard(wx + 1, wz))
            return BlockFace.EAST;
        return null;
    }

    /** An interior light-well: inside the footprint (not the exterior) but not part of the building mass. */
    private boolean isCourtyard(int wx, int wz) {
        int rx = wx - nwX(), rz = wz - nwZ();
        return rx >= 1 && rx < sizeX * 16 - 1 && rz >= 1 && rz < sizeZ * 16 - 1 && !isSolid(wx, wz);
    }

    /** A medicine chest — a few Potions of Healing and some "Bandage" paper, with the hospital table rolled in around
     *  them. Rolled now and left with no table, like the river's hidden chests: a chest still carrying an unrolled
     *  table saves no items, so the medicine vanished on the first save, and Lootr, which swaps every tabled chest
     *  for its own, spilled it on the floor (owner, 2026-10-10). Uses the region-level block entity
     *  ({@code getActualBlock().getState()}) — the underlying ServerLevel can't see a block just set in the
     *  generation region yet. */
    private void medicineChest(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z) {
        chunk.setBlock(x, y, z, Material.CHEST, BlockFace.SOUTH);
        if (!(chunk.getActualBlock(x, y, z).getState() instanceof ChestBlockEntity chest))
            return;
        for (int s = 0; s < 3; s++) {
            ItemStack potion = new ItemStack(Items.POTION);
            potion.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));
            chest.setItem(s + 2, potion);
        }
        ItemStack bandage = new ItemStack(Items.PAPER, 4);
        bandage.set(DataComponents.CUSTOM_NAME, Component.literal(generator.text().phrase("item", "Bandage")));
        chest.setItem(6, bandage);
        if (!(chunk.getServerLevel() instanceof WorldGenLevel level))
            return;
        LootTable table = Loot.table(level, Loot.ref(LootProvider_LootTable.keyFor(LootProvider.LootLocation.HOSPITAL, 0)));
        if (table == null)
            return;
        var params = new LootParams.Builder(level.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(chest.getBlockPos()))
                .create(LootContextParamSets.CHEST);
        for (var stack : Loot.roll(table, params, chunkOdds.getRandomLong()))
            for (int tries = 0; tries < 8; tries++) {
                int slot = chunkOdds.getRandomInt(chest.getContainerSize());
                if (chest.getItem(slot).isEmpty()) {
                    chest.setItem(slot, stack);
                    break;
                }
            }
    }

    /** A grand double door on the south face at ground level, with a green cross and the name over it. */
    private void entrance(CityWorldGenerator generator, RealBlocks chunk, int street, int oX, int oZ) {
        int ex = nwX() + sizeX * 8 - 1; // south-centre (leaves room for the second door leaf)
        int ez = nwZ() + sizeZ * 16 - 2; // the EXTERIOR south wall (inset 1 from the footprint edge)
        if (!owns(chunk, ex, ez) || !isWall(ex, ez))
            return;
        int lx = ex - oX, lz = ez - oZ;
        boolean two = lx + 1 < 16; // room for the second leaf in this chunk?
        chunk.setBlocks(lx, street + 1, street + 2, lz, Material.AIR);
        chunk.setBlock(lx, street + 3, lz, CROSS);
        if (two) {
            chunk.setBlocks(lx + 1, street + 1, street + 2, lz, Material.AIR);
            chunk.setDoubleDoor(lx, street + 1, lz, Material.OAK_DOOR, BlockFace.SOUTH);
            chunk.setBlock(lx + 1, street + 3, lz, CROSS);
        } else {
            chunk.setDoor(lx, street + 1, lz, Material.OAK_DOOR, BlockFace.SOUTH);
        }
        if (lz + 1 < 16)
            chunk.setWallSign(lx, street + 3, lz + 1, Material.OAK_WALL_SIGN, BlockFace.SOUTH, signLines(generator));
    }

    private void roofCross(RealBlocks chunk, int roofY, int oX, int oZ) {
        int cx = nwX() + sizeX * 8, cz = nwZ() + sizeZ * 8;
        int arm = main ? 3 : 1;
        for (int d = -arm; d <= arm; d++) {
            green(chunk, cx + d, roofY + 1, cz, oX, oZ);
            green(chunk, cx, roofY + 1, cz + d, oX, oZ);
        }
    }

    private void wallCrosses(RealBlocks chunk, int street, int oX, int oZ) {
        int y = street + DataContext.FloorHeight + 2;
        for (int wx = nwX() + 3; wx < nwX() + sizeX * 16 - 3; wx += 7) {
            int wz = nwZ() + sizeZ * 16 - 2; // the exterior south wall
            if (!isWall(wx, wz))
                continue;
            green(chunk, wx, y, wz, oX, oZ);
            green(chunk, wx - 1, y, wz, oX, oZ);
            green(chunk, wx + 1, y, wz, oX, oZ);
            green(chunk, wx, y - 1, wz, oX, oZ);
            green(chunk, wx, y + 1, wz, oX, oZ);
        }
    }

    private void green(RealBlocks chunk, int wx, int y, int wz, int oX, int oZ) {
        if (wx >= oX && wx < oX + 16 && wz >= oZ && wz < oZ + 16)
            chunk.setBlock(wx - oX, y, wz - oZ, CROSS);
    }

    private void air(RealBlocks chunk, int wx, int y, int wz, int oX, int oZ) {
        if (wx >= oX && wx < oX + 16 && wz >= oZ && wz < oZ + 16)
            chunk.setBlock(wx - oX, y, wz - oZ, Material.AIR);
    }

    private void stair(RealBlocks chunk, int wx, int y, int wz, int oX, int oZ) {
        if (wx >= oX && wx < oX + 16 && wz >= oZ && wz < oZ + 16)
            chunk.setBlock(wx - oX, y, wz - oZ, Material.QUARTZ_STAIRS, BlockFace.SOUTH);
    }

    private boolean owns(RealBlocks chunk, int wx, int wz) {
        int oX = chunk.getOriginX(), oZ = chunk.getOriginZ();
        return wx >= oX && wx < oX + 16 && wz >= oZ && wz < oZ + 16;
    }

    private int hash() {
        return Math.floorMod(nwX() * 31 + nwZ() * 17, 1_000_000);
    }

    private String name() {
        return main ? PREFIX[hash() % PREFIX.length] + " " + SUFFIX[(hash() / 7) % SUFFIX.length]
                : DEPT[hash() % DEPT.length];
    }

    private String[] signLines(CityWorldGenerator generator) {
        if (main) {
            String prefix = PREFIX[hash() % PREFIX.length], suffix = SUFFIX[(hash() / 7) % SUFFIX.length];
            // a language lists its hospitals' names whole (hospitalNames, a "|" where the two lines part)
            String whole = generator.text().named("hospitalNames", prefix + " " + suffix);
            if (!whole.equals(prefix + " " + suffix))
                return me.daddychurchill.CityWorld.Support.WorldText.lines(whole, 2);
            return new String[] { prefix, suffix };
        }
        return new String[] { "Dept.", DEPT[hash() % DEPT.length] };
    }
}
