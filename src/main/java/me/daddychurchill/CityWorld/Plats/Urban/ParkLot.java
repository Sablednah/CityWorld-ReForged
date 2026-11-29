package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.WoodSpecies;
import me.daddychurchill.CityWorld.compat.BlockFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConnectedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageType;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.ClimateZone;
import me.daddychurchill.CityWorld.Support.HeightInfo;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.MazeArray;
import me.daddychurchill.CityWorld.Support.MazeArray.MazeBit;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SurroundingLots;
import me.daddychurchill.CityWorld.Support.Trees;

public class ParkLot extends ConnectedLot {

	private final static int cisternDepth = DataContext.FloorHeight * 4;
	private final static int groundDepth = 2;

	private final static Material cisternMaterial = Material.CLAY;
	/** The park's boundary fence: one pick per platmap from the fence pool (so every side of a park agrees),
	 *  spruce by default. Set at the top of generateActualBlocks, where the platmap is in hand. */
	private Material fenceMaterial = Material.SPRUCE_FENCE;
	/** A garden light for the inner post of each entrance, from {@code #cityworld:light/garden}; null = none. */
	private Material gardenLight;

	private void entranceLights(RealBlocks chunk, int y, int x1, int z1, int x2, int z2) {
		if (gardenLight == null)
			return;
		if (chunk.isEmpty(x1, y, z1))
			chunk.setBlock(x1, y, z1, gardenLight);
		if (chunk.isEmpty(x2, y, z2))
			chunk.setBlock(x2, y, z2, gardenLight);
	}
	private final static Material columnMaterial = Material.SMOOTH_STONE;
	private final static Material grassMaterial = Material.GRASS_BLOCK;
	/**
	 * The walkway's paving from {@code #cityworld:fittings/path} (Macaw's Paths), the grass path otherwise: one pick
	 * per platmap, like the fence, so a park's paths run on in one paving wherever its fence does. Drawn from a fork
	 * of the platmap's seed, so the fence (that seed's first draw) does not decide the paving too.
	 */
	private final Material pathMaterial;
	private final static Material stepMaterial = Material.STONE_SLAB;
	private final static Material ledgeMaterial = Material.CLAY;

	// TODO NW/SE quarter partial circle sidewalks

	public enum CenterStyles {
		CROSS_PATH, CIRCLE_PATH, WATER_TOWER, HEDGE_MAZE, CIRCLE_MAZE, LABYRINTH_MAZE, GAZEBO
	}

	private final CenterStyles centerStyle;

	// In MODERN, the biome this park sits in decides its trees and flowers; null in CLASSIC (keep the
	// original oak/birch look everywhere).
	private final ClimateZone zone;

	protected int waterDepth;

	public ParkLot(PlatMap platmap, int chunkX, int chunkZ, long globalconnectionkey, int depth) {
		super(platmap, chunkX, chunkZ);

		// all parks are interconnected
		connectedkey = globalconnectionkey;
		style = LotStyle.STRUCTURE;

		// pick a style
		centerStyle = getRandomCenterStyle();
		waterDepth = depth;
		pathMaterial = MaterialTags.pick(MaterialTags.FITTINGS_PATH, platmap.getOddsGenerator().fork(), Material.GRASS_PATH);

		zone = platmap.generator.isModernStyle()
				? ClimateZone.at(platmap.generator, chunkX, chunkZ) : null;
	}

