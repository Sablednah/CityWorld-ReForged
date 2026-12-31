package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * The floor of one room while it is fitted out (8.2: {@link FitBathroom}, {@link FitKitchen}, {@link FitStore}): which
 * cells are free, which side of a cell has a wall behind it, and whether a piece may stand in a cell without shutting
 * anything off.
 *
 * <p>The furnishers before it asked only whether a cell was free. That is how a toilet's cistern came to stand in
 * a doorway and a bed inside a bedroom door (the first planned flats, 2026-12-27): every cell was free when it was
 * asked about. Here a piece is placed only if, with its cells taken, <b>every cell that could be walked to before
 * can still be walked to</b> (the room, and the cells one step outside it on any side that is open: a doorway with
 * no door, the rest of a studio's floor), and the cell it is used from stays free for good ({@link #need}).
 *
 * <p>The bounds are the room's WALLS, as every furnisher here is given them. A bound inside the chunk is believed
 * only as far as the blocks there say: a side of a studio's part is open floor, and a piece "against" it would stand
 * in the middle of the room. A bound past the chunk's edge cannot be read without the answer depending on which
 * chunk was made first, so it is a wall only when the caller says so ({@code edgeWalls}: a planned flat's party
 * wall is the neighbour's to draw), and nothing is ever HUNG on it.
 */
final class RoomFit {

    static final BlockFace[] SIDES = { BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST };

    final RealBlocks chunk;
    /** The room's walls (its floor is the cells between them), and the level of a person's feet. */
    final int x1, x2, y, z1, z2;
    private final boolean edgeWalls;
    private final boolean[] walk = new boolean[256];
    private final boolean[] need = new boolean[256];
    private final boolean[] taken = new boolean[256];

    RoomFit(RealBlocks chunk, int x1, int x2, int y, int z1, int z2, boolean edgeWalls) {
        this.chunk = chunk;
        this.x1 = x1;
        this.x2 = x2;
        this.y = y;
        this.z1 = z1;
        this.z2 = z2;
        this.edgeWalls = edgeWalls;
        for (int x = Math.max(0, x1); x <= Math.min(15, x2); x++)
            for (int z = Math.max(0, z1); z <= Math.min(15, z2); z++)
                walk[x * 16 + z] = standable(x, z);
    }

    private static boolean in(int x, int z) {
        return x >= 0 && x < 16 && z >= 0 && z < 16;
    }

    /** Inside the walls. */
    boolean inside(int x, int z) {
        return in(x, z) && x > x1 && x < x2 && z > z1 && z < z2;
    }

    /** Nothing a person would walk into at this level: air, or a thing without a body (a carpet at the feet). */
    private boolean open(int x, int yy, int z) {
        if (chunk.isEmpty(x, yy, z))
            return true;
        var shape = chunk.getActualBlock(x, yy, z).getBlockData().getCollisionShape(
                net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
        if (shape.isEmpty() || yy == y && shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.2)
            return true;
        // a rail or a ladder on the room's wall, three pixels deep: there is still a way past it
        var box = shape.bounds();
        double px = 3.0 / 16 + 0.001;
        return inside(x, z) && (box.getXsize() <= px && (box.minX <= 0.01 || box.maxX >= 0.99)
                || box.getZsize() <= px && (box.minZ <= 0.01 || box.maxZ >= 0.99));
    }

    private boolean standable(int x, int z) {
        return !chunk.isEmpty(x, y - 1, z) && open(x, y, z) && open(x, y + 1, z);
    }

    /** The floor of the room, in cells: its size, whatever stands on it. */
    int floor() {
        return Math.max(0, Math.min(15, x2 - 1) - Math.max(0, x1 + 1) + 1)
                * Math.max(0, Math.min(15, z2 - 1) - Math.max(0, z1 + 1) + 1);
    }

    /** A cell of the room a piece may stand in: free at the feet and the head, not kept clear, not by a door. */
    boolean free(int x, int z) {
        return inside(x, z) && !taken[x * 16 + z] && !need[x * 16 + z] && walk[x * 16 + z]
                && Furniture.clearFloor(chunk, x, y, z);
    }

    /** A cell that can be stood in (it may be one that is kept clear: a way through is still a place to stand). */
    boolean walkable(int x, int z) {
        return in(x, z) && walk[x * 16 + z] && !taken[x * 16 + z];
    }

    boolean needed(int x, int z) {
        return in(x, z) && need[x * 16 + z];
    }

    /** Keeps a cell free from now on: the cell a piece is used from. */
    void need(int x, int z) {
        if (in(x, z))
            need[x * 16 + z] = true;
    }

    /**
     * Whether the cell beside (x, z) toward {@code side} is wall to stand a piece against: a block of the building
     * (a window will do), not a door, not furniture. Past the chunk's edge: only the room's own bound, and only
     * when the caller vouched for it.
     */
    boolean wall(int x, int z, BlockFace side) {
        int wx = x + side.getModX(), wz = z + side.getModZ();
        if (!in(wx, wz))
            return edgeWalls && (wx == x1 || wx == x2 || wz == z1 || wz == z2);
        if (taken[wx * 16 + wz])
            return false; // a piece of this room's: a box, a barrel is as good a cube as a wall, and is none
        if (chunk.isEmpty(wx, y, wz) || chunk.isDoor(wx, y, wz))
            return false;
        return chunk.isGlass(wx, y, wz) || chunk.isWallBacking(wx, y, wz, side.getOppositeFace());
    }

    /** Whether a piece can HANG in (x, yy, z) on the wall toward {@code side}: the cell empty, a real wall behind. */
    boolean hangs(int x, int yy, int z, BlockFace side) {
        int wx = x + side.getModX(), wz = z + side.getModZ();
        return in(x, z) && in(wx, wz) && !taken[wx * 16 + wz] && chunk.isEmpty(x, yy, z)
                && chunk.isWallBacking(wx, yy, wz, side.getOppositeFace());
    }

    /** How many cells are free above the floor at (x, z), up to {@code most}: the room a tall piece has. */
    int headroom(int x, int z, int most) {
        int h = 0;
        while (h < most && chunk.isEmpty(x, y + h, z))
            h++;
        return h;
    }

    /**
     * Whether these cells can be taken: none is kept free, and with them gone every cell that could be walked to
     * from another before can still be walked to from it.
     */
    boolean canTake(int... cells) {
        boolean[] gone = new boolean[256];
        for (int c : cells) {
            if (c < 0 || c >= 256 || need[c])
                return false;
            gone[c] = true;
        }
        int[] part = new int[256];
        int parts = label(part, new boolean[256]);
        int[] after = new int[256];
        label(after, gone);
        // each part of before must be, less the cells taken, one part of after
        int[] is = new int[parts + 1];
        for (int c = 0; c < 256; c++) {
            if (part[c] == 0 || gone[c])
                continue;
            if (is[part[c]] == 0)
                is[part[c]] = after[c];
            else if (is[part[c]] != after[c])
                return false;
        }
        return true;
    }

    private int label(int[] part, boolean[] gone) {
        int parts = 0;
        int[] stack = new int[256];
        for (int c = 0; c < 256; c++) {
            if (!walk[c] || taken[c] || gone[c] || part[c] != 0)
                continue;
            part[c] = ++parts;
            int top = 0;
            stack[top++] = c;
            while (top > 0) {
                int at = stack[--top], x = at / 16, z = at % 16;
                for (BlockFace side : SIDES) {
                    int nx = x + side.getModX(), nz = z + side.getModZ();
                    if (!in(nx, nz))
                        continue;
                    int n = nx * 16 + nz;
                    if (walk[n] && !taken[n] && !gone[n] && part[n] == 0) {
                        part[n] = parts;
                        stack[top++] = n;
                    }
                }
            }
        }
        return parts;
    }

    /** Whether a piece hung on a wall leaves its cell to be walked through: at most five pixels deep (a rail, a ladder). */
    static boolean slim(Material piece) {
        var box = Furniture.collisionBox(piece);
        return box == null || Math.min(box.getXsize(), box.getZsize()) <= 5.0 / 16;
    }

    /** Marks cells as holding a piece. */
    void take(int... cells) {
        for (int c : cells)
            if (c >= 0 && c < 256)
                taken[c] = true;
    }

    static int at(int x, int z) {
        return x * 16 + z;
    }

    /**
     * Stands a piece of a pool at (x, z), its front to {@code front}, if every cell of it on the floor is free, the
     * cell in front of it can be stood in, and nothing is shut off; the cell in front is then kept free. A piece
     * whose layout reaches behind its own block (a toilet and its cistern) is stood that far out from the wall.
     */
    boolean stand(int x, int z, Material piece, BlockFace front) {
        return stand(x, z, piece, FurnitureTags.facingFor(piece, front), front);
    }

    /** As {@link #stand(int, int, Material, BlockFace)}, with the piece's own {@code facing} value given (a bath's). */
    boolean stand(int x, int z, Material piece, BlockFace facing, BlockFace front) {
        int behind = 0;
        for (int[] cell : chunk.furnitureCells(x, y, z, piece, facing))
            behind = Math.max(behind, -((cell[0] - x) * front.getModX() + (cell[2] - z) * front.getModZ()));
        if (behind > 0 && front.getModX() * front.getModX() + front.getModZ() * front.getModZ() == 1) {
            x += front.getModX() * behind;
            z += front.getModZ() * behind;
        }
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        List<Integer> floor = new ArrayList<>();
        for (int[] cell : cells) {
            if (!in(cell[0], cell[2]))
                return false;
            if (cell[1] == y) {
                if (!free(cell[0], cell[2]))
                    return false;
                floor.add(at(cell[0], cell[2]));
            } else if (!chunk.isEmpty(cell[0], cell[1], cell[2]))
                return false;
        }
        // used from the cell in front of its own block, or of any cell of it (a bath is got into from its side)
        int use = -1;
        for (int[] cell : cells) {
            int ux = cell[0] + front.getModX(), uz = cell[2] + front.getModZ();
            if (cell[1] == y && walkable(ux, uz) && !floor.contains(at(ux, uz))) {
                use = at(ux, uz);
                break;
            }
        }
        if (use < 0)
            return false;
        int[] taking = floor.stream().mapToInt(Integer::intValue).toArray();
        if (!canTake(taking) || !chunk.setFurniture(x, y, z, piece, facing))
            return false;
        take(taking);
        need[use] = true;
        return true;
    }

    /** A place against a wall: the cell, and the side its wall is on. */
    record Spot(int x, int z, BlockFace wall) {
        BlockFace front() {
            return wall.getOppositeFace();
        }
    }

    /** Every free cell of the room with a wall beside it, once for each such wall. */
    List<Spot> spots() {
        List<Spot> out = new ArrayList<>();
        for (int x = Math.max(0, x1 + 1); x <= Math.min(15, x2 - 1); x++)
            for (int z = Math.max(0, z1 + 1); z <= Math.min(15, z2 - 1); z++)
                if (free(x, z))
                    for (BlockFace side : SIDES)
                        if (wall(x, z, side))
                            out.add(new Spot(x, z, side));
        return out;
    }

    /** How many of the four sides of a cell are wall: two in a corner. */
    int walls(int x, int z) {
        int n = 0;
        for (BlockFace side : SIDES)
            if (wall(x, z, side))
                n++;
        return n;
    }

    /**
     * How far a cell is from the way into the room, in steps along the grid: from the nearest cell beside a door,
     * or on a kept way, or (a room with neither) 0 everywhere.
     */
    int fromDoor(int x, int z) {
        int best = entries().isEmpty() ? 0 : 99;
        for (int[] e : entries())
            best = Math.min(best, Math.abs(e[0] - x) + Math.abs(e[1] - z));
        return best;
    }

    /**
     * Keeps free the shortest way from the way into the room to the nearest of these cells (x * 16 + z): what
     * furnishes the room next may stand a sofa right across it.
     */
    void keepWay(java.util.Collection<Integer> to) {
        int[] from = new int[256];
        java.util.Arrays.fill(from, -2); // not come to yet
        java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>();
        for (int[] e : entries())
            if (walkable(e[0], e[1])) {
                from[at(e[0], e[1])] = -1;
                next.add(at(e[0], e[1]));
            }
        while (!next.isEmpty()) {
            int c = next.poll();
            if (to.contains(c)) {
                for (; c >= 0; c = from[c])
                    need(c / 16, c % 16);
                return;
            }
            for (BlockFace side : SIDES) {
                int nx = c / 16 + side.getModX(), nz = c % 16 + side.getModZ();
                if (walkable(nx, nz) && from[at(nx, nz)] == -2) {
                    from[at(nx, nz)] = c;
                    next.add(at(nx, nz));
                }
            }
        }
    }

    private List<int[]> entries() {
        if (entries == null) {
            entries = new ArrayList<>();
            for (int ex = Math.max(0, x1); ex <= Math.min(15, x2); ex++)
                for (int ez = Math.max(0, z1); ez <= Math.min(15, z2); ez++)
                    if (walk[at(ex, ez)] && (chunk.isBesideDoor(ex, y, ez) || !inside(ex, ez)))
                        entries.add(new int[] { ex, ez });
            if (entries.isEmpty())
                for (int ex = Math.max(0, x1 + 1); ex <= Math.min(15, x2 - 1); ex++)
                    for (int ez = Math.max(0, z1 + 1); ez <= Math.min(15, z2 - 1); ez++)
                        if (walk[at(ex, ez)] && Furniture.keptClear(ex, ez))
                            entries.add(new int[] { ex, ez });
        }
        return entries;
    }

    private List<int[]> entries;

    /** The cells (x * 16 + z) that must stay clear once the room is fitted: used from, or a way that has no other. */
    boolean[] keep() {
        boolean[] keep = new boolean[256];
        for (int x = Math.max(0, x1); x <= Math.min(15, x2); x++)
            for (int z = Math.max(0, z1); z <= Math.min(15, z2); z++)
                keep[at(x, z)] = need[at(x, z)] || walk[at(x, z)] && !taken[at(x, z)] && !canTake(at(x, z));
        return keep;
    }

    /** The room looked at afresh, as it stands now, with the cells kept free so far. */
    RoomFit again() {
        RoomFit now = new RoomFit(chunk, x1, x2, y, z1, z2, edgeWalls);
        System.arraycopy(need, 0, now.need, 0, need.length);
        return now;
    }

    /**
     * Runs {@code more} (the accents and wall pieces every room is given last) with every cell kept clear that is
     * used from, or that could not be lost without shutting something off.
     */
    void finish(Runnable more) {
        boolean[] keep = keep();
        var outer = Furniture.keeping();
        Furniture.keepingClear((cx, cz) -> in(cx, cz) && keep[at(cx, cz)] || outer != null && outer.test(cx, cz), more);
    }
}
