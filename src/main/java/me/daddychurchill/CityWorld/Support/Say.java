package me.daddychurchill.CityWorld.Support;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Text for a player to read in their own game language: the screens, and what a command answers.
 *
 * <p>The English stays in the code, where it is read and changed, and is its own key: {@link #tr} makes the key from
 * the text and sends the English with it as the fallback, so a client with no language file for it (or with no
 * CityWorld at all, on a server that has it) shows English and never a raw key. {@code scripts/gen_lang.py} collects
 * every text into {@code assets/cityworld/lang/en_us.json}, which is the list a translator works from; a text changed
 * here has a new key, and the script says which translations that leaves behind.
 *
 * <p>(What is written into the world, its signs and names, is the world's language and not the reader's:
 * {@link WorldText}.)
 */
public final class Say {

    private Say() {
    }

    /** The text in the reader's language; {@code %s} places are filled from {@code args}, in order. */
    public static MutableComponent tr(String english, Object... args) {
        if (args.length == 0) // no places to fill: a per cent sign is one, and not the start of a place
            return Component.translatableWithFallback(key(english), english.indexOf('%') < 0 ? english : english.replace("%", "%%"));
        return Component.translatableWithFallback(key(english), english, args);
    }

    /**
     * The key of a text: its first words, to be read by, and a hash of all of it, to be unique
     * ({@code cityworld.say.max_building_floors.1c0f3a9e}).
     */
    public static String key(String english) {
        StringBuilder slug = new StringBuilder();
        boolean gap = false;
        for (char c : english.toLowerCase(Locale.ROOT).toCharArray()) {
            if (slug.length() >= 32)
                break;
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                if (gap && slug.length() > 0)
                    slug.append('_');
                slug.append(c);
                gap = false;
            } else
                gap = true;
        }
        return "cityworld.say." + slug + "." + String.format(Locale.ROOT, "%08x", english.hashCode());
    }

    /**
     * The English a text was made from, for the code that knows a row by its label: a translated button reads
     * otherwise in every language. A button's "name: value" answers its name.
     */
    public static String english(Component text) {
        if (text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents made) {
            if (made.getKey().equals("options.generic_value") && made.getArgs().length > 0
                    && made.getArgs()[0] instanceof Component name)
                return english(name);
            if (made.getKey().startsWith("cityworld.say.") && made.getFallback() != null)
                return made.getArgs().length == 0 ? made.getFallback().replace("%%", "%") : made.getFallback();
        }
        String shown = text.getString();
        int colon = shown.indexOf(": ");
        return colon < 0 ? shown : shown.substring(0, colon);
    }
}
