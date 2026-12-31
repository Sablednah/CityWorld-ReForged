package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider;

/**
 * A {@link #Width}×{@link #Width} grid of chunks — the unit of city planning. Its constructor runs
 * the whole plan for that block of the world: the shape provider places roads, then a context fills
 * in the lots, then any remaining holes become nature.
 *
 * <p><b>Seed-deterministic, and it must stay that way.</b> Every decision here traces back to the
 * world seed and the platmap's own origin, never to how many platmaps have been built or in what
 * order. That is what lets the modern pipeline plan them concurrently, and what makes per-chunk
 * regeneration viable at P5. {@code CityWorldGenerator.getConnectionKey} had to be reworked to hold
 * this line — see its javadoc.
 */
public class PlatMap {

	// Class Constants
	public static final int Width = 10;

	// Instance data
//	public World world;
	public final CityWorldGenerator generator;
	public final int originX;
	public final int originZ;
	public DataContext context;
	private final PlatLot[][] platLots;
	private float naturalPlats;

	/**
	 * Set once {@link #populateRoads} has run. {@code NatureContext.populateMap} is called twice — once
	 * as the pre-road survey and again as the real post-road pass — so nature schematics gate on this to
	 * place only after roads exist; otherwise the survey drops them and the road grid then stamps over
	 * half of each one (and they double up on the second pass).
	 */
	public boolean roadsPopulated = false;

	/**
	 * Where this platmap's subway station is, as plat-local {x, z}, or null for none. Set by
	 * {@code Support/Subway.placeStation} during {@code UrbanContext.populateMap}; every tunnel piece in
	 * this platmap, and in platmaps up to {@code Subway.REACH} away along its row and column, is derived
	 * from it (see {@code Subway.at}).
	 */
	public int[] subwayStation;

	/** What its buildings are called, made when the first of its chunks is drawn ({@link BuildingNames#of}). */
	volatile BuildingNames buildingNames;

	public PlatMap(CityWorldGenerator generator, ShapeProvider shapeProvider, int originX, int originZ) {
		super();

		// populate the instance data
//		this.world = generator.getWorld();
		this.generator = generator;
		this.originX = originX;
		this.originZ = originZ;

		// make room for plat data
		platLots = new PlatLot[Width][Width];
		naturalPlats = 0;

		// A platmap no city reaches (a vanilla-terrain world's wild) is left unplanned: every lot null, which
		// every reader already takes as wild. Planning it would cost a hundred lots with their cached heights,
		// and the plan cache keeps every platmap for the life of the world — a /cityfind that searched 9,000
		// blocks of wild land for a hospital ran a 4 GB client out of heap (owner, 2026-10-03).
		if (shapeProvider.plansNothingAt(originX, originZ))
			return;

		// do the deed, as the zone this platmap lies in (zones, 7.7): what the plan asks of the world (does it
		// decay, is it an Apocalypse, which look) is then asked of the place, as it is when the chunks are drawn
		CityWorldGenerator.Dealt zone = CityWorldGenerator.enterZone(generator.kindAt(originX, originZ));
		try {
			shapeProvider.populateLots(generator, this);
			if (generator.roadKinds)
				retierRoads();
		} finally {
			CityWorldGenerator.exitZone(zone);
		}

		// recycle all the remaining holes
		for (int x = 0; x < Width; x++) {
			for (int z = 0; z < Width; z++) {
				if (isEmptyLot(x, z))
					recycleLot(x, z);
			}
		}
	}

	/**
	 * The tier of each road of this plan where it is not the grid's own answer (8.0, {@code worldgen/RoadKinds}),
	 * by {@code x * Width + z}; null where none differs. See {@link #retierRoads}.
	 */
	private String[] roadTiers;

	/** The tier this plan gave the road here, or null: the grid's own answer stands. */
	public String roadTier(int chunkX, int chunkZ) {
		String[] tiers = roadTiers;
		int x = chunkX - originX, z = chunkZ - originZ;
		return tiers == null || x < 0 || z < 0 || x >= Width || z >= Width ? null : tiers[x * Width + z];
	}

	/**
	 * The grid says which lines are main roads from the seed alone. Two things only the finished plan knows change
	 * that (owner, 2026-12-16):
	 * <ul>
	 * <li>a line that runs through a tunnel or over water here, or reaches the edge of this platmap with a hill or
	 * the sea just beyond, is a main road for its whole length in this platmap: a tunnel or a bridge is not what a
	 * dirt track is given ("you can have a dirt track lead to a major bridge or long tunnel");</li>
	 * <li>where two lines cross and only one of them is built, the chunk is one more chunk of that road, not a
	 * main road for one chunk in the middle of a track because the line it crosses would have been one
	 * ("dirt-dirt-rural-dirt-dirt").</li>
	 * </ul>
	 * A road whose tier comes out other than the grid's is made again as the tier it is.
	 */
	private void retierRoads() {
		try {
			int[] lines = { 2, 7 };
			// each line's level: 0 a side street, 1 a main road, 2 a highway (RoadKinds.tierOf)
			int[] northSouthLevel = new int[2], westEastLevel = new int[2];
			for (int i = 0; i < 2; i++) {
				northSouthLevel[i] = me.daddychurchill.CityWorld.worldgen.RoadKinds.lineLevel(generator, true,
						Math.floorDiv(originX + lines[i], 5));
				if (northSouthLevel[i] < 1 && crossesWorks(lines[i], true))
					northSouthLevel[i] = 1;
				westEastLevel[i] = me.daddychurchill.CityWorld.worldgen.RoadKinds.lineLevel(generator, false,
						Math.floorDiv(originZ + lines[i], 5));
				if (westEastLevel[i] < 1 && crossesWorks(lines[i], false))
					westEastLevel[i] = 1;
			}
			for (int x = 0; x < Width; x++)
				for (int z = 0; z < Width; z++) {
					int onNorthSouth = x == 2 ? 0 : x == 7 ? 1 : -1, onWestEast = z == 2 ? 0 : z == 7 ? 1 : -1;
					if ((onNorthSouth < 0 && onWestEast < 0) || !(platLots[x][z] instanceof RoadLot road)
							|| road.isRoundaboutRoad())
						continue;
					int chunkX = originX + x, chunkZ = originZ + z;
					// a highway's way out is a main road at the least, whatever it crosses (and no more than its own
					// line where it crosses a line that is not built: review, 2026-12-17)
					boolean wayOut = generator.highways != null && generator.highways.exitRoadAt(chunkX, chunkZ);
					int level;
					if (onNorthSouth >= 0 && onWestEast >= 0) {
						boolean northSouth = isRoad(x, z - 1) || isRoad(x, z + 1), westEast = isRoad(x - 1, z) || isRoad(x + 1, z);
						level = northSouth == westEast ? Math.max(northSouthLevel[onNorthSouth], westEastLevel[onWestEast])
								: northSouth ? northSouthLevel[onNorthSouth] : westEastLevel[onWestEast];
					} else
						level = onNorthSouth >= 0 ? northSouthLevel[onNorthSouth] : westEastLevel[onWestEast];
					if (wayOut && level < 1)
						level = 1;
					String tier = me.daddychurchill.CityWorld.worldgen.RoadKinds.tierOf(level);
					if (tier.equals(me.daddychurchill.CityWorld.worldgen.RoadKinds.tier(generator, chunkX, chunkZ)))
						continue;
					if (roadTiers == null)
						roadTiers = new String[Width * Width];
					roadTiers[x * Width + z] = tier;
					platLots[x][z] = road.newLike(this, chunkX, chunkZ);
				}
		} catch (RuntimeException e) {
			generator.reportException("PlatMap.retierRoads FAILED", e);
		}
	}

