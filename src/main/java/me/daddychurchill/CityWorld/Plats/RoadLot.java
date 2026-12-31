package me.daddychurchill.CityWorld.Plats;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageType;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.Support.*;

public class RoadLot extends ConnectedLot {


	public static final int PlatMapRoadInset = 3;

	protected final static int sidewalkWidth = 3;
	protected final static int lightpostHeight = 3;
	private final static int crossDitchEdge = 7;
	private final static int tunnelHeight = 8;
	private final static int fenceHeight = 2;

	private final static Material lightpostbaseMaterial = Material.SMOOTH_STONE;
	private final static Material lightpostMaterial = Material.SPRUCE_FENCE;
	/** The street lamp from {@code #cityworld:light/street_lamp} for this chunk, picked on the first post; null = the fence post. */
	private Material streetLamp;
	private boolean streetLampPicked;

	public final static Material sewerMaterial = Material.SMOOTH_STONE;
	private final static Material sewerFloor = Material.STONE_BRICKS;
	private final static Material sewerWall = Material.MOSSY_COBBLESTONE;
	private final static Material sewerCeiling = Material.COBBLESTONE;

	// protected final static Material vineMaterial = Material.VINE;

	private final static Material retainingWallMaterial = Material.SMOOTH_STONE;
	private final static Material retainingFenceMaterial = Material.IRON_BARS;

	protected final static Material tunnelWallMaterial = Material.SMOOTH_STONE;
	private final static Material tunnelTileMaterial = Material.SANDSTONE;
	private final static Material tunnelCeilingMaterial = Material.GLASS;

	private final static Material bridgeDeckMaterial = Material.BIRCH_SLAB;
	/**
	 * A bridge's deck (7.4, palette part street/bridge): a slab, laid single and double by turns up the ramps so
	 * they climb in half steps. A pick that is not a slab is left out: whole blocks would make the ramp a stair.
	 */
	private Material bridgeDeck = bridgeDeckMaterial;
	/**
	 * A bridge's pavements (7.4): the world's sidewalk (palette part street/sidewalk) when that is a slab, stone
	 * slabs otherwise; laid double, and one more on the half steps of a ramp.
	 */
	private Material bridgeSidewalk1Material = Material.STONE_SLAB;
	private Material bridgeSidewalk2Material = Material.STONE_SLAB;
	protected final static Material bridgeEdgeMaterial = Material.SMOOTH_STONE;
	/** A bridge's rail (7.4, palette part street/bridge_rail): spruce fence unless filled. */
	private Material bridgeRailMaterial = Material.SPRUCE_FENCE;
	/**
	 * The deck's own marked pieces (7.4), found from the deck slab's id by name as the road kit finds a road's:
	 * {@code <deck>_half_broken_line} (or {@code _half_line}), a slab with half a centre line on the side its
	 * facing names, and {@code <deck>_kerb}, a slab with a kerb's lip on the side its facing names. Null: none.
	 */
	private Material bridgeLine, bridgeKerb;

	private final Material pavementMat;
	private final Material linesMat;
	private final boolean pavementIsClay;
	private final static Material pavementClay = Material.CYAN_TERRACOTTA;
	//	protected final static DyeColor crosswalkColor = DyeColor.YELLOW;
	private final Material dirtroadMat;
	private final static Material dirtroadClay = Material.LIME_TERRACOTTA;
	private final boolean dirtroadIsClay;

	protected final boolean roundaboutRoad;
	private final int bottomOfRoad;
	private int topOfRoad;
	private final static int sewerDepth = 32;

