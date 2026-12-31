package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.Nature.BunkerLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.FactoryWithStuff;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.Surroundings;

public class FactoryBuildingLot extends IndustrialBuildingLot {

	private static final RoomProvider contentsStuff = new FactoryWithStuff();

	private final static double oddsOfSimilarContent = Odds.oddsUnlikely;

	private enum ContentStyle {
		BUILDING_SMOKESTACK, BUILDING_OFFICE, SIMPLE_TANK, STACKED_STUFF, SIMPLE_PIT, BUNKER_RECALL, BUNKER_TANK,
		BUNKER_QUAD, BUNKER_BALLS, BUNKER_GROWING
	}// , BUNKER_FLOORED};

	private ContentStyle contentStyle;

	private enum WallStyle {
		BUILDING, METAL_FENCE, WOOD_FENCE
	}// , STONE_FENCE};

	private WallStyle wallStyle;
	/** The yard's fences, one pick per platmap (a factory spans chunks; each chunk drawing its own gave one
	 *  yard two fences, owner 2026-09-19) — and copied across connected chunks like the wall style. */
	private Material yardFence;
	private Material yardWoodFence;
	private Material yardGate;

	public FactoryBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		yardFence = me.daddychurchill.CityWorld.Support.MaterialTags.pickSiteFence(platmap.getOddsGenerator());
		yardWoodFence = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
				me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_FARM_FENCE, platmap.getOddsGenerator(), Material.SPRUCE_FENCE);
		yardGate = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
				me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_GATE, platmap.getOddsGenerator(), Material.SPRUCE_FENCE_GATE);

		firstFloorHeight = DataContext.FloorHeight * (chunkOdds.getRandomInt(3) + 3);

		// (8.2, worlds stamped 82) of the yards with a fence three in four have a metal one (cities.lots.metalFences):
		// it was one in two, and wooden fences stood all over an industrial district (owner, 2026-12-29). By the
		// yard's place, not the lot's dice, whose next throws stay as they were
		if (platmap.generator.flatWalls && (wallStyle == WallStyle.METAL_FENCE || wallStyle == WallStyle.WOOD_FENCE))
			wallStyle = new Odds(me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(platmap.generator.getWorldSeed(),
					0x59415244L, chunkX, chunkZ)).playOdds(platmap.generator.getSettings().cities.lots().metalFences())
							? WallStyle.METAL_FENCE : WallStyle.WOOD_FENCE;
	}

	/** (8.2, worlds stamped 82) What each part of the hall is for: Support/FactoryFitter. Null: as it was before. */
	private static me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Factories plan(CityWorldGenerator generator) {
		var set = generator.getSettings().interiors.factories();
		return generator.flatWalls && set.planned() ? set : null;
	}

	@Override
	protected me.daddychurchill.CityWorld.Support.DepotFitter.Goods stored() {
		return me.daddychurchill.CityWorld.Support.DepotFitter.Goods.MATERIALS;
	}

	/** Racks in rows, or on a fenced yard pallets: a warehouse's floor under the walks between the halls. */
	private void generateStore(CityWorldGenerator generator, RealBlocks chunk, int floorAt, int headroom, int insetNS,
			int insetWE, Surroundings heights, Material wall) {
		var site = new me.daddychurchill.CityWorld.Plats.WorkFloors.Site(0, 1, floorAt, headroom, insetNS, insetWE,
				StairWell.NONE, StairWell.NONE, false, heights, java.util.List.of(), false);
		var floor = me.daddychurchill.CityWorld.Plats.WorkFloors.store(generator, this, chunk, site, wallStyle != WallStyle.BUILDING);
		if (floor != null)
			me.daddychurchill.CityWorld.Plats.WorkFloors.draw(generator, this, chunk, floor, site, wall, Material.of("minecraft:iron_door"));
	}

	@Override
	protected void calculateOptions(DataContext context) {
		super.calculateOptions(context);

		// how do the walls inset?
		insetWallWE = 1;
		insetWallNS = 1;

		// what about the ceiling?
		insetCeilingWE = insetWallWE;
		insetCeilingNS = insetWallNS;

		// nudge in a bit more as we go up
		insetInsetMidAt = 1;
		insetInsetHighAt = 1;
		insetStyle = InsetStyle.STRAIGHT;

		contentStyle = pickContentStyle(chunkOdds);
		wallStyle = pickWallStyle(chunkOdds);
	}

	private ContentStyle pickContentStyle(Odds odds) {
		ContentStyle[] values = ContentStyle.values();
		return values[odds.getRandomInt(values.length)];
	}

	private WallStyle pickWallStyle(Odds odds) {
		WallStyle[] values = WallStyle.values();
		return values[odds.getRandomInt(values.length)];
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return Math.max(super.getTopY(generator, blockYs, x, z),
				generator.structureLevel + DataContext.FloorHeight * 10);
	}

	@Override
	protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
		return blockY < generator.structureLevel - 10;
	}

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof FactoryBuildingLot) {
			FactoryBuildingLot relativebuilding = (FactoryBuildingLot) relative;

			// any other bits
			firstFloorHeight = relativebuilding.firstFloorHeight;
			wallStyle = relativebuilding.wallStyle;
			yardFence = relativebuilding.yardFence;
			yardWoodFence = relativebuilding.yardWoodFence;
			yardGate = relativebuilding.yardGate;

			if (chunkOdds.playOdds(oddsOfSimilarContent))
				contentStyle = relativebuilding.contentStyle;
		}

		return result;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new FactoryBuildingLot(platmap, chunkX, chunkZ);
	}

	@Override
	protected InteriorStyle pickInteriorStyle() {
		return InteriorStyle.EMPTY;
	}

	/** A factory's shell is its own (a hall, a fenced yard, tanks): only the kind built as a building takes trim. */
	@Override
	protected void drawTrim(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y, int insetNS,
			int insetWE, int floor, boolean allowRounded, Surroundings heights) {
		if (wallStyle == WallStyle.BUILDING)
			super.drawTrim(generator, chunk, context, y, insetNS, insetWE, floor, allowRounded, heights);
	}

	@Override
	protected void drawExteriorParts(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, int insetNS, int insetWE, int floor, boolean onTopFloor, boolean inMiddleSection,
			CornerWallStyle cornerStyle, boolean allowRounded, boolean outsetEffect, Material wallMaterial,
			Material glassMaterial, Surroundings heights) {

		switch (wallStyle) {
		case BUILDING:
			super.drawExteriorParts(generator, byteChunk, context, y1, height, insetNS, insetWE, floor, onTopFloor,
					inMiddleSection, cornerStyle, allowRounded, outsetEffect, wallMaterial, glassMaterial, heights);
			break;
		case METAL_FENCE:
			drawFence(generator, byteChunk, context, 0, y1, 0, heights, yardFence, 3);
			break;
		case WOOD_FENCE:
			drawFence(generator, byteChunk, context, 0, y1, 0, heights, yardWoodFence, 2, yardGate);
			break;
		}
	}

	@Override
	protected void drawCeilings(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, int insetNS, int insetWE, boolean allowRounded, boolean outsetEffect, boolean onRoof,
			Material ceilingMaterial, Surroundings heights) {

		switch (wallStyle) {
		case BUILDING:
			super.drawCeilings(generator, byteChunk, context, y1, height, insetNS, insetWE, allowRounded, outsetEffect,
					onRoof, ceilingMaterial, heights);
			break;
		default:
			// nop
			break;
		}
	}

	@Override
	protected void drawRoof(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y1, int insetNS,
			int insetWE, int floor, boolean allowRounded, Material material, Surroundings heights) {

		switch (wallStyle) {
		case BUILDING:
			super.drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, material, heights);
			break;
		default:
			// nop
			break;
		}
	}

	@Override
	protected void drawRoof(CityWorldGenerator generator, RealBlocks chunk, DataContext context, int y1, int insetNS,
			int insetWE, int floor, boolean allowRounded, boolean outsetEffect, Material material, Surroundings heights,
			RoofStyle thisStyle, RoofFeature thisFeature) {
		switch (wallStyle) {
		case BUILDING:
			super.drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, outsetEffect, material,
					heights, thisStyle, thisFeature);
			break;
		default:
			// nop
			break;
		}
	}

	@Override
	protected void drawInteriorParts(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			RoomProvider rooms, int floor, int floorAt, int floorHeight, int insetNS, int insetWE, boolean allowRounded,
			Material materialWall, Material materialGlass, StairWell stairLocation, Material materialStair,
			Material materialStairWall, Material materialPlatform, boolean drawStairWall, boolean drawStairs,
			boolean topFloor, boolean singleFloor, Surroundings heights) {

		// factories bypass the standard interior path, so they missed the lighting pass entirely
		// (playtested: pitch dark halls)
		lightInterior(generator, chunk, floorAt, floorHeight, insetNS, insetWE);

		if (singleFloor) {
			int groundY = generator.structureLevel + 2;
			int skywalkHeight = firstFloorHeight / 2;
			int skywalkAt = groundY + skywalkHeight;
			int roofAt = skywalkAt + skywalkHeight;
			int extendedAt = ((roofAt - groundY) / 2) * 3 + groundY;
			boolean skyWalks = heights.adjacentNeighbors();

			Material airMat = generator.shapeProvider.findAtmosphereMaterialAt(generator, groundY);
			Material wallMat = generator.materialProvider.deOre(generator.materialProvider
					.itemsSelectMaterial_FactoryInsides.getRandomMaterial(chunkOdds, Material.SMOOTH_STONE), chunkOdds);
			Material officeMat = generator.materialProvider.deOre(generator.materialProvider
					.itemsSelectMaterial_FactoryInsides.getRandomMaterial(chunkOdds, Material.SMOOTH_STONE), chunkOdds);
			Material supportMat = generator.materialProvider.deOre(generator.materialProvider
					.itemsSelectMaterial_FactoryInsides.getRandomMaterial(chunkOdds, Material.CLAY), chunkOdds);
			Material smokestackMat = generator.materialProvider.deOre(generator.materialProvider
					.itemsSelectMaterial_FactoryInsides.getRandomMaterial(chunkOdds, Material.CLAY), chunkOdds);
			wallMat = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
					me.daddychurchill.CityWorld.Support.Palettes.Part.FACTORY_WALL, "industrial", chunkX, chunkZ, wallMat);
			officeMat = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
					me.daddychurchill.CityWorld.Support.Palettes.Part.FACTORY_OFFICE, "industrial", chunkX, chunkZ, officeMat);
			supportMat = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
					me.daddychurchill.CityWorld.Support.Palettes.Part.FACTORY_SUPPORT, "industrial", chunkX, chunkZ, supportMat);
			smokestackMat = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
					me.daddychurchill.CityWorld.Support.Palettes.Part.FACTORY_SMOKESTACK, "industrial", chunkX, chunkZ, smokestackMat);
			Material fluidMat = generator.materialProvider.itemsSelectMaterial_FactoryTanks.getRandomMaterial(chunkOdds,
					Material.WATER);
			// With fluids enabled, tanks hold CHEMICALS — the #cityworld:build/chemicals palette
			// (concrete powders, water, lava, plus whatever fluids a mod tags in). With fluids
			// off (APOCALYPSE), the old dry palette stays: dried-out residue.
			if (generator.getSettings().includeAbovegroundFluids)
				fluidMat = generator.materialProvider.itemsSelectMaterial_Chemicals.getRandomMaterial(chunkOdds,
						Material.WATER);

			ContentStyle contentStyle = this.contentStyle;
			var plan = plan(generator);
			if (plan != null) {
				if (wallStyle == WallStyle.BUILDING)
					contentStyle = switch (me.daddychurchill.CityWorld.Support.FactoryFitter.work(generator, chunkX, chunkZ, heights, plan)) {
					case CONTROL -> ContentStyle.BUILDING_OFFICE;
					case LINE -> null;
					case TANK -> ContentStyle.SIMPLE_TANK;
					case PIT -> ContentStyle.SIMPLE_PIT;
					case SMOKESTACK -> ContentStyle.BUILDING_SMOKESTACK;
					case STORE -> ContentStyle.STACKED_STUFF;
					};
				Material chemical = me.daddychurchill.CityWorld.Support.FactoryFitter.chemical(generator, getConnectedKey(), plan.chemicals());
				if (chemical != null)
					fluidMat = chemical;
			}
			if (contentStyle == null) {
				if (skyWalks)
					generateSkyWalkCross(generator, chunk, heights, skywalkAt, roofAt);
				me.daddychurchill.CityWorld.Support.FactoryFitter.lines(generator, chunk, groundY, getConnectedKey(), heights);
			} else
			switch (contentStyle) {
			case BUILDING_SMOKESTACK:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				generateSmokeStackArea(generator, chunk, heights, groundY, skywalkAt, roofAt, officeMat, smokestackMat);
				break;
			case BUILDING_OFFICE:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				generateOfficeArea(generator, chunk, groundY, skywalkAt, officeMat);
				break;
			case SIMPLE_PIT:
				if (skyWalks)
					generateSkyWalkCross(generator, chunk, heights, skywalkAt, roofAt);
				generatePitArea(generator, chunk, heights, groundY, skywalkAt, roofAt, airMat, wallMat, fluidMat);
				break;
			case SIMPLE_TANK:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				generateTankArea(generator, chunk, heights, groundY, skywalkAt, roofAt, wallMat, supportMat, fluidMat);
				break;
			case STACKED_STUFF:
				if (skyWalks)
					generateSkyWalkCross(generator, chunk, heights, skywalkAt, roofAt);
				if (plan != null)
					generateStore(generator, chunk, groundY, skywalkAt - groundY, insetNS, insetWE, heights, materialWall);
				else
					generateStuffArea(generator, chunk, heights, groundY, skywalkAt, roofAt);
				break;
			case BUNKER_RECALL:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				if (wallStyle == WallStyle.BUILDING)
					BunkerLot.generateRecallBunker(generator, context, chunk, chunkOdds, groundY, roofAt);
				else
					BunkerLot.generateRecallBunker(generator, context, chunk, chunkOdds, groundY, extendedAt);
				break;
			case BUNKER_TANK:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				if (wallStyle == WallStyle.BUILDING)
					BunkerLot.generateTankBunker(generator, context, chunk, chunkOdds, groundY, roofAt - 2);
				else
					BunkerLot.generateTankBunker(generator, context, chunk, chunkOdds, groundY, extendedAt);
				break;
			case BUNKER_BALLS:
				if (skyWalks)
					generateSkyWalkCross(generator, chunk, heights, skywalkAt, roofAt);
				if (wallStyle == WallStyle.BUILDING)
					BunkerLot.generateBallsyBunker(generator, context, chunk, chunkOdds, groundY, roofAt);
				else
					BunkerLot.generateBallsyBunker(generator, context, chunk, chunkOdds, groundY, extendedAt);
				break;
			case BUNKER_QUAD:
				if (skyWalks)
					generateSkyWalkCross(generator, chunk, heights, skywalkAt, roofAt);
				if (wallStyle == WallStyle.BUILDING)
					BunkerLot.generateQuadBunker(generator, context, chunk, chunkOdds, groundY - 2, roofAt);
				else
					BunkerLot.generateQuadBunker(generator, context, chunk, chunkOdds, groundY - 2, extendedAt);
				break;
//			case BUNKER_FLOORED:
//				if (skyWalks)
//  				generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
//				if (wallStyle == WallStyle.BUILDING)
//					BunkerLot.generateFlooredBunker(generator, context, chunk, chunkOdds, groundY, roofAt);
//				else
//					BunkerLot.generateFlooredBunker(generator, context, chunk, chunkOdds, groundY, extendedAt);
//				break;
			case BUNKER_GROWING:
				if (skyWalks)
					generateSkyWalkBits(generator, chunk, heights, skywalkAt, roofAt);
				if (wallStyle == WallStyle.BUILDING)
					BunkerLot.generateGrowingBunker(generator, context, chunk, chunkOdds, groundY, roofAt);
				else
					BunkerLot.generateGrowingBunker(generator, context, chunk, chunkOdds, groundY, extendedAt);
				break;
			}
		}
	
		// The factory's own interior pass bypassed the standard one, and with it the street doors — a
		// factory never had a way in (owner, 2026-09-19: "industrial factories without any door at
		// all"). A walled factory gets them now; a fenced yard's shed is a bunker piece with its own way in.
		if (wallStyle == WallStyle.BUILDING)
			drawExteriorDoors(generator, chunk, context, floor, floorAt, floorHeight, insetNS, insetWE, allowRounded,
					materialWall, materialGlass, stairLocation, heights);
	}

	private void generateOfficeArea(CityWorldGenerator generator, RealBlocks chunk, int groundY, int skywalkAt,
			Material officeMat) {
		// bottom floor
		chunk.setWalls(3, 13, groundY, groundY + 1, 3, 13, officeMat);
		chunk.setWalls(3, 13, groundY + 1, groundY + 2, 3, 13, Material.GLASS_PANE);
		chunk.setWalls(3, 13, groundY + 2, skywalkAt, 3, 13, officeMat);
		chunk.setBlocks(3, 13, skywalkAt, 3, 13, officeMat);
		generateOpenings(chunk, groundY);
		boolean planned = plan(generator) != null;
		if (!planned)
			fitControlRoom(generator, chunk, groundY);
		generator.spawnProvider.spawnBeing(generator, chunk, chunkOdds, 7, groundY, 7);

		// room for middle floor?
		if (groundY + aboveFloorHeight <= skywalkAt - aboveFloorHeight) {
			int secondY = groundY + aboveFloorHeight;
			chunk.setBlocks(3, 13, secondY, 3, 13, officeMat);
			chunk.setWalls(3, 13, secondY + 2, secondY + 3, 3, 13, Material.GLASS_PANE);
		}

		// top floor at skywalk level
		chunk.setWalls(3, 13, skywalkAt + 1, skywalkAt + 2, 3, 13, officeMat);
		chunk.setWalls(3, 13, skywalkAt + 2, skywalkAt + 3, 3, 13, Material.GLASS_PANE);
		chunk.setWalls(3, 13, skywalkAt + 3, skywalkAt + 4, 3, 13, officeMat);
		chunk.setBlocks(3, 13, skywalkAt + 4, 3, 13, officeMat);
		generateOpenings(chunk, skywalkAt + 1);
		if (!planned)
			fitControlRoom(generator, chunk, skywalkAt + 1);
		generator.spawnProvider.spawnBeing(generator, chunk, chunkOdds, 7, skywalkAt + 1, 7);

		chunk.setBlocks(5, groundY, skywalkAt + 2, 5, officeMat);
		chunk.setLadder(5, groundY, skywalkAt + 2, 6, BlockFace.SOUTH); // fixed
		if (planned) { // after the ladder, whose cells are then taken
			me.daddychurchill.CityWorld.Support.FactoryFitter.office(generator, chunk, groundY, false);
			me.daddychurchill.CityWorld.Support.FactoryFitter.office(generator, chunk, skywalkAt + 1, true);
		}
	}

	/** The control-room fit for the factory's glass inner office (playtested empty): a console
	 *  bank along the north wall — panel faces, indicator lamps, the odd screen — with operator
	 *  chairs facing it. All vanilla except the pooled computer, which no-ops without a mod. */
	private void fitControlRoom(CityWorldGenerator generator, RealBlocks chunk, int y) {
		Material computer = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
				me.daddychurchill.CityWorld.Support.FurnitureTags.COMPUTER, chunkOdds);
		for (int x = 5; x <= 10; x++) {
			if (!chunk.isEmpty(x, y, 4))
				continue;
			chunk.setBlock(x, y, 4, Material.CHISELED_QUARTZ_BLOCK);
			switch (chunkOdds.getRandomInt(4)) {
			case 0 -> chunk.setBlock(x, y + 1, 4, Material.IRON_BLOCK); // panel housing
			case 1 -> chunk.setBlock(x, y + 1, 4, Material.CHISELED_QUARTZ_BLOCK);
			case 2 -> {
				if (computer != null)
					chunk.setBlock(x, y + 1, 4, computer, me.daddychurchill.CityWorld.Support.FurnitureTags
							.facingFor(computer, BlockFace.SOUTH));
				else
					chunk.setBlock(x, y + 1, 4, Material.REDSTONE_LAMP);
			}
			default -> chunk.setBlock(x, y + 1, 4, Material.REDSTONE_LAMP);
			}
		}
		Material chair = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
				me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR, chunkOdds);
		if (chair != null) {
			if (chunk.isEmpty(6, y, 6))
				chunk.setBlock(6, y, 6, chair, me.daddychurchill.CityWorld.Support.FurnitureTags
						.facingFor(chair, BlockFace.NORTH));
			if (chunk.isEmpty(9, y, 6))
				chunk.setBlock(9, y, 6, chair, me.daddychurchill.CityWorld.Support.FurnitureTags
						.facingFor(chair, BlockFace.NORTH));
		}
	}

	private void generateSmokeStackArea(CityWorldGenerator generator, RealBlocks chunk, Surroundings heights,
			int groundY, int skywalkAt, int roofAt, Material officeMat, Material smokestackMat) {
		chunk.setWalls(3, 13, groundY, skywalkAt - 1, 3, 13, officeMat);
		chunk.setWalls(4, 12, skywalkAt - 1, skywalkAt, 4, 12, officeMat);
		chunk.setBlocks(3, 13, skywalkAt, 3, 13, officeMat);
		generateOpenings(chunk, groundY);

		int smokestackY1 = skywalkAt + firstFloorHeight;
		int smokestackY2 = smokestackY1 + chunkOdds.calcRandomRange(4, firstFloorHeight - 3);
		int smokestackY3 = smokestackY2 + chunkOdds.calcRandomRange(4, firstFloorHeight - 3);

		chunk.setBlocks(6, 10, groundY - 3, 6, 10, smokestackMat);
		chunk.clearBlocks(6, 10, groundY - 2, smokestackY1, 6, 10);
		chunk.setWalls(5, 11, groundY - 2, groundY, 5, 11, smokestackMat);
		chunk.setBlocks(6, 10, groundY - 2, 6, 10, Material.NETHERRACK);
		chunk.setWalls(5, 11, groundY, groundY + 6, 5, 11, smokestackMat);

		chunk.setBlock(8, groundY + 1, 5, Material.RED_STAINED_GLASS_PANE, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlock(7, groundY + 1, 10, Material.RED_STAINED_GLASS_PANE, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlock(5, groundY + 1, 8, Material.RED_STAINED_GLASS_PANE, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.setBlock(10, groundY + 1, 7, Material.RED_STAINED_GLASS_PANE, BlockFace.NORTH, BlockFace.SOUTH);

		// too bad I have to goof it up now
		if (buildingsDecay(generator)) {
			if (chunkOdds.playOdds(Odds.oddsLikely)) {
				chunk.setCircle(8, 8, 2, groundY + 6, smokestackY1, smokestackMat);
				chunk.pepperBlocks(5, 11, groundY, smokestackY1, 5, 11, chunkOdds, Odds.oddsPrettyUnlikely,
						Odds.oddsSomewhatUnlikely, Material.AIR);
				if (chunkOdds.playOdds(Odds.oddsSomewhatLikely)) {
					chunk.setWalls(6, 10, smokestackY1, smokestackY2, 6, 10, smokestackMat);
					chunk.pepperBlocks(6, 10, smokestackY1, smokestackY2, 6, 10, chunkOdds, Odds.oddsSomewhatUnlikely,
							Odds.oddsLikely, Material.AIR);
					if (chunkOdds.playOdds(Odds.oddsSomewhatUnlikely)) {
						chunk.setCircle(8, 8, 1, smokestackY2, smokestackY3, smokestackMat);
						chunk.pepperBlocks(7, 9, smokestackY2, smokestackY3, 7, 9, chunkOdds, Odds.oddsLikely,
								Odds.oddsExtremelyLikely, Material.AIR);
					}
				}
			}

		} else {
			boolean onFire = chunkOdds.playOdds(Odds.oddsPrettyLikely);
			if (onFire)
				chunk.setBlocks(6, 10, groundY - 1, 6, 10, Material.FIRE);

			chunk.setCircle(8, 8, 2, groundY + 6, smokestackY1, smokestackMat);
			chunk.setWalls(6, 10, smokestackY1, smokestackY2, 6, 10, smokestackMat);
			chunk.setCircle(8, 8, 1, smokestackY2, smokestackY3, smokestackMat);

			if (onFire) {
				chunk.setBlock(7, smokestackY3 - 2, 7, Material.CAMPFIRE);
				chunk.setBlock(8, smokestackY3 - 2, 8, Material.CAMPFIRE);
//				chunk.pepperBlocks(7, 9, smokestackY3 - 2, smokestackY3 + 6, 7, 9, chunkOdds, Material.COBWEB);
			}
		}
	}

	private void generateStuffArea(CityWorldGenerator generator, RealBlocks chunk, Surroundings heights, int groundY,
			int skywalkAt, int roofAt) {
		generateStuff(generator, chunk, 2, groundY, 2, 3, 3);
		if (heights.toNorth())
			generateStuff(generator, chunk, 6, groundY, 2, 4, 3);
		generateStuff(generator, chunk, 11, groundY, 2, 3, 3);

		if (heights.toWest())
			generateStuff(generator, chunk, 2, groundY, 6, 3, 4);
		generateStuff(generator, chunk, 6, groundY, 6, 4, 4);
		if (heights.toEast())
			generateStuff(generator, chunk, 11, groundY, 6, 3, 4);

		generateStuff(generator, chunk, 2, groundY, 11, 3, 3);
		if (heights.toSouth())
			generateStuff(generator, chunk, 6, groundY, 11, 4, 3);
		generateStuff(generator, chunk, 11, groundY, 11, 3, 3);

//			chunk.setWool(3, 5, groundY, skywalkAt + chunkOdds.getRandomInt(5), 3, 5, chunkOdds.getRandomColor());
//			chunk.setWool(11, 13, groundY, skywalkAt + chunkOdds.getRandomInt(5), 3, 5, chunkOdds.getRandomColor());
//			chunk.setWool(3, 5, groundY, skywalkAt + chunkOdds.getRandomInt(5), 11, 13, chunkOdds.getRandomColor());
//			chunk.setWool(11, 13, groundY, skywalkAt + chunkOdds.getRandomInt(5), 11, 13, chunkOdds.getRandomColor());
//			
//			if (!neighborFloors.toNorth())
//				chunk.setWool(7, 9, groundY, skywalkAt + chunkOdds.getRandomInt(5), 3, 5, chunkOdds.getRandomColor());
//			if (!neighborFloors.toSouth())
//				chunk.setWool(7, 9, groundY, skywalkAt + chunkOdds.getRandomInt(5), 11, 13, chunkOdds.getRandomColor());
//			if (!neighborFloors.toWest())
//				chunk.setWool(3, 5, groundY, skywalkAt + chunkOdds.getRandomInt(5), 7, 9, chunkOdds.getRandomColor());
//			if (!neighborFloors.toEast())
//				chunk.setWool(11, 13, groundY, skywalkAt + chunkOdds.getRandomInt(5), 7, 9, chunkOdds.getRandomColor());
//			
	}

	private void generateTankArea(CityWorldGenerator generator, RealBlocks chunk, Surroundings heights, int groundY,
			int skywalkAt, int roofAt, Material wallMat, Material supportMat, Material fluidMat) {
		int topOfTank = skywalkAt + 2;
		int bottomOfTank = groundY + 4;
		int tankLevel = topOfTank - chunkOdds.getRandomInt(3) - 1;

		chunk.setCircle(8, 8, 4, bottomOfTank - 1, wallMat, true);
		chunk.setCircle(8, 8, 4, bottomOfTank, tankLevel, fluidMat, true);
		chunk.setCircle(8, 8, 4, bottomOfTank, topOfTank, wallMat); // put the wall up quick!

		chunk.setBlocks(4, 6, groundY, bottomOfTank + 1, 4, 6, supportMat);
		chunk.setBlocks(10, 12, groundY, bottomOfTank + 1, 4, 6, supportMat);
		chunk.setBlocks(4, 6, groundY, bottomOfTank + 1, 10, 12, supportMat);
		chunk.setBlocks(10, 12, groundY, bottomOfTank + 1, 10, 12, supportMat);
		var plan = plan(generator);
		if (plan != null) {
			if (plan.sightGlass())
				me.daddychurchill.CityWorld.Support.FactoryFitter.sightGlass(chunk, 8, 8, 4, bottomOfTank + 1, topOfTank - 1, wallMat);
			// the pipe down from it, and the cabinet its pumps are worked from
			chunk.setBlocks(7, groundY, bottomOfTank - 1, 7, Material.IRON_BARS);
			me.daddychurchill.CityWorld.Support.FactoryFitter.valves(generator, chunk, 8, groundY, 7, BlockFace.EAST);
		}
	}

	private void generatePitArea(CityWorldGenerator generator, RealBlocks chunk, Surroundings heights, int groundY,
			int skywalkAt, int roofAt, Material airMat, Material wallMat, Material fluidMat) {
		int topOfPit = groundY + 1;
		int bottomOfPit = topOfPit - 6;
		int pitLevel = topOfPit - chunkOdds.getRandomInt(3) - 1;

		chunk.setCircle(8, 8, 4, bottomOfPit - 1, wallMat, true);
		chunk.setCircle(8, 8, 4, bottomOfPit, topOfPit, airMat, true);
		chunk.setCircle(8, 8, 4, bottomOfPit, pitLevel, fluidMat, true);
		chunk.setCircle(8, 8, 4, bottomOfPit, topOfPit, wallMat); // put the wall up quick!
	}

	private void generateStuff(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z, int width,
			int depth) {
		contentsStuff.drawFixtures(generator, chunk, chunkOdds, 1, x, y, z, width, DataContext.FloorHeight, depth,
				BlockFace.NORTH, Material.STONE, Material.GLASS);
	}

	private void generateOpenings(RealBlocks chunk, int y) {
		chunk.clearBlocks(7 + chunkOdds.getRandomInt(2), y, y + 2, 3);
		chunk.clearBlocks(7 + chunkOdds.getRandomInt(2), y, y + 2, 12);
		chunk.clearBlocks(3, y, y + 2, 7 + chunkOdds.getRandomInt(2));
		chunk.clearBlocks(12, y, y + 2, 7 + chunkOdds.getRandomInt(2));
	}

	private void generateSkyWalkBits(CityWorldGenerator generator, RealBlocks chunk, Surroundings neighbors,
			int skywalkAt, int roofAt) {
		boolean doNorthward = neighbors.toNorth();
		boolean doSouthward = neighbors.toSouth();
		boolean doWestward = neighbors.toWest();
		boolean doEastward = neighbors.toEast();

		if (doNorthward) {
			generateSkyWalkBitsN(chunk, 6, 0, skywalkAt);
			if (wallStyle != WallStyle.BUILDING) {
				chunk.setBlocks(7, 9, generator.structureLevel + 2, skywalkAt, 0, 1, wallMaterial);
				generateLadder(chunk, 6, generator.structureLevel, skywalkAt, 0, BlockFace.WEST); // fixed
			}
		}
		if (doSouthward) {
			generateSkyWalkBitsS(chunk, 6, 12, skywalkAt);
			if (wallStyle != WallStyle.BUILDING) {
				chunk.setBlocks(7, 9, generator.structureLevel + 2, skywalkAt, 15, 16, wallMaterial);
				generateLadder(chunk, 9, generator.structureLevel, skywalkAt, 15, BlockFace.EAST); // fixed
			}
		}
		if (doWestward) {
			generateSkyWalkBitsW(chunk, 0, 6, skywalkAt);
			if (wallStyle != WallStyle.BUILDING) {
				chunk.setBlocks(0, 1, generator.structureLevel + 2, skywalkAt, 7, 9, wallMaterial);
				generateLadder(chunk, 0, generator.structureLevel, skywalkAt, 6, BlockFace.NORTH); // fixed
			}
		}
		if (doEastward) {
			generateSkyWalkBitsE(chunk, 12, 6, skywalkAt);
			if (wallStyle != WallStyle.BUILDING) {
				chunk.setBlocks(15, 16, generator.structureLevel + 2, skywalkAt, 7, 9, wallMaterial);
				generateLadder(chunk, 15, generator.structureLevel, skywalkAt, 9, BlockFace.SOUTH); // fixed
			}
		}
	}

	private void generateSkyWalkBitsN(RealBlocks chunk, int x, int z, int skywalkAt) {
		chunk.setBlocks(x, x + 4, skywalkAt, z, z + 4, roofMaterial);
		chunk.setBlocks(x, x + 1, skywalkAt + 1, z, z + 3, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.setBlock(x, skywalkAt + 1, z + 3, Material.IRON_BARS, BlockFace.NORTH);
		chunk.setBlocks(x + 3, x + 4, skywalkAt + 1, z, z + 3, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.setBlock(x + 3, skywalkAt + 1, z + 3, Material.IRON_BARS, BlockFace.NORTH);
		chunk.setBlocks(x + 1, x + 2, skywalkAt - 1, z, z + 4, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH,
				BlockFace.EAST);
		chunk.setBlocks(x + 2, x + 3, skywalkAt - 1, z, z + 4, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH,
				BlockFace.WEST);
	}

	private void generateSkyWalkBitsS(RealBlocks chunk, int x, int z, int skywalkAt) {
		chunk.setBlocks(x, x + 4, skywalkAt, z, z + 4, roofMaterial);
		chunk.setBlock(x, skywalkAt + 1, z, Material.IRON_BARS, BlockFace.SOUTH);
		chunk.setBlocks(x, x + 1, skywalkAt + 1, z + 1, z + 4, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.setBlock(x + 3, skywalkAt + 1, z, Material.IRON_BARS, BlockFace.SOUTH);
		chunk.setBlocks(x + 3, x + 4, skywalkAt + 1, z + 1, z + 4, Material.IRON_BARS, BlockFace.NORTH,
				BlockFace.SOUTH);
		chunk.setBlocks(x + 1, x + 2, skywalkAt - 1, z, z + 4, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH,
				BlockFace.EAST);
		chunk.setBlocks(x + 2, x + 3, skywalkAt - 1, z, z + 4, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH,
				BlockFace.WEST);
	}

	private void generateSkyWalkBitsW(RealBlocks chunk, int x, int z, int skywalkAt) {
		chunk.setBlocks(x, x + 4, skywalkAt, z, z + 4, roofMaterial);
		chunk.setBlocks(x, x + 3, skywalkAt + 1, z, z + 1, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlock(x + 3, skywalkAt + 1, z, Material.IRON_BARS, BlockFace.WEST);
		chunk.setBlocks(x, x + 3, skywalkAt + 1, z + 3, z + 4, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlock(x + 3, skywalkAt + 1, z + 3, Material.IRON_BARS, BlockFace.WEST);
		chunk.setBlocks(x, x + 4, skywalkAt - 1, z + 1, z + 2, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST,
				BlockFace.SOUTH);
		chunk.setBlocks(x, x + 4, skywalkAt - 1, z + 2, z + 3, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST,
				BlockFace.NORTH);
	}

	private void generateSkyWalkBitsE(RealBlocks chunk, int x, int z, int skywalkAt) {
		chunk.setBlocks(x, x + 4, skywalkAt, z, z + 4, roofMaterial);
		chunk.setBlock(x, skywalkAt + 1, z, Material.IRON_BARS, BlockFace.EAST);
		chunk.setBlocks(x + 1, x + 4, skywalkAt + 1, z, z + 1, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlock(x, skywalkAt + 1, z + 3, Material.IRON_BARS, BlockFace.EAST);
		chunk.setBlocks(x + 1, x + 4, skywalkAt + 1, z + 3, z + 4, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlocks(x, x + 4, skywalkAt - 1, z + 1, z + 2, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST,
				BlockFace.SOUTH);
		chunk.setBlocks(x, x + 4, skywalkAt - 1, z + 2, z + 3, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST,
				BlockFace.NORTH);
	}

	private void generateSkyWalkCross(CityWorldGenerator generator, RealBlocks chunk, Surroundings neighbors,
			int skywalkAt, int roofAt) {
		boolean doNorthward = neighbors.toNorth();
		boolean doSouthward = neighbors.toSouth();
		boolean doWestward = neighbors.toWest();
		boolean doEastward = neighbors.toEast();

		if (doNorthward)
			generateSkyWalkNS(chunk, 6, 0, skywalkAt, roofAt);
		if (doSouthward)
			generateSkyWalkNS(chunk, 6, 10, skywalkAt, roofAt);
		if (doWestward)
			generateSkyWalkWE(chunk, 0, 6, skywalkAt, roofAt);
		if (doEastward)
			generateSkyWalkWE(chunk, 10, 6, skywalkAt, roofAt);

		chunk.setBlocks(6, 10, skywalkAt, 6, 10, ceilingMaterial);
		chunk.setBlocks(7, 9, skywalkAt - 1, 7, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST,
				BlockFace.WEST);
		if (doNorthward) {
			chunk.setBlock(7, skywalkAt - 1, 6, Material.IRON_BARS, BlockFace.EAST, BlockFace.SOUTH, BlockFace.NORTH);
			chunk.setBlock(8, skywalkAt - 1, 6, Material.IRON_BARS, BlockFace.WEST, BlockFace.SOUTH, BlockFace.NORTH);
		} else {
			chunk.setBlock(7, skywalkAt - 1, 6, Material.IRON_BARS, BlockFace.EAST, BlockFace.SOUTH);
			chunk.setBlock(8, skywalkAt - 1, 6, Material.IRON_BARS, BlockFace.WEST, BlockFace.SOUTH);
		}
		if (doSouthward) {
			chunk.setBlock(7, skywalkAt - 1, 9, Material.IRON_BARS, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(8, skywalkAt - 1, 9, Material.IRON_BARS, BlockFace.WEST, BlockFace.NORTH, BlockFace.SOUTH);
		} else {
			chunk.setBlock(7, skywalkAt - 1, 9, Material.IRON_BARS, BlockFace.EAST, BlockFace.NORTH);
			chunk.setBlock(8, skywalkAt - 1, 9, Material.IRON_BARS, BlockFace.WEST, BlockFace.NORTH);
		}
		if (doWestward) {
			chunk.setBlock(6, skywalkAt - 1, 7, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(6, skywalkAt - 1, 8, Material.IRON_BARS, BlockFace.NORTH, BlockFace.EAST, BlockFace.WEST);
		} else {
			chunk.setBlock(6, skywalkAt - 1, 7, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.EAST);
			chunk.setBlock(6, skywalkAt - 1, 8, Material.IRON_BARS, BlockFace.NORTH, BlockFace.EAST);
		}
		if (doEastward) {
			chunk.setBlock(9, skywalkAt - 1, 7, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST);
			chunk.setBlock(9, skywalkAt - 1, 8, Material.IRON_BARS, BlockFace.NORTH, BlockFace.WEST, BlockFace.EAST);
		} else {
			chunk.setBlock(9, skywalkAt - 1, 7, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.WEST);
			chunk.setBlock(9, skywalkAt - 1, 8, Material.IRON_BARS, BlockFace.NORTH, BlockFace.WEST);
		}

		if (!doNorthward)
			chunk.setBlocks(7, 9, skywalkAt + 1, 6, 7, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		if (!doSouthward)
			chunk.setBlocks(7, 9, skywalkAt + 1, 9, 10, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		if (!doWestward)
			chunk.setBlocks(6, 7, skywalkAt + 1, 7, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		if (!doEastward)
			chunk.setBlocks(9, 10, skywalkAt + 1, 7, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);

		if (doNorthward && doWestward) {
			chunk.setBlock(6, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.WEST);
		} else if (doNorthward) {
			chunk.setBlock(6, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		} else if (doWestward) {
			chunk.setBlock(6, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		} else {
			chunk.setBlock(6, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.EAST);
		}
		if (doSouthward && doWestward) {
			chunk.setBlock(6, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.WEST);
		} else if (doSouthward) {
			chunk.setBlock(6, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		} else if (doWestward) {
			chunk.setBlock(6, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		} else {
			chunk.setBlock(6, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.EAST);
		}
		if (doNorthward && doEastward) {
			chunk.setBlock(9, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.EAST);
		} else if (doNorthward) {
			chunk.setBlock(9, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		} else if (doEastward) {
			chunk.setBlock(9, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		} else {
			chunk.setBlock(9, skywalkAt + 1, 6, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.WEST);
		}
		if (doSouthward && doEastward) {
			chunk.setBlock(9, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.SOUTH, BlockFace.EAST);
		} else if (doSouthward) {
			chunk.setBlock(9, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		} else if (doEastward) {
			chunk.setBlock(9, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		} else {
			chunk.setBlock(9, skywalkAt + 1, 9, Material.IRON_BARS, BlockFace.NORTH, BlockFace.WEST);
		}

		if (wallStyle == WallStyle.BUILDING) {
			chunk.setBlocksUpward(6, skywalkAt + 2, 6, roofAt, Material.IRON_BARS);
			chunk.setBlocksUpward(6, skywalkAt + 2, 9, roofAt, Material.IRON_BARS);
			chunk.setBlocksUpward(9, skywalkAt + 2, 6, roofAt, Material.IRON_BARS);
			chunk.setBlocksUpward(9, skywalkAt + 2, 9, roofAt, Material.IRON_BARS);
		} else {
			if (doNorthward) {
				chunk.setBlocks(7, 9, generator.structureLevel + 2, skywalkAt, 0, 1, wallMaterial);
				generateLadder(chunk, 6, generator.structureLevel, skywalkAt, 0, BlockFace.WEST); // fixed
			}
			if (doSouthward) {
				chunk.setBlocks(7, 9, generator.structureLevel + 2, skywalkAt, 15, 16, wallMaterial);
				generateLadder(chunk, 9, generator.structureLevel, skywalkAt, 15, BlockFace.EAST); // fixed
			}
			if (doWestward) {
				chunk.setBlocks(0, 1, generator.structureLevel + 2, skywalkAt, 7, 9, wallMaterial);
				generateLadder(chunk, 0, generator.structureLevel, skywalkAt, 6, BlockFace.NORTH); // fixed
			}
			if (doEastward) {
				chunk.setBlocks(15, 16, generator.structureLevel + 2, skywalkAt, 7, 9, wallMaterial);
				generateLadder(chunk, 15, generator.structureLevel, skywalkAt, 9, BlockFace.SOUTH); // fixed
			}
		}
	}

	private void generateLadder(RealBlocks chunk, int x, int y1, int y2, int z, BlockFace facing) {
		boolean doLadder = false;
		boolean chunkXEven = getChunkX() % 2 == 0;
		boolean chunkZEven = getChunkZ() % 2 == 0;

		switch (facing) {
		default:
		case SOUTH:
			doLadder = chunkXEven && chunkZEven;
			break;
		case NORTH:
			doLadder = chunkXEven && !chunkZEven;
			break;
		case EAST:
			doLadder = !chunkXEven && chunkZEven;
			break;
		case WEST:
			doLadder = !chunkXEven && !chunkZEven;
			break;
		}

		if (doLadder) {
			chunk.setLadder(x, y1 + 2, y2 + 1, z, facing); // fixed
			chunk.clearBlock(x, y2 + 1, z);
		}

//		chunk.setBlock(x, y2 + 10, z, Material.STONE);
//		chunk.setSignPost(x, y2 + 11, z, facing, "X, Z = " + getChunkX() + ", " + getChunkZ(), "XEven = " + chunkXEven, "ZEven = " + chunkZEven, "Ladder = " + doLadder);
	}

	private void generateSkyWalkNS(RealBlocks chunk, int x, int z, int skywalkAt, int roofAt) {
		chunk.setBlocks(x, x + 4, skywalkAt, z, z + 6, roofMaterial);
		chunk.setBlocks(x, x + 1, skywalkAt + 1, z, z + 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.setBlocks(x + 3, x + 4, skywalkAt + 1, z, z + 6, Material.IRON_BARS, BlockFace.NORTH, BlockFace.SOUTH);
		chunk.fillBlocks(x + 1, x + 3, skywalkAt - 1, z, z + 6, Material.IRON_BARS);
		if (wallStyle == WallStyle.BUILDING) {
			chunk.setBlocksUpward(x, skywalkAt + 2, z + 2, roofAt, Material.IRON_BARS);
			chunk.setBlocksUpward(x + 3, skywalkAt + 2, z + 2, roofAt, Material.IRON_BARS);
		}
	}

	private void generateSkyWalkWE(RealBlocks chunk, int x, int z, int skywalkAt, int roofAt) {
		chunk.setBlocks(x, x + 6, skywalkAt, z, z + 4, roofMaterial);
		chunk.setBlocks(x, x + 6, skywalkAt + 1, z, z + 1, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.setBlocks(x, x + 6, skywalkAt + 1, z + 3, z + 4, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		chunk.fillBlocks(x, x + 6, skywalkAt - 1, z + 1, z + 3, Material.IRON_BARS);
		if (wallStyle == WallStyle.BUILDING) {
			chunk.setBlocksUpward(x + 2, skywalkAt + 2, z, roofAt, Material.IRON_BARS);
			chunk.setBlocksUpward(x + 2, skywalkAt + 2, z + 3, roofAt, Material.IRON_BARS);
		}
	}
}
