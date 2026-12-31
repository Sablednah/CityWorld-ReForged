package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.WorkplaceSettings;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Puts blocks to an {@link OfficePlan} (8.2): each piece from its pool, and where no pack fills the pool from vanilla.
 * A building has one desk, one chair and one partition throughout (its chunks share a key), its rooms a second desk
 * and chair of their own.
 */
public final class OfficeFitter {

	private OfficeFitter() {
	}

	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
	private static final Material[] TOPS = { Material.BIRCH_SLAB, Material.SMOOTH_QUARTZ_SLAB, Material.OAK_SLAB,
			Material.SPRUCE_SLAB };
	/** What vanilla has for a cubicle's screen: see-through, so the light of the windows still crosses the floor. */
	private static final Material[] SCREENS = { Material.LIGHT_GRAY_STAINED_GLASS_PANE,
			Material.GRAY_STAINED_GLASS_PANE, Material.WHITE_STAINED_GLASS_PANE };

	private static final Material[] DESK_PLANTS = { Material.POTTED_FERN, Material.POTTED_BAMBOO, Material.POTTED_AZALEA };

	/** One building's furniture for one kind of place. */
	private record Kit(Material desk, Material chair, Material top, Material stair) {
		static Kit of(Odds odds, boolean fine) {
			return new Kit(FurnitureTags.pick(FurnitureTags.DESK, odds), FurnitureTags.pick(FurnitureTags.CHAIR, odds),
					fine ? Material.DARK_OAK_SLAB : TOPS[odds.getRandomInt(TOPS.length)],
					fine ? Material.DARK_OAK_STAIRS : Material.BIRCH_STAIRS);
		}
	}

