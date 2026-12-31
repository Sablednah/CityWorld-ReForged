package me.daddychurchill.CityWorld.Plats;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.FlatPlan;
import me.daddychurchill.CityWorld.Support.FloorGrid;
import me.daddychurchill.CityWorld.Support.Furniture;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.OfficeFitter;
import me.daddychurchill.CityWorld.Support.CellFront;
import me.daddychurchill.CityWorld.Support.CivicPlan;
import me.daddychurchill.CityWorld.Support.DepotFitter;
import me.daddychurchill.CityWorld.Support.OfficePlan;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.ShopFloor;
import me.daddychurchill.CityWorld.Support.ShopPlan;
import me.daddychurchill.CityWorld.Support.Surroundings;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.WorkplaceSettings;

/**
 * An office's and a shop's floors, from the building to the plan and back (8.2): what a chunk of a floor is told to
 * {@link OfficePlan} or {@link ShopPlan}, and the plan's walls and doors drawn before its furniture. The lot asks for
 * a plan in {@link FinishedBuildingLot#planWork} and hands it back here to be drawn.
 */
public final class WorkFloors {

	private WorkFloors() {
	}

	/**
	 * One floor of one chunk as the lot is about to draw it. {@code well}: where the building's flights are,
	 * {@code NONE} without any; {@code stairs}: the same, when one leaves this floor upward; {@code arriving}: one
	 * comes up to it. {@code atria}: the corners cut away ({east, south}). {@code rounded}: the building's corners are, and with them its
	 * street doors stand elsewhere ({@code drawExteriorDoors}).
	 */
	public record Site(int floor, int floors, int floorAt, int floorHeight, int insetNS, int insetWE,
			BuildingLot.StairWell well, BuildingLot.StairWell stairs, boolean arriving, Surroundings heights,
			List<int[]> atria, boolean rounded) {
	}

	private record Frame(int x1, int x2, int z1, int z2, boolean[] open, boolean[] solid, boolean[] block,
			boolean[] hall, int[] entrances, int cells, boolean own) {
	}

