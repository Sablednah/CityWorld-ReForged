package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The MODERN "overgrown" pass — nature reclaiming the built world. Runs once per built lot (buildings,
 * roads, roundabouts, placed schematics), on the live decoration level, <em>after</em> the lot's own
 * decoration and any decay, so the greenery it drapes is never itself chewed up. Works with or without
 * decay: moss and vines on a clean city read as overgrown just as well as on a ruined one.
 *
 * <p>All writes stay inside the decorating chunk's own columns (the same edge rule the rest of the
 * decoration side follows). Every plant is checked with {@link BlockState#canSurvive} before it lands,
 * so nothing pops on the next block update — a fern won't stick to a stone roof, but moss carpet will.
 */
public final class Overgrowth {

    private Overgrowth() {}

    /** Sprinkle overgrowth across one built chunk. {@code odds} is the lot's per-chunk RNG. */
    public static void apply(CityWorldGenerator generator, PlatLot lot, SupportBlocks chunk, Odds odds) {
        if (!(chunk instanceof RealBlocks real))
            return;
        ServerLevelAccessor level = real.getServerLevel();
        if (level == null)
            return;

        boolean road = lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.ROUNDABOUT;
        int oX = real.getOriginX(), oZ = real.getOriginZ();
        int floor = generator.streetLevel - 6; // below this is basement/underground, left to the mines
        // density multiplier — 1.0 default, cranked up by the overgrowthIntensity setting for a heavier look
        double intensity = Math.max(0.1, Math.min(6.0, generator.overgrowthIntensity()));
        // cap the OUTER wall strings with a glow lichen at their bottom so live vine growth can't run them
        // longer over time (and it reads as a lit tip)
        boolean capVines = generator.getSettings().capVines;
        // the share of the moss carpets that are laid (overgrowth.moss, 7.6): players have found the moss too much
        double moss = Math.max(0.0, Math.min(1.0, generator.getSettings().overgrowthMoss));

        // 1) tops — moss/leaf-litter/plants creeping over every exposed built surface (roofs, floors,
        //    road, the ground around a build), plus the odd mossy-brick swap for age.
        // Every column, nook try, wall try and sapling try rolls on its own fork (Odds.fork): what each finds
        // (the surface height, a wall) depends on what neighbouring chunks have decorated so far, and on one
        // stream a single difference reshuffled the rest of the chunk's growth from run to run.
        for (int x = 0; x < real.width; x++)
            for (int z = 0; z < real.width; z++) {
                Odds cell = odds.fork();
                int wx = oX + x, wz = oZ + z;
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                if (surfaceY - 1 < floor)
                    continue;
                BlockPos topPos = new BlockPos(wx, surfaceY - 1, wz);
                BlockState top = level.getBlockState(topPos);
                if (top.isAir() || !top.getFluidState().isEmpty())
                    continue;
                // Weather some stone/brick/cobble surfaces to mossy first — this DOES apply to the slab,
                // stair and wall shapes (they keep their form), which is the point.
                if (cell.playOdds(0.16))
                    mossySwap(level, topPos, top);
                // Plants, though, only sit on a full flat top. Moss/leaf-litter dropped onto a half-slab,
                // fence post or stairs float a notch above and read wrong — a sturdy-up-face test skips
                // all of those and keeps the loose overgrowth to proper block tops.
                if (!top.isFaceSturdy(level, topPos, Direction.UP))
                    continue;
                BlockPos onTop = new BlockPos(wx, surfaceY, wz);
                // roads carry only a light dusting (mostly thin leaf litter) so the streets stay readable;
                // buildings/ground get the fuller creep. Scaled by intensity (capped so it never fully tiles).
                if (level.getBlockState(onTop).isAir() && cell.playOdds(Math.min(0.85, (road ? 0.12 : 0.24) * intensity)))
                    placeTopPlant(level, onTop, road, cell, moss);
            }

        // 2a) interior nooks — the bit that already read well: from a column's top scan DOWN to the first
        //     air cell against a wall (a courtyard, a gap between rooms) and tuck a short vine there.
        int nookTries = (int) Math.ceil((road ? 4 : 24) * intensity);
        for (int i = 0; i < nookTries; i++) {
            Odds nook = odds.fork();
            int x = nook.getRandomInt(real.width), z = nook.getRandomInt(real.width);
            int wx = oX + x, wz = oZ + z;
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
            for (int y = surfaceY - 1; y > floor && y > surfaceY - 24; y--) {
                if (!level.getBlockState(new BlockPos(wx, y, wz)).isAir())
                    continue;
                Direction dir = wallDir(level, wx, y, wz);
                if (dir == null)
                    continue;
                hangVineString(level, wx, y, wz, dir, 1 + nook.getRandomInt(3), nook, false); // nooks: no cap
                break;
            }
        }

        // 2b) OUTER walls — the bit that was missing. Outer building faces rise ABOVE the ground outside
        //     the building, so scan UP from a column's exterior surface, find the highest air cell that
        //     still has a wall beside it (up at the roofline), and hang a full vine string DOWN from there
        //     — strings biased to the top, dangling down. The wall may be in the neighbouring chunk (an
        //     outer face sits right on the chunk seam): the vine is written in THIS chunk, only the wall is
        //     read across the boundary (guarded). Roads carry this since they flank the buildings.
        int wallTries = (int) Math.ceil((road ? 40 : 30) * intensity);
        int ceilingY = generator.streetLevel + 200; // above the tallest building; the scan breaks at a roof
        for (int i = 0; i < wallTries; i++) {
            Odds wall = odds.fork();
            int x = wall.getRandomInt(real.width), z = wall.getRandomInt(real.width);
            int wx = oX + x, wz = oZ + z;
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
            // quick reject: no wall beside the column just above ground -> open space, don't scan the sky
            if (wallDir(level, wx, surfaceY + 1, wz) == null && wallDir(level, wx, surfaceY + 2, wz) == null)
                continue;
            int topY = -1;
            Direction topDir = null;
            for (int y = surfaceY + 1; y <= ceilingY; y++) {
                if (!level.getBlockState(new BlockPos(wx, y, wz)).isAir())
                    break; // a roof/overhang closes the column above here
                Direction dir = wallDir(level, wx, y, wz);
                if (dir != null) {
                    topY = y;
                    topDir = dir;
                }
            }
            if (topY >= 0) {
                // Length is a random fraction of the wall's own height, anywhere from a quarter to full —
                // so a facade reads as a varied mix of stubby and long strings, not a uniform full-height
                // curtain. (Intensity drives how MANY strings, above, not how long each one is.) The string
                // then dangles down until the wall runs out (a window/ledge stops it early).
                int wallH = Math.max(4, topY - generator.streetLevel);
                int len = wallH / 4 + wall.getRandomInt(wallH - wallH / 4 + 1);
                hangVineString(level, wx, topY, wz, topDir, len, wall, capVines);
                // and now and then shelf mushrooms (26.3) low on the same wall
                if (wall.playOdds(0.3))
                    shelfMushrooms(level, wx, surfaceY, wz, wall);
            }
        }

        // 3) roads — the occasional sapling breaking through the tarmac into a small reclaim tree (more
        //    chances at higher intensity).
        int treeTries = road ? (int) Math.ceil(intensity) : 0;
        for (int i = 0; i < treeTries; i++) {
            Odds tree = odds.fork();
            if (tree.playOdds(0.18))
                placeSmallTree(level, oX, oZ, floor, real.width, tree);
        }

        // 4) basements — dripstone reclaiming a building's cellars, the same as the mine shafts. Buildings
        //    only (roads have no rooms below); scans the below-street air for a room ceiling/floor.
        if (!road)
            dripstoneUnderground(real, level, oX, oZ, generator.streetLevel, odds);
    }

    /** Sprinkle dripstone into the enclosed air rooms below street level (basements/cellars). */
    private static void dripstoneUnderground(RealBlocks real, ServerLevelAccessor level, int oX, int oZ,
            int street, Odds odds) {
        int bottom = real.minY + 1;
        for (int i = 0; i < 22; i++) {
            Odds drip = odds.fork(); // each try on its own fork, as in apply
            int wx = oX + drip.getRandomInt(real.width), wz = oZ + drip.getRandomInt(real.width);
            for (int y = street - 2; y > bottom + 1; y--) {
                if (!level.getBlockState(new BlockPos(wx, y, wz)).isAir())
                    continue;
                // Anchor only to a REAL floor/ceiling — a water block (a cistern surface) is not a floor,
                // or a stalagmite would sprout right off the water. (Dripstone that grows into water gets
                // waterlogged in setDrip, so a stalactite dipping into the cistern still reads right.)
                boolean ceiling = solidRoof(level, wx, y + 1, wz);
                boolean floorBelow = solidRoof(level, wx, y - 1, wz);
                if (ceiling && drip.flipCoin()) {
                    growDripstone(level, wx, y, wz, Direction.DOWN, drip);
                    break;
                }
                if (floorBelow) {
                    growDripstone(level, wx, y, wz, Direction.UP, drip);
                    break;
                }
            }
        }
    }

    /**
     * Underground reclamation for an overgrown world: dripstone taking over an abandoned mine corridor —
     * stalactites hanging from the ceiling, stalagmites rising from the floor, the odd dripstone-block
     * clump. Called from the mine decoration (which knows the corridor's floor), gated on the setting.
     * The corridor is a 3-high cut: floor at {@code floorY}, air at {@code floorY+1/+2}, ceiling at
     * {@code floorY+3}.
     */
    public static void dripstoneMine(SupportBlocks chunk, int floorY, Odds odds) {
        if (!(chunk instanceof RealBlocks real))
            return;
        ServerLevelAccessor level = real.getServerLevel();
        if (level == null)
            return;
        int oX = real.getOriginX(), oZ = real.getOriginZ(), ceilY = floorY + 3;
        int count = 3 + odds.getRandomInt(5);
        for (int i = 0; i < count; i++) {
            Odds drip = odds.fork(); // each try on its own fork: what it finds depends on the neighbours
            int x = drip.getRandomInt(1, 15), z = drip.getRandomInt(1, 15);
            if (drip.flipCoin()) {
                if (solidRoof(level, oX + x, ceilY, oZ + z) && real.isEmpty(x, ceilY - 1, z))
                    growDripstone(level, oX + x, ceilY - 1, oZ + z, Direction.DOWN, drip); // stalactite
            } else if (solidRoof(level, oX + x, floorY, oZ + z) && real.isEmpty(x, floorY + 1, z))
                growDripstone(level, oX + x, floorY + 1, oZ + z, Direction.UP, drip); // stalagmite (real floor)
        }
        for (int i = 0; i < 2; i++) { // a couple of dripstone-block clumps in the ceiling (never in water)
            int x = odds.getRandomInt(1, 15), z = odds.getRandomInt(1, 15);
            boolean clump = odds.playOdds(0.4); // rolled whatever the ceiling holds
            if (solidRoof(level, oX + x, ceilY, oZ + z) && clump)
                level.setBlock(new BlockPos(oX + x, ceilY, oZ + z), Material.DRIPSTONE_BLOCK.getBlockState(),
                        Block.UPDATE_CLIENTS);
        }
    }

    /** A real solid floor/ceiling block — not air and not a fluid (so a cistern's water surface is not
     *  mistaken for a floor a stalagmite could stand on). */
    private static boolean solidRoof(ServerLevelAccessor level, int wx, int y, int wz) {
        BlockState s = level.getBlockState(new BlockPos(wx, y, wz));
        return !s.isAir() && s.getFluidState().isEmpty();
    }

    /** A 1-2 tall pointed-dripstone spike from an anchored cell, growing in {@code dir}. */
    private static void growDripstone(ServerLevelAccessor level, int wx, int anchorY, int wz, Direction dir,
            Odds odds) {
        int step = dir == Direction.DOWN ? -1 : 1;
        boolean tall = odds.playOdds(0.4) && replaceable(level, wx, anchorY + step, wz); // air or water
        if (tall) {
            setDrip(level, wx, anchorY, wz, dir, net.minecraft.world.level.block.state.properties.SpeleothemThickness.FRUSTUM);
            setDrip(level, wx, anchorY + step, wz, dir, net.minecraft.world.level.block.state.properties.SpeleothemThickness.TIP);
        } else {
            setDrip(level, wx, anchorY, wz, dir, net.minecraft.world.level.block.state.properties.SpeleothemThickness.TIP);
        }
    }

    private static boolean replaceable(ServerLevelAccessor level, int wx, int y, int wz) {
        BlockState s = level.getBlockState(new BlockPos(wx, y, wz));
        return s.isAir() || s.getBlock() == Blocks.WATER;
    }

    private static void setDrip(ServerLevelAccessor level, int wx, int y, int wz, Direction dir,
            net.minecraft.world.level.block.state.properties.SpeleothemThickness thickness) {
        BlockPos pos = new BlockPos(wx, y, wz);
        // if it lands in water (a flooded cistern), waterlog it so it sits sunk instead of a dry pocket
        boolean water = !level.getBlockState(pos).getFluidState().isEmpty();
        BlockState drip = Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(BlockStateProperties.VERTICAL_DIRECTION, dir)
                .setValue(BlockStateProperties.SPELEOTHEM_THICKNESS, thickness);
        if (water)
            drip = drip.setValue(BlockStateProperties.WATERLOGGED, true);
        level.setBlock(pos, drip, Block.UPDATE_CLIENTS);
    }

    /**
     * Weather a stone-brick / cobblestone / stone surface into its mossy variant — the full block and
     * its slab, stair and wall shapes alike (shape and orientation carried over, so a bottom slab stays a
     * bottom slab). Plain stone has no mossy form of its own, so it (and its slab/stairs) ages toward
     * mossy cobblestone, which reads as old weathered stone.
     */
    private static void mossySwap(ServerLevelAccessor level, BlockPos pos, BlockState top) {
        Block moss = mossyOf(top.getBlock());
        if (moss != null)
            level.setBlock(pos, reshape(top, moss), Block.UPDATE_CLIENTS);
    }

    private static Block mossyOf(Block b) {
        // stone-brick family -> mossy stone brick
        if (b == Blocks.STONE_BRICKS) return Blocks.MOSSY_STONE_BRICKS;
        if (b == Blocks.STONE_BRICK_SLAB) return Blocks.MOSSY_STONE_BRICK_SLAB;
        if (b == Blocks.STONE_BRICK_STAIRS) return Blocks.MOSSY_STONE_BRICK_STAIRS;
        if (b == Blocks.STONE_BRICK_WALL) return Blocks.MOSSY_STONE_BRICK_WALL;
        // cobblestone family -> mossy cobblestone
        if (b == Blocks.COBBLESTONE) return Blocks.MOSSY_COBBLESTONE;
        if (b == Blocks.COBBLESTONE_SLAB) return Blocks.MOSSY_COBBLESTONE_SLAB;
        if (b == Blocks.COBBLESTONE_STAIRS) return Blocks.MOSSY_COBBLESTONE_STAIRS;
        if (b == Blocks.COBBLESTONE_WALL) return Blocks.MOSSY_COBBLESTONE_WALL;
        // plain stone has no mossy form -> age toward mossy cobble
        if (b == Blocks.STONE) return Blocks.MOSSY_COBBLESTONE;
        if (b == Blocks.STONE_SLAB) return Blocks.MOSSY_COBBLESTONE_SLAB;
        if (b == Blocks.STONE_STAIRS) return Blocks.MOSSY_COBBLESTONE_STAIRS;
        return null;
    }

    /** The target block's default state with every shared property (slab type, stair facing, …) carried
     *  over from the source, so a swap keeps the exact shape and orientation. */
    private static BlockState reshape(BlockState from, Block to) {
        BlockState result = to.defaultBlockState();
        for (net.minecraft.world.level.block.state.properties.Property<?> p : from.getProperties())
            result = carry(from, result, p);
        return result;
    }

    private static <T extends Comparable<T>> BlockState carry(BlockState from, BlockState to,
            net.minecraft.world.level.block.state.properties.Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }

    /** One plant of the kinds that creep over a roof or, {@code thin}, a road: for a ruined railway's bed ({@code RailRuin}). */
    public static void plant(ServerLevelAccessor level, BlockPos pos, boolean thin, Odds odds, double moss) {
        placeTopPlant(level, pos, thin, odds, moss);
    }

    /** Drop a surface plant onto {@code pos}, preferring what can actually live on the block below it. */
    private static void placeTopPlant(ServerLevelAccessor level, BlockPos pos, boolean road, Odds odds, double moss) {
        // Weighted pool. Carpets/litter sit on any solid top; the leafy plants only take on soil, so
        // canSurvive() decides — a fern rolled onto a stone roof simply falls through to moss carpet.
        int r = odds.getRandomInt(100);
        BlockState pick;
        if (road)
            // roads lean to thin, flat litter/grass rather than chunky moss carpet
            pick = (r < 58 ? Material.LEAF_LITTER : r < 68 ? Material.MOSS_CARPET
                    : r < 78 ? Material.SHORT_GRASS : r < 85 ? Material.FERN
                    : r < 90 ? Material.PINK_PETALS : r < 95 ? Material.WILDFLOWERS
                    : r < 98 ? Material.SHORT_DRY_GRASS : Material.DEAD_BUSH).getBlockState();
        else if (r < 74)
            pick = (r < 28 ? Material.MOSS_CARPET : r < 48 ? Material.LEAF_LITTER
                    : r < 58 ? Material.SHORT_GRASS : r < 66 ? Material.FERN
                    : Material.PINK_PETALS).getBlockState();
        else if (r < 84)
            // The shrub slot the azaleas used to hold on their own. Azalea bushes are a loud, distinctive
            // silhouette, so ten percent of every reclaimed surface wearing them read as a thicket — a
            // persistent leaf block of the local tree species is quieter and matches the trees around it.
            pick = shrubLeaves(level, pos, odds);
        else if (r >= 86 && r < 88)
            pick = net.minecraft.world.level.block.Blocks.RED_SHRUB.defaultBlockState(); // 26.3's red shrub
        else
            pick = (r < 88 ? Material.SMALL_DRIPLEAF : r < 91 ? Material.WILDFLOWERS
                    : r < 93 ? Material.BUSH : r < 95 ? Material.PALE_MOSS_CARPET
                    : r < 96 ? Material.SWEET_BERRY_BUSH : r < 97 ? Material.TALL_DRY_GRASS
                    : r < 98 ? Material.BROWN_MUSHROOM : r < 99 ? Material.RED_MUSHROOM
                    : Material.FIREFLY_BUSH).getBlockState(); // 1% — a rare glow in the ruins

        // (overgrowth.moss: a moss carpet, picked or fallen back to, is laid that share of the times. No draw is
        // made at 1, so a world with the setting untouched grows as it did. On 1.21.1 and 1.20.1 leaf litter and
        // pale moss carpet are moss carpet too, having no block of their own there.)
        boolean carpet = pick.is(Blocks.MOSS_CARPET) || pick.is(Material.PALE_MOSS_CARPET.getBlockState().getBlock());
        if (carpet) {
            if (moss >= 1.0 || odds.playOdds(moss))
                tryPlace(level, pos, pick);
        } else if (!tryPlace(level, pos, scatter(pick, odds)) && (moss >= 1.0 || odds.playOdds(moss)))
            tryPlace(level, pos, Material.MOSS_CARPET.getBlockState()); // always-safe fallback
    }

    /** A persistent leaf block of whatever tree species suits the biome here — a reclaim shrub that
     *  matches the woodland around it and, being {@code PERSISTENT}, never decays away once placed. */
    private static BlockState shrubLeaves(ServerLevelAccessor level, BlockPos pos, Odds odds) {
        Material leaves = biomeLeaves(level, pos, odds);
        return leaves.getBlockState().setValue(BlockStateProperties.PERSISTENT, true);
    }

    /** The local biome's canopy species, falling back to oak wherever the biome can't be read. */
    private static Material biomeLeaves(ServerLevelAccessor level, BlockPos pos, Odds odds) {
        ResourceKey<Biome> key;
        try {
            // (the accessor's own chunks, not the live level: see RealBlocks.getBiomeKey)
            key = level.getBiome(pos).unwrapKey().orElse(null);
        } catch (Throwable t) {
            return Material.OAK_LEAVES; // off-server or mid-load: the safe default
        }
        if (key == null)
            return Material.OAK_LEAVES;
        if (key == Biomes.TAIGA || key == Biomes.OLD_GROWTH_PINE_TAIGA || key == Biomes.OLD_GROWTH_SPRUCE_TAIGA
                || key == Biomes.SNOWY_TAIGA || key == Biomes.GROVE || key == Biomes.WINDSWEPT_FOREST)
            return Material.SPRUCE_LEAVES;
        if (key == Biomes.BIRCH_FOREST || key == Biomes.OLD_GROWTH_BIRCH_FOREST)
            return Material.BIRCH_LEAVES;
        if (key == Biomes.JUNGLE || key == Biomes.SPARSE_JUNGLE || key == Biomes.BAMBOO_JUNGLE)
            return Material.JUNGLE_LEAVES;
        if (key == Biomes.SAVANNA || key == Biomes.SAVANNA_PLATEAU || key == Biomes.WINDSWEPT_SAVANNA)
            return Material.ACACIA_LEAVES;
        if (key == Biomes.DARK_FOREST)
            return Material.DARK_OAK_LEAVES;
        if (key == Biomes.PALE_GARDEN)
            return Material.PALE_OAK_LEAVES;
        if (key == Biomes.MANGROVE_SWAMP)
            return Material.MANGROVE_LEAVES;
        if (key == Biomes.CHERRY_GROVE)
            return Material.CHERRY_LEAVES;
        if (key == Biomes.FLOWER_FOREST || key == Biomes.MEADOW)
            // the one place the azaleas still belong — a flowering shrub among the wildflowers
            return odds.playOdds(0.5) ? Material.FLOWERING_AZALEA_LEAVES : Material.AZALEA_LEAVES;
        return Material.OAK_LEAVES;
    }

    /** Vary a segmented ground cover's shape so a litter-strewn floor isn't a grid of identical tiles.
     *  Leaf litter and pink petals are {@code SegmentableBlock}s: their default state is always 1 segment
     *  facing north, so placing it raw made every scrap of debris look the same. Roll the segment count and
     *  facing instead; blocks without those properties pass straight through untouched. */
    private static BlockState scatter(BlockState state, Odds odds) {
        if (state.hasProperty(BlockStateProperties.SEGMENT_AMOUNT))
            // lean sparse — a floor of 4-segment blocks reads as full cover, not scattered debris
            state = state.setValue(BlockStateProperties.SEGMENT_AMOUNT,
                    odds.playOdds(0.55) ? 1 : odds.playOdds(0.6) ? 2 : odds.playOdds(0.6) ? 3 : 4);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                    Direction.from2DDataValue(odds.getRandomInt(4)));
        if (state.hasProperty(BlockStateProperties.AGE_3))
            // a berry bush left to itself is grown, not the bare age-0 sprig the default state gives
            state = state.setValue(BlockStateProperties.AGE_3, 1 + odds.getRandomInt(3));
        return state;
    }

    private static boolean tryPlace(ServerLevelAccessor level, BlockPos pos, BlockState state) {
        if (!state.canSurvive(level, pos))
            return false;
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return true;
    }

    /** The direction from the air cell {@code (wx,y,wz)} to an adjacent solid wall face, or null. Reads
     *  the neighbour even across a chunk boundary (guarded by {@code hasChunk}), so a wall on the seam is
     *  still found — the caller only ever WRITES the vine into the air cell itself, which is in-chunk. */
    /** One to three 26.3 shelf mushrooms on the wall beside this column, a few blocks up, facing out from it. */
    private static void shelfMushrooms(ServerLevelAccessor level, int wx, int surfaceY, int wz, Odds odds) {
        int placed = 0, want = 1 + odds.getRandomInt(3);
        for (int y = surfaceY + 1; y <= surfaceY + 5 && placed < want; y++) {
            Direction dir = wallDir(level, wx, y, wz);
            if (dir == null || odds.flipCoin())
                continue;
            BlockState shelf = net.minecraft.world.level.block.Blocks.SHELF_MUSHROOM.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.ShelfMushroomBlock.FACING, dir.getOpposite())
                    .setValue(net.minecraft.world.level.block.ShelfMushroomBlock.AGE,
                            odds.getRandomInt(net.minecraft.world.level.block.ShelfMushroomBlock.MAX_AGE + 1));
            if (tryPlace(level, new BlockPos(wx, y, wz), shelf))
                placed++;
        }
    }

    private static Direction wallDir(ServerLevelAccessor level, int wx, int y, int wz) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int nwx = wx + dir.getStepX(), nwz = wz + dir.getStepZ();
            if (!level.hasChunk(nwx >> 4, nwz >> 4))
                continue;
            BlockPos wall = new BlockPos(nwx, y, nwz);
            if (level.getBlockState(wall).isFaceSturdy(level, wall, dir.getOpposite()))
                return dir;
        }
        return null;
    }

    /** Hang a vine string from {@code (wx,y,wz)} straight down the wall on face {@code dir}, up to
     *  {@code len} blocks, stopping where the wall or the air runs out. The odd string is glow lichen. When
     *  {@code cap} is set, the cell just below the string gets a glow lichen (if a wall backs it) so live
     *  vine growth can't extend it later — a lit tip that caps the string. */
    public static void hangVineString(ServerLevelAccessor level, int wx, int y, int wz, Direction dir, int len,
            Odds odds, boolean cap) {
        boolean lichen = odds.playOdds(0.12);
        int bottom = y + 1; // one above the top; becomes the last placed row
        for (int k = 0; k < len; k++) {
            BlockPos cell = new BlockPos(wx, y - k, wz);
            if (!level.getBlockState(cell).isAir())
                break;
            BlockPos wall = cell.relative(dir);
            if (!level.hasChunk(wall.getX() >> 4, wall.getZ() >> 4)
                    || !level.getBlockState(wall).isFaceSturdy(level, wall, dir.getOpposite()))
                break; // wall ended (a window/ledge) — stop the string here
            BlockState face = (lichen ? Material.GLOW_LICHEN.getBlockState() : Blocks.VINE.defaultBlockState())
                    .setValue(faceProp(dir), true);
            level.setBlock(cell, face, Block.UPDATE_CLIENTS);
            bottom = y - k;
        }
        if (cap && bottom <= y) { // something was placed
            BlockPos below = new BlockPos(wx, bottom - 1, wz);
            BlockPos wall = below.relative(dir);
            if (level.getBlockState(below).isAir() && level.hasChunk(wall.getX() >> 4, wall.getZ() >> 4)
                    && level.getBlockState(wall).isFaceSturdy(level, wall, dir.getOpposite()))
                level.setBlock(below, Material.GLOW_LICHEN.getBlockState().setValue(faceProp(dir), true),
                        Block.UPDATE_CLIENTS);
        }
    }

    private static net.minecraft.world.level.block.state.properties.BooleanProperty faceProp(Direction dir) {
        return switch (dir) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case WEST -> BlockStateProperties.WEST;
            default -> BlockStateProperties.EAST;
        };
    }

    /** A tiny reclaim tree: a short trunk pushing up through the road, capped with a small leaf ball. */
    private static void placeSmallTree(ServerLevelAccessor level, int oX, int oZ, int floor, int width, Odds odds) {
        int x = odds.getRandomInt(2, width - 3), z = odds.getRandomInt(2, width - 3); // keep the ball in-chunk
        int wx = oX + x, wz = oZ + z;
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
        if (surfaceY - 1 < floor)
            return;
        BlockState below = level.getBlockState(new BlockPos(wx, surfaceY - 1, wz));
        if (below.isAir() || !below.getFluidState().isEmpty())
            return;
        int trunk = 1 + odds.getRandomInt(2); // 1..2 logs
        // A bridge deck is bottom slabs: a trunk standing on one leaves half a block of air under it, so the
        // trunk starts in the slab's place instead, one log longer so the tree stands as tall above the deck
        // (owner, a ZARP bridge).
        if (below.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                && below.getValue(BlockStateProperties.SLAB_TYPE)
                        == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM) {
            surfaceY--;
            trunk++;
        }
        for (int dy = 0; dy < trunk; dy++)
            level.setBlock(new BlockPos(wx, surfaceY + dy, wz), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        int topY = surfaceY + trunk;
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        // a compact ball: the four sides at the top log, a cap above
        leafAt(level, wx, topY - 1, wz, 1, 0, leaf);
        leafAt(level, wx, topY - 1, wz, -1, 0, leaf);
        leafAt(level, wx, topY - 1, wz, 0, 1, leaf);
        leafAt(level, wx, topY - 1, wz, 0, -1, leaf);
        setIfAir(level, new BlockPos(wx, topY, wz), leaf);
        setIfAir(level, new BlockPos(wx, topY + 1, wz), leaf);
    }

    private static void leafAt(ServerLevelAccessor level, int wx, int y, int wz, int dx, int dz, BlockState leaf) {
        setIfAir(level, new BlockPos(wx + dx, y, wz + dz), leaf);
    }

    private static void setIfAir(ServerLevelAccessor level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).isAir())
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}
