package me.daddychurchill.CityWorld.Plats.Rural;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.Environment;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConnectedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageSets;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageType;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.ClimateZone;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import me.daddychurchill.CityWorld.Support.SurroundingLots;

public class FarmLot extends ConnectedLot {

	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.FARMWORKS;
	}

	// TODO Apple farm?
	// TODO PPPwPPPPPPwPPP based
	// wheat/flower/grass/mushroom/netherwart/dead/none/fallow
	// TODO SPSwSPSSPSwSPS based pumpkin/melon/dead/none/fallow
	// TODO wPPwPPwwPPwPPw based cane/dead/none/fallow

	public enum CropType {
		FALLOW, TRELLIS, VINES, GRASS, FERN, /* DEAD_GRASS, */ CACTUS, REED, DANDELION, DEAD_BUSH, POPPY, BLUE_ORCHID,
		ALLIUM, AZURE_BLUET, OXEYE_DAISY, RED_TULIP, ORANGE_TULIP, WHITE_TULIP, PINK_TULIP, SUNFLOWER, LILAC,
		TALL_GRASS, TALL_FERN, ROSE_BUSH, PEONY, EMERALD_GREEN, OAK_SAPLING, BIRCH_SAPLING, JUNGLE_SAPLING,
		ACACIA_SAPLING, DARK_OAK_SAPLING, OAK_TREE, PINE_TREE, BIRCH_TREE, JUNGLE_TREE, SWAMP_TREE, ACACIA_TREE, WHEAT,
		CARROT, POTATO, MELON, PUMPKIN, BEETROOT, BROWN_MUSHROOM, RED_MUSHROOM, NETHERWART, SHORT_FLOWERS, TALL_FLOWERS,
		ALL_FLOWERS, SHORT_PLANTS, TALL_PLANTS, ALL_PLANTS, PRARIE_PLANTS, EDIBLE_PLANTS, NETHER_PLANTS, DECAY_PLANTS,
		PADDOCK, HOTAIR_BALLOON, HAYSTACK, COCOA
	}

	private CropType cropType;

	private boolean directionNorthSouth;
	private double oddsOfCrop = Odds.oddsExtremelyLikely;

	/**
	 * What this field is growing, for {@code /cityinfo} and a map mod's hover text.
	 *
	 * <p>Farms are the commonest thing to point at outside a city and they were answering with
	 * nothing at all, because the interior slot was built for buildings. The crop is chosen in the
	 * constructor — at plan time — so it can be named for a chunk nobody has visited, same as
	 * everything else on the plan.
	 */
	@Override
	public String getInteriorDescription() {
		return switch (cropType) {
		case FALLOW -> "Fallow field";
		case PADDOCK -> "Paddock, livestock";
		case HAYSTACK -> "Haystacks";
		case HOTAIR_BALLOON -> "Balloon field";
		case COCOA -> "Cocoa plantation";
		case VINES -> "Vineyard";
		case TRELLIS -> "Trellised crop";
		case REED -> "Reed beds";
		case CACTUS -> "Cactus field";
		case GRASS, TALL_GRASS, FERN, TALL_FERN, EMERALD_GREEN -> "Pasture";
		case DEAD_BUSH -> "Dead scrub";
		case DECAY_PLANTS -> "Ruined field";
		case BROWN_MUSHROOM, RED_MUSHROOM -> "Mushroom beds";
		case NETHERWART -> "Netherwart";
		case NETHER_PLANTS -> "Nether growth";
		case SHORT_FLOWERS, TALL_FLOWERS, ALL_FLOWERS -> "Flower field";
		case SHORT_PLANTS, TALL_PLANTS, ALL_PLANTS, PRARIE_PLANTS, EDIBLE_PLANTS -> "Mixed planting";
		case OAK_SAPLING, BIRCH_SAPLING, JUNGLE_SAPLING, ACACIA_SAPLING, DARK_OAK_SAPLING ->
			orchard(cropType.name().replace("_SAPLING", ""), "sapling orchard");
		case OAK_TREE, PINE_TREE, BIRCH_TREE, JUNGLE_TREE, SWAMP_TREE, ACACIA_TREE ->
			orchard(cropType.name().replace("_TREE", ""), "orchard");
		default -> field(cropType.name());
		};
	}

	/** {@code OAK} + {@code "orchard"} -> {@code "Oak orchard"}. */
	private static String orchard(String species, String kind) {
		return readable(species) + " " + kind;
	}

	/** {@code WHEAT} -> {@code "Wheat field"} — the flowers and crops that need no special wording. */
	private static String field(String crop) {
		return readable(crop) + " field";
	}

	private static String readable(String name) {
		String words = name.replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
		return Character.toUpperCase(words.charAt(0)) + words.substring(1);
	}

	public FarmLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		style = LotStyle.STRUCTURE;
		cropType = CropType.FALLOW;
		directionNorthSouth = chunkOdds.flipCoin();

		// crop type please
		if (platmap.generator.worldEnvironment == Environment.NETHER)
			if (platmap.generator.getSettings().includeDecayedNature)
				cropType = setDecayedNetherCrop();
			else
				cropType = setNetherCrop();
		else if (platmap.generator.getSettings().includeDecayedNature)
			cropType = setDecayedNormalCrop();
		else if (platmap.generator.isModernStyle())
			// MODERN: pick a crop that fits the biome climate this farm sits in — cane and cactus in the
			// hot dry lands, spruce and beets where it's cold, jungle and melons in the warm wet, etc.
			cropType = setModernCrop(ClimateZone.at(platmap.generator, chunkX, chunkZ));
		else
			cropType = setNormalCrop();

		// no field left fallow (cities.lots.fallowFields, 7.4; owner, 2026-11-30, of a field of bare hydroponic
		// mat: "should probably skip fallow for cyberpunk"): a plain crop instead, by the chunk's place (no dice)
		if (cropType == CropType.FALLOW && !platmap.generator.getSettings().includeDecayedNature
				&& platmap.generator.worldEnvironment != Environment.NETHER
				&& !platmap.generator.getSettings().cities.lots().fallowFields()) {
			CropType[] plain = { CropType.WHEAT, CropType.CARROT, CropType.POTATO, CropType.BEETROOT };
			cropType = plain[Math.floorMod(chunkX * 31 + chunkZ * 17, plain.length)];
		}

		if (!platmap.generator.getSettings().includeAirborneStructures && cropType == CropType.HOTAIR_BALLOON)
			cropType = CropType.PADDOCK;
		if (cropType == CropType.HOTAIR_BALLOON && chunkOdds.playOdds(Odds.oddsPrettyLikely))
			cropType = CropType.PADDOCK;

		// decayed world?
		if (platmap.generator.getSettings().includeDecayedNature)
			oddsOfCrop = Odds.oddsSomewhatUnlikely;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new FarmLot(platmap, chunkX, chunkZ);
	}

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof FarmLot) {
			FarmLot relativeFarm = (FarmLot) relative;

			directionNorthSouth = relativeFarm.directionNorthSouth;
			cropType = relativeFarm.cropType;
		}
		return result;
	}

	protected final static Material cropNone = Material.DIRT;
	protected Material waterMaterial = Material.WATER;

	private final static Material poleMaterial = Material.SPRUCE_FENCE;
	private final static Material trellisMaterial = Material.SPRUCE_PLANKS;

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
//		return generator.streetLevel + DataContext.FloorHeight * 3 + 1;
		return generator.streetLevel;
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {

		// look around
		SurroundingLots farms = new SurroundingLots(platmap, platX, platZ);

		// what type of ground do we have
		chunk.setLayer(generator.streetLevel - 1, 2, generator.oreProvider.surfaceMaterial);

		// in-between bits bits
		// the track between fields: Macaw's Paths' gravel or dirt track when installed (#cityworld:fittings/track)
		Material dividerMaterial = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
				me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_TRACK, chunkOdds.fork(), Material.GRASS_PATH);
		if (generator.worldEnvironment == Environment.NETHER) {
			dividerMaterial = Material.SOUL_SAND;
		}

		// draw the isolation blocks
