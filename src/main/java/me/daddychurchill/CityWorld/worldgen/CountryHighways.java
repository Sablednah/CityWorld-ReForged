package me.daddychurchill.CityWorld.worldgen;

import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.HeightInfo;
import me.daddychurchill.CityWorld.Support.PlatMap;

/**
 * Highways across the gaps between the towns of CityWorld's own land (8.0; {@code roads.kinds.highways}, worlds stamped
 * 78 only). The street grid joins flat land: two neighbouring junctions of a line are joined by road whenever the
 * farther one stands on flat ground, whatever lies between, but a run of junctions in the hills or the sea is crossed
 * only along the land's "bridge polarity", so most towns had no road to the next one over a hill or across a bay.
 * Here the grid's highway lines ({@link RoadKinds#highwayLine}) are carried on across such a run, from the last flat
 * junction on one side to the first on the other, as plain road chunks: a road chunk under a hill is drawn as a tunnel,
 * over a straight run of water as a raised bridge, and on open ground as the highway kind makes it (a dual carriageway
 * on the built-in kinds).
 *
 * <p><b>Everything here is a pure function of the seed, the settings and the land's shape</b> ({@link HeightInfo}, the
 * bridge polarity, the railway's own pure planner): no platmap's plan is read, so every platmap a gap lies across
 * gives the same answer, in any order, on any thread. The memos only remember answers. The one thing that is not
 * remembered is whether a structure has the ground ({@link #lay}): that answer differs inside a dry plan.
 *
 * <ul>
 * <li><b>A gap</b> is a run of junctions of one line ({@link Gap#a} to {@link Gap#b}, the flat ones at its ends) none
 * of which is flat ground. It is <b>joined by the grid</b> already where every junction from one end to the other has
 * the polarity of the line's axis (the grid's own bridge or tunnel, {@code PlatMap.bridgeDistance}).</li>
 * <li><b>Built</b> where it is not joined, is no longer than {@code longestGap}, a town lies within
 * {@code townReach} districts of each end along the flat land beyond it (and the junction beyond each end is flat,
 * so the grid joins the end to the town's streets), the open water on it is no wider than {@code longestBridge},
 * and nothing crosses it over water: another road (a grid bridge of the other axis, or a north-south highway of
 * this kind for a west-east one) would make both bridges flat decks, and a railway of CityWorld's own land would
 * run into the bridge's ramp. On land the railway meets the road as it meets any street.</li>
 * </ul>
 */
public final class CountryHighways {

    /** The grid's junctions are every five chunks along a line, at chunk 5n + 2. */
    private static final int STEP = 5, OFFSET = 2;
    /** How far a grid bridge of the other axis is followed to find its banks (as CountryRail does). */
    private static final int BRIDGE_LOOK = 480;

    private final CityWorldGenerator generator;
    private final CityWorldSettingsData.CountryHighways settings;

    private final ConcurrentHashMap<Long, Boolean> land = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Float> natures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Gap> gaps = new ConcurrentHashMap<>();
    /** The chunks {@link #lay} turned from something else into road: for the survey's "before" network. */
    public final java.util.Set<Long> laid = ConcurrentHashMap.newKeySet();

    private CountryHighways(CityWorldGenerator generator, CityWorldSettingsData.CountryHighways settings) {
        this.generator = generator;
        this.settings = settings;
    }

    /**
     * The highways between towns of this world, or null: off, a world made before road kinds (stamp 78), vanilla land
     * (which has {@link Highways}), another realm than the overworld, a style whose land is not the plain ground, or no
     * roads at all.
     */
    public static CountryHighways of(CityWorldGenerator generator) {
        var settings = generator.getSettings().countryHighways;
        if (settings == null || !settings.enabled() || !generator.roadKinds || generator.vanillaTerrain
                || generator.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL
                || generator.shapeProvider == null
                || generator.shapeProvider.getClass() != me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal.class
                || !generator.getSettings().includeRoads)
            return null;
        return new CountryHighways(generator, settings);
    }

    public CityWorldSettingsData.CountryHighways settings() {
        return settings;
    }

    // ------------------------------------------------------------------------------------------------ lines

    /** Whether grid line {@code index} of this axis carries highways across the gaps ({@code mainRoads}: every main road). */
    public boolean carries(boolean northSouth, int index) {
        int level = RoadKinds.lineLevel(generator, northSouth, index);
        return level >= 2 || settings.mainRoads() && level >= 1;
    }

