package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.Palettes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Things CityWorld draws itself, stood as a pack's block (7.4, registry {@code cityworld:wrap}): what a schematic
 * fit-out's {@code wrap} does for a schematic, for a tree or a piece of plaza art. While such a thing is drawn every
 * block of it is placed as the file's {@code block}, whose block entity is handed the block it stands in for under
 * {@code cityworld_wrapped} (as {@code /setblock} writes a block state: {@code {Name:"minecraft:oak_log",
 * Properties:{axis:"y"}}}). What the wrapper does with it is the pack's affair: a hologram of the tree.
 *
 * <p>The targets: {@code tree} (a tree CityWorld plants: a park's, a garden's; one roll a tree), {@code street_tree}
 * (the trees of a boulevard, {@code cities.boulevards}: one roll a street, so a street's trees are all one or all
 * the other) and {@code art} (the sculpture of a plaza or a roundabout, and the glass of a monument). Each file:
 *
 * <pre>
 * { "target": "tree", "block": "yourmod:hologram", "odds": 0.3, "under": "yourmod:projector",
 *   "looks": ["yourlook"], "styles": [], "districts": ["park", "highrise"] }
 * </pre>
 *
 * {@code under}, where given, replaces the block the thing stands on. Files are read in id order and the first
 * whose terms fit and whose roll is under its odds is the one. CityWorld ships none, and with none nothing here
 * rolls: an untouched world draws what it drew.
 *
 * <p>The owner's asks (2026-11-27): "intercept some of the trees in parks and redraw them", "for the road side ones
 * do it like a boulevard - so if a road section 'rolls' it - it gets holotrees all along it", and "these municipal
 * decorations and concrete lot statues and ornaments - can sometimes be holographic".
 */
public final class Wraps {

    private Wraps() {}