	private CenterStyles getRandomCenterStyle() {
		if (chunkOdds.playOdds(Odds.oddsSomewhatLikely)) {
			if (chunkOdds.playOdds(Odds.oddsExtremelyUnlikely))
				return CenterStyles.LABYRINTH_MAZE;
			else if (chunkOdds.playOdds(Odds.oddsExtremelyUnlikely))
				return CenterStyles.HEDGE_MAZE;
			else if (chunkOdds.playOdds(Odds.oddsExtremelyUnlikely))
				return CenterStyles.CIRCLE_MAZE;
			else if (chunkOdds.playOdds(Odds.oddsExtremelyUnlikely))
				return CenterStyles.WATER_TOWER;
			else if (chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
				return CenterStyles.GAZEBO;
			else
				return CenterStyles.CIRCLE_PATH;
		} else
			return CenterStyles.CROSS_PATH;
	}

	public static int getWaterDepth(Odds odds) {
		return 1 + odds.getRandomInt(DataContext.FloorHeight * 2);
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new ParkLot(platmap, chunkX, chunkZ, connectedkey, waterDepth);
	}

	@Override
	protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
		return blockY >= 0 && blockY < generator.streetLevel - cisternDepth - 2 - 16;
	}

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof ParkLot) {
			ParkLot relativebuilding = (ParkLot) relative;

			// we don't card about circleSidewalk, that is supposed to be different
			waterDepth = relativebuilding.waterDepth;
		}
		return result;
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel - cisternDepth + 1;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return generator.streetLevel + DataContext.FloorHeight * 3 + 1;
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {

	}

	private final static CoverageType[] smallTrees = { CoverageType.SHORT_BIRCH_TREE, CoverageType.SHORT_OAK_TREE,
			CoverageType.SHORT_PINE_TREE, CoverageType.BIRCH_TREE, CoverageType.OAK_TREE,
			CoverageType.TALL_BIRCH_TREE };

	private final static CoverageType[] tallTrees = { CoverageType.TALL_BIRCH_TREE, CoverageType.DARK_OAK_TREE };

	// MODERN biome-fitting tree palettes — spruce where it's cold, acacia on the savanna, jungle in the
	// warm wet, sparse acacia in the desert. Temperate keeps the classic oak/birch mix.
	private final static CoverageType[] coldSmallTrees = { CoverageType.SHORT_PINE_TREE, CoverageType.PINE_TREE,
			CoverageType.MINI_PINE_TREE, CoverageType.SHORT_BIRCH_TREE };
	private final static CoverageType[] coldTallTrees = { CoverageType.PINE_TREE, CoverageType.TALL_PINE_TREE };
	private final static CoverageType[] savannaSmallTrees = { CoverageType.MINI_ACACIA_TREE, CoverageType.ACACIA_TREE,
			CoverageType.SHORT_OAK_TREE };
	private final static CoverageType[] savannaTallTrees = { CoverageType.ACACIA_TREE };
	private final static CoverageType[] jungleSmallTrees = { CoverageType.MINI_JUNGLE_TREE,
			CoverageType.SHORT_JUNGLE_TREE, CoverageType.JUNGLE_TREE };
	private final static CoverageType[] jungleTallTrees = { CoverageType.JUNGLE_TREE, CoverageType.TALL_JUNGLE_TREE };
	private final static CoverageType[] desertSmallTrees = { CoverageType.MINI_ACACIA_TREE, CoverageType.ACACIA_TREE };
	private final static CoverageType[] desertTallTrees = { CoverageType.ACACIA_TREE };

	// biome flower/ground scatter dropped across MODERN parks (a light sprinkle, not a field)
	// snowy plains: sparse hardy plants poking through the snow
	private final static CoverageType[] snowyPlainsFlowers = { CoverageType.GRASS, CoverageType.DANDELION,
			CoverageType.OXEYE_DAISY };
	// taiga: ferns and mushrooms on the podzol
	private final static CoverageType[] taigaFlowers = { CoverageType.FERN, CoverageType.TALL_FERN,
			CoverageType.BROWN_MUSHROOM, CoverageType.RED_MUSHROOM, CoverageType.GRASS };
	private final static CoverageType[] temperateFlowers = { CoverageType.POPPY, CoverageType.DANDELION,
			CoverageType.OXEYE_DAISY, CoverageType.RED_TULIP, CoverageType.ORANGE_TULIP, CoverageType.WHITE_TULIP,
			CoverageType.PINK_TULIP, CoverageType.ALLIUM, CoverageType.AZURE_BLUET };
	private final static CoverageType[] savannaFlowers = { CoverageType.DANDELION, CoverageType.TALL_GRASS,
			CoverageType.GRASS };
	private final static CoverageType[] jungleFlowers = { CoverageType.BLUE_ORCHID, CoverageType.FERN,
			CoverageType.GRASS };
	private final static CoverageType[] desertFlowers = { CoverageType.DEAD_BUSH, CoverageType.CACTUS };

	private CoverageType[] getSmallTrees() {
		if (zone == null)
			return smallTrees;
		switch (zone.temp) {
		case COLD:
			return coldSmallTrees;
		case TEMPERATE:
			return smallTrees;
		case WARM:
			return zone.wet() ? jungleSmallTrees : savannaSmallTrees;
		case HOT:
		default:
			return zone.wet() ? jungleSmallTrees : desertSmallTrees;
		}
	}

	private CoverageType[] getTallTrees() {
		if (zone == null)
			return tallTrees;
		switch (zone.temp) {
		case COLD:
			return coldTallTrees;
		case TEMPERATE:
			return tallTrees;
		case WARM:
			return zone.wet() ? jungleTallTrees : savannaTallTrees;
		case HOT:
		default:
			return zone.wet() ? jungleTallTrees : desertTallTrees;
		}
	}

	// MODERN park ground: sand over sandstone in hot-dry deserts, podzol in cold-wet taiga, else the
	// world's usual grass/dirt. CLASSIC (zone == null) always uses the ore provider's defaults.
	private Material parkSurfaceMaterial(CityWorldGenerator generator) {
		if (zone != null) {
			if (zone.hot() && zone.dry())
				return Material.SAND;
			if (zone.cold() && zone.wet())
				return Material.PODZOL;
		}
		return generator.oreProvider.surfaceMaterial;
	}

	private Material parkSubsurfaceMaterial(CityWorldGenerator generator) {
		if (zone != null && zone.hot() && zone.dry())
			return Material.SANDSTONE;
		return generator.oreProvider.subsurfaceMaterial;
	}

	private CoverageType[] getBiomeFlowers() {
		if (zone == null)
			return temperateFlowers;
		switch (zone.temp) {
		case COLD:
			return zone.wet() ? taigaFlowers : snowyPlainsFlowers;
		case TEMPERATE:
			return temperateFlowers;
		case WARM:
			return zone.wet() ? jungleFlowers : savannaFlowers;
		case HOT:
		default:
			return zone.wet() ? jungleFlowers : desertFlowers;
		}
	}

	// Sprinkle a few biome-appropriate flowers/plants across the open park lawn (MODERN only). Skips the
	// central path/tree footprint so it just fills the grassy corners.
	private void scatterBiomeFlowers(CityWorldGenerator generator, RealBlocks chunk, int surfaceY) {
		if (zone == null)
			return;

		// dry/normal cold reads as open snowy plains: kept bare and white. Wet cold is taiga: keeps its
		// plants and gets only a light dusting.
		boolean snowyPlains = zone.cold() && !zone.wet();

		// plants first so they poke up through any snow — but snowy plains stay bare
		if (!snowyPlains) {
			CoverageType[] flowers = getBiomeFlowers();
			int count = chunkOdds.getRandomInt(4, 6);
			for (int i = 0; i < count; i++) {
				int x = chunkOdds.getRandomInt(1, 14);
				int z = chunkOdds.getRandomInt(1, 14);
				if (chunk.isEmpty(x, surfaceY, z))
					generator.coverProvider.generateRandomCoverage(generator, chunk, x, surfaceY, z, flowers);
			}
		}

		// cold parks get real snow over their grassy/podzol ground: a thick white blanket on snowy plains
		// (laid straight over the green tufts the surface pass planted, so it actually reads white), a
		// lighter dusting in taiga so the mushrooms and ferns still show. Only over full-solid grass or
		// podzol — never a path, column or ice — so a snow layer can never sit somewhere illegal and
		// cascade.
		if (zone.cold()) {
			double snowOdds = snowyPlains ? Odds.oddsExceedinglyLikely : Odds.oddsVeryLikely;
			for (int x = 1; x < 15; x++)
				for (int z = 1; z < 15; z++) {
					if (!chunkOdds.playOdds(snowOdds))
						continue;
					if (!chunk.isOfTypes(x, surfaceY - 1, z, Material.GRASS_BLOCK, Material.PODZOL))
						continue;
					// taiga only snows the open cells (keep its plants); snowy plains blankets over tufts
					if (!snowyPlains && !chunk.isEmpty(x, surfaceY, z))
						continue;
					chunk.setBlock(x, surfaceY, z, Material.SNOW, snowyPlains ? chunkOdds.getRandomInt(2, 2) : 1);
				}
		}
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		fenceMaterial = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
				me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_FENCE, platmap.getOddsGenerator(), Material.SPRUCE_FENCE);
		gardenLight = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
				me.daddychurchill.CityWorld.Support.MaterialTags.LIGHT_GARDEN, platmap.getOddsGenerator(), null);
		// look around
		SurroundingLots neighbors = new SurroundingLots(platmap, platX, platZ);

		// starting with the bottom
		int lowestY = getBottomY(generator);
		int highestY = generator.streetLevel - groundDepth - 1;

		// cistern?
		if (generator.getSettings().includeCisterns) {
			chunk.setLayer(lowestY, cisternMaterial);

			// fill with water
			lowestY++;
			if (generator.getSettings().includeAbovegroundFluids)
				chunk.setBlocks(0, chunk.width, lowestY, lowestY + waterDepth, 0, chunk.width,
						generator.oreProvider.fluidMaterial);

			// clear out the rest
			chunk.airoutBlocks(generator, 0, chunk.width, lowestY + waterDepth, highestY + 1, 0, chunk.width, true);

			// outer columns and walls as needed
			if (neighbors.toNorth()) {
				chunk.setBlocks(3, 5, lowestY, highestY, 0, 1, cisternMaterial);
				chunk.setBlocks(11, 13, lowestY, highestY, 0, 1, cisternMaterial);
			} else
				chunk.setBlocks(0, 16, lowestY, highestY + 1, 0, 1, cisternMaterial);
			if (neighbors.toSouth()) {
				chunk.setBlocks(3, 5, lowestY, highestY, 15, 16, cisternMaterial);
				chunk.setBlocks(11, 13, lowestY, highestY, 15, 16, cisternMaterial);
			} else
				chunk.setBlocks(0, 16, lowestY, highestY + 1, 15, 16, cisternMaterial);
			if (neighbors.toWest()) {
				chunk.setBlocks(0, 1, lowestY, highestY, 3, 5, cisternMaterial);
				chunk.setBlocks(0, 1, lowestY, highestY, 11, 13, cisternMaterial);
			} else
				chunk.setBlocks(0, 1, lowestY, highestY + 1, 0, 16, cisternMaterial);
			if (neighbors.toEast()) {
				chunk.setBlocks(15, 16, lowestY, highestY, 3, 5, cisternMaterial);
				chunk.setBlocks(15, 16, lowestY, highestY, 11, 13, cisternMaterial);
			} else
				chunk.setBlocks(15, 16, lowestY, highestY + 1, 0, 16, cisternMaterial);

			// center columns
			chunk.setBlocks(7, 9, lowestY, highestY, 3, 5, cisternMaterial);
			chunk.setBlocks(7, 9, lowestY, highestY, 11, 13, cisternMaterial);
			chunk.setBlocks(3, 5, lowestY, highestY, 7, 9, cisternMaterial);
			chunk.setBlocks(11, 13, lowestY, highestY, 7, 9, cisternMaterial);

			// ceiling supports
			chunk.setBlocks(3, 5, highestY, highestY + 1, 0, 16, cisternMaterial);
			chunk.setBlocks(11, 13, highestY, highestY + 1, 0, 16, cisternMaterial);
			chunk.setBlocks(0, 16, highestY, highestY + 1, 3, 5, cisternMaterial);
			chunk.setBlocks(0, 16, highestY, highestY + 1, 11, 13, cisternMaterial);

			// top it off
			chunk.setLayer(highestY + 1, cisternMaterial);
		} else {

			// backfill with dirt
			chunk.setLayer(lowestY, highestY + 2 - lowestY, generator.oreProvider.subsurfaceMaterial);
		}

		// top it off
		// in MODERN the ground follows the biome (sand in the desert, podzol in cold-wet taiga);
		// everywhere else keeps the world's usual grass/dirt.
		chunk.setLayer(highestY + 2, parkSubsurfaceMaterial(generator));
		chunk.setLayer(highestY + 3, parkSurfaceMaterial(generator));

		WoodSpecies species = chunkOdds.getRandomWoodSpecies();
		Material logMaterial = Trees.getRandomWoodLog(species);
		Material leafMaterial = Trees.getRandomWoodLeaves(species);

		// surface features
		int surfaceY = generator.streetLevel + 1;
		switch (centerStyle) {
		case LABYRINTH_MAZE:
		case HEDGE_MAZE:
		case CIRCLE_MAZE:
			//TODO @@ putting leaves within range of a log should prevent decay but it doesn't WHY?
			chunk.setLeafWalls(0, 16, surfaceY, surfaceY + 3, 0, 16, leafMaterial, true);
			chunk.setWalls(0, 16, surfaceY - 1, surfaceY, 0, 16, logMaterial);

			if (!neighbors.toNorth() && HeightInfo.isBuildableToNorth(generator, chunk)) {
				chunk.clearBlocks(6, 10, surfaceY, surfaceY + 3, 0, 1);
				chunk.setBlocks(6, surfaceY, surfaceY + 2, 0, columnMaterial);
				chunk.setBlocks(7, 9, surfaceY, surfaceY + 1, 0, 1, stepMaterial);
				chunk.setBlocks(9, surfaceY, surfaceY + 2, 0, columnMaterial);
			} else if (neighbors.toNorth()) {
				chunk.setBlocks(7, 9, surfaceY - 1, surfaceY, 0, 1, grassMaterial);
				chunk.clearBlocks(7, 9, surfaceY, surfaceY + 3, 0, 1);
			}
			if (!neighbors.toSouth() && HeightInfo.isBuildableToSouth(generator, chunk)) {
				chunk.clearBlocks(6, 10, surfaceY, surfaceY + 3, 15, 16);
				chunk.setBlocks(6, surfaceY, surfaceY + 2, 15, columnMaterial);
				chunk.setBlocks(7, 9, surfaceY, surfaceY + 1, 15, 16, stepMaterial);
				chunk.setBlocks(9, surfaceY, surfaceY + 2, 15, columnMaterial);
			} else if (neighbors.toSouth()) {
				chunk.setBlocks(7, 9, surfaceY - 1, surfaceY, 15, 16, grassMaterial);
				chunk.clearBlocks(7, 9, surfaceY, surfaceY + 3, 15, 16);
			}
			if (!neighbors.toWest() && HeightInfo.isBuildableToWest(generator, chunk)) {
				chunk.clearBlocks(0, 1, surfaceY, surfaceY + 3, 6, 10);
				chunk.setBlocks(0, surfaceY, surfaceY + 2, 6, columnMaterial);
				chunk.setBlocks(0, 1, surfaceY, surfaceY + 1, 7, 9, stepMaterial);
				chunk.setBlocks(0, surfaceY, surfaceY + 2, 9, columnMaterial);
			} else if (neighbors.toWest()) {
				chunk.setBlocks(0, 1, surfaceY - 1, surfaceY, 7, 9, grassMaterial);
				chunk.clearBlocks(0, 1, surfaceY, surfaceY + 3, 7, 9);
			}
			if (!neighbors.toEast() && HeightInfo.isBuildableToEast(generator, chunk)) {
				chunk.clearBlocks(15, 16, surfaceY, surfaceY + 3, 6, 10);
				chunk.setBlocks(15, surfaceY, surfaceY + 2, 6, columnMaterial);
				chunk.setBlocks(15, 16, surfaceY, surfaceY + 1, 7, 9, stepMaterial);
				chunk.setBlocks(15, surfaceY, surfaceY + 2, 9, columnMaterial);
			} else if (neighbors.toEast()) {
				chunk.setBlocks(0, 1, surfaceY - 1, surfaceY, 7, 9, grassMaterial);
				chunk.clearBlocks(0, 1, surfaceY, surfaceY + 3, 7, 9);
			}
			break;
		case CIRCLE_PATH:
		case CROSS_PATH:
		case WATER_TOWER:
		default:
			boolean fenceNorth = false;
			boolean fenceSouth = false;
			boolean fenceWest = false;
			boolean fenceEast = false;

			// [ ][X][ ]
			// [ ][ ][ ]
			// [ ][ ][ ]
			if (!neighbors.toNorth() && HeightInfo.isBuildableToNorth(generator, chunk)) {
				chunk.setBlocks(1, 6, surfaceY, surfaceY + 1, 0, 1, columnMaterial);
				chunk.setBlocks(10, 15, surfaceY, surfaceY + 1, 0, 1, columnMaterial);

				chunk.setBlocks(6, surfaceY, surfaceY + 2, 0, columnMaterial);
				chunk.setBlocks(7, 9, surfaceY, surfaceY + 1, 0, 1, stepMaterial);
				chunk.setBlocks(9, surfaceY, surfaceY + 2, 0, columnMaterial);
				chunk.setBlock(6, surfaceY, 1, columnMaterial);
				chunk.setBlock(9, surfaceY, 1, columnMaterial);
				entranceLights(chunk, surfaceY + 1, 6, 1, 9, 1);

				fenceNorth = true;
				chunk.setBlocks(1, 6, surfaceY + 1, surfaceY + 2, 0, 1, fenceMaterial, BlockFace.EAST, BlockFace.WEST);
				chunk.setBlocks(10, 15, surfaceY + 1, surfaceY + 2, 0, 1, fenceMaterial, BlockFace.EAST,
						BlockFace.WEST);
			}

			// [ ][ ][ ]
			// [ ][ ][ ]
			// [ ][X][ ]
			if (!neighbors.toSouth() && HeightInfo.isBuildableToSouth(generator, chunk)) {
				chunk.setBlocks(1, 6, surfaceY, surfaceY + 1, 15, 16, columnMaterial);
				chunk.setBlocks(10, 15, surfaceY, surfaceY + 1, 15, 16, columnMaterial);

				chunk.setBlocks(6, surfaceY, surfaceY + 2, 15, columnMaterial);
				chunk.setBlocks(7, 9, surfaceY, surfaceY + 1, 15, 16, stepMaterial);
				chunk.setBlocks(9, surfaceY, surfaceY + 2, 15, columnMaterial);
				chunk.setBlock(6, surfaceY, 14, columnMaterial);
				chunk.setBlock(9, surfaceY, 14, columnMaterial);
				entranceLights(chunk, surfaceY + 1, 6, 14, 9, 14);

				fenceSouth = true;
				chunk.setBlocks(1, 6, surfaceY + 1, surfaceY + 2, 15, 16, fenceMaterial, BlockFace.EAST,
						BlockFace.WEST);
				chunk.setBlocks(10, 15, surfaceY + 1, surfaceY + 2, 15, 16, fenceMaterial, BlockFace.EAST,
						BlockFace.WEST);
			}

			// [ ][ ][ ]
			// [X][ ][ ]
			// [ ][ ][ ]
			if (!neighbors.toWest() && HeightInfo.isBuildableToWest(generator, chunk)) {
				chunk.setBlocks(0, 1, surfaceY, surfaceY + 1, 1, 6, columnMaterial);
				chunk.setBlocks(0, 1, surfaceY, surfaceY + 1, 10, 15, columnMaterial);

				chunk.setBlocks(0, surfaceY, surfaceY + 2, 6, columnMaterial);
				chunk.setBlocks(0, 1, surfaceY, surfaceY + 1, 7, 9, stepMaterial);
				chunk.setBlocks(0, surfaceY, surfaceY + 2, 9, columnMaterial);
				chunk.setBlock(1, surfaceY, 6, columnMaterial);
				chunk.setBlock(1, surfaceY, 9, columnMaterial);
				entranceLights(chunk, surfaceY + 1, 1, 6, 1, 9);

				fenceWest = true;
				chunk.setBlocks(0, 1, surfaceY + 1, surfaceY + 2, 1, 6, fenceMaterial, BlockFace.NORTH,
						BlockFace.SOUTH);
				chunk.setBlocks(0, 1, surfaceY + 1, surfaceY + 2, 10, 15, fenceMaterial, BlockFace.NORTH,
						BlockFace.SOUTH);
			}

			// [ ][ ][ ]
			// [ ][ ][X]
			// [ ][ ][ ]
			if (!neighbors.toEast() && HeightInfo.isBuildableToEast(generator, chunk)) {
				chunk.setBlocks(15, 16, surfaceY, surfaceY + 1, 1, 6, columnMaterial);
				chunk.setBlocks(15, 16, surfaceY, surfaceY + 1, 10, 15, columnMaterial);

				chunk.setBlocks(15, surfaceY, surfaceY + 2, 6, columnMaterial);
				chunk.setBlocks(15, 16, surfaceY, surfaceY + 1, 7, 9, stepMaterial);
				chunk.setBlocks(15, surfaceY, surfaceY + 2, 9, columnMaterial);
				chunk.setBlock(14, surfaceY, 6, columnMaterial);
				chunk.setBlock(14, surfaceY, 9, columnMaterial);
				entranceLights(chunk, surfaceY + 1, 14, 6, 14, 9);

				fenceEast = true;
				chunk.setBlocks(15, 16, surfaceY + 1, surfaceY + 2, 1, 6, fenceMaterial, BlockFace.NORTH,
						BlockFace.SOUTH);
				chunk.setBlocks(15, 16, surfaceY + 1, surfaceY + 2, 10, 15, fenceMaterial, BlockFace.NORTH,
						BlockFace.SOUTH);
			}

			// [X][ ][ ]
			// [ ][ ][ ]
			// [ ][ ][ ]
			if (fenceNorth || fenceWest) {
				chunk.setBlock(0, surfaceY, 0, columnMaterial);
				if (fenceNorth && fenceWest) {
					chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.EAST, BlockFace.SOUTH);
				} else if (fenceNorth) {
					if (neighbors.toWest()) {
						chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.EAST, BlockFace.WEST);
					} else {
						chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.EAST);
					}
				} else { // fenceWest
					if (neighbors.toNorth()) {
						chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.NORTH, BlockFace.SOUTH);
					} else {
						chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.SOUTH);
					}
				}
			} else if (!neighbors.toNorthWest() && neighbors.toNorth() && neighbors.toWest()) {
				// concave angle
				chunk.setBlock(0, surfaceY, 0, columnMaterial);
				chunk.setBlock(0, surfaceY + 1, 0, fenceMaterial, BlockFace.NORTH, BlockFace.WEST);
			}

			// [ ][ ][ ]
			// [ ][ ][ ]
			// [X][ ][ ]
			if (fenceSouth || fenceWest) {
				chunk.setBlock(0, surfaceY, 15, columnMaterial);
				if (fenceSouth && fenceWest) {
					chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.EAST, BlockFace.NORTH);
				} else if (fenceSouth) {
					if (neighbors.toWest()) {
						chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.EAST, BlockFace.WEST);
					} else {
						chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.EAST);
					}
				} else { // fenceWest
					if (neighbors.toSouth()) {
						chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.NORTH, BlockFace.SOUTH);
					} else {
						chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.NORTH);
					}
				}
			} else if (!neighbors.toSouthWest() && neighbors.toSouth() && neighbors.toWest()) {
				// concave angle
				chunk.setBlock(0, surfaceY, 15, columnMaterial);
				chunk.setBlock(0, surfaceY + 1, 15, fenceMaterial, BlockFace.SOUTH, BlockFace.WEST);
			}

			// [ ][ ][X]
			// [ ][ ][ ]
			// [ ][ ][ ]
			if (fenceNorth || fenceEast) {
				chunk.setBlock(15, surfaceY, 0, columnMaterial);
				if (fenceNorth && fenceEast) {
					chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.WEST, BlockFace.SOUTH);
				} else if (fenceNorth) {
					if (neighbors.toEast()) {
						chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.EAST, BlockFace.WEST);
					} else {
						chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.WEST);
					}
				} else { // fenceEast
					if (neighbors.toNorth()) {
						chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.NORTH, BlockFace.SOUTH);
					} else {
						chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.SOUTH);
					}
				}
			} else if (!neighbors.toNorthEast() && neighbors.toNorth() && neighbors.toEast()) {
				// concave angle
				chunk.setBlock(15, surfaceY, 0, columnMaterial);
				chunk.setBlock(15, surfaceY + 1, 0, fenceMaterial, BlockFace.NORTH, BlockFace.EAST);
			}

			// [ ][ ][ ]
			// [ ][ ][ ]
			// [ ][ ][X]
			if (fenceSouth || fenceEast) {
				chunk.setBlock(15, surfaceY, 15, columnMaterial);
				if (fenceSouth && fenceEast) {
					chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.WEST, BlockFace.NORTH);
				} else if (fenceSouth) {
					if (neighbors.toEast()) {
						chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.EAST, BlockFace.WEST);
					} else {
						chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.WEST);
					}
				} else { // fenceEast
					if (neighbors.toSouth()) {
						chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.NORTH, BlockFace.SOUTH);
					} else {
						chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.NORTH);
					}
				}
			} else if (!neighbors.toSouthEast() && neighbors.toSouth() && neighbors.toEast()) {
				// concave angle
				chunk.setBlock(15, surfaceY, 15, columnMaterial);
				chunk.setBlock(15, surfaceY + 1, 15, fenceMaterial, BlockFace.SOUTH, BlockFace.EAST);
			}

			break;
		}

		// draw center bits. Macaw's Paths has both kinds: its `*_paving` patterns are plates half a pixel thick, a
		// cover laid OVER the ground like a carpet (in the ground cell they read as a trench); its flagstone, running
		// bond, crystal floor and windmill weave are full blocks, the ground itself, like the grass path. Told apart
		// by the block's own shape, so a pack's pool needs no sorting.
		net.minecraft.world.phys.shapes.VoxelShape pathShape = pathMaterial.getBlockState().getCollisionShape(
				net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
		boolean cover = pathShape.isEmpty() || pathShape.max(net.minecraft.core.Direction.Axis.Y) < 0.5;
		int pathY = cover ? surfaceY : surfaceY - 1;
		// a zen garden (cities.lots.zenGardens, 7.4) lays its own ground and its own way across it
		boolean zen = zenGarden(generator, chunk);
		if (!zen) switch (centerStyle) {
		case CIRCLE_PATH:
			chunk.setBlocks(7, 9, pathY, pathY + 1, 0, 3, pathMaterial);
			chunk.setBlocks(7, 9, pathY, pathY + 1, 13, 16, pathMaterial);
			chunk.setBlocks(0, 3, pathY, pathY + 1, 7, 9, pathMaterial);
			chunk.setBlocks(13, 16, pathY, pathY + 1, 7, 9, pathMaterial);
			chunk.setCircle(8, 8, 4, pathY, pathMaterial, false);
			chunk.setCircle(8, 8, 3, pathY, pathMaterial, false);
			break;
		case LABYRINTH_MAZE:
		case CIRCLE_MAZE:
		case HEDGE_MAZE:
			// nothing for this one
			break;
		case CROSS_PATH:
		case WATER_TOWER:
		default:
			chunk.setBlocks(7, 9, pathY, pathY + 1, 0, 8, pathMaterial);
			chunk.setBlocks(7, 9, pathY, pathY + 1, 8, 16, pathMaterial);
			chunk.setBlocks(0, 8, pathY, pathY + 1, 7, 9, pathMaterial);
			chunk.setBlocks(8, 16, pathY, pathY + 1, 7, 9, pathMaterial);
			break;
		}
//		int surfaceY = generator.streetLevel + 1;

		// if things are bad
		if (generator.getSettings().includeDecayedBuildings) {
			destroyLot(generator, surfaceY - 2, surfaceY + 2);
			// The ruined-city Nether: the wrecked park is overgrown by the Nether's own trees (huge fungi, giant
			// mushrooms, a mod's Nether trees — CoverProvider_Nether). Only where the ground survived the wreck.
			if (generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.NETHER)
				for (int x = 4; x < 12; x += 7)
					for (int z = 4; z < 12; z += 7)
						if (chunkOdds.flipCoin() && chunk.isEmpty(x, surfaceY, z) && !chunk.isEmpty(x, surfaceY - 1, z))
							generator.coverProvider.generateRandomCoverage(generator, chunk, x, surfaceY, z, getSmallTrees());
		} else {

			// draw center bits
			if (zen)
				drawZenGarden(generator, platmap, chunk, surfaceY);
			else switch (centerStyle) {
			case WATER_TOWER:
				generator.structureOnGroundProvider.drawWaterTower(generator, chunk, 4, surfaceY, 4, chunkOdds);
				generateSurface(generator, chunk, false);
				break;
			case LABYRINTH_MAZE:
				chunk.setBlocks(1, 15, surfaceY - 1, 1, 15, Material.BLUE_TERRACOTTA);
				startLabyrinth(chunk, 6, surfaceY - 1, 14, Material.CYAN_TERRACOTTA); // a
				contLabyrinth(chunk, 1, 14); // b
				contLabyrinth(chunk, 1, 1); // c
				contLabyrinth(chunk, 14, 1); // d
				contLabyrinth(chunk, 14, 14); // e
				contLabyrinth(chunk, 8, 14); // f
				contLabyrinth(chunk, 8, 12); // g
				contLabyrinth(chunk, 3, 12); // h
				contLabyrinth(chunk, 3, 3); // i
				contLabyrinth(chunk, 12, 3); // j
				contLabyrinth(chunk, 12, 12); // k
				contLabyrinth(chunk, 10, 12); // l
				contLabyrinth(chunk, 10, 10); // m
				contLabyrinth(chunk, 5, 10); // n
				contLabyrinth(chunk, 5, 5); // o
				contLabyrinth(chunk, 10, 5); // p
				contLabyrinth(chunk, 10, 8); // q
				contLabyrinth(chunk, 7, 8); // r
				contLabyrinth(chunk, 7, 7); // s
				changeColor(Material.LIGHT_BLUE_TERRACOTTA);
				contLabyrinth(chunk, 8, 7); // t
				break;
			case CIRCLE_MAZE:
				//TODO @@ putting leaves within range of a log should prevent decay but it doesn't WHY?
				chunk.setLeafWalls(2, 14, surfaceY, surfaceY + 2, 2, 14, leafMaterial, true);
				chunk.setWalls(2, 14, surfaceY - 1, surfaceY, 2, 14, logMaterial);
				chunk.setLeafWalls(4, 12, surfaceY, surfaceY + 3, 4, 12, leafMaterial, true);
				chunk.setWalls(4, 12, surfaceY - 1, surfaceY, 4, 12, logMaterial);
				chunk.setLeafWalls(6, 10, surfaceY, surfaceY + 4, 6, 10, leafMaterial, true);
				chunk.setWalls(6, 10, surfaceY - 1, surfaceY, 6, 10, logMaterial);

				pokeHoleSomewhere(chunk, 3, 13, surfaceY, 2, 3);
				pokeHoleSomewhere(chunk, 5, 11, surfaceY, 4, 5);
				pokeHoleSomewhere(chunk, 7, 9, surfaceY, 6, 7);
				pokeHoleSomewhere(chunk, 7, 9, surfaceY, 9, 10);
				pokeHoleSomewhere(chunk, 5, 11, surfaceY, 11, 12);
				pokeHoleSomewhere(chunk, 3, 13, surfaceY, 13, 14);

				pokeHoleSomewhere(chunk, 2, 3, surfaceY, 3, 13);
				pokeHoleSomewhere(chunk, 4, 5, surfaceY, 5, 11);
				pokeHoleSomewhere(chunk, 6, 7, surfaceY, 7, 9);
				pokeHoleSomewhere(chunk, 9, 10, surfaceY, 7, 9);
				pokeHoleSomewhere(chunk, 11, 12, surfaceY, 5, 11);
				pokeHoleSomewhere(chunk, 13, 14, surfaceY, 3, 13);

				break;
			case HEDGE_MAZE:
				MazeArray maze = new MazeArray(chunkOdds, 11, 11);
				for (int x = 1; x < 6; x++)
					for (int z = 1; z < 6; z++) {
						int x1 = (x - 1) * 3 + 1;
						int x2 = x * 3;
						int z1 = (z - 1) * 3 + 1;
						int z2 = z * 3;
						int xWall = x * 2;
						int zWall = z * 2;
						//TODO @@putting leaves within range of a log should prevent decay but it doesn't WHY?
						if ((x < 5) && (maze.getBit(xWall, zWall - 1) == MazeBit.WALL)) {
							chunk.setLeaves(x2, x2 + 1, surfaceY, surfaceY + 3, z1, z2, leafMaterial, true);
							chunk.setBlocks(x2, x2 + 1, surfaceY - 1, surfaceY, z1, z2, logMaterial);
						}
						if ((z < 5) && (maze.getBit(xWall - 1, zWall) == MazeBit.WALL)) {
							chunk.setLeaves(x1, x2, surfaceY, surfaceY + 3, z2, z2 + 1, leafMaterial, true);
							chunk.setBlocks(x1, x2, surfaceY - 1, surfaceY, z2, z2 + 1, logMaterial);
						}
						if ((x < 5) && (z < 5)) {
							chunk.setLeaves(x2, surfaceY, surfaceY + 3, z2, leafMaterial, true);
							chunk.setBlocks(x2, surfaceY - 1, surfaceY, z2, logMaterial);
						}
					}
				break;
			case CIRCLE_PATH:
				generateTreePark(generator, chunk, surfaceY, 6, true);
				break;
			case CROSS_PATH:
				generateTreePark(generator, chunk, surfaceY, 7, false);
				break;
			case GAZEBO:
				generateTreePark(generator, chunk, surfaceY, 7, false);
				drawGazebo(chunk, surfaceY);
				break;
			default:
				for (int x = 4; x < 12; x += 7)
					for (int z = 4; z < 12; z += 7)
						generator.coverProvider.generateRandomCoverage(generator, chunk, x, surfaceY, z, getSmallTrees());
				generateSurface(generator, chunk, false);
				scatterBiomeFlowers(generator, chunk, surfaceY);
				break;
			}

			// way down?
			if (generator.getSettings().includeCisterns) {
//				SurroundingLots neighbors = new SurroundingLots(platmap, platX, platZ);
				if (!neighbors.toNorth() && HeightInfo.isBuildableToNorth(generator, chunk)) {
//					int lowestY = generator.streetLevel - cisternDepth + 1 + waterDepth;
					lowestY = generator.streetLevel - cisternDepth + 1 + waterDepth;
					chunk.setBlocks(4, 7, lowestY, lowestY + 1, 1, 2, ledgeMaterial);
					chunk.setLadder(5, lowestY + 1, surfaceY, 1, BlockFace.SOUTH); // fixed
					chunk.setBlock(5, surfaceY - 1, 1, Material.ACACIA_TRAPDOOR, BlockFace.WEST, Half.TOP);
				}
			}
		}
	}

	/**
	 * Whether this chunk of park is a zen garden: a share of the park chunks with paths (never a maze or a water
	 * tower), in a standing world made with 7.4. Chunks two by two share the roll, so a garden may run to four.
	 */
	private boolean zenGarden(CityWorldGenerator generator, RealBlocks chunk) {
		double share = generator.getSettings().cities.lots().zenGardens();
		if (share <= 0.0 || !generator.buildingKinds || generator.getSettings().includeDecayedBuildings
				|| (centerStyle != CenterStyles.CIRCLE_PATH && centerStyle != CenterStyles.CROSS_PATH
						&& centerStyle != CenterStyles.GAZEBO))
			return false;
		long h = generator.getWorldSeed() ^ 0x7A656E67617264L // "zengard"
				^ (Math.floorDiv(chunk.sectionX, 2) * 0xC2B2AE3D27D4EB4FL) ^ (Math.floorDiv(chunk.sectionZ, 2) * 0x165667B19E3779F9L);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0p-53 < share;
	}

	/**
	 * A zen garden (owner, 2026-11-27: "can we have some 'zen garden' style parks"): raked sand, the rake's lines
	 * running straight and ringing each of three rocks; an island of moss with bamboo and an azalea in one corner, a
	 * blossom tree on another, a pond with a lily in a third, a stone lantern in the last; stepping stones in from
	 * each side. Ground, lines and rocks are palette parts ({@code park/zen_*}), by district.
	 */
	private void drawZenGarden(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int surfaceY) {
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		int cx = chunk.sectionX, cz = chunk.sectionZ, ground = surfaceY - 1;
		Material sand = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.PARK_ZEN_GROUND, district, cx, cz, Material.SAND);
		Material rake = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.PARK_ZEN_RAKE, district, cx, cz, Material.of("minecraft:smooth_sandstone"));
		Material rock = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.PARK_ZEN_ROCK, district, cx, cz, Material.MOSSY_COBBLESTONE);
		Material moss = Material.of("minecraft:moss_block"), stone = Material.SMOOTH_STONE;
		// the stepping stones: set in the ground, or, where a pack's is a thin piece, laid on the sand
		Material step = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.PARK_ZEN_STEP, district, cx, cz, stone);
		boolean laid = !step.getBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
				net.minecraft.core.BlockPos.ZERO);
		boolean turned = chunkOdds.flipCoin(); // which way the rake ran
		// which corner holds what: the four turned by one roll, so no two gardens side by side are the same
		int turn = chunkOdds.getRandomInt(4);
		int[][] corners = { { 3, 3 }, { 12, 3 }, { 12, 12 }, { 3, 12 } };
		int[] island = corners[turn], tree = corners[(turn + 1) % 4], pond = corners[(turn + 2) % 4],
				lantern = corners[(turn + 3) % 4];
		// three rocks out on the sand, clear of the corners and of the ways in
		int[][] rocks = new int[3][];
		int[][] places = { { 5, 5 }, { 10, 5 }, { 10, 10 }, { 5, 10 }, { 5, 8 }, { 10, 7 } };
		int first = chunkOdds.getRandomInt(places.length);
		for (int i = 0; i < 3; i++)
			rocks[i] = places[(first + i * 2) % places.length];
		// the ground: sand, raked in straight lines that turn to rings round each rock
		for (int x = 1; x < 15; x++)
			for (int z = 1; z < 15; z++) {
				double nearest = 99;
				for (int[] r : rocks)
					nearest = Math.min(nearest, Math.sqrt((x - r[0]) * (x - r[0]) + (z - r[1]) * (z - r[1])));
				boolean line = nearest < 3.5 ? Math.round(nearest) == 2 : (turned ? x : z) % 3 == 1;
				// A block with an axis is turned the way the rake ran here: along the field, and round each rock
				// (a pack's raked sand, its grooves drawn on it; owner, 2026-11-28: "more defined raked sand").
				boolean alongX = !turned;
				if (nearest < 3.5)
					for (int[] r : rocks)
						if (Math.sqrt((x - r[0]) * (x - r[0]) + (z - r[1]) * (z - r[1])) == nearest) {
							alongX = Math.abs(z - r[1]) > Math.abs(x - r[0]);
							break;
						}
				chunk.setBlockState(x, ground, z, alongAxis(line ? rake : sand, alongX));
				chunk.clearBlocks(x, x + 1, surfaceY, surfaceY + 4, z, z + 1);
			}
		for (int[] r : rocks) {
			chunk.setBlock(r[0], surfaceY, r[1], rock);
			if (chunkOdds.flipCoin())
				chunk.setBlock(r[0] + (chunkOdds.flipCoin() ? 1 : -1), surfaceY, r[1], rock);
			if (chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
				chunk.setBlock(r[0], surfaceY + 1, r[1], rock);
		}
		// stepping stones in from the middle of each side to the middle of the garden
		// (a stone laid on the sand is left out where a rock stands: one took the foot of a two-high rock and left
		// its top in the air, owner's picture of 2026-11-29)
		for (int i = 1; i < 15; i += 2) {
			if (i < 6 || i > 9) {
				if (!laid || chunk.isEmpty(7, surfaceY, i))
					chunk.setBlock(7, laid ? surfaceY : ground, i, step);
				if (!laid || chunk.isEmpty(i, surfaceY, 8))
					chunk.setBlock(i, laid ? surfaceY : ground, 8, step);
			}
		}
		chunk.setBlocks(7, 9, ground, ground + 1, 7, 9, stone);
		// the island: moss, a clump of bamboo, an azalea
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				chunk.setBlock(island[0] + dx, ground, island[1] + dz, moss);
		Material bamboo = Material.of("minecraft:bamboo");
		chunk.setBlocks(island[0], surfaceY, surfaceY + 3 + chunkOdds.getRandomInt(3), island[1], bamboo);
		chunk.setBlocks(island[0] + 1, surfaceY, surfaceY + 2 + chunkOdds.getRandomInt(3), island[1] - 1, bamboo);
		chunk.setBlock(island[0] - 1, surfaceY, island[1] + 1,
				Material.of(chunkOdds.flipCoin() ? "minecraft:flowering_azalea" : "minecraft:azalea"));
		// the tree: a small one in blossom, on moss
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				chunk.setBlock(tree[0] + dx, ground, tree[1] + dz, moss);
		// (a tree to a pack's wrap files like any other in a park: a hologram of one, on the file's block)
		final int treeX = tree[0], treeZ = tree[1];
		net.minecraft.world.level.block.state.BlockState under = me.daddychurchill.CityWorld.worldgen.Wraps.draw(generator,
				me.daddychurchill.CityWorld.worldgen.Wraps.TREE,
				me.daddychurchill.CityWorld.worldgen.Wraps.keyOf(chunk.getBlockX(treeX), surfaceY, chunk.getBlockZ(treeZ)),
				() -> drawZenTree(chunk, treeX, surfaceY, treeZ));
		if (under != null)
			chunk.getActualBlock(treeX, ground, treeZ).setBlockData(under);
		// the pond: still water in a rim of the garden's rock, one lily on it
		if (generator.getSettings().includeAbovegroundFluids) {
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					boolean rim = Math.abs(dx) == 1 && Math.abs(dz) == 1;
					chunk.setBlock(pond[0] + dx, ground, pond[1] + dz, rim ? rock : Material.WATER);
				}
			chunk.setBlock(pond[0], surfaceY, pond[1], Material.of("minecraft:lily_pad"));
		} else
			chunk.setBlock(pond[0], surfaceY, pond[1], rock);
		// the lantern: a stone post, the light on it
		chunk.setBlock(lantern[0], ground, lantern[1], stone);
		chunk.setBlock(lantern[0], surfaceY, lantern[1], Material.of("minecraft:cobblestone_wall"));
		chunk.setBlock(lantern[0], surfaceY + 1, lantern[1], Material.of("minecraft:lantern"));
	}

	private void drawZenTree(RealBlocks chunk, int x, int y, int z) {
		Material log = Material.of("minecraft:cherry_log"), leaves = Material.of("minecraft:cherry_leaves");
		chunk.setBlocks(x, y, y + 3, z, log);
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++) {
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				if (!corner && (dx != 0 || dz != 0))
					chunk.setLeaves(x + dx, x + dx + 1, y + 2, y + 3, z + dz, z + dz + 1, leaves, true);
				if (!corner)
					chunk.setLeaves(x + dx, x + dx + 1, y + 3, y + 4, z + dz, z + dz + 1, leaves, true);
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1)
					chunk.setLeaves(x + dx, x + dx + 1, y + 4, y + 5, z + dz, z + dz + 1, leaves, true);
			}
	}

	/** A block turned to lie along x or along z, where it has an axis to turn; as it is otherwise. */
	private static net.minecraft.world.level.block.state.BlockState alongAxis(Material material, boolean alongX) {
		net.minecraft.world.level.block.state.BlockState state = material.getBlockState();
		net.minecraft.core.Direction.Axis axis = alongX ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z;
		if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS))
			return state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS, axis);
		if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS))
			return state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, axis);
		return state;
	}

	private void generateTreePark(CityWorldGenerator generator, RealBlocks chunk, int surfaceY, int benchEnd,
			boolean singleTree) {
		boolean NW = chunkOdds.flipCoin();
		boolean NE = chunkOdds.flipCoin();
		boolean SW = chunkOdds.flipCoin();
		boolean SE = chunkOdds.flipCoin();

		Trees trees = new Trees(chunkOdds);
		Material stairs = trees.getRandomWoodStairs();
		// a pack's own bench in place of the stairs that stand for one (7.4, #cityworld:fittings/park_bench: a
		// stairs-like block, so it turns the corners the stairs do); by the chunk, no roll taken
		java.util.List<Material> benches = MaterialTags.resolve(MaterialTags.FITTINGS_PARK_BENCH);
		if (!benches.isEmpty())
			stairs = benches.get(Math.floorMod(chunk.sectionX * 31 + chunk.sectionZ, benches.size()));

		int benchStart = chunkOdds.getRandomInt(3, 3);
		if (chunkOdds.flipCoin())
			benchEnd--;

		if (benchStart == 3) {
			// cornet bit
			if (NW) {
				chunk.setStair(3, surfaceY, 3, stairs, BlockFace.NORTH, StairsShape.INNER_LEFT);
			}
			if (NE) {
				chunk.setStair(12, surfaceY, 3, stairs, BlockFace.NORTH, StairsShape.INNER_RIGHT);
			}
			if (SW) {
				chunk.setStair(3, surfaceY, 12, stairs, BlockFace.SOUTH, StairsShape.INNER_RIGHT);
			}
			if (SE) {
				chunk.setStair(12, surfaceY, 12, stairs, BlockFace.SOUTH, StairsShape.INNER_LEFT);
			}
		}
		for (int i = benchStart; i < benchEnd; i++) {
			// corner bit
			if (i == 3) {
				continue;
			}

			if (NW) {
				chunk.setBlock(i, surfaceY, 3, stairs, BlockFace.NORTH);
				chunk.setBlock(3, surfaceY, i, stairs, BlockFace.WEST);
			}
			if (NE) {
				chunk.setBlock(15 - i, surfaceY, 3, stairs, BlockFace.NORTH);
				chunk.setBlock(3, surfaceY, 15 - i, stairs, BlockFace.WEST);
			}
			if (SW) {
				chunk.setBlock(i, surfaceY, 12, stairs, BlockFace.SOUTH);
				chunk.setBlock(12, surfaceY, i, stairs, BlockFace.EAST);
			}
			if (SE) {
				chunk.setBlock(15 - i, surfaceY, 12, stairs, BlockFace.SOUTH);
				chunk.setBlock(12, surfaceY, 15 - i, stairs, BlockFace.EAST);
			}
		}

		if (singleTree) {
			// a pond inside the circle path instead of its tree, half the time (Ed's TODO)
			if (generator.getSettings().includeAbovegroundFluids && chunkOdds.flipCoin())
				drawPond(chunk, surfaceY);
			else
				generator.coverProvider.generateRandomCoverage(generator, chunk, 7, surfaceY, 7, getTallTrees());
		} else {
			if (!NW)
				generator.coverProvider.generateRandomCoverage(generator, chunk, 4, surfaceY, 4, getSmallTrees());
			if (!NE)
				generator.coverProvider.generateRandomCoverage(generator, chunk, 11, surfaceY, 4, getSmallTrees());
			if (!SW)
				generator.coverProvider.generateRandomCoverage(generator, chunk, 4, surfaceY, 11, getSmallTrees());
			if (!SE)
				generator.coverProvider.generateRandomCoverage(generator, chunk, 11, surfaceY, 11, getSmallTrees());
		}
		// a bench beside the path in each quadrant that has no bench ring, facing the path, its back to the tree
		if (!singleTree) {
			if (!NW)
				pathBench(chunk, surfaceY, stairs, 6, 3, BlockFace.WEST);
			if (!NE)
				pathBench(chunk, surfaceY, stairs, 9, 3, BlockFace.EAST);
			if (!SW)
				pathBench(chunk, surfaceY, stairs, 6, 11, BlockFace.WEST);
			if (!SE)
				pathBench(chunk, surfaceY, stairs, 9, 11, BlockFace.EAST);
		}
		generateSurface(generator, chunk, false);
		scatterBiomeFlowers(generator, chunk, surfaceY);
	}

	/** Two stair seats at {@code x}, {@code z} and {@code z + 1}; {@code back} is the side the backrest is on. */
	private void pathBench(RealBlocks chunk, int surfaceY, Material stairs, int x, int z, BlockFace back) {
		for (int i = 0; i < 2; i++)
			if (chunk.isEmpty(x, surfaceY, z + i) && !chunk.isEmpty(x, surfaceY - 1, z + i))
				chunk.setBlock(x, surfaceY, z + i, stairs, back);
	}

	/** A small round pond in the middle of the circle path, clay under the water and a lily pad or two on it. */
	private void drawPond(RealBlocks chunk, int surfaceY) {
		for (int x = 5; x <= 10; x++)
			for (int z = 5; z <= 10; z++) {
				double dx = x - 7.5, dz = z - 7.5;
				if (dx * dx + dz * dz > 6.5)
					continue;
				chunk.setBlock(x, surfaceY - 2, z, Material.CLAY);
				chunk.setBlock(x, surfaceY - 1, z, Material.WATER);
				chunk.clearBlocks(x, surfaceY, surfaceY + 2, z);
				if (chunkOdds.playOdds(Odds.oddsUnlikely))
					chunk.setBlock(x, surfaceY, z, Material.LILY_PAD);
			}
	}

	/**
	 * A gazebo over the crossing of the paths (Ed's TODO): a 6x6 floor of stone bricks, a fence post at each corner,
	 * a two-step roof of dark oak stairs under a slab cap, and a lantern hung from the middle. Open on every side, so
	 * the paths run through it.
	 */
	private void drawGazebo(RealBlocks chunk, int surfaceY) {
		int roof = surfaceY + 3;
		chunk.setBlocks(5, 11, surfaceY - 1, 5, 11, Material.STONE_BRICKS);
		chunk.clearBlocks(5, 11, surfaceY, roof + 3, 5, 11);
		for (int[] c : new int[][] { { 5, 5 }, { 5, 10 }, { 10, 5 }, { 10, 10 } })
			chunk.setBlocks(c[0], surfaceY, roof, c[1], Material.OAK_FENCE);
		// the eaves, their high sides inward, then the next ring up, then the cap
		for (int step = 0; step < 2; step++) {
			int lo = 5 + step, hi = 10 - step, y = roof + step;
			for (int i = lo; i <= hi; i++) {
				chunk.setBlock(i, y, lo, Material.DARK_OAK_STAIRS, BlockFace.SOUTH);
				chunk.setBlock(i, y, hi, Material.DARK_OAK_STAIRS, BlockFace.NORTH);
			}
			for (int i = lo + 1; i < hi; i++) {
				chunk.setBlock(lo, y, i, Material.DARK_OAK_STAIRS, BlockFace.EAST);
				chunk.setBlock(hi, y, i, Material.DARK_OAK_STAIRS, BlockFace.WEST);
			}
			chunk.setBlocks(lo + 1, hi, y, lo + 1, hi, Material.DARK_OAK_PLANKS);
		}
		chunk.setBlocks(7, 9, roof + 2, 7, 9, Material.DARK_OAK_SLAB);
		chunk.setBlockState(7, roof - 1, 7, net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState()
				.setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
	}

	private void pokeHoleSomewhere(RealBlocks chunk, int x1, int x2, int y, int z1, int z2) {
		int x = chunkOdds.getRandomInt(x1, x2 - x1);
		int z = chunkOdds.getRandomInt(z1, z2 - z1);
		chunk.setBlock(x, y - 1, z, grassMaterial);
		chunk.clearBlocks(x, y, y + 4, z);
	}

	private int lastX;
	private int lastY;
	private int lastZ;
	private Material lastColor;

	private void startLabyrinth(RealBlocks chunk, int x, int y, int z, Material color) {
		lastX = x;
		lastY = y;
		lastZ = z;
		lastColor = color;
		chunk.setBlock(lastX, lastY, lastZ, lastColor);
	}

	private void changeColor(Material color) {
		lastColor = color;
	}

	private void contLabyrinth(RealBlocks chunk, int newX, int newZ) {
		if (lastX == newX) {
			if (lastZ < newZ) {
				for (int z = lastZ + 1; z < newZ; z++)
					chunk.setBlock(newX, lastY, z, lastColor);
			} else if (lastZ > newZ) {
				for (int z = newZ + 1; z < lastZ; z++)
					chunk.setBlock(newX, lastY, z, lastColor);
			}
		}
		if (lastZ == newZ) {
			if (lastX < newX) {
				for (int x = lastX + 1; x < newX; x++)
					chunk.setBlock(x, lastY, newZ, lastColor);
			} else if (lastX > newX) {
				for (int x = newX + 1; x < lastX; x++)
					chunk.setBlock(x, lastY, newZ, lastColor);
			}
		}
		lastX = newX;
		lastZ = newZ;
		chunk.setBlock(lastX, lastY, lastZ, lastColor);
	}
}
