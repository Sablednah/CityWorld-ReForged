package me.daddychurchill.CityWorld.worldgen;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * The kinds of zone a world can be dealt into (7.7): {@code data/<namespace>/cityworld/zone/<name>.json}.
 *
 * <pre>
 * { "state": "ruined", "look": "yourlook", "weight": 0 }
 * </pre>
 *
 * A zone is a stretch of the world (whole districts; on vanilla land a whole city) that is drawn its own way.
 * {@code state} is what has become of it: {@code standing} (as built, nothing overgrown), {@code abandoned} (as
 * built, overgrown, nobody home) or {@code ruined} (decayed, overgrown, with what an Apocalypse brings); left out,
 * the place is whatever the world's own settings make it. {@code look} is the look it is drawn in, the same name a
 * world type's {@code world.look} carries: every palette, block pool, building kind, spawn, room, shop and wrap
 * file that asks for that look is used there, and nowhere else; left out, the world's own. {@code weight} is its
 * share in a world whose settings name no mix of their own ({@code zones.mix}); 0, the default, keeps it out of
 * every world that does not name it.
 *
 * <p>CityWorld's own three, {@code cityworld:standing}, {@code cityworld:abandoned} and {@code cityworld:ruined},
 * are built in (state only, weight 0); a file of the same id replaces one. The owner's ask (2026-12-12): "an
 * Avatar: Last Airbender theme could zone each vanilla city as earth/fire/water themed city zones, big species
 * zones elf/dwarf/human/orc ... let all the datapacks for palettes for building materials decor etc target a zone.
 * And let them make new zone declarations."
 */
public final class ZoneKinds {

    private ZoneKinds() {}

    public record Kind(Optional<String> state, Optional<String> look, double weight) {
        public static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("state").forGetter(Kind::state),
                Codec.STRING.optionalFieldOf("look").forGetter(Kind::look),
                Codec.doubleRange(0.0, 100.0).optionalFieldOf("weight", 0.0).forGetter(Kind::weight))
                .apply(i, Kind::new));
    }

    public static final ResourceKey<Registry<Kind>> ZONES = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "zone"));

    private record Bound(CityWorldGenerator.Dealt zone, double weight) {}

    private static final Map<String, Bound> BUILT_IN = builtIn();

    private static volatile Map<String, Bound> bound = BUILT_IN;

    private static Map<String, Bound> builtIn() {
        Map<String, Bound> own = new LinkedHashMap<>();
        for (CityWorldGenerator.Zone state : new CityWorldGenerator.Zone[] { CityWorldGenerator.Zone.STANDING,
                CityWorldGenerator.Zone.ABANDONED, CityWorldGenerator.Zone.RUINED }) {
            CityWorldGenerator.Dealt zone = CityWorldGenerator.Dealt.of(state);
            own.put(zone.id(), new Bound(zone, 0.0));
        }
        return Map.copyOf(own);
    }

    /** Reads the registry off a loaded level: CityWorld's three, and every file (one of the same id replaces). */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Kind> registry = access.registryOrThrow(ZONES);
            var files = new java.util.ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            Map<String, Bound> kept = new LinkedHashMap<>(BUILT_IN);
            for (var e : files) {
                String id = e.getKey().location().toString();
                Kind k = e.getValue();
                String look = k.look().map(l -> l.trim().toLowerCase(Locale.ROOT)).filter(l -> l.matches("[a-z0-9_.-]+"))
                        .orElse(null);
                if (k.look().isPresent() && look == null)
                    CityWorldMod.LOGGER.warn("CityWorld zones: {} names a look a tag cannot carry ({}): it draws in the world's",
                            id, k.look().get());
                kept.put(id, new Bound(new CityWorldGenerator.Dealt(id, stateOf(id, k.state().orElse(null)), look),
                        k.weight()));
            }
            bound = Map.copyOf(kept);
            if (!files.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld zones: {} file(s)", files.size());
        } catch (RuntimeException e) {
            bound = BUILT_IN;
            CityWorldMod.LOGGER.warn("CityWorld zones: could not read the registry: {}", e.toString());
        }
    }

    private static CityWorldGenerator.Zone stateOf(String id, String state) {
        if (state == null || state.isBlank())
            return CityWorldGenerator.Zone.WORLD;
        try {
            CityWorldGenerator.Zone zone = CityWorldGenerator.Zone.valueOf(state.trim().toUpperCase(Locale.ROOT));
            if (zone != CityWorldGenerator.Zone.WORLD)
                return zone;
        } catch (IllegalArgumentException e) {
            // said below
        }
        CityWorldMod.LOGGER.warn("CityWorld zones: {} has state \"{}\" (standing, abandoned or ruined): it is as the world is",
                id, state);
        return CityWorldGenerator.Zone.WORLD;
    }

    /** An id as written in a settings file: a bare name is one of CityWorld's own. */
    public static String normal(String id) {
        String name = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return name.indexOf(':') >= 0 ? name : CityWorldMod.MODID + ":" + name;
    }

    /** The zone of this id, or null: no such file here (its pack is not installed). */
    public static CityWorldGenerator.Dealt get(String id) {
        Bound b = bound.get(normal(id));
        return b == null ? null : b.zone();
    }

    /** The mix of a world whose settings name none: every declared zone that asks for a share, by id. */
    public static Map<String, Double> declared() {
        Map<String, Double> mix = new TreeMap<>();
        bound.forEach((id, b) -> {
            if (b.weight() > 0.0)
                mix.put(id, b.weight());
        });
        return mix;
    }

    /** How many zones are known (the self-test: CityWorld's own three with no pack). */
    public static int count() {
        return bound.size();
    }
}
