package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The terrain-writing implementation of the block seam, backed by a {@link ChunkAccess}
 * (a {@code ProtoChunk} during world generation). This replaces the Bukkit
 * {@code ChunkGenerator.ChunkData} used by the original.
 *
 * <p>Callers address blocks in chunk-local coordinates (x,z in {@code 0..15}, y in world space);
 * this class maps them to world {@link BlockPos} for the chunk it wraps. {@code ProtoChunk} updates
 * the generation heightmaps automatically on {@code setBlockState}.
 */
public final class InitialBlocks extends AbstractBlocks {

    public final ChunkAccess chunkData;

    /** Which realm this chunk is in, for the pack's block substitutes ({@code CityWorldDataMaps.SUBSTITUTE}). */
    private final me.daddychurchill.CityWorld.compat.Environment realm;

    /** The world's {@code includeWorkingLights}: off puts out every light this chunk draws ({@code CityWorldDataMaps.UNLIT}). */
    private final boolean lightsOn;

    public InitialBlocks(CityWorldGenerator aGenerator, ChunkAccess chunk, int sectionX, int sectionZ) {
        super(aGenerator);
        this.realm = aGenerator.worldEnvironment;
        this.lightsOn = aGenerator.getSettings().includeWorkingLights;

        this.sectionX = sectionX;
        this.sectionZ = sectionZ;
        this.chunkData = chunk;
    }

    /**
     * How far above the y it is asked for every block is really read and written. Zero everywhere but a
     * vanilla-terrain world, where each city stands at its own level while lots draw at the one street level
     * they have always known; see {@code worldgen.CitySites}. The decoration half is {@code ShiftedRegion}.
     */
    public int yShift;

    /** Chunk-local (x,z)+world y → world block position for the wrapped chunk. */
    private BlockPos at(int x, int y, int z) {
        return new BlockPos(getOriginX() + x, y + yShift, getOriginZ() + z);
    }

    private void put(int x, int y, int z, BlockState state) {
        BlockPos pos = at(x, y, z);
        state = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.substitute(state, pos, realm,
                lightsOn || me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.hasOwnPower());
        ChunkProbe.watch(pos, state);
        BlockState wrapper = me.daddychurchill.CityWorld.worldgen.Wraps.wrapping();
        if (wrapper != null && me.daddychurchill.CityWorld.worldgen.Wraps.place(chunkData, pos, wrapper, state))
            return;
        chunkData.setBlockState(pos, state, false);
    }

    public BlockState getState(int x, int y, int z) {
        return chunkData.getBlockState(at(x, y, z));
    }

    /**
     * Give stacked fence-like blocks their part: a block with a {@code fencepart} property (Macaw's metal
     * fences) is {@code bottom} when the same block stands on it and {@code top} otherwise. The mod derives
     * this from neighbours when a player places them; the generation stage has no level for that logic to
     * run in, but it can read and rewrite its own cells, which is all this needs. Run once a chunk's walls
     * and fences are drawn, over the height they span.
     */
    public void stackFenceParts(int y1, int y2) {
        for (int x = 0; x < width; x++)
            for (int z = 0; z < width; z++)
                for (int y = y1; y < y2; y++) {
                    BlockState state = getState(x, y, z);
                    net.minecraft.world.level.block.state.properties.Property<?> part = null;
                    for (var p : state.getProperties())
                        if (p.getName().equals("fencepart")) {
                            part = p;
                            break;
                        }
                    if (part == null)
                        continue;
                    boolean stacked = y + 1 < y2 && getState(x, y + 1, z).getBlock() == state.getBlock();
                    BlockState next = withParsed(state, part, stacked ? "bottom" : "top");
                    if (next != state)
                        put(x, y, z, next);
                }
    }