	public static void furnish(CityWorldGenerator generator, RealBlocks chunk, OfficePlan plan, int y, int height,
			long building, Material door, WorkplaceSettings.Offices set) {
		double cabinetLoot = set.cabinetLoot();
		long seed = generator.getWorldSeed();
		Odds style = new Odds(RoomFiles.mix(seed, 0x6F666B31L, building));
		Kit floor = Kit.of(style, false), fine = Kit.of(style, true);
		Material screen = FurnitureTags.pick(FurnitureTags.PARTITION, style);
		Material pane = SCREENS[style.getRandomInt(SCREENS.length)];
		Material table = FurnitureTags.pick(FurnitureTags.MEETING_TABLE, style);
		if (table == null)
			table = FurnitureTags.pick(FurnitureTags.TABLE, style);
		Material sofa = FurnitureTags.pick(FurnitureTags.SOFA, style);
		Material board = FurnitureTags.pick(FurnitureTags.WHITEBOARD, style);
		Material computer = Furniture.modern(generator) ? FurnitureTags.pick(FurnitureTags.COMPUTER, style) : null;
		Material phone = FurnitureTags.pick(FurnitureTags.DESK_PHONE, style, 1, 1, 1);
		Material filing = FurnitureTags.pick(FurnitureTags.FILING_CABINET, style, 1, 1, 1);
		Washroom washroom = Washroom.of(style, door);
		Odds odds = new Odds(RoomFiles.mix(seed, 0x6F666B32L, chunk.getBlockX(0), y, chunk.getBlockZ(0)));

		// a room of a pack's (cityworld:room) may stand in for a planned one
		boolean[] theirs = new boolean[plan.rooms.size()];
		for (int i = 0; i < theirs.length; i++)
			theirs[i] = roomFile(generator, chunk, plan.rooms.get(i), y, height);

		Material shelf = plan instanceof CivicPlan civic && civic.civic.use() == CivicPlan.Use.LIBRARY
				? Furniture.shelfMaterial(generator, new Odds(RoomFiles.mix(seed, 0x6F666B33L, building, y))) : null;

		Material bunk = Material.of(style.flipCoin() ? "minecraft:red_bed" : "minecraft:blue_bed");
		List<int[]> joining = new ArrayList<>();
		for (FloorGrid.Item it : plan.items) {
			int x = it.x(), z = it.z(), room = plan.roomAt[x * 16 + z];
			if (room >= 0 && theirs[room] || !chunk.isEmpty(x, y, z))
				continue;
			String use = room < 0 ? "" : plan.rooms.get(room).use;
			boolean boss = use.equals("executive") || use.equals("boardroom");
			boolean lesson = use.equals("classroom"), court = use.equals("courtroom") || use.equals("chamber");
			Kit kit = boss || room >= 0 && !use.equals("meeting") && !lesson ? fine : floor;
			BlockFace side = FACES[it.side()], away = side.getOppositeFace();
			switch (it.what()) {
			case DESK -> {
				if (kit.desk == null || !place(chunk, x, y, z, kit.desk, side))
					chunk.setBlock(x, y, z, kit.top, SlabType.TOP);
				boolean sat = seatAt(plan, x + side.getModX(), z + side.getModZ());
				if (lesson || court) {
					// a pupil's desk, a barrister's: now and then something on it, never a computer or a telephone
					Material piece = odds.playOdds(lesson ? 0.12 : 0.25) ? FurnitureTags.pickForWork(odds) : null;
					if (piece != null && chunk.isEmpty(x, y + 1, z))
						chunk.setFurniture(x, y + 1, z, piece, FurnitureTags.facingFor(piece, side));
					break;
				}
				if (!sat && phone != null && RoomFiles.unit(RoomFiles.mix(seed, 0x70686F6EL, chunk.getBlockX(x), y,
						chunk.getBlockZ(z))) < set.phones() && chunk.isEmpty(x, y + 1, z))
					chunk.setFurniture(x, y + 1, z, phone, FurnitureTags.facingFor(phone, side));
				else
					desktop(generator, chunk, odds, x, y + 1, z, side, sat ? computer : null);
			}
			case SEAT -> {
				if (kit.chair == null || !place(chunk, x, y, z, kit.chair, side))
					chunk.setBlock(x, y, z, kit.stair, away);
			}
			case PARTITION -> {
				if (screen == null || !place(chunk, x, y, z, screen, side)) {
					chunk.setBlocks(x, y, y + 2, z, pane);
					joining.add(new int[] { x, z });
				} else if (FurnitureTags.reconnects(screen))
					joining.add(new int[] { x, z });
			}
			case TABLE -> {
				if (table == null || !place(chunk, x, y, z, table, side))
					chunk.setBlock(x, y, z, kit.top, SlabType.TOP);
			}
			case CABINET -> cabinet(chunk, odds, x, y, z, side, cabinetLoot);
			case FILING -> {
				// one run of them is of one height
				boolean two = RoomFiles.unit(RoomFiles.mix(seed, 0x66696C32L, chunk.getBlockX(0), y, chunk.getBlockZ(0),
						it.run())) < set.stackedCabinets();
				if (filing == null || !place(chunk, x, y, z, filing, side))
					cabinet(chunk, odds, x, y, z, side, cabinetLoot);
				else if (two && chunk.isWallBacking(x + away.getModX(), y + 1, z + away.getModZ(), side))
					place(chunk, x, y + 1, z, filing, side);
			}
			case TOILET, BASIN, STALL_PANEL, STALL_DOOR, DRYER -> {
				if (washroom.place(chunk, it, y))
					joining.add(new int[] { x, z });
			}
			case BOOKS -> books(chunk, odds, x, y, z, side);
			case COOLER -> {
				if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.WATER_COOLER))
					chunk.setCauldron(x, y, z, odds);
			}
			case COPIER -> {
				if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.PHOTOCOPIER)) {
					chunk.setBlock(x, y, z, Material.SMOOTH_QUARTZ);
					chunk.setBlock(x, y + 1, z, Material.GRAY_CARPET);
				}
			}
			case PLANT -> Furniture.pottedPlant(chunk, odds, x, y, z);
			case SOFA -> {
				if (sofa == null || !place(chunk, x, y, z, sofa, side))
					chunk.setBlock(x, y, z, Material.SPRUCE_STAIRS, away);
			}
			case LOW_TABLE -> Furniture.sideTable(chunk, odds, x, y, z, true);
			case FRIDGE -> {
				if (pooled(chunk, odds, x, y, z, side, FurnitureTags.FRIDGE))
					break;
				if (generator.getSettings().treasuresInBuildings
						&& odds.playOdds(generator.getSettings().oddsOfTreasureInBuildings))
					chunk.setChest(generator, x, y, z, side, odds, generator.lootProvider, LootLocation.FOOD);
				else
					chunk.setBlock(x, y, z, Material.PISTON, BlockFace.UP);
			}
			case COUNTER -> {
				if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.COUNTER))
					chunk.setBlock(x, y, z, Material.PISTON, BlockFace.UP);
				coffee(chunk, odds, x, y + 1, z, side);
			}
			case SINK -> {
				if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.SINK))
					chunk.setCauldron(x, y, z, odds);
			}
			case WHITEBOARD -> {
				if (board != null && thin(board) && chunk.isWallBacking(x + away.getModX(), y + 1, z + away.getModZ(), side))
					place(chunk, x, y + 1, z, board, side);
			}
			case BOARD -> {
				if (board != null && thin(board)) {
					if (chunk.isWallBacking(x + away.getModX(), y + 1, z + away.getModZ(), side))
						place(chunk, x, y + 1, z, board, side);
				} else // a dark board two blocks high: a trapdoor stood open lies flat against the wall behind it
					for (int up = 1; up <= Math.min(2, height - 2); up++)
						if (chunk.isEmpty(x, y + up, z) && !chunk.isEmpty(x + away.getModX(), y + up, z + away.getModZ()))
							chunk.setBlock(x, y + up, z, Material.DARK_OAK_TRAPDOOR, side, "open", "true");
			}
			case LECTERN -> chunk.setBlock(x, y, z, Material.LECTERN, side);
			case PEW -> chunk.setBlock(x, y, z, Material.DARK_OAK_STAIRS, away);
			case BAR -> chunk.setBlock(x, y, z, Material.DARK_OAK_PLANKS);
			case BED -> chunk.setBed(x, y, z, x + side.getModX(), z + side.getModZ(), use.equals("cell") ? Material.GRAY_BED : bunk);
			case BED_FOOT -> { // (with its head)
			}
			case LOCKER -> {
				// a crew's own: a cupboard of a pack's, else a barrel, now and then two high
				if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.WARDROBE) && chunk.isEmpty(x, y, z)) {
					chunk.setBlock(x, y, z, Material.BARREL, side, "open", "false");
					if (odds.playOdds(0.4) && chunk.isEmpty(x, y + 1, z))
						chunk.setBlock(x, y + 1, z, Material.BARREL, side, "open", "false");
				}
			}
			case ROW -> { // a library's: as high as a hand reaches, one kind of shelf to a floor
				// (a shelf whose block has a front has it to the walk)
				BlockFace front = plan.floor(x + side.getModX(), z + side.getModZ()) ? side : away;
				for (int up = 0; up < (height > 4 ? 3 : 2); up++)
					chunk.setBlock(x, y + up, z, shelf, front);
			}
			default -> {
			}
			}
		}
		conferencePhones(chunk, plan, theirs, y, set, style);
		plates(generator, chunk, plan, theirs, y, building);
		// what joins its neighbours looks at them again now that all of them stand; and once more, for a screen that looks
		// at how the one beside it has joined (a partition along the backs of a row, where one stands in that row)
		for (int again = 0; again < 2; again++)
			for (int[] p : joining)
				for (int dy = 0; dy < 2; dy++)
					if (!chunk.isEmpty(p[0], y + dy, p[1]))
						chunk.reconnect(p[0], y + dy, p[1]);
	}

	/** The desks somebody comes to: the one before the stairs, and those in offices with a door. */
	private static void plates(CityWorldGenerator generator, RealBlocks chunk, OfficePlan plan, boolean[] theirs, int y,
			long building) {
		java.util.Map<Integer, List<int[]>> runs = new java.util.TreeMap<>();
		java.util.Map<Integer, FloorGrid.Item> one = new java.util.HashMap<>();
		for (FloorGrid.Item it : plan.items) {
			int room = plan.roomAt[it.x() * 16 + it.z()];
			String use = room < 0 ? "" : plan.rooms.get(room).use;
			boolean bench = it.what() == FloorGrid.What.BAR; // a judge's, a mayor's
			if (it.what() != FloorGrid.What.DESK && !bench || room >= 0 && theirs[room] || it.run() != plan.reception
					&& !use.equals("executive") && !use.equals("private") && !use.equals("classroom") && !bench
					|| use.equals("classroom") && runs.containsKey(it.run()) && it.side() != one.get(it.run()).side())
				continue; // (of a class only the teacher's desk, which is the first of its room and sat at from the wall)
			runs.computeIfAbsent(it.run(), r -> new ArrayList<>()).add(new int[] { it.x(), it.z() });
			one.put(it.run(), it);
		}
		// (four to a chunk of a floor, and two chunks each way before the list comes round)
		int turn = 4 * (2 * (chunk.sectionX & 1) + (chunk.sectionZ & 1)) + y * 5;
		for (var run : runs.entrySet()) {
			FloorGrid.Item it = one.get(run.getKey());
			int room = plan.roomAt[it.x() * 16 + it.z()];
			String kind = it.run() == plan.reception ? "reception"
					: plan instanceof CivicPlan civic ? civic.plate(plan.rooms.get(room).use)
							: plan.rooms.get(room).use.equals("executive") ? "executive" : "office";
			DeskPlates.want(generator, chunk, kind, run.getValue(), y, FACES[it.side()].getOppositeFace(), building,
					kind.equals("reception") ? 0 : turn++);
		}
	}

	/**
	 * What makes the coffee on a worktop: a pack's machine ({@code #cityworld:furniture/coffee_machine}), else the
	 * brewing stand that has always stood for one.
	 */
	public static void coffee(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace side) {
		if (chunk.isEmpty(x, y, z) && !pooled(chunk, odds, x, y, z, side, FurnitureTags.COFFEE_MACHINE))
			chunk.setBlock(x, y, z, Material.BREWING_STAND);
	}

	/** The same for a kitchenette whose room is thrown for on a dice of its lot's: none of that is spent on it. */
	public static void coffee(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z, BlockFace side) {
		Odds own = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x636F6666L, chunk.getBlockX(x), y, chunk.getBlockZ(z)));
		if (!pooled(chunk, own, x, y, z, side, FurnitureTags.COFFEE_MACHINE))
			chunk.setBlock(x, y, z, Material.BREWING_STAND);
	}

	/** The telephone a meeting is held round, in the middle of its table. */
	private static void conferencePhones(RealBlocks chunk, OfficePlan plan, boolean[] theirs, int y,
			WorkplaceSettings.Offices set, Odds style) {
		Material piece = set.phones() > 0 ? FurnitureTags.pick(FurnitureTags.CONFERENCE_PHONE, style, 1, 1, 1) : null;
		if (piece == null)
			return;
		for (int i = 0; i < theirs.length; i++) {
			int n = 0, sumX = 0, sumZ = 0;
			FloorGrid.Item middle = null;
			for (FloorGrid.Item it : plan.items)
				if (it.what() == FloorGrid.What.TABLE && plan.roomAt[it.x() * 16 + it.z()] == i) {
					n++;
					sumX += it.x();
					sumZ += it.z();
				}
			for (FloorGrid.Item it : plan.items)
				if (it.what() == FloorGrid.What.TABLE && plan.roomAt[it.x() * 16 + it.z()] == i && (middle == null
						|| off(it, n, sumX, sumZ) < off(middle, n, sumX, sumZ)))
					middle = it;
			if (middle != null && !theirs[i] && chunk.isEmpty(middle.x(), y + 1, middle.z()))
				chunk.setFurniture(middle.x(), y + 1, middle.z(), piece, FurnitureTags.facingFor(piece, FACES[middle.side()]));
		}
	}

	private static int off(FloorGrid.Item it, int n, int sumX, int sumZ) {
		return Math.abs(it.x() * n - sumX) + Math.abs(it.z() * n - sumZ);
	}

	/** Whether a piece hung on a wall leaves the floor before it to be walked. */
	private static boolean thin(Material piece) {
		var shape = piece.getBlockState().getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
				net.minecraft.core.BlockPos.ZERO);
		return shape.isEmpty() || Math.min(shape.bounds().getXsize(), shape.bounds().getZsize()) <= 0.3;
	}

	static boolean place(RealBlocks chunk, int x, int y, int z, Material piece, BlockFace look) {
		if (!chunk.setFurniture(x, y, z, piece, FurnitureTags.facingFor(piece, look)))
			return false;
		if (FurnitureTags.reconnects(piece))
			chunk.reconnect(x, y, z);
		return true;
	}

	static boolean pooled(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace look,
			net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> pool) {
		Material piece = FurnitureTags.pick(pool, odds);
		return piece != null && place(chunk, x, y, z, piece, look);
	}

	private static boolean seatAt(OfficePlan plan, int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16 && plan.piece[x * 16 + z] != null
				&& plan.piece[x * 16 + z].what() == FloorGrid.What.SEAT;
	}

	/** On a desk: a computer before most who sit at one, else now and then what a desk has on it. */
	private static void desktop(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int x, int y, int z,
			BlockFace side, Material computer) {
		if (!chunk.isEmpty(x, y, z))
			return;
		boolean screen = computer != null && odds.playOdds(0.8), thing = odds.playOdds(0.35);
		if (screen)
			chunk.setFurniture(x, y, z, computer, FurnitureTags.facingFor(computer, side));
		else if (thing) {
			// a small plant one time in three, else what a desk at work has on it
			Material piece = odds.playOdds(1.0 / 3) ? null : FurnitureTags.pickForWork(odds);
			if (piece != null)
				chunk.setFurniture(x, y, z, piece, FurnitureTags.facingFor(piece, side));
			else
				chunk.setBlock(x, y, z, DESK_PLANTS[odds.getRandomInt(DESK_PLANTS.length)]);
		}
	}

	private static void cabinet(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace side, double loot) {
		if (pooled(chunk, odds, x, y, z, side, FurnitureTags.CABINET) || pooled(chunk, odds, x, y, z, side, FurnitureTags.DRAWER))
			return;
		if (odds.playOdds(loot))
			chunk.setBlock(x, y, z, Material.BARREL, side);
		else
			books(chunk, odds, x, y, z, side);
	}

	private static void books(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace side) {
		if (!pooled(chunk, odds, x, y, z, side, FurnitureTags.BOOKSHELF))
			chunk.setBlock(x, y, z, Material.BOOKSHELF);
		if (chunk.isEmpty(x, y + 1, z) && FurnitureTags.pick(FurnitureTags.BOOKSHELF, odds) == null)
			chunk.setBlock(x, y + 1, z, Material.BOOKSHELF);
	}

	/** One of a pack's room files in a room of this plan's, its back to the wall across from the door. */
	private static boolean roomFile(CityWorldGenerator generator, RealBlocks chunk, FloorGrid.Room room, int y, int height) {
		boolean meeting = room.use.equals("meeting") || room.use.equals("boardroom");
		List<String> places = switch (room.use) {
		case "washroom" -> List.of("office/washroom");
		case "classroom" -> List.of("civic/classroom");
		case "courtroom" -> List.of("civic/courtroom");
		case "chamber" -> List.of("civic/chamber");
		case "dormitory" -> List.of("civic/dormitory");
		case "cell" -> List.of("civic/cell");
		default -> meeting ? List.of("office/meeting", "office") : List.of("office/private", "office");
		};
		int inX = room.doorX - FACES[room.doorSide].getModX(), inZ = room.doorZ - FACES[room.doorSide].getModZ();
		return RoomFiles.drawNamedRoom(generator, chunk,
				places, OWN, room.x1, room.x2, y,
				room.z1, room.z2, height, List.of(FACES[room.doorSide].getOppositeFace()), chunk.getBlockX(room.x1),
				chunk.getBlockZ(room.z1), (x, z) -> x == inX && z == inZ);
	}

	/** The weight of the plan's own room against a pack's room files. */
	private static final int OWN = 3;
}
