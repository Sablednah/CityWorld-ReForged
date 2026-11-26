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
		for (int cx = x; cx <= x2; cx++)
			for (int cz = z; cz <= z2; cz++) {
				boolean edge = cx == x || cx == x2 || cz == z || cz == z2;
				boolean atWall = switch (sideWithWall) {
				case SOUTH -> cz == z2;
				case WEST -> cx == x;
				case EAST -> cx == x2;
				default -> cz == z;
				};
				if (edge && !(atWall && cx == mx) && !(atWall && cz == mz) && chunk.isEmpty(cx, y, cz))
					chunk.setBlocks(cx, y, y + height, cz, Material.IRON_BARS);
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
	}
}
