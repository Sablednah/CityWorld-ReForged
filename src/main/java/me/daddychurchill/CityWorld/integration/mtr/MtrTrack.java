package me.daddychurchill.CityWorld.integration.mtr;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.PlaceNames;
import me.daddychurchill.CityWorld.integration.TrackKit;
import me.daddychurchill.CityWorld.integration.TrackKits;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * Minecraft Transit Railway's rails on the railways between cities ({@link TrackKit}; the shape of them is
 * {@link MtrLayout}), with each station a named MTR station and a platform for each track, so that a player with MTR
 * opens its dashboard and finds the line there, ready for a route and a train of their own. CityWorld sets up no
 * depot, no route and no train.
 * <p><b>No MTR class is named here.</b> Its two blocks are found in the block registry by id and their properties
 * set by name; its data is given to it by reflection, from the server thread, only when the mod is installed. A game
 * without MTR never reaches any of it.
 * <p><b>The blocks</b> (written as the chunk is shaped and laid again after decoration): a node block at each end of
 * each rail, the edge of each platform in MTR's platform block (it opens a train's doors only beside one), and
 * ballast under a rail where it climbs off the bed. No rail, powered rail or redstone.
 * <p><b>The data.</b> MTR's rails, stations and platforms are records its own simulation keeps and saves (the
 * world's {@code mtr} folder); a rail is not a block. So the first time a chunk near a line comes in, the WHOLE
 * line is given to MTR through the request its own tools send ({@code update_data}): the two stations, then the
 * rails a batch at a time, each sent when MTR has answered the one before; then its platforms are numbered. MTR
 * does the work on its simulation's thread, not the server's. Nothing is read from the world and no chunk is loaded:
 * the line is in MTR from the first chunk seen, so a train can be sent to a city nobody has visited. A line is given
 * once in a world's life ({@code data/cityworld_tracks.json} remembers), so what a player has since changed in MTR's
 * dashboard is not put back; and a line given twice (a server stopped half way) does not double, because MTR keeps
 * one rail between two nodes and our stations carry ids of their own.
 * <p>The way in (the reflective calls, MTR's rail and station records as JSON, the traps: a rail with no style is
 * invisible, a request with a null dimension goes to every dimension, a platform exists only through its rail) is
 * taken from bnair123's fork of CityWorld ReForged (github.com/bnair123/CityWorld-ReForged, GPL-3.0, its
 * {@code integration/mtr/MtrStations} and {@code MtrRails}). Its timetabled services, depots and signals are not.
 */
public final class MtrTrack implements TrackKit {

