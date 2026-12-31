package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.Rural.GardenLot;
import me.daddychurchill.CityWorld.Plats.Rural.HouseLot;
import me.daddychurchill.CityWorld.Plugins.CoverProvider.CoverageType;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * The gardens of a neighbourhood's houses (8.2; owner, 2026-12-28: "fence/hedge off the little houses to make
 * gardens, and allow houses to sometimes claim a lot behind them for a back yard ... maybe sometimes if we have
 * House-garden-house the garden lot can be half for each house"; "mailboxes for the streets outside house").
 *
 * <p><b>Who fences what.</b> Every chunk is drawn alone, so the fences of a street are one lattice that each lot
 * can work out for itself, from the plan and the seed and nothing drawn: a lot with a garden (a house that rolled
 * one, or a back yard) fences its own north and west edges; its south and east edges only where the neighbour
 * there fences nothing (open land, a house with no garden); always its own edge along a road; and nothing between
 * a house and the back yard that is its own. Where two lines would meet only corner to corner, the lot whose
 * corner lies between them stands a post in it ({@link #joins}).
 *
 * <p>A house lot lies a block below the pavement, so along a road the fence stands on a low wall and the gate has
 * a step down behind it; elsewhere it stands on the ground. A hedge is two leaves high off the road, so its top
 * runs level with the roadside one.
 *
 * <p>No dice of the lot are thrown: every choice here is by the seed and the chunk, so a house is the same house
 * with or without its garden. Worlds made with 8.2 or later ({@code generator.flatWalls}), setting
 * {@code cities.lots.gardens}.
 */
public final class Gardens {

    public static final int N = 0, S = 1, W = 2, E = 3;
    private static final int[] DX = { 0, 0, -1, 1 }, DZ = { -1, 1, 0, 0 };
    private static final int[] OPPOSITE = { S, N, E, W };
    private static final BlockFace[] FACE = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };
    private static final long SALT = 0x67617264656EL;

    /** What a lot is to the gardens. */
    public enum Kind {
        NONE, ROAD, HOUSE, GARDEN
    }

    public enum Style {
        PICKET, FENCE, HEDGE
    }

    private Gardens() {
    }

    public static CityWorldSettingsData.Gardens settings(CityWorldGenerator generator) {
        return generator.getSettings().cities.lots().gardens();
    }

    public static boolean enabled(CityWorldGenerator generator) {
        return generator.flatWalls && settings(generator).enabled();
    }

    // a number from 0 to 1 for this chunk and this question
    private static double unit(CityWorldGenerator generator, int cx, int cz, int what) {
        return (RoomFiles.mix(generator.getWorldSeed(), SALT, cx, cz, what) >>> 11) * 0x1.0p-53;
    }

    private static int pick(CityWorldGenerator generator, int cx, int cz, int what, int of) {
        return (int) Math.floorMod(RoomFiles.mix(generator.getWorldSeed(), SALT, cx, cz, what), (long) of);
    }

    // ------------------------------------------------------------------------------------------------ the plan

    /**
     * While a neighbourhood is planned: an empty lot that touches a house and no road is, by
     * {@code gardens.backYards}, a back yard. Only this platmap is read.
     */
    public static void claimBackYards(CityWorldGenerator generator, PlatMap platmap) {
        if (!enabled(generator))
            return;
        double odds = settings(generator).backYards();
        List<int[]> yards = new ArrayList<>();
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++) {
                if (platmap.getLot(x, z) != null)
                    continue;
                boolean house = false, road = false;
                for (int s = 0; s < 4; s++) {
                    PlatLot beside = platmap.getLot(x + DX[s], z + DZ[s]);
                    house |= beside != null && beside.getClass() == HouseLot.class;
                    road |= platmap.isExistingRoad(x + DX[s], z + DZ[s]);
                }
                if (house && !road && unit(generator, platmap.originX + x, platmap.originZ + z, 7) < odds)
                    yards.add(new int[] { x, z });
            }
        // set after the sweep: a yard is a yard by the houses round it, never by another yard
        for (int[] at : yards)
            platmap.setLot(at[0], at[1], new GardenLot(platmap, platmap.originX + at[0], platmap.originZ + at[1]));
    }

    /** The platmap a chunk is planned in: the caller's own, else its own (drawing only: this may plan it). */
    private static PlatMap mapOf(CityWorldGenerator generator, PlatMap own, int cx, int cz) {
        if (own != null && own.inBounds(cx - own.originX, cz - own.originZ))
            return own;
        return generator.getPlatMap(cx, cz);
    }

    static Kind kindAt(CityWorldGenerator generator, PlatMap own, int cx, int cz) {
        PlatMap map = mapOf(generator, own, cx, cz);
        if (map == null)
            return Kind.NONE;
        int x = cx - map.originX, z = cz - map.originZ;
        if (!map.inBounds(x, z))
            return Kind.NONE;
        if (map.isExistingRoad(x, z))
            return Kind.ROAD;
        PlatLot lot = map.getLot(x, z);
        if (lot instanceof GardenLot)
            return Kind.GARDEN;
        return lot != null && lot.getClass() == HouseLot.class ? Kind.HOUSE : Kind.NONE;
    }

    /** Whether a house has a garden of its own to fence: it stands beside a road, and {@code gardens.fenced}. */
    public static boolean fencedHouse(CityWorldGenerator generator, PlatMap own, int cx, int cz) {
        if (unit(generator, cx, cz, 1) >= settings(generator).fenced())
            return false;
        for (int s = 0; s < 4; s++)
            if (kindAt(generator, own, cx + DX[s], cz + DZ[s]) == Kind.ROAD)
                return true;
        return false;
    }

    private static boolean fences(CityWorldGenerator generator, PlatMap own, int cx, int cz) {
        Kind kind = kindAt(generator, own, cx, cz);
        return kind == Kind.GARDEN || kind == Kind.HOUSE && fencedHouse(generator, own, cx, cz);
    }

    /**
     * Whose a back yard is. {@code low} and {@code high} are the sides the owning houses are on (-1: nobody's).
     * A yard of one house has the same side in both. A yard two houses share ({@code split}) has a fence
     * across its middle, west to east when {@code acrossZ} (the halves lie north and south) and north to south
     * when not; {@code low} owns the north or west half, {@code high} the south or east one.
     *
     * <p>Streets are five chunks apart, so a block of houses is four lots deep and the two lots in its middle
     * each have a house on one side and another round the corner from it: the two houses that share a yard are
     * mostly at right angles. One has its half along its whole back fence, the other reaches its half over the
     * end of its side fence.
     */
    public record Yard(boolean split, boolean acrossZ, int low, int high) {
        /** The cells of the yard's edge on {@code side} with no fence, as {from, to}, or null: the owner's way in. */
        int[] span(int side) {
            if (!split)
                return side == low ? new int[] { 0, 15 } : null;
            boolean along = acrossZ ? side == N || side == S : side == W || side == E;
            if (along)
                // this edge lies along one half only
                return (side == N || side == W ? low : high) == side ? new int[] { 0, 15 } : null;
            return low == side ? new int[] { 0, 7 } : high == side ? new int[] { 9, 15 } : null;
        }
    }

    public static Yard yardAt(CityWorldGenerator generator, PlatMap own, int cx, int cz) {
        int[] sides = new int[4];
        int houses = 0;
        for (int s = 0; s < 4; s++)
            if (kindAt(generator, own, cx + DX[s], cz + DZ[s]) == Kind.HOUSE)
                sides[houses++] = s;
        if (houses == 0)
            return new Yard(false, false, -1, -1);
        int a = sides[pick(generator, cx, cz, 4, houses)];
        if (houses == 1 || unit(generator, cx, cz, 3) >= settings(generator).shared())
            return new Yard(false, false, a, a);
        int b = a;
        for (int nth = pick(generator, cx, cz, 13, houses - 1), i = 0; i < houses; i++)
            if (sides[i] != a && nth-- == 0)
                b = sides[i];
        if (b == OPPOSITE[a])
            return new Yard(true, a == N || a == S, Math.min(a, b), Math.max(a, b));
        int ns = a == N || a == S ? a : b, we = a == N || a == S ? b : a;
        // across the yard one way or the other: the house whose side the fence runs along has its own half
        if (unit(generator, cx, cz, 14) < 0.5)
            return new Yard(true, true, ns == N ? ns : we, ns == N ? we : ns);
        return new Yard(true, false, we == W ? we : ns, we == W ? ns : we);
    }

    /** Whether nothing stands in cell {@code t} of the edge between this lot and the one on {@code side}. */
    private static boolean open(CityWorldGenerator generator, PlatMap own, int cx, int cz, int side, int t) {
        Kind here = kindAt(generator, own, cx, cz), there = kindAt(generator, own, cx + DX[side], cz + DZ[side]);
        int[] span = null;
        if (here == Kind.GARDEN && there == Kind.HOUSE)
            span = yardAt(generator, own, cx, cz).span(side);
        else if (here == Kind.HOUSE && there == Kind.GARDEN)
            span = yardAt(generator, own, cx + DX[side], cz + DZ[side]).span(OPPOSITE[side]);
        return span != null && t >= span[0] && t <= span[1];
    }

    /**
     * Whether this lot fences cell {@code t} of its OWN edge on {@code side} (the rule at the head of the class;
     * {@code t} is the cell's x on a north or south edge, its z on a west or east one).
     */
    static boolean draws(CityWorldGenerator generator, PlatMap own, int cx, int cz, int side, int t) {
        if (!fences(generator, own, cx, cz))
            return false;
        if (kindAt(generator, own, cx + DX[side], cz + DZ[side]) == Kind.ROAD)
            return true;
        if (open(generator, own, cx, cz, side, t))
            return false;
        if (side == N || side == W)
            return true;
        return !fences(generator, own, cx + DX[side], cz + DZ[side]);
    }

    // a lot's corner cell stands in a fence line: either edge that meets there is drawn in it
    private static boolean cornerDrawn(CityWorldGenerator generator, PlatMap own, int cx, int cz, int ns, int we) {
        return draws(generator, own, cx, cz, ns, we == W ? 0 : 15) || draws(generator, own, cx, cz, we, ns == N ? 0 : 15);
    }

    /**
     * Whether this lot stands a post in its corner ({@code ns} and {@code we} name it) though neither of its own
     * edges there is fenced: the line of the lot across the one edge and the line of the lot across the other
     * would meet corner to corner, with nothing in the fourth cell either, and a corner to corner meeting is a
     * way through.
     */
    private static boolean joins(CityWorldGenerator generator, PlatMap own, int cx, int cz, int ns, int we) {
        if (!fences(generator, own, cx, cz))
            return false;
        int nz = cz + DZ[ns], wx = cx + DX[we];
        return cornerDrawn(generator, own, cx, nz, OPPOSITE[ns], we)
                && cornerDrawn(generator, own, wx, cz, ns, OPPOSITE[we])
                && !cornerDrawn(generator, own, wx, nz, OPPOSITE[ns], OPPOSITE[we]);
    }

    // ------------------------------------------------------------------------------------------- what it is of

    /** What one garden is made of. */
    /** {@code stone}: a thin stepping stone the way to the door is laid in on the grass, or null: the path is paved. */
    private record Look(Style style, Material fence, Material gate, Material wall, Material path, Material step,
            Material stone) {
        boolean hedge() {
            return style == Style.HEDGE;
        }
    }

    private static Material stairsOf(Material stone) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(stone.getBlock()).toString();
        for (String name : new String[] { id + "_stairs", id.endsWith("s") ? id.substring(0, id.length() - 1) + "_stairs" : id }) {
            Material stairs = Material.of(name);
            if (stairs.getBlock() instanceof net.minecraft.world.level.block.StairBlock)
                return stairs;
        }
        return null;
    }

    private static Material from(List<Material> pool, CityWorldGenerator generator, int cx, int cz, int what,
            Material otherwise) {
        return pool.isEmpty() ? otherwise : pool.get(pick(generator, cx, cz, what, pool.size()));
    }

    /** The fence, hedge or picket fence of the garden whose house (or yard) is at this chunk. */
    private static Look lookOf(CityWorldGenerator generator, int cx, int cz) {
        CityWorldSettingsData.Gardens set = settings(generator);
        List<Material> pickets = MaterialTags.resolve(MaterialTags.FITTINGS_GARDEN_FENCE);
        List<Material> hedges = MaterialTags.resolve(MaterialTags.FITTINGS_HEDGE);
        List<Material> woods = new ArrayList<>();
        for (Material fence : MaterialTags.resolve(MaterialTags.FITTINGS_FENCE))
            if (fence.getBlock() instanceof net.minecraft.world.level.block.FenceBlock)
                woods.add(fence);
        // no picket fence installed: its share goes to the plain fence; sand for ground: nothing to root a hedge in
        double picket = pickets.isEmpty() ? 0 : set.picket(), fence = set.fence() + (pickets.isEmpty() ? set.picket() : 0);
        double hedge = hedges.isEmpty() || generator.getSettings().includeDecayedNature ? 0 : set.hedge();
        double roll = unit(generator, cx, cz, 2) * (picket + fence + hedge);
        Style style = roll < picket ? Style.PICKET : roll < picket + fence || hedge <= 0 ? Style.FENCE : Style.HEDGE;
        // the garden's stone: its path, and where that stone has stairs the low wall under a roadside fence and
        // the step behind the gate too
        Material path = from(MaterialTags.resolve(MaterialTags.FITTINGS_GARDEN_PATH), generator, cx, cz, 5,
                Material.STONE_BRICKS);
        Material step = stairsOf(path), wall = path;
        if (step == null) {
            wall = Material.STONE_BRICKS;
            step = Material.STONE_BRICK_STAIRS;
        }
        // some gardens' way to the door is stepping stones on the grass: a pack's thin stone (the zen garden's:
        // palette part park/zen_step), where there is one
        Material stone = unit(generator, cx, cz, 11) < set.steppingStones() ? Palettes.pick(generator,
                Palettes.Part.PARK_ZEN_STEP, Palettes.drawingDistrict(), cx, cz, null) : null;
        if (stone != null && stone.getBlockState().isCollisionShapeFullBlock(
                net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO))
            stone = null;
        Material line, gate = Material.OAK_FENCE_GATE;
        if (style == Style.HEDGE) {
            line = from(hedges, generator, cx, cz, 8, Material.OAK_LEAVES);
            // a hedge stands on the ground itself, banked up to the pavement along the road
            return new Look(style, line, gate, generator.oreProvider.surfaceMaterial, path, step, stone);
        }
        line = from(style == Style.PICKET ? pickets : woods, generator, cx, cz, 8, Material.OAK_FENCE);
        // a fence's gate is the block named as the fence with _gate after it (vanilla's are; a pack's must be)
        Material named = Material.of(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(line.getBlock()) + "_gate");
        if (named.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock)
            gate = named;
        return new Look(style, line, gate, wall, path, step, stone);
    }

    // -------------------------------------------------------------------------------------------------- drawing

    // grass, a flower, a layer of snow: what a neighbouring chunk's plants left in the way is no obstacle
    private static boolean plant(RealBlocks chunk, int x, int y, int z) {
        net.minecraft.world.level.block.state.BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
        return !state.isAir() && state.getFluidState().isEmpty()
                && (state.canBeReplaced() || state.is(net.minecraft.tags.BlockTags.FLOWERS));
    }

    private static boolean clear(RealBlocks chunk, int x, int y, int z) {
        return chunk.isEmpty(x, y, z) || plant(chunk, x, y, z);
    }

    private static boolean floorAt(RealBlocks chunk, int x, int y, int z) {
        return x >= 0 && x < 16 && z >= 0 && z < 16 && clear(chunk, x, y, z) && clear(chunk, x, y + 1, z)
                && !clear(chunk, x, y - 1, z);
    }

    // a block of the garden's, and no half of a tall plant left over it
    private static void set(RealBlocks chunk, int x, int y, int z, Material block) {
        chunk.setBlock(x, y, z, block);
        if (plant(chunk, x, y + 1, z))
            chunk.setBlock(x, y + 1, z, Material.AIR);
    }

    private static void leaf(RealBlocks chunk, int x, int y, int z, Material leaves) {
        chunk.setLeaves(x, y, z, leaves);
        if (plant(chunk, x, y + 1, z))
            chunk.setBlock(x, y + 1, z, Material.AIR);
    }

    /** A cell of the way to the door: paved, or a stepping stone laid on the grass (never over a gate or a step). */
    private static void way(RealBlocks chunk, int x, int y, int z, Look look) {
        if (look.stone() == null)
            pave(chunk, x, y, z, look);
        else if (clear(chunk, x, y, z) && !clear(chunk, x, y - 1, z))
            set(chunk, x, y, z, look.stone());
    }

    private static net.minecraft.world.level.block.state.BlockState alongAxis(Material material, boolean alongX) {
        net.minecraft.world.level.block.state.BlockState state = material.getBlockState();
        net.minecraft.core.Direction.Axis axis = alongX ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z;
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS))
            return state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS, axis);
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS))
            return state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, axis);
        return state;
    }

    /** A cell of path: the ground itself, and nothing growing on it. */
    private static void pave(RealBlocks chunk, int x, int y, int z, Look look) {
        chunk.setBlock(x, y - 1, z, look.path());
        if (plant(chunk, x, y, z))
            set(chunk, x, y, z, Material.AIR);
    }

    /**
     * On which sides the pavement stands a whole block above the garden. A lot lies at street level and so does a
     * pavement that is flush or a slab: a fence stands on the ground there and a gate needs no step. Beside a
     * pavement of whole blocks the fence stands on a low wall, level with it, and the gate has a step behind it.
     * Read from the pavement itself, which is laid before anything is drawn.
     */
    private static boolean[] raisedSides(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cx,
            int cz, int y) {
        boolean[] raised = new boolean[4];
        for (int s = 0; s < 4; s++) {
            if (kindAt(generator, platmap, cx + DX[s], cz + DZ[s]) != Kind.ROAD)
                continue;
            int whole = 0;
            for (int t : new int[] { 4, 7, 11 }) {
                int x = s == W ? -1 : s == E ? 16 : t, z = s == N ? -1 : s == S ? 16 : t;
                if (chunk.getActualBlock(x, y, z).getBlockData().isCollisionShapeFullBlock(
                        net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO))
                    whole++;
            }
            raised[s] = whole >= 2;
        }
        return raised;
    }

    /**
     * The fence round a lot: every cell of an edge it draws, and a corner post where {@link #joins} asks. A cell
     * something stands in is left; {@code skip} names cells kept for a gate, a mailbox or a doorstep (x * 16 + z).
     */
    private static void ring(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int cx, int cz, int y,
            Look look, boolean decayed, java.util.Set<Integer> skip, boolean[] raised) {
        boolean[] road = new boolean[4];
        for (int s = 0; s < 4; s++)
            road[s] = kindAt(generator, platmap, cx + DX[s], cz + DZ[s]) == Kind.ROAD;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                boolean n = z == 0, s = z == 15, w = x == 0, e = x == 15;
                if (!n && !s && !w && !e)
                    continue;
                boolean line = n && draws(generator, platmap, cx, cz, N, x) || s && draws(generator, platmap, cx, cz, S, x)
                        || w && draws(generator, platmap, cx, cz, W, z) || e && draws(generator, platmap, cx, cz, E, z);
                boolean front = line && (n && road[N] || s && road[S] || w && road[W] || e && road[E]);
                boolean up = line && (n && raised[N] || s && raised[S] || w && raised[W] || e && raised[E]);
                if (!line && (n || s) && (w || e))
                    line = joins(generator, platmap, cx, cz, n ? N : S, w ? W : E);
                if (!line || skip.contains(x * 16 + z))
                    continue;
                // a ruin's fence has fallen here and there
                if (decayed && unit(generator, cx * 16 + x, cz * 16 + z, 9) < 0.3)
                    continue;
                post(chunk, x, y, z, look, up, front);
            }
    }

    /**
     * One cell of a garden's line. A fence stands on the ground, or on its low wall beside a pavement of whole
     * blocks ({@code up}). A hedge is two leaves high between gardens and one along the road ({@code front}),
     * banked up to a pavement of whole blocks.
     */
    private static void post(RealBlocks chunk, int x, int y, int z, Look look, boolean up, boolean front) {
        if (!floorAt(chunk, x, y, z))
            return;
        if (up) {
            set(chunk, x, y, z, look.wall());
            if (look.hedge())
                leaf(chunk, x, y + 1, z, look.fence());
            else
                set(chunk, x, y + 1, z, look.fence());
        } else if (look.hedge()) {
            leaf(chunk, x, y, z, look.fence());
            if (!front)
                leaf(chunk, x, y + 1, z, look.fence());
        } else
            set(chunk, x, y, z, look.fence());
    }

    /** Fences join their neighbours, the ones a chunk over that were drawn before this lot too. */
    private static void join(RealBlocks chunk, int y) {
        for (int x = -1; x <= 16; x++)
            for (int z = -1; z <= 16; z++) {
                if (x > 0 && x < 15 && z > 0 && z < 15 && x != 8 && z != 8)
                    continue;
                for (int dy = 0; dy <= 1; dy++)
                    if (chunk.getActualBlock(x, y + dy, z).getBlockData()
                            .getBlock() instanceof net.minecraft.world.level.block.FenceBlock)
                        chunk.reconnect(x, y + dy, z);
            }
    }

    /**
     * A house's garden, after the house is drawn and before anything grows: its fence, a gate in it on the road
     * side nearest a door, a path from that door to the gate, a mailbox beside the gate. A house with no fence
     * keeps the path and the mailbox. Where a door opens straight onto the lot's edge the fence stops for it.
     */
    public static void drawHouse(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, PlatLot lot, int y,
            boolean decayed) {
        int cx = lot.getChunkX(), cz = lot.getChunkZ();
        boolean[] road = new boolean[4];
        boolean anyRoad = false;
        for (int s = 0; s < 4; s++)
            anyRoad |= road[s] = kindAt(generator, platmap, cx + DX[s], cz + DZ[s]) == Kind.ROAD;
        if (!anyRoad)
            return;
        boolean fenced = fencedHouse(generator, platmap, cx, cz);
        boolean[] raised = raisedSides(generator, platmap, chunk, cx, cz, y);
        Look look = lookOf(generator, cx, cz);
        Odds dice = new Odds(RoomFiles.mix(generator.getWorldSeed(), SALT, cx, cz, 11));

        // where one can walk outside the house: from the lot's edge inward, through no door
        boolean[] walk = new boolean[256], outside = new boolean[256];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < 256; i++)
            walk[i] = floorAt(chunk, i / 16, y, i % 16);
        for (int i = 0; i < 256; i++)
            if (walk[i] && (i / 16 == 0 || i / 16 == 15 || i % 16 == 0 || i % 16 == 15)) {
                outside[i] = true;
                queue.add(i);
            }
        while (!queue.isEmpty()) {
            int c = queue.poll();
            for (int s = 0; s < 4; s++) {
                int x = c / 16 + DX[s], z = c % 16 + DZ[s];
                if (x >= 0 && x < 16 && z >= 0 && z < 16 && walk[x * 16 + z] && !outside[x * 16 + z]) {
                    outside[x * 16 + z] = true;
                    queue.add(x * 16 + z);
                }
            }
        }
        // the doorsteps: every outside cell with a door of the house beside it. From those inside the fence's
        // line, how far every cell is; one IN the line keeps the fence off it, and on a road side is the way in
        int[] far = new int[256], from = new int[256];
        java.util.Arrays.fill(far, Integer.MAX_VALUE);
        java.util.Set<Integer> kept = new java.util.HashSet<>();
        int gateSide = -1, gateAt = -1, inside = -1;
        boolean atDoor = false, steps = false;
        for (int i = 0; i < 256; i++) {
            if (!outside[i])
                continue;
            int x = i / 16, z = i % 16;
            boolean door = false;
            for (int s = 0; s < 4; s++)
                door |= x + DX[s] >= 0 && x + DX[s] < 16 && z + DZ[s] >= 0 && z + DZ[s] < 16
                        && chunk.isDoor(x + DX[s], y, z + DZ[s]);
            if (!door)
                continue;
            if (x >= 1 && x <= 14 && z >= 1 && z <= 14) {
                far[i] = 0;
                from[i] = -1;
                queue.add(i);
                steps = true;
                continue;
            }
            kept.add(i);
            int side = z == 0 ? N : z == 15 ? S : x == 0 ? W : E;
            if (road[side] && !atDoor) {
                atDoor = true;
                gateSide = side;
                gateAt = i;
            }
        }
        while (!queue.isEmpty()) {
            int c = queue.poll();
            for (int s = 0; s < 4; s++) {
                int x = c / 16 + DX[s], z = c % 16 + DZ[s];
                // the path keeps off the lot's edge, where the fence is
                if (x >= 1 && x < 15 && z >= 1 && z < 15 && outside[x * 16 + z] && far[x * 16 + z] == Integer.MAX_VALUE) {
                    far[x * 16 + z] = far[c] + 1;
                    from[x * 16 + z] = c;
                    queue.add(x * 16 + z);
                }
            }
        }
        // the gate: on a road side, the cell whose neighbour inside is nearest a door; where no door can be
        // reached that way (a house wall to wall with its fence), the middle of a road side
        for (int pass = 0, best = Integer.MAX_VALUE; pass < 2 && gateSide < 0; pass++)
            for (int s = 0; s < 4; s++) {
                if (!road[s])
                    continue;
                for (int t = 1; t <= 14; t++) {
                    int ex = s == W ? 0 : s == E ? 15 : t, ez = s == N ? 0 : s == S ? 15 : t;
                    int ix = ex - DX[s], iz = ez - DZ[s];
                    if (!walk[ex * 16 + ez] || kept.contains(ex * 16 + ez))
                        continue;
                    int cost = pass == 0 ? far[ix * 16 + iz] : outside[ix * 16 + iz] ? 500 : 1000;
                    if (cost == Integer.MAX_VALUE)
                        continue;
                    cost = cost * 16 + Math.abs(2 * t - 15);
                    if (cost < best) {
                        best = cost;
                        gateSide = s;
                        gateAt = ex * 16 + ez;
                        inside = ix * 16 + iz;
                    }
                }
            }
        boolean up = gateSide >= 0 && raised[gateSide];
        if (gateSide >= 0) {
            kept.add(gateAt);
            // the mailbox: in the fence's line beside the gate, its front to the street
            List<Material> boxes = MaterialTags.resolve(MaterialTags.FITTINGS_HOUSE_MAILBOX);
            if (!boxes.isEmpty() && dice.playOdds(settings(generator).mailboxes()) && !(decayed && dice.flipCoin())) {
                int along = gateSide == N || gateSide == S ? 16 : 1, boxAt = -1, first = dice.flipCoin() ? 1 : -1;
                for (int way : new int[] { first, -first }) {
                    int at = gateAt + way * along, t = gateSide == N || gateSide == S ? at / 16 : at % 16;
                    if (boxAt < 0 && at >= 0 && at < 256 && t >= 1 && t <= 14 && walk[at] && !kept.contains(at))
                        boxAt = at;
                }
                if (boxAt >= 0) {
                    kept.add(boxAt);
                    Material box = boxes.get(dice.getRandomInt(boxes.size()));
                    int bx = boxAt / 16, bz = boxAt % 16;
                    if (up) {
                        set(chunk, bx, y, bz, look.hedge() ? Material.STONE_BRICKS : look.wall());
                        chunk.setBlock(bx, y + 1, bz, box, FurnitureTags.facingFor(box, FACE[gateSide]));
                    } else {
                        set(chunk, bx, y, bz, Material.AIR);
                        chunk.setBlock(bx, y, bz, box, FurnitureTags.facingFor(box, FACE[gateSide]));
                    }
                }
            }
        }
        if (fenced)
            ring(generator, platmap, chunk, cx, cz, y, look, decayed, kept, raised);
        if (gateSide >= 0) {
            int gx = gateAt / 16, gz = gateAt % 16;
            if (atDoor || !fenced) {
                // a way in with no gate: a door on the pavement itself, or a lot with no fence
                if (up)
                    chunk.setStair(gx, y, gz, look.step(), FACE[gateSide]);
                else
                    way(chunk, gx, y, gz, look);
            } else if (up) {
                // the gate stands at the pavement's level, a step down behind it into the garden
                set(chunk, gx, y, gz, look.hedge() ? Material.STONE_BRICKS : look.wall());
                if (!decayed || dice.flipCoin())
                    chunk.setGate(gx, y + 1, gz, look.gate(), FACE[gateSide], decayed);
                if (walk[inside])
                    chunk.setStair(inside / 16, y, inside % 16, look.step(), FACE[gateSide]);
            } else {
                if (look.stone() == null)
                    pave(chunk, gx, y, gz, look); // (stepping stones: the gate stands on the grass)
                if (!decayed || dice.flipCoin())
                    chunk.setGate(gx, y, gz, look.gate(), FACE[gateSide], decayed);
            }
            // the path, from the gate back to the door it is nearest
            if (!atDoor && inside >= 0 && far[inside] != Integer.MAX_VALUE)
                for (int c = inside; c >= 0; c = from[c])
                    way(chunk, c / 16, y, c % 16, look);
        }
        join(chunk, y);
    }

    /**
     * A back yard: its fence, a fence across the middle where two houses share it, and each household's part
     * laid out as a lawn with a tree, as flower beds between paths, or as a patio.
     */
    public static void drawYard(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, PlatLot lot, int y,
            boolean decayed) {
        int cx = lot.getChunkX(), cz = lot.getChunkZ();
        Yard yard = yardAt(generator, platmap, cx, cz);
        // a yard is fenced as its house is (the first of two that share it)
        Look look = yard.low() < 0 ? lookOf(generator, cx, cz)
                : lookOf(generator, cx + DX[yard.low()], cz + DZ[yard.low()]);
        Odds dice = new Odds(RoomFiles.mix(generator.getWorldSeed(), SALT, cx, cz, 12));
        ring(generator, platmap, chunk, cx, cz, y, look, decayed, java.util.Set.of(),
                raisedSides(generator, platmap, chunk, cx, cz, y));
        if (yard.split())
            for (int t = 0; t < 16; t++)
                if (!decayed || unit(generator, cx * 16 + t, cz * 16 + 8, 9) >= 0.3)
                    post(chunk, yard.acrossZ() ? t : 8, y, yard.acrossZ() ? 8 : t, look, false, false);
        boolean plants = !generator.getSettings().includeDecayedNature;
        if (!yard.split())
            plot(generator, chunk, dice, 1, 14, 1, 14, y, yard.low(), look, plants);
        else if (yard.acrossZ()) {
            plot(generator, chunk, dice, 1, 14, 1, 7, y, yard.low(), look, plants);
            plot(generator, chunk, dice, 1, 14, 9, 14, y, yard.high(), look, plants);
        } else {
            plot(generator, chunk, dice, 1, 7, 1, 14, y, yard.low(), look, plants);
            plot(generator, chunk, dice, 9, 14, 1, 14, y, yard.high(), look, plants);
        }
        join(chunk, y);
    }

    private static void flower(RealBlocks chunk, int x, int y, int z, Material flower) {
        if (flower != null && floorAt(chunk, x, y, z))
            set(chunk, x, y, z, flower);
    }

    private static void decor(RealBlocks chunk, Odds dice, int x, int y, int z) {
        List<Material> pieces = MaterialTags.resolve(MaterialTags.FITTINGS_GARDEN_DECOR);
        if (!pieces.isEmpty() && floorAt(chunk, x, y, z))
            set(chunk, x, y, z, pieces.get(dice.getRandomInt(pieces.size())));
    }

    private static void tree(CityWorldGenerator generator, RealBlocks chunk, Odds dice, int x, int y, int z) {
        CoverageType[] kinds = { CoverageType.SHORT_OAK_TREE, CoverageType.SHORT_BIRCH_TREE,
                CoverageType.MINI_OAK_TREE, CoverageType.OAK_TREE, CoverageType.BIRCH_TREE };
        if (floorAt(chunk, x, y, z))
            generator.coverProvider.generateCoverage(generator, chunk, x, y, z, kinds[dice.getRandomInt(kinds.length)]);
    }

    /**
     * A sand garden (owner, 2026-12-28: "can we use the raked sand and stepping stones in some parks and gardens"):
     * raked sand inside a rim of lawn, the rake's lines running the long way and ringing a rock, stepping stones in
     * from the house's side, a lantern or a pot, a small tree on the rim. Sand, rock and stones are the zen garden's
     * palette parts ({@code park/zen_ground}, {@code zen_rock}, {@code zen_step}): the game's sand and smooth stone
     * until a pack fills them.
     */
    private static void sandGarden(CityWorldGenerator generator, RealBlocks chunk, Odds dice, int x1, int x2, int z1,
            int z2, int y, int toward, boolean tree) {
        String district = Palettes.drawingDistrict();
        int cx = chunk.sectionX, cz = chunk.sectionZ;
        Material sand = Palettes.pick(generator, Palettes.Part.PARK_ZEN_GROUND, district, cx, cz, Material.SAND);
        Material rock = Palettes.pick(generator, Palettes.Part.PARK_ZEN_ROCK, district, cx, cz, Material.MOSSY_COBBLESTONE);
        Material stone = Palettes.pick(generator, Palettes.Part.PARK_ZEN_STEP, district, cx, cz, Material.SMOOTH_STONE);
        boolean laid = !stone.getBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                net.minecraft.core.BlockPos.ZERO);
        boolean alongX = x2 - x1 >= z2 - z1;
        int sx1 = x1 + 1, sx2 = x2 - 1, sz1 = z1 + 1, sz2 = z2 - 1;
        if (sx2 - sx1 < 2 || sz2 - sz1 < 2)
            return;
        int rx = sx1 + 1 + dice.getRandomInt(Math.max(1, sx2 - sx1 - 1)), rz = sz1 + 1 + dice.getRandomInt(Math.max(1, sz2 - sz1 - 1));
        boolean[] sanded = new boolean[256];
        for (int x = sx1; x <= sx2; x++)
            for (int z = sz1; z <= sz2; z++) {
                if (!floorAt(chunk, x, y, z))
                    continue;
                double off = Math.sqrt((x - rx) * (x - rx) + (z - rz) * (z - rz));
                chunk.setBlockState(x, y - 1, z, alongAxis(sand, off < 2.5 ? Math.abs(z - rz) > Math.abs(x - rx) : alongX));
                if (plant(chunk, x, y, z))
                    set(chunk, x, y, z, Material.AIR);
                sanded[x * 16 + z] = true;
            }
        if (sanded[rx * 16 + rz]) {
            set(chunk, rx, y, rz, rock);
            int bx = rx + (dice.flipCoin() ? 1 : -1);
            if (dice.flipCoin() && bx >= sx1 && bx <= sx2 && sanded[bx * 16 + rz])
                set(chunk, bx, y, rz, rock);
        }
        // stepping stones in from the house's side to the middle (every other cell; never where a rock stands)
        int mx = (sx1 + sx2) / 2, mz = (sz1 + sz2) / 2;
        boolean stonesAlongX = toward == W || toward == E || toward < 0 && alongX;
        int length = stonesAlongX ? sx2 - sx1 : sz2 - sz1;
        for (int k = 0; k <= length * 2 / 3; k += 2) {
            int x = stonesAlongX ? (toward == E ? sx2 - k : sx1 + k) : mx, z = stonesAlongX ? mz : (toward == S ? sz2 - k : sz1 + k);
            if (!sanded[x * 16 + z] || !clear(chunk, x, y, z))
                continue;
            if (laid)
                set(chunk, x, y, z, stone);
            else
                chunk.setBlock(x, y - 1, z, stone);
        }
        // a piece in the far corner of the sand, a small tree on the rim of lawn beyond it
        int fx = toward == E ? sx1 : sx2, fz = toward == S ? sz1 : sz2;
        if (sanded[fx * 16 + fz] && clear(chunk, fx, y, fz))
            decor(chunk, dice, fx, y, fz);
        if (tree)
            tree(generator, chunk, dice, toward == E ? x1 : x2, y, toward == S ? z2 : z1);
    }

    /** One household's part of a yard ({@code toward}: the side its house is on, -1 for none). */
    private static void plot(CityWorldGenerator generator, RealBlocks chunk, Odds dice, int x1, int x2, int z1,
            int z2, int y, int toward, Look look, boolean plants) {
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        List<Material> flowers = MaterialTags.resolve(MaterialTags.FITTINGS_GARDEN_FLOWER);
        Material first = flowers.isEmpty() ? null : flowers.get(dice.getRandomInt(flowers.size()));
        Material second = flowers.isEmpty() ? null : flowers.get(dice.getRandomInt(flowers.size()));
        boolean tree = dice.playOdds(settings(generator).trees());
        if (dice.playOdds(settings(generator).sandGardens())) {
            sandGarden(generator, chunk, dice, x1, x2, z1, z2, y, toward, tree && plants);
            return;
        }
        switch (dice.getRandomInt(3)) {
        case 0 -> {
            // a lawn: a border of flowers along the sides away from the house, a tree or a piece in the middle
            for (int x = x1; x <= x2; x++)
                for (int z = z1; z <= z2; z++) {
                    boolean edge = x == x1 && toward != W || x == x2 && toward != E || z == z1 && toward != N
                            || z == z2 && toward != S;
                    if (edge && plants && dice.playOdds(0.6))
                        flower(chunk, x, y, z, (x + z) % 2 == 0 ? first : second);
                }
            if (tree && plants)
                tree(generator, chunk, dice, mx, y, mz);
            else
                decor(chunk, dice, mx, y, mz);
            decor(chunk, dice, toward == W ? x2 - 1 : x1 + 1, y, toward == N ? z2 - 1 : z1 + 1);
        }
        case 1 -> {
            // beds: a path down the middle each way, a bed of one flower in each quarter, a piece where they cross
            for (int x = x1; x <= x2; x++)
                for (int z = z1; z <= z2; z++)
                    if (x == mx || z == mz) {
                        if (floorAt(chunk, x, y, z))
                            pave(chunk, x, y, z, look);
                    } else if (plants && x > x1 && x < x2 && z > z1 && z < z2 && dice.playOdds(0.8))
                        flower(chunk, x, y, z, (x < mx) == (z < mz) ? first : second);
            decor(chunk, dice, mx, y, mz);
            if (tree && plants)
                tree(generator, chunk, dice, toward == W ? x2 : x1, y, toward == N ? z2 : z1);
        }
        default -> {
            // a patio by the house: paving four by three, a table and two seats, a piece at its end; beyond it
            // lawn, flowers along the far side, and a tree
            boolean alongX = toward == N || toward == S || toward < 0;
            int px1 = alongX ? mx - 2 : toward == W ? x1 : x2 - 2, px2 = alongX ? mx + 1 : toward == W ? x1 + 2 : x2;
            int pz1 = !alongX ? mz - 2 : toward == S ? z2 - 2 : z1, pz2 = !alongX ? mz + 1 : toward == S ? z2 : z1 + 2;
            for (int x = px1; x <= px2; x++)
                for (int z = pz1; z <= pz2; z++)
                    if (floorAt(chunk, x, y, z))
                        pave(chunk, x, y, z, look);
            int tx = (px1 + px2) / 2, tz = (pz1 + pz2) / 2;
            if (floorAt(chunk, tx, y, tz)) {
                set(chunk, tx, y, tz, Material.AIR);
                chunk.setBlock(tx, y, tz, Material.of("oak_fence"));
                chunk.setBlock(tx, y + 1, tz, Material.of("oak_pressure_plate"));
            }
            if (alongX) {
                if (floorAt(chunk, tx - 1, y, tz))
                    chunk.setStair(tx - 1, y, tz, Material.of("oak_stairs"), BlockFace.WEST);
                if (floorAt(chunk, tx + 1, y, tz))
                    chunk.setStair(tx + 1, y, tz, Material.of("oak_stairs"), BlockFace.EAST);
            } else {
                if (floorAt(chunk, tx, y, tz - 1))
                    chunk.setStair(tx, y, tz - 1, Material.of("oak_stairs"), BlockFace.NORTH);
                if (floorAt(chunk, tx, y, tz + 1))
                    chunk.setStair(tx, y, tz + 1, Material.of("oak_stairs"), BlockFace.SOUTH);
            }
            decor(chunk, dice, px1, y, pz1);
            for (int t = 0; t < 14 && plants; t++) {
                int x = alongX ? x1 + t : toward == W ? x2 : x1, z = alongX ? toward == S ? z1 : z2 : z1 + t;
                if (x <= x2 && z <= z2 && dice.playOdds(0.6))
                    flower(chunk, x, y, z, t % 2 == 0 ? first : second);
            }
            if (tree && plants)
                tree(generator, chunk, dice, alongX ? mx : toward == W ? x2 - 2 : x1 + 2, y,
                        alongX ? toward == S ? z1 + 2 : z2 - 2 : mz);
        }
        }
    }
}
