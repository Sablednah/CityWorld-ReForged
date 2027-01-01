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
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlaceNames;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;

/**
 * Anything a pack wants in the city — a mob, an NPC from another mod, a parked vehicle, a block entity (a vending
 * machine, a mod's workstation) — by where it belongs: datapack registry {@code cityworld:spawn}, one file per thing
 * ({@code data/<ns>/cityworld/spawn/<name>.json}). Written straight into the chunk being generated, as a saved chunk
 * holds them, so nothing touches the live level (see the deadlock rule in CLAUDE.md).
 *
 * <p>A file names one of {@code entity} ({@code /summon} form: {@code "minecraft:villager{VillagerData:{...}}"}),
 * {@code vehicle} (a {@link Vehicles} kind: {@code car}, {@code fire_engine} ...) or {@code block} ({@code /setblock}
 * form, its data included; from 7.4 a property written {@code name=*} takes any of its values, afresh each time); where — {@code lots} (lot class names such as {@code ParkingLot}, or the lot kinds
 * {@code structure}, {@code road}, {@code roundabout}, {@code nature}), {@code districts} ({@code highrise},
 * {@code municipal}, {@code park} ... the district's building family), {@code styles} ({@code modern},
 * {@code apocalypse} ... or a world's own {@code world.look}), {@code places} (place names, {@link PlaceNames}), {@code environments} ({@code normal},
 * {@code nether}, {@code the_end}) and {@code land} ({@code any}, {@code cityworld}, {@code vanilla}), each empty for
 * any; {@code at} ({@code outdoors}: on top of the ground or a roof; {@code indoors}: a floor with something over it;
 * {@code anywhere}; {@code driveway}; and from 7.4 {@code facade}, {@code alley}, {@code sidewalk}, {@code market},
 * {@code roof} —
 * see {@link #placedSpots}); and how many: {@code odds} per chunk, then {@code count} to {@code count_max} of them. An entity
 * is kept (no despawning) unless {@code persistent} is false or its own data says otherwise.
 *
 * <p>Each file rolls on its own stream from the world seed, the chunk and its id, so adding or removing a file never
 * moves anything else. What CityWorld ships here is for other mods (Decocraft, Yuushya, DragN's Valiant Vehicles): a
 * world without them draws exactly what it drew before.
 */
public final class Spawns {

    private Spawns() {
    }

