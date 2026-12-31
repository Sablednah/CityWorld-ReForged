package me.daddychurchill.CityWorld.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The settings of planned offices and shops (8.2): {@code treasures.interiors.offices} and
 * {@code treasures.interiors.shops}. Read only in a world made with 8.2 or later.
 */
public final class WorkplaceSettings {

    private WorkplaceSettings() {}

    /**
     * An office building's floors (Support/OfficePlan). {@code planned}: off, they keep the grid every other
     * building has. {@code cubicles}: the share of floors with partitions between the desks, the rest being free
     * desks (a building of cubicles has them on every floor whatever this says, but at 0). {@code privateShare} and
     * {@code topPrivateShare}: the share of a chunk's floor in private offices, on the ground and on the top floor;
     * between them it rises evenly. {@code executiveFrom}: how many floors a building has before its top one is the
     * bosses' (0: never). {@code meetingRooms}: about how many a chunk of a floor has. {@code teaCorners}: the share
     * of a floor's chunks with one. {@code aisle}: the floor left behind a row of chairs, in blocks. {@code lobbies}:
     * the ground floor is a lobby where it has a street door. {@code cabinetLoot}: with no pack's cabinet to stand
     * beside a desk, the share of them that are barrels with something in them, the rest being shelves of books.
     * {@code stalls}: the most cubicles in a floor's washroom (one to a floor of a building; 0: none).
     * {@code filingCabinets}: about how many runs of them a chunk of a floor has, {@code stackedCabinets}: the share
     * of those that are two high. {@code phones}: the share of desks nobody sits right at with a telephone (a pack's:
     * vanilla has none), and with any at all a meeting table has one too.
     */
    public record Offices(boolean planned, double cubicles, double privateShare, double topPrivateShare,
            int executiveFrom, double meetingRooms, double teaCorners, int aisle, boolean lobbies, double cabinetLoot,
            int stalls, double filingCabinets, double stackedCabinets, double phones) {
        public static final Offices DEFAULT = new Offices(true, 0.5, 0.15, 0.4, 5, 0.6, 0.35, 1, true, 0.12, 3, 1.0, 0.5,
                0.5);
        public static final Codec<Offices> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", DEFAULT.planned).forGetter(Offices::planned),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("cubicles", DEFAULT.cubicles).forGetter(Offices::cubicles),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("privateShare", DEFAULT.privateShare).forGetter(Offices::privateShare),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("topPrivateShare", DEFAULT.topPrivateShare).forGetter(Offices::topPrivateShare),
                Codec.intRange(0, 100).optionalFieldOf("executiveFrom", DEFAULT.executiveFrom).forGetter(Offices::executiveFrom),
                Codec.doubleRange(0.0, 3.0).optionalFieldOf("meetingRooms", DEFAULT.meetingRooms).forGetter(Offices::meetingRooms),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("teaCorners", DEFAULT.teaCorners).forGetter(Offices::teaCorners),
                Codec.intRange(1, 3).optionalFieldOf("aisle", DEFAULT.aisle).forGetter(Offices::aisle),
                Codec.BOOL.optionalFieldOf("lobbies", DEFAULT.lobbies).forGetter(Offices::lobbies),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("cabinetLoot", DEFAULT.cabinetLoot).forGetter(Offices::cabinetLoot),
                Codec.intRange(0, 5).optionalFieldOf("stalls", DEFAULT.stalls).forGetter(Offices::stalls),
                Codec.doubleRange(0.0, 5.0).optionalFieldOf("filingCabinets", DEFAULT.filingCabinets).forGetter(Offices::filingCabinets),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("stackedCabinets", DEFAULT.stackedCabinets).forGetter(Offices::stackedCabinets),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("phones", DEFAULT.phones).forGetter(Offices::phones)
        ).apply(i, Offices::new));
    }

    /**
     * The floors of a civic building (Support/CivicPlan): city halls, courthouses and schools, and libraries.
     * {@code planned}: off, they keep the old grid of small cells. {@code largeRooms}: how many classrooms or courts a
     * chunk of a floor may have. {@code stackAisle}: the walk between two rows of a library's shelves, in blocks.
     * {@code reading}: the share of a library's floor with tables to read at, the rest being shelves. {@code stalls}:
     * the most cubicles in the washroom a floor has (0: none).
     */
    public record Civic(boolean planned, int largeRooms, int stackAisle, double reading, int stalls, boolean cellLevers) {
        public static final Civic DEFAULT = new Civic(true, 2, 2, 0.4, 3, true);
        public static final Codec<Civic> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", DEFAULT.planned).forGetter(Civic::planned),
                Codec.intRange(0, 4).optionalFieldOf("largeRooms", DEFAULT.largeRooms).forGetter(Civic::largeRooms),
                Codec.intRange(1, 4).optionalFieldOf("stackAisle", DEFAULT.stackAisle).forGetter(Civic::stackAisle),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("reading", DEFAULT.reading).forGetter(Civic::reading),
                Codec.intRange(0, 5).optionalFieldOf("stalls", DEFAULT.stalls).forGetter(Civic::stalls),
                Codec.BOOL.optionalFieldOf("cellLevers", DEFAULT.cellLevers).forGetter(Civic::cellLevers)
        ).apply(i, Civic::new));
    }

    /**
     * A warehouse's floor (8.2, in worlds made with it; Support/DepotFitter): {@code planned}: racks in rows with a walk
     * between them, a loading bay inside its street doors and an office; off, the cells of boxes it had before.
     * {@code aisle}: how wide the walk is. {@code rackHeight}: how high a rack is, in blocks, at most (a floor's own
     * height limits it). {@code filled}: the share of the places on them with goods. {@code containers}: how many of a
     * chunk's goods are chests and barrels with something in them, at most.
     */
    public record Warehouses(boolean planned, int aisle, int rackHeight, double filled, int containers) {
        public static final Warehouses DEFAULT = new Warehouses(true, 2, 5, 0.75, 14);
        public static final Codec<Warehouses> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", DEFAULT.planned).forGetter(Warehouses::planned),
                Codec.intRange(1, 4).optionalFieldOf("aisle", DEFAULT.aisle).forGetter(Warehouses::aisle),
                Codec.intRange(1, 12).optionalFieldOf("rackHeight", DEFAULT.rackHeight).forGetter(Warehouses::rackHeight),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("filled", DEFAULT.filled).forGetter(Warehouses::filled),
                Codec.intRange(0, 256).optionalFieldOf("containers", DEFAULT.containers).forGetter(Warehouses::containers)
        ).apply(i, Warehouses::new));
    }

    /**
     * A factory's hall (8.2, in worlds made with it; Support/FactoryFitter). {@code planned}: its first chunk is the offices
     * it is run from, its last its store, and the others by these shares: {@code lines} of belts and machines, {@code vats}
     * (tanks and pits), {@code smokestacks}, and stores for the rest; off, the piles and shapes it had before.
     * {@code chemicals}: how often a vat, a storage tank or a silo holds one of a pack's coloured chemicals
     * ({@code #cityworld:build/chemical_fluids}) where there are any. {@code sightGlass}: strips of glass in their walls.
     */
    public record Factories(boolean planned, double lines, double vats, double smokestacks, double chemicals,
            boolean sightGlass) {
        public static final Factories DEFAULT = new Factories(true, 0.45, 0.25, 0.15, 0.6, true);
        public static final Codec<Factories> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", DEFAULT.planned).forGetter(Factories::planned),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("lines", DEFAULT.lines).forGetter(Factories::lines),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("vats", DEFAULT.vats).forGetter(Factories::vats),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("smokestacks", DEFAULT.smokestacks).forGetter(Factories::smokestacks),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("chemicals", DEFAULT.chemicals).forGetter(Factories::chemicals),
                Codec.BOOL.optionalFieldOf("sightGlass", DEFAULT.sightGlass).forGetter(Factories::sightGlass)
        ).apply(i, Factories::new));
    }

    /**
     * A store's floors (Support/ShopPlan). {@code planned}: off, they keep the scatter of racks and registers.
     * {@code partyWalls}: a wall between one shop and the next, with an opening two blocks wide; off, a store is one
     * open floor of several trades. {@code tillEvery}: a counter has one till for this much floor, three at most.
     * {@code aisle}: the walk between two rows, in blocks. {@code stockRoomFrom}: the floor a shop has before it
     * keeps a stock room (0: none ever does). {@code stock}: how many barrels of the trade's stock a shop has, in
     * its stock room first and then at the ends of its rows; {@code upperStock}: about how many a chunk of a store's
     * upper floors has. {@code stocked}: how full the shelves of goods are, in items to be seen on them.
     * {@code maxFloors}: the most storeys a building of shops has (0: as many as its district allows).
     * {@code salesFloors}: how many of them sell, from the ground up; over those are the offices the store is run from
     * and its storage, {@code upperStorage} being the share of storage. {@code loadingBay}: a store of four chunks or more
     * has its goods come in and kept in the corner of it furthest from its first, in place of one more shop.
     * {@code chilled}: the share of a grocer's rows that are chillers and freezers (0: no shop has any); a butcher's and a
     * fishmonger's are chilled all through whatever it says, and a newsagent has one row for its drinks.
     */
    public record Shops(boolean planned, boolean partyWalls, int tillEvery, int aisle, int stockRoomFrom, int stock,
            double upperStock, double stocked, boolean cornerShops, double cornerOpen, int maxFloors, int salesFloors,
            double upperStorage, boolean loadingBay, double chilled) {
        public static final Shops DEFAULT = new Shops(true, true, 90, 2, 110, 2, 0.25, 0.5, true, 0.6, 10, 3, 0.35, true, 0.4);
        public static final Codec<Shops> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", DEFAULT.planned).forGetter(Shops::planned),
                Codec.BOOL.optionalFieldOf("partyWalls", DEFAULT.partyWalls).forGetter(Shops::partyWalls),
                Codec.intRange(20, 1000).optionalFieldOf("tillEvery", DEFAULT.tillEvery).forGetter(Shops::tillEvery),
                Codec.intRange(1, 3).optionalFieldOf("aisle", DEFAULT.aisle).forGetter(Shops::aisle),
                Codec.intRange(0, 1000).optionalFieldOf("stockRoomFrom", DEFAULT.stockRoomFrom).forGetter(Shops::stockRoomFrom),
                Codec.intRange(0, 40).optionalFieldOf("stock", DEFAULT.stock).forGetter(Shops::stock),
                Codec.doubleRange(0.0, 40.0).optionalFieldOf("upperStock", DEFAULT.upperStock).forGetter(Shops::upperStock),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("stocked", DEFAULT.stocked).forGetter(Shops::stocked),
                Codec.BOOL.optionalFieldOf("cornerShops", DEFAULT.cornerShops).forGetter(Shops::cornerShops),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("cornerOpen", DEFAULT.cornerOpen).forGetter(Shops::cornerOpen),
                Codec.intRange(0, 100).optionalFieldOf("maxFloors", DEFAULT.maxFloors).forGetter(Shops::maxFloors),
                Codec.intRange(1, 100).optionalFieldOf("salesFloors", DEFAULT.salesFloors).forGetter(Shops::salesFloors),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("upperStorage", DEFAULT.upperStorage).forGetter(Shops::upperStorage),
                Codec.BOOL.optionalFieldOf("loadingBay", DEFAULT.loadingBay).forGetter(Shops::loadingBay),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("chilled", DEFAULT.chilled).forGetter(Shops::chilled)
        ).apply(i, Shops::new));
    }
}
