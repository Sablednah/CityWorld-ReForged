package me.daddychurchill.CityWorld.Support;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What a world is written in: the words on its signs and the lists its names are put together from, for one
 * language ({@code naming.language}; the files are {@code worldgen.WorldLanguages}'s).
 *
 * <p>Text written into the world is a string in the save, the same for every player, so its language is the
 * world's and not the reader's: a sign is cut to fit, a ruin's sign loses letters, and the API, the maps and the
 * commands hand the same name on. (The screens and the chat follow each player's own game language instead, through
 * the ordinary {@code assets/cityworld/lang} files.)
 *
 * <p>English is the text in the code: {@link #say} is given it and hands it back where the language has no word,
 * so a language file may cover a part and a world with no language draws exactly as it did before there were any.
 */
public final class WorldText {

    /** No language: every word is the code's own. */
    public static final WorldText ENGLISH = new WorldText("", Map.of(), Map.of());

    private final String id;
    private final Map<String, String> words;
    private final Map<String, List<String>> lists;

    public WorldText(String id, Map<String, String> words, Map<String, List<String>> lists) {
        this.id = id;
        this.words = words;
        this.lists = lists;
    }

    /** The language's name as the setting has it ({@code "zh_cn"}); empty for English. */
    public String id() {
        return id;
    }

    public boolean isEnglish() {
        return id.isEmpty();
    }

    /** The language's word for {@code key}, or the English given. */
    public String say(String key, String english) {
        String word = words.get(key);
        return word == null ? english : word;
    }

    /** {@link #say} with {@code {name}} places filled: {@code fill("format.person", "{given} {surname}", "given", g, "surname", s)}. */
    public String fill(String key, String english, String... namesAndValues) {
        String out = say(key, english);
        for (int i = 0; i + 1 < namesAndValues.length; i += 2)
            out = out.replace("{" + namesAndValues[i] + "}", namesAndValues[i + 1] == null ? "" : namesAndValues[i + 1]);
        return out;
    }

    /** Every word the language has of its own, by key. */
    public Map<String, String> words() {
        return words;
    }

    /** Whether the language has this word of its own. */
    public boolean has(String key) {
        return words.containsKey(key);
    }

    /**
     * The language's list of this name, or null where it has none (the caller keeps its own). A list that is there
     * and empty means "none of these": Chinese streets take no "Mount" or "Fort" before the name.
     */
    public List<String> list(String key) {
        return lists.get(key);
    }

    /** The language's list, or the one given where it has none. */
    public List<String> list(String key, List<String> own) {
        List<String> list = lists.get(key);
        return list == null ? own : list;
    }

    /**
     * A word for something named by data (a shop's trade, a building kind's sign): the key is made from the English,
     * so a datapack's own label is translated by adding one line to a language file and none to the datapack.
     * {@code label("trade", "Map seller")} looks up {@code trade.map_seller}.
     */
    public String label(String group, String english) {
        if (isEnglish() || english == null || english.isEmpty())
            return english;
        return say(group + "." + slug(english), english);
    }

    /**
     * A sign's line in this language. Every sign CityWorld writes passes through here, so a fixed line needs no key at
     * the place that draws it: the line is looked up whole by its English ({@code "Welcome to"} is
     * {@code sign.welcome_to}), with a number in it as {@code {n}} ({@code "Platform 3"} is {@code sign.platform_n},
     * say {@code "{n}号站台"}). A name is no key and stays as it is, which is the language's already.
     */
    public String sign(String english) {
        return phrase("sign", english);
    }

    /**
     * The same lookup for another group of fixed words: a landmark's title ({@code landmark.bunker},
     * {@code landmark.vault_n}), an item's name.
     */
    public String phrase(String group, String english) {
        if (isEnglish() || english == null || english.isBlank())
            return english;
        int from = -1, to = -1;
        for (int i = 0; i < english.length() && to < 0; i++) {
            boolean digit = Character.isDigit(english.charAt(i));
            if (digit && from < 0)
                from = i;
            else if (!digit && from >= 0)
                to = i;
        }
        if (from >= 0 && to < 0)
            to = english.length();
        if (from < 0) {
            String key = slug(english);
            return key.isEmpty() ? english : say(group + "." + key, english);
        }
        String key = slug(english.substring(0, from) + " n " + english.substring(to));
        String word = words.get(group + "." + key);
        return word == null ? english : word.replace("{n}", english.substring(from, to));
    }

    /**
     * A whole name from the language's list {@code listKey}, in place of one put together from English words (a
     * mall and its shops, a mine, a hospital): adjective and noun do not join in other languages the way they do in
     * English, so a language lists names whole. The English name is still drawn, and the pick is by ITS hash and
     * not by another draw: the same seed builds the same world in every language. {@code {surname}} and
     * {@code {place}} in an entry are filled from the language's own lists. No list: the English name.
     */
    public String named(String listKey, String english) {
        if (isEnglish() || english == null || english.isEmpty())
            return english;
        List<String> names = lists.get(listKey);
        if (names == null || names.isEmpty())
            return english;
        long h = mix(english.hashCode() * 0x9E3779B97F4A7C15L + listKey.hashCode());
        String name = names.get((int) Math.floorMod(h, (long) names.size()));
        if (name.indexOf('{') >= 0) {
            name = filled(name, "{surname}", "villagerSurnames", h >>> 17);
            name = filled(name, "{place}", "placeNames", h >>> 31);
        }
        return name;
    }

    private String filled(String name, String place, String listKey, long pick) {
        if (!name.contains(place))
            return name;
        List<String> from = lists.get(listKey);
        return name.replace(place, from == null || from.isEmpty() ? "" : from.get((int) Math.floorMod(pick, (long) from.size()))).trim();
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    private static final ThreadLocal<WorldText> WRITING = ThreadLocal.withInitial(() -> ENGLISH);

    /**
     * Says which world this thread is drawing: for the drawing code that is handed a chunk and no generator (the
     * railways' and stations' signs). Set where such drawing is entered; {@link #written} is then that world's text.
     */
    public static void writing(WorldText text) {
        WRITING.set(text == null ? ENGLISH : text);
    }

    /** The text of the world this thread was last said to be drawing; English where it never was. */
    public static WorldText written() {
        return WRITING.get();
    }

    /** {@code "Map seller"} as {@code map_seller}: the part of a key made from an English label. */
    public static String slug(String english) {
        StringBuilder out = new StringBuilder();
        boolean gap = false;
        for (char c : english.trim().toLowerCase(Locale.ROOT).toCharArray()) {
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                if (gap && out.length() > 0)
                    out.append('_');
                out.append(c);
                gap = false;
            } else
                gap = true;
        }
        return out.toString();
    }

    /** Lays a line pattern out as a sign's lines: {@code "|{name}|"} is the second line of three. */
    public static String[] lines(String pattern, int count) {
        String[] parts = pattern.split("\\|", -1);
        String[] out = new String[Math.max(count, parts.length)];
        for (int i = 0; i < out.length; i++)
            out[i] = i < parts.length ? parts[i].trim() : "";
        return out;
    }

    /**
     * How wide a string draws, in half characters of the ordinary font: a Latin letter is two, and a Chinese, Japanese
     * or Korean one three (nine pixels to six, so a sign that holds fifteen letters holds ten of them).
     */
    public static int width(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++)
            width += wide(text.charAt(i)) ? 3 : 2;
        return width;
    }

    private static boolean wide(char c) {
        return c >= 0x2E80 && !(c >= 0xFF61 && c <= 0xFFDC); // CJK and full-width forms, not the half-width ones
    }

    /** The most characters from the start of {@code text} that draw within {@code max} Latin letters' width. */
    public static int fitting(String text, int max) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += wide(text.charAt(i)) ? 3 : 2;
            if (width > max * 2)
                return i;
        }
        return text.length();
    }
}
