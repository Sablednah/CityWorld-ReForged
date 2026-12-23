package me.daddychurchill.CityWorld.worldgen;

import java.util.function.LongFunction;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The decoration region vanilla's own passes are handed in a world with a subway: every write it is asked for goes
 * to the real region, but none into the subway's depth in a chunk that carries the subway. Reads are the region's.
 *
 * <p><b>Why.</b> A chunk's lot, and with it the subway under it, is drawn at the start of the chunk's decoration;
 * vanilla's decoration of that chunk and of its neighbours runs after it, and a feature reaches up to a chunk into
 * its neighbours. So vanilla's underground features landed in the tunnels: a fossil's bone blocks across the track
 * and its coal hanging in the tunnel's air, lush caves' clay in the gravel bed, dripleaf, moss, glow berries and
 * azalea from the ceiling (owner, 2026-12-22: "fossils and lush caves leaking into the subway"). The subway's depth
 * is fixed by the plan ({@code band}: chunk to {lowest, highest} y, or null for a chunk with no subway), so the fence
 * is a test by position and needs nothing drawn first.
 *
 * <p>It is a real {@code WorldGenRegion} over the same chunks, as {@link ShiftedRegion} is, because vanilla's code
 * asks {@code instanceof WorldGenRegion}; its writes are forwarded to the region vanilla made.
 */
public final class SubwayFence extends WorldGenRegion {

    private static final int[] NONE = new int[0];

    private final WorldGenRegion real;
    private final LongFunction<int[]> band;
    private final java.util.HashMap<Long, int[]> known = new java.util.HashMap<>(); // (one chunk's decoration: one thread)

    private SubwayFence(WorldGenRegion real, LongFunction<int[]> band) {
        super(real.getLevel(), ShiftedRegion.holders(real), real.generatingStep, real.center);
        this.real = real;
        this.band = band;
    }

    /** The level to hand vanilla's decoration: fenced where {@code band} says the subway is, else the level. */
    public static WorldGenLevel of(WorldGenLevel level, @Nullable LongFunction<int[]> band) {
        if (band == null || !(level instanceof WorldGenRegion region) || level instanceof ShiftedRegion
                || level instanceof SubwayFence)
            return level;
        return new SubwayFence(region, band);
    }

    private boolean fenced(BlockPos pos) {
        int[] b = known.computeIfAbsent(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4), k -> {
            int[] found = band.apply(k);
            return found == null ? NONE : found;
        });
        return b.length == 2 && pos.getY() >= b[0] && pos.getY() <= b[1];
    }

    @Override
    public boolean ensureCanWrite(BlockPos pos) {
        return real.ensureCanWrite(pos);
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, int flags, int recursionLeft) {
        return !fenced(pos) && real.setBlock(pos, state, flags, recursionLeft);
    }

    @Override
    public boolean removeBlock(BlockPos pos, boolean movedByPiston) {
        return !fenced(pos) && real.removeBlock(pos, movedByPiston);
    }

    @Override
    public boolean destroyBlock(BlockPos pos, boolean dropBlock, @Nullable Entity entity, int recursionLeft) {
        return !fenced(pos) && real.destroyBlock(pos, dropBlock, entity, recursionLeft);
    }

    @Override
    public boolean addFreshEntity(Entity entity) {
        return real.addFreshEntity(entity);
    }
}
