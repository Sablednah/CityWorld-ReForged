package me.daddychurchill.CityWorld.integration;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.PlaceNames;
import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * Create's train track on the railways between cities ({@link TrackKit}; the shape of it is {@link CreateTrackLayout}).
 * <p><b>No Create class is named here.</b> The track and the station are found in the block registry by id, their
 * properties are set by name, and their block entities are written as the NBT Create itself would save; the two
 * calls into Create (its track graph, below) are made by reflection, from the server thread, only when the mod is
 * installed. A game without Create never reaches any of it.
 * <p><b>The blocks</b> are written as the chunk is shaped, into the chunk and never through the level: a
 * {@code create:track} block has a block entity only where a curve ends, and a write through the generation region
 * would leave a placeholder for one on every block of the line.
 * <p><b>The graph.</b> Create's trains do not run on blocks but on a graph it keeps beside them, which it builds when
 * a player places a block: a track that worldgen writes has none. So once a chunk of a line has come in, the line is
 * handed to Create's own builder ({@code TrackPropagator.onRailAdded}) a stretch at a time, a call a tick, over a view
 * of the world that never loads a chunk: a loaded chunk reads as it is, and a chunk that is not loaded reads as the
 * plan says it will be made. The whole line is in the graph from the first chunk seen, so a train can be sent to a
 * city nobody has visited (trains run on the graph, not on loaded chunks). Each track of a main line is a graph of
 * its own: the two do not join (there are no points), and a train on one shuttles between that track's two stations.
 * A line is handed over once in a world's life ({@code data/cityworld_tracks.json} remembers), so track a player has
 * since taken up is not put back in the graph from the plan.
 */
final class CreateTrack implements TrackKit, MetroKit {

