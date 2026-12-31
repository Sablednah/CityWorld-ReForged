package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * How a building's name is lettered on its wall, from data (8.2): {@code cityworld:sign_style}, files at
 * {@code data/<ns>/cityworld/sign_style/<name>.json}. {@code Support/BuildingSigns} draws them.
 *
 * <pre>
 * {
 *   "kinds": ["shop", "arcade"],            which buildings (a kind, or a group: "homes", "business", "trade", "works", "civic", "transit"); none: all
 *   "districts": ["shopping", "midrise"],   only in these districts; none: any
 *   "looks": ["cyberpunk"],                 only in worlds of these looks; none: any
 *   "weight": 3,                            its share among the styles that may be used
 *   "district_weights": {"shopping": 9},    its share in a district that is to have more of it, or less (0: none)
 *   "form": "board",                        "letters" on the wall itself, a "board" behind them, a small "plaque" by the door,
 *                                           or the name plate on a "desk" (kinds: "reception", "executive", "office")
 *   "colors": ["#ff2bd6", "#00e5ff"],       the letters; none: black or white, whichever stands out
 *   "backgrounds": ["#101018"],             the board (a board with none is black or white against its letters)
 *   "bold": true, "italic": false, "upper": true, "shadow": false,
 *   "lit": "always",                        "always", "never", or "some" (the share cities.lots.signs.lit)
 *   "font": {"id": "mypack:lettering",      a font of a resource pack (the client must have it), with
 *            "advance": 7},                 the width of each of its characters in pixels (0: the default font's own)
 *   "spacing": 1,                           spaces set between the letters (an inscription)
 *   "size": 1.0,                            its letters against the setting's heights
 *   "rounded": "some",                      a board's corners stepped in: "always", "never", or "some" (the share
 *                                           cities.lots.signs.rounded)
 *   "sizes": ["small", "normal"],           only for signs of these sizes; none: any (a board is never large)
 *   "body": "minecraft:dark_oak_planks"     a desk plate's: the block it is made of, behind its face
 * }
 * </pre>
 *
 * <p>A style that names the world's look and the district is used before one that names the district, before one
 * that names the look, before one that names neither: as the block pools' own copies are. Letters are only set in a
 * colour that stands out from what is behind them, so a style of gold letters is passed over on a sandstone wall.
 * Where no style fits, or there is no file at all, a name is set on a plain board: the setting
 * {@code cities.lots.signs.enabled} is what switches the signs off.
 */
public final class SignStyles {

    private SignStyles() {
    }

