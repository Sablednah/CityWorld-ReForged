package me.daddychurchill.CityWorld.Support;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.daddychurchill.CityWorld.CityWorldMod;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.phys.Vec3;

/**
 * {@code cityworld:linked_table} on Fabric: the same files as the NeoForge lines' global loot modifier (the LootLinker
 * add-on is a set of them; LOOT.md "Linking vanilla loot"), read and rolled by CityWorld itself, because Fabric has no
 * global loot modifiers.
 *
 * <pre>
 * { "type": "cityworld:linked_table",
 *   "conditions": [],
 *   "targets": [ "cityworld:chests/mine" ],   // the tables it adds to (empty: any CityWorld table the conditions allow)
 *   "table": "minecraft:chests/abandoned_mineshaft",
 *   "chance": 0.4,          // optional, default 1: how often the linked table is rolled at all
 *   "max_stacks": 2 }       // optional, default 2: at most this many of its stacks, picked at random
 * </pre>
 *
 * <p>Which files: those {@code data/neoforge/loot_modifiers/global_loot_modifiers.json} lists, merged over the packs
 * ({@code "replace": true} starts the list again), as NeoForge 1.21.1 reads them, so a pack that drops a link there
 * drops it on both loaders. A list names a file as {@code <namespace>:<path>} for
 * {@code data/<namespace>/loot_modifiers/<path>.json}.</p>
 *
 * <p>How: every table of CityWorld's own (namespace {@code cityworld}) gets one pool more as it loads (Fabric API's
 * {@code LootTableEvents.MODIFY}), holding one entry ({@code cityworld:linked_tables}) that names the table. Rolled, it
 * looks up the links for that table <i>then</i>, so the files may load after the tables do (they do: the loot tables
 * are a reloadable registry, built before the reload listeners run), and a {@code /reload} changes both. The entry
 * draws no random number unless a link is there, so a table without links rolls exactly as before. A link's roll
 * draws from the container's own random, after the table's other pools, as NeoForge's modifier does after the
 * table.</p>
 *
 * <p>The linked table is rolled as itself, with fresh chest parameters, so on Fabric it carries what other mods add to
 * it: a Fabric mod adds its loot to vanilla's tables as they load (the same event), not by a modifier, so it is in the
 * table already. Only a container's roll (one with an origin) is linked, and a linked roll never links again, so a
 * pack cannot loop. Unlike NeoForge, a link with no {@code targets} reaches CityWorld's tables only.</p>
 */
public final class LinkedTableLoot {

    private LinkedTableLoot() {}

