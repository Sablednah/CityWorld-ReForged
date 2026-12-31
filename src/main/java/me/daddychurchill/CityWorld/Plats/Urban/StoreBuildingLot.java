package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.StoreWithBooks;
import me.daddychurchill.CityWorld.Rooms.Populators.StoreWithNothing;
import me.daddychurchill.CityWorld.Rooms.Populators.StoreWithRandom;
import me.daddychurchill.CityWorld.Rooms.Populators.StoreWithRegisters;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import me.daddychurchill.CityWorld.api.ShopScale;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.api.ShopType;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

import java.util.List;

public class StoreBuildingLot extends FinishedBuildingLot {

	@Override
	protected boolean stripLit() {
		return true;
	}


	private static final RoomProvider contentsRandom = new StoreWithRandom();
	private static final RoomProvider contentsBooks = new StoreWithBooks();
	private static final RoomProvider contentsEmpty = new StoreWithNothing();
	private static final RoomProvider contentsRegisters = new StoreWithRegisters();

	public enum ContentStyle {
		RANDOM, BOOKS, EMPTY
	}

	private ContentStyle contentStyle;

	// A store is a shop: classify it (scale from the district, trade by position — see pickShopType). Decided
	// here at plan time so it is seed-deterministic and readable without generating blocks (see getShopType).
	private ShopType shopType;

