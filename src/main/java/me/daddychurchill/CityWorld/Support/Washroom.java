package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * An office's washroom in blocks (8.2): cubicles side by side for everyone, basins with a mirror over each. The owner,
 * 2026-12-28: "theres no bathrooms. Unisex bathroom stalls mixed would be great." Where each piece stands is
 * {@link OfficePlan}'s; one building has one set of them.
 *
 * <p>With no pack to fill the pools: the toilet {@link FitBathroom} builds against a wall, a cauldron for a basin with
 * an iron trapdoor over it for the mirror, the cubicles' walls of quartz or planks two high, and a door in each.
 */
final class Washroom {

	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
	private static final Material[] WALLS = { Material.SMOOTH_QUARTZ, Material.BIRCH_PLANKS, Material.SMOOTH_QUARTZ,
			Material.SPRUCE_PLANKS };

	private final Material toilet, basin, mirror, panel, wall, door, dryer;

	private Washroom(Odds style, Material buildingDoor) {
		toilet = FurnitureTags.pick(FurnitureTags.TOILET, style, 1, 1, 2);
		Material bowl = FurnitureTags.pick(FurnitureTags.BASIN, style, 1, 1, 1);
		basin = bowl != null ? bowl : FurnitureTags.pick(FurnitureTags.SINK, style, 1, 1, 1);
		mirror = FurnitureTags.pick(FurnitureTags.BATHROOM_CABINET, style, 1, 1, 1);
		panel = FurnitureTags.pick(FurnitureTags.STALL_PANEL, style, 1, 1, 2);
		wall = WALLS[style.getRandomInt(WALLS.length)];
		Material theirs = FurnitureTags.pickLike(FurnitureTags.STALL_DOOR, style, 1, 1, 2, panel);
		door = theirs != null && theirs.getBlock() instanceof net.minecraft.world.level.block.DoorBlock ? theirs : buildingDoor;
		dryer = FurnitureTags.pick(FurnitureTags.HAND_DRYER, style, 1, 1, 1);
	}

	static Washroom of(Odds style, Material buildingDoor) {
		return new Washroom(style, buildingDoor);
	}

	/** Places one piece; true for one that joins its neighbours and is to be looked at again when they all stand. */
	boolean place(RealBlocks chunk, FloorGrid.Item it, int y) {
		int x = it.x(), z = it.z();
		BlockFace side = FACES[it.side()], away = side.getOppositeFace();
		switch (it.what()) {
		case TOILET -> {
			if (toilet != null && OfficeFitter.place(chunk, x, y, z, toilet, side))
				return false;
			chunk.setStairUpsideDown(x, y, z, Material.QUARTZ_STAIRS, away);
			chunk.setBlock(x, y + 1, z, Material.BIRCH_TRAPDOOR);
		}
		case BASIN -> {
			if (basin == null || !OfficeFitter.place(chunk, x, y, z, basin, side))
				chunk.setBlock(x, y, z, Material.CAULDRON);
			if (!chunk.isEmpty(x, y + 1, z) || !chunk.isWallBacking(x + away.getModX(), y + 1, z + away.getModZ(), side))
				return false;
			if (mirror != null)
				chunk.setFurniture(x, y + 1, z, mirror, FurnitureTags.facingFor(mirror, side));
			else
				chunk.setOpenTrapdoor(x, y + 1, z, Material.IRON_TRAPDOOR, side);
		}
		case STALL_PANEL -> {
			if (panel != null && OfficeFitter.place(chunk, x, y, z, panel, side))
				return FurnitureTags.reconnects(panel);
			chunk.setBlocks(x, y, y + 2, z, wall);
		}
		case STALL_DOOR -> chunk.setDoor(x, y, z, door, side);
		case DRYER -> {
			if (dryer != null && chunk.isEmpty(x, y + 1, z)
					&& chunk.isWallBacking(x + away.getModX(), y + 1, z + away.getModZ(), side))
				chunk.setFurniture(x, y + 1, z, dryer, FurnitureTags.facingFor(dryer, side));
		}
		default -> {
		}
		}
		return false;
	}
}
