package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * A big sign after the end (8.2): {@link SignDesign}'s pieces with some of them gone. Letters are missing and the gap
 * each left is still there; one has slipped, or hangs by a corner; a board has lost a corner or an end, and the letters
 * that stood on it; the whole sign may hang by one end; the colours have gone towards the dirt. Which of these a sign
 * has, and where, is by its own number.
 *
 * <p>A gap keeps its width because the letters left of it and right of it are displays of their own: no run of spaces
 * is as wide as a letter.
 */
final class SignRuins {

    private SignRuins() {
    }

    /**
     * What the colours fade to, and how strongly letters must still stand out from what is behind them: more than a
     * whole sign's, as a wall is known here by its colour on a map, which is lighter than some blocks look.
     */
    private static final int DIRT = 0x6E675B;
    private static final double STILL = 3;

    /** Whether nothing but open air is before the wall, for a part of the sign's plane {right from, to, up from, to}. */
    interface Room {
        boolean clear(double x0, double x1, double y0, double y1);
    }

    /** The sign's colours after years of rain; {@code behind}: what is behind letters without a board. */
    static SignDesign faded(SignDesign design, int[] behind, long h, double how) {
        double far = Math.min(1, how * (0.6 + 0.8 * RoomFiles.unit(RoomFiles.mix(h, 1))));
        int board = design.hasBoard() ? mix(design.board(), DIRT, far * 0.9) : -1;
        int letters = design.color();
        for (double f = far; f > 0.02; f -= 0.1) {
            int c = mix(design.color(), DIRT, f);
            boolean seen = true;
            for (int b : design.hasBoard() ? new int[] { board } : behind)
                seen &= b < 0 || BuildingSigns.contrast(c, b) >= STILL;
            if (seen) {
                letters = c;
                break;
            }
        }
        if (design.hasBoard() && BuildingSigns.contrast(letters, board) < STILL)
            board = design.board();
        return design.withColor(letters).withBoard(board, design.rounded()).withLit(false);
    }