	public RoadLot(PlatMap platmap, int chunkX, int chunkZ, long globalconnectionkey, boolean roundaboutPart) {
		super(platmap, chunkX, chunkZ);

		style = LotStyle.ROAD;
		connectedkey = globalconnectionkey;
		roundaboutRoad = roundaboutPart;

		bottomOfRoad = platmap.generator.streetLevel - 1;
//		if (generator.settings.includeSewers && cityRoad)
//			bottomOfRoad -= DataContext.FloorHeight * 2 + 1;
		topOfRoad = platmap.generator.streetLevel + 1;
		if (blockYs.getMaxHeight() > topOfRoad + tunnelHeight)
			topOfRoad += tunnelHeight;

		// the kind of road this is (8.0, worldgen/RoadKinds): by district, tier, look and zone. Each part it names is
		// laid in place of the world's own; null, or a part left out, is the one road every world had before
		// (a roundabout's ring is one road: every chunk of it answers for the junction in its middle, where one by
		// one they were a main road at the corners and a side street between)
		int ox = Math.floorMod(chunkX - 2, 5), oz = Math.floorMod(chunkZ - 2, 5);
		kindX = roundaboutRoad ? chunkX + (ox <= 2 ? -ox : 5 - ox) : chunkX;
		kindZ = roundaboutRoad ? chunkZ + (oz <= 2 ? -oz : 5 - oz) : chunkZ;
		road = me.daddychurchill.CityWorld.worldgen.RoadKinds.at(platmap.generator, platmap, kindX, kindZ);
		tierName = me.daddychurchill.CityWorld.worldgen.RoadKinds.tier(platmap.generator, platmap, kindX, kindZ);
		Material kindSurface = road != null && road.surface() != null ? road.surface().main() : null;
		surfaceMix = road != null && road.surface() != null && road.surface().mixed() ? road.surface() : null;
		markings = road == null || road.markings();
		lamps = road == null || road.lamps();
		signals = road == null || road.signals();
		// (a pavement of ground, level with the road, is for the open street: in a tunnel and on a deck over
		// water the world's own paving stands in for it)
		sidewalkMat = road != null && road.sidewalk() != null && !(road.flush() && inACity && !roundaboutRoad
				&& !plainStreet(platmap.generator)) ? road.sidewalk() : pavementSidewalk;

		// a pack's street palettes override these: one pick for the whole world, so every road matches
		// (Support/Palettes)
		pavementMat = kindSurface != null ? kindSurface : me.daddychurchill.CityWorld.Support.Palettes.pickWorld(platmap.generator, me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_SURFACE,
				platmap.generator.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(0, Material.WHITE_TERRACOTTA));
		linesMat = road != null && road.lines() != null ? road.lines() : me.daddychurchill.CityWorld.Support.Palettes.pickWorld(platmap.generator, me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_LINES,
				platmap.generator.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(1, Material.QUARTZ_BLOCK));
		Material deck = road != null && road.bridge() != null ? road.bridge() : me.daddychurchill.CityWorld.Support.Palettes.pickWorld(platmap.generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_BRIDGE, bridgeDeckMaterial);
		if (deck.getBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE))
			bridgeDeck = deck;
		if (sidewalkMat.getBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE)) {
			bridgeSidewalk1Material = sidewalkMat;
			bridgeSidewalk2Material = sidewalkMat;
		}
		bridgeRailMaterial = road != null && road.bridgeRail() != null ? road.bridgeRail() : me.daddychurchill.CityWorld.Support.Palettes.pickWorld(platmap.generator,
				me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_BRIDGE_RAIL, bridgeRailMaterial);
		if (bridgeDeck.getBlock() != null) {
			String deckId = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(bridgeDeck.getBlock()).toString();
			bridgeLine = pieceOrNull(deckId + "_half_broken_line");
			if (bridgeLine == null)
				bridgeLine = pieceOrNull(deckId + "_half_line");
			bridgeKerb = pieceOrNull(deckId + "_kerb");
		}
		// paved sidewalk is 2, read in PlatLot
		dirtroadMat = platmap.generator.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(3,
				Material.GRASS_PATH);
		// dirt sidewalk is 4, read in PlatLot

		pavementIsClay = kindSurface == null && pavementMat == Material.WHITE_TERRACOTTA;
		dirtroadIsClay = dirtroadMat == Material.WHITE_TERRACOTTA;
		// a road mod's dressing (Macaw's Roads): one surface pick per world, its markings, kerb and signs by name
		// a pack's street/surface palette is its own choice of road, over a road mod's kit (whose markings are
		// found from its own surface and would not fit another block)
		signKit = me.daddychurchill.CityWorld.Support.Palettes.poolFor(platmap.generator, me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_SURFACE).isEmpty()
				? me.daddychurchill.CityWorld.Support.RoadKit.forWorld(platmap.generator)
				: null;
		// a kind's own surface is marked by its own pieces, where a mod has any for it; the mod's signs stay
		kit = kindSurface != null ? me.daddychurchill.CityWorld.Support.RoadKit.forSurface(platmap.generator, kindSurface)
				: signKit;
		stamp82 = platmap.generator.flatWalls;
		usSigns = stamp82 && !platmap.generator.getSettings().driveOnLeft;
	}

	/**
	 * This road's kind (8.0, worldgen/RoadKinds), or null: the world's one road. {@link #surfaceMix} is its roadway
	 * where that is several blocks laid cell by cell; {@link #sidewalkMat} its pavement (the world's unless the kind
	 * names one); the three switches are its dressing.
	 */
	private final me.daddychurchill.CityWorld.worldgen.RoadKinds.Road road;
	private final me.daddychurchill.CityWorld.worldgen.RoadKinds.Surface surfaceMix;
	private final Material sidewalkMat;
	private final boolean markings, lamps, signals;

	/** The kind of this road and its tier, for F3 and the probes: "cityworld:farm_track (side)", or the tier alone. */
	public String roadKindName(CityWorldGenerator generator) {
		return road != null ? road.id() + " (" + road.tier() + ")" : tierName;
	}

	/** This road's tier (worldgen/RoadKinds): main or side, as its platmap's plan has it. */
	private final String tierName;

	/** Whether this is a chunk of a roundabout's ring. */
	public boolean isRoundaboutRoad() {
		return roundaboutRoad;
	}

	/**
	 * Whether this is a street of the plain shape, which a road kind may reshape (a narrower roadway, a pavement
	 * level with the road): in town, not a roundabout, a tunnel, a bridge or a deck over water. Worked out once.
	 */
	private boolean plainStreet(CityWorldGenerator generator) {
		if (!inACity || roundaboutRoad)
			return false;
		int known = plain;
		if (known < 0)
			plain = known = blockYs.getMaxHeight() > generator.streetLevel + tunnelHeight + 1
					|| overWater(generator, chunkX, chunkZ) ? 0 : 1;
		return known == 1;
	}

	private volatile int plain = -1;

	/** Whether this street runs through a tunnel or over water here: works that make its line a main road. */
	public boolean isTunnelOrOverWater(CityWorldGenerator generator) {
		return inACity && !roundaboutRoad && !plainStreet(generator);
	}

	/** Whether this road's pavement lies level with the roadway (a kind's {@code flush}): a country road's grass edge. */
	private boolean flushPavement(CityWorldGenerator generator) {
		return road != null && road.flush() && generator.roadKinds && plainStreet(generator);
	}

	@Override
	protected int getSidewalkLevel(CityWorldGenerator generator) {
		return flushPavement(generator) ? generator.streetLevel : super.getSidewalkLevel(generator);
	}

	/** The chunk this road's kind and tier are asked for: its own, or for a roundabout's ring the junction's. */
	private final int kindX, kindZ;

	/** The road mod whose signs stand along this road (Macaw's Roads, Ultimate Car Mod), or null without one. */
	private final me.daddychurchill.CityWorld.Support.RoadKit signKit;

	/** The kit that marks this road's own surface (lines, crossings, manholes, kerb lip), or null without one. */
	private final me.daddychurchill.CityWorld.Support.RoadKit kit;

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new RoadLot(platmap, chunkX, chunkZ, connectedkey, roundaboutRoad);
	}

	@Override
	public boolean isPlaceableAt(CityWorldGenerator generator, int chunkX, int chunkZ) {
		return generator.getSettings().inRoadRange(chunkX, chunkZ);
	}

	@Override
	public boolean isValidStrataY(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
		return true;
//		return blockY < bottomOfRoad || blockY > topOfRoad - 5;
	}

	@Override
	protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
		return (blockY < bottomOfRoad - sewerDepth || blockY > topOfRoad + 16)
				&& super.isShaftableLevel(generator, blockY);
	}

	private boolean sewerCenterBit;
	private boolean sewerNorthWestBias;
	private boolean sewerNorthEastBias;
	private boolean sewerSouthWestBias;
	private boolean sewerSouthEastBias;

	// where are they?
	protected boolean crosswalkNorth = false;
	protected boolean crosswalkSouth = false;
	protected boolean crosswalkWest = false;
	protected boolean crosswalkEast = false;
	private boolean crosswalksFound = false;

	// where are the crosswalks
	protected void calculateCrosswalks(Surroundings roads) {
		if (!crosswalksFound) {
			if (roundaboutRoad) {
				crosswalkNorth = roads.toNorth() && roads.toWest() && roads.toEast();
				crosswalkSouth = roads.toSouth() && roads.toWest() && roads.toEast();
				crosswalkWest = roads.toWest() && roads.toNorth() && roads.toSouth();
				crosswalkEast = roads.toEast() && roads.toNorth() && roads.toSouth();
			} else {

				// how many connecting roads are there?
				int roadways = (roads.toNorth() ? 1 : 0) + (roads.toSouth() ? 1 : 0) + (roads.toWest() ? 1 : 0)
						+ (roads.toEast() ? 1 : 0);

				// crosswalks for intersections and turns
				boolean crosswalks = roadways == 4 || roadways == 3;
				if (roadways == 2)
					crosswalks = !((roads.toNorth() && roads.toSouth()) || (roads.toWest() && roads.toEast()));

				// finally draw the crosswalks
				crosswalkNorth = crosswalks && roads.toNorth();
				crosswalkSouth = crosswalks && roads.toSouth();
				crosswalkWest = crosswalks && roads.toWest();
				crosswalkEast = crosswalks && roads.toEast();
			}
			crosswalksFound = true;
		}
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel; // TODO what about sewers? - (generator.settings.includeSewers && cityRoad) ?
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		if (blockYs.isSea())
			return blockYs.getBlockY(x, z);
		else
			return generator.streetLevel + DataContext.FloorHeight * 2 + 1; // TODO is this really right?
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		// moved to other chunk generator
	}

	private static Material pieceOrNull(String id) {
		Material m = Material.of(id);
		return m == null || m == Material.AIR ? null : m;
	}

	/**
	 * A bridge's centre line and kerbs (7.4), after its deck is laid: the street's own carried over the water
	 * (owner, 2026-11-25). The deck is read back column by column, so every span and ramp is dressed alike. On a
	 * half-slab stretch the two middle slabs become the deck's line piece and the slab beside each pavement its
	 * kerb piece; on a ramp's whole-block step the line is the road kit's own block (or the deck piece laid
	 * double, when it is a slab) and the kerb the kit's lip in the cell above. A piece nobody supplies is not drawn.
	 */
	private void dressBridge(RealBlocks chunk, boolean alongX, int lowY, int highY) {
		// (a deck with no pieces of its own is left as it was: a road kit's line and lip alone would mark only the
		// ramps' whole steps)
		if (!inACity || !markings || (bridgeLine == null && bridgeKerb == null))
			return;
		var slabType = net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE;
		// across the deck: the kerb slabs at 3 and 12 (the pavements are 1-2 and 13-14), the line at 7 and 8;
		// each with the way its mark faces (a kerb toward its pavement, a half line toward the middle)
		int[] across = { 3, 7, 8, 12 };
		BlockFace[] faces = alongX ? new BlockFace[] { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.NORTH, BlockFace.SOUTH }
				: new BlockFace[] { BlockFace.WEST, BlockFace.EAST, BlockFace.WEST, BlockFace.EAST };
		for (int along = 0; along < chunk.width; along++)
			for (int k = 0; k < across.length; k++) {
				int x = alongX ? along : across[k], z = alongX ? across[k] : along;
				boolean line = k == 1 || k == 2;
				for (int y = highY; y >= lowY; y--) {
					net.minecraft.world.level.block.state.BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
					if (state.isAir())
						continue;
					if (state.getBlock() != bridgeDeck.getBlock() || !state.hasProperty(slabType))
						break; // a cap, a pavement, a lamp: not deck
					boolean whole = state.getValue(slabType) == SlabType.DOUBLE;
					if (line) {
						if (!whole && bridgeLine != null)
							chunk.setBlockState(x, y, z, bridgeLine.withFacing(faces[k]));
						else if (whole && bridgeLine != null && bridgeLine.getBlockState().hasProperty(slabType))
							chunk.setBlockState(x, y, z, bridgeLine.withFacing(faces[k]).setValue(slabType, SlabType.DOUBLE));
						else if (whole && bridgeLine != null && kit != null && kit.halfLine != null)
							chunk.setBlockState(x, y, z, kit.halfLine.withFacing(faces[k]));
					} else {
						// only against a pavement: the bridges outside a city have none
						int sx = x + faces[k].getModX(), sz = z + faces[k].getModZ();
						if (!whole && bridgeKerb != null && !chunk.isEmpty(sx, y, sz))
							chunk.setBlockState(x, y, z, bridgeKerb.withFacing(faces[k]));
						else if (whole && bridgeKerb != null && kit != null && kit.kerb != null && chunk.isEmpty(x, y + 1, z)
								&& !chunk.isEmpty(sx, y + 1, sz))
							chunk.setBlockState(x, y + 1, z,
									Material.withProperty(kit.kerb.withFacing(faces[k]), "shape", "straight"));
					}
					break;
				}
			}
	}

	/**
	 * Whether this road chunk is a bridge (its deck or one of its ramps) rather than a street: the test
	 * generateActualBlocks makes before it draws one. A bridge has no pavement, kerb or shopfront to dress.
	 */
	public boolean isBridge(CityWorldGenerator generator, int chunkX, int chunkZ) {
		if (!overWater(generator, chunkX, chunkZ))
			return false;
		if (!generator.roadKinds)
			return true;
		if (chunkX != this.chunkX || chunkZ != this.chunkZ)
			return bridgedOverWater(generator, chunkX, chunkZ);
		Boolean known = raised;
		if (known == null)
			raised = known = bridgedOverWater(generator, chunkX, chunkZ);
		return known;
	}

	/** {@link #bridgedOverWater} of this road's own chunk, once asked. */
	private volatile Boolean raised;

	/** Whether a street chunk is over water that a bridge would span (not a stream its paving runs over). */
	public static boolean overWater(CityWorldGenerator generator, int chunkX, int chunkZ) {
		boolean culvert = generator.shapeProvider.riverCrossesStreetAt(chunkX, chunkZ)
				&& !generator.shapeProvider.riverMostlyAt(chunkX, chunkZ)
				&& !generator.shapeProvider.seaBeneathAt(chunkX, chunkZ);
		return !culvert && HeightInfo.getHeightsFast(generator, chunkX << 4, chunkZ << 4).isSea();
	}

	/** The longest street over water, shore to shore in chunks, that is drawn as one raised bridge. */
	public static final int BRIDGE_RUN_LIMIT = 48;

	/**
	 * Whether a street chunk over water is drawn as a raised bridge (8.0; a world made before draws every one so,
	 * upstream's rule). Only where the street runs straight across (east-west or north-south, nothing joining) and
	 * the whole run of street over water that way is the same, with street on land at both ends: one bridge, ramped
	 * up at either shore and level between. Upstream drew a crossroads over water as the east-west street's bridge
	 * with the other street running into its side, a bend or a dead end over water as no deck at all, and a ramp
	 * wherever the next chunk was land, street or not. Those, and the runs they are on, are a low deck on piles
	 * (the street branch, {@link #deckOverWater}). The run is measured shore to shore, so every chunk of it has the
	 * same answer. Reads the plan of the platmaps along the run: for drawing, never while a platmap is planned.
	 */
	public static boolean bridgedOverWater(CityWorldGenerator generator, int chunkX, int chunkZ) {
		PlatMap here = generator.getPlatMap(chunkX, chunkZ);
		SurroundingRoads roads = new SurroundingRoads(here, chunkX - here.originX, chunkZ - here.originZ, true);
		boolean eastWest = roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth();
		boolean northSouth = roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast();
		if (!eastWest && !northSouth || !clearOfRailway(generator, chunkX, chunkZ, eastWest))
			return false;
		int run = 1;
		for (int dir = -1; dir <= 1; dir += 2)
			for (int k = 1;; k++) {
				if (++run > BRIDGE_RUN_LIMIT + 2)
					return false;
				int cx = chunkX + (eastWest ? dir * k : 0), cz = chunkZ + (eastWest ? 0 : dir * k);
				PlatMap map = generator.getPlatMap(cx, cz);
				PlatLot lot = map.getMapLot(cx, cz);
				if (!(lot instanceof RoadLot) || lot.style != LotStyle.ROAD)
					return false;
				if (!overWater(generator, cx, cz))
					break; // a street on land: this end is a shore
				SurroundingRoads next = new SurroundingRoads(map, cx - map.originX, cz - map.originZ, true);
				boolean straight = eastWest ? next.toWest() && next.toEast() && !next.toNorth() && !next.toSouth()
						: next.toNorth() && next.toSouth() && !next.toWest() && !next.toEast();
				if (!straight || !clearOfRailway(generator, cx, cz, eastWest))
					return false;
			}
		return true;
	}

	/**
	 * Whether a raised bridge can stand in this chunk of a street as far as a railway of CityWorld's own land goes
	 * (8.2, worlds stamped 82): no line here, or one on the ground across the street where the bridge is level, five
	 * blocks over the bed, so that the line passes beneath ({@code CountryRailDrawing}). A bridge's ramp comes down
	 * to the rails, and a line on its viaduct has its girders where the bridge's traffic would be: there the whole run
	 * is the low deck ({@link #deckOverWater}), which the line crosses as it does any street.
	 */
	private static boolean clearOfRailway(CityWorldGenerator generator, int cx, int cz, boolean eastWest) {
		var rail = generator.countryRail;
		if (rail == null || !generator.flatWalls)
			return true;
		if (rail.pieceOn(!eastWest, cx, cz) != null)
			return false; // along the street
		var piece = rail.pieceOn(eastWest, cx, cz);
		if (piece == null)
			return true;
		for (int a = 0; a < 16; a++)
			if (me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.rise(rail, eastWest, piece.line(),
					((eastWest ? cz : cx) << 4) + a) != 0)
				return false;
		// (level where the water goes on both ways: what the drawing of the bridge asks)
		int dx = eastWest ? 16 : 0, dz = eastWest ? 0 : 16, x = cx << 4, z = cz << 4;
		return HeightInfo.getHeightsFast(generator, x - dx, z - dz).isSea()
				&& HeightInfo.getHeightsFast(generator, x + dx, z + dz).isSea();
	}

	/**
	 * A street drawn flat over water (8.0, {@link #bridgedOverWater}): what a street on land has under it. A solid
	 * edge under each pavement and the corners, four piles to the bed, and a rail along each side no street leaves
	 * by, wherever that side stands over water.
	 */
	private void deckOverWater(CityWorldGenerator generator, RealBlocks chunk, SurroundingRoads roads, int pavementLevel,
			int sidewalkLevel) {
		int w = chunk.width, s = sidewalkWidth;
		// under the pavements (the roadway is two blocks thick already, paveRoadLot)
		for (int x = 0; x < w; x++)
			for (int z = 0; z < w; z++) {
				boolean roadway = x >= s && x < w - s && z >= s && z < w - s;
				boolean lane = (x >= s && x < w - s && (z < s ? roads.toNorth() : z >= w - s && roads.toSouth()))
						|| (z >= s && z < w - s && (x < s ? roads.toWest() : x >= w - s && roads.toEast()));
				if (roadway || lane)
					continue;
				chunk.setBlocks(x, pavementLevel - 1, sidewalkLevel, z, bridgeEdgeMaterial);
			}
		for (int x : new int[] { s, w - s - 2 })
			for (int z : new int[] { s, w - s - 2 })
				placeBridgeColumn(generator, chunk, x, x + 2, pavementLevel - 1, z, z + 2);
		// the rail: on the outermost row of a side without a street, over water only (a shore's lot comes up to it)
		for (int i = 0; i < w; i++) {
			if (!roads.toNorth())
				deckRail(generator, chunk, i, sidewalkLevel + 1, 0);
			if (!roads.toSouth())
				deckRail(generator, chunk, i, sidewalkLevel + 1, w - 1);
			if (!roads.toWest())
				deckRail(generator, chunk, 0, sidewalkLevel + 1, i);
			if (!roads.toEast())
				deckRail(generator, chunk, w - 1, sidewalkLevel + 1, i);
		}
	}

	private void deckRail(CityWorldGenerator generator, RealBlocks chunk, int x, int y, int z) {
		if (blockYs.getBlockY(x, z) < generator.seaLevel && chunk.isEmpty(x, y, z))
			chunk.setBlock(x, y, z, bridgeRailMaterial);
	}

	private void placeEWBridgeCap(CityWorldGenerator generator, AbstractBlocks chunk, int x, int baseY, int topY) {
		chunk.setBlocks(x, x + 2, baseY, topY, 0, 16, retainingWallMaterial);
		// stone brick under the road's own surface, as the wall it stands in (8.0: masonryPiers)
		if (masonryPiers(generator) && topY - 1 > baseY)
			chunk.setBlocks(x, x + 2, baseY, topY - 1, 0, 16, Material.STONE_BRICKS);
	}

	private void placeEWBridgePartA(AbstractBlocks chunk, int x, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(x, x + 2, baseY - 1, baseY, 0, 16, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 0, 1, bridgeEdgeMaterial);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 15, 16, bridgeEdgeMaterial);

			// rails
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 0, 1, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 15, 16, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);

			// sidewalks
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 1, 3, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 13, 15, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(x, x + 2, baseY, baseY + 1, 3, 13, bridgeDeck);
	}

	private void placeEWBridgePartAE(AbstractBlocks chunk, int x, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(x, x + 2, baseY - 1, baseY, 0, 16, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 0, 1, bridgeEdgeMaterial);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 15, 16, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(x, baseY + 1, 0, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x + 1, baseY + 1, 0, bridgeRailMaterial, BlockFace.WEST);
			chunk.setBlock(x, baseY + 1, 15, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x + 1, baseY + 1, 15, bridgeRailMaterial, BlockFace.WEST);

			// sidewalks
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 1, 3, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 13, 15, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(x, x + 2, baseY, baseY + 1, 3, 13, bridgeDeck);
	}

	private void placeEWBridgePartAW(AbstractBlocks chunk, int x, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(x, x + 2, baseY - 1, baseY, 0, 16, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 0, 1, bridgeEdgeMaterial);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 15, 16, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(x, baseY + 1, 0, bridgeRailMaterial, BlockFace.EAST);
			chunk.setBlock(x + 1, baseY + 1, 0, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x, baseY + 1, 15, bridgeRailMaterial, BlockFace.EAST);
			chunk.setBlock(x + 1, baseY + 1, 15, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);

			// sidewalks
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 1, 3, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 13, 15, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(x, x + 2, baseY, baseY + 1, 3, 13, bridgeDeck);
	}

	private void placeEWBridgePartBE(AbstractBlocks chunk, int x, int baseY) {
		if (inACity) {

			// edges
			chunk.setBlocks(x, x + 2, baseY, baseY + 2, 0, 1, bridgeEdgeMaterial);
			chunk.setBlocks(x, x + 2, baseY, baseY + 2, 15, 16, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(x, baseY + 2, 0, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x + 1, baseY + 2, 0, bridgeRailMaterial, BlockFace.WEST);
			chunk.setBlock(x, baseY + 2, 15, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x + 1, baseY + 2, 15, bridgeRailMaterial, BlockFace.WEST);

			// sidewalks
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 1, 3, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 13, 15, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 1, 3, bridgeSidewalk1Material);
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 13, 15, bridgeSidewalk1Material);
		}

		// pavement
		chunk.setBlocks(x, x + 2, baseY, baseY + 1, 3, 13, bridgeDeck, SlabType.DOUBLE);
	}

	private void placeEWBridgePartBW(AbstractBlocks chunk, int x, int baseY) {
		if (inACity) {

			// edges
			chunk.setBlocks(x, x + 2, baseY, baseY + 2, 0, 1, bridgeEdgeMaterial);
			chunk.setBlocks(x, x + 2, baseY, baseY + 2, 15, 16, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(x, baseY + 2, 0, bridgeRailMaterial, BlockFace.EAST);
			chunk.setBlock(x + 1, baseY + 2, 0, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);
			chunk.setBlock(x, baseY + 2, 15, bridgeRailMaterial, BlockFace.EAST);
			chunk.setBlock(x + 1, baseY + 2, 15, bridgeRailMaterial, BlockFace.EAST, BlockFace.WEST);

			// sidewalks
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 1, 3, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY, baseY + 1, 13, 15, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 1, 3, bridgeSidewalk1Material);
			chunk.setBlocks(x, x + 2, baseY + 1, baseY + 2, 13, 15, bridgeSidewalk1Material);
		}

		// pavement
		chunk.setBlocks(x, x + 2, baseY, baseY + 1, 3, 13, bridgeDeck, SlabType.DOUBLE);
	}

	private static final Material bridgeFootingMaterial = Material.OBSIDIAN;

	/**
	 * One bridge pylon. Everywhere but the End it runs from the sea bed (the lot's lowest planned height) up to
	 * the deck, as upstream drew it. The End has no sea bed — the "strait" a bridge crosses there is the void,
	 * and a pylon to a planned height simply stopped in mid-air (owner, 2026-09-17: "they either need to vanish
	 * or have each rest on obsidian as foundations"). So there each column of the pylon looks for real ground
	 * under itself: where an island passes below, it stands on an obsidian footing set into that ground; over
	 * open void there is no pylon at all, and the deck spans the gap unsupported, as an end city's bridges do.
	 */
	private void placeBridgeColumn(CityWorldGenerator generator, AbstractBlocks chunk, int x1, int x2, int baseY,
			int z1, int z2) {
		// CityWorld's own seas report the bed's height, so a pier from the chunk's lowest height reaches it. The
		// End's void and a vanilla-terrain world's river (reported at the water's surface) do not: there the pier
		// is sunk to whatever it finds, through air and water.
		if (generator.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.THE_END
				&& !generator.vanillaTerrain) {
			chunk.setBlocks(x1, x2, blockYs.getMinHeight(), baseY, z1, z2, bridgeEdgeMaterial);
			return;
		}
		for (int x = x1; x < x2; x++)
			for (int z = z1; z < z2; z++)
				// from under the deck's own cross beam, down to the bottom of the world
				for (int y = baseY - 2, water = Integer.MIN_VALUE; y >= generator.worldMinY; y--) {
					// (the water's top, as this lot sees it: it is drawn at its city's height, not the world's)
					if (water == Integer.MIN_VALUE && chunk.isWaterAt(x, y, z))
						water = y;
					if (!chunk.isEmpty(x, y, z) && !chunk.isWaterAt(x, y, z)) {
						if (masonryPiers(generator)) {
							// the riverside wall's stone brick (8.0; owner, 2026-12-18: "can we carry it through to
							// the bridge support parts as well?"): mossy by the water, now and then cracked
							int mossTo = (water == Integer.MIN_VALUE ? y : water) + 3;
							for (int yy = y; yy < baseY; yy++)
								chunk.setBlock(x, yy, z, pierBrick(chunk.getBlockX(x), yy, chunk.getBlockZ(z), mossTo));
							break;
						}
						chunk.setBlock(x, y, z, bridgeFootingMaterial);
						chunk.setBlocks(x, y + 1, baseY, z, bridgeEdgeMaterial);
						break;
					}
				}
	}

	/** Whether a bridge stands on stone-brick piers: a city on vanilla's land, in a world made with 8.0 or later. */
	private static boolean masonryPiers(CityWorldGenerator generator) {
		return generator.vanillaTerrain && generator.roadKinds
				&& generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.NORMAL;
	}

	/** A pier's brick, by place: as the riverside wall's ({@code CityWorldChunkGenerator.wallBrick}). */
	private static Material pierBrick(int x, int y, int z, int mossTo) {
		long h = (x * 73428767L) ^ (y * 912931L) ^ (z * 42317861L);
		h ^= h >>> 13;
		h *= 0x9E3779B97F4A7C15L;
		int roll = (int) ((h >>> 40) % 12);
		return y <= mossTo && roll < 6 ? Material.MOSSY_STONE_BRICKS
				: roll == 11 ? Material.CRACKED_STONE_BRICKS : Material.STONE_BRICKS;
	}

	private void placeWBridgeColumns(CityWorldGenerator generator, AbstractBlocks chunk, int baseY) {
		placeBridgeColumn(generator, chunk, 0, 1, baseY, 2, 4);
		placeBridgeColumn(generator, chunk, 0, 1, baseY, 12, 14);
	}

	private void placeEBridgeColumns(CityWorldGenerator generator, AbstractBlocks chunk, int baseY) {
		placeBridgeColumn(generator, chunk, 15, 16, baseY, 2, 4);
		placeBridgeColumn(generator, chunk, 15, 16, baseY, 12, 14);
	}

	private void placeNSBridgeCap(CityWorldGenerator generator, AbstractBlocks chunk, int z, int baseY, int topY) {
		if (inACity) {
			chunk.setBlocks(0, 16, baseY, topY - 1, z, z + 2,
					masonryPiers(generator) ? Material.STONE_BRICKS : retainingWallMaterial);
		}
	}

	private void placeNSBridgePartA(AbstractBlocks chunk, int z, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(0, 16, baseY - 1, baseY, z, z + 2, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(0, 1, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);
			chunk.setBlocks(15, 16, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);

			// rails
			chunk.setBlocks(0, 1, baseY + 1, baseY + 2, z, z + 2, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlocks(15, 16, baseY + 1, baseY + 2, z, z + 2, bridgeRailMaterial, BlockFace.NORTH,
					BlockFace.SOUTH);

			// sidewalks
			chunk.setBlocks(1, 3, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(13, 15, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(3, 13, baseY, baseY + 1, z, z + 2, bridgeDeck);
	}

	private void placeNSBridgePartAN(AbstractBlocks chunk, int z, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(0, 16, baseY - 1, baseY, z, z + 2, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(0, 1, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);
			chunk.setBlocks(15, 16, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(0, baseY + 1, z, bridgeRailMaterial, BlockFace.SOUTH);
			chunk.setBlock(0, baseY + 1, z + 1, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 1, z, bridgeRailMaterial, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 1, z + 1, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);

			// sidewalks
			chunk.setBlocks(1, 3, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(13, 15, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(3, 13, baseY, baseY + 1, z, z + 2, bridgeDeck);
	}

	private void placeNSBridgePartAS(AbstractBlocks chunk, int z, int baseY) {
		if (inACity) {

			// cross beam
			chunk.setBlocks(0, 16, baseY - 1, baseY, z, z + 2, bridgeEdgeMaterial);

			// edges
			chunk.setBlocks(0, 1, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);
			chunk.setBlocks(15, 16, baseY, baseY + 1, z, z + 2, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(0, baseY + 1, z, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(0, baseY + 1, z + 1, bridgeRailMaterial, BlockFace.NORTH);
			chunk.setBlock(15, baseY + 1, z, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 1, z + 1, bridgeRailMaterial, BlockFace.NORTH);

			// sidewalks
			chunk.setBlocks(1, 3, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(13, 15, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
		}

		// pavement
		chunk.setBlocks(3, 13, baseY, baseY + 1, z, z + 2, bridgeDeck);
	}

	private void placeNSBridgePartBN(AbstractBlocks chunk, int z, int baseY) {
		if (inACity) {

			// edges
			chunk.setBlocks(0, 1, baseY, baseY + 2, z, z + 2, bridgeEdgeMaterial);
			chunk.setBlocks(15, 16, baseY, baseY + 2, z, z + 2, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(0, baseY + 2, z, bridgeRailMaterial, BlockFace.SOUTH);
			chunk.setBlock(0, baseY + 2, z + 1, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 2, z, bridgeRailMaterial, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 2, z + 1, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);

			// sidewalks
			chunk.setBlocks(1, 3, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(13, 15, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(1, 3, baseY + 1, baseY + 2, z, z + 2, bridgeSidewalk1Material);
			chunk.setBlocks(13, 15, baseY + 1, baseY + 2, z, z + 2, bridgeSidewalk1Material);
		}

		// pavement
		chunk.setBlocks(3, 13, baseY, baseY + 1, z, z + 2, bridgeDeck, SlabType.DOUBLE);
	}

	private void placeNSBridgePartBS(AbstractBlocks chunk, int z, int baseY) {
		if (inACity) {

			// edges
			chunk.setBlocks(0, 1, baseY, baseY + 2, z, z + 2, bridgeEdgeMaterial);
			chunk.setBlocks(15, 16, baseY, baseY + 2, z, z + 2, bridgeEdgeMaterial);

			// rails
			chunk.setBlock(0, baseY + 2, z, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(0, baseY + 2, z + 1, bridgeRailMaterial, BlockFace.NORTH);
			chunk.setBlock(15, baseY + 2, z, bridgeRailMaterial, BlockFace.NORTH, BlockFace.SOUTH);
			chunk.setBlock(15, baseY + 2, z + 1, bridgeRailMaterial, BlockFace.NORTH);

			// sidewalks
			chunk.setBlocks(1, 3, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(13, 15, baseY, baseY + 1, z, z + 2, bridgeSidewalk2Material, SlabType.DOUBLE);
			chunk.setBlocks(1, 3, baseY + 1, baseY + 2, z, z + 2, bridgeSidewalk1Material);
			chunk.setBlocks(13, 15, baseY + 1, baseY + 2, z, z + 2, bridgeSidewalk1Material);
		}

		// pavement
		chunk.setBlocks(3, 13, baseY, baseY + 1, z, z + 2, bridgeDeck, SlabType.DOUBLE);
	}

	private void placeNBridgeColumns(CityWorldGenerator generator, AbstractBlocks chunk, int baseY) {
		placeBridgeColumn(generator, chunk, 2, 4, baseY, 0, 1);
		placeBridgeColumn(generator, chunk, 12, 14, baseY, 0, 1);
	}

	private void placeSBridgeColumns(CityWorldGenerator generator, AbstractBlocks chunk, int baseY) {
		placeBridgeColumn(generator, chunk, 2, 4, baseY, 15, 16);
		placeBridgeColumn(generator, chunk, 12, 14, baseY, 15, 16);
	}

	private void placeEWTunnelArch(CityWorldGenerator generator, AbstractBlocks chunk, int x, int baseY,
			Material shellMaterial, Material tileMaterial, Material ceilingMaterial) {
		chunk.setBlocks(x, baseY - 2, baseY + 4, 0, shellMaterial);

		chunk.setBlocks(x, baseY, baseY + 3, 1, tileMaterial);
		chunk.setBlocks(x, baseY + 3, baseY + 6, 1, shellMaterial);

		chunk.setBlocks(x, baseY + 3, baseY + 5, 2, tileMaterial);
		chunk.setBlocks(x, baseY + 5, baseY + 7, 2, shellMaterial);

		chunk.setBlocks(x, baseY + 5, baseY + 6, 3, tileMaterial);
		chunk.setBlocks(x, baseY + 6, baseY + 8, 3, shellMaterial);

		chunk.setBlocks(x, x + 1, baseY + 6, baseY + 7, 4, 12, tileMaterial);
		chunk.setBlocks(x, x + 1, baseY + 7, baseY + 8, 4, 12, shellMaterial);
		chunk.setBlocks(x, x + 1, baseY + 8, baseY + 9, 5, 11, shellMaterial);

		if (shellMaterial != tileMaterial) {
			chunk.setBlock(x, baseY + 6, 5, ceilingMaterial);
			chunk.setBlock(x, baseY + 6, 10, ceilingMaterial);
			chunk.airoutBlocks(generator, x, x + 1, baseY + 7, baseY + 8, 5, 11);
		}

		chunk.setBlocks(x, baseY + 5, baseY + 6, 12, tileMaterial);
		chunk.setBlocks(x, baseY + 6, baseY + 8, 12, shellMaterial);

		chunk.setBlocks(x, baseY + 3, baseY + 5, 13, tileMaterial);
		chunk.setBlocks(x, baseY + 5, baseY + 7, 13, shellMaterial);

		chunk.setBlocks(x, baseY, baseY + 3, 14, tileMaterial);
		chunk.setBlocks(x, baseY + 3, baseY + 6, 14, shellMaterial);

		chunk.setBlocks(x, baseY - 2, baseY + 4, 15, shellMaterial);
	}

	private void placeNSTunnelArch(CityWorldGenerator generator, AbstractBlocks chunk, int z, int baseY,
			Material shellMaterial, Material tileMaterial, Material ceilingMaterial) {
		chunk.setBlocks(0, baseY - 2, baseY + 4, z, shellMaterial);

		chunk.setBlocks(1, baseY, baseY + 3, z, tileMaterial);
		chunk.setBlocks(1, baseY + 3, baseY + 6, z, shellMaterial);

		chunk.setBlocks(2, baseY + 3, baseY + 5, z, tileMaterial);
		chunk.setBlocks(2, baseY + 5, baseY + 7, z, shellMaterial);

		chunk.setBlocks(3, baseY + 5, baseY + 6, z, tileMaterial);
		chunk.setBlocks(3, baseY + 6, baseY + 8, z, shellMaterial);

		chunk.setBlocks(4, 12, baseY + 6, baseY + 7, z, z + 1, tileMaterial);
		chunk.setBlocks(4, 12, baseY + 7, baseY + 8, z, z + 1, shellMaterial);
		chunk.setBlocks(5, 11, baseY + 8, baseY + 9, z, z + 1, shellMaterial);

		if (shellMaterial != tileMaterial) {
			chunk.setBlock(5, baseY + 6, z, ceilingMaterial);
			chunk.setBlock(10, baseY + 6, z, ceilingMaterial);
			chunk.airoutBlocks(generator, 5, 11, baseY + 7, baseY + 8, z, z + 1);
		}

		chunk.setBlocks(12, baseY + 5, baseY + 6, z, tileMaterial);
		chunk.setBlocks(12, baseY + 6, baseY + 8, z, shellMaterial);

		chunk.setBlocks(13, baseY + 3, baseY + 5, z, tileMaterial);
		chunk.setBlocks(13, baseY + 5, baseY + 7, z, shellMaterial);

		chunk.setBlocks(14, baseY, baseY + 3, z, tileMaterial);
		chunk.setBlocks(14, baseY + 3, baseY + 6, z, shellMaterial);

		chunk.setBlocks(15, baseY - 2, baseY + 4, z, shellMaterial);
	}

	/**
	 * A junction, a bend or an end of streets in a hill (8.0, worlds stamped 78): a vaulted chamber the width of the
	 * chunk, the tunnel's own arch at the mouth of each arm, a wall along each side no street leaves by, the roof
	 * over all of it.
	 */
	private void drawTunnelChamber(CityWorldGenerator generator, AbstractBlocks chunk, Surroundings roads, int baseY) {
		int top = baseY + 7;
		// the walls where no street goes
		for (int i = 0; i < chunk.width; i++) {
			if (!roads.toNorth()) {
				chunk.setBlocks(i, baseY - 2, top + 1, 0, tunnelWallMaterial);
				chunk.setBlocks(i, baseY, baseY + 3, 1, tunnelTileMaterial);
			}
			if (!roads.toSouth()) {
				chunk.setBlocks(i, baseY - 2, top + 1, 15, tunnelWallMaterial);
				chunk.setBlocks(i, baseY, baseY + 3, 14, tunnelTileMaterial);
			}
			if (!roads.toWest()) {
				chunk.setBlocks(0, baseY - 2, top + 1, i, tunnelWallMaterial);
				chunk.setBlocks(1, baseY, baseY + 3, i, tunnelTileMaterial);
			}
			if (!roads.toEast()) {
				chunk.setBlocks(15, baseY - 2, top + 1, i, tunnelWallMaterial);
				chunk.setBlocks(14, baseY, baseY + 3, i, tunnelTileMaterial);
			}
		}
		// the roof, with the tunnel's lights in it
		chunk.setBlocks(0, 16, top, top + 2, 0, 16, tunnelWallMaterial);
		for (int x = 3; x < 13; x += 4)
			for (int z = 3; z < 13; z += 4)
				chunk.setBlock(x + 1, top, z + 1, tunnelCeilingMaterial);
		// and the mouth of each arm in the tunnel's own shape, so it meets the next chunk's
		if (roads.toWest())
			placeEWTunnelArch(generator, chunk, 0, baseY, tunnelWallMaterial, tunnelTileMaterial, tunnelCeilingMaterial);
		if (roads.toEast())
			placeEWTunnelArch(generator, chunk, 15, baseY, tunnelWallMaterial, tunnelTileMaterial, tunnelCeilingMaterial);
		if (roads.toNorth())
			placeNSTunnelArch(generator, chunk, 0, baseY, tunnelWallMaterial, tunnelTileMaterial, tunnelCeilingMaterial);
		if (roads.toSouth())
			placeNSTunnelArch(generator, chunk, 15, baseY, tunnelWallMaterial, tunnelTileMaterial, tunnelCeilingMaterial);
	}

	private void placeRetainingWall(AbstractBlocks chunk, int x, int z, int baseY, int topY, BlockFace... facing) {
		chunk.setBlocks(x, baseY, topY + 1, z, retainingWallMaterial, facing);
		if (topY > baseY + fenceHeight)
			chunk.setBlocks(x, topY + 1, topY + fenceHeight + 1, z, retainingFenceMaterial, facing);
	}

	@Override
	public void generateBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, DataContext context,
			int platX, int platZ) {
		super.generateBlocks(generator, platmap, chunk, context, platX, platZ);
		sprinkleRoadSnow(generator, platmap, chunk, platX, platZ);
	}

	// Roads DO want biome soil on their exposed grass (a desert tunnel roof should be sand, not a green
	// stripe) — the pavement is non-grass so the pass skips it. But they keep owning their snow: the
	// graded tunnel-roof blend below, not a full biome blanket that would drown the traceable line.
	@Override
	protected boolean biomeGroundSnows() {
		return false;
	}

	// MODERN: roads own their snow (the base biome-ground pass leaves it to them). Two cases:
	// - Tunnel roof (a mountain sits over the road): the roof grass is bare while the snowy nature around
	//   it is white — a giveaway line. Snow it as a gradient: heavy on the outer band that faces nature
	//   (blends into the white) and sparse down the middle (a keen eye can still trace the road, as if
	//   warmth from the tunnel thinned it).
	// - Surface road: snow the grassy verges to match the snowy wild, but leave the pavement clear so the
	//   road stays readable.
	// Only on snowable solid ground (never ice), only where the biome is cold enough to snow at height.
	private void sprinkleRoadSnow(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX,
			int platZ) {
		if (!generator.isModernStyle())
			return;

		// the road's run: N-S or E-W. Its nature-facing sides are the edges perpendicular to that.
		SurroundingRoads roads = new SurroundingRoads(platmap, platX, platZ, true);
		boolean ns = roads.toNorth() && roads.toSouth();
		boolean ew = roads.toEast() && roads.toWest();
		int band = 3, w = chunk.width;
		int roofMin = generator.streetLevel + DataContext.FloorHeight * 2; // a genuine mountain roof
		for (int x = 0; x < w; x++)
			for (int z = 0; z < w; z++) {
				int ground = getBlockY(x, z);
				int emptyY = chunk.findLastEmptyBelow(x, ground + 5, z, ground - 4);
				int surfaceY = emptyY - 1;
				if (emptyY <= ground - 4 || !chunk.isEmpty(x, emptyY, z))
					continue;
				if (!chunk.coldEnoughToSnow(x, surfaceY + 1, z) || chunk.isEmpty(x, surfaceY, z)
						|| chunk.getActualBlock(x, surfaceY, z).getBlockData().canBeReplaced()
						|| chunk.isOfTypes(x, surfaceY, z, Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE))
					continue;

				double odds;
				int level;
				if (ground >= roofMin) {
					// tunnel roof — graded so the road stays traceable
					boolean edge;
					if (ns)
						edge = x < band || x >= w - band; // blend the E/W sides
					else if (ew)
						edge = z < band || z >= w - band; // blend the N/S sides
					else
						edge = x < band || x >= w - band || z < band || z >= w - band; // junction: all sides
					odds = edge ? Odds.oddsExceedinglyLikely : Odds.oddsSomewhatLikely;
					level = edge ? chunkOdds.getRandomInt(1, 2) : 1;
				} else {
					// surface road — snow the grassy verges to match the wild, leave the pavement clear
					if (!chunk.isOfTypes(x, surfaceY, z, Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
							Material.PODZOL))
						continue;
					odds = Odds.oddsExceedinglyLikely;
					level = chunkOdds.getRandomInt(1, 2);
				}
				if (chunkOdds.playOdds(odds))
					chunk.setBlock(x, emptyY, z, Material.SNOW, level);
			}
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {

		// random bits
		sewerCenterBit = chunkOdds.flipCoin();
		sewerNorthWestBias = chunkOdds.flipCoin();
		sewerNorthEastBias = chunkOdds.flipCoin();
		sewerSouthWestBias = chunkOdds.flipCoin();
		sewerSouthEastBias = chunkOdds.flipCoin();

		// compute offset to start of chunk
		int originX = chunk.getOriginX();
		int originZ = chunk.getOriginZ();

		// where do we start
		int base1Y = generator.streetLevel - DataContext.FloorHeight * 2 + 1;
		int sewerY = base1Y + 1;
		int base2Y = base1Y + DataContext.FloorHeight + 1;
		int pavementLevel = generator.streetLevel;
		boolean doSewer = generator.getSettings().includeSewers && inACity;

		// look around
		SurroundingRoads roads = new SurroundingRoads(platmap, platX, platZ, true);

		// a city stream under the street (CityWorld's own rivers, at street level, no sea beneath): a flat road on
		// over it like any other, the water put back under its deck below — upstream's bridge made a humpback over a
		// chunk dug down to bare ground for a stream across one corner of it
		// (a river covering most of the chunk is water the road bridges, as upstream's sea: owner, 2026-10-07, a road
		// running beside a wide river bridged the few blocks of it under one edge, and met nothing on the far side)
		boolean culvert = generator.shapeProvider.riverCrossesStreetAt(chunk.sectionX, chunk.sectionZ)
				&& !generator.shapeProvider.riverMostlyAt(chunk.sectionX, chunk.sectionZ)
				&& !generator.shapeProvider.seaBeneathAt(chunk.sectionX, chunk.sectionZ);
		if (culvert)
			doSewer = false;

		// what are we making? Over water a bridge; from 8.0 only on a clean straight run (bridgedOverWater), and any
		// other street over water (a crossing, a bend, a junction, a run that ends in water) flat on a low deck
		boolean overSea = !culvert && HeightInfo.getHeightsFast(generator, originX, originZ).isSea();
		if (overSea)
			doSewer = false;
		if (overSea && isBridge(generator, chunk.sectionX, chunk.sectionZ)) {

			// clear a little space
//			chunk.setLayer(pavementLevel, 4, Material.IRON_BLOCK);
			chunk.airoutLayer(generator, pavementLevel, 4); // @@@
			// over a river (CityWorld's own rivers): nothing of its banks left standing on the deck
			if (generator.shapeProvider.riverCrossesStreetAt(chunk.sectionX, chunk.sectionZ))
				chunk.airoutLayer(generator, pavementLevel + 4, 12);
			generateSurface(generator, chunk, false);

			// bridge to the east/west
			if (roads.toWest() && roads.toEast()) {

				// more bridge beside this one?
				boolean toWest = HeightInfo.getHeightsFast(generator, originX - chunk.width, originZ).isSea();
				boolean toEast = HeightInfo.getHeightsFast(generator, originX + chunk.width, originZ).isSea();

				if (toWest) {

					// tall span
					if (toEast) {
						placeWBridgeColumns(generator, chunk, pavementLevel + 5);
						placeEWBridgePartA(chunk, 0, pavementLevel + 5);
						placeEWBridgePartA(chunk, 2, pavementLevel + 5);
						placeEWBridgePartA(chunk, 4, pavementLevel + 5);
						placeEWBridgePartA(chunk, 6, pavementLevel + 5);
						placeEWBridgePartA(chunk, 8, pavementLevel + 5);
						placeEWBridgePartA(chunk, 10, pavementLevel + 5);
						placeEWBridgePartA(chunk, 12, pavementLevel + 5);
						placeEWBridgePartA(chunk, 14, pavementLevel + 5);
						placeEBridgeColumns(generator, chunk, pavementLevel + 5);

						// ramp down
					} else {
						placeEWBridgeCap(generator, chunk, 14, base1Y, pavementLevel + 1);
						placeEWBridgePartAE(chunk, 14, pavementLevel + 1);
						placeEWBridgePartBE(chunk, 12, pavementLevel + 1);
						placeEWBridgePartA(chunk, 10, pavementLevel + 2);
						placeEWBridgePartBE(chunk, 8, pavementLevel + 2);
						placeEWBridgePartA(chunk, 6, pavementLevel + 3);
						placeEWBridgePartBE(chunk, 4, pavementLevel + 3);
						placeEWBridgePartA(chunk, 2, pavementLevel + 4);
						placeEWBridgePartBE(chunk, 0, pavementLevel + 4);
						placeWBridgeColumns(generator, chunk, pavementLevel + 4);
					}

				} else {

					// ramp up
					if (toEast) {
						placeEWBridgeCap(generator, chunk, 0, base1Y, pavementLevel + 1);
						placeEWBridgePartAW(chunk, 0, pavementLevel + 1);
						placeEWBridgePartBW(chunk, 2, pavementLevel + 1);
						placeEWBridgePartA(chunk, 4, pavementLevel + 2);
						placeEWBridgePartBW(chunk, 6, pavementLevel + 2);
						placeEWBridgePartA(chunk, 8, pavementLevel + 3);
						placeEWBridgePartBW(chunk, 10, pavementLevel + 3);
						placeEWBridgePartA(chunk, 12, pavementLevel + 4);
						placeEWBridgePartBW(chunk, 14, pavementLevel + 4);
						placeEBridgeColumns(generator, chunk, pavementLevel + 4);

						// short span
					} else {
						placeEWBridgeCap(generator, chunk, 0, base1Y, pavementLevel + 1);
						placeEWBridgePartAW(chunk, 0, pavementLevel + 1);
						placeEWBridgePartBW(chunk, 2, pavementLevel + 1);
						placeEWBridgePartA(chunk, 4, pavementLevel + 2);
						placeEWBridgePartA(chunk, 6, pavementLevel + 2);
						placeEWBridgePartA(chunk, 8, pavementLevel + 2);
						placeEWBridgePartA(chunk, 10, pavementLevel + 2);
						placeEWBridgePartBE(chunk, 12, pavementLevel + 1);
						placeEWBridgePartAE(chunk, 14, pavementLevel + 1);
						placeEWBridgeCap(generator, chunk, 14, base1Y, pavementLevel + 1);
					}
				}

			} else if (roads.toNorth() && roads.toSouth()) {

				// more bridge beside this one?
				boolean toNorth = HeightInfo.getHeightsFast(generator, originX, originZ - chunk.width).isSea();
				boolean toSouth = HeightInfo.getHeightsFast(generator, originX, originZ + chunk.width).isSea();

				if (toNorth) {

					// tall span
					if (toSouth) {
						placeNBridgeColumns(generator, chunk, pavementLevel + 5);
						placeNSBridgePartA(chunk, 0, pavementLevel + 5);
						placeNSBridgePartA(chunk, 2, pavementLevel + 5);
						placeNSBridgePartA(chunk, 4, pavementLevel + 5);
						placeNSBridgePartA(chunk, 6, pavementLevel + 5);
						placeNSBridgePartA(chunk, 8, pavementLevel + 5);
						placeNSBridgePartA(chunk, 10, pavementLevel + 5);
						placeNSBridgePartA(chunk, 12, pavementLevel + 5);
						placeNSBridgePartA(chunk, 14, pavementLevel + 5);
						placeSBridgeColumns(generator, chunk, pavementLevel + 5);

						// ramp down
					} else {
						placeNSBridgeCap(generator, chunk, 14, base1Y, pavementLevel + 1);
						placeNSBridgePartAS(chunk, 14, pavementLevel + 1);
						placeNSBridgePartBS(chunk, 12, pavementLevel + 1);
						placeNSBridgePartA(chunk, 10, pavementLevel + 2);
						placeNSBridgePartBS(chunk, 8, pavementLevel + 2);
						placeNSBridgePartA(chunk, 6, pavementLevel + 3);
						placeNSBridgePartBS(chunk, 4, pavementLevel + 3);
						placeNSBridgePartA(chunk, 2, pavementLevel + 4);
						placeNSBridgePartBS(chunk, 0, pavementLevel + 4);
						placeNBridgeColumns(generator, chunk, pavementLevel + 4);
					}

				} else {

					// ramp up
					if (toSouth) {
						placeNSBridgeCap(generator, chunk, 0, base1Y, pavementLevel + 1);
						placeNSBridgePartAN(chunk, 0, pavementLevel + 1);
						placeNSBridgePartBN(chunk, 2, pavementLevel + 1);
						placeNSBridgePartA(chunk, 4, pavementLevel + 2);
						placeNSBridgePartBN(chunk, 6, pavementLevel + 2);
						placeNSBridgePartA(chunk, 8, pavementLevel + 3);
						placeNSBridgePartBN(chunk, 10, pavementLevel + 3);
						placeNSBridgePartA(chunk, 12, pavementLevel + 4);
						placeNSBridgePartBN(chunk, 14, pavementLevel + 4);
						placeSBridgeColumns(generator, chunk, pavementLevel + 4);

						// short span
					} else {
						placeNSBridgeCap(generator, chunk, 0, base1Y, pavementLevel + 1);
						placeNSBridgePartAN(chunk, 0, pavementLevel + 1);
						placeNSBridgePartBN(chunk, 2, pavementLevel + 1);
						placeNSBridgePartA(chunk, 4, pavementLevel + 2);
						placeNSBridgePartA(chunk, 6, pavementLevel + 2);
						placeNSBridgePartA(chunk, 8, pavementLevel + 2);
						placeNSBridgePartA(chunk, 10, pavementLevel + 2);
						placeNSBridgePartBS(chunk, 12, pavementLevel + 1);
						placeNSBridgePartAS(chunk, 14, pavementLevel + 1);
						placeNSBridgeCap(generator, chunk, 14, base1Y, pavementLevel + 1);
					}
				}
			}

			// draw a bridge bits
			// bridge to the east/west
			if (inACity && lamps) {
				if (roads.toWest() && roads.toEast()) {
					if (HeightInfo.getHeightsFast(generator, originX - chunk.width, originZ).isSea()
							&& HeightInfo.getHeightsFast(generator, originX + chunk.width, originZ).isSea()) {

						// lights please
						generateLightPost(generator, chunk, context, pavementLevel + 6, 7, 0);
						generateLightPost(generator, chunk, context, pavementLevel + 6, 8, 15);
					}

				} else if (roads.toNorth() && roads.toSouth()) {
					if (HeightInfo.getHeightsFast(generator, originX, originZ - chunk.width).isSea()
							&& HeightInfo.getHeightsFast(generator, originX, originZ + chunk.width).isSea()) {

						// lights please
						generateLightPost(generator, chunk, context, pavementLevel + 6, 0, 7);
						generateLightPost(generator, chunk, context, pavementLevel + 6, 15, 8);
					}
				}
			}

			// the street's centre line and kerbs, carried over the bridge (7.4)
			if (roads.toWest() && roads.toEast())
				dressBridge(chunk, true, pavementLevel, pavementLevel + 6);
			else if (roads.toNorth() && roads.toSouth())
				dressBridge(chunk, false, pavementLevel, pavementLevel + 6);

			// not a happy place?
			if (roadsDecay(generator)) {
				destroyLot(generator, pavementLevel + 5, pavementLevel + 7, generator.roadDecayIntensity());
				// (8.2) which was one small hole at most, in one chunk of a bridge in two: a highway's bridge in an
				// Apocalypse was as good as new (measured 2026-12-30: 20 cells changed in seven chunks)
				if (roads.toWest() && roads.toEast() || roads.toNorth() && roads.toSouth())
					me.daddychurchill.CityWorld.worldgen.HighwayRuin.street(generator, chunk, chunkX, chunkZ,
							roads.toWest() && roads.toEast(), pavementLevel, pavementLevel + 6);
			}

			// half as likely in the middle of the road
			generateEntities(generator, chunk, pavementLevel + 6);

		} else {

			int sidewalkLevel = getSidewalkLevel(generator);
			boolean doingTunnel = blockYs.getMaxHeight() > pavementLevel + tunnelHeight + 1;
			// a junction, a bend or an end in the hill (8.0, stamp 78): a chamber with every arm open. Before, the
			// tunnel ran east to west wherever a street went both ways and north to south only where it did not, so a
			// street crossing in the hill met a wall (worldgen/CountryHighways lays highways through hills the grid's
			// own tunnels cross)
			boolean chamber = generator.roadKinds && inACity && !(roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth())
					&& !(roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast());

			// clear out a bit and draw pavement
			if (doingTunnel && chamber) {
				chunk.airoutBlocks(generator, roads.toWest() ? 0 : 1, roads.toEast() ? 16 : 15, pavementLevel + 1, pavementLevel + 8,
						roads.toNorth() ? 0 : 1, roads.toSouth() ? 16 : 15);
			} else if (!doingTunnel) {
				// (a pavement level with the road, a kind's `flush`, is still a street cleared to walk along)
				if (inACity) {
					flattenLot(generator, chunk, 4);
					chunk.airoutLayer(generator, pavementLevel + 1);
				}
			} else {
				if (roads.toWest() && roads.toEast()) {
					if (inACity) {

						// carve out the tunnel
						chunk.airoutBlocks(generator, 0, 16, pavementLevel + 1, pavementLevel + 7, 2, 14);
					} else {
						chunk.airoutBlocks(generator, 0, 16, pavementLevel + 1, pavementLevel + 4, 3, 13);
						chunk.airoutBlocks(generator, 0, 16, pavementLevel + 4, 5, 11);
						chunk.pepperBlocks(0, 16, pavementLevel + 5, 5, 11, chunkOdds,
								generator.shapeProvider.findAtmosphereMaterialAt(generator, pavementLevel + 5));
					}
				} else if (roads.toNorth() && roads.toSouth()) {
					if (inACity) {

						// carve out the tunnel
						chunk.airoutBlocks(generator, 2, 14, pavementLevel + 1, pavementLevel + 7, 0, 16);
					} else {
						chunk.airoutBlocks(generator, 3, 13, pavementLevel + 1, pavementLevel + 4, 0, 16);
						chunk.airoutBlocks(generator, 5, 11, pavementLevel + 4, 0, 16);
						chunk.pepperBlocks(5, 11, pavementLevel + 5, 0, 16, chunkOdds,
								generator.shapeProvider.findAtmosphereMaterialAt(generator, pavementLevel + 5));
					}
				}
			}

			// a street over water (8.0): the banks and their trees off it first, as a bridge's are
			if (overSea && !doingTunnel)
				chunk.airoutLayer(generator, pavementLevel, 4);

			// now the bottom bit
			paveRoadLot(generator, chunk, pavementLevel, doingTunnel);
			if (overSea && !doingTunnel)
				deckOverWater(generator, chunk, roads, pavementLevel, sidewalkLevel);

			// a narrow road (8.0): where its roadway, its verges and its pavements lie; null for the street as it was
			byte[] lay = doingTunnel || overSea ? null : layStreet(generator, platmap, platX, platZ, roads);
			laid = lay;

			// sidewalk corners
			paveSidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, 0, sidewalkWidth, doingTunnel);
			paveSidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, chunk.width - sidewalkWidth, chunk.width,
					doingTunnel);
			paveSidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel, 0, sidewalkWidth,
					doingTunnel);
			paveSidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel,
					chunk.width - sidewalkWidth, chunk.width, doingTunnel);

			// sidewalk edges
			if (!roads.toWest())
				paveSidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, sidewalkWidth,
						chunk.width - sidewalkWidth, doingTunnel);
			if (!roads.toEast())
				paveSidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel, sidewalkWidth,
						chunk.width - sidewalkWidth, doingTunnel);
			if (!roads.toNorth())
				paveSidewalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, sidewalkLevel, 0,
						sidewalkWidth, doingTunnel);
			if (!roads.toSouth())
				paveSidewalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, sidewalkLevel,
						chunk.width - sidewalkWidth, chunk.width, doingTunnel);
			// the road mod's kerb along every sidewalk edge that meets the road
			// (8.2) and round a roundabout's ring, where the kerb is one with corner pieces (Macaw's has none)
			boolean kerbs = kit != null && kit.kerb != null && markings && inACity && !doingTunnel
					&& (!roundaboutRoad || stamp82 && kerbTurns()) && sidewalkLevel == pavementLevel + 1 && lay == null;
			if (kerbs && !stamp82)
				drawKerbs(chunk, roads, sidewalkLevel);

			// crosswalks?
			if (inACity) {
				calculateCrosswalks(roads);

				// draw the crosswalk bits
				generateNSCrosswalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel, 0,
						sidewalkWidth, crosswalkNorth, doingTunnel);
				generateNSCrosswalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel,
						chunk.width - sidewalkWidth, chunk.width, crosswalkSouth, doingTunnel);
				generateWECrosswalk(generator, chunk, 0, sidewalkWidth, pavementLevel, sidewalkWidth,
						chunk.width - sidewalkWidth, crosswalkWest, doingTunnel);
				generateWECrosswalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, pavementLevel,
						sidewalkWidth, chunk.width - sidewalkWidth, crosswalkEast, doingTunnel);
			}
			// (8.2, worlds stamped 82) the kerbs after the street's arms are paved: the corner squares' kerb
			// stones stand on the arms, which the crosswalk pass above lays, and over water there was nothing under
			// them yet, so a street by the shore had no kerb at its chunks' ends (owner's screenshots, 2026-12-27:
			// "some gaps in the kerb")
			if (kerbs && stamp82) {
				drawKerbs(chunk, roads, sidewalkLevel);
				shapeKerbs(chunk, sidewalkLevel);
			}

			// tunnel walls please
			if (doingTunnel && chamber) {
				doSewer = false;
				drawTunnelChamber(generator, chunk, roads, pavementLevel + 1);
			} else if (doingTunnel) {
				doSewer = false;

				// tunnel to the east/west
				if (roads.toWest() && roads.toEast()) {
					if (inACity) {

						// place the arches
						placeEWTunnelArch(generator, chunk, 0, pavementLevel + 1, tunnelWallMaterial,
								tunnelWallMaterial, tunnelWallMaterial);
						for (int x = 1; x < chunk.width - 1; x++) {
							placeEWTunnelArch(generator, chunk, x, pavementLevel + 1, tunnelWallMaterial,
									tunnelTileMaterial, tunnelCeilingMaterial);
						}
						placeEWTunnelArch(generator, chunk, 15, pavementLevel + 1, tunnelWallMaterial,
								tunnelWallMaterial, tunnelWallMaterial);
					}

				} else if (roads.toNorth() && roads.toSouth()) {
					if (inACity) {

						// place the arches
						placeNSTunnelArch(generator, chunk, 0, pavementLevel + 1, tunnelWallMaterial,
								tunnelWallMaterial, tunnelWallMaterial);
						for (int z = 1; z < chunk.width - 1; z++) {
							placeNSTunnelArch(generator, chunk, z, pavementLevel + 1, tunnelWallMaterial,
									tunnelTileMaterial, tunnelCeilingMaterial);
						}
						placeNSTunnelArch(generator, chunk, 15, pavementLevel + 1, tunnelWallMaterial,
								tunnelWallMaterial, tunnelWallMaterial);
					}
				}

				// retaining walls please
			} else if (blockYs.getMaxHeight() > pavementLevel + 1) {
				if (inACity && chamber) {

					// a junction or a bend cut into the hill (8.0): a wall along each side no street leaves by
					chunk.airoutBlocks(generator, 0, 16, pavementLevel + 2, pavementLevel + tunnelHeight + 2, 0, 16);
					for (int i = 0; i < chunk.width; i++) {
						if (!roads.toNorth())
							placeRetainingWall(chunk, i, 0, pavementLevel + 1, generator.getFarBlockY(originX + i, originZ - 1),
									BlockFace.EAST, BlockFace.WEST);
						if (!roads.toSouth())
							placeRetainingWall(chunk, i, 15, pavementLevel + 1, generator.getFarBlockY(originX + i, originZ + 16),
									BlockFace.EAST, BlockFace.WEST);
						if (!roads.toWest())
							placeRetainingWall(chunk, 0, i, pavementLevel + 1, generator.getFarBlockY(originX - 1, originZ + i),
									BlockFace.NORTH, BlockFace.SOUTH);
						if (!roads.toEast())
							placeRetainingWall(chunk, 15, i, pavementLevel + 1, generator.getFarBlockY(originX + 16, originZ + i),
									BlockFace.NORTH, BlockFace.SOUTH);
					}
				} else if (inACity) {

					// wall to the east/west
					if (roads.toWest() && roads.toEast()) {

						// carve out the tunnel
						chunk.airoutBlocks(generator, 0, 16, pavementLevel + 2, pavementLevel + tunnelHeight + 2, 0,
								16);

						// walls please, this will find the Y the hard way since we are looking at the
						// next chunk over
						for (int x = 0; x < chunk.width; x++) {
							placeRetainingWall(chunk, x, 0, pavementLevel + 1,
									generator.getFarBlockY(originX + x, originZ - 1), BlockFace.EAST, BlockFace.WEST);
							placeRetainingWall(chunk, x, 15, pavementLevel + 1,
									generator.getFarBlockY(originX + x, originZ + 16), BlockFace.EAST, BlockFace.WEST);
						}
					} else if (roads.toNorth() && roads.toSouth()) {

						// carve out the tunnel
						chunk.airoutBlocks(generator, 0, 16, pavementLevel + 2, pavementLevel + tunnelHeight + 2, 0,
								16);

						// walls please, this will find the Y the hard way since we are looking at the
						// next chunk over
						for (int z = 0; z < chunk.width; z++) {
							placeRetainingWall(chunk, 0, z, pavementLevel + 1,
									generator.getFarBlockY(originX - 1, originZ + z), BlockFace.NORTH, BlockFace.SOUTH);
							placeRetainingWall(chunk, 15, z, pavementLevel + 1,
									generator.getFarBlockY(originX + 16, originZ + z), BlockFace.NORTH,
									BlockFace.SOUTH);
						}
					}
				}

//				int offset = inACity ? 2 : 1;
//				
//				// wall to the east/west
//				if (roads.toWest() && roads.toEast()) {
//					
//					// carve out the tunnel
//					chunk.airoutBlocks(generator, 0, 16, pavementLevel + offset, pavementLevel + tunnelHeight + 2, 0, 16);
//					
//					// walls please, this will find the Y the hard way since we are looking at the next chunk over
//					for (int x = 0; x < chunk.width; x++) {
//						placeRetainingWall(chunk, x, 0, pavementLevel + 1, generator.getFarBlockY(originX + x, originZ - 1));
//						placeRetainingWall(chunk, x, 15, pavementLevel + 1, generator.getFarBlockY(originX + x, originZ + 16));
//					}
//				} else if (roads.toNorth() && roads.toSouth()) {
//
//					// carve out the tunnel
//					chunk.airoutBlocks(generator, 0, 16, pavementLevel + offset, pavementLevel + tunnelHeight + 2, 0, 16);
//
//					// walls please, this will find the Y the hard way since we are looking at the next chunk over
//					for (int z = 0; z < chunk.width; z++) {
//						placeRetainingWall(chunk, 0, z, pavementLevel + 1, generator.getFarBlockY(originX - 1, originZ + z));
//						placeRetainingWall(chunk, 15, z, pavementLevel + 1, generator.getFarBlockY(originX + 16, originZ + z));
//					}
//				}

				// stuff that only can happen outside of tunnels and bridges
			} else {

				// round things out (a narrow road's bend is rounded where its roadway is: layStreet)
				if (lay != null) {
				} else if (!roads.toWest() && roads.toEast() && !roads.toNorth() && roads.toSouth())
					generateRoundedOut(generator, context, chunk, sidewalkWidth, sidewalkWidth, false, false);
				else if (!roads.toWest() && roads.toEast() && roads.toNorth() && !roads.toSouth())
					generateRoundedOut(generator, context, chunk, sidewalkWidth, chunk.width - sidewalkWidth - 4, false,
							true);
				else if (roads.toWest() && !roads.toEast() && !roads.toNorth() && roads.toSouth())
					generateRoundedOut(generator, context, chunk, chunk.width - sidewalkWidth - 4, sidewalkWidth, true,
							false);
				else if (roads.toWest() && !roads.toEast() && roads.toNorth() && !roads.toSouth())
					generateRoundedOut(generator, context, chunk, chunk.width - sidewalkWidth - 4,
							chunk.width - sidewalkWidth - 4, true, true);
				// (8.2) the kerb along a bend's rounded corner
				if (kerbs && stamp82 && roads.getNeighborCount() == 2
						&& !(roads.toNorth() && roads.toSouth()) && !(roads.toWest() && roads.toEast())) {
					kerbCurve(chunk, sidewalkLevel);
					shapeKerbs(chunk, sidewalkLevel);
				}
			}

			// crosswalks?
			calculateCrosswalks(roads);

//			// center bit
//			chunk.setClay(sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel, sidewalkWidth, chunk.width - sidewalkWidth, pavementColor);

			// draw the crosswalk bits
			generateNSCrosswalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel, 0,
					sidewalkWidth, crosswalkNorth, doingTunnel);
			generateNSCrosswalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel,
					chunk.width - sidewalkWidth, chunk.width, crosswalkSouth, doingTunnel);
			generateWECrosswalk(generator, chunk, 0, sidewalkWidth, pavementLevel, sidewalkWidth,
					chunk.width - sidewalkWidth, crosswalkWest, doingTunnel);
			generateWECrosswalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, pavementLevel,
					sidewalkWidth, chunk.width - sidewalkWidth, crosswalkEast, doingTunnel);

			if (inACity && markings && !roundaboutRoad) {
				// lines on the road (Ed's TODO since 2011): a dashed centre line down a straight stretch, two on and two
				// off so it runs on unbroken from chunk to chunk; junctions keep their crosswalks instead. After the second
				// paving of the crosswalk arms just above, which would wipe the dashes at each end
				if (roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast()) {
					if (kit != null && kit.hasLine()) {
						// the mod's edge-dashed line in column 7, its stripe on the column's east edge (facing south turns
						// the texture's west-edge stripe to the east), so it lies on the road's centre line between 7 and 8
						for (int z = 0; z < chunk.width; z++)
							kit.line(chunk, 7, pavementLevel, z, true);
						if (kit.manhole != null && chunkOdds.playOdds(0.33))
							chunk.setBlock(10, pavementLevel, 8, kit.manhole);
					} else
						for (int z = 0; z < chunk.width; z += 4)
							chunk.setBlocks(7, 9, pavementLevel, z, z + 2, linesMat);
				} else if (roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth()) {
					if (kit != null && kit.hasLine()) {
						for (int x = 0; x < chunk.width; x++) // stripe on row 7's south edge: the centre line
							kit.line(chunk, x, pavementLevel, 7, false);
						if (kit.manhole != null && chunkOdds.playOdds(0.33))
							chunk.setBlock(8, pavementLevel, 10, kit.manhole);
					} else
						for (int x = 0; x < chunk.width; x += 4)
							chunk.setBlocks(x, x + 2, pavementLevel, 7, 9, linesMat);
				}
			}

			// a narrow road's verges and the pavement that steps out to meet it, over the full-width paving, its
			// crossings and its lines (which stay where the roadway still is)
			if (lay != null)
				drawVerges(generator, chunk, lay, pavementLevel, sidewalkLevel);
			if (lay != null && laidDual)
				drawDual(generator, chunk, context, lay, pavementLevel, sidewalkLevel);

			// a pedestrian market street (cities.marketStreets, 7.4): the roadway paved over at the sidewalk's level from
			// one side to the other, covering its lines and kerbs, so the street is one floor for the stalls and the
			// cars stop at its junctions
			if (inACity && !roundaboutRoad && !doingTunnel && sidewalkLevel == pavementLevel + 1
					&& me.daddychurchill.CityWorld.worldgen.Spawns.pedestrianStreet(generator, this, chunkX, chunkZ)) {
				Material paving = me.daddychurchill.CityWorld.Support.Palettes.pickWorld(generator,
						me.daddychurchill.CityWorld.Support.Palettes.Part.STREET_PEDESTRIAN, sidewalkMat);
				boolean alongX = roads.toWest() && roads.toEast();
				// a slab paving is laid whole in the two rows along each kerb, where the stalls stand and their
				// customers with them, a step up from the walk down the middle
				boolean slab = paving.getBlockState()
						.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE);
				for (int a = 0; a < chunk.width; a++)
					for (int b = sidewalkWidth; b < chunk.width - sidewalkWidth; b++) {
						int x = alongX ? a : b, z = alongX ? b : a;
						boolean stallRow = b < sidewalkWidth + 2 || b >= chunk.width - sidewalkWidth - 2;
						if (stallRow && slab)
							chunk.setBlocks(x, x + 1, sidewalkLevel, z, z + 1, paving,
									net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
						else
							chunk.setBlock(x, sidewalkLevel, z, paving); // over a kerb lip too
					}
			}

			// decay please
			if (roadsDecay(generator)) {

				// center bit
				decayRoad(chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel, sidewalkWidth,
						chunk.width - sidewalkWidth);

				// road to the whatever
				if (roads.toNorth())
					decayRoad(chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel, 0, sidewalkWidth);
				if (roads.toSouth())
					decayRoad(chunk, sidewalkWidth, chunk.width - sidewalkWidth, pavementLevel,
							chunk.width - sidewalkWidth, chunk.width);
				if (roads.toWest())
					decayRoad(chunk, 0, sidewalkWidth, pavementLevel, sidewalkWidth, chunk.width - sidewalkWidth);
				if (roads.toEast())
					decayRoad(chunk, chunk.width - sidewalkWidth, chunk.width, pavementLevel, sidewalkWidth,
							chunk.width - sidewalkWidth);

				// sidewalk corners
				decaySidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, 0, sidewalkWidth);
				decaySidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, chunk.width - sidewalkWidth,
						chunk.width);
				decaySidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel, 0,
						sidewalkWidth);
				decaySidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel,
						chunk.width - sidewalkWidth, chunk.width);

				// sidewalk edges
				if (!roads.toWest())
					decaySidewalk(generator, chunk, 0, sidewalkWidth, sidewalkLevel, sidewalkWidth,
							chunk.width - sidewalkWidth);
				if (!roads.toEast())
					decaySidewalk(generator, chunk, chunk.width - sidewalkWidth, chunk.width, sidewalkLevel,
							sidewalkWidth, chunk.width - sidewalkWidth);
				if (!roads.toNorth())
					decaySidewalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, sidewalkLevel, 0,
							sidewalkWidth);
				if (!roads.toSouth())
					decaySidewalk(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, sidewalkLevel,
							chunk.width - sidewalkWidth, chunk.width);

			}

			// tunnel please
			if (blockYs.getMaxHeight() > pavementLevel + tunnelHeight + 1) {
				doSewer = false;

				// tunnel to the east/west
				if (inACity) {
					if (roads.toWest() && roads.toEast()) {
						chunk.setBlock(3, pavementLevel + 8, 8, context.lightMat);
						chunk.setBlock(12, pavementLevel + 8, 7, context.lightMat);
					} else if (roads.toNorth() && roads.toSouth()) {
						chunk.setBlock(8, pavementLevel + 8, 3, context.lightMat);
						chunk.setBlock(7, pavementLevel + 8, 12, context.lightMat);
					}
				}

				// add nature on top — but in MODERN don't line the tunnel roof with CityWorld's
				// biome-agnostic oak/birch/pine (they read as wrong-species tree lines tracing the road
				// through jungles/savannas). Lay the grass/snow surface, then scatter a few biome-right
				// trees so the roof blends into the surrounding mountain wild instead of a bald strip.
				boolean modernRoof = generator.isModernStyle();
				generateSurface(generator, chunk, !modernRoof);
				if (modernRoof)
					scatterRoofTrees(generator, chunk);

				// decay tunnels please! (Ed's TODO — the road inside was decaying, its tunnel never did)
				if ((inACity || generator.flatWalls) && roadsDecay(generator))
					decayTunnel(chunk, pavementLevel, roads.toWest() && roads.toEast(), context.lightMat);

				// stuff that only can happen outside of tunnels and bridges
			} else {

				// light posts
				if (inACity) {
					// (a dual carriageway is lit from its median, and has no pavement for a post or a sign)
					boolean lightPostNW = lamps && !laidDual && generateLightPost(generator, chunk, context, sidewalkLevel, sidewalkWidth - 1,
							sidewalkWidth - 1);
					boolean lightPostSE = lamps && !laidDual && generateLightPost(generator, chunk, context, sidewalkLevel,
							chunk.width - sidewalkWidth, chunk.width - sidewalkWidth);

					// put signs up?
					if (generator.getSettings().includeNamedRoads) {

						// if we haven't calculated crosswalks yet do so
						calculateCrosswalks(roads);

						// add the signs
						if (lightPostNW && (crosswalkNorth || crosswalkWest))
							generateStreetSign(generator, chunk, sidewalkLevel, sidewalkWidth - 1, sidewalkWidth - 1);
						if (lightPostSE && (crosswalkSouth || crosswalkEast))
							generateStreetSign(generator, chunk, sidewalkLevel, chunk.width - sidewalkWidth,
									chunk.width - sidewalkWidth);
					}
				}

				// overhead lines down a street of a district with poles (7.4: a mod's utility pole, its arm and wire)
				if (inACity && !laidDual)
					drawUtilityLine(generator, chunk, platmap, platX, platZ, roads, sidewalkLevel);

				// traffic lights at a junction (7.4: a mod's signal head, hung on its post)
				if (inACity && signals && !roadsDecay(generator))
					drawTrafficLights(generator, chunk, platmap, platX, platZ, roads, sidewalkLevel);

				// the road mod's signs: stop at a T, dead end, a speed limit on a straight, the town's board at its edge
				if (inACity && !laidDual && (signKit != null || me.daddychurchill.CityWorld.worldgen.PoleSigns.any()))
					generateRoadSigns(generator, chunk, platmap, platX, platZ, roads, sidewalkLevel);

				// a rope bridge between two towers across this street, if the platmap's one is here (Apocalypse)
				if (inACity)
					FinishedBuildingLot.drawStreetRope(generator, platmap, chunk, platX, platZ);

				// a vehicle parked at the kerb, if one of the platmap's few is on this street (Immersive Vehicles)
				if (inACity && !laidDual)
					parkStreetVehicle(generator, chunk, platmap, platX, platZ, roads, pavementLevel + 1);

				// a boulevard's trees, two to a pavement in every chunk of its street (cities.boulevards, 7.4)
				if (inACity && !laidDual)
					plantBoulevard(generator, chunk, roads, laidVerge() > 0 ? pavementLevel : sidewalkLevel);

				// half as likely in the middle of the road
				generateEntities(generator, chunk, inACity ? pavementLevel + 1 : sidewalkLevel);
			}
		}

		// the stream under a flat road: its water back where the paving's base filled it
		if (culvert)
			for (int x = 0; x < 16; x++)
				for (int z = 0; z < 16; z++) {
					int water = generator.shapeProvider.riverWaterAt(originX + x, originZ + z);
					if (water == me.daddychurchill.CityWorld.worldgen.RiverNetwork.NONE)
						continue;
					int bed = generator.shapeProvider.findBlockY(generator, originX + x, originZ + z);
					chunk.setBlocks(x, x + 1, bed + 1, Math.min(water, pavementLevel - 1) + 1, z, z + 1, Material.WATER);
				}

		// sewer?
		if (doSewer) {

			// defaults
			boolean superConnected = chunkOdds.playOdds(Odds.oddsPrettyLikely);
			boolean vaultNorthWest = false;
			boolean vaultSouthWest = false;
			boolean vaultNorthEast = false;
			boolean vaultSouthEast = false;
			boolean centerNorth = !roads.toNorth();
			boolean centerSouth = !roads.toSouth();
			boolean centerWest = !roads.toWest();
			boolean centerEast = !roads.toEast();

			// empty out the sewer
			chunk.airoutLayer(generator, base1Y, base2Y - base1Y);
//			Material emptyMaterial = getAirMaterial(generator, sewerY - 1);

			// draw the floor of the sewer
			chunk.setBlocks(0, 16, sewerY - 1, sewerY, 0, 16, chunkOdds, sewerFloor, sewerCeiling);
			chunk.airoutBlocks(generator, crossDitchEdge, chunk.width - crossDitchEdge, sewerY - 1, sewerY,
					crossDitchEdge, chunk.width - crossDitchEdge);

			// corner bits
			chunk.setBlocks(0, 6, sewerY, base2Y, 0, 1, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(0, 1, sewerY, base2Y, 1, 6, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(10, 16, sewerY, base2Y, 0, 1, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(15, 16, sewerY, base2Y, 1, 6, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(0, 6, sewerY, base2Y, 15, 16, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(0, 1, sewerY, base2Y, 10, 15, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(10, 16, sewerY, base2Y, 15, 16, chunkOdds, sewerWall, sewerFloor);
			chunk.setBlocks(15, 16, sewerY, base2Y, 10, 15, chunkOdds, sewerWall, sewerFloor);

			// cross beams
			chunk.setBlocks(6, 10, base2Y - 1, base2Y, 0, 1, chunkOdds, sewerCeiling, sewerWall);
			chunk.setBlocks(6, 10, base2Y - 1, base2Y, 15, 16, chunkOdds, sewerCeiling, sewerWall);
			chunk.setBlocks(0, 1, base2Y - 1, base2Y, 6, 10, chunkOdds, sewerCeiling, sewerWall);
			chunk.setBlocks(15, 16, base2Y - 1, base2Y, 6, 10, chunkOdds, sewerCeiling, sewerWall);

			// cardinal directions known walls and ditches
			if (!superConnected && !roads.toNorth()) {
				chunk.setBlocks(5, 11, sewerY, base2Y, 0, 1, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(5, 11, base2Y - 1, base2Y, 1, 2, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.airoutBlocks(generator, 7, 9, sewerY - 1, sewerY, 0, 7);
			}
			if (!superConnected && !roads.toSouth()) {
				chunk.setBlocks(5, 11, sewerY, base2Y, 15, 16, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(5, 11, base2Y - 1, base2Y, 14, 15, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.airoutBlocks(generator, 7, 9, sewerY - 1, sewerY, 9, 16);
			}
			if (!superConnected && !roads.toWest()) {
				chunk.setBlocks(0, 1, sewerY, base2Y, 5, 11, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(1, 2, base2Y - 1, base2Y, 5, 11, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.airoutBlocks(generator, 0, 7, sewerY - 1, sewerY, 7, 9);
			}
			if (!superConnected && !roads.toEast()) {
				chunk.setBlocks(15, 16, sewerY, base2Y, 5, 11, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(14, 15, base2Y - 1, base2Y, 5, 11, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.airoutBlocks(generator, 9, 16, sewerY - 1, sewerY, 7, 9);
			}

			// show our bias
			if (roads.toNorth()) {
				vaultNorthWest = sewerNorthWestBias;
				vaultNorthEast = sewerNorthEastBias;
			}
			if (roads.toSouth()) {
				vaultSouthWest = sewerSouthWestBias;
				vaultSouthEast = sewerSouthEastBias;
			}
			if (roads.toWest()) {
				vaultNorthWest = sewerNorthWestBias;
				vaultSouthWest = sewerSouthWestBias;
			}
			if (roads.toEast()) {
				vaultNorthEast = sewerNorthEastBias;
				vaultSouthEast = sewerSouthEastBias;
			}

			// make sure there is a way down
			if (roads.toNorth() && roads.toWest()) {
				vaultNorthWest = true;
			}

			// figure out the center
			if (!(vaultNorthWest && vaultNorthEast && vaultSouthWest && vaultSouthEast)) {
				centerNorth = sewerCenterBit || (vaultNorthWest && vaultNorthEast);
				centerSouth = sewerCenterBit || (vaultSouthWest && vaultSouthEast);
				centerWest = sewerCenterBit || (vaultNorthWest && vaultSouthWest);
				centerEast = sewerCenterBit || (vaultNorthEast && vaultSouthEast);
			}

			// show the vaults
			if (vaultNorthWest) {
				chunk.setBlocks(4, 5, sewerY, base2Y - 1, 1, 4, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(1, 4, sewerY, base2Y - 1, 4, 5, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(1, 6, base2Y - 1, base2Y, 1, 6, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.setBlocks(1, 6, base2Y - 1, base2Y, 1, 2, chunkOdds, sewerCeiling, sewerWall);
				chunk.setBlocks(1, 2, base2Y - 1, base2Y, 2, 6, chunkOdds, sewerCeiling, sewerWall);
			}
			if (vaultSouthWest) {
				chunk.setBlocks(4, 5, sewerY, base2Y - 1, 12, 15, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(1, 4, sewerY, base2Y - 1, 11, 12, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(1, 6, base2Y - 1, base2Y, 10, 15, sewerCeiling);
			} else {
				chunk.setBlocks(1, 6, base2Y - 1, base2Y, 14, 15, chunkOdds, sewerCeiling, sewerWall);
				chunk.setBlocks(1, 2, base2Y - 1, base2Y, 10, 14, chunkOdds, sewerCeiling, sewerWall);
			}
			if (vaultNorthEast) {
				chunk.setBlocks(11, 12, sewerY, base2Y - 1, 1, 4, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(12, 15, sewerY, base2Y - 1, 4, 5, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(10, 15, base2Y - 1, base2Y, 1, 6, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.setBlocks(10, 15, base2Y - 1, base2Y, 1, 2, chunkOdds, sewerCeiling, sewerWall);
				chunk.setBlocks(14, 15, base2Y - 1, base2Y, 2, 6, chunkOdds, sewerCeiling, sewerWall);
			}
			if (vaultSouthEast) {
				chunk.setBlocks(11, 12, sewerY, base2Y - 1, 12, 15, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(12, 15, sewerY, base2Y - 1, 11, 12, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(10, 15, base2Y - 1, base2Y, 10, 15, chunkOdds, sewerCeiling, sewerWall);
			} else {
				chunk.setBlocks(10, 15, base2Y - 1, base2Y, 14, 15, chunkOdds, sewerCeiling, sewerWall);
				chunk.setBlocks(14, 15, base2Y - 1, base2Y, 10, 14, chunkOdds, sewerCeiling, sewerWall);
			}

			// show the center center
			if (centerNorth) {
				chunk.setBlocks(4, 12, sewerY, base2Y - 1, 4, 5, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(3, 13, base2Y - 1, base2Y, 3, 6, chunkOdds, sewerCeiling, sewerWall);
			}
			if (centerSouth) {
				chunk.setBlocks(4, 12, sewerY, base2Y - 1, 11, 12, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(3, 13, base2Y - 1, base2Y, 10, 13, chunkOdds, sewerCeiling, sewerWall);
			}
			if (centerWest) {
				chunk.setBlocks(4, 5, sewerY, base2Y - 1, 4, 12, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(3, 6, base2Y - 1, base2Y, 3, 13, chunkOdds, sewerCeiling, sewerWall);
			}
			if (centerEast) {
				chunk.setBlocks(11, 12, sewerY, base2Y - 1, 4, 12, chunkOdds, sewerWall, sewerFloor);
				chunk.setBlocks(10, 13, base2Y - 1, base2Y, 3, 13, chunkOdds, sewerCeiling, sewerWall);
			}

			// ceiling please
			chunk.setBlocks(0, 16, base2Y, base2Y + 1, 0, 16, chunkOdds, sewerCeiling, sewerWall);

			// show our bias
			if (roads.toNorth()) {
				vaultNorthWest = sewerNorthWestBias;
				vaultNorthEast = sewerNorthEastBias;
			}
			if (roads.toSouth()) {
				vaultSouthWest = sewerSouthWestBias;
				vaultSouthEast = sewerSouthEastBias;
			}
			if (roads.toWest()) {
				vaultNorthWest = sewerNorthWestBias;
				vaultSouthWest = sewerSouthWestBias;
			}
			if (roads.toEast()) {
				vaultNorthEast = sewerNorthEastBias;
				vaultSouthEast = sewerSouthEastBias;
			}

			// make sure there is a way down
			if (roads.toNorth() && roads.toWest()) {
				vaultNorthWest = true;

				// place the manhole
				chunk.setBlock(3, pavementLevel, 2, Material.ACACIA_TRAPDOOR, BlockFace.EAST, Half.TOP);
				// (8.2) no kerb stone over the lid: it could not be opened (owner's screenshot, 2026-12-27)
				if (kit != null && kit.kerb != null && chunk.isType(3, pavementLevel + 1, 2, kit.kerb))
					chunk.setBlock(3, pavementLevel + 1, 2, Material.AIR);

				// ladder
				chunk.setLadder(3, sewerY, pavementLevel, 2, BlockFace.WEST); // fixed
			}

			// figure out the center
			if (!(vaultNorthWest && vaultNorthEast && vaultSouthWest && vaultSouthEast)) {
				centerNorth = sewerCenterBit || (vaultNorthWest && vaultNorthEast);
				centerSouth = sewerCenterBit || (vaultSouthWest && vaultSouthEast);
				centerWest = sewerCenterBit || (vaultNorthWest && vaultSouthWest);
				centerEast = sewerCenterBit || (vaultNorthEast && vaultSouthEast);
			}

			Material fluidMaterial = generator.oreProvider.fluidFluidMaterial;

			// cardinal directions known walls and ditches
			// static water (prevent cross-chunk domino effect)
			if (superConnected || roads.toNorth()) {
				chunk.setBlocks(7, 9, sewerY - 1, 0, 2, fluidMaterial);
			}
			if (superConnected || roads.toSouth()) {
				chunk.setBlocks(7, 9, sewerY - 1, 14, 16, fluidMaterial);
			}
			if (superConnected || roads.toWest()) {
				chunk.setBlocks(0, 2, sewerY - 1, 7, 9, fluidMaterial);
			}
			if (superConnected || roads.toEast()) {
				chunk.setBlocks(14, 16, sewerY - 1, 7, 9, fluidMaterial);
			}

			// flowing water
			boolean wasDoPhysics = chunk.setDoPhysics(true);
			try {
				if (superConnected || roads.toNorth()) {
					chunk.setBlock(8, sewerY - 1, 2, fluidMaterial);
					generateEntryVines(chunk, base2Y - 1, BlockFace.NORTH, 6, 1, 7, 1, 8, 1, 9, 1);
				}
				if (superConnected || roads.toSouth()) {
					chunk.setBlock(7, sewerY - 1, 13, fluidMaterial);
					generateEntryVines(chunk, base2Y - 1, BlockFace.SOUTH, 6, 14, 7, 14, 8, 14, 9, 14);
				}
				if (superConnected || roads.toWest()) {
					chunk.setBlock(2, sewerY - 1, 7, fluidMaterial);
					generateEntryVines(chunk, base2Y - 1, BlockFace.WEST, 1, 6, 1, 7, 1, 8, 1, 9);
				}
				if (superConnected || roads.toEast()) {
					chunk.setBlock(13, sewerY - 1, 8, fluidMaterial);
					generateEntryVines(chunk, base2Y - 1, BlockFace.EAST, 14, 6, 14, 7, 14, 8, 14, 9);
				}
			} finally {
				chunk.setDoPhysics(wasDoPhysics);
			}

			// add the various doors
			if (vaultNorthWest) {
				generateDoor(chunk, 4, sewerY, 1, BlockFace.EAST_NORTH_EAST);
				generateDoor(chunk, 1, sewerY, 4, BlockFace.SOUTH_SOUTH_WEST);
			}
			if (vaultNorthEast) {
				generateDoor(chunk, 11, sewerY, 1, BlockFace.WEST_NORTH_WEST);
				generateDoor(chunk, 14, sewerY, 4, BlockFace.SOUTH_SOUTH_EAST);
			}
			if (vaultSouthWest) {
				generateDoor(chunk, 1, sewerY, 11, BlockFace.NORTH_NORTH_WEST);
				generateDoor(chunk, 4, sewerY, 14, BlockFace.EAST_SOUTH_EAST);
			}
			if (vaultSouthEast) {
				generateDoor(chunk, 14, sewerY, 11, BlockFace.NORTH_NORTH_EAST);
				generateDoor(chunk, 11, sewerY, 14, BlockFace.WEST_SOUTH_WEST);
			}

			// we might put down a plank... or maybe not...
			boolean placedPlank = false;
			Trees trees = new Trees(chunkOdds);
			Material woodSlab = trees.getRandomWoodSlab();

			// fancy up the center walls?
			if (centerNorth) {
				generateDoor(chunk, 10, sewerY, 4, BlockFace.NORTH_NORTH_EAST);
				chunk.setBlock(7, sewerY, 4, Material.COBBLESTONE, SlabType.TOP);
				chunk.setBlock(8, sewerY, 4, Material.COBBLESTONE, SlabType.TOP);
			} else if (!placedPlank && roads.toNorth() && chunkOdds.flipCoin()) {
				placedPlank = true;
				chunk.setBlocks(6, 10, sewerY, 5, 6, woodSlab);
			}
			if (centerSouth) {
				generateDoor(chunk, 5, sewerY, 11, BlockFace.SOUTH_SOUTH_WEST);
				chunk.setBlock(7, sewerY, 11, Material.COBBLESTONE, SlabType.TOP);
				chunk.setBlock(8, sewerY, 11, Material.COBBLESTONE, SlabType.TOP);
			} else if (!placedPlank && roads.toSouth() && chunkOdds.flipCoin()) {
				placedPlank = true;
				chunk.setBlocks(6, 10, sewerY, 10, 11, woodSlab);
			}
			if (centerWest) {
				generateDoor(chunk, 4, sewerY, 5, BlockFace.WEST_NORTH_WEST);
				chunk.setBlock(4, sewerY, 7, Material.COBBLESTONE, SlabType.TOP);
				chunk.setBlock(4, sewerY, 8, Material.COBBLESTONE, SlabType.TOP);
			} else if (!placedPlank && roads.toWest() && chunkOdds.flipCoin()) {
				placedPlank = true;
				chunk.setBlocks(5, 6, sewerY, 6, 10, woodSlab);
			}
			if (centerEast) {
				generateDoor(chunk, 11, sewerY, 10, BlockFace.EAST_SOUTH_EAST);
				chunk.setBlock(11, sewerY, 7, Material.COBBLESTONE, SlabType.TOP);
				chunk.setBlock(11, sewerY, 8, Material.COBBLESTONE, SlabType.TOP);
			} else if (!placedPlank && roads.toEast() && chunkOdds.flipCoin()) {
				placedPlank = true;
				chunk.setBlocks(10, 11, sewerY, 6, 10, woodSlab);
			}

			// populate the vaults
			if (vaultNorthWest) {
				if (!(roads.toNorth() && roads.toWest())) // special case for manholes
					generateTreat(generator, chunk, 2, sewerY, 2);
			}
			if (vaultNorthEast) {
				generateTreat(generator, chunk, 13, sewerY, 2);
			}
			if (vaultSouthWest) {
				generateTreat(generator, chunk, 2, sewerY, 13);
			}
			if (vaultSouthEast) {
				generateTreat(generator, chunk, 13, sewerY, 13);
			}
			if (centerNorth && centerSouth && centerWest && centerEast) {

				// look carefully, these are actually different
				switch (chunkOdds.getRandomInt(4)) {
				case 1:
					generateTreat(generator, chunk, 6, sewerY, 6);
					generateTrick(generator, chunk, 9, sewerY, 9);
					break;
				case 2:
					generateTreat(generator, chunk, 9, sewerY, 6);
					generateTrick(generator, chunk, 6, sewerY, 9);
					break;
				case 3:
					generateTreat(generator, chunk, 6, sewerY, 9);
					generateTrick(generator, chunk, 9, sewerY, 6);
					break;
				default:
					generateTreat(generator, chunk, 9, sewerY, 9);
					generateTrick(generator, chunk, 6, sewerY, 6);
					break;
				}
			} else {
				if (centerNorth) {
					if (vaultNorthWest && !vaultNorthEast)
						generateTrick(generator, chunk, 6, sewerY, 2);
					else if (vaultNorthEast && !vaultNorthWest)
						generateTrick(generator, chunk, 9, sewerY, 2);
				}
				if (centerSouth) {
					if (vaultSouthWest && !vaultSouthEast)
						generateTrick(generator, chunk, 6, sewerY, 13);
					else if (vaultSouthEast && !vaultSouthWest)
						generateTrick(generator, chunk, 9, sewerY, 13);
				}
				if (centerWest) {
					if (vaultNorthWest && !vaultSouthWest)
						generateTrick(generator, chunk, 2, sewerY, 6);
					else if (vaultSouthWest && !vaultNorthWest)
						generateTrick(generator, chunk, 2, sewerY, 9);
				}
				if (centerEast) {
					if (vaultNorthEast && !vaultSouthEast)
						generateTrick(generator, chunk, 13, sewerY, 6);
					else if (vaultSouthEast && !vaultNorthEast)
						generateTrick(generator, chunk, 13, sewerY, 9);
				}
			}

			// now the vines
			for (int i = 2; i < 14; i++) {
				generateHangingVine(chunk, base2Y - 1, BlockFace.NORTH, i, 2, i, 1);
//				generateHangingVine(chunk, base2Y - 1, Direction.Vine.NORTH, i, 5, i, 4);
//				generateHangingVine(chunk, base2Y - 1, Direction.Vine.SOUTH, i, 10, i, 11);
				generateHangingVine(chunk, base2Y - 1, BlockFace.SOUTH, i, 13, i, 14);

				generateHangingVine(chunk, base2Y - 1, BlockFace.WEST, 2, i, 1, i);
//				generateHangingVine(chunk, base2Y - 1, Direction.Vine.WEST, 5, i, 4, i);
//				generateHangingVine(chunk, base2Y - 1, Direction.Vine.EAST, 10, i, 11, i);
				generateHangingVine(chunk, base2Y - 1, BlockFace.EAST, 13, i, 14, i);
			}
		}

		// a dropped kerb wherever this road runs past a car park's open side or a schematic's driveway: the pavement
		// there is surfaced like the road (lowered to road level for a car park, kept at its height with a slab
		// ramp at the kerb for a build whose own ground sits at pavement height), so cars and players roll in
		dropKerbs(generator, platmap, chunk, platX, platZ);

		// an airship over this street (cities.lots.streetAirships, 7.4): this chunk's half of it
		drawStreetAirship(generator, platmap, chunk, platX, platZ);
	}

	/**
	 * The airship that flies along one of this district's streets, if it has one: {x, z, alongX} of its first
	 * (west or north) chunk, in the platmap's own cells. A share of the city's districts ({@code
	 * cities.lots.streetAirships}; owner, 2026-11-30: "rare airships over city too please"), in a standing world
	 * made with 7.4. The wild's airship is sited over two wild chunks before a city is laid, and a road or a quay
	 * laid later takes one half of it, so a built-up world had none whole. This one needs no ground of its own: it
	 * flies over two road chunks in a row, which a street has plenty of, and a street is as wide as a ship with its
	 * screens out. Worked out from the seed and the district's place alone, from the district's own lots as
	 * planned, so both chunks under it agree.
	 */
	public static int[] streetAirship(CityWorldGenerator generator, PlatMap platmap, double share) {
		// (a district of the city: the roads that cross wild land are not streets)
		if (share <= 0.0 || platmap.context == null
				|| platmap.context instanceof me.daddychurchill.CityWorld.Context.NatureContext)
			return null;
		long h = generator.getWorldSeed() ^ (platmap.originX * 0x9E3779B97F4A7C15L) ^ (platmap.originZ * 0xC2B2AE3D27D4EB4FL)
				^ 0x53484950L;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		if ((h >>> 11) * 0x1.0p-53 >= share)
			return null;
		// every pair of city road chunks end to end along a street
		java.util.List<int[]> pairs = new java.util.ArrayList<>();
		for (int x = 0; x < PlatMap.Width; x++)
			for (int z = 0; z < PlatMap.Width; z++) {
				if (!cityRoad(platmap, x, z))
					continue;
				if (cityRoad(platmap, x + 1, z) && !cityRoad(platmap, x, z - 1) && !cityRoad(platmap, x, z + 1)
						&& !cityRoad(platmap, x + 1, z - 1) && !cityRoad(platmap, x + 1, z + 1))
					pairs.add(new int[] { x, z, 1 });
				if (cityRoad(platmap, x, z + 1) && !cityRoad(platmap, x - 1, z) && !cityRoad(platmap, x + 1, z)
						&& !cityRoad(platmap, x - 1, z + 1) && !cityRoad(platmap, x + 1, z + 1))
					pairs.add(new int[] { x, z, 0 });
			}
		if (pairs.isEmpty())
			return null;
		return pairs.get((int) Math.floorMod(h >>> 3, (long) pairs.size()));
	}

	/** A stretch of street on the level: not a tunnel under a hill (the ship would be in the hill), not a ramp. */
	private static boolean cityRoad(PlatMap platmap, int x, int z) {
		return platmap.inBounds(x, z) && platmap.getLot(x, z) instanceof RoadLot road && road.inACity
				&& road.blockYs != null && road.blockYs.getMaxHeight() <= platmap.generator.streetLevel + 2;
	}

	private void drawStreetAirship(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
		if (!generator.buildingKinds || generator.decaysBuildings()
				|| !generator.getSettings().includeAirborneStructures)
			return;
		int[] ship = streetAirship(generator, platmap, generator.getSettings().cities.lots().streetAirships());
		if (ship == null)
			return;
		boolean alongX = ship[2] == 1;
		boolean first = platX == ship[0] && platZ == ship[1];
		boolean second = alongX ? platX == ship[0] + 1 && platZ == ship[1] : platX == ship[0] && platZ == ship[1] + 1;
		if (!first && !second)
			return;
		// everything from the first chunk's dice, in one order, so the halves meet
		Odds shipOdds = platmap.getChunkOddsGenerator(platmap.originX + ship[0], platmap.originZ + ship[1]);
		int keelY = generator.streetLevel + 46 + shipOdds.getRandomInt(40);
		keelY = Math.min(keelY, chunk.height - 40);
		String name = me.daddychurchill.CityWorld.Plats.Nature.AirshipLot.NAMES[shipOdds
				.getRandomInt(me.daddychurchill.CityWorld.Plats.Nature.AirshipLot.NAMES.length)];
		if (first)
			generator.reportLocation("airship", "Airship " + name, chunk, alongX ? 2 : 1, alongX ? 1 : 2);
		generator.structureInAirProvider.generateAirship(generator, chunk, keelY, alongX, second, shipOdds);
	}

	// MODERN: a sparse scatter of biome-right trees across a tunnel roof (the mountain surface above the
	// road), so it reads as part of the surrounding wild rather than a bald corridor. Nothing in a desert.
	private void scatterRoofTrees(CityWorldGenerator generator, RealBlocks chunk) {
		CoverageType[] trees = BiomeTrees.forZone(ClimateZone.at(generator, chunkX, chunkZ));
		if (trees.length == 0)
			return;
		int count = chunkOdds.getRandomInt(1, 3); // 1-3 per chunk — sparse
		for (int i = 0; i < count; i++) {
			int x = chunkOdds.getRandomInt(1, 14);
			int z = chunkOdds.getRandomInt(1, 14);
			int surfaceY = getBlockY(x, z);
			// on the hill over the tunnel, never in it: at the mouth the land is no higher than the bore, and a
			// tree was planted on the roadway inside (owner, 2026-12-16: "getting trees in tunnels?")
			if (surfaceY > generator.streetLevel + tunnelHeight + 2 && !chunk.isEmpty(x, surfaceY, z)
					&& chunk.isEmpty(x, surfaceY + 1, z))
				generator.coverProvider.generateRandomCoverage(generator, chunk, x, surfaceY + 1, z, trees);
		}
	}

	private void pepperPlants(CityWorldGenerator generator, SupportBlocks chunk, int x1, int x2, int y, int z1, int z2,
			double chances, Material manMade, boolean doingFolage, boolean doingTunnel) {
		boolean modern = generator.isModernStyle();
		// MODERN: plant sparse, biome-right roadside trees instead of CityWorld's biome-agnostic
		// oak/birch (which lined roads with the wrong species through jungles/savannas).
		CoverageType[] roadTrees = modern ? BiomeTrees.forZone(ClimateZone.at(generator, chunkX, chunkZ)) : null;
		for (int x = x1; x < x2; x++) {
			for (int z = z1; z < z2; z++) {
				if (doingFolage & chunkOdds.playOdds(chances)) {
					if (!chunk.isEmpty(x, y, z) & chunk.isEmpty(x, y + 1, z)) {
						generator.coverProvider.makePlantable(generator, chunk, x, y, z);
						if (!doingTunnel) {
							if (modern) {
								// grass/plant base, no CityWorld trees
								generator.surfaceProvider.generateSurface(generator, this, chunk, x, y, z, false);
								// a sparse avenue of the right species — not a wall
								if (roadTrees.length > 0 && chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
									generator.coverProvider.generateRandomCoverage(generator, chunk, x, y + 1, z,
											roadTrees);
							} else {
								generator.surfaceProvider.generateSurface(generator, this, chunk, x, y, z, true);
							}
						}
					}
				} else {
					chunk.setBlock(x, y, z, manMade);
				}
			}
		}
	}

	private void paveRoadArea(CityWorldGenerator generator, SupportBlocks chunk, int x1, int x2, int y, int z1,
			int z2, boolean doingFolage, boolean doingTunnel) {
		if (inACity)
			if (surfaceMix != null) {
				long seed = generator.getWorldSeed();
				for (int x = x1; x < x2; x++)
					for (int z = z1; z < z2; z++)
						chunk.setBlock(x, y, z, surfaceMix.at(seed, chunk.getBlockX(x), chunk.getBlockZ(z)));
			} else if (kit != null)
				chunk.setBlocks(x1, x2, y, z1, z2, kit.surface);
			else if (pavementIsClay)
				chunk.setBlocks(x1, x2, y, z1, z2, pavementClay);
			else
				chunk.setBlocks(x1, x2, y, z1, z2, pavementMat);
		else if (dirtroadIsClay)
			chunk.setBlocks(x1, x2, y, z1, z2, dirtroadClay);
		else {
//				pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsLikely, 
//						doingFolage ? Material.BONE_BLOCK : Material.DIAMOND_BLOCK, doingTunnel);
			pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsVeryLikely, dirtroadMat, doingFolage,
					doingTunnel);
		}
//		
//		
//			else if (doingFolage) 
////				pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsSomewhatLikely, dirtroadMat, doingTunnel);
//				pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsSomewhatLikely, Material.BONE_BLOCK, doingTunnel);
//			else
////				chunk.setBlocks(x1, x2, y, z1, z2, dirtroadMat);
//				chunk.setBlocks(x1, x2, y, z1, z2, Material.DIAMOND_BLOCK);
	}

	/** The city road surface this world paves with: what a car park that meets the road should be made of. */
	public static Material cityPavement(CityWorldGenerator generator) {
		Material m = generator.materialProvider.itemsMaterialListFor_Roads.getNthMaterial(0, Material.WHITE_TERRACOTTA);
		return m == Material.WHITE_TERRACOTTA ? pavementClay : m;
	}

	/**
	 * What a car park or a drive that opens onto this road is paved in (8.0), from its road kind
	 * ({@code worldgen/RoadKinds}: the kind's {@code parking}, else the paved blocks of its surface); null where the
	 * kind gives none, or the world lays no kinds (a world made before 8.0), and the car park is
	 * {@link #cityPavement} as it always was.
	 */
	public me.daddychurchill.CityWorld.worldgen.RoadKinds.Surface parkingSurface() {
		return road == null ? null : road.parking();
	}

	/**
	 * How much this road counts for when a car park meets several (8.0): a highway before a main road before a side
	 * street, then the wider roadway first.
	 */
	private int importance() {
		int level = me.daddychurchill.CityWorld.worldgen.RoadKinds.HIGHWAY.equals(tierName) ? 2
				: me.daddychurchill.CityWorld.worldgen.RoadKinds.MAIN.equals(tierName) ? 1 : 0;
		int width = road == null ? me.daddychurchill.CityWorld.worldgen.RoadKinds.FULL_WIDTH
				: me.daddychurchill.CityWorld.worldgen.RoadKinds.FULL_WIDTH - 2 * road.verge();
		return level * 64 + width;
	}

	/**
	 * What the lot at {@code platX, platZ} — a car park, one chunk of a bigger one — is paved in (8.0, a world that
	 * lays road kinds): the {@link #parkingSurface} of the road it opens onto. Every chunk of the lot answers alike:
	 * the lot is the chunks of its own kind joined to it side by side in the platmap, and of every road beside any of
	 * them the one that counts most ({@link #importance}), then the one furthest north, then west, is the one. Null:
	 * that road's kind gives none, there is no such road, or the world lays no kinds; {@link #cityPavement} then.
	 * Reads this platmap's own plan only.
	 */
	public static me.daddychurchill.CityWorld.worldgen.RoadKinds.Surface parkingFor(CityWorldGenerator generator,
			PlatMap platmap, int platX, int platZ) {
		RoadLot road = parkingRoad(generator, platmap, platX, platZ);
		return road == null ? null : road.parkingSurface();
	}

	/** The road a car park's paving goes by ({@link #parkingFor}), or null. */
	public static RoadLot parkingRoad(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
		if (!generator.roadKinds || !platmap.inBounds(platX, platZ))
			return null;
		PlatLot self = platmap.getLot(platX, platZ);
		if (self == null)
			return null;
		Class<?> kind = self.getClass();
		boolean[] seen = new boolean[PlatMap.Width * PlatMap.Width];
		java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
		todo.add(new int[] { platX, platZ });
		seen[platX * PlatMap.Width + platZ] = true;
		RoadLot best = null;
		int[][] sides = { { 0, -1 }, { 0, 1 }, { 1, 0 }, { -1, 0 } };
		while (!todo.isEmpty()) {
			int[] at = todo.poll();
			for (int[] s : sides) {
				int nx = at[0] + s[0], nz = at[1] + s[1];
				if (!platmap.inBounds(nx, nz) || seen[nx * PlatMap.Width + nz])
					continue;
				PlatLot lot = platmap.getLot(nx, nz);
				if (lot instanceof RoadLot road) {
					if (best == null || road.importance() > best.importance()
							|| road.importance() == best.importance() && (road.chunkZ < best.chunkZ
									|| road.chunkZ == best.chunkZ && road.chunkX < best.chunkX))
						best = road;
				} else if (lot != null && lot.getClass() == kind) {
					seen[nx * PlatMap.Width + nz] = true;
					todo.add(new int[] { nx, nz });
				}
			}
		}
		return best;
	}

	/**
	 * The block of a cell of a car park or a drive (8.0): {@code surface}'s there (a mix laid cell by cell, as a road
	 * of it is), or {@code fallback} where it is null.
	 */
	public static Material parkingAt(CityWorldGenerator generator,
			me.daddychurchill.CityWorld.worldgen.RoadKinds.Surface surface, Material fallback, int blockX, int blockZ) {
		return surface == null ? fallback : surface.at(generator.getWorldSeed(), blockX, blockZ);
	}

	/**
	 * Whether a drive may join this road here: not where it is a bridge (its deck or a ramp, with a parapet along
	 * its side and the deck above the street's level) and not in a tunnel. A gas station's forecourt was paved up
	 * to the side of a bridge and the bridge's parapet cut open for it (owner, 2026-12-19). For drawing: a bridge
	 * is told by the whole run of street over the water, which reads other platmaps' plans.
	 */
	public boolean takesDrives(CityWorldGenerator generator) {
		if (!inACity || roundaboutRoad)
			return true;
		return blockYs.getMaxHeight() <= generator.streetLevel + tunnelHeight + 1
				&& !isBridge(generator, chunkX, chunkZ);
	}

	private void dropKerbs(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
		if (!inACity)
			return; // outside town the verge is already at road level
		if (!takesDrives(generator))
			return; // a bridge keeps its parapet, a tunnel its wall
		int street = generator.streetLevel;
		Material surface = kit != null ? kit.surface : pavementIsClay ? pavementClay : pavementMat; // what the road itself is
		int[][] sides = { { 0, -1 }, { 0, 1 }, { 1, 0 }, { -1, 0 } }; // N S E W: where the neighbour lies
		BlockFace[] toward = { BlockFace.SOUTH, BlockFace.NORTH, BlockFace.WEST, BlockFace.EAST }; // its side we are on
		for (int s = 0; s < 4; s++) {
			int nx = platX + sides[s][0], nz = platZ + sides[s][1];
			if (!platmap.inBounds(nx, nz))
				continue;
			PlatLot lot = platmap.getLot(nx, nz);
			boolean[] open = lot == null ? null : lot.roadOpening(generator, toward[s]);
			if (open == null)
				continue;
			// (a pavement level with the road, a kind's `flush`, has no height to keep)
			boolean raised = lot.roadOpeningRaised(generator) && getSidewalkLevel(generator) > street;
			// A forecourt across a pavement of slabs is laid in the road's own slab where its surface has one
			// (<surface>_slab, by name), level with the pavement either side. Laid in the full block it stood half
			// a step proud of the pavement, a pad of road on the path (owner, 2026-11-28, of a church's path and
			// a fire station's bays: "the outside road/path looks weird not connecting right").
			Material flush = raised && sidewalkMat.getBlockState()
					.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE)
							? me.daddychurchill.CityWorld.Support.RoadKit.slabOf(surface) : null;
			// An opening that reaches the sidewalk's end takes the corner square beside it too, and every column
			// is cleared as deep as the sidewalk goes — a bend's rounded corner (generateRoundedOut) stands one
			// cell further in than the straight sidewalk, and the owner's car parks met it as a stepped kerb in
			// their mouth with a one-block strip of road behind it (2026-11-11). The corner square's columns stop
			// at the square, never nibbling the sidewalk along the other edge.
			boolean[] cells = java.util.Arrays.copyOf(open, 16);
			if (open[sidewalkWidth])
				for (int a = 0; a < sidewalkWidth; a++)
					cells[a] = true;
			if (open[15 - sidewalkWidth])
				for (int a = 16 - sidewalkWidth; a < 16; a++)
					cells[a] = true;
			for (int along = 0; along < 16; along++) {
				if (!cells[along])
					continue;
				boolean cornerColumn = along < sidewalkWidth || along >= 16 - sidewalkWidth;
				// depth 0 is the cell against the lot; the sidewalk strip proper (sidewalkWidth cells) goes whatever
				// stands on it — a lamp post or sign base in the mouth kept the cells behind it as a stepped
				// remnant (owner, 2026-11-11: "declare the block with the pillar to drop its curb") — and the cell
				// after it only when it is a bend's rounded corner; the road cell is the one after `last`
				int last = sidewalkWidth - 1;
				byte[] lay = laid;
				if (lay != null) {
					// a narrow road (8.0): the drive runs on over the verge to the roadway; a corner square's column
					// no further than the street's own edge
					int deep = 0;
					while (deep < 8 && lay[(s == 2 || s == 3 ? along : s == 1 ? 15 - deep : deep) * 16
							+ (s == 0 || s == 1 ? along : s == 2 ? 15 - deep : deep)] != 0)
						deep++;
					if (cornerColumn)
						deep = Math.min(deep, sidewalkWidth + laidVerge);
					// (a dual carriageway's shoulder is narrower than the pavement: the drive ends where it does)
					last = laidDual ? deep - 1 : Math.max(last, deep - 1);
				} else if (!cornerColumn) {
					int x = s == 0 || s == 1 ? along : s == 2 ? 15 - sidewalkWidth : sidewalkWidth;
					int z = s == 2 || s == 3 ? along : s == 1 ? 15 - sidewalkWidth : sidewalkWidth;
					if (chunk.isType(x, street + 1, z, sidewalkMat))
						last = sidewalkWidth;
				}
				for (int depth = 0; depth <= last + 1; depth++) {
					int x = s == 0 || s == 1 ? along : s == 2 ? 15 - depth : depth;
					int z = s == 2 || s == 3 ? along : s == 1 ? 15 - depth : depth;
					if (depth == last + 1) {
						// the road kit's kerb lip, in the corner square's columns too: left there, three cells of kerb
						// lay along the mouth with nothing behind them (owner's screenshot, 2026-11-27; 38 such cells
						// in his save, every one at a chunk's corner columns). A sidewalk standing there is not a lip.
						if (kit != null && kit.kerb != null && chunk.isType(x, street + 1, z, kit.kerb))
							chunk.setBlock(x, street + 1, z, Material.AIR);
						else if (!cornerColumn && !chunk.isEmpty(x, street + 1, z) && !chunk.isType(x, street + 1, z, sidewalkMat))
							chunk.setBlock(x, street + 1, z, Material.AIR);
					} else if (raised) {
						// a forecourt on the pavement: the sidewalk keeps its height, surfaced like the road, a slab ramp at the kerb
						chunk.setBlocks(x, street + 2, street + lightpostHeight + 4, z, Material.AIR); // a lamp post and its head go too
						if (flush != null)
							chunk.setBlock(x, street + 1, z, flush, SlabType.BOTTOM);
						else if (depth == last && !cornerColumn)
							chunk.setBlock(x, street + 1, z, Material.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
						else
							chunk.setBlock(x, street + 1, z, surface);
					} else {
						chunk.setBlocks(x, street + 1, street + lightpostHeight + 4, z, Material.AIR);
						chunk.setBlock(x, street, z, surface);
					}
				}
			}
		}
	}

	protected void paveSidewalk(CityWorldGenerator generator, SupportBlocks chunk, int x1, int x2, int y, int z1,
			int z2, boolean doingTunnel) {
		if (inACity)
			chunk.setBlocks(x1, x2, y, z1, z2, sidewalkMat);
		else {
//			if (dirtroadSidewalk == Material.DIRT)
//				BlackMagic.setBlocks(chunk, x1, x2, y, z1, z2, dirtroadSidewalk, 1); // Coarse dirt
//			else
//				chunk.setBlocks(x1, x2, y, z1, z2, dirtroadSidewalk);
//			if (!doingTunnel)
//				pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsSomewhatLikely, Material.EMERALD_BLOCK, doingTunnel);
			pepperPlants(generator, chunk, x1, x2, y, z1, z2, Odds.oddsSomewhatLikely, dirtroadSidewalk, !inACity,
					doingTunnel);
		}
	}

	private void paveSidewalk(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z,
			boolean doingTunnel) {
		if (inACity)
			chunk.setBlock(x, y, z, sidewalkMat);
		else {
//			if (dirtroadSidewalk == Material.DIRT)
//				chunk.setBlock(x, y, z, dirtroadSidewalk, 1); // Coarse dirt
//			else
//				chunk.setBlock(x, y, z, dirtroadSidewalk);
//			if (!doingTunnel)
//				pepperPlants(generator, chunk, x, x + 1, y, z, z + 1, Odds.oddsSomewhatLikely, Material.GOLD_BLOCK, doingTunnel);
			pepperPlants(generator, chunk, x, x + 1, y, z, z + 1, Odds.oddsSomewhatLikely, dirtroadSidewalk, !inACity,
					doingTunnel);
		}
	}

	private void paveRoadLot(CityWorldGenerator generator, SupportBlocks chunk, int y, boolean doingTunnel) {
		paveRoadArea(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, y - 1, sidewalkWidth,
				chunk.width - sidewalkWidth, false, doingTunnel);
		paveRoadArea(generator, chunk, sidewalkWidth, chunk.width - sidewalkWidth, y, sidewalkWidth,
				chunk.width - sidewalkWidth, !inACity, doingTunnel);
	}

	protected void generateNSCrosswalk(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1,
			int z2, boolean crosswalk, boolean doingTunnel) {
		paveRoadArea(generator, chunk, x1, x2, y, z1, z2, !inACity, doingTunnel);
		if (inACity && markings) {
			if (crosswalk) {
				if (kit != null && kit.crosswalk != null) {
					for (int x = x1; x < x2; x++)
						for (int z = z1; z < z2; z++)
							kit.zebra(chunk, x, y, z, true);
					return;
				}
				chunk.setBlocks(x1 + 1, x1 + 2, y, z1, z2, linesMat);
				chunk.setBlocks(x1 + 3, x1 + 4, y, z1, z2, linesMat);
				chunk.setBlocks(x2 - 2, x2 - 1, y, z1, z2, linesMat);
				chunk.setBlocks(x2 - 4, x2 - 3, y, z1, z2, linesMat);
//				chunk.setClay(x1 + 1, x1 + 2, y, z1, z2, crosswalkColor);
//				chunk.setClay(x1 + 3, x1 + 4, y, z1, z2, crosswalkColor);
//				chunk.setClay(x2 - 2, x2 - 1, y, z1, z2, crosswalkColor);
//				chunk.setClay(x2 - 4, x2 - 3, y, z1, z2, crosswalkColor);
			}
		}
	}

	protected void generateWECrosswalk(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1,
			int z2, boolean crosswalk, boolean doingTunnel) {
		paveRoadArea(generator, chunk, x1, x2, y, z1, z2, !inACity, doingTunnel);
		if (inACity && markings) {
			if (crosswalk) {
				if (kit != null && kit.crosswalk != null) { // the mod's zebra, the whole arm, its stripes along the road
					for (int x = x1; x < x2; x++)
						for (int z = z1; z < z2; z++)
							kit.zebra(chunk, x, y, z, false);
					return;
				}
				chunk.setBlocks(x1, x2, y, z1 + 1, z1 + 2, linesMat);
				chunk.setBlocks(x1, x2, y, z1 + 3, z1 + 4, linesMat);
				chunk.setBlocks(x1, x2, y, z2 - 2, z2 - 1, linesMat);
				chunk.setBlocks(x1, x2, y, z2 - 4, z2 - 3, linesMat);
//				chunk.setClay(x1, x2, y, z1 + 1, z1 + 2, crosswalkColor);
//				chunk.setClay(x1, x2, y, z1 + 3, z1 + 4, crosswalkColor);
//				chunk.setClay(x1, x2, y, z2 - 2, z2 - 1, crosswalkColor);
//				chunk.setClay(x1, x2, y, z2 - 4, z2 - 3, crosswalkColor);
			}
		}
	}

	protected void generateEntities(CityWorldGenerator generator, RealBlocks chunk, int y) {
		int x = chunkOdds.calcRandomRange(sidewalkWidth, 15 - sidewalkWidth);
		int z = chunkOdds.calcRandomRange(sidewalkWidth, 15 - sidewalkWidth);
//		chunk.setBlock(x, y + 30, z, Material.GLOWSTONE);
		if (inACity)
			// on their own dice: who turns up depends on which cells are free (PlatLot.withForkedDice)
			withForkedDice(() -> generator.spawnProvider.spawnBeings(generator, chunk, chunkOdds, sidewalkWidth,
					15 - sidewalkWidth, y, generator.getSettings().residents.streets()));
		else
			generator.spawnProvider.spawnVagrants(generator, chunk, chunkOdds, x, y, z);
	}

	/**
	 * A road tunnel gone to ruin: holes in its tiling and glass, the stone shell crumbling where it shows, rubble
	 * along the kerbs, cobwebs in the vault and some of its lights out. {@code alongX} for an east-west tunnel.
	 */
	private void decayTunnel(RealBlocks chunk, int pavementLevel, boolean alongX, Material lightMat) {
		for (int a = 0; a < chunk.width; a++)
			for (int c = 0; c < chunk.width; c++)
				for (int y = pavementLevel + 1; y <= pavementLevel + 9; y++) {
					int x = alongX ? a : c, z = alongX ? c : a;
					if (chunk.isOfTypes(x, y, z, tunnelTileMaterial, tunnelCeilingMaterial)) {
						if (chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
							chunk.setBlock(x, y, z, Material.AIR);
					} else if (chunk.isType(x, y, z, tunnelWallMaterial) && chunkOdds.playOdds(Odds.oddsUnlikely)
							&& (chunk.isEmpty(x + 1, y, z) || chunk.isEmpty(x - 1, y, z) || chunk.isEmpty(x, y - 1, z)
									|| chunk.isEmpty(x, y, z + 1) || chunk.isEmpty(x, y, z - 1)))
						chunk.setBlock(x, y, z, chunkOdds.flipCoin() ? Material.COBBLESTONE : Material.MOSSY_COBBLESTONE);
				}
		// rubble at the foot of the walls, where the tiling fell
		for (int i = 0; i < 6; i++) {
			int a = chunkOdds.getRandomInt(chunk.width), c = chunkOdds.flipCoin() ? 2 + chunkOdds.getRandomInt(2)
					: 12 + chunkOdds.getRandomInt(2);
			int x = alongX ? a : c, z = alongX ? c : a;
			if (chunk.isEmpty(x, pavementLevel + 1, z) && !chunk.isEmpty(x, pavementLevel, z))
				chunk.setBlock(x, pavementLevel + 1, z,
						chunkOdds.flipCoin() ? Material.COBBLESTONE_SLAB : Material.COBBLESTONE);
		}
		// cobwebs up in the vault
		for (int i = 0; i < 3; i++) {
			int a = chunkOdds.getRandomInt(chunk.width), c = 4 + chunkOdds.getRandomInt(8);
			int x = alongX ? a : c, z = alongX ? c : a;
			for (int y = pavementLevel + 7; y >= pavementLevel + 4; y--)
				if (chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y + 1, z)) {
					chunk.setBlock(x, y, z, Material.COBWEB);
					break;
				}
		}
		// and some lights out
		for (int y = pavementLevel + 7; y <= pavementLevel + 9; y++)
			for (int[] p : new int[][] { { 3, 8 }, { 12, 7 }, { 8, 3 }, { 7, 12 } })
				if (chunk.isType(p[0], y, p[1], lightMat) && chunkOdds.flipCoin())
					chunk.setBlock(p[0], y, p[1], Material.AIR);
	}

	protected void decayRoad(RealBlocks chunk, int x1, int x2, int y, int z1, int z2) {
		int amount = (x2 - x1) * (z2 - z1) / 10;
		// Bounded: a cell only counts when the block above it is empty, so a sidewalk wholly covered (sunk under
		// the ruined Nether's lava sea, buried in rubble) never reached zero and hung its chunk forever — the
		// whole world stopped generating and saving hung behind it (thread dump, 2026-09-15). Ordinary sidewalks
		// finish well inside the cap, so their result is unchanged.
		int attempts = (x2 - x1) * (z2 - z1) * 4;
		while (amount > 0 && attempts-- > 0) {
			int x = x1 + chunkOdds.getRandomInt(x2 - x1);
			int z = z1 + chunkOdds.getRandomInt(z2 - z1);
			if (chunk.isEmpty(x, y + 1, z)) {
				if (chunkOdds.flipCoin())
					chunk.setBlock(x, y, z, Material.COBBLESTONE);
				else
					chunk.setBlock(x, y, z, Material.COBBLESTONE_SLAB, SlabType.BOTTOM);
				amount--;
			}
		}
	}

	protected void decaySidewalk(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1,
			int z2) {
		int amount = (x2 - x1) * (z2 - z1) / 10;
		// Bounded: a cell only counts when the block above it is empty, so a sidewalk wholly covered (sunk under
		// the ruined Nether's lava sea, buried in rubble) never reached zero and hung its chunk forever — the
		// whole world stopped generating and saving hung behind it (thread dump, 2026-09-15). Ordinary sidewalks
		// finish well inside the cap, so their result is unchanged.
		int attempts = (x2 - x1) * (z2 - z1) * 4;
		while (amount > 0 && attempts-- > 0) {
			int x = x1 + chunkOdds.getRandomInt(x2 - x1);
			int z = z1 + chunkOdds.getRandomInt(z2 - z1);
			if (chunk.isEmpty(x, y + 1, z)) {
				if (chunkOdds.flipCoin())
					chunk.airoutBlock(generator, x, y, z);
				else
					chunk.setBlock(x, y, z, Material.STONE_SLAB, 3);
				amount--;
			}
		}
	}

	private void generateEntryVines(RealBlocks chunk, int y, BlockFace direction, int x1, int z1, int x2, int z2,
			int x3, int z3, int x4, int z4) {
		if (chunkOdds.flipCoin())
			chunk.setVine(x1, y, z1, direction);
		if (chunkOdds.flipCoin())
			chunk.setVine(x2, y, z2, direction);
		if (chunkOdds.flipCoin())
			chunk.setVine(x3, y, z3, direction);
		if (chunkOdds.flipCoin())
			chunk.setVine(x4, y, z4, direction);
	}

	private void generateHangingVine(RealBlocks chunk, int y, BlockFace direction, int x1, int z1, int x2, int z2) {
		if (chunkOdds.flipCoin() && chunk.isEmpty(x1, y, z1) && !chunk.isEmpty(x2, y, z2))
			chunk.setVine(x1, y, z1, direction);
	}

	protected boolean generateLightPost(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
			int sidewalkLevel, int x, int z) {
		chunk.setBlock(x, sidewalkLevel, z, lightpostbaseMaterial);
		if (roadsDecay(generator)) {
			int y = sidewalkLevel + 1;
			while (y < sidewalkLevel + lightpostHeight + 1) {
				if (chunkOdds.playOdds(0.25))
					break;
				chunk.setBlock(x, y, z, lightpostMaterial);
				y++;
			}
			if (y > sidewalkLevel + lightpostHeight) {
				if (chunkOdds.playOdds(0.75))
					chunk.setBlock(x, y, z, context.lightMat);
				return true;
			}
			return false;
		} else {
			// A street lamp from the pool is one block id stacked post-high plus the lamp: the mod reads
			// the stack and draws a base, a shaft and a lamp head (reconnect is what makes it look).
			// The street signs still hang from the block below the head, as they do off the fence.
			// One lamp style per road chunk: a corner with a classic post beside a double-armed one read
			// as a jumble, and the pool is drawn once, on the first post, so the odds stream is the same.
			if (!streetLampPicked) {
				streetLampPicked = true;
				streetLamp = generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.THE_END ? null
						: me.daddychurchill.CityWorld.Support.MaterialTags.pick(
								me.daddychurchill.CityWorld.Support.MaterialTags.LIGHT_STREET_LAMP, chunkOdds, null);
			}
			Material lamp = streetLamp;
			if (lamp != null) {
				// a head on a post of another block: the post the height the fence post stands, the lamp on it
				Material post = me.daddychurchill.CityWorld.Support.RoadKit.lampPost(lamp);
				if (post != null) {
					chunk.setBlocks(x, sidewalkLevel + 1, sidewalkLevel + lightpostHeight + 1, z, post);
					chunk.setBlock(x, sidewalkLevel + lightpostHeight + 1, z, lamp);
					return true;
				}
				chunk.setBlocks(x, sidewalkLevel + 1, sidewalkLevel + lightpostHeight + 2, z, lamp);
				chunk.reconnect(x, x + 1, sidewalkLevel + 1, sidewalkLevel + lightpostHeight + 2, z, z + 1);
				return true;
			}
			chunk.setBlocks(x, sidewalkLevel + 1, sidewalkLevel + lightpostHeight + 1, z, lightpostMaterial);
			if (generator.worldEnvironment == me.daddychurchill.CityWorld.compat.Environment.THE_END)
				// The End lights its streets with end rods (owner, 2026-09-17): two stacked on the post, where the
				// lamp block goes. The post itself stays — the street signs hang from its top block.
				chunk.setBlocks(x, sidewalkLevel + lightpostHeight + 1, sidewalkLevel + lightpostHeight + 3, z,
						Material.END_ROD);
			else
				chunk.setBlock(x, sidewalkLevel + lightpostHeight + 1, z, context.lightMat);
			return true;
		}
	}

	/**
	 * The name of a street through this chunk, worded exactly as its signs are ("North 5th Street").
	 *
	 * <p>An east-west road takes the North/South odonym and a north-south road the West/East one. Each
	 * odonym is named for its prefix, and the prefix comes from the coordinate that stays constant along
	 * the road; {@link #generateStreetSign} pairs them with the sign faces the same way.
	 *
	 * @param eastWest true for the street running east-west, false for the one running north-south
	 */
	public String getStreetName(CityWorldGenerator generator, boolean eastWest) {
		String[] odonym = eastWest ? generator.odonymProvider.generateNorthSouthStreetOdonym(generator, chunkX, chunkZ)
				: generator.odonymProvider.generateWestEastStreetOdonym(generator, chunkX, chunkZ);
		StringBuilder name = new StringBuilder();
		for (String part : odonym)
			if (part != null && !part.isBlank())
				name.append(name.length() == 0 ? "" : " ").append(part.trim());
		return name.toString();
	}

	/** Which ways this road runs, as {eastWest, northSouth}. A chunk with no road beside it counts as both. */
	public boolean[] getStreetDirections(PlatMap platmap, int platX, int platZ) {
		SurroundingRoads roads = new SurroundingRoads(platmap, platX, platZ);
		boolean eastWest = roads.toWest() || roads.toEast();
		boolean northSouth = roads.toNorth() || roads.toSouth();
		return eastWest || northSouth ? new boolean[] { eastWest, northSouth } : new boolean[] { true, true };
	}

	/** The street this chunk is on, or both at a junction ("Main Street & West Oak Avenue"). */
	@Override
	public String getInteriorDescription(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
		if (!generator.getSettings().includeNamedRoads)
			return null; // no signs in this world, so no names either
		boolean[] runs = getStreetDirections(platmap, platX, platZ);
		if (runs[0] && runs[1])
			return getStreetName(generator, true) + " & " + getStreetName(generator, false);
		return getStreetName(generator, runs[0]);
	}

	/**
	 * Kerbs from the road kit ({@code sidewalk_step}: a thin stone lip on the half of its block that faces the
	 * sidewalk). It goes on the ROAD cell at the foot of the sidewalk, at the sidewalk's level (the air over the
	 * road's surface), facing the sidewalk — never in the sidewalk itself, which it would replace with a near-empty
	 * block and leave a trench around every chunk. Along every sidewalk edge that meets the road: the corner
	 * squares' two inner edges and the strips along a side with no road; the convex corner cell is left bare.
	 */
	/**
	 * How this chunk's street was laid where a road of it is narrower than the ten blocks (8.0): for each cell
	 * ({@code z * 16 + x}) 0 the roadway, 1 pavement, 2 verge (level with the roadway). Null for the street every world had. Set as the
	 * street is drawn, for what is drawn after it (a drive across the pavement, what stands on the pavement).
	 */
	private volatile byte[] laid;
	/** With {@link #laid}: how far the roadway's edge stands in from the pavement's (a straight's verge, a junction's box). */
	private volatile int laidVerge;

	/** Whether this cell of the chunk is a narrow road's verge: not pavement to stand a stall on. */
	public boolean isVerge(int x, int z) {
		byte[] lay = laid;
		return lay != null && x >= 0 && x < 16 && z >= 0 && z < 16 && lay[z * 16 + x] == 2;
	}

	/** The verge each side of this chunk's roadway as it was drawn, in blocks: 0 for a road of the full width. */
	public int laidVerge() {
		return laid == null ? 0 : laidVerge;
	}

	/**
	 * The verge this road's kind leaves each side of its roadway, in blocks. None for a road of no kind or of the
	 * full width, and none where a road keeps its shape whatever its kind: out of town, a roundabout, a tunnel, a
	 * bridge or a deck over water.
	 */
	public int verge(CityWorldGenerator generator) {
		if (road == null || road.verge() <= 0 || !generator.roadKinds || !generator.getSettings().narrowRoads
				|| !plainStreet(generator))
			return 0;
		return Math.min(road.verge(), 3);
	}

	/** The verge of the road that arrives from a neighbouring chunk; this road's own where that one cannot be asked. */
	private int armVerge(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, int own) {
		if (!platmap.inBounds(platX, platZ))
			return own;
		PlatLot lot = platmap.getLot(platX, platZ);
		return lot instanceof RoadLot arm ? arm.verge(generator) : own;
	}

	/**
	 * Where a narrow road's roadway, verges and pavements lie in this chunk ({@link #laid}), or null where every
	 * road here is of the full width. A straight keeps its own width from end to end. At a junction, a bend or a
	 * dead end each arm keeps its width to the middle, the box they meet in is as wide as the widest of them, and
	 * what is left is pavement within three blocks of the chunk's edge (the corner squares, the strip along a side
	 * with no road, and the pavement stepping out to a narrow arm's kerb where it has a crossing) and verge behind
	 * that.
	 */
	private byte[] layStreet(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, SurroundingRoads roads) {
		if (!generator.roadKinds || !inACity || roundaboutRoad)
			return null;
		int own = verge(generator);
		boolean north = roads.toNorth(), south = roads.toSouth(), west = roads.toWest(), east = roads.toEast();
		int n = north ? armVerge(generator, platmap, platX, platZ - 1, own) : -1;
		int s = south ? armVerge(generator, platmap, platX, platZ + 1, own) : -1;
		int w = west ? armVerge(generator, platmap, platX - 1, platZ, own) : -1;
		int e = east ? armVerge(generator, platmap, platX + 1, platZ, own) : -1;
		int arms = (north ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0) + (east ? 1 : 0);
		byte[] lay = new byte[256];
		int lo = sidewalkWidth, hi = 16 - sidewalkWidth;
		if (arms == 2 && (north && south || west && east)) {
			// where two lines of the grid cross and only one is built, this chunk answers for both lines and may be
			// of another kind than the street through it: there it is as wide as the street
			boolean crossing = Math.floorMod(chunkX - 2, 5) == 0 && Math.floorMod(chunkZ - 2, 5) == 0;
			if (dualKind(generator))
				return layDual(generator, north);
			int v = !crossing ? own : north ? Math.min(n, s) : Math.min(w, e);
			if (v <= 0)
				return null;
			for (int a = 0; a < 16; a++)
				for (int b = 0; b < 16; b++) {
					int across = north ? b : a; // b is x, a is z
					lay[a * 16 + b] = (byte) (across < lo || across >= hi ? 1 : across < lo + v || across >= hi - v ? 2 : 0);
				}
			laidVerge = v;
			return lay;
		}
		int box = own; // the box in the middle: as wide as the widest road into it
		if (arms > 0) {
			box = 3;
			for (int arm : new int[] { n, s, w, e })
				if (arm >= 0)
					box = Math.min(box, arm);
		}
		if (box <= 0 && n <= 0 && s <= 0 && w <= 0 && e <= 0)
			return null;
		calculateCrosswalks(roads);
		for (int z = 0; z < 16; z++)
			for (int x = 0; x < 16; x++) {
				boolean roadway = x >= lo + box && x < hi - box && z >= lo + box && z < hi - box;
				roadway |= north && z < 8 && x >= lo + n && x < hi - n;
				roadway |= south && z >= 8 && x >= lo + s && x < hi - s;
				roadway |= west && x < 8 && z >= lo + w && z < hi - w;
				roadway |= east && x >= 8 && z >= lo + e && z < hi - e;
				if (roadway)
					continue;
				boolean nearX = x < lo || x >= hi, nearZ = z < lo || z >= hi;
				// pavement: the corner squares, the strip along a side no road leaves by, and beside a road that
				// does leave, out to its kerb where it has a crossing; verge behind that, and on along a road that
				// has none (a dead end's)
				boolean paved = nearX && nearZ;
				if (!paved && nearX)
					paved = x < lo ? !west || crosswalkWest : !east || crosswalkEast;
				if (!paved && nearZ)
					paved = z < lo ? !north || crosswalkNorth : !south || crosswalkSouth;
				lay[z * 16 + x] = (byte) (paved ? 1 : 2);
			}
		// a bend's outer corner is rounded as the full-width road's is (generateRoundedOut), where the box is wide
		// enough to lose the cells
		if (arms == 2 && box <= 1) {
			int cx = east ? lo + box : hi - box - 1, cz = south ? lo + box : hi - box - 1; // the box's outer corner
			int dx = east ? 1 : -1, dz = south ? 1 : -1; // from it toward the two roads
			byte kind = (byte) (box > 0 ? 2 : 1);
			for (int i = 0; i < 4; i++) {
				lay[cz * 16 + cx + i * dx] = kind;
				lay[(cz + i * dz) * 16 + cx] = kind;
			}
			lay[(cz + dz) * 16 + cx + dx] = kind;
		}
		laidVerge = box;
		return lay;
	}

	/**
	 * How many blocks lie between the middle of one side of this chunk ({@code dx, dz}: the way out through it) and
	 * the road's roadway: a narrow road's verge and pavement, which a footpath arriving there walks on across. 0 for
	 * a road of the full width, whose pavement is at the chunk's edge. Reads the plan: for drawing only.
	 */
	public int softEdge(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, int dx, int dz) {
		if (isTunnelOrOverWater(generator))
			return 0;
		byte[] lay = layStreet(generator, platmap, platX, platZ, new SurroundingRoads(platmap, platX, platZ, true));
		if (lay == null)
			return 0;
		int x = dx > 0 ? 15 : dx < 0 ? 0 : 8, z = dz > 0 ? 15 : dz < 0 ? 0 : 8, deep = 0;
		while (deep < 8 && lay[z * 16 + x] != 0) {
			deep++;
			x -= dx;
			z -= dz;
		}
		return deep < 8 ? deep : 0;
	}

	/**
	 * Whether this road's kind is wider than the ten blocks or has a median (8.0: a dual carriageway), here where
	 * the street is plain. It is drawn so only where it runs straight ({@link #layDual}); a junction, a bend, a
	 * tunnel and a bridge on it are the street of ten.
	 */
	private boolean dualKind(CityWorldGenerator generator) {
		return road != null && (road.verge() < 0 || road.median() != null) && road.verge() <= 0 && generator.roadKinds
				&& generator.getSettings().narrowRoads && plainStreet(generator);
	}

	/** Whether the road chunk here is a dual carriageway running straight on this axis: read from its plan, for drawing only. */
	private static boolean dualAt(CityWorldGenerator generator, int chunkX, int chunkZ, boolean northSouth,
			me.daddychurchill.CityWorld.worldgen.RoadKinds.Road like) {
		PlatMap map = generator.getPlatMap(chunkX, chunkZ);
		if (map == null || !(map.getMapLot(chunkX, chunkZ) instanceof RoadLot lot) || !lot.dualKind(generator))
			return false;
		// of the same section: where a wider road meets a narrower, or their medians differ, both narrow to the street
		if (lot.road.verge() != like.verge() || medianWidth(lot.road) != medianWidth(like))
			return false;
		SurroundingRoads around = new SurroundingRoads(map, chunkX - map.originX, chunkZ - map.originZ, true);
		return around.getNeighborCount() == 2
				&& (northSouth ? around.toNorth() && around.toSouth() : around.toWest() && around.toEast());
	}

	private static int medianWidth(me.daddychurchill.CityWorld.worldgen.RoadKinds.Road road) {
		return road.median() == null ? 0 : road.median().width();
	}

	/** How far from an end that meets the street of ten a dual carriageway is still ten wide, and where it is full. */
	private static final int DUAL_NECK = 2, DUAL_FULL = 5;

	/**
	 * A dual carriageway's layout ({@link #laid}): the roadway out to a cell from each edge, the median down the
	 * middle (3), a shoulder of the kind's pavement outside. Where the next chunk along is not one too (a
	 * junction, a tunnel, a bridge, the street of a town) the last cells narrow to the street it meets: ten wide
	 * for {@link #DUAL_NECK}, a cell wider to {@link #DUAL_FULL}, the median beginning there.
	 */
	private byte[] layDual(CityWorldGenerator generator, boolean northSouth) {
		int wide = Math.min(2, -road.verge());
		int strip = road.median() == null ? 0 : road.median().width();
		int m0 = 8 - strip / 2, m1 = m0 + strip;
		boolean neckLow = !dualAt(generator, chunkX - (northSouth ? 0 : 1), chunkZ - (northSouth ? 1 : 0), northSouth, road);
		boolean neckHigh = !dualAt(generator, chunkX + (northSouth ? 0 : 1), chunkZ + (northSouth ? 1 : 0), northSouth, road);
		byte[] lay = new byte[256];
		for (int along = 0; along < 16; along++) {
			int d = Math.min(neckLow ? along : 99, neckHigh ? 15 - along : 99);
			int more = d < DUAL_NECK ? 0 : d < DUAL_FULL ? Math.min(wide, 1) : wide;
			boolean median = d >= DUAL_FULL && strip > 0;
			for (int across = 0; across < 16; across++) {
				byte what = (byte) (across < sidewalkWidth - more || across >= 16 - sidewalkWidth + more ? 1
						: median && across >= m0 && across < m1 ? 3 : 0);
				lay[northSouth ? along * 16 + across : across * 16 + along] = what;
			}
		}
		laidVerge = 0;
		laidDual = true;
		laidDualNorthSouth = northSouth;
		return lay;
	}

	/** Whether this chunk was drawn as a dual carriageway ({@link #layDual}), and which way it runs. */
	private volatile boolean laidDual, laidDualNorthSouth;

	/**
	 * A dual carriageway over the street of ten: its roadway where the pavements were, its median with its rail,
	 * a lane line down each carriageway and a lamp in the median.
	 */
	private void drawDual(CityWorldGenerator generator, RealBlocks chunk, DataContext context, byte[] lay, int pavementLevel,
			int sidewalkLevel) {
		long seed = generator.getWorldSeed();
		boolean northSouth = laidDualNorthSouth;
		me.daddychurchill.CityWorld.worldgen.RoadKinds.Strip strip = road.median();
		for (int along = 0; along < 16; along++) {
			int first = -1, last = -1, m0 = -1, m1 = -1;
			for (int across = 0; across < 16; across++) {
				int x = northSouth ? across : along, z = northSouth ? along : across;
				byte what = lay[z * 16 + x];
				if (what == 1)
					continue;
				if (first < 0)
					first = across;
				last = across;
				if (what == 3) {
					if (m0 < 0)
						m0 = across;
					m1 = across + 1;
					chunk.setBlock(x, pavementLevel, z, strip.mix().at(seed, chunk.getBlockX(x), chunk.getBlockZ(z)));
					// (a hedge for a rail: leaves that stay, with no trunk to keep them)
					if (strip.rail() != null && strip.rail().getBlockState().hasProperty(
							net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT))
						chunk.setLeaves(x, pavementLevel + 1, z, strip.rail());
					else
						chunk.setBlock(x, pavementLevel + 1, z, strip.rail() != null ? strip.rail() : Material.AIR);
				} else if (across < sidewalkWidth || across >= 16 - sidewalkWidth) {
					// roadway where the street of ten has its pavement
					paveRoadArea(generator, chunk, x, x + 1, pavementLevel, z, z + 1, false, false);
					if (sidewalkLevel > pavementLevel)
						chunk.setBlock(x, sidewalkLevel, z, Material.AIR);
				}
			}
			if (m0 < 0 || !markings)
				continue;
			// a lane line down the middle of each carriageway: the mod's edge stripe on the cell before the middle, or
			// two blocks on and two off, the two carriageways mirrored
			for (int side = 0; side < 2; side++) {
				int lo = side == 0 ? first : m1, hi = side == 0 ? m0 - 1 : last, width = hi - lo + 1;
				if (width < 4)
					continue;
				boolean kitLine = kit != null && kit.hasLine();
				int across = kitLine || side == 0 ? lo + width / 2 - 1 : hi - (width / 2 - 1);
				int x = northSouth ? across : along, z = northSouth ? along : across;
				if (kitLine)
					kit.line(chunk, x, pavementLevel, z, northSouth);
				else if ((along & 3) < 2)
					chunk.setBlock(x, pavementLevel, z, linesMat);
			}
		}
		if (strip == null)
			return;
		int m0 = 8 - strip.width() / 2;
		if (strip.rail() != null) {
			if (northSouth)
				chunk.reconnect(m0, m0 + strip.width(), pavementLevel + 1, pavementLevel + 2, 0, 16);
			else
				chunk.reconnect(0, 16, pavementLevel + 1, pavementLevel + 2, m0, m0 + strip.width());
			// the rail's last cell each end joins the next chunk's, which may not be made yet (a wall or a fence
			// stood with no arm toward it: a gap at every chunk on one side). There is a median at the edge only
			// where the next chunk has the same one, so the cell is the cell beside it over again
			for (int across = m0; across < m0 + strip.width(); across++)
				for (int along = 0; along < 16; along += 15) {
					int inner = along == 0 ? 1 : 14;
					if (lay[northSouth ? along * 16 + across : across * 16 + along] != 3
							|| lay[northSouth ? inner * 16 + across : across * 16 + inner] != 3)
						continue;
					var edge = chunk.getActualBlock(northSouth ? across : along, pavementLevel + 1, northSouth ? along : across);
					var beside = chunk.getActualBlock(northSouth ? across : inner, pavementLevel + 1, northSouth ? inner : across)
							.getBlockData();
					if (edge.getBlockData().getBlock() == beside.getBlock() && edge.getBlockData() != beside)
						edge.setBlockData(beside);
				}
		}
		// one lamp a chunk, in the median, lighting both carriageways
		int lampX = northSouth ? m0 : 8, lampZ = northSouth ? 8 : m0;
		if (strip.lamps() && lay[lampZ * 16 + lampX] == 3)
			generateLightPost(generator, chunk, context, pavementLevel, lampX, lampZ);
	}

	/** A narrow road's pavements and verges ({@link #layStreet}), and a road mod's kerb lip along the roadway they leave. */
	private void drawVerges(CityWorldGenerator generator, RealBlocks chunk, byte[] lay, int pavementLevel,
			int sidewalkLevel) {
		long seed = generator.getWorldSeed();
		for (int z = 0; z < 16; z++)
			for (int x = 0; x < 16; x++) {
				byte what = lay[z * 16 + x];
				if (what == 1) {
					chunk.setBlock(x, sidewalkLevel, z, sidewalkMat);
					if (sidewalkLevel == pavementLevel) // level with the road: a crossing's block lay over it
						chunk.setBlock(x, pavementLevel + 1, z, Material.AIR);
				} else if (what == 2) {
					// the verge lies level with the roadway (owner, 2026-12-16: a whole block of grass a step up
					// from the road "is a bit of a jump"; level, the only step is the pavement's own)
					chunk.setBlock(x, pavementLevel, z, road != null && road.vergeMix() != null
							? road.vergeMix().at(seed, chunk.getBlockX(x), chunk.getBlockZ(z)) : Material.GRASS_BLOCK);
					if (sidewalkLevel > pavementLevel)
						chunk.setBlock(x, sidewalkLevel, z, Material.AIR); // a crossing's or a line's block over it
				}
			}
		if (kit == null || kit.kerb == null || !markings || sidewalkLevel != pavementLevel + 1)
			return;
		for (int z = 0; z < 16; z++)
			for (int x = 0; x < 16; x++) {
				if (lay[z * 16 + x] != 0)
					continue;
				if (x > 0 && lay[z * 16 + x - 1] != 0)
					kerb(chunk, x, sidewalkLevel, z, BlockFace.WEST);
				else if (x < 15 && lay[z * 16 + x + 1] != 0)
					kerb(chunk, x, sidewalkLevel, z, BlockFace.EAST);
				else if (z > 0 && lay[(z - 1) * 16 + x] != 0)
					kerb(chunk, x, sidewalkLevel, z, BlockFace.NORTH);
				else if (z < 15 && lay[(z + 1) * 16 + x] != 0)
					kerb(chunk, x, sidewalkLevel, z, BlockFace.SOUTH);
			}
		if (stamp82)
			shapeKerbs(chunk, sidewalkLevel);
	}

	private void drawKerbs(RealBlocks chunk, SurroundingRoads roads, int y) {
		int in = sidewalkWidth, out = chunk.width - sidewalkWidth - 1; // the road cells beside the sidewalk
		// corner squares: the road cells along their two inner edges
		for (int i = 0; i < sidewalkWidth; i++) {
			kerb(chunk, in, y, i, BlockFace.WEST);
			kerb(chunk, i, y, in, BlockFace.NORTH);
			kerb(chunk, out, y, i, BlockFace.EAST);
			kerb(chunk, chunk.width - 1 - i, y, in, BlockFace.NORTH);
			kerb(chunk, in, y, chunk.width - 1 - i, BlockFace.WEST);
			kerb(chunk, i, y, out, BlockFace.SOUTH);
			kerb(chunk, out, y, chunk.width - 1 - i, BlockFace.EAST);
			kerb(chunk, chunk.width - 1 - i, y, out, BlockFace.SOUTH);
		}
		// the strips along a side with no road
		if (!roads.toWest())
			for (int z = sidewalkWidth; z < chunk.width - sidewalkWidth; z++)
				kerb(chunk, in, y, z, BlockFace.WEST);
		if (!roads.toEast())
			for (int z = sidewalkWidth; z < chunk.width - sidewalkWidth; z++)
				kerb(chunk, out, y, z, BlockFace.EAST);
		if (!roads.toNorth())
			for (int x = sidewalkWidth; x < chunk.width - sidewalkWidth; x++)
				kerb(chunk, x, y, in, BlockFace.NORTH);
		if (!roads.toSouth())
			for (int x = sidewalkWidth; x < chunk.width - sidewalkWidth; x++)
				kerb(chunk, x, y, out, BlockFace.SOUTH);
	}

	/** The lip on a free road cell whose neighbour toward {@code sidewalk} stands at this level. */
	private void kerb(RealBlocks chunk, int x, int y, int z, BlockFace sidewalk) {
		int sx = x + sidewalk.getModX(), sz = z + sidewalk.getModZ();
		if (chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y - 1, z) && !chunk.isEmpty(sx, y, sz) && !lidAt(chunk, x, y - 1, z))
			chunk.setBlockState(x, y, z, Material.withProperty(kit.kerb.withFacing(sidewalk), "shape", "straight"));
	}

	/** The world was made with 8.2 or later: the kerb's corners, the signs by driving side. */
	private final boolean stamp82;
	/** A road kit's `<name>_us` sign is asked for first: the world drives on the right. */
	private final boolean usSigns;

	/** A manhole's lid: a kerb stone over it would shut the way down. */
	private static boolean lidAt(RealBlocks chunk, int x, int y, int z) {
		return chunk.getActualBlock(x, y, z).getBlockData()
				.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock;
	}

	/** Whether a pavement (anything standing that is not the kerb itself) is at this cell of the chunk. */
	private boolean pavedAt(RealBlocks chunk, int x, int y, int z) {
		// (a pavement of slabs counts: the kit's own street has one, and a test for a sturdy top found no corner)
		return x >= 0 && x < chunk.width && z >= 0 && z < chunk.width && !chunk.isEmpty(x, y, z)
				&& !chunk.isType(x, y, z, kit.kerb);
	}

	/**
	 * (8.2, worlds stamped 82) A bend's rounded pavement corner is paved over the kerb stones that stood there and
	 * had none along its curve (owner's screenshots, 2026-12-27: "some gaps in the kerb"). After it is drawn: a
	 * stone on every free cell of the roadway square that has pavement beside it; {@link #shapeKerbs} then turns
	 * the ones in the curve's steps into corners.
	 */
	private void kerbCurve(RealBlocks chunk, int y) {
		BlockFace[] sides = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
		for (int z = sidewalkWidth; z < chunk.width - sidewalkWidth; z++)
			for (int x = sidewalkWidth; x < chunk.width - sidewalkWidth; x++)
				for (BlockFace side : sides)
					if (pavedAt(chunk, x + side.getModX(), y, z + side.getModZ())) {
						kerb(chunk, x, y, z, side);
						break;
					}
	}

	/** Whether the road kit's kerb has corner pieces: a stair's {@code shape}. */
	private boolean kerbTurns() {
		return kit != null && kit.kerb != null && kit.kerb.getBlockState().hasProperty(
				net.minecraft.world.level.block.state.properties.BlockStateProperties.STAIRS_SHAPE);
	}

	private boolean kerbAt(RealBlocks chunk, int x, int y, int z) {
		return x >= 0 && x < chunk.width && z >= 0 && z < chunk.width && chunk.isType(x, y, z, kit.kerb);
	}

	/**
	 * (8.2, worlds stamped 82) The kerb's corners, for a kerb block that has a stair's {@code shape} with a stair's
	 * meaning, its {@code facing} the pavement side: where a kerb stone has pavement beside it as well as behind
	 * it, the inner corner toward that side; and on the free road cell diagonal to a pavement's corner, between the
	 * two kerbs that run from it, the outer corner's post (owner, 2026-12-27: "need inner corner and outer corner
	 * kerbs"). Within the chunk only: a corner that lies across a chunk's edge keeps its straight stones.
	 */
	private void shapeKerbs(RealBlocks chunk, int y) {
		if (!kerbTurns())
			return;
		for (int z = 0; z < chunk.width; z++)
			for (int x = 0; x < chunk.width; x++) {
				if (chunk.isType(x, y, z, kit.kerb)) {
					BlockFace facing = chunk.getFacing(x, y, z);
					if (facing == null)
						continue;
					net.minecraft.core.Direction left = facing.toDirection().getCounterClockWise(),
							right = facing.toDirection().getClockWise();
					String shape = pavedAt(chunk, x + left.getStepX(), y, z + left.getStepZ()) ? "inner_left"
							: pavedAt(chunk, x + right.getStepX(), y, z + right.getStepZ()) ? "inner_right" : null;
					if (shape != null)
						chunk.setBlockState(x, y, z, Material.withProperty(kit.kerb.withFacing(facing), "shape", shape));
				} else if (chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y - 1, z) && !lidAt(chunk, x, y - 1, z)) {
					corner: for (int dz = -1; dz <= 1; dz += 2)
						for (int dx = -1; dx <= 1; dx += 2)
							if (pavedAt(chunk, x + dx, y, z + dz) && kerbAt(chunk, x + dx, y, z)
									&& kerbAt(chunk, x, y, z + dz)) {
								// the post in the corner between the facing side and the side toward the pavement:
								// counter-clockwise of north is west, of south is east
								BlockFace facing = dz < 0 ? BlockFace.NORTH : BlockFace.SOUTH;
								boolean left = dz < 0 ? dx < 0 : dx > 0;
								chunk.setBlockState(x, y, z, Material.withProperty(kit.kerb.withFacing(facing), "shape",
										left ? "outer_left" : "outer_right"));
								break corner;
							}
				}
			}
	}

	/**
	 * The road kit's signs, each on its own rod in the middle of a sidewalk corner (the street-name posts hold the
	 * inner cells of the NW and SE corners), every one on the driver's side of the traffic it is for
	 * ({@code roads.driveOnLeft}) and facing it: STOP for the stem's traffic at a T, DEAD END for the traffic coming
	 * into a road's last chunk, and the speed limit where it changes — a platmap's limit is
	 * {@code roads.speedLimitRural} where it is mostly nature (neighbourhoods, farms, outland), else
	 * {@code roads.speedLimitUrban}. Where a straight road crosses into a platmap with another limit, a pair back to
	 * back across the road at the line: the new limit for the traffic going in, the old for the traffic coming out
	 * (drawn by the western or northern chunk, so once). Where it leaves for the wild, the town's name board and its
	 * "leaving" face at the line, and a chunk-width in from them this platmap's limit and its end-of-limit face. On
	 * one straight stretch in {@code roads.oddsOfSpeedRepeat}, a repeat pair.
	 */
	private void generateRoadSigns(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX, int platZ,
			SurroundingRoads roads, int sidewalkLevel) {
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		boolean left = settings.driveOnLeft;
		int y = sidewalkLevel;
		int n = roads.getNeighborCount();
		boolean straight = n == 2 && (roads.toNorth() && roads.toSouth() || roads.toWest() && roads.toEast());
		if (n == 3) { // the traffic on the stem travels toward the missing arm
			BlockFace travel = !roads.toEast() ? BlockFace.EAST : !roads.toWest() ? BlockFace.WEST
					: !roads.toSouth() ? BlockFace.SOUTH : BlockFace.NORTH;
			// (8.2) where the world drives on the left and the road kit has a give-way sign, a T's stem gives way
			RoadSign stem = stamp82 && left && signKit != null && signKit.sign("give_way") != null
					? sign("give_way", "", "give_way") : sign("stop", "", "stop");
			signFor(chunk, stem, travel, true, y, false, left);
		} else if (n == 1) { // the traffic comes in from the one road
			BlockFace from = roads.toWest() ? BlockFace.WEST : roads.toEast() ? BlockFace.EAST
					: roads.toNorth() ? BlockFace.NORTH : BlockFace.SOUTH;
			signFor(chunk, sign("dead_end", "", "dead_end"), from.getOppositeFace(), true, y, false, left);
		}

		// where a highway leaves: the town's board at the line, and a chunk-width in, the highway's limit for the
		// traffic going out and the town's for the traffic coming in (the street would have ended in a DEAD END)
		BlockFace exit = roads.highwayExit();
		if (exit != null) {
			RoadSign board = townBoard(generator);
			BlockFace in = exit.getOppositeFace();
			signFor(chunk, board, in, true, y, false, left);
			signFor(chunk, board, exit, false, y, true, left);
			int highway = limit(highwaySpeedLimit(generator), 70, 65);
			signFor(chunk, speedSign(settings, platmap), in, false, y, false, left);
			signFor(chunk, sign("speed_limit", String.valueOf(highway), "speedlimit_" + highway), exit, true, y, false, left);
			return;
		}

		// where this road crosses the platmap's edge, and what lies across it
		BlockFace across = platX == 0 && roads.toWest() ? BlockFace.WEST
				: platX == PlatMap.Width - 1 && roads.toEast() ? BlockFace.EAST
				: platZ == 0 && roads.toNorth() ? BlockFace.NORTH
				: platZ == PlatMap.Width - 1 && roads.toSouth() ? BlockFace.SOUTH : null;
		boolean built = !(platmap.context instanceof me.daddychurchill.CityWorld.Context.NatureContext);
		RoadSign here = speedSign(settings, platmap);
		if (across != null && built) {
			int nx = chunkX + across.getModX(), nz = chunkZ + across.getModZ();
			BlockFace out = across, in = across.getOppositeFace();
			if (wildPlatmap(generator, nx, nz)) {
				// the town's board at the line, then a chunk-width in, the limit and its end
				RoadSign board = townBoard(generator);
				signFor(chunk, board, in, true, y, false, left);
				signFor(chunk, board, out, false, y, true, left);
				if (straight) {
					signFor(chunk, here, in, false, y, false, left);
					signFor(chunk, here, out, true, y, true, left);
				}
			} else if (straight && (across == BlockFace.EAST || across == BlockFace.SOUTH)) {
				RoadSign there = speedSign(settings, generator.getPlatMap(nx, nz));
				if (!java.util.Objects.equals(there, here)) { // a pair back to back at the line
					signFor(chunk, there, out, false, y, false, left);
					signFor(chunk, here, in, true, y, false, left);
				}
			}
		} else if (straight && built && here != null
				&& here.text().equals(String.valueOf(Math.min(townLimit(settings), countryLimit(settings))))
				&& chunkOdds.playOdds(settings.oddsOfSpeedRepeat)) { // repeats in the slower zones only (owner)
			BlockFace one = roads.toNorth() ? BlockFace.NORTH : BlockFace.WEST; // a repeat pair at one end
			signFor(chunk, here, one, true, y, false, left);
			signFor(chunk, here, one.getOppositeFace(), false, y, false, left);
		}
	}

	/**
	 * The few vehicles a district parks at its kerbs (Immersive Vehicles, {@code roads.vehicles}): the platmap rolls
	 * {@code oddsOfStreetVehicle} once and picks up to {@code streetVehicles} of its straight street chunks and a side
	 * of each by its seed, so every chunk gets the same answer from the plan alone. Malls are rare, and their car
	 * parks were the only place a vehicle stood (the owner: "one car per region parked on the street, or outside
	 * someone's house"). The car stands in the kerb lane, nose along the traffic on its side ({@code driveOnLeft}),
	 * mid-chunk, where a straight has no crossing. Never in a ruin (its wrecks are blocks), a tunnel or on a bridge.
	 */
	private void parkStreetVehicle(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX,
			int platZ, SurroundingRoads roads, int sidewalkLevel) {
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		if (roundaboutRoad || generator.isApocalypseStyle() || !settings.includeVehicles
				|| !me.daddychurchill.CityWorld.worldgen.Vehicles.any("car"))
			return;
		boolean ns = roads.toNorth() && roads.toSouth(), ew = roads.toWest() && roads.toEast();
		if (roads.getNeighborCount() != 2 || !(ns || ew))
			return;
		int side = -1;
		for (int[] pick : streetVehicles(generator, platmap))
			if (pick[0] == platX && pick[1] == platZ)
				side = pick[2];
		if (side < 0)
			return;
		// the traffic on this kerb: right-hand traffic keeps the low side (west, north) heading down the axis
		boolean low = side == 0, left = settings.driveOnLeft;
		BlockFace travel = ns ? (low == left ? BlockFace.NORTH : BlockFace.SOUTH)
				: (low == left ? BlockFace.EAST : BlockFace.WEST);
		double heading = travel == BlockFace.SOUTH ? 0 : travel == BlockFace.EAST ? 90 : travel == BlockFace.NORTH ? 180 : 270;
		int verge = laidVerge(); // a narrow road (8.0): its kerb stands further in, and a lane has no room to park in
		if (verge > 1)
			return;
		double kerb = low ? sidewalkWidth + verge + 1.5 : chunk.width - sidewalkWidth - verge - 1.5, along = chunk.width / 2.0;
		int kx = (int) Math.floor(ns ? kerb : along), kz = (int) Math.floor(ns ? along : kerb);
		for (int dx = -1; dx <= 1; dx++) // the lane must be clear and paved (a hole in a decayed road, a planter)
			for (int dz = -2; dz <= 2; dz++) {
				// (a road kit's kerb lip lies in the lane's outer cell and is no obstacle: with one, no vehicle was
				// ever parked at a kerb; owner 2026-11-27)
				boolean lip = kit != null && kit.kerb != null && chunk.isType(kx + dx, sidewalkLevel, kz + dz, kit.kerb);
				if ((!lip && !chunk.isEmpty(kx + dx, sidewalkLevel, kz + dz)) || chunk.isEmpty(kx + dx, sidewalkLevel - 1, kz + dz))
					return;
			}
		Odds car = new Odds(generator.getWorldSeed() ^ ((long) chunk.getOriginX() << 32) ^ (chunk.getOriginZ() & 0xffffffffL)
				^ 0x50415248L); // its own stream: the vehicle's picks shift nothing else in the chunk
		me.daddychurchill.CityWorld.worldgen.Vehicles.park(chunk.getWorld(), "car", chunk.getBlockX(0) + (ns ? kerb : along),
				sidewalkLevel, chunk.getBlockZ(0) + (ns ? along : kerb), heading, settings.vehicleFuelFor(car), car);
	}

	/**
	 * A boulevard (owner, 2026-11-27: "tree lined boulevards might be something good for regular CW too"): where this
	 * chunk's street is one, a small tree at two places along each pavement, in a square of soil let into it. A tree
	 * is left out where its place is taken (a lamp post, a sign, a dropped kerb) or roofed over (a tunnel). Every
	 * tree of a street goes to the tree provider under the street's number, so a pack's {@code street_tree} wrap
	 * (worldgen/Wraps) takes them all or none.
	 */
	private void plantBoulevard(CityWorldGenerator generator, RealBlocks chunk, SurroundingRoads roads, int sidewalkLevel) {
		boolean ns = roads.toNorth() && roads.toSouth(), ew = roads.toWest() && roads.toEast();
		if (roundaboutRoad || roads.getNeighborCount() != 2 || !(ns || ew)
				|| !me.daddychurchill.CityWorld.worldgen.Spawns.boulevard(generator, this, chunk.sectionX, chunk.sectionZ))
			return;
		// (none in the chunk a railway crosses: they stood at the rails' side with their crowns over the track.
		// Owner, 2026-12-20: "boulevard trees need adjusting for crossings")
		var rail = generator.countryRail;
		if (rail != null && (rail.pieceOn(false, chunk.sectionX, chunk.sectionZ) != null
				|| rail.pieceOn(true, chunk.sectionX, chunk.sectionZ) != null))
			return;
		long street = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(chunk.sectionX, chunk.sectionZ);
		me.daddychurchill.CityWorld.compat.TreeType kind = me.daddychurchill.CityWorld.compat.TreeType.TREE;
		// at the kerb's edge of the pavement, and a step out of line either way so the row is not ruled
		// (owner, 2026-11-27: "one block towards the kerb and with a little variance ... less regimented")
		long spot = generator.getWorldSeed() ^ street ^ ((long) chunk.sectionX * 0xC2B2AE3D27D4EB4FL)
				^ ((long) chunk.sectionZ * 0x165667B19E3779F9L);
		int nth = 0;
		int verge = laidVerge(); // a narrow road's trees stand in its verge
		for (int across : new int[] { sidewalkWidth - 1 + verge, chunk.width - sidewalkWidth - verge })
			for (int base : new int[] { 4, 11 }) {
				int along = base + (int) Math.floorMod(spot >>> (11 + 5 * nth++), 3L) - 1;
				int x = ns ? across : along, z = ns ? along : across;
				boolean clear = !chunk.isEmpty(x, sidewalkLevel, z);
				for (int up = 1; up <= 7 && clear; up++)
					clear = chunk.isEmpty(x, sidewalkLevel + up, z);
				if (!clear)
					continue;
				chunk.setBlock(x, sidewalkLevel, z, Material.DIRT);
				generator.treeProvider.generateStreetTree(generator, chunk, x, sidewalkLevel + 1, z, kind, street);
			}
	}

	/** The platmap's street-parked vehicles: {platX, platZ, side} each, from the plan and the seed alone. */
	static java.util.List<int[]> streetVehicles(CityWorldGenerator generator, PlatMap platmap) {
		me.daddychurchill.CityWorld.CityWorldSettings settings = generator.getSettings();
		Odds dice = new Odds(generator.getWorldSeed() ^ ((long) platmap.originX << 32) ^ (platmap.originZ & 0xffffffffL)
				^ 0x4b45524243415253L);
		if (settings.streetVehicles <= 0 || !dice.playOdds(settings.oddsOfStreetVehicle))
			return java.util.List.of();
		java.util.List<int[]> straights = new java.util.ArrayList<>();
		for (int x = 0; x < PlatMap.Width; x++)
			for (int z = 0; z < PlatMap.Width; z++) {
				if (!(platmap.getLot(x, z) instanceof RoadLot road) || road.roundaboutRoad)
					continue;
				SurroundingRoads around = new SurroundingRoads(platmap, x, z);
				if (around.getNeighborCount() == 2 && (around.toNorth() && around.toSouth() || around.toWest() && around.toEast()))
					straights.add(new int[] { x, z, 0 });
			}
		java.util.List<int[]> picks = new java.util.ArrayList<>();
		for (int i = 0; i < settings.streetVehicles && !straights.isEmpty(); i++) {
			int[] pick = straights.remove(dice.getRandomInt(straights.size()));
			pick[2] = dice.flipCoin() ? 1 : 0;
			picks.add(pick);
		}
		return picks;
	}

	/** The highways' limit, from the world's settings. */
	private static int highwaySpeedLimit(CityWorldGenerator generator) {
		return generator.getSettings().cities.highways().speedLimit();
	}

	private int townLimit(me.daddychurchill.CityWorld.CityWorldSettings settings) {
		return limit(settings.speedLimitUrban, 50, 35);
	}

	private int countryLimit(me.daddychurchill.CityWorld.CityWorldSettings settings) {
		return limit(settings.speedLimitRural, 30, 25);
	}

	/**
	 * The limit a sign shows: the setting's, or for a setting of 0 the usual one of the country the signs are from
	 * (owner, 2026-12-30: "use whatever US uses"). They are American where the road kit has limits in fives for a world
	 * that drives on the right, {@code speedlimit_35_us} (City Kit's).
	 */
	private int limit(int set, int usual, int american) {
		boolean fives = usSigns && signKit != null && signKit.sign("speedlimit_35_us") != null;
		int limit = set > 0 ? set : fives ? american : usual;
		int five = Math.round(limit / 5f) * 5;
		return fives && signKit.sign("speedlimit_" + five + "_us") != null ? five : rounded(limit);
	}

	/** A platmap's speed-limit sign: rural where it is mostly nature (the context ladder's bands), urban otherwise. */
	private RoadSign speedSign(me.daddychurchill.CityWorld.CityWorldSettings settings, PlatMap platmap) {
		int limit = platmap.getNaturePercent() >= 0.40 ? countryLimit(settings) : townLimit(settings);
		return sign("speed_limit", String.valueOf(limit), "speedlimit_" + limit);
	}

	/**
	 * A sign by CityWorld's name for it ({@link me.daddychurchill.CityWorld.worldgen.PoleSigns}) and its text, with
	 * the Macaw's Roads block for it if that mod is the road kit.
	 */
	private record RoadSign(String name, String text, Material macaws) {
	}

	private RoadSign sign(String name, String text, String macawsName) {
		// (8.2) a road kit's sign for a world that drives on the right, where it has one: `<name>_us`
		Material block = signKit == null ? null : signKit.sign(macawsName);
		if (signKit != null && usSigns && signKit.sign(macawsName + "_us") != null)
			block = signKit.sign(macawsName + "_us");
		return new RoadSign(name, text, block);
	}

	/** The town's name board (Macaw's has five looks, picked as before so its towns draw the same). */
	private RoadSign townBoard(CityWorldGenerator generator) {
		int look = 1 + chunkOdds.getRandomInt(5);
		return sign("town", me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, chunkX, chunkZ),
				"city_" + look + "_sign");
	}

	/** Where a utility pole stands down its chunk, and how many blocks of pole there are under its arm's cell. */
	private static final int POLE_AT = 8, POLE_BLOCKS = 7;
	/**
	 * Overhead lines (7.4): on a street whose roll is under {@code cities.lots.utilityPoles}, in a lower-built
	 * district, each plain straight road chunk stands a pole of {@code #cityworld:fittings/utility_pole} on the kerb
	 * of its west (or north) pavement, the arm from {@code #cityworld:utility_pole/<ns>/<pole>/arm} in the cell
	 * beside its top over the road (turned to face the pole), and strings {@code /wire} through the arms along the
	 * street to the next arm, in this platmap. A wire is told how far it is from the nearer arm by an integer property
	 * {@code distance} and faces that arm, as the mod works it out itself from its neighbours (Yuushya's
	 * {@code CableBlock.updateDistanceFromPost}: worldgen runs no updates, so the line is laid finished). One pole kind
	 * a world. Nothing while the pool is empty, and no dice: the street's roll is a hash of the seed and the street.
	 * <p>
	 * A junction or bend that two or more lines run into carries them on (the owner's 1.21.1 look, 2026-12-06: "can
	 * they do corners? they seem to go short runs"): lines that only cross it go straight over, and where a line
	 * turns, or north-south lines meet east-west ones, a pole stands on the north-west corner in the street lamp's
	 * place (the street names stay on it) with an arm for each. East-west lines hang a block above north-south ones, so
	 * two lines crossing a junction pass.
	 */
	private void drawUtilityLine(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX, int platZ,
			SurroundingRoads roads, int sidewalkLevel) {
		java.util.List<Material> poles = me.daddychurchill.CityWorld.Support.MaterialTags
				.resolve(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_UTILITY_POLE);
		if (poles.isEmpty() || !generator.buildingKinds)
			return;
		Boolean ns = poleRun(generator, platmap, platX, platZ, roads);
		int junction = ns == null ? junctionLines(generator, platmap, platX, platZ) : 0;
		if (ns == null && junction == 0)
			return;
		long h = generator.getWorldSeed() ^ 0x7574696C69747950L; // "utilityP"
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		Material pole = poles.get((int) Math.floorMod(h ^ (h >>> 31), (long) poles.size()));
		Material arm = poleKitPiece(pole, "arm"), wire = poleKitPiece(pole, "wire");
		int lineNS = sidewalkLevel + POLE_BLOCKS, lineEW = lineNS + 1;
		if (ns != null) {
			// the pole on the kerb cell of the west (north) pavement, the arm one cell out over the road
			int px = ns ? sidewalkWidth - 1 : POLE_AT, pz = ns ? POLE_AT : sidewalkWidth - 1;
			int ax = ns ? px + 1 : px, az = ns ? pz : pz + 1;
			int armY = ns ? lineNS : lineEW;
			footing(chunk, px, sidewalkLevel, pz);
			chunk.setBlocks(px, sidewalkLevel + 1, armY + 2, pz, pole);
			if (arm == null)
				return;
			chunk.setBlock(ax, armY, az, arm, ns ? BlockFace.WEST : BlockFace.NORTH);
			if (wire == null)
				return;
			// this chunk's half of the span toward each neighbour along the street that carries the line on
			for (int dir = -1; dir <= 1; dir += 2) {
				int nx = platX + (ns ? 0 : dir), nz = platZ + (ns ? dir : 0);
				if (!carriesOn(generator, platmap, nx, nz, ns))
					continue;
				for (int k = POLE_AT + dir; k >= 0 && k < chunk.width; k += dir)
					layWire(generator, chunk, platmap, platX, platZ, ns, k, wire, armY);
			}
			return;
		}
		// a junction or bend: N 1, S 2, W 4, E 8, the sides a line comes in by
		boolean north = (junction & 1) != 0, south = (junction & 2) != 0, west = (junction & 4) != 0,
				east = (junction & 8) != 0;
		int line = sidewalkWidth, corner = sidewalkWidth - 1; // the lines' cells across, and the corner pole's cell
		boolean turns = (north || south) && (west || east);
		if (turns) {
			// the corner's street lamp gives way to the pole, which is taller than it (its name signs hang on)
			footing(chunk, corner, sidewalkLevel, corner);
			chunk.setBlocks(corner, sidewalkLevel + 1, lineEW + 2, corner, pole);
			if (arm == null)
				return;
			chunk.setBlock(line, lineNS, corner, arm, BlockFace.WEST);
			chunk.setBlock(corner, lineEW, line, arm, BlockFace.NORTH);
		}
		if (wire == null || arm == null)
			return;
		for (int k = 0; k < chunk.width; k++) {
			// north-south down the line's column: from the north edge to the arm, from the arm to the south edge, or
			// right over where a line only crosses
			if (turns ? (k < corner ? north : k > corner && south) : (north && south))
				layWire(generator, chunk, platmap, platX, platZ, true, k, wire, lineNS);
			if (turns ? (k < corner ? west : k > corner && east) : (west && east))
				layWire(generator, chunk, platmap, platX, platZ, false, k, wire, lineEW);
		}
	}

	/**
	 * One cell of wire along a line, at {@code k} down this chunk ({@code ns}: down its z, at x = the line's column;
	 * else down its x): its {@code distance} from the nearer arm and its facing toward it, from where the arms stand
	 * up and down the line (within two chunks each way, in this platmap).
	 */
	private void layWire(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX, int platZ,
			boolean ns, int k, Material wire, int y) {
		int before = Integer.MIN_VALUE, after = Integer.MAX_VALUE;
		for (int c = -2; c <= 2; c++) {
			int at = armAlong(generator, platmap, platX + (ns ? 0 : c), platZ + (ns ? c : 0), ns);
			if (at < 0)
				continue;
			int g = c * chunk.width + at;
			if (g < k)
				before = Math.max(before, g);
			else if (g > k)
				after = Math.min(after, g);
		}
		if (before == Integer.MIN_VALUE || after == Integer.MAX_VALUE)
			return;
		int fromBefore = k - before - 1, fromAfter = after - k - 1;
		int distance = Math.min(15, Math.min(fromBefore, fromAfter));
		// toward the nearer arm; at the middle the mod's tie goes south (east)
		boolean towardLower = fromBefore < fromAfter;
		BlockFace facing = ns ? (towardLower ? BlockFace.NORTH : BlockFace.SOUTH)
				: (towardLower ? BlockFace.WEST : BlockFace.EAST);
		boolean middle = Math.abs(fromBefore - fromAfter) <= 1;
		int wx = ns ? sidewalkWidth : k, wz = ns ? k : sidewalkWidth;
		if (chunk.isEmpty(wx, y, wz))
			chunk.setBlock(wx, y, wz, wire, facing, "distance", Integer.toString(distance), "isend",
					Boolean.toString(middle));
	}

	/** Where the arm of a line along {@code ns} stands down the road chunk at (platX, platZ): -1 for none. */
	private static int armAlong(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, boolean ns) {
		if (platX < 0 || platZ < 0 || platX >= PlatMap.Width || platZ >= PlatMap.Width
				|| !(platmap.getLot(platX, platZ) instanceof RoadLot))
			return -1;
		Boolean run = poleRun(generator, platmap, platX, platZ, new SurroundingRoads(platmap, platX, platZ, true));
		if (run != null)
			return run == ns ? POLE_AT : -1;
		int sides = junctionLines(generator, platmap, platX, platZ);
		boolean turns = (sides & 3) != 0 && (sides & 12) != 0;
		return turns ? sidewalkWidth - 1 : -1;
	}

	/** Whether the road chunk at (platX, platZ) carries a line along {@code ns} on from a neighbour's. */
	private static boolean carriesOn(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, boolean ns) {
		if (platX < 0 || platZ < 0 || platX >= PlatMap.Width || platZ >= PlatMap.Width
				|| !(platmap.getLot(platX, platZ) instanceof RoadLot))
			return false;
		Boolean run = poleRun(generator, platmap, platX, platZ, new SurroundingRoads(platmap, platX, platZ, true));
		if (run != null)
			return run == ns;
		return junctionLines(generator, platmap, platX, platZ) != 0;
	}

	/**
	 * The sides a junction or bend at (platX, platZ) takes a line in by (north 1, south 2, west 4, east 8): each side
	 * whose neighbour is a straight chunk with a line along the way in, when there are two or more; else 0 (a line
	 * that only runs into it ends at its last pole, as it always did).
	 */
	private static int junctionLines(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
		PlatLot lot = platmap.getLot(platX, platZ);
		if (!(lot instanceof RoadLot road) || lot.getClass() != RoadLot.class || road.roundaboutRoad)
			return 0;
		SurroundingRoads roads = new SurroundingRoads(platmap, platX, platZ, true);
		boolean straight = (roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast())
				|| (roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth());
		if (straight || roads.getNeighborCount() < 2)
			return 0;
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		if (district == null || !generator.getSettings().cities.lots().utilityPoleDistricts().contains(district)
				|| road.isBridge(generator, platmap.originX + platX, platmap.originZ + platZ))
			return 0;
		int sides = 0;
		if (roads.toNorth() && lineOf(generator, platmap, platX, platZ - 1) == Boolean.TRUE)
			sides |= 1;
		if (roads.toSouth() && lineOf(generator, platmap, platX, platZ + 1) == Boolean.TRUE)
			sides |= 2;
		if (roads.toWest() && lineOf(generator, platmap, platX - 1, platZ) == Boolean.FALSE)
			sides |= 4;
		if (roads.toEast() && lineOf(generator, platmap, platX + 1, platZ) == Boolean.FALSE)
			sides |= 8;
		return Integer.bitCount(sides) >= 2 ? sides : 0;
	}

	/**
	 * For a survey (the probe's {@code survey:buildings}): "line" for a road chunk that carries an overhead line,
	 * "straight" for a plain straight road chunk that does not, "road" for any other road chunk, null for none.
	 */
	public static String utilityLineSurvey(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
		PlatLot lot = platmap.getLot(platX, platZ);
		if (!(lot instanceof RoadLot))
			return null;
		if (lineOf(generator, platmap, platX, platZ) != null)
			return "line";
		SurroundingRoads roads = new SurroundingRoads(platmap, platX, platZ, true);
		boolean straight = (roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast())
				|| (roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth());
		return straight && lot.getClass() == RoadLot.class ? "straight" : "road";
	}

	private static Boolean lineOf(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ) {
		if (platX < 0 || platZ < 0 || platX >= PlatMap.Width || platZ >= PlatMap.Width
				|| !(platmap.getLot(platX, platZ) instanceof RoadLot))
			return null;
		return poleRun(generator, platmap, platX, platZ, new SurroundingRoads(platmap, platX, platZ, true));
	}

	/**
	 * Whether the road chunk at (platX, platZ) carries a line, and along which axis: TRUE north-south, FALSE
	 * east-west, null for none (a junction, a bend, a bridge, a market or boulevard street, a district without
	 * lines, or a street whose roll says no).
	 */
	private static Boolean poleRun(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ,
			SurroundingRoads roads) {
		PlatLot lot = platmap.getLot(platX, platZ);
		if (!(lot instanceof RoadLot road) || lot.getClass() != RoadLot.class)
			return null;
		boolean ns = roads.toNorth() && roads.toSouth() && !roads.toWest() && !roads.toEast();
		boolean ew = roads.toWest() && roads.toEast() && !roads.toNorth() && !roads.toSouth();
		if (ns == ew)
			return null;
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		if (district == null || !generator.getSettings().cities.lots().utilityPoleDistricts().contains(district))
			return null;
		int chunkX = platmap.originX + platX, chunkZ = platmap.originZ + platZ;
		long key = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(chunkX, chunkZ);
		if (key == Long.MIN_VALUE || road.isBridge(generator, chunkX, chunkZ)
				|| me.daddychurchill.CityWorld.worldgen.Spawns.pedestrianStreet(generator, lot, chunkX, chunkZ)
				|| me.daddychurchill.CityWorld.worldgen.Spawns.boulevard(generator, lot, chunkX, chunkZ))
			return null;
		long h = generator.getWorldSeed() ^ 0x706F6C65735F7374L ^ key; // "poles_st"
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0p-53 < generator.getSettings().cities.lots().utilityPoles() ? ns : null;
	}

	/**
	 * Traffic lights (7.4): at a junction of three or four streets in a built-up district whose roll is under
	 * {@code cities.lots.trafficLights}, the two corners without a street lamp each stand a post of
	 * {@code #cityworld:traffic_light/<light's namespace>/<its path>/post} three high, and beside its top a head
	 * from {@code #cityworld:fittings/traffic_light} toward each of two streets (which two by
	 * {@code roads.driveOnLeft}: every street into the junction has one, near side or far side), lamps to the
	 * arriving traffic and back to the post (turned by the furniture map's {@code facingOffset}). One head kind a junction, by position. Nothing while the pool is empty.
	 */
	private void drawTrafficLights(CityWorldGenerator generator, RealBlocks chunk, PlatMap platmap, int platX,
			int platZ, SurroundingRoads roads, int sidewalkLevel) {
		java.util.List<Material> heads = me.daddychurchill.CityWorld.Support.MaterialTags
				.resolve(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_TRAFFIC_LIGHT);
		if (heads.isEmpty() || !generator.buildingKinds || getClass() != RoadLot.class
				|| roads.getNeighborCount() < 3)
			return;
		String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
		if (district == null || !generator.getSettings().cities.lots().trafficLightDistricts().contains(district))
			return;
		int chunkX = platmap.originX + platX, chunkZ = platmap.originZ + platZ;
		if (isBridge(generator, chunkX, chunkZ))
			return;
		long h = generator.getWorldSeed() ^ 0x7369676E616C735FL; // "signals_"
		h ^= chunkX * 0xC2B2AE3D27D4EB4FL ^ chunkZ * 0x165667B19E3779F9L;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		if ((h >>> 11) * 0x1.0p-53 >= generator.getSettings().cities.lots().trafficLights())
			return;
		Material head = heads.get((int) Math.floorMod(h, (long) heads.size()));
		Material post = signalPiece(head, "post");
		boolean left = generator.getSettings().driveOnLeft;
		int w = chunk.width, y = sidewalkLevel;
		// the north-west and south-east corners hold the street lamps and their name signs, so the signals stand on
		// the other two: a post on each, and a head off it toward each street whose traffic it faces (a near-side
		// signal for one street, a far-side one across the junction for the other)
		if (left) {
			signals(chunk, roads, head, post, y, w - 2, 2, BlockFace.NORTH, BlockFace.WEST);
			signals(chunk, roads, head, post, y, 1, w - 3, BlockFace.SOUTH, BlockFace.EAST);
		} else {
			signals(chunk, roads, head, post, y, w - 3, 1, BlockFace.SOUTH, BlockFace.EAST);
			signals(chunk, roads, head, post, y, 2, w - 2, BlockFace.NORTH, BlockFace.WEST);
		}
	}

	/** A post at (postX, postZ) and a head in the cell beside it toward each of {@code lamps} with a street there. */
	private static void signals(RealBlocks chunk, SurroundingRoads roads, Material head, Material post, int y,
			int postX, int postZ, BlockFace... lamps) {
		int top = y + 3;
		java.util.List<BlockFace> hung = new java.util.ArrayList<>();
		for (BlockFace face : lamps) {
			boolean street = switch (face) {
				case NORTH -> roads.toNorth();
				case SOUTH -> roads.toSouth();
				case EAST -> roads.toEast();
				default -> roads.toWest();
			};
			if (street && chunk.isEmpty(postX + face.getModX(), top, postZ + face.getModZ()))
				hung.add(face);
		}
		if (hung.isEmpty())
			return;
		for (int at = y + 1; at <= top; at++)
			if (!chunk.isEmpty(postX, at, postZ))
				return;
		if (post != null) {
			footing(chunk, postX, y, postZ);
			chunk.setBlocks(postX, y + 1, top + 1, postZ, post);
		}
		// lamps to the traffic, back to the post (the furniture map's facingOffset turns a mod whose facing names a
		// back: Yuushya's)
		for (BlockFace face : hung)
			chunk.setFurniture(postX + face.getModX(), top, postZ + face.getModZ(), head,
					me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(head, face));
	}

	/**
	 * Under a post standing on the pavement: where the cell's top is not a whole block (a slab pavement, a plant), the
	 * smooth stone base the lamp posts stand on, so the post does not float half a block over a slab (the owner's
	 * traffic lights on the cyberpunk look's slab pavement, 2026-12-06).
	 */
	private static void footing(RealBlocks chunk, int x, int y, int z) {
		if (!chunk.isSturdyTop(x, y, z))
			chunk.setBlock(x, y, z, lightpostbaseMaterial);
	}

	/** A traffic light's post, by tag: {@code #cityworld:traffic_light/<namespace>/<head>/<piece>}. */
	private static Material signalPiece(Material head, String piece) {
		var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(head.getBlock());
		java.util.List<Material> found = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(
				me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:traffic_light/" + id.getNamespace() + "/"
						+ id.getPath() + "/" + piece));
		return found.isEmpty() ? null : found.get(0);
	}

	/** A utility pole's arm or wire, by tag: {@code #cityworld:utility_pole/<namespace>/<pole>/<piece>}. */
	private static Material poleKitPiece(Material pole, String piece) {
		var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(pole.getBlock());
		java.util.List<Material> found = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(
				me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:utility_pole/" + id.getNamespace() + "/"
						+ id.getPath() + "/" + piece));
		return found.isEmpty() ? null : found.get(0);
	}

	/** A limit as the mod has a sign for it: 10 to 120 in tens. */
	private static int rounded(int limit) {
		return Math.max(10, Math.min(120, Math.round(limit / 10f) * 10));
	}

	/**
	 * A sign for the traffic travelling {@code travel}, facing it, on its driver's side of the road (the right, or the
	 * left with {@code left}), at the end of this chunk where that traffic comes in ({@code entering}) or goes out.
	 * An unrotated Macaw's sign shows its face to the north (its model's north face carries the picture), so a sign
	 * faces the way it is read from: against the traffic.
	 */
	private void signFor(RealBlocks chunk, RoadSign sign, BlockFace travel, boolean entering, int y, boolean end,
			boolean left) {
		int in = 1, out = chunk.width - 2;
		boolean positive = travel == BlockFace.EAST || travel == BlockFace.SOUTH;
		int along = entering == positive ? in : out; // coming in at its back edge, going out at its front
		BlockFace side = rightOf(travel);
		if (left)
			side = side.getOppositeFace();
		int beside = side == BlockFace.EAST || side == BlockFace.SOUTH ? out : in;
		boolean alongX = travel == BlockFace.EAST || travel == BlockFace.WEST;
		placeRoadSign(chunk, sign, alongX ? along : beside, y, alongX ? beside : along, travel.getOppositeFace(), end);
	}

	/** The right-hand side of the traffic travelling {@code travel} (seen from above: north up, east right). */
	private static BlockFace rightOf(BlockFace travel) {
		return travel == BlockFace.NORTH ? BlockFace.EAST : travel == BlockFace.EAST ? BlockFace.SOUTH
				: travel == BlockFace.SOUTH ? BlockFace.WEST : BlockFace.NORTH;
	}

	/** Whether the platmap holding that chunk is wild — the dry plan, which builds no platmap (read at drawing time). */
	private static boolean wildPlatmap(CityWorldGenerator generator, int chunkX, int chunkZ) {
		return generator.isWildernessAt(chunkX, chunkZ);
	}

	/**
	 * A sign on a rod at a sidewalk cell, if the cell is free; nothing without the sign. {@code end} is the mod's
	 * second face of a two-faced sign (the end of a limit, leaving a town). The post stands on a smooth stone base
	 * set into the pavement, like the lamp posts ({@link #lightpostbaseMaterial}): a slab or a plant there is
	 * replaced by the base, never by the post (a post sunk into a slab cell left a hole beside it, the owner's
	 * 1.20.1 look); over a hole (decay), no sign.
	 */
	private void placeRoadSign(RealBlocks chunk, RoadSign road, int x, int y, int z, BlockFace facing, boolean end) {
		if (road == null || !chunk.isEmpty(x, y + 1, z) || !chunk.isEmpty(x, y + 2, z) || !chunk.isEmpty(x, y + 3, z)
				|| chunk.isEmpty(x, y, z))
			return;
		chunk.setBlock(x, y, z, lightpostbaseMaterial);
		int base = y + 1;
		// Immersive Vehicles' signs first (they carry the town's name), on a pole in place of the rod
		String name = end ? road.name() + "_end" : road.name();
		int lift = me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(chunk.getWorld());
		var access = chunk.getWorld().getChunk(chunk.sectionX, chunk.sectionZ);
		if (me.daddychurchill.CityWorld.worldgen.PoleSigns.place(access, name, road.text(), chunk.getBlockX(x),
				base + lift, y + 3 + lift, chunk.getBlockZ(z), facing))
			return;
		// Ultimate Car Mod's: the words on a text sign on its post — for the town's name always, for the rest only
		// where no picture sign exists (Macaw's limits and STOP read better than words, the owner's call)
		Material sign = road.macaws();
		if (signKit != null && signKit.textSigns() && (sign == null || road.name().equals("town"))) {
			chunk.setBlocks(x, base, y + 3, z, signKit.rod != null ? signKit.rod : Material.SPRUCE_FENCE);
			signKit.textSign(chunk, x, y + 3, z, facing, signText(road, end));
			return;
		}
		if (sign == null)
			return;
		Material rod = signKit.pictureRod != null ? signKit.pictureRod : signKit.rod;
		chunk.setBlocks(x, base, y + 3, z, rod != null ? rod : Material.SPRUCE_FENCE);
		net.minecraft.world.level.block.state.BlockState state = sign.withFacing(facing);
		if (end)
			state = Material.withProperty(state, "end", "true");
		chunk.setBlockState(x, y + 3, z, state);
	}

	/** The words for a sign that is text (Ultimate Car Mod's): the sign's name in capitals, its number or town. */
	static String[] signText(RoadSign road, boolean end) {
		String head = road.name().replace('_', ' ').toUpperCase(java.util.Locale.ROOT);
		return switch (road.name()) {
			case "town" -> end ? new String[] { road.text(), "", "Thanks for", "visiting" }
					: new String[] { "Welcome to", road.text() };
			case "speed_limit" -> end ? new String[] { "END OF", head, road.text() } : new String[] { head, road.text() };
			default -> end ? new String[] { "END", head } : new String[] { head };
		};
	}

	private final static double oddsOfDecayedSign = Odds.oddsExtremelyLikely;

	protected void generateStreetSign(CityWorldGenerator generator, RealBlocks chunk, int sidewalkLevel, int x, int z) {
		int cx = chunk.sectionX;
		int cz = chunk.sectionZ;
		int y = sidewalkLevel + lightpostHeight;

		// decay or not?
		if (roadsDecay(generator)) {

			// put the signs up
			if (chunkOdds.playOdds(oddsOfDecayedSign)) {
				String[] odonym = generator.odonymProvider.generateNorthSouthStreetOdonym(generator, cx, cz);
				generator.odonymProvider.decaySign(chunkOdds, odonym);
				chunk.setWallSign(x, y, z - 1, BlockFace.NORTH, odonym);
			}
			if (chunkOdds.playOdds(oddsOfDecayedSign)) {
				String[] odonym = generator.odonymProvider.generateNorthSouthStreetOdonym(generator, cx, cz);
				generator.odonymProvider.decaySign(chunkOdds, odonym);
				chunk.setWallSign(x, y, z + 1, BlockFace.SOUTH, odonym);
			}
			if (chunkOdds.playOdds(oddsOfDecayedSign)) {
				String[] odonym = generator.odonymProvider.generateWestEastStreetOdonym(generator, cx, cz);
				generator.odonymProvider.decaySign(chunkOdds, odonym);
				chunk.setWallSign(x - 1, y, z, BlockFace.WEST, odonym);
			}
			if (chunkOdds.playOdds(oddsOfDecayedSign)) {
				String[] odonym = generator.odonymProvider.generateWestEastStreetOdonym(generator, cx, cz);
				generator.odonymProvider.decaySign(chunkOdds, odonym);
				chunk.setWallSign(x + 1, y, z, BlockFace.EAST, odonym);
			}
		} else {

			// compute the name for the roads
			String[] odonymNorthSouth = generator.odonymProvider.generateNorthSouthStreetOdonym(generator, cx, cz);
			String[] odonymWestEast = generator.odonymProvider.generateWestEastStreetOdonym(generator, cx, cz);

			// put the signs up
			chunk.setWallSign(x, y, z - 1, BlockFace.NORTH, odonymNorthSouth);
			chunk.setWallSign(x, y, z + 1, BlockFace.SOUTH, odonymNorthSouth);
			chunk.setWallSign(x - 1, y, z, BlockFace.WEST, odonymWestEast);
			chunk.setWallSign(x + 1, y, z, BlockFace.EAST, odonymWestEast);
		}
	}

	private void generateDoor(RealBlocks chunk, int x, int y, int z, BlockFace direction) {
		switch (chunkOdds.getRandomInt(5)) {
		case 1:
			chunk.setBlocks(x, y, y + 2, z, Material.BRICKS);
			break;
		case 2:
			chunk.setFenceDoor(x, y, y + 2, z, Material.IRON_BARS, direction);
			break;
		case 3:
			chunk.setBlocks(x, y, y + 2, z, Material.AIR);
			break;
//		case 4:
//			chunk.setIronDoor(x, y, z, direction);
//			break;
		default:
			chunk.setDoor(x, y, z, Material.BIRCH_DOOR, direction);
			break;
		}
	}

	protected void generateRoundedOut(CityWorldGenerator generator, DataContext context, SupportBlocks chunk, int x,
			int z, boolean toNorth, boolean toEast) {
		int sidewalkLevel = getSidewalkLevel(generator);

		// long bits
		for (int i = 0; i < 4; i++) {
			paveSidewalk(generator, chunk, toNorth ? x + 3 : x, sidewalkLevel, z + i, false);
			paveSidewalk(generator, chunk, x + i, sidewalkLevel, toEast ? z + 3 : z, false);
		}

		// little notch
		paveSidewalk(generator, chunk, toNorth ? x + 2 : x + 1, sidewalkLevel, toEast ? z + 2 : z + 1, false);
	}

	private void generateTreat(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z) {

		// cool stuff?
		if (generator.getSettings().treasuresInSewers && chunkOdds.playOdds(generator.getSettings().oddsOfTreasureInSewers)) {
			chunk.setChest(generator, x, y, z, chunkOdds, generator.lootProvider, LootLocation.SEWER);
		}
	}

	private void generateTrick(CityWorldGenerator generator, SupportBlocks chunk, int x, int y, int z) {

		// not so cool stuff?
		generator.spawnProvider.setSpawnOrSpawner(generator, chunk, chunkOdds, x, y, z,
				generator.getSettings().spawnersInSewers, generator.spawnProvider.itemsEntities_Sewers);
	}
}
