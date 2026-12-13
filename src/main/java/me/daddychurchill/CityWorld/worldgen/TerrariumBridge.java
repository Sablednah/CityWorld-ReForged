package me.daddychurchill.CityWorld.worldgen;

import java.lang.reflect.Method;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.BiomeSource;

/**
 * Terrarium Expanded (an Earth for the overworld) on vanilla land: {@code world.packPreset
 * "terrarium_expanded:earth"} builds CityWorld's cities on its terrain, but Terrarium knows a world as its own only
 * by the dimension's generator, which here is CityWorld's. Whatever depends on that test is put right from here, by
 * name and without a compile-time dependency (GitHub issue #9).
 *
 * <p><b>The spawn.</b> On every server start Terrarium moves the overworld's spawn: to its preset's latitude and
 * longitude in a world it knows, and to block 0, 0 in any other — which on its Earth is open sea in the Gulf of
 * Guinea. {@link #spawnOf} answers the point its own preset would have given.
 */
public final class TerrariumBridge {

    private TerrariumBridge() {
    }

    private static final String SOURCE = "com.github.intplex.earth.biome.EcoregionBiomeSource";
    private static final String CONFIG = "com.github.intplex.earth.EarthGenConfig";

    /** Whether a biome source is Terrarium Expanded's Earth. */
    public static boolean isEarth(@Nullable BiomeSource source) {
        return source != null && source.getClass().getName().equals(SOURCE);
    }

    private static final String TERRAIN = "com.github.intplex.earth.terrain.TerrainService";

    /**
     * Terrarium's inland water as the highways' planner reads it (GitHub issue #12): per column, the first y above its
     * lake or river's surface, or {@link Integer#MIN_VALUE} where it has none — or null, not its Earth, or a version of
     * the mod whose names have moved. Its lakes and rivers keep the height of the land they lie in (a river at y 150
     * in the hills), and it pours them in after the carvers, so neither the sea level nor a height query sees them.
     * Read from its {@code TerrainService}, the same per-column answer its own refill pours by.
     */
    public static CitySites.@Nullable Water waterOf(@Nullable BiomeSource source) {
        if (!isEarth(source))
            return null;
        try {
            Class<?> service = Class.forName(TERRAIN, true, source.getClass().getClassLoader());
            var lookup = java.lang.invoke.MethodHandles.publicLookup();
            var kindAt = lookup.findStatic(service, "inlandWaterKindAtXZ", java.lang.invoke.MethodType.methodType(
                    Class.forName(TERRAIN.replace("TerrainService", "WaterBodyKind"), true, service.getClassLoader()),
                    int.class, int.class));
            var surfaceAt = lookup.findStatic(service, "inlandWaterSurfaceYAtXZ",
                    java.lang.invoke.MethodType.methodType(int.class, int.class, int.class));
            var enabled = lookup.findStatic(service, "inlandWaterEnabled", java.lang.invoke.MethodType.methodType(boolean.class));
            return new CitySites.Water() {
                private volatile boolean warned;

                @Override
                public int surface(int blockX, int blockZ) {
                    try {
                        if (!(boolean) enabled.invoke())
                            return Integer.MIN_VALUE;
                        Object kind = kindAt.invoke(blockX, blockZ);
                        if (kind == null || "NONE".equals(((Enum<?>) kind).name()))
                            return Integer.MIN_VALUE;
                        // its surface is the top water block; the planner counts from the first y that is not water
                        return (int) surfaceAt.invoke(blockX, blockZ) + 1;
                    } catch (Throwable e) {
                        if (!warned) {
                            warned = true;
                            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                                    "CityWorld: could not read Terrarium Expanded's inland water ({}); highways treat "
                                            + "its lakes and rivers as land", e.toString());
                        }
                        return Integer.MIN_VALUE;
                    }
                }
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                    "CityWorld: could not find Terrarium Expanded's inland water ({}); highways treat its lakes and "
                            + "rivers as land", e.toString());
            return null;
        }
    }

    /**
     * Terrarium's rivers (its water kind RIVER, in any biome), as the city planner reads rivers, or null: not its
     * Earth, or a version whose names have moved. Its lakes are not rivers: a city is built round a lake's shore as
     * on any coast, and the planner's ground test already counts what is under water.
     */
    public static CitySites.@Nullable Rivers riversOf(@Nullable BiomeSource source) {
        if (!isEarth(source))
            return null;
        try {
            Class<?> service = Class.forName(TERRAIN, true, source.getClass().getClassLoader());
            var lookup = java.lang.invoke.MethodHandles.publicLookup();
            Class<?> kinds = Class.forName(TERRAIN.replace("TerrainService", "WaterBodyKind"), true, service.getClassLoader());
            var kindAt = lookup.findStatic(service, "inlandWaterKindAtXZ",
                    java.lang.invoke.MethodType.methodType(kinds, int.class, int.class));
            var enabled = lookup.findStatic(service, "inlandWaterEnabled", java.lang.invoke.MethodType.methodType(boolean.class));
            return new CitySites.Rivers() {
                private volatile boolean warned;

                @Override
                public boolean river(int blockX, int blockZ) {
                    try {
                        if (!(boolean) enabled.invoke())
                            return false;
                        Object kind = kindAt.invoke(blockX, blockZ);
                        return kind != null && "RIVER".equals(((Enum<?>) kind).name());
                    } catch (Throwable e) {
                        if (!warned) {
                            warned = true;
                            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                                    "CityWorld: could not read Terrarium Expanded's rivers ({}); cities are built over "
                                            + "them", e.toString());
                        }
                        return false;
                    }
                }
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                    "CityWorld: could not find Terrarium Expanded's rivers ({}); cities are built over them", e.toString());
            return null;
        }
    }

    /**
     * The block Terrarium's own preset spawns a player at (its latitude and longitude, at sea level), or null: not
     * its Earth, or a version of the mod whose names have moved.
     */
    public static @Nullable BlockPos spawnOf(@Nullable BiomeSource source) {
        if (!isEarth(source))
            return null;
        try {
            Class<?> type = source.getClass();
            double latitude = (Double) type.getMethod("spawnLatitude").invoke(source);
            double longitude = (Double) type.getMethod("spawnLongitude").invoke(source);
            int zoom = (Integer) type.getMethod("zoom").invoke(source);
            int seaLevel = (Integer) type.getMethod("seaLevel").invoke(source);
            Method geoToBlock = Class.forName(CONFIG, true, type.getClassLoader()).getMethod("geoToBlock", double.class,
                    double.class, int.class);
            Object found = ((Optional<?>) geoToBlock.invoke(null, latitude, longitude, zoom)).orElse(null);
            if (found == null)
                return null;
            int x = (Integer) found.getClass().getMethod("x").invoke(found);
            int z = (Integer) found.getClass().getMethod("z").invoke(found);
            return new BlockPos(x, seaLevel, z);
        } catch (ReflectiveOperationException | RuntimeException e) {
            me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn(
                    "CityWorld: could not read Terrarium Expanded's spawn point ({}); the spawn stays where it is", e.toString());
            return null;
        }
    }
}
