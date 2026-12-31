package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle;
import me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.SubwayStationLot;
import me.daddychurchill.CityWorld.Support.BuildingNames.Building;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.SignStyles;
import me.daddychurchill.CityWorld.worldgen.StationDrawing;

/**
 * The big signs on buildings (8.2): a building's name ({@link BuildingNames}) lettered flat on its wall over the
 * street door, blocks wide, so a street says what its buildings are. The letters are vanilla {@code text_display}
 * entities ({@link TextSigns}), styled from data ({@link SignStyles}).
 *
 * <p><b>Where.</b> A side of a building on a road gets one sign, however many chunks long it is, drawn by the chunk
 * nearest the side's middle; at most {@code perBuilding} sides, those with a street door first. A side on a road
 * with no door has one too: doors go by a chunk's number (west and east in even chunks, north and south in odd ones),
 * so half the shopfronts in a street have none, and are the ones the street sees.
 *
 * <p><b>How big.</b> A building's own number deals it one of three sizes ({@code cities.lots.signs.sizes}), the same
 * for all its sides: a side too short for it has a size less, beside a longer one that has it. What a sign may cover is
 * judged by the whole of it, its board included: a share of the front it stands on, and one storey's band of wall. Where
 * it does not fit it is made a size smaller, and at the smallest it may go on two lines. A large sign is one line of
 * thin letters straight on the wall, set apart where that fits: it has no board and is never bold.
 *
 * <p><b>What wall.</b> The wall is read block by block, as it stands, from over the door to {@link #RISE} above it, and
 * a sign lies wholly on solid wall of one plane with nothing before it: never over a window, a corner or a pipe; and its
 * letters on a band of one material, where one is free. Most walls are windows with one course of wall at each floor.
 * Where no wall is free the sign is a board, and may cross windows.
 *
 * <p><b>The same in whatever order chunks are drawn.</b> The wall reached into in the chunk beside is the bare wall,
 * which stands before any chunk is decorated; what is hung on walls later keeps off that stretch, going by the plan
 * alone ({@link SupportBlocks#keepLettered}). In a ruin, whose walls fall chunk by chunk, a sign keeps to its own; what
 * is left of it there is {@link SignRuins}'.
 *
 * <p><b>The subway.</b> A station's ticket hall is a building like any other here, of the kind {@code subway}: its board
 * hangs over the way in with the station's name under it. The walls of its platforms have the name too ({@link #platform}).
 *
 * <p><b>The railway.</b> A railway station is no building of the plan: it is laid out by worldgen/StationDrawing, which
 * says where on it there is wall for its name, and {@link #railway} letters that: over the door ({@code railway}) and
 * on the boards on its platforms ({@code railway_platform}), one colour for all of a station.
 */
public final class BuildingSigns {

    private BuildingSigns() {
    }

    /** How high over the ground floor's first open cell lettering may stand, how deep a wall may lie in its chunk. */
    private static final int RISE = 11, DEEP = 7;

    /** The same for a public building, whose front is a row of columns: its one bare wall is the frieze over them. */
    private static final int FRIEZE = 18;

    private static int rise(Building b) {
        return b.group.equals("civic") ? FRIEZE : RISE;
    }

    /** How many of a neighbouring chunk's sixteen columns a sign may reach into. */
    private static final int REACH = 8;

    /** The most courses of wall one sign is tried over, and the clear edge left about letters, in blocks. */
    private static final int COURSES = 5;
    private static final double MARGIN_UP = 0.05, MARGIN_ALONG = 0.3;

    /** How strongly letters must stand out from what is behind them (a contrast ratio: 1 none, 21 black on white). */
    private static final double CONTRAST = 2.6, ON_A_COURSE = 2.0;

    /**
     * A side of a building on a road: facing (dx, dz), its sign drawn by the chunk at (platX, platZ), which has
     * {@code before} and {@code after} more chunks of the same side along the axis, and a street door or not.
     */
    public record Face(int dx, int dz, int platX, int platZ, int before, int after, boolean door) {
        int length() {
            return before + 1 + after;
        }

        Direction direction() {
            return dx < 0 ? Direction.WEST : dx > 0 ? Direction.EAST : dz < 0 ? Direction.NORTH : Direction.SOUTH;
        }
    }

    static CityWorldSettingsData.Signs settings(CityWorldGenerator generator) {
        return generator.getSettings().cities.lots().signs();
    }

    public static boolean enabled(CityWorldGenerator generator) {
        return generator.flatWalls && settings(generator).enabled();
    }

    // ------------------------------------------------------------------------------------------------ the plan

    private static boolean road(PlatMap platmap, int x, int z) {
        PlatLot lot = platmap.getLot(x, z);
        return lot != null && (lot.style == LotStyle.ROAD || lot.style == LotStyle.ROUNDABOUT);
    }

    /** A building's sides that are to have a sign, best first, from the plan alone. */
    static List<Face> facesOf(CityWorldGenerator generator, PlatMap platmap, BuildingNames names, Building b) {
        List<Face> best = new ArrayList<>();
        BlockFace front = b.first instanceof DataBuildingLot data ? data.front() : null;
        for (int[] d : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) {
            if (front != null && (front.getModX() != d[0] || front.getModZ() != d[1]))
                continue; // a building sited facing its road has its name there
            Face top = null;
            int ax = Math.abs(d[1]), az = Math.abs(d[0]); // the way along the side
            for (int[] c : b.chunks) {
                if (!road(platmap, c[0] + d[0], c[1] + d[1]) || side(platmap, names, b, d, c[0] - ax, c[1] - az))
                    continue; // not on a road, or not the first of its run
                int length = 1;
                while (side(platmap, names, b, d, c[0] + ax * length, c[1] + az * length))
                    length++;
                Face face = null;
                for (int i = 0; i < length; i++) {
                    int px = c[0] + ax * i, pz = c[1] + az * i;
                    boolean door = Math.floorMod(platmap.originX + px, 2) == 0 ? d[0] != 0 : d[1] != 0;
                    Face here = new Face(d[0], d[1], px, pz, i, length - 1 - i, door);
                    if (face == null || off(here) < off(face) || off(here) == off(face) && here.door && !face.door)
                        face = here;
                }
                if (top == null || better(face, top))
                    top = face;
            }
            if (top != null)
                best.add(top);
        }
        // the ones with a door, then the longest; of equals the building's own number says which
        int turn = (int) (b.unit(3) * 4);
        best.sort((p, q) -> p.door != q.door ? (p.door ? -1 : 1) : p.length() != q.length() ? q.length() - p.length()
                : Integer.compare((p.direction().get2DDataValue() + turn) % 4, (q.direction().get2DDataValue() + turn) % 4));
        int most = settings(generator).perBuilding();
        return List.copyOf(best.size() > most ? best.subList(0, most) : best);
    }

