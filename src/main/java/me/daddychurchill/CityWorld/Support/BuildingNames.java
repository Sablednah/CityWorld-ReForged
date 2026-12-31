package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.BuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Plats.Rural.CornerShopLot;
import me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.EmptyBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.FactoryBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.GovernmentBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.LibraryBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.MuseumBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.StoreBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot;
import me.daddychurchill.CityWorld.Plats.Urban.WarehouseBuildingLot;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.ShopKinds;
import me.daddychurchill.CityWorld.worldgen.WorldLanguages;

/**
 * The names of a platmap's buildings and shops (8.2), one a building however many chunks it stands on: what the big
 * signs over the street doors say ({@link BuildingSigns}).
 *
 * <p><b>What a name is made of.</b> Lists in the world-language files ({@code buildingNames.<kind>}: patterns such as
 * {@code "{place} Heights"} and {@code "{surname} & {surname2}"}, and beside them the words the patterns take), the
 * world's own places, streets and people's names, and the building's hash. No dice of a lot are thrown.
 *
 * <p><b>Why no two in a city are alike.</b> A platmap is named whole, building by building, and gives no name twice.
 * Between platmaps nothing is read (each is drawn alone, in any order), so names are dealt out: a name belongs, by its
 * own hash, to one of {@code DEAL * DEAL} classes, a platmap takes only names of its class, and the classes repeat
 * every {@link #DEAL} platmaps each way: of any {@code DEAL} by {@code DEAL} platmaps no two can give the same name.
 *
 * <p>Made once a platmap, when the first of its chunks is drawn, from the finished plan alone.
 */
public final class BuildingNames {

    private static final long SALT = 0x6E616D6573L;

    /** After how many platmaps a name may come round again (640 blocks), and how many names are tried for one. */
    private static final int DEAL = 4, TRIES = 500;

    /** One building: its chunks, what it is, and what it is called. */
    public static final class Building {
        public final PlatLot first;
        /** Its chunks as {platX, platZ}, the first of them its own mark: the least x, then the least z. */
        public final List<int[]> chunks = new ArrayList<>();
        /** What it is ({@code apartments}, {@code offices}, {@code shop}...), and the family of kinds that is in. */
        public String kind, group;
        public final int storeys;
        public final long hash;
        String name = "", tagline = "";
        private String place;
        List<BuildingSigns.Face> faces = List.of();

        Building(CityWorldGenerator generator, PlatLot first, String kind) {
            this.first = first;
            this.kind = kind;
            this.group = groupOf(kind);
            this.storeys = first instanceof BuildingLot lot ? lot.storeys() : 2;
            this.hash = RoomFiles.mix(generator.getWorldSeed(), SALT, first.getChunkX(), first.getChunkZ());
        }

        public String name() {
            return name;
        }

        public String tagline() {
            return tagline;
        }

        /** Its mark, the same for every sign on it: its first chunk. */
        public String mark() {
            return first.getChunkX() + "." + first.getChunkZ();
        }

        /** A number from 0 to 1 for one question about this building. */
        double unit(int what) {
            return (RoomFiles.mix(hash, what) >>> 11) * 0x1.0p-53;
        }
    }

    private final CityWorldGenerator generator;
    private final PlatMap platmap;
    private final Building[][] at = new Building[PlatMap.Width][PlatMap.Width];
    private final String[][][] shops = new String[PlatMap.Width][PlatMap.Width][];
    private Set<String> taken = new HashSet<>(); // while the names are given out
    private final int mine;

    /** The names of a platmap, made when first asked for. Only for a platmap whose plan is done. */
    public static BuildingNames of(CityWorldGenerator generator, PlatMap platmap) {
        BuildingNames known = platmap.buildingNames;
        if (known != null)
            return known;
        synchronized (platmap) {
            if (platmap.buildingNames == null)
                platmap.buildingNames = new BuildingNames(generator, platmap);
            return platmap.buildingNames;
        }
    }

