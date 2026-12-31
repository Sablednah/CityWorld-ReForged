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
 * <p>On this version of Minecraft the kits came with 8.2, the railways with 8.0 ({@link #mayLay}).
 */
public final class TrackKits {

    private TrackKits() {
    }

    private static final List<TrackKit> KITS = new CopyOnWriteArrayList<>(List.of(new CreateTrack()));
    /** Line -> the kit it was begun in ("vanilla" for rails). */
    private static final Map<String, String> BEGUN = new ConcurrentHashMap<>();
    /** The lines whose track has been handed to its mod's own network (a kit that keeps one), once in a world's life. */
    private static final java.util.Set<String> HANDED = ConcurrentHashMap.newKeySet();
    /**
     * The lines handed over with their trains (a line handed before trains were given, in a world begun with an
     * earlier build, is in {@link #HANDED} and not here: it keeps the track it was laid with, and has no trains).
     */
    private static final java.util.Set<String> TRAINED = ConcurrentHashMap.newKeySet();
    /** The trains a kit has built itself in the world (Create's), by line and track: each is built once. */
    private static final java.util.Set<String> BUILT = ConcurrentHashMap.newKeySet();
    /**
     * The lines whose mod's graph has been looked over for a gap where two lines meet ({@code CreateTrack.mendSeams}):
     * a line handed over by a build before that was made is looked over once, at the start of a session.
     */
    private static final java.util.Set<String> MENDED = ConcurrentHashMap.newKeySet();

    /** A line's graph has been looked over for gaps (see {@link #MENDED}). */
    public static void setMended(String key) {
        if (MENDED.add(key))
            dirty = true;
    }
    private static volatile Path file;
    private static volatile boolean dirty;

    /**
     * Whether this world's railways and metro may be laid in a mod's track at all: one made with 8.2 or later. A world
     * made with 8.0 or 8.1 has lines in rails already and no record of them (no build of those for this Minecraft kept
     * one), so whatever is installed or asked for it goes on in rails: else a line half made, and the metro's tunnels,
     * would change where the next chunk is made.
     */
    static boolean mayLay(CityWorldGenerator context) {
        return context != null && context.flatWalls;
    }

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

    /**
     * Whether this line is laid out with its trains' siding: a line not yet handed to its mod (it gets its trains when
     * it is), or one handed with them; not one an earlier build handed without.
     */
    public static boolean withTrains(String key) {
        return !HANDED.contains(key) || TRAINED.contains(key);
    }

    public static boolean withTrains(Railways.Link link) {
        return withTrains(key(link));
    }

    /** The line has been handed with its trains: recorded BEFORE it is recorded as handed (see {@link #withTrains}). */
    public static void setTrained(String key) {
        if (TRAINED.add(key))
            dirty = true;
    }

    public static void setTrained(Railways.Link link) {
        setTrained(key(link));
    }

    /** Whether this line was handed to its mod with its trains. */
    public static boolean trained(String key) {
        return TRAINED.contains(key);
    }

    public static boolean built(String key) {
        return BUILT.contains(key);
    }

    public static void setBuilt(String key) {
        if (BUILT.add(key))
            dirty = true;
    }

    /** The key a line between cities is recorded under. */
    public static String keyOf(Railways.Link link) {
        return key(link);
    }

    /**
     * The kit a whole network is laid in, by the record's key (the subway's, {@link MetroKits#KEY}): decided by
     * {@code choose} the first time it is asked, and the same ever after.
     */
    public static String begin(String key, java.util.function.Supplier<String> choose) {
        return BEGUN.computeIfAbsent(key, k -> {
            dirty = true;
            return choose.get();
        });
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
        if (!RUN_HEADS.containsKey(track.key()))
            workRunHead(context, track);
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

    /** The first stretch of each straight track's run (the one with a buffer at its low end), by key. */
    private static final Map<String, String> RUN_HEADS = new ConcurrentHashMap<>();
    /** The most stretches a run is walked back to its start. */
    private static final int RUN_WALK = 512;

    /**
     * The key of the first stretch of the run this straight track is a stretch of (its stretches meet end to end
     * through their stations, one graph from buffer to buffer), or null where this session has not worked it out.
     */
    public static String runHead(String key) {
        return key == null ? null : RUN_HEADS.get(key);
    }

    /** The run's first stretch worked out, back along the stretches' low ends (plans: off the server thread only). */
    static String workRunHead(CityWorldGenerator context, StraightTrack track) {
        List<String> walked = new java.util.ArrayList<>();
        String head = null;
        StraightTrack t = track;
        for (int step = 0; step < RUN_WALK && t != null; step++) {
            String known = RUN_HEADS.get(t.key());
            if (known != null) {
                head = known;
                break;
            }
            walked.add(t.key());
            if (t.bufferLow() || t.low() == null) {
                head = t.key();
                break;
            }
            StraightTrack before = STRAIGHTS.get(t.low());
            if (before == null)
                before = me.daddychurchill.CityWorld.worldgen.CountryTrack.ofKey(context, t.low());
            t = before;
        }
        if (head != null)
            for (String k : walked)
                RUN_HEADS.putIfAbsent(k, head);
        return head;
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
        if (!mayLay(context))
            return CityWorldSettingsData.Railways.TRACK_VANILLA;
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
        if (!mayLay(context) || context.worldEnvironment != me.daddychurchill.CityWorld.compat.Environment.NORMAL)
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
        TRAINED.clear();
        BUILT.clear();
        MENDED.clear();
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
            if (root != null && root.has("trains"))
                for (JsonElement e : root.getAsJsonArray("trains"))
                    TRAINED.add(e.getAsString());
            if (root != null && root.has("built"))
                for (JsonElement e : root.getAsJsonArray("built"))
                    BUILT.add(e.getAsString());
            if (root != null && root.has("mended"))
                for (JsonElement e : root.getAsJsonArray("mended"))
                    MENDED.add(e.getAsString());
        } catch (Exception e) {
            CityWorldMod.LOGGER.error("CityWorld: could not read {}", file, e);
        }
        List<String> left = new java.util.ArrayList<>();
        for (Map.Entry<String, String> e : new TreeMap<>(BEGUN).entrySet())
            if (!CityWorldSettingsData.Railways.TRACK_VANILLA.equals(e.getValue()) && !HANDED.contains(e.getKey())
                    && !e.getKey().startsWith(MetroKits.KEY)) // (the subway's network: MetroKits, by its lines)
                left.add(e.getKey());
            else if (trainsLeft(e.getKey(), e.getValue()))
                left.add(e.getKey()); // handed with trains an earlier session never got to build: asked for again
        // the subway's lines are recorded as handed only (the network's kit is the one record, MetroKits.KEY)
        String metro = BEGUN.get(MetroKits.KEY);
        if (metro != null)
            for (String key : new java.util.TreeSet<>(HANDED))
                if (key.startsWith(MetroKits.KEY + ":") && (trainsLeft(key, metro)
                        // handed by an earlier build, never looked over for a gap where two lines meet: once
                        || "create".equals(metro) && !MENDED.contains(key) && !key.startsWith(MetroKits.KEY + ":loop")))
                    left.add(key);
        unfinished = left;
    }

    /**
     * A line handed to Create with its trains, not all of them built yet (a train is built only once a player is near
     * its station, so a session may end first): its kit is told of it again at the start of the next, so they are
     * wanted again. (A straight track of CityWorld's own land has one train; a line between cities one a track, at
     * most two. A single-track line is so asked again each session, and finds its one train built.)
     */
    private static boolean trainsLeft(String key, String kit) {
        if (!"create".equals(kit) || !HANDED.contains(key) || !TRAINED.contains(key) || key.equals(MetroKits.KEY)
                || key.startsWith(MetroKits.KEY + ":loop"))
            return false;
        if (me.daddychurchill.CityWorld.worldgen.CountryTrack.isKey(key)) {
            // a stretch of a run: left until the run's train is built (at this stretch or another of the run's), which
            // it is told when next asked ("#run"). A "#none" of an earlier build (which gave a train only to a run's
            // first stretch) is no answer: such a run's train is asked for again
            if (BUILT.contains(key + "#run"))
                return false;
            for (String b : BUILT)
                if (b.startsWith(key + "#") && !b.equals(key + "#none"))
                    return false;
            return true;
        }
        int built = 0;
        for (String b : BUILT)
            if (b.startsWith(key + "#"))
                built++;
        return built < 2;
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
                MetroKits.resume(server, level, context, left); // (the subway's: on every kind of land)
                for (String key : left) {
                    if (!me.daddychurchill.CityWorld.worldgen.CountryTrack.isKey(key))
                        continue;
                    StraightTrack track = me.daddychurchill.CityWorld.worldgen.CountryTrack.ofKey(context, key);
                    if (track == null)
                        continue;
                    STRAIGHTS.putIfAbsent(key, track);
                    for (StraightTrack t : me.daddychurchill.CityWorld.worldgen.CountryTrack.beside(context, track))
                        STRAIGHTS.putIfAbsent(t.key(), t);
                    workRunHead(context, track);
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
                    if (me.daddychurchill.CityWorld.worldgen.CountryTrack.isKey(key) || key.startsWith(MetroKits.KEY))
                        continue; // (a straight track of CityWorld's own land: above; the subway's: MetroKits)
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
        if (!TRAINED.isEmpty()) {
            com.google.gson.JsonArray trains = new com.google.gson.JsonArray();
            new java.util.TreeSet<>(TRAINED).forEach(trains::add);
            root.add("trains", trains);
        }
        if (!BUILT.isEmpty()) {
            com.google.gson.JsonArray built = new com.google.gson.JsonArray();
            new java.util.TreeSet<>(BUILT).forEach(built::add);
            root.add("built", built);
        }
        if (!MENDED.isEmpty()) {
            com.google.gson.JsonArray mended = new com.google.gson.JsonArray();
            new java.util.TreeSet<>(MENDED).forEach(mended::add);
            root.add("mended", mended);
        }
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
        MetroKits.loaded(level, made, chunkX, chunkZ); // (the subway's lines: by its own record)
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
        MetroKits.clear();
        BEGUN.clear();
        HANDED.clear();
        TRAINED.clear();
        BUILT.clear();
        MENDED.clear();
        STRAIGHTS.clear();
        RUN_HEADS.clear();
        unfinished = List.of();
        file = null;
        dirty = false;
    }
}
