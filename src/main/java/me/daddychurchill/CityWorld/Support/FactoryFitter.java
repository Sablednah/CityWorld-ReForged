package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.WorkplaceSettings;

/**
 * What stands in a factory (8.2, in worlds made with it): lines of belts and machines, the offices its hall is run from,
 * and vats of chemicals with a strip of glass to read them by. The halls were piles of bookshelves and pistons, and the
 * terracotta shapes of the bunkers below ground. Owner, 2026-12-30: "factory interiors ... can do controll areas revamp
 * starage - and the "racks" in warehouse can be here too where appropriate", "a new fluid "checmicals" that can have a
 * range of colours - to add in to the blocks used for vats an silos in industrial lots".
 *
 * <p>The racks are {@link DepotFitter}'s. Every piece comes from a pool with a vanilla stand-in, and all of it is thrown
 * by the place, so two runs agree.</p>
 */
public final class FactoryFitter {

	private FactoryFitter() {
	}

	/** What a chunk of a factory's hall is for. */
	public enum Work {
		CONTROL, LINE, TANK, PIT, SMOKESTACK, STORE
	}

	private static final Material BED = Material.of("minecraft:polished_deepslate_slab");
	private static final Material BELT = Material.of("minecraft:black_carpet");
	private static final Material STRIPE = Material.YELLOW_CONCRETE;
	private static final Material[] MACHINES = { Material.of("minecraft:blast_furnace"), Material.of("minecraft:smithing_table"),
			Material.of("minecraft:dispenser"), Material.of("minecraft:stonecutter"), Material.of("minecraft:observer") };
	private static final Material[] MADE = { Material.of("minecraft:decorated_pot"), Material.of("minecraft:barrel"),
			Material.of("minecraft:lantern"), Material.of("minecraft:flower_pot"), Material.of("minecraft:iron_block") };

