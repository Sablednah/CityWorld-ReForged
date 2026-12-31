package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * A spawn file's {@code "structure"} (7.4): a structure template (a structure block's {@code .nbt}, read from
 * {@code data/<ns>/structure/}) stood against a wall and stacked up it, a piece every {@code every} blocks (the
 * template's height if unset), for as long as each piece's box is open air in this chunk with a building behind every
 * cell of its back — so a fire escape climbs to the roof and no further. {@code structure_bottom} is the lowest piece
 * and {@code structure_top} the highest (each defaults to {@code structure}); {@code stack} caps the pieces (with
 * at least two, bottom and top, or none at all when a bottom or top is named).
 *
 * <p>A template is built as if against a wall on its south side (+z), facing north, and is turned to face away from
 * the spot's wall, sliding along the wall to where most pieces fit. Its anchor is the template's cell (0, 0, depth-1):
 * the bottom west corner of the back row. Only the cells it fills count: each must be open air (in this chunk, or up
 * to four cells past its edge), and
 * two thirds of those in its back row must have a block behind them (a piece with nothing in its back row hangs
 * from the pieces above it). Its air and structure voids are not placed, so a piece taller than {@code every} runs
 * up into the open cells of the one above it.</p>
 *
 * <p><b>Standing</b> (7.4): at a spot that is not a wall's ({@code market}, {@code sidewalk}, {@code roof},
 * {@code outdoors}…) the template stands on the ground instead: one piece, its front (north, -z) turned to the
 * spot's heading (a market stall's faces the street's middle, a pavement's the road), every filled cell open air
 * and every cell of its bottom layer on a floor. {@code stack}, {@code every} and the bottom and top pieces are a
 * wall's and are not read. With a {@code lift} the piece <b>hovers</b> that far above its spot: its cells are open
 * air where it hangs, and it needs no floor of its own (a patrol craft over a roof).</p>
 */
final class SpawnStructures {

    private SpawnStructures() {
    }

    /** How far past its chunk's edge a piece may reach. */
    private static final int OVERHANG = 4;

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static void stackUp(RealBlocks chunk, Spawns.Spawn spawn, int x, int y, int z, int yaw, Odds odds) {
        stackUp(chunk, spawn, x, y, z, yaw, odds, false);
    }

    /**
     * {@code standing}: the piece stands on the ground at a spot that is not a wall's (a market street, a pavement, a
     * roof): one piece, turned to the spot's heading, every filled cell open air and every cell of its bottom layer
     * on something to stand on. A kiosk, a parked truck, a stall with a corner in it.
     */
    static boolean stackUp(RealBlocks chunk, Spawns.Spawn spawn, int x, int y, int z, int yaw, Odds odds,
            boolean standing) {
        if (!(chunk.getWorld() instanceof WorldGenRegion region))
            return false;
        Optional<StructureTemplate> middle = template(region, spawn.structure().get());
        if (middle.isEmpty())
            return false;
        StructureTemplate mid = middle.get();
        StructureTemplate bottom = spawn.structureBottom().flatMap(t -> template(region, t)).orElse(mid);
        StructureTemplate top = spawn.structureTop().flatMap(t -> template(region, t)).orElse(mid);
        boolean ends = !standing && (spawn.structureBottom().isPresent() || spawn.structureTop().isPresent());
        // lifted off its spot (the caller has added the file's lift to y), a standing piece hovers
        boolean hover = standing && spawn.lift() > 0;
        int every = spawn.every() > 0 ? spawn.every() : Math.max(1, mid.getSize().getY());
        Direction face = Direction.fromYRot(yaw);
        Rotation rotation = switch (face) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        // how many pieces stand, each fitting where it goes (the bottom one first, the middle one above it; the top
        // one is checked where it lands). The spot may be anywhere along the wall the piece covers: it
        // slides along the wall (from a random start) to the first place where the most pieces stand
        int cap = standing ? 1 : Math.max(1, spawn.stack());
        Direction along = rotation.rotate(Direction.EAST);
        int width = mid.getSize().getX(), start = odds.getRandomInt(Math.max(1, width)), best = 0, bestShift = 0;
        for (int i = 0; i < width; i++) {
            int shift = (start + i) % width, sx = x - along.getStepX() * shift, sz = z - along.getStepZ() * shift;
            int n = 0;
            while (n < cap && fits(chunk, n == 0 && ends ? bottom : mid, rotation, face, sx, y + n * every, sz, standing,
                    spawn.view(), hover))
                n++;
            if (n > best) {
                best = n;
                bestShift = shift;
            }
        }
        x -= along.getStepX() * bestShift;
        z -= along.getStepZ() * bestShift;
        List<StructureTemplate> pieces = new ArrayList<>();
        for (int k = 0; k < best; k++)
            pieces.add(mid);
        if (ends && pieces.size() < 2)
            return false;
        if (pieces.isEmpty())
            return false;
        if (ends) {
            pieces.set(0, bottom);
            // the top piece where the last middle one fitted; if it does not, one level lower
            while (pieces.size() >= 2
                    && !fits(chunk, top, rotation, face, x, y + (pieces.size() - 1) * every, z, false, spawn.view(), false))
                pieces.remove(pieces.size() - 1);
            if (pieces.size() < 2)
                return false;
            pieces.set(pieces.size() - 1, top);
        }
        RandomSource random = RandomSource.create(odds.getRandomLong());
        for (int k = 0; k < pieces.size(); k++) {
            StructureTemplate t = pieces.get(k);
            BlockPos anchor = anchor(t);
            // (y as the city is drawn: the region it is placed into raises it on vanilla land, as it does every block)
            BlockPos spot = new BlockPos(chunk.getBlockX(x), y + k * every, chunk.getBlockZ(z));
            StructurePlaceSettings settings = settings(rotation, anchor);
            if (standing && !hover) {
                // stood on a slab pavement it would float half a block: the slabs under it are made whole
                BlockPos origin = new BlockPos(x, y, z).subtract(anchor);
                for (Cell cell : cells(t)) {
                    if (cell.pos().getY() != 0)
                        continue;
                    BlockPos at = StructureTemplate.calculateRelativePosition(settings, cell.pos()).offset(origin);
                    if (Spawns.bottomSlab(chunk, at.getX(), at.getY() - 1, at.getZ())) {
                        var under = chunk.getActualBlock(at.getX(), at.getY() - 1, at.getZ());
                        under.setBlockData(under.getBlockData().setValue(
                                net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE,
                                net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), false);
                    }
                }
            }
            t.placeInWorld((ServerLevelAccessor) region, spot.subtract(anchor), spot.subtract(anchor), settings, random,
                    Block.UPDATE_CLIENTS);
        }
        return true;
    }

