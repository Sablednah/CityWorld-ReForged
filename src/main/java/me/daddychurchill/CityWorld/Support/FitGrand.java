package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.LootProvider;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * The rooms of a large home ({@link GrandPlan}, 8.2), each furnished as one thing to look at rather than with one
 * piece of everything: a sofa faces its television over a low table, a bed stands between its two night tables, a desk
 * looks into the room with its chair to the wall, a dining table has a chair at every place. Such a group is placed
 * whole or not at all, where its cells are free and nothing is shut off by it ({@link RoomFit}), and what a home is
 * furnished with is chosen once for the whole home, so its rooms go together. The owner of the first ones, 2026-12-30:
 * "a bit cluttered ... more structured and understandable".
 *
 * <p>Kitchens and bathrooms are {@link FitKitchen}'s and {@link FitBathroom}'s, as in every home. With no furniture mod
 * the pieces are the vanilla blocks CityWorld always built them of.
 */
public final class FitGrand {

    /** What one home is furnished with. */
    private record Style(Material sofa, Material chair, Material table, Material bed, Material drawer, Material wardrobe,
            Material shelf, Material desk, Material lamp, Material carpet, Material tv, Material computer) {
    }

    private static final Material[] CARPETS = { Material.WHITE_CARPET, Material.LIGHT_GRAY_CARPET, Material.GRAY_CARPET,
            Material.CYAN_CARPET, Material.BLACK_CARPET };
    private static final Material[] BEDS = { Material.WHITE_BED, Material.LIGHT_GRAY_BED, Material.CYAN_BED, Material.BLACK_BED };

    private final CityWorldGenerator generator;
    private final RealBlocks chunk;
    private final RoomFit fit;
    private final Style style;
    private final Odds odds;

    private FitGrand(CityWorldGenerator generator, RealBlocks chunk, RoomFit fit, int home) {
        this.generator = generator;
        this.chunk = chunk;
        this.fit = fit;
        long seed = generator.getWorldSeed();
        Odds whole = new Odds(RoomFiles.mix(seed, 0x6772616E64L, chunk.getBlockX(0), fit.y, chunk.getBlockZ(0), home));
        style = new Style(or(FurnitureTags.pick(FurnitureTags.SOFA, whole, 1, 1, 2), Material.QUARTZ_STAIRS),
                or(FurnitureTags.pick(FurnitureTags.CHAIR, whole), Material.DARK_OAK_STAIRS),
                or(FurnitureTags.pick(FurnitureTags.TABLE, whole), Material.SMOOTH_QUARTZ_SLAB),
                or(FurnitureTags.pick(FurnitureTags.BED, whole, 1, 2, 1), BEDS[whole.getRandomInt(BEDS.length)]),
                FurnitureTags.pick(FurnitureTags.DRAWER, whole, 1, 1, 1), FurnitureTags.pick(FurnitureTags.WARDROBE, whole, 2, 1, 3),
                or(FurnitureTags.pick(FurnitureTags.BOOKSHELF, whole, 1, 1, 2), Material.BOOKSHELF),
                or(FurnitureTags.pick(FurnitureTags.DESK, whole, 1, 1, 1), Material.SMOOTH_QUARTZ),
                FurnitureTags.pick(FurnitureTags.LAMP, whole, 1, 1, 1),
                or(plainRug(FurnitureTags.pick(FurnitureTags.RUG_DECOR, whole)), CARPETS[whole.getRandomInt(CARPETS.length)]),
                FurnitureTags.pick(FurnitureTags.TV, whole, 1, 1, 1), FurnitureTags.pick(FurnitureTags.COMPUTER, whole, 1, 1, 1));
        odds = new Odds(RoomFiles.mix(seed, 0x6772616E65L, chunk.getBlockX(0) + fit.x1, fit.y, chunk.getBlockZ(0) + fit.z1));
    }

    private static Material or(Material piece, Material vanilla) {
        return piece != null ? piece : vanilla;
    }

    /** A rug that covers one cell and lies flat: the groups lay their own shape of them. */
    private static Material plainRug(Material rug) {
        return rug != null && me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(rug).spread() == 0
                && Furniture.walkThrough(rug) ? rug : null;
    }

