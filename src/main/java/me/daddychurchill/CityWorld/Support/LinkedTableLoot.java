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

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.daddychurchill.CityWorld.CityWorldMod;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * <p>Which files: those {@code data/forge/loot_modifiers/global_loot_modifiers.json} lists, merged over the packs
 * ({@code "replace": true} starts the list again), as Forge 1.20.1 reads them, so a pack that drops a link there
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

    public static final ResourceLocation TYPE_ID = new ResourceLocation(CityWorldMod.MODID, "linked_table");
    // 1.20.1: the Forge line's list (data/forge/...), so a pack reads the same on both loaders of this version
    private static final ResourceLocation LIST = new ResourceLocation("forge",
            "loot_modifiers/global_loot_modifiers.json");

    /** One file. 1.20.1: loot conditions are Gson-serialized (no codec), so a file is read by hand in {@link #parse}. */
    public record Link(List<LootItemCondition> conditions, List<ResourceLocation> targets, ResourceLocation table,
            float chance, int maxStacks) {
    }

    private static final com.google.gson.Gson CONDITIONS =
            net.minecraft.world.level.storage.loot.Deserializers.createConditionSerializer().create();

    /** The fields NeoForge's codec reads, with its defaults and ranges. */
    static Link parse(JsonObject json) {
        List<LootItemCondition> conditions = json.has("conditions")
                ? List.of(CONDITIONS.fromJson(json.get("conditions"), LootItemCondition[].class))
                : List.of();
        List<ResourceLocation> targets = new ArrayList<>();
        if (json.has("targets"))
            for (JsonElement target : json.getAsJsonArray("targets"))
                targets.add(new ResourceLocation(target.getAsString()));
        ResourceLocation table = new ResourceLocation(json.get("table").getAsString());
        float chance = json.has("chance") ? json.get("chance").getAsFloat() : 1f;
        int maxStacks = json.has("max_stacks") ? json.get("max_stacks").getAsInt() : 2;
        if (chance < 0f || chance > 1f || maxStacks < 1 || maxStacks > 64)
            throw new IllegalArgumentException("chance must be 0..1 and max_stacks 1..64");
        return new Link(conditions, List.copyOf(targets), table, chance, maxStacks);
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
        private final ResourceLocation target;

        Entry(ResourceLocation target, int weight, int quality, LootItemCondition[] conditions,
                LootItemFunction[] functions) {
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

    /** 1.20.1: an entry type is a Gson serializer (the later lines' codec). */
    static final class EntrySerializer extends LootPoolSingletonContainer.Serializer<Entry> {
        @Override
        public void serializeCustom(JsonObject json, Entry entry, com.google.gson.JsonSerializationContext context) {
            super.serializeCustom(json, entry, context);
            json.addProperty("linked_for", entry.target.toString());
        }

        @Override
        protected Entry deserialize(JsonObject json, com.google.gson.JsonDeserializationContext context, int weight,
                int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
            return new Entry(new ResourceLocation(net.minecraft.util.GsonHelper.getAsString(json, "linked_for")),
                    weight, quality, conditions, functions);
        }
    }

    public static final LootPoolEntryType TYPE = new LootPoolEntryType(new EntrySerializer());

    /** One link's share for the container {@code context} is filling. */
    public static void apply(Link link, LootContext context, Consumer<ItemStack> out) {
        for (var condition : link.conditions())
            if (!condition.test(context))
                return;
        if (context.getRandom().nextFloat() >= link.chance())
            return;
        LootTable linked = context.getResolver().getLootTable(link.table());
        if (linked == LootTable.EMPTY)
            return; // a table from a mod that is not installed: nothing to add
        ObjectArrayList<ItemStack> extra = roll(linked, context);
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
            // 1.20.1 has no roll that takes the caller's random: seed this one from it (as the Forge line does)
            return table.getRandomItems(params, context.getRandom().nextLong());
        } finally {
            LINKING.set(false);
        }
    }

    // ---- wiring ------------------------------------------------------------------------------------------------------

    public static void register() {
        Registry.register(BuiltInRegistries.LOOT_POOL_ENTRY_TYPE,
                new ResourceLocation(CityWorldMod.MODID, "linked_tables"), TYPE);
        LootTableEvents.MODIFY.register((resources, lootData, id, table, source) -> {
            if (!id.getNamespace().equals(CityWorldMod.MODID))
                return;
            table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(Entry.builder(id)));
        });
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return new ResourceLocation(CityWorldMod.MODID, "linked_tables");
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
                        listed.add(new ResourceLocation(entry.getAsString()));
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("CityWorld: could not read {} in {}: {}", LIST, resource.sourcePackId(), e.toString());
            }
        }
        Map<ResourceLocation, List<Link>> targets = new HashMap<>();
        List<Link> any = new ArrayList<>();
        int files = 0;
        for (ResourceLocation name : listed) {
            ResourceLocation file = new ResourceLocation(name.getNamespace(),
                    "loot_modifiers/" + name.getPath() + ".json");
            Optional<Resource> resource = resources.getResource(file);
            if (resource.isEmpty())
                continue; // listed, not there
            try (Reader reader = resource.get().openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (!json.has("type") || !TYPE_ID.toString().equals(json.get("type").getAsString()))
                    continue; // another mod's modifier: nothing CityWorld reads
                var link = parse(json);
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
