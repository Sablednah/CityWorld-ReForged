package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.integration.StraightTrack;
import me.daddychurchill.CityWorld.integration.TrackKit;
import me.daddychurchill.CityWorld.integration.TrackKits;

/**
 * The railways of CityWorld's own land ({@link CountryRail}) as a train mod's kit lays them ({@code integration/TrackKit},
 * the same kits and the same setting, {@code cities.railways.track}, as the railways between the cities of vanilla
 * land): each track of each segment is one {@link StraightTrack}, a pure function of the plan.
 *
 * <p><b>Who lays a station's track.</b> A line runs on through a station where the segments both sides of it are
 * built, so a station's two chunks are laid by one segment's track, on each track: the segment that arrives (from the
 * west, or the north) where it carries that track, else the one that leaves. A segment's track therefore begins just
 * past the station it leaves where the segment before carries it on, and at that station's buffer where nothing does;
 * and it ends at the far end of the station it arrives at, at the buffer there or where the next segment's begins.
 * A double-track segment meeting a single-track one shares the station's first track with it and lays the second
 * itself.
 *
 * <p>The kit chosen for a track is the world's from its first chunk on ({@link TrackKits#ofStraight}). A line's
 * drawing ({@link CountryRailDrawing}) asks {@link #kitFor} for each track of each chunk; where it answers with a kit
 * the drawing lays no rail, powered rail or redstone of that track and the kit lays its own afterwards.
 */
public final class CountryTrack {

    private CountryTrack() {
    }

    private static final String PREFIX = "country:";

    /** Whether a key of the world's record is one of these tracks'. */
    public static boolean isKey(String key) {
        return key != null && key.startsWith(PREFIX);
    }

    /** The key of track {@code t} (from 0) of the segment that leaves the station in platmap {@code a} of a line. */
    public static String key(boolean northSouth, int line, int a, int t) {
        return PREFIX + (northSouth ? "ns" : "we") + ":" + line + ":" + a + ":" + t;
    }

    /** Whether a segment is built and has track {@code t}. */
    static boolean carries(CountryRail.Segment segment, int t) {
        return segment != null && segment.built() && (t == 0 || segment.twin());
    }

    /** The segment whose track {@code t} is laid in this chunk of a line, or null: none here. */
    static CountryRail.Segment ownerOf(CountryRail.Piece piece, int t) {
        if (piece == null || t >= piece.tracks())
            return null;
        if (piece.station())
            return carries(piece.low(), t) ? piece.low() : carries(piece.high(), t) ? piece.high() : null;
        return carries(piece.low(), t) ? piece.low() : null;
    }

    /** The first chunk along its line of a station in platmap {@code p}. */
    private static int stationChunk(boolean northSouth, int p) {
        return p * PlatMap.Width + (northSouth ? CountryRail.STATION_NS : CountryRail.STATION_WE);
    }

    /** The track of segment {@code s} of a line, track {@code t}, or null where the segment does not carry it. */
    public static StraightTrack of(CountryRail rail, CityWorldGenerator generator, boolean northSouth, int line,
            CountryRail.Segment s, int t) {
        if (!carries(s, t))
            return null;
        String key = key(northSouth, line, s.from(), t);
        Object known = rail.kitTracks.get(key);
        if (known instanceof StraightTrack track)
            return track;
        StraightTrack made = make(rail, generator, northSouth, line, s, t, key);
        Object was = rail.kitTracks.putIfAbsent(key, made);
        return was instanceof StraightTrack track ? track : made;
    }

    private static StraightTrack make(CountryRail rail, CityWorldGenerator generator, boolean ns, int line,
            CountryRail.Segment s, int t, String key) {
        int a = s.from(), b = s.to();
        int firstA = stationChunk(ns, a), firstB = stationChunk(ns, b);
        CountryRail.Segment before = rail.segmentTo(ns, line, a), after = rail.segmentFrom(ns, line, b);
        boolean ownsA = !carries(before, t), through = carries(after, t);
        // (as CountryRailDrawing.laid: a buffer on a station's last block that way, the rails from the next one in)
        int from = ownsA ? firstA * 16 + 1 : (firstA + CountryRail.STATION_CHUNKS) * 16;
        int to = through ? (firstB + CountryRail.STATION_CHUNKS) * 16 - 1 : firstB * 16 + 30;
        int[] rails = new int[to - from + 1];
        for (int w = from; w <= to; w++)
            rails[w - from] = generator.streetLevel + CountryRailDrawing.rise(rail, ns, line, w) + 1;
        // the track's column: across its chunk row (or column) of the line
        int across = (line * PlatMap.Width + (ns ? CountryRail.COL_NS : CountryRail.ROW_WE)) * 16 + CountryRailDrawing.TRACK
                + t * CountryRailDrawing.TWIN;
        List<StraightTrack.Platform> platforms = new ArrayList<>();
        if (ownsA)
            platforms.add(platform(rail, generator, ns, line, a, t, true, false));
        platforms.add(platform(rail, generator, ns, line, b, t, through, true));
        return new StraightTrack(key, t + 1, !ns, across, from, to, rails, ownsA, !through,
                ownsA ? null : key(ns, line, before.from(), t), through ? key(ns, line, b, t) : null, List.copyOf(platforms));
    }