    private static boolean side(PlatMap platmap, BuildingNames names, Building b, int[] d, int x, int z) {
        return names.at(x, z) == b && road(platmap, x + d[0], z + d[1]);
    }

    private static int off(Face face) {
        return Math.abs(face.before - face.after);
    }

    private static boolean better(Face a, Face b) {
        return a.door != b.door ? a.door : a.length() > b.length();
    }

    /**
     * Whether this side of the building here, facing (dx, dz), is to have its name in big letters: by the plan alone, so
     * a building can leave its own small sign off that side before the letters are there.
     */
    public static boolean lettered(CityWorldGenerator generator, PlatMap platmap, int platX, int platZ, int dx, int dz) {
        Building b = enabled(generator) ? BuildingNames.of(generator, platmap).at(platX, platZ) : null;
        if (b != null)
            for (Face face : b.faces)
                if (face.dx == dx && face.dz == dz && face.platX == platX && face.platZ == platZ)
                    return wanted(generator, b, face, b.first.buildingsDecay(generator));
        return false;
    }

    /** Whether this side has its sign, by the building's own number. */
    private static boolean wanted(CityWorldGenerator generator, Building b, Face face, boolean ruin) {
        var set = settings(generator);
        if (b.name().isBlank() || b.unit(1) >= set.shares().getOrDefault(b.kind, set.share()))
            return false;
        return !ruin || b.unit(10 + face.direction().get2DDataValue()) < set.ruin().share();
    }

    // ------------------------------------------------------------------------------------------------ drawing

    /** Letters this chunk's part of its building, once the building stands and before a pack's pieces go on it. */
    public static void apply(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
        if (!enabled(generator))
            return;
        BuildingNames names = BuildingNames.of(generator, platmap);
        Building b = names.at(platX, platZ);
        if (b == null && road(platmap, platX, platZ))
            chunk.keepLettered(across(generator, names, platX, platZ));
        if (b == null || b.faces.isEmpty())
            return;
        boolean ruin = b.first.buildingsDecay(generator);
        List<int[]> bare = new ArrayList<>();
        boolean plaqued = false;
        for (Face face : b.faces) {
            if (!wanted(generator, b, face, ruin))
                continue;
            int step = face.dx != 0 ? platZ - face.platZ : platX - face.platX;
            boolean line = face.dx != 0 ? platX == face.platX : platZ == face.platZ;
            if (line && step == 0) {
                Wall wall = new Wall(generator, chunk, face, rise(b), ruin);
                Sign sign = letter(generator, chunk, b, wall, ruin);
                if (sign != null)
                    bare.add(sign.cells);
                if (!plaqued && !ruin)
                    plaqued = plaque(generator, chunk, names, b, wall, bare);
            } else if (line && !ruin && (step == -1 && face.before > 0 || step == 1 && face.after > 0)) {
                // the sign's own chunk may letter this end of the wall, before this or after it: by the plan alone
                int from = step < 0 ? 16 - REACH : 0, to = step < 0 ? 15 : REACH - 1, floor = floor(generator);
                bare.add(face.dx != 0
                        ? new int[] { face.dx < 0 ? 0 : 15 - DEEP, floor + 2, from, face.dx < 0 ? DEEP : 15, floor + rise(b), to }
                        : new int[] { from, floor + 2, face.dz < 0 ? 0 : 15 - DEEP, to, floor + rise(b), face.dz < 0 ? DEEP : 15 });
            }
        }
        chunk.keepLettered(bare);
    }

    /**
     * The walls beside a street's chunk where a name is, or will be once its building is drawn: a pack's fire escape
     * is hung on them from the street. By the plan alone, all the wall a sign may take, so it is the same whichever
     * of the two chunks is drawn first.
     */
    private static List<int[]> across(CityWorldGenerator generator, BuildingNames names, int platX, int platZ) {
        List<int[]> bare = new ArrayList<>();
        for (int[] d : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) {
            Building b = names.at(platX + d[0], platZ + d[1]);
            if (b == null)
                continue;
            boolean ruin = b.first.buildingsDecay(generator);
            for (Face face : b.faces) {
                if (face.dx != -d[0] || face.dz != -d[1] || !wanted(generator, b, face, ruin)
                        || (face.dx != 0 ? face.platX != platX + d[0] : face.platZ != platZ + d[1]))
                    continue;
                int start = 16 * (face.dx != 0 ? face.platZ - platZ : face.platX - platX);
                int from = start - (face.before > 0 && !ruin ? REACH : 0) - BESIDE;
                int to = start + 15 + (face.after > 0 && !ruin ? REACH : 0) + BESIDE;
                int near = d[0] + d[1] > 0 ? 16 : -1 - DEEP, far = near + DEEP, floor = floor(generator);
                bare.add(face.dx != 0 ? new int[] { near, floor + 2, from, far, floor + rise(b), to }
                        : new int[] { from, floor + 2, near, to, floor + rise(b), far });
            }
        }
        return bare;
    }

    /** How far past its own wall cell a piece hung on a wall may reach along it (a fire escape's landing). */
    private static final int BESIDE = 2;

    /** The ground floor's first open cell. */
    private static int floor(CityWorldGenerator generator) {
        return generator.streetLevel + 2;
    }

    /** Where a sign is looked at from: so far before the chunk's edge, so high over the ground floor. */
    private static final double ROAD = 12, EYE = 0.62;

    /** What stands along a side of a building, column by column along it ({@code u}) and course by course. */
    private static final class Wall {
        final Face face;
        final boolean ruin;
        final RealBlocks chunk;
        final BlockFace out;
        final int from, to, bottom, courses;
        /** The depth of the wall in each cell, from the chunk's edge; -1 for none. Solid, or solid or glass. */
        final int[][] solid, any;
        /** The depth of the first thing in each cell, whatever it is: past {@link #DEEP} for none, -1 for the street's. */
        final int[][] first;
        /** The middle of the street door along the wall and the first course over it; NaN for no door. */
        double door = Double.NaN;
        int doorTop, doorDepth = -1;

