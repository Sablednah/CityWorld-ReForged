package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Things hung on a wall from a cell in front of it: an item frame showing a chosen item, a painting, or a
 * shelf (where the version or a mod has a shelf block) filled from a loot table so its items show. Each needs
 * air at the cell and a real wall behind it ({@link SupportBlocks#isWallBacking}), both inside this chunk, and
 * answers false otherwise so a caller can move on. Entities are constructed directly and added through the
 * region — never {@code Painting.create}/{@code survives()}, which query the real level from the worldgen
 * thread and hang on unloaded chunks (see {@link Furniture}).
 *
 * @see Armoury the vault's weapon frames, the same idiom with an item pool
 */
public final class WallDecor {

    private WallDecor() {
    }

    /**
     * The cells this thread has hung something in, in the chunk it is drawing. A painting or a frame is an entity,
     * which {@code isEmpty} does not see: a picture wider than a block would otherwise be hung across its neighbour.
     */
    private static final ThreadLocal<java.util.HashSet<Long>> HUNG = ThreadLocal.withInitial(java.util.HashSet::new);
    private static final ThreadLocal<long[]> HUNG_IN = ThreadLocal.withInitial(() -> new long[] { Long.MIN_VALUE });

    private static java.util.HashSet<Long> hung(RealBlocks chunk) {
        long key = net.minecraft.world.level.ChunkPos.asLong(chunk.getOriginX() >> 4, chunk.getOriginZ() >> 4);
        java.util.HashSet<Long> set = HUNG.get();
        if (HUNG_IN.get()[0] != key) {
            HUNG_IN.get()[0] = key;
            set.clear();
        }
        return set;
    }

    private static long cell(RealBlocks chunk, int x, int y, int z) {
        return BlockPos.asLong(chunk.getOriginX() + x, y, chunk.getOriginZ() + z);
    }

    /** The in-chunk wall cell behind (x, z) toward {@code wallSide}, if there is air here and a wall there. */
    private static boolean backed(RealBlocks chunk, int x, int y, int z, BlockFace wallSide) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || !chunk.isEmpty(x, y, z) || hung(chunk).contains(cell(chunk, x, y, z)))
            return false;
        int bx = x + wallSide.getModX(), bz = z + wallSide.getModZ();
        return bx >= 0 && bx <= 15 && bz >= 0 && bz <= 15 && chunk.isWallBacking(bx, y, bz, wallSide.getOppositeFace());
    }

    /** An item frame showing {@code item}, on the wall toward {@code wallSide}. */
    public static boolean frame(RealBlocks chunk, int x, int y, int z, BlockFace wallSide, Item item) {
        return item != null && frame(chunk, x, y, z, wallSide, new ItemStack(item));
    }

    /** As above with a prepared stack (a dyed, trimmed piece from {@link Fashion}). */
    public static boolean frame(RealBlocks chunk, int x, int y, int z, BlockFace wallSide, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !backed(chunk, x, y, z, wallSide))
            return false;
        ServerLevelAccessor server = chunk.getServerLevel();
        Direction out = wallSide.getOppositeFace().toDirection();
        if (server == null || out == null)
            return false;
        ItemFrame frame = new ItemFrame(server.getLevel(), new BlockPos(chunk.getOriginX() + x, y, chunk.getOriginZ() + z), out);
        frame.setSilent(true); // setItem would otherwise play a sound on the real level mid-worldgen
        frame.setItem(stack, false);
        server.addFreshEntityWithPassengers(frame);
        hung(chunk).add(cell(chunk, x, y, z));
        return true;
    }

    /** Notes a cell as taken by something hung there by other code (a frame of {@link Furniture}'s). */
    public static void taken(RealBlocks chunk, int x, int y, int z) {
        hung(chunk).add(cell(chunk, x, y, z));
    }

    /**
     * The paintings CityWorld hangs here: the world's look's own (7.4: painting-variant tag {@code
     * cityworld:look/<look>/paintings}), else a pack's for any world ({@code cityworld:paintings}), else every
     * painting a player could place. The first of the three that holds a painting is the whole choice, so a
     * pack's pictures replace the game's and are not mixed in with them.
     */
    public static java.util.List<net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant>> paintings(
            ServerLevelAccessor server) {
        var registry = server.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.PAINTING_VARIANT);
        var tags = new java.util.ArrayList<net.minecraft.tags.TagKey<net.minecraft.world.entity.decoration.PaintingVariant>>();
        String look = MaterialTags.currentLook();
        if (look != null)
            tags.add(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.PAINTING_VARIANT,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld", "look/" + look + "/paintings")));
        tags.add(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.PAINTING_VARIANT,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld", "paintings")));
        tags.add(net.minecraft.tags.PaintingVariantTags.PLACEABLE);
        var variants = new java.util.ArrayList<net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant>>();
        for (var tag : tags) {
            registry.getTagOrEmpty(tag).forEach(variants::add);
            if (!variants.isEmpty())
                break;
        }
        return variants;
    }

    /** A painting on the wall toward {@code wallSide}: see {@link #hangPainting}. */
    public static boolean painting(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace wallSide) {
        if (!backed(chunk, x, y, z, wallSide))
            return false;
        return hangPainting(chunk, odds, x, y, z, wallSide.getOppositeFace());
    }

    /**
     * A painting at a cell the caller has found empty with a wall behind it, facing {@code out}: one of those of
     * {@link #paintings} that fit this wall, a bigger one likelier than a small one where both do (by its area).
     * (Until 7.4 only one-block paintings were hung, the only size whose space was checked: a pack's wide and
     * tall pictures were never seen. Owner, 2026-11-28: "only appearing in 1x1 paintings".) A picture's whole
     * rectangle must be empty cells of this chunk with a real wall behind every one, nothing hung in any of them,
     * and no lower than the cell under this one. One roll, whatever fits.
     */
    public static boolean hangPainting(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace out) {
        ServerLevelAccessor server = chunk.getServerLevel();
        Direction facing = out.toDirection();
        if (server == null || facing == null || facing.getAxis().isVertical())
            return false;
        var variants = paintings(server);
        if (variants.isEmpty())
            return false;
        Direction side = facing.getCounterClockWise();
        var fits = new java.util.HashMap<Integer, Boolean>();
        var able = new java.util.ArrayList<net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant>>();
        int total = 0;
        for (var variant : variants) {
            int w = wide(variant), h = tall(variant);
            if (fits.computeIfAbsent(w * 64 + h, k -> fits(chunk, x, y, z, out, side, w, h))) {
                able.add(variant);
                total += w * h;
            }
        }
        if (able.isEmpty())
            return false;
        int roll = odds.getRandomInt(total);
        var chosen = able.get(0);
        for (var variant : able) {
            chosen = variant;
            roll -= wide(variant) * tall(variant);
            if (roll < 0)
                break;
        }
        var painting = new net.minecraft.world.entity.decoration.Painting(server.getLevel(),
                new BlockPos(chunk.getOriginX() + x, y, chunk.getOriginZ() + z), facing, chosen);
        server.addFreshEntityWithPassengers(painting);
        int w = wide(chosen), h = tall(chosen);
        for (int i = from(w); i <= to(w); i++)
            for (int j = from(h); j <= to(h); j++)
                hung(chunk).add(cell(chunk, x + side.getStepX() * i, y + j, z + side.getStepZ() * i));
        return true;
    }

    /** A painting's size in blocks (1.20.1's variant gives pixels, sixteen to a block). */
    private static int wide(net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant> variant) {
        return variant.value().getWidth() / 16;
    }

    private static int tall(net.minecraft.core.Holder<net.minecraft.world.entity.decoration.PaintingVariant> variant) {
        return variant.value().getHeight() / 16;
    }

    /** Where a painting so many cells long begins and ends about its own cell (the game's own rule: an even one reaches one further on). */
    private static int from(int size) {
        return size % 2 == 0 ? -(size / 2 - 1) : -(size - 1) / 2;
    }

    private static int to(int size) {
        return size % 2 == 0 ? size / 2 : (size - 1) / 2;
    }

    private static boolean fits(RealBlocks chunk, int x, int y, int z, BlockFace out, Direction side, int w, int h) {
        if (from(h) < -1)
            return false;
        java.util.HashSet<Long> taken = hung(chunk);
        for (int i = from(w); i <= to(w); i++)
            for (int j = from(h); j <= to(h); j++) {
                int cx = x + side.getStepX() * i, cz = z + side.getStepZ() * i, cy = y + j;
                if (taken.contains(cell(chunk, cx, cy, cz)))
                    return false;
                if (i == 0 && j == 0)
                    continue; // the caller's own cell
                int bx = cx - out.getModX(), bz = cz - out.getModZ();
                if (cx < 0 || cx > 15 || cz < 0 || cz > 15 || bx < 0 || bx > 15 || bz < 0 || bz > 15
                        || !chunk.isEmpty(cx, cy, cz) || !chunk.isWallBacking(bx, cy, bz, out))
                    return false;
            }
        return true;
    }

    /**
     * A shelf from {@code #cityworld:furniture/shelf} against the wall toward {@code wallSide}, filled now from
     * loot table {@code table} so it shows its goods. False where no shelf block exists (older versions, no mod).
     */
    public static boolean shelf(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace wallSide, String table) {
        return shelf(chunk, odds, x, y, z, wallSide, table, FurnitureTags.pick(FurnitureTags.SHELF, odds));
    }

    /** As above with the shelf block chosen by the caller — one per shop, so a shop's shelves match. */
    public static boolean shelf(RealBlocks chunk, Odds odds, int x, int y, int z, BlockFace wallSide, String table,
            Material shelf) {
        if (!backed(chunk, x, y, z, wallSide))
            return false;
        if (shelf == null)
            return false;
        if (!chunk.setFurniture(x, y, z, shelf, FurnitureTags.facingFor(shelf, wallSide.getOppositeFace())))
            return false;
        ContainerLoot.assignTableAt(chunk, x, y, z, table, odds);
        return true;
    }
}
