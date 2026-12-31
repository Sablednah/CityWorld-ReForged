package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Support.BiomeSurface;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Overgrowth;
import me.daddychurchill.CityWorld.Support.Subway;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;

/**
 * A railway nobody has looked after (8.2): what of a line, its viaducts, its crossings and its stations is still there
 * where roads and buildings decay ({@code decay.railways}). The subway had a ruined version from the start; a line on
 * the ground was as new in the middle of an Apocalypse (owner, 2026-12-29: "the railways are suspiciously intact").
 *
 * <p>Every answer is by the place alone, never by a dice that goes round: a line on vanilla land is swept again from
 * each chunk beside it, and must find the same rails gone every time.
 */
public final class RailRuin {

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** A length of track, for {@link #gap}: eight rails, as far apart as a powered rail reaches. */
    private static final int LENGTH = 8;

    // which question a number answers: two questions about one place are not answered alike
    private static final int GAP = 1, SOIL = 2, PATCH = 3, PLANT = 4, AGE = 5, LAMP = 6, EDGE = 7, BITE = 8, POST = 9,
            HEDGE = 10, VINE = 11, RUBBLE = 12, WEAR = 13, DASH = 14, SPARED = 15, CABLE = 16, TREE = 17;

    private final long seed;
    private final double gaps, holes, growth, moss, trees;
    private final boolean cap;

    /** For a layout tried outside a world, and for {@link #at}. */
    public RailRuin(long seed, double gaps, double holes, double growth, double moss, boolean cap) {
        this(seed, gaps, holes, growth, moss, cap, 0);
    }

    private RailRuin(long seed, double gaps, double holes, double growth, double moss, boolean cap, double trees) {
        this.seed = seed;
        this.trees = trees;
        this.gaps = Math.min(1, gaps);
        this.holes = Math.min(1, holes);
        this.growth = Math.min(1, growth);
        this.moss = Math.max(0, Math.min(1, moss));
        this.cap = cap;
    }

    /** What has become of the railway in this chunk; null where it is as built (and in a world made before 8.2). */
    public static RailRuin at(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!generator.flatWalls)
            return null;
        boolean roads = generator.roadsDecayAt(chunkX, chunkZ), buildings = generator.buildingsDecayAt(chunkX, chunkZ);
        if (!roads && !buildings)
            return null;
        var settings = generator.getSettings();
        var set = settings.railDecay;
        return new RailRuin(generator.getWorldSeed(), roads ? set.gaps() * generator.roadDecayIntensityAt(chunkX, chunkZ) : 0,
                buildings ? set.holes() * generator.buildingDecayIntensityAt(chunkX, chunkZ) : 0,
                generator.overgrowsAt(chunkX, chunkZ) ? set.growth() : 0, settings.overgrowthMoss, settings.capVines, set.trees());
    }

    /**
     * What has become of a highway on vanilla land in this chunk ({@code decay.highways}, {@link HighwayRuin}); null where
     * roads are as built (and in a world made before 8.2). {@code gaps} is the share of its surface that is broken up.
     */
    public static RailRuin road(CityWorldGenerator generator, int chunkX, int chunkZ) {
        if (!generator.flatWalls || !generator.roadsDecayAt(chunkX, chunkZ))
            return null;
        var settings = generator.getSettings();
        var set = settings.highwayDecay;
        double hit = generator.roadDecayIntensityAt(chunkX, chunkZ);
        return new RailRuin(generator.getWorldSeed() + 1, set.wear() * hit, set.holes() * hit,
                generator.overgrowsAt(chunkX, chunkZ) ? set.growth() : 0, settings.overgrowthMoss, settings.capVines, set.trees());
    }

    /**
     * Where a cable strung from this place has parted, in hundredths of its length from this end (20 to 80), or 0 where
     * it still hangs ({@code decay.cables}: where buildings or roads decay, in a world made with 8.2 or later). Each wire
     * of a bundle for itself, so one of three may have gone. By the place, so that nothing else drawn is any different.
     */
    public static int cable(CityWorldGenerator generator, int blockX, int y, int blockZ, int wire) {
        double share = generator.getSettings().brokenCables;
        if (!generator.flatWalls || share <= 0
                || !generator.buildingsDecayAt(blockX >> 4, blockZ >> 4) && !generator.roadsDecayAt(blockX >> 4, blockZ >> 4))
            return 0;
        long h = RoomFiles.mix(generator.getWorldSeed() ^ 0x5241494C5255494EL, CABLE, BlockPos.asLong(blockX, y, blockZ), wire);
        return RoomFiles.unit(h) >= share ? 0 : 20 + (int) Math.floorMod(h >>> 9, 61L);
    }

