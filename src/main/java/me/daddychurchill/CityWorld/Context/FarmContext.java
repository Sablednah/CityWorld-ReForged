package me.daddychurchill.CityWorld.Context;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.Rural.BarnLot;
import me.daddychurchill.CityWorld.Plats.Rural.FarmLot;
import me.daddychurchill.CityWorld.Plats.Rural.FishPondLot;
import me.daddychurchill.CityWorld.Plats.Rural.HouseLot;
import me.daddychurchill.CityWorld.Plats.Rural.WaterTowerLot;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;

public class FarmContext extends RuralContext {

	private final static double oddsOfFarmHouse = Odds.oddsSomewhatUnlikely;
	private final static double oddsOfBarn = Odds.oddsSomewhatUnlikely;
	private final static double oddsOfWell = Odds.oddsUnlikely;
	private final static double oddsOfWaterTower = Odds.oddsSomewhatUnlikely;
	/** A fish pond is a rare treat — at most one per farm platmap, and only where there's surface water. */
	private final static double oddsOfFishPond = Odds.oddsVeryUnlikely;

	public FarmContext(CityWorldGenerator generator) {
		super(generator);

		oddsOfIsolatedLots = Odds.oddsLikely;

		setSchematicFamily(SchematicFamily.FARM);
	}

	@Override
	public void populateMap(CityWorldGenerator generator, PlatMap platmap) {
		// a shopping mall claims its footprint and car parks first, if this is its region's site (Plats/Urban/Mall)
		me.daddychurchill.CityWorld.Plats.Urban.Mall.place(generator, platmap);


		// now add our stuff
		Odds platmapOdds = platmap.getOddsGenerator();
		ShapeProvider shapeProvider = generator.shapeProvider;
		boolean housePlaced = false;
		boolean barnPlaced = false;
		boolean waterTowerPlaced = false;
		boolean fishPondPlaced = false;
		boolean wellPlaced = false;
		int lastX = 0, lastZ = 0;

		// where do we begin?
		int originX = platmap.originX;
		int originZ = platmap.originZ;

		// clean up the platmap of singletons and odd road structures
		for (int x = 0; x < PlatMap.Width; x++) {
			for (int z = 0; z < PlatMap.Width; z++) {
				PlatLot current = platmap.getLot(x, z);

				// something here?
				if (current == null) {

					// but there aren't neighbors
					if (!platmap.isEmptyLot(x - 1, z) && !platmap.isEmptyLot(x + 1, z) && !platmap.isEmptyLot(x, z - 1)
							&& !platmap.isEmptyLot(x, z + 1))
						platmap.recycleLot(x, z);
				}

				// look for singleton nature and roundabouts
				else {

					// if a single natural thing is here but surrounded by four "things"
					if (current.style == LotStyle.NATURE && platmap.isEmptyLot(x - 1, z) && platmap.isEmptyLot(x + 1, z)
							&& platmap.isEmptyLot(x, z - 1) && platmap.isEmptyLot(x, z + 1))
						platmap.emptyLot(x, z);

						// get rid of roundabouts
					else if (current.style == LotStyle.ROUNDABOUT) {
						platmap.paveLot(x, z, false);
						platmap.emptyLot(x - 1, z - 1);
						platmap.emptyLot(x - 1, z + 1);
						platmap.emptyLot(x + 1, z - 1);
						platmap.emptyLot(x + 1, z + 1);
						// ...and its four arms are plain streets again. Left as a roundabout's, they drew no centre
						// line and no kerb (a ring has neither), so every farm district had a bare stretch each
						// side of such a crossroads (owner, 2026-11-28 and 30: "missing kerb - and road lines?").
						// In a world made with 7.4: an older one keeps its roads as they were drawn.
						if (generator.buildingKinds)
							for (int[] arm : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } })
								if (platmap.inBounds(x + arm[0], z + arm[1])
										&& platmap.getLot(x + arm[0], z + arm[1]) instanceof me.daddychurchill.CityWorld.Plats.RoadLot) {
									platmap.emptyLot(x + arm[0], z + arm[1]);
									platmap.paveLot(x + arm[0], z + arm[1], false);
								}
					}
				}
			}
		}

		// let the user add their stuff first
		populateSchematics(generator, platmap);