	/** How far past this platmap's edge a line is looked along for the hill or the sea it is about to cross. */
	private static final int WORKS_AHEAD = 3;

	/**
	 * Whether the street line at {@code line} (2 or 7) runs through a tunnel or over water in this platmap, or
	 * leaves it by road with a hill to tunnel or the sea within a few chunks beyond (by the land alone: another
	 * platmap's plan is not read while this one is made).
	 */
	private boolean crossesWorks(int line, boolean northSouth) {
		for (int along = 0; along < Width; along++)
			if (platLots[northSouth ? line : along][northSouth ? along : line] instanceof RoadLot road
					&& !road.isRoundaboutRoad() && road.isTunnelOrOverWater(generator))
				return true;
		for (int end : new int[] { 0, Width - 1 }) {
			if (!(platLots[northSouth ? line : end][northSouth ? end : line] instanceof RoadLot))
				continue;
			for (int ahead = 1; ahead <= WORKS_AHEAD; ahead++) {
				int along = end == 0 ? -ahead : Width - 1 + ahead;
				int chunkX = originX + (northSouth ? line : along), chunkZ = originZ + (northSouth ? along : line);
				if (RoadLot.overWater(generator, chunkX, chunkZ) || me.daddychurchill.CityWorld.Support.HeightInfo
						.getHeightsFast(generator, (chunkX << 4) + 8, (chunkZ << 4) + 8).getMaxHeight() > generator.streetLevel + 9)
					return true;
			}
		}
		return false;
	}

	public double getNaturePercent() {
		return naturalPlats / (Width * Width) + generator.getSettings().ruralnessLevel;
	}

	public Odds getOddsGenerator() {
		return generator.shapeProvider.getMacroOddsGeneratorAt(originX, originZ);
	}

	public Odds getChunkOddsGenerator(SupportBlocks chunk) {
		return generator.shapeProvider.getMicroOddsGeneratorAt(chunk.sectionX, chunk.sectionZ);
	}

	public Odds getChunkOddsGenerator(int chunkX, int chunkZ) {
		return generator.shapeProvider.getMicroOddsGeneratorAt(chunkX, chunkZ);
	}

	public void generateChunk(InitialBlocks chunk, BiomeGrid biomes) {

		// depending on the platchunk's type render a layer
		int platX = chunk.sectionX - originX;
		int platZ = chunk.sectionZ - originZ;

		PlatLot platlot = platLots[platX][platZ];
		if (platlot != null) {

//			if (chunk.sectionX != platlot.getChunkX() || chunk.sectionZ != platlot.getChunkZ())
//				generator.reportFormatted("!!!!!1! Wrong chunk [%d, %d] for Platlot [%d, %d]", chunk.sectionX, chunk.sectionZ, platlot.getChunkX(), platlot.getChunkZ());

			// do what we came here for (the world's look on the thread: see MaterialTags.enterLook)
			CityWorldGenerator.Dealt zone = CityWorldGenerator.enterZone(generator.kindAt(originX, originZ)); // (first: the look is its)
			String look = MaterialTags.enterLook(generator);
			String district = Palettes.enterDistrict(Palettes.districtOf(this));
			try {
				platlot.generateChunk(generator, this, chunk, biomes, context, platX, platZ);
			} finally {
				MaterialTags.exitLook(look);
				Palettes.exitDistrict(district);
				CityWorldGenerator.exitZone(zone);
			}
		}
	}

	public void generateBlocks(RealBlocks chunk) {

		// depending on the platchunk's type render a layer
		int platX = chunk.sectionX - originX;
		int platZ = chunk.sectionZ - originZ;
		PlatLot platlot = platLots[platX][platZ];
		if (platlot != null) {

			// do what we came here for
			CityWorldGenerator.Dealt zone = CityWorldGenerator.enterZone(generator.kindAt(originX, originZ)); // (first: the look is its)
			String look = MaterialTags.enterLook(generator);
			String district = Palettes.enterDistrict(Palettes.districtOf(this));
			try {
				platlot.generateBlocks(generator, this, chunk, context, platX, platZ);
				BuildingSigns.apply(generator, this, chunk, platX, platZ); // its name on the wall, before a pack's pieces
				DeskPlates.apply(generator, chunk); // and who sits at the desks in it
				// last, once the lot (and any subclass after it) has drawn everything: what a pack places here
				me.daddychurchill.CityWorld.worldgen.Spawns.apply(generator, this, platlot, chunk);
			} finally {
				MaterialTags.exitLook(look);
				Palettes.exitDistrict(district);
				CityWorldGenerator.exitZone(zone);
			}
		}
	}

	public int getNumberOfRoads() {
		int result = 0;
		for (int x = 0; x < Width; x++) {
			for (int z = 0; z < Width; z++) {
				if (platLots[x][z] != null && platLots[x][z].style == LotStyle.ROAD)
					result++;
			}
		}
		return result;
	}

	public PlatLot getLot(int x, int z) {
		if (inBounds(x, z))
			return platLots[x][z];
		else
			return null;
	}

	public PlatLot getMapLot(int chunkX, int chunkZ) throws IndexOutOfBoundsException {
		int platX = chunkX - originX;
		int platZ = chunkZ - originZ;

		// range check
		if (inBounds(platX, platZ))
			return platLots[platX][platZ];
		else
			throw new IndexOutOfBoundsException("Location specified is not in this PlatMap");
	}

	public boolean inBounds(int x, int z) {
		return x >= 0 && x < Width && z >= 0 && z < Width;
	}

	public boolean isEmptyLot(int x, int z) {
		if (inBounds(x, z))
			return platLots[x][z] == null;
		else
			return true;
	}

	public boolean isEmptyLots(int x, int z, int width, int length) {
		for (int a = x; a < x + width; a++)
			for (int b = z; b < z + length; b++)
				if (!isEmptyLot(a, b))
					return false;
		return true;
	}

