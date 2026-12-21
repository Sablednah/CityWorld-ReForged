package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RailLot;
import me.daddychurchill.CityWorld.Support.HeightInfo;
import me.daddychurchill.CityWorld.Support.PlatMap;

/**
 * The probe of the railways of CityWorld's own land ({@link CountryRail}), {@code -Dcityworld.probe=survey:country}:
 * the districts {@code -Dcityworld.probe.cells} (default 20) each way from the origin (or
 * {@code -Dcityworld.probe.at=x,z}) as a map, a letter a district (by the land alone, nothing is planned): {@code #}
 * a town centre, {@code o} a town, {@code f} farmland, {@code ~} mostly water, {@code ^} hills; over it the lines
 * that are built ({@code =} west-east, {@code |} north-south, {@code +} both) and their stations ({@code S}; {@code s}
 * one no line reaches). Then every segment: where it runs, whether it is built (and why not), how much of it is
 * over water, under a hill and across a street's line.
 * <p>{@code survey:country:plan} also plans those districts and prints each line's lots as planned ({@code R} a
 * rail lot, {@code S} a station's, {@code X} a street crossed, {@code n} wild land, {@code ?} anything else), with
 * the count of each. {@code survey:country:gen:we:<line>:<from>:<to>} (or {@code ns:...}) generates a line whole from
 * its station in platmap {@code from} to the one in platmap {@code to} (a chunk either side of it and beyond each end)
 * and saves, for reading back from the region files.
 */
public final class CountrySurvey {

    private CountrySurvey() {
    }

    private record Listed(boolean northSouth, int line, CountryRail.Segment segment) {
    }

