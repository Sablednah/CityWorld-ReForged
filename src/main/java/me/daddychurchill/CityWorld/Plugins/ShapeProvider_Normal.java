package me.daddychurchill.CityWorld.Plugins;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.ConstructionContext;
import me.daddychurchill.CityWorld.Context.FarmContext;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Context.HighriseContext;
import me.daddychurchill.CityWorld.Context.IndustrialContext;
import me.daddychurchill.CityWorld.Context.LowriseContext;
import me.daddychurchill.CityWorld.Context.MidriseContext;
import me.daddychurchill.CityWorld.Context.MunicipalContext;
import me.daddychurchill.CityWorld.Context.NatureContext;
import me.daddychurchill.CityWorld.Context.NeighborhoodContext;
import me.daddychurchill.CityWorld.Context.OutlandContext;
import me.daddychurchill.CityWorld.Context.ParkContext;
import me.daddychurchill.CityWorld.Context.RoadContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.Biome;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator;
import me.daddychurchill.CityWorld.worldgen.RiverNetwork;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.Support.AbstractYs.HeightState;
import me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator;

public class ShapeProvider_Normal extends ShapeProvider {

	private static final Logger LOGGER = LogUtils.getLogger();

	DataContext parkContext;
	DataContext highriseContext;
	DataContext constructionContext;
	DataContext midriseContext;
	/** A shopping district (7.4): never dealt by this shaper's own rule, only by cities.districtMix. */
	DataContext shoppingContext;
	DataContext lowriseContext;
	DataContext neighborhoodContext;

	DataContext municipalContext;
	DataContext farmContext;

	DataContext industrialContext;
	DataContext outlandContext;

	private final SimplexOctaveGenerator landShape1;
	private final SimplexOctaveGenerator landShape2;
	private final SimplexOctaveGenerator seaShape;
	private final SimplexOctaveGenerator noiseShape;
	private final SimplexOctaveGenerator featureShape;
	private final SimplexNoiseGenerator caveShape;
	private final SimplexNoiseGenerator wormShapeA;
	private final SimplexNoiseGenerator wormShapeB;
	private final SimplexNoiseGenerator cheeseShape;
	private final SimplexNoiseGenerator cavernRegionShape;
	private final SimplexNoiseGenerator cavernShape;
	private final SimplexNoiseGenerator cavernTextureShape;
	private final SimplexNoiseGenerator lavaShape;
	private final SimplexNoiseGenerator mineShape;
	private final SimplexNoiseGenerator mineRegionShape;

	final int height;
	final int seaLevel;
	private final int landRange;
	private final int seaRange;
	/** How far the sea bed is raised (settings cities.oceans.seas under 1, 7.4): the shallows become land. */
	private final double seaLift;
	int constructMin;
	int constructRange;

	private final static int landFlattening = 32;
	private final static int seaFlattening = 4;
	private final static int landFactor1to2 = 3;
	final static int noiseVerticalScale = 3;
	private final static int featureVerticalScale = 10;
	private final static int fudgeVerticalScale = noiseVerticalScale * landFactor1to2
			+ featureVerticalScale * landFactor1to2;

	private final static double landFrequency1 = 1.50;
	private final static double landAmplitude1 = 20.0;
	private final static double landHorizontalScale1 = 1.0 / 2048.0;
	private final static double landFrequency2 = 1.0;
	private final static double landAmplitude2 = landAmplitude1 / landFactor1to2;
	private final static double landHorizontalScale2 = landHorizontalScale1 * landFactor1to2;

	private final static double seaFrequency = 1.00;
	private final static double seaAmplitude = 2.00;
	private final static double seaHorizontalScale = 1.0 / 384.0;

	private final static double noiseFrequency = 1.50;
	private final static double noiseAmplitude = 0.70;
	private final static double noiseHorizontalScale = 1.0 / 32.0;

	private final static double featureFrequency = 1.50;
	private final static double featureAmplitude = 0.75;
	private final static double featureHorizontalScale = 1.0 / 64.0;

	private final static double caveScale = 1.0 / 64.0;
	private final static double caveScaleY = caveScale * 2;
	private final static double caveThreshold = 0.75; // smaller the number the more larger the caves will be

	// Winding "noodle" caves (MODERN): carve where TWO noise iso-surfaces cross (|a| < eps AND |b| < eps).
	// The intersection of two surfaces is a 1-D curve, so this traces thin wandering, branching tunnels
	// instead of the single-field blobs. A rare low-frequency "cheese" field opens the odd big cavern.
	private final static double wormScale = 1.0 / 112.0; // horizontal frequency -> tunnel count/spacing
	private final static double wormScaleY = 1.0 / 88.0; // higher than wormScale -> keeps height in check as eps widens
	private final static double wormEps = 0.095; // tunnel thickness -> wider (walkable); wormScaleY offsets the height
	private final static double cheeseScale = 1.0 / 88.0; // frequency -> cavern spacing
	private final static double cheeseScaleY = cheeseScale * 2;
	private final static double cheeseThreshold = 0.865; // lower -> bigger caverns (spacing kept via the scale)

	// The Nether carves the SAME noise fields a size up — "same noodles and holes, just chunkier" (owner,
	// 2026-09-16). Only the iso-levels move: widening the threshold grows the caves that are ALREADY there,
	// in place. Deliberately NOT touching wormScale/wormScaleY/cheeseScale — a frequency change resamples the
	// noise and MOVES the tunnels rather than fattening them, which would be different caves, not bigger ones.
	// Height still grows with the epsilon, just less than width, because the Y frequency stays doubled.
	// This also clears a bar BoP sets: large_rose_quartz needs a cave roughly 9-21 blocks tall
	// (max_column_radius_to_cave_height_ratio 0.33 against column_radius 3-7), which our thin tunnels rarely
	// offered — hence rose quartz clusters everywhere and no pillars.
	// <b>The Y scales are the amplifier.</b> Changing a HORIZONTAL scale resamples the field and moves the
	// caves; changing only the Y scale rescales one axis, so the pattern at any given (x, z) is the same one
	// stretched vertically — same tunnels and caverns, same footprints, taller. That distinction is what lets
	// the Nether be "very cavernous" (owner, 2026-09-16) while staying the same world.
	//
	// It is also the whole reason rose quartz pillars never appear: cheeseScaleY samples Y at DOUBLE the
	// horizontal frequency, squashing every cavern to about half height, and wormScaleY does the same to
	// tunnels ("keeps height in check", above). Wide and flat is exactly the shape large_rose_quartz cannot
	// use — it needs 9-21 blocks of headroom (max_column_radius_to_cave_height_ratio 0.33, column_radius 3-7).
	private final static double netherWormEps = 0.150; // vs 0.095 — fatter tunnels on the same curve
	private final static double netherWormScaleY = 1.0 / 140.0; // vs 1/88 — stretched taller, same plan
	private final static double netherCheeseThreshold = 0.830; // vs 0.865 — bigger caverns, same places
	private final static double netherCheeseScaleY = cheeseScale * 0.9; // vs x2 — over twice the headroom
	private final static double netherCaveThreshold = 0.68; // vs 0.75 — bigger blobs (classic path)

