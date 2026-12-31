package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * A bathroom fitted out by its size (8.2, in worlds made with it; settings {@code treasures.interiors.bathrooms}).
 *
 * <p>The owner, 2026-12-28: "a 2 block tall shower, sink and bath to use in bathrooms. use shower if small room.
 * bath for mid - and both if large. Towel racks, bathroom cabinet to go over sink." So: always a toilet, and a
 * basin where there is room; a shower in a small room, a bath in a middling one, both in a large one; a cabinet on
 * the wall in the cell above the basin; a towel rack on a free piece of wall, beside the bath or the shower where
 * it can be. Every piece stands against a wall with the cell it is used from kept free, and none is placed where
 * it would shut off a part of the room ({@link RoomFit}).
 *
 * <p>Each piece comes from its pool and, with the pool empty, is built of vanilla blocks:
 * <ul>
 * <li>toilet: {@code furniture/toilet}; else the quartz bowl with a trapdoor seat (and in a room with a bath, its
 * cistern behind it);
 * <li>basin: {@code furniture/basin}, then {@code furniture/sink}; else a cauldron;
 * <li>cabinet: {@code furniture/bathroom_cabinet}; else an iron trapdoor stood open against the wall, which reads
 * as a mirror;
 * <li>bath: {@code furniture/bath}; else two cauldrons of water side by side;
 * <li>shower: {@code furniture/shower} (two tall: the upper half is the piece's own {@code layout}); else an iron
 * pressure plate for the drain, a tripwire hook on the wall over it for the tap and an iron trapdoor under the
 * ceiling for the head;
 * <li>towel rack: {@code furniture/towel_rack}; else a white banner on the wall.
 * </ul>
 * What is picked and where is the room's own (a dice seeded by the place), so nothing here moves the lot's dice.
 */
public final class FitBathroom {

    private FitBathroom() {}

    private static final Material WATER_CAULDRON = Material.of(net.minecraft.world.level.block.Blocks.WATER_CAULDRON);
    private static final Material TOWEL = Material.of(net.minecraft.world.level.block.Blocks.WALL_BANNER.pick(net.minecraft.world.item.DyeColor.WHITE));
    private static final Material QUARTZ = Material.of(net.minecraft.world.level.block.Blocks.QUARTZ_BLOCK);
    private static final Material BUTTON = Material.of(net.minecraft.world.level.block.Blocks.BIRCH_BUTTON);

    /** Whether bathrooms are fitted out by size here: a world made with 8.2 or later, the setting on. */
    public static boolean fits(CityWorldGenerator generator) {
        return generator.flatWalls && generator.getSettings().interiors.bathrooms().fitted();
    }

    /**
     * Fits out the bathroom between these walls. {@code edgeWalls}: a wall past the chunk's edge is there (see
     * {@link RoomFit}). {@code laundry}: the home has no washing machine yet, so this room may take one.
     * {@code odds} is the lot's, used only for the accents every room is given last. Returns the cells (x * 16 + z)
     * that must stay clear from now on.
     */
    public static boolean[] furnish(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int x1, int x2, int y,
            int z1, int z2, boolean edgeWalls, boolean laundry) {
        var set = generator.getSettings().interiors.bathrooms();
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, edgeWalls);
        Odds own = new Odds(me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(generator.getWorldSeed(), 0x62617468L,
                chunk.getBlockX(Math.max(0, x1 + 1)), y, chunk.getBlockZ(Math.max(0, z1 + 1))));
        int floor = (x2 - x1 - 1) * (z2 - z1 - 1);
        boolean wantBath = floor >= set.bath(), wantShower = !wantBath || floor >= set.both();

        List<int[]> wet = new ArrayList<>(); // the cells of the bath and the shower: a towel hangs by them
        int[] toilet = toilet(fit, own, wantBath);
        if (wantBath && !bath(fit, own, wet))
            wantShower = true; // no two cells along a wall: a shower then
        if (wantShower)
            shower(fit, own, wet, toilet);
        int[] basin = basin(fit, own, set.cabinet());
        if (own.playOdds(set.towelRack()))
            towel(fit, own, wet, basin);
        if (laundry && wantBath && FurnitureTags.has(FurnitureTags.WASHER) && own.playOdds(set.laundry())) {
            Material washer = FurnitureTags.pick(FurnitureTags.WASHER, own);
            if (washer != null)
                for (RoomFit.Spot spot : shuffled(fit.spots(), own))
                    if (fit.stand(spot.x(), spot.z(), washer, spot.front())) {
                        // the dryer on top of it, where there is one and room for it
                        Material dryer = FurnitureTags.pick(FurnitureTags.DRYER, own, 1, 1, 1);
                        if (dryer != null && FurnitureTags.footprint(washer).height() == 1
                                && fit.hangs(spot.x(), y + 1, spot.z(), spot.wall()))
                            chunk.setFurniture(spot.x(), y + 1, spot.z(), dryer,
                                    FurnitureTags.facingFor(dryer, spot.front()));
                        break;
                    }
        }
        // the accents and the wall piece every room has, where they shut nothing off
        fit.finish(() -> Furniture.accentRoom(generator, chunk, odds, Math.max(0, x1 + 1), y, Math.max(0, z1 + 1),
                Math.min(15, x2 - 1) - Math.max(0, x1 + 1) + 1, Math.min(15, z2 - 1) - Math.max(0, z1 + 1) + 1));
        fit.again().finish(() -> Furniture.wallDecor(generator, chunk, odds, x1, x2, y, z1, z2));
        return fit.again().keep();
    }

    static <T> List<T> shuffled(List<T> list, Odds own) {
        List<T> out = new ArrayList<>(list);
        for (int i = out.size() - 1; i > 0; i--) {
            int j = own.getRandomInt(i + 1);
            T t = out.get(i);
            out.set(i, out.get(j));
            out.set(j, t);
        }
        return out;
    }

    /** The toilet, as far from the door as the room allows; its cell, or null. */
    private static int[] toilet(RoomFit fit, Odds own, boolean roomy) {
        // two deep: a toilet whose cistern is a block of its own stands a cell off the wall with it behind
        Material piece = FurnitureTags.pick(FurnitureTags.TOILET, own, 1, 2, 2);
        List<RoomFit.Spot> spots = shuffled(fit.spots(), own);
        spots.sort((a, b) -> 2 * (score(fit, b) - score(fit, a)) + idle(fit, b) - idle(fit, a));
        for (RoomFit.Spot spot : spots) {
            int x = spot.x(), z = spot.z(), y = fit.y;
            BlockFace front = spot.front();
            if (piece != null) {
                if (fit.stand(x, z, piece, front))
                    return new int[] { x, z };
                continue;
            }
            int bx = x + front.getModX(), bz = z + front.getModZ();
            // the community's build: a cistern two high against the wall, the bowl in front of it under a flat
            // seat, a flush on the cistern's side. In a small room the bowl stands against the wall alone.
            if (roomy && fit.free(bx, bz) && fit.walkable(bx + front.getModX(), bz + front.getModZ())
                    && fit.chunk.isEmpty(x, y + 1, z) && fit.canTake(RoomFit.at(x, z), RoomFit.at(bx, bz))) {
                fit.chunk.setStairUpsideDown(x, y, z, Material.QUARTZ_STAIRS, front);
                fit.chunk.setBlock(x, y + 1, z, QUARTZ);
                fit.chunk.setStairUpsideDown(bx, y, bz, Material.QUARTZ_STAIRS, spot.wall());
                fit.chunk.setBlock(bx, y + 1, bz, Material.BIRCH_TRAPDOOR);
                fit.take(RoomFit.at(x, z), RoomFit.at(bx, bz));
                fit.need(bx + front.getModX(), bz + front.getModZ());
                for (BlockFace side : RoomFit.SIDES) {
                    int sx = x + side.getModX(), sz = z + side.getModZ();
                    if (side != front && side != spot.wall() && fit.inside(sx, sz) && fit.chunk.isEmpty(sx, y + 1, sz)) {
                        fit.chunk.setWallButton(sx, y + 1, sz, BUTTON, side);
                        break;
                    }
                }
                return new int[] { bx, bz };
            }
            if (fit.walkable(bx, bz) && fit.canTake(RoomFit.at(x, z))) {
                fit.chunk.setStairUpsideDown(x, y, z, Material.QUARTZ_STAIRS, spot.wall());
                fit.chunk.setBlock(x, y + 1, z, Material.BIRCH_TRAPDOOR);
                fit.take(RoomFit.at(x, z));
                fit.need(bx, bz);
                return new int[] { x, z };
            }
        }
        return null;
    }

    /**
     * 1 where a piece here is used from a cell nothing could stand in anyway (the way in): of two sides a corner cell
     * can face, the one that costs no floor. A toilet faced down a room two by two took the shower's cell (2026-12-28).
     */
    private static int idle(RoomFit fit, RoomFit.Spot spot) {
        int ux = spot.x() + spot.front().getModX(), uz = spot.z() + spot.front().getModZ();
        return fit.walkable(ux, uz) && !fit.free(ux, uz) ? 1 : 0;
    }

    private static int score(RoomFit fit, RoomFit.Spot spot) {
        return fit.fromDoor(spot.x(), spot.z()) * 2 + fit.walls(spot.x(), spot.z());
    }

    /** The bath: two cells along a wall, in a corner and away from the door where it can be. */
    private static boolean bath(RoomFit fit, Odds own, List<int[]> wet) {
        Material piece = FurnitureTags.pick(FurnitureTags.BATH, own, 1, 2, 1); // baths are two long
        record Lie(RoomFit.Spot spot, BlockFace along, int score) {
        }
        List<Lie> lies = new ArrayList<>();
        for (RoomFit.Spot spot : shuffled(fit.spots(), own))
            for (BlockFace along : RoomFit.SIDES) {
                if (along == spot.wall() || along == spot.front())
                    continue;
                int ox = spot.x() + along.getModX(), oz = spot.z() + along.getModZ();
                if (!fit.free(ox, oz) || !fit.wall(ox, oz, spot.wall()))
                    continue;
                lies.add(new Lie(spot, along, fit.fromDoor(spot.x(), spot.z()) + fit.fromDoor(ox, oz)
                        + 3 * (fit.walls(spot.x(), spot.z()) + fit.walls(ox, oz))));
            }
        lies.sort((a, b) -> b.score() - a.score());
        for (Lie lie : lies) {
            int x = lie.spot().x(), z = lie.spot().z(), ox = x + lie.along().getModX(), oz = z + lie.along().getModZ();
            BlockFace front = lie.spot().front();
            if (piece != null) {
                // a bath two cells deep lies along the wall, whichever way its facing has to point for that (the
                // bed's contract); any other fronts the room
                BlockFace facing = FurnitureTags.facingFor(piece, front);
                if (FurnitureTags.footprint(piece).depth() == 2)
                    for (BlockFace way : new BlockFace[] { lie.along(), lie.along().getOppositeFace() }) {
                        int[][] cells = fit.chunk.furnitureCells(x, fit.y, z, piece, way);
                        if (cells.length == 2 && cells[1][0] == ox && cells[1][2] == oz)
                            facing = way;
                    }
                if (fit.stand(x, z, piece, facing, front)) {
                    wet.add(new int[] { x, z });
                    wet.add(new int[] { ox, oz });
                    return true;
                }
                continue;
            }
            int ux = -1, uz = -1;
            for (int[] c : new int[][] { { x, z }, { ox, oz } })
                if (ux < 0 && fit.walkable(c[0] + front.getModX(), c[1] + front.getModZ())) {
                    ux = c[0] + front.getModX();
                    uz = c[1] + front.getModZ();
                }
            if (ux < 0 || !fit.canTake(RoomFit.at(x, z), RoomFit.at(ox, oz)))
                continue;
            fit.chunk.setBlock(x, fit.y, z, WATER_CAULDRON, null, "level", "3");
            fit.chunk.setBlock(ox, fit.y, oz, WATER_CAULDRON, null, "level", "3");
            fit.take(RoomFit.at(x, z), RoomFit.at(ox, oz));
            fit.need(ux, uz);
            mat(fit, own, ux, uz);
            wet.add(new int[] { x, z });
            wet.add(new int[] { ox, oz });
            return true;
        }
        return false;
    }

    /** The shower: in a corner where there is one, away from the door, not beside the toilet if that can be helped. */
    private static void shower(RoomFit fit, Odds own, List<int[]> wet, int[] toilet) {
        Material piece = FurnitureTags.pick(FurnitureTags.SHOWER, own, 1, 1, 3);
        List<RoomFit.Spot> spots = shuffled(fit.spots(), own);
        spots.sort((a, b) -> 2 * (showerScore(fit, b, toilet, piece == null) - showerScore(fit, a, toilet, piece == null))
                + idle(fit, b) - idle(fit, a));
        for (RoomFit.Spot spot : spots) {
            int x = spot.x(), z = spot.z(), y = fit.y;
            BlockFace front = spot.front();
            if (piece != null) {
                if (FurnitureTags.footprint(piece).height() <= fit.headroom(x, z, 3) && fit.stand(x, z, piece, front)) {
                    wet.add(new int[] { x, z });
                    return;
                }
                continue;
            }
            int ux = x + front.getModX(), uz = z + front.getModZ();
            if (!fit.walkable(ux, uz) || !fit.canTake(RoomFit.at(x, z)))
                continue;
            fit.chunk.setBlock(x, y, z, Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
            if (fit.hangs(x, y + 1, z, spot.wall()))
                fit.chunk.setBlock(x, y + 1, z, Material.TRIPWIRE_HOOK, front);
            if (fit.chunk.isEmpty(x, y + 2, z) && !fit.chunk.isEmpty(x, y + 3, z))
                fit.chunk.setBlock(x, y + 2, z, Material.IRON_TRAPDOOR, front, "half", "top");
            fit.take(RoomFit.at(x, z));
            fit.need(ux, uz);
            mat(fit, own, ux, uz);
            wet.add(new int[] { x, z });
            return;
        }
    }

    private static int showerScore(RoomFit fit, RoomFit.Spot spot, int[] toilet, boolean vanilla) {
        int s = fit.walls(spot.x(), spot.z()) * 3 + fit.fromDoor(spot.x(), spot.z());
        if (toilet != null && Math.abs(toilet[0] - spot.x()) + Math.abs(toilet[1] - spot.z()) == 1)
            s -= 2;
        // the vanilla one has its tap on the wall behind it: a wall that can be hung on
        if (vanilla && fit.hangs(spot.x(), fit.y + 1, spot.z(), spot.wall()))
            s += 4;
        return s;
    }

    /** The basin, on a wall a cabinet can hang on where there is one, nearer the door than the rest; its cell. */
    private static int[] basin(RoomFit fit, Odds own, double cabinetOdds) {
        Material piece = FurnitureTags.pick(FurnitureTags.BASIN, own, 1, 1, 1);
        if (piece == null)
            piece = FurnitureTags.pick(FurnitureTags.SINK, own, 1, 1, 1);
        if (piece == null)
            piece = FurnitureTags.pick(FurnitureTags.BASIN, own);
        if (piece == null)
            piece = FurnitureTags.pick(FurnitureTags.SINK, own);
        boolean cabinet = own.playOdds(cabinetOdds);
        Material cupboard = FurnitureTags.pick(FurnitureTags.BATHROOM_CABINET, own, 1, 1, 1);
        List<RoomFit.Spot> spots = shuffled(fit.spots(), own);
        spots.sort((a, b) -> 2 * (basinScore(fit, b) - basinScore(fit, a)) + idle(fit, b) - idle(fit, a));
        for (RoomFit.Spot spot : spots) {
            int x = spot.x(), z = spot.z(), y = fit.y;
            BlockFace front = spot.front();
            if (piece != null) {
                if (!fit.stand(x, z, piece, front))
                    continue;
            } else {
                int ux = x + front.getModX(), uz = z + front.getModZ();
                if (!fit.walkable(ux, uz) || !fit.canTake(RoomFit.at(x, z)))
                    continue;
                fit.chunk.setBlock(x, y, z, Material.CAULDRON);
                fit.take(RoomFit.at(x, z));
                fit.need(ux, uz);
            }
            // the cabinet: in the cell above the basin, on the wall behind it
            if (cabinet && fit.hangs(x, y + 1, z, spot.wall())) {
                if (cupboard != null)
                    fit.chunk.setFurniture(x, y + 1, z, cupboard, FurnitureTags.facingFor(cupboard, front));
                else
                    fit.chunk.setOpenTrapdoor(x, y + 1, z, Material.IRON_TRAPDOOR, front);
            }
            return new int[] { x, z };
        }
        return null;
    }

    private static int basinScore(RoomFit fit, RoomFit.Spot spot) {
        return (fit.hangs(spot.x(), fit.y + 1, spot.z(), spot.wall()) ? 20 : 0) - fit.fromDoor(spot.x(), spot.z());
    }

    /**
     * The towel rack: on a real wall at head height over floor that is free, beside the bath or the shower where
     * it can be, else beside the basin, else anywhere. A rack with a body (not a thin thing on the wall) takes the
     * cell it hangs over, and so goes only where that shuts nothing off.
     */
    private static void towel(RoomFit fit, Odds own, List<int[]> wet, int[] basin) {
        Material piece = FurnitureTags.pick(FurnitureTags.TOWEL_RACK, own, 1, 1, 1);
        boolean thin = piece == null || RoomFit.slim(piece);
        int y = fit.y, best = Integer.MIN_VALUE;
        int[] at = null;
        BlockFace wall = null;
        List<int[]> cells = new ArrayList<>();
        for (int x = Math.max(0, fit.x1 + 1); x <= Math.min(15, fit.x2 - 1); x++)
            for (int z = Math.max(0, fit.z1 + 1); z <= Math.min(15, fit.z2 - 1); z++)
                cells.add(new int[] { x, z });
        for (int[] c : shuffled(cells, own))
            for (BlockFace side : RoomFit.SIDES) {
                int x = c[0], z = c[1];
                if (!fit.walkable(x, z) || !fit.hangs(x, y + 1, z, side) || fit.chunk.isBesideDoor(x, y, z))
                    continue;
                if (!thin && (fit.needed(x, z) || Furniture.keptClear(x, z) || !fit.canTake(RoomFit.at(x, z))))
                    continue;
                int s = fit.needed(x, z) ? -1 : 0;
                for (int[] w : wet)
                    if (Math.abs(w[0] - x) + Math.abs(w[1] - z) == 1)
                        s += 6;
                if (basin != null && Math.abs(basin[0] - x) + Math.abs(basin[1] - z) == 1)
                    s += 2;
                if (s > best) {
                    best = s;
                    at = c;
                    wall = side;
                }
            }
        if (at == null)
            return;
        BlockFace front = wall.getOppositeFace();
        if (piece != null) {
            if (fit.chunk.setFurniture(at[0], y + 1, at[1], piece, FurnitureTags.facingFor(piece, front)) && !thin)
                fit.take(RoomFit.at(at[0], at[1]));
        } else
            fit.chunk.setBlock(at[0], y + 1, at[1], TOWEL, front);
    }

    /** A mat on the floor where one steps out of the bath or the shower. */
    private static void mat(RoomFit fit, Odds own, int x, int z) {
        if (fit.chunk.isEmpty(x, fit.y, z))
            fit.chunk.setBlock(x, fit.y, z, own.flipCoin() ? Material.WHITE_CARPET : Material.LIGHT_BLUE_CARPET);
    }
}
