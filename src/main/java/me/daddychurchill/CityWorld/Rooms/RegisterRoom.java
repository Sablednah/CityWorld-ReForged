package me.daddychurchill.CityWorld.Rooms;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;

public class RegisterRoom extends FilledRoom {

	public RegisterRoom() {
		super();
	}

	@Override
	public void drawFixture(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floor, int x, int y, int z,
			int width, int height, int depth, BlockFace sideWithWall, Material materialWall, Material materialGlass) {
		switch (sideWithWall) {
		default:
		case NORTH:
			chunk.setBlocks(x, x + 1, y, y + 2, z, z + 3, materialWall);
			chunk.setBlocks(x, x + 1, y + 2, y + 3, z, z + 3, Material.GLASS_PANE, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlocks(x + 1, x + 2, y, y + 1, z, z + 1, materialWall);
			till(chunk, x + 1, y + 1, z, BlockFace.NORTH);
			chunk.setBlocks(x + 2, x + 3, y, y + 1, z, z + 3, Material.PISTON, BlockFace.UP);
			break;
		case SOUTH:
			chunk.setBlocks(x, x + 1, y, y + 2, z, z + 3, materialWall);
			chunk.setBlocks(x, x + 1, y + 2, y + 3, z, z + 3, Material.GLASS_PANE, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlocks(x + 1, x + 2, y, y + 1, z + 2, z + 3, materialWall);
			till(chunk, x + 1, y + 1, z + 2, BlockFace.SOUTH);
			chunk.setBlocks(x + 2, x + 3, y, y + 1, z, z + 3, Material.PISTON, BlockFace.UP);
			break;
		case WEST:
			chunk.setBlocks(x, x + 3, y, y + 2, z, z + 1, materialWall);
			chunk.setBlocks(x, x + 3, y + 2, y + 3, z, z + 1, Material.GLASS_PANE, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlocks(x, x + 1, y, y + 1, z + 1, z + 2, materialWall);
			till(chunk, x, y + 1, z + 1, BlockFace.WEST);
			chunk.setBlocks(x, x + 3, y, y + 1, z + 2, z + 3, Material.PISTON, BlockFace.UP);
			break;
		case EAST:
			chunk.setBlocks(x, x + 3, y, y + 2, z, z + 1, materialWall);
			chunk.setBlocks(x, x + 3, y + 2, y + 3, z, z + 1, Material.GLASS_PANE, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlocks(x + 2, x + 3, y, y + 1, z + 1, z + 2, materialWall);
			till(chunk, x + 2, y + 1, z + 1, BlockFace.EAST);
			chunk.setBlocks(x, x + 3, y, y + 1, z + 2, z + 3, Material.PISTON, BlockFace.UP);
			break;
		}
	}

	/**
	 * The till on the counter: a quartz stair stands for one, but where a mod has a till in
	 * {@code #cityworld:shop/till} (7.4: Yuushya's checkout computer and card reader) that stands there, its screen to
	 * the clerk's side; which one by its place, so the room's dice are not touched (the owner's 1.21.1 look,
	 * 2026-12-06: "the stair is meant to represent a till in vanilla - so when tills exist in a mod have them swapped").
	 */
	private static void till(RealBlocks chunk, int x, int y, int z, BlockFace stair) {
		java.util.List<Material> tills = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(SHOP_TILL);
		if (!tills.isEmpty()) {
			Material till = tills.get(Math.floorMod(chunk.getBlockX(x) * 7 + chunk.getBlockZ(z) * 13, tills.size()));
			if (chunk.setFurniture(x, y, z, till,
					me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(till, stair.getOppositeFace())))
				return;
		}
		chunk.setBlock(x, y, z, Material.QUARTZ_STAIRS, stair);
	}

	private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> SHOP_TILL = me.daddychurchill.CityWorld.Support.MaterialTags
			.key("cityworld:shop/till");
}
