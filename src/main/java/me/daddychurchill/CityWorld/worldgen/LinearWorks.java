package me.daddychurchill.CityWorld.worldgen;

/**
 * The keep-clear register: every linear work of a vanilla-land world (its {@link Highways}, its {@link Railways}), asked
 * as one whether anything else may stand on a square of ground. A village whose street would cross one is dropped
 * ({@code CityWorldChunkGenerator.dropStartsOnHighways}), a mall is not planned over one ({@code Plats/Urban/Mall}).
 * With no railways the answers are the highways' own, exactly.
 */
public final class LinearWorks {

    private final Highways highways;
    private final Railways railways;

    /** Either may be null (off). */
    public LinearWorks(Highways highways, Railways railways) {
        this.highways = highways;
        this.railways = railways;
    }

    /** Whether there is any work to keep clear of. */
    public boolean isEmpty() {
        return highways == null && railways == null;
    }

    /**
     * Whether any work, with the slopes beside it, comes within {@code margin} blocks of this square of blocks
     * ({@link Highways#crosses}, {@link Railways#crosses}).
     */
    public boolean crosses(int x0, int z0, int x1, int z1, int margin) {
        return highways != null && highways.crosses(x0, z0, x1, z1, margin)
                || railways != null && railways.crosses(x0, z0, x1, z1, margin);
    }
}
