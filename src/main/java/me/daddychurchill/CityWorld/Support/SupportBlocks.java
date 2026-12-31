package me.daddychurchill.CityWorld.Support;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plugins.LootProvider;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.Block;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Location;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * The decoration half of the block seam — everything that writes into a <em>live</em> world rather
 * than a chunk under construction. Its sibling {@link InitialBlocks} covers the generation half.
 *
 * <p>The whole class rests on one abstract primitive, {@link #getActualBlock(int, int, int)}, which
 * subclasses ({@code RealBlocks}, {@code RelativeBlocks}, {@code WorldBlocks}, {@code CornerBlocks})
 * define to map their own coordinate space onto a real position. That is why it binds to a
 * {@link LevelAccessor} — which {@code AbstractBlocks} deliberately does not have, since the
 * generation side has no world to speak of yet.
 *
 * <h2>Porting note: the read-modify-write idiom is gone</h2>
 *
 * <p>The original repeatedly did:
 *
 * <pre>{@code
 * block.setType(material, false);           // write the default state
 * BlockData data = block.getBlockData();    // read it back, mutably
 * ((Directional) data).setFacing(facing);   // adjust
 * block.setBlockData(data, doPhysics);      // write it again
 * }</pre>
 *
 * <p>because Bukkit's {@code BlockData} was a mutable object you could only obtain from a placed
 * block. A modern {@link BlockState} is immutable and reachable straight from the block, so the
 * port derives the finished state first and writes <em>once</em>:
 *
 * <pre>{@code
 * setActualBlock(x, y, z, with(stateOf(material), HORIZONTAL_FACING, dir));
 * }</pre>
 *
 * <p>Same result, half the writes, and no window where a half-configured block is in the world.
 * The Bukkit {@code instanceof} chains ({@code Directional}, {@code Bisected}, {@code Levelled} …)
 * become {@code hasProperty} guards, which is what those interfaces really tested for; {@link #with}
 * is that translation and leaves the state untouched when the property is absent — exactly as the
 * old {@code instanceof} test fell through.
 */
public abstract class SupportBlocks extends AbstractBlocks {

	protected final LevelAccessor world;

	/** The live level this decorates — needed by lots that spin up their own {@link WorldBlocks}. */
	public final LevelAccessor getWorld() { return world; }

	private boolean doPhysics;
	private boolean doClearData;

	/** The world's generator: its language is what a sign's fixed words are written in. */
	private final CityWorldGenerator writtenBy;

	/** Whether the world was made with 8.2 or later ({@code CityWorldGenerator.flatWalls}). */
	public final boolean madeFlatWalls() {
		return writtenBy != null && writtenBy.flatWalls;
	}

	SupportBlocks(CityWorldGenerator generator, LevelAccessor world) {
		super(generator);
		this.writtenBy = generator;

		this.world = world;

		doPhysics = false;
		doClearData = false;
	}

	public abstract Block getActualBlock(int x, int y, int z);

	public final boolean getDoPhysics() {
		return doPhysics;
	}

	public final boolean setDoPhysics(boolean dophysics) {
		boolean was = doPhysics;
		doPhysics = dophysics;
		return was;
	}

	public final boolean getDoClearData() {
		return doClearData;
	}

	public final void setDoClearData(boolean docleardata) {
		boolean was = doClearData;
		doClearData = docleardata;
	}

	@Override
	public final void setBlockIfEmpty(int x, int y, int z, Material material) {
		Block block = getActualBlock(x, y, z);
		if (isEmpty(block) && !isEmpty(x, y - 1, z))
			setActualBlock(block, material, getDoPhysics(x, z));
	}

	private boolean getDoPhysics(int x, int z) {
		boolean thisDoPhysics = doPhysics;
		if (thisDoPhysics)
			thisDoPhysics = !onEdgeXZ(x, z);
		return thisDoPhysics;
	}

	private void setActualBlock(Block block, Material material, boolean thisDoPhysics) {
		block.setType(material, thisDoPhysics);
	}

	/** Write a fully derived state, honouring the physics rules for this column. */
	private void setActualBlock(int x, int y, int z, BlockState state) {
		getActualBlock(x, y, z).setBlockData(state, getDoPhysics(x, z));
	}

	/**
	 * Write an exact block state — every property already set, as a stencil captured from a real build
	 * holds them. Not for pool furniture: that goes through {@link #setFurniture}, which places the
	 * whole of a multi-block piece.
	 */
	public final void setBlockState(int x, int y, int z, BlockState state) {
		setActualBlock(x, y, z, state);
	}

	/** Set a boolean property by name on the block already there (a mod's own property, e.g. Railcraft's
	 *  {@code reversed}); nothing when the block has none of that name. */
	public final void setBlockProperty(int x, int y, int z, String name, boolean value) {
		BlockState state = getActualBlock(x, y, z).getBlockData();
		for (Property<?> p : state.getProperties())
			if (p instanceof net.minecraft.world.level.block.state.properties.BooleanProperty b && b.getName().equals(name)) {
				setActualBlock(x, y, z, state.setValue(b, value));
				return;
			}
	}

	@Override
	public final void setBlock(int x, int y, int z, Material material) {
		// declared furniture takes the furniture path here too (the hospital's desk toppers came
		// through this overload, and their stacks never varied — owner-spotted)
		if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.isDeclared(material)) {
			setFurniture(x, y, z, material, BlockFace.SELF);
			return;
		}
		if (clings(material)) {
			setActualBlock(x, y, z, clinging(stateOf(material), x, y, z, BlockFace.SELF));
			return;
		}
		setActualBlock(getActualBlock(x, y, z), material, getDoPhysics(x, z));
	}

	/** A block that is nothing but the sides it covers: glow lichen, a sculk vein, a clump of resin. */
	private static boolean clings(Material material) {
		BlockState state = stateOf(material);
		return state != null && state.getBlock() instanceof net.minecraft.world.level.block.MultifaceBlock;
	}

	/**
	 * Such a block on a side that holds it: the one asked for, else the one across from it, else the floor, a wall or
	 * the ceiling. One with no side at all is drawn by the game as a cube of lichen hanging in the air (CityWorld's wall
	 * pieces had been that since they came from a pool: found 2026-12-30, about one a chunk of a city).
	 */
	private BlockState clinging(BlockState state, int x, int y, int z, BlockFace wanted) {
		Direction first = wanted.toDirection();
		java.util.List<Direction> sides = new java.util.ArrayList<>();
		if (first != null) {
			sides.add(first);
			sides.add(first.getOpposite());
		}
		sides.addAll(java.util.List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST,
				Direction.UP));
		for (Direction side : sides) {
			int bx = x + side.getStepX(), bz = z + side.getStepZ();
			if (bx < 0 || bx > 15 || bz < 0 || bz > 15)
				continue;
			Block behind = getActualBlock(bx, y + side.getStepY(), bz);
			if (behind.getBlockData().isFaceSturdy(behind.getLevel(), behind.getPos(), side.getOpposite()))
				return with(state, net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(side), true);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private boolean isType(Block block, Material... types) {
		Material type = block.getType();
		for (Material test : types)
			if (type == test)
				return true;
		return false;
	}

	public final boolean isType(int x, int y, int z, Material type) {
		return getActualBlock(x, y, z).getType() == type;
	}

	public final boolean isOfTypes(int x, int y, int z, Material... types) {
		return isType(getActualBlock(x, y, z), types);
	}

	public final void setBlockIfNot(int x, int y, int z, Material... types) {
		if (!isOfTypes(x, y, z, types))
			setBlock(x, y, z, types[0]);
	}

	private boolean isEmpty(Block block) {
		return block.isEmpty();
	}

	// NOTE the original special-cased the chunk edges here: under Bukkit, testing .isEmpty() on or
	// near the edge (0, 1, 14, 15) threw when CityWorld was the default world generator, so edge
	// columns were compared against Material.AIR instead. Both spellings are BlockState.isAir() now
	// and neither reaches outside the chunk, so the workaround is gone.
	@Override
	public final boolean isEmpty(int x, int y, int z) {
		return getActualBlock(x, y, z).isEmpty();
	}

	public final boolean isPartiallyEmpty(int x, int y1, int y2, int z) {
		for (int y = y1; y < y2; y++) {
			if (isEmpty(x, y, z))
				return true;
		}
		return false;
	}

	public final boolean isPartiallyEmpty(int x1, int x2, int y1, int y2, int z1, int z2) {
		for (int x = x1; x < x2; x++) {
			for (int y = y1; y < y2; y++) {
				for (int z = z1; z < z2; z++) {
					if (isEmpty(x, y, z))
						return true;
				}
			}
		}
		return false;
	}

	/**
	 * True if this block presents a solid, load-bearing top face — something you could stand a fitting
	 * on. False for carpets, plants, snow layers and the rest of the loose cover that overgrowth drapes
	 * over a roof, which {@link #isEmpty} still counts as filled.
	 */
	public final boolean isSturdyTop(int x, int y, int z) {
		Block block = getActualBlock(x, y, z);
		return block.getBlockData().isFaceSturdy(block.getLevel(), block.getPos(), Direction.UP);
	}

	/** Whether the block here has a whole underside: a ceiling (a slab floor's too), not a lamp or a sign. */
	public final boolean isSturdyBottom(int x, int y, int z) {
		Block block = getActualBlock(x, y, z);
		return block.getBlockData().isFaceSturdy(block.getLevel(), block.getPos(), Direction.DOWN);
	}

	public abstract boolean isSurroundedByEmpty(int x, int y, int z);

	public final boolean isWater(int x, int y, int z) {
		return isOfTypes(x, y, z, Material.WATER);
//		return getActualBlock(x, y, z).isLiquid();
	}

	@Override
	public boolean isWaterAt(int x, int y, int z) {
		return getActualBlock(x, y, z).getBlockData().getFluidState().is(net.minecraft.tags.FluidTags.WATER);
	}

	public abstract boolean isByWater(int x, int y, int z);

	public final Location getBlockLocation(int x, int y, int z) {
		Block block = getActualBlock(x, y, z);
		return new Location(world, block.getX(), block.getY(), block.getZ());
	}

	@Override
	public final void setAtmosphereBlock(int x, int y, int z, Material material) {
		setBlock(x, y, z, material);
		// West
		if (x > 0)
			clearFacing(x - 1, y, z, BlockFace.EAST);
		// East
		if (x < 15)
			clearFacing(x + 1, y, z, BlockFace.WEST);
		// North
		if (z > 0)
			clearFacing(x, y, z - 1, BlockFace.SOUTH);
		// South
		if (z < 15)
			clearFacing(x, y, z + 1, BlockFace.NORTH);
	}

	/**
	 * Break a neighbour's connection back towards the block we just placed. Unlike everywhere else
	 * in this class, this reads an existing state rather than deriving one from a material, so it
	 * keeps the original's read-modify-write shape — and its catch-all, which guarded against
	 * Bukkit throwing on access near the chunk edge.
	 */
	private void clearFacing(int x, int y, int z, BlockFace face) {
		try {
			Property<Boolean> faceProp = Material.faceProperty(face);
			Block block = getActualBlock(x, y, z);
			BlockState state = block.getBlockData();
			if (faceProp != null && state.hasProperty(faceProp))
				block.setBlockData(state.setValue(faceProp, false), false);
		} catch (Exception ignored) {

		}
	}

	@Override
	public final void clearBlock(int x, int y, int z) {
		getActualBlock(x, y, z).setType(Material.AIR, getDoPhysics(x, z));
	}

	@Override
	public final void setWalls(int x1, int x2, int y1, int y2, int z1, int z2, Material material) {
		if (material.hasFaces()) {
			setBlocks(x1 + 1, x2 - 1, y1, y2, z1, z1 + 1, material, BlockFace.EAST, BlockFace.WEST); // N
			setBlocks(x1 + 1, x2 - 1, y1, y2, z2 - 1, z2, material, BlockFace.EAST, BlockFace.WEST); // S
			setBlocks(x1, x1 + 1, y1, y2, z1 + 1, z2 - 1, material, BlockFace.SOUTH, BlockFace.NORTH); // W
			setBlocks(x2 - 1, x2, y1, y2, z1 + 1, z2 - 1, material, BlockFace.SOUTH, BlockFace.NORTH); // E
			setBlocks(x1, y1, y2, z1, material, BlockFace.SOUTH, BlockFace.EAST); // NW
			setBlocks(x1, y1, y2, z2 - 1, material, BlockFace.NORTH, BlockFace.EAST); // SW
			setBlocks(x2 - 1, y1, y2, z1, material, BlockFace.SOUTH, BlockFace.WEST); // NE
			setBlocks(x2 - 1, y1, y2, z2 - 1, material, BlockFace.NORTH, BlockFace.WEST); // SE
		} else {
			setBlocks(x1, x2, y1, y2, z1, z1 + 1, material); // N
			setBlocks(x1, x2, y1, y2, z2 - 1, z2, material); // S
			setBlocks(x1, x1 + 1, y1, y2, z1 + 1, z2 - 1, material); // W
			setBlocks(x2 - 1, x2, y1, y2, z1 + 1, z2 - 1, material); // E
		}
	}

	public final void fillBlocks(int x1, int x2, int y, int z1, int z2, Material material) {
		fillBlocks(x1, x2, y, y + 1, z1, z2, material);
	}

	private void fillBlocks(int x1, int x2, int y1, int y2, int z1, int z2, Material material) {
		if (!material.hasFaces()) {
			setBlocks(x1, x2, y1, y2, z1, z2, material);
		}
		setBlocks(x1, x2, y1, y2, z1, z2, material, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);
		setBlocks(x1 + 1, x2 - 1, y1, y2, z1, z1 + 1, material, BlockFace.EAST, BlockFace.WEST, BlockFace.SOUTH); // N
		setBlocks(x1 + 1, x2 - 1, y1, y2, z2 - 1, z2, material, BlockFace.EAST, BlockFace.WEST, BlockFace.NORTH); // S
		setBlocks(x1, x1 + 1, y1, y2, z1 + 1, z2 - 1, material, BlockFace.SOUTH, BlockFace.NORTH, BlockFace.EAST); // W
		setBlocks(x2 - 1, x2, y1, y2, z1 + 1, z2 - 1, material, BlockFace.SOUTH, BlockFace.NORTH, BlockFace.WEST); // E
		setBlocks(x1, y1, y2, z1, material, BlockFace.SOUTH, BlockFace.EAST); // NW
		setBlocks(x1, y1, y2, z2 - 1, material, BlockFace.NORTH, BlockFace.EAST); // SW
		setBlocks(x2 - 1, y1, y2, z1, material, BlockFace.SOUTH, BlockFace.WEST); // NE
		setBlocks(x2 - 1, y1, y2, z2 - 1, material, BlockFace.NORTH, BlockFace.WEST); // SE
	}

	@Override
	public final int setLayer(int blocky, Material material) {
		setBlocks(0, width, blocky, blocky + 1, 0, width, material);
		return blocky + 1;
	}

	@Override
	public final int setLayer(int blocky, int height, Material material) {
		setBlocks(0, width, blocky, blocky + height, 0, width, material);
		return blocky + height;
	}

	@Override
	public final int setLayer(int blocky, int height, int inset, Material material) {
		setBlocks(inset, width - inset, blocky, blocky + height, inset, width - inset, material);
		return blocky + height;
	}

	// @@ I REALLY NEED TO FIGURE A DIFFERENT WAY TO DO THIS
	final boolean isNonstackableBlock(Block block) { // either because it really isn't or it just doesn't look
		// good
		return !block.getType().isOccluding();
	}

	public final boolean isNonstackableBlock(int x, int y, int z) {
		return isNonstackableBlock(getActualBlock(x, y, z));
	}

	private int clamp(double value, int min, int max) {
		return Mth.floor((value - Mth.floor(value)) * (max - min)) + min;
	}

	public final void setBlock(int x, int y, int z, Material material, boolean light) {
		setActualBlock(x, y, z, with(stateOf(material), BlockStateProperties.LIT, light));
	}

	/** A lantern (or soul/copper lantern) hung <em>under</em> a block or chain — sets the HANGING state so
	 *  it dangles instead of standing (a plain {@code setBlock} gives the floor-standing variant). */
	public final void setHangingLantern(int x, int y, int z, Material material) {
		BlockState state = with(stateOf(material), BlockStateProperties.HANGING, true);
		// A mod's light may be told where it is by a property of its own and not by the game's `hanging`
		// (Yuushya's hanging and ring lights: `face` = floor, wall or ceiling; left as they came they stood on
		// the air under the ceiling, 1,132 of them in one probe, 2026-12-04). What the furniture map says of the
		// block is set here as it is for any piece of furniture: `props`, and `vary`.
		var spec = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(material);
		for (var prop : spec.props().entrySet())
			state = withNamedValue(state, prop.getKey(), prop.getValue());
		if (!spec.vary().isEmpty())
			state = withVaried(state, spec.vary(), x, y, z);
		setActualBlock(x, y, z, state);
	}

	/** A trapdoor set OPEN — it stands vertical on its {@code facing} side, a raised panel: a toilet lid, a
	 *  cabinet door, a shelf front. A plain {@code setBlock} gives it flat (closed). */
	public final void setOpenTrapdoor(int x, int y, int z, Material material, BlockFace facing) {
		setActualBlock(x, y, z, with(withDirection(stateOf(material), facing), BlockStateProperties.OPEN, true));
	}

	/** A button/lever attached to the SIDE of a block (attach-face WALL), sticking out toward {@code facing}
	 *  (so it attaches to the block behind it). A plain {@code setBlock} gives the floor-standing variant. */
	public final void setWallButton(int x, int y, int z, Material material, BlockFace facing) {
		setActualBlock(x, y, z,
				with(withDirection(stateOf(material), facing), BlockStateProperties.ATTACH_FACE, AttachFace.WALL));
	}

	/** Leaves that never decay — sets PERSISTENT so hand-built trees (zoo/biodome/decor) keep their canopy
	 *  even when the trunk is thin or interrupted. A plain {@code setBlock} leaves PERSISTENT false, so
	 *  leaves more than a few blocks from a log rot away. */
	public final void setLeaves(int x, int y, int z, Material material) {
		setActualBlock(x, y, z, with(stateOf(material), BlockStateProperties.PERSISTENT, true));
	}

	/** A "pipe" block (chorus plant, iron bars, glass pane, …) with the given side connections switched on,
	 *  so a stalk/run actually joins up instead of rendering as loose cubes. Faces map to the block's
	 *  {@code NORTH/SOUTH/EAST/WEST/UP/DOWN} boolean properties; absent ones are ignored. */
	public final void setPipeBlock(int x, int y, int z, Material material, BlockFace... connections) {
		BlockState state = stateOf(material);
		for (BlockFace face : connections)
			state = withPipe(state, face);
		setActualBlock(x, y, z, state);
	}

	private static BlockState withPipe(BlockState state, BlockFace face) {
		Direction dir = face.toDirection();
		if (dir == null)
			return state;
		return with(state, switch (dir) {
		case NORTH -> BlockStateProperties.NORTH;
		case SOUTH -> BlockStateProperties.SOUTH;
		case EAST -> BlockStateProperties.EAST;
		case WEST -> BlockStateProperties.WEST;
		case UP -> BlockStateProperties.UP;
		case DOWN -> BlockStateProperties.DOWN;
		}, true);
	}

	/**
	 * Place a block whose state carries a magnitude, from a 0..1 fraction of its range — the old
	 * {@code Ageable} / {@code Levelled} / {@code Snow} trio. Each of those exposed its own
	 * getMaximum*(); modern blocks all express it as one integer property, so
	 * {@link #withScaledLevel} finds whichever the block actually has.
	 */
	public final void setBlock(int x, int y, int z, Material material, double level) {
		setActualBlock(x, y, z, asGenerated(withScaledLevel(stateOf(material), level)));
	}

	/**
	 * A plant that knows the difference between planted and generated is told it was generated: Cobblemon's berry
	 * bushes carry a {@code generated} property, and only a generated bush at fruiting age fills its own fruit when
	 * its block entity loads (a planted one stands at age 5 with nothing to pick). Any block without the property
	 * is unchanged.
	 */
	private static BlockState asGenerated(BlockState state) {
		for (Property<?> property : state.getProperties())
			if (property instanceof net.minecraft.world.level.block.state.properties.BooleanProperty flag
					&& property.getName().equals("generated"))
				return state.setValue(flag, true);
		return state;
	}

	/**
	 * Note: this no longer fills the cauldron. The 1.13 flattening split Bukkit's one levelled
	 * CAULDRON into an empty {@code cauldron} plus {@code water_cauldron}/{@code lava_cauldron},
	 * and only the latter carry a level — so the level lands on a block with nowhere to put it and
	 * is dropped. Left as-is deliberately: picking the filled variant is a decoration concern, and
	 * decoration (with the callers that reach this) is Phase 5.
	 */
	public final void setCauldron(int x, int y, int z, Odds odds) {
		setBlock(x, y, z, Material.CAULDRON, odds.getRandomDouble());
	}

	public final void colorizeBlocks(int x1, int x2, int y1, int y2, int z1, int z2, Material find, Colors colors) {
		for (int x = x1; x < x2; x++) {
			for (int y = y1; y < y2; y++) {
				for (int z = z1; z < z2; z++) {
					if (isType(x, y, z, find))
						setBlock(x, y, z, colors.getTerracotta());
				}
			}
		}
	}

	public final void setBlockRandomly(int x, int y, int z, Odds odds, Material... materials) {
		setBlock(x, y, z, odds.getRandomMaterial(materials));
	}

	public final void setVine(int x, int y, int z, BlockFace... faces) {
		setActualBlock(x, y, z, Material.VINE.withFaces(faces));
	}

	public final void setVines(int x, int y1, int y2, int z, BlockFace... faces) {
		for (int y = y1; y < y2; y++)
			setVine(x, y, z, faces);
	}

	public final void setBlock(int x, int y, int z, Material material, RailShape shape, boolean powered) {
		BlockState state = withRailShape(stateOf(material), shape);
		if (state.hasProperty(BlockStateProperties.POWERED))
			state = state.setValue(BlockStateProperties.POWERED, powered);
		else // a modded track may declare a "powered" of its own (Railcraft's booster track)
			for (Property<?> p : state.getProperties())
				if (p instanceof net.minecraft.world.level.block.state.properties.BooleanProperty b && b.getName().equals("powered"))
					state = state.setValue(b, powered);
		setActualBlock(x, y, z, state);
	}

	@Override
	public final void setBlock(int x, int y, int z, Material material, SlabType type) {
		setActualBlock(x, y, z, material.asSlab(type));
	}

	@Override
	public final void setBlock(int x, int y, int z, Material material, BlockFace facing) {
		// A declared furniture piece takes the furniture path, whatever the caller: the first
		// 26.2 survey found half-chairs wherever a room placed a two-tall set chair through this
		// overload, which wrote the origin cell only. Whole-or-nothing beats a fixed list of
		// call sites — the next room to place a chair would have joined the list.
		if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.isDeclared(material)) {
			setFurniture(x, y, z, material, facing);
			return;
		}
		setActualBlock(x, y, z, material.withFacing(facing));
	}

	@Override
	public final void setBlock(int x, int y, int z, Material material, BlockFace... facing) {
		setActualBlock(x, y, z, material.withFaces(facing));
	}

	public final void setStair(int x, int y, int z, Material material, BlockFace facing) {
		setStair(x, y, z, material, facing, StairsShape.STRAIGHT);
	}

	public final void setStair(int x, int y, int z, Material material, BlockFace facing, StairsShape shape) {
		BlockState state = withDirection(stateOf(material), facing);
		setActualBlock(x, y, z, with(state, BlockStateProperties.STAIRS_SHAPE, shape));
	}

	/** An upside-down straight stair (HALF=TOP): solid on top, the step cut from the bottom on the side
	 *  <em>opposite</em> {@code facing}. Two facing each other make a waisted pedestal (e.g. a toilet base). */
	public final void setStairUpsideDown(int x, int y, int z, Material material, BlockFace facing) {
		BlockState state = with(withDirection(stateOf(material), facing), BlockStateProperties.STAIRS_SHAPE,
				StairsShape.STRAIGHT);
		setActualBlock(x, y, z, with(state, BlockStateProperties.HALF, Half.TOP));
	}

	public final void drawCrane(DataContext context, Odds odds, int x, int y, int z) {
		Colors colors = new Colors(odds);

		// vertical bit
		setBlocks(x, y, y + 8, z, Material.IRON_BARS, BlockFace.WEST);
		setBlocks(x - 1, y, y + 8, z, Material.IRON_BARS, BlockFace.EAST); // 1.9 shows iron fences very thin now
		setBlocks(x, y + 8, y + 10, z, Material.STONE);
		setBlocks(x - 1, y + 8, y + 10, z, Material.STONE_SLAB);
		// the lamp on its head: a look's warning light (pool light/warning, 7.4), the context's torch without one
		setBlock(x, y + 10, z, MaterialTags.pick(MaterialTags.LIGHT_WARNING, odds, context.torchMat), BlockFace.UP);

		// horizontal bit
		setBlock(x + 1, y + 8, z, Material.GLASS);
		setBlocks(x + 2, x + 10, y + 8, y + 9, z, z + 1, Material.IRON_BARS, BlockFace.EAST, BlockFace.WEST);
		setBlock(x + 10, y + 8, z, Material.IRON_BARS, BlockFace.WEST);
		setBlocks(x + 1, x + 10, y + 9, y + 10, z, z + 1, Material.STONE_SLAB);
		setBlock(x + 10, y + 9, z, Material.STONE_BRICK_STAIRS, BlockFace.WEST);

		// something on the hook (pool fittings/crane_hook, 7.4; nothing without one): one pick for this crane, on
		// a line let down from somewhere along the jib. Rolled whether or not it fits, so what follows is the same.
		java.util.List<Material> hooks = MaterialTags.resolve(MaterialTags.FITTINGS_CRANE_HOOK);
		if (!hooks.isEmpty()) {
			Material hook = hooks.get(odds.getRandomInt(hooks.size()));
			Material line = MaterialTags.pick(MaterialTags.FITTINGS_CRANE_LINE, odds, Material.IRON_CHAIN);
			int hx = x + 5 + odds.getRandomInt(5), drop = 1 + odds.getRandomInt(3);
			boolean free = true;
			for (int i = 1; i <= drop + 1; i++)
				free &= isEmpty(hx, y + 8 - i, z);
			if (free) {
				for (int i = 1; i <= drop; i++)
					setBlock(hx, y + 8 - i, z, line);
				setBlock(hx, y + 7 - drop, z, hook);
			}
		}

		// counter weight
		setBlock(x - 2, y + 9, z, Material.STONE_SLAB);
		setBlock(x - 3, y + 9, z, Material.STONE_BRICK_STAIRS, BlockFace.EAST);
		setBlocks(x - 3, x - 1, y + 7, y + 9, z, z + 1, colors.getConcrete());
	}

	public final void setTable(int x1, int x2, int y, int z1, int z2, Material tableLeg, Material tableTop) {
		for (int x = x1; x < x2; x++) {
			for (int z = z1; z < z2; z++) {
				setTable(x, y, z, tableLeg, tableTop);
			}
		}
	}

	public final void setTable(int x, int y, int z, Material tableLeg, Material tableTop) {
		setBlock(x, y, z, tableLeg);
		setBlock(x, y + 1, z, tableTop);
	}

	// Upstream took a trailing doPhysics flag here and in setBedBlock, but never read it — both
	// ended `setBlockData(data, getDoPhysics(x, z))`, so the second half of a door or bed was never
	// placed with physics the way the `true` at those call sites suggests. Dropped rather than
	// carried over: behaviour is unchanged, and the signature no longer promises something it
	// doesn't do.
	private void setDoorBlock(int x, int y, int z, Material material, BlockFace facing, Half half,
			DoorHingeSide hinge) {
		BlockState state = material.asDoorHalf(half == Half.TOP, facing);
		setActualBlock(x, y, z, with(state, BlockStateProperties.DOOR_HINGE, hinge));
	}

	//@@	public void setDoor(int x, int y, int z, Material material, BadMagic.Door direction) {
	public void setDoor(int x, int y, int z, Material material, BlockFace facing) {
		clearBlock(x, y, z);
		clearBlock(x, y + 1, z);

		DoorHingeSide hinge = DoorHingeSide.LEFT;

		facing = fixFacing(facing);
		facing = facing.getOppositeFace();

		setDoorBlock(x, y, z, material, facing, Half.BOTTOM, hinge);
		setDoorBlock(x, y + 1, z, material, facing, Half.TOP, hinge);
	}

	/** A door with a chosen hinge side — for building double doors (two leaves that meet in the middle). */
	public void setDoor(int x, int y, int z, Material material, BlockFace facing, boolean rightHinge) {
		clearBlock(x, y, z);
		clearBlock(x, y + 1, z);
		BlockFace f = fixFacing(facing).getOppositeFace();
		DoorHingeSide hinge = rightHinge ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
		setDoorBlock(x, y, z, material, f, Half.BOTTOM, hinge);
		setDoorBlock(x, y + 1, z, material, f, Half.TOP, hinge);
	}

	/** A 2-wide double door at (x,y,z): the second leaf sits one cell perpendicular to {@code facing}, the
	 *  two hinged so they open apart — a grand entrance. */
	public void setDoubleDoor(int x, int y, int z, Material material, BlockFace facing) {
		boolean alongX = facing == BlockFace.NORTH || facing == BlockFace.SOUTH;
		int x2 = alongX ? x + 1 : x;
		int z2 = alongX ? z : z + 1;
		// vanilla's hinge side is read from the door's own facing (the state's, which setDoor makes the opposite of
		// ours): the leaf on that facing's counter-clockwise side hinges LEFT, the other RIGHT. The first leaf here is
		// the west or north one, which is the counter-clockwise side only for a state facing north or east — for the
		// other two the pair came out hinged in the middle, its leaves mirrored (the owner's gym, 2026-11-13).
		BlockFace state = fixFacing(facing).getOppositeFace();
		boolean firstLeft = state == BlockFace.NORTH || state == BlockFace.EAST;
		setDoor(x, y, z, material, facing, !firstLeft);
		setDoor(x2, y, z2, material, facing, firstLeft);
	}

	public void setFenceDoor(int x, int y1, int y2, int z, Material material, BlockFace facing) {

		facing = fixFacing(facing);

		if (facing == BlockFace.NORTH || facing == BlockFace.SOUTH) {
			setBlocks(x, y1, y2, z, material, BlockFace.EAST, BlockFace.WEST);
		} else if (facing == BlockFace.EAST || facing == BlockFace.WEST) {
			setBlocks(x, y1, y2, z, material, BlockFace.NORTH, BlockFace.SOUTH);
		}
	}

	public final void setLadder(int x, int y1, int y2, int z, BlockFace direction) {

		// this calculates which wall the ladder is on
		int offsetX = 0;
		int offsetZ = 0;
		switch (direction) {
		case EAST:
			offsetX = -1;
			break;
		case WEST:
			offsetX = 1;
			break;
		case SOUTH:
			offsetZ = -1;
			break;
		case NORTH:
		default:
			offsetZ = 1;
			break;
		}

		// only put the ladder on the wall (see above) if there is actually a wall
		for (int y = y1; y < y2; y++) {
			if (!isEmpty(x + offsetX, y, z + offsetZ)) {
				setBlock(x, y, z, Material.LADDER, direction);
			}
		}
	}

	public final void setTallBlock(int x, int y, int z, Material material) {
		setBlock(x, y, z, material, Half.BOTTOM);
		setBlock(x, y + 1, z, material, Half.TOP);
	}

	private void setBlock(int x, int y, int z, Material material, Half half) {
		setActualBlock(x, y, z, withHalf(stateOf(material), half));
	}

	public final void setBlock(int x, int y, int z, Material material, BlockFace facing, Half half) {
		setActualBlock(x, y, z, withHalf(withDirection(stateOf(material), facing), half));
	}

	public final void setBlocks(int x1, int x2, int y, int z1, int z2, Material material, BlockFace facing) {
		for (int x = x1; x < x2; x++)
			for (int z = z1; z < z2; z++)
				setBlock(x, y, z, material, facing);
	}

	public final void setBlocks(int x1, int x2, int y, int z1, int z2, Material material, BlockFace... facing) {
		for (int x = x1; x < x2; x++)
			for (int z = z1; z < z2; z++)
				setBlock(x, y, z, material, facing);
	}

	public final void setBlocks(int x1, int x2, int y, int z1, int z2, Material material, BlockFace facing, Half half) {
		for (int x = x1; x < x2; x++)
			for (int z = z1; z < z2; z++)
				setBlock(x, y, z, material, facing, half);
	}

	public final void setBlocks(int x1, int x2, int y, int z1, int z2, Material material, Half half) {
		for (int x = x1; x < x2; x++)
			for (int z = z1; z < z2; z++)
				setBlock(x, y, z, material, half);
	}

	public final void setChest(CityWorldGenerator generator, int x, int y, int z, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation) {
		setChest(generator, x, y, z, odds, lootProvider, lootLocation, Material.CHEST);
	}

	// As above but with a caller-chosen chest block (e.g. a copper chest for the mines). Any chest-family
	// block works: double-chest pairing keys off the CHEST_TYPE property and the loot fill off the
	// container block entity, neither of which is specific to plain oak chests.
	public final void setChest(CityWorldGenerator generator, int x, int y, int z, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation, Material chestMaterial) {
		setChest(generator, x, y, z, odds, lootProvider, lootLocation, chestMaterial, 0);
	}

	/** As above, on loot tier {@code lootTier} (see {@link LootProvider#setLoot(CityWorldGenerator, Odds,
	 *  LootLocation, me.daddychurchill.CityWorld.compat.Block, int)}) — the vault's deeper floors. */
	public final void setChest(CityWorldGenerator generator, int x, int y, int z, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation, Material chestMaterial, int lootTier) {
		if (!onEdgeXZ(x, z)) {
			BlockFace facing = BlockFace.NORTH;
			if (isEmpty(x - 1, y, z))
				facing = BlockFace.WEST;
			else if (isEmpty(x - 1, y, z))
				facing = BlockFace.EAST;
			else if (isEmpty(x, y, z + 1))
				facing = BlockFace.SOUTH;
			setChest(generator, x, y, z, facing, odds, lootProvider, lootLocation, chestMaterial, lootTier);
		}
	}

	public final void setChest(CityWorldGenerator generator, int x, int y, int z, BlockFace facing, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation) {
		setChest(generator, x, y, z, facing, odds, lootProvider, lootLocation, Material.CHEST);
	}

	public final void setChest(CityWorldGenerator generator, int x, int y, int z, BlockFace facing, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation, Material chestMaterial) {
		setChest(generator, x, y, z, facing, odds, lootProvider, lootLocation, chestMaterial, 0);
	}

	public final void setChest(CityWorldGenerator generator, int x, int y, int z, BlockFace facing, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation, Material chestMaterial, int lootTier) {
		if (!onNearEdgeXZ(x, z)) {
//			generator.reportFormatted("CHEST AT %d, %d, %d", x, y, z);
			setBlock(x, y, z, chestMaterial, facing);
			Block block = getActualBlock(x, y, z);
			connectDoubleChest(x, y, z, facing, chestMaterial);
			if (isType(block, chestMaterial))
				lootProvider.setLoot(generator, odds, lootLocation, block, lootTier);
		}
//		else
//			generator.reportFormatted("SKIPPED CHEST AT %d, %d, %d", x, y, z);
	}

	public final void setDoubleChest(CityWorldGenerator generator, int x, int y, int z, BlockFace facing, Odds odds,
			LootProvider lootProvider, LootLocation lootLocation) {
		switch (facing) {
		default:
		case EAST:
		case WEST:
			if (z == 15) // Whoops, too far
				z = 14;
			setChest(generator, x, y, z, facing, odds, lootProvider, lootLocation);
			setChest(generator, x, y, z + 1, facing, odds, lootProvider, lootLocation);
			break;
		case NORTH:
		case SOUTH:
			if (x == 15) // Whoops, too far
				x = 14;
			setChest(generator, x, y, z, facing, odds, lootProvider, lootLocation);
			setChest(generator, x + 1, y, z, facing, odds, lootProvider, lootLocation);
			break;
		}
	}

	public final void setWallSign(int x, int y, int z, BlockFace facing, String... lines) {
		setWallSign(x, y, z, Material.BIRCH_WALL_SIGN, facing, lines);
	}

	public final void setWallSign(int x, int y, int z, Material sign, BlockFace facing, String... lines) {
		sign = MaterialTags.signFor(sign, getBlockX(x), y, getBlockZ(z)); // fittings/sign, fittings/hanging_sign (7.4)
		setActualBlock(x, y, z, withDirection(stateOf(sign), facing));
		setSignText(getActualBlock(x, y, z), lines);
	}

	public final void setSignPost(int x, int y, int z, BlockFace rotation, String... lines) {
		setSignPost(x, y, z, Material.BIRCH_SIGN, rotation, lines);
	}

	public final void setSignPost(int x, int y, int z, Material sign, BlockFace rotation, String... lines) {
		sign = MaterialTags.signFor(sign, getBlockX(x), y, getBlockZ(z)); // fittings/sign, fittings/hanging_sign (7.4)
		BlockState state = stateOf(sign);
		Direction direction = rotation.toDirection();
		if (direction != null && direction.getAxis().isHorizontal())
			state = with(state, BlockStateProperties.ROTATION_16, RotationSegment.convertToSegment(direction));
		setActualBlock(x, y, z, state);
		setSignText(getActualBlock(x, y, z), lines);
	}

//	private int lastDistance = -1;

	public final void setLeaf(int x, int y, int z, Material material, boolean isPersistent) {
		setActualBlock(x, y, z, with(stateOf(material), BlockStateProperties.PERSISTENT, isPersistent));
	}

	public final void setLeaves(int x, int y1, int y2, int z, Material material, boolean isPersistent) {
		for (int y = y1; y < y2; y++)
			setLeaf(x, y, z, material, isPersistent);
	}

	public final void setLeaves(int x1, int x2, int y1, int y2, int z1, int z2, Material material,
			boolean isPersistent) {
		for (int x = x1; x < x2; x++)
			for (int y = y1; y < y2; y++)
				for (int z = z1; z < z2; z++)
					setLeaf(x, y, z, material, isPersistent);
	}

	public final void setLeafWalls(int x1, int x2, int y1, int y2, int z1, int z2, Material material,
			boolean isPersistent) {
		setLeaves(x1, x2, y1, y2, z1, z1 + 1, material, isPersistent); // N
		setLeaves(x1, x2, y1, y2, z2 - 1, z2, material, isPersistent); // S
		setLeaves(x1, x1 + 1, y1, y2, z1 + 1, z2 - 1, material, isPersistent); // W
		setLeaves(x2 - 1, x2, y1, y2, z1 + 1, z2 - 1, material, isPersistent); // E
	}

	/** See setDoorBlock: upstream's unused doPhysics flag is dropped here too. */
	private void setBedBlock(int x, int y, int z, Material material, BlockFace facing, BedPart part) {
		BlockState state = withDirection(stateOf(material), facing);
		setActualBlock(x, y, z, with(state, BlockStateProperties.BED_PART, part));
	}

	/**
	 * A bed by its two cells: the head at {@code (headX, headZ)}, the foot at {@code (footX, footZ)} — adjacent.
	 * {@link #setBed(int, int, int, Material, BlockFace)} always lays the bed from its anchor toward +x or +z, which
	 * a lot drawn in a turned frame cannot know (the Pokémon Center's beds stood in the wall on one facing and two
	 * cells off it on another, 2026-11-14); naming both cells through the frame makes the frame the only geometry.
	 */
	public final void setBed(int headX, int y, int headZ, int footX, int footZ, Material material) {
		BlockFace facing = BlockFace.NORTH;
		for (BlockFace f : new BlockFace[] { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST })
			if (footX + f.getModX() == headX && footZ + f.getModZ() == headZ)
				facing = f;
		setBedBlock(footX, y, footZ, material, facing, BedPart.FOOT);
		setBedBlock(headX, y, headZ, material, facing, BedPart.HEAD);
	}

	public final void setBed(int x, int y, int z, Material material, BlockFace facing) {
		switch (facing) {
		default:
		case NORTH:
			setBedBlock(x, y, z, material, BlockFace.SOUTH, BedPart.FOOT);
			setBedBlock(x, y, z + 1, material, BlockFace.SOUTH, BedPart.HEAD);
			break;
		case SOUTH:
			setBedBlock(x, y, z + 1, material, BlockFace.NORTH, BedPart.FOOT);
			setBedBlock(x, y, z, material, BlockFace.NORTH, BedPart.HEAD);
			break;
		case EAST:
			setBedBlock(x + 1, y, z, material, BlockFace.WEST, BedPart.FOOT);
			setBedBlock(x, y, z, material, BlockFace.WEST, BedPart.HEAD);
			break;
		case WEST:
			setBedBlock(x, y, z, material, BlockFace.EAST, BedPart.FOOT);
			setBedBlock(x + 1, y, z, material, BlockFace.EAST, BedPart.HEAD);
			break;
		}
	}

	/**
	 * Whether a horizontal neighbour of this cell is a door — i.e. the cell is a doorway approach.
	 * Furnishing runs after the walls and doors are drawn precisely so this can be asked; a bed or
	 * wardrobe parked here would block the door (playtested, twice).
	 */
	/** Whether this block offers a sturdy full face in the given direction — what a painting, item
	 *  frame or sconce needs behind it. Window panes are "not empty" but fail this, which is what
	 *  keeps art off the glass (hanging entities pop off non-sturdy backing on first tick). */
	public final boolean isSturdyFace(int x, int y, int z, BlockFace face) {
		Block block = getActualBlock(x, y, z);
		Direction direction = face.toDirection();
		return direction != null
				&& block.getBlockData().isFaceSturdy(block.getLevel(), block.getPos(), direction);
	}

	/** Whether the block here is glass (a pane or a full block) — a window, not a wall to hang on. */
	public final boolean isGlass(int x, int y, int z) {
		var block = getActualBlock(x, y, z).getBlockData().getBlock();
		return block instanceof net.minecraft.world.level.block.TransparentBlock
				|| block instanceof net.minecraft.world.level.block.IronBarsBlock;
	}

	/**
	 * Whether the block here is a wall a piece can hang on: a full, face-sturdy, non-glass block that
	 * is not itself furniture or decoration. "Not empty" was the old test and it took a window; a
	 * sturdy face was the next and it took a chandelier (its collision box has one) — the owner's
	 * painting-on-a-chandelier screenshot. A wall is a wall.
	 */
	public final boolean isWallBacking(int x, int y, int z, BlockFace face) {
		if (lettered != null && isLettered(x, y, z))
			return false;
		Block block = getActualBlock(x, y, z);
		BlockState state = block.getBlockData();
		Direction direction = face.toDirection();
		if (state.isAir() || direction == null || isGlass(x, y, z))
			return false;
		if (!state.isFaceSturdy(block.getLevel(), block.getPos(), direction)
				|| !state.isCollisionShapeFullBlock(block.getLevel(), block.getPos()))
			return false;
		return !FurnitureTags.isPooled(state);
	}

	/** Stretches of wall kept bare for a building's name ({@code Support/BuildingSigns}), in cells; null: none. */
	private java.util.List<int[]> lettered;

	/** Keeps these cells of the walls, {x0, y0, z0, x1, y1, z1} each, from having anything hung on them. */
	public final void keepLettered(java.util.List<int[]> cells) {
		lettered = cells == null || cells.isEmpty() ? null : cells;
	}

	public final boolean isLettered(int x, int y, int z) {
		if (lettered != null)
			for (int[] c : lettered)
				if (x >= c[0] && x <= c[3] && y >= c[1] && y <= c[4] && z >= c[2] && z <= c[5])
					return true;
		return false;
	}

	/** Whether the block at this cell is a door. */
	public final boolean isDoor(int x, int y, int z) {
		return getActualBlock(x, y, z).getBlockData()
				.getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
	}

	/** The highest cell a street door is kept clear at; below everything: doors are not looked at. */
	private int doorsUpTo = Integer.MIN_VALUE;

	/** Keeps what is stood about the streets from the cell before a door, up to this height (8.2). */
	public final void keepDoorsClear(int upTo) {
		doorsUpTo = upTo;
	}

	/** Whether the cell is before a door that is kept clear: a dumpster stood in a building's way in (2026-12-28). */
	public final boolean isBeforeKeptDoor(int x, int y, int z) {
		return y <= doorsUpTo && isBesideDoor(x, y, z);
	}

	public final boolean isBesideDoor(int x, int y, int z) {
		for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
			if (getActualBlock(x + d[0], y, z + d[1]).getBlockData()
					.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				return true;
		return false;
	}

	/**
	 * Place a furniture piece — every cell of it — with the given {@code facing} value, the property
	 * defaults it declares, the properties it asks to have randomised, and, for a multi-block piece,
	 * the index each cell carries. This is the one placement path that understands the
	 * {@code cityworld:furniture} data map's {@code layout}: a Fantasy's Furniture chair is two
	 * blocks tall, its wardrobe two wide and three tall, its double bed 2×2, a vanilla or Refurbished
	 * bed/bath two long — all described as cells relative to the piece's own facing, and rotated
	 * here exactly as the mods rotate them.
	 *
	 * <p>A single-cell piece is written unconditionally, like {@link #setBlock}. A multi-cell piece is
	 * written whole or not at all: every cell must be inside this chunk and empty, and if the anchor
	 * stands on something, so must every other ground-level cell (a wardrobe never overhangs a
	 * stairwell). Returns whether it was placed, so a caller can try elsewhere or fall back — the
	 * silent alternative, a half-placed piece, is the "half table" class of defect this project
	 * already met once.
	 *
	 * <p>Properties are set by <em>name</em> ({@code part}, {@code type}, {@code connection},
	 * {@code multi_block_index}), because the enums are the furniture mod's own classes — any mod
	 * following the same contracts works without CityWorld referencing its code.
	 */
	public final boolean setFurniture(int x, int y, int z, Material piece, BlockFace facing) {
		var spec = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(piece);
		BlockState base = withDirection(stateOf(piece), facing);
		if (clings(piece))
			base = clinging(base, x, y, z, facing);
		// a furniture piece stands dry: a block whose default state never names WATERLOGGED answers the property's
		// FIRST value for it — true — and Cobblemon's pasture is one (a pasture waterlogged inside a Pokémon Center,
		// probed 2026-11-13); a piece that belongs in water is placed through setWaterloggedBlock, never here
		if (base.hasProperty(BlockStateProperties.WATERLOGGED))
			base = base.setValue(BlockStateProperties.WATERLOGGED, false);
		for (var prop : spec.props().entrySet())
			base = withNamedValue(base, prop.getKey(), prop.getValue());
		if (!spec.vary().isEmpty())
			base = withVaried(base, spec.vary(), x, y, z);
		var cells = spec.cells();
		if (cells.size() == 1) {
			setActualBlock(x, y, z, base);
			// A piece that joins its neighbours (the map's `reconnect`) is joined as it is placed, whatever
			// placed it: a bookcase beside a bookcase, a bench beside a bench. A mod works its joins out when a
			// block beside one changes, and nothing changes beside a block during generation, so a row stood as
			// so many separate pieces until someone placed a block next to it (owner, 2026-12-04, of Yuushya's
			// bookshelves: "not joining till i placed another and triggered block updates"). The piece asks its
			// own block for its shape, and so does each one like it on the four sides and above and below.
			if (spec.reconnect())
				joinFurniture(x, y, z, base.getBlock());
			placeCompanion(x, y + 1, z, spec, base);
			return true;
		}
		int[][] at = furnitureCells(x, y, z, piece, facing);
		boolean grounded = !isEmpty(x, y - 1, z);
		for (int i = 0; i < cells.size(); i++) {
			int px = at[i][0], py = at[i][1], pz = at[i][2];
			if (!insideXYZ(px, py, pz) || !isEmpty(px, py, pz))
				return false;
			if (grounded && cells.get(i).up() == 0 && isEmpty(px, py - 1, pz))
				return false;
		}
		for (int i = 0, own = 0; i < cells.size(); i++) {
			var other = cells.get(i).block();
			// the piece's own cells are numbered among themselves: a cell of another block takes no index
			BlockState state = other.isPresent() ? partOf(other.get(), base, cells.get(i).turn())
					: withNamedValue(base, spec.indexProperty(), Integer.toString(own++));
			for (var prop : cells.get(i).props().entrySet())
				state = withNamedValue(state, prop.getKey(), prop.getValue());
			setActualBlock(at[i][0], at[i][1], at[i][2], state);
			if (i > 0)
				dropPlaceholderBlockEntity(at[i][0], at[i][1], at[i][2], state);
		}
		// (8.2) a piece of several cells that joins its neighbours, a rail of clothes two high: each of its cells is
		// joined once all of them stand
		if (spec.reconnect())
			for (int i = 0; i < cells.size(); i++)
				if (cells.get(i).block().isEmpty())
					joinFurniture(at[i][0], at[i][1], at[i][2], base.getBlock());
		int topY = y;
		for (int[] cell : at)
			if (cell[0] == x && cell[2] == z)
				topY = Math.max(topY, cell[1]);
		placeCompanion(x, topY + 1, z, spec, base);
		return true;
	}

	/**
	 * A layout cell drawn in another block: that block, turned and dry like the piece it belongs to, and then
	 * turned on by the cell's own {@code turn} (degrees clockwise; a car's back half that faces its tail).
	 */
	private static BlockState partOf(net.minecraft.world.level.block.Block block, BlockState piece, int turn) {
		BlockState state = block.defaultBlockState();
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && piece.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			var facing = piece.getValue(BlockStateProperties.HORIZONTAL_FACING);
			for (int quarter = Math.floorMod(turn, 360) / 90; quarter > 0; quarter--)
				facing = facing.getClockWise();
			state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
		}
		if (state.hasProperty(BlockStateProperties.WATERLOGGED))
			state = state.setValue(BlockStateProperties.WATERLOGGED, false);
		return state;
	}

	/**
	 * A piece's companion (the furniture map's {@code top}) in the cell above it: a water cooler's bottle, a lamp
	 * on its table. Only into a free cell of this chunk; turned the way the piece is turned; there or not by the
	 * cell's position and the companion's {@code chance}, never by the lot's dice.
	 */
	private void placeCompanion(int x, int y, int z, me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.Facing spec,
			BlockState piece) {
		if (spec.top().isEmpty() || !insideXYZ(x, y, z) || !isEmpty(x, y, z))
			return;
		var top = spec.top().get();
		if (top.chance() < 1.0f) {
			var pos = getActualBlock(x, y, z).getPos();
			long seed = Mth.getSeed(pos.getX(), pos.getY() * 31 + 7, pos.getZ());
			if (Math.floorMod(seed >> 8, 1000) >= top.chance() * 1000)
				return;
		}
		BlockState state = partOf(top.block(), piece, 0);
		for (var prop : top.props().entrySet())
			state = withNamedValue(state, prop.getKey(), prop.getValue());
		if (!top.vary().isEmpty())
			state = withVaried(state, top.vary(), x, y, z);
		setActualBlock(x, y, z, state);
	}

	/**
	 * Whether a piece is LOW: its collision shape tops out under a full block (or it has none), so nothing stood
	 * on it rests on it — a crate set on a 12-pixel parcel floats a quarter of a block over it ("tilt packages
	 * stacked in a warehouse float", owner, 2026-12-05). A low piece goes on the floor or on top of a stack.
	 */
	public static boolean isLowPiece(Material piece) {
		if (piece == null)
			return false;
		var shape = stateOf(piece).getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
				net.minecraft.core.BlockPos.ZERO);
		return shape.isEmpty() || shape.max(Direction.Axis.Y) < 1.0 - 1.0e-4;
	}

	/** Joins a just-placed piece to the pieces of the same block beside it, above and below, inside this chunk. */
	private void joinFurniture(int x, int y, int z, net.minecraft.world.level.block.Block block) {
		reconnect(x, y, z);
		boolean beside = false;
		for (int[] d : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 } }) {
			int nx = x + d[0], ny = y + d[1], nz = z + d[2];
			// (8.2) or of the same class: a pack's sofas join each other whatever their colour, and where a red
			// one met a black one in a corner only the one set last was asked (8 elbows of 639 sofas in a probe)
			net.minecraft.world.level.block.Block other = insideXYZ(nx, ny, nz) ? getActualBlock(nx, ny, nz).getBlockData().getBlock() : null;
			if (other != null && (other == block || other.getClass() == block.getClass()
					&& other.getClass() != net.minecraft.world.level.block.Block.class && !getActualBlock(nx, ny, nz).getBlockData().isAir())) {
				reconnect(nx, ny, nz);
				joinWhenFinished(nx, ny, nz);
				beside = true;
			}
		}
		if (beside)
			joinWhenFinished(x, y, z);
	}

	/**
	 * Has the game ask this block for its shape once more when its chunk is finished and first ticks, in the real
	 * world (7.6). Some mods work a join out from a finished world only: Another Furniture's and CobbleFurnies'
	 * sofas answer nothing to the region a chunk is made in, so a run of them stood as so many single pieces (60
	 * pairs of Another Furniture sofas side by side in a 13 by 13 chunk probe, every one {@code type=single}; on
	 * a server whose chunks had ticked, 124 pairs of 124 joined). This is vanilla's own list for a block whose
	 * shape waits on its neighbours, kept with the chunk and worked through before a player is sent it. Only a
	 * piece with one like it beside it is listed, and never one its own block would take away here. It does
	 * nothing for a piece its mod joins only as a player places it (Valhelsia's desks).
	 */
	private void joinWhenFinished(int x, int y, int z) {
		Block block = getActualBlock(x, y, z);
		BlockState state = block.getBlockData();
		if (shapedByNeighbours(state, block.getLevel(), block.getPos()).isAir())
			return;
		// (the chunk's own position: a region that lifts a city on vanilla land does not lift a call on the chunk,
		// so on such a city the cell marked was the one that many blocks under the piece, and no sofa joined)
		int lift = me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(block.getLevel());
		if (block.getLevel().getChunk(block.getPos()) instanceof net.minecraft.world.level.chunk.ProtoChunk making)
			making.markPosForPostProcessing(lift == 0 ? block.getPos() : block.getPos().above(lift));
	}

	/**
	 * A chunk under generation writes a placeholder ({@code "id":"DUMMY"}) block-entity tag for
	 * every block whose <em>type</em> can carry one, and asks the block for the real entity when
	 * the chunk is promoted. A multi-block piece with an inventory (Fantasy's desks, wardrobes,
	 * bookcases) keeps its entity at the origin only, so every other cell answered {@code null} and
	 * the server logged "Tried to load a block entity ... but failed" once per cell — 195 lines in
	 * the owner's log, all {@code multi_block_index=1} desks. Harmless in play (the parts defer to
	 * the origin), but spam; so drop the placeholder for a cell the block will not back.
	 */
	private void dropPlaceholderBlockEntity(int x, int y, int z, BlockState state) {
		if (!state.hasBlockEntity())
			return;
		var pos = getActualBlock(x, y, z).getPos();
		if (state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock entityBlock
				&& entityBlock.newBlockEntity(pos, state) == null) {
			// (the chunk's own position: a region that lifts a city on vanilla land does not lift this call)
			int lift = me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(world);
			world.getChunk(pos).removeBlockEntity(lift == 0 ? pos : pos.above(lift));
		}
	}

	/**
	 * The cells a piece would occupy anchored at (x,y,z) with this {@code facing} value — one per
	 * layout part, the origin first — with no checks at all. Lets a placer test each cell for what
	 * it needs (a wall behind every cell of a wide painting) before committing.
	 */
	public final int[][] furnitureCells(int x, int y, int z, Material piece, BlockFace facing) {
		var cells = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(piece).cells();
		BlockState base = withDirection(stateOf(piece), facing);
		// the frame the layout is written in: stand where the piece's facing points, look at it
		Direction front = facing.toDirection();
		if (front == null || !front.getAxis().isHorizontal())
			front = base.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
					? base.getValue(BlockStateProperties.HORIZONTAL_FACING)
					: Direction.NORTH;
		Direction right = front.getCounterClockWise(), back = front.getOpposite();
		int[][] at = new int[cells.size()][];
		for (int i = 0; i < cells.size(); i++) {
			var part = cells.get(i);
			at[i] = new int[] { x + right.getStepX() * part.right() + back.getStepX() * part.back(),
					y + part.up(), z + right.getStepZ() * part.right() + back.getStepZ() * part.back() };
		}
		return at;
	}

	/**
	 * Give each named property a value chosen by the cell's world position — deterministic (the same
	 * seed builds the same city) without needing an {@code Odds} threaded through every placer. This
	 * is how a stack of books is sometimes one book and sometimes three, and a row of potion
	 * bottles comes in more than one colour.
	 */
	private BlockState withVaried(BlockState state, java.util.List<String> names, int x, int y, int z) {
		var pos = getActualBlock(x, y, z).getPos();
		long seed = Mth.getSeed(pos.getX(), pos.getY(), pos.getZ());
		for (String name : names) {
			for (Property<?> property : state.getProperties())
				if (property.getName().equals(name)) {
					state = withNthValue(state, property, Math.floorMod(seed, property.getPossibleValues().size()));
					break;
				}
			seed = seed * 6364136223846793005L + 1442695040888963407L;
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState withNthValue(BlockState state, Property<T> property, int n) {
		return state.setValue(property, property.getPossibleValues().get(n));
	}

	/**
	 * A block turned to {@code facing} with properties set by NAME — for a mod's blocks whose properties are its
	 * own instances (Macaw's stair railings' {@code toggle} and {@code style}, its balconies' {@code north}…),
	 * which the typed setters cannot reach. Pairs are name, value, name, value…; an unknown name or value is
	 * left alone.
	 */
	public final void setBlock(int x, int y, int z, Material material, BlockFace facing, String... props) {
		BlockState state = facing == null ? stateOf(material) : withDirection(stateOf(material), facing);
		for (int i = 0; i + 1 < props.length; i += 2)
			state = withNamedValue(state, props[i], props[i + 1]);
		setActualBlock(x, y, z, state);
	}

	/** Sets a property of the block that stands here by its name, if it has it and the value. */
	public final void setNamed(int x, int y, int z, String name, String value) {
		Block block = getActualBlock(x, y, z);
		BlockState was = block.getBlockData(), now = withNamedValue(was, name, value);
		if (now != was)
			block.setBlockData(now, false);
	}

	/** Set a property by its serialized name and value, leaving the state alone if either is unknown. */
	private static BlockState withNamedValue(BlockState state, String name, String value) {
		for (Property<?> property : state.getProperties())
			if (property.getName().equals(name))
				return withParsedValue(state, property, value);
		return state;
	}

	private static <T extends Comparable<T>> BlockState withParsedValue(BlockState state, Property<T> property,
			String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}

	/**
	 * Recompute this block's connection state from its neighbours — the placed-block half of
	 * auto-connecting furniture.
	 *
	 * <p>When piece B lands next to piece A, the world fires {@code updateShape} on <em>A</em> (the
	 * neighbour) but nothing recomputes <em>B</em> — in survival that half is
	 * {@code getStateForPlacement}, which worldgen never calls. The asymmetry is exactly the
	 * "half table" defect: A drops its legs on the shared side while B keeps its complete default.
	 * Calling this after placement closes the loop; earlier neighbours were already updated by the
	 * placement itself.
	 *
	 * <p>Never lets the recomputation destroy the block: {@code updateShape} can legitimately return
	 * air for a support it dislikes, and a decoration pass must not delete what it just placed.
	 */
	public final void reconnect(int x, int y, int z) {
		Block block = getActualBlock(x, y, z);
		BlockState current = block.getBlockData();
		BlockState updated = shapedByNeighbours(current, block.getLevel(), block.getPos());
		if (updated != current && !updated.isAir())
			block.setBlockData(updated);
	}

	/**
	 * A block's state as its neighbours shape it, or the state as it is when the block cannot answer during
	 * generation (7.6): Another Furniture 3 on 1.20.1 casts the level its sofas and chairs are handed to a
	 * {@code Level}, generation hands every block a {@code WorldGenRegion}, and the cast stopped a Forge
	 * server while it made its spawn. Such a piece stands as it was placed until its chunk is finished
	 * ({@link #joinWhenFinished}).
	 */
	public static BlockState shapedByNeighbours(BlockState state, net.minecraft.world.level.LevelAccessor level,
			net.minecraft.core.BlockPos pos) {
		try {
			return net.minecraft.world.level.block.Block.updateFromNeighbourShapes(state, level, pos);
		} catch (ClassCastException notALevel) {
			return state;
		}
	}

	/** The horizontal facing of the block here, or null when it has none — which way a stair's high side is. */
	public final BlockFace getFacing(int x, int y, int z) {
		BlockState state = getActualBlock(x, y, z).getBlockData();
		if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
			return null;
		return BlockFace.fromDirection(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
	}

	/** Whether the block here carries a stair shape — vanilla stairs, or a mod's stair-shaped roof block. */
	public final boolean isStairLike(int x, int y, int z) {
		return getActualBlock(x, y, z).getBlockData().hasProperty(BlockStateProperties.STAIRS_SHAPE);
	}

	/**
	 * The directions a stair-shaped block's HIGH side covers — where the roof's inside is, seen from a roof
	 * stair: the way it faces, plus the side a corner piece turns to (an {@code inner_left}/{@code outer_left}
	 * corner is high toward its facing AND to the left of it, looking that way). Null for anything that is not
	 * a stair.
	 */
	public final java.util.EnumSet<BlockFace> stairHighSides(int x, int y, int z) {
		BlockState state = getActualBlock(x, y, z).getBlockData();
		if (!state.hasProperty(BlockStateProperties.STAIRS_SHAPE) || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
			return null;
		BlockFace facing = BlockFace.fromDirection(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
		java.util.EnumSet<BlockFace> high = java.util.EnumSet.of(facing);
		switch (state.getValue(BlockStateProperties.STAIRS_SHAPE)) {
		case INNER_LEFT, OUTER_LEFT -> high.add(BlockFace.fromDirection(facing.toDirection().getCounterClockWise()));
		case INNER_RIGHT, OUTER_RIGHT -> high.add(BlockFace.fromDirection(facing.toDirection().getClockWise()));
		default -> { }
		}
		return high;
	}

	/** {@link #reconnect} over a box — a window band, a stacked lamp post, a ring of roof blocks —
	 *  once every cell of it is placed, so each cell sees all of its neighbours. */
	public final void reconnect(int x1, int x2, int y1, int y2, int z1, int z2) {
		for (int x = x1; x < x2; x++)
			for (int y = y1; y < y2; y++)
				for (int z = z1; z < z2; z++)
					if (!isEmpty(x, y, z))
						reconnect(x, y, z);
	}

	private void connectDoubleChest(int x, int y, int z, BlockFace facing) {
		connectDoubleChest(x, y, z, facing, Material.CHEST);
	}

	private void connectDoubleChest(int x, int y, int z, BlockFace facing, Material chestMaterial) {
		Block block = getActualBlock(x, y, z);
		if (!isType(block, chestMaterial)) {
			return;
		}
		if (chestType(block) != ChestType.SINGLE) {
			return;
		}
		Block checkLeftBlock, checkRightBlock;
		switch (facing) {
		default:
		case EAST:
			checkLeftBlock = z > 0 ? getActualBlock(x, y, z - 1) : null;
			checkRightBlock = z < 15 ? getActualBlock(x, y, z + 1) : null;
			break;
		case SOUTH:
			checkLeftBlock = x < 15 ? getActualBlock(x + 1, y, z) : null;
			checkRightBlock = x > 0 ? getActualBlock(x - 1, y, z) : null;
			break;
		case WEST:
			checkLeftBlock = z < 15 ? getActualBlock(x, y, z + 1) : null;
			checkRightBlock = z > 0 ? getActualBlock(x, y, z - 1) : null;
			break;
		case NORTH:
			checkLeftBlock = x > 0 ? getActualBlock(x - 1, y, z) : null;
			checkRightBlock = x < 15 ? getActualBlock(x + 1, y, z) : null;
			break;
		}
		if (checkLeftBlock != null && isType(checkLeftBlock, chestMaterial) && chestFaces(checkLeftBlock, facing)) {
			pairChests(block, ChestType.RIGHT, checkLeftBlock, ChestType.LEFT);

		} else if (checkRightBlock != null && isType(checkRightBlock, chestMaterial)
				&& chestFaces(checkRightBlock, facing)) {
			pairChests(block, ChestType.LEFT, checkRightBlock, ChestType.RIGHT);
		}
	}

	private static ChestType chestType(Block block) {
		return block.getBlockData().getValueOrElse(BlockStateProperties.CHEST_TYPE, ChestType.SINGLE);
	}

	private static boolean chestFaces(Block block, BlockFace facing) {
		BlockState state = block.getBlockData();
		return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
				&& state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing.toDirection();
	}

	private static void pairChests(Block block, ChestType blockType, Block other, ChestType otherType) {
		block.setBlockData(with(block.getBlockData(), BlockStateProperties.CHEST_TYPE, blockType));
		other.setBlockData(with(other.getBlockData(), BlockStateProperties.CHEST_TYPE, otherType));
	}

	public final void setGate(int x, int y, int z, Material material, BlockFace facing, boolean isOpen) {
		BlockState state = withDirection(stateOf(material), facing);
		setActualBlock(x, y, z, with(state, BlockStateProperties.OPEN, isOpen));
	}

	public final void setWaterLoggedBlocks(int x, int y1, int y2, int z, Material material) {
		for (int y = y1; y < y2; y++)
			setWaterLoggedBlock(x, y, z, material);
	}

	private void setWaterLoggedBlock(int x, int y, int z, Material material) {
		setActualBlock(x, y, z, with(stateOf(material), BlockStateProperties.WATERLOGGED, true));
	}

	// ---- BlockData → BlockState translation helpers ------------------------------------------

	/**
	 * The material's default state, or air for an item-only material — mirroring what
	 * {@code Block.setType} does with one, so the derive-then-write paths behave like the old
	 * setType-then-adjust ones did.
	 */
	private static BlockState stateOf(Material material) {
		BlockState state = material.getBlockState();
		return state == null ? Blocks.AIR.defaultBlockState() : state;
	}

	/**
	 * Set a property if the block has it, otherwise leave the state alone. This is the port of
	 * Bukkit's {@code if (data instanceof Directional) ((Directional) data).setFacing(...)} — the
	 * interface test was really asking "does this block have that property?".
	 */
	private static <T extends Comparable<T>, V extends T> BlockState with(BlockState state, Property<T> property,
			V value) {
		return state.hasProperty(property) ? state.setValue(property, value) : state;
	}

	/**
	 * Bukkit's {@code Directional.setFacing} — the strict form, for blocks that face one way
	 * (stairs, gates, beds, wall signs). {@link Material#withFacing} is the broader chain that also
	 * falls back to connection faces and axes, and is used where the original tested for
	 * {@code MultipleFacing}/{@code Orientable} too.
	 */
	private static BlockState withDirection(BlockState state, BlockFace facing) {
		Direction direction = facing.toDirection();
		if (direction == null)
			return state;
		if (state.hasProperty(BlockStateProperties.FACING))
			return state.setValue(BlockStateProperties.FACING, direction);
		if (direction.getAxis().isHorizontal() && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
			return state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
		return state;
	}

	/**
	 * Bukkit's {@code Bisected.setHalf}. One Bukkit interface covers two modern properties: doors
	 * and tall plants split into {@code DOUBLE_BLOCK_HALF} (upper/lower), stairs and trapdoors into
	 * {@code HALF} (top/bottom).
	 */
	private static BlockState withHalf(BlockState state, Half half) {
		if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))
			return state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
					half == Half.TOP ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
		return with(state, BlockStateProperties.HALF, half);
	}

	/**
	 * Bukkit's {@code Rail.setShape}. Ordinary rails take all ten shapes; powered/detector/activator
	 * rails only the six straight ones, under a separate property — so try both, and ignore a curve
	 * asked of a rail that cannot bend (as Bukkit's own setter would have refused it).
	 */
	private static BlockState withRailShape(BlockState state, RailShape shape) {
		// a modded track (Railcraft's) names its own shape property: ask the rail which it is
		if (state.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock rail) {
			Property<RailShape> p = rail.getShapeProperty();
			return state.hasProperty(p) && p.getPossibleValues().contains(shape) ? state.setValue(p, shape) : state;
		}
		if (state.hasProperty(BlockStateProperties.RAIL_SHAPE))
			return state.setValue(BlockStateProperties.RAIL_SHAPE, shape);
		if (state.hasProperty(BlockStateProperties.RAIL_SHAPE_STRAIGHT)
				&& BlockStateProperties.RAIL_SHAPE_STRAIGHT.getPossibleValues().contains(shape))
			return state.setValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT, shape);
		return state;
	}

	/**
	 * Scale a 0..1 fraction across whichever magnitude property the block carries — the modern
	 * counterpart of Bukkit's {@code Ageable} (age), {@code Levelled} (level) and {@code Snow}
	 * (layers). Looked up by name because there is no single AGE property to reference: vanilla
	 * declares AGE_1 … AGE_25, and LEVEL alongside LEVEL_CAULDRON, each with its own range. The
	 * search order matches the original's instanceof chain.
	 */
	private BlockState withScaledLevel(BlockState state, double level) {
		for (String name : new String[] { "age", "level", "layers" }) {
			IntegerProperty property = intPropertyNamed(state, name);
			if (property != null) {
				int min = property.getPossibleValues().stream().min(Integer::compare).orElse(0);
				int max = property.getPossibleValues().stream().max(Integer::compare).orElse(0);
				return state.setValue(property, clamp(level, min, max));
			}
		}
		return state;
	}

	private static IntegerProperty intPropertyNamed(BlockState state, String name) {
		for (Property<?> property : state.getProperties()) {
			if (property instanceof IntegerProperty && property.getName().equals(name))
				return (IntegerProperty) property;
		}
		return null;
	}

	/**
	 * Write a sign's front text, the port of Bukkit's {@code Sign} block state.
	 *
	 * <p><b>This writes the field directly (via an access transformer) and deliberately does not go
	 * through {@code updateText}/{@code setText}.</b> Every public way into a sign ends at
	 * {@code markUpdated()}, which notifies the sign's level — and during decoration there is no good
	 * answer for that level:
	 *
	 * <ul>
	 * <li><b>Null NPEs.</b> A block entity reached through a {@code WorldGenRegion} over a
	 * {@code ProtoChunk} has no level — it is built on demand by {@code newBlockEntity} and never
	 * told where it lives — so {@code markUpdated}'s {@code level.sendBlockUpdated(…)} throws.
	 * <li><b>The real {@code ServerLevel} deadlocks</b>, which is worse, because it looks like it
	 * works. With a level present, {@code setChanged()} stops no-opping and runs
	 * {@code Level.blockEntityChanged} → {@code getChunkAt} → {@code ServerChunkCache.getChunk} →
	 * {@code CompletableFuture.join()} — a <em>synchronous chunk request from inside chunk
	 * generation</em>, on a generation worker. The future needs a worker to complete; the worker is
	 * blocked waiting for the future. The server wedges mid-"Preparing spawn area" with every worker
	 * parked at 0% CPU. An earlier pass reached for {@code setLevel} to silence the NPE above and
	 * armed this instead; it took a thread dump of a hung client to see it.
	 * </ul>
	 *
	 * <p>Neither notification is wanted. There are no clients to update during worldgen, and the
	 * block entity is already held by the chunk ({@code WorldGenRegion.getBlockEntity} calls
	 * {@code setBlockEntity} on the one it builds), so it is saved without being marked. Setting the
	 * text <em>is</em> the whole operation — which is why the sign needs no level at all, and is not
	 * given one.
	 */
	/**
	 * Put items <em>inside</em> a vanilla shelf (the 1.21.9+ {@code *_shelf} blocks are containers
	 * that display their three slots on the shelf face — shallow ones, so a block stood on top reads
	 * wrong, playtested). Returns false if the block here is not a vanilla shelf, so the caller can
	 * decorate a modded or slab shelf by standing something on it instead. A plain list write, like
	 * the sign text above: no {@code setItem}, whose {@code setChanged} reaches for the level.
	 */
	public final boolean stockShelf(int x, int y, int z, net.minecraft.world.item.Item... items) {
		BlockEntity entity = getActualBlock(x, y, z).getState();
		if (!(entity instanceof net.minecraft.world.level.block.entity.ShelfBlockEntity shelf))
			return false;
		var slots = shelf.getItems();
		for (int i = 0; i < items.length && i < slots.size(); i++)
			if (items[i] != null)
				slots.set(i, new net.minecraft.world.item.ItemStack(items[i]));
		return true;
	}

	private void setSignText(Block block, String... lines) {
		BlockEntity entity = block.getState();
		if (!(entity instanceof SignBlockEntity sign))
			return;

		// Write the same text on both faces so hanging/free-standing signs read from either side (the
		// back is invisible on a wall sign, so mirroring it there costs nothing).
		// 26.3: SignText is immutable and edited through a Mutable; the faces are addressed by slot.
		SignText.Mutable front = sign.getText(SignTextSlot.FRONT).asMutable();
		SignText.Mutable back = sign.getText(SignTextSlot.BACK).asMutable();
		WorldText written = writtenBy == null ? WorldText.ENGLISH : writtenBy.text();
		for (int i = 0; i < lines.length && i < SignText.LINES; i++) {
			// A null line means a blank one. Bukkit's setLine tolerated null; modern
			// Component.literal(null) throws, and it throws inside chunk generation, which fails
			// the whole chunk. Callers legitimately leave gaps — OdonymProvider's fossil names
			// fill only line 1 of a String[4] and leave the rest null.
			Component line = Component.literal(lines[i] == null ? "" : written.sign(lines[i]));
			front.setLine(i, line);
			back.setLine(i, line);
		}
		sign.frontText = front.asImmutable();
		// Direct field write, same as frontText above — setText(back, false) routes through
		// markUpdated(), which NPEs on the null decoration-time level (see accesstransformer.cfg).
		sign.backText = back.asImmutable();
	}

}
