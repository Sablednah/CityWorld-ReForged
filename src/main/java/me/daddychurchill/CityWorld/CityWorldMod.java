package me.daddychurchill.CityWorld;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import me.daddychurchill.CityWorld.worldgen.CityWorldRegistries;

import net.fabricmc.api.ModInitializer;

/** CityWorld's Fabric entrypoint (SPIKE): the same start-up as the NeoForge lines' constructor. */
public class CityWorldMod implements ModInitializer {

    public static final String MODID = "cityworld";

    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        CityWorldRegistries.register();
        CityWorldServerEvents.register();
        // Minecraft Transit Railway's rails for the railways between cities, where that mod is installed (the kit
        // names none of its classes: integration/mtr)
        me.daddychurchill.CityWorld.integration.TrackKits.register(new me.daddychurchill.CityWorld.integration.mtr.MtrTrack());
        // Networking: the two questions a map mod's client UI asks the server (the city-plan toggle, and "what is
        // planned in this chunk?" for map hover text). Optional: a client without CityWorld connects fine.
        me.daddychurchill.CityWorld.network.CityWorldNetwork.register();

        me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.ensureExternalFolder();
        me.daddychurchill.CityWorld.Clipboard.SkinStatues.ensureFolder();
        me.daddychurchill.CityWorld.worldgen.SettingsExample.ensureExampleFolder();

        LOGGER.info("CityWorld {} initialising (Fabric)", BuildInfo.describe());

        // Headless cross-version verification. Dormant unless -Dcityworld.selftest=true; see scripts/selftest.sh.
        if (me.daddychurchill.CityWorld.selftest.CityWorldSelfTest.enabled()) {
            var selfTest = new me.daddychurchill.CityWorld.selftest.CityWorldSelfTest();
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(selfTest::onStarted);
        }
    }
}