    /** A resource pack's font, and how wide the server is to take each of its characters to be. */
    public record Font(String id, int advance) {
        public static final Codec<Font> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Font::id),
                Codec.intRange(0, 64).optionalFieldOf("advance", 0).forGetter(Font::advance))
                .apply(i, Font::new));
    }

    public record Style(List<String> kinds, List<String> districts, List<String> looks, double weight,
            Map<String, Double> districtWeights, String form, List<String> colors, List<String> backgrounds,
            boolean bold, boolean italic, boolean upper, boolean shadow, String lit, Optional<Font> font, int spacing,
            More more) {
        /** The last of a style's fields, grouped to stay under RecordCodecBuilder's sixteen (flat in the JSON). */
        public record More(double size, String rounded, List<String> sizes, String body) {
            public static final More DEFAULT = new More(1.0, "some", List.of(), "");
            static final com.mojang.serialization.MapCodec<More> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.doubleRange(0.1, 4.0).optionalFieldOf("size", 1.0).forGetter(More::size),
                    Codec.STRING.optionalFieldOf("rounded", "some").forGetter(More::rounded),
                    Codec.STRING.listOf().optionalFieldOf("sizes", List.of()).forGetter(More::sizes),
                    Codec.STRING.optionalFieldOf("body", "").forGetter(More::body))
                    .apply(i, More::new));
        }

        public static final Codec<Style> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("kinds", List.of()).forGetter(Style::kinds),
                Codec.STRING.listOf().optionalFieldOf("districts", List.of()).forGetter(Style::districts),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Style::looks),
                Codec.doubleRange(0.0, 1000.0).optionalFieldOf("weight", 1.0).forGetter(Style::weight),
                Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0.0, 1000.0))
                        .optionalFieldOf("district_weights", Map.of()).forGetter(Style::districtWeights),
                Codec.STRING.optionalFieldOf("form", "letters").forGetter(Style::form),
                Codec.STRING.listOf().optionalFieldOf("colors", List.of()).forGetter(Style::colors),
                Codec.STRING.listOf().optionalFieldOf("backgrounds", List.of()).forGetter(Style::backgrounds),
                Codec.BOOL.optionalFieldOf("bold", false).forGetter(Style::bold),
                Codec.BOOL.optionalFieldOf("italic", false).forGetter(Style::italic),
                Codec.BOOL.optionalFieldOf("upper", false).forGetter(Style::upper),
                Codec.BOOL.optionalFieldOf("shadow", false).forGetter(Style::shadow),
                Codec.STRING.optionalFieldOf("lit", "some").forGetter(Style::lit),
                Font.CODEC.optionalFieldOf("font").forGetter(Style::font),
                Codec.intRange(0, 4).optionalFieldOf("spacing", 0).forGetter(Style::spacing),
                More.CODEC.forGetter(Style::more))
                .apply(i, Style::new));

        public double size() {
            return more.size();
        }

        /** Whether a sign of this size may be in this style. */
        public boolean comesIn(String size) {
            return more.sizes().isEmpty() || has(more.sizes(), size);
        }

        public boolean board() {
            return form.equalsIgnoreCase("board");
        }

        public boolean plaque() {
            return form.equalsIgnoreCase("plaque");
        }

        public boolean desk() {
            return form.equalsIgnoreCase("desk");
        }

        /** Its share among the styles of a district. */
        public double weightIn(String district) {
            if (district != null)
                for (Map.Entry<String, Double> e : districtWeights.entrySet())
                    if (e.getKey().equalsIgnoreCase(district))
                        return e.getValue();
            return weight;
        }
    }

    public record Entry(ResourceLocation id, Style style) {
    }

    public static final ResourceKey<Registry<Style>> STYLES = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "sign_style"));

    private static volatile List<Entry> all = List.of();

    /** Reads the registry off a loaded level, in id order, so the same files letter the same signs. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Style> registry = access.registryOrThrow(STYLES);
            List<Map.Entry<ResourceKey<Style>, Style>> files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            List<Entry> found = new ArrayList<>();
            for (Map.Entry<ResourceKey<Style>, Style> e : files)
                found.add(new Entry(e.getKey().location(), e.getValue()));
            all = List.copyOf(found);
        } catch (RuntimeException e) {
            all = List.of();
            CityWorldMod.LOGGER.warn("CityWorld sign styles: could not read the registry: {}", e.toString());
        }
    }

    public static int count() {
        return all.size();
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
     * The styles a building of this kind (or its group) may wear here, the most particular first: those naming this
     * look and this district, else those naming the district, else the look, else neither. In id order.
     */
    public static List<Entry> forBuilding(String kind, String group, String look, String district) {
        return styles(kind, group, look, district, s -> !s.plaque() && !s.desk());
    }

    /** The same among the plates by a street door. */
    public static List<Entry> forPlaque(String kind, String group, String look, String district) {
        return styles(kind, group, look, district, Style::plaque);
    }

    /** The same among the name plates on desks. */
    public static List<Entry> forDesk(String kind, String look, String district) {
        return styles(kind, "desk", look, district, Style::desk);
    }

    /** What a desk plate of this style is made of (its id's path, as a plate keeps it); empty where it does not say. */
    public static String bodyOf(String path) {
        for (Entry e : all)
            if (e.style().desk() && e.id().getPath().equals(path))
                return e.style().more().body();
        return "";
    }

    private static List<Entry> styles(String kind, String group, String look, String district,
            java.util.function.Predicate<Style> form) {
        List<Entry> both = new ArrayList<>(), byDistrict = new ArrayList<>(), byLook = new ArrayList<>(),
                plain = new ArrayList<>();
        for (Entry e : all) {
            Style s = e.style();
            if (!form.test(s))
                continue;
            if (!s.kinds().isEmpty() && !has(s.kinds(), kind) && !has(s.kinds(), group))
                continue;
            boolean looked = !s.looks().isEmpty(), placed = !s.districts().isEmpty();
            if (looked && !has(s.looks(), look) || placed && !has(s.districts(), district))
                continue;
            (looked && placed ? both : placed ? byDistrict : looked ? byLook : plain).add(e);
        }
        return !both.isEmpty() ? both : !byDistrict.isEmpty() ? byDistrict : !byLook.isEmpty() ? byLook : plain;
    }
}
