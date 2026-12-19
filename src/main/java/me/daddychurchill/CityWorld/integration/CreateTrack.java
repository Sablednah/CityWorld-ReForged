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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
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
final class CreateTrack implements TrackKit {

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
            boolean there = net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("create")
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

    private static CompoundTag at(BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        tag.put("Pos", NbtUtils.writeBlockPos(pos));
        return tag;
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

    private static String stationName(CityWorldGenerator context, Railways.Link link, int end) {
        var site = end == 0 ? link.a() : link.b();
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
        name.putString("Name", stationName(context, link, stop.end()));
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

    @Override
    public void tick(MinecraftServer server) {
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
                if (TrackKits.handed(job.link))
                    for (List<CreateTrackLayout.Anchor> anchors : job.layout.anchors)
                        any |= hasNode(anchors.get(0)) || hasNode(anchors.get(anchors.size() - 1));
                if (any) {
                    queue.poll();
                    handed.put(job.key, new Handed(0, 0, 0, 0));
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
            TrackKits.setHanded(job.link);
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
                String name = method.getName();
                boolean state = name.equals("getBlockState"), fluid = name.equals("getFluidState"),
                        entity = name.equals("getBlockEntity");
                CreateTrackLayout.Piece piece = state || fluid || entity ? job.layout.pieces.get(pos.asLong()) : null;
                boolean later = piece != null && piece.track == job.track && piece.index >= job.limit;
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
                                    stateOf(planned), tagOf(planned), level.registryAccess()));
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
                        b.how() == CreateTrackLayout.AIR ? "air" : b.how() == CreateTrackLayout.SLAB ? "slab" : "fill"));
        for (CreateTrackLayout.Stop stop : layout.stops)
            file.append(String.format("station %d %d %d target %d %d %d %s end %d track %d id %s name %s%n", stop.x(), stop.y(),
                    stop.z(), stop.tx(), stop.ty(), stop.tz(), stop.positive(), stop.end(), stop.track(), stationId(stop),
                    stationName(context, link, stop.end())));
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