    public static final ResourceLocation TYPE_ID = ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "linked_table");
    private static final ResourceLocation LIST = ResourceLocation.fromNamespaceAndPath("neoforge",
            "loot_modifiers/global_loot_modifiers.json");

    /** One file. */
    public record Link(List<LootItemCondition> conditions, List<ResourceLocation> targets, ResourceKey<LootTable> table,
            float chance, int maxStacks) {
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                LootItemCondition.DIRECT_CODEC.listOf().optionalFieldOf("conditions", List.of()).forGetter(Link::conditions),
                ResourceLocation.CODEC.listOf().optionalFieldOf("targets", List.of()).forGetter(Link::targets),
                ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("table").forGetter(Link::table),
                Codec.floatRange(0f, 1f).optionalFieldOf("chance", 1f).forGetter(Link::chance),
                Codec.intRange(1, 64).optionalFieldOf("max_stacks", 2).forGetter(Link::maxStacks))
                .apply(i, Link::new));
    }

    private static volatile Map<ResourceLocation, List<Link>> byTarget = Map.of();
    private static volatile List<Link> anyTarget = List.of();
    private static volatile int linkFiles;

    private static final ThreadLocal<Boolean> LINKING = ThreadLocal.withInitial(() -> false);
    /** The self-test's "the table without its links" roll. */
    public static final ThreadLocal<Boolean> SUPPRESS = ThreadLocal.withInitial(() -> false);

    /** How many link files are in force (the self-test and the log). */
    public static int linkCount() {
        return linkFiles;
    }

    // ---- the pool entry --------------------------------------------------------------------------------------------

    /** The entry each CityWorld table gets: {@code linked_for} is the table it is in. */
    public static final class Entry extends LootPoolSingletonContainer {
        public static final MapCodec<Entry> CODEC = RecordCodecBuilder.mapCodec(i -> singletonFields(i)
                .and(ResourceLocation.CODEC.fieldOf("linked_for").forGetter(e -> e.target))
                .apply(i, (weight, quality, conditions, functions, target) -> new Entry(target, weight, quality,
                        conditions, functions)));

        private final ResourceLocation target;

        Entry(ResourceLocation target, int weight, int quality, List<LootItemCondition> conditions,
                List<LootItemFunction> functions) {
            super(weight, quality, conditions, functions);
            this.target = target;
        }

        /** In the entry's own class: the constructor interface {@code simpleBuilder} takes is protected. */
        static LootPoolSingletonContainer.Builder<?> builder(ResourceLocation target) {
            return simpleBuilder((weight, quality, conditions, functions) -> new Entry(target, weight, quality,
                    conditions, functions));
        }

        @Override
        public LootPoolEntryType getType() {
            return TYPE;
        }

        @Override
        protected void createItemStack(Consumer<ItemStack> out, LootContext context) {
            if (LINKING.get() || SUPPRESS.get() || !context.hasParam(LootContextParams.ORIGIN))
                return;
            for (var link : byTarget.getOrDefault(target, List.of()))
                apply(link, context, out);
            for (var link : anyTarget)
                apply(link, context, out);
        }
    }

    public static final LootPoolEntryType TYPE = new LootPoolEntryType(Entry.CODEC);

    /** One link's share for the container {@code context} is filling. */
    public static void apply(Link link, LootContext context, Consumer<ItemStack> out) {
        for (var condition : link.conditions())
            if (!condition.test(context))
                return;
        if (context.getRandom().nextFloat() >= link.chance())
            return;
        Optional<Holder.Reference<LootTable>> linked = context.getResolver().lookup(Registries.LOOT_TABLE)
                .flatMap(tables -> tables.get(link.table()));
        if (linked.isEmpty())
            return; // a table from a mod that is not installed: nothing to add
        ObjectArrayList<ItemStack> extra = roll(linked.get().value(), context);
        Util.shuffle(extra, context.getRandom());
        for (int k = 0; k < extra.size() && k < link.maxStacks(); k++)
            out.accept(extra.get(k));
    }

    /** {@code table} rolled as itself for the container {@code context} is filling. */
    public static ObjectArrayList<ItemStack> roll(LootTable table, LootContext context) {
        Vec3 origin = context.getParam(LootContextParams.ORIGIN);
        Entity opener = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        LootParams params = new LootParams.Builder(context.getLevel())
                .withParameter(LootContextParams.ORIGIN, origin)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, opener)
                .withLuck(context.getLuck())
                .create(LootContextParamSets.CHEST);
        LINKING.set(true);
        try {
            return table.getRandomItems(params, context.getRandom());
        } finally {
            LINKING.set(false);
        }
    }

    // ---- wiring ------------------------------------------------------------------------------------------------------

    public static void register() {
        Registry.register(BuiltInRegistries.LOOT_POOL_ENTRY_TYPE,
                ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "linked_tables"), TYPE);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            ResourceLocation id = key.location();
            if (!id.getNamespace().equals(CityWorldMod.MODID))
                return;
            table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(Entry.builder(id)));
        });
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "linked_tables");
            }

            @Override
            public void onResourceManagerReload(ResourceManager resources) {
                load(resources);
            }
        });
    }

    static void load(ResourceManager resources) {
        // the list, merged in pack order (lowest first), "replace" starting it again
        Set<ResourceLocation> listed = new LinkedHashSet<>();
        for (Resource resource : resources.getResourceStack(LIST)) {
            try (Reader reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (json.has("replace") && json.get("replace").getAsBoolean())
                    listed.clear();
                if (json.has("entries"))
                    for (JsonElement entry : json.getAsJsonArray("entries"))
                        listed.add(ResourceLocation.parse(entry.getAsString()));
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("CityWorld: could not read {} in {}: {}", LIST, resource.sourcePackId(), e.toString());
            }
        }
        Map<ResourceLocation, List<Link>> targets = new HashMap<>();
        List<Link> any = new ArrayList<>();
        int files = 0;
        for (ResourceLocation name : listed) {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(name.getNamespace(),
                    "loot_modifiers/" + name.getPath() + ".json");
            Optional<Resource> resource = resources.getResource(file);
            if (resource.isEmpty())
                continue; // listed, not there
            try (Reader reader = resource.get().openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (!json.has("type") || !TYPE_ID.toString().equals(json.get("type").getAsString()))
                    continue; // another mod's modifier: nothing CityWorld reads
                var link = Link.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                files++;
                if (link.targets().isEmpty())
                    any.add(link);
                else
                    for (var target : link.targets())
                        targets.computeIfAbsent(target, t -> new ArrayList<>()).add(link);
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("CityWorld: could not read the linked table {}: {}", file, e.toString());
            }
        }
        targets.replaceAll((t, links) -> List.copyOf(links));
        byTarget = Map.copyOf(targets);
        anyTarget = List.copyOf(any);
        linkFiles = files;
        if (files > 0)
            CityWorldMod.LOGGER.info("CityWorld: {} linked loot table(s) in force", files);
    }
}