    /**
     * Furnishes one room, or one end of the great room, between these walls; returns the cells to keep clear from
     * then on. {@code best}: the home's best bedroom, which has more in it.
     */
    public static boolean[] furnish(CityWorldGenerator generator, RealBlocks chunk, Odds dice, FlatPlan.Role role,
            boolean best, int home, int x1, int x2, int y, int z1, int z2) {
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, true);
        FitGrand room = new FitGrand(generator, chunk, fit, home);
        switch (role) {
        case LIVING -> room.living(true);
        case LOUNGE -> room.living(false);
        case DINING -> room.dining();
        case BEDROOM, STUDIO -> room.bedroom(best);
        case STUDY -> room.study();
        case WARDROBE -> room.wardrobe();
        default -> room.foyer();
        }
        fit.again().finish(() -> {
            Furniture.wallDecor(generator, chunk, dice, x1, x2, y, z1, z2);
            Furniture.curtains(chunk, dice, x1, x2, y, z1, z2);
        });
        return fit.again().keep();
    }

    // ---- a group of pieces, placed whole -----------------------------------------------------------------------

    private record Put(int x, int z, Material piece, BlockFace look, Material on, BlockFace onLook) {
    }

    /** Pieces that belong together, by where they are from a wall: {@code k} cells out from it, {@code t} along it. */
    private final class Group {
        final RoomFit.Spot at;
        final BlockFace out, along;
        final List<Put> puts = new ArrayList<>();
        final List<int[]> rug = new ArrayList<>();
        final List<int[]> used = new ArrayList<>(); // of these cells one must be free to walk to, and stays so
        double score;

        Group(RoomFit.Spot at) {
            this.at = at;
            out = at.front();
            along = out == BlockFace.NORTH || out == BlockFace.SOUTH ? BlockFace.EAST : BlockFace.SOUTH;
        }

        int[] cell(int k, int t) {
            return new int[] { at.x() + out.getModX() * (k - 1) + along.getModX() * t,
                    at.z() + out.getModZ() * (k - 1) + along.getModZ() * t };
        }

        Group put(int k, int t, Material piece, BlockFace look) {
            return put(k, t, piece, look, null, null);
        }

        Group put(int k, int t, Material piece, BlockFace look, Material on, BlockFace onLook) {
            int[] c = cell(k, t);
            puts.add(new Put(c[0], c[1], piece, look, on, onLook));
            return this;
        }

        Group rug(int k1, int k2, int t1, int t2) {
            for (int k = k1; k <= k2; k++)
                for (int t = t1; t <= t2; t++)
                    rug.add(cell(k, t));
            return this;
        }

        Group used(int k, int t) {
            used.add(cell(k, t));
            return this;
        }

        /** Whether the cells it stands in are free; fills in the floor cells it takes. Null: they are not. */
        private int[] cells() {
            List<Integer> floor = new ArrayList<>();
            for (Put p : puts)
                for (int[] c : lies(p)) {
                    if (c[0] < 0 || c[0] > 15 || c[2] < 0 || c[2] > 15)
                        return null;
                    if (c[1] > fit.y) {
                        if (!chunk.isEmpty(c[0], c[1], c[2]))
                            return null;
                        continue;
                    }
                    int f = RoomFit.at(c[0], c[2]);
                    if (floor.contains(f) || !fit.free(c[0], c[2]))
                        return null;
                    floor.add(f);
                }
            return floor.stream().mapToInt(Integer::intValue).toArray();
        }

        private int[][] lies(Put p) {
            return chunk.furnitureCells(p.x, fit.y, p.z, p.piece, FurnitureTags.facingFor(p.piece, p.look));
        }

        boolean place() {
            int[] floor = cells();
            if (floor == null)
                return false;
            java.util.Set<Integer> taking = new java.util.HashSet<>();
            for (int c : floor)
                taking.add(c);
            int[] way = null;
            for (int[] u : used)
                if (way == null && fit.walkable(u[0], u[1]) && !taking.contains(RoomFit.at(u[0], u[1])))
                    way = u;
            if (way == null && !used.isEmpty() || !fit.canTake(floor))
                return false;
            for (Put p : puts) {
                boolean stands = p.piece == Material.BARREL ? nightstand(p) : p.piece.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                        ? bed(p) : OfficeFitter.place(chunk, p.x, fit.y, p.z, p.piece, p.look);
                if (stands && p.on != null && chunk.isEmpty(p.x, fit.y + 1, p.z))
                    chunk.setFurniture(p.x, fit.y + 1, p.z, p.on, FurnitureTags.facingFor(p.on, p.onLook));
            }
            for (Put p : puts) // a run of a sofa or a table is joined once it is whole
                if (FurnitureTags.reconnects(p.piece))
                    chunk.reconnect(p.x, fit.y, p.z);
            fit.take(floor);
            if (way != null)
                fit.need(way[0], way[1]);
            for (int[] c : rug)
                if (fit.inside(c[0], c[1]) && fit.walkable(c[0], c[1]) && chunk.isEmpty(c[0], fit.y, c[1])
                        && !chunk.isBesideDoor(c[0], fit.y, c[1]))
                    chunk.setBlock(c[0], fit.y, c[1], style.carpet);
            return true;
        }

        private boolean nightstand(Put p) {
            chunk.setChest(generator, p.x, fit.y, p.z, p.look, odds, generator.lootProvider,
                    LootProvider.LootLocation.NIGHTSTAND, Material.BARREL);
            return true;
        }

        /** A vanilla bed by its foot, the head behind it. */
        private boolean bed(Put p) {
            int hx = p.x - p.look.getModX(), hz = p.z - p.look.getModZ();
            chunk.setBed(Math.min(p.x, hx), fit.y, Math.min(p.z, hz), p.piece, p.look);
            return true;
        }
    }

    /** The best of these that can stand here. */
    private boolean best(List<Group> groups) {
        groups.sort((a, b) -> Double.compare(b.score, a.score));
        for (Group g : groups)
            if (g.place())
                return true;
        return false;
    }

    /** How far from the middle of the room along its wall a place is, in cells. */
    private double off(Group g, double t) {
        double x = g.at.x() + g.along.getModX() * t, z = g.at.z() + g.along.getModZ() * t;
        return g.along.getModX() != 0 ? Math.abs(x - (fit.x1 + fit.x2) / 2.0) : Math.abs(z - (fit.z1 + fit.z2) / 2.0);
    }

    private boolean window(RoomFit.Spot s) {
        int x = s.x() + s.wall().getModX(), z = s.z() + s.wall().getModZ();
        return x >= 0 && x < 16 && z >= 0 && z < 16 && chunk.isGlass(x, fit.y + 1, z);
    }

    private boolean solid(Group g, int k, int t) {
        int[] c = g.cell(k, t);
        return c[0] >= 0 && c[0] < 16 && c[1] >= 0 && c[1] < 16 ? !chunk.isEmpty(c[0], fit.y, c[1])
                : c[0] == fit.x1 || c[0] == fit.x2 || c[1] == fit.z1 || c[1] == fit.z2;
    }

    // ---- the rooms ---------------------------------------------------------------------------------------------

    /** Somewhere to sit: a sofa across from the television with a low table between, a chair at its side; then books, a plant. */
    private void living(boolean first) {
        List<Group> groups = new ArrayList<>();
        Material low = style.table;
        for (RoomFit.Spot s : fit.spots())
            for (int k = 4; k <= 6; k++)
                for (int wide = 2; wide <= 3; wide++)
                    for (int seat = -1; seat <= 1; seat++) {
                        Group g = new Group(s);
                        int t0 = wide == 3 ? -1 : 0, t1 = 1;
                        if (first && style.tv != null)
                            g.put(1, 0, style.drawer != null ? style.drawer : Material.SMOOTH_QUARTZ, g.out, style.tv, g.out);
                        else
                            g.put(1, 0, style.shelf, g.out);
                        g.put(k - 1, 0, low, g.out);
                        for (int t = t0; t <= t1; t++)
                            g.put(k, t, style.sofa, g.at.wall());
                        if (seat != 0) // a chair at one side of the table, looking across it
                            g.put(k - 1, seat < 0 ? t0 - 1 : t1 + 1, style.sofa, seat < 0 ? g.along : g.along.getOppositeFace());
                        g.used(k - 1, 1).used(k - 1, -1);
                        g.rug(2, k - 1, Math.min(t0, -1), 1);
                        g.score = wide * 3 + (seat != 0 ? 3 : 0) + (window(s) ? -5 : 0) + (solid(g, k + 1, 0) ? 5 : 0) - off(g, 0.5) * 1.5
                                - Math.abs(k - 5) * 0.5 + odds.getRandomDouble();
                        groups.add(g);
                    }
        if (!best(groups)) { // no depth for that: a sofa along a wall
            groups.clear();
            for (RoomFit.Spot s : fit.spots())
                for (int wide = 1; wide <= 3; wide++) {
                    Group g = new Group(s);
                    for (int t = 0; t < wide; t++)
                        g.put(1, t, style.sofa, g.out).used(2, t);
                    g.score = wide * 3 - off(g, (wide - 1) / 2.0) + odds.getRandomDouble();
                    groups.add(g);
                }
            best(groups);
        }
        if (fit.floor() >= 20)
            along(style.shelf, first ? 2 : 3);
        corners(fit.floor() >= 24 ? 2 : 1, true);
    }

    /** A table for as many as the room will seat, a chair at every place. */
    private void dining() {
        List<Group> groups = new ArrayList<>();
        for (int x = Math.max(0, fit.x1 + 1); x <= Math.min(15, fit.x2 - 1); x++)
            for (int z = Math.max(0, fit.z1 + 1); z <= Math.min(15, fit.z2 - 1); z++)
                for (BlockFace wall : new BlockFace[] { BlockFace.NORTH, BlockFace.WEST })
                    for (int cells = 2; cells <= 4; cells++)
                        for (int heads = 0; heads <= 2; heads++) {
                            Group g = new Group(new RoomFit.Spot(x, z, wall));
                            for (int t = 0; t < cells; t++) {
                                g.put(1, t, style.table, g.out);
                                g.put(0, t, style.chair, g.out);
                                g.put(2, t, style.chair, g.out.getOppositeFace());
                                g.used(3, t).used(-1, t);
                            }
                            if (heads >= 1)
                                g.put(1, -1, style.chair, g.along);
                            if (heads == 2)
                                g.put(1, cells, style.chair, g.along.getOppositeFace());
                            double mx = x + g.along.getModX() * (cells - 1) / 2.0, mz = z + g.along.getModZ() * (cells - 1) / 2.0;
                            g.score = cells * 4 + heads * 1.5 - 2 * (Math.abs(mx - (fit.x1 + fit.x2) / 2.0) + Math.abs(mz - (fit.z1 + fit.z2) / 2.0));
                            groups.add(g);
                        }
        groups.sort((a, b) -> Double.compare(b.score, a.score));
        for (Group g : groups)
            if (g.place()) {
                Put middle = g.puts.get(3 * ((g.puts.size() / 3 - 1) / 2));
                Material dish = FurnitureTags.pick(FurnitureTags.FEAST, odds);
                if (dish != null && chunk.isEmpty(middle.x, fit.y + 1, middle.z) && chunk.isSturdyTop(middle.x, fit.y, middle.z))
                    chunk.setFurniture(middle.x, fit.y + 1, middle.z, dish, FurnitureTags.facingFor(dish, g.out));
                break;
            }
        if (style.drawer != null)
            along(style.drawer, 2);
        corners(1, false);
    }

    /** A bed for two with a night table at each side, its head to a wall; wardrobes; in the best one a desk to dress at. */
    private void bedroom(boolean master) {
        Material night = or(style.drawer, Material.BARREL);
        List<Group> groups = new ArrayList<>();
        for (RoomFit.Spot s : fit.spots())
            for (int beds = 1; beds <= 2; beds++)
                for (int tables = 0; tables <= 2; tables++) {
                    Group g = new Group(s);
                    for (int t = 0; t < beds; t++)
                        bed(g, t);
                    if (tables >= 1)
                        g.put(1, beds, night, g.out, style.lamp, g.out);
                    if (tables == 2)
                        g.put(1, -1, night, g.out, style.lamp, g.out);
                    for (int t = 0; t < beds; t++)
                        g.used(3, t);
                    g.used(2, -1).used(2, beds);
                    g.rug(3, 3, tables == 2 ? -1 : 0, tables >= 1 ? beds : beds - 1);
                    g.score = beds * 8 + tables * 4 - off(g, (beds - 1) / 2.0) + (window(s) ? -3 : 0) + fit.fromDoor(s.x(), s.z()) * 0.6
                            + odds.getRandomDouble();
                    groups.add(g);
                }
        best(groups);
        if (style.wardrobe != null)
            along(style.wardrobe, master ? 2 : 1);
        else
            along(Material.CHEST, 1);
        if (master && fit.floor() >= 18)
            desk(false);
        corners(master ? 2 : 1, true);
    }

    private void bed(Group g, int t) {
        // the pool's beds stand by their foot, two cells out from the wall
        g.put(2, t, style.bed, g.out);
    }

    /** A desk that looks into the room, its chair between it and the wall; books along another wall. */
    private void study() {
        if (!desk(true))
            desk(false);
        along(style.shelf, Math.max(2, fit.floor() / 5));
        List<Group> groups = new ArrayList<>();
        for (RoomFit.Spot s : fit.spots())
            if (fit.walls(s.x(), s.z()) >= 2) {
                Group g = new Group(s);
                g.put(1, 0, style.sofa, g.out).used(2, 0);
                g.score = fit.fromDoor(s.x(), s.z());
                groups.add(g);
            }
        best(groups);
        corners(1, true);
    }

    private boolean desk(boolean free) {
        List<Group> groups = new ArrayList<>();
        for (RoomFit.Spot s : fit.spots())
            for (int wide = 1; wide <= 2; wide++) {
                Group g = new Group(s);
                int at = free ? 2 : 1, chair = free ? 1 : 2;
                for (int t = 0; t < wide; t++)
                    g.put(at, t, style.desk, free ? g.at.wall() : g.out, t == 0 ? style.computer : null, free ? g.at.wall() : g.out);
                g.put(chair, 0, style.chair, free ? g.out : g.at.wall());
                if (free)
                    g.used(1, -1).used(1, 1);
                else
                    g.used(3, 0).used(2, 1).used(2, -1);
                g.score = wide * 4 - off(g, (wide - 1) / 2.0) + (free ? fit.fromDoor(s.x(), s.z()) * 0.5 : 0) + (window(s) ? free ? 2 : 1 : 0)
                        + odds.getRandomDouble();
                groups.add(g);
            }
        return best(groups);
    }

    /** Wardrobes and drawers round the walls, room to stand between them. */
    private void wardrobe() {
        Material tall = or(style.wardrobe, Material.CHEST);
        along(tall, Math.max(1, fit.floor() / 4));
        if (style.drawer != null)
            along(style.drawer, Math.max(1, fit.floor() / 5));
        for (int x = Math.max(0, fit.x1 + 1); x <= Math.min(15, fit.x2 - 1); x++)
            for (int z = Math.max(0, fit.z1 + 1); z <= Math.min(15, fit.z2 - 1); z++)
                carpet(x, z);
    }

    /** Inside the front door: a chest of drawers with a lamp on it, a runner down the floor, a plant. */
    private void foyer() {
        List<Group> groups = new ArrayList<>();
        for (RoomFit.Spot s : fit.spots()) {
            Group g = new Group(s);
            g.put(1, 0, or(style.drawer, Material.SMOOTH_QUARTZ), g.out, or(style.lamp, Material.POTTED_FERN), g.out).used(2, 0);
            g.score = -off(g, 0) + (window(s) ? -2 : 0) + odds.getRandomDouble();
            groups.add(g);
        }
        best(groups);
        corners(1, false);
        for (int x = Math.max(0, fit.x1 + 1); x <= Math.min(15, fit.x2 - 1); x++)
            for (int z = Math.max(0, fit.z1 + 1); z <= Math.min(15, fit.z2 - 1); z++)
                if (Furniture.keptClear(x, z))
                    carpet(x, z);
    }

    private void carpet(int x, int z) {
        if (fit.walkable(x, z) && chunk.isEmpty(x, fit.y, z) && !chunk.isBesideDoor(x, fit.y, z))
            chunk.setBlock(x, fit.y, z, style.carpet);
    }

    // ---- what stands along the walls ---------------------------------------------------------------------------

    /** Up to so many of a piece side by side along one wall, under no window. */
    private void along(Material piece, int many) {
        int wide = FurnitureTags.footprint(piece).width();
        List<RoomFit.Spot> spots = fit.spots();
        for (int most = many; most >= 1; most--) {
            List<Group> groups = new ArrayList<>();
            for (RoomFit.Spot s : spots) {
                Group g = new Group(s);
                boolean backed = true;
                for (int i = 0; i < most * wide && backed; i++) {
                    int[] c = g.cell(1, i);
                    backed = fit.wall(c[0], c[1], s.wall()) && !window(new RoomFit.Spot(c[0], c[1], s.wall()));
                }
                if (!backed)
                    continue;
                // a wide piece runs to the right of one who looks at it: east on a north wall, west on a south one
                boolean right = s.wall() == BlockFace.NORTH || s.wall() == BlockFace.EAST;
                for (int i = 0; i < most; i++)
                    g.put(1, right ? i * wide : i * wide + wide - 1, piece, g.out);
                for (int i = 0; i < most * wide; i++)
                    g.used(2, i);
                g.score = fit.walls(s.x(), s.z()) * 2 + fit.fromDoor(s.x(), s.z()) * 0.3 + odds.getRandomDouble();
                groups.add(g);
            }
            if (best(groups))
                return;
        }
    }

    /** A plant, and a lamp that stands on the floor, in corners nothing else has. */
    private void corners(int many, boolean lamp) {
        for (RoomFit.Spot s : fit.spots()) {
            if (many <= 0)
                return;
            if (fit.walls(s.x(), s.z()) < 2 || !fit.free(s.x(), s.z()) || !fit.canTake(RoomFit.at(s.x(), s.z())))
                continue;
            if (lamp && many == 1)
                Furniture.floorLamp(chunk, odds, s.x(), fit.y, s.z());
            else
                Furniture.pottedPlant(chunk, odds, s.x(), fit.y, s.z());
            fit.take(RoomFit.at(s.x(), s.z()));
            many--;
        }
    }
}