    /** The chunk {@code along} chunks along grid line {@code index}: {x, z}. */
    public static int[] chunkOf(boolean northSouth, int index, int along) {
        int across = index * STEP + OFFSET;
        return northSouth ? new int[] { across, along } : new int[] { along, across };
    }

    /** The chunk along a line of junction {@code node}. */
    public static int alongOf(int node) {
        return node * STEP + OFFSET;
    }

    private static long key(boolean northSouth, int index, int node) {
        return (northSouth ? 1L << 62 : 0L) | ((long) (index + (1 << 29)) & 0x3FFFFFFFL) << 31 | ((long) (node + (1 << 29)) & 0x7FFFFFFFL);
    }

    // ---------------------------------------------------------------------------------------------- the land

    private boolean buildable(int chunkX, int chunkZ) {
        return HeightInfo.isBuildableAt(generator, chunkX << 4, chunkZ << 4);
    }

    /** Whether junction {@code node} of a line stands on flat building ground. */
    public boolean flat(boolean northSouth, int index, int node) {
        long k = key(northSouth, index, node);
        Boolean known = land.get(k);
        if (known == null) {
            int[] c = chunkOf(northSouth, index, alongOf(node));
            known = buildable(c[0], c[1]);
            land.put(k, known);
        }
        return known;
    }

    /** Whether a road chunk here would be over water the street grid bridges (as {@code RoadLot.overWater}). */
    private boolean water(int chunkX, int chunkZ) {
        return RoadLot.overWater(generator, chunkX, chunkZ);
    }

    /** Whether a road chunk here would run in a tunnel (as RoadLot draws one: the hill above its roof). */
    private boolean hill(int chunkX, int chunkZ) {
        return HeightInfo.getHeightsFast(generator, chunkX << 4, chunkZ << 4).getMaxHeight() > generator.streetLevel + 9;
    }

    /**
     * How wild the platmap at ({@code px}, {@code pz}) is, near enough: the share of 25 of its chunks whose middle is
     * not at the street's level, with the world's ruralness ({@code CountryRail.nature}'s estimate: the plan's own
     * count reads five heights in each of a hundred chunks).
     */
    public float nature(int px, int pz) {
        long k = (long) px << 32 ^ (pz & 0xFFFFFFFFL);
        Float known = natures.get(k);
        if (known != null)
            return known;
        int wild = 0, sampled = 0;
        for (int x = 1; x < PlatMap.Width; x += 2)
            for (int z = 1; z < PlatMap.Width; z += 2) {
                sampled++;
                if (generator.getFarBlockY(((px * PlatMap.Width + x) << 4) + 8, ((pz * PlatMap.Width + z) << 4) + 8) != generator.structureLevel)
                    wild++;
            }
        float nature = (float) (wild / (double) sampled + generator.getSettings().ruralnessLevel);
        natures.put(k, nature);
        return nature;
    }

    /** Whether the platmap is a town (a neighbourhood or denser), by the land. */
    public boolean town(int px, int pz) {
        return nature(px, pz) < CountryRail.TOWN_NATURE
                && generator.getSettings().inCityRange(px * PlatMap.Width + PlatMap.Width / 2, pz * PlatMap.Width + PlatMap.Width / 2);
    }

    /** The platmap a chunk lies in, {x, z}. */
    private static int[] platmapOf(int chunkX, int chunkZ) {
        return new int[] { Math.floorDiv(chunkX, PlatMap.Width), Math.floorDiv(chunkZ, PlatMap.Width) };
    }

    // ------------------------------------------------------------------------------------------- the grid's

    private boolean polarity(int chunkX, int chunkZ) {
        return generator.shapeProvider.getBridgePolarityAt(chunkX << 4, chunkZ << 4);
    }

    /** Chunks to the far bank of the grid's bridge or tunnel from this chunk that way, or -1 ({@code PlatMap.bridgeDistance}). */
    private int bridgeDistance(int chunkX, int chunkZ, int dx, int dz) {
        boolean p = polarity(chunkX, chunkZ);
        if (p ? dx != 0 : dz != 0)
            return -1;
        int reach = Math.min(generator.shapeProvider.getMaxBridgeReach(), BRIDGE_LOOK), travelled = 0;
        while (true) {
            chunkX += dx;
            chunkZ += dz;
            travelled += Math.abs(dx) + Math.abs(dz);
            if (travelled > reach || polarity(chunkX, chunkZ) != p)
                return -1;
            if (buildable(chunkX, chunkZ))
                return travelled;
        }
    }

