package me.daddychurchill.CityWorld.integration;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.Subway;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * Which track the subway is laid in: its own rails, or a train mod's ({@link MetroKit}). The setting is
 * {@code subways.track}: "auto" (Minecraft Transit Railway's track, else Create's, else rails: a metro's trains are
 * MTR's first, its London Underground stock above all), "vanilla", or a kit by name.
 * <p>The whole network is one track, decided when the first chunk with the subway in it is drawn and kept in the
 * world's record ({@code data/cityworld_tracks.json}, as {@link #KEY}); a world begun in rails stays in rails when a
 * train mod is added, and a world begun in a mod's track whose mod has gone carries on in rails (its tunnels then have
 * none: they are drawn for the mod's track). Only in a world made with road styles (8.0 on): older worlds' subways are
 * rails as they always were, the chunks still to be made included.
 * <p>A mod that keeps a network of its own beside the blocks is handed each line ({@link Subway.Line}) when a chunk of it
 * comes in at full: the line is set out off the server thread ({@link MetroLine}), and the kit told on it.
 */
public final class MetroKits {

    private MetroKits() {
    }

    /** The subway's entry in the world's record of tracks. */
    public static final String KEY = "metro";

    /** The kits a metro may be laid in, in the order "auto" tries them. */
    private static final List<String> AUTO = List.of("mtr", "create");

    private static final Map<String, Optional<MetroLine>> LINES = new ConcurrentHashMap<>();
    private static final Set<Long> CHUNKS_ASKED = ConcurrentHashMap.newKeySet();
    private static final Set<String> LINES_ASKED = ConcurrentHashMap.newKeySet();

    /**
     * The kit this world's subway is laid in, or null for rails: decided the first time it is asked (a chunk with the
     * subway in it being drawn) and the same ever after.
     */
    public static MetroKit of(CityWorldGenerator generator) {
        if (generator == null || !generator.roadKinds
                || generator.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return null;
        return kit(TrackKits.begin(KEY, () -> choose(generator)));
    }

    /** The kit the subway was begun in, or null (rails, or nothing drawn yet): never decides (the server thread). */
    public static MetroKit begun() {
        return kit(TrackKits.begunId(KEY));
    }

    /** The kits whose mods are installed, by id, in the order "auto" tries them. */
    public static List<String> installed() {
        List<String> out = new java.util.ArrayList<>();
        for (String id : AUTO)
            if (kit(id) != null)
                out.add(id);
        return out;
    }

    private static MetroKit kit(String id) {
        if (id == null || CityWorldSettingsData.Railways.TRACK_VANILLA.equals(id))
            return null;
        for (TrackKit kit : TrackKits.kits())
            if (kit.id().equals(id) && kit instanceof MetroKit metro)
                return metro.available() ? metro : null;
        return null;
    }

    private static String choose(CityWorldGenerator generator) {
        if (!TrackKits.mayLay(generator)) // (a world made before 8.2: its metro is in rails already)
            return CityWorldSettingsData.Railways.TRACK_VANILLA;
        String asked = generator.getSettings().subwayTrack;
        if (asked == null)
            asked = CityWorldSettingsData.Railways.TRACK_AUTO;
        for (String id : CityWorldSettingsData.Railways.TRACK_AUTO.equals(asked) ? AUTO : List.of(asked))
            if (kit(id) != null)
                return id;
        return CityWorldSettingsData.Railways.TRACK_VANILLA;
    }

    /** A line set out, or null where it cannot be (memoised: the same line is asked by every chunk of it). */
    public static MetroLine line(CityWorldGenerator generator, Subway.Line line) {
        return LINES.computeIfAbsent(line.key(), k -> Optional.ofNullable(MetroLine.of(generator, line))).orElse(null);
    }

    /**
     * The kit's track in this chunk (a generation worker, at the end of the subway's drawing of it): every line through
     * the chunk, each laid by its own plan.
     */
    public static void draw(CityWorldGenerator generator, RealBlocks blocks) {
        MetroKit kit = of(generator);
        LevelAccessor world = blocks.getWorld();
        if (kit == null || !(world instanceof WorldGenLevel level))
            return;
        int cx = blocks.sectionX, cz = blocks.sectionZ;
        ChunkAccess chunk = level.getChunk(cx, cz);
        if (chunk instanceof ImposterProtoChunk)
            return;
        for (Subway.Line l : Subway.kitLinesAt(generator, cx, cz)) {
            MetroLine line = line(generator, l);
            if (line != null && line.touches(cx, cz))
                kit.drawMetro(generator, level, chunk, line);
        }
    }

    /**
     * The lines set out along their own long bends ({@link MetroLine#swept}) whose tunnel is in this chunk, or whose
     * plan's route they leave here (a generation worker, drawing the subway: {@code Support/Subway}).
     */
    public static List<MetroLine> sweptThrough(CityWorldGenerator generator, int chunkX, int chunkZ) {
        List<MetroLine> out = new java.util.ArrayList<>(1);
        for (Subway.Line l : Subway.kitLinesAt(generator, chunkX, chunkZ)) {
            MetroLine line = line(generator, l);
            if (line == null)
                continue;
            if (l.loop() ? line.loopTunnelIn(chunkX, chunkZ) != null
                    : line.swept && (line.tunnelIn(chunkX, chunkZ) != null || line.replaces(chunkX, chunkZ)))
                out.add(line);
        }
        return out;
    }

    /**
     * A chunk has come in at full (the server thread): the lines through it are handed to the kit's mod, once each in
     * the world's life. Only a chunk whose subway this session has worked out already is asked about (nothing is
     * planned here); the lines are found and set out off the server thread.
     */
    public static void loaded(ServerLevel level, CityWorldChunkGenerator made, int chunkX, int chunkZ) {
        MetroKit kit = begun();
        if (kit == null)
            return;
        CityWorldGenerator generator = made.getContext(level);
        Subway.Piece piece = Subway.known(generator, chunkX, chunkZ);
        if (piece == null || !piece.any() || !CHUNKS_ASKED.add(ChunkPos.asLong(chunkX, chunkZ)))
            return;
        var server = level.getServer();
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            try {
                for (Subway.Line l : Subway.linesAt(generator, chunkX, chunkZ)) {
                    // (a line handed over in an earlier session too: the kit leaves it alone but for joining a gap
                    // in its mod's graph, CreateTrack.mendSeams; once a session)
                    if (!LINES_ASKED.add(l.key()))
                        continue;
                    MetroLine line = line(generator, l);
                    if (line != null)
                        server.execute(() -> kit.loadedMetro(level, line));
                }
            } catch (Exception e) {
                CityWorldMod.LOGGER.error("CityWorld: could not set out the subway lines through chunk {},{}", chunkX, chunkZ, e);
            }
        });
    }

    /**
     * At start-up (off the server thread): the subway's lines an earlier session handed over with trains it never got to
     * build ({@link TrackKits}), set out again from their keys and given to the kit once more, which wants their trains
     * again (each is built when a player comes near its hall). Without this a line handed over is never asked again,
     * since the chunks of an earlier session are not drawn again.
     */
    static void resume(net.minecraft.server.MinecraftServer server, ServerLevel level, CityWorldGenerator generator,
            List<String> keys) {
        MetroKit kit = begun();
        if (kit == null)
            return;
        for (String key : keys) {
            Subway.Line l = lineOfKey(key);
            if (l == null || !LINES_ASKED.add(key))
                continue;
            MetroLine line = line(generator, l);
            if (line != null)
                server.execute(() -> kit.loadedMetro(level, line));
        }
    }

    /** A line of the subway from its key ({@link Subway.Line#key}), or null: an interchange's loop is not made again. */
    static Subway.Line lineOfKey(String key) {
        String[] w = key.split(":");
        if (w.length != 3 || !KEY.equals(w[0]) || !(w[1].equals("ew") || w[1].equals("ns")))
            return null;
        String[] ends = w[2].split(">");
        if (ends.length != 2)
            return null;
        try {
            String[] a = ends[0].split(","), b = ends[1].split(",");
            Subway.Line line = new Subway.Line(new int[] { Integer.parseInt(a[0]), Integer.parseInt(a[1]) },
                    new int[] { Integer.parseInt(b[0]), Integer.parseInt(b[1]) }, w[1].equals("ew"), false);
            return line.key().equals(key) ? line : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The server has stopped: nothing of one world is kept for the next. */
    public static void clear() {
        LINES.clear();
        CHUNKS_ASKED.clear();
        LINES_ASKED.clear();
    }
}
