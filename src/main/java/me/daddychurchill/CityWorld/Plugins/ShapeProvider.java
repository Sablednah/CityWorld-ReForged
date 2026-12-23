package me.daddychurchill.CityWorld.Plugins;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Context.RoadContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.TraditionalCachedYs;
import me.daddychurchill.CityWorld.compat.Biome;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.noise.NoiseGenerator;
import me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator;

public abstract class ShapeProvider extends Provider {

	public abstract int getWorldHeight();

	public abstract int getStreetLevel();

	public abstract int getSeaLevel();

	public abstract int getLandRange();

	public abstract int getSeaRange();

	public abstract int getConstuctMin();

	public abstract int getConstuctRange();

	public abstract double findPerciseY(CityWorldGenerator generator, int blockX, int blockZ);

	public abstract void preGenerateChunk(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk,
			BiomeGrid biomes, AbstractCachedYs blockYs);

	public abstract void postGenerateChunk(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk,
			AbstractCachedYs blockYs);

	public abstract void preGenerateBlocks(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk,
			AbstractCachedYs blockYs);

	public abstract void postGenerateBlocks(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk,
			AbstractCachedYs blockYs);

	protected abstract Biome remapBiome(CityWorldGenerator generator, PlatLot lot, Biome biome);

	protected abstract void allocateContexts(CityWorldGenerator generator);

	public abstract String getCollectionName();

	protected abstract void validateLots(CityWorldGenerator generator, PlatMap platmap);

	public abstract DataContext getContext(int originX, int originZ);

	protected abstract DataContext getContext(PlatMap platmap);

	public AbstractCachedYs getCachedYs(CityWorldGenerator generator, int chunkX, int chunkZ) {
		return new TraditionalCachedYs(generator, chunkX, chunkZ);
	}

