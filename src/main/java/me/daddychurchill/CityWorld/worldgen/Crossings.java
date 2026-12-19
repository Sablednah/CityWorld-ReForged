package me.daddychurchill.CityWorld.worldgen;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where two linear works meet: the rule, as one table. A row is what a railway meets; its ways are tried in order, the
 * first the line can make is taken, and a crossing none of them can make refuses that route. A line none of whose
 * routes is left is not built ({@link Railways}; the survey lists it and why).
 *
 * <table>
 * <tr><th>a railway meets</th><th>ways, in order</th></tr>
 * <tr><td>a single-carriageway highway on the ground</td><td>over (bed {@link #OVER} above the deck), else level
 * (across the deck at its own height: the kerb opened, no climb and no powered rail on it, a signal each side)</td></tr>
 * <tr><td>a dual carriageway or motorway on the ground</td><td>over only</td></tr>
 * <tr><td>a highway's bridge</td><td>under (its deck {@link #UNDER} over the bed), else over</td></tr>
 * <tr><td>a highway's tunnel</td><td>over, {@link #OVER_TUNNEL} above its deck (the bore's cover)</td></tr>
 * <tr><td>a highway's tube under the water</td><td>clear: the line crosses the water far above it</td></tr>
 * <tr><td>another railway</td><td>none yet: refused (no junctions or diamonds)</td></tr>
 * </table>
 */
public final class Crossings {

    private Crossings() {
    }

    /** What a railway meets. */
    public enum Meets { ROAD, WIDE_ROAD, ROAD_BRIDGE, ROAD_TUNNEL, ROAD_TUBE, RAILWAY }

    /** How it crosses. */
    public enum Way { UNDER, OVER, LEVEL, CLEAR }

    /** The bed over a highway's deck to cross over it (six blocks of headroom for the road under the viaduct). */
    public static final int OVER = 8;
    /** The bed over a highway TUNNEL's deck: its arch and cover. */
    public static final int OVER_TUNNEL = 12;
    /** A highway bridge's deck over the bed for the line to pass under it. */
    public static final int UNDER = 8;

    private static final Map<Meets, List<Way>> TABLE = new EnumMap<>(Map.of(
            Meets.ROAD, List.of(Way.OVER, Way.LEVEL),
            Meets.WIDE_ROAD, List.of(Way.OVER),
            Meets.ROAD_BRIDGE, List.of(Way.UNDER, Way.OVER),
            Meets.ROAD_TUNNEL, List.of(Way.OVER),
            Meets.ROAD_TUBE, List.of(Way.CLEAR),
            Meets.RAILWAY, List.of()));

    /** The ways to cross, in order; without {@code levelCrossings} ({@code cities.railways}) never on the level. */
    public static List<Way> ways(Meets meets, boolean levelCrossings) {
        List<Way> ways = TABLE.get(meets);
        return levelCrossings ? ways : ways.stream().filter(w -> w != Way.LEVEL).toList();
    }

    /** What a highway is where the line meets it: by its kind there, and its width (a road that is ever dual is wide). */
    public static Meets of(Highways.Near near) {
        return switch (near.kind()) {
            case TUBE -> Meets.ROAD_TUBE;
            case TUNNEL -> Meets.ROAD_TUNNEL;
            case BRIDGE -> Meets.ROAD_BRIDGE;
            case GROUND -> near.link().half() > near.link().base() ? Meets.WIDE_ROAD : Meets.ROAD;
        };
    }

    /** The bed's least height over the deck to cross over what it meets. */
    public static int over(Meets meets) {
        return meets == Meets.ROAD_TUNNEL ? OVER_TUNNEL : OVER;
    }
}
