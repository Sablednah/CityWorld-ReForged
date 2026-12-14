package me.daddychurchill.CityWorld.worldgen;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

import org.jetbrains.annotations.Nullable;

/**
 * Lets <b>every installed TerraBlender biome mod</b> contribute biomes to a CityWorld world.
 *
 * <p>Biomes O' Plenty and most other modern biome mods do not register biomes themselves — they
 * register <em>regions</em> with <a href="https://github.com/Glitchfiend/TerraBlender">TerraBlender</a>,
 * which injects them into vanilla's {@code MultiNoiseBiomeSource}. CityWorld replaces the biome source
 * outright, so none of that reaches us: a CityWorld world with BoP installed gets BoP's 450 blocks
 * (they ride vanilla block tags) and none of its 69 biomes. One integration fixes that for the whole
 * family of mods at once, which is why this is worth a class of its own.
 *
 * <p><b>The read path is public, which is the part that was in doubt.</b> TerraBlender's API exists to
 * <em>register</em> regions, but {@code Regions.get(RegionType)} is public and static, and
 * {@code Region.addBiomes} hands out every {@code (Climate.ParameterPoint → biome)} pair a mod
 * declared. Harvest those into a {@link Climate.ParameterList} and it answers "which biome for this
 * climate", which is exactly what a biome source needs.
 *
 * <p><b>Reflection, deliberately, and this is the trade.</b> A compile-time dependency would have to be
 * resolved for all three Minecraft branches and would make TerraBlender a build requirement for a
 * feature that is optional at runtime. The API used here is three calls and one enum constant, so the
 * reflection is small and its failure mode is contained: anything unexpected disables the bridge and
 * leaves the built-in palette, rather than breaking world generation.
 *
 * <p><b>Nothing outside this class may reference TerraBlender</b>, even in a signature. The JVM
 * class-loads eagerly, so a stray import would make a world <em>without</em> TerraBlender die on
 * {@code NoClassDefFoundError}. Everything here is {@code Object} and reflection for that reason.
 */
public final class TerraBlenderBridge {

    private static final String MOD_ID = "terrablender";
    private static final String REGIONS = "terrablender.api.Regions";
    private static final String REGION_TYPE = "terrablender.api.RegionType";

    /** Whether TerraBlender is installed. Checked once; the answer cannot change while the game runs. */
    private static final boolean PRESENT = detect();

    private static boolean detect() {
        try {
            return me.daddychurchill.CityWorld.platform.Platform.isModLoaded(MOD_ID);
        } catch (Throwable t) {
            return false; // no mod list (datagen, tests) — treat as absent
        }
    }

    public static boolean present() {
        return PRESENT;
    }

