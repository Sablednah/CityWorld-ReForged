package me.daddychurchill.CityWorld.integration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.Subway;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;

/**
 * {@code -Dcityworld.probe=survey:metro[:<chunkX>:<chunkZ>:<radius>][:gen:<n>]}: the subway's lines round a chunk (0,0
 * and 40 chunks by default) as a train mod's track would be laid ({@link MetroLine}), each with what is wrong with its
 * setting out and with each kit's layout of it (asked whether or not the mods are installed). With {@code gen:<n>}:
 * line n of that list is generated (its chunks and the ring round them) and saved, and where the world's subway is in a
 * train mod's track ({@link MetroKits}), what the kit planned is written to {@code metro-track.txt} in the server's
 * folder, for a readback of the saved region, and what its mod made of the line is logged once it has been handed over.
 */
public final class MetroSurvey {

    private MetroSurvey() {
    }

    public static void run(ServerLevel level, String spec) throws Exception {
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made))
            throw new IllegalStateException("survey:metro needs a CityWorld overworld");
        CityWorldGenerator context = made.getContext(level);
        String[] parts = spec.split(":");
        int cx = 0, cz = 0, radius = 40, gen = -1;
        int i = 2;
        if (parts.length > 4 && !parts[2].equals("gen")) {
            cx = Integer.parseInt(parts[2]);
            cz = Integer.parseInt(parts[3]);
            radius = Integer.parseInt(parts[4]);
            i = 5;
        }
        boolean firstLoop = false; // (gen:loop: the first interchange loop of the list)
        if (parts.length > i + 1 && parts[i].equals("gen")) {
            firstLoop = parts[i + 1].equals("loop");
            gen = firstLoop ? -1 : Integer.parseInt(parts[i + 1]);
        }
        int x0 = cx, z0 = cz, r = radius;
        Map<String, Subway.Line> lines = new TreeMap<>();
        for (int x = x0 - r; x <= x0 + r; x++)
            for (int z = z0 - r; z <= z0 + r; z++)
                if (Subway.at(context, x, z).station())
                    for (Subway.Line l : Subway.linesAt(context, x, z))
                        lines.putIfAbsent(l.key(), l);
        for (int x = x0 - r; x <= x0 + r; x++)
            for (int z = z0 - r; z <= z0 + r; z++) {
                String loop = Subway.loopReport(context, x, z);
                if (loop != null)
                    CityWorldMod.LOGGER.warn("SURVEY metro {}", loop);
            }
        List<MetroLine> set = new ArrayList<>();
        int wrong = 0, missing = 0, n = 0;
        MetroKit chosen = MetroKits.begun();
        CityWorldMod.LOGGER.warn("SURVEY metro: {} lines round chunk {},{} (radius {}); the world's subway is laid in {}",
                lines.size(), x0, z0, r, chosen == null ? "rails (or nothing drawn yet)" : chosen.id());
        for (Subway.Line l : lines.values()) {
            MetroLine line = MetroKits.line(context, l);
            if (line == null) {
                missing++;
                CityWorldMod.LOGGER.warn("SURVEY metro {}: {} NOT SET OUT: {}", n++, l.key(), MetroLine.whyNot(context, l));
                set.add(null);
                continue;
            }
            set.add(line);
            List<String> said = new ArrayList<>();
            String check = line.check();
            said.add("line " + (check == null ? "sound" : check));
            for (TrackKit kit : TrackKits.kits())
                if (kit instanceof MetroKit metro) {
                    String c = metro.checkMetro(line);
                    said.add(metro.id() + " " + (c == null ? "sound" : c));
                    if (c != null)
                        wrong++;
                }
            if (check != null)
                wrong++;
            if (line.swept)
                said.add(String.format(java.util.Locale.ROOT, "tracks at least %.2f apart round the bends, %d columns a car "
                        + "passes over outside the tunnel", line.leastApart, line.outOfTunnel));
            CityWorldMod.LOGGER.warn("SURVEY metro {}: {}; {}", n++, line.summary(), String.join("; ", said));
        }
        CityWorldMod.LOGGER.warn("SURVEY metro: {} lines, {} not set out, {} with something wrong", lines.size(), missing, wrong);
        if (firstLoop)
            for (int k = 0; k < set.size() && gen < 0; k++)
                if (set.get(k) != null && set.get(k).loop)
                    gen = k;
        if (gen < 0 || gen >= set.size() || set.get(gen) == null)
            return;
        MetroLine line = set.get(gen);
        Set<Long> want = new LinkedHashSet<>();
        for (long c : line.chunks)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    want.add(ChunkPos.asLong(ChunkPos.getX(c) + dx, ChunkPos.getZ(c) + dz));
        StringBuilder chunkFile = new StringBuilder();
        for (long c : want)
            chunkFile.append(ChunkPos.getX(c)).append(' ').append(ChunkPos.getZ(c)).append('\n');
        java.nio.file.Files.writeString(java.nio.file.Path.of("metro-chunks.txt"), chunkFile);
        StringBuilder cells = new StringBuilder();
        for (int t = 0; t < line.tracks.size(); t++)
            for (MetroLine.Cell c : line.tracks.get(t))
                cells.append(String.format("cell %d %d %d %d %d %d %d%n", t, c.x(), c.y(), c.z(), c.dir(), c.curve(), c.hall()));
        for (MetroLine.Hall h : line.halls)
            cells.append(String.format("hall %d %d %d %d %d %d %s %d %d %s%n", h.stationX(), h.stationZ(), h.x0(), h.z0(), h.x1(),
                    h.z1(), h.alongX(), h.y(), h.end(), h.name().replace(' ', '_')));
        java.nio.file.Files.writeString(java.nio.file.Path.of("metro-cells.txt"), cells);
        long started = System.nanoTime();
        int done = 0;
        CityWorldMod.LOGGER.warn("SURVEY metro {}: generating {} chunks", gen, want.size());
        for (long c : want) {
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            level.getServer().submit(() -> level.getChunk(x, z, ChunkStatus.FULL, true)).join();
            if (++done % 50 == 0)
                CityWorldMod.LOGGER.warn("SURVEY metro: {} of {} chunks generated", done, want.size());
        }
        level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
        CityWorldMod.LOGGER.warn("SURVEY metro: {} chunks generated and saved in {} s", want.size(),
                (System.nanoTime() - started) / 1_000_000_000L);
        MetroKit kit = MetroKits.begun();
        if (kit == null) {
            CityWorldMod.LOGGER.warn("SURVEY metro {}: the subway is in rails", gen);
            return;
        }
        java.nio.file.Path file = java.nio.file.Path.of("metro-track.txt");
        java.nio.file.Files.deleteIfExists(file);
        List<String> said = List.of();
        for (int waited = 0; waited < 180; waited++) {
            Thread.sleep(1000);
            if (!level.getServer().submit(() -> kit.inHandMetro(line)).join() && waited > 5)
                break;
        }
        said = level.getServer().submit(() -> kit.surveyMetro(level, context, line, file)).join();
        for (String s : said)
            CityWorldMod.LOGGER.warn("SURVEY metro {} {}", gen, s);
        level.getServer().submit(() -> level.getServer().saveEverything(true, true, true)).join();
        CityWorldMod.LOGGER.warn("SURVEY metro {}: saved", gen);
    }
}
