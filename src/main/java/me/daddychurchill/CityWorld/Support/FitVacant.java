package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A floor of a building to let (8.2, in worlds made with it): open from wall to wall and mostly bare, with somebody's
 * move going on in places. Settings {@code treasures.interiors.vacant}.
 *
 * <p>The owner, 2026-12-29: "emptyer vacant lots. Maybe some storage bits instead, so it looks like someone moving out
 * or in." Until then such a floor kept the building's rolled columns and walls and the clutter of any floor: a chair,
 * a lamp, a side table every few blocks, which is what players called liminal.
 *
 * <p>A floor has nothing at all, or a few heaps: boxes in a pile, office furniture pushed together against a wall
 * (some of it under a dust sheet), or the decorators' corner. Nothing is put where it would shut a part of the floor
 * off ({@link RoomFit}). Everything goes by the place, on its own dice.
 */
public final class FitVacant {

    private FitVacant() {}

    private static final Material CASE = Material.of(Blocks.NOTE_BLOCK);

    /** Fits the floor between these walls, {@code y} the level of a person's feet; a bound past the edge is open. */
    public static void furnish(CityWorldGenerator generator, RealBlocks chunk, int floor, int x1, int x2, int y, int z1,
            int z2) {
        CityWorldSettingsData.Vacant set = generator.getSettings().interiors.vacant();
        light(chunk, x1, x2, y, z1, z2);
        Odds own = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x746F6C6574L, chunk.getBlockX(0), y,
                chunk.getBlockZ(0)));
        // (the ground floor is where a move goes through)
        if (!own.playOdds(floor == 0 ? Math.min(1, set.busy() * 1.5) : set.busy()) || set.heaps() < 1)
            return;
        RoomFit fit = new RoomFit(chunk, x1, x2, y, z1, z2, false);
        int heaps = 1 + own.getRandomInt(set.heaps());
        boolean decorators = own.playOdds(set.decorators());
        for (int i = 0; i < heaps; i++) {
            List<int[]> places = places(fit, own);
            if (places.isEmpty())
                return;
            if (decorators) {
                decorators = false;
                if (decorators(fit, own, places))
                    continue;
            }
            if (!own.playOdds(0.4) || !furniture(fit, own, places))
                pile(fit, own, places.get(0), set.loot());
        }
    }

    /** A lamp by the middle of a floor that got none: the ceiling's lights are thrown place by place, and a floor set in
     *  from the walls has few places (27 floors of 163 were dark). */
    private static void light(RealBlocks chunk, int x1, int x2, int y, int z1, int z2) {
        for (int x = Math.max(0, x1 + 1); x <= Math.min(15, x2 - 1); x++)
            for (int z = Math.max(0, z1 + 1); z <= Math.min(15, z2 - 1); z++)
                for (int up = 1; up <= 5; up++)
                    if (chunk.getActualBlock(x, y + up, z).getBlockData().getLightEmission() >= 7)
                        return;
        Furniture.lampIfNone(chunk, Math.max(-1, x1), Math.min(16, x2), y, Math.max(-1, z1), Math.min(16, z2));
    }

    /** The free cells, in a thrown order, those with a wall behind them first. */
    private static List<int[]> places(RoomFit fit, Odds own) {
        List<int[]> walled = new ArrayList<>(), open = new ArrayList<>();
        for (int x = Math.max(0, fit.x1 + 1); x <= Math.min(15, fit.x2 - 1); x++)
            for (int z = Math.max(0, fit.z1 + 1); z <= Math.min(15, fit.z2 - 1); z++)
                if (fit.free(x, z) && fit.canTake(RoomFit.at(x, z)))
                    (wall(fit, x, z) != null ? walled : open).add(new int[] { x, z });
        List<int[]> out = new ArrayList<>(FitBathroom.shuffled(walled, own));
        out.addAll(FitBathroom.shuffled(open, own));
        return out;
    }

    private static BlockFace wall(RoomFit fit, int x, int z) {
        for (BlockFace side : RoomFit.SIDES)
            if (fit.wall(x, z, side) && fit.walkable(x - side.getModX(), z - side.getModZ()))
                return side;
        return null;
    }

    // ---- boxes --------------------------------------------------------------------------------------------

    /** Two to five cells together, the first the highest. */
    private static void pile(RoomFit fit, Odds own, int[] first, double loot) {
        List<int[]> cells = new ArrayList<>();
        int want = 2 + own.getRandomInt(4);
        int[] next = first;
        for (int tries = 0; tries < 12 && cells.size() < want; tries++) {
            if (next != null && fit.free(next[0], next[1]) && fit.canTake(RoomFit.at(next[0], next[1]))) {
                fit.take(RoomFit.at(next[0], next[1]));
                BlockFace wall = wall(fit, next[0], next[1]);
                stack(fit, own, next[0], next[1], wall == null ? RoomFit.SIDES[own.getRandomInt(4)] : wall.getOppositeFace(),
                        cells.isEmpty() ? 2 : 1 + own.getRandomInt(2), loot);
                cells.add(next);
            }
            if (cells.isEmpty())
                return;
            int[] from = cells.get(own.getRandomInt(cells.size()));
            BlockFace way = RoomFit.SIDES[own.getRandomInt(4)];
            next = new int[] { from[0] + way.getModX(), from[1] + way.getModZ() };
        }
    }

    private static void stack(RoomFit fit, Odds own, int x, int z, BlockFace front, int high, double loot) {
        RealBlocks chunk = fit.chunk;
        high = Math.min(high, Math.max(1, fit.headroom(x, z, 4) - 1));
        for (int i = 0; i < high; i++) {
            int y = fit.y + i;
            // (a cardboard box bears nothing: it is the top of its stack)
            if ((i == high - 1 || own.playOdds(0.3)) && box(chunk, own, x, y, z, front))
                return;
            Material crate = own.playOdds(0.4) ? FurnitureTags.pick(FurnitureTags.CRATE, own, 1, 1, 1) : null;
            if (crate != null && chunk.setFurniture(x, y, z, crate, FurnitureTags.facingFor(crate, front))) {
                loot(chunk, own, x, y, z, loot);
                if (!chunk.isSturdyTop(x, y, z))
                    return;
            } else if (own.playOdds(0.35))
                chunk.setBlock(x, y, z, CASE);
            else {
                if (high == 1 && own.playOdds(0.35))
                    chunk.setBlock(x, y, z, Material.CHEST, front);
                else
                    chunk.setBlock(x, y, z, Material.BARREL, own.flipCoin() ? BlockFace.UP : front);
                loot(chunk, own, x, y, z, loot);
            }
        }
    }

    /**
     * A pack's packing box ({@code furniture/moving_box}, empty as shipped). What a box counts or turns by (how many
     * lie there, one of sixteen angles) is thrown: no two heaps alike.
     */
    private static boolean box(RealBlocks chunk, Odds own, int x, int y, int z, BlockFace front) {
        Material box = FurnitureTags.pick(FurnitureTags.MOVING_BOX, own, 1, 1, 1);
        if (box == null)
            return false;
        BlockState state = box.getBlockState();
        boolean thrown = false;
        for (Property<?> p : state.getProperties())
            if (p instanceof IntegerProperty number) {
                List<Integer> values = List.copyOf(number.getPossibleValues());
                state = state.setValue(number, values.get(own.getRandomInt(values.size())));
                thrown = true;
            }
        if (!thrown)
            return chunk.setFurniture(x, y, z, box, FurnitureTags.facingFor(box, front));
        chunk.setBlockState(x, y, z, state);
        return true;
    }

    private static void loot(RealBlocks chunk, Odds own, int x, int y, int z, double loot) {
        if (own.playOdds(loot))
            ContainerLoot.assignAt(chunk, x, y, z, LootLocation.STORAGE_SHED, own);
    }

    // ---- furniture ----------------------------------------------------------------------------------------

    /** Two to four desks or cabinets side by side against a wall, a sheet or a box on some, a chair or two by them. */
    private static boolean furniture(RoomFit fit, Odds own, List<int[]> places) {
        RealBlocks chunk = fit.chunk;
        for (int[] at : places) {
            BlockFace wall = wall(fit, at[0], at[1]);
            if (wall == null)
                return false; // those with a wall come first
            BlockFace front = wall.getOppositeFace();
            int ax = Math.abs(wall.getModZ()), az = Math.abs(wall.getModX()); // along the wall
            if (!fit.free(at[0] + ax, at[1] + az) || !fit.wall(at[0] + ax, at[1] + az, wall))
                continue; // room for one only
            boolean desks = own.playOdds(0.6);
            Material piece = desks ? FurnitureTags.pick(FurnitureTags.DESK, own, 1, 1, 1) : cabinet(own);
            boolean sheets = own.playOdds(0.5);
            int want = 2 + own.getRandomInt(3), stood = 0, x = at[0], z = at[1];
            for (int i = 0; i < want; i++, x += ax, z += az) {
                if (!fit.free(x, z) || !fit.wall(x, z, wall) || !fit.canTake(RoomFit.at(x, z)))
                    break;
                fit.take(RoomFit.at(x, z));
                if (piece != null)
                    chunk.setFurniture(x, fit.y, z, piece, FurnitureTags.facingFor(piece, front));
                else if (desks)
                    chunk.setStairUpsideDown(x, fit.y, z, Material.SPRUCE_STAIRS, wall);
                else
                    chunk.setBlock(x, fit.y, z, Material.BARREL, front);
                stood++;
                if (!chunk.isEmpty(x, fit.y + 1, z) || !chunk.isSturdyTop(x, fit.y, z))
                    continue;
                if (sheets)
                    chunk.setBlock(x, fit.y + 1, z, Material.WHITE_CARPET);
                else if (own.playOdds(0.4))
                    box(chunk, own, x, fit.y + 1, z, front);
            }
            if (stood == 0)
                continue;
            Material chair = FurnitureTags.pick(FurnitureTags.CHAIR, own, 1, 1, 2);
            for (int i = own.getRandomInt(3); i > 0; i--, x += ax, z += az) {
                if (!fit.free(x, z) || !fit.canTake(RoomFit.at(x, z)))
                    break;
                fit.take(RoomFit.at(x, z));
                BlockFace look = RoomFit.SIDES[own.getRandomInt(4)]; // put down anyhow
                if (chair != null)
                    chunk.setFurniture(x, fit.y, z, chair, FurnitureTags.facingFor(chair, look));
                else // (a stair's facing is its back)
                    chunk.setBlock(x, fit.y, z, Material.SPRUCE_STAIRS, look.getOppositeFace());
            }
            return true;
        }
        return false;
    }

    private static Material cabinet(Odds own) {
        Material filing = FurnitureTags.pick(FurnitureTags.FILING_CABINET, own, 1, 1, 1);
        return filing != null ? filing : FurnitureTags.pick(FurnitureTags.CABINET, own, 1, 1, 1);
    }

    // ---- the decorators -----------------------------------------------------------------------------------

    /** Sheets over a piece of the floor by a wall, a scaffold on them two high, a pot and a tub beside it. */
    private static boolean decorators(RoomFit fit, Odds own, List<int[]> places) {
        RealBlocks chunk = fit.chunk;
        for (int[] at : places) {
            BlockFace wall = wall(fit, at[0], at[1]);
            if (wall == null)
                return false;
            if (fit.headroom(at[0], at[1], 4) < 3) // (a floor four high has three under its ceiling)
                continue;
            int ax = Math.abs(wall.getModZ()), az = Math.abs(wall.getModX()), ix = -wall.getModX(), iz = -wall.getModZ();
            List<int[]> sheet = new ArrayList<>();
            for (int along = -1; along <= 1; along++)
                for (int in = 0; in <= 1; in++) {
                    int x = at[0] + ax * along + ix * in, z = at[1] + az * along + iz * in;
                    if (fit.free(x, z))
                        sheet.add(new int[] { x, z });
                }
            if (sheet.size() < 5)
                continue;
            fit.take(RoomFit.at(at[0], at[1]));
            BlockState scaffold = Material.SCAFFOLDING.getBlockState()
                    .setValue(net.minecraft.world.level.block.ScaffoldingBlock.DISTANCE, 0)
                    .setValue(net.minecraft.world.level.block.ScaffoldingBlock.BOTTOM, false);
            chunk.setBlockState(at[0], fit.y, at[1], scaffold);
            chunk.setBlockState(at[0], fit.y + 1, at[1], scaffold);
            int tub = own.getRandomInt(2);
            for (int[] c : sheet) {
                if (c[0] == at[0] && c[1] == at[1])
                    continue;
                boolean side = c[0] - at[0] == ax * (tub * 2 - 1) && c[1] - at[1] == az * (tub * 2 - 1);
                if (side && fit.canTake(RoomFit.at(c[0], c[1]))) {
                    fit.take(RoomFit.at(c[0], c[1]));
                    chunk.setBlock(c[0], fit.y, c[1], own.flipCoin() ? Material.CAULDRON : Material.FLOWER_POT);
                } else
                    chunk.setBlock(c[0], fit.y, c[1], Material.WHITE_CARPET);
            }
            return true;
        }
        return false;
    }
}