    /**
     * Whether the grid carries a street of the OTHER axis through this junction of a gap (not flat ground): a bridge
     * or a tunnel of the grid running across, with a bank both ways ({@code PlatMap.placeIntersection}).
     */
    private boolean gridAcross(boolean northSouth, int chunkX, int chunkZ) {
        int dx = northSouth ? STEP : 0, dz = northSouth ? 0 : STEP; // the other axis
        int one = bridgeDistance(chunkX, chunkZ, dx, dz), other = bridgeDistance(chunkX, chunkZ, -dx, -dz);
        return one >= 0 && other >= 0 && (long) one + other <= generator.shapeProvider.getMaxBridgeReach();
    }

    // ---------------------------------------------------------------------------------------------- the gaps

    /**
     * One run of junctions of a line that are not flat ground, between the flat junctions {@code a} and {@code b}.
     *
     * @param built    whether a highway is laid across it; {@code why} says why not
     * @param grid     the grid joins it already (and nothing is laid)
     * @param water    chunks of it over water, its widest run of them, under a hill, and the rest
     */
    public record Gap(boolean northSouth, int index, int a, int b, boolean built, boolean grid, String why, int water,
            int widestWater, int hill, int open) {

        /** The first and last chunk along the line laid by the highway (between the two flat junctions). */
        public int first() {
            return alongOf(a) + 1;
        }

        public int last() {
            return alongOf(b) - 1;
        }

        /** Its length from flat junction to flat junction, in blocks. */
        public int blocks() {
            return (b - a) * STEP * 16;
        }
    }

    /** The most junctions a gap may span, from the setting: further than this is too long whatever else. */
    private int reachNodes() {
        return Math.max(2, settings.longestGap() / (STEP * 16) + 1);
    }

    /**
     * Whether junction {@code node} of a line is flat ground with flat ground at a junction beside it: the grid joins
     * the two by road whatever lies between, so a highway that ends here meets a street that goes on. A flat junction
     * on its own between two runs of hills or water is passed through, not ended at.
     */
    public boolean anchored(boolean northSouth, int index, int node) {
        return flat(northSouth, index, node) && (flat(northSouth, index, node - 1) || flat(northSouth, index, node + 1));
    }

    /**
     * The gap of grid line {@code index} that chunk {@code along} of it lies in, strictly between its two ends, or
     * null: the chunk lies between two flat junctions side by side (the grid's own road), or the run is more than
     * {@link #reachNodes} junctions long (the same answer from every chunk of it). A gap's ends are the nearest {@linkplain #anchored anchored} junctions either side.
     */
    public Gap gapAt(boolean northSouth, int index, int along) {
        int node = Math.floorDiv(along - OFFSET, STEP); // the junction at or before this chunk
        if (alongOf(node) == along && anchored(northSouth, index, node))
            return null; // an end: the grid's
        if (flat(northSouth, index, node) && flat(northSouth, index, node + 1))
            return null; // between two flat junctions side by side
        int a = node, reach = reachNodes();
        for (int k = 0; !anchored(northSouth, index, a); k++, a--)
            if (k > reach)
                return null;
        int b = node + 1;
        for (int k = 0; !anchored(northSouth, index, b); k++, b++)
            if (k > reach)
                return null;
        if (b - a > reach)
            return null; // too long to be one, whichever chunk of it asks (a walk from its middle would find both ends)
        return gap(northSouth, index, a, b);
    }

    /** The gap whose west (north) end is {@code a}, which the caller found to end at {@code b}. */
    private Gap gap(boolean northSouth, int index, int a, int b) {
        long k = key(northSouth, index, a);
        Gap known = gaps.get(k);
        if (known == null) {
            known = judge(northSouth, index, a, b);
            gaps.put(k, known);
        }
        return known;
    }

    /** The gap beginning at junction {@code a} of a line (east or south of it), or null: {@code a} is no end, or the next junction is flat too. */
    public Gap gapFrom(boolean northSouth, int index, int a) {
        if (!anchored(northSouth, index, a) || flat(northSouth, index, a + 1))
            return null;
        return gapAt(northSouth, index, alongOf(a) + 1);
    }

    /** Whether a town lies within {@code townReach} districts of flat junction {@code end}, along the flat land beyond it ({@code dir}). */
    private boolean townBeyond(boolean northSouth, int index, int end, int dir) {
        int nodes = Math.max(1, settings.townReach()) * PlatMap.Width / STEP;
        for (int k = 0, node = end; k <= nodes; k++, node += dir) {
            if (!flat(northSouth, index, node))
                return false; // the land ends before a town: another gap
            int[] c = chunkOf(northSouth, index, alongOf(node));
            int[] p = platmapOf(c[0], c[1]);
            if (town(p[0], p[1]))
                return true;
        }
        return false;
    }

