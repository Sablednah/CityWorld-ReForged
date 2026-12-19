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

        if (spec.startsWith("survey:country:plan")) {
            Map<String, Integer> tally = new TreeMap<>();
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
        }
    }
}