	// MODERN lava: scattered but FLAT-topped lava lakes instead of a flat sea (or 3D blobs). A 2D region
	// field (no Y term, so a column is all-lava or all-not below the level) fills every void up to the lava
	// level inside a lake — a flat lava surface, not blobs floating in the caves.
	private final static double lavaScale = 1.0 / 80.0; // lava-lake region size (bigger = broader lakes)
	private final static double lavaThreshold = 0.45; // higher -> rarer/smaller lava lakes

	private final static double mineScale = 1.0 / 4.0;
	public final static double mineScaleY = mineScale;

	private final static double oddsOfCentralPark = Odds.oddsUnlikely;

	public ShapeProvider_Normal(CityWorldGenerator generator, Odds odds) {
		super(generator, odds);
		long seed = generator.getWorldSeed();

		landShape1 = new SimplexOctaveGenerator(seed, 4);
		landShape1.setScale(landHorizontalScale1);
		landShape2 = new SimplexOctaveGenerator(seed, 6);
		landShape2.setScale(landHorizontalScale2);
		seaShape = new SimplexOctaveGenerator(seed + 2, 8);
		seaShape.setScale(seaHorizontalScale);
		noiseShape = new SimplexOctaveGenerator(seed + 3, 16);
		noiseShape.setScale(noiseHorizontalScale);
		featureShape = new SimplexOctaveGenerator(seed + 4, 2);
		featureShape.setScale(featureHorizontalScale);

		caveShape = new SimplexNoiseGenerator(seed);
		wormShapeA = new SimplexNoiseGenerator(seed + 101);
		wormShapeB = new SimplexNoiseGenerator(seed + 202);
		cheeseShape = new SimplexNoiseGenerator(seed + 303);
		cavernRegionShape = new SimplexNoiseGenerator(seed + 909);
		cavernShape = new SimplexNoiseGenerator(seed + 919);
		cavernTextureShape = new SimplexNoiseGenerator(seed + 929);
		lavaShape = new SimplexNoiseGenerator(seed + 404);
		mineShape = new SimplexNoiseGenerator(seed + 1);
		mineRegionShape = new SimplexNoiseGenerator(seed + 811);

		// get ranges
		// Upstream read these off the Bukkit World (world.getMaxHeight()/getSeaLevel()). A modern
		// ChunkGenerator has no World to ask and cannot hold per-world state, so the context is
		// handed them at construction instead — see CityWorldGenerator (PORTING.md, top risk #1).
		//
		// `height` here is the *terrain* ceiling (256), not the world's (319): it feeds landRange
		// below, which scales mountain amplitude, so raising it would rescale terrain away from
		// upstream's shape rather than simply making the world taller. P4 extends the world
		// downward instead — see CityWorldGenerator.worldMinY.
		height = generator.getTerrainCeiling();
		seaLevel = generator.getWorldSeaLevel();
		landRange = height - seaLevel - fudgeVerticalScale + landFlattening;
		seaRange = seaLevel - fudgeVerticalScale + seaFlattening;
		constructMin = seaLevel;
		constructRange = height - constructMin;

		var oc = generator.getSettings().cities.oceans();
		// (-Dcityworld.seas=<0..1> tries a value on a probe without a settings datapack)
		seaLift = (1.0 - Double.parseDouble(System.getProperty("cityworld.seas", Double.toString(oc.seas())))) * seaRange;
		if (oceansWanted(generator)) {
			oceanShape = new SimplexOctaveGenerator(seed + 5150, 2);
			oceanShape.setScale(1.0 / oc.size());
		} else
			oceanShape = null;
		oceanRarity = oc.rarity();
		oceanShelf = oc.shelf();
		oceanDepth = oc.depth();

		rivers = riversWanted(generator) ? new RiverNetwork(seed, new RiverNetwork.Terrain() {
			public double drainage(int x, int z) {
				return drainageAt(x, z);
			}

			public double ground(int x, int z) {
				return naturalY(generator, x, z);
			}

			public int seaLevel() {
				return seaLevel;
			}
		}) : null;
	}

	/**
	 * Rivers (settings {@code cities.rivers}, {@code worldgen/RiverNetwork}): only on this plain terrain itself, not
	 * on the styles that reshape it (their subclasses), only in the overworld, and only where there is water to run
	 * to — seas included, above-ground fluids on, nature not decayed (that drains the seas).
	 * {@code -Dcityworld.rivers.off=true} turns them off for a probe: the same land without them, to compare.
	 */
	private boolean riversWanted(CityWorldGenerator generator) {
		var settings = generator.getSettings();
		return getClass() == ShapeProvider_Normal.class
				&& generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.NORMAL
				&& settings.cities.rivers() && !Boolean.getBoolean("cityworld.rivers.off") && settings.includeSeas && settings.includeAbovegroundFluids
				&& !settings.includeDecayedNature;
	}

	private final RiverNetwork rivers;

	/**
	 * Deep oceans (7.0, settings {@code cities.oceans}): only on this plain terrain itself (its subclasses reshape
	 * the land their own way), in the overworld and its ruined Nether twin (where the sea is lava), with seas on
	 * and nature not decayed (that drains them). The world must have been created with oceans: the generator
	 * folds its stamp into {@code enabled}. {@code -Dcityworld.oceans.off=true} turns them off for a probe.
	 */
	private boolean oceansWanted(CityWorldGenerator generator) {
		var settings = generator.getSettings();
		var env = generator.worldEnvironment;
		return getClass() == ShapeProvider_Normal.class
				&& (env == me.daddychurchill.CityWorld.compat.Environment.NORMAL
						|| env == me.daddychurchill.CityWorld.compat.Environment.NETHER)
				&& settings.cities.oceans().enabled() && !Boolean.getBoolean("cityworld.oceans.off")
				&& settings.includeSeas && !settings.includeDecayedNature;
	}

