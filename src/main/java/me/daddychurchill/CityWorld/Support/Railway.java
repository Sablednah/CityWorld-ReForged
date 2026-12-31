package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ProtoChunk;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.ShiftedRegion;

/**
 * The railway kit: what the subway lays its track from, and what it does for the train mods a player may have
 * (GitHub issue #7, 2026-11-14; see TRAINS-PLAN.md). Everything here is a pool or a check, and every pool ships
 * holding only optional entries, so a world without those mods lays the vanilla rails it always did.
 *
 * <ul>
 * <li><b>Track.</b> {@code #cityworld:fittings/rail} for plain track, {@code fittings/rail_booster} for the powered
 *     lengths, {@code fittings/rail_ruined} for a ruin's track, {@code fittings/rail_buffer_stop} for the end of a
 *     dead-end platform, {@code fittings/rail_stop} for the one length of each platform track a train waits on.
 *     Railcraft Reborn supplies all five (reinforced, booster, abandoned, buffer stop, delayed locking track). One
 *     block per pool per world: the first by id, so a pack that lists two gets one, the same everywhere.</li>
 * <li><b>Stops.</b> Improvement Minecarts stops a train over a lapis block under a rail (a gold block: a terminus,
 *     where it waits, reverses and leaves) and announces the first line of a sign beside that rail. With the mod
 *     installed, as a mod or as a datapack, each platform track gets its stop and a sign with the station's name.</li>
 * <li><b>The electric line.</b> With {@code #cityworld:fittings/rail_electric} filled (Railcraft Reborn's electric
 *     track) and {@code subways.electric} on, a line that is not a ruin is laid all in electric track
 *     ({@code rail_electric}, {@code rail_electric_booster}, {@code rail_electric_buffer_stop},
 *     {@code rail_electric_stop}), and each station hall has a {@code fittings/rail_battery} at the foot of its middle
 *     pillars, one against each track, which the city keeps charged ({@link Substations}). A station may have an
 *     electric locomotive ({@code #cityworld:subway/electric_locomotive}) waiting, shut down, for a player to start.</li>
 * <li><b>Parked trains.</b> {@code #cityworld:subway/locomotive} and {@code #cityworld:subway/carriage} (entity type
 *     tags): a locomotive and carriages behind it, stood on one platform track of a station. Choo Choo supplies
 *     both, and its trains are coupled once they are loaded ({@link TrainCouplings}).</li>
 * </ul>
 */
public final class Railway {

    private Railway() {
    }

    public static final TagKey<net.minecraft.world.entity.EntityType<?>> LOCOMOTIVE = entityTag("cityworld:subway/locomotive");
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> CARRIAGE = entityTag("cityworld:subway/carriage");
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> ELECTRIC_LOCOMOTIVE = entityTag("cityworld:subway/electric_locomotive");
    /**
     * A railway's own trains (8.2): {@code #cityworld:railway/locomotive} and {@code railway/carriage}, for a pack
     * whose trains above ground are not the subway's. While the locomotive pool is empty a railway parks what the
     * subway does, as every railway did before.
     */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> RAILWAY_LOCOMOTIVE = entityTag("cityworld:railway/locomotive");
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> RAILWAY_CARRIAGE = entityTag("cityworld:railway/carriage");

