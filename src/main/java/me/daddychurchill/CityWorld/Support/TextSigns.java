package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

import me.daddychurchill.CityWorld.worldgen.ShiftedRegion;
import me.daddychurchill.CityWorld.worldgen.Spawns;

/**
 * Lettering of any size on a wall, for a client with no mod: a vanilla {@code text_display} entity (in the game since
 * 1.19.4), fixed flat against the wall and scaled by its transformation.
 *
 * <p><b>How a text display lies</b> (read from {@code DisplayRenderer.TextDisplayRenderer}, and checked on a client
 * against blocks of known place, on all four sides of a wall): with no rotation its text is read from the south, its
 * lines running east. The entity's own position is the middle of the text's BOTTOM edge, less half a pixel to the
 * reader's left. A pixel is 0.025 of a block at scale one; a line is 10 pixels and a capital letter 7. The background
 * is the text's box grown one pixel to the left and at the top: a blank with a ground, stretched, is a board of any
 * size ({@link Part#board}). The entity's yaw turns it as it turns a mob: 0 faces
 * south, 90 west, 180 north, 270 east. It is lit as the cell the entity is in, so that cell is the open one in front
 * of the wall.
 *
 * <p><b>Two things differ between the lines</b>, both constants here. {@link #EXTRA_ROW}: 1.21.11 and the 26.x lines
 * draw {@code n} lines {@code 10 n - 1} pixels tall; 1.20.1 and 1.21.1 draw them {@code 10 n} tall, the text a pixel
 * higher above the entity and the background a pixel taller. {@link #TEXT_IS_JSON}: how a text is saved.
 *
 * <p><b>Written as saved data</b> ({@link Spawns#placeEntity}, the way a pack's own entities are stood), not as an
 * entity object: the game keeps every setter of a display private and fills one only from its data, and an entity
 * made while a chunk generates holds the real level, which a generation worker must not ask for anything.
 *
 * <p>The client culls a display by a box of its {@code width} and {@code height} about the entity (a square on the
 * ground, so it holds for any facing), and draws it out to 64 blocks times its {@code view_range} times the
 * client's own entity distance; the server sends a display entity out to ten chunks. It does not tick.
 */
public final class TextSigns {

    private TextSigns() {
    }

    /** A pixel of text at scale one, in blocks. */
    public static final double PIXEL = 0.025;

    /** Rows a text's box has beyond {@code 10 lines - 1}: 0 on 1.21.11 and later, 1 on 1.20.1 and 1.21.1. */
    public static final int EXTRA_ROW = 0;

    /** Whether a text is saved as a string of JSON (1.20.1, 1.21.1) or as a tag (from 1.21.5). */
    public static final boolean TEXT_IS_JSON = false;

    /** How far off the wall's face the lettering stands. */
    public static final double OFF_WALL = 0.03;

