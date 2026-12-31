package me.daddychurchill.CityWorld.Rooms;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.CellFront;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * A holding cell: iron bars across the front with an iron door in the middle of them, the building's wall down
 * both sides and behind, a bed along the middle. A lever beside the door from 8.2 (Support/CellFront); in a world
 * made before it a cell is opened by whoever brings one (or breaks in).
 */
public class CellRoom extends FilledRoom {

	public CellRoom() {
	}

	@Override
	public void drawFixture(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floor, int x, int y, int z,
			int width, int height, int depth, BlockFace sideWithWall, Material materialWall, Material materialGlass) {
		int x2 = x + width - 1, z2 = z + depth - 1, mx = x + width / 2, mz = z + depth / 2;
		// bars across the front, the door in the middle of them; the building's own wall down both sides, from
		// the front to the back; and behind the bed's head the room's wall, or one of the cell's own where the
		// floor is open there (an upper floor's rooms have no walls between them). They were bars all round, each
		// a post on its own: owner, 2026-11-27, "cell bars don't connect, and it struggles upstairs".
		for (int cx = x; cx <= x2; cx++)
			for (int cz = z; cz <= z2; cz++) {
				boolean front = switch (sideWithWall) {
				case SOUTH -> cz == z;
				case WEST -> cx == x2;
				case EAST -> cx == x;
				default -> cz == z2;
				};
				boolean side = !front && (sideWithWall == BlockFace.WEST || sideWithWall == BlockFace.EAST
						? cz == z || cz == z2 : cx == x || cx == x2);
				if (!chunk.isEmpty(cx, y, cz))
					continue;
				if (front)
					chunk.setBlocks(cx, y, y + height, cz, Material.IRON_BARS);
				else if (side)
					chunk.setBlocks(cx, y, y + height, cz, materialWall);
			}
		// the cell behind the bed's head, outside the room: walled where nothing stands there
		int bx = sideWithWall == BlockFace.WEST ? x - 1 : sideWithWall == BlockFace.EAST ? x2 + 1 : mx;
		int bz = sideWithWall == BlockFace.SOUTH ? z2 + 1 : sideWithWall == BlockFace.NORTH ? z - 1 : mz;
		if (sideWithWall != BlockFace.WEST && sideWithWall != BlockFace.EAST && sideWithWall != BlockFace.SOUTH)
			bz = z - 1; // (any other answer is treated as north, as the switch below does)
		if (bx >= 0 && bx <= 15 && bz >= 0 && bz <= 15 && chunk.isEmpty(bx, y, bz) && chunk.isEmpty(bx, y + 1, bz))
			chunk.setBlocks(bx, y, y + height, bz, materialWall);
		switch (sideWithWall) {
		case SOUTH -> {
			chunk.setBed(mx, y, z2, mx, mz, Material.GRAY_BED);
			door(generator, chunk, mx, y, z, BlockFace.NORTH, height, x, x2, materialWall);
		}
		case WEST -> {
			chunk.setBed(x, y, mz, mx, mz, Material.GRAY_BED);
			door(generator, chunk, x2, y, mz, BlockFace.EAST, height, z, z2, materialWall);
		}
		case EAST -> {
			chunk.setBed(x2, y, mz, mx, mz, Material.GRAY_BED);
			door(generator, chunk, x, y, mz, BlockFace.WEST, height, z, z2, materialWall);
		}
		default -> {
			chunk.setBed(mx, y, z, mx, mz, Material.GRAY_BED);
			door(generator, chunk, mx, y, z2, BlockFace.SOUTH, height, x, x2, materialWall);
		}
		}
	}

	private void door(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z, BlockFace facing, int height, int from,
			int to, Material wall) {
		if (generator.flatWalls) {
			boolean alongZ = facing.getModX() != 0;
			int line = alongZ ? x : z, door = alongZ ? z : x;
			CellFront.draw(chunk, CellFront.kit(generator, RoomFiles.mix(chunk.sectionX, chunk.sectionZ)), alongZ, line, from, to,
					door, facing, y, y + height, k -> chunk.isType(alongZ ? line : k, y, alongZ ? k : line, Material.IRON_BARS));
			if (generator.getSettings().interiors.civic().cellLevers())
				CellFront.lever(chunk, alongZ, line, door, facing, y, wall);
			return;
		}
		chunk.setBlocks(x, y, y + 2, z, Material.AIR);
		chunk.setDoor(x, y, z, Material.of("minecraft:iron_door"), facing);
		// the bars either side of it (and over it) join up: placed in generation they know no neighbour
		chunk.reconnect(x - 4, x + 5, y, y + 6, z - 4, z + 5);
		for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
			joinToDoor(chunk, x + side[0], y, z + side[1], x, z);
	}

	/**
	 * Runs the bars beside a door up to the door. Bars do not join a door of themselves (it is no wall to them), so
	 * they stopped at their own post, half a block short, and left a slit from floor to lintel beside every cell
	 * door (owner, 2026-11-28: "the iron door is on edge of block - the iron fence is in the middle. So they just
	 * leave gaps"). Joined, their end meets the door's block; the door still hangs at its own edge, a step back.
	 */
	public static void joinToDoor(RealBlocks chunk, int x, int y, int z, int doorX, int doorZ) {
		net.minecraft.core.Direction toward = net.minecraft.core.Direction.getNearest((float) (doorX - x), 0F, (float) (doorZ - z));
		var joined = net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(toward);
		for (int h = 0; h < 2; h++) {
			var cell = chunk.getActualBlock(x, y + h, z);
			var state = cell.getBlockData();
			if (state.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock && state.hasProperty(joined))
				cell.setBlockData(state.setValue(joined, true), false);
		}
	}
}