    /**
     * Hands a vanilla End generator to TerraBlender exactly as TerraBlender would have found it in a vanilla
     * world: {@code LevelUtils.initializeBiomes} builds the weighted areas its {@code TheEndBiomeSource} mixin
     * picks modded End biomes from, and marks the End noise settings so its surface rules apply.
     *
     * <p>Needed because TerraBlender only walks the world's own dimension stems at server start, and a CityWorld
     * End's stem holds CityWorld's generator — the vanilla End generator CityWorld fills terrain with lives inside
     * it, where TerraBlender never looks. Without this call BoP's End biomes can never appear, however much
     * wilderness the End has (owner, 2026-09-17: "BoP isn't triggering").
     */
    public static void initializeEnd(net.minecraft.core.RegistryAccess registries,
            Holder<net.minecraft.world.level.dimension.DimensionType> endType,
            net.minecraft.world.level.chunk.ChunkGenerator vanillaEnd, long seed) {
        if (!PRESENT)
            return;
        try {
            Class.forName("terrablender.util.LevelUtils").getMethod("initializeBiomes",
                    net.minecraft.core.RegistryAccess.class, Holder.class, net.minecraft.resources.ResourceKey.class,
                    net.minecraft.world.level.chunk.ChunkGenerator.class, long.class)
                    .invoke(null, registries, endType, net.minecraft.world.level.dimension.LevelStem.END, vanillaEnd, seed);
        } catch (Throwable t) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                    "CityWorld: could not initialise TerraBlender for the End — modded End biomes will not appear", t);
        }
    }

    /**
     * As {@link #initializeEnd}, for the vanilla overworld generator a vanilla-land world builds inside CityWorld's
     * ({@code CityWorldChunkGenerator.vanillaOverworld}). TerraBlender mixes into {@code MultiNoiseBiomeSource} and
     * initialises it only for dimension stems; left uninitialised on 1.20.1 its possible biomes held nulls, and every
     * chunk of a vanilla-land world with Biomes O' Plenty failed in structure placement (owner, 2026-10-04: a lock-up
     * on world creation). Initialised, the mod's biomes also appear in vanilla land, as they do in a vanilla world.
     */
    public static void initializeOverworld(net.minecraft.core.RegistryAccess registries,
            Holder<net.minecraft.world.level.dimension.DimensionType> overworldType,
            net.minecraft.world.level.chunk.ChunkGenerator vanillaOverworld, long seed) {
        if (!PRESENT)
            return;
        try {
            Class.forName("terrablender.util.LevelUtils").getMethod("initializeBiomes",
                    net.minecraft.core.RegistryAccess.class, Holder.class, net.minecraft.resources.ResourceKey.class,
                    net.minecraft.world.level.chunk.ChunkGenerator.class, long.class)
                    .invoke(null, registries, overworldType, net.minecraft.world.level.dimension.LevelStem.OVERWORLD, vanillaOverworld, seed);
        } catch (Throwable t) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                    "CityWorld: could not initialise TerraBlender for vanilla land — modded overworld biomes will not appear", t);
        }
    }

    /** Every biome a mod has registered with TerraBlender for the End (highlands, midlands, edge, islands). */
    public static List<net.minecraft.resources.ResourceKey<Biome>> endBiomes() {
        List<net.minecraft.resources.ResourceKey<Biome>> keys = new java.util.ArrayList<>();
        if (!PRESENT)
            return keys;
        try {
            Class<?> registry = Class.forName("terrablender.api.EndBiomeRegistry");
            for (String list : new String[] { "getHighlandsBiomes", "getMidlandsBiomes", "getEdgeBiomes", "getIslandBiomes" })
                for (Object entry : (List<?>) registry.getMethod(list).invoke(null)) {
                    // FABRIC: a typed call, not getMethod("data"): a Minecraft method is method_NNNNN on a production
                    // server, and the name found nothing there (NoSuchMethodException, 13 times a start, 2026-12-14)
                    Object key = entry instanceof net.minecraft.util.random.WeightedEntry.Wrapper<?> wrapper ? wrapper.getData() : null;
                    if (key instanceof net.minecraft.resources.ResourceKey<?> biome && !keys.contains(biome)) {
                        @SuppressWarnings("unchecked")
                        net.minecraft.resources.ResourceKey<Biome> typed = (net.minecraft.resources.ResourceKey<Biome>) biome;
                        keys.add(typed);
                    }
                }
        } catch (ClassNotFoundException e) {
            // a TerraBlender with no End API (1.20.1's 3.0.1) has no End biomes to add; this runs for every End biome
            // source built, so a stack trace here was 840 lines of noise in a 1.20.1 log
        } catch (Throwable t) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("CityWorld: could not read TerraBlender's End biomes", t);
        }
        return keys;
    }

    private final Climate.ParameterList<Holder<Biome>> parameters;
    private final Climate.@Nullable ParameterList<Holder<Biome>> moddedOnly;
    private final List<Holder<Biome>> biomes;
    private final List<Pair<Climate.ParameterPoint, Holder<Biome>>> points;

    private TerraBlenderBridge(Climate.ParameterList<Holder<Biome>> parameters,
            Climate.@Nullable ParameterList<Holder<Biome>> moddedOnly, List<Holder<Biome>> biomes,
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> points) {
        this.parameters = parameters;
        this.moddedOnly = moddedOnly;
        this.biomes = biomes;
        this.points = points;
    }

    /**
     * The raw {@code (climate point, biome)} pairs, for diagnosis.
     *
     * <p>Exposed so the self-test can answer <em>why</em> a biome is unreachable: comparing the ranges
     * a biome asks for against the ranges CityWorld actually produces says which axis is the gap, and
     * therefore whether the fix is widening an axis or overriding that biome's conditions.
     */
    public List<Pair<Climate.ParameterPoint, Holder<Biome>>> points() {
        return points;
    }

    /**
     * Harvests every overworld region every TerraBlender mod registered, or {@code null} if TerraBlender
     * is absent, contributed nothing, or anything at all went wrong.
     *
     * <p>Call once per world, after registries are frozen. {@code biomeRegistry} must be a real
     * {@link Registry} because that is what {@code Region.addBiomes} takes.
     */
    public static @Nullable TerraBlenderBridge harvest(Registry<Biome> biomeRegistry, HolderGetter<Biome> biomes) {
        return harvest(biomeRegistry, biomes, List.of());
    }

    /**
     * As above, with the pack's own world-preset points ({@link PresetBiomes}) alongside TerraBlender's — the
     * one list every foreign biome is looked up in, however its mod reached vanilla. Without TerraBlender the
     * preset points alone make the bridge.
     */
    public static @Nullable TerraBlenderBridge harvest(Registry<Biome> biomeRegistry, HolderGetter<Biome> biomes,
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> extra) {
        List<Pair<Climate.ParameterPoint, Holder<Biome>>> collected = new ArrayList<>();
        if (PRESENT)
            collected.addAll(regionPoints(biomeRegistry, biomes));
        // The preset's points join only when they bring a foreign biome: vanilla's own preset is every vanilla
        // point, and a bridge made of those alone would gate the surface pools (pointFor) in a world no mod
        // touched — a plan change for everyone, for nothing.
        if (extra.stream().anyMatch(p -> isModded(p.getSecond())))
            collected.addAll(extra);
        // a region's placeholder ("vanilla's biome here") is not a biome to place: out before anything lists it
        collected.removeIf(p -> p.getSecond().unwrapKey().map(PresetBiomes::isPlaceholder).orElse(false));
        if (collected.isEmpty())
            return null;
        java.util.LinkedHashSet<Holder<Biome>> distinct = new java.util.LinkedHashSet<>();
        for (Pair<Climate.ParameterPoint, Holder<Biome>> p : collected)
            distinct.add(p.getSecond());
        // The foreign-only view, for the reserved share — see findModded.
        List<Pair<Climate.ParameterPoint, Holder<Biome>>> mods = collected.stream()
                .filter(p -> isModded(p.getSecond())).toList();
        return new TerraBlenderBridge(new Climate.ParameterList<>(collected),
                mods.isEmpty() ? null : new Climate.ParameterList<>(mods), List.copyOf(distinct),
                List.copyOf(collected));
    }

    /** Every (point, biome) every TerraBlender overworld region declares; empty on any surprise. */
    private static List<Pair<Climate.ParameterPoint, Holder<Biome>>> regionPoints(Registry<Biome> biomeRegistry,
            HolderGetter<Biome> biomes) {
        try {
            Class<?> regionsClass = Class.forName(REGIONS);
            @SuppressWarnings("unchecked")
            Class<Enum<?>> regionTypeClass = (Class<Enum<?>>) Class.forName(REGION_TYPE);
            Object overworld = null;
            for (Object constant : regionTypeClass.getEnumConstants())
                if ("OVERWORLD".equals(((Enum<?>) constant).name()))
                    overworld = constant;
            if (overworld == null)
                return List.of();

            Method get = regionsClass.getMethod("get", regionTypeClass);
            Object regionList = get.invoke(null, overworld);
            if (!(regionList instanceof List<?> regions) || regions.isEmpty())
                return List.of();

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> collected = new ArrayList<>();

            for (Object region : regions) {
                Method addBiomes = region.getClass().getMethod("addBiomes", Registry.class,
                        java.util.function.Consumer.class);
                addBiomes.setAccessible(true);
                java.util.function.Consumer<Object> sink = pair -> {
                    // Pair<Climate.ParameterPoint, ResourceKey<Biome>> — vanilla types on both sides,
                    // so no TerraBlender class escapes this method.
                    if (!(pair instanceof Pair<?, ?> p))
                        return;
                    if (!(p.getFirst() instanceof Climate.ParameterPoint point))
                        return;
                    if (!(p.getSecond() instanceof ResourceKey<?> key))
                        return;
                    @SuppressWarnings("unchecked")
                    ResourceKey<Biome> biomeKey = (ResourceKey<Biome>) key;
                    biomes.get(biomeKey).ifPresent(holder -> collected.add(Pair.of(point, holder)));
                };
                try {
                    addBiomes.invoke(region, biomeRegistry, sink);
                } catch (Throwable perRegion) {
                    // One bad region must not lose the rest — skip it and carry on.
                }
            }

            return collected;
        } catch (Throwable t) {
            // Any surprise at all — API moved, mod half-loaded — means no regions, not a broken world.
            return List.of();
        }
    }

    /**
     * Every biome this bridge can produce.
     *
     * <p><b>These must go into the biome source's {@code possibleBiomes()}.</b> Vanilla filters biome
     * features and drops structure sets against that set, so a biome this can return but that set does
     * not list would generate bare and take its structures with it — the same failure that made ancient
     * cities impossible before the biome map became 3D.
     */
    public List<Holder<Biome>> biomes() {
        return biomes;
    }

    /**
     * The modded biome for a climate point, or {@code null} if none matched.
     *
     * <p>{@code findValue} always returns <em>something</em> when the list is non-empty (it picks the
     * nearest point in seven-dimensional space), so a null here really means "no list".
     */
    public @Nullable Holder<Biome> find(Climate.TargetPoint target) {
        return parameters == null ? null : parameters.findValue(target);
    }

    /**
     * The best <em>modded</em> biome for a climate point, ignoring the vanilla biomes TerraBlender's
     * regions also carry. {@code null} if no mod contributed any biome.
     *
     * <p><b>Why this exists — measured, not assumed.</b> {@link #find} answers with the nearest point in
     * 7-D space, and a region's vanilla entries compete on equal terms. 25 of BoP's 31 unreachable
     * biomes were found to overlap CityWorld's emitted ranges on <em>every</em> axis and lose anyway,
     * simply because some other point sat closer; widening an axis cannot reach them, because there is
     * no gap to widen. Asking the same question with vanilla's points removed does, since it changes
     * <em>who</em> is competing rather than where the query lands.
     *
     * <p>This must not be the only lookup, or modded biomes would take the whole map — the failure the
     * modded-hit check in {@code CityWorldBiomeLookup} was added to prevent. It is for the reserved
     * share, where CityWorld has already decided a mod may own this ground.
     */
    public @Nullable Holder<Biome> findModded(Climate.TargetPoint target) {
        return moddedOnly == null ? null : moddedOnly.findValue(target);
    }

    /**
     * The climate ranges a biome declared, or {@code null} if this bridge never saw it.
     *
     * <p>Used to keep a surface-pool patch inside the ground its own author intended. A biome may
     * declare several points; the first is enough to say "roughly here".
     */
    public Climate.@Nullable ParameterPoint pointFor(Holder<Biome> biome) {
        for (Pair<Climate.ParameterPoint, Holder<Biome>> pair : points)
            if (pair.getSecond().equals(biome))
                return pair.getFirst();
        return null;
    }

    /**
     * Whether a biome is a mod's rather than vanilla's — {@link PresetBiomes#isForeign}: anything vanilla itself
     * does not define, whatever its namespace. The namespace test this was until 6.11 called a backport's
     * {@code minecraft:pale_garden} vanilla, so a pale garden never stood on CityWorld land.
     */
    public static boolean isModded(Holder<Biome> biome) {
        return PresetBiomes.isForeign(biome);
    }
}
