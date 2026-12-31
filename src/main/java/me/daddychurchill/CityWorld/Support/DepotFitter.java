package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.WorkplaceSettings;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Racks and pallets for a warehouse's plan ({@link CivicPlan.Use#DEPOT}, 8.2): uprights with two to four places
 * between them, beams, and goods on the floor and on every beam; on the floor by the doors, what has just come in. A
 * building keeps what its lot was dealt: books, boxes, chests, building materials, some of each, or next to nothing.
 *
 * <p>Before it a warehouse was cells three blocks square with single slabs, chests, upright pistons and crafting tables
 * standing for goods (Rooms/Storage*Room). Settings {@code treasures.interiors.warehouses}.
 */
public final class DepotFitter {

	/** What a warehouse keeps. */
	public enum Goods {
		MIXED, BOOKS, BOXES, FEW, MATERIALS, CHESTS
	}

	private DepotFitter() {
	}

	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
	private static final Material BEAM = Material.of("minecraft:waxed_cut_copper_slab");
	private static final Material[] PLANKS = { Material.SPRUCE_PLANKS, Material.OAK_PLANKS, Material.BIRCH_PLANKS };
	private static final Material[] MATERIALS = { Material.OAK_PLANKS, Material.SPRUCE_PLANKS, Material.BRICKS,
			Material.HAY_BLOCK, Material.WHITE_WOOL, Material.LIGHT_GRAY_WOOL, Material.TERRACOTTA, Material.SMOOTH_STONE,
			Material.of("minecraft:dried_kelp_block"), Material.of("minecraft:packed_mud"),
			Material.of("minecraft:honeycomb_block") };

	public static void furnish(CityWorldGenerator generator, RealBlocks chunk, CivicPlan plan, int y, int height,
			Goods goods, WorkplaceSettings.Warehouses set) {
		long seed = generator.getWorldSeed();
		int bx = chunk.getBlockX(0), bz = chunk.getBlockZ(0);
		Odds odds = new Odds(RoomFiles.mix(seed, 0x6465706F74L, bx, y, bz));
		// a hand's breadth under the ceiling; in a storey three blocks high, to the ceiling: two blocks of rack are a
		// foot of post and no beam (2026-12-30: 93 such posts in one city)
		int high = Math.max(1, Math.min(set.rackHeight(), height == 3 ? 3 : height - 1));
		double filled = goods == Goods.FEW ? set.filled() * 0.2 : set.filled();
		int[] boxes = { set.containers() };
		// a pack's racking, one look a building's floor: posts and beams, or bars and copper slabs
		Odds style = new Odds(RoomFiles.mix(seed, 0x7261636BL, y));
		Material post = MaterialTags.pick(MaterialTags.FITTINGS_RACK_UPRIGHT, style, null),
				beam = MaterialTags.pick(MaterialTags.FITTINGS_RACK_BEAM, style, null);

		Map<Integer, List<FloorGrid.Item>> racks = new TreeMap<>();
		for (FloorGrid.Item it : plan.items)
			if (it.what() == FloorGrid.What.RACK)
				racks.computeIfAbsent(it.run(), k -> new ArrayList<>()).add(it);
			else if (it.what() == FloorGrid.What.PALLET && chunk.isEmpty(it.x(), y, it.z()))
				pallet(chunk, odds, it.x(), y, it.z(), FACES[it.side()], goods, filled, boxes);

		if (plan.civic.use() == CivicPlan.Use.YARD) { // in the open: rows on the ground, two high at most
			for (List<FloorGrid.Item> run : racks.values()) {
				Material load = null;
				int since = 0;
				for (FloorGrid.Item it : run) {
					if (since++ % 3 == 0)
						load = odds.playOdds(filled) ? pick(goods, odds) : null;
					if (load == null || !chunk.isEmpty(it.x(), y, it.z()))
						continue;
					stand(chunk, odds, it.x(), y, it.z(), FACES[it.side()], load, goods, boxes);
					if (odds.playOdds(0.4) && !SupportBlocks.isLowPiece(load) && load != Material.CHEST)
						stand(chunk, odds, it.x(), y + 1, it.z(), FACES[it.side()], load, goods, boxes);
				}
			}
			return;
		}

		List<int[]> uprights = new ArrayList<>();
		for (List<FloorGrid.Item> run : racks.values()) {
			int n = run.size(), bays = Math.max(1, Math.round((n - 1) / 4.0f));
			boolean[] upright = new boolean[n];
			for (int b = 0; n > 2 && high > 2 && b <= bays; b++) // (goods on the floor need no posts)
				upright[Math.round(b * (n - 1) / (float) bays)] = true;
			Material load = null;
			for (int up = 0; up < high; up += 2) {
				int since = 0;
				for (int i = 0; i < n; i++) {
					FloorGrid.Item it = run.get(i);
					int x = it.x(), z = it.z();
					BlockFace side = FACES[it.side()];
					BlockFace front = plan.floor(x + side.getModX(), z + side.getModZ()) ? side : side.getOppositeFace();
					if (upright[i]) {
						if (up == 0) {
							for (int py = y; post != null && py < y + (high % 2 == 0 ? high - 1 : high); py++)
								chunk.setBlock(x, py, z, post, front);
							if (post == null)
								chunk.setBlocks(x, y, y + (high % 2 == 0 ? high - 1 : high), z, Material.IRON_BARS);
							uprights.add(new int[] { x, z });
						}
						since = 0;
						continue;
					}
					// two places of a kind side by side, as a load is
					if (since++ % 2 == 0)
						load = odds.playOdds(filled) ? pick(goods, odds) : null;
					if (load != null) // (a chest right under a ceiling would not open)
						stand(chunk, odds, x, y + up, z, front, load == Material.CHEST && up + 1 >= height ? Material.BARREL : load,
								goods, boxes);
					if (up + 2 < high && beam != null)
						chunk.setBlock(x, y + up + 1, z, beam, front);
					else if (up + 2 < high)
						chunk.setBlock(x, y + up + 1, z, BEAM, SlabType.TOP);
				}
			}
		}
		for (int[] at : uprights)
			chunk.reconnect(at[0], at[0] + 1, y, y + high, at[1], at[1] + 1);
	}