	/**
	 * True when a whole run of lots is claimable by a schematic: each lot is either empty or plain
	 * nature filler ({@link LotStyle#NATURE}). This is what {@link #placeSpecificClip} tests instead of
	 * {@link #isEmptyLots} — on a nature/ocean platmap the pre-road survey has already planted a
	 * {@code NatureLot} in every hole by the time the post-road schematic pass runs, so an
	 * empty-only check finds nowhere to go and no wild/ocean build ever lands. Nature filler is just
	 * "wild terrain here" and is safe to overwrite; roads, buildings, and other schematics (all
	 * non-NATURE styles) are not, and stay protected.
	 */
	public boolean isNaturalLots(int x, int z, int width, int length) {
		for (int a = x; a < x + width; a++)
			for (int b = z; b < z + length; b++)
				if (!isNaturalLot(a, b))
					return false;
		return true;
	}

	// Per-lot terrain summary (max surface Y, buildable?), sampled lazily and memoised so the
	// schematic-placement footprint tests never resample the same lot. The ocean scan tests all 100
	// positions and their footprints overlap heavily, so without this it re-ran
	// HeightInfo.getHeightsFaster (5 noise samples, uncached) for the same lots over and over. Lazy
	// per-lot (not an eager 100-lot grid) so land platmaps, which only probe a handful of random
	// positions, never pay to sample lots they don't look at. Single-threaded per platmap (the whole
	// plan runs in the PlatMap constructor), so no synchronisation is needed.
	private int[][] lotMaxH;
	private byte[][] lotClass; // 0 = not sampled, 1 = buildable, 2 = not buildable

	private void sampleLot(CityWorldGenerator generator, int lx, int lz) {
		if (lotClass == null) {
			lotMaxH = new int[Width][Width];
			lotClass = new byte[Width][Width];
		}
		if (lotClass[lx][lz] != 0)
			return;
		int bx = (originX + lx) * SupportBlocks.sectionBlockWidth;
		int bz = (originZ + lz) * SupportBlocks.sectionBlockWidth;
		HeightInfo h = HeightInfo.getHeightsFaster(generator, bx, bz);
		lotMaxH[lx][lz] = h.getMaxHeight();
		lotClass[lx][lz] = (byte) (h.getState() == AbstractYs.HeightState.BUILDING ? 1 : 2);
	}

	private int lotMax(CityWorldGenerator generator, int lx, int lz) {
		sampleLot(generator, lx, lz);
		return lotMaxH[lx][lz];
	}

	private boolean lotBuildable(CityWorldGenerator generator, int lx, int lz) {
		sampleLot(generator, lx, lz);
		return lotClass[lx][lz] == 1;
	}

	/**
	 * True when a run of lots is claimable by an oversized civic landmark: each lot is empty, nature
	 * filler, or a road. Schematics place before the generator's own buildings but after the road grid,
	 * and a build more than a handful of chunks wide can never find a run the road grid doesn't cross —
	 * a 9×5 cathedral fits nowhere clear. As a last resort such a build may claim a flat spot over the
	 * roads (they dead-end at its wall); it still may not sit on another schematic ({@code STRUCTURE}).
	 */
	public boolean isClaimableLots(int x, int z, int width, int length) {
		for (int a = x; a < x + width; a++)
			for (int b = z; b < z + length; b++) {
				if (!inBounds(a, b))
					return false;
				PlatLot lot = platLots[a][b];
				if (lot != null && lot.style != LotStyle.NATURE && lot.style != LotStyle.ROAD)
					return false;
				// (never a highway between towns, nor the street that joins it to the town: worldgen/CountryHighways)
				if (lot != null && lot.style == LotStyle.ROAD && generator.countryHighways != null
						&& generator.countryHighways.roadOn(originX + a, originZ + b))
					return false;
			}
		return true;
	}

	public boolean isInnerReallyEmptyLot(int centerX, int centerZ) {
		if (centerX >= 1 && centerX < Width - 1 && centerZ >= 1 && centerZ < Width - 1) {
			for (int x = centerX - 1; x < centerX + 2; x++) {
				for (int z = centerZ - 1; z < centerZ + 2; z++) {
					if (platLots[x][z] != null)
						return false;
				}
			}
			return true;
		} else
			return false;
	}

	public boolean isNaturalLot(int x, int z) {
		if (inBounds(x, z))
			return platLots[x][z] == null || platLots[x][z].style == LotStyle.NATURE;
		else
			return true;
	}

	public boolean isStructureLot(int x, int z) {
		if (inBounds(x, z))
			return platLots[x][z] != null && platLots[x][z].style == LotStyle.STRUCTURE;
		else
			return false;
	}

	public boolean isExistingRoad(int x, int z) {
		if (inBounds(x, z))
			return isRoad(x, z);
		else
			return false;
	}

	/** Does the lot at platmap {@code x, z} have a road (or roundabout) on any of its four sides. */
	public boolean frontsRoad(int x, int z) {
		return isExistingRoad(x - 1, z) || isExistingRoad(x + 1, z) || isExistingRoad(x, z - 1) || isExistingRoad(x, z + 1);
	}

	protected boolean isRoad(int x, int z) {
		PlatLot current = platLots[x][z];
		return current != null && (current.style == LotStyle.ROAD || current.style == LotStyle.ROUNDABOUT);
	}

	public void recycleLot(int x, int z) {

		// if it is not natural, make it so
		PlatLot current = platLots[x][z];
//		if (current != null && current.getChunkX() == 21 && current.getChunkZ() == -22) {
//			generator.reportMessage("#####>>>>> recycling it");
//			generator.reportMessage(".....>>>>> from = " + current.toString());
//			try {
//				throw new Exception();
//			} catch (Exception e) {
//				e.printStackTrace();
//			}
//		} else if (this.originX + x == 21 && this.originZ + z == -22) {
//			generator.reportMessage("#####>>>>> recycled it");
//			try {
//				throw new Exception();
//			} catch (Exception e) {
//				e.printStackTrace();
//			}
//		}

		// put nature there
		if (current == null || current.style != LotStyle.NATURE) {
//			if (this.originX + x == 21 && this.originZ + z == -22) 
//				generator.reportMessage(".....>>>>> planting nature");

			// place nature
			platLots[x][z] = generator.shapeProvider.createNaturalLot(generator, this, x, z);
			naturalPlats++;
		}
	}

	// ⚠ paveLot writes platLots[][] DIRECTLY rather than going through setLot, so it needs its own
	// structure check — gating setLot alone would leave roads driving straight through a reservation
	// while the buildings politely stepped around it.
	public void paveLot(int x, int z, boolean roundaboutPart) {
		paveLot(x, z, roundaboutPart, false);
	}

