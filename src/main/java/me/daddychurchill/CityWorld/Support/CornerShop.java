package me.daddychurchill.CityWorld.Support;

import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.api.ShopType;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.WorkplaceSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * The ground floor of a house that is a shop (8.2): all of it shop, planned as a store's is ({@link ShopPlan}), with the
 * house's dividing walls taken out or opened up, a shop window to the road, and the home upstairs. The owner,
 * 2026-12-28: "these "corner shops" - are fully "shop" downstairs - sometimes removing dividing walls - and instead
 * upstairs is living space - so if they have an upstairs fit that out as a house." Before, the house was furnished as a
 * house and the shop's racks were put where floor was found, which the seat of a sofa was.
 *
 * <p>The lot gives one of these to {@code StructureOnGroundProvider.generateHouse}, which tells it what it built; what
 * was planned is read from it afterwards. Every choice here goes by the house's place, never the lot's dice.
 */
public final class CornerShop {

	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };

	private final ShopType type;
	/** Which sides of the lot have a road (0 north, 1 south, 2 west, 3 east), and the one the door is on. */
	public final boolean[] road;
	public final int front;
	private final long seed;

	// told by the house as it is built
	/** Where the two pairs of rooms meet: the column and the row of the dividing walls. */
	public int midX, midZ;
	/** The cell the stairs are climbed from, {@code x * 16 + z}, and the attic ladder's; -1 for none. */
	public int foot = -1, ladder = -1;
	/** The cell upstairs the flight comes out on, and the one stepped off to. */
	public int head = -1, off = -1;
	/** The street door. */
	public int doorX, doorZ;
	/** Whether the dividing wall the stairs run along is the one between north and south. */
	public boolean flightAlongX;
	/** The half of the house the entry with its stairs is in. */
	public int entryX, entryZ;

	/** The shop as planned, or null where it could not be; the height of its floor. */
	public ShopPlan plan;
	public int floorAt;
	/** Where the family of the house is put: upstairs if there is one. */
	public int homeX = 5, homeY, homeZ = 5;

	public CornerShop(CityWorldGenerator generator, ShopType type, boolean[] road, int blockX, int blockZ) {
		this.type = type;
		this.road = road;
		this.seed = RoomFiles.mix(generator.getWorldSeed(), 0x636F726E6572L, blockX, blockZ);
		int side = (int) Math.floorMod(seed >>> 7, 4L);
		boolean any = road[0] || road[1] || road[2] || road[3];
		while (any && !road[side])
			side = (side + 1) % 4;
		this.front = side;
	}

	private double unit(int salt) {
		return RoomFiles.unit(RoomFiles.mix(seed, salt));
	}

	/** Whether that outer wall is a shop window from the floor up; the others have none, for the shelves. */
	public boolean glazed(int side) {
		return side == front || road[side];
	}

	/**
	 * Once the house stands: opens the ground floor up, plans the shop on what floor that leaves, and draws it.
	 *
	 * @param rooms the ground floor's rooms by their walls, {x1, x2, z1, z2}: north-west, south-west, north-east,
	 *              south-east
	 * @param y     the ground floor; {@code top}: its ceiling
	 */
	public void fit(CityWorldGenerator generator, RealBlocks chunk, int[][] rooms, int y, int top, Material wall,
			Material interiorDoor) {
		WorkplaceSettings.Shops set = generator.getSettings().interiors.shops();
		floorAt = y;
		openUp(chunk, rooms, y, top, unit(1) < set.cornerOpen(), wall);
		boolean[] clear = new boolean[256], solid = new boolean[256];
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			clear[c] = chunk.isEmpty(x, y, z) && chunk.isEmpty(x, y + 1, z) && !chunk.isEmpty(x, y - 1, z);
			solid[c] = backs(chunk, x, y, z) && backs(chunk, x, y + 1, z);
		}
		int door = (doorX - FACES[front].getModX()) * 16 + doorZ - FACES[front].getModZ();
		int[] kept = { foot, beside(clear, ladder) };
		int cells = 0;
		boolean[] floor = ShopPlan.reached(clear, door);
		for (int c = 0; c < 256; c++)
			cells += floor[c] ? 1 : 0;
		boolean stockRoom = set.stockRoomFrom() > 0 && cells >= set.stockRoomFrom();
		int tills = Math.max(1, Math.min(3, (int) Math.round((double) cells / set.tillEvery())));
		plan = ShopPlan.of(ShopPlan.house(floor, solid, door, front, kept, seed,
				new ShopPlan.Brief(ShopPlan.Use.SHOP, tills, set.aisle(), stockRoom, set.stock(), ShopFloor.fitting(type))), true);
		if (plan == null)
			return;
		for (int c = 0; c < 256; c++)
			if (plan.kind[c] == FloorGrid.WALL)
				chunk.setBlocks(c / 16, y, top, c % 16, wall);
		for (FloorGrid.Room room : plan.rooms)
			chunk.setDoor(room.doorX, y, room.doorZ, interiorDoor,
					room.doorSide >= 2 ? BlockFace.WEST_NORTH_WEST : BlockFace.NORTH_NORTH_WEST);
		ShopFloor.furnish(generator, chunk, plan, y, type);
		light(generator, chunk, top);
		if (homeY == 0) { // one storey: the family is in its shop
			homeX = door / 16;
			homeY = y;
			homeZ = door % 16;
		}
	}

	/** A clear cell next to one that something stands in; -1 without. */
	private static int beside(boolean[] clear, int c) {
		if (c >= 0)
			for (BlockFace way : FACES) {
				int x = c / 16 + way.getModX(), z = c % 16 + way.getModZ();
				if (x >= 0 && x < 16 && z >= 0 && z < 16 && clear[x * 16 + z])
					return x * 16 + z;
			}
		return -1;
	}

	/** Whether a shelf can stand with its back to that block. */
	private static boolean backs(RealBlocks chunk, int x, int y, int z) {
		return chunk.isGlass(x, y, z) || chunk.getActualBlock(x, y, z).getBlockData()
				.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
	}

	/**
	 * Takes the dividing walls out. The one the stairs run along stays for as long as they do. {@code all}: every
	 * other goes; else one pair of rooms is thrown together and between it and the next there is a wide opening on
	 * each side of the middle, so it is still two rooms, and one shop.
	 */
	private void openUp(RealBlocks chunk, int[][] rooms, int y, int top, boolean all, Material wall) {
		boolean keepRow = unit(2) < 0.5; // which of the two walls stays, with openings, where not all go
		for (int half = 0; half < 2; half++) {
			// the wall at midX, its north half and its south half
			int[] a = rooms[half], b = rooms[half + 2];
			boolean flight = foot >= 0 && !flightAlongX && half == entryZ;
			int from = half == 0 ? Math.max(a[2], b[2]) + 1 : midZ + 1, to = half == 0 ? midZ - 1 : Math.min(a[3], b[3]) - 1;
			for (int z = from; z <= to; z++)
				if (!flight && (all || keepRow || wide(z, from, to)))
					chunk.setBlocks(midX, y, top, z, Material.AIR);
			// the wall at midZ, its west half and its east half
			a = rooms[half * 2];
			b = rooms[half * 2 + 1];
			flight = foot >= 0 && flightAlongX && half == entryX;
			from = half == 0 ? Math.max(a[0], b[0]) + 1 : midX + 1;
			to = half == 0 ? midX - 1 : Math.min(a[1], b[1]) - 1;
			for (int x = from; x <= to; x++)
				if (!flight && (all || !keepRow || wide(x, from, to)))
					chunk.setBlocks(x, y, top, midZ, Material.AIR);
		}
		// the post in the middle, when no wall comes to it
		if (all && foot < 0)
			chunk.setBlocks(midX, y, top, midZ, Material.AIR);
	}

	/** The middle two cells of a wall (three of a long one): the way through it. */
	private static boolean wide(int at, int from, int to) {
		int length = to - from + 1, gap = Math.min(length, length >= 5 ? 3 : 2), first = from + (length - gap) / 2;
		return at >= first && at < first + gap;
	}

	/** A pack's strip lights under the ceiling, else lanterns at half the places. */
	private void light(CityWorldGenerator generator, RealBlocks chunk, int top) {
		List<Material> strips = MaterialTags.resolve(MaterialTags.LIGHT_STRIP);
		boolean alongX = (seed & 1) == 0;
		boolean lit = !strips.isEmpty() && unit(3) < generator.getSettings().interiors.lights().strips();
		Material lantern = FurnitureTags.pick(FurnitureTags.HANGING_LIGHT, new Odds(seed));
		for (int c : plan.lights) {
			int x = c / 16, z = c % 16;
			if (lit)
				for (int k = 0; k < 2; k++) {
					int sx = x + (alongX ? k : 0), sz = z + (alongX ? 0 : k);
					if (sx < 16 && sz < 16 && plan.kind[sx * 16 + sz] > FloorGrid.WALL && chunk.isEmpty(sx, top - 1, sz)
							&& chunk.isSturdyBottom(sx, top, sz))
						chunk.setBlockState(sx, top - 1, sz, MaterialTags.mounted(strips.get((int) Math.floorMod(seed >>> 9,
								(long) strips.size())), AttachFace.CEILING, alongX ? net.minecraft.core.Direction.EAST
										: net.minecraft.core.Direction.SOUTH));
				}
			else if (lantern != null && (x / 4 + z / 4) % 2 == 0 && chunk.isEmpty(x, top - 1, z)
					&& chunk.isSturdyBottom(x, top, z))
				chunk.setHangingLantern(x, top - 1, z, lantern);
		}
	}
}