    private static final ResourceLocation TRACK = ResourceLocation.parse("create:track");
    private static final ResourceLocation STATION = ResourceLocation.parse("create:track_station");
    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState SLAB = Blocks.ANDESITE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE,
            SlabType.BOTTOM);

    private volatile Boolean available;
    private volatile Block track, fake;
    private final Map<Railways.Link, Optional<CreateTrackLayout>> layouts = Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public String id() {
        return "create";
    }

    @Override
    public boolean available() {
        Boolean known = available;
        if (known == null) {
            boolean there = net.minecraftforge.fml.ModList.get() != null && net.minecraftforge.fml.ModList.get().isLoaded("create")
                    && BuiltInRegistries.BLOCK.containsKey(TRACK) && BuiltInRegistries.BLOCK.containsKey(STATION);
            if (there) {
                try {
                    Block block = BuiltInRegistries.BLOCK.get(TRACK);
                    // the properties this kit sets by name: a Create that has renamed them is not one it can lay
                    with(with(block.defaultBlockState(), "shape", "pd"), "turn", "true");
                    track = block;
                    fake = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:fake_track"));
                } catch (RuntimeException e) {
                    CityWorldMod.LOGGER.warn("CityWorld: Create is installed but its track is not as expected ({}): the "
                            + "railways are laid in rails", e.toString());
                    there = false;
                }
            }
            available = known = there;
        }
        return known;
    }

    private CreateTrackLayout layout(Railways.Link link) {
        return layouts.computeIfAbsent(link, l -> Optional.ofNullable(CreateTrackLayout.of(l))).orElse(null);
    }

    @Override
    public boolean lays(Railways.Link link) {
        return layout(link) != null;
    }

    @Override
    public String check(Railways.Link link) {
        return CreateTrackLayout.check(link);
    }

    @Override
    public boolean keeps(BlockState state) {
        return state.is(track) || state.is(fake) || state == SLAB || BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(STATION);
    }

    // --- the blocks ---------------------------------------------------------------------------------------------------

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

    private BlockState stateOf(CreateTrackLayout.Piece piece) {
        Object state = piece.state;
        if (state == null)
            piece.state = state = with(with(track.defaultBlockState(), "shape", piece.shape), "turn",
                    Boolean.toString(piece.turn()));
        return (BlockState) state;
    }

    private static CompoundTag vec(double x, double y, double z) {
        ListTag list = new ListTag();
        list.add(DoubleTag.valueOf(x));
        list.add(DoubleTag.valueOf(y));
        list.add(DoubleTag.valueOf(z));
        CompoundTag tag = new CompoundTag();
        tag.put("V", list);
        return tag;
    }

    /** A block's place as this line's Create reads it in a curve: the position's own compound (1.21.1 wraps it in "Pos"). */
    private static CompoundTag at(BlockPos pos) {
        return NbtUtils.writeBlockPos(pos);
    }

    /** The block entity of a track block that a curve ends at, as Create's own TrackBlockEntity saves it. */
    private static CompoundTag tagOf(CreateTrackLayout.Piece piece) {
        Object made = piece.tag;
        if (made != null)
            return (CompoundTag) made;
        CompoundTag tag = new CompoundTag();
        tag.putString("id", TRACK.toString());
        tag.putInt("x", piece.x);
        tag.putInt("y", piece.y);
        tag.putInt("z", piece.z);
        ListTag connections = new ListTag();
        for (CreateTrackLayout.Curve c : piece.curves) {
            CompoundTag curve = new CompoundTag();
            curve.putBoolean("Girder", false);
            curve.putBoolean("Primary", c.primary());
            ListTag positions = new ListTag();
            positions.add(at(BlockPos.ZERO));
            positions.add(at(c.other().offset(-piece.x, -piece.y, -piece.z)));
            curve.put("Positions", positions);
            ListTag starts = new ListTag();
            starts.add(vec(c.sx() - piece.x, c.sy() - piece.y, c.sz() - piece.z));
            starts.add(vec(c.tx() - piece.x, c.ty() - piece.y, c.tz() - piece.z));
            curve.put("Starts", starts);
            ListTag axes = new ListTag();
            axes.add(vec(c.ax(), 0, c.az()));
            axes.add(vec(c.bx(), 0, c.bz()));
            curve.put("Axes", axes);
            ListTag normals = new ListTag();
            normals.add(vec(0, 1, 0));
            normals.add(vec(0, 1, 0));
            curve.put("Normals", normals);
            curve.putString("Material", "create:andesite");
            connections.add(curve);
        }
        tag.put("Connections", connections);
        piece.tag = tag;
        return tag;
    }

    private static UUID stationId(CreateTrackLayout.Stop stop) {
        return UUID.nameUUIDFromBytes(("cityworld:station:" + stop.x() + "," + stop.y() + "," + stop.z())
                .getBytes(StandardCharsets.UTF_8));
    }

    private static String stationName(CityWorldGenerator context, Railways.Link link, CreateTrackLayout.Stop stop) {
        if (stop.name() != null)
            return stop.name().endsWith("Station") ? stop.name() : stop.name() + " Station";
        var site = stop.end() == 0 ? link.a() : link.b();
        return PlaceNames.cityAt(context, site.centreX() >> 4, site.centreZ() >> 4) + " Station";
    }

    /** A station block's entity as Create saves it: the track block it marks, and its name (taken up when the station joins the graph). */
    private static CompoundTag stationTag(CityWorldGenerator context, Railways.Link link, CreateTrackLayout.Stop stop) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", STATION.toString());
        tag.putInt("x", stop.x());
        tag.putInt("y", stop.y());
        tag.putInt("z", stop.z());
        tag.putUUID("Id", stationId(stop));
        tag.put("TargetTrack", NbtUtils.writeBlockPos(new BlockPos(stop.tx() - stop.x(), stop.ty() - stop.y(), stop.tz() - stop.z())));
        tag.putBoolean("TargetDirection", stop.positive());
        CompoundTag name = new CompoundTag();
        name.putString("Name", stationName(context, link, stop));
        tag.put("Migrate", name);
        return tag;
    }

    /** One block into a chunk that is being made, with its block entity's data or with none: never through the level. */
    private static void put(ChunkAccess chunk, BlockPos pos, BlockState state, CompoundTag tag) {
        chunk.setBlockState(pos, state, false);
        if (tag != null && chunk instanceof ProtoChunk proto && !(chunk instanceof ImposterProtoChunk))
            proto.setBlockEntityNbt(tag.copy());
        else if (tag == null)
            chunk.removeBlockEntity(pos);
    }

    @Override
    public void draw(Railways railways, CityWorldGenerator context, ChunkAccess chunk, Railways.Link link) {
        CreateTrackLayout layout = layout(link);
        if (layout == null || chunk instanceof ImposterProtoChunk)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // the bed gives way where the track runs under the line's own height (a ramp's upper half, a climb moved
        // off a bend): gravel only, so a deck, a lining and a road stay
        for (CreateTrackLayout.Ballast b : layout.ballast.getOrDefault(at.toLong(), List.of())) {
            BlockState there = chunk.getBlockState(cursor.set(b.x(), b.y(), b.z()));
            if (b.how() == CreateTrackLayout.FILL ? there.isAir() : there.is(Blocks.GRAVEL))
                chunk.setBlockState(cursor, b.how() == CreateTrackLayout.AIR ? AIR : SLAB, false);
            else if (b.how() != CreateTrackLayout.FILL && shoulder(there) && !carries(chunk, cursor))
                lower(chunk, cursor, there); // (a shoulder's ground has no slab of its own: it gives way whole)
        }
        for (CreateTrackLayout.Piece piece : layout.byChunk.getOrDefault(at.toLong(), List.of()))
            put(chunk, cursor.set(piece.x, piece.y, piece.z).immutable(), stateOf(piece), piece.turn() ? tagOf(piece) : null);
        Block station = BuiltInRegistries.BLOCK.get(STATION);
        for (CreateTrackLayout.Stop stop : layout.stops)
            if (stop.x() >> 4 == at.x && stop.z() >> 4 == at.z)
                put(chunk, new BlockPos(stop.x(), stop.y(), stop.z()), station.defaultBlockState(), stationTag(context, link, stop));
    }

    @Override
    public void sweep(Railways railways, CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, Railways.Link link) {
        CreateTrackLayout layout = layout(link);
        if (layout == null)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // the shoulders are dressed in the ground's own block by the line's sweep, after the fill: where the track runs
        // under them they give way now (this chunk's own, through the chunk)
        if (!(chunk instanceof ImposterProtoChunk))
            for (CreateTrackLayout.Ballast b : layout.ballast.getOrDefault(at.toLong(), List.of())) {
                BlockState there = chunk.getBlockState(cursor.set(b.x(), b.y(), b.z()));
                if (b.how() != CreateTrackLayout.FILL && shoulder(there) && !carries(chunk, cursor))
                    lower(chunk, cursor, there);
            }
        for (int cx = at.x - 1; cx <= at.x + 1; cx++)
            for (int cz = at.z - 1; cz <= at.z + 1; cz++) {
                List<CreateTrackLayout.Piece> here = layout.byChunk.get(ChunkPos.asLong(cx, cz));
                if (here == null || !level.hasChunk(cx, cz))
                    continue;
                ChunkAccess into = null;
                for (CreateTrackLayout.Piece piece : here) {
                    BlockState want = stateOf(piece);
                    if (level.getBlockState(cursor.set(piece.x, piece.y, piece.z)) != want) {
                        // (a highway's own sweep clears its headroom, and a feature may have stood something here)
                        if (into == null)
                            into = level.getChunk(cx, cz);
                        put(into, cursor.immutable(), want, piece.turn() ? tagOf(piece) : null);
                    }
                    if (level.getBlockState(cursor.set(piece.x, piece.y - 1, piece.z)).isAir())
                        level.setBlock(cursor, GRAVEL, 2);
                }
            }
    }

    /** Whether the block over this one is a wall, a fence or bars (a parapet, a fence along the line): this one stays. */
    private static boolean carries(ChunkAccess chunk, BlockPos.MutableBlockPos cursor) {
        int x = cursor.getX(), y = cursor.getY(), z = cursor.getZ();
        BlockState over = chunk.getBlockState(cursor.set(x, y + 1, z));
        cursor.set(x, y, z);
        return over.is(net.minecraft.tags.BlockTags.WALLS) || over.is(net.minecraft.tags.BlockTags.FENCES)
                || over.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock;
    }

    /** The ground a line's shoulders are dressed in (grass, earth, sand, snow): it gives way as the bed does. */
    private static boolean shoulder(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.DIRT) || state.is(net.minecraft.tags.BlockTags.SAND)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW);
    }

    /** A shoulder's block taken out where the track runs under it, the ground under it dressed as it was. */
    private static void lower(ChunkAccess chunk, BlockPos.MutableBlockPos cursor, BlockState there) {
        int x = cursor.getX(), y = cursor.getY(), z = cursor.getZ();
        chunk.setBlockState(cursor, AIR, false);
        chunk.setBlockState(cursor.set(x, y + 1, z), AIR, false); // (what grew on it)
        BlockState under = chunk.getBlockState(cursor.set(x, y - 1, z));
        if (!under.isAir() && under.getFluidState().isEmpty() && (under.is(Blocks.STONE) || under.is(net.minecraft.tags.BlockTags.DIRT)))
            chunk.setBlockState(cursor, there.is(Blocks.SNOW) ? Blocks.SNOW_BLOCK.defaultBlockState() : there, false);
        cursor.set(x, y, z);
    }

    // --- Create's graph -----------------------------------------------------------------------------------------------

    /**
     * How much track Create is shown at a time, in track blocks. Its builder walks everything it can reach (up to a
     * thousand steps, three times over), which for a whole line at once was a fifth of a second in one tick
     * (measured); so the line is uncovered a stretch at a time, a call a tick, each walking only the new stretch.
     */
    private static final int STRETCH = 48;

    /** A line being handed to Create: where it has got to. */
    private static final class Job {
        final ServerLevel level;
        final Railways.Link link;
        final CreateTrackLayout layout;
        final String key;
        final Map<Long, BlockEntity> entities = new HashMap<>();
        /** A straight track's: the blocks of the tracks it meets end to end, near where they meet (they join). */
        final Map<Long, CreateTrackLayout.Piece> beside = new HashMap<>();
        /** A straight track's: the track, and where it meets the tracks beside it (its ends that are no buffer). */
        StraightTrack straight;
        final List<Integer> meets = new ArrayList<>();
        /** The same, further in: what a seam's mending is shown of the tracks beside ({@link #mendSeams}). */
        final Map<Long, CreateTrackLayout.Piece> besideWide = new HashMap<>();
        int track, anchor, calls, limit, tried = -1;
        long nanos, worst;
        boolean checked;

        Job(ServerLevel level, Railways.Link link, CreateTrackLayout layout, String key) {
            this.level = level;
            this.link = link;
            this.layout = layout;
            this.key = key;
        }
    }

    /** What handing a line over cost, for the survey: calls into Create, milliseconds in all, the longest call. */
    record Handed(int calls, double millis, double worst, int ticks) {
    }

    private final ConcurrentLinkedQueue<Job> queue = new ConcurrentLinkedQueue<>();
    private final Set<String> asked = ConcurrentHashMap.newKeySet();
    private final Map<String, Handed> handed = new ConcurrentHashMap<>();
    private final Map<String, Integer> ticksOf = new ConcurrentHashMap<>();
    private Method onRailAdded;
    private Object manager;
    private java.lang.reflect.Constructor<?> nodeLocation;
    private Method nodeIn, getGraph;

    private static String key(Railways.Link link) {
        return link.a().centreX() + "," + link.a().centreZ() + ">" + link.b().centreX() + "," + link.b().centreZ();
    }

    @Override
    public void loaded(ServerLevel level, Railways railways, Railways.Link link) {
        if (level.dimension() != Level.OVERWORLD)
            return;
        String key = key(link);
        if (!asked.add(key))
            return;
        CreateTrackLayout layout = layout(link);
        if (layout != null)
            queue.add(new Job(level, link, layout, key));
    }

    /** The trains of the lines handed over ({@link CreateTrains}). */
    private final CreateTrains trains = new CreateTrains();

    private static me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways settingsOf(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator made))
            return null;
        var settings = made.getContext(level).getSettings();
        return settings.cities == null ? null : settings.cities.railways();
    }

    /**
     * A line's trains, wanted once it is in Create's graph: one a track. Only a line handed over with them
     * ({@link TrackKits#setTrained}); none where the world's settings want none. A line between cities builds its train
     * at its first station; a run of CityWorld's own land (its stretches joined end to end in one graph, buffer to
     * buffer) one train a track for the whole run, at the first of its stations whose ground loads; the subway's lines
     * ({@link #wantMetroTrains}) one a track at the line's first hall.
     */
    private void wantTrains(Job job, boolean now) {
        if (job.link == null && job.key.startsWith(MetroKits.KEY + ":")) {
            wantMetroTrains(job, now);
            return;
        }
        var settings = settingsOf(job.level);
        if (settings == null || CreateTrains.serviceOf(settings.trains(), 1) == 0 && CreateTrains.serviceOf(settings.trains(), 2) == 0)
            return;
        if (now)
            TrackKits.setTrained(job.key); // (before handed: see TrackKits.withTrains)
        else if (!TrackKits.trained(job.key))
            return;
        if (!(job.level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator made))
            return;
        CityWorldGenerator context = made.getContext(job.level);
        StraightTrack straight = job.link == null ? TrackKits.straight(job.key) : null;
        if (job.link == null) {
            if (straight != null)
                wantRunTrain(job, straight, context, settings);
            return;
        }
        int tracks = job.layout.tracks.size();
        for (int t = 0; t < tracks; t++) {
            List<CreateTrackLayout.Stop> stops = new ArrayList<>();
            for (CreateTrackLayout.Stop stop : job.layout.stops)
                if (stop.track() == t)
                    stops.add(stop);
            if (stops.isEmpty())
                continue;
            stops.sort((a, b) -> Integer.compare(a.end(), b.end()));
            List<String> calls = new ArrayList<>();
            for (CreateTrackLayout.Stop stop : stops) {
                String name = stationName(context, job.link, stop);
                if (!calls.contains(name))
                    calls.add(name);
            }
            int number = t + 1;
            CreateTrackLayout.Stop home = stops.get(0);
            // a timetable goes by the stations' names: a track whose stations share one is driven instead
            int service = CreateTrains.serviceOf(settings.trains(), number);
            if (service == CreateTrains.TIMETABLE && calls.size() < 2)
                service = CreateTrains.DRIVE;
            trains.want(new CreateTrains.Want(job.level, job.key, number, service,
                    new BlockPos(home.x(), home.y(), home.z()), calls, lineName(calls)));
        }
    }

    private static String lineName(List<String> calls) {
        return calls.size() < 2 ? calls.get(0).replace(" Station", "") // (one station on the track)
                : calls.get(0).replace(" Station", "") + " to " + calls.get(calls.size() - 1).replace(" Station", "");
    }

    /**
     * A stretch of a run of CityWorld's own land: the run's one train on this track (its stretches' graphs join end to
     * end as they are handed over, so a train a stretch would run into the next one's), wanted at each of this stretch's
     * stations; the first of the run's stations a player comes near builds it, and the world's record ("built", by the
     * run's first stretch's key and the track, which is the key a train built at a run's start before had) keeps it the
     * only one. Its timetable: between this stretch's two stations. A stretch whose run's train is built is settled
     * ({@code #run}), so it is not asked again next session.
     */
    private void wantRunTrain(Job job, StraightTrack straight, CityWorldGenerator context,
            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways settings) {
        String head = TrackKits.runHead(straight.key());
        if (head == null && straight.bufferLow())
            head = straight.key();
        if (head == null)
            return; // (its run not worked out this session: asked again in the next)
        String built = head + "#" + straight.number();
        if (TrackKits.built(built)) {
            TrackKits.setBuilt(job.key + "#run");
            return;
        }
        // the stretch's stations: the one at its low end is the stretch before's where they join
        String low = null, high = null;
        if (straight.bufferLow() && !straight.platforms().isEmpty())
            low = straight.platforms().get(0).name();
        else {
            StraightTrack before = TrackKits.straight(straight.low());
            if (before != null && !before.platforms().isEmpty())
                low = before.platforms().get(before.platforms().size() - 1).name();
        }
        if (!straight.platforms().isEmpty())
            high = straight.platforms().get(straight.platforms().size() - 1).name();
        int service = CreateTrains.serviceOf(settings.trains(), straight.number());
        if (service == 0)
            return;
        java.util.Set<String> at = new java.util.HashSet<>();
        for (CreateTrackLayout.Stop stop : job.layout.stops) {
            if (!at.add(stop.x() + "," + stop.y() + "," + stop.z()))
                continue;
            String here = stationName(context, null, stop);
            String other = stop.name() != null && stop.name().equals(high) ? low : high;
            List<String> calls = new ArrayList<>();
            calls.add(here);
            if (other != null) {
                String there = other.endsWith("Station") ? other : other + " Station";
                if (!calls.contains(there))
                    calls.add(there);
            }
            int how = service == CreateTrains.TIMETABLE && calls.size() < 2 ? CreateTrains.DRIVE : service;
            trains.want(new CreateTrains.Want(job.level, job.key, straight.number(), how,
                    new BlockPos(stop.x(), stop.y(), stop.z()), calls, lineName(calls), 0, built));
        }
    }

    /**
     * A subway line's trains ({@code subways.trains}): on each of its two tracks one, built at the line's first hall
     * (the first track's for a driver, the second's to a timetable between the two halls, as {@code service} has it);
     * as many carriages as the setting asks and both halls' platforms hold past their marks (at least one). An
     * interchange's loop has none.
     */
    private void wantMetroTrains(Job job, boolean now) {
        if (job.key.startsWith(MetroKits.KEY + ":loop"))
            return;
        if (!(job.level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator made))
            return;
        CityWorldGenerator context = made.getContext(job.level);
        var subway = context.getSettings().subwayTrains;
        if (subway == null || CreateTrains.serviceOf(subway.service(), 1) == 0 && CreateTrains.serviceOf(subway.service(), 2) == 0)
            return;
        if (now)
            TrackKits.setTrained(job.key); // (before handed: see TrackKits.withTrains)
        else if (!TrackKits.trained(job.key))
            return;
        for (int t = 0; t < job.layout.tracks.size(); t++) {
            List<CreateTrackLayout.Stop> stops = new ArrayList<>();
            for (CreateTrackLayout.Stop stop : job.layout.stops)
                if (stop.track() == t)
                    stops.add(stop);
            if (stops.isEmpty())
                continue;
            stops.sort((a, b) -> Integer.compare(a.end(), b.end()));
            List<String> calls = new ArrayList<>();
            int carriages = subway.carriages();
            for (CreateTrackLayout.Stop stop : stops) {
                String name = stationName(context, null, stop);
                if (!calls.contains(name))
                    calls.add(name);
                if (stop.room() >= 0)
                    carriages = Math.min(carriages, CreateTrains.carriagesIn(stop.room()));
            }
            int number = t + 1, service = CreateTrains.serviceOf(subway.service(), number);
            if (service == CreateTrains.TIMETABLE && calls.size() < 2)
                service = CreateTrains.DRIVE;
            CreateTrackLayout.Stop home = stops.get(0);
            trains.want(new CreateTrains.Want(job.level, job.key, number, service, new BlockPos(home.x(), home.y(), home.z()),
                    calls, lineName(calls), Math.max(1, carriages), job.key + "#" + number));
        }
    }

    @Override
    public void tick(MinecraftServer server) {
        trains.tick(server, null);
        Job job = queue.peek();
        if (job == null)
            return;
        long started = System.nanoTime();
        try {
            if (onRailAdded == null)
                reflect();
            LevelAccessor view = null;
            ticksOf.merge(job.key, 1, Integer::sum);
            if (!job.checked) {
                job.checked = true;
                // handed over in an earlier session: left alone (a player may have taken track up since), unless
                // Create has nothing of it at all (its own save was lost)
                boolean any = false;
                if (job.link != null ? TrackKits.handed(job.link) : TrackKits.handed(job.key))
                    for (List<CreateTrackLayout.Anchor> anchors : job.layout.anchors)
                        any |= hasNode(anchors.get(0)) || hasNode(anchors.get(anchors.size() - 1));
                if (any) {
                    queue.poll();
                    mendSeams(job);
                    handed.put(job.key, new Handed(0, 0, 0, 0));
                    wantTrains(job, false);
                    return;
                }
            }
            while (job.track < job.layout.anchors.size()) {
                List<CreateTrackLayout.Anchor> anchors = job.layout.anchors.get(job.track);
                if (job.anchor >= anchors.size()) {
                    job.track++;
                    job.anchor = 0;
                    job.limit = 0;
                    job.tried = -1;
                    continue;
                }
                CreateTrackLayout.Anchor anchor = anchors.get(job.anchor);
                if (hasNode(anchor) || job.tried == job.anchor) {
                    job.anchor++; // in the graph already (or Create would not have it: left)
                    continue;
                }
                job.tried = job.anchor;
                job.limit = anchor.piece().index + STRETCH;
                if (view == null)
                    view = view(job);
                BlockPos pos = anchor.piece().pos();
                BlockState state = view.getBlockState(pos);
                if (!state.is(track))
                    continue; // (taken up since, in a chunk that is loaded)
                long before = System.nanoTime();
                onRailAdded.invoke(null, view, pos, state);
                long took = System.nanoTime() - before;
                job.calls++;
                job.nanos += took;
                job.worst = Math.max(job.worst, took);
                return; // one call a tick
            }
            queue.poll();
            mendSeams(job);
            // a line handed over before trains were given has none (TrackKits.trained)
            if (!(job.link != null ? TrackKits.handed(job.link) : TrackKits.handed(job.key)))
                wantTrains(job, true);
            else
                wantTrains(job, false);
            if (job.link != null)
                TrackKits.setHanded(job.link);
            else
                TrackKits.setHanded(job.key);
            handed.put(job.key, new Handed(job.calls, job.nanos / 1e6, job.worst / 1e6, ticksOf.getOrDefault(job.key, 0)));
        } catch (InvocationTargetException e) {
            queue.poll();
            CityWorldMod.LOGGER.error("CityWorld: Create could not take the track of the line {}", job.key, e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            queue.clear();
            available = false;
            CityWorldMod.LOGGER.error("CityWorld: Create's track graph is not as expected: lines made from here on are "
                    + "laid in rails", e);
        }
    }

    @Override
    public void clear() {
        queue.clear();
        asked.clear();
        handed.clear();
        ticksOf.clear();
        layouts.clear();
        straights.clear();
        metros.clear();
        metroAsked.clear();
        trains.clear();
        manager = null;
    }

    private void reflect() throws ReflectiveOperationException {
        Class<?> propagator = Class.forName("com.simibubi.create.content.trains.track.TrackPropagator");
        Class<?> location = Class.forName("com.simibubi.create.content.trains.graph.TrackNodeLocation");
        nodeLocation = location.getConstructor(Vec3.class);
        nodeIn = location.getMethod("in", net.minecraft.resources.ResourceKey.class);
        Class<?> create = Class.forName("com.simibubi.create.Create");
        manager = create.getField("RAILWAYS").get(null);
        getGraph = manager.getClass().getMethod("getGraph", LevelAccessor.class, location);
        onRailAdded = propagator.getMethod("onRailAdded", LevelAccessor.class, BlockPos.class, BlockState.class);
    }

    private Object manager() throws ReflectiveOperationException {
        if (manager == null)
            manager = Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null);
        return manager;
    }

    /** The graph that has a node here, or null. */
    private Object graphAt(double x, double y, double z) throws ReflectiveOperationException {
        Object at = nodeIn.invoke(nodeLocation.newInstance(new Vec3(x, y, z)), Level.OVERWORLD);
        return getGraph.invoke(manager(), null, at);
    }

    private boolean hasNode(CreateTrackLayout.Anchor anchor) throws ReflectiveOperationException {
        return graphAt(anchor.x(), anchor.y(), anchor.z()) != null;
    }

    /**
     * The world as Create's graph builder may see it: a chunk that is loaded as it is, a chunk that is not as this
     * line's plan (its track blocks with their block entities, and air). It never loads a chunk. Of the track in
     * hand it shows only the blocks before {@code job.limit}: the rest reads as air until its turn. Not a Level, so
     * Create files what it finds under the overworld, which is where the line is.
     */
    private LevelAccessor view(Job job) {
        ServerLevel level = job.level;
        InvocationHandler handler = (proxy, method, args) -> {
            if (args != null && args.length >= 1 && args[0] instanceof BlockPos pos) {
                // (told by what they give, not by name: a shipped game of this line has the game's own names mapped away)
                Class<?> gives = method.getReturnType();
                boolean state = args.length == 1 && gives == BlockState.class, fluid = args.length == 1 && gives == FluidState.class,
                        entity = args.length == 1 && gives == BlockEntity.class || args.length == 2 && gives == Optional.class
                                && args[1] instanceof BlockEntityType<?>;
                CreateTrackLayout.Piece piece = state || fluid || entity ? job.layout.pieces.get(pos.asLong()) : null;
                boolean later = piece != null && piece.track == job.track && piece.index >= job.limit;
                if (piece == null && (state || fluid || entity))
                    piece = job.beside.get(pos.asLong());
                if (later)
                    piece = null;
                if ((state || fluid || entity)
                        && (later || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)) {
                    if (state)
                        return piece == null ? AIR : stateOf(piece);
                    if (fluid)
                        return Fluids.EMPTY.defaultFluidState();
                    CreateTrackLayout.Piece planned = piece;
                    BlockEntity be = planned == null || !planned.turn() ? null
                            : job.entities.computeIfAbsent(pos.asLong(), k -> BlockEntity.loadStatic(pos.immutable(),
                                    stateOf(planned), tagOf(planned)));
                    return args.length == 1 ? be : Optional.ofNullable(be);
                }
            }
            try {
                return method.invoke(level, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };
        return (LevelAccessor) Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(), new Class<?>[] { LevelAccessor.class },
                handler);
    }

    // --- straight tracks: the railways of CityWorld's own land ---------------------------------------------------------

    private final Map<String, Optional<CreateTrackLayout>> straights = new ConcurrentHashMap<>();

    private CreateTrackLayout layout(StraightTrack track) {
        return straights.computeIfAbsent(track.key(), k -> Optional.ofNullable(CreateTrackLayout.ofStraight(track))).orElse(null);
    }

    @Override
    public boolean laysStraight(StraightTrack track) {
        return layout(track) != null;
    }

    @Override
    public String checkStraight(StraightTrack track) {
        return CreateTrackLayout.checkStraight(track);
    }

    /** The slab of a bed's own block (bricks: brick slab, stone bricks: stone brick slab), or andesite's. */
    private static BlockState slabOf(BlockState bed) {
        if (bed.is(Blocks.GRAVEL) || bed.isAir())
            return SLAB;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bed.getBlock());
        String path = id.getPath();
        String[] tries = { path + "_slab", path.endsWith("s") ? path.substring(0, path.length() - 1) + "_slab" : null,
                path.endsWith("_block") ? path.substring(0, path.length() - 6) + "_slab" : null };
        for (String t : tries) {
            if (t == null)
                continue;
            ResourceLocation slab = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), t);
            if (BuiltInRegistries.BLOCK.containsKey(slab)) {
                BlockState state = BuiltInRegistries.BLOCK.get(slab).defaultBlockState();
                if (state.hasProperty(BlockStateProperties.SLAB_TYPE))
                    return state.setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM);
            }
        }
        return SLAB;
    }

    @Override
    public void drawStraight(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, StraightTrack track) {
        CreateTrackLayout layout = layout(track);
        if (layout == null || chunk instanceof ImposterProtoChunk)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // the bed gives way where the track runs under the line's own height (a ramp's curves): whatever the bed is
        // made of there (gravel, a bridge's brick), a slab of it where the track is half a block under
        for (CreateTrackLayout.Ballast b : layout.ballast.getOrDefault(at.toLong(), List.of())) {
            BlockState there = chunk.getBlockState(cursor.set(b.x(), b.y(), b.z()));
            if (b.how() != CreateTrackLayout.FILL && carries(chunk, cursor))
                continue; // (a parapet's footing)
            if (b.how() == CreateTrackLayout.FILL) {
                if (there.isAir())
                    chunk.setBlockState(cursor, slabOf(chunk.getBlockState(cursor.set(b.x(), b.y() - 1, b.z()))), false);
            } else if ((b.how() == CreateTrackLayout.AIR || b.how() == CreateTrackLayout.DEEP) && shoulder(there))
                lower(chunk, cursor, there);
            else if (!there.isAir() && !keeps(there) && !there.is(Blocks.BEDROCK) && !shoulder(there)
                    && there.isCollisionShapeFullBlock(chunk, cursor))
                chunk.setBlockState(cursor, b.how() == CreateTrackLayout.AIR ? AIR : slabOf(there), false);
        }
        for (CreateTrackLayout.Piece piece : layout.byChunk.getOrDefault(at.toLong(), List.of())) {
            put(chunk, cursor.set(piece.x, piece.y, piece.z).immutable(), stateOf(piece), piece.turn() ? tagOf(piece) : null);
            // the bed under it whole, and the gauge over it clear (a rail mod's buffer, a lamp, a sign)
            if (chunk.getBlockState(cursor.set(piece.x, piece.y - 1, piece.z)).isAir())
                chunk.setBlockState(cursor, GRAVEL, false);
            for (int dy = 1; dy <= 3; dy++) {
                BlockState over = chunk.getBlockState(cursor.set(piece.x, piece.y + dy, piece.z));
                if (!over.isAir() && !keeps(over))
                    chunk.setBlockState(cursor, AIR, false);
            }
        }
        Block station = BuiltInRegistries.BLOCK.get(STATION);
        for (CreateTrackLayout.Stop stop : layout.stops)
            if (stop.x() >> 4 == at.x && stop.z() >> 4 == at.z)
                put(chunk, new BlockPos(stop.x(), stop.y(), stop.z()), station.defaultBlockState(), stationTag(context, null, stop));
        // (the chunks beside: what their own drawing may have laid over this track's blocks since)
        for (int cx = at.x - 1; cx <= at.x + 1; cx++)
            for (int cz = at.z - 1; cz <= at.z + 1; cz++) {
                if (cx == at.x && cz == at.z)
                    continue;
                List<CreateTrackLayout.Piece> here = layout.byChunk.get(ChunkPos.asLong(cx, cz));
                if (here == null || !level.hasChunk(cx, cz))
                    continue;
                ChunkAccess into = level.getChunk(cx, cz);
                if (into instanceof ImposterProtoChunk)
                    continue;
                for (CreateTrackLayout.Piece piece : here) {
                    if (into.getBlockState(cursor.set(piece.x, piece.y, piece.z)) != stateOf(piece))
                        put(into, cursor.immutable(), stateOf(piece), piece.turn() ? tagOf(piece) : null);
                }
            }
    }

    @Override
    public void loadedStraight(ServerLevel level, StraightTrack track) {
        if (level.dimension() != Level.OVERWORLD || !asked.add(track.key()))
            return;
        CreateTrackLayout layout = layout(track);
        if (layout == null)
            return;
        Job job = new Job(level, null, layout, track.key());
        job.straight = track;
        // the tracks it meets end to end, as far as JOIN blocks from where they meet, where they are this kit's: so
        // its graph and theirs are one (Create joins a graph it finds at the end of the track it is shown)
        for (String other : new String[] { track.low(), track.high() }) {
            StraightTrack them = TrackKits.straight(other);
            if (them == null || TrackKits.begunStraight(them) != this)
                continue;
            CreateTrackLayout theirs = layout(them);
            if (theirs == null)
                continue;
            int meet = other.equals(track.low()) ? track.from() : track.to();
            job.meets.add(meet);
            for (CreateTrackLayout.Piece piece : theirs.pieces.values()) {
                int off = Math.abs(them.alongOf(piece.x, piece.z) - meet);
                if (off <= JOIN)
                    job.beside.put(BlockPos.asLong(piece.x, piece.y, piece.z), piece);
                if (off <= SEAM + SEAM_SHOWN)
                    job.besideWide.put(BlockPos.asLong(piece.x, piece.y, piece.z), piece);
            }
        }
        queue.add(job);
    }

    /** How far into a track it meets end to end a straight track's hand-over is shown it. */
    private static final int JOIN = 24;

    /** How far either side of where two straight tracks meet a gap in Create's graph is looked for. */
    private static final int SEAM = 40;

    /**
     * How much further than {@link #SEAM} a mending is shown of the track beside: Create's walk lays the nodes again as
     * far as the next node it finds, and a walk that comes to the end of what it is shown leaves a dead end there (the
     * hand-over shows {@link #JOIN} blocks of the track beside, which is how the gaps came: a node at its edge).
     */
    private static final int SEAM_SHOWN = 64;

    private Method locateNode, connectionsFrom, nodeLocationOf, locationVec;

    /**
     * Where two straight tracks meet end to end (a station between two segments of a line on CityWorld's own land),
     * Create's graph can be left with a gap: each track is handed over with only the first blocks of the other shown,
     * and the second one's walk can end a little short of the first's node, so the two graphs never join and a train
     * stops dead there (the owner's, 2026-12-22, at Oakmouth: graph to z -336, the next from -320, the blocks whole
     * between). Once a track is in, each node near a meeting that has a way on only to one side is a dead end in the
     * middle of the line: Create is shown the block past it, as a player placing it would, with both tracks whole,
     * which joins it to the node beyond (Create takes up the nodes either side of the block and lays them again).
     * A gap is mended only where one is found, so a train standing on good track is never under a re-laid edge.
     */
    private void mendSeams(Job job) {
        StraightTrack t = job.straight;
        try {
            if (locateNode == null) {
                Class<?> graph = Class.forName("com.simibubi.create.content.trains.graph.TrackGraph");
                Class<?> loc = Class.forName("com.simibubi.create.content.trains.graph.TrackNodeLocation");
                Class<?> node = Class.forName("com.simibubi.create.content.trains.graph.TrackNode");
                locateNode = graph.getMethod("locateNode", loc);
                connectionsFrom = graph.getMethod("getConnectionsFrom", node);
                nodeLocationOf = node.getMethod("getLocation");
                locationVec = loc.getMethod("getLocation");
            }
            Map<Long, CreateTrackLayout.Piece> all = new HashMap<>(job.besideWide);
            all.putAll(job.layout.pieces);
            int mended = 0;
            job.limit = Integer.MAX_VALUE;
            job.beside.putAll(job.besideWide);
            LevelAccessor view = view(job);
            // again until none is found (a join lays nodes again, which could leave one further on): a few at most
            for (int pass = 0; pass < 4; pass++) {
            int before = mended;
            java.util.Set<Long> shown = new java.util.HashSet<>();
            for (CreateTrackLayout.Piece piece : all.values()) {
                // a straight block, level, along x or z (a dead end is looked for at the faces of such a block)
                boolean alongX;
                if (piece.turn() || piece.shape == null)
                    continue;
                if (piece.shape.equals("xo"))
                    alongX = true;
                else if (piece.shape.equals("zo"))
                    alongX = false;
                else
                    continue;
                if (t != null) {
                    // a straight track (CityWorld's own land): near where it meets the tracks beside it
                    int along = t.alongX() ? piece.x : piece.z;
                    boolean near = false;
                    for (int meet : job.meets)
                        near |= Math.abs(along - meet) <= SEAM;
                    if (!near)
                        continue;
                }
                // the node places at the block's two faces along the track
                for (int face = 0; face <= 1; face++) {
                    double nx = alongX ? piece.x + face : piece.x + 0.5, nz = alongX ? piece.z + 0.5 : piece.z + face;
                    Object at = nodeIn.invoke(nodeLocation.newInstance(new Vec3(nx, piece.y, nz)), Level.OVERWORLD);
                    Object graph = getGraph.invoke(manager(), null, at);
                    if (graph == null)
                        continue;
                    Object node = locateNode.invoke(graph, at);
                    if (node == null)
                        continue;
                    Map<?, ?> ways = (Map<?, ?>) connectionsFrom.invoke(graph, node);
                    if (ways.size() >= 2)
                        continue;
                    // a dead end: the side it has no way on to (both, with none)
                    double here = alongX ? nx : nz;
                    boolean low = true, high = true;
                    for (Object other : ways.keySet()) {
                        Vec3 v = (Vec3) locationVec.invoke(nodeLocationOf.invoke(other));
                        if ((alongX ? v.x : v.z) < here)
                            low = false;
                        else
                            high = false;
                    }
                    int[] blocks = { low ? (int) Math.floor(here) - 1 : Integer.MIN_VALUE, high ? (int) Math.floor(here) : Integer.MIN_VALUE };
                    for (int b : blocks) {
                        if (b == Integer.MIN_VALUE)
                            continue;
                        int bx = alongX ? b : piece.x, bz = alongX ? piece.z : b;
                        CreateTrackLayout.Piece past = all.get(BlockPos.asLong(bx, piece.y, bz));
                        if (past == null || !shown.add(BlockPos.asLong(bx, piece.y, bz)))
                            continue; // (the line's own end: no track past it)
                        BlockPos pos = past.pos();
                        BlockState state = view.getBlockState(pos);
                        if (!state.is(track))
                            continue;
                        onRailAdded.invoke(null, view, pos, state);
                        mended++;
                    }
                }
            }
            if (mended == before)
                break;
            }
            TrackKits.setMended(job.key);
            if (mended > 0)
                CityWorldMod.LOGGER.info("CityWorld: Create's track of the railway {}: joined to the track beside it at {} {}",
                        job.key, mended, mended == 1 ? "place" : "places");
        } catch (ReflectiveOperationException | RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: Create's track of the railway {} could not be joined to the track beside it: {}",
                    job.key, e.toString());
        }
    }

    @Override
    public List<String> surveyStraight(ServerLevel level, CityWorldGenerator context, StraightTrack track,
            java.nio.file.Path cells, int index) {
        List<String> out = new ArrayList<>();
        CreateTrackLayout layout = layout(track);
        if (layout == null)
            return out;
        StringBuilder file = new StringBuilder();
        for (CreateTrackLayout.Piece piece : layout.tracks.get(0)) {
            file.append(String.format("track %d %d %d %d %s %s", index, piece.x, piece.y, piece.z, piece.shape, piece.turn()));
            for (CreateTrackLayout.Curve c : piece.curves)
                file.append(String.format(java.util.Locale.ROOT, " curve %d %d %d %s %.3f %.3f %.3f %.3f %.3f %.3f",
                        c.other().getX(), c.other().getY(), c.other().getZ(), c.primary(), c.sx(), c.sy(), c.sz(),
                        c.tx(), c.ty(), c.tz()));
            file.append('\n');
        }
        for (List<CreateTrackLayout.Ballast> list : layout.ballast.values())
            for (CreateTrackLayout.Ballast b : list)
                file.append(String.format("ballast %d %d %d %s%n", b.x(), b.y(), b.z(),
                        b.how() == CreateTrackLayout.AIR ? "air" : b.how() == CreateTrackLayout.FILL ? "fill" : "slab"));
        for (CreateTrackLayout.Stop stop : layout.stops)
            file.append(String.format("station %d %d %d target %d %d %d %s end %d track %d id %s name %s%n", stop.x(), stop.y(),
                    stop.z(), stop.tx(), stop.ty(), stop.tz(), stop.positive(), stop.end(), index, stationId(stop),
                    stationName(context, null, stop)));
        try {
            if (cells != null)
                java.nio.file.Files.writeString(cells, file, java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            out.add("could not write " + cells + ": " + e);
        }
        out.add(String.format("Create track %s (%d): %d track blocks, %d ramps; the bed taken out at %d columns, a slab at %d, "
                + "a slab laid on it at %d; %d station blocks; check: %s", track.key(), index, layout.pieces.size(),
                layout.ramps, layout.lowered, layout.slabs, layout.filled, layout.stops.size(),
                java.util.Objects.requireNonNullElse(checkStraight(track), "sound")));
        Handed cost = handed.get(track.key());
        out.add(cost == null ? "Create graph: not handed to Create (" + (asked.contains(track.key()) ? "still in hand"
                : "no chunk of it has loaded") + ")"
                : cost.ticks() == 0 ? "Create graph: handed over in an earlier session, left as it is"
                : String.format("Create graph: handed over in %d calls over %d ticks, %.1f ms in all, the longest call %.1f ms",
                        cost.calls(), cost.ticks(), cost.millis(), cost.worst()));
        try {
            if (onRailAdded == null)
                reflect();
            out.add("Create graph: " + graphOf(layout.anchors.get(0)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            out.add("Create graph: could not be read: " + e);
        }
        out.add("Create train: " + trains.said(track.key(), track.number()));
        return out;
    }

    /** Whether a straight track is still being handed to Create (for the survey: it waits). */
    boolean inHand(String key) {
        return asked.contains(key) && !handed.containsKey(key);
    }

    // --- the subway (MetroKit) -----------------------------------------------------------------------------------------

    private final Map<String, Optional<CreateTrackLayout>> metros = new ConcurrentHashMap<>();
    private final Set<String> metroAsked = ConcurrentHashMap.newKeySet();

    private CreateTrackLayout layout(MetroLine line) {
        return metros.computeIfAbsent(line.key, k -> Optional.ofNullable(CreateTrackLayout.ofMetro(line))).orElse(null);
    }

    @Override
    public void drawMetro(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, MetroLine line) {
        CreateTrackLayout layout = layout(line);
        if (layout == null || chunk instanceof ImposterProtoChunk)
            return;
        ChunkPos at = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // where a loop's curve runs under the floor it was given: the floor, and the room over the track, given way
        for (CreateTrackLayout.Ballast b : layout.ballast.getOrDefault(at.toLong(), List.of()))
            for (int y = b.y(); y <= b.y() + 2; y++) {
                BlockState there = chunk.getBlockState(cursor.set(b.x(), y, b.z()));
                if (!there.isAir() && !keeps(there) && !there.is(Blocks.BEDROCK))
                    chunk.setBlockState(cursor, AIR, false);
            }
        // (a wide loop's room is the train's: what is under its track there is the loop's own floor, or the room)
        MetroLine.LoopTunnel room = line.loopTunnelIn(at.x, at.z);
        for (CreateTrackLayout.Piece piece : layout.byChunk.getOrDefault(at.toLong(), List.of())) {
            put(chunk, cursor.set(piece.x, piece.y, piece.z).immutable(), stateOf(piece), piece.turn() ? tagOf(piece) : null);
            if (room != null && room.holds(piece.x, piece.y - 1, piece.z))
                continue;
            if (chunk.getBlockState(cursor.set(piece.x, piece.y - 1, piece.z)).isAir())
                chunk.setBlockState(cursor, GRAVEL, false);
        }
        Block station = BuiltInRegistries.BLOCK.get(STATION);
        for (CreateTrackLayout.Stop stop : layout.stops)
            if (stop.x() >> 4 == at.x && stop.z() >> 4 == at.z)
                put(chunk, new BlockPos(stop.x(), stop.y(), stop.z()), station.defaultBlockState(), stationTag(context, null, stop));
    }

    /**
     * Where each of a subway line's Create trains stands at its halls (as built at its mark, or arrived there): for
     * each stop {the hall's station chunk x, z, 1 along x (else 0), the track's place across, the lowest and highest
     * block along the hall the train covers}, with as many carriages as {@code carriages} asks and the platform holds.
     * For the self-test: two lines' trains in one hall must not cover the same blocks of one track.
     */
    public static List<int[]> metroTrainSpans(MetroLine line, int carriages) {
        List<int[]> out = new ArrayList<>();
        CreateTrackLayout layout = line.loop ? null : CreateTrackLayout.ofMetro(line);
        if (layout == null)
            return out;
        int fits = carriages;
        for (CreateTrackLayout.Stop stop : layout.stops)
            if (stop.room() >= 0)
                fits = Math.min(fits, CreateTrains.carriagesIn(stop.room()));
        int length = CreateTrains.lengthOf(Math.max(1, fits));
        for (CreateTrackLayout.Stop stop : layout.stops) {
            MetroLine.Hall hall = line.halls.get(stop.end());
            int along = hall.alongX() ? stop.tx() : stop.tz(), sign = stop.positive() ? 1 : -1;
            // (the carriages stand from the block after the mark: CreateTrains.begin)
            int near = along + sign, far = along + sign * length;
            out.add(new int[] { hall.stationX(), hall.stationZ(), hall.alongX() ? 1 : 0, hall.alongX() ? stop.tz() & 15
                    : stop.tx() & 15, Math.min(near, far), Math.max(near, far), stop.room() });
        }
        return out;
    }

    @Override
    public String checkMetro(MetroLine line) {
        CreateTrackLayout layout = CreateTrackLayout.ofMetro(line), again = CreateTrackLayout.ofMetro(line);
        if (layout == null)
            return "no layout";
        if (again == null || !layout.pieces.keySet().equals(again.pieces.keySet()))
            return "laid out twice, two layouts";
        List<String> wrong = new ArrayList<>();
        int lone = 0, far = 0, unmarked = 0, cells = 0;
        for (List<MetroLine.Cell> t : line.tracks)
            cells += t.size();
        if (layout.pieces.size() != cells)
            wrong.add(layout.pieces.size() + " track blocks for " + cells + " cells");
        for (CreateTrackLayout.Piece p : layout.pieces.values())
            for (CreateTrackLayout.Curve c : p.curves) {
                CreateTrackLayout.Piece q = layout.pieces.get(c.other().asLong());
                boolean back = false;
                if (q != null)
                    for (CreateTrackLayout.Curve r : q.curves)
                        back |= r.other().equals(p.pos()) && r.primary() != c.primary();
                if (!back)
                    lone++;
                // Create reads every column of a curve from its first end's block: none past the chunks beside it
                if (c.primary() && !MetroLine.keptBy(p.x, p.z, c.sx(), c.sz(), c.tx(), c.tz()))
                    far++;
            }
        for (CreateTrackLayout.Stop stop : layout.stops)
            if (!layout.pieces.containsKey(BlockPos.asLong(stop.tx(), stop.ty(), stop.tz())))
                unmarked++;
        if (lone > 0)
            wrong.add(lone + " curves kept at one end only");
        if (far > 0)
            wrong.add(far + " curves that reach past the chunks beside their first end");
        if (unmarked > 0)
            wrong.add(unmarked + " station blocks that mark no track block");
        if (!line.loop && layout.stops.size() != 2 * line.halls.size())
            wrong.add(layout.stops.size() + " station blocks for " + line.halls.size() + " halls");
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }

    @Override
    public void loadedMetro(ServerLevel level, MetroLine line) {
        if (level.dimension() != Level.OVERWORLD || !metroAsked.add(line.key))
            return;
        CreateTrackLayout layout = layout(line);
        if (layout != null)
            queue.add(new Job(level, null, layout, line.key));
    }

    @Override
    public boolean inHandMetro(MetroLine line) {
        return metroAsked.contains(line.key) && !handed.containsKey(line.key);
    }

    @Override
    public List<String> surveyMetro(ServerLevel level, CityWorldGenerator context, MetroLine line, java.nio.file.Path cells) {
        List<String> out = new ArrayList<>();
        CreateTrackLayout layout = layout(line);
        if (layout == null)
            return List.of("Create track " + line.key + ": no layout");
        StringBuilder file = new StringBuilder();
        for (int t = 0; t < layout.tracks.size(); t++)
            for (CreateTrackLayout.Piece piece : layout.tracks.get(t)) {
                file.append(String.format("track %d %d %d %d %s %s", t, piece.x, piece.y, piece.z, piece.shape, piece.turn()));
                for (CreateTrackLayout.Curve c : piece.curves)
                    file.append(String.format(java.util.Locale.ROOT, " curve %d %d %d %s %.3f %.3f %.3f %.3f %.3f %.3f",
                            c.other().getX(), c.other().getY(), c.other().getZ(), c.primary(), c.sx(), c.sy(), c.sz(), c.tx(),
                            c.ty(), c.tz()));
                file.append('\n');
            }
        for (List<CreateTrackLayout.Ballast> list : layout.ballast.values())
            for (CreateTrackLayout.Ballast b : list)
                file.append(String.format("ballast %d %d %d air%n", b.x(), b.y(), b.z()));
        for (CreateTrackLayout.Stop stop : layout.stops)
            file.append(String.format("station %d %d %d target %d %d %d %s end %d track %d id %s name %s%n", stop.x(), stop.y(),
                    stop.z(), stop.tx(), stop.ty(), stop.tz(), stop.positive(), stop.end(), stop.track(), stationId(stop),
                    stationName(context, null, stop)));
        try {
            if (cells != null)
                java.nio.file.Files.writeString(cells, file, java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            out.add("could not write " + cells + ": " + e);
        }
        out.add(String.format("Create track %s: %d tracks, %d track blocks, %d curves (%d between heights), the floor given "
                + "way at %d columns, %d station blocks; check: %s", line.key, layout.tracks.size(), layout.pieces.size(),
                layout.bends, layout.ramps, layout.ballast.values().stream().mapToInt(List::size).sum(), layout.stops.size(),
                java.util.Objects.requireNonNullElse(checkMetro(line), "sound")));
        Handed cost = handed.get(line.key);
        out.add(cost == null ? "Create graph: not handed to Create (" + (metroAsked.contains(line.key) ? "still in hand"
                : "no chunk of it has loaded") + ")"
                : cost.ticks() == 0 ? "Create graph: handed over in an earlier session, left as it is"
                : String.format("Create graph: handed over in %d calls over %d ticks, %.1f ms in all, the longest call %.1f ms",
                        cost.calls(), cost.ticks(), cost.millis(), cost.worst()));
        try {
            if (onRailAdded == null)
                reflect();
            for (int t = 0; t < layout.tracks.size(); t++)
                out.add("Create graph, track " + t + ": " + graphOf(layout.anchors.get(t)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            out.add("Create graph: could not be read: " + e);
        }
        if (!line.loop) {
            StringBuilder stops = new StringBuilder("Create stops:");
            for (CreateTrackLayout.Stop stop : layout.stops)
                stops.append(String.format(" track %d hall %d at %d,%d,%d %s, %d blocks of platform behind it;", stop.track(),
                        stop.end(), stop.tx(), stop.ty(), stop.tz(), stop.positive() ? "+" : "-", stop.room()));
            out.add(stops.toString());
            for (int t = 0; t < layout.tracks.size(); t++)
                out.add("Create train, track " + (t + 1) + ": " + trains.said(line.key, t + 1));
        }
        return out;
    }

    // --- the survey ---------------------------------------------------------------------------------------------------

    @Override
    public List<String> survey(ServerLevel level, CityWorldGenerator context, Railways railways, Railways.Link link,
            java.nio.file.Path cells) {
        List<String> out = new ArrayList<>();
        CreateTrackLayout layout = layout(link);
        if (layout == null)
            return out;
        int curved = 0;
        StringBuilder file = new StringBuilder();
        for (int t = 0; t < layout.tracks.size(); t++)
            for (CreateTrackLayout.Piece piece : layout.tracks.get(t)) {
                file.append(String.format("track %d %d %d %d %s %s", t, piece.x, piece.y, piece.z, piece.shape, piece.turn()));
                for (CreateTrackLayout.Curve c : piece.curves) {
                    file.append(String.format(java.util.Locale.ROOT, " curve %d %d %d %s %.3f %.3f %.3f %.3f %.3f %.3f",
                            c.other().getX(), c.other().getY(), c.other().getZ(), c.primary(), c.sx(), c.sy(), c.sz(),
                            c.tx(), c.ty(), c.tz()));
                    curved++;
                }
                file.append('\n');
            }
        for (List<CreateTrackLayout.Ballast> list : layout.ballast.values())
            for (CreateTrackLayout.Ballast b : list)
                file.append(String.format("ballast %d %d %d %s%n", b.x(), b.y(), b.z(),
                        b.how() == CreateTrackLayout.AIR ? "air" : b.how() == CreateTrackLayout.FILL ? "fill" : "slab"));
        for (CreateTrackLayout.Stop stop : layout.stops)
            file.append(String.format("station %d %d %d target %d %d %d %s end %d track %d id %s name %s%n", stop.x(), stop.y(),
                    stop.z(), stop.tx(), stop.ty(), stop.tz(), stop.positive(), stop.end(), stop.track(), stationId(stop),
                    stationName(context, link, stop)));
        try {
            java.nio.file.Files.writeString(cells, file);
        } catch (java.io.IOException e) {
            out.add("could not write " + cells + ": " + e);
        }
        out.add(String.format("Create track: %d tracks, %d track blocks, %.0f blocks of straight, %d bends, %d ramps, %d curve "
                + "ends; the bed taken out under the track at %d columns, made a slab at %d, a slab laid on it at %d; steps "
                + "moved off a bend %d; track blocks over the bed's height %d; %d station blocks", layout.tracks.size(),
                layout.pieces.size(), layout.length, layout.bends, layout.ramps, curved, layout.lowered, layout.slabs,
                layout.filled, layout.pushed, layout.raised, layout.stops.size()));
        Handed cost = handed.get(key(link));
        out.add(cost == null ? "Create graph: the line has not been handed to Create (" + (asked.contains(key(link))
                ? "still in hand" : "no chunk of it has loaded") + ")"
                : cost.ticks() == 0 ? "Create graph: handed over in an earlier session, left as it is"
                : String.format("Create graph: handed over in %d calls over %d ticks, %.1f ms in all, the longest call %.1f ms",
                        cost.calls(), cost.ticks(), cost.millis(), cost.worst()));
        try {
            if (onRailAdded == null)
                reflect();
            for (int t = 0; t < layout.tracks.size(); t++)
                out.add("Create graph, track " + t + ": " + graphOf(layout.anchors.get(t)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            out.add("Create graph: could not be read: " + e);
        }
        for (int t = 0; t < layout.tracks.size(); t++)
            out.add("Create train, track " + (t + 1) + ": " + trains.said(key(link), t + 1));
        return out;
    }

    private static Object call(Object o, String name, Object... args) throws ReflectiveOperationException {
        for (Method m : o.getClass().getMethods())
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                boolean fits = true;
                for (int i = 0; i < args.length; i++)
                    fits &= args[i] == null || m.getParameterTypes()[i].isInstance(args[i]);
                if (fits)
                    return m.invoke(o, args);
            }
        throw new NoSuchMethodException(o.getClass().getName() + "." + name);
    }

    /** One track's graph as Create holds it: its size, whether one end reaches the other, its stations. */
    private String graphOf(List<CreateTrackLayout.Anchor> anchors) throws ReflectiveOperationException {
        CreateTrackLayout.Anchor first = anchors.get(0), last = anchors.get(anchors.size() - 1);
        Object graph = graphAt(first.x(), first.y(), first.z());
        if (graph == null)
            return "no graph has a node at the line's first end";
        int missing = 0;
        Set<Object> graphs = new HashSet<>();
        for (CreateTrackLayout.Anchor a : anchors) {
            Object g = graphAt(a.x(), a.y(), a.z());
            if (g == null)
                missing++;
            else
                graphs.add(g);
        }
        Collection<?> locations = (Collection<?>) call(graph, "getNodes");
        Object nodeIn = nodeAt(graph, first), nodeOut = nodeAt(graph, last);
        int edges = 0, turns = 0, ends = 0;
        double length = 0;
        for (Object l : locations) {
            Object n = call(graph, "locateNode", l);
            Map<?, ?> from = (Map<?, ?>) call(graph, "getConnectionsFrom", n);
            if (from == null || from.size() <= 1)
                ends++;
            if (from != null)
                for (Object edge : from.values()) {
                    edges++;
                    if ((boolean) call(edge, "isTurn"))
                        turns++;
                    length += (double) call(edge, "getLength");
                }
        }
        boolean through = false;
        int reached = 0;
        if (nodeIn != null) {
            Set<Object> seen = new HashSet<>();
            ArrayDeque<Object> open = new ArrayDeque<>();
            open.add(nodeIn);
            seen.add(nodeIn);
            while (!open.isEmpty()) {
                Object n = open.poll();
                reached++;
                through |= n == nodeOut;
                Map<?, ?> from = (Map<?, ?>) call(graph, "getConnectionsFrom", n);
                if (from != null)
                    for (Object next : from.keySet())
                        if (seen.add(next))
                            open.add(next);
            }
        }
        List<String> stations = new ArrayList<>();
        Object type = Class.forName("com.simibubi.create.content.trains.graph.EdgePointType").getField("STATION").get(null);
        for (Object point : (Collection<?>) call(graph, "getPoints", type))
            stations.add(point.getClass().getField("name").get(point) + " " + call(point, "getId"));
        Collections.sort(stations);
        return String.format("graph %s: %d nodes, %d edges (%d curves), %.1f blocks, %d dead ends; the %d places a node is "
                + "expected: %d without one, in %d graphs; from the first end %d nodes are reached, the far end %s; stations %s",
                graph.getClass().getField("id").get(graph), locations.size(), edges / 2, turns / 2, length / 2, ends,
                anchors.size(), missing, graphs.size(), reached, through ? "among them" : "NOT among them", stations);
    }

    private Object nodeAt(Object graph, CreateTrackLayout.Anchor a) throws ReflectiveOperationException {
        Object at = nodeIn.invoke(nodeLocation.newInstance(new Vec3(a.x(), a.y(), a.z())), Level.OVERWORLD);
        return call(graph, "locateNode", at);
    }
}
