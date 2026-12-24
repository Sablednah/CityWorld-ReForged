package me.daddychurchill.CityWorld.client;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * A CityWorld F3 debug-screen entry — the {@code /cityinfo} readout, live under the crosshair, plus a
 * few technical datums. Registered via {@code RegisterDebugEntriesEvent} (see {@link CityWorldClient}).
 *
 * <p>The plan (context / lot / nature) is computed server-side, so this only fills in when the client
 * is the host of a single-player world (via {@link Minecraft#getSingleplayerServer()}); on a remote
 * server it just says so. Everything is wrapped defensively — a debug overlay must never take the game
 * down — and reads only thread-safe, already-planned state (the platmap the player stands in is
 * planned by the time its chunk exists).
 */
public class CityWorldDebugEntry implements DebugScreenEntry {

    @Override
    public void display(DebugScreenDisplayer displayer, @Nullable Level serverLevel, @Nullable LevelChunk clientChunk,
            @Nullable LevelChunk serverChunkArg) {
        try {
            Minecraft mc = Minecraft.getInstance();
            Entity camera = mc.getCameraEntity();
            if (camera == null || mc.level == null)
                return;

            IntegratedServer server = mc.getSingleplayerServer();
            if (server == null)
                return; // remote server: the plan lives there, not here

            ServerLevel level = server.getLevel(mc.level.dimension());
            if (level == null || !(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw))
                return; // not a CityWorld dimension — stay silent

            BlockPos pos = camera.blockPosition();
            CityWorldGenerator context = cw.getContext(level);

            // The lot/context/shop/schematic readout comes from the shared introspection API, so F3 and
            // /cityinfo never disagree; the level datums below still come straight off the generator.
            // Never plan on the render thread: the planned answer, remembered per chunk (F3 is drawn every
            // frame), and a cold chunk is warmed on the planner pool and reads "planning..." until it is.
            LotInfo info;
            long chunkKey = net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunkKey == lastChunkKey && lastInfo != null)
                info = lastInfo;
            else {
                info = CityWorldAPI.lotAtIfPlanned(level, pos).orElse(null);
                if (info == null && chunkKey != warmingKey) {
                    warmingKey = chunkKey;
                    CityWorldAPI.lotAtAsync(level, pos);
                }
                lastChunkKey = chunkKey;
                lastInfo = info;
            }
            if (info == null)
                displayer.addLine("[CityWorld] " + BUILD_STAMP + "  (planning...)");
            if (info != null) {
                displayer.addLine("[CityWorld] " + BUILD_STAMP);
                displayer.addLine(String.format("[CityWorld] %s  %s (%s)  nature %.0f%%",
                        cw.resolvedStyle(), info.lotClass(), info.lotStyle(), info.naturePercent() * 100.0));
                displayer.addLine(String.format("[CityWorld] context %s (%s)",
                        info.contextClass(), info.contextFamily()));
                if (info.interior() != null) // "road", not "street": the street-level datum has that word
                    displayer.addLine((info.isRoad() ? "[CityWorld] road " : "[CityWorld] interior ") + info.interior());
                if (info.shop() != null)
                    displayer.addLine("[CityWorld] shop " + me.daddychurchill.CityWorld.api.CityWorldAPI.shopLine(info));
                if (info.schematicName() != null)
                    displayer.addLine("[CityWorld] schematic " + info.schematicName());
                // the biome theme a building here takes its palettes from (a pack's; none ships). Asked once per
                // chunk, and only of a chunk already planned, so nothing is planned on the render thread.
                if (chunkKey != themeKey) {
                    themeKey = chunkKey;
                    lastTheme = context.paletteThemeAt(pos.getX() >> 4, pos.getZ() >> 4);
                    lastRoad = me.daddychurchill.CityWorld.worldgen.RoadKinds.describe(context, pos.getX() >> 4, pos.getZ() >> 4);
                }
                // the kind of road underfoot and its tier (8.0, worldgen/RoadKinds)
                if (lastRoad != null)
                    displayer.addLine("[CityWorld] road kind " + lastRoad);
                // the world's own look (settings world.look) is read before a biome theme: say which is in charge
                String look = me.daddychurchill.CityWorld.Support.Palettes.lookOf(context);
                if (look != null)
                    displayer.addLine("[CityWorld] look " + look + (lastTheme != null
                            ? "  (biome theme " + lastTheme + " comes after it)" : ""));
                else if (lastTheme != null)
                    displayer.addLine("[CityWorld] palette theme " + lastTheme);
            }
            // the city this column belongs to (vanilla land), or the place's name: cheap reads of what is already
            // judged, asked again whenever the column changes (so "not judged yet" clears as soon as it is)
            long columnKey = ((long) pos.getX() << 32) ^ (pos.getZ() & 0xffffffffL);
            if (columnKey != cityKey || cityLines == null) {
                cityKey = columnKey;
                cityLines = cw.cityLines(pos.getX(), pos.getZ());
            }
            for (String line : cityLines)
                displayer.addLine("[CityWorld] " + line);
            // a world of zones: which one this is (only what is known already: this is the render thread)
            var zone = context.knownKindAt(pos.getX() >> 4, pos.getZ() >> 4);
            if (zone != null)
                displayer.addLine("[CityWorld] zone " + zone.id().replaceFirst("^cityworld:", "")
                        + (zone.look() == null ? "" : "  look " + zone.look()));
            // Two lines, not one: the single combined line ran past the width of the F3 overlay.
            displayer.addLine(String.format("[CityWorld] street %d  sea %d  maxFloors %d",
                    context.streetLevel, context.seaLevel, context.getSettings().maxBuildingFloors));
            displayer.addLine(String.format("[CityWorld] tree %d  evergreen %d  snow %d",
                    context.treeLevel, context.evergreenLevel, context.snowLevel));
        } catch (Throwable t) {
            // Never let the debug overlay crash the client; show that something went wrong instead.
            displayer.addLine("[CityWorld] (info unavailable)");
        }
    }

    /** The build stamp — which bytes are running, answerable from F3 alone, which is what the ship
     *  loop needs after copying a jar into an instance.
     *
     *  <p>This used to be the version plus the jar's <em>modification time</em>, because that was the
     *  only thing that provably changed on every deploy. The commit says the same thing and more: two
     *  builds of the same commit are the same mod, a {@code -dirty} suffix says the jar was built
     *  from uncommitted work, and the jar's timestamp says nothing about either. The mtime is kept
     *  alongside it, since it is still the thing that changes when a file is copied. */
    private static final String BUILD_STAMP = buildStamp();

    // the F3 readout is drawn every frame: remember the last chunk's answer, and which chunk is being warmed
    private long lastChunkKey = Long.MIN_VALUE, warmingKey = Long.MIN_VALUE;
    private LotInfo lastInfo;
    private long themeKey = Long.MIN_VALUE, cityKey = Long.MIN_VALUE;
    private java.util.List<String> cityLines;
    private String lastTheme;
    private String lastRoad;

    private static String buildStamp() {
        String stamp = me.daddychurchill.CityWorld.BuildInfo.describe();
        try {
            var file = net.neoforged.fml.ModList.get().getModFileById("cityworld").getFile().getFilePath();
            if (java.nio.file.Files.isRegularFile(file)) {
                var time = java.nio.file.Files.getLastModifiedTime(file).toInstant()
                        .atZone(java.time.ZoneId.systemDefault());
                return stamp + " jar " + time.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM HH:mm:ss"));
            }
            return stamp + " (dev)";
        } catch (Exception e) {
            return stamp;
        }
    }
}