    static Optional<StructureTemplate> template(WorldGenRegion region, String id) {
        Identifier key = Identifier.tryParse(id);
        Optional<StructureTemplate> t = key == null ? Optional.empty() : region.getLevel().getStructureTemplateManager().get(key);
        if (t.isEmpty() && WARNED.add(id))
            CityWorldMod.LOGGER.warn("CityWorld spawns: no structure template '{}' (data/<ns>/structure/<path>.nbt)", id);
        return t;
    }

    private static BlockPos anchor(StructureTemplate t) {
        return new BlockPos(0, 0, Math.max(0, t.getSize().getZ() - 1));
    }

    private static StructurePlaceSettings settings(Rotation rotation, BlockPos anchor) {
        return new StructurePlaceSettings().setRotation(rotation).setRotationPivot(anchor).setIgnoreEntities(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
    }

    /** The template's filled cells (not air, not structure void): a room file's (RoomFiles) are checked by these. */
    static List<BlockPos> filledCells(StructureTemplate t) {
        List<BlockPos> out = new ArrayList<>();
        for (Cell c : cells(t))
            out.add(c.pos());
        return out;
    }

    /** The template's filled cells (not air, not structure void), read once from its saved form. */
    /** A filled cell, and whether its block hangs off the wall behind it (it has a facing: a ladder). */
    private record Cell(BlockPos pos, boolean hangs) {
    }

    private static final java.util.Map<StructureTemplate, List<Cell>> CELLS = java.util.Collections
            .synchronizedMap(new java.util.WeakHashMap<>());

    private static List<Cell> cells(StructureTemplate t) {
        return CELLS.computeIfAbsent(t, template -> {
            net.minecraft.nbt.CompoundTag saved = template.save(new net.minecraft.nbt.CompoundTag());
            List<String> names = new ArrayList<>();
            List<Boolean> faced = new ArrayList<>();
            for (net.minecraft.nbt.Tag p : saved.getListOrEmpty("palette")) {
                var c = p instanceof net.minecraft.nbt.CompoundTag tag ? tag : new net.minecraft.nbt.CompoundTag();
                // 26.3 saves a state as {id, properties} (NbtUtils.writeBlockState); earlier lines wrote {Name,
                // Properties}. Read as "Name" only, every cell was empty, so every piece "hung from the one above":
                // fire escapes stacked up past the roof and over the street (owner's 26.3 world, 2026-12-05)
                names.add(c.getStringOr("id", c.getStringOr("Name", "")));
                faced.add(c.getCompoundOrEmpty("properties").contains("facing")
                        || c.getCompoundOrEmpty("Properties").contains("facing"));
            }
            List<Cell> out = new ArrayList<>();
            for (net.minecraft.nbt.Tag e : saved.getListOrEmpty("blocks")) {
                if (!(e instanceof net.minecraft.nbt.CompoundTag c))
                    continue;
                int state = c.getIntOr("state", -1);
                String name = state >= 0 && state < names.size() ? names.get(state) : "";
                if (name.isEmpty() || name.equals("minecraft:air") || name.equals("minecraft:structure_void"))
                    continue;
                int[] pos = c.getIntArray("pos").orElse(null);
                if (pos == null) {
                    var list = c.getListOrEmpty("pos");
                    if (list.size() != 3)
                        continue;
                    pos = new int[] { list.getIntOr(0, 0), list.getIntOr(1, 0), list.getIntOr(2, 0) };
                }
                out.add(new Cell(new BlockPos(pos[0], pos[1], pos[2]), faced.get(state)
                        && !name.contains("stairs")));
            }
            return List.copyOf(out);
        });
    }

    /**
     * Every cell the piece fills, turned, is open air in this chunk; two thirds of the filled cells of its back row
     * (the row against the wall) have a block behind them (glass counts: a fire escape passes windows), and every
     * one that hangs off the wall (a block with a facing, not stairs: a ladder) does.
     */
    private static boolean fits(RealBlocks chunk, StructureTemplate t, Rotation rotation, Direction face, int x, int y,
            int z, boolean standing, int view, boolean hover) {
        BlockPos anchor = anchor(t);
        StructurePlaceSettings settings = settings(rotation, anchor);
        BlockPos origin = new BlockPos(x, y, z).subtract(anchor);
        int back = anchor.getZ(), backRow = 0, backedRow = 0;
        for (Cell cell : cells(t)) {
            BlockPos at = StructureTemplate.calculateRelativePosition(settings, cell.pos()).offset(origin);
            // a piece may overhang the next chunk by up to four cells (a feature writes past its own chunk too):
            // most buildings stand a block in from their chunk's edge, so a fire escape two deep hangs over the
            // pavement next door, as a real one does. Kept inside the chunk it fitted almost nowhere.
            if (at.getX() < -OVERHANG || at.getX() > 15 + OVERHANG || at.getZ() < -OVERHANG || at.getZ() > 15 + OVERHANG
                    || at.getY() < 1 || at.getY() >= Spawns.worldTop(chunk))
                return false;
            if (!chunk.isEmpty(at.getX(), at.getY(), at.getZ()))
                return false;
            // nor in a street door's way (8.2)
            if (chunk.isBeforeKeptDoor(at.getX(), at.getY(), at.getZ()))
                return false;
            // nothing hangs before the wall a building's name is on (8.2)
            int off = 1 + back - cell.pos().getZ();
            if (!standing && chunk.isLettered(at.getX() - face.getStepX() * off, at.getY(), at.getZ() - face.getStepZ() * off))
                return false;
            // "view": every cell of the piece's front row looks out on open air (a board's panels, not its legs)
            if (view > 0 && cell.pos().getZ() == 0 && !Spawns.clearView(chunk, at.getX(), at.getY(), at.getZ(), face, view))
                return false;
            if (standing) {
                // a standing piece needs its floor, not a wall: something to stand on under its bottom layer
                // (one that hovers needs none)
                if (!hover && cell.pos().getY() == 0 && !chunk.isSturdyTop(at.getX(), at.getY() - 1, at.getZ())
                        && !Spawns.bottomSlab(chunk, at.getX(), at.getY() - 1, at.getZ()))
                    return false;
            } else if (cell.pos().getZ() == back) {
                backRow++;
                boolean backed = !chunk.isEmpty(at.getX() - face.getStepX(), at.getY(), at.getZ() - face.getStepZ());
                if (backed)
                    backedRow++;
                else if (cell.hangs())
                    return false; // a ladder (anything that faces off a wall) needs the wall
            }
        }
        // the rest of the back row bolts across what is there: a window, a broken one, a narrower wall
        // (a piece with nothing in its back row hangs from the pieces above it: a drop ladder under a landing)
        return standing || backRow == 0 || backedRow * 3 >= backRow * 2;

    }
}
