package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import me.daddychurchill.CityWorld.worldgen.ShiftedRegion;
import me.daddychurchill.CityWorld.worldgen.SignStyles;
import me.daddychurchill.CityWorld.worldgen.Spawns;

/**
 * The little name plate on a desk (8.2, in worlds made with it; owner, 2026-12-29: "reception desks in office and
 * apartment desks could do with a little "reception" name plate on the desk. if the plate takes custom text it can also
 * power "CEO" "The boss" style ones in office"): who sits here, at the front edge of the desk, read by whoever comes to
 * it.
 *
 * <p>It is a {@link SignDesign} like the names on buildings, drawn in the same vanilla text displays, with a thin block
 * display behind them for a body, so it needs no mod on a client and says anything. What it says comes from the world's
 * language ({@code deskPlates.reception}, {@code .executive}, {@code .office}), how it looks from the sign styles of
 * the form {@code desk}, how many there are from {@code cities.lots.signs.desks}. A player takes one down, sets one up
 * and writes on it as with the big ones ({@link SignTools}).
 *
 * <p>A desk is noted while its floor is furnished ({@link #want}) and gets its plate when the chunk's building is done
 * ({@link #apply}): by then a ruin's rubble has taken the desks it takes.
 */
public final class DeskPlates {

    private DeskPlates() {
    }

    /** What the one display is tagged that says all of a plate: no {@link TextSigns#MAIN}, which hangs on a wall. */
    public static final String MAIN = TextSigns.TAG + ".desk";

    /** A capital letter's height, the widest plate on one block of desk and on several, the tallest, all in blocks. */
    static final double CAPITAL = 0.075, WIDEST = 0.86, WIDEST_LONG = 1.3, TALLEST = 0.26;

    /** The body: how deep it is, how far it shows round the face, and how far it stands in from the desk's edge. */
    static final double DEEP = 0.05, RIM = 0.0125, IN = 0.03;

    /** How far the face stands before the body, and the letters before the face. */
    private static final double FACE = 0.002, LETTERS = 0.006;

    /** Seen from twenty-five blocks on a client's default settings: nobody reads it from further. */
    static final double RANGE = 0.4;

    private static final String BODY = "minecraft:dark_oak_planks";

    /** A run of desk that is to have a plate: its cells in the chunk, and which way whoever comes to it stands. */
    public record Wanted(String kind, int[] xs, int[] zs, int y, Direction visitor, long hash, int turn) {
    }

