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

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }
}