	/** Chunks whose ground heights are kept ({@link #perciseYs}): 2 KB each. */
	private static final int PERCISE_YS_KEPT = 12288;
	private final java.util.concurrent.ConcurrentHashMap<Long, double[]> perciseYs = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * A chunk's {@link #findPerciseY} for its 256 columns ({@code [x * 16 + z]}), worked out once and shared: every
	 * lot made for a chunk took its heights from the noise afresh, and planning makes a chunk's lot and then
	 * replaces it (measured on a wide load of 1,024 chunks, 2026-12-22: 34,123 sets of heights for 21,700 chunks).
	 * {@code findPerciseY} is a pure function of the world's seed and plan in every shape provider, so the answer
	 * cannot go stale. Never write into the array: {@code AbstractCachedYs} copies it (the structure pad changes
	 * its own copy).
	 */
	public final double[] perciseYs(CityWorldGenerator generator, int chunkX, int chunkZ) {
		long key = net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ);
		double[] known = perciseYs.get(key);
		if (known != null)
			return known;
		int originX = chunkX * 16, originZ = chunkZ * 16;
		double[] ys = new double[256];
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				ys[x * 16 + z] = findPerciseY(generator, originX + x, originZ + z);
		// over the cap, drop the far chunks first (planning reaches six platmaps out), all of them if that is not enough
		if (perciseYs.size() > PERCISE_YS_KEPT) {
			perciseYs.keySet().removeIf(k -> Math.max(Math.abs(net.minecraft.world.level.ChunkPos.getX(k) - chunkX),
					Math.abs(net.minecraft.world.level.ChunkPos.getZ(k) - chunkZ)) > 96);
			if (perciseYs.size() > PERCISE_YS_KEPT)
				perciseYs.clear();
		}
		double[] raced = perciseYs.putIfAbsent(key, ys);
		return raced != null ? raced : ys;
	}

	public void populateLots(CityWorldGenerator generator, PlatMap platmap) {
		// lots pick from pools as they are made: the world's look rides on the planning thread too
		String look = me.daddychurchill.CityWorld.Support.MaterialTags.enterLook(generator);
		try {
			allocateContexts(generator);

			// assume everything is natural for the moment
			platmap.context = natureContext;
			natureContext.populateMap(generator, platmap);
			natureContext.validateMap(generator, platmap);

			// place and validate the roads
			if (generator.getSettings().includeRoads) {
				platmap.context = remix(generator, platmap, getContext(platmap));
				platmap.populateRoads(); // this will see the platmap's context as natural since it hasn't been re-set
				// yet, see below
				platmap.validateRoads();
				// the highways across the gaps between towns (worldgen/CountryHighways), then the railways of CityWorld's
				// own land take their strip, before the buildings (worldgen/CountryRail)
				if (generator.countryHighways != null)
					generator.countryHighways.lay(platmap);
				if (generator.countryRail != null)
					generator.countryRail.claim(platmap);

				// place the buildings: the player's schematics and nothing else (settings world.schematics "only",
				// 7.4), or the district's own with any schematics among them
				if (generator.getSettings().includeSchematics && generator.getSettings().schematicsOnly()) {
					if (platmap.context != natureContext) {
						platmap.context.fillWithSchematics(generator, platmap);
						platmap.context.validateMap(generator, platmap);
					}
				} else if (generator.getSettings().includeBuildings) {

					// recalculate the context based on the "natural-ness" of the platmap
//					platmap.context = getContext(platmap);
					platmap.context.populateMap(generator, platmap);
					platmap.context.validateMap(generator, platmap);
				}

				// one last check
				validateLots(generator, platmap);
			}		} catch (Exception e) {
			generator.reportException("ShapeProvider.populateLots FAILED", e);

		} finally {
			me.daddychurchill.CityWorld.Support.MaterialTags.exitLook(look);
		}
	}

	/**
	 * The district a platmap is dealt, re-dealt by the world's {@code cities.districtMix} (7.4): a pack's world type
	 * says what each district becomes — {@code "farm": {"industrial": 2, "lowrise": 1}} — and the shaper's own rule
	 * (how wild the platmap is, or how far from the city's middle) still decides where. A district the mix does
	 * not name stays; a name this shaper has no district for is skipped; weights are whole numbers, and a district
	 * may name itself to keep a share. On dice of its own, from the world seed and the platmap, so nothing else in
	 * the plan moves.
	 */
	private DataContext remix(CityWorldGenerator generator, PlatMap platmap, DataContext dealt) {
		java.util.Map<String, java.util.Map<String, Integer>> mix = generator.getSettings().cities.districtMix();
		if (dealt == null || mix == null || mix.isEmpty())
			return dealt;
		java.util.Map<String, Integer> options = mix
				.get(dealt.getSchematicFamily().name().toLowerCase(java.util.Locale.ROOT));
		if (options == null || options.isEmpty())
			return dealt;
		java.util.List<String> names = new java.util.ArrayList<>();
		java.util.List<DataContext> districts = new java.util.ArrayList<>();
		java.util.List<Integer> weights = new java.util.ArrayList<>();
		int total = 0;
		for (String name : new java.util.TreeSet<>(options.keySet())) { // sorted: the map's own order is not fixed
			Integer weight = options.get(name);
			DataContext to = districtNamed(name.trim().toLowerCase(java.util.Locale.ROOT));
			if (weight == null || weight <= 0 || to == null)
				continue;
			names.add(name);
			districts.add(to);
			weights.add(weight);
			total += weight;
		}
		if (total <= 0)
			return dealt;
		// the roll belongs to a square of districtGrain platmaps a side (1: to the platmap alone), and to the
		// district being re-dealt, so a quarter of the city turns together
		int grain = Math.max(1, generator.getSettings().cities.districtGrain());
		long cellX = Math.floorDiv(Math.floorDiv(platmap.originX, PlatMap.Width), grain);
		long cellZ = Math.floorDiv(Math.floorDiv(platmap.originZ, PlatMap.Width), grain);
		long h = generator.getWorldSeed() ^ 0x6D69785F64697374L; // "mix_dist"
		h ^= cellX * 0xC2B2AE3D27D4EB4FL;
		h ^= cellZ * 0x165667B19E3779F9L;
		h ^= dealt.getSchematicFamily().ordinal() * 0x9E3779B97F4A7C15L;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		int roll = new Odds(h ^ (h >>> 31)).getRandomInt(total);
		for (int k = 0; k < districts.size(); k++) {
			roll -= weights.get(k);
			if (roll < 0)
				return districts.get(k);
		}
		return dealt;
	}

	/**
	 * This shaper's district of that name ({@code highrise}, {@code midrise}, {@code lowrise}, {@code municipal},
	 * {@code industrial}, {@code construction}, {@code neighborhood}, {@code farm}, {@code park}, {@code outland},
	 * {@code nature}), or null when it has none: the names {@code cities.districtMix} and the palettes use.
	 */
	public DataContext districtNamed(String name) {
		return "nature".equals(name) ? natureContext : null;
	}

	/**
	 * Guards the one-time context allocation.
	 *
	 * <p>Volatile, and {@code allocateContexts} is synchronized, because {@code populateLots} runs
	 * inside the platmap cache's {@code computeIfAbsent} — and different platmaps hash to different
	 * bins, so they plan on several threads at once. Unsynchronized, a thread could see this flag
	 * set before seeing the context fields it guards, and read a null context.
	 *
	 * <p>It cannot simply be allocated eagerly with the rest of the provider stack: the contexts'
	 * constructors read {@code generator.height} and {@code generator.streetLevel}, which are derived
	 * from this provider and so do not exist until after it is built. That is why upstream defers it
	 * to first use, and why the deferral has to be made thread-safe rather than removed.
	 */
	volatile boolean contextInitialized = false;
	DataContext natureContext;
	RoadContext roadContext;

	private final SimplexNoiseGenerator macroShape;
	private final SimplexNoiseGenerator microShape;
	final Odds odds;

	public int getStructureLevel() {
		return getStreetLevel();
	}

	public int findBlockY(CityWorldGenerator generator, int blockX, int blockZ) {
		return NoiseGenerator.floor(findPerciseY(generator, blockX, blockZ));
	}

	/**
	 * The terrain height before anything carves it (CityWorld's own rivers): for climate and biome sampling, which
	 * look at far-off columns and must not make a river network work out a whole chunk for each one.
	 */
	public int findNaturalBlockY(CityWorldGenerator generator, int blockX, int blockZ) {
		return findBlockY(generator, blockX, blockZ);
	}

	public int findGroundY(CityWorldGenerator generator, int blockX, int blockZ) {
		return findBlockY(generator, blockX, blockZ);
	}

	/** The top of a river's water in this column, or {@code RiverNetwork.NONE}: only CityWorld's own terrain has rivers. */
	public int riverWaterAt(int blockX, int blockZ) {
		return me.daddychurchill.CityWorld.worldgen.RiverNetwork.NONE;
	}

	/** Whether a street-level river covers at least half this chunk: water a road bridges, not a stream it crosses flat. */
	public boolean riverMostlyAt(int chunkX, int chunkZ) {
		return false;
	}

	/** Whether the natural ground in this chunk dips below the sea anywhere: sea, not just a river, under a road. */
	public boolean seaBeneathAt(int chunkX, int chunkZ) {
		return false;
	}

	/** Whether a river crosses this chunk at street level (no higher), so a road over it is a bridge. */
	public boolean riverCrossesStreetAt(int chunkX, int chunkZ) {
		return false;
	}

	public double findPerciseFloodY(CityWorldGenerator generator, int blockX, int blockZ) {
		return getSeaLevel();
	}

	public int findFloodY(CityWorldGenerator generator, int blockX, int blockZ) {
		return getSeaLevel();
	}

	public int findHighestFloodY(CityWorldGenerator generator) {
		return getSeaLevel();
	}

	public int findLowestFloodY(CityWorldGenerator generator) {
		return getSeaLevel();
	}