	/** The ocean mask, or null when this world has no deep oceans. */
	private final SimplexOctaveGenerator oceanShape;
	private final double oceanRarity;
	private final double oceanShelf;
	private final int oceanDepth;

	/** Whether this world has deep oceans (the probe's and the biome matrix's question). */
	public boolean hasOceans() {
		return oceanShape != null;
	}

	/** The raw ocean mask at a column, about -1..1; only meaningful when {@link #hasOceans()}. */
	private double oceanMask(int blockX, int blockZ) {
		return oceanShape.noise(blockX, blockZ, 0.5, 0.5, true);
	}

	/**
	 * How far into a deep ocean a column is: 0 on land, rising over the shelf to 1 where the floor reaches its full
	 * depth (a smoothstep, so the shelf has no crease at either end).
	 */
	public double oceanAt(int blockX, int blockZ) {
		if (oceanShape == null)
			return 0;
		return smoothstep((oceanMask(blockX, blockZ) - oceanRarity) / oceanShelf);
	}

	private static double smoothstep(double u) {
		if (u <= 0)
			return 0;
		if (u >= 1)
			return 1;
		return u * u * (3 - 2 * u);
	}

	/** The river network, or null when this world has no rivers (the probe's {@code survey:treasure}). */
	public RiverNetwork rivers() {
		return rivers;
	}

	private RiverNetwork.RiverChunk riverChunk(int blockX, int blockZ) {
		return rivers == null ? RiverNetwork.DRY : rivers.chunk(blockX >> 4, blockZ >> 4);
	}

	@Override
	public int riverWaterAt(int blockX, int blockZ) {
		var rc = riverChunk(blockX, blockZ);
		return rc.any() ? rc.water()[RiverNetwork.RiverChunk.index(blockX, blockZ)] : RiverNetwork.NONE;
	}

	@Override
	public boolean riverMostlyAt(int chunkX, int chunkZ) {
		if (rivers == null)
			return false;
		var rc = rivers.chunk(chunkX, chunkZ);
		if (!rc.channel() || rc.highestWater() > getStreetLevel())
			return false;
		int wet = 0;
		for (int w : rc.water())
			if (w != RiverNetwork.NONE)
				wet++;
		return wet >= 128;
	}

	@Override
	public boolean seaBeneathAt(int chunkX, int chunkZ) {
		if (rivers == null)
			return false;
		for (int x = 0; x < 16; x += 5)
			for (int z = 0; z < 16; z += 5)
				if (rivers.naturalAt(chunkX * 16 + x, chunkZ * 16 + z) < seaLevel)
					return true;
		return false;
	}

	@Override
	public boolean riverCrossesStreetAt(int chunkX, int chunkZ) {
		if (rivers == null)
			return false;
		var rc = rivers.chunk(chunkX, chunkZ);
		return rc.channel() && rc.highestWater() <= getStreetLevel();
	}

	/** No lot but a road on a chunk a river's water runs through: a building judging the ground would fill it in. */
	@Override
	public boolean refusesLotAt(int chunkX, int chunkZ) {
		return rivers != null && rivers.chunk(chunkX, chunkZ).channel();
	}

	/**
	 * A city's waterside, once its lots are planned (CityWorld's own rivers on): each river chunk crossing it at street
	 * level, and each chunk of its coast (land and sea both), becomes what {@code Plats.River.Waterside} chooses for
	 * its district — quays where the city is built up, the natural bank (now and then a rustic jetty) where it is
	 * rural. Never beside a mall (its wings span chunks a quay would cut through).
	 */
	@Override
	protected void validateLots(CityWorldGenerator generator, PlatMap platmap) {
		if (rivers == null || platmap.context == natureContext)
			return;
		for (int x = 0; x < PlatMap.Width; x++)
			for (int z = 0; z < PlatMap.Width; z++) {
				var lot = platmap.getLot(x, z);
				if (lot != null && !isWild(lot))
					continue;
				if (besideMall(platmap, x, z))
					continue;
				int cx = platmap.originX + x, cz = platmap.originZ + z;
				boolean river = riverCrossesStreetAt(cx, cz), coast = coastAt(generator, cx, cz);
				if (!river && !coast)
					continue;
				// built only where the city really is beside it: a district planned as city but with nothing placed by
				// the water (owner, 2026-10-07: quays on the far bank of a swamp with no city there) is treated as rural
				var district = cityBeside(platmap, x, z) ? platmap.context : natureContext;
				var kind = me.daddychurchill.CityWorld.Plats.River.Waterside.choose(district, coast,
						getMicroOddsGeneratorAt(cx, cz));
				if (kind != me.daddychurchill.CityWorld.Plats.River.Waterside.Kind.NATURAL)
					platmap.setLot(x, z, new me.daddychurchill.CityWorld.Plats.River.QuaysideLot(platmap, cx, cz, coast, kind));
			}
	}

	/**
	 * Whether a built lot (a building or a street) stands next to this chunk on its platmap — or, across the
	 * platmap's edge, flat street-level ground (a neighbouring platmap is never planned from inside this one: that
	 * was the stall of 2026-09-24).
	 */
	/**
	 * A lot the waterside may replace: wild ground of any land (vanilla land's nature lot is not a {@code NatureLot};
	 * testing the class instead of the style placed no shoreline on vanilla land at all, 2026-10-07).
	 */
	public static boolean isWild(me.daddychurchill.CityWorld.Plats.PlatLot lot) {
		return lot != null && lot.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
	}