    private static TagKey<net.minecraft.world.entity.EntityType<?>> entityTag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(id));
    }

    // ---- track ---------------------------------------------------------------------------------

    private static Material first(TagKey<net.minecraft.world.level.block.Block> tag) {
        List<Material> pool = MaterialTags.resolve(tag);
        return pool.isEmpty() ? null : pool.get(0);
    }

    // ---- the subway's own track and trains ------------------------------------------------------------

    private static final ThreadLocal<Boolean> SUBWAY = ThreadLocal.withInitial(() -> false);

    /**
     * Runs {@code draw} as the subway's: the track pickers below read the subway's own pools first
     * ({@code #cityworld:fittings/subway_rail*}), and a parked train comes from the subway's pools and not the
     * railways'. Everything else that lays track is a railway.
     */
    public static void inSubway(Runnable draw) {
        boolean was = SUBWAY.get();
        SUBWAY.set(true);
        try {
            draw.run();
        } finally {
            SUBWAY.set(was);
        }
    }

    /** Whether the drawing in hand is the subway's ({@link #inSubway}). */
    public static boolean subway() {
        return SUBWAY.get();
    }

    // ---- the electric line ---------------------------------------------------------------------------

    private static final ThreadLocal<Boolean> ELECTRIC = ThreadLocal.withInitial(() -> false);

    /** Whether this world's subway is electric where it is not a ruin: the setting, and a track to lay. */
    public static boolean electricLine(CityWorldGenerator generator) {
        return generator.getSettings().electricSubways && !generator.isApocalypseStyle()
                && first(MaterialTags.FITTINGS_RAIL_ELECTRIC) != null;
    }

    /** Runs {@code draw} with every track picker below answering from the electric pools. */
    public static void electrified(boolean electric, Runnable draw) {
        if (!electric) {
            draw.run();
            return;
        }
        boolean was = ELECTRIC.get();
        ELECTRIC.set(true);
        try {
            draw.run();
        } finally {
            ELECTRIC.set(was);
        }
    }

    /** Whether the drawing in hand is an electric line's ({@link #electrified}). */
    public static boolean electric() {
        return ELECTRIC.get();
    }

    /** A station's battery, or null: none in the pool, or this is not an electric line. */
    public static Material battery() {
        return electric() ? first(MaterialTags.FITTINGS_RAIL_BATTERY) : null;
    }

    // An electric line lays nothing but electric track along its length: one plain rail splits the charge network
    // there, and everything past it is dead (1.20.1's Railcraft has no electric locking track, for one). A piece the
    // electric pools lack is plain electric track, or for a stop no stop at all; only a buffer stop, at the end of
    // the line, may fall back to the plain one.

    /**
     * Plain track: the pool's, else vanilla rail. A ruin takes its own pool first, an electric line its own, and
     * the subway its own where a pack has given it one.
     */
    public static Material track(boolean ruined) {
        if (!ruined && electric()) {
            Material e = first(MaterialTags.FITTINGS_RAIL_ELECTRIC);
            if (e != null)
                return e;
        }
        Material m = ruined ? first(MaterialTags.FITTINGS_RAIL_RUINED) : null;
        if (m == null && subway())
            m = first(MaterialTags.FITTINGS_SUBWAY_RAIL);
        if (m == null)
            m = first(MaterialTags.FITTINGS_RAIL);
        return m == null ? Material.RAIL : m;
    }

    /** What the rails lie on: the pool's ({@code #cityworld:rail/bed}, a look's copy first), else gravel. */
    public static Material bed() {
        Material m = first(MaterialTags.RAIL_BED);
        return m == null ? Material.GRAVEL : m;
    }

    /** A powered length: the pool's, else vanilla powered rail. Laid over a redstone block either way. */
    public static Material booster() {
        if (electric()) {
            Material e = first(MaterialTags.FITTINGS_RAIL_ELECTRIC_BOOSTER);
            return e != null ? e : track(false);
        }
        Material m = subway() ? first(MaterialTags.FITTINGS_SUBWAY_RAIL_BOOSTER) : null;
        if (m == null)
            m = first(MaterialTags.FITTINGS_RAIL_BOOSTER);
        return m == null ? Material.POWERED_RAIL : m;
    }

    /** The end of a dead-end platform track, or null: the vanilla end is an iron block across the rail. */
    public static Material bufferStop() {
        Material e = electric() ? first(MaterialTags.FITTINGS_RAIL_ELECTRIC_BUFFER_STOP) : null;
        if (e == null && subway())
            e = first(MaterialTags.FITTINGS_SUBWAY_RAIL_BUFFER_STOP);
        return e != null ? e : first(MaterialTags.FITTINGS_RAIL_BUFFER_STOP);
    }

    /** The length of platform track a train waits on, or null (Railcraft's delayed locking track). */
    public static Material platformStop() {
        if (electric())
            return first(MaterialTags.FITTINGS_RAIL_ELECTRIC_STOP);
        Material m = subway() ? first(MaterialTags.FITTINGS_SUBWAY_RAIL_STOP) : null;
        return m != null ? m : first(MaterialTags.FITTINGS_RAIL_STOP);
    }

    // ---- Improvement Minecarts -------------------------------------------------------------------

    /** The block under a platform's stop rail (Improvement Minecarts' default station block), and a terminus's. */
    public static final Material STOP_BLOCK = Material.LAPIS_BLOCK;
    public static final Material TERMINUS_BLOCK = Material.GOLD_BLOCK;

    /**
     * (8.2) The block under a station's stop rail and a terminus's: the first of
     * {@code #cityworld:fittings/rail_stop_marker} / {@code rail_terminus_marker} where a pack names one (a train
     * mod whose trains stop by the block under the rail), else Improvement Minecarts' lapis and gold. A pack that
     * names a stop marker has its stops marked without Improvement Minecarts ({@link #marksStops(boolean)}).
     */
    public static Material stopBlock() {
        Material m = first(MaterialTags.FITTINGS_RAIL_STOP_MARKER);
        return m != null ? m : STOP_BLOCK;
    }

    public static Material terminusBlock() {
        Material m = first(MaterialTags.FITTINGS_RAIL_TERMINUS_MARKER);
        return m != null ? m : TERMINUS_BLOCK;
    }

    /** Whether a block is a stop's or a terminus's marker, as this world lays them. */
    public static boolean isStopMarker(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK) || state.is(net.minecraft.world.level.block.Blocks.LAPIS_BLOCK)
                || state.is(stopBlock().getBlockState().getBlock())
                || state.is(terminusBlock().getBlockState().getBlock());
    }

    /**
     * The rail over a stop block: vanilla's (what Improvement Minecarts reads over its lapis and gold), or an
     * electric line's own track (in the mod's rails tag, see above), or, where a pack names the marker, the line's
     * own track: its trains read the marker, and a vanilla rail there was a break in a pack's guideway at every stop.
     */
    public static Material stopRail() {
        if (electric() || first(MaterialTags.FITTINGS_RAIL_STOP_MARKER) != null
                || first(MaterialTags.FITTINGS_RAIL_TERMINUS_MARKER) != null)
            return track(false);
        return Material.RAIL;
    }

    private static final java.util.Map<MinecraftServer, Boolean> STOPS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Whether this world marks its stations' stops: the setting is on and Improvement Minecarts is there — as a
     * mod jar (its mod id) or as a world datapack (its tick function), since it ships as both. Asked per station,
     * answered once per server.
     */
    public static boolean marksStops(CityWorldGenerator generator) {
        return marksStops(generator.getSettings().subwayStops);
    }

    /**
     * As {@link #marksStops(CityWorldGenerator)} for a rail system's own setting (the mainline's
     * {@code cities.railways.stops}).
     */
    public static boolean marksStops(boolean setting) {
        if (!setting)
            return false;
        if (first(MaterialTags.FITTINGS_RAIL_STOP_MARKER) != null)
            return true; // (8.2) a pack's own marker: its trains stop by it
        if (net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("improvement_minecarts"))
            return true;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null)
            return false;
        return STOPS.computeIfAbsent(server, s -> {
            try {
                return s.getFunctions().get(ResourceLocation.fromNamespaceAndPath("improvement_minecarts", "tick")).isPresent();
            } catch (RuntimeException e) {
                return false;
            }
        });
    }

    // ---- parked trains --------------------------------------------------------------------------

    private static final java.util.Map<String, TagKey<net.minecraft.world.entity.EntityType<?>>> LOOK_TAGS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A train pool as the world in hand sees it: the look's own copy where it names anything
     * ({@code #cityworld:look/<look>/subway/locomotive}, as a block pool has one), else the pool itself. So a
     * pack's trains stand in its own worlds only.
     */
    private static List<net.minecraft.world.entity.EntityType<?>> types(TagKey<net.minecraft.world.entity.EntityType<?>> tag) {
        String look = MaterialTags.currentLook();
        if (look != null) {
            var own = listed(LOOK_TAGS.computeIfAbsent("cityworld:look/" + look + "/" + tag.location().getPath(),
                    Railway::entityTag));
            if (!own.isEmpty())
                return own;
        }
        return listed(tag);
    }

    private static List<net.minecraft.world.entity.EntityType<?>> listed(TagKey<net.minecraft.world.entity.EntityType<?>> tag) {
        List<net.minecraft.world.entity.EntityType<?>> out = new ArrayList<>();
        for (Holder<net.minecraft.world.entity.EntityType<?>> h : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag))
            out.add(h.value());
        out.sort(java.util.Comparator.comparing(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()));
        return out;
    }

    /** Whether there is a train to park: a locomotive at least (an electric one, on an electric line). */
    public static boolean anyTrain() {
        return !locomotives().isEmpty() || electricTrain();
    }

    /** Whether a railway (not the subway) has train pools of its own in the world in hand. */
    private static boolean railwayTrains() {
        return !subway() && !types(RAILWAY_LOCOMOTIVE).isEmpty();
    }

    /** The locomotives to draw from here: a railway's own where it has any, else the subway's. */
    private static List<net.minecraft.world.entity.EntityType<?>> locomotives() {
        return types(railwayTrains() ? RAILWAY_LOCOMOTIVE : LOCOMOTIVE);
    }

    /** The carriages that go with {@link #locomotives}: of the same pools, so a train is of one make. */
    private static List<net.minecraft.world.entity.EntityType<?>> carriages() {
        return types(railwayTrains() ? RAILWAY_CARRIAGE : CARRIAGE);
    }

    /** Whether an electric locomotive could be parked here: on an electric line, with one in the pool. */
    public static boolean electricTrain() {
        return electric() && !types(ELECTRIC_LOCOMOTIVE).isEmpty();
    }

    /** The scoreboard tag a parked vehicle carries naming the vehicle it couples to, ahead of it in the train. */
    public static final String COUPLE_TAG = "cityworld.couple:";

    /**
     * Centre-to-centre spacing of parked vehicles, in blocks: Choo Choo's resting gap (a coupled locomotive and
     * carriage settle 3.33 apart, two carriages 3.29). At 3.0 their buffers start too close and Choo Choo shoves the
     * carriages apart before they are coupled: free, they rolled off, and one that went over 3 blocks from its
     * neighbour's hook broke the chain (measured on a subway station: 0.08 and 0.18 a tick at 3.0, none at 3.35).
     */
    public static final double SPACING = Double.parseDouble(System.getProperty("cityworld.train.spacing", "3.35"));

    /**
     * Stands a train on one track: a locomotive at {@code (x, z)} (world block coordinates of its rail) facing
     * {@code (dx, dz)} (a unit step along the track), then up to {@code carriages} carriages behind it, each
     * spaced along the track and tagged with the one ahead so {@link TrainCouplings} joins them when they load.
     * {@code room} is how many blocks of track lie behind the locomotive's rail. False when there is no
     * locomotive in the pool, or the chunk is not the one being generated.
     */
    public static boolean parkTrain(LevelAccessor level, int x, int railY, int z, int dx, int dz, int carriages,
            int room, Odds odds, boolean stands) {
        var access = level.getChunk(x >> 4, z >> 4);
        return parkTrain(access, ShiftedRegion.shiftOf(level), x, railY, z, dx, dz, carriages, room, odds, stands);
    }

    /**
     * As above, into the chunk being made (its blocks laid at {@code shift} over the coordinates given: a lifted city's,
     * else 0). A carriage standing past the chunk's edge is saved with it and goes to its own chunk when loaded.
     *
     * @param stands it has nobody to drive it and stays where it is (a ruined place's: owner, 2026-12-29, "have then in
     *               stations still - but not moving"). A train that would set off by itself, the City Kit's and
     *               Cyberpunk's, is told so by the mark it keeps its own mode in; whoever gets in can still drive it.
     */
    public static boolean parkTrain(net.minecraft.world.level.chunk.ChunkAccess access, int shift, int x, int railY, int z,
            int dx, int dz, int carriages, int room, Odds odds, boolean stands) {
        List<net.minecraft.world.entity.EntityType<?>> locos = locomotives(), cars = carriages();
        // an electric line parks an electric locomotive, alone (it couples nothing of Choo Choo's); with both kinds
        // in the pools a coin picks, so a world with only one kind takes no new draw
        boolean electricLoco = electricTrain() && (locos.isEmpty() || odds.flipCoin());
        if (electricLoco) {
            locos = types(ELECTRIC_LOCOMOTIVE);
            cars = List.of();
        }
        if (locos.isEmpty())
            return false;
        if (!(access instanceof ProtoChunk chunk) || access instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
            return false;
        double y = railY + 0.0625 + shift;
        // a Railcraft locomotive pushes along (cos yaw, sin yaw), a minecart's own yaw (0 east, 90 south): one saved
        // with a mob's yaw stood across its track and never moved (measured); Choo Choo heads by ForwardX/Z below
        float yaw = electricLoco ? (float) Math.toDegrees(Math.atan2(dz, dx))
                : (float) Math.toDegrees(Math.atan2(-dx, dz)); // vanilla: 0 south, 90 west
        UUID ahead = null;
        int n = cars.isEmpty() ? 0 : Math.min(carriages, (int) Math.floor(room / SPACING));
        for (int i = 0; i <= n; i++) {
            var type = i == 0 ? locos.get(odds.getRandomInt(locos.size())) : cars.get(odds.getRandomInt(cars.size()));
            double cx = x + 0.5 - dx * SPACING * i, cz = z + 0.5 - dz * SPACING * i;
            UUID id = new UUID(odds.getRandomLong(), odds.getRandomLong());
            CompoundTag tag = new CompoundTag();
            tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(cx));
            pos.add(DoubleTag.valueOf(y));
            pos.add(DoubleTag.valueOf(cz));
            tag.put("Pos", pos);
            ListTag motion = new ListTag();
            for (int k = 0; k < 3; k++)
                motion.add(DoubleTag.valueOf(0));
            tag.put("Motion", motion);
            ListTag rotation = new ListTag();
            rotation.add(FloatTag.valueOf(yaw));
            rotation.add(FloatTag.valueOf(0f));
            tag.put("Rotation", rotation);
            tag.putIntArray("UUID", UUIDUtil.uuidToIntArray(id));
            // Choo Choo keeps headings of its own: the locomotive's as a vector, a carriage's as its "nose" yaw
            // (degrees of atan2(z, x): 0 is +x). A carriage left at its default nose lies east-west whatever its
            // track, so on a north-south line its ends stood beside its neighbours' and it never coupled.
            tag.putDouble("ForwardX", dx);
            tag.putDouble("ForwardZ", dz);
            // a locomotive reads its heading from its engine's own compound, not the top level: with none there it
            // took the rail's (west on an east-west track, north on a north-south one), so a train parked facing
            // east or south stood backwards, and one coupled before it turned broke its chain (seen in a player's
            // world: every chain dropped lay at an east-facing engine)
            CompoundTag engine = new CompoundTag();
            engine.putDouble("ForwardX", dx);
            engine.putDouble("ForwardZ", dz);
            tag.put("ChooChooEngine", engine);
            tag.putFloat("PassengerNose", (float) Math.toDegrees(Math.atan2(dz, dx)));
            if (stands)
                tag.putBoolean("Automatic", false);
            tag.putInt("TwoSeatVersion", 1); // with a nose and no version, Choo Choo takes it for an old one-seat save
                                             // and swaps the carriage for its single cart
            if (ahead != null) {
                ListTag tags = new ListTag();
                tags.add(StringTag.valueOf(COUPLE_TAG + ahead));
                tag.put("Tags", tags);
            }
            chunk.addEntity(tag);
            ahead = id;
        }
        return true;
    }
}