        Wall(CityWorldGenerator generator, RealBlocks chunk, Face face, int rise, boolean ruin) {
            this.face = face;
            this.ruin = ruin;
            this.chunk = chunk;
            this.out = BlockFace.fromDirection(face.direction());
            this.from = face.before > 0 && !ruin ? -REACH : 0;
            this.to = face.after > 0 && !ruin ? 16 + REACH : 16;
            this.bottom = floor(generator);
            this.courses = rise + 1;
            this.doorTop = bottom + 2;
            this.solid = new int[to - from][courses];
            this.any = new int[to - from][courses];
            this.first = new int[to - from][courses];
            int doors = 0;
            double sum = 0;
            int[] front = new int[courses]; // what stands foremost in each course of a column; -1: nothing
            for (int u = from; u < to; u++) {
                for (int r = 0; r < courses; r++) {
                    front[r] = -1;
                    solid[u - from][r] = any[u - from][r] = -1;
                    first[u - from][r] = DEEP + 1;
                    int y = bottom + r;
                    boolean own = u >= 0 && u < 16;
                    if (!own && r < 2)
                        continue;
                    for (int k = -1; k <= DEEP; k++) {
                        int x = x(u, k), z = z(u, k);
                        if (open(x, y, z))
                            continue;
                        first[u - from][r] = k;
                        if (k < 0)
                            break; // something of the street's before a wall on the chunk's edge
                        front[r] = k;
                        BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
                        if (r == 0 && state.getBlock() instanceof DoorBlock) {
                            doors++;
                            sum += u + 0.5;
                            doorDepth = k;
                        } else if (chunk.isWallBacking(x, y, z, out))
                            solid[u - from][r] = any[u - from][r] = k;
                        else if (chunk.isGlass(x, y, z) && !(state.getBlock() instanceof IronBarsBlock
                                && state.getSoundType() != SoundType.GLASS)) // (a yard's railing is no window)
                            any[u - from][r] = k;
                        break;
                    }
                }
                for (int r = 3; r < courses; r++)
                    if (any[u - from][r] > 0 && hidden(front, r, any[u - from][r]))
                        solid[u - from][r] = any[u - from][r] = -1;
            }
            if (doors > 0)
                door = sum / doors;
        }

        /**
         * Whether a cell of a wall standing back is behind a ledge below it, for somebody in the middle of the road:
         * a parapet's lowest course behind its cornice is.
         */
        private static boolean hidden(int[] front, int r, int k) {
            for (int below = 2; below < r; below++)
                if (front[below] >= 0 && front[below] < k
                        && EYE + (below + 1 - EYE) * (ROAD + k) / (ROAD + front[below]) > r + 0.05)
                    return true;
            return false;
        }

        int x(int u, int k) {
            return face.dx == 0 ? u : face.dx < 0 ? k : 15 - k;
        }

        int z(int u, int k) {
            return face.dz == 0 ? u : face.dz < 0 ? k : 15 - k;
        }

        /** Air, or a creeper on the wall. */
        boolean open(int x, int y, int z) {
            BlockState state = chunk.getActualBlock(x, y, z).getBlockData();
            return state.isAir() || state.is(Blocks.VINE) || state.is(Blocks.GLOW_LICHEN);
        }

        /** Where the plane of the wall at a depth is, across the chunk. */
        double plane(int k, double off) {
            int out = face.dx + face.dz;
            return out < 0 ? k - off : 16 - k + off;
        }

        /**
         * How long the front is that a stretch of wall is part of, corner to corner, in blocks: along the longest of its
         * courses, at its own depth. The chunk beside is read to its end (its bare wall stands), what lies past that goes
         * by the plan; in a ruin all that is not this chunk's does.
         */
        double front(int u0, int u1, int r0, int r1, int k) {
            double most = 0;
            for (int r = r0; r < r1; r++)
                most = Math.max(most, u1 - u0 + past(u0 - 1, -1, r, k) + past(u1, 1, r, k));
            return most;
        }

        private double past(int u, int step, int r, int k) {
            int beside = step < 0 ? face.before : face.after, n = 0;
            for (;; u += step, n++) {
                if (u >= 0 && u < 16 ? any[u - from][r] == k : beside > 0 && !ruin && u >= -16 && u < 32 && wall(u, r, k))
                    continue;
                boolean end = step < 0 ? u == (ruin ? -1 : -17) : u == (ruin ? 16 : 32); // (all that may be read was wall)
                return n + (end && beside > 0 ? 16 * (ruin ? beside : beside - 1) - (ruin || beside > 1 ? k : 0) : 0);
            }
        }

        private boolean wall(int u, int r, int k) {
            int x = x(u, k), y = bottom + r, z = z(u, k);
            return chunk.isWallBacking(x, y, z, out) || chunk.isGlass(x, y, z);
        }

        /** Whether nothing stands before the wall at a depth, over a stretch of it {along, up} given in blocks. */
        boolean clear(double u0, double u1, double y0, double y1, int k) {
            int a = (int) Math.floor(u0), b = (int) Math.ceil(u1), low = (int) Math.floor(y0) - bottom, high = (int) Math.ceil(y1) - bottom;
            if (a < from || b > to || low < 0 || high > courses)
                return false;
            for (int u = a; u < b; u++)
                for (int r = low; r < high; r++)
                    if (first[u - from][r] < k)
                        return false;
            return true;
        }

        /** Whether some cells of the wall are all of one block. */
        boolean plain(int u0, int u1, int r0, int r1, int k) {
            var first = chunk.getActualBlock(x(u0, k), bottom + r0, z(u0, k)).getBlockData().getBlock();
            for (int u = u0; u < u1; u++)
                for (int r = r0; r < r1; r++)
                    if (chunk.getActualBlock(x(u, k), bottom + r, z(u, k)).getBlockData().getBlock() != first)
                        return false;
            return true;
        }

        /** What colour the wall is behind some of its cells, as the game's map has it; -1 for none to be seen. */
        int color(int u0, int u1, int r0, int r1, int k) {
            long red = 0, green = 0, blue = 0, n = 0;
            for (int u = u0; u < u1; u++)
                for (int r = r0; r < r1; r++) {
                    var block = chunk.getActualBlock(x(u, k), bottom + r, z(u, k));
                    int c = block.getBlockData().getMapColor(block.getLevel(), block.getPos()).col;
                    if (c == 0)
                        continue;
                    red += c >> 16 & 255;
                    green += c >> 8 & 255;
                    blue += c & 255;
                    n++;
                }
            return n == 0 ? -1 : (int) (red / n) << 16 | (int) (green / n) << 8 | (int) (blue / n);
        }
    }

    /** One way to set a name: the sign it would be, its letters a block tall, and what that way is worth. */
    private record Setting(SignDesign design, double worth) {
    }

    /** A place found for a sign: on courses [r0, r1) at a depth, the middle along the wall. */
    private record Spot(SignDesign design, int r0, int r1, int depth, double middle, double score) {
    }

    private record Sign(int[] cells) {
    }