    private static final ResourceLocation NODE = ResourceLocation.parse("mtr:rail"),
            PLATFORM = ResourceLocation.parse("mtr:platform");
    private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
    /** Under the upper half of a climbing rail; and a whole block of it where a rail is a block over the bed. */
    private static final BlockState SLAB = Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE,
            SlabType.BOTTOM), BALLAST = SLAB.setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE);
    /** MTR's sixteen compass angles by name, from east clockwise (its {@code Angle}). */
    private static final String[] ANGLES = { "E", "SEE", "SE", "SSE", "S", "SSW", "SW", "SWW", "W", "NWW", "NW", "NNW",
            "N", "NNE", "NE", "NEE" };
    /** The speed limit of MTR's own platform rail. */
    private static final int PLATFORM_SPEED = 80;
    /** How many rails MTR is given at a time. */
    private static final int BATCH = 128;
    /** How long an answer is waited for, in ticks, before the line is left for the next session. */
    private static final int PATIENCE = 2400;
    private static final int[] COLOURS = { 0xE4002B, 0x0072CE, 0x00843D, 0xF5A200, 0x7A4B9C, 0x00A3AD, 0xC8102E, 0x5B6770 };

    private volatile Boolean available;
    private volatile BlockState[] nodeStates, platformStates;
    private volatile Block node, platform;
    private volatile Api api;
    private final Map<Railways.Link, Optional<MtrLayout>> layouts = Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public String id() {
        return "mtr";
    }

    @Override
    public boolean available() {
        Boolean known = available;
        if (known == null) {
            boolean there = net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("mtr")
                    && BuiltInRegistries.BLOCK.containsKey(NODE) && BuiltInRegistries.BLOCK.containsKey(PLATFORM);
            if (there) {
                try {
                    // the properties this kit sets by name, and the calls it makes: an MTR that has moved them is
                    // not one it can lay
                    Block rail = BuiltInRegistries.BLOCK.get(NODE), edge = BuiltInRegistries.BLOCK.get(PLATFORM);
                    BlockState[] nodes = new BlockState[4], edges = new BlockState[4];
                    for (int d = 0; d < 4; d++) {
                        // 0 degrees is east and west, 90 south and north; the two diagonals are 45 more
                        nodes[d] = with(with(with(with(rail.defaultBlockState(), "facing", Boolean.toString(d < 2)), "is_45",
                                Boolean.toString(d % 2 == 1)), "is_22_5", "false"), "is_connected", "true");
                        // a platform block's marked edge is behind its facing: it faces away from the track
                        edges[d] = with(edge.defaultBlockState(), "facing", new String[] { "east", "south", "west", "north" }[d]);
                    }
                    api = new Api();
                    node = rail;
                    platform = edge;
                    nodeStates = nodes;
                    platformStates = edges;
                } catch (Throwable e) {
                    CityWorldMod.LOGGER.warn("CityWorld: Minecraft Transit Railway is installed but is not as expected ({}): "
                            + "the railways are laid in rails", e.toString());
                    there = false;
                }
            }
            available = known = there;
        }
        return known;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static BlockState with(BlockState state, String name, String value) {
        Property property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null)
            throw new IllegalStateException("no property " + name);
        Optional parsed = property.getValue(value);
        if (parsed.isEmpty())
            throw new IllegalStateException("no value " + value + " for " + name);
        return state.setValue(property, (Comparable) parsed.get());
    }

    private MtrLayout layout(Railways.Link link) {
        return layouts.computeIfAbsent(link, l -> Optional.ofNullable(MtrLayout.of(l))).orElse(null);
    }

    @Override
    public boolean lays(Railways.Link link) {
        return layout(link) != null;
    }

    @Override
    public String check(Railways.Link link) {
        return MtrLayout.check(link);
    }

    @Override
    public boolean keeps(BlockState state) {
        return state.is(node) || state.is(platform) || state == SLAB || state == BALLAST;
    }

    // --- the blocks ---------------------------------------------------------------------------------------------------

    /** What this block of the layout should be where {@code there} stands now, or null to leave it. */
    private BlockState wanted(MtrLayout.Put put, BlockState there) {
        BlockState want = switch (put.what()) {
            case MtrLayout.NODE -> nodeStates[put.dir() % 4];
            case MtrLayout.SLAB -> SLAB;
            case MtrLayout.BALLAST -> BALLAST;
            // only where the station's own platform stands (its edge, whatever block the station's kind lays there),
            // and the bed only where there is none
            case MtrLayout.PLATFORM -> !there.isAir() && !there.canBeReplaced() && !there.is(Blocks.GRAVEL)
                    && there.getFluidState().isEmpty() ? platformStates[put.dir() % 4] : null;
            default -> there.isAir() || there.canBeReplaced() ? GRAVEL : null;
        };
        return want == there ? null : want;
    }

    @Override
    public void draw(Railways railways, CityWorldGenerator context, ChunkAccess chunk, Railways.Link link) {
        MtrLayout layout = layout(link);
        if (layout == null || chunk instanceof ImposterProtoChunk)
            return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (MtrLayout.Put put : layout.byChunk.getOrDefault(chunk.getPos().toLong(), List.of())) {
            BlockState want = wanted(put, chunk.getBlockState(cursor.set(put.x(), put.y(), put.z())));
            if (want != null)
                chunk.setBlockState(cursor, want, false);
        }
    }

    @Override
    public void sweep(Railways railways, CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, Railways.Link link) {
        MtrLayout layout = layout(link);
        if (layout == null)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int cx = at.x - 1; cx <= at.x + 1; cx++)
            for (int cz = at.z - 1; cz <= at.z + 1; cz++) {
                List<MtrLayout.Put> here = layout.byChunk.get(ChunkPos.asLong(cx, cz));
                if (here == null || !level.hasChunk(cx, cz))
                    continue;
                // (a highway's own sweep clears its headroom, and a feature may have stood something here)
                for (MtrLayout.Put put : here) {
                    BlockState want = wanted(put, level.getBlockState(cursor.set(put.x(), put.y(), put.z())));
                    if (want != null)
                        level.setBlock(cursor, want, 2);
                }
            }
    }

    // --- MTR's own records --------------------------------------------------------------------------------------------

    private static String key(Railways.Link link) {
        return link.a().centreX() + "," + link.a().centreZ() + ">" + link.b().centreX() + "," + link.b().centreZ();
    }

    private static JsonObject position(long x, long y, long z) {
        JsonObject p = new JsonObject();
        p.addProperty("x", x);
        p.addProperty("y", y);
        p.addProperty("z", z);
        return p;
    }

    /** One rail as MTR's own record of it. {@code ox, oz}: the track's offset from the first. */
    private static JsonObject railJson(MtrLayout.Rail rail, int ox, int oz, CityWorldSettingsData.Railways.Mtr speeds) {
        boolean platform = rail.platform() >= 0;
        int speed = platform ? PLATFORM_SPEED : rail.bend() ? speeds.bendSpeed() : speeds.lineSpeed();
        JsonObject r = new JsonObject();
        r.add("position1", position(rail.a().x() + ox, rail.a().y(), rail.a().z() + oz));
        r.addProperty("angle1", ANGLES[2 * rail.a().dir()]);
        r.add("position2", position(rail.b().x() + ox, rail.b().y(), rail.b().z() + oz));
        r.addProperty("angle2", ANGLES[(2 * rail.b().dir() + 8) % 16]); // (pointing back along the rail)
        r.addProperty("shape", "QUADRATIC");
        r.addProperty("verticalRadius", 0.0);
        r.addProperty("tiltPoints", 0);
        for (String k : new String[] { "tiltAngleDegrees1", "tiltAngleDistance1a", "tiltAngleDegrees1a", "tiltAngleDegrees1b",
                "tiltAngleDistance1b", "tiltAngleDegreesMiddle", "tiltAngleDistance2b", "tiltAngleDegrees2b",
                "tiltAngleDegrees2a", "tiltAngleDistance2a", "tiltAngleDegrees2" })
            r.addProperty(k, 0.0);
        // MTR draws a rail only through its styles: an empty list is a working but invisible track
        JsonArray styles = new JsonArray();
        styles.add("default");
        r.add("styles", styles);
        // a train may run either way on either track
        r.addProperty("speedLimit1", speed);
        r.addProperty("speedLimit2", speed);
        r.addProperty("isPlatform", platform);
        r.addProperty("isSiding", false);
        r.addProperty("canAccelerate", !platform); // (as MTR's own platform rail)
        r.addProperty("canTurnBack", false);
        r.addProperty("canConnectRemotely", false);
        r.addProperty("canHaveSignal", true);
        r.add("signalColors", new JsonArray());
        r.addProperty("transportMode", "TRAIN");
        r.addProperty("stylesMigratedLegacy", true);
        return r;
    }

    /** A request to MTR with these lists and every other list empty (it reads them all). */
    private static String request(String key, JsonArray list) {
        JsonObject request = new JsonObject();
        for (String k : new String[] { "stations", "depots", "platforms", "sidings", "routes", "lifts", "rails",
                "signalModifications", "homes", "landmarks" })
            request.add(k, k.equals(key) ? list : new JsonArray());
        return request.toString();
    }

    private static long stationId(String key, int end) {
        long h = 0xC17_0000_57A7_10L;
        for (byte b : ("cityworld:station:" + key + ":" + end).getBytes(StandardCharsets.UTF_8))
            h = (h ^ b) * 0x100000001B3L;
        h ^= h >>> 29;
        return h == 0 ? 1 : h;
    }

    /** The station's name in MTR: its city, and the side of the city it stands on (a city may have several). */
    private static String stationName(CityWorldGenerator context, Railways.Link link, MtrLayout layout, int end) {
        var site = end == 0 ? link.a() : link.b();
        int[] box = layout.station[end];
        int dx = (box[0] + box[2]) / 2 - site.centreX(), dz = (box[1] + box[3]) / 2 - site.centreZ();
        String side = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "East" : "West") : (dz > 0 ? "South" : "North");
        return PlaceNames.cityAt(context, site.centreX() >> 4, site.centreZ() >> 4) + " " + side;
    }

    // --- giving a line to MTR -----------------------------------------------------------------------------------------

    private static final int LIST = 0, STATIONS = 1, RAILS = 2, NUMBER = 3, PLATFORMS = 4, DONE = 5;

    /** A line being given to MTR: where it has got to. */
    private static final class Job {
        final ServerLevel level;
        final Railways.Link link;
        final MtrLayout layout;
        final String key;
        final String[] names;
        final long[] ids;
        /** What MTR's platforms of each track are called: 1 and 2, or a straight track's number. */
        final int number;
        final List<String> batches = new ArrayList<>();
        int rails, stage = LIST, batch, sent, stations, platforms, requests;
        long building, nanos, worstTick, askedAt, worstAnswer, firstTick, tick;
        boolean waiting;
        String pending;
        /** MTR's answer to the request in flight (set from its callback), or null. */
        volatile String answer;
        volatile long answeredAt;

        Job(ServerLevel level, Railways.Link link, MtrLayout layout, String key) {
            this.level = level;
            this.link = link;
            this.layout = layout;
            this.key = key;
            this.names = new String[layout.station.length];
            this.ids = new long[layout.station.length];
            for (int end = 0; end < ids.length; end++)
                ids[end] = stationId(key, end);
            this.number = layout.straight == null ? 0 : layout.straight.number();
        }
    }

    /** What giving a line cost, for the survey and the log. */
    record Given(int rails, int stations, int platforms, int requests, double building, double millis, double worstTick,
            double worstAnswer, long ticks) {
    }

    private final ConcurrentLinkedQueue<Job> queue = new ConcurrentLinkedQueue<>();
    private final Set<String> asked = ConcurrentHashMap.newKeySet();
    private final Map<String, Given> given = new ConcurrentHashMap<>();
    private long ticks;

    @Override
    public void loaded(ServerLevel level, Railways railways, Railways.Link link) {
        if (level.dimension() != Level.OVERWORLD || TrackKits.handed(link))
            return;
        String key = key(link);
        if (!asked.add(key))
            return;
        MtrLayout layout = layout(link);
        if (layout == null || !(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made))
            return;
        long started = System.nanoTime();
        Job job = new Job(level, link, layout, key);
        CityWorldGenerator context = made.getContext(level);
        for (int end = 0; end < 2; end++)
            job.names[end] = stationName(context, link, layout, end);
        // the rails of both tracks, in the line's order, a batch at a time
        CityWorldSettingsData.Railways.Mtr speeds = railways.settings().mtr();
        JsonArray batch = new JsonArray();
        for (int t = 0; t < (link.twin() ? 2 : 1); t++)
            for (MtrLayout.Rail rail : layout.rails) {
                batch.add(railJson(rail, t * link.twinX(), t * link.twinZ(), speeds));
                job.rails++;
                if (batch.size() == BATCH) {
                    job.batches.add(request("rails", batch));
                    batch = new JsonArray();
                }
            }
        if (!batch.isEmpty())
            job.batches.add(request("rails", batch));
        job.building = System.nanoTime() - started;
        queue.add(job);
    }

    @Override
    public void tick(MinecraftServer server) {
        ticks++;
        Job job = queue.peek();
        Api api = this.api;
        if (job == null || api == null)
            return;
        long started = System.nanoTime();
        try {
            if (job.waiting) {
                String answer = job.answer;
                if (answer == null) {
                    if (ticks - job.tick > PATIENCE) {
                        queue.poll();
                        CityWorldMod.LOGGER.warn("CityWorld: Minecraft Transit Railway has not answered for the railway {}: "
                                + "it is left for the next time the world is opened", job.key);
                    }
                    return;
                }
                job.waiting = false;
                job.answer = null;
                job.worstAnswer = Math.max(job.worstAnswer, job.answeredAt - job.askedAt);
                answered(job, answer);
            }
            if (!api.ready())
                return; // (MTR's simulation starts with the server: a request before that is dropped)
            if (job.firstTick == 0)
                job.firstTick = ticks;
            switch (job.stage) {
                case LIST, NUMBER -> ask(api, server, job, api.listData, api.newListRequest(), true);
                case STATIONS, PLATFORMS -> {
                    String request = job.pending;
                    job.pending = null;
                    if (request == null)
                        job.stage++;
                    else
                        ask(api, server, job, api.updateData, api.newUpdateRequest(request), false);
                }
                case RAILS -> {
                    if (job.batch >= job.batches.size())
                        job.stage = NUMBER;
                    else
                        ask(api, server, job, api.updateData, api.newUpdateRequest(job.batches.get(job.batch)), false);
                }
                default -> {
                    queue.poll();
                    if (job.link != null)
                        TrackKits.setHanded(job.link);
                    else
                        TrackKits.setHanded(job.key);
                    Given cost = new Given(job.rails, job.stations, job.platforms, job.requests, job.building / 1e6,
                            (job.nanos + System.nanoTime() - started) / 1e6, job.worstTick / 1e6, job.worstAnswer / 1e6,
                            ticks - job.firstTick);
                    given.put(job.key, cost);
                    CityWorldMod.LOGGER.info("CityWorld: the railway by {} is in Minecraft Transit Railway: {} rails, "
                            + "{} stations, {} platforms; {} requests over {} ticks, {} ms of the server's time (the "
                            + "longest tick {} ms) after {} ms setting it out, its longest answer {} ms",
                            String.join(", ", job.names), cost.rails, cost.stations, cost.platforms, cost.requests, cost.ticks,
                            String.format(java.util.Locale.ROOT, "%.1f", cost.millis),
                            String.format(java.util.Locale.ROOT, "%.1f", cost.worstTick),
                            String.format(java.util.Locale.ROOT, "%.1f", cost.building),
                            String.format(java.util.Locale.ROOT, "%.0f", cost.worstAnswer));
                    return;
                }
            }
        } catch (Throwable e) {
            queue.clear();
            available = false;
            CityWorldMod.LOGGER.error("CityWorld: Minecraft Transit Railway did not take the railway {}: lines made from "
                    + "here on are laid in rails", job.key, e);
        } finally {
            long took = System.nanoTime() - started;
            job.nanos += took;
            job.worstTick = Math.max(job.worstTick, took);
        }
    }

    /** One request to MTR; its answer comes back through {@code job.answer} (as JSON where {@code read}). */
    private void ask(Api api, MinecraftServer server, Job job, String operation, Object request, boolean read) throws Exception {
        job.waiting = true;
        job.answer = null;
        job.tick = ticks;
        job.requests++;
        job.askedAt = System.nanoTime();
        api.send(operation, server, job.level, request, answer -> {
            String json = "";
            try {
                if (read)
                    json = api.json(answer);
            } catch (Throwable e) {
                CityWorldMod.LOGGER.warn("CityWorld: could not read Minecraft Transit Railway's answer: {}", e.toString());
            }
            job.answeredAt = System.nanoTime();
            job.answer = json;
        });
    }

    /** MTR has answered the request of this stage: what the next stage is to send. */
    private void answered(Job job, String answer) {
        switch (job.stage) {
            case LIST -> {
                // a station of ours that MTR has already (the line was half given, or a player has renamed it) is
                // not sent again; nor is one on ground a player's own station covers
                JsonObject have = answer.isEmpty() ? new JsonObject() : JsonParser.parseString(answer).getAsJsonObject();
                Set<Long> ids = new HashSet<>();
                List<long[]> areas = new ArrayList<>();
                for (JsonObject s : objects(have, "stations")) {
                    ids.add(s.get("id").getAsLong());
                    long[] box = box(s);
                    if (box != null)
                        areas.add(box);
                }
                JsonArray stations = new JsonArray();
                Set<Long> sent = new HashSet<>();
                for (int end = 0; end < job.ids.length; end++) {
                    long id = job.ids[end];
                    int[] box = job.layout.station[end];
                    long midX = (box[0] + box[2]) / 2, midZ = (box[1] + box[3]) / 2;
                    boolean covered = false;
                    for (long[] area : areas)
                        covered |= midX >= area[0] && midX <= area[2] && midZ >= area[1] && midZ <= area[3];
                    if (ids.contains(id) || covered || !sent.add(id))
                        continue;
                    JsonObject s = new JsonObject();
                    s.addProperty("id", id);
                    s.addProperty("transportMode", "TRAIN");
                    s.addProperty("name", job.names[end]);
                    s.addProperty("color", COLOURS[Math.floorMod(job.names[end].hashCode(), COLOURS.length)]);
                    // (every height: MTR puts a platform in the station whose box holds its middle, height and all)
                    s.add("position1", position(box[0], Long.MIN_VALUE, box[1]));
                    s.add("position2", position(box[2], Long.MAX_VALUE, box[3]));
                    s.addProperty("zone1", 0);
                    s.addProperty("zone2", 0);
                    s.addProperty("zone3", 0);
                    s.add("exits", new JsonArray());
                    stations.add(s);
                }
                job.stations = stations.size();
                job.pending = stations.isEmpty() ? null : request("stations", stations);
                job.stage = STATIONS;
            }
            case STATIONS -> job.stage = RAILS;
            case RAILS -> {
                job.batch++;
                job.sent = Math.min(job.rails, job.batch * BATCH);
            }
            case NUMBER -> {
                // MTR made a platform of each platform rail, and calls each "1": the second track's is 2 (a name a
                // player has given one stays)
                JsonObject have = answer.isEmpty() ? new JsonObject() : JsonParser.parseString(answer).getAsJsonObject();
                JsonArray renamed = new JsonArray();
                for (JsonObject p : objects(have, "platforms")) {
                    JsonObject p1 = p.getAsJsonObject("position1"), p2 = p.getAsJsonObject("position2");
                    if (p1 == null || p2 == null)
                        continue;
                    for (int end = 0; end < job.layout.station.length; end++)
                        for (int t = 0; t < job.layout.tracks; t++) {
                            MtrLayout.Node[] ends = job.layout.platform(end);
                            if (ends == null)
                                continue;
                            int ox = t * job.layout.twinX, oz = t * job.layout.twinZ;
                            if (!(at(p1, ends[0], ox, oz) && at(p2, ends[1], ox, oz))
                                    && !(at(p1, ends[1], ox, oz) && at(p2, ends[0], ox, oz)))
                                continue;
                            job.platforms++;
                            String name = p.has("name") ? p.get("name").getAsString() : "",
                                    want = Integer.toString(job.number > 0 ? job.number : t + 1);
                            if ((name.isEmpty() || name.equals("1")) && !name.equals(want)) {
                                p.addProperty("name", want);
                                renamed.add(p);
                            }
                        }
                }
                job.pending = renamed.isEmpty() ? null : request("platforms", renamed);
                job.stage = PLATFORMS;
            }
            default -> job.stage = DONE;
        }
    }

    private static boolean at(JsonObject position, MtrLayout.Node node, int ox, int oz) {
        return position.get("x").getAsLong() == node.x() + ox && position.get("y").getAsLong() == node.y()
                && position.get("z").getAsLong() == node.z() + oz;
    }

    private static List<JsonObject> objects(JsonObject have, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (have.has(key))
            for (JsonElement e : have.getAsJsonArray(key))
                list.add(e.getAsJsonObject());
        return list;
    }

    private static long[] box(JsonObject area) {
        JsonObject p1 = area.getAsJsonObject("position1"), p2 = area.getAsJsonObject("position2");
        if (p1 == null || p2 == null)
            return null;
        return new long[] { Math.min(p1.get("x").getAsLong(), p2.get("x").getAsLong()),
                Math.min(p1.get("z").getAsLong(), p2.get("z").getAsLong()),
                Math.max(p1.get("x").getAsLong(), p2.get("x").getAsLong()),
                Math.max(p1.get("z").getAsLong(), p2.get("z").getAsLong()) };
    }

    @Override
    public void clear() {
        queue.clear();
        asked.clear();
        given.clear();
        layouts.clear();
        straights.clear();
        ticks = 0;
    }

    // --- straight tracks: the railways of CityWorld's own land ---------------------------------------------------------

    private final Map<String, Optional<MtrLayout>> straights = new ConcurrentHashMap<>();

    private MtrLayout layout(me.daddychurchill.CityWorld.integration.StraightTrack track) {
        return straights.computeIfAbsent(track.key(), k -> Optional.ofNullable(MtrLayout.ofStraight(track))).orElse(null);
    }

    @Override
    public boolean laysStraight(me.daddychurchill.CityWorld.integration.StraightTrack track) {
        return layout(track) != null;
    }

    @Override
    public String checkStraight(me.daddychurchill.CityWorld.integration.StraightTrack track) {
        return MtrLayout.checkStraight(track);
    }

    @Override
    public void drawStraight(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk,
            me.daddychurchill.CityWorld.integration.StraightTrack track) {
        MtrLayout layout = layout(track);
        if (layout == null || chunk instanceof ImposterProtoChunk)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (MtrLayout.Put put : layout.byChunk.getOrDefault(at.toLong(), List.of())) {
            BlockState want = wanted(put, chunk.getBlockState(cursor.set(put.x(), put.y(), put.z())));
            if (want != null)
                chunk.setBlockState(cursor, want, false);
            if (put.what() == MtrLayout.NODE) {
                // the gauge over a node clear (a rail mod's buffer, a lamp), and the bed under it whole
                for (int dy = 1; dy <= 3; dy++) {
                    BlockState over = chunk.getBlockState(cursor.set(put.x(), put.y() + dy, put.z()));
                    if (!over.isAir() && !keeps(over))
                        chunk.setBlockState(cursor, Blocks.AIR.defaultBlockState(), false);
                }
                if (chunk.getBlockState(cursor.set(put.x(), put.y() - 1, put.z())).isAir())
                    chunk.setBlockState(cursor, GRAVEL, false);
            }
        }
        // (the chunks beside: what their own drawing may have laid over this track's blocks since: a station's lot
        // draws its platforms over the chunk beside it too)
        for (int cx = at.x - 1; cx <= at.x + 1; cx++)
            for (int cz = at.z - 1; cz <= at.z + 1; cz++) {
                if (cx == at.x && cz == at.z)
                    continue;
                List<MtrLayout.Put> here = layout.byChunk.get(ChunkPos.asLong(cx, cz));
                if (here == null || !level.hasChunk(cx, cz))
                    continue;
                ChunkAccess into = level.getChunk(cx, cz);
                if (into instanceof ImposterProtoChunk)
                    continue;
                for (MtrLayout.Put put : here)
                    if (put.what() == MtrLayout.NODE || put.what() == MtrLayout.PLATFORM) {
                        BlockState want = wanted(put, into.getBlockState(cursor.set(put.x(), put.y(), put.z())));
                        if (want != null)
                            into.setBlockState(cursor, want, false);
                    }
            }
    }

    @Override
    public void loadedStraight(ServerLevel level, me.daddychurchill.CityWorld.integration.StraightTrack track) {
        if (level.dimension() != Level.OVERWORLD || TrackKits.handed(track.key()) || !asked.add(track.key()))
            return;
        MtrLayout layout = layout(track);
        if (layout == null || !(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator made))
            return;
        long started = System.nanoTime();
        Job job = new Job(level, null, layout, track.key());
        CityWorldGenerator context = made.getContext(level);
        for (int end = 0; end < job.names.length; end++) {
            var platform = track.platforms().get(end);
            job.names[end] = platform.name();
            // (one station for every track of it: the same id from each)
            job.ids[end] = stationId("country:" + platform.station(), 0);
        }
        var railways = context.getSettings().cities == null ? null : context.getSettings().cities.railways();
        CityWorldSettingsData.Railways.Mtr speeds = railways == null ? CityWorldSettingsData.Railways.Mtr.DEFAULT : railways.mtr();
        JsonArray batch = new JsonArray();
        for (MtrLayout.Rail rail : layout.rails) {
            batch.add(railJson(rail, 0, 0, speeds));
            job.rails++;
            if (batch.size() == BATCH) {
                job.batches.add(request("rails", batch));
                batch = new JsonArray();
            }
        }
        // where the line runs on through a station into the next stretch, laid in MTR too: a rail from this track's end
        // to that one's (each end's node block is laid by its own track; MTR keeps one rail for two nodes, so the
        // join given from both sides is one rail)
        for (int side = 0; side < 2; side++) {
            boolean high = side == 1;
            if (high ? track.bufferHigh() : track.bufferLow())
                continue;
            String key = high ? track.high() : track.low();
            var next = TrackKits.straight(key);
            if (next == null || !id().equals(TrackKits.begunId(key)) || layout(next) == null)
                continue;
            MtrLayout.Node mine = high ? layout.nodes.get(layout.nodes.size() - 1) : layout.nodes.get(0);
            MtrLayout there = layout(next);
            MtrLayout.Node theirs = high ? there.nodes.get(0) : there.nodes.get(there.nodes.size() - 1);
            if (Math.abs(theirs.x() - mine.x()) + Math.abs(theirs.z() - mine.z()) != 1 || theirs.dir() != mine.dir())
                continue; // (not end to end: nothing to join)
            batch.add(railJson(high ? new MtrLayout.Rail(mine, theirs, -1, false) : new MtrLayout.Rail(theirs, mine, -1, false), 0, 0,
                    speeds));
            job.rails++;
        }
        // where the line runs on through a station into the next stretch, laid in MTR too: a rail from this track's end
        // to that one's (each end's node block is laid by its own track; MTR keeps one rail for two nodes, so the
        // join given from both sides is one rail)
        for (int side = 0; side < 2; side++) {
            boolean high = side == 1;
            if (high ? track.bufferHigh() : track.bufferLow())
                continue;
            String key = high ? track.high() : track.low();
            var next = TrackKits.straight(key);
            if (next == null || !id().equals(TrackKits.begunId(key)) || layout(next) == null)
                continue;
            MtrLayout.Node mine = high ? layout.nodes.get(layout.nodes.size() - 1) : layout.nodes.get(0);
            MtrLayout there = layout(next);
            MtrLayout.Node theirs = high ? there.nodes.get(0) : there.nodes.get(there.nodes.size() - 1);
            if (Math.abs(theirs.x() - mine.x()) + Math.abs(theirs.z() - mine.z()) != 1 || theirs.dir() != mine.dir())
                continue; // (not end to end: nothing to join)
            batch.add(railJson(high ? new MtrLayout.Rail(mine, theirs, -1, false) : new MtrLayout.Rail(theirs, mine, -1, false), 0, 0,
                    speeds));
            job.rails++;
        }
        if (!batch.isEmpty())
            job.batches.add(request("rails", batch));
        job.building = System.nanoTime() - started;
        queue.add(job);
    }

    @Override
    public List<String> surveyStraight(ServerLevel level, CityWorldGenerator context,
            me.daddychurchill.CityWorld.integration.StraightTrack track, java.nio.file.Path cells, int index) {
        List<String> said = new ArrayList<>();
        MtrLayout layout = layout(track);
        if (layout == null)
            return List.of("mtr track " + track.key() + ": no layout");
        String key = track.key();
        StringBuilder names = new StringBuilder();
        for (var p : track.platforms())
            names.append(p.name()).append(" (id ").append(stationId("country:" + p.station(), 0)).append(") ");
        said.add("mtr track " + key + " (" + index + "): " + layout.summary() + "; stations " + names + "; check: "
                + java.util.Objects.requireNonNullElse(checkStraight(track), "sound"));
        Given cost = given.get(key);
        if (cost == null)
            said.add(asked.contains(key) ? "mtr track: still in hand" : TrackKits.handed(key)
                    ? "mtr track: given to Minecraft Transit Railway in an earlier session" : "mtr track: not given (no chunk of it has come in)");
        else
            said.add("mtr track: given to Minecraft Transit Railway: " + cost);
        if (cells == null)
            return said;
        StringBuilder out = new StringBuilder();
        String[] kinds = { "node", "slab", "ballast", "platform", "bed" };
        for (List<MtrLayout.Put> list : layout.byChunk.values())
            for (MtrLayout.Put put : list)
                out.append(kinds[put.what()]).append(' ').append(put.x()).append(' ').append(put.y()).append(' ')
                        .append(put.z()).append(' ').append(put.dir()).append('\n');
        for (MtrLayout.Rail rail : layout.rails)
            out.append("rail ").append(index).append(' ').append(rail.a().x()).append(' ').append(rail.a().y())
                    .append(' ').append(rail.a().z()).append(' ').append(rail.b().x()).append(' ').append(rail.b().y())
                    .append(' ').append(rail.b().z()).append(' ').append(rail.platform()).append(' ').append(rail.bend())
                    .append(' ').append(rail.a().dir()).append(' ').append(rail.b().dir()).append('\n');
        try {
            java.nio.file.Files.writeString(cells, out.toString(), java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            said.add("mtr track: could not write " + cells + ": " + e);
        }
        return said;
    }

    @Override
    public List<String> survey(ServerLevel level, CityWorldGenerator context, Railways railways, Railways.Link link,
            java.nio.file.Path cells) {
        List<String> said = new ArrayList<>();
        MtrLayout layout = layout(link);
        if (layout == null)
            return List.of("mtr track: no layout");
        String key = key(link);
        said.add("mtr track: " + layout.summary() + "; stations " + stationName(context, link, layout, 0) + " (id "
                + stationId(key, 0) + ") and " + stationName(context, link, layout, 1) + " (id " + stationId(key, 1) + ")");
        Given cost = given.get(key);
        if (cost == null)
            said.add(asked.contains(key) ? "mtr track: still in hand" : TrackKits.handed(link)
                    ? "mtr track: given to Minecraft Transit Railway in an earlier session" : "mtr track: not given (no chunk of it has come in)");
        else
            said.add("mtr track: given to Minecraft Transit Railway: " + cost);
        // the layout's blocks and rails, for a readback of the saved region and of MTR's own files
        StringBuilder out = new StringBuilder();
        String[] kinds = { "node", "slab", "ballast", "platform", "bed" };
        for (List<MtrLayout.Put> list : layout.byChunk.values())
            for (MtrLayout.Put put : list)
                out.append(kinds[put.what()]).append(' ').append(put.x()).append(' ').append(put.y()).append(' ')
                        .append(put.z()).append(' ').append(put.dir()).append('\n');
        for (int t = 0; t < (link.twin() ? 2 : 1); t++)
            for (MtrLayout.Rail rail : layout.rails)
                out.append("rail ").append(t).append(' ').append(rail.a().x() + t * link.twinX()).append(' ').append(rail.a().y())
                        .append(' ').append(rail.a().z() + t * link.twinZ()).append(' ').append(rail.b().x() + t * link.twinX())
                        .append(' ').append(rail.b().y()).append(' ').append(rail.b().z() + t * link.twinZ()).append(' ')
                        .append(rail.platform()).append(' ').append(rail.bend()).append(' ').append(rail.a().dir()).append(' ')
                        .append(rail.b().dir()).append('\n');
        try {
            java.nio.file.Files.writeString(cells, out.toString());
        } catch (java.io.IOException e) {
            said.add("mtr track: could not write " + cells + ": " + e);
        }
        return said;
    }

    // --- the way in ---------------------------------------------------------------------------------------------------

    /** MTR's own classes and calls, by name (its 4.x: the Transport Simulation Core inside the mod). */
    private static final class Api {
        final Field main;
        final Method sendMessage, parseJson, toJson;
        final Constructor<?> clientData, jsonReader, updateRequest, listRequest;
        final Class<?> serialized;
        final String updateData, listData;

        Api() throws Exception {
            ClassLoader cl = MtrTrack.class.getClassLoader();
            Class<?> mtr = Class.forName("org.mtr.MTR", false, cl);
            Class<?> utilities = Class.forName("org.mtr.core.tool.Utilities", false, cl);
            Class<?> processor = Class.forName("org.mtr.core.servlet.OperationProcessor", false, cl);
            Class<?> data = Class.forName("org.mtr.core.data.Data", false, cl);
            Class<?> reader = Class.forName("org.mtr.core.serializer.ReaderBase", false, cl);
            Class<?> element = Class.forName("org.mtr.libraries.com.google.gson.JsonElement", false, cl);
            serialized = Class.forName("org.mtr.core.serializer.SerializedDataBase", false, cl);
            main = mtr.getDeclaredField("main");
            main.setAccessible(true);
            sendMessage = mtr.getMethod("sendMessageC2S", String.class, MinecraftServer.class, Level.class, serialized,
                    Consumer.class, Class.class);
            parseJson = utilities.getMethod("parseJson", String.class);
            toJson = utilities.getMethod("getJsonObjectFromData", serialized);
            clientData = Class.forName("org.mtr.core.data.ClientData", false, cl).getConstructor();
            jsonReader = Class.forName("org.mtr.core.serializer.JsonReader", false, cl).getConstructor(element);
            updateRequest = Class.forName("org.mtr.core.operation.UpdateDataRequest", false, cl).getConstructor(reader, data);
            listRequest = Class.forName("org.mtr.core.operation.ListDataResponse", false, cl).getConstructor(data);
            updateData = (String) processor.getField("UPDATE_DATA").get(null);
            listData = (String) processor.getField("LIST_DATA").get(null);
        }

        /** Whether MTR's simulation is running (it starts with the server). */
        boolean ready() throws Exception {
            return main.get(null) != null;
        }

        Object newListRequest() throws Exception {
            return listRequest.newInstance(clientData.newInstance());
        }

        Object newUpdateRequest(String json) throws Exception {
            return updateRequest.newInstance(jsonReader.newInstance(parseJson.invoke(null, json)), clientData.newInstance());
        }

        String json(Object serializedData) throws Exception {
            return toJson.invoke(null, serializedData).toString();
        }

        /** (The level is given: a request with none goes to every dimension.) */
        void send(String key, MinecraftServer server, ServerLevel level, Object request, Consumer<Object> callback)
                throws Exception {
            sendMessage.invoke(null, key, server, level, request, callback, serialized);
        }
    }
}