	/**
	 * {@link #paveLot(int, int, boolean)}, where {@code overStructures} paves a chunk a structure's forecast has
	 * reserved all the same (8.0: a highway between towns, worldgen/CountryHighways, which leaves the structure out
	 * instead). Ground another mod reserved is never paved.
	 */
	public void paveLot(int x, int z, boolean roundaboutPart, boolean overStructures) {
		if (generator.getSettings().inRoadRange(originX + x, originZ + z)
				&& !(overStructures ? generator.reservedSites != null && generator.reservedSites.isReservedFromRoads(originX + x, originZ + z)
						: generator.isReservedFromRoads(originX + x, originZ + z))
				&& (platLots[x][z] == null || roundaboutPart || platLots[x][z].style != LotStyle.ROAD)) {

			// remember the old one
			PlatLot oldLot = platLots[x][z];

			// clear it please
			emptyLot(x, z);

			// place the lot
			platLots[x][z] = generator.shapeProvider.createRoadLot(generator, this, x, z, roundaboutPart, oldLot);
		}
	}

	public boolean setLot(int x, int z, PlatLot lot) {
		if (lot == null) {
			emptyLot(x, z);
			return true;
		} else {
//			if (lot.getChunkX() == 21 && lot.getChunkZ() == -22)
//				generator.reportMessage("#####>>>>> setting it");

			// The structure check belongs HERE, not in isPlaceableAt: all four overrides of that method
			// (RoadLot, RoundaboutCenterLot, ConstructLot, ClipboardLot) substitute their own range gate
			// and none of them call super, so a reservation checked there would be silently ignored by
			// everything except plain building lots. Every built lot passes through this one line.
			boolean result = lot.isPlaceableAt(generator, originX + x, originZ + z)
					&& !generator.isStructureReserved(originX + x, originZ + z)
					&& (lot instanceof me.daddychurchill.CityWorld.Plats.River.QuaysideLot
							|| !generator.shapeProvider.refusesLotAt(originX + x, originZ + z));
			if (result) {

				// clear it please
				emptyLot(x, z);

//				if (lot.getChunkX() == 21 && lot.getChunkZ() == -22) {
//					generator.reportMessage(".....>>>>> set it = " + lot.toString());
//					generator.reportMessage(".....>>>>> average = " + lot.getAverageY());
//					try {
//						throw new Exception();
//					} catch (Exception e) {
//						e.printStackTrace();
//					}
//				}

				// place the lot
				platLots[x][z] = lot;
			}
			return result;
		}
	}

	public void emptyLot(int x, int z) {

		// keep track of the nature count
		PlatLot current = platLots[x][z];
		if (current != null) {
			if (current.style == LotStyle.NATURE)
				naturalPlats--;

//			if (current.getChunkX() == 21 && current.getChunkZ() == -22) {
//				generator.reportMessage("#####>>>>> emptied it");
//				generator.reportMessage(".    >>>>> was = " + current.toString());
//				generator.reportMessage(".....>>>>> average = " + current.getAverageY());
//				try {
//					throw new Exception();
//				} catch (Exception e) {
//					e.printStackTrace();
//				}
//			}

			// empty this one out
			platLots[x][z] = null;
		}
	}

	public boolean isTrulyIsolatedLot(int x, int z) {

		// check each neighbor to see if it is also trulyIsolated
		for (int lotX = x - 1; lotX < x + 2; lotX++) {
			for (int lotZ = z - 1; lotZ < z + 2; lotZ++) {
				if (lotX != x && lotZ != z) {
					PlatLot neighbor = getLot(lotX, lotZ);
					if (neighbor != null && neighbor.trulyIsolated)
						return false;
				}
			}
		}

		// all done
		return true;
	}

	/**
	 * Which of this platmap's four INNER road stretches are left out: {north, south, west, east}, the stretches
	 * between its own intersections (north is the one along the northern intersections' row). Upstream meant roads
	 * to go missing ({@code oddsOfMissingRoad}, "likely" for lowrise and rural districts) and never wired it up, so
	 * every district was the same grid of 4x4 blocks. Only inner stretches, because the planner never looks at a
	 * neighbour platmap: a stretch that crosses into one must be decided the same way on both sides.
	 */
	private boolean[] missingRoads = new boolean[4];

	private void rollMissingRoads() {
		missingRoads = new boolean[4];
		// (the district's own odds, by the world's share of them: roads.kinds.missingStreets, 1 unless set)
		double odds = context == null ? 0 : Math.min(1.0, context.oddsOfMissingRoad * generator.getSettings().missingStreets);
		if (odds <= 0)
			return; // no roll at all, so a district that keeps its roads plans exactly as before
		// a stream of its own: the platmap's own odds would repeat the rolls populateMap makes next
		Odds roll = new Odds(getOddsGenerator().getRandomLong() ^ 0x0DD50F3155L);
		int lo = RoadLot.PlatMapRoadInset - 1, hi = Width - RoadLot.PlatMapRoadInset;
		int[][] ends = { { lo, lo, hi, lo }, { lo, hi, hi, hi }, { lo, lo, lo, hi }, { hi, lo, hi, hi } };
		int missing = 0;
		for (int i = 0; i < 4; i++) {
			boolean drop = roll.playOdds(odds);
			if (!drop || missing >= 2)
				continue;
			// only a plain street: both ends and the whole stretch still unclaimed, both ends buildable ground (a
			// bridge or tunnel end paves itself from the other branch of placeIntersection)
			int x0 = ends[i][0], z0 = ends[i][1], x1 = ends[i][2], z1 = ends[i][3];
			boolean clear = true;
			for (int x = x0; x <= x1; x++)
				for (int z = z0; z <= z1; z++)
					clear &= isEmptyLot(x, z);
			clear &= HeightInfo.isBuildableAt(generator, (originX + x0) * SupportBlocks.sectionBlockWidth,
					(originZ + z0) * SupportBlocks.sectionBlockWidth)
					&& HeightInfo.isBuildableAt(generator, (originX + x1) * SupportBlocks.sectionBlockWidth,
							(originZ + z1) * SupportBlocks.sectionBlockWidth);
			// a main road runs on through (8.0, worldgen/RoadKinds): only side streets go missing
			if (clear && generator.roadKinds && !me.daddychurchill.CityWorld.worldgen.RoadKinds.SIDE.equals(
					me.daddychurchill.CityWorld.worldgen.RoadKinds.tier(generator, originX + (x0 + x1) / 2, originZ + (z0 + z1) / 2)))
				clear = false;
			if (clear) {
				missingRoads[i] = true;
				missing++;
			}
		}
	}

