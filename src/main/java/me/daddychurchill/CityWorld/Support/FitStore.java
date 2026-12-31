package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * A place for keeping things (8.2, in worlds made with it): a storey of a block of flats too small even for a studio
 * ({@link FlatPlan#storage}), and the store room off a floor's hall. Settings {@code treasures.interiors.flats.storage}.
 *
 * <p>The owner, 2026-12-28: "When the tapered buildinings get too small for even studios - put storage areas in -
 * crates etc so it has a purpose." Along the walls, in runs of two to four cells of a kind: boxes stacked one to
 * three high and racks (a box under a shelf or two); on a whole storage floor also the caretaker's corner (the lowest such floor of
 * a building) and the boiler (its top floor). Nothing is put where it would shut a part of the floor off
 * ({@link RoomFit}), and the way round the stairwell is the plan's to keep.
 *
 * <p>Boxes are {@code furniture/crate}, with barrels, chests and plain wooden cases among them; racks are
 * {@code furniture/shelf}, else slabs. A few of the boxes ({@code loot}) and racks hold the storage shed's loot;
 * the other containers get what every container of the building does (Support/ContainerLoot).
 */
public final class FitStore {

    private FitStore() {}

    private static final Material CASE = Material.of(net.minecraft.world.level.block.Blocks.NOTE_BLOCK);

    /** What stands on a rack nobody will find anything in: the things that end up in a storeroom. */
    private static final net.minecraft.world.item.Item[] GOODS = { net.minecraft.world.item.Items.FLOWER_POT,
            net.minecraft.world.item.Items.GLASS_BOTTLE, net.minecraft.world.item.Items.BRICK,
            net.minecraft.world.item.Items.PAPER, net.minecraft.world.item.Items.BOWL,
            net.minecraft.world.item.Items.STRING, net.minecraft.world.item.Items.CANDLE,
            net.minecraft.world.item.Items.STICK, net.minecraft.world.item.Items.BOOK,
            net.minecraft.world.item.Items.LEATHER };
    private static final net.minecraft.world.item.Item[] TOOLS = { net.minecraft.world.item.Items.SHEARS,
            net.minecraft.world.item.Items.WOODEN_SHOVEL, net.minecraft.world.item.Items.BRUSH,
            net.minecraft.world.item.Items.STRING, net.minecraft.world.item.Items.TORCH };

    /**
     * Fills the store between these walls. {@code edgeWalls}: a wall past the chunk's edge is there ({@link RoomFit}).
     * {@code caretaker}, {@code boiler}: whether it has those corners too. Returns the cells (x * 16 + z) that must
     * stay clear from now on.
     */
    public static boolean[] furnish(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1,
            int z2, boolean edgeWalls, boolean caretaker, boolean boiler) {
        CityWorldSettingsData.Storage set = generator.getSettings().interiors.flats().storage();
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, edgeWalls);
        Odds own = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x73746F7265L, chunk.getBlockX(x1 + 1), y,
                chunk.getBlockZ(z1 + 1)));
        // the corners first: they want two walls and the cells either side
        List<int[]> corners = FitBathroom.shuffled(List.of(new int[] { x1 + 1, z1 + 1, 1, 1 },
                new int[] { x2 - 1, z1 + 1, -1, 1 }, new int[] { x1 + 1, z2 - 1, 1, -1 },
                new int[] { x2 - 1, z2 - 1, -1, -1 }), own);
        for (int[] c : corners) {
            boolean turned = own.flipCoin();
            if (boiler && (boiler(fit, c, turned) || boiler(fit, c, !turned)))
                boiler = false;
            else if (caretaker && (caretaker(fit, own, c, turned) || caretaker(fit, own, c, !turned)))
                caretaker = false;
        }
        fill(fit, own, set.fill(), set.loot());
        return fit.keep();
    }

    /** Boxes and racks along the walls, in runs, a cell left bare here and there. */
    private static void fill(RoomFit fit, Odds own, double fill, double loot) {
        Material shelf = FurnitureTags.pick(FurnitureTags.SHELF, own, 1, 1, 1); // one kind to a room
        int run = 0;
        boolean rack = false, bare = false;
        for (int[] c : round(fit)) {
            if (run-- <= 0) {
                run = 1 + own.getRandomInt(3); // of a kind: two to four cells
                rack = own.playOdds(0.4);
                bare = !own.playOdds(fill);
                if (bare)
                    run = own.getRandomInt(2);
            }
            int x = c[0], z = c[1];
            if (bare || !fit.free(x, z) || !fit.canTake(RoomFit.at(x, z)))
                continue;
            BlockFace wall = null;
            boolean reached = false;
            for (BlockFace side : RoomFit.SIDES) {
                if (fit.walkable(x + side.getModX(), z + side.getModZ()))
                    reached = true;
                if (fit.wall(x, z, side) && (wall == null || !fit.walkable(x - wall.getModX(), z - wall.getModZ())))
                    wall = side; // the one with the room in front of it, in a corner
            }
            if (wall == null || !reached)
                continue;
            fit.take(RoomFit.at(x, z));
            if (!rack || !rack(fit, own, x, z, wall, shelf, loot))
                stack(fit, own, x, z, wall.getOppositeFace(), loot);
        }
    }

    /** The cells along the walls of the room, in order round it. */
    private static List<int[]> round(RoomFit fit) {
        List<int[]> out = new ArrayList<>();
        int xa = fit.x1 + 1, xb = fit.x2 - 1, za = fit.z1 + 1, zb = fit.z2 - 1;
        for (int x = xa; x <= xb; x++)
            out.add(new int[] { x, za });
        for (int z = za + 1; z <= zb; z++)
            out.add(new int[] { xb, z });
        for (int x = xb - 1; x >= xa && zb > za; x--)
            out.add(new int[] { x, zb });
        for (int z = zb - 1; z > za && xb > xa; z--)
            out.add(new int[] { xa, z });
        return out;
    }

    /** Boxes one on another, a cell kept free under the ceiling. */
    private static void stack(RoomFit fit, Odds own, int x, int z, BlockFace front, double loot) {
        RealBlocks chunk = fit.chunk;
        int room = fit.headroom(x, z, 5), most = Math.max(1, Math.min(3, room - 1));
        int high = Math.min(most, 1 + (own.playOdds(0.6) ? 1 : 0) + (own.playOdds(0.35) ? 1 : 0));
        for (int i = 0; i < high; i++) {
            Material crate = own.playOdds(0.6) ? FurnitureTags.pick(FurnitureTags.CRATE, own, 1, 1, 1) : null;
            if (crate != null) {
                // (a low one, a parcel, carries nothing: it is the top of its stack)
                boolean low = SupportBlocks.isLowPiece(crate);
                if (chunk.setFurniture(x, fit.y + i, z, crate, FurnitureTags.facingFor(crate, front))) {
                    loot(fit, own, x, fit.y + i, z, loot);
                    if (low)
                        return;
                    continue;
                }
            }
            if (high == 1 && own.playOdds(0.35))
                chunk.setBlock(x, fit.y, z, Material.CHEST, front);
            else if (own.playOdds(0.3)) {
                chunk.setBlock(x, fit.y + i, z, CASE);
                continue; // nothing in it to find
            } else
                chunk.setBlock(x, fit.y + i, z, Material.BARREL, own.flipCoin() ? BlockFace.UP : front);
            loot(fit, own, x, fit.y + i, z, loot);
        }
    }

    /** The one box under a rack: a crate, else a plain case or a barrel. */
    private static void box(RoomFit fit, Odds own, int x, int z, BlockFace front, double loot) {
        Material crate = FurnitureTags.pick(FurnitureTags.CRATE, own, 1, 1, 1);
        if (crate != null && fit.chunk.setFurniture(x, fit.y, z, crate, FurnitureTags.facingFor(crate, front)))
            loot(fit, own, x, fit.y, z, loot);
        else if (own.flipCoin())
            fit.chunk.setBlock(x, fit.y, z, CASE); // nothing in it to find
        else {
            fit.chunk.setBlock(x, fit.y, z, Material.BARREL, front);
            loot(fit, own, x, fit.y, z, loot);
        }
    }

    private static void loot(RoomFit fit, Odds own, int x, int y, int z, double loot) {
        if (own.playOdds(loot))
            ContainerLoot.assignAt(fit.chunk, x, y, z, LootLocation.STORAGE_SHED, own);
    }

    /**
     * A box on the floor and a shelf on the wall over it, here and there another over that. False (and nothing done)
     * where the wall will not hold a shelf: a window. No more shelves than that: what stands on them is drawn piece by
     * piece, through the walls and to 64 blocks away, and a tower of flats has a store room on every floor (with three
     * full shelves to a rack, 1,800 stocked shelves were in reach of one group of towers and took near a third of a frame).
     */
    private static boolean rack(RoomFit fit, Odds own, int x, int z, BlockFace wall, Material shelf, double loot) {
        RealBlocks chunk = fit.chunk;
        if (!fit.hangs(x, fit.y, z, wall) || !fit.hangs(x, fit.y + 1, z, wall))
            return false;
        BlockFace front = wall.getOppositeFace();
        for (int i = 0; i < 3 && fit.hangs(x, fit.y + i, z, wall); i++) {
            int y = fit.y + i;
            if (shelf == null) {
                // no shelf block here (an older game, no mod): boards on the wall
                if (i < 2)
                    chunk.setBlock(x, y, z, Material.SPRUCE_SLAB,
                            net.minecraft.world.level.block.state.properties.SlabType.TOP);
                continue;
            }
            if (i == 0) {
                box(fit, own, x, z, front, loot);
                continue;
            }
            // (left out, not left bare: an empty one is filled later, with what every container of the building gets)
            if (i > 1 && !own.playOdds(0.25)
                    || !chunk.setFurniture(x, y, z, shelf, FurnitureTags.facingFor(shelf, front)))
                return true;
            if (own.playOdds(loot) && ContainerLoot.assignAt(chunk, x, y, z, LootLocation.STORAGE_SHED, own))
                continue;
            chunk.stockShelf(x, y, z, goods(own, GOODS), goods(own, GOODS), goods(own, GOODS));
        }
        return true;
    }

    private static net.minecraft.world.item.Item goods(Odds own, net.minecraft.world.item.Item[] of) {
        return own.playOdds(0.75) ? of[own.getRandomInt(of.length)] : null;
    }

    // a corner {x, z, the way into the room along x, along z} as three cells: itself and one along each wall
    private record Nook(int cx, int cz, int px, int pz, int qx, int qz, BlockFace toP, BlockFace toQ) {
        static Nook of(int[] c, boolean turned) {
            BlockFace alongX = c[2] > 0 ? BlockFace.EAST : BlockFace.WEST, alongZ = c[3] > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
            BlockFace p = turned ? alongZ : alongX, q = turned ? alongX : alongZ;
            return new Nook(c[0], c[1], c[0] + p.getModX(), c[1] + p.getModZ(), c[0] + q.getModX(), c[1] + q.getModZ(), p, q);
        }

        /** Whether its three cells are free, against walls, and can go without shutting anything off. */
        boolean fits(RoomFit fit) {
            return fit.free(cx, cz) && fit.free(px, pz) && fit.free(qx, qz)
                    && fit.wall(cx, cz, toP.getOppositeFace()) && fit.wall(cx, cz, toQ.getOppositeFace())
                    && fit.wall(px, pz, toQ.getOppositeFace()) && fit.wall(qx, qz, toP.getOppositeFace())
                    && fit.walkable(px + toQ.getModX(), pz + toQ.getModZ())
                    && fit.canTake(RoomFit.at(cx, cz), RoomFit.at(px, pz), RoomFit.at(qx, qz));
        }

        void take(RoomFit fit) {
            fit.take(RoomFit.at(cx, cz), RoomFit.at(px, pz), RoomFit.at(qx, qz));
            fit.need(px + toQ.getModX(), pz + toQ.getModZ()); // the cell both sides are got at from
        }
    }

    /** The caretaker's: a desk in the corner with a lamp, a chair at it, a workbench on the other wall, tools over it. */
    private static boolean caretaker(RoomFit fit, Odds own, int[] corner, boolean turned) {
        Nook n = Nook.of(corner, turned);
        if (!n.fits(fit))
            return false;
        n.take(fit);
        RealBlocks chunk = fit.chunk;
        int y = fit.y;
        Material desk = FurnitureTags.pick(FurnitureTags.DESK, own, 1, 1, 1);
        if (desk != null)
            chunk.setFurniture(n.cx, y, n.cz, desk, FurnitureTags.facingFor(desk, n.toP));
        else
            chunk.setStairUpsideDown(n.cx, y, n.cz, Material.SPRUCE_STAIRS, n.toP.getOppositeFace());
        if (chunk.isEmpty(n.cx, y + 1, n.cz) && chunk.isSturdyTop(n.cx, y, n.cz))
            chunk.setBlock(n.cx, y + 1, n.cz, Material.LANTERN);
        Material chair = FurnitureTags.pick(FurnitureTags.CHAIR, own, 1, 1, 2);
        if (chair != null)
            chunk.setFurniture(n.px, y, n.pz, chair, FurnitureTags.facingFor(chair, n.toP.getOppositeFace()));
        else // (a stair's facing is its back)
            chunk.setBlock(n.px, y, n.pz, Material.SPRUCE_STAIRS, n.toP);
        Material bench = FurnitureTags.pick(FurnitureTags.WORKBENCH, own, 1, 1, 1);
        if (bench != null)
            chunk.setFurniture(n.qx, y, n.qz, bench, FurnitureTags.facingFor(bench, n.toP));
        else
            chunk.setBlock(n.qx, y, n.qz, own.flipCoin() ? Material.CRAFTING_TABLE : Material.SMITHING_TABLE);
        BlockFace wall = n.toP.getOppositeFace();
        Material shelf = FurnitureTags.pick(FurnitureTags.SHELF, own, 1, 1, 1);
        if (shelf != null && fit.hangs(n.qx, y + 2, n.qz, wall)
                && chunk.setFurniture(n.qx, y + 2, n.qz, shelf, FurnitureTags.facingFor(shelf, n.toP)))
            chunk.stockShelf(n.qx, y + 2, n.qz, goods(own, TOOLS), goods(own, TOOLS), goods(own, TOOLS));
        return true;
    }

    /**
     * The boiler: a furnace with its door to the room under a copper vessel, a flue from it to the ceiling; in the
     * corner beside it the tank, and on the other wall a cauldron under its tap. Vanilla blocks only: no pool.
     */
    private static boolean boiler(RoomFit fit, int[] corner, boolean turned) {
        Nook n = Nook.of(corner, turned);
        if (!n.fits(fit) || fit.headroom(n.px, n.pz, 3) < 3)
            return false;
        n.take(fit);
        RealBlocks chunk = fit.chunk;
        int y = fit.y;
        chunk.setBlock(n.px, y, n.pz, Material.BLAST_FURNACE, n.toQ);
        chunk.setBlock(n.px, y + 1, n.pz, Material.CUT_COPPER);
        for (int up = 2; up < 6 && chunk.isEmpty(n.px, y + up, n.pz); up++)
            chunk.setBlock(n.px, y + up, n.pz, Material.LIGHTNING_ROD, BlockFace.UP);
        chunk.setBlock(n.cx, y, n.cz, Material.COPPER_BLOCK);
        chunk.setBlock(n.cx, y + 1, n.cz, Material.COPPER_BLOCK);
        chunk.setBlock(n.qx, y, n.qz, Material.CAULDRON);
        if (fit.hangs(n.qx, y + 1, n.qz, n.toP.getOppositeFace()))
            chunk.setBlock(n.qx, y + 1, n.qz, Material.TRIPWIRE_HOOK, n.toP);
        return true;
    }
}