    /** The size dealt to a building's signs, by its own number: the same for every side of it. */
    private static SignDesign.Size sizeOf(CityWorldSettingsData.SignSizes sizes, Building b) {
        var shares = sizes.kinds().get(b.kind);
        if (shares == null)
            shares = sizes.kinds().get(b.group);
        if (shares == null)
            shares = sizes.kinds().getOrDefault("any", CityWorldSettingsData.SignSizes.KINDS.get("any"));
        double at = b.unit(40) * (shares.small() + shares.normal() + shares.large());
        return at < shares.small() ? SignDesign.Size.SMALL
                : at < shares.small() + shares.normal() ? SignDesign.Size.NORMAL : SignDesign.Size.LARGE;
    }

    /** How tall a capital letter of a size is, in blocks. */
    static double capital(CityWorldSettingsData.SignSizes sizes, SignDesign.Size size) {
        return switch (size) {
        case PLATE -> PLATE;
        case SMALL -> sizes.small();
        case NORMAL -> sizes.normal();
        case LARGE -> sizes.large();
        };
    }

    /** The most a plate's capital letter may be: it is fitted into its block of wall. */
    static final double PLATE = 0.3;

    private static Sign letter(CityWorldGenerator generator, RealBlocks chunk, Building b, Wall wall, boolean ruin) {
        var set = settings(generator);
        String look = Palettes.lookOf(generator), district = Palettes.drawingDistrict();
        List<SignStyles.Entry> left = new ArrayList<>(SignStyles.forBuilding(b.kind, b.group, look, district)),
                styles = new ArrayList<>();
        // in the order this building's number puts them: the first whose letters fit and show is the one
        long h = RoomFiles.mix(b.hash, 5);
        for (SignStyles.Entry e; !left.isEmpty() && (e = take(left, district, RoomFiles.mix(h, left.size()))) != null;)
            styles.add(e);
        SignDesign.Size size = sizeOf(set.sizes(), b);
        if (size == SignDesign.Size.LARGE) { // straight on the wall in any style of letters that fits, or not large
            for (SignStyles.Entry e : styles)
                if (!e.style().board()) {
                    Sign sign = letter(generator, chunk, b, wall, e, size, set, ruin, false);
                    if (sign != null)
                        return sign;
                }
            size = SignDesign.Size.NORMAL;
        }
        // a board goes a size smaller where it must; letters give way to the next style first, to stay the size they are
        for (SignStyles.Entry e : styles)
            for (SignDesign.Size s = size; s != SignDesign.Size.PLATE; s = smaller(s)) {
                Sign sign = letter(generator, chunk, b, wall, e, s, set, ruin, false);
                if (sign != null)
                    return sign;
                if (!e.style().board())
                    break;
            }
        for (List<SignStyles.Entry> some : List.of(styles, List.of(PLAIN)))
            for (SignDesign.Size s = size; s != SignDesign.Size.PLATE; s = smaller(s))
                for (SignStyles.Entry e : some)
                    if (e == PLAIN || !e.style().board()) {
                        Sign sign = letter(generator, chunk, b, wall, e, s, set, ruin, e == PLAIN);
                        if (sign != null)
                            return sign;
                    }
        return null;
    }

    private static SignDesign.Size smaller(SignDesign.Size size) {
        return SignDesign.Size.values()[size.ordinal() - 1];
    }

    /** The lettering of last resort: a plain board, over windows if it must be. */
    private static final SignStyles.Entry PLAIN = new SignStyles.Entry(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld", "plain_board"),
            new SignStyles.Style(List.of(), List.of(), List.of(), 1, java.util.Map.of(), "board",
                    List.of("#f4f1e6", "#1c1c1c"), List.of("#20262e", "#f1ede0", "#3b1f1f", "#1f3327"), false, false, false, false,
                    "some", java.util.Optional.empty(), 0, SignStyles.Style.More.DEFAULT));

    /** Takes a style out of the list by weight. */
    static SignStyles.Entry take(List<SignStyles.Entry> styles, String district, long h) {
        double all = 0;
        for (SignStyles.Entry e : styles)
            all += e.style().weightIn(district);
        if (all <= 0)
            return null;
        double at = (h >>> 11) * 0x1.0p-53 * all;
        for (SignStyles.Entry e : styles) {
            at -= e.style().weightIn(district);
            if (at < 0) {
                styles.remove(e);
                return e;
            }
        }
        return styles.remove(styles.size() - 1);
    }

    private static Sign letter(CityWorldGenerator generator, RealBlocks chunk, Building b, Wall wall, SignStyles.Entry entry,
            SignDesign.Size size, CityWorldSettingsData.Signs set, boolean ruin, boolean windows) {
        SignStyles.Style style = entry.style();
        if (!style.comesIn(size.key()))
            return null;
        boolean board = style.board();
        List<Setting> settings = settings(generator, b, entry, set, size);
        // letters on a band of one material, or else on any wall; and (the last resort) a board over windows, only where
        // the wall has no room for one at all
        Spot spot = board ? null : find(wall, wall.solid, settings, style, set, b, true);
        boolean over = false;
        if (spot == null)
            spot = find(wall, wall.solid, settings, style, set, b, false);
        if (spot == null && windows) {
            spot = find(wall, wall.any, settings, style, set, b, false);
            over = spot != null;
        }
        if (spot == null)
            return null;
        SignDesign design = spot.design;
        double half = design.width() / 2;
        int u0 = Math.max(wall.from, (int) Math.floor(spot.middle - half)), u1 = Math.min(wall.to, (int) Math.ceil(spot.middle + half));

        long h = RoomFiles.mix(b.hash, 6);
        int behind = wall.color(u0, u1, spot.r0, spot.r1, spot.depth);
        int letters;
        int[] courses = new int[board ? 0 : spot.r1 - spot.r0]; // a wall may be banded: the letters show on every course
        for (int i = 0; i < courses.length; i++)
            courses[i] = wall.color(u0, u1, spot.r0 + i, spot.r0 + i + 1, spot.depth);
        if (board) {
            Integer ground = colour(lined(style.backgrounds(), lineOf(b)), RoomFiles.mix(h, 1), -1);
            behind = ground == null ? (b.unit(7) < 0.5 ? 0x1E2228 : 0xF1EDE0) : ground;
            design = design.withBoard(behind, rounded(style, b.unit(11), set));
        } else if (behind < 0)
            return null;
        Integer own = colour(lined(style.colors(), lineOf(b)), RoomFiles.mix(h, 2), behind, courses);
        int plain = contrast(0x141414, behind) >= contrast(0xF4F4F0, behind) ? 0x141414 : 0xF4F4F0;
        if (own != null)
            letters = own;
        else if (board || style.colors().isEmpty() && shows(plain, courses))
            letters = plain;
        else
            return null; // none of this style's colours shows on this wall: another style
        design = design.withColor(letters).withLit(!ruin && (style.lit().equalsIgnoreCase("always")
                || !style.lit().equalsIgnoreCase("never") && b.unit(8) < set.lit()));

        double foot = wall.bottom + spot.r0 + (spot.r1 - spot.r0 - design.height()) / 2;
        List<TextSigns.Part> parts;
        if (ruin) {
            Direction facing = wall.face.direction();
            long broken = RoomFiles.mix(b.hash, 30, facing.get2DDataValue());
            design = SignRuins.faded(design, courses, broken, set.ruin().faded());
            int right = facing == Direction.SOUTH || facing == Direction.WEST ? 1 : -1; // the reader's, along the wall
            double middle = spot.middle;
            int depth = spot.depth;
            parts = SignRuins.parts(design, set.ruin(), broken, (x0, x1, y0, y1) -> wall.clear(
                    middle + (right > 0 ? x0 : -x1), middle + (right > 0 ? x1 : -x0), foot + y0, foot + y1, depth));
        } else
            parts = design.parts();
        if (!stand(chunk, wall, spot.depth, spot.middle, foot, design, parts, set.viewRange(),
                b.mark() + "." + wall.face.direction().getName(), "cityworld.sign.kind." + b.kind,
                "cityworld.sign.style." + entry.id().getPath(), "cityworld.sign.size." + size.key(), "cityworld.sign.of." + b.mark(),
                over ? "cityworld.sign.over_glass" : null, ruin ? "cityworld.sign.ruin" : null))
            return null;
        // (what is loose in a ruin hangs lower than the sign did)
        return new Sign(cells(wall, u0, u1, ruin ? Math.max(0, spot.r0 - 2) : spot.r0, spot.r1, spot.depth));
    }

