package me.daddychurchill.CityWorld.Plats.Urban;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Factories.MaterialFactory;
import me.daddychurchill.CityWorld.Factories.OutsideWEWallFactory;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlaceNames;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.SupportBlocks;
import me.daddychurchill.CityWorld.Support.Surroundings;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog.Entry;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog.Hall;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog.Kind;
import me.daddychurchill.CityWorld.worldgen.Vehicles;

/**
 * A building of a kind read from data ({@link BuildingCatalog}, registry {@code cityworld:building}): CityWorld's
 * own tower ({@link FinishedBuildingLot}: walls, windows, floors, roof, rooms, decay, palettes) with every choice the
 * kind makes taken from its file and every other left to the district's dice.
 *
 * <p>A kind may give its ground floor a <b>hall</b>: a floor drawn whole, facing the road it stands on, in place of
 * rooms: an engine bay with its doors on the street, a police front desk with cells behind. A building with a hall
 * has its own stairs (a switchback against the back wall, at its left end) so the hall's plan is the same every
 * time, and stands one chunk deep and as many wide as it was sited.
 *
 * <p>Halls are drawn in a frame of the building's own: {@code u} runs along the front from the building's left as
 * it looks out at the road, {@code v} back from the front; a canonical NORTH is "toward the road".
 */
public class DataBuildingLot extends FinishedBuildingLot {

    /** The kind being made, for the choices the superclass's constructor asks about before ours has run. */
    private static final ThreadLocal<Entry> MAKING = new ThreadLocal<>();
    private static final ThreadLocal<PlatMap> MAKING_IN = new ThreadLocal<>();

    private final Entry entry;
    private BlockFace front;
    private final int part, parts;

    public static DataBuildingLot of(PlatMap platmap, int chunkX, int chunkZ, Entry entry, BlockFace front, int part,
            int parts) {
        // Put back what was there, not cleared: a lot's constructor can ask about a neighbouring platmap, which is
        // then planned on this thread and makes lots of its own through here. Cleared on the way out, the outer
        // lot's kind was gone when its superclass asked for it, and its whole district failed to plan
        // ("populateLots FAILED", found by a survey 2026-11-27).
        Entry outer = MAKING.get();
        PlatMap outerIn = MAKING_IN.get();
        MAKING.set(entry);
        MAKING_IN.set(platmap);
        try {
            return new DataBuildingLot(platmap, chunkX, chunkZ, entry, front, part, parts);
        } finally {
            if (outer == null) {
                MAKING.remove();
                MAKING_IN.remove();
            } else {
                MAKING.set(outer);
                MAKING_IN.set(outerIn);
            }
        }
    }

    private DataBuildingLot(PlatMap platmap, int chunkX, int chunkZ, Entry entry, BlockFace front, int part, int parts) {
        super(platmap, chunkX, chunkZ);
        this.entry = entry;
        this.front = front;
        this.part = part;
        this.parts = parts;
        Kind k = entry.kind();
        Odds dice = dice("shell");
        // the windows' rhythm, and the glass and the street door from the kind's palette
        MaterialFactory.HorizontalStyle across = pick(MaterialFactory.HorizontalStyle.class, k.walls().across(), dice);
        MaterialFactory.VerticalStyle up = pick(MaterialFactory.VerticalStyle.class, k.walls().up(), dice);
        if (across != null || up != null) {
            boolean decay = buildingsDecay(platmap.generator);
            MaterialFactory main = byPlace(platmap.generator, new OutsideWEWallFactory(chunkOdds, decay, up, across));
            setWallFactories(main, new OutsideWEWallFactory(main));
        }
        WallStyle pattern = pick(WallStyle.class, k.walls().pattern(), dice);
        if (pattern != null)
            wallStyle = pattern;
        glassMaterial = fromPalette(k, "window", glassMaterial);
        exteriorDoorMaterial = fromPalette(k, "door", exteriorDoorMaterial);
        atrium = false;
        if (hall() != null) {
            needStairsUp = false;
            needStairsDown = false;
        }
        planned = platmap.generator.flatWalls && k.interior().planned() && !BuildingCatalog.PYRAMID.equals(k.type())
                && plansAny(platmap.generator);
        if (planned && hall() == null)
            windingStairs();
    }

    // ---- 8.2: the floors of a kind, planned by what its file says they are ----------------------

    /** Whether any floor of this building is planned; its stairs then are the kind a plan can be made round. */
    private final boolean planned;

    private boolean plansAny(CityWorldGenerator generator) {
        for (int floor = 0; floor < height; floor++)
            if (useOf(generator, floor) != FloorUse.ORDINARY)
                return true;
        return false;
    }

    /** The name of the furnisher {@link #rooms(List, int)} picks for a floor; null for none. */
    private String named(List<String> names, int floor) {
        List<String> found = new ArrayList<>();
        for (String name : names)
            if (furnisher(name) != null)
                found.add(name);
        return found.isEmpty() ? null : found.get(Math.floorMod(Long.hashCode(getConnectedKey()) + floor * 31, found.size()));
    }

    /**
     * What a floor is by its furnisher's name, as far as the settings have such floors planned at all
     * ({@code interiors.flats.planned}, {@code .lobbies}, {@code interiors.offices.planned}, {@code interiors.shops.planned},
     * {@code interiors.civic.planned}).
     */
    private FloorUse useOf(CityWorldGenerator generator, int floor) {
        var in = kind().interior();
        if (floor == 0 && in.hall().isPresent())
            return FloorUse.ORDINARY; // (the hall's own plan)
        String name = floor == 0 ? named(in.ground(), 0) : floor == height - 1 ? named(in.top(), floor) : null;
        if (name == null)
            name = named(in.floors(), floor);
        if (name == null)
            return FloorUse.ORDINARY;
        var set = generator.getSettings().interiors;
        return switch (name) {
        case "cityworld:flats" -> set.flats().planned() ? FloorUse.FLATS : FloorUse.ORDINARY;
        case "cityworld:grand_flats" -> set.flats().planned() ? FloorUse.GRAND_FLATS : FloorUse.ORDINARY;
        case "cityworld:lobby", "cityworld:lounges" -> floor == 0 && height > 1 && set.flats().lobbies() ? FloorUse.LOBBY
                : floor > 0 && name.equals("cityworld:lounges") && set.civic().planned() ? FloorUse.MESS : FloorUse.ORDINARY;
        case "cityworld:bunks" -> set.civic().planned() ? FloorUse.BUNKS : FloorUse.ORDINARY;
        case "cityworld:cells" -> set.civic().planned() ? FloorUse.CELLS : FloorUse.ORDINARY;
        case "cityworld:civic_offices" -> set.civic().planned() ? FloorUse.CITY_HALL : FloorUse.ORDINARY;
        case "cityworld:courtrooms" -> set.civic().planned() ? FloorUse.COURT : FloorUse.ORDINARY;
        case "cityworld:classrooms" -> set.civic().planned() ? FloorUse.SCHOOL : FloorUse.ORDINARY;
        case "cityworld:library" -> set.civic().planned() ? FloorUse.LIBRARY : FloorUse.ORDINARY;
        case "cityworld:offices" -> set.offices().planned() ? FloorUse.OFFICES : FloorUse.ORDINARY;
        case "cityworld:cubicles" -> set.offices().planned() ? FloorUse.CUBICLES : FloorUse.ORDINARY;
        case "cityworld:shop" -> set.shops().planned() ? FloorUse.SHOP : FloorUse.ORDINARY;
        default -> FloorUse.ORDINARY;
        };
    }

    @Override
    protected FloorUse floorUse(CityWorldGenerator generator, int floor) {
        return planned ? useOf(generator, floor) : FloorUse.ORDINARY;
    }

    @Override
    protected boolean plansWalls() {
        return planned;
    }

    @Override
    protected boolean officesAbove(CityWorldGenerator generator) {
        FloorUse over = height > 1 ? floorUse(generator, 1) : FloorUse.ORDINARY;
        return over != FloorUse.FLATS && over != FloorUse.GRAND_FLATS && over != FloorUse.ORDINARY;
    }

    @Override
    protected boolean plansWork() {
        return switch (floorUse) {
        case OFFICES, CUBICLES, SHOP, CITY_HALL, COURT, SCHOOL, LIBRARY, BUNKS, MESS, CELLS -> true;
        default -> false;
        };
    }

    @Override
    protected me.daddychurchill.CityWorld.Support.FloorGrid planWork(CityWorldGenerator generator, RealBlocks chunk,
            me.daddychurchill.CityWorld.Plats.WorkFloors.Site site) {
        var set = generator.getSettings().interiors;
        if (floorUse == FloorUse.SHOP)
            return me.daddychurchill.CityWorld.Plats.WorkFloors.shop(generator, this, chunk, site, set.shops(),
                    site.floor() == 0 ? me.daddychurchill.CityWorld.Support.ShopPlan.Use.SHOP
                            : me.daddychurchill.CityWorld.Support.ShopPlan.Use.SALES,
                    false);
        var civic = switch (floorUse) {
        case CITY_HALL -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.CITY_HALL;
        case COURT -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.COURT;
        case SCHOOL -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.SCHOOL;
        case LIBRARY -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.LIBRARY;
        case BUNKS -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.BUNKS;
        case MESS -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.MESS;
        case CELLS -> me.daddychurchill.CityWorld.Support.CivicPlan.Use.CELLS;
        default -> null;
        };
        if (civic != null)
            return me.daddychurchill.CityWorld.Plats.WorkFloors.civic(generator, this, chunk, site, civic);
        return me.daddychurchill.CityWorld.Plats.WorkFloors.office(generator, this, chunk, site, set.offices(),
                floorUse == FloorUse.CUBICLES, floorUse == FloorUse.OFFICES);
    }

