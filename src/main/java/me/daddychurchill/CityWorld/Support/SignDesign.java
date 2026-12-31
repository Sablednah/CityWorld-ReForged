package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One big sign, as made (8.2): what it says and how it is lettered, and from that the pieces it is drawn in
 * ({@link TextSigns.Part}, a vanilla text display each). A sign on a building ({@link BuildingSigns}), one a player
 * puts up and one carried as an item ({@link SignTools}) are all this, so a sign taken down is put up again the same.
 *
 * <p>Nothing here asks the game anything: a sign can be laid out, and tried, without one.
 *
 * @param text      the name as it is said, its lines parted by {@code \n}; {@link #upper} and {@link #spacing} dress it
 * @param under     the small line below it, or an empty text
 * @param size      which of the sizes it was made in
 * @param cap       how tall a capital letter is, in blocks
 * @param board     the colour of the board behind it, or -1 for letters straight on the wall
 * @param rounded   the board's corners stepped in, pixel by pixel
 * @param font      a resource pack's font, or an empty text; {@code advance}: the width of its characters (0: as the
 *                  default font's)
 */
public record SignDesign(String text, String under, Size size, double cap, int color, int board, boolean rounded,
        boolean bold, boolean italic, boolean upper, int spacing, boolean shadow, boolean lit, String font, int advance,
        String style) {

    /** The sizes, small to large; a plate is the small one beside a door, fitted into one block of wall. */
    public enum Size {
        PLATE, SMALL, NORMAL, LARGE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Size of(String key, Size otherwise) {
            for (Size s : values())
                if (s.name().equalsIgnoreCase(key))
                    return s;
            return otherwise;
        }

        /** The next one up, and after the largest the smallest. */
        public Size next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public boolean hasBoard() {
        return board >= 0;
    }

    public boolean hasUnder() {
        return !under.isBlank();
    }

    // ------------------------------------------------------------------------------------------------ changed a little

    public SignDesign withText(String text, String under) {
        return new SignDesign(text, under, size, cap, color, board, rounded, bold, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    public SignDesign withSize(Size size, double cap) {
        return new SignDesign(text, under, size, cap, color, board, rounded, bold, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    public SignDesign withColor(int color) {
        return new SignDesign(text, under, size, cap, color, board, rounded, bold, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    public SignDesign withBoard(int board, boolean rounded) {
        return new SignDesign(text, under, size, cap, color, board, rounded, bold, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    public SignDesign withLit(boolean lit) {
        return new SignDesign(text, under, size, cap, color, board, rounded, bold, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    /** The same in thin letters. */
    public SignDesign thin() {
        return new SignDesign(text, under, size, cap, color, board, rounded, false, italic, upper, spacing, shadow, lit, font,
                advance, style);
    }

    // ------------------------------------------------------------------------------------------------ measures, in letter pixels

    /** The small line's size against the name's, and the rows of the name's pixels it and its gap take. */
    static final double UNDER = 0.5;
    static final int UNDER_ROWS = 6;

    /** How much of a board shows past the letters: at each end, above the capitals and below the line they stand on. */
    static final int PAD_ENDS = 4, PAD_TOP = 2, PAD_FOOT = 2;

    /** How many pixels a rounded board's corners are stepped in by. */
    static final int STEPS = 2;

    /** The name as the style writes it: in capitals, its letters {@link #spacing} apart. */
    public String dressed() {
        return dress(text, upper, spacing);
    }

    static String dress(String text, boolean upper, int spaces) {
        String out = upper ? text.toUpperCase(Locale.ROOT) : text;
        if (spaces == 0)
            return out;
        StringBuilder apart = new StringBuilder();
        for (int i = 0; i < out.length(); i++) {
            if (i > 0 && out.charAt(i) != '\n' && out.charAt(i - 1) != '\n')
                apart.append(" ".repeat(spaces));
            apart.append(out.charAt(i));
        }
        return apart.toString();
    }

    /** How far the letters of a line reach, first to last, in pixels: the gap after the last one is not counted. */
    static int reach(String line, boolean bold, int advance) {
        int wide = 0;
        for (int i = 0; i < line.length(); i++)
            wide += GlyphWidths.of(line.charAt(i), bold, advance);
        return Math.max(0, wide - 1);
    }

    private int widest(String said, boolean bold) {
        int most = 0;
        for (String line : said.split("\n", -1))
            most = Math.max(most, reach(line, bold, advance));
        return most;
    }

    /** A pixel of the letters, in blocks. */
    public double pixel() {
        return cap / GlyphWidths.CAPITAL;
    }

    /** The rows a line's letters hang below the line they stand on: one for a letter with a tail. */
    static int tail(String line) {
        for (int i = 0; i < line.length(); i++)
            if ("gjpqy,;Q\u00e7\u00c7()[]{}|".indexOf(line.charAt(i)) >= 0 || line.charAt(i) > 0x17F)
                return 1;
        return 0;
    }

    /** The rows an accent on a capital stands above it. */
    private static int accent(String line) {
        for (int i = 0; i < line.length(); i++)
            if (line.charAt(i) >= 0xC0 && line.charAt(i) <= 0x17F && Character.isUpperCase(line.charAt(i)))
                return 2;
        return 0;
    }

    /** The row the last line of the name stands on, from the foot of the sign. */
    private double base() {
        String said = dressed();
        if (hasUnder())
            return (hasBoard() ? PAD_FOOT : 0) + UNDER_ROWS;
        return hasBoard() ? PAD_FOOT : tail(said.substring(said.lastIndexOf('\n') + 1));
    }

    /** The whole sign's width and height in blocks, its board included. */
    public double width() {
        double wide = widest(dressed(), bold);
        if (hasUnder())
            wide = Math.max(wide, widest(underDressed(), false) * UNDER);
        return (wide + (hasBoard() ? 2 * PAD_ENDS : 0)) * pixel();
    }

    public double height() {
        String said = dressed();
        int lines = TextSigns.lines(said), nl = said.indexOf('\n');
        double top = base() + 10 * (lines - 1) + GlyphWidths.CAPITAL + accent(nl < 0 ? said : said.substring(0, nl));
        return (top + (hasBoard() ? PAD_TOP : 0)) * pixel();
    }

    private String underDressed() {
        return dress(under, upper, 0);
    }

    // ------------------------------------------------------------------------------------------------ the pieces

    /** How far the letters stand before the board, in blocks. */
    static final double BEFORE = 0.03;

    /**
     * The pieces the sign is drawn in, from the back to the front. All of them stand at one point, the middle of the
     * sign's foot, and are moved into place by their own transformation: so they are always loaded, found and taken
     * down together, and are lit alike.
     */
    public List<TextSigns.Part> parts() {
        List<TextSigns.Part> out = new ArrayList<>();
        if (hasBoard())
            for (double[] r : rounded ? round(width(), height(), pixel()) : List.of(whole(width(), height())))
                out.add(TextSigns.Part.board(r[0], r[1], r[2], r[3], board, lit));
        double z = hasBoard() ? BEFORE : 0;
        out.add(TextSigns.Part.text("name", dressed(), 0, base() * pixel(), z, pixel(), this, bold));
        if (hasUnder())
            out.add(TextSigns.Part.text("under", underDressed(), 0,
                    ((hasBoard() ? PAD_FOOT : 0) + tail(underDressed()) * UNDER / 2) * pixel(), z, pixel() * UNDER, this, false));
        return out;
    }

    static double[] whole(double wide, double high) {
        return new double[] { 0, 0, wide, high };
    }

    /**
     * A board with its corners stepped in, as rectangles {middle, foot, width, height} laid over one another: a text
     * display's own ground is one rectangle, so the widest is the lowest and the tallest the narrowest.
     */
    static List<double[]> round(double wide, double high, double step) {
        int steps = STEPS;
        while (steps > 0 && (high <= step * (2 * steps + 1) || wide <= step * (2 * steps + 1)))
            steps--;
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i <= steps; i++)
            out.add(new double[] { 0, step * (steps - i), wide - 2 * step * i, high - 2 * step * (steps - i) });
        return out;
    }

    // ------------------------------------------------------------------------------------------------ as a line of text

    /** All of it as one line of text, for an entity's tag and an item's data: the same on every Minecraft version. */
    public String encode() {
        StringBuilder out = new StringBuilder("1");
        put(out, "text", text);
        put(out, "under", under);
        put(out, "size", size.key());
        put(out, "cap", String.format(Locale.ROOT, "%.4f", cap));
        put(out, "color", Integer.toHexString(color & 0xFFFFFF));
        if (hasBoard())
            put(out, "board", Integer.toHexString(board & 0xFFFFFF));
        String how = (rounded ? "r" : "") + (bold ? "b" : "") + (italic ? "i" : "") + (upper ? "u" : "") + (shadow ? "s" : "")
                + (lit ? "l" : "");
        put(out, "how", how);
        if (spacing > 0)
            put(out, "spacing", Integer.toString(spacing));
        if (!font.isEmpty()) {
            put(out, "font", font);
            put(out, "advance", Integer.toString(advance));
        }
        put(out, "style", style);
        return out.toString();
    }

    private static void put(StringBuilder out, String key, String value) {
        if (value.isEmpty())
            return;
        out.append(';').append(key).append('=');
        for (char c : value.toCharArray())
            if (c == ';' || c == '%' || c < ' ')
                out.append(String.format(Locale.ROOT, "%%%02x", (int) c));
            else
                out.append(c);
    }

    /** The sign an {@link #encode encoded} one was; null for a text that is not one. */
    public static SignDesign decode(String line) {
        if (line == null || !line.startsWith("1;"))
            return null;
        java.util.Map<String, String> is = new java.util.HashMap<>();
        for (String field : line.substring(2).split(";")) {
            int at = field.indexOf('=');
            if (at <= 0)
                continue;
            StringBuilder value = new StringBuilder();
            for (int i = at + 1; i < field.length(); i++) {
                char c = field.charAt(i);
                if (c == '%' && i + 2 < field.length()) {
                    int code = Character.digit(field.charAt(i + 1), 16) * 16 + Character.digit(field.charAt(i + 2), 16);
                    c = code < 0 ? '?' : (char) code;
                    i += 2;
                }
                value.append(c);
            }
            is.put(field.substring(0, at), value.toString());
        }
        try {
            String how = is.getOrDefault("how", "");
            double cap = Double.parseDouble(is.getOrDefault("cap", "0.75"));
            return new SignDesign(is.getOrDefault("text", ""), is.getOrDefault("under", ""),
                    Size.of(is.get("size"), Size.SMALL), cap > 0 && cap < 16 ? cap : 0.75,
                    Integer.parseInt(is.getOrDefault("color", "0"), 16) & 0xFFFFFF,
                    is.containsKey("board") ? Integer.parseInt(is.get("board"), 16) & 0xFFFFFF : -1, how.contains("r"),
                    how.contains("b"), how.contains("i"), how.contains("u"),
                    Math.max(0, Math.min(4, Integer.parseInt(is.getOrDefault("spacing", "0")))), how.contains("s"),
                    how.contains("l"), is.getOrDefault("font", ""),
                    Math.max(0, Math.min(64, Integer.parseInt(is.getOrDefault("advance", "0")))), is.getOrDefault("style", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
