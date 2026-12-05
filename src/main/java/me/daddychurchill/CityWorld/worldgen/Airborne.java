package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * What flies in a pack's world in place of CityWorld's own (7.4, registry {@code cityworld:airborne}): a structure
 * template stood in the air where a hot-air balloon or a flying saucer would have been drawn.
 *
 * <pre>
 * { "stands_for": "balloon", "structure": "yourmod:aerostat", "height": [24, 40],
 *   "base": "yourmod:aerostat_station", "tether": "yourmod:cable",
 *   "title": "Aerostat", "weight": 1, "looks": ["yourlook"], "styles": [] }
 * </pre>
 *
 * {@code stands_for} is {@code balloon} or {@code saucer}. {@code structure} is a structure template
 * ({@code data/<ns>/structures/<path>.nbt}), set over the middle of the lot's chunk, turned one of four ways, its
 * lowest layer {@code height} blocks above the ground there; it may be twenty-four blocks square at most (a
 * template reaches four blocks past its chunk). {@code base}, where given, is a template stood on the ground
 * under it, and {@code tether} a block run up the middle from the base's top (or the ground) to the underside of
 * the thing in the air. {@code title} is what it is called to {@code /cityfind} and the map. Of the files that fit
 * the world (its look, its style) one is picked by {@code weight}, from the seed and the lot's place. CityWorld
 * ships none, and with none nothing here rolls: an untouched world flies what it flew.
 *
 * <p>The owner's ask (2026-11-29, of a look's world): "balloons. any ideas what we can replace with that's a bit
 * cyberpunk?".
 */
public final class Airborne {

    private Airborne() {}

    public static final String BALLOON = "balloon", SAUCER = "saucer";