    private Kind kind() {
        Entry e = entry != null ? entry : MAKING.get();
        return e.kind();
    }

    private String id() {
        return (entry != null ? entry : MAKING.get()).id();
    }

    public Entry entry() {
        return entry;
    }

    private Hall hall() {
        return kind().interior().hall().orElse(null);
    }

    /** Dice of this building's own for one purpose: the same for every chunk of it, whatever else rolled. */
    private Odds dice(String purpose) {
        long h = getConnectedKey() * 0x9E3779B97F4A7C15L ^ id().hashCode() * 0xC2B2AE3D27D4EB4FL ^ purpose.hashCode();
        return new Odds(h);
    }

    // ---- names in a kind's file -----------------------------------------------------------------

    private static final Map<String, String> ALIASES = Map.of("glass", "GGGG", "sill", "WGGG", "band", "WGGW",
            "solid", "WWWW", "flat", "FLATTOP");

    private static <E extends Enum<E>> E named(Class<E> type, String name) {
        String want = ALIASES.getOrDefault(name.toLowerCase(Locale.ROOT), name).replace("_", "");
        for (E e : type.getEnumConstants())
            if (e.name().replace("_", "").equalsIgnoreCase(want))
                return e;
        return null;
    }

    private static <E extends Enum<E>> E pick(Class<E> type, List<String> names, Odds odds) {
        List<E> found = new ArrayList<>();
        for (String name : names) {
            E e = named(type, name);
            if (e != null)
                found.add(e);
        }
        return found.isEmpty() ? null : found.get(odds.getRandomInt(found.size()));
    }

    private static final Map<String, RoomProvider> ROOMS = new LinkedHashMap<>();
    static {
        String p = "cityworld:";
        ROOMS.put(p + "offices", new me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithRooms());
        ROOMS.put(p + "cubicles", new me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithCubicles());
        ROOMS.put(p + "lounges", new me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithLounges());
        ROOMS.put(p + "flats", new me.daddychurchill.CityWorld.Rooms.Populators.ApartmentWithFlats());
        ROOMS.put(p + "grand_flats", new me.daddychurchill.CityWorld.Rooms.Populators.ApartmentWithFlats());
        ROOMS.put(p + "lobby", new me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithLounges());
        ROOMS.put(p + "civic_offices", new me.daddychurchill.CityWorld.Rooms.Populators.CivicWithOffices());
        ROOMS.put(p + "courtrooms", new me.daddychurchill.CityWorld.Rooms.Populators.CivicWithCourtrooms());
        ROOMS.put(p + "classrooms", new me.daddychurchill.CityWorld.Rooms.Populators.CivicWithClassrooms());
        ROOMS.put(p + "library", new me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithSomeBooks());
        ROOMS.put(p + "shop", new me.daddychurchill.CityWorld.Rooms.Populators.StoreWithRegisters());
        ROOMS.put(p + "cafe", new me.daddychurchill.CityWorld.Rooms.Populators.BusinessWithCafe());
        ROOMS.put(p + "workshop", new me.daddychurchill.CityWorld.Rooms.Populators.WorkshopWithBenches());
        ROOMS.put(p + "storage", new me.daddychurchill.CityWorld.Rooms.Populators.WarehouseWithBoxes());
        ROOMS.put(p + "kitchens", new me.daddychurchill.CityWorld.Rooms.Populators.HouseKitchens());
        ROOMS.put(p + "bedrooms", new me.daddychurchill.CityWorld.Rooms.Populators.HouseBedrooms());
        ROOMS.put(p + "living_rooms", new me.daddychurchill.CityWorld.Rooms.Populators.HouseLivingRooms());
        ROOMS.put(p + "dining_rooms", new me.daddychurchill.CityWorld.Rooms.Populators.HouseDiningRooms());
        ROOMS.put(p + "bunks", new me.daddychurchill.CityWorld.Rooms.Populators.StationWithBunks());
        ROOMS.put(p + "cells", new me.daddychurchill.CityWorld.Rooms.Populators.StationWithCells());
        ROOMS.put(p + "empty", new me.daddychurchill.CityWorld.Rooms.Populators.EmptyWithNothing());
    }

    /**
     * The furnisher a kind names: one of CityWorld's, or (any other name with a namespace) an interior made only of
     * the room files that are {@code for} it. A pyramid's own plans are not furnishers.
     */
    public static RoomProvider furnisher(String name) {
        RoomProvider r = ROOMS.get(name);
        if (r == null && name.indexOf(':') > 0 && !PyramidLot.PLANS.contains(name))
            r = me.daddychurchill.CityWorld.Rooms.Populators.FileRooms.of(name);
        return r;
    }

    /** The furnishers a kind can name for a floor. */
    public static java.util.Set<String> roomNames() {
        return ROOMS.keySet();
    }

    private static final List<String> HALLS = List.of("cityworld:engine_bay", "cityworld:police_front", "cityworld:worship");
    private static final List<String> EXTRAS = List.of("cityworld:hose_tower", "cityworld:gable", "cityworld:steeple",
            "cityworld:dome", "cityworld:minaret", "cityworld:tiered_roof", "cityworld:turrets", "cityworld:tablets");
    private static final List<String> PARTS = List.of("wall", "foundation", "floor", "roof", "column", "trim", "post",
            "window", "door");

    /** What is wrong with a kind's file, for the log at world load: a name nothing answers to draws nothing. */
    public static List<String> problems(String id, Kind k) {
        List<String> out = new ArrayList<>();
        var in = k.interior();
        for (List<String> list : List.of(in.ground(), in.floors(), in.top(), in.basement()))
            for (String name : list)
                if (!ROOMS.containsKey(name) && !(BuildingCatalog.PYRAMID.equals(k.type()) && PyramidLot.PLANS.contains(name))
                        && name.indexOf(':') < 0)
                    out.add(id + ": no furnisher \"" + name + "\" (there are " + ROOMS.keySet()
                            + ", or name your own with a namespace and give it room files)");
        in.hall().ifPresent(h -> {
            if (!HALLS.contains(h.type()))
                out.add(id + ": no hall \"" + h.type() + "\" (there are " + HALLS + ")");
        });
        for (String extra : k.roof().extras())
            if (!EXTRAS.contains(extra))
                out.add(id + ": no roof extra \"" + extra + "\" (there are " + EXTRAS + ")");
        check(out, id, "roof.styles", RoofStyle.class, k.roof().styles());
        check(out, id, "roof.features", RoofFeature.class, k.roof().features());
        check(out, id, "walls.corners", CornerWallStyle.class, k.walls().corners());
        check(out, id, "walls.taper", InsetStyle.class, k.walls().taper());
        check(out, id, "walls.pattern", WallStyle.class, k.walls().pattern());
        check(out, id, "walls.across", MaterialFactory.HorizontalStyle.class, k.walls().across());
        check(out, id, "walls.up", MaterialFactory.VerticalStyle.class, k.walls().up());
        in.layout().ifPresent(l -> {
            if (layout(l) == null)
                out.add(id + ": interior.layout \"" + l + "\" is not walls, columns, empty or random");
        });
        k.palette().forEach((partName, blocks) -> {
            if (!PARTS.contains(partName))
                out.add(id + ": palette has no part \"" + partName + "\" (there are " + PARTS + ")");
            else if (pool(blocks).isEmpty())
                out.add(id + ": palette." + partName + " names no block that exists: the district's own is used");
        });
        return out;
    }

    private static <E extends Enum<E>> void check(List<String> out, String id, String field, Class<E> type,
            List<String> names) {
        for (String name : names)
            if (named(type, name) == null)
                out.add(id + ": " + field + " has no \"" + name + "\"");
    }

