package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;

/**
 * Block swaps for one look (7.4): datapack registry {@code cityworld:look_swap}, files
 * {@code data/<ns>/cityworld/look_swap/<name>.json}:
 *
 * <pre>
 * { "look": "cyberpunk",
 *   "swaps": { "minecraft:spruce_fence": "mymod:steel_post",
 *              "minecraft:oak_fence": [ { "block": "mymod:steel_post", "weight": 3 }, { "block": "mymod:rusty_post" } ] } }
 * </pre>
 *
 * The {@code cityworld:substitute} data map swaps a block in every world; this swaps it only in worlds whose
 * settings name the look ({@code world.look}). It is the catch-all for a look: CityWorld draws many small things
 * from a block it names itself (a sign's post, a bridge rail, a mine prop), more than there will ever be pools for,
 * and a look that wants no wood says so once here. A value is a block id or a weighted list, as a substitute's
 * {@code with}; shared properties carry over (a fence swapped for another fence stays joined up). Several files may
 * name one look: they add up, the later file id winning a block both name.
 */
public final class LookSwaps {

    private LookSwaps() {
    }

    public record File(String look, Map<Block, CityWorldDataMaps.Substitute> swaps) {
        public static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("look").forGetter(File::look),
                Codec.unboundedMap(BuiltInRegistries.BLOCK.byNameCodec(), CityWorldDataMaps.Substitute.CODEC)
                        .optionalFieldOf("swaps", Map.of()).forGetter(File::swaps))
                .apply(i, File::new));
    }

    public static final ResourceKey<Registry<File>> SWAPS = ResourceKey
            .createRegistryKey(Identifier.fromNamespaceAndPath(CityWorldMod.MODID, "look_swap"));

    private static volatile Map<String, Map<Block, CityWorldDataMaps.Substitute>> byLook = Map.of();

    public static void bind(RegistryAccess access) {
        try {
            Registry<File> registry = access.lookupOrThrow(SWAPS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().identifier().toString()));
            Map<String, Map<Block, CityWorldDataMaps.Substitute>> out = new HashMap<>();
            int swaps = 0;
            for (var e : files) {
                String look = e.getValue().look().trim().toLowerCase(java.util.Locale.ROOT);
                out.computeIfAbsent(look, k -> new HashMap<>()).putAll(e.getValue().swaps());
                swaps += e.getValue().swaps().size();
            }
            byLook = Map.copyOf(out);
            if (!out.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld look swaps: {} block(s) for look(s) {}", swaps,
                        new java.util.TreeSet<>(out.keySet()));
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld look swaps: could not read the registry: {}", e.toString());
        }
    }

    /** The swap for {@code block} in a world of this look, or null. */
    public static CityWorldDataMaps.@Nullable Substitute swapFor(@Nullable String look, Block block) {
        if (look == null)
            return null;
        Map<Block, CityWorldDataMaps.Substitute> swaps = byLook.get(look);
        return swaps == null ? null : swaps.get(block);
    }
}
