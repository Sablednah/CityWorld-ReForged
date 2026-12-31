package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.api.ShopType;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.ShopKinds;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Puts blocks to a {@link ShopPlan} (8.2): the counter, and the trade's goods along the rows. A row is a pack's where
 * one fills the pool the trade asks for (goods shelves, peg shelves, clothes rails, chillers, bookcases, or the
 * trade's own {@code #cityworld:shop/<trade>/wares}); without one it is a line of the goods themselves with a shelf
 * over each that shows what is sold.
 *
 * <p>The trade's own block at the end of the counter, its keeper, its mat and its signs are {@link ShopFitter}'s,
 * after the building is finished; the cell of that block is a piece of plain counter until then.
 */
public final class ShopFloor {

	private ShopFloor() {
	}

	private static final BlockFace[] FACES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
	private static final Material[] COUNTERS = { Material.SMOOTH_QUARTZ, Material.POLISHED_ANDESITE,
			Material.SPRUCE_PLANKS, Material.BIRCH_PLANKS, Material.DARK_OAK_PLANKS };

	/** How a trade shows its goods. */
	private enum Look {
		/** Shelves of goods in rows and along the walls. */
		GOODS,
		/** The same, with chillers and freezers among them. */
		FOOD,
		/** Bookcases. */
		BOOKS,
		/** Small things and tools, hung on the walls. */
		PEGS,
		/** Clothes on rails. */
		RAILS
	}

	/** {@code crates}: what stands under a shelf; {@code sold}: what is on it, nothing dear. */
	private record Trade(Look look, Material[] crates, Item[] sold) {
	}

	private static Trade trade(ShopTrade trade) {
		if (trade == null)
			return new Trade(Look.GOODS, new Material[] { Material.OAK_PLANKS, Material.SPRUCE_PLANKS },
					new Item[] { Items.BREAD, Items.PAPER, Items.GLASS_BOTTLE });
		return switch (trade) {
		case NEWSAGENT -> new Trade(Look.BOOKS, new Material[] { Material.BIRCH_PLANKS, Material.BOOKSHELF },
				new Item[] { Items.PAPER, Items.BOOK, Items.COOKIE, Items.GLASS_BOTTLE, Items.SUGAR });
		case GREENGROCER -> new Trade(Look.FOOD, new Material[] { Material.MELON, Material.PUMPKIN, Material.HAY_BLOCK },
				new Item[] { Items.APPLE, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.MELON_SLICE, Items.SWEET_BERRIES });
		case FISHMONGER -> new Trade(Look.FOOD, new Material[] { Material.SMOOTH_QUARTZ, Material.PRISMARINE_BRICKS },
				new Item[] { Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.KELP, Items.DRIED_KELP });
		case BUTCHER -> new Trade(Look.FOOD, new Material[] { Material.SMOOTH_QUARTZ, Material.WHITE_CONCRETE },
				new Item[] { Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT, Items.BONE });
		case APOTHECARY -> new Trade(Look.GOODS, new Material[] { Material.BIRCH_PLANKS, Material.SMOOTH_QUARTZ },
				new Item[] { Items.GLASS_BOTTLE, Items.SUGAR, Items.SPIDER_EYE, Items.BROWN_MUSHROOM, Items.HONEY_BOTTLE });
		case BOOKSHOP -> new Trade(Look.BOOKS, new Material[] { Material.BOOKSHELF },
				new Item[] { Items.BOOK, Items.PAPER, Items.FEATHER });
		case CARTOGRAPHER -> new Trade(Look.BOOKS, new Material[] { Material.BIRCH_PLANKS, Material.BOOKSHELF },
				new Item[] { Items.MAP, Items.PAPER, Items.COMPASS, Items.FEATHER });
		case FLETCHER -> new Trade(Look.PEGS, new Material[] { Material.HAY_BLOCK, Material.OAK_PLANKS },
				new Item[] { Items.ARROW, Items.FEATHER, Items.FLINT, Items.STICK, Items.STRING });
		case BUILDERS_MERCHANT -> new Trade(Look.PEGS, new Material[] { Material.BRICKS, Material.STONE_BRICKS,
				Material.OAK_PLANKS, Material.TERRACOTTA, Material.SMOOTH_STONE },
				new Item[] { Items.BRICK, Items.CLAY_BALL, Items.TORCH, Items.STICK, Items.LADDER });
		case ARMOURER -> new Trade(Look.PEGS, new Material[] { Material.SMOOTH_STONE, Material.SPRUCE_PLANKS },
				new Item[] { Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER, Items.IRON_NUGGET, Items.COAL });
		case TOOLSMITH -> new Trade(Look.PEGS, new Material[] { Material.SPRUCE_PLANKS, Material.SMOOTH_STONE },
				new Item[] { Items.WOODEN_PICKAXE, Items.STONE_SHOVEL, Items.STONE_AXE, Items.WOODEN_HOE, Items.BUCKET, Items.IRON_NUGGET });
		case WEAPONSMITH -> new Trade(Look.PEGS, new Material[] { Material.SMOOTH_STONE, Material.DARK_OAK_PLANKS },
				new Item[] { Items.WOODEN_SWORD, Items.STONE_SWORD, Items.STONE_AXE, Items.FLINT, Items.LEATHER });
		case COBBLER -> new Trade(Look.GOODS, new Material[] { Material.SPRUCE_PLANKS, Material.BROWN_WOOL },
				new Item[] { Items.LEATHER_BOOTS, Items.LEATHER, Items.STRING, Items.LEATHER_LEGGINGS });
		case DRAPER -> new Trade(Look.RAILS, new Material[] { Material.WHITE_WOOL, Material.RED_WOOL, Material.BLUE_WOOL,
				Material.YELLOW_WOOL, Material.GREEN_WOOL, Material.PURPLE_WOOL },
				new Item[] { Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.STRING, Items.DYE.pick(net.minecraft.world.item.DyeColor.WHITE), Items.DYE.pick(net.minecraft.world.item.DyeColor.RED) });
		case POKEMART -> new Trade(Look.GOODS, new Material[] { Material.WHITE_CONCRETE, Material.RED_CONCRETE },
				new Item[] { Items.GLASS_BOTTLE, Items.APPLE, Items.PAPER });
		};
	}

	/** Whether a trade's shop has a place to try on what it sells. */
	public static boolean fitting(ShopType shop) {
		return shop != null && shop.trade() == ShopTrade.DRAPER;
	}

	public static void furnish(CityWorldGenerator generator, RealBlocks chunk, ShopPlan plan, int y, ShopType shop) {
		long seed = generator.getWorldSeed();
		int bx = chunk.getBlockX(0), bz = chunk.getBlockZ(0);
		Odds style = new Odds(RoomFiles.mix(seed, 0x73686631L, bx, bz)); // one shop, the same on all its floors
		Odds odds = new Odds(RoomFiles.mix(seed, 0x73686632L, bx, y, bz));
		Trade trade = trade(shop == null ? null : shop.trade());
		Material counter = COUNTERS[style.getRandomInt(COUNTERS.length)];
		Material shelf = FurnitureTags.pick(FurnitureTags.SHELF, style, 1, 1, 1);
		Material curtain = trade.crates[style.getRandomInt(trade.crates.length)];
		double stocked = generator.getSettings().interiors.shops().stocked();

		List<Material> wares = new ArrayList<>();
		if (shop != null) {
			ShopKinds.Entry kind = ShopKinds.pick(generator, shop.trade(), chunk.sectionX, chunk.sectionZ);
			if (kind != null)
				for (String name : kind.kind().wares())
					wares.addAll(ShopKinds.Kind.blocks(name));
			if (wares.isEmpty())
				wares.addAll(ShopFitter.tradeWares(shop.trade()));
		}
		java.util.Map<Integer, Cold> cold = cold(plan, shop == null ? null : shop.trade(),
				generator.getSettings().interiors.shops().chilled());
		// a butcher's and a fishmonger's counter has what they sell in it, behind glass
		String laidOut = shop == null ? null : shop.trade() == ShopTrade.BUTCHER ? "meat" : shop.trade() == ShopTrade.FISHMONGER ? "fish" : null;
		Material served = laidOut == null || cold.isEmpty() ? null : FurnitureTags.pick(FurnitureTags.SERVE_OVER, style, 1, 1, 2);

		for (FloorGrid.Item it : plan.items) {
			int x = it.x(), z = it.z();
			if (!chunk.isEmpty(x, y, z))
				continue;
			BlockFace side = FACES[it.side()], back = side.getOppositeFace();
			long run = RoomFiles.mix(seed, 0x73686633L, bx, y, bz, it.run());
			switch (it.what()) {
			case SHOP_COUNTER, JOB -> {
				if (served == null || it.what() == FloorGrid.What.JOB || !OfficeFitter.place(chunk, x, y, z, served, side))
					chunk.setBlock(x, y, z, counter);
				else
					chunk.setNamed(x, y, z, "goods", laidOut);
			}
			case TILL -> {
				Material checkout = pick(FurnitureTags.CHECKOUT, run);
				if (checkout != null && OfficeFitter.place(chunk, x, y, z, checkout, side))
					break;
				chunk.setBlock(x, y, z, counter);
				List<Material> tills = ShopFitter.tills();
				Material till = tills.isEmpty() ? null : tills.get((int) Math.floorMod(run >>> 7, (long) tills.size()));
				if (till == null || !chunk.setFurniture(x, y + 1, z, till, FurnitureTags.facingFor(till, back)))
					chunk.setBlock(x, y + 1, z, Material.QUARTZ_STAIRS, side); // vanilla's till, as the registers have it
			}
			case ROW, WALL_SHELF -> {
				boolean free = it.what() == FloorGrid.What.ROW;
				int wx = x + back.getModX(), wz = z + back.getModZ();
				boolean low = !free && !chunk.isEmpty(wx, y + 1, wz) && chunk.isGlass(wx, y + 1, wz); // under a window
				Cold here = cold.getOrDefault(it.run(), Cold.NOT);
				if (here != Cold.NOT && low)
					here = Cold.CHEST; // (one block high: the only one that stands under a window)
				Material piece = piece(trade.look, wares, free, here, run, low);
				if (piece != null && OfficeFitter.place(chunk, x, y, z, piece, side)) {
					// a shelf that fills its block carries a second
					if (!low && stacks(piece) && chunk.isEmpty(x, y + 1, z))
						OfficeFitter.place(chunk, x, y + 1, z, piece, side);
					break;
				}
				goods(chunk, odds, trade, shelf, stocked, x, y, z,
						free && (x + z) % 2 == 0 ? back : side, free, low, here, run);
			}
			case STOCK -> {
				chunk.setBlock(x, y, z, Material.BARREL, side); // the lot's own table is given to it at the end
				int wx = x + back.getModX(), wz = z + back.getModZ();
				if (!chunk.isGlass(wx, y + 1, wz))
					sold(chunk, odds, trade, shelf, stocked, x, y + 1, z, side);
			}
			case STORAGE -> {
				// three runs in five are a pack's goods shelves, if it has any: slabs with nothing under them, as a
				// warehouse's racks are, hung in the air beside a pack's furniture (2026-12-28)
				int wx = x + back.getModX(), wz = z + back.getModZ();
				Material rack = Math.floorMod(run >>> 5, 5L) < 3 && !chunk.isGlass(wx, y + 1, wz)
						? pick(FurnitureTags.GOODS_SHELF, run) : null;
				if (rack != null && fits(rack) && OfficeFitter.place(chunk, x, y, z, rack, side)) {
					if (stacks(rack) && chunk.isEmpty(x, y + 1, z))
						OfficeFitter.place(chunk, x, y + 1, z, rack, side);
					break;
				}
				if (odds.playOdds(0.3) && OfficeFitter.pooled(chunk, odds, x, y, z, side, FurnitureTags.CRATE))
					break;
				chunk.setBlock(x, y, z, trade.crates[odds.getRandomInt(trade.crates.length)]);
				if (odds.flipCoin())
					chunk.setBlock(x, y + 1, z, trade.crates[odds.getRandomInt(trade.crates.length)]);
				else
					chunk.setBlock(x, y + 1, z, Material.BIRCH_SLAB, SlabType.TOP);
			}
			case SCREEN -> chunk.setBlocks(x, y, y + 2, z, trade.look == Look.RAILS ? curtain : Material.WHITE_WOOL);
			case MAT -> chunk.setBlock(x, y, z, Material.WHITE_CARPET);
			default -> {
			}
			}
		}
	}

	/** What keeps a row of a shop's goods cold: nothing, a chiller or a freezer as tall as its door, or a chest freezer. */
	private enum Cold {
		NOT, CHILLER, FREEZER, CHEST
	}

	/**
	 * Which rows of a shop are cold. The owner, 2026-12-30: "probably need chiller and freezer units for shops - butcher has
	 * alot of ice instead. can use chillers in grocery roo for drinks and chilled foods." The longest walls come first; a row
	 * in the middle of the floor is chest freezers, which are looked over.
	 */
	private static java.util.Map<Integer, Cold> cold(ShopPlan plan, ShopTrade trade, double share) {
		java.util.Map<Integer, Cold> cold = new java.util.HashMap<>();
		double part = trade == ShopTrade.BUTCHER || trade == ShopTrade.FISHMONGER ? 1 : trade == ShopTrade.GREENGROCER ? share : 0;
		boolean drinks = trade == null || trade == ShopTrade.NEWSAGENT || trade == ShopTrade.POKEMART;
		if (share <= 0 || part <= 0 && !drinks)
			return cold;
		java.util.Map<Integer, Integer> walls = new java.util.TreeMap<>(), rows = new java.util.TreeMap<>();
		for (FloorGrid.Item it : plan.items)
			if (it.what() == FloorGrid.What.WALL_SHELF)
				walls.merge(it.run(), 1, Integer::sum);
			else if (it.what() == FloorGrid.What.ROW)
				rows.merge(it.run(), 1, Integer::sum);
		List<Integer> longest = new ArrayList<>(walls.keySet()), free = new ArrayList<>(rows.keySet());
		longest.sort((a, b) -> walls.get(b) - walls.get(a)); // (a stable sort: of two alike the first)
		free.sort((a, b) -> rows.get(b) - rows.get(a));
		int want = drinks ? 1 : (int) Math.ceil(part * (longest.size() + free.size())), wall = 0, row = 0;
		for (int i = 0; i < want; i++)
			// a wall of chillers, a row of chests, a wall of freezers, and so on
			if ((i % 3 == 1 || wall >= longest.size()) && row < free.size() && !drinks)
				cold.put(free.get(row++), Cold.CHEST);
			else if (wall < longest.size())
				cold.put(longest.get(wall++), wall % 2 == 1 ? Cold.CHILLER : Cold.FREEZER);
		return cold;
	}

	private static Material pick(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> pool, long by) {
		List<Material> all = MaterialTags.resolve(pool);
		return all.isEmpty() ? null : all.get((int) Math.floorMod(by >>> 11, (long) all.size()));
	}

	/**
	 * A pack's piece for this run, or null for vanilla's: the furniture the trade's look asks for, or the trade's own
	 * wares, by turns where a pack has both. A tall one never stands before a window, but for a rail of clothes: that is
	 * what a clothes shop has in its window.
	 */
	private static Material piece(Look look, List<Material> wares, boolean free, Cold cold, long run, boolean low) {
		Material unit = switch (cold) {
		case NOT -> null;
		case CHEST -> pick(FurnitureTags.FREEZER_CHEST, run);
		case FREEZER -> pick(FurnitureTags.FREEZER_CABINET, run);
		case CHILLER -> pick(FurnitureTags.CHILLER, run);
		};
		if (unit == null && cold == Cold.FREEZER)
			unit = pick(FurnitureTags.CHILLER, run);
		if (unit != null && !(low && shuts(unit)))
			return unit;
		Material own = switch (look) {
		case BOOKS -> pick(FurnitureTags.BOOKSHELF, run);
		case RAILS -> pick(FurnitureTags.CLOTHES_RAIL, run);
		case PEGS -> free ? null : pick(FurnitureTags.PEG_SHELF, run);
		default -> null;
		};
		if (own == null)
			own = pick(FurnitureTags.GOODS_SHELF, run);
		if (own != null && (!fits(own) || low && shuts(own)))
			own = null;
		List<Material> fitting = new ArrayList<>();
		for (Material ware : wares)
			if (fits(ware) && !(low && shuts(ware)))
				fitting.add(ware);
		Material ware = fitting.isEmpty() ? null : fitting.get((int) Math.floorMod(run >>> 17, (long) fitting.size()));
		return own == null ? ware : ware == null || (run & 1) == 0 ? own : ware;
	}

	/** Whether a rack before a window would stand across it. */
	private static boolean shuts(Material rack) {
		return FurnitureTags.footprint(rack).height() > 1 && !MaterialTags.resolve(FurnitureTags.CLOTHES_RAIL).contains(rack);
	}

	/** Whether a rack is one block high and as high as its block, so that a second stands on it. */
	public static boolean stacks(Material rack) {
		return FurnitureTags.footprint(rack).height() == 1 && !SupportBlocks.isLowPiece(rack);
	}

	/** One cell of floor and two high at most: what a row has room for. */
	private static boolean fits(Material piece) {
		return FurnitureTags.footprint(piece).fits(1, 1, 2);
	}

	/** One cell of a row in vanilla: the goods, and a shelf over them showing what is sold. */
	private static void goods(RealBlocks chunk, Odds odds, Trade trade, Material shelf, double stocked, int x, int y,
			int z, BlockFace out, boolean free, boolean low, Cold cold, long run) {
		if (cold == Cold.CHEST) { // a white chest with a lid
			chunk.setBlock(x, y, z, Material.SMOOTH_QUARTZ);
			if (chunk.isEmpty(x, y + 1, z))
				chunk.setBlock(x, y + 1, z, Material.IRON_TRAPDOOR, out);
			return;
		}
		if (trade.look == Look.BOOKS && (free || trade.crates.length == 1)) {
			chunk.setBlock(x, y, z, Material.BOOKSHELF);
			if (!low)
				chunk.setBlock(x, y + 1, z, Material.BOOKSHELF);
			return;
		}
		// tools and small things hang on the wall from the floor up; the rest stand on their crates
		if (trade.look == Look.PEGS && !free && !low && sold(chunk, odds, trade, shelf, stocked, x, y, z, out)) {
			sold(chunk, odds, trade, shelf, stocked, x, y + 1, z, out);
			return;
		}
		Material crate = cold != Cold.NOT ? Material.PACKED_ICE
				: trade.crates[(int) Math.floorMod((run >>> 5) + (trade.look == Look.RAILS ? x + z : 0), (long) trade.crates.length)];
		chunk.setBlock(x, y, z, crate);
		if (!low)
			sold(chunk, odds, trade, shelf, stocked, x, y + 1, z, out);
	}

	/** A shelf with some of what the shop sells on it; a slab where there is no shelf to be had. */
	private static boolean sold(RealBlocks chunk, Odds odds, Trade trade, Material shelf, double stocked, int x, int y,
			int z, BlockFace out) {
		if (!chunk.isEmpty(x, y, z))
			return false;
		if (shelf == null || !chunk.setFurniture(x, y, z, shelf, FurnitureTags.facingFor(shelf, out))) {
			chunk.setBlock(x, y, z, Material.BIRCH_SLAB, SlabType.BOTTOM);
			return true;
		}
		if (FurnitureTags.reconnects(shelf))
			chunk.reconnect(x, y, z);
		Item[] on = new Item[3];
		for (int i = 0; i < 3; i++)
			on[i] = odds.playOdds(stocked) ? trade.sold[odds.getRandomInt(trade.sold.length)] : null;
		if (on[0] == null && on[1] == null && on[2] == null) // never an empty one: the loot pass would fill it
			on[1] = trade.sold[odds.getRandomInt(trade.sold.length)];
		chunk.stockShelf(x, y, z, on);
		return true;
	}
}
