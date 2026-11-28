package me.daddychurchill.CityWorld.Rooms;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * A holding cell: iron bars on the three open sides of the room with an iron door in the front, a bed along the
 * middle. The door has no lever of its own: a cell is opened by whoever brings one (or breaks in).
 */
public class CellRoom extends FilledRoom {

	public CellRoom() {
	}

	@Override
	public void drawFixture(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floor, int x, int y, int z,
			int width, int height, int depth, BlockFace sideWithWall, Material materialWall, Material materialGlass) {
		int x2 = x + width - 1, z2 = z + depth - 1, mx = x + width / 2, mz = z + depth / 2;
		// bars across the front, the door in the middle of them; the building's own wall between one cell and the
		// next; nothing along the back, which is the room's wall. (They were bars all round, each a post on its
		// own: owner, 2026-11-27, "cell bars don't connect, and it struggles upstairs".)
		for (int cx = x; cx <= x2; cx++)
			for (int cz = z; cz <= z2; cz++) {
				boolean atWall = switch (sideWithWall) {
				case SOUTH -> cz == z2;
				case WEST -> cx == x;
				case EAST -> cx == x2;
				default -> cz == z;
				};
				boolean front = switch (sideWithWall) {
				case SOUTH -> cz == z;
				case WEST -> cx == x2;
				case EAST -> cx == x;
				default -> cz == z2;
				};
				boolean side = !front && !atWall && (sideWithWall == BlockFace.WEST || sideWithWall == BlockFace.EAST
						? cz == z || cz == z2 : cx == x || cx == x2);
				if (!chunk.isEmpty(cx, y, cz))
					continue;
				if (front)
					chunk.setBlocks(cx, y, y + height, cz, Material.IRON_BARS);
				else if (side)
					chunk.setBlocks(cx, y, y + height, cz, materialWall);
			}
		switch (sideWithWall) {
		case SOUTH -> {
			chunk.setBed(mx, y, z2, mx, mz, Material.GRAY_BED);
			door(chunk, mx, y, z, BlockFace.NORTH);
		}
		case WEST -> {
			chunk.setBed(x, y, mz, mx, mz, Material.GRAY_BED);
			door(chunk, x2, y, mz, BlockFace.EAST);
		}
		case EAST -> {
			chunk.setBed(x2, y, mz, mx, mz, Material.GRAY_BED);
			door(chunk, x, y, mz, BlockFace.WEST);
		}
		default -> {
			chunk.setBed(mx, y, z, mx, mz, Material.GRAY_BED);
			door(chunk, mx, y, z2, BlockFace.SOUTH);
		}
		}
	}

	private void door(RealBlocks chunk, int x, int y, int z, BlockFace facing) {
		chunk.setBlocks(x, y, y + 2, z, Material.AIR);
		chunk.setDoor(x, y, z, Material.of("minecraft:iron_door"), facing);
		// the bars either side of it (and over it) join up: placed in generation they know no neighbour
		chunk.reconnect(x - 4, x + 5, y, y + 6, z - 4, z + 5);
	}
}
