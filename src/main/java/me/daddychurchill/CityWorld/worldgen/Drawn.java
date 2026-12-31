package me.daddychurchill.CityWorld.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * A block written straight into a chunk that is being made, by the drawings that run over a finished lot (a
 * station, a level crossing, a railway).
 *
 * <p>A chunk still being made keeps a block entity's data apart from its blocks, and writing a block into it
 * takes nothing away: a station drawn over a pack's dumpster left the dumpster's data under its platform, and when
 * the chunk was finished the game logged "Failed to create block entity ... got air" (8.2; five in the owner's log
 * of 2026-12-27). So what is written over goes whole, its data with it.
 */
final class Drawn {

    private Drawn() {
    }

    /** As {@code chunk.setBlockState(pos, state, false)}, and the data of a block of another kind that stood there goes. */
    static BlockState set(ChunkAccess chunk, BlockPos pos, BlockState state) {
        BlockState old = chunk.setBlockState(pos, state, false);
        if (old != null && old.hasBlockEntity() && old.getBlock() != state.getBlock())
            chunk.removeBlockEntity(pos);
        return old;
    }
}