	/** What this chunk of a walled hall does: its control room first, its store by the far corner, the rest by the place. */
	public static Work work(CityWorldGenerator generator, int chunkX, int chunkZ, Surroundings heights,
			WorkplaceSettings.Factories set) {
		boolean first = !heights.toNorth() && !heights.toWest(), last = !heights.toSouth() && !heights.toEast();
		double roll = RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), 0x574F524BL, chunkX, chunkZ));
		if (first && !last)
			return Work.CONTROL;
		if (last && !first)
			return Work.STORE;
		if ((roll -= set.lines()) < 0)
			return Work.LINE;
		if ((roll -= set.vats()) < 0)
			return RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), 0x564154L, chunkX, chunkZ)) < 0.6 ? Work.TANK : Work.PIT;
		return (roll -= set.smokestacks()) < 0 ? Work.SMOKESTACK : Work.STORE;
	}

	private static Odds odds(CityWorldGenerator generator, RealBlocks chunk, long salt) {
		return new Odds(RoomFiles.mix(generator.getWorldSeed(), salt, chunk.getBlockX(0), chunk.getBlockZ(0)));
	}

	// ---- the lines ---------------------------------------------------------------------------------------------------

	/**
	 * Two belts along the hall with their machines on the outer sides, and the floor between them, four cells wide, for
	 * the people who work there. They stop short of the chunk's edge, so a walk crosses the hall between two chunks.
	 */
	public static void lines(CityWorldGenerator generator, RealBlocks chunk, int y, long building, Surroundings heights) {
		Odds odds = odds(generator, chunk, 0x4C494E45L);
		boolean alongX = (RoomFiles.mix(generator.getWorldSeed(), 0x4158L, building) & 1) == 0;
		boolean before = alongX ? heights.toWest() : heights.toNorth(), after = alongX ? heights.toEast() : heights.toSouth();
		int from = before ? 2 : 4, to = after ? 13 : 11;
		Material belt = FurnitureTags.pick(FurnitureTags.CONVEYOR, odds), press = FurnitureTags.pick(FurnitureTags.MACHINE, odds, 1, 1, 2);
		for (int row = 0; row < 2; row++) {
			int line = row == 0 ? 5 : 10, back = row == 0 ? 4 : 11, walk = row == 0 ? 6 : 9;
			BlockFace in = alongX ? row == 0 ? BlockFace.SOUTH : BlockFace.NORTH : row == 0 ? BlockFace.EAST : BlockFace.WEST;
			boolean onward = odds.flipCoin(); // which way the belt runs
			BlockFace run = alongX ? onward ? BlockFace.EAST : BlockFace.WEST : onward ? BlockFace.SOUTH : BlockFace.NORTH;
			Material made = MADE[odds.getRandomInt(MADE.length)];
			int next = from + 1 + odds.getRandomInt(2);
			for (int a = from; a <= to; a++) {
				int x = alongX ? a : line, z = alongX ? line : a, bx = alongX ? a : back, bz = alongX ? back : a;
				if (!chunk.isEmpty(x, y, z))
					continue;
				boolean laid = belt != null && chunk.setFurniture(x, y, z, belt, FurnitureTags.facingFor(belt, run));
				if (!laid)
					chunk.setBlock(x, y, z, BED, net.minecraft.world.level.block.state.properties.SlabType.TOP);
				// what is being made, every few cells; between them the belt itself
				if ((a - from) % 3 == 1 && odds.playOdds(0.7))
					chunk.setBlock(x, y + 1, z, made);
				else if (!laid)
					chunk.setBlock(x, y + 1, z, BELT);
				if (a == next && a < to && chunk.isEmpty(bx, y, bz)) {
					machine(chunk, odds, bx, y, bz, x, z, in, press);
					next += 2 + odds.getRandomInt(2);
				}
				// a yellow line on the floor where the walk begins
				if (!chunk.isEmpty(alongX ? a : walk, y - 1, alongX ? walk : a))
					chunk.setBlock(alongX ? a : walk, y - 1, alongX ? walk : a, STRIPE);
			}
			// the finished goods at the belt's end
			int end = onward ? to : from, x = alongX ? end : back, z = alongX ? back : end;
			if (chunk.isEmpty(x, y, z) && !OfficeFitter.pooled(chunk, odds, x, y, z, in, FurnitureTags.PALLET_LOAD))
				chunk.setBlock(x, y, z, Material.BARREL, BlockFace.UP);
		}
	}

	/** A machine behind a belt; one in two reaches over it with a press. */
	private static void machine(RealBlocks chunk, Odds odds, int x, int y, int z, int beltX, int beltZ, BlockFace in, Material press) {
		if (press != null && chunk.isEmpty(x, y + 1, z) && OfficeFitter.place(chunk, x, y, z, press, in))
			return;
		Material body = MACHINES[odds.getRandomInt(MACHINES.length)];
		chunk.setBlock(x, y, z, body, in);
		if (odds.flipCoin()) {
			chunk.setBlock(x, y + 1, z, Material.IRON_BLOCK);
			chunk.setBlock(x, y + 2, z, Material.IRON_BLOCK);
			if (chunk.isEmpty(beltX, y + 2, beltZ))
				chunk.setBlock(beltX, y + 2, beltZ, Material.PISTON, BlockFace.DOWN);
		} else
			chunk.setBlock(x, y + 1, z, Material.REDSTONE_LAMP);
	}

	// ---- the offices in the hall ---------------------------------------------------------------------------------------

	/**
	 * The glass box in a hall: inside x and z 4 to 11, a way in at the middle of each side, the ladder's post at 5, 5. The
	 * cells of the ways in are kept, and a corner three cells square is left on each side of them. {@code top}: the
	 * control room, level with the walks; else the foreman's desk, the lockers and a place to eat.
	 */
	public static void office(CityWorldGenerator generator, RealBlocks chunk, int y, boolean top) {
		Odds odds = odds(generator, chunk, top ? 0x434F4E54L : 0x464F5245L);
		if (top) {
			// cabinets along the north wall by the ladder's corner, desks along the south one with the hall before them
			for (int x = 9; x <= 11; x++)
				cabinet(chunk, odds, x, y, 4, BlockFace.SOUTH);
			for (int x : new int[] { 4, 5, 6, 9, 10, 11 })
				desk(chunk, odds, x, y, 11, BlockFace.NORTH);
			seat(chunk, odds, 5, y, 10, BlockFace.SOUTH);
			seat(chunk, odds, 10, y, 10, BlockFace.SOUTH);
		} else {
			Material desk = FurnitureTags.pick(FurnitureTags.DESK, odds);
			for (int x = 9; x <= 10; x++)
				if (chunk.isEmpty(x, y, 4) && (desk == null || !OfficeFitter.place(chunk, x, y, 4, desk, BlockFace.SOUTH)))
					chunk.setBlocks(x, y, y + 1, 4, Material.SPRUCE_SLAB, net.minecraft.world.level.block.state.properties.SlabType.TOP);
			seat(chunk, odds, 9, y, 5, BlockFace.NORTH);
			OfficeFitter.pooled(chunk, odds, 10, y + 1, 4, BlockFace.SOUTH, FurnitureTags.COMPUTER);
			if (chunk.isEmpty(11, y, 4) && !OfficeFitter.pooled(chunk, odds, 11, y, 4, BlockFace.SOUTH, FurnitureTags.FILING_CABINET))
				chunk.setBlock(11, y, 4, Material.BARREL, BlockFace.SOUTH);
			// the lockers and the bench
			for (int z = 9; z <= 11; z++)
				if (chunk.isEmpty(11, y, z) && !OfficeFitter.pooled(chunk, odds, 11, y, z, BlockFace.WEST, FurnitureTags.CABINET))
					chunk.setBlock(11, y, z, Material.BARREL, BlockFace.WEST);
			if (chunk.isEmpty(9, y, 11))
				chunk.setBlock(9, y, 11, Material.CRAFTING_TABLE);
			// where they eat
			Material table = FurnitureTags.pick(FurnitureTags.TABLE, odds);
			if (chunk.isEmpty(4, y, 11) && (table == null || !OfficeFitter.place(chunk, 4, y, 11, table, BlockFace.NORTH)))
				chunk.setTable(4, y, 11, Material.SPRUCE_FENCE, Material.SPRUCE_PRESSURE_PLATE);
			seat(chunk, odds, 5, y, 11, BlockFace.WEST);
			seat(chunk, odds, 4, y, 10, BlockFace.SOUTH);
			OfficeFitter.pooled(chunk, odds, 4, y, 9, BlockFace.EAST, FurnitureTags.WATER_COOLER);
		}
		Furniture.lampIfNone(chunk, 3, 12, y, 3, 12);
	}

	private static void desk(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace sits) {
		if (!chunk.isEmpty(x, y, z) || OfficeFitter.pooled(chunk, odds, x, y, z, sits, FurnitureTags.CONTROL_DESK))
			return;
		chunk.setBlock(x, y, z, Material.CHISELED_QUARTZ_BLOCK);
	}

	private static void cabinet(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace out) {
		if (!chunk.isEmpty(x, y, z) || !chunk.isEmpty(x, y + 1, z)
				|| OfficeFitter.pooled(chunk, odds, x, y, z, out, FurnitureTags.CONTROL_CABINET))
			return;
		chunk.setBlock(x, y, z, Material.IRON_BLOCK);
		chunk.setBlock(x, y + 1, z, odds.flipCoin() ? Material.REDSTONE_LAMP : Material.of("minecraft:observer"), out);
	}

	private static void seat(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace looks) {
		if (chunk.isEmpty(x, y, z) && !OfficeFitter.pooled(chunk, odds, x, y, z, looks, FurnitureTags.CHAIR))
			chunk.setStair(x, y, z, Material.SPRUCE_STAIRS, looks);
	}

	/** Beside a vat: the cabinet its pumps are worked from. */
	public static void valves(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z, BlockFace out) {
		cabinet(chunk, odds(generator, chunk, 0x56414C56L), x, y, z, out);
	}

	// ---- what a vat holds --------------------------------------------------------------------------------------------------

	/**
	 * What a vat, a storage tank or a silo of this place holds. {@code share}: how often it is one of the coloured
	 * chemicals of {@code #cityworld:build/chemical_fluids}, where a pack has any and the world's tanks hold liquids;
	 * null: whatever it held before.
	 */
	public static Material chemical(CityWorldGenerator generator, long place, double share) {
		if (!generator.getSettings().includeAbovegroundFluids)
			return null;
		Odds odds = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x4348454DL, place));
		return odds.playOdds(share) ? MaterialTags.pick(MaterialTags.BUILD_CHEMICAL_FLUIDS, odds, null) : null;
	}

	/** Strips of glass up a round tank's wall, one in the middle of each side, from {@code y1} up to {@code y2}. */
	public static void sightGlass(RealBlocks chunk, int cx, int cz, int r, int y1, int y2, Material wall) {
		for (int y = y1; y < y2; y++)
			for (int[] at : new int[][] { { cx, cz - r - 1 }, { cx - 1, cz + r }, { cx - r - 1, cz - 1 }, { cx + r, cz } })
				if (chunk.isType(at[0], y, at[1], wall))
					chunk.setBlock(at[0], y, at[1], Material.GLASS);
	}
}
