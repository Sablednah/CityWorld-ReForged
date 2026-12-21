package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import me.daddychurchill.CityWorld.CityWorldMod;

/**
 * The railways' probe, {@code -Dcityworld.probe=survey:rails} (the cells around the origin, or
 * {@code -Dcityworld.probe.at}; {@code -Dcityworld.probe.cells}, default 2 each way): every line planned and not drawn,
 * its length, how much is on the ground (in a cut, on a bank, at grade), on a viaduct and in a bore, its steepest
 * grade, its crossings of highways by the way each was made ({@link Crossings}) and the rail cells that do not join both neighbours (must be 0).
 * <p>{@code survey:rails:gen:<n>} then generates every chunk line n passes through (and a ring round them), saves, writes
 * the planned cells to {@code rail-cells.txt} and the chunks to {@code rail-chunks.txt} in the server folder, and walks
 * the rails as generated from one buffer to the other. {@code survey:rails:chunks} generates the chunks a file lists
 * ({@code -Dcityworld.probe.chunkfile}) and saves: the control, with the railways off.
 */
public final class RailwaySurvey {

    private RailwaySurvey() {
    }

    public static void run(ServerLevel level, String spec) throws Exception {
        if (spec.startsWith("survey:rails:chunks")) {
            List<long[]> chunks = new ArrayList<>();
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(System.getProperty("cityworld.probe.chunkfile")))) {
                String[] xz = line.trim().split("\\s+");
                if (xz.length == 2)
                    chunks.add(new long[] { Long.parseLong(xz[0]), Long.parseLong(xz[1]) });
            }
            generate(level, chunks);
            report(level);
            // the footpath of each station whose line reaches these chunks: every column with its planned height
            if (level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made && made.railways() != null) {
                java.util.Set<Railways.Link> lines = new java.util.LinkedHashSet<>();
                for (long[] c : chunks)
                    lines.addAll(made.railways().plannedTouching((int) c[0] * 16, (int) c[1] * 16, (int) c[0] * 16 + 15,
                            (int) c[1] * 16 + 15));
                for (Railways.Link link : lines)
                    for (int end = 0; end < 2; end++)
                        CityWorldMod.LOGGER.warn("SURVEY rails path {},{} to {},{} end {}: {}", link.a().centreX(),
                                link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end,
                                RailwayDrawing.pathForSurvey(made.getContext(level), made.railways(), link, end));
                // and each station as it is laid out (StationKinds): its kind, what was built, where its door is
                for (Railways.Link link : lines)
                    for (int end = 0; end < 2; end++) {
                        StationDrawing.Plan plan = StationDrawing.planFor(made.getContext(level), made.railways(), link, end);
                        CityWorldMod.LOGGER.warn("SURVEY rails station {},{} to {},{} end {}: {}", link.a().centreX(),
                                link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end,
                                plan == null ? "the plain platform" : plan.describe());
                        // survey:rails:chunks:stations: and every block of it, to hold against the saved world
                        if (plan != null && spec.endsWith(":stations")) {
                            List<String> listing = plan.listing();
                            for (int at = 0; at < listing.size(); at += 80)
                                CityWorldMod.LOGGER.warn("SURVEY rails station {},{} to {},{} end {} blocks: {}", link.a().centreX(),
                                        link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end,
                                        String.join(" ", listing.subList(at, Math.min(listing.size(), at + 80))));
                        }
                    }
            }
            return;
        }
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw) || cw.railways() == null)
            throw new IllegalStateException("no railways: vanilla land, highways on, cities.railways.enabled");
        Railways rails = cw.railways();
        int cells = Integer.getInteger("cityworld.probe.cells", 2);
        int cx = 0, cz = 0;
        String at = System.getProperty("cityworld.probe.at");
        if (at != null) {
            String[] xz = at.split(",");
            cx = Math.floorDiv(Integer.parseInt(xz[0].trim()), cw.citySites().cell());
            cz = Math.floorDiv(Integer.parseInt(xz[1].trim()), cw.citySites().cell());
        }
        long started = System.nanoTime();
        List<String> refusals = new ArrayList<>();
        List<Railways.Link> links = rails.linksOfCells(cx - cells, cz - cells, cx + cells - 1, cz + cells - 1, refusals);
        int totalBreaks = 0;
        for (int li = 0; li < links.size(); li++) {
            Railways.Link link = links.get(li);
            var st = link.stats();
            int n = link.cells();
            int cut = 0, bank = 0, grade = 0, viaduct = 0, bore = 0, levelCells = 0, powered = 0;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int i = 0; i < n; i++) {
                lo = Math.min(lo, link.bed()[i]);
                hi = Math.max(hi, link.bed()[i]);
                if (link.powered()[i])
                    powered++;
                switch (link.kind()[i]) {
                    case VIADUCT -> viaduct++;
                    case BORE -> bore++;
                    case LEVEL -> levelCells++;
                    default -> {
                        double g = st.ground()[i] - link.bed()[i];
                        if (g > 1)
                            cut++;
                        else if (g < -1)
                            bank++;
                        else
                            grade++;
                    }
                }
            }
            int breaks = Railways.breaks(link);
            totalBreaks += breaks;
            String steepest = st.minClimbSpacing() < 0 ? "level" : String.format("1 in %.1f", st.minClimbSpacing());
            StringBuilder profile = new StringBuilder();
            for (int i = 0; i < n; i += 64)
                profile.append(link.bed()[i]).append(switch (link.kind()[i]) {
                    case VIADUCT -> "v ";
                    case BORE -> "t ";
                    case LEVEL -> "x ";
                    default -> " ";
                });
            CityWorldMod.LOGGER.warn("SURVEY rail {}: ({},{}) y{} -> ({},{}) y{}; {} ({}, {} districts); {} cells, {} blocks of track; bed y{}..{}; "
                    + "ground {}% (cut {}%, bank {}%, at grade {}%), viaduct {}%, bore {}%; steepest {} ({} climbs); "
                    + "powered {}; highway crossings {} (over {}, under a bridge {}, level {} on {} cells, tube {}; blocking the "
                    + "road {}); cells on a city's ground {}; station B moved {}; ends off level {}; rail cells not joining "
                    + "both neighbours {}; route {} of those tried; planned in {} ms; station A /tp {} {} {}; station B /tp {} {} {}",
                    li, link.a().centreX(), link.a().centreZ(), link.a().level(), link.b().centreX(), link.b().centreZ(),
                    link.b().level(), link.twin() ? "two tracks" : "one track", link.a().districts(), link.b().districts(),
                    n, Math.round(st.length()), lo, hi, (cut + bank + grade) * 100 / n, cut * 100 / n,
                    bank * 100 / n, grade * 100 / n, viaduct * 100 / n, bore * 100 / n, steepest, st.climbs(), powered,
                    st.crossings(), st.over(), st.under(), st.level(), levelCells, st.clear(), st.blocking(), st.cityCells(),
                    st.moved(), st.endMismatch(), breaks, st.tried(), st.planMs(), link.x()[2], link.bed()[2] + 2, link.z()[2], link.x()[n - 3], link.bed()[n - 3] + 2,
                    link.z()[n - 3]);
            CityWorldMod.LOGGER.warn("SURVEY rail {} profile (every 64 cells): {}", li, profile);
            {
                StationKinds.Station ka = StationDrawing.kindOf(cw.getContext(level), rails, link, 0);
                StationKinds.Station kb = StationDrawing.kindOf(cw.getContext(level), rails, link, 1);
                CityWorldMod.LOGGER.warn("SURVEY rail {} stations: A {} ({} districts), B {} ({} districts)", li,
                        ka == null ? "the plain platform" : ka.id(), link.a().districts(),
                        kb == null ? "the plain platform" : kb.id(), link.b().districts());
            }
            if (!st.detail().isEmpty())
                CityWorldMod.LOGGER.warn("SURVEY rail {} crossings: {}", li, st.detail());
            // where its two stations are (the first and the last cell): somewhere to go and look
            CityWorldMod.LOGGER.warn("SURVEY rail {} stations: {} {} {} and {} {} {}", li, link.x()[0], link.bed()[0] + 1,
                    link.z()[0], link.x()[link.cells() - 1], link.bed()[link.cells() - 1] + 1, link.z()[link.cells() - 1]);
            // a train mod's own layout of the line (integration/TrackKit), checked whether the mod is here or not
            for (var kit : me.daddychurchill.CityWorld.integration.TrackKits.kits()) {
                String wrong = kit.check(link);
                CityWorldMod.LOGGER.warn("SURVEY rail {} as {} track: {}", li, kit.id(), wrong == null ? "sound" : "WRONG: " + wrong);
            }
        }
        // where two lines meet (a cell of one within two blocks of a cell of another): the table refuses it
        // (Crossings.Meets.RAILWAY), but a line is planned alone, so this is where it would be seen
        java.util.Map<Long, Integer> owner = new java.util.HashMap<>();
        java.util.Set<String> meets = new java.util.TreeSet<>();
        for (int li = 0; li < links.size(); li++) {
            Railways.Link link = links.get(li);
            for (int i = 0; i < link.cells(); i++)
                for (int ox = -2; ox <= 2; ox++)
                    for (int oz = -2; oz <= 2; oz++) {
                        Integer other = owner.putIfAbsent(BlockPos.asLong(link.x()[i] + ox, 0, link.z()[i] + oz), li);
                        String pair = other == null ? null : Math.min(other, li) + "&" + Math.max(other, li) + " ";
                        if (other != null && other != li && meets.stream().noneMatch(m -> m.startsWith(pair)))
                            meets.add(pair + "at (" + link.x()[i] + "," + link.z()[i] + ") cell " + i + " of "
                                    + link.cells());
                    }
        }
        CityWorldMod.LOGGER.warn("SURVEY rails: lines within two blocks of another line: {} pairs {} (the table: {})",
                meets.size(), meets, Crossings.ways(Crossings.Meets.RAILWAY, true).isEmpty() ? "refused" : "allowed");
        nearPairs(links, rails.rules().clearance());
        // the crossings by what was met and how it was crossed
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        for (Railways.Link link : links)
            for (Crossings.Crossing c : link.stats().made().list())
                kinds.merge(c.way() + " " + c.meets(), 1, Integer::sum);
        CityWorldMod.LOGGER.warn("SURVEY rails: crossings by kind {}", kinds);
        List<String> tooClose = Railways.tooClose(links, rails.apart(), rails.rules().clearance());
        CityWorldMod.LOGGER.warn("SURVEY rails: lines nearer than {} blocks to another without crossing it, or crossing "
                + "it with less than {} clear: {} pairs {}", rails.apart(), rails.rules().clearance(), tooClose.size(), tooClose);
        int[] totals = new int[6];
        for (Railways.Link link : links) {
            var st = link.stats();
            totals[0] += st.crossings();
            totals[1] += st.over();
            totals[2] += st.under();
            totals[3] += st.level();
            totals[4] += st.clear();
            totals[5] += st.blocking();
        }
        CityWorldMod.LOGGER.warn("SURVEY rails: crossings {}: over {}, under a bridge {}, level {}, tube {}; blocking the road {}",
                totals[0], totals[1], totals[2], totals[3], totals[4], totals[5]);
        int notPlanned = 0;
        for (String r : refusals)
            if (r.startsWith("PASSED OVER"))
                CityWorldMod.LOGGER.warn("SURVEY rail routes {}", r);
            else {
                notPlanned++;
                CityWorldMod.LOGGER.warn("SURVEY rail not planned: {}", r);
            }
        CityWorldMod.LOGGER.warn("SURVEY rails: {} links, {} not planned, {} breaks in all; {} ms", links.size(), notPlanned,
                totalBreaks, (System.nanoTime() - started) / 1_000_000);

        if (spec.startsWith("survey:rails:stations")) {
            // survey:rails:stations: every station of these lines as it would be laid out (its footpath is planned
            // for it, which reads its city's plan: slower than the survey alone)
            java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
            for (int li = 0; li < links.size(); li++)
                for (int end = 0; end < 2; end++) {
                    Railways.Link link = links.get(li);
                    long t0 = System.nanoTime();
                    StationDrawing.Plan plan = StationDrawing.planFor(cw.getContext(level), rails, link, end);
                    int c = end == 0 ? 2 : link.cells() - 3;
                    String what = plan == null ? "the plain platform" : plan.describe();
                    tally.merge(plan == null ? "the plain platform"
                            : plan.kindId() + (plan.hasBuilding() ? " with its building" : plan.hasShelter() ? " with its shelter"
                                    : " with neither"), 1, Integer::sum);
                    CityWorldMod.LOGGER.warn("SURVEY rail {} station {} ({},{} to {},{}) /tp {} {} {}: {}; laid out in {} ms", li,
                            end == 0 ? "A" : "B", link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(),
                            link.x()[c], link.bed()[c] + 2, link.z()[c], what, (System.nanoTime() - t0) / 1_000_000);
                }
            CityWorldMod.LOGGER.warn("SURVEY rails stations: {}", tally);
        }
        if (spec.startsWith("survey:rails:gen:")) {
            // survey:rails:gen:<n>[:<from>:<to>]: line n, or only its cells from..to
            // or survey:rails:gen:near:<x>:<z>[:<cells>]: the line with a rail nearest that block, so many cells each way
            String[] parts = spec.substring("survey:rails:gen:".length()).trim().split(":");
            int which, from, to;
            if (parts[0].equals("near")) {
                int nx = Integer.parseInt(parts[1]), nz = Integer.parseInt(parts[2]);
                int pad = parts.length > 3 ? Integer.parseInt(parts[3]) : 96, cell = 0;
                long best = Long.MAX_VALUE;
                which = 0;
                for (int li = 0; li < links.size(); li++)
                    for (int i = 0; i < links.get(li).cells(); i++) {
                        long dx = links.get(li).x()[i] - nx, dz = links.get(li).z()[i] - nz;
                        if (dx * dx + dz * dz < best) {
                            best = dx * dx + dz * dz;
                            which = li;
                            cell = i;
                        }
                    }
                from = Math.max(0, cell - pad);
                to = Math.min(links.get(which).cells() - 1, cell + pad);
            } else {
                which = Integer.parseInt(parts[0]);
                from = parts.length > 2 ? Math.max(0, Integer.parseInt(parts[1])) : 0;
                to = parts.length > 2 ? Math.min(links.get(which).cells() - 1, Integer.parseInt(parts[2])) : links.get(which).cells() - 1;
            }
            Railways.Link link = links.get(which);
            // every chunk the line or its slopes reach, and a ring round them so all of those are decorated and swept
            Set<Long> want = new LinkedHashSet<>();
            int r = Railways.SIDE + 4;
            for (int i = from; i <= to; i++)
                for (int ox = -r; ox <= r; ox += r)
                    for (int oz = -r; oz <= r; oz += r)
                        for (int ring = 0; ring < 1; ring++)
                            want.add(ChunkPos.asLong((link.x()[i] + ox) >> 4, (link.z()[i] + oz) >> 4));
            List<long[]> chunks = new ArrayList<>();
            StringBuilder chunkFile = new StringBuilder();
            for (long c : want) {
                chunks.add(new long[] { ChunkPos.getX(c), ChunkPos.getZ(c) });
                chunkFile.append(ChunkPos.getX(c)).append(' ').append(ChunkPos.getZ(c)).append('\n');
            }
            java.nio.file.Files.writeString(java.nio.file.Path.of("rail-chunks.txt"), chunkFile);
            StringBuilder cellFile = new StringBuilder();
            for (int i = 0; i < link.cells(); i++)
                cellFile.append(String.format("%d %d %d %s %s %s%n", link.x()[i], link.bed()[i], link.z()[i],
                        link.shape()[i].getSerializedName(), link.powered()[i] ? 1 : 0, link.kind()[i]));
            cellFile.append(String.format("bufferA %d %d %d%n", link.bufferA()[0], link.bed()[0] + 1, link.bufferA()[1]));
            cellFile.append(String.format("bufferB %d %d %d%n", link.bufferB()[0], link.bed()[link.cells() - 1] + 1,
                    link.bufferB()[1]));
            cellFile.append(String.format("twin %d %d%n", link.twinX(), link.twinZ()));
            cellFile.append(String.format("range %d %d%n", from, to));
            for (Crossings.Crossing c : link.stats().made().list())
                cellFile.append(String.format("crossing %s %s %d %d %d %d%n", c.way(), c.meets(), c.first(), c.last(), c.mid(),
                        c.level()));
            java.nio.file.Files.writeString(java.nio.file.Path.of("rail-cells.txt"), cellFile);
            CityWorldMod.LOGGER.warn("SURVEY rail {}: generating {} chunks", which, chunks.size());
            generate(level, chunks);
            var kit = me.daddychurchill.CityWorld.integration.TrackKits.begun(link);
            if (kit == null)
                walk(level, link, from, to);
            else {
                // a train mod's track: what the kit planned (written beside the cells, for a readback of the saved
                // region) and what its mod has made of it, once the server has had the ticks to hand it over
                java.nio.file.Path file = java.nio.file.Path.of("rail-track.txt");
                List<String> said = List.of();
                for (int waited = 0; waited < 120; waited++) {
                    Thread.sleep(1000);
                    said = level.getServer().submit(() -> kit.survey(level, cw.getContext(level), rails, link, file)).join();
                    if (said.stream().noneMatch(s -> s.contains("still in hand")))
                        break;
                }
                for (String line : said)
                    CityWorldMod.LOGGER.warn("SURVEY rail {} {}", which, line);
                level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
            }
            report(level);
        }
    }

    /** How near two lines' rails may come before the survey lists the pair. */
    private static final int NEAR = 8;

    /**
     * Every pair of lines with a rail of one within {@link #NEAR} blocks of a rail of the other (either track of each):
     * how near, where, how many rails of the first are that near, and how far apart the beds are there.
     */
    private static void nearPairs(List<Railways.Link> links, int clearance) {
        java.util.Map<Long, List<int[]>> buckets = new java.util.HashMap<>();
        for (int li = 0; li < links.size(); li++) {
            Railways.Link link = links.get(li);
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    buckets.computeIfAbsent(((long) (x >> 4) << 32) ^ ((z >> 4) & 0xffffffffL), k -> new ArrayList<>())
                            .add(new int[] { li, i, x, z, link.bed()[i] });
                }
        }
        // per pair: nearest distance (x100), where, cells that near, the beds' difference at the nearest, least |difference|
        java.util.Map<String, double[]> pairs = new java.util.TreeMap<>();
        for (int li = 0; li < links.size(); li++) {
            Railways.Link link = links.get(li);
            for (int t = 0; t < (link.twin() ? 2 : 1); t++)
                for (int i = 0; i < link.cells(); i++) {
                    int x = link.x()[i] + t * link.twinX(), z = link.z()[i] + t * link.twinZ();
                    java.util.Map<Integer, double[]> nearest = new java.util.HashMap<>();
                    for (int bx = (x - NEAR) >> 4; bx <= (x + NEAR) >> 4; bx++)
                        for (int bz = (z - NEAR) >> 4; bz <= (z + NEAR) >> 4; bz++) {
                            List<int[]> there = buckets.get(((long) bx << 32) ^ (bz & 0xffffffffL));
                            if (there == null)
                                continue;
                            for (int[] o : there) {
                                if (o[0] <= li)
                                    continue;
                                double d = Math.hypot(o[2] - x, o[3] - z);
                                if (d >= NEAR)
                                    continue;
                                double[] best = nearest.get(o[0]);
                                if (best == null || d < best[0])
                                    nearest.put(o[0], new double[] { d, o[4] - link.bed()[i] });
                            }
                        }
                    for (var e : nearest.entrySet()) {
                        double[] p = pairs.computeIfAbsent(String.format("%02d&%02d", li, e.getKey()),
                                k -> new double[] { Double.MAX_VALUE, 0, 0, 0, 0, Double.MAX_VALUE });
                        p[3]++;
                        p[5] = Math.min(p[5], Math.abs(e.getValue()[1]));
                        if (e.getValue()[0] < p[0]) {
                            p[0] = e.getValue()[0];
                            p[1] = x;
                            p[2] = z;
                            p[4] = e.getValue()[1];
                        }
                    }
                }
        }
        for (var e : pairs.entrySet()) {
            double[] p = e.getValue();
            CityWorldMod.LOGGER.warn("SURVEY rails near: lines {} come within {} blocks at ({},{}): {} rails of the first within "
                    + "{} of the second; beds {} apart there, {} at the least", e.getKey(), String.format("%.1f", p[0]),
                    (int) p[1], (int) p[2], (int) p[3], NEAR, (int) p[4], (int) p[5]);
        }
        int tooClose = 0;
        for (double[] p : pairs.values())
            if (p[5] < clearance)
                tooClose++;
        CityWorldMod.LOGGER.warn("SURVEY rails near: {} pairs of lines within {} blocks of each other, {} of them with less "
                + "than {} blocks between their beds (the others cross, one over the other)", pairs.size(), NEAR, tooClose,
                clearance);
    }

    private static void generate(ServerLevel level, List<long[]> chunks) {
        long started = System.nanoTime();
        int done = 0;
        for (long[] c : chunks) {
            int x = (int) c[0], z = (int) c[1];
            level.getServer().submit(() -> level.getChunk(x, z, ChunkStatus.FULL, true)).join();
            if (++done % 50 == 0)
                CityWorldMod.LOGGER.warn("SURVEY rails: {} of {} chunks generated", done, chunks.size());
        }
        level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
        CityWorldMod.LOGGER.warn("SURVEY rails: {} chunks generated and saved in {} s", chunks.size(),
                (System.nanoTime() - started) / 1_000_000_000L);
    }

    private static void report(ServerLevel level) {
        CityWorldMod.LOGGER.warn("SURVEY rails: saved");
    }

    /**
     * The generated rails, walked from the first cell along the joins the blocks themselves make (not the plan), to the
     * last cell or the first place they stop joining. Counts rails, powered rails, rails with no bed under them and rails
     * without three blocks of air over them, and compares each walked rail with the plan.
     */
    private static void walk(ServerLevel level, Railways.Link link, int first, int lastCell) {
        level.getServer().submit(() -> {
            int n = link.cells();
            BlockPos at = new BlockPos(link.x()[first], link.bed()[first] + 1, link.z()[first]);
            BlockPos from = first > 0 ? new BlockPos(link.x()[first - 1], 0, link.z()[first - 1]) : null;
            int walked = 0, powered = 0, noBed = 0, cramped = 0, offPlan = 0, onDeck = 0;
            java.util.Map<Long, Integer> planned = new java.util.HashMap<>();
            for (int i = 0; i < n; i++)
                planned.put(BlockPos.asLong(link.x()[i], link.bed()[i] + 1, link.z()[i]), i);
            String stop = "reached the far end";
            Set<Long> seen = new java.util.HashSet<>();
            while (true) {
                BlockState state = level.getBlockState(at);
                if (!(state.getBlock() instanceof BaseRailBlock rail)) {
                    stop = "no rail at " + at.toShortString() + " (" + state + ")";
                    break;
                }
                if (!seen.add(at.asLong())) {
                    stop = "looped at " + at.toShortString();
                    break;
                }
                walked++;
                if (!planned.containsKey(at.asLong()))
                    offPlan++;
                if (state.is(net.minecraft.world.level.block.Blocks.POWERED_RAIL))
                    powered++;
                BlockState under = level.getBlockState(at.below());
                Integer index = planned.get(at.asLong());
                if (index != null && link.kind()[index] == Railways.Kind.LEVEL) {
                    // across a road on its own deck: a whole block under it, not a slab
                    if (under.isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP))
                        onDeck++;
                    else
                        noBed++;
                } else if (!under.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                        && !under.is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK))
                    noBed++;
                for (int k = 1; k <= 3; k++)
                    if (!level.getBlockState(at.above(k)).isAir()) {
                        cramped++;
                        break;
                    }
                RailShape shape = state.getValue(rail.getShapeProperty());
                if (at.getX() == link.x()[lastCell] && at.getZ() == link.z()[lastCell] && walked > 1)
                    break;
                BlockPos next = null;
                for (int[] e : Railways.exits(shape)) {
                    int nx = at.getX() + e[0], nz = at.getZ() + e[2], join = at.getY() + e[1];
                    if (from != null && nx == from.getX() && nz == from.getZ())
                        continue;
                    for (int y : new int[] { join, join - 1 }) {
                        BlockState s = level.getBlockState(new BlockPos(nx, y, nz));
                        if (s.getBlock() instanceof BaseRailBlock r2
                                && Railways.joins(at.getX(), at.getY(), at.getZ(), shape, nx, y, nz, s.getValue(r2.getShapeProperty()))) {
                            next = new BlockPos(nx, y, nz);
                            break;
                        }
                    }
                    if (next != null)
                        break;
                    if (from == null)
                        continue; // the first rail: its other end is the buffer
                }
                if (next == null) {
                    stop = "the rail at " + at.toShortString() + " (" + shape + ") joins nothing onward";
                    break;
                }
                from = at;
                at = next;
            }
            CityWorldMod.LOGGER.warn("SURVEY rail walk (live): {} rails walked of {} planned (cells {}..{}); {}; powered {}; no gravel or "
                    + "redstone under {} (a whole road block under each of {} on a level crossing); less than three blocks of air over {}; "
                    + "not where planned {}", walked, lastCell - first + 1, first, lastCell, stop, powered, noBed, onDeck, cramped,
                    offPlan);
        }).join();
    }
}
