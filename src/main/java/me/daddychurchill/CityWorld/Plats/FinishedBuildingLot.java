package me.daddychurchill.CityWorld.Plats;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Factories.CurvedWallFactory;
import me.daddychurchill.CityWorld.Factories.InteriorWallFactory;
import me.daddychurchill.CityWorld.Factories.MaterialFactory;
import me.daddychurchill.CityWorld.Factories.MaterialFactory.HorizontalStyle;
import me.daddychurchill.CityWorld.Factories.OutsideNSWallFactory;
import me.daddychurchill.CityWorld.Factories.OutsideWEWallFactory;
import me.daddychurchill.CityWorld.Plats.Urban.ConcreteLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Plugins.StructureInAirProvider;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Mapper;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SurroundingFloors;
import me.daddychurchill.CityWorld.Support.Surroundings;
import me.daddychurchill.CityWorld.Support.Trees;

public abstract class FinishedBuildingLot extends BuildingLot implements me.daddychurchill.CityWorld.Support.PlannedShop {

	protected Material wallMaterial;
	protected Material foundationMaterial;
	protected Material ceilingMaterial;
	protected Material glassMaterial;
	private Material stairMaterial;
	private Material stairPlatformMaterial;
	private Material stairWallMaterial;
	private Material doorMaterial;
	protected Material roofMaterial;

	private MaterialFactory wallsWE;
	private MaterialFactory wallsNS;
	private MaterialFactory wallsCurved;
	private MaterialFactory wallsWEAlt;
	private MaterialFactory wallsNSAlt;
	private MaterialFactory wallsCurvedAlt;

	protected enum WallStyle {
		SAME, ALTFLOORS, ALTINDENT, RANDOM, PENTHOUSE
	}

	protected WallStyle wallStyle;

	private MaterialFactory wallsInterior;

	protected enum RoofStyle {
		FLATTOP, EDGED, PEAK, PEAKS, DUPLOS, BOXTOPS, BOXED, TENT_NORTHSOUTH, TENT_WESTEAST, INSET_BOX, INSET_BOXES,
		RAISED_BOX, RAISED_BOXES, OUTSET_BOX, INSET_RIDGEBOX, INSET_RIDGEBOXES
	}

	// , SLANT_NORTH, SLANT_SOUTH, SLANT_WEST, SLANT_EAST};
	protected enum RoofFeature {
		PLAIN, ANTENNAS, CONDITIONERS, TILE, SKYLIGHT, SKYPEAK, ALTPEAK, ALTPEAK2, SKYLIGHT_NS, SKYLIGHT_WE,
		SKYLIGHT_BOX, SKYLIGHT_TINY, SKYLIGHT_CHECKERS, SKYLIGHT_CROSS, HELIPAD
	}

	protected RoofStyle roofStyle;
	protected RoofFeature roofFeature;

	/**
	 * A building opened up round an atrium (Ed's "TODO Atrium in the middle of 2x2", done the way the mall does it):
	 * shared by every chunk of a connected building. See {@link #atriumCorners}.
	 */
	protected boolean atrium = false;
	private int roofScale;

	protected enum InteriorStyle {
		EMPTY, COLUMNS_ONLY, WALLS_ONLY, COLUMNS_OFFICES, WALLS_OFFICES, RANDOM
	}

	protected InteriorStyle interiorStyle;
	private final double oddsOfAnInteriorDoor = Odds.oddsExtremelyLikely;
	//	protected double oddsOfAnExteriorDoor = Odds.oddsHalvedPrettyLikely;
	protected Material columnMaterial;
	/** A pack's course at each floor line ({@code palette/.../building/trim}); null without one: nothing drawn. */
	protected Material trimMaterial;
	/** A pack's corner posts and roof aerial ({@code palette/.../building/post}); null without one: the usual. */
	protected Material postMaterial;
	private boolean forceNarrowInteriorMode = false;
	private double differentInteriorModes = Odds.oddsUnlikely;
	private Material interiorDoorMaterial;
	protected Material exteriorDoorMaterial;
	/** A garage door for the street bay of an industrial building (see {@link #garageDoorPool}); null = a door. */
	protected Material garageDoorMaterial;
	private int garageDoorHeight = 3;

	protected enum CornerWallStyle {
		EMPTY, FILLED, WOODCOLUMN, STONECOLUMN, FILLEDTHENEMPTY, WOODTHENFILLED, STONETHENFILLED
	}

	protected CornerWallStyle cornerWallStyle;

	private int navLightX = 0;
	private int navLightY = 0;
	private int navLightZ = 0;

	// TODO columns height
	protected boolean rounded; // rounded corners if possible? (only if the insets match)
	protected int insetWallWE;
	protected int insetWallNS;
	protected int insetCeilingWE;
	protected int insetCeilingNS;

	protected enum InsetStyle {
		STRAIGHT, BIGTOSMALL, SMALLTOBIG, UNDULATEIN, UNDULATEOUT
	} // combinations like SmallToUndulating

	/** The order a shape the world's settings leave out is replaced in: the plain stepped tower first. */
	private static final InsetStyle[] SHAPE_ORDER = { InsetStyle.BIGTOSMALL, InsetStyle.UNDULATEIN,
			InsetStyle.SMALLTOBIG, InsetStyle.UNDULATEOUT };

	private static String shapeName(InsetStyle style) {
		return switch (style) {
		case BIGTOSMALL -> "big_to_small";
		case SMALLTOBIG -> "small_to_big";
		case UNDULATEIN -> "undulate_in";
		case UNDULATEOUT -> "undulate_out";
		case STRAIGHT -> "straight";
		};
	}

	/**
	 * 8.2, {@code cities.lots.towerShapes}: the shape a tower rolled if the world allows it, else the first it does
	 * allow, else straight. Applied after the roll, so the dice are thrown as they always were and a world with
	 * every shape listed (as shipped) builds what it built before. For a player who wanted no towers wider at the
	 * top than at the foot (2026-12-27).
	 */
	private static InsetStyle allowedShape(java.util.List<String> allowed, InsetStyle rolled) {
		if (rolled == InsetStyle.STRAIGHT || allowed.contains(shapeName(rolled)))
			return rolled;
		for (InsetStyle style : SHAPE_ORDER)
			if (allowed.contains(shapeName(style)))
				return style;
		return InsetStyle.STRAIGHT;
	}

	protected InsetStyle insetStyle;
	private java.util.List<String> towerShapes;
	protected int insetInsetMidAt;
	protected int insetInsetHighAt;
	protected boolean outsetEffects;
	private int outsetEffectDivisor;

	protected int firstFloorHeight;
	protected int otherFloorHeight;

	/** Whether the building has stairs in the chunk to the north or the west of this one too (Plats/WorkFloors.civic). */
	boolean stairsBefore;

	@Override
	public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
		for (int[] d : new int[][] { { -1, 0 }, { 0, -1 } })
			stairsBefore |= platmap.inBounds(platX + d[0], platZ + d[1])
					&& platmap.getLot(platX + d[0], platZ + d[1]) instanceof FinishedBuildingLot next && isConnected(next)
					&& next.needStairsUp;

		// get connected lots
		SurroundingFloors neighborFloors = getNeighboringFloorCounts(platmap, platX, platZ);

		if (!neighborFloors.adjacentNeighbors() && height > 1) {

			// make sure we don't have needle buildings
			// platmap.generator.reportMessage("Found a skinny tall building");
			return new ConcreteLot(platmap, platmap.originX + platX, platmap.originZ + platZ);

			// if nothing to north/south or west/east then no insets for us
//		} else if ((!neighborFloors.toNorth() && !neighborFloors.toSouth()) ||
//				   (!neighborFloors.toWest() && !neighborFloors.toEast())) {
//
//			// clear insets
//			insetInsetted = false;
		}