    /**
     * One text display of a sign: what it shows, and where it is drawn from the point the whole sign stands at (the
     * middle of its foot): {@code tx} to the reader's right, {@code ty} up, {@code tz} towards the reader, stretched by
     * {@code sx} and {@code sy}, turned in the plane of the wall by {@code turn} radians (the reader's right goes up).
     * {@code background} 0 is none; {@code lit} is full brightness by night; {@code role} says which piece it is.
     */
    public record Part(String role, String text, int color, boolean bold, boolean italic, String font, boolean shadow,
            int background, boolean lit, double tx, double ty, double tz, double sx, double sy, double turn) {

        /** Letters: the middle of them at {@code middle}, standing on {@code line}, a pixel {@code pixel} blocks. */
        static Part text(String role, String said, double middle, double line, double z, double pixel, SignDesign design,
                boolean bold) {
            // the box is drawn from one pixel left of the text to its end, so its middle is half a pixel right of where
            // the display stands; capitals stand two pixels above the foot of it
            return new Part(role, said, design.color(), bold, design.italic(), design.font(), design.shadow(), 0, design.lit(),
                    middle - 0.5 * pixel, line - (2 + EXTRA_ROW) * pixel, z, pixel / PIXEL, pixel / PIXEL, 0);
        }

        /** A board: a single blank with a ground, five pixels by ten, stretched to {@code wide} by {@code high} blocks. */
        static Part board(double middle, double foot, double wide, double high, int color, boolean lit) {
            double sx = wide / (5 * PIXEL), sy = high / (boxHeight(1) * PIXEL);
            return new Part("board", " ", 0xFFFFFF, false, false, "", false, 0xFF000000 | color, lit, middle - 0.5 * PIXEL * sx,
                    foot, 0, sx, sy, 0);
        }

        /** The same piece turned about a point of the wall, by an angle in degrees. */
        Part turned(double degrees, double x, double y) {
            double a = Math.toRadians(degrees), cos = Math.cos(a), sin = Math.sin(a);
            return new Part(role, text, color, bold, italic, font, shadow, background, lit,
                    x + (tx - x) * cos - (ty - y) * sin, y + (tx - x) * sin + (ty - y) * cos, tz, sx, sy, turn + a);
        }

        Part moved(double dx, double dy, double dz) {
            return new Part(role, text, color, bold, italic, font, shadow, background, lit, tx + dx, ty + dy, tz + dz, sx, sy, turn);
        }
    }

    /** The way along a sign's lines for someone reading a sign that faces {@code facing}. */
    public static Direction along(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** What every display of a sign is tagged: a command finds or removes them all by it. */
    public static final String TAG = "cityworld.sign";
    /** The tag that says which sign a display is part of, and those of a sign's first display alone. */
    public static final String ID = TAG + ".id.", MAIN = TAG + ".main", DESIGN = TAG + ".design:", WALL = TAG + ".wall.";

    /**
     * Stands a sign on a wall in the chunk being generated. {@code x, y, z} (in the chunk's own cells, as blocks are
     * set): the middle of the sign's foot, on the plane it is drawn in. Answers whether it is there.
     */
    public static boolean place(RealBlocks chunk, double x, double y, double z, Direction facing, SignDesign design,
            List<Part> parts, double range, String id, String... tags) {
        boolean stood = false;
        for (CompoundTag data : data(chunk.getOriginX() + x, y + ShiftedRegion.shiftOf(chunk.getWorld()), // written where it stands
                chunk.getOriginZ() + z, facing, design, parts, range, id, tags))
            stood |= Spawns.placeEntity(chunk, "minecraft:text_display", data, 0, 0, 0, 0, false);
        return stood;
    }

    /** The saved data of a sign's displays, for a sign standing at this point of the world. */
    public static List<CompoundTag> data(double x, double y, double z, Direction facing, SignDesign design, List<Part> parts,
            double range, String id, String... tags) {
        return data(x, y, z, facing, design, parts, range, id, MAIN, true, tags);
    }

    /** The same; {@code main}: what the display is tagged that says all of it, {@code hangs}: and which wall it is on. */
    static List<CompoundTag> data(double x, double y, double z, Direction facing, SignDesign design, List<Part> parts,
            double range, String id, String main, boolean hangs, String... tags) {
        List<CompoundTag> out = new ArrayList<>();
        double wide = design.width(), high = design.height();
        for (Part part : parts) {
            CompoundTag data = new CompoundTag();
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(x));
            pos.add(DoubleTag.valueOf(y));
            pos.add(DoubleTag.valueOf(z));
            data.put("Pos", pos);
            data.put("Rotation", floats(facing.toYRot(), 0));

            CompoundTag transformation = new CompoundTag();
            transformation.put("translation", floats(part.tx, part.ty, part.tz));
            transformation.put("left_rotation", floats(0, 0, Math.sin(part.turn / 2), Math.cos(part.turn / 2)));
            transformation.put("scale", floats(part.sx, part.sy, 1));
            transformation.put("right_rotation", floats(0, 0, 0, 1));
            data.put("transformation", transformation);

            putText(data, part);
            if (TEXT_IS_JSON) // the same games read this without asking whether it is there, and log an error for each sign
                data.putString("alignment", "center");
            data.putInt("line_width", 1 << 20); // the lines are ours: never wrapped by the client
            // letters have a ground nobody sees (no opacity at all): the client draws the letters of a display with a
            // ground after every ground, and those of one without before them
            data.putInt("background", part.background == 0 ? 1 : part.background);
            if (part.shadow)
                data.putBoolean("shadow", true);
            if (part.lit) {
                CompoundTag bright = new CompoundTag();
                bright.putInt("sky", 15);
                bright.putInt("block", 15);
                data.put("brightness", bright);
            }
            data.putFloat("view_range", (float) range);
            // the client culls by a box of this size about the entity: the whole sign's, with room to spare
            data.putFloat("width", (float) (Math.max(wide, high) + 2.0));
            data.putFloat("height", (float) (high + 1.0));

            ListTag named = new ListTag();
            named.add(StringTag.valueOf(TAG));
            named.add(StringTag.valueOf(ID + id));
            named.add(StringTag.valueOf(TAG + ".part." + part.role));
            for (String tag : tags)
                if (tag != null && !tag.isEmpty())
                    named.add(StringTag.valueOf(tag));
            if (out.isEmpty()) {
                named.add(StringTag.valueOf(main));
                named.add(StringTag.valueOf(DESIGN + design.encode()));
                if (hangs)
                    named.add(StringTag.valueOf(WALL + wall(facing, x, y, z, wide, high)));
            }
            data.put("Tags", named);
            out.add(data);
        }
        return out;
    }