    private Gap judge(boolean northSouth, int index, int a, int b) {
        int water = 0, wet = 0, widest = 0, hill = 0, open = 0;
        // the grid's own: every junction from one end to the other of the line's axis polarity
        boolean grid = true;
        boolean axis = northSouth; // polarity true: the grid bridges north to south
        for (int node = a; node <= b && grid; node++) {
            int[] c = chunkOf(northSouth, index, alongOf(node));
            grid = polarity(c[0], c[1]) == axis;
        }
        String why = null;
        if (grid)
            why = "joined by the grid";
        if (why == null && (b - a) * STEP * 16 > settings.longestGap())
            why = "longer than " + settings.longestGap() + " blocks";
        if (why == null && !townBeyond(northSouth, index, a, -1))
            why = "no town at the " + (northSouth ? "north" : "west") + " end";
        if (why == null && !townBeyond(northSouth, index, b, 1))
            why = "no town at the " + (northSouth ? "south" : "east") + " end";
        CountryRail rail = generator.countryRail;
        for (int along = alongOf(a) + 1; along < alongOf(b); along++) {
            int[] c = chunkOf(northSouth, index, along);
            boolean wetHere = water(c[0], c[1]);
            if (wetHere) {
                water++;
                wet++;
                widest = Math.max(widest, wet);
            } else {
                wet = 0;
                if (hill(c[0], c[1]))
                    hill++;
                else
                    open++;
            }
            if (why != null)
                continue; // (the counts go on, for the survey)
            if (widest * 16 > settings.longestBridge())
                why = "open water wider than " + settings.longestBridge() + " blocks at chunk " + c[0] + "," + c[1];
            else if (wetHere && Math.floorMod(along - OFFSET, STEP) == 0 && gridAcross(northSouth, c[0], c[1]))
                why = "a street's bridge across it at chunk " + c[0] + "," + c[1];
            else if (wetHere && !northSouth && Math.floorMod(along - OFFSET, STEP) == 0 && carries(true, Math.floorDiv(c[0], STEP))
                    && highwayAt(true, Math.floorDiv(c[0], STEP), c[1]) != null)
                why = "a north-south highway's bridge across it at chunk " + c[0] + "," + c[1];
            else if (wetHere && rail != null && (rail.pieceOn(false, c[0], c[1]) != null || rail.pieceOn(true, c[0], c[1]) != null))
                why = "a railway across it over water at chunk " + c[0] + "," + c[1];
        }
        return new Gap(northSouth, index, a, b, why == null, grid, why, water, widest, hill, open);
    }

    /**
     * The built gap whose highway, or the street that joins one of its ends to the junction beyond it, takes chunk
     * {@code along} of grid line {@code index}, by the land alone (a structure's ground aside); or null. The street to
     * the junction beyond is the grid's own wherever the grid has drawn it; where it has not (a structure's ground kept
     * it out) the highway lays it too, so a highway never ends short of the town's streets.
     */
    public Gap highwayAt(boolean northSouth, int index, int along) {
        Gap g = gapAt(northSouth, index, along);
        if (g != null)
            return g.built() ? g : null;
        int node = Math.floorDiv(along - OFFSET, STEP);
        for (int n = node; n <= node + 1; n++) { // the junction at or after this chunk, and the one at or before
            if (!anchored(northSouth, index, n))
                continue;
            if (along >= alongOf(n - 1) && along <= alongOf(n)) {
                Gap after = gapFrom(northSouth, index, n);
                if (after != null && after.built())
                    return after;
            }
            if (along >= alongOf(n) && along <= alongOf(n + 1)) {
                Gap before = gapAt(northSouth, index, alongOf(n) - 1);
                if (before != null && before.built() && before.b() == n)
                    return before;
            }
        }
        return null;
    }

    /**
     * Whether a highway across a gap is planned through this chunk, or the street that joins its end to the town, by
     * the land alone (a structure's ground aside): what a mall's site and a wide schematic keep off, as they keep off
     * a railway. Either may otherwise take a district's own streets: a mall over the street at a highway's end left
     * the highway ending at the mall's wall.
     */
    public boolean roadOn(int chunkX, int chunkZ) {
        return on(chunkX, chunkZ, false);
    }