	/**
	 * The floor inside the outer walls, less what is not to be planned on: out of doors, what stands there already,
	 * the flights with the walls round them, an atrium. The claims are made over: the plan says what is kept.
	 */
	private static Frame frame(FinishedBuildingLot lot, RealBlocks chunk, Site s) {
		boolean n = s.heights.toNorth(), so = s.heights.toSouth(), w = s.heights.toWest(), e = s.heights.toEast();
		int x1 = w ? 0 : s.insetWE + 1, x2 = 15 - (e ? 0 : s.insetWE + 1), z1 = n ? 0 : s.insetNS + 1,
				z2 = 15 - (so ? 0 : s.insetNS + 1);
		boolean[] solid = new boolean[256], block = new boolean[256], hall = new boolean[256];
		int[] mouth = s.well == BuildingLot.StairWell.NONE ? null
				: lot.stairMouth(chunk, lot.aboveFloorHeight, s.well, s.arriving);
		if (mouth != null)
			stairs(mouth[0], mouth[1], mouth[2], solid, block, hall);
		else if (s.well != BuildingLot.StairWell.NONE) {
			// flights that are not one over the other: every one of them, with floor kept all round
			lot.claimStairs(chunk, lot.aboveFloorHeight, s.stairs, s.arriving);
			for (int c = 0; c < 256; c++)
				hall[c] = lot.isStairClaimed(c / 16, c % 16);
			lot.stairCore(chunk, lot.aboveFloorHeight, s.stairs, s.arriving, solid);
		}
		// (not claimOpenSky: every cell inside the outer walls is indoors, and a skylight over a top floor is no sky.
		// Its middle was kept bare for one, and the four corners round it were cut off and built solid)
		lot.claimStairs(chunk, lot.aboveFloorHeight, BuildingLot.StairWell.NONE);
		boolean own = lot.ownFlights(solid, hall);
		boolean[] corner = innerCorners(s);
		int[] piece = pieces(chunk, s);
		int cells = 0;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				int c = x * 16 + z;
				if (corner[c] || piece[c] == STREET || piece[c] > FLOOR)
					solid[c] = true;
				if ((corner[c] || !solid[c]) && (!chunk.isEmpty(x, s.floorAt, z) || !chunk.isEmpty(x, s.floorAt + 1, z)))
					solid[c] = block[c] = true;
				for (int[] at : s.atria)
					if ((at[0] == 1 ? x >= 11 : x <= 4) && (at[1] == 1 ? z >= 11 : z <= 4))
						solid[c] = true;
				if (!solid[c] && x >= x1 && x <= x2 && z >= z1 && z <= z2)
					cells++;
			}
		// the cell inside each street door that will be cut (doExteriorDoor: west and east in a chunk of even x,
		// north and south in one of odd x), the middle of its three cells; a building with rounded corners has them
		// at its corners only, hard by the next chunk
		boolean doorsWE = lot.getChunkX() % 2 == 0;
		int[] entrances = s.floor != 0 ? new int[0]
				: s.rounded ? roundedDoors(doorsWE, x1, x2, z1, z2, n, so, w, e)
						: new int[] { n || doorsWE ? -1 : 6 * 16 + z1, so || doorsWE ? -1 : 9 * 16 + z2,
								w || !doorsWE ? -1 : x1 * 16 + 9, e || !doorsWE ? -1 : x2 * 16 + 6 };
		for (int k = 0; k < entrances.length; k++)
			if (entrances[k] >= 0 && piece[entrances[k]] > FLOOR)
				entrances[k] = insideOf(chunk, s, piece, piece[entrances[k]]);
		// a corner bay's own door: the cell inside it is walked
		for (int c = 0; c < 256; c++)
			if (piece[c] == FLOOR && besideDoor(chunk, s, c))
				hall[c] = true;
		return new Frame(x1, x2, z1, z2, new boolean[] { n, so, w, e }, solid, block, hall, entrances, cells, own);
	}

	/** The street doors of a building with rounded corners (north, south, west, east): at its corners, by the next chunk. */
	static int[] roundedDoors(boolean doorsWE, int x1, int x2, int z1, int z2, boolean n, boolean so, boolean w, boolean e) {
		return new int[] { !(e && so) || doorsWE ? -1 : 14 * 16 + z1, !(w && n) || doorsWE ? -1 : 16 + z2,
				!(e && n) || !doorsWE ? -1 : x1 * 16 + 1, !(w && so) || !doorsWE ? -1 : x2 * 16 + 14 };
	}

	/** The one-ended stairwell: four cells by four, walls on three sides of the flight, its mouth two cells wide. */
	private static void stairs(int cornerX, int cornerZ, int mouth, boolean[] solid, boolean[] block, boolean[] hall) {
		for (int a = 0; a <= 3; a++)
			for (int b = -4; b <= 1; b++) { // b: cells out from the mouth, a: across it
				int x = mouth == 0 || mouth == 1 ? cornerX + a : mouth == 2 ? cornerX - 1 - b : cornerX + 4 + b;
				int z = mouth == 0 ? cornerZ - 1 - b : mouth == 1 ? cornerZ + 4 + b : cornerZ + a;
				if (x < 0 || x > 15 || z < 0 || z > 15)
					continue;
				int c = x * 16 + z;
				if (b < 0) {
					solid[c] = true;
					block[c] = a == 0 || a == 3 || b == -4;
				} else if (a == 1 || a == 2)
					hall[c] = true;
			}
	}

	private static double unit(CityWorldGenerator generator, long salt, long... parts) {
		long[] all = new long[parts.length + 1];
		all[0] = salt;
		System.arraycopy(parts, 0, all, 1, parts.length);
		return RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), all));
	}

	private static long seed(CityWorldGenerator generator, RealBlocks chunk, long salt, int floor) {
		return RoomFiles.mix(generator.getWorldSeed(), salt, chunk.getBlockX(0), floor, chunk.getBlockZ(0));
	}

	/**
	 * Whether an office's chunk has a lobby on the ground: the building's first, and any with a street door. Never in
	 * a building of one storey, which would be all lobby and no office.
	 */
	public static boolean lobby(FinishedBuildingLot lot, WorkplaceSettings.Offices set, int floor, Surroundings heights) {
		if (floor != 0 || !set.lobbies() || lot.height == 1)
			return false;
		boolean n = heights.toNorth(), s = heights.toSouth(), w = heights.toWest(), e = heights.toEast();
		return !n && !w || (lot.getChunkX() % 2 == 0 ? !w || !e : !n || !s);
	}

	/** A lobby of an office has no letter boxes: somewhere to sit there too. */
	static void officeLobby(FinishedBuildingLot lot, RealBlocks chunk, FlatPlan plan, Site s) {
		for (FlatPlan.Room room : plan.rooms)
			if (room.zones != null)
				for (FlatPlan.Room zone : room.zones)
					if (zone.role == FlatPlan.Role.MAIL)
						zone.role = FlatPlan.Role.LOUNGE;
		boolean[] corner = innerCorners(s);
		int[] piece = pieces(chunk, s);
		for (int c = 0; c < 256; c++)
			if (piece[c] == FLOOR && besideDoor(chunk, s, c))
				lot.keepCellClear(c / 16, c % 16);
			else if (corner[c] || piece[c] == STREET || piece[c] > FLOOR) {
				plan.kind[c] = FlatPlan.OUT; // else a way through it is cut in the wall at the corner of an L
				plan.way[c] = false;
				lot.claimRect(c / 16, c % 16, c / 16, c % 16);
				lot.keepCellClear(c / 16, c % 16);
			}
	}

	private static final int STANDS = 0, STREET = 1, FLOOR = 2;

	/**
	 * A storey before anything is drawn in it, in pieces: {@link #STANDS} where something does, {@link #STREET} for the
	 * street side of a corner the walls cut across, {@link #FLOOR} for the floor, and 3 and up for what is walled off
	 * from it (a balcony in a corner bay). The open air is let in from outside the walls' lines and stopped by whatever
	 * stands; where the walls have holes it runs all over, and then nothing is taken for the street.
	 */
	private static int[] pieces(RealBlocks chunk, Site s) {
		boolean n = s.heights.toNorth(), so = s.heights.toSouth(), w = s.heights.toWest(), e = s.heights.toEast();
		int x1 = w ? 0 : s.insetWE + 1, x2 = 15 - (e ? 0 : s.insetWE + 1), z1 = n ? 0 : s.insetNS + 1,
				z2 = 15 - (so ? 0 : s.insetNS + 1);
		int[] piece = new int[256];
		boolean[] clear = new boolean[256], air = new boolean[256];
		int within = 0;
		for (int c = 0; c < 256; c++)
			clear[c] = clear(chunk, s.floorAt, c / 16, c % 16);
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if ((x < x1 || x > x2 || z < z1 || z > z2) && clear[c] && !air[c])
				spread(c, clear, air);
		}
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++)
				within += air[x * 16 + z] ? 1 : 0;
		boolean leaks = within * 3 > (x2 - x1 + 1) * (z2 - z1 + 1);
		int next = FLOOR + 1, most = 0, largest = -1;
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if (x < x1 || x > x2 || z < z1 || z > z2 || air[c] && !leaks)
				piece[c] = clear[c] ? STREET : STANDS;
			else if (clear[c] && piece[c] == STANDS) {
				boolean[] got = new boolean[256];
				spread(c, clear, got);
				int cells = 0;
				for (int k = 0; k < 256; k++)
					if (got[k] && k / 16 >= x1 && k / 16 <= x2 && k % 16 >= z1 && k % 16 <= z2) {
						piece[k] = next;
						cells++;
					}
				if (cells > most) {
					most = cells;
					largest = next;
				}
				next++;
			}
		}
		for (int c = 0; c < 256; c++)
			if (piece[c] == largest)
				piece[c] = FLOOR;
		return piece;
	}

	/**
	 * The cells inside a storey's outer lines that are no floor all the same: a rounded corner, wall and street and the
	 * balcony cut off by it, and the corner of an L. The cells inside a door that already stands (a bay's) are kept clear.
	 */
	static boolean[] outside(FinishedBuildingLot lot, RealBlocks chunk, Site s) {
		boolean[] out = innerCorners(s);
		int[] piece = pieces(chunk, s);
		for (int c = 0; c < 256; c++)
			if (piece[c] != FLOOR)
				out[c] = true;
		return out;
	}

	private static void spread(int from, boolean[] clear, boolean[] into) {
		int[] stack = new int[256];
		int n = 0;
		stack[n++] = from;
		into[from] = true;
		while (n > 0) {
			int c = stack[--n];
			for (BlockFace side : SIDES) {
				int x = c / 16 + side.getModX(), z = c % 16 + side.getModZ();
				if (x >= 0 && x < 16 && z >= 0 && z < 16 && clear[x * 16 + z] && !into[x * 16 + z]) {
					into[x * 16 + z] = true;
					stack[n++] = x * 16 + z;
				}
			}
		}
	}

	/** Whether a door already stands beside this cell. */
	private static boolean besideDoor(RealBlocks chunk, Site s, int c) {
		for (BlockFace side : SIDES) {
			int x = c / 16 + side.getModX(), z = c % 16 + side.getModZ();
			if (x >= 0 && x < 16 && z >= 0 && z < 16 && chunk.getActualBlock(x, s.floorAt, z).getBlockData()
					.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				return true;
		}
		return false;
	}

	/** The cell of floor inside the door of a corner bay that the street door opens into; -1 where it has none. */
	private static int insideOf(RealBlocks chunk, Site s, int[] piece, int bay) {
		for (int c = 0; c < 256; c++) {
			if (piece[c] != FLOOR || !besideDoor(chunk, s, c))
				continue;
			for (BlockFace side : SIDES) {
				int x = c / 16 + 2 * side.getModX(), z = c % 16 + 2 * side.getModZ();
				if (x >= 0 && x < 16 && z >= 0 && z < 16 && piece[x * 16 + z] == bay)
					return c;
			}
		}
		return -1;
	}

	private static boolean clear(RealBlocks chunk, int y, int x, int z) {
		return chunk.isEmpty(x, y, z) && chunk.isEmpty(x, y + 1, z);
	}

	/** The outer wall, and the street behind it, at each corner of an L: past both sides of it the building goes on. */
	private static boolean[] innerCorners(Site s) {
		return FlatPlan.innerCorners(s.insetWE, s.insetNS, s.heights.toNorth(), s.heights.toSouth(), s.heights.toWest(),
				s.heights.toEast(), s.heights.toNorthWest(), s.heights.toNorthEast(), s.heights.toSouthWest(),
				s.heights.toSouthEast());
	}

	/**
	 * After a lobby is furnished, before the sweep that dresses it: a way is kept to each seat from the way in (a crate
	 * with a candle on it shut one in, 2026-12-28), and a rug that ran out over the corner of an L is taken in.
	 */
	static void lobbyDrawn(FinishedBuildingLot lot, RealBlocks chunk, FlatPlan plan, Site s) {
		int y = s.floorAt;
		boolean[] corner = innerCorners(s);
		for (int c = 0; c < 256; c++)
			if (corner[c] && chunk.getActualBlock(c / 16, y, c % 16).getBlockData()
					.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)
				chunk.clearBlock(c / 16, y, c % 16);
		int[] from = walked(chunk, plan, s);
		for (int c = 0; c < 256; c++) {
			var state = chunk.getActualBlock(c / 16, y, c % 16).getBlockData();
			if (!(state.getBlock() instanceof net.minecraft.world.level.block.StairBlock)
					&& !state.is(FurnitureTags.CHAIR) && !state.is(FurnitureTags.SOFA))
				continue;
			int[] best = null;
			for (BlockFace side : SIDES) {
				int x = c / 16 + side.getModX(), z = c % 16 + side.getModZ();
				if (x < 0 || x > 15 || z < 0 || z > 15 || from[x * 16 + z] == UNSEEN)
					continue;
				int[] way = new int[256];
				int n = 0;
				for (int at = x * 16 + z; at >= 0; at = from[at])
					way[n++] = at;
				if (best == null || n < best.length)
					best = java.util.Arrays.copyOf(way, n);
			}
			if (best != null)
				for (int at : best)
					lot.keepCellClear(at / 16, at % 16);
		}
	}

	/** After the sweep: a cell or two of a lobby's floor that its clutter shut in have a plant stood on them. */
	static void lobbyDressed(FinishedBuildingLot lot, RealBlocks chunk, FlatPlan plan, Site s) {
		int y = s.floorAt;
		// a lantern hung under another is at head height
		for (int c = 0; c < 256; c++) {
			var over = chunk.getActualBlock(c / 16, y + 1, c % 16).getBlockData();
			if (over.getBlock() instanceof net.minecraft.world.level.block.LanternBlock
					&& over.getValue(net.minecraft.world.level.block.LanternBlock.HANGING))
				chunk.clearBlock(c / 16, y + 1, c % 16);
		}
		int[] from = walked(chunk, plan, s);
		lot.withForkedDice(() -> {
			for (int c = 0; c < 256; c++)
				if (from[c] == UNSEEN && plan.kind[c] >= FlatPlan.HALL && !lot.isKeptClear(c / 16, c % 16)
						&& clear(chunk, y, c / 16, c % 16) && !chunk.isEmpty(c / 16, y - 1, c % 16))
					Furniture.pottedPlant(chunk, lot.chunkOdds, c / 16, y, c % 16);
		});
	}

	private static final int UNSEEN = -2;

	/**
	 * A walk over a lobby as it stands, from its hall, its ways and the edges the building goes on past: for each cell
	 * the one it was come to from, -1 where the walk began, {@link #UNSEEN} where it never came.
	 */
	private static int[] walked(RealBlocks chunk, FlatPlan plan, Site s) {
		int[] from = new int[256], queue = new int[256];
		java.util.Arrays.fill(from, UNSEEN);
		int n = 0;
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if ((plan.kind[c] == FlatPlan.HALL || plan.way[c] || x == 0 && s.heights.toWest() || x == 15 && s.heights.toEast()
					|| z == 0 && s.heights.toNorth() || z == 15 && s.heights.toSouth()) && walkable(chunk, s.floorAt, x, z)) {
				from[c] = -1;
				queue[n++] = c;
			}
		}
		for (int i = 0; i < n; i++)
			for (BlockFace side : SIDES) {
				int x = queue[i] / 16 + side.getModX(), z = queue[i] % 16 + side.getModZ();
				if (x >= 0 && x < 16 && z >= 0 && z < 16 && from[x * 16 + z] == UNSEEN && walkable(chunk, s.floorAt, x, z)) {
					from[x * 16 + z] = queue[i];
					queue[n++] = x * 16 + z;
				}
			}
		return from;
	}

	private static boolean walkable(RealBlocks chunk, int y, int x, int z) {
		for (int dy = 0; dy < 2; dy++) {
			var state = chunk.getActualBlock(x, y + dy, z).getBlockData();
			var shape = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
					net.minecraft.core.BlockPos.ZERO);
			if (!shape.isEmpty() && (dy > 0 || shape.max(net.minecraft.core.Direction.Axis.Y) > 0.2)
					&& !(state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock))
				return false;
		}
		return true;
	}

	private static final BlockFace[] SIDES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };


	/**
	 * A floor of an office. What the whole floor is (cubicles or free desks) comes from the building's key, which its
	 * chunks share; how much of a chunk is private offices rises with the floor. {@code rooms}: a building of
	 * offices rather than of cubicles.
	 */
	public static FloorGrid office(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s,
			WorkplaceSettings.Offices set, boolean cubiclesOnly, boolean rooms) {
		Frame f = frame(lot, chunk, s);
		int top = Math.max(1, s.floors - 1);
		double up = Math.min(1.0, (double) s.floor / top);
		boolean executive = set.executiveFrom() > 0 && s.floors >= set.executiveFrom() && s.floor == s.floors - 1;
		boolean cubicles = set.cubicles() > 0
				&& (cubiclesOnly || unit(generator, 0x637562L, lot.getConnectedKey(), s.floor) < set.cubicles());
		double share = set.privateShare() + (set.topPrivateShare() - set.privateShare()) * up;
		if (rooms)
			share *= 1.5;
		if (executive)
			share = Math.max(share, 0.7);
		int bx = chunk.getBlockX(0), bz = chunk.getBlockZ(0);
		double meet = set.meetingRooms() + unit(generator, 0x6D656574L, bx, s.floor, bz);
		boolean tea = unit(generator, 0x746561L, bx, s.floor, bz) < set.teaCorners();
		boolean first = !s.heights.toNorth() && !s.heights.toWest();
		int filing = (int) (set.filingCabinets() + unit(generator, 0x66696C65L, bx, s.floor, bz));
		// a floor has one washroom, in the building's first chunk; the bosses' a smaller one
		int stalls = !first ? 0 : executive ? Math.min(2, set.stalls()) : set.stalls();
		return OfficePlan.of(new OfficePlan.Shape(f.x1, f.x2, f.z1, f.z2, f.open, f.solid, f.block, f.hall,
				f.entrances, seed(generator, chunk, 0x6F666669L, s.floor),
				new OfficePlan.Brief(cubicles, executive, Math.min(0.9, share), executive ? 6 : 4 + (int) Math.round(up),
						executive && set.meetingRooms() > 0 ? 1 : (int) Math.floor(meet), tea, set.aisle(), first, filing,
						stalls, RoomFiles.mix(generator.getWorldSeed(), 0x77617368L, bx, bz))));
	}

	/**
	 * A floor of a civic building. Its entrance hall is the chunk its stairs are in, or in a building of one storey the
	 * first; the washroom is there too, and the large rooms are in the others.
	 */
	public static FloorGrid civic(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s,
			CivicPlan.Use use) {
		WorkplaceSettings.Civic set = generator.getSettings().interiors.civic();
		WorkplaceSettings.Offices offices = generator.getSettings().interiors.offices();
		Frame f = frame(lot, chunk, s);
		int bx = chunk.getBlockX(0), bz = chunk.getBlockZ(0);
		boolean first = !s.heights.toNorth() && !s.heights.toWest();
		boolean entrance = s.well != BuildingLot.StairWell.NONE || f.own || s.floors == 1 && first;
		// (a building whose parts are of several heights has stairs in more than one: the desk and the washroom are by the first)
		boolean one = entrance && !lot.stairsBefore;
		double meet = offices.meetingRooms() + unit(generator, 0x6D656574L, bx, s.floor, bz);
		boolean tea = unit(generator, 0x746561L, bx, s.floor, bz) < offices.teaCorners();
		int filing = use == CivicPlan.Use.LIBRARY ? 0
				: (int) (offices.filingCabinets() + unit(generator, 0x66696C65L, bx, s.floor, bz));
		return CivicPlan.of(new OfficePlan.Shape(f.x1, f.x2, f.z1, f.z2, f.open, f.solid, f.block, f.hall, f.entrances,
				seed(generator, chunk, 0x6369766963L, s.floor),
				new OfficePlan.Brief(false, false, Math.min(0.9, offices.topPrivateShare()), 4, (int) Math.floor(meet), tea,
						offices.aisle(), one && s.floor == 0, filing, one ? set.stalls() : 0,
						RoomFiles.mix(generator.getWorldSeed(), 0x77617368L, bx, bz))),
				new CivicPlan.Civic(use, entrance, one, s.floor == 0, s.floor == s.floors - 1, set.largeRooms(), set.stackAisle(),
						set.reading(), false));
	}

	/** A floor of a warehouse: racks, a loading bay inside its street doors, and in the first chunk an office. */
	public static FloorGrid depot(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s) {
		return depot(generator, lot, chunk, s, false);
	}

	/** {@code walled}: it is the back of a store, with a wall and a way through to the shops beside it. */
	public static FloorGrid depot(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s,
			boolean walled) {
		WorkplaceSettings.Warehouses set = generator.getSettings().interiors.warehouses();
		Frame f = frame(lot, chunk, s);
		return CivicPlan.of(new OfficePlan.Shape(f.x1, f.x2, f.z1, f.z2, f.open, f.solid, f.block, f.hall, f.entrances,
				seed(generator, chunk, 0x6465706F74L, s.floor),
				new OfficePlan.Brief(false, false, 1, 0, 0, false, 1, false, 0, 0, 0L)),
				new CivicPlan.Civic(CivicPlan.Use.DEPOT, !s.heights.toNorth() && !s.heights.toWest(), false, s.floor == 0,
						s.floor == s.floors - 1, 0, set.aisle(), 0, walled));
	}

	/** The store of a factory: racks as in a warehouse, with no office; {@code yard}: in the open, so nothing but pallets. */
	public static FloorGrid store(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s, boolean yard) {
		Frame f = frame(lot, chunk, s);
		return CivicPlan.of(new OfficePlan.Shape(f.x1, f.x2, f.z1, f.z2, f.open, f.solid, f.block, f.hall, f.entrances,
				seed(generator, chunk, 0x73746F7265L, s.floor),
				new OfficePlan.Brief(false, false, 1, 0, 0, false, 1, false, 0, 0, 0L)),
				new CivicPlan.Civic(yard ? CivicPlan.Use.YARD : CivicPlan.Use.DEPOT, false, false, true, true, 0,
						generator.getSettings().interiors.warehouses().aisle(), 0, false));
	}

	/** A floor of a store: the shop itself, or above it another sales floor or its store. */
	public static FloorGrid shop(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, Site s,
			WorkplaceSettings.Shops set, ShopPlan.Use use, boolean fitting) {
		Frame f = frame(lot, chunk, s);
		boolean shop = use == ShopPlan.Use.SHOP;
		int tills = Math.max(1, Math.min(3, (int) Math.round((double) f.cells / set.tillEvery())));
		int stock = shop ? set.stock()
				: (int) (set.upperStock() + unit(generator, 0x73746F636BL, chunk.getBlockX(0), s.floor, chunk.getBlockZ(0)));
		boolean stockRoom = shop && set.stockRoomFrom() > 0 && f.cells >= set.stockRoomFrom();
		return ShopPlan.of(new ShopPlan.Shape(f.x1, f.x2, f.z1, f.z2, f.open, f.solid, f.block, f.hall, f.entrances,
				shop && set.partyWalls(), seed(generator, chunk, 0x73686F70L, s.floor),
				new ShopPlan.Brief(use, shop ? tills : 0, set.aisle(), stockRoom, stock, fitting)));
	}

	/** Where the lights hang over a planned floor: its own places, and one in the middle of each room. */
	public static int[][] lights(FloorGrid plan) {
		List<Integer> open = plan instanceof OfficePlan office ? office.lights : ((ShopPlan) plan).lights;
		boolean strips = !MaterialTags.resolve(MaterialTags.LIGHT_STRIP).isEmpty();
		List<int[]> at = new ArrayList<>();
		for (int c : open) // a pack's strips are laid close; lanterns at half the places
			if (strips || (c / 16 / 4 + c % 16 / 4) % 2 == 0)
				at.add(new int[] { c / 16, c % 16 });
		for (FloorGrid.Room room : plan.rooms)
			at.add(new int[] { plan.lampAt(room) / 16, plan.lampAt(room) % 16 });
		return at.toArray(new int[0][]);
	}

	/** The plan's walls and doors, then what stands on the floor. */
	public static void draw(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, FloorGrid plan, Site s,
			Material wall, Material door) {
		int y1 = s.floorAt, y2 = y1 + s.floorHeight;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				byte kind = plan.kind[x * 16 + z];
				if (kind == FloorGrid.WALL)
					chunk.setBlocks(x, y1, y2, z, wall);
				else if (kind == FloorGrid.HALL) {
					lot.keepCellClear(x, z);
					if (plan.opening(x, z))
						chunk.setBlocks(x, y1 + 2, y2, z, wall); // a lintel over the way through to the next shop
				}
			}
		for (FloorGrid.Room room : plan.rooms) {
			boolean alongZ = room.doorSide >= 2;
			lot.keepDoorwayClear(room.doorX, room.doorZ, alongZ);
			if (room.use.equals("cell"))
				cell(generator, chunk, plan, room, y1, y2, wall, lot.getConnectedKey());
			else
				chunk.setDoor(room.doorX, y1, room.doorZ, door, alongZ ? BlockFace.WEST_NORTH_WEST : BlockFace.NORTH_NORTH_WEST);
		}
		if (!generator.getSettings().includeBuildingInteriors)
			return;
		for (FloorGrid.Room room : plan.rooms)
			if (room.use.equals("washroom")) // (a room's own numbers are its floor's)
				me.daddychurchill.CityWorld.Support.FrostedGlass.frost(generator, chunk, room.x1 - 1, room.x2 + 1, y1,
						room.z1 - 1, room.z2 + 1, s.floorHeight, lot.getConnectedKey());
		if (plan instanceof OfficePlan office)
			OfficeFitter.furnish(generator, chunk, office, y1, s.floorHeight, lot.getConnectedKey(), door,
					generator.getSettings().interiors.offices());
		if (plan instanceof CivicPlan depot && (depot.civic.use() == CivicPlan.Use.DEPOT || depot.civic.use() == CivicPlan.Use.YARD))
			DepotFitter.furnish(generator, chunk, depot, y1, s.floorHeight, lot.stored(),
					generator.getSettings().interiors.warehouses());
		else if (plan instanceof ShopPlan shop)
			ShopFloor.furnish(generator, chunk, shop, y1, lot.getShopType());
	}

	/** The front of a cell: bars from the floor to the ceiling, a door in them, and a lever beside it. */
	private static void cell(CityWorldGenerator generator, RealBlocks chunk, FloorGrid plan, FloorGrid.Room room, int y1, int y2,
			Material wall, long building) {
		boolean alongZ = room.doorSide >= 2;
		int line = alongZ ? room.doorX : room.doorZ, door = alongZ ? room.doorZ : room.doorX;
		BlockFace out = new BlockFace[] { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST }[room.doorSide];
		CellFront.draw(chunk, CellFront.kit(generator, building), alongZ, line, alongZ ? room.z1 : room.x1, alongZ ? room.z2 : room.x2,
				door, out, y1, y2, k -> plan.kind[alongZ ? line * 16 + k : k * 16 + line] == FloorGrid.WALL);
		if (generator.getSettings().interiors.civic().cellLevers())
			CellFront.lever(chunk, alongZ, line, door, out, y1, wall);
	}

	/** After the stairs, the doors and the lights: what hangs on the walls, and curtains where a pack has them. */
	static void dress(CityWorldGenerator generator, FinishedBuildingLot lot, RealBlocks chunk, FloorGrid plan, Site s) {
		if (!generator.getSettings().includeBuildingInteriors)
			return;
		int y = s.floorAt;
		boolean[] never = new boolean[256];
		for (int c = 0; c < 256; c++)
			never[c] = plan.kind[c] < FloorGrid.HALL || c / 16 > 0 && screen(plan, c - 16) || c / 16 < 15 && screen(plan, c + 16)
					|| c % 16 > 0 && screen(plan, c - 1) || c % 16 < 15 && screen(plan, c + 1);
		lot.withForkedDice(() -> Furniture.keepingClear((x, z) -> x < 0 || x > 15 || z < 0 || z > 15 || never[x * 16 + z], () -> {
			for (FloorGrid.Room room : plan.rooms)
				if (!room.use.equals("washroom") && FinishedBuildingLot.clutters(generator, chunk, room.x1, y, room.z1))
					Furniture.wallDecor(generator, chunk, lot.chunkOdds, room.x1 - 1, room.x2 + 1, y, room.z1 - 1, room.z2 + 1);
			for (int i = 0; i < 2; i++)
				if (FinishedBuildingLot.clutters(generator, chunk, i, y, 7))
					Furniture.wallDecor(generator, chunk, lot.chunkOdds, 0, 15, y, 0, 15);
			Furniture.curtains(chunk, lot.chunkOdds, 0, 15, y, 0, 15);
		}));
	}

	private static boolean screen(FloorGrid plan, int c) {
		return plan.piece[c] != null && plan.piece[c].what() == FloorGrid.What.PARTITION;
	}
}
