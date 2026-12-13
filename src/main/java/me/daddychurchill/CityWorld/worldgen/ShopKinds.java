package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * Kinds of shop, from data (7.4): {@code cityworld:shop_kind}, files at
 * {@code data/<ns>/cityworld/shop_kind/<name>.json}.
 *
 * <p>CityWorld deals every shop one of its trades (the {@code ShopTrade} list, which its API and the Compass know).
 * A kind is a shop of one of those trades under another name: a street doc is an apothecary, a noodle bar a
 * butcher, a cyberdeck dealer an ironmonger. The file says which {@code trade} it is a kind of, the {@code name}
 * on its sign, and any of: the {@code counter} block the shopkeeper stands at, the {@code mat} before it, the
 * {@code wares} stood beside it, the {@code loot} table its stock rolls, the villager {@code profession} behind
 * the counter. {@code share} is how many of that trade's shops become this kind (1 = all of them), decided by
 * where the shop stands; {@code looks}, {@code styles} and {@code districts} keep it to those worlds and
 * districts. Whatever a file leaves out is the trade's own. The shop is still that trade to the API, the Compass
 * and {@code /cityfind}. Ships empty: a world with no file draws no number and changes nothing.</p>
 */
public final class ShopKinds {

    private ShopKinds() {
    }

    public record Kind(String trade, String name, Optional<String> counter, Optional<String> mat, List<String> wares,
            Optional<String> loot, Optional<String> profession, double share, List<String> looks, List<String> styles,
            List<String> districts, Optional<String> requiresMod) {
        public static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("trade").forGetter(Kind::trade),
                Codec.STRING.fieldOf("name").forGetter(Kind::name),
                Codec.STRING.optionalFieldOf("counter").forGetter(Kind::counter),
                Codec.STRING.optionalFieldOf("mat").forGetter(Kind::mat),
                Codec.STRING.listOf().optionalFieldOf("wares", List.of()).forGetter(Kind::wares),
                Codec.STRING.optionalFieldOf("loot").forGetter(Kind::loot),
                Codec.STRING.optionalFieldOf("profession").forGetter(Kind::profession),
                Codec.doubleRange(0, 1).optionalFieldOf("share", 1.0).forGetter(Kind::share),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Kind::looks),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Kind::styles),
                Codec.STRING.listOf().optionalFieldOf("districts", List.of()).forGetter(Kind::districts),
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(Kind::requiresMod))
                .apply(i, Kind::new));

        /** The blocks a field names: an id, or {@code #a_tag}. Empty when nothing of it exists. */
        public static List<Material> blocks(String name) {
            if (name.startsWith("#"))
                return MaterialTags.resolve(MaterialTags.key(name.substring(1)));
            Material m = Material.of(name);
            return m == null || m.getBlock() == net.minecraft.world.level.block.Blocks.AIR ? List.of() : List.of(m);
        }

        public ResourceLocation professionId(ShopTrade of) {
            ResourceLocation own = profession.map(ResourceLocation::tryParse).orElse(null);
            return own != null ? own : of.profession();
        }
    }

    public record Entry(ResourceLocation id, Kind kind, ShopTrade trade) {
    }

    public static final ResourceKey<Registry<Kind>> KINDS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "shop_kind"));

    private static volatile Map<ShopTrade, List<Entry>> byTrade = Map.of();
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Reads the registry off a loaded level, in id order, so the same files deal the same shops. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Kind> registry = access.registryOrThrow(KINDS);
            List<Map.Entry<ResourceKey<Kind>, Kind>> files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            Map<ShopTrade, List<Entry>> found = new java.util.EnumMap<>(ShopTrade.class);
            int n = 0;
            for (Map.Entry<ResourceKey<Kind>, Kind> e : files) {
                Kind k = e.getValue();
                if (!k.requiresMod().map(m -> me.daddychurchill.CityWorld.platform.Platform.isModLoaded(m)).orElse(true) || k.share() <= 0)
                    continue;
                ShopTrade trade;
                try {
                    trade = ShopTrade.valueOf(k.trade().trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    if (WARNED.add(e.getKey().location().toString()))
                        CityWorldMod.LOGGER.warn("CityWorld shop kind {}: no trade '{}' (one of {})",
                                e.getKey().location(), k.trade(), List.of(ShopTrade.values()));
                    continue;
                }
                found.computeIfAbsent(trade, t -> new ArrayList<>()).add(new Entry(e.getKey().location(), k, trade));
                n++;
            }
            byTrade = Map.copyOf(found);
            if (n > 0 && WARNED.add("summary " + n))
                CityWorldMod.LOGGER.info("CityWorld shop kinds: {} for {} trade(s)", n, found.size());
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld shop kinds: could not read the registry: {}", e.toString());
        }
    }

    /** For a test: these kinds in place of the registry's; run the answer to put the registry's back. */
    public static Runnable bindForTest(Map<String, Kind> test) {
        Map<ShopTrade, List<Entry>> before = byTrade;
        Map<ShopTrade, List<Entry>> found = new java.util.EnumMap<>(ShopTrade.class);
        test.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            ShopTrade trade = ShopTrade.valueOf(e.getValue().trade().toUpperCase(Locale.ROOT));
            found.computeIfAbsent(trade, t -> new ArrayList<>()).add(new Entry(ResourceLocation.parse(e.getKey()), e.getValue(), trade));
        });
        byTrade = Map.copyOf(found);
        return () -> byTrade = before;
    }

    public static int count() {
        return byTrade.values().stream().mapToInt(List::size).sum();
    }

    private static boolean has(List<String> list, String value) {
        if (value == null)
            return false;
        for (String s : list)
            if (s.equalsIgnoreCase(value))
                return true;
        return false;
    }

    /**
     * The kind a shop of this trade in this chunk is, or null for the plain trade. One number from the world's seed
     * and the chunk, never from the lot's dice: the kinds' shares are laid end to end along 0..1 in id order and
     * the number falls in one of them or past them all.
     */
    /** Whether any bound kind goes by this name (a lot's interior description is the kind's name where one applies). */
    public static boolean named(String name) {
        if (name == null)
            return false;
        for (List<Entry> list : byTrade.values())
            for (Entry e : list)
                if (name.equals(e.kind().name()))
                    return true;
        return false;
    }

    public static Entry pick(CityWorldGenerator generator, ShopTrade trade, int chunkX, int chunkZ) {
        List<Entry> all = byTrade.get(trade);
        if (all == null || all.isEmpty())
            return null;
        String look = Palettes.lookOf(generator), district = Palettes.drawingDistrict();
        long seed = generator.getWorldSeed() ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L) ^ 0x53484F504B494E44L;
        double roll = new java.util.Random(seed).nextDouble(), upTo = 0;
        for (Entry e : all) {
            Kind k = e.kind();
            if (!k.looks().isEmpty() && !has(k.looks(), look))
                continue;
            if (!k.styles().isEmpty() && !has(k.styles(), generator.styleHere().name()))
                continue;
            if (!k.districts().isEmpty() && !has(k.districts(), district))
                continue;
            upTo += k.share();
            if (roll < upTo)
                return e;
        }
        return null;
    }
}
