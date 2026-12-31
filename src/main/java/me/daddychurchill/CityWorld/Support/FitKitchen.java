package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * A kitchen as a run of units along a wall (8.2, in worlds made with it; settings {@code treasures.interiors.kitchens}).
 *
 * <p>The owner, 2026-12-28: "Kitchns can get sinks, units lower and upper, fridge/freezers (with inventories),
 * washers, dryers, ovens ... with optional oven hoods - and a bit of clutter of on units - toaster, kettle and other
 * mini appliances ... various jars, spice racks, knife racks, (to mix in with shelves on the wall)."
 *
 * <p><b>The run</b> has a sink and a cooker with worktop between them, a fridge at one end (from four cells up), and
 * where the kitchen is big enough a washing machine and a dryer under the worktop. A narrow room (three cells) of
 * its own has a second run facing the first, a galley; a big one turns the corner onto the next wall. Over it, in
 * the third cell up: a hood over the cooker, wall units, shelves; in the second: racks on the wall, or clutter on
 * the worktop, never on the sink or the cooker. A room that is also lived in (a studio, a living room with no
 * kitchen beside it) has one shorter run ({@link #corner}).
 *
 * <p>Each piece comes from its pool; with the pool empty: units are barrels, the sink a cauldron, the cooker a
 * smoker or a furnace, the fridge two blocks of white concrete with a handle, the hood an upturned stair, a wall
 * unit a trapdoor stood against the wall, a jar a decorated pot. Washing machine, dryer, racks and the small
 * appliances have no stand-in and are left out.
 *
 * <p>What stands where is the room's own ({@link RoomFiles#mix} of its place), so nothing here moves the lot's dice;
 * only the accents a whole kitchen is given last are the lot's, as every room's are.
 */
public final class FitKitchen {

    private static final Material HANDLE = Material.of(net.minecraft.world.level.block.Blocks.STONE_BUTTON);
    private static final net.minecraft.world.item.Item[] LARDER = { net.minecraft.world.item.Items.BOWL,
            net.minecraft.world.item.Items.GLASS_BOTTLE, net.minecraft.world.item.Items.SUGAR,
            net.minecraft.world.item.Items.WHEAT, net.minecraft.world.item.Items.BREAD,
            net.minecraft.world.item.Items.APPLE, net.minecraft.world.item.Items.BRICK,
            net.minecraft.world.item.Items.EGG };

    /** Whether the block here is the upper half of the stand-in fridge: as good a cube as a wall, and no wall. */
    static boolean isFridge(RealBlocks chunk, int x, int y, int z) {
        if (!chunk.isType(x, y, z, Material.WHITE_CONCRETE) || !chunk.isType(x, y - 1, z, Material.WHITE_CONCRETE))
            return false;
        for (BlockFace side : RoomFit.SIDES) {
            int hx = x + side.getModX(), hz = z + side.getModZ();
            if (hx >= 0 && hx < 16 && hz >= 0 && hz < 16 && chunk.isType(hx, y, hz, HANDLE))
                return true;
        }
        return false;
    }

    /** What stands in a cell of the run. */
    private enum Part {
        UNIT, SINK, COOKER, FRIDGE, WASHER, DRYER,
        /** The unit in the elbow of an L: got at from neither side. */
        ELBOW
    }

    private record Cell(int x, int z, BlockFace wall) {
        BlockFace front() {
            return wall.getOppositeFace();
        }
    }

    /** What a room that is lived in has left: the bounds (walls) of the rest of it, and the cells to keep clear. */
    public record Corner(int x1, int x2, int z1, int z2, boolean[] keep) {
    }

    /** Whether kitchens are fitted out here: a world made with 8.2 or later, the setting on. */
    public static boolean fits(CityWorldGenerator generator) {
        return generator.flatWalls && generator.getSettings().interiors.kitchens().fitted();
    }

    private final CityWorldGenerator generator;
    private final RealBlocks chunk;
    private final RoomFit fit;
    private final Odds own;
    private final CityWorldSettingsData.Kitchens set;
    // one make of each through the kitchen, the sink and the wall units in the look of the units
    private final Material unit, sink, wallUnit;
    private boolean larder; // whether a unit holds the food already

    private FitKitchen(CityWorldGenerator generator, RoomFit fit) {
        this.generator = generator;
        this.chunk = fit.chunk;
        this.fit = fit;
        this.set = generator.getSettings().interiors.kitchens();
        this.own = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x6B69746368656EL,
                chunk.getBlockX(fit.x1 + 1), fit.y, chunk.getBlockZ(fit.z1 + 1)));
        unit = FurnitureTags.pick(FurnitureTags.COUNTER, own, 1, 1, 1);
        sink = FurnitureTags.pickLike(FurnitureTags.SINK, own, 1, 1, 1, unit);
        wallUnit = FurnitureTags.pickLike(FurnitureTags.WALL_UNIT, own, 1, 1, 1, unit);
    }

    /**
     * Fits out a room that is a kitchen, between these walls. {@code edgeWalls}: a wall past the chunk's edge is
     * there ({@link RoomFit}). Returns the cells (x * 16 + z) that must stay clear from now on.
     */
    public static boolean[] furnish(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int x1, int x2, int y,
            int z1, int z2, boolean edgeWalls) {
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, edgeWalls);
        new FitKitchen(generator, fit).whole();
        fit.finish(() -> Furniture.accentRoom(generator, chunk, odds, Math.max(0, x1 + 1), y, Math.max(0, z1 + 1),
                Math.min(15, x2 - 1) - Math.max(0, x1 + 1) + 1, Math.min(15, z2 - 1) - Math.max(0, z1 + 1) + 1));
        RoomFit after = fit.again();
        after.finish(() -> Furniture.wallDecor(generator, chunk, odds, x1, x2, y, z1, z2));
        return fit.again().keep();
    }

    /**
     * The kitchen of a room that is lived in: one run along one of its walls, short. Null, and nothing placed,
     * where no wall has the two cells a sink and a cooker need. {@code sleeps}: the room's bed is still to come, and
     * the run is chosen (another wall, a cell shorter) so that there is a place for it, if any run leaves one.
     */
    public static Corner corner(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1, int z2,
            boolean edgeWalls, boolean sleeps) {
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, edgeWalls);
        FitKitchen kitchen = new FitKitchen(generator, fit);
        List<Cell> run = kitchen.run(null, kitchen.set.shared(), true);
        if (run.size() < 2)
            return null;
        if (sleeps && !kitchen.leavesBed(run)) {
            search: for (int most = run.size(); most >= 2; most--)
                for (BlockFace wall : RoomFit.SIDES) {
                    List<Cell> other = kitchen.run(wall, most, true);
                    if (other.size() >= 2 && kitchen.leavesBed(other)) {
                        run = other;
                        break search;
                    }
                }
        }
        kitchen.line(run, -1, true, true, false);
        if (run.size() < 4 && fit.floor() >= 15) // (a smaller room that is lived in wants the wall for its bed)
            kitchen.fridgeBeside(run);
        fit.keepWay(fronts(run));
        BlockFace wall = run.get(0).wall();
        // the rest of the room begins past the run, and past the cells it is worked from where that leaves four
        int deep = wall == BlockFace.NORTH || wall == BlockFace.SOUTH ? z2 - z1 - 1 : x2 - x1 - 1;
        int gone = deep >= 6 ? 2 : 1;
        return new Corner(wall == BlockFace.WEST ? x1 + gone : x1, wall == BlockFace.EAST ? x2 - gone : x2,
                wall == BlockFace.NORTH ? z1 + gone : z1, wall == BlockFace.SOUTH ? z2 - gone : z2, fit.keep());
    }

    private void whole() {
        int wide = fit.x2 - fit.x1 - 1, deep = fit.z2 - fit.z1 - 1, floor = wide * deep;
        boolean laundry = floor >= set.laundry();
        List<Cell> run = run(null, 9, false);
        if (run.size() < 2)
            return;
        BlockFace wall = run.get(0).wall();
        boolean alongX = wall == BlockFace.NORTH || wall == BlockFace.SOUTH;
        List<Cell> second = List.of();
        if ((alongX ? deep : wide) == 3) {
            // a galley: the sink and the worktop on one side, the cooker and the fridge on the other
            second = run(wall.getOppositeFace(), 9, false);
            if (second.size() >= 2 && run.size() >= 2) {
                line(run, -1, true, false, laundry);
                line(second, -1, false, true, false);
                return;
            }
        } else if (floor >= set.corner()) {
            // an L: on round the corner the run ends in, along the wall there
            List<Cell> bent = bend(run);
            if (bent.size() >= run.size() + 2) {
                line(bent, elbow, true, true, laundry);
                return;
            }
        }
        line(run, -1, true, true, laundry);
        if (run.size() < 4)
            fridgeBeside(run);
    }

    // ---- where the run goes -------------------------------------------------------------------------------------

    /** Whether a lower unit can stand here, got at from the cell before it. */
    private boolean good(int x, int z, BlockFace wall) {
        BlockFace front = wall.getOppositeFace();
        return fit.free(x, z) && fit.wall(x, z, wall) && fit.walkable(x + front.getModX(), z + front.getModZ());
    }

    /**
     * The best run of cells along a wall ({@code on}: that wall only), {@code most} at the longest: the longer the
     * better, then one that can carry wall units, then ({@code end}) one across the end of the room, away from the
     * door.
     */
    private List<Cell> run(BlockFace on, int most, boolean end) {
        List<Cell> best = List.of();
        double top = 0;
        int wide = fit.x2 - fit.x1 - 1, deep = fit.z2 - fit.z1 - 1;
        for (BlockFace wall : RoomFit.SIDES) {
            if (on != null && wall != on)
                continue;
            boolean alongX = wall == BlockFace.NORTH || wall == BlockFace.SOUTH;
            int fixed = wall == BlockFace.NORTH ? fit.z1 + 1 : wall == BlockFace.SOUTH ? fit.z2 - 1
                    : wall == BlockFace.WEST ? fit.x1 + 1 : fit.x2 - 1;
            int from = alongX ? fit.x1 + 1 : fit.z1 + 1, to = alongX ? fit.x2 - 1 : fit.z2 - 1;
            double lean = own.getRandomDouble();
            for (int a = from; a <= to; a++) {
                List<Cell> cells = new ArrayList<>();
                for (int b = a; b <= to && cells.size() < most; b++) {
                    int x = alongX ? b : fixed, z = alongX ? fixed : b;
                    if (!good(x, z, wall))
                        break;
                    cells.add(new Cell(x, z, wall));
                }
                // every length, not only the longest: one cell less may leave a way through that the whole run shuts
                while (cells.size() >= 2 && !fits(cells))
                    cells.remove(cells.size() - 1);
                if (cells.size() < 2)
                    continue;
                int hang = 0, far = 0;
                for (Cell c : cells) {
                    hang += fit.hangs(c.x(), fit.y + 2, c.z(), wall) ? 1 : 0;
                    far += Math.min(6, fit.fromDoor(c.x(), c.z()));
                }
                boolean corner = !good(alongX ? a - 1 : fixed, alongX ? fixed : a - 1, wall)
                        || cells.size() == to - from + 1;
                double score = 10 * cells.size() + 3 * hang + far / (double) cells.size() + lean + (corner ? 3 : 0);
                if (end) // the rest of the room is lived in: across its end, and never leaving a strip two cells wide
                    score += ((alongX ? wide <= deep : deep <= wide) ? 16 : 0) - ((alongX ? deep : wide) < 4 ? 25 : 0);
                if (score > top) {
                    top = score;
                    best = cells;
                }
            }
        }
        return best;
    }

    /** Whether a bed can still stand in the room with this run along its wall. */
    private boolean leavesBed(List<Cell> run) {
        RoomFit after = fit.again();
        for (Cell c : run) {
            after.take(RoomFit.at(c.x(), c.z()));
            after.need(c.x() + c.front().getModX(), c.z() + c.front().getModZ());
        }
        after.keepWay(fronts(run));
        return FitBed.find(after) != null;
    }

    /** The cells a run is worked from. */
    private static java.util.Set<Integer> fronts(List<Cell> run) {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        for (Cell c : run)
            out.add(RoomFit.at(c.x() + c.front().getModX(), c.z() + c.front().getModZ()));
        return out;
    }

    private boolean fits(List<Cell> cells) {
        return fit.canTake(cells.stream().mapToInt(c -> RoomFit.at(c.x(), c.z())).toArray());
    }

    private int elbow;

    /** The run turned round a corner of the room onto the next wall, the longer way of the two; itself if it cannot. */
    private List<Cell> bend(List<Cell> run) {
        List<Cell> best = run;
        for (int way = 0; way < 2; way++) {
            List<Cell> cells = new ArrayList<>(run);
            if (way == 1)
                java.util.Collections.reverse(cells);
            Cell last = cells.get(cells.size() - 1), before = cells.get(cells.size() - 2);
            // on past the last cell is the wall the second leg stands against
            BlockFace next = null;
            for (BlockFace side : RoomFit.SIDES)
                if (side.getModX() == last.x() - before.x() && side.getModZ() == last.z() - before.z())
                    next = side;
            if (next == null || !fit.wall(last.x(), last.z(), next))
                continue;
            BlockFace out = last.front();
            int at = cells.size() - 1;
            for (int i = 1; i <= 5 && cells.size() < 11; i++) {
                int x = last.x() + out.getModX() * i, z = last.z() + out.getModZ() * i;
                if (!good(x, z, next))
                    break;
                cells.add(new Cell(x, z, next));
            }
            while (cells.size() > run.size() && !fits(cells))
                cells.remove(cells.size() - 1);
            if (cells.size() > best.size()) {
                best = cells;
                elbow = at;
            }
        }
        return best;
    }

    // ---- what stands in it --------------------------------------------------------------------------------------

    /**
     * Fits out one run. {@code sinks}: it has the sink; {@code cooks}: it has the cooker and the fridge (a galley's
     * two runs share them out). {@code elbow}: the cell in the corner of an L, or -1.
     */
    private void line(List<Cell> cells, int elbow, boolean sinks, boolean cooks, boolean laundry) {
        int n = cells.size();
        Part[] best = null;
        double top = -1;
        // both ways round: the fridge into a corner and off the window, the cooker where a hood can hang over it
        for (int way = 0; way < 2; way++) {
            Part[] parts = parts(n, elbow < 0 ? -1 : way == 0 ? elbow : n - 1 - elbow, sinks, cooks, laundry);
            if (way == 1) {
                java.util.List<Part> turned = new ArrayList<>(List.of(parts));
                java.util.Collections.reverse(turned);
                parts = turned.toArray(new Part[0]);
            }
            double score = own.getRandomDouble();
            for (int i = 0; i < n; i++) {
                Cell c = cells.get(i);
                if (parts[i] == Part.COOKER && fit.hangs(c.x(), fit.y + 2, c.z(), c.wall()))
                    score += 3;
                if (parts[i] == Part.FRIDGE)
                    score += fit.walls(c.x(), c.z()) + (fit.hangs(c.x(), fit.y + 1, c.z(), c.wall()) ? 1 : 0)
                            + (fit.headroom(c.x(), c.z(), 2) >= 2 ? 2 : 0);
            }
            if (score > top) {
                top = score;
                best = parts;
            }
        }
        // all of the run's cells are the run's: only then is each piece asked whether it fits
        for (int i = 0; i < n; i++) {
            Cell c = cells.get(i);
            if (best[i] != Part.ELBOW)
                fit.need(c.x() + c.front().getModX(), c.z() + c.front().getModZ());
        }
        boolean[] stands = new boolean[n];
        for (int i = 0; i < n; i++) {
            Cell c = cells.get(i);
            Part got = place(c, best[i]);
            best[i] = got;
            stands[i] = got != null;
        }
        List<TagKey<Block>> clutter = new ArrayList<>(CLUTTER);
        for (int i = 0; i < n; i++)
            if (stands[i])
                over(cells.get(i), best[i], clutter);
    }

    /** What each of {@code n} cells is, the fridge's end first. */
    private Part[] parts(int n, int elbow, boolean sinks, boolean cooks, boolean laundry) {
        Part[] parts = new Part[n];
        java.util.Arrays.fill(parts, Part.UNIT);
        if (elbow >= 0)
            parts[elbow] = Part.ELBOW;
        int from = 0;
        if (cooks && n >= (sinks ? 4 : 3)) {
            parts[0] = Part.FRIDGE;
            from = 1;
        }
        int m = n - from;
        if (sinks && cooks) {
            put(parts, from + (m <= 3 ? 0 : 1), Part.SINK, 1);
            put(parts, from + (m <= 4 ? m - 1 : m - 2), Part.COOKER, -1);
        } else if (sinks)
            put(parts, from + m / 2, Part.SINK, 1);
        else
            put(parts, from + m / 2, Part.COOKER, 1);
        // the machines beside the sink, where two cells of worktop are left without them (the corner of an L is one)
        if (laundry && sinks) {
            int units = 0, at = 0;
            for (int i = 0; i < n; i++) {
                units += parts[i] == Part.UNIT ? 1 : 0;
                at = parts[i] == Part.SINK ? i : at;
            }
            for (Part machine : new Part[] { Part.WASHER, Part.DRYER }) {
                if (units <= (elbow >= 0 ? 1 : 2) || !FurnitureTags.has(machine == Part.WASHER ? FurnitureTags.WASHER : FurnitureTags.DRYER))
                    continue;
                int near = -1;
                for (int i = 0; i < n; i++)
                    if (parts[i] == Part.UNIT && (near < 0 || Math.abs(i - at) < Math.abs(near - at)))
                        near = i;
                parts[near] = machine;
                units--;
            }
        }
        return parts;
    }

    // at this cell, or the nearest on that is a plain unit yet
    private static void put(Part[] parts, int at, Part part, int step) {
        for (int i = 0; i < parts.length; i++) {
            int c = Math.floorMod(at + step * i, parts.length);
            if (parts[c] == Part.UNIT) {
                parts[c] = part;
                return;
            }
        }
    }

    /** Stands the piece in its cell; a unit where its own does not fit. What was placed, or null. */
    private Part place(Cell c, Part part) {
        int x = c.x(), z = c.z(), y = fit.y;
        BlockFace front = c.front();
        switch (part) {
        case SINK -> {
            if (sink == null || !stand(c, sink)) {
                fit.take(RoomFit.at(x, z));
                chunk.setCauldron(x, y, z, own);
            }
            return Part.SINK;
        }
        case COOKER -> {
            Material stove = FurnitureTags.pick(FurnitureTags.STOVE, own, 1, 1, 2);
            if (stove == null || !stand(c, stove)) {
                fit.take(RoomFit.at(x, z));
                chunk.setBlock(x, y, z, Furniture.modern(generator) ? Material.SMOKER : Material.FURNACE, front);
            }
            Furniture.stoveTop(chunk, own, x, y, z);
            return Part.COOKER;
        }
        case FRIDGE -> {
            Material fridge = FurnitureTags.pick(FurnitureTags.FRIDGE, own, 1, 1, Math.min(3, fit.headroom(x, z, 3)));
            if (fridge != null && stand(c, fridge)) {
                Material freezer = FurnitureTags.footprint(fridge).height() == 1 && chunk.isEmpty(x, y + 1, z)
                        ? FurnitureTags.pick(FurnitureTags.FREEZER, own, 1, 1, 1) : null;
                if (freezer != null)
                    chunk.setFurniture(x, y + 1, z, freezer, FurnitureTags.facingFor(freezer, front));
                for (int up = 0; up < 3; up++)
                    food(x, y + up, z);
                return Part.FRIDGE;
            }
            if (fridge == null && fit.headroom(x, z, 2) >= 2) {
                fit.take(RoomFit.at(x, z));
                chunk.setBlock(x, y, z, Material.WHITE_CONCRETE);
                chunk.setBlock(x, y + 1, z, Material.WHITE_CONCRETE);
                int bx = x + front.getModX(), bz = z + front.getModZ();
                if (chunk.isEmpty(bx, y + 1, bz))
                    chunk.setWallButton(bx, y + 1, bz, HANDLE, front);
                return Part.FRIDGE;
            }
        }
        case WASHER, DRYER -> {
            Material machine = FurnitureTags.pick(part == Part.WASHER ? FurnitureTags.WASHER : FurnitureTags.DRYER, own,
                    1, 1, 1);
            if (machine != null && stand(c, machine))
                return part;
        }
        default -> {
        }
        }
        // a unit; the first of them is the larder
        fit.take(RoomFit.at(x, z));
        if (unit == null)
            chunk.setBlock(x, y, z, Material.BARREL, part == Part.ELBOW ? BlockFace.UP : front);
        else if (!chunk.setFurniture(x, y, z, unit, FurnitureTags.facingFor(unit, front)))
            return null;
        if (!larder && part != Part.ELBOW)
            larder = food(x, y, z);
        return part == Part.ELBOW ? Part.ELBOW : Part.UNIT;
    }

    /** As {@link RoomFit#stand}, in a cell whose place before it is kept already. */
    private boolean stand(Cell c, Material piece) {
        int[][] cells = chunk.furnitureCells(c.x(), fit.y, c.z(), piece, FurnitureTags.facingFor(piece, c.front()));
        for (int[] cell : cells)
            if (cell[1] == fit.y ? cell[0] != c.x() || cell[2] != c.z() : !chunk.isEmpty(cell[0], cell[1], cell[2]))
                return false; // a piece wider than its cell has no place in a run
        if (!chunk.setFurniture(c.x(), fit.y, c.z(), piece, FurnitureTags.facingFor(piece, c.front())))
            return false;
        fit.take(RoomFit.at(c.x(), c.z()));
        return true;
    }

    /** Food in what stands here, if it is a container that takes a loot table. */
    private boolean food(int x, int y, int z) {
        // (a tall fridge keeps its food in one of its halves: the game writes a warning when the other is asked for any)
        var state = chunk.getActualBlock(x, y, z).getBlockData();
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock block)
                || block.newBlockEntity(net.minecraft.core.BlockPos.ZERO, state) == null
                || !(chunk.getActualBlock(x, y, z).getState() instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity))
            return false;
        generator.lootProvider.setLoot(generator, own, LootLocation.FOOD, chunk.getActualBlock(x, y, z), 0);
        return true;
    }

    /** A run too short to have the fridge in it: the fridge against the wall next to it, where there is room for both. */
    private void fridgeBeside(List<Cell> run) {
        Cell best = null;
        int near = 3; // no further off than round the corner from the end of the run
        for (RoomFit.Spot s : fit.spots()) {
            int off = 9;
            for (Cell c : run)
                off = Math.min(off, Math.abs(c.x() - s.x()) + Math.abs(c.z() - s.z()));
            Cell cell = new Cell(s.x(), s.z(), s.wall());
            if (off < near && good(s.x(), s.z(), s.wall()) && fits(List.of(cell)) && fit.headroom(s.x(), s.z(), 2) >= 2) {
                near = off;
                best = cell;
            }
        }
        if (best == null)
            return;
        fit.need(best.x() + best.front().getModX(), best.z() + best.front().getModZ());
        place(best, Part.FRIDGE);
    }

    // ---- over it ------------------------------------------------------------------------------------------------

    private static final List<TagKey<Block>> CLUTTER = List.of(FurnitureTags.TOASTER, FurnitureTags.KETTLE,
            FurnitureTags.BLENDER, FurnitureTags.JAR, FurnitureTags.CUTTING_BOARD, FurnitureTags.MICROWAVE);

    /** The wall over a cell of the run, and its worktop. */
    private void over(Cell c, Part part, List<TagKey<Block>> clutter) {
        if (part == Part.FRIDGE)
            return;
        int x = c.x(), z = c.z(), y = fit.y;
        BlockFace front = c.front();
        boolean worktop = part == Part.UNIT || part == Part.ELBOW;
        if (fit.hangs(x, y + 2, z, c.wall())) {
            if (part == Part.COOKER) {
                if (own.playOdds(set.hood())) {
                    Material hood = FurnitureTags.pick(FurnitureTags.OVEN_HOOD, own, 1, 1, 1);
                    if (hood != null)
                        chunk.setFurniture(x, y + 2, z, hood, FurnitureTags.facingFor(hood, front));
                    else // (a stair's facing is its back)
                        chunk.setStairUpsideDown(x, y + 2, z, Material.POLISHED_ANDESITE_STAIRS, c.wall());
                }
            } else if (own.playOdds(set.wallUnits())) {
                if (wallUnit != null)
                    chunk.setFurniture(x, y + 2, z, wallUnit, FurnitureTags.facingFor(wallUnit, front));
                else
                    chunk.setOpenTrapdoor(x, y + 2, z, Material.BIRCH_TRAPDOOR, front);
            } else if (own.playOdds(set.shelves())) {
                Material shelf = FurnitureTags.pick(FurnitureTags.SHELF, own, 1, 1, 1);
                if (shelf != null && chunk.setFurniture(x, y + 2, z, shelf, FurnitureTags.facingFor(shelf, front)))
                    chunk.stockShelf(x, y + 2, z, goods(), goods(), goods());
            }
        }
        if (!worktop || !chunk.isEmpty(x, y + 1, z))
            return;
        if (fit.hangs(x, y + 1, z, c.wall()) && own.playOdds(set.racks())) {
            boolean knives = own.flipCoin();
            Material rack = FurnitureTags.pick(knives ? FurnitureTags.KNIFE_RACK : FurnitureTags.SPICE_RACK, own, 1, 1, 1);
            if (rack == null)
                rack = FurnitureTags.pick(knives ? FurnitureTags.SPICE_RACK : FurnitureTags.KNIFE_RACK, own, 1, 1, 1);
            if (rack != null) {
                chunk.setFurniture(x, y + 1, z, rack, FurnitureTags.facingFor(rack, front));
                return;
            }
        }
        if (!own.playOdds(set.clutter()))
            return;
        // one of each thing, but any number of jars
        List<TagKey<Block>> have = new ArrayList<>();
        for (TagKey<Block> pool : clutter)
            if (FurnitureTags.has(pool))
                have.add(pool);
        if (!have.isEmpty()) {
            TagKey<Block> pool = have.get(own.getRandomInt(have.size()));
            Material piece = FurnitureTags.pick(pool, own, 1, 1, 1);
            if (piece != null && chunk.setFurniture(x, y + 1, z, piece, FurnitureTags.facingFor(piece, front))
                    && pool != FurnitureTags.JAR)
                clutter.remove(pool);
        } else if (!FurnitureTags.has(FurnitureTags.JAR) && chunk.isSturdyTop(x, y, z))
            chunk.setBlock(x, y + 1, z, own.playOdds(0.7) ? Material.DECORATED_POT : Material.POTTED_FERN);
    }

    private net.minecraft.world.item.Item goods() {
        return own.playOdds(0.8) ? LARDER[own.getRandomInt(LARDER.length)] : null;
    }
}
