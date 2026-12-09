package me.daddychurchill.CityWorld.api;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;


import net.minecraft.world.level.biome.BiomeSource;

/**
 * Where the towns are, for a mod that knows (7.5): on vanilla land CityWorld puts at most one city in each
 * {@code cities.spacing} cell, and with a settlement map it puts the cell's biggest real settlement there instead of
 * rolling a spot, sized by how far the settlement spreads, and deals its districts by what the map says lies under
 * each one (towers on a city's centre, houses in its suburbs). CityWorld: Terrarium answers from a map of the real
 * world's towns for Terrarium Expanded's Earth.
 *
 * <p><b>Register a {@link Source} once, at mod construction.</b> When a vanilla-land world first plans, each source
 * is asked in turn for a map of that world's land; the first that answers is used. Answer null for a world you do
 * not know, or whose settings ({@link Land#addons}) have your feature off — an add-on's setting is written into the
 * world when it is made (the Customize screen's add-on rows, {@code CustomizeRows}), so a world made before your mod
 * was installed keeps the cities it had.
 *
 * <p><b>A map must be a pure function of the column</b>, answered on any planning thread at any time, and quick (it
 * is read a few thousand times for each cell): everything CityWorld plans from it is planned again, chunk by chunk,
 * and must come out the same. No downloads on demand: an answer that changed after a failed fetch would move a city
 * under chunks already made.
 */
public final class CitySettlements {

    private CitySettlements() {
    }

    /**
     * How settled a column is, least to most: the classes of the EU's Degree of Urbanisation (GHS-SMOD), which the
     * planner reads as a ladder. {@link #VILLAGE}: a rural cluster; {@link #SUBURB}: suburban or peri-urban;
     * {@link #OUTSKIRTS}: a semi-dense urban cluster; {@link #TOWN}: a dense urban cluster; {@link #CITY}: an urban
     * centre.
     */
    public enum Settlement {
        NONE, VILLAGE, SUBURB, OUTSKIRTS, TOWN, CITY;

        public boolean atLeast(Settlement other) {
            return ordinal() >= other.ordinal();
        }
    }

    /** One world's settlements. */
    public interface SettlementMap {
        /** What is at a column; {@link Settlement#NONE} where there is nothing, or no data. */
        Settlement at(int blockX, int blockZ);

        /**
         * The least settled place that becomes a city of its own: a cell whose biggest place is smaller gets none.
         * The towns around a city become its districts whatever this says.
         */
        default Settlement smallestCity() {
            return Settlement.TOWN;
        }

        /**
         * Blocks between samples that still tell two places apart: the data's own pixel, in blocks. CityWorld samples
         * a cell at this step, but never finer than 4 blocks nor coarser than 32, and never more than 512 samples
         * across a cell and its surrounds (so a fine map on wide spacing is read coarser).
         */
        default int resolution() {
            return 16;
        }

        /**
         * The real place a city centred here is named after (7.5), or null to let CityWorld name it as it always has.
         * {@code radius} is how far the city spreads, in blocks. Every name CityWorld shows for the city takes this —
         * signs, F3, {@code /cityinfo}, the map overlays — so answer the same for the same arguments. Asked once per
         * city, from any thread.
         */
        default String placeName(int centreX, int centreZ, int radius) {
            return null;
        }

        /**
         * The real place one district of a city is named after (7.5), or null to call it by its city's name. A
         * district is a square of the world, {@code minX..maxX} and {@code minZ..maxZ} in blocks (a platmap: 160
         * blocks across); {@code city} is the name {@link #placeName} gave its city, which a district should not
         * repeat. Asked only for a city of two districts across or more, once per district, from any thread; answer
         * the same for the same arguments. A place whose point lies in one square names only that district.
         */
        default String districtName(int minX, int minZ, int maxX, int maxZ, String city) {
            return null;
        }
    }

    /**
     * The world asking: its land's biome source (vanilla's, or the world preset's the land follows — Terrarium's
     * {@code EcoregionBiomeSource}), its seed, its {@code addons} settings ({@code "addons": {"<mod id>": {...}}}
     * in the world's settings; empty when the world has none), and the CityWorld that made it ({@code made_with}: 75
     * for 7.5, 0 for a world from before the stamp). A world made before a map existed has its cities already: answer
     * null for it unless its settings ask, or every city in it moves. {@link #NEW} is the first stamp that may.
     */
    public record Land(BiomeSource biomes, long seed, Map<String, Map<String, String>> addons, int madeWith) {

        /** The first {@code made_with} that had settlement maps: a world from before keeps its own cities. */
        public static final int NEW = 75;

        /** Whether the world was made since settlement maps existed (so a map may move its cities unasked). */
        public boolean isNew() {
            return madeWith >= NEW;
        }

        /** One add-on's settings in this world, empty when it has none. */
        public Map<String, String> addon(String modId) {
            Map<String, String> mine = addons.get(modId);
            return mine == null ? Map.of() : mine;
        }
    }

    /** Offers a settlement map for a world's land, or null. */
    @FunctionalInterface
    public interface Source {
        SettlementMap forLand(Land land);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    /** Adds a source. Call once, at mod construction. */
    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** The first registered source's map for this land, or null (CityWorld's own: the internal caller). */
    public static SettlementMap find(Land land) {
        for (Source source : SOURCES) {
            try {
                SettlementMap map = source.forLand(land);
                if (map != null)
                    return map;
            } catch (RuntimeException e) {
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.error(
                        "CityWorld: a settlement source failed for this world; its cities are rolled as usual", e);
            }
        }
        return null;
    }
}
