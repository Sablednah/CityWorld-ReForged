package me.daddychurchill.CityWorld.Support;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Glazed terracotta laid as a tiler would lay it: four tiles turned about a point, so the quarter pictures join into
 * whole ones. Drawn from a material alone every tile faces north, and a floor of it is the same quarter over and over
 * (owner, 2026-12-30, with a corner of a shop floor he had turned by hand; the arrangement here is his: north, east,
 * south, west clockwise from the even-even cell).
 *
 * <p>Five of the sixteen colours do not join that way but one turn on ({@code #cityworld:build/glazed_turned}),
 * measured on vanilla's textures as the colour step across the seams.
 *
 * <p>A tile turned for the floor above it is wrong for the ceiling below (seen from there it turns the other way), so
 * one is chosen: the floor, unless something solid stands on the tile. A wall comes right from both its sides at once.
 *
 * <p>The answer is a function of the cell's coordinates, so it runs on across chunks, and nothing is drawn from the
 * dice. A tile that does not face north was turned by whoever placed it and is left alone, but for a standing wall's above
 * the street: the wall code hands every block the list of sides it runs to, for panes, and a tile takes the last of them.
 */
public final class TilePattern {

    private TilePattern() {}

    /** What a tile faces at each quarter turn of its model (the blockstate file's y: 0, 90, 180, 270). */
    private static final Direction[] BY_TURN = { Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST };

    /** The quarter of the four-tile picture a cell is: 0 top left, 1 top right, 2 bottom right, 3 bottom left. */
    private static int quarter(int across, int down) {
        return (down & 1) == 0 ? across & 1 : 3 - (across & 1);
    }

    /** The facing of a floor's (or a ceiling's) tile. */
    public static Direction floor(int x, int z, boolean turned) {
        return BY_TURN[(2 + quarter(x, z) + (turned ? 1 : 0)) & 3];
    }

    /** The facing of a tile seen only from below. */
    public static Direction ceiling(int x, int z, boolean turned) {
        return BY_TURN[(2 - quarter(x, z) - (turned ? 1 : 0)) & 3];
    }

    /** The facing of a wall's tile; {@code along} is its x where the wall runs along x, else its z. */
    public static Direction wall(Direction.Axis run, int along, int y, boolean turned) {
        int face = run == Direction.Axis.X ? 0 : 1; // the north (south) or the east (west) side
        return BY_TURN[(face - 1 - quarter(along, y) - (turned ? 1 : 0)) & 3];
    }

    private static boolean isTile(BlockState state) {
        return state.getBlock() instanceof GlazedTerracottaBlock;
    }

    /** Turn the glazed tiles of this chunk's own cells; {@code street} is the street's level. */
    public static void apply(SupportBlocks chunk, int street) {
        if (!(chunk instanceof RealBlocks real))
            return;
        ServerLevelAccessor level = real.getServerLevel();
        if (level == null)
            return;
        int oX = real.getOriginX(), oZ = real.getOriginZ();
        ChunkAccess access = level.getChunk(oX >> 4, oZ >> 4);
        LevelChunkSection[] sections = access.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(TilePattern::isTile))
                continue;
            int oY = access.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!isTile(state))
                            continue;
                        BlockPos pos = new BlockPos(oX + x, oY + y, oZ + z);
                        Direction was = state.getValue(HorizontalDirectionalBlock.FACING);
                        if (was != Direction.NORTH && (oY + y <= street || !same(level, pos.above(), state.getBlock())
                                && !same(level, pos.below(), state.getBlock())))
                            continue;
                        Direction facing = facing(level, pos, state);
                        if (facing != was)
                            level.setBlock(pos, state.setValue(HorizontalDirectionalBlock.FACING, facing),
                                    Block.UPDATE_CLIENTS);
                    }
        }
    }

    /** What this tile should face, by what it is part of (its neighbours' blocks, never their facing). */
    private static Direction facing(ServerLevelAccessor level, BlockPos pos, BlockState state) {
        boolean turned = state.is(MaterialTags.BUILD_GLAZED_TURNED);
        Direction.Axis run = wallRun(level, pos, state.getBlock());
        if (run != null)
            return wall(run, run == Direction.Axis.X ? pos.getX() : pos.getZ(), pos.getY(), turned);
        return shows(level, pos.above()) || !shows(level, pos.below()) ? floor(pos.getX(), pos.getZ(), turned)
                : ceiling(pos.getX(), pos.getZ(), turned);
    }

    /** The way a wall runs through this tile, or null where the tile is a floor's or a ceiling's. */
    private static Direction.Axis wallRun(ServerLevelAccessor level, BlockPos pos, Block block) {
        boolean east = same(level, pos.east(), block), west = same(level, pos.west(), block);
        boolean north = same(level, pos.north(), block), south = same(level, pos.south(), block);
        boolean x = east || west, z = north || south;
        boolean stacked = same(level, pos.above(), block) || same(level, pos.below(), block);
        // (a single course with glass over or under it is a wall's, between two rows of windows)
        if (stacked ? east && west && north && south : x && z || air(level, pos.above()) + air(level, pos.below()) > 0)
            return null;
        if (x != z)
            return x ? Direction.Axis.X : Direction.Axis.Z;
        // where an inner wall meets this one, the one that runs on past the meeting
        if (x && (east && west) != (north && south))
            return east && west ? Direction.Axis.X : Direction.Axis.Z;
        // a corner, or a pier between two windows: the run whose sides stand in the open
        int across = air(level, pos.north()) + air(level, pos.south()), along = air(level, pos.east()) + air(level, pos.west());
        return across >= along ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static int air(ServerLevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos).isAir() ? 1 : 0;
    }

    private static boolean same(ServerLevelAccessor level, BlockPos pos, Block block) {
        return level.getBlockState(pos).is(block);
    }

    /** Whether the face against this cell can be seen: nothing solid stands in it. */
    private static boolean shows(ServerLevelAccessor level, BlockPos pos) {
        return !level.getBlockState(pos).canOcclude();
    }
}