    public record Craft(String standsFor, String structure, BuildingCatalog.Span height, Optional<String> base,
            Optional<String> tether, Optional<String> title, int weight, List<String> looks, List<String> styles) {
        public static final Codec<Craft> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("stands_for").forGetter(Craft::standsFor),
                Codec.STRING.fieldOf("structure").forGetter(Craft::structure),
                BuildingCatalog.Span.CODEC.optionalFieldOf("height", new BuildingCatalog.Span(24, 40)).forGetter(Craft::height),
                Codec.STRING.optionalFieldOf("base").forGetter(Craft::base),
                Codec.STRING.optionalFieldOf("tether").forGetter(Craft::tether),
                Codec.STRING.optionalFieldOf("title").forGetter(Craft::title),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Craft::weight),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Craft::looks),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Craft::styles))
                .apply(i, Craft::new));
    }

    public static final ResourceKey<Registry<Craft>> CRAFT = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "airborne"));

    private record Bound(String id, Craft craft) {}

    private static volatile List<Bound> bound = List.of();

    /** Reads the registry off a loaded level, in id order. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Craft> registry = access.registryOrThrow(CRAFT);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            List<Bound> kept = new ArrayList<>();
            for (var e : files) {
                String what = e.getValue().standsFor();
                if (!what.equalsIgnoreCase(BALLOON) && !what.equalsIgnoreCase(SAUCER)) {
                    CityWorldMod.LOGGER.warn("CityWorld airborne: {} stands for \"{}\", which is not balloon or saucer",
                            e.getKey().location(), what);
                    continue;
                }
                kept.add(new Bound(e.getKey().location().toString(), e.getValue()));
            }
            bound = List.copyOf(kept);
            if (!kept.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld airborne: {} file(s)", kept.size());
        } catch (RuntimeException e) {
            bound = List.of();
            CityWorldMod.LOGGER.warn("CityWorld airborne: could not read the registry: {}", e.toString());
        }
    }

    /** How many files are bound (the self-test: CityWorld ships none). */
    public static int count() {
        return bound.size();
    }

    /** The file that stands for this thing at this chunk in this world, by weight; null for CityWorld's own. */
    public static Craft pick(CityWorldGenerator generator, String standsFor, int chunkX, int chunkZ) {
        List<Bound> files = bound;
        if (files.isEmpty())
            return null;
        String look = Palettes.lookOf(generator);
        List<Craft> fit = new ArrayList<>();
        int total = 0;
        for (Bound b : files) {
            Craft c = b.craft();
            if (!c.standsFor().equalsIgnoreCase(standsFor))
                continue;
            if (!c.looks().isEmpty() && (look == null || !contains(c.looks(), look)))
                continue;
            if (!c.styles().isEmpty() && !contains(c.styles(), generator.worldStyle.name()))
                continue;
            fit.add(c);
            total += c.weight();
        }
        if (fit.isEmpty())
            return null;
        long h = generator.getWorldSeed() ^ (chunkX * 0x9E3779B97F4A7C15L) ^ (chunkZ * 0xC2B2AE3D27D4EB4FL) ^ 0x41495242L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        int roll = (int) Math.floorMod(h ^ (h >>> 31), (long) total);
        for (Craft c : fit) {
            roll -= c.weight();
            if (roll < 0)
                return c;
        }
        return fit.get(fit.size() - 1);
    }

    private static boolean contains(List<String> list, String value) {
        for (String s : list)
            if (s.equalsIgnoreCase(value))
                return true;
        return false;
    }

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static Optional<StructureTemplate> template(WorldGenRegion region, String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Optional<StructureTemplate> t = key == null ? Optional.empty() : region.getLevel().getStructureManager().get(key);
        if (t.isEmpty() && WARNED.add(id))
            CityWorldMod.LOGGER.warn("CityWorld airborne: no structure template '{}' (data/<ns>/structures/<path>.nbt)", id);
        return t;
    }

    /**
     * Stands the craft over the middle of this chunk: its base on the ground at {@code groundY} (the highest ground
     * under the middle of the chunk), the thing itself {@code height} above that, the tether between. False (and
     * nothing drawn) where its template is missing or too big, so the caller draws its own.
     */
    public static boolean place(RealBlocks chunk, Craft craft, int groundY, Odds odds) {
        if (!(chunk.getWorld() instanceof WorldGenRegion region))
            return false;
        Optional<StructureTemplate> found = template(region, craft.structure());
        if (found.isEmpty())
            return false;
        StructureTemplate body = found.get();
        if (body.getSize().getX() > 24 || body.getSize().getZ() > 24) {
            if (WARNED.add(craft.structure() + "#size"))
                CityWorldMod.LOGGER.warn("CityWorld airborne: '{}' is over twenty-four blocks across; not placed",
                        craft.structure());
            return false;
        }
        int rise = craft.height().roll(odds);
        Rotation rotation = Rotation.values()[odds.getRandomInt(4)];
        RandomSource random = RandomSource.create(odds.getRandomLong());
        int top = Math.min(groundY + 1 + rise, Spawns.worldTop(chunk) - body.getSize().getY() - 1);
        int tetherFrom = groundY + 1;
        Optional<StructureTemplate> base = craft.base().flatMap(id -> template(region, id));
        if (base.isPresent()) {
            set(chunk, region, base.get(), groundY + 1, rotation, random);
            tetherFrom += base.get().getSize().getY();
        }
        BlockState tether = craft.tether().map(Airborne::stateOf).orElse(null);
        if (tether != null)
            for (int y = tetherFrom; y < top; y++)
                if (chunk.isEmpty(8, y, 8))
                    chunk.getActualBlock(8, y, 8).setBlockData(tether, false);
        set(chunk, region, body, top, rotation, random);
        return true;
    }

    /** A template with the middle of its floor over the chunk's cell (8, 8), turned about that middle. */
    private static void set(RealBlocks chunk, WorldGenRegion region, StructureTemplate t, int y, Rotation rotation,
            RandomSource random) {
        BlockPos pivot = new BlockPos(t.getSize().getX() / 2, 0, t.getSize().getZ() / 2);
        BlockPos origin = new BlockPos(chunk.getBlockX(8), y, chunk.getBlockZ(8)).subtract(pivot);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setRotationPivot(pivot)
                .setIgnoreEntities(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        t.placeInWorld((ServerLevelAccessor) region, origin, origin, settings, random, Block.UPDATE_CLIENTS);
    }

    private static BlockState stateOf(String id) {
        try {
            return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).map(Block::defaultBlockState)
                    .filter(s -> !s.isAir()).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
