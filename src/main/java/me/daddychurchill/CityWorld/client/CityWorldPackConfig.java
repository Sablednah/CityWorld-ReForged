package me.daddychurchill.CityWorld.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.platform.Platform;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/**
 * Modpack-author settings for the client's create-world screen — {@code config/cityworld-startup.toml}, the same file
 * and keys as the NeoForge lines (a pack moves between loaders with it unchanged).
 *
 * <p>This is deliberately <b>not</b> a world setting: those are per-world and datapack-driven
 * ({@code CityWorldSettingsData}). This one is per-<em>instance</em>, which is exactly what a modpack ships:
 * "every world made in this pack is CityWorld Apocalypse".
 *
 * <p>FABRIC: no config library. The NeoForge lines' file is four keys under {@code [worldCreation]}, so it is read
 * here line by line ({@code key = "string"} or {@code key = true|false}, {@code #} comments), once, when the client
 * starts; a missing file is written with the NeoForge lines' comments and defaults.
 */
public final class CityWorldPackConfig {

    private CityWorldPackConfig() {}

    private static final String FILE = "cityworld-startup.toml";

    private static final String DEFAULTS = """
            #Create-world screen settings for modpacks. Per-instance, client-only; a server uses
            #level-type in server.properties instead.
            [worldCreation]
            \t#World preset every new single-player world is locked to, e.g. "cityworld:apocalypse".
            \t#The World Type button is greyed out and Customize keeps the preset's style, but its other
            \t#settings stay editable. Empty = no lock (vanilla behaviour).
            \tlockedWorldPreset = ""
            \t#Lock the Nether of every new world: "cityworld" = the ruined-city Nether (the overworld's city at
            \t#1:1, burnt), "vanilla" = vanilla's Nether. Customize shows the choice greyed out.
            \t#Empty = the player chooses in Customize (the CityWorld world types default to the ruined city).
            \truinedNether = ""
            \t#Lock the End of every new world: "cityworld" = CityWorld's End (vanilla's End throughout, with
            \t#CityWorld cities on the flat of the outer islands), "vanilla" = vanilla's End.
            \t#Empty = the player chooses in Customize (the CityWorld world types default to the cities).
            \tcityworldEnd = ""
            \t#With lockedWorldPreset set: true removes the Customize button for that preset, so every new world
            \t#gets the preset's own world_settings datapack entry unchanged (a pack that replaces that entry is
            \t#then authoritative). false keeps Customize open with only the style held. Ignored without a lock.
            \tlockCustomize = false
            """;

    private static volatile Map<String, String> values;

    /** Reads the file (writing it first if there is none). Called once by the client entrypoint. */
    public static void load() {
        Map<String, String> read = new HashMap<>();
        Path file = Platform.configDir().resolve(FILE);
        try {
            if (!Files.exists(file))
                Files.writeString(file, DEFAULTS, StandardCharsets.UTF_8);
            String section = "";
            for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#"))
                    continue;
                if (line.startsWith("[") && line.endsWith("]")) {
                    section = line.substring(1, line.length() - 1).strip();
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq < 0 || !section.equals("worldCreation"))
                    continue;
                String key = line.substring(0, eq).strip();
                String value = line.substring(eq + 1).strip();
                int hash = value.startsWith("\"") ? value.indexOf('"', 1) + 1 : value.indexOf('#');
                if (hash > 0 && hash < value.length())
                    value = value.substring(0, hash).strip();
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))
                    value = value.substring(1, value.length() - 1);
                read.put(key, value);
            }
        } catch (Exception e) {
            CityWorldMod.LOGGER.warn("CityWorld: could not read config/{} — no modpack locks applied: {}", FILE, e.toString());
        }
        values = read;
    }

    private static String get(String key) {
        Map<String, String> v = values;
        if (v == null) {
            load();
            v = values;
        }
        return v.getOrDefault(key, "");
    }

    /** The Nether lock: true = ruined city, false = vanilla, empty = the player's choice (or an unrecognised value). */
    public static Optional<Boolean> lockedRuinedNether() {
        String raw = get("ruinedNether");
        return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "cityworld", "ruined" -> Optional.of(true);
            case "vanilla" -> Optional.of(false);
            case "" -> Optional.empty();
            default -> {
                CityWorldMod.LOGGER.warn("CityWorld: ruinedNether \"{}\" is not cityworld/vanilla — no Nether lock applied", raw);
                yield Optional.empty();
            }
        };
    }

    /** The End lock: true = CityWorld's End, false = vanilla, empty = the player's choice. */
    public static Optional<Boolean> lockedCityWorldEnd() {
        String raw = get("cityworldEnd");
        return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "cityworld" -> Optional.of(true);
            case "vanilla" -> Optional.of(false);
            case "" -> Optional.empty();
            default -> {
                CityWorldMod.LOGGER.warn("CityWorld: cityworldEnd \"{}\" is not cityworld/vanilla — no End lock applied", raw);
                yield Optional.empty();
            }
        };
    }

    /** Whether the locked preset's Customize button is removed as well — meaningless without a preset lock. */
    public static boolean lockCustomize() {
        return get("lockCustomize").trim().equalsIgnoreCase("true") && lockedWorldPreset().isPresent();
    }

    /** The preset new worlds are locked to, or empty when no lock is configured (or the id is malformed). */
    public static Optional<ResourceKey<WorldPreset>> lockedWorldPreset() {
        String raw = get("lockedWorldPreset").trim();
        if (raw.isEmpty())
            return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            CityWorldMod.LOGGER.warn("CityWorld: lockedWorldPreset \"{}\" is not a valid id — no world type lock applied", raw);
            return Optional.empty();
        }
        return Optional.of(ResourceKey.create(Registries.WORLD_PRESET, id));
    }
}