	public StoreBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		contentStyle = pickContentStyle();
		shopType = pickShopType(platmap);
		planned = platmap.generator.flatWalls ? platmap.generator.getSettings().interiors.shops() : null;
		if (plansWork())
			oneSidedStairs();
		trade = shopType;
		// a tall building is no shop (owner, 2026-12-30: "dont zone anything over like 10 stories tall as a shop - either
		// cap it at 10"): by its place, so the roofs of a street of stores are not all one height, and with no dice thrown
		if (plansWork() && planned.maxFloors() > 0 && height > planned.maxFloors())
			height = Math.max(1, planned.maxFloors() - (int) Math.floorMod(RoomFiles.mix(platmap.generator.getWorldSeed(),
					0x53544F5245L, chunkX, chunkZ), (long) (planned.maxFloors() / 3 + 1)));
	}

	/** What this chunk would sell; {@link #shopType} is null where the store takes in its goods instead. */
	private final ShopType trade;
	/** Whether this is the back corner of a large store, where its goods come in and are kept. */
	private boolean loading;

	@Override
	public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
		PlatLot instead = super.validateLot(platmap, platX, platZ);
		if (instead == null && plansWork() && planned.loadingBay()) {
			loading = same(platmap, platX - 1, platZ) && same(platmap, platX, platZ - 1) && same(platmap, platX - 1, platZ - 1)
					&& !same(platmap, platX + 1, platZ) && !same(platmap, platX, platZ + 1);
			shopType = loading ? null : trade;
		}
		return instead;
	}

	private boolean same(PlatMap platmap, int x, int z) {
		return platmap.inBounds(x, z) && platmap.getLot(x, z) instanceof StoreBuildingLot next && isConnected(next);
	}

	// ---- 8.2: a store's floors, planned (Support/ShopPlan) ------------------------------------------------------

	/** The settings of planned shops; null in a world made before 8.2. */
	private final me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Shops planned;

	@Override
	protected boolean plansWork() {
		return planned != null && planned.planned();
	}

	/** What a floor of the building is for. */
	private enum Floor {
		SHOP, SALES, STORE, OFFICE, LOADING
	}

	/**
	 * The shop on the ground; over it more of it, or (a low store with nothing up there before) its stock; and above the
	 * floors that sell, the offices it is run from with storage among them. Owner, 2026-12-30: "after first few floors - we
	 * need to put offices in for the running of the store instead - and for big ones - a loading/mini storage area at the
	 * back - and storage mided into upper floors too."
	 */
	private Floor floorFor(CityWorldGenerator generator, me.daddychurchill.CityWorld.Plats.WorkFloors.Site site) {
		int floor = site.floor();
		if (floor == 0)
			return loading ? Floor.LOADING : Floor.SHOP;
		if (floor < planned.salesFloors())
			return contentStyle == ContentStyle.EMPTY && height <= planned.salesFloors() ? Floor.STORE : Floor.SALES;
		// (the first chunk of a floor has its washroom, and the top floor is the owners')
		boolean first = !site.heights().toNorth() && !site.heights().toWest(), alone = first && !site.heights().toSouth()
				&& !site.heights().toEast();
		return floor < height - 1 && (!first || alone) && RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), 0x5550L,
				chunkX, floor, chunkZ)) < planned.upperStorage() ? Floor.STORE : Floor.OFFICE;
	}

	/** The heights between which this chunk is offices, {from, to} each: what is in a cupboard there is no stock. */
	private final java.util.List<int[]> offices = new java.util.concurrent.CopyOnWriteArrayList<>();

	@Override
	protected me.daddychurchill.CityWorld.Support.DepotFitter.Goods stored() {
		return me.daddychurchill.CityWorld.Support.DepotFitter.Goods.BOXES;
	}

	@Override
	public String lootTableAt(int x, int y, int z) {
		return inOffice(y) ? null : super.lootTableAt(x, y, z);
	}

	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLootAt(int y) {
		return inOffice(y) ? me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.BUILDING : defaultLoot();
	}

	private boolean inOffice(int y) {
		for (int[] at : offices)
			if (y >= at[0] && y < at[1])
				return true;
		return false;
	}

	@Override
	protected me.daddychurchill.CityWorld.Support.FloorGrid planWork(CityWorldGenerator generator,
			me.daddychurchill.CityWorld.Support.RealBlocks chunk, me.daddychurchill.CityWorld.Plats.WorkFloors.Site site) {
		Floor what = floorFor(generator, site);
		if (site.floor() == 0)
			offices.clear();
		if (what == Floor.LOADING)
			return me.daddychurchill.CityWorld.Plats.WorkFloors.depot(generator, this, chunk, site, planned.partyWalls());
		if (what == Floor.OFFICE) {
			offices.add(new int[] { site.floorAt(), site.floorAt() + site.floorHeight() });
			return me.daddychurchill.CityWorld.Plats.WorkFloors.office(generator, this, chunk, site,
					generator.getSettings().interiors.offices(), false, false);
		}
		var use = me.daddychurchill.CityWorld.Support.ShopPlan.Use.valueOf(what.name());
		return me.daddychurchill.CityWorld.Plats.WorkFloors.shop(generator, this, chunk, site, planned, use,
				use != me.daddychurchill.CityWorld.Support.ShopPlan.Use.STORE
						&& me.daddychurchill.CityWorld.Support.ShopFloor.fitting(trade));
	}

	@Override
	protected net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> exteriorDoorPool() {
		return me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_STORE_DOOR;
	}

	/**
	 * Every chunk of a store is its own shop — it gets its own counter, keeper, name and sign — so every chunk
	 * gets its own TRADE, and within a district no two that touch are the same. It used to be rolled once per building and copied
	 * across the connected footprint, and once stores began to run together that made a block of six fletchers,
	 * then a block of drapers (owner, 2026-10-02).
	 *
	 * <p>By position, not by the chunk's odds: the district's trades are shuffled once per platmap, and a chunk
	 * takes the one at {@code chunkX + 2 * chunkZ} — a step of one east-west and two north-south, so the four
	 * neighbours and the diagonals all differ (any list of four or more). Neighbouring chunks' first odds rolls
	 * are correlated, which is how four museum halls in a row came to show the same fossil.
	 */
	private ShopType pickShopType(PlatMap platmap) {
		ShopScale scale = platmap.context != null ? platmap.context.shopScale() : ShopScale.HIGH_STREET;
		List<ShopTrade> trades = ShopTrade.tradesFor(scale);
		if (trades.isEmpty())
			return null;
		chunkOdds.getRandomInt(trades.size()); // the old roll, still drawn: everything after it stays where it was
		List<ShopTrade> order = new java.util.ArrayList<>(trades);
		java.util.Collections.shuffle(order, new java.util.Random(platmap.generator.getWorldSeed()
				^ (platmap.originX * 341873128712L + platmap.originZ * 132897987541L)));
		return new ShopType(scale, order.get(Math.floorMod(chunkX + 2 * chunkZ, order.size())));
	}

	@Override
	public ShopType getShopType() {
		return shopType;
	}

	// A store's containers hold its trade's stock — the counter barrel, the storeroom chests upstairs, a mod's
	// crates. They used to roll the ordinary building table: an armourer's chests held paper and paintings
	// (owner, 2026-10-02).
	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.SHOP;
	}

	@Override
	public String ownLootTable() {
		return trade == null ? null : trade.stockTable();
	}

	@Override
	public boolean ownLootReplacesTabled() {
		return true;
	}

	private ContentStyle pickContentStyle() {
		switch (chunkOdds.getRandomInt(5)) {
		case 1:
			return ContentStyle.BOOKS;
		case 2:
			return ContentStyle.RANDOM;
		default:
			return ContentStyle.EMPTY;
		}
	}

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof StoreBuildingLot) {
			StoreBuildingLot relativebuilding = (StoreBuildingLot) relative;

			// any other bits
			contentStyle = relativebuilding.contentStyle;
			// the trade is NOT shared: each chunk of the building is a shop of its own (see pickShopType)
		}

		return result;
	}

	@Override
	protected InteriorStyle getFloorsInteriorStyle(int floor) {
		return InteriorStyle.COLUMNS_OFFICES;
	}

	@Override
	public RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
		if (floor == 0)
			return contentsRegisters;
		else
			switch (contentStyle) {
			case BOOKS:
				return contentsBooks;
			case RANDOM:
				return contentsRandom;
			default:
				return contentsEmpty;
			}
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new StoreBuildingLot(platmap, chunkX, chunkZ);
	}

}
