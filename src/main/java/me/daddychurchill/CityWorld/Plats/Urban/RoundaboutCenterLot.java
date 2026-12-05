package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.IsolatedLot;
import me.daddychurchill.CityWorld.Plats.Nature.GravelLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageSets;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.Colors;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

public class RoundaboutCenterLot extends IsolatedLot {

	private enum BaseStyle {
		WATER, GRASS, PEDESTAL
	}

	private enum PitStyle {
		WATER, LAVA, UNFINISHED
	}

	private final static Material curbMaterial = Material.SMOOTH_STONE;
	private final static Material brickMaterial = Material.SMOOTH_STONE;
	//	private final static Material fenceMaterial = Material.SPRUCE_FENCE;
	private final static Material baseMaterial = Material.QUARTZ_BLOCK;

	private final BaseStyle baseStyle;
	private final PitStyle pitStyle;
	/** A market in the middle (7.4, {@code cities.lots.marketRoundabouts}): a paved island, no fountain or statue. */
	private final boolean market;

	public RoundaboutCenterLot(PlatMap platmap, int chunkX, int chunkZ) {
		this(platmap, chunkX, chunkZ, false);
	}

	public RoundaboutCenterLot(PlatMap platmap, int chunkX, int chunkZ, boolean market) {
		super(platmap, chunkX, chunkZ);

		style = LotStyle.ROUNDABOUT;
		baseStyle = randomBase();
		pitStyle = randomPitStyle();
		this.market = market;
	}

	/** Whether this roundabout's middle is a market: spawn files with {@code at: market} dress it, each one. */
	public boolean isMarket() {
		return market;
	}

