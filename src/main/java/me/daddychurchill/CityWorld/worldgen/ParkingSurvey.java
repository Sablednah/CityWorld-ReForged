package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot;
import me.daddychurchill.CityWorld.Plats.Urban.ParkingLot;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code -Dcityworld.probe=survey:parking} (8.0): what the car parks, the drives and the highways' decks are paved in
 * by their road kinds, {@code -Dcityworld.probe.cells} platmaps (default 3) each way from
 * {@code -Dcityworld.probe.at=x,z} (blocks). Platmaps and highways are planned; no chunk is generated. One line a
 * car park chunk ({@code SURVEY parking}), a building with a drive ({@code SURVEY drive}) and a highway that
 * touches the area ({@code SURVEY deck}: its runs of one kind along it, and where each begins), then a tally.
 */
public final class ParkingSurvey {

    private ParkingSurvey() {}

    public static void run(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY parking: this dimension is not CityWorld's");
            return;
        }
        CityWorldGenerator ctx = cw.getContext(level);
        int cells = Integer.getInteger("cityworld.probe.cells", 3);
        int w = PlatMap.Width;
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int ox = Math.floorDiv(Integer.parseInt(at[0].trim()), w * 16), oz = Math.floorDiv(Integer.parseInt(at[1].trim()), w * 16);
        CityWorldMod.LOGGER.warn("SURVEY parking: world lays road kinds: {}, kinds {}", ctx.roadKinds, RoadKinds.count());
        Map<String, Integer> tally = new TreeMap<>();
        for (int pz = oz - cells; pz <= oz + cells; pz++)
            for (int px = ox - cells; px <= ox + cells; px++) {
                PlatMap platmap = ctx.getPlatMap(px * w, pz * w);
                String district = Palettes.districtOf(platmap);
                for (int x = 0; x < w; x++)
                    for (int z = 0; z < w; z++) {
                        PlatLot lot = platmap.getLot(x, z);
                        int cx = platmap.originX + x, cz = platmap.originZ + z;
                        if (lot instanceof ParkingLot || lot instanceof MultiStoreyCarParkLot) {
                            RoadLot road = RoadLot.parkingRoad(ctx, platmap, x, z);
                            var surface = RoadLot.parkingFor(ctx, platmap, x, z);
                            String kind = road == null ? "none" : road.roadKindName(ctx);
                            CityWorldMod.LOGGER.warn("SURVEY parking {} chunk {},{} ({}) road {} at {},{} paved {}",
                                    lot.getClass().getSimpleName(), cx, cz, district, kind,
                                    road == null ? "-" : road.getChunkX(), road == null ? "-" : road.getChunkZ(),
                                    surface == null ? "world " + RoadLot.cityPavement(ctx).name() : names(surface));
                            tally.merge(lot.getClass().getSimpleName() + " " + kind + " -> "
                                    + (surface == null ? "world" : names(surface)), 1, Integer::sum);
                        } else if (lot instanceof ClipboardLot clip && !clip.getClip().driveways.isEmpty()) {
                            int[][] off = { { 0, -1 }, { 0, 1 }, { 1, 0 }, { -1, 0 } };
                            String[] side = { "north", "south", "east", "west" };
                            me.daddychurchill.CityWorld.compat.BlockFace[] faces = { me.daddychurchill.CityWorld.compat.BlockFace.NORTH,
                                    me.daddychurchill.CityWorld.compat.BlockFace.SOUTH, me.daddychurchill.CityWorld.compat.BlockFace.EAST,
                                    me.daddychurchill.CityWorld.compat.BlockFace.WEST };
                            int[] yaws = { 180, 0, 270, 90 };
                            var stands = clip.drivewayStands(ctx);
                            for (int s = 0; s < 4; s++) {
                                int nx = x + off[s][0], nz = z + off[s][1];
                                if (!platmap.inBounds(nx, nz) || !(platmap.getLot(nx, nz) instanceof RoadLot road)
                                        || !road.takesDrives(ctx))
                                    continue;
                                boolean[] open = clip.roadOpening(ctx, faces[s]);
                                if (open == null) {
                                    CityWorldMod.LOGGER.warn("SURVEY drive {} chunk {},{} {} road {}: no way out on that side",
                                            clip.getClip().name, cx, cz, side[s], road.roadKindName(ctx));
                                    continue;
                                }
                                // the cells paved: the stands on that side less the build's own edge row
                                int edgeRow = 0, cellsOut = 0;
                                for (boolean o : open)
                                    edgeRow += o ? 1 : 0;
                                for (int[] c : stands)
                                    cellsOut += c[2] == yaws[s] ? 1 : 0;
                                if (cellsOut - edgeRow <= 0) {
                                    CityWorldMod.LOGGER.warn("SURVEY drive {} chunk {},{} {} road {}: the build meets the road ({} at its edge)",
                                            clip.getClip().name, cx, cz, side[s], road.roadKindName(ctx), edgeRow);
                                    continue;
                                }
                                var surface = road.parkingSurface();
                                CityWorldMod.LOGGER.warn("SURVEY drive {} chunk {},{} ({}) {} road {} {} cells paved {}",
                                        clip.getClip().name, cx, cz, district, side[s], road.roadKindName(ctx),
                                        cellsOut - edgeRow,
                                        surface == null ? "world " + RoadLot.cityPavement(ctx).name() : names(surface));
                                tally.merge("drive " + road.roadKindName(ctx) + " -> "
                                        + (surface == null ? "world" : names(surface)), 1, Integer::sum);
                            }
                        }
                    }
            }
        Highways highways = cw.highways();
        if (highways != null) {
            int x0 = (ox - cells) * w * 16, z0 = (oz - cells) * w * 16, x1 = (ox + cells + 1) * w * 16 - 1,
                    z1 = (oz + cells + 1) * w * 16 - 1;
            for (Highways.Link link : highways.linksTouching(x0, z0, x1, z1)) {
                List<String> runs = new ArrayList<>();
                String was = null;
                int from = 0;
                for (int along = 0; along <= link.length(); along += 16) {
                    String now = cw.deckKindName(ctx, link, along);
                    if (now == null)
                        now = "world";
                    if (!now.equals(was)) {
                        if (was != null)
                            runs.add(run(link, from, along, was));
                        was = now;
                        from = along;
                    }
                    tally.merge("deck " + now, 16, Integer::sum);
                }
                runs.add(run(link, from, link.length(), was));
                CityWorldMod.LOGGER.warn("SURVEY deck ({},{})->({},{}) {} blocks: {}", link.a().centreX(), link.a().centreZ(),
                        link.b().centreX(), link.b().centreZ(), link.length(), String.join(" ", runs));
            }
        }
        tally.forEach((k, v) -> CityWorldMod.LOGGER.warn("SURVEY parking: {} x {}", v, k));
    }

    /** A run of the deck: how far along, its kind, and the middle of the road halfway along it (blocks). */
    private static String run(Highways.Link link, int from, int to, String kind) {
        int i = Math.min(link.x().length - 1, (from + to) / 2 / Highways.STEP);
        return from + ".." + to + " " + kind + " @" + (int) Math.floor(link.x()[i]) + "," + (int) Math.floor(link.z()[i]) + ";";
    }

    private static String names(RoadKinds.Surface surface) {
        StringBuilder out = new StringBuilder();
        for (Material m : surface.blocks())
            out.append(out.isEmpty() ? "" : "+").append(m.name());
        return out.toString();
    }
}
