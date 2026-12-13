package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
 *
 * <p><b>{@code joined}</b> (7.4): a second map, of the same form, for a block that stands in a run: one placed joined
 * to a neighbour (a fence, bars or a pane with a side set), and a fence, gate, wall or pane of a schematic with
 * another beside it. Where a block has an entry there, a run of it takes that and only a block standing alone
 * takes its {@code swaps} entry: {@code "swaps": {"minecraft:oak_fence": "mymod:steel_post"}, "joined":
 * {"minecraft:oak_fence": "mymod:chain_link_fence"}} makes a lone fence post a steel post and a railing a chain
 * link fence. (A look that swapped every wooden fence for a post that joins nothing broke every railing: owner,
 * 2026-11-30, of a schematic park, "getting posts breaking its railing like zoo had".)
 */
public final class LookSwaps {

    private LookSwaps() {
    }

    public record File(String look, Map<Block, CityWorldDataMaps.Substitute> swaps,
            Map<Block, CityWorldDataMaps.Substitute> joined) {
        public static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("look").forGetter(File::look),
                Codec.unboundedMap(BuiltInRegistries.BLOCK.byNameCodec(), CityWorldDataMaps.Substitute.CODEC)
                        .optionalFieldOf("swaps", Map.of()).forGetter(File::swaps),
                Codec.unboundedMap(BuiltInRegistries.BLOCK.byNameCodec(), CityWorldDataMaps.Substitute.CODEC)
                        .optionalFieldOf("joined", Map.of()).forGetter(File::joined))
                .apply(i, File::new));
    }

    public static final ResourceKey<Registry<File>> SWAPS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "look_swap"));

    private static volatile Map<String, Map<Block, CityWorldDataMaps.Substitute>> byLook = Map.of();
    private static volatile Map<String, Map<Block, CityWorldDataMaps.Substitute>> joinedByLook = Map.of();

    public static void bind(RegistryAccess access) {
        try {
            Registry<File> registry = access.registryOrThrow(SWAPS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            Map<String, Map<Block, CityWorldDataMaps.Substitute>> out = new HashMap<>(), runs = new HashMap<>();
            int swaps = 0;
            for (var e : files) {
                String look = e.getValue().look().trim().toLowerCase(java.util.Locale.ROOT);
                out.computeIfAbsent(look, k -> new HashMap<>()).putAll(e.getValue().swaps());
                runs.computeIfAbsent(look, k -> new HashMap<>()).putAll(e.getValue().joined());
                swaps += e.getValue().swaps().size() + e.getValue().joined().size();
            }
            byLook = Map.copyOf(out);
            joinedByLook = Map.copyOf(runs);
            if (!out.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld look swaps: {} block(s) for look(s) {}", swaps,
                        new java.util.TreeSet<>(out.keySet()));
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld look swaps: could not read the registry: {}", e.toString());
        }
    }

    /** The swap for {@code block} standing in a run (see {@code joined}) in a world of this look, or null. */
    public static @Nullable CityWorldDataMaps.Substitute joinedFor(@Nullable String look, Block block) {
        if (look == null)
            return null;
        Map<Block, CityWorldDataMaps.Substitute> swaps = joinedByLook.get(look);
        return swaps == null ? null : swaps.get(block);
    }

    /** The swap for {@code block} in a world of this look, or null. */
    public static @Nullable CityWorldDataMaps.Substitute swapFor(@Nullable String look, Block block) {
        if (look == null)
            return null;
        Map<Block, CityWorldDataMaps.Substitute> swaps = byLook.get(look);
        return swaps == null ? null : swaps.get(block);
    }
}