    private static int mix(int a, int b, double f) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8)
            out |= (int) Math.round((a >> s & 255) * (1 - f) + (b >> s & 255) * f) << s;
        return out;
    }

    /** The pieces left of it. */
    static List<TextSigns.Part> parts(SignDesign design, CityWorldSettingsData.SignRuin ruin, long h, Room room) {
        double p = design.pixel(), wide = design.width(), high = design.height();
        List<TextSigns.Part> out = new ArrayList<>();
        double[][] rows = null;
        if (design.hasBoard()) {
            rows = rows((int) Math.round(wide / p), (int) Math.round(high / p), design.rounded(),
                    RoomFiles.unit(RoomFiles.mix(h, 2)) < ruin.boards(), RoomFiles.mix(h, 3));
            for (double[] r : rectangles(rows))
                out.add(TextSigns.Part.board(r[0] * p, r[1] * p, r[2] * p, r[3] * p, design.board(), false));
        }
        boolean hanging = RoomFiles.unit(RoomFiles.mix(h, 4)) < ruin.hanging();
        List<TextSigns.Part> letters = new ArrayList<>();
        for (TextSigns.Part whole : design.parts())
            if (whole.background() == 0)
                letters(letters, whole, design, rows, ruin.letters(), hanging && whole.role().equals("name"), RoomFiles.mix(h, 5), room);
        out.addAll(letters);
        if (letters.isEmpty())
            return design.parts(); // (a name of one letter: it stays)

        // hanging by one end: the far end has dropped, as far as there is open wall to drop past
        if (RoomFiles.unit(RoomFiles.mix(h, 6)) < ruin.askew()) {
            boolean left = RoomFiles.unit(RoomFiles.mix(h, 7)) < 0.5;
            double x = left ? -wide / 2 : wide / 2;
            for (double drop = 0.5 + 0.9 * RoomFiles.unit(RoomFiles.mix(h, 8)); drop >= 0.3; drop -= 0.2) {
                double turn = -Math.toDegrees(Math.asin(Math.min(0.5, drop / wide))) * (left ? 1 : -1);
                if (!room.clear(-wide / 2, wide / 2, -drop, high))
                    continue;
                List<TextSigns.Part> hung = new ArrayList<>();
                for (TextSigns.Part part : out)
                    hung.add(part.turned(turn, x, high));
                return hung;
            }
        }
        return out;
    }

    /** One line of text after another, its missing letters left out: a display for each run between them. */
    private static void letters(List<TextSigns.Part> out, TextSigns.Part whole, SignDesign design, double[][] rows, double gone,
            boolean hanging, long seed, Room room) {
        double p = whole.sx() * TextSigns.PIXEL; // a pixel of these letters
        String[] lines = whole.text().split("\n", -1);
        double foot = whole.ty() + (2 + TextSigns.EXTRA_ROW) * p; // the row the last line stands on
        for (int j = 0; j < lines.length; j++) {
            String line = lines[j];
            int n = line.length();
            double stands = foot + 10 * (lines.length - 1 - j) * p;
            long h = RoomFiles.mix(seed, whole.role().length(), j);
            double[] at = new double[n + 1]; // where each letter begins, from the middle of the line, in blocks
            for (int i = 0; i < n; i++)
                at[i + 1] = at[i] + GlyphWidths.of(line.charAt(i), whole.bold(), design.advance()) * p;
            double half = (at[n] - p) / 2; // (the last letter's own gap is not part of the line)
            boolean[] lost = new boolean[n];
            for (int i = 0; i < n; i++)
                lost[i] = line.charAt(i) != ' ' && (RoomFiles.unit(RoomFiles.mix(h, 10, i)) < gone
                        || rows != null && !on(rows, (at[i] - half) / design.pixel(), (at[i + 1] - half) / design.pixel(),
                                stands / design.pixel(), stands / design.pixel() + GlyphWidths.CAPITAL * p / design.pixel()));
            int loose = -1, side = 1;
            if (hanging && j == lines.length - 1)
                for (int t = 0, i = (int) (RoomFiles.unit(RoomFiles.mix(h, 11)) * n); t < n && loose < 0; t++, i = (i + 1) % n)
                    if (!lost[i] && line.charAt(i) != ' ')
                        loose = i;
            if (loose >= 0) {
                // slipped down and tilted, or, where nothing is left beside it to swing into, hanging by the far corner
                side = RoomFiles.unit(RoomFiles.mix(h, 12)) < 0.5 ? -1 : 1;
                double x0 = at[loose] - half, x1 = at[loose + 1] - half - p, top = stands + GlyphWidths.CAPITAL * p;
                TextSigns.Part letter = TextSigns.Part.text(whole.role(), line.substring(loose, loose + 1), (x0 + x1) / 2, stands,
                        whole.tz(), p, design, whole.bold());
                boolean swings = true;
                for (int i = loose + side, k = 0; k < 2 && i >= 0 && i < n; i += side, k++)
                    swings &= lost[i] || line.charAt(i) == ' ';
                double tilt = swings ? 25 + 40 * RoomFiles.unit(RoomFiles.mix(h, 13)) : 6 + 12 * RoomFiles.unit(RoomFiles.mix(h, 13));
                double drop = swings ? 0 : (2 + 2 * RoomFiles.unit(RoomFiles.mix(h, 14))) * p;
                if (room.clear(x0 - (swings ? 6 * p : 0), x1 + (swings ? 6 * p : 0), stands - 6 * p, top)) {
                    // it swings to the side it is free on: about its other top corner
                    out.add(letter.turned(tilt * side, side > 0 ? x0 : x1, top).moved(0, -drop, 0.004));
                    lost[loose] = true;
                }
            }
            for (int i = 0; i < n;) {
                if (lost[i] || line.charAt(i) == ' ') {
                    i++;
                    continue;
                }
                int e = i;
                while (e < n && !lost[e])
                    e++;
                int last = e;
                while (line.charAt(last - 1) == ' ')
                    last--;
                out.add(TextSigns.Part.text(whole.role(), line.substring(i, last), (at[i] + at[last] - p) / 2 - half, stands,
                        whole.tz(), p, design, whole.bold()));
                i = e;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ a broken board

    /**
     * A board row by row from the foot, each {from, to} in pixels from the middle; an empty row is {0, 0}. Broken: an end
     * of it gone, or one corner, the edge in steps as a board of pixels breaks.
     */
    static double[][] rows(int wide, int high, boolean rounded, boolean broken, long h) {
        double[][] out = new double[high][];
        for (int y = 0; y < high; y++) {
            int in = rounded ? Math.max(0, SignDesign.STEPS - Math.min(y, high - 1 - y)) : 0;
            out[y] = new double[] { -wide / 2.0 + in, wide / 2.0 - in };
        }
        if (!broken)
            return out;
        boolean left = RoomFiles.unit(RoomFiles.mix(h, 1)) < 0.5, top = RoomFiles.unit(RoomFiles.mix(h, 2)) < 0.6,
                end = RoomFiles.unit(RoomFiles.mix(h, 3)) < 0.4;
        // an end: every row is short, some more; a corner: half the rows and more, shorter towards the corner
        double most = wide * (end ? 0.12 + 0.16 * RoomFiles.unit(RoomFiles.mix(h, 4)) : 0.08 + 0.17 * RoomFiles.unit(RoomFiles.mix(h, 4)));
        int reach = end ? high : (int) Math.ceil(high * (0.45 + 0.35 * RoomFiles.unit(RoomFiles.mix(h, 5))));
        for (int i = 0; i < reach; i++) { // from the corner inwards, two rows to a step
            int y = top ? high - 1 - i : i;
            double step = RoomFiles.unit(RoomFiles.mix(h, 6, i / 2));
            double short_ = Math.round(end ? most * (0.55 + 0.45 * step) : most * (1 - (double) (i / 2 * 2) / reach) * (0.75 + 0.25 * step));
            if (left)
                out[y][0] = Math.max(out[y][0], -wide / 2.0 + short_);
            else
                out[y][1] = Math.min(out[y][1], wide / 2.0 - short_);
        }
        return out;
    }

    /** Whether most of a letter still has board behind it. */
    private static boolean on(double[][] rows, double x0, double x1, double y0, double y1) {
        int all = 0, held = 0;
        for (int y = Math.max(0, (int) Math.floor(y0)); y < Math.min(rows.length, Math.ceil(y1)); y++) {
            all++;
            if (Math.min(rows[y][1], x1) - Math.max(rows[y][0], x0) > 0.7 * (x1 - x0))
                held++;
        }
        return held * 10 >= all * 7;
    }

    /** The rows as rectangles {middle, foot, width, height}, each as tall as the board has it, laid over one another. */
    static List<double[]> rectangles(double[][] rows) {
        List<double[]> out = new ArrayList<>();
        for (int y = 0; y < rows.length; y++) {
            grown(out, rows, y, rows[y][0], rows[y][1]);
            if (y > 0) // (two rows, neither within the other: what they share, or the seam between them shows)
                grown(out, rows, y, Math.max(rows[y][0], rows[y - 1][0]), Math.min(rows[y][1], rows[y - 1][1]));
        }
        return out;
    }

    private static void grown(List<double[]> out, double[][] rows, int y, double from, double to) {
        int a = y, b = y;
        while (a > 0 && rows[a - 1][0] <= from && rows[a - 1][1] >= to)
            a--;
        while (b < rows.length - 1 && rows[b + 1][0] <= from && rows[b + 1][1] >= to)
            b++;
        double[] r = { (from + to) / 2, a, to - from, b + 1 - a };
        if (to <= from)
            return;
        for (double[] had : out)
            if (java.util.Arrays.equals(had, r))
                return;
        out.add(r);
    }
}