	/**
	 * Whether the roundabout whose middle is this chunk holds a market: one roll from the seed and the chunk, under
	 * {@code cities.lots.marketRoundabouts} (0 as shipped: no roundabout does). Never in a ruin: there is no market
	 * where the roads have gone.
	 */
	public static boolean marketAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
		double share = generator.getSettings().cities.lots().marketRoundabouts();
		if (share <= 0.0 || generator.getSettings().includeDecayedRoads)
			return false;
		long h = generator.getWorldSeed() ^ 0x6D6B74726F756E64L ^ (chunkX * 0xC2B2AE3D27D4EB4FL)
				^ (chunkZ * 0x165667B19E3779F9L); // "mktround"
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0p-53 < share;
	}

	private BaseStyle randomBase() {
		BaseStyle[] values = BaseStyle.values();
		return values[chunkOdds.getRandomInt(values.length)];
	}

	private PitStyle randomPitStyle() {
		PitStyle[] values = PitStyle.values();
		return values[chunkOdds.getRandomInt(values.length)];
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new RoundaboutCenterLot(platmap, chunkX, chunkZ, market);
	}

	@Override
	public boolean isPlaceableAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
		return generator.getSettings().inRoadRange(chunkX, chunkZ);
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel + 1;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return generator.streetLevel + DataContext.FloorHeight * 3 + 1;
	}

	@Override
	public boolean isValidStrataY(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		return blockY < generator.streetLevel;
	}

	@Override
	protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
		return blockY < generator.streetLevel - (generator.streetLevel / 2);
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {

		// where to start?
		int yPitTop = generator.streetLevel - 1;
		int ySurface = generator.streetLevel + 1;

		// clear out underneath
		chunk.setLayer(ySurface - 1, 2, curbMaterial);
		chunk.pepperBlocks(0, 16, yPitTop, 0, 16, chunkOdds, generator.oreProvider.stratumMaterial); // replace some
		// dirt with
		// stone
		chunk.clearBlocks(0, 16, yPitTop - 1, 0, 16, chunkOdds); // remove some dirt
		chunk.pepperBlocks(0, 16, yPitTop - 1, 0, 16, chunkOdds, generator.oreProvider.stratumMaterial); // replace some
		// dirt or
		// air with
		// stone
		chunk.clearBlocks(0, 16, yPitTop - 5, yPitTop - 1, 0, 16); // remove the rest of the stone

		// a market: the island stays flat (paved, once the blocks are in: generateActualBlocks)
		if (market)
			return;

		// what to build?
		switch (baseStyle) {
		case WATER:

			// bottom of the fountain...
			chunk.setCircle(8, 8, 5, ySurface, brickMaterial, false);
			for (int x = 0; x < 10; x++)
				for (int z = 0; z < 10; z++)
					chunk.setBlock(x + 3, ySurface, z + 3, brickMaterial);

			// the plain bit... later we will take care of the fancy bit
			ySurface++;
			chunk.setCircle(8, 8, 6, ySurface, brickMaterial, false);

			// fill with water
			if (generator.getSettings().includeAbovegroundFluids)
				chunk.setCircle(8, 8, 5, ySurface, generator.oreProvider.fluidFluidMaterial, true);
			break;
		case GRASS:

			// outer edge
			ySurface++;
			chunk.setCircle(8, 8, 6, ySurface, brickMaterial, false);

			// backfill with grass
			chunk.setCircle(8, 8, 5, ySurface - 1, generator.oreProvider.surfaceMaterial, false);
			chunk.setBlocks(3, 13, ySurface - 1, 4, 12, generator.oreProvider.surfaceMaterial);
			chunk.setBlocks(4, 12, ySurface - 1, 3, 13, generator.oreProvider.surfaceMaterial);
			break;
		case PEDESTAL:

			// pedestal, imagine that!
			ySurface++;
			chunk.setCircle(8, 8, 4, ySurface, brickMaterial, false);
			chunk.setCircle(8, 8, 3, ySurface, brickMaterial, false);
			chunk.setCircle(8, 8, 3, ySurface + 1, brickMaterial, false);
//			chunk.setCircle(8, 8, 3, y1 + 2, fenceMaterial, false);
			chunk.setBlocks(5, 11, ySurface, ySurface + 2, 5, 11, brickMaterial);
			break;
		}
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		int ySurface = generator.streetLevel + 1;

		// something got stolen?
		boolean somethingInTheCenter = chunkOdds.playOdds(context.oddsOfArt);

		// where to start?
		if (generator.getSettings().includeSewers) {
			int yPitTop = generator.streetLevel - 1;
			int yPitBottom = 29;
			int yWaterBottom = 8;

			// bricks around the edges... if we do anything at all
			chunk.setWalls(0, 16, yPitTop - 6, yPitTop - 5, 0, 16, Material.SMOOTH_STONE);

			// pit style
			switch (pitStyle) {
			case LAVA:
				// bottom of the world
				GravelLot.generateHole(generator, chunkOdds, chunk, yPitTop - 6, 14, yPitBottom, false);

				// fill with lava
				chunk.setBlocks(4, 12, yPitBottom - 2, 4, 12, Material.LAVA);
				chunk.clearBlocks(4, 12, yPitBottom - 1, 4, 12);
				chunk.pepperBlocks(4, 12, yPitBottom - 1, 4, 12, chunkOdds, Material.LAVA);

				// spawner?
				if (generator.getSettings().spawnersInSewers) {
					chunk.setBlocks(8, yPitBottom - 2, yPitBottom + 4, 8, Material.OBSIDIAN);
					generator.spawnProvider.setSpawner(generator, chunk, chunkOdds, 8, yPitBottom + 4, 8,
							generator.spawnProvider.itemsEntities_LavaPit);
				}

				break;

			case UNFINISHED:
				// not quite made yet... are we sure?
				GravelLot.generateHole(generator, chunkOdds, chunk, yPitTop - 6, 14,
						yPitTop - chunkOdds.getRandomInt(8, 16), true);
				break;

			case WATER:

				// nearly the bottom of the world
				GravelLot.generateHole(generator, chunkOdds, chunk, yPitTop - 6, 14, yPitBottom, false);

				// half pipes leading across
				int yPitPipes = yPitTop - 7;
				chunk.setBlocks(6, 10, yPitPipes, 1, 15, Material.SMOOTH_STONE);
				chunk.setBlocks(1, 15, yPitPipes, 6, 10, Material.SMOOTH_STONE);
				chunk.setBlocks(7, 9, yPitPipes - 1, 1, 15, Material.SMOOTH_STONE);
				chunk.setBlocks(1, 15, yPitPipes - 1, 7, 9, Material.SMOOTH_STONE);

				// pipe leading down
				chunk.setBlocks(7, 9, yPitPipes - 5, yPitPipes - 1, 6, 7, Material.SMOOTH_STONE);
				chunk.setBlocks(7, 9, yPitPipes - 5, yPitPipes - 1, 9, 10, Material.SMOOTH_STONE);
				chunk.setBlocks(6, 7, yPitPipes - 5, yPitPipes - 1, 7, 9, Material.SMOOTH_STONE);
				chunk.setBlocks(9, 10, yPitPipes - 5, yPitPipes - 1, 7, 9, Material.SMOOTH_STONE);

				// round things out a bit on the edges
				chunk.setBlock(6, yPitPipes + 1, 1, Material.SMOOTH_STONE);
				chunk.setBlock(9, yPitPipes + 1, 1, Material.SMOOTH_STONE);
				chunk.setBlock(6, yPitPipes + 1, 14, Material.SMOOTH_STONE);
				chunk.setBlock(9, yPitPipes + 1, 14, Material.SMOOTH_STONE);
				chunk.setBlock(1, yPitPipes + 1, 6, Material.SMOOTH_STONE);
				chunk.setBlock(1, yPitPipes + 1, 9, Material.SMOOTH_STONE);
				chunk.setBlock(14, yPitPipes + 1, 6, Material.SMOOTH_STONE);
				chunk.setBlock(14, yPitPipes + 1, 9, Material.SMOOTH_STONE);

				// notch the sides a bit
				chunk.clearBlocks(7, 9, yPitPipes + 1, 0, 1);
				chunk.clearBlocks(7, 9, yPitPipes + 1, 15, 16);
				chunk.clearBlocks(0, 1, yPitPipes + 1, 7, 9);
				chunk.clearBlocks(15, 16, yPitPipes + 1, 7, 9);

				// clear out the half pipe
				chunk.clearBlocks(7, 9, yPitPipes, 1, 15);
				chunk.clearBlocks(1, 15, yPitPipes, 7, 9);
				chunk.clearBlocks(7, 9, yPitPipes - 1, 7, 9);

				// fill the pool
				chunk.setBlocks(4, 12, yWaterBottom, yPitBottom, 4, 12, generator.oreProvider.fluidMaterial);
				chunk.pepperBlocks(4, 12, yWaterBottom, 4, 12, chunkOdds, Material.PRISMARINE);
				chunk.pepperBlocks(4, 12, yWaterBottom, 4, 12, chunkOdds, Odds.oddsUnlikely, Material.SEA_LANTERN);
				chunk.pepperBlocks(4, 12, yWaterBottom + 1, 4, 12, chunkOdds, Material.PRISMARINE);

				// water down the four channels — seed our OWN sources, don't wait on
				// the neighbours'. The sewer that feeds these channels caps its water at
				// its own chunk edge (the "prevent cross-chunk domino" static stubs), and
				// cross-chunk flow never fires during generation anyway, so the channels
				// read dry unless this chunk wets them itself. Same static-stub + flowing
				// source pattern as RoadLot's sewer water.
				Material channelFluid = generator.oreProvider.fluidFluidMaterial;

				// static stubs at the four channel mouths (physics off — no domino)
				chunk.setBlocks(7, 9, yPitPipes + 1, 0, 1, channelFluid);
				chunk.setBlocks(7, 9, yPitPipes + 1, 15, 16, channelFluid);
				chunk.setBlocks(0, 1, yPitPipes + 1, 7, 9, channelFluid);
				chunk.setBlocks(15, 16, yPitPipes + 1, 7, 9, channelFluid);

				// flowing source a little inland — runs down the channel into the pit.
				// Seed the FULL 2-wide channel (x7-8 / z7-8), not a single column, so
				// the water lines up with the channel instead of half-filling by spill.
				boolean wasChannelPhysics = chunk.setDoPhysics(true);
				try {
					// at the top of the 1-block mouth step (yPitPipes + 1), so it
					// cascades down the lip — otherwise the step reads dry (the mouth
					// stub is static and the channel source below never climbs the step)
					chunk.setBlocks(7, 9, yPitPipes + 1, 1, 2, channelFluid);
					chunk.setBlocks(7, 9, yPitPipes + 1, 14, 15, channelFluid);
					chunk.setBlocks(1, 2, yPitPipes + 1, 7, 9, channelFluid);
					chunk.setBlocks(14, 15, yPitPipes + 1, 7, 9, channelFluid);

					// and along the channel floor, feeding the centre pour
					chunk.setBlocks(7, 9, yPitPipes, 1, 2, channelFluid);
					chunk.setBlocks(7, 9, yPitPipes, 14, 15, channelFluid);
					chunk.setBlocks(1, 2, yPitPipes, 7, 9, channelFluid);
					chunk.setBlocks(14, 15, yPitPipes, 7, 9, channelFluid);
				} finally {
					chunk.setDoPhysics(wasChannelPhysics);
				}

				// spawner?
				if (generator.getSettings().spawnersInSewers) {
					chunk.setBlocks(8, yWaterBottom, yWaterBottom + 4, 8, Material.PRISMARINE);
					generator.spawnProvider.setSpawner(generator, chunk, chunkOdds, 8, yWaterBottom + 4, 8,
							generator.spawnProvider.itemsEntities_WaterPit);
				} else {
					generator.spawnProvider.spawnSeaAnimals(generator, chunk, chunkOdds, 7, yPitBottom - 2, 7);
				}

				break;
			}
		}

		// a market: paved as a pedestrian street is, for the stalls a pack's spawn files stand on it
		if (market) {
			Material paving = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(generator,
					me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_PEDESTRIAN, getSidewalkMaterial());
			if (paving.getBlockState()
					.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE))
				chunk.setBlocks(0, 16, ySurface, 0, 16, paving,
						net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
			else
				chunk.setLayer(ySurface, paving);
			return;
		}

		// making a fountain?
		switch (baseStyle) {
		case WATER:

			// add some water to the mix
			if (generator.getSettings().includeAbovegroundFluids) {
				Material liquid = Material.WATER;
				if (generator.getSettings().includeDecayedNature)
					liquid = Material.LAVA;
				int fountianY = ySurface + 1;

				// four little fountains?
				if (chunkOdds.flipCoin()) {
					chunk.setBlocks(5, fountianY, fountianY + chunkOdds.getRandomInt(4), 5, liquid);
					chunk.setBlocks(5, fountianY, fountianY + chunkOdds.getRandomInt(4), 10, liquid);
					chunk.setBlocks(10, fountianY, fountianY + chunkOdds.getRandomInt(4), 5, liquid);
					chunk.setBlocks(10, fountianY, fountianY + chunkOdds.getRandomInt(4), 10, liquid);
				}

				// water can be art too, you know?
				if (somethingInTheCenter && chunkOdds.playOdds(context.oddsOfNaturalArt)) {
					chunk.setBlocks(7, 9, fountianY, fountianY + 4 + chunkOdds.getRandomInt(5), 7, 9, liquid);
					somethingInTheCenter = false;
				}
			}

			break;
		case GRASS:

			// tree can be art too, you know!
			if (somethingInTheCenter && chunkOdds.playOdds(context.oddsOfNaturalArt)) {
				generator.coverProvider.generateCoverage(generator, chunk, 7, ySurface + 1, 7, CoverageSets.TALL_TREES);
				somethingInTheCenter = false;
			}

			// backfill with grass
			for (int x = 2; x < 14; x++) {
				for (int z = 2; z < 14; z++) {
					if (generator.coverProvider.isPlantable(generator, chunk, x, ySurface, z))
						generator.coverProvider.generateCoverage(generator, chunk, x, ySurface + 1, z,
								CoverageSets.PRARIE_PLANTS);
				}
			}
			break;
		case PEDESTAL:

			ySurface = ySurface + 2;
			break;
		}

		// if we have not placed something in the center... place a "ART!" like thingy
		if (somethingInTheCenter && !generator.getSettings().includeDecayedRoads) {

			generateArt(generator, chunk, chunkOdds, 6, ySurface, 6, baseMaterial);
		}
	}

	/** The art, as a pack's block where a wrap file says so (worldgen/Wraps, target {@code art}: a sculpture of light). */
	public static void generateArt(CityWorldGenerator generator, SupportBlocks chunk, Odds odds, int atX, int atY, int atZ,
			Material base) {
		me.daddychurchill.CityWorld.worldgen.Wraps.draw(generator, me.daddychurchill.CityWorld.worldgen.Wraps.ART,
				me.daddychurchill.CityWorld.worldgen.Wraps.keyOf(chunk.getBlockX(atX), atY, chunk.getBlockZ(atZ)),
				() -> generateArt(chunk, odds, atX, atY, atZ, base));
	}

	public static void generateArt(SupportBlocks chunk, Odds odds, int atX, int atY, int atZ, Material base) {

		// simple glass or colored blocks?
		boolean woolArt = odds.playOdds(Odds.oddsUnlikely);
		boolean multiColorArt = odds.playOdds(Odds.oddsLikely);
		Colors colors = new Colors(odds);
		if (!multiColorArt)
			colors.fixColor();

		// base art
		if (odds.flipCoin() || woolArt) {

			// now the "art"
			for (int x = atX; x < atX + 4; x++)
				for (int y = atY + 4; y < atY + 8; y++)
					for (int z = atZ; z < atZ + 4; z++) {

						// place a block
						if (odds.flipCoin())
							chunk.setBlock(x, y, z, colors.getGlassPane());
						else if (woolArt)
							chunk.setBlock(x, y, z, colors.getWool());
						else
							chunk.setBlock(x, y, z, colors.getGlass());
					}

			// now put the base in
			chunk.setBlocks(atX + 1, atX + 3, atY - 1, atY + 5, atZ + 1, atZ + 3, base);

			// else spire art
		} else {
			// now put the base in
			chunk.setBlocks(atX, atX + 4, atY - 1, atY, atZ, atZ + 4, base);

			// now for the art
			for (int x = atX; x < atX + 4; x++)
				for (int z = atZ; z < atZ + 4; z++) {

					// height
					int y2 = atY + odds.getRandomInt(5) + 1;
					int y3 = y2 + odds.getRandomInt(5) + 1;

					// place a block
					for (int y = atY; y < y2; y++)
						chunk.setBlock(x, y, z, colors.getGlass());
					for (int y = y2; y < y3; y++)
						chunk.setBlock(x, y, z, colors.getGlassPane());
				}
		}
	}
}