    public static void run(ServerLevel level, String spec) {
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY country: this dimension is not CityWorld's");
            return;
        }
        CityWorldGenerator ctx = cw.getContext(level);
        CountryRail rail = ctx.countryRail;
        if (rail == null) {
            CityWorldMod.LOGGER.warn("SURVEY country: no railways here (roads.kinds.railways.enabled, CityWorld's own land, a world with road kinds)");
            return;
        }
        int cells = Integer.getInteger("cityworld.probe.cells", 20), w = PlatMap.Width;
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int ox = Math.floorDiv(Integer.parseInt(at[0].trim()), w * 16), oz = Math.floorDiv(Integer.parseInt(at[1].trim()), w * 16);
        long started = System.nanoTime();
        // what a platmap pays the first time it asks about a line (far from here, where nothing has been asked)
        StringBuilder asking = new StringBuilder();
        for (int k = 0, found = 0; k < 400 && found < 5; k++) {
            int line = 3000 + k;
            if (!rail.lineAt(false, line))
                continue;
            long t = System.nanoTime();
            int pieces = 0;
            for (int x = 0; x < w; x++)
                if (rail.pieceOn(false, (5000 + 37 * found) * w + x, line * w + CountryRail.ROW_WE) != null)
                    pieces++;
            asking.append((System.nanoTime() - t) / 1_000_000L).append(" ms (").append(pieces).append(" chunks of line) ");
            found++;
        }
        long t0 = System.nanoTime();
        int odd = 0;
        for (int i = 0; i < 2000; i++)
            odd += ctx.getFarBlockY(900_000 + i * 37, 900_000 - i * 53) & 1;
        long t1 = System.nanoTime();
        for (int i = 0; i < 400; i++)
            odd += HeightInfo.getHeightsFaster(ctx, (60_000 + i * 3) << 4, (60_000 - i * 7) << 4).isSea() ? 1 : 0;
        long t2 = System.nanoTime();
        CityWorldMod.LOGGER.warn("SURVEY country: a height costs {} microseconds, a chunk's five heights with its river check {} ({})",
                (t1 - t0) / 2000 / 1000, (t2 - t1) / 400 / 1000, odd);
        CityWorldMod.LOGGER.warn("SURVEY country: a platmap's first asking of a line nothing has asked about: {}", asking);
        started = System.nanoTime();
        // the segments that begin in the square
        List<Listed> listed = new ArrayList<>();
        Map<String, Integer> refusals = new TreeMap<>();
        int built = 0, twin = 0, stationsBuilt = 0, stationsAlone = 0, towns = 0, townsServed = 0;
        long chunksBuilt = 0, water = 0, hill = 0, flat = 0, streets = 0;
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            for (int line = (ns ? ox : oz) - cells; line <= (ns ? ox : oz) + cells; line++) {
                if (!rail.lineAt(ns, line))
                    continue;
                for (int p = (ns ? oz : ox) - cells; p <= (ns ? oz : ox) + cells; p++) {
                    if (!rail.stationOf(ns, line, p))
                        continue;
                    CountryRail.Segment to = rail.segmentTo(ns, line, p), from = rail.segmentFrom(ns, line, p);
                    if (to != null && to.built() || from != null && from.built())
                        stationsBuilt++;
                    else
                        stationsAlone++;
                    if (from != null)
                        listed.add(new Listed(ns, line, from));
                }
            }
        }
        long plannedNs = System.nanoTime() - started;
        for (int n = 0; n < listed.size(); n++) {
            Listed l = listed.get(n);
            CountryRail.Segment s = l.segment();
            int first = s.from() * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE);
            int last = s.to() * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE) + CountryRail.STATION_CHUNKS - 1;
            int wet = 0, high = 0, level0 = 0, crossed = 0;
            for (int along = first; along <= last; along++) {
                int[] c = CountryRail.chunkOf(l.northSouth(), l.line(), along);
                HeightInfo h = HeightInfo.getHeightsFast(ctx, c[0] << 4, c[1] << 4);
                if (h.isSea())
                    wet++;
                else if (h.isBuildable())
                    level0++;
                else
                    high++;
                if (Math.floorMod(along, 5) == 2 && h.isBuildable())
                    crossed++;
            }
            int[] a = CountryRail.chunkOf(l.northSouth(), l.line(), first), b = CountryRail.chunkOf(l.northSouth(), l.line(), last);
            CityWorldMod.LOGGER.warn("SURVEY country segment {} {} line {} platmaps {}..{} chunks {},{} to {},{} ({} chunks: {} water, {} hill, "
                    + "{} flat, {} streets' lines on flat ground): {}", n, l.northSouth() ? "north-south" : "west-east", l.line(),
                    s.from(), s.to(), a[0], a[1], b[0], b[1], last - first + 1, wet, high, level0, crossed,
                    s.built() ? (s.twin() ? "built, two tracks" : "built, one track") : "NOT built: " + s.why());
            if (s.built()) {
                built++;
                if (s.twin())
                    twin++;
                chunksBuilt += last - first + 1;
                water += wet;
                hill += high;
                flat += level0;
                streets += crossed;
            } else
                refusals.merge(s.why().replaceAll(" at chunk .*| wider than .*", ""), 1, Integer::sum);
        }
        // the map
        for (int pz = oz - cells; pz <= oz + cells; pz++) {
            StringBuilder row = new StringBuilder();
            for (int px = ox - cells; px <= ox + cells; px++) {
                boolean town = rail.town(px, pz);
                float nature = rail.nature(px, pz);
                boolean we = rail.pieceOn(false, px * w + 5, pz * w + CountryRail.ROW_WE) != null
                        || rail.pieceOn(false, px * w + CountryRail.STATION_WE, pz * w + CountryRail.ROW_WE) != null;
                boolean ns = rail.pieceOn(true, px * w + CountryRail.COL_NS, pz * w + 5) != null
                        || rail.pieceOn(true, px * w + CountryRail.COL_NS, pz * w + CountryRail.STATION_NS) != null;
                boolean planned = rail.stationOf(false, pz, px) || rail.stationOf(true, px, pz);
                boolean station = rail.stationOf(false, pz, px) && rail.pieceOn(false, px * w + CountryRail.STATION_WE, pz * w + CountryRail.ROW_WE) != null
                        || rail.stationOf(true, px, pz) && rail.pieceOn(true, px * w + CountryRail.COL_NS, pz * w + CountryRail.STATION_NS) != null;
                if (town) {
                    towns++;
                    if (we || ns)
                        townsServed++;
                }
                char land;
                if (town)
                    land = nature < 0.25f ? '#' : 'o';
                else if (nature < 0.75f)
                    land = 'f';
                else {
                    int wet = 0;
                    for (int x = 0; x < w; x += 3)
                        for (int z = 0; z < w; z += 3)
                            if (HeightInfo.getHeightsFaster(ctx, (px * w + x) << 4, (pz * w + z) << 4).isSea())
                                wet++;
                    land = wet >= 8 ? '~' : '^';
                }
                row.append(station ? 'S' : planned ? 's' : we && ns ? '+' : we ? '=' : ns ? '|' : land);
            }
            CityWorldMod.LOGGER.warn("SURVEY country map {} {}", String.format("%5d", pz * w), row);
        }
        CityWorldMod.LOGGER.warn("SURVEY country: {} platmaps each way of {},{}; lines every {} (stations every {}, longest run {}, longest "
                + "viaduct {}, double track from {}); {} segments, {} built ({} of two tracks), not built {}; stations {} on a line, "
                + "{} planned with no line; town districts {} of which a line passes through {}; built track {} chunks: {} over water, "
                + "{} under hills, {} on flat ground with {} streets' lines crossed; {} ms", cells, ox, oz, rail.settings().every(),
                rail.settings().stationEvery(), rail.settings().longestRun(), rail.settings().longestViaduct(),
                rail.settings().doubleTrack(), listed.size(), built, twin, refusals, stationsBuilt, stationsAlone, towns, townsServed,
                chunksBuilt, water, hill, flat, streets, (System.nanoTime() - started) / 1_000_000L);
        CityWorldMod.LOGGER.warn("SURVEY country: of that, the lines, stations and segments took {} ms", plannedNs / 1_000_000L);
        {
            // how the built track stands: on its viaduct through the built-up districts, on the ground elsewhere
            int up = rail.viaductRise();
            long raised = 0, ramps = 0, under = 0, onLevel = 0, stationsUp = 0, stationsDown = 0, townsOn = 0, townsUp = 0;
            java.util.Map<CountryRail.Meeting, Integer> meetings = new java.util.TreeMap<>();
            StringBuilder levels = new StringBuilder(), bridges = new StringBuilder();
            int listedLevels = 0, listedBridges = 0;
            for (Listed l : listed) {
                if (!l.segment().built())
                    continue;
                int from = l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE;
                int first = l.segment().from() * w + from, last = l.segment().to() * w + from - 1;
                for (int p = l.segment().from(); p < l.segment().to(); p++)
                    if (rail.builtUp(l.northSouth(), l.line(), p)) {
                        townsOn++;
                        if (rail.raised(l.northSouth(), l.line(), p))
                            townsUp++;
                    }
                for (int along = first; along <= last; along++) {
                    int b0 = rail.base(l.northSouth(), l.line(), along * 16), b1 = rail.base(l.northSouth(), l.line(), along * 16 + 15);
                    if (b0 != b1)
                        ramps++;
                    else if (b0 == up)
                        raised++;
                    if (Math.floorMod(along, 5) == 2) {
                        int[] c = CountryRail.chunkOf(l.northSouth(), l.line(), along);
                        if (ctx.getFarBlockY(c[0] * 16 + 8, c[1] * 16 + 8) == ctx.structureLevel) {
                            if (b0 == up)
                                under++;
                            else {
                                onLevel++;
                                if (listedLevels++ < 12)
                                    levels.append(l.northSouth() ? " ns " : " we ").append(l.line()).append(" chunk ").append(c[0]).append(',').append(c[1]);
                            }
                        }
                    }
                    if (along == first) {
                        if (b0 == up)
                            stationsUp++;
                        else
                            stationsDown++;
                    }
                    if (l.northSouth() && Math.floorMod(along, w) == CountryRail.ROW_WE) {
                        CountryRail.Meeting met = rail.meeting(l.line(), Math.floorDiv(along, w));
                        meetings.merge(met, 1, Integer::sum);
                        if ((met == CountryRail.Meeting.OVER || met == CountryRail.Meeting.UNDER) && listedBridges++ < 12) {
                            int[] c = CountryRail.chunkOf(true, l.line(), along);
                            bridges.append(' ').append(met).append(" ns ").append(l.line()).append(" chunk ").append(c[0]).append(',').append(c[1]);
                        }
                    }
                }
            }
            CityWorldMod.LOGGER.warn("SURVEY country heights: viaduct {} over the streets, gap {}; {} chunks of track on a viaduct, {} ramps; "
                    + "street lines on flat ground passed under the viaduct {}, crossed on the level {}; stations (first of each "
                    + "built segment) on the viaduct {}, on the ground {}; where a north-south line meets a west-east one {}",
                    up, rail.settings().arches().gap(), raised, ramps, under, onLevel, stationsUp, stationsDown, meetings);
            CityWorldMod.LOGGER.warn("SURVEY country heights: built-up districts along the built lines {}, of which on the viaduct {} "
                    + "(the setting's share {})", townsOn, townsUp, rail.settings().arches().share());
            CityWorldMod.LOGGER.warn("SURVEY country heights: level crossings at{}; one line bridging the other at{}", levels, bridges);
        }

        if (spec.startsWith("survey:country:plan")) {
            Map<String, Integer> tally = new TreeMap<>();
            StringBuilder onLevel = new StringBuilder();
            int crossings = 0;
            for (int n = 0; n < listed.size(); n++) {
                Listed l = listed.get(n);
                if (!l.segment().built())
                    continue;
                int first = l.segment().from() * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE);
                int last = l.segment().to() * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE) + CountryRail.STATION_CHUNKS - 1;
                StringBuilder row = new StringBuilder();
                for (int along = first; along <= last; along++) {
                    int[] c = CountryRail.chunkOf(l.northSouth(), l.line(), along);
                    PlatLot lot = ctx.getPlatMap(c[0], c[1]).getMapLot(c[0], c[1]);
                    CountryRail.Piece piece = rail.pieceOn(l.northSouth(), c[0], c[1]);
                    char ch = lot instanceof RailLot ? (piece != null && piece.station() ? 'S' : 'R')
                            : lot != null && (lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.ROUNDABOUT) ? 'X'
                            : lot != null && lot.style == PlatLot.LotStyle.NATURE ? 'n' : '?';
                    if (ch == 'X' && Math.floorMod(along, 5) != 2)
                        ch = 'x'; // a street where the grid has none: something paved the line's own strip
                    if (ch == 'X') {
                        boolean up = rail.base(l.northSouth(), l.line(), along * 16) > 0;
                        tally.merge(up ? "X under the viaduct" : "X on the level", 1, Integer::sum);
                        if (!up && crossings++ < 16)
                            onLevel.append(l.northSouth() ? " ns " : " we ").append(l.line()).append(" chunk ").append(c[0]).append(',').append(c[1]);
                    }
                    if (piece == null)
                        ch = '!'; // a chunk of a built segment that answers as no piece
                    row.append(ch);
                    tally.merge(String.valueOf(ch), 1, Integer::sum);
                    if (ch == '?' || ch == 'x')
                        tally.merge(ch + " " + (lot == null ? "nothing" : lot.getClass().getSimpleName()), 1, Integer::sum);
                }
                CityWorldMod.LOGGER.warn("SURVEY country plan {} {}", n, row);
            }
            CityWorldMod.LOGGER.warn("SURVEY country plan: lots along the built segments {} (R rail lot, S station, X street crossed, n wild land)",
                    tally);
            CityWorldMod.LOGGER.warn("SURVEY country plan: streets crossed on the level at{}", onLevel);
            // the stations: the kind each is dealt, whether its lot beside the line was taken, and the district's subway
            Map<String, Integer> stations = new TreeMap<>();
            java.util.Set<Long> seen = new java.util.HashSet<>();
            StringBuilder withSubway = new StringBuilder();
            java.util.List<int[]> joinedAt = new java.util.ArrayList<>();
            int listedSubway = 0;
            for (Listed l : listed) {
                if (!l.segment().built())
                    continue;
                for (int p : new int[] { l.segment().from(), l.segment().to() }) {
                    if (!seen.add(CountryRail.stationKey(l.northSouth(), l.line(), p)))
                        continue;
                    int[] c = CountryRail.chunkOf(l.northSouth(), l.line(), p * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE));
                    me.daddychurchill.CityWorld.Support.PlatMap platmap = ctx.getPlatMap(c[0], c[1]);
                    CityWorldGenerator.Dealt zone = CityWorldGenerator.enterZone(ctx.kindAt(platmap.originX, platmap.originZ));
                    StationDrawing.Plan plan;
                    try {
                        plan = CountryRailDrawing.stationPlan(rail, ctx, l.northSouth(), l.line(), p);
                    } finally {
                        CityWorldGenerator.exitZone(zone);
                    }
                    stations.merge(plan == null ? "no kind (plain platform)" : plan.kindId() + (plan.hasBuilding() ? " with its building"
                            : plan.hasShelter() ? " with a shelter" : " platforms only"), 1, Integer::sum);
                    stations.merge(rail.base(l.northSouth(), l.line(), (p * w + (l.northSouth() ? CountryRail.STATION_NS : CountryRail.STATION_WE)) * 16) > 0
                            ? "on the viaduct" : "on the ground", 1, Integer::sum);
                    if (plan != null && !plan.hasBuilding()) {
                        // why not: what the plan holds in the station's two chunks and the two beside
                        StringBuilder why = new StringBuilder("no building: lots");
                        for (int i = 0; i < 2; i++) {
                            int lx = c[0] - platmap.originX + (l.northSouth() ? 0 : i), lz = c[1] - platmap.originZ + (l.northSouth() ? i : 0);
                            PlatLot on = platmap.getLot(lx, lz), beside = platmap.getLot(l.northSouth() ? lx - 1 : lx, l.northSouth() ? lz : lz - 1);
                            why.append(' ').append(on == null ? "none" : on.getClass().getSimpleName()).append('/')
                                    .append(beside == null ? "none" : beside.getClass().getSimpleName());
                        }
                        stations.merge(why.toString(), 1, Integer::sum);
                    }
                    if (CountryRail.joined(platmap, l.northSouth())) {
                        stations.merge("joined to the subway" + (plan != null && plan.hasBuilding() ? ", with its building" : ", the hall at the stairs"),
                                1, Integer::sum);
                        boolean one = plan != null && rail.oneBuilding(l.northSouth(), l.line(), p);
                        if (one)
                            stations.merge("joined, one building: " + (plan.wing() ? "the station's building against the hall, a doorway between"
                                    : "the hall in the station's materials (no building beside it)"), 1, Integer::sum);
                        joinedAt.add(new int[] { platmap.originX, platmap.originZ, c[0], c[1], l.northSouth() ? 1 : 0, l.line(),
                                one ? plan.wing() ? 2 : 1 : 0 });
                    }
                    if (CountryRailDrawing.subwayAt(platmap)) {
                        int sx = platmap.originX + platmap.subwayStation[0], sz = platmap.originZ + platmap.subwayStation[1];
                        // how far the subway's hall is from the station's forecourt lots, in chunks
                        int d = CountryRailDrawing.subwayDistance(platmap, l.northSouth(), c[0] - platmap.originX, c[1] - platmap.originZ);
                        stations.merge("subway in the district: " + (d <= 1 ? "beside the station" : d <= CountryRailDrawing.SUBWAY_NEAR
                                ? "2 to 3 chunks away" : "4 or more chunks away"), 1, Integer::sum);
                        if (listedSubway++ < 10)
                            withSubway.append(l.northSouth() ? " ns " : " we ").append(l.line()).append(" station chunk ").append(c[0]).append(',')
                                    .append(c[1]).append(" subway ").append(sx).append(',').append(sz).append(" (").append(d).append(')');
                    } else
                        stations.merge("subway in the district: none", 1, Integer::sum);
                }
            }
            CityWorldMod.LOGGER.warn("SURVEY country plan: stations {}; with a subway:{}", stations, withSubway);
            // the subway round every joined station: each open side of a piece answered by the chunk it faces (the
            // self-test's own rule), over the station's district and one chunk of every district beside it
            int pieces = 0, mismatches = 0;
            StringBuilder joins = new StringBuilder(), wrong = new StringBuilder();
            for (int[] j : joinedAt) {
                joins.append(j[6] == 2 ? " ONE BUILDING (doorway)" : j[6] == 1 ? " ONE BUILDING (the hall)" : "");
                joins.append(j[4] == 1 ? " ns " : " we ").append(j[5]).append(" station chunk ").append(j[2]).append(',').append(j[3])
                        .append(" subway ").append(j[0] + CountryRail.joinCell(j[4] == 1)[0]).append(',').append(j[1] + CountryRail.joinCell(j[4] == 1)[1]);
                // (and the subway stations of the four districts beside it, which its tunnels run to: W E N S)
                joins.append(" [next");
                for (int[] d : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) {
                    int[] next = me.daddychurchill.CityWorld.Support.Subway.stationNear(ctx, j[0] + d[0] * w, j[1] + d[1] * w);
                    joins.append(' ').append(next == null ? "none" : next[0] + "," + next[1]);
                }
                joins.append(']');
                for (int cx = j[0] - 1; cx <= j[0] + w; cx++)
                    for (int cz = j[1] - 1; cz <= j[1] + w; cz++) {
                        var piece = me.daddychurchill.CityWorld.Support.Subway.at(ctx, cx, cz);
                        if (!piece.any())
                            continue;
                        pieces++;
                        for (int lvl = 0; lvl < 3; lvl++) {
                            int mask = lvl == 0 ? piece.ewMask() : lvl == 1 ? piece.nsMask() : piece.rampMask();
                            for (int[] d : new int[][] { { 1, 0, -1 }, { 2, 0, 1 }, { 4, 1, 0 }, { 8, -1, 0 } }) {
                                if ((mask & d[0]) == 0)
                                    continue;
                                var other = me.daddychurchill.CityWorld.Support.Subway.at(ctx, cx + d[1], cz + d[2]);
                                int otherMask = (lvl == 0 ? other.ewMask() : lvl == 1 ? other.nsMask() : other.ewMask() | other.nsMask())
                                        | other.rampMask();
                                int opposite = d[0] == 1 ? 2 : d[0] == 2 ? 1 : d[0] == 4 ? 8 : 4;
                                if ((otherMask & opposite) == 0 && mismatches++ < 6)
                                    wrong.append(' ').append(cx).append(',').append(cz).append(" level ").append(lvl).append(" mask ").append(mask);
                            }
                        }
                    }
            }
            CityWorldMod.LOGGER.warn("SURVEY country plan: joined to the subway {}:{}; subway pieces round them {}, open sides not answered {}{}",
                    joinedAt.size(), joins, pieces, mismatches, wrong);
        }

        if (spec.startsWith("survey:country:gen:")) {
            // "we:<line>:<from>:<to>" (or "ns:..."): the line from its station in platmap <from> to the one in <to>
            String[] which = spec.substring("survey:country:gen:".length()).trim().split(":");
            boolean ns = which[0].equals("ns");
            int line = Integer.parseInt(which[1]), from = Integer.parseInt(which[2]), to = Integer.parseInt(which[3]);
            int first = from * w + (ns ? CountryRail.STATION_NS : CountryRail.STATION_WE) - 1;
            int last = to * w + (ns ? CountryRail.STATION_NS : CountryRail.STATION_WE) + CountryRail.STATION_CHUNKS;
            List<int[]> chunks = new ArrayList<>();
            int pieces = 0;
            for (int along = first; along <= last; along++) {
                int[] c = CountryRail.chunkOf(ns, line, along);
                if (rail.pieceOn(ns, c[0], c[1]) != null)
                    pieces++;
                for (int side = -1; side <= 1; side++)
                    chunks.add(ns ? new int[] { c[0] + side, c[1] } : new int[] { c[0], c[1] + side });
            }
            {
                StringBuilder heights = new StringBuilder(), ramps = new StringBuilder(), meets = new StringBuilder();
                for (int p = from; p <= to; p++)
                    heights.append(rail.raised(ns, line, p) ? (rail.builtUp(ns, line, p) ? 'U' : 'u') : rail.builtUp(ns, line, p) ? 'g' : '-');
                for (int along = first; along <= last; along++) {
                    int b0 = rail.base(ns, line, along * 16), b1 = rail.base(ns, line, along * 16 + 15);
                    if (b0 != b1)
                        ramps.append(along).append(b1 > b0 ? " up, " : " down, ");
                    if (ns && Math.floorMod(along, w) == CountryRail.ROW_WE)
                        meets.append(along).append(' ').append(rail.meeting(line, Math.floorDiv(along, w))).append(", ");
                    if (!ns && Math.floorMod(along, w) == CountryRail.COL_NS)
                        meets.append(along).append(' ').append(rail.meeting(Math.floorDiv(along, w), line)).append(", ");
                }
                CityWorldMod.LOGGER.warn("SURVEY country gen heights: platmaps {}..{} {} (U built-up, u kept up between, - on the ground); "
                        + "ramps in chunks along the line: {}; the other lines met: {}", from, to, heights, ramps, meets);
            }
            long began = System.nanoTime();
            int done = 0;
            for (int[] c : chunks) {
                level.getServer().submit(() -> level.getChunk(c[0], c[1], ChunkStatus.FULL, true)).join();
                if (++done % 60 == 0)
                    CityWorldMod.LOGGER.warn("SURVEY country: {} of {} chunks generated", done, chunks.size());
            }
            level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
            int[] a = CountryRail.chunkOf(ns, line, first + 1), b = CountryRail.chunkOf(ns, line, last - 1);
            CityWorldMod.LOGGER.warn("SURVEY country gen: {} line {} chunks {},{} to {},{} ({} of {} hold a piece of it) bed y {} "
                    + "first track at {} {}: {} chunks generated and saved in {} s", ns ? "north-south" : "west-east", line, a[0], a[1],
                    b[0], b[1], pieces, last - first + 1, ctx.streetLevel, ns ? "x" : "z",
                    (ns ? a[0] : a[1]) * 16 + CountryRailDrawing.TRACK, chunks.size(), (System.nanoTime() - began) / 1_000_000_000L);
            kits(level, ctx, rail, ns, line, from, to);
        }
    }

    /**
     * After a line is generated: each of its tracks (one a segment's track, {@link CountryTrack}) as a train mod's kit
     * lays it, once the server has had the ticks to hand it to its mod; and every track's blocks for a readback of the
     * saved region ({@code country-cells.txt}: x, bed, z per block of each track; {@code country-track.txt}: what the
     * kits planned, a track at a time by its number in the list).
     */
    private static void kits(ServerLevel level, CityWorldGenerator ctx, CountryRail rail, boolean ns, int line, int from, int to) {
        java.nio.file.Path file = java.nio.file.Path.of("country-track.txt"), cellsFile = java.nio.file.Path.of("country-cells.txt");
        try {
            java.nio.file.Files.deleteIfExists(file);
            StringBuilder cells = new StringBuilder();
            List<me.daddychurchill.CityWorld.integration.StraightTrack> tracks = CountryTrack.along(rail, ctx, ns, line, from, to);
            for (int k = 0; k < tracks.size(); k++) {
                var track = tracks.get(k);
                for (int w = track.from(); w <= track.to(); w++)
                    cells.append(track.x(w)).append(' ').append(track.railAt(w) - 1).append(' ').append(track.z(w))
                            .append(' ').append(ns ? "north_south" : "east_west").append(" 0 T").append(k).append('\n');
                var kit = me.daddychurchill.CityWorld.integration.TrackKits.begunStraight(track);
                String head = String.format("track %d %s: blocks %d..%d along at %s %d, %d platforms, buffers %s/%s", k, track.key(),
                        track.from(), track.to(), ns ? "x" : "z", track.across(), track.platforms().size(), track.bufferLow(),
                        track.bufferHigh());
                if (kit == null) {
                    CityWorldMod.LOGGER.warn("SURVEY country kit {}: rails", head);
                    continue;
                }
                List<String> said = List.of();
                for (int waited = 0; waited < 120; waited++) {
                    Thread.sleep(1000);
                    said = level.getServer().submit(() -> kit.surveyStraight(level, ctx, track, null, 0)).join();
                    if (said.stream().noneMatch(x -> x.contains("still in hand")))
                        break;
                }
                final int index = k;
                said = level.getServer().submit(() -> kit.surveyStraight(level, ctx, track, file, index)).join();
                CityWorldMod.LOGGER.warn("SURVEY country kit {}: {}", head, kit.id());
                for (String x : said)
                    CityWorldMod.LOGGER.warn("SURVEY country kit {} {}", k, x);
            }
            java.nio.file.Files.writeString(cellsFile, cells);
            level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
        } catch (Exception e) {
            CityWorldMod.LOGGER.warn("SURVEY country kit: could not survey the line's tracks: {}", e.toString());
        }
    }
}