	public static boolean cityBeside(PlatMap platmap, int x, int z) {
		for (int a = -1; a <= 1; a++)
			for (int b = -1; b <= 1; b++) {
				int nx = x + a, nz = z + b;
				if (a == 0 && b == 0)
					continue;
				if (nx < 0 || nz < 0 || nx >= PlatMap.Width || nz >= PlatMap.Width) {
					if (me.daddychurchill.CityWorld.Support.HeightInfo.isBuildableAt(platmap.generator,
							(platmap.originX + nx) * 16, (platmap.originZ + nz) * 16))
						return true;
					continue;
				}
				var lot = platmap.getLot(nx, nz);
				if (lot != null && !isWild(lot) && !(lot instanceof me.daddychurchill.CityWorld.Plats.River.QuaysideLot)
						&& !(lot instanceof me.daddychurchill.CityWorld.Plats.Vanilla.ShorelineLot))
					return true;
			}
		return false;
	}

	private static boolean besideMall(PlatMap platmap, int x, int z) {
		for (int a = -1; a <= 1; a++)
			for (int b = -1; b <= 1; b++) {
				int nx = x + a, nz = z + b;
				if (nx < 0 || nz < 0 || nx >= PlatMap.Width || nz >= PlatMap.Width)
					continue;
				var lot = platmap.getLot(nx, nz);
				if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MallLot
						|| lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ParkingLot)
					return true;
			}
		return false;
	}

	/** Whether this chunk has both land and sea in it: a stretch of coast. */
	private boolean coastAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
		int sea = 0, land = 0;
		for (int x = 0; x < 16; x += 5)
			for (int z = 0; z < 16; z += 5)
				if (findBlockY(generator, chunkX * 16 + x, chunkZ * 16 + z) < seaLevel)
					sea++;
				else
					land++;
		return sea >= 3 && land >= 3;
	}

	private static HeightState stateAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
		return me.daddychurchill.CityWorld.Support.HeightInfo.getHeightsFast(generator, chunkX * 16, chunkZ * 16).getState();
	}

	/** Synchronized: several threads plan platmaps at once — see {@code contextInitialized}. */
	@Override
	protected synchronized void allocateContexts(CityWorldGenerator generator) {
		if (!contextInitialized) {
			natureContext = new NatureContext(generator);
			roadContext = new RoadContext(generator);

			parkContext = new ParkContext(generator);
			highriseContext = new HighriseContext(generator);
			constructionContext = new ConstructionContext(generator);
			midriseContext = new MidriseContext(generator);
			shoppingContext = new me.daddychurchill.CityWorld.Context.ShoppingContext(generator);
			lowriseContext = new LowriseContext(generator);
			neighborhoodContext = new NeighborhoodContext(generator);
			municipalContext = new MunicipalContext(generator);
			farmContext = new FarmContext(generator);
			industrialContext = new IndustrialContext(generator);
			outlandContext = new OutlandContext(generator);

			contextInitialized = true;
		}
	}

	/**
	 * Upstream believed this overload was dead code and said so, loudly, rather than deleting it.
	 * Kept — including the plea — because if it ever fires it means something reached for a context
	 * by origin instead of by platmap, which is worth noticing.
	 */
	@Override
	public DataContext getContext(int originX, int originZ) {
		LOGGER.info("IF YOU SEE THIS MESSAGE PLEASE SEND ME EMAIL AT eddie@virtualchurchill.com, THANKS");
		return null;
	}

	/**
	 * Picks the context for a platmap from how natural it still is — the ladder that decides
	 * whether a patch of world becomes downtown, suburb, farm or wilderness. The thresholds are the
	 * knobs that give a world its character, and are upstream's, unchanged.
	 *
	 * <p>The municipal, industrial and farm arms are each guarded by a setting, so switching one off
	 * makes that arm fall through to the next band exactly as a player disabling the feature would —
	 * no special-casing needed. See {@code CityWorldSettings}. Outland has no such guard and is always
	 * reachable.
	 */
	@Override
	public DataContext getContext(PlatMap platmap) {

		// how natural is this platmap?
		double nature = platmap.getNaturePercent();

		// where a river comes out to the sea, a harbour district: the industrial quarter, its waterside loading
		// quays and moorings (owner, 2026-10-07). Not downtown, not the wilds.
		if (rivers != null && nature >= 0.05 && nature < 0.75 && platmap.generator.getSettings().includeIndustrialSectors
				&& rivers.mouthWithin(platmap.originX * 16, platmap.originZ * 16, PlatMap.Width * 16))
			return industrialContext;
		if (nature == 0.0) {
			if (platmap.getOddsGenerator().playOdds(oddsOfCentralPark))
				return parkContext;
			else
				return highriseContext;
		} else if (nature < 0.05) // 5
			return highriseContext;
		else if (nature < 0.10) // 5
			return constructionContext;
		else if (nature < 0.15 && platmap.generator.getSettings().includeMunicipalities) // 5
			return municipalContext;
		else if (nature < 0.25) // 10
			return midriseContext;
		else if (nature < 0.30 && platmap.generator.getSettings().includeIndustrialSectors) // 5
			return industrialContext;
		else if (nature < 0.40) // 10
			return lowriseContext;
		else if (nature < 0.55) // 15
			return neighborhoodContext;
		else if (nature < 0.70 && platmap.generator.getSettings().includeFarms) // 10
			return farmContext;
		else if (nature < 0.75) // 5
			return outlandContext;

			// otherwise just keep what we have
		else
			return natureContext;
	}

	@Override
	public DataContext districtNamed(String name) {
		return switch (name) {
			case "highrise" -> highriseContext;
			case "midrise" -> midriseContext;
			case "shopping" -> shoppingContext;
			case "lowrise" -> lowriseContext;
			case "municipal" -> municipalContext;
			case "industrial" -> industrialContext;
			case "construction" -> constructionContext;
			case "neighborhood" -> neighborhoodContext;
			case "farm" -> farmContext;
			case "park" -> parkContext;
			case "outland" -> outlandContext;
			default -> super.districtNamed(name);
		};
	}

	@Override
	public boolean supportsSubways() {
		return true;
	}

	@Override
	public String getCollectionName() {
		return "Normal";
	}

	@Override
	protected Biome remapBiome(CityWorldGenerator generator, PlatLot lot, Biome biome) {
		return generator.oreProvider.remapBiome(biome);
	}

	@Override
	public void preGenerateChunk(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk, BiomeGrid biomes,
			AbstractCachedYs blockYs) {
		Biome biome = lot.getChunkBiome();
		OreProvider ores = generator.oreProvider;
		boolean surfaceCaves = isSurfaceCaveAt(chunk.sectionX, chunk.sectionZ);

		// shape the world
		for (int x = 0; x < chunk.width; x++) {
			for (int z = 0; z < chunk.width; z++) {
				int y = blockYs.getBlockY(x, z);
				int blockX = chunk.sectionX * chunk.width + x;
				int blockZ = chunk.sectionZ * chunk.width + z;

				// buildable? (but not an ocean schematic — those keep the natural sea floor under them;
				// and only the columns actually under a build get the flat pad, so a schematic smaller
				// than its footprint leaves its leftover margin as natural biome surface, not a dirt
				// apron — see ClipboardLot.generatesNaturalStrata / isFoundationColumnAt)
				if ((lot.style == LotStyle.STRUCTURE || lot.style == LotStyle.ROUNDABOUT)
						&& !lot.generatesNaturalStrata() && lot.isFoundationColumnAt(generator, blockX, blockZ)) {
					generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
							generator.streetLevel - 2, ores.subsurfaceMaterial, generator.streetLevel,
							ores.subsurfaceMaterial, false);

					// a river or its lake: a bed under the water, and a fall's lip marked so it runs when the chunk loads
				} else if (riverWaterAt(blockX, blockZ) > y) {
					int water = riverWaterAt(blockX, blockZ);
					generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial, y - 2,
							ores.fluidSubsurfaceMaterial, y, ores.fluidSurfaceMaterial, water, ores.fluidMaterial, false);
					var rc = riverChunk(blockX, blockZ);
					int at = RiverNetwork.RiverChunk.index(blockX, blockZ);
					if (rc.lip()[at])
						chunk.chunkData.markPosForPostprocessing(new net.minecraft.core.BlockPos(blockX, water, blockZ));
					// the hollow behind a fall: open under a roof of mossy cobble (the bed above it is sand and gravel,
					// which would fall in), on a mossy floor; and the lip the water pours over is mossy cobble too
					if (rc.hollow()[at * 2] != RiverNetwork.NONE) {
						int from = rc.hollow()[at * 2], to = rc.hollow()[at * 2 + 1];
						chunk.setBlocks(x, to + 1, y + 1, z, Material.MOSSY_COBBLESTONE);
						chunk.setBlocks(x, from - 1, from, z, Material.MOSSY_COBBLESTONE);
						chunk.setBlocks(x, from, to + 1, z, Material.AIR);
					} else if (rc.lip()[at])
						chunk.setBlocks(x, y, y + 1, z, Material.MOSSY_COBBLESTONE);
					biome = Biome.RIVER;

					// possibly buildable?
				} else if (y == generator.streetLevel) {
					generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial, y - 3,
							ores.subsurfaceMaterial, y, ores.surfaceMaterial, generator.getSettings().includeDecayedNature);

					// won't likely have a building
				} else {

					// on the beach
					if (y == generator.seaLevel) {
						generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
								y - 2, ores.fluidSubsurfaceMaterial, y, ores.fluidSurfaceMaterial,
								generator.getSettings().includeDecayedNature);
						biome = Biome.BEACH;

						// we are in the water! ...or are we?
					} else if (y < generator.seaLevel) {
						biome = Biome.DESERT;
						if (generator.getSettings().includeDecayedNature)
							if (generator.getSettings().includeAbovegroundFluids && y < generator.deepseaLevel)
								generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial,
										ores.stratumMaterial, y - 2, ores.fluidSubsurfaceMaterial, y,
										ores.fluidSurfaceMaterial, generator.deepseaLevel, ores.fluidMaterial, false);
							else
								generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial,
										ores.stratumMaterial, y - 2, ores.fluidSubsurfaceMaterial, y,
										ores.fluidSurfaceMaterial, true);
						else if (generator.getSettings().includeAbovegroundFluids) {
							generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
									y - 2, ores.fluidSubsurfaceMaterial, y, ores.fluidSurfaceMaterial,
									generator.seaLevel, ores.fluidMaterial, false);
							biome = Biome.OCEAN;
						} else
							generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
									y - 2, ores.fluidSubsurfaceMaterial, y, ores.fluidSurfaceMaterial, false);

						// we are in the mountains
					} else {

						// regular trees only
						if (y < generator.treeLevel) {
							generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
									y - 3, ores.subsurfaceMaterial, y, ores.surfaceMaterial,
									generator.getSettings().includeDecayedNature);
							biome = Biome.FOREST;

							// regular trees and some evergreen trees
						} else if (y < generator.evergreenLevel) {
							generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
									y - 2, ores.subsurfaceMaterial, y, ores.surfaceMaterial, surfaceCaves);
							biome = Biome.BIRCH_FOREST_HILLS;

							// evergreen and some of fallen snow
						} else if (y < generator.snowLevel) {
							generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial, ores.stratumMaterial,
									y - 1, ores.subsurfaceMaterial, y, ores.surfaceMaterial, surfaceCaves);
							biome = Biome.TAIGA_HILLS;

							// only snow up here!
						} else {
							if (generator.getSettings().includeAbovegroundFluids && y > generator.snowLevel + 2)
								generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial,
										ores.stratumMaterial, y - 1, ores.stratumMaterial, y, ores.fluidFrozenMaterial,
										surfaceCaves);
							else
								generateStratas(generator, lot, chunk, x, z, ores.substratumMaterial,
										ores.stratumMaterial, y - 1, ores.stratumMaterial, y, ores.stratumMaterial,
										surfaceCaves);
							biome = Biome.SNOWY_MOUNTAINS;
						}
					}
				}

				// set biome for block
				if (generator.getSettings().includeDecayedNature)
					biome = Biome.DESERT;
				biomes.setBiome(x, z, remapBiome(generator, lot, biome));
			}
		}

		// damp walls round each fall's hollow: the solid beside it, mossy cobble
		if (rivers != null) {
			var rc = rivers.chunk(chunk.sectionX, chunk.sectionZ);
			if (rc.any())
				for (int x = 0; x < chunk.width; x++)
					for (int z = 0; z < chunk.width; z++) {
						int at = RiverNetwork.RiverChunk.index(x, z);
						int from = rc.hollow()[at * 2];
						if (from == RiverNetwork.NONE)
							continue;
						int to = rc.hollow()[at * 2 + 1];
						for (int[] o : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
							int nx = x + o[0], nz = z + o[1];
							if (nx < 0 || nz < 0 || nx >= chunk.width || nz >= chunk.width
									|| rc.hollow()[RiverNetwork.RiverChunk.index(nx, nz) * 2] != RiverNetwork.NONE)
								continue;
							for (int yy = from; yy <= to; yy++)
								if (!chunk.isEmpty(nx, yy, nz) && !chunk.isType(nx, yy, nz, Material.WATER))
									chunk.setBlock(nx, yy, nz, Material.MOSSY_COBBLESTONE);
						}
					}
		}
	}

	@Override
	public void postGenerateChunk(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk,
			AbstractCachedYs blockYs) {

		// mines please
		lot.generateMines(generator, chunk);
	}

	@Override
	public void preGenerateBlocks(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk,
			AbstractCachedYs blockYs) {

		// put bones in?
		lot.generateBones(generator, chunk);

		// what a waterfall's hollow hides, now and then (worldgen/RiverNetwork)
		if (rivers != null) {
			var rc = rivers.chunk(chunk.sectionX, chunk.sectionZ);
			if (rc.any())
				for (int x = 0; x < 16; x++)
					for (int z = 0; z < 16; z++) {
						int at = RiverNetwork.RiverChunk.index(x, z);
						if (rc.finds()[at] != 0)
							hideBehindFall(generator, chunk, x, z, rc.hollow()[at * 2], rc.hollow()[at * 2 + 1],
									rc.finds()[at], rc.treasure()[at]);
					}
		}
	}

	/**
	 * A fall's find: crystals on the hollow's floor; or ore in its walls and roof — iron, copper, gold, now and then
	 * diamond, rarely ancient debris, all out of place on purpose; or, rarest, a chest of buried treasure with a note
	 * in it from whoever hid it.
	 */
	private void hideBehindFall(CityWorldGenerator generator, RealBlocks chunk, int x, int z, int from, int to, int find,
			boolean chestHere) {
		var odds = new me.daddychurchill.CityWorld.Support.Odds(
				generator.getWorldSeed() ^ ((long) chunk.sectionX << 24) ^ ((long) chunk.sectionZ << 8) ^ (x * 16 + z));
		switch (find) {
		case RiverNetwork.FIND_CRYSTALS -> {
			if (((x + z) & 1) == 0 && chunk.isEmpty(x, from, z))
				chunk.setBlock(x, from, z, Material.AMETHYST_CLUSTER);
		}
		case RiverNetwork.FIND_CHEST -> {
			// one chest a fall: the hollow's line may cross two columns
			if (chestHere && chunk.isEmpty(x, from, z) && !chunk.isType(x - 1, from, z, Material.CHEST)
					&& !chunk.isType(x, from, z - 1, Material.CHEST))
				me.daddychurchill.CityWorld.Support.HiddenTreasure.place(generator, chunk, x, from, z, odds);
		}
		default -> {
			Material ore = switch (find) {
			case RiverNetwork.FIND_IRON -> Material.IRON_ORE;
			case RiverNetwork.FIND_COPPER -> Material.COPPER_ORE;
			case RiverNetwork.FIND_GOLD -> Material.GOLD_ORE;
			case RiverNetwork.FIND_DIAMOND -> Material.DIAMOND_ORE;
			default -> Material.ANCIENT_DEBRIS;
			};
			int[][] around = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			for (int y = from; y <= to + 1; y++)
				for (int[] o : around) {
					int wx = x + o[0], wz = z + o[1];
					if (wx < 0 || wz < 0 || wx > 15 || wz > 15 || chunk.isEmpty(wx, y, wz) || chunk.isWaterAt(wx, y, wz))
						continue;
					if (odds.playOdds(find >= RiverNetwork.FIND_DIAMOND ? 0.25 : 0.5))
						chunk.setBlock(wx, y, wz, ore);
				}
		}
		}
	}

	@Override
	public void postGenerateBlocks(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk,
			AbstractCachedYs blockYs) {

		// put ores in?
		lot.generateOres(generator, chunk);

		// do we do it or not?
		lot.generateMines(generator, chunk);
	}

	@Override
	public int getWorldHeight() {
		return height;
	}

	@Override
	public int getStreetLevel() {
		return seaLevel + 1;
	}

	@Override
	public int getSeaLevel() {
		return seaLevel;
	}

	@Override
	public int getLandRange() {
		return landRange;
	}

	@Override
	public int getSeaRange() {
		return seaRange;
	}

	@Override
	public int getConstuctMin() {
		return constructMin;
	}

	@Override
	public int getConstuctRange() {
		return constructRange;
	}

	@Override
	public double findPerciseY(CityWorldGenerator generator, int blockX, int blockZ) {
		double natural = naturalY(generator, blockX, blockZ);
		var rc = riverChunk(blockX, blockZ);
		if (!rc.any())
			return natural;
		int carved = rc.ground()[RiverNetwork.RiverChunk.index(blockX, blockZ)];
		return carved != Math.floor(natural) ? carved : natural; // lowered into a channel, or raised into its bank
	}

	@Override
	public int findNaturalBlockY(CityWorldGenerator generator, int blockX, int blockZ) {
		return (int) Math.floor(naturalY(generator, blockX, blockZ));
	}

	/** The ground before any river: upstream's height function, unchanged. */
	public double naturalY(CityWorldGenerator generator, int blockX, int blockZ) {
		return naturalY(generator, blockX, blockZ, seaLift);
	}

	/** How far cities.oceans.seas raises the sea bed (blocks) for a value of it: for the probe's survey. */
	public double seaLiftFor(double seas) {
		return (1.0 - seas) * seaRange;
	}

	/** As {@link #naturalY(CityWorldGenerator, int, int)} with the sea bed raised by {@code lift} blocks. */
	public double naturalY(CityWorldGenerator generator, int blockX, int blockZ, double lift) {
		double y = 0;

		// shape the noise
		double noise = noiseShape.noise(blockX, blockZ, noiseFrequency, noiseAmplitude, true);
		double feature = featureShape.noise(blockX, blockZ, featureFrequency, featureAmplitude, true);

		double land1 = seaLevel + (landShape1.noise(blockX, blockZ, landFrequency1, landAmplitude1, true) * landRange)
				+ (noise * noiseVerticalScale * landFactor1to2 + feature * featureVerticalScale * landFactor1to2)
				- landFlattening;
		double land2 = seaLevel
				+ (landShape2.noise(blockX, blockZ, landFrequency2, landAmplitude2, true)
				* (landRange / (double) landFactor1to2))
				+ (noise * noiseVerticalScale + feature * featureVerticalScale) - landFlattening;

		double landY = Math.max(land1, land2);
		double sea = seaShape.noise(blockX, blockZ, seaFrequency, seaAmplitude, true);

		// calculate the Ys
		double seaY = seaLevel + (sea * seaRange) + (noise * noiseVerticalScale) + seaFlattening + lift;

		// land is below the sea
		if (landY <= seaLevel) {

			// if seabed is too high... then we might be buildable
			if (seaY >= seaLevel) {
				y = seaLevel + 1;

				// if we are too near the sea then we must be on the beach
				if (seaY <= seaLevel + 1) {
					y = seaLevel;
				}

				// if land is higher than the seabed use land to smooth
				// out under water base of the mountains
			} else if (landY >= seaY) {
				y = Math.min(seaLevel, landY + 1);

				// otherwise just take the sea bed as is
			} else {
				y = Math.min(seaLevel, seaY);
			}

			// must be a mountain then
		} else {
			y = Math.max(seaLevel, landY + 1);
		}

		// a deep ocean: ease the ground down the shelf to the deep floor (only ever lowering it), so a mountain that
		// meets the ocean runs down into it and the plain dips under the waterline where the shelf begins
		if (oceanShape != null) {
			double t = oceanAt(blockX, blockZ);
			if (t > 0) {
				double floor = seaLevel - oceanDepth + sea * OCEAN_FLOOR_SWELL + noise * noiseVerticalScale;
				y = Math.min(y, y + (floor - y) * t);
			}
		}

		// for real?
		if (!generator.getSettings().includeMountains)
			y = Math.min(seaLevel + 1, y);
		if (!generator.getSettings().includeSeas)
			y = Math.max(seaLevel + 1, y);

		// range validation
		return Math.min(height - 3, Math.max(y, 3));
	}

	/**
	 * Which way water runs here, for {@code worldgen/RiverNetwork}: the land and sea shapes of
	 * {@link #findPerciseY} without its fine noise and features, so a river follows the land's big shape
	 * instead of every bump. The land shape leads it off the mountains; on the plain, which
	 * {@code findPerciseY} clamps flat at street level, the sea shape (lower toward the coast) leads it on.
	 */
	public double drainageAt(int blockX, int blockZ) {
		double land1 = seaLevel + landShape1.noise(blockX, blockZ, landFrequency1, landAmplitude1, true) * landRange
				- landFlattening;
		double land2 = seaLevel + landShape2.noise(blockX, blockZ, landFrequency2, landAmplitude2, true)
				* (landRange / (double) landFactor1to2) - landFlattening;
		double sea = seaShape.noise(blockX, blockZ, seaFrequency, seaAmplitude, true);
		double drainage = Math.max(Math.max(land1, land2), seaLevel) + DRAINAGE_SEA_TILT * sea * seaRange;
		// a deep ocean is the lowest thing around, and its pull starts a band before its shore, so a river near one
		// runs to it rather than to the next patch of shallow sea
		if (oceanShape != null) {
			double pull = smoothstep((oceanMask(blockX, blockZ) - oceanRarity + OCEAN_DRAINAGE_REACH)
					/ (OCEAN_DRAINAGE_REACH + oceanShelf));
			drainage -= pull * (oceanDepth + seaRange);
		}
		return drainage;
	}

	/** How much the sea noise swells the deep ocean floor, in blocks either way. */
	private final static double OCEAN_FLOOR_SWELL = 6.0;
	/** How far outside an ocean (in mask units) its pull on rivers reaches. */
	private final static double OCEAN_DRAINAGE_REACH = 0.15;

	private final static double DRAINAGE_SEA_TILT = 0.5;

	// Mines are now RARE but BIG and rambling. A low-frequency "mine field" noise decides where a network
	// exists at all — few, broad regions (mineRegionThreshold; higher = rarer). Inside a field the
	// original dense shaft noise (> 0.0) fills it with a sprawling warren; everywhere else has no mines.
	// Stairs and rooms gate on shaft presence, so they thin coherently with the field — no orphans.
	private final static double mineRegionScale = 1.0 / 48.0;
	private final static double mineRegionThreshold = 0.40; // a touch more common overall
	private final static double mineMountainBonus = 0.40; // high ground lowers the bar this much (more mines)

	private boolean inMineField(int chunkX, int chunkZ) {
		double region = mineRegionShape.noise(chunkX * mineRegionScale, chunkZ * mineRegionScale);
		// mine fields are far more common under mountains: the higher the land noise here, the lower the
		// bar. Flat ground keeps the base rarity; big peaks get warrens almost everywhere beneath.
		double land = landShape1.noise(chunkX * 16 + 8, chunkZ * 16 + 8, landFrequency1, landAmplitude1, true);
		return region > mineRegionThreshold - Math.max(0.0, land) * mineMountainBonus;
	}

	@Override
	public boolean isHorizontalNSShaft(int chunkX, int chunkY, int chunkZ) {
		return inMineField(chunkX, chunkZ)
				&& mineShape.noise(chunkX * mineScale, chunkY * mineScale, chunkZ * mineScale + 0.5) > 0.0;
	}

	@Override
	public boolean isHorizontalWEShaft(int chunkX, int chunkY, int chunkZ) {
		return inMineField(chunkX, chunkZ)
				&& mineShape.noise(chunkX * mineScale + 0.5, chunkY * mineScale, chunkZ * mineScale) > 0.0;
	}

	@Override
	public boolean isVerticalShaft(int chunkX, int chunkY, int chunkZ) {
		return inMineField(chunkX, chunkZ)
				&& mineShape.noise(chunkX * mineScale, chunkY * mineScale + 0.5, chunkZ * mineScale) > 0.0;
	}

	// Large caverns: rare, big rooms astride the deepslate line, with shelves and texture inside — "not just a
	// big blob" (owner, 2026-09-25), room for a cave biome to be something. Three noises at three scales:
	//   region  — 2D, ~400-block wavelength, thresholded high: WHERE a cavern field exists at all (rare);
	//   room    — 3D, ~60-block wavelength: the room itself, thresholded, faded to nothing at the top and
	//             bottom of the band so every cavern closes over and floors out;
	//   texture — 3D, ~11-block wavelength, a quarter of the room's weight: rough walls and stalactite stubs.
	// Shelves come from the threshold itself: it rises through each 6-block band and snaps back, so the wall
	// steps in a little every six blocks and then jumps out again — terraces with a vertical face, climbable.
	// Tuning without a rebuild: -Dcityworld.caverns.region=<threshold> (higher = rarer, default 0.60) and
	// -Dcityworld.caverns.room=<threshold> (lower = bigger, default 0.40).
	private final static double cavernRegionScale = 1.0 / 400.0;
	private final static double cavernRegionThreshold = Double.parseDouble(System.getProperty("cityworld.caverns.region", "0.60"));
	private final static double cavernRoomScale = 1.0 / 60.0;
	private final static double cavernRoomScaleY = 1.0 / 30.0;
	private final static double cavernRoomThreshold = Double.parseDouble(System.getProperty("cityworld.caverns.room", "0.40"));
	private final static double cavernTextureScale = 1.0 / 11.0;
	private final static double cavernTextureWeight = 0.22;
	private final static int cavernShelfPeriod = 6;
	private final static double cavernShelfDepth = 0.14;
	private final static int cavernMinY = -52, cavernMaxY = 26, cavernFade = 14;
	/** Probe/diagnostics only: says what the layer resolved to and how much it carved. */
	private final static boolean CAVERN_DIAG = System.getProperty("cityworld.probe") != null
			|| System.getProperty("cityworld.diagnostics") != null;
	private final static java.util.concurrent.atomic.AtomicLong CAVERN_CALLS = new java.util.concurrent.atomic.AtomicLong(),
			CAVERN_HITS = new java.util.concurrent.atomic.AtomicLong();

	/** The cavern-field strength at a column: 0 outside a field, rising to 1 well inside one. */
	private double cavernField(int blockX, int blockZ) {
		double region = cavernRegionShape.noise(blockX * cavernRegionScale, blockZ * cavernRegionScale);
		double t = (region - cavernRegionThreshold) / 0.12;
		return t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t);
	}

	private boolean inCavern(int blockX, int blockY, int blockZ) {
		if (blockY < cavernMinY || blockY > cavernMaxY)
			return false;
		double field = cavernField(blockX, blockZ);
		if (field <= 0)
			return false;
		// fade at the band's top and bottom so the room always has a roof and a floor
		double edge = Math.min(blockY - cavernMinY, cavernMaxY - blockY) / (double) cavernFade;
		double envelope = edge >= 1 ? 1 : edge * edge * (3 - 2 * edge);
		double room = cavernShape.noise(blockX * cavernRoomScale, blockY * cavernRoomScaleY, blockZ * cavernRoomScale);
		double texture = cavernTextureShape.noise(blockX * cavernTextureScale, blockY * cavernTextureScale,
				blockZ * cavernTextureScale) * cavernTextureWeight;
		double shelf = (Math.floorMod(blockY, cavernShelfPeriod) / (double) cavernShelfPeriod) * cavernShelfDepth;
		return (room + texture) * envelope * field > cavernRoomThreshold + shelf;
	}

	@Override
	public boolean notACave(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		if (!generator.getSettings().includeCaves)
			return true;
		// nothing under a river's chunk may open within eight blocks of its bed: the water would pour in
		if (rivers != null && blockY >= riverChunk(blockX, blockZ).lowestBed() - 8)
			return true;

		if (CAVERN_DIAG && CAVERN_CALLS.incrementAndGet() == 1)
			me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
					"CAVERNS: largeCaverns={} environment={} regionThreshold={} roomThreshold={}",
					generator.getSettings().largeCaverns, generator.worldEnvironment, cavernRegionThreshold, cavernRoomThreshold);
		if (generator.getSettings().largeCaverns
				&& generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.NORMAL
				&& inCavern(blockX, blockY, blockZ)) {
			if (CAVERN_DIAG && CAVERN_HITS.incrementAndGet() % 50000 == 1)
				me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CAVERNS: {} cells carved so far (of {} asked)",
						CAVERN_HITS.get(), CAVERN_CALLS.get());
			return false;
		}

		// Winding "noodle" caves: carve where two noise iso-surfaces cross — thin wandering tunnels that
		// branch, plus the odd big "cheese" cavern. Default on for MODERN/APOCALYPSE, a toggle for the rest.
		// Same fields, a size up in the Nether — see the nether* constants above.
		boolean nether = generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.NETHER;

		if (generator.getSettings().windingCaves) {
			double eps = nether ? netherWormEps : wormEps;
			double wormY = nether ? netherWormScaleY : wormScaleY;
			double a = wormShapeA.noise(blockX * wormScale, blockY * wormY, blockZ * wormScale);
			double b = wormShapeB.noise(blockX * wormScale, blockY * wormY, blockZ * wormScale);
			if (Math.abs(a) < eps && Math.abs(b) < eps)
				return false; // on the intersection curve — a tunnel
			double cheeseY = nether ? netherCheeseScaleY : cheeseScaleY;
			double cheese = cheeseShape.noise(blockX * cheeseScale, blockY * cheeseY, blockZ * cheeseScale);
			return !(cheese > (nether ? netherCheeseThreshold : cheeseThreshold)); // else solid, unless a rare cavern
		}

		// Classic blob caves: a single noise field, carve its extremes.
		double cave = caveShape.noise(blockX * caveScale, blockY * caveScaleY, blockZ * caveScale);
		double threshold = nether ? netherCaveThreshold : caveThreshold;
		return !(cave > threshold || cave < -threshold);
	}

	@Override
	public boolean lavaFillAt(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		int level = generator.oreProvider.lavaFieldLevel;
		if (blockY > level)
			return false; // no lava above the lava level, ever
		if (!generator.isModernStyle())
			return true; // classic and the rest keep the flat lava field

		// MODERN: a 2D lava-lake region (Y held at 0, so it's the same at every height) — inside a lake every
		// void up to the level fills, so the lava has a flat top at the level, not blobs floating mid-cave.
		return lavaShape.noise(blockX * lavaScale, 0.0, blockZ * lavaScale) > lavaThreshold;
	}

}
