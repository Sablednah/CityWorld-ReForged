package me.daddychurchill.CityWorld.api;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.gson.JsonObject;

/**
 * Changes to the world preset that vanilla land follows (7.5). A world on vanilla land can take its terrain from another
 * mod's world preset (settings {@code world.packPreset}, the Customize screen's "Terrain from"); CityWorld reads that
 * preset's overworld generator and builds on it. An adjuster sees that generator as JSON first, and may change it: a
 * Terrarium add-on sets the Earth's zoom and spawn point from its own Customize rows ({@link CustomizeRows}).
 *
 * <p>The JSON is the generator as {@code ChunkGenerator.CODEC} writes it (for a noise overworld: {@code type},
 * {@code biome_source}, {@code settings}). Change the object in place; CityWorld reads it back through the same codec,
 * and keeps the preset's own generator if that fails. Adjusters run once per world, when its land is first built, in
 * the order they were registered.
 *
 * <p>Register at mod construction.
 */
public final class LandPresets {

    private LandPresets() {
    }

    @FunctionalInterface
    public interface Adjuster {
        /**
         * @param presetId  the world preset the land follows, as the settings name it ({@code "terrarium_expanded:earth"})
         * @param generator its overworld generator, to change in place
         * @param settings  this mod's entry under the world's {@code "addons"} settings; empty when it has none (a world
         *                  made before the mod was installed, or without the Customize screen): leave the preset as it is
         * @return whether anything was changed
         */
        boolean adjust(String presetId, JsonObject generator, Map<String, String> settings);
    }

    /** A registered adjuster and the mod whose settings it is handed. */
    public record Entry(String modId, Adjuster adjuster) {
    }

    private static final List<Entry> ADJUSTERS = new CopyOnWriteArrayList<>();

    public static void register(String modId, Adjuster adjuster) {
        ADJUSTERS.add(new Entry(modId, adjuster));
    }

    /** Every registered adjuster, in the order they were registered. */
    public static List<Entry> adjusters() {
        return List.copyOf(ADJUSTERS);
    }
}
