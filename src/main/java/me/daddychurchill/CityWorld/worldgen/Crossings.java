package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where two linear works meet: the rule, as one table. A row is what a railway meets; of the ways the row allows,
 * the one that moves the line least from where the ground would have it is tried first ({@link #order}), then the
 * others, and a crossing none of them can make refuses that route. A line none of whose routes is left is not built
 * ({@link Railways}; the survey lists it and why).
 *
 * <table>
 * <tr><th>a railway meets</th><th>ways</th></tr>
 * <tr><td>a single-carriageway highway on the ground</td><td>on the level where the two are about one height (across the
 * deck at its own height: the kerb opened, no climb and no powered rail on it, a lamp, a raised barrier and a stop line
 * each side); over it on a viaduct where the line is higher (bed {@code clearance} above the deck); under it where the
 * line is lower (the deck {@code clearance} over the bed: the road is carried over the cutting on a bridge)</td></tr>
 * <tr><td>a dual carriageway or motorway on the ground</td><td>over, or under: never on the level</td></tr>
 * <tr><td>a highway's bridge</td><td>under (its deck {@code clearance} over the bed), or over</td></tr>
 * <tr><td>a highway's tunnel</td><td>over, {@link #OVER_TUNNEL} above its deck (the bore's cover)</td></tr>
 * <tr><td>a highway's tube under the water</td><td>clear: the line crosses the water far above it</td></tr>
 * <tr><td>another railway</td><td>over it on a viaduct, or under it (under a line on the ground, in a covered way);
 * never on the level, and never beside it nearer than {@code apart}</td></tr>
 * <tr><td>another railway's bore</td><td>over, {@link #OVER_TUNNEL} above its bed</td></tr>
 * </table>
 */
public final class Crossings {

    private Crossings() {
    }

    /** What a railway meets. */
    public enum Meets { ROAD, WIDE_ROAD, ROAD_BRIDGE, ROAD_TUNNEL, ROAD_TUBE, RAILWAY, RAILWAY_BORE }

    /** How it crosses. */
    public enum Way { UNDER, OVER, LEVEL, CLEAR }

    /** The bed over a highway's deck to cross over it, by default (six blocks of headroom for the road under the viaduct). */
    public static final int OVER = 8;
    /** The bed over a highway TUNNEL's deck, or over the bed of another line's bore: its arch and cover. */
    public static final int OVER_TUNNEL = 12;
    /** A deck over the bed for the line to pass under it, by default: the line's headroom and the arch over it. */
    public static final int UNDER = 8;
    /** What passing under costs over and above the blocks the line must drop: of two equal ways, over. */
    static final double UNDER_BIAS = 2;

    private static final Map<Meets, List<Way>> TABLE = new EnumMap<>(Map.of(
            Meets.ROAD, List.of(Way.LEVEL, Way.OVER, Way.UNDER),
            Meets.WIDE_ROAD, List.of(Way.OVER, Way.UNDER),
            Meets.ROAD_BRIDGE, List.of(Way.UNDER, Way.OVER),
            Meets.ROAD_TUNNEL, List.of(Way.OVER),
            Meets.ROAD_TUBE, List.of(Way.CLEAR),
            Meets.RAILWAY, List.of(Way.OVER, Way.UNDER),
            Meets.RAILWAY_BORE, List.of(Way.OVER)));

    /**
     * The settings a crossing is chosen by ({@code cities.railways}): whether a single road may be crossed on the
     * level, whether a line may pass under a road on the ground, whether a line may cross another line, and the room
     * between a bed and the deck or bed over it.
     */
    public record Rules(boolean level, boolean roadBridges, boolean lines, int clearance) {

        public static final Rules DEFAULT = new Rules(true, true, true, OVER);

        /** The bed's least height over the deck (or the other line's bed) to cross over what it meets. */
        public int over(Meets meets) {
            return meets == Meets.ROAD_TUNNEL || meets == Meets.RAILWAY_BORE ? Math.max(OVER_TUNNEL, clearance) : clearance;
        }
    }

    /** The ways to cross, in the table's order; without {@code levelCrossings} never on the level. */
    public static List<Way> ways(Meets meets, boolean levelCrossings) {
        return ways(meets, new Rules(levelCrossings, true, true, OVER));
    }

    /** The ways the settings leave, in the table's order. */
    public static List<Way> ways(Meets meets, Rules rules) {
        List<Way> ways = new ArrayList<>(TABLE.get(meets));
        if (!rules.level())
            ways.remove(Way.LEVEL);
        if (!rules.roadBridges() && (meets == Meets.ROAD || meets == Meets.WIDE_ROAD))
            ways.remove(Way.UNDER);
        if (!rules.lines() && (meets == Meets.RAILWAY || meets == Meets.RAILWAY_BORE))
            ways.clear();
        return ways;
    }

    /**
     * How far a way moves the line from {@code natural}, the height the ground would have it at where it meets a deck
     * (or another line's bed) between {@code lo} and {@code hi}, whose top block is {@code surface}.
     */
    public static double cost(Way way, Meets meets, Rules rules, double natural, int lo, int hi, int surface) {
        return switch (way) {
            case OVER -> Math.max(0, hi + rules.over(meets) - natural);
            case UNDER -> Math.max(0, natural - (lo - rules.clearance())) + (meets == Meets.ROAD_BRIDGE ? 0 : UNDER_BIAS);
            case LEVEL -> Math.abs(natural - surface);
            case CLEAR -> 0;
        };
    }

    /**
     * The ways to try, the one that moves the line least first: by the ground, not by a coin. On flat land a single
     * road is crossed on the level and a wide one over; a line already high goes over, one already low goes under.
     */
    public static List<Way> order(Meets meets, Rules rules, double natural, int lo, int hi, int surface) {
        List<Way> ways = ways(meets, rules);
        ways.sort(java.util.Comparator.comparingDouble(w -> cost(w, meets, rules, natural, lo, hi, surface))); // stable
        return ways;
    }

    /**
     * What a highway is where the line meets it: by its kind there, and its width there (a dual carriageway is a
     * single road for the first blocks out of its gate, and may be crossed as one).
     */
    public static Meets of(Highways.Near near) {
        return switch (near.kind()) {
            case TUBE -> Meets.ROAD_TUBE;
            case TUNNEL -> Meets.ROAD_TUNNEL;
            case BRIDGE -> Meets.ROAD_BRIDGE;
            case GROUND -> near.link().halfAt(near.along()) > near.link().base() ? Meets.WIDE_ROAD : Meets.ROAD;
        };
    }

    /** The bed's least height over the deck to cross over what it meets, by default. */
    public static int over(Meets meets) {
        return Rules.DEFAULT.over(meets);
    }

    /**
     * One crossing as a line made it: its cells {@code first..last} (on a road's deck or kerb; within reach of another
     * line's works), the cell nearest the middle of what it crosses, what that is and how, and the height of the deck
     * (or the other line's bed) there.
     */
    public record Crossing(int first, int last, int mid, Meets meets, Way way, int level) {

        public boolean road() {
            return meets != Meets.RAILWAY && meets != Meets.RAILWAY_BORE;
        }
    }

    /**
     * What a line's crossings ask of its drawing: the crossings; the cells in a covered way (under a road on the
     * ground, or under another line's bed: a lined cut with a roof, whatever the ground); the cells a viaduct's pier
     * must stand at (beside a road's kerbs, in a dual carriageway's median) and the ones it must not.
     */
    public record Made(List<Crossing> list, boolean[] covered, boolean[] pier, boolean[] noPier) {

        public static Made none(int cells) {
            return new Made(List.of(), new boolean[cells], new boolean[cells], new boolean[cells]);
        }

        public int count(Way way, boolean road) {
            int n = 0;
            for (Crossing c : list)
                if (c.way() == way && c.road() == road)
                    n++;
            return n;
        }
    }
}