    /**
     * The cells of wall behind a sign, from the cell its displays stand in: so many to its low and its high side along
     * the wall (by x or z), so many down and up.
     */
    private static String wall(Direction facing, double x, double y, double z, double wide, double high) {
        double along = facing.getStepX() != 0 ? z : x, e = 0.02; // (an edge just over a cell's border is not in it)
        int at = (int) Math.floor(along), foot = (int) Math.floor(y);
        return ((int) Math.floor(along - wide / 2 + e) - at) + "." + ((int) Math.ceil(along + wide / 2 - e) - 1 - at) + "."
                + ((int) Math.floor(y + e) - foot) + "." + ((int) Math.ceil(y + high - e) - 1 - foot);
    }

    private static ListTag floats(double... values) {
        ListTag list = new ListTag();
        for (double v : values)
            list.add(FloatTag.valueOf((float) v));
        return list;
    }

    private static void putText(CompoundTag data, Part piece) {
        String color = String.format(java.util.Locale.ROOT, "#%06x", piece.color() & 0xFFFFFF);
        boolean font = !piece.font().isEmpty();
        if (TEXT_IS_JSON) {
            data.putString("text", "{\"text\":" + quoted(piece.text()) + ",\"color\":\"" + color + "\""
                    + (piece.bold() ? ",\"bold\":true" : "") + (piece.italic() ? ",\"italic\":true" : "")
                    + (font ? ",\"font\":" + quoted(piece.font()) : "") + "}");
            return;
        }
        CompoundTag text = new CompoundTag();
        text.putString("text", piece.text());
        text.putString("color", color);
        if (piece.bold())
            text.putBoolean("bold", true);
        if (piece.italic())
            text.putBoolean("italic", true);
        if (font)
            text.putString("font", piece.font());
        data.put("text", text);
    }

    private static String quoted(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray())
            if (c == '"' || c == '\\')
                out.append('\\').append(c);
            else if (c < ' ')
                out.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c));
            else
                out.append(c);
        return out.append('"').toString();
    }

    public static int lines(String text) {
        return 1 + (int) text.chars().filter(c -> c == '\n').count();
    }

    /** The height of a piece's box in pixels: ten a line. */
    public static int boxHeight(int lines) {
        return lines * 10 + EXTRA_ROW;
    }
}
