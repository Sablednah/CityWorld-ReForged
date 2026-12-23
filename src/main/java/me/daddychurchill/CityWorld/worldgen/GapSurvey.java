package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;

/**
 * The probe of the highways across the gaps between towns ({@link CountryHighways}), {@code -Dcityworld.probe=survey:gaps}:
 * every gap of a highway line in the districts {@code -Dcityworld.probe.cells} (default 12) each way from the origin
 * (or {@code -Dcityworld.probe.at=x,z}), by the land alone: where it is, how long, how much of it is water, hill and
 * open land, and whether it is built (and why not), with the counts.
 * <p>{@code survey:gaps:plan} also plans those districts and checks every built gap in the plan (a road on every chunk
 * from the junction beyond one end to the junction beyond the other), then counts the towns (districts of a
 * neighbourhood or denser, joined side by side) and which of them the roads join, with the highways and without
 * them. {@code survey:gaps:gen:<we|ns>:<line>:<a>:<b>} generates the gap of grid line {@code line} between its flat
 * junctions {@code a} and {@code b} (with a junction beyond each end and a chunk either side) and saves it.
 */
public final class GapSurvey {

    private GapSurvey() {
    }

    public static void run(ServerLevel level, String spec) {
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY gaps: this dimension is not CityWorld's");
            return;
        }
        CityWorldGenerator ctx = cw.getContext(level);
        CountryHighways hw = ctx.countryHighways;
        if (hw == null) {
            CityWorldMod.LOGGER.warn("SURVEY gaps: no highways between towns here (roads.kinds.highways.enabled, CityWorld's own land, a world with road kinds)");
            return;
        }
        if (spec.startsWith("survey:gaps:gen:")) {
            generate(level, ctx, hw, spec.substring("survey:gaps:gen:".length()).trim().split(":"));
            return;
        }
        int cells = Integer.getInteger("cityworld.probe.cells", 12), w = PlatMap.Width;
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int ox = Math.floorDiv(Integer.parseInt(at[0].trim()), w * 16), oz = Math.floorDiv(Integer.parseInt(at[1].trim()), w * 16);
        // the square, in chunks
        int cx0 = (ox - cells) * w, cx1 = (ox + cells + 1) * w - 1, cz0 = (oz - cells) * w, cz1 = (oz + cells + 1) * w - 1;

        // what laying costs a platmap that nothing has asked about yet: lay's own questions (the paving aside, which
        // is the grid's), for 10x10 platmaps far from the square, one after another as a planner meets them
        long askStart = System.nanoTime();
        int asked = 0, askedOn = 0;
        for (int px = ox + 400; px < ox + 410; px++)
            for (int pz = oz + 400; pz < oz + 410; pz++) {
                asked++;
                for (int axis = 0; axis < 2; axis++) {
                    boolean ns = axis == 1;
                    for (int local = 2; local < w; local += 5) {
                        int index = Math.floorDiv((ns ? px : pz) * w + local, 5);
                        if (!hw.carries(ns, index))
                            continue;
                        for (int l = 0; l < w; l++) {
                            CountryHighways.Gap g = hw.highwayAt(ns, index, (ns ? pz : px) * w + l);
                            if (g != null && hw.clear(g))
                                askedOn++;
                        }
                    }
                }
            }
        CityWorldMod.LOGGER.warn("SURVEY gaps: laying asks {} microseconds a platmap nothing has asked about ({} platmaps, {} chunks of highway among them)",
                (System.nanoTime() - askStart) / asked / 1000, asked, askedOn);