		return null;
	}

	/** The platmap this lot is being made in, while its options are worked out (the constructor); null after. */
	private PlatMap optionsFor;

	protected FinishedBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		DataContext context = platmap.context;

		loadMaterials(platmap);

		// calculate the defaults (towerShapes is read by it: set first, a field set after would still be null)
		towerShapes = platmap.generator.getSettings().cities.lots().towerShapes();
		optionsFor = platmap;
		try {
			calculateOptions(context);
		} finally {
			optionsFor = null;
		}
		glassMaterial = Palettes.pick(platmap.generator, Palettes.Part.BUILDING_WINDOW, Palettes.districtOf(platmap), chunkX, chunkZ,
				glassMaterial);

		wallsWE = byPlace(platmap.generator, new OutsideWEWallFactory(chunkOdds, buildingsDecay(platmap.generator)));
		wallsNS = new OutsideNSWallFactory(wallsWE);
		wallsCurved = new CurvedWallFactory(wallsWE);

		wallsWEAlt = byPlace(platmap.generator, new OutsideWEWallFactory(chunkOdds, buildingsDecay(platmap.generator)));
		wallsNSAlt = new OutsideNSWallFactory(wallsWEAlt);
		wallsCurvedAlt = new CurvedWallFactory(wallsWEAlt);
		wallStyle = pickWallStyle();

		wallsInterior = byPlace(platmap.generator, new InteriorWallFactory(chunkOdds, buildingsDecay(platmap.generator)));

		// final validation
		validateOptions();
	}

	/** A wall pattern as this world draws one: in a world made with 8.2 a cell at a time by its place, not by shared dice. */
	protected static MaterialFactory byPlace(CityWorldGenerator generator, MaterialFactory walls) {
		return generator.flatWalls ? walls.byPlace(generator.getWorldSeed()) : walls;
	}

	/** The outside walls' rhythm, given rather than rolled (a building kind's): the main bays and the alternate. */
	protected void setWallFactories(MaterialFactory main, MaterialFactory alt) {
		wallsWE = main;
		wallsNS = new OutsideNSWallFactory(wallsWE);
		wallsCurved = new CurvedWallFactory(wallsWE);
		wallsWEAlt = alt;
		wallsNSAlt = new OutsideNSWallFactory(wallsWEAlt);
		wallsCurvedAlt = new CurvedWallFactory(wallsWEAlt);
		wallStyle = pickWallStyle();
	}

	/** The stair block this building's flights are made of. */
	protected Material stairBlock() {
		return stairMaterial;
	}

	protected void loadMaterials(PlatMap platmap) {

		// what is it made of? (deOre swaps plain stone for a decorative stone on MODERN, so vanilla's ore
		// pass doesn't pepper a stone wall/roof with diorite/dirt blobs)
		var mp = platmap.generator.materialProvider;
		wallMaterial = mp.deOre(mp.itemsSelectMaterial_BuildingWalls.getRandomMaterial(chunkOdds, Material.COBBLESTONE),
				chunkOdds);
		foundationMaterial = mp.deOre(
				mp.itemsSelectMaterial_BuildingFoundation.getRandomMaterial(chunkOdds, Material.COBBLESTONE), chunkOdds);
		ceilingMaterial = mp.deOre(
				mp.itemsSelectMaterial_BuildingCeilings.getRandomMaterial(chunkOdds, Material.COBBLESTONE), chunkOdds);
		roofMaterial = mp.deOre(mp.itemsSelectMaterial_BuildingRoofs.getRandomMaterial(chunkOdds, Material.COBBLESTONE),
				chunkOdds);
		columnMaterial = mp.deOre(
				mp.itemsSelectMaterial_BuildingWalls.getRandomMaterial(chunkOdds, Mapper.getColumnFor(wallMaterial)),
				chunkOdds);
		applyPalettes(platmap, Palettes.Part.BUILDING_WALL, Palettes.Part.BUILDING_FOUNDATION,
				Palettes.Part.BUILDING_FLOOR, Palettes.Part.BUILDING_ROOF, Palettes.Part.BUILDING_COLUMN);
	}

	/**
	 * A pack's per-part palettes over the materials just rolled (Support/Palettes): each part it fills replaces that
	 * material, on dice of its own, so nothing else in the building moves. Before {@code calculateOptions}, so the
	 * stairs and doors derived from the wall follow a replaced wall.
	 */
	protected void applyPalettes(PlatMap platmap, Palettes.Part wall, Palettes.Part foundation, Palettes.Part floor,
			Palettes.Part roof, Palettes.Part column) {
		var generator = platmap.generator;
		String district = Palettes.districtOf(platmap);
		wallMaterial = Palettes.pick(generator, wall, district, chunkX, chunkZ, wallMaterial);
		foundationMaterial = Palettes.pick(generator, foundation, district, chunkX, chunkZ, foundationMaterial);
		ceilingMaterial = Palettes.pick(generator, floor, district, chunkX, chunkZ, ceilingMaterial);
		roofMaterial = Palettes.pick(generator, roof, district, chunkX, chunkZ, roofMaterial);
		columnMaterial = Palettes.pick(generator, column, district, chunkX, chunkZ, columnMaterial);
		trimMaterial = Palettes.pick(generator, Palettes.Part.BUILDING_TRIM, district, chunkX, chunkZ, null);
		postMaterial = Palettes.pick(generator, Palettes.Part.BUILDING_POST, district, chunkX, chunkZ, null);
	}

	protected void calculateOptions(DataContext context) {

		// how do the walls inset?
		insetWallWE = chunkOdds.getRandomInt(context.rangeOfWallInset) + 1; // 1 or 2
		insetWallNS = chunkOdds.getRandomInt(context.rangeOfWallInset) + 1;

		// what about the ceiling?
		if (chunkOdds.playOdds(context.oddsOfFlatWalledBuildings)) {
			insetCeilingWE = insetWallWE;
			insetCeilingNS = insetWallNS;
		} else {
			insetCeilingWE = insetWallWE + chunkOdds.getRandomInt(3) - 1; // -1, 0 or 1 -> 0, 1, 2
			insetCeilingNS = insetWallNS + chunkOdds.getRandomInt(3) - 1;
		}

		// make the buildings have a better chance at being round
		if (chunkOdds.playOdds(context.oddsOfSimilarInsetBuildings)) {
			insetWallNS = insetWallWE;
			insetCeilingNS = insetCeilingWE;
		}

		// nudge in a bit more as we go up
		insetInsetMidAt = 1;
		insetInsetHighAt = 1;
		int insetSegment = height / 4;
		insetStyle = InsetStyle.STRAIGHT;
		if (insetSegment > 1 && chunkOdds.playOdds(context.oddsOfBuildingWallInset)) {
			insetInsetMidAt = chunkOdds.calcRandomRange(insetSegment, insetSegment * 2);
			insetInsetHighAt = chunkOdds.calcRandomRange(insetInsetMidAt + 1, insetSegment * 3);
			if (chunkOdds.flipCoin())
				insetStyle = InsetStyle.BIGTOSMALL; // 50% of the time
			else if (chunkOdds.flipCoin())
				insetStyle = InsetStyle.SMALLTOBIG; // 25%
			else if (chunkOdds.flipCoin())
				insetStyle = InsetStyle.UNDULATEIN; // 12.5%
			else
				insetStyle = InsetStyle.UNDULATEOUT; // 12.5%
			insetStyle = allowedShape(towerShapes, insetStyle);
		}
		outsetEffects = chunkOdds.playOdds(Odds.oddsSomewhatLikely);
		outsetEffectDivisor = chunkOdds.getRandomInt(1, 5);

		cornerWallStyle = pickCornerStyle();

		// floorheight
		firstFloorHeight = aboveFloorHeight;
		otherFloorHeight = aboveFloorHeight;

		stairMaterial = Mapper.getStairsFor(wallMaterial);
		doorMaterial = Mapper.getDoorsFor(wallMaterial);
		stairPlatformMaterial = Mapper.getStairPlatformFor(stairMaterial);
		// a pooled tread (Macaw's) takes the stairwell, with its own platform for the landings and turns —
		// the owner's hand edit of an office stairwell: "a swap of step for stair blocks, and platforms
		// instead of wood blocks for landings" (2026-09-18)
		// (8.2) a stairwell's own pool first, for a pack whose house stairs (a wooden flight with banisters) are
		// not what a tower's stairwell wants; empty, as shipped, the one pool serves both as before
		// (8.2, worlds made with it) picked as the lot will be drawn, in the world's look and its district's copy
		// of the pool: the options are worked out when the lot is made, with neither on the thread, so a pack's
		// #cityworld:district/industrial/fittings/stairwell (a steel flight for a factory) was read by nothing
		boolean asDrawn = optionsFor != null && optionsFor.generator.flatWalls;
		String lookBefore = asDrawn ? MaterialTags.enterLook(optionsFor.generator) : null;
		String districtBefore = asDrawn ? Palettes.enterDistrict(Palettes.districtOf(optionsFor)) : null;
		Material tread;
		try {
			tread = MaterialTags.pick(MaterialTags.resolve(MaterialTags.FITTINGS_STAIRWELL).isEmpty()
					? MaterialTags.FITTINGS_STAIRS : MaterialTags.FITTINGS_STAIRWELL, chunkOdds, null);
		} finally {
			if (asDrawn) {
				MaterialTags.exitLook(lookBefore);
				Palettes.exitDistrict(districtBefore);
			}
		}
		if (tread != null) {
			stairMaterial = tread;
			Material platform = MaterialTags.stairPart(tread, "platform");
			if (platform != null)
				stairPlatformMaterial = platform;
		}
		glassMaterial = pickGlassMaterial();

		// what are the walls of the stairs made of?
		if (chunkOdds.playOdds(context.oddsOfStairWallMaterialIsWallMaterial))
			stairWallMaterial = wallMaterial;
		else
			stairWallMaterial = Mapper.getStairWallFor(wallMaterial);

		rounded = chunkOdds.playOdds(context.oddsOfRoundedBuilding);

		roofStyle = pickRoofStyle();
		roofFeature = pickRoofFeature();
		roofScale = 1 + chunkOdds.getRandomInt(2);

		interiorStyle = pickInteriorStyle();

		forceNarrowInteriorMode = chunkOdds.playOdds(context.oddsOfForcedNarrowInteriorMode);
		differentInteriorModes = context.oddsOfDifferentInteriorModes;

		Trees trees = new Trees(chunkOdds);
		interiorDoorMaterial = MaterialTags.pick(MaterialTags.FITTINGS_INTERIOR_DOOR, chunkOdds, trees.getRandomWoodDoor());
		exteriorDoorMaterial = MaterialTags.pick(exteriorDoorPool(), chunkOdds, trees.getRandomWoodDoor());
		// asked once: an industrial lot's pool is a coin flip, and asking twice (yes, then no) handed
		// pick() a null tag — an NPE that failed the whole platmap's population (found by probe 2026-09-19)
		net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> garagePool = garageDoorPool();
		garageDoorMaterial = garagePool == null ? null : MaterialTags.pick(garagePool, chunkOdds, null);
		if (garageDoorMaterial != null)
			garageDoorHeight = 3 + chunkOdds.getRandomInt(5); // 3..7, the floor permitting

	}

	/**
	 * The pool this building's street doors come from — by what the building is for, not what it is
	 * made of: shops get shop fronts, industry gets metal, everyone else the general door pool. A
	 * subclass says which; the pool's fallback is a random wood door, as it always was.
	 */
	protected TagKey<Block> exteriorDoorPool() {
		return MaterialTags.FITTINGS_DOOR;
	}

	/** The pool a building's street bay may take a garage door from — none for most; industry says which. */
	protected TagKey<Block> garageDoorPool() {
		return null;
	}

	private void validateOptions() {
		// Fix up any material issues
		// thin glass should not be used with ceiling inset, it looks goofy
		// thin glass should not be used with double-step walls, the glass does not
		// align correctly
		if (thinGlass()) {
			insetCeilingWE = Math.min(insetCeilingWE, insetWallWE);
			insetCeilingNS = Math.min(insetCeilingNS, insetWallNS);
//			if (wallMaterial == Material.DOUBLE_STEP)
//				glassMaterial = Material.GLASS;
			cornerWallStyle = CornerWallStyle.FILLED;
		}
	}

	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof FinishedBuildingLot) {
			FinishedBuildingLot relativebuilding = (FinishedBuildingLot) relative;

			if (chunkOdds.playOdds(neighborsHaveSimilarRoundedOdds))
				rounded = relativebuilding.rounded;

			// any other bits
			roofStyle = relativebuilding.roofStyle;
			roofFeature = relativebuilding.roofFeature;
			atrium = relativebuilding.atrium;
			roofScale = relativebuilding.roofScale;
//			stairStyle = relativebuilding.stairStyle; // commented out because different parts of the building can have different stair styles
			interiorStyle = relativebuilding.interiorStyle;
			columnMaterial = relativebuilding.columnMaterial;
			trimMaterial = relativebuilding.trimMaterial;
			postMaterial = relativebuilding.postMaterial;
			wallsWE = relativebuilding.wallsWE;
			wallsNS = relativebuilding.wallsNS;
			wallsCurved = relativebuilding.wallsCurved;
			wallsWEAlt = relativebuilding.wallsWEAlt;
			wallsNSAlt = relativebuilding.wallsNSAlt;
			wallsCurvedAlt = relativebuilding.wallsCurvedAlt;
			wallStyle = relativebuilding.wallStyle;
			wallsInterior = relativebuilding.wallsInterior;
			if (!chunkOdds.playOdds(differentInteriorModes))
				forceNarrowInteriorMode = relativebuilding.forceNarrowInteriorMode;

			// nudge in a bit
			insetWallWE = relativebuilding.insetWallWE;
			insetWallNS = relativebuilding.insetWallNS;
			insetCeilingWE = relativebuilding.insetCeilingWE;
			insetCeilingNS = relativebuilding.insetCeilingNS;

			// nudge in a bit more as we go up
			insetStyle = relativebuilding.insetStyle;
			insetInsetMidAt = relativebuilding.insetInsetMidAt;
			insetInsetHighAt = relativebuilding.insetInsetHighAt;
			outsetEffects = relativebuilding.outsetEffects;
			outsetEffectDivisor = relativebuilding.outsetEffectDivisor;

			// what is it made of?
			wallMaterial = relativebuilding.wallMaterial;
			foundationMaterial = relativebuilding.foundationMaterial;
			ceilingMaterial = relativebuilding.ceilingMaterial;
			glassMaterial = relativebuilding.glassMaterial;
			// stairStyle can be different for each chunk
			// stairDirection can be different for each chunk
			stairMaterial = relativebuilding.stairMaterial;
			stairWallMaterial = relativebuilding.stairWallMaterial;
			stairPlatformMaterial = relativebuilding.stairPlatformMaterial;
			doorMaterial = relativebuilding.doorMaterial;
			roofMaterial = relativebuilding.roofMaterial;
			exteriorDoorMaterial = relativebuilding.exteriorDoorMaterial;
			interiorDoorMaterial = relativebuilding.interiorDoorMaterial;
			cornerWallStyle = relativebuilding.cornerWallStyle;
		}
		return result;
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		int result = generator.streetLevel;
		if (depth > 0)
			result -= basementFloorHeight * (depth - 1) + 3;
		return result;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return generator.streetLevel + firstFloorHeight + (height * aboveFloorHeight);
	}

	/**
	 * The y of the {@code n}th floor's first open cell (its slab is the cell below), {@code n} = the floor count for
	 * the roof. As it always was: the floor height in force times the floor, which is right while every floor is
	 * one height or the building is one floor. A kind with a tall ground floor under others answers for itself
	 * ({@code DataBuildingLot}).
	 */
	protected int levelY(CityWorldGenerator generator, int n) {
		return generator.streetLevel + aboveFloorHeight * n + 2;
	}

	/**
	 * Flights a subclass draws itself, for a planned floor (Plats/WorkFloors): {@code solid} the cells they take,
	 * {@code hall} floor kept clear before them. Whether there are any in this chunk.
	 */
	protected boolean ownFlights(boolean[] solid, boolean[] hall) {
		return false;
	}

	/** Cells a subclass keeps clear of rooms and furniture on this floor, claimed after the stairwell's. */
	protected void claimExtra(int floor) {
	}

	/** What stocks an occupied building's basement: crates and shelves, unless a kind says otherwise. */
	protected RoomProvider basementRooms(int floor) {
		return basementStorage;
	}

	private static final int minimumInset = 0;
	private static final int maximumInset = 2;

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {

		// check out the neighbors
		SurroundingFloors neighborBasements = getNeighboringBasementCounts(platmap, platX, platZ);
		SurroundingFloors neighborFloors = getNeighboringFloorCounts(platmap, platX, platZ);

		// is rounding allowed?
		boolean allowRounded = rounded && insetWallWE == insetWallNS && insetCeilingWE == insetCeilingNS
				&& neighborFloors.isRoundable();

		// insetting the inset
		int localInsetWallWE = insetWallWE;
		int localInsetWallNS = insetWallNS;
		int localInsetCeilingWE = insetCeilingWE;
		int localInsetCeilingNS = insetCeilingNS;
		int currentInset = minimumInset;
		int deltaInset = 1;

		// make it small initially?
		switch (insetStyle) {
		case SMALLTOBIG:
		case UNDULATEOUT:
			if (insetInsetMidAt > 1)
				currentInset++;
			if (insetInsetHighAt > 1)
				currentInset++;

			localInsetWallWE += currentInset;
			localInsetWallNS += currentInset;
			localInsetCeilingWE += currentInset;
			localInsetCeilingNS += currentInset;
			deltaInset = -1;
			break;
		default:
			break;
		}

		// validate the materials
		if (localInsetWallNS > 0 || localInsetWallWE > 0)
			if (wallMaterial.hasGravity())
				wallMaterial = Material.SMOOTH_STONE;
		if (ceilingMaterial.hasGravity())
			ceilingMaterial = Material.SMOOTH_STONE;

		// starting with the bottom
		int lowestY = getBottomY(generator);

		// bottom most floor
		// In the End this plate is the underside of whatever part of the building overhangs the island's edge, so
		// it is the island's own rock there rather than a square of overworld stone showing from below.
		chunk.setLayer(lowestY - 1, generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.THE_END
				? generator.oreProvider.stratumMaterial : Material.STONE);
		drawFoundation(generator, chunk, context, lowestY, 1, false, false, foundationMaterial, neighborBasements);
		// chunk.setBlocks(0, chunk.width, lowestY, lowestY + 1, 0, chunk.width, (byte)
		// ceilingMaterial.getId());

		// below ground
		if (depth > 0) {
			for (int floor = 0; floor < depth; floor++) {
				int floorAt = generator.streetLevel - basementFloorHeight * floor - 2;

				// clear it out
				chunk.airoutLayer(generator, floorAt, basementFloorHeight);

				// one floor please
				drawWallParts(generator, chunk, context, floorAt, basementFloorHeight - 1, 0, 0, floor, false, false,
						false, wallMaterial, neighborBasements);
				drawCeilings(generator, chunk, context, floorAt + basementFloorHeight - 1, 1, 0, 0, false, false, false,
						ceilingMaterial, neighborBasements);

				// one down, more to go
				neighborBasements.decrement();
			}
		} else {
			drawFoundation(generator, chunk, context, lowestY + 1, 1, false, false, foundationMaterial,
					neighborBasements);
//			chunk.setLayer(lowestY + 1, ceilingMaterial);
		}

		// above ground
		aboveFloorHeight = firstFloorHeight;
		for (int floor = 0; floor < height; floor++) {
			int floorAt = levelY(generator, floor);
			boolean onTopFloor = floor == height - 1;
			boolean inMiddleSection = floor >= insetInsetMidAt && floor < insetInsetHighAt;
			allowRounded = allowRounded && neighborFloors.isRoundable();

			// inset?
			switch (insetStyle) {
			case STRAIGHT:
				break;
			case BIGTOSMALL:
				if (floor == insetInsetMidAt || floor == insetInsetHighAt) {
					localInsetWallWE++;
					localInsetWallNS++;
					localInsetCeilingWE++;
					localInsetCeilingNS++;
				}
				break;
			case SMALLTOBIG:
				if (floor == insetInsetMidAt || floor == insetInsetHighAt) {
					localInsetWallWE--;
					localInsetWallNS--;
					localInsetCeilingWE--;
					localInsetCeilingNS--;
				}
				break;
			case UNDULATEIN:
			case UNDULATEOUT:
				if (floor > 0) {
					if (currentInset <= minimumInset)
						deltaInset = 1;
					else if (currentInset >= maximumInset)
						deltaInset = -1;
					currentInset = currentInset + deltaInset;
					localInsetWallWE = insetWallWE + currentInset;
					localInsetWallNS = insetWallNS + currentInset;
					localInsetCeilingWE = insetCeilingWE + currentInset;
					localInsetCeilingNS = insetCeilingNS + currentInset;
				}
				break;
			}
			boolean needOutsetEffect = localInsetWallWE != localInsetCeilingWE
					|| localInsetWallNS != localInsetCeilingNS;

			// columns?
			boolean localOutsetEffect = outsetEffects && (localInsetCeilingNS > 0 || localInsetCeilingWE > 0);
			if (outsetEffectDivisor > 1 && floor % outsetEffectDivisor == 0)
				localOutsetEffect = false;

			// one floor please
			drawExteriorParts(generator, chunk, context, floorAt, aboveFloorHeight - 1, localInsetWallNS,
					localInsetWallWE, floor, onTopFloor, inMiddleSection, cornerWallStyle, allowRounded,
					localOutsetEffect, wallMaterial, glassMaterial, neighborFloors);

			// final floor is done... how about a roof then?
			if (onTopFloor) {
				drawCeilings(generator, chunk, context, floorAt + aboveFloorHeight - 1, 1, localInsetCeilingNS,
						localInsetCeilingWE, allowRounded, needOutsetEffect, true, ceilingMaterial, neighborFloors);
				drawRoof(generator, chunk, context, levelY(generator, floor + 1),
						localInsetWallNS, localInsetWallWE, floor, allowRounded, roofMaterial, neighborFloors);
			} else {
				drawCeilings(generator, chunk, context, floorAt + aboveFloorHeight - 1, 1, localInsetCeilingNS,
						localInsetCeilingWE, allowRounded, needOutsetEffect, false, ceilingMaterial, neighborFloors);
			}

			// a pack's trim: the floor line's outer course, drawn as the wall is (rounded corners and joined
			// neighbours included), over the edge of the slab just laid
			if (trimMaterial != null)
				drawTrim(generator, chunk, context, floorAt + aboveFloorHeight - 1, localInsetWallNS, localInsetWallWE,
						floor, allowRounded, neighborFloors);

			// one down, more to go
			neighborFloors.decrement();
			aboveFloorHeight = otherFloorHeight;
		}
	
		// stacked metal fences (a bay railing, a yard fence) get their bottom/top parts; see InitialBlocks
		chunk.stackFenceParts(Math.max(0, generator.streetLevel - 8), Math.min(chunk.height, generator.streetLevel + 8 + height * aboveFloorHeight + 16));
	}

	/**
	 * A pack's trim course at one floor line ({@code palette/.../building/trim}): where this kind of building has
	 * its wall, and only where it has one. A kind that draws its own shell overrides this with it — a civic
	 * building standing alone is a stepped plinth with no walls, and its trim hung in the air as three rings
	 * (owner's screenshot, 2026-11-24).
	 */
	protected void drawTrim(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y, int insetNS,
			int insetWE, int floor, boolean allowRounded, Surroundings heights) {
		drawWallParts(generator, chunk, context, y, 1, insetNS, insetWE, floor, allowRounded, false, false,
				trimMaterial, heights);
	}

	protected void drawExteriorParts(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, int insetNS, int insetWE, int floor, boolean onTopFloor, boolean inMiddleSection,
			CornerWallStyle cornerStyle, boolean allowRounded, boolean outsetEffect, Material wallMaterial,
			Material glassMaterial, Surroundings heights) {

		// precalculate
		int y2 = y1 + height;
		boolean stillNeedWalls = true;
		int inset = Math.max(insetNS, insetWE);

		// figure out how the walls are supposed to be done
		MaterialFactory floorWallsWE = wallsWE;
		MaterialFactory floorWallsNS = wallsNS;
		MaterialFactory floorWallsCurved = wallsCurved;
		switch (wallStyle) {
		default:
		case SAME:
			break; // all is good
		case RANDOM:
			if (chunkOdds.flipCoin()) {
				floorWallsWE = wallsWEAlt;
				floorWallsNS = wallsNSAlt;
				floorWallsCurved = wallsCurvedAlt;
			}
			break;
		case PENTHOUSE:
			if (onTopFloor) {
				floorWallsWE = wallsWEAlt;
				floorWallsNS = wallsNSAlt;
				floorWallsCurved = wallsCurvedAlt;
			}
			break;
		case ALTFLOORS:
			if (floor % 2 != 0) {
				floorWallsWE = wallsWEAlt;
				floorWallsNS = wallsNSAlt;
				floorWallsCurved = wallsCurvedAlt;
			}
			break;
		case ALTINDENT:
			if (inMiddleSection) {
				floorWallsWE = wallsWEAlt;
				floorWallsNS = wallsNSAlt;
				floorWallsCurved = wallsCurvedAlt;
			}
			break;
		}

		// the first floor is different, it can't support random horizontal styles
		if (floor == 0 && (floorWallsWE.horizontalStyle == HorizontalStyle.RANDOM
				|| floorWallsNS.horizontalStyle == HorizontalStyle.RANDOM))
			outsetEffect = false;

		// rounded and square inset and there are exactly two neighbors?
		if (allowRounded) {// && rounded) {

			// hack the glass material if needed
			if (thinGlass())
				glassMaterial = Material.GLASS;

			// do the sides
			if (heights.toSouth()) {
				if (heights.toWest()) {
					drawCornerLotSouthWest(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, glassMaterial,
							floorWallsCurved, !heights.toSouthWest(), false, false, false);
					stillNeedWalls = false;
				} else if (heights.toEast()) {
					drawCornerLotSouthEast(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, glassMaterial,
							floorWallsCurved, !heights.toSouthEast(), false, false, false);
					stillNeedWalls = false;
				}
			} else if (heights.toNorth()) {
				if (heights.toWest()) {
					drawCornerLotNorthWest(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, glassMaterial,
							floorWallsCurved, !heights.toNorthWest(), false, false, false);
					stillNeedWalls = false;
				} else if (heights.toEast()) {
					drawCornerLotNorthEast(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, glassMaterial,
							floorWallsCurved, !heights.toNorthEast(), false, false, false);
					stillNeedWalls = false;
				}
			}
		}

		// outset stuff
		Material outsetMaterial = wallMaterial;
		Material outsetBackfill = Material.AIR;
		if (outsetMaterial.hasGravity())
			outsetMaterial = Material.SMOOTH_STONE;

		// still need to do something?
		if (stillNeedWalls) {

			// corner columns
			if (!heights.toNorthWest()) {
				if (heights.toNorth() || heights.toWest()) {
					drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE, y1, y2, insetNS, floor, wallMaterial);
					if (outsetEffect) {
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE, y1, y2 + 1, insetNS - 1, floor,
								outsetMaterial);
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE - 1, y1, y2 + 1, insetNS, floor,
								outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, cornerStyle, insetWE, y1, y2, insetNS, floor, wallMaterial);
			}
			if (!heights.toSouthWest()) {
				if (heights.toSouth() || heights.toWest()) {
					drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE, y1, y2, byteChunk.width - insetNS - 1,
							floor, wallMaterial);
					if (outsetEffect) {
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE, y1, y2 + 1, byteChunk.width - insetNS,
								floor, outsetMaterial);
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, insetWE - 1, y1, y2 + 1,
								byteChunk.width - insetNS - 1, floor, outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, cornerStyle, insetWE, y1, y2, byteChunk.width - insetNS - 1, floor,
							wallMaterial);
			}
			if (!heights.toNorthEast()) {
				if (heights.toNorth() || heights.toEast()) {
					drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE - 1, y1, y2, insetNS,
							floor, wallMaterial);
					if (outsetEffect) {
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE - 1, y1, y2 + 1,
								insetNS - 1, floor, outsetMaterial);
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE, y1, y2 + 1, insetNS,
								floor, outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, cornerStyle, byteChunk.width - insetWE - 1, y1, y2, insetNS, floor,
							wallMaterial);
			}
			if (!heights.toSouthEast()) {
				if (heights.toSouth() || heights.toEast()) {
					drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE - 1, y1, y2,
							byteChunk.width - insetNS - 1, floor, wallMaterial);
					if (outsetEffect) {
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE - 1, y1, y2 + 1,
								byteChunk.width - insetNS, floor, outsetMaterial);
						drawCornerBit(byteChunk, CornerWallStyle.FILLED, byteChunk.width - insetWE, y1, y2 + 1,
								byteChunk.width - insetNS - 1, floor, outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, cornerStyle, byteChunk.width - insetWE - 1, y1, y2,
							byteChunk.width - insetNS - 1, floor, wallMaterial);
			}

			// cardinal walls
			if (!heights.toWest()) {
				byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, insetNS + 1, byteChunk.width - insetNS - 1,
						wallMaterial, glassMaterial, floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
				if (outsetEffect)
					byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, insetNS + 1, byteChunk.width - insetNS - 1,
							outsetMaterial, outsetBackfill, floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
			}
			if (!heights.toEast()) {
				byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2, insetNS + 1,
						byteChunk.width - insetNS - 1, wallMaterial, glassMaterial, floorWallsNS, BlockFace.NORTH,
						BlockFace.SOUTH);
				if (outsetEffect)
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1,
							insetNS + 1, byteChunk.width - insetNS - 1, outsetMaterial, outsetBackfill, floorWallsNS,
							BlockFace.NORTH, BlockFace.SOUTH);
			}
			if (!heights.toNorth()) {
				byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2, insetNS, insetNS + 1,
						wallMaterial, glassMaterial, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
				if (outsetEffect)
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2 + 1, insetNS - 1, insetNS,
							outsetMaterial, outsetBackfill, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
			}
			if (!heights.toSouth()) {
				byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2, byteChunk.width - insetNS - 1,
						byteChunk.width - insetNS, wallMaterial, glassMaterial, floorWallsWE, BlockFace.EAST,
						BlockFace.WEST);
				if (outsetEffect)
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2 + 1,
							byteChunk.width - insetNS, byteChunk.width - insetNS + 1, outsetMaterial, outsetBackfill,
							floorWallsWE, BlockFace.EAST, BlockFace.WEST);
			}

		}

		// only if there are insets
		if (insetWE > 0) {
			if (heights.toWest()) {
				if (!heights.toNorthWest()) {
					byteChunk.setBlocks(0, insetWE, y1, y2, insetNS, insetNS + 1, wallMaterial, glassMaterial,
							floorWallsWE, BlockFace.EAST, BlockFace.WEST);
					if (outsetEffect)
						byteChunk.setBlocks(0, insetWE, y1, y2 + 1, insetNS - 1, insetNS, outsetMaterial,
								outsetBackfill, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
				}
				if (!heights.toSouthWest()) {
					byteChunk.setBlocks(0, insetWE, y1, y2, byteChunk.width - insetNS - 1, byteChunk.width - insetNS,
							wallMaterial, glassMaterial, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
					if (outsetEffect)
						byteChunk.setBlocks(0, insetWE, y1, y2 + 1, byteChunk.width - insetNS,
								byteChunk.width - insetNS + 1, outsetMaterial, outsetBackfill, floorWallsWE,
								BlockFace.EAST, BlockFace.WEST);
				}
			}
			if (heights.toEast()) {
				if (!heights.toNorthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2, insetNS, insetNS + 1,
							wallMaterial, glassMaterial, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2 + 1, insetNS - 1,
								insetNS, outsetMaterial, outsetBackfill, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
				}
				if (!heights.toSouthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2,
							byteChunk.width - insetNS - 1, byteChunk.width - insetNS, wallMaterial, glassMaterial,
							floorWallsWE, BlockFace.EAST, BlockFace.WEST);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2 + 1,
								byteChunk.width - insetNS, byteChunk.width - insetNS + 1, outsetMaterial,
								outsetBackfill, floorWallsWE, BlockFace.EAST, BlockFace.WEST);
				}
			}
		}
		if (insetNS > 0) {
			if (heights.toNorth()) {
				if (!heights.toNorthWest()) {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, 0, insetNS, wallMaterial, glassMaterial,
							floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
					if (outsetEffect)
						byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, 0, insetNS, outsetMaterial,
								outsetBackfill, floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
				}
				if (!heights.toNorthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2, 0, insetNS,
							wallMaterial, glassMaterial, floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1, 0,
								insetNS, outsetMaterial, outsetBackfill, floorWallsNS, BlockFace.NORTH,
								BlockFace.SOUTH);
				}
			}
			if (heights.toSouth()) {
				if (!heights.toSouthWest()) {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, byteChunk.width - insetNS, byteChunk.width,
							wallMaterial, glassMaterial, floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
					if (outsetEffect)
						byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, byteChunk.width - insetNS,
								byteChunk.width, outsetMaterial, outsetBackfill, floorWallsNS, BlockFace.NORTH,
								BlockFace.SOUTH);
				}
				if (!heights.toSouthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2,
							byteChunk.width - insetNS, byteChunk.width, wallMaterial, glassMaterial, floorWallsNS,
							BlockFace.NORTH, BlockFace.SOUTH);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1,
								byteChunk.width - insetNS, byteChunk.width, outsetMaterial, outsetBackfill,
								floorWallsNS, BlockFace.NORTH, BlockFace.SOUTH);
				}
			}
		}
	}

	private void drawCornerBit(InitialBlocks blocks, CornerWallStyle style, int x, int y1, int y2, int z, int floor,
			Material wallMaterial) {
		boolean firstFloor = floor == 0;
		switch (style) {
		case FILLEDTHENEMPTY:
			if (firstFloor)
				drawCornerBit(blocks, CornerWallStyle.FILLED, x, y1, y2, z, floor, wallMaterial);
			else
				drawCornerBit(blocks, CornerWallStyle.EMPTY, x, y1, y2, z, floor, wallMaterial);
			break;
		case STONETHENFILLED:
			if (firstFloor)
				drawCornerBit(blocks, CornerWallStyle.STONECOLUMN, x, y1, y2, z, floor, wallMaterial);
			else
				drawCornerBit(blocks, CornerWallStyle.FILLED, x, y1, y2, z, floor, wallMaterial);
			break;
		case WOODTHENFILLED:
			if (firstFloor)
				drawCornerBit(blocks, CornerWallStyle.WOODCOLUMN, x, y1, y2, z, floor, wallMaterial);
			else
				drawCornerBit(blocks, CornerWallStyle.FILLED, x, y1, y2, z, floor, wallMaterial);
			break;
		case EMPTY:
			break;
		case WOODCOLUMN:
			blocks.setBlocks(x, y1, y2, z, postMaterial != null ? postMaterial : Material.SPRUCE_FENCE);
			break;
		case STONECOLUMN:
			blocks.setBlocks(x, y1, y2, z, postMaterial != null ? postMaterial : Material.COBBLESTONE_WALL);
			break;
		case FILLED:
		default:
			blocks.setBlocks(x, y1, y2, z, wallMaterial);
			break;
		}
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {

		// check out the neighbors
		// SurroundingFloors neighborBasements = getNeighboringBasementCounts(platmap,
		// platX, platZ);
		SurroundingFloors neighborFloors = getNeighboringFloorCounts(platmap, platX, platZ);

		// is rounding allowed and where are the stairs
		boolean allowRounded = rounded && insetWallWE == insetWallNS && insetCeilingWE == insetCeilingNS
				&& neighborFloors.isRoundable();

		// insetting the inset
		int localInsetWallWE = insetWallWE;
		int localInsetWallNS = insetWallNS;
		int currentInset = minimumInset;
		int deltaInset = 1;

		// make it small initially?
		switch (insetStyle) {
		case SMALLTOBIG:
		case UNDULATEOUT:
			if (insetInsetMidAt > 1)
				currentInset++;
			if (insetInsetHighAt > 1)
				currentInset++;

			localInsetWallWE += currentInset;
			localInsetWallNS += currentInset;
			deltaInset = -1;
			break;
		default:
			break;
		}

		// validate the materials
		if (localInsetWallNS > 0 || localInsetWallWE > 0)
			if (wallMaterial.hasGravity())
				wallMaterial = Material.SMOOTH_STONE;
		if (ceilingMaterial.hasGravity())
			ceilingMaterial = Material.SMOOTH_STONE;

		// where are the stairs?
		StairWell stairLocation = getStairWellLocation(allowRounded, neighborFloors);
		if (!needStairsUp)
			stairLocation = StairWell.NONE;
		// a neighbour that plans its floors of flats draws the wall between us on its own west and north edge
		if (plansWalls()) {
			PlatLot[][] around = getNeighborPlatLots(platmap, platX, platZ, true);
			flatsEast = around[2][1] instanceof FinishedBuildingLot lot && lot.plansWalls();
			flatsSouth = around[1][2] instanceof FinishedBuildingLot lot && lot.plansWalls();
		}
		// An atrium takes a corner room, and the default stairwell of a 2x2 building's chunk leans into that same corner:
		// the stairs go to the middle of the chunk instead, clear of the void and its railing whichever corner it takes,
		// and inside the walls at any inset. (The far corner ran up the outside of an inset building; the middle of the
		// atrium's side stood in the walkway round the void. Owner's playtests, 2026-09-30 and 10-01.)
		List<int[]> atria = atriumCorners(neighborFloors);
		if (!atria.isEmpty() && stairLocation != StairWell.NONE)
			stairLocation = StairWell.CENTER;

		// work on the basement stairs first
		for (int floor = 0; floor < depth; floor++) {
			int floorAt = generator.streetLevel - basementFloorHeight * floor - 2;

			// stairs?
			if (needStairsDown) {

				// top is special... but only if there are no stairs up
				if (floor == 0 && !needStairsUp) {
					drawStairsWalls(generator, chunk, floorAt, basementFloorHeight, stairLocation, stairWallMaterial,
							true, false);

					// all the rest of those lovely stairs
				} else {

					// plain walls please
					drawStairsWalls(generator, chunk, floorAt, basementFloorHeight, stairLocation, wallMaterial, false,
							floor == depth - 1);

					// place the stairs and such
					drawStairs(generator, chunk, floorAt, basementFloorHeight, stairLocation, stairMaterial,
							stairPlatformMaterial);

					// pillars if no stairs here
					drawOtherPillars(chunk, floorAt, basementFloorHeight, stairLocation, wallMaterial);
				}

				// if no stairs then
			} else {
				drawOtherPillars(chunk, floorAt, basementFloorHeight, StairWell.CENTER, wallMaterial);
			}

			// Occupied buildings keep STORAGE down here (owner request): the warehouse pool —
			// crates, shelves, stacks — through the same claim cascade the floors above use.
			// Vacant shells keep their bare basements; a for-sale building with a full cellar
			// would be lying.
			if (!"Vacant".equals(getInteriorDescription())) {
				claimStairs(chunk, basementFloorHeight, needStairsDown ? stairLocation : StairWell.NONE);
				keepDoorsClear(chunk, floorAt);
				int basementFloor = floor, basementAt = floorAt;
				Surroundings around = neighborFloors;
				me.daddychurchill.CityWorld.Support.Furniture.keepingClear(this::isKeptClear,
						() -> sweepBareFloor(generator, chunk, basementRooms(basementFloor), -1 - basementFloor,
								basementAt, basementFloorHeight, 0, 0, wallMaterial, wallMaterial, around));
			}
		}

		// now the above ground floors
		aboveFloorHeight = firstFloorHeight;
		for (int floor = 0; floor < height; floor++) {
			int floorAt = levelY(generator, floor);
//			allowRounded = allowRounded && neighborFloors.isRoundable();
//			stairLocation = getStairWellLocation(allowRounded, neighborFloors);
//			if (!needStairsUp || floor == height - 1)
//				stairLocation = StairWell.NONE;

			// inset?
			switch (insetStyle) {
			case STRAIGHT:
				break;
			case BIGTOSMALL:
				if (floor == insetInsetMidAt || floor == insetInsetHighAt) {
					localInsetWallWE++;
					localInsetWallNS++;
				}
				break;
			case SMALLTOBIG:
				if (floor == insetInsetMidAt || floor == insetInsetHighAt) {
					localInsetWallWE--;
					localInsetWallNS--;
				}
				break;
			case UNDULATEIN:
			case UNDULATEOUT:
				if (floor > 0) {
					if (currentInset <= minimumInset)
						deltaInset = 1;
					else if (currentInset >= maximumInset)
						deltaInset = -1;
					currentInset = currentInset + deltaInset;
					localInsetWallWE = insetWallWE + currentInset;
					localInsetWallNS = insetWallNS + currentInset;
				}
				break;
			}

			// inside walls
			drawInteriorParts(generator, chunk, context, roomProviderForFloor(generator, chunk, floor, floorAt), floor,
					floorAt, aboveFloorHeight - 1, localInsetWallNS, localInsetWallWE, allowRounded, wallMaterial,
					glassMaterial, stairLocation, stairMaterial, stairWallMaterial, stairPlatformMaterial,
					needStairsUp && (floor > 0 || (floor == 0 && (depth > 0 || height > 1))),
					needStairsUp && (floor < height - 1), floor == height - 1, floor == 0 && depth == 0,
					neighborFloors);

//			// stairs?
//			if (needStairsUp) {
//				
//				// fancy walls... maybe
//				if (floor > 0 || (floor == 0 && (depth > 0 || height > 1))) {
//					drawStairsWalls(chunk, floorAt, aboveFloorHeight, stairLocation, 
//							stairWallMaterial, floor == height - 1, floor == 0 && depth == 0);
//				}
//				
//				// more stairs and such
//				if (floor < height - 1)
//					drawStairs(chunk, floorAt, aboveFloorHeight, stairLocation, 
//							stairMaterial, stairPlatformMaterial);
//			}

			// who is in: a few tries a floor, each at a clear cell inside the walls (spawns.residents.floors, 7.4)
			if (!buildingsDecay(generator)) {
				int at = floorAt, insetNS = localInsetWallNS, insetWE = localInsetWallWE;
				withForkedDice(() -> spawnFloorResidents(generator, chunk, at, insetNS, insetWE));
			}

			// one down, more to go
			neighborFloors.decrement();
			aboveFloorHeight = otherFloorHeight;
		}

		// happy place?
		if (!buildingsDecay(generator)) {

			// maybe draw a navlight?
			drawNavLight(chunk, context);

			// add more stuff on top?
			drawRoof(generator, chunk, context, levelY(generator, height), localInsetWallNS,
					localInsetWallWE, height, false, allowRounded, roofMaterial, neighborFloors, roofStyle,
					roofFeature);

			// nope, let's destroy our work!
		} else {
			int y1 = generator.streetLevel + 2;
			int y2 = y1 + firstFloorHeight + aboveFloorHeight * (height - 1);
			switch (roofStyle) {
			case EDGED:
			case FLATTOP:
				if (roofFeature == RoofFeature.ANTENNAS)
					y2 -= aboveFloorHeight;
				break;
			case PEAK:
			case PEAKS:
			case DUPLOS:
			case BOXTOPS:
			case TENT_WESTEAST:
			case TENT_NORTHSOUTH:
			case BOXED:
			case INSET_BOX:
			case INSET_BOXES:
			case RAISED_BOX:
			case RAISED_BOXES:
			case INSET_RIDGEBOX:
			case INSET_RIDGEBOXES:
			case OUTSET_BOX:
				y2 += aboveFloorHeight;
				break;
			}
			destroyLot(generator, y1, y2);
		}

		// a deck to the tower next door, from a bridge mod's pool (nothing without one): survivors' work, so it
		// goes in AFTER the ruin's decay, from whatever wall still stands, and the collapse never takes it
		drawSkybridges(generator, platmap, chunk, platX, platZ);
	}

	/**
	 * The people on one floor of this chunk of the building: {@code spawns.residents.floors} tries (the part after
	 * the point is the chance of one more), each looking a few times for a cell inside the walls that is clear to
	 * head height, on a floor and off the stairs, and each then rolling {@code spawnBeings}. A city's towers had
	 * nobody in them at all: the streets, the shops and the houses were the only places anyone was put.
	 */
	private void spawnFloorResidents(CityWorldGenerator generator, RealBlocks chunk, int y, int insetNS, int insetWE) {
		double tries = generator.getSettings().residents.floors();
		int count = (int) Math.floor(tries);
		if (chunkOdds.playOdds(tries - count))
			count++;
		int x1 = Math.max(1, insetWE + 1), x2 = Math.min(14, 14 - insetWE), z1 = Math.max(1, insetNS + 1),
				z2 = Math.min(14, 14 - insetNS);
		if (x2 <= x1 || z2 <= z1)
			return;
		for (int i = 0; i < count; i++)
			for (int look = 0; look < 6; look++) {
				int x = chunkOdds.calcRandomRange(x1, x2), z = chunkOdds.calcRandomRange(z1, z2);
				if (isStairClaimed(x, z) || !chunk.isEmpty(x, y, z) || !chunk.isEmpty(x, y + 1, z)
						|| !chunk.isSturdyTop(x, y - 1, z))
					continue;
				generator.spawnProvider.spawnResident(generator, chunk, chunkOdds, x, y, z);
				break;
			}
	}

	protected void drawInteriorParts(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			RoomProvider rooms, int floor, int floorAt, int floorHeight, int insetNS, int insetWE, boolean allowRounded,
			Material materialWall, Material materialGlass, StairWell stairLocation, Material materialStair,
			Material materialStairWall, Material materialPlatform, boolean drawStairWall, boolean drawStairs,
			boolean topFloor, boolean singleFloor, Surroundings heights) {

		// (a building to let is a shell from wall to wall: no rooms of walls with nothing in them)
		drawInteriorParts(generator, chunk, context, vacantBare(generator) ? InteriorStyle.COLUMNS_ONLY
				: getFloorsInteriorStyle(floor), rooms, floor, floorAt, floorHeight,
				insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation, materialStair,
				materialStairWall, materialPlatform, drawStairWall, drawStairs, topFloor, singleFloor, heights);
	}

	public enum DoorStyle {
		NONE, HOLE, WOOD
	}

	private void drawInteriorParts(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			InteriorStyle style, RoomProvider rooms, int floor, int floorAt, int floorHeight, int insetNS, int insetWE,
			boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairLocation,
			Material materialStair, Material materialStairWall, Material materialPlatform, boolean drawStairWall,
			boolean drawStairs, boolean topFloor, boolean singleFloor, Surroundings heights) {

		// the stairwell claims its cells before ANY furnisher runs (see BuildingLot.claimStairs)
		// with the height drawStairs is given (the floor's height less one put the claim a cell off), and the head of
		// the flight that comes up from the floor below, which the top floor has no flight of its own to cover
		claimStairs(chunk, aboveFloorHeight, drawStairs ? stairLocation : StairWell.NONE, drawStairWall);
		// a floor of flats is planned whole, from the stairs' claim as it stands now (8.2: Support/FlatPlan).
		// A chunk with no neighbour of its building on this floor, and a floor set in by three or more (a tapered
		// tower's narrow storeys: beside a hall there, only strips two cells deep are left), is a studio: one open
		// room round the stairs. The inset is the whole building's on a floor, so its chunks agree.
		flatPlan = null;
		curved = null;
		floorUse = style == InteriorStyle.EMPTY ? FloorUse.ORDINARY : floorUse(generator, floor);
		if (floor <= 0)
			storageFloors = 0;
		if (floorUse == FloorUse.FLATS || floorUse == FloorUse.GRAND_FLATS || floorUse == FloorUse.LOBBY) {
			// a building kind from data (8.2), its floors planned by what the kind says they are
			StairWell up = drawStairs ? stairLocation : StairWell.NONE,
					here = drawStairs || drawStairWall ? stairLocation : StairWell.NONE;
			if (allowRounded)
				curved = WorkFloors.outside(this, chunk, new WorkFloors.Site(floor, height, floorAt, floorHeight, insetNS,
						insetWE, here, up, drawStairWall, heights, List.of(), true));
			if (floorUse == FloorUse.GRAND_FLATS)
				flatPlan = planGrand(generator, chunk, floor, insetNS, insetWE, drawStairWall, heights, here);
			if (flatPlan == null)
				flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE, up, drawStairWall, heights, here,
						floorUse == FloorUse.LOBBY || insetNS > 2 || insetWE > 2 || !heights.toNorth() && !heights.toSouth()
								&& !heights.toWest() && !heights.toEast(), floorUse == FloorUse.LOBBY);
		} else if (floor >= 1 && style == InteriorStyle.WALLS_OFFICES && !allowRounded && plansFlats()) {
			boolean studio = insetNS > 2 || insetWE > 2 || !heights.toNorth() && !heights.toSouth()
					&& !heights.toWest() && !heights.toEast();
			if (!studio || plansStudios())
				flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE,
						drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights,
						drawStairs || drawStairWall ? stairLocation : StairWell.NONE, studio, false);
		} else if (floor == 0 && height == 1 && style == InteriorStyle.WALLS_OFFICES && !allowRounded && plansFlats()) {
			// a block of one storey has nowhere else to live (the owner, 2026-12-28: "all lobby no apartment"): its
			// flats are on the ground, off what lies inside the street doors. One chunk with stairs in its middle has
			// no floor for a hall and flats too: it is one home, its street doors the way in
			boolean stairsHere = drawStairs || drawStairWall;
			if (stairsHere && plansStudios() && !heights.toNorth() && !heights.toSouth() && !heights.toWest()
					&& !heights.toEast())
				flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE,
						drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights, stairLocation, true, false);
			if (flatPlan == null)
				flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE,
						drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights,
						stairsHere ? stairLocation : StairWell.NONE, false, false);
		} else if (floor == 0 && style == InteriorStyle.WALLS_OFFICES && !allowRounded && plansFlats()
				&& plansLobbies())
			// and its ground floor is the lobby: open, the stairs standing in it
			flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE,
					drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights,
					drawStairs || drawStairWall ? stairLocation : StairWell.NONE, true, true);
		if (flatPlan != null && flatPlan.storage) {
			storageFloors++;
			storageOnTop = topFloor;
		}
		// (the probe's record of what each floor of flats was planned as: scripts/room_map.py reads it)
		// and so does an atrium's void, with the railing round it
		List<int[]> atria = atriumCorners(heights);
		for (int[] at : atria) // the corner room it replaces, walls and all
			claimRect(at[0] == 1 ? 11 : 0, at[1] == 1 ? 11 : 0, at[0] == 1 ? 15 : 4, at[1] == 1 ? 15 : 4);
		claimExtra(floor);
		// and every cell with no ceiling over it, which is out of doors: a rounded corner's porch behind its screen of
		// columns, a strip past a wall that the floor above does not cover (the owner's 1.21.1 look, 2026-12-06: "room
		// items leaking outside the buildings ... sometimes theres a pillar in the corner - so more building is outside")
		claimOpenSky(chunk, floorAt, floorHeight);
		// 8.2: an office's and a shop's floors are planned whole too, whatever style the building rolled but EMPTY
		// (Plats/WorkFloors); an office's way in is a lobby as a block of flats' is
		workPlan = null;
		WorkFloors.Site site = null;
		if (floorUse == FloorUse.LOBBY && flatPlan != null) {
			site = new WorkFloors.Site(floor, height, floorAt, floorHeight, insetNS, insetWE,
					drawStairs || drawStairWall ? stairLocation : StairWell.NONE,
					drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights, atria, allowRounded);
			if (officesAbove(generator)) {
				WorkFloors.officeLobby(this, chunk, flatPlan, site);
				claimOpenSky(chunk, floorAt, floorHeight);
			}
		}
		if (flatPlan == null && style != InteriorStyle.EMPTY && plansWork()) {
			site = new WorkFloors.Site(floor, height, floorAt, floorHeight, insetNS, insetWE,
					drawStairs || drawStairWall ? stairLocation : StairWell.NONE,
					drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights, atria,
					allowRounded);
			if (atria.isEmpty() && worksLobby(floor, heights)) {
				flatsEast = flatsSouth = true; // no wall toward the chunks beside it
				flatPlan = planFlats(generator, chunk, floor, insetNS, insetWE,
						drawStairs ? stairLocation : StairWell.NONE, drawStairWall, heights,
						drawStairs || drawStairWall ? stairLocation : StairWell.NONE, true, true);
				if (flatPlan != null) {
					WorkFloors.officeLobby(this, chunk, flatPlan, site);
					claimOpenSky(chunk, floorAt, floorHeight);
				}
			}
			if (flatPlan == null)
				workPlan = planWork(generator, chunk, site);
			workLights = workPlan == null ? null : WorkFloors.lights(workPlan);
			if (workPlan instanceof me.daddychurchill.CityWorld.Support.ShopPlan shop && floor == 0) {
				shopFloor = shop;
				shopFloorAt = floorAt;
			}
		}

		// calculate initial door state
		DoorStyle drawInteriorDoors = DoorStyle.NONE;
		java.util.Arrays.fill(doorways, false);

		// need to do more stuff?
		boolean drawNarrowInteriors = forceNarrowInteriorMode || (!heights.toNorthWest() && !heights.toNorthEast()
				&& !heights.toSouthWest() && !heights.toSouthEast());
		if (drawNarrowInteriors && (insetNS > 1 || insetWE > 1))
			drawNarrowInteriors = false;

		// let's do it!
		if (flatPlan != null) {
			drawFlats(generator, chunk, flatPlan, floor, floorAt, floorHeight, materialWall);
			if (site != null)
				WorkFloors.lobbyDrawn(this, chunk, flatPlan, site);
		} else if (workPlan != null)
			WorkFloors.draw(generator, this, chunk, workPlan, site, materialWall, interiorDoorMaterial);
		else
		switch (style) {
		case EMPTY:
			break;
		case COLUMNS_ONLY:
			drawInteriorColumns(generator, chunk, context, drawNarrowInteriors, floor, floorAt, floorHeight, insetNS,
					insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			break;
		case COLUMNS_OFFICES:
			drawInteriorColumns(generator, chunk, context, drawNarrowInteriors, floor, floorAt, floorHeight, insetNS,
					insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			drawInteriorRooms(generator, chunk, context, drawNarrowInteriors, rooms, floor, floorAt, floorHeight,
					insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			break;
		case WALLS_ONLY:
			drawInteriorWalls(generator, chunk, context, drawNarrowInteriors, floor, floorAt, floorHeight, insetNS,
					insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			drawInteriorDoors = DoorStyle.HOLE;
			break;
		case WALLS_OFFICES:
			drawInteriorWalls(generator, chunk, context, drawNarrowInteriors, floor, floorAt, floorHeight, insetNS,
					insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			noteDoorways(generator, chunk, context, drawNarrowInteriors, floor, floorAt, floorHeight, insetNS, insetWE,
					allowRounded, materialWall, materialGlass, stairLocation, heights);
			drawInteriorRooms(generator, chunk, context, drawNarrowInteriors, rooms, floor, floorAt, floorHeight,
					insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
			drawInteriorDoors = DoorStyle.WOOD;
			break;
		case RANDOM:
			if (chunkOdds.flipCoin())
				drawInteriorParts(generator, chunk, context, InteriorStyle.COLUMNS_OFFICES, rooms, floor, floorAt,
						floorHeight, insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation,
						materialStair, materialStairWall, materialPlatform, drawStairWall, drawStairs, topFloor,
						singleFloor, heights);
			else
				drawInteriorParts(generator, chunk, context, InteriorStyle.WALLS_OFFICES, rooms, floor, floorAt,
						floorHeight, insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation,
						materialStair, materialStairWall, materialPlatform, drawStairWall, drawStairs, topFloor,
						singleFloor, heights);

			// all done, don't do anymore
			return;
		}

		// fancy walls... maybe
		if (drawStairWall) {
			drawStairsWalls(generator, chunk, floorAt, aboveFloorHeight, stairLocation, materialStairWall,
					floor == height - 1, floor == 0 && depth == 0);
		}

		// put up more doors?
		if (drawInteriorDoors != DoorStyle.NONE) {
			drawInteriorDoors(generator, chunk, context, drawInteriorDoors, drawNarrowInteriors, floor, floorAt,
					floorHeight, insetNS, insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
		}

		// light the floor — interiors were pitch dark (playtested by night vision). Lights HANG in
		// the air below the ceiling because the ceiling block is the next floor's floor. EMPTY
		// style stays dark on purpose: those are the derelict shells.
		if (flatPlan != null)
			lightFlats(chunk, flatPlan, floorAt, aboveFloorHeight);
		else if (style != InteriorStyle.EMPTY)
			lightInterior(generator, chunk, floorAt, aboveFloorHeight, insetNS, insetWE);

		// more stairs and such
		if (drawStairs) {
			drawStairs(generator, chunk, floorAt, aboveFloorHeight, stairLocation, materialStair, materialPlatform);
		}

		// the atrium is cut after the walls, rooms and stairs of this floor and before the sweep that furnishes and
		// hangs art, so nothing is left standing in the void or hung on a wall that is about to go
		for (int[] at : atria)
			cutAtrium(chunk, at, floor, floorAt, floorHeight, topFloor, materialWall);
		if (!atria.isEmpty())
			clearHalfDoors(chunk, floorAt);

		// the coverage sweep runs AFTER the stairs so bare-floor detection sees them
		// _ONLY styles too: per-floor style resolution hands some floors of furnished buildings a
		// roomless style, which playtested as broken-empty stair strips, not intentional bareness
		// the way in before the sweep (7.4, issue #11): every door keeps its way through clear, and the front door
		// was cut after the sweep had already stood a chest or a lamp where you step in
		drawExteriorDoors(generator, chunk, context, floor, floorAt, floorHeight, insetNS, insetWE, allowRounded,
				materialWall, materialGlass, stairLocation, heights);
		if (flatPlan != null && floor == 0)
			drawDoormats(chunk, flatPlan, floorAt);
		// a sign over the way out, inside, where a mod has one (7.4; never in a ruin, nothing rolled)
		if (floor == 0 && style != InteriorStyle.EMPTY && !buildingsDecay(generator))
			me.daddychurchill.CityWorld.Support.Furniture.exitSigns(chunk, floorAt);

		keepDoorsClear(chunk, floorAt);
		if (workPlan != null)
			WorkFloors.dress(generator, this, chunk, workPlan, site);
		else if (style != InteriorStyle.EMPTY && style != InteriorStyle.RANDOM)
			me.daddychurchill.CityWorld.Support.Furniture.keepingClear(this::isKeptClear,
					() -> sweepBareFloor(generator, chunk, rooms, floor, floorAt, floorHeight, insetNS, insetWE,
							materialWall, materialGlass, heights));
		if (site != null && flatPlan != null)
			WorkFloors.lobbyDressed(this, chunk, flatPlan, site);

		// vacant buildings advertise (owner request): a FOR SALE sign beside the front door
		if (floor == 0 && "Vacant".equals(getInteriorDescription()))
			placeForSaleSign(chunk, floorAt, insetNS, insetWE);
	}

	/** Whether this is a building to let whose floors are open and all but bare (8.2, Support/FitVacant). */
	protected final boolean vacantBare(CityWorldGenerator generator) {
		return generator.flatWalls && generator.getSettings().interiors.vacant().bare()
				&& "Vacant".equals(getInteriorDescription());
	}

	// ---- 8.2: an office's or a shop's floor, planned (WorkFloors) ---------------------------------------------

	// the floor being drawn, when it is planned, and where its lights hang; a store's ground floor, for ShopFitter
	private me.daddychurchill.CityWorld.Support.FloorGrid workPlan;

	/**
	 * Whether a machine stood by itself (a cash machine) would be in the way on the floor just drawn, where that was
	 * planned: inside one of its rooms (one stood before the judge's bench), in the way of a chair or a desk, or where
	 * it parts the floor.
	 */
	protected final boolean inTheWay(RealBlocks chunk, int x, int y, int z) {
		return workPlan != null && (workPlan.beside(x, z)
				|| me.daddychurchill.CityWorld.Support.Furniture.shutsOff(chunk, y, java.util.List.of(new int[] { x, y, z })));
	}
	private int[][] workLights;
	private me.daddychurchill.CityWorld.Support.ShopPlan shopFloor;
	private int shopFloorAt;

	/** Whether this lot's floors are planned as an office's or a shop's ({@link #planWork}). */
	protected boolean plansWork() {
		return false;
	}

	/** Whether this chunk's floor is a lobby, as a block of flats' ground floor is. */
	protected boolean worksLobby(int floor, Surroundings heights) {
		return false;
	}

	/** The plan of one floor of this chunk, or null: it is laid on the grid. */
	protected me.daddychurchill.CityWorld.Support.FloorGrid planWork(CityWorldGenerator generator, RealBlocks chunk,
			WorkFloors.Site site) {
		return null;
	}

	/** What a warehouse keeps on its racks. */
	protected me.daddychurchill.CityWorld.Support.DepotFitter.Goods stored() {
		return me.daddychurchill.CityWorld.Support.DepotFitter.Goods.MIXED;
	}

	/** A store's ground floor as it was planned; null where it was not. */
	public me.daddychurchill.CityWorld.Support.ShopPlan shopFloor() {
		return shopFloor;
	}

	public int shopFloorAt() {
		return shopFloorAt;
	}

	// ---- 8.2: a floor of flats, planned (Support/FlatPlan) ----------------------------------------------------

	/** Whether this lot's floors above the ground are planned as flats: an apartment block's (OfficeBuildingLot). */
	protected boolean plansFlats() {
		return false;
	}

	/** What a floor is planned as in a building kind from data (8.2); {@code ORDINARY}: as the lot's own class says. */
	protected enum FloorUse {
		ORDINARY, FLATS, GRAND_FLATS, LOBBY, OFFICES, CUBICLES, SHOP, CITY_HALL, COURT, SCHOOL, LIBRARY, BUNKS, MESS, CELLS
	}

	/** What this lot's kind says a floor is. */
	protected FloorUse floorUse(CityWorldGenerator generator, int floor) {
		return FloorUse.ORDINARY;
	}

	/** Whether this lot draws the walls between it and the chunks of its building to the west and the north. */
	protected boolean plansWalls() {
		return plansFlats();
	}

	/** Whether the lobby being drawn is an office building's, which has no letter boxes. */
	protected boolean officesAbove(CityWorldGenerator generator) {
		return false;
	}

	/** The use of the floor being drawn. */
	protected FloorUse floorUse = FloorUse.ORDINARY;
	// the cells inside the outer lines of the floor being drawn that lie outside its rounded corners; null: none has any
	private boolean[] curved;

	/** The corners of an L (FlatPlan.innerCorners), and whatever a rounded corner cuts off. */
	private boolean[] outerCells(int insetNS, int insetWE, Surroundings heights) {
		boolean[] out = me.daddychurchill.CityWorld.Support.FlatPlan.innerCorners(insetWE, insetNS, heights.toNorth(),
				heights.toSouth(), heights.toWest(), heights.toEast(), heights.toNorthWest(), heights.toNorthEast(),
				heights.toSouthWest(), heights.toSouthEast());
		for (int c = 0; curved != null && c < 256; c++)
			out[c] |= curved[c];
		return out;
	}

	// a tower's homes lie over each other: one plan serves a dozen floors of one shape
	private final java.util.Map<String, me.daddychurchill.CityWorld.Support.FlatPlan> grandPlans = new java.util.HashMap<>();

	/**
	 * A floor that is one large home a chunk (Support/GrandPlan): its own stairs and landing, walls to the homes in the
	 * chunks beside it. Null where the chunk has no stairs of its own, or no room for one.
	 */
	private me.daddychurchill.CityWorld.Support.FlatPlan planGrand(CityWorldGenerator generator, RealBlocks chunk,
			int floor, int insetNS, int insetWE, boolean arriving, Surroundings heights, StairWell well) {
		int[] mouth = well == StairWell.NONE ? null : stairMouth(chunk, aboveFloorHeight, well, arriving);
		if (mouth == null)
			return null;
		boolean n = heights.toNorth(), s = heights.toSouth(), w = heights.toWest(), e = heights.toEast();
		int x1 = w ? 0 : insetWE + 1, x2 = 15 - (e ? 0 : insetWE + 1), z1 = n ? 0 : insetNS + 1,
				z2 = 15 - (s ? 0 : insetNS + 1);
		boolean[] outer = outerCells(insetNS, insetWE, heights);
		me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Flats set = generator.getSettings().interiors.flats();
		String key = x1 + " " + x2 + " " + z1 + " " + z2 + " " + n + s + w + e + java.util.Arrays.toString(mouth) + floor / 12
				+ java.util.Arrays.hashCode(outer);
		me.daddychurchill.CityWorld.Support.FlatPlan plan = grandPlans.computeIfAbsent(key, k -> me.daddychurchill.CityWorld.Support.FlatPlan
				.of(new me.daddychurchill.CityWorld.Support.FlatPlan.Shape(x1, x2, z1, z2, false, false, false, false, n,
						s && !flatsSouth, w, e && !flatsEast, outer, null, null,
						me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x6772616E64L,
								chunk.getBlockX(0), floor / 12, chunk.getBlockZ(0)),
						set.flatSize(), set.roomSize(), set.bathroomFrom(),
						new me.daddychurchill.CityWorld.Support.FlatPlan.Stairs(mouth[0], mouth[1], mouth[2]), false, false, null,
						true)));
		if (plan != null) {
			claimStairs(chunk, aboveFloorHeight, StairWell.NONE); // walled in by the plan, as a studio's are
			flatLobby = new boolean[256];
		}
		return plan;
	}

	/** Whether its ground floor is an open lobby ({@code interiors.flats.lobbies}). */
	protected boolean plansLobbies() {
		return false;
	}

	/** Whether its floors too small for flats off a hall are studios ({@code interiors.flats.studios}). */
	protected boolean plansStudios() {
		return false;
	}

	// whether the neighbour there plans its floors too, and so draws the wall between us
	private boolean flatsEast, flatsSouth;
	// the floor being drawn, when it is planned
	private me.daddychurchill.CityWorld.Support.FlatPlan flatPlan;
	private boolean[] flatLobby;
	// the storage floors drawn so far (the lowest has the caretaker's corner), and whether this one is the top floor
	private int storageFloors;
	private boolean storageOnTop;

	/**
	 * This chunk's part of a floor of flats. The hall runs to every neighbour west and east, and north or south
	 * only at the west end of each stretch two rows of the building share, which each chunk can tell from the eight
	 * round it and which the chunk on the other side of that edge works out the same way.
	 */
	private me.daddychurchill.CityWorld.Support.FlatPlan planFlats(CityWorldGenerator generator, RealBlocks chunk,
			int floor, int insetNS, int insetWE, StairWell stairs, boolean arriving, Surroundings heights,
			StairWell well, boolean studio, boolean lobbyFloor) {
		me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Flats set = generator.getSettings().interiors.flats();
		if (studio)
			return planStudio(generator, chunk, floor, insetNS, insetWE, arriving, heights, well, set, lobbyFloor);
		boolean[] lobby = new boolean[256], core = new boolean[256];
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				lobby[x * 16 + z] = isStairClaimed(x, z);
		stairCore(chunk, aboveFloorHeight, stairs, arriving, core);
		flatLobby = lobby;
		boolean n = heights.toNorth(), s = heights.toSouth(), w = heights.toWest(), e = heights.toEast();
		int x1 = w ? 0 : insetWE + 1, x2 = 15 - (e ? 0 : insetWE + 1), z1 = n ? 0 : insetNS + 1,
				z2 = 15 - (s ? 0 : insetNS + 1);
		return me.daddychurchill.CityWorld.Support.FlatPlan.of(new me.daddychurchill.CityWorld.Support.FlatPlan.Shape(
				x1, x2, z1, z2, n && !(w && heights.toNorthWest()), s && !(w && heights.toSouthWest()), w, e, n,
				s && !flatsSouth, w,
				e && !flatsEast,
				outerCells(insetNS, insetWE, heights), lobby, core,
				me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x666C617473L,
						chunk.getBlockX(0), floor, chunk.getBlockZ(0)),
				set.flatSize(), set.roomSize(), set.bathroomFrom(), null, false, false,
				floor == 0 ? streetDoors(x1, x2, z1, z2, n, s, w, e) : null));
	}

	/**
	 * The cell inside each street door of a ground floor (north, south, west, east; the middle of the three cells
	 * drawExteriorDoors cuts), -1 for none. Only the doors that will be cut (doExteriorDoor: a chunk of even x has its
	 * doors west and east, one of odd x north and south): the first cut of this took every open side for a door, kept
	 * ways to blank walls and would have turned a lobby's desk to one (found 2026-12-28, before any release).
	 */
	private int[] streetDoors(int x1, int x2, int z1, int z2, boolean n, boolean s, boolean w, boolean e) {
		boolean doorsWE = getChunkX() % 2 == 0;
		if (curved != null) // a building with rounded corners has its doors at them
			return WorkFloors.roundedDoors(doorsWE, x1, x2, z1, z2, n, s, w, e);
		return new int[] { n || doorsWE ? -1 : 6 * 16 + z1, s || doorsWE ? -1 : 9 * 16 + z2,
				w || !doorsWE ? -1 : x1 * 16 + 9, e || !doorsWE ? -1 : x2 * 16 + 6 };
	}

	/**
	 * A studio floor: one open room round the stairwell, a lobby at the stairs' mouth, a bathroom beside it. Null
	 * (the floor keeps the grid) where the stairs here are not the one-ended kind, or the floor is too small.
	 */
	private me.daddychurchill.CityWorld.Support.FlatPlan planStudio(CityWorldGenerator generator, RealBlocks chunk,
			int floor, int insetNS, int insetWE, boolean arriving, Surroundings heights, StairWell well,
			me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Flats set, boolean lobby) {
		int[] mouth = null;
		if (well != StairWell.NONE) {
			mouth = stairMouth(chunk, aboveFloorHeight, well, arriving);
			if (mouth == null)
				return null;
		}
		boolean n = heights.toNorth(), s = heights.toSouth(), w = heights.toWest(), e = heights.toEast();
		int x1 = w ? 0 : insetWE + 1, x2 = 15 - (e ? 0 : insetWE + 1), z1 = n ? 0 : insetNS + 1,
				z2 = 15 - (s ? 0 : insetNS + 1);
		int[] entrances = lobby || floor == 0 ? streetDoors(x1, x2, z1, z2, n, s, w, e) : null;
		// the chunks of one building stand open to each other on such a floor: a wall only toward a neighbour
		// that does not plan its floors
		me.daddychurchill.CityWorld.Support.FlatPlan.Shape shape = new me.daddychurchill.CityWorld.Support.FlatPlan.Shape(
				x1, x2, z1, z2, false, false,
						false, false, false, s && !flatsSouth, false, e && !flatsEast,
						outerCells(insetNS, insetWE, heights), null, null,
						me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x73747564696FL,
								chunk.getBlockX(0), floor, chunk.getBlockZ(0)),
						set.flatSize(), set.roomSize(), set.bathroomFrom(),
						mouth == null ? null
								: new me.daddychurchill.CityWorld.Support.FlatPlan.Stairs(mouth[0], mouth[1], mouth[2]),
						true, lobby, entrances);
		me.daddychurchill.CityWorld.Support.FlatPlan plan = me.daddychurchill.CityWorld.Support.FlatPlan.of(shape);
		// a storey that stands alone and is too small to live on is the building's storage. Not one with another
		// chunk of the building beside it: a narrow strip there is the way from the stairs into that chunk's loft
		if (!lobby && floor > 0 && !n && !s && !w && !e && (plan == null || plan.rooms.get(0).cells < set.storage().studioSize())
				&& me.daddychurchill.CityWorld.worldgen.RoomFiles.unit(me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(
						generator.getWorldSeed(), 0x73746F7265L, chunk.getBlockX(0), floor, chunk.getBlockZ(0)))
						< set.storage().floors()) {
			me.daddychurchill.CityWorld.Support.FlatPlan store = me.daddychurchill.CityWorld.Support.FlatPlan.storage(shape);
			if (store != null)
				plan = store;
		}
		if (plan == null && !lobby && floor > 0 && (n || s || w || e))
			plan = me.daddychurchill.CityWorld.Support.FlatPlan.landing(shape);
		if (plan != null) {
			// the stairwell is walled in by the plan: its claim is the plan's hall, not the ring round the flights
			claimStairs(chunk, aboveFloorHeight, StairWell.NONE);
			flatLobby = new boolean[256];
			// one reception desk a block, not one a street door: each chunk plans alone, so the desk is the chunk's
			// with none of its building to the north or the west (a rectangle has one such, an L or a U two)
			if (lobby && (n || w)) {
				plan.deskDoor = -1;
				for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
					if (room.zones != null)
						for (me.daddychurchill.CityWorld.Support.FlatPlan.Room zone : room.zones)
							if (zone.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.RECEPTION)
								zone.role = me.daddychurchill.CityWorld.Support.FlatPlan.Role.LOUNGE;
			}
		}
		return plan;
	}

	/** The plan's walls and doorways, then each room furnished as what it is. */
	private void drawFlats(CityWorldGenerator generator, RealBlocks chunk,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, int floor, int y1, int floorHeight,
			Material materialWall) {
		int y2 = y1 + floorHeight;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				byte kind = plan.kind[x * 16 + z];
				if (kind == me.daddychurchill.CityWorld.Support.FlatPlan.WALL)
					chunk.setBlocks(x, y1, y2, z, materialWall);
				else if (kind == me.daddychurchill.CityWorld.Support.FlatPlan.HALL) {
					claimRect(x, z, x, z); // the hall is walked, not furnished
					keepCellClear(x, z);
				}
			}
		for (me.daddychurchill.CityWorld.Support.FlatPlan.Door door : plan.doors) {
			keepDoorwayClear(door.x(), door.z(), door.alongZ());
			me.daddychurchill.CityWorld.Support.FlatPlan.Role into = plan.rooms.get(door.room()).role;
			// a kitchen or a dining room stands open to the room before it; every other room has a door
			if (!door.front() && (into == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN
					|| into == me.daddychurchill.CityWorld.Support.FlatPlan.Role.DINING))
				chunk.clearBlocks(door.x(), y1, y1 + 2, door.z());
			else
				chunk.setDoor(door.x(), y1, door.z(), interiorDoorMaterial,
						door.alongZ() ? BlockFace.WEST_NORTH_WEST : BlockFace.NORTH_NORTH_WEST);
		}
		// the way through each flat, door to door, is kept clear by everything that furnishes
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				if (plan.way[x * 16 + z])
					keepCellClear(x, z);
		if (!generator.getSettings().includeBuildingInteriors)
			return;
		// on their own dice: the furnishers read the floor as they go (see PlatLot.withForkedDice)
		withForkedDice(() -> me.daddychurchill.CityWorld.Support.Furniture.keepingWhole(this::isKeptClear, () -> {
			boolean[] kitchens = new boolean[plan.units];
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
				kitchens[room.unit] |= room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN;
			kitchenCorners(generator, chunk, plan, kitchens, y1, floorHeight);
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
				if (room.zones == null)
					furnishFlatRoom(generator, chunk, plan, room, kitchens[room.unit], y1, floorHeight);
				else {
					// a studio: each part of its floor furnished as what it is, nothing between them
					// (a lobby floor has no kitchen and wants none: its places to sit are not given a kitchen end)
					boolean kitchen = plan.lobbyFloor;
					kitchen |= plan.isGrand() && kitchens[room.unit]; // a great room with the kitchen off it
					for (me.daddychurchill.CityWorld.Support.FlatPlan.Room zone : room.zones)
						kitchen |= zone.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN;
					for (me.daddychurchill.CityWorld.Support.FlatPlan.Room zone : room.zones)
						furnishFlatRoom(generator, chunk, plan, zone, kitchen, y1, floorHeight);
				}
		}));
		clearFlatWays(chunk, plan, y1);
	}

	/** A block's ground floor: a mat inside each street door that was cut (a door, not a ruin's hole). After the doors. */
	private void drawDoormats(RealBlocks chunk, me.daddychurchill.CityWorld.Support.FlatPlan plan, int y) {
		if (plan.entrances() == null)
			return;
		for (int side = 0; side < plan.entrances().length; side++) {
			int at = plan.entrances()[side];
			if (at >= 0 && at < 256 && chunk.isBesideDoor(at / 16, y, at % 16))
				me.daddychurchill.CityWorld.Support.Furniture.doormat(chunk, at / 16, y, at % 16, side < 2);
		}
	}

	/** A thin piece on a wall, five pixels deep at most: a towel rack, a cabinet door. */
	private static boolean onTheWall(net.minecraft.world.phys.shapes.VoxelShape shape) {
		var box = shape.bounds();
		return box.getXsize() <= 5.0 / 16 && (box.minX <= 0.01 || box.maxX >= 0.99)
				|| box.getZsize() <= 5.0 / 16 && (box.minZ <= 0.01 || box.maxZ >= 0.99);
	}

	/**
	 * Whatever was stood in a flat's way through all the same is taken out again: a furnisher that places a piece
	 * of several cells may only have asked about one of them. A bed goes whole. Returns the cells cleared.
	 */
	private int clearFlatWays(RealBlocks chunk, me.daddychurchill.CityWorld.Support.FlatPlan plan, int y) {
		int cleared = 0;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				if (!plan.way[x * 16 + z] || plan.kind[x * 16 + z] != me.daddychurchill.CityWorld.Support.FlatPlan.ROOM)
					continue;
				boolean blocked = false;
				for (int dy = 0; dy <= 1; dy++) {
					var state = chunk.getActualBlock(x, y + dy, z).getBlockData();
					var shape = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
							net.minecraft.core.BlockPos.ZERO);
					if (shape.isEmpty() || dy == 0 && shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.2)
						continue; // air, a carpet, a plate
					if (dy == 1 && onTheWall(shape))
						continue; // a towel rack: one walks past it
					blocked = true;
					if (state.getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
						var facing = state.getValue(net.minecraft.world.level.block.BedBlock.FACING);
						if (state.getValue(net.minecraft.world.level.block.BedBlock.PART)
								== net.minecraft.world.level.block.state.properties.BedPart.HEAD)
							facing = facing.getOpposite();
						int ox = x + facing.getStepX(), oz = z + facing.getStepZ();
						if (ox >= 0 && ox < 16 && oz >= 0 && oz < 16)
							chunk.clearBlocks(ox, y, y + 2, oz);
					}
				}
				if (blocked) {
					chunk.clearBlocks(x, y, y + 2, z);
					cleared++;
				}
			}
		return cleared;
	}

	/**
	 * One room of a flat, as a house's rooms are furnished: a room file of that use where a pack has one
	 * ({@code house/kitchen} ...), else CityWorld's own. The bounds given are the room's walls. A flat with no
	 * kitchen of its own has one along the first wall of its living room, where that room is long enough for both.
	 */
	private void furnishFlatRoom(CityWorldGenerator generator, RealBlocks chunk,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, me.daddychurchill.CityWorld.Support.FlatPlan.Room room,
			boolean flatHasKitchen, int y, int height) {
		int x1 = room.x1 - 1, x2 = room.x2 + 1, z1 = room.z1 - 1, z2 = room.z2 + 1;
		if (room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.STORE) {
			// a store room off the hall, or a whole storey of storage (its top one with the boiler, its lowest with
			// the caretaker's corner)
			var set = generator.getSettings().interiors.flats().storage();
			long where = me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x73746F636BL,
					chunk.getBlockX(0), chunk.getBlockZ(0));
			keepFitted(room, me.daddychurchill.CityWorld.Support.FitStore.furnish(generator, chunk, x1, x2, y, z1, z2,
					!plan.storage,
					plan.storage && storageFloors == 1
							&& me.daddychurchill.CityWorld.worldgen.RoomFiles.unit(where) < set.caretaker(),
					plan.storage && storageOnTop
							&& me.daddychurchill.CityWorld.worldgen.RoomFiles.unit(~where) < set.boiler()));
			// and nothing more: the later pass would hang its shelf on a stack of boxes
			for (int x = Math.max(0, room.x1); x <= Math.min(15, room.x2); x++)
				for (int z = Math.max(0, room.z1); z <= Math.min(15, room.z2); z++)
					keepCellClear(x, z);
			return;
		}
		if (plan.isGrand() && room.role != me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN
				&& room.role != me.daddychurchill.CityWorld.Support.FlatPlan.Role.BATHROOM) {
			furnishGrand(generator, chunk, plan, room, y, height);
			return;
		}
		boolean sleeps = room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.STUDIO;
		me.daddychurchill.CityWorld.Support.FitKitchen.Corner fitted = kitchenCorner.get(room);
		if (fitted != null) {
			x1 = fitted.x1();
			x2 = fitted.x2();
			z1 = fitted.z1();
			z2 = fitted.z2();
		} else if (!me.daddychurchill.CityWorld.Support.FitKitchen.fits(generator) // (it had its own in kitchenCorners)
				&& (sleeps || room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.LIVING && !flatHasKitchen)) {
			// the kitchen end: four cells of the room's length, counter against the wall
			if (x2 - x1 >= 9) {
				furnishAs(generator, chunk, "kitchen", x1, x1 + 4, y, z1, z2, height);
				x1 += 3;
			} else if (z2 - z1 >= 9) {
				furnishAs(generator, chunk, "kitchen", x1, x2, y, z1, z1 + 3, height);
				z1 += 2;
			}
		}
		if (room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.RECEPTION
				|| room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.MAIL
				|| room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.LOUNGE) {
			furnishLobby(generator, chunk, plan, room, x1, x2, y, z1, z2, height);
			return;
		}
		// a bathroom or a kitchen fitted out as one (Support/Fit*), unless a room file has it
		boolean bathroom = room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.BATHROOM,
				cooks = room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN;
		if (bathroom)
			me.daddychurchill.CityWorld.Support.FrostedGlass.frost(generator, chunk, x1, x2, y, z1, z2, height, getConnectedKey());
		if (bathroom && me.daddychurchill.CityWorld.Support.FitBathroom.fits(generator)
				|| cooks && me.daddychurchill.CityWorld.Support.FitKitchen.fits(generator)) {
			if (me.daddychurchill.CityWorld.worldgen.RoomFiles.drawHouseRoom(generator, chunk,
					bathroom ? "bathroom" : "kitchen", x1, x2, y, z1, z2, height))
				return;
			// a flat's walls may be the neighbour chunk's to draw; a loft's parts stand open to each other
			keepFitted(room, bathroom
					? me.daddychurchill.CityWorld.Support.FitBathroom.furnish(generator, chunk, chunkOdds, x1, x2, y, z1,
							z2, !plan.studio, !laundryInKitchen(generator, plan, room.unit))
					: me.daddychurchill.CityWorld.Support.FitKitchen.furnish(generator, chunk, chunkOdds, x1, x2, y, z1,
							z2, !plan.studio));
			return;
		}
		furnishAs(generator, chunk, switch (room.role) {
		case STUDIO, BEDROOM -> "bedroom";
		case LIVING -> "living";
		case KITCHEN -> "kitchen";
		case DINING -> "dining";
		case BATHROOM -> "bathroom";
		case STORE, RECEPTION, MAIL, LOUNGE, STUDY, WARDROBE, FOYER -> throw new IllegalStateException();
		}, x1, x2, y, z1, z2, height);
	}

	/** A room of a large home (Support/FitGrand), or a pack's room file for that use where it has one. */
	private void furnishGrand(CityWorldGenerator generator, RealBlocks chunk,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, me.daddychurchill.CityWorld.Support.FlatPlan.Room room,
			int y, int height) {
		int x1 = room.x1 - 1, x2 = room.x2 + 1, z1 = room.z1 - 1, z2 = room.z2 + 1;
		me.daddychurchill.CityWorld.Support.FitKitchen.Corner fitted = kitchenCorner.get(room);
		if (fitted != null) {
			x1 = fitted.x1();
			x2 = fitted.x2();
			z1 = fitted.z1();
			z2 = fitted.z2();
		}
		String use = switch (room.role) {
		case BEDROOM -> "bedroom";
		case LIVING -> "living";
		case DINING -> "dining";
		case STUDY -> "study";
		default -> null;
		};
		if (use != null && me.daddychurchill.CityWorld.worldgen.RoomFiles.drawHouseRoom(generator, chunk, use, x1, x2, y, z1,
				z2, height))
			return;
		boolean best = room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.BEDROOM;
		for (me.daddychurchill.CityWorld.Support.FlatPlan.Room other : plan.rooms)
			best &= other.unit != room.unit || other.role != room.role || other.cells <= room.cells;
		keepFitted(room, me.daddychurchill.CityWorld.Support.FitGrand.furnish(generator, chunk, chunkOdds, room.role, best,
				room.unit, x1, x2, y, z1, z2));
	}

	// the rooms that are lived in and cooked in, and what their kitchens leave of them
	private final java.util.Map<me.daddychurchill.CityWorld.Support.FlatPlan.Room, me.daddychurchill.CityWorld.Support.FitKitchen.Corner> kitchenCorner = new java.util.IdentityHashMap<>();

	/**
	 * Every home a kitchen (8.2): one with no room for it has a run of units along a wall of the room it lives in,
	 * put there before anything else, so that the bed and the sofa take what is left. In a home of several rooms its
	 * living room, then any other but a bedroom; on an open floor, the part by the front door first, any other after.
	 */
	private void kitchenCorners(CityWorldGenerator generator, RealBlocks chunk,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, boolean[] kitchens, int y, int height) {
		kitchenCorner.clear();
		if (plan.lobbyFloor || plan.storage || !me.daddychurchill.CityWorld.Support.FitKitchen.fits(generator))
			return;
		for (int unit = 0; unit < plan.units; unit++) {
			List<me.daddychurchill.CityWorld.Support.FlatPlan.Room> places = new ArrayList<>(), others = new ArrayList<>();
			boolean has = kitchens[unit], door = !plan.studio;
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
				if (room.unit == unit)
					for (me.daddychurchill.CityWorld.Support.FlatPlan.Room part : room.zones == null ? List.of(room) : room.zones) {
						has |= part.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN;
						switch (part.role) {
						case STUDIO, LIVING -> places.add(part);
						case DINING -> others.add(0, part);
						case BEDROOM -> {
							if (plan.studio)
								others.add(part);
						}
						default -> {
						}
						}
					}
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Door way : plan.doors)
				door |= way.front();
			// a floor entered from the chunk beside it is more of that chunk's home, which has its kitchen there
			if (has || !door)
				continue;
			places.addAll(others);
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : places) {
				int x1 = room.x1 - 1, x2 = room.x2 + 1, z1 = room.z1 - 1, z2 = room.z2 + 1;
				// a pack's kitchen, where it has a file of one: four cells of the room's length, as it always had
				if (x2 - x1 >= 9 && me.daddychurchill.CityWorld.worldgen.RoomFiles.drawHouseRoom(generator, chunk,
						"kitchen", x1, x1 + 4, y, z1, z2, height)) {
					kitchenCorner.put(room, new me.daddychurchill.CityWorld.Support.FitKitchen.Corner(x1 + 3, x2, z1, z2,
							new boolean[256]));
					break;
				}
				me.daddychurchill.CityWorld.Support.FitKitchen.Corner corner = me.daddychurchill.CityWorld.Support.FitKitchen
						.corner(generator, chunk, x1, x2, y, z1, z2, !plan.studio,
								room.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.STUDIO);
				if (corner == null)
					continue;
				kitchenCorner.put(room, corner);
				for (int c = 0; c < 256; c++)
					if (corner.keep()[c])
						keepCellClear(c / 16, c % 16);
				break;
			}
		}
	}

	/** Whether this home has a kitchen big enough for the washing machine (which then is not in the bathroom). */
	private static boolean laundryInKitchen(CityWorldGenerator generator,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, int unit) {
		for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
			if (room.unit == unit)
				for (me.daddychurchill.CityWorld.Support.FlatPlan.Room part : room.zones == null ? List.of(room) : room.zones)
					if (part.role == me.daddychurchill.CityWorld.Support.FlatPlan.Role.KITCHEN
							&& part.cells >= generator.getSettings().interiors.kitchens().laundry())
						return true;
		return false;
	}

	/**
	 * A room fitted out by Support/Fit*: nothing the later passes stand about (a side table, a lamp) goes in it, and
	 * the cells its pieces are used from stay clear.
	 */
	private void keepFitted(me.daddychurchill.CityWorld.Support.FlatPlan.Room room, boolean[] keep) {
		claimRect(room.x1, room.z1, room.x2, room.z2);
		for (int c = 0; c < 256; c++)
			if (keep[c])
				keepCellClear(c / 16, c % 16);
	}

	private static final BlockFace[] DOOR_SIDES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };

	/**
	 * A part of a lobby floor: a pack's room file for it where there is one ({@code lobby/reception},
	 * {@code lobby/mail}, {@code lobby/lounge}; they weigh as one of CityWorld's own does), else CityWorld's. A part
	 * whose desk or letter boxes do not fit is a place to wait.
	 */
	private void furnishLobby(CityWorldGenerator generator, RealBlocks chunk,
			me.daddychurchill.CityWorld.Support.FlatPlan plan, me.daddychurchill.CityWorld.Support.FlatPlan.Room room,
			int x1, int x2, int y, int z1, int z2, int height) {
		String use = switch (room.role) {
		case RECEPTION -> "reception";
		case MAIL -> "mail";
		default -> "lounge";
		};
		// a file stands against a real wall of the part, if it has one
		List<BlockFace> walls = new ArrayList<>();
		int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
		if (z1 >= 0 && chunk.isWallBacking(mx, y, z1, BlockFace.SOUTH))
			walls.add(BlockFace.NORTH);
		if (z2 <= 15 && chunk.isWallBacking(mx, y, z2, BlockFace.NORTH))
			walls.add(BlockFace.SOUTH);
		if (x1 >= 0 && chunk.isWallBacking(x1, y, mz, BlockFace.EAST))
			walls.add(BlockFace.WEST);
		if (x2 <= 15 && chunk.isWallBacking(x2, y, mz, BlockFace.WEST))
			walls.add(BlockFace.EAST);
		if (!walls.isEmpty() && me.daddychurchill.CityWorld.worldgen.RoomFiles.drawNamedRoom(generator, chunk,
				List.of("lobby", "lobby/" + use), 1, x1 + 1, x2 - 1, y, z1 + 1, z2 - 1, height, walls,
				chunk.getBlockX(x1), chunk.getBlockZ(z1), (cx, cz) -> isKeptClear(cx, cz)))
			return;
		me.daddychurchill.CityWorld.Support.Odds odds = chunkOdds;
		boolean done = switch (room.role) {
		case RECEPTION -> plan.deskDoor >= 0 && me.daddychurchill.CityWorld.Support.Furniture.reception(generator,
				chunk, odds, x1, x2, y, z1, z2, DOOR_SIDES[plan.deskDoor], getConnectedKey());
		case MAIL -> me.daddychurchill.CityWorld.Support.Furniture.mailboxes(generator, chunk, odds, x1, x2, y, z1, z2);
		default -> false;
		};
		if (!done)
			me.daddychurchill.CityWorld.Support.Furniture.lounge(generator, chunk, odds, x1, x2, y, z1, z2,
					plansWork());
	}

	private void furnishAs(CityWorldGenerator generator, RealBlocks chunk, String use, int x1, int x2, int y, int z1,
			int z2, int height) {
		if (me.daddychurchill.CityWorld.worldgen.RoomFiles.drawHouseRoom(generator, chunk, use, x1, x2, y, z1, z2,
				height))
			return;
		switch (use) {
		case "kitchen" -> me.daddychurchill.CityWorld.Support.Furniture.kitchen(generator, chunk, chunkOdds, x1, x2, y, z1, z2);
		case "dining" -> me.daddychurchill.CityWorld.Support.Furniture.dining(generator, chunk, chunkOdds, x1, x2, y, z1, z2);
		case "living" -> me.daddychurchill.CityWorld.Support.Furniture.living(generator, chunk, chunkOdds, x1, x2, y, z1, z2);
		case "bathroom" -> me.daddychurchill.CityWorld.Support.Furniture.bathroom(generator, chunk, chunkOdds, x1, x2, y, z1, z2);
		default -> me.daddychurchill.CityWorld.Support.Furniture.bedroom(generator, chunk, chunkOdds, x1, x2, y, z1, z2);
		}
	}

	/** A light in the middle of each room, and along the hall (never over the stairs). */
	private void lightFlats(RealBlocks chunk, me.daddychurchill.CityWorld.Support.FlatPlan plan, int floorAt,
			int floorHeight) {
		Material light = me.daddychurchill.CityWorld.Support.FurnitureTags
				.pick(me.daddychurchill.CityWorld.Support.FurnitureTags.HANGING_LIGHT, chunkOdds);
		if (light == null)
			return;
		if (plan.storage) {
			for (int at : plan.lamps)
				hangLight(chunk, at / 16, at % 16, floorAt, floorHeight, light);
			return;
		}
		for (me.daddychurchill.CityWorld.Support.FlatPlan.Room room : plan.rooms)
			for (me.daddychurchill.CityWorld.Support.FlatPlan.Room lit : room.zones == null ? List.of(room) : room.zones)
				lightRoom(chunk, lit, floorAt, floorHeight, light);
		if (plan.studio) {
			if (plan.lobbyAt >= 0)
				hangLight(chunk, plan.lobbyAt / 16, plan.lobbyAt % 16, floorAt, floorHeight, light);
			return;
		}
		for (int[] p : new int[][] { { 7, 7 }, { 2, 7 }, { 13, 7 }, { 7, 2 }, { 7, 13 } })
			if (plan.kind[p[0] * 16 + p[1]] == me.daddychurchill.CityWorld.Support.FlatPlan.HALL
					&& !flatLobby[p[0] * 16 + p[1]])
				hangLight(chunk, p[0], p[1], floorAt, floorHeight, light);
		for (int at : plan.lamps) // the landings by the windows
			hangLight(chunk, at / 16, at % 16, floorAt, floorHeight, light);
		if (plan.entrances() != null) // and inside each street door of a block of one storey
			for (int side = 0; side < 4; side++) {
				int at = plan.entrances()[side];
				if (at >= 0)
					hangLight(chunk, at / 16 + (side == 2 ? 1 : side == 3 ? -1 : 0), at % 16 + (side == 0 ? 1 : side == 1 ? -1 : 0),
							floorAt, floorHeight, light);
			}
	}

	/** A lamp in the middle of a room, or as near it as it can hang: a small bathroom has its shower in the middle. */
	private void lightRoom(RealBlocks chunk, me.daddychurchill.CityWorld.Support.FlatPlan.Room room, int floorAt,
			int floorHeight, Material light) {
		int mx = (room.x1 + room.x2) / 2, mz = (room.z1 + room.z2) / 2;
		for (int away = 0; away <= room.x2 - room.x1 + room.z2 - room.z1; away++)
			for (int x = room.x1; x <= room.x2; x++)
				for (int z = room.z1; z <= room.z2; z++)
					if (Math.abs(x - mx) + Math.abs(z - mz) == away && hangLight(chunk, x, z, floorAt, floorHeight, light))
						return;
	}

	/** True when a lamp hangs there now, or did already. */
	private boolean hangLight(RealBlocks chunk, int x, int z, int floorAt, int floorHeight, Material light) {
		int ceil = -1;
		for (int cy = floorAt + 2; cy <= floorAt + floorHeight; cy++)
			if (!chunk.isEmpty(x, cy, z)) {
				ceil = cy;
				break;
			}
		// a ceiling with clear air under it, as lightInterior asks
		if (ceil < 0 || !chunk.isEmpty(x, ceil - 1, z) || !chunk.isEmpty(x, ceil - 2, z))
			return false;
		// what the room's furnisher hung there is no ceiling: a second lamp under it hangs in one's face
		var over = chunk.getActualBlock(x, ceil, z).getBlockData().getBlock();
		if (over instanceof net.minecraft.world.level.block.LanternBlock
				|| over instanceof net.minecraft.world.level.block.ChainBlock)
			return true;
		chunk.setHangingLantern(x, ceil - 1, z, light);
		return true;
	}

	/** Find the ground-floor door and hang a FOR SALE sign on the wall beside it, facing the
	 *  street. Wall signs face away from their wall (measured long ago, still true). */
	private void placeForSaleSign(RealBlocks chunk, int y, int insetNS, int insetWE) {
		// some landlords in this town (owner request)
		String label = chunkOdds.flipCoin() ? "FOR SALE" : "TO LET";
		int n = insetNS, w = insetWE, so = 15 - insetNS, e = 15 - insetWE;
		for (int x = w + 1; x <= e - 1; x++) {
			if (n > 0 && chunk.isDoor(x, y, n) && chunk.isEmpty(x + 1, y + 2, n - 1)) {
				chunk.setWallSign(x + 1, y + 2, n - 1, BlockFace.NORTH, "", label, "enquire within", "");
				return;
			}
			if (so < 15 && chunk.isDoor(x, y, so) && chunk.isEmpty(x + 1, y + 2, so + 1)) {
				chunk.setWallSign(x + 1, y + 2, so + 1, BlockFace.SOUTH, "", label, "enquire within", "");
				return;
			}
		}
		for (int z = n + 1; z <= so - 1; z++) {
			if (w > 0 && chunk.isDoor(w, y, z) && chunk.isEmpty(w - 1, y + 2, z + 1)) {
				chunk.setWallSign(w - 1, y + 2, z + 1, BlockFace.WEST, "", label, "enquire within", "");
				return;
			}
			if (e < 15 && chunk.isDoor(e, y, z) && chunk.isEmpty(e + 1, y + 2, z + 1)) {
				chunk.setWallSign(e + 1, y + 2, z + 1, BlockFace.EAST, "", label, "enquire within", "");
				return;
			}
		}
	}

	/**
	 * Hang lights below the ceiling on a loose grid. One fixture type per floor (a floor of
	 * mismatched lanterns reads as a jumble), drawn from {@code #cityworld:decor/hanging_light} so
	 * mods can contribute their own hanging lights; vanilla seeds are lantern and soul lantern.
	 * Each position scans up for its own ceiling and skips outdoors/inset positions that find none.
	 */
	protected void lightInterior(RealBlocks chunk, int floorAt, int floorHeight, int insetNS, int insetWE) {
		lightInterior(null, chunk, floorAt, floorHeight, insetNS, insetWE);
	}

	/**
	 * (8.2) Whether this lot's floors may be lit by strip lights on the ceiling where a pack has one
	 * ({@code #cityworld:light/strip}, settings {@code treasures.interiors.lights}): offices, shops and works.
	 */
	protected boolean stripLit() {
		return false;
	}

	/**
	 * As {@link #lightInterior(RealBlocks, int, int, int, int)}; with the generator, a floor of a lot that is
	 * {@link #stripLit()} in a world made with 8.2 may take a pack's strip lights in place of the hanging ones:
	 * two end to end at each place, all of a floor running one way, some the broken one. Which floors, which way
	 * and which are broken is the place's: the dice are thrown exactly as for hanging lights.
	 */
	protected void lightInterior(CityWorldGenerator generator, RealBlocks chunk, int floorAt, int floorHeight,
			int insetNS, int insetWE) {
		me.daddychurchill.CityWorld.compat.Material light = me.daddychurchill.CityWorld.Support.FurnitureTags
				.pick(me.daddychurchill.CityWorld.Support.FurnitureTags.HANGING_LIGHT, chunkOdds);
		if (light == null)
			return; // the pool ships vanilla seeds; empty means the tag was discarded whole
		java.util.List<Material> strips = generator != null && generator.flatWalls && stripLit()
				? MaterialTags.resolve(MaterialTags.LIGHT_STRIP) : java.util.List.of();
		java.util.List<Material> broken = strips.isEmpty() ? strips : MaterialTags.resolve(MaterialTags.LIGHT_STRIP_BROKEN);
		long floorMix = strips.isEmpty() ? 0 : me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(),
				0x571F1L, chunk.sectionX, floorAt, chunk.sectionZ);
		var lights = strips.isEmpty() ? null : generator.getSettings().interiors.lights();
		boolean inStrips = lights != null && (floorMix >>> 11) * 0x1.0p-53 < lights.strips();
		boolean stripsAlongX = (floorMix & 1) == 0;
		double flickering = lights == null ? 0 : buildingsDecay(generator) ? Math.max(0.5, lights.flickering()) : lights.flickering();
		boolean planned = workPlan != null; // a planned floor has its own places, every one lit
		for (int[] p : planned ? workLights : new int[][] { { 3, 3 }, { 3, 12 }, { 12, 3 }, { 12, 12 }, { 7, 7 } }) {
			if (!planned && !chunkOdds.playOdds(0.75))
				continue;
			// inside THIS floor's walls: a floor set back further than the fixed positions found the
			// underside of the wider floor above as its "ceiling" and hung its lights on the outside of
			// the building (owner's screenshots, 2026-09-18 — a chandelier under an overhang)
			if (!planned && (p[0] <= insetWE || p[0] >= chunk.width - 1 - insetWE || p[1] <= insetNS
					|| p[1] >= chunk.width - 1 - insetNS))
				continue;
			// never over the stairwell: this runs BEFORE the stairs are drawn, so the ceiling it
			// finds there is about to be cut away and the light left hanging over the treads
			// (owner's chandelier-over-the-stairs, seed -3729467216436926281, block 23 68 -169);
			// the centre position IS a CENTER stairwell, and the claim already knows
			if (!planned && isStairClaimed(p[0], p[1]))
				continue;
			int ceil = -1;
			for (int cy = floorAt + 2; cy <= floorAt + floorHeight; cy++)
				if (!chunk.isEmpty(p[0], cy, p[1])) {
					ceil = cy;
					break;
				}
			// need a ceiling with clear air under it — never light the inside of a wall or a shelf
			if (ceil < 0 || !chunk.isEmpty(p[0], ceil - 1, p[1]) || !chunk.isEmpty(p[0], ceil - 2, p[1]))
				continue;
			if (inStrips) {
				for (int k = 0; k < 2; k++) {
					int x = p[0] + (stripsAlongX ? k : 0), z = p[1] + (stripsAlongX ? 0 : k);
					// the second of the pair only under the same ceiling, in clear air, off the stairs
					if (k == 1 && (x >= chunk.width - (planned ? 0 : 1 + insetWE) || z >= chunk.width - (planned ? 0 : 1 + insetNS)
							|| isStairClaimed(x, z)
							|| chunk.isEmpty(x, ceil, z) || !chunk.isEmpty(x, ceil - 1, z)))
						continue;
					long h = me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x571F2L,
							chunk.getBlockX(x), ceil, chunk.getBlockZ(z));
					java.util.List<Material> pool = !broken.isEmpty() && (h >>> 11) * 0x1.0p-53 < flickering ? broken : strips;
					chunk.setBlockState(x, ceil - 1, z, MaterialTags.mounted(pool.get((int) Math.floorMod(h >>> 3, (long) pool.size())),
							net.minecraft.world.level.block.state.properties.AttachFace.CEILING,
							stripsAlongX ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.SOUTH));
				}
				continue;
			}
			chunk.setHangingLantern(p[0], ceil - 1, p[1], light);
		}
	}

	// outside
	protected void drawExteriorDoors(CityWorldGenerator generator, RealBlocks chunk, DataContext context, int floor,
			int floorAt, int floorHeight, int insetNS, int insetWE, boolean allowRounded, Material materialWall,
			Material materialGlass, StairWell stairLocation, Surroundings heights) {

		DoorStyle drawExteriorDoors = floor == 0 ? DoorStyle.WOOD : DoorStyle.NONE;
		if (drawExteriorDoors == DoorStyle.WOOD && buildingsDecay(generator))
			drawExteriorDoors = chunkOdds.flipCoin() ? DoorStyle.HOLE : DoorStyle.WOOD;

		if (drawExteriorDoors != DoorStyle.NONE)
			drawExteriorDoors(generator, chunk, context, drawExteriorDoors, floor, floorAt, floorHeight, insetNS,
					insetWE, allowRounded, materialWall, materialGlass, stairLocation, heights);
	}

	private void drawInteriorColumns(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			boolean drawNarrowInteriors, int floor, int y1, int floorHeight, int insetNS, int insetWE,
			boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairLocation,
			Surroundings heights) {

		// precalculate
		int y2 = y1 + floorHeight;

		// Never through the stairwell: the narrow layout's 2x2 pillar sits dead centre, and a CENTER
		// stairwell sits exactly there — the stairs then carved most of it away and left a row of
		// wall material across the stair head on every floor (the "line-of-blocks building", seed
		// -3729467216436926281, block 24 76 -169, named by the block watch). The stair claim is
		// filled before the style switch, so a column cell can simply ask.

		// first try the narrow logic (single column in the middle)
		if (drawNarrowInteriors) {
			for (int x = 7; x < 9; x++)
				for (int z = 7; z < 9; z++)
					column(chunk, x, y1, y2, z);

			// if the narrow logic doesn't handle it, try to use the wide logic (four
			// columns in the middle)
		} else {

			if (heights.toNorthWest())
				column(chunk, 4, y1, y2, 4);
			if (heights.toNorthEast())
				column(chunk, 11, y1, y2, 4);
			if (heights.toSouthWest())
				column(chunk, 4, y1, y2, 11);
			if (heights.toSouthEast())
				column(chunk, 11, y1, y2, 11);
		}
	}

	/**
	 * This chunk's shares of an atrium: {east?1:0, south?1:0} for each corner one opens at. An atrium opens at a
	 * chunk corner whose world chunk coordinates sum to an even number, when all four chunks round it belong to this
	 * building at this floor. That is two diagonal corners of every chunk, so a chunk gives up at most two opposite
	 * quadrants and always keeps a corner for its stairs; half of all 2x2 buildings qualify (the first rule, both
	 * coordinates even, let only a quarter of them, and the probe's 2x2 was not one).
	 */
	private List<int[]> atriumCorners(Surroundings heights) {
		List<int[]> corners = new ArrayList<>();
		if (!atrium)
			return corners;
		for (int east = 0; east < 2; east++)
			for (int south = 0; south < 2; south++) {
				if (Math.floorMod(chunkX + east + chunkZ + south, 2) != 0)
					continue;
				boolean side = east == 1 ? heights.toEast() : heights.toWest();
				boolean end = south == 1 ? heights.toSouth() : heights.toNorth();
				boolean diagonal = east == 1 ? (south == 1 ? heights.toSouthEast() : heights.toNorthEast())
						: (south == 1 ? heights.toSouthWest() : heights.toNorthWest());
				if (side && end && diagonal)
					corners.add(new int[] { east, south });
			}
		return corners;
	}

	/**
	 * This chunk's quarter of the atrium on one floor. A chunk of a big building is laid out as a 4x4 room in each
	 * corner, walled on the fifth cell in (x or z = 4 and 11), with a hallway between them — so the atrium takes one
	 * corner room exactly: the room and its walls are cleared but for a pillar at its corner, a glass railing stands
	 * where the walls were, the 4x4 floor inside is cut away above the ground floor, and the hallway beside it is the
	 * gallery. A pool lies at the foot (a moss garden over a basement: the pool would sit in the basement's ceiling)
	 * and a skylight at the top.
	 */
	private void cutAtrium(RealBlocks chunk, int[] at, int floor, int floorAt, int floorHeight, boolean topFloor,
			Material wallMaterial) {
		boolean east = at[0] == 1, south = at[1] == 1;
		int roomX1 = east ? 11 : 0, roomX2 = east ? 15 : 4, roomZ1 = south ? 11 : 0, roomZ2 = south ? 15 : 4;
		int voidX1 = east ? 12 : 0, voidX2 = east ? 15 : 3, voidZ1 = south ? 12 : 0, voidZ2 = south ? 15 : 3;
		int railX = east ? 11 : 4, railZ = south ? 11 : 4;
		chunk.setBlocks(roomX1, roomX2 + 1, floorAt, floorAt + floorHeight, roomZ1, roomZ2 + 1, Material.AIR);
		// a pillar where the room's corner was, on every floor: what is left of its walls, the doors in them and the
		// railing all end on it (a door hinged on the railing's glass corner was the last "messy corner")
		chunk.setBlocks(railX, floorAt, floorAt + floorHeight, railZ, wallMaterial);
		if (floor == 0) {
			int cornerX = east ? 14 : 0, cornerZ = south ? 14 : 0;
			if (depth == 0)
				chunk.setBlocks(cornerX, cornerX + 2, floorAt - 1, cornerZ, cornerZ + 2, Material.WATER);
			else {
				chunk.setBlocks(cornerX, cornerX + 2, floorAt - 1, cornerZ, cornerZ + 2,
						Material.of(net.minecraft.world.level.block.Blocks.MOSS_BLOCK));
				chunk.setBlock(east ? 14 : 1, floorAt, south ? 14 : 1,
						Material.of(net.minecraft.world.level.block.Blocks.FLOWERING_AZALEA));
			}
			chunk.setBlock(east ? 12 : 3, floorAt, south ? 12 : 3,
					Material.of(net.minecraft.world.level.block.Blocks.POTTED_FLOWERING_AZALEA));
		} else {
			chunk.setBlocks(voidX1, voidX2 + 1, floorAt - 1, floorAt + floorHeight, voidZ1, voidZ2 + 1, Material.AIR);
			// the railing, each pane told which way to join: reconnecting them joined them to nearby walls as well,
			// and never across the chunk seam, where the neighbour's panes are not there yet
			for (int z = voidZ1; z <= voidZ2; z++)
				chunk.setBlock(railX, floorAt, z, Material.GLASS_PANE, BlockFace.NORTH, BlockFace.SOUTH);
			for (int x = voidX1; x <= voidX2; x++)
				chunk.setBlock(x, floorAt, railZ, Material.GLASS_PANE, BlockFace.EAST, BlockFace.WEST);
			// what is left of the room's walls runs from the railing's corner to the middle of the chunk; where
			// such a stub is unbroken, a doorway through its middle lets the gallery behind it be reached
			// (not on a planned floor: what stands there is a room of the plan's, with a door of its own)
			int midX = east ? 9 : 6, midZ = south ? 9 : 6;
			if (workPlan == null && solidRun(chunk, midX - 1, floorAt, railZ, 1, 0))
				chunk.setBlocks(midX, floorAt, floorAt + 2, railZ, Material.AIR);
			if (workPlan == null && solidRun(chunk, railX, floorAt, midZ - 1, 0, 1))
				chunk.setBlocks(railX, floorAt, floorAt + 2, midZ, Material.AIR);
		}
		if (topFloor)
			chunk.setBlocks(voidX1, voidX2 + 1, floorAt + floorHeight, voidZ1, voidZ2 + 1, Material.GLASS);
	}

	/** Three cells in a row from {@code x, z}, stepping by {@code dx, dz}, solid at foot and head height. */
	private boolean solidRun(RealBlocks chunk, int x, int y, int z, int dx, int dz) {
		for (int i = 0; i < 3; i++)
			if (chunk.isEmpty(x + i * dx, y, z + i * dz) || chunk.isEmpty(x + i * dx, y + 1, z + i * dz)
					|| chunk.isDoor(x + i * dx, y, z + i * dz))
				return false;
		return true;
	}

	/** After an atrium's cut, any door on this floor left with one half is taken out: a half door is no door. */
	private void clearHalfDoors(RealBlocks chunk, int floorAt) {
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				for (int y = floorAt; y <= floorAt + 1; y++)
					if (chunk.isDoor(x, y, z) && !chunk.isDoor(x, y + 1, z) && !chunk.isDoor(x, y - 1, z))
						chunk.setBlock(x, y, z, Material.AIR);
	}

	/** One interior column, unless the stairwell has claimed that cell. */
	private void column(RealBlocks chunk, int x, int y1, int y2, int z) {
		if (!isStairClaimed(x, z))
			chunk.setBlocks(x, y1, y2, z, columnMaterial);
	}

	private void drawInteriorWalls(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			boolean drawNarrowInteriors, int floor, int y1, int floorHeight, int insetNS, int insetWE,
			boolean allowRounded, Material wallMaterial, Material glassMaterial, StairWell stairsLocation,
			Surroundings heights) {

		// precalculate
		int y2 = y1 + floorHeight;
		int x1 = heights.toWest() ? 0 : insetWE + 1;
		int x2 = chunk.width - (heights.toEast() ? 0 : (insetWE + 1));
		int z1 = heights.toNorth() ? 0 : insetNS + 1;
		int z2 = chunk.width - (heights.toSouth() ? 0 : (insetNS + 1));

		// first try the narrow logic (single wall in the middle)
		if (drawNarrowInteriors) {

			// Northward
			if (heights.toNorth()) {
//				materialWall = Material.COBBLESTONE;
//				wallId = (byte) materialWall.getId();

				// draw out
				if (stairsLocation == StairWell.NONE) {
					drawInteriorNSWall(chunk, 7, y1, y2, 4, 7, wallMaterial, glassMaterial);
					chunk.setBlocks(7, y1, y2, 7, wallMaterial);
				}

				// draw cap
				drawInteriorNSWall(chunk, 7, y1, y2, 1, 4, wallMaterial, glassMaterial);
				drawInteriorWEWall(chunk, x1, 8, y1, y2, 0, wallMaterial, glassMaterial);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.BEDROCK;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw short wall
				drawInteriorNSWall(chunk, 7, y1, y2, z1, 8, wallMaterial, glassMaterial);
			}

			// Eastward
			if (heights.toEast()) {
//				materialWall = Material.CLAY;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw out
				if (stairsLocation == StairWell.NONE) {
					drawInteriorWEWall(chunk, 9, 12, y1, y2, 7, wallMaterial, glassMaterial);
					chunk.setBlocks(8, y1, y2, 7, wallMaterial);
				}

				// draw cap
				drawInteriorWEWall(chunk, 12, 15, y1, y2, 7, wallMaterial, glassMaterial);
				drawInteriorNSWall(chunk, 15, y1, y2, z1, 8, wallMaterial, glassMaterial);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.SAND;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw short wall
				drawInteriorWEWall(chunk, 8, x2, y1, y2, 7, wallMaterial, glassMaterial);
			}

			// Westward
			if (heights.toWest()) {
//				materialWall = Material.IRON_BLOCK;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw out
				if (stairsLocation == StairWell.NONE) {
					drawInteriorWEWall(chunk, 4, 7, y1, y2, 8, wallMaterial, glassMaterial);
					chunk.setBlocks(7, y1, y2, 8, wallMaterial);
				}

				// draw cap
				drawInteriorWEWall(chunk, 1, 4, y1, y2, 8, wallMaterial, glassMaterial);
				drawInteriorNSWall(chunk, 0, y1, y2, 8, z2, wallMaterial, glassMaterial);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.GOLD_BLOCK;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw short wall
				drawInteriorWEWall(chunk, x1, 8, y1, y2, 8, wallMaterial, glassMaterial);
			}

			// Southward
			if (heights.toSouth()) {
//				materialWall = Material.DIAMOND_BLOCK;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw out
				if (stairsLocation == StairWell.NONE) {
					drawInteriorNSWall(chunk, 8, 13, y1, y2, 15, wallMaterial, glassMaterial);
					chunk.setBlocks(8, y1, y2, 8, wallMaterial);
				}

				// draw cap
				drawInteriorNSWall(chunk, 8, y1, y2, 12, 15, wallMaterial, glassMaterial);
				drawInteriorWEWall(chunk, 8, x2, y1, y2, 15, wallMaterial, glassMaterial);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.LAPIS_BLOCK;
//				wallMaterial = (byte) materialWall.getMaterial();

				// draw short wall
				drawInteriorNSWall(chunk, 8, y1, y2, 8, z2, wallMaterial, glassMaterial);
			}

			// if the narrow logic doesn't handle it, try to use the wide logic (two walls
			// in the middle)
		} else {

			// NW corner
			if (heights.toNorthWest()) {
//				wallMaterial = (byte) Material.QUARTZ_ORE.getMaterial();
				if (heights.toNorth()) {
					drawInteriorNSWall(chunk, 4, y1, y2, 0, wallMaterial, glassMaterial);
				}
				if (heights.toWest()) {
					drawInteriorWEWall(chunk, 0, y1, y2, 4, wallMaterial, glassMaterial);
				}

			} else {
//				wallMaterial = (byte) Material.BEDROCK.getMaterial();
				if (!heights.toNorth() && heights.toSouth() && heights.toWest()) {
					drawInteriorNSWall(chunk, 4, y1, y2, z1, 8, wallMaterial, glassMaterial);
				} else if (!heights.toWest() && heights.toEast() && heights.toNorth()) {
					drawInteriorWEWall(chunk, x1, 8, y1, y2, 4, wallMaterial, glassMaterial);
				}
			}

			// NE corner
			if (heights.toNorthEast()) {
//				wallMaterial = (byte) Material.CLAY.getMaterial();
				if (heights.toEast()) {
					drawInteriorWEWall(chunk, 8, y1, y2, 4, wallMaterial, glassMaterial);
				}
				if (heights.toNorth()) {
					drawInteriorNSWall(chunk, 11, y1, y2, 0, wallMaterial, glassMaterial);
				}

			} else {
//				wallMaterial = (byte) Material.SAND.getMaterial();
				if (!heights.toNorth() && heights.toSouth() && heights.toEast()) {
					drawInteriorNSWall(chunk, 11, y1, y2, z1, 8, wallMaterial, glassMaterial);
				} else if (!heights.toEast() && heights.toWest() && heights.toNorth()) {
					drawInteriorWEWall(chunk, 8, x2, y1, y2, 4, wallMaterial, glassMaterial);
				}
			}

			// SW corner
			if (heights.toSouthWest()) {
//				wallMaterial = (byte) Material.IRON_BLOCK.getMaterial();
				if (heights.toWest()) {
					drawInteriorWEWall(chunk, 0, y1, y2, 11, wallMaterial, glassMaterial);
				}
				if (heights.toSouth()) {
					drawInteriorNSWall(chunk, 4, y1, y2, 8, wallMaterial, glassMaterial);
				}

			} else {
//				wallMaterial = (byte) Material.GOLD_BLOCK.getMaterial();
				if (!heights.toSouth() && heights.toNorth() && heights.toWest()) {
					drawInteriorNSWall(chunk, 4, y1, y2, 8, z2, wallMaterial, glassMaterial);
				} else if (!heights.toWest() && heights.toEast() && heights.toSouth()) {
					drawInteriorWEWall(chunk, x1, 8, y1, y2, 11, wallMaterial, glassMaterial);
				}
			}

			// SE corner
			if (heights.toSouthEast()) {
//				wallMaterial = (byte) Material.DIAMOND_BLOCK.getMaterial();
				if (heights.toSouth()) {
					drawInteriorNSWall(chunk, 11, y1, y2, 8, wallMaterial, glassMaterial);
				}
				if (heights.toEast()) {
					drawInteriorWEWall(chunk, 8, y1, y2, 11, wallMaterial, glassMaterial);
				}
			} else {
//				wallMaterial = (byte) Material.LAPIS_BLOCK.getMaterial();
				if (!heights.toSouth() && heights.toNorth() && heights.toEast()) {
					drawInteriorNSWall(chunk, 11, y1, y2, 8, z2, wallMaterial, glassMaterial);
				} else if (!heights.toEast() && heights.toWest() && heights.toSouth()) {
					drawInteriorWEWall(chunk, 8, x2, y1, y2, 11, wallMaterial, glassMaterial);
				}
			}
		}
	}

	private void drawInteriorDoors(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			DoorStyle doorStyle, boolean drawNarrowInteriors, int floor, int y1, int floorHeight, int insetNS,
			int insetWE, boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairsLocation,
			Surroundings heights) {

		// precalculate
		int y2 = y1 + floorHeight;

		// first try the narrow logic (single wall in the middle)
		if (drawNarrowInteriors) {

			// Northward
			if (heights.toNorth()) {
//				materialWall = Material.COBBLESTONE;
				// 2
				if (stairsLocation == StairWell.NONE)
					drawInteriorNSDoor(chunk, 7, y1, y2, 4, doorStyle, materialWall);
				// 1
				drawInteriorWEDoor(chunk, 5, y1, y2, 0, doorStyle, materialWall);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.BEDROCK;
				// a
				drawInteriorNSDoor(chunk, 7, y1, y2, 5, doorStyle, materialWall);
			}

			// Eastward
			if (heights.toEast()) {
//				materialWall = Material.CLAY;
				// 3
				if (stairsLocation == StairWell.NONE)
					drawInteriorWEDoor(chunk, 9, y1, y2, 7, doorStyle, materialWall);
				// 4
				drawInteriorNSDoor(chunk, 15, y1, y2, 5, doorStyle, materialWall);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.SAND;
				// b
				drawInteriorWEDoor(chunk, 8, y1, y2, 7, doorStyle, materialWall);
			}

			// Westward
			if (heights.toWest()) {
//				materialWall = Material.IRON_BLOCK;
				// 7
				if (stairsLocation == StairWell.NONE)
					drawInteriorWEDoor(chunk, 4, y1, y2, 8, doorStyle, materialWall);
				// 8
				drawInteriorNSDoor(chunk, 0, y1, y2, 8, doorStyle, materialWall);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.GOLD_BLOCK;
				// d
				drawInteriorWEDoor(chunk, 5, y1, y2, 8, doorStyle, materialWall);
			}

			// Southward
			if (heights.toSouth()) {
//				materialWall = Material.DIAMOND_BLOCK;
				// 6
				if (stairsLocation == StairWell.NONE)
					drawInteriorNSDoor(chunk, 8, y1, y2, 9, doorStyle, materialWall);
				// 5
				drawInteriorWEDoor(chunk, 8, y1, y2, 15, doorStyle, materialWall);

			} else if (stairsLocation == StairWell.NONE && !allowRounded) {
//				materialWall = Material.LAPIS_BLOCK;
				// c
				drawInteriorNSDoor(chunk, 8, y1, y2, 8, doorStyle, materialWall);
			}

			// if the narrow logic doesn't handle it, try to use the wide logic (two walls
			// in the middle)
		} else {

			// NW corner
//			materialWall = Material.QUARTZ_ORE;
			if (heights.toNorthWest()) {
				if (heights.toNorth()) // 1
					drawInteriorNSDoor(chunk, 4, y1, y2, 2, doorStyle, materialWall);
				if (heights.toWest()) // 2
					drawInteriorWEDoor(chunk, 2, y1, y2, 4, doorStyle, materialWall);
				if (stairsLocation != StairWell.NORTHWEST) {
					// 8,8
					drawInteriorWEDoor(chunk, 4, y1, y2, 4, doorStyle, materialWall);
					drawInteriorNSDoor(chunk, 4, y1, y2, 4, doorStyle, materialWall);
				}
//			} else {
//				if (stairsLocation == StairWell.NORTHEAST) //8
//					drawInteriorWEDoor(chunk, 5, y1, y2, 4, doorStyle, materialWall);
//				else if (stairsLocation == StairWell.SOUTHWEST) //8
//					drawInteriorNSDoor(chunk, 4, y1, y2, 5, doorStyle, materialWall);
			}

			// NE corner
//			materialWall = Material.IRON_ORE;
			if (heights.toNorthEast()) {
				if (heights.toNorth()) // 3
					drawInteriorNSDoor(chunk, 11, y1, y2, 2, doorStyle, materialWall);
				if (heights.toEast()) // 4
					drawInteriorWEDoor(chunk, 11, y1, y2, 4, doorStyle, materialWall);
				if (stairsLocation != StairWell.NORTHEAST) {
					// 9,10
					drawInteriorWEDoor(chunk, 9, y1, y2, 4, doorStyle, materialWall);
					drawInteriorNSDoor(chunk, 11, y1, y2, 4, doorStyle, materialWall);
				}
//			} else {
//				if (stairsLocation == StairWell.NORTHWEST) //9
//					drawInteriorWEDoor(chunk, 8, y1, y2, 4, doorStyle, materialWall);
//				else if (stairsLocation == StairWell.SOUTHEAST) //10
//					drawInteriorNSDoor(chunk, 11, y1, y2, 5, doorStyle, materialWall);
			}

			// SW corner
//			materialWall = Material.GOLD_ORE;
			if (heights.toSouthWest()) {
				if (heights.toSouth()) // 6
					drawInteriorNSDoor(chunk, 4, y1, y2, 11, doorStyle, materialWall);
				if (heights.toWest()) // 5
					drawInteriorWEDoor(chunk, 2, y1, y2, 11, doorStyle, materialWall);
				if (stairsLocation != StairWell.SOUTHWEST) {
					// 13,14
					drawInteriorWEDoor(chunk, 4, y1, y2, 11, doorStyle, materialWall);
					drawInteriorNSDoor(chunk, 4, y1, y2, 9, doorStyle, materialWall);
				}
//			} else {
//				if (stairsLocation == StairWell.NORTHWEST) //14
//					drawInteriorNSDoor(chunk, 4, y1, y2, 8, doorStyle, materialWall);
//				else if (stairsLocation == StairWell.SOUTHEAST) //13
//					drawInteriorWEDoor(chunk, 5, y1, y2, 11, doorStyle, materialWall);
			}

			// SE corner
//			materialWall = Material.DIAMOND_ORE;
			if (heights.toSouthEast()) {
				if (heights.toSouth()) // 7
					drawInteriorNSDoor(chunk, 11, y1, y2, 11, doorStyle, materialWall);
				if (heights.toEast()) // 7
					drawInteriorWEDoor(chunk, 11, y1, y2, 11, doorStyle, materialWall);
				if (stairsLocation != StairWell.SOUTHEAST) {
					// 11,12
					drawInteriorWEDoor(chunk, 9, y1, y2, 11, doorStyle, materialWall);
					drawInteriorNSDoor(chunk, 11, y1, y2, 9, doorStyle, materialWall);
				}
//			} else {
//				if (stairsLocation == StairWell.SOUTHWEST) //12
//					drawInteriorWEDoor(chunk, 8, y1, y2, 11, doorStyle, materialWall);
//				else if (stairsLocation == StairWell.NORTHEAST) //11
//					drawInteriorNSDoor(chunk, 11, y1, y2, 8, doorStyle, materialWall);
			}

			// backfill with doors near stairs
			switch (stairsLocation) {
			case NORTHWEST:
//				materialWall = Material.DIAMOND_ORE;
				if (!heights.toEast()) // 15
					drawInteriorWEDoor(chunk, 7, y1, y2, 4, doorStyle, materialWall);
//				materialWall = Material.DIAMOND_BLOCK;
				if (!heights.toSouth()) // 16
					drawInteriorNSDoor(chunk, 4, y1, y2, 7, doorStyle, materialWall);
				break;
			case SOUTHEAST:
//				materialWall = Material.REDSTONE_ORE;
				if (!heights.toNorth()) // 17
					drawInteriorNSDoor(chunk, 11, y1, y2, 6, doorStyle, materialWall);
//				materialWall = Material.REDSTONE_BLOCK;
				if (!heights.toWest()) // 18
					drawInteriorWEDoor(chunk, 6, y1, y2, 11, doorStyle, materialWall);
				break;
			case NORTHEAST:
//				materialWall = Material.EMERALD_ORE;
				if (!heights.toWest()) // 19
					drawInteriorWEDoor(chunk, 6, y1, y2, 4, doorStyle, materialWall);
//				materialWall = Material.EMERALD_BLOCK;
				if (!heights.toSouth()) // 20
					drawInteriorNSDoor(chunk, 11, y1, y2, 7, doorStyle, materialWall);
				break;
			case SOUTHWEST:
//				materialWall = Material.GOLD_ORE;
				if (!heights.toNorth()) // 21
					drawInteriorNSDoor(chunk, 4, y1, y2, 6, doorStyle, materialWall);
//				materialWall = Material.GOLD_BLOCK;
				if (!heights.toEast()) // 22
					drawInteriorWEDoor(chunk, 7, y1, y2, 11, doorStyle, materialWall);
				break;
			default:
				// nothing to draw here
			}
		}
	}

	private void drawExteriorDoors(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			DoorStyle doorStyle, int floor, int y1, int height, int insetNS, int insetWE, boolean allowRounded,
			Material materialWall, Material materialGlass, StairWell stairsLocation, Surroundings heights) {

		// precalculate
		int y2 = y1 + height;
		int x1 = heights.toWest() ? 0 : insetWE + 1;
		int x2 = chunk.width - (heights.toEast() ? 0 : (insetWE + 1));
		int z1 = heights.toNorth() ? 0 : insetNS + 1;
		int z2 = chunk.width - (heights.toSouth() ? 0 : (insetNS + 1));

		// rounded potential?
		if (allowRounded) {
			if (heights.toEast() && heights.toSouth())
				drawExteriorWEDoor(chunk, 13, y1, y2, z1 - 1, doorStyle, materialWall);
			if (heights.toWest() && heights.toNorth())
				drawExteriorEWDoor(chunk, 0, y1, y2, z2, doorStyle, materialWall);
			if (heights.toWest() && heights.toSouth())
				drawExteriorNSDoor(chunk, x2, y1, y2, 13, doorStyle, materialWall);
			if (heights.toEast() && heights.toNorth())
				drawExteriorSNDoor(chunk, x1 - 1, y1, y2, 0, doorStyle, materialWall);
		} else {
			if (!heights.toNorth())
				drawExteriorWEDoor(chunk, 5, y1, y2, z1 - 1, doorStyle, materialWall);
			if (!heights.toSouth())
				drawExteriorEWDoor(chunk, 8, y1, y2, z2, doorStyle, materialWall);
			if (!heights.toWest())
				drawExteriorNSDoor(chunk, x1 - 1, y1, y2, 8, doorStyle, materialWall);
			if (!heights.toEast())
				drawExteriorSNDoor(chunk, x2, y1, y2, 5, doorStyle, materialWall);
		}
	}

	private static final RoomProvider basementStorage =
			new me.daddychurchill.CityWorld.Rooms.Populators.WarehouseWithBoxes();

	private static final int maxInsetForRooms = 2;

	private void drawInteriorRooms(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			boolean drawNarrowInteriors, RoomProvider rooms, int floor, int y1, int height, int insetNS, int insetWE,
			boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairsLocation,
			Surroundings heights) {

		// skip the rooms?
		if (!generator.getSettings().includeBuildingInteriors)
			return;

		// on their own dice: the grid and its furniture read the floor as they go (see PlatLot.withForkedDice)
		withForkedDice(() -> drawInteriorRoomsGrid(generator, chunk, context, drawNarrowInteriors, rooms, floor, y1,
				height, insetNS, insetWE, allowRounded, materialWall, materialGlass, stairsLocation, heights));
	}

	/**
	 * Coverage sweep — the grid keys off NEIGHBOUR chunks and starves standalone buildings and
	 * stair-adjacent quadrants. Runs AFTER the stairs are drawn, so {@code bareFloor} simply SEES
	 * the staircase and no stair geometry needs guessing — the earlier geometric exclusion scaled
	 * with floor height and emptied tall ground floors entirely (playtested: the city-hall lobby
	 * with an "allergy to stairs").
	 */
	protected void sweepBareFloor(CityWorldGenerator generator, RealBlocks chunk, RoomProvider rooms, int floor,
			int y1, int height, int insetNS, int insetWE, Material materialWall, Material materialGlass,
			Surroundings heights) {
		// on its own dice: it rolls once per bare cell it finds (see PlatLot.withForkedDice)
		withForkedDice(() -> sweepBareFloorNow(generator, chunk, rooms, floor, y1, height, insetNS, insetWE,
				materialWall, materialGlass, heights));
	}

	private void sweepBareFloorNow(CityWorldGenerator generator, RealBlocks chunk, RoomProvider rooms, int floor,
			int y1, int height, int insetNS, int insetWE, Material materialWall, Material materialGlass,
			Surroundings heights) {
		if (!generator.getSettings().includeBuildingInteriors)
			return;
		if (flatPlan != null && flatPlan.storage)
			return; // no one's home: no lamp, picture or cat among the boxes
		// Per-side insets: a side facing a NEIGHBOUR chunk has no wall there, so no inset — the
		// symmetric version left bare bands along chunk seams and ate both halves of one-chunk
		// municipal strips (owner's diagnosis: ".5 + .5 == no stuff")
		int ix1 = heights.toWest() ? 1 : Math.max(1, insetWE + 1);
		int ix2 = heights.toEast() ? 14 : Math.min(14, 14 - insetWE);
		int iz1 = heights.toNorth() ? 1 : Math.max(1, insetNS + 1);
		int iz2 = heights.toSouth() ? 14 : Math.min(14, 14 - insetNS);

		// Self-calibrate the floor level. Overrides shift their interiors (Government raises them
		// by `higher`), and an off-by-one here silently blanks a whole floor — the empty School
		// lobby survived the claim fix because the sweep's y sat inside the raised slab, failing
		// every standability check. Sample the interior and use the level where cells actually
		// ARE standable, trying y1 upward.
		int y1cal = y1;
		// (a planned floor is where the plan was drawn: units and boxes all round it read as a floor one or two up)
		calibrate: for (int dy = 0; dy <= 2 && flatPlan == null; dy++) {
			int standable = 0, sampled = 0;
			for (int cx = ix1; cx <= ix2; cx += 3)
				for (int cz = iz1; cz <= iz2; cz += 3) {
					sampled++;
					if (chunk.isEmpty(cx, y1 + dy, cz) && !chunk.isEmpty(cx, y1 + dy - 1, cz))
						standable++;
				}
			if (sampled > 0 && standable * 2 > sampled) {
				y1cal = y1 + dy;
				break calibrate;
			}
		}
		final int yf = y1cal;
		if (vacantBare(generator)) {
			// a building to let (8.2): not a floor's odds and ends, but a move going on here and there
			me.daddychurchill.CityWorld.Support.Furniture.keepingClear(this::isStairClaimed,
					() -> me.daddychurchill.CityWorld.Support.FitVacant.furnish(generator, chunk, floor,
							heights.toWest() ? -1 : insetWE, heights.toEast() ? 16 : 15 - insetWE, yf,
							heights.toNorth() ? -1 : insetNS, heights.toSouth() ? 16 : 15 - insetNS));
			return;
		}
		// two passes, the second offset by 2: the CROSSED stair footprint can clip every cell of
		// one alignment while a whole bare strip sits between them (playtested)
		// (not on a planned floor of flats: each of its rooms was furnished as what it is, and a bed nook rolled
		// for a bare corner of a kitchen is the muddle the plan is there to end)
		for (int pass = 0; pass < 2 && flatPlan == null; pass++)
		for (int cx = ix1 + pass * 2; cx + roomWidth - 1 <= ix2; cx += roomWidth + 1)
			for (int cz = iz1 + pass * 2; cz + roomDepth - 1 <= iz2; cz += roomDepth + 1) {
				if (!chunkOdds.playOdds(0.8) || !bareFloor(chunk, cx, yf, cz) || !clutters(generator, chunk, cx, yf, cz))
					continue;
				int dW = cx, dE = 15 - (cx + roomWidth - 1), dN = cz, dS = 15 - (cz + roomDepth - 1);
				int best = Math.min(Math.min(dN, dS), Math.min(dW, dE));
				BlockFace side = best == dN ? BlockFace.NORTH
						: best == dS ? BlockFace.SOUTH : best == dW ? BlockFace.WEST : BlockFace.EAST;
				drawInteriorRoom(generator, chunk, rooms, floor, cx, yf, cz, height, side, materialWall,
						materialGlass);
				claimRect(cx - 1, cz - 1, cx + roomWidth, cz + roomDepth); // footprint + access ring
			}

		// 2x2 pass — a seat and its side table — everywhere a 3x3 could not line up
		for (int cx = ix1; cx + 1 <= ix2; cx += 3)
			for (int cz = iz1; cz + 1 <= iz2; cz += 3) {
				if (!chunkOdds.playOdds(0.5))
					continue;
				boolean bare = true;
				for (int dx = 0; dx <= 1 && bare; dx++)
					for (int dz = 0; dz <= 1 && bare; dz++)
						bare = !isStairClaimed(cx + dx, cz + dz) && chunk.isEmpty(cx + dx, yf, cz + dz)
								&& chunk.isEmpty(cx + dx, yf + 1, cz + dz)
								&& !chunk.isEmpty(cx + dx, yf - 1, cz + dz);
				if (!bare || !clutters(generator, chunk, cx, yf, cz)
						|| partsFloor(generator, chunk, yf, new int[] { cx, yf, cz }, new int[] { cx + 1, yf, cz + 1 }))
					continue;
				me.daddychurchill.CityWorld.Support.Furniture.sideTable(chunk, chunkOdds, cx, yf, cz,
						generator.flatWalls && plansWork());
				Material chair = me.daddychurchill.CityWorld.Support.FurnitureTags
						.pick(me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR, chunkOdds);
				if (chair != null)
					chunk.setBlock(cx + 1, yf, cz + 1, chair, me.daddychurchill.CityWorld.Support.FurnitureTags
							.facingFor(chair, BlockFace.NORTH));
				claimRect(cx - 1, cz - 1, cx + 2, cz + 2);
			}

		// Small-cell fallback: tight interiors (one-chunk civic strips, floors dominated by the
		// stair claim) can have NO spot where a 3x3 lines up — "like bottling lightning"
		// (playtested). Single bare cells get a small non-directional piece instead, so tight
		// floors read furnished rather than abandoned.
		for (int cx = ix1; cx <= ix2; cx++)
			for (int cz = iz1; cz <= iz2; cz++) {
				if (!chunkOdds.playOdds(0.08) || isStairClaimed(cx, cz))
					continue;
				if (!chunk.isEmpty(cx, yf, cz) || !chunk.isEmpty(cx, yf + 1, cz)
						|| chunk.isEmpty(cx, yf - 1, cz) || !clutters(generator, chunk, cx, yf, cz)
						|| partsFloor(generator, chunk, yf, new int[] { cx, yf, cz }))
					continue;
				switch (chunkOdds.getRandomInt(3)) {
				case 0 -> me.daddychurchill.CityWorld.Support.Furniture.pottedPlant(chunk, chunkOdds, cx, yf, cz);
				case 1 -> me.daddychurchill.CityWorld.Support.Furniture.sideTable(chunk, chunkOdds, cx, yf, cz,
						generator.flatWalls && plansWork());
				default -> me.daddychurchill.CityWorld.Support.Furniture.floorLamp(chunk, chunkOdds, cx, yf, cz);
				}
			}

		// The wall pass — art, sconces, shelves — for offices, shops and flats, which only had the
		// per-room accent until now (the house rooms call it themselves). A few rolls per floor,
		// each picking its own wall-backed cell, so a floor gets a couple of pieces, not a gallery.
		for (int i = 0; i < 3; i++)
			me.daddychurchill.CityWorld.Support.Furniture.wallDecor(generator, chunk, chunkOdds, ix1 - 1, ix2 + 1, yf,
					iz1 - 1, iz2 + 1);
		// and curtains at the ends of the windows, where a mod has them (7.4; no roll without one)
		me.daddychurchill.CityWorld.Support.Furniture.curtains(chunk, chunkOdds, ix1 - 1, ix2 + 1, yf, iz1 - 1,
				iz2 + 1);
		// a floor of flats is a home: now and then it has a pet (7.4; by place, no dice)
		if (rooms instanceof me.daddychurchill.CityWorld.Rooms.Populators.ApartmentWithFlats)
			me.daddychurchill.CityWorld.Support.Furniture.pet(generator, chunk, ix1, ix2, yf, iz1, iz2);
	}

	/**
	 * Whether the second pass dresses this place, by {@code treasures.interiors.clutter} (7.4): decided from the seed
	 * and the place, never the dice, so at 1 (as shipped) nothing changes.
	 */
	static boolean clutters(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z) {
		double share = generator.getSettings().interiors.clutter();
		if (share >= 1)
			return true;
		return me.daddychurchill.CityWorld.worldgen.RoomFiles.unit(me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(
				generator.getWorldSeed(), 0x636C75L, chunk.getBlockX(x), y, chunk.getBlockZ(z))) < share;
	}

	/** Whether the second pass would shut off some of the floor with a piece here (8.2; an older world is not asked). */
	private static boolean partsFloor(CityWorldGenerator generator, RealBlocks chunk, int y, int[]... cells) {
		return generator.flatWalls
				&& me.daddychurchill.CityWorld.Support.Furniture.shutsOff(chunk, y, java.util.List.of(cells));
	}

	/** Whether a roomWidth x roomDepth footprint is entirely empty standing room on solid floor. */
	private boolean bareFloor(RealBlocks chunk, int x, int y, int z) {
		for (int cx = x; cx < x + roomWidth; cx++)
			for (int cz = z; cz < z + roomDepth; cz++)
				if (isStairClaimed(cx, cz) || !chunk.isEmpty(cx, y, cz) || !chunk.isEmpty(cx, y + 1, cz)
						|| chunk.isEmpty(cx, y - 1, cz))
					return false;
		return true;
	}

	private void drawInteriorRoomsGrid(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			boolean drawNarrowInteriors, RoomProvider rooms, int floor, int y1, int height, int insetNS, int insetWE,
			boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairsLocation,
			Surroundings heights) {

		// outer rooms?
		boolean includeOuterRooms = insetNS <= maxInsetForRooms || insetWE <= maxInsetForRooms;

		// first try the narrow logic (single wall in the middle)
		if (drawNarrowInteriors) {

			// don't do these for rounded cases
			if (!allowRounded) {

				// Northward
				if (heights.toNorth())
					drawInteriorRoom(generator, chunk, rooms, floor, 3, y1, 1, height, BlockFace.NORTH, materialWall,
							materialGlass); // 1
				if (insetNS < 2)
					drawInteriorRoom(generator, chunk, rooms, floor, 8, y1, 2, height, BlockFace.WEST, materialWall,
							materialGlass); // 2

				// Eastward
				if (heights.toEast())
					drawInteriorRoom(generator, chunk, rooms, floor, 12, y1, 3, height, BlockFace.EAST, materialWall,
							materialGlass); // 3
				if (insetWE < 2)
					drawInteriorRoom(generator, chunk, rooms, floor, 11, y1, 8, height, BlockFace.NORTH, materialWall,
							materialGlass); // 4

				// Southward
				if (heights.toSouth())
					drawInteriorRoom(generator, chunk, rooms, floor, 11, y1, 12, height, BlockFace.SOUTH, materialWall,
							materialGlass); // 5
				if (insetNS < 2)
					drawInteriorRoom(generator, chunk, rooms, floor, 5, y1, 11, height, BlockFace.EAST, materialWall,
							materialGlass); // 6

				// Westward
				if (heights.toWest())
					drawInteriorRoom(generator, chunk, rooms, floor, 1, y1, 10, height, BlockFace.WEST, materialWall,
							materialGlass); // 7
				if (insetWE < 2)
					drawInteriorRoom(generator, chunk, rooms, floor, 2, y1, 5, height, BlockFace.SOUTH, materialWall,
							materialGlass); // 8
			}

			// if the narrow logic doesn't handle it, try to use the wide logic (two walls
			// in the middle)
		} else {

			// NW corner
			if (heights.toNorthWest()) {
				if (heights.toNorth() && heights.toWest()) {
					// 1 & 2
					drawInteriorRoom(generator, chunk, rooms, floor, 1, y1, 0, height, BlockFace.EAST, materialWall,
							materialGlass);
					drawInteriorRoom(generator, chunk, rooms, floor, 5, y1, 0, height, BlockFace.WEST, materialWall,
							materialGlass);
				}
			} else if (includeOuterRooms) {
				if (heights.toNorth()) {
					if (heights.toWest()) {
						// none
					} else if (stairsLocation != StairWell.NORTHWEST || stairsLocation != StairWell.WEST) {
						// n & m
						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 1, height, BlockFace.SOUTH,
								materialWall, materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 5, height, BlockFace.NORTH,
								materialWall, materialGlass);
					}
				} else {
					if (heights.toWest()
							&& (stairsLocation != StairWell.NORTHWEST || stairsLocation != StairWell.NORTH)) {
						// c & d
						drawInteriorRoom(generator, chunk, rooms, floor, 1, y1, 4, height, BlockFace.EAST, materialWall,
								materialGlass);
//						drawInteriorRoom(generator, chunk, rooms, floor, 5, y1, 4, height, 
//								BlockFace.WEST, materialWall, materialGlass);
					} else if (!allowRounded && stairsLocation == StairWell.SOUTHEAST) {
						// q
						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 4, height, BlockFace.EAST, materialWall,
								materialGlass);
					}
				}
			}

			// NE corner
			if (heights.toNorthEast()) {
				if (heights.toNorth() && heights.toEast()) {
					// 3 & 4
					drawInteriorRoom(generator, chunk, rooms, floor, 13, y1, 1, height, BlockFace.SOUTH, materialWall,
							materialGlass);
					drawInteriorRoom(generator, chunk, rooms, floor, 13, y1, 5, height, BlockFace.NORTH, materialWall,
							materialGlass);
				}
			} else if (includeOuterRooms) {
				if (heights.toNorth()) {
					if (heights.toEast()) {
						// none
					} else if (stairsLocation != StairWell.NORTHEAST || stairsLocation != StairWell.EAST) {
						// g & h
						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 1, height, BlockFace.SOUTH,
								materialWall, materialGlass);
//						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 5, height, 
//								BlockFace.NORTH, materialWall, materialGlass);
					}
				} else {
					if (heights.toEast()
							&& (stairsLocation != StairWell.NORTHEAST || stairsLocation != StairWell.NORTH)) {
						// a & b
						drawInteriorRoom(generator, chunk, rooms, floor, 8, y1, 4, height, BlockFace.EAST, materialWall,
								materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 12, y1, 4, height, BlockFace.WEST,
								materialWall, materialGlass);
					} else if (!allowRounded && stairsLocation == StairWell.SOUTHWEST) {
						// r
						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 4, height, BlockFace.SOUTH,
								materialWall, materialGlass);
					}
				}
			}

			// SW corner
			if (heights.toSouthWest()) {
				if (heights.toSouth() && heights.toWest()) {
					// 5 & 6
					drawInteriorRoom(generator, chunk, rooms, floor, 0, y1, 12, height, BlockFace.NORTH, materialWall,
							materialGlass);
					drawInteriorRoom(generator, chunk, rooms, floor, 0, y1, 8, height, BlockFace.SOUTH, materialWall,
							materialGlass);
				}
			} else if (includeOuterRooms) {
				if (heights.toSouth()) {
					if (heights.toWest()) {
						// none
					} else if (stairsLocation != StairWell.SOUTHWEST || stairsLocation != StairWell.WEST) {
						// p & o
//						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 8, height, 
//								BlockFace.SOUTH, materialWall, materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 12, height, BlockFace.NORTH,
								materialWall, materialGlass);
					}
				} else {
					if (heights.toWest()
							&& (stairsLocation != StairWell.SOUTHWEST || stairsLocation != StairWell.SOUTH)) {

						// j & i
						drawInteriorRoom(generator, chunk, rooms, floor, 1, y1, 9, height, BlockFace.EAST, materialWall,
								materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 5, y1, 9, height, BlockFace.WEST, materialWall,
								materialGlass);
					} else if (!allowRounded && stairsLocation == StairWell.NORTHEAST) {
						// t
						drawInteriorRoom(generator, chunk, rooms, floor, 4, y1, 9, height, BlockFace.NORTH,
								materialWall, materialGlass);
					}
				}
			}

			// SE corner
			if (heights.toSouthEast()) {
				if (heights.toSouth() && heights.toEast()) {
					// 7 & 8
					drawInteriorRoom(generator, chunk, rooms, floor, 12, y1, 13, height, BlockFace.WEST, materialWall,
							materialGlass);
					drawInteriorRoom(generator, chunk, rooms, floor, 8, y1, 13, height, BlockFace.EAST, materialWall,
							materialGlass);
				}
			} else if (includeOuterRooms) {
				if (heights.toSouth()) {
					if (heights.toEast()) {
						// none
					} else if (stairsLocation != StairWell.SOUTHEAST || stairsLocation != StairWell.EAST) {
						// e & f
						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 8, height, BlockFace.SOUTH,
								materialWall, materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 12, height, BlockFace.NORTH,
								materialWall, materialGlass);
					}
				} else {
					if (heights.toEast()
							&& (stairsLocation != StairWell.SOUTHEAST || stairsLocation != StairWell.SOUTH)) {

						// l & k
//						drawInteriorRoom(generator, chunk, rooms, floor, 8, y1, 9, height, 
//								BlockFace.EAST, materialWall, materialGlass);
						drawInteriorRoom(generator, chunk, rooms, floor, 12, y1, 9, height, BlockFace.WEST,
								materialWall, materialGlass);
					} else if (!allowRounded && stairsLocation == StairWell.NORTHWEST) {
						// s
						drawInteriorRoom(generator, chunk, rooms, floor, 9, y1, 9, height, BlockFace.WEST, materialWall,
								materialGlass);
					}
				}
			}
		}
	}

	// TODO I need to actually make this dynamic based on how much room there is
	private static final int roomWidth = 3;
	private static final int roomDepth = 3;

	private void drawInteriorRoom(CityWorldGenerator generator, RealBlocks chunk, RoomProvider rooms, int floor, int x,
			int y, int z, int height, BlockFace sideWithWall, Material materialWall, Material materialGlass) {

		for (int cx = x; cx < x + roomWidth; cx++)
			for (int cz = z; cz < z + roomDepth; cz++)
				if (isStairClaimed(cx, cz))
					return; // never build a room into the stairwell's claim
		// a room file's room where this place takes one (7.4, cityworld:room): it keeps clear of every doorway an
		// interior wall may still be given, as well as of the stairs and the doors already cut
		if (me.daddychurchill.CityWorld.worldgen.RoomFiles.drawGridRoom(generator, chunk, rooms, rooms.roomCount(), x, y,
				z, roomWidth, height, roomDepth, sideWithWall, (cx, cz) -> isKeptClear(cx, cz) || isDoorway(cx, cz))) {
			// its box and a ring round it are taken, as the sweep takes its own rooms': nothing later stands in the
			// cells it keeps clear, nor cuts a closet door onto its chairs
			claimRect(x - 1, z - 1, x + roomWidth, z + roomDepth);
			return;
		}
		rooms.drawFixtures(generator, chunk, chunkOdds, floor, x, y, z, roomWidth, height, roomDepth, sideWithWall,
				materialWall, materialGlass);

		// MODERN: dress the finished room with a tasteful floor accent (plant/lamp/pot), so interiors read
		// as lived-in rather than empty. No-op on CLASSIC and on cells the room already filled.
		me.daddychurchill.CityWorld.Support.Furniture.accentRoom(generator, chunk, chunkOdds, x, y, z, roomWidth,
				roomDepth);
	}

	private void drawInteriorNSWall(RealBlocks chunk, int x, int y1, int y2, int z, Material wallMaterial,
			Material glassMaterial) {
		drawInteriorNSWall(chunk, x, y1, y2, z, z + 8, wallMaterial, glassMaterial);
	}

	private void drawInteriorWEWall(RealBlocks chunk, int x, int y1, int y2, int z, Material wallMaterial,
			Material glassMaterial) {
		drawInteriorWEWall(chunk, x, x + 8, y1, y2, z, wallMaterial, glassMaterial);
	}

	private void drawInteriorNSWall(RealBlocks chunk, int x, int y1, int y2, int z1, int z2, Material wallMaterial,
			Material glassMaterial) {
		chunk.setBlocks(x, x + 1, y1, y2, z1, z2, wallMaterial, glassMaterial, wallsInterior, BlockFace.NORTH,
				BlockFace.SOUTH);
	}

	private void drawInteriorWEWall(RealBlocks chunk, int x1, int x2, int y1, int y2, int z, Material wallMaterial,
			Material glassMaterial) {
		chunk.setBlocks(x1, x2, y1, y2, z, z + 1, wallMaterial, glassMaterial, wallsInterior, BlockFace.EAST,
				BlockFace.WEST);
	}

	// 7.4: where this floor's interior doors may be cut (drawInteriorDoors runs after the rooms, and rolls for each
	// door): noted first, with no roll, so a room file keeps out of them. A room of CityWorld's own does not ask.
	private final boolean[] doorways = new boolean[256];
	private boolean notingDoorways;

	private void noteDoorways(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			boolean drawNarrowInteriors, int floor, int y1, int floorHeight, int insetNS, int insetWE,
			boolean allowRounded, Material materialWall, Material materialGlass, StairWell stairsLocation,
			Surroundings heights) {
		java.util.Arrays.fill(doorways, false);
		notingDoorways = true;
		try {
			drawInteriorDoors(generator, chunk, context, DoorStyle.WOOD, drawNarrowInteriors, floor, y1, floorHeight,
					insetNS, insetWE, allowRounded, materialWall, materialGlass, stairsLocation, heights);
		} finally {
			notingDoorways = false;
		}
	}

	private void noteDoorway(int x, int z, boolean wallRunsNorthSouth) {
		for (int d = -1; d <= 1; d++) {
			int cx = wallRunsNorthSouth ? x + d : x, cz = wallRunsNorthSouth ? z : z + d;
			if (cx >= 0 && cx < 16 && cz >= 0 && cz < 16)
				doorways[cx * 16 + cz] = true;
		}
	}

	private boolean isDoorway(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16 && doorways[x * 16 + z];
	}

	private void drawInteriorNSDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (notingDoorways) {
			noteDoorway(x, z + 1, true);
			return;
		}
		if (chunkOdds.playOdds(oddsOfAnInteriorDoor))
			drawDoor(chunk, x, x, x, y1, y2, z, z + 1, z + 2, BlockFace.WEST_NORTH_WEST, doorStyle, wall,
					interiorDoorMaterial);
	}

	private void drawInteriorWEDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (notingDoorways) {
			noteDoorway(x + 1, z, false);
			return;
		}
		if (chunkOdds.playOdds(oddsOfAnInteriorDoor))
			drawDoor(chunk, x, x + 1, x + 2, y1, y2, z, z, z, BlockFace.NORTH_NORTH_WEST, doorStyle, wall,
					interiorDoorMaterial);
	}

	private boolean doExteriorDoor(RealBlocks chunk, BlockFace direction) {
		boolean chunkXEven = getChunkX() % 2 == 0;
		boolean chunkZEven = getChunkZ() % 2 == 0;

		switch (direction) {
		default:
		case WEST_NORTH_WEST:
		case EAST_NORTH_EAST:
			return (chunkXEven && chunkZEven) || (chunkXEven && !chunkZEven);
		case NORTH_NORTH_WEST:
		case SOUTH_SOUTH_EAST:
			return (!chunkXEven && chunkZEven) || (!chunkXEven && !chunkZEven);
		}

	}

	private void drawExteriorNSDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (doExteriorDoor(chunk, BlockFace.WEST_NORTH_WEST)) {
//			if (chunkOdds.playOdds(oddsOfAnExteriorDoor)) {
			drawDoor(chunk, x, x, x, y1, y2, z, z + 1, z + 2, BlockFace.WEST_NORTH_WEST, doorStyle, wall,
					exteriorDoorMaterial);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z + 1);
			chunk.clearBlocks(x - 1, y1, y1 + 2, z + 1);
		}
	}

	private void drawExteriorSNDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (doExteriorDoor(chunk, BlockFace.EAST_NORTH_EAST)) {
//			if (chunkOdds.playOdds(oddsOfAnExteriorDoor)) {
			drawDoor(chunk, x, x, x, y1, y2, z, z + 1, z + 2, BlockFace.EAST_NORTH_EAST, doorStyle, wall,
					exteriorDoorMaterial);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z + 1);
			chunk.clearBlocks(x - 1, y1, y1 + 2, z + 1);
		}
	}

	private void drawExteriorWEDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (doExteriorDoor(chunk, BlockFace.NORTH_NORTH_WEST)) {
//			if (chunkOdds.playOdds(oddsOfAnExteriorDoor)) {
			drawDoor(chunk, x, x + 1, x + 2, y1, y2, z, z, z, BlockFace.NORTH_NORTH_WEST, doorStyle, wall,
					exteriorDoorMaterial);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z + 1);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z - 1);
		}
	}

	private void drawExteriorEWDoor(RealBlocks chunk, int x, int y1, int y2, int z, DoorStyle doorStyle,
			Material wall) {
		if (doExteriorDoor(chunk, BlockFace.SOUTH_SOUTH_EAST)) {
//			if (chunkOdds.playOdds(oddsOfAnExteriorDoor)) {
			drawDoor(chunk, x, x + 1, x + 2, y1, y2, z, z, z, BlockFace.SOUTH_SOUTH_EAST, doorStyle, wall,
					exteriorDoorMaterial);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z + 1);
			chunk.clearBlocks(x + 1, y1, y1 + 2, z - 1);
		}
	}

	// TODO roof fixtures still to do: stairwell access, castle trim. (Peaks, air conditioning, the penthouse floor
	// and the helipad exist.)
	protected void drawRoof(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y1, int insetNS,
			int insetWE, int floor, boolean allowRounded, Material material, Surroundings heights) {
		drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, false, material, heights,
				roofStyle);
	}

	private void drawRoof(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y1, int insetNS,
			int insetWE, int floor, boolean allowRounded, boolean outsetEffect, Material material, Surroundings heights,
			RoofStyle thisStyle) {

		// protect ourselves from really tall floors
		int maxHeight = Math.min(6, aboveFloorHeight);
		boolean isRounded = willBeRounded(allowRounded, heights);
		int inset = Math.max(insetNS, insetWE);

		// what type of roof are we talking about?
		switch (thisStyle) {
		case EDGED:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, true, heights);
			break;
		case FLATTOP:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			break;
		case PEAK:
			if (heights.getNeighborCount() == 0) {
				for (int i = 0; i < maxHeight; i++) {
					if (i == maxHeight - 2)
						drawCeilings(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS + i, insetWE + i,
								allowRounded, outsetEffect, true, material, heights);
					else
						drawWallParts(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS + i,
								insetWE + i, floor, allowRounded, true, true, material, heights);
				}
			} else {
				drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
						outsetEffect, material, false, heights);
				for (int i = 0; i < 4; i++)
					drawWallParts(generator, chunk, context, y1 + i, 1, insetNS + i, insetWE + i, floor, allowRounded,
							true, true, material, heights);
			}
			break;
		case PEAKS:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				for (int i = 0; i < 3; i++)
					chunk.setWalls(inset + 1 + i, 16 - inset - 1 - i, y1 + i, y1 + 1 + i, inset + 1 + i,
							16 - inset - 1 - i, material);
			}
			break;
		case DUPLOS:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, RoofFeature.SKYLIGHT, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				chunk.setWalls(inset + 1, 16 - inset - 1, y1, y1 + 3, inset + 1, 16 - inset - 1, material);
				chunk.setWalls(inset + 2, 16 - inset - 2, y1 + 1, y1 + 3, inset + 2, 16 - inset - 2, material);
				chunk.setWalls(inset + 3, 16 - inset - 3, y1 + 2, y1 + 3, inset + 3, 16 - inset - 3, material);
			}
			break;
		case BOXTOPS:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, RoofFeature.SKYLIGHT, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				chunk.setWalls(inset, 16 - inset, y1, y1 + 3, inset, 16 - inset, material);
				chunk.setWalls(inset + 1, 16 - inset - 1, y1 + 2, y1 + 3, inset + 1, 16 - inset - 1, material);
				chunk.setWalls(inset + 2, 16 - inset - 2, y1 + 2, y1 + 3, inset + 2, 16 - inset - 2, material);
			}
			break;
		case TENT_NORTHSOUTH:
			if (heights.getNeighborCount() == 0) {
				for (int i = 0; i < maxHeight; i++) {
					if (i == maxHeight - 2)
						drawCeilings(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS + i, insetWE,
								allowRounded, outsetEffect, true, material, heights);
					else
						drawWallParts(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS + i, insetWE,
								floor, allowRounded, true, true, material, heights);
				}
			} else {
				drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, outsetEffect, material,
						heights, RoofStyle.INSET_BOX);