//		getSchematics(generator).populate(generator, platmap);

		// backfill with farms and a single house
		for (int x = 0; x < PlatMap.Width; x++) {
			for (int z = 0; z < PlatMap.Width; z++) {
				PlatLot current = platmap.getLot(x, z);
				if (current == null) {

					// farm house here?
					if (!housePlaced && platmapOdds.playOdds(oddsOfFarmHouse) && generator.getSettings().includeHouses) {
						housePlaced = platmap.setLot(x, z,
								getHouseLot(generator, platmap, platmapOdds, originX + x, originZ + z));

						// barn here?
					} else if (!barnPlaced && platmapOdds.playOdds(oddsOfBarn) && generator.getSettings().includeBuildings) {
						barnPlaced = platmap.setLot(x, z,
								getBarnLot(generator, platmap, platmapOdds, originX + x, originZ + z));

						// barn here?
					} else if (!waterTowerPlaced && platmapOdds.playOdds(oddsOfWaterTower)
							&& generator.getSettings().includeBuildings) {
						waterTowerPlaced = platmap.setLot(x, z,
								getWaterTowerLot(generator, platmap, platmapOdds, originX + x, originZ + z));

						// a rare fish pond (needs surface water and the shops/job-block dressing on)
					} else if (!fishPondPlaced && generator.getSettings().includeShops
							&& generator.getSettings().includeAbovegroundFluids
							&& platmapOdds.playOdds(oddsOfFishPond)) {
						fishPondPlaced = platmap.setLot(x, z,
								new FishPondLot(platmap, originX + x, originZ + z));

						// a farmyard with a well (Ed's "Barns and Wells": the barns were already here)
					} else if (!wellPlaced && generator.getSettings().includeBuildings
							&& platmapOdds.playOdds(oddsOfWell)) {
						wellPlaced = platmap.setLot(x, z,
								new me.daddychurchill.CityWorld.Plats.Rural.FarmyardWellLot(platmap, originX + x, originZ + z));

						// place the farm
					} else {

						// place the farm
						current = getFarmLot(generator, platmap, platmapOdds, originX + x, originZ + z);

						// see if the previous chunk is the same type
						PlatLot previous = null;
						if (x > 0 && current.isConnectable(platmap.getLot(x - 1, z))) {
							previous = platmap.getLot(x - 1, z);
						} else if (z > 0 && current.isConnectable(platmap.getLot(x, z - 1))) {
							previous = platmap.getLot(x, z - 1);
						}

						// if there was a similar previous one then copy it... maybe
						if (previous != null
								&& !shapeProvider.isIsolatedLotAt(originX + x, originZ + z, oddsOfIsolatedLots)) {
							current.makeConnected(previous);
						}

						// remember what we did
						platmap.setLot(x, z, current);

						// remember the last place
						lastX = x;
						lastZ = z;
					}
				}
			}
		}

		// did we miss out placing the farm house?
		if (!housePlaced && platmap.isEmptyLot(lastX, lastZ) && generator.getSettings().includeHouses) {
			platmap.setLot(lastX, lastZ,
					getHouseLot(generator, platmap, platmapOdds, originX + lastX, originZ + lastZ));
		}
	}

	@Override
	protected PlatLot getBackfillLot(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
		return getFarmLot(generator, platmap, odds, chunkX, chunkZ);
	}

	protected PlatLot getFarmLot(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
		return new FarmLot(platmap, chunkX, chunkZ);
	}

	protected PlatLot getHouseLot(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
		return new HouseLot(platmap, chunkX, chunkZ);
	}

	private PlatLot getBarnLot(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX, int chunkZ) {
		return new BarnLot(platmap, chunkX, chunkZ);
	}

	private PlatLot getWaterTowerLot(CityWorldGenerator generator, PlatMap platmap, Odds odds, int chunkX,
			int chunkZ) {
		return new WaterTowerLot(platmap, chunkX, chunkZ);
	}

	public void validateMap(CityWorldGenerator generator, PlatMap platmap) {
	}
}