        long started = System.nanoTime();
        List<CountryHighways.Gap> found = new ArrayList<>();
        Map<String, Integer> verdicts = new TreeMap<>();
        int lines = 0;
        long builtChunks = 0, builtWater = 0, builtHill = 0, builtOpen = 0;
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            int across0 = ns ? cx0 : cz0, across1 = ns ? cx1 : cz1, along0 = ns ? cz0 : cx0, along1 = ns ? cz1 : cx1;
            for (int index = Math.floorDiv(across0, 5); index <= Math.floorDiv(across1, 5); index++) {
                if (!hw.carries(ns, index))
                    continue;
                lines++;
                for (int node = Math.floorDiv(along0, 5); node <= Math.floorDiv(along1, 5); node++) {
                    CountryHighways.Gap g = hw.gapFrom(ns, index, node);
                    if (g == null)
                        continue;
                    found.add(g);
                    String kind = kind(g);
                    verdicts.merge(g.built() ? "built (" + kind + ")" : g.grid() ? "joined by the grid already (" + kind + ")"
                            : "refused: " + reason(g.why()), 1, Integer::sum);
                    if (g.built()) {
                        builtChunks += g.last() - g.first() + 1;
                        builtWater += g.water();
                        builtHill += g.hill();
                        builtOpen += g.open();
                    }
                }
                // a gap too long to be one: its first chunk answers null (counted apart)
            }
        }
        long judged = System.nanoTime() - started;
        // a second planner of the same world, asked from the far end of each gap and in the reverse order: the same
        CountryHighways second = CountryHighways.of(ctx);
        int differ = 0;
        StringBuilder differs = new StringBuilder();
        for (int i = found.size() - 1; i >= 0 && second != null; i--) {
            CountryHighways.Gap g = found.get(i);
            CountryHighways.Gap other = second.gapAt(g.northSouth(), g.index(), g.last());
            if (!g.equals(other) && differ++ < 4)
                differs.append(" [").append(g).append(" against ").append(other).append(']');
        }
        CityWorldMod.LOGGER.warn("SURVEY gaps: a second planner asked from the other end judges {} of {} gaps differently{}", differ,
                found.size(), differs);
        for (CountryHighways.Gap g : found) {
            int[] a = CountryHighways.chunkOf(g.northSouth(), g.index(), CountryHighways.alongOf(g.a()));
            int[] b = CountryHighways.chunkOf(g.northSouth(), g.index(), CountryHighways.alongOf(g.b()));
            CityWorldMod.LOGGER.warn("SURVEY gaps {} {} line {} nodes {}..{}: chunks {},{} to {},{} (blocks {} {} to {} {}), {} blocks; water {} (widest {}), hill {}, open {}: {}",
                    kind(g), g.northSouth() ? "ns" : "we", g.index(), g.a(), g.b(), a[0], a[1], b[0], b[1], a[0] * 16 + 8, a[1] * 16 + 8,
                    b[0] * 16 + 8, b[1] * 16 + 8, g.blocks(), g.water(), g.widestWater(), g.hill(), g.open(),
                    (g.built() ? "BUILT" + (hw.clear(g) ? "" : " but a structure has its ground: NOT LAID" + whose(cw, ctx, g)) : g.why())
                            + railways(ctx, g));
        }
        CityWorldMod.LOGGER.warn("SURVEY gaps: {} highway lines in {}x{} districts round {},{}; {} gaps; {}", lines, 2 * cells + 1,
                2 * cells + 1, ox, oz, found.size(), verdicts);
        CityWorldMod.LOGGER.warn("SURVEY gaps: built {} chunks = {} km of highway ({} over water, {} under hills, {} on open ground); judged in {} ms",
                builtChunks, String.format(java.util.Locale.ROOT, "%.1f", builtChunks * 16 / 1000.0), builtWater, builtHill, builtOpen,
                judged / 1_000_000L);

        if (!spec.startsWith("survey:gaps:plan"))
            return;
        // ---- the plan: every platmap of the square
        long planStart = System.nanoTime();
        int pw = 2 * cells + 1;
        PlatMap[][] maps = new PlatMap[pw][pw];
        for (int px = 0; px < pw; px++)
            for (int pz = 0; pz < pw; pz++)
                maps[px][pz] = ctx.getPlatMap((ox - cells + px) * w, (oz - cells + pz) * w);
        long planned = System.nanoTime() - planStart;
        int side = pw * w;
        boolean[] road = new boolean[side * side], laid = new boolean[side * side];
        for (int x = 0; x < side; x++)
            for (int z = 0; z < side; z++) {
                int chunkX = cx0 + x, chunkZ = cz0 + z;
                PlatLot lot = maps[x / w][z / w].getMapLot(chunkX, chunkZ);
                road[x * side + z] = lot != null && (lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.ROUNDABOUT);
                laid[x * side + z] = hw.laid.contains((long) chunkX << 32 ^ (chunkZ & 0xFFFFFFFFL));
            }
        // each built gap in the plan: a road from the junction beyond one end to the junction beyond the other
        int checked = 0, broken = 0, notLaid = 0;
        Map<String, Integer> lotsOn = new TreeMap<>();
        StringBuilder wrong = new StringBuilder();
        for (CountryHighways.Gap g : found) {
            if (!g.built())
                continue;
            int first = CountryHighways.alongOf(g.a() - 1), last = CountryHighways.alongOf(g.b() + 1);
            int[] f = CountryHighways.chunkOf(g.northSouth(), g.index(), first), l = CountryHighways.chunkOf(g.northSouth(), g.index(), last);
            if (Math.min(f[0], l[0]) < cx0 || Math.max(f[0], l[0]) > cx1 || Math.min(f[1], l[1]) < cz0 || Math.max(f[1], l[1]) > cz1)
                continue; // runs out of the square
            if (!hw.clear(g)) {
                notLaid++;
                continue;
            }
            checked++;
            for (int along = first; along <= last; along++) {
                int[] c = CountryHighways.chunkOf(g.northSouth(), g.index(), along);
                PlatLot lot = maps[(c[0] - cx0) / w][(c[1] - cz0) / w].getMapLot(c[0], c[1]);
                String what = lot instanceof RoadLot r ? (r.isRoundaboutRoad() ? "roundabout" : r.isTunnelOrOverWater(ctx) ? (RoadLot.overWater(ctx, c[0], c[1])
                        ? "road over water" : "road in a tunnel") : "road") : lot == null ? "nothing" : lot.getClass().getSimpleName();
                lotsOn.merge(what, 1, Integer::sum);
                if (!road[(c[0] - cx0) * side + (c[1] - cz0)] && broken++ < 12)
                    wrong.append(' ').append(c[0]).append(',').append(c[1]).append('=').append(what).append(hw.roadOn(c[0], c[1]) ? "(on the way)" : "(an end)");
            }
        }
        CityWorldMod.LOGGER.warn("SURVEY gaps plan: {} platmaps planned in {} s; {} built gaps checked (and {} a structure keeps), lots along them {}; chunks without a road {}{}",
                pw * pw, planned / 1_000_000_000L, checked, notLaid, lotsOn, broken, wrong);

        // tunnel junctions (a road in a hill with roads on both axes): where RoadLot's chamber is drawn
        StringBuilder chambers = new StringBuilder();
        int chamberCount = 0;
        for (int x = 1; x + 1 < side; x++)
            for (int z = 1; z + 1 < side; z++) {
                int chunkX = cx0 + x, chunkZ = cz0 + z;
                if (!road[x * side + z]
                        || !(maps[x / w][z / w].getMapLot(chunkX, chunkZ) instanceof RoadLot r) || r.isRoundaboutRoad()
                        || !r.isTunnelOrOverWater(ctx) || RoadLot.overWater(ctx, chunkX, chunkZ))
                    continue;
                boolean ew = road[(x - 1) * side + z] || road[(x + 1) * side + z];
                boolean ns = road[x * side + z - 1] || road[x * side + z + 1];
                if (ew && ns && chamberCount++ < 8)
                    chambers.append(' ').append(chunkX).append(',').append(chunkZ).append(laid[x * side + z] ? "*" : "");
            }
        CityWorldMod.LOGGER.warn("SURVEY gaps plan: tunnel junctions {} (* laid by a highway){}", chamberCount, chambers);

        // ---- the towns and the roads between them
        int[] townOf = new int[pw * pw];
        java.util.Arrays.fill(townOf, -1);
        List<List<int[]>> towns = new ArrayList<>();
        for (int px = 0; px < pw; px++)
            for (int pz = 0; pz < pw; pz++) {
                if (townOf[px * pw + pz] >= 0 || !isTown(maps[px][pz]))
                    continue;
                List<int[]> members = new ArrayList<>();
                java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
                todo.add(new int[] { px, pz });
                townOf[px * pw + pz] = towns.size();
                while (!todo.isEmpty()) {
                    int[] p = todo.poll();
                    members.add(p);
                    for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        int qx = p[0] + d[0], qz = p[1] + d[1];
                        if (qx < 0 || qz < 0 || qx >= pw || qz >= pw || townOf[qx * pw + qz] >= 0 || !isTown(maps[qx][qz]))
                            continue;
                        townOf[qx * pw + qz] = towns.size();
                        todo.add(new int[] { qx, qz });
                    }
                }
                towns.add(members);
            }
        for (int pass = 0; pass < 2; pass++) {
            boolean with = pass == 1;
            int[] parent = new int[side * side];
            for (int i = 0; i < parent.length; i++)
                parent[i] = i;
            boolean[] on = new boolean[side * side];
            for (int i = 0; i < on.length; i++)
                on[i] = road[i] && (with || !laid[i]);
            for (int x = 0; x < side; x++)
                for (int z = 0; z < side; z++) {
                    int i = x * side + z;
                    if (!on[i])
                        continue;
                    if (x + 1 < side && on[i + side])
                        union(parent, i, i + side);
                    if (z + 1 < side && on[i + 1])
                        union(parent, i, i + 1);
                }
            // towns joined: two towns whose streets share a network
            int[] townParent = new int[towns.size()];
            for (int t = 0; t < townParent.length; t++)
                townParent[t] = t;
            Map<Integer, Integer> networkTown = new HashMap<>();
            for (int t = 0; t < towns.size(); t++)
                for (int[] p : towns.get(t))
                    for (int x = p[0] * w; x < p[0] * w + w; x++)
                        for (int z = p[1] * w; z < p[1] * w + w; z++) {
                            int i = x * side + z;
                            if (!on[i])
                                continue;
                            int root = find(parent, i);
                            Integer other = networkTown.putIfAbsent(root, t);
                            if (other != null)
                                union(townParent, other, t);
                        }
            Map<Integer, Integer> groups = new HashMap<>();
            for (int t = 0; t < towns.size(); t++)
                groups.merge(find(townParent, t), 1, Integer::sum);
            int alone = 0, biggest = 0;
            for (int size : groups.values()) {
                if (size == 1)
                    alone++;
                biggest = Math.max(biggest, size);
            }
            // each town of two districts or more with its two nearest towns
            int pairs = 0, joined = 0;
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (int t = 0; t < towns.size(); t++) {
                if (towns.get(t).size() < 2)
                    continue;
                double[] ct = centre(towns.get(t));
                int[] nearest = { -1, -1 };
                double[] dist = { Double.MAX_VALUE, Double.MAX_VALUE };
                for (int u = 0; u < towns.size(); u++) {
                    if (u == t)
                        continue;
                    double[] cu = centre(towns.get(u));
                    double d = Math.hypot(ct[0] - cu[0], ct[1] - cu[1]);
                    if (d < dist[0]) {
                        dist[1] = dist[0];
                        nearest[1] = nearest[0];
                        dist[0] = d;
                        nearest[0] = u;
                    } else if (d < dist[1]) {
                        dist[1] = d;
                        nearest[1] = u;
                    }
                }
                for (int u : nearest) {
                    if (u < 0 || !seen.add(Math.min(t, u) * 100_000L + Math.max(t, u)))
                        continue;
                    pairs++;
                    if (find(townParent, t) == find(townParent, u))
                        joined++;
                }
            }
            CityWorldMod.LOGGER.warn("SURVEY gaps towns {}: {} towns ({} of two districts or more); {} groups joined by road, the biggest {} towns, {} towns alone; each town of two districts or more with its two nearest: {} of {} pairs joined",
                    with ? "WITH the highways" : "WITHOUT them", towns.size(), towns.stream().filter(m -> m.size() >= 2).count(), groups.size(),
                    biggest, alone, joined, pairs);
        }
    }

    /** Where a railway of CityWorld's own land crosses a gap: the chunks, each in a hill, over water or on open ground. */
    private static String railways(CityWorldGenerator ctx, CountryHighways.Gap g) {
        if (ctx.countryRail == null)
            return "";
        StringBuilder out = new StringBuilder();
        for (int along = g.first(); along <= g.last(); along++) {
            int[] c = CountryHighways.chunkOf(g.northSouth(), g.index(), along);
            if (ctx.countryRail.pieceOn(!g.northSouth(), c[0], c[1]) == null)
                continue;
            out.append(' ').append(c[0]).append(',').append(c[1]).append(RoadLot.overWater(ctx, c[0], c[1]) ? "(water)"
                    : me.daddychurchill.CityWorld.Support.HeightInfo.getHeightsFast(ctx, c[0] << 4, c[1] << 4).getMaxHeight() > ctx.streetLevel + 9 ? "(hill)" : "(open)");
        }
        return out.length() == 0 ? "" : "; railway across at" + out;
    }

    /** The structure whose ground keeps a gap's highway out: the first such chunk and the starts the forecast has over it. */
    private static String whose(CityWorldChunkGenerator cw, CityWorldGenerator ctx, CountryHighways.Gap g) {
        for (int along = CountryHighways.alongOf(g.a() - 1); along <= CountryHighways.alongOf(g.b() + 1); along++) {
            int[] c = CountryHighways.chunkOf(g.northSouth(), g.index(), along);
            if (!ctx.isReservedFromRoads(c[0], c[1]))
                continue;
            StringBuilder names = new StringBuilder(" (chunk " + c[0] + "," + c[1]);
            var fc = cw.forecast();
            if (fc != null && fc.available())
                for (var start : fc.startsCovering(c[0], c[1], 1))
                    names.append(' ').append(fc.registries().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                            .getKey(start.getStructure()));
            return names.append(')').toString();
        }
        return " (none found now)";
    }

    private static double[] centre(List<int[]> members) {
        double x = 0, z = 0;
        for (int[] p : members) {
            x += p[0];
            z += p[1];
        }
        return new double[] { x / members.size(), z / members.size() };
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a), rb = find(parent, b);
        if (ra != rb)
            parent[ra] = rb;
    }

    /** A district of a neighbourhood or denser (the plan's own context). */
    private static boolean isTown(PlatMap map) {
        String d = Palettes.districtOf(map);
        return d != null && !d.equals("nature") && !d.equals("farm") && !d.equals("outland") && !d.equals("astral");
    }

    /** What a gap is mostly: sea (any open water on it), hill (any tunnel and no water), or open land. */
    static String kind(CountryHighways.Gap g) {
        return g.water() > 0 ? "sea" : g.hill() > 0 ? "hill" : "open";
    }

    /** A reason without its chunk, for the counts. */
    private static String reason(String why) {
        if (why == null)
            return "?";
        int at = why.indexOf(" at chunk ");
        return at < 0 ? why : why.substring(0, at);
    }

    private static void generate(ServerLevel level, CityWorldGenerator ctx, CountryHighways hw, String[] which) {
        boolean ns = which[0].equals("ns");
        int index = Integer.parseInt(which[1]), a = Integer.parseInt(which[2]), b = Integer.parseInt(which[3]);
        CountryHighways.Gap g = hw.gapFrom(ns, index, a);
        CityWorldMod.LOGGER.warn("SURVEY gaps gen: {} line {} from node {}: {}", ns ? "ns" : "we", index, a, g);
        int first = CountryHighways.alongOf(a - 1), last = CountryHighways.alongOf(b + 1);
        List<int[]> chunks = new ArrayList<>();
        for (int along = first; along <= last; along++) {
            int[] c = CountryHighways.chunkOf(ns, index, along);
            for (int s = -1; s <= 1; s++)
                chunks.add(ns ? new int[] { c[0] + s, c[1] } : new int[] { c[0], c[1] + s });
        }
        long began = System.nanoTime();
        int done = 0;
        for (int[] c : chunks) {
            level.getServer().submit(() -> level.getChunk(c[0], c[1], ChunkStatus.FULL, true)).join();
            if (++done % 60 == 0)
                CityWorldMod.LOGGER.warn("SURVEY gaps: {} of {} chunks generated", done, chunks.size());
        }
        level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
        // the plan along it, chunk by chunk, for reading back
        StringBuilder plan = new StringBuilder();
        for (int along = first; along <= last; along++) {
            int[] c = CountryHighways.chunkOf(ns, index, along);
            PlatLot lot = ctx.getPlatMap(c[0], c[1]).getMapLot(c[0], c[1]);
            plan.append(' ').append(c[0]).append(',').append(c[1]).append('=')
                    .append(lot instanceof RoadLot r ? (r.isTunnelOrOverWater(ctx) ? (RoadLot.overWater(ctx, c[0], c[1]) ? (r.isBridge(ctx, c[0], c[1]) ? "BRIDGE" : "DECK") : "TUNNEL") : "ROAD")
                            + (hw.laid.contains((long) c[0] << 32 ^ (c[1] & 0xFFFFFFFFL)) ? "*" : "")
                            : lot == null ? "none" : lot.getClass().getSimpleName());
        }
        int[] f = CountryHighways.chunkOf(ns, index, first), l = CountryHighways.chunkOf(ns, index, last);
        CityWorldMod.LOGGER.warn("SURVEY gaps gen plan (* laid by the highway):{}", plan);
        CityWorldMod.LOGGER.warn("SURVEY gaps gen: {} chunks {},{} to {},{} street level {} (road at y {}): {} chunks generated and saved in {} s",
                ns ? "north-south" : "west-east", f[0], f[1], l[0], l[1], ctx.streetLevel, ctx.streetLevel, chunks.size(),
                (System.nanoTime() - began) / 1_000_000_000L);
    }
}
