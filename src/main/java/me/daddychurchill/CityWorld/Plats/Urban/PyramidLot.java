package me.daddychurchill.CityWorld.Plats.Urban;

import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog;
import me.daddychurchill.CityWorld.Support.PlaceNames;

/**
 * A stepped pyramid from a building kind (7.4, {@code "type": "cityworld:pyramid"}): one building over a square of
 * chunks, two to four a side, each storey a tier standing in from the one below it. The owner's ask (2026-11-27):
 * "the pyramid as a data kind rather than a schematic", so that it is furnished, lit, looted, named and found as
 * any building is, and built of whatever a pack's kind file names.
 *
 * <p>Every chunk of it draws its own part from the same few numbers, which come from the kind, the seed and the
 * site's first chunk alone: how many tiers, how high each is, how far each steps in. Coordinates below are the
 * building's own, from its north-west corner ("g" for the whole square, 0 to {@code span - 1}).
 *
 * <ul>
 * <li>The plot is paved; tier 0 stands {@link #MARGIN} in from its edge, and tier t another {@code step} in for
 * each tier under it. A tier's wall is a course of wall, glass between piers every fourth cell, a course of wall;
 * the two middle cells of each face are a slit of the {@code trim} block from the ground to the top.</li>
 * <li>The floor of each tier is the roof of the one below where it shows: a terrace, edged in {@code trim}.</li>
 * <li>Stairs go up the middle in a walled passage two cells wide, one flight a tier, there and back.</li>
 * <li>Each tier is an open floor of the kind's rooms ({@code interior.ground}, {@code floors}, {@code top}), three
 * cells square, kept clear of the passage and, on the ground, of the way in from the doors.</li>
 * <li>Double doors in the middle of the side that faces its road; a mast on top.</li>
 * </ul>
 */
public class PyramidLot extends ConcreteLot {

    /** How far in from the plot's edge the lowest tier stands. */
    private static final int MARGIN = 3;

    private final BuildingCatalog.Entry entry;
    private final BlockFace front;
    private final int partX, partZ, side; // this chunk's place in the square of chunks, and the square's side

    private final int span, mid; // the square's side in blocks, and its middle
    private final int tiers, tierHeight, step;
    private final int stairX; // where the passage's flights begin
    private final Material wall, glass, floor, ground, roof, trim, post, door, stairs;
    private final long seed; // the building's own: the same in every chunk of it

    /**
     * Furnisher names only a pyramid answers to: a whole tier laid out as one open floor, the same plan in every
     * chunk of it. {@code cityworld:lobby} (sofas down the walls with low tables, a reception desk either side of
     * the way in), {@code cityworld:desk_rows} (rows of desks, a chair at each, cabinets along one wall) and
     * {@code cityworld:boardroom} (a long table with chairs down both sides).
     */
    public static final List<String> PLANS = List.of("cityworld:lobby", "cityworld:desk_rows", "cityworld:boardroom");

    public PyramidLot(PlatMap platmap, int chunkX, int chunkZ, BuildingCatalog.Entry entry, BlockFace front, int partX,
            int partZ, int side) {
        super(platmap, chunkX, chunkZ);
        this.entry = entry;
        this.front = front == null ? BlockFace.SOUTH : front;
        this.partX = partX;
        this.partZ = partZ;
        this.side = side;
        trulyIsolated = false; // it is where it was put: never swapped for a backfill lot
        span = side * 16;
        mid = span / 2;

        // the building's own dice: the same for every chunk of it
        long seed = platmap.generator.getWorldSeed() ^ (entry.id().hashCode() * 0x9E3779B97F4A7C15L)
                ^ ((long) (chunkX - partX) * 341873128712L) ^ ((long) (chunkZ - partZ) * 132897987541L);
        Odds dice = new Odds(seed);
        this.seed = seed;
        var kind = entry.kind();
        tierHeight = Math.max(4, Math.min(8, kind.floors().height()));
        step = kind.walls().inset().map(s -> Math.max(1, Math.min(3, s.roll(dice)))).orElse(2);
        // the top tier keeps room for the passage: its flights, a landing at each end, and a way round
        int most = Math.max(1, (span - (tierHeight + 6) - 2 * MARGIN) / (2 * step) + 1);
        tiers = Math.max(1, Math.min(most, kind.floors().above().map(s -> s.roll(dice)).orElse(most)));
        stairX = mid - tierHeight / 2;

        wall = pick(kind, "wall", dice, Material.SMOOTH_STONE);
        glass = pick(kind, "window", dice, Material.GLASS);
        floor = pick(kind, "floor", dice, wall);
        ground = pick(kind, "foundation", dice, floor);
        roof = pick(kind, "roof", dice, floor);
        trim = pick(kind, "trim", dice, null);
        post = pick(kind, "post", dice, wall);
        door = pick(kind, "door", dice, Material.DARK_OAK_DOOR);
        Material steps = pick(kind, "stairs", dice, null);
        if (steps == null)
            steps = stairsOf(wall);
        if (steps == null)
            steps = stairsOf(floor);
        stairs = steps == null ? Material.STONE_BRICK_STAIRS : steps;
        height = tiers;
    }