//	public byte findAtmosphereIdAt(WorldGenerator generator, int blockY) {
//		return BlackMagic.airId;
//	}

	public boolean clearAtmosphere(CityWorldGenerator generator) {
		return true;
	}

	public Material findAtmosphereMaterialAt(CityWorldGenerator generator, int blockY) {
		return Material.AIR;
	}

//	public byte findGroundCoverIdAt(WorldGenerator generator, int blockY) {
//		return BlackMagic.airId;
//	}

	Material findGroundCoverMaterialAt(CityWorldGenerator generator, int blockY) {
		return Material.AIR;
	}

	public PlatLot createNaturalLot(CityWorldGenerator generator, PlatMap platmap, int x, int z) {
		// the core of a site reserved as a paved square is a town square, whatever the land round it
		if (generator.pavedSiteAt(platmap.originX + x, platmap.originZ + z) != null)
			return new me.daddychurchill.CityWorld.Plats.PlazaLot(platmap, platmap.originX + x, platmap.originZ + z);
		return natureContext.createNaturalLot(generator, platmap, x, z);
	}

	public PlatLot createRoadLot(CityWorldGenerator generator, PlatMap platmap, int x, int z, boolean roundaboutPart,
			PlatLot oldLot) {
		return roadContext.createRoadLot(generator, platmap, x, z, roundaboutPart, oldLot);
	}

	public PlatLot createRoundaboutStatueLot(CityWorldGenerator generator, PlatMap platmap, int x, int z) {
		return roadContext.createRoundaboutStatueLot(generator, platmap, x, z);
	}

	ShapeProvider(CityWorldGenerator generator, Odds odds) {
		super();
		this.odds = odds;
		long seed = generator.getWorldSeed();

		macroShape = new SimplexNoiseGenerator(seed + 2);
		microShape = new SimplexNoiseGenerator(seed + 3);

	}

	// Based on work contributed by drew-bahrue
	// (https://github.com/echurchill/CityWorld/pull/2)
	public static ShapeProvider loadProvider(CityWorldGenerator generator, Odds odds) {

		ShapeProvider provider = null;

		// The realm outranks the style, as it does for ores and cover: the End's terrain is vanilla's islands
		// whatever city the overworld it mirrors is building.
		if (generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.THE_END)
			return new ShapeProvider_TheEnd(generator, odds);

		// Vanilla's land with cities on picked patches: any style that builds an ordinary city on ordinary ground.
		// The styles that ARE a terrain (floating, flooded, dunes, astral, maze, nature, metro) keep their own.
		if (generator.vanillaTerrain)
			switch (generator.worldStyle) {
			case MODERN:
			case APOCALYPSE:
			case CLASSIC:
			case DESTROYED:
			case SPARSE:
				return new ShapeProvider_Vanilla(generator, odds);
			default:
				break;
			}

		switch (generator.worldStyle) {

		// NATURE and METRO reshape Normal without dragging in a style-specific Context/Lot tree, so
		// they land here directly. The other six terrain styles (_Floating, _Flooded, _SandDunes,
		// _SnowDunes, _Astral, _Maze) each pull in a whole Context/<style> package and matching lots
		// (measured ~660–3,270 lines apiece); they land one complete style at a time behind this
		// same seam. Until each does, its case falls through to NORMAL rather than failing.
		case NATURE:
			provider = new ShapeProvider_Nature(generator, odds);
			break;
		case METRO:
			provider = new ShapeProvider_Metro(generator, odds);
			break;
		case FLOODED:
			provider = new ShapeProvider_Flooded(generator, odds);
			break;
		case SANDDUNES:
			provider = new ShapeProvider_SandDunes(generator, odds);
			break;
		case SNOWDUNES:
			provider = new ShapeProvider_SnowDunes(generator, odds);
			break;
		case MAZE:
			provider = new ShapeProvider_Maze(generator, odds);
			break;
		case FLOATING:
			provider = new ShapeProvider_Floating(generator, odds);
			break;
		case ASTRAL:
			provider = new ShapeProvider_Astral(generator, odds);
			break;
		case DESTROYED:
		case APOCALYPSE:
		case SPARSE:
		case CLASSIC:
		case MODERN:
			provider = new ShapeProvider_Normal(generator, odds);
			break;
		}

		return provider;
	}

	void actualGenerateStratas(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk, int x, int z,
			Material substratumMaterial, Material stratumMaterial, int stratumY, Material subsurfaceMaterial,
			int subsurfaceY, Material surfaceMaterial, boolean surfaceCaves) {

		// Upstream hardcoded this to 0, the 1.14 world floor. It is now the level's real floor
		// (-64), so the strata reach all the way down and the world gains 64 blocks of underground
		// rather than opening onto a void. P4; see CityWorldGenerator.worldMinY.
		final int bottomOfWorld = generator.worldMinY;

		// compute the world block coordinates
		int blockX = chunk.sectionX * chunk.width + x;
		int blockZ = chunk.sectionZ * chunk.width + z;

		// make the base
		chunk.setBlock(x, bottomOfWorld, z, substratumMaterial);
		chunk.setBlock(x, bottomOfWorld + 1, z,
				generator.oreProvider.stratumMaterialAt(stratumMaterial, blockX, bottomOfWorld + 1, blockZ));

		// stony bits
		for (int y = bottomOfWorld + 2; y < stratumY; y++)
			if (lot.isValidStrataY(generator, blockX, y, blockZ)
					&& generator.shapeProvider.notACave(generator, blockX, y, blockZ))
				chunk.setBlock(x, y, z, generator.oreProvider.stratumMaterialAt(stratumMaterial, blockX, y, blockZ));
			else if (generator.getSettings().includeLavaFields
					&& generator.shapeProvider.lavaFillAt(generator, blockX, y, blockZ))
				chunk.setBlock(x, y, z, Material.LAVA);

		// aggregate bits
		for (int y = stratumY; y < subsurfaceY - 1; y++)
			if (lot.isValidStrataY(generator, blockX, y, blockZ)
					&& (!surfaceCaves || generator.shapeProvider.notACave(generator, blockX, y, blockZ)))
				chunk.setBlock(x, y, z, subsurfaceMaterial);

		// icing for the cake
		if (!surfaceCaves || generator.shapeProvider.notACave(generator, blockX, subsurfaceY, blockZ)) {
			if (lot.isValidStrataY(generator, blockX, subsurfaceY - 1, blockZ))
				chunk.setBlock(x, subsurfaceY - 1, z, subsurfaceMaterial);
			if (lot.isValidStrataY(generator, blockX, subsurfaceY, blockZ))
				chunk.setBlock(x, subsurfaceY, z, surfaceMaterial);
		}
	}

	void generateStratas(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk, int x, int z,
			Material substratumMaterial, Material stratumMaterial, int stratumY, Material subsurfaceMaterial,
			int subsurfaceY, Material surfaceMaterial, boolean surfaceCaves) {

		// a little crust please?
		actualGenerateStratas(generator, lot, chunk, x, z, substratumMaterial, stratumMaterial, stratumY,
				subsurfaceMaterial, subsurfaceY, surfaceMaterial, surfaceCaves);
	}

	void generateStratas(CityWorldGenerator generator, PlatLot lot, InitialBlocks chunk, int x, int z,
			Material substratumMaterial, Material stratumMaterial, int stratumY, Material subsurfaceMaterial,
			int subsurfaceY, Material surfaceMaterial, int coverY, Material coverMaterial, boolean surfaceCaves) {

		// a little crust please?
		actualGenerateStratas(generator, lot, chunk, x, z, substratumMaterial, stratumMaterial, stratumY,
				subsurfaceMaterial, subsurfaceY, surfaceMaterial, surfaceCaves);

		// cover it up
		for (int y = subsurfaceY + 1; y <= coverY; y++)
			chunk.setBlock(x, y, z, coverMaterial);
	}

	// TODO refactor these over to UndergroundProvider (which should include
	// PlatLot's mines generator code)
	// TODO rename these to ifSoAndSo
	public abstract boolean isHorizontalNSShaft(int chunkX, int chunkY, int chunkZ);

	public abstract boolean isHorizontalWEShaft(int chunkX, int chunkY, int chunkZ);

	public abstract boolean isVerticalShaft(int chunkX, int chunkY, int chunkZ);

	/**
	 * Is there a CityWorld mine shaft under this chunk for a mine entrance to drop into? Mirrors
	 * {@code PlatLot.findHighestShaftableLevel} — now that mines cluster into rare fields, entrances must
	 * only be placed where a shaft actually exists, or they'd open onto a dead-end hole.
	 */
	public boolean hasMineShaftBelow(CityWorldGenerator generator, int chunkX, int chunkZ) {
		AbstractCachedYs ys = getCachedYs(generator, chunkX, chunkZ);
		int minHeight = ys.getMinHeight();
		if (minHeight <= generator.seaLevel)
			return false;
		for (int y = (minHeight / 16 - 1) * 16; y >= 16; y -= 16)
			if (y < minHeight && isHorizontalWEShaft(chunkX, y, chunkZ))
				return true;
		return false;
	}

	// TODO refactor this so that it is a positive (maybe ifCave) instead of a
	// negative
	protected abstract boolean notACave(CityWorldGenerator generator, int blockX, int blockY, int blockZ);

	/** Whether a below-ground void (cave) cell fills with lava. Default: the flat lava field — every void at
	 *  or below {@code lavaFieldLevel} is lava. {@link ShapeProvider_Normal} overrides it for MODERN with
	 *  scattered lava pools that grow denser with depth. */
	public boolean lavaFillAt(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		return blockY <= generator.oreProvider.lavaFieldLevel;
	}

	// macro slots
	private final static int macroRandomGeneratorSlot = 0;
	private final static int macroNSBridgeSlot = 1;

	// micro slots
	private final static int microRandomGeneratorSlot = 0;
	private final static int microRoundaboutSlot = 1;
	private final static int microSurfaceCaveSlot = 2;
	private final static int microIsolatedLotSlot = 3;
	private final static int microIsolatedConstructSlot = 4;

	private final double macroScale = 1.0 / 384.0;
	private final double microScale = 2.0;

	private double getMicroNoiseAt(double x, double z, int a) {
		return microShape.noise(x * microScale, z * microScale, a);
	}

	private double getMacroNoiseAt(double x, double z, int a) {
		return macroShape.noise(x * macroScale, z * macroScale, a);
	}