    /** Whether a train standing here stays where it is: in a ruin, unless {@code decay.railways.trains} lets it run. */
    public static boolean stands(CityWorldGenerator generator, int chunkX, int chunkZ) {
        return !generator.getSettings().railDecay.trains()
                && (generator.roadsDecayAt(chunkX, chunkZ) || generator.isApocalypseAt(chunkX, chunkZ));
    }

    private long number(int question, long a, long b) {
        return RoomFiles.mix(seed ^ 0x5241494C5255494EL, question, a, b);
    }

    private double unit(int question, long a, long b) {
        return RoomFiles.unit(number(question, a, b));
    }

    // -------------------------------------------------------------------------------------------------- the track

    /** Whether the rail {@code along} a track is gone: a length in so many has lost two to five of its rails together. */
    boolean gap(long track, int along) {
        int length = Math.floorDiv(along, LENGTH), in = Math.floorMod(along, LENGTH);
        long h = number(GAP, track, length);
        if (RoomFiles.unit(h) >= gaps)
            return false;
        int from = (int) Math.floorMod(h >>> 3, 4L), many = 2 + (int) Math.floorMod(h >>> 7, 4L);
        return in >= from && in < from + many;
    }

    /**
     * What a block of the bed has turned to: coarse earth, the land's own top or moss, in patches; null where the
     * ballast is still ballast. {@code broken}: where the rails are gone more of it has.
     */
    BlockState soil(WorldGenLevel level, BlockPos at, boolean broken) {
        if (growth <= 0)
            return null;
        int x = at.getX(), z = at.getZ();
        double here = growth * (0.35 + 1.3 * unit(PATCH, x >> 2, z >> 2)) + (broken ? 0.3 : 0);
        long h = number(SOIL, x, z);
        if (RoomFiles.unit(h) >= here)
            return null;
        // the biome of its own chunk: getBiome smooths across a chunk's edge, and past the region being decorated that
        // is a chunk which is not there (a server stopped on it, 2026-12-30)
        var biome = level.getNoiseBiome(x >> 2, at.getY() >> 2, z >> 2);
        Material land = BiomeSurface.surface(biome, biome.unwrapKey().orElse(null));
        BlockState top = (land == null ? Material.GRASS_BLOCK : land).getBlockState();
        if (!top.is(BlockTags.DIRT))
            return top; // sand has blown over it
        double kind = RoomFiles.unit(RoomFiles.mix(h, 1));
        return kind < 0.4 ? Blocks.COARSE_DIRT.defaultBlockState()
                : kind > 1 - 0.25 * moss ? Blocks.MOSS_BLOCK.defaultBlockState() : top;
    }

    /** Something growing at {@code at}, on the bed under it: most often on earth, now and then on what is still ballast. */
    void plant(WorldGenLevel level, BlockPos at, boolean soil) {
        long h = number(PLANT, at.getX(), at.getZ());
        if (growth <= 0 || RoomFiles.unit(h) >= Math.min(0.85, growth * (soil ? 1.6 : 0.35)) || !level.getBlockState(at).isAir())
            return;
        Overgrowth.plant(level, at.immutable(), !soil, new Odds(RoomFiles.mix(h, 1)), moss);
    }

    /**
     * Whether the trees have closed over the line or the road here: nothing goes by any more to keep them back, so where
     * the world overgrows, what grew over it and on it is left (the owner, 2026-12-30: "without a train or truck running
     * along roads the trees would grow back over"). Not where {@code growth} is 0.
     */
    boolean overgrown() {
        return growth > 0;
    }

    /** One place in each square of this many blocks is one where a tree may have come up. */
    private static final int ROOM = 5;
    /** How much thinner trees come up where the land is not a wood. */
    private static final double OPEN_LAND = 0.15;
    /** How many of those places on a line's bed have one, in a wood. */
    static final double TREES_ON_BED = 0.4;