	/** On the floor inside the doors: a load a block or two high, or a pallet by itself. */
	private static void pallet(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace side, Goods goods, double filled,
			int[] boxes) {
		if (!odds.playOdds(Math.max(filled, 0.35))) {
			if (!OfficeFitter.pooled(chunk, odds, x, y, z, side, FurnitureTags.PALLET))
				chunk.setBlock(x, y, z, Material.SPRUCE_TRAPDOOR);
			return;
		}
		Material load = pick(goods, odds);
		stand(chunk, odds, x, y, z, side, load, goods, boxes);
		if (odds.flipCoin() && !SupportBlocks.isLowPiece(load) && load != Material.CHEST)
			stand(chunk, odds, x, y + 1, z, side, load, goods, boxes);
	}

	/** One block of goods; a container only while the chunk has some of its number left. */
	private static void stand(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace side, Material load, Goods goods,
			int[] boxes) {
		boolean holds = load == Material.CHEST || load == Material.BARREL;
		if (holds && boxes[0]-- <= 0)
			load = plain(odds);
		if (load == Material.CHEST || load == Material.BARREL)
			chunk.setBlock(x, y, z, load, side);
		else if (!OfficeFitter.place(chunk, x, y, z, load, side))
			chunk.setBlock(x, y, z, load);
	}

	private static Material pick(Goods goods, Odds odds) {
		Material load = goods == Goods.BOOKS || !odds.playOdds(0.4) ? null : palletLoad(odds);
		if (load != null)
			return load;
		return switch (goods) {
		case BOOKS -> odds.playOdds(0.7) ? Material.BOOKSHELF : box(odds);
		case BOXES -> box(odds);
		case CHESTS -> odds.playOdds(0.45) ? Material.CHEST : box(odds);
		case MATERIALS -> odds.playOdds(0.8) ? MATERIALS[odds.getRandomInt(MATERIALS.length)] : box(odds);
		default -> switch (odds.getRandomInt(6)) {
		case 0 -> Material.CHEST;
		case 1 -> Material.BOOKSHELF;
		case 2, 3 -> MATERIALS[odds.getRandomInt(MATERIALS.length)];
		default -> box(odds);
		};
		};
	}

	/** A load on its pallet, where a pack has them; null else. */
	private static Material palletLoad(Odds odds) {
		return FurnitureTags.pick(FurnitureTags.PALLET_LOAD, odds, 1, 1, 1);
	}

	/** A barrel, or what stands for a box with nothing to find in it. */
	private static Material box(Odds odds) {
		return odds.playOdds(0.35) ? Material.BARREL : plain(odds);
	}

	/** A pack's crate or cardboard box, else a load of planks (a note block, tried first, looks like a loudspeaker). */
	private static Material plain(Odds odds) {
		Material crate = FurnitureTags.pick(FurnitureTags.CRATE, odds, 1, 1, 1);
		return crate != null ? crate : PLANKS[odds.getRandomInt(PLANKS.length)];
	}
}
