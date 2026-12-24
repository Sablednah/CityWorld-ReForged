package me.daddychurchill.CityWorld.Support;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The headless chunk probe: {@code -Dcityworld.probe=<chunkX>,<chunkZ>} forces that chunk (plus a
 * ring so decoration runs), dumps every non-air block column summary in it, then stops. It does
 * NOT shut the server down — whoever started the run ends it (see the finally block below).
 * Built for the four-times-escaped empty School lobby (seed 2720459862006157221, chunk 5,-7):
 * combined with {@link #tracing()}-gated logging inside the furnishing passes, it answers "what
 * ACTUALLY happened on this floor" instead of feeding another hypothesis.
 */
public final class ChunkProbe {

    private static final String PROPERTY = "cityworld.probe";

    public static boolean enabled() {
        return System.getProperty(PROPERTY) != null;
    }

    /** Furnishing passes log their decisions when this is on. */
    public static boolean tracing() {
        return enabled();
    }

    /**
     * The block watch: {@code -Dcityworld.watch=<x>,<y>,<z>} (world coordinates) logs every write
     * to that cell with the state written and the CityWorld frames that wrote it. Built for the
     * line-of-blocks building (seed -3729467216436926281, block 24 76 -169): a row of wall material
     * across the stair head on every floor, same x/z — "who draws this?" answered by the stack
     * rather than by reading every stairwell routine.
     */
    private static final BlockPos WATCH = parseWatch();

    private static BlockPos parseWatch() {
        String value = System.getProperty("cityworld.watch");
        if (value == null)
            return null;
        String[] p = value.split(",");
        return new BlockPos(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()));
    }

    public static void watch(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (WATCH == null || !WATCH.equals(pos))
            return;
        StringBuilder frames = new StringBuilder();
        int shown = 0;
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            if (!frame.getClassName().startsWith("me.daddychurchill") || frame.getClassName().endsWith("ChunkProbe"))
                continue;
            frames.append("\n      at ").append(frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1))
                    .append('.').append(frame.getMethodName()).append(':').append(frame.getLineNumber());
            if (++shown >= 14)
                break;
        }
        CityWorldMod.LOGGER.warn("WATCH {} <- {}{}", pos.toShortString(), state, frames);
    }

    @SubscribeEvent
    public void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Thread thread = new Thread(() -> run(server), "cityworld-probe");
        thread.setDaemon(true);
        thread.start();
    }

    private static int[] findStructure(MinecraftServer server, ServerLevel level, String id) {
        var registry = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var holder = registry.get(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.STRUCTURE, net.minecraft.resources.Identifier.parse(id)));
        if (holder.isEmpty())
            throw new IllegalArgumentException("unknown structure " + id);
        // -Dcityworld.probe.samples=N: also report the nearest start around N origins on a 1,600-block ring, so a
        // structure's placement against the city is measured over many starts rather than one.
        int samples = Integer.getInteger("cityworld.probe.samples", 0);
        for (int i = 0; i < samples; i++) {
            double angle = 2 * Math.PI * i / samples;
            net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos((int) (1600 * Math.cos(angle)), 0,
                    (int) (1600 * Math.sin(angle)));
            var found = server.submit(() -> level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(holder.get()), origin, 60, false)).join();
            if (found == null) {
                CityWorldMod.LOGGER.warn("PROBE sample {}: none near {}", i, origin.toShortString());
                continue;
            }
            int sx = found.getFirst().getX() >> 4, sz = found.getFirst().getZ() >> 4;
            ChunkAccess sc = server.submit(() -> level.getChunk(sx, sz, ChunkStatus.FULL, true)).join();
            var st = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.bottomOf(sc),
                    holder.get().value(), sc);
            int ladders = 0, air = 0, volume = 0, haloAir = 0, halo = 0;
            java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieceBoxes = new java.util.ArrayList<>();
            if (st != null)
                for (var piece : st.getPieces())
                    pieceBoxes.add(piece.getBoundingBox());
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    for (int y = level.getMinY(); y < level.getMaxY(); y++) {
                        var cell = new net.minecraft.core.BlockPos(sc.getPos().getMinBlockX() + x, y, sc.getPos().getMinBlockZ() + z);
                        var state = sc.getBlockState(cell);
                        if (state.is(net.minecraft.world.level.block.Blocks.LADDER))
                            ladders++;
                        // the cavern: air inside the start's box, below the street
                        if (st != null && st.getBoundingBox().isInside(cell) && y < 64) {
                            volume++;
                            if (state.isAir())
                                air++;
                            // the control: just outside every piece (within 3 blocks of one) — solid netherrack
                            // unless the cavern carve hollowed it
                            boolean inPiece = false, nearPiece = false;
                            for (var b : pieceBoxes) {
                                if (b.isInside(cell)) {
                                    inPiece = true;
                                    break;
                                }
                                if (cell.getX() >= b.minX() - 3 && cell.getX() <= b.maxX() + 3 && cell.getZ() >= b.minZ() - 3
                                        && cell.getZ() <= b.maxZ() + 3 && y >= b.minY() && y <= b.maxY())
                                    nearPiece = true;
                            }
                            if (!inPiece && nearPiece) {
                                halo++;
                                if (state.isAir())
                                    haloAir++;
                            }
                        }
                    }
            // The shaft may land in any chunk under the bastion, so count ladders and soul campfires across the
            // whole footprint (generating each chunk it covers).
            int footLadders = 0, footFires = 0, footChunks = 0;
            if (st != null) {
                var fb = st.getBoundingBox();
                for (int fx = fb.minX() >> 4; fx <= fb.maxX() >> 4; fx++)
                    for (int fz = fb.minZ() >> 4; fz <= fb.maxZ() >> 4; fz++) {
                        int gx = fx, gz = fz;
                        ChunkAccess fc = server.submit(() -> level.getChunk(gx, gz, ChunkStatus.FULL, true)).join();
                        footChunks++;
                        for (int x = 0; x < 16; x++)
                            for (int z = 0; z < 16; z++)
                                for (int y = 30; y < 90; y++) {
                                    var s2 = fc.getBlockState(new net.minecraft.core.BlockPos((gx << 4) + x, y, (gz << 4) + z));
                                    if (s2.is(net.minecraft.world.level.block.Blocks.LADDER))
                                        footLadders++;
                                    else if (s2.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)) {
                                        footFires++;
                                        // does the shaft actually reach daylight? the campfire sits on the collar,
                                        // so its Y should be at this column's real surface, not metres under it
                                        int wx = (gx << 4) + x, wz = (gz << 4) + z;
                                        int surface = level.getHeight(
                                                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz);
                                        CityWorldMod.LOGGER.warn("PROBE shaft: soul campfire at {} {} {} — column surface {} (delta {})",
                                                wx, y, wz, surface, y - surface);
                                    }
                                }
                    }
            }
            String lot = "-";
            int street = -1;
            if (level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
                var context = cw.getContext(level);
                street = context.streetLevel;
                lot = java.util.Optional.ofNullable(context.getPlatMap(sx, sz).getMapLot(sx, sz)).map(l -> l.getClass().getSimpleName()).orElse("-");
            }
            CityWorldMod.LOGGER.warn("PROBE sample {}: chunk {}, {} box y {}..{} street {} lot {} ladders-in-start-chunk {} cavern air {}/{} below street, halo air {}/{}, footprint {} chunks: ladders {} soul campfires {}",
                    i, sx, sz, st == null ? "?" : st.getBoundingBox().minY(), st == null ? "?" : st.getBoundingBox().maxY(),
                    street, lot, ladders, air, volume, haloAir, halo, footChunks, footLadders, footFires);
        }
        var located = server.submit(() -> level.getChunkSource().getGenerator().findNearestMapStructure(level,
                net.minecraft.core.HolderSet.direct(holder.get()), net.minecraft.core.BlockPos.ZERO, 100, false)).join();
        if (located == null)
            return null;
        net.minecraft.core.BlockPos at = located.getFirst();
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        ChunkAccess chunk = server.submit(() -> level.getChunk(cx, cz, ChunkStatus.FULL, true)).join();
        var start = level.structureManager().getStartForStructure(
                net.minecraft.core.SectionPos.bottomOf(chunk), holder.get().value(), chunk);
        CityWorldMod.LOGGER.warn("PROBE: nearest {} at {} (chunk {}, {})", id, at.toShortString(), cx, cz);
        if (start != null && start.isValid()) {
            var box = start.getBoundingBox();
            CityWorldMod.LOGGER.warn("PROBE: {} start box y {}..{}, x {}..{}, z {}..{}, {} pieces", id, box.minY(), box.maxY(),
                    box.minX(), box.maxX(), box.minZ(), box.maxZ(), start.getPieces().size());
            java.util.Map<Integer, Integer> tops = new java.util.TreeMap<>();
            for (var piece : start.getPieces())
                tops.merge(piece.getBoundingBox().maxY(), 1, Integer::sum);
            CityWorldMod.LOGGER.warn("PROBE: {} piece top-Y histogram {}", id, tops);
        } else {
            CityWorldMod.LOGGER.warn("PROBE: no valid start stored in chunk {}, {} (start={})", cx, cz, start);
        }
        if (level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
            var context = cw.getContext(level);
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ());
            CityWorldMod.LOGGER.warn("PROBE: city here — streetLevel {}, seaLevel {}, surface {} at the start's column, lot {}",
                    context.streetLevel, context.seaLevel, ground,
                    java.util.Optional.ofNullable(context.getPlatMap(cx, cz).getMapLot(cx, cz)).map(l -> l.getClass().getSimpleName()).orElse("-"));
        }
        return new int[] { cx, cz };
    }

    private static int[] findLot(ServerLevel level, String lotClass) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
            return null;
        var context = cw.getContext(level);
        int width = PlatMap.Width;
        if (lotClass.startsWith("theme:")) {
            // find:theme:desert — the nearest platmap with 30+ (-Dcityworld.probe.min) building lots standing in that
            // palette theme; answers its centre chunk
            String theme = lotClass.substring(6);
            for (int ring = 0; ring <= 40; ring++)
                for (int px = -ring; px <= ring; px++)
                    for (int pz = -ring; pz <= ring; pz++) {
                        if (Math.max(Math.abs(px), Math.abs(pz)) != ring)
                            continue;
                        PlatMap platmap = context.getPlatMap(px * width, pz * width);
                        int themed = 0, buildings = 0;
                        for (int x = 0; x < width; x++)
                            for (int z = 0; z < width; z++)
                                if (platmap.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.BuildingLot) {
                                    buildings++;
                                    if (theme.equals(context.paletteThemeAt(platmap.originX + x, platmap.originZ + z)))
                                        themed++;
                                }
                        if (themed >= Integer.getInteger("cityworld.probe.min", 30)) {
                            CityWorldMod.LOGGER.warn("PROBE: theme {} — platmap at chunk {}, {} ({}) has {} building lots, {} in the theme",
                                    theme, platmap.originX, platmap.originZ, platmap.context.getClass().getSimpleName(), buildings, themed);
                            return new int[] { platmap.originX + width / 2, platmap.originZ + width / 2 };
                        }
                    }
            return null;
        }
        if (lotClass.startsWith("district:")) {
            // find:district:shopping — the nearest platmap dealt that district; answers its centre chunk
            String district = lotClass.substring(9);
            for (int ring = 0; ring <= 40; ring++)
                for (int px = -ring; px <= ring; px++)
                    for (int pz = -ring; pz <= ring; pz++) {
                        if (Math.max(Math.abs(px), Math.abs(pz)) != ring)
                            continue;
                        PlatMap platmap = context.getPlatMap(px * width, pz * width);
                        if (district.equals(me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap))) {
                            CityWorldMod.LOGGER.warn("PROBE: district {} — platmap at chunk {}, {}", district, platmap.originX,
                                    platmap.originZ);
                            return new int[] { platmap.originX + width / 2, platmap.originZ + width / 2 };
                        }
                    }
            return null;
        }
        int[] skip = { Integer.getInteger("cityworld.probe.skip", 0) };
        // -Dcityworld.probe.rings=N: how many platmaps out to look (an airship is rare: forty or more)
        for (int ring = 0; ring <= Integer.getInteger("cityworld.probe.rings", 20); ring++)
            for (int px = -ring; px <= ring; px++)
                for (int pz = -ring; pz <= ring; pz++) {
                    if (Math.max(Math.abs(px), Math.abs(pz)) != ring)
                        continue;
                    PlatMap platmap = context.getPlatMap(px * width, pz * width);
                    for (int x = 0; x < width; x++)
                        for (int z = 0; z < width; z++) {
                            var lot = platmap.getLot(x, z);
                            if (lotClass.startsWith("ctx:")) { // find:ctx:IndustrialContext — a built lot of that district
                                if (lot != null && platmap.context != null
                                        && platmap.context.getClass().getSimpleName().equals(lotClass.substring(4))
                                        && !(lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot)
                                        && (lotClass.endsWith("NatureContext") || !(lot instanceof me.daddychurchill.CityWorld.Plats.NatureLot)))
                                    return new int[] { platmap.originX + x, platmap.originZ + z };
                                continue;
                            }
                            // find:building:fire_station — a building of a kind from data (worldgen/BuildingCatalog)
                            if (lotClass.startsWith("building:")) {
                                var kindOf = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.entryOf(lot);
                                if (kindOf != null && (kindOf.id().equalsIgnoreCase(lotClass.substring(9))
                                        || kindOf.path().equalsIgnoreCase(lotClass.substring(9)))) {
                                    CityWorldMod.LOGGER.warn("PROBE: building {} at chunk {}, {} ({})", kindOf.id(),
                                            platmap.originX + x, platmap.originZ + z,
                                            me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap));
                                    return new int[] { platmap.originX + x, platmap.originZ + z };
                                }
                                continue;
                            }
                            if (lot != null && (lot.getClass().getSimpleName().equals(lotClass)
                                    || lotClass.startsWith("schematic:") // find:schematic:winchester — a placed schematic by name
                                            && lot instanceof me.daddychurchill.CityWorld.Clipboard.ClipboardLot clip
                                            && clip.getClip().name.equalsIgnoreCase(lotClass.substring(10)))) {
                                // an airship whose other half was built over draws nothing: not one to look at
                                if (lot instanceof me.daddychurchill.CityWorld.Plats.Nature.AirshipLot ship
                                        && ship.partner(platmap, x, z) == null) {
                                    int step = ship.isAnchor() ? 1 : -1;
                                    int ox = ship.isAlongX() ? x + step : x, oz = ship.isAlongX() ? z : z + step;
                                    CityWorldMod.LOGGER.warn("PROBE: airship half at chunk {}, {} ({}, {}) has no other half: there stands {}",
                                            platmap.originX + x, platmap.originZ + z, ship.isAnchor() ? "anchor" : "second",
                                            ship.isAlongX() ? "west-east" : "north-south",
                                            platmap.inBounds(ox, oz) ? String.valueOf(platmap.getLot(ox, oz)).replaceAll("@.*", "") : "the next platmap");
                                    continue;
                                }
                                // -Dcityworld.probe.skip=N: the one after the nearest N
                                if (skip[0]-- > 0)
                                    continue;
                                return new int[] { platmap.originX + x, platmap.originZ + z };
                            }
                        }
                }
        return null;
    }

    /**
     * {@code -Dcityworld.probe=find:biome:biomesoplenty:withered_abyss} — the nearest column the biome source
     * answers with that biome, <b>without generating a single chunk</b>, plus a census of everything it did
     * answer.
     *
     * <p>Why this exists: a radius sweep generates terrain, which in a roofed dimension costs about half a
     * second a chunk, and the server watchdog counts the whole probe as one tick — a blind sweep for a rare
     * biome dies at 60 seconds long before it reaches one (measured 2026-09-16: killed at 144 chunks). Asking
     * the biome source directly is free, and it answers the question that has to come first: <i>is the biome
     * anywhere near?</i> "Feature missing" and "biome never generated" read identically in a block tally, and
     * this project has already mistaken the second for the first twice.
     */
    private static int[] findBiome(MinecraftServer server, ServerLevel level, String id) {
        // Generate one chunk FIRST. CityWorld's Nether/End biome sources classify by delegating to the twin
        // overworld's terrain through a context that is only bound during generation; asked before any chunk
        // exists, they fall back and answer the SAME biome for every column. That is not a hypothetical: this
        // returned "all 63,001 columns are minecraft:nether_wastes" on a world whose caves and surface plainly
        // held six biomes, and the resulting "biome not found" aborted the run (2026-09-16).
        server.submit(() -> level.getChunk(0, 0, ChunkStatus.FULL, true)).join();
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        java.util.Map<String, Integer> census = new java.util.TreeMap<>();
        int limit = Integer.getInteger("cityworld.probe.scan", 3000);
        int[] found = null;
        for (int ring = 0; ring * 16 <= limit; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                        continue;
                    int wx = dx * 16, wz = dz * 16;
                    String here = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(wx),
                            net.minecraft.core.QuartPos.fromBlock(64),
                            net.minecraft.core.QuartPos.fromBlock(wz), sampler).getRegisteredName();
                    census.merge(here, 1, Integer::sum);
                    if (found == null && here.equals(id))
                        found = new int[] { wx >> 4, wz >> 4 };
                }
        CityWorldMod.LOGGER.warn("PROBE biome census within {} blocks ({} columns sampled): {}", limit,
                census.values().stream().mapToInt(Integer::intValue).sum(), census);
        return found;
    }

    /**
     * {@code -Dcityworld.probe=survey:end} (with {@code -Dcityworld.probe.dim=minecraft:the_end}): how high, how
     * flat and how contiguous vanilla's outer End islands are, sampled the way {@link HeightInfo} samples a chunk
     * (centre + four corners). Answers "where could a fixed street level put a city on vanilla's islands" with
     * numbers before any design leans on a guess. Nothing is generated — this only asks the noise.
     */
    private static void surveyEnd(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int span = Integer.getInteger("cityworld.probe.span", 100), x0 = 70, z0 = -span / 2;
        if (generator instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
            surveyEndPlan(cw.getContext(level), span, x0, z0);
            // Could an end city start here at all? Its two gates, asked the way EndCityStructure asks them:
            // the lowest of four columns at y >= 60, in highlands or midlands.
            java.util.Map<String, Integer> biomes = new java.util.TreeMap<>();
            int tall = 0, both = 0, side = Math.min(span, 40);
            for (int i = 0; i < side; i++)
                for (int j = 0; j < side; j++) {
                    int bx = (x0 + i) * 16 + 7, bz = (z0 + j) * 16 + 7, lowest = Integer.MAX_VALUE;
                    for (int[] d : new int[][] { { 0, 0 }, { 5, 0 }, { 0, 5 }, { 5, 5 } })
                        lowest = Math.min(lowest, generator.getFirstOccupiedHeight(bx + d[0], bz + d[1],
                                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, random));
                    String biome = generator.getBiomeSource().getNoiseBiome(bx >> 2, lowest >> 2, bz >> 2,
                            random.sampler()).unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
                    biomes.merge(biome, 1, Integer::sum);
                    if (lowest >= 60) {
                        tall++;
                        if (biome.equals("end_highlands") || biome.equals("end_midlands"))
                            both++;
                    }
                }
            CityWorldMod.LOGGER.warn("SURVEY end cities: of {} chunks, {} stand at y >= 60 and {} of those are highlands/"
                    + "midlands; biomes {}", side * side, tall, both, biomes);
            return;
        }
        int[][] lo = new int[span][span], hi = new int[span][span], solid = new int[span][span];
        // EndTerrain must agree with vanilla exactly — the planner trusts it for chunks that do not exist yet.
        if (generator instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise) {
            var terrain = new me.daddychurchill.CityWorld.worldgen.EndTerrain(random,
                    noise.generatorSettings().value().noiseSettings());
            int checked = 0, wrong = 0, worst = 0;
            long mine = 0, theirs = 0;
            for (int i = 0; i < 24; i++)
                for (int j = 0; j < 24; j++) {
                    long t0 = System.nanoTime();
                    short[] tops = terrain.chunkTops(x0 + i * 3, z0 + j * 3);
                    mine += System.nanoTime() - t0;
                    for (int k = 0; k < 5; k++) {
                        int bx = (x0 + i * 3) * 16 + ox(k), bz = (z0 + j * 3) * 16 + oz(k);
                        t0 = System.nanoTime();
                        int h = generator.getBaseHeight(bx, bz,
                                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, random);
                        theirs += System.nanoTime() - t0;
                        int top = h <= level.getMinY() ? 0 : h - 1, got = tops[(bx & 15) << 4 | (bz & 15)];
                        checked++;
                        if (top != got) {
                            wrong++;
                            worst = Math.max(worst, Math.abs(top - got));
                            if (wrong <= 8)
                                CityWorldMod.LOGGER.warn("SURVEY end: MISMATCH at {},{}: vanilla top {} EndTerrain {}",
                                        bx, bz, top, got);
                        }
                    }
                }
            CityWorldMod.LOGGER.warn("SURVEY end: EndTerrain vs getBaseHeight over {} columns: {} wrong (worst {} blocks); "
                    + "{} us per CHUNK of 256 columns vs {} us per single vanilla column", checked, wrong, worst,
                    mine / 1000 / (24 * 24), theirs / 1000 / Math.max(1, checked));
        }
        long started = System.nanoTime();
        for (int i = 0; i < span; i++)
            for (int j = 0; j < span; j++) {
                lo[i][j] = Integer.MAX_VALUE;
                hi[i][j] = Integer.MIN_VALUE;
                for (int k = 0; k < 5; k++) {
                    int h = generator.getBaseHeight((x0 + i) * 16 + ox(k), (z0 + j) * 16 + oz(k),
                            net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    if (h <= level.getMinY())
                        continue;
                    solid[i][j]++;
                    lo[i][j] = Math.min(lo[i][j], h);
                    hi[i][j] = Math.max(hi[i][j], h);
                }
            }
        double perCall = (System.nanoTime() - started) / 1e3 / (span * span * 5.0);
        int chunks = span * span, any = 0, full = 0;
        java.util.TreeMap<Integer, Integer> tops = new java.util.TreeMap<>(), ranges = new java.util.TreeMap<>();
        for (int i = 0; i < span; i++)
            for (int j = 0; j < span; j++) {
                if (solid[i][j] > 0)
                    any++;
                if (solid[i][j] < 5)
                    continue;
                full++;
                tops.merge((lo[i][j] + hi[i][j]) / 2 / 2 * 2, 1, Integer::sum);
                ranges.merge(Math.min(hi[i][j] - lo[i][j], 20) / 2 * 2, 1, Integer::sum);
            }
        CityWorldMod.LOGGER.warn("SURVEY end: {} chunks from chunk {},{}; {} touch an island, {} are solid at all 5 "
                + "samples; {} us per getBaseHeight", chunks, x0, z0, any, full, String.format("%.1f", perCall));
        CityWorldMod.LOGGER.warn("SURVEY end: mid-height of fully solid chunks (2-block buckets): {}", tops);
        CityWorldMod.LOGGER.warn("SURVEY end: height range within a fully solid chunk (2-block buckets, 20+ capped): {}", ranges);
        for (int tolerance : new int[] { 2, 4, 6, 8, 12 }) {
            StringBuilder line = new StringBuilder();
            for (int street = 50; street <= 76; street += 2) {
                int fit = 0;
                for (int i = 0; i < span; i++)
                    for (int j = 0; j < span; j++)
                        if (solid[i][j] == 5 && lo[i][j] >= street - tolerance && hi[i][j] <= street + tolerance)
                            fit++;
                line.append(street).append('=').append(fit * 100 / Math.max(1, full)).append("% ");
            }
            CityWorldMod.LOGGER.warn("SURVEY end: street level -> share of solid chunks within +/-{}: {}", tolerance, line);
        }
    }

    /**
     * The CityWorld End's plan as a chunk map, one character a chunk, without generating anything: how the city
     * sits on vanilla's islands is a question about shapes, and block tallies cannot answer it. {@code ' '} void,
     * {@code '.'} island edge (some columns void), {@code ':'} wild island, {@code '#'} road, {@code 'B'} structure,
     * {@code 'o'} anything else planned (parks, roundabouts).
     */
    private static void surveyEndPlan(me.daddychurchill.CityWorld.CityWorldGenerator context, int span, int x0, int z0) {
        java.util.Map<String, Integer> lots = new java.util.TreeMap<>();
        java.util.List<String> bridges = new java.util.ArrayList<>(); // somewhere to point a probe at
        int island = 0, built = 0, overhang = 0;
        long started = System.nanoTime();
        for (int j = 0; j < span; j++) {
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < span; i++) {
                int cx = x0 + i, cz = z0 + j, solid = 0;
                for (short top : context.endTerrain.chunkTops(cx, cz))
                    if (top > 0)
                        solid++;
                var lot = context.getPlatMap(cx, cz).getMapLot(cx, cz);
                var style = lot == null ? null : lot.style;
                boolean nature = style == null || style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
                if (solid > 0)
                    island++;
                if (!nature) {
                    built++;
                    overhang += 256 - solid;
                    if (solid < 64 && bridges.size() < 12)
                        bridges.add(cx + "," + cz + (solid == 0 ? " (void)" : " (" + solid + " columns of land)"));
                    lots.merge(lot.getClass().getSimpleName(), 1, Integer::sum);
                }
                row.append(!nature ? (style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD ? '#'
                        : style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.STRUCTURE ? 'B' : 'o')
                        : solid == 0 ? ' ' : solid < 256 ? '.' : ':');
            }
            CityWorldMod.LOGGER.warn("PLAN {}", row);
        }
        CityWorldMod.LOGGER.warn("SURVEY end plan: {}x{} chunks from {},{} in {} ms: {} touch an island, {} are built on "
                + "({}%); built chunks hang {} columns over the void in total", span, span, x0, z0,
                (System.nanoTime() - started) / 1_000_000, island, built, built * 100 / Math.max(1, island), overhang);
        CityWorldMod.LOGGER.warn("SURVEY end plan lots: {}", lots);
        CityWorldMod.LOGGER.warn("SURVEY end plan: built chunks with little or no land under them: {}", bridges);
    }

    /**
     * {@code -Dcityworld.probe=survey:sites} on a vanilla-terrain world: every city cell within
     * {@code -Dcityworld.probe.cells} (default 4) of the origin — the site it holds or why each try was refused —
     * and the PLAN of the accepted city nearest the origin as a chunk map. No chunk is generated.
     * {@code 'B'} building, {@code '#'} road, {@code 'o'} anything else planned, {@code ':'} city ground left to
     * nature, {@code '.'} the blend ring, {@code ' '} untouched vanilla.
     */
    /** The highways out of the cells around the origin ({@code -Dcityworld.probe.cells}, default 2 each way). */
    private static java.util.List<me.daddychurchill.CityWorld.worldgen.Highways.Link> highwayLinks(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)
                || cw.highways() == null)
            throw new IllegalStateException("no highways: a vanilla-terrain CityWorld made with 7.0, highways on");
        int cells = Integer.getInteger("cityworld.probe.cells", 2);
        // -Dcityworld.probe.at=<x>,<z>: the cells around that block instead of the origin (Terrarium's Earth: the
        // origin is open sea)
        int cx = 0, cz = 0;
        String at = System.getProperty("cityworld.probe.at");
        if (at != null) {
            String[] xz = at.split(",");
            cx = Math.floorDiv(Integer.parseInt(xz[0].trim()), cw.citySites().cell());
            cz = Math.floorDiv(Integer.parseInt(xz[1].trim()), cw.citySites().cell());
        }
        return cw.highways().linksOfCells(cx - cells, cz - cells, cx + cells - 1, cz + cells - 1);
    }

    /**
     * {@code -Dcityworld.probe=survey:highways}: every highway out of the cells around the origin, planned and not
     * drawn — each one's ends, length, deck range, steepest 16-block climb, share on bridges and planning time, a
     * {@code /tp} to its middle, and a profile line (deck y against the ground under it every 64 blocks).
     */
    private static void surveyHighways(ServerLevel level) {
        long started = System.nanoTime();
        var links = highwayLinks(level);
        // every chunk a road or its slopes reach must be handed that road by the call the drawing makes
        var hw = ((me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator()).highways();
        int edge = hw.halfWidth() + me.daddychurchill.CityWorld.worldgen.Highways.SIDE + 2;
        int checked = 0, unhanded = 0;
        for (var link : links) {
            java.util.Set<Long> chunks = new java.util.HashSet<>();
            for (int k = 0; k < link.x().length; k++)
                for (int ox = -1; ox <= 1; ox++)
                    for (int oz = -1; oz <= 1; oz++)
                        chunks.add(net.minecraft.world.level.ChunkPos.asLong(Math.floorDiv((int) Math.floor(link.x()[k]) + ox * edge, 16),
                                Math.floorDiv((int) Math.floor(link.z()[k]) + oz * edge, 16)));
            for (long c : chunks) {
                int minX = net.minecraft.world.level.ChunkPos.getX(c) * 16, minZ = net.minecraft.world.level.ChunkPos.getZ(c) * 16;
                checked++;
                if (hw.linksTouching(minX - edge, minZ - edge, minX + 15 + edge, minZ + 15 + edge).stream()
                        .noneMatch(l -> l.a().equals(link.a()) && l.b().equals(link.b()))) {
                    if (unhanded++ < 5)
                        CityWorldMod.LOGGER.warn("SURVEY highway UNHANDED: chunk {},{} is crossed by ({},{})->({},{}) but not handed it",
                                minX >> 4, minZ >> 4, link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ());
                }
            }
        }
        CityWorldMod.LOGGER.warn("SURVEY highways handed: {} chunks checked, {} not handed their road", checked, unhanded);
        // each end must meet one of its city's streets: the chunk behind the gate a road lot, nothing built ahead of it
        var gen = (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator();
        var ctx = gen.getContext(level);
        var sitesHere = gen.citySites();
        int ends = 0, onStreet = 0, builtAhead = 0, told = 0;
        for (var link : links)
            for (int end = 0; end < 2; end++) {
                int n = link.x().length, k0 = end == 0 ? 0 : n - 1, k1 = end == 0 ? Math.min(n - 1, 4) : Math.max(0, n - 5);
                double gx = link.x()[k0], gz = link.z()[k0];
                if (end == 0 ? link.joinA() : link.joinB()) {
                    // (8.0) this end is a junction with a bigger road of the same city, not a gate
                    CityWorldMod.LOGGER.warn("SURVEY highway JOINS: ({},{})->({},{}) end {} at {} {} y{} {}; its gate would have been {} {}",
                            link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end, (int) gx, (int) gz,
                            link.y()[k0], link.kind()[k0], (int) link.gate(end)[0], (int) link.gate(end)[1]);
                    continue;
                }
                double dx = link.x()[k1] - gx, dz = link.z()[k1] - gz, len = Math.max(1e-6, Math.hypot(dx, dz));
                dx /= len;
                dz /= len;
                ends++;
                int bx = Math.floorDiv((int) Math.floor(gx - dx * 8), 16), bz = Math.floorDiv((int) Math.floor(gz - dz * 8), 16);
                var behind = sitesHere.isCityChunk(bx, bz) ? ctx.getPlatMap(bx, bz).getMapLot(bx, bz) : null;
                boolean street = behind != null && (behind.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD
                        || behind.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROUNDABOUT);
                if (street)
                    onStreet++;
                // the street there must know to run on to its edge (the road lot asks highwayExitsAt)
                if (street && ctx.highwayExitsAt(bx, bz) != 0 && told++ < 4)
                    CityWorldMod.LOGGER.warn("SURVEY highway gate on a street: chunk {},{} (exits {}), gate {} {}", bx, bz,
                            ctx.highwayExitsAt(bx, bz), (int) gx, (int) gz);
                boolean built = false;
                for (int step = 8; step < 400; step += 8) {
                    int cx = Math.floorDiv((int) Math.floor(gx + dx * step), 16), cz = Math.floorDiv((int) Math.floor(gz + dz * step), 16);
                    if (!sitesHere.isCityChunk(cx, cz))
                        break;
                    var lot = ctx.getPlatMap(cx, cz).getMapLot(cx, cz);
                    if (lot != null && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE) {
                        built = true;
                        break;
                    }
                }
                if (built)
                    builtAhead++;
                if (!street || built) {
                    CityWorldMod.LOGGER.warn("SURVEY highway gate MISS: ({},{})->({},{}) end {} at {} {}: behind {}, built ahead {}",
                            link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end, (int) gx, (int) gz,
                            behind == null ? "not city" : behind.getClass().getSimpleName(), built);
                    // which sides of that city have a street with only open ground beyond it (lines across, E W S N)
                    var site = end == 0 ? link.a() : link.b();
                    StringBuilder sides = new StringBuilder();
                    int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
                    for (int[] dir : dirs) {
                        int open = 0, lines = 0;
                        int ccx = site.centreX() >> 4, ccz = site.centreZ() >> 4, r = site.radius() / 16 + 2;
                        for (int a2 = -r; a2 <= r; a2++) {
                            int lastRoad = -1; boolean builtBeyond = false, reached = false;
                            for (int step = 0; step < 64; step++) {
                                int cx = ccx + dir[0] * step + (dir[0] == 0 ? a2 : 0), cz = ccz + dir[1] * step + (dir[1] == 0 ? a2 : 0);
                                if (!sitesHere.isCityChunk(cx, cz)) { reached = step > 0; break; }
                                var lot = ctx.getPlatMap(cx, cz).getMapLot(cx, cz);
                                var st = lot == null ? null : lot.style;
                                if (st == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD
                                        || st == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROUNDABOUT) { lastRoad = step; builtBeyond = false; }
                                else if (st != null && st != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE) builtBeyond = true;
                            }
                            if (!reached) continue;
                            lines++;
                            if (lastRoad >= 0 && !builtBeyond) open++;
                        }
                        sides.append(open).append('/').append(lines).append(' ');
                    }
                    CityWorldMod.LOGGER.warn("SURVEY highway gate MISS city ({},{}) r{}: open lines E W S N: {}", site.centreX(),
                            site.centreZ(), site.radius(), sides);
                }
            }
        CityWorldMod.LOGGER.warn("SURVEY highway gates: {} ends, {} meet a street, {} have something built ahead, {} streets told to run on",
                ends, onStreet, builtAhead, told);
        // the owner's two looks: a road must not run over a city's built lots, and must leave its gate straight, without
        // swinging one way and back (lateral offset from the gate's axis over the first 160 blocks: travel minus net)
        int overBuilt = 0, wiggles = 0, crooked = 0;
        for (var link : links) {
            int n = link.x().length;
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (int k = 0; k < n; k++) {
                int cx = Math.floorDiv((int) Math.floor(link.x()[k]), 16), cz = Math.floorDiv((int) Math.floor(link.z()[k]), 16);
                if (!seen.add(net.minecraft.world.level.ChunkPos.asLong(cx, cz)) || !sitesHere.isCityChunk(cx, cz))
                    continue;
                var lot = ctx.getPlatMap(cx, cz).getMapLot(cx, cz);
                if (lot != null && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE
                        && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD
                        && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROUNDABOUT) {
                    if (overBuilt++ < 8)
                        CityWorldMod.LOGGER.warn("SURVEY highway OVER BUILT: ({},{})->({},{}) chunk {},{} {} at sample {} of {} ({} {})",
                                link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(), cx, cz,
                                lot.getClass().getSimpleName(), k, n, (int) link.x()[k], (int) link.z()[k]);
                }
            }
            for (int end = 0; end < 2; end++) {
                if (end == 0 ? link.joinA() : link.joinB())
                    continue; // a junction, not a gate: it turns in to the road it joins
                int k0 = end == 0 ? 0 : n - 1, dir = end == 0 ? 1 : -1;
                double gx = link.x()[k0], gz = link.z()[k0];
                double ax = link.x()[k0 + dir * Math.min(n - 1, 2)] - gx, az = link.z()[k0 + dir * Math.min(n - 1, 2)] - gz;
                boolean alongX = Math.abs(ax) >= Math.abs(az);
                double travel = 0, prev = 0, firstRun = 0;
                int steps = 0;
                for (int k = k0; k >= 0 && k < n && steps * me.daddychurchill.CityWorld.worldgen.Highways.STEP <= 160; k += dir, steps++) {
                    double lat = alongX ? link.z()[k] - gz : link.x()[k] - gx;
                    if (steps > 0)
                        travel += Math.abs(lat - prev);
                    prev = lat;
                    if (steps * me.daddychurchill.CityWorld.worldgen.Highways.STEP <= 40)
                        firstRun = Math.max(firstRun, Math.abs(lat));
                }
                if (travel - Math.abs(prev) > 2) {
                    if (wiggles++ < 8)
                        CityWorldMod.LOGGER.warn("SURVEY highway WIGGLE: ({},{})->({},{}) end {} at {} {}: {} blocks sideways for a net {}",
                                link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(), end, (int) gx, (int) gz,
                                Math.round(travel), Math.round(Math.abs(prev)));
                }
                if (firstRun > 0.5)
                    crooked++;
            }
        }
        CityWorldMod.LOGGER.warn("SURVEY highway shape: {} chunks over built lots, {} ends wiggle, {} ends off their street line in the first 40 blocks",
                overBuilt, wiggles, crooked);
        int i = 0;
        for (var link : links) {
            int n = link.x().length, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, bridge = 0, tunnel = 0, tube = 0, steepest = 0;
            int tubeAt = -1;
            for (int k = 0; k < n; k++) {
                lo = Math.min(lo, link.y()[k]);
                hi = Math.max(hi, link.y()[k]);
                if (link.kind()[k] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.BRIDGE)
                    bridge++;
                if (link.kind()[k] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.TUNNEL)
                    tunnel++;
                if (link.kind()[k] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.TUBE) {
                    tube++;
                    if (tubeAt < 0 || Math.abs(k - n / 2) < Math.abs(tubeAt - n / 2))
                        tubeAt = k;
                }
                if (k >= 8)
                    steepest = Math.max(steepest, Math.abs(link.y()[k] - link.y()[k - 8]));
            }
            if (i == Integer.getInteger("cityworld.probe.highway", -1)) {
                var heights = ((me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator())
                        .citySites().heights();
                StringBuilder dump = new StringBuilder();
                for (int k = 0; k < Math.min(n, 80); k += 2)
                {
                    int wx = (int) Math.floor(link.x()[k]), wz = (int) Math.floor(link.z()[k]);
                    int world = k <= 40 ? level.getServer().submit(() -> level.getChunk(wx >> 4, wz >> 4)
                            .getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, wx & 15, wz & 15)).join() : -1;
                    var site = ((me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator())
                            .citySites().influencing(wx >> 4, wz >> 4);
                    dump.append(String.format("%d:(%d,%d) g%d w%d %s d%.1f %s; ", k, wx, wz, heights.top(wx, wz), world,
                            site == null ? "-" : "site" + site.level(), link.h()[k], link.kind()[k].name().charAt(0)));
                }
                CityWorldMod.LOGGER.warn("SURVEY highway {} samples: {}", i, dump);
            }
            int mid = n / 2;
            int[] err = level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator g
                    ? g.highways().roughError(link, 24) : new int[] { -1, -1 };
            CityWorldMod.LOGGER.warn("SURVEY highway {}: rough ground off by {} on average, {} at worst (24 points)", i, err[0], err[1]);
            StringBuilder profile = new StringBuilder();
            for (int k = 0; k < n; k += 32)
                profile.append(link.y()[k]).append(switch (link.kind()[k]) {
                    case BRIDGE -> "b ";
                    case TUNNEL -> "t ";
                    case TUBE -> "u ";
                    default -> " ";
                });
            CityWorldMod.LOGGER.warn("SURVEY highway {}: ({},{}) y{} -> ({},{}) y{}; {} blocks; deck y{}..{}; steepest {} in 16; "
                    + "bridge {}%; tunnel {}%; planned in {} ms; middle /tp {} {} {}; profile {}", i++, link.a().centreX(), link.a().centreZ(),
                    link.a().level(), link.b().centreX(), link.b().centreZ(), link.b().level(), link.length(), lo, hi, steepest,
                    bridge * 100 / n, tunnel * 100 / n, link.planMs(), (int) link.x()[mid], link.y()[mid] + 2, (int) link.z()[mid], profile);
            var lakes = hw.waterForSurvey();
            if (lakes != null) {
                // every crossing of a terrain mod's lake or river: its water's height against the deck over it
                StringBuilder crossings = new StringBuilder();
                int shown = 0;
                for (int k = 0; k < n && shown < 6; k++) {
                    int wx = (int) Math.floor(link.x()[k]), wz = (int) Math.floor(link.z()[k]);
                    int lake = lakes.surface(wx, wz);
                    if (lake == Integer.MIN_VALUE)
                        continue;
                    crossings.append(String.format("(%d,%d) water<%d deck%d %s; ", wx, wz, lake, link.y()[k], link.kind()[k]));
                    shown++;
                    while (k + 1 < n && lakes.surface((int) Math.floor(link.x()[k + 1]), (int) Math.floor(link.z()[k + 1])) != Integer.MIN_VALUE)
                        k++;
                }
                if (shown > 0)
                    CityWorldMod.LOGGER.warn("SURVEY highway {}: over a lake or river: {}", i - 1, crossings);
            }
            if (tube > 0)
                CityWorldMod.LOGGER.warn("SURVEY highway {}: under water {} blocks; /tp {} {} {}", i - 1,
                        tube * me.daddychurchill.CityWorld.worldgen.Highways.STEP, (int) link.x()[tubeAt], link.y()[tubeAt] + 2,
                        (int) link.z()[tubeAt]);
        }
        CityWorldMod.LOGGER.warn("SURVEY costs so far: {}", hw.sitesForSurvey().costs());
        // how smooth the decks are and how tidy the network: reversals of climb (a rise of two blocks or more after a
        // fall of two or more, or the other way) a kilometre, the share on bridges and in tunnels, and the links that
        // cross one another (compared on their centrelines, away from the cities they share)
        long blocks = 0, reversals = 0, bridged = 0, bored = 0, loneJogs = 0, steady = 0;
        for (me.daddychurchill.CityWorld.worldgen.Highways.Link link : links) {
            int n = link.x().length;
            blocks += link.length();
            // lone jogs: a step of one block sideways with no other within 16 blocks of the line either side of it
            // (a road a few degrees off the compass); and how much of the line has no step sideways within 32
            int before = -1000, pending = -1;
            for (int j = 8; j < n - 8; j++) {
                boolean alongX = Math.abs(link.x()[j + 8] - link.x()[j - 8]) >= Math.abs(link.z()[j + 8] - link.z()[j - 8]);
                double[] across = alongX ? link.z() : link.x();
                // (by the block the deck's edge column is in: a line a rounding error either side of a block's edge
                // steps a block at every sample, and so did the kerb drawn from it)
                if (Math.floor(across[j]) == Math.floor(across[j - 1])) {
                    if (j - before > 16)
                        steady++;
                    continue;
                }
                if (pending >= 0 && j - pending > 8)
                    loneJogs++;
                pending = j - before > 8 ? j : -1;
                before = j;
            }
            if (pending >= 0)
                loneJogs++;
            int turn = link.y()[0], way = 0;
            for (int j = 1; j < n; j++) {
                int y = link.y()[j];
                if (way >= 0 && y <= turn - 2) {
                    if (way > 0)
                        reversals++;
                    way = -1;
                    turn = y;
                } else if (way <= 0 && y >= turn + 2) {
                    if (way < 0)
                        reversals++;
                    way = 1;
                    turn = y;
                } else if (way > 0 ? y > turn : way < 0 && y < turn)
                    turn = y;
                if (link.kind()[j] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.BRIDGE)
                    bridged++;
                else if (link.kind()[j] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.TUNNEL)
                    bored++;
            }
        }
        int crossed = 0;
        for (int p = 0; p < links.size(); p++)
            for (int q = p + 1; q < links.size(); q++) {
                var one = links.get(p);
                var two = links.get(q);
                if (!one.touches(two.minX(), two.minZ(), two.maxX(), two.maxZ()))
                    continue;
                boolean meet = false;
                for (int j = 40; j < one.x().length - 40 && !meet; j += 4)
                    for (int k = 40; k < two.x().length - 40 && !meet; k += 4)
                        meet = Math.abs(one.x()[j] - two.x()[k]) < 6 && Math.abs(one.z()[j] - two.z()[k]) < 6;
                if (meet) {
                    crossed++;
                    CityWorldMod.LOGGER.warn("SURVEY highway CROSSING: ({},{})->({},{}) and ({},{})->({},{})", one.a().centreX(),
                            one.a().centreZ(), one.b().centreX(), one.b().centreZ(), two.a().centreX(), two.a().centreZ(),
                            two.b().centreX(), two.b().centreZ());
                }
            }
        // how wide each road is (7.10: by the smaller of its two cities) and how big the cities are
        java.util.Map<String, Integer> widths = new java.util.TreeMap<>();
        java.util.Map<Integer, Integer> sizes = new java.util.TreeMap<>();
        java.util.Set<java.util.List<Integer>> counted = new java.util.HashSet<>();
        for (me.daddychurchill.CityWorld.worldgen.Highways.Link link : links) {
            widths.merge((2 * link.half() + 1) + " wide (cities " + Math.min(link.a().districts(), link.b().districts()) + "+)", 1,
                    Integer::sum);
            if (link.half() > link.base()) {
                int mid = link.x().length / 2;
                CityWorldMod.LOGGER.warn("SURVEY highway WIDE: ({},{})->({},{}) {} wide, {} blocks; middle /tp {} {} {}; a quarter along {} {}",
                        link.a().centreX(), link.a().centreZ(), link.b().centreX(), link.b().centreZ(), 2 * link.half() + 1,
                        link.length(), (int) link.x()[mid], link.y()[mid] + 2, (int) link.z()[mid], (int) link.x()[mid / 2],
                        (int) link.z()[mid / 2]);
            }
            for (var site : java.util.List.of(link.a(), link.b()))
                if (counted.add(java.util.List.of(site.centreX(), site.centreZ())))
                    sizes.merge(site.districts(), 1, Integer::sum);
        }
        CityWorldMod.LOGGER.warn("SURVEY highways widths: {}; cities by districts across: {}", widths, sizes);
        // triangles of links: three cities each linked to the other two (the longest side is the one a map would leave out)
        int triangles = 0;
        long spare = 0;
        java.util.Map<java.util.List<Integer>, java.util.Map<java.util.List<Integer>, Integer>> graph = new java.util.HashMap<>();
        for (me.daddychurchill.CityWorld.worldgen.Highways.Link link : links) {
            var ka = java.util.List.of(link.a().centreX(), link.a().centreZ());
            var kb = java.util.List.of(link.b().centreX(), link.b().centreZ());
            graph.computeIfAbsent(ka, k -> new java.util.HashMap<>()).put(kb, link.length());
            graph.computeIfAbsent(kb, k -> new java.util.HashMap<>()).put(ka, link.length());
        }
        for (var one : graph.entrySet())
            for (var two : one.getValue().entrySet())
                for (var three : one.getValue().entrySet()) {
                    Integer third = graph.get(two.getKey()).get(three.getKey());
                    if (third == null || two.getKey().toString().compareTo(three.getKey().toString()) >= 0
                            || one.getKey().toString().compareTo(two.getKey().toString()) >= 0)
                        continue;
                    triangles++;
                    spare += Math.max(third, Math.max(two.getValue(), three.getValue()));
                    CityWorldMod.LOGGER.warn("SURVEY highway TRIANGLE: {} {} {} sides {} {} {}", one.getKey(), two.getKey(),
                            three.getKey(), two.getValue(), three.getValue(), third);
                }
        CityWorldMod.LOGGER.warn("SURVEY highways triangles: {} among {} links; their longest sides {} blocks", triangles,
                links.size(), spare);
        CityWorldMod.LOGGER.warn("SURVEY highways lines: {} lone one-block jogs a km; {}% of the line more than 32 blocks from its last step sideways",
                String.format("%.1f", blocks == 0 ? 0 : loneJogs * 1000.0 / blocks),
                blocks == 0 ? 0 : steady * me.daddychurchill.CityWorld.worldgen.Highways.STEP * 100 / blocks);
        CityWorldMod.LOGGER.warn("SURVEY highways network: {} km; {} reversals a km; bridge {}%; tunnel {}%; {} pairs of links cross",
                String.format("%.1f", blocks / 1000.0), String.format("%.1f", blocks == 0 ? 0 : reversals * 1000.0 / blocks),
                blocks == 0 ? 0 : bridged * 200 / blocks, blocks == 0 ? 0 : bored * 200 / blocks, crossed);
        CityWorldMod.LOGGER.warn("SURVEY highways: {} links in {} ms; rough ground bias {}", links.size(), (System.nanoTime() - started) / 1_000_000,
                ((me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator()).highways().biasForSurvey());
    }

    /**
     * {@code -Dcityworld.probe=survey:zones}: the world's zones ({@code zones}) as a map of districts,
     * {@code -Dcityworld.probe.cells} (default 24) each way from the origin ({@code -Dcityworld.probe.at=x,z}
     * in blocks to look elsewhere): {@code S} standing, {@code a} abandoned, {@code #} ruined, a pack's own
     * kinds {@code 1}, {@code 2}... in id order, {@code .} no zone. No chunk is generated (on vanilla land a
     * city's cell is judged).
     */
    private static void surveyZones(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY zones: this dimension is not CityWorld's");
            return;
        }
        var ctx = cw.getContext(level);
        int cells = Integer.getInteger("cityworld.probe.cells", 24);
        int w = me.daddychurchill.CityWorld.Support.PlatMap.Width;
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int ox = Math.floorDiv(Integer.parseInt(at[0].trim()), w * 16), oz = Math.floorDiv(Integer.parseInt(at[1].trim()), w * 16);
        java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
        java.util.Map<String, Character> letters = new java.util.TreeMap<>();
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (int pz = oz - cells; pz <= oz + cells; pz++) {
            StringBuilder row = new StringBuilder();
            for (int px = ox - cells; px <= ox + cells; px++) {
                var zone = ctx.kindAt(px * w, pz * w);
                String id = zone == null ? "none" : zone.id();
                tally.merge(id, 1, Integer::sum);
                char letter = switch (id) {
                    case "none" -> '.';
                    case "cityworld:standing" -> 'S';
                    case "cityworld:abandoned" -> 'a';
                    case "cityworld:ruined" -> '#';
                    default -> letters.computeIfAbsent(id, k -> (char) ('1' + letters.size()));
                };
                row.append(letter);
            }
            rows.add(String.format("%4d", pz) + " " + row);
        }
        for (String row : rows)
            CityWorldMod.LOGGER.warn("SURVEY zones {}", row);
        CityWorldMod.LOGGER.warn("SURVEY zones: {} (settings {}; letters {})", tally, ctx.getSettings().zones, letters);
        // the districts under them (planned, not generated), for picking a place to look: the first letter of each
        // district's name, capital where it is built up (highrise, midrise, lowrise, municipal, industrial, shopping)
        int near = Math.min(cells, Integer.getInteger("cityworld.probe.districts", 12));
        for (int pz = -near; pz <= near; pz++) {
            StringBuilder row = new StringBuilder();
            for (int px = -near; px <= near; px++) {
                String d = me.daddychurchill.CityWorld.Support.Palettes.districtOf(ctx.getPlatMap(px * w, pz * w));
                boolean urban = d != null && java.util.Set.of("highrise", "midrise", "lowrise", "municipal", "industrial",
                        "shopping", "construction", "neighborhood").contains(d);
                row.append(d == null ? '?' : urban ? Character.toUpperCase(d.charAt(0)) : d.charAt(0));
            }
            CityWorldMod.LOGGER.warn("SURVEY districts {} {}", String.format("%4d", pz), row);
        }
    }

    /**
     * {@code -Dcityworld.probe=survey:roads}: the road kinds (7.8, worldgen/RoadKinds) as a map of chunks,
     * {@code -Dcityworld.probe.cells} platmaps (default 3) each way from the origin ({@code -Dcityworld.probe.at=x,z}
     * in blocks to look elsewhere). A road chunk is its kind's letter ({@code a}, {@code b}... in id order), a
     * capital on a main road; {@code =} a main road and {@code -} a side street of no kind (the world's one road);
     * {@code .} no road. Then each platmap's district, and the tally. Beside it the streets over water
     * ({@code SURVEY water}): {@code B} a raised bridge; flat on a low deck {@code f} straight, {@code +} a junction,
     * {@code L} a bend, {@code e} a dead end; {@code ~} open water, {@code -} street on land. Platmaps are planned,
     * no chunk is generated.
     */
    private static void surveyRoads(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY roads: this dimension is not CityWorld's");
            return;
        }
        var ctx = cw.getContext(level);
        int cells = Integer.getInteger("cityworld.probe.cells", 3);
        int w = me.daddychurchill.CityWorld.Support.PlatMap.Width;
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int ox = Math.floorDiv(Integer.parseInt(at[0].trim()), w * 16), oz = Math.floorDiv(Integer.parseInt(at[1].trim()), w * 16);
        java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
        java.util.Map<String, Integer> water = new java.util.TreeMap<>();
        java.util.Map<String, Character> letters = new java.util.TreeMap<>();
        CityWorldMod.LOGGER.warn("SURVEY roads: kinds {} (world lays them: {}), main roads every {} lines, moved up to {}",
                me.daddychurchill.CityWorld.worldgen.RoadKinds.count(), ctx.roadKinds, ctx.getSettings().mainRoadSpacing,
                ctx.getSettings().mainRoadJitter);
        for (int cz = (oz - cells) * w; cz < (oz + cells + 1) * w; cz++) {
            StringBuilder row = new StringBuilder(), wet = new StringBuilder();
            for (int cx = (ox - cells) * w; cx < (ox + cells + 1) * w; cx++) {
                if (Math.floorMod(cx, w) == 0)
                    row.append(' ');
                var platmap = ctx.getPlatMap(cx, cz);
                var lot = platmap.getMapLot(cx, cz);
                if (Math.floorMod(cx, w) == 0)
                    wet.append(' ');
                if (!(lot instanceof me.daddychurchill.CityWorld.Plats.RoadLot road)) {
                    row.append('.');
                    wet.append(me.daddychurchill.CityWorld.Support.HeightInfo.getHeightsFast(ctx, cx << 4, cz << 4).isSea() ? '~' : '.');
                    continue;
                }
                String name = road.roadKindName(ctx);
                // streets over water (7.8): how each is drawn, and by its shape
                if (me.daddychurchill.CityWorld.Plats.RoadLot.overWater(ctx, cx, cz)) {
                    var around = new me.daddychurchill.CityWorld.Support.SurroundingRoads(platmap, cx - platmap.originX,
                            cz - platmap.originZ, true);
                    boolean ew = around.toWest() && around.toEast(), ns = around.toNorth() && around.toSouth();
                    int arms = around.getNeighborCount();
                    String shape = arms >= 3 ? "junction" : arms == 2 ? (ew || ns ? "straight" : "bend") : "end";
                    boolean bridge = road.isBridge(ctx, cx, cz);
                    water.merge(shape + (bridge ? " raised" : " flat"), 1, Integer::sum);
                    wet.append(bridge ? 'B' : shape.equals("straight") ? 'f' : shape.equals("junction") ? '+' : shape.equals("bend") ? 'L' : 'e');
                } else
                    wet.append('-');
                boolean main = name.endsWith("(main)") || name.equals("main");
                String district = me.daddychurchill.CityWorld.Support.Palettes.districtOf(platmap);
                tally.merge(district + " " + name, 1, Integer::sum);
                if (name.indexOf(' ') < 0) {
                    row.append(main ? '=' : '-');
                    continue;
                }
                char letter = letters.computeIfAbsent(name.substring(0, name.indexOf(' ')), k -> (char) ('a' + letters.size()));
                row.append(main ? Character.toUpperCase(letter) : letter);
            }
            CityWorldMod.LOGGER.warn("SURVEY roads {}{}", String.format("%5d", cz), row);
            CityWorldMod.LOGGER.warn("SURVEY water {}{}", String.format("%5d", cz), wet);
            if (Math.floorMod(cz, w) == w - 1) {
                CityWorldMod.LOGGER.warn("SURVEY roads");
                CityWorldMod.LOGGER.warn("SURVEY water");
            }
        }
        for (int pz = oz - cells; pz <= oz + cells; pz++) {
            StringBuilder row = new StringBuilder();
            for (int px = ox - cells; px <= ox + cells; px++)
                row.append(String.format(" %-12s", me.daddychurchill.CityWorld.Support.Palettes.districtOf(ctx.getPlatMap(px * w, pz * w))));
            CityWorldMod.LOGGER.warn("SURVEY districts {}{}", String.format("%5d", pz * w), row);
        }
        CityWorldMod.LOGGER.warn("SURVEY roads: letters {}", letters);
        tally.forEach((k, v) -> CityWorldMod.LOGGER.warn("SURVEY roads: {} x {}", v, k));
        // (the water map: B a raised bridge; flat on a low deck f straight, + junction, L bend, e dead end; ~ open water)
        CityWorldMod.LOGGER.warn("SURVEY water: streets over water {}", water);
    }

    /**
     * {@code -Dcityworld.probe=survey:themes}: where each palette theme (palettes by biome, 7.3) has its best
     * cityscape, for the screenshot rig ({@code devtools/shotrig}). Every platmap within
     * {@code -Dcityworld.probe.rings} of the origin (default 30) is planned, not generated; a platmap scores by its
     * buildings standing in the theme, tall districts first, and by the themed buildings of the eight platmaps round
     * it (the backdrop). The best {@code -Dcityworld.probe.cells} (default 4) of each theme are printed as
     * {@code THEME <theme> <origin chunk x> <origin chunk z> <district> <themed> <buildings> <around> <street y>}.
     * On vanilla land (cities apart) a city is one theme, its centre's biome's: the cells that many out are judged
     * and each theme's biggest cities are printed in the same form (the platmap its centre is in, {@code City<n>}
     * for the district, its water share for {@code around}).
     */
    private static void surveyThemes(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY themes: this dimension is not a CityWorld");
            return;
        }
        var context = cw.getContext(level);
        int rings = Integer.getInteger("cityworld.probe.rings", 30), keep = Integer.getInteger("cityworld.probe.cells", 4);
        int width = PlatMap.Width, n = 2 * rings + 1;
        long started = System.nanoTime();
        if (cw.citySites() != null) {
            // vanilla land: a city is one theme, its centre's biome's; the biggest cities of each theme, that many
            // cells out. Judging a cell reads vanilla's heights: about a quarter of a second each.
            var sites = cw.citySites();
            java.util.Map<String, java.util.List<me.daddychurchill.CityWorld.worldgen.CitySites.Site>> found = new java.util.TreeMap<>();
            int cities = 0;
            for (int cx = -rings; cx <= rings; cx++)
                for (int cz = -rings; cz <= rings; cz++) {
                    var site = sites.cellSite(cx, cz);
                    if (site == null)
                        continue;
                    cities++;
                    String here = context.paletteThemeAt(site.centreX() >> 4, site.centreZ() >> 4);
                    found.computeIfAbsent(here == null ? "-" : here, k -> new java.util.ArrayList<>()).add(site);
                }
            java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
            for (var e : found.entrySet()) {
                tally.put(e.getKey(), e.getValue().size());
                e.getValue().sort((a, b) -> b.districts() != a.districts() ? Integer.compare(b.districts(), a.districts())
                        : Double.compare(a.water(), b.water()));
                for (var site : e.getValue().subList(0, Math.min(keep, e.getValue().size())))
                    CityWorldMod.LOGGER.warn("THEME {} {} {} {} {} {} {} {}", e.getKey(),
                            Math.floorDiv(site.centreX() >> 4, width) * width, Math.floorDiv(site.centreZ() >> 4, width) * width,
                            "City" + site.districts(), site.districts(), site.districts(), Math.round(site.water() * 100),
                            site.level());
            }
            CityWorldMod.LOGGER.warn("SURVEY themes: {} cities in {} cells judged in {} ms; cities by theme ('-' is none) {}",
                    cities, n * n, (System.nanoTime() - started) / 1_000_000, tally);
            return;
        }
        String[][] theme = new String[n][n], district = new String[n][n];
        int[][] themed = new int[n][n], buildings = new int[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                PlatMap platmap = context.getPlatMap((i - rings) * width, (j - rings) * width);
                java.util.Map<String, Integer> counts = new java.util.HashMap<>();
                for (int x = 0; x < width; x++)
                    for (int z = 0; z < width; z++)
                        if (platmap.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.BuildingLot) {
                            buildings[i][j]++;
                            String here = context.paletteThemeAt(platmap.originX + x, platmap.originZ + z);
                            counts.merge(here == null ? "-" : here, 1, Integer::sum);
                        }
                district[i][j] = platmap.context == null ? "-" : platmap.context.getClass().getSimpleName().replace("Context", "");
                for (var e : counts.entrySet())
                    if (e.getValue() > themed[i][j]) {
                        themed[i][j] = e.getValue();
                        theme[i][j] = e.getKey();
                    }
            }
        record Spot(int i, int j, double score, int around) {}
        java.util.Map<String, java.util.List<Spot>> best = new java.util.TreeMap<>();
        java.util.Map<String, Integer> platmaps = new java.util.TreeMap<>();
        for (int i = 1; i < n - 1; i++)
            for (int j = 1; j < n - 1; j++) {
                if (theme[i][j] == null)
                    continue;
                platmaps.merge(theme[i][j], 1, Integer::sum);
                int around = 0;
                for (int di = -1; di <= 1; di++)
                    for (int dj = -1; dj <= 1; dj++)
                        if ((di != 0 || dj != 0) && theme[i][j].equals(theme[i + di][j + dj]))
                            around += themed[i + di][j + dj];
                double tall = switch (district[i][j]) {
                    case "Highrise" -> 3.0;
                    case "Midrise" -> 2.4;
                    case "Municipal", "Shopping" -> 1.6;
                    case "Lowrise", "Industrial" -> 1.2;
                    default -> 0.7;
                };
                best.computeIfAbsent(theme[i][j], k -> new java.util.ArrayList<>())
                        .add(new Spot(i, j, themed[i][j] * tall + around * 0.3, around));
            }
        for (var e : best.entrySet()) {
            e.getValue().sort((a, b) -> Double.compare(b.score(), a.score()));
            for (Spot spot : e.getValue().subList(0, Math.min(keep, e.getValue().size())))
                CityWorldMod.LOGGER.warn("THEME {} {} {} {} {} {} {} {}", e.getKey(), (spot.i() - rings) * width,
                        (spot.j() - rings) * width, district[spot.i()][spot.j()], themed[spot.i()][spot.j()],
                        buildings[spot.i()][spot.j()], spot.around(), context.streetLevel);
        }
        CityWorldMod.LOGGER.warn("SURVEY themes: {} platmaps planned in {} ms; platmaps with buildings by theme ('-' is none) {}",
                n * n, (System.nanoTime() - started) / 1_000_000, platmaps);
    }

    private static void surveySites(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)
                || cw.citySites() == null) {
            CityWorldMod.LOGGER.warn("SURVEY sites: this dimension is not a vanilla-terrain CityWorld");
            return;
        }
        var sites = cw.citySites();
        int cells = Integer.getInteger("cityworld.probe.cells", 4);
        int cell = sites.cell();
        int accepted = 0, total = 0;
        java.util.Map<Integer, Integer> bySize = new java.util.TreeMap<>(), byLevel = new java.util.TreeMap<>();
        me.daddychurchill.CityWorld.worldgen.CitySites.Site nearest = null;
        long started = System.nanoTime();
        // -Dcityworld.probe.at=x,z: the cells around that block (Terrarium's Earth: the origin is open sea)
        int ox = 0, oz = 0;
        String around = System.getProperty("cityworld.probe.at");
        if (around != null) {
            String[] p = around.split(",");
            ox = Math.floorDiv(Integer.parseInt(p[0].trim()), cell);
            oz = Math.floorDiv(Integer.parseInt(p[1].trim()), cell);
        }
        for (int cz = oz - cells; cz <= oz + cells; cz++) {
            StringBuilder row = new StringBuilder();
            for (int cx = ox - cells; cx <= ox + cells; cx++) {
                var verdict = sites.verdictAt(cx * cell + cell / 2, cz * cell + cell / 2);
                var site = verdict.site();
                total++;
                if (site == null) {
                    row.append(" . ");
                    CityWorldMod.LOGGER.warn("SITE cell {},{}: none — {}", cx, cz, verdict.refusals());
                    continue;
                }
                accepted++;
                row.append(' ').append(site.districts()).append(' ');
                // how much river runs through the disc: biome samples on a 16-block grid (the handed-over
                // vanilla source answers; the sampler argument is ignored by it)
                int river = 0, samples = 0;
                var source = level.getChunkSource().getGenerator().getBiomeSource();
                var sampler = level.getChunkSource().randomState().sampler();
                for (int dx = -site.radius(); dx <= site.radius(); dx += 16)
                    for (int dz = -site.radius(); dz <= site.radius(); dz += 16) {
                        if ((long) dx * dx + (long) dz * dz > (long) site.radius() * site.radius())
                            continue;
                        samples++;
                        var key = source.getNoiseBiome((site.centreX() + dx) >> 2, site.level() >> 2,
                                (site.centreZ() + dz) >> 2, sampler).unwrapKey().orElse(null);
                        if (key == net.minecraft.world.level.biome.Biomes.RIVER
                                || key == net.minecraft.world.level.biome.Biomes.FROZEN_RIVER)
                            river++;
                    }
                if (river > 0)
                    CityWorldMod.LOGGER.warn("SITE river: city at {}, {} (chunk {}, {}) has river biome under {} of {} samples",
                            site.centreX(), site.centreZ(), site.centreX() >> 4, site.centreZ() >> 4, river, samples);
                bySize.merge(site.districts(), 1, Integer::sum);
                byLevel.merge(site.level() / 8 * 8, 1, Integer::sum);
                if (nearest == null || Math.hypot(site.centreX(), site.centreZ()) < Math.hypot(nearest.centreX(), nearest.centreZ()))
                    nearest = site;
                CityWorldMod.LOGGER.warn("SITE cell {},{}: {} at {}, {} — {} districts, ground y {}, water {}%, near-level {}%{}",
                        cx, cz, me.daddychurchill.CityWorld.Support.PlaceNames.ofCity(cw.getContext(level), site),
                        site.centreX(), site.centreZ(), site.districts(), site.level(),
                        Math.round(site.water() * 100), Math.round(site.near() * 100),
                        verdict.refusals().isEmpty() ? "" : " (after: " + verdict.refusals() + ")");
                if (site.districts() >= 2) { // its districts' real names, platmap by platmap (7.5)
                    StringBuilder names = new StringBuilder();
                    int w = PlatMap.Width, r = site.radius() >> 4;
                    for (int pz = Math.floorDiv((site.centreZ() >> 4) - r, w) * w; pz <= (site.centreZ() >> 4) + r; pz += w)
                        for (int px = Math.floorDiv((site.centreX() >> 4) - r, w) * w; px <= (site.centreX() >> 4) + r; px += w) {
                            String d = sites.realDistrictName(site, px, pz);
                            names.append(d == null ? "-" : d).append(px + w > (site.centreX() >> 4) + r ? " | " : ", ");
                        }
                    CityWorldMod.LOGGER.warn("SITE districts (rows north to south): {}", names);
                }
            }
            CityWorldMod.LOGGER.warn("CELLS {}", row);
        }
        CityWorldMod.LOGGER.warn("SURVEY costs so far: {}", sites.costs());
        CityWorldMod.LOGGER.warn("SURVEY sites: {} of {} cells ({} blocks each) hold a city, judged in {} ms; by districts across {}; by ground level (8s) {}",
                accepted, total, cell, (System.nanoTime() - started) / 1_000_000, bySize, byLevel);
        // -Dcityworld.probe.at=x,z: map the city nearest that point instead of the origin's
        String at = System.getProperty("cityworld.probe.at");
        if (at != null) {
            String[] p = at.split(",");
            nearest = sites.nearest(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), 2);
        }
        if (nearest == null)
            return;
        var context = cw.getContext(level);
        int span = (nearest.reach() + 32) / 16;
        int x0 = (nearest.centreX() >> 4) - span, z0 = (nearest.centreZ() >> 4) - span;
        java.util.Map<String, Integer> lots = new java.util.TreeMap<>(), contexts = new java.util.TreeMap<>();
        int city = 0, built = 0, rivers = 0;
        started = System.nanoTime();
        for (int j = 0; j <= span * 2; j++) {
            StringBuilder row = new StringBuilder();
            for (int i = 0; i <= span * 2; i++) {
                int cx = x0 + i, cz = z0 + j;
                boolean ground = sites.isCityChunk(cx, cz);
                if (!ground) {
                    row.append(sites.influencing(cx, cz) != null
                            && sites.edgeDistance(nearest, cx * 16 + 8, cz * 16 + 8) < 126 ? '.' : ' ');
                    continue;
                }
                city++;
                if (sites.isRiverChunk(cx, cz)) {
                    rivers++;
                    row.append('~');
                    continue;
                }
                var platmap = context.getPlatMap(cx, cz);
                var lot = platmap.getMapLot(cx, cz);
                var style = lot == null ? null : lot.style;
                boolean nature = style == null || style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE;
                if (!nature) {
                    built++;
                    lots.merge(lot.getClass().getSimpleName(), 1, Integer::sum);
                }
                if (Math.floorMod(cx, 10) == 5 && Math.floorMod(cz, 10) == 5)
                    contexts.merge(String.valueOf(platmap.context == null ? null : platmap.context.getClass().getSimpleName()), 1, Integer::sum);
                row.append(nature ? ':' : style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD ? '#'
                        : style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.STRUCTURE ? 'B' : 'o');
            }
            CityWorldMod.LOGGER.warn("PLAN {}", row);
        }
        CityWorldMod.LOGGER.warn("SURVEY city at {}, {} (chunk {}, {}): {} districts, ground y {}; {} city chunks, {} built ({}%), planned in {} ms",
                nearest.centreX(), nearest.centreZ(), nearest.centreX() >> 4, nearest.centreZ() >> 4, nearest.districts(),
                nearest.level(), city, built, built * 100 / Math.max(1, city), (System.nanoTime() - started) / 1_000_000);
        CityWorldMod.LOGGER.warn("SURVEY city river chunks ('~'): {} of {}", rivers, city);
        CityWorldMod.LOGGER.warn("SURVEY city districts (by platmap centre): {}", contexts);
        CityWorldMod.LOGGER.warn("SURVEY city lots: {}", lots);
    }

    /**
     * {@code -Dcityworld.probe=survey:rivers}: the river network of CityWorld's own terrain
     * ({@code worldgen/RiverNetwork}), drawn over the ground heights as {@code run/rivers-<seed>.png} with its
     * numbers in the log. {@code -Dcityworld.probe.size} blocks square (default 8192) at
     * {@code -Dcityworld.probe.px} blocks a pixel (default 8), centred on {@code -Dcityworld.probe.at=x,z}
     * (default 0,0). No chunk is generated. Map: sea blue, beach sand, flat street-level ground (where cities
     * go) pale grey, hills green to white; rivers dark blue, width by flow; red dots falls, cyan lakes, black
     * springs, magenta mouths.
     */
    /**
     * {@code -Dcityworld.probe=find:chasm}: where Alex's Caves' abyssal chasm would open on this seed (its cell grid
     * and the deep-ocean test, read without the mod), nearest the origin first, with a {@code /tp} to each cell's
     * deepest column. Radius {@code -Dcityworld.probe.radius} in blocks (default 6000).
     */
    private static void findChasm(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("FIND chasm: this dimension is not CityWorld's");
            return;
        }
        var ctx = cw.getContext(level);
        long seed = ctx.getWorldSeed();
        int radius = Integer.getInteger("cityworld.probe.radius", 6000), cell = 256, found = 0;
        java.util.List<int[]> cells = new java.util.ArrayList<>();
        for (int cx = Math.floorDiv(-radius, cell); cx <= Math.floorDiv(radius, cell); cx++)
            for (int cz = Math.floorDiv(-radius, cell); cz <= Math.floorDiv(radius, cell); cz++) {
                if (!me.daddychurchill.CityWorld.worldgen.CaveRegions.inCellOf("alexscaves:abyssal_chasm", seed, cx * cell, cz * cell))
                    continue;
                int deep = 0, bestY = Integer.MAX_VALUE, bestX = 0, bestZ = 0;
                for (int x = cx * cell; x < cx * cell + cell; x += 16)
                    for (int z = cz * cell; z < cz * cell + cell; z += 16) {
                        int y = ctx.getNaturalBlockY(x, z);
                        if (!me.daddychurchill.CityWorld.worldgen.CaveRegions.underDeepOcean(ctx, y))
                            continue;
                        deep++;
                        if (y < bestY) {
                            bestY = y;
                            bestX = x;
                            bestZ = z;
                        }
                    }
                if (deep > 0)
                    cells.add(new int[] { bestX, bestZ, bestY, deep * 100 / 256 });
            }
        cells.sort(java.util.Comparator.comparingLong(c -> (long) c[0] * c[0] + (long) c[1] * c[1]));
        for (int[] c : cells)
            if (found++ < 12)
                CityWorldMod.LOGGER.warn("FIND chasm: cell {}% under deep ocean, floor y{} — /tp {} {} {}", c[3], c[2], c[0],
                        ctx.seaLevel + 2, c[1]);
        CityWorldMod.LOGGER.warn("FIND chasm: {} chasm cells under deep ocean within {} blocks", cells.size(), radius);
    }

    private static void surveyRivers(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)
                || !(cw.getContext(level).shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal shape)) {
            CityWorldMod.LOGGER.warn("SURVEY rivers: this dimension is not CityWorld's normal terrain");
            return;
        }
        var ctx = cw.getContext(level);
        int sea = shape.getSeaLevel();
        var terrain = new me.daddychurchill.CityWorld.worldgen.RiverNetwork.Terrain() {
            public double drainage(int x, int z) { return shape.drainageAt(x, z); }
            public double ground(int x, int z) { return shape.naturalY(ctx, x, z); }
            public int seaLevel() { return sea; }
        };
        long seed = level.getSeed();
        var net = new me.daddychurchill.CityWorld.worldgen.RiverNetwork(seed, terrain);
        int size = Integer.getInteger("cityworld.probe.size", 8192), px = Integer.getInteger("cityworld.probe.px", 8);
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int x0 = Integer.parseInt(at[0].trim()) - size / 2, z0 = Integer.parseInt(at[1].trim()) - size / 2;
        int margin = 3072, cell = me.daddychurchill.CityWorld.worldgen.RiverNetwork.CELL;
        int NODE = me.daddychurchill.CityWorld.worldgen.RiverNetwork.NODE;
        long started = System.nanoTime();
        java.util.List<me.daddychurchill.CityWorld.worldgen.RiverNetwork.Course> courses = new java.util.ArrayList<>();
        int cells = 0;
        for (int cx = Math.floorDiv(x0 - margin, cell); cx <= Math.floorDiv(x0 + size + margin, cell); cx++)
            for (int cz = Math.floorDiv(z0 - margin, cell); cz <= Math.floorDiv(z0 + size + margin, cell); cz++) {
                cells++;
                Long spring = net.spring(cx, cz);
                if (spring != null)
                    courses.add(net.trace(spring));
            }
        long traced = (System.nanoTime() - started) / 1_000_000;
        java.util.Map<Long, Integer> flow = new java.util.HashMap<>(), lvl = new java.util.HashMap<>(), gr = new java.util.HashMap<>();
        java.util.Map<Long, Long> next = new java.util.HashMap<>();
        java.util.Map<Long, Integer> run = new java.util.HashMap<>();
        java.util.Set<Long> falls = new java.util.HashSet<>(), lakes = new java.util.HashSet<>();
        java.util.Map<me.daddychurchill.CityWorld.worldgen.RiverNetwork.End, Integer> ends = new java.util.TreeMap<>();
        java.util.Map<Integer, Integer> cutHist = new java.util.TreeMap<>(), dropHist = new java.util.TreeMap<>();
        long totalLen = 0;
        for (var c : courses) {
            ends.merge(c.end(), 1, Integer::sum);
            totalLen += c.nodes().size();
            for (int k = 0; k < c.nodes().size(); k++) {
                long n = c.nodes().get(k);
                flow.merge(n, 1, Integer::sum);
                run.merge(n, k, Math::max);
                lvl.merge(n, c.level()[k], Math::max);
                gr.put(n, c.ground()[k]);
                if (k + 1 < c.nodes().size()) {
                    next.putIfAbsent(n, c.nodes().get(k + 1));
                    int drop = c.level()[k] - c.level()[k + 1];
                    if (drop >= me.daddychurchill.CityWorld.worldgen.RiverNetwork.FALL)
                        falls.add(n);
                }
                if (c.level()[k] > c.ground()[k] - 1 && c.ground()[k] >= sea)
                    lakes.add(n);
            }
        }
        for (var e : lvl.entrySet()) {
            int cut = gr.get(e.getKey()) - 1 - e.getValue();
            cutHist.merge(cut <= 0 ? 0 : cut <= 3 ? 3 : cut <= 8 ? 8 : cut <= 16 ? 16 : cut <= 32 ? 32 : 99, 1, Integer::sum);
        }
        for (var e : next.entrySet()) {
            int drop = lvl.get(e.getKey()) - lvl.getOrDefault(e.getValue(), lvl.get(e.getKey()));
            dropHist.merge(drop <= 0 ? 0 : drop <= 1 ? 1 : drop <= 3 ? 3 : drop <= 8 ? 8 : drop <= 16 ? 16 : 99, 1, Integer::sum);
        }
        java.util.Map<Integer, Integer> widthHist = new java.util.TreeMap<>(), plainWidth = new java.util.TreeMap<>();
        for (long n : flow.keySet()) {
            if (gr.get(n) < sea)
                continue;
            int wd = me.daddychurchill.CityWorld.worldgen.RiverNetwork.width(flow.get(n), run.get(n));
            int bucket = wd <= 3 ? 3 : wd <= 7 ? 7 : wd <= 12 ? 12 : wd <= 16 ? 16 : 20;
            widthHist.merge(bucket, 1, Integer::sum);
            if (gr.get(n) == sea + 1)
                plainWidth.merge(bucket, 1, Integer::sum);
        }
        CityWorldMod.LOGGER.warn("SURVEY rivers: width (nodes on land, by up-to blocks) {}; across city ground {}", widthHist, plainWidth);
        courses.stream().sorted((a, b) -> Long.compare(
                b.nodes().stream().filter(n -> gr.get(n) == sea + 1).count(), a.nodes().stream().filter(n -> gr.get(n) == sea + 1).count()))
                .limit(6).forEach(c -> {
                    long plain = c.nodes().stream().filter(n -> gr.get(n) == sea + 1).count();
                    long water = c.nodes().stream().filter(n -> gr.get(n) < sea).count();
                    double[] sp = net.place(c.spring()), en = net.place(c.nodes().get(c.nodes().size() - 1));
                    CityWorldMod.LOGGER.warn("SURVEY rivers course: spring {},{} -> {},{} {}: {} nodes, {} on city ground, {} in water",
                            (int) sp[0], (int) sp[1], (int) en[0], (int) en[1], c.end(), c.nodes().size(), plain, water);
                });
        java.util.Map<Integer, Integer> flowHist = new java.util.TreeMap<>();
        for (int f : flow.values())
            flowHist.merge(f <= 2 ? 2 : f <= 6 ? 6 : f <= 15 ? 15 : 99, 1, Integer::sum);
        CityWorldMod.LOGGER.warn("SURVEY rivers: seed {}, {} cells, {} springs, traced in {} ms; ends {}; mean course {} nodes",
                seed, cells, courses.size(), traced, ends, courses.isEmpty() ? 0 : totalLen / courses.size());
        CityWorldMod.LOGGER.warn("SURVEY rivers: {} river nodes; flow (stream<=2, creek<=6, river<=15, big) {}; falls {}; lake nodes {}",
                flow.size(), flowHist, falls.size(), lakes.size());
        CityWorldMod.LOGGER.warn("SURVEY rivers: gorge cut below ground (blocks, upper bound) {}; level drop per node {}", cutHist, dropHist);

        // the picture
        int w = size / px;
        var img = new java.awt.image.BufferedImage(w, w, java.awt.image.BufferedImage.TYPE_INT_RGB);
        int[] groundPx = new int[w * w];
        int flat = 0, seaPx = 0;
        for (int pz = 0; pz < w; pz++)
            for (int pxi = 0; pxi < w; pxi++) {
                int g = (int) Math.floor(shape.findPerciseY(ctx, x0 + pxi * px + px / 2, z0 + pz * px + px / 2));
                groundPx[pz * w + pxi] = g;
                int rgb;
                if (g < sea) {
                    int d = Math.min(40, sea - g);
                    rgb = rgb(40 - d / 2, 90 - d, 200 - d * 2);
                    seaPx++;
                } else if (g == sea)
                    rgb = rgb(220, 205, 150);
                else if (g == sea + 1) {
                    rgb = rgb(205, 205, 200);
                    flat++;
                } else {
                    int h = g - sea;
                    if (h < 30)
                        rgb = rgb(110 + h * 2, 160 - h, 80);
                    else if (h < 70)
                        rgb = rgb(150 - (h - 30), 130 - (h - 30), 90);
                    else if (h < 110)
                        rgb = rgb(120 + (h - 70) * 2, 110 + (h - 70) * 2, 100 + (h - 70) * 2);
                    else
                        rgb = rgb(245, 245, 250);
                }
                img.setRGB(pxi, pz, rgb);
            }
        // lakes: pixels near a lake node whose ground sits below its water
        int reach = 6 * NODE / px;
        for (long n : lakes) {
            int cxp = (me.daddychurchill.CityWorld.worldgen.RiverNetwork.ni(n) * NODE - x0) / px;
            int czp = (me.daddychurchill.CityWorld.worldgen.RiverNetwork.nj(n) * NODE - z0) / px;
            int water = lvl.get(n);
            for (int dz = -reach; dz <= reach; dz++)
                for (int dx = -reach; dx <= reach; dx++) {
                    int a = cxp + dx, b = czp + dz;
                    if (a >= 0 && b >= 0 && a < w && b < w && dx * dx + dz * dz <= reach * reach && groundPx[b * w + a] <= water
                            && groundPx[b * w + a] > sea)
                        img.setRGB(a, b, rgb(90, 200, 230));
                }
        }
        var g2 = img.createGraphics();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new java.awt.Color(20, 50, 190));
        int onPlain = 0;
        for (var e : gr.entrySet())
            if (e.getValue() == sea + 1)
                onPlain++;
        CityWorldMod.LOGGER.warn("SURVEY rivers: {} river nodes ({} blocks of river) cross flat street-level ground",
                onPlain, onPlain * NODE);
        // each course as its smooth curve, as wide as the flow at that point; nothing drawn across open water
        for (var c : courses) {
            var pts = net.curve(c.nodes());
            int per = pts.size() / Math.max(1, c.nodes().size() - 1); // curve points per node step, about 8
            for (int k = 0; k + 1 < pts.size(); k++) {
                double[] p0 = pts.get(k), p1 = pts.get(k + 1);
                int idx = Math.min(c.nodes().size() - 1, Math.round((float) k / Math.max(1, per)));
                long n = c.nodes().get(idx);
                if (gr.get(n) < sea)
                    continue;
                float width = me.daddychurchill.CityWorld.worldgen.RiverNetwork.width(flow.get(n), run.get(n));
                g2.setStroke(new java.awt.BasicStroke(Math.max(1f, width / px), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                g2.drawLine((int) ((p0[0] - x0) / px), (int) ((p0[1] - z0) / px), (int) ((p1[0] - x0) / px), (int) ((p1[1] - z0) / px));
            }
        }
        java.util.function.BiConsumer<Long, java.awt.Color> dot = (n, colour) -> {
            g2.setColor(colour);
            double[] p = net.place(n);
            int a = (int) ((p[0] - x0) / px), b = (int) ((p[1] - z0) / px);
            g2.fillOval(a - 2, b - 2, 5, 5);
        };
        for (long n : falls)
            dot.accept(n, java.awt.Color.RED);
        for (var c : courses) {
            dot.accept(c.spring(), java.awt.Color.BLACK);
            long last = c.nodes().get(c.nodes().size() - 1);
            dot.accept(last, c.end() == me.daddychurchill.CityWorld.worldgen.RiverNetwork.End.SEA ? java.awt.Color.MAGENTA
                    : java.awt.Color.CYAN);
        }
        g2.setColor(java.awt.Color.BLACK);
        g2.drawString("seed " + seed + "  " + size + " blocks, " + px + "/px, centre " + (x0 + size / 2) + "," + (z0 + size / 2), 6, 14);
        g2.dispose();
        try {
            var out = java.nio.file.Path.of("rivers-" + seed + "-" + System.getProperty("cityworld.probe.at", "0,0").replace(',', '_')
                    + "-" + size + ".png").toAbsolutePath();
            javax.imageio.ImageIO.write(img, "png", out.toFile());
            CityWorldMod.LOGGER.warn("SURVEY rivers: map {} ({}% flat street-level ground, {}% sea), drawn in {} ms", out,
                    flat * 100 / (w * w), seaPx * 100 / (w * w), (System.nanoTime() - started) / 1_000_000);
        } catch (java.io.IOException e) {
            CityWorldMod.LOGGER.warn("SURVEY rivers: could not write the map", e);
        }
    }

    /**
     * {@code -Dcityworld.probe=survey:biomes}: the surface biome map, asked of the biome source itself (so
     * every rule — climate matrix, rivers, pools — is in the answer), drawn as {@code run/biomes-<seed>.png} at
     * {@code -Dcityworld.probe.px} blocks a pixel (default 16, a chunk) over {@code -Dcityworld.probe.size}
     * blocks square (default 4096) centred on {@code -Dcityworld.probe.at}. No chunk is generated. The log gets
     * the census, the distribution of how far the temperature field takes to cross from cold to hot (the width
     * of a climate transition), and every <b>hard seam</b>: two neighbouring pixels whose biomes are snowy
     * (vanilla base temperature below 0.2) and hot (above 0.9), listed by pair with a {@code /tp} point each.
     * Started by the comment "cold biomes and tropical biomes can appear right next to each other".
     */
    /**
     * {@code -Dcityworld.probe=survey:cobblemon} — Cobblemon's {@code /checkspawns} run headless at one chunk of each
     * kind of place the city has (a street, the sewer under it, a park, an industrial, municipal, highrise and
     * neighbourhood building, a farm, a subway station, the vault, and wild land as the control): the same
     * generate → resolve → probabilities path the command runs, on a {@code FixedAreaSpawner} the size of a player's
     * zone, so the markers {@code CobblemonBridge} adds are exercised exactly as they are in play. Prints, per zone and
     * bucket, the species and percentages the command would. Needs Cobblemon in {@code run/mods}; every call is
     * reflective so the class compiles without it. The owner cannot walk every zone of a city by hand (2026-11-13).
     */
    private static void surveyCobblemon(MinecraftServer server, ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
            throw new IllegalStateException("survey:cobblemon needs a CityWorld overworld");
        var context = cw.getContext(level);
        int street = context.streetLevel;
        // zone name, what to find (a lot class, or ctx:<Context class>), where to stand relative to the surface
        // ("top" = on the ground/roof, else an offset from street level), and the spawner's vertical radius
        String[][] zones = {
                { "street", "RoadLot", "top", "8" }, { "sewer", "RoadLot", "-6", "4" },
                { "park", "ParkLot", "top", "8" }, { "industrial", "ctx:IndustrialContext", "top", "8" },
                { "municipal", "ctx:MunicipalContext", "top", "8" }, { "highrise roof", "ctx:HighriseContext", "top", "8" },
                { "neighborhood", "ctx:NeighborhoodContext", "top", "8" }, { "farm", "ctx:FarmContext", "top", "8" },
                { "subway station", "SubwayStationLot", "-10", "14" }, { "wild (control)", "ctx:NatureContext", "top", "8" } };
        for (String[] zone : zones) {
            int[] at = findLot(level, zone[1]);
            if (at == null) {
                CityWorldMod.LOGGER.warn("PROBE cobblemon {}: no {} within 20 platmaps", zone[0], zone[1]);
                continue;
            }
            int cx = at[0], cz = at[1];
            int top = -1;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int sx = cx + dx, sz = cz + dz;
                    // the heightmap is read on the server thread from the chunk itself: off it, the level answered the
                    // world floor for every chunk but spawn's
                    int h = server.submit(() -> level.getChunk(sx, sz, ChunkStatus.FULL, true)
                            .getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8)).join();
                    if (dx == 0 && dz == 0)
                        top = h;
                }
            // Cobblemon's zone generator reads each chunk with getChunk(…, FULL, load=false), and the load above holds a
            // chunk for ONE tick: by the next tick a far chunk's holder is gone and every column is skipped (0 positions
            // everywhere but spawn's held chunks). A FORCED ticket keeps the nine chunks full and lit for the read.
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int sx = cx + dx, sz = cz + dz;
                    server.submit(() -> level.setChunkForced(sx, sz, true)).join();
                }
            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {
            }
            int x = cx * 16 + 8, z = cz * 16 + 8;
            int y = zone[2].equals("top") ? top + 1 : street + Integer.parseInt(zone[2]);
            int vr = Integer.parseInt(zone[3]);
            var lot = context.getPlatMap(cx, cz).getLot(Math.floorMod(cx, PlatMap.Width), Math.floorMod(cz, PlatMap.Width));
            String where = String.format("%s @ %d,%d,%d lot=%s ctx=%s", zone[0], x, y, z,
                    lot == null ? "-" : lot.getClass().getSimpleName(),
                    context.getPlatMap(cx, cz).context == null ? "-" : context.getPlatMap(cx, cz).context.getClass().getSimpleName());
            try {
                String report = server.submit(() -> {
                    try {
                        return checkSpawns(level, new BlockPos(x, y, z), vr);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }).join();
                for (String line : report.split("\n"))
                    CityWorldMod.LOGGER.warn("PROBE cobblemon {}: {}", where, line);
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("PROBE cobblemon {}: FAILED {}", where, e.toString(), e);
            }
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int sx = cx + dx, sz = cz + dz;
                    server.submit(() -> level.setChunkForced(sx, sz, false)).join();
                }
        }
        CityWorldMod.LOGGER.warn("PROBE complete — the server is still running; stop it yourself.");
    }

    /** Cobblemon's checkspawns, by reflection: one line per bucket, "bucket: Name 12.3%, Name 4.5%, ..." (top 14). */
    private static String checkSpawns(ServerLevel level, BlockPos pos, int verticalRadius) throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        Class<?> cobblemon = Class.forName("com.cobblemon.mod.common.Cobblemon", true, cl);
        Object main = cobblemon.getField("INSTANCE").get(null);
        Object config = cobblemon.getMethod("getConfig").invoke(main);
        float perChunk = (Float) config.getClass().getMethod("getPokemonPerChunk").invoke(config);
        Object bestSpawner = cobblemon.getMethod("getBestSpawner").invoke(main);
        Object bestConfig = bestSpawner.getClass().getMethod("getConfig").invoke(bestSpawner);
        @SuppressWarnings("unchecked")
        java.util.Map<String, Float> buckets = (java.util.Map<String, Float>) bestConfig.getClass().getMethod("getWorldBuckets").invoke(bestConfig);
        Class<?> poolsClass = Class.forName("com.cobblemon.mod.common.api.spawning.CobblemonSpawnPools", true, cl);
        Object pools = poolsClass.getField("INSTANCE").get(null);
        Object pool = poolsClass.getMethod("getWORLD_SPAWN_POOL").invoke(pools);
        Class<?> spawnerClass = Class.forName("com.cobblemon.mod.common.api.spawning.spawner.FixedAreaSpawner", true, cl);
        Class<?> poolClass = Class.forName("com.cobblemon.mod.common.api.spawning.detail.SpawnPool", true, cl);
        Object spawner = spawnerClass.getConstructor(String.class, poolClass, java.util.Map.class, ServerLevel.class, BlockPos.class,
                int.class, int.class, float.class).newInstance("cityworld-probe", pool, buckets, level, pos, 4, verticalRadius, perChunk);
        Class<?> spawnerIface = Class.forName("com.cobblemon.mod.common.api.spawning.spawner.Spawner", true, cl);
        Class<?> causeClass = Class.forName("com.cobblemon.mod.common.api.spawning.SpawnCause", true, cl);
        Object cause = causeClass.getConstructor(spawnerIface, net.minecraft.world.entity.Entity.class).newInstance(spawner, null);
        Object input = spawnerClass.getMethod("getZoneInput", causeClass).invoke(spawner, cause);
        Object generator = spawnerIface.getMethod("getGenerator").invoke(spawner);
        Class<?> inputClass = Class.forName("com.cobblemon.mod.common.api.spawning.spawner.SpawningZoneInput", true, cl);
        Object zone = generator.getClass().getMethod("generate", spawnerIface, inputClass).invoke(generator, spawner, input);
        Class<?> calcClass = Class.forName("com.cobblemon.mod.common.api.spawning.position.calculators.SpawnablePositionCalculator", true, cl);
        Object companion = calcClass.getField("Companion").get(null);
        Object calculators = companion.getClass().getMethod("getPrioritizedAreaCalculators").invoke(companion);
        Object resolver = spawnerIface.getMethod("getResolver").invoke(spawner);
        Class<?> zoneClass = Class.forName("com.cobblemon.mod.common.api.spawning.SpawningZone", true, cl);
        Class<?> resolverIface = Class.forName("com.cobblemon.mod.common.api.spawning.position.AreaSpawnablePositionResolver", true, cl);
        Object positions = resolverIface.getMethod("resolve", spawnerIface, java.util.List.class, zoneClass).invoke(resolver, spawner, calculators, zone);
        Object selector = spawnerIface.getMethod("getSelector").invoke(spawner);
        Class<?> selectorIface = Class.forName("com.cobblemon.mod.common.api.spawning.selection.SpawningSelector", true, cl);
        var getProbabilities = selectorIface.getMethod("getProbabilities", spawnerIface, String.class, java.util.List.class);
        StringBuilder out = new StringBuilder();
        out.append("positions ").append(((java.util.List<?>) positions).size());
        // the markers CobblemonBridge put on those positions, tallied — the thing a district entry matches against
        java.util.Map<String, Integer> markers = new java.util.TreeMap<>();
        for (Object position : (java.util.List<?>) positions) {
            @SuppressWarnings("unchecked")
            java.util.Set<String> set = (java.util.Set<String>) position.getClass().getMethod("getMarkers").invoke(position);
            for (String marker : set)
                markers.merge(marker, 1, Integer::sum);
        }
        out.append(" markers ").append(markers);
        for (String bucket : new String[] { "common", "uncommon", "rare", "ultra-rare" }) {
            @SuppressWarnings("unchecked")
            java.util.Map<Object, Float> probabilities = (java.util.Map<Object, Float>) getProbabilities.invoke(selector, spawner, bucket, positions);
            java.util.Map<String, Float> byName = new java.util.LinkedHashMap<>();
            for (var e : probabilities.entrySet()) {
                Object name = e.getKey().getClass().getMethod("getName").invoke(e.getKey());
                String key = ((net.minecraft.network.chat.Component) name).getString();
                byName.merge(key, e.getValue(), Float::sum);
            }
            var sorted = new java.util.ArrayList<>(byName.entrySet());
            sorted.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
            out.append('\n').append(bucket).append(": ");
            if (sorted.isEmpty())
                out.append("(nothing can spawn here)");
            for (int i = 0; i < Math.min(24, sorted.size()); i++)
                out.append(i > 0 ? ", " : "").append(sorted.get(i).getKey()).append(' ')
                        .append(String.format("%.1f%%", sorted.get(i).getValue()));
        }
        return out.toString();
    }

    private static void surveyBiomes(MinecraftServer server, ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            CityWorldMod.LOGGER.warn("SURVEY biomes: this dimension is not CityWorld's");
            return;
        }
        // bind the context (see findBiome): a source asked before any chunk exists answers one biome everywhere
        server.submit(() -> level.getChunk(0, 0, ChunkStatus.FULL, true)).join();
        var ctx = cw.getContext(level);
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        long seed = level.getSeed();
        int size = Integer.getInteger("cityworld.probe.size", 4096), px = Integer.getInteger("cityworld.probe.px", 16);
        String[] at = System.getProperty("cityworld.probe.at", "0,0").split(",");
        int x0 = Integer.parseInt(at[0].trim()) - size / 2, z0 = Integer.parseInt(at[1].trim()) - size / 2;
        int w = size / px;
        long started = System.nanoTime();
        @SuppressWarnings("unchecked")
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>[] grid = new net.minecraft.core.Holder[w * w];
        int[] ground = new int[w * w];
        double[] temp = new double[w * w];
        java.util.Map<String, Integer> census = new java.util.TreeMap<>();
        for (int pz = 0; pz < w; pz++)
            for (int pxi = 0; pxi < w; pxi++) {
                int x = x0 + pxi * px + px / 2, z = z0 + pz * px + px / 2;
                int g = ctx.getNaturalBlockY(x, z);
                ground[pz * w + pxi] = g;
                temp[pz * w + pxi] = ctx.getTemperature(x, z);
                var b = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x), net.minecraft.core.QuartPos.fromBlock(g + 8),
                        net.minecraft.core.QuartPos.fromBlock(z), sampler);
                grid[pz * w + pxi] = b;
                census.merge(biomeName(b), 1, Integer::sum);
            }
        long sampled = (System.nanoTime() - started) / 1_000_000;
        java.util.List<java.util.Map.Entry<String, Integer>> top = new java.util.ArrayList<>(census.entrySet());
        top.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder cs = new StringBuilder();
        for (var e : top)
            cs.append(e.getKey().replace("minecraft:", "")).append(' ').append(e.getValue() * 1000 / (w * w) / 10.0).append("% ");
        CityWorldMod.LOGGER.warn("SURVEY biomes: seed {}, {} blocks at {}/px ({} pixels) sampled in {} ms; census {}", seed, size, px,
                w * w, sampled, cs);

        // how wide a climate transition is: along every row and column, the run of pixels between the temperature
        // field leaving the cold band (< 0.35) and entering the hot band (>= 0.8), or back; in blocks
        java.util.Map<Integer, Integer> crossHist = new java.util.TreeMap<>();
        for (int pass = 0; pass < 2; pass++)
            for (int a = 0; a < w; a++) {
                int sinceCold = -1, sinceHot = -1;
                for (int b = 0; b < w; b++) {
                    double t = pass == 0 ? temp[a * w + b] : temp[b * w + a];
                    if (t < 0.35) {
                        if (sinceHot >= 0)
                            crossHist.merge(Math.min(2000, (b - sinceHot) * px / 100 * 100), 1, Integer::sum);
                        sinceHot = -1;
                        sinceCold = b;
                    } else if (t >= 0.8) {
                        if (sinceCold >= 0)
                            crossHist.merge(Math.min(2000, (b - sinceCold) * px / 100 * 100), 1, Integer::sum);
                        sinceCold = -1;
                        sinceHot = b;
                    }
                }
            }
        CityWorldMod.LOGGER.warn("SURVEY biomes: cold-to-hot crossings of the temperature field by width (blocks, 100s, 2000 = more) {}",
                crossHist);

        // hard seams: a snowy biome touching a hot one
        java.util.Map<String, Integer> seams = new java.util.TreeMap<>();
        java.util.Map<String, String> example = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> climb = new java.util.TreeMap<>(); // the ground step across the seam
        int seamPixels = 0;
        for (int pz = 0; pz < w; pz++)
            for (int pxi = 0; pxi < w; pxi++) {
                var here = grid[pz * w + pxi];
                float th = here.value().getBaseTemperature();
                for (int d = 0; d < 2; d++) {
                    int qx = pxi + (d == 0 ? 1 : 0), qz = pz + (d == 0 ? 0 : 1);
                    if (qx >= w || qz >= w)
                        continue;
                    var there = grid[qz * w + qx];
                    float tt = there.value().getBaseTemperature();
                    boolean hard = (th < 0.2f && tt > 0.9f) || (tt < 0.2f && th > 0.9f);
                    if (!hard)
                        continue;
                    seamPixels++;
                    String pair = th < tt ? biomeName(here) + " | " + biomeName(there) : biomeName(there) + " | " + biomeName(here);
                    seams.merge(pair, 1, Integer::sum);
                    int x = x0 + pxi * px + px / 2, z = z0 + pz * px + px / 2;
                    int rise = Math.abs(ground[pz * w + pxi] - ground[qz * w + qx]);
                    climb.merge(Math.min(60, rise / 10 * 10), 1, Integer::sum);
                    example.putIfAbsent(pair, "/tp " + x + " " + (ground[pz * w + pxi] + 2) + " " + z + " (ground " + ground[pz * w + pxi]
                            + " vs " + ground[qz * w + qx] + ", temp " + String.format("%.2f", temp[pz * w + pxi]) + " vs "
                            + String.format("%.2f", temp[qz * w + qx]) + ")");
                }
            }
        CityWorldMod.LOGGER.warn("SURVEY biomes: {} hard seams (snowy touching hot, {}-block pixels); ground step across them (blocks, 10s) {}",
                seamPixels, px, climb);
        java.util.List<java.util.Map.Entry<String, Integer>> pairs = new java.util.ArrayList<>(seams.entrySet());
        pairs.sort((a, b) -> b.getValue() - a.getValue());
        for (var e : pairs)
            CityWorldMod.LOGGER.warn("SURVEY biomes:   {} x{}  e.g. {}", e.getKey().replace("minecraft:", ""), e.getValue(), example.get(e.getKey()));

        // the picture: a stable colour per biome, keyed on vanilla's own temperature so cold reads blue-white and
        // hot reads red-yellow, with the name hashed into the hue's neighbourhood; sea darkened
        var img = new java.awt.image.BufferedImage(w, w, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int pz = 0; pz < w; pz++)
            for (int pxi = 0; pxi < w; pxi++) {
                var b = grid[pz * w + pxi];
                String name = biomeName(b);
                float t = Math.max(0f, Math.min(1.2f, b.value().getBaseTemperature()));
                float hue = 0.66f - t * 0.55f + ((name.hashCode() & 0xff) / 255f - 0.5f) * 0.08f; // blue (cold) -> red (hot)
                boolean water = name.contains("ocean") || name.contains("river");
                float sat = water ? 0.5f : 0.85f, bri = water ? 0.55f : 0.95f;
                img.setRGB(pxi, pz, java.awt.Color.HSBtoRGB(hue, sat, bri));
            }
        for (int pz = 0; pz < w; pz++) // seams in black
            for (int pxi = 0; pxi < w; pxi++) {
                float th = grid[pz * w + pxi].value().getBaseTemperature();
                for (int d = 0; d < 2; d++) {
                    int qx = pxi + (d == 0 ? 1 : 0), qz = pz + (d == 0 ? 0 : 1);
                    if (qx >= w || qz >= w)
                        continue;
                    float tt = grid[qz * w + qx].value().getBaseTemperature();
                    if ((th < 0.2f && tt > 0.9f) || (tt < 0.2f && th > 0.9f)) {
                        img.setRGB(pxi, pz, 0);
                        img.setRGB(qx, qz, 0);
                    }
                }
            }
        var g2 = img.createGraphics();
        g2.setColor(java.awt.Color.BLACK);
        g2.drawString("seed " + seed + "  " + size + " blocks, " + px + "/px, centre " + (x0 + size / 2) + "," + (z0 + size / 2), 6, 14);
        g2.dispose();
        try {
            var out = java.nio.file.Path.of("biomes-" + seed + "-" + System.getProperty("cityworld.probe.at", "0,0").replace(',', '_')
                    + "-" + size + ".png").toAbsolutePath();
            javax.imageio.ImageIO.write(img, "png", out.toFile());
            CityWorldMod.LOGGER.warn("SURVEY biomes: map {}, drawn in {} ms", out, (System.nanoTime() - started) / 1_000_000);
            // the temperature field itself, banded as the matrix buckets it (cold / temperate / warm / hot), with
            // the land tiers as brightness and sea darkened — the climate map behind the biome map
            var tm = new java.awt.image.BufferedImage(w, w, java.awt.image.BufferedImage.TYPE_INT_RGB);
            int sea = ctx.seaLevel, range = Math.max(1, ctx.landRange);
            for (int pz = 0; pz < w; pz++)
                for (int pxi = 0; pxi < w; pxi++) {
                    double t = temp[pz * w + pxi];
                    int g = ground[pz * w + pxi];
                    float hue = t < 0.35 ? 0.62f : t < 0.6 ? 0.38f : t < 0.8 ? 0.13f : 0.0f;
                    int above = g - sea;
                    float bri = g < sea ? 0.45f : above <= range * 15 / 100 ? 0.95f : above <= range * 45 / 100 ? 0.8f
                            : above <= range * 72 / 100 ? 0.65f : 0.5f;
                    tm.setRGB(pxi, pz, java.awt.Color.HSBtoRGB(hue, g < sea ? 0.35f : 0.75f, bri));
                }
            var t2 = tm.createGraphics();
            t2.setColor(java.awt.Color.BLACK);
            t2.drawString("temperature bands: blue cold <0.35, green temperate, yellow warm, red hot >=0.8; darker = higher land / sea", 6, 14);
            t2.dispose();
            var tout = java.nio.file.Path.of("temp-" + seed + "-" + System.getProperty("cityworld.probe.at", "0,0").replace(',', '_')
                    + "-" + size + ".png").toAbsolutePath();
            javax.imageio.ImageIO.write(tm, "png", tout.toFile());
            CityWorldMod.LOGGER.warn("SURVEY biomes: temperature map {}", tout);
            // and the grid itself, one line a pixel: x,z,ground,temperature,humidity,biome — for scripts/biome_seams.py
            var cout = java.nio.file.Path.of("biomes-" + seed + "-" + System.getProperty("cityworld.probe.at", "0,0").replace(',', '_')
                    + "-" + size + ".csv").toAbsolutePath();
            try (var writer = java.nio.file.Files.newBufferedWriter(cout)) {
                writer.write("x,z,ground,temperature,humidity,biome\n");
                for (int pz = 0; pz < w; pz++)
                    for (int pxi = 0; pxi < w; pxi++) {
                        int x = x0 + pxi * px + px / 2, z = z0 + pz * px + px / 2;
                        writer.write(x + "," + z + "," + ground[pz * w + pxi] + "," + String.format("%.6f", temp[pz * w + pxi]) + ","
                                + String.format("%.6f", ctx.getHumidity(x, z)) + "," + biomeName(grid[pz * w + pxi]) + "\n");
                    }
            }
            CityWorldMod.LOGGER.warn("SURVEY biomes: grid {}", cout);
        } catch (java.io.IOException e) {
            CityWorldMod.LOGGER.warn("SURVEY biomes: could not write the map", e);
        }
    }

    private static String biomeName(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> b) {
        return b.unwrapKey().map(k -> k.identifier().toString()).orElse("?");
    }

    /**
     * {@code -Dcityworld.probe=survey:harbour}: every river mouth within {@code -Dcityworld.probe.size} blocks
     * (default 6000), with the district its platmap was planned as (a harbour district is industrial) and its nature.
     */
    private static void surveyHarbour(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)
                || !(cw.getContext(level).shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal shape)
                || shape.rivers() == null) {
            CityWorldMod.LOGGER.warn("SURVEY harbour: this dimension has no rivers");
            return;
        }
        var ctx = cw.getContext(level);
        var net = shape.rivers();
        int size = Integer.getInteger("cityworld.probe.size", 6000), cell = me.daddychurchill.CityWorld.worldgen.RiverNetwork.CELL;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.Map<String, Integer> byContext = new java.util.TreeMap<>();
        for (int cx = -size / cell; cx <= size / cell; cx++)
            for (int cz = -size / cell; cz <= size / cell; cz++) {
                Long spring = net.spring(cx, cz);
                if (spring == null)
                    continue;
                var c = net.course(spring);
                if (c.end() != me.daddychurchill.CityWorld.worldgen.RiverNetwork.End.SEA)
                    continue;
                double[] m = net.place(c.nodes().get(c.nodes().size() - 1));
                int chunkX = (int) Math.floor(m[0]) >> 4, chunkZ = (int) Math.floor(m[1]) >> 4;
                var pm = ctx.getPlatMap(chunkX, chunkZ);
                if (!seen.add(((long) pm.originX << 32) ^ (pm.originZ & 0xffffffffL)))
                    continue;
                String name = pm.context == null ? "none" : pm.context.getClass().getSimpleName();
                byContext.merge(name, 1, Integer::sum);
                CityWorldMod.LOGGER.warn("SURVEY harbour: mouth at {} {} — platmap {},{} is {} (nature {}%) — /tp {} 90 {}",
                        (int) m[0], (int) m[1], pm.originX, pm.originZ, name, Math.round(pm.getNaturePercent() * 100),
                        (int) m[0], (int) m[1]);
            }
        CityWorldMod.LOGGER.warn("SURVEY harbour: mouth platmaps by district {}", byContext);
    }

    /**
     * {@code -Dcityworld.probe=survey:treasure}: the falls within {@code -Dcityworld.probe.size} blocks (default 6000)
     * of the origin whose hollow hides the chest of buried treasure, with the chest's block — and how many falls
     * hide anything at all. Reads the network only; no chunk is generated.
     */
    private static void surveyTreasure(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)
                || !(cw.getContext(level).shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal shape)
                || shape.rivers() == null) {
            CityWorldMod.LOGGER.warn("SURVEY treasure: this dimension has no rivers");
            return;
        }
        var net = shape.rivers();
        int size = Integer.getInteger("cityworld.probe.size", 6000), cell = me.daddychurchill.CityWorld.worldgen.RiverNetwork.CELL;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.Map<Integer, Integer> finds = new java.util.TreeMap<>();
        int chests = 0, falls = 0;
        for (int cx = -size / cell; cx <= size / cell; cx++)
            for (int cz = -size / cell; cz <= size / cell; cz++) {
                Long spring = net.spring(cx, cz);
                if (spring == null)
                    continue;
                var c = net.course(spring);
                for (int p = 0; p + 1 < c.plevel().length; p++) {
                    if (c.plevel()[p] - c.plevel()[p + 1] < 4)
                        continue;
                    int chunkX = (int) Math.floor(c.px()[p]) >> 4, chunkZ = (int) Math.floor(c.pz()[p]) >> 4;
                    for (int a = -1; a <= 1; a++)
                        for (int b = -1; b <= 1; b++) {
                            if (!seen.add(((long) (chunkX + a) << 32) ^ ((chunkZ + b) & 0xffffffffL)))
                                continue;
                            var rc = net.chunk(chunkX + a, chunkZ + b);
                            if (!rc.any())
                                continue;
                            boolean any = false;
                            for (int i = 0; i < 256; i++) {
                                if (rc.finds()[i] != 0 && !any) {
                                    any = true;
                                    falls++;
                                    finds.merge((int) rc.finds()[i], 1, Integer::sum);
                                }
                                if (rc.treasure()[i]) {
                                    chests++;
                                    int x = ((chunkX + a) << 4) + (i >> 4), z = ((chunkZ + b) << 4) + (i & 15);
                                    CityWorldMod.LOGGER.warn("SURVEY treasure: chest at {} {} {} (water above at {}) — /tp {} {} {}",
                                            x, rc.hollow()[i * 2], z, rc.water()[i], x, rc.water()[i] + 2, z);
                                }
                            }
                        }
                }
            }
        CityWorldMod.LOGGER.warn("SURVEY treasure: {} chests; {} hollow chunks hiding something, by find {}", chests, falls, finds);
    }

    private static int rgb(int r, int g, int b) {
        return (Math.max(0, Math.min(255, r)) << 16) | (Math.max(0, Math.min(255, g)) << 8) | Math.max(0, Math.min(255, b));
    }

    /** {@link HeightInfo}'s five sample columns: the centre, then the four corners. */
    private static int ox(int k) {
        return new int[] { 8, 0, 15, 0, 15 }[k];
    }

    private static int oz(int k) {
        return new int[] { 8, 0, 0, 15, 15 }[k];
    }

    private void run(MinecraftServer server) {
        try {
            String spec = System.getProperty(PROPERTY).trim();
            // -Dcityworld.probe.dim=minecraft:the_nether probes another dimension (default: the overworld).
            String dim = System.getProperty("cityworld.probe.dim");
            ServerLevel level = dim == null ? server.overworld()
                    : server.getLevel(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.DIMENSION,
                            net.minecraft.resources.Identifier.parse(dim)));
            if (level == null)
                throw new IllegalArgumentException("cityworld.probe.dim " + dim + " is not a loaded dimension");
            CityWorldMod.LOGGER.warn("PROBE: dimension {} generator {}", level.dimension().identifier(),
                    level.getChunkSource().getGenerator().getClass().getSimpleName());
            int cx, cz;
            if (spec.startsWith("survey:end")) {
                surveyEnd(level);
                return;
            }
            if (spec.startsWith("survey:harbour")) {
                surveyHarbour(level);
                return;
            }
            if (spec.startsWith("survey:treasure")) {
                surveyTreasure(level);
                return;
            }
            if (spec.startsWith("survey:rivers")) {
                surveyRivers(level);
                return;
            }
            if (spec.startsWith("survey:cobblemon")) {
                surveyCobblemon(server, level);
                return;
            }
            if (spec.startsWith("survey:biomes")) {
                surveyBiomes(server, level);
                return;
            }
            if (spec.startsWith("survey:sites")) {
                surveySites(level);
                return;
            }
            if (spec.startsWith("survey:themes")) {
                surveyThemes(level);
                return;
            }
            if (spec.startsWith("survey:zones")) {
                surveyZones(level);
                return;
            }
            if (spec.startsWith("survey:parking")) { // 8.0: car parks, drives and highway decks by road kind
                me.daddychurchill.CityWorld.worldgen.ParkingSurvey.run(level);
                return;
            }
            if (spec.startsWith("survey:roads")) {
                surveyRoads(level);
                return;
            }
            if (spec.startsWith("find:chasm")) {
                findChasm(level);
                return;
            }
            if (spec.startsWith("survey:seas")) {
                // -Dcityworld.probe=survey:seas[:blocks]: the share of CityWorld's own land that is under water for
                // a run of cities.oceans.seas values, read from the terrain's height function over a square that many
                // blocks each way (4096), every 16th column. Nothing generated; rivers and the deep oceans aside.
                int r = spec.length() > "survey:seas:".length() ? Integer.parseInt(spec.substring("survey:seas:".length())) : 4096;
                var g = (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator();
                var ctx = g.getContext(level);
                if (!(ctx.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal n)) {
                    CityWorldMod.LOGGER.warn("SURVEY seas: not CityWorld's own land");
                    return;
                }
                double[] values = { 1.0, 0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.3, 0.2, 0.1, 0.0 };
                int sea = ctx.seaLevel;
                StringBuilder out = new StringBuilder();
                for (double v : values) {
                    long wet = 0, all = 0;
                    double lift = n.seaLiftFor(v);
                    for (int x = -r; x < r; x += 16)
                        for (int z = -r; z < r; z += 16) {
                            all++;
                            if (n.naturalY(ctx, x, z, lift) < sea)
                                wet++;
                        }
                    out.append(String.format(java.util.Locale.ROOT, " %.1f=%.1f%%", v, 100.0 * wet / all));
                }
                CityWorldMod.LOGGER.warn("SURVEY seas (water share by cities.oceans.seas, {} blocks each way):{}", r, out);
                return;
            }
            if (spec.startsWith("survey:rigs")) {
                // -Dcityworld.probe=survey:rigs[:platmaps]: oil rigs planned over a square of platmaps, against how many
                // of its chunks lie in a 7.0 ocean — plans only, nothing generated
                int r = spec.length() > "survey:rigs:".length() ? Integer.parseInt(spec.substring("survey:rigs:".length())) : 25;
                var g = (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator();
                var ctx = g.getContext(level);
                int rigs = 0, ocean = 0, chunks = 0, rigsInOcean = 0;
                for (int px = -r; px < r; px++)
                    for (int pz = -r; pz < r; pz++) {
                        var map = ctx.getPlatMap(px * 10, pz * 10);
                        for (int dx = 0; dx < 10; dx++)
                            for (int dz = 0; dz < 10; dz++) {
                                int rx = map.originX + dx, rz = map.originZ + dz;
                                chunks++;
                                boolean sea = ctx.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal n
                                        && n.hasOceans() && n.oceanAt(rx * 16 + 8, rz * 16 + 8) > 0;
                                if (sea)
                                    ocean++;
                                if (map.getMapLot(rx, rz) instanceof me.daddychurchill.CityWorld.Plats.Nature.OilPlatformLot) {
                                    rigs++;
                                    if (sea)
                                        rigsInOcean++;
                                }
                            }
                    }
                CityWorldMod.LOGGER.warn("SURVEY rigs: {} chunks, {} in 7.0 oceans; {} rigs, {} of them in those oceans", chunks, ocean,
                        rigs, rigsInOcean);
                return;
            }
            if (spec.startsWith("survey:gaps")) { // the highways across the gaps between towns (worldgen/GapSurvey)
                me.daddychurchill.CityWorld.worldgen.GapSurvey.run(level, spec);
                return;
            }
            if (spec.startsWith("survey:country")) { // the railways of CityWorld's own land (worldgen/CountrySurvey)
                me.daddychurchill.CityWorld.worldgen.CountrySurvey.run(level, spec);
                return;
            }
            if (spec.startsWith("survey:rails")) { // the railways (worldgen/RailwaySurvey)
                me.daddychurchill.CityWorld.worldgen.RailwaySurvey.run(level, spec);
                return;
            }
            if (spec.startsWith("survey:highways")) {
                surveyHighways(level);
                return;
            }
            if (spec.startsWith("survey:buildings")) {
                // -Dcityworld.probe=survey:buildings[:platmaps]: every building kind from data the plan places over
                // a square of platmaps, against the platmaps of each district; the nearest few of each, for a look.
                int r = spec.length() > "survey:buildings:".length() ? Integer.parseInt(spec.substring("survey:buildings:".length())) : 20;
                var g = (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator();
                var ctx = g.getContext(level);
                java.util.TreeMap<String, Integer> byKind = new java.util.TreeMap<>(), platmapsByDistrict = new java.util.TreeMap<>();
                java.util.TreeMap<String, java.util.List<String>> where = new java.util.TreeMap<>();
                java.util.TreeMap<String, java.util.TreeMap<String, Integer>> lines = new java.util.TreeMap<>();
                for (int ring = 0; ring < r; ring++)
                    for (int px = -ring; px <= ring; px++)
                        for (int pz = -ring; pz <= ring; pz++) {
                            if (Math.max(Math.abs(px), Math.abs(pz)) != ring)
                                continue;
                            var map = ctx.getPlatMap(px * 10, pz * 10);
                            platmapsByDistrict.merge(String.valueOf(me.daddychurchill.CityWorld.Support.Palettes.districtOf(map)), 1, Integer::sum);
                            // overhead lines (7.4): a district's plain straight road chunks, and those with a line
                            String dname = String.valueOf(me.daddychurchill.CityWorld.Support.Palettes.districtOf(map));
                            for (int lx = 0; lx < 10; lx++)
                                for (int lz = 0; lz < 10; lz++) {
                                    String kind = me.daddychurchill.CityWorld.Plats.RoadLot.utilityLineSurvey(ctx, map, lx, lz);
                                    if (kind != null)
                                        lines.computeIfAbsent(dname, k -> new java.util.TreeMap<>()).merge(kind, 1, Integer::sum);
                                }
                            // an airship along one of its streets (cities.lots.streetAirships)
                            int[] ship = me.daddychurchill.CityWorld.Plats.RoadLot.streetAirship(ctx, map,
                                    ctx.getSettings().cities.lots().streetAirships());
                            if (ship != null) {
                                byKind.merge("street airship", 1, Integer::sum);
                                var list = where.computeIfAbsent("street airship", k -> new java.util.ArrayList<>());
                                if (list.size() < 8)
                                    list.add((map.originX + ship[0]) + "," + (map.originZ + ship[1]) + (ship[2] == 1 ? " west-east" : " north-south")
                                            + " in " + me.daddychurchill.CityWorld.Support.Palettes.districtOf(map));
                            }
                            for (int dx = 0; dx < 10; dx++)
                                for (int dz = 0; dz < 10; dz++)
                                    if (map.getLot(dx, dz) instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot d) {
                                        String id = d.entry().id();
                                        byKind.merge(id, 1, Integer::sum);
                                        var list = where.computeIfAbsent(id, k -> new java.util.ArrayList<>());
                                        if (list.size() < 8)
                                            list.add((map.originX + dx) + "," + (map.originZ + dz) + " " + d.describe() + " in "
                                                    + me.daddychurchill.CityWorld.Support.Palettes.districtOf(map));
                                    } else if (map.getLot(dx, dz) instanceof me.daddychurchill.CityWorld.Plats.Urban.PyramidLot d) {
                                        String id = d.entry().id();
                                        byKind.merge(id, 1, Integer::sum);
                                        var list = where.computeIfAbsent(id, k -> new java.util.ArrayList<>());
                                        if (d.describe().contains("chunk 1,1 of")) // one line a pyramid, widest first
                                            list.add((d.describe().contains("of 2x2") ? "~" : "") + (map.originX + dx) + ","
                                                    + (map.originZ + dz) + " " + d.describe() + " in "
                                                    + me.daddychurchill.CityWorld.Support.Palettes.districtOf(map));
                                    }
                        }
                CityWorldMod.LOGGER.warn("SURVEY buildings over {}x{} platmaps (kinds on: {}) — platmaps by district: {}", 2 * r - 1,
                        2 * r - 1, ctx.buildingKinds, platmapsByDistrict);
                CityWorldMod.LOGGER.warn("SURVEY buildings: chunks by kind {}", byKind);
                CityWorldMod.LOGGER.warn("SURVEY buildings: road chunks by district (line = carries an overhead line) {}", lines);
                // the districts as a map, a row of platmaps a line (north first), for choosing where to measure
                for (int pz = -Math.min(r - 1, 6); pz <= Math.min(r - 1, 6); pz++) {
                    StringBuilder row = new StringBuilder();
                    for (int px = -Math.min(r - 1, 6); px <= Math.min(r - 1, 6); px++)
                        row.append(String.format("%-13s", me.daddychurchill.CityWorld.Support.Palettes
                                .districtOf(ctx.getPlatMap(px * 10, pz * 10))));
                    CityWorldMod.LOGGER.warn("SURVEY districts pz {}: {}", String.format("%3d", pz), row);
                }
                for (var e : where.entrySet())
                    for (String at : e.getValue())
                        CityWorldMod.LOGGER.warn("SURVEY buildings: {} at chunk {}", e.getKey(), at);
                return;
            }
            if (spec.startsWith("survey:schematics")) {
                // -Dcityworld.probe=survey:schematics[:platmaps]: every schematic the plan places over a square of
                // platmaps, by family folder and name, against how many platmaps each context planned — plans only.
                // Why: "midwich never spawns" (owner, 2026-11-11) is a siting question (a 4×4 has ONE road-free site
                // in a platmap, the centre block), and the only honest answer is a count.
                int r = spec.length() > "survey:schematics:".length() ? Integer.parseInt(spec.substring("survey:schematics:".length())) : 20;
                var g = (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator) level.getChunkSource().getGenerator();
                var ctx = g.getContext(level);
                java.util.TreeMap<String, Integer> chunksByClip = new java.util.TreeMap<>(), platmapsByContext = new java.util.TreeMap<>();
                java.util.Map<String, Integer> footprint = new java.util.HashMap<>();
                java.util.TreeMap<String, java.util.TreeMap<String, Integer>> biomesByLimited = new java.util.TreeMap<>();
                for (int px = -r; px < r; px++)
                    for (int pz = -r; pz < r; pz++) {
                        var map = ctx.getPlatMap(px * 10, pz * 10);
                        platmapsByContext.merge(map.context.getClass().getSimpleName(), 1, Integer::sum);
                        if (map.isBuildableLots(3, 3, 4, 4)) // the one road-free 4×4 site: is its ground flat?
                            platmapsByContext.merge(map.context.getClass().getSimpleName() + ".flatCentre", 1, Integer::sum);
                        for (int dx = 0; dx < 10; dx++)
                            for (int dz = 0; dz < 10; dz++)
                                if (map.getLot(dx, dz) instanceof me.daddychurchill.CityWorld.Clipboard.ClipboardLot cl) {
                                    var clip = cl.getClip();
                                    String key = map.context.getClass().getSimpleName() + " " + clip.name;
                                    chunksByClip.merge(key, 1, Integer::sum);
                                    footprint.put(key, clip.chunkX * clip.chunkZ);
                                    if (!clip.biomes.isAny()) { // a Biome: line: which biomes did its chunks land in?
                                        var biome = ctx.buildingBiomeAt(map.originX + dx, map.originZ + dz);
                                        String id = biome == null ? "(none)"
                                                : biome.unwrapKey().map(k -> k.identifier().toString()).orElse("(none)");
                                        biomesByLimited.computeIfAbsent(key + " [Biome: " + clip.biomes + "]",
                                                k -> new java.util.TreeMap<>()).merge(id, 1, Integer::sum);
                                    }
                                }
                    }
                CityWorldMod.LOGGER.warn("SURVEY schematics over {}x{} platmaps — platmaps by context: {}", 2 * r, 2 * r, platmapsByContext);
                for (var e : chunksByClip.entrySet())
                    CityWorldMod.LOGGER.warn("SURVEY schematics: {} = {} placed ({} chunks of {} each)", e.getKey(),
                            e.getValue() / footprint.get(e.getKey()), e.getValue(), footprint.get(e.getKey()));
                for (var e : biomesByLimited.entrySet())
                    CityWorldMod.LOGGER.warn("SURVEY schematics: {} chunks by biome {}", e.getKey(), e.getValue());
                return;
            }
            if (spec.startsWith("find:biome:")) {
                String id = spec.substring("find:biome:".length());
                int[] found = findBiome(server, level, id);
                if (found == null)
                    throw new IllegalStateException("no " + id + " in the scanned area — see the census above; "
                            + "a feature of a biome that never generates is not a missing feature");
                cx = found[0];
                cz = found[1];
                CityWorldMod.LOGGER.warn("PROBE: nearest {} is chunk {}, {}", id, cx, cz);
            } else if (spec.startsWith("find:highway")) {
                // -Dcityworld.probe=find:highway[:n] — the middle of the n-th highway out of the cells around the origin
                var links = highwayLinks(level);
                // find:highway:n:start — its first gate instead of its middle
                String[] parts = spec.split(":");
                int n = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
                if (links.isEmpty() || n >= links.size())
                    throw new IllegalStateException("no highway " + n + " (there are " + links.size() + ")");
                var link = links.get(n);
                int mid = parts.length > 3 && parts[3].equals("start") ? 0 : link.x().length / 2;
                if (parts.length > 3 && (parts[3].equals("tunnel") || parts[3].equals("bridge"))) {
                    // the middle of the longest run of that kind
                    int best = -1, bestLen = 0;
                    for (int k = 0; k < link.x().length; ) {
                        if (!link.kind()[k].name().equalsIgnoreCase(parts[3])) {
                            k++;
                            continue;
                        }
                        int e = k;
                        while (e < link.x().length && link.kind()[e] == link.kind()[k])
                            e++;
                        if (e - k > bestLen) {
                            bestLen = e - k;
                            best = (k + e) / 2;
                        }
                        k = e;
                    }
                    if (best >= 0)
                        mid = best;
                }
                CityWorldMod.LOGGER.warn("PROBE: highway {} sample {} at {}, {} deck y{}", n, mid, (int) link.x()[mid],
                        (int) link.z()[mid], link.y()[mid]);
                StringBuilder around = new StringBuilder();
                for (int k = Math.max(0, mid - 24); k < Math.min(link.x().length, mid + 24); k += 2)
                    around.append(String.format("%d:(%d,%d)y%d%s ", k, (int) link.x()[k], (int) link.z()[k], link.y()[k],
                            link.kind()[k].name().charAt(0)));
                CityWorldMod.LOGGER.warn("PROBE: highway {} around: {}", n, around);
                cx = Math.floorDiv((int) link.x()[mid], 16);
                cz = Math.floorDiv((int) link.z()[mid], 16);
                CityWorldMod.LOGGER.warn("PROBE: highway {} middle is chunk {}, {}", n, cx, cz);
            } else if (spec.startsWith("find:structure:")) {
                // -Dcityworld.probe=find:structure:minecraft:bastion_remnant — the nearest start of that structure
                // in the probed dimension, with where its pieces sit against the city's street level.
                int[] found = findStructure(server, level, spec.substring("find:structure:".length()));
                if (found == null)
                    throw new IllegalStateException("no " + spec + " found within 100 chunks of the origin");
                cx = found[0];
                cz = found[1];
            } else if (spec.startsWith("find:")) {
                // -Dcityworld.probe=find:ParkLot — the nearest chunk (by platmap ring) planned as that lot class.
                int[] found = findLot(level, spec.substring(5));
                CityWorldMod.LOGGER.warn("PROBE: mall sites {}", me.daddychurchill.CityWorld.Plats.Urban.Mall.sites());
                if (found == null)
                    throw new IllegalStateException("no " + spec.substring(5) + " planned within 20 platmaps of the origin");
                cx = found[0];
                cz = found[1];
                CityWorldMod.LOGGER.warn("PROBE: nearest {} is chunk {}, {}", spec.substring(5), cx, cz);
            } else {
                String[] parts = spec.split(",");
                cx = Integer.parseInt(parts[0].trim());
                cz = Integer.parseInt(parts[1].trim());
            }
            // -Dcityworld.probe.radius=N: generate every chunk within N of the target, one at a time, logging each
            // before it starts — a chunk whose generation never returns is then named by the last line logged.
            int sweep = Integer.getInteger("cityworld.probe.radius", 0);
            if (Boolean.getBoolean("cityworld.probe.forecast")
                    && level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator pcw) {
                for (var f : pcw.forecast().startsAt(cx, cz))
                    CityWorldMod.LOGGER.warn("FORECAST pre-sweep: chunk {},{} {} box {} x{}", cx, cz, f.getStructure(), f.getBoundingBox(), f.getPieces().size());
            }
            for (int ring = 1; ring <= sweep; ring++)
                for (int dx = -ring; dx <= ring; dx++)
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                            continue;
                        int sx = cx + dx, sz = cz + dz;
                        CityWorldMod.LOGGER.warn("PROBE sweep: generating chunk {}, {}", sx, sz);
                        server.submit(() -> level.getChunk(sx, sz, ChunkStatus.FULL, true)).join();
                    }
            // SPIKE -Dcityworld.probe.forecast=true: for every swept chunk, compute what vanilla WILL place there
            // (StructureForecast) and compare with what the chunk actually carries. Same boxes = the planner can
            // know a structure's real footprint before any chunk exists.
            if (Boolean.getBoolean("cityworld.probe.forecast")
                    && level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator fcw) {
                int match = 0, mismatch = 0, missing = 0, extra = 0, chunksWithStarts = 0;
                long nanos = 0, forecastNanos = 0; int forecasts = 0;
                var sets = fcw.structureState().possibleStructureSets();
                for (int dx = -sweep; dx <= sweep; dx++)
                    for (int dz = -sweep; dz <= sweep; dz++) {
                        int sx = cx + dx, sz = cz + dz;
                        ChunkAccess sc = server.submit(() -> level.getChunk(sx, sz, ChunkStatus.FULL, true)).join();
                        long t0 = System.nanoTime();
                        var forecast = fcw.forecast().startsAt(sx, sz);
                        long t1 = System.nanoTime();
                        nanos += t1 - t0;
                        if (!forecast.isEmpty()) { forecastNanos += t1 - t0; forecasts += forecast.size(); }
                        // what the chunk really carries, per structure of every set
                        java.util.Map<String, net.minecraft.world.level.levelgen.structure.StructureStart> actual = new java.util.HashMap<>();
                        for (var set : sets)
                            for (var entry : set.value().structures()) {
                                var st = level.structureManager().getStartForStructure(
                                        net.minecraft.core.SectionPos.bottomOf(sc), entry.structure().value(), sc);
                                if (st != null && st.isValid())
                                    actual.put(String.valueOf(entry.structure().unwrapKey().map(k -> k.identifier()).orElse(null)), st);
                            }
                        if (!actual.isEmpty()) chunksWithStarts++;
                        java.util.Set<String> seenIds = new java.util.HashSet<>();
                        for (var f : forecast) {
                            String id = String.valueOf(fcw.structureState().possibleStructureSets().stream()
                                    .flatMap(set -> set.value().structures().stream())
                                    .filter(e -> e.structure().value() == f.getStructure())
                                    .map(e -> e.structure().unwrapKey().map(k -> k.identifier()).orElse(null)).findFirst().orElse(null));
                            seenIds.add(id);
                            var a = actual.get(id);
                            if (a == null) { extra++; CityWorldMod.LOGGER.warn("FORECAST extra: chunk {},{} {} box {} ({} pieces) but chunk has no such start", sx, sz, id, f.getBoundingBox(), f.getPieces().size()); continue; }
                            boolean same = a.getBoundingBox().equals(f.getBoundingBox()) && a.getPieces().size() == f.getPieces().size();
                            if (same) {
                                for (int i = 0; i < a.getPieces().size() && same; i++)
                                    same = a.getPieces().get(i).getBoundingBox().equals(f.getPieces().get(i).getBoundingBox());
                            }
                            if (same) match++; else {
                                mismatch++;
                                CityWorldMod.LOGGER.warn("FORECAST MISMATCH: chunk {},{} {} forecast {} x{} vs actual {} x{}", sx, sz, id, f.getBoundingBox(), f.getPieces().size(), a.getBoundingBox(), a.getPieces().size());
                                for (int i = 0; i < Math.min(a.getPieces().size(), f.getPieces().size()); i++) {
                                    var pa = a.getPieces().get(i); var pf = f.getPieces().get(i);
                                    if (!pa.getBoundingBox().equals(pf.getBoundingBox())) {
                                        String proj = pf instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pp ? String.valueOf(pp.getElement().getProjection()) + " " + pp.getElement() : "n/a";
                                        CityWorldMod.LOGGER.warn("FORECAST   piece {} {} {}: forecast {} vs actual {}", i, pa.getClass().getSimpleName(), proj, pf.getBoundingBox(), pa.getBoundingBox());
                                    }
                                }
                                // is the forecast itself stable? compute it again right now
                                var again = fcw.forecast().startsAt(sx, sz);
                                for (var g : again) if (g.getStructure() == f.getStructure())
                                    CityWorldMod.LOGGER.warn("FORECAST   re-forecast now: {} x{} ({})", g.getBoundingBox(), g.getPieces().size(), g.getBoundingBox().equals(f.getBoundingBox()) ? "same as first forecast" : "DIFFERENT from first forecast");
                            }
                        }
                        for (var e : actual.entrySet())
                            if (!seenIds.contains(e.getKey())) { missing++; CityWorldMod.LOGGER.warn("FORECAST missing: chunk {},{} has {} box {} that the forecast did not predict", sx, sz, e.getKey(), e.getValue().getBoundingBox()); }
                    }
                int n = (2 * sweep + 1) * (2 * sweep + 1);
                CityWorldMod.LOGGER.warn("FORECAST: {} chunks, {} with real starts: match {}, mismatch {}, missing {}, extra {}; total {} ms ({} us/chunk), {} forecast starts costing {} ms together",
                        n, chunksWithStarts, match, mismatch, missing, extra, nanos / 1_000_000, nanos / 1000 / Math.max(1, n), forecasts, forecastNanos / 1_000_000);
                CityWorldMod.LOGGER.warn("FORECAST: memo holds {} origins", fcw.forecast().size());
            }
            // -Dcityworld.probe.layers=<y1>..<y2>: what is on each layer of the swept region, top down. "What hangs
            // under the End's islands" and "what did a lot draw below the street" are both questions about height.
            String layers = System.getProperty("cityworld.probe.layers");
            if (sweep > 0 && layers != null) {
                int lo = Integer.parseInt(layers.split("\\.\\.")[0].trim()), hi = Integer.parseInt(layers.split("\\.\\.")[1].trim());
                for (int y = hi; y >= lo; y--) {
                    java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
                    for (int dx = -sweep; dx <= sweep; dx++)
                        for (int dz = -sweep; dz <= sweep; dz++) {
                            ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                            for (int x = 0; x < 16; x++)
                                for (int z = 0; z < 16; z++) {
                                    var state = c.getBlockState(new BlockPos(x, y, z));
                                    if (!state.isAir())
                                        tally.merge(state.getBlock().getName().getString(), 1, Integer::sum);
                                }
                        }
                    CityWorldMod.LOGGER.warn("PROBE layer y={}: {}", y, tally);
                }
            }
            // Plan against world, chunk by chunk: what each swept chunk was PLANNED as, and how much actually stands
            // above its street. "The map and F3 say city, the world says empty" is a disagreement between exactly
            // these two, and a tally of the whole sweep cannot show which chunks disagree.
            if (sweep > 0 && level.getChunkSource().getGenerator()
                    instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator planner) {
                var planContext = planner.getContext(level);
                for (int dz = -sweep; dz <= sweep; dz++) {
                    StringBuilder row = new StringBuilder();
                    for (int dx = -sweep; dx <= sweep; dx++) {
                        var lot = planContext.getPlatMap(cx + dx, cz + dz).getMapLot(cx + dx, cz + dz);
                        ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                        int above = 0;
                        for (int x = 0; x < 16; x++)
                            for (int z = 0; z < 16; z++)
                                for (int y = planContext.streetLevel + 2; y < planContext.streetLevel + 12; y++)
                                    if (!c.getBlockState(new BlockPos(x, y, z)).isAir())
                                        above++;
                        String name = lot == null ? "null" : lot.getClass().getSimpleName().replace("Lot", "");
                        row.append(String.format("%-14s", (name.length() > 9 ? name.substring(0, 9) : name) + ":" + above));
                    }
                    CityWorldMod.LOGGER.warn("PLANvWORLD z{} {}", cz + dz, row);
                }
            }
            // RESERVED vs USED. Reservation is analytic -- hasStructureChunkInRange answers PLACEMENT only
            // and deliberately ignores the biome predicate -- so a candidate chunk whose biome check later
            // fails reserves its whole clearance and stays blank forever. That is invisible in a lot map,
            // because a reserved chunk and genuinely wild land are both NatureLot. This counts it.
            if (sweep > 0 && level.getChunkSource().getGenerator()
                    instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator rplanner) {
                var rctx = rplanner.getContext(level);
                int resUsed = 0, resIdle = 0, freeUsed = 0, freeIdle = 0;
                for (int dz = -sweep; dz <= sweep; dz++)
                    for (int dx = -sweep; dx <= sweep; dx++) {
                        int rx = cx + dx, rz = cz + dz;
                        boolean reserved = rctx.isStructureReserved(rx, rz);
                        var rpos = new net.minecraft.world.level.ChunkPos(rx, rz);
                        boolean used = false;
                        for (var start : level.structureManager().startsForStructure(rpos, st2 -> true)) {
                            for (var piece : start.getPieces()) {
                                var pb = piece.getBoundingBox();
                                if (pb.maxX() >= rpos.getMinBlockX() && pb.minX() <= rpos.getMaxBlockX()
                                        && pb.maxZ() >= rpos.getMinBlockZ() && pb.minZ() <= rpos.getMaxBlockZ()) {
                                    used = true;
                                    break;
                                }
                            }
                            if (used)
                                break;
                        }
                        if (reserved && used) resUsed++;
                        else if (reserved) resIdle++;
                        else if (used) freeUsed++;
                        else freeIdle++;
                    }
                // WHICH structures sit in unreserved chunks, and WHY reserved chunks are empty. An
                // aggregate count cannot tell "correctly unreserved because it is underground" from
                // "the city could build on top of a village", nor "normal gap between houses" from
                // "clearance ring around the whole thing".
                java.util.Map<String, Integer> unreservedBy = new java.util.TreeMap<>();
                java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> surfaceBoxes =
                        new java.util.ArrayList<>();
                for (int dz = -sweep; dz <= sweep; dz++)
                    for (int dx = -sweep; dx <= sweep; dx++) {
                        var qpos = new net.minecraft.world.level.ChunkPos(cx + dx, cz + dz);
                        for (var start : level.structureManager().startsForStructure(qpos, st3 -> true)) {
                            boolean here = false;
                            for (var piece : start.getPieces()) {
                                var pb = piece.getBoundingBox();
                                if (pb.maxX() >= qpos.getMinBlockX() && pb.minX() <= qpos.getMaxBlockX()
                                        && pb.maxZ() >= qpos.getMinBlockZ() && pb.minZ() <= qpos.getMaxBlockZ()) {
                                    here = true;
                                    break;
                                }
                            }
                            if (!here)
                                continue;
                            String sid = String.valueOf(level.registryAccess()
                                    .lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                                    .getKey(start.getStructure()));
                            boolean surf = start.getStructure().step()
                                    == net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES;
                            if (surf)
                                surfaceBoxes.add(start.getBoundingBox());
                            if (!rctx.isStructureReserved(cx + dx, cz + dz))
                                unreservedBy.merge(sid + (surf ? " [SURFACE]" : " [underground]"), 1, Integer::sum);
                        }
                    }
                int idleInBox = 0, idleOutBox = 0, idleRing = 0, idleNeverPlaced = 0;
                for (int dz = -sweep; dz <= sweep; dz++)
                    for (int dx = -sweep; dx <= sweep; dx++) {
                        int qx = cx + dx, qz = cz + dz;
                        if (!rctx.isStructureReserved(qx, qz))
                            continue;
                        var qpos = new net.minecraft.world.level.ChunkPos(qx, qz);
                        boolean hasPiece = false;
                        for (var start : level.structureManager().startsForStructure(qpos, st4 -> true))
                            for (var piece : start.getPieces()) {
                                var pb = piece.getBoundingBox();
                                if (pb.maxX() >= qpos.getMinBlockX() && pb.minX() <= qpos.getMaxBlockX()
                                        && pb.maxZ() >= qpos.getMinBlockZ() && pb.minZ() <= qpos.getMaxBlockZ())
                                    hasPiece = true;
                            }
                        if (hasPiece)
                            continue;
                        boolean inBox = false;
                        for (var b : surfaceBoxes)
                            if (b.maxX() >= qpos.getMinBlockX() && b.minX() <= qpos.getMaxBlockX()
                                    && b.maxZ() >= qpos.getMinBlockZ() && b.minZ() <= qpos.getMaxBlockZ())
                                inBox = true;
                        if (inBox) {
                            idleInBox++;
                        } else {
                            // Outside every placed box. Two very different causes, and the fix differs:
                            // within clearance of a start that DID place is ring overhang (fixed by
                            // sizing the reservation to the structure); further away means only a
                            // CANDIDATE reserved it and the structure never placed there at all --
                            // hasStructureChunkInRange ignores the biome predicate (fixed by gating it).
                            int nearest = Integer.MAX_VALUE;
                            for (var b : surfaceBoxes) {
                                int bdx = Math.max(0, Math.max((b.minX() >> 4) - qx, qx - (b.maxX() >> 4)));
                                int bdz = Math.max(0, Math.max((b.minZ() >> 4) - qz, qz - (b.maxZ() >> 4)));
                                nearest = Math.min(nearest, Math.max(bdx, bdz));
                            }
                            if (nearest <= me.daddychurchill.CityWorld.worldgen.StructureReservations.DEFAULT_CLEARANCE)
                                idleRing++;
                            else
                                idleNeverPlaced++;
                            idleOutBox++;
                        }
                    }
                CityWorldMod.LOGGER.warn("PROBE reserve: empty-reserved split — {} INSIDE a surface start's box "
                        + "(gaps between pieces, vanilla has these too), {} OUTSIDE any box (clearance ring / "
                        + "candidates that never placed)", idleInBox, idleOutBox);
                CityWorldMod.LOGGER.warn("PROBE reserve: of those {} outside — {} are clearance RING around a start "
                        + "that did place (fix: size the reservation), {} were reserved by a candidate that NEVER "
                        + "placed (fix: gate on the biome predicate)", idleOutBox, idleRing, idleNeverPlaced);
                CityWorldMod.LOGGER.warn("PROBE reserve: unreserved chunks holding pieces, by structure: {}",
                        unreservedBy.isEmpty() ? "none" : unreservedBy);

                int rtotal = resUsed + resIdle + freeUsed + freeIdle;
                CityWorldMod.LOGGER.warn(
                        "PROBE reserve: {} chunks swept | reserved {} (with pieces {}, EMPTY {}) | unreserved {} (with pieces {})",
                        rtotal, resUsed + resIdle, resUsed, resIdle, freeUsed + freeIdle, freeUsed);
                if (resUsed + resIdle > 0)
                    CityWorldMod.LOGGER.warn("PROBE reserve: {}% of reserved chunks never receive a structure piece",
                            Math.round(100.0 * resIdle / (resUsed + resIdle)));
                // ⚠ Only a SURFACE structure being unreserved is a fault. StructureReservations
                // filters out non-surface sets on purpose (reachesTheSurface), and carveForStructures
                // handles those instead -- measured 2026-09-22, all 17 unreserved piece-bearing chunks
                // around a desert village were minecraft:ancient_city, which is underground_decoration
                // and correctly unreserved. An earlier version of this line shouted about them.
                long freeSurface = unreservedBy.entrySet().stream()
                        .filter(e -> e.getKey().endsWith("[SURFACE]")).mapToInt(java.util.Map.Entry::getValue).sum();
                if (freeSurface > 0)
                    CityWorldMod.LOGGER.warn("PROBE reserve: !! {} chunks hold SURFACE structure pieces but were "
                            + "NOT reserved -- the city could plan on top of them", freeSurface);
                else if (freeUsed > 0)
                    CityWorldMod.LOGGER.warn("PROBE reserve: {} unreserved chunks hold pieces, all underground "
                            + "(correct: they are filtered out deliberately)", freeUsed);
            }

            if (sweep > 0) {
                CityWorldMod.LOGGER.warn("PROBE sweep: all chunks within {} of ({}, {}) generated", sweep, cx, cz);
                // What each biome's ground actually IS: the top solid block of every column, keyed by the biome
                // there. A biome whose signature block never appears is generating with someone else's ground.
                java.util.Map<String, java.util.Map<String, Integer>> byBiome = new java.util.TreeMap<>();
                for (int dx = -sweep; dx <= sweep; dx += 2)
                    for (int dz = -sweep; dz <= sweep; dz += 2) {
                        ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                        for (int x = 0; x < 16; x += 2)
                            for (int z = 0; z < 16; z += 2) {
                                int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
                                // A roofed dimension (the Nether) hides its floor: WORLD_SURFACE is the
                                // bedrock ceiling, and scanning down from it finds the netherrack UNDER the
                                // roof (measured: crimson forest reading 23,702 netherrack and no nylium).
                                // Scan UP from the world floor for the first solid block with air above it.
                                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                                var state = level.getBlockState(new BlockPos(wx, top, wz));
                                if (state.is(net.minecraft.world.level.block.Blocks.BEDROCK)) {
                                    int roof = top;
                                    top = -1;
                                    for (int y = level.getMinY() + 1; y < roof - 1; y++) {
                                        var here = level.getBlockState(new BlockPos(wx, y, wz));
                                        if (here.isAir() || here.is(net.minecraft.world.level.block.Blocks.BEDROCK))
                                            continue;
                                        if (level.getBlockState(new BlockPos(wx, y + 1, wz)).isAir()
                                                && level.getBlockState(new BlockPos(wx, y + 2, wz)).isAir()) {
                                            top = y;
                                            state = here;
                                            break;
                                        }
                                    }
                                    if (top < 0)
                                        continue;
                                }
                                String biome = level.getBiome(new BlockPos(wx, top, wz)).unwrapKey()
                                        .map(k -> k.identifier().getPath()).orElse("?");
                                byBiome.computeIfAbsent(biome, k -> new java.util.TreeMap<>())
                                        .merge(state.getBlock().getName().getString(), 1, Integer::sum);
                            }
                    }
                byBiome.forEach((biome, blocks) -> CityWorldMod.LOGGER.warn("PROBE ground: {} -> {}", biome, blocks));
                // Blocks across the WHOLE swept area. A 3x3 region sits in ONE biome, so it can never witness
                // another biome's features — "zero" then means "wrong place", not "broken" (that mistake was
                // made three times in one session, 2026-09-16).
                java.util.Map<String, Integer> swept = new java.util.TreeMap<>();
                for (int dx = -sweep; dx <= sweep; dx += 2)
                    for (int dz = -sweep; dz <= sweep; dz += 2) {
                        ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                        for (int x = 0; x < 16; x++)
                            for (int z = 0; z < 16; z++)
                                for (int y = level.getMinY() + 1; y < level.getMaxY(); y++) {
                                    var st2 = c.getBlockState(new BlockPos(c.getPos().getMinBlockX() + x, y,
                                            c.getPos().getMinBlockZ() + z));
                                    if (!st2.isAir())
                                        swept.merge(st2.getBlock().getName().getString(), 1, Integer::sum);
                                }
                    }
                CityWorldMod.LOGGER.warn("PROBE swept blocks: {}", swept);

                // HEADROOM: the tallest unbroken run of air in each column, bucketed. This is the direct
                // measure of "can a feature that needs N blocks of open height actually stand here" —
                // BoP's large_rose_quartz wants 9-21. A block tally cannot answer that: fewer solid blocks
                // can mean wider caves OR taller ones, and today a -2.4% netherrack reading came with no
                // change in pillars at all. Measure the quantity the feature actually tests.
                java.util.Map<Integer, Integer> headroom = new java.util.TreeMap<>();
                int tall = 0, columns = 0;
                for (int dx = -sweep; dx <= sweep; dx += 2)
                    for (int dz = -sweep; dz <= sweep; dz += 2) {
                        ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                        for (int x = 0; x < 16; x += 2)
                            for (int z = 0; z < 16; z += 2) {
                                int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
                                int run = 0, best = 0;
                                // Stop at the surface: open sky is not headroom, it is outdoors.
                                int ceiling = level.getHeight(
                                        net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz);
                                for (int y = level.getMinY() + 1; y < ceiling; y++) {
                                    if (c.getBlockState(new BlockPos(wx, y, wz)).isAir())
                                        best = Math.max(best, ++run);
                                    else
                                        run = 0;
                                }
                                columns++;
                                headroom.merge((best / 4) * 4, 1, Integer::sum);
                                if (best >= 9)
                                    tall++;
                            }
                    }
                CityWorldMod.LOGGER.warn("PROBE cave headroom (tallest air run per column, {} columns): {}",
                        columns, headroom);
                CityWorldMod.LOGGER.warn("PROBE cave headroom: {} columns ({}%) have 9+ blocks — the bar "
                        + "large_rose_quartz has to clear", tall, columns == 0 ? 0 : (tall * 100 / columns));

                // -Dcityworld.probe.where=<block_id,...>: WHERE a block is, not just how many. A feature can
                // generate in bulk and still be invisible if every one is enclosed (634 willow vines, none with
                // sky above). Block IDS, not display names: JAVA_TOOL_OPTIONS splits its value on whitespace,
                // so "Willow Vine" kills the JVM with "Unrecognized option: Vine".
                for (String want : System.getProperty("cityworld.probe.where", "").split(",")) {
                    if (want.isBlank())
                        continue;
                    String id = want.trim();
                    java.util.Map<Integer, Integer> bands = new java.util.TreeMap<>();
                    java.util.Map<String, Integer> above = new java.util.TreeMap<>(), below = new java.util.TreeMap<>();
                    int open = 0, covered = 0;
                    for (int dx = -sweep; dx <= sweep; dx += 2)
                        for (int dz = -sweep; dz <= sweep; dz += 2) {
                            ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                            for (int x = 0; x < 16; x++)
                                for (int z = 0; z < 16; z++)
                                    for (int y = level.getMinY() + 1; y < level.getMaxY() - 1; y++) {
                                        int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
                                        // Either form matches: "crimson_nylium" or "minecraft:crimson_nylium".
                                        // This compared the PATH ALONE against whatever was passed, so a
                                        // namespaced id — the obvious reading of "block ids" above, and the
                                        // only form that can name a modded block unambiguously — matched
                                        // nothing and reported a confident zero. That cost three runs and one
                                        // wrong claim to the owner about a feature that was generating fine
                                        // (2026-09-16); a diagnostic that answers "none" when it means "I did
                                        // not understand the question" is worse than no diagnostic at all.
                                        var blockKey = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                                .getKey(c.getBlockState(new BlockPos(wx, y, wz)).getBlock());
                                        if (!blockKey.getPath().equalsIgnoreCase(id)
                                                && !blockKey.toString().equalsIgnoreCase(id))
                                            continue;
                                        bands.merge((y / 8) * 8, 1, Integer::sum);
                                        above.merge(c.getBlockState(new BlockPos(wx, y + 1, wz)).getBlock()
                                                .getName().getString(), 1, Integer::sum);
                                        below.merge(c.getBlockState(new BlockPos(wx, y - 1, wz)).getBlock()
                                                .getName().getString(), 1, Integer::sum);
                                        boolean clear = true;
                                        for (int up = y + 1; up < Math.min(y + 25, level.getMaxY()); up++)
                                            if (!c.getBlockState(new BlockPos(wx, up, wz)).isAir()) {
                                                clear = false;
                                                break;
                                            }
                                        if (clear)
                                            open++;
                                        else
                                            covered++;
                                    }
                        }
                    CityWorldMod.LOGGER.warn("PROBE where {}: y-bands {} | open sky above: {}, covered: {}", id, bands, open, covered);
                    CityWorldMod.LOGGER.warn("PROBE where {}: directly above {}", id, above);
                    CityWorldMod.LOGGER.warn("PROBE where {}: directly below {}", id, below);
                }
            }
            CityWorldMod.LOGGER.warn("PROBE: forcing chunks around ({}, {})", cx, cz);
            // the ring first so the target's decoration has proper neighbours
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int fx = cx + dx, fz = cz + dz;
                    server.submit(() -> level.getChunk(fx, fz, ChunkStatus.FULL, true)).join();
                }
            ChunkAccess chunk = server.submit(() -> level.getChunk(cx, cz, ChunkStatus.FULL, true)).join();
            CityWorldMod.LOGGER.warn("PROBE: chunk ready, dumping interior columns y 60..80");
            for (int x = 0; x < 16; x++) {
                StringBuilder row = new StringBuilder();
                for (int z = 0; z < 16; z++) {
                    // per column: first non-air ABOVE 65 and whether 66..72 holds anything besides air
                    int solidTop = -1;
                    int contents = 0;
                    for (int y = 66; y <= 78; y++) {
                        var state = chunk.getBlockState(new BlockPos(x, y, z));
                        if (!state.isAir()) {
                            contents++;
                            if (solidTop < 0)
                                solidTop = y;
                        }
                    }
                    row.append(contents == 0 ? '.' : Character.forDigit(Math.min(contents, 15), 16));
                }
                CityWorldMod.LOGGER.warn("PROBE row x={}: {}", x, row);
            }
            // name the blocks on the floor band y 67..69 that are NOT structure (sample list)
            for (int y = 66; y <= 76; y++) {
                java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        var state = chunk.getBlockState(new BlockPos(x, y, z));
                        if (!state.isAir())
                            tally.merge(state.getBlock().getName().getString(), 1, Integer::sum);
                    }
                CityWorldMod.LOGGER.warn("PROBE y={}: {}", y, tally);
            }
            // Whole-height picture of the 3x3 region: which blocks, and which biomes at the surface.
            java.util.Map<String, Integer> blocks = new java.util.TreeMap<>();
            java.util.Map<String, Integer> biomes = new java.util.TreeMap<>();
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    ChunkAccess c = level.getChunk(cx + dx, cz + dz);
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
                            for (int y = level.getMinY(); y < level.getMaxY(); y++) {
                                var state = c.getBlockState(new BlockPos(wx, y, wz));
                                if (!state.isAir())
                                    blocks.merge(state.getBlock().getName().getString(), 1, Integer::sum);
                            }
                            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz);
                            biomes.merge(level.getBiome(new BlockPos(wx, top, wz)).unwrapKey()
                                    .map(k -> k.identifier().toString()).orElse("?"), 1, Integer::sum);
                        }
                }
            CityWorldMod.LOGGER.warn("PROBE region blocks: {}", blocks);
            CityWorldMod.LOGGER.warn("PROBE region surface biomes: {}", biomes);
            // Climate at scale, no chunk generation: percentiles of the two axes a CityWorld biome source
            // classifies on, and the biome split its classify() would give over ~12 km.
            if (level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw
                    && cw.getBiomeSource() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldBiomes source) {
                var context = cw.getContext(level);
                int n = 0, side = 384;
                double[] temps = new double[side * side], humids = new double[side * side];
                java.util.Map<String, Integer> split = new java.util.TreeMap<>();
                for (int i = 0; i < side; i++)
                    for (int j = 0; j < side; j++) {
                        int wx = (i - side / 2) * 32, wz = (j - side / 2) * 32;
                        double t = context.getTemperature(wx, wz), h = context.getHumidity(wx, wz);
                        temps[n] = t;
                        humids[n++] = h;
                        split.merge(source.classify(context, 70, t, h, false).unwrapKey()
                                .map(k -> k.identifier().toString()).orElse("?"), 1, Integer::sum);
                    }
                java.util.Arrays.sort(temps);
                java.util.Arrays.sort(humids);
                java.util.function.Function<double[], String> pct = a -> String.format("p5=%.3f p25=%.3f p50=%.3f p75=%.3f p95=%.3f",
                        a[a.length * 5 / 100], a[a.length / 4], a[a.length / 2], a[a.length * 3 / 4], a[a.length * 95 / 100]);
                CityWorldMod.LOGGER.warn("PROBE climate temperature: {}", pct.apply(temps));
                CityWorldMod.LOGGER.warn("PROBE climate humidity: {}", pct.apply(humids));
                CityWorldMod.LOGGER.warn("PROBE climate biome split ({} samples): {}", n, split);
            }
        } catch (Throwable t) {
            CityWorldMod.LOGGER.error("PROBE failed", t);
        } finally {
            // This used to call server.halt(false). It does not any more, and must not again:
            // CurseForge rejected 5.7.0 and 5.8.0 with "Please remove any function that shuts the
            // Minecraft server down" (2026-09-16). The call only ever ran behind -Dcityworld.probe,
            // but a reviewer greps the shipped bytecode, not the flag that guards it — and they are
            // right to: a worldgen mod has no business being able to stop someone's server.
            // The probe now just stops; whoever started it ends the run (scripts kill the process
            // group — never a pkill pattern, see CLAUDE.md).
            CityWorldMod.LOGGER.warn("PROBE complete — the server is still running; stop it yourself.");
        }
    }
}