    /** As {@link #roadOn}, for a gap that is also {@linkplain #clear laid}: what the plan holds and a structure gives way to. */
    public boolean laidOn(int chunkX, int chunkZ) {
        return on(chunkX, chunkZ, true);
    }

    private boolean on(int chunkX, int chunkZ, boolean laidOnly) {
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            int across = ns ? chunkX : chunkZ, along = ns ? chunkZ : chunkX;
            if (Math.floorMod(across - OFFSET, STEP) != 0)
                continue;
            int index = Math.floorDiv(across, STEP);
            if (!carries(ns, index))
                continue;
            Gap g = highwayAt(ns, index, along);
            if (g != null && (!laidOnly || clear(g)))
                return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------- the plan

    /**
     * Gives a platmap's plan the road chunks of the highways across gaps through it: called while the platmap is
     * planned, after its streets and before the railway's strip and the buildings. Each gap is laid whole or not at all:
     * where a structure has the ground of any chunk of it, or of the junction beyond either end, none of it is (asked
     * of the whole gap by every platmap it crosses, so they agree).
     */
    public void lay(PlatMap platmap) {
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            for (int local = OFFSET; local < PlatMap.Width; local += STEP) {
                int across = (ns ? platmap.originX : platmap.originZ) + local;
                int index = Math.floorDiv(across, STEP);
                if (!carries(ns, index))
                    continue;
                Gap last = null;
                boolean clear = false;
                for (int l = 0; l < PlatMap.Width; l++) {
                    int along = (ns ? platmap.originZ : platmap.originX) + l;
                    Gap g = highwayAt(ns, index, along);
                    if (g == null)
                        continue;
                    if (g != last) {
                        last = g;
                        clear = clear(g);
                    }
                    if (!clear)
                        continue;
                    int x = ns ? local : l, z = ns ? l : local;
                    PlatLot was = platmap.getLot(x, z);
                    if (was != null && (was.style == LotStyle.ROAD || was.style == LotStyle.ROUNDABOUT))
                        continue;
                    platmap.paveLot(x, z, false, !settings.giveWay());
                    PlatLot now = platmap.getLot(x, z);
                    if (now != null && now.style == LotStyle.ROAD)
                        laid.add((long) (platmap.originX + x) << 32 ^ ((platmap.originZ + z) & 0xFFFFFFFFL));
                }
            }
        }
    }

    /**
     * Whether a gap is laid: no chunk of it, nor of the street to the junction beyond either end, is past the roads'
     * range or ground another mod reserved, nor (with {@code giveWay}) the ground of a structure. Without
     * {@code giveWay} a structure's forecast does not stop it: the structure is left out ({@link #dropStarts}).
     */
    public boolean clear(Gap g) {
        var sites = generator.reservedSites;
        for (int along = alongOf(g.a() - 1); along <= alongOf(g.b() + 1); along++) {
            int[] c = chunkOf(g.northSouth(), g.index(), along);
            if (!generator.getSettings().inRoadRange(c[0], c[1]))
                return false;
            if (settings.giveWay() ? generator.isReservedFromRoads(c[0], c[1])
                    : sites != null && sites.isReservedFromRoads(c[0], c[1]))
                return false;
        }
        return true;
    }

    private boolean crosses(int x0, int z0, int x1, int z1) {
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++)
                if (laidOn(cx, cz))
                    return true;
        return false;
    }

    /**
     * Drops a surface structure one of whose pieces would stand on a highway between towns (a ruined portal, a
     * shipwreck, a village across the road), as the railways of CityWorld's own land do; one underground (a
     * stronghold, trial chambers) passes beneath. Not with {@code giveWay}, where the highway is not built instead.
     */
    public void dropStarts(net.minecraft.world.level.chunk.ChunkAccess chunk) {
        if (settings.giveWay())
            return;
        for (var entry : java.util.List.copyOf(chunk.getAllStarts().entrySet())) {
            var start = entry.getValue();
            if (!start.isValid() || entry.getKey().step()
                    != net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES)
                continue;
            var whole = start.getBoundingBox();
            if (!crosses(whole.minX(), whole.minZ(), whole.maxX(), whole.maxZ()))
                continue;
            for (var piece : start.getPieces()) {
                var box = piece.getBoundingBox();
                if (crosses(box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
                    chunk.setStartForStructure(entry.getKey(),
                            net.minecraft.world.level.levelgen.structure.StructureStart.INVALID_START);
                    break;
                }
            }
        }
    }
}