	public void populateRoads() {
		roadsPopulated = true;
		rollMissingRoads();

		// place the big four
		placeIntersection(RoadLot.PlatMapRoadInset - 1, RoadLot.PlatMapRoadInset - 1);
		placeIntersection(RoadLot.PlatMapRoadInset - 1, Width - RoadLot.PlatMapRoadInset);
		placeIntersection(Width - RoadLot.PlatMapRoadInset, RoadLot.PlatMapRoadInset - 1);
		placeIntersection(Width - RoadLot.PlatMapRoadInset, Width - RoadLot.PlatMapRoadInset);

		// Vanilla land with highways (7.0): the street a highway leaves by is paved from the city's centre line to its
		// edge whatever this district would have done there (a stretch left out, a farm, a house). The gate is decided
		// from the sites alone (Highways.gate) and the city conforms to it: finding a street in the PLAN instead meant
		// planning the far city, which held a world's spawn area for a minute. Before the buildings, so they step round
		// it like any street; a structure's reservation still wins (paveLot).
		var highways = generator.highways;
		if (highways != null)
			for (int x = 0; x < Width; x++)
				for (int z = 0; z < Width; z++)
					// not a roundabout's centre: its ring is the street already, and paving the centre left the ring
					// round a plain crossroads (the owner's Earth, 2026-11-23: five in a row along one exit street)
					if (highways.exitRoadAt(originX + x, originZ + z)
							&& !(platLots[x][z] != null && platLots[x][z].style == LotStyle.ROUNDABOUT))
						paveLot(x, z, false);
	}

	public void validateRoads() {

		// An island's streets need not lead anywhere else — see ShapeProvider.keepsIsolatedRoads.
		if (generator.shapeProvider.keepsIsolatedRoads())
			return;

		// any roads leading out?
		if (!(isRoad(0, RoadLot.PlatMapRoadInset - 1) || isRoad(0, Width - RoadLot.PlatMapRoadInset)
				|| isRoad(Width - 1, RoadLot.PlatMapRoadInset - 1)
				|| isRoad(Width - 1, Width - RoadLot.PlatMapRoadInset) || isRoad(RoadLot.PlatMapRoadInset - 1, 0)
				|| isRoad(Width - RoadLot.PlatMapRoadInset, 0) || isRoad(RoadLot.PlatMapRoadInset - 1, Width - 1)
				|| isRoad(Width - RoadLot.PlatMapRoadInset, Width - 1))) {

			// reclaim all of the silly roads
			for (int x = 0; x < Width; x++) {
				for (int z = 0; z < Width; z++) {
					if (isRoad(x, z))
						recycleLot(x, z);
				}
			}

		} else {

			// TODO any other validation?
		}
	}

	protected void placeIntersection(int x, int z) {
		boolean roadToNorth = false, roadToSouth = false, roadToEast = false, roadToWest = false, roadHere = false;
		assert (generator.getSettings() != null && generator.shapeProvider != null && context != null);

		// is there a road here?
		if (isEmptyLot(x, z)) {

			// are there roads from here?
			roadToNorth = isRoadTowards(x, z, 0, -5);
			roadToSouth = isRoadTowards(x, z, 0, 5);
			roadToEast = isRoadTowards(x, z, 5, 0);
			roadToWest = isRoadTowards(x, z, -5, 0);

			// less any inner stretch this platmap leaves out (rollMissingRoads)
			int lo = RoadLot.PlatMapRoadInset - 1, hi = Width - RoadLot.PlatMapRoadInset;
			if (z == lo && missingRoads[0]) {
				if (x == lo) roadToEast = false;
				if (x == hi) roadToWest = false;
			}
			if (z == hi && missingRoads[1]) {
				if (x == lo) roadToEast = false;
				if (x == hi) roadToWest = false;
			}
			if (x == lo && missingRoads[2]) {
				if (z == lo) roadToSouth = false;
				if (z == hi) roadToNorth = false;
			}
			if (x == hi && missingRoads[3]) {
				if (z == lo) roadToSouth = false;
				if (z == hi) roadToNorth = false;
			}

			// is there a need for this intersection?
			if (roadToNorth || roadToSouth || roadToEast || roadToWest) {

				// are the odds in favor of a roundabout? AND..
				// are all the surrounding chunks empty (connecting roads shouldn't be there
				// yet)
//				generator.reportMessage("Roundabout? " + generator.settings.includeRoundabouts + ", odds: " + context.oddsOfRoundAbouts + " context: " + context.toString());
				if (generator.getSettings().includeRoundabouts && generator.getSettings().inCityRange(originX + x, originZ + z)
						&& generator.shapeProvider.isRoundaboutAt(originX + x, originZ + z, context.oddsOfRoundAbouts)
						&&

						isEmptyLot(x - 1, z - 1) && isEmptyLot(x - 1, z) && isEmptyLot(x - 1, z + 1)
						&& isEmptyLot(x, z - 1) && isEmptyLot(x, z + 1) && isEmptyLot(x + 1, z - 1)
						&& isEmptyLot(x + 1, z) && isEmptyLot(x + 1, z + 1)) {

					paveLot(x - 1, z - 1, true);
					paveLot(x - 1, z, true);
					paveLot(x - 1, z + 1, true);

					paveLot(x, z - 1, true);
					// pass the LOT-LOCAL x,z (like createRoadLot/paveLot) — createRoundaboutStatueLot adds
					// platmap.originX itself. Passing originX+x here double-counted the origin, so the statue
					// ClipboardLot's chunkX was ~2x off and its build pasted ~1900 blocks away, off-chunk,
					// clipped to nothing — the "empty roundabout" (fountains survived: they use local coords).
					setLot(x, z, generator.shapeProvider.createRoundaboutStatueLot(generator, this, x, z));
					paveLot(x, z + 1, true);

					paveLot(x + 1, z - 1, true);
					paveLot(x + 1, z, true);
					paveLot(x + 1, z + 1, true);

					// place the intersection then
				} else {
					roadHere = true;
				}
			}

			// now figure out if we are within a bridge/tunnel
		} else {

			// are there roads from here?
			if (spansBridge(bridgeDistance(x, z, 0, -5), bridgeDistance(x, z, 0, 5))) {
				roadToNorth = true;
				roadToSouth = true;
				roadHere = true;

			} else if (spansBridge(bridgeDistance(x, z, 5, 0), bridgeDistance(x, z, -5, 0))) {
				roadToEast = true;
				roadToWest = true;
				roadHere = true;
			}
		}

		// now place any remaining roads we need
		if (roadHere)
			paveLot(x, z, false);
		if (roadToNorth) {
			paveLot(x, z - 1, false);
			paveLot(x, z - 2, false);
		}
		if (roadToSouth) {
			paveLot(x, z + 1, false);
			paveLot(x, z + 2, false);
		}
		if (roadToEast) {
			paveLot(x + 1, z, false);
			paveLot(x + 2, z, false);
		}
		if (roadToWest) {
			paveLot(x - 1, z, false);
			paveLot(x - 2, z, false);
		}
	}