    private static boolean rounded(SignStyles.Style style, double unit, CityWorldSettingsData.Signs set) {
        String asked = style.more().rounded();
        return asked.equalsIgnoreCase("always") || !asked.equalsIgnoreCase("never") && unit < set.rounded();
    }

    private static int[] cells(Wall wall, int u0, int u1, int r0, int r1, int depth) {
        int x0 = wall.x(u0, depth), x1 = wall.x(u1 - 1, depth), z0 = wall.z(u0, depth), z1 = wall.z(u1 - 1, depth);
        return new int[] { Math.min(x0, x1), wall.bottom + r0, Math.min(z0, z1), Math.max(x0, x1), wall.bottom + r1 - 1,
                Math.max(z0, z1) };
    }

    private static boolean stand(RealBlocks chunk, Wall wall, int depth, double along, double foot, SignDesign design,
            List<TextSigns.Part> parts, double range, String id, String... tags) {
        double plane = wall.plane(depth, TextSigns.OFF_WALL);
        return wall.face.dx != 0
                ? TextSigns.place(chunk, plane, foot, along, wall.face.direction(), design, parts, range, id, tags)
                : TextSigns.place(chunk, along, foot, plane, wall.face.direction(), design, parts, range, id, tags);
    }

    // ------------------------------------------------------------------------------------------------ setting the text

    /**
     * The ways a building's name may be set in a style at a size: with a small line under it or not, for a style of
     * letters set apart also with them together (where apart they would be small), and at the smallest on two lines. A
     * large sign is one line, its letters set apart where that fits.
     */
    private static List<Setting> settings(CityWorldGenerator generator, Building b, SignStyles.Entry entry,
            CityWorldSettingsData.Signs set, SignDesign.Size size) {
        SignStyles.Style style = entry.style();
        List<Setting> out = new ArrayList<>();
        String said = b.tagline().isBlank() ? null : b.tagline();
        boolean shop = b.kind.equals("shop"); // its small line is what it sells, which must be said somewhere
        boolean station = b.kind.equals("subway"); // and a station's is which station it is
        boolean small = size == SignDesign.Size.SMALL, large = size == SignDesign.Size.LARGE;
        SignDesign.Size boldest = SignDesign.Size.of(set.sizes().boldest(), null);
        boolean bold = style.bold() && boldest != null && size.ordinal() <= boldest.ordinal();
        String whole = shop && said != null ? b.name() + (generator.text().isEnglish() ? ", " : " \u00b7 ") + said : b.name();
        for (int apart = large && !style.italic() ? Math.max(1, style.spacing()) : style.spacing();; apart = 0) {
            SignDesign as = new SignDesign(b.name(), "", size, 1, 0, style.board() ? 0 : -1, false, bold, style.italic(),
                    style.upper() || large && apart > 0, apart, style.shadow(), false,
                    style.font().map(SignStyles.Font::id).orElse(""), style.font().map(SignStyles.Font::advance).orElse(0),
                    entry.id().getPath());
            // letters set apart as the style has them are worth a quarter off their height, a line under the name a fifth;
            // two lines are for a name that would be a quarter smaller on one
            double worth = apart > 0 ? 1.3 : 1;
            if (said != null && (shop || station || b.unit(4) < set.taglines()))
                out.add(new Setting(as.withText(b.name(), said), worth * 1.25));
            out.add(new Setting(as.withText(whole, ""), worth));
            String two = shop && said != null ? b.name() + "\n" + said : halved(as.dress(b.name(), as.upper(), 0), b.name());
            if (small && apart == 0 && two != null)
                out.add(new Setting(as.withText(two, ""), 0.75));
            if (apart == 0)
                return out;
        }
    }

    /** A name on two lines, broken at the space that makes them most alike as they are {@code shown}; null for one word. */
    private static String halved(String shown, String text) {
        int best = -1, least = Integer.MAX_VALUE;
        for (int i = text.indexOf(' '); i >= 0 && shown.length() == text.length(); i = text.indexOf(' ', i + 1)) {
            if (i + 1 < text.length() && text.charAt(i + 1) == '&')
                continue; // "&" ends a line, never starts one
            int widest = Math.max(GlyphWidths.of(shown.substring(0, i), false), GlyphWidths.of(shown.substring(i + 1), false));
            if (widest < least) {
                least = widest;
                best = i;
            }
        }
        return best <= 0 ? null : text.substring(0, best) + "\n" + text.substring(best + 1);
    }

    // ------------------------------------------------------------------------------------------------ finding the wall

    /** How far below its size's height a sign's letters may be fitted before it is made a size smaller instead. */
    private static final double SHRINK = 0.8;

    /** The least height of a capital letter in the small line under a name, in blocks: it is read from the street. */
    private static final double UNDER_LEAST = 0.3;