    private static InteriorStyle layout(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
        case "walls" -> InteriorStyle.WALLS_OFFICES;
        case "columns" -> InteriorStyle.COLUMNS_OFFICES;
        case "empty" -> InteriorStyle.EMPTY;
        case "random" -> InteriorStyle.RANDOM;
        default -> null;
        };
    }

    /** A palette list's blocks: ids, and {@code #tags} in full. Sorted as written; a missing block is left out. */
    static List<Material> pool(List<String> names) {
        List<Material> out = new ArrayList<>();
        for (String name : names) {
            if (name.startsWith("#"))
                out.addAll(MaterialTags.resolve(MaterialTags.key(name.substring(1))));
            else {
                Material m = Material.of(name);
                if (m != null && m.getBlock() != net.minecraft.world.level.block.Blocks.AIR)
                    out.add(m);
            }
        }
        return out;
    }

    private Material fromPalette(Kind k, String partName, Material current) {
        List<String> names = k.palette().get(partName);
        if (names == null)
            return current;
        List<Material> pool = pool(names);
        return pool.isEmpty() ? current : pool.get(dice("palette/" + partName).getRandomInt(pool.size()));
    }

    // ---- the tower's choices, from the kind --------------------------------------------------------

    @Override
    protected void loadMaterials(PlatMap platmap) {
        super.loadMaterials(platmap);
        Kind k = kind();
        wallMaterial = fromPalette(k, "wall", wallMaterial);
        foundationMaterial = fromPalette(k, "foundation", foundationMaterial);
        ceilingMaterial = fromPalette(k, "floor", ceilingMaterial);
        roofMaterial = fromPalette(k, "roof", roofMaterial);
        columnMaterial = fromPalette(k, "column", columnMaterial);
        trimMaterial = fromPalette(k, "trim", trimMaterial);
        postMaterial = fromPalette(k, "post", postMaterial);
    }

    @Override
    protected void calculateOptions(DataContext context) {
        Kind k = kind();
        boolean hall = hall() != null;
        Odds dice = dice("options");
        var generator = MAKING_IN.get().generator; // only ever called from the constructor
        int floorHeight = k.floors().height();
        aboveFloorHeight = floorHeight;
        k.floors().above().ifPresent(span -> height = Math.max(1, span.roll(dice)));
        height = Math.max(1, Math.min(height, context.absoluteMaximumFloors() * DataContext.FloorHeight / floorHeight));
        if (hall)
            depth = 0;
        else
            k.floors().below().ifPresent(span -> depth = !generator.getSettings().includeBasements ? 0
                    : Math.max(0, Math.min(span.roll(dice), generator.shapeProvider.getMaxBasementFloors(generator,
                            chunkX, chunkZ, basementFloorHeight))));

        super.calculateOptions(context);

        // (a hall under upper floors is at most nine high: its flights run along one wall; a hall that is the whole
        // building, a place of worship, may be twelve)
        firstFloorHeight = Math.min(hall && height > 1 ? 9 : 12, k.floors().groundHeight().orElse(floorHeight));
        otherFloorHeight = floorHeight;
        var walls = k.walls();
        walls.inset().ifPresent(span -> {
            int in = Math.max(1, Math.min(3, span.roll(dice)));
            insetCeilingWE += in - insetWallWE;
            insetCeilingNS += in - insetWallNS;
            insetWallWE = in;
            insetWallNS = in;
            insetCeilingNS = insetCeilingWE;
        });
        if (walls.flat().orElse(false)) {
            insetCeilingWE = insetWallWE;
            insetCeilingNS = insetWallNS;
            outsetEffects = false; // and no ledge blocks at the floor lines: flat is flat
        }
        walls.rounded().ifPresent(r -> rounded = r);
        CornerWallStyle corner = pick(CornerWallStyle.class, walls.corners(), dice);
        if (corner != null)
            cornerWallStyle = corner;
        InsetStyle taper = pick(InsetStyle.class, walls.taper(), dice);
        if (taper != null) {
            int segment = height / 4;
            if (taper == InsetStyle.STRAIGHT || segment <= 1) {
                insetStyle = InsetStyle.STRAIGHT;
                insetInsetMidAt = 1;
                insetInsetHighAt = 1;
            } else {
                insetStyle = taper;
                insetInsetMidAt = dice.calcRandomRange(segment, segment * 2);
                insetInsetHighAt = dice.calcRandomRange(insetInsetMidAt + 1, segment * 3);
            }
        }
        RoofStyle roof = pick(RoofStyle.class, k.roof().styles(), dice);
        if (roof != null)
            roofStyle = roof;
        RoofFeature feature = pick(RoofFeature.class, k.roof().features(), dice);
        if (feature != null)
            roofFeature = feature;
        k.interior().layout().map(DataBuildingLot::layout).ifPresent(style -> interiorStyle = style);

        if (hall) {
            // a hall's plan is fixed, so its shell is too: a plain box one in from the lot's edge
            neighborsHaveIdenticalHeights = true;
            insetWallWE = insetWallNS = insetCeilingWE = insetCeilingNS = 1;
            insetStyle = InsetStyle.STRAIGHT;
            insetInsetMidAt = insetInsetHighAt = 1;
            rounded = false;
            outsetEffects = false;
            cornerWallStyle = CornerWallStyle.FILLED;
            if (roof == null)
                roofStyle = dice.flipCoin() ? RoofStyle.EDGED : RoofStyle.FLATTOP;
            if (feature == null)
                roofFeature = dice.flipCoin() ? RoofFeature.CONDITIONERS : RoofFeature.PLAIN;
            if (k.interior().layout().isEmpty())
                interiorStyle = InteriorStyle.COLUMNS_OFFICES;
        }
    }

    @Override
    protected int levelY(CityWorldGenerator generator, int n) {
        return generator.streetLevel + 2 + (n <= 0 ? 0 : firstFloorHeight + otherFloorHeight * (n - 1));
    }

    @Override
    public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
        return null; // a kind stands as it was planned: one chunk and two floors is a station, not a needle
    }

    @Override
    public boolean floodsNeighbours() {
        return parts == 1 && front == null && kind().placement().floods() && hall() == null;
    }

    @Override
    public boolean isConnectable(PlatLot relative) {
        return relative instanceof DataBuildingLot other && other.id().equals(id());
    }

    @Override
    public boolean isConnected(PlatLot relative) {
        return relative instanceof DataBuildingLot other && other.id().equals(id())
                && getConnectedKey() == other.getConnectedKey();
    }

    @Override
    public boolean makeConnected(PlatLot relative) {
        boolean result = super.makeConnected(relative);
        if (result && relative instanceof DataBuildingLot other) {
            firstFloorHeight = other.firstFloorHeight;
            otherFloorHeight = other.otherFloorHeight;
            aboveFloorHeight = other.aboveFloorHeight;
            if (hall() != null) {
                height = other.height;
                depth = other.depth;
            }
            if (front == null)
                front = other.front;
        }
        return result;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return of(platmap, chunkX, chunkZ, entry, null, 0, 1);
    }

    @Override
    public String getInteriorDescription() {
        return kind().title();
    }

    @Override
    public String ownLootTable() {
        return kind().loot().orElse(null);
    }

    @Override
    public boolean buildingsDecay(CityWorldGenerator generator) {
        return kind().ruins() && super.buildingsDecay(generator);
    }

    /** The side its road is on, for a building that was sited facing one; null for an infill building. */
    public BlockFace front() {
        return front;
    }

    /** For a probe: how this chunk of the building was planned. */
    public String describe() {
        return "front " + front + " part " + (part + 1) + "/" + parts + " floors " + height + " ground " + firstFloorHeight;
    }

    /** This building's name: the kind's {@code name} with {@code {place}} filled in, or its title. */
    public String name(CityWorldGenerator generator) {
        // the kind's name in the world's language: building.<the English name as a key> ("{place} Temple" is building.place_temple)
        String pattern = generator.text().label("building", kind().name().orElse(kind().title()));
        return pattern.contains("{place}") ? pattern.replace("{place}", PlaceNames.at(generator, chunkX, chunkZ)) : pattern;
    }

    /** One of the named furnishers for a floor of a building (a pyramid's tier), by the building's id; null for none. */
    static RoomProvider rooms(List<String> names, String id, int floor) {
        List<RoomProvider> found = new ArrayList<>();
        for (String name : names) {
            RoomProvider r = furnisher(name);
            if (r != null)
                found.add(r);
        }
        return found.isEmpty() ? null : found.get(Math.floorMod(id.hashCode() + floor * 31, found.size()));
    }

    private RoomProvider rooms(List<String> names, int floor) {
        List<RoomProvider> found = new ArrayList<>();
        for (String name : names) {
            RoomProvider r = furnisher(name);
            if (r != null)
                found.add(r);
        }
        if (found.isEmpty())
            return null;
        // by the building and the floor, so every chunk of a floor is the same department
        return found.get(Math.floorMod(Long.hashCode(getConnectedKey()) + floor * 31, found.size()));
    }

    @Override
    public RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
        var in = kind().interior();
        RoomProvider rooms = null;
        if (floor == 0)
            rooms = rooms(in.ground(), floor);
        else if (floor == height - 1)
            rooms = rooms(in.top(), floor);
        if (rooms == null)
            rooms = rooms(in.floors(), floor);
        return rooms != null ? rooms : ROOMS.get("cityworld:offices");
    }

    @Override
    protected RoomProvider basementRooms(int floor) {
        RoomProvider rooms = rooms(kind().interior().basement(), -1 - floor);
        return rooms != null ? rooms : super.basementRooms(floor);
    }

    // ---- the frame a hall is drawn in --------------------------------------------------------------

    /** Canonical coordinates turned to the road: u along the front from the building's left, v back from it. */
    private static final class Frame {
        final BlockFace front;
        final int turns;

        Frame(BlockFace front) {
            this.front = front;
            turns = switch (front) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
            };
        }

        int x(int u, int v) {
            return switch (turns) {
            case 1 -> 15 - v;
            case 2 -> 15 - u;
            case 3 -> v;
            default -> u;
            };
        }

        int z(int u, int v) {
            return switch (turns) {
            case 1 -> u;
            case 2 -> 15 - v;
            case 3 -> 15 - u;
            default -> v;
            };
        }

        /** A canonical direction (NORTH is toward the road, EAST the building's right) as a world one. */
        BlockFace face(BlockFace canonical) {
            BlockFace out = canonical;
            for (int i = 0; i < turns; i++)
                out = switch (out) {
                case NORTH -> BlockFace.EAST;
                case EAST -> BlockFace.SOUTH;
                case SOUTH -> BlockFace.WEST;
                case WEST -> BlockFace.NORTH;
                default -> out;
                };
            return out;
        }

        /** Immersive Vehicles' yaw for a vehicle looking out at the road. */
        double heading() {
            return switch (front) {
            case SOUTH -> 0;
            case EAST -> 90;
            case WEST -> 270;
            default -> 180;
            };
        }
    }

    private Frame frame(PlatMap platmap, int platX, int platZ) {
        if (front == null) {
            if (platmap.isExistingRoad(platX, platZ + 1))
                front = BlockFace.SOUTH;
            else if (platmap.isExistingRoad(platX, platZ - 1))
                front = BlockFace.NORTH;
            else if (platmap.isExistingRoad(platX + 1, platZ))
                front = BlockFace.EAST;
            else if (platmap.isExistingRoad(platX - 1, platZ))
                front = BlockFace.WEST;
            else
                front = BlockFace.SOUTH;
        }
        return new Frame(front);
    }

    private Frame drawing;

    /** A canonical rectangle, claimed: nothing is furnished there. */
    private void claim(Frame f, int u1, int v1, int u2, int v2) {
        int xa = f.x(u1, v1), xb = f.x(u2, v2), za = f.z(u1, v1), zb = f.z(u2, v2);
        claimRect(Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb));
    }

    // ---- drawing -----------------------------------------------------------------------------------

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        drawing = frame(platmap, platX, platZ);
        if (hall() != null) {
            needStairsUp = false;
            needStairsDown = false;
        } else if (planned) { // (a chunk that joined another had given its stairs up: every chunk of homes needs its own)
            needStairsUp = height > 1;
            needStairsDown = depth > 0;
        }
        generator.reportLocation(entry.path(), name(generator), chunk);
        super.generateActualBlocks(generator, platmap, chunk, context, platX, platZ);
    }

    /** The flights of a building with a hall ({@link #drawFlight}) lie on two rows against its back wall. */
    @Override
    protected boolean ownFlights(boolean[] solid, boolean[] hall) {
        if (hall() == null || drawing == null || part != 0 || height < 2)
            return false;
        for (int u = 2; u <= 13; u++) {
            solid[drawing.x(u, 13) * 16 + drawing.z(u, 13)] = solid[drawing.x(u, 12) * 16 + drawing.z(u, 12)] = true;
            hall[drawing.x(u, 11) * 16 + drawing.z(u, 11)] = true;
        }
        return true;
    }

    /** The stairs' strip against the back wall, kept clear on every floor of a building with a hall. */
    @Override
    protected void claimExtra(int floor) {
        if (hall() != null && drawing != null && part == 0)
            claim(drawing, 2, 11, 13, 13);
    }

    @Override
    protected void drawInteriorParts(CityWorldGenerator generator, RealBlocks chunk, DataContext context,
            RoomProvider rooms, int floor, int floorAt, int floorHeight, int insetNS, int insetWE, boolean allowRounded,
            Material materialWall, Material materialGlass, StairWell stairLocation, Material materialStair,
            Material materialStairWall, Material materialPlatform, boolean drawStairWall, boolean drawStairs,
            boolean topFloor, boolean singleFloor, Surroundings heights) {
        Hall hall = hall();
        if (hall == null) {
            super.drawInteriorParts(generator, chunk, context, rooms, floor, floorAt, floorHeight, insetNS, insetWE,
                    allowRounded, materialWall, materialGlass, stairLocation, materialStair, materialStairWall,
                    materialPlatform, drawStairWall, drawStairs, topFloor, singleFloor, heights);
            return;
        }
        Frame f = drawing;
        if (floor == 0) {
            claimStairs(chunk, floorHeight, StairWell.NONE); // an empty claim grid for this floor
            claimExtra(floor);
            final Frame frame = f;
            withForkedDice(() -> {
                if (hall.type().equals("cityworld:engine_bay"))
                    drawEngineBay(generator, chunk, frame, hall, floorAt, floorHeight);
                else if (hall.type().equals("cityworld:worship"))
                    drawWorship(generator, chunk, frame, hall, floorAt, floorHeight);
                else
                    drawPoliceFront(generator, chunk, frame, hall, rooms, floorAt, floorHeight, insetNS, insetWE,
                            materialWall, materialGlass, heights);
            });
            if (generator.getSettings().includeBuildingInteriors)
                lightInterior(chunk, floorAt, firstFloorHeight, insetNS, insetWE);
        } else
            super.drawInteriorParts(generator, chunk, context, rooms, floor, floorAt, floorHeight, insetNS, insetWE,
                    allowRounded, materialWall, materialGlass, stairLocation, materialStair, materialStairWall,
                    materialPlatform, drawStairWall, drawStairs, topFloor, singleFloor, heights);
        drawFlight(generator, chunk, f, floor, floorAt);
    }

    /** No street doors of the tower's own under a hall: the hall draws its front. */
    @Override
    protected void drawExteriorDoors(CityWorldGenerator generator, RealBlocks chunk, DataContext context, int floor,
            int floorAt, int floorHeight, int insetNS, int insetWE, boolean allowRounded, Material materialWall,
            Material materialGlass, StairWell stairLocation, Surroundings heights) {
        if (hall() == null)
            super.drawExteriorDoors(generator, chunk, context, floor, floorAt, floorHeight, insetNS, insetWE,
                    allowRounded, materialWall, materialGlass, stairLocation, heights);
    }

    /** Where the flight up from a floor starts and which way it climbs: flights fold back and forth on two rows. */
    private int arrival(int floor) {
        int h = floor == 0 ? firstFloorHeight : otherFloorHeight;
        return floor % 2 == 0 ? 3 + h : arrival(floor - 1) - 1 - h;
    }

    /**
     * The flight from this floor to the next, in a building with a hall: a straight run of steps against the back
     * wall, at the building's left end, climbing to the right on even floors (the row against the wall) and back to
     * the left on odd ones (the row in front of it), with the slab above opened over it.
     */
    private void drawFlight(CityWorldGenerator generator, RealBlocks chunk, Frame f, int floor, int y0) {
        if (part != 0 || floor >= height - 1)
            return;
        int h = floor == 0 ? firstFloorHeight : otherFloorHeight;
        boolean right = floor % 2 == 0;
        int v = right ? 13 : 12;
        int low = right ? 3 : arrival(floor - 1) - 1;
        Material step = stairBlock();
        for (int i = 0; i < h; i++) {
            int u = right ? low + i : low - i;
            if (u < 2 || u > 13)
                break;
            int x = f.x(u, v), z = f.z(u, v);
            chunk.airoutBlocks(generator, x, y0 + i, y0 + h + 2, z);
            if (i > 0)
                chunk.setBlocks(x, y0, y0 + i, z, wallMaterial);
            chunk.setStair(x, y0 + i, z, step, f.face(right ? BlockFace.EAST : BlockFace.WEST));
        }
    }

    // ---- halls -------------------------------------------------------------------------------------

    private int leftWall() {
        return part == 0 ? 1 : -1;
    }

    private int rightWall() {
        return part == parts - 1 ? 14 : 16;
    }

    private static final int[][] BAYS = { { 2, 6 }, { 9, 13 } };
    // blocks the generated Material table has no constant for
    private static final Material WATER_CAULDRON = Material.of("minecraft:water_cauldron"),
            IRON_DOOR = Material.of("minecraft:iron_door"), LEVER = Material.of("minecraft:lever"),
            LAMP_POST = Material.of("minecraft:polished_blackstone_wall");

    private static boolean inBay(int u) {
        return (u >= BAYS[0][0] && u <= BAYS[0][1]) || (u >= BAYS[1][0] && u <= BAYS[1][1]);
    }

    private Material option(Hall hall, String key, Material fallback) {
        Material m = Material.of(hall.option(key, ""));
        return m == null || m.getBlock() == net.minecraft.world.level.block.Blocks.AIR ? fallback : m;
    }

    /** The name on the front, on a pier between the doors: a sign's four lines of fifteen letters. */
    private void drawName(CityWorldGenerator generator, RealBlocks chunk, Frame f, int u, int y) {
        if (part != 0)
            return;
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : name(generator).split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > 15) {
                lines.add(line.toString());
                line = new StringBuilder();
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        lines.add(line.toString());
        while (lines.size() < 4)
            lines.add(lines.size() % 2 == 1 ? lines.size() : 0, "");
        chunk.setWallSign(f.x(u, 0), y, f.z(u, 0), f.face(BlockFace.NORTH), lines.subList(0, 4).toArray(new String[0]));
    }

    /**
     * A fire station's ground floor: two engine bays a chunk, open to the street under a band of the station's
     * colour, an engine in each (a vehicle of the hall's {@code vehicle} kind where a vehicle mod has one, else
     * one built of blocks), lockers and a water butt along the back, an alarm bell under the ceiling.
     */
    private void drawEngineBay(CityWorldGenerator generator, RealBlocks chunk, Frame f, Hall hall, int y0, int wallHigh) {
        Material accent = option(hall, "accent", Material.RED_CONCRETE);
        int doorHigh = Math.min(4, wallHigh - 1);
        boolean ruined = buildingsDecay(generator);
        // the front: doors, piers between them, the band over them
        for (int u = Math.max(0, leftWall()); u <= Math.min(15, rightWall()); u++) {
            int x = f.x(u, 1), z = f.z(u, 1);
            if (inBay(u)) {
                chunk.airoutBlocks(generator, x, y0, y0 + doorHigh, z);
                chunk.setBlock(x, y0 - 1, z, Material.YELLOW_CONCRETE);
            } else
                chunk.setBlocks(x, y0, y0 + doorHigh, z, wallMaterial);
            if (doorHigh < wallHigh)
                chunk.setBlocks(x, y0 + doorHigh, y0 + doorHigh + 1, z, accent);
        }
        drawName(generator, chunk, f, 7, y0 + 2);
        claim(f, 0, 2, 15, 13);
        if (!generator.getSettings().includeBuildingInteriors)
            return;
        Odds odds = chunkOdds;
        String kindOfVehicle = hall.option("vehicle", "fire_engine");
        boolean real = !ruined && generator.getSettings().includeVehicles && Vehicles.any(kindOfVehicle);
        for (int[] bay : BAYS) {
            int mid = bay[0] + 2;
            if (!odds.playOdds(ruined ? 0.5 : 0.85))
                continue;
            if (real) {
                Odds own = odds.fork();
                double cx = chunk.getBlockX(f.x(mid, 6)) + 0.5, cz = chunk.getBlockZ(f.z(mid, 6)) + 0.5;
                if (Vehicles.park(chunk.getWorld(), kindOfVehicle, cx, y0, cz, f.heading(),
                        generator.getSettings().vehicleFuelFor(own), own))
                    continue;
            }
            drawEngine(chunk, f, mid, y0, 3, accent, ruined, odds);
        }
        // along the back: lockers, a water butt, a workbench; the alarm bell by the doors
        int from = part == 0 ? 11 : 2;
        for (int u = from; u <= 13; u++) {
            if (!odds.playOdds(0.8))
                continue;
            Material m = switch (odds.getRandomInt(5)) {
            case 0 -> Material.CHEST;
            case 1 -> WATER_CAULDRON;
            case 2 -> Material.ANVIL;
            default -> Material.BARREL;
            };
            int x = f.x(u, 13), z = f.z(u, 13);
            if (m == WATER_CAULDRON)
                chunk.setBlock(x, y0, z, m, f.face(BlockFace.NORTH), "level", "3");
            else if (m == Material.BARREL)
                chunk.setBlock(x, y0, z, m, f.face(BlockFace.NORTH), "open", "false");
            else
                chunk.setBlock(x, y0, z, m, f.face(BlockFace.NORTH));
        }
        if (part == 0)
            chunk.setBlock(f.x(7, 3), y0 + wallHigh - 1, f.z(7, 3), Material.BELL, f.face(BlockFace.NORTH), "attachment",
                    "ceiling");
    }

    /**
     * An engine of blocks, nose to the road: three wide and eight long, its cab glazed under a bar of lights, its
     * body in the station's colour over grey lockers, a ladder along its back.
     */
    private void drawEngine(RealBlocks chunk, Frame f, int mid, int y, int nose, Material paint, boolean wreck, Odds odds) {
        Material wheel = Material.POLISHED_BLACKSTONE, locker = Material.LIGHT_GRAY_CONCRETE;
        for (int dv = 0; dv < 8; dv++)
            for (int du = -1; du <= 1; du++) {
                int x = f.x(mid + du, nose + dv), z = f.z(mid + du, nose + dv);
                if (wreck && odds.playOdds(0.2))
                    continue;
                boolean side = du != 0;
                chunk.setBlock(x, y, z, side && (dv == 1 || dv == 6) ? wheel : paint);
                // (a course of bodywork over the wheels, under the cab's glass: it stood a block short; owner,
                // 2026-11-27, "insert a layer above the bottom layer to jack it up")
                chunk.setBlock(x, y + 1, z, paint);
                if (dv == 0)
                    chunk.setBlock(x, y + 2, z, Material.GLASS);
                else if (dv == 1)
                    chunk.setBlock(x, y + 2, z, side ? Material.GLASS : paint);
                else
                    chunk.setBlock(x, y + 2, z, side && dv >= 3 ? locker : paint);
                if (dv == 1)
                    chunk.setBlock(x, y + 3, z, du == 0 ? Material.SEA_LANTERN
                            : du < 0 ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS);
                else if (dv >= 3 && du == 0)
                    chunk.setBlock(x, y + 3, z, Material.IRON_TRAPDOOR, f.face(BlockFace.NORTH));
            }
    }

    /**
     * A police station's ground floor: double doors under the name, blue lamps either side, a waiting room and a
     * counter across it, two cells behind bars along the right wall, an evidence chest and a rack on the left, and
     * desks in what is left (the kind's {@code ground} furnishers).
     */
    private void drawPoliceFront(CityWorldGenerator generator, RealBlocks chunk, Frame f, Hall hall, RoomProvider rooms,
            int y0, int wallHigh, int insetNS, int insetWE, Material materialWall, Material materialGlass,
            Surroundings heights) {
        Material accent = option(hall, "accent", Material.BLUE_CONCRETE);
        Odds odds = chunkOdds;
        if (part == 0) {
            // the doorway: a framed portal in the accent colour, the name over it
            for (int u = 6; u <= 9; u++)
                chunk.setBlocks(f.x(u, 1), y0, y0 + Math.min(3, wallHigh), f.z(u, 1), accent);
            chunk.setDoubleDoor(Math.min(f.x(7, 1), f.x(8, 1)), y0, Math.min(f.z(7, 1), f.z(8, 1)), exteriorDoorMaterial,
                    f.face(BlockFace.NORTH));
            drawName(generator, chunk, f, 7, y0 + 2);
            for (int u : new int[] { 5, 10 }) {
                chunk.setBlock(f.x(u, 0), y0, f.z(u, 0), LAMP_POST);
                chunk.setBlock(f.x(u, 0), y0 + 1, f.z(u, 0), Material.SOUL_LANTERN);
            }
        }
        if (generator.getSettings().includeBuildingInteriors && part == 0) {
            // the waiting room, and the counter across it from the cells' wall, with the way through at its left
            // end. (It ran from the left wall and left its gap at the right, in front of the cells' own wall: the
            // back of the station, and the stairs with it, could not be reached.)
            for (int v = 3; v <= 5; v++)
                chunk.setStair(f.x(2, v), y0, f.z(2, v), Material.SPRUCE_STAIRS, f.face(BlockFace.WEST));
            for (int u = 4; u <= 13; u++)
                chunk.setBlock(f.x(u, 6), y0, f.z(u, 6), u % 4 == 1 ? Material.LECTERN : Material.POLISHED_ANDESITE,
                        f.face(BlockFace.NORTH));
            claim(f, 2, 2, 13, 6);
            // two cells along the right wall: bars and an iron door each (one lever on the wall between them opens
            // both), a bed and a bucket inside. Where the station carries on to the right the cells get a wall of
            // their own on that side: the building's is a chunk away.
            int top = y0 + wallHigh;
            boolean open = rightWall() != 14;
            for (int u = 10; u <= (open ? 14 : 13); u++)
                for (int v : new int[] { 7, 10 })
                    chunk.setBlocks(f.x(u, v), y0, top, f.z(u, v), materialWall);
            if (open)
                for (int v = 8; v <= 13; v++)
                    chunk.setBlocks(f.x(14, v), y0, top, f.z(14, v), materialWall);
            // (the bars and the doors: Support/CellFront)
            var bars = me.daddychurchill.CityWorld.Support.CellFront.kit(generator, getConnectedKey());
            for (int[] cell : new int[][] { { 8, 9, 9 }, { 11, 13, 11 } }) {
                BlockFace out = f.face(BlockFace.WEST);
                boolean alongZ = out.getModX() != 0;
                int a = alongZ ? f.z(10, cell[0]) : f.x(10, cell[0]), b = alongZ ? f.z(10, cell[1]) : f.x(10, cell[1]);
                me.daddychurchill.CityWorld.Support.CellFront.draw(chunk, bars, alongZ, alongZ ? f.x(10, 0) : f.z(10, 0),
                        Math.min(a, b), Math.max(a, b), alongZ ? f.z(10, cell[2]) : f.x(10, cell[2]), out, y0, top, k -> true);
                chunk.setBed(f.x(13, cell[0]), y0, f.z(13, cell[0]), f.x(12, cell[0]), f.z(12, cell[0]), Material.GRAY_BED);
                chunk.setBlock(f.x(13, cell[1]), y0, f.z(13, cell[1]), Material.CAULDRON);
            }
            chunk.setBlock(f.x(9, 10), y0 + 1, f.z(9, 10), LEVER, f.face(BlockFace.WEST), "face", "wall");
            claim(f, 9, 7, open ? 14 : 13, 13);
            // evidence and the rack, on the left wall behind the counter
            chunk.setBlock(f.x(2, 8), y0, f.z(2, 8), Material.CHEST, f.face(BlockFace.EAST));
            chunk.setBlock(f.x(2, 9), y0, f.z(2, 9), Material.BARREL, f.face(BlockFace.EAST), "open", "false");
            for (int v = 8; v <= 9; v++)
                me.daddychurchill.CityWorld.Support.Armoury.weaponFrame(chunk, odds, f.x(2, v), y0 + 1, f.z(2, v),
                        f.face(BlockFace.WEST));
            claim(f, 2, 7, 3, 10);
        }
        if (rooms != null)
            sweepBareFloor(generator, chunk, rooms, 0, y0, wallHigh, insetNS, insetWE, materialWall, materialGlass, heights);
    }

    // ---- the road and the roof ---------------------------------------------------------------------

    /** An engine bay's doors drop the kerb in front of them. */
    @Override
    public boolean[] roadOpening(CityWorldGenerator generator, BlockFace toward) {
        Hall hall = hall();
        if (hall == null || front == null || toward != front || !hall.type().equals("cityworld:engine_bay"))
            return null;
        Frame f = new Frame(front);
        boolean alongX = front == BlockFace.NORTH || front == BlockFace.SOUTH;
        boolean[] open = new boolean[16];
        for (int u = 0; u < 16; u++)
            if (inBay(u))
                open[alongX ? f.x(u, 0) : f.z(u, 0)] = true;
        return open;
    }

    @Override
    public boolean roadOpeningRaised(CityWorldGenerator generator) {
        return true; // the bays' floor is the pavement's height
    }

    @Override
    protected void drawRoof(CityWorldGenerator generator, RealBlocks chunk, DataContext context, int y1, int insetNS,
            int insetWE, int floor, boolean allowRounded, boolean outsetEffect, Material material, Surroundings heights,
            RoofStyle thisStyle, RoofFeature thisFeature) {
        super.drawRoof(generator, chunk, context, y1, insetNS, insetWE, floor, allowRounded, outsetEffect, material,
                heights, thisStyle, thisFeature);
        Frame f = drawing != null ? drawing : new Frame(BlockFace.NORTH);
        List<String> extras = kind().roof().extras();
        if (extras.contains("cityworld:hose_tower") && part == parts - 1)
            drawHoseTower(chunk, f, y1);
        // the roofs of a place of worship: each stands on one chunk's own roof
        if (extras.contains("cityworld:gable"))
            drawGable(chunk, f, y1);
        if (extras.contains("cityworld:tiered_roof"))
            drawTieredRoof(chunk, f, y1);
        if (extras.contains("cityworld:dome"))
            drawDome(chunk, f, y1);
        if (extras.contains("cityworld:steeple") && part == 0)
            drawSteeple(chunk, f, y1);
        if (extras.contains("cityworld:minaret") && part == parts - 1)
            drawMinaret(chunk, f, y1);
        if (extras.contains("cityworld:turrets"))
            drawTurrets(chunk, f, y1, part == 0, part == parts - 1);
        if (extras.contains("cityworld:tablets") && part == 0)
            drawTablets(chunk, f, y1);
    }

    /**
     * Opens the hall's ceiling under a roof that is worth seeing from below (a dome, a pitched roof, a temple's
     * upper storey), taking whatever hung from it there. Between a flat ceiling and such a roof was a dark room
     * nobody could reach and monsters could be born in (owner, 2026-11-28: "voids - mob magnets - that's how you
     * get a groaning ceiling. If you can open up the ceilings below so the dome and such show from inside").
     */
    private void openCeiling(RealBlocks chunk, Frame f, int y1, int u, int v) {
        int x = f.x(u, v), z = f.z(u, v);
        chunk.setBlock(x, y1 - 1, z, Material.AIR);
        if (!chunk.isEmpty(x, y1 - 2, z) && !chunk.isType(x, y1 - 2, z, wallMaterial))
            chunk.setBlock(x, y1 - 2, z, Material.AIR);
    }

    /** A lamp on a chain from the block over {@code y}, hanging {@code drop} cells below it. */
    private void hangLamp(RealBlocks chunk, Frame f, int u, int y, int v, int drop) {
        int x = f.x(u, v), z = f.z(u, v);
        for (int i = 0; i < drop; i++)
            chunk.setBlock(x, y - i, z, Material.IRON_CHAIN);
        chunk.setHangingLantern(x, y - drop, z, Material.LANTERN);
    }

    // ---- places of worship -------------------------------------------------------------------------------

    /** The stairs (or the slab) made of the same stuff as a block, by its name; null when there is none. */
    public static Material shapeOf(Material block, String shape) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock());
        String path = id.getPath();
        for (String stem : new String[] { path, path.endsWith("s") ? path.substring(0, path.length() - 1) : null,
                path.replace("_planks", ""), path.replace("_block", "") }) {
            if (stem == null)
                continue;
            Material found = Material.of(id.getNamespace() + ":" + stem + "_" + shape);
            if (found != null && found.getBlock() != net.minecraft.world.level.block.Blocks.AIR)
                return found;
        }
        return null;
    }

    private static final Material CANDLE = Material.of("minecraft:candle");

    /**
     * A place of worship's one room, by the hall's {@code style}: {@code church} (pews either side of an aisle, a
     * dais with an altar and a lectern under a tall window), {@code synagogue} (benches round a reading platform,
     * an ark between pillars on the far wall with a lamp over it), {@code mosque} (a floor of prayer rugs in rows,
     * a niche in the far wall and a stepped pulpit beside it, shelves for shoes by the door) or {@code temple}
     * (cushions in rows, a bell by the door, a tiered altar with offerings). Options: {@code accent} (the doorway
     * and the focal wall), {@code carpet}, {@code seat} (a stairs block), {@code dais}.
     */
    private void drawWorship(CityWorldGenerator generator, RealBlocks chunk, Frame f, Hall hall, int y0, int wallHigh) {
        String style = hall.option("style", "church").toLowerCase(java.util.Locale.ROOT);
        Material accent = option(hall, "accent", wallMaterial);
        Material carpet = option(hall, "carpet", Material.RED_CARPET);
        Material seat = option(hall, "seat", Material.SPRUCE_STAIRS);
        Material dais = option(hall, "dais", Material.POLISHED_ANDESITE);
        Material daisStairs = shapeOf(dais, "stairs"), daisSlab = shapeOf(dais, "slab");
        if (part == 0) {
            // the way in: double doors in a frame of the accent, the name over them
            for (int u = 6; u <= 9; u++)
                chunk.setBlocks(f.x(u, 1), y0, y0 + Math.min(4, wallHigh), f.z(u, 1), accent);
            chunk.setDoubleDoor(Math.min(f.x(7, 1), f.x(8, 1)), y0, Math.min(f.z(7, 1), f.z(8, 1)), exteriorDoorMaterial,
                    f.face(BlockFace.NORTH));
            drawName(generator, chunk, f, 7, y0 + 2);
            // a round window over the door, where the front is tall enough for one (option "rose": the glass)
            Material rose = hall.option("rose", null) == null ? null : option(hall, "rose", glassMaterial);
            if (rose != null && wallHigh >= 8)
                for (int[] c : new int[][] { { 7, 7 }, { 8, 7 }, { 6, 6 }, { 7, 6 }, { 8, 6 }, { 9, 6 }, { 6, 5 }, { 7, 5 },
                        { 8, 5 }, { 9, 5 }, { 7, 4 }, { 8, 4 } })
                    chunk.setBlock(f.x(c[0], 1), y0 + c[1], f.z(c[0], 1), rose);
        }
        claim(f, 0, 2, 15, 13);
        if (!generator.getSettings().includeBuildingInteriors || part != 0)
            return;
        // the aisle, from the door to the far end
        for (int v = 2; v <= 10; v++)
            for (int u = 7; u <= 8; u++)
                chunk.setBlock(f.x(u, v), y0, f.z(u, v), carpet);
        switch (style) {
        case "mosque" -> {
            // rugs in rows across the floor, facing the far wall; nothing to sit on
            for (int v = 3; v <= 11; v++)
                for (int u = 2; u <= 13; u++)
                    if (u < 7 || u > 8)
                        chunk.setBlock(f.x(u, v), y0, f.z(u, v), v % 2 == 1 ? carpet : Material.WHITE_CARPET);
            // the niche that marks the way to face: an arch of the accent on the far wall, tiled within
            Material tile = option(hall, "niche", Material.CYAN_GLAZED_TERRACOTTA);
            for (int y = y0; y < y0 + 3; y++) {
                chunk.setBlock(f.x(6, 13), y, f.z(6, 13), accent);
                chunk.setBlock(f.x(9, 13), y, f.z(9, 13), accent);
                for (int u = 7; u <= 8; u++)
                    chunk.setBlock(f.x(u, 14), y, f.z(u, 14), tile);
            }
            for (int u = 6; u <= 9; u++)
                chunk.setBlock(f.x(u, 13), y0 + 3, f.z(u, 13), accent);
            // the pulpit beside it: three steps up to a seat
            if (daisStairs != null)
                for (int i = 0; i < 3; i++) {
                    chunk.setBlocks(f.x(10 + i, 13), y0, y0 + i, f.z(10 + i, 13), dais);
                    chunk.setStair(f.x(10 + i, 13), y0 + i, f.z(10 + i, 13), daisStairs, f.face(BlockFace.EAST));
                }
            // shoes come off at the door
            for (int u : new int[] { 2, 3, 12, 13 })
                chunk.setBlock(f.x(u, 2), y0, f.z(u, 2), Material.BARREL, f.face(BlockFace.SOUTH), "open", "false");
            chunk.setBlock(f.x(2, 13), y0, f.z(2, 13), Material.CHEST, f.face(BlockFace.NORTH));
        }
        case "temple" -> {
            // cushions in rows, a bell to ring on the way in
            for (int v = 4; v <= 10; v += 2)
                for (int u : new int[] { 3, 5, 10, 12 })
                    chunk.setBlock(f.x(u, v), y0, f.z(u, v), Material.ORANGE_CARPET);
            chunk.setBlock(f.x(5, 2), y0, f.z(5, 2), Material.BELL, f.face(BlockFace.NORTH), "attachment", "floor");
            // the altar: three tiers against the far wall, an image of gold at the top, lights and offerings below
            Material image = option(hall, "image", Material.GOLD_BLOCK);
            for (int u = 4; u <= 11; u++)
                chunk.setBlock(f.x(u, 12), y0, f.z(u, 12), daisSlab != null ? daisSlab : dais);
            for (int u = 5; u <= 10; u++)
                chunk.setBlock(f.x(u, 13), y0, f.z(u, 13), dais);
            for (int u = 7; u <= 8; u++) {
                chunk.setBlock(f.x(u, 13), y0 + 1, f.z(u, 13), dais);
                chunk.setBlock(f.x(u, 13), y0 + 2, f.z(u, 13), image);
            }
            for (int u : new int[] { 5, 6, 9, 10 })
                chunk.setBlock(f.x(u, 13), y0 + 1, f.z(u, 13), CANDLE, f.face(BlockFace.NORTH), "candles",
                        u == 5 || u == 10 ? "2" : "4", "lit", "true");
            chunk.setBlock(f.x(2, 13), y0, f.z(2, 13), Material.CHEST, f.face(BlockFace.NORTH));
            chunk.setBlock(f.x(13, 13), y0, f.z(13, 13), Material.BARREL, f.face(BlockFace.NORTH), "open", "false");
        }
        case "synagogue" -> {
            // the reading platform in the middle of the room, a desk on it, a step up at either end
            for (int u = 6; u <= 9; u++)
                for (int v = 6; v <= 7; v++)
                    chunk.setBlock(f.x(u, v), y0, f.z(u, v), dais);
            if (daisSlab != null)
                for (int u = 7; u <= 8; u++) {
                    chunk.setBlock(f.x(u, 5), y0, f.z(u, 5), daisSlab);
                    chunk.setBlock(f.x(u, 8), y0, f.z(u, 8), daisSlab);
                }
            chunk.setBlock(f.x(7, 7), y0 + 1, f.z(7, 7), Material.LECTERN, f.face(BlockFace.NORTH));
            // benches: rows before and behind it, and along both walls beside it, all looking in
            for (int v : new int[] { 3, 4, 9, 10 })
                for (int u = 2; u <= 13; u++)
                    if (u <= 5 || u >= 10)
                        chunk.setStair(f.x(u, v), y0, f.z(u, v), seat, f.face(BlockFace.NORTH));
            for (int v = 6; v <= 7; v++) {
                chunk.setStair(f.x(2, v), y0, f.z(2, v), seat, f.face(BlockFace.WEST));
                chunk.setStair(f.x(13, v), y0, f.z(13, v), seat, f.face(BlockFace.EAST));
            }
            // the ark on the far wall: a cabinet between two pillars, up a step, a lamp kept burning over it
            for (int u = 5; u <= 10; u++)
                chunk.setBlock(f.x(u, 13), y0, f.z(u, 13), dais);
            if (daisSlab != null)
                for (int u = 5; u <= 10; u++)
                    chunk.setBlock(f.x(u, 12), y0, f.z(u, 12), daisSlab);
            for (int y = y0 + 1; y <= y0 + 3; y++) {
                chunk.setBlock(f.x(6, 13), y, f.z(6, 13), accent);
                chunk.setBlock(f.x(9, 13), y, f.z(9, 13), accent);
            }
            for (int u = 7; u <= 8; u++) {
                chunk.setBlock(f.x(u, 13), y0 + 1, f.z(u, 13), Material.BOOKSHELF);
                chunk.setBlock(f.x(u, 13), y0 + 2, f.z(u, 13), Material.BOOKSHELF);
                chunk.setBlock(f.x(u, 13), y0 + 3, f.z(u, 13), accent);
            }
            chunk.setBlock(f.x(7, 13), y0 + 4, f.z(7, 13), Material.SOUL_LANTERN);
            chunk.setBlock(f.x(2, 13), y0, f.z(2, 13), Material.CHEST, f.face(BlockFace.NORTH));
        }
        default -> {
            // a church: pews either side of the aisle, backs to the door
            for (int v = 4; v <= 10; v += 2)
                for (int u = 2; u <= 13; u++)
                    if (u <= 5 || u >= 10)
                        chunk.setStair(f.x(u, v), y0, f.z(u, v), seat, f.face(BlockFace.NORTH));
            // the dais across the far end, a step up; the altar on it with its candles, a lectern to one side
            for (int u = 3; u <= 12; u++) {
                if (daisSlab != null)
                    chunk.setBlock(f.x(u, 11), y0, f.z(u, 11), daisSlab);
                for (int v = 12; v <= 13; v++)
                    chunk.setBlock(f.x(u, v), y0, f.z(u, v), dais);
            }
            Material altar = option(hall, "altar", Material.QUARTZ_BLOCK);
            for (int u = 7; u <= 8; u++) {
                chunk.setBlock(f.x(u, 13), y0 + 1, f.z(u, 13), altar);
                chunk.setBlock(f.x(u, 13), y0 + 2, f.z(u, 13), CANDLE, f.face(BlockFace.NORTH), "candles", "3", "lit", "true");
            }
            chunk.setBlock(f.x(4, 12), y0 + 1, f.z(4, 12), Material.LECTERN, f.face(BlockFace.NORTH));
            chunk.setBlock(f.x(12, 13), y0 + 1, f.z(12, 13), Material.CHEST, f.face(BlockFace.NORTH));
            // the east window: glass in the far wall over the altar, from above head height almost to the roof
            for (int u = 7; u <= 8; u++)
                for (int y = y0 + 3; y < y0 + wallHigh - 2; y++)
                    chunk.setBlock(f.x(u, 14), y, f.z(u, 14), glassMaterial);
        }
        }
    }

    /**
     * A pitched roof over the whole chunk's part, its ridge running back from the road: the roof's own stairs up
     * both sides to meet at the top, the gable ends filled with the wall.
     */
    private void drawGable(RealBlocks chunk, Frame f, int y1) {
        Material stairs = shapeOf(roofMaterial, "stairs");
        for (int i = 0; i <= 6; i++) {
            for (int v = 1; v <= 14; v++)
                for (boolean left : new boolean[] { true, false }) {
                    int u = left ? 1 + i : 14 - i;
                    int x = f.x(u, v), z = f.z(u, v);
                    if (stairs != null)
                        chunk.setStair(x, y1 + i, z, stairs, f.face(left ? BlockFace.EAST : BlockFace.WEST));
                    else
                        chunk.setBlock(x, y1 + i, z, roofMaterial);
                    if ((v == 1 || v == 14) && i > 0)
                        chunk.setBlocks(x, y1, y1 + i, z, wallMaterial);
                }
        }
        // The hall is open to the rafters. Under a steeple (the first chunk's front) the ceiling stays, and what
        // was a loft either side of the tower is built solid, the tower's foot with it.
        boolean tower = part == 0 && kind().roof().extras().contains("cityworld:steeple");
        for (int v = 2; v <= 13; v++)
            for (int u = 2; u <= 13; u++) {
                int rise = Math.min(u - 1, 14 - u);
                if (tower && v <= 4)
                    chunk.setBlocks(f.x(u, v), y1, y1 + rise, f.z(u, v), wallMaterial);
                else
                    openCeiling(chunk, f, y1, u, v);
            }
        for (int v : tower ? new int[] { 7, 11 } : new int[] { 4, 8, 12 })
            hangLamp(chunk, f, 7, y1 + 5, v, 3);
    }

    /** A tower over the door, astride the ridge: a belfry open on four sides with a bell in it, under a pointed cap. */
    private void drawSteeple(RealBlocks chunk, Frame f, int y1) {
        int tall = 11;
        for (int u = 6; u <= 9; u++)
            for (int v = 1; v <= 4; v++) {
                int x = f.x(u, v), z = f.z(u, v);
                boolean ring = u == 6 || u == 9 || v == 1 || v == 4;
                boolean corner = (u == 6 || u == 9) && (v == 1 || v == 4);
                if (ring) {
                    chunk.setBlocks(x, y1, y1 + tall, z, wallMaterial);
                    if (!corner)
                        chunk.setBlocks(x, y1 + tall - 3, y1 + tall, z, Material.AIR); // the belfry's openings
                } else {
                    // solid to the belfry's floor: a hollow shaft was a dark room two by two and seven high
                    chunk.setBlocks(x, y1, y1 + tall - 3, z, wallMaterial);
                    chunk.setBlocks(x, y1 + tall - 3, y1 + tall, z, Material.AIR);
                }
                chunk.setBlock(x, y1 + tall, z, roofMaterial);
                if (!ring)
                    chunk.setBlocks(x, y1 + tall + 1, y1 + tall + 4, z, roofMaterial);
            }
        chunk.setBlock(f.x(7, 2), y1 + tall - 1, f.z(7, 2), Material.BELL, f.face(BlockFace.NORTH), "attachment", "ceiling");
        chunk.setBlock(f.x(7, 2), y1 + tall + 4, f.z(7, 2), Material.LIGHTNING_ROD);
    }

    /** A dome over the middle of the roof, of the roof's own block: a shell twelve across and six high. */
    private void drawDome(RealBlocks chunk, Frame f, int y1) {
        for (int u = 1; u <= 14; u++)
            for (int v = 1; v <= 14; v++)
                for (int h = 0; h <= 6; h++) {
                    double du = u - 7.5, dv = v - 7.5, d = Math.sqrt(du * du + dv * dv + h * h);
                    if (d > 5.3 && d <= 6.4)
                        chunk.setBlock(f.x(u, v), y1 + h, f.z(u, v), roofMaterial);
                    else if (h == 0 && d <= 5.3)
                        openCeiling(chunk, f, y1, u, v); // the dome is the hall's ceiling
                }
        hangLamp(chunk, f, 7, y1 + 5, 7, 4);
        hangLamp(chunk, f, 8, y1 + 5, 8, 4);
    }

    /** A slim tower at a front corner: a gallery near its top, a pointed cap and a finial. */
    private void drawMinaret(RealBlocks chunk, Frame f, int y1) {
        int tall = 14;
        Material slab = shapeOf(wallMaterial, "slab");
        for (int u = 12; u <= 14; u++)
            for (int v = 1; v <= 3; v++) {
                int x = f.x(u, v), z = f.z(u, v);
                chunk.setBlocks(x, y1, y1 + tall, z, wallMaterial); // solid: a hollow one was a dark shaft
                chunk.setBlock(x, y1 + tall, z, roofMaterial);
            }
        for (int u = 11; u <= 15; u++)
            for (int v = 0; v <= 4; v++)
                if (u == 11 || u == 15 || v == 0 || v == 4)
                    chunk.setBlock(f.x(u, v), y1 + tall - 4, f.z(u, v), slab != null ? slab : wallMaterial);
        chunk.setBlock(f.x(13, 2), y1 + tall + 1, f.z(13, 2), roofMaterial);
        chunk.setBlock(f.x(13, 2), y1 + tall + 2, f.z(13, 2), Material.LIGHTNING_ROD);
    }

    /**
     * A temple's roof: wide eaves round the roof's edge, turned up at the corners, a smaller storey set back on it
     * under eaves of its own, and a cap.
     */
    private void drawTieredRoof(RealBlocks chunk, Frame f, int y1) {
        Material slab = shapeOf(roofMaterial, "slab");
        Material eave = slab != null ? slab : roofMaterial;
        for (int u = 0; u <= 15; u++)
            for (int v = 0; v <= 15; v++) {
                int x = f.x(u, v), z = f.z(u, v);
                boolean edge = u == 0 || u == 15 || v == 0 || v == 15, corner = (u == 0 || u == 15) && (v == 0 || v == 15);
                if (edge) {
                    chunk.setBlock(x, y1, z, corner ? roofMaterial : eave);
                    if (corner)
                        chunk.setBlock(x, y1 + 1, z, eave);
                }
                boolean upper = u >= 4 && u <= 11 && v >= 4 && v <= 11;
                if (upper && (u == 4 || u == 11 || v == 4 || v == 11))
                    chunk.setBlocks(x, y1, y1 + 4, z, wallMaterial);
                if (u >= 3 && u <= 12 && v >= 3 && v <= 12) {
                    boolean tip = (u == 3 || u == 12) && (v == 3 || v == 12);
                    // whole blocks under the cap: it stood on slabs, with half a block of daylight under it
                    // (owner, 2026-11-28: "temple has a gap in the wood roof (blocks on slab)")
                    boolean under = u >= 5 && u <= 10 && v >= 5 && v <= 10;
                    chunk.setBlock(x, y1 + 4, z, tip || under ? roofMaterial : eave);
                    if (tip)
                        chunk.setBlock(x, y1 + 5, z, eave);
                }
                // the upper storey is a lantern over the hall: windows in its walls, no ceiling under it
                if (upper && (u == 4 || u == 11 || v == 4 || v == 11) && ((u >= 6 && u <= 9) || (v >= 6 && v <= 9)))
                    chunk.setBlocks(x, y1 + 1, y1 + 3, z, glassMaterial);
                if (u >= 5 && u <= 10 && v >= 5 && v <= 10)
                    openCeiling(chunk, f, y1, u, v);
                if (u >= 6 && u <= 9 && v >= 6 && v <= 9)
                    chunk.setBlock(x, y1 + 5, z, roofMaterial);
                if (u >= 7 && u <= 8 && v >= 7 && v <= 8)
                    chunk.setBlock(x, y1 + 6, z, roofMaterial);
            }
        hangLamp(chunk, f, 7, y1 + 3, 7, 2);
        hangLamp(chunk, f, 8, y1 + 3, 8, 2);
    }

    /**
     * A tower at each front corner of the building, built solid: four courses above the roof, a band of the trim,
     * and a small dome with a finial. (A synagogue's front: the two towers either side of the door, after the two
     * pillars that stood before the Temple.) A building of several chunks has one at each end of its front.
     */
    private void drawTurrets(RealBlocks chunk, Frame f, int y1, boolean first, boolean last) {
        Material band = trimMaterial != null ? trimMaterial : wallMaterial;
        Material slab = shapeOf(roofMaterial, "slab");
        for (boolean left : new boolean[] { true, false }) {
            if (left ? !first : !last)
                continue;
            int u0 = left ? 1 : 12;
            for (int u = u0; u <= u0 + 2; u++)
                for (int v = 1; v <= 3; v++) {
                    int x = f.x(u, v), z = f.z(u, v);
                    boolean middle = u == u0 + 1 && v == 2;
                    chunk.setBlocks(x, y1, y1 + 4, z, wallMaterial);
                    chunk.setBlock(x, y1 + 4, z, band);
                    chunk.setBlock(x, y1 + 5, z, middle || slab == null ? roofMaterial : slab);
                    if (middle) {
                        chunk.setBlock(x, y1 + 6, z, roofMaterial);
                        chunk.setBlock(x, y1 + 7, z, Material.LIGHTNING_ROD);
                    } else if (u == u0 + 1 || v == 2)
                        chunk.setBlock(x, y1 + 5, z, roofMaterial);
                }
        }
    }

    /**
     * Two tablets side by side on the parapet over the door, of the trim: three high, their tops rounded with a
     * slab where the trim has one.
     */
    private void drawTablets(RealBlocks chunk, Frame f, int y1) {
        Material stone = trimMaterial != null ? trimMaterial : wallMaterial;
        Material top = shapeOf(stone, "slab");
        for (int u = 6; u <= 9; u++)
            chunk.setBlock(f.x(u, 1), y1, f.z(u, 1), wallMaterial);
        for (int u = 7; u <= 8; u++) {
            chunk.setBlocks(f.x(u, 1), y1 + 1, y1 + 3, f.z(u, 1), stone);
            if (top != null)
                chunk.setBlock(f.x(u, 1), y1 + 3, f.z(u, 1), top);
        }
    }

    /** A hose-drying tower at the back of the roof: three square and seven high, louvred near its top, capped. */
    private void drawHoseTower(RealBlocks chunk, Frame f, int y1) {
        int tall = 7;
        for (int u = 10; u <= 12; u++)
            for (int v = 10; v <= 12; v++) {
                int x = f.x(u, v), z = f.z(u, v);
                boolean ring = u != 11 || v != 11;
                boolean mid = u == 11 || v == 11;
                if (ring) {
                    chunk.setBlocks(x, y1, y1 + tall, z, wallMaterial);
                    if (mid)
                        chunk.setBlocks(x, y1 + tall - 3, y1 + tall - 1, z, Material.IRON_BARS);
                } else
                    chunk.setBlocks(x, y1, y1 + tall, z, Material.AIR);
                chunk.setBlock(x, y1 + tall, z, roofMaterial);
            }
    }
}
