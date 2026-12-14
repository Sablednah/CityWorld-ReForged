package me.daddychurchill.CityWorld.worldgen;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import org.jetbrains.annotations.Nullable;

/**
 * The biome → ground-block map: what a biome's surface is made of.
 *
 * <p><b>Why a data map rather than more tags.</b> The ground tags
 * ({@code #cityworld:ground/gravel} and friends) map a biome onto one of a fixed set of <em>vanilla</em>
 * materials, which is fine until a mod's biome is defined by a block only that mod has. Biomes O'
 * Plenty's {@code lush_desert} wants its own orange sand, {@code wasteland} its dried salt,
 * {@code origin_valley} its own grass — none of which a tag named after a vanilla block can express.
 * The tags would force a stand-in and the biome would look approximately right forever.
 *
 * <p>A data map carries a <em>value</em> per biome, so the answer can be any block id at all,
 * including one CityWorld has never heard of. Entries live in
 * {@code data/<namespace>/data_maps/worldgen/biome/ground.json} and a pack can add or override any of
 * them.
 *
 * <p><b>Unknown biome keys are harmless</b> — a key is just an id and simply never matches — but an
 * unknown <em>block</em> id in the value would fail the file, so entries for a mod's blocks carry
 * {@code neoforge:conditions} on {@code mod_loaded}. That is the data-map equivalent of a tag's
 * {@code "required": false}, and it matters: a missing required reference takes the whole file with
 * it.
 */
public final class CityWorldDataMaps {

    private CityWorldDataMaps() {}

    /**
     * A biome's ground: the block at the surface, and optionally what sits under it.
     *
     * <p>{@code subsurface} is optional because most biomes want the sensible default (sand over
     * sandstone, podzol over dirt) and only a few care.
     */
    public record Ground(Block surface, Optional<Block> subsurface) {

