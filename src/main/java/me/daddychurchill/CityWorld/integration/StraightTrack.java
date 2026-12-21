package me.daddychurchill.CityWorld.integration;

import java.util.List;

/**
 * One track of a railway that runs dead straight along the compass, as a train mod's kit lays it: the railways of
 * CityWorld's own land ({@code worldgen/CountryRail}; set out for the kits by {@code worldgen/CountryTrack}). The
 * other railway, between the cities of vanilla land, is a {@code Railways.Link} with bends; this is the plainer
 * shape, one track at a time, so that a track that begins or ends at a different place from the one beside it (a
 * double-track stretch meeting a single-track one at a station) is simply its own.
 * <p>The track runs toward the higher {@code along} (east where {@code alongX}, else south), from block {@code from}
 * to block {@code to} along it, in the column {@code across} (z where {@code alongX}, else x). {@code rail[k]} is the
 * height of the rail at block {@code from + k}: where vanilla's rail stands, one over the bed. A step in it is a
 * vanilla rail's slope; a kit lays its own ramp over the steps. Where {@code bufferLow} (or {@code bufferHigh}) the
 * track stops at that end in a buffer, which the line draws; otherwise it goes on as another track's
 * ({@code low} / {@code high}: that track's key, or null), whose first block is the next one along.
 *
 * @param key       the track's name in the world's record of which kit laid it ({@code data/cityworld_tracks.json});
 *                  never the form of a {@code Railways.Link}'s
 * @param number    which track of its line this is, from 1 (a platform takes its number)
 * @param platforms its platforms, in order along it
 */
public record StraightTrack(String key, int number, boolean alongX, int across, int from, int to, int[] rail,
        boolean bufferLow, boolean bufferHigh, String low, String high, List<Platform> platforms) {

    /**
     * A platform beside the track, from block {@code from} to {@code to} along it, on the side {@code side} (-1: the
     * lower across, 1: the higher), its edge {@link #EDGE} from the track. {@code stopLow}: a train running toward the
     * lower along stops here (its front near the low end); {@code stopHigh}: one running toward the higher (near the
     * high end). {@code box}: the station's ground, both tracks and their platforms, {minX, minZ, maxX, maxZ}; and
     * {@code station}: a number for the station, the same for every track of it.
     */
    public record Platform(int from, int to, int side, String name, boolean stopLow, boolean stopHigh, int[] box,
            long station) {
    }

    /** How far a platform's edge is from its track's middle, as on the other railway. */
    public static final int EDGE = 2;

    public int length() {
        return to - from + 1;
    }

    /** The rail's height at block {@code along}, or {@link Integer#MIN_VALUE} past the track's ends. */
    public int railAt(int along) {
        return along < from || along > to ? Integer.MIN_VALUE : rail[along - from];
    }

    public int x(int along) {
        return alongX ? along : across;
    }

    public int z(int along) {
        return alongX ? across : along;
    }

    /** The block along the track of a world column, and its distance across from the track (signed). */
    public int alongOf(int x, int z) {
        return alongX ? x : z;
    }

    public int acrossOf(int x, int z) {
        return (alongX ? z : x) - across;
    }

    /** Whether the track has a block in this chunk, or one beside it. */
    public boolean near(int chunkX, int chunkZ) {
        int a0 = from >> 4, a1 = to >> 4, c = across >> 4;
        int ca = alongX ? chunkX : chunkZ, cc = alongX ? chunkZ : chunkX;
        return ca >= a0 - 1 && ca <= a1 + 1 && Math.abs(cc - c) <= 1;
    }
}