//				drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, material, false, heights);
//				for (int i = 0; i < 3; i++)
//					drawExteriorParts(generator, chunk, context, y1 + i, 1, insetNS + i, insetWE, floor, 
//							CornerStyle.FILLED, allowRounded, false, material, material, heights);
			}
			break;
		case TENT_WESTEAST:
			if (heights.getNeighborCount() == 0) {
				for (int i = 0; i < maxHeight; i++) {
					if (i == maxHeight - 2)
						drawCeilings(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS, insetWE + i,
								allowRounded, outsetEffect, true, material, heights);
					else
						drawWallParts(generator, chunk, context, y1 + i * roofScale, roofScale, insetNS, insetWE + i,
								floor, allowRounded, true, true, material, heights);
				}
			} else {
				drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, outsetEffect, material,
						heights, RoofStyle.RAISED_BOX);
//				drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, material, false, heights);
//				for (int i = 0; i < 3; i++)
//					drawExteriorParts(generator, chunk, context, y1 + i, 1, insetNS, insetWE + i, floor, 
//							CornerStyle.FILLED, allowRounded, false, material, material, heights);
			}
			break;
		case BOXED:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			drawWallParts(generator, chunk, context, y1, 2, insetNS, insetWE, floor, allowRounded, true, true, material,
					heights);
			break;
		case INSET_BOX:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			drawWallParts(generator, chunk, context, y1, 1, insetNS, insetWE, floor, allowRounded, true, true, material,
					heights);
			drawWallParts(generator, chunk, context, y1 + 1, 2, insetNS + 1, insetWE + 1, floor, allowRounded, true,
					true, material, heights);
			break;
		case INSET_BOXES:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				chunk.setWalls(inset + 1, 16 - inset - 1, y1, y1 + 2, inset + 1, 16 - inset - 1, material);
			}
			break;
		case RAISED_BOX:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			drawWallParts(generator, chunk, context, y1, 1, insetNS + 1, insetWE + 1, floor, allowRounded, true, true,
					material, heights);
			drawWallParts(generator, chunk, context, y1 + 1, 2, insetNS, insetWE, floor, allowRounded, true, true,
					material, heights);
			break;
		case RAISED_BOXES:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				chunk.setWalls(inset + 1, 16 - inset - 1, y1, y1 + 1, inset + 1, 16 - inset - 1, material);
				chunk.setWalls(inset, 16 - inset, y1 + 1, y1 + 3, inset, 16 - inset, material);
			}
			break;
		case INSET_RIDGEBOX:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			drawWallParts(generator, chunk, context, y1, 1, insetNS, insetWE, floor, allowRounded, true, true, material,
					heights);
			drawWallParts(generator, chunk, context, y1, 1, insetNS + 1, insetWE + 1, floor, allowRounded, true, true,
					material, heights);
			drawWallParts(generator, chunk, context, y1 + 1, 3, insetNS + 2, insetWE + 2, floor, allowRounded, true,
					true, material, heights);
			drawWallParts(generator, chunk, context, y1 + 3, 1, insetNS + 1, insetWE + 1, floor, allowRounded, true,
					true, material, heights);
			break;
		case INSET_RIDGEBOXES:
			drawEdgedRoof(generator, chunk, context, y1, insetNS, insetWE, floor, roofFeature, allowRounded,
					outsetEffect, material, false, heights);
			if (!isRounded) {
				chunk.setWalls(inset + 2, 16 - inset - 2, y1, y1 + 3, inset + 2, 16 - inset - 2, material);
				chunk.setWalls(inset + 1, 16 - inset - 1, y1 + 2, y1 + 3, inset + 1, 16 - inset - 1, material);
			}
			break;
		case OUTSET_BOX:
			drawEdgedRoof(generator, chunk, context, y1, insetNS - 1, insetWE - 1, floor, roofFeature, allowRounded,
					outsetEffect, material, true, heights);
			drawWallParts(generator, chunk, context, y1, 2, insetNS - 1, insetWE - 1, floor, allowRounded, true, true,
					material, heights);
			break;
		}
	}

	protected void drawRoof(CityWorldGenerator generator, RealBlocks chunk, DataContext context, int y1, int insetNS,
			int insetWE, int floor, boolean allowRounded, boolean outsetEffect, Material material, Surroundings heights,
			RoofStyle thisStyle, RoofFeature thisFeature) {

		// protect ourselves from really tall floors
		boolean isRounded = willBeRounded(allowRounded, heights);
		int inset = Math.max(insetNS, insetWE);

		// add some balloons?
		if (generator.worldStyle == WorldStyle.FLOATING) {
			switch (thisStyle) {
			case FLATTOP:
			case EDGED:
			case BOXED:
			case BOXTOPS:
			case DUPLOS:
			case INSET_BOX:
			case INSET_BOXES:
			case INSET_RIDGEBOX:
			case INSET_RIDGEBOXES:
			case RAISED_BOX:
			case RAISED_BOXES:
			case OUTSET_BOX:
				switch (roofFeature) {
				case CONDITIONERS:
				case PLAIN:
				case SKYLIGHT:
				case SKYLIGHT_BOX:
				case SKYLIGHT_CHECKERS:
				case SKYLIGHT_CROSS:
				case SKYLIGHT_NS:
				case SKYLIGHT_TINY:
				case SKYLIGHT_WE:
					StructureInAirProvider balloons = generator.structureInAirProvider;
					int y2 = y1;
					if (isRounded) {
						balloons.generateBalloon(generator, chunk, context, 7, y2, 7, chunkOdds);
					} else {
						if (chunkOdds.flipCoin())
							balloons.generateBigBalloon(generator, chunk, context, y2, chunkOdds);
						else {
							if (chunkOdds.playOdds(Odds.oddsPrettyLikely))
								balloons.generateBalloon(generator, chunk, context, inset + 2, y2, inset + 2,
										chunkOdds);
							if (chunkOdds.playOdds(Odds.oddsPrettyLikely))
								balloons.generateBalloon(generator, chunk, context, inset + 2, y2, 16 - inset - 2,
										chunkOdds);
							if (chunkOdds.playOdds(Odds.oddsPrettyLikely))
								balloons.generateBalloon(generator, chunk, context, 16 - inset - 2, y2, inset + 2,
										chunkOdds);
							if (chunkOdds.playOdds(Odds.oddsPrettyLikely))
								balloons.generateBalloon(generator, chunk, context, 16 - inset - 2, y2, 16 - inset - 2,
										chunkOdds);
						}
					}
					break;
				default:
					// for the rest of them do nothing
					break;
				}
				break;
			default:
				// for the rest of them do nothing
				break;
			}
		}
	}

	private void drawEdgedRoof(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int y1,
			int insetNS, int insetWE, int floor, RoofFeature features, boolean allowRounded, boolean outsetEffect,
			Material material, boolean doEdge, Surroundings heights) {

		// a little bit of edge
		if (doEdge)
			drawWallParts(generator, chunk, context, y1, 1, insetNS, insetWE, floor, allowRounded, true, true, material,
					heights);
		if (features == RoofFeature.ANTENNAS && heights.getCompleteNeighborCount() != 0)
			features = RoofFeature.CONDITIONERS;
		// a helipad wants a tall flat roof with room for the pad (first version also wanted the tower standing alone,
		// and 40 probed candidates drew none: tall towers here are nearly always joined to their neighbours)
		// — and one pad per building, not one per chunk: the roof feature is shared across a connected building, so
		// only its north-west chunk (nothing joined to the north or west) draws it; the rest get air conditioners
		if (features == RoofFeature.HELIPAD && (floor < 6 || Math.max(insetNS, insetWE) > 3 || heights.toNorth()
				|| heights.toWest()))
			features = RoofFeature.CONDITIONERS;

		// add the special features
		switch (features) {
		default:
		case PLAIN:
			break;
		case ANTENNAS:
			drawAntenna(chunk, 6, y1, 6);
			drawAntenna(chunk, 6, y1, 9);
			drawAntenna(chunk, 9, y1, 6);
			drawAntenna(chunk, 9, y1, 9);
			break;
		case CONDITIONERS:
			drawConditioner(chunk, 6, y1, 6);
			drawConditioner(chunk, 6, y1, 9);
			drawConditioner(chunk, 9, y1, 6);
			drawConditioner(chunk, 9, y1, 9);
			break;
		case HELIPAD:
			drawHelipad(chunk, y1);
			break;
		case TILE:
			drawCeilings(generator, chunk, context, y1, 1, insetNS + 1, insetWE + 1, allowRounded, outsetEffect, true,
					tileMaterial, heights);
			break;
		case SKYLIGHT:
			chunk.setBlocks(5, 6, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(10, 11, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 5, 11, Material.GLASS);
			break;
		case SKYPEAK:
			chunk.setBlocks(5, 6, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(10, 11, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 5, 6, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 10, 11, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 6, 10, Material.AIR);

			chunk.setWalls(6, 10, y1, y1 + 1, 6, 10, Material.GLASS);
			chunk.setBlocks(7, 9, y1 + 1, y1 + 2, 7, 9, Material.GLASS);
			break;
		case ALTPEAK:
			chunk.setBlocks(5, 6, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(10, 11, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 5, 6, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 10, 11, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 6, 10, Material.AIR);

			chunk.setWalls(6, 10, y1, y1 + 1, 6, 10, material);
			chunk.setBlocks(7, 9, y1 + 1, y1 + 2, 7, 9, Material.GLASS);
			break;
		case ALTPEAK2:
			chunk.setBlocks(5, 6, y1 - 1, 6, 10, material);
			chunk.setBlocks(10, 11, y1 - 1, 6, 10, material);
			chunk.setBlocks(6, 10, y1 - 1, 5, 6, material);
			chunk.setBlocks(6, 10, y1 - 1, 10, 11, material);
			chunk.setBlocks(6, 10, y1 - 1, 6, 10, Material.AIR);

			chunk.setWalls(6, 10, y1, y1 + 1, 6, 10, material);
			chunk.setBlocks(7, 9, y1 + 1, y1 + 2, 7, 9, Material.GLASS);
			break;
		case SKYLIGHT_NS:
			chunk.setBlocks(6, 10, y1 - 1, 6, 7, Material.GLASS); // TODO these should only create class if the
			// surrounding blocks are set to something
			chunk.setBlocks(6, 10, y1 - 1, 9, 10, Material.GLASS);
			break;
		case SKYLIGHT_WE:
			chunk.setBlocks(6, 7, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(9, 10, y1 - 1, 6, 10, Material.GLASS);
			break;
		case SKYLIGHT_BOX:
			chunk.setBlocks(5, 6, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(10, 11, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 5, 6, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 10, 11, Material.GLASS);
			break;
		case SKYLIGHT_TINY:
			chunk.setBlocks(7, 9, y1 - 1, 7, 9, Material.GLASS);
			break;
		case SKYLIGHT_CHECKERS:
			chunk.setBlock(6, y1 - 1, 6, Material.GLASS);
			chunk.setBlock(8, y1 - 1, 6, Material.GLASS);
			chunk.setBlock(7, y1 - 1, 7, Material.GLASS);
			chunk.setBlock(9, y1 - 1, 7, Material.GLASS);
			chunk.setBlock(6, y1 - 1, 8, Material.GLASS);
			chunk.setBlock(8, y1 - 1, 8, Material.GLASS);
			chunk.setBlock(7, y1 - 1, 9, Material.GLASS);
			chunk.setBlock(9, y1 - 1, 9, Material.GLASS);
			break;
		case SKYLIGHT_CROSS:
			chunk.setBlocks(7, 9, y1 - 1, 6, 10, Material.GLASS);
			chunk.setBlocks(6, 10, y1 - 1, 7, 9, Material.GLASS);
			break;
		}
	}

	/**
	 * A helipad let into the roof (from Ed's roof-fixture TODO): a grey pad with a yellow edge, a white H across the
	 * middle, and a light standing at each corner.
	 */
	private void drawHelipad(InitialBlocks chunk, int y1) {
		int y = y1 - 1;
		chunk.setBlocks(4, 12, y, 4, 12, Material.YELLOW_CONCRETE);
		chunk.setBlocks(5, 11, y, 5, 11, Material.GRAY_CONCRETE);
		chunk.setBlocks(6, 7, y, 6, 10, Material.WHITE_CONCRETE);
		chunk.setBlocks(9, 10, y, 6, 10, Material.WHITE_CONCRETE);
		chunk.setBlocks(7, 9, y, 7, 9, Material.WHITE_CONCRETE);
		for (int[] c : new int[][] { { 4, 4 }, { 4, 11 }, { 11, 4 }, { 11, 11 } })
			chunk.setBlock(c[0], y1, c[1], Material.END_ROD);
	}

	private void drawAntenna(InitialBlocks chunk, int x, int y, int z) {

		if (chunkOdds.flipCoin()) {
			int y2 = y + 8 + chunkOdds.getRandomInt(8);
			chunk.setBlocks(x, y, y + 3, z, antennaBase);
			chunk.setBlocks(x, y + 2, y2, z, postMaterial != null ? postMaterial : antenna);
			if (y2 >= navLightY) {
				navLightX = x;
				navLightY = y2 - 1;
				navLightZ = z;
			}
		}
	}

	private void drawNavLight(RealBlocks chunk, DataContext context) {
		if (navLightY > 0)
//			chunk.setTorch(navLightX, navLightY, navLightZ, context.torchMat, BadMagic.Torch.FLOOR);
			// a look's warning light at the tip of the tallest mast (pool light/warning, 7.4), an end rod without one
			chunk.setBlock(navLightX, navLightY, navLightZ, me.daddychurchill.CityWorld.Support.MaterialTags
					.pick(me.daddychurchill.CityWorld.Support.MaterialTags.LIGHT_WARNING, chunkOdds, Material.END_ROD));
	}

	private void drawConditioner(InitialBlocks chunk, int x, int y, int z) {

		// TODO air conditioner tracks are not round
		if (chunkOdds.flipCoin()) {
			chunk.setBlock(x, y, z, conditioner);
			chunk.setBlock(x, y + 1, z, conditionerTrim);
			if (chunkOdds.flipCoin()) {
				chunk.setBlockIfEmpty(x - 1, y, z, duct);
				chunk.setBlockIfEmpty(x - 2, y, z, duct);
			}
			if (chunkOdds.flipCoin()) {
				chunk.setBlockIfEmpty(x + 1, y, z, duct);
				chunk.setBlockIfEmpty(x + 2, y, z, duct);
			}
			if (chunkOdds.flipCoin()) {
				chunk.setBlockIfEmpty(x, y, z - 1, duct);
				chunk.setBlockIfEmpty(x, y, z - 2, duct);
			}
			if (chunkOdds.flipCoin()) {
				chunk.setBlockIfEmpty(x, y, z + 1, duct);
				chunk.setBlockIfEmpty(x, y, z + 2, duct);
			}
			if (chunkOdds.flipCoin()) {
				chunk.setBlock(x, y, z, conditioner);
				chunk.setBlock(x, y + 1, z, conditionerTrim);
//			} else {
//				chunk.setBlocks(x, x + 2, y, z, z + 2, conditioner);
//				chunk.setBlocks(x, x + 2, y + 1, z, z + 2, conditionerGrill);
			}
		}
	}

	private void drawDoor(RealBlocks chunk, int x1, int x2, int x3, int y1, int y2, int z1, int z2, int z3,
			BlockFace direction, DoorStyle doorStyle, Material wallMaterial, Material doorMaterial) {
		if (doorStyle != DoorStyle.NONE)
			keepDoorwayClear(x2, z2, x1 == x3);

		// frame the door
		chunk.setBlocks(x1, y1, y2, z1, wallMaterial);
		chunk.setBlocks(x2, y1 + 2, y2, z2, wallMaterial);
		chunk.setBlocks(x3, y1, y2, z3, wallMaterial);

		// place the door
		switch (doorStyle) {
		case HOLE:
			chunk.clearBlocks(x2, y1, y1 + 2, z2);
			break;
		case WOOD:
			if (garageDoorMaterial != null && doorMaterial == exteriorDoorMaterial) {
				// an industrial bay: the frame's three columns become a garage door two high — a
				// column of part=middle under part=top per cell. Its facing runs ALONG the panel (the
				// mod's convention: facing=east is a panel across x), so it is turned across the door's
				// outward direction.
				// Three to seven high (the owner's first look: two was "too short — can't get in, the open
				// door eats half a block"), one height per building, never taller than the floor.
				BlockFace along = BlockFace.fromDirection(chunk.fixFacing(direction).toDirection().getClockWise());
				// (7.6) a door of plain panels (no `part`: a roller shutter that is one flat block a cell, drawn
				// across its own facing as most blocks are) fronts the way the doorway does, not along it
				if (garageDoorMaterial.getBlockState().getProperties().stream().noneMatch(p -> p.getName().equals("part")))
					along = me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(garageDoorMaterial,
							chunk.fixFacing(direction));
				int high = Math.max(2, Math.min(garageDoorHeight, y2 - y1));
				for (int[] c : new int[][] { { x1, z1 }, { x2, z2 }, { x3, z3 } }) {
					for (int dy = 0; dy < high - 1; dy++)
						chunk.setBlock(c[0], y1 + dy, c[1], garageDoorMaterial, along, "part", "middle", "open", "false");
					chunk.setBlock(c[0], y1 + high - 1, c[1], garageDoorMaterial, along, "part", "top", "open", "false");
				}
				break;
			}
			chunk.setDoor(x2, y1, z2, doorMaterial, direction);
			break;
		case NONE:
			break;
		}
	}

	private WallStyle pickWallStyle() {
		if (wallsWE.isSame(wallsWEAlt))
			return WallStyle.SAME;
		else {
			switch (chunkOdds.getRandomInt(4)) {
			default:
			case 0:
				return WallStyle.ALTFLOORS;
			case 1:
				return WallStyle.ALTINDENT;
			case 2:
				return WallStyle.RANDOM;
			case 3:
				return WallStyle.PENTHOUSE;
			}
		}
	}

	private RoofStyle pickRoofStyle() {
//		return RoofStyle.BOXED;
		RoofStyle[] values = RoofStyle.values();
		return values[chunkOdds.getRandomInt(values.length)];
	}

	private RoofFeature pickRoofFeature() {
//		return RoofFeature.TILE;
		RoofFeature[] values = RoofFeature.values();
		return values[chunkOdds.getRandomInt(values.length)];
	}

	private Material pickGlassMaterial() {
		switch (chunkOdds.getRandomInt(2)) {
		case 0:
		default:
			return Material.GLASS;
		case 1:
			if (chunkOdds.playOdds(Odds.oddsExceedinglyUnlikely))
				// the bars-for-windows building: its rails come from the railing pool (metal fences)
				return MaterialTags.pick(MaterialTags.FITTINGS_RAILING, chunkOdds, Material.IRON_BARS);
			else
				// the pane half of the split is where a framed window from the pool fits: thin,
				// centred, turned along the wall by withFaces exactly as a pane is connected
				return MaterialTags.pick(MaterialTags.FITTINGS_WINDOW, chunkOdds, Material.GLASS_PANE);
		}
	}

	/** Whether the glass is a thin centred pane (vanilla's, or a pooled window) rather than a full block —
	 *  the cases the inset and corner rules were written for. */
	private boolean thinGlass() {
		return glassMaterial == Material.GLASS_PANE
				|| (glassMaterial != Material.GLASS && (MaterialTags.resolve(MaterialTags.FITTINGS_WINDOW).contains(glassMaterial)
						|| MaterialTags.resolve(MaterialTags.FITTINGS_RAILING).contains(glassMaterial)));
	}

	protected InteriorStyle pickInteriorStyle() {
		switch (chunkOdds.getRandomInt(10)) {
		case 0:
			return InteriorStyle.RANDOM;
		case 1:
			return InteriorStyle.WALLS_ONLY;
		case 2:
			return InteriorStyle.COLUMNS_ONLY;
		case 3:
		case 4:
			return InteriorStyle.COLUMNS_OFFICES;
		default:
			return InteriorStyle.WALLS_OFFICES;
		}
	}

	private CornerWallStyle pickCornerStyle() {
		switch (chunkOdds.getRandomInt(16)) {
		case 0:
			return CornerWallStyle.WOODCOLUMN;
		case 1:
			return CornerWallStyle.WOODTHENFILLED;
		case 2:
			return CornerWallStyle.STONECOLUMN;
		case 3:
			return CornerWallStyle.STONETHENFILLED;
		case 4:
			return CornerWallStyle.FILLEDTHENEMPTY;
		case 5:
		case 6:
		case 7:
		case 8:
			return CornerWallStyle.EMPTY;
		default:
			return CornerWallStyle.FILLED;
		}
	}

	// descendants can override this to do something special
	protected InteriorStyle getFloorsInteriorStyle(int floor) {
		return interiorStyle;
	}


	/**
	 * Skybridges (Macaw's Bridges): a deck between an upper floor of this tower and one of a different building next
	 * door, where both have at least {@code bridges.skybridgeMinFloors} floors and a floor at the same height —
	 * survivors' ways about a ruined city, so Apocalypse's by default. A two-wide solid deck from
	 * {@code #cityworld:fittings/skybridge} or, as often, a one-wide rope bridge from
	 * {@code #cityworld:fittings/rope_bridge}. Each chunk draws its own half, from its wall to the chunk edge, and the
	 * pair decides everything from ONE seed (the western or northern chunk's), so both halves agree on the floor, the
	 * kind, the deck and whether there is a bridge at all; a doorway is cut where the deck meets the wall. Pairs
	 * within the platmap only (a platmap's edge chunks are roads in any case). Empty pools: nothing drawn.
	 */
	private void drawSkybridges(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		if (!settings.includeSkybridges || height < settings.skybridgeMinFloors)
			return;
		if (platX > 0)
			skybridge(generator, chunk, platmap.getLot(platX - 1, platZ), BlockFace.WEST, chunkX - 1, chunkZ);
		if (platX < PlatMap.Width - 1)
			skybridge(generator, chunk, platmap.getLot(platX + 1, platZ), BlockFace.EAST, chunkX, chunkZ);
		if (platZ > 0)
			skybridge(generator, chunk, platmap.getLot(platX, platZ - 1), BlockFace.NORTH, chunkX, chunkZ - 1);
		if (platZ < PlatMap.Width - 1)
			skybridge(generator, chunk, platmap.getLot(platX, platZ + 1), BlockFace.SOUTH, chunkX, chunkZ);
		StreetRope rope = streetRope(generator, platmap);
		if (rope != null) // this tower's half, if the platmap's one rope across a street starts or ends here
			for (BlockFace toward : rope.alongX ? new BlockFace[] { BlockFace.EAST, BlockFace.WEST }
					: new BlockFace[] { BlockFace.SOUTH, BlockFace.NORTH })
				if (platX + toward.getModX() == rope.platX && platZ + toward.getModZ() == rope.platZ)
					drawDeck(chunk, toward, rope.deckY, rope.rope, true);
	}

	/**
	 * The one rope bridge across a street a platmap may have: from an upper floor of one tower over a road chunk to
	 * the same floor of another building's tower on the far side (the road chunk {@code platX, platZ}). Every pair
	 * of towers of at least {@code roads.skybridgeMinFloors} with a road chunk between them and a floor in common is a
	 * candidate, and the platmap rolls {@code roads.oddsOfStreetRope} once and takes one of them by its seed — the
	 * owner: "rarely a rope once crossing a street would be ok, like one per region max". The towers and the road
	 * chunk each ask, and each gets the same answer from the plan alone.
	 */
	record StreetRope(int platX, int platZ, boolean alongX, int deckY, Material rope) {
	}

	static StreetRope streetRope(CityWorldGenerator generator, PlatMap platmap) {
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		if (!settings.includeSkybridges)
			return null;
		Odds dice = new Odds(generator.getWorldSeed() ^ ((long) platmap.originX << 32) ^ (platmap.originZ & 0xffffffffL)
				^ 0x5354524545544cL);
		if (!dice.playOdds(settings.oddsOfStreetRope))
			return null;
		java.util.List<int[]> found = new java.util.ArrayList<>(); // platX, platZ, alongX, floorAt
		for (int x = 0; x < PlatMap.Width; x++)
			for (int z = 0; z < PlatMap.Width; z++) {
				if (!(platmap.getLot(x, z) instanceof RoadLot))
					continue;
				for (int axis = 0; axis < 2; axis++) {
					int dx = axis == 0 ? 1 : 0, dz = 1 - dx;
					if (x - dx < 0 || z - dz < 0 || x + dx >= PlatMap.Width || z + dz >= PlatMap.Width)
						continue;
					if (platmap.getLot(x - dx, z - dz) instanceof FinishedBuildingLot a
							&& platmap.getLot(x + dx, z + dz) instanceof FinishedBuildingLot b
							&& a.getConnectedKey() != b.getConnectedKey()
							&& a.height >= settings.skybridgeMinFloors && b.height >= settings.skybridgeMinFloors) {
						int floorAt = sharedFloor(generator, a, b);
						if (floorAt >= 0)
							found.add(new int[] { x, z, axis == 0 ? 1 : 0, floorAt });
					}
				}
			}
		if (found.isEmpty())
			return null;
		int[] pick = found.get(dice.getRandomInt(found.size()));
		Material rope = MaterialTags.pick(MaterialTags.FITTINGS_ROPE_BRIDGE, dice, null);
		return rope == null ? null : new StreetRope(pick[0], pick[1], pick[2] == 1, pick[3], rope);
	}

	/** The road chunk's part of the platmap's rope across a street, if it is this chunk: rope the whole way over. */
	static void drawStreetRope(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
		StreetRope rope = streetRope(generator, platmap);
		if (rope == null || rope.platX != platX || rope.platZ != platZ)
			return;
		net.minecraft.world.level.block.state.BlockState facing = rope.rope.withFacing(rope.alongX ? BlockFace.EAST : BlockFace.SOUTH);
		net.minecraft.world.level.block.state.BlockState middle = Material.withProperty(facing, "connection",
				rope.alongX ? "middle_ns" : "middle_ew");
		for (int i = 0; i < 16; i++) {
			int x = rope.alongX ? i : 7, z = rope.alongX ? 7 : i;
			chunk.setBlockState(x, rope.deckY, z, middle);
			chunk.setBlocks(x, x + 1, rope.deckY + 1, rope.deckY + 3, z, z + 1, Material.AIR);
		}
	}

	/**
	 * The highest rise both towers have a floor at, below either roof and above the second floor, as a block y, or -1
	 * — read the same way from either side, so the two halves meet (upper floors sit at streetLevel + 2 + rise).
	 */
	private static int sharedFloor(CityWorldGenerator generator, FinishedBuildingLot a, FinishedBuildingLot b) {
		int top = Math.min(a.otherFloorHeight * (a.height - 1), b.otherFloorHeight * (b.height - 1));
		int bottom = 2 * Math.max(a.otherFloorHeight, b.otherFloorHeight);
		for (int rise = top; rise >= bottom; rise--)
			if (rise % a.otherFloorHeight == 0 && rise % b.otherFloorHeight == 0)
				return generator.streetLevel + rise + 2;
		return -1;
	}

	private void skybridge(CityWorldGenerator generator, RealBlocks chunk, PlatLot neighbour, BlockFace toward,
			int pairX, int pairZ) {
		if (!(neighbour instanceof FinishedBuildingLot other) || other.getConnectedKey() == getConnectedKey())
			return;
		// floors of two heights (a kind's tall ground floor): the shared-floor sum below does not hold
		if (firstFloorHeight != otherFloorHeight || other.firstFloorHeight != other.otherFloorHeight)
			return;
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		if (other.height < settings.skybridgeMinFloors)
			return;
		boolean alongX = toward == BlockFace.EAST || toward == BlockFace.WEST;
		long pairKey = ((long) pairX << 32) ^ (pairZ & 0xffffffffL) ^ (alongX ? 0x534B5942524447L : 0x4E535F4252444745L);
		Odds pair = new Odds(generator.getWorldSeed() ^ pairKey);
		boolean ropes = pair.flipCoin();
		Material deck = MaterialTags.pick(ropes ? MaterialTags.FITTINGS_ROPE_BRIDGE : MaterialTags.FITTINGS_SKYBRIDGE, pair, null);
		if (deck == null) { // the other kind, if the pool for this one is empty
			ropes = !ropes;
			deck = MaterialTags.pick(ropes ? MaterialTags.FITTINGS_ROPE_BRIDGE : MaterialTags.FITTINGS_SKYBRIDGE, pair, null);
		}
		if (deck == null || !pair.playOdds(settings.oddsOfSkybridge))
			return;

		int floorAt = sharedFloor(generator, this, other);
		if (floorAt >= 0)
			drawDeck(chunk, toward, floorAt, deck, ropes);
	}

	/**
	 * This chunk's half of a bridge leaving toward {@code toward} at floor {@code floorAt}: from the chunk edge
	 * inward, the deck runs on until it meets a block at that floor — the wall, a setback's wall, whatever the ruin
	 * left standing — and the doorway is cut there. It never gives up: a half that found no wall where it looked for
	 * one left the other half ending in mid-air (owner, 2026-11-03); nothing in the whole row, and it stops at the
	 * chunk's middle. A solid deck is two rows of side pieces, rails on the outside of each; a rope bridge one row,
	 * its end piece at the wall named by the way the bridge continues and its middles by their rails (the mod's
	 * names, read from its models: middle_ns walks east-west). The mod's decks are a low plate in their block, so the
	 * deck is level with the floor: a step of a quarter.
	 */
	private static void drawDeck(RealBlocks chunk, BlockFace toward, int floorAt, Material deck, boolean ropes) {
		boolean alongX = toward == BlockFace.EAST || toward == BlockFace.WEST;
		int lo = 7, hi = ropes ? 7 : 8; // the deck's rows across
		int edge = toward == BlockFace.EAST || toward == BlockFace.SOUTH ? 15 : 0;
		int step = edge == 15 ? -1 : 1;
		int wall = edge == 15 ? 7 : 8;
		for (int i = edge; i >= 0 && i <= 15; i += step) {
			int x = alongX ? i : lo, z = alongX ? lo : i;
			if (!chunk.isEmpty(x, floorAt, z) || !chunk.isEmpty(x, floorAt + 1, z)) {
				wall = i;
				break;
			}
		}
		net.minecraft.world.level.block.state.BlockState facing = deck.withFacing(alongX ? BlockFace.EAST : BlockFace.SOUTH);
		String ropeEnd = toward == BlockFace.EAST ? "middle_end_e" : toward == BlockFace.WEST ? "middle_end_w"
				: toward == BlockFace.SOUTH ? "middle_end_s" : "middle_end_n";
		String ropeMiddle = alongX ? "middle_ns" : "middle_ew";
		// the doorway goes on through every solid cell behind the first — a shutter or sill hung outside the wall, then
		// the wall itself — up to three deep, to the room. Each doorway cell gets a deck piece too: the first block
		// met is often outside the floor's edge, so clearing it alone left a hole down beside the deck (owner,
		// 2026-11-04: "clearing out at the end of the bridge but not checking under it"), and the real wall stood
		// on in the way
		int inner = wall;
		while (inner + step >= 0 && inner + step <= 15 && Math.abs(inner + step - wall) < 3) {
			int x = alongX ? inner + step : lo, z = alongX ? lo : inner + step;
			if (chunk.isEmpty(x, floorAt, z) && chunk.isEmpty(x, floorAt + 1, z))
				break;
			inner += step;
		}
		for (int j = lo; j <= hi; j++) {
			String side = alongX ? (j == lo ? "side_n" : "side_s") : (j == lo ? "side_w" : "side_e");
			for (int i = inner; i != edge - step; i -= step) { // outward: from the doorway's inner cell to the edge
				int x = alongX ? i : j, z = alongX ? j : i;
				String piece = !ropes ? side : i == inner ? ropeEnd : ropeMiddle;
				chunk.setBlockState(x, floorAt, z, ropes ? Material.withProperty(facing, "connection", piece)
						: deck.withProperty("connection", piece));
				chunk.setBlocks(x, x + 1, floorAt + 1, floorAt + 3, z, z + 1, Material.AIR);
			}
		}
	}
}
