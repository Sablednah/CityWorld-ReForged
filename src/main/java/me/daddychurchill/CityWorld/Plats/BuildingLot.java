package me.daddychurchill.CityWorld.Plats;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;
import net.minecraft.world.level.block.state.properties.Half;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Factories.MaterialFactory;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.EmptyWithNothing;
import me.daddychurchill.CityWorld.Support.CornerBlocks;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import me.daddychurchill.CityWorld.Support.SurroundingFloors;
import me.daddychurchill.CityWorld.Support.Surroundings;

public abstract class BuildingLot extends ConnectedLot {

	private static final RoomProvider contentsNothing = new EmptyWithNothing();
	private final static CornerBlocks cornerBlocks = new CornerBlocks();

	protected boolean neighborsHaveIdenticalHeights;
	private final double neighborsHaveSimilarHeightsOdds;
	final double neighborsHaveSimilarRoundedOdds;
	protected int height; // floors up
	protected int depth; // floors down

	/** How many floors it has above the ground (for its name: Support/BuildingNames). */
	public final int storeys() {
		return height;
	}

	protected int aboveFloorHeight;
	protected final int basementFloorHeight;
	protected boolean needStairsUp;
	protected boolean needStairsDown;

	final static Material antennaBase = Material.CLAY;
	final static Material antenna = Material.SPRUCE_FENCE;
	final static Material conditioner = Material.SMOOTH_STONE;
	final static Material conditionerTrim = Material.STONE_PRESSURE_PLATE;
	protected final static Material conditionerGrill = Material.RAIL;
	final static Material duct = Material.STONE_SLAB;
	final static Material tileMaterial = Material.STONE_SLAB;

	public enum StairStyle {
		STUDIO_A, CROSSED, LANDING, CORNER
	}

	private StairStyle stairStyle; // as rolled, unless oneSidedStairs() says otherwise
	private final StairFacing stairDirection;

	public enum StairWell {
		NONE, CENTER, NORTHWEST, NORTHEAST, SOUTHWEST, SOUTHEAST, NORTH, SOUTH, WEST, EAST
	}

	public enum StairFacing {
		NORTH, SOUTH, WEST, EAST
	}

	int cornerLotStyle;