    /**
     * The best place on the wall for one of the settings, all of one size: the one worth most, then near the door and
     * the middle. {@code plain}: only where all that is behind the sign is one material.
     */
    private static Spot find(Wall wall, int[][] depth, List<Setting> settings, SignStyles.Style style,
            CityWorldSettingsData.Signs set, Building b, boolean plain) {
        Face face = wall.face;
        double centre = Math.max(0, Math.min(15.99, 8 + 8.0 * (face.after - face.before)));
        if (face.length() == 1 && !Double.isNaN(wall.door))
            centre = wall.door;
        boolean station = b.kind.equals("subway"); // one storey, a third of it doorway: its board may cover more of it
        if (station)
            centre = WAY_IN;
        var sizes = set.sizes();
        int lowest = wall.doorTop - wall.bottom + (b.group.equals("trade") && face.length() > 1 ? 1 : 0); // (a shop's hanging sign)
        Spot best = null;
        int columns = wall.to - wall.from;
        for (int r0 = lowest; r0 < wall.courses; r0++)
            for (int r1 = r0 + 1; r1 <= Math.min(wall.courses, r0 + COURSES); r1++) {
                for (int a = 0; a < columns;) {
                    int k = same(depth, a, r0, r1);
                    int e = a + 1;
                    while (k >= 0 && e < columns && same(depth, e, r0, r1) == k)
                        e++;
                    if (k >= 0) {
                        double front = wall.front(wall.from + a, wall.from + e, r0, r1, k),
                                most = Math.min(sizes.longest(), sizes.widest() * front);
                        for (Setting s : settings) {
                            SignDesign.Size size = s.design.size();
                            double full = capital(sizes, size) * style.size(), w = s.design.width(), h = s.design.height();
                            double cap = Math.min(full, Math.min(Math.min(most, e - a - 2 * MARGIN_ALONG) / w,
                                    Math.min(sizes.tallest(), r1 - r0 - 2 * MARGIN_UP) / h));
                            if (!station)
                                cap = Math.min(cap, Math.sqrt(sizes.covers() * front / (w * h)));
                            double least = size == SignDesign.Size.SMALL ? Math.min(sizes.least(), full) : full * SHRINK;
                            if (cap < (s.design.hasUnder() ? Math.max(least, UNDER_LEAST / SignDesign.UNDER) : least))
                                continue;
                            double half = w * cap / 2, left = wall.from + a + MARGIN_ALONG + half,
                                    right = wall.from + e - MARGIN_ALONG - half;
                            double middle = Math.max(left, Math.min(right, centre));
                            if (middle < 0 || middle >= 16)
                                continue; // it would stand in another chunk
                            if (plain && !wall.plain((int) Math.floor(middle - half), (int) Math.ceil(middle + half), r0, r1, k))
                                continue;
                            double score = s.worth * cap / full - 0.02 * (r0 - lowest) - 0.01 * (r1 - r0)
                                    - 0.012 * Math.abs(middle - centre);
                            if (best == null || score > best.score + 1e-9)
                                best = new Spot(s.design.withSize(size, cap), r0, r1, k, middle, score);
                        }
                    }
                    a = e;
                }
            }
        return best;
    }

    /** The middle of a subway station's way in along its wall: three cells, 7 to 9. */
    private static final double WAY_IN = 8.5;

    /** The one depth of the wall in a column over some courses, or -1. */
    private static int same(int[][] depth, int column, int r0, int r1) {
        int k = depth[column][r0];
        for (int r = r0 + 1; r < r1; r++)
            if (depth[column][r] != k)
                return -1;
        return k;
    }

    // ------------------------------------------------------------------------------------------------ the plate by the door

