package me.daddychurchill.CityWorld.integration;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * The trains of a line laid in Create's track ({@link CreateTrack}): on each track, once its home station's ground is
 * loaded (a player near it), a train is built on the platform and put together by that station as a player's would be
 * ({@code StationBlockEntity.assemble}): carriages of train casing on two bogeys each, seats, and a controls block at
 * each end, facing into the train, so it can be driven either way. A track run to a timetable has a lit blaze burner
 * behind each controls block (Create runs a schedule only with a conductor there) and its train given a schedule (to
 * each of the track's stations in turn and back, waiting {@code cities.railways.create.dwell} seconds at each); a
 * track kept for a driver has a seat there and its train standing at the platform with no schedule.
 * <p>Each track's train is built once in a world's life ({@code data/cityworld_tracks.json}, "built"), and only on a
 * line handed to Create with its trains ("trains"): a line an earlier build handed over gets none.
 * <p>No Create class is named here: the blocks are found by id, and the few calls into Create are by reflection, from
 * the server thread, in a chunk that is loaded.
 */
final class CreateTrains {

    /**
     * A train wanted: the line's key, the track (from 1), the station it is built at, the stations it runs to; its
     * carriages (0: {@code cities.railways.create.carriages}); and its name in the world's record of trains built
     * ({@code built}: the line's key and the track; for a run of CityWorld's own land the run's, so a run's stations are
     * each a place its one train may be built, and the first whose ground loads has it).
     */
    record Want(ServerLevel level, String key, int track, int service, BlockPos station, List<String> calls, String line,
            int carriages, String built) {

        Want(ServerLevel level, String key, int track, int service, BlockPos station, List<String> calls, String line) {
            this(level, key, track, service, station, calls, line, 0, key + "#" + track);
        }

        String builtKey() {
            return built;
        }

        /** One wanted train at one place: the same train may be wanted at each of its run's stations. */
        String where() {
            return built + "@" + station.toShortString();
        }
    }

    static final int TIMETABLE = 1, DRIVE = 2;
    /**
     * A carriage: seven blocks, a bogey under each end (Create wants the front bogey of the train on the block next to
     * the station's mark); two blocks between two carriages (Create wants three from bogey to bogey).
     */
    private static final int CARRIAGE = 7, GAP = 2;
    /** Ticks between the blocks being stood and the station putting them together (Create reads them a tick later). */
    private static final int SETTLE = 10;
    /** How many of the trains wanted are looked at a second, at most. */
    private static final int LOOKS = 64;
    private static final UUID OWNER = UUID.nameUUIDFromBytes("cityworld:railways".getBytes(StandardCharsets.UTF_8));

    private final ConcurrentLinkedQueue<Want> wanted = new ConcurrentLinkedQueue<>();
    private final Set<String> queued = ConcurrentHashMap.newKeySet(), failed = ConcurrentHashMap.newKeySet(),
            retried = ConcurrentHashMap.newKeySet();
    private final Map<String, String> said = new ConcurrentHashMap<>();
    private Want building;
    private List<BlockPos> stood;
    private long due, ticks;

    static int serviceOf(CityWorldSettingsData.Railways.Trains trains, int number) {
        return serviceOf(trains.service(), number);
    }

    /** As {@link #serviceOf(CityWorldSettingsData.Railways.Trains, int)}, by the setting's word. */
    static int serviceOf(String service, int number) {
        return switch (service) {
            case CityWorldSettingsData.Railways.Trains.SERVICE_NONE -> 0;
            case CityWorldSettingsData.Railways.Trains.SERVICE_TIMETABLE -> TIMETABLE;
            case CityWorldSettingsData.Railways.Trains.SERVICE_DRIVE -> DRIVE;
            default -> number % 2 == 1 ? DRIVE : TIMETABLE;
        };
    }

    /** A train's length in blocks, of {@code carriages} carriages. */
    static int lengthOf(int carriages) {
        return carriages * CARRIAGE + (carriages - 1) * GAP;
    }

    /** How many carriages a platform holds past its mark ({@code room} blocks of track), at least one. */
    static int carriagesIn(int room) {
        return Math.max(1, (room + GAP) / (CARRIAGE + GAP));
    }

    void want(Want want) {
        if (want.service() == 0 || TrackKits.built(want.builtKey()) || !queued.add(want.where()))
            return;
        queued.add(want.builtKey());
        wanted.add(want);
    }

    /** For the survey: what became of a track's train. */
    String said(String key, int track) {
        String builtKey = key + "#" + track;
        String s = said.get(builtKey);
        if (s != null)
            return s;
        if (TrackKits.built(builtKey))
            return "built in an earlier session";
        for (Want w : wanted)
            if (w.builtKey().equals(builtKey) || w.key().equals(key) && w.track() == track)
                return "waiting for its station's ground to load (the station at " + w.station().toShortString() + ")";
        return queued.contains(builtKey) ? "waiting for its station's ground to load" : "none wanted";
    }

    void clear() {
        wanted.clear();
        queued.clear();
        failed.clear();
        retried.clear();
        said.clear();
        building = null;
        stood = null;
    }

    // --- Create, by reflection ---------------------------------------------------------------------------------------

    private boolean reflected;
    private Class<?> stationClass;
    private Method getStation, getAssemblyDirection, assemble, getGlobalPosition, setSchedule, getData;
    private Field edgePoint, trains, runtime, trainName, lastException;
    private Constructor<?> glue, destination, delay, entry, schedule;
    private Field entryInstruction, entryConditions, entries, cyclic;

    private void reflect() throws ReflectiveOperationException {
        if (reflected)
            return;
        stationClass = Class.forName("com.simibubi.create.content.trains.station.StationBlockEntity");
        getStation = stationClass.getMethod("getStation");
        getAssemblyDirection = stationClass.getMethod("getAssemblyDirection");
        assemble = stationClass.getMethod("assemble", UUID.class);
        edgePoint = stationClass.getField("edgePoint");
        lastException = stationClass.getDeclaredField("lastException");
        lastException.setAccessible(true);
        getGlobalPosition = Class.forName("com.simibubi.create.content.trains.track.TrackTargetingBehaviour")
                .getMethod("getGlobalPosition");
        Object manager = Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null);
        trains = manager.getClass().getField("trains");
        Class<?> train = Class.forName("com.simibubi.create.content.trains.entity.Train");
        runtime = train.getField("runtime");
        trainName = train.getField("name");
        Class<?> scheduleClass = Class.forName("com.simibubi.create.content.trains.schedule.Schedule");
        setSchedule = Class.forName("com.simibubi.create.content.trains.schedule.ScheduleRuntime").getMethod("setSchedule",
                scheduleClass, boolean.class);
        getData = Class.forName("com.simibubi.create.content.trains.schedule.ScheduleDataEntry").getMethod("getData");
        destination = Class.forName("com.simibubi.create.content.trains.schedule.destination.DestinationInstruction")
                .getConstructor();
        delay = Class.forName("com.simibubi.create.content.trains.schedule.condition.ScheduledDelay").getConstructor();
        // (this line's Create has neither class's full constructor: made empty and filled)
        Class<?> entryClass = Class.forName("com.simibubi.create.content.trains.schedule.ScheduleEntry");
        entry = entryClass.getConstructor();
        entryInstruction = entryClass.getField("instruction");
        entryConditions = entryClass.getField("conditions");
        schedule = scheduleClass.getConstructor();
        entries = scheduleClass.getField("entries");
        cyclic = scheduleClass.getField("cyclic");
        glue = Class.forName("com.simibubi.create.content.contraptions.glue.SuperGlueEntity").getConstructor(
                net.minecraft.world.level.Level.class, AABB.class);
        reflected = true;
    }

    private Map<?, ?> trains() throws ReflectiveOperationException {
        return (Map<?, ?>) trains.get(Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null));
    }

    /**
     * A blaze burner with its blaze in (its heat level, Create's {@code BlazeBurnerBlock.HEAT_LEVEL}, saved as "blaze",
     * not none: the one thing Create reads of a conductor), or null.
     */
    private static BlockState lit(BlockState burner) {
        if (burner == null)
            return null;
        try {
            Object heat = Class.forName("com.simibubi.create.content.processing.burner.BlazeBurnerBlock").getField("HEAT_LEVEL")
                    .get(null);
            if (heat instanceof Property<?> p && burner.hasProperty(p))
                return withValue(burner, p, "smouldering");
        } catch (ReflectiveOperationException | RuntimeException e) {
            // (no burner, then)
        }
        return null;
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> p, String name) {
        return p.getValue(name).map(v -> state.setValue(p, v)).orElse(null);
    }

    private static BlockState block(String id) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        return b == Blocks.AIR ? null : b.defaultBlockState();
    }

    // --- the work, a step a tick -------------------------------------------------------------------------------------

    void tick(MinecraftServer server, CityWorldSettingsData.Railways settings) {
        ticks++;
        try {
            if (building != null) {
                if (ticks >= due)
                    put(building, settings);
                return;
            }
            if (wanted.isEmpty() || ticks % 20 != 0)
                return;
            // a look a second down the trains wanted (up to LOOKS of them): one built already (at another of its run's
            // stations) is dropped, one whose station is not loaded waits its turn at the back (a station nobody has
            // gone near holds up nothing), and the first whose station is loaded and in Create's graph is begun
            reflect();
            for (int look = Math.min(LOOKS, wanted.size()); look > 0 && building == null; look--) {
                Want want = wanted.poll();
                if (want == null)
                    break;
                if (TrackKits.built(want.builtKey()))
                    continue;
                if (!loaded(want.level(), want.station()) || !begin(want))
                    wanted.add(want);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld: Create's trains are not as expected, none will be built: {}", e.toString());
            wanted.clear();
            building = null;
        }
    }

    private boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Stands the train's blocks on the platform where its station is loaded and in the graph; false to wait. */
    private boolean begin(Want want) throws ReflectiveOperationException {
        ServerLevel level = want.level();
        if (!loaded(level, want.station()))
            return false;
        BlockEntity be = level.getBlockEntity(want.station());
        if (be == null || !stationClass.isInstance(be)) {
            give(want, "no Create station at " + want.station().toShortString());
            return true;
        }
        if (getStation.invoke(be) == null)
            return false; // (not yet in the graph: it joins as its block entity first ticks)
        Direction dir = (Direction) getAssemblyDirection.invoke(be);
        BlockPos track = (BlockPos) getGlobalPosition.invoke(edgePoint.get(be));
        if (dir == null || track == null) {
            give(want, "the station has no direction to build in");
            return true;
        }
        CityWorldSettingsData.Railways.Create create = CityWorldSettingsData.Railways.Create.DEFAULT;
        var railways = railways(level);
        if (railways != null)
            create = railways.create();
        int carriages = want.carriages() > 0 ? want.carriages() : create.carriages();
        int length = carriages * CARRIAGE + (carriages - 1) * GAP;
        for (int k = 1; k <= length + 1; k++)
            if (!loaded(level, track.relative(dir, k)))
                return false;
        // the room: the two blocks over the track all along, clear
        for (int k = 1; k <= length; k++)
            for (int up = 1; up <= 2; up++) {
                BlockState there = level.getBlockState(track.relative(dir, k).above(up));
                if (!there.isAir()) {
                    give(want, "no room on the platform (" + there.getBlock() + " at " + track.relative(dir, k).above(up)
                            .toShortString() + ")");
                    return true;
                }
            }
        BlockState casing = block("create:railway_casing"), bogey = block("create:small_bogey"),
                controls = block("create:controls"), seat = block(want.service() == DRIVE ? "create:red_seat" : "create:blue_seat");
        // a train on a timetable runs only with a conductor at its controls: a lit blaze burner is one, and a block
        // (nothing to spawn, nothing to wander off)
        BlockState conductor = want.service() == DRIVE ? seat : lit(block("create:blaze_burner"));
        if (casing == null || bogey == null || controls == null || seat == null || conductor == null) {
            give(want, "Create has not the blocks of a train");
            return true;
        }
        bogey = bogey.setValue(BlockStateProperties.HORIZONTAL_AXIS, dir.getAxis());
        List<BlockPos> blocks = new ArrayList<>();
        for (int c = 0; c < carriages; c++) {
            int first = 1 + c * (CARRIAGE + GAP);
            for (int i = 0; i < CARRIAGE; i++) {
                BlockPos floor = track.relative(dir, first + i).above(), top = floor.above();
                boolean wheels = i == 0 || i == CARRIAGE - 1;
                level.setBlock(floor, wheels ? bogey : casing, 3);
                blocks.add(floor);
                // the controls at each end of the train face into it, toward the seat (or burner) behind them, as
                // a player places them; Create takes whoever sits there as the driver or the conductor
                boolean front = c == 0, back = c == carriages - 1;
                BlockState over = seat;
                if (front && i == 0)
                    over = controls.setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
                else if (back && i == CARRIAGE - 1)
                    over = controls.setValue(BlockStateProperties.HORIZONTAL_FACING, dir.getOpposite());
                else if (front && i == 1 || back && i == CARRIAGE - 2)
                    over = conductor;
                else if (i == 0 || i == CARRIAGE - 1)
                    over = casing;
                level.setBlock(top, over, 3);
                blocks.add(top);
            }
            // glue over the carriage, as a player would: every block of it goes with the bogeys
            BlockPos a = track.relative(dir, first).above(), b = track.relative(dir, first + CARRIAGE - 1).above(2);
            Entity g = (Entity) glue.newInstance(level, new AABB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1));
            level.addFreshEntity(g);
        }
        building = want;
        stood = blocks;
        due = ticks + SETTLE;
        return true;
    }

    private static CityWorldSettingsData.Railways railways(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator made))
            return null;
        var settings = made.getContext(level).getSettings();
        return settings.cities == null ? null : settings.cities.railways();
    }

    /** The station puts the train together; then its name and, on a timetable, its schedule. */
    private void put(Want want, CityWorldSettingsData.Railways settings) throws ReflectiveOperationException {
        building = null;
        ServerLevel level = want.level();
        BlockEntity be = level.getBlockEntity(want.station());
        Map<?, ?> all = trains();
        Set<Object> before = new HashSet<>(all.keySet());
        if (be != null && stationClass.isInstance(be))
            assemble.invoke(be, OWNER);
        Object train = null;
        for (Map.Entry<?, ?> e : trains().entrySet())
            if (!before.contains(e.getKey()))
                train = e.getValue();
        if (train == null) {
            Object why = be == null || !stationClass.isInstance(be) ? null : lastException.get(be);
            if (why != null)
                try {
                    why = ((Component) why.getClass().getField("component").get(why)).getString();
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // (its class name, then)
                }
            // nothing is left on the platform: the blocks and their glue are taken up again
            for (BlockPos pos : stood)
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            for (Entity g : level.getEntitiesOfClass(Entity.class, new AABB(stood.get(0)).inflate(CARRIAGE * 4)))
                if (g.getClass().getSimpleName().equals("SuperGlueEntity"))
                    g.discard();
            stood = null;
            // (no reason given: tried once more, later, as a player would)
            if (why == null && retried.add(want.where())) {
                wanted.add(want);
                return;
            }
            give(want, "Create's station could not put the train together" + (why == null ? "" : ": " + why));
            return;
        }
        stood = null;
        trainName.set(train, Component.literal(want.line() + (want.service() == DRIVE ? " (to drive)" : "")));
        String how = "to drive, at its platform";
        if (want.service() == TIMETABLE && want.calls().size() >= 2) {
            CityWorldSettingsData.Railways.Create create = settings == null ? CityWorldSettingsData.Railways.Create.DEFAULT
                    : settings.create();
            List<Object> calls = new ArrayList<>();
            List<String> stops = new ArrayList<>(want.calls());
            // there and back: A, B, C, B (and round again)
            for (int k = want.calls().size() - 2; k >= 1; k--)
                stops.add(want.calls().get(k));
            for (int k = 1; k <= stops.size(); k++) {
                Object to = destination.newInstance();
                ((net.minecraft.nbt.CompoundTag) getData.invoke(to)).putString("Text", stops.get(k % stops.size()));
                Object wait = delay.newInstance();
                net.minecraft.nbt.CompoundTag data = (net.minecraft.nbt.CompoundTag) getData.invoke(wait);
                data.putInt("Value", create.dwell());
                data.putInt("TimeUnit", 1); // (seconds)
                Object call = entry.newInstance();
                entryInstruction.set(call, to);
                entryConditions.set(call, new ArrayList<>(List.of(new ArrayList<>(List.of(wait)))));
                calls.add(call);
            }
            Object timetable = schedule.newInstance();
            entries.set(timetable, calls);
            cyclic.setBoolean(timetable, true);
            setSchedule.invoke(runtime.get(train), timetable, false);
            how = "on a timetable to " + String.join(", ", new LinkedHashSet<>(stops));
        }
        TrackKits.setBuilt(want.builtKey());
        give(want, "built (" + how + ")");
    }

    private void give(Want want, String what) {
        said.put(want.builtKey(), what);
        said.put(want.key() + "#" + want.track(), what + (want.builtKey().equals(want.key() + "#" + want.track()) ? ""
                : " (the train of the run " + want.builtKey() + ")"));
        if (!what.startsWith("built"))
            failed.add(want.builtKey());
        CityWorldMod.LOGGER.info("CityWorld: Create's train of the railway {} track {}: {}", want.key(), want.track(), what);
    }
}