    /**
     * A station's platform beside track {@code t} (the platforms of a station by kind and of the plain one: along its
     * two chunks less a block at each end, outside each track: the first's on the lower side across, the second's on
     * the higher).
     */
    private static StraightTrack.Platform platform(CountryRail rail, CityWorldGenerator generator, boolean ns, int line, int p,
            int t, boolean stopLow, boolean stopHigh) {
        int first = stationChunk(ns, p);
        int[] at = CountryRail.chunkOf(ns, line, first);
        String name = me.daddychurchill.CityWorld.Support.PlaceNames.at(generator, at[0], at[1]);
        CountryRail.Piece piece = rail.pieceOn(ns, at[0], at[1]);
        int tracks = piece == null ? 1 : piece.tracks();
        int row = (line * PlatMap.Width + (ns ? CountryRail.COL_NS : CountryRail.ROW_WE)) * 16 + CountryRailDrawing.TRACK;
        int a0 = first * 16 + 1, a1 = first * 16 + CountryRailDrawing.PLATFORM_LENGTH;
        int c0 = row - 4 - 2, c1 = row + (tracks - 1) * CountryRailDrawing.TWIN + 4 + 2;
        int[] box = ns ? new int[] { c0, a0 - 2, c1, a1 + 2 } : new int[] { a0 - 2, c0, a1 + 2, c1 };
        long station = CountryRail.stationKey(ns, line, p);
        return new StraightTrack.Platform(a0, a1, t == 0 ? -1 : 1, name, stopLow, stopHigh, box, station);
    }

    /** The tracks that meet this one end to end (they are made known with it, for a kit's network). */
    public static List<StraightTrack> beside(CityWorldGenerator generator, StraightTrack track) {
        List<StraightTrack> out = new ArrayList<>();
        CountryRail rail = generator.countryRail;
        if (rail == null)
            return out;
        for (String key : new String[] { track.low(), track.high() }) {
            StraightTrack other = ofKey(generator, key);
            if (other != null)
                out.add(other);
        }
        return out;
    }

    /** The track of a key ({@link #key}), planned if need be: off the server thread only. Null for none. */
    public static StraightTrack ofKey(CityWorldGenerator generator, String key) {
        CountryRail rail = generator == null ? null : generator.countryRail;
        if (rail == null || !isKey(key))
            return null;
        String[] w = key.substring(PREFIX.length()).split(":");
        if (w.length != 4)
            return null;
        boolean ns = w[0].equals("ns");
        int line = Integer.parseInt(w[1]), a = Integer.parseInt(w[2]), t = Integer.parseInt(w[3]);
        CountryRail.Segment s = rail.segmentFrom(ns, line, a);
        return s == null || s.from() != a ? null : of(rail, generator, ns, line, s, t);
    }

    /**
     * The kit that lays track {@code t} of this chunk of a line, or null (vanilla rails, or no such track here), with
     * the track it lays in {@code into[0]}. Decided once a track, and the same for every chunk of it.
     */
    public static TrackKit kitFor(CountryRail rail, CityWorldGenerator generator, CountryRail.Piece piece, int t,
            StraightTrack[] into) {
        CountryRail.Segment owner = ownerOf(piece, t);
        if (owner == null)
            return null;
        StraightTrack track = of(rail, generator, piece.northSouth(), piece.line(), owner, t);
        if (track == null)
            return null;
        if (into != null)
            into[0] = track;
        return TrackKits.ofStraight(generator, track, beside(generator, track));
    }

    /** The kits of each track of a piece (null: rails), and their tracks. */
    public static TrackKit[] kitsOf(CountryRail rail, CityWorldGenerator generator, CountryRail.Piece piece, StraightTrack[] tracks) {
        TrackKit[] kits = new TrackKit[2];
        if (piece == null)
            return kits;
        StraightTrack[] one = new StraightTrack[1];
        for (int t = 0; t < piece.tracks() && t < 2; t++) {
            one[0] = null;
            kits[t] = kitFor(rail, generator, piece, t, one);
            if (tracks != null)
                tracks[t] = kits[t] == null ? null : one[0];
        }
        return kits;
    }

    /** Every track of the segments of a line from the station in platmap {@code from} to the one in {@code to}. */
    public static List<StraightTrack> along(CountryRail rail, CityWorldGenerator generator, boolean ns, int line, int from, int to) {
        List<StraightTrack> out = new ArrayList<>();
        for (int p = from; p < to; p++) {
            if (!rail.stationOf(ns, line, p))
                continue;
            CountryRail.Segment s = rail.segmentFrom(ns, line, p);
            if (s == null || !s.built() || s.from() != p)
                continue;
            for (int t = 0; t < 2; t++) {
                StraightTrack track = of(rail, generator, ns, line, s, t);
                if (track != null)
                    out.add(track);
            }
        }
        return out;
    }
}