//	private int macroValueAt(double chunkX, double chunkZ, int slot, int scale) {
//		return NoiseGenerator.floor(macroScaleAt(chunkX, chunkZ, slot) * scale);
//	}
//
//	private int microValueAt(double chunkX, double chunkZ, int slot, int scale) {
//		return NoiseGenerator.floor(microScaleAt(chunkX, chunkZ, slot) * scale);
//	}
//
//	private double macroScaleAt(double chunkX, double chunkZ, int slot) {
//		return (getMacroNoiseAt(chunkX, chunkZ, slot) + 1.0) / 2.0;
//	}

	private double microScaleAt(double chunkX, double chunkZ, int slot) {
		return (getMicroNoiseAt(chunkX, chunkZ, slot) + 1.0) / 2.0;
	}

	private boolean macroBooleanAt(double chunkX, double chunkZ, int slot) {
		return getMacroNoiseAt(chunkX, chunkZ, slot) >= 0.0;
	}

	private boolean microBooleanAt(double chunkX, double chunkZ, int slot) {
		return getMicroNoiseAt(chunkX, chunkZ, slot) >= 0.0;
	}

	public Odds getMicroOddsGeneratorAt(int x, int z) {
		return new Odds((long) (getMicroNoiseAt(x, z, microRandomGeneratorSlot) * Long.MAX_VALUE));
	}

	public Odds getMacroOddsGeneratorAt(int x, int z) {
		return new Odds((long) (getMacroNoiseAt(x, z, macroRandomGeneratorSlot) * Long.MAX_VALUE));
	}

	/**
	 * The most basement floors the ground under a chunk can hold. Unlimited wherever the world is solid all the
	 * way down; the End's islands are not, and answer from their own thickness.
	 */
	public int getMaxBasementFloors(CityWorldGenerator generator, int chunkX, int chunkZ, int floorHeight) {
		return Integer.MAX_VALUE;
	}

	/**
	 * Whether a platmap keeps roads that never leave it. Upstream reclaims them ("the silly roads"): on a
	 * continent a road network that touches no edge is a planning accident. On an End island it is the normal
	 * case — void on every side — and reclaiming them left whole islands levelled for a city that then had no
	 * streets, and so (no streets, no city) no buildings either.
	 */
	public boolean keepsIsolatedRoads() {
		return false;
	}

	/**
	 * Whether the platmap at this origin (in chunks) is known to hold nothing of CityWorld's, so it need not be
	 * planned at all — see {@code PlatMap}'s constructor. False for every terrain of CityWorld's own.
	 */
	public boolean plansNothingAt(int originX, int originZ) {
		return false;
	}

	/**
	 * Whether no lot but a road may stand on this chunk, whatever the lot thinks of the ground there — see
	 * {@code PlatMap.setLot}. A vanilla-terrain city's river channel: a building lot judges a chunk by its range of
	 * heights, and a channel reported at the water's surface passed that test, so buildings stood in the river.
	 */
	public boolean refusesLotAt(int chunkX, int chunkZ) {
		return false;
	}

	/** How many chunks away a bridge or tunnel may look for its far bank; see {@code PlatMap.isBridgeTowards}. */
	public int getMaxBridgeReach() {
		return Integer.MAX_VALUE;
	}

	public boolean getBridgePolarityAt(double chunkX, double chunkZ) {
		return macroBooleanAt(chunkX, chunkZ, macroNSBridgeSlot);
	}

	boolean isSurfaceCaveAt(double chunkX, double chunkZ) {
		return microBooleanAt(chunkX, chunkZ, microSurfaceCaveSlot);
	}

	public boolean isRoundaboutAt(double chunkX, double chunkZ, double oddsOfRoundabouts) {
		return microScaleAt(chunkX, chunkZ, microRoundaboutSlot) < oddsOfRoundabouts;
	}

	public boolean isIsolatedConstructAt(double chunkX, double chunkZ, double oddsOfIsolatedConstruct) {
		return microScaleAt(chunkX, chunkZ, microIsolatedConstructSlot) < oddsOfIsolatedConstruct;
	}

	public boolean isIsolatedLotAt(double chunkX, double chunkZ, double oddsOfIsolatedLots) {
		return microScaleAt(chunkX, chunkZ, microIsolatedLotSlot) < oddsOfIsolatedLots;
	}

	/**
	 * Whether this terrain can carry the subway ({@code Support/Subway}): a rock column from street level
	 * down some thirty-three blocks (the lower level's bed) under every urban chunk. True for the normal ground; false where the ground is not
	 * there (floating islands, the End) or is not a city's (the maze, the flood).
	 */
	public boolean supportsSubways() {
		return false;
	}

}