	private boolean isRoadTowards(int x, int z, int deltaX, int deltaZ) {

		// is this a "real" spot?
		boolean result = HeightInfo.isBuildableAt(generator, (originX + x + deltaX) * SupportBlocks.sectionBlockWidth,
				(originZ + z + deltaZ) * SupportBlocks.sectionBlockWidth);

		// if this isn't a buildable spot, is there a bridge or tunnel that gets us
		// there?
		if (!result)
			result = isBridgeTowards(x, z, deltaX, deltaZ);

		// report back
		return result;
	}

	public boolean isBridgeTowardsNorth(int x, int z) {
		return isBridgeTowards(x, z, 0, -5);
	}

	public boolean isBridgeTowardsSouth(int x, int z) {
		return isBridgeTowards(x, z, 0, 5);
	}

	public boolean isBridgeTowardsWest(int x, int z) {
		return isBridgeTowards(x, z, -5, 0);
	}

	public boolean isBridgeTowardsEast(int x, int z) {
		return isBridgeTowards(x, z, 5, 0);
	}

	private boolean isBridgeTowards(int x, int z, int deltaX, int deltaZ) {
		return bridgeDistance(x, z, deltaX, deltaZ) >= 0;
	}

	/**
	 * Whether a spot in mid-crossing is part of a bridge: a bank each way, and the whole crossing within the
	 * shape's reach. The total, not each side: with a per-side limit the middle of a too-long gap still saw
	 * both banks and paved itself, while the ends (rightly) did not — an orphan stretch of bridge in the void.
	 */
	private boolean spansBridge(int oneWay, int otherWay) {
		return oneWay >= 0 && otherWay >= 0
				&& (long) oneWay + otherWay <= generator.shapeProvider.getMaxBridgeReach();
	}

	/** Chunks from here to the far bank of a bridge/tunnel in that direction, or -1 when there is none in reach. */
	private int bridgeDistance(int x, int z, int deltaX, int deltaZ) {

		// how far do we go?
		int offsetX = deltaX * SupportBlocks.sectionBlockWidth;
		int offsetZ = deltaZ * SupportBlocks.sectionBlockWidth;

		// where do we test?
		int chunkX = (originX + x) * SupportBlocks.sectionBlockWidth;
		int chunkZ = (originZ + z) * SupportBlocks.sectionBlockWidth;

		// what is the polarity of this spot
		boolean originPolarity = generator.shapeProvider.getBridgePolarityAt(chunkX, chunkZ);
		boolean currentPolarity = originPolarity;

		// short cut things a bit by looking for impossible things (polarity doesn't
		// match the delta values)
		if (originPolarity) {
			if (deltaX != 0)
				return -1;
		} else {
			if (deltaZ != 0)
				return -1;
		}

		// keep searching in the delta direction until polarity shifts
		int reach = generator.shapeProvider.getMaxBridgeReach();
		int travelled = 0;
		while (originPolarity == currentPolarity) {

			// move it along a bit
			chunkX += offsetX;
			chunkZ += offsetZ;

			// Upstream's TODO ("should test for a maximum length of bridge/tunnel"), answered only where it
			// bites: over an overworld sea a long bridge is a feature, over the End's void it is a road to
			// nowhere forty chunks long (measured 2026-09-17). Unlimited everywhere else, so no plan changes.
			travelled += Math.abs(deltaX) + Math.abs(deltaZ);
			if (travelled > reach)
				return -1;

			// keep going as long it is the same polarity
			currentPolarity = generator.shapeProvider.getBridgePolarityAt(chunkX, chunkZ);

			// did we found a "real" spot and the polarity is still the same
			if (currentPolarity == originPolarity && HeightInfo.isBuildableAt(generator, chunkX, chunkZ))
				return travelled;
		}

		// we have failed to find a real bridge/tunnel
		return -1;
	}

	private final static int maxPlaceTries = 16;

	/**
	 * Site a build whose .yml names a {@code Driveway}: every turn and mirror the schematic allows, at every
	 * position of the platmap, is scored by whether a driveway cell on the build's edge faces a chunk of road
	 * (roads are planned before schematics, so the platmap's own roads are known; a road just over the
	 * platmap's edge is not, and does not count). One fit is picked by the dice. Only the cells on the edge
	 * matter here: the road drops its kerb and the lot paves the gap at decoration ({@link ClipboardLot}).
	 *
	 * @return false when no turn at any position faces a road
	 */
	/**
	 * A road a build's driveway may be turned to face: any road, and in a world made with 8.0 or later not a
	 * street in a tunnel or over water (a bridge, its ramp, a deck on piles), which has a wall or a parapet where
	 * the drive would join. By the land alone, since this is asked while the platmap is planned.
	 */
	private boolean isRoadForADrive(int x, int z) {
		if (!isExistingRoad(x, z))
			return false;
		return !generator.roadKinds
				|| !(getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.RoadLot road && road.isTunnelOrOverWater(generator));
	}

	private boolean placeClipByDriveway(CityWorldGenerator generator, Odds odds, Clipboard clip) {
		java.util.List<Object[]> fits = new java.util.ArrayList<>();
		for (net.minecraft.world.level.block.Rotation rotation : Clipboard.ROTATIONS) {
			java.util.List<net.minecraft.world.level.block.Mirror> mirrors = new java.util.ArrayList<>();
			mirrors.add(net.minecraft.world.level.block.Mirror.NONE);
			if (clip.flipableZ)
				mirrors.add(net.minecraft.world.level.block.Mirror.LEFT_RIGHT);
			if (clip.flipableX)
				mirrors.add(net.minecraft.world.level.block.Mirror.FRONT_BACK);
			int chunksX = clip.footprintChunkX(rotation);
			int chunksZ = clip.footprintChunkZ(rotation);
			int rotSizeX = Clipboard.swapsFootprint(rotation) ? clip.sizeZ : clip.sizeX;
			int rotSizeZ = Clipboard.swapsFootprint(rotation) ? clip.sizeX : clip.sizeZ;
			int offX = (chunksX * 16 - rotSizeX) / 2, offZ = (chunksZ * 16 - rotSizeZ) / 2; // the build centred in its footprint
			for (net.minecraft.world.level.block.Mirror mirror : mirrors) {
				java.util.List<int[]> cells = clip.drivewayCells(rotation, mirror);
				for (int px = 0; px <= PlatMap.Width - chunksX; px++)
					for (int pz = 0; pz <= PlatMap.Width - chunksZ; pz++) {
						if (!isNaturalLots(px, pz, chunksX, chunksZ)
								|| !footprintBuildable(generator, px, pz, chunksX, chunksZ)
								|| !footprintInBiome(generator, clip, px, pz, chunksX, chunksZ))
							continue;
						boolean faces = false;
						for (int[] c : cells) {
							if (c[0] == 0 && isRoadForADrive(px - 1, pz + (offZ + c[1]) / 16)
									|| c[0] == rotSizeX - 1 && isRoadForADrive(px + chunksX, pz + (offZ + c[1]) / 16)
									|| c[1] == 0 && isRoadForADrive(px + (offX + c[0]) / 16, pz - 1)
									|| c[1] == rotSizeZ - 1 && isRoadForADrive(px + (offX + c[0]) / 16, pz + chunksZ)) {
								faces = true;
								break;
							}
						}
						if (faces)
							fits.add(new Object[] { px, pz, rotation, mirror });
					}
			}
		}
		if (fits.isEmpty())
			return false;
		Object[] pick = fits.get(odds.getRandomInt(fits.size()));
		placeSpecificClip(generator, odds, clip, (Integer) pick[0], (Integer) pick[1],
				(net.minecraft.world.level.block.Rotation) pick[2], (net.minecraft.world.level.block.Mirror) pick[3]);
		return true;
	}