    private static <T extends Comparable<T>> BlockState withParsed(BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    public boolean isType(int x, int y, int z, Material material) {
        return getState(x, y, z).is(material.getBlock());
    }

    public boolean isType(int x, int y, int z, Material... materials) {
        BlockState block = getState(x, y, z);
        for (Material material : materials)
            if (block.is(material.getBlock()))
                return true;
        return false;
    }

    @Override
    public boolean isEmpty(int x, int y, int z) {
        return getState(x, y, z).isAir();
    }

    @Override
    public boolean isWaterAt(int x, int y, int z) {
        return getState(x, y, z).getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    @Override
    public void setAtmosphereBlock(int x, int y, int z, Material material) {
        put(x, y, z, material.getBlockState());

        // Disconnect any neighbouring connectable blocks (fences/panes/walls) that were facing into
        // this newly-cleared cell, matching the old MultipleFacing cleanup.
        if (x > 0)
            clearFaceToward(x - 1, y, z, BlockStateProperties.EAST);
        if (x < 15)
            clearFaceToward(x + 1, y, z, BlockStateProperties.WEST);
        if (z > 0)
            clearFaceToward(x, y, z - 1, BlockStateProperties.SOUTH);
        if (z < 15)
            clearFaceToward(x, y, z + 1, BlockStateProperties.NORTH);
    }

    private void clearFaceToward(int x, int y, int z, BooleanProperty face) {
        BlockState state = getState(x, y, z);
        if (state.hasProperty(face))
            put(x, y, z, state.setValue(face, false));
    }

    /** Join the connectable neighbours (fences, panes, walls) of {@code x,y,z} back onto it — the
     *  inverse of what {@link #setAtmosphereBlock} does, for a gate set into a hole aired out a moment
     *  before: the fence either side had just been told to let go (owner's unjoined yard gates, 2026-09-19). */
    public void reconnectNeighbours(int x, int y, int z) {
        if (x > 0)
            setFaceToward(x - 1, y, z, BlockStateProperties.EAST);
        if (x < 15)
            setFaceToward(x + 1, y, z, BlockStateProperties.WEST);
        if (z > 0)
            setFaceToward(x, y, z - 1, BlockStateProperties.SOUTH);
        if (z < 15)
            setFaceToward(x, y, z + 1, BlockStateProperties.NORTH);
    }

    private void setFaceToward(int x, int y, int z, BooleanProperty face) {
        BlockState state = getState(x, y, z);
        if (state.hasProperty(face) && !state.isAir())
            put(x, y, z, state.setValue(face, true));
    }

    public Material getBlock(int x, int y, int z) {
        return Material.of(getState(x, y, z).getBlock());
    }

    @Override
    public void setBlock(int x, int y, int z, Material material) {
        put(x, y, z, material.getBlockState());
    }

    @Override
    protected void setBlock(int x, int y, int z, Material material, SlabType type) {
        put(x, y, z, material.asSlab(type));
    }

    @Override
    public void setBlock(int x, int y, int z, Material material, BlockFace facing) {
        put(x, y, z, material.withFacing(facing));
    }

    @Override
    public void setBlock(int x, int y, int z, Material material, BlockFace... facing) {
        put(x, y, z, material.withFaces(facing));
    }

    @Override
    public void setBlockIfEmpty(int x, int y, int z, Material material) {
        if (isEmpty(x, y, z) && !isEmpty(x, y - 1, z))
            put(x, y, z, material.getBlockState());
    }

    @Override
    public void clearBlock(int x, int y, int z) {
        put(x, y, z, Blocks.AIR.defaultBlockState());
    }

    // ================ Walls
    @Override
    public void setWalls(int x1, int x2, int y1, int y2, int z1, int z2, Material material) {
        setBlocks(x1, x2, y1, y2, z1, z1 + 1, material);
        setBlocks(x1, x2, y1, y2, z2 - 1, z2, material);
        setBlocks(x1, x1 + 1, y1, y2, z1 + 1, z2 - 1, material);
        setBlocks(x2 - 1, x2, y1, y2, z1 + 1, z2 - 1, material);
    }

    // ================ Layers
    @Override
    public int setLayer(int blocky, Material material) {
        setBlocks(0, width, blocky, blocky + 1, 0, width, material);
        return blocky + 1;
    }

    @Override
    public int setLayer(int blocky, int height, Material material) {
        setBlocks(0, width, blocky, blocky + height, 0, width, material);
        return blocky + height;
    }

    @Override
    public int setLayer(int blocky, int height, int inset, Material material) {
        setBlocks(inset, width - inset, blocky, blocky + height, inset, width - inset, material);
        return blocky + height;
    }

    @Override
    public void setDoor(int x, int y, int z, Material material, BlockFace facing) {
        clearBlock(x, y, z);
        clearBlock(x, y + 1, z);

        facing = fixFacing(facing);
        facing = facing.getOppositeFace();

        put(x, y, z, material.asDoorHalf(false, facing));
        put(x, y + 1, z, material.asDoorHalf(true, facing));
    }
}
