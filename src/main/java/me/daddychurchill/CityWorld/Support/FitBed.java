package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * A bed where there is room for one (8.2, in worlds made with it). A bedroom puts its bed at the middle of a wall;
 * in a studio of twelve cells with a kitchen along one end that place is taken, and there the bed goes wherever its
 * two cells can stand with the head at a wall and nothing shut off ({@link RoomFit}): into a corner first, along a
 * wall by preference, away from the door.
 */
final class FitBed {

    private FitBed() {}

    record Place(int footX, int footZ, BlockFace look) {
    }

    /** The best place for a single bed in the room as it stands, or null. */
    static Place find(RoomFit fit) {
        Place best = null;
        int top = Integer.MIN_VALUE;
        for (RoomFit.Spot head : fit.spots()) {
            BlockFace look = head.front();
            int fx = head.x() + look.getModX(), fz = head.z() + look.getModZ();
            if (!fit.free(fx, fz) || !fit.canTake(RoomFit.at(head.x(), head.z()), RoomFit.at(fx, fz)))
                continue;
            boolean reached = false; // got into from beside it or from its foot
            for (BlockFace side : RoomFit.SIDES)
                for (int[] c : new int[][] { { head.x(), head.z() }, { fx, fz } }) {
                    int sx = c[0] + side.getModX(), sz = c[1] + side.getModZ();
                    reached |= !(sx == fx && sz == fz) && !(sx == head.x() && sz == head.z()) && fit.walkable(sx, sz);
                }
            if (!reached)
                continue;
            int score = 4 * (fit.walls(head.x(), head.z()) + fit.walls(fx, fz)) + fit.fromDoor(head.x(), head.z())
                    + fit.fromDoor(fx, fz);
            if (score > top) {
                top = score;
                best = new Place(fx, fz, look);
            }
        }
        return best;
    }

    /** Puts a single bed in the room between these walls, wherever it goes; whether it did. */
    static boolean place(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1, int z2) {
        Place at = find(new RoomFit(chunk, x1, x2, y, z1, z2, false));
        if (at == null)
            return false;
        Odds own = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x626564L, chunk.getBlockX(at.footX()), y,
                chunk.getBlockZ(at.footZ())));
        Material bed = FurnitureTags.pick(FurnitureTags.BED, own, 1, 2, 1);
        if (bed == null)
            return false;
        BlockFace facing = FurnitureTags.facingFor(bed, at.look());
        int hx = at.footX() - at.look().getModX(), hz = at.footZ() - at.look().getModZ();
        // stood by its foot or by its head, whichever has it lie on those two cells and no other
        for (int[] c : new int[][] { { at.footX(), at.footZ() }, { hx, hz } }) {
            int[][] cells = chunk.furnitureCells(c[0], y, c[1], bed, facing);
            boolean lies = cells.length == 2;
            for (int[] cell : cells)
                lies &= cell[1] == y && (cell[0] == at.footX() && cell[2] == at.footZ() || cell[0] == hx && cell[2] == hz);
            if (lies)
                return chunk.setFurniture(c[0], y, c[1], bed, facing);
        }
        return false;
    }
}
