package me.daddychurchill.CityWorld.Support;

import java.util.List;
import java.util.Locale;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * Per-part palettes (6.14): a block tag for each part of a building or street, so a datapack can say which blocks
 * CityWorld uses for, say, office walls and nothing else. Asked for on GitHub issue #5 ("choose what kind of blocks
 * cityworld generates per part of the structure"), and the seam the owner's later city styles are meant to be built
 * from: a style is mostly a set of these.
 *
 * <p>A part reads, in order: the world's own look (7.4, {@code world.look}:
 * {@code palette/look/<look>/district/<district>/<part>} then {@code palette/look/<look>/<part>}), its biome theme's
 * ({@code palette/biome/<theme>/<part>}, 7.3), its district's ({@code palette/district/<district>/<part>}, 7.4),
 * the style's ({@code palette/<style>/<part>}, e.g. {@code palette/apocalypse/building/wall}), then the general
 * {@code #cityworld:palette/<part>} — see {@link #poolFor(CityWorldGenerator, Part, String, int, int)}. <b>Every one ships empty</b>, and an empty part changes nothing: the call
 * site keeps the block it already picked, with the rolls it always made. A filled part replaces that block with one
 * from the tag, picked on dice of its own, seeded from the world seed, the part and the position it is given — so a
 * pack never shifts any other choice in the building, and the same seed builds the same city.
 */
public final class Palettes {

    private Palettes() {
    }

    /** Every part a pack can fill, with its tag path under {@code cityworld:palette/}. */
    public enum Part {
        /** Office blocks, shops, libraries, museums and warehouses: the outside walls (and the interior walls). */
        BUILDING_WALL("building/wall"),
        BUILDING_FOUNDATION("building/foundation"),
        /** The floor and ceiling slabs between storeys. */
        BUILDING_FLOOR("building/floor"),
        BUILDING_ROOF("building/roof"),
        /** Corner columns and trim. */
        BUILDING_COLUMN("building/column"),
        BUILDING_WINDOW("building/window"),
        /**
         * A course round the outside of the building at every floor line (7.4): a band of trim, or a strip of light.
         * Nothing is drawn there unless a pack fills it — the floor's own edge shows, as it always did.
         */
        BUILDING_TRIM("building/trim"),
        /**
         * The thin posts a building stands at its stepped corners and raises as its roof aerial (7.4): spruce fence
         * and cobblestone wall unless a pack fills it.
         */
        BUILDING_POST("building/post"),
        /** A loading quay's derrick (7.4): its mast, and its arm out over the water. Spruce unless filled. */
        QUAY_CRANE_MAST("quay/crane_mast"),
        QUAY_CRANE_ARM("quay/crane_arm"),
        /** City halls and other civic buildings. */
        GOVERNMENT_WALL("government/wall"),
        GOVERNMENT_FOUNDATION("government/foundation"),
        GOVERNMENT_FLOOR("government/floor"),
        GOVERNMENT_ROOF("government/roof"),
        GOVERNMENT_COLUMN("government/column"),
        /** Houses, the modern houses among them. */
        HOUSE_WALL("house/wall"),
        HOUSE_FLOOR("house/floor"),
        HOUSE_CEILING("house/ceiling"),
        HOUSE_ROOF("house/roof"),
        HOUSE_WINDOW("house/window"),
        /** Rural shacks and cabins. */
        SHACK_WALL("shack/wall"),
        SHACK_FLOOR("shack/floor"),
        SHACK_ROOF("shack/roof"),
        /** Garden and farm sheds. */
        SHED_WALL("shed/wall"),
        SHED_ROOF("shed/roof"),
        /** Factories: the hall's inner walls, the office block, the supports and the smokestack. */
        FACTORY_WALL("factory/wall"),
        FACTORY_OFFICE("factory/office"),
        FACTORY_SUPPORT("factory/support"),
        FACTORY_SMOKESTACK("factory/smokestack"),
        /** Paved roads, one pick for the whole world. */
        STREET_SURFACE("street/surface"),
        STREET_LINES("street/lines"),
        /** Placed as given: the default is a stone slab, so a full block raises the pavement a half step. */
        STREET_SIDEWALK("street/sidewalk"),
        /** A pedestrian market street's paving (7.4, {@code cities.marketStreets}): the sidewalk's own unless filled. */
        STREET_PEDESTRIAN("street/pedestrian"),
        /** A bridge's deck (7.4): a slab, single and double by turns up the ramps; birch slabs unless filled. */
        STREET_BRIDGE("street/bridge"),
        /** A bridge's rail (7.4): a fence or bars along each edge; spruce fence unless filled. */
        STREET_BRIDGE_RAIL("street/bridge_rail"),
        /** A greenhouse over a crop field (7.4, cities.lots.greenhouses): white concrete, glass and sea lanterns unless filled. */
        FARM_GREENHOUSE_FRAME("farm/greenhouse_frame"),
        FARM_GREENHOUSE_GLASS("farm/greenhouse_glass"),
        FARM_GREENHOUSE_LIGHT("farm/greenhouse_light"),
        /** A greenhouse's doors (7.4): a door block, hung as a pair toward each road; an open doorway unless filled. */
        FARM_GREENHOUSE_DOOR("farm/greenhouse_door"),
        /** A hay barn (7.4, cities.lots.barns): its posts (stripped spruce logs), walls (spruce planks) and roof (dark oak planks) unless filled. */
        FARM_BARN_FRAME("farm/barn_frame"),
        FARM_BARN_WALL("farm/barn_wall"),
        FARM_BARN_ROOF("farm/barn_roof"),
        /** What a barn's stores are kept in (7.4): barrels unless filled; a container is filled from chests/farmworks_output. */
        FARM_BARN_CRATE("farm/barn_crate"),
        /** The bed every tilled field is laid in, in place of farmland (7.4): a pack's own soil, or none at all. */
        FARM_SOIL("farm/soil"),
        /** A zen garden (7.4, cities.lots.zenGardens): its raked ground (sand), the rake's lines (smooth sandstone), its rocks (mossy cobblestone). */
        PARK_ZEN_GROUND("park/zen_ground"),
        PARK_ZEN_RAKE("park/zen_rake"),
        PARK_ZEN_ROCK("park/zen_rock"),
        /** A zen garden's stepping stones (7.4): smooth stone set in the ground; a thin piece is laid on the sand. */
        PARK_ZEN_STEP("park/zen_step");

        public final String path;

        Part(String path) {
            this.path = path;
        }
    }

    /**
     * {@code current}, or — when the pack fills {@code part} — a block from it, picked by the world seed, the part
     * and {@code (x, z)}. Lots pass their chunk; a pick that is one per world passes {@code (0, 0)}.
     */
    public static Material pick(CityWorldGenerator generator, Part part, int x, int z, Material current) {
        return pick(generator, part, null, x, z, current);
    }

    /**
     * As {@link #pick(CityWorldGenerator, Part, int, int, Material)}, for a lot that knows its district
     * ({@link #districtOf}): the district's palettes are read too (7.4).
     */
    public static Material pick(CityWorldGenerator generator, Part part, String district, int x, int z,
            Material current) {
        List<Material> pool = poolFor(generator, part, district, x, z);
        if (pool.isEmpty())
            return current;
        Odds odds = new Odds(seed(generator.getWorldSeed(), part, x, z));
        return pool.get(odds.getRandomInt(pool.size()));
    }

    /**
     * A platmap's district as palettes name it: its context's family in lower case — {@code highrise},
     * {@code midrise}, {@code lowrise}, {@code industrial}, {@code municipal}, {@code construction},
     * {@code neighborhood}, {@code farm}, {@code park}, {@code outland}, {@code nature}. Null while the platmap has
     * no context yet. Read off the platmap a lot was handed: never asked of the generator, which would plan the
     * platmap being planned.
     */
    /** The district of the platmap this thread is drawing, or null (set round drawing a chunk: PlatMap). */
    private static final ThreadLocal<String> DRAWING = new ThreadLocal<>();

    public static String drawingDistrict() {
        return DRAWING.get();
    }

    /** Sets the district being drawn and answers the one before, for {@link #exitDistrict}. */
    public static String enterDistrict(String district) {
        String before = DRAWING.get();
        if (district == null)
            DRAWING.remove();
        else
            DRAWING.set(district);
        return before;
    }

    public static void exitDistrict(String before) {
        enterDistrict(before);
    }

    public static String districtOf(me.daddychurchill.CityWorld.Support.PlatMap platmap) {
        if (platmap == null || platmap.context == null)
            return null;
        return platmap.context.getSchematicFamily().name().toLowerCase(Locale.ROOT);
    }

    /** As {@link #poolFor(CityWorldGenerator, Part, String, int, int)} with no district. */
    public static List<Material> poolFor(CityWorldGenerator generator, Part part, int x, int z) {
        return poolFor(generator, part, null, x, z);
    }

    /**
     * The palette for {@code part} at a chunk, the first of these a pack fills:
     * <ol>
     * <li>the world's own look ({@code world.look}, 7.4), for the district then for any:
     * {@code #cityworld:palette/look/<look>/district/<district>/<part>}, {@code #cityworld:palette/look/<look>/<part>}
     * — a world type that names a set is a look of its own, so it comes before a biome theme;</li>
     * <li>its biome theme's, {@code #cityworld:palette/biome/<theme>/<part>} ({@code worldgen/BiomeThemes}; 7.3);</li>
     * <li>the district's, {@code #cityworld:palette/district/<district>/<part>} (7.4);</li>
     * <li>the style's, {@code #cityworld:palette/<style>/<part>};</li>
     * <li>the general one, {@code #cityworld:palette/<part>}.</li>
     * </ol>
     * Empty when none is filled: the caller keeps its own block.
     */
    public static List<Material> poolFor(CityWorldGenerator generator, Part part, String district, int x, int z) {
        String look = lookOf(generator);
        if (look != null) {
            if (district != null) {
                List<Material> own = resolve("look/" + look + "/district/" + district + "/" + part.path);
                if (!own.isEmpty())
                    return own;
            }
            List<Material> own = resolve("look/" + look + "/" + part.path);
            if (!own.isEmpty())
                return own;
        }
        String theme = generator.paletteThemeAt(x, z);
        if (theme != null) {
            List<Material> themed = resolve("biome/" + theme + "/" + part.path);
            if (!themed.isEmpty())
                return themed;
        }
        if (district != null) {
            List<Material> local = resolve("district/" + district + "/" + part.path);
            if (!local.isEmpty())
                return local;
        }
        return styleOrGeneral(generator, part);
    }

    /**
     * A pick that is one per world (the street's surface, lines and sidewalk): no place, so no biome theme and no
     * district. Seeded as {@code pick(.., 0, 0, ..)} always was, so a pack's world keeps the street it had.
     */
    public static Material pickWorld(CityWorldGenerator generator, Part part, Material current) {
        List<Material> pool = poolFor(generator, part);
        if (pool.isEmpty())
            return current;
        Odds odds = new Odds(seed(generator.getWorldSeed(), part, 0, 0));
        return pool.get(odds.getRandomInt(pool.size()));
    }

    /** The world's look's palette for {@code part}, else the style's own, else the general one, else empty. */
    public static List<Material> poolFor(CityWorldGenerator generator, Part part) {
        String look = lookOf(generator);
        if (look != null) {
            List<Material> own = resolve("look/" + look + "/" + part.path);
            if (!own.isEmpty())
                return own;
        }
        return styleOrGeneral(generator, part);
    }

    /** Whether the world's look (or the zone's) fills this part with a palette of its own: {@code palette/look/<look>/<part>}. */
    public static boolean lookFills(CityWorldGenerator generator, Part part) {
        String look = lookOf(generator);
        return look != null && !resolve("look/" + look + "/" + part.path).isEmpty();
    }

    private static List<Material> styleOrGeneral(CityWorldGenerator generator, Part part) {
        String style = generator.worldStyle.name().toLowerCase(Locale.ROOT);
        List<Material> own = resolve(style + "/" + part.path);
        return own.isEmpty() ? resolve(part.path) : own;
    }

    /** The world's look (settings {@code world.look}), or null: unset, or not a name a tag can carry. */
    public static String lookOf(CityWorldGenerator generator) {
        String look = generator.lookHere(); // (the zone's, while one of its districts is planned or drawn)
        if (look == null || look.isBlank())
            return null;
        look = look.trim().toLowerCase(Locale.ROOT);
        return look.matches("[a-z0-9_.-]+") ? look : null;
    }

    private static List<Material> resolve(String path) {
        return MaterialTags.resolve(MaterialTags.key("cityworld:palette/" + path));
    }

    private static long seed(long worldSeed, Part part, int x, int z) {
        long h = worldSeed ^ (part.path.hashCode() * 0x9E3779B97F4A7C15L);
        h ^= x * 0xC2B2AE3D27D4EB4FL;
        h ^= z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}
