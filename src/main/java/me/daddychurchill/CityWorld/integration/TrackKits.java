package me.daddychurchill.CityWorld.integration;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * Which track each railway line is laid in: vanilla rails, or a train mod's own ({@link TrackKit}). The setting is
 * {@code cities.railways.track}: "auto" (the first kit whose mod is installed, else rails), "vanilla", or a kit by
 * name.
 * <p>A line keeps the track it was begun in. The first chunk drawn with a line in it decides, and the world remembers
 * ({@code data/cityworld_tracks.json} in the world's folder): a line begun in rails stays in rails when a train mod is
 * added later, so no line is half one and half the other and nothing made already is converted. A line begun in a
 * mod's track whose mod has since been removed is carried on in rails.
 */
public final class TrackKits {

    private TrackKits() {
    }

    private static final List<TrackKit> KITS = new CopyOnWriteArrayList<>(List.of(new CreateTrack()));
    /** Line -> the kit it was begun in ("vanilla" for rails). */
    private static final Map<String, String> BEGUN = new ConcurrentHashMap<>();
    /** The lines whose track has been handed to its mod's own network (a kit that keeps one), once in a world's life. */
    private static final java.util.Set<String> HANDED = ConcurrentHashMap.newKeySet();
    private static volatile Path file;
    private static volatile boolean dirty;

    /** Another kit, asked after the ones here already. */
    public static void register(TrackKit kit) {
        KITS.add(kit);
    }

    public static List<TrackKit> kits() {
        return KITS;
    }

    public static boolean handed(Railways.Link link) {
        return HANDED.contains(key(link));
    }

    public static void setHanded(Railways.Link link) {
        setHanded(key(link));
    }

    /** As {@link #handed(Railways.Link)}, by the record's key (a {@link StraightTrack}'s own). */
    public static boolean handed(String key) {
        return HANDED.contains(key);
    }

    public static void setHanded(String key) {
        if (HANDED.add(key))
            dirty = true;
    }

    // --- straight tracks: the railways of CityWorld's own land -------------------------------------------------------

    /** The straight tracks drawn this session (and the ones that meet them end to end), by key. */
    private static final Map<String, StraightTrack> STRAIGHTS = new ConcurrentHashMap<>();

    /**
     * The kit this straight track is laid in, or null for vanilla rails: as {@link #of}, by the same setting
     * ({@code cities.railways.track}: one meaning of track for the whole world) and the same record. Called as a chunk
     * of the track is drawn (a generation worker). {@code beside}: the tracks that meet this one end to end, made known
     * for the handing over of a kit's network ({@link #straight}).
     */
    public static TrackKit ofStraight(CityWorldGenerator context, StraightTrack track, java.util.Collection<StraightTrack> beside) {
        if (context == null || context.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return null;
        STRAIGHTS.putIfAbsent(track.key(), track);
        for (StraightTrack t : beside)
            STRAIGHTS.putIfAbsent(t.key(), t);
        String begun = BEGUN.computeIfAbsent(track.key(), k -> {
            dirty = true;
            return chooseStraight(context, track);
        });
        return straightKit(begun, track);
    }

    /** The kit a straight track was begun in, or null: rails, or a track no chunk has been drawn with yet. */
    public static TrackKit begunStraight(StraightTrack track) {
        return straightKit(BEGUN.get(track.key()), track);
    }

    /** The id of the kit a straight track was begun in ("vanilla" for rails), or null where nothing has begun it. */
    public static String begunId(String key) {
        return key == null ? null : BEGUN.get(key);
    }

    /** A straight track this session knows of, by key, or null. */
    public static StraightTrack straight(String key) {
        return key == null ? null : STRAIGHTS.get(key);
    }

    private static TrackKit straightKit(String id, StraightTrack track) {
        if (id == null || CityWorldSettingsData.Railways.TRACK_VANILLA.equals(id))
            return null;
        for (TrackKit kit : KITS)
            if (kit.id().equals(id))
                return kit.available() && kit.laysStraight(track) ? kit : null;
        return null;
    }

    private static String chooseStraight(CityWorldGenerator context, StraightTrack track) {
        var railways = context.getSettings().cities == null ? null : context.getSettings().cities.railways();
        String asked = railways == null ? CityWorldSettingsData.Railways.TRACK_AUTO : railways.track();
        for (TrackKit kit : KITS)
            if ((CityWorldSettingsData.Railways.TRACK_AUTO.equals(asked) || kit.id().equals(asked)) && kit.available()
                    && kit.laysStraight(track))
                return kit.id();
        return CityWorldSettingsData.Railways.TRACK_VANILLA;
    }

    private static String key(Railways.Link link) {
        return link.a().centreX() + "," + link.a().centreZ() + ">" + link.b().centreX() + "," + link.b().centreZ();
    }

    /**
     * The kit this line is laid in, or null for vanilla rails: decided here the first time it is asked of a line, and
     * the same ever after. Called as a chunk with the line in it is drawn (a generation worker).
     */
    public static TrackKit of(CityWorldGenerator context, Railways railways, Railways.Link link) {
        // a train mod's network is the overworld's: the same line in another realm (a twin world has the same plan,
        // so the same lines) is rails, and is not what the record is about
        if (context == null || context.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return null;
        String begun = BEGUN.computeIfAbsent(key(link), k -> {
            dirty = true;
            return choose(context, railways);
        });
        return kit(begun, link);
    }

    /** The kit this line was begun in, or null: for rails, and for a line no chunk has been drawn with yet. */
    public static TrackKit begun(Railways.Link link) {
        return kit(BEGUN.get(key(link)), link);
    }

    private static TrackKit kit(String id, Railways.Link link) {
        if (id == null || CityWorldSettingsData.Railways.TRACK_VANILLA.equals(id))
            return null;
        for (TrackKit kit : KITS)
            if (kit.id().equals(id))
                return kit.available() && kit.lays(link) ? kit : null;
        return null;
    }

    private static String choose(CityWorldGenerator context, Railways railways) {
        String asked = railways.track();
        // a train mod's network is the overworld's: a line in another realm is rails
        if (context == null || context.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
            return CityWorldSettingsData.Railways.TRACK_VANILLA;
        for (TrackKit kit : KITS)
            if ((CityWorldSettingsData.Railways.TRACK_AUTO.equals(asked) || kit.id().equals(asked)) && kit.available())
                return kit.id();
        return CityWorldSettingsData.Railways.TRACK_VANILLA;
    }

    // --- the world's record ----------------------------------------------------------------------------------------

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** The overworld has loaded: its lines' record is read, before any chunk of it is drawn. */
    public static void bind(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD)
            return;
        BEGUN.clear();
        HANDED.clear();
        STRAIGHTS.clear();
        dirty = false;
        unfinished = List.of();
        file = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data")
                .resolve("cityworld_tracks.json");
        if (!Files.isRegularFile(file))
            return;
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(in, JsonObject.class);
            if (root != null && root.has("lines"))
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("lines").entrySet())
                    BEGUN.put(e.getKey(), e.getValue().getAsString());
            if (root != null && root.has("handed"))
                for (JsonElement e : root.getAsJsonArray("handed"))
                    HANDED.add(e.getAsString());
        } catch (Exception e) {
            CityWorldMod.LOGGER.error("CityWorld: could not read {}", file, e);
        }
        List<String> left = new java.util.ArrayList<>();
        for (Map.Entry<String, String> e : new TreeMap<>(BEGUN).entrySet())
            if (!CityWorldSettingsData.Railways.TRACK_VANILLA.equals(e.getValue()) && !HANDED.contains(e.getKey()))
                left.add(e.getKey());
        unfinished = left;
    }

    /** The lines an earlier session began in a mod's track and never finished handing to the mod (it was stopped). */
    private static volatile List<String> unfinished = List.of();

    /**
     * Those lines are planned again, off the server thread (a line's planning is seconds), and their kits told on it:
     * a kit hands a line over from its plan, so no chunk of it need be loaded. Without this such a line would wait
     * until some new chunk near it is made.
     */
    private static void resume(MinecraftServer server, List<String> left) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made))
            return;
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            try {
                CityWorldGenerator context = made.getContext(level);
                for (String key : left) {
                    if (!me.daddychurchill.CityWorld.worldgen.CountryTrack.isKey(key))
                        continue;
                    StraightTrack track = me.daddychurchill.CityWorld.worldgen.CountryTrack.ofKey(context, key);
                    if (track == null)
                        continue;
                    STRAIGHTS.putIfAbsent(key, track);
                    for (StraightTrack t : me.daddychurchill.CityWorld.worldgen.CountryTrack.beside(context, track))
                        STRAIGHTS.putIfAbsent(t.key(), t);
                    TrackKit kit = begunStraight(track);
                    if (kit != null)
                        server.execute(() -> kit.loadedStraight(level, track));
                }
            } catch (Exception e) {
                CityWorldMod.LOGGER.error("CityWorld: could not plan again the railways begun in an earlier session", e);
            }
            try {
                Railways railways = made.railways();
                if (railways == null)
                    return;
                for (String key : left) {
                    if (me.daddychurchill.CityWorld.worldgen.CountryTrack.isKey(key))
                        continue; // (a straight track of CityWorld's own land: below)
                    String[] ends = key.split(">"), a = ends[0].split(","), b = ends[1].split(",");
                    int ax = Integer.parseInt(a[0]), az = Integer.parseInt(a[1]), bx = Integer.parseInt(b[0]),
                            bz = Integer.parseInt(b[1]);
                    for (Railways.Link link : railways.linksTouching(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx),
                            Math.max(az, bz))) {
                        TrackKit kit = key.equals(key(link)) ? begun(link) : null;
                        if (kit != null)
                            server.execute(() -> kit.loaded(level, railways, link));
                    }
                }
            } catch (Exception e) {
                CityWorldMod.LOGGER.error("CityWorld: could not plan again the railways begun in an earlier session", e);
            }
        });
    }

    /** The overworld is being saved: the record with it. */
    public static void save(ServerLevel level) {
        Path to = file;
        if (level.dimension() != Level.OVERWORLD || to == null || !dirty)
            return;
        dirty = false;
        JsonObject lines = new JsonObject();
        new TreeMap<>(BEGUN).forEach(lines::addProperty);
        JsonObject root = new JsonObject();
        root.add("lines", lines);
        com.google.gson.JsonArray handed = new com.google.gson.JsonArray();
        new java.util.TreeSet<>(HANDED).forEach(handed::add);
        root.add("handed", handed);
        try {
            Files.createDirectories(to.getParent());
            try (Writer out = Files.newBufferedWriter(to, StandardCharsets.UTF_8)) {
                GSON.toJson(root, out);
            }
        } catch (Exception e) {
            dirty = true;
            CityWorldMod.LOGGER.error("CityWorld: could not save {}", to, e);
        }
    }

    /** A chunk has come in at full (the server thread): the kits of the lines planned near it are told. */
    public static void loaded(ServerLevel level, int chunkX, int chunkZ) {
        if (BEGUN.isEmpty() || level.dimension() != Level.OVERWORLD || !(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made))
            return;
        // (only the tracks some chunk has been drawn with: nothing is planned here, on the server thread)
        for (StraightTrack track : STRAIGHTS.values())
            if (track.near(chunkX, chunkZ)) {
                TrackKit kit = begunStraight(track);
                if (kit != null)
                    kit.loadedStraight(level, track);
            }
        Railways railways = made.railwaysIfBuilt();
        if (railways == null)
            return;
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        for (Railways.Link link : railways.plannedTouching(x0, z0, x0 + 15, z0 + 15)) {
            TrackKit kit = begun(link);
            if (kit != null)
                kit.loaded(level, railways, link);
        }
    }

    public static void tick(MinecraftServer server) {
        if (BEGUN.isEmpty())
            return;
        List<String> left = unfinished;
        if (!left.isEmpty()) {
            unfinished = List.of();
            resume(server, left);
        }
        for (TrackKit kit : KITS)
            if (kit.available())
                kit.tick(server);
    }

    public static void clear() {
        for (TrackKit kit : KITS)
            kit.clear();
        BEGUN.clear();
        HANDED.clear();
        STRAIGHTS.clear();
        unfinished = List.of();
        file = null;
        dirty = false;
    }
}