    private static Material pick(BuildingCatalog.Kind kind, String part, Odds dice, Material otherwise) {
        List<String> names = kind.palette().get(part);
        if (names == null)
            return otherwise;
        List<Material> pool = DataBuildingLot.pool(names);
        return pool.isEmpty() ? otherwise : pool.get(dice.getRandomInt(pool.size()));
    }

    /** A block's stairs, found from its name ({@code x} to {@code x_stairs}, {@code x_bricks} to {@code x_brick_stairs}). */
    private static Material stairsOf(Material block) {
        if (block == null)
            return null;
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock());
        String path = id.getPath();
        for (String name : new String[] { path + "_stairs", path.endsWith("s") ? path.substring(0, path.length() - 1) + "_stairs" : null,
                path.endsWith("_block") ? path.substring(0, path.length() - 6) + "_stairs" : null }) {
            if (name == null)
                continue;
            Material found = Material.of(id.getNamespace() + ":" + name);
            if (found != null && found.getBlock() != net.minecraft.world.level.block.Blocks.AIR)
                return found;
        }
        return null;
    }

    public BuildingCatalog.Entry entry() {
        return entry;
    }

    /** The side its road is on. */
    public BlockFace front() {
        return front;
    }

    /** For a probe: how this chunk of the pyramid was planned. */
    public String describe() {
        return "front " + front + " chunk " + (partX + 1) + "," + (partZ + 1) + " of " + side + "x" + side + ", " + tiers
                + " tiers of " + tierHeight + " stepping " + step;
    }

    public String name(CityWorldGenerator generator) {
        String pattern = generator.text().label("building", entry.kind().name().orElse(entry.kind().title()));
        return pattern.contains("{place}")
                ? pattern.replace("{place}", PlaceNames.at(generator, chunkX - partX + side / 2, chunkZ - partZ + side / 2))
                : pattern;
    }

    @Override
    public String getInteriorDescription() {
        return entry.kind().title();
    }

    @Override
    public String ownLootTable() {
        return entry.kind().loot().orElse(null);
    }

    @Override
    public boolean buildingsDecay(CityWorldGenerator generator) {
        return entry.kind().ruins() && super.buildingsDecay(generator);
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new PyramidLot(platmap, chunkX, chunkZ, entry, front, partX, partZ, side);
    }

    @Override
    public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
        return null;
    }

    @Override
    public boolean floodsNeighbours() {
        return false;
    }

    @Override
    public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
        return getSidewalkLevel(generator) + tiers * tierHeight + 12;
    }

    // ---- the shape, in the building's own coordinates ----------------------------------------------

    /** How far in from the plot's edge tier t stands. */
    private int inset(int tier) {
        return MARGIN + tier * step;
    }

    private boolean within(int tier, int gx, int gz) {
        int m = inset(tier);
        return tier >= 0 && tier < tiers && gx >= m && gx <= span - 1 - m && gz >= m && gz <= span - 1 - m;
    }

    private boolean onWall(int tier, int gx, int gz) {
        int m = inset(tier);
        return within(tier, gx, gz) && (gx == m || gx == span - 1 - m || gz == m || gz == span - 1 - m);
    }

    /** The two middle cells of a face: the slit, and on the ground of the front face the doors. */
    private boolean middle(int tier, int gx, int gz) {
        int m = inset(tier);
        boolean ns = gz == m || gz == span - 1 - m, we = gx == m || gx == span - 1 - m;
        return (ns && !we && (gx == mid - 1 || gx == mid)) || (we && !ns && (gz == mid - 1 || gz == mid));
    }

    private boolean onFront(int tier, int gx, int gz) {
        int m = inset(tier);
        return switch (front) {
        case NORTH -> gz == m;
        case SOUTH -> gz == span - 1 - m;
        case WEST -> gx == m;
        default -> gx == span - 1 - m;
        };
    }

    /** The lane a tier's flight climbs in: the passage's two lanes take turns. */
    private int lane(int tier) {
        return tier % 2 == 0 ? mid - 1 : mid;
    }

    /** Where step k (0 the lowest) of a tier's flight stands: even tiers climb east, odd ones back west. */
    private int stepX(int tier, int k) {
        return tier % 2 == 0 ? stairX + k : stairX + tierHeight - 1 - k;
    }

    /** A cell of the floor of {@code tier} left open over the flight from the tier below: its top step and head room. */
    private boolean stairHole(int tier, int gx, int gz) {
        if (tier < 1 || gz != lane(tier - 1))
            return false;
        // four steps' worth: whoever climbs is three cells tall as they go (a step up, and their own two), and is
        // still half over the step behind. With three the floor's edge was at head height ("bumping head on the
        // stairs", owner 2026-11-30).
        for (int k = Math.max(0, tierHeight - 4); k < tierHeight; k++)
            if (gx == stepX(tier - 1, k))
                return true;
        return false;
    }

    /**
     * The passage and the way round it: nothing is furnished there. On the top tier, where no flight goes on up and
     * the passage has no walls, only the head of the stairs and a cell round it.
     */
    private boolean nearPassage(int tier, int gx, int gz) {
        if (tier == tiers - 1)
            return gx >= stairX - 2 && gx <= stairX + tierHeight + 1 && gz >= mid - 2 && gz <= mid + 1;
        return gx >= stairX - 3 && gx <= stairX + tierHeight + 2 && gz >= mid - 4 && gz <= mid + 3;
    }

    /** The way in from the doors to the passage, on the ground. */
    private boolean onWayIn(int gx, int gz) {
        boolean ns = front == BlockFace.NORTH || front == BlockFace.SOUTH;
        int across = ns ? gx : gz, along = ns ? gz : gx;
        if (across < mid - 3 || across > mid + 2)
            return false;
        return front == BlockFace.NORTH || front == BlockFace.WEST ? along <= mid : along >= mid - 1;
    }

    // ---- drawing ------------------------------------------------------------------------------------

    @Override
    protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
            BiomeGrid biomes, DataContext context, int platX, int platZ) {
        flattenLot(generator, chunk, 4);
        int base = getSidewalkLevel(generator);
        Material paving = Palettes.pickWorld(generator, Palettes.Part.STREET_PEDESTRIAN, getSidewalkMaterial());
        chunk.setLayer(base - 3, 3, generator.materialProvider.itemsSelectMaterial_BuildingCeilings.getRandomMaterial(chunkOdds));
        chunk.setLayer(base, paving);
        Material edge = trim != null ? trim : roof;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int gx = partX * 16 + x, gz = partZ * 16 + z;
                for (int t = 0; t < tiers && within(t, gx, gz); t++) {
                    int at = base + t * tierHeight;
                    if (!stairHole(t, gx, gz))
                        chunk.setBlock(x, at, z, t == 0 ? ground : floor);
                    if (onWall(t, gx, gz)) {
                        boolean doorway = t == 0 && onFront(0, gx, gz) && middle(0, gx, gz);
                        for (int h = 1; h < tierHeight; h++)
                            if (!(doorway && h <= 2))
                                chunk.setBlock(x, at + h, z, wallAt(t, gx, gz, h));
                    }
                    // what covers this cell of the tier: the next tier's floor, or the terrace round its foot
                    if (!within(t + 1, gx, gz))
                        chunk.setBlock(x, at + tierHeight, z, onWall(t, gx, gz) ? edge : roof);
                }
            }
    }

    /** The block of a tier's wall at one cell of it, {@code h} above the tier's floor. */
    private Material wallAt(int tier, int gx, int gz, int h) {
        int m = inset(tier), far = span - 1 - m;
        boolean corner = (gx == m || gx == far) && (gz == m || gz == far);
        if (corner)
            return wall;
        if (middle(tier, gx, gz))
            return trim != null ? trim : glass;
        if (h == 1 || h == tierHeight - 1)
            return wall;
        int along = (gz == m || gz == far) ? gx - m : gz - m;
        return along % 4 == 0 ? wall : glass;
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        int base = getSidewalkLevel(generator);
        boolean named = false;
        for (int t = 0; t < tiers; t++) {
            int at = base + t * tierHeight;
            // the passage: its two walls, and this tier's flight
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    int gx = partX * 16 + x, gz = partZ * 16 + z;
                    if (!within(t, gx, gz) || gx < stairX - 1 || gx > stairX + tierHeight)
                        continue;
                    // (the top tier has no flight to wall in: the stairs come up into an open room)
                    if ((gz == mid - 2 || gz == mid + 1) && t < tiers - 1)
                        chunk.setBlocks(x, at + 1, at + tierHeight, z, wall);
                    if (t < tiers - 1 && gz == lane(t))
                        for (int k = 0; k < tierHeight; k++)
                            if (gx == stepX(t, k)) {
                                if (k > 0)
                                    chunk.setBlocks(x, at + 1, at + 1 + k, z, wall);
                                chunk.setBlock(x, at + 1 + k, z, stairs, t % 2 == 0 ? BlockFace.EAST : BlockFace.WEST);
                            }
                }
            if (generator.getSettings().includeBuildingInteriors) {
                int tier = t;
                // on their own dice: a room reads the floor it is drawn on (PlatLot.withForkedDice)
                withForkedDice(() -> furnish(generator, chunk, tier, base + tier * tierHeight));
            }
        }
        // the doors, each leaf by the chunk it stands in
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int gx = partX * 16 + x, gz = partZ * 16 + z;
                if (!onWall(0, gx, gz) || !onFront(0, gx, gz) || !middle(0, gx, gz))
                    continue;
                boolean ns = front == BlockFace.NORTH || front == BlockFace.SOUTH;
                boolean first = (ns ? gx : gz) == mid - 1;
                // (hinges on the outside of the pair, as SupportBlocks.setDoubleDoor works them out)
                BlockFace state = front.getOppositeFace();
                boolean firstLeft = state == BlockFace.NORTH || state == BlockFace.EAST;
                chunk.setDoor(x, base + 1, z, door, front, first ? !firstLeft : firstLeft);
                if (!named) {
                    generator.reportLocation(entry.path(), name(generator), chunk);
                    named = true;
                }
            }
        // the mast, on the middle of the top
        int top = base + tiers * tierHeight;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int gx = partX * 16 + x, gz = partZ * 16 + z;
                if (gx < mid - 1 || gx > mid || gz < mid - 1 || gz > mid)
                    continue;
                chunk.setBlocks(x, top + 1, top + 5, z, post);
                if (gx == mid && gz == mid) {
                    chunk.setBlocks(x, top + 5, top + 8, z, post);
                    Material light = MaterialTags.pick(MaterialTags.LIGHT_WARNING, chunkOdds, trim);
                    if (light != null)
                        chunk.setBlock(x, top + 8, z, light);
                }
            }
        if (buildingsDecay(generator))
            destroyLot(generator, base + 1, top + 2);
    }

    /**
     * One tier's rooms and lights in this chunk. Rooms are three cells square in slots of the chunk's own (1, 5, 9
     * and 13 each way: a room never crosses into the next chunk, so the seam between two chunks is an aisle), every
     * slot along the outside wall and every other one further in.
     */
    private void furnish(CityWorldGenerator generator, RealBlocks chunk, int tier, int at) {
        int m = inset(tier), far = span - 1 - m;
        String plan = planOf(tier);
        if (plan != null) {
            furnishPlan(chunk, tier, at, plan);
            hangLights(chunk, tier, at);
            return;
        }
        RoomProvider rooms = rooms(tier);
        // the top tier is a room little wider than the stairs: a room in each corner of it, where the slots of the
        // floors below would leave it bare
        boolean topRoom = tier == tiers - 1 && tiers > 1;
        for (int sx = topRoom ? 0 : 1; sx < 16; sx += topRoom ? 1 : 4)
            for (int sz = topRoom ? 0 : 1; sz < 16; sz += topRoom ? 1 : 4) {
                int gx = partX * 16 + sx, gz = partZ * 16 + sz;
                if (topRoom && !((gx == m + 1 || gx == far - 3) && (gz == m + 1 || gz == far - 3) && sx <= 13 && sz <= 13))
                    continue;
                // wholly inside the walls, a cell clear of them
                if (gx < m + 1 || gx + 2 > far - 1 || gz < m + 1 || gz + 2 > far - 1)
                    continue;
                boolean blocked = false;
                for (int dx = 0; dx < 3 && !blocked; dx++)
                    for (int dz = 0; dz < 3 && !blocked; dz++)
                        blocked = nearPassage(tier, gx + dx, gz + dz) || (tier == 0 && onWayIn(gx + dx, gz + dz))
                                || !chunk.isEmpty(sx + dx, at + 1, sz + dz);
                if (blocked)
                    continue;
                // the wall it backs on to: the outside wall where it is against one, else the nearer side
                int west = gx - m, east = far - (gx + 2), north = gz - m, south = far - (gz + 2);
                int least = Math.min(Math.min(west, east), Math.min(north, south));
                boolean outer = least <= 4;
                if (!outer && Math.floorMod(gx / 4 + gz / 4, 2) != 0)
                    continue;
                BlockFace back = least == north ? BlockFace.NORTH : least == south ? BlockFace.SOUTH
                        : least == west ? BlockFace.WEST : BlockFace.EAST;
                rooms.drawFixtures(generator, chunk, chunkOdds, tier, sx, at + 1, sz, 3, tierHeight - 1, 3, back, wall, glass);
            }
        hangLights(chunk, tier, at);
    }

    /** Lights hung under the ceiling, on the aisles. */
    private void hangLights(RealBlocks chunk, int tier, int at) {
        int m = inset(tier), far = span - 1 - m;
        Material light = FurnitureTags.pick(FurnitureTags.HANGING_LIGHT, chunkOdds);
        if (light == null)
            return;
        for (int x = 0; x < 16; x += 4)
            for (int z = 0; z < 16; z += 4) {
                int gx = partX * 16 + x, gz = partZ * 16 + z;
                if (gx <= m || gx >= far || gz <= m || gz >= far || (gx >= stairX - 1 && gx <= stairX + tierHeight
                        && gz >= mid - 2 && gz <= mid + 1))
                    continue;
                int under = at + tierHeight - 1;
                if (chunk.isEmpty(x, under, z) && chunk.isEmpty(x, under - 1, z) && !chunk.isEmpty(x, under + 1, z))
                    chunk.setBlock(x, under, z, light);
            }
    }

    /** The open plan this tier is laid out to, if the name the kind gives it is one of {@link #PLANS}. */
    private String planOf(int tier) {
        var in = entry.kind().interior();
        List<String> names = tier == 0 && !in.ground().isEmpty() ? in.ground()
                : tier == tiers - 1 && tiers > 1 && !in.top().isEmpty() ? in.top() : in.floors();
        if (names.isEmpty())
            return null;
        String name = names.get(Math.floorMod(entry.id().hashCode() + tier * 31, names.size()));
        return PLANS.contains(name) ? name : null;
    }

    private static long roll(long seed, int gx, int gz, int salt) {
        long h = seed ^ (gx * 0x9E3779B97F4A7C15L) ^ (gz * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return (h ^ (h >>> 31)) >>> 1;
    }

    /** Whether a piece of a plan may stand at this cell of a tier's floor: inside the walls, clear of the stairs and the way in. */
    private boolean open(int tier, int gx, int gz) {
        int m = inset(tier);
        return gx > m && gx < span - 1 - m && gz > m && gz < span - 1 - m && !nearPassage(tier, gx, gz)
                && !(tier == 0 && onWayIn(gx, gz));
    }

    /** A desk of a floor of desk rows: every fourth row, an aisle every fifth cell along it, a chair's row before it. */
    private boolean deskAt(int tier, int gx, int gz) {
        int lo = inset(tier) + 1, hi = span - 2 - inset(tier);
        return open(tier, gx, gz) && open(tier, gx, gz - 1) && (gz - lo) % 4 == 3 && gz < hi && (gx - lo) % 5 != 0
                && gx > lo && gx < hi;
    }

    /**
     * One tier as an open floor (owner, 2026-11-28, of the pyramid that was a schematic: "the one with the open
     * lobby and rows of working desks - I liked that layout inside"). The plan is worked out in the building's own
     * coordinates and its pieces chosen from the building's own dice, so every chunk of the tier draws its part
     * of one floor. Pieces are from the furniture pools ({@code desk}, {@code chair}, {@code computer}, {@code
     * sofa}, {@code table}, {@code cabinet}), one block each; with none a slab and a stair stand for desk and seat.
     */
    private void furnishPlan(RealBlocks chunk, int tier, int at, String plan) {
        int m = inset(tier), lo = m + 1, hi = span - 2 - m, y = at + 1;
        long own = seed ^ ((tier + 1) * 0xD6E8FEB86659FD93L);
        Odds dice = new Odds(own);
        Material desk = FurnitureTags.pick(FurnitureTags.DESK, dice, 1, 1, 2), chair = FurnitureTags.pick(FurnitureTags.CHAIR, dice);
        Material computer = FurnitureTags.pick(FurnitureTags.COMPUTER, dice), sofa = FurnitureTags.pick(FurnitureTags.SOFA, dice);
        Material table = FurnitureTags.pick(FurnitureTags.TABLE, dice), cabinet = FurnitureTags.pick(FurnitureTags.CABINET, dice);
        Material clutter = FurnitureTags.pick(FurnitureTags.DESK_DECOR, dice);
        Material plant = FurnitureTags.pick(FurnitureTags.FLOOR_DECOR, dice);
        boolean ns = front == BlockFace.NORTH || front == BlockFace.SOUTH;
        boolean low = front == BlockFace.NORTH || front == BlockFace.WEST; // the front wall is the low one
        BlockFace back = front.getOppositeFace();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int gx = partX * 16 + x, gz = partZ * 16 + z;
                if (!open(tier, gx, gz) || !chunk.isEmpty(x, y, z))
                    continue;
                switch (plan) {
                case "cityworld:desk_rows" -> {
                    if (deskAt(tier, gx, gz)) {
                        // the desk's front is toward its chair, to the north of it
                        stand(chunk, x, y, z, desk, BlockFace.NORTH, false);
                        long r = roll(own, gx, gz, 1) % 10;
                        Material on = r < 7 ? computer : r < 9 ? clutter : null;
                        if (on != null && chunk.isEmpty(x, y + 1, z))
                            chunk.setFurniture(x, y + 1, z, on, FurnitureTags.facingFor(on, BlockFace.NORTH));
                    } else if (deskAt(tier, gx, gz + 1))
                        stand(chunk, x, y, z, chair, BlockFace.SOUTH, true);
                    else if (gz == lo && (gx - lo) % 2 == 1 && cabinet != null)
                        chunk.setFurniture(x, y, z, cabinet, FurnitureTags.facingFor(cabinet, BlockFace.SOUTH));
                }
                case "cityworld:lobby" -> {
                    int across = ns ? gx : gz, along = ns ? gz : gx;
                    int in = low ? along - m : span - 1 - m - along; // cells in from the front wall
                    // reception: a counter of desks either side of the way in, whoever sits at it facing the doors
                    boolean counter = (across >= mid - 9 && across <= mid - 5) || (across >= mid + 4 && across <= mid + 8);
                    if (counter && in == 6) {
                        stand(chunk, x, y, z, desk, back, false);
                        if (across % 2 == 0 && computer != null && chunk.isEmpty(x, y + 1, z))
                            chunk.setFurniture(x, y + 1, z, computer, FurnitureTags.facingFor(computer, back));
                    } else if (counter && in == 7 && across % 2 == 0)
                        stand(chunk, x, y, z, chair, front, true);
                    // sofas in pairs down both side walls, a low table before each pair
                    else if ((across == lo || across == hi) && in >= 3 && along > lo + 1 && along < hi - 1
                            && Math.floorMod(along - lo, 4) >= 2) {
                        BlockFace look = ns ? (across == lo ? BlockFace.EAST : BlockFace.WEST)
                                : (across == lo ? BlockFace.SOUTH : BlockFace.NORTH);
                        stand(chunk, x, y, z, sofa != null ? sofa : chair, look, true);
                    } else if ((across == lo + 2 || across == hi - 2) && in >= 3 && along > lo + 1 && along < hi - 1
                            && Math.floorMod(along - lo, 4) == 2 && table != null)
                        chunk.setFurniture(x, y, z, table, FurnitureTags.facingFor(table, BlockFace.NORTH));
                    // something green between the pairs of sofas, and down both sides of the way in
                    else if (plant != null && (((across == lo || across == hi) && in >= 3 && along > lo + 1 && along < hi - 1
                            && Math.floorMod(along - lo, 4) == 0)
                            || ((across == mid - 5 || across == mid + 4) && in >= 2 && in != 6 && in != 7 && in % 4 == 2
                                    && in < mid - m - 4)))
                        chunk.setFurniture(x, y, z, plant, FurnitureTags.facingFor(plant, front));
                }
                default -> { // the boardroom: a long table either side of the stairs' head, chairs down both sides
                    for (int row : new int[] { lo + 2, hi - 2 }) {
                        if (gx < lo + 2 || gx > hi - 2 || !open(tier, gx, row))
                            continue;
                        if (gz == row) {
                            if (table != null)
                                chunk.setFurniture(x, y, z, table, FurnitureTags.facingFor(table, BlockFace.NORTH));
                            else
                                stand(chunk, x, y, z, desk, BlockFace.NORTH, false);
                            if (table != null)
                                chunk.reconnect(x, y, z);
                            if (roll(own, gx, gz, 2) % 4 == 0 && computer != null && chunk.isEmpty(x, y + 1, z))
                                chunk.setFurniture(x, y + 1, z, computer, FurnitureTags.facingFor(computer,
                                        roll(own, gx, gz, 3) % 2 == 0 ? BlockFace.NORTH : BlockFace.SOUTH));
                        } else if (gz == row - 1)
                            stand(chunk, x, y, z, chair, BlockFace.SOUTH, true);
                        else if (gz == row + 1)
                            stand(chunk, x, y, z, chair, BlockFace.NORTH, true);
                    }
                }
                }
            }
    }

    /**
     * A desk or a seat of a plan, its front (the way whoever sits there looks) toward {@code look}. With no piece
     * from the pools, a slab at desk height or a stair with its back behind the sitter.
     */
    private void stand(RealBlocks chunk, int x, int y, int z, Material piece, BlockFace look, boolean seat) {
        if (piece != null) {
            chunk.setFurniture(x, y, z, piece, FurnitureTags.facingFor(piece, look));
            return;
        }
        if (seat)
            chunk.setStair(x, y, z, Material.SPRUCE_STAIRS, look.getOppositeFace());
        else
            chunk.setBlock(x, y, z, Material.SMOOTH_STONE_SLAB, net.minecraft.world.level.block.state.properties.SlabType.TOP);
    }

    private RoomProvider rooms(int tier) {
        var in = entry.kind().interior();
        RoomProvider found = null;
        if (tier == 0)
            found = DataBuildingLot.rooms(in.ground(), entry.id(), tier);
        else if (tier == tiers - 1)
            found = DataBuildingLot.rooms(in.top(), entry.id(), tier);
        if (found == null)
            found = DataBuildingLot.rooms(in.floors(), entry.id(), tier);
        return found != null ? found : DataBuildingLot.rooms(List.of("cityworld:offices"), entry.id(), tier);
    }
}