    public record Wrap(String target, String block, double odds, Optional<String> under, List<String> looks,
            List<String> styles, List<String> districts) {
        public static final Codec<Wrap> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("target").forGetter(Wrap::target),
                Codec.STRING.fieldOf("block").forGetter(Wrap::block),
                Codec.doubleRange(0, 1).optionalFieldOf("odds", 1.0).forGetter(Wrap::odds),
                Codec.STRING.optionalFieldOf("under").forGetter(Wrap::under),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Wrap::looks),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Wrap::styles),
                Codec.STRING.listOf().optionalFieldOf("districts", List.of()).forGetter(Wrap::districts))
                .apply(i, Wrap::new));
    }

    public static final ResourceKey<Registry<Wrap>> WRAPS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "wrap"));

    public static final String TREE = "tree", STREET_TREE = "street_tree", ART = "art";

    private record Bound(String id, Wrap wrap, BlockState state, BlockState under) {}

    private static volatile List<Bound> bound = List.of();

    /** Reads the registry off a loaded level: the files whose block exists, in id order. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Wrap> registry = access.registryOrThrow(WRAPS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            List<Bound> kept = new ArrayList<>();
            for (var e : files) {
                Wrap w = e.getValue();
                BlockState state = stateOf(w.block());
                if (state == null || w.odds() <= 0)
                    continue; // its mod is not here
                kept.add(new Bound(e.getKey().location().toString(), w, state, w.under().map(Wraps::stateOf).orElse(null)));
            }
            bound = List.copyOf(kept);
            if (!kept.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld wraps: {} file(s)", kept.size());
        } catch (RuntimeException e) {
            bound = List.of();
            CityWorldMod.LOGGER.warn("CityWorld wraps: could not read the registry: {}", e.toString());
        }
    }

    private static BlockState stateOf(String id) {
        try {
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id));
            return block.map(b -> b.defaultBlockState()).filter(s -> !s.isAir()).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** How many files are bound (the self-test: CityWorld ships none). */
    public static int count() {
        return bound.size();
    }

    private static final ThreadLocal<BlockState> WRAPPING = new ThreadLocal<>();

    /** The wrapper every block drawn on this thread is to be placed as, or null. */
    public static BlockState wrapping() {
        return WRAPPING.get();
    }

    /**
     * The file that wraps a thing of this target keyed so (a tree's place, a street's number), in the district being
     * drawn; null for none. One roll a file, from the seed, the target and the key alone.
     */
    private static Bound pick(CityWorldGenerator generator, String target, long key) {
        List<Bound> files = bound;
        if (files.isEmpty())
            return null;
        String look = Palettes.lookOf(generator), district = Palettes.drawingDistrict();
        for (Bound b : files) {
            Wrap w = b.wrap();
            if (!w.target().equalsIgnoreCase(target))
                continue;
            if (!w.looks().isEmpty() && (look == null || !contains(w.looks(), look)))
                continue;
            if (!w.styles().isEmpty() && !contains(w.styles(), generator.styleHere().name()))
                continue;
            if (!w.districts().isEmpty() && (district == null || !contains(w.districts(), district)))
                continue;
            long h = generator.getWorldSeed() ^ (b.id().hashCode() * 0x9E3779B97F4A7C15L) ^ (key * 0xC2B2AE3D27D4EB4FL);
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            if ((h >>> 11) * 0x1.0p-53 < w.odds())
                return b;
        }
        return null;
    }

    private static boolean contains(List<String> list, String value) {
        for (String s : list)
            if (s.equalsIgnoreCase(value))
                return true;
        return false;
    }

    /** A key for a thing by where it stands. */
    public static long keyOf(int blockX, int blockY, int blockZ) {
        return BlockPos.asLong(blockX, blockY, blockZ);
    }

    /**
     * Draws a thing, wrapped where a file says so. Returns the block to put under it (the file's {@code under}), or
     * null: for the caller to place, since only it knows what the thing stands on.
     */
    public static BlockState draw(CityWorldGenerator generator, String target, long key, Runnable draw) {
        Bound b = WRAPPING.get() == null ? pick(generator, target, key) : null; // a thing inside a wrapped thing is part of it
        if (b == null) {
            draw.run();
            return null;
        }
        WRAPPING.set(b.state());
        try {
            draw.run();
        } finally {
            WRAPPING.remove();
        }
        return b.under();
    }

    /**
     * Places a block as the wrapper that stands for it (decoration side: a region over proto-chunks, or a live
     * level). False where the block is left to be placed as itself: air and fluids are never wrapped.
     */
    public static boolean place(LevelAccessor level, BlockPos pos, BlockState wrapper, BlockState shown, int flags) {
        if (shown.isAir() || !shown.getFluidState().isEmpty())
            return false;
        level.setBlock(pos, wrapper, flags);
        if (!(wrapper.getBlock() instanceof EntityBlock eb))
            return true;
        int lift = ShiftedRegion.shiftOf(level);
        BlockPos real = lift == 0 ? pos : pos.above(lift);
        var made = eb.newBlockEntity(real, wrapper);
        if (made == null)
            return true;
        CompoundTag tag = new CompoundTag();
        tag.put("cityworld_wrapped", NbtUtils.writeBlockState(shown));
        tag.putString("id", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(made.getType())));
        tag.putInt("x", real.getX());
        tag.putInt("y", real.getY());
        tag.putInt("z", real.getZ());
        try {
            level.getChunk(pos).setBlockEntityNbt(tag);
        } catch (RuntimeException e) {
            // a chunk that will not take it: the wrapper stands, told nothing
        }
        return true;
    }

    /** As {@link #place}, generation side: straight into the chunk being filled. */
    public static boolean place(net.minecraft.world.level.chunk.ChunkAccess chunk, BlockPos pos, BlockState wrapper,
            BlockState shown) {
        if (shown.isAir() || !shown.getFluidState().isEmpty())
            return false;
        chunk.setBlockState(pos, wrapper, false);
        if (wrapper.getBlock() instanceof EntityBlock eb) {
            var made = eb.newBlockEntity(pos, wrapper);
            if (made != null) {
                CompoundTag tag = new CompoundTag();
                tag.put("cityworld_wrapped", NbtUtils.writeBlockState(shown));
                tag.putString("id", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(made.getType())));
                tag.putInt("x", pos.getX());
                tag.putInt("y", pos.getY());
                tag.putInt("z", pos.getZ());
                chunk.setBlockEntityNbt(tag);
            }
        }
        return true;
    }

    /** For a target's name in a log or a probe. */
    public static String describe() {
        List<String> out = new ArrayList<>();
        for (Bound b : bound)
            out.add(b.id() + " (" + b.wrap().target().toLowerCase(Locale.ROOT) + ")");
        return String.join(", ", out);
    }
}