    public record Spawn(Optional<String> requiresMod, Optional<String> entity, Optional<String> vehicle,
            Optional<String> block, List<String> lots, List<String> schematics, List<String> districts,
            List<String> styles, List<String> places, List<String> environments, String land, String at,
            double odds, int count, int countMax, boolean persistent, int row, int stack, int lift, String run,
            Optional<String> structure, Optional<String> structureBottom, Optional<String> structureTop, int every,
            int fan, int spread, int per, boolean whole, boolean windows, int view, boolean grounded, int pad,
            Optional<Trail> trail, Optional<String> group) {

        private static final Codec<List<String>> LIST = Codec.STRING.listOf();

        /** The first sixteen fields (a record codec's limit); {@code row} rides beside them in {@link #CODEC}. */
        private static final com.mojang.serialization.MapCodec<Spawn> FIELDS = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(Spawn::requiresMod),
                Codec.STRING.optionalFieldOf("entity").forGetter(Spawn::entity),
                Codec.STRING.optionalFieldOf("vehicle").forGetter(Spawn::vehicle),
                Codec.STRING.optionalFieldOf("block").forGetter(Spawn::block),
                LIST.optionalFieldOf("lots", List.of()).forGetter(Spawn::lots),
                LIST.optionalFieldOf("schematics", List.of()).forGetter(Spawn::schematics),
                LIST.optionalFieldOf("districts", List.of()).forGetter(Spawn::districts),
                LIST.optionalFieldOf("styles", List.of()).forGetter(Spawn::styles),
                LIST.optionalFieldOf("places", List.of()).forGetter(Spawn::places),
                LIST.optionalFieldOf("environments", List.of()).forGetter(Spawn::environments),
                Codec.STRING.optionalFieldOf("land", "any").forGetter(Spawn::land),
                Codec.STRING.optionalFieldOf("at", "outdoors").forGetter(Spawn::at),
                Codec.doubleRange(0, 1).optionalFieldOf("odds", 1.0).forGetter(Spawn::odds),
                Codec.intRange(0, 64).optionalFieldOf("count", 1).forGetter(Spawn::count),
                Codec.intRange(0, 64).optionalFieldOf("count_max", 0).forGetter(Spawn::countMax),
                Codec.BOOL.optionalFieldOf("persistent", true).forGetter(Spawn::persistent))
                .apply(i, (a, b, c, d, e, f, g, h, j, k, l, m, n, o, q, r) ->
                        new Spawn(a, b, c, d, e, f, g, h, j, k, l, m, n, o, q, r, 1, 1, 0, "along", Optional.empty(),
                                Optional.empty(), Optional.empty(), 0, 1, 0, 0, false, false, 0, false, 0,
                                Optional.empty(), Optional.empty())));

        /** The fields past the sixteenth: how many side by side, and how many rows high. */
        private record Layout(int row, int stack, int lift, String run, Optional<String> structure,
                Optional<String> structureBottom, Optional<String> structureTop, int every, int fan, int spread,
                int per, boolean whole, boolean windows, int view, boolean grounded, int pad) {
            static final com.mojang.serialization.MapCodec<Layout> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.intRange(1, 24).optionalFieldOf("row", 1).forGetter(Layout::row),
                    Codec.intRange(1, 16).optionalFieldOf("stack", 1).forGetter(Layout::stack),
                    Codec.intRange(0, 64).optionalFieldOf("lift", 0).forGetter(Layout::lift),
                    Codec.STRING.optionalFieldOf("run", "along").forGetter(Layout::run),
                    Codec.STRING.optionalFieldOf("structure").forGetter(Layout::structure),
                    Codec.STRING.optionalFieldOf("structure_bottom").forGetter(Layout::structureBottom),
                    Codec.STRING.optionalFieldOf("structure_top").forGetter(Layout::structureTop),
                    Codec.intRange(0, 64).optionalFieldOf("every", 0).forGetter(Layout::every),
                    Codec.intRange(1, 8).optionalFieldOf("fan", 1).forGetter(Layout::fan),
                    Codec.intRange(0, 12).optionalFieldOf("spread", 0).forGetter(Layout::spread),
                    Codec.intRange(0, 256).optionalFieldOf("per", 0).forGetter(Layout::per),
                    Codec.BOOL.optionalFieldOf("whole", false).forGetter(Layout::whole),
                    Codec.BOOL.optionalFieldOf("windows", false).forGetter(Layout::windows),
                    Codec.intRange(0, 16).optionalFieldOf("view", 0).forGetter(Layout::view),
                    Codec.BOOL.optionalFieldOf("grounded", false).forGetter(Layout::grounded),
                    // 7.4: a slab pavement made whole this many cells round what stands on it too (from 7.6 all
                    // round; it was either side), for a model wider than its block (a vending machine two cells
                    // wide perched on a one-cell step)
                    Codec.intRange(0, 2).optionalFieldOf("pad", 0).forGetter(Layout::pad))
                    .apply(i, Layout::new));
        }

        public static final Codec<Spawn> CODEC = com.mojang.serialization.Codec.mapPair(
                com.mojang.serialization.Codec.mapPair(
                com.mojang.serialization.Codec.mapPair(FIELDS, Layout.CODEC)
                .xmap(p -> p.getFirst().withLayout(p.getSecond()),
                        sp -> com.mojang.datafixers.util.Pair.of(sp, new Layout(sp.row(), sp.stack(), sp.lift(), sp.run(),
                                sp.structure(), sp.structureBottom(), sp.structureTop(), sp.every(), sp.fan(),
                                sp.spread(), sp.per(), sp.whole(), sp.windows(), sp.view(), sp.grounded(), sp.pad()))),
                // (the thirty-third field, 7.6: both record codecs are full)
                Trail.CODEC.optionalFieldOf("trail"))
                .xmap(p -> p.getFirst().withTrail(p.getSecond()), sp -> com.mojang.datafixers.util.Pair.of(sp, sp.trail())),
                // (the thirty-fourth, 8.2) what kind of thing the file stands, by a name packs agree on: where a
                // world has a look and a file of the group names that look, the group's other files stand aside
                Codec.STRING.optionalFieldOf("group"))
                .xmap(p -> p.getFirst().withGroup(p.getSecond()), sp -> com.mojang.datafixers.util.Pair.of(sp, sp.group()))
                .codec();

        Spawn withLayout(Layout l) {
            return new Spawn(requiresMod, entity, vehicle, block, lots, schematics, districts, styles, places,
                    environments, land, at, odds, count, countMax, persistent, l.row(), l.stack(), l.lift(), l.run(),
                    l.structure(), l.structureBottom(), l.structureTop(), l.every(), l.fan(), l.spread(), l.per(),
                    l.whole(), l.windows(), l.view(), l.grounded(), l.pad(), trail, group);
        }

        Spawn withTrail(Optional<Trail> t) {
            return new Spawn(requiresMod, entity, vehicle, block, lots, schematics, districts, styles, places,
                    environments, land, at, odds, count, countMax, persistent, row, stack, lift, run, structure,
                    structureBottom, structureTop, every, fan, spread, per, whole, windows, view, grounded, pad, t,
                    group);
        }

        Spawn withGroup(Optional<String> g) {
            return new Spawn(requiresMod, entity, vehicle, block, lots, schematics, districts, styles, places,
                    environments, land, at, odds, count, countMax, persistent, row, stack, lift, run, structure,
                    structureBottom, structureTop, every, fan, spread, per, whole, windows, view, grounded, pad,
                    trail, g);
        }
    }

    public static final ResourceKey<Registry<Spawn>> SPAWNS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "spawn"));

    /**
     * 7.6, {@code trail}: a line of {@code block} over the ground from what a spawn file or a room's piece has just
     * stood, its last cell {@code end} (a trail of blood from somebody's remains, or out of a door, and the smear it
     * ends in). Between {@code min} and {@code max} cells long, as far as the way is clear, and not laid at all
     * when fewer than {@code min} fit; {@code odds} of one for each piece stood. It runs straight out from a wall
     * where the spot has one, and otherwise the first of the four ways that has room, from a random one. Each
     * block of it is turned to face back the way the trail came (its front, by the furniture map's
     * {@code facingOffset}). It lies on whole blocks only: on a pavement of slabs it would float.
     */
    public record Trail(String block, Optional<String> end, int min, int max, double odds) {
        public static final Codec<Trail> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("block").forGetter(Trail::block),
                Codec.STRING.optionalFieldOf("end").forGetter(Trail::end),
                Codec.intRange(1, 16).optionalFieldOf("min", 2).forGetter(Trail::min),
                Codec.intRange(1, 16).optionalFieldOf("max", 4).forGetter(Trail::max),
                Codec.doubleRange(0, 1).optionalFieldOf("odds", 1.0).forGetter(Trail::odds))
                .apply(i, Trail::new));

        /** How long this one is to be. */
        int length(Odds odds) {
            return max > min ? min + odds.getRandomInt(max - min + 1) : min;
        }
    }

    /**
     * A file, read: its id (the stream's salt), the entity's id and data or the block, already parsed. {@code named}:
     * the block properties the file itself writes ({@code [askew=true]}, {@code [colour=*]}).
     */
    record Bound(String id, Spawn spawn, String entityId, CompoundTag entityData, BlockState state,
            CompoundTag blockData, List<String> anyOf, List<String> named, net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> pool,
            BlockState trail, BlockState trailEnd) {
    }

    private static volatile List<Bound> bound = List.of();

    /**
     * 8.2, {@code group}: for each group, the looks its files name under {@code styles} (lower case). Two packs
     * that stand the same kind of thing (cables over a street) give their files one group name; in a world whose
     * look one of them names, that pack's files stand and the group's other files do not, so a look's dressing
     * replaces the plain one where a pool's look copy replaces the plain pool. A world with no look, and a group no
     * file keeps to the world's look, are as they were.
     */
    private static volatile java.util.Map<String, java.util.Set<String>> groupLooks = java.util.Map.of();

    /** Whether a file stands aside in this world: a file of its group names the world's look and it does not. */
    private static boolean shadowed(Spawn s, String look) {
        if (look == null || s.group().isEmpty() || containsIgnoreCase(s.styles(), look))
            return false;
        java.util.Set<String> looks = groupLooks.get(s.group().get());
        return looks != null && looks.contains(look.toLowerCase(Locale.ROOT));
    }

    /** Reads the registry off a loaded level; a file whose mod is absent is left out quietly, a broken one loudly. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Spawn> registry = access.registryOrThrow(SPAWNS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            var blockLookup = access.lookupOrThrow(Registries.BLOCK);
            List<Bound> out = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            for (var e : files) {
                String id = e.getKey().location().toString();
                Spawn s = e.getValue();
                if (!s.requiresMod().map(Spawns::loaded).orElse(true))
                    continue;
                try {
                    String entityId = null;
                    CompoundTag entityData = null, blockData = null;
                    BlockState state = null;
                    List<String> anyOf = new ArrayList<>(), named = new ArrayList<>();
                    net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> pool = null;
                    if (s.entity().isPresent()) {
                        String text = s.entity().get().trim();
                        int brace = text.indexOf('{');
                        entityId = (brace < 0 ? text : text.substring(0, brace)).trim();
                        if (!entityId.contains(":"))
                            entityId = "minecraft:" + entityId;
                        if (!loaded(entityId.substring(0, entityId.indexOf(':'))))
                            continue;
                        final String wanted = entityId; // the registry's keys, by name: the same on every line
                        if (BuiltInRegistries.ENTITY_TYPE.keySet().stream().noneMatch(k -> k.toString().equals(wanted))) {
                            problems.add(id + ": no entity '" + entityId + "'");
                            continue;
                        }
                        entityData = brace < 0 ? new CompoundTag() : parseCompound(text.substring(brace));
                    } else if (s.block().isPresent()) {
                        // name=* (7.4): any of that property's values, picked afresh for each one placed — a sign
                        // block with eight designs is one file, not eight. Taken out before vanilla's parser, which
                        // has no such form, and checked against the block once it is known.
                        String text = s.block().get();
                        java.util.regex.Matcher star = java.util.regex.Pattern.compile("([a-z0-9_]+)\\s*=\\s*\\*\\s*,?")
                                .matcher(text);
                        while (star.find())
                            anyOf.add(star.group(1));
                        if (!anyOf.isEmpty())
                            text = star.replaceAll("").replaceAll(",\\s*]", "]").replace("[]", "");
                        // "#tag" (7.6): one of a block tag's blocks, picked afresh for each one placed by the
                        // furniture map's weights: thirty shapes of a thing are one file, not thirty. Only
                        // `name=*` may follow it. A tag with nothing in it (its mod is absent) is no file.
                        if (text.trim().startsWith("#")) {
                            String tag = text.trim().substring(1);
                            if (tag.contains("["))
                                tag = tag.substring(0, tag.indexOf('[')).trim();
                            pool = me.daddychurchill.CityWorld.Support.MaterialTags.key(tag);
                            var members = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(pool);
                            if (members.isEmpty() || !members.get(0).isBlock())
                                continue;
                            // (the first of them stands for the file until one is picked: what it is laid out as)
                            text = BuiltInRegistries.BLOCK.getKey(members.get(0).getBlock()).toString();
                        }
                        var parsed = BlockStateParser.parseForBlock(blockLookup, text, true);
                        state = parsed.blockState();
                        // a block stands dry unless the file says otherwise (7.6): a mod's default state that never
                        // names `waterlogged` answers the property's first value, true, and the block floods the
                        // pavement it is stood on (Urban Decor's washing machine and floor lamp do, by /setblock)
                        if (state.hasProperty(BlockStateProperties.WATERLOGGED)
                                && !parsed.properties().containsKey(BlockStateProperties.WATERLOGGED))
                            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
                        blockData = parsed.nbt();
                        for (var prop : parsed.properties().keySet())
                            named.add(prop.getName());
                        named.addAll(anyOf);
                        for (String name : anyOf)
                            if (pool == null && state.getBlock().getStateDefinition().getProperty(name) == null)
                                throw new IllegalArgumentException("block " + text + " has no property '" + name + "'");
                    } else if (s.structure().isPresent()) {
                        for (String t : java.util.stream.Stream.of(s.structure(), s.structureBottom(), s.structureTop())
                                .flatMap(Optional::stream).toList())
                            if (ResourceLocation.tryParse(t) == null)
                                throw new IllegalArgumentException("'" + t + "' is not a structure id");
                    } else if (s.vehicle().isEmpty()) {
                        problems.add(id + ": names no entity, vehicle, block or structure");
                        continue;
                    }
                    BlockState trail = null, trailEnd = null;
                    if (s.trail().isPresent() && state != null) {
                        trail = dry(BlockStateParser.parseForBlock(blockLookup, s.trail().get().block(), true).blockState());
                        trailEnd = s.trail().get().end().isPresent()
                                ? dry(BlockStateParser.parseForBlock(blockLookup, s.trail().get().end().get(), true).blockState())
                                : trail;
                    }
                    out.add(new Bound(id, s, entityId, entityData, state, blockData, List.copyOf(anyOf), List.copyOf(named), pool, trail,
                            trailEnd));
                } catch (Exception ex) {
                    problems.add(id + ": " + ex.getMessage());
                }
            }
            java.util.Map<String, java.util.Set<String>> looks = new java.util.HashMap<>();
            for (Bound b : out)
                if (b.spawn().group().isPresent())
                    for (String style : b.spawn().styles())
                        looks.computeIfAbsent(b.spawn().group().get(), g -> new java.util.HashSet<>())
                                .add(style.toLowerCase(Locale.ROOT));
            groupLooks = java.util.Map.copyOf(looks);
            bound = List.copyOf(out);
            String report = out.size() + " file(s)" + (problems.isEmpty() ? "" : ", skipped: " + problems);
            if ((!out.isEmpty() || !problems.isEmpty()) && LOGGED.add(report))
                CityWorldMod.LOGGER.info("CityWorld spawns: {}", report);
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld spawns: could not read the registry: {}", e.toString());
        }
    }

    /** How many files this world uses (the self-test's count). */
    public static int count() {
        return bound.size();
    }

    public static CompoundTag parseCompound(String snbt) throws Exception {
        return TagParser.parseTag(snbt);
    }

    private static final java.util.Set<String> LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static boolean loaded(String mod) {
        return mod.equals("minecraft") || me.daddychurchill.CityWorld.platform.Platform.isModLoaded(mod);
    }

    /** Places what belongs in this chunk; called once a lot has drawn everything it draws. */
    public static void apply(CityWorldGenerator generator, PlatMap platmap, PlatLot lot, RealBlocks chunk) {
        List<Bound> list = bound;
        if (list.isEmpty() || lot == null)
            return;
        String place = null, city = null;
        java.util.Map<String, List<int[]>> found = new java.util.HashMap<>(); // the cells, read once per kind of spot
        Scan scan = new Scan(); // and the chunk's walls, read once for every band of them
        String look = me.daddychurchill.CityWorld.Support.Palettes.lookOf(generator);
        for (Bound b : list) {
            Spawn s = b.spawn();
            if (shadowed(s, look) || !matches(generator, platmap, lot, s))
                continue;
            // 8.2: a block that is a house's mailbox (#cityworld:fittings/house_mailbox) stands at the house's gate
            // in a world with gardens (Support/Gardens), so the file that scatters it along the pavements rests
            if (b.state() != null && s.at().equalsIgnoreCase("sidewalk")
                    && me.daddychurchill.CityWorld.Support.Gardens.enabled(generator)
                    && b.state().is(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_HOUSE_MAILBOX))
                continue;
            if (!s.places().isEmpty()) {
                if (place == null) {
                    place = PlaceNames.at(generator, chunk.sectionX, chunk.sectionZ);
                    // a real district (7.5) is in its city too: a rule for London spawns in Camden
                    city = PlaceNames.cityAt(generator, chunk.sectionX, chunk.sectionZ);
                }
                if (!containsIgnoreCase(s.places(), place) && !containsIgnoreCase(s.places(), city))
                    continue;
            }
            Odds odds = new Odds(generator.getWorldSeed() ^ ((long) chunk.sectionX * 341873128712L)
                    ^ ((long) chunk.sectionZ * 132897987541L) ^ ((long) b.id().hashCode() << 20));
            if (s.at().equalsIgnoreCase("market")) {
                // a market is a whole street: the roll is the street's, and the same for every file (see marketRoll)
                double roll = marketRoll(generator, lot, chunk.sectionX, chunk.sectionZ);
                if (roll < 0 || roll >= s.odds())
                    continue;
            } else if (s.per() > 0 && banded(s.at().toLowerCase(Locale.ROOT))) {
                // "per" (7.4): the odds and the count are for each "per" blocks of the band's height, so a tower's
                // wall is dressed to its top as its first storeys are (a count for the whole chunk thins with height)
                int from = generator.streetLevel + band(s.at().toLowerCase(Locale.ROOT))[0];
                java.util.Map<Integer, List<int[]>> slices = new java.util.TreeMap<>();
                for (int[] p : found.computeIfAbsent(s.at().toLowerCase(Locale.ROOT) + (s.windows() ? "+windows" : ""),
                        at -> placedSpots(generator, lot, chunk, s.at(), scan, glassToo(s.at(), s.windows()))))
                    if (!s.grounded() || !hangs(generator, chunk, scan, s.at(), p))
                        slices.computeIfAbsent((p[1] - from) / s.per(), k -> new ArrayList<>()).add(p);
                for (List<int[]> slice : slices.values()) {
                    if (!odds.playOdds(s.odds()))
                        continue;
                    int n = s.countMax() > s.count() ? s.count() + odds.getRandomInt(s.countMax() - s.count() + 1)
                            : s.count();
                    for (int k = 0; k < n && !slice.isEmpty(); k++) {
                        int[] p = slice.remove(odds.getRandomInt(slice.size()));
                        place(generator, chunk, b, p[0], p[1], p[2], p[3], odds);
                    }
                }
                continue;
            } else if (!odds.playOdds(s.odds()))
                continue;
            int n = s.countMax() > s.count() ? s.count() + odds.getRandomInt(s.countMax() - s.count() + 1) : s.count();
            if (n <= 0)
                continue;
            List<int[]> spots = new ArrayList<>(found.computeIfAbsent(
                    s.at().toLowerCase(Locale.ROOT) + (s.windows() ? "+windows" : ""),
                    at -> s.at().equalsIgnoreCase("driveway") ? drivewaySpots(generator, lot, chunk)
                            : placedSpots(generator, lot, chunk, s.at(), scan, glassToo(s.at(), s.windows()))));
            if (s.grounded())
                spots.removeIf(p -> hangs(generator, chunk, scan, s.at(), p));
            int[] clearing = clearing(s.at());
            for (int k = 0; k < n; k++) {
                if (clearing != null)
                    spots.removeIf(p -> taken(scan, p, clearing));
                if (spots.isEmpty())
                    break;
                int[] p = spots.remove(odds.getRandomInt(spots.size()));
                if (clearing != null)
                    take(chunk, scan, p, clearing);
                place(generator, chunk, b, p[0], p[1], p[2], p.length > 3 ? p[3] : -1, odds);
            }
        }
    }

    private static boolean matches(CityWorldGenerator generator, PlatMap platmap, PlatLot lot, Spawn s) {
        if (!s.lots().isEmpty() && !containsIgnoreCase(s.lots(), lot.getClass().getSimpleName())
                && !(lot.style != null && containsIgnoreCase(s.lots(), lot.style.name()))
                // a building kind by its id: "cityworld:fire_station" (worldgen/BuildingCatalog)
                && !(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot data
                        && containsIgnoreCase(s.lots(), data.entry().id()))
                && !(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.SquareLot square
                        && containsIgnoreCase(s.lots(), square.entry().id()))
                && !(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.PyramidLot pyramid
                        && containsIgnoreCase(s.lots(), pyramid.entry().id()))
                // a roundabout with a market in its middle, by a name of its own
                && !(marketIsland(lot) && containsIgnoreCase(s.lots(), "RoundaboutMarket")))
            return false;
        // a kind that keeps itself plain (walls.dressed false: a place of worship) takes only the files that name it
        if (undressed(lot) && !containsIgnoreCase(s.lots(), BuildingCatalog.entryOf(lot).id()))
            return false;
        if (!s.schematics().isEmpty() && !(lot instanceof me.daddychurchill.CityWorld.Clipboard.ClipboardLot cl
                && containsIgnoreCase(s.schematics(), cl.getClip().name)))
            return false;
        if (!s.districts().isEmpty()) {
            var family = platmap.context == null ? null : platmap.context.getSchematicFamily();
            if (family == null || !containsIgnoreCase(s.districts(), family.name()))
                return false;
        }
        // a style, or the world's own look (settings world.look, 7.4): how a pack keeps a file to its world type
        if (!s.styles().isEmpty() && !containsIgnoreCase(s.styles(), generator.styleHere().name())) {
            String look = me.daddychurchill.CityWorld.Support.Palettes.lookOf(generator);
            if (look == null || !containsIgnoreCase(s.styles(), look))
                return false;
        }
        if (!s.environments().isEmpty() && !containsIgnoreCase(s.environments(), generator.worldEnvironment.name()))
            return false;
        boolean vanillaLand = generator.citySites != null;
        return switch (s.land().toLowerCase(Locale.ROOT)) {
            case "cityworld" -> !vanillaLand;
            case "vanilla" -> vanillaLand;
            default -> true;
        };
    }

    /** Whether a lot is the middle of a roundabout that holds a market ({@code cities.lots.marketRoundabouts}). */
    static boolean marketIsland(PlatLot lot) {
        return lot instanceof me.daddychurchill.CityWorld.Plats.Urban.RoundaboutCenterLot round && round.isMarket();
    }

    /** Whether a lot is a building kind that says {@code walls.dressed: false}. */
    private static boolean undressed(PlatLot lot) {
        return (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot
                || lot instanceof me.daddychurchill.CityWorld.Plats.Urban.PyramidLot)
                && !BuildingCatalog.entryOf(lot).kind().walls().dressed();
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String s : list)
            if (s.equalsIgnoreCase(value))
                return true;
        return false;
    }

    /** A slab on the bottom half of its cell: a floor to stand a thing on, once it is made whole (see place). */
    /** Whether the furniture map lays this block out over more than one cell of ground (a car, a couch). */
    private static boolean laidWide(BlockState state) {
        for (var part : CityWorldDataMaps.furnitureFor(me.daddychurchill.CityWorld.compat.Material.of(state.getBlock())).cells())
            if (part.up() == 0 && (part.right() != 0 || part.back() != 0))
                return true;
        return false;
    }

    /**
     * 7.6: whether a piece laid out over several cells of ground may stand here: a whole block under every cell of
     * its foot, or, for a foot of up to nine cells (three by three: a bench, somebody's remains, a portable
     * toilet), a bottom slab that {@link #wholeUnder} then makes whole. On a pavement of slabs the slab under a
     * piece's own block alone was made whole, and a wrecked car six cells long stood half a block up on one stone
     * (owner, 2026-12-10). A piece that hangs (nothing under its own block) is not judged. (Three cells until
     * the cells a piece's model lies over were held for it: "wcs need bigger footprint on slabs. footprints in
     * general seem a big variable", owner, 2026-12-11. A car is twelve and more: it stands on whole blocks.)
     */
    private static boolean footing(RealBlocks chunk, int x, int y, int z,
            me.daddychurchill.CityWorld.compat.Material piece, me.daddychurchill.CityWorld.compat.BlockFace facing) {
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        // (a piece stood a cell up over cells it holds below its own block, a mod's raised block and a file's
        // `lift`, has its foot down there: a hummer stood at a pavement's height with its wheels over the road)
        int low = lowest(cells, y);
        if (!chunk.insideXYZ(x, low - 1, z) || chunk.isEmpty(x, low - 1, z))
            return true;
        int foot = 0;
        for (int[] c : cells)
            if (c[1] == low)
                foot++;
        if (foot < 2)
            return true;
        for (int[] c : cells)
            if (c[1] == low && !(chunk.insideXYZ(c[0], low - 1, c[2]) && (chunk.isSturdyTop(c[0], low - 1, c[2])
                    || foot <= SLAB_FOOT && bottomSlab(chunk, c[0], low - 1, c[2]))))
                return false;
        return true;
    }

    /** The biggest foot, in cells, that a slab pavement is made whole under: three by three. */
    private static final int SLAB_FOOT = 9;

    private static int lowest(int[][] cells, int y) {
        int low = y;
        for (int[] c : cells)
            low = Math.min(low, c[1]);
        return low;
    }

    /**
     * 7.6: a piece laid out over several cells stands on the growth and litter in its way, which goes: a ruin's
     * street is so strewn with moss carpet that a car six cells long found no clear place on any road in 289
     * chunks, and stood only on the pavements (seed 8675309, Apocalypse). True when every cell is free or holds
     * only {@link #COVER}, which is then cleared; nothing is touched when one cell holds anything else.
     */
    private static boolean uncovered(RealBlocks chunk, int x, int y, int z,
            me.daddychurchill.CityWorld.compat.Material piece, me.daddychurchill.CityWorld.compat.BlockFace facing) {
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        for (int[] c : cells)
            if (!chunk.insideXYZ(c[0], c[1], c[2]) || !free(chunk, c[0], c[1], c[2]))
                return false;
        for (int[] c : cells)
            uncover(chunk, c[0], c[1], c[2]);
        return true;
    }

    /**
     * 7.6: the growth and litter that is no obstacle to a spawn file ({@code #cityworld:cover}: moss carpet, leaf
     * litter, grass, ferns, small flowers, a layer of snow, vines): a cell that holds only that is as good as free,
     * and what is placed there takes its place. An overgrown ruin's streets are strewn with it.
     */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> COVER =
            me.daddychurchill.CityWorld.Support.MaterialTags.key("cityworld:cover");

    private static boolean cover(RealBlocks chunk, int x, int y, int z) {
        BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
        return !state.isAir() && state.is(COVER);
    }

    /** Empty, or holding only {@link #COVER}. */
    private static boolean free(RealBlocks chunk, int x, int y, int z) {
        return chunk.isEmpty(x, y, z) || cover(chunk, x, y, z);
    }

    /** The cover in a cell that is about to be built in, taken away. */
    private static void uncover(RealBlocks chunk, int x, int y, int z) {
        if (chunk.insideXYZ(x, y, z) && cover(chunk, x, y, z))
            chunk.getActualBlock(x, y, z).setBlockData(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
    }

    /** The bottom slabs under the foot of a piece that {@link #footing} let stand, made whole. */
    private static void wholeUnder(RealBlocks chunk, int x, int y, int z,
            me.daddychurchill.CityWorld.compat.Material piece, me.daddychurchill.CityWorld.compat.BlockFace facing) {
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        int low = lowest(cells, y);
        y = low;
        for (int[] c : cells)
            if (c[1] == y && chunk.insideXYZ(c[0], y - 1, c[2]) && bottomSlab(chunk, c[0], y - 1, c[2]))
                chunk.getActualBlock(c[0], y - 1, c[2]).setBlockData(chunk.getActualBlock(c[0], y - 1, c[2])
                        .getBlockData().setValue(BlockStateProperties.SLAB_TYPE,
                                net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), false);
    }

    static boolean bottomSlab(RealBlocks chunk, int x, int y, int z) {
        BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
        return state.hasProperty(BlockStateProperties.SLAB_TYPE)
                && state.getValue(BlockStateProperties.SLAB_TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
    }

    /**
     * The cells a thing may stand in, in a fixed order: feet and head clear, a sturdy top underfoot (or a bottom
     * slab, which the thing then makes whole: it would float half a block over a slab). Outdoors is the
     * first such cell down each column (ground, a roof, a road); indoors any with something within 16 blocks over it.
     */
    static List<int[]> spots(CityWorldGenerator generator, RealBlocks chunk, String at) {
        boolean outdoors = !"indoors".equalsIgnoreCase(at), indoors = !"outdoors".equalsIgnoreCase(at);
        int low = generator.streetLevel - 48; // below the world, cells read as void air: nothing to stand on
        int high = worldTop(chunk) - 1;
        List<int[]> out = new ArrayList<>();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = high;
                while (top > low && free(chunk, x, top, z))
                    top--;
                if (outdoors && top > low && top + 2 < high && (chunk.isSturdyTop(x, top, z) || bottomSlab(chunk, x, top, z)))
                    out.add(new int[] { x, top + 1, z });
                if (!indoors)
                    continue;
                for (int y = low + 1; y < top - 1; y++) {
                    if (!free(chunk, x, y, z) || !free(chunk, x, y + 1, z)
                            || !(chunk.isSturdyTop(x, y - 1, z) || bottomSlab(chunk, x, y - 1, z)))
                        continue;
                    for (int up = y + 2; up < Math.min(top + 1, y + 17); up++)
                        if (!chunk.isEmpty(x, up, z)) {
                            out.add(new int[] { x, y, z });
                            break;
                        }
                }
            }
        return out;
    }

    /**
     * {@code at: market} (7.4): a number in [0, 1) for the street this road chunk belongs to — the run of road between
     * two junctions — or -1 when the chunk is a junction or no road. A file dresses the street when the number is
     * under its {@code odds}, so {@code odds} is the share of streets that are markets; and since the number is the
     * street's alone, every file agrees which streets those are (a file with lower odds dresses some of the same
     * ones, never others). Roads run on platmap lines 2 and 7, five chunks apart.
     */
    /**
     * Whether this road chunk is on a pedestrian market street ({@code cities.marketStreets}, 7.4): the street's
     * market roll is under the setting. Such a street is paved at the sidewalk's level (RoadLot), so a market file
     * whose {@code odds} is no more than the setting dresses only streets with no traffic.
     */
    public static boolean pedestrianStreet(CityWorldGenerator generator, PlatLot lot, int chunkX, int chunkZ) {
        double share = generator.getSettings().cities.marketStreets();
        if (share <= 0.0)
            return false;
        double roll = marketRoll(generator, lot, chunkX, chunkZ);
        return roll >= 0 && roll < share;
    }

    /**
     * A street's number: the same for every road chunk between two junctions of the road grid, another for the next
     * street. {@code Long.MIN_VALUE} for a junction, or a road off the grid.
     */
    public static long streetKey(int chunkX, int chunkZ) {
        int lx = Math.floorMod(chunkX, PlatMap.Width), lz = Math.floorMod(chunkZ, PlatMap.Width);
        boolean onNS = lx == 2 || lx == 7, onWE = lz == 2 || lz == 7;
        if (onNS == onWE)
            return Long.MIN_VALUE;
        long a = onWE ? chunkZ : chunkX, along = Math.floorDiv((onWE ? chunkX : chunkZ) - 3, 5);
        return (a * 0xC2B2AE3D27D4EB4FL) ^ (along * 0x165667B19E3779F9L) ^ (onWE ? 0x5745L : 0x4E53L);
    }

    /**
     * Whether this road chunk is on a boulevard ({@code cities.boulevards}, 7.4): a street with a row of trees down
     * each pavement. One roll a street, its own; a pedestrian market street is never one, nor any street of a world
     * made before 7.4.
     */
    public static boolean boulevard(CityWorldGenerator generator, PlatLot lot, int chunkX, int chunkZ) {
        double share = generator.getSettings().cities.boulevards();
        long key = streetKey(chunkX, chunkZ);
        if (share <= 0.0 || !generator.buildingKinds || key == Long.MIN_VALUE || lot.style != PlatLot.LotStyle.ROAD
                || pedestrianStreet(generator, lot, chunkX, chunkZ))
            return false;
        long h = generator.getWorldSeed() ^ 0x626F756C65766172L ^ key; // "boulevar"
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53 < share;
    }

    static double marketRoll(CityWorldGenerator generator, PlatLot lot, int chunkX, int chunkZ) {
        // a square from a building kind (cityworld:square) is a market wherever it is: every market file dresses it
        if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.SquareLot || marketIsland(lot))
            return 0;
        if (lot.style != PlatLot.LotStyle.ROAD)
            return -1;
        int lx = Math.floorMod(chunkX, PlatMap.Width), lz = Math.floorMod(chunkZ, PlatMap.Width);
        boolean onNS = lx == 2 || lx == 7, onWE = lz == 2 || lz == 7;
        if (onNS == onWE)
            return -1; // a junction (or a road off the grid): left to the traffic
        long a = onWE ? chunkZ : chunkX, along = Math.floorDiv((onWE ? chunkX : chunkZ) - 3, 5); // junction to junction
        long h = generator.getWorldSeed() ^ 0x6D61726B65745F73L ^ (onWE ? 0x5745L : 0x4E53L); // "market_s"
        h ^= a * 0xC2B2AE3D27D4EB4FL;
        h ^= along * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    /**
     * {@link #spots} plus the places a street is dressed from (7.4), each cell with the yaw that faces away from the
     * wall it is against where there is one:
     * <ul>
     * <li>{@code facade} — an open-air cell against a building's outside wall, 3 to 6 blocks above the street (over
     * the shopfronts, clear of heads); {@code facade:8-20} gives the band in blocks above the street;</li>
     * <li>{@code alley} — an open-air cell at ground level against a building's wall, in the building's own lot: the
     * gap between two buildings, where the bins go;</li>
     * <li>{@code sidewalk} — a cell on the pavement of a road lot: stalls, kiosks, vendors;</li>
     * <li>{@code gap} — an {@code alley} cell with another wall facing it at most 4 cells across (or {@code gap:n}): the
 * narrow slot between two buildings;</li>
 * <li>{@code market} — a cell on the roadway of a street that is a market ({@link #marketRoll}): the file's
     * {@code odds} is the share of streets, and {@code count} is per chunk of such a street;</li>
     * <li>{@code roof} — an open-air cell at least 8 blocks above the street.</li>
     * <li>{@code clearing:WxL} (8.3) — the middle of a level, open patch of ground that size ({@link #clearings}).</li>
     * </ul>
     * The wall must stand in the same chunk as the cell (a wall flush with its chunk's edge has its outside in the
     * next chunk, which is not searched), and be a wall a thing can hang on: a full block, not glass.
     */
    static List<int[]> placedSpots(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, String at) {
        return placedSpots(generator, lot, chunk, at, new Scan());
    }

    /**
     * One chunk's reading, made once and shared by every file placed in it: the top of each column (this chunk's and
     * the ring of columns round it), the cells against its walls, and whether it is a bridge.
     */
    static final class Scan {
        private final int[] tops = new int[18 * 18];
        private final int[] rooted = new int[18 * 18];
        private final int[] ceilings = new int[9];
        private List<int[]> walls, wallsAndWindows;
        private Boolean bridge;
        private final Boolean[] foreign = new Boolean[4];
        /** The cells of this chunk a thing on a clearing has been given: an entity is seen by no other file. */
        private final boolean[] taken = new boolean[16 * 16];

        Scan() {
            java.util.Arrays.fill(tops, Integer.MIN_VALUE);
            java.util.Arrays.fill(rooted, Integer.MIN_VALUE);
            java.util.Arrays.fill(ceilings, Integer.MIN_VALUE);
        }
    }

    /** The highest cell that can hold a block in the chunk a column stands in: its top filled section. */
    private static int ceiling(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int z) {
        int dx = x < 0 ? -1 : x > 15 ? 1 : 0, dz = z < 0 ? -1 : z > 15 ? 1 : 0, i = (dx + 1) * 3 + dz + 1;
        if (scan.ceilings[i] == Integer.MIN_VALUE) {
            int high = worldTop(chunk) - 1;
            try {
                var access = chunk.getWorld().getChunk(chunk.sectionX + dx, chunk.sectionZ + dz);
                int index = access.getHighestFilledSectionIndex();
                if (index >= 0)
                    high = Math.min(high, (access.getSectionYFromSectionIndex(index) << 4) + 15
                            - ShiftedRegion.shiftOf(chunk.getWorld()));
                else
                    high = generator.streetLevel;
            } catch (RuntimeException e) {
                // a chunk that cannot be read: look from the top
            }
            scan.ceilings[i] = high;
        }
        return scan.ceilings[i];
    }

    /** The highest block of a column (x and z from -1 to 16), never below the street. */
    private static int top(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int z) {
        int i = (x + 1) * 18 + z + 1;
        if (scan.tops[i] == Integer.MIN_VALUE) {
            int top = Math.max(generator.streetLevel, ceiling(generator, chunk, scan, x, z));
            while (top > generator.streetLevel && chunk.isEmpty(x, top, z))
                top--;
            scan.tops[i] = top;
        }
        return scan.tops[i];
    }

    /**
     * Every open-air cell against a wall, at any height: x, y, z and the yaw that faces away from the wall. A wall is
     * two cells of backing, one on the other, and the lower of them above the pavement: a kerb, a planter or a
     * park's low wall is not one (a junction box stood in a roundabout and girders round a park, owner 2026-11-25).
     */
    private static List<int[]> walls(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Scan scan) {
        return walls(generator, lot, chunk, scan, false);
    }

    /**
     * Whether the chunk on one side belongs to another district. Its buildings are dressed by its own district's
     * files, from its own chunks: a street on a district's edge hung the next district's wall with its own kit
     * (ducts and cables on a clean tower's ledges, owner 2026-11-26).
     */
    private static boolean foreign(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int side, int dx, int dz) {
        if (scan.foreign[side] == null) {
            String here = me.daddychurchill.CityWorld.Support.Palettes
                    .districtOf(generator.getPlatMap(chunk.sectionX, chunk.sectionZ));
            String there = me.daddychurchill.CityWorld.Support.Palettes
                    .districtOf(generator.getPlatMap(chunk.sectionX + dx, chunk.sectionZ + dz));
            boolean other = here != null && there != null && !here.equals(there);
            if (!other)
                try {
                    // ...or a building that keeps itself plain: the street beside it hangs nothing on its wall
                    PlatMap map = generator.getPlatMap(chunk.sectionX + dx, chunk.sectionZ + dz);
                    PlatLot next = map == null ? null : map.getMapLot(chunk.sectionX + dx, chunk.sectionZ + dz);
                    other = next != null && (undressed(next)
                            // ...or a road's bridge, whose side stood over the water like a wall: air conditioners
                            // and ducts hung along it (8.2, worlds stamped 82; seen in the owner's world, 2026-12-29)
                            || generator.flatWalls && next instanceof me.daddychurchill.CityWorld.Plats.RoadLot road
                                    && road.isBridge(generator, chunk.sectionX + dx, chunk.sectionZ + dz));
                } catch (RuntimeException e) {
                    other = false;
                }
            scan.foreign[side] = other;
        }
        return scan.foreign[side];
    }

    /** A wall behind a cell: full and solid, or (for a file that says {@code windows}) a pane of its glass. */
    private static boolean backing(RealBlocks chunk, int x, int y, int z, me.daddychurchill.CityWorld.compat.BlockFace face,
            boolean windows) {
        return chunk.isWallBacking(x, y, z, face) || (windows && chunk.isGlass(x, y, z) && !chunk.isLettered(x, y, z));
    }

    private static List<int[]> walls(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Scan scan, boolean windows) {
        if (windows ? scan.wallsAndWindows != null : scan.walls != null)
            return windows ? scan.wallsAndWindows : scan.walls;
        int street = generator.streetLevel, high = worldTop(chunk) - 1;
        // the yaw that faces away from a wall at (dx, dz): 0 south, 90 west, 180 north, 270 east
        int[][] sides = { { -1, 0, 270 }, { 1, 0, 90 }, { 0, -1, 0 }, { 0, 1, 180 } };
        me.daddychurchill.CityWorld.compat.BlockFace[] toward = { me.daddychurchill.CityWorld.compat.BlockFace.EAST,
                me.daddychurchill.CityWorld.compat.BlockFace.WEST, me.daddychurchill.CityWorld.compat.BlockFace.SOUTH,
                me.daddychurchill.CityWorld.compat.BlockFace.NORTH }; // the wall's face the cell is in front of
        List<int[]> out = new ArrayList<>();
        int[] beside = new int[4];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = top(generator, chunk, scan, x, z), limit = Integer.MIN_VALUE;
                for (int k = 0; k < sides.length; k++) {
                    // the wall may stand in the next chunk: a building flush with its chunk's edge has its outside
                    // here (decoration reads one chunk round; the walls there came from the noise pass, so the
                    // answer does not depend on which chunk was decorated first)
                    int nx = x + sides[k][0], nz = z + sides[k][1];
                    // on a road the walls are the buildings beside it, in the next chunk: anything standing in
                    // the road chunk itself is a statue, a booth or a sign
                    beside[k] = lot.style == PlatLot.LotStyle.ROAD && nx >= 0 && nx <= 15 && nz >= 0 && nz <= 15
                            ? Integer.MIN_VALUE : top(generator, chunk, scan, nx, nz);
                    limit = Math.max(limit, beside[k]);
                }
                for (int y = Math.max(street + 1, top + 1); y <= Math.min(limit, high); y++) // open air: nothing over it
                    for (int k = 0; k < sides.length; k++) {
                        if (beside[k] < y)
                            continue;
                        if (faces(generator, chunk, scan, x, y, z, k, sides, toward, beside[k], windows, street)) {
                            // ...and the cell is outside it: the inside of a chimney, a flue or a light well is
                            // walled in on all four sides (fans and vents hung inside a smokestack, owner 2026-11-26)
                            if (!walledIn(chunk, x, y, z))
                                out.add(new int[] { x, y, z, sides[k][2] });
                            break;
                        }
                    }
                // ...and the cells in the lee of the floors above: a building that thins as it drops has its lower
                // wall under an overhang, and went bare from there to the pavement (a megabuilding's lower twenty
                // blocks, owner 2026-11-27). Open sky within LEE cells straight out from the wall, and nothing in
                // the column for CLEAR cells below: the band between two ledges of a wall that goes in and out stays
                // as it was (only its ridges dressed: "is good").
                for (int k = 0; k < sides.length && top > street + 1; k++) {
                    if (beside[k] <= street + 1)
                        continue;
                    int open = Integer.MAX_VALUE;
                    for (int d = 1; d <= LEE; d++) {
                        int cx = x - sides[k][0] * d, cz = z - sides[k][1] * d;
                        if (cx < -1 || cx > 16 || cz < -1 || cz > 16)
                            break;
                        open = Math.min(open, top(generator, chunk, scan, cx, cz));
                    }
                    if (open >= top - 1)
                        continue;
                    for (int y = Math.max(street + 1, open + 1); y < top && y <= Math.min(beside[k], high); y++) {
                        if (!free(chunk, x, y, z) || !inLee(generator, chunk, scan, x, y, z, sides[k])
                                || !clearBelow(chunk, x, y, z, street)
                                || !faces(generator, chunk, scan, x, y, z, k, sides, toward, beside[k], windows, street))
                            continue;
                        out.add(new int[] { x, y, z, sides[k][2] });
                    }
                }
            }
        if (windows)
            return scan.wallsAndWindows = out;
        return scan.walls = out;
    }

    /** How far under an overhang a wall is still an outside wall, and how much clear air a cell there has below it. */
    private static final int LEE = 3, CLEAR = 8;

    /** Whether a cell has a wall on one side: two cells of backing, one on the other, neither of them a post's. */
    private static boolean faces(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int y, int z, int k,
            int[][] sides, me.daddychurchill.CityWorld.compat.BlockFace[] toward, int beside, boolean windows, int street) {
        int nx = x + sides[k][0], nz = z + sides[k][1];
        // the next chunk's wall, in another district: that district's own files dress it
        if ((nx < 0 || nx > 15 || nz < 0 || nz > 15) && foreign(generator, chunk, scan, k, sides[k][0], sides[k][1]))
            return false;
        // a wall, not a thing that happens to be a block: a street lamp's head took an air-conditioner and a sign
        // (owner's screenshot, 2026-11-24). Two cells of it, one on the other.
        // ...and neither of them a post: a crane's mast, a pole and a pylon stand alone, a wall has something
        // beside it (vent boxes hung off a quay's derrick, owner 2026-11-25)
        if (!backing(chunk, nx, y, nz, toward[k], windows) || standsAlone(chunk, nx, y, nz, x, z))
            return false;
        return (beside > y && backing(chunk, nx, y + 1, nz, toward[k], windows) && !standsAlone(chunk, nx, y + 1, nz, x, z))
                || (y - 1 > street + 1 && backing(chunk, nx, y - 1, nz, toward[k], windows)
                        && !standsAlone(chunk, nx, y - 1, nz, x, z));
    }

    /** How much empty air under a thing makes it a thing in the air, and how deep into a wall a footing is looked for. */
    private static final int AFLOAT = 12, FOOTING = 4;

    /**
     * How high a column is built up from the street without a break: its highest block that has no more than
     * {@link #AFLOAT} empty cells under it, nor has any block below it. Above that, whatever the column holds hangs
     * in the air.
     */
    private static int rooted(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int z) {
        boolean kept = x >= -1 && x <= 16 && z >= -1 && z <= 16;
        int i = (x + 1) * 18 + z + 1;
        if (kept && scan.rooted[i] != Integer.MIN_VALUE)
            return scan.rooted[i];
        int cx = Math.max(-1, Math.min(16, x)), cz = Math.max(-1, Math.min(16, z));
        int high = ceiling(generator, chunk, scan, cx, cz), last = generator.streetLevel;
        for (int y = last + 1; y <= high && y - last <= AFLOAT + 1; y++)
            if (!chunk.isEmpty(x, y, z))
                last = y;
        if (kept)
            scan.rooted[i] = last;
        return last;
    }

    /**
     * Whether a spot is on something that hangs in the air, for a file that says {@code grounded} (7.4): a spot
     * against a wall ({@code facade}, {@code alley}, {@code gap}) by its wall, any other by what it stands on. A
     * police spinner hovering over a roof wore six neon signs on its flank (owner, 2026-11-30: "the police spinners
     * get signs on them lol", and then: "the odd bit of cable, ducting, vent on spinners and blimps was actually
     * kinda cool. So just signs/billboards that needed to hold off them"): so it is the file's own choice.
     */
    private static boolean hangs(CityWorldGenerator generator, RealBlocks chunk, Scan scan, String at, int[] p) {
        String kind = at.toLowerCase(Locale.ROOT);
        if (p.length > 3 && (onWall(kind) || kind.startsWith("alley") || kind.equals("wallfoot") || kind.startsWith("gap"))) {
            // the wall is the other way from the yaw that faces away from it: 0 south, 90 west, 180 north, 270 east
            int dx = p[3] == 270 ? -1 : p[3] == 90 ? 1 : 0, dz = p[3] == 0 ? -1 : p[3] == 180 ? 1 : 0;
            return (dx != 0 || dz != 0) && afloat(generator, chunk, scan, p[0] + dx, p[1], p[2] + dz, new int[] { dx, dz });
        }
        if (kind.startsWith("overstreet"))
            return false; // a span's ends are the street's walls, read by the road: not judged here
        return rooted(generator, chunk, scan, p[0], p[2]) < p[1] - 1;
    }

    /**
     * Whether a wall's block hangs in the air: neither its own column nor any of the {@link #FOOTING} behind it (a
     * storey that juts out has the building under it a little way in) is built up to it from the street.
     */
    private static boolean afloat(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int y, int z, int[] side) {
        for (int d = 0; d <= FOOTING; d++)
            if (rooted(generator, chunk, scan, x + side[0] * d, z + side[1] * d) >= y)
                return false;
        return true;
    }

    /** Whether a covered cell has open sky within {@link #LEE} cells straight out from its wall, nothing between. */
    private static boolean inLee(CityWorldGenerator generator, RealBlocks chunk, Scan scan, int x, int y, int z, int[] side) {
        for (int d = 1; d <= LEE; d++) {
            int cx = x - side[0] * d, cz = z - side[1] * d;
            if (cx < -1 || cx > 16 || cz < -1 || cz > 16 || !chunk.isEmpty(cx, y, cz))
                return false;
            if (top(generator, chunk, scan, cx, cz) < y)
                return true;
        }
        return false;
    }

    /** Whether nothing stands in a cell's column for {@link #CLEAR} cells below it, or down to the pavement. */
    private static boolean clearBelow(RealBlocks chunk, int x, int y, int z, int street) {
        for (int below = y - 1; below >= y - CLEAR && below > street + 1; below--)
            if (!chunk.isEmpty(x, below, z))
                return false;
        return true;
    }

    /**
     * The highest cell a spawn may fill: the world's own top, not the 256 the generator's old terrain ceiling
     * stood at (a tower sixty floors high stands past it, and its top third went undressed: owner, 2026-11-26).
     */
    static int worldTop(RealBlocks chunk) {
        return (chunk.getWorld().getMaxBuildHeight() - 1) - ShiftedRegion.shiftOf(chunk.getWorld()) - 1;
    }

    /** Whether an open cell has something within four cells of it on all four sides: the inside of a shaft. */
    private static boolean walledIn(RealBlocks chunk, int x, int y, int z) {
        for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            boolean met = false;
            for (int k = 1; k <= 4 && !met; k++)
                met = !chunk.isEmpty(x + d[0] * k, y, z + d[1] * k);
            if (!met)
                return false;
        }
        return true;
    }

    /**
     * Whether a block is a post's: nothing beside it on its own level, any of the eight ways (the column that holds
     * the cell being dressed, at {@code fromX, fromZ}, aside: that is open air by the time this is asked).
     */
    private static boolean standsAlone(RealBlocks chunk, int x, int y, int z, int fromX, int fromZ) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx == 0 && dz == 0) || (x + dx == fromX && z + dz == fromZ))
                    continue;
                if (!chunk.isEmpty(x + dx, y, z + dz))
                    return false;
            }
        return true;
    }

    /** A facade band in blocks above the street, {from, to}: 3 to 6, or as {@code facade:a-b} (or {@code facade:a}) says. */
    /** How far past a road chunk's edge a building's wall may stand and still be the street's (its lot's inset). */
    private static final int REACH = 4;

    /**
     * The wall beside a street at one place along it and one height: the across-street coordinate (chunk cells,
     * so under 0 or over 15) of the first thing met going out past the chunk's edge, where that thing is a wall
     * facing the street; {@code Integer.MIN_VALUE} for none within {@link #REACH}, or something that is no wall.
     */
    private static int wallBeyond(RealBlocks chunk, boolean alongX, int a, int y, int side) {
        for (int d = 1; d <= REACH; d++) {
            int c = side < 0 ? -d : 15 + d;
            int x = alongX ? a : c, z = alongX ? c : a;
            if (chunk.isEmpty(x, y, z))
                continue;
            me.daddychurchill.CityWorld.compat.BlockFace face = alongX
                    ? (side < 0 ? me.daddychurchill.CityWorld.compat.BlockFace.SOUTH : me.daddychurchill.CityWorld.compat.BlockFace.NORTH)
                    : (side < 0 ? me.daddychurchill.CityWorld.compat.BlockFace.EAST : me.daddychurchill.CityWorld.compat.BlockFace.WEST);
            return chunk.isWallBacking(x, y, z, face) ? c : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    private static BlockState dry(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, false) : state;
    }

    /** A spot kind with a band of heights up a wall: {@code facade}, and {@code window} (7.6). */
    private static boolean banded(String kind) {
        return kind.startsWith("facade") || kind.equals("window") || kind.startsWith("window:");
    }

    /** A spot kind whose thing hangs on a wall, facing away from it: a band, or a {@code door} (7.6). */
    private static boolean onWall(String kind) {
        return banded(kind) || kind.equals("door");
    }

    /** Whether glass counts as wall behind a file's cells: it says {@code windows}, or it is hung at a window. */
    private static boolean glassToo(String at, boolean windows) {
        String kind = at.toLowerCase(Locale.ROOT);
        return windows || kind.equals("window") || kind.startsWith("window:") || kind.equals("door");
    }

    private static int[] band(String kind) {
        int from = 3, to = 6;
        if (kind.startsWith("window")) { // (7.6) the ground floor's windows, where the file names no band
            from = 1;
            to = 3;
        }
        if (kind.startsWith("facade:") || kind.startsWith("window:"))
            try {
                String[] band = kind.substring("facade:".length()).split("-");
                from = Integer.parseInt(band[0].trim());
                to = band.length > 1 ? Integer.parseInt(band[1].trim()) : from;
            } catch (RuntimeException e) {
                from = 3;
                to = 6;
            }
        from = Math.max(1, from);
        return new int[] { from, Math.max(from, to) };
    }

    private static boolean bridge(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Scan scan) {
        if (scan.bridge == null)
            scan.bridge = lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot road
                    && road.isBridge(generator, chunk.sectionX, chunk.sectionZ);
        return scan.bridge;
    }

    static List<int[]> placedSpots(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, String at, Scan scan) {
        return placedSpots(generator, lot, chunk, at, scan, false);
    }

    /** How wide and how long a clearing {@code at: clearing:3x7} asks for, or null for any other kind of spot. */
    private static int[] clearing(String at) {
        String kind = at.toLowerCase(Locale.ROOT);
        if (!kind.equals("clearing") && !kind.startsWith("clearing:"))
            return null;
        int[] size = { 3, 7 };
        if (kind.startsWith("clearing:"))
            try {
                String[] sides = kind.substring(9).split("x");
                for (int i = 0; i < 2; i++)
                    size[i] = Math.max(1, Math.min(16, Integer.parseInt(sides[i].trim())));
            } catch (RuntimeException e) {
                return new int[] { 3, 7 };
            }
        return size;
    }

    /** A clearing's cells: its middle is the spot, and its length lies the way the spot heads. */
    private static int[] clearingCells(int[] spot, int[] size) {
        boolean alongZ = spot[3] % 180 == 0;
        int wide = alongZ ? size[0] : size[1], deep = alongZ ? size[1] : size[0];
        int x = spot[0] - wide / 2, z = spot[2] - deep / 2;
        return new int[] { x, z, x + wide, z + deep };
    }

    private static boolean taken(Scan scan, int[] spot, int[] size) {
        int[] c = clearingCells(spot, size);
        for (int x = c[0]; x < c[2]; x++)
            for (int z = c[1]; z < c[3]; z++)
                if (scan.taken[x * 16 + z])
                    return true;
        return false;
    }

    /** Gives a clearing to what is about to stand on it, and clears the growth there. */
    private static void take(RealBlocks chunk, Scan scan, int[] spot, int[] size) {
        int[] c = clearingCells(spot, size);
        for (int x = c[0]; x < c[2]; x++)
            for (int z = c[1]; z < c[3]; z++) {
                scan.taken[x * 16 + z] = true;
                for (int up = CLEARING_ROOM - 1; up >= 0; up--) // (from the top: a tall plant's upper half first)
                    uncover(chunk, x, spot[1] + up, z);
            }
    }

    /** How high a clearing is clear, in blocks. */
    private static final int CLEARING_ROOM = 4;

    /**
     * {@code at: clearing:WxL}: every place in the chunk where a thing W wide and L long stands level on whole blocks at the
     * ground's height, under the open sky, with nothing in its way but growth ({@link #COVER}): a trailer in a
     * paddock. The spot is its middle and the yaw lies along it, either way round.
     */
    private static List<int[]> clearings(CityWorldGenerator generator, RealBlocks chunk, int[] size) {
        int street = generator.streetLevel, high = worldTop(chunk) - 1;
        int[] ground = new int[16 * 16];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = high;
                while (top > street - 1 && free(chunk, x, top, z))
                    top--;
                ground[x * 16 + z] = top >= street - 1 && top <= street + 1 && chunk.isSturdyTop(x, top, z) ? top : Integer.MIN_VALUE;
            }
        List<int[]> out = new ArrayList<>();
        for (int yaw = 0; yaw < 360; yaw += 90)
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    int y = ground[x * 16 + z];
                    int[] spot = { x, y + 1, z, yaw }, c = clearingCells(spot, size);
                    boolean level = y != Integer.MIN_VALUE && c[0] >= 0 && c[1] >= 0 && c[2] <= 16 && c[3] <= 16;
                    for (int cx = c[0]; cx < c[2] && level; cx++)
                        for (int cz = c[1]; cz < c[3] && level; cz++)
                            level = ground[cx * 16 + cz] == y;
                    if (level)
                        out.add(spot);
                }
        return out;
    }

    /** {@code windows}: a facade band's wall may be glass (7.4: a screen over a tower's windows). */
    static List<int[]> placedSpots(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, String at, Scan scan,
            boolean windows) {
        String kind = at.toLowerCase(Locale.ROOT);
        int[] clearing = clearing(at);
        if (clearing != null)
            return clearings(generator, chunk, clearing);
        int street = generator.streetLevel;
        // a roundabout's middle is a monument, not a building: nothing is hung on it or stood round it (but a
        // market in the middle of one is dressed by the market files)
        if (lot.style == PlatLot.LotStyle.ROUNDABOUT && !kind.equals("outdoors") && !kind.equals("indoors")
                && !kind.equals("anywhere") && !(kind.equals("market") && marketIsland(lot)))
            return new ArrayList<>();
        if (kind.equals("roof") || kind.startsWith("roof:")) {
            // roof:n (7.4) is a roof at least n blocks over the street (8 without it): a tall building's alone
            int least = 8;
            if (kind.startsWith("roof:"))
                try {
                    least = Math.max(1, Integer.parseInt(kind.substring(5).trim()));
                } catch (RuntimeException e) {
                    least = 8;
                }
            List<int[]> out = new ArrayList<>();
            if (lot.style == PlatLot.LotStyle.ROAD)
                return out; // a road's "roof" is a lamp's head or a sign's top
            // ...and a multi-storey car park's is its top deck, where cars park (dishes and units stood in the
            // bays, owner 2026-11-27)
            if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot)
                return out;
            // a roof, not the top of a beam, a crane's arm or a parapet: what it stands on runs both ways (a dish
            // stood on a quay derrick's arm)
            for (int[] p : spots(generator, chunk, "outdoors"))
                if (p[1] >= street + least
                        && (!chunk.isEmpty(p[0] - 1, p[1] - 1, p[2]) || !chunk.isEmpty(p[0] + 1, p[1] - 1, p[2]))
                        && (!chunk.isEmpty(p[0], p[1] - 1, p[2] - 1) || !chunk.isEmpty(p[0], p[1] - 1, p[2] + 1)))
                    out.add(p);
            return out;
        }
        if (kind.equals("gap") || kind.startsWith("gap:")) {
            // an alley cell with another building's wall facing it across a narrow slot: the gap between two buildings
            // that is not a road (owner, 2026-11-24: "perfect alleyways for rubbish, dumpsters, bins"); gap:n is the
            // widest slot (4 by default)
            int widest = 4;
            if (kind.startsWith("gap:"))
                try {
                    widest = Math.max(1, Integer.parseInt(kind.substring(4).trim()));
                } catch (RuntimeException e) {
                    widest = 4;
                }
            List<int[]> out = new ArrayList<>();
            for (int[] p : placedSpots(generator, lot, chunk, "alley", scan)) {
                var dir = net.minecraft.core.Direction.fromYRot(p[3]);
                for (int d = 1; d <= widest; d++) {
                    // (the facing wall may stand in the next chunk: an alley along a chunk's edge is the commonest
                    // gap there is, and its far wall came from the noise pass, so the answer is the same whichever
                    // chunk is decorated first)
                    int x = p[0] + dir.getStepX() * d, z = p[2] + dir.getStepZ() * d;
                    if (!chunk.isEmpty(x, p[1], z)) {
                        if (chunk.isWallBacking(x, p[1], z, me.daddychurchill.CityWorld.compat.BlockFace.valueOf(dir.getOpposite().name()))
                                && chunk.isWallBacking(x, p[1] + 1, z, me.daddychurchill.CityWorld.compat.BlockFace.valueOf(dir.getOpposite().name())))
                            out.add(p);
                        break;
                    }
                }
            }
            return out;
        }
        if (kind.equals("market")) {
            List<int[]> out = new ArrayList<>();
            if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.SquareLot square) {
                // a square: two rows of stalls facing each other across it, running along its road, the way a
                // paved market street's do, and a third row down the middle of a square, back to the road
                boolean alongX = square.front() == me.daddychurchill.CityWorld.compat.BlockFace.NORTH
                        || square.front() == me.daddychurchill.CityWorld.compat.BlockFace.SOUTH;
                for (int[] p : spots(generator, chunk, "outdoors")) {
                    if (p[1] != street + 2)
                        continue;
                    int across = alongX ? p[2] : p[0];
                    if (across != 2 && across != 13)
                        continue;
                    int yaw = alongX ? (across < 8 ? 0 : 180) : (across < 8 ? 270 : 90);
                    out.add(new int[] { p[0], p[1], p[2], yaw });
                }
                return out;
            }
            if (marketIsland(lot)) {
                // a roundabout's island: stalls round its edge, backs to the traffic, facing the middle; the four
                // corners and the middle of each side are left open to walk in by
                for (int[] p : spots(generator, chunk, "outdoors")) {
                    if (p[1] != street + 2)
                        continue;
                    boolean north = p[2] == 2, south = p[2] == 13, west = p[0] == 2, east = p[0] == 13;
                    int along = north || south ? p[0] : p[2];
                    if ((north || south) == (west || east) || along < 3 || along > 12 || along == 7 || along == 8)
                        continue; // not on the ring, or a corner of it, or a way in
                    out.add(new int[] { p[0], p[1], p[2], north ? 0 : south ? 180 : west ? 270 : 90 });
                }
                return out;
            }
            if (lot.style == PlatLot.LotStyle.ROAD && !bridge(generator, lot, chunk, scan)) {
                // which way the street runs, as marketRoll reads it; the stalls line both sides of the roadway and
                // face the middle, where a lane four wide is left to walk down
                boolean alongX = Math.floorMod(chunk.sectionZ, PlatMap.Width) == 2
                        || Math.floorMod(chunk.sectionZ, PlatMap.Width) == 7;
                if (pedestrianStreet(generator, lot, chunk.sectionX, chunk.sectionZ)) {
                    // a paved market street: two rows of stalls, one along each kerb, facing the middle (the
                    // roadway runs 3 to 12 across; the sidewalks either side stay clear for the shopfronts)
                    for (int[] p : spots(generator, chunk, "outdoors")) {
                        if (p[1] != street + 2)
                            continue;
                        int across = alongX ? p[2] : p[0];
                        if (across != 3 && across != 12)
                            continue;
                        int yaw = alongX ? (across < 8 ? 0 : 180) : (across < 8 ? 270 : 90);
                        out.add(new int[] { p[0], p[1], p[2], yaw });
                    }
                    return out;
                }
                for (int[] p : spots(generator, chunk, "outdoors")) {
                    if (p[1] != street + 1) // the roadway itself
                        continue;
                    int across = alongX ? p[2] : p[0];
                    if (across >= 6 && across <= 9)
                        continue;
                    // yaw: 0 south, 90 west, 180 north, 270 east
                    int yaw = alongX ? (across < 8 ? 0 : 180) : (across < 8 ? 270 : 90);
                    out.add(new int[] { p[0], p[1], p[2], yaw });
                }
            }
            return out;
        }
        if (kind.equals("overstreet") || kind.startsWith("overstreet:")) {
            // a street with a building's wall on either side of it: the cell in front of one wall, facing the other,
            // for a row run across (a girder, a pipe, a walkway from wall to wall). The road's chunk is the one that
            // can see both walls (each stands in a chunk beside it, up to REACH cells back from the edge), so it is
            // the one that draws what crosses: a building's own chunk reaches the road and no further.
            List<int[]> out = new ArrayList<>();
            int lx = Math.floorMod(chunk.sectionX, PlatMap.Width), lz = Math.floorMod(chunk.sectionZ, PlatMap.Width);
            boolean onNS = lx == 2 || lx == 7, alongX = lz == 2 || lz == 7;
            if (lot.style != PlatLot.LotStyle.ROAD || onNS == alongX || bridge(generator, lot, chunk, scan))
                return out; // a junction, a road off the grid, a bridge
            int from = 7, to = 12;
            if (kind.startsWith("overstreet:"))
                try {
                    String[] band = kind.substring("overstreet:".length()).split("-");
                    from = Math.max(1, Integer.parseInt(band[0].trim()));
                    to = band.length > 1 ? Integer.parseInt(band[1].trim()) : from;
                } catch (RuntimeException e) {
                    from = 7;
                    to = 12;
                }
            for (int a = 0; a < 16; a++)
                for (int y = street + from; y <= Math.min(street + Math.max(from, to), worldTop(chunk) - 1); y++) {
                    int near = wallBeyond(chunk, alongX, a, y, -1), far = wallBeyond(chunk, alongX, a, y, 1);
                    if (near == Integer.MIN_VALUE || far == Integer.MIN_VALUE)
                        continue;
                    boolean clear = true; // nothing in the way over the roadway (a lamp post's head, another beam)
                    for (int c = near + 1; clear && c < far; c++)
                        clear = alongX ? chunk.isEmpty(a, y, c) : chunk.isEmpty(c, y, a);
                    if (clear)
                        out.add(alongX ? new int[] { a, y, near + 1, 0 } : new int[] { near + 1, y, a, 270 });
                }
            return out;
        }
        if (kind.equals("roadway") || kind.startsWith("roadway:")) {
            // the roadway of a street between two junctions (7.6), turned to look along it, so a row runs across
            // it from kerb to kerb: a road block, a line of cones, a speed bump. The roadway is ten wide, 3 to 12
            // across the chunk; `roadway:3-3` is the cell at one kerb (a row from there crosses the street),
            // `roadway:7-8` the middle of it. Not a junction, a bridge, a paved market street or a road off the grid.
            List<int[]> out = new ArrayList<>();
            if (lot.style != PlatLot.LotStyle.ROAD || bridge(generator, lot, chunk, scan)
                    || streetKey(chunk.sectionX, chunk.sectionZ) == Long.MIN_VALUE
                    || pedestrianStreet(generator, lot, chunk.sectionX, chunk.sectionZ))
                return out;
            int from = 3, to = 12;
            if (kind.startsWith("roadway:"))
                try {
                    String[] band = kind.substring("roadway:".length()).split("-");
                    from = Integer.parseInt(band[0].trim());
                    to = band.length > 1 ? Integer.parseInt(band[1].trim()) : from;
                } catch (RuntimeException e) {
                    from = 3;
                    to = 12;
                }
            from = Math.max(3, Math.min(12, from));
            to = Math.max(from, Math.min(12, to));
            // a narrow road (8.0, a road kind's width): its roadway begins further in, and a band at the old kerb
            // is the cell at the kerb there is
            int verge = lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot narrow ? narrow.laidVerge() : 0;
            if (verge > 0) {
                from = Math.max(from, 3 + verge);
                to = Math.min(to, 12 - verge);
                if (from > to)
                    from = to = from > 7 ? 12 - verge : 3 + verge;
            }
            boolean alongX = Math.floorMod(chunk.sectionZ, PlatMap.Width) == 2
                    || Math.floorMod(chunk.sectionZ, PlatMap.Width) == 7;
            for (int[] p : spots(generator, chunk, "outdoors")) {
                if (p[1] != street + 1) // the roadway itself
                    continue;
                int across = alongX ? p[2] : p[0];
                if (across >= from && across <= to)
                    // facing along the street, so that the row (which runs to the right of that) goes across
                    out.add(new int[] { p[0], p[1], p[2], alongX ? 270 : 180 });
            }
            return out;
        }
        if (kind.equals("sidewalk")) {
            List<int[]> out = new ArrayList<>();
            // (a bridge has no pavement: its ramp passes this level, and a bin stood on it, owner 2026-11-25)
            if (lot.style == PlatLot.LotStyle.ROAD && !bridge(generator, lot, chunk, scan))
                for (int[] p : spots(generator, chunk, "outdoors"))
                    if (p[1] == street + 2 // the pavement stands one above the road
                            // (and a narrow road's verge, 8.0, is not pavement: no stall on the grass)
                            && !(lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot narrow && narrow.isVerge(p[0], p[2]))) {
                        // facing the road (7.4): a bin's front, a kiosk's hatch and a row of anything along the kerb
                        int yaw = kerbYaw(chunk, p[0], p[2], street);
                        out.add(yaw < 0 ? p : new int[] { p[0], p[1], p[2], yaw });
                    }
            return out;
        }
        boolean alley = kind.equals("alley");
        // 7.6: the ground cell at the foot of any wall, turned to face away from it: a building's own yard, as
        // "alley", and a street's pavement under the buildings beside it (somebody slumped against a wall: the
        // mod's seated remains lay in mid road, "then need to generate where theres a block behind them", owner,
        // 2026-12-11). A pavement of slabs is a floor here as it is for "sidewalk".
        boolean wallfoot = kind.equals("wallfoot");
        boolean window = kind.equals("window") || kind.startsWith("window:"), door = kind.equals("door");
        // "doorstep" (7.6): the cell on the ground outside a door, facing away from it, where that ground is a
        // whole block (what is put there lies flat: a trail of blood out of a house)
        boolean doorstep = kind.equals("doorstep");
        if (!alley && !wallfoot && !window && !door && !doorstep && !kind.equals("facade") && !kind.startsWith("facade:"))
            return spots(generator, chunk, at);
        List<int[]> out = new ArrayList<>();
        if (door || doorstep) {
            // 7.6: the cell outside a door of this chunk, level with the door's upper half and facing away from it
            // (a board nailed across a house's door). Outside: open to the sky there or within two cells further
            // out (a porch, the eaves); a door between two rooms has a ceiling on both sides.
            if (lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.NATURE)
                return out;
            int[][] sides = { { -1, 0, 270 }, { 1, 0, 90 }, { 0, -1, 0 }, { 0, 1, 180 } };
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    for (int[] side : sides) {
                        int dx = x + side[0], dz = z + side[1];
                        if (dx < 0 || dx > 15 || dz < 0 || dz > 15)
                            continue;
                        for (int y = street + 2; y <= street + 5; y++) {
                            if (!chunk.isDoor(dx, y, dz) || !chunk.isDoor(dx, y - 1, dz) || !chunk.isEmpty(x, y, z))
                                continue;
                            if (doorstep && !(free(chunk, x, y - 1, z) && chunk.isSturdyTop(x, y - 2, z)))
                                continue;
                            boolean open = false;
                            for (int d = 0; d <= 2 && !open; d++) {
                                int ox = x - side[0] * d, oz = z - side[1] * d;
                                open = ox >= -1 && ox <= 16 && oz >= -1 && oz <= 16 && top(generator, chunk, scan, ox, oz) < y;
                            }
                            if (open)
                                out.add(new int[] { x, doorstep ? y - 1 : y, z, side[2] });
                        }
                    }
            return out;
        }
        if (lot.style == PlatLot.LotStyle.ROAD && (alley || bridge(generator, lot, chunk, scan)))
            return out;
        if (wallfoot)
            return lot.style == PlatLot.LotStyle.NATURE ? out : wallFeet(generator, lot, chunk, scan);
        if (alley) {
            // the ground cell only, in the building's own lot
            if (lot.style != PlatLot.LotStyle.NATURE)
                for (int[] p : walls(generator, lot, chunk, scan))
                    if (p[1] <= street + 2 && p[1] == top(generator, chunk, scan, p[0], p[2]) + 1
                            && chunk.isSturdyTop(p[0], p[1] - 1, p[2]))
                        out.add(p);
            return out;
        }
        int[] band = band(kind);
        for (int[] p : walls(generator, lot, chunk, scan, windows || window))
            if (p[1] >= street + band[0] && p[1] <= street + band[1]) {
                if (window) {
                    // 7.6: only where the wall behind the cell is glass (boards over a window): the wall is the
                    // other way from the yaw that faces away from it
                    int wx = p.length > 3 ? (p[3] == 270 ? -1 : p[3] == 90 ? 1 : 0) : 0;
                    int wz = p.length > 3 ? (p[3] == 0 ? -1 : p[3] == 180 ? 1 : 0) : 0;
                    if ((wx == 0 && wz == 0) || !chunk.isGlass(p[0] + wx, p[1], p[2] + wz))
                        continue;
                    // a window is glass with wall over it: a fence of bars or panes has the sky, and a board on
                    // it hung in the air half a block off (owner, 2026-12-10)
                    int over = p[1] + 1;
                    while (over < p[1] + 8 && chunk.isGlass(p[0] + wx, over, p[2] + wz))
                        over++;
                    if (chunk.isEmpty(p[0] + wx, over, p[2] + wz) || chunk.isGlass(p[0] + wx, over, p[2] + wz))
                        continue;
                }
                out.add(p);
            }
        return out;
    }

    /**
     * 7.6, {@code "at": "wallfoot"}: the open-air ground cells with a wall on one side (two cells of backing, one on
     * the other, as {@link #walls} has it; on a road only the buildings' beyond the chunk's edge), each with the
     * yaw that faces away from the wall. The ground is a whole block or a pavement's slab, and the moss and litter
     * on it is no obstacle: a ruin's pavements are carpeted, and {@link #walls} reads the cell over the moss, which
     * is not a ground cell (measured on seed 8675309, Apocalypse, 17 by 17 chunks, one file at odds 0.6: 24 pieces
     * stood from that list, 62 from this one, every one with its wall behind it).
     */
    private static List<int[]> wallFeet(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Scan scan) {
        int street = generator.streetLevel;
        int[][] sides = { { -1, 0, 270 }, { 1, 0, 90 }, { 0, -1, 0 }, { 0, 1, 180 } };
        me.daddychurchill.CityWorld.compat.BlockFace[] toward = { me.daddychurchill.CityWorld.compat.BlockFace.EAST,
                me.daddychurchill.CityWorld.compat.BlockFace.WEST, me.daddychurchill.CityWorld.compat.BlockFace.SOUTH,
                me.daddychurchill.CityWorld.compat.BlockFace.NORTH };
        List<int[]> out = new ArrayList<>();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int y = top(generator, chunk, scan, x, z) + 1;
                while (y - 1 > street && cover(chunk, x, y - 1, z))
                    y--;
                if (y > street + 2 || !(chunk.isSturdyTop(x, y - 1, z) || bottomSlab(chunk, x, y - 1, z)))
                    continue;
                for (int k = 0; k < sides.length; k++) {
                    int nx = x + sides[k][0], nz = z + sides[k][1];
                    if (lot.style == PlatLot.LotStyle.ROAD && nx >= 0 && nx <= 15 && nz >= 0 && nz <= 15)
                        continue; // (what stands in a road's own chunk is a statue, a booth or a sign)
                    if (backing(chunk, nx, y, nz, toward[k], false) && backing(chunk, nx, y + 1, nz, toward[k], false)
                            && !standsAlone(chunk, nx, y, nz, x, z)) {
                        out.add(new int[] { x, y, z, sides[k][2] });
                        break;
                    }
                }
            }
        return out;
    }

    /**
     * The heading from a pavement cell to its road (0 south, 90 west, 180 north, 270 east), or -1 where the cell is
     * on neither side strip (the middle of a paved street). A cell in a corner square looks for the roadway, a
     * level lower, each way.
     */
    private static int kerbYaw(RealBlocks chunk, int x, int z, int street) {
        boolean sideX = x < 3 || x > 12, sideZ = z < 3 || z > 12;
        int toX = x < 8 ? 270 : 90, toZ = z < 8 ? 0 : 180;
        if (sideX && sideZ) {
            // (one cell past the kerb's own: a road kit's lip stands in the first road cell)
            boolean roadX = chunk.isEmpty(x < 8 ? 4 : 11, street + 1, z), roadZ = chunk.isEmpty(x, street + 1, z < 8 ? 4 : 11);
            return roadX == roadZ ? (((x + z) & 1) == 0 ? toX : toZ) : roadX ? toX : toZ;
        }
        return sideX ? toX : sideZ ? toZ : -1;
    }

    /**
     * The cells at a schematic's driveways ({@code at: driveway}): the build's edge row at each driveway and the
     * paving out to the road, each with the yaw that faces the road; nothing for a lot that is not a schematic.
     */
    static List<int[]> drivewaySpots(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk) {
        List<int[]> out = new ArrayList<>();
        if (!(lot instanceof me.daddychurchill.CityWorld.Clipboard.ClipboardLot cl))
            return out;
        int low = generator.streetLevel - 48, high = worldTop(chunk) - 1;
        for (int[] c : cl.drivewayStands(generator)) {
            int x = c[0], z = c[1], top = high;
            while (top > low && chunk.isEmpty(x, top, z))
                top--;
            if (top > low && top + 2 < high && chunk.isSturdyTop(x, top, z))
                out.add(new int[] { x, top + 1, z, c[2] });
        }
        return out;
    }

    /**
     * {@code view} (7.4): whether that many cells straight out from a cell, the way it faces, are open air. A screen
     * hung in a gap two cells wide showed its picture to the next building's wall, and one stood on a roof to the
     * roof's own stair box (owner, 2026-11-26: "a lot of billboards face towards a wall"). Cells past what
     * decoration may read (a chunk each way) count as open.
     */
    static boolean clearView(RealBlocks chunk, int x, int y, int z, net.minecraft.core.Direction face, int view) {
        for (int k = 1; k <= view; k++) {
            int cx = x + face.getStepX() * k, cz = z + face.getStepZ() * k;
            if (cx < -16 || cx > 31 || cz < -16 || cz > 31)
                return true;
            if (!chunk.isEmpty(cx, y, cz))
                return false;
        }
        return true;
    }

    /**
     * 8.2: a piece of several cells is laid out by the furniture map, which knows only the block; what the file itself
     * says of it ({@code [askew=true]}) is put back on every cell of the piece. Its facing is the way it was turned,
     * and what tells its cells apart is the map's.
     */
    private static void keepNamed(RealBlocks chunk, Bound b, BlockState one, me.daddychurchill.CityWorld.compat.Material piece,
            int[][] over) {
        if (b.named().isEmpty())
            return;
        var spec = CityWorldDataMaps.furnitureFor(piece);
        java.util.Set<String> kept = new java.util.HashSet<>(List.of("facing", spec.indexProperty()));
        for (var cell : spec.cells())
            kept.addAll(cell.props().keySet());
        for (int[] c : over) {
            BlockState there = chunk.getActualBlock(c[0], c[1], c[2]).getBlockData();
            if (there.getBlock() != one.getBlock())
                continue;
            BlockState said = there;
            for (var prop : one.getProperties())
                if (b.named().contains(prop.getName()) && !kept.contains(prop.getName()))
                    said = sameValue(said, one, prop);
            if (said != there)
                chunk.getActualBlock(c[0], c[1], c[2]).setBlockData(said, false);
        }
    }

    private static <T extends Comparable<T>> BlockState sameValue(BlockState to, BlockState from,
            net.minecraft.world.level.block.state.properties.Property<T> prop) {
        return to.setValue(prop, from.getValue(prop));
    }

    /** {@code yaw} is the facing (Minecraft's: 0 south, 90 west, 180 north, 270 east), or -1 for any. */
    private static void place(CityWorldGenerator generator, RealBlocks chunk, Bound b, int x, int y, int z, int yaw,
            Odds odds) {
        double wx = chunk.getBlockX(x) + 0.5, wz = chunk.getBlockZ(z) + 0.5;
        int heading = yaw < 0 ? odds.getRandomInt(4) * 90 : yaw;
        if (b.spawn().vehicle().isPresent()) {
            if (!generator.getSettings().includeVehicles)
                return; // (roads.vehicles.enabled: none anywhere)
            // a vehicle's heading runs the other way round (forward is (sin, cos)): east is 90 there, 270 here
            Vehicles.park(chunk.getWorld(), b.spawn().vehicle().get(), wx, y, wz, (360 - heading) % 360,
                    generator.getSettings().vehicleFuelFor(odds), odds);
            return;
        }
        var access = chunk.getWorld().getChunk(chunk.sectionX, chunk.sectionZ);
        if (!(access instanceof ProtoChunk proto) || access instanceof ImposterProtoChunk)
            return;
        // A city on vanilla land is drawn at its own level through a ShiftedRegion, which raises every block and
        // entity as it is written. `shift` is for what is written STRAIGHT into the chunk (a block entity's
        // position, a post-processing mark) and for nothing else: what goes through `chunk` or the region is raised
        // already. It is not the file's `lift` (b.spawn().lift(), a piece hung above its spot): the two shared a
        // name here, and on a shifted city a structure stood `shift` blocks over its spot (lifted here and again
        // by the region) and no slab was made whole under anything ("billboard truss have 1 block gap", kiosks,
        // food trucks, fire escapes, bins floating on a slab pavement: owner, cities apart, 2026-12-11).
        int shift = ShiftedRegion.shiftOf(chunk.getWorld());
        // 8.2: a street door is not stood in front of, but by what is meant for one
        chunk.keepDoorsClear(generator.flatWalls && !b.spawn().at().toLowerCase(Locale.ROOT).startsWith("door")
                ? generator.streetLevel + 3 : Integer.MIN_VALUE);
        if (b.spawn().structure().isPresent()) {
            // against a wall it is stacked up it; anywhere else it stands on the ground, turned to the spot's heading
            String where = b.spawn().at().toLowerCase(Locale.ROOT);
            boolean wall = where.startsWith("facade") || where.equals("alley") || where.equals("wallfoot") || where.startsWith("gap");
            if (!wall && yaw < 0 && b.spawn().view() > 0) {
                // a spot with no heading of its own (a roof), and a file that wants a view: the first way round
                // from a random one that gives it one, and nowhere if none does
                for (int turn = 0; turn < 4; turn++)
                    if (SpawnStructures.stackUp(chunk, b.spawn(), x, y + b.spawn().lift(), z, (heading + turn * 90) % 360,
                            odds, true))
                        break;
            } else if (!wall)
                SpawnStructures.stackUp(chunk, b.spawn(), x, y + b.spawn().lift(), z, heading, odds, true);
            else if (yaw >= 0)
                SpawnStructures.stackUp(chunk, b.spawn(), x, y + b.spawn().lift(), z, yaw, odds);
            return;
        }
        if (b.state() == null) {
            placeEntity(chunk, b.entityId(), b.entityData(), x, y, z, heading, b.spawn().persistent());
            return;
        }
        {
            // "lift": the placement that many blocks above its spot, where every cell between is clear
            for (int up = 1; up <= b.spawn().lift(); up++)
                if (y + up >= worldTop(chunk) || !free(chunk, x, y + up, z))
                    return;
            y += b.spawn().lift();
            if (!free(chunk, x, y, z))
                return; // another file's block got here first
            BlockState state = b.state();
            if (b.pool() != null) { // one of a tag's blocks (7.6), by the furniture map's weights
                var one = me.daddychurchill.CityWorld.Support.MaterialTags.pick(b.pool(), odds, null);
                if (one == null || !one.isBlock())
                    return;
                state = one.getBlockState();
                if (state.hasProperty(BlockStateProperties.WATERLOGGED))
                    state = state.setValue(BlockStateProperties.WATERLOGGED, false);
            }
            for (String name : b.anyOf())
                if (state.getBlock().getStateDefinition().getProperty(name) != null)
                    state = anyValue(state, state.getBlock().getStateDefinition().getProperty(name), odds);
            // a spot against a wall turns a block that has a horizontal facing to face away from it (a wall sign,
            // a ladder, an air-conditioner): the file says which block, the wall says which way
            // (a block the furniture map knows is turned by its `facingOffset` as a piece of furniture is: the
            // heading is the way its FRONT goes, and a mod's `facing` may be its back: Yuushya's, 7.4)
            if (yaw >= 0 && state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
                net.minecraft.core.Direction front = net.minecraft.core.Direction.fromYRot(yaw);
                int offset = CityWorldDataMaps.facingOffsetFor(me.daddychurchill.CityWorld.compat.Material.of(state.getBlock()));
                for (int turned = 0; turned < (offset % 360 + 360) % 360; turned += 90)
                    front = front.getClockWise();
                state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, front);
            }
            // a row (7.4): "row": n stands up to n of them side by side, the first at the spot and the rest along
            // the wall (or along x where a spot has no wall), as far as the cells are free and stand on something
            var face = yaw >= 0 ? net.minecraft.core.Direction.fromYRot(yaw) : net.minecraft.core.Direction.SOUTH;
            // "run": which way a row goes. along (the wall, the default); across (away from the wall, out over the
            // gap or street in front of it, stopping at the first thing in the way: a cable from wall to wall)
            boolean across = "across".equalsIgnoreCase(b.spawn().run());
            boolean wallMounted = onWall(b.spawn().at().toLowerCase(java.util.Locale.ROOT));
            // "span" (7.4): one block on this wall and one on the wall facing it across the gap or street, and the
            // offset from the first to the second written into the first's block entity as "cityworld_span" (an int
            // array dx, dy, dz): a mod's renderer draws what hangs between (a cable, a string of lights, a banner).
            // The far end may sit up to two blocks higher or lower, so a street of them is not ruled straight.
            // "drape": the far end on this same wall, along it and up or down (a cable slung between two brackets on
            // one building). "fan" spans from the one bracket, "spread" lets each far end stand off square.
            if (("span".equalsIgnoreCase(b.spawn().run()) || "drape".equalsIgnoreCase(b.spawn().run())) && yaw >= 0) {
                // a far end stands no lower than the file's band begins (or, off a floor, two below the first):
                // a wire hung at head height is in the way (owner, 2026-11-25: "all overhead")
                int floor = wallMounted ? generator.streetLevel + band(b.spawn().at().toLowerCase(Locale.ROOT))[0] : y - 2;
                span(generator, chunk, proto, b, state, x, y, z, face, shift, odds, floor);
                return;
            }
            var along = across ? face : face.getClockWise();
            boolean tall = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
            List<int[]> cells = new ArrayList<>();
            boolean anchored = false; // a row run across must end against something, or it is not placed
            for (int k = 0; k < Math.max(1, b.spawn().row()); k++) {
                int cx = x + along.getStepX() * k, cz = z + along.getStepZ() * k;
                // a row run across may end against the next chunk's wall: a cable across a street drawn from
                // the road's chunk meets the building beyond its edge (decoration reads one chunk round). That
                // wall is often set back a few cells from the edge, so the row may run up to four cells into the
                // next chunk to reach it (as a feature writes past its own chunk's edge).
                boolean outside = cx < 0 || cx > 15 || cz < 0 || cz > 15;
                // (and an "overstreet" row begins there: its first cell is in front of the near wall)
                if (outside && !(across && cx >= -4 && cx <= 19 && cz >= -4 && cz <= 19)) {
                    anchored = across && k > 0 && !chunk.isEmpty(cx, y, cz);
                    break;
                }
                if (!free(chunk, cx, y, cz) || (tall && (y + 1 > worldTop(chunk) || !free(chunk, cx, y + 1, cz)))
                        || state.blocksMotion() && chunk.isBeforeKeptDoor(cx, y, cz)) {
                    anchored = k > 0;
                    break;
                }
                // the rest of a row stands where the first does: on a floor, or against a wall behind it (a row
                // run across hangs in the air, as a cable does)
                // a row on a wall (facade) needs the wall behind every cell: a row of pipes went on along a stall's
                // front because the paving under it counted as a floor (owner's screenshot, 2026-11-25)
                if (k > 0 && !across && wallMounted) {
                    if (!backing(chunk, cx - face.getStepX(), y, cz - face.getStepZ(),
                            me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.name()),
                            glassToo(b.spawn().at(), b.spawn().windows())))
                        break;
                } else if (k > 0 && !across && !chunk.isSturdyTop(cx, y - 1, cz)
                        // (a slab pavement is a floor for the rest of a row as it is for the first of it: each
                        // cell's slab is made whole below. Without this a row on a pavement was one block long,
                        // and sandbags made to join in runs stood one pile at a time: owner, 2026-12-10)
                        && !(b.spawn().lift() == 0 && bottomSlab(chunk, cx, y - 1, cz))
                        && chunk.isEmpty(cx - face.getStepX(), y, cz - face.getStepZ()))
                    break;
                cells.add(new int[] { cx, cz });
            }
            // a row run across that used its whole length ends against whatever stands past its last cell: a beam
            // sixteen long across a street sixteen wide never looked at the far wall, so none was ever placed
            if (across && !anchored && cells.size() == Math.max(1, b.spawn().row())) {
                int k = cells.size();
                anchored = !chunk.isEmpty(x + along.getStepX() * k, y, z + along.getStepZ() * k);
            }
            // and begins against one: lifted over a low wall it would start in the air
            if (across && (!anchored || chunk.isEmpty(x - face.getStepX(), y, z - face.getStepZ())))
                return;
            // a stack (7.4): the row again above it, as many rows as "stack" asks while each is wholly free (a sign
            // board two high); a two-high block's rows are two apart
            int step = tall ? 2 : 1, rows = 1;
            for (int r = 1; r < Math.max(1, b.spawn().stack()); r++) {
                int ry = y + r * step;
                boolean free = ry + step - 1 <= worldTop(chunk);
                // on a wall (facade) each row needs the wall behind it, as each cell of a row does: girders six
                // high stood against a park's wall two high (owner's screenshot, 2026-11-25)
                for (int[] c : cells)
                    for (int t = 0; free && t < step; t++)
                        free = free(chunk, c[0], ry + t, c[1]) && (across || !wallMounted
                                || backing(chunk, c[0] - face.getStepX(), ry + t, c[1] - face.getStepZ(),
                                        me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.name()),
                            glassToo(b.spawn().at(), b.spawn().windows())));
                if (!free)
                    break;
                rows++;
            }
            // "whole" (7.4): all of the row and every row of the stack, or nothing: a screen of panels four by two is
            // not a strip of three, nor one panel alone
            if (b.spawn().whole() && (cells.size() < Math.max(1, b.spawn().row()) || rows < Math.max(1, b.spawn().stack())))
                return;
            // "trail" (7.6), and of a "whole" file its trail too: found before anything is stood, where the way
            // it runs is known already (out from a wall)
            List<int[]> trail = null;
            boolean trailed = b.trail() != null && !cells.isEmpty() && odds.playOdds(b.spawn().trail().get().odds());
            int trailLength = trailed ? b.spawn().trail().get().length(odds) : 0;
            if (trailed && b.spawn().whole() && yaw >= 0) {
                trail = trailCells(chunk, new int[][] { { cells.get(0)[0], y, cells.get(0)[1] } }, y, face,
                        b.spawn().trail().get().min(), trailLength);
                if (trail == null)
                    return;
            }
            int[][] stood = null; // the cells of the first piece stood: a trail runs from it
            // "view" (7.4): open air in front of it, read at the four corners of what is placed
            if (b.spawn().view() > 0 && yaw >= 0 && !across && !cells.isEmpty())
                for (int[] c : new int[][] { cells.get(0), cells.get(cells.size() - 1) })
                    for (int vy : new int[] { y, y + (rows - 1) * step })
                        if (!clearView(chunk, c[0], vy, c[1], face, b.spawn().view()))
                            return;
            // a picture bigger than its block on a wall (the furniture map's "spread", 7.4: Yuushya's graffiti is one
            // block drawn three by three) wants that much wall round it, clear in front: one in a nook two wide hung
            // half in the air (owner, 2026-12-07)
            int picture = CityWorldDataMaps.furnitureFor(me.daddychurchill.CityWorld.compat.Material.of(state.getBlock())).spread();
            if (picture > 0 && yaw >= 0 && !across && !cells.isEmpty()) {
                var wall = me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.name());
                var side = face.getClockWise();
                for (int[] c : new int[][] { cells.get(0), cells.get(cells.size() - 1) })
                    for (int d = -picture; d <= picture; d++)
                        for (int dy = -picture; dy <= picture; dy++) {
                            int px = c[0] + side.getStepX() * d, py = y + dy, pz = c[1] + side.getStepZ() * d;
                            if ((d != 0 || dy != 0) && !chunk.isEmpty(px, py, pz))
                                return;
                            if (!chunk.isWallBacking(px - face.getStepX(), py, pz - face.getStepZ(), wall))
                                return;
                        }
            }
            boolean chestLike = state.hasProperty(BlockStateProperties.CHEST_TYPE)
                    && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
            // a thing stood on a bottom slab (a slab pavement) would float half a block: the slab under it is made
            // whole, a step up under the thing alone (and under the cells beside it, by the file's `pad`, when its
            // model is wider than its block: owner, 2026-12-05, a vending machine "looks like its perched")
            // (a piece laid out over several cells of ground, 7.6, sees to its own foot when it is stood, below)
            if (b.spawn().lift() == 0 && step >= 0 && !(laidWide(state) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)))
                for (int[] c : cells)
                    for (int p = -b.spawn().pad(); p <= b.spawn().pad(); p++)
                    for (int q = -b.spawn().pad(); q <= b.spawn().pad(); q++) {
                        // (all round from 7.6, not only either side: a body bag two and a half cells long lay on
                        // a plinth of one block, owner 2026-12-10)
                        int px = c[0] + p, pz = c[1] + q;
                        if (chunk.insideXYZ(px, y - 1, pz) && bottomSlab(chunk, px, y - 1, pz))
                            chunk.getActualBlock(px, y - 1, pz).setBlockData(chunk.getActualBlock(px, y - 1, pz)
                                    .getBlockData().setValue(BlockStateProperties.SLAB_TYPE,
                                            net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), false);
                    }
            for (int r = 0; r < rows; r++)
            for (int k = 0; k < cells.size(); k++) {
                int yr = y + r * step;
                BlockState one = state;
                // a block that pairs like a chest (a chest, a double dumpster) is joined two by two, as a player's
                // second chest joins the first: the left half is the one whose partner is clockwise of its facing
                if (chestLike) {
                    var type = k % 2 == 0
                            ? (k + 1 < cells.size() && along == one.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise()
                                    ? net.minecraft.world.level.block.state.properties.ChestType.LEFT
                                    : k + 1 < cells.size() ? net.minecraft.world.level.block.state.properties.ChestType.RIGHT
                                    : net.minecraft.world.level.block.state.properties.ChestType.SINGLE)
                            : (along == one.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise()
                                    ? net.minecraft.world.level.block.state.properties.ChestType.RIGHT
                                    : net.minecraft.world.level.block.state.properties.ChestType.LEFT);
                    one = one.setValue(BlockStateProperties.CHEST_TYPE, type);
                }
                // a piece the furniture map lays out over several cells (a mod's vending machine that is one block
                // in three cells, each with its own state) is stood whole through that layout, or not at all
                var laidOut = me.daddychurchill.CityWorld.compat.Material.of(one.getBlock());
                if (CityWorldDataMaps.partsFor(laidOut) > 1 && one.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    // a piece whose file leaves its facing open (`facing=*`) and which does not fit the way it was
                    // turned is tried the other three ways (7.6): a car six cells long turned across a street fits
                    // along it
                    var way = one.getValue(BlockStateProperties.HORIZONTAL_FACING);
                    for (int tries = b.anyOf().contains("facing") ? 4 : 1; tries > 0; tries--, way = way.getClockWise()) {
                        var turned = me.daddychurchill.CityWorld.compat.BlockFace.valueOf(way.name());
                        if (footing(chunk, cells.get(k)[0], yr, cells.get(k)[1], laidOut, turned)
                                && uncovered(chunk, cells.get(k)[0], yr, cells.get(k)[1], laidOut, turned)
                                && chunk.setFurniture(cells.get(k)[0], yr, cells.get(k)[1], laidOut, turned)) {
                            wholeUnder(chunk, cells.get(k)[0], yr, cells.get(k)[1], laidOut, turned);
                            var over = chunk.furnitureCells(cells.get(k)[0], yr, cells.get(k)[1], laidOut, turned);
                            if (generator.flatWalls)
                                keepNamed(chunk, b, one, laidOut, over);
                            if (stood == null)
                                stood = over;
                            break;
                        }
                    }
                    continue;
                }
                if (tall)
                    one = one.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
                uncover(chunk, cells.get(k)[0], yr, cells.get(k)[1]);
                if (tall)
                    uncover(chunk, cells.get(k)[0], yr + 1, cells.get(k)[1]);
                setOne(chunk, proto, b, cells.get(k)[0], yr, cells.get(k)[1], one, shift);
                if (stood == null)
                    stood = new int[][] { { cells.get(k)[0], yr, cells.get(k)[1] } };
                // a two-high block (a door, a tall flower, a tall vending machine) gets its top half too
                if (tall)
                    setOne(chunk, proto, b, cells.get(k)[0], yr + 1, cells.get(k)[1],
                            one.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), shift);
            }
            // then each placed block takes its shape from its neighbours, as one a player places does: fences and
            // panes join, a block that connects to its own kind (a sign board of several) sees the others. Not for
            // a chest-like pair, whose halves were set above and which vanilla does not join from two singles.
            if (!chestLike) {
                var level = chunk.getWorld();
                java.util.Set<BlockPos> placed = new java.util.HashSet<>();
                for (int r = 0; r < rows; r++)
                    for (int[] c : cells)
                        for (int t = 0; t < step; t++)
                            placed.add(new BlockPos(chunk.getBlockX(c[0]), y + r * step + t + shift, chunk.getBlockZ(c[1])));
                // the placed blocks, and then the same kind of block already standing beside them in this chunk (a
                // duct riser laid by another file meets this run and both make the T), as a player's placing does
                java.util.Set<BlockPos> touch = new java.util.LinkedHashSet<>(placed);
                var kind = state.getBlock();
                for (BlockPos pos : placed)
                    for (var d : net.minecraft.core.Direction.values()) {
                        BlockPos n = pos.relative(d);
                        if ((n.getX() >> 4) == chunk.sectionX && (n.getZ() >> 4) == chunk.sectionZ
                                && level.getBlockState(n).is(kind))
                            touch.add(n);
                    }
                if (placed.size() > 1 || touch.size() > placed.size())
                    for (BlockPos pos : touch) {
                        BlockState here = level.getBlockState(pos);
                        BlockState shaped = me.daddychurchill.CityWorld.Support.SupportBlocks.shapedByNeighbours(here, level, pos);
                        if (shaped != here && !shaped.isAir())
                            level.setBlock(pos, shaped, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                    }
            }
            // "trail" (7.6): a line over the ground from what was stood
            if (trailed && stood != null) {
                int low = lowest(stood, y);
                var way = yaw >= 0 ? face : net.minecraft.core.Direction.from2DDataValue(odds.getRandomInt(4));
                for (int turn = yaw >= 0 ? 3 : 0; trail == null && turn < 4; turn++, way = way.getClockWise())
                    trail = trailCells(chunk, stood, low, way, b.spawn().trail().get().min(), trailLength);
                if (trail != null)
                    for (int k = 0; k < trail.size(); k++) {
                        int[] c = trail.get(k);
                        BlockState one = k == trail.size() - 1 ? b.trailEnd() : b.trail();
                        if (one.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                            // its front looks back the way the trail came
                            var front = net.minecraft.core.Direction.from2DDataValue(c[2]).getOpposite();
                            int offset = CityWorldDataMaps.facingOffsetFor(me.daddychurchill.CityWorld.compat.Material.of(one.getBlock()));
                            for (int turned = 0; turned < (offset % 360 + 360) % 360; turned += 90)
                                front = front.getClockWise();
                            one = one.setValue(BlockStateProperties.HORIZONTAL_FACING, front);
                        }
                        uncover(chunk, c[0], low, c[1]);
                        chunk.getActualBlock(c[0], low, c[1]).setBlockData(one, false);
                    }
            }
        }
    }

    /**
     * The cells of a {@link Trail} from a piece that holds {@code foot} (its own block first), the way {@code way}:
     * from the cell beside its own block, each free (or under {@link #COVER}) over a whole block, up to
     * {@code want} of them and no further than four cells past this chunk's edge (as a row run across goes); null
     * when fewer than {@code min} are to be had. Each is x, z and the way's number.
     * <p>
     * A cell the piece only holds for its model (the furniture map's {@code minecraft:light} cells: the ground
     * somebody's legs lie over) is laid too, and is not counted: the trail began past them, a cell clear of the
     * body ("gap in the trail", owner, 2026-12-11: he could lay blood there himself only before the body).
     */
    private static List<int[]> trailCells(RealBlocks chunk, int[][] foot, int y, net.minecraft.core.Direction way,
            int min, int want) {
        java.util.Set<Long> own = new java.util.HashSet<>();
        for (int[] c : foot)
            own.add(((long) c[0] << 32) ^ (c[2] & 0xffffffffL));
        int x = foot[0][0] + way.getStepX(), z = foot[0][2] + way.getStepZ();
        List<int[]> out = new ArrayList<>();
        for (; own.contains(((long) x << 32) ^ (z & 0xffffffffL)); x += way.getStepX(), z += way.getStepZ()) {
            boolean held = x >= -4 && x <= 19 && z >= -4 && z <= 19 && chunk.isSturdyTop(x, y - 1, z)
                    && chunk.getActualBlock(x, y, z).getBlockData().is(net.minecraft.world.level.block.Blocks.LIGHT);
            if (held)
                out.add(new int[] { x, z, way.get2DDataValue() });
            else
                out.clear(); // a part of the piece itself: the trail begins past it
        }
        int under = out.size();
        for (int k = 0; k < want; k++, x += way.getStepX(), z += way.getStepZ()) {
            if (x < -4 || x > 19 || z < -4 || z > 19 || !free(chunk, x, y, z) || !chunk.isSturdyTop(x, y - 1, z))
                break;
            out.add(new int[] { x, z, way.get2DDataValue() });
        }
        return out.size() - under >= Math.max(1, min) ? out : null;
    }

    /**
     * The far ends of a span (see place): up to {@code fan} free cells with a wall behind them, across the gap or
     * street ({@code run: span}: the first wall straight out from this one, or up to {@code spread} cells to either
     * side of straight) or on this same wall ({@code run: drape}: three or more cells along it, up to {@code row}, and
     * up to {@code spread} up or down), each with a clear line to it. The first bracket's block entity gets
     * {@code cityworld_span} (the first far end) and {@code cityworld_spans} (every one, three ints each); a far
     * bracket is placed where it falls in this chunk, facing back along its wire (or out from this same wall). Where the
     * world is a ruin, {@code cityworld_broken} says which of the wires have parted, and where (8.2).
     */
    private static void span(CityWorldGenerator generator, RealBlocks chunk, ProtoChunk proto, Bound b, BlockState state, int x, int y, int z,
            net.minecraft.core.Direction face, int lift, Odds odds, int floor) {
        if (!chunk.isWallBacking(x - face.getStepX(), y, z - face.getStepZ(),
                me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.name())))
            return;
        boolean drape = "drape".equalsIgnoreCase(b.spawn().run());
        int spread = b.spawn().spread(), fan = Math.max(1, b.spawn().fan());
        var side = face.getClockWise();
        // the far wall may stand in the next chunk (a street's far side, a building set back): decoration reads one
        // chunk round, so the span may reach up to 16 cells past the edge; its far block is placed only when it
        // falls in this chunk, and the span is written either way (a renderer draws the far end at the wall)
        int reach = Math.min(24, Math.max(3, b.spawn().row() <= 1 ? (drape ? 8 : 24) : b.spawn().row()));
        List<int[]> ends = new ArrayList<>(); // dx, dy, dz, and the far bracket's facing (its 2D data value)
        if (drape) {
            var wall = me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.name());
            for (int d = -reach; d <= reach; d++) {
                if (Math.abs(d) < 3)
                    continue;
                for (int dy = -Math.max(1, spread); dy <= Math.max(1, spread); dy++) {
                    int fx = x + side.getStepX() * d, fy = y + dy, fz = z + side.getStepZ() * d;
                    if (fx < -16 || fx > 31 || fz < -16 || fz > 31 || fy < floor || fy >= worldTop(chunk))
                        continue;
                    if (chunk.isEmpty(fx, fy, fz) && chunk.isWallBacking(fx - face.getStepX(), fy, fz - face.getStepZ(), wall)
                            && clear(chunk, x, y, z, fx, fy, fz))
                        ends.add(new int[] { fx - x, dy, fz - z, face.get2DDataValue() });
                }
            }
        } else {
            var toward = me.daddychurchill.CityWorld.compat.BlockFace.valueOf(face.getOpposite().name());
            int high = 2 + spread;
            for (int sd = -spread; sd <= spread; sd++) {
                int ox = x + side.getStepX() * sd, oz = z + side.getStepZ() * sd;
                int k = 1;
                for (; k <= reach; k++) {
                    int cx = ox + face.getStepX() * k, cz = oz + face.getStepZ() * k;
                    if (cx < -16 || cx > 31 || cz < -16 || cz > 31) {
                        k = reach + 1;
                        break;
                    }
                    if (!chunk.isEmpty(cx, y, cz))
                        break;
                }
                if (k > reach || k < 3)
                    continue; // nothing within reach, or too close to be worth a span
                int fx = ox + face.getStepX() * (k - 1), fz = oz + face.getStepZ() * (k - 1);
                for (int dy = -high; dy <= high; dy++) {
                    int fy = y + dy;
                    if (fy >= floor && fy < worldTop(chunk) && chunk.isEmpty(fx, fy, fz)
                            && chunk.isWallBacking(fx + face.getStepX(), fy, fz + face.getStepZ(), toward)
                            && clear(chunk, x, y, z, fx, fy, fz))
                        ends.add(new int[] { fx - x, dy, fz - z, face.getOpposite().get2DDataValue() });
                }
            }
        }
        if (ends.isEmpty())
            return;
        // the first at random, the others nearest it: a fan from one bracket is a bundle, not a spray
        int[] first = ends.get(odds.getRandomInt(ends.size()));
        ends.sort(java.util.Comparator.comparingInt(e -> (e[0] - first[0]) * (e[0] - first[0])
                + (e[1] - first[1]) * (e[1] - first[1]) + (e[2] - first[2]) * (e[2] - first[2])));
        List<int[]> picked = new ArrayList<>();
        for (int[] e : ends) {
            if (picked.size() >= fan)
                break;
            // a bundle's ends a cell apart at least (two cables to one far bracket would draw as one)
            boolean apart = true;
            for (int[] p : picked)
                if (p[0] == e[0] && p[1] == e[1] && p[2] == e[2])
                    apart = false;
            if (apart && (picked.isEmpty() || odds.getRandomInt(3) != 0))
                picked.add(e);
        }
        int[] all = new int[picked.size() * 3];
        for (int i = 0; i < picked.size(); i++) {
            all[i * 3] = picked.get(i)[0];
            all[i * 3 + 1] = picked.get(i)[1];
            all[i * 3 + 2] = picked.get(i)[2];
        }
        CompoundTag spanTag = new CompoundTag();
        spanTag.putIntArray("cityworld_span", new int[] { all[0], all[1], all[2] });
        spanTag.putIntArray("cityworld_spans", all);
        // in a ruin some have parted (8.2, decay.cables): one number a wire, 0 for whole, else how far along it broke
        int[] broken = new int[picked.size()];
        boolean any = false;
        for (int i = 0; i < broken.length; i++)
            any |= (broken[i] = RailRuin.cable(generator, proto.getPos().getMinBlockX() + x, y + lift,
                    proto.getPos().getMinBlockZ() + z, i)) != 0;
        if (any)
            spanTag.putIntArray("cityworld_broken", broken);
        setOne(chunk, proto, b, x, y, z, state, lift, spanTag);
        for (int[] e : picked) {
            int fx = x + e[0], fz = z + e[2];
            if (fx < -REACH || fx > 15 + REACH || fz < -REACH || fz > 15 + REACH || !chunk.isEmpty(fx, y + e[1], fz))
                continue; // the far end is well past this chunk: the span says where, and nothing is written there
            BlockState far = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.from2DDataValue(e[3]))
                    : state;
            setOne(chunk, proto, b, fx, y + e[1], fz, far, lift);
        }
    }

    /** Nothing solid on the straight line between two cells (their own cells aside): room for a wire. */
    private static boolean clear(RealBlocks chunk, int x0, int y0, int z0, int x1, int y1, int z1) {
        int n = 2 * Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
        for (int i = 1; i < n; i++) {
            double t = i / (double) n;
            int cx = (int) Math.floor(x0 + 0.5 + (x1 - x0) * t), cy = (int) Math.floor(y0 + 0.5 + (y1 - y0) * t),
                    cz = (int) Math.floor(z0 + 0.5 + (z1 - z0) * t);
            if ((cx == x0 && cy == y0 && cz == z0) || (cx == x1 && cy == y1 && cz == z1))
                continue;
            if (cx < -16 || cx > 31 || cz < -16 || cz > 31 || !chunk.isEmpty(cx, cy, cz))
                return false;
        }
        return true;
    }

    private static void setOne(RealBlocks chunk, ProtoChunk proto, Bound b, int x, int y, int z, BlockState state,
            int lift) {
        setOne(chunk, proto, b, x, y, z, state, lift, null);
    }

    private static void setOne(RealBlocks chunk, ProtoChunk proto, Bound b, int x, int y, int z, BlockState state,
            int lift, CompoundTag extra) {
        var cell = chunk.getActualBlock(x, y, z);
        cell.setBlockData(state, false);
        BlockState placed = cell.getBlockData(); // after any block substitute
        // (a block entity belongs to the chunk it stands in: one past this chunk's edge is handed to the chunk
        // there, which decoration may write to as it may write its blocks, one chunk round)
        if ((b.blockData() != null || extra != null) && placed.getBlock() instanceof EntityBlock eb) {
            BlockPos pos = new BlockPos(chunk.getBlockX(x), y + lift, chunk.getBlockZ(z));
            var be = eb.newBlockEntity(pos, placed);
            if (be != null) {
                CompoundTag tag = b.blockData() != null ? b.blockData().copy() : new CompoundTag();
                if (extra != null)
                    tag.merge(extra);
                tag.putString("id", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())));
                tag.putInt("x", pos.getX());
                tag.putInt("y", pos.getY());
                tag.putInt("z", pos.getZ());
                if (x >= 0 && x <= 15 && z >= 0 && z <= 15)
                    proto.setBlockEntityNbt(tag);
                else
                    try {
                        chunk.getWorld().getChunk(new BlockPos(chunk.getBlockX(x), y, chunk.getBlockZ(z))).setBlockEntityNbt(tag);
                    } catch (RuntimeException e) {
                        // a chunk that will not take it: the block stands, told nothing
                    }
            }
        }
    }

    private static <T extends Comparable<T>> BlockState anyValue(BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property, Odds odds) {
        if (property == null)
            return state;
        List<T> values = new ArrayList<>(property.getPossibleValues());
        return values.isEmpty() ? state : state.setValue(property, values.get(odds.getRandomInt(values.size())));
    }

    /**
     * Writes an entity of {@code entityId} with {@code entityData} (a {@code /summon} data tag, may be null) into the
     * chunk being generated at cell (x, y, z), facing {@code heading} degrees — the way the registry places its own,
     * for a lot that spawns another mod's entity by id (a gym's Cobblemon NPC). Saved with the chunk; nothing touches
     * the live level. Answers false when the chunk is not a proto-chunk (a decoration pass over a full chunk).
     */
    public static boolean placeEntity(RealBlocks chunk, String entityId, CompoundTag entityData, int x, int y, int z,
            int heading, boolean persistent) {
        var access = chunk.getWorld().getChunk(chunk.sectionX, chunk.sectionZ);
        if (!(access instanceof ProtoChunk proto) || access instanceof ImposterProtoChunk)
            return false;
        int lift = ShiftedRegion.shiftOf(chunk.getWorld());
        CompoundTag tag = new CompoundTag();
        tag.putString("id", entityId);
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(chunk.getBlockX(x) + 0.5));
        pos.add(DoubleTag.valueOf(y + lift));
        pos.add(DoubleTag.valueOf(chunk.getBlockZ(z) + 0.5));
        tag.put("Pos", pos);
        ListTag rotation = new ListTag();
        rotation.add(FloatTag.valueOf(heading));
        rotation.add(FloatTag.valueOf(0f));
        tag.put("Rotation", rotation);
        if (persistent)
            tag.putBoolean("PersistenceRequired", true);
        if (entityData != null)
            tag.merge(entityData);
        proto.addEntity(tag);
        return true;
    }
}
