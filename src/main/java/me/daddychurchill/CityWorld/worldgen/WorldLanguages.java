package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.WorldText;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;

/**
 * The languages a world can be written in ({@code naming.language}): one file a language,
 * {@code data/<namespace>/cityworld/language/<language>.json}, named as Minecraft names its own ({@code zh_cn}).
 *
 * <pre>
 * {
 *   "name": "简体中文",
 *   "words": { "sign.subway": "地铁", "format.person": "{surname}{given}" },
 *   "lists": { "streetStarts": ["中山", "人民"], "streetPrefixes": [] }
 * }
 * </pre>
 *
 * <p>{@code words} are the fixed words and the patterns ({@link WorldText#say}); {@code lists} the word lists names
 * are put together from, under the names the {@code naming} settings use. A file need not be whole: what it leaves
 * out stays English. Files of the same language in other namespaces are laid over CityWorld's, a word at a time, so
 * an add-on or a datapack adds the words for what it adds (or changes one of ours) without copying the file.
 */
public final class WorldLanguages {

    private WorldLanguages() {
    }

    /**
     * One language file. {@code also} names the other game languages a new world takes this file for
     * ({@code es_es} also serves {@code es_mx}): until one of them has a file of its own, which then wins.
     */
    public record Language(String name, List<String> also, Map<String, String> words, Map<String, List<String>> lists) {
        public static final Codec<Language> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("name", "").forGetter(Language::name),
                Codec.STRING.listOf().optionalFieldOf("also", List.of()).forGetter(Language::also),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("words", Map.of()).forGetter(Language::words),
                Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("lists", Map.of())
                        .forGetter(Language::lists)
        ).apply(i, Language::new));
    }

    public static final ResourceKey<Registry<Language>> LANGUAGES = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "language"));

    /** A language as the worlds read it: every namespace's file of that name, laid together. */
    private record Bound(String name, WorldText text) {
    }

    private static volatile Map<String, Bound> bound = Map.of();

    /**
     * The file that is no language: {@code language/en_us.json} lists every word the code asks for with its English
     * ({@code scripts/gen_world_lang.py} writes it), for translators and for the self-test. A world set to it is
     * written in English, by the code as ever.
     */
    public static final String REFERENCE = "en_us";

    private static volatile Map<String, String> reference = Map.of();

    /** Every word the code asks a language for, with its English. */
    public static Map<String, String> reference() {
        return reference;
    }

    private static volatile Map<String, List<String>> englishLists = Map.of();

    /**
     * An English list that is data and not code, or null: what buildings are named from ({@code buildingNames.<kind>}
     * and the lists beside it, 8.2), read off the reference file itself, so a pack's own {@code language/en_us.json}
     * replaces one. (A language's own is asked for first: {@link WorldText#list}.)
     */
    public static List<String> englishList(String key) {
        return englishLists.get(key);
    }

    /** A language's own words as loaded (for the self-test: a key that is not in {@link #reference} says nothing). */
    public static Map<String, String> wordsOf(String id) {
        Bound found = bound.get(id);
        return found == null ? Map.of() : found.text().words();
    }

    /** Reads the registry off a server (before its levels are made: a new world plans while it picks its spawn). */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Language> registry = access.registryOrThrow(LANGUAGES);
            var files = new ArrayList<>(registry.entrySet());
            // CityWorld's own first, then the rest in a fixed order, each laid over what came before
            files.sort(Comparator.comparing((Map.Entry<ResourceKey<Language>, Language> e) -> !e.getKey().location()
                    .getNamespace().equals(CityWorldMod.MODID)).thenComparing(e -> e.getKey().location().toString()));
            Map<String, String> names = new LinkedHashMap<>();
            Map<String, Map<String, String>> words = new LinkedHashMap<>();
            Map<String, Map<String, List<String>>> lists = new LinkedHashMap<>();
            Map<String, String> english = new LinkedHashMap<>();
            Map<String, List<String>> englishOwn = new LinkedHashMap<>();
            for (var e : files) {
                String id = e.getKey().location().getPath().toLowerCase(Locale.ROOT);
                Language file = e.getValue();
                if (id.equals(REFERENCE)) {
                    english.putAll(file.words()); // the list of every word, not a language: English is the code's
                    file.lists().forEach((key, list) -> englishOwn.put(key, List.copyOf(list)));
                    continue;
                }
                if (!file.name().isBlank())
                    names.putIfAbsent(id, file.name());
                words.computeIfAbsent(id, k -> new LinkedHashMap<>()).putAll(file.words());
                Map<String, List<String>> into = lists.computeIfAbsent(id, k -> new LinkedHashMap<>());
                file.lists().forEach((key, list) -> into.put(key, List.copyOf(list)));
            }
            Map<String, Bound> kept = new LinkedHashMap<>();
            for (String id : words.keySet())
                kept.put(id, new Bound(names.getOrDefault(id, id),
                        new WorldText(id, Map.copyOf(words.get(id)), Map.copyOf(lists.get(id)))));
            bound = Map.copyOf(kept);
            reference = Map.copyOf(english);
            englishLists = Map.copyOf(englishOwn);
            if (!kept.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld languages: {}", String.join(", ", new java.util.TreeSet<>(kept.keySet())));
        } catch (RuntimeException e) {
            bound = Map.of();
            CityWorldMod.LOGGER.warn("CityWorld languages: could not read the registry: {}", e.toString());
        }
    }

    /** The text of a language by its name; English for none, and for one no file is there for (said once). */
    public static WorldText text(String language) {
        if (language == null || language.isBlank())
            return WorldText.ENGLISH;
        String id = language.trim().toLowerCase(Locale.ROOT);
        Bound found = bound.get(id);
        if (found != null)
            return found.text();
        if (!id.equals(REFERENCE) && WARNED.add(id))
            CityWorldMod.LOGGER.warn("CityWorld languages: no cityworld/language/{}.json is loaded: the world is written in English", id);
        return WorldText.ENGLISH;
    }

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Every language there is a file for, by its name as the setting has it, with the name it calls itself. */
    public static Map<String, String> names() {
        Map<String, String> out = new java.util.TreeMap<>();
        bound.forEach((id, b) -> out.put(id, b.name()));
        return out;
    }

    /**
     * The language file a new world takes for a player whose game is in {@code gameLanguage} ({@code "es_mx"}):
     * the file of that name, else one that says it serves it too ({@code also}); null where there is none, and for
     * English. Read off the Create World screen's registries: no server is running yet.
     */
    public static String forGameLanguage(RegistryAccess access, String gameLanguage) {
        if (gameLanguage == null || gameLanguage.isBlank())
            return null;
        String want = gameLanguage.trim().toLowerCase(Locale.ROOT);
        if (want.equals("en_us"))
            return null;
        String served = null;
        try {
            for (var e : access.registryOrThrow(LANGUAGES).entrySet()) {
                String id = e.getKey().location().getPath().toLowerCase(Locale.ROOT);
                if (id.equals(REFERENCE))
                    continue;
                if (id.equals(want))
                    return id;
                if (e.getValue().also().contains(want) && (served == null || id.compareTo(served) < 0))
                    served = id;
            }
        } catch (RuntimeException e) {
            return null;
        }
        return served;
    }

    /** The same off a registry that is no server's (the Create World screen's). */
    public static Map<String, String> names(RegistryAccess access) {
        Map<String, String> out = new java.util.TreeMap<>();
        try {
            for (var e : access.registryOrThrow(LANGUAGES).entrySet()) {
                String id = e.getKey().location().getPath().toLowerCase(Locale.ROOT);
                if (id.equals(REFERENCE))
                    continue;
                String name = e.getValue().name();
                if (!name.isBlank() || !out.containsKey(id))
                    out.put(id, name.isBlank() ? id : name);
            }
        } catch (RuntimeException e) {
            // no such registry there: no languages to offer
        }
        return out;
    }
}