    /** A small plate on the wall by the street door: an office building's firms, or its name and what it is. */
    private static boolean plaque(CityWorldGenerator generator, RealBlocks chunk, BuildingNames names, Building b,
            Wall wall, List<int[]> bare) {
        var set = settings(generator);
        if (Double.isNaN(wall.door) || b.kind.equals("vacant") || b.unit(20) >= set.plaques())
            return false;
        String district = Palettes.drawingDistrict();
        List<SignStyles.Entry> styles = new ArrayList<>(
                SignStyles.forPlaque(b.kind, b.group, Palettes.lookOf(generator), district));
        SignStyles.Entry entry = styles.isEmpty() ? null : take(styles, district, RoomFiles.mix(b.hash, 21));
        if (entry == null)
            return false;
        SignStyles.Style style = entry.style();
        List<String> lines = new ArrayList<>();
        if (b.group.equals("business"))
            lines.addAll(names.tenants(b, 2 + (int) (b.unit(22) * 3)));
        else {
            int widest = 72; // or the longest word
            for (String word : (b.name() + " " + b.tagline()).split(" +"))
                widest = Math.max(widest, GlyphWidths.of(word, false));
            lines.addAll(BuildingNames.wrap(b.name(), widest));
            if (!b.tagline().isBlank())
                lines.addAll(BuildingNames.wrap(b.tagline(), widest));
        }
        if (lines.isEmpty() || lines.size() > 5)
            return false;
        String text = String.join("\n", lines);
        // at eye height, on the wall just beside the door: the side that has a wall
        int r = 1, side = b.unit(23) < 0.5 ? -1 : 1;
        for (int turn = 0; turn < 2; turn++, side = -side) {
            int u = (int) Math.floor(wall.door) + side;
            if (u < 0 || u > 15 || wall.solid[u - wall.from][r] < 0)
                continue;
            int k = wall.solid[u - wall.from][r];
            Integer ground = colour(style.backgrounds(), RoomFiles.mix(b.hash, 24), -1);
            int back = ground == null ? 0x2B2B2B : ground;
            Integer own = colour(style.colors(), RoomFiles.mix(b.hash, 25), back);
            int letters = own != null ? own : contrast(0x141414, back) >= contrast(0xF4F4F0, back) ? 0x141414 : 0xF4F4F0;
            SignDesign design = new SignDesign(text, "", SignDesign.Size.PLATE, 1, letters, back, rounded(style, b.unit(12), set),
                    style.bold(), style.italic(), style.upper(), 0, style.shadow(), false,
                    style.font().map(SignStyles.Font::id).orElse(""), style.font().map(SignStyles.Font::advance).orElse(0),
                    entry.id().getPath());
            design = design.withSize(SignDesign.Size.PLATE, Math.min(PLATE, 0.94 / Math.max(design.width(), design.height())));
            stand(chunk, wall, k, u + 0.5, wall.bottom + r + (1 - design.height()) / 2, design, design.parts(),
                    Math.min(1, set.viewRange()), b.mark() + ".plate." + wall.face.direction().getName(), "cityworld.sign.plaque",
                    "cityworld.sign.style." + entry.id().getPath(), "cityworld.sign.size.plate", "cityworld.sign.of." + b.mark());
            bare.add(cells(wall, u, u + 1, r, r + 1, k));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ the subway's platforms

    /** The course of a platform hall's wall its name goes on, over the hall's floor: between the stripe and the lights. */
    private static final int COURSE = 4;

    /** How much of that course a name's board takes, and the least height of a capital letter there, in blocks. */
    private static final double COURSE_FILLED = 0.8, PLATFORM_LEAST = 0.3;

    /**
     * The station's name on both long walls of the platforms in this chunk (8.2), a board each: on the longest stretch
     * of wall that can be seen from the platform, which stairs stand before part of. {@code line}: the line's colour;
     * {@code own}: the station's chunk. A station has them all or, by its own number, none.
     */
    static void platform(CityWorldGenerator generator, RealBlocks chunk, int floorY, boolean alongX, String name, int line,
            int[] own) {
        var set = settings(generator);
        long hash = RoomFiles.mix(generator.getWorldSeed(), 0x706C6174L, own[0], own[1]);
        if (RoomFiles.unit(RoomFiles.mix(hash, 1)) >= set.shares().getOrDefault("platform", set.share()))
            return;
        String district = Palettes.drawingDistrict();
        List<SignStyles.Entry> styles = new ArrayList<>(
                SignStyles.forBuilding("platform", "transit", Palettes.lookOf(generator), district));
        styles.removeIf(e -> !e.style().board()); // (letters alone would lie across the tiles and the piers between them)
        SignStyles.Entry entry = styles.isEmpty() ? PLAIN : take(styles, district, RoomFiles.mix(hash, 2));
        SignStyles.Style style = entry == null ? PLAIN.style() : entry.style();
        Integer ground = colour(lined(style.backgrounds(), line), RoomFiles.mix(hash, 3), -1);
        int board = ground == null ? 0x1E2228 : ground;
        Integer letters = colour(lined(style.colors(), line), RoomFiles.mix(hash, 4), board);
        SignDesign design = new SignDesign(name, "", SignDesign.Size.SMALL, 1,
                letters != null ? letters : contrast(0x141414, board) >= contrast(0xF4F4F0, board) ? 0x141414 : 0xF4F4F0, board,
                rounded(style, RoomFiles.unit(RoomFiles.mix(hash, 5)), set), style.bold(), style.italic(), style.upper(),
                style.spacing(), style.shadow(), false, style.font().map(SignStyles.Font::id).orElse(""),
                style.font().map(SignStyles.Font::advance).orElse(0), (entry == null ? PLAIN : entry).id().getPath());
        boolean ruin = generator.isApocalypseStyle();
        int y = floorY + COURSE;
        for (int side = 0; side < 2; side++) {
            Direction facing = alongX ? side == 0 ? Direction.SOUTH : Direction.NORTH : side == 0 ? Direction.EAST : Direction.WEST;
            long h = RoomFiles.mix(hash, 6, chunk.sectionX * 31L + chunk.sectionZ, floorY * 2L + side);
            if (ruin && RoomFiles.unit(h) >= set.ruin().share())
                continue;
            int from = 0, to = 0; // the longest run of columns whose wall is in view
            for (int a = 0; a < 16; a++) {
                int e = a;
                while (e < 16 && inView(chunk, alongX, side, e, y))
                    e++;
                if (e - a > to - from) {
                    from = a;
                    to = e;
                }
                a = e;
            }
            double cap = Math.min(Math.min(set.sizes().small(), COURSE_FILLED / design.height()),
                    Math.min(set.sizes().longest(), to - from - 2 * MARGIN_ALONG) / design.width());
            if (cap < PLATFORM_LEAST)
                continue;
            SignDesign made = design.withSize(SignDesign.Size.SMALL, cap);
            double along = (from + to) / 2.0, foot = y + (1 - made.height()) / 2;
            double plane = side == 0 ? 1 + TextSigns.OFF_WALL : 15 - TextSigns.OFF_WALL;
            List<TextSigns.Part> parts;
            if (ruin) {
                made = SignRuins.faded(made, new int[0], h, set.ruin().faded());
                parts = SignRuins.parts(made, set.ruin(), h, (x0, x1, y0, y1) -> y0 > -1); // (down to the benches)
            } else
                parts = made.parts();
            String mark = own[0] + "." + own[1];
            TextSigns.place(chunk, alongX ? along : plane, foot, alongX ? plane : along, facing, made, parts,
                    Math.min(1, set.viewRange()),
                    mark + ".platform." + chunk.sectionX + "." + chunk.sectionZ + "." + floorY + "." + facing.getName(),
                    "cityworld.sign.kind.platform", "cityworld.sign.style." + made.style(), "cityworld.sign.size.small",
                    "cityworld.sign.of." + mark, ruin ? "cityworld.sign.ruin" : null);
        }
    }

    // ------------------------------------------------------------------------------------------------ a railway station

    /** The least height of a capital letter on a railway station's boards, in blocks. */
    private static final double RAILWAY_LEAST = 0.2;

    private static long railway(CityWorldGenerator generator, StationDrawing.Place place) {
        return RoomFiles.mix(generator.getWorldSeed(), 0x7261696CL, place.x(), place.z());
    }

    /** Whether a railway station has its name in big letters: by its own number, from the setting's share. */
    public static boolean railwayNamed(CityWorldGenerator generator, StationDrawing.Place place) {
        if (!enabled(generator) || place.name() == null || place.name().isBlank())
            return false;
        var set = settings(generator);
        return RoomFiles.unit(RoomFiles.mix(railway(generator, place), 1)) < set.shares().getOrDefault("railway", set.share());
    }

    /**
     * Letters one of a railway station's boards (8.2) from the chunk its middle is in. Over the door: "Ashford Station",
     * as the world's language says it ({@code buildingNames.railway}), on one line or two, whichever is the larger; on
     * a platform the place's name, and under it where the line goes to, if that is known. {@code n}: which board it is.
     */
    public static void railway(CityWorldGenerator generator, RealBlocks chunk, StationDrawing.Place place, StationDrawing.Board on,
            int n) {
        var set = settings(generator);
        long hash = railway(generator, place), own = RoomFiles.mix(hash, 10, n);
        boolean ruin = generator.isApocalypseStyle();
        if (ruin && RoomFiles.unit(own) >= set.ruin().share())
            return;
        String kind = on.front() ? "railway" : "railway_platform";
        // (no district: a station may stand in none, and all of it is lettered alike)
        List<SignStyles.Entry> styles = new ArrayList<>(SignStyles.forBuilding(kind, "transit", Palettes.lookOf(generator), null));
        styles.removeIf(e -> !e.style().board()); // (its walls are a mix of blocks: letters alone would be lost on them)
        SignStyles.Entry entry = styles.isEmpty() ? PLAIN : take(styles, null, RoomFiles.mix(hash, 2));
        if (entry == null)
            entry = PLAIN;
        SignStyles.Style style = entry.style();
        Integer ground = colour(style.backgrounds(), RoomFiles.mix(hash, 3), -1);
        int board = ground == null ? 0x17324A : ground;
        Integer letters = colour(style.colors(), RoomFiles.mix(hash, 4), board);
        SignDesign design = new SignDesign(place.name(), "", SignDesign.Size.SMALL, 1,
                letters != null ? letters : contrast(0x141414, board) >= contrast(0xF4F4F0, board) ? 0x141414 : 0xF4F4F0, board,
                rounded(style, RoomFiles.unit(RoomFiles.mix(hash, 5)), set), style.bold(), style.italic(), style.upper(),
                style.spacing(), style.shadow(), !ruin && (style.lit().equalsIgnoreCase("always")
                        || !style.lit().equalsIgnoreCase("never") && RoomFiles.unit(RoomFiles.mix(hash, 6)) < set.lit()),
                style.font().map(SignStyles.Font::id).orElse(""), style.font().map(SignStyles.Font::advance).orElse(0),
                entry.id().getPath());
        boolean alongX = on.facing().getStepX() == 0;
        double long_ = (alongX ? on.x1() - on.x0() : on.z1() - on.z0()) + 1, high = on.y1() - on.y0() + 1;
        List<SignDesign> ways = new ArrayList<>();
        if (on.front()) {
            List<String> said = BuildingNames.list(generator, "buildingNames.railway");
            String name = said == null || said.isEmpty() ? place.name()
                    : said.get((int) Math.floorMod(RoomFiles.mix(hash, 7), (long) said.size())).replace("{station}", place.name());
            ways.add(design.withText(name, ""));
            String two = high > 1 ? halved(design.dress(name, design.upper(), 0), name) : null;
            if (two != null)
                ways.add(design.withText(two, ""));
        } else
            ways.add(design.withText(place.name(), place.to() == null || place.to().isBlank() ? ""
                    : generator.text().sign("to") + " " + place.to()));
        SignDesign.Size size = high > 2 ? SignDesign.Size.NORMAL : SignDesign.Size.SMALL;
        SignDesign.Size boldest = SignDesign.Size.of(set.sizes().boldest(), null);
        if (design.bold() && (boldest == null || size.ordinal() > boldest.ordinal()))
            for (int i = 0; i < ways.size(); i++)
                ways.set(i, ways.get(i).thin());
        double most = (high > 2 ? set.sizes().normal() : set.sizes().small()) * style.size();
        SignDesign made = null;
        double best = 0;
        for (SignDesign way : ways) {
            double cap = Math.min(most, Math.min(Math.min(long_ - 2 * MARGIN_UP, set.sizes().longest()) / way.width(),
                    Math.min(high - 2 * MARGIN_UP, set.sizes().tallest()) / way.height()));
            double worth = cap * (way.text().indexOf('\n') >= 0 ? 0.75 : 1); // two lines where one would be a quarter smaller
            if (cap >= RAILWAY_LEAST && worth > best) {
                best = worth;
                made = way.withSize(size, cap);
            }
        }
        if (made == null)
            return;
        double foot = on.y0() + (high - made.height()) / 2;
        List<TextSigns.Part> parts;
        if (ruin) {
            made = SignRuins.faded(made, new int[0], own, set.ruin().faded());
            double down = on.front() ? -1 : -0.6;
            parts = SignRuins.parts(made, set.ruin(), own, (x0, x1, y0, y1) -> y0 > down);
        } else
            parts = made.parts();
        double x = (on.x0() + on.x1() + 1) / 2.0 - chunk.getOriginX(), z = (on.z0() + on.z1() + 1) / 2.0 - chunk.getOriginZ();
        double off = 0.5 + TextSigns.OFF_WALL; // (the wall is one block thick: its face is half a block from its middle)
        String mark = "rail." + place.x() + "." + place.z();
        TextSigns.place(chunk, x + on.facing().getStepX() * off, foot, z + on.facing().getStepZ() * off, on.facing(), made, parts,
                on.front() ? set.viewRange() : Math.min(1, set.viewRange()), mark + "." + n, "cityworld.sign.kind." + kind,
                "cityworld.sign.style." + made.style(), "cityworld.sign.size." + made.size().key(), "cityworld.sign.of." + mark,
                ruin ? "cityworld.sign.ruin" : null);
    }

    /** Whether a cell of a platform hall's wall is a whole one with nothing before it as far as the tracks. */
    private static boolean inView(RealBlocks chunk, boolean alongX, int side, int along, int y) {
        int wall = side == 0 ? 0 : 15, in = side == 0 ? 1 : -1;
        if (!chunk.isWallBacking(alongX ? along : wall, y, alongX ? wall : along, alongX ? side == 0 ? BlockFace.SOUTH : BlockFace.NORTH
                : side == 0 ? BlockFace.EAST : BlockFace.WEST))
            return false;
        for (int d = 1; d <= 4; d++) { // the platform
            int across = wall + d * in, x = alongX ? along : across, z = alongX ? across : along;
            if (!chunk.isEmpty(x, y, z) || d > 1 && !chunk.isEmpty(x, y - 1, z))
                return false;
        }
        return true;
    }

    /** The colour of the subway line a building is a station of; -1 for any other building. */
    private static int lineOf(Building b) {
        return b.first instanceof SubwayStationLot station ? Subway.rgbOf(station.lineColour()) : -1;
    }

    /** A style's colours with the word {@code line} read as the subway line's own colour. */
    private static List<String> lined(List<String> colors, int line) {
        if (!colors.contains("line"))
            return colors;
        List<String> out = new ArrayList<>(colors);
        out.replaceAll(c -> c.equals("line") && line >= 0 ? String.format(java.util.Locale.ROOT, "#%06x", line) : c);
        return out;
    }

    // ------------------------------------------------------------------------------------------------ colours

    /** One of a style's colours that shows on what is behind (any, with nothing behind: -1); null for none. */
    static Integer colour(List<String> colors, long h, int behind, int... courses) {
        int n = colors.size(), from = n == 0 ? 0 : (int) Math.floorMod(h, (long) n);
        for (int i = 0; i < n; i++) {
            Integer c = parse(colors.get((from + i) % n));
            if (c != null && (behind < 0 || contrast(c, behind) >= CONTRAST) && shows(c, courses))
                return c;
        }
        return null;
    }

    /** Whether letters of a colour show on each of these colours (-1: a course with none to be seen). */
    private static boolean shows(int letters, int[] courses) {
        for (int c : courses)
            if (c >= 0 && contrast(letters, c) < ON_A_COURSE)
                return false;
        return true;
    }

    static Integer parse(String color) {
        try {
            return Integer.parseInt(color.startsWith("#") ? color.substring(1) : color, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The contrast ratio of two colours, 1 to 21 (as web pages are judged by). */
    static double contrast(int a, int b) {
        double x = light(a), y = light(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double light(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
    }

    private static double linear(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