    public Building at(int platX, int platZ) {
        return platX < 0 || platZ < 0 || platX >= PlatMap.Width || platZ >= PlatMap.Width ? null : at[platX][platZ];
    }

    /** The name of the shop in this chunk as its sign's lines, the last of them its trade; null for no shop. */
    public String[] shop(int platX, int platZ) {
        return shops[platX][platZ];
    }

    private BuildingNames(CityWorldGenerator generator, PlatMap platmap) {
        this.generator = generator;
        this.platmap = platmap;
        this.mine = Math.floorMod(Math.floorDiv(platmap.originX, PlatMap.Width), DEAL) * DEAL
                + Math.floorMod(Math.floorDiv(platmap.originZ, PlatMap.Width), DEAL);
        List<Building> found = new ArrayList<>();
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++) {
                PlatLot lot = platmap.getLot(x, z);
                String kind = at[x][z] == null ? kindOf(generator, lot) : null;
                if (kind != null)
                    found.add(gather(lot, kind, x, z));
            }
        // the shops first: a building that is one shop goes by its name
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++)
                shops[x][z] = nameShop(platmap.getLot(x, z));
        for (Building b : found) {
            b.faces = BuildingSigns.facesOf(generator, platmap, this, b);
            name(b);
        }
        taken = null; // a platmap is kept as long as the world is open
    }

    private Building gather(PlatLot lot, String kind, int x, int z) {
        Building b = new Building(generator, lot, kind);
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[] { x, z });
        at[x][z] = b;
        while (!open.isEmpty()) {
            int[] c = open.poll();
            b.chunks.add(c);
            PlatLot here = platmap.getLot(c[0], c[1]);
            for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = c[0] + d[0], nz = c[1] + d[1];
                if (!platmap.inBounds(nx, nz) || at[nx][nz] != null || lot instanceof CornerShopLot)
                    continue;
                PlatLot next = platmap.getLot(nx, nz);
                if (next != null && here.isConnected(next) && kindOf(generator, next) != null) {
                    at[nx][nz] = b;
                    open.add(new int[] { nx, nz });
                }
            }
        }
        if (kind.equals("arcade") && b.chunks.size() == 1 && lot.getShopType() != null)
            b.kind = "shop"; // a shop building of one chunk is one shop, and goes by its name
        return b;
    }

    /** What a lot's building is, for its name and its sign; null for a lot that is given none. */
    static String kindOf(CityWorldGenerator generator, PlatLot lot) {
        if (lot instanceof OfficeBuildingLot office)
            return switch (String.valueOf(office.getInteriorDescription())) {
            case "Apartments" -> "apartments";
            case "Vacant" -> "vacant";
            default -> office.storeys() >= BuildingSigns.settings(generator).towerStoreys() ? "tower" : "offices";
            };
        if (lot instanceof StoreBuildingLot)
            return "arcade"; // (or a shop, where it is one chunk: see gather)
        if (lot instanceof CornerShopLot shop)
            return shop.getShopType() == null ? null : "shop";
        if (lot instanceof EmptyBuildingLot empty && empty.isToLet())
            return "vacant"; // (or the rest of the library it was joined to)
        if (lot instanceof LibraryBuildingLot)
            return "library";
        if (lot instanceof MuseumBuildingLot)
            return "museum";
        if (lot instanceof GovernmentBuildingLot civic)
            return switch (String.valueOf(civic.getInteriorDescription())) {
            case "Courthouse" -> "courthouse";
            case "School" -> "school";
            default -> "cityhall";
            };
        if (lot instanceof FactoryBuildingLot)
            return "factory";
        if (lot instanceof WarehouseBuildingLot)
            return "warehouse";
        if (lot instanceof DataBuildingLot)
            return "data";
        if (lot instanceof SubwayStationLot)
            return "subway";
        return null;
    }

    static String groupOf(String kind) {
        return switch (kind) {
        case "shop", "arcade" -> "trade";
        case "factory", "warehouse" -> "works";
        case "offices", "tower", "vacant" -> "business";
        case "apartments" -> "homes";
        case "subway", "platform", "railway", "railway_platform" -> "transit"; // a station's ticket hall, and the walls of its platforms
        default -> "civic"; // cityhall, courthouse, school, library, museum, data
        };
    }

    // ------------------------------------------------------------------------------------------------ the names

    /**
     * A list names are made from: the world's look's own ({@code look/<look>/<key>}) before the plain one, the
     * world's language before English. Null where there is none.
     */
    private List<String> list(String key) {
        return list(generator, key);
    }

    static List<String> list(CityWorldGenerator generator, String key) {
        String look = Palettes.lookOf(generator);
        WorldText text = generator.text();
        for (String k : look == null ? new String[] { key } : new String[] { "look/" + look + "/" + key, key }) {
            List<String> own = text.isEnglish() ? null : text.list(k);
            if (own == null && (text.isEnglish() || k.equals(key)))
                own = WorldLanguages.englishList(k);
            if (own != null)
                return own;
        }
        return null;
    }

    private void name(Building b) {
        PlatLot lot = b.first;
        if (lot instanceof DataBuildingLot data) {
            b.name = data.name(generator); // what its own board and the map call it
            return;
        }
        int[] c = b.chunks.get(0);
        if (b.kind.equals("shop")) {
            String[] shop = shops[c[0]][c[1]];
            if (shop != null) {
                b.name = shop[0];
                b.tagline = shop[1];
            }
            return;
        }
        // a building to let is not a name: it may say what the next one says
        // (and every subway station says that it is one)
        boolean notice = b.kind.equals("vacant") || b.kind.equals("subway");
        b.name = pick(list("buildingNames." + b.kind), b, b.hash, null, notice);
        String line = pick(list("buildingTaglines." + b.kind), b, RoomFiles.mix(b.hash, 77), null, true);
        // "Fennor Offices / Offices To Let": the small line says something the big one does not
        b.tagline = repeats(b.name + " " + line, 4) ? "" : line;
        if (b.kind.equals("subway") && b.tagline.isEmpty() && lot instanceof SubwayStationLot station) {
            String own = station.ownName(generator, platmap, c[0], c[1]); // ("Station Road Station" was passed over)
            b.tagline = own == null ? "" : own;
        }
    }

    /** A shop's name and what it sells (empty where the name says so already); null where the lot is no shop. */
    private String[] nameShop(PlatLot lot) {
        if (lot == null || lot.getShopType() == null)
            return null;
        var kind = ShopKinds.pick(generator, lot.getShopType().trade(), lot.getChunkX(), lot.getChunkZ());
        String trade = kind != null ? kind.kind().name() : lot.getShopType().trade().displayName();
        String said = generator.text().label("trade", trade);
        Building b = new Building(generator, lot, "shop");
        String name = "";
        if (generator.text().isEnglish() || generator.text().list("buildingNames.shop") != null)
            name = pick(list("buildingNames.shop"), b, b.hash, trade, false);
        else // a language with no such list: a name as its shops had before, but one nobody else has
            for (int t = 0; t < TRIES && name.isEmpty(); t++) {
                String[] own = generator.odonymProvider.generateShopName(generator, new Odds(RoomFiles.mix(b.hash, t)), trade);
                String joined = String.join(" ", own).trim().replaceAll(" +", " ");
                if (mayTake(joined, t))
                    name = joined;
            }
        if (name.isEmpty())
            return null;
        return new String[] { name, name.toLowerCase(Locale.ROOT).contains(said.toLowerCase(Locale.ROOT)) ? "" : said };
    }

    /**
     * The name of the shop at a chunk laid out as a hanging sign's four lines, so its small sign and the big one over
     * the door say the same; null for the caller to keep its own (no shop, or a name a hanging sign cannot hold).
     */
    public static String[] hanging(CityWorldGenerator generator, int chunkX, int chunkZ) {
        PlatMap platmap = generator.getPlatMap(chunkX, chunkZ);
        String[] shop = platmap == null ? null : of(generator, platmap).shop(chunkX - platmap.originX, chunkZ - platmap.originZ);
        if (shop == null)
            return null;
        List<String> lines = wrap(shop[0], 60);
        if (lines != null && !shop[1].isEmpty()) {
            List<String> trade = wrap(shop[1], 60);
            if (trade == null)
                return null;
            lines.addAll(trade);
        }
        return lines == null || lines.size() > 4 ? null : lines.toArray(new String[0]);
    }

    /** A text broken between words into lines no wider than {@code pixels}; null where a word alone is wider. */
    static List<String> wrap(String text, int pixels) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.trim().split(" +")) {
            if (GlyphWidths.of(word, false) > pixels)
                return null;
            String longer = line.isEmpty() ? word : line + " " + word;
            if (GlyphWidths.of(longer, false) <= pixels)
                line = longer;
            else {
                lines.add(line);
                line = word;
            }
        }
        lines.add(line);
        return lines;
    }

    /** Whether a name is this platmap's to give and not given yet; it is given then. Late tries take any class. */
    private boolean mayTake(String name, int attempt) {
        String key = name.toLowerCase(Locale.ROOT);
        long dealt = Math.floorMod(RoomFiles.mix(generator.getWorldSeed(), SALT, key.hashCode()), (long) DEAL * DEAL);
        return (dealt == mine || attempt > TRIES * 4 / 5) && taken.add(key);
    }

    /** Names for a board of tenants by an office building's door: {@code count} firms, any that may be. */
    List<String> tenants(Building b, int count) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count * 6 && out.size() < count; i++) {
            String name = pick(list("buildingTenants"), b, RoomFiles.mix(b.hash, 131, i), null, true);
            if (!name.isEmpty() && !out.contains(name) && !name.equals(b.name))
                out.add(name);
        }
        return out;
    }

    /** A line for a building from a list of patterns; {@code any}: it need not be a name nobody else has. */
    private String pick(List<String> patterns, Building b, long hash, String trade, boolean any) {
        if (patterns == null || patterns.isEmpty())
            return "";
        for (int t = 0; t < TRIES; t++) {
            long h = RoomFiles.mix(hash, t);
            String name = fill(patterns.get((int) Math.floorMod(h, (long) patterns.size())), b, h, trade);
            if (name == null || clumsy(name))
                continue;
            if (any || mayTake(name, t))
                return name;
        }
        return ""; // no list is so short; a building without a name has no sign
    }

    /** A pattern with its places filled; null where one of them has nothing here. */
    private String fill(String pattern, Building b, long h, String trade) {
        if (pattern.indexOf('{') < 0)
            return pattern;
        StringBuilder out = new StringBuilder();
        int from = 0;
        while (true) {
            int open = pattern.indexOf('{', from), shut = pattern.indexOf('}', open);
            if (open < 0 || shut < 0)
                return out.append(pattern, from, pattern.length()).toString();
            String place = pattern.substring(open + 1, shut);
            String word = word(place, b, RoomFiles.mix(h, place.hashCode()), trade);
            if (word == null || word.isBlank())
                return null;
            out.append(pattern, from, open).append(word);
            from = shut + 1;
        }
    }

    private String word(String place, Building b, long h, String trade) {
        PlatLot lot = b.first;
        var names = generator.odonymProvider;
        return switch (place) {
        case "place" -> b.place == null ? b.place = PlaceNames.at(generator, lot.getChunkX(), lot.getChunkZ()) : b.place;
        case "city" -> PlaceNames.cityAt(generator, lot.getChunkX(), lot.getChunkZ());
        case "street" -> street(b, false);
        case "streetname" -> street(b, true);
        case "station" -> lot instanceof SubwayStationLot station
                ? station.ownName(generator, platmap, lot.getChunkX() - platmap.originX, lot.getChunkZ() - platmap.originZ) : null;
        case "surname", "surname2" -> names.generateSurname(generator, new Odds(h));
        case "given" -> names.generateGivenName(generator, new Odds(h));
        case "tree" -> of(list("buildingTrees"), h);
        case "adjective" -> of(list("buildingAdjectives"), h);
        case "quarter" -> of(list("buildingQuarters"), h);
        case "coined" -> of(list("coinedNames"), h);
        case "trade" -> trade == null ? null : generator.text().label("trade", trade);
        case "goods" -> {
            // (never the English list in another language: that language's word for the trade does instead)
            String key = trade == null ? null : "buildingGoods." + WorldText.slug(trade);
            String own = key == null || !generator.text().isEnglish() && generator.text().list(key) == null ? null
                    : of(list(key), h);
            yield own != null || trade == null ? own : generator.text().label("trade", trade);
        }
        case "n" -> Integer.toString(2 + (int) Math.floorMod(h, 197L));
        case "floors" -> b.storeys < 2 ? null : Integer.toString(b.storeys);
        case "shops" -> b.chunks.size() < 2 ? null : Integer.toString(b.chunks.size());
        case "year" -> Integer.toString(1790 + (int) Math.floorMod(h, 200L));
        default -> null;
        };
    }

    private static String of(List<String> list, long h) {
        return list == null || list.isEmpty() ? null : list.get((int) Math.floorMod(h, (long) list.size()));
    }

    /** The street the building's best face is on, as its signs word it; {@code bare}: a named street's name alone. */
    private String street(Building b, boolean bare) {
        if (b.faces.isEmpty() || !generator.getSettings().includeNamedRoads)
            return null;
        BuildingSigns.Face face = b.faces.get(0);
        if (!(platmap.getLot(face.platX() + face.dx(), face.platZ() + face.dz()) instanceof RoadLot road))
            return null;
        boolean eastWest = face.dz() != 0; // a wall facing north or south is on a street running east and west
        if (!bare)
            return road.getStreetName(generator, eastWest);
        // only the named streets have one (they run north and south), and only where a language keeps the parts apart
        if (eastWest || !generator.text().isEnglish())
            return null;
        String[] parts = generator.odonymProvider.generateWestEastStreetOdonym(generator, road.getChunkX(), road.getChunkZ());
        return parts[1];
    }

    // ------------------------------------------------------------------------------------------------ what reads badly

    private static final List<String> COMPASS = List.of("north", "south", "east", "west");

    /**
     * Whether the words fell badly together: one said twice ("Oak Oak House"), a quarter on a place that has one
     * ("East Westside", "Old Oldham"; "East Westham" is a town), an article in the middle ("Upper The Heights").
     */
    static boolean clumsy(String name) {
        if (repeats(name, 3))
            return true;
        int the = name.indexOf(" The ");
        if (the > 0 && !name.startsWith(" of", the - 3))
            return true;
        String low = name.toLowerCase(Locale.ROOT);
        String[] words = low.split(" +");
        for (int i = 0; i + 1 < words.length; i++)
            if (words[i].length() > 2 && words[i + 1].startsWith(words[i]))
                return true;
        for (String way : COMPASS)
            if (words[0].equals(way))
                for (int i = 1; i < words.length; i++)
                    for (String other : COMPASS)
                        if (words[i].equals(other) || words[i].equals(other + "side") || words[i].equals(other + "end"))
                            return true;
        return false;
    }

    /** Whether a word of {@code least} letters or more comes twice. */
    static boolean repeats(String text, int least) {
        Set<String> seen = new HashSet<>();
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
            if (word.length() >= least && !seen.add(word))
                return true;
        return false;
    }
}