	/**
	 * Whether a build may stand here by its .yml's {@code Biome:} line: the biome at the centre chunk of its
	 * footprint is one it names. A build with no such line fits anywhere, and nothing is looked up for it.
	 */
	public boolean footprintInBiome(CityWorldGenerator generator, Clipboard clip, int px, int pz, int chunksX,
			int chunksZ) {
		if (clip.biomes.isAny())
			return true;
		return clip.biomes.matches(generator.buildingBiomeAt(originX + px + chunksX / 2, originZ + pz + chunksZ / 2));
	}

	/**
	 * Try to drop a schematic somewhere in this platmap: pick random spots until one is a run of
	 * empty lots big enough for the clip's footprint, then fill that run with {@link ClipboardLot}s.
	 * Gives up quietly after {@link #maxPlaceTries} misses — a full platmap simply gets no building.
	 */
	/**
	 * As {@link #placeSpecificClip(CityWorldGenerator, Odds, Clipboard)}, but every place the build could stand is
	 * looked at, turned one way and then the other, and one of them is taken: for a district filled from
	 * schematics (settings world.schematics "only", 7.4), where a few random tries would leave lots that fit.
	 */
	public boolean placeClipScanning(CityWorldGenerator generator, Odds odds, Clipboard clip) {
		if (clip.ocean)
			return placeSpecificClip(generator, odds, clip);
		if (!clip.driveways.isEmpty() && placeClipByDriveway(generator, odds, clip))
			return true;
		if (!clip.driveways.isEmpty() && generator.roadKinds)
			return false; // no road for its drive: not built here (see placeSpecificClip)
		net.minecraft.world.level.block.Rotation first = Clipboard.ROTATIONS[odds.getRandomInt(4)];
		net.minecraft.world.level.block.Mirror mirror = net.minecraft.world.level.block.Mirror.NONE;
		if (clip.flipableZ && odds.flipCoin())
			mirror = net.minecraft.world.level.block.Mirror.LEFT_RIGHT;
		else if (clip.flipableX && odds.flipCoin())
			mirror = net.minecraft.world.level.block.Mirror.FRONT_BACK;
		for (int turn = 0; turn < 2; turn++) {
			net.minecraft.world.level.block.Rotation rotation = turn == 0 ? first
					: first.getRotated(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
			int chunksX = clip.footprintChunkX(rotation), chunksZ = clip.footprintChunkZ(rotation);
			java.util.List<int[]> valid = new java.util.ArrayList<>();
			for (int px = 0; px <= PlatMap.Width - chunksX; px++)
				for (int pz = 0; pz <= PlatMap.Width - chunksZ; pz++)
					if (isNaturalLots(px, pz, chunksX, chunksZ) && footprintBuildable(generator, px, pz, chunksX, chunksZ)
							&& footprintInBiome(generator, clip, px, pz, chunksX, chunksZ))
						valid.add(new int[] { px, pz });
			if (!valid.isEmpty()) {
				int[] pick = valid.get(odds.getRandomInt(valid.size()));
				placeSpecificClip(generator, odds, clip, pick[0], pick[1], rotation, mirror);
				return true;
			}
		}
		return false;
	}

	public boolean placeSpecificClip(CityWorldGenerator generator, Odds odds, Clipboard clip) {
		// A build with a driveway (a forecourt, a car park, a drive) is turned and sited so that the driveway
		// meets one of this platmap's roads. Where no site and turn of the platmap manages that, a world made
		// before 8.0 lets it take its chances like any other build (and its driveway then meets whatever is
		// there); from 8.0 it is not built in this district at all (owner, 2026-12-19, of a gas station whose
		// only road was a bridge: "if they have no non-bridge roads dont place that building").
		if (!clip.driveways.isEmpty() && !clip.ocean) {
			if (placeClipByDriveway(generator, odds, clip))
				return true;
			if (generator.roadKinds)
				return false;
		}

		// Pick the building's facing once, up front, so the reserved footprint matches the turned
		// shape (a 90/270 turn swaps its X and Z extents) and every footprint chunk shares it. Mirror
		// only along an axis the schematic's .yml marked flippable — an asymmetric build flipped the
		// wrong way reads backwards.
		net.minecraft.world.level.block.Rotation rotation = Clipboard.ROTATIONS[odds.getRandomInt(4)];
		net.minecraft.world.level.block.Mirror mirror = net.minecraft.world.level.block.Mirror.NONE;
		if (clip.flipableZ && odds.flipCoin())
			mirror = net.minecraft.world.level.block.Mirror.LEFT_RIGHT;
		else if (clip.flipableX && odds.flipCoin())
			mirror = net.minecraft.world.level.block.Mirror.FRONT_BACK;

		int chunksX = clip.footprintChunkX(rotation);
		int chunksZ = clip.footprintChunkZ(rotation);

		// An ocean build needs a rare, often multi-chunk patch of genuinely deep sea — 16 random darts
		// almost never hit it, which is why they never appeared. Scan EVERY position, collect the ones
		// that fit, and pick one. Land is abundant, so ordinary builds keep the cheap random search.
		if (clip.ocean) {
			java.util.List<int[]> valid = new java.util.ArrayList<>();
			for (int px = 0; px <= PlatMap.Width - chunksX; px++)
				for (int pz = 0; pz <= PlatMap.Width - chunksZ; pz++)
					if (footprintDeepWater(generator, px, pz, chunksX, chunksZ)
							&& isNaturalLots(px, pz, chunksX, chunksZ)
							&& footprintInBiome(generator, clip, px, pz, chunksX, chunksZ))
						valid.add(new int[] { px, pz });
			if (valid.isEmpty())
				return false;
			int[] pick = valid.get(odds.getRandomInt(valid.size()));
			placeSpecificClip(generator, odds, clip, pick[0], pick[1], rotation, mirror);
			return true;
		}

		// A big land build (a 9x5 cathedral, a 4x4 hospital) has few candidate positions and needs a
		// large contiguous flat-buildable run; the cheap random search almost never lands one — the
		// cathedral placed 0 times in a 12800-block sweep. Scan every position and pick among the fits so
		// it can appear wherever the rare open, flat spot exists. Small builds keep the cheap random dart.
		// A build limited to some biomes (its .yml's Biome:) is scanned for too: where the platmap straddles a biome
		// edge, random darts would mostly land on the wrong side.
		if (chunksX * chunksZ >= 12 || !clip.biomes.isAny()) {
			java.util.List<int[]> valid = new java.util.ArrayList<>();
			for (int px = 0; px <= PlatMap.Width - chunksX; px++)
				for (int pz = 0; pz <= PlatMap.Width - chunksZ; pz++)
					if (isNaturalLots(px, pz, chunksX, chunksZ)
							&& footprintBuildable(generator, px, pz, chunksX, chunksZ)
							&& footprintInBiome(generator, clip, px, pz, chunksX, chunksZ))
						valid.add(new int[] { px, pz });
			// A very large civic build (a 9×5 cathedral) never finds a clear run: the road grid crosses
			// any span that wide, so an empty-only search comes up empty on every platmap. As a last
			// resort let it claim a flat spot over the roads, so the landmark is at least possible.
			if (valid.isEmpty() && (chunksX >= 6 || chunksZ >= 6))
				for (int px = 0; px <= PlatMap.Width - chunksX; px++)
					for (int pz = 0; pz <= PlatMap.Width - chunksZ; pz++)
						if (isClaimableLots(px, pz, chunksX, chunksZ)
								&& footprintBuildable(generator, px, pz, chunksX, chunksZ)
								&& footprintInBiome(generator, clip, px, pz, chunksX, chunksZ))
							valid.add(new int[] { px, pz });
			if (valid.isEmpty())
				return false;
			int[] pick = valid.get(odds.getRandomInt(valid.size()));
			placeSpecificClip(generator, odds, clip, pick[0], pick[1], rotation, mirror);
			return true;
		}

		for (int attempt = 0; attempt < maxPlaceTries; attempt++) {
			int placeX = odds.getRandomInt(PlatMap.Width - chunksX + 1);
			int placeZ = odds.getRandomInt(PlatMap.Width - chunksZ + 1);
			if (isNaturalLots(placeX, placeZ, chunksX, chunksZ)
					&& footprintBuildable(generator, placeX, placeZ, chunksX, chunksZ)) {
				placeSpecificClip(generator, odds, clip, placeX, placeZ, rotation, mirror);
				return true;
			}
		}
		return false;
	}

	/**
	 * For an ocean build ({@link Clipboard#ocean}): open, genuinely deep water — the whole footprint's
	 * seabed sits well below the surface, so a rig/ship/lighthouse floats at the waterline on its own
	 * legs with clear water beneath. No land or shallows may poke up into it.
	 */
	private boolean footprintDeepWater(CityWorldGenerator generator, int placeX, int placeZ, int chunksX,
			int chunksZ) {
		int sea = generator.seaLevel;
		for (int x = 0; x < chunksX; x++)
			for (int z = 0; z < chunksZ; z++) {
				// The shallowest seabed sample must sit well under the surface — at least 6 blocks, so a
				// hull whose keel is 3-4 blocks down still has clear water beneath and never grounds on the
				// seabed. sea-4 let builds land in near-shore shallows and left a dirt pad around them.
				if (lotMax(generator, placeX + x, placeZ + z) > sea - 6)
					return false;
			}
		return true;
	}

	/**
	 * Whether every lot of a run is ground a building can be levelled onto: none of it below sea level, and
	 * nothing more than {@code maxRise} above the street (the lot's pad fills the dips and the air-out cuts
	 * the rise). Looser than {@link #isBuildableLots}, which wants ground already flat at street level —
	 * what a mall's edge-of-town district seldom has across a mall's footprint.
	 */
	public boolean isLevellableLots(int x, int z, int width, int length, int maxRise) {
		for (int a = x; a < x + width; a++)
			for (int b = z; b < z + length; b++) {
				if (!inBounds(a, b))
					return false;
				int max = lotMax(generator, a, b);
				if (max <= generator.seaLevel || max > generator.streetLevel + maxRise)
					return false;
			}
		return true;
	}

	/** Whether every lot of a run is flat, buildable ground at street level (see {@link #footprintBuildable}). */
	public boolean isBuildableLots(int x, int z, int width, int length) {
		return footprintBuildable(generator, x, z, width, length);
	}

	/**
	 * True only when every lot of the footprint is flat, buildable ground at street level — the same
	 * test the city uses to decide where roads and buildings can sit. Schematics place at street level,
	 * so without this a wild build lands on a mountainside (its foundation pad carves a 40-block dirt
	 * scar into the slope) or in an ocean. It restricts wild builds to the flat lowland patches that
	 * dot the wilderness, which is where a lone landmark belongs anyway.
	 */
	private boolean footprintBuildable(CityWorldGenerator generator, int placeX, int placeZ, int chunksX, int chunksZ) {
		for (int x = 0; x < chunksX; x++)
			for (int z = 0; z < chunksZ; z++)
				if (!lotBuildable(generator, placeX + x, placeZ + z))
					return false;
		return true;
	}

	private void placeSpecificClip(CityWorldGenerator generator, Odds odds, Clipboard clip, int placeX, int placeZ,
			net.minecraft.world.level.block.Rotation rotation, net.minecraft.world.level.block.Mirror mirror) {
		int chunksX = clip.footprintChunkX(rotation);
		int chunksZ = clip.footprintChunkZ(rotation);

		// ⚠ ALL OR NOTHING. setLot rejects a RESERVED chunk one at a time, so a footprint straddling
		// a structure reservation placed only the chunks outside it and silently dropped the rest --
		// the owner found exactly that in game on 2026-09-23: "half a schematic - where the
		// reservation was removed - but it still put a schematics in". A building is not a per-chunk
		// decision. If any chunk of the footprint is spoken for, the site is not available at all.
		for (int x = 0; x < chunksX; x++)
			for (int z = 0; z < chunksZ; z++)
				if (generator.isStructureReserved(originX + placeX + x, originZ + placeZ + z))
					return;

		// One ClipboardLot per chunk of the (already rotated) footprint; each carries its (x, z) offset
		// so it knows which slice of the turned building to paste during decoration.
		for (int x = 0; x < chunksX; x++) {
			for (int z = 0; z < chunksZ; z++) {
				setLot(placeX + x, placeZ + z,
						new ClipboardLot(this, originX + placeX + x, originZ + placeZ + z, clip, x, z,
								PlatLot.LotStyle.STRUCTURE, rotation, mirror));
			}
		}
	}
}
