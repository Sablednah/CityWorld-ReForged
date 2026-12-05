package me.daddychurchill.CityWorld.Rooms;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/** A row of lockers against the wall: barrels two high with a chest among them, for a station's kit. */
public class LockerRoom extends FilledRoom {

	public LockerRoom() {
	}

	@Override
	public void drawFixture(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floor, int x, int y, int z,
			int width, int height, int depth, BlockFace sideWithWall, Material materialWall, Material materialGlass) {
		boolean alongX = sideWithWall == BlockFace.NORTH || sideWithWall == BlockFace.SOUTH;
		BlockFace out = sideWithWall.getOppositeFace();
		int n = alongX ? width : depth;
		int chest = odds.getRandomInt(n);
		for (int i = 0; i < n; i++) {
			int cx = alongX ? x + i : sideWithWall == BlockFace.WEST ? x : x + width - 1;
			int cz = alongX ? (sideWithWall == BlockFace.NORTH ? z : z + depth - 1) : z + i;
			if (!chunk.isEmpty(cx, y, cz))
				continue;
			if (i == chest)
				chunk.setBlock(cx, y, cz, Material.CHEST, out);
			else {
				chunk.setBlock(cx, y, cz, Material.BARREL, out, "open", "false");
				if (height > 2 && odds.flipCoin())
					chunk.setBlock(cx, y + 1, cz, Material.BARREL, out, "open", "false");
			}
		}
	}
}