        public static final Codec<Ground> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("surface").forGetter(Ground::surface),
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("subsurface").forGetter(Ground::subsurface)
        ).apply(i, Ground::new));
    }

    /**
     * Forge 1.20.1 has no data maps — they are a NeoForge feature — so the very same JSON is read by
     * a reload listener instead, one per directory, so any pack can still contribute entries. The
     * accessors below keep their signatures, so no caller can tell the difference.
     */
    private static volatile Map<ResourceLocation, Ground> GROUND_DATA = Map.of();

    /**
     * How a furniture block's {@code facing} relates to the way its front points, in degrees
     * clockwise — plus how many blocks the piece occupies.
     *
     * <p>The offset is needed because furniture mods disagree, and measurably so: Macaw's chair uses
     * {@code facing} for the direction the sitter looks, Macaw's <em>sofa</em> is 90° off that, and
     * Refurbished uses it for the direction the backrest points. A boolean "front or back?" cannot
     * express three conventions, and one mod contradicting itself (classic chair 0, modern chair 180)
     * rules out declaring it per mod.
     *
     * <p>{@code parts} marks bed-like two-block furniture (the Refurbished baths): {@code type=bottom}
     * at the anchor, {@code type=head} one cell along {@code facing}, both halves sharing the facing —
     * measured from {@code BathBlock.setPlacedBy}, and exactly the vanilla bed contract.
     */
    public record Facing(int facingOffset, int parts, List<Part> layout, Map<String, String> props,
            List<String> vary, String indexProperty, boolean reconnect, Optional<Top> top, int spread, double weight) {

        /** Every field but the weight (7.6): the shape of a declaration from 7.4. */
        public Facing(int facingOffset, int parts, List<Part> layout, Map<String, String> props, List<String> vary,
                String indexProperty, boolean reconnect, Optional<Top> top, int spread) {
            this(facingOffset, parts, layout, props, vary, indexProperty, reconnect, top, spread, 1.0);
        }

        /** Every field but the companion: the shape every declaration had before 7.4. */
        public Facing(int facingOffset, int parts, List<Part> layout, Map<String, String> props, List<String> vary,
                String indexProperty, boolean reconnect) {
            this(facingOffset, parts, layout, props, vary, indexProperty, reconnect, Optional.empty(), 0, 1.0);
        }

        public static final Codec<Facing> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("facingOffset", 0).forGetter(Facing::facingOffset),
                Codec.INT.optionalFieldOf("parts", 1).forGetter(Facing::parts),
                Part.CODEC.listOf().optionalFieldOf("layout", List.of()).forGetter(Facing::layout),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("props", Map.of())
                        .forGetter(Facing::props),
                Codec.STRING.listOf().optionalFieldOf("vary", List.of()).forGetter(Facing::vary),
                Codec.STRING.optionalFieldOf("indexProperty", "multi_block_index").forGetter(Facing::indexProperty),
                Codec.BOOL.optionalFieldOf("reconnect", false).forGetter(Facing::reconnect),
                Top.CODEC.optionalFieldOf("top").forGetter(Facing::top),
                // 7.4: how many cells the piece's model reaches round its own block, all ways (a rug drawn three by
                // three is 1): it is placed once where all those cells are free, never once a cell
                Codec.INT.optionalFieldOf("spread", 0).forGetter(Facing::spread),
                // 7.6: how often the piece is drawn beside the others of a pool it is in (a tag has no weights, so
                // a piece in six colours was six times as likely as a piece in one): 1 as any other, 0.25 a
                // quarter as often, 3 three times, 0 never. See MaterialTags.weighted.
                Codec.doubleRange(0.0, 100.0).optionalFieldOf("weight", 1.0).forGetter(Facing::weight)
        ).apply(i, Facing::new));

        /** The single-cell, undeclared piece. */
        public static final Facing NONE = new Facing(0, 1, List.of(), Map.of(), List.of(), "multi_block_index",
                false);

        /**
         * The cells this piece occupies, one per part, index {@code i} being the value the piece's
         * index property takes at that cell. Always at least the origin. A legacy {@code parts: 2}
         * declaration (the bed contract: {@code type=bottom} at the anchor, {@code type=head} one
         * cell along facing) is expressed as the same two-part layout.
         */
        public List<Part> cells() {
            if (!layout.isEmpty())
                return layout;
            if (parts == 2)
                return BED_CONTRACT;
            return List.of(Part.ORIGIN);
        }

        private static final List<Part> BED_CONTRACT = List.of(new Part(0, 0, 0, Map.of("type", "bottom")),
                new Part(0, 0, -1, Map.of("type", "head")));

        /** Whether this piece occupies more than one cell. */
        public boolean multiBlock() {
            return cells().size() > 1;
        }
    }

    /**
     * One cell of a multi-block piece, relative to its origin and to the piece's <em>own</em>
     * {@code facing} value: stand where {@code facing} points and look back at the piece —
     * {@code right} is on your right, {@code back} is away from you, {@code up} is up. Written this
     * way because the mods rotate their local layouts by {@code facing}, and so does CityWorld.
     * {@code props} are property values set on this cell only (a bed's {@code part=head}).
     */
    public record Part(int right, int up, int back, Map<String, String> props, Optional<Block> block, int turn) {

        /** A cell of the piece's own block: every layout before 7.4. */
        public Part(int right, int up, int back, Map<String, String> props) {
            this(right, up, back, props, Optional.empty(), 0);
        }

        public static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("right", 0).forGetter(Part::right),
                Codec.INT.optionalFieldOf("up", 0).forGetter(Part::up),
                Codec.INT.optionalFieldOf("back", 0).forGetter(Part::back),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("props", Map.of())
                        .forGetter(Part::props),
                // 7.4: a cell drawn in ANOTHER block, turned with the piece: a bed frame's mattress beside it, a
                // block car's back half behind its front (Yuushya builds both from two blocks)
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block").forGetter(Part::block),
                // 7.6: degrees clockwise (seen from above) that a cell of another block is turned from the piece.
                // Doomsday Decoration's back half of a car has its `facing` at the TAIL, its front half at the
                // nose: the back half is `"turn": 180`. Anything but a multiple of 90 is read as the nearest below.
                Codec.INT.optionalFieldOf("turn", 0).forGetter(Part::turn)
        ).apply(i, Part::new));

        public static final Part ORIGIN = new Part(0, 0, 0, Map.of());
    }

    /**
     * A piece's companion (7.4): the block that belongs in the cell above it, placed with it when that cell is
     * free — a water cooler's bottle, a lamp on its table, a pot on its stove. {@code props} are set on it and
     * {@code vary} chosen by position like the piece's own; {@code chance} is how often it is there, decided by
     * the cell's position, never by the lot's dice (so a pack that adds one changes nothing else in the room). It
     * turns with the piece.
     */
    public record Top(Block block, Map<String, String> props, List<String> vary, float chance) {

        public static final Codec<Top> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Top::block),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("props", Map.of())
                        .forGetter(Top::props),
                Codec.STRING.listOf().optionalFieldOf("vary", List.of()).forGetter(Top::vary),
                Codec.FLOAT.optionalFieldOf("chance", 1.0f).forGetter(Top::chance)
        ).apply(i, Top::new));
    }

    /**
     * How much room a piece takes, in cells along its own right/back/up axes, so a placer can pick
     * something that fits the space it has: a single block is 1×1×1, a vanilla bed 1 wide and 2
     * deep, a wardrobe 2 wide and 3 tall.
     */
    public record Footprint(int width, int depth, int height) {
        public static final Footprint SINGLE = new Footprint(1, 1, 1);

        public boolean fits(int maxWidth, int maxDepth, int maxHeight) {
            return width <= maxWidth && depth <= maxDepth && height <= maxHeight;
        }
    }

    private static volatile Map<ResourceLocation, Facing> FURNITURE_DATA = Map.of();

    /**
     * A block CityWorld places swapped for another, everywhere it draws (owner, 2026-10-04, from a player's comment:
     * iron, gold and copper blocks in buildings are free resources in a survival pack, and the colours were too much
     * for some). Ships empty; a pack adds entries — the "neutral palette" pack maps the valuable blocks and the bright
     * colours onto woods, stones, deepslate and terracotta. The replacement keeps every property the two blocks share
     * (a stair stays a stair facing the same way). {@code realms} limits an entry to some of overworld, nether and end
     * (all three when absent), so a pack can take netherrack out of overworld walls without touching the ruined
     * Nether's ground. Applied at the two block seams ({@code InitialBlocks}, {@code compat.Block}) and to schematics
     * (a placement processor in {@code Clipboard}); vanilla's own features are not CityWorld's to rewrite. Mirrors the NeoForge branches'
     * {@code cityworld:substitute} data map, read from the same JSON by the loader below.
     *
     * <p><b>A weighted mix</b> (6.14, a player's ask on GitHub issue #5): {@code with} may be a list of
     * {@code {"block": id, "weight": n}}, and each placed block takes one of them, picked by its world position — so
     * the same seed always builds the same mix, and a wall reads as a speckled blend rather than one swap. Three
     * shapes are accepted, so the shorthand a player reaches for first works too:
     * <pre>
     *   "minecraft:stone_bricks": { "with": "chipped:etched_stone_bricks", "realms": ["overworld"] }
     *   "minecraft:stone_bricks": "chipped:etched_stone_bricks"
     *   "minecraft:yellow_concrete": [ { "block": "minecraft:yellow_concrete", "weight": 50 },
     *                                  { "block": "chipped:smooth_yellow_concrete", "weight": 30 } ]
     * </pre>
     * {@code with} in the object form takes either a block id or such a list. A weight defaults to 1.
     */
    public record Substitute(List<Weighted> with, List<String> realms) {

        /** One choice in a weighted substitute. */
        public record Weighted(Block block, int weight) {
            public static final Codec<Weighted> CODEC = RecordCodecBuilder.create(i -> i.group(
                    BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Weighted::block),
                    Codec.intRange(1, 1_000_000).optionalFieldOf("weight", 1).forGetter(Weighted::weight)
            ).apply(i, Weighted::new));
        }

        /** A block id, or a non-empty weighted list. */
        private static final Codec<List<Weighted>> CHOICES = Codec.either(BuiltInRegistries.BLOCK.byNameCodec(),
                        Weighted.CODEC.listOf().flatXmap(Substitute::nonEmpty, Substitute::nonEmpty))
                .xmap(e -> e.map(b -> List.of(new Weighted(b, 1)), l -> l),
                        l -> l.size() == 1 && l.get(0).weight() == 1
                                ? com.mojang.datafixers.util.Either.left(l.get(0).block())
                                : com.mojang.datafixers.util.Either.right(l));

        // 1.20.1's DataFixerUpper has no Codec.validate
        private static com.mojang.serialization.DataResult<List<Weighted>> nonEmpty(List<Weighted> l) {
            return l.isEmpty() ? com.mojang.serialization.DataResult.error(() -> "an empty substitute list")
                    : com.mojang.serialization.DataResult.success(l);
        }

        private static final Codec<Substitute> FULL = RecordCodecBuilder.create(i -> i.group(
                CHOICES.fieldOf("with").forGetter(Substitute::with),
                Codec.STRING.listOf().optionalFieldOf("realms", List.of()).forGetter(Substitute::realms)
        ).apply(i, Substitute::new));

        /** The object form, or the bare shorthand (a block id or a weighted list) for every realm. */
        public static final Codec<Substitute> CODEC = Codec.either(FULL, CHOICES)
                .xmap(e -> e.map(f -> f, l -> new Substitute(l, List.of())),
                        com.mojang.datafixers.util.Either::left);

        /** The replacement for a block at {@code pos} (null: the first choice). */
        public Block pick(net.minecraft.core.BlockPos pos) {
            if (with.size() == 1 || pos == null)
                return with.get(0).block();
            int total = 0;
            for (Weighted w : with)
                total += w.weight();
            int roll = Math.floorMod(mix(pos.getX(), pos.getY(), pos.getZ()), total);
            for (Weighted w : with) {
                roll -= w.weight();
                if (roll < 0)
                    return w.block();
            }
            return with.get(with.size() - 1).block();
        }

        /** A well-spread hash of a position (SplitMix64's finaliser over the packed coordinates). */
        private static int mix(int x, int y, int z) {
            long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            return (int) (h ^ (h >>> 31));
        }

        public boolean appliesIn(me.daddychurchill.CityWorld.compat.Environment realm) {
            if (realms.isEmpty())
                return true;
            String name = switch (realm) {
            case NETHER -> "nether";
            case THE_END -> "end";
            default -> "overworld";
            };
            return realms.contains(name);
        }
    }

    private static volatile Map<ResourceLocation, Substitute> SUBSTITUTE_DATA = Map.of();

    /**
     * What a light becomes in a world with {@code includeWorkingLights} off (owner, 2026-10-09: the setting only ever
     * reached Ed's streetlights and tunnel glowstone, while every interior lantern, pool light and schematic lamp kept
     * burning). {@code with} replaces the block, keeping the properties the two share; {@code properties} then sets
     * named properties by their string value. Either may be absent. Ships the vanilla lights that have no off state
     * (glowstone to an unpowered redstone lamp, a lantern to the chain it would hang from, a torch to a burnt-out
     * redstone torch); anything with a {@code lit} property needs no entry, because {@link #substitute} puts out
     * every lit block in such a world — candles, campfires and most of Macaw's lights. Read through the reload
     * listener below, like the other maps on this line.
     */
    public record Unlit(Optional<Block> with, Map<String, String> properties) {

        public static final Codec<Unlit> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("with").forGetter(Unlit::with),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("properties", Map.of())
                        .forGetter(Unlit::properties)
        ).apply(i, Unlit::new));
    }

    private static volatile Map<ResourceLocation, Unlit> UNLIT_DATA = Map.of();

    /** {@code state} with its light put out: the pack's {@link Unlit} entry, then any {@code lit} property false. */
    public static net.minecraft.world.level.block.state.BlockState unlit(
            net.minecraft.world.level.block.state.BlockState state) {
        Unlit off = UNLIT_DATA.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (off != null) {
            if (off.with().isPresent())
                state = off.with().get().withPropertiesOf(state);
            for (var entry : off.properties().entrySet())
                state = withNamed(state, entry.getKey(), entry.getValue());
        }
        return withNamed(state, "lit", "false");
    }

    private static net.minecraft.world.level.block.state.BlockState withNamed(
            net.minecraft.world.level.block.state.BlockState state, String name, String value) {
        var property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : withParsed(state, property, value);
    }

    private static <T extends Comparable<T>> net.minecraft.world.level.block.state.BlockState withParsed(
            net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    /** Set while a lot with its own power draws; see {@link #ownPower}. */
    private static final ThreadLocal<Boolean> OWN_POWER = ThreadLocal.withInitial(() -> false);

    /**
     * Draw with the world's lights left burning, whatever {@code includeWorkingLights} says: for a place with its own
     * power (owner, 2026-10-10: "their generator still works" — the vault, which darkens floor by floor by itself).
     * Scoped to this thread, and a chunk is drawn on one thread, so it never reaches a neighbour.
     */
    public static void ownPower(Runnable draw) {
        boolean was = OWN_POWER.get();
        OWN_POWER.set(true);
        try {
            draw.run();
        } finally {
            OWN_POWER.set(was);
        }
    }

    /** Whether the drawing on this thread is inside {@link #ownPower}. */
    public static boolean hasOwnPower() {
        return OWN_POWER.get();
    }

    /**
     * Whether the world {@code level} belongs to keeps its lights burning — its {@code includeWorkingLights}, or
     * true for a level CityWorld does not generate. Reads the generator's cached context, never a chunk, so it is
     * safe from a decoration worker.
     */
    public static boolean lightsOn(net.minecraft.world.level.LevelAccessor level) {
        if (OWN_POWER.get())
            return true;
        if (level instanceof net.minecraft.world.level.ServerLevelAccessor server) {
            var serverLevel = server.getLevel();
            if (serverLevel.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city)
                return city.getContext(serverLevel).getSettings().includeWorkingLights;
        }
        return true;
    }

    /**
     * {@code state} as this world draws it at {@code pos} in {@code realm}: the pack's substitute (a weighted one picked
     * by {@code pos}), or itself — with every light put out first when {@code lightsOn} is false ({@link #unlit}).
     */
    public static net.minecraft.world.level.block.state.BlockState substitute(
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos,
            me.daddychurchill.CityWorld.compat.Environment realm, boolean lightsOn) {
        return substitute(state, pos, realm, lightsOn, joined(state));
    }

    /** Whether a block is placed joined to a neighbour: a fence, bars or a pane with any of its four sides set. */
    public static boolean joined(net.minecraft.world.level.block.state.BlockState state) {
        for (var side : SIDES)
            if (state.hasProperty(side) && state.getValue(side))
                return true;
        return false;
    }

    private static final net.minecraft.world.level.block.state.properties.BooleanProperty[] SIDES = {
            net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH,
            net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST,
            net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH,
            net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST };

    /** As above, told whether the block stands in a run (a look's {@code joined} swaps: worldgen/LookSwaps). */
    public static net.minecraft.world.level.block.state.BlockState substitute(
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos,
            me.daddychurchill.CityWorld.compat.Environment realm, boolean lightsOn, boolean inRun) {
        if (!lightsOn)
            state = unlit(state);
        // the look's own swap first (cityworld:look_swap, 7.4: only in worlds that name the look), then the pack's
        String look = me.daddychurchill.CityWorld.Support.MaterialTags.currentLook();
        Substitute swap = inRun ? LookSwaps.joinedFor(look, state.getBlock()) : null;
        if (swap == null)
            swap = LookSwaps.swapFor(look, state.getBlock());
        if (swap == null || !swap.appliesIn(realm)) {
            Map<ResourceLocation, Substitute> map = SUBSTITUTE_DATA;
            swap = map.isEmpty() ? null : map.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
        if (swap == null || !swap.appliesIn(realm))
            return state;
        Block with = swap.pick(pos);
        return with == state.getBlock() ? state : with.withPropertiesOf(state);
    }

    /** Registered from {@code CityWorldServerEvents}: each loader as a Fabric reload listener of its own. */
    public static void register() {
        add("ground", loader("data_maps/worldgen/biome", "ground", Ground.CODEC, m -> GROUND_DATA = m));
        add("furniture", loader("data_maps/block", "furniture", Facing.CODEC, m -> FURNITURE_DATA = m));
        add("substitute", loader("data_maps/block", "substitute", Substitute.CODEC, m -> SUBSTITUTE_DATA = m));
        add("unlit", loader("data_maps/block", "unlit", Unlit.CODEC, m -> UNLIT_DATA = m));
        add("structure_fit", loader("data_maps/worldgen/structure", "structure_fit", StructureFit.CODEC,
                m -> STRUCTURE_FIT_DATA = m));
        add("placed_sets", loader("data_maps/worldgen/structure_set", "placed_sets", PlacedSet.CODEC,
                m -> PLACED_SETS_DATA = m));
    }

    /** FABRIC: Fabric API takes only identifiable listeners, so each loader goes in under an id of its own. */
    private static void add(String name, net.minecraft.server.packs.resources.PreparableReloadListener inner) {
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.SERVER_DATA)
                .registerReloadListener(new net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(CityWorldMod.MODID, "data_maps/" + name);
                    }

                    @Override
                    public java.util.concurrent.CompletableFuture<Void> reload(PreparationBarrier barrier,
                            ResourceManager resources, ProfilerFiller prepare, ProfilerFiller apply,
                            java.util.concurrent.Executor background, java.util.concurrent.Executor game) {
                        return inner.reload(barrier, resources, prepare, apply, background, game);
                    }
                });
    }

    /**
     * How much room a structure needs, and whether to build ground up to meet it.
     *
     * <p>Mirrors the NeoForge branches' {@code cityworld:structure_fit} data map; this line has no
     * {@code DataMapType}, so it reads the same JSON through the reload listener above. Keep the two
     * in step — the resource file is shared verbatim, only the plumbing differs.
     *
     * <p>{@code clearance} overrides {@link StructureReservations#DEFAULT_CLEARANCE} (never shrinks
     * it); {@code beard} opts a {@code terrain_adaptation: none} structure into shaping. Opt-in only:
     * vanilla's NONE structures either self-level or are deliberately off the ground, and buildCity
     * runs in every dimension.
     */
    public record StructureFit(int clearance, boolean beard, boolean shave, boolean reserve) {

        public static final Codec<StructureFit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("clearance", 0).forGetter(StructureFit::clearance),
                Codec.BOOL.optionalFieldOf("beard", false).forGetter(StructureFit::beard),
                Codec.BOOL.optionalFieldOf("shave", false).forGetter(StructureFit::shave),
                // An UNDERGROUND-step structure that still breaks the surface (Dungeon Crawl's entrance
                // tower) is reserved like a surface one -- but only the chunks its surfacing pieces touch.
                Codec.BOOL.optionalFieldOf("reserve", false).forGetter(StructureFit::reserve)
        ).apply(i, StructureFit::new));
    }

    private static volatile Map<ResourceLocation, StructureFit> STRUCTURE_FIT_DATA = Map.of();

    /** The declaration for this structure, or {@code null} if it has none. */
    public static @Nullable StructureFit fitFor(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.Structure> structure) {
        if (structure == null)
            return null;
        return structure.unwrapKey().map(key -> STRUCTURE_FIT_DATA.get(key.location())).orElse(null);
    }

    /** Declared clearance in chunks, or {@code fallback} when none is declared. Never shrinks it. */
    public static int clearanceFor(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.Structure> structure, int fallback) {
        StructureFit fit = fitFor(structure);
        return fit == null || fit.clearance() <= 0 ? fallback : Math.max(fallback, fit.clearance());
    }

    /** Whether this structure asks to be reserved although its step is not a surface one. */
    public static boolean reserves(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.Structure> structure) {
        StructureFit fit = fitFor(structure);
        return fit != null && fit.reserve();
    }

    /** Whether this structure asks for the plan to be shaved to it (see the NeoForge lines' javadoc). */
    public static boolean shaves(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.Structure> structure) {
        StructureFit fit = fitFor(structure);
        return fit != null && fit.shave();
    }

    /** Whether this structure opts in to being bearded despite declaring {@code none}. */
    public static boolean beardsAnyway(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.Structure> structure) {
        StructureFit fit = fitFor(structure);
        return fit != null && fit.beard();
    }

    /**
     * A structure SET placed by data, with a condition — what {@code #cityworld:allowed} cannot say: "villages,
     * only when Cobblemon is installed" (GitHub issue #6; Cobblemon's Pokémon Centers are village houses). Mirrors
     * the NeoForge lines' {@code cityworld:placed_sets} data map; the file is shared verbatim
     * ({@code data/cityworld/data_maps/worldgen/structure_set/placed_sets.json}). Because its keys are vanilla's,
     * "not in the registry" cannot stand in for "mod absent" as it does for {@code structure_fit}, so the loader
     * below evaluates each entry's {@code mod_loaded} condition itself.
     *
     * <p><b>allow</b> (default true) places the set as if tagged; {@code false} takes a tagged set away.
     * <b>wild</b> (default false) keeps it to the wild, as {@code #cityworld:wilderness_only} does.
     */
    public record PlacedSet(boolean allow, boolean wild) {

        public static final Codec<PlacedSet> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("allow", true).forGetter(PlacedSet::allow),
                Codec.BOOL.optionalFieldOf("wild", false).forGetter(PlacedSet::wild)
        ).apply(i, PlacedSet::new));
    }

    private static volatile Map<ResourceLocation, PlacedSet> PLACED_SETS_DATA = Map.of();

    /** The declaration for this structure set, or {@code null} if it has none (or its condition failed). */
    public static @Nullable PlacedSet placedSetFor(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.StructureSet> set) {
        if (set == null)
            return null;
        return set.unwrapKey().map(key -> PLACED_SETS_DATA.get(key.location())).orElse(null);
    }

    /** Whether this set counts as allowed: its declaration's {@code allow} when it has one, else {@code inTag}. */
    public static boolean placedByData(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.StructureSet> set, boolean inTag) {
        PlacedSet placed = placedSetFor(set);
        return placed == null ? inTag : placed.allow();
    }

    /** Whether this set's declaration keeps it to the wild. */
    public static boolean wildByData(
            @Nullable Holder<net.minecraft.world.level.levelgen.structure.StructureSet> set) {
        PlacedSet placed = placedSetFor(set);
        return placed != null && placed.wild();
    }

    /** The structure sets declaring a placement here, sorted — for the probe and the self-test. */
    public static java.util.List<String> declaredPlacedSets(
            net.minecraft.core.HolderLookup<net.minecraft.world.level.levelgen.structure.StructureSet> lookup) {
        java.util.List<String> out = new java.util.ArrayList<>();
        PLACED_SETS_DATA.forEach((id, placed) -> out.add(id + (placed.allow() ? "" : " (off)")
                + (placed.wild() ? " (wild)" : "")));
        java.util.Collections.sort(out);
        return out;
    }

    /**
     * Whether an entry's {@code neoforge:conditions} (or {@code forge:conditions}) hold. Only {@code mod_loaded}
     * is understood — the one condition CityWorld's own files use; an entry carrying a condition of another type
     * is kept, as every entry was before this existed. Needed for {@code placed_sets}, whose keys are vanilla's.
     */
    private static boolean conditionsHold(JsonObject wrapper) {
        for (String key : new String[] { "neoforge:conditions", "forge:conditions" }) {
            JsonElement conditions = wrapper.get(key);
            if (conditions == null || !conditions.isJsonArray())
                continue;
            for (JsonElement condition : conditions.getAsJsonArray()) {
                if (!condition.isJsonObject())
                    continue;
                JsonObject o = condition.getAsJsonObject();
                String type = o.has("type") ? o.get("type").getAsString() : "";
                if (type.endsWith(":mod_loaded") && o.has("modid")
                        && !me.daddychurchill.CityWorld.platform.Platform.isModLoaded(o.get("modid").getAsString()))
                    return false;
            }
        }
        return true;
    }

    /**
     * ⚠ <b>KNOWN DEFECT: this reads ONE pack's file, not every pack's.</b> Proved 2026-09-22 with two
     * packs both writing {@code data/cityworld/data_maps/worldgen/structure/structure_fit.json}:
     * {@code SimpleJsonResourceReloadListener} keys by NAMESPACED FILE ID, so both collapse onto the
     * single id {@code cityworld:structure_fit} and the listener is handed exactly one -- logged as
     * {@code DATAMAP RAW: ... offered 1 file id(s)}. The winner is decided by pack order; the loser is
     * never seen. {@code "replace": false} is read by nothing here.
     *
     * <p>All three maps share this loader ({@code ground}, {@code furniture}, {@code structure_fit}),
     * so on this line a Biomes O' Plenty ground pack or a furniture pack CANNOT extend CityWorld's
     * entries -- it can only supplant them. The NeoForge branches use real {@code DataMapType}s and do
     * not behave this way, so the same two packs give different results per Minecraft line.
     *
     * <p>Latent today: only CityWorld itself writes {@code data/cityworld/data_maps/} on the owner's
     * 1.20.1 instance. It bites the moment a third-party compat pack does. Fixing it means iterating
     * every pack's copy via {@code ResourceManager.getResourceStack} and honouring {@code replace}.
     *
     * <p>Reads one data-map file out of every pack that has it and decodes its {@code values} block.
     *
     * <p>Two shapes are accepted, because that is what the files contain: a bare value, and a
     * {@code {"neoforge:conditions": …, "value": …}} wrapper. For the block, biome and structure maps the
     * condition needed no evaluating — an entry whose id is not in the registry belongs to a mod that is
     * not installed. {@code placed_sets} keys vanilla's structure sets, so its {@code mod_loaded}
     * conditions are evaluated ({@link #conditionsHold}) and a failing entry is skipped.
     */
    private static <T> SimpleJsonResourceReloadListener loader(String directory, String file,
            com.mojang.serialization.Codec<T> codec, java.util.function.Consumer<Map<ResourceLocation, T>> sink) {
        return new SimpleJsonResourceReloadListener(new com.google.gson.GsonBuilder().create(), directory) {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager,
                    ProfilerFiller profiler) {
                Map<ResourceLocation, T> out = new java.util.HashMap<>();
                // ⚠ SimpleJsonResourceReloadListener keys by NAMESPACED FILE ID, so every pack writing
                // data/cityworld/data_maps/.../structure_fit.json collapses onto ONE key -- the
                // highest-priority pack wins and the others are never offered. Print what we are given.
                if (System.getProperty("cityworld.probe") != null
                        || System.getProperty("cityworld.diagnostics") != null)
                    me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                            "DATAMAP RAW: {} offered {} file id(s): {}", directory, files.size(),
                            files.keySet().stream().map(Object::toString).toList());
                files.forEach((id, element) -> {
                    if (!id.getPath().equals(file) || !element.isJsonObject())
                        return;
                    JsonElement values = element.getAsJsonObject().get("values");
                    if (values == null || !values.isJsonObject())
                        return;
                    for (Map.Entry<String, JsonElement> entry : values.getAsJsonObject().entrySet()) {
                        JsonElement value = entry.getValue();
                        if (value.isJsonObject() && value.getAsJsonObject().has("value")) {
                            if (!conditionsHold(value.getAsJsonObject()))
                                continue;
                            value = value.getAsJsonObject().get("value");
                        }
                        codec.parse(JsonOps.INSTANCE, value).result()
                                .ifPresent(decoded -> out.put(new ResourceLocation(entry.getKey()), decoded));
                    }
                });
                sink.accept(Map.copyOf(out));
                // ⚠ Say how many entries each map actually decoded. A file that is never found, and a
                // file that decodes to nothing, produce identical silence -- and on this line the
                // structure_fit map read zero while the sibling allow-list TAG in another pack loaded
                // fine, which is indistinguishable from "not registered" without this line.
                if (System.getProperty("cityworld.probe") != null
                        || System.getProperty("cityworld.diagnostics") != null)
                    me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                            "DATAMAP: {}/{} -> {} entries {}", directory, file, out.size(),
                            out.keySet().stream().limit(6).map(Object::toString).toList());
            }
        };
    }

    /** The declared facing offset for a furniture block, or {@code 0} if it declares none. */
    public static int facingOffsetFor(me.daddychurchill.CityWorld.compat.Material piece) {
        Facing facing = furnitureDataFor(piece);
        return facing == null ? 0 : facing.facingOffset();
    }

    /** How many blocks this furniture piece occupies — {@code 1} unless declared bed-like or laid out. */
    public static int partsFor(me.daddychurchill.CityWorld.compat.Material piece) {
        return furnitureFor(piece).cells().size();
    }

    /** Whether the piece has a data map entry at all — the self-test's "is the map reaching us" probe. */
    public static boolean isDeclared(me.daddychurchill.CityWorld.compat.Material piece) {
        return furnitureDataFor(piece) != null;
    }

    /** The piece's declaration, or {@link Facing#NONE} for an undeclared single block. */
    public static Facing furnitureFor(me.daddychurchill.CityWorld.compat.Material piece) {
        Facing facing = furnitureDataFor(piece);
        return facing == null ? Facing.NONE : facing;
    }

    /** The space a piece takes along its own axes — see {@link Footprint}. */
    public static Footprint footprintFor(me.daddychurchill.CityWorld.compat.Material piece) {
        List<Part> cells = furnitureFor(piece).cells();
        if (cells.size() == 1)
            return Footprint.SINGLE;
        int minR = 0, maxR = 0, minB = 0, maxB = 0, minU = 0, maxU = 0;
        for (Part part : cells) {
            minR = Math.min(minR, part.right());
            maxR = Math.max(maxR, part.right());
            minB = Math.min(minB, part.back());
            maxB = Math.max(maxB, part.back());
            minU = Math.min(minU, part.up());
            maxU = Math.max(maxU, part.up());
        }
        return new Footprint(maxR - minR + 1, maxB - minB + 1, maxU - minU + 1);
    }

    private static @Nullable Facing furnitureDataFor(me.daddychurchill.CityWorld.compat.Material piece) {
        if (piece == null)
            return null;
        Block block = piece.getBlock();
        if (block == null)
            return null;
        Facing declared = FURNITURE_DATA.get(BuiltInRegistries.BLOCK.getKey(block));
        if (declared != null)
            return declared; // a datapack entry always wins over a runtime-derived one
        return me.daddychurchill.CityWorld.Support.FurnitureSets.dataFor(block);
    }

    /**
     * The ground declared for this biome, or {@code null} if none is.
     *
     * <p>Data maps hang off {@code Holder.Reference}; a direct holder (one not backed by a registry
     * entry) carries no data, which is a legitimate answer rather than an error.
     */
    public static @Nullable Ground groundFor(@Nullable Holder<Biome> biome) {
        if (biome == null)
            return null;
        return biome.unwrapKey().map(key -> GROUND_DATA.get(key.location())).orElse(null);
    }
}