    /**
     * Notes this place in {@code into} if a tree has taken root there: {@code share} of the places where one may, in a
     * wood; far fewer on open land. They are planted ({@link #grow}) when the chunk's road or track is finished with.
     *
     * @param at where the trunk's foot stands, on the road or the bed
     */
    void sprout(WorldGenLevel level, BlockPos at, double share, List<BlockPos> into) {
        if (growth <= 0 || trees <= 0)
            return;
        int cx = Math.floorDiv(at.getX(), ROOM), cz = Math.floorDiv(at.getZ(), ROOM);
        long h = number(TREE, cx, cz);
        if (cx * ROOM + Math.floorMod(h >>> 3, (long) ROOM) != at.getX() || cz * ROOM + Math.floorMod(h >>> 11, (long) ROOM) != at.getZ()
                || RoomFiles.unit(RoomFiles.mix(h, 1)) >= share * trees)
            return;
        var biome = level.getNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2);
        boolean wood = biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE);
        if (!wood && RoomFiles.unit(RoomFiles.mix(h, 2)) >= OPEN_LAND)
            return;
        BlockState there = level.getBlockState(at), over = level.getBlockState(at.above());
        if ((there.isAir() || there.canBeReplaced()) && there.getFluidState().isEmpty() && (over.isAir() || over.canBeReplaced()))
            into.add(at.immutable());
    }

    /**
     * Plants the trees {@link #sprout} noted: each one of the kinds the land there grows by itself, a mod's too, drawn by
     * the game's own tree feature, which puts earth under the trunk. A place with no room for one is left as it is.
     */
    void grow(WorldGenLevel level, List<BlockPos> places) {
        var land = level.getLevel().getChunkSource().getGenerator();
        int step = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        for (BlockPos at : places) {
            var steps = land.getBiomeGenerationSettings(level.getNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2)).features();
            List<ConfiguredFeature<?, ?>> kinds = new ArrayList<>();
            if (steps.size() > step)
                for (var placed : steps.get(step))
                    placed.value().getFeatures().map(h -> h.value()).filter(f -> f.config() instanceof TreeConfiguration).forEach(kinds::add);
            if (kinds.isEmpty())
                continue;
            long h = number(TREE, at.getX(), at.getZ());
            kinds.get((int) Math.floorMod(h >>> 4, (long) kinds.size())).place(level, land, RandomSource.create(h), at);
        }
    }

    /** Whether what stands on the bed of a ruined line may stay there: what is low and grows, never a tree or a boulder. */
    static boolean mayStand(BlockState there) {
        if (!there.getFluidState().isEmpty() || there.is(BlockTags.CLIMBABLE))
            return false;
        return there.canBeReplaced() || there.is(Blocks.MOSS_CARPET) || there.is(BlockTags.FLOWERS) || there.is(net.minecraft.tags.BlockItemTags.SAPLINGS.block())
                || there.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock
                || there.is(BlockTags.LEAVES) && there.hasProperty(LeavesBlock.PERSISTENT) && there.getValue(LeavesBlock.PERSISTENT);
    }

    // ------------------------------------------------------------------------------------------ a road's surface

    /** Whether the road's surface is broken up at one block: in patches, as {@link #soil} is. */
    boolean broken(int x, int z) {
        return unit(WEAR, x, z) < gaps * (0.35 + 1.3 * unit(WEAR, (x >> 2) * 31L + 9, z >> 2));
    }

    /** What a broken block has come to: under 0 to 1 for the caller to share out. */
    double how(int x, int z) {
        return unit(WEAR, z * 31L + 3, x);
    }

    /** Whether the paint of a line is gone from one block: sooner than the surface under it breaks. */
    boolean faded(int x, int z) {
        return unit(DASH, x, z) < Math.min(0.92, gaps * 3);
    }

    /** Whether a stretch of a line is one of those the years have spared, {@code share} of them all. */
    boolean spared(long line, int stretch, double share) {
        return unit(SPARED, line, stretch) < share;
    }

    // --------------------------------------------------------------------------------------------- what was built

    /** Whether a stretch of a parapet or a fence is gone, three blocks at a time. {@code line}: whose, and which side. */
    boolean edgeGone(long line, int along) {
        return unit(EDGE, line, Math.floorDiv(along, 3)) < holes * 0.7;
    }

    /** The same by the place alone, for a line that bends: a wall's block four each way. */
    boolean edgeGoneAt(int x, int z) {
        return unit(EDGE, x >> 2, (z >> 2) * 31L + 5) < holes * 0.7;
    }

    /** What a hedge nobody cuts has come to at one block: -1 dead, 0 as it was, 1 or 2 blocks taller. */
    int hedge(int x, int z) {
        double gone = growth > 0 ? holes * 0.9 : 0.8, u = unit(HEDGE, (x + z) >> 1, x - z >> 2);
        if (u < gone)
            return -1;
        double tall = unit(HEDGE, x * 31L + 7, z);
        return growth <= 0 || tall > growth * 1.2 ? 0 : tall < growth * 0.3 ? 2 : 1;
    }

    /**
     * A piece out of the edge of a viaduct or a bridge in one stretch of a line: {how far into it, 0 or 1 the side it
     * is out of, how far in it reaches}, or null. {@code room}: how many blocks along the stretch there are to choose from.
     */
    int[] bite(long line, int stretch, int room) {
        long h = number(BITE, line, stretch);
        if (RoomFiles.unit(h) >= holes)
            return null;
        return new int[] { (int) Math.floorMod(h >>> 5, (long) room), (int) (h >>> 2 & 1), 2 + (int) (h >>> 4 & 1) };
    }

    /** Whether a bite whose middle is {@code away} blocks off has this block: its edge is ragged. */
    boolean bitten(double away, int deep, int x, int z) {
        return away <= deep - 0.4 + 0.9 * unit(BITE, x, z);
    }

    /** How many blocks of a post {@code tall} high at a level crossing still stand: none, some of them, or all of it. */
    int post(int x, int z, int tall) {
        double u = unit(POST, x, z), broken = Math.min(0.9, holes * 2.4);
        return u < broken * 0.4 ? 0 : u < broken ? 1 + (int) (number(POST, z, x) >>> 9 & 1) : tall;
    }

    /** A share of small things, one by one: {@code share} of them at the damage an Apocalypse has as it ships. */
    boolean lost(int x, int y, int z, double share) {
        return unit(RUBBLE, BlockPos.asLong(x, y, z), 17) < Math.min(0.97, share * holes * 4);
    }

    /** Whether what came down through a hole still lies on the floor under it. */
    boolean lies(int x, int z) {
        return unit(RUBBLE, x, z * 31L + 3) < 0.4;
    }

    /** The same by twos each way, for a roof that goes a sheet at a time. */
    boolean sheetLost(int x, int y, int z, double share) {
        return lost(x >> 1, y, z >> 1, share);
    }

    /** A lamp as it is now: as it was, dark, or (a lantern) gone. Two in five still burn, as in the subway. */
    BlockState lamp(BlockState lamp, int x, int y, int z) {
        if (lamp.getLightEmission() == 0 || unit(LAMP, BlockPos.asLong(x, y, z), 0) >= 0.6)
            return lamp;
        if (lamp.hasProperty(BlockStateProperties.LIT))
            return lamp.setValue(BlockStateProperties.LIT, false);
        return lamp.canOcclude() || lamp.is(Blocks.SEA_LANTERN) ? Subway.DEAD_LIGHT.getBlockState() : AIR;
    }

    /** The worn kinds of a block, by its name: cracked, mossy, or tarnished copper. */
    private static final Map<Block, List<Block>> WORN = new ConcurrentHashMap<>();

    private static List<Block> worn(Block block) {
        return WORN.computeIfAbsent(block, b -> {
            var id = BuiltInRegistries.BLOCK.getKey(b);
            String path = id.getPath();
            List<Block> found = new ArrayList<>();
            for (String name : new String[] { "cracked_" + path, "mossy_" + path,
                    path.contains("copper") ? "weathered_" + path.replace("copper_block", "copper") : "" })
                if (!name.isEmpty())
                    BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), name)).ifPresent(found::add);
            return List.copyOf(found);
        });
    }

    /** A block after years of weather: one in three cracked or mossy, where it has such a kind; else as it was. */
    BlockState aged(BlockState state, int x, int y, int z) {
        if (state.isAir())
            return state;
        long h = number(AGE, BlockPos.asLong(x, y, z), 0);
        if (RoomFiles.unit(h) >= 0.2 + holes * 0.5)
            return state;
        List<Block> kinds = worn(state.getBlock());
        if (kinds.isEmpty())
            return state;
        Block kind = kinds.get((int) Math.floorMod(h >>> 5, (long) kinds.size()));
        if (growth <= 0 && BuiltInRegistries.BLOCK.getKey(kind).getPath().startsWith("mossy_"))
            return state;
        return kind.withPropertiesOf(state);
    }

    /** Whether a station's floor at this place has come up in earth and green: {@code share} of what a line's bed has. */
    boolean overgrown(int x, int z, double share) {
        return unit(SOIL, x, z) < growth * (0.35 + 1.3 * unit(PATCH, x >> 2, z >> 2)) * share;
    }

    /** What it has come up in, and what grows on that (air: nothing). By the place alone: no biome is asked. */
    BlockState[] tuft(int x, int z) {
        long h = number(PLANT, x, z);
        double kind = RoomFiles.unit(h), on = RoomFiles.unit(RoomFiles.mix(h, 1));
        BlockState earth = kind < 0.45 ? Blocks.COARSE_DIRT.defaultBlockState()
                : kind > 1 - 0.3 * moss ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        return new BlockState[] { earth, on < 0.45 ? Material.SHORT_GRASS.getBlockState()
                : on < 0.6 ? Material.FERN.getBlockState() : on < 0.6 + 0.2 * moss ? Blocks.MOSS_CARPET.defaultBlockState() : AIR };
    }

    /** The rubble under a hole: a whole or a half block of what fell, else of cobblestone. */
    BlockState rubble(BlockState fell, int x, int y, int z) {
        long h = number(RUBBLE, BlockPos.asLong(x, y, z), 1);
        boolean whole = fell != null && fell.canOcclude() && !fell.hasBlockEntity() && !fell.hasProperty(BlockStateProperties.STAIRS_SHAPE)
                && !fell.hasProperty(BlockStateProperties.SLAB_TYPE);
        return switch ((int) Math.floorMod(h, 4L)) {
            case 0 -> Blocks.COBBLESTONE_SLAB.defaultBlockState();
            case 1 -> growth > 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            default -> whole ? aged(fell, x, y, z) : Blocks.COBBLESTONE.defaultBlockState();
        };
    }

    /** Drops {@code many} pieces round a column, each on the first thing it meets on its way down from {@code from}. */
    void drop(WorldGenLevel level, int x, int from, int z, int spread, int many, BlockState fell, java.util.function.LongPredicate may) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int n = 0; n < many; n++) {
            long h = number(RUBBLE, BlockPos.asLong(x, from, z), 100 + n);
            int bx = x + (int) Math.floorMod(h, 2L * spread + 1) - spread, bz = z + (int) Math.floorMod(h >>> 20, 2L * spread + 1) - spread;
            if (!may.test(BlockPos.asLong(bx, 0, bz)))
                continue;
            int y = from;
            while (y > from - 14 && open(level.getBlockState(at.set(bx, y, bz))))
                y--;
            if (y == from || !level.getBlockState(at.set(bx, y, bz)).isFaceSturdy(level, at, Direction.UP))
                continue;
            level.setBlock(at.set(bx, y + 1, bz), rubble(fell, bx, y + 1, bz), 2);
        }
    }

    private static boolean open(BlockState s) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /** Whether a vine hangs down the outside of a wall here, and how long it is; 0 for none. */
    int vine(int x, int z) {
        long h = number(VINE, x, z);
        return RoomFiles.unit(h) >= growth * 0.45 ? 0 : 2 + (int) Math.floorMod(h >>> 5, 5L);
    }

    /** Hangs one ({@link #vine}) from {@code at} down the wall on its side {@code wall}, as the overgrowth of a building does. */
    void hang(WorldGenLevel level, BlockPos at, Direction wall) {
        int length = vine(at.getX(), at.getZ());
        if (length > 0)
            Overgrowth.hangVineString(level, at.getX(), at.getY(), at.getZ(), wall, length,
                    new Odds(number(VINE, at.getX(), at.getZ() * 31L + at.getY())), cap);
    }

    /** A wall, a fence or a pane with nothing beside it on one side any more: that arm in, and a wall's post up. */
    static BlockState endAt(BlockState state, Direction side) {
        String name = side.getSerializedName();
        for (Property<?> p : state.getProperties()) {
            if (!p.getName().equals(name))
                continue;
            if (p instanceof BooleanProperty arm)
                return state.setValue(arm, false);
            if (p instanceof EnumProperty<?> arm && arm.getValueClass() == WallSide.class) {
                @SuppressWarnings("unchecked")
                BlockState cut = state.setValue((EnumProperty<WallSide>) arm, WallSide.NONE);
                return cut.hasProperty(BlockStateProperties.UP) ? cut.setValue(BlockStateProperties.UP, true) : cut;
            }
        }
        return state;
    }

    double growth() {
        return growth;
    }

    double holes() {
        return holes;
    }
}
