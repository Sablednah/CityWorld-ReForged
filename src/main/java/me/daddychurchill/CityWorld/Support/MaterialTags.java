package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Resolves block tags into CityWorld {@link Material} palettes.
 *
 * <p><b>Why tags at all.</b> The palettes used to be runs of hand-written {@code Material} constants,
 * which meant every block Mojang shipped after 1.14 was invisible to the generator until someone
 * edited Java and cut a release — CityWorld was still building houses out of the six 1.14 wood types
 * long after there were twelve. A tag is a *name for a set*, resolved from data at world time, so
 * {@code #minecraft:planks} means "whatever counts as planks in this game" whether that is 1.21.11,
 * 26.2, or 1.21.11-plus-a-mod-pack. New vanilla blocks arrive for free; modded ones arrive because
 * mods tag their blocks by convention.
 *
 * <p><b>Determinism is the trap here.</b> Tag contents come from datapack load and their iteration
 * order is not guaranteed stable between loads, versions or packs — but every material choice in
 * CityWorld is made by indexing a list with a seeded {@link Odds}. An unstable order would mean the
 * same seed grew a different city each time the world was loaded, which is precisely the bug this
 * generator exists to not have. So every resolved pool is <b>sorted by registry id</b> before it is
 * ever indexed. Two worlds with the same seed and the same loaded tags always agree.
 *
 * <p><b>Resolution timing.</b> Tags bind to {@link BuiltInRegistries} during the datapack reload that
 * precedes world load, and the per-world {@code CityWorldGenerator} is built lazily on first chunk
 * generation — so by the time anything here runs, tags are bound. The pools are resolved once and
 * cached for the life of the world context, which does mean a {@code /reload} does not retune a
 * running world's palettes. That matches how the rest of the per-world settings behave.
 */
public final class MaterialTags {

    private MaterialTags() {
    }

    /** CityWorld's own palette tags — the indirection modpack compatibility packs hook into. */
    public static final TagKey<Block> BUILD_PLANKS = key("cityworld:build/planks");
    public static final TagKey<Block> BUILD_WOOL = key("cityworld:build/wool");
    public static final TagKey<Block> BUILD_TERRACOTTA = key("cityworld:build/terracotta");
    public static final TagKey<Block> BUILD_GLAZED_TERRACOTTA = key("cityworld:build/glazed_terracotta");
    /** The glazed tiles whose four-tile picture starts a quarter turn on from the others' (see TilePattern). */
    public static final TagKey<Block> BUILD_GLAZED_TURNED = key("cityworld:build/glazed_turned");
    public static final TagKey<Block> BUILD_CONCRETE = key("cityworld:build/concrete");
    public static final TagKey<Block> BUILD_CONCRETE_POWDER = key("cityworld:build/concrete_powder");

    /** What industrial tanks and silos hold: concrete powders, water, lava — and whatever fluids a
     *  mod tags in (see PALETTES.md; Mekanism ids to be added once verified against its jar). */
    public static final TagKey<Block> BUILD_CHEMICALS = key("cityworld:build/chemicals");
    /** 8.2: of those, a pack's coloured liquids and nothing else, for what is to be a liquid. Empty as shipped. */
    public static final TagKey<Block> BUILD_CHEMICAL_FLUIDS = key("cityworld:build/chemical_fluids");
    public static final TagKey<Block> BUILD_STAINED_GLASS = key("cityworld:build/stained_glass");
    public static final TagKey<Block> BUILD_MODERN_STONES = key("cityworld:build/modern_stones");
    /** A paved square's stones (Plats/PlazaLot): two picks per site, the paving and its lines. */
    public static final TagKey<Block> BUILD_PLAZA = key("cityworld:build/plaza");
    /** A railway viaduct's brick on CityWorld's own land (its stairs, wall and slab are found by name), the plate
     *  of its girder spans, and the paving of the footway along its arches (worldgen/CountryRailDrawing). */
    public static final TagKey<Block> RAIL_VIADUCT_BRICK = key("cityworld:rail/viaduct_brick");
    public static final TagKey<Block> RAIL_VIADUCT_GIRDER = key("cityworld:rail/viaduct_girder");
    public static final TagKey<Block> RAIL_ARCH_FOOTWAY = key("cityworld:rail/arch_footway");
    /** What the rails lie on (8.2), on a railway of CityWorld's own land and in the subway: gravel while empty. */
    public static final TagKey<Block> RAIL_BED = key("cityworld:rail/bed");
    /** The roller shutter of a unit in a railway arch (worldgen/ArchUnits). */
    public static final TagKey<Block> RAIL_ARCH_SHUTTER = key("cityworld:rail/arch_shutter");
    /** The machines of a machine shop in a railway arch of an industrial district (worldgen/ArchUnits). */
    public static final TagKey<Block> RAIL_ARCH_MACHINE = key("cityworld:rail/arch_machine");
    /** The fence along a railway on CityWorld's own land through an industrial district (worldgen/CountryRailDrawing). */
    public static final TagKey<Block> RAIL_INDUSTRIAL_FENCE = key("cityworld:rail/industrial_fence");
    /** A panel in that fence now and then (a pack's graffiti, a hoarding): empty unless a pack fills it. */
    public static final TagKey<Block> RAIL_INDUSTRIAL_PANEL = key("cityworld:rail/industrial_panel");
    /** The End's own building blocks, blended into the build pools of a CityWorld End; see {@code MaterialProvider}. */
    public static final TagKey<Block> BUILD_END_STONES = key("cityworld:build/end_stones");

    /**
     * What a farm field can be planted with, and what a flower bed can draw from.
     *
     * <p>The crop pool is the seam Farmer's Delight and friends were always going to need: farm fields
     * used to be a fixed {@code CropType} enum feeding a switch, so a mod's crops could never appear
     * however well it tagged them. Vanilla has no "is a crop" tag to borrow — {@code #minecraft:crops}
     * does not exist — so this is ours.
     *
     * <p>Ships with the four vanilla crops plus Farmer's Delight, Biomes O' Plenty and Pam's ids marked
     * {@code "required": false}, which cost nothing on an install (or a Minecraft version) without that mod.
     * Farmer's Delight's rice is not here: it grows in water, and has {@link #FARM_PADDY}.
     */
    public static final TagKey<Block> FARM_CROPS = key("cityworld:farm/crops");
    public static final TagKey<Block> FARM_FLOWERS = key("cityworld:farm/flowers");
    public static final TagKey<Block> FARM_TALL_FLOWERS = key("cityworld:farm/tall_flowers");

    /**
     * The farm pools a mod fills and vanilla cannot — all five ship with optional entries only (Farmer's
     * Delight's), so each is EMPTY without such a mod, and every caller checks for that before it draws any
     * odds: a world without the mod is built block for block as it was.
     *
     * <p>{@code soil}: tilled soil a field may be plowed in instead of farmland (rich soil farmland).
     * {@code compost}: what is heaped beside a farm's composter. {@code produce}: crates and sacks of
     * harvest, in barns, beside the composter, on a greengrocer's display. {@code bales}: what a haystack
     * field and a barn loft may be stacked with instead of hay. {@code paddy}: crops that stand IN water
     * on mud (rice) — a field of them is flooded, see {@code FarmLot.paddyField}.
     */
    public static final TagKey<Block> FARM_SOIL = key("cityworld:farm/soil");
    public static final TagKey<Block> FARM_COMPOST = key("cityworld:farm/compost");
    public static final TagKey<Block> FARM_PRODUCE = key("cityworld:farm/produce");
    public static final TagKey<Block> FARM_BALES = key("cityworld:farm/bales");
    public static final TagKey<Block> FARM_PADDY = key("cityworld:farm/paddy");

    /** Pools that are empty unless a mod fills them — said once at INFO, like a furniture role, not WARNed
     *  about like a build palette that has lost its contents. */
    private static final java.util.Set<String> OPTIONAL_POOLS = java.util.Set.of("farm/soil", "farm/compost",
            "farm/produce", "farm/bales", "farm/paddy", "decor/feast", "decor/stove_top", "fittings/park_bench",
            "fittings/zoo_fence", "fittings/airship_screen", "light/airship");

    /**
     * Fittings — the joinery a build is finished with: doors, trapdoors, windows, fences, roofs.
     *
     * <p>These exist for Macaw's (doors, trapdoors, windows, fences, roofs — and its Biomes O' Plenty
     * add-on, which pours BoP woods into the same family tags), but each is a plain block tag, so any
     * mod or datapack joins the same way. Every pool ships seeded with vanilla where vanilla has the
     * thing (wooden doors, wooden trapdoors, wooden fences); the ones vanilla cannot fill — sloped
     * roof blocks, framed windows — ship EMPTY, and every caller falls back to what it always built
     * (full-block or stair roofs, plain glass). An empty fittings pool is therefore not a fault and
     * is logged at INFO like the furniture roles, not WARN like a build palette.
     *
     * <p>The four door pools are by <em>use</em>, not by look: a house or office front door, an
     * interior door between rooms, a shop front (glass, sliding), and the metal doors of factories,
     * warehouses and bunkers. Macaw's ships a family tag per style (cottage, barn, modern, metal…) and
     * the pools reference those tags, so a Macaw's update that adds a wood joins by itself.
     */
    public static final TagKey<Block> FITTINGS_DOOR = key("cityworld:fittings/door");
    public static final TagKey<Block> FITTINGS_INTERIOR_DOOR = key("cityworld:fittings/interior_door");
    public static final TagKey<Block> FITTINGS_STORE_DOOR = key("cityworld:fittings/store_door");
    public static final TagKey<Block> FITTINGS_INDUSTRIAL_DOOR = key("cityworld:fittings/industrial_door");
    public static final TagKey<Block> FITTINGS_TRAPDOOR = key("cityworld:fittings/trapdoor");
    /** Framed window blocks that stand in for the glass of a house or an office wall (thin, centred,
     *  oriented along the wall by {@code Material.withFaces}). Ships empty: vanilla glass is the fallback. */
    public static final TagKey<Block> FITTINGS_WINDOW = key("cityworld:fittings/window");
    /**
     * 8.2: the bars of a police cell and the door in them ({@link CellFront}). Bars with a horizontal {@code facing} stand
     * along that side of their block, in line with the leaf of the door. Empty as shipped: iron bars and an iron door.
     */
    public static final TagKey<Block> FITTINGS_CELL_BARS = key("cityworld:fittings/cell_bars");
    public static final TagKey<Block> FITTINGS_CELL_DOOR = key("cityworld:fittings/cell_door");
    /**
     * 8.2: a warehouse's racking ({@link DepotFitter}): the upright, a column of them every few cells, and the beam between two,
     * whose top is a shelf. Empty as shipped: iron bars and copper slabs.
     */
    public static final TagKey<Block> FITTINGS_RACK_UPRIGHT = key("cityworld:fittings/rack_upright");
    public static final TagKey<Block> FITTINGS_RACK_BEAM = key("cityworld:fittings/rack_beam");
    /** 8.2: what a bathroom's windows are exchanged for ({@link FrostedGlass}). Empty as shipped: white stained glass. */
    public static final TagKey<Block> FITTINGS_FROSTED_GLASS = key("cityworld:fittings/frosted_glass");
    public static final TagKey<Block> FITTINGS_FROSTED_GLASS_PANE = key("cityworld:fittings/frosted_glass_pane");
    /**
     * Fences, split three ways by where they stand — the owner's call after one look at barbed wire round
     * a park and a stockade round a paddock: {@code fence} is the garden fence of a house railing or a park
     * edge (picket, hedge), {@code farm_fence} the paddock and barn-pen fence (horse, stockade),
     * {@code site_fence} the tall one round a construction site or a factory yard (iron bars, barbed wire).
     * A park or a farm picks ONE fence for the whole platmap (the macro odds), not one per chunk — a
     * four-chunk park had a different fence on each side.
     */
    public static final TagKey<Block> FITTINGS_FENCE = key("cityworld:fittings/fence");
    public static final TagKey<Block> FITTINGS_FARM_FENCE = key("cityworld:fittings/farm_fence");
    public static final TagKey<Block> FITTINGS_SITE_FENCE = key("cityworld:fittings/site_fence");
    /** Barbed wire, kept apart from the site fence so it can be made rare: a tag pool picks evenly, and
     *  the wired family (26 blocks with the BoP add-on) drowned six of everything else. */
    public static final TagKey<Block> FITTINGS_SITE_WIRE = key("cityworld:fittings/site_wire");
    /** The balcony rail of the rare building whose "glass" is bars: iron bars + Macaw's metal fences. */
    public static final TagKey<Block> FITTINGS_RAILING = key("cityworld:fittings/railing");
    /** One-block stair treads for a house's staircase (Macaw's compact and terrace stairs: a full riser per
     *  block, nothing needed underneath). The matching railing, platform and balcony are found by name from
     *  the tread ({@code oak_compact_stairs} → {@code oak_railing}, {@code oak_platform}, {@code oak_balcony}).
     *  Ships empty: the vanilla stair run with its under-steps is the fallback. */
    public static final TagKey<Block> FITTINGS_STAIRS = key("cityworld:fittings/stairs");
    /** (8.2) A building's stairwell, where a pack wants it different from a house's staircase; empty: fittings/stairs. */
    public static final TagKey<Block> FITTINGS_STAIRWELL = key("cityworld:fittings/stairwell");
    /** (8.2) The block under a station's stop rail, and a terminus's, for a pack whose trains stop by it
     *  ({@code Railway.stopBlock}); a stop marker named here marks the stops without Improvement Minecarts. */
    public static final TagKey<Block> FITTINGS_RAIL_STOP_MARKER = key("cityworld:fittings/rail_stop_marker");
    public static final TagKey<Block> FITTINGS_RAIL_TERMINUS_MARKER = key("cityworld:fittings/rail_terminus_marker");
    /** The gate in a paddock, pen or zoo fence — vanilla fence gates + Macaw's single-block gates (its
     *  two-tall double gates are left out). Picked with the same odds as the fence, so the pair agrees. */
    public static final TagKey<Block> FITTINGS_GATE = key("cityworld:fittings/gate");
    /** A garage door for a factory or warehouse bay: one block id, a column of {@code part=middle} under a
     *  {@code part=top}, three columns wide. Ships empty: the metal door is the fallback. */
    public static final TagKey<Block> FITTINGS_GARAGE_DOOR = key("cityworld:fittings/garage_door");
    /** Stair-shaped sloped roof blocks (Macaw's {@code *_roof}); the house roof pass matches one to the
     *  roof material by name, else picks at random, else uses the vanilla stairs of that material. */
    public static final TagKey<Block> FITTINGS_ROOF = key("cityworld:fittings/roof");
    /** Roof kits (7.4): a mod's slope that is not stair-shaped, with its own corner and ridge pieces found by tag,
     *  {@code #cityworld:roof_kit/<slope's namespace>/<its path>/outer|inner|ridge}. Drawn for a share of the
     *  pitched house roofs ({@code cities.lots.roofKits}); empty as shipped. */
    public static final TagKey<Block> FITTINGS_ROOF_KIT = key("cityworld:fittings/roof_kit");
    /** Cars made of blocks (7.4): a piece the furniture map lays out (Yuushya's cars are a front and a back half,
     *  each three cells high), parked in a car park's bays in place of CityWorld's own two-by-four block car.
     *  Drawn facing into the bay, nose toward the car park's edge. Empty as shipped. */
    public static final TagKey<Block> FITTINGS_BLOCK_CAR = key("cityworld:fittings/block_car");
    /** Wrecked cars made of blocks (7.6): what a RUINED car park's bays take in place of CityWorld's own rusted
     *  block wreck, laid out and parked as a {@link #FITTINGS_BLOCK_CAR} is (Doomsday Decoration's discarded cars).
     *  Empty as shipped. */
    public static final TagKey<Block> FITTINGS_BLOCK_CAR_WRECK = key("cityworld:fittings/block_car_wreck");
    /** Utility poles (7.4): a pole block stood on the kerb of the lower-built districts' streets, its top and the
     *  wire strung along the street from {@code #cityworld:utility_pole/<ns>/<pole>/top|wire}. Empty as shipped. */
    public static final TagKey<Block> FITTINGS_UTILITY_POLE = key("cityworld:fittings/utility_pole");
    /** Traffic lights (7.4): a signal head hung beside its post from {@code #cityworld:traffic_light/<ns>/<head>/post}
     *  on the corners of a built-up district's junctions. Empty as shipped. */
    public static final TagKey<Block> FITTINGS_TRAFFIC_LIGHT = key("cityworld:fittings/traffic_light");
    /** Cash machines, set against an inside wall on the ground floor of a city hall or courthouse, screen to the
     *  room, at the odds {@code shops.oddsOfAtmInCivic} (Modernlife's ATM ships in it, optional). Empty = none. */
    /** A paved walkway (parks and gardens): Macaw's Paths' pavings; empty without it, the grass path otherwise. */
    public static final TagKey<Block> FITTINGS_PATH = key("cityworld:fittings/path");
    /** A house's garden (8.2, Support/Gardens). The picket fence: a fence block, whose gate is the block named
     *  as it with {@code _gate} after it. Empty as shipped: its share of the gardens has a plain wooden fence
     *  ({@link #FITTINGS_FENCE}'s fences). */
    public static final TagKey<Block> FITTINGS_GARDEN_FENCE = key("cityworld:fittings/garden_fence");
    /** A garden's hedge: leaves, set so that they never decay. */
    public static final TagKey<Block> FITTINGS_HEDGE = key("cityworld:fittings/hedge");
    /** The mailbox beside a house's gate, standing on a block of the garden's wall, its front to the street.
     *  Empty as shipped: no mailbox. */
    public static final TagKey<Block> FITTINGS_HOUSE_MAILBOX = key("cityworld:fittings/house_mailbox");
    /** A garden's path, and where the block has stairs of its name its low front wall and the step at the gate. */
    public static final TagKey<Block> FITTINGS_GARDEN_PATH = key("cityworld:fittings/garden_path");
    /** The flowers of a back yard's beds and borders. */
    public static final TagKey<Block> FITTINGS_GARDEN_FLOWER = key("cityworld:fittings/garden_flower");
    /** What stands in a back yard: a potted plant, a bird bath, a compost bin. One block each, on the ground. */
    public static final TagKey<Block> FITTINGS_GARDEN_DECOR = key("cityworld:fittings/garden_decor");
    /** A park's seats (7.4): a stairs-like block (facing, half, shape) stood where the park's wooden stairs are. */
    public static final TagKey<Block> FITTINGS_PARK_BENCH = key("cityworld:fittings/park_bench");
    /** A screen down each flank of an airship (7.4): a block with a facing, a rectangle fourteen long and four high. */
    public static final TagKey<Block> FITTINGS_AIRSHIP_SCREEN = key("cityworld:fittings/airship_screen");
    /** A strip of light along each side of an airship's belly (7.4). */
    public static final TagKey<Block> LIGHT_AIRSHIP = key("cityworld:light/airship");
    /** The fence round a zoo's pens (7.4), in place of each habitat's own: a fence, bars or a wall, which joins. */
    public static final TagKey<Block> FITTINGS_ZOO_FENCE = key("cityworld:fittings/zoo_fence");
    /** A country track (farm dividers, the farmyard, campground trails): Macaw's Paths' gravel/dirt path blocks. */
    public static final TagKey<Block> FITTINGS_TRACK = key("cityworld:fittings/track");
    /** A road mod's surface (Macaw's Roads' asphalt): the kit the streets are dressed from, see {@code Support/RoadKit}. */
    public static final TagKey<Block> FITTINGS_ROAD = key("cityworld:fittings/road");
    /** A skybridge's deck between two towers (Macaw's iron, glass and stone bridges; the mod sets its rails by connection state). */
    public static final TagKey<Block> FITTINGS_SKYBRIDGE = key("cityworld:fittings/skybridge");
    /** A rope bridge across a ravine in the wild (Macaw's rope bridges, one per wood). */
    public static final TagKey<Block> FITTINGS_ROPE_BRIDGE = key("cityworld:fittings/rope_bridge");
    public static final TagKey<Block> FITTINGS_ATM = key("cityworld:fittings/atm");
    /** Subway track (Support/Railway): plain, powered, a ruin's, a dead end's buffer stop, a platform's stop.
     *  Railcraft Reborn supplies each; without it the subway lays vanilla rails, powered rails and iron buffers. */
    public static final TagKey<Block> FITTINGS_RAIL = key("cityworld:fittings/rail");
    public static final TagKey<Block> FITTINGS_RAIL_BOOSTER = key("cityworld:fittings/rail_booster");
    public static final TagKey<Block> FITTINGS_RAIL_RUINED = key("cityworld:fittings/rail_ruined");
    public static final TagKey<Block> FITTINGS_RAIL_BUFFER_STOP = key("cityworld:fittings/rail_buffer_stop");
    public static final TagKey<Block> FITTINGS_RAIL_STOP = key("cityworld:fittings/rail_stop");
    /** The subway's own track (8.2): read before the four pools above by the subway only, for a pack that lays
     *  another track in its tunnels than on its railways (a monorail under a maglev line). Each is the pool above
     *  while it is empty. */
    public static final TagKey<Block> FITTINGS_SUBWAY_RAIL = key("cityworld:fittings/subway_rail");
    /** The column of a subway hall's pillars above the platform (8.2): a wall as shipped; empty is a full block. */
    public static final TagKey<Block> FITTINGS_SUBWAY_PILLAR = key("cityworld:fittings/subway_pillar");
    public static final TagKey<Block> FITTINGS_SUBWAY_RAIL_BOOSTER = key("cityworld:fittings/subway_rail_booster");
    public static final TagKey<Block> FITTINGS_SUBWAY_RAIL_BUFFER_STOP = key("cityworld:fittings/subway_rail_buffer_stop");
    public static final TagKey<Block> FITTINGS_SUBWAY_RAIL_STOP = key("cityworld:fittings/subway_rail_stop");
    // the electric line (Railcraft Reborn's electric track, and the battery each station keeps charged)
    public static final TagKey<Block> FITTINGS_RAIL_ELECTRIC = key("cityworld:fittings/rail_electric");
    public static final TagKey<Block> FITTINGS_RAIL_ELECTRIC_BOOSTER = key("cityworld:fittings/rail_electric_booster");
    public static final TagKey<Block> FITTINGS_RAIL_ELECTRIC_BUFFER_STOP = key("cityworld:fittings/rail_electric_buffer_stop");
    public static final TagKey<Block> FITTINGS_RAIL_ELECTRIC_STOP = key("cityworld:fittings/rail_electric_stop");
    public static final TagKey<Block> FITTINGS_RAIL_BATTERY = key("cityworld:fittings/rail_battery");
    /** A Pokémon Center's healing machine ({@code cobblemon:healing_machine}); while empty no Center is planned. */
    public static final TagKey<Block> FITTINGS_HEALING_MACHINE = key("cityworld:fittings/healing_machine");
    /** A Pokémon storage PC ({@code cobblemon:pc}, two high through its furniture layout): Centers, the Poké Mart counter. */
    public static final TagKey<Block> FITTINGS_PC = key("cityworld:fittings/pc");
    /** A pasture block ({@code cobblemon:pasture}, two high) at the back of a Center. */
    public static final TagKey<Block> FITTINGS_PASTURE = key("cityworld:fittings/pasture");
    /** What an ATM stands on (its model is a counter-top height); shipped with vanilla stone, smooth stone if emptied. */
    public static final TagKey<Block> FITTINGS_ATM_BASE = key("cityworld:fittings/atm_base");
    /** Ceiling-hung signs a shop may use instead of the oak hanging sign (Farmer's Delight's canvas signs,
     *  one per dye). The sign on the wall outside is the same block's wall form, found by name
     *  ({@code red_hanging_canvas_sign} → {@code red_wall_hanging_canvas_sign}). Ships empty. */
    public static final TagKey<Block> FITTINGS_SHOP_SIGN = key("cityworld:fittings/shop_sign");
    /** Every sign CityWorld writes (street names, plaques, station boards): a standing sign, its wall form by name. */
    public static final TagKey<Block> FITTINGS_SIGN = key("cityworld:fittings/sign");
    /** Every hanging sign CityWorld writes (shops, mine mouths, the vault): its wall form by name. */
    public static final TagKey<Block> FITTINGS_HANGING_SIGN = key("cityworld:fittings/hanging_sign");

    /** Stackable street-lamp posts: one block id placed four high, the mod deriving base/middle/top
     *  from the stack ({@code RoadLot.generateLightPost}). Ships empty: the fence-and-glowstone post is
     *  the fallback. */
    public static final TagKey<Block> LIGHT_STREET_LAMP = key("cityworld:light/street_lamp");
    /** Two-tall tiki torches round a campfire (stacked, the mod deriving bottom/top). Ships empty. */
    public static final TagKey<Block> LIGHT_TIKI = key("cityworld:light/tiki");
    /** One-block garden lights on the gate posts of a park entrance. Ships empty. */
    public static final TagKey<Block> LIGHT_GARDEN = key("cityworld:light/garden");
    /**
     * A warning light (7.4): the lamp on a construction crane's head (a torch without one) and at the tip of a
     * roof's tallest mast (an end rod without one). Ships empty.
     */
    public static final TagKey<Block> LIGHT_WARNING = key("cityworld:light/warning");
    /**
     * (8.2) A fluorescent strip light, and a broken one that flickers: along a subway's walls where the end rods
     * were, and on the ceilings of offices, shops and works (settings {@code treasures.interiors.lights}). Empty as
     * shipped. A block with {@code face} and a horizontal {@code facing}, as a lever has them, is mounted on the
     * wall or the ceiling it is beside, running along the line.
     */
    public static final TagKey<Block> LIGHT_STRIP = key("cityworld:light/strip");
    public static final TagKey<Block> LIGHT_STRIP_BROKEN = key("cityworld:light/strip_broken");

    /**
     * A strip light's state mounted on {@code face} ({@code facing}: on a wall the way it looks out from it, on a
     * ceiling or floor the way it runs). A block with neither property is set along {@code facing} if it has one.
     */
    public static net.minecraft.world.level.block.state.BlockState mounted(Material strip,
            net.minecraft.world.level.block.state.properties.AttachFace face, net.minecraft.core.Direction facing) {
        net.minecraft.world.level.block.state.BlockState state = strip.getBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE))
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE, face);
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
        else if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING))
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, facing);
        else if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS))
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS, facing.getAxis());
        return state;
    }
    /**
     * What hangs from a crane (7.4): one pick for each crane. A quay's derrick hangs a lantern without one; a
     * construction crane hangs nothing. Ships empty.
     */
    public static final TagKey<Block> FITTINGS_CRANE_HOOK = key("cityworld:fittings/crane_hook");
    /** The line a crane's hook hangs by (7.4): an iron chain unless filled (a derrick's fence with no hook pool). */
    public static final TagKey<Block> FITTINGS_CRANE_LINE = key("cityworld:fittings/crane_line");

    /** A block tag key from a namespaced id, e.g. {@code "minecraft:planks"} or {@code "c:stones"}. */
    public static TagKey<Block> key(String id) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.parse(id));
    }

    /**
     * The blocks in {@code tag}, as materials, <b>sorted by registry id</b> so the order is stable
     * across loads (see the class note on determinism).
     *
     * <p>An unbound or empty tag yields an empty list rather than throwing: a palette that loses its
     * contents should fall back to whatever the call site defaults to, not stop the world generating.
     * That tolerance is also what lets one palette definition serve several Minecraft versions — a
     * block that does not exist yet simply isn't in the tag.
     */
    public static List<Material> resolve(TagKey<Block> tag) {
        if (tag == null)
            return List.of();
        // a world with a look of its own (settings world.look, 7.4) reads that look's copy of any pool first:
        // #cityworld:look/<look>/<the pool's path> — fences, doors, street lamps, furniture, crops, the lot
        String look = LOOK.get();
        boolean shared = tag.location().getNamespace().equals("cityworld") && !tag.location().getPath().startsWith("look/")
                && !tag.location().getPath().startsWith("district/");
        // ...and, while a chunk is being drawn, the copy for the district it stands in (7.4): the look's own
        // (#cityworld:look/<look>/district/<district>/<pool>), then any world's
        // (#cityworld:district/<district>/<pool>). Steel desks in the sprawl and glass ones in the towers.
        String district = shared ? Palettes.drawingDistrict() : null;
        if (district != null) {
            if (look != null) {
                List<Material> own = CACHE.computeIfAbsent(
                        key("cityworld:look/" + look + "/district/" + district + "/" + tag.location().getPath()),
                        MaterialTags::load);
                if (!own.isEmpty())
                    return own;
            }
            List<Material> own = CACHE.computeIfAbsent(key("cityworld:district/" + district + "/" + tag.location().getPath()),
                    MaterialTags::load);
            if (!own.isEmpty())
                return own;
        }
        if (look != null && shared) {
            List<Material> own = CACHE.computeIfAbsent(key("cityworld:look/" + look + "/" + tag.location().getPath()),
                    MaterialTags::load);
            if (!own.isEmpty())
                return own;
        }
        return CACHE.computeIfAbsent(tag, MaterialTags::load);
    }

    /**
     * The look of the world this thread is planning or drawing for, or null. Pools are asked for from all over the
     * drawing code with no generator in hand, so the world's look rides on the thread: set where a platmap is
     * planned and where a chunk is drawn ({@link #enterLook}), and put back after.
     */
    private static final ThreadLocal<String> LOOK = new ThreadLocal<>();

    /** The look of the world this thread is planning or drawing for, or null. */
    public static String currentLook() {
        return LOOK.get();
    }

    /** Sets this thread's look for the work that follows and answers the one it had, for {@link #exitLook}. */
    public static String enterLook(me.daddychurchill.CityWorld.CityWorldGenerator generator) {
        String before = LOOK.get();
        String look = generator == null ? null : Palettes.lookOf(generator);
        if (look == null)
            LOOK.remove();
        else
            LOOK.set(look);
        return before;
    }

    public static void exitLook(String before) {
        if (before == null)
            LOOK.remove();
        else
            LOOK.set(before);
    }

    /**
     * One block from {@code tag}, chosen by {@code odds}, or {@code fallback} when nothing supplies
     * the tag. The way every fittings pool is consumed: a caller that always built a birch door keeps
     * building one until a datapack or a mod says otherwise, and the choice is as deterministic as
     * the pool order (sorted by id) and the caller's {@link Odds}.
     */
    public static Material pick(TagKey<Block> tag, Odds odds, Material fallback) {
        List<Material> pool = resolve(tag);
        return pool.isEmpty() ? fallback : pool.get(odds.getRandomInt(pool.size()));
    }

    /**
     * The tall fence round a construction site or a factory yard: the panelled metal fence six picks in
     * twenty where a mod has one (the owner's favourite on a construction site, 2026-09-19 evening), iron
     * bars five, the rest of the site fence pool (mesh, bastion, fortress…) five, barbed wire four — after
     * "wired fences are too common". One draw plus one pool draw, so the odds stream moves the same way.
     */
    public static Material pickSiteFence(Odds odds) {
        int roll = odds.getRandomInt(20);
        if (roll < 6) {
            Material panelled = named(FITTINGS_SITE_FENCE, "panelled_metal_fence");
            return panelled != null ? panelled : pick(FITTINGS_SITE_FENCE, odds, Material.IRON_BARS);
        }
        if (roll < 11)
            return Material.IRON_BARS;
        if (roll < 16)
            return pick(FITTINGS_SITE_FENCE, odds, Material.IRON_BARS);
        return pick(FITTINGS_SITE_WIRE, odds, Material.IRON_BARS);
    }

    /**
     * The pool entry whose registry path is {@code path} (any namespace), or {@code null} — how a
     * roof block is matched to the wall it caps ({@code oak_planks} → {@code mcwroofs:oak_planks_roof}).
     */
    public static Material named(TagKey<Block> tag, String path) {
        for (Material material : resolve(tag))
            if (BuiltInRegistries.BLOCK.getKey(material.getBlock()).getPath().equals(path))
                return material;
        return null;
    }

    /**
     * The wall-hung form of a ceiling-hung sign, found by name in the same namespace
     * ({@code red_hanging_canvas_sign} → {@code red_wall_hanging_canvas_sign}, as vanilla's
     * {@code oak_hanging_sign} → {@code oak_wall_hanging_sign}), or null when there is none.
     */
    public static Material wallHangingSign(Material hanging) {
        var id = BuiltInRegistries.BLOCK.getKey(hanging.getBlock()); // var: the id class is named differently per line
        String path = id.getPath();
        int at = path.lastIndexOf("hanging_");
        if (at < 0)
            return null;
        Material wall = Material.of(id.getNamespace() + ":" + path.substring(0, at) + "wall_" + path.substring(at));
        return wall == Material.AIR ? null : wall;
    }

    /**
     * The sign to write in place of {@code sign} (7.4): when {@code fittings/sign} (standing and wall signs) or
     * {@code fittings/hanging_sign} (hanging signs) holds anything, one of its blocks picked by position, in the same
     * form as {@code sign} — a wall sign's {@code wall_} form is found by name. A sign already in the pool, a pool
     * with nothing, or a pool block with no wall form leaves {@code sign} as it is. No random draw: a lot's dice
     * do not move.
     */
    public static Material signFor(Material sign, int x, int y, int z) {
        Block block = sign.getBlock();
        boolean hanging = block instanceof net.minecraft.world.level.block.CeilingHangingSignBlock
                || block instanceof net.minecraft.world.level.block.WallHangingSignBlock;
        boolean wall = block instanceof net.minecraft.world.level.block.WallSignBlock
                || block instanceof net.minecraft.world.level.block.WallHangingSignBlock;
        if (!(block instanceof net.minecraft.world.level.block.SignBlock))
            return sign;
        List<Material> pool = resolve(hanging ? FITTINGS_HANGING_SIGN : FITTINGS_SIGN);
        if (pool.isEmpty())
            return sign;
        for (Material m : pool)
            if (m == sign || (wall && (hanging ? wallHangingSign(m) : wallSign(m)) == sign))
                return sign;
        int h = (x * 73428767) ^ (y * 912931) ^ (z * 1283713);
        Material pick = pool.get(Math.floorMod(h ^ (h >>> 13), pool.size()));
        if (!wall)
            return pick;
        Material onWall = hanging ? wallHangingSign(pick) : wallSign(pick);
        return onWall == null ? sign : onWall;
    }

    /** A standing sign's wall form by name ({@code x_sign} → {@code x_wall_sign}), or null. */
    public static Material wallSign(Material standing) {
        var id = BuiltInRegistries.BLOCK.getKey(standing.getBlock());
        String path = id.getPath();
        if (!path.endsWith("sign"))
            return null;
        Material wall = Material.of(id.getNamespace() + ":" + path.substring(0, path.length() - 4) + "wall_sign");
        return wall == Material.AIR ? null : wall;
    }

    /** {@code base} followed by every block of {@code tag} whose id path passes {@code keep} (null = all). */
    public static Material[] withPool(Material[] base, TagKey<Block> tag, java.util.function.Predicate<String> keep) {
        List<Material> all = new ArrayList<>(List.of(base));
        for (Material material : resolve(tag))
            if (keep == null || keep.test(BuiltInRegistries.BLOCK.getKey(material.getBlock()).getPath()))
                all.add(material);
        return all.toArray(new Material[0]);
    }

    /**
     * The sibling of a pooled stair tread — {@code oak_compact_stairs} → {@code oak_railing} for
     * {@code "railing"}, or {@code oak_platform}, {@code oak_balcony} — found by name in the tread's namespace, or
     * null when the mod has none. How one pick from {@code fittings/stairs} brings its whole kit.
     */
    public static Material stairPart(Material tread, String kind) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(tread.getBlock());
        String path = id.getPath();
        int cut = path.indexOf("_compact_stairs") >= 0 ? path.indexOf("_compact_stairs")
                : path.indexOf("_terrace_stairs") >= 0 ? path.indexOf("_terrace_stairs") : path.lastIndexOf("_stairs");
        if (cut < 0)
            return null;
        Material part = Material.of(id.getNamespace() + ":" + path.substring(0, cut) + "_" + kind);
        return part == Material.AIR ? null : part;
    }

    /**
     * Resolved pools, one per tag. Tags bind once per datapack load and the block registry is fixed,
     * so a pool cannot change between {@link #invalidate()} calls — and it is asked for constantly:
     * every furniture {@code pick} on every chunk used to re-walk the registry, re-merge the runtime
     * sets and re-sort, then (on a world with no furniture mod, which is most of them) log a WARN
     * for the empty result. One client session produced 94,000 of those lines. Now each pool is
     * built once and an empty one is mentioned once.
     */
    private static final java.util.concurrent.ConcurrentHashMap<TagKey<Block>, List<Material>> CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Forget every resolved pool — called when tags are (re)bound, so a datapack change is honoured. */
    public static void invalidate() {
        CACHE.clear();
    }

    /** The pools whose blocks are whole opaque cubes: what walls, floors and roofs are made of. */
    private static final java.util.Set<String> WHOLE_CUBES = java.util.Set.of("build/planks", "build/wool",
            "build/concrete", "build/concrete_powder", "build/terracotta", "build/glazed_terracotta",
            "build/modern_stones", "build/end_stones", "build/plaza");

    /** Whether a pool (or a look's or a district's copy of it) is one of {@link #WHOLE_CUBES}. */
    private static boolean wholeCubes(String path) {
        int at = path.indexOf("build/");
        return at >= 0 && (at == 0 || path.charAt(at - 1) == '/') && WHOLE_CUBES.contains(path.substring(at));
    }

    /** A block that hides what is behind it and fills its cell: judged by its default state, in no world. */
    private static boolean wholeCube(Block block) {
        var state = block.defaultBlockState();
        try {
            return state.canOcclude() && state.isCollisionShapeFullBlock(
                    net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
        } catch (RuntimeException e) {
            return true; // (a mod's shape that wants a world: not judged)
        }
    }

    private static List<Material> load(TagKey<Block> tag) {
        List<Block> blocks = new ArrayList<>();
        for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(tag))
            blocks.add(holder.value());
        // furniture sets recognised at runtime (no tag file needed) join the same pool, once each
        for (Block block : FurnitureSets.extra(tag))
            if (!blocks.contains(block))
                blocks.add(block);

        // A wall is built of whole blocks (7.6). A mod may list in one of the game's own tags a block that is no
        // cube: Cluttered's fabric bolts and spools of thread are in #minecraft:wool, and CityWorld built towers of
        // them (owner, 2026-12-10). From the pools that walls, floors and roofs are drawn from, a block that is not
        // a whole opaque cube is left out, whatever mod it is from. (The server has no models: a cube whose mod
        // says it hides nothing behind it goes too, as Cluttered's fluorescent planks do.)
        if (wholeCubes(tag.location().getPath())) {
            List<Block> odd = new ArrayList<>();
            for (Block block : blocks)
                if (!wholeCube(block))
                    odd.add(block);
            if (!odd.isEmpty()) {
                blocks.removeAll(odd);
                CityWorldMod.LOGGER.info("CityWorld: #{} leaves out {} that are not whole opaque cubes: {}", tag.location(),
                        odd.size(), odd.stream().map(b -> BuiltInRegistries.BLOCK.getKey(b).toString()).sorted().toList());
            }
        }

        if (blocks.isEmpty()) {
            String path = tag.location().getPath();
            if (path.startsWith("palette/") || path.startsWith("look/") || path.startsWith("district/")
                    || path.startsWith("shop/") || path.startsWith("road_kit/") || path.startsWith("street_lamp/")
                    || path.startsWith("roof_kit/") || path.equals("fittings/roof_kit")
                    || path.equals("fittings/block_car") || path.equals("fittings/utility_pole")
                    || path.startsWith("utility_pole/") || path.equals("fittings/traffic_light")
                    || path.startsWith("traffic_light/")) {
                // per-part palettes, shop wares and a road's or lamp's own pieces ship empty (or hold only a mod's
                // blocks) and mean "keep what CityWorld picks": nothing to say
            } else if (path.startsWith("furniture/") || path.startsWith("fittings/") || path.startsWith("light/")
                    || OPTIONAL_POOLS.contains(path)) {
                // Expected on any world without a furniture mod: every furniture role is optional and
                // every caller falls back to the vanilla-block furniture it always built. Not a warning.
                CityWorldMod.LOGGER.info("CityWorld: no mod supplies #{} — the vanilla fallback will be used for it",
                        tag.location());
            } else {
                // A build or farm palette with nothing in it IS a fault worth a WARN: the tag file is
                // missing, or a required reference emptied the whole tag (see PORTING.md).
                CityWorldMod.LOGGER.warn("CityWorld: block tag #{} is empty or unbound; "
                        + "palettes using it will fall back to their defaults", tag.location());
            }
            return List.of();
        }

        // Sort by id, not by tag order — see the class note. Comparing the string form keeps
        // namespaced ids (a mod's blocks) grouped and ordered predictably alongside vanilla's.
        blocks.sort(Comparator.comparing(block -> BuiltInRegistries.BLOCK.getKey(block).toString()));

        List<Material> materials = new ArrayList<>(blocks.size());
        for (Block block : blocks)
            materials.add(Material.of(block));
        return weighted(materials);
    }

    /** No pool grows past this many entries for its weights' sake. */
    private static final int WEIGHTED_MOST = 65_536;

    /**
     * 7.6: a pool with each piece in it as many times as its {@code weight} in the furniture map asks. A tag has no
     * weights, and everything that draws from a pool takes one entry of the list at random or by position, so the
     * weights are put into the list itself: every draw honours them and none had to change. A pool where no piece
     * has a weight (every pool, until a datapack gives one) is returned as it is, so nothing about it moves.
     * Weights are told apart to a hundredth; 0 leaves the piece out of every pool.
     */
    private static List<Material> weighted(List<Material> pool) {
        double[] weights = new double[pool.size()];
        boolean plain = true;
        for (int i = 0; i < weights.length; i++) {
            weights[i] = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(pool.get(i)).weight();
            plain &= weights[i] == 1.0;
        }
        if (plain)
            return pool;
        // the least multiplier that makes every weight a whole number of entries (halves: 2, quarters: 4, ...)
        int scale = 100;
        for (int candidate : new int[] { 1, 2, 4, 5, 10, 20, 25, 50 }) {
            boolean whole = true;
            for (double weight : weights)
                whole &= Math.abs(weight * candidate - Math.rint(weight * candidate)) < 1e-6;
            if (whole) {
                scale = candidate;
                break;
            }
        }
        double total = 0;
        for (double weight : weights)
            total += weight * scale;
        double shrink = total > WEIGHTED_MOST ? WEIGHTED_MOST / total : 1.0;
        List<Material> out = new ArrayList<>();
        for (int i = 0; i < weights.length; i++) {
            // (a piece with any weight at all keeps one entry, however the list is shrunk)
            int copies = weights[i] <= 0 ? 0 : Math.max(1, (int) Math.rint(weights[i] * scale * shrink));
            for (int c = 0; c < copies; c++)
                out.add(pool.get(i));
        }
        return out;
    }
}
