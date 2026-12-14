package me.daddychurchill.CityWorld.platform;

import java.nio.file.Path;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

/**
 * What CityWorld asks of its mod loader, in one place: the Fabric side. (SPIKE: the NeoForge lines would carry a
 * class of the same name answering from ModList, ServerLifecycleHooks and FMLPaths.)
 */
public final class Platform {
    private Platform() {
    }

    private static volatile MinecraftServer server;

    /** Set by the Fabric entrypoint as the server starts, cleared when it has stopped. */
    public static void server(MinecraftServer running) {
        server = running;
    }

    public static MinecraftServer server() {
        return server;
    }

    public static boolean isModLoaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    /** A loaded mod's display name, by its id. */
    public static java.util.Optional<String> modName(String id) {
        return FabricLoader.getInstance().getModContainer(id).map(mod -> mod.getMetadata().getName());
    }

    /** Where a loaded mod's code is: its jar, or a folder in a dev run. */
    public static java.util.Optional<Path> modFile(String id) {
        return FabricLoader.getInstance().getModContainer(id).flatMap(mod -> mod.getOrigin().getPaths().stream().findFirst());
    }

    /**
     * A custom value a mod's {@code fabric.mod.json} gives under {@code "custom"}: the strings of a string or of a
     * list of them, for every loaded mod that gives it, by mod id (the NeoForge lines read {@code [modproperties]}).
     */
    public static java.util.Map<String, java.util.List<String>> modProperty(String key) {
        java.util.Map<String, java.util.List<String>> out = new java.util.LinkedHashMap<>();
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            var meta = mod.getMetadata();
            if (!meta.containsCustomValue(key))
                continue;
            var value = meta.getCustomValue(key);
            java.util.List<String> strings = new java.util.ArrayList<>();
            if (value.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.ARRAY) {
                for (var each : value.getAsArray())
                    if (each.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.STRING)
                        strings.add(each.getAsString());
            } else if (value.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.STRING)
                strings.add(value.getAsString());
            out.put(meta.getId(), strings);
        }
        return out;
    }

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }
}
