package me.daddychurchill.CityWorld.Plats.Rural;

import java.util.List;

import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.Support.CornerShop;
import me.daddychurchill.CityWorld.Support.PlannedShop;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.ShopPlan;
import me.daddychurchill.CityWorld.api.ShopScale;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.api.ShopType;

/**
 * A rural/residential corner shop — the small standalone {@link ShopScale#CORNER_SHOP} counterpart to
 * the high street's {@link me.daddychurchill.CityWorld.Plats.Urban.StoreBuildingLot}. Built as an
 * ordinary {@link HouseLot} (a converted house / village shopfront) that additionally carries a
 * {@link ShopType}, so the shared {@code ShopFitter} pass drops its trade's job block on the ground
 * floor for free — newsagent (lectern), greengrocer (composter), butcher (smoker), fishmonger (barrel)
 * or apothecary (brewing stand). Scale comes from the district ({@code RuralContext} → CORNER_SHOP);
 * the trade is rolled per lot and stays constant for the seed. Its counter barrel and unfilled containers
 * hold the trade's stock ({@code chests/shop_<trade>}); the house's own chests keep theirs.
 *
 * <p>From 8.2 (worlds made with it) the ground floor is all shop, planned as a store's is, and the home is upstairs
 * ({@link CornerShop}); before, the shop's fittings were put in among the house's furniture.
 */
public class CornerShopLot extends HouseLot implements PlannedShop {

	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.SHOP;
	}

    private final ShopType shopType;

    public CornerShopLot(PlatMap platmap, int chunkX, int chunkZ) {
        super(platmap, chunkX, chunkZ);
        this.shopType = pickShopType(platmap);
    }

    private ShopType pickShopType(PlatMap platmap) {
        ShopScale scale = platmap.context != null ? platmap.context.shopScale() : ShopScale.CORNER_SHOP;
        List<ShopTrade> trades = ShopTrade.tradesFor(scale);
        if (trades.isEmpty())
            return null;
        return new ShopType(scale, trades.get(chunkOdds.getRandomInt(trades.size())));
    }

    @Override
    public ShopType getShopType() {
        return shopType;
    }

    /** The shop's untabled containers hold its trade's stock; the house's own chests keep what they were given. */
    @Override
    public String ownLootTable() {
        return shopType == null ? null : shopType.stockTable();
    }

    private CornerShop shop;
    private int homeFrom = Integer.MAX_VALUE;

    @Override
    protected CornerShop shopDownstairs(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
        shop = null;
        if (shopType == null || !generator.flatWalls || !generator.getSettings().includeShops)
            return null;
        var set = generator.getSettings().interiors.shops();
        if (!set.planned() || !set.cornerShops())
            return null;
        homeFrom = generator.streetLevel + 1 + DataContext.FloorHeight;
        shop = new CornerShop(generator, shopType,
                new boolean[] { platmap.isExistingRoad(platX, platZ - 1), platmap.isExistingRoad(platX, platZ + 1),
                        platmap.isExistingRoad(platX - 1, platZ), platmap.isExistingRoad(platX + 1, platZ) },
                getChunkX() * 16, getChunkZ() * 16);
        return shop;
    }

    @Override
    public ShopPlan shopFloor() {
        return shop == null ? null : shop.plan;
    }

    @Override
    public int shopFloorAt() {
        return shop == null ? 0 : shop.floorAt;
    }

    /** Upstairs is a home, with a home's things in its cupboards. */
    @Override
    public String lootTableAt(int x, int y, int z) {
        return y >= homeFrom ? null : super.lootTableAt(x, y, z);
    }

    @Override
    public LootLocation defaultLootAt(int y) {
        return y >= homeFrom ? LootLocation.BUILDING : defaultLoot();
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new CornerShopLot(platmap, chunkX, chunkZ);
    }
}
