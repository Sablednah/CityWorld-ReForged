package me.daddychurchill.CityWorld.Context;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.StoreBuildingLot;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;

/**
 * A shopping district (7.4): a mid-rise quarter where three buildings in four are stores, the rest offices and
 * flats. No world is dealt one by CityWorld's own rule: a pack's {@code cities.districtMix} turns a share of
 * another district into {@code shopping}, and then its palettes ({@code palette/district/shopping/...}), spawn
 * files ({@code "districts": ["shopping"]}) and schematics (family {@code shopping}) can make it a place of its
 * own: a high street, a bazaar, a square of screens.
 */
public class ShoppingContext extends UrbanContext {

	public ShoppingContext(CityWorldGenerator generator) {
		super(generator);

		oddsOfParks = Odds.oddsUnlikely;
		oddsOfIsolatedLots = Odds.oddsLikely;
		oddsOfIdenticalBuildingHeights = Odds.oddsExtremelyLikely;
		oddsOfSimilarBuildingHeights = Odds.oddsExtremelyLikely;
		oddsOfSimilarBuildingRounding = Odds.oddsExtremelyLikely;
		oddsOfUnfinishedBuildings = Odds.oddsExtremelyUnlikely;
		oddsOfOnlyUnfinishedBasements = Odds.oddsNeverGoingToHappen;
		oddsOfMissingRoad = Odds.oddsLikely;

		oddsOfStairWallMaterialIsWallMaterial = Odds.oddsExtremelyLikely;
		oddsOfBuildingWallInset = Odds.oddsExtremelyLikely;
		oddsOfFlatWalledBuildings = Odds.oddsExtremelyLikely;
		oddsOfSimilarInsetBuildings = Odds.oddsExtremelyLikely;
		rangeOfWallInset = 2;

		setSchematicFamily(SchematicFamily.SHOPPING);
		minSizeOfBuilding = 2;

		maximumFloorsAbove = absoluteMaximumFloorsAbove / 2;
		maximumFloorsBelow = 3;
	}

	@Override
	protected PlatLot getBuilding(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
		switch (odds.getRandomInt(8)) {
		case 0:
			return new OfficeBuildingLot(platmap, chunkX, chunkZ, true); // flats over the shops
		case 1:
			return new OfficeBuildingLot(platmap, chunkX, chunkZ);
		default:
			return new StoreBuildingLot(platmap, chunkX, chunkZ);
		}
	}
}
