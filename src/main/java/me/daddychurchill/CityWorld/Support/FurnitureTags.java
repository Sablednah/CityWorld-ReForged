package me.daddychurchill.CityWorld.Support;

import java.util.List;

import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Furniture by <b>role</b> — "something to sit on", "something to eat at" — rather than by block name.
 *
 * <p>CityWorld furnishes rooms out of these tags, so a furniture mod joins by being tagged and needs no
 * code at all. Macaw's and Refurbished ship ~1,200 blocks between them on a regular
 * {@code <material>_<kind>} naming scheme; {@code scripts/gen_furniture_tags.py} derives the tags from
 * an installed mod rather than anyone hand-writing them, and every entry is {@code "required": false}
 * so the tags cost nothing when the mod is absent. Fantasy's Furniture sets share one block vocabulary
 * and are recognised at runtime instead ({@link FurnitureSets}), so a set this build never saw still
 * lands in the pools.
 *
 * <p><b>Orientation cannot be inferred, and that is the whole reason the data map exists.</b> Measured
 * from model geometry: Macaw's chair uses {@code facing} as the direction its occupant looks, Macaw's
 * <em>sofa</em> is 90° off that, and Refurbished uses {@code facing} for the direction the backrest
 * points. Three conventions across two mods — and one mod disagreeing with itself — so "seat or back?"
 * is not a rich enough question. {@code cityworld:furniture} carries a rotation offset per block, in
 * degrees, and {@link #facingFor} applies it.
 */
public final class FurnitureTags {

    private FurnitureTags() {}

    public static final TagKey<Block> CHAIR = key("chair");
    public static final TagKey<Block> TABLE = key("table");
    public static final TagKey<Block> SOFA = key("sofa");
    public static final TagKey<Block> DESK = key("desk");
    public static final TagKey<Block> COUNTER = key("counter");
    public static final TagKey<Block> CABINET = key("cabinet");
    public static final TagKey<Block> DRAWER = key("drawer");
    public static final TagKey<Block> WARDROBE = key("wardrobe");
    public static final TagKey<Block> BOOKSHELF = key("bookshelf");
    public static final TagKey<Block> SINK = key("sink");
    public static final TagKey<Block> TOILET = key("toilet");
    public static final TagKey<Block> BATH = key("bath");
    public static final TagKey<Block> LAMP = key("lamp");

    // the appliance round: Refurbished's household pieces. The fridge "double block" is a fridge
    // with a separate freezer block stacked on top.
    public static final TagKey<Block> CEILING_FAN = key("ceiling_fan");
    public static final TagKey<Block> TV = key("tv");
    public static final TagKey<Block> FRIDGE = key("fridge");
    public static final TagKey<Block> FREEZER = key("freezer");
    public static final TagKey<Block> STOVE = key("stove");
    public static final TagKey<Block> MICROWAVE = key("microwave");
    public static final TagKey<Block> TOASTER = key("toaster");
    public static final TagKey<Block> CUTTING_BOARD = key("cutting_board");
    public static final TagKey<Block> BIN = key("bin");
    /** (8.2) A bank of letter boxes in a block of flats' lobby, stood against a wall two high; empty: a chiseled bookshelf. */
    public static final TagKey<Block> MAILBOX = key("mailbox");
    public static final TagKey<Block> COMPUTER = key("computer");
    public static final TagKey<Block> CRATE = key("crate");
    public static final TagKey<Block> WORKBENCH = key("workbench");
    /** 7.4: a washing machine, stood against a kitchen's free wall now and then. Empty as shipped. */
    public static final TagKey<Block> WASHER = key("washer");

    // 8.2, bathrooms and kitchens fitted out (FitBathroom, FitKitchen). Every one ships EMPTY, and each has a
    // stand-in of vanilla blocks or is left out.
    /** A shower, two blocks tall (declare the upper half in the furniture map's {@code layout}); empty: a drain plate
     *  under a tap and a shower head of vanilla blocks. */
    public static final TagKey<Block> SHOWER = key("shower");
    /** A bathroom's basin; empty: the {@link #SINK} pool, then a cauldron. */
    public static final TagKey<Block> BASIN = key("basin");
    /** A towel rack, hung on a wall at head height; empty: a white banner. */
    public static final TagKey<Block> TOWEL_RACK = key("towel_rack");
    /** A cabinet on the wall in the cell above a basin; empty: an iron trapdoor stood against the wall (a mirror). */
    public static final TagKey<Block> BATHROOM_CABINET = key("bathroom_cabinet");
    /** A hood on the wall over the cooker, under the ceiling; empty: an upturned stair. */
    public static final TagKey<Block> OVEN_HOOD = key("oven_hood");
    /** A kitchen's wall unit, on the wall over the lower run, under the ceiling; empty: a trapdoor stood against the wall. */
    public static final TagKey<Block> WALL_UNIT = key("wall_unit");
    /** Racks on the wall behind the worktop, at the height of what stands on it. No stand-in. */
    public static final TagKey<Block> SPICE_RACK = key("spice_rack");
    public static final TagKey<Block> KNIFE_RACK = key("knife_rack");
    /** A tumble dryer, beside the washer where a kitchen is big enough for both. No stand-in. */
    public static final TagKey<Block> DRYER = key("dryer");
    /** Worktop clutter, beside the {@link #TOASTER}, {@link #MICROWAVE} and {@link #CUTTING_BOARD}. No stand-in. */
    public static final TagKey<Block> KETTLE = key("kettle");
    public static final TagKey<Block> BLENDER = key("blender");
    public static final TagKey<Block> JAR = key("jar");

    // the Fantasy's Furniture round: beds join a pool (vanilla seeds + modded singles and 2×2
    // doubles), freestanding floor lamps, and wall shelves that something can stand on
    public static final TagKey<Block> BED = key("bed");
    public static final TagKey<Block> FLOOR_LAMP = key("floor_lamp");
    public static final TagKey<Block> SHELF = key("shelf");
    // 8.2: an office's and a shop's own (Support/OfficeFitter, Support/ShopFloor). Empty as shipped.
    public static final TagKey<Block> PARTITION = key("partition");
    public static final TagKey<Block> MEETING_TABLE = key("meeting_table");
    public static final TagKey<Block> WHITEBOARD = key("whiteboard");
    public static final TagKey<Block> WATER_COOLER = key("water_cooler");
    public static final TagKey<Block> PHOTOCOPIER = key("photocopier");
    /** A telephone on a desk, and the one in the middle of a meeting table. No stand-in. */
    public static final TagKey<Block> DESK_PHONE = key("desk_phone");
    public static final TagKey<Block> CONFERENCE_PHONE = key("conference_phone");
    /** Filing cabinets, side by side against a wall, one high or two; empty: the {@link #CABINET} pool. */
    public static final TagKey<Block> FILING_CABINET = key("filing_cabinet");
    /** What makes the coffee where an office has its worktop; empty: a brewing stand. */
    public static final TagKey<Block> COFFEE_MACHINE = key("coffee_machine");
    /** A washroom's cubicles: the wall between two, two blocks tall, and the door (a door block); empty: planks or
     *  quartz, and the building's own door. */
    public static final TagKey<Block> STALL_PANEL = key("stall_panel");
    public static final TagKey<Block> STALL_DOOR = key("stall_door");
    /** Hung on a washroom's wall. No stand-in. */
    public static final TagKey<Block> HAND_DRYER = key("hand_dryer");
    /** A packing box in a building to let ({@link FitVacant}): its whole-number states (how many, which way) are
     *  thrown. No stand-in: crates and barrels do. */
    public static final TagKey<Block> MOVING_BOX = key("moving_box");
    public static final TagKey<Block> CHECKOUT = key("checkout");
    public static final TagKey<Block> GOODS_SHELF = key("goods_shelf");
    public static final TagKey<Block> PEG_SHELF = key("peg_shelf");
    public static final TagKey<Block> CLOTHES_RAIL = key("clothes_rail");
    public static final TagKey<Block> CHILLER = key("chiller");
    /**
     * More of what is kept cold in a shop (8.2): an upright freezer (empty: a chiller), a chest freezer one block high, under
     * a window or in a row on the floor, and a butcher's, fishmonger's or deli's counter with its goods behind glass (a
     * {@code goods} property of {@code meat}, {@code fish} or {@code dairy} is set to the trade).
     */
    public static final TagKey<Block> FREEZER_CABINET = key("freezer_cabinet");
    public static final TagKey<Block> FREEZER_CHEST = key("freezer_chest");
    public static final TagKey<Block> SERVE_OVER = key("serve_over");
    /** What stands in a warehouse: an empty pallet, and one with its load, a block high. */
    public static final TagKey<Block> PALLET = key("pallet");
    public static final TagKey<Block> PALLET_LOAD = key("pallet_load");
    /** A factory's control room: the desk its people sit at, and the switch cabinets, two blocks high. */
    public static final TagKey<Block> CONTROL_DESK = key("control_desk");
    public static final TagKey<Block> CONTROL_CABINET = key("control_cabinet");
    /** A factory's belt, its way the block's facing and its top a full block high; and a machine two blocks high beside it. */
    public static final TagKey<Block> CONVEYOR = key("conveyor");
    public static final TagKey<Block> MACHINE = key("factory_machine");

    /**
     * The decoration pools — placement classes, not furniture roles. {@code FLOOR_DECOR}
     * stands on the ground, {@code SURFACE_DECOR} belongs on a tabletop (the placer puts a table
     * underneath), {@code WALL_DECOR} mounts on a wall. Modded table lamps are generated into
     * {@code surface}, which is the whole reason the split exists: Refurbished lamps are y 0–14
     * with no facing — table lamps — and read wrong standing on the floor.
     */
    public static final TagKey<Block> FLOOR_DECOR = decorKey("floor");
    /** Interior lighting hung below ceilings — ceilings are the next floor's floor, so light
     *  blocks can't be set INTO them; these hang in the air cell beneath. */
    public static final TagKey<Block> HANGING_LIGHT = decorKey("hanging_light");
    public static final TagKey<Block> SURFACE_DECOR = decorKey("surface");
    public static final TagKey<Block> WALL_DECOR = decorKey("wall");
    /** The carpets a rug is cut from — vanilla seeds plus every furniture set's own carpet. */
    public static final TagKey<Block> RUG_DECOR = decorKey("rug");
    /** What sits on an office desk that has no computer — paper stacks, books, a mug. */
    public static final TagKey<Block> DESK_DECOR = decorKey("desk");
    /** (8.2) What of {@link #DESK_DECOR} never stands on a desk at work: candles (the owner: "candles out of office
     *  pool i think"). Nothing is picked from it. */
    public static final TagKey<Block> NOT_AT_WORK = decorKey("not_at_work");
    /**
     * The grim pools — skulls, cobwebs, bone piles, gravestones — drawn on APOCALYPSE alongside the
     * ordinary pools, by the same floor/surface/wall placement split. A gravestone is floor-only;
     * skulls and bone piles read on a floor or a table; webs hang on walls.
     */
    public static final TagKey<Block> GRIM_FLOOR = decorKey("grim_floor");
    public static final TagKey<Block> GRIM_SURFACE = decorKey("grim_surface");
    public static final TagKey<Block> GRIM_WALL = decorKey("grim_wall");
    /** 7.4: a curtain, hung inside a window at each end of its run of glass. Empty as shipped. */
    public static final TagKey<Block> CURTAIN = decorKey("curtain");
    /**
     * 7.6: the curtains of {@link #CURTAIN} that are drawn as a pelmet alone: hung in the top row of a window only.
     * Nothing is picked from it. Empty as shipped.
     */
    public static final TagKey<Block> PELMET = decorKey("pelmet");
    /** A home's pet (7.4): a cat, a dog's basket, a fish tank. Placed by Furniture.pet, rarely; empty as shipped. */
    public static final TagKey<Block> PET = decorKey("pet");
    /** 7.4: what hangs inside over a building's way out (an exit sign). Empty as shipped. */
    public static final TagKey<Block> EXIT_SIGN = decorKey("exit_sign");
    /** A dish stood on a dining table (Farmer's Delight's feasts and pies). Ships with no vanilla seed on
     *  purpose: an empty pool draws no odds, so a world without such a mod is built exactly as before. */
    public static final TagKey<Block> FEAST = decorKey("feast");
    /** What stands on the cooker: a cooking pot, a skillet. No vanilla seed, for the same reason. */
    public static final TagKey<Block> STOVE_TOP = decorKey("stove_top");

    /** Every pool this class declares, gathered once by reflection (the diagnostics sweep does the same). */
    private static final List<TagKey<Block>> ALL_POOLS = allPools();

    @SuppressWarnings("unchecked")
    private static List<TagKey<Block>> allPools() {
        List<TagKey<Block>> pools = new java.util.ArrayList<>();
        for (var field : FurnitureTags.class.getDeclaredFields())
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && field.getType() == TagKey.class)
                try {
                    pools.add((TagKey<Block>) field.get(null));
                } catch (IllegalAccessException ignored) {
                }
        return List.copyOf(pools);
    }

    /** Whether this block is anything CityWorld pools as furniture or decoration — not a wall. */
    public static boolean isPooled(net.minecraft.world.level.block.state.BlockState state) {
        for (TagKey<Block> pool : ALL_POOLS)
            if (state.is(pool))
                return true;
        return me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.isDeclared(Material.of(state.getBlock()));
    }

    private static TagKey<Block> key(String role) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("cityworld", "furniture/" + role));
    }

    private static TagKey<Block> decorKey(String pool) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("cityworld", "decor/" + pool));
    }

    /**
     * A random piece for this role, or {@code null} if no mod supplies one.
     *
     * <p>{@code null} is the ordinary case — most worlds have no furniture mod — so every caller falls
     * back to the vanilla-block furniture CityWorld has always built. Nothing here is required.
     */
    public static Material pick(TagKey<Block> role, Odds odds) {
        return pick(role, odds, 1, 1, 2);
    }

    /**
     * A random piece for this role that fits in {@code width} cells across, {@code depth} cells
     * back and {@code height} cells up — the room a caller actually has for it. The plain
     * {@link #pick(TagKey, Odds)} allows one cell across and back and two up, because every
     * existing placer checks exactly that (the cell and the one above it clear), and a Fantasy's
     * Furniture chair is two blocks tall; wider pieces (2×2 double beds, 2-wide desks and dressers,
     * 2×3 wardrobes) only come out when a caller says it has the space.
     */
    public static Material pick(TagKey<Block> role, Odds odds, int width, int depth, int height) {
        List<Material> pool = MaterialTags.resolve(role);
        if (pool.isEmpty())
            return null;
        List<Material> fitting = new java.util.ArrayList<>(pool.size());
        for (Material piece : pool)
            if (footprint(piece).fits(width, depth, height))
                fitting.add(piece);
        return fitting.isEmpty() ? null : fitting.get(odds.getRandomInt(fitting.size()));
    }

    /** (8.2) What a desk at work has on it: a piece of {@link #DESK_DECOR} that {@link #NOT_AT_WORK} does not name. */
    public static Material pickForWork(Odds odds) {
        List<Material> fitting = new java.util.ArrayList<>();
        for (Material piece : MaterialTags.resolve(DESK_DECOR))
            if (footprint(piece).fits(1, 1, 2) && !piece.getBlockState().is(NOT_AT_WORK))
                fitting.add(piece);
        return fitting.isEmpty() ? null : fitting.get(odds.getRandomInt(fitting.size()));
    }

    /**
     * A random piece for this role in the look of another piece it stands beside: an oak sink among oak units. The look
     * is what a block's name says besides the words for what it is ({@code oak_kitchen_sink} and
     * {@code oak_wall_unit}: oak). First the same mod's in the same look, then another mod's in that look, then the same
     * mod's in any, then any. One throw of the dice, as {@link #pick(TagKey, Odds, int, int, int)}.
     */
    public static Material pickLike(TagKey<Block> role, Odds odds, int width, int depth, int height, Material like) {
        if (like == null)
            return pick(role, odds, width, depth, height);
        var name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(like.getBlock());
        java.util.Set<String> look = look(name.getPath());
        List<Material> best = new java.util.ArrayList<>();
        int top = -1;
        for (Material piece : MaterialTags.resolve(role)) {
            if (!footprint(piece).fits(width, depth, height))
                continue;
            var other = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(piece.getBlock());
            boolean mod = other.getNamespace().equals(name.getNamespace()), same = look(other.getPath()).equals(look);
            int rank = same && mod ? 3 : same && !look.isEmpty() ? 2 : mod ? 1 : 0;
            if (rank > top) {
                top = rank;
                best.clear();
            }
            if (rank == top)
                best.add(piece);
        }
        return best.isEmpty() ? null : best.get(odds.getRandomInt(best.size()));
    }

    // what a kitchen's or a bathroom's piece is called, which says nothing of its look
    private static final java.util.Set<String> PIECE_WORDS = java.util.Set.of("kitchen", "bathroom", "wall", "unit",
            "counter", "sink", "basin", "cabinet", "cabinetry", "cupboard", "drawer", "drawers", "double", "vertical",
            "storage", "bottom", "top", "upper", "lower", "raw", "stall", "panel", "door");

    private static java.util.Set<String> look(String path) {
        java.util.Set<String> words = new java.util.HashSet<>();
        for (String word : path.split("_"))
            if (!PIECE_WORDS.contains(word) && !word.isEmpty() && !Character.isDigit(word.charAt(0)))
                words.add(word);
        return words;
    }

    /** A random piece of EXACTLY this footprint — for a placer that has chosen a shape (a two-wide
     *  painting, a two-tall mirror) and does not want a one-cell piece falling through instead. */
    public static Material pickExactly(TagKey<Block> role, Odds odds, int width, int depth, int height) {
        List<Material> fitting = new java.util.ArrayList<>();
        for (Material piece : MaterialTags.resolve(role)) {
            var f = footprint(piece);
            if (f.width() == width && f.depth() == depth && f.height() == height)
                fitting.add(piece);
        }
        return fitting.isEmpty() ? null : fitting.get(odds.getRandomInt(fitting.size()));
    }

    /** Whether any mod supplies this role. */
    public static boolean has(TagKey<Block> role) {
        return !MaterialTags.resolve(role).isEmpty();
    }

    /** The cells a piece takes along its own axes (1×1×1 for anything undeclared). */
    public static me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.Footprint footprint(Material piece) {
        return me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.footprintFor(piece);
    }

    /**
     * Whether a run of this piece may be re-derived with {@link SupportBlocks#reconnect} after
     * placement. Declared per block, because it is only safe when the mod's own connection logic
     * reads the same {@code facing} we wrote: a Macaw's couch run reconnected into corner shapes
     * (its facing is offset 270 from ours), while Fantasy's sofas and shelves connect correctly.
     */
    public static boolean reconnects(Material piece) {
        return me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(piece).reconnect();
    }

    /**
     * The {@code facing} value to place this piece with so its occupant looks {@code look}.
     *
     * <p>Applies the block's own declared offset. With no declaration the offset is zero — the piece is
     * placed facing the way we want the occupant to look, which is right for some mods and visibly
     * wrong for others. Visibly wrong is the intended failure: a chair facing a wall gets reported and
     * fixed with one data-map line, whereas a subtle error would ship forever.
     */
    public static BlockFace facingFor(Material piece, BlockFace look) {
        int offset = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.facingOffsetFor(piece);
        BlockFace facing = look;
        for (int turned = 0; turned < (offset % 360 + 360) % 360; turned += 90)
            facing = clockwise(facing);
        return facing;
    }

    private static BlockFace clockwise(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> face;
        };
    }
}