    /**
     * Notes a desk. {@code hash}: its building's own number, which picks the look (one for a building) and where in the
     * list its plates begin; {@code turn}: which of them this is, so two offices side by side do not say the same.
     */
    public static void want(CityWorldGenerator generator, RealBlocks chunk, String kind, List<int[]> cells, int y,
            BlockFace visitor, long hash, int turn) {
        if (cells.isEmpty() || !BuildingSigns.enabled(generator))
            return;
        double share = BuildingSigns.settings(generator).desks().of(kind);
        int[] first = cells.get(0);
        if (RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), 0x6465736BL, chunk.getBlockX(first[0]), y,
                chunk.getBlockZ(first[1]))) >= share)
            return;
        // the odd one is a boss's below the bosses' floor too ("CEO", "The Boss"): few buildings have such a floor
        if (kind.equals("office") && RoomFiles.unit(RoomFiles.mix(generator.getWorldSeed(), 0x626F7373L, chunk.getBlockX(first[0]),
                y, chunk.getBlockZ(first[1]))) < BuildingSigns.settings(generator).desks().boss())
            kind = "executive";
        chunk.deskPlates.add(new Wanted(kind, cells.stream().mapToInt(c -> c[0]).toArray(),
                cells.stream().mapToInt(c -> c[1]).toArray(), y, visitor.toDirection(), hash, turn));
    }

    /** Stands the plates of the desks this chunk has, once all of it is drawn. */
    public static void apply(CityWorldGenerator generator, RealBlocks chunk) {
        for (Wanted desk : chunk.deskPlates)
            stand(generator, chunk, desk);
        chunk.deskPlates.clear();
    }

    private static void stand(CityWorldGenerator generator, RealBlocks chunk, Wanted desk) {
        String[] said = said(generator, desk);
        String district = Palettes.drawingDistrict();
        List<SignStyles.Entry> styles = new ArrayList<>(
                SignStyles.forDesk(desk.kind, Palettes.lookOf(generator), district));
        SignStyles.Entry entry = styles.isEmpty() ? null : BuildingSigns.take(styles, district, RoomFiles.mix(desk.hash, 31));
        if (said == null || entry == null)
            return;
        SignDesign design = design(entry, said[0], said[1], RoomFiles.mix(desk.hash, 32));

        // the desk as it stands now: only cells whose block is still there, with a top that something can stand on
        boolean alongX = desk.visitor.getStepX() == 0;
        int n = desk.xs.length;
        double[] tops = new double[n], fronts = new double[n];
        for (int i = 0; i < n; i++) {
            double[] top = top(chunk.getActualBlock(desk.xs[i], desk.y, desk.zs[i]).getBlockData(), desk.visitor);
            tops[i] = top == null ? -1 : top[0];
            fronts[i] = top == null ? 0 : top[1];
            // nobody comes to the side of a desk that stands against a wall
            int vx = desk.xs[i] + desk.visitor.getStepX(), vz = desk.zs[i] + desk.visitor.getStepZ();
            if (vx < 0 || vx > 15 || vz < 0 || vz > 15 || chunk.isWallBacking(vx, desk.y, vz, BlockFace.fromDirection(desk.visitor.getOpposite())))
                tops[i] = -1;
        }
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            low = Math.min(low, alongX ? desk.xs[i] : desk.zs[i]);
            high = Math.max(high, alongX ? desk.xs[i] : desk.zs[i]);
        }
        // the middle of the desk, else the nearest place to it with nothing in the way
        double middle = (low + high + 1) / 2.0;
        List<Double> places = new ArrayList<>();
        for (double at = low + 0.5; at <= high + 0.5 + 1e-6; at += 0.5)
            places.add(at);
        places.sort(java.util.Comparator.comparingDouble(at -> Math.abs(at - middle)));
        for (double at : places) {
            boolean joint = Math.abs(at - Math.floor(at)) < 1e-6;
            SignDesign fits = fitted(design, joint || at == middle && n > 2 ? Math.min(WIDEST_LONG, n - 0.1) : WIDEST);
            double half = fits.width() / 2 + RIM;
            double foot = -1, front = 0;
            boolean stands = true;
            for (int cell = (int) Math.floor(at - half + 1e-6); cell <= (int) Math.ceil(at + half - 1e-6) - 1 && stands; cell++) {
                int i = 0;
                while (i < n && (alongX ? desk.xs[i] : desk.zs[i]) != cell)
                    i++;
                stands = i < n && tops[i] > 0 && (foot < 0 || Math.abs(foot - tops[i]) < 1e-3);
                if (stands) {
                    foot = tops[i];
                    front = fronts[i];
                }
            }
            if (!stands || foot < 0)
                continue;
            int row = alongX ? desk.zs[0] : desk.xs[0], out = desk.visitor.getStepX() + desk.visitor.getStepZ();
            double plane = row + 0.5 + out * (front - IN);
            double x = alongX ? at : plane, z = alongX ? plane : at, y = desk.y + foot;
            AABB box = box(x, y, z, desk.visitor, fits);
            if (blocked(chunk, box))
                continue;
            String id = "desk." + chunk.getBlockX(desk.xs[0]) + "." + desk.y + "." + chunk.getBlockZ(desk.zs[0]);
            for (CompoundTag data : data(chunk.getOriginX() + x, y + ShiftedRegion.shiftOf(chunk.getWorld()),
                    chunk.getOriginZ() + z, desk.visitor, fits, Math.min(RANGE, BuildingSigns.settings(generator).viewRange()), id,
                    TextSigns.TAG + ".kind." + desk.kind, TextSigns.TAG + ".style." + entry.id().getPath()))
                Spawns.placeEntity(chunk, data.getStringOr("id", ""), data, 0, 0, 0, 0, false);
            return;
        }
    }

    /** The height of a block's top in its cell and how far that reaches toward a side from the middle; null for none. */
    private static double[] top(BlockState state, Direction side) {
        double high = 0, reach = -1;
        for (AABB box : state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs())
            high = Math.max(high, box.maxY);
        if (high < 0.5 || high > 1.001)
            return null;
        for (AABB box : state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs())
            if (box.maxY > high - 1e-3)
                reach = Math.max(reach, switch (side) {
                case WEST -> 0.5 - box.minX;
                case EAST -> box.maxX - 0.5;
                case NORTH -> 0.5 - box.minZ;
                default -> box.maxZ - 0.5;
                });
        return reach < 0.2 ? null : new double[] { high, Math.min(0.5, reach) };
    }

    /** Whether anything on the desk (a screen, a telephone) stands where the plate would, in the chunk's own cells. */
    private static boolean blocked(RealBlocks chunk, AABB box) {
        for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX); x++)
            for (int y = (int) Math.floor(box.minY + 1e-3); y <= (int) Math.floor(box.maxY); y++)
                for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ); z++) {
                    if (x < 0 || x > 15 || z < 0 || z > 15)
                        return true;
                    if (meets(chunk.getActualBlock(x, y, z).getBlockData(), x, y, z, box.move(0, 1e-3, 0)))
                        return true;
                }
        return false;
    }

    static boolean meets(BlockState state, int x, int y, int z, AABB box) {
        if (!state.isAir())
            for (AABB part : state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs())
                if (part.move(x, y, z).intersects(box))
                    return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ what it says

    /** The two lines of a plate, the second maybe empty; null where the language's list and the English have none. */
    private static String[] said(CityWorldGenerator generator, Wanted desk) {
        List<String> list = BuildingNames.list(generator, "deskPlates." + desk.kind);
        if (list == null || list.isEmpty())
            return null;
        long h = RoomFiles.mix(desk.hash, desk.kind.hashCode());
        String line = list.get((int) Math.floorMod((h >>> 8) + desk.turn, (long) list.size()));
        long who = RoomFiles.mix(h, desk.turn, desk.xs[0], desk.zs[0], desk.y);
        if (line.contains("{surname}"))
            line = line.replace("{surname}", generator.odonymProvider.generateSurname(generator, new Odds(RoomFiles.mix(who, 1))));
        if (line.contains("{given}"))
            line = line.replace("{given}", generator.odonymProvider.generateGivenName(generator, new Odds(RoomFiles.mix(who, 2))));
        int nl = line.indexOf('\n');
        return nl < 0 ? new String[] { line, "" } : new String[] { line.substring(0, nl), line.substring(nl + 1) };
    }

    private static SignDesign design(SignStyles.Entry entry, String name, String under, long h) {
        SignStyles.Style style = entry.style();
        Integer ground = BuildingSigns.colour(style.backgrounds(), RoomFiles.mix(h, 1), -1);
        int back = ground == null ? BRASS : ground;
        Integer own = BuildingSigns.colour(style.colors(), RoomFiles.mix(h, 2), back);
        return new SignDesign(name, under, SignDesign.Size.PLATE, CAPITAL * style.size(), own != null ? own : SignTools.plain(back),
                back, false, style.bold(), style.italic(), style.upper(), style.spacing(), style.shadow(), false,
                style.font().map(SignStyles.Font::id).orElse(""), style.font().map(SignStyles.Font::advance).orElse(0),
                entry.id().getPath());
    }

    /** A plate a player makes, with nothing on it yet: dark letters on brass. */
    private static final int BRASS = 0xC2A050, ENGRAVED = 0x2A1F0A;

    static SignDesign blank() {
        return new SignDesign("", "", SignDesign.Size.PLATE, CAPITAL, ENGRAVED, BRASS, false, false, false, false, 0, false, false,
                "", 0, "by_hand");
    }

    /** Any sign made a plate for a desk: its own words and colours, on a ground if it had none. */
    static SignDesign plate(SignDesign sign) {
        boolean bare = !sign.hasBoard();
        return new SignDesign(sign.text(), sign.under(), SignDesign.Size.PLATE, CAPITAL, bare ? ENGRAVED : sign.color(),
                bare ? BRASS : sign.board(), false, sign.bold(), sign.italic(), sign.upper(), 0, sign.shadow(), sign.lit(),
                sign.font(), sign.advance(), sign.style());
    }

    /** The same with letters small enough for a plate this wide. */
    static SignDesign fitted(SignDesign design, double widest) {
        double by = Math.min(1, Math.min((widest - 2 * RIM) / design.width(), (TALLEST - 2 * RIM) / design.height()));
        return by >= 1 ? design : design.withSize(design.size(), design.cap() * by);
    }

    // ------------------------------------------------------------------------------------------------ drawn

    /** The room a plate takes up, standing with the middle of its face's foot here. */
    static AABB box(double x, double y, double z, Direction facing, SignDesign design) {
        double half = design.width() / 2 + RIM, high = design.height() + 2 * RIM, dx = facing.getStepX(), dz = facing.getStepZ();
        return new AABB(x - (dx == 0 ? half : 0), y, z - (dz == 0 ? half : 0), x + (dx == 0 ? half : 0), y + high,
                z + (dz == 0 ? half : 0)).expandTowards(-dx * DEEP, 0, -dz * DEEP);
    }

    /** The saved data of a plate's displays, their ids in them; the body first, then its face and the letters. */
    static List<CompoundTag> data(double x, double y, double z, Direction facing, SignDesign design, double range, String id,
            String... tags) {
        List<CompoundTag> out = new ArrayList<>();
        double wide = design.width() + 2 * RIM, high = design.height() + 2 * RIM;
        CompoundTag body = new CompoundTag();
        body.putString("id", "minecraft:block_display");
        ListTag pos = new ListTag();
        for (double v : new double[] { x, y, z })
            pos.add(DoubleTag.valueOf(v));
        body.put("Pos", pos);
        body.put("Rotation", floats(facing.toYRot(), 0));
        CompoundTag block = new CompoundTag();
        block.putString("id", body(design.style())); // (26.3's key; "Name" on the older versions)
        body.put("block_state", block);
        CompoundTag shape = new CompoundTag();
        shape.put("translation", floats(-wide / 2, 0, -DEEP - FACE));
        shape.put("left_rotation", floats(0, 0, 0, 1));
        shape.put("scale", floats(wide, high, DEEP));
        shape.put("right_rotation", floats(0, 0, 0, 1));
        body.put("transformation", shape);
        body.putFloat("view_range", (float) range);
        body.putFloat("width", (float) (wide + 1));
        body.putFloat("height", (float) (high + 1));
        ListTag named = new ListTag();
        named.add(StringTag.valueOf(TextSigns.TAG));
        named.add(StringTag.valueOf(TextSigns.ID + id));
        named.add(StringTag.valueOf(TextSigns.TAG + ".part.body"));
        for (String tag : tags)
            named.add(StringTag.valueOf(tag));
        body.put("Tags", named);
        out.add(body);

        List<TextSigns.Part> parts = new ArrayList<>();
        for (TextSigns.Part part : design.parts())
            parts.add(part.moved(0, RIM, part.role().equals("board") ? 0 : LETTERS - SignDesign.BEFORE));
        for (CompoundTag text : TextSigns.data(x, y, z, facing, design, parts, range, id, MAIN, false, tags)) {
            text.putString("id", "minecraft:text_display");
            out.add(text);
        }
        return out;
    }

    /** What the plate's body is made of: its style's own block, or dark wood. */
    private static String body(String style) {
        String block = SignStyles.bodyOf(style);
        return block.isEmpty() ? BODY : block;
    }

    private static ListTag floats(double... values) {
        ListTag list = new ListTag();
        for (double v : values)
            list.add(FloatTag.valueOf((float) v));
        return list;
    }

    // ------------------------------------------------------------------------------------------------ found in the world

    /** A plate that stands in the world. */
    record Standing(Display.TextDisplay main, SignDesign design, Direction facing, String id) {
        AABB box() {
            return DeskPlates.box(main.getX(), main.getY(), main.getZ(), facing, design);
        }

        /** Whether it stands on this block. */
        boolean on(BlockPos pos) {
            AABB box = box().deflate(0.02, 0, 0.02);
            return pos.getY() == (int) Math.floor(main.getY() - 0.01) && box.maxX > pos.getX() && box.minX < pos.getX() + 1
                    && box.maxZ > pos.getZ() && box.minZ < pos.getZ() + 1;
        }
    }

    static Standing standing(Display.TextDisplay d) {
        SignDesign design = null;
        String id = null;
        for (String tag : d.entityTags())
            if (tag.startsWith(TextSigns.DESIGN))
                design = SignDesign.decode(tag.substring(TextSigns.DESIGN.length()));
            else if (tag.startsWith(TextSigns.ID))
                id = tag;
        return design == null || id == null ? null : new Standing(d, design, Direction.fromYRot(d.getYRot()), id);
    }
}