//		if (!farms.toNorth()) {
//			chunk.setBlocks(1, 15, generator.streetLevel, 0, 1, dividerMaterial);
//			if (farms.toWest())
//				chunk.setBlock(0, generator.streetLevel, 0, dividerMaterial);
//			if (farms.toEast())
//				chunk.setBlock(15, generator.streetLevel, 0, dividerMaterial);
//		}
//		if (!farms.toSouth()) {
//			chunk.setBlocks(1, 15, generator.streetLevel, 15, 16, dividerMaterial);
//			if (farms.toWest())
//				chunk.setBlock(0, generator.streetLevel, 15, dividerMaterial);
//			if (farms.toEast())
//				chunk.setBlock(15, generator.streetLevel, 15, dividerMaterial);
//		}
//		if (!farms.toWest()) {
//			chunk.setBlocks(0, 1, generator.streetLevel, 1, 15, dividerMaterial);
//			if (farms.toNorth())
//				chunk.setBlock(0, generator.streetLevel, 0, dividerMaterial);
//			if (farms.toSouth())
//				chunk.setBlock(0, generator.streetLevel, 15, dividerMaterial);
//		}
//		if (!farms.toEast()) {
//			chunk.setBlocks(15, 16, generator.streetLevel, 1, 15, dividerMaterial);
//			if (farms.toNorth())
//				chunk.setBlock(15, generator.streetLevel, 0, dividerMaterial);
//			if (farms.toSouth())
//				chunk.setBlock(15, generator.streetLevel, 15, dividerMaterial);
//		}

		if (!farms.toNorth())
			chunk.setBlocks(1, 15, generator.streetLevel, 0, 1, dividerMaterial);
		if (!farms.toSouth())
			chunk.setBlocks(1, 15, generator.streetLevel, 15, 16, dividerMaterial);
		if (!farms.toWest())
			chunk.setBlocks(0, 1, generator.streetLevel, 1, 15, dividerMaterial);
		if (!farms.toEast())
			chunk.setBlocks(15, 16, generator.streetLevel, 1, 15, dividerMaterial);
		if (!farms.toNorthWest())
			chunk.setBlock(0, generator.streetLevel, 0, dividerMaterial);
		if (!farms.toNorthEast())
			chunk.setBlock(15, generator.streetLevel, 0, dividerMaterial);
		if (!farms.toSouthWest())
			chunk.setBlock(0, generator.streetLevel, 15, dividerMaterial);
		if (!farms.toSouthEast())
			chunk.setBlock(15, generator.streetLevel, 15, dividerMaterial);
	}

	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		int ground = generator.streetLevel + 1;

		Material fallowMaterial = generator.shapeProvider.findAtmosphereMaterialAt(generator, ground - 1);
		boolean fallowField = fallowMaterial != Material.AIR;

		soil = fieldSoil(generator, platmap);
		// a barn in place of a field of stacked hay (cities.lots.barns, 7.4)
		if (isBarn(generator, ground)) {
			drawBarn(generator, platmap, chunk, ground, platX, platZ);
			return;
		}
		// a vertical farm (cities.lots.verticalFarms, 7.4) is the same field several times over, one above another
		int tiers = tiersOf(generator, ground);
		for (int tier = 0; tier < tiers; tier++) {
			if (tier > 0)
				drawDeck(generator, platmap, chunk, ground + tier * TIER - 2, platX, platZ);
			drawCrop(generator, platmap, chunk, context, ground + tier * TIER, fallowMaterial, fallowField);
			if (packBed)
				sweepBed(chunk, ground + tier * TIER);
		}
		finishField(generator, platmap, chunk, ground, platX, platZ, tiers);
	}

	/**
	 * A pack's bed laid whole (palette part {@code farm/soil}): what a crop was planted in is the bed too. The
	 * cover provider tills farmland under whatever it plants, so a field of melons on a hydroponic mat came out
	 * rows of mat and rows of earth (owner, 2026-11-28: "still some soil").
	 */
	private void sweepBed(SupportBlocks chunk, int cropY) {
		for (int x = 1; x < 15; x++)
			for (int z = 1; z < 15; z++)
				if (chunk.isOfTypes(x, cropY - 1, z, Material.FARMLAND, Material.DIRT, Material.COARSE_DIRT,
						Material.GRASS_BLOCK))
					chunk.setBlock(x, cropY - 1, z, soil);
	}

	/** One bed of the field's crop, at {@code cropY}: the ground's, or a rack's in a vertical farm. */
	private void drawCrop(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, DataContext context, int cropY,
			Material fallowMaterial, boolean fallowField) {
		// a flooded field of a crop that stands in water (rice), in place of the crop this field would have grown
		Material paddy = fallowField ? null : paddyCrop(generator);
		if (paddy != null) {
			paddyField(chunk, cropY, paddy);
			return;
		}

		if (!fallowField)
			switch (cropType) {
			case PADDOCK:
				chunk.setWalls(1, 15, cropY, cropY + 1, 1, 15, me.daddychurchill.CityWorld.Support.MaterialTags.pick(
						me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_FARM_FENCE, platmap.getOddsGenerator(), Material.SPRUCE_FENCE));
				Material gate = me.daddychurchill.CityWorld.Support.MaterialTags.pick(
						me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_GATE, platmap.getOddsGenerator(), Material.SPRUCE_FENCE_GATE);

				if (chunkOdds.flipCoin())
					chunk.setGate(7, cropY, 1, gate, BlockFace.NORTH, chunkOdds.playOdds(Odds.oddsUnlikely));
				if (chunkOdds.flipCoin())
					chunk.setGate(7, cropY, 14, gate, BlockFace.SOUTH, chunkOdds.playOdds(Odds.oddsUnlikely));
				if (chunkOdds.flipCoin())
					chunk.setGate(1, cropY, 7, gate, BlockFace.WEST, chunkOdds.playOdds(Odds.oddsUnlikely));
				if (chunkOdds.flipCoin())
					chunk.setGate(14, cropY, 7, gate, BlockFace.EAST, chunkOdds.playOdds(Odds.oddsUnlikely));
				break;
			case TRELLIS:
			case VINES:
				buildVineyard(chunk, cropY);
				break;
			case GRASS:
			case FERN:
//			case DEAD_GRASS:
			case DANDELION:
			case POPPY:
			case BLUE_ORCHID:
			case ALLIUM:
			case AZURE_BLUET:
			case OXEYE_DAISY:
			case RED_TULIP:
			case ORANGE_TULIP:
			case WHITE_TULIP:
			case PINK_TULIP:
			case SUNFLOWER:
			case LILAC:
			case TALL_GRASS:
			case TALL_FERN:
			case ROSE_BUSH:
			case PEONY:
			case EMERALD_GREEN:
			case SHORT_FLOWERS:
			case TALL_FLOWERS:
			case ALL_FLOWERS:
			case SHORT_PLANTS:
			case TALL_PLANTS:
			case ALL_PLANTS:
			case DECAY_PLANTS:
				if (generator.getSettings().includeAbovegroundFluids)
					plowField(chunk, cropY, Material.COARSE_DIRT, waterMaterial, 2);
				else
					fallowField = true;
				break;
			case PRARIE_PLANTS:
			case OAK_SAPLING:
			case BIRCH_SAPLING:
			case ACACIA_SAPLING:
			case JUNGLE_SAPLING:
			case DARK_OAK_SAPLING:
			case OAK_TREE:
			case PINE_TREE:
			case BIRCH_TREE:
			case JUNGLE_TREE:
			case ACACIA_TREE:
			case SWAMP_TREE:
			case COCOA:
				// leave the grass alone
				break;
			case CACTUS:
				plowField(chunk, cropY, Material.SAND, Material.SAND, 2);
				break;
			case REED:
				if (generator.getSettings().includeAbovegroundFluids)
					plowField(chunk, cropY, Material.SAND, waterMaterial, 2);
				else
					fallowField = true;
				break;
			case DEAD_BUSH:
				plowField(chunk, cropY, Material.COARSE_DIRT, fallowMaterial, 2);
				break;
			case WHEAT:
			case CARROT:
			case POTATO:
			case BEETROOT:
				if (generator.getSettings().includeAbovegroundFluids)
					plowField(chunk, cropY, soil, waterMaterial, 2);
				else
					fallowField = true;
				break;
			case MELON:
			case PUMPKIN:
			case EDIBLE_PLANTS:
				if (generator.getSettings().includeAbovegroundFluids)
					plowField(chunk, cropY, soil, waterMaterial, 3);
				else
					fallowField = true;
				break;
			case BROWN_MUSHROOM:
			case RED_MUSHROOM:
				plowField(chunk, cropY, Material.MYCELIUM, fallowMaterial, 2);
				break;
			case NETHERWART:
				plowField(chunk, cropY, Material.SOUL_SAND, fallowMaterial, 2);
				break;
			case NETHER_PLANTS:
				plowField(chunk, cropY, Material.SOUL_SAND, fallowMaterial, 2);
				break;
			case FALLOW:
				fallowField = true;
				break;
			case HOTAIR_BALLOON:
				break;
			}

		if (fallowField)
			plowField(chunk, cropY, Material.COARSE_DIRT, fallowMaterial, 2);
		else {
			switch (cropType) {
			case FALLOW:
			case TRELLIS:
				break;
			case PADDOCK:
				generateSurface(generator, chunk, false);
				generator.spawnProvider.spawnAnimals(generator, chunk, chunkOdds, 7, cropY, 7);
				// a bale or two in the middle — kept well clear of the perimeter fence so the animals
				// can't use it to hop the fence and escape
				if (chunkOdds.playOdds(Odds.oddsLikely)) {
					chunk.setBlock(7, cropY, 7, Material.HAY_BLOCK);
					if (chunkOdds.flipCoin())
						chunk.setBlock(8, cropY, 7, Material.HAY_BLOCK);
					if (chunkOdds.flipCoin())
						chunk.setBlock(7, cropY, 8, Material.HAY_BLOCK);
				}
				break;
			case HAYSTACK:
				haystackField(chunk, cropY);
				generateSurface(generator, chunk, false);
				break;
			case VINES:
				plantVineyard(chunk, cropY, Material.VINE);
				break;
			case GRASS:
				plantField(generator, chunk, cropY, CoverageType.GRASS, 1, 2);
				break;
			case FERN:
				plantField(generator, chunk, cropY, CoverageType.FERN, 1, 2);
				break;
//			case DEAD_GRASS:
//				plantField(generator, chunk, croplevel, CoverageType.DEAD_GRASS, 1, 2);
//				break;
			case CACTUS:
				plantField(generator, chunk, cropY, CoverageType.CACTUS, 2, 2);
				break;
			case REED:
				plantField(generator, chunk, cropY, CoverageType.REED, 1, 2);
				break;
			case DANDELION:
				plantOneSpecies(generator, chunk, cropY, CoverageType.DANDELION, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case DEAD_BUSH:
				plantField(generator, chunk, cropY, CoverageType.DEAD_BUSH, 1, 2);
				break;
			case POPPY:
				plantOneSpecies(generator, chunk, cropY, CoverageType.POPPY, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case BLUE_ORCHID:
				plantOneSpecies(generator, chunk, cropY, CoverageType.BLUE_ORCHID, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case ALLIUM:
				plantOneSpecies(generator, chunk, cropY, CoverageType.ALLIUM, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case AZURE_BLUET:
				plantOneSpecies(generator, chunk, cropY, CoverageType.AZURE_BLUET, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case OXEYE_DAISY:
				plantOneSpecies(generator, chunk, cropY, CoverageType.OXEYE_DAISY, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case RED_TULIP:
				plantOneSpecies(generator, chunk, cropY, CoverageType.RED_TULIP, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case ORANGE_TULIP:
				plantOneSpecies(generator, chunk, cropY, CoverageType.ORANGE_TULIP, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case WHITE_TULIP:
				plantOneSpecies(generator, chunk, cropY, CoverageType.WHITE_TULIP, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case PINK_TULIP:
				plantOneSpecies(generator, chunk, cropY, CoverageType.PINK_TULIP, MaterialTags.FARM_FLOWERS, 1, 2);
				break;
			case SUNFLOWER:
				plantOneSpecies(generator, chunk, cropY, CoverageType.SUNFLOWER, MaterialTags.FARM_TALL_FLOWERS, 1, 2);
				break;
			case LILAC:
				plantOneSpecies(generator, chunk, cropY, CoverageType.LILAC, MaterialTags.FARM_TALL_FLOWERS, 1, 2);
				break;
			case TALL_GRASS:
				plantField(generator, chunk, cropY, CoverageType.TALL_FERN, 1, 2);
				break;
			case TALL_FERN:
				plantField(generator, chunk, cropY, CoverageType.TALL_FERN, 1, 2);
				break;
			case ROSE_BUSH:
				plantOneSpecies(generator, chunk, cropY, CoverageType.ROSE_BUSH, MaterialTags.FARM_TALL_FLOWERS, 1, 2);
				break;
			case PEONY:
				plantOneSpecies(generator, chunk, cropY, CoverageType.PEONY, MaterialTags.FARM_TALL_FLOWERS, 1, 2);
				break;
			case EMERALD_GREEN:
				plantField(generator, chunk, cropY, CoverageType.EMERALD_GREEN, 2, 2);
				break;
			case OAK_SAPLING:
				plantSaplings(generator, chunk, cropY, CoverageType.OAK_SAPLING);
				generateSurface(generator, chunk, false);
				break;
			case BIRCH_SAPLING:
				plantSaplings(generator, chunk, cropY, CoverageType.BIRCH_SAPLING);
				generateSurface(generator, chunk, false);
				break;
			case JUNGLE_SAPLING:
				plantSaplings(generator, chunk, cropY, CoverageType.JUNGLE_SAPLING);
				break;
			case ACACIA_SAPLING:
				plantSaplings(generator, chunk, cropY, CoverageType.ACACIA_SAPLING);
				break;
			case DARK_OAK_SAPLING:
				plantSaplings(generator, chunk, cropY, CoverageType.DARK_OAK_SAPLING);
				break;
			case OAK_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.OAK_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.OAK_TREES);
				generateSurface(generator, chunk, false);
				break;
			case PINE_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.PINE_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.PINE_TREES);
				break;
			case BIRCH_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.BIRCH_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.BIRCH_TREES);
				generateSurface(generator, chunk, false);
				break;
			case JUNGLE_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.JUNGLE_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.JUNGLE_TREES);
				break;
			case ACACIA_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.ACACIA_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.ACACIA_TREES);
				break;
			case SWAMP_TREE:
				if (!plantFruitOrchard(generator, chunk, cropY, orchardPoolFor(CropType.SWAMP_TREE)))
					plantTrees(generator, chunk, cropY, CoverageSets.SWAMP_TREES);
				break;
			case COCOA:
				plantCocoa(chunk, cropY);
				break;
			case WHEAT:
				plantPooledField(generator, chunk, cropY, CoverageType.WHEAT, 1, 2);
				break;
			case CARROT:
				plantPooledField(generator, chunk, cropY, CoverageType.CARROTS, 1, 2);
				break;
			case POTATO:
				plantPooledField(generator, chunk, cropY, CoverageType.POTATO, 1, 2);
				break;
			case BEETROOT:
				plantPooledField(generator, chunk, cropY, CoverageType.BEETROOT, 1, 2);
				break;
			case MELON:
				plantField(generator, chunk, cropY, CoverageType.MELON, 1, 3);
				break;
			case PUMPKIN:
				plantField(generator, chunk, cropY, CoverageType.PUMPKIN, 1, 3);
				break;
			case BROWN_MUSHROOM:
				plantField(generator, chunk, cropY, CoverageType.BROWN_MUSHROOM, 1, 2);
				break;
			case RED_MUSHROOM:
				plantField(generator, chunk, cropY, CoverageType.RED_MUSHROOM, 1, 2);
				break;
			case NETHERWART:
				plantField(generator, chunk, cropY, CoverageType.NETHERWART, 1, 2);
				break;
			case SHORT_FLOWERS:
				plantPooledFlowers(generator, chunk, cropY, CoverageSets.SHORT_FLOWERS, 1, 2);
				break;
			case TALL_FLOWERS:
				plantField(generator, chunk, cropY, CoverageSets.TALL_FLOWERS, 1, 2);
				break;
			case ALL_FLOWERS:
				plantPooledFlowers(generator, chunk, cropY, CoverageSets.ALL_FLOWERS, 1, 2);
				break;
			case SHORT_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.SHORT_PLANTS, 1, 2);
				break;
			case TALL_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.TALL_PLANTS, 2, 2);
				break;
			case ALL_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.ALL_PLANTS, 2, 2);
				break;
			case PRARIE_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.PRARIE_PLANTS, 1, 3);
				break;
			case EDIBLE_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.EDIBLE_PLANTS, 1, 3);
				break;
			case NETHER_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.NETHER_PLANTS, 1, 2);
				break;
			case DECAY_PLANTS:
				plantField(generator, chunk, cropY, CoverageSets.DECAY_PLANTS, 1, 2);
				break;
			case HOTAIR_BALLOON:
				if (!generator.getSettings().includeDecayedNature) {

					// place stuff
					generateSurface(generator, chunk, false);

					// hot air balloon
					generator.reportLocation("balloon", "Hot Air Balloon, Landed", chunk);
					generator.structureInAirProvider.generateHotairBalloon(generator, chunk, context, cropY + 1,
							chunkOdds);

					// tie a string on it
					chunk.setBlocks(5, cropY, cropY + 2, 5, Material.IRON_BARS);
					chunk.setBlocks(10, cropY, cropY + 2, 10, Material.IRON_BARS);
				}
				break;
			}
		}

	}

	/** What every field ends with, whatever grew in it: the farmer's composter, and the decay if the world has it. */
	private void finishField(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cropY, int platX,
			int platZ, int tiers) {
		// a field under glass (cities.lots.greenhouses, 7.4): the whole field's roll, so its chunks agree
		if (underGlass(generator, cropY))
			drawGreenhouse(generator, platmap, chunk, cropY, platX, platZ, tiers);

		// a composter at the field edge — the farmer's workstation, so a wandering villager can take up
		// the profession. MODERN job-block dressing, gated with shops; skipped in decayed/nether farms.
		if (generator.getSettings().includeShops && generator.worldEnvironment != Environment.NETHER
				&& !generator.getSettings().includeDecayedNature && chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
			placeFarmWorkstation(generator, chunk, cropY);

		if (generator.getSettings().includeDecayedNature)
			destroyLot(generator, cropY - 3, cropY + 3);
	}

	/**
	 * Whether this field stands under glass: a share of the fields of low crops ({@code cities.lots.greenhouses}),
	 * in a world made with 7.4. Never a paddock, a haystack, an orchard or a field left fallow.
	 */
	private boolean underGlass(CityWorldGenerator generator, int cropY) {
		double share = generator.getSettings().cities.lots().greenhouses();
		if (share <= 0.0 || !generator.buildingKinds
				|| generator.shapeProvider.findAtmosphereMaterialAt(generator, cropY - 1) != Material.AIR)
			return false;
		return lowCrop() && fieldRoll(7, 10000) < share * 10000;
	}

	/** Whether this field grows a crop in a bed: not a paddock, a haystack, an orchard or a field left fallow. */
	private boolean lowCrop() {
		switch (cropType) {
		case FALLOW:
		case PADDOCK:
		case HAYSTACK:
		case HOTAIR_BALLOON:
		case COCOA:
		case OAK_TREE:
		case PINE_TREE:
		case BIRCH_TREE:
		case JUNGLE_TREE:
		case SWAMP_TREE:
		case ACACIA_TREE:
			return false;
		default:
			return true;
		}
	}

	/** A rack's height in a vertical farm: its deck, its bed, its crop and two of air for the lamps' light. */
	private static final int TIER = 5;

	/**
	 * How many beds this field has, one above another: one, or three to {@code cities.lots.verticalFarmTiers}
	 * (five as shipped; owner, 2026-11-28: "can they go even taller") in a vertical farm (owner,
	 * 2026-11-27: "stacked vertical farming units"), a share of the fields under glass
	 * ({@code cities.lots.verticalFarms}) whose crop stays low: grain, roots, gourds, mushrooms, a paddy.
	 */
	private int tiersOf(CityWorldGenerator generator, int cropY) {
		double share = generator.getSettings().cities.lots().verticalFarms();
		if (share <= 0.0 || !underGlass(generator, cropY))
			return 1;
		switch (cropType) {
		case WHEAT:
		case CARROT:
		case POTATO:
		case BEETROOT:
		case MELON:
		case PUMPKIN:
		case BROWN_MUSHROOM:
		case RED_MUSHROOM:
		case NETHERWART:
		case EDIBLE_PLANTS:
			int most = Math.max(3, generator.getSettings().cities.lots().verticalFarmTiers());
			return fieldRoll(8, 10000) < share * 10000 ? 3 + fieldRoll(9, most - 2) : 1;
		default:
			return 1;
		}
	}

	/**
	 * A rack's deck in a vertical farm: the greenhouse's frame from edge to edge under the bed, a lamp let into it
	 * every fourth cell each way to light the bed below.
	 */
	private void drawDeck(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int y, int platX, int platZ) {
		// inside the house's walls, which stand a cell in from the lot's edge where the field ends
		me.daddychurchill.CityWorld.Support.SurroundingLots near = new me.daddychurchill.CityWorld.Support.SurroundingLots(
				platmap, platX, platZ);
		int x1 = near.toWest() ? 0 : 1, x2 = near.toEast() ? 15 : 14, z1 = near.toNorth() ? 0 : 1, z2 = near.toSouth() ? 15 : 14;
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		int key = (int) getConnectedKey();
		Material frame = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_FRAME, district, key, 0, Material.WHITE_CONCRETE);
		Material light = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_LIGHT, district, key, 0, Material.SEA_LANTERN);
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++)
				chunk.setBlock(x, y, z, x % 4 == 2 && z % 4 == 2 ? light : frame);
	}

	/**
	 * A greenhouse over this chunk of the field (owner, 2026-11-27: "rows of factory processed crops in glass
	 * greenhouse"): a wall of glass between posts along every edge the field ends at, and a roof of glass in two
	 * spans a chunk, their ridges running with the crop rows, a gutter in each valley and a lamp under each ridge.
	 * Chunks of one field join into one house: the spans are a chunk's half, so they meet. Its frame, glass, lamps
	 * and doors are palette parts ({@code farm/greenhouse_*}), by district.
	 */
	private void drawGreenhouse(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cropY, int platX,
			int platZ, int tiers) {
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		int key = (int) getConnectedKey(); // one pick a field
		Material frame = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_FRAME, district, key, 0, Material.WHITE_CONCRETE);
		Material glass = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_GLASS, district, key, 0, Material.GLASS);
		Material light = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_LIGHT, district, key, 0, Material.SEA_LANTERN);
		Material door = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_DOOR, district, key, 0, null);
		// a vertical farm's house stands over all its racks
		drawShell(generator, platmap, chunk, cropY, platX, platZ, cropY + 5 + (tiers - 1) * TIER, frame, glass, glass,
				light, door, false);
		// ...and has a way up them (owner, 2026-11-30: "need ladders or some method to get to higher floors"): a
		// ladder on the post in the middle of the chunk, through a hatch in each deck and its bed
		if (tiers > 1) {
			int top = cropY + (tiers - 1) * TIER;
			for (int y = cropY; y <= top; y++)
				if (!chunk.isEmpty(8, y, 9))
					chunk.setBlock(8, y, 9, Material.AIR);
			chunk.setLadder(8, cropY, top + 2, 9, BlockFace.SOUTH);
		}
	}

	/**
	 * The house a field stands in, a greenhouse's or a barn's. Its walls stand one cell in from the lot's edge on
	 * every side the field ends at, so the strip outside them is the street's: it is paved as the pavement is
	 * (palette part {@code street/sidewalk}, where a pack names one), and a slab pavement runs on to the wall
	 * instead of stopping at the lot (owner, 2026-11-28: "the building goes to edge of the lot so the slab stops.
	 * so move walls in one"). A doorway two wide stands in the middle of a wall only where a road is on the other
	 * side of it (a door in every wall opened on to the next building's: "doors can't be walked through"), hung
	 * with {@code door} as a pair where a pack names one. Where the strip outside is paved, or {@code everySide}
	 * says so (a barn), every wall has one: the strip is a way round (owner, 2026-11-30: "only doors on one side";
	 * of a barn: "no doorway to enter"). On a pavement of slabs the doorway stands a block up, on a sill: at the
	 * bed's level its lintel was half a block too low for anyone standing on the slab ("still unwalkable, they
	 * need to raise by one block").
	 */
	private void drawShell(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cropY, int platX,
			int platZ, int eaves, Material frame, Material wall, Material roof, Material light, Material door,
			boolean everySide) {
		me.daddychurchill.CityWorld.Support.SurroundingLots near = new me.daddychurchill.CityWorld.Support.SurroundingLots(
				platmap, platX, platZ);
		// north, south, west, east: where the field ends, and where a road runs past that end
		boolean[] ends = { !near.toNorth(), !near.toSouth(), !near.toWest(), !near.toEast() };
		boolean[] roads = { platmap.isExistingRoad(platX, platZ - 1), platmap.isExistingRoad(platX, platZ + 1),
				platmap.isExistingRoad(platX - 1, platZ), platmap.isExistingRoad(platX + 1, platZ) };
		int x1 = ends[2] ? 1 : 0, x2 = ends[3] ? 14 : 15, z1 = ends[0] ? 1 : 0, z2 = ends[1] ? 14 : 15;
		// the roof: across the rows, eight cells a span
		for (int a = 0; a < 16; a++) {
			int t = a % 8, rise = Math.min(t, 7 - t);
			for (int l = 0; l < 16; l++) {
				int x = directionNorthSouth ? a : l, z = directionNorthSouth ? l : a;
				chunk.setBlock(x, eaves + 1 + rise, z, rise == 0 ? frame : roof);
				if (t == 3 && l % 4 == 2)
					chunk.setBlock(x, eaves + rise, z, light);
			}
		}
		// posts under the valleys, eight apart each way (one that would stand outside a wall stands in it)
		for (int a = 0; a < 16; a += 8)
			for (int l = 0; l < 16; l += 8) {
				int x = Math.max(x1, directionNorthSouth ? a : l), z = Math.max(z1, directionNorthSouth ? l : a);
				chunk.setBlocks(x, cropY, eaves + 1, z, frame);
			}
		// the strip outside a wall, paved as the street's pavement is
		Material paving = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_SIDEWALK, null);
		boolean slab = paving != null && paving.getBlockState()
				.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE);
		int sill = slab ? cropY + 1 : cropY; // where a doorway's floor is
		if (paving != null) {
			for (int x = 0; x < 16; x++)
				for (int z = 0; z < 16; z++)
					if (x < x1 || x > x2 || z < z1 || z > z2) {
						chunk.setBlocks(x, cropY, eaves + 1, z, Material.AIR);
						chunk.setBlock(x, slab ? cropY : cropY - 1, z, paving);
					}
		}
		// the walls, where the field ends
		for (int side = 0; side < 4; side++) {
			if (!ends[side])
				continue;
			boolean alongX = side < 2; // a north or south wall runs along x
			boolean gable = alongX == directionNorthSouth; // it crosses the ridges
			BlockFace out = side == 0 ? BlockFace.NORTH : side == 1 ? BlockFace.SOUTH : side == 2 ? BlockFace.WEST : BlockFace.EAST;
			int from = alongX ? x1 : z1, to = alongX ? x2 : z2;
			for (int i = from; i <= to; i++) {
				int x = alongX ? i : (side == 2 ? x1 : x2), z = alongX ? (side == 0 ? z1 : z2) : i;
				boolean post = i % 4 == 0 || i == from || i == to;
				boolean doorway = (roads[side] || paving != null || everySide) && (i == 7 || i == 8);
				chunk.setBlocks(x, cropY, eaves + 1, z, post ? frame : wall);
				if (!post) {
					chunk.setBlock(x, cropY, z, frame);
					chunk.setBlock(x, eaves, z, frame);
				}
				if (doorway) {
					if (sill > cropY)
						chunk.setBlock(x, cropY, z, frame);
					chunk.setBlocks(x, sill, sill + 2, z, Material.AIR);
					chunk.setBlock(x, sill + 2, z, frame);
					// the pair from the second cell: drawn from the first, the second cell's post went over its leaf
					// (the owner's glasshouse and barn doors "still missing one side", 2026-12-06)
					if (door != null && i == 8)
						chunk.setDoubleDoor(alongX ? x - 1 : x, sill, alongX ? z : z - 1, door, out);
					// a step down inside, of the pavement's own slab
					if (sill > cropY)
						chunk.setBlock(x - out.getModX(), cropY, z - out.getModZ(), paving);
				}
				if (gable) {
					int t = i % 8, rise = Math.min(t, 7 - t);
					if (rise > 0)
						chunk.setBlocks(x, eaves + 1, eaves + 1 + rise, z, wall);
				}
			}
		}
	}

	/**
	 * Whether this field of stacked hay is a barn ({@code cities.lots.barns}, 7.4; owner, 2026-11-28: "can
	 * haystacks become tall mega barns for storing hay, and crates of other crops/seeds/saplings"): the field's own
	 * roll, so its chunks agree. Only in a world made with 7.4, and never in a ruin of nature or under a dune.
	 */
	private boolean isBarn(CityWorldGenerator generator, int cropY) {
		double share = generator.getSettings().cities.lots().barns();
		return cropType == CropType.HAYSTACK && share > 0.0 && generator.buildingKinds
				&& !generator.getSettings().includeDecayedNature
				&& generator.shapeProvider.findAtmosphereMaterialAt(generator, cropY - 1) == Material.AIR
				&& fieldRoll(10, 10000) < share * 10000;
	}

	/** What a barn's barrels hold: what the farms round it grow. */
	@Override
	public String lootTableAt(int x, int y, int z) {
		return barn ? "cityworld:chests/farmworks_output" : super.lootTableAt(x, y, z);
	}

	private boolean barn;

	/**
	 * A barn over this chunk of the field: posts, plank walls and a roof in the greenhouse's two spans, nine to
	 * thirteen high to its eaves, a floor of packed earth, and inside it hay stacked in bays three wide to within
	 * two of the rafters, an aisle between bays and a way across from door to door. One bay in six is barrels of
	 * seeds, saplings and crops in place of hay. Posts, walls and roof are palette parts ({@code farm/barn_*}).
	 */
	private void drawBarn(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cropY, int platX,
			int platZ) {
		barn = true;
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		int key = (int) getConnectedKey();
		Material frame = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_BARN_FRAME, district, key, 0, Material.of("minecraft:stripped_spruce_log"));
		Material wall = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_BARN_WALL, district, key, 0, Material.of("minecraft:spruce_planks"));
		Material roof = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_BARN_ROOF, district, key, 0, Material.of("minecraft:dark_oak_planks"));
		Material light = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_LIGHT, district, key, 0, Material.of("minecraft:shroomlight"));
		Material door = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_GREENHOUSE_DOOR, district, key, 0, null);
		int eaves = cropY + 9 + fieldRoll(11, 5);
		// the floor: packed earth (or the pack's pavement, which the shell lays outside the walls)
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				chunk.setBlock(x, cropY - 1, z, Material.of("minecraft:packed_mud"));
		drawShell(generator, platmap, chunk, cropY, platX, platZ, eaves, frame, wall, roof, light, door, true);
		// a lamp let into the floor where the aisles cross: the lamps under the ridge do not reach down between stacks
		for (int x = 1; x < 15; x += 4)
			for (int z = 1; z < 15; z += 4)
				chunk.setBlock(x, cropY - 1, z, light);
		Material bale = Material.HAY_BLOCK;
		java.util.List<Material> bales = MaterialTags.resolve(MaterialTags.FARM_BALES);
		if (!bales.isEmpty() && fieldRoll(6, 2) == 0)
			bale = bales.get(fieldRoll(7, bales.size()));
		Material barrel = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_BARN_CRATE, district, key, 0, Material.of("minecraft:barrel"));
		for (int x = 2; x < 14; x++)
			for (int z = 2; z < 14; z++) {
				// bays three wide each way with an aisle between, and the way from door to door left clear
				if (x % 4 == 1 || z % 4 == 1 || x == 7 || x == 8 || z == 7 || z == 8)
					continue;
				int bx = chunk.getBlockX(x) >> 2, bz = chunk.getBlockZ(z) >> 2;
				long h = (bx * 0x9E3779B97F4A7C15L) ^ (bz * 0xC2B2AE3D27D4EB4FL) ^ getConnectedKey();
				h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
				h ^= h >>> 32;
				boolean crates = Math.floorMod(h, 6) == 0;
				int most = crates ? 3 : Math.max(3, eaves - cropY - 2);
				int high = crates ? 2 + (int) Math.floorMod(h >>> 8, 2) : 3 + (int) Math.floorMod(h >>> 8, Math.max(1, most - 2));
				// a stack is a little ragged at its top
				if (Math.floorMod((h >>> 16) + x * 31L + z * 17L, 5) == 0)
					high--;
				// a low crate (SupportBlocks.isLowPiece) carries nothing: barrels under it, it on top
				boolean low = crates && SupportBlocks.isLowPiece(barrel);
				for (int y = cropY; y < cropY + high; y++)
					if (chunk.isEmpty(x, y, z))
						chunk.setBlock(x, y, z, !crates ? bale : low && y < cropY + high - 1 ? Material.of("minecraft:barrel") : barrel);
			}
	}

	/** The tilled soil of this field: farmland, or what {@link #fieldSoil} chose. Set as drawing begins. */
	private Material soil = Material.FARMLAND;
	/** Whether the soil is a pack's bed for every field (palette part farm/soil), laid without rows or channels. */
	private boolean packBed;

	/**
	 * A number in {@code [0, range)} that every chunk of this field agrees on — the chunks of a connected field
	 * share one connection key — so a decision about the FIELD (its soil, whether it is a paddy) comes out the
	 * same in all of them. The chunk's own odds would give each chunk of a four-chunk field its own answer.
	 */
	private int fieldRoll(int salt, int range) {
		long h = getConnectedKey() * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return (int) Math.floorMod(h, (long) range);
	}

	/**
	 * Farmland, or for one field in three a soil from {@code #cityworld:farm/soil} (Farmer's Delight's rich soil
	 * farmland). The pool is empty without such a mod, and then nothing is rolled.
	 */
	private Material fieldSoil(CityWorldGenerator generator, PlatMap platmap) {
		// a pack's own bed for every field (palette part farm/soil, 7.4: a hydroponic mat), one pick a field
		Material bed = me.daddychurchill.CityWorld.Support.Palettes.pick(generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.FARM_SOIL,
				me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap), (int) getConnectedKey(), 0, null);
		// ...of crops: a paddock keeps its grass, an orchard its earth and a fallow field its bare ground (owner,
		// 2026-11-30: "fallow ground is just a field of roots ... the paddocks and orchards are using it as soil
		// too now - they can stay on grass")
		packBed = bed != null && lowCrop();
		if (packBed)
			return bed;
		java.util.List<Material> pool = MaterialTags.resolve(MaterialTags.FARM_SOIL);
		if (pool.isEmpty() || fieldRoll(1, 3) != 0)
			return Material.FARMLAND;
		return pool.get(fieldRoll(2, pool.size()));
	}

	/**
	 * The paddy crop this field grows instead of its own, or null. Only where the field would have been watered
	 * anyway — half the sugar-cane fields and one tilled field in five — only with real water (not a dune's sand
	 * or a snowfield's ice), and only when a mod supplies such a crop ({@code #cityworld:farm/paddy}).
	 */
	private Material paddyCrop(CityWorldGenerator generator) {
		if (waterMaterial != Material.WATER || !generator.getSettings().includeAbovegroundFluids)
			return null;
		java.util.List<Material> pool = MaterialTags.resolve(MaterialTags.FARM_PADDY);
		if (pool.isEmpty())
			return null;
		int oneIn;
		switch (cropType) {
		case REED:
			oneIn = 2;
			break;
		case WHEAT:
		case CARROT:
		case POTATO:
		case BEETROOT:
			oneIn = 5;
			break;
		default:
			return null;
		}
		return fieldRoll(3, oneIn) == 0 ? pool.get(fieldRoll(4, pool.size())) : null;
	}

	/**
	 * A flooded field: the ground is taken down one block to mud, and the cells filled with standing water and
	 * a crop that grows in it. Farmer's Delight's rice is the crop this was written for, and the three things it
	 * needs are read off the block rather than named: it IS its own water (no waterlogging to set), it carries
	 * an integer {@code age}, and at full age it holds up a second block — {@code <id>_panicles}, found by name,
	 * with {@code supporting} set on the stem beneath. A paddy crop with none of those is simply stood in the
	 * water at its default state.
	 *
	 * <p>The water sits level with the ground round the field, held in by the field's own one-block border, so
	 * nothing flows. Every fourth row is left open as a channel; a field is ripe (two in three) or freshly
	 * planted as a whole.
	 */
	private void paddyField(SupportBlocks chunk, int cropY, Material crop) {
		net.minecraft.world.level.block.state.BlockState stem = crop.getBlockState();
		net.minecraft.world.level.block.Block block = stem.getBlock();
		var definition = block.getStateDefinition();
		net.minecraft.world.level.block.state.properties.IntegerProperty age = definition
				.getProperty("age") instanceof net.minecraft.world.level.block.state.properties.IntegerProperty p ? p : null;
		net.minecraft.world.level.block.state.properties.BooleanProperty supporting = definition
				.getProperty("supporting") instanceof net.minecraft.world.level.block.state.properties.BooleanProperty p ? p : null;
		var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
		Material head = Material.of(id.getNamespace() + ":" + id.getPath() + "_panicles");
		if (head == Material.AIR || supporting == null)
			head = null;
		int maxAge = age == null ? 0 : age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
		boolean ripe = fieldRoll(5, 3) != 0;

		for (int x = 1; x < 15; x++)
			for (int z = 1; z < 15; z++) {
				chunk.setBlock(x, cropY - 2, z, Material.MUD);
				chunk.clearBlock(x, cropY, z);
				int row = directionNorthSouth ? x : z;
				if (row % 4 == 0 || !chunkOdds.playOdds(Odds.oddsVeryLikely)) {
					chunk.setBlock(x, cropY - 1, z, Material.WATER);
					continue;
				}
				net.minecraft.world.level.block.state.BlockState state = stem;
				boolean grown = ripe && head != null && chunkOdds.playOdds(Odds.oddsVeryLikely);
				if (age != null)
					state = state.setValue(age, grown ? maxAge : chunkOdds.getRandomInt(Math.max(1, maxAge)));
				if (supporting != null)
					state = state.setValue(supporting, grown);
				chunk.setBlockState(x, cropY - 1, z, state);
				if (grown)
					chunk.setBlock(x, cropY, z, head, chunkOdds.getRandomDouble());
			}
	}

	/** Drop a composter (and sometimes a hay bale) on a solid field corner — a little farm workstation.
	 *  Scans a few near-corner cells for solid, dry ground: on a plowed field a fixed corner often lands
	 *  on a water furrow, which we must not sit a composter on. */
	private void placeFarmWorkstation(CityWorldGenerator generator, RealBlocks chunk, int cropY) {
		int[][] candidates = { { 2, 2 }, { 13, 2 }, { 2, 13 }, { 13, 13 }, { 2, 7 }, { 13, 7 }, { 7, 2 }, { 7, 13 } };
		int start = chunkOdds.getRandomInt(candidates.length);
		for (int i = 0; i < candidates.length; i++) {
			int[] c = candidates[(start + i) % candidates.length];
			int x = c[0], z = c[1];
			if (chunk.isEmpty(x, cropY - 1, z) || chunk.isWater(x, cropY - 1, z))
				continue; // needs solid, dry ground under it
			chunk.setBlock(x, cropY, z, Material.COMPOSTER);
			int hz = z < 8 ? z + 1 : z - 1;
			if (chunkOdds.flipCoin() && !chunk.isEmpty(x, cropY - 1, hz) && !chunk.isWater(x, cropY - 1, hz))
				chunk.setBlock(x, cropY, hz, besideComposter());
			// a farmhand to work it
			generator.spawnProvider.spawnWorker(generator, chunk, chunkOdds, x, cropY, z,
					net.minecraft.resources.ResourceLocation.withDefaultNamespace("farmer"));
			return;
		}
	}

	/**
	 * What stands beside the composter: a hay bale, or — when a mod supplies them — a heap of compost or a crate
	 * of produce ({@code #cityworld:farm/compost}, {@code farm/produce}). With both pools empty it is the hay
	 * bale it always was, and no odds are drawn.
	 */
	private Material besideComposter() {
		java.util.List<Material> compost = MaterialTags.resolve(MaterialTags.FARM_COMPOST);
		java.util.List<Material> produce = MaterialTags.resolve(MaterialTags.FARM_PRODUCE);
		if (compost.isEmpty() && produce.isEmpty())
			return Material.HAY_BLOCK;
		int roll = chunkOdds.getRandomInt(3);
		if (roll == 0 && !compost.isEmpty())
			return compost.get(chunkOdds.getRandomInt(compost.size()));
		if (roll == 1 && !produce.isEmpty())
			return produce.get(chunkOdds.getRandomInt(produce.size()));
		return Material.HAY_BLOCK;
	}

	/** A field of stacked hay bales in rows, with walkways between — a harvested field put up for storage. */
	private void haystackField(SupportBlocks chunk, int cropY) {
		// one kind of bale for the whole field: hay, or for half the fields a mod's straw or rice bales
		// (#cityworld:farm/bales; empty without such a mod, and then nothing is rolled)
		Material bale = Material.HAY_BLOCK;
		java.util.List<Material> bales = MaterialTags.resolve(MaterialTags.FARM_BALES);
		if (!bales.isEmpty() && fieldRoll(6, 2) == 0)
			bale = bales.get(fieldRoll(7, bales.size()));
		for (int x = 2; x < 14; x += 2)
			for (int z = 2; z < 14; z++)
				if (chunkOdds.playOdds(Odds.oddsVeryLikely)) {
					int h = 1 + (chunkOdds.playOdds(Odds.oddsUnlikely) ? 1 : 0);
					chunk.setBlocks(x, cropY, cropY + h, z, bale);
				}
	}

	private void plowField(SupportBlocks chunk, int croplevel, Material matRidge, Material matFurrow, int stepCol) {
		// a pack's bed (palette part farm/soil) is the whole of a tilled field: no earth between the rows and no
		// water channels, which a bed that waters its own crops has no use for (owner, 2026-11-28: "no longer need
		// the water channels as the waterlogged roots should support the crops"). Sand, mycelium and soul sand
		// keep their fields: what grows in them grows in nothing else.
		if (packBed && (matRidge == soil || matRidge == Material.FARMLAND || matRidge == Material.COARSE_DIRT)) {
			matRidge = soil;
			matFurrow = soil;
		}

		// do the deed
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x++) {
				if (x % stepCol == 0)
					chunk.setBlocks(x, x + 1, croplevel - 1, croplevel, 1, 15, matFurrow);
				else {
					chunk.setBlocks(x, x + 1, croplevel - 1, croplevel, 1, 15, matRidge);
				}
			}
		} else {
			for (int z = 1; z < 15; z++) {
				if (z % stepCol == 0)
					chunk.setBlocks(1, 15, croplevel - 1, croplevel, z, z + 1, matFurrow);
				else {
					chunk.setBlocks(1, 15, croplevel - 1, croplevel, z, z + 1, matRidge);
				}
			}
		}
	}

	/**
	 * Plants a field from the {@code #cityworld:farm/crops} pool — one crop for the whole field, so it
	 * still reads as a farmed field rather than a patchwork.
	 *
	 * <p>Farm fields used to be a fixed {@code CropType} enum feeding a switch, which meant a mod's
	 * crops could never appear however correctly it tagged them; Farmer's Delight was the case
	 * PORTING.md predicted would need a new seam. Now the pool decides, so barley or cabbages turn up
	 * in a CityWorld field from a datapack alone.
	 *
	 * <p>Falls back to {@code coverageType} — the crop this field would have grown — whenever the pool
	 * is empty or unbound, so a broken datapack costs variety rather than the farm.
	 */
	private void plantPooledField(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			CoverageType coverageType, int stepRow, int stepCol) {
		java.util.List<Material> pool = MaterialTags.resolve(MaterialTags.FARM_CROPS);
		if (pool.isEmpty()) {
			plantField(generator, chunk, croplevel, coverageType, stepRow, stepCol);
			return;
		}
		// One draw for the whole field. Sorted resolution plus the chunk's own Odds keeps it
		// seed-deterministic, so the same seed grows the same field.
		Material crop = pool.get(chunkOdds.getRandomInt(pool.size()));
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepCol)
				for (int z = 1; z < 15; z += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						setGrownCrop(chunk, x, croplevel, z, crop);
		} else {
			for (int z = 1; z < 15; z += stepCol)
				for (int x = 1; x < 15; x += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						setGrownCrop(chunk, x, croplevel, z, crop);
		}
	}

	/**
	 * Places a crop at a random growth stage, so a field reads as farmed rather than just sown.
	 *
	 * <p>Uses the existing scaled-level setter, which finds whichever integer property the block
	 * actually carries — so a modded crop whose maximum differs from wheat's (beetroot stops at 3) ages
	 * correctly without being special-cased anywhere.
	 */
	private void setGrownCrop(SupportBlocks chunk, int x, int y, int z, Material crop) {
		chunk.setBlockIfNot(x, y - 1, z, soil);
		placePlant(chunk, x, y, z, crop, true);
	}

	/**
	 * Places one plant, whether it is one block tall or two.
	 *
	 * <p><b>Two-block plants are why this exists.</b> BoP's {@code barley} is a farm crop to look at but
	 * a {@code half=lower}/{@code half=upper} pair to place, like tall grass rather than like wheat.
	 * Setting a single block would leave a lower half with no top — a broken stub that vanilla removes
	 * the moment anything updates it. Checking the state for the property handles it for <em>any</em>
	 * modded plant, which matters because the whole point of a tag-driven pool is that we never saw the
	 * blocks in it.
	 *
	 * <p>Growth stages only apply to the single-block kind: a levelled setter would find {@code half}
	 * is an enum, not an integer, and quietly do nothing. Farmland underneath is still right for both —
	 * {@code BushBlock} accepts farmland as ground, so a tall crop stands in a tilled field happily.
	 */
	private void placePlant(SupportBlocks chunk, int x, int y, int z, Material plant, boolean levelled) {
		var state = plant.getBlockState();
		if (state != null && state.hasProperty(
				net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF))
			chunk.setTallBlock(x, y, z, plant);
		else if (levelled)
			chunk.setBlock(x, y, z, plant, chunkOdds.getRandomDouble());
		else
			chunk.setBlock(x, y, z, plant);
	}

	/**
	 * A flower field drawn from {@code #cityworld:farm/flowers}, so a biome mod's flowers grow here too.
	 *
	 * <p><b>Drawn per block, not per field</b> — the opposite of {@link #plantPooledField}. A wheat field
	 * is one crop in rows because that is what a farmed field looks like; a flower field that picked a
	 * single species would read as a monoculture where the hand-written {@code CoverageSets} it replaces
	 * gave a mixed meadow.
	 *
	 * <p>Flowers sit on the surface rather than on tilled earth, so unlike the crop path this lays no
	 * farmland — {@code generateSurface} has already made the ground.
	 */
	private void plantPooledFlowers(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			CoverageSets coverageSet, int stepRow, int stepCol) {
		java.util.List<Material> pool = MaterialTags.resolve(MaterialTags.FARM_FLOWERS);
		if (pool.isEmpty()) {
			plantField(generator, chunk, croplevel, coverageSet, stepRow, stepCol);
			return;
		}
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepCol)
				for (int z = 1; z < 15; z += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						plantMixed(generator, chunk, x, croplevel, z, pool, coverageSet);
		} else {
			for (int z = 1; z < 15; z += stepCol)
				for (int x = 1; x < 15; x += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						plantMixed(generator, chunk, x, croplevel, z, pool, coverageSet);
		}
	}

	/**
	 * A field of ONE flower species, drawn from a tag — the single-species counterpart to
	 * {@link #plantPooledFlowers}.
	 *
	 * <p>These crop types (a poppy field, a tulip field) each planted one hardcoded vanilla flower, so
	 * a biome mod's flowers could never appear in them however well tagged. Keeping one species per
	 * field preserves what they are — a field of tulips reads differently from a meadow — while letting
	 * the species be a mod's. The enum entries still decide how often a flower field appears at all;
	 * only the flower it grows is now open.
	 *
	 * <p>The fallback keeps the exact vanilla flower if the tag is empty, so a stripped-down pack loses
	 * the variety rather than the field.
	 */
	private void plantOneSpecies(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			CoverageType fallback, net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag,
			int stepRow, int stepCol) {
		java.util.List<Material> pool = MaterialTags.resolve(tag);
		if (pool.isEmpty()) {
			plantField(generator, chunk, croplevel, fallback, stepRow, stepCol);
			return;
		}
		Material species = pool.get(chunkOdds.getRandomInt(pool.size()));
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepCol)
				for (int z = 1; z < 15; z += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						plantOrFallBack(generator, chunk, x, croplevel, z, species, fallback);
		} else {
			for (int z = 1; z < 15; z += stepCol)
				for (int x = 1; x < 15; x += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						plantOrFallBack(generator, chunk, x, croplevel, z, species, fallback);
		}
	}

	/**
	 * Plants the drawn species where it can actually live, and the hardcoded vanilla flower where it
	 * cannot.
	 *
	 * <p><b>Without this a whole field comes out bare, which is how this was found.</b> The old
	 * hardcoded path guarded every placement on the ground below being grass/dirt/coarse dirt/farmland;
	 * drawing from a pool dropped that guard, and unlike the crop path — which lays farmland first —
	 * flower fields plant straight onto whatever the surface is. Because the species is drawn <em>once
	 * per field</em>, one plant that cannot stand there empties the entire field rather than thinning
	 * it, which is exactly what "the fields of tulips and poppies have gone" looked like.
	 *
	 * <p>Asking {@code canSurvive} rather than re-listing valid ground also handles the flowers we
	 * inherit but never chose: a mod's tag can hand us an End or Nether bloom that wants end stone or
	 * netherrack, and it simply declines the spot instead of vanishing after placement.
	 */
	private void plantOrFallBack(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z,
			Material species, CoverageType fallback) {
		if (canGrowHere(chunk, x, y, z, species))
			placePlant(chunk, x, y, z, species, false);
		else
			// generateCoverage carries its own ground guard, so this is safe on stone, water or a path.
			generator.coverProvider.generateCoverage(generator, chunk, x, y, z, fallback);
	}

	/** Whether this plant can stand at this spot, asked of the block itself rather than guessed. */
	private boolean canGrowHere(SupportBlocks chunk, int x, int y, int z, Material plant) {
		var state = plant.getBlockState();
		if (state == null)
			return false;
		return state.canSurvive(chunk.getWorld(), chunk.getActualBlock(x, y, z).getPos());
	}

	/** One block of a mixed meadow: a drawn flower if it can live here, else the vanilla set's own. */
	private void plantMixed(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z,
			java.util.List<Material> pool, CoverageSets coverageSet) {
		Material flower = pool.get(chunkOdds.getRandomInt(pool.size()));
		if (canGrowHere(chunk, x, y, z, flower))
			placePlant(chunk, x, y, z, flower, false);
		else
			generator.coverProvider.generateCoverage(generator, chunk, x, y, z, coverageSet);
	}

	/** The crop this field grows — for the self-test's census of how many farms are bare. */
	public CropType getCropType() {
		return cropType;
	}

	private void plantField(CityWorldGenerator generator, SupportBlocks chunk, int croplevel, CoverageType coverageType,
			int stepRow, int stepCol) {

		// do the deed
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepCol) {
				for (int z = 1; z < 15; z += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						generator.coverProvider.generateCoverage(generator, chunk, x, croplevel, z, coverageType);
			}
		} else {
			for (int z = 1; z < 15; z += stepCol) {
				for (int x = 1; x < 15; x += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop))
						generator.coverProvider.generateCoverage(generator, chunk, x, croplevel, z, coverageType);
			}
		}
	}

	private void plantField(CityWorldGenerator generator, SupportBlocks chunk, int croplevel, CoverageSets coverageSet,
			int stepRow, int stepCol) {

		// do the deed
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepCol) {
				for (int z = 1; z < 15; z += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop)) {
//						if (!chunk.isEmpty(x, croplevel, z))
//							chunk.setBlock(x, croplevel + 5, z, Material.DIAMOND_BLOCK);
						generator.coverProvider.generateCoverage(generator, chunk, x, croplevel, z, coverageSet);
					}
			}
		} else {
			for (int z = 1; z < 15; z += stepCol) {
				for (int x = 1; x < 15; x += stepRow)
					if (chunkOdds.playOdds(oddsOfCrop)) {
//						if (!chunk.isEmpty(x, croplevel, z))
//							chunk.setBlock(x, croplevel + 5, z, Material.DIAMOND_BLOCK);
						generator.coverProvider.generateCoverage(generator, chunk, x, croplevel, z, coverageSet);
					}
			}
		}
	}

	private void plantSaplings(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			CoverageType coverageType) {
		plantSaplingsRow(generator, chunk, 3, croplevel, 2, coverageType);
		plantSaplingsRow(generator, chunk, 6, croplevel, 4, coverageType);
		plantSaplingsRow(generator, chunk, 9, croplevel, 2, coverageType);
		plantSaplingsRow(generator, chunk, 12, croplevel, 4, coverageType);
	}

	private void plantSaplingsRow(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z,
			CoverageType coverageType) {
		for (int i = 0; i < 4; i++)
			generator.coverProvider.generateCoverage(generator, chunk, x, y, z + i * 3, coverageType);
	}

	/**
	 * The fruit-orchard pools: one configured-feature tag per climate, {@code #cityworld:orchard/<climate>}.
	 *
	 * <p>A farm's orchard used to be six hand-drawn vanilla trees and nothing a tree mod added could ever
	 * grow there. Pam's HarvestCraft 2 Trees ships fifty fruit trees as ordinary {@code minecraft:tree}
	 * configured features (its own foliage placer hangs the fruit), so the pool is the feature registry,
	 * split by climate the way the MODERN crop palettes already are: apples and walnuts for a temperate
	 * farm, olives and dates for a savanna one, bananas and mangoes in the jungle. Vanilla's cherry is in
	 * the temperate pool too, so orchards gain something on every version, mod or no mod.
	 */
	private static final net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>>
			ORCHARD_TEMPERATE = orchardTag("temperate"), ORCHARD_COLD = orchardTag("cold"),
			ORCHARD_DRY = orchardTag("dry"), ORCHARD_TROPICAL = orchardTag("tropical");

	/** The fruit-tree pool an orchard of this crop type draws from, or {@code null} for anything else. */
	public static net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>> orchardPoolFor(
			CropType cropType) {
		return switch (cropType) {
		case OAK_TREE, BIRCH_TREE -> ORCHARD_TEMPERATE;
		case PINE_TREE -> ORCHARD_COLD;
		case ACACIA_TREE -> ORCHARD_DRY;
		case JUNGLE_TREE, SWAMP_TREE -> ORCHARD_TROPICAL;
		default -> null;
		};
	}

	private static net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>> orchardTag(
			String climate) {
		return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
				net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld", "orchard/" + climate));
	}

	/**
	 * Plants the orchard grid from a fruit-tree pool, one species for the whole orchard; false when the
	 * pool is empty here, when the roll kept the classic hand-drawn orchard, or when the ground refused
	 * the first tree -- the caller then draws the classic orchard instead, so a farm is never bare.
	 *
	 * <p>Two orchards in three go to the pool when it has anything: the vanilla oak and birch orchards
	 * keep a third so a farmed landscape still reads as mixed rather than as a fruit plantation. The
	 * roll is only made when the pool is non-empty, so a world without any tagged tree generates block
	 * for block as it did before this existed.
	 *
	 * <p>Grown through the feature's own {@code place} on the live level, the way the Nether grows its
	 * huge fungi -- a modded tree's trunk placer, foliage placer and decorators all run as the mod
	 * wrote them, which is the only way its fruit ends up on it.
	 */
	private boolean plantFruitOrchard(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>> pool) {
		if (!(chunk instanceof RealBlocks real)
				|| !(real.getServerLevel() instanceof net.minecraft.world.level.WorldGenLevel level))
			return false;
		var trees = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE)
				.get(pool);
		if (trees.isEmpty() || trees.get().size() == 0)
			return false;
		if (chunkOdds.getRandomInt(3) == 0)
			return false;
		var pick = trees.get().get(chunkOdds.getRandomInt(trees.get().size()));
		var worldGenerator = level.getLevel().getChunkSource().getGenerator();
		// Cobblemon's apricorn tree will not place in a generating chunk outside its own biome tags, and rolls
		// its config chance even inside them: CityWorld draws that one itself (Support/ApricornTree)
		net.minecraft.world.level.block.state.BlockState apricorn = me.daddychurchill.CityWorld.Support.ApricornTree
				.fruitFor(pick, chunkOdds);
		int planted = 0;
		for (int x : new int[] { 2, 7, 12 })
			for (int z : new int[] { 2, 7, 12 }) {
				if (!chunkOdds.playOdds(oddsOfCrop))
					continue;
				net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(
						me.daddychurchill.CityWorld.Support.AbstractBlocks.getBlockX(chunk.sectionX, x), croplevel,
						me.daddychurchill.CityWorld.Support.AbstractBlocks.getBlockZ(chunk.sectionZ, z));
				boolean grew = apricorn != null ? me.daddychurchill.CityWorld.Support.ApricornTree.plant(chunk, chunkOdds, x,
						croplevel, z, apricorn)
						: pick.value().place(level, worldGenerator,
								net.minecraft.util.RandomSource.create(chunkOdds.getRandomLong()), pos);
				if (grew)
					planted++;
				else if (planted == 0)
					return false;
			}
		return true;
	}

	/**
	 * A cocoa plantation (Ed's "Cocoa farm?" TODO, 2014): a grid of short jungle trees, each a four- or five-log
	 * trunk under a small leaf crown, with pods of mixed ripeness on the bare trunk below it. Cocoa grows only on
	 * a jungle log, and a pod's facing points AT the log it hangs from.
	 */
	private void plantCocoa(SupportBlocks chunk, int croplevel) {
		BlockFace[] sides = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST };
		for (int x : new int[] { 3, 7, 11 })
			for (int z : new int[] { 3, 7, 11 }) {
				if (!chunkOdds.playOdds(oddsOfCrop) || !chunk.isEmpty(x, croplevel, z))
					continue;
				int top = croplevel + 3 + chunkOdds.getRandomInt(2);
				chunk.setBlocks(x, croplevel, top + 1, z, Material.JUNGLE_LOG);
				// the crown: a 5x5 less its corners at the top of the trunk, a 3x3 above, then a single leaf
				for (int dx = -2; dx <= 2; dx++)
					for (int dz = -2; dz <= 2; dz++) {
						if (Math.abs(dx) == 2 && Math.abs(dz) == 2)
							continue;
						if (chunk.isEmpty(x + dx, top, z + dz))
							chunk.setLeaf(x + dx, top, z + dz, Material.JUNGLE_LEAVES, false);
						if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1)
							chunk.setLeaf(x + dx, top + 1, z + dz, Material.JUNGLE_LEAVES, false);
					}
				chunk.setLeaf(x, top + 2, z, Material.JUNGLE_LEAVES, false);
				// pods on the trunk below the crown, facing back at it
				for (int y = croplevel + 1; y < top; y++)
					for (BlockFace side : sides) {
						int px = x + side.getModX(), pz = z + side.getModZ();
						if (chunkOdds.playOdds(Odds.oddsSomewhatLikely) && chunk.isEmpty(px, y, pz))
							chunk.setBlockState(px, y, pz, net.minecraft.world.level.block.Blocks.COCOA.defaultBlockState()
									.setValue(net.minecraft.world.level.block.CocoaBlock.FACING, side.getOppositeFace().toDirection())
									.setValue(net.minecraft.world.level.block.CocoaBlock.AGE, Math.min(2, chunkOdds.getRandomInt(4))));
					}
			}
	}

	private void plantTrees(CityWorldGenerator generator, SupportBlocks chunk, int croplevel,
			CoverageSets coverageSet) {
		plantTreesRow(generator, chunk, 2, croplevel, 2, coverageSet);
		plantTreesRow(generator, chunk, 7, croplevel, 3, coverageSet);
		plantTreesRow(generator, chunk, 12, croplevel, 2, coverageSet);
	}

	private void plantTreesRow(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z,
			CoverageSets coverageSet) {
		for (int i = 0; i < 3; i++)
			generator.coverProvider.generateCoverage(generator, chunk, x, y, z + i * 5, coverageSet);
	}

	private static final int stepVineRowDelta = 2;

	private void buildVineyard(SupportBlocks chunk, int cropLevel) {
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepVineRowDelta) {
				chunk.setBlocks(x, cropLevel, cropLevel + 3, 1, poleMaterial);
				chunk.setBlock(x, cropLevel + 3, 1, poleMaterial, BlockFace.SOUTH);
				chunk.setBlocks(x, cropLevel, cropLevel + 3, 14, poleMaterial);
				chunk.setBlock(x, cropLevel + 3, 14, poleMaterial, BlockFace.NORTH);
				chunk.setBlocks(x, x + 1, cropLevel + 3, cropLevel + 4, 2, 14, trellisMaterial);
//				chunk.setBlocks(x, cropLevel, cropLevel + 3, 1, poleMaterial);
//				chunk.setBlock(x, cropLevel + 3, 1, trellisMaterial);
//				chunk.setBlocks(x, cropLevel, cropLevel + 3, 14, poleMaterial);
//				chunk.setBlock(x, cropLevel + 3, 14, trellisMaterial);
//				chunk.setSlabs(x, x + 1, cropLevel + 3, cropLevel + 4, 2, 14, trellisSpecies, true);
			}
		} else {
			for (int z = 1; z < 15; z += stepVineRowDelta) {
				chunk.setBlocks(1, cropLevel, cropLevel + 3, z, poleMaterial);
				chunk.setBlock(1, cropLevel + 3, z, poleMaterial, BlockFace.EAST);
				chunk.setBlocks(14, cropLevel, cropLevel + 3, z, poleMaterial);
				chunk.setBlock(14, cropLevel + 3, z, poleMaterial, BlockFace.WEST);
				chunk.setBlocks(2, 14, cropLevel + 3, cropLevel + 4, z, z + 1, trellisMaterial);
//				chunk.setBlocks(1, cropLevel, cropLevel + 3, z, poleMaterial);
//				chunk.setBlock(1, cropLevel + 3, z, trellisMaterial);
//				chunk.setBlocks(14, cropLevel, cropLevel + 3, z, poleMaterial);
//				chunk.setBlock(14, cropLevel + 3, z, trellisMaterial);
//				chunk.setSlabs(2, 14, cropLevel + 3, cropLevel + 4, z, z + 1, trellisSpecies, true);
			}
		}
	}

	private void plantVineyard(SupportBlocks chunk, int cropLevel, Material matCrop) {
		if (directionNorthSouth) {
			for (int x = 1; x < 15; x += stepVineRowDelta) {
				if (chunkOdds.playOdds(oddsOfCrop)) {
					for (int z = 2; z < 14; z++) {
						chunk.setVines(x - 1, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z,
								BlockFace.EAST);
						chunk.setVines(x + 1, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z,
								BlockFace.WEST);
//						chunk.setWool(x - 1, x, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z, z + 1, DyeColor.BLACK);
//						chunk.setWool(x + 1, x + 2, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z, z + 1, DyeColor.BLUE);
					}
				}
			}
		} else {
			for (int z = 1; z < 15; z += stepVineRowDelta) {
				if (chunkOdds.playOdds(oddsOfCrop)) {
					for (int x = 2; x < 14; x++) {
						chunk.setVines(x, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z - 1,
								BlockFace.SOUTH);
						chunk.setVines(x, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z + 1,
								BlockFace.NORTH);
//						chunk.setWool(x, x + 1, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z - 1, z, DyeColor.RED);
//						chunk.setWool(x, x + 1, cropLevel + 1 + chunkOdds.getRandomInt(3), cropLevel + 4, z + 1, z + 2, DyeColor.GREEN);
					}
				}
			}
		}
	}

	private final static CropType[] normalCrops = { CropType.FALLOW, CropType.TRELLIS, CropType.VINES, CropType.GRASS,
			CropType.FERN, CropType.CACTUS, CropType.REED, CropType.DANDELION, CropType.DEAD_BUSH, CropType.POPPY,
			CropType.BLUE_ORCHID, CropType.ALLIUM, CropType.AZURE_BLUET, CropType.OXEYE_DAISY, CropType.RED_TULIP,
			CropType.ORANGE_TULIP, CropType.WHITE_TULIP, CropType.PINK_TULIP, CropType.SUNFLOWER, CropType.LILAC,
			CropType.TALL_GRASS, CropType.TALL_FERN, CropType.ROSE_BUSH, CropType.PEONY, CropType.EMERALD_GREEN,
			CropType.OAK_SAPLING, CropType.DARK_OAK_SAPLING, CropType.BIRCH_SAPLING, CropType.ACACIA_SAPLING,
			CropType.JUNGLE_SAPLING, CropType.OAK_TREE, CropType.PINE_TREE, CropType.BIRCH_TREE, CropType.JUNGLE_TREE,
			CropType.SWAMP_TREE, CropType.ACACIA_TREE, CropType.WHEAT, CropType.CARROT, CropType.POTATO,
			CropType.BEETROOT, CropType.MELON, CropType.PUMPKIN, CropType.SHORT_FLOWERS, CropType.TALL_FLOWERS,
			CropType.ALL_FLOWERS, CropType.SHORT_PLANTS, CropType.TALL_PLANTS, CropType.EDIBLE_PLANTS, CropType.PADDOCK,
			CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK,
			CropType.PADDOCK, CropType.HAYSTACK, CropType.HAYSTACK, CropType.HOTAIR_BALLOON, CropType.COCOA };

	protected CropType setNormalCrop() {
		CropType result = pickACrop(normalCrops);
		if (result == CropType.CACTUS) // make cactus less frequent
			result = pickACrop(normalCrops);
		return result;
	}

	// MODERN biome-climate crop palettes — each favours crops/plants/trees that fit the surrounding
	// biome (see ClimateZone). Water-hungry crops still fall back to fallow if aboveground fluids are off.
	// ⚠ These pools are WEIGHTED BY REPETITION — an entry listed twice is twice as likely.
	//
	// The owner's intended ordering, by share of farm lots:
	//     tilled > animals > ground crops > trees > flowers > grass/ferns > fallow
	//
	// The even split that came before put tilled crops — the thing a farm is FOR — at 11.5%, below
	// trees, flowers and ground crops, while fallow and ferns took ground that reads as empty from the
	// air. Verified with the self-test's farm census (farm.crops), not by eye.
	//
	// Collapsing the four tulips into fewer entries costs no variety any more: a flower field draws its
	// species from #cityworld:farm/flowers at generation time, so one RED_TULIP entry can grow any of
	// the 40 flowers in the pool. The enum now sets how OFTEN a flower field appears, not which flower.

	// cold — root-crop country: potatoes and beets, spruce, hardy flowers
	private final static CropType[] modernColdCrops = { CropType.POTATO, CropType.POTATO, CropType.BEETROOT,
			CropType.BEETROOT, CropType.WHEAT, CropType.WHEAT, CropType.CARROT,
			CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.HAYSTACK, CropType.HAYSTACK,
			CropType.PUMPKIN, CropType.PUMPKIN,
			CropType.PINE_TREE, CropType.PINE_TREE, CropType.OAK_SAPLING,
			CropType.ALLIUM, CropType.OXEYE_DAISY,
			CropType.FERN,
			CropType.FALLOW };

	// temperate — the classic mixed farm: tilled fields, pasture, an orchard, a meadow
	private final static CropType[] modernTemperateCrops = { CropType.WHEAT, CropType.WHEAT, CropType.WHEAT,
			CropType.CARROT, CropType.CARROT, CropType.CARROT, CropType.POTATO, CropType.POTATO,
			CropType.BEETROOT, CropType.BEETROOT,
			CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK,
			CropType.HAYSTACK, CropType.HAYSTACK,
			CropType.MELON, CropType.MELON, CropType.MELON, CropType.PUMPKIN, CropType.PUMPKIN,
			CropType.OAK_TREE, CropType.BIRCH_TREE, CropType.OAK_SAPLING, CropType.BIRCH_SAPLING,
			CropType.POPPY, CropType.RED_TULIP, CropType.SHORT_FLOWERS, CropType.ALL_FLOWERS,
			CropType.GRASS, CropType.TALL_GRASS,
			CropType.FALLOW };

	// warm + dry — savanna: wheat and pasture, acacia, hardy grasses
	private final static CropType[] modernSavannaCrops = { CropType.WHEAT, CropType.WHEAT, CropType.WHEAT,
			CropType.CARROT, CropType.BEETROOT,
			CropType.PADDOCK, CropType.PADDOCK, CropType.PADDOCK, CropType.HAYSTACK,
			CropType.MELON, CropType.MELON, CropType.REED,
			CropType.ACACIA_TREE, CropType.ACACIA_SAPLING,
			CropType.SUNFLOWER,
			CropType.GRASS, CropType.DEAD_BUSH,
			CropType.FALLOW };

	// warm/hot + wet — swamp/jungle: paddy-ish plots, melons, cane, jungle trees
	private final static CropType[] modernJungleCrops = { CropType.CARROT, CropType.CARROT, CropType.POTATO,
			CropType.BEETROOT, CropType.WHEAT,
			CropType.PADDOCK, CropType.PADDOCK, CropType.HAYSTACK,
			CropType.MELON, CropType.PUMPKIN, CropType.REED,
			CropType.JUNGLE_TREE, CropType.JUNGLE_SAPLING, CropType.SWAMP_TREE, CropType.COCOA, CropType.COCOA,
			CropType.BLUE_ORCHID, CropType.ALL_FLOWERS,
			CropType.FERN, CropType.EDIBLE_PLANTS };

	// hot + dry — desert/badlands: irrigated plots exist, but cactus and cane hold the ground
	private final static CropType[] modernDesertCrops = { CropType.WHEAT, CropType.CARROT, CropType.BEETROOT,
			CropType.PADDOCK, CropType.PADDOCK, CropType.HAYSTACK,
			CropType.CACTUS, CropType.CACTUS, CropType.REED, CropType.MELON, CropType.PUMPKIN,
			CropType.ACACIA_TREE,
			CropType.SHORT_FLOWERS,
			CropType.DEAD_BUSH,
			CropType.FALLOW };

	protected CropType setModernCrop(ClimateZone zone) {
		CropType[] pool;
		switch (zone.temp) {
		case COLD:
			pool = modernColdCrops;
			break;
		case TEMPERATE:
			pool = modernTemperateCrops;
			break;
		case WARM:
			pool = zone.wet() ? modernJungleCrops : modernSavannaCrops;
			break;
		case HOT:
		default:
			pool = zone.wet() ? modernJungleCrops : modernDesertCrops;
			break;
		}
		return pickACrop(pool);
	}

	private final static CropType[] decayCrops = { CropType.FALLOW, CropType.TRELLIS, CropType.DEAD_BUSH,
			CropType.BROWN_MUSHROOM, CropType.RED_MUSHROOM, CropType.DECAY_PLANTS, CropType.PADDOCK };

	protected CropType setDecayedNormalCrop() {
		return pickACrop(decayCrops);
	}

	private final static CropType[] netherCrops = { CropType.FALLOW, CropType.TRELLIS, CropType.DEAD_BUSH,
			CropType.BROWN_MUSHROOM, CropType.RED_MUSHROOM, CropType.NETHERWART, CropType.NETHER_PLANTS,
			CropType.PADDOCK };

	/**
	 * Not on a farm whose beds are soul sand (nether wart, Nether growth). The biome-ground pass counts soul sand as
	 * the Nether's natural ground: it laid the biome's own ground over the beds and cleared the wart off them, so no
	 * wart bed or Nether growth field in the Nether ever had a plant on it, and only the mushroom beds (mycelium is
	 * not on its list) survived (measured 2026-12-13: a wart bed's cell written wart, then cleared by
	 * {@code PlatLot.clearVegetation} from {@code applyBiomeGround}).
	 */
	@Override
	protected boolean wantsBiomeGround() {
		return cropType != CropType.NETHERWART && cropType != CropType.NETHER_PLANTS;
	}

	protected CropType setNetherCrop() {
		CropType crop = pickACrop(netherCrops);
		// No mushroom beds in the Nether (GitHub issue #15): an enderman holds a mushroom it picks up, a carrying
		// enderman never despawns and is not counted against the mob cap, and one picks up again within seconds of
		// putting down (vanilla tries to pick up about every ten ticks, to put down about once in a thousand). A
		// warped forest spawns nothing but endermen, so beside a bed of mushrooms they piled up without end. Nether
		// wart is not holdable. Remapped after the draw, so every other farm's dice fall as they did.
		return crop == CropType.BROWN_MUSHROOM || crop == CropType.RED_MUSHROOM ? CropType.NETHERWART : crop;
	}

	protected CropType setDecayedNetherCrop() {
		if (chunkOdds.flipCoin())
			return CropType.FALLOW;
		else
			return setNetherCrop();
	}

	private CropType pickACrop(CropType... types) {
		return types[chunkOdds.getRandomInt(types.length)];
	}
}