	protected RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
		return contentsNothing;
	}

	protected BuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		style = LotStyle.STRUCTURE;

		DataContext context = platmap.context;

		neighborsHaveIdenticalHeights = chunkOdds.playOdds(context.oddsOfIdenticalBuildingHeights);
		neighborsHaveSimilarHeightsOdds = context.oddsOfSimilarBuildingHeights;
		neighborsHaveSimilarRoundedOdds = context.oddsOfSimilarBuildingRounding;
		aboveFloorHeight = DataContext.FloorHeight;
		basementFloorHeight = DataContext.FloorHeight;
		height = 1 + chunkOdds.getRandomInt(context.maximumFloorsAbove);
		depth = 0;

		stairStyle = pickStairStyle();
		stairDirection = pickStairDirection();
		needStairsDown = true;
		needStairsUp = true;

		cornerLotStyle = cornerBlocks.pickCornerStyle(chunkOdds);

		if (platmap.generator.getSettings().includeBasements)
			depth = 1 + chunkOdds.getRandomInt(context.maximumFloorsBelow);
		maxDepth = platmap.generator.shapeProvider.getMaxBasementFloors(platmap.generator, chunkX, chunkZ,
				basementFloorHeight);
		depth = Math.min(depth, maxDepth);
	}

	/** The basement floors the ground here can hold — unlimited, except on an End island (see {@code ShapeProvider_TheEnd}). */
	private final int maxDepth;

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof BuildingLot) {
			BuildingLot relativebuilding = (BuildingLot) relative;

			neighborsHaveIdenticalHeights = relativebuilding.neighborsHaveIdenticalHeights;
			if (neighborsHaveIdenticalHeights || chunkOdds.playOdds(neighborsHaveSimilarHeightsOdds)) {
				height = relativebuilding.height;
				depth = Math.min(relativebuilding.depth, maxDepth);
			}

			// do we need stairs?
			relativebuilding.needStairsDown = relativebuilding.depth > depth;
			relativebuilding.needStairsUp = relativebuilding.height > height;

			// round style?
			cornerLotStyle = relativebuilding.cornerLotStyle;
		}
		return result;
	}

	@Override
	public boolean isValidStrataY(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		return blockY < generator.streetLevel - basementFloorHeight * depth;
	}

	@Override
	protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
		return blockY >= 0 && blockY < generator.streetLevel - basementFloorHeight * depth - 2 - 16;
	}

	private StairFacing pickStairDirection() {
		return StairFacing.values()[chunkOdds.getRandomInt(StairFacing.values().length)];
	}

	private StairStyle pickStairStyle() {
		return StairStyle.values()[chunkOdds.getRandomInt(StairStyle.values().length)];
	}

	protected SurroundingFloors getNeighboringFloorCounts(PlatMap platmap, int platX, int platZ) {
		SurroundingFloors neighborBuildings = new SurroundingFloors();

		// get a list of qualified neighbors
		PlatLot[][] neighborChunks = getNeighborPlatLots(platmap, platX, platZ, true);
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				// same guard as getNeighboringBasementCounts — a key-collision can slip a non-building
				// (e.g. RoadLot) through the connected-neighbour filter, so never cast blindly
				if (neighborChunks[x][z] instanceof BuildingLot building) {
					neighborBuildings.floors[x][z] = building.height;
				} else {
					neighborBuildings.floors[x][z] = 0;
				}
			}
		}
		neighborBuildings.update();

		return neighborBuildings;
	}

	protected SurroundingFloors getNeighboringBasementCounts(PlatMap platmap, int platX, int platZ) {
		SurroundingFloors neighborBuildings = new SurroundingFloors();

		// get a list of qualified neighbors
		PlatLot[][] neighborChunks = getNeighborPlatLots(platmap, platX, platZ, true);
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				// Only another building contributes a basement to line up with. The neighbour filter is
				// key-based (isConnected compares connectedkey), and a road/park can collide with a
				// building's per-chunk key (building key worldSeed+(x<<32^z) vs the roads' fixed
				// worldSeed+101 coincide at chunk 0,101), so a RoadLot can slip through — guard the cast.
				if (neighborChunks[x][z] instanceof BuildingLot building) {
					neighborBuildings.floors[x][z] = building.depth;
				} else {
					neighborBuildings.floors[x][z] = 0;
				}
			}
		}
		neighborBuildings.update();

		return neighborBuildings;
	}

	static class StairAt {
		int X = 0;
		int Z = 0;

		private static final int stairWidth = 4;
		private static final int centerX = 8;
		private static final int centerZ = 8;

		StairAt(RealBlocks chunk, int stairLength, StairWell where) {
			switch (where) {
			case NORTHWEST:
				X = centerX - stairLength;
				Z = centerZ - stairWidth;
				break;
			case NORTH:
				X = centerX - stairLength / 2;
				Z = centerZ - stairWidth;
				break;
			case NORTHEAST:
				X = centerX;
				Z = centerZ - stairWidth;
				break;
			case EAST:
				X = centerX;
				Z = centerZ - stairWidth / 2;
				break;
			case SOUTHEAST:
				X = centerX;
				Z = centerZ;
				break;
			case SOUTH:
				X = centerX - stairLength / 2;
				Z = centerZ;
				break;
			case SOUTHWEST:
				X = centerX - stairLength;
				Z = centerZ;
				break;
			case WEST:
				X = centerX - stairLength;
				Z = centerZ - stairWidth / 2;
				break;
			case CENTER:
			case NONE:
				X = centerX - stairLength / 2;
				Z = centerZ - stairWidth / 2;
				break;
			}
		}
	}

	// ---- the stairwell claim mask -------------------------------------------------------------
	// You don't move furniture in until the stairs are built (owner's framing). Every furnisher
	// used to INFER where the stairs were — geometric guesses, emptiness probes — each wrong
	// differently, which is why fixing one clip caused the next. Instead the stairwell CLAIMS its
	// cells (footprint plus a one-cell approach ring, which is air and thus invisible to any
	// emptiness probe), computed from the same StairAt math drawStairs uses, and everything that
	// places furniture asks first.

	private final boolean[] stairClaim = new boolean[256];
	// 7.4 (GitHub issue #11): the cells nothing that blocks may stand in — the stairwells and a door's way through —
	// as against the claim above, which also holds rooms already placed. Furniture asks it through
	// Furniture.keepingClear, so a lot's own placers and the shared furnishers keep the same cells free.
	private final boolean[] keepOut = new boolean[256];
	// the last flight drawn, which arrives on the floor above it: the top floor has no flight of its own, and the
	// ground floor's flight is not as long as the next one's, so the cell you step off on was nobody's
	private int flightLength;
	private StairWell flightWhere = StairWell.NONE;

	/**
	 * Claim this floor's stairwell (the flight up from it, {@code stairLength} = the height drawStairs is given) and,
	 * when {@code arriving}, the top of the flight that comes up from the floor below. 7.4: the claim used to be made
	 * with the floor's height less one while the stairs were drawn with the full height, which put it a cell off for
	 * every stairwell measured from the west or north: the cell at the head of the stairs was a bookcase's.
	 */
	protected void claimStairs(RealBlocks chunk, int stairLength, StairWell where, boolean arriving) {
		claimStairs(chunk, stairLength, where);
		if (arriving && flightWhere != StairWell.NONE)
			claimFlight(chunk, flightLength, flightWhere);
	}

	protected void claimStairs(RealBlocks chunk, int stairLength, StairWell where) {
		java.util.Arrays.fill(stairClaim, false);
		java.util.Arrays.fill(keepOut, false);
		if (where == StairWell.NONE)
			return;
		claimFlight(chunk, stairLength, where);
	}

	private void claimFlight(RealBlocks chunk, int stairLength, StairWell where) {
		StairAt at = new StairAt(chunk, wellLength(stairLength), where);
		// The REAL footprint, measured from the drawing code: nothing ever places beyond
		// at.X+3 / at.Z+4 — tall floors switchback within it. Claiming stairLength (= floor
		// height) swallowed entire double-height lobbies: the empty School ground floor, while
		// its 4-tall upper floors furnished fine (seed 2720459862006157221, block 90 69 -107).
		for (int x = at.X - 1; x <= at.X + 4; x++)
			for (int z = at.Z - 1; z <= at.Z + 5; z++)
				if (x >= 0 && x < 16 && z >= 0 && z < 16)
					stairClaim[x * 16 + z] = keepOut[x * 16 + z] = true;
	}

	/**
	 * 8.2: this lot's flights are the kind that turn back on a landing, entered and left at the same end, whatever
	 * was rolled (the roll is still made: no draw is added or lost). A studio floor has its lobby at that end.
	 */
	protected final void oneSidedStairs() {
		stairStyle = StairStyle.LANDING;
	}

	/**
	 * 8.2: as {@link #oneSidedStairs}, on floors of any height: the same four by four well, the flight going round in it
	 * (see {@link #drawWinder}) where a floor is not four high. A straight flight of six or eight runs out through both
	 * ends of a floor's middle, and no home, lobby or office can be planned round it (building kinds from data, whose
	 * ground floors are tall).
	 */
	protected final void windingStairs() {
		oneSidedStairs();
		winding = true;
	}

	private boolean winding;

	/** How long a flight's well is: a winding one stands in four cells whatever it climbs. */
	private int wellLength(int floorHeight) {
		return winding ? 4 : floorHeight;
	}

	/** What each turn round a winding well climbs, of a flight {@code floorHeight} high: four, five or six at a time. */
	private static int[] turns(int floorHeight) {
		int many = Math.max(1, (floorHeight + 5) / 6), left = floorHeight;
		int[] turns = new int[many];
		for (int i = 0; i < many; i++) {
			turns[i] = left / (many - i);
			left -= turns[i];
		}
		return turns;
	}

	/**
	 * A flight round and round its well, in at the mouth and out over it: up one side, across the back, down the
	 * other. A turn of four has a landing across the back, one of five a step in half of it, one of six two steps
	 * there. Seven is a step before the mouth and a turn of six. Where it goes round more than once a pane of glass
	 * over the mouth keeps one from walking off it half way up.
	 */
	private void drawWinder(CityWorldGenerator generator, RealBlocks chunk, StairAt at, int y1, int floorHeight,
			Material stairMaterial, Material platformMaterial) {
		// the side the flight starts on, as the four-high ones do: the floor above has its own flight's foot there
		int from = stairDirection == StairFacing.NORTH || stairDirection == StairFacing.EAST ? 1 : 2, to = 3 - from;
		BlockFace in = switch (stairDirection) {
		case NORTH -> BlockFace.SOUTH;
		case SOUTH -> BlockFace.NORTH;
		case WEST -> BlockFace.EAST;
		case EAST -> BlockFace.WEST;
		};
		boolean alongX = stairDirection == StairFacing.NORTH || stairDirection == StairFacing.SOUTH;
		BlockFace across = alongX ? to > from ? BlockFace.EAST : BlockFace.WEST : to > from ? BlockFace.SOUTH : BlockFace.NORTH;
		int y = y1, left = floorHeight;
		if (floorHeight == 7) {
			winderStep(chunk, at, from, 0, y, stairMaterial, in);
			winderBlock(chunk, at, from, -1, y, platformMaterial);
			y++;
			left--;
		}
		for (int climb : turns(left)) {
			int h = y;
			winderStep(chunk, at, from, -1, h++, stairMaterial, in);
			winderStep(chunk, at, from, -2, h++, stairMaterial, in);
			if (climb >= 6)
				winderStep(chunk, at, from, -3, h++, stairMaterial, in);
			else
				winderBlock(chunk, at, from, -3, h - 1, platformMaterial);
			if (climb >= 5)
				winderStep(chunk, at, to, -3, h++, stairMaterial, across);
			else
				winderBlock(chunk, at, to, -3, h - 1, platformMaterial);
			winderStep(chunk, at, to, -2, h++, stairMaterial, in.getOppositeFace());
			winderStep(chunk, at, to, -1, h++, stairMaterial, in.getOppositeFace());
			y += climb;
		}
		if (floorHeight > 7)
			for (int a = 1; a <= 2; a++) {
				int[] c = winderCell(at, a, 0);
				for (int gy = y1 + 3; gy < y1 + floorHeight - 1; gy++)
					if (c[0] >= 0 && c[0] < 16 && c[1] >= 0 && c[1] < 16 && chunk.isEmpty(c[0], gy, c[1]))
						chunk.setBlock(c[0], gy, c[1], Material.GLASS);
			}
	}

	/** A cell of the well by where it lies from its mouth: {@code a} across it, {@code b} out from it (FlatPlan's way). */
	private int[] winderCell(StairAt at, int a, int b) {
		return switch (stairDirection) {
		case NORTH -> new int[] { at.X + a, at.Z - 1 - b };
		case SOUTH -> new int[] { at.X + a, at.Z + 4 + b };
		case WEST -> new int[] { at.X - 1 - b, at.Z + a };
		case EAST -> new int[] { at.X + 4 + b, at.Z + a };
		};
	}

	private void winderStep(RealBlocks chunk, StairAt at, int a, int b, int y, Material material, BlockFace up) {
		int[] c = winderCell(at, a, b);
		if (c[0] >= 0 && c[0] < 16 && c[1] >= 0 && c[1] < 16)
			chunk.setBlock(c[0], y, c[1], material, up);
	}

	private void winderBlock(RealBlocks chunk, StairAt at, int a, int b, int y, Material material) {
		int[] c = winderCell(at, a, b);
		if (c[0] >= 0 && c[0] < 16 && c[1] >= 0 && c[1] < 16)
			chunk.setBlock(c[0], y, c[1], material);
	}

	/**
	 * Where a one-ended stairwell stands on a floor and which way its mouth faces: {corner x, corner z, 0 north / 1
	 * south / 2 west / 3 east}, the four by four cells from that corner. Null when the flight up from this floor
	 * ({@code floorHeight}) or, when {@code arriving}, the one that came up from the floor below is not of that
	 * kind (only a flight four high turns on a landing: a taller one runs straight and uses both its ends, unless this
	 * lot's are {@link #windingStairs}).
	 */
	protected final int[] stairMouth(RealBlocks chunk, int floorHeight, StairWell where, boolean arriving) {
		if (where == StairWell.NONE || stairStyle != StairStyle.LANDING || floorHeight != 4 && !winding)
			return null;
		if (arriving && flightWhere != StairWell.NONE && (flightLength != 4 && !winding || flightWhere != where))
			return null;
		StairAt at = new StairAt(chunk, wellLength(floorHeight), where);
		return new int[] { at.X, at.Z, stairDirection.ordinal() };
	}

	/**
	 * Marks the cells of this floor's flights themselves, without the ring round them (8.2, for a planned floor:
	 * no door opens onto a flight). The same flights {@link #claimStairs} claims.
	 */
	protected final void stairCore(RealBlocks chunk, int stairLength, StairWell where, boolean arriving,
			boolean[] into) {
		for (int pass = 0; pass < 2; pass++) {
			StairWell well = pass == 0 ? where : arriving ? flightWhere : StairWell.NONE;
			if (well == StairWell.NONE)
				continue;
			StairAt at = new StairAt(chunk, wellLength(pass == 0 ? stairLength : flightLength), well);
			for (int x = at.X; x <= at.X + 3; x++)
				for (int z = at.Z; z <= at.Z + 4; z++)
					if (x >= 0 && x < 16 && z >= 0 && z < 16)
						into[x * 16 + z] = true;
		}
	}

	/** Whether this cell is claimed: a stairwell (footprint plus the approach ring), a doorway, or a room placed. */
	protected final boolean isStairClaimed(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16 && (stairClaim[x * 16 + z] || keepOut[x * 16 + z]);
	}

	/** Whether this cell must be left free to walk through: a stairwell or a doorway (rooms are not in it). */
	public final boolean isKeptClear(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16 && keepOut[x * 16 + z];
	}

	/**
	 * Every door already standing at {@code y} keeps its way through clear (7.4): a lot's own doors are kept as they
	 * are drawn, and this catches the rest (a building kind's hall, a room's own closet door).
	 */
	protected final void keepDoorsClear(RealBlocks chunk, int y) {
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				var state = chunk.getActualBlock(x, y, z).getBlockData();
				if (state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
						&& state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
					keepDoorwayClear(x, z, state.getValue(
							net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
							.getAxis() == net.minecraft.core.Direction.Axis.X);
			}
	}

	/** One cell nothing may stand in (8.2: the way through a planned flat). */
	protected final void keepCellClear(int x, int z) {
		if (x >= 0 && x < 16 && z >= 0 && z < 16)
			keepOut[x * 16 + z] = true;
	}

	/** A doorway's way through: the door's own cell and the cell each side of it, across its wall (7.4). */
	protected final void keepDoorwayClear(int x, int z, boolean wallRunsNorthSouth) {
		for (int d = -1; d <= 1; d++) {
			int cx = wallRunsNorthSouth ? x + d : x, cz = wallRunsNorthSouth ? z : z + d;
			if (cx >= 0 && cx < 16 && cz >= 0 && cz < 16)
				keepOut[cx * 16 + cz] = true;
		}
	}

	/**
	 * Keep every cell of a floor that is out of doors free of rooms and furniture (7.4): a cell with no ceiling over it
	 * (at {@code floorAt + floorHeight}, the next floor's floor or the roof), and a cell from which a walk along the
	 * floor, any of the four ways, comes out from under the ceiling before it meets a wall. The second is a ledge the
	 * floor above juts out over (the owner's 1.21.1 look, 2026-12-07: a shop's counter and racks stood outside its wall,
	 * under the outset floor above). Read once a floor over the chunk and four cells round it; a walk that reaches the
	 * edge of that is taken as indoors. A floor with almost nothing over it is left alone: its ceiling is not where it
	 * was looked for.
	 */
	protected final void claimOpenSky(RealBlocks chunk, int floorAt, int floorHeight) {
		final int m = 4, w = 16 + 2 * m;
		int ceiling = floorAt + floorHeight, open = 0;
		boolean[] roofed = new boolean[w * w], walled = new boolean[w * w];
		for (int i = 0; i < w; i++)
			for (int j = 0; j < w; j++) {
				int x = i - m, z = j - m;
				roofed[i * w + j] = !chunk.isEmpty(x, ceiling, z);
				walled[i * w + j] = !chunk.isEmpty(x, floorAt, z) || !chunk.isEmpty(x, floorAt + 1, z);
				if (x >= 0 && x < 16 && z >= 0 && z < 16 && !roofed[i * w + j])
					open++;
			}
		if (open > 200)
			return;
		int[][] ways = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				int here = (x + m) * w + z + m;
				boolean outside = !roofed[here];
				if (!outside && !walled[here])
					for (int[] way : ways) {
						int i = x + m, j = z + m;
						while (true) {
							i += way[0];
							j += way[1];
							if (i < 0 || j < 0 || i >= w || j >= w || walled[i * w + j])
								break;
							if (!roofed[i * w + j]) {
								outside = true;
								break;
							}
						}
						if (outside)
							break;
					}
				if (outside)
					stairClaim[x * 16 + z] = keepOut[x * 16 + z] = true;
			}
	}

	/** Claim a placed room's footprint too (owner's cascade: each pass claims what it uses plus
	 *  access, and smaller passes fill what remains). Shares the stair mask — one claim grid. */
	protected final void claimRect(int x1, int z1, int x2, int z2) {
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++)
				if (x >= 0 && x < 16 && z >= 0 && z < 16)
					stairClaim[x * 16 + z] = true;
	}

	StairWell getStairWellLocation(boolean allowRounded, Surroundings heights) {
		if (heights.toNorth() && heights.toWest() && !heights.toSouth() && !heights.toEast())
			return StairWell.NORTHWEST;
		else if (heights.toNorth() && heights.toEast() && !heights.toSouth() && !heights.toWest())
			return StairWell.NORTHEAST;
		else if (heights.toSouth() && heights.toWest() && !heights.toNorth() && !heights.toEast())
			return StairWell.SOUTHWEST;
		else if (heights.toSouth() && heights.toEast() && !heights.toNorth() && !heights.toWest())
			return StairWell.SOUTHEAST;
		else if (heights.toNorth() && heights.toWest() && heights.toEast() && !heights.toSouth())
			return StairWell.NORTH;
		else if (heights.toSouth() && heights.toWest() && heights.toEast() && !heights.toNorth())
			return StairWell.SOUTH;
		else if (heights.toWest() && heights.toNorth() && heights.toSouth() && !heights.toEast())
			return StairWell.WEST;
		else if (heights.toEast() && heights.toNorth() && heights.toSouth() && !heights.toWest())
			return StairWell.EAST;
		else
			return StairWell.CENTER;
	}

	protected void drawStairs(CityWorldGenerator generator, RealBlocks chunk, int y1, int floorHeight, StairWell where,
			Material stairMaterial, Material platformMaterial) {
		flightLength = floorHeight; // arrives on the floor above (claimStairs ... arriving)
		flightWhere = where;
		StairAt at = new StairAt(chunk, wellLength(floorHeight), where);
		if (winding && floorHeight != 4) {
			drawWinder(generator, chunk, at, y1, floorHeight, stairMaterial, platformMaterial);
			return;
		}
		switch (stairStyle) {
		case CROSSED:
			if (floorHeight == 4) {
				switch (stairDirection) {
				case NORTH:
				case SOUTH:
					chunk.setBlock(at.X + 1, y1, at.Z + 3, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 1, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 1, y1 + 3, at.Z, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1, at.Z, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 2, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 2, y1 + 3, at.Z + 3, stairMaterial, BlockFace.SOUTH);
					break;
				case WEST:
				case EAST:
					chunk.setBlock(at.X + 3, y1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X, y1 + 3, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X, y1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 3, y1 + 3, at.Z + 2, stairMaterial, BlockFace.EAST);
					break;
				}

				return;
			}
			break;
		case LANDING:
			if (floorHeight == 4) {
				switch (stairDirection) {
				case NORTH:
					chunk.setBlock(at.X + 1, y1, at.Z, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 1, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 1, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 3, at.Z, stairMaterial, BlockFace.NORTH);
					break;
				case SOUTH:
					chunk.setBlock(at.X + 2, y1, at.Z + 3, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 2, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 2, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 3, at.Z + 3, stairMaterial, BlockFace.SOUTH);
					break;
				case WEST:
					chunk.setBlock(at.X, y1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X, y1 + 3, at.Z + 1, stairMaterial, BlockFace.WEST);
					break;
				case EAST:
					chunk.setBlock(at.X + 3, y1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 3, y1 + 3, at.Z + 2, stairMaterial, BlockFace.EAST);
					break;
				}

				return;
			}
			break;
		case CORNER:
			if (floorHeight == 4) {
				switch (stairDirection) {
				case NORTH:
					chunk.setBlock(at.X + 3, y1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 2, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 3, at.Z + 3, stairMaterial, BlockFace.SOUTH);
					break;
				case SOUTH:
					chunk.setBlock(at.X, y1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 1, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 3, at.Z, stairMaterial, BlockFace.NORTH);
					break;
				case WEST:
					chunk.setBlock(at.X + 1, y1, at.Z, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 1, stairMaterial, BlockFace.SOUTH);
					chunk.setBlock(at.X + 1, y1 + 1, at.Z + 2, platformMaterial);
					chunk.setBlock(at.X + 2, y1 + 2, at.Z + 2, stairMaterial, BlockFace.EAST);
					chunk.setBlock(at.X + 3, y1 + 3, at.Z + 2, stairMaterial, BlockFace.EAST);
					break;
				case EAST:
					chunk.setBlock(at.X + 2, y1, at.Z + 3, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 2, stairMaterial, BlockFace.NORTH);
					chunk.setBlock(at.X + 2, y1 + 1, at.Z + 1, platformMaterial);
					chunk.setBlock(at.X + 1, y1 + 2, at.Z + 1, stairMaterial, BlockFace.WEST);
					chunk.setBlock(at.X, y1 + 3, at.Z + 1, stairMaterial, BlockFace.WEST);
					break;
				}

				return;
			}
			break;
		case STUDIO_A:
			// fall through to the next generator, the one who can deal with variable
			// heights
			break;
		}

		// Studio_A
		int y2 = y1 + floorHeight - 1;
		switch (stairDirection) {
		case NORTH:
			for (int i = 0; i < floorHeight; i++) {
				emptyBlock(generator, chunk, at.X + 1, y2, at.Z + i);
				emptyBlock(generator, chunk, at.X + 2, y2, at.Z + i);
				chunk.setBlock(at.X + 1, y1 + i, at.Z + i, stairMaterial, BlockFace.SOUTH);
				chunk.setBlock(at.X + 2, y1 + i, at.Z + i, stairMaterial, BlockFace.SOUTH);
			}
			break;
		case SOUTH:
			for (int i = 0; i < floorHeight; i++) {
				emptyBlock(generator, chunk, at.X + 1, y2, at.Z + i);
				emptyBlock(generator, chunk, at.X + 2, y2, at.Z + i);
				chunk.setBlock(at.X + 1, y1 + i, at.Z + floorHeight - i - 1, stairMaterial, BlockFace.NORTH);
				chunk.setBlock(at.X + 2, y1 + i, at.Z + floorHeight - i - 1, stairMaterial, BlockFace.NORTH);
			}
			break;
		case WEST:
			for (int i = 0; i < floorHeight; i++) {
				emptyBlock(generator, chunk, at.X + i, y2, at.Z + 1);
				emptyBlock(generator, chunk, at.X + i, y2, at.Z + 2);
				chunk.setBlock(at.X + i, y1 + i, at.Z + 1, stairMaterial, BlockFace.EAST);
				chunk.setBlock(at.X + i, y1 + i, at.Z + 2, stairMaterial, BlockFace.EAST);
			}
			break;
		case EAST:
			for (int i = 0; i < floorHeight; i++) {
				emptyBlock(generator, chunk, at.X + i, y2, at.Z + 1);
				emptyBlock(generator, chunk, at.X + i, y2, at.Z + 2);
				chunk.setBlock(at.X + floorHeight - i - 1, y1 + i, at.Z + 1, stairMaterial, BlockFace.WEST);
				chunk.setBlock(at.X + floorHeight - i - 1, y1 + i, at.Z + 2, stairMaterial, BlockFace.WEST);
			}
			break;
		}
	}

	private void emptyBlock(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z) {
		chunk.airoutBlock(generator, x, y, z);
	}

	private void emptyBlocks(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y1, int y2, int z1,
			int z2) {
		for (int y = y1; y < y2; y++) {
			chunk.airoutBlocks(generator, x1, x2, y, y + 1, z1, z2);
		}
	}

	protected void drawStairsWalls(CityWorldGenerator generator, RealBlocks chunk, int y1, int floorHeight,
			StairWell where, Material wallMaterial, boolean isTopFloor, boolean isBottomFloor) {
		StairAt at = new StairAt(chunk, wellLength(floorHeight), where);
		int y2 = y1 + floorHeight - 1;
		int yClear = y2 + (isTopFloor ? 0 : 1);
		switch (stairStyle) {
		case CROSSED:
			if (floorHeight == 4) {
				switch (stairDirection) {
				case NORTH:
				case SOUTH:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, yClear, at.Z, at.Z + 4);
					chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z, at.Z + 4, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X + 2, y1 - 1, at.Z, Material.BIRCH_TRAPDOOR, BlockFace.SOUTH, Half.TOP);
						chunk.setBlock(at.X + 1, y1 - 1, at.Z + 3, Material.BIRCH_TRAPDOOR, BlockFace.NORTH, Half.TOP);
						chunk.setBlocks(at.X + 2, y1, y2, at.Z, wallMaterial);
						chunk.setBlocks(at.X + 1, y1, y2, at.Z + 3, wallMaterial);
					}
					break;
				case WEST:
				case EAST:
					emptyBlocks(generator, chunk, at.X, at.X + 4, y1, yClear, at.Z + 1, at.Z + 3);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z, at.Z + 1, wallMaterial);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X, y1 - 1, at.Z + 2, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
						chunk.setBlock(at.X + 3, y1 - 1, at.Z + 1, Material.BIRCH_TRAPDOOR, BlockFace.WEST, Half.TOP);
						chunk.setBlocks(at.X, y1, y2, at.Z + 2, wallMaterial);
						chunk.setBlocks(at.X + 3, y1, y2, at.Z + 1, wallMaterial);
					}
					break;
				}

				return;
			}
			break;
		case LANDING:
			if (floorHeight == 4 || winding) {
				switch (stairDirection) {
				case NORTH:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, yClear, at.Z, at.Z + 3);
					chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X + 1, y1 - 1, at.Z, Material.BIRCH_TRAPDOOR, BlockFace.SOUTH, Half.TOP);
						chunk.setBlocks(at.X + 1, y1, y2, at.Z, wallMaterial);
					}
					break;
				case SOUTH:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, yClear, at.Z + 1, at.Z + 4);
					chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z, at.Z + 1, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X + 2, y1 - 1, at.Z + 3, Material.BIRCH_TRAPDOOR, BlockFace.NORTH, Half.TOP);
						chunk.setBlocks(at.X + 2, y1, y2, at.Z + 3, wallMaterial);
					}
					break;
				case WEST:
					emptyBlocks(generator, chunk, at.X, at.X + 3, y1, yClear, at.Z + 1, at.Z + 3);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z, at.Z + 1, wallMaterial);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X, y1 - 1, at.Z + 2, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
						chunk.setBlocks(at.X, y1, y2, at.Z + 2, wallMaterial);
					}
					break;
				case EAST:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 4, y1, yClear, at.Z + 1, at.Z + 3);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z, at.Z + 1, wallMaterial);
					chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
					chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
					if (isTopFloor) {
						chunk.setBlock(at.X + 3, y1 - 1, at.Z + 1, Material.BIRCH_TRAPDOOR, BlockFace.WEST, Half.TOP);
						chunk.setBlocks(at.X + 3, y1, y2, at.Z + 1, wallMaterial);
					}
					break;
				}

				return;
			}
			break;
		case CORNER:
			if (floorHeight == 4) {
				chunk.setBlocks(at.X, at.X + 4, y1, y2, at.Z, at.Z + 4, wallMaterial);
				switch (stairDirection) {
				case NORTH:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 4, y1, yClear, at.Z + 1, at.Z + 2);
					emptyBlocks(generator, chunk, at.X + 1, at.X + 2, y1, yClear, at.Z + 2, at.Z + 4);
					if (isTopFloor) {
						chunk.setBlock(at.X + 3, y1 - 1, at.Z + 1, Material.BIRCH_TRAPDOOR, BlockFace.WEST, Half.TOP);
						chunk.setBlocks(at.X + 3, y1, y2, at.Z + 1, wallMaterial);
					}
					break;
				case SOUTH:
					emptyBlocks(generator, chunk, at.X, at.X + 3, y1, yClear, at.Z + 2, at.Z + 3);
					emptyBlocks(generator, chunk, at.X + 2, at.X + 3, y1, yClear, at.Z, at.Z + 2);
					if (isTopFloor) {
						chunk.setBlock(at.X, y1 - 1, at.Z + 2, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
						chunk.setBlocks(at.X, y1, y2, at.Z + 2, wallMaterial);
					}
					break;
				case WEST:
					emptyBlocks(generator, chunk, at.X + 1, at.X + 2, y1, yClear, at.Z, at.Z + 3);
					emptyBlocks(generator, chunk, at.X + 2, at.X + 4, y1, yClear, at.Z + 2, at.Z + 3);
					if (isTopFloor) {
						chunk.setBlock(at.X + 1, y1 - 1, at.Z, Material.BIRCH_TRAPDOOR, BlockFace.SOUTH, Half.TOP);
						chunk.setBlocks(at.X + 1, y1, y2, at.Z, wallMaterial);
					}
					break;
				case EAST:
					emptyBlocks(generator, chunk, at.X, at.X + 3, y1, yClear, at.Z + 1, at.Z + 2);
					emptyBlocks(generator, chunk, at.X + 2, at.X + 3, y1, yClear, at.Z + 2, at.Z + 4);
					if (isTopFloor) {
						chunk.setBlock(at.X + 2, y1 - 1, at.Z + 3, Material.BIRCH_TRAPDOOR, BlockFace.NORTH, Half.TOP);
						chunk.setBlocks(at.X + 2, y1, y2, at.Z + 3, wallMaterial);
					}
					break;
				}
				return;
			}
			break;
		case STUDIO_A:
			// fall through to the next generator, the one who can deal with variable
			// heights
			break;
		}

		// Studio_A
		switch (stairDirection) {
		case NORTH:
			emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, y2, at.Z, at.Z + 1);
			emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, y2, at.Z + floorHeight - 1, at.Z + floorHeight);
			chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z, at.Z + floorHeight, wallMaterial);
			chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z, at.Z + floorHeight, wallMaterial);
			if (isTopFloor) {
				chunk.setBlock(at.X + 1, y1 - 1, at.Z, Material.BIRCH_TRAPDOOR, BlockFace.SOUTH, Half.TOP);
				chunk.setBlock(at.X + 2, y1 - 1, at.Z, Material.BIRCH_TRAPDOOR, BlockFace.SOUTH, Half.TOP);
				chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z, at.Z + 1, wallMaterial);
			}
			if (isBottomFloor) {
				chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z + floorHeight - 1, at.Z + floorHeight, wallMaterial);
			}
			break;
		case SOUTH:
			emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, y2, at.Z, at.Z + 1);
			emptyBlocks(generator, chunk, at.X + 1, at.X + 3, y1, y2, at.Z + floorHeight - 1, at.Z + floorHeight);
			chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z, at.Z + floorHeight, wallMaterial);
			chunk.setBlocks(at.X + 3, at.X + 4, y1, y2, at.Z, at.Z + floorHeight, wallMaterial);
			if (isTopFloor) {
				chunk.setBlock(at.X + 1, y1 - 1, at.Z + floorHeight - 1, Material.BIRCH_TRAPDOOR, BlockFace.NORTH,
						Half.TOP);
				chunk.setBlock(at.X + 2, y1 - 1, at.Z + floorHeight - 1, Material.BIRCH_TRAPDOOR, BlockFace.NORTH,
						Half.TOP);
				chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z + floorHeight - 1, at.Z + floorHeight, wallMaterial);
			}
			if (isBottomFloor) {
				chunk.setBlocks(at.X + 1, at.X + 3, y1, y2, at.Z, at.Z + 1, wallMaterial);
			}
			break;
		case WEST:
			emptyBlocks(generator, chunk, at.X, at.X + 1, y1, y2, at.Z + 1, at.Z + 3);
			emptyBlocks(generator, chunk, at.X + floorHeight - 1, at.X + floorHeight, y1, y2, at.Z + 1, at.Z + 3);
			chunk.setBlocks(at.X, at.X + floorHeight, y1, y2, at.Z, at.Z + 1, wallMaterial);
			chunk.setBlocks(at.X, at.X + floorHeight, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
			if (isTopFloor) {
				chunk.setBlock(at.X, y1 - 1, at.Z + 1, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
				chunk.setBlock(at.X, y1 - 1, at.Z + 2, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
				chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
			}
			if (isBottomFloor) {
				chunk.setBlocks(at.X + floorHeight - 1, at.X + floorHeight, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
			}
			break;
		case EAST:
			emptyBlocks(generator, chunk, at.X, at.X + 1, y1, y2, at.Z + 1, at.Z + 3);
			emptyBlocks(generator, chunk, at.X + floorHeight - 1, at.X + floorHeight, y1, y2, at.Z + 1, at.Z + 3);
			chunk.setBlocks(at.X, at.X + floorHeight, y1, y2, at.Z, at.Z + 1, wallMaterial);
			chunk.setBlocks(at.X, at.X + floorHeight, y1, y2, at.Z + 3, at.Z + 4, wallMaterial);
			if (isTopFloor) {
				chunk.setBlock(at.X + floorHeight - 1, y1 - 1, at.Z + 1, Material.BIRCH_TRAPDOOR, BlockFace.WEST,
						Half.TOP);
				chunk.setBlock(at.X + floorHeight - 1, y1 - 1, at.Z + 2, Material.BIRCH_TRAPDOOR, BlockFace.WEST,
						Half.TOP);
				chunk.setBlocks(at.X + floorHeight - 1, at.X + floorHeight, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
			}
			if (isBottomFloor) {
				chunk.setBlocks(at.X, at.X + 1, y1, y2, at.Z + 1, at.Z + 3, wallMaterial);
			}
			break;
		}
	}

	void drawOtherPillars(RealBlocks chunk, int y1, int floorHeight, StairWell where, Material wallMaterial) {
		int y2 = y1 + floorHeight - 1;
		if (where != StairWell.SOUTHWEST)
			chunk.setBlocks(3, 5, y1, y2, 3, 5, wallMaterial);
		if (where != StairWell.SOUTHEAST)
			chunk.setBlocks(3, 5, y1, y2, 11, 13, wallMaterial);
		if (where != StairWell.NORTHWEST)
			chunk.setBlocks(11, 13, y1, y2, 3, 5, wallMaterial);
		if (where != StairWell.NORTHEAST)
			chunk.setBlocks(11, 13, y1, y2, 11, 13, wallMaterial);
	}

	boolean willBeRounded(boolean allowRounded, Surroundings heights) {
		// rounded and square inset and there are exactly two neighbors?
		if (allowRounded) {// && rounded) {

			// do the sides
			if (heights.toSouth()) {
				if (heights.toWest()) {
					return true;
				} else return heights.toEast();
			} else if (heights.toNorth()) {
				if (heights.toWest()) {
					return true;
				} else return heights.toEast();
			}
		}
		return false;
	}

	protected void drawWallParts(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, int insetNS, int insetWE, int floor, boolean allowRounded, boolean outsetEffect, boolean onRoof,
			Material wallMaterial, Surroundings heights) {
		// precalculate
		int y2 = y1 + height;
		boolean stillNeedWalls = true;
		int inset = Math.max(insetNS, insetWE);

		// rounded and square inset and there are exactly two neighbors?
		if (allowRounded) {// && rounded) {

			// do the sides
			if (heights.toSouth()) {
				if (heights.toWest()) {
					drawCornerLotSouthWest(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, wallMaterial,
							!heights.toSouthWest(), false, outsetEffect, onRoof);
					stillNeedWalls = false;
				} else if (heights.toEast()) {
					drawCornerLotSouthEast(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, wallMaterial,
							!heights.toSouthEast(), false, outsetEffect, onRoof);
					stillNeedWalls = false;
				}
			} else if (heights.toNorth()) {
				if (heights.toWest()) {
					drawCornerLotNorthWest(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, wallMaterial,
							!heights.toNorthWest(), false, outsetEffect, onRoof);
					stillNeedWalls = false;
				} else if (heights.toEast()) {
					drawCornerLotNorthEast(byteChunk, cornerLotStyle, inset, y1, y2, wallMaterial, wallMaterial,
							!heights.toNorthEast(), false, outsetEffect, onRoof);
					stillNeedWalls = false;
				}
			}
		}

		// outset stuff
		Material outsetMaterial = wallMaterial;
		if (outsetMaterial.hasGravity())
			outsetMaterial = Material.SMOOTH_STONE;

		// still need to do something?
		if (stillNeedWalls) {

			// corner columns
			if (!heights.toNorthWest()) {
				if (heights.toNorth() || heights.toWest()) {
					if (heights.toNorth() && heights.toWest()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, insetNS, wallMaterial, BlockFace.NORTH,
								BlockFace.WEST);
					} else if (heights.toNorth()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, insetNS, wallMaterial, BlockFace.NORTH,
								BlockFace.SOUTH);
					} else if (heights.toWest()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, insetNS, wallMaterial, BlockFace.EAST,
								BlockFace.WEST);
					}
					if (outsetEffect) {
						drawCornerBit(byteChunk, insetWE, y1, y2 + 1, insetNS - 1, outsetMaterial);
						drawCornerBit(byteChunk, insetWE - 1, y1, y2 + 1, insetNS, outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, insetWE, y1, y2, insetNS, wallMaterial, BlockFace.SOUTH, BlockFace.EAST);
			}
			if (!heights.toSouthWest()) {
				if (heights.toSouth() || heights.toWest()) {
					if (heights.toSouth() && heights.toWest()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, byteChunk.width - insetNS - 1, wallMaterial,
								BlockFace.SOUTH, BlockFace.WEST);
					} else if (heights.toSouth()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, byteChunk.width - insetNS - 1, wallMaterial,
								BlockFace.NORTH, BlockFace.SOUTH);
					} else if (heights.toWest()) {
						drawCornerBit(byteChunk, insetWE, y1, y2, byteChunk.width - insetNS - 1, wallMaterial,
								BlockFace.EAST, BlockFace.WEST);
					}
					if (outsetEffect) {
						drawCornerBit(byteChunk, insetWE, y1, y2 + 1, byteChunk.width - insetNS, outsetMaterial);
						drawCornerBit(byteChunk, insetWE - 1, y1, y2 + 1, byteChunk.width - insetNS - 1,
								outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, insetWE, y1, y2, byteChunk.width - insetNS - 1, wallMaterial,
							BlockFace.NORTH, BlockFace.EAST);
			}
			if (!heights.toNorthEast()) {
				if (heights.toNorth() || heights.toEast()) {
					if (heights.toNorth() && heights.toEast()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, insetNS, wallMaterial,
								BlockFace.NORTH, BlockFace.EAST);
					} else if (heights.toNorth()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, insetNS, wallMaterial,
								BlockFace.NORTH, BlockFace.SOUTH);
					} else if (heights.toEast()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, insetNS, wallMaterial,
								BlockFace.EAST, BlockFace.WEST);
					}
					if (outsetEffect) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2 + 1, insetNS - 1,
								outsetMaterial);
						drawCornerBit(byteChunk, byteChunk.width - insetWE, y1, y2 + 1, insetNS, outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, insetNS, wallMaterial,
							BlockFace.SOUTH, BlockFace.WEST);
			}
			if (!heights.toSouthEast()) {
				if (heights.toSouth() || heights.toEast()) {
					if (heights.toSouth() && heights.toEast()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, byteChunk.width - insetNS - 1,
								wallMaterial, BlockFace.SOUTH, BlockFace.EAST);
					} else if (heights.toSouth()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, byteChunk.width - insetNS - 1,
								wallMaterial, BlockFace.NORTH, BlockFace.SOUTH);
					} else if (heights.toEast()) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, byteChunk.width - insetNS - 1,
								wallMaterial, BlockFace.EAST, BlockFace.WEST);
					}
					if (outsetEffect) {
						drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2 + 1, byteChunk.width - insetNS,
								outsetMaterial);
						drawCornerBit(byteChunk, byteChunk.width - insetWE, y1, y2 + 1, byteChunk.width - insetNS - 1,
								outsetMaterial);
					}
				} else
					drawCornerBit(byteChunk, byteChunk.width - insetWE - 1, y1, y2, byteChunk.width - insetNS - 1,
							wallMaterial, BlockFace.NORTH, BlockFace.WEST);
			}

			// cardinal walls
			if (!heights.toWest()) {
				if (!outsetEffect) {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, insetNS + 1, byteChunk.width - insetNS - 1,
							wallMaterial, BlockFace.NORTH, BlockFace.SOUTH);
				} else {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, insetNS + 1, byteChunk.width - insetNS - 1,
							wallMaterial, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST);
					byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, insetNS + 1, byteChunk.width - insetNS - 1,
							outsetMaterial, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST);
				}
			}
			if (!heights.toEast()) {
				if (!outsetEffect) {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2, insetNS + 1,
							byteChunk.width - insetNS - 1, wallMaterial, BlockFace.NORTH, BlockFace.SOUTH);
				} else {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2, insetNS + 1,
							byteChunk.width - insetNS - 1, wallMaterial, BlockFace.NORTH, BlockFace.SOUTH,
							BlockFace.EAST);
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1,
							insetNS + 1, byteChunk.width - insetNS - 1, outsetMaterial, BlockFace.NORTH,
							BlockFace.SOUTH, BlockFace.WEST);
				}
			}
			if (!heights.toNorth()) {
				if (!outsetEffect) {
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2, insetNS, insetNS + 1,
							wallMaterial, BlockFace.EAST, BlockFace.WEST);
				} else {
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2, insetNS, insetNS + 1,
							wallMaterial, BlockFace.EAST, BlockFace.WEST, BlockFace.NORTH);
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2 + 1, insetNS - 1, insetNS,
							outsetMaterial, BlockFace.EAST, BlockFace.WEST, BlockFace.SOUTH);
				}
			}
			if (!heights.toSouth()) {
				if (!outsetEffect) {
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2,
							byteChunk.width - insetNS - 1, byteChunk.width - insetNS, wallMaterial, BlockFace.EAST,
							BlockFace.WEST);
				} else {
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2,
							byteChunk.width - insetNS - 1, byteChunk.width - insetNS, wallMaterial, BlockFace.EAST,
							BlockFace.WEST, BlockFace.SOUTH);
					byteChunk.setBlocks(insetWE + 1, byteChunk.width - insetWE - 1, y1, y2 + 1,
							byteChunk.width - insetNS, byteChunk.width - insetNS + 1, outsetMaterial, BlockFace.EAST,
							BlockFace.WEST, BlockFace.NORTH);
				}
			}

		}

		// only if there are insets
		if (insetWE > 0) {
			if (heights.toWest()) {
				if (!heights.toNorthWest()) {
					byteChunk.setBlocks(0, insetWE, y1, y2, insetNS, insetNS + 1, wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(0, insetWE, y1, y2 + 1, insetNS - 1, insetNS, outsetMaterial);
				}
				if (!heights.toSouthWest()) {
					byteChunk.setBlocks(0, insetWE, y1, y2, byteChunk.width - insetNS - 1, byteChunk.width - insetNS,
							wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(0, insetWE, y1, y2 + 1, byteChunk.width - insetNS,
								byteChunk.width - insetNS + 1, outsetMaterial);
				}
			}
			if (heights.toEast()) {
				if (!heights.toNorthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2, insetNS, insetNS + 1,
							wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2 + 1, insetNS - 1,
								insetNS, outsetMaterial);
				}
				if (!heights.toSouthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2,
							byteChunk.width - insetNS - 1, byteChunk.width - insetNS, wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2 + 1,
								byteChunk.width - insetNS, byteChunk.width - insetNS + 1, outsetMaterial);
				}
			}
		}
		if (insetNS > 0) {
			if (heights.toNorth()) {
				if (!heights.toNorthWest()) {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, 0, insetNS, wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, 0, insetNS, outsetMaterial);
				}
				if (!heights.toNorthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2, 0, insetNS,
							wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1, 0,
								insetNS, outsetMaterial);
				}
			}
			if (heights.toSouth()) {
				if (!heights.toSouthWest()) {
					byteChunk.setBlocks(insetWE, insetWE + 1, y1, y2, byteChunk.width - insetNS, byteChunk.width,
							wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(insetWE - 1, insetWE, y1, y2 + 1, byteChunk.width - insetNS,
								byteChunk.width, outsetMaterial);
				}
				if (!heights.toSouthEast()) {
					byteChunk.setBlocks(byteChunk.width - insetWE - 1, byteChunk.width - insetWE, y1, y2,
							byteChunk.width - insetNS, byteChunk.width, wallMaterial);
					if (outsetEffect)
						byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width - insetWE + 1, y1, y2 + 1,
								byteChunk.width - insetNS, byteChunk.width, outsetMaterial);
				}
			}
		}
	}

	private void drawCornerBit(InitialBlocks blocks, int x, int y1, int y2, int z, Material wallMaterial) {
		blocks.setBlocks(x, y1, y2, z, wallMaterial);
	}

	private void drawCornerBit(InitialBlocks blocks, int x, int y1, int y2, int z, Material wallMaterial,
			BlockFace... facing) {
		blocks.setBlocks(x, y1, y2, z, wallMaterial, facing);
	}

	protected void drawFoundation(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, boolean allowRounded, boolean outsetEffect, Material foundationMaterial, Surroundings heights) {
		byteChunk.setLayer(y1, height, foundationMaterial);
	}

	protected void drawCeilings(CityWorldGenerator generator, InitialBlocks byteChunk, DataContext context, int y1,
			int height, int insetNS, int insetWE, boolean allowRounded, boolean outsetEffect, boolean onRoof,
			Material ceilingMaterial, Surroundings heights) {
		// precalculate
		Material emptyMaterial = generator.shapeProvider.findAtmosphereMaterialAt(generator, y1);
		int y2 = y1 + height;
		boolean stillNeedCeiling = true;
		int inset = Math.max(insetNS, insetWE);

		// rounded and square inset and there are exactly two neighbors?
		if (allowRounded) {// && rounded) { // already know that... && insetNS == insetWE &&
			// heights.getNeighborCount() == 2
//			int innerCorner = (byteChunk.width - inset * 2) + inset;
			if (heights.toNorth()) {
				if (heights.toEast()) {
					drawCornerLotNorthEast(byteChunk, cornerLotStyle, inset, y1, y2, ceilingMaterial, emptyMaterial,
							!heights.toNorthEast(), true, outsetEffect, onRoof);
					stillNeedCeiling = false;
				} else if (heights.toWest()) {
					drawCornerLotNorthWest(byteChunk, cornerLotStyle, inset, y1, y2, ceilingMaterial, emptyMaterial,
							!heights.toNorthWest(), true, outsetEffect, onRoof);
					stillNeedCeiling = false;
				}
			} else if (heights.toSouth()) {
				if (heights.toEast()) {
					drawCornerLotSouthEast(byteChunk, cornerLotStyle, inset, y1, y2, ceilingMaterial, emptyMaterial,
							!heights.toSouthEast(), true, outsetEffect, onRoof);
					stillNeedCeiling = false;
				} else if (heights.toWest()) {
					drawCornerLotSouthWest(byteChunk, cornerLotStyle, inset, y1, y2, ceilingMaterial, emptyMaterial,
							!heights.toSouthWest(), true, outsetEffect, onRoof);
					stillNeedCeiling = false;
				}
			}
		}

		// still need to do something?
		if (stillNeedCeiling) {

			// center part
			byteChunk.setBlocks(insetWE, byteChunk.width - insetWE, y1, y2, insetNS, byteChunk.width - insetNS,
					ceilingMaterial);

		}

		// only if we are inset
		if (insetWE > 0 || insetNS > 0) {

			// cardinal bits
			if (heights.toWest())
				byteChunk.setBlocks(0, insetWE, y1, y2, insetNS, byteChunk.width - insetNS, ceilingMaterial);
			if (heights.toEast())
				byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2, insetNS,
						byteChunk.width - insetNS, ceilingMaterial);
			if (heights.toNorth())
				byteChunk.setBlocks(insetWE, byteChunk.width - insetWE, y1, y2, 0, insetNS, ceilingMaterial);
			if (heights.toSouth())
				byteChunk.setBlocks(insetWE, byteChunk.width - insetWE, y1, y2, byteChunk.width - insetNS,
						byteChunk.width, ceilingMaterial);

			// corner bits
			if (heights.toNorthWest())
				byteChunk.setBlocks(0, insetWE, y1, y2, 0, insetNS, ceilingMaterial);
			if (heights.toSouthWest())
				byteChunk.setBlocks(0, insetWE, y1, y2, byteChunk.width - insetNS, byteChunk.width, ceilingMaterial);
			if (heights.toNorthEast())
				byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2, 0, insetNS, ceilingMaterial);
			if (heights.toSouthEast())
				byteChunk.setBlocks(byteChunk.width - insetWE, byteChunk.width, y1, y2, byteChunk.width - insetNS,
						byteChunk.width, ceilingMaterial);
		}
	}

	protected void drawFence(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int inset, int y1,
			int floor, Surroundings neighbors, Material fenceMaterial, int fenceHeight) {
		drawFence(generator, chunk, context, inset, y1, floor, neighbors, fenceMaterial, fenceHeight, null);
	}

	/**
	 * A fence round the lot with a way in. Each street side gets an opening on a coin flip as it always
	 * did, but a chunk whose flips all came up closed now opens one side anyway — a factory yard could
	 * come out sealed on every side (owner, 2026-09-19: "industrial factories without any door at
	 * all"). With a gate material the opening is a gate; without one it is a gap two wide (metal
	 * fences have no gate, and one block reads as a hole in the wire).
	 */
	protected void drawFence(CityWorldGenerator generator, InitialBlocks chunk, DataContext context, int inset, int y1,
			int floor, Surroundings neighbors, Material fenceMaterial, int fenceHeight, Material gateMaterial) {

		// actual fence
		drawWallParts(generator, chunk, context, y1, fenceHeight, inset, inset, floor, false, false, false,
				fenceMaterial, neighbors);

		// holes in fence
		int i = 4 + chunkOdds.getRandomInt(chunk.width / 2);
		int y2 = y1 + fenceHeight;
		boolean west = !neighbors.toWest() && chunkOdds.flipCoin();
		boolean east = !neighbors.toEast() && chunkOdds.flipCoin();
		boolean north = !neighbors.toNorth() && chunkOdds.flipCoin();
		boolean south = !neighbors.toSouth() && chunkOdds.flipCoin();
		if (!(west || east || north || south)) {
			if (!neighbors.toWest())
				west = true;
			else if (!neighbors.toEast())
				east = true;
			else if (!neighbors.toNorth())
				north = true;
			else if (!neighbors.toSouth())
				south = true;
		}
		if (west)
			openFence(generator, chunk, inset, y1, y2, i, true, gateMaterial, BlockFace.WEST);
		if (east)
			openFence(generator, chunk, chunk.width - 1 - inset, y1, y2, i, true, gateMaterial, BlockFace.EAST);
		if (north)
			openFence(generator, chunk, i, y1, y2, inset, false, gateMaterial, BlockFace.NORTH);
		if (south)
			openFence(generator, chunk, i, y1, y2, chunk.width - 1 - inset, false, gateMaterial, BlockFace.SOUTH);
	}

	private void openFence(CityWorldGenerator generator, InitialBlocks chunk, int x, int y1, int y2, int z,
			boolean wallRunsNS, Material gateMaterial, BlockFace facing) {
		chunk.airoutBlocks(generator, x, y1, y2, z);
		if (gateMaterial != null) {
			chunk.setBlock(x, y1, z, gateMaterial, facing);
			chunk.reconnectNeighbours(x, y1, z); // the airout above told the fence either side to let go
		} else if (wallRunsNS)
			chunk.airoutBlocks(generator, x, y1, y2, z + 1);
		else
			chunk.airoutBlocks(generator, x + 1, y1, y2, z);
	}

	private void drawCornerLotNorthWest(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, boolean doInnerWall, boolean doFill, boolean outsetEffect,
			boolean onRoof) {
		drawCornerLotNorthWest(chunk, cornerLotStyle, inset, y1, y2, primary, secondary, null, doInnerWall, doFill,
				outsetEffect, onRoof);
	}

	private void drawCornerLotSouthWest(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, boolean doInnerWall, boolean doFill, boolean outsetEffect,
			boolean onRoof) {
		drawCornerLotSouthWest(chunk, cornerLotStyle, inset, y1, y2, primary, secondary, null, doInnerWall, doFill,
				outsetEffect, onRoof);
	}

	private void drawCornerLotNorthEast(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, boolean doInnerWall, boolean doFill, boolean outsetEffect,
			boolean onRoof) {
		drawCornerLotNorthEast(chunk, cornerLotStyle, inset, y1, y2, primary, secondary, null, doInnerWall, doFill,
				outsetEffect, onRoof);
	}

	private void drawCornerLotSouthEast(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, boolean doInnerWall, boolean doFill, boolean outsetEffect,
			boolean onRoof) {
		drawCornerLotSouthEast(chunk, cornerLotStyle, inset, y1, y2, primary, secondary, null, doInnerWall, doFill,
				outsetEffect, onRoof);
	}

	void drawCornerLotNorthWest(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, MaterialFactory maker, boolean doInnerWall, boolean doFill,
			boolean outsetEffect, boolean onRoof) {
		if (cornerBlocks.isOldRoundedCorner(cornerLotStyle)) {
			if (doFill) {
				chunk.setArcNorthWest(inset, y1, y2, primary, true);
				if (doInnerWall)
					chunk.setArcNorthWest(16 - inset, y1, y2, secondary, true);
			} else if (maker == null) {
				chunk.setArcNorthWest(inset, y1, y2, primary, false);
				if (doInnerWall)
					chunk.setArcNorthWest(16 - inset, y1, y2, primary, false);
			} else {
				chunk.setArcNorthWest(inset, y1, y2, primary, secondary, maker, false);
				if (doInnerWall)
					chunk.setArcNorthWest(16 - inset, y1, y2, primary, secondary, maker, false);
			}
		} else {
			int xCenter = 16 - (CornerBlocks.CornerWidth + inset);
			int zCenter = 16 - (CornerBlocks.CornerWidth + inset);
			if (doFill) {
				chunk.setBlocks(inset, 16 - inset, y1, y2, 0, zCenter, primary);// 1
				chunk.setBlocks(0, xCenter, y1, y2, inset, 16 - inset, primary);// 2
				if (doInnerWall)
					chunk.setBlocks(0, inset, y1, y2, 0, inset, secondary);// 3
				cornerBlocks.drawNWHorizontals(cornerLotStyle, chunk, xCenter, y1, y2, zCenter, primary, secondary,
						outsetEffect, onRoof);
			} else {
				if (maker == null) {
					chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 0, zCenter, primary);// A
					chunk.setBlocks(0, xCenter, y1, y2, 16 - inset - 1, 16 - inset, primary);// B
					if (doInnerWall) {
						chunk.setBlocks(inset, inset + 1, y1, y2, 0, inset, primary);// C
						chunk.setBlocks(0, inset, y1, y2, inset, inset + 1, primary);// D
					}
				} else {
					chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 0, zCenter, primary, secondary, maker,
							BlockFace.NORTH, BlockFace.SOUTH);// A
					chunk.setBlocks(0, xCenter, y1, y2, 16 - inset - 1, 16 - inset, primary, secondary, maker,
							BlockFace.EAST, BlockFace.WEST);// B
					if (doInnerWall) {
						chunk.setBlocks(inset, inset + 1, y1, y2, 0, inset, primary, secondary, maker, BlockFace.NORTH,
								BlockFace.SOUTH);// C
						chunk.setBlocks(0, inset, y1, y2, inset, inset + 1, primary, secondary, maker, BlockFace.EAST,
								BlockFace.WEST);// D
					}
				}
				cornerBlocks.drawNWVerticals(cornerLotStyle, chunk, xCenter, y1, y2, zCenter, primary, secondary,
						outsetEffect, onRoof);
			}
		}
	}

	void drawCornerLotSouthWest(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, MaterialFactory maker, boolean doInnerWall, boolean doFill,
			boolean outsetEffect, boolean onRoof) {
		if (cornerBlocks.isOldRoundedCorner(cornerLotStyle)) {
			if (doFill) {
				chunk.setArcSouthWest(inset, y1, y2, primary, true);
				if (doInnerWall)
					chunk.setArcSouthWest(16 - inset, y1, y2, secondary, true);
			} else {
				chunk.setArcSouthWest(inset, y1, y2, primary, secondary, maker, false);
				if (doInnerWall)
					chunk.setArcSouthWest(16 - inset, y1, y2, primary, secondary, maker, false);
			}
		} else {
			int xCenter = 16 - (CornerBlocks.CornerWidth + inset);
			int zCenter = CornerBlocks.CornerWidth + inset;
			if (doFill) {
				chunk.setBlocks(inset, 16 - inset, y1, y2, zCenter, 16, primary);// 1
				chunk.setBlocks(0, xCenter, y1, y2, inset, 16 - inset, primary);// 2
				if (doInnerWall)
					chunk.setBlocks(0, inset, y1, y2, 16 - inset, 16, secondary);// 3
				cornerBlocks.drawSWHorizontals(cornerLotStyle, chunk, xCenter, y1, y2, inset, primary, secondary,
						outsetEffect, onRoof);
			} else {
				if (maker == null) {
					chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, zCenter, 16, primary);// A
					chunk.setBlocks(0, xCenter, y1, y2, inset, inset + 1, primary);// B
					if (doInnerWall) {
						chunk.setBlocks(inset, inset + 1, y1, y2, 16 - inset, 16, primary);// C
						chunk.setBlocks(0, inset, y1, y2, 16 - inset - 1, 16 - inset, primary);// D
					}
				} else {
					chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, zCenter, 16, primary, secondary, maker,
							BlockFace.NORTH, BlockFace.SOUTH);// A
					chunk.setBlocks(0, xCenter, y1, y2, inset, inset + 1, primary, secondary, maker, BlockFace.EAST,
							BlockFace.WEST);// B
					if (doInnerWall) {
						chunk.setBlocks(inset, inset + 1, y1, y2, 16 - inset, 16, primary, secondary, maker,
								BlockFace.NORTH, BlockFace.SOUTH);// C
						chunk.setBlocks(0, inset, y1, y2, 16 - inset - 1, 16 - inset, primary, secondary, maker,
								BlockFace.EAST, BlockFace.WEST);// D
					}
				}
				cornerBlocks.drawSWVerticals(cornerLotStyle, chunk, xCenter, y1, y2, inset, primary, secondary,
						outsetEffect, onRoof);
			}
		}
	}

	void drawCornerLotNorthEast(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, MaterialFactory maker, boolean doInnerWall, boolean doFill,
			boolean outsetEffect, boolean onRoof) {
		if (cornerBlocks.isOldRoundedCorner(cornerLotStyle)) {
			if (doFill) {
				chunk.setArcNorthEast(inset, y1, y2, primary, true);
				if (doInnerWall)
					chunk.setArcNorthEast(16 - inset, y1, y2, secondary, true);
			} else {
				chunk.setArcNorthEast(inset, y1, y2, primary, secondary, maker, false);
				if (doInnerWall)
					chunk.setArcNorthEast(16 - inset, y1, y2, primary, secondary, maker, false);
			}
		} else {
			int xCenter = CornerBlocks.CornerWidth + inset;
			int zCenter = 16 - (CornerBlocks.CornerWidth + inset);
			if (doFill) {
				chunk.setBlocks(inset, 16 - inset, y1, y2, 0, zCenter, primary);// 1
				chunk.setBlocks(xCenter, 16, y1, y2, inset, 16 - inset, primary);// 2
				if (doInnerWall)
					chunk.setBlocks(16 - inset, 16, y1, y2, 0, inset, secondary);// 3
				cornerBlocks.drawNEHorizontals(cornerLotStyle, chunk, inset, y1, y2, zCenter, primary, secondary,
						outsetEffect, onRoof);
			} else {
				if (maker == null) {
					chunk.setBlocks(inset, inset + 1, y1, y2, 0, zCenter, primary);// A
					chunk.setBlocks(xCenter, 16, y1, y2, 16 - inset - 1, 16 - inset, primary);// B
					if (doInnerWall) {
						chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 0, inset, primary);// C
						chunk.setBlocks(16 - inset - 1, 16, y1, y2, inset, inset + 1, primary);// D
					}
				} else {
					chunk.setBlocks(inset, inset + 1, y1, y2, 0, zCenter, primary, secondary, maker, BlockFace.NORTH,
							BlockFace.SOUTH);// A
					chunk.setBlocks(xCenter, 16, y1, y2, 16 - inset - 1, 16 - inset, primary, secondary, maker);// B
					if (doInnerWall) {
						chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 0, inset, primary, secondary, maker,
								BlockFace.NORTH, BlockFace.SOUTH);// C
						chunk.setBlocks(16 - inset - 1, 16, y1, y2, inset, inset + 1, primary, secondary, maker,
								BlockFace.EAST, BlockFace.WEST);// D
					}
				}
				cornerBlocks.drawNEVerticals(cornerLotStyle, chunk, inset, y1, y2, zCenter, primary, secondary,
						outsetEffect, onRoof);
			}
		}
	}

	void drawCornerLotSouthEast(InitialBlocks chunk, int cornerLotStyle, int inset, int y1, int y2,
			Material primary, Material secondary, MaterialFactory maker, boolean doInnerWall, boolean doFill,
			boolean outsetEffect, boolean onRoof) {
		if (cornerBlocks.isOldRoundedCorner(cornerLotStyle)) {
			if (doFill) {
				chunk.setArcSouthEast(inset, y1, y2, primary, true);
				if (doInnerWall)
					chunk.setArcSouthEast(16 - inset, y1, y2, secondary, true);
			} else {
				chunk.setArcSouthEast(inset, y1, y2, primary, secondary, maker, false);
				if (doInnerWall)
					chunk.setArcSouthEast(16 - inset, y1, y2, primary, secondary, maker, false);
			}
		} else {
			int xCenter = CornerBlocks.CornerWidth + inset;
			int zCenter = CornerBlocks.CornerWidth + inset;
			if (doFill) {
				chunk.setBlocks(inset, 16 - inset, y1, y2, zCenter, 16, primary);// 1
				chunk.setBlocks(xCenter, 16, y1, y2, inset, 16 - inset, primary);// 2
				if (doInnerWall)
					chunk.setBlocks(16 - inset, 16, y1, y2, 16 - inset, 16, secondary);// 3
				cornerBlocks.drawSEHorizontals(cornerLotStyle, chunk, inset, y1, y2, inset, primary, secondary,
						outsetEffect, onRoof);
			} else {
				if (maker == null) {
					chunk.setBlocks(inset, inset + 1, y1, y2, zCenter, 16, primary);// A
					chunk.setBlocks(xCenter, 16, y1, y2, inset, inset + 1, primary);// B
					if (doInnerWall) {
						chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 16 - inset - 1, 16, primary);// C
						chunk.setBlocks(16 - inset - 1, 16, y1, y2, 16 - inset - 1, 16 - inset, primary);// D
					}
				} else {
					chunk.setBlocks(inset, inset + 1, y1, y2, zCenter, 16, primary, secondary, maker, BlockFace.NORTH,
							BlockFace.SOUTH);// A
					chunk.setBlocks(xCenter, 16, y1, y2, inset, inset + 1, primary, secondary, maker, BlockFace.EAST,
							BlockFace.WEST);// B
					if (doInnerWall) {
						chunk.setBlocks(16 - inset - 1, 16 - inset, y1, y2, 16 - inset - 1, 16, primary, secondary,
								maker, BlockFace.NORTH, BlockFace.SOUTH);// C
						chunk.setBlocks(16 - inset - 1, 16, y1, y2, 16 - inset - 1, 16 - inset, primary, secondary,
								maker, BlockFace.EAST, BlockFace.WEST);// D
					}
				}
				cornerBlocks.drawSEVerticals(cornerLotStyle, chunk, inset, y1, y2, inset, primary, secondary,
						outsetEffect, onRoof);
			}
		}
	}
}
