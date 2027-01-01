package me.daddychurchill.CityWorld.selftest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle;
import me.daddychurchill.CityWorld.BuildInfo;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.worldgen.CityWorldBiomes;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/**
 * Headless verification that CityWorld still generates cities on this Minecraft version.
 *
 * <p>Minecraft now ships quarterly, so CityWorld is maintained against several versions at once and
 * playtesting each one by hand does not scale. This harness is the automated half of that: it proves
 * the generator is installed, that the planning brain runs, that the decoration pass writes real
 * buildings, and that sign text survives — the checks that used to be done by flying around a world.
 *
 * <p><b>Dormant unless asked for.</b> It only runs when {@code -Dcityworld.selftest=true} is set, so
 * players never pay for it. Use {@code ./gradlew runSelfTest}, or {@code scripts/selftest.sh} to run
 * it across every supported version and compare them.
 *
 * <p><b>This ships in the release jar, deliberately — do not strip it out.</b> Two reasons. It must
 * test <em>the artifact players actually get</em>; excluding it would mean verifying a different jar
 * from the one shipped, which undermines the point of having it. And it is a known quantity from
 * 5.1.0 onward, so a reviewer diffing a later version sees it as pre-existing rather than something
 * newly slipped in.
 *
 * <p><b>It cannot stop the server, and must never be able to again.</b> This harness used to finish by
 * calling {@code MinecraftServer#halt}, and CurseForge rejected 5.7.0 and 5.8.0 over it: "Please
 * remove any function that shuts the Minecraft server down" (2026-09-16). The call was dormant behind
 * a launch flag and could not fire in normal play — but a dormant code path, switched on by a flag,
 * that ends in a server shutdown is exactly the shape a backdoor has, and a reviewer greps the shipped
 * bytecode rather than the flag guarding it. Ending the run now belongs to scripts/selftest.sh, which
 * waits for the "SELFTEST: complete" line and then kills the run's process group.
 *
 * <p><b>What makes it cross-version useful.</b> Planning never touches the block registry, so for a
 * fixed seed the plan is a pure function of the seed and must be <em>identical</em> on every
 * Minecraft version. The harness hashes it, and {@code scripts/selftest.sh} fails the run if two
 * versions disagree. Materials are deliberately excluded from that hash: those legitimately differ
 * as newer versions add blocks to the palettes' tags, and are reported separately.
 */
public final class CityWorldSelfTest {

    /** Set {@code -Dcityworld.selftest=true} to run. Absent for players. */
    public static final String ENABLE_PROPERTY = "cityworld.selftest";

    /**
     * Fixed seed for the plan sweep, so the hash is comparable across versions and machines. It is
     * deliberately independent of the world's own seed — only the read-back checks need a real world.
     */
    private static final long PLAN_SEED = 8675309L;

    /** Chunk radius of the plan sweep. 150 gives ~961 platmaps per style: broad, and about a minute. */
    private static final int PLAN_RADIUS = 150;

    /** Styles swept. The three headline ones; enough to exercise every context and provider switch. */
    private static final WorldStyle[] STYLES = { WorldStyle.MODERN, WorldStyle.APOCALYPSE, WorldStyle.CLASSIC };

    /** Chunk radius surveyed in the real world. 6 -> 169 chunks: enough to reach a city from spawn. */
    private static final int CHUNK_SURVEY_RADIUS = 6;
    /** How far to hunt for farm chunks, and how many to read back; spawn is city, so farms are not near. */
    private static final int FARM_SEARCH_RADIUS = 80;
    /** How many platmaps out from spawn to look for an airship to generate and read back. */
    private static final int AIRSHIP_SEARCH_PLATMAPS = 20;
    /** A half holding fewer concrete blocks than this did not draw its part of the envelope. */
    private static final int AIRSHIP_MIN_CONCRETE = 200;
    /** The control car stencil is ~450 cells; fewer than this and it did not place. */
    private static final int AIRSHIP_MIN_CAR = 300;
    private static final int FARM_CHUNKS = 24;

    /** A built chunk should contain at least this many non-air blocks, else decoration did nothing. */
    private static final int MIN_BUILT_BLOCKS = 200;

    /**
     * Half-width, in blocks, of the biome sweep — ±2048 stepping 64 is 4,225 columns over 4km. Wide
     * because the cave pool is deliberately patchy (cells up to 176 blocks at 4%); it costs no chunk
     * generation, only noise.
     */
    private static final int BIOME_SWEEP_BLOCKS = 2048;
    private static final int BIOME_SWEEP_STEP = 64;

    /** Sampled well above any terrain, so it is always the surface classification. */
    private static final int BIOME_SWEEP_SURFACE_Y = 96;

    /**
     * The wide-coverage sweep: ±4km at 32-block steps, so 66,049 samples. Fine enough that "a few blocks
     * wide" shows up as fragmentation rather than being stepped straight over.
     */
    private static final int WIDE_BLOCKS = 4096;
    private static final int WIDE_STEP = 32;

    /** Depths sampled per column — one in each of the cave pool's Y bands. */
    private static final int[] BIOME_SWEEP_DEPTHS = { -56, -32, 0, 32 };

    /**
     * How far out to look for a chunk the trial-chamber placement claims. Spacing is 34 chunks, so 40
     * is comfortably more than one grid cell in every direction.
     */
    private static final int STRUCTURE_SCAN_CHUNKS = 40;

    /** Cap on how many claimed chunks are actually generated — each one is real worldgen. */
    private static final int STRUCTURE_SCAN_CANDIDATES = 8;

    /**
     * How far to look for an ancient city. Spacing is 24 chunks but only the {@code deep_dark} patches
     * can host one, so the search has to cover many grid cells to find any at all — it is cheap,
     * because the filter runs before anything is generated.
     */
    private static final int ANCIENT_CITY_SCAN_CHUNKS = 256;

    /** How many confirmed ancient-city chunks to actually generate and measure. */
    private static final int ANCIENT_CITY_SAMPLES = 3;

    /** The structure's own {@code start_height} — an absolute Y, so the biome gate is asked there. */
    private static final int ANCIENT_CITY_START_Y = -27;

    /**
     * The floor of the deepest thing CityWorld hangs off street level — the park/roundabout
     * <b>cistern</b>, at {@code streetLevel - cisternDepth + 1} = {@code 64 - 16 + 1}. Sewers are
     * shallower ({@code y 57-62}), so the cistern is what an ancient city would reach first.
     *
     * <p>Mines are excluded deliberately: they go far deeper and are <em>expected</em> to run into a
     * deep-dark city — that reads as the miners having downed tools when they broke through, which is
     * the good version of this collision. A cistern opening into one does not.
     */
    private static final int CITYWORLD_SHALLOWEST_UNDERGROUND_FLOOR = 49;

    /**
     * How much of an ancient city's bounding box must be air for it to count as excavated rather than
     * entombed. Deliberately low — the box includes the city's own walls, floors and pillars, so even a
     * healthy one is mostly solid. Buried measured near zero; this only has to separate the two.
     */
    private static final int ANCIENT_CITY_MIN_AIR_PCT = 15;

    /** Block entities only a trial chamber places, so finding one proves pieces really landed. */
    private static final java.util.Set<String> TRIAL_CHAMBER_BLOCK_ENTITIES = java.util.Set.of(
            "minecraft:trial_spawner", "minecraft:vault");


    public static boolean enabled() {
        return Boolean.getBoolean(ENABLE_PROPERTY);
    }

    private final List<String> failures = new ArrayList<>();
    private final Map<String, String> report = new TreeMap<>();

    /** Zombies CityWorld finalised while generating, and spawns finalised as a JOCKEY inside one of those. */
    private final java.util.concurrent.atomic.AtomicInteger zombiesFinalised = new java.util.concurrent.atomic.AtomicInteger(),
            worldgenJockeys = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * Watches every finalised spawn from the first chunk on (the spawn area included): a JOCKEY one from inside
     * CityWorld's own spawning is a second spawn event a mod cannot tell from a live one, and SporeWithin hung the
     * server on it (issue #8). See {@code SpawnProvider.noJockey}.
     */
    @SubscribeEvent
    public void onFinalizeSpawn(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn event) {
        if (!StackWalker.getInstance().walk(f -> f.anyMatch(x -> x.getClassName().endsWith(".SpawnProvider"))))
            return;
        if (event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.JOCKEY)
            worldgenJockeys.incrementAndGet();
        else if (event.getEntity() instanceof net.minecraft.world.entity.monster.Zombie)
            zombiesFinalised.incrementAndGet();
    }

    /**
     * The world itself finalises too few zombies to show a one-in-four-hundred roll (one in a whole run), so the
     * check also puts {@link #JOCKEY_TRIES} zombie villagers through CityWorld's own finalise, on the live level at
     * chunk 0,0 (any chicken a jockey roll adds there is discarded). Proved on the old finalise (no group data):
     * 5 jockeys in 4000 on 1.21.11.
     */
    private static final int JOCKEY_TRIES = 4000;

    private void checkWorldgenJockeys(MinecraftServer server) {
        int inWorld = worldgenJockeys.get(), zombies = zombiesFinalised.get();
        server.submit(() -> {
            ServerLevel level = server.overworld();
            level.getChunk(0, 0);
            BlockPos at = new BlockPos(8, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8), 8);
            for (int i = 0; i < JOCKEY_TRIES; i++) {
                var zombie = net.minecraft.world.entity.EntityType.ZOMBIE_VILLAGER.create(level);
                if (zombie == null)
                    continue;
                zombie.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
                me.daddychurchill.CityWorld.Plugins.SpawnProvider.finalizeGenerated(zombie, level,
                        net.minecraft.world.entity.MobSpawnType.STRUCTURE);
            }
            level.getEntitiesOfClass(net.minecraft.world.entity.animal.Chicken.class,
                    new net.minecraft.world.phys.AABB(at).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
        }).join();
        int tried = worldgenJockeys.get() - inWorld;
        report.put("spawn.jockeys", inWorld + " jockey spawn(s) inside " + zombies + " zombie(s) CityWorld finalised"
                + " while generating; " + tried + " in " + JOCKEY_TRIES + " finalised by the check");
        CityWorldMod.LOGGER.info("SELFTEST: spawn.jockeys {}", report.get("spawn.jockeys"));
        if (worldgenJockeys.get() > 0)
            fail(worldgenJockeys.get() + " jockey spawn(s) finalised from inside CityWorld's worldgen spawning"
                    + " (a second FinalizeSpawnEvent a mod cannot tell from a live spawn: issue #8)");
    }

    @SubscribeEvent
    public void onStarted(ServerStartedEvent event) {
        if (!enabled())
            return;
        MinecraftServer server = event.getServer();
        // Off the server thread: the sweep runs for minutes and the 60s tick watchdog would
        // force-crash the server if this ran inline.
        Thread thread = new Thread(() -> runAll(server), "cityworld-selftest");
        thread.setDaemon(false);
        thread.start();
    }

    private void runAll(MinecraftServer server) {
        long started = System.currentTimeMillis();
        CityWorldMod.LOGGER.info("SELFTEST: starting on Minecraft {}",
                server.getServerVersion());
        try {
            checkGeneratorInstalled(server);
            checkBuildStamp();
            checkPermissionNodes();
            checkSettingsExport(server);
            checkSettingsDefaults();
            checkOvergrowthOff();
            checkBundledSchematics();
            checkWeightedSubstitutes();
            checkPalettesShipEmpty();
            checkDistrictMix();
            checkBuildingKinds();
            checkShopKinds();
            checkSkinStatues();
            checkWrapsAndBoulevards();
            checkBiomeThemes(server);
            checkOceans(server);
            checkHighways();
            checkCityFitAndReach();
            checkBiomeGroundTags(server);
            checkPlanning();
            checkPristineTwin();
            checkTwinDimension(server);
            checkNetherTwin();
            checkApocalypseDamage();
            checkRuinedNetherStem(server);
            checkEnd(server);
            checkFarmCrops();
            checkBiomeDepth(server);
            checkStructures(server);
            checkStructureChoices(server);
            checkStructureDefaults(server);
            checkPlacedSets(server);
            checkCobblemonSpawns(server);
            checkCobblemonLots(server);
            checkDecorationAndSigns(server);
            checkSubways(server);
            checkMalls(server);
            checkFarmPlanting(server);
            checkAirships(server);
            checkAirshipHeadings();
            checkVaultRegions();
            checkZones();
            checkRoadKinds(server);
            checkTautDeck();
            checkRailways();
            checkStations();
            checkCountryRail();
            checkCountryHighways();
            checkSpill();
            checkZooCatalog();
            checkFitOuts(server);
            checkFindables(server);
            checkLanguage(server);
            checkTiles();
            checkBuildingSign(server);
            checkWreck(server);
            checkVaultLootTiers(server);
            checkLinkedLoot(server);
            checkStyleLootTables(server);
            checkNotes(server);
            checkReservedSite(server); // last: it changes the plan (far from everything else checked)
            checkWorldgenJockeys(server);
            checkDirectLoad(server); // truly last: if it finds a deadlock the server thread never answers again
        } catch (Throwable t) {
            fail("harness threw: " + t);
            CityWorldMod.LOGGER.error("SELFTEST: harness threw", t);
        }
        report.put("durationMs", Long.toString(System.currentTimeMillis() - started));
        report.put("failures", Integer.toString(failures.size()));
        writeReport(server);

        if (failures.isEmpty()) {
            CityWorldMod.LOGGER.info("SELFTEST: PASS ({} checks recorded)", report.size());
        } else {
            CityWorldMod.LOGGER.error("SELFTEST: FAIL — {} problem(s):", failures.size());
            for (String f : failures)
                CityWorldMod.LOGGER.error("SELFTEST:   - {}", f);
        }
        // This used to call server.halt(false) so a CI run terminated instead of idling. It does not
        // any more, and must not again: CurseForge rejected 5.7.0 and 5.8.0 with "Please remove any
        // function that shuts the Minecraft server down" (2026-09-16). The call only ever ran behind
        // -Dcityworld.selftest=true, but a reviewer greps the shipped bytecode, not the flag that
        // guards it. Nothing in this jar may stop a server, dormant or not.
        //
        // scripts/selftest.sh waits for the line below and then kills the run's process group, so the
        // harness still terminates on its own — the difference is that the decision now lives in the
        // script that started the server rather than in code a player could ship.
        CityWorldMod.LOGGER.info("SELFTEST: complete — harness finished, server left running");
    }

    // ---- checks ---------------------------------------------------------------------------------

    /** The overworld must actually be ours — a silent fall back to vanilla is the scariest failure. */
    private void checkGeneratorInstalled(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        String generator = overworld.getChunkSource().getGenerator().getClass().getName();
        String biomeSource = overworld.getChunkSource().getGenerator().getBiomeSource().getClass().getName();
        report.put("overworld.generator", generator);
        report.put("overworld.biomeSource", biomeSource);
        report.put("overworld.seed", Long.toString(overworld.getSeed()));
        if (!generator.startsWith("me.daddychurchill.CityWorld"))
            fail("overworld generator is " + generator + ", not CityWorld's — check level-type");
        if (!biomeSource.startsWith("me.daddychurchill.CityWorld"))
            fail("overworld biome source is " + biomeSource + ", not CityWorld's");
    }

    private static ServerLevel level(MinecraftServer server) {
        return server.overworld();
    }

    /**
     * A biome tagged with a ground material actually gets that block.
     *
     * <p><b>A biome can be placed perfectly and still be invisible.</b> CityWorld lays its own surface
     * and never runs a biome's surface rules, so BoP's {@code gravel_beach} generated across a wide
     * shore — correct label, correct fog, correct mobs — on sand. The ground tags fix that, and this
     * asserts the mapping resolves, because a tag that fails to load degrades to "looks like vanilla
     * ground" rather than to an error.
     */
    private void checkBiomeGroundTags(MinecraftServer server) {
        var biomes = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        record Check(net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> tag,
                me.daddychurchill.CityWorld.compat.Material expected) { }
        // ⚠ Every ground tag, not a sample. An earlier version listed only gravel and sand, so the
        // podzol and mud tags went unchecked and the report read as though they had failed to load —
        // a check that covers half the thing it names is worse than no check, because its silence is
        // mistaken for a pass.
        var checks = List.of(
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_GRAVEL,
                        me.daddychurchill.CityWorld.compat.Material.GRAVEL),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_SAND,
                        me.daddychurchill.CityWorld.compat.Material.SAND),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_STONE,
                        me.daddychurchill.CityWorld.compat.Material.STONE),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_PODZOL,
                        me.daddychurchill.CityWorld.compat.Material.PODZOL),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_COARSE_DIRT,
                        me.daddychurchill.CityWorld.compat.Material.COARSE_DIRT),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_TERRACOTTA,
                        me.daddychurchill.CityWorld.compat.Material.TERRACOTTA),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_BASALT,
                        me.daddychurchill.CityWorld.compat.Material.SMOOTH_BASALT),
                new Check(me.daddychurchill.CityWorld.Support.BiomeSurface.GROUND_MUD,
                        me.daddychurchill.CityWorld.compat.Material.MUD));
        Map<String, String> mapped = new TreeMap<>();
        for (Check check : checks)
            biomes.get(check.tag()).ifPresent(set -> set.forEach(holder -> {
                // A data map entry outranks the tag by design — it can name a block the tag cannot —
                // so a biome carrying both is correct, not broken. Only the tag-only ones are asserted.
                if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.groundFor(holder) != null)
                    return;
                var key = holder.unwrapKey().orElse(null);
                var got = me.daddychurchill.CityWorld.Support.BiomeSurface.surface(holder, key);
                String id = key == null ? "?" : key.location().toString();
                mapped.put(id, got == null ? "null" : got.name());
                if (got != check.expected())
                    fail("biome " + id + " is tagged " + check.tag().location() + " but its ground resolves to "
                            + got + " — it will generate with the wrong surface block and look like plain ground");
            }));
        report.put("biome.groundTagged", mapped.toString());

        // The data map, which is the only route that can name a modded block. A conditioned entry for
        // an absent mod is correctly skipped, so this reports what resolved rather than asserting a
        // count — but an entry that resolves to the WRONG block is a bug worth failing on.
        Map<String, String> dataMapped = new TreeMap<>();
        for (var holder : biomes.listElements().toList()) {
            var ground = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.groundFor(holder);
            if (ground == null)
                continue;
            String id = holder.unwrapKey().map(k -> k.location().toString()).orElse("?");
            var got = me.daddychurchill.CityWorld.Support.BiomeSurface.surface(holder,
                    holder.unwrapKey().orElse(null));
            String want = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(ground.surface()).toString();
            dataMapped.put(id, want);
            if (got == null || got.getBlock() != ground.surface())
                fail("biome " + id + " has a ground data map entry for " + want
                        + " but resolves to " + got + " — the map is not reaching the surface pass");
        }
        report.put("biome.groundDataMap", dataMapped.size() + ": " + dataMapped);

        // Furniture: what each role resolves to, and whether the seats declare a facing offset. A role
        // that resolves empty is simply "no furniture mod installed" and is not a failure — but a seat
        // pool with NO offsets declared would mean every chair is placed on the default convention,
        // which is wrong for two of the three conventions actually measured in the wild.
        Map<String, Integer> roles = new TreeMap<>();
        for (var role : List.of("chair", "table", "sofa", "desk", "counter", "cabinet", "bookshelf",
                "sink", "toilet", "bath", "lamp", "bed", "floor_lamp", "shelf")) {
            var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    new net.minecraft.resources.ResourceLocation("cityworld", "furniture/" + role));
            int n = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(tag).size();
            if (n > 0)
                roles.put(role, n);
        }
        report.put("furniture.roles", roles.toString());
        if (!roles.isEmpty()) {
            int declared = 0, seats = 0;
            for (var role : List.of(me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.SOFA))
                for (var piece : me.daddychurchill.CityWorld.Support.MaterialTags.resolve(role)) {
                    seats++;
                    if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.isDeclared(piece))
                        declared++;
                }
            report.put("furniture.seatsWithOffset", declared + " of " + seats);
            if (seats > 0 && declared == 0)
                fail("furniture seats resolved (" + seats + ") but none declares a facing offset — every "
                        + "chair will be placed on the default convention, which is wrong for two of the "
                        + "three conventions measured across the two big furniture mods");

            // The non-seat oriented roles need offsets too — this was the playtested defect where
            // every kitchen set faced the wall and the toilet sat backwards: chair/sofa had offsets,
            // everything else silently defaulted to 0.
            int orientedDeclared = 0, orientedPieces = 0;
            for (var role : List.of(me.daddychurchill.CityWorld.Support.FurnitureTags.COUNTER,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.CABINET,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.SINK,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.TOILET,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.DRAWER,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.WARDROBE,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.BOOKSHELF))
                for (var piece : me.daddychurchill.CityWorld.Support.MaterialTags.resolve(role)) {
                    orientedPieces++;
                    if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.isDeclared(piece))
                        orientedDeclared++;
                }
            report.put("furniture.orientedWithOffset", orientedDeclared + " of " + orientedPieces);
            if (orientedPieces > 0 && orientedDeclared == 0)
                fail("oriented furniture resolved (" + orientedPieces + " counters/cabinets/sinks/toilets…) "
                        + "but none declares a facing offset — kitchens will face the wall again");

            // Two-part furniture: the Refurbished baths are bed-like. If the bath role resolves but
            // nothing is declared two-part, the data map has been lost or trimmed and baths go back
            // to being placed as a single orphaned half.
            int baths = 0, twoPart = 0;
            for (var piece : me.daddychurchill.CityWorld.Support.MaterialTags
                    .resolve(me.daddychurchill.CityWorld.Support.FurnitureTags.BATH)) {
                baths++;
                if (me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.partsFor(piece) == 2)
                    twoPart++;
            }
            report.put("furniture.twoPartBaths", twoPart + " of " + baths);
            if (baths > 0 && twoPart == 0)
                fail("baths resolved (" + baths + ") but none is declared two-part — they will be "
                        + "placed as single orphaned halves");

            // Multi-block pieces (Fantasy's Furniture: 2-tall chairs, 2×3 wardrobes, 2×2 beds): a
            // declared layout must match the block's own index property, else every cell after the
            // first would be written with a value the block cannot take and the piece would be a
            // row of origins. Bed-contract pieces (part/type by name) carry no index property.
            int multi = 0;
            List<String> badLayouts = new ArrayList<>();
            for (var role : List.of(me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.DESK,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.DRAWER,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.WARDROBE,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.BOOKSHELF,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.BED,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.CRATE,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.FLOOR_LAMP))
                for (var piece : me.daddychurchill.CityWorld.Support.MaterialTags.resolve(role)) {
                    var spec = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(piece);
                    if (!spec.multiBlock())
                        continue;
                    multi++;
                    var state = piece.getBlockState();
                    // a cell drawn in another block (7.4: a bed frame's mattress) is not one of the piece's own
                    var own = spec.cells().stream().filter(c -> c.block().isEmpty()).toList();
                    boolean byName = own.size() == 1 || own.stream().allMatch(c -> !c.props().isEmpty());
                    if (byName)
                        continue; // bed contract: part/type per cell, no index
                    boolean ok = false;
                    for (var property : state.getProperties())
                        if (property.getName().equals(spec.indexProperty())
                                && property.getPossibleValues().size() == own.size())
                            ok = true;
                    if (!ok)
                        badLayouts.add(blockId(piece));
                }
            report.put("furniture.multiBlock", multi + " pieces, " + badLayouts.size() + " mismatched");
            if (!badLayouts.isEmpty())
                fail("multi-block furniture whose layout does not match the block's index property: "
                        + badLayouts + " — the mod reshaped the piece; re-measure it in gen_furniture_tags.py");

            // Every Fantasy's Furniture SET installed must have been classified: the sets share one
            // block vocabulary, so a new set the generator was never run against should still land
            // its chair/sofa/bed/wardrobe in the pools — if it does not, the vocabulary changed.
            // The runtime scan (FurnitureSets) is the authority on what counts as a set, so a set
            // no tag file knows about is checked the same way; its notes surface anything skipped.
            var sets = new TreeMap<String, Integer>();
            for (var id : net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet())
                if (me.daddychurchill.CityWorld.Support.FurnitureSets.detected().contains(id.getNamespace()))
                    sets.merge(id.getNamespace(), 1, Integer::sum);
            report.put("furniture.setsDetected", me.daddychurchill.CityWorld.Support.FurnitureSets.detected().toString());
            report.put("furniture.setNotes", me.daddychurchill.CityWorld.Support.FurnitureSets.notes().toString());
            for (var set : sets.keySet()) {
                int inPools = 0;
                for (var role : List.of(me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR,
                        me.daddychurchill.CityWorld.Support.FurnitureTags.SOFA,
                        me.daddychurchill.CityWorld.Support.FurnitureTags.TABLE,
                        me.daddychurchill.CityWorld.Support.FurnitureTags.BED,
                        me.daddychurchill.CityWorld.Support.FurnitureTags.WARDROBE,
                        me.daddychurchill.CityWorld.Support.FurnitureTags.COUNTER))
                    for (var piece : me.daddychurchill.CityWorld.Support.MaterialTags.resolve(role))
                        if (blockId(piece).startsWith(set + ":"))
                            inPools++;
                report.put("furniture.set." + set, inPools + " pooled of " + sets.get(set) + " blocks");
                if (inPools < 6)
                    fail("furniture set " + set + " is installed but only " + inPools
                            + " of its pieces reached the role pools — see furniture.setNotes; the "
                            + "vocabulary resource or the runtime scan is not matching its block names");
            }
        }

        // The decoration pools carry vanilla seeds in our own resources, so they can NEVER legitimately
        // resolve empty — an empty pool means the tag file was discarded whole (the missing-required-
        // reference trap) and the accent pass is silently falling back.
        for (var pool : List.of(me.daddychurchill.CityWorld.Support.FurnitureTags.FLOOR_DECOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.SURFACE_DECOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.WALL_DECOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.HANGING_LIGHT,
                me.daddychurchill.CityWorld.Support.FurnitureTags.RUG_DECOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.DESK_DECOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.GRIM_FLOOR,
                me.daddychurchill.CityWorld.Support.FurnitureTags.GRIM_SURFACE,
                me.daddychurchill.CityWorld.Support.FurnitureTags.GRIM_WALL)) {
            int n = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(pool).size();
            report.put("decor." + pool.location().getPath(), String.valueOf(n));
            if (n == 0)
                fail("decor pool " + pool.location() + " resolved empty — it ships vanilla seeds, so "
                        + "empty means the whole tag file was discarded");
        }

        // A world with its working lights off puts them out at the block seams. The shipped unlit map must
        // load (a misnamed block in it drops the whole file, and every lantern goes on burning), and a block
        // with a lit property must go out with no entry at all.
        {
            var dark = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.unlit(
                    net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState());
            var lantern = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.unlit(
                    net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState());
            var candle = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.unlit(
                    net.minecraft.world.level.block.Blocks.CANDLE.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true));
            report.put("unlit", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(dark.getBlock()) + " / "
                    + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lantern.getBlock())
                    + " / candle emits " + candle.getLightEmission());
            if (dark.getLightEmission() != 0 || lantern.getLightEmission() != 0 || candle.getLightEmission() != 0)
                fail("lights-off still emits light (glowstone -> " + dark + ", lantern -> " + lantern + ", candle -> "
                        + candle + ") — data map cityworld:unlit did not load, or the lit rule did not apply");
        }

        // The fittings pools. The vanilla-seeded ones (doors, trapdoor, fence) can never legitimately be
        // empty — same trap as the decor pools; the mod-only ones (window, roof, street_lamp) are empty
        // on a bare server and full where Macaw's is installed (the mc26.2 dev mods folder), so their
        // sizes are reported, not asserted.
        for (var pool : List.of(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_DOOR,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_INTERIOR_DOOR,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_STORE_DOOR,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_INDUSTRIAL_DOOR,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_TRAPDOOR,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_FENCE,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_FARM_FENCE,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_SITE_FENCE)) {
            // (site_wire is mod-only and may be empty)
            int n = me.daddychurchill.CityWorld.Support.MaterialTags.resolve(pool).size();
            report.put("fittings." + pool.location().getPath(), String.valueOf(n));
            if (n == 0)
                fail("fittings pool " + pool.location() + " resolved empty — it ships vanilla seeds, so "
                        + "empty means the whole tag file was discarded");
        }
        for (var pool : List.of(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_WINDOW,
                me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_ROOF,
                me.daddychurchill.CityWorld.Support.MaterialTags.LIGHT_STREET_LAMP))
            report.put("fittings." + pool.location().getPath(),
                    String.valueOf(me.daddychurchill.CityWorld.Support.MaterialTags.resolve(pool).size()));

        // The checklist: modded biomes CityWorld gives its default ground to. A biome whose look comes
        // from grass colour or features (bog, snowblossom_grove) is right to be here; one whose look is
        // its surface block (a volcano, a desert) is not, and will read as ordinary grass until tagged.
        // CityWorld never runs a biome's surface rules, so this list cannot shrink on its own.
        java.util.List<String> untagged = new ArrayList<>();
        if (level(server).getChunkSource().getGenerator().getBiomeSource()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldClimateBiomeSource climate) {
            var bridge = climate.terraBlender();
            if (bridge != null)
                for (var holder : bridge.biomes()) {
                    if (!me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge.isModded(holder))
                        continue;
                    var key = holder.unwrapKey().orElse(null);
                    if (me.daddychurchill.CityWorld.Support.BiomeSurface.surface(holder, key) == null)
                        untagged.add(key == null ? "?" : key.location().getPath());
                }
        }
        java.util.Collections.sort(untagged);
        report.put("biome.groundDefault", untagged.size() + ": " + untagged);
    }

    /**
     * The permission nodes are declared to NeoForge and the handler knows them.
     *
     * <p><b>This is not a formality.</b> {@code PermissionAPI.getPermission} <em>throws</em>
     * {@code UnregisteredPermissionException} for a node the active handler has not seen — so if the
     * {@code PermissionGatherEvent.Nodes} subscription were ever dropped or misregistered, every
     * CityWorld command would fail the moment a player (not the console) ran it, while the console
     * kept working through the fallback path. That is a bug that hides from exactly the person most
     * likely to test it.
     */
    /**
     * {@code /cityexport} and the settings example write what the world really reads.
     *
     * <p>Before 6.13.1 the export always wrote the {@code default} entry, which neither the City preset
     * ({@code modern}) nor Apocalypse reads, and its hand-rolled JSON left out five whole groups and seven
     * {@code world} fields — an exported world lost its rivers, structure choices, vanilla land and roads.
     * This proves, for every shipped entry and for a value with every group off its default, that the
     * written JSON decodes back to the same settings; that the overworld's export lands on the entry the
     * overworld reads; and that the example folder holds all three entries.
     */
    /**
     * Every settings group has two defaults: the record its parent's codec falls back to when a preset names no such
     * group at all ({@code Roads.DEFAULT}'s {@code CarParks.DEFAULT}), and the per-field defaults its own codec
     * applies to a group that is present but sparse. They must agree, or a change to one reaches only half the
     * worlds: the car park odds were cut on the fields while the group default still said one in thirteen, and every
     * shipped preset (none names {@code carParks}) kept the old odds. Decode an empty object (fields' defaults all the
     * way down) and compare with {@code DEFAULT} (group defaults all the way down), reporting the paths that differ.
     */
    /**
     * Every bundled schematic loads with a real size. A Sponge v2 file read as 0×0×0 on the lines whose NBT API
     * answers an empty compound for a missing key (midwich.schem, 2026-11-11): it placed nowhere and pasted
     * nothing, and nothing said so.
     */
    private void checkBundledSchematics() {
        int clips = 0;
        List<String> empty = new ArrayList<>();
        for (var family : me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily.values())
            for (var clip : me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.family(family)) {
                clips++;
                if (clip.sizeX <= 0 || clip.sizeY <= 0 || clip.sizeZ <= 0)
                    empty.add(family + "/" + clip.name + " " + clip.sizeX + "x" + clip.sizeY + "x" + clip.sizeZ);
            }
        report.put("schematics.loaded", Integer.toString(clips));
        if (clips == 0)
            fail("bundled schematics: none loaded (index.txt?)");
        if (!empty.isEmpty())
            fail("bundled schematics with no size: " + empty);
    }

    private void checkSettingsDefaults() {
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CODEC;
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var fromEmpty = codec.parse(ops, new com.google.gson.JsonObject()).result().orElse(null);
        if (fromEmpty == null) {
            fail("settings defaults: an empty settings object does not decode");
            return;
        }
        var a = codec.encodeStart(ops, fromEmpty).result().orElse(null);
        var b = codec.encodeStart(ops, me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT).result()
                .orElse(null);
        List<String> diffs = new ArrayList<>();
        jsonDiff("", a, b, diffs);
        report.put("settings.defaultsAgree", diffs.isEmpty() ? "yes" : String.join("; ", diffs));
        if (!diffs.isEmpty())
            fail("settings defaults: a group's DEFAULT record disagrees with its fields' defaults at " + diffs);
    }

    /**
     * Issue #12: an Apocalypse world with overgrowth turned off grew moss and vines anyway, because the style forced it
     * on after the settings were read. From 7.4 it is the style's default (on, intensity 3), not forced.
     */
    private void checkOvergrowthOff() {
        var style = me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle.APOCALYPSE;
        var off = new me.daddychurchill.CityWorld.CityWorldSettings(style, java.util.Optional.empty(),
                me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT);
        boolean defaultOn = me.daddychurchill.CityWorld.CityWorldSettings.styleDefaults(style).overgrowth().enabled();
        report.put("settings.apocalypseOvergrowth", "off stays " + off.includeOvergrowth + ", style default " + defaultOn);
        if (off.includeOvergrowth || !defaultOn)
            fail("settings: Apocalypse overgrowth must be on by default and stay off when turned off (off stays "
                    + off.includeOvergrowth + ", default " + defaultOn + ")");
    }

    private static void jsonDiff(String path, com.google.gson.JsonElement a, com.google.gson.JsonElement b,
            List<String> out) {
        if (a != null && b != null && a.isJsonObject() && b.isJsonObject()) {
            java.util.Set<String> keys = new java.util.TreeSet<>();
            a.getAsJsonObject().keySet().forEach(keys::add);
            b.getAsJsonObject().keySet().forEach(keys::add);
            for (String k : keys)
                jsonDiff(path.isEmpty() ? k : path + "." + k, a.getAsJsonObject().get(k), b.getAsJsonObject().get(k), out);
        } else if (!java.util.Objects.equals(a, b))
            out.add(path + " (fields " + a + ", group " + b + ")");
    }

    private void checkSettingsExport(MinecraftServer server) {
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CODEC;
        var registry = server.registryAccess().lookupOrThrow(
                me.daddychurchill.CityWorld.worldgen.CityWorldRegistries.WORLD_SETTINGS);
        java.util.List<me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData> samples = new ArrayList<>();
        registry.listElements().forEach(h -> samples.add(h.value()));
        var base = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        samples.add(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData(base.features(), base.terrain(),
                base.spawns(), base.treasures(), base.world(), base.radius(), base.naming(), base.mobs(),
                base.overgrowth(), base.shops(), base.decay(),
                new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Caves(12, 4, 9, List.of(
                        new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CavePatch(
                                "minecraft:lush_caves", 64, 7, -40, 10))),
                new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Subways(false, false),
                new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures(
                        List.of("minecraft:villages"), List.of("minecraft:mineshafts"), java.util.Optional.of(true),
                        java.util.Optional.of(false)),
                new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities(true, 4096, 4, 2, 30, 0.2, 0.5, true),
                base.roads().withDriveOnLeft(true).withSkybridges(true)));
        int checked = 0;
        for (var data : samples) {
            String json = me.daddychurchill.CityWorld.worldgen.SettingsDatapack.toFullJson(data);
            var tree = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            var back = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, tree).result().orElse(null);
            if (!data.equals(back))
                fail("settings export does not round-trip: wrote " + json.length() + " chars, read back "
                        + (back == null ? "nothing (decode failed)" : "different settings"));
            for (String group : List.of("features", "terrain", "spawns", "treasures", "world", "radius", "naming",
                    "mobs", "overgrowth", "shops", "decay", "caves", "subways", "structures", "cities", "roads"))
                if (!tree.has(group))
                    fail("settings export leaves out the '" + group + "' group");
            checked++;
        }
        report.put("settingsExport.roundTrips", Integer.toString(checked));

        var gen = server.overworld().getChunkSource().getGenerator();
        if (gen instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
            String reads = cw.effectiveSettingsEntry();
            var target = me.daddychurchill.CityWorld.worldgen.SettingsDatapack.targetFor(reads, cw.effectiveStyle());
            report.put("settingsExport.overworld", reads + " -> " + target.id() + " for " + target.worldType());
            if (reads != null && !reads.equals(target.id()))
                fail("/cityexport would write " + target.id() + " but the overworld reads " + reads);
        }
        var inline = me.daddychurchill.CityWorld.worldgen.SettingsDatapack.targetFor(null,
                me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle.MODERN);
        if (!"cityworld:modern".equals(inline.id()) || !"cityworld:city".equals(inline.worldType()))
            fail("a Customize-made Modern world would export to " + inline.id() + " for " + inline.worldType());

        java.nio.file.Path example = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                .resolve("cityworld").resolve("settings-example").resolve("data").resolve("cityworld")
                .resolve("cityworld").resolve("world_settings");
        for (String entry : List.of("modern", "apocalypse", "default"))
            if (!java.nio.file.Files.exists(example.resolve(entry + ".json")))
                fail("the settings example has no " + entry + ".json (" + example + ")");
    }

    /**
     * The three shapes a {@code cityworld:substitute} value may take (6.14, GitHub issue #5): the object form, a bare
     * block id, and a bare weighted list — the last exactly as the player wrote it. A weighted pick must follow the
     * weights, be the same for the same position, and vary from block to block.
     */
    private void checkWeightedSubstitutes() {
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.Substitute.CODEC;
        java.util.function.Function<String, me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.Substitute> parse =
                text -> codec.parse(com.mojang.serialization.JsonOps.INSTANCE,
                        com.google.gson.JsonParser.parseString(text)).result().orElse(null);
        var object = parse.apply("{\"with\": \"minecraft:gold_block\", \"realms\": [\"overworld\"]}");
        var bare = parse.apply("\"minecraft:gold_block\"");
        var list = parse.apply("[{\"block\": \"minecraft:yellow_concrete\", \"weight\": 50},"
                + " {\"block\": \"minecraft:yellow_terracotta\", \"weight\": 30},"
                + " {\"block\": \"minecraft:yellow_wool\", \"weight\": 20}]");
        var objectList = parse.apply("{\"with\": [{\"block\": \"minecraft:stone\"},"
                + " {\"block\": \"minecraft:andesite\", \"weight\": 3}]}");
        var empty = parse.apply("[]");
        if (object == null || object.with().size() != 1 || !object.realms().equals(List.of("overworld")))
            fail("substitute: the object form did not decode");
        if (bare == null || bare.with().size() != 1 || !bare.realms().isEmpty())
            fail("substitute: a bare block id did not decode");
        if (list == null || list.with().size() != 3)
            fail("substitute: a bare weighted list did not decode");
        if (objectList == null || objectList.with().size() != 2 || objectList.with().get(0).weight() != 1)
            fail("substitute: a weighted list under 'with' did not decode (or a weight did not default to 1)");
        if (empty != null)
            fail("substitute: an empty list was accepted");
        if (list == null)
            return;

        java.util.Map<net.minecraft.world.level.block.Block, Integer> counts = new java.util.HashMap<>();
        int n = 0, differs = 0;
        net.minecraft.world.level.block.Block previous = null;
        for (int x = -50; x < 50; x++)
            for (int y = 60; y < 70; y++)
                for (int z = 0; z < 10; z++) {
                    var pos = new net.minecraft.core.BlockPos(x * 7, y, z * 13);
                    var picked = list.pick(pos);
                    if (picked != list.pick(new net.minecraft.core.BlockPos(x * 7, y, z * 13)))
                        fail("substitute: the same position picked two different blocks");
                    counts.merge(picked, 1, Integer::sum);
                    if (previous != null && picked != previous)
                        differs++;
                    previous = picked;
                    n++;
                }
        int[] want = { 50, 30, 20 };
        StringBuilder shares = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            var block = list.with().get(i).block();
            double share = 100.0 * counts.getOrDefault(block, 0) / n;
            shares.append(i == 0 ? "" : "/").append(String.format(java.util.Locale.ROOT, "%.1f", share));
            if (Math.abs(share - want[i]) > 3)
                fail("substitute: " + block + " took " + share + "% of " + n + " picks, its weight asks " + want[i] + "%");
        }
        report.put("substitute.weightedShares", shares + " of " + n + " (asked 50/30/20)");
        if (differs < n / 3)
            fail("substitute: neighbouring blocks rarely differ (" + differs + " changes in " + n + ")");
    }

    /**
     * Per-part palettes (Support/Palettes) ship EMPTY in every style: a filled one replaces what the seed would have
     * built, so a tag file that slipped into the jar would silently change every world's look. And an empty part must
     * hand the caller's block back unchanged.
     */
    /** The default settings without 7.0's deep oceans: what every world made before 7.0 plans with. */
    private static final me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData NO_OCEANS =
            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT.withCities(
                    me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT.cities().withOceans(
                            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Oceans.OFF));

    /**
     * A plan-only generator for the sweeps whose numbers are compared release to release (the plan hash, the farm
     * mix): without deep oceans, so a report from before 7.0 and one from after hash the same where nothing else
     * changed. {@link #checkOceans} covers the oceans themselves.
     */
    private static CityWorldGenerator planGenerator(WorldStyle style) {
        return new CityWorldGenerator(PLAN_SEED, 256, 63, style, -64, 320, java.util.Optional.empty(), NO_OCEANS);
    }

    /**
     * 7.0's deep oceans: the shipped world presets stamp a new world with them and an unstamped generator (a world
     * from before 7.0) answers no; the live world, made from the preset, has them and places vanilla's ocean
     * structure sets; and the plan itself has rare, deep basins where the same seed without them has land, which
     * the city keeps off.
     */
    private void checkOceans(MinecraftServer server) {
        // the stamp: every shipped world preset carries it, and a generator without it has no oceans
        int presets = 0, stamped = 0;
        var presetReg = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET);
        for (var ref : presetReg.listElements().toList()) {
            if (!ref.key().location().getNamespace().equals(CityWorldMod.MODID))
                continue;
            var stem = ref.value().createWorldDimensions().get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD);
            if (stem.isEmpty() || !(stem.get().generator()
                    instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
                continue;
            presets++;
            if (cw.oceansStamped())
                stamped++;
            else
                fail("world preset " + ref.key().location() + " does not stamp a new world made_with " + me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.MADE_WITH);
        }
        if (presets == 0)
            fail("no CityWorld world preset found to check for the made_with stamp");
        ServerLevel overworld = server.overworld();
        var live = overworld.getChunkSource().getGenerator();
        if (live instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
            var old = new me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator(cw.getBiomeSource(),
                    java.util.Optional.empty(), java.util.Optional.of("modern"), java.util.Optional.empty(),
                    java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
                    java.util.Optional.empty());
            if (old.oceansStamped())
                fail("a generator with no made_with stamp (a world made before 7.0) reads as made with 7");
            if (!cw.oceansStamped())
                fail("the self-test world, made from the city preset, is not stamped made_with 7");
            boolean monuments = overworld.getChunkSource().getGeneratorState().possibleStructureSets().stream()
                    .anyMatch(h -> h.unwrapKey().map(k -> k.location().toString().equals("minecraft:ocean_monuments"))
                            .orElse(false));
            if (!monuments)
                fail("a world with deep oceans does not place ocean monuments");
        }

        // the plan: rare deep basins on the plan seed, land there without them, no city on the water
        CityWorldGenerator on = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        CityWorldGenerator off = planGenerator(WorldStyle.MODERN);
        if (!(on.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal shape) || !shape.hasOceans()) {
            fail("the default settings give a Modern world no deep oceans");
            return;
        }
        if (off.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal n && n.hasOceans())
            fail("oceans off in the settings still gives a world deep oceans");
        int span = 8192, step = 128, cells = 0, ocean = 0, deepX = 0, deepZ = 0;
        boolean deepFound = false;
        for (int x = -span; x <= span; x += step)
            for (int z = -span; z <= span; z += step) {
                cells++;
                double t = shape.oceanAt(x, z);
                if (t > 0)
                    ocean++;
                if (!deepFound && t >= 1) {
                    deepFound = true;
                    deepX = x;
                    deepZ = z;
                }
            }
        double share = 100.0 * ocean / cells;
        if (share < 1 || share > 20)
            fail(String.format("deep oceans cover %.1f%% of the land on the plan seed — expected rare but present (1-20%%)", share));
        if (!deepFound) {
            fail("no column reaches full ocean depth within " + span + " blocks of the plan seed's origin");
            return;
        }
        int floor = on.getNaturalBlockY(deepX, deepZ), without = off.getNaturalBlockY(deepX, deepZ);
        int depth = on.getSettings().cities.oceans().depth();
        if (floor > on.seaLevel - depth + 12)
            fail("the deep ocean floor at " + deepX + "," + deepZ + " is y" + floor + " — expected about y"
                    + (on.seaLevel - depth));
        if (without <= floor)
            fail("the same column without oceans is no higher (y" + without + ") — the ocean did not lower the land");
        // the deep-ocean-only cave biomes (Alex's Caves' abyssal chasm) may own this column and no other kind
        if (!me.daddychurchill.CityWorld.worldgen.CaveRegions.underDeepOcean(on, floor))
            fail("the deep ocean floor at " + deepX + "," + deepZ + " (y" + floor + ") does not count as deep ocean for the "
                    + "cave pool — the abyssal chasm could never appear under it");
        if (me.daddychurchill.CityWorld.worldgen.CaveRegions.underDeepOcean(off, floor))
            fail("a world without 7.0's oceans counts as deep ocean for the cave pool — the abyssal chasm would cut into "
                    + "seas whose old chunks have none");
        if (me.daddychurchill.CityWorld.worldgen.CaveRegions.underDeepOcean(on, on.seaLevel + 1))
            fail("land counts as deep ocean for the cave pool — the abyssal chasm would open under dry land");
        PlatMap map = on.getPlatMap(deepX >> 4, deepZ >> 4);
        String context = map.context == null ? "null" : map.context.getClass().getSimpleName();
        if (!context.contains("Nature"))
            fail("the platmap over a deep ocean plans as " + context + " — a city should keep off the water");
        report.put("oceans.check", String.format("%d presets stamped; %.1f%% of %d km² is ocean; floor y%d at %d,%d "
                + "(y%d without); %s over it", stamped, share, (2 * span / 1000) * (2 * span / 1000), floor, deepX, deepZ,
                without, context));
    }

    /**
     * 7.0's highways, planned over a made-up land (CitySites takes its heights as a function): flat at y70, a ridge to
     * y110 across every east-west route and a river across every north-south one. Each link must leave both cities on
     * a road line at the city's level, climb no steeper than the grade, bridge the river and tunnel the ridge.
     */
    /**
     * Vanilla land, 7.0: a size rolled too big for the cell is built as the biggest that fits (the owner's world at
     * spacing 1024 with sizes 6 +/- 2 refused every roll over 4 and had a city in one cell in nine), an older world keeps
     * refusing it, and a highway reaches past empty cells to the next city (two islands three cells apart on a sea).
     */
    private void checkCityFitAndReach() {
        var base = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.DEFAULT;
        int fits1024 = me.daddychurchill.CityWorld.worldgen.CitySites.largestThatFits(1024);
        int fits2048 = me.daddychurchill.CityWorld.worldgen.CitySites.largestThatFits(2048);
        var big = base.withSpacing(1024).withDistricts(6).withDistrictsVariance(2);
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights flat = (x, z) -> 70;
        var fitted = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, flat, (x, z) -> false, big, true);
        var refused = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, flat, (x, z) -> false, big, false);
        int fittedCount = 0, refusedCount = 0, oversize = 0;
        for (int cx = 0; cx < 4; cx++)
            for (int cz = 0; cz < 4; cz++) {
                var f = fitted.siteAt(cx * 1024 + 512, cz * 1024 + 512);
                if (f != null) {
                    fittedCount++;
                    if (f.districts() > fits1024)
                        oversize++;
                }
                if (refused.siteAt(cx * 1024 + 512, cz * 1024 + 512) != null)
                    refusedCount++;
            }
        // two islands on a sea, cells 0 and 3 of row 0: the road between them crosses two empty cells
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights islands = (x, z) -> z >= 0 && z < 1024
                && ((x >= 0 && x < 1024) || (x >= 3072 && x < 4096)) ? 70 : 40;
        var sea = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, islands, (x, z) -> false,
                base.withSpacing(1024), true);
        int reach3 = new me.daddychurchill.CityWorld.worldgen.Highways(sea, null, base.highways())
                .linksOfCells(0, 0, 0, 0).size();
        var near = base.highways();
        near = new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Highways(near.enabled(), near.width(),
                near.grade(), near.fillMax(), near.clearance(), near.tunnel(), near.speedLimit(), 1, near.surface());
        int reach1 = new me.daddychurchill.CityWorld.worldgen.Highways(sea, null, near).linksOfCells(0, 0, 0, 0).size();
        report.put("cities.fit", "fits " + fits1024 + " at 1024, " + fits2048 + " at 2048; 6+/-2 at 1024 on flat land: "
                + fittedCount + "/16 cities cut to fit, " + refusedCount + "/16 the old way");
        report.put("highways.reach", "islands 3 cells apart: " + reach3 + " link(s) at reach 3, " + reach1 + " at reach 1");
        if (fits1024 != 4 || fits2048 != 9)
            fail("cities fit: expected 4 across at spacing 1024 and 9 at 2048, got " + fits1024 + " and " + fits2048);
        if (fittedCount < 12 || oversize > 0 || refusedCount >= fittedCount)
            fail("cities fit: on flat land at spacing 1024, 6 +/- 2 districts should give a city of at most 4 across in "
                    + "nearly every cell, more than the old rule; got " + fittedCount + " (" + oversize + " too big) vs "
                    + refusedCount);
        if (reach3 != 1 || reach1 != 0)
            fail("highways reach: two cities three cells apart with nothing between should be joined at reach 3 and "
                    + "not at reach 1; got " + reach3 + " and " + reach1);
    }

    private void checkHighways() {
        final int ridgeX0 = 2000, ridgeX1 = 2096, riverZ0 = 2000, riverZ1 = 2040;
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights land = (x, z) -> x >= ridgeX0 && x <= ridgeX1 ? 110
                : z >= riverZ0 && z <= riverZ1 ? 55 : 70;
        var cities = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.DEFAULT;
        var sites = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, land,
                (x, z) -> z >= riverZ0 && z <= riverZ1 && !(x >= ridgeX0 && x <= ridgeX1), cities);
        var settings = cities.highways();
        var highways = new me.daddychurchill.CityWorld.worldgen.Highways(sites, null, settings);
        var links = highways.linksOfCells(0, 0, 1, 1);
        if (links.size() < 2) {
            fail("highways: only " + links.size() + " links planned among four cells of flat land");
            return;
        }
        int bridged = 0, tunnelled = 0, crossedRidge = 0, crossedRiver = 0;
        double allowed = Math.ceil(16 * settings.grade()) + 1;
        for (var link : links) {
            int n = link.x().length;
            String name = "highway (" + link.a().centreX() + "," + link.a().centreZ() + ")->(" + link.b().centreX() + ","
                    + link.b().centreZ() + ")";
            if (link.y()[0] != link.a().level() || link.y()[n - 1] != link.b().level())
                fail(name + " does not meet its cities at their levels: y" + link.y()[0] + "/" + link.a().level() + ", y"
                        + link.y()[n - 1] + "/" + link.b().level());
            for (int end : new int[] { 0, n - 1 }) {
                // a gate is on a road line: chunk index 2 or 7 of its platmap, at the chunk's middle
                boolean alongX = Math.abs(link.b().centreX() - link.a().centreX()) >= Math.abs(link.b().centreZ() - link.a().centreZ());
                double across = alongX ? link.z()[end] : link.x()[end];
                int chunk = Math.floorDiv((int) Math.floor(across), 16);
                if (Math.floorMod(chunk, 5) != 2 || Math.abs(across - (chunk * 16 + 8)) > 0.01)
                    fail(name + " leaves its city off a road line, at " + across);
            }
            // each end leaves straight along its street for the run-out, and its first turn goes one way only (the
            // owner's look: a curve through every point wiggled out of a gate, overshot and swung back)
            for (int end = 0; end < 2; end++) {
                int k0 = end == 0 ? 0 : n - 1, dir = end == 0 ? 1 : -1;
                double gx = link.x()[k0], gz = link.z()[k0];
                boolean alongX = Math.abs(link.x()[k0 + dir * 2] - gx) >= Math.abs(link.z()[k0 + dir * 2] - gz);
                double travel = 0, prev = 0, offLine = 0;
                for (int k = k0, steps = 0; k >= 0 && k < n && steps * me.daddychurchill.CityWorld.worldgen.Highways.STEP <= 160; k += dir, steps++) {
                    double lat = alongX ? link.z()[k] - gz : link.x()[k] - gx;
                    if (steps > 0)
                        travel += Math.abs(lat - prev);
                    prev = lat;
                    if (steps * me.daddychurchill.CityWorld.worldgen.Highways.STEP <= me.daddychurchill.CityWorld.worldgen.Highways.RUN_OUT)
                        offLine = Math.max(offLine, Math.abs(lat));
                }
                if (offLine > 0.5 || travel - Math.abs(prev) > 2)
                    fail(name + " end " + end + " does not leave its street straight: " + String.format("%.1f", offLine)
                            + " off the line in the run-out, " + String.format("%.1f", travel - Math.abs(prev)) + " sideways and back");
            }
            for (int i = 8; i < n; i++)
                if (Math.abs(link.y()[i] - link.y()[i - 8]) > allowed) {
                    fail(name + " climbs " + Math.abs(link.y()[i] - link.y()[i - 8]) + " in 16 blocks at sample " + i
                            + " — steeper than the grade " + settings.grade());
                    break;
                }
            boolean overRidge = false, overRiver = false;
            for (int i = 0; i < n; i++) {
                int x = (int) Math.floor(link.x()[i]), z = (int) Math.floor(link.z()[i]);
                if (x >= ridgeX0 + 24 && x <= ridgeX1 - 24) {
                    overRidge = true;
                    if (link.kind()[i] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.TUNNEL)
                        tunnelled++;
                    else {
                        fail(name + " crosses the ridge at " + x + "," + z + " as " + link.kind()[i] + " (deck y"
                                + link.y()[i] + " under ground y110) — expected a tunnel");
                        break;
                    }
                }
                if (z >= riverZ0 + 2 && z <= riverZ1 - 2 && !(x >= ridgeX0 && x <= ridgeX1)) {
                    overRiver = true;
                    if (link.kind()[i] == me.daddychurchill.CityWorld.worldgen.Highways.Kind.BRIDGE)
                        bridged++;
                    else {
                        fail(name + " crosses the river at " + x + "," + z + " as " + link.kind()[i] + " — expected a bridge");
                        break;
                    }
                }
            }
            if (overRidge)
                crossedRidge++;
            if (overRiver)
                crossedRiver++;
        }
        // every chunk a road runs through must be handed that road by the call the drawing makes (a rough box from the
        // city centres once left chunks near a gate asking for nothing: a road ending at a chunk edge)
        int reach = highways.halfWidth() + me.daddychurchill.CityWorld.worldgen.Highways.SIDE + 2, unseen = 0;
        for (var link : links)
            for (int i = 0; i < link.x().length; i += 8) {
                int minX = Math.floorDiv((int) Math.floor(link.x()[i]), 16) * 16, minZ = Math.floorDiv((int) Math.floor(link.z()[i]), 16) * 16;
                var asked = highways.linksTouching(minX - reach, minZ - reach, minX + 15 + reach, minZ + 15 + reach);
                if (asked.stream().noneMatch(l -> l.a().equals(link.a()) && l.b().equals(link.b()))) {
                    if (unseen++ == 0)
                        fail("highway (" + link.a().centreX() + "," + link.a().centreZ() + ")->(" + link.b().centreX() + ","
                                + link.b().centreZ() + ") runs through chunk at " + minX + "," + minZ
                                + " but linksTouching does not hand it to that chunk — the road would stop at its edge");
                }
            }
        if (crossedRidge == 0)
            fail("highways: no link crossed the ridge between the cells — the check proves nothing about tunnels");
        if (crossedRiver == 0)
            fail("highways: no link crossed the river between the cells — the check proves nothing about bridges");
        report.put("highways.check", links.size() + " links; " + crossedRidge + " through the ridge (" + tunnelled
                + " tunnel samples), " + crossedRiver + " over the river (" + bridged + " bridge samples)");
    }

    /**
     * Palettes by biome and a schematic's {@code Biome:} line (7.3): the biome list reads ids, tags, words and
     * exclusions as documented; the closest naming wins a biome two themes claim; CityWorld ships no theme and no
     * limited schematic; and the planner's building biome answers for the live overworld, the same twice.
     */
    private void checkBiomeThemes(MinecraftServer server) {
        var match = me.daddychurchill.CityWorld.worldgen.BiomeMatch.class;
        var biomes = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> desert = biomes
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.DESERT);
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> taiga = biomes
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.TAIGA);
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> snowyTaiga = biomes
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.SNOWY_TAIGA);
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> plains = biomes
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        record Case(String list, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, int rank) {
        }
        final int none = me.daddychurchill.CityWorld.worldgen.BiomeMatch.NONE,
                word = me.daddychurchill.CityWorld.worldgen.BiomeMatch.NAMED,
                tag = me.daddychurchill.CityWorld.worldgen.BiomeMatch.NAMED,
                exact = me.daddychurchill.CityWorld.worldgen.BiomeMatch.EXACT;
        int checked = 0;
        for (Case c : List.of(new Case("desert", desert, word), new Case("DESERT", desert, word),
                new Case("minecraft:desert", desert, exact), new Case("desert", plains, none),
                new Case("#minecraft:is_taiga", snowyTaiga, tag), new Case("#minecraft:is_taiga", desert, none),
                new Case("taiga", snowyTaiga, word), new Case("taiga, !snowy", snowyTaiga, none),
                new Case("taiga, !snowy", taiga, word), new Case("*:snowy_*", snowyTaiga, word),
                new Case("minecraft:*", plains, word), new Case("other:*", plains, none),
                new Case("!desert", plains, word), new Case("!desert", desert, none),
                new Case("[desert, \"minecraft:plains\"]", plains, exact), new Case("desert", null, none))) {
            int got = me.daddychurchill.CityWorld.worldgen.BiomeMatch.parse(c.list()).rank(c.biome());
            if (got != c.rank())
                fail("biome list '" + c.list() + "' ranks "
                        + (c.biome() == null ? "no biome" : c.biome().unwrapKey().orElseThrow().location()) + " "
                        + got + ", expected " + c.rank());
            checked++;
        }
        if (!me.daddychurchill.CityWorld.worldgen.BiomeMatch.ANY.matches(null)
                || !me.daddychurchill.CityWorld.worldgen.BiomeMatch.parse("  ").isAny())
            fail("an empty biome list must be no limit");

        // a schematic's sidecar: a tag is not a comment, a comment is, and lines add up
        var side = me.daddychurchill.CityWorld.Clipboard.Clipboard
                .biomesOfSidecar("Title: x\nBiome: #minecraft:is_taiga, desert # the cold ones\nBiomes: !snowy\n");
        if (!side.matches(taiga) || !side.matches(desert) || side.matches(snowyTaiga) || side.matches(plains))
            fail("a sidecar's Biome: lines read as '" + side + "'");
        if (!me.daddychurchill.CityWorld.Clipboard.Clipboard.biomesOfSidecar("Title: x\n").isAny())
            fail("a sidecar with no Biome: line limits its build");
        for (var family : me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily.values())
            for (var clip : me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.family(family))
                if (!clip.biomes.isAny())
                    fail("schematic " + clip.name + " is limited to biomes (" + clip.biomes + "): nothing CityWorld ships may be");

        if (me.daddychurchill.CityWorld.worldgen.BiomeThemes.any())
            fail("palette themes are installed: CityWorld must ship none (a test pack in the run folder?)");
        // "frozen" names snowy taiga by id and wins it from "boreal"'s tag; taiga itself is named by "boreal"'s tag
        // and by "conifer"'s word alike, and goes to the first of the two
        Runnable restore = me.daddychurchill.CityWorld.worldgen.BiomeThemes.bindForTest(java.util.Map.of(
                "boreal", "#minecraft:is_taiga", "frozen", "minecraft:snowy_taiga", "sandy", "desert", "conifer",
                "taiga"));
        try {
            record Want(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, String theme) {
            }
            for (Want w : List.of(new Want(snowyTaiga, "frozen"), new Want(taiga, "boreal"), new Want(desert, "sandy"),
                    new Want(plains, null))) {
                String got = me.daddychurchill.CityWorld.worldgen.BiomeThemes.themeFor(w.biome());
                if (!java.util.Objects.equals(got, w.theme()))
                    fail("palette theme of " + w.biome().unwrapKey().orElseThrow().location() + " is " + got
                            + ", expected " + w.theme());
                checked++;
            }

            // the live overworld: the planner's biome for a building, and the theme a filled palette is read by
            var gen = server.overworld().getChunkSource().getGenerator();
            if (gen instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) {
                CityWorldGenerator context = cw.getContext(server.overworld());
                int known = 0, themed = 0;
                java.util.Set<String> seen = new java.util.TreeSet<>();
                for (int cx = -40; cx <= 40; cx += 4)
                    for (int cz = -40; cz <= 40; cz += 4) {
                        var first = context.buildingBiomeAt(cx, cz);
                        if (first == null)
                            continue;
                        known++;
                        seen.add(first.unwrapKey().map(k -> k.location().getPath()).orElse("?"));
                        if (first != context.buildingBiomeAt(cx, cz))
                            fail("the building biome at chunk " + cx + "," + cz + " changed between two asks");
                        if (context.paletteThemeAt(cx, cz) != null)
                            themed++;
                    }
                if (known == 0)
                    fail("the planner has no building biome anywhere in the overworld");
                report.put("biomeThemes.overworld", known + " of 441 chunks have a building biome (" + seen.size()
                        + " biomes), " + themed + " in a test theme");
            }
        } finally {
            restore.run();
        }
        report.put("biomeThemes.checked", Integer.toString(checked));
    }

    private void checkPalettesShipEmpty() {
        int checked = 0;
        for (WorldStyle style : WorldStyle.values()) {
            CityWorldGenerator gen = new CityWorldGenerator(PLAN_SEED, 256, 63, style, -64, 320);
            for (var part : me.daddychurchill.CityWorld.Support.Palettes.Part.values()) {
                if (!me.daddychurchill.CityWorld.Support.Palettes.poolFor(gen, part).isEmpty())
                    fail("palette " + part.path + " is not empty in " + style + " — per-part palettes must ship empty");
                if (me.daddychurchill.CityWorld.Support.Palettes.pick(gen, part, 3, -7, me.daddychurchill.CityWorld.compat.Material.MOSSY_COBBLESTONE)
                        != me.daddychurchill.CityWorld.compat.Material.MOSSY_COBBLESTONE)
                    fail("an empty palette " + part.path + " changed the block it was given");
                checked++;
            }
        }
        report.put("palettes.checked", checked + " (all empty)");

        // 7.4: a world's own palette set, and palettes by district. Shipped empty like the rest; the set's name is
        // taken only when a tag path can carry it; a district reads as its context's family.
        CityWorldGenerator gen = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        String before = gen.getSettings().look;
        try {
            if (me.daddychurchill.CityWorld.Support.Palettes.lookOf(gen) != null)
                fail("a world with no world.look reads a palette set");
            for (String[] c : new String[][] { { "Cyberpunk", "cyberpunk" }, { " neon_city-2 ", "neon_city-2" },
                    { "bad name!", null }, { "a/b", null }, { "", null } }) {
                gen.getSettings().look = c[0];
                String got = me.daddychurchill.CityWorld.Support.Palettes.lookOf(gen);
                if (!java.util.Objects.equals(got, c[1]))
                    fail("world.look \"" + c[0] + "\" should read as " + c[1] + ", got " + got);
            }
            gen.getSettings().look = "selftest_set_nobody_ships";
            int districts = 0;
            for (var family : me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily.values()) {
                String district = family.name().toLowerCase(java.util.Locale.ROOT);
                for (var part : me.daddychurchill.CityWorld.Support.Palettes.Part.values()) {
                    if (!me.daddychurchill.CityWorld.Support.Palettes.poolFor(gen, part, district, 3, -7).isEmpty())
                        fail("palette " + part.path + " for district " + district + " is not empty as shipped");
                    if (me.daddychurchill.CityWorld.Support.Palettes.pick(gen, part, district, 3, -7,
                            me.daddychurchill.CityWorld.compat.Material.MOSSY_COBBLESTONE)
                            != me.daddychurchill.CityWorld.compat.Material.MOSSY_COBBLESTONE)
                        fail("an empty district palette " + district + "/" + part.path + " changed its block");
                }
                districts++;
            }
            if (me.daddychurchill.CityWorld.Support.Palettes.districtOf(null) != null)
                fail("a missing platmap should have no district");
            PlatMap centre = gen.getPlatMap(0, 0);
            String named = me.daddychurchill.CityWorld.Support.Palettes.districtOf(centre);
            if (named == null || !named.equals(centre.context.getSchematicFamily().name().toLowerCase(java.util.Locale.ROOT)))
                fail("a planned platmap's district should be its context's family, got " + named);
            report.put("palettes.districts", districts + " districts x "
                    + me.daddychurchill.CityWorld.Support.Palettes.Part.values().length + " parts (all empty); "
                    + "platmap 0,0 is " + named);
        } finally {
            gen.getSettings().look = before;
        }
    }

    /**
     * Building kinds from data (7.4, {@code worldgen/BuildingCatalog}): the two CityWorld ships are bound and their
     * files name nothing unknown; a world made with 7.4 plans both, each facing the road it was sited on; a world
     * made before plans none; and an infill kind given the whole of a district's picks takes them.
     */
    /**
     * Shop kinds (cityworld:shop_kind, 7.4): none ship, so no shop is anything but its trade; with a test kind
     * bound, its share of that trade's shops takes it, the same ones each time, and no other trade does.
     */
    /**
     * Statues from skins (7.4): one built from a picture painted in the check reads back as a schematic of the right
     * size with the right blocks in the right places; CityWorld's own three are read and each loads as a Roundabout
     * schematic; and none comes from this checkout's config folder, where a skin would add statues to the plan every
     * other check measures.
     */
    private void checkSkinStatues() {
        String wrong = me.daddychurchill.CityWorld.Clipboard.SkinStatues.selfCheck();
        int[] read = me.daddychurchill.CityWorld.Clipboard.SkinStatues.count();
        report.put("statues.skins", read[0] + " of CityWorld's own, " + read[1] + " from the config folder; a painted one "
                + (wrong == null ? "builds as it should" : wrong));
        if (wrong != null)
            fail("skin statues: " + wrong);
        if (read[0] != 3)
            fail("skin statues: " + read[0] + " of CityWorld's own skins were read, not 3");
        for (String name : new String[] { "statue_sablednah", "statue_echurchill" }) {
            var clip = me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.get(name);
            if (clip == null || clip.sizeY != 35)
                fail("skin statues: " + name + (clip == null ? " did not load" : " is " + clip.sizeY + " tall"));
        }
        if (me.daddychurchill.CityWorld.Clipboard.SchematicLibrary.get("sablednah") != null)
            fail("skin statues: the hand-built sablednah still stands beside the one from his skin");
        if (read[1] != 0)
            fail("skin statues: " + read[1] + " skin(s) are read from config/cityworld/statues: the plan is not the shipped one");
    }

    /**
     * Wraps and boulevards (7.4): CityWorld ships no wrap file (so nothing it draws is ever stood as another block),
     * a street's number is one for every chunk of the street and another for the next, a junction has none, and
     * about a tenth of streets are boulevards in a world made with 7.4 and none in an older one.
     */
    /**
     * Street airships (cities.lots.streetAirships, 7.4): none where the settings ask for none (the group's own
     * default; the Modern entry asks for one district in twenty-five); asked for in every district, each one
     * sited lies over two road chunks end to end inside its own district, and a district answers the same twice.
     */
    private void checkStreetAirships() {
        CityWorldGenerator generator = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        int sited = 0, districts = 0;
        for (int px = -8; px < 8; px++)
            for (int pz = -8; pz < 8; pz++) {
                PlatMap platmap = generator.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                districts++;
                if (me.daddychurchill.CityWorld.Plats.RoadLot.streetAirship(generator, platmap, 0.0) != null)
                    fail("street airships: one is sited at platmap " + px + "," + pz + " at a share of none");
                int[] ship = me.daddychurchill.CityWorld.Plats.RoadLot.streetAirship(generator, platmap, 1.0);
                if (ship == null)
                    continue;
                sited++;
                int[] again = me.daddychurchill.CityWorld.Plats.RoadLot.streetAirship(generator, platmap, 1.0);
                int x2 = ship[0] + (ship[2] == 1 ? 1 : 0), z2 = ship[1] + (ship[2] == 1 ? 0 : 1);
                if (!java.util.Arrays.equals(ship, again) || !platmap.inBounds(x2, z2)
                        || !(platmap.getLot(ship[0], ship[1]) instanceof me.daddychurchill.CityWorld.Plats.RoadLot)
                        || !(platmap.getLot(x2, z2) instanceof me.daddychurchill.CityWorld.Plats.RoadLot))
                    fail("street airships: platmap " + px + "," + pz + " sites one at " + java.util.Arrays.toString(ship)
                            + ", not over two road chunks in a row");
            }
        int asked = 0;
        for (int px = -8; px < 8; px++)
            for (int pz = -8; pz < 8; pz++)
                if (me.daddychurchill.CityWorld.Plats.RoadLot.streetAirship(generator,
                        generator.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width), 0.04) != null)
                    asked++;
        report.put("streetAirships", sited + " of " + districts + " districts could fly one; " + asked + " do at Modern's 0.04");
    }

    /** Rooms as data (7.4): the frame's turns, and only a mod's files bound where that mod is (Yuushya's ship). */
    private void checkRoomFiles() {
        String frames = me.daddychurchill.CityWorld.worldgen.RoomFiles.checkFrames();
        if (frames != null)
            fail("room files: " + frames);
        boolean yuushya = net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet().stream()
                .anyMatch(k -> k.getNamespace().equals("yuushya"));
        int bound = me.daddychurchill.CityWorld.worldgen.RoomFiles.count();
        report.put("rooms.files", bound + (yuushya ? " (Yuushya loaded)" : ""));
        if (yuushya ? bound == 0 : bound != 0)
            fail("room files: " + bound + " bound " + (yuushya ? "with" : "without") + " Yuushya");
    }

    private void checkWrapsAndBoulevards() {
        if (me.daddychurchill.CityWorld.worldgen.Wraps.count() != 0)
            fail("wraps: " + me.daddychurchill.CityWorld.worldgen.Wraps.count() + " bound, but CityWorld ships none");
        if (me.daddychurchill.CityWorld.worldgen.Airborne.count() != 0)
            fail("airborne: " + me.daddychurchill.CityWorld.worldgen.Airborne.count() + " bound, but CityWorld ships none");
        checkStreetAirships();
        checkRoomFiles();
        long a = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(3, 2), b = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(6, 2),
                c = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(8, 2), d = me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(2, 4);
        if (a != b || a == c || a == d || me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(2, 2) != Long.MIN_VALUE
                || me.daddychurchill.CityWorld.worldgen.Spawns.streetKey(4, 4) != Long.MIN_VALUE)
            fail("boulevards: a street's number is not one a street (" + a + ", " + b + ", " + c + ", " + d + ")");
        CityWorldGenerator generator = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        PlatLot road = null; // any road lot of the plan: the roll asks a lot only whether it is a road
        for (int px = -5; px <= 5 && road == null; px++)
            for (int pz = -5; pz <= 5 && road == null; pz++) {
                PlatMap map = generator.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                for (int x = 0; x < PlatMap.Width && road == null; x++)
                    for (int z = 0; z < PlatMap.Width && road == null; z++)
                        if (map.getLot(x, z) != null && map.getLot(x, z).style == PlatLot.LotStyle.ROAD)
                            road = map.getLot(x, z);
            }
        if (road == null) {
            fail("boulevards: no road lot in 121 platmaps");
            return;
        }
        int streets = 0, lined = 0, old = 0;
        for (int x = -200; x < 200; x += 5)
            for (int z = -198; z < 200; z += 5) { // (3 + 5i, 2 + 5j): one chunk of each east-west street
                streets++;
                generator.buildingKinds = false;
                if (me.daddychurchill.CityWorld.worldgen.Spawns.boulevard(generator, road, x + 3, z))
                    old++;
                generator.buildingKinds = true;
                if (me.daddychurchill.CityWorld.worldgen.Spawns.boulevard(generator, road, x + 3, z))
                    lined++;
            }
        report.put("boulevards.share", lined + " of " + streets + " streets at cities.boulevards "
                + generator.getSettings().cities.boulevards() + "; " + old + " in a world made before 7.4");
        if (old != 0 || lined < streets * 0.05 || lined > streets * 0.16)
            fail("boulevards: " + lined + " of " + streets + " streets, " + old + " in an older world");
    }

    private void checkShopKinds() {
        if (me.daddychurchill.CityWorld.worldgen.ShopKinds.count() != 0)
            fail("shop kinds: " + me.daddychurchill.CityWorld.worldgen.ShopKinds.count() + " bound, but CityWorld ships none");
        CityWorldGenerator generator = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        var apothecary = me.daddychurchill.CityWorld.api.ShopTrade.APOTHECARY;
        if (me.daddychurchill.CityWorld.worldgen.ShopKinds.pick(generator, apothecary, 3, 4) != null)
            fail("shop kinds: a kind was picked with none bound");
        var test = new me.daddychurchill.CityWorld.worldgen.ShopKinds.Kind("apothecary", "Street Doc", java.util.Optional.empty(),
                java.util.Optional.empty(), java.util.List.of(), java.util.Optional.empty(), java.util.Optional.empty(), 0.4,
                java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Optional.empty());
        Runnable restore = me.daddychurchill.CityWorld.worldgen.ShopKinds.bindForTest(java.util.Map.of("selftest:street_doc", test));
        try {
            int taken = 0, again = 0, other = 0, n = 0;
            for (int x = -40; x < 40; x++)
                for (int z = -40; z < 40; z++) {
                    n++;
                    if (me.daddychurchill.CityWorld.worldgen.ShopKinds.pick(generator, apothecary, x, z) != null)
                        taken++;
                    if (me.daddychurchill.CityWorld.worldgen.ShopKinds.pick(generator, apothecary, x, z) != null)
                        again++;
                    if (me.daddychurchill.CityWorld.worldgen.ShopKinds.pick(generator,
                            me.daddychurchill.CityWorld.api.ShopTrade.BUTCHER, x, z) != null)
                        other++;
                }
            report.put("shopKinds.share", taken + " of " + n + " at 0.4");
            if (taken != again)
                fail("shop kinds: the same chunk answered differently twice (" + taken + " then " + again + ")");
            if (other != 0)
                fail("shop kinds: a kind of apothecary was dealt to " + other + " butchers");
            if (taken < n * 0.35 || taken > n * 0.45)
                fail("shop kinds: a share of 0.4 took " + taken + " of " + n);
        } finally {
            restore.run();
        }
    }

    private void checkBuildingKinds() {
        for (String id : new String[] { "cityworld:fire_station", "cityworld:police_station", "cityworld:church",
                "cityworld:synagogue", "cityworld:mosque", "cityworld:temple" }) {
            var entry = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.get(id);
            if (entry == null) {
                fail("building kind " + id + " is not bound (data/cityworld/cityworld/building)");
                return;
            }
            for (String problem : me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot.problems(id, entry.kind()))
                fail("building kind " + problem);
        }
        CityWorldGenerator before = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        CityWorldGenerator now = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        now.buildingKinds = true;
        java.util.TreeMap<String, Integer> planned = new java.util.TreeMap<>();
        int offRoad = 0, inOld = 0, twoFaiths = 0;
        java.util.Set<String> worship = java.util.Set.of("cityworld:church", "cityworld:synagogue", "cityworld:mosque",
                "cityworld:temple");
        for (int px = -8; px < 8; px++)
            for (int pz = -8; pz < 8; pz++) {
                PlatMap old = before.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                PlatMap map = now.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                java.util.Set<String> here = new java.util.HashSet<>();
                for (int x = 0; x < PlatMap.Width; x++)
                    for (int z = 0; z < PlatMap.Width; z++) {
                        if (old.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot)
                            inOld++;
                        if (map.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot lot) {
                            planned.merge(lot.entry().id(), 1, Integer::sum);
                            if (worship.contains(lot.entry().id()))
                                here.add(lot.entry().id());
                            var front = lot.front();
                            if (front == null || !map.isExistingRoad(x + front.getModX(), z + front.getModZ()))
                                offRoad++;
                        }
                    }
                if (here.size() > 1)
                    twoFaiths++;
            }
        report.put("buildingKinds", planned + " chunks over 256 platmaps");
        // the four places of worship share a group: a district stands one of them at most, and each turns up somewhere
        if (twoFaiths > 0)
            fail(twoFaiths + " districts stand two places of worship: kinds in one group are one choice");
        if (worship.stream().noneMatch(planned::containsKey))
            fail("no place of worship planned over 256 platmaps: " + planned);
        if (planned.getOrDefault("cityworld:fire_station", 0) == 0 || planned.getOrDefault("cityworld:police_station", 0) == 0)
            fail("a world made with 7.4 planned " + planned + " over 256 platmaps: a fire station and a police station were expected");
        if (offRoad > 0)
            fail(offRoad + " station chunks do not face a road");
        if (inOld > 0)
            fail("a world made before 7.4 planned " + inOld + " chunks of building kinds: its districts must stay as they were");

        // an infill kind with the whole of midrise's picks
        var kind = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.Kind.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{\"title\": \"Test tower\", \"districts\": [\"midrise\"], "
                        + "\"placement\": {\"kind\": \"infill\", \"odds\": 1.0, \"floods\": true, \"beside_road\": false}, "
                        + "\"floors\": {\"above\": [3, 5]}, \"interior\": {\"floors\": [\"cityworld:flats\"]}}"))
                .result().orElse(null);
        if (kind == null) {
            fail("a minimal building kind did not parse");
            return;
        }
        Runnable restore = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.bindForTest(Map.of("selftest:tower", kind));
        try {
            CityWorldGenerator test = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
            test.buildingKinds = true;
            int towers = 0, others = 0, elsewhere = 0;
            for (int px = -8; px < 8; px++)
                for (int pz = -8; pz < 8; pz++) {
                    PlatMap map = test.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                    boolean midrise = map.context.getClass().getSimpleName().equals("MidriseContext");
                    for (int x = 0; x < PlatMap.Width; x++)
                        for (int z = 0; z < PlatMap.Width; z++) {
                            var lot = map.getLot(x, z);
                            if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.DataBuildingLot) {
                                if (midrise)
                                    towers++;
                                else
                                    elsewhere++;
                            } else if (midrise && lot instanceof me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot)
                                others++;
                        }
                }
            report.put("buildingKinds.infill", towers + " chunks of the test tower in midrise, " + others + " offices left");
            if (towers == 0 || others > 0)
                fail("an infill kind with all of midrise's picks planned " + towers + " chunks and left " + others + " offices");
            if (elsewhere > 0)
                fail("an infill kind for midrise planned " + elsewhere + " chunks in other districts");
        } finally {
            restore.run();
        }

        // a pyramid ("cityworld:pyramid"): a square of chunks three a side or nothing at all, one building, its
        // front on a road; and a roundabout's middle is a market only where a world asks for some
        var pyramid = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.Kind.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{\"type\": \"cityworld:pyramid\", \"title\": \"Test pyramid\", "
                        + "\"districts\": [\"highrise\", \"midrise\", \"lowrise\"], "
                        + "\"placement\": {\"kind\": \"site\", \"odds\": 1.0, \"width\": 3}}"))
                .result().orElse(null);
        if (pyramid == null) {
            fail("a minimal pyramid kind did not parse");
            return;
        }
        restore = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.bindForTest(Map.of("selftest:pyramid", pyramid));
        try {
            CityWorldGenerator test = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
            test.buildingKinds = true;
            java.util.Map<Long, int[]> boxes = new java.util.HashMap<>(); // by building: its chunks, and their bounds
            int sideways = 0, markets = 0, roundabouts = 0;
            for (int px = -8; px < 8; px++)
                for (int pz = -8; pz < 8; pz++) {
                    PlatMap map = test.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                    for (int x = 0; x < PlatMap.Width; x++)
                        for (int z = 0; z < PlatMap.Width; z++) {
                            var lot = map.getLot(x, z);
                            if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.RoundaboutCenterLot round) {
                                roundabouts++;
                                if (round.isMarket())
                                    markets++;
                            }
                            if (!(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.PyramidLot part))
                                continue;
                            int cx = map.originX + x, cz = map.originZ + z;
                            int[] box = boxes.computeIfAbsent(part.getConnectedKey(),
                                    k -> new int[] { 0, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, 0 });
                            box[0]++;
                            box[1] = Math.min(box[1], cx);
                            box[2] = Math.max(box[2], cx);
                            box[3] = Math.min(box[3], cz);
                            box[4] = Math.max(box[4], cz);
                            var front = part.front();
                            if (map.isExistingRoad(x + front.getModX(), z + front.getModZ()))
                                box[5]++;
                        }
                }
            int wrong = 0;
            for (int[] box : boxes.values()) {
                if (box[0] != 9 || box[2] - box[1] != 2 || box[4] - box[3] != 2)
                    wrong++;
                if (box[5] != 3)
                    sideways++;
            }
            report.put("buildingKinds.pyramid", boxes.size() + " pyramids over 256 platmaps, each 3x3; " + markets + " of "
                    + roundabouts + " roundabouts hold a market as shipped");
            if (boxes.isEmpty())
                fail("a pyramid kind at odds 1 in three districts planned none over 256 platmaps");
            if (wrong > 0)
                fail(wrong + " of " + boxes.size() + " pyramids are not a square of nine chunks");
            if (sideways > 0)
                fail(sideways + " of " + boxes.size() + " pyramids do not have one whole side on a road");
            if (markets > 0)
                fail(markets + " roundabouts hold a market in a world that asks for none (cities.lots.marketRoundabouts)");
        } finally {
            restore.run();
        }
    }

    /**
     * {@code cities.districtMix} (7.4): a world type re-deals districts ("farm": {"industrial": 1}). Two generators on
     * one seed, one with the mix: every farm platmap becomes industrial, and no other platmap changes district —
     * the re-deal rolls on its own dice.
     */
    private void checkDistrictMix() {
        CityWorldGenerator plain = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        CityWorldGenerator mixed = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        mixed.getSettings().cities = mixed.getSettings().cities.withDistrictMix(
                Map.of("farm", Map.of("industrial", 1), "outland", Map.of("lowrise", 3, "no_such_district", 5)));
        int farms = 0, moved = 0, platmaps = 0;
        List<String> wrong = new ArrayList<>();
        for (int px = -8; px < 8; px++)
            for (int pz = -8; pz < 8; pz++) {
                String was = plain.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width).context.getClass().getSimpleName();
                String now = mixed.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width).context.getClass().getSimpleName();
                platmaps++;
                if (was.equals("FarmContext")) {
                    farms++;
                    if (!now.equals("IndustrialContext"))
                        wrong.add("farm at " + px + "," + pz + " became " + now);
                } else if (was.equals("OutlandContext")) {
                    if (!now.equals("LowriseContext"))
                        wrong.add("outland at " + px + "," + pz + " became " + now + " (an unknown name must be skipped)");
                } else if (!was.equals(now)) {
                    wrong.add(was + " at " + px + "," + pz + " became " + now + " though the mix does not name it");
                }
                if (!was.equals(now))
                    moved++;
            }
        report.put("districtMix", farms + " farm districts of " + platmaps + " re-dealt as industry; " + moved
                + " platmaps changed in all");
        if (farms == 0)
            fail("the district-mix check found no farm district to re-deal in " + platmaps + " platmaps");
        for (String w : wrong.subList(0, Math.min(5, wrong.size())))
            fail("cities.districtMix: " + w);
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.CODEC;
        var back = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, mixed.getSettings().cities).result()
                .flatMap(j -> codec.parse(com.mojang.serialization.JsonOps.INSTANCE, j).result()).orElse(null);
        if (back == null || !back.districtMix().equals(mixed.getSettings().cities.districtMix()))
            fail("cities.districtMix did not survive its codec");
    }

    private void checkPermissionNodes() {
        var registered = net.minecraftforge.server.permission.PermissionAPI.getRegisteredNodes();
        var ours = List.of(
                me.daddychurchill.CityWorld.CityWorldPermissions.INFO,
                me.daddychurchill.CityWorld.CityWorldPermissions.TELEPORT,
                me.daddychurchill.CityWorld.CityWorldPermissions.FIND,
                me.daddychurchill.CityWorld.CityWorldPermissions.SCHEMATIC,
                me.daddychurchill.CityWorld.CityWorldPermissions.EXPORT);
        java.util.List<String> missing = new ArrayList<>();
        for (var node : ours)
            if (!registered.contains(node))
                missing.add(node.getNodeName());
        report.put("permissions.handler", String.valueOf(
                net.minecraftforge.server.permission.PermissionAPI.getActivePermissionHandler()));
        report.put("permissions.nodes", ours.stream().map(n -> n.getNodeName()).toList().toString());
        if (!missing.isEmpty())
            fail("permission nodes not registered: " + missing
                    + " — every command using them throws UnregisteredPermissionException for players");
    }

    /**
     * What the farms actually grow — a census of every {@code FarmLot} in the MODERN plan.
     *
     * <p><b>Added because "the fields look empty" needed an answer, not a theory.</b> Bare fields are
     * partly by design: {@code FALLOW} and {@code TRELLIS} plant nothing, and {@code makeConnected}
     * copies a lot's crop across its neighbours, so a single bare roll paints a whole multi-chunk farm
     * region rather than one chunk. That makes bare farms far more conspicuous than their share of the
     * rolls suggests, which is exactly how it looked from the air.
     *
     * <p>So this records the split rather than asserting a feeling, and fails only if the tilled crops
     * vanish entirely — the regression that switching fields to a tag-driven pool could actually cause.
     */
    private void checkFarmCrops() {
        Map<String, Integer> crops = new TreeMap<>();
        int farms = 0, bare = 0, tilled = 0;
        CityWorldGenerator gen = planGenerator(WorldStyle.MODERN);
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx += PlatMap.Width)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz += PlatMap.Width) {
                PlatMap platmap = gen.getPlatMap(cx, cz);
                for (int x = 0; x < PlatMap.Width; x++)
                    for (int z = 0; z < PlatMap.Width; z++) {
                        if (!(platmap.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Rural.FarmLot farm))
                            continue;
                        farms++;
                        var type = farm.getCropType();
                        crops.merge(type.name(), 1, Integer::sum);
                        switch (type) {
                        case FALLOW, TRELLIS -> bare++;
                        case WHEAT, CARROT, POTATO, BEETROOT -> tilled++;
                        default -> { }
                        }
                    }
            }
        // What the field pools actually resolve to, with whatever mods are installed. A field falls back
        // to its hardcoded vanilla flower when its pool is empty, and that fallback looks exactly like
        // "the feature does nothing" from in-world — so the pool contents are worth stating outright.
        var flowers = me.daddychurchill.CityWorld.Support.MaterialTags
                .resolve(me.daddychurchill.CityWorld.Support.MaterialTags.FARM_FLOWERS);
        var tall = me.daddychurchill.CityWorld.Support.MaterialTags
                .resolve(me.daddychurchill.CityWorld.Support.MaterialTags.FARM_TALL_FLOWERS);
        var seeds = me.daddychurchill.CityWorld.Support.MaterialTags
                .resolve(me.daddychurchill.CityWorld.Support.MaterialTags.FARM_CROPS);
        report.put("farm.pool.flowers", flowers.size() + ": " + sample(flowers));
        report.put("farm.pool.tallFlowers", tall.size() + ": " + sample(tall));
        report.put("farm.pool.crops", seeds.size() + ": " + sample(seeds));
        if (flowers.isEmpty() || tall.isEmpty() || seeds.isEmpty())
            fail("a farm pool resolved empty — fields will silently fall back to one hardcoded vanilla plant");

        report.put("farm.lots", Integer.toString(farms));
        report.put("farm.crops", crops.toString());
        report.put("farm.barePct", farms == 0 ? "0"
                : String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * bare / farms));
        report.put("farm.tilledPct", farms == 0 ? "0"
                : String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * tilled / farms));
        if (farms > 0 && tilled == 0)
            fail("no farm grows a tilled crop — the crop pool is planting nothing");
    }

    /**
     * What is actually standing in the fields — counted from generated chunks, not from the plan.
     *
     * <p><b>The planning census cannot answer "the fields look empty".</b> It says which crop a lot
     * intends to grow; it cannot see a plant that was never placed, or one placed and then removed. So
     * this walks generated ground and counts farmland with something on it against farmland with air
     * above, and splits the flowers by height — the two things reported from in-world that the plan-side
     * numbers were blind to.
     */
    private void checkFarmPlanting(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            return;
        CityWorldGenerator context = generator.getContext(level);
        int lo = context.streetLevel - 3, hi = context.streetLevel + 4;

        // ⚠ Hunt for farm chunks rather than scanning a block around the origin. The first version of
        // this check swept CHUNK_SURVEY_RADIUS and found zero farmland — spawn is city, so it measured
        // the wrong ground entirely and reported a confident nothing.
        List<int[]> farmChunks = new ArrayList<>();
        for (int cx = -FARM_SEARCH_RADIUS; cx <= FARM_SEARCH_RADIUS && farmChunks.size() < FARM_CHUNKS; cx++)
            for (int cz = -FARM_SEARCH_RADIUS; cz <= FARM_SEARCH_RADIUS && farmChunks.size() < FARM_CHUNKS; cz++)
                if (lotAt(context, cx, cz) instanceof me.daddychurchill.CityWorld.Plats.Rural.FarmLot)
                    farmChunks.add(new int[] { cx, cz });
        report.put("farmland.chunksFound", Integer.toString(farmChunks.size()));

        Map<String, Integer> onFarmland = new TreeMap<>();
        int farmland = 0, bare = 0, shortFlowers = 0, tallFlowers = 0;
        for (int[] coord : farmChunks) {
                final int cx = coord[0], cz = coord[1];
                final int fx = cx, fz = cz;
                LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        for (int y = lo; y <= hi; y++) {
                            BlockPos pos = new BlockPos(cx * 16 + x, y, cz * 16 + z);
                            BlockState state = chunk.getBlockState(pos);
                            if (state.is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
                                farmland++;
                                BlockState above = chunk.getBlockState(pos.above());
                                if (above.isAir())
                                    bare++;
                                else
                                    onFarmland.merge(String.valueOf(
                                            BuiltInRegistries.BLOCK.getKey(above.getBlock())), 1, Integer::sum);
                                continue;
                            }
                            // Flowers stand on grass, not farmland, so they are counted separately —
                            // and by height, since "every flower field is two blocks tall" was the report.
                            if (!(state.getBlock() instanceof net.minecraft.world.level.block.FlowerBlock)
                                    && !state.is(net.minecraft.tags.BlockTags.SMALL_FLOWERS)
                                    && !(state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock))
                                continue;
                            if (state.hasProperty(net.minecraft.world.level.block.state.properties
                                    .BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                                // count the pair once
                                if (state.getValue(net.minecraft.world.level.block.state.properties
                                        .BlockStateProperties.DOUBLE_BLOCK_HALF)
                                        == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                                    tallFlowers++;
                            } else {
                                shortFlowers++;
                            }
                        }
        }
        report.put("farmland.blocks", Integer.toString(farmland));
        report.put("farmland.bare", bare + (farmland == 0 ? ""
                : String.format(java.util.Locale.ROOT, " (%.1f%%)", 100.0 * bare / farmland)));
        report.put("farmland.growing", onFarmland.toString());
        report.put("flowers.singleBlock", Integer.toString(shortFlowers));
        report.put("flowers.doubleBlock", Integer.toString(tallFlowers));
        checkOrchards(server, level, context);
    }

    /**
     * The fruit-orchard pools ({@code #cityworld:orchard/<climate>}, configured features) stated outright,
     * and proof that a pool tree actually grows: the shipped temperate pool carries vanilla's cherry on
     * every version, so among the temperate orchards generated there must be cherry logs. Two orchards in
     * three draw from the pool, so six orchards with none is a (1/3)^6 accident -- and a placement path
     * that silently fails (the ground refusing the feature, the level not being a WorldGenLevel) looks
     * exactly like that accident from in-world.
     */
    private void checkOrchards(MinecraftServer server, ServerLevel level, CityWorldGenerator context) {
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE);
        boolean cherryShipped = false;
        for (String climate : List.of("temperate", "cold", "dry", "tropical")) {
            var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
                    new net.minecraft.resources.ResourceLocation("cityworld", "orchard/" + climate));
            var pool = features.get(tag);
            List<String> names = pool.map(set -> set.stream()
                    .map(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList())
                    .orElse(List.of());
            report.put("orchard.pool." + climate, names.size() + ": " + names);
            if (climate.equals("temperate"))
                cherryShipped = names.contains("minecraft:cherry");
        }
        List<int[]> orchardChunks = new ArrayList<>();
        for (int cx = -FARM_SEARCH_RADIUS; cx <= FARM_SEARCH_RADIUS && orchardChunks.size() < 8; cx++)
            for (int cz = -FARM_SEARCH_RADIUS; cz <= FARM_SEARCH_RADIUS && orchardChunks.size() < 8; cz++)
                if (lotAt(context, cx, cz) instanceof me.daddychurchill.CityWorld.Plats.Rural.FarmLot farm
                        && me.daddychurchill.CityWorld.Plats.Rural.FarmLot.orchardPoolFor(farm.getCropType())
                                == me.daddychurchill.CityWorld.Plats.Rural.FarmLot.orchardPoolFor(
                                        me.daddychurchill.CityWorld.Plats.Rural.FarmLot.CropType.OAK_TREE))
                    orchardChunks.add(new int[] { cx, cz });
        Map<String, Integer> logs = new TreeMap<>();
        int withCherry = 0, apricorns = 0;
        for (int[] coord : orchardChunks) {
            final int cx = coord[0], cz = coord[1];
            LevelChunk chunk = server.submit(() -> level.getChunk(cx, cz)).join();
            boolean cherry = false;
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    for (int y = context.streetLevel; y <= context.streetLevel + 14; y++) {
                        BlockState state = chunk.getBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z));
                        String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
                        if (id.startsWith("cobblemon:") && id.endsWith("_apricorn"))
                            apricorns++;
                        if (!state.is(net.minecraft.tags.BlockTags.LOGS))
                            continue;
                        logs.merge(id, 1, Integer::sum);
                        if (id.equals("minecraft:cherry_log"))
                            cherry = true;
                    }
            if (cherry)
                withCherry++;
        }
        // The end-of-lot container pass: how many containers took a table by which path. Zero deferred
        // after a sweep with pooled storage furniture in it means the pass is not running.
        report.put("loot.containers", me.daddychurchill.CityWorld.Support.ContainerLoot.summary());
        {
            // a capability-only inventory (Fantasy's Furniture, in the 26.2 worktree) gets its loot scattered like a
            // vanilla chest's; 5.15.3 and earlier inserted every stack in order, packed into the first slots
            var m = java.util.regex.Pattern.compile("capability=(\\d+) scattered=(\\d+)")
                    .matcher(me.daddychurchill.CityWorld.Support.ContainerLoot.summary());
            if (m.find() && Integer.parseInt(m.group(1)) >= 20 && Integer.parseInt(m.group(2)) == 0)
                fail("container loot: " + m.group(1) + " mod inventories filled through the capability, none scattered");
        }
        report.put("orchard.temperateLots", Integer.toString(orchardChunks.size()));
        report.put("orchard.lotsWithCherry", Integer.toString(withCherry));
        report.put("orchard.logs", logs.toString());
        // Cobblemon's apricorn tree feature never places in a generating chunk outside its biome tags, so CityWorld
        // draws it (Support/ApricornTree): with Cobblemon here and an apricorn in the temperate pool, the orchards
        // must hold some fruit
        report.put("orchard.apricorns", Integer.toString(apricorns));
        boolean apricornPooled = report.getOrDefault("orchard.pool.temperate", "").contains("cobblemon:");
        if (apricornPooled && orchardChunks.size() >= 6 && apricorns == 0 && !logs.containsKey("cobblemon:apricorn_log"))
            fail("the temperate orchard pool holds a Cobblemon apricorn tree, " + orchardChunks.size()
                    + " temperate orchards generated and none grew one");
        if (cherryShipped && orchardChunks.size() >= 6 && withCherry == 0)
            fail("the temperate orchard pool holds minecraft:cherry, " + orchardChunks.size()
                    + " temperate orchards generated and none grew a cherry -- the fruit-orchard placement "
                    + "path is silently doing nothing");
    }

    /** First few entries of a resolved pool, named, for eyeballing what a mod contributed. */
    private static String sample(java.util.List<me.daddychurchill.CityWorld.compat.Material> pool) {
        return pool.stream().limit(60)
                .map(m -> {
                    var block = m.getBlock();
                    return block == null ? "?"
                            : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
                })
                .toList().toString();
    }

    /**
     * Sweeps the planning brain and hashes the result. Runs the real
     * ShapeProvider/PlatMap/PlatLot/Context/Plugins cycle without touching the level.
     */
    private void checkPlanning() {
        for (WorldStyle style : STYLES) {
            Map<String, Integer> contexts = new TreeMap<>();
            Map<String, Integer> lots = new TreeMap<>();
            int platmaps = 0;
            CityWorldGenerator gen = planGenerator(style);
            for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx += PlatMap.Width) {
                for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz += PlatMap.Width) {
                    PlatMap platmap = gen.getPlatMap(cx, cz);
                    platmaps++;
                    contexts.merge(platmap.context.getClass().getSimpleName(), 1, Integer::sum);
                    for (int x = 0; x < PlatMap.Width; x++)
                        for (int z = 0; z < PlatMap.Width; z++) {
                            PlatLot lot = platmap.getLot(x, z);
                            if (lot != null)
                                lots.merge(lot.getClass().getSimpleName(), 1, Integer::sum);
                        }
                }
            }
            String key = "plan." + style;
            // The wilderness verdict the structure filter judges by (CityWorldGenerator.isWildernessAt: a DRY plan
            // with the structure reservations off) against the real plan. Reservations only add nature, so dry-wild
            // must mean real NatureContext — anything else would stand a wilderness-only structure in the city.
            // (The terrain alone was tried first and put 17 of 472 platmaps in LOWRISE: bunkers on a mountain.)
            if (gen.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal) {
                int dryWild = 0, planWild = 0;
                Map<String, Integer> wrong = new TreeMap<>();
                for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx += PlatMap.Width)
                    for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz += PlatMap.Width) {
                        boolean dry = gen.isWildernessAt(cx, cz);
                        var context = gen.getPlatMap(cx, cz).context;
                        boolean plan = context instanceof me.daddychurchill.CityWorld.Context.NatureContext;
                        if (dry)
                            dryWild++;
                        if (plan)
                            planWild++;
                        if (dry && !plan)
                            wrong.merge(context.getClass().getSimpleName(), 1, Integer::sum);
                    }
                report.put(key + ".wild.dry", Integer.toString(dryWild));
                report.put(key + ".wild.plan", Integer.toString(planWild));
                if (!wrong.isEmpty())
                    fail(style + ": platmap(s) wild by the dry plan but built in the real one — "
                            + "a wilderness-only structure would stand in the city: " + wrong);
            }
            report.put(key + ".platmaps", Integer.toString(platmaps));
            report.put(key + ".contexts", contexts.toString());
            report.put(key + ".lots", lots.toString());
            // The hash is what versions are compared on: same seed must mean the same city plan,
            // whatever blocks the version happens to ship.
            report.put(key + ".hash", Integer.toHexString((contexts.toString() + lots.toString()).hashCode()));
            if (contexts.isEmpty() || lots.isEmpty())
                fail(style + " planned nothing at all");
        }
    }

    /**
     * The {@code cityworld:city} dimension ({@code /cityworld}) must really be the overworld's twin at runtime:
     * its context built from the overworld's generator ({@code twin_of}), with the overworld's style, and
     * pristine. The plan-only check below cannot see this wiring.
     */
    private void checkTwinDimension(MinecraftServer server) {
        ServerLevel city = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                new net.minecraft.resources.ResourceLocation(CityWorldMod.MODID, "city")));
        if (city == null) {
            fail("the cityworld:city dimension (/cityworld) is not loaded");
            return;
        }
        if (!(city.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cityGen)
                || !(server.overworld().getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator overGen)) {
            fail("cityworld:city or the overworld is not a CityWorld generator");
            return;
        }
        CityWorldGenerator twin = cityGen.getContext(city);
        CityWorldGenerator source = overGen.getContext(server.overworld());
        report.put("twin.dimension.resolved", Boolean.toString(cityGen.isTwinResolved()));
        report.put("twin.dimension.style", twin.worldStyle + " (overworld " + source.worldStyle + ")");
        report.put("twin.dimension.pristine", Boolean.toString(twin.getSettings().pristine));
        if (!cityGen.isTwinResolved())
            fail("cityworld:city did not take its style/settings from the overworld (twin_of unresolved)");
        if (twin.worldStyle != source.worldStyle)
            fail("cityworld:city plans as " + twin.worldStyle + " but the overworld is " + source.worldStyle);
        if (!twin.getSettings().pristine || twin.getSettings().includeDecayedBuildings || twin.getSettings().includeOvergrowth
                || twin.getSettings().styleForcedOvergrowth)
            fail("cityworld:city is not pristine (decay or overgrowth still on)");
    }

    /**
     * An Apocalypse's damage is its settings' to say (8.2), and the style's own while they do not: whether a world made
     * before 8.2 keeps the style's, the ruined Nether stays the harder, and the Customize screen's style switch and an
     * export from either realm carry the number on.
     */
    private void checkApocalypseDamage() {
        var base = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        var asked = base.withDecay(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay(1.1, 0.6, 0.07, 0.1));
        StringBuilder seen = new StringBuilder();
        String[][] expected = {
                // what was asked for, the style, whether the world is from 8.2: building / road / whole roads / burning
                { "unset", "APOCALYPSE", "old", "0.5/0.4/0.3/false" }, { "unset", "APOCALYPSE", "new", "0.5/0.4/0.3/false" },
                { "asked", "APOCALYPSE", "old", "0.5/0.4/0.3/false" }, { "asked", "APOCALYPSE", "new", "1.1/0.6/0.1/true" },
                { "asked", "DESTROYED", "new", "1.1/1.1/0.1/true" }, { "asked", "MODERN", "new", "1.1/0.6/0.1/true" } };
        for (String[] row : expected) {
            var settings = new me.daddychurchill.CityWorld.CityWorldSettings(WorldStyle.valueOf(row[1]),
                    java.util.Optional.empty(), row[0].equals("asked") ? asked : base);
            if (row[2].equals("new"))
                settings.takeOwnDecay();
            String got = settings.buildingDecayIntensity + "/" + settings.roadDecayIntensity + "/"
                    + settings.oddsOfPristineRoad + "/" + settings.includeDecayedFires;
            seen.append(row[0]).append(' ').append(row[1]).append(' ').append(row[2]).append(' ').append(got).append("; ");
            if (!got.equals(row[3]))
                fail("the damage of a " + row[1] + " world, " + row[0] + ", made " + (row[2].equals("new") ? "with" : "before")
                        + " 8.2: " + got + " (expected " + row[3] + ")");
        }
        report.put("decay.damage", seen.toString().trim());

        CityWorldGenerator nether = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.of(true), asked, me.daddychurchill.CityWorld.compat.Environment.NETHER);
        nether.getSettings().takeOwnDecay();
        if (nether.getSettings().buildingDecayIntensity != 2.2 || nether.getSettings().roadDecayIntensity != 1.2
                || nether.getSettings().oddsOfPristineRoad != 0.0)
            fail("the ruined Nether of an Apocalypse at 1.1 / 0.6 is at " + nether.getSettings().buildingDecayIntensity
                    + " / " + nether.getSettings().roadDecayIntensity + " (expected 2.2 / 1.2, no road whole)");
        if (!nether.getSettings().toData().decay().equals(asked.decay()))
            fail("settings exported from the ruined Nether have its damage, not their world's: "
                    + nether.getSettings().toData().decay());
        var switched = me.daddychurchill.CityWorld.CityWorldSettings.styleSettings(WorldStyle.APOCALYPSE, asked).decay();
        if (!switched.equals(asked.decay()))
            fail("the Customize screen's switch to Apocalypse loses a pack's damage: " + switched);
    }

    /**
     * The ruined-city Nether plans the overworld's city (lot for lot) but draws it as the Nether: Nether ore
     * and cover providers, and ruined harder than the world it mirrors. The mirrored world is checked to be
     * ruined at all first, so "harder" cannot pass by comparing zero with zero.
     */
    private void checkNetherTwin() {
        var data = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        CityWorldGenerator overworld = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.empty(), data);
        CityWorldGenerator nether = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.of(true), data, me.daddychurchill.CityWorld.compat.Environment.NETHER);
        if (overworld.getSettings().buildingDecayIntensity <= 0)
            fail("APOCALYPSE has no building decay, so the Nether's 'harder' comparison would prove nothing");
        if (!(nether.oreProvider instanceof me.daddychurchill.CityWorld.Plugins.OreProvider_Nether)
                || !(nether.coverProvider instanceof me.daddychurchill.CityWorld.Plugins.CoverProvider_Nether))
            fail("the Nether environment did not load the Nether ore/cover providers");
        if (nether.getSettings().buildingDecayIntensity <= overworld.getSettings().buildingDecayIntensity
                || nether.overgrows() || !nether.getSettings().includeDecayedRoads)
            fail("the ruined-city Nether is not ruined harder than its overworld");
        int lots = 0, differ = 0;
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx += PlatMap.Width)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz += PlatMap.Width) {
                PlatMap a = overworld.getPlatMap(cx, cz), b = nether.getPlatMap(cx, cz);
                for (int x = 0; x < PlatMap.Width; x++)
                    for (int z = 0; z < PlatMap.Width; z++) {
                        PlatLot la = a.getLot(x, z), lb = b.getLot(x, z);
                        lots++;
                        String na = la == null ? "-" : la.getClass().getSimpleName();
                        String nb = lb == null ? "-" : lb.getClass().getSimpleName();
                        if (!na.equals(nb))
                            differ++;
                    }
            }
        report.put("nether.lots", Integer.toString(lots));
        report.put("nether.differ", Integer.toString(differ));
        if (differ > 0)
            fail("the ruined-city Nether plans a different city: " + differ + " of " + lots + " lots differ");
    }

    /**
     * The Nether the Customize toggle and the pack lock build in code must survive level.dat: encode the
     * dimensions through {@code WorldDimensions.CODEC} and decode them back, and it must still be a CityWorld
     * generator in the nether environment, twinned to the overworld, on the 1:1 dimension type.
     */
    private void checkRuinedNetherStem(MinecraftServer server) {
        var registries = server.registryAccess();
        var stem = me.daddychurchill.CityWorld.worldgen.CityWorldRealms.ruinedNether(registries);
        // WorldDimensions.CODEC refuses a set with no overworld ("Overworld settings missing"), so encode the
        // server's own overworld alongside the Nether, as level.dat does.
        var overworldStem = registries.lookupOrThrow(net.minecraft.core.registries.Registries.LEVEL_STEM)
                .getOrThrow(net.minecraft.world.level.dimension.LevelStem.OVERWORLD).value();
        // 1.20.1's WorldDimensions is a record over a Registry, not a Map.
        var stems = new net.minecraft.core.MappedRegistry<net.minecraft.world.level.dimension.LevelStem>(
                net.minecraft.core.registries.Registries.LEVEL_STEM, com.mojang.serialization.Lifecycle.stable());
        stems.register(net.minecraft.world.level.dimension.LevelStem.OVERWORLD, overworldStem,
                com.mojang.serialization.Lifecycle.stable());
        stems.register(net.minecraft.world.level.dimension.LevelStem.NETHER, stem,
                com.mojang.serialization.Lifecycle.stable());
        stems.freeze();
        var dims = new net.minecraft.world.level.levelgen.WorldDimensions(stems);
        var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, registries);
        var encoded = net.minecraft.world.level.levelgen.WorldDimensions.CODEC.codec().encodeStart(ops, dims);
        if (encoded.error().isPresent()) {
            fail("the ruined-city Nether stem does not encode: " + encoded.error().get().message());
            return;
        }
        String json = encoded.result().orElseThrow().toString();
        report.put("nether.stem.json", json.length() > 400 ? json.substring(0, 400) : json);
        var decoded = net.minecraft.world.level.levelgen.WorldDimensions.CODEC.codec()
                .parse(ops, encoded.result().orElseThrow());
        if (decoded.error().isPresent()) {
            fail("the ruined-city Nether stem does not decode: " + decoded.error().get().message());
            return;
        }
        var back = decoded.result().orElseThrow().get(net.minecraft.world.level.dimension.LevelStem.NETHER).orElse(null);
        if (back == null || !(back.generator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator)
                || !back.type().is(me.daddychurchill.CityWorld.worldgen.CityWorldRealms.RUINED_NETHER_TYPE)
                || !json.contains("\"environment\":\"nether\"") || !json.contains("\"twin_of\":\"minecraft:overworld\""))
            fail("the ruined-city Nether stem did not round-trip as a nether-environment CityWorld twin on ruined_nether");
    }

    /**
     * The End: vanilla's islands with the city on the flat of them. Every claim the design rests on, checked
     * against the live dimension — that the presets ship it at all, that {@code EndTerrain} still reproduces
     * vanilla's terrain to the block (a Minecraft version that reshapes the End's noise router breaks that
     * silently, and the planner would then build on air), that structures land on land, that the dragon's zone
     * stays unplanned, and that nothing digs into an island a few dozen blocks thick.
     */
    private void checkEnd(MinecraftServer server) {
        ServerLevel end = server.getLevel(net.minecraft.world.level.Level.END);
        if (end == null || !(end.getChunkSource().getGenerator()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator generator)) {
            fail("the End is not a CityWorld generator — the world presets should ship CityWorld's End by default");
            return;
        }
        CityWorldGenerator context = generator.getContext(end);
        report.put("end.shape", context.shapeProvider.getCollectionName());
        if (context.endTerrain == null
                || !(context.shapeProvider instanceof me.daddychurchill.CityWorld.Plugins.ShapeProvider_TheEnd)) {
            fail("the End's context has no EndTerrain / is not shaped by ShapeProvider_TheEnd");
            return;
        }
        var settings = context.getSettings();
        if (settings.includeMines || settings.includeSewers || settings.includeCisterns
                || settings.includeBunkers || settings.includeCaves)
            fail("the End still digs: mines/sewers/cisterns/bunkers/caves must all be off there");
        // Pristine whatever it mirrors — the flag is only ever set by the decay override, so this proves the
        // override reached the End's settings, even on a test world whose overworld is not ruined to begin with.
        report.put("end.pristine", Boolean.toString(settings.pristine));
        if (!settings.pristine || settings.includeDecayedBuildings || settings.includeDecayedRoads
                || settings.includeOvergrowth)
            fail("the End is not pristine: it must never decay or overgrow, whatever the overworld does");
        int endBlocks = me.daddychurchill.CityWorld.Support.MaterialTags
                .resolve(me.daddychurchill.CityWorld.Support.MaterialTags.BUILD_END_STONES).size();
        report.put("end.palette.blocks", Integer.toString(endBlocks));
        if (endBlocks == 0)
            fail("#cityworld:build/end_stones resolved empty — the End's palette would silently be the overworld's");

        // EndTerrain against vanilla's own answer (getBaseHeight delegates to the vanilla End generator).
        int columns = 0, wrong = 0;
        var random = end.getChunkSource().randomState();
        for (int i = 0; i < 12; i++)
            for (int j = 0; j < 12; j++) {
                int x = (70 + i * 3) * 16 + (i * 7 + 3) % 16, z = (-18 + j * 3) * 16 + (j * 5 + 1) % 16;
                int height = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                        end, random);
                int top = height <= end.getMinBuildHeight() ? 0 : height - 1;
                columns++;
                if (top != context.endTerrain.topAt(x, z))
                    wrong++;
            }
        report.put("end.terrain.columns", Integer.toString(columns));
        report.put("end.terrain.wrong", Integer.toString(wrong));
        if (wrong > 0)
            fail("EndTerrain disagrees with vanilla's End terrain in " + wrong + " of " + columns
                    + " columns — the End's noise router changed shape; see EndTerrain");

        // The plan, outside the dragon's zone: cities exist, and only roads (bridges) stand wholly over the void.
        int island = 0, built = 0, adrift = 0;
        for (int cx = 70; cx < 110; cx++)
            for (int cz = -20; cz < 20; cz++) {
                int solid = 0;
                for (short top : context.endTerrain.chunkTops(cx, cz))
                    if (top > 0)
                        solid++;
                if (solid > 0)
                    island++;
                var lot = context.getPlatMap(cx, cz).getMapLot(cx, cz);
                if (lot == null || lot.style == me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE)
                    continue;
                built++;
                if (solid == 0 && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.ROAD)
                    adrift++;
            }
        report.put("end.plan.islandChunks", Integer.toString(island));
        report.put("end.plan.builtChunks", Integer.toString(built));
        if (built == 0)
            fail("the End plans no city at all over 1,600 chunks of outer islands");
        if (adrift > 0)
            fail(adrift + " End lots that are not roads are planned over pure void");

        // The dragon's zone is vanilla's alone: nothing may be planned inside it.
        int central = 0;
        for (int cx = -64; cx <= 64; cx += 2)
            for (int cz = -64; cz <= 64; cz += 2) {
                if (cx * cx + cz * cz > 64 * 64)
                    continue;
                var lot = context.getPlatMap(cx, cz).getMapLot(cx, cz);
                if (lot != null && lot.style != me.daddychurchill.CityWorld.Plats.PlatLot.LotStyle.NATURE)
                    central++;
            }
        report.put("end.plan.centralLots", Integer.toString(central));
        if (central > 0)
            fail(central + " lots are planned inside the dragon's zone, which must stay vanilla's");
    }

    /**
     * The pre-apocalypse twin ({@code /cityworld}): APOCALYPSE planned again with {@code decayed=false} must be
     * the same city lot for lot, and must really be pristine. The ruined original is checked to really be
     * ruined first — otherwise "no difference" would prove nothing.
     */
    private void checkPristineTwin() {
        var data = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        CityWorldGenerator ruined = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.empty(), data);
        CityWorldGenerator pristine = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.of(false), data);
        // (overgrowth: the style's default from 7.4, not forced, so asked of the generator: a plan-only one is a
        // world made before 7.4, which still has it forced on)
        if (!ruined.isApocalypseStyle() || !ruined.getSettings().includeDecayedBuildings || !ruined.overgrows())
            fail("APOCALYPSE is not ruined, so the pristine-twin comparison would prove nothing");
        if (pristine.isApocalypseStyle() || pristine.getSettings().includeDecayedBuildings
                || pristine.getSettings().includeDecayedRoads || pristine.overgrows())
            fail("the pristine twin (decayed=false) of APOCALYPSE still decays, overgrows or reads as apocalypse");
        int lots = 0, differ = 0;
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx += PlatMap.Width)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz += PlatMap.Width) {
                PlatMap a = ruined.getPlatMap(cx, cz), b = pristine.getPlatMap(cx, cz);
                for (int x = 0; x < PlatMap.Width; x++)
                    for (int z = 0; z < PlatMap.Width; z++) {
                        PlatLot la = a.getLot(x, z), lb = b.getLot(x, z);
                        lots++;
                        String na = la == null ? "-" : la.getClass().getSimpleName();
                        String nb = lb == null ? "-" : lb.getClass().getSimpleName();
                        if (!na.equals(nb))
                            differ++;
                    }
            }
        report.put("twin.lots", Integer.toString(lots));
        report.put("twin.differ", Integer.toString(differ));
        if (differ > 0)
            fail("the pristine twin plans a different city: " + differ + " of " + lots + " lots differ");
    }

    /**
     * The biome map must be genuinely <b>three-dimensional</b>, and the cave pool must be reachable.
     *
     * <p>This is the canary for the thing that kept vanilla structures from ever placing: CityWorld
     * used to classify columns in {@code createBiomes} and leave {@code BiomeSource.getNoiseBiome} a
     * constant stub — but {@code getNoiseBiome} is the method {@code Structure.isValidBiome} consults,
     * so every structure was gated against one biome at every height. A regression here would be
     * invisible in a world you fly around: the surface would look completely normal.
     *
     * <p>It asks the biome source directly rather than loading chunks. That is not "predicting the
     * world" — the source <em>is</em> the thing under test, and querying it costs no chunk generation,
     * so the sweep can cover kilometres instead of the 169 chunks the block survey manages. The cave
     * pool is patchy by design ({@link CaveRegions}), so a survey the size of the block one would find
     * nothing and the check would fail at random.
     *
     * <p>Both assertions are presence-based, per this harness's rule: "at least one" and "any of",
     * never an exact count.
     */
    private void checkBiomeDepth(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        BiomeSource source = generator.getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();

        report.put("biome.possible", Integer.toString(source.possibleBiomes().size()));

        // The pool as this Minecraft version actually resolved it — sulfur caves is 26.2+, so this
        // legitimately differs between versions and is reported rather than asserted.
        java.util.Set<String> poolNames = new java.util.TreeSet<>();
        if (source instanceof CityWorldBiomes cityBiomes)
            cityBiomes.cavePool().biomes().forEach(
                    h -> h.unwrapKey().ifPresent(k -> poolNames.add(k.location().getPath())));
        report.put("biome.cavePool", poolNames.toString());
        if (poolNames.isEmpty())
            fail("the cityworld:cave_pool tag resolved to nothing — no cave biomes at all, so ancient "
                    + "cities cannot place and cave decoration has nothing to key off");

        // A cave band that reaches the floor answers below it as well: Alex's Caves sizes each cave by how far its biome
        // runs sideways at a height that can be under the floor (the abyssal chasm asks at about y -94), and a band
        // that stopped at -64 cut every trench to a few blocks (owner's look, 2026-11-07). Deep dark is a floor band on
        // every line, so it stands in for Alex's biomes, which no dev runtime has.
        int underFloorChecked = 0, underFloorKept = 0;
        for (int x = -BIOME_SWEEP_BLOCKS; x <= BIOME_SWEEP_BLOCKS; x += BIOME_SWEEP_STEP)
            for (int z = -BIOME_SWEEP_BLOCKS; z <= BIOME_SWEEP_BLOCKS; z += BIOME_SWEEP_STEP) {
                int qx = QuartPos.fromBlock(x), qz = QuartPos.fromBlock(z);
                if (!biomeName(source, qx, QuartPos.fromBlock(-60), qz, sampler).equals("deep_dark"))
                    continue;
                underFloorChecked++;
                if (biomeName(source, qx, QuartPos.fromBlock(-94), qz, sampler).equals("deep_dark"))
                    underFloorKept++;
            }
        report.put("biome.underFloor", underFloorKept + "/" + underFloorChecked);
        if (underFloorKept < underFloorChecked)
            fail("a cave biome reaching the floor stops there: " + underFloorKept + " of " + underFloorChecked
                    + " deep dark columns are still deep dark under it (Alex's Caves' trenches shrink to holes)");

        Map<String, Integer> deepBiomes = new TreeMap<>();
        Map<String, Integer> surfaceBiomes = new TreeMap<>();
        int columns = 0, columnsVaryingWithDepth = 0, poolHits = 0;

        for (int x = -BIOME_SWEEP_BLOCKS; x <= BIOME_SWEEP_BLOCKS; x += BIOME_SWEEP_STEP)
            for (int z = -BIOME_SWEEP_BLOCKS; z <= BIOME_SWEEP_BLOCKS; z += BIOME_SWEEP_STEP) {
                columns++;
                int qx = QuartPos.fromBlock(x), qz = QuartPos.fromBlock(z);
                String surface = biomeName(source, qx, QuartPos.fromBlock(BIOME_SWEEP_SURFACE_Y), qz, sampler);
                surfaceBiomes.merge(surface, 1, Integer::sum);

                boolean varies = false;
                for (int y : BIOME_SWEEP_DEPTHS) {
                    String deep = biomeName(source, qx, QuartPos.fromBlock(y), qz, sampler);
                    deepBiomes.merge(deep, 1, Integer::sum);
                    if (!deep.equals(surface))
                        varies = true;
                    if (poolNames.contains(deep))
                        poolHits++;
                }
                if (varies)
                    columnsVaryingWithDepth++;
            }

        report.put("biome.sweep.columns", Integer.toString(columns));
        report.put("biome.sweep.varyingWithDepth", Integer.toString(columnsVaryingWithDepth));
        report.put("biome.sweep.surface", surfaceBiomes.keySet().toString());
        report.put("biome.sweep.deep", deepBiomes.keySet().toString());
        report.put("biome.sweep.poolHits", Integer.toString(poolHits));

        // The climate itself, not just which biomes exist. climateWarmth leans the temperature field
        // warm, and "did it actually move, and by how much" is only answerable as a mean — a list of
        // distinct biomes shows presence, never proportion.
        if (level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator gen) {
            CityWorldGenerator ctx = gen.getContext(level);
            double sum = 0; int n = 0, warm = 0, cold = 0;
            for (int x = -BIOME_SWEEP_BLOCKS; x <= BIOME_SWEEP_BLOCKS; x += BIOME_SWEEP_STEP)
                for (int z = -BIOME_SWEEP_BLOCKS; z <= BIOME_SWEEP_BLOCKS; z += BIOME_SWEEP_STEP) {
                    double t = ctx.getTemperature(x, z);
                    sum += t; n++;
                    if (t >= 0.6) warm++;
                    else if (t < 0.35) cold++;
                }
            report.put("climate.meanTemperature", String.format("%.4f", sum / Math.max(1, n)));
            report.put("climate.warmColumnsPct", Integer.toString(warm * 100 / Math.max(1, n)));
            report.put("climate.coldColumnsPct", Integer.toString(cold * 100 / Math.max(1, n)));
            report.put("climate.warmthSetting", String.format("%.2f", ctx.getSettings().climateWarmth));
        }

        if (columnsVaryingWithDepth == 0)
            fail("biome never varies with depth across " + columns
                    + " columns — getNoiseBiome is still answering per column (2D), so structures "
                    + "are gated against the surface biome at every height");
        if (poolHits == 0)
            fail("no cave-pool biome (" + poolNames + ") anywhere in the sweep — "
                    + "deep_dark unreachable means ancient cities can never place");

        checkCaveDecorationVocabulary(level);
        checkTerraBlender(level, source, sampler);
        checkWideBiomeCoverage(level, source, sampler);
    }

    /**
     * How much of an installed TerraBlender mod's biome set CityWorld can actually reach.
     *
     * <p><b>Reachability is the measurement that matters, not presence.</b> Vanilla's climate points
     * have seven axes and CityWorld models a subset; if the mapping from CityWorld's climate into those
     * axes is too narrow, the parameter list keeps returning the same handful of biomes and the
     * integration looks like it works while doing almost nothing. That failure is silent — no
     * exception, no missing mod, just a suspiciously dull world. So this reports **harvested vs
     * actually reachable** and lets a human judge the ratio.
     *
     * <p>Reports only, never fails: with no TerraBlender installed the honest answer is zero, and that
     * is not a fault.
     */
    private void checkTerraBlender(ServerLevel level, BiomeSource source, Climate.Sampler sampler) {
        report.put("terraBlender.modPresent", Boolean.toString(
                me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge.present()));
        if (!(source instanceof me.daddychurchill.CityWorld.worldgen.CityWorldClimateBiomeSource climate))
            return;
        // the pack preset's foreign points (Terralith, Grand Terrain): 0 in the dev runtime, which has neither
        report.put("biome.preset.foreignPoints", Long.toString(climate.foreignPresetPoints()));
        var bridge = climate.terraBlender();
        if (bridge == null) {
            report.put("terraBlender.harvested", "0");
            return;
        }
        report.put("terraBlender.harvested", Integer.toString(bridge.biomes().size()));

        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            return;
        CityWorldGenerator context = generator.getContext(level);

        // Sweep the same grid the biome sweep uses, asking the bridge directly with CityWorld's axes —
        // so this measures the axis mapping, independent of whether useModdedBiomes is switched on.
        java.util.Set<String> reached = new java.util.TreeSet<>();
        java.util.Set<String> withShare = new java.util.TreeSet<>();
        java.util.Set<String> directOnly = new java.util.TreeSet<>();
        java.util.Set<String> moddedReachable = new java.util.TreeSet<>();
        int shareColumns = 0, total = 0, directGround = 0, shareGround = 0;
        double share = context.getSettings().moddedBiomeShare;
        for (int x = -BIOME_SWEEP_BLOCKS; x <= BIOME_SWEEP_BLOCKS; x += BIOME_SWEEP_STEP)
            for (int z = -BIOME_SWEEP_BLOCKS; z <= BIOME_SWEEP_BLOCKS; z += BIOME_SWEEP_STEP) {
                Climate.TargetPoint target = Climate.target(
                        (float) (context.getTemperature(x, z) * 2.0 - 1.0),
                        (float) (context.getHumidity(x, z) * 2.0 - 1.0),
                        (float) context.getContinentalness(x, z),
                        (float) context.getErosion(x, z),
                        0.0F,
                        (float) context.getWeirdness(x, z));
                var hit = bridge.find(target);
                total++;
                if (hit != null)
                    hit.unwrapKey().ifPresent(k -> reached.add(k.location().toString()));

                // What a player would actually meet: the direct win where there is one, and on the
                // reserved share the modded-only answer. This is the number the share dial exists to
                // move, so measuring only the direct wins would report the feature as doing nothing.
                boolean reserved = share > 0.0 && context.getModdedShare(x, z) < share;
                if (reserved)
                    shareColumns++;
                boolean directWin = hit != null
                        && me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge.isModded(hit);
                if (directWin) {
                    directGround++;
                    hit.unwrapKey().ifPresent(k -> directOnly.add(k.location().toString()));
                }
                // Ask the modded-only list at EVERY point, not just reserved ones: this measures what
                // the share could ever reach, so the answer does not move when the dial does.
                var moddedBest = bridge.findModded(target);
                if (moddedBest != null)
                    moddedBest.unwrapKey().ifPresent(k -> moddedReachable.add(k.location().toString()));

                var effective = directWin ? hit : reserved ? bridge.findModded(target) : null;
                if (effective != null) {
                    shareGround++;
                    effective.unwrapKey().ifPresent(k -> withShare.add(k.location().toString()));
                }
            }
        // ⚠ `reachable` counts EVERY hit, vanilla included — TerraBlender's regions carry vanilla biomes
        // and they win most points. It measures the axis mapping, not what a mod contributes, so it
        // reads far higher than the number of modded biomes a player can actually meet. The two
        // *modded* counts below are the comparable pair, and the honest before/after for the share.
        report.put("terraBlender.reachable", Integer.toString(reached.size()));
        report.put("terraBlender.reachableModdedDirect", Integer.toString(directOnly.size()));
        report.put("terraBlender.reachableWithShare", Integer.toString(withShare.size()));
        report.put("terraBlender.moddedGroundDirectPct",
                total == 0 ? "0" : String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * directGround / total));
        report.put("terraBlender.moddedGroundWithSharePct",
                total == 0 ? "0" : String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * shareGround / total));
        // Who needs an explicit route, independent of the share dial. A biome missing from the
        // MODDED-ONLY lookup is one that loses to other modded biomes wherever it is asked — turning
        // moddedBiomeShare up to 1.0 cannot reach it, so it needs a different mechanism entirely.
        java.util.Set<String> moddedAll = new java.util.TreeSet<>();
        for (var holder : bridge.biomes())
            if (me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge.isModded(holder))
                holder.unwrapKey().ifPresent(k -> moddedAll.add(k.location().toString()));
        // ⚠ Subtract EVERY route a biome could have been seen by, not just the modded-only lookup.
        // Taking the modded-only set alone named 13 biomes as unreachable, two of which (lavender_field,
        // pumpkin_patch) had been observed generating — the two Climate.ParameterList instances break
        // ties differently, so a biome can win the full list at a point where the modded-only list
        // answers with a neighbour. Union of the routes is the honest "was this ever produced".
        java.util.Set<String> everSeen = new java.util.TreeSet<>(moddedReachable);
        everSeen.addAll(directOnly);
        everSeen.addAll(withShare);
        // The cave pool places biomes underground by its own route, which this surface sweep cannot
        // see — spider_nest generates perfectly well and was being reported as needing rescue.
        if (level.getChunkSource().getGenerator().getBiomeSource() instanceof CityWorldBiomes cb)
            cb.cavePool().biomes().forEach(h -> h.unwrapKey()
                    .ifPresent(k -> everSeen.add(k.location().toString())));

        java.util.Set<String> needsHelp = new java.util.TreeSet<>(moddedAll);
        needsHelp.removeAll(everSeen);
        report.put("terraBlender.moddedTotal", Integer.toString(moddedAll.size()));
        report.put("terraBlender.moddedEverSeen", Integer.toString(everSeen.size()));
        report.put("terraBlender.needsAssistance", needsHelp.size() + ": " + needsHelp);

        report.put("terraBlender.shareOfGround",
                total == 0 ? "0" : String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * shareColumns / total));
        analyseUnreachable(bridge, context, reached);
        report.put("terraBlender.reachedSample", reached.stream().limit(200).toList().toString());

        // The share must not become "modded biomes everywhere" — the failure the modded-hit check was
        // added to prevent, which cost swamp 80% of its ground before it was caught.
        if (share > 0.0 && share < 1.0 && total > 0 && shareColumns > total * 0.9)
            fail("the modded share claimed " + shareColumns + " of " + total + " columns at share=" + share
                    + " — the share field is not selective, so CityWorld's own palette is being replaced");
    }

    /**
     * The features the cave-decoration pass will place under a city.
     *
     * <p>This filter is the whole safety argument for that pass, and it is the thing most likely to be
     * quietly wrong. Lush caves keep their character in {@code VEGETAL_DECORATION} — the step that also
     * plants trees, which {@code dripstone_caves} and {@code deep_dark} both carry
     * ({@code trees_plains}, {@code patch_pumpkin}). Keeping only features no non-cave biome has is what
     * stops a city growing a forest down its high street, so the test asserts both halves: the cave
     * vocabulary is present, and nothing tree-shaped survived.
     */
    private void checkCaveDecorationVocabulary(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            return;
        java.util.Set<String> names = new java.util.TreeSet<>();
        generator.caveOnlyFeatures()
                .forEach(h -> h.unwrapKey().ifPresent(k -> names.add(k.location().getPath())));
        report.put("biome.caveFeatures", names.toString());
        // Pool membership, stated outright — an empty pool silently produces nothing, which is
        // indistinguishable from a pool that is working but rare.
        if (level.getChunkSource().getGenerator().getBiomeSource() instanceof CityWorldBiomes cb) {
            var pools = cb.surfacePools();
            report.put("biome.surfacePool", pools.surface().biomes()
                    .map(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList().toString());
            report.put("biome.shorePool", pools.shore().biomes()
                    .map(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList().toString());
        }

        if (names.isEmpty()) {
            fail("no cave-only features resolved — cave biomes would be labelled but never decorated");
            return;
        }
        // A cave biome may legitimately own a tree — BoP's fungal_jungle grows giant mushrooms, and its
        // trees_fungal_jungle is exclusive to it, so the cave-only filter passes it through correctly.
        // Those are safe: the pool only ever assigns a cave biome underground, so the "tree" is a cave
        // tree. What must never appear is a feature belonging to a biome the SURFACE can produce.
        java.util.Set<String> caveOwned = new java.util.TreeSet<>();
        if (level.getChunkSource().getGenerator().getBiomeSource() instanceof CityWorldBiomes cb)
            cb.cavePool().biomes().forEach(
                    h -> h.unwrapKey().ifPresent(k -> caveOwned.add(k.location().getPath())));
        for (String surfaceish : List.of("trees_", "patch_pumpkin", "flower_plains", "patch_grass_plain"))
            for (String name : names) {
                if (!(name.startsWith(surfaceish) || name.equals(surfaceish)))
                    continue;
                if (caveOwned.stream().anyMatch(name::contains))
                    continue; // named for a cave biome — its own, and only placed underground
                fail("cave decoration would place '" + name + "' — a surface feature reached the "
                        + "cave-only set, so cities will grow trees and pumpkins on their roads");
            }
        if (names.stream().noneMatch(n -> n.contains("lush") || n.contains("dripstone") || n.contains("sculk")))
            fail("the cave-only set has none of lush/dripstone/sculk (" + names
                    + ") — the filter is excluding the very features the pass exists to place");
    }

    /**
     * The vanilla structures a CityWorld world keeps must survive selection, be positioned off the
     * <em>world</em> seed, and actually put blocks in the ground.
     *
     * <p>Three distinct things can break here, and only the third is visible from a player's chair:
     * <ul>
     *   <li><b>Selection</b> — a set is dropped if the biome source cannot produce any of its biomes.
     *       Ancient cities are the canary: they are gated on {@code deep_dark}, so if the cave pool
     *       regresses they vanish from this list with no other symptom.
     *   <li><b>Seeding</b> — strongholds are laid out on concentric rings from a seed that
     *       {@code createForFlat} hardcodes to {@code 0L}. Non-empty ring positions prove the normal,
     *       level-seeded path is in use; the first ring position is recorded so a human diffing two
     *       reports can see it move if that regresses.
     *   <li><b>Placement</b> — starts are decided at one chunk stage and the blocks are laid down in
     *       {@code applyBiomeDecoration}, which CityWorld overrides. Getting the first two right and
     *       the third wrong yields structures sliced to a few chunks, which reads like corrupt
     *       worldgen. Hence the read-back below: find a chunk the placement math claims, generate it,
     *       and look for the structure's own block entities.
     * </ul>
     */
    /**
     * The forecast must equal what vanilla stores. {@code StructureForecast} makes vanilla's own
     * {@code createStructures} call ahead of any chunk; the planner reserves and the pad shapes from
     * it, so if it ever drifted from the real start the city would build over a structure while
     * looking exactly like a working world. Compared on footprint, floor and piece count -- never
     * {@code maxY}, which a reloaded TERRAIN_MATCHING piece rebuilds without the growth the
     * assembler gave it (measured 2026-09-23, PORTING.md "PLAN (2026-09-23 night)").
     */
    /**
     * {@code getBaseHeight} answers from the shaper's height directly (6.12: the full-column scan cost ~760 µs a
     * call, on the server thread for /locate); this proves it still says what the column says, for both kinds of
     * heightmap, over a spread of columns that includes flooded ones.
     */
    private void checkBaseHeight(MinecraftServer server) {
        ServerLevel level = level(server);
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cw))
            return;
        var random = level.getChunkSource().randomState();
        int checked = 0, wrong = 0, flooded = 0;
        for (int i = 0; i < 400; i++) {
            int x = (i % 20) * 97 - 1000, z = (i / 20) * 113 - 1100;
            for (var type : new net.minecraft.world.level.levelgen.Heightmap.Types[] {
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                    net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG }) {
                var column = cw.getBaseColumn(x, z, level, random);
                var isOpaque = type.isOpaque();
                int scanned = level.getMinBuildHeight();
                for (int y = (level.getMaxBuildHeight() - 1); y >= level.getMinBuildHeight(); y--)
                    if (isOpaque.test(column.getBlock(y))) {
                        scanned = y + 1;
                        break;
                    }
                int fast = cw.getBaseHeight(x, z, type, level, random);
                checked++;
                if (fast != scanned)
                    wrong++;
            }
            if (cw.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, random)
                    != cw.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, random))
                flooded++;
        }
        report.put("baseHeight.checked", Integer.toString(checked));
        report.put("baseHeight.floodedColumns", Integer.toString(flooded));
        if (wrong > 0)
            fail("getBaseHeight disagrees with its own column scan at " + wrong + " of " + checked + " asks");
    }

    /**
     * A set 7.0's deep oceans add (buried treasure is a candidate in one chunk in a hundred): left out of the forecast
     * scan, which looks for land structures near spawn and would spend its whole budget on chunks with no sea.
     */
    private static boolean oceanSet(Holder<StructureSet> set) {
        return set.unwrapKey().map(k -> me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.OCEAN_STRUCTURE_SETS
                .contains(k.location().toString())).orElse(false);
    }

    private void checkForecast(MinecraftServer server, ChunkGeneratorStructureState state) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw) || cw.forecast() == null) {
            fail("no structure forecast on the overworld generator");
            return;
        }
        var forecast = cw.forecast();
        if (!forecast.available()) {
            fail("the structure forecast could not bind to the overworld level");
            return;
        }
        int compared = 0, matched = 0, examined = 0;
        java.util.List<String> mismatches = new java.util.ArrayList<>();
        outer:
        for (int r = 0; r <= STRUCTURE_SCAN_CHUNKS && compared < 6; r++)
            for (int cx = -r; cx <= r; cx++)
                for (int cz = -r; cz <= r; cz++) {
                    if (Math.max(Math.abs(cx), Math.abs(cz)) != r)
                        continue;
                    // a set kept to the wild (every set, in a world made with 7.3 or later) has no start in a
                    // chunk the city plans: such a candidate holds nothing to compare, and the cap below would be
                    // spent on the city round spawn
                    boolean candidate = false;
                    Boolean wild = null;
                    for (Holder<StructureSet> set : state.possibleStructureSets())
                        if (!(set.value().placement() instanceof ConcentricRingsStructurePlacement)
                                && !oceanSet(set) && set.value().placement().isStructureChunk(state, cx, cz)) {
                            if (cw.keepsOutOfCities(set)) {
                                if (wild == null)
                                    wild = cw.isWildernessAt(level, cx, cz);
                                if (!wild)
                                    continue;
                            }
                            candidate = true;
                        }
                    if (!candidate)
                        continue;
                    if (++examined > STRUCTURE_SCAN_CANDIDATES * 3)
                        break outer;
                    final int fx = cx, fz = cz;
                    LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                    var stored = chunk.getAllStarts();
                    var predicted = forecast.startsAt(cx, cz);
                    for (var e : stored.entrySet()) {
                        if (!e.getValue().isValid())
                            continue;
                        var a = e.getValue();
                        var f = predicted.stream().filter(p -> p.getStructure() == e.getKey()).findFirst().orElse(null);
                        compared++;
                        String id = String.valueOf(e.getKey());
                        if (f == null) {
                            mismatches.add(id + " at " + cx + "," + cz + ": stored but not forecast");
                            continue;
                        }
                        var ab = a.getBoundingBox();
                        var fb = f.getBoundingBox();
                        boolean same = ab.minX() == fb.minX() && ab.maxX() == fb.maxX() && ab.minZ() == fb.minZ()
                                && ab.maxZ() == fb.maxZ() && ab.minY() == fb.minY()
                                && a.getPieces().size() == f.getPieces().size();
                        if (same)
                            matched++;
                        else
                            mismatches.add(id + " at " + cx + "," + cz + ": forecast " + fb + " x" + f.getPieces().size()
                                    + " vs stored " + ab + " x" + a.getPieces().size());
                    }
                    for (var p : predicted)
                        if (!stored.containsKey(p.getStructure()) || !stored.get(p.getStructure()).isValid()) {
                            compared++;
                            mismatches.add(p.getStructure() + " at " + cx + "," + cz + ": forecast but not stored");
                        }
                    if (compared >= 6)
                        break outer;
                }
        report.put("structures.forecast.compared", Integer.toString(compared));
        report.put("structures.forecast.matched", Integer.toString(matched));
        report.put("structures.forecast.origins", Integer.toString(forecast.size()));
        if (compared == 0)
            fail("the forecast check found no structure start to compare against");
        for (String m : mismatches)
            fail("structure forecast disagrees with the stored start: " + m);
    }

    /**
     * The structure choice (settings "structures", the Customize screen's Structures page): the install's sets are
     * listed with the tag's defaults, a choice overrules the tag set by set, survives its codec, and a set
     * switched on reaches vanilla's structure state — villages, which CityWorld does not place by default.
     */
    private void checkStructureChoices(MinecraftServer server) {
        ServerLevel level = server.overworld();
        var entries = me.daddychurchill.CityWorld.worldgen.StructureChoices.list(server.registryAccess());
        Map<String, Boolean> inTag = new TreeMap<>();
        for (var entry : entries)
            inTag.put(entry.id(), entry.byDefault());
        long byDefault = inTag.values().stream().filter(on -> on).count();
        report.put("structures.choices", entries.size() + " sets, " + byDefault + " on by default");
        if (inTag.get("minecraft:villages") == null || !Boolean.TRUE.equals(inTag.get("minecraft:strongholds"))) {
            fail("the structure list should hold villages and strongholds (on by default): villages="
                    + inTag.get("minecraft:villages") + " strongholds=" + inTag.get("minecraft:strongholds"));
            return;
        }
        // Off as shipped; a dev instance may carry a datapack that tags them (run/mods has had one), and then
        // there is nothing for "allow" to add — the rest of the check still holds.
        boolean villagesTagged = inTag.get("minecraft:villages");
        for (var entry : entries)
            if (entry.id().equals("minecraft:villages") && !entry.realms().contains("Overworld"))
                fail("villages should read as an overworld structure set, got " + entry.realms());

        var none = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.DEFAULT;
        var choice = none.with(Map.of("minecraft:villages", true, "minecraft:strongholds", false,
                "minecraft:ancient_cities", true), inTag);
        if (!choice.allow().equals(villagesTagged ? List.of() : List.of("minecraft:villages"))
                || !choice.deny().equals(List.of("minecraft:strongholds")))
            fail("a structure choice should store only its differences from the tag, got allow=" + choice.allow()
                    + " deny=" + choice.deny());
        var json = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.CODEC
                .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, choice).result();
        var back = json.flatMap(j -> me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, j).result());
        if (back.isEmpty() || !back.get().equals(choice))
            fail("a structure choice did not survive its codec: " + json + " -> " + back);

        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        var all = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        ChunkGeneratorStructureState chosen = ChunkGeneratorStructureState.createForNormal(state.randomState(),
                state.getLevelSeed(), level.getChunkSource().getGenerator().getBiomeSource(),
                me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.onlyAllowed(all, choice));
        java.util.Set<String> placed = new java.util.TreeSet<>();
        for (Holder<StructureSet> set : chosen.possibleStructureSets())
            set.unwrapKey().ifPresent(k -> placed.add(k.location().toString()));
        report.put("structures.chosen", placed.toString());
        if (!placed.contains("minecraft:villages"))
            fail("villages switched on by the structure choice did not reach the structure state: " + placed);
        if (placed.contains("minecraft:strongholds"))
            fail("strongholds switched off by the structure choice were still in the structure state");
        if (!placed.contains("minecraft:ancient_cities"))
            fail("a set the choice left alone (ancient cities) dropped out of the structure state: " + placed);
    }

    /**
     * 7.3's structure defaults: a world made now in a style on ordinary ground (the self-test's, from the City
     * preset) places every installed set but {@code #cityworld:off_by_default}'s and keeps them all to the wild,
     * with nothing in its settings saying so; a world stamped before 7.3 reads the same settings and keeps to
     * {@code #cityworld:allowed} with structures in the city; and a settings entry that says either way is obeyed
     * whatever the world's age.
     */
    private void checkStructureDefaults(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
            return;
        var unset = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.DEFAULT;
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.CODEC;
        if (!unset.wildOnly(true) || unset.wildOnly(false) || !unset.placesAll(true)
                || unset.placesAll(false))
            fail("unset structure settings should follow the world's age, both ways");
        var said = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(
                "{\"wildernessOnly\": false, \"placeAll\": false}")).result().orElse(null);
        if (said == null || said.wildOnly(true) || said.placesAll(true))
            fail("structure settings that say false were not obeyed in a new world: " + said);
        var resolved = unset.resolved(true);
        var back = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, resolved).result()
                .flatMap(j -> codec.parse(com.mojang.serialization.JsonOps.INSTANCE, j).result()).orElse(null);
        if (!resolved.equals(back) || !codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, unset)
                .result().map(j -> j.getAsJsonObject().size() == 0).orElse(false))
            fail("structure settings: a resolved choice should survive its codec and an unset one write nothing");
        for (var style : CityWorldGenerator.WorldStyle.values()) {
            boolean wide = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Structures.wideStyle(style);
            boolean want = switch (style) {
                case MODERN, APOCALYPSE, CLASSIC, DESTROYED, SPARSE -> true;
                default -> false;
            };
            if (wide != want)
                fail("style " + style + " takes 7.3's structure defaults: " + wide + ", expected " + want);
        }

        var old = new me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator(cw.getBiomeSource(),
                java.util.Optional.empty(), java.util.Optional.of("modern"), java.util.Optional.empty(),
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
                java.util.Optional.of(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.MADE_WITH_OCEANS));
        var floating = new me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator(cw.getBiomeSource(),
                java.util.Optional.empty(), java.util.Optional.of("floating"), java.util.Optional.empty(),
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
                java.util.Optional.of(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.MADE_WITH));
        if (old.wideStructures())
            fail("a world stamped made_with 7 (7.0 to 7.2) takes 7.3's structure defaults");
        if (floating.wideStructures())
            fail("a Floating world takes 7.3's structure defaults");
        if (!cw.wideStructures()) {
            fail("the self-test world, made from the city preset, does not take 7.3's structure defaults (stamp "
                    + cw.madeWith() + ")");
            return;
        }

        var sets = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        java.util.Set<String> placed = new java.util.TreeSet<>();
        int kept = 0, rings = 0;
        for (Holder<StructureSet> set : level.getChunkSource().getGeneratorState().possibleStructureSets()) {
            set.unwrapKey().ifPresent(k -> placed.add(k.location().toString()));
            if (set.value().placement()
                    instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement)
                rings++;
            else if (cw.keepsOutOfCities(set))
                kept++;
        }
        report.put("structures.defaults", placed.size() + " sets placed, " + kept + " kept to the wild, " + rings
                + " ring set(s) left alone");
        for (String id : List.of("minecraft:villages", "minecraft:strongholds", "minecraft:ancient_cities",
                "minecraft:woodland_mansions", "minecraft:ruined_portals"))
            if (!placed.contains(id))
                fail("a new world should place " + id + " by default: " + placed);
        // (a dev pack in run/mods that tags mineshafts as allowed overrules the off-by-default tag, by design)
        boolean mineshaftsTagged = sets.get(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator
                .ALLOWED_STRUCTURE_SETS).map(tag -> tag.stream().anyMatch(h -> h.unwrapKey()
                        .map(k -> k.location().toString().equals("minecraft:mineshafts")).orElse(false))).orElse(false);
        if (placed.contains("minecraft:mineshafts") != mineshaftsTagged)
            fail("a new world should leave mineshafts out (#cityworld:off_by_default) unless #cityworld:allowed "
                    + "holds them (" + mineshaftsTagged + "): " + placed);
        if (kept + rings != placed.size())
            fail("a new world should keep every placed set to the wild but the ring sets: " + kept + " + " + rings
                    + " of " + placed.size());
        // the three bases, set by set, as the Structures page lists them
        var entries = me.daddychurchill.CityWorld.worldgen.StructureChoices.list(server.registryAccess());
        for (var entry : entries) {
            if (entry.id().equals("minecraft:mineshafts") && (entry.wide() != mineshaftsTagged || !entry.every()))
                fail("mineshafts should be off under 7.3's defaults and on in a vanilla-terrain world: " + entry);
            if (entry.id().equals("minecraft:villages") && !entry.wide())
                fail("villages should be on under 7.3's defaults: " + entry);
            if (entry.as(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.StructureBase.WIDE)
                    .byDefault() != entry.wide())
                fail("a Structures page entry did not take the base it was asked for: " + entry);
        }
        var tagOnly = me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.onlyAllowed(sets, unset);
        var wideView = me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.onlyAllowed(sets, unset,
                me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.StructureBase.WIDE);
        long tagCount = tagOnly.listElements().count(), wideCount = wideView.listElements().count();
        report.put("structures.bases", tagCount + " by the tag, " + wideCount + " by 7.3's defaults, of "
                + sets.listElements().count());
        if (wideCount <= tagCount)
            fail("7.3's defaults should place more sets than #cityworld:allowed: " + wideCount + " vs " + tagCount);
    }

    /**
     * The {@code cityworld:placed_sets} data map: a structure set placed under a {@code mod_loaded} condition
     * (villages, with Cobblemon installed — issue #6). With Cobblemon in {@code run/mods} (the 1.21.1 line's test
     * bed) villages must reach the structure state AND keep to the wild; without it the entry must not have loaded
     * at all, which is the condition doing its job, and villages are placed only if a dev datapack tags them.
     */
    private void checkPlacedSets(MinecraftServer server) {
        ServerLevel level = server.overworld();
        var sets = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var declared = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.declaredPlacedSets(sets);
        report.put("placedSets.declared", declared.toString());
        boolean cobblemon = net.minecraftforge.fml.ModList.get().isLoaded("cobblemon");
        var villages = sets.get(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.STRUCTURE_SET,
                new net.minecraft.resources.ResourceLocation("minecraft:villages"))).orElse(null);
        if (villages == null) {
            fail("no minecraft:villages structure set in the registry");
            return;
        }
        if (!(level.getChunkSource().getGenerator()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw)) {
            fail("the overworld is not a CityWorld generator");
            return;
        }
        java.util.Set<String> placedSets = new java.util.TreeSet<>();
        for (Holder<StructureSet> set : level.getChunkSource().getGeneratorState().possibleStructureSets())
            set.unwrapKey().ifPresent(k -> placedSets.add(k.location().toString()));
        var placed = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.placedSetFor(villages);
        if (cobblemon) {
            if (placed == null || !placed.allow() || !placed.wild())
                fail("Cobblemon is installed but the placed_sets entry for villages did not load as allow+wild: " + placed);
            if (!placedSets.contains("minecraft:villages"))
                fail("Cobblemon is installed but villages did not reach the structure state: " + placedSets);
            if (!cw.keepsOutOfCities(villages))
                fail("villages placed for Cobblemon are not kept to the wild");
            long own = declared.stream().filter(d -> d.startsWith("cobblemon:")).count();
            long ownPlaced = placedSets.stream().filter(d -> d.startsWith("cobblemon:")).count();
            report.put("placedSets.cobblemon", own + " Cobblemon sets declared, " + ownPlaced
                    + " in the structure state, villages placed and wild");
        } else {
            if (placed != null)
                fail("the placed_sets entry for villages loaded without Cobblemon — its mod_loaded condition was not "
                        + "honoured: " + placed);
            report.put("placedSets.cobblemon", "n/a (Cobblemon not installed; villages placed="
                    + placedSets.contains("minecraft:villages") + ")");
        }
    }

    /**
     * Cobblemon's spawning sees the city: our influence detector sits in Cobblemon's set, the shipped
     * {@code spawn_pool_world} entries (keyed on our markers) loaded into its world pool, and a street chunk's
     * surface carries {@code cityworld:city} + {@code cityworld:street} and counts as civilisation while the
     * sewer under it does not. Without Cobblemon: nothing installed, and the files are inert.
     */
    private void checkCobblemonSpawns(MinecraftServer server) {
        boolean cobblemon = net.minecraftforge.fml.ModList.get().isLoaded("cobblemon");
        boolean installed = me.daddychurchill.CityWorld.worldgen.CobblemonBridge.installed();
        if (!cobblemon) {
            if (installed)
                fail("the Cobblemon spawning influence reports installed without Cobblemon");
            report.put("cobblemon.spawns", "n/a (Cobblemon not installed)");
            return;
        }
        if (!installed)
            fail("Cobblemon is installed but CityWorld's spawning influence is not in its detector set");
        int own = 0, total = 0;
        try {
            Class<?> pools = Class.forName("com.cobblemon.mod.common.api.spawning.CobblemonSpawnPools");
            Object pool = pools.getMethod("getWORLD_SPAWN_POOL").invoke(pools.getField("INSTANCE").get(null));
            List<?> details = (List<?>) pool.getClass().getMethod("getDetails").invoke(pool);
            total = details.size();
            for (Object detail : details) {
                String id = (String) detail.getClass().getMethod("getId").invoke(detail);
                if (id.startsWith("cityworld-"))
                    own++;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail("could not read Cobblemon's world spawn pool: " + e);
        }
        if (own == 0)
            fail("none of CityWorld's cityworld-* spawn entries reached Cobblemon's world spawn pool");
        ServerLevel level = server.overworld();
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        String markers = "no road chunk in the plan radius";
        if (plan != null)
            outer: for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx++)
                for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz++) {
                    if (!(lotAt(plan, cx, cz) instanceof me.daddychurchill.CityWorld.Plats.RoadLot))
                        continue;
                    var info = me.daddychurchill.CityWorld.api.CityWorldAPI.lotAt(level,
                            new BlockPos(cx * 16 + 8, 64, cz * 16 + 8));
                    if (info.isEmpty())
                        continue;
                    java.util.Set<String> street = new java.util.TreeSet<>(), sewer = new java.util.TreeSet<>();
                    boolean civilised = me.daddychurchill.CityWorld.worldgen.CobblemonBridge.markersFor(info.get(),
                            info.get().streetLevel() + 1, street);
                    boolean below = me.daddychurchill.CityWorld.worldgen.CobblemonBridge.markersFor(info.get(),
                            info.get().streetLevel() - 10, sewer);
                    if (!civilised || !street.contains("cityworld:city") || !street.contains("cityworld:street"))
                        fail("a street's surface should be civilised city + street, got " + civilised + " " + street);
                    if (below || !sewer.contains("cityworld:sewer") || !sewer.contains("cityworld:underground"))
                        fail("under a street should be an uncivilised sewer, got " + below + " " + sewer);
                    markers = street + " / " + sewer;
                    break outer;
                }
        report.put("cobblemon.spawns", own + " CityWorld entries of " + total + " in the world pool; influence "
                + (installed ? "installed" : "NOT installed") + "; street " + markers);
    }

    /**
     * Cobblemon's buildings in the plan: with Cobblemon, Pokémon Centers on the streets of the ordinary districts,
     * gyms in the municipal ones and Poké Marts among the shops; without it, none of the three — the pools they need
     * are empty, so their dice are never rolled and the plan is the plan it was.
     */
    private void checkCobblemonLots(MinecraftServer server) {
        boolean cobblemon = net.minecraftforge.fml.ModList.get().isLoaded("cobblemon");
        ServerLevel level = server.overworld();
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        if (plan == null || !plan.isModernStyle()) {
            report.put("cobblemon.lots", "n/a (not a modern-family world)");
            return;
        }
        int centers = 0, gyms = 0, marts = 0;
        java.util.Map<String, Integer> gymTypes = new TreeMap<>();
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx++)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz++) {
                PlatLot lot = lotAt(plan, cx, cz);
                if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.PokecenterLot)
                    centers++;
                else if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.GymLot gym) {
                    gyms++;
                    gymTypes.merge(gym.getType().name(), 1, Integer::sum);
                } else if (lot != null && lot.getShopType() != null
                        && lot.getShopType().trade() == me.daddychurchill.CityWorld.api.ShopTrade.POKEMART)
                    marts++;
            }
        boolean available = me.daddychurchill.CityWorld.Plats.Urban.PokecenterLot.available();
        if (cobblemon != available)
            fail("the healing-machine pool resolves " + available + " but Cobblemon loaded is " + cobblemon);
        if (cobblemon && (centers == 0 || gyms == 0 || marts == 0))
            fail("Cobblemon is installed but the plan has " + centers + " Pokémon Centers, " + gyms + " gyms, " + marts
                    + " Poké Marts");
        if (!cobblemon && (centers + gyms + marts) > 0)
            fail("Cobblemon is not installed but the plan has " + centers + " Pokémon Centers, " + gyms + " gyms, "
                    + marts + " Poké Marts");
        report.put("cobblemon.lots", centers + " Pokémon Centers, " + gyms + " gyms " + gymTypes + ", " + marts
                + " Poké Marts in " + (2 * PLAN_RADIUS + 1) + "^2 chunks" + (cobblemon ? "" : " (Cobblemon not installed)"));
    }

    private void checkStructures(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();

        Map<String, Holder<StructureSet>> sets = new TreeMap<>();
        for (Holder<StructureSet> set : state.possibleStructureSets())
            set.unwrapKey().ifPresent(k -> sets.put(k.location().toString(), set));
        report.put("structures.sets", sets.keySet().toString());

        if (sets.isEmpty()) {
            fail("no structure sets survived selection — no stronghold means no End portal, so eyes "
                    + "of ender have nothing to find");
            return;
        }
        // A set this Minecraft version does not HAVE cannot survive selection, and that is not CityWorld's
        // doing: trial chambers are 1.21+, so demanding them on the 1.20.1 line reported a fault that did
        // not exist. Asking the registry keeps this list honest on every version instead of per-branch.
        var allSets = level.registryAccess()
                .registry(net.minecraft.core.registries.Registries.STRUCTURE_SET).orElse(null);
        for (String wanted : List.of("minecraft:strongholds", "minecraft:trial_chambers", "minecraft:ancient_cities")) {
            if (allSets != null
                    && !allSets.containsKey(new net.minecraft.resources.ResourceLocation(wanted)))
                continue;
            if (!sets.containsKey(wanted))
                fail("structure set " + wanted + " did not survive selection — either it is missing from "
                        + "the cityworld:allowed tag, or the biome source cannot produce any biome it needs");
        }

        // The forecast check runs BEFORE any early return below: 1.20.1 has no trial chambers, and the
        // first placement of this call sat past "if (trials == null) return", so it silently never ran
        // there while the report still read PASS (2026-09-24).
        checkForecast(server, state);
        checkBaseHeight(server);

        // --- seeding: the stronghold rings ---------------------------------------------------------
        Holder<StructureSet> strongholds = sets.get("minecraft:strongholds");
        if (strongholds != null
                && strongholds.value().placement() instanceof ConcentricRingsStructurePlacement rings) {
            List<ChunkPos> ringPositions = state.getRingPositionsFor(rings);
            int count = ringPositions == null ? 0 : ringPositions.size();
            report.put("structures.stronghold.ringPositions", Integer.toString(count));
            if (count == 0)
                fail("stronghold ring positions are empty — nothing for an eye of ender to point at");
            else
                report.put("structures.stronghold.firstRing",
                        ringPositions.get(0).x + "," + ringPositions.get(0).z);
        } else {
            fail("the stronghold set is not on a concentric-rings placement — eyes of ender rely on it");
        }

        // --- placement: does a claimed chunk actually contain structure blocks? --------------------
        Holder<StructureSet> trials = sets.get("minecraft:trial_chambers");
        if (trials == null)
            return;
        StructurePlacement placement = trials.value().placement();
        int examined = 0, withStarts = 0, structureBlockEntities = 0;
        String foundAt = "none";

        outer:
        for (int r = 0; r <= STRUCTURE_SCAN_CHUNKS; r++)
            for (int cx = -r; cx <= r; cx++)
                for (int cz = -r; cz <= r; cz++) {
                    if (Math.max(Math.abs(cx), Math.abs(cz)) != r)
                        continue; // outer ring only
                    if (!placement.isStructureChunk(state, cx, cz))
                        continue;
                    if (++examined > STRUCTURE_SCAN_CANDIDATES)
                        break outer;
                    final int fx = cx, fz = cz;
                    LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                    if (chunk.getAllStarts().isEmpty())
                        continue; // claimed by the spread, but the biome check rejected it
                    withStarts++;
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        String id = String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()));
                        if (TRIAL_CHAMBER_BLOCK_ENTITIES.contains(id))
                            structureBlockEntities++;
                    }
                    if (structureBlockEntities > 0) {
                        foundAt = fx + "," + fz;
                        break outer;
                    }
                }

        report.put("structures.trial.candidatesExamined", Integer.toString(examined));
        report.put("structures.trial.chunksWithStarts", Integer.toString(withStarts));
        report.put("structures.trial.blockEntities", Integer.toString(structureBlockEntities));
        report.put("structures.trial.foundAt", foundAt);

        checkAncientCityDepth(server, sets.get("minecraft:ancient_cities"));

        if (examined == 0)
            fail("the trial-chamber placement claimed no chunk within " + STRUCTURE_SCAN_CHUNKS
                    + " chunks of spawn — placement math is not running");
        else if (withStarts == 0)
            fail("no claimed trial-chamber chunk carried a structure start — the biome gate is "
                    + "rejecting every candidate (getNoiseBiome answering wrongly?)");
        else if (structureBlockEntities == 0)
            fail("trial-chamber starts exist but the chunk holds none of " + TRIAL_CHAMBER_BLOCK_ENTITIES
                    + " — starts are being decided and then never placed, which is what happens when "
                    + "applyBiomeDecoration skips the structure step");
    }

    /**
     * How high an ancient city actually reaches — measured, because it decides whether they can collide
     * with CityWorld's own underground.
     *
     * <p>The structure's {@code start_height} is an absolute {@code y = -27}, but that is only where the
     * jigsaw <em>starts</em>; pieces connect outward and upward from there, so the real ceiling has to
     * be read off a generated start's bounding box rather than inferred from the JSON. CityWorld's
     * sewers sit just under the road (street level 64, less two 4-block floors ≈ y 57–62) and its mines
     * go far deeper, so the question is only ever "do the two bands overlap".
     *
     * <p><b>Also a cross-version canary.</b> If a future Minecraft moves the deep dark or reshapes the
     * city, this number moves and the report shows it — which is cheaper than finding out from a
     * screenshot of a sewer opening into a warden's lair.
     *
     * <p>Costs almost nothing to search: {@code isStructureChunk} is pure maths and the biome gate can
     * be asked of the biome source directly, so only the handful of chunks that pass both are ever
     * generated.
     */
    private void checkAncientCityDepth(MinecraftServer server, Holder<StructureSet> ancientCities) {
        if (ancientCities == null)
            return;
        ServerLevel level = server.overworld();
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        StructurePlacement placement = ancientCities.value().placement();

        int candidates = 0, generated = 0, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        long airInBox = 0, boxBlocks = 0;
        String at = "none";

        outer:
        for (int r = 0; r <= ANCIENT_CITY_SCAN_CHUNKS; r++)
            for (int cx = -r; cx <= r; cx++)
                for (int cz = -r; cz <= r; cz++) {
                    if (Math.max(Math.abs(cx), Math.abs(cz)) != r)
                        continue;
                    if (!placement.isStructureChunk(state, cx, cz))
                        continue;
                    candidates++;
                    // Ask the biome source before generating anything: an ancient city only starts where
                    // the biome at its own start height is deep_dark.
                    String biome = biomeName(source, QuartPos.fromBlock(cx * 16 + 8),
                            QuartPos.fromBlock(ANCIENT_CITY_START_Y), QuartPos.fromBlock(cz * 16 + 8), sampler);
                    if (!"deep_dark".equals(biome))
                        continue;
                    // kept to the wild (a world made with 7.3 or later): one under a city was never started
                    if (level.getChunkSource().getGenerator()
                            instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw
                            && cw.keepsOutOfCities(ancientCities) && !cw.isWildernessAt(level, cx, cz))
                        continue;
                    if (++generated > ANCIENT_CITY_SAMPLES)
                        break outer;
                    final int fx = cx, fz = cz;
                    LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                    for (var start : chunk.getAllStarts().values()) {
                        if (!start.isValid())
                            continue;
                        minY = Math.min(minY, start.getBoundingBox().minY());
                        maxY = Math.max(maxY, start.getBoundingBox().maxY());
                        at = fx + "," + fz;
                        airInBox += countAir(chunk, start.getBoundingBox());
                        boxBlocks += boxVolumeInChunk(chunk, start.getBoundingBox());
                    }
                }

        report.put("structures.ancientCity.candidates", Integer.toString(candidates));
        report.put("structures.ancientCity.generated", Integer.toString(generated));
        report.put("structures.ancientCity.foundAt", at);
        if (minY <= maxY) {
            report.put("structures.ancientCity.minY", Integer.toString(minY));
            report.put("structures.ancientCity.maxY", Integer.toString(maxY));

            // Is it actually walkable, or stamped into solid rock? An ancient city is terrain_adaptation
            // "beard_box": vanilla carves the terrain away from it via the Beardifier density function,
            // which CityWorld has no equivalent of unless carveForStructures runs. Without it the city
            // generates and /locate finds it, but it is entombed — which is what shipped first and is
            // invisible to every other check here.
            int airPct = boxBlocks == 0 ? 0 : (int) (airInBox * 100 / boxBlocks);
            report.put("structures.ancientCity.airPercent", Integer.toString(airPct));
            if (airPct < ANCIENT_CITY_MIN_AIR_PCT)
                fail("an ancient city's bounding box is only " + airPct + "% air (want >= "
                        + ANCIENT_CITY_MIN_AIR_PCT + ") — it is buried in solid terrain, so terrain "
                        + "adaptation (carveForStructures) is not running for beard_box structures");
            if (maxY >= CITYWORLD_SHALLOWEST_UNDERGROUND_FLOOR)
                fail("an ancient city reaches y=" + maxY + ", at or above CityWorld's cistern floor (y="
                        + CITYWORLD_SHALLOWEST_UNDERGROUND_FLOOR
                        + ") — cisterns and sewers can now open into one");
        }
    }

    /** Air blocks inside the part of {@code box} that lies in this chunk. */
    private static long countAir(LevelChunk chunk, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        ChunkPos pos = chunk.getPos();
        int x0 = Math.max(box.minX(), pos.getMinBlockX()), x1 = Math.min(box.maxX(), pos.getMinBlockX() + 15);
        int z0 = Math.max(box.minZ(), pos.getMinBlockZ()), z1 = Math.min(box.maxZ(), pos.getMinBlockZ() + 15);
        int y0 = Math.max(box.minY(), chunk.getMinBuildHeight()), y1 = Math.min(box.maxY(), (chunk.getMaxBuildHeight() - 1));
        long air = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = y0; y <= y1; y++)
                    if (chunk.getBlockState(cursor.set(x, y, z)).isAir())
                        air++;
        return air;
    }

    /** Total blocks in the part of {@code box} that lies in this chunk — the denominator for the above. */
    private static long boxVolumeInChunk(LevelChunk chunk,
            net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        ChunkPos pos = chunk.getPos();
        long w = Math.max(0, Math.min(box.maxX(), pos.getMinBlockX() + 15) - Math.max(box.minX(), pos.getMinBlockX()) + 1);
        long d = Math.max(0, Math.min(box.maxZ(), pos.getMinBlockZ() + 15) - Math.max(box.minZ(), pos.getMinBlockZ()) + 1);
        long h = Math.max(0, Math.min(box.maxY(), (chunk.getMaxBuildHeight() - 1)) - Math.max(box.minY(), chunk.getMinBuildHeight()) + 1);
        return w * d * h;
    }

    /**
     * A wide, fine-grained sweep of the surface biome map — how much ground each biome actually covers,
     * and how fragmented the result is.
     *
     * <p><b>Distinct-biome counts flatter a biome map.</b> A biome that appears as a handful of
     * three-block slivers counts the same as one covering a province, so "86 biomes reachable" can
     * coexist with a world that reads as noise. This samples every {@value #WIDE_STEP} blocks over
     * ±{@value #WIDE_BLOCKS} and reports **share of ground** and an **edge density** — the percentage
     * of samples whose eastern or southern neighbour is a different biome.
     *
     * <p>Edge density is the fragmentation number. Large coherent regions give a low figure; a
     * speckled, sliver-ridden map gives a high one. It has no single "right" value, so it is reported
     * rather than asserted — but comparing it between a modded and an unmodded world says plainly
     * whether the modded path is fragmenting the map.
     */
    private void checkWideBiomeCoverage(ServerLevel level, BiomeSource source, Climate.Sampler sampler) {
        int side = (WIDE_BLOCKS * 2) / WIDE_STEP + 1;
        String[][] grid = new String[side][side];
        Map<String, Integer> counts = new TreeMap<>();
        int total = 0;

        for (int ix = 0; ix < side; ix++)
            for (int iz = 0; iz < side; iz++) {
                int x = -WIDE_BLOCKS + ix * WIDE_STEP, z = -WIDE_BLOCKS + iz * WIDE_STEP;
                String b = biomeId(source, QuartPos.fromBlock(x),
                        QuartPos.fromBlock(BIOME_SWEEP_SURFACE_Y), QuartPos.fromBlock(z), sampler);
                grid[ix][iz] = b;
                counts.merge(b, 1, Integer::sum);
                total++;
            }

        int edges = 0, pairs = 0;
        for (int ix = 0; ix < side; ix++)
            for (int iz = 0; iz < side; iz++) {
                if (ix + 1 < side) { pairs++; if (!grid[ix][iz].equals(grid[ix + 1][iz])) edges++; }
                if (iz + 1 < side) { pairs++; if (!grid[ix][iz].equals(grid[ix][iz + 1])) edges++; }
            }

        final int samples = total;
        int modded = counts.entrySet().stream()
                .filter(e -> !e.getKey().startsWith("minecraft:"))
                .mapToInt(Map.Entry::getValue).sum();

        report.put("biome.wide.columns", Integer.toString(total));
        report.put("biome.wide.stepBlocks", Integer.toString(WIDE_STEP));
        report.put("biome.wide.distinct", Integer.toString(counts.size()));
        report.put("biome.wide.edgeDensityPct", Integer.toString(edges * 100 / Math.max(1, pairs)));
        report.put("biome.wide.moddedGroundPct", Integer.toString(modded * 100 / Math.max(1, total)));

        // Top biomes by ground covered — the share is what "does this biome really exist" means.
        String top = counts.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue()).limit(20)
                .map(e -> e.getKey() + "=" + (e.getValue() * 1000 / Math.max(1, samples)) / 10.0 + "%")
                .toList().toString();
        report.put("biome.wide.top", top);

        // And the tail: biomes present but on almost no ground, which is what "a few blocks wide" looks
        // like in the data.
        long slivers = counts.values().stream().filter(v -> v * 1000 / Math.max(1, samples) < 1).count();
        report.put("biome.wide.sliverBiomes", Long.toString(slivers) + " of " + counts.size() + " under 0.1%");

        // ⚠ A pool biome that never appears is the pool silently doing nothing — the exact failure that
        // shipped once already, where the patches were rejected by a too-strict climate gate and the
        // only symptom was a distinct-count that did not move. These biomes are in the pool BECAUSE
        // nothing else will ever place them, so if the pool does not, nothing does.
        if (source instanceof CityWorldBiomes cb) {
            var pools = cb.surfacePools();
            java.util.List<String> missing = new ArrayList<>();
            java.util.List<String> present = new ArrayList<>();
            pools.biomes().forEach(h -> h.unwrapKey().ifPresent(k -> {
                String id = k.location().toString();
                (counts.containsKey(id) ? present : missing).add(id);
            }));
            report.put("biome.pool.present", present.toString());
            report.put("biome.pool.missing", missing.toString());
            if (!missing.isEmpty())
                fail("pool biomes never generated: " + missing
                        + " — they are pooled precisely because nothing else places them, so the pool "
                        + "is doing nothing for them");
        }
    }

    /**
     * Why each unreachable biome is unreachable — which climate axis is the gap.
     *
     * <p>"31 of 113 unreachable" says a problem exists but not what to do about it. This measures the
     * range CityWorld actually <em>produces</em> on each axis, measures the range each biome
     * <em>demands</em>, and names the axes that do not overlap. That distinguishes the two fixes: an
     * axis CityWorld under-produces across many biomes argues for widening that axis, while a biome
     * demanding something no axis of ours could express argues for overriding it directly.
     *
     * <p>Depth is excluded from the verdict: the bridge deliberately queries at the surface, so a
     * biome wanting depth is out of scope by design rather than by accident.
     */
    private void analyseUnreachable(me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge bridge,
            CityWorldGenerator context, java.util.Set<String> reached) {
        // What CityWorld actually produces, sampled over the same grid.
        double tLo = 9, tHi = -9, hLo = 9, hHi = -9, cLo = 9, cHi = -9, eLo = 9, eHi = -9, wLo = 9, wHi = -9;
        for (int x = -BIOME_SWEEP_BLOCKS; x <= BIOME_SWEEP_BLOCKS; x += BIOME_SWEEP_STEP)
            for (int z = -BIOME_SWEEP_BLOCKS; z <= BIOME_SWEEP_BLOCKS; z += BIOME_SWEEP_STEP) {
                double t = context.getTemperature(x, z) * 2.0 - 1.0, h = context.getHumidity(x, z) * 2.0 - 1.0;
                double c = context.getContinentalness(x, z), e = context.getErosion(x, z),
                        w = context.getWeirdness(x, z);
                tLo = Math.min(tLo, t); tHi = Math.max(tHi, t);
                hLo = Math.min(hLo, h); hHi = Math.max(hHi, h);
                cLo = Math.min(cLo, c); cHi = Math.max(cHi, c);
                eLo = Math.min(eLo, e); eHi = Math.max(eHi, e);
                wLo = Math.min(wLo, w); wHi = Math.max(wHi, w);
            }
        report.put("axes.cityworld.temperature", range(tLo, tHi));
        report.put("axes.cityworld.humidity", range(hLo, hHi));
        report.put("axes.cityworld.continentalness", range(cLo, cHi));
        report.put("axes.cityworld.erosion", range(eLo, eHi));
        report.put("axes.cityworld.weirdness", range(wLo, wHi));

        double[][] ours = { { tLo, tHi }, { hLo, hHi }, { cLo, cHi }, { eLo, eHi }, { wLo, wHi } };
        String[] axisNames = { "temperature", "humidity", "continentalness", "erosion", "weirdness" };

        // Per biome, the union of what its points demand on each axis.
        Map<String, double[][]> demand = new TreeMap<>();
        for (var pair : bridge.points()) {
            String id = pair.getSecond().unwrapKey().map(k -> k.location().toString()).orElse("?");
            Climate.ParameterPoint pt = pair.getFirst();
            Climate.Parameter[] axes = { pt.temperature(), pt.humidity(), pt.continentalness(), pt.erosion(),
                    pt.weirdness() };
            double[][] d = demand.computeIfAbsent(id, k -> {
                double[][] init = new double[5][2];
                for (double[] a : init) { a[0] = 9; a[1] = -9; }
                return init;
            });
            for (int i = 0; i < 5; i++) {
                d[i][0] = Math.min(d[i][0], Climate.unquantizeCoord(axes[i].min()));
                d[i][1] = Math.max(d[i][1], Climate.unquantizeCoord(axes[i].max()));
            }
        }

        Map<String, Integer> blamed = new TreeMap<>();
        List<String> detail = new ArrayList<>();
        for (var e : demand.entrySet()) {
            String id = e.getKey();
            if (reached.contains(id))
                continue;
            List<String> gaps = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                double[] d = e.getValue()[i];
                if (d[1] < ours[i][0] || d[0] > ours[i][1]) { // no overlap at all
                    gaps.add(axisNames[i] + " wants " + range(d[0], d[1]));
                    blamed.merge(axisNames[i], 1, Integer::sum);
                }
            }
            if (gaps.isEmpty())
                blamed.merge("(overlaps on every axis — lost to a nearer biome)", 1, Integer::sum);
            if (detail.size() < 12)
                detail.add(id.replace("biomesoplenty:", "") + ": "
                        + (gaps.isEmpty() ? "no single-axis gap" : String.join("; ", gaps)));
        }
        report.put("axes.unreachableCount", Integer.toString(
                (int) demand.keySet().stream().filter(k -> !reached.contains(k)).count()));
        report.put("axes.blamedAxis", blamed.toString());
        report.put("axes.examples", detail.toString());
    }

    private static String range(double lo, double hi) {
        return String.format("%.2f..%.2f", lo, hi);
    }

    /** Full {@code namespace:path} — the wide probe needs the namespace to tell modded from vanilla. */
    private static String biomeId(BiomeSource source, int quartX, int quartY, int quartZ,
            Climate.Sampler sampler) {
        return source.getNoiseBiome(quartX, quartY, quartZ, sampler).unwrapKey()
                .map(k -> k.location().toString()).orElse("?");
    }

    /** The biome's registry path at a quart position, or {@code "?"} if it carries no key. */
    private static String biomeName(BiomeSource source, int quartX, int quartY, int quartZ,
            Climate.Sampler sampler) {
        return source.getNoiseBiome(quartX, quartY, quartZ, sampler).unwrapKey()
                .map(k -> k.location().getPath()).orElse("?");
    }

    /**
     * Forces a genuinely urban chunk to generate, then reads it back: real blocks, and sign text on
     * both faces. The sign check is the canary for the {@code SignBlockEntity} access transformer —
     * CityWorld writes those fields directly because every public setter notifies the level, which
     * NPEs during decoration.
     */
    private void checkDecorationAndSigns(MinecraftServer server) {
        ServerLevel level = server.overworld();

        // Survey the world as generated rather than predicting which chunks will be roads. An
        // earlier version of this harness rebuilt a CityWorldGenerator and asked it for RoadLots,
        // which is fragile twice over: the harness must guess the world's settings, and it must
        // index PlatMap exactly as the chunk generator does. Loading a block of chunks and looking
        // at what is actually there needs neither, and is what a player wandering around would see.
        int radius = CHUNK_SURVEY_RADIUS;
        Map<String, Integer> blockEntities = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        int signsSeen = 0, signsWithFront = 0, signsWithBack = 0, chunks = 0;
        int shelvesSeen = 0, shelvesStocked = 0;
        List<String> signSamples = new ArrayList<>();
        // Street names: what the signs say against what the plan says (the name /cityinfo and the map show).
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        boolean compareStreets = plan != null && plan.getSettings().includeNamedRoads
                && !plan.getSettings().includeDecayedRoads; // a decayed sign has letters knocked out
        int streetSigns = 0, streetSignsAgree = 0, roadChunks = 0, roadChunksNamed = 0;
        List<String> streetSignMisses = new ArrayList<>();

        for (int cx = -radius; cx <= radius; cx++)
            for (int cz = -radius; cz <= radius; cz++) {
                final int fx = cx, fz = cz;
                // Chunk loading must be driven from the server thread; generation runs to FULL.
                LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                chunks++;
                PlatLot planned = compareStreets ? lotAt(plan, cx, cz) : null;
                if (planned instanceof me.daddychurchill.CityWorld.Plats.RoadLot) {
                    roadChunks++;
                    var described = me.daddychurchill.CityWorld.api.CityWorldAPI
                            .lotAt(level, new BlockPos(cx * 16 + 8, 64, cz * 16 + 8));
                    if (described.isPresent() && described.get().interior() != null)
                        roadChunksNamed++;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    // The registry id, not BlockEntityType's identity-based toString — the report is
                    // meant to be read by a human and diffed between versions.
                    blockEntities.merge(
                            String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType())),
                            1, Integer::sum);
                    // (no ShelfBlockEntity before 1.21.9)
                    if (!(entity instanceof SignBlockEntity sign))
                        continue;
                    signsSeen++;
                    boolean front = hasText(sign, true), back = hasText(sign, false);
                    if (front)
                        signsWithFront++;
                    if (back)
                        signsWithBack++;
                    if (signSamples.size() < 5 && front)
                        signSamples.add(readSign(sign));
                    // A street sign faces along its street: north/south faces name the east-west street.
                    if (front && planned instanceof me.daddychurchill.CityWorld.Plats.RoadLot road
                            && sign.getBlockState().getBlock() instanceof net.minecraft.world.level.block.WallSignBlock) {
                        var facing = sign.getBlockState().getValue(net.minecraft.world.level.block.WallSignBlock.FACING);
                        String onSign = signText(sign);
                        String named = road.getStreetName(plan, facing.getAxis() == net.minecraft.core.Direction.Axis.Z);
                        streetSigns++;
                        if (onSign.equals(named))
                            streetSignsAgree++;
                        else if (streetSignMisses.size() < 3)
                            streetSignMisses.add("'" + onSign + "' but the plan says '" + named + "'");
                    }
                }
            }

        // Block inventory from a smaller core, mostly for the report: a full-height scan of the
        // whole survey would take far longer than it is worth.
        int clinging = 0, sideless = 0; // (glow lichen and its kind, and those of them with no side: drawn as a cube)
        // The chunks of that core, fetched once: the level answers this thread through the server thread, block by
        // block, and the three sweeps below read seven million blocks (most of the run's half hour, 2026-12-30).
        LevelChunk[][] core = new LevelChunk[5][5];
        for (int cx = -2; cx <= 2; cx++)
            for (int cz = -2; cz <= 2; cz++) {
                final int fx = cx, fz = cz;
                core[cx + 2][cz + 2] = server.submit(() -> level.getChunk(fx, fz)).join();
            }
        for (int cx = -2; cx <= 2; cx++)
            for (int cz = -2; cz <= 2; cz++)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        for (int y = level.getMinBuildHeight(); y < (level.getMaxBuildHeight() - 1); y++) {
                            BlockState state = core[cx + 2][cz + 2].getBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z));
                            if (!state.isAir())
                                blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                                        1, Integer::sum);
                            if (state.getBlock() instanceof net.minecraft.world.level.block.MultifaceBlock) {
                                clinging++;
                                boolean held = false;
                                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values())
                                    held |= net.minecraft.world.level.block.MultifaceBlock.hasFace(state, side);
                                if (!held)
                                    sideless++;
                            }
                        }

        int built = blocks.values().stream().mapToInt(Integer::intValue).sum();
        report.put("readback.chunksSurveyed", Integer.toString(chunks));
        report.put("readback.nonAirBlocks", Integer.toString(built));
        report.put("readback.clinging", clinging + " (" + sideless + " with no side)");
        if (sideless > 0)
            fail(sideless + " of " + clinging + " blocks that cling to a side (glow lichen) have none: SupportBlocks.clinging");
        report.put("readback.distinctBlocks", Integer.toString(blocks.size()));
        report.put("readback.blocks", blocks.toString());
        report.put("readback.blockEntities", blockEntities.toString());
        report.put("readback.signsSeen", Integer.toString(signsSeen));
        report.put("readback.signsWithFrontText", Integer.toString(signsWithFront));
        report.put("readback.signsWithBackText", Integer.toString(signsWithBack));
        report.put("readback.signSamples", signSamples.toString());
        report.put("readback.streetSigns", streetSignsAgree + " of " + streetSigns + " agree with the plan");
        report.put("readback.roadChunksNamed", roadChunksNamed + " of " + roadChunks);
        if (!streetSignMisses.isEmpty())
            fail((streetSigns - streetSignsAgree) + " street signs disagree with the street name /cityinfo and the "
                    + "map report: " + streetSignMisses);
        if (roadChunks > 0 && roadChunksNamed < roadChunks)
            fail((roadChunks - roadChunksNamed) + " of " + roadChunks + " road chunks have no street name in the API");
        // Vanilla shelves are containers that display their items; CityWorld stocks them (a block
        // stood on top of one reads wrong — they are shallow). Seen but never stocked means the
        // block-entity write is not landing.
        report.put("readback.shelves", shelvesStocked + " stocked of " + shelvesSeen);
        if (shelvesSeen >= 3 && shelvesStocked == 0)
            fail(shelvesSeen + " vanilla shelves placed but none holds an item — stockShelf is not "
                    + "reaching the block entity");

        // Multi-block furniture integrity: every cell of a placed piece must still be there with
        // the right index. A half-chair (a Fantasy's chair is two blocks tall) means a later pass
        // wrote over one cell — the survey names the cell and what sits there now, so the culprit
        // is measured rather than guessed at.
        int pieces = 0, broken = 0;
        List<String> brokenSamples = new ArrayList<>();
        for (int cx = -2; cx <= 2; cx++)
            for (int cz = -2; cz <= 2; cz++)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        for (int y = level.getMinBuildHeight(); y < (level.getMaxBuildHeight() - 1); y++) {
                            BlockPos pos = new BlockPos(cx * 16 + x, y, cz * 16 + z);
                            BlockState state = core[cx + 2][cz + 2].getBlockState(pos);
                            if (state.isAir())
                                continue;
                            var spec = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps
                                    .furnitureFor(me.daddychurchill.CityWorld.compat.Material.of(state.getBlock()));
                            if (!spec.multiBlock() || !state.hasProperty(
                                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
                                continue;
                            Integer index = null;
                            for (var property : state.getProperties())
                                if (property.getName().equals(spec.indexProperty())
                                        && state.getValue(property) instanceof Integer i)
                                    index = i;
                            if (index == null)
                                continue;
                            var facing = state.getValue(
                                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                            var right = facing.getCounterClockWise();
                            var back = facing.getOpposite();
                            // the piece's own cells, which its index numbers (a cell of another block has none)
                            var cells = spec.cells().stream().filter(c -> c.block().isEmpty()).toList();
                            if (index != 0) {
                                // a non-origin cell: its origin must still be there, else it is an orphan
                                var me = cells.get(Math.min(index, cells.size() - 1));
                                BlockPos origin = pos.offset(-(right.getStepX() * me.right() + back.getStepX() * me.back()),
                                        -me.up(), -(right.getStepZ() * me.right() + back.getStepZ() * me.back()));
                                BlockState o = level.getBlockState(origin);
                                if (!o.is(state.getBlock())) {
                                    broken++;
                                    if (brokenSamples.size() < 12)
                                        brokenSamples.add("orphan " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + "@"
                                                + pos.toShortString() + " part " + index + " facing=" + facing
                                                + ", origin " + origin.toShortString() + " is "
                                                + BuiltInRegistries.BLOCK.getKey(o.getBlock()));
                                }
                                continue;
                            }
                            pieces++;
                            for (int i = 1; i < cells.size(); i++) {
                                var part = cells.get(i);
                                BlockPos at = pos.offset(right.getStepX() * part.right() + back.getStepX() * part.back(),
                                        part.up(), right.getStepZ() * part.right() + back.getStepZ() * part.back());
                                BlockState other = level.getBlockState(at);
                                boolean ok = other.is(state.getBlock());
                                if (ok)
                                    for (var property : other.getProperties())
                                        if (property.getName().equals(spec.indexProperty())
                                                && !Integer.valueOf(i).equals(other.getValue(property)))
                                            ok = false;
                                if (!ok) {
                                    broken++;
                                    if (brokenSamples.size() < 12)
                                        brokenSamples.add(BuiltInRegistries.BLOCK.getKey(state.getBlock()) + "@" + pos.toShortString()
                                                + " facing=" + facing + " part " + i + " at " + at.toShortString() + " is "
                                                + BuiltInRegistries.BLOCK.getKey(other.getBlock()));
                                    break;
                                }
                            }
                        }
        // Do stackable decorations actually vary? A per-value tally of every `count` property in
        // the core chunks: all zeros means `vary` is not reaching the placement (owner-spotted:
        // "every cup and tankard and platter I've seen has been single").
        Map<Integer, Integer> counts = new TreeMap<>();
        for (int cx = -2; cx <= 2; cx++)
            for (int cz = -2; cz <= 2; cz++)
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++)
                        for (int y = level.getMinBuildHeight(); y < (level.getMaxBuildHeight() - 1); y++) {
                            BlockState state = core[cx + 2][cz + 2].getBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z));
                            if (state.isAir())
                                continue;
                            for (var property : state.getProperties())
                                if (property.getName().equals("count") && state.getValue(property) instanceof Integer n)
                                    counts.merge(n, 1, Integer::sum);
                        }
        report.put("readback.stackCounts", counts.toString());
        int stacked = counts.entrySet().stream().filter(e -> e.getKey() > 0).mapToInt(Map.Entry::getValue).sum();
        int stackable = counts.values().stream().mapToInt(Integer::intValue).sum();
        if (stackable >= 8 && stacked == 0)
            fail(stackable + " stackable decorations placed and every one is count=0 — `vary` is not "
                    + "being applied");
        report.put("readback.multiBlockPieces", pieces + " whole, " + broken + " broken");
        report.put("readback.multiBlockBroken", brokenSamples.toString());
        if (broken > 0)
            fail(broken + " of " + (pieces) + " multi-block furniture pieces are missing a cell — a later "
                    + "pass wrote over them: " + brokenSamples);

        if (built < MIN_BUILT_BLOCKS)
            fail("only " + built + " non-air blocks in the core chunks — decoration looks broken");
        if (signsSeen == 0) {
            fail("no signs in " + chunks + " chunks — street naming may be broken");
        } else {
            if (signsWithFront == 0)
                fail(signsSeen + " signs found but none had front text — check the frontText"
                        + " access transformer");
            if (signsWithBack == 0)
                fail(signsSeen + " signs found but none had back text — check the backText"
                        + " access transformer");
        }
    }

    /**
     * The airship is drawn in two halves, one per chunk, and they only join if both agree.
     *
     * <p>That makes it the one landmark that can be half-built with nothing in the log to say so: a half whose
     * partner was built over draws nothing, and a half that disagreed on its dice would draw its sixteen
     * columns of a <em>different</em> ship. So this finds the nearest airship to spawn in the real plan,
     * generates both chunks, and checks each holds an envelope's worth of concrete and that the envelope
     * actually crosses the seam between them.
     */
    private void checkAirships(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            return;
        CityWorldGenerator context = generator.getContext(level);
        if (!context.isModernStyle() || !context.getSettings().includeAirborneStructures) {
            report.put("airship.readback", "skipped: airships are off in this world");
            return;
        }

        int halves = 0, orphans = 0;
        me.daddychurchill.CityWorld.Plats.Nature.AirshipLot anchor = null;
        PlatMap anchorMap = null;
        int anchorX = 0, anchorZ = 0;
        search: for (int ring = 0; ring <= AIRSHIP_SEARCH_PLATMAPS; ring++)
            for (int px = -ring; px <= ring; px++)
                for (int pz = -ring; pz <= ring; pz++) {
                    if (Math.max(Math.abs(px), Math.abs(pz)) != ring)
                        continue;
                    PlatMap platmap = context.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                    for (int x = 0; x < PlatMap.Width; x++)
                        for (int z = 0; z < PlatMap.Width; z++) {
                            if (!(platmap.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Nature.AirshipLot ship))
                                continue;
                            halves++;
                            if (ship.partner(platmap, x, z) == null)
                                orphans++;
                            else if (anchor == null && ship.isAnchor()) {
                                anchor = ship;
                                anchorMap = platmap;
                                anchorX = x;
                                anchorZ = z;
                            }
                        }
                    if (anchor != null)
                        break search;
                }
        report.put("airship.halvesSeen", Integer.toString(halves));
        report.put("airship.orphanHalves", Integer.toString(orphans));
        if (anchor == null) {
            report.put("airship.readback", "none within " + AIRSHIP_SEARCH_PLATMAPS + " platmaps of spawn");
            return;
        }

        final int ax = anchorMap.originX + anchorX, az = anchorMap.originZ + anchorZ;
        final boolean alongX = anchor.isAlongX();
        final int bx = alongX ? ax + 1 : ax, bz = alongX ? az : az + 1;
        var other = anchor.partner(anchorMap, anchorX, anchorZ);
        int lowY = Math.max(anchor.getBottomY(context), other.getBottomY(context));
        int highY = Math.min((level.getMaxBuildHeight() - 1), Math.max(lowY, context.height) + 30);
        LevelChunk first = server.submit(() -> level.getChunk(ax, az)).join();
        LevelChunk second = server.submit(() -> level.getChunk(bx, bz)).join();

        int concreteFirst = 0, concreteSecond = 0, seam = 0, car = 0;
        for (int y = lowY; y <= highY; y++)
            for (int i = 0; i < 16; i++) {
                for (int j = 0; j < 16; j++) {
                    BlockState a = first.getBlockState(new BlockPos(ax * 16 + i, y, az * 16 + j));
                    BlockState b = second.getBlockState(new BlockPos(bx * 16 + i, y, bz * 16 + j));
                    if (isConcrete(a))
                        concreteFirst++;
                    else if (!a.isAir())
                        car++;
                    if (isConcrete(b))
                        concreteSecond++;
                    else if (!b.isAir())
                        car++;
                }
                BlockPos lastOfFirst = alongX ? new BlockPos(ax * 16 + 15, y, az * 16 + i)
                        : new BlockPos(ax * 16 + i, y, az * 16 + 15);
                BlockPos firstOfSecond = alongX ? new BlockPos(bx * 16, y, bz * 16 + i)
                        : new BlockPos(bx * 16 + i, y, bz * 16);
                if (isConcrete(first.getBlockState(lastOfFirst)) && isConcrete(second.getBlockState(firstOfSecond)))
                    seam++;
            }
        report.put("airship.readback.at", (ax * 16 + (alongX ? 16 : 8)) + ", " + (az * 16 + (alongX ? 8 : 16))
                + (alongX ? " (west-east)" : " (north-south)"));
        report.put("airship.readback.concrete", concreteFirst + " + " + concreteSecond);
        report.put("airship.readback.seamCells", Integer.toString(seam));
        // The control car is a stencil resource; if it failed to load, the envelope still draws and every
        // other number here looks fine. ~450 cells of cabin, deck and engines, so a few hundred at least.
        report.put("airship.readback.carBlocks", Integer.toString(car));
        if (car < AIRSHIP_MIN_CAR)
            fail("airship at chunks " + ax + "," + az + " has only " + car
                    + " non-envelope blocks: the control car stencil did not place");
        if (concreteFirst < AIRSHIP_MIN_CONCRETE || concreteSecond < AIRSHIP_MIN_CONCRETE)
            fail("airship at chunks " + ax + "," + az + " drew " + concreteFirst + " + " + concreteSecond
                    + " concrete blocks: a half is missing");
        else if (seam < 20)
            fail("airship at chunks " + ax + "," + az + ": the halves meet in only " + seam
                    + " cells, so they drew different ships");
    }

    /**
     * The airship's control car in all four headings, laid out in memory by the placement code's own mapping.
     *
     * <p>The car is a stencil captured from one ship lying west-east with its bow to the west, turned to the
     * other headings with vanilla rotate/mirror. {@link #checkAirships} reads back a single generated ship,
     * so three of those four transforms would go unchecked. A wrong turn shows up as a connection pointing
     * at nothing — a rail, pane or propeller bar joined to empty air — so that is what this counts.
     *
     * <p>In memory rather than drawn into the world on purpose: a block written into a live level makes its
     * neighbours recompute their connections, which would quietly repair the very mistake being looked for.
     * Worldgen does no such recomputing, so a mistake there would stay.
     */
    /**
     * {@code CityWorldAPI.findVaultEntrances} skips every platmap outside a vault region without planning it (the
     * 90 s -> 15 s difference). That is only sound while every planned vault lies in one, so plan an APOCALYPSE
     * disc in full and check it — a vault outside a region would be a vault the API can never find.
     */
    /**
     * The zoo catalog ({@code cityworld:zoo/animal} + {@code .../habitat}) loaded CityWorld's ten residents, and every
     * block a habitat names exists — a typo there would otherwise draw the fallback (grass, an oak fence) quietly.
     */
    /**
     * Schematic fit-outs: the registry is there, and a sample file goes through the codec and both parsers (block
     * state and item, whose syntax differs between Minecraft lines) to the states and stack it names.
     */
    private void checkFitOuts(net.minecraft.server.MinecraftServer server) {
        var access = server.registryAccess();
        try {
            access.lookupOrThrow(me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.FIT_OUTS);
        } catch (RuntimeException e) {
            fail("fit-outs: registry missing: " + e);
            return;
        }
        report.put("fitout.schematics", String.valueOf(me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.count()));
        String json = """
                {"schematic": "winchester",
                 "blocks": [{"pos": [5, 11, 10], "block": "minecraft:lectern[facing=east]"},
                            {"pos": [5, 12, 10], "block": "minecraft:air"},
                            {"pos": [1, 1, 1], "block": "minecraft:stone", "requires_mod": "no_such_mod"},
                            {"pos": [3, 3, 3], "block": "minecraft:chest{anglesy:270.0d}", "heading": "anglesy"}],
                 "frames": [{"pos": [2, 14, 6], "facing": "east", "item": "%s"},
                            {"pos": [2, 14, 7], "facing": "east", "item": "minecraft:no_such_item"}]}
                """.formatted(SAMPLE_FRAME_ITEM.replace("\"", "\\\""));
        var parsed = me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.FitOut.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(json))
                .result().orElse(null);
        if (parsed == null) {
            fail("fit-outs: the sample file does not decode");
            return;
        }
        List<String> problems = new ArrayList<>();
        var r = me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.resolve(access, parsed, problems);
        var lectern = r.blocks().get(new net.minecraft.core.BlockPos(5, 11, 10));
        if (lectern == null || !lectern.is(net.minecraft.world.level.block.Blocks.LECTERN)
                || lectern.getValue(net.minecraft.world.level.block.LecternBlock.FACING) != net.minecraft.core.Direction.EAST)
            fail("fit-outs: the lectern line resolved to " + lectern);
        if (r.blocks().size() != 3 || !r.blocks().get(new net.minecraft.core.BlockPos(5, 12, 10)).isAir())
            fail("fit-outs: expected the lectern, the air line and the chest, got " + r.blocks());
        // a line's own data (an Immersive Vehicles pump's), its heading turned and mirrored with the building
        var data = r.data().get(new net.minecraft.core.BlockPos(3, 3, 3));
        if (data == null) {
            fail("fit-outs: the chest line kept no data");
        } else {
            String turned = String.valueOf(me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.placed(data,
                    net.minecraft.world.level.block.Mirror.NONE, net.minecraft.world.level.block.Rotation.CLOCKWISE_90).get("anglesy"));
            String mirrored = String.valueOf(me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.placed(data,
                    net.minecraft.world.level.block.Mirror.FRONT_BACK, net.minecraft.world.level.block.Rotation.NONE).get("anglesy"));
            report.put("fitout.heading", "west turned " + turned + ", mirrored " + mirrored);
            if (!turned.startsWith("180.0") || !mirrored.startsWith("90.0"))
                fail("fit-outs: a west heading (270) should turn to 180 and mirror to 90, got " + turned + " and " + mirrored);
        }
        // the parked vehicles' registry is there, with CityWorld's files (whether or not Immersive Vehicles is)
        try {
            long vehicles = access.lookupOrThrow(me.daddychurchill.CityWorld.worldgen.Vehicles.VEHICLES).listElements().count();
            report.put("vehicle.files", String.valueOf(vehicles));
            if (vehicles == 0)
                fail("vehicles: the registry holds no files");
        } catch (RuntimeException e) {
            fail("vehicles: registry missing: " + e);
        }
        // a parked heading is never exactly 180: Immersive Vehicles up to 24.0.0 divides by zero interpolating from it,
        // and the client's render thread then loops for ever (the owner's lock-ups driving a parked car, 2026-11-10)
        double nudged = me.daddychurchill.CityWorld.worldgen.Vehicles.safeHeading(180),
                minus = me.daddychurchill.CityWorld.worldgen.Vehicles.safeHeading(-180),
                kept = me.daddychurchill.CityWorld.worldgen.Vehicles.safeHeading(90);
        report.put("vehicle.heading180", nudged + "/" + minus);
        if (nudged == 180 || Math.abs(nudged - 180) > 1 || minus == -180 || Math.abs(minus + 180) > 1 || kept != 90)
            fail("vehicles: a heading of 180 or -180 should move within a degree and 90 stay, got " + nudged + ", "
                    + minus + " and " + kept);
        // the pole-sign registry holds CityWorld's two sets (osip, the Official Content Pack), installed or not
        try {
            long sets = access.lookupOrThrow(me.daddychurchill.CityWorld.worldgen.PoleSigns.POLE_SIGNS).listElements().count();
            report.put("polesigns.files", String.valueOf(sets));
            if (sets < 2)
                fail("pole signs: expected CityWorld's two sets, got " + sets);
        } catch (RuntimeException e) {
            fail("pole signs: registry missing: " + e);
        }
        // the spawn registry: a file decodes with its defaults, and an entity's data keeps its types
        try {
            access.lookupOrThrow(me.daddychurchill.CityWorld.worldgen.Spawns.SPAWNS);
            var spawnJson = com.google.gson.JsonParser.parseString(
                    "{\"entity\": \"minecraft:villager{VillagerData:{level:2},Age:-1200}\", \"lots\": [\"ParkingLot\"], \"count_max\": 3}");
            var spawn = me.daddychurchill.CityWorld.worldgen.Spawns.Spawn.CODEC
                    .parse(com.mojang.serialization.JsonOps.INSTANCE, spawnJson).getOrThrow(false, m -> { });
            var spawnData = me.daddychurchill.CityWorld.worldgen.Spawns.parseCompound("{VillagerData:{level:2},Age:-1200,PersistenceRequired:1b}");
            String got = spawn.at() + " " + spawn.odds() + " " + spawn.count() + ".." + spawn.countMax() + " "
                    + spawn.persistent() + " " + spawnData.get("Age").getClass().getSimpleName() + " "
                    + spawnData.get("PersistenceRequired").getClass().getSimpleName();
            report.put("spawn.decode", got + "; " + me.daddychurchill.CityWorld.worldgen.Spawns.count() + " file(s) bound");
            if (!got.equals("outdoors 1.0 1..3 true IntTag ByteTag"))
                fail("spawns: expected 'outdoors 1.0 1..3 true IntTag ByteTag', got '" + got + "'");
        } catch (Exception e) {
            fail("spawns: " + e);
        }
        // no mob CityWorld builds on a generating thread may roll the live level's random source while it is made: under
        // C2ME that loses the chunk (issue #20, the bee). One of each is made here and the source is looked at before and
        // after; whoever moved it must be one that is written as data instead. On the server thread, or its own rolls in
        // between are taken for the mob's (1.21.1 blamed a camel and a piglin). Another mod's mob is only reported: none is
        // placed but in a zoo that names it, and there a refusal is caught.
        server.submit(() -> {
            ServerLevel over = server.overworld();
            java.util.List<String> moved = new java.util.ArrayList<>(), unsafe = new java.util.ArrayList<>();
            int made = 0;
            try {
                java.lang.reflect.Field seed = null;
                for (var f : over.getRandom().getClass().getDeclaredFields())
                    if (f.getType() == java.util.concurrent.atomic.AtomicLong.class)
                        seed = f;
                seed.setAccessible(true);
                var state = (java.util.concurrent.atomic.AtomicLong) seed.get(over.getRandom());
                // one roll first: a check that cannot see a roll would say "none" for ever (since 1.21.11 none is the truth)
                long untouched = state.get();
                over.getRandom().nextInt();
                if (state.get() == untouched)
                    fail("spawns: a roll of the world's random was not seen, so no mob's would be");
                for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
                    long before = state.get();
                    net.minecraft.world.entity.Entity one = null;
                    try {
                        one = type.create(over);
                    } catch (RuntimeException e) {
                        // (a mod's entity that cannot be made out of nothing)
                    }
                    if (!(one instanceof net.minecraft.world.entity.Mob))
                        continue;
                    made++;
                    if (state.get() == before)
                        continue;
                    String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                    moved.add(id);
                    if (id.startsWith("minecraft:") && !me.daddychurchill.CityWorld.Plugins.SpawnProvider.readsTheWorldsRandom(type))
                        unsafe.add(id);
                }
                report.put("spawn.reads_world_random", moved + " of " + made + " mobs");
            } catch (Exception e) {
                fail("spawns: could not look at the level's random source: " + e);
            }
            if (made < 60)
                fail("spawns: only " + made + " kinds of mob could be made");
            if (!unsafe.isEmpty())
                fail("spawns: made on a generating thread these roll the live level's random source, and C2ME drops the"
                        + " chunk: " + unsafe + " (SpawnProvider.readsTheWorldsRandom)");
        }).join();
        // place names (the town signs, JourneyMap's tooltips, CityWorldAPI.placeName): one per district, the same
        // every time it is asked, and the API agrees
        {
            ServerLevel over = server.overworld();
            if (over.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cg) {
                CityWorldGenerator ctx = cg.getContext(over);
                String a = me.daddychurchill.CityWorld.Support.PlaceNames.at(ctx, 0, 0);
                String again = me.daddychurchill.CityWorld.Support.PlaceNames.at(ctx, 3, 7);
                String next = me.daddychurchill.CityWorld.Support.PlaceNames.at(ctx, 40 * 3, 0);
                String api = me.daddychurchill.CityWorld.api.CityWorldAPI.placeName(over, new net.minecraft.core.BlockPos(8, 64, 8)).orElse("");
                report.put("place.names", a + " / " + next + (ctx.citySites != null ? " (vanilla land)" : ""));
                if (a.isEmpty() || !a.equals(again) || !a.equals(api))
                    fail("place names: expected one name for a district, the API agreeing, got '" + a + "', '" + again
                            + "', api '" + api + "'");
            }
        }
        if (r.frames().size() != 1 || !r.frames().get(0).item().is(net.minecraft.world.item.Items.DIAMOND_SWORD)
                || !r.frames().get(0).item().getHoverName().getString().contains("Ed wins the bet"))
            fail("fit-outs: expected one named diamond sword, got " + r.frames());
        if (problems.size() != 1 || !problems.get(0).contains("no_such_item"))
            fail("fit-outs: expected one problem (the unknown item), got " + problems);
    }

    /** A named sword in this line's {@code /give} syntax. */
    private static final String SAMPLE_FRAME_ITEM = "minecraft:diamond_sword{display:{Name:'\"Ed wins the bet\"'}}";

    /**
     * Glazed terracotta's four-tile picture (Support/TilePattern): the floor is the corner the owner laid by hand, the
     * same on both sides of zero, the odd colours one turn on, and the tag that names those is there.
     */
    private void checkTiles() {
        var laid = new StringBuilder();
        for (int z : new int[] { -2, -1 })
            for (int x : new int[] { 4, 5 })
                laid.append(me.daddychurchill.CityWorld.Support.TilePattern.floor(x, z, false).getName().charAt(0))
                        .append(me.daddychurchill.CityWorld.Support.TilePattern.floor(x, z, true).getName().charAt(0));
        boolean tag = net.minecraft.world.level.block.Blocks.PINK_GLAZED_TERRACOTTA.defaultBlockState()
                .is(me.daddychurchill.CityWorld.Support.MaterialTags.BUILD_GLAZED_TURNED);
        report.put("tiles.floor", laid + (tag ? "" : ", no tag"));
        if (!laid.toString().equals("neeswnsw") || !tag)
            fail("glazed tiles: a floor's four are laid " + laid + " (n e / w s, each with its turned colour's after it)"
                    + (tag ? "" : ", and #cityworld:build/glazed_turned does not name pink"));
    }

    /**
     * The building sign (8.2): its styles are read and bound, and three signs over an ink sac make just what
     * {@code SignTools} takes for a new one (the recipe writes the item out in full, in each version's own form).
     */
    private void checkBuildingSign(net.minecraft.server.MinecraftServer server) {
        int styles = me.daddychurchill.CityWorld.worldgen.SignStyles.count();
        report.put("signs.styles", String.valueOf(styles));
        if (styles < 31)
            fail("building signs: expected CityWorld's 31 styles, got " + styles);
        var made = craftedSign(server.overworld());
        var blank = me.daddychurchill.CityWorld.Support.SignTools.item(null);
        boolean same = net.minecraft.world.item.ItemStack.isSameItemSameTags(made, blank);
        report.put("signs.recipe", same ? "a new sign" : "another item");
        if (!same)
            fail("building signs: three signs over an ink sac make " + made + ", not a new building sign");
        // its words, read off the entities the game makes of it: how a text is saved differs by version
        var design = new me.daddychurchill.CityWorld.Support.SignDesign("Test Street", "", me.daddychurchill.CityWorld.Support.SignDesign.Size.NORMAL,
                0.5, 0x202020, 0xF0F0F0, false, false, false, false, 0, false, false, "", 0, "");
        List<String> said = new ArrayList<>();
        try {
            // (by what it gives, not by name: a Fabric run of the older games has other names)
            var read = java.util.Arrays.stream(net.minecraft.world.entity.Display.TextDisplay.class.getDeclaredMethods()).filter(m -> m.getParameterCount() == 0
                    && m.getReturnType() == net.minecraft.network.chat.Component.class).findFirst().orElseThrow(NoSuchMethodException::new);
            read.setAccessible(true);
            for (var data : me.daddychurchill.CityWorld.Support.TextSigns.data(8.5, 200, 8.5, net.minecraft.core.Direction.NORTH, design,
                    design.parts(), 1, "selftest")) {
                String text = ((net.minecraft.network.chat.Component) read.invoke(me.daddychurchill.CityWorld.Support.SignTools.load(server.overworld(), data))).getString();
                if (!text.isBlank())
                    said.add(text);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            said.add(e.toString());
        }
        report.put("signs.words", said.toString());
        if (!said.equals(List.of("Test Street")))
            fail("building signs: a sign of \"Test Street\" says " + said);
    }

    /**
     * A crafting grid's menu that is nowhere. A class with a constructor of its own, not one written in place: where the game is not
     * recompiled (CI) every argument of its constructors is named "o", and a class in place takes over both names and does not compile.
     */
    private static final class NoMenu extends net.minecraft.world.inventory.AbstractContainerMenu {
        NoMenu() {
            super(null, 0);
        }

        @Override
        public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(net.minecraft.world.entity.player.Player player) {
            return true;
        }
    }

    private static net.minecraft.world.item.ItemStack craftedSign(ServerLevel level) {
        var sign = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_SIGN);
        var ink = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.INK_SAC);
        var none = net.minecraft.world.item.ItemStack.EMPTY;
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NoMenu(), 3, 2, net.minecraft.core.NonNullList.of(none, sign, sign, sign, none, ink, none));
        return level.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level)
                .map(r -> r.assemble(grid, level.registryAccess())).orElse(none);
    }

    /**
     * Ruined tanks and monuments (Support/Wreck), built in the air over chunk 0, 0 and taken away again: a tank with a hole
     * four levels up its wall is filled to under the hole, one with a hole in its floor stays empty, a whole one is filled
     * to the top; and of a column with a gap in it what is over the gap comes down.
     */
    private void checkWreck(net.minecraft.server.MinecraftServer server) {
        var level = server.overworld();
        level.getChunk(0, 0);
        var world = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        var chunk = new me.daddychurchill.CityWorld.Support.RealBlocks(world, level, new net.minecraft.world.level.ChunkPos(0, 0));
        final int y = 240;
        var air = me.daddychurchill.CityWorld.compat.Material.AIR;
        var stone = me.daddychurchill.CityWorld.compat.Material.STONE;
        var water = me.daddychurchill.CityWorld.compat.Material.WATER;
        var found = new StringBuilder();
        for (int hole = 0; hole < 3; hole++) {
            chunk.setBlocks(4, 12, y, 4, 12, stone);
            chunk.setBlocks(4, 12, y + 1, y + 9, 4, 12, stone);
            chunk.setBlocks(5, 11, y + 1, y + 9, 5, 11, air);
            if (hole == 1)
                chunk.setBlock(4, y + 5, 8, air);
            if (hole == 2)
                chunk.setBlock(6, y, 6, air);
            int to = me.daddychurchill.CityWorld.Support.Wreck.fill(chunk, 7.5, 7.5, 2, y + 1, y + 9, water), wet = 0;
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    for (int up = 0; up < 12; up++)
                        if (chunk.isWater(x, y + up, z))
                            wet++;
            found.append(to - y).append(':').append(wet).append(' ');
            chunk.setBlocks(0, 16, y, y + 12, 0, 16, air);
        }
        chunk.setBlocks(0, 16, y, 0, 16, stone);
        chunk.setBlocks(7, 9, y + 1, y + 11, 7, 9, stone);
        chunk.setBlocks(7, 9, y + 5, y + 6, 7, 9, air);
        me.daddychurchill.CityWorld.Support.Wreck.bringDown(world, chunk, y + 1, y + 12, false);
        int foot = 0, over = 0, rubble = 0;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int up = 1; up < 12; up++)
                    if (!chunk.isEmpty(x, y + up, z)) {
                        boolean column = x >= 7 && x < 9 && z >= 7 && z < 9;
                        if (column && up < 5)
                            foot++;
                        else if (chunk.isEmpty(x, y + up - 1, z))
                            over++;
                        else
                            rubble++;
                    }
        chunk.setBlocks(0, 16, y, y + 12, 0, 16, air);
        report.put("wreck", found + "| foot " + foot + " hanging " + over + " rubble " + rubble);
        if (!found.toString().equals("9:288 5:144 1:0 "))
            fail("wreck: tanks (whole, holed four up, holed below) were filled to:cells " + found + "and not to 9:288 5:144 1:0");
        if (foot != 16 || over != 0 || rubble == 0 || rubble > 20)
            fail("wreck: of a column with a gap " + foot + " of 16 stand under it, " + over + " hang, " + rubble
                    + " of 20 lie about");
    }

    /**
     * A world written in another language ({@code naming.language}): its streets, places, people, shops and the fixed
     * words on its signs come from the language's file, and a world with none is English as before.
     */
    private void checkLanguage(net.minecraft.server.MinecraftServer server) {
        var names = me.daddychurchill.CityWorld.worldgen.WorldLanguages.names();
        report.put("language.files", String.join(", ", names.keySet()));
        if (!names.containsKey("zh_cn")) {
            fail("languages: CityWorld's zh_cn file is not loaded (" + names.keySet() + ")");
            return;
        }
        var base = server.registryAccess().registryOrThrow(me.daddychurchill.CityWorld.worldgen.CityWorldRegistries.WORLD_SETTINGS)
                .getOrThrow(me.daddychurchill.CityWorld.worldgen.CityWorldRegistries.DEFAULT_SETTINGS);
        java.util.function.Function<me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData, String> sample = data -> {
            CityWorldGenerator world = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320,
                    java.util.Optional.empty(), data);
            var odds = new me.daddychurchill.CityWorld.Support.Odds(PLAN_SEED);
            var text = world.text();
            return String.join(" ", world.odonymProvider.generateWestEastStreetOdonym(world, 40, 12)).trim()
                    + " / " + String.join(" ", world.odonymProvider.generateNorthSouthStreetOdonym(world, 40, 12)).trim()
                    + " / " + me.daddychurchill.CityWorld.Support.PlaceNames.named(world, 77L, true)
                    + " / " + world.odonymProvider.generateVillagerName(world, odds)
                    + " / " + String.join(" ", world.odonymProvider.generateShopName(world, odds, "Map seller"))
                    + " / " + text.sign("SUBWAY") + " " + text.sign("Platform 3") + " " + text.sign("Ashford");
        };
        String english = sample.apply(base), chinese = sample.apply(base.withNaming(base.naming().withLanguage("zh_cn")));
        String unknown = sample.apply(base.withNaming(base.naming().withLanguage("xx_nowhere")));
        report.put("language.english", english);
        report.put("language.zh_cn", chinese);
        java.util.function.Predicate<String> han = t -> t.chars().anyMatch(c -> c >= 0x4E00 && c <= 0x9FFF);
        if (han.test(english) || !english.endsWith("SUBWAY Platform 3 Ashford"))
            fail("languages: a world with no language is not English: " + english);
        if (!unknown.equals(english))
            fail("languages: a language with no file should write English, got " + unknown);
        String[] parts = chinese.split(" / ");
        for (int i = 0; i < parts.length; i++)
            if (!han.test(parts[i]))
                fail("languages: part " + i + " of a zh_cn world is not Chinese: " + chinese);
        if (!chinese.endsWith("Ashford"))
            fail("languages: a name on a sign was taken for a word: " + chinese);

        // every other language CityWorld ships: its world reads in it, part by part
        String[] englishParts = english.split(" / ");
        for (String id : names.keySet()) {
            if (id.equals("zh_cn"))
                continue;
            String theirs = sample.apply(base.withNaming(base.naming().withLanguage(id)));
            report.put("language." + id, theirs);
            String[] got = theirs.split(" / ");
            for (int i = 0; i < got.length && i < englishParts.length; i++)
                if (got[i].equals(englishParts[i]))
                    fail("languages: part " + i + " of a " + id + " world is the English: " + theirs);
            if (!theirs.endsWith("Ashford"))
                fail("languages: a name on a sign was taken for a word in " + id + ": " + theirs);
        }

        // the reference (language/en_us.json, scripts/gen_world_lang.py): each of its keys is the one the code makes
        // from the English beside it, and no language file has a word the code never asks for
        var reference = me.daddychurchill.CityWorld.worldgen.WorldLanguages.reference();
        report.put("language.words", String.valueOf(reference.size()));
        if (reference.size() < 100)
            fail("languages: the reference language/en_us.json is not loaded (" + reference.size() + " words)");
        if (names.containsKey("en_us"))
            fail("languages: the reference en_us is offered as a language");
        for (var word : reference.entrySet()) {
            String key = word.getKey(), group = key.substring(0, key.indexOf('.'));
            var probe = new me.daddychurchill.CityWorld.Support.WorldText("probe", Map.of(key, "#"), Map.of());
            String given = word.getValue().replace("{n}", "7");
            String got = switch (group) {
                case "sign", "landmark", "item" -> probe.phrase(group, given);
                case "trade", "building" -> probe.label(group, given);
                default -> "#"; // patterns and the book: asked for by their own keys
            };
            if (!got.equals("#"))
                fail("languages: the reference's " + key + " is not the key made from \"" + word.getValue() + "\"");
        }
        StringBuilder coverage = new StringBuilder();
        for (String id : names.keySet()) {
            var words = me.daddychurchill.CityWorld.worldgen.WorldLanguages.wordsOf(id);
            int have = 0;
            for (String key : words.keySet()) {
                if (reference.containsKey(key))
                    have++;
                else if (!key.matches("format\\.ordinal\\.\\d+")) // any street number may be written its own way
                    fail("languages: " + id + " has the word " + key + ", which the code never asks for");
            }
            coverage.append(coverage.length() == 0 ? "" : ", ").append(id).append(' ').append(have).append('/')
                    .append(reference.size());
        }
        report.put("language.coverage", coverage.toString());

        // the stamp a new world takes from its maker's game language is saved with the generator and read back,
        // and a world with none saves none (an old world's level.dat is not touched)
        if (server.overworld().getChunkSource().getGenerator()
                instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator own) {
            var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE,
                    server.registryAccess());
            var codec = net.minecraft.world.level.chunk.ChunkGenerator.CODEC;
            var plain = codec.encodeStart(ops, own.withLanguage(null));
            var stamped = codec.encodeStart(ops, own.withLanguage("zh_cn"));
            if (plain.error().isPresent() || stamped.error().isPresent()) {
                fail("languages: the generator does not encode with a language stamp");
            } else {
                String without = plain.result().get().toString(), with = stamped.result().get().toString();
                var back = codec.parse(ops, stamped.result().get()).result().orElse(null);
                boolean kept = back instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator read
                        && read.stampedLanguage().equals(java.util.Optional.of("zh_cn"));
                report.put("language.stamp", (kept ? "kept" : "LOST") + (without.contains("\"language\"") ? ", written when absent" : ""));
                if (!kept || !with.contains("\"language\":\"zh_cn\""))
                    fail("languages: a generator stamped zh_cn does not read back stamped: " + with);
                if (without.contains("\"language\""))
                    fail("languages: a generator with no language stamp saves one: " + without);
            }
        }
    }

    /**
     * The compass API: the menu lists every group with unique ids, and a search by id answers with the kind it asked
     * for (a subway station, a high-rise district lot, the nearest city), from the plan alone.
     */
    private void checkFindables(net.minecraft.server.MinecraftServer server) {
        var level = server.overworld();
        var all = me.daddychurchill.CityWorld.api.CityWorldAPI.findables(level);
        report.put("findables", String.valueOf(all.size()));
        java.util.Set<String> ids = new java.util.HashSet<>(), groups = new java.util.TreeSet<>();
        for (var f : all) {
            if (!ids.add(f.id()))
                fail("findables: duplicate id " + f.id());
            groups.add(f.group());
        }
        if (!groups.equals(new java.util.TreeSet<>(List.of("building", "city", "district", "place", "shop"))))
            fail("findables: groups " + groups);
        var from = net.minecraft.core.BlockPos.ZERO;
        var station = me.daddychurchill.CityWorld.api.CityWorldAPI.find(level, from, "place:subway", 3000, 1, 60_000);
        if (station.isEmpty() || !station.get(0).lotClass().equals("SubwayStationLot"))
            fail("findables: place:subway found " + station);
        var highrise = me.daddychurchill.CityWorld.api.CityWorldAPI.find(level, from, "district:highrise", 3000, 1, 60_000);
        if (highrise.isEmpty() || highrise.get(0).contextFamily() != me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily.HIGHRISE)
            fail("findables: district:highrise found " + highrise);
        var city = me.daddychurchill.CityWorld.api.CityWorldAPI.find(level, from, "city", 3000, 1, 60_000);
        if (city.isEmpty())
            fail("findables: no nearest city within 3000 blocks");
        if (!me.daddychurchill.CityWorld.api.CityWorldAPI.find(level, from, "place:no_such_place", 3000, 1, 60_000).isEmpty())
            fail("findables: an unknown id found something");
        report.put("findables.subway", station.isEmpty() ? "none" : station.get(0).chunk().toString());
    }

    /**
     * 7.6: the notes a ruin's people left ({@code chests/notes}) parse in this line's dialect (a written book's text
     * is written three ways across the six lines), and every roll is a written book with a title and a page to read.
     */
    private void checkNotes(net.minecraft.server.MinecraftServer server) {
        String result = server.submit(() -> {
            ServerLevel level = server.overworld();
            var table = me.daddychurchill.CityWorld.compat.Loot.table(level,
                    me.daddychurchill.CityWorld.compat.Loot.parse("cityworld:chests/notes"));
            if (table == null)
                return "the table is missing or did not parse";
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            new net.minecraft.world.phys.Vec3(0.5, 64, 0.5))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            java.util.Set<String> titles = new java.util.TreeSet<>();
            for (long seed = 1; seed <= 80; seed++) {
                var rolled = me.daddychurchill.CityWorld.compat.Loot.roll(table, params, seed);
                if (rolled.isEmpty())
                    return "a roll gave nothing";
                for (var stack : rolled) {
                    String title = me.daddychurchill.CityWorld.compat.Loot.bookTitle(stack);
                    if (me.daddychurchill.CityWorld.compat.Loot.bookPages(stack) < 1 || title.isEmpty())
                        return "a roll gave " + stack + " with no title or no page";
                    titles.add(title);
                }
            }
            return titles.size() + " notes";
        }).join();
        report.put("loot.notes", result);
        if (!result.endsWith(" notes") || Integer.parseInt(result.substring(0, result.indexOf(' '))) < 6)
            fail("notes: " + result);
    }

    /**
     * The everyday tables a MODERN and a ruined APOCALYPSE world roll in their own versions exist and parse (in this
     * line's loot dialect: a table in the wrong one loads as EMPTY), and the shared ones are still there for CLASSIC.
     */
    private void checkStyleLootTables(net.minecraft.server.MinecraftServer server) {
        List<String> missing = new ArrayList<>();
        for (String name : List.of("building", "nightstand", "food"))
            for (String path : List.of("chests/modern/" + name, "chests/apocalypse/" + name, "chests/" + name,
                    "chests/modern/" + name + "_find", "chests/apocalypse/" + name + "_find")) {
                var key = new net.minecraft.resources.ResourceLocation("cityworld", path);
                if (server.getLootData().getElement(new net.minecraft.world.level.storage.loot.LootDataId<>(
                        net.minecraft.world.level.storage.loot.LootDataType.TABLE, key)) == null)
                    missing.add(path);
            }
        if (!missing.isEmpty())
            fail("style loot tables missing or unparsed: " + missing);
        report.put("loot.styleTables", String.valueOf(15 - missing.size()));
    }

    /**
     * Every table a vault container can name exists, on every level a vault can have: a level-7 footlocker once named
     * vault_quarters_floor7, past the deepest table shipped, and stayed empty.
     */
    /** cityworld:linked_table rolls the linked table as itself, so a mod's loot modifiers on it run: with Farmer's
     *  Delight (1.21.1's run/mods) its own simple-dungeon additions arrive through the link, and never through
     *  NeoForge's add_table (a raw roll, the reason the link exists). LOOT.md "Linking vanilla loot". */
    private void checkLinkedLoot(net.minecraft.server.MinecraftServer server) {
        var key = new net.minecraft.resources.ResourceLocation("minecraft:chests/simple_dungeon");
        String result = server.submit(() -> {
            ServerLevel level = server.overworld();
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            new net.minecraft.world.phys.Vec3(0.5, 64, 0.5))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            var none = new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0];
            var linked = new me.daddychurchill.CityWorld.Support.LinkedTableLoot(none, List.of(), key, 1f, 64);
            var dungeon = server.getLootData().getLootTable(key); // 1.20.1 Forge has no add_table: a raw roll is the same thing
            int linkedStacks = 0, linkedMod = 0, rawStacks = 0, rawMod = 0;
            java.util.Map<String, Integer> linkedBy = new java.util.TreeMap<>(), rawBy = new java.util.TreeMap<>();
            for (int k = 0; k < 300; k++) {
                var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(params)
                        .withOptionalRandomSeed(k + 1).create(null);
                for (var stack : linked.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context)) {
                    linkedStacks++;
                    String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
                    if (!ns.equals("minecraft"))
                        linkedBy.merge(ns, 1, Integer::sum);
                    if (ns.equals("farmersdelight"))
                        linkedMod++;
                }
                var rawLoot = new it.unimi.dsi.fastutil.objects.ObjectArrayList<net.minecraft.world.item.ItemStack>();
                dungeon.getRandomItemsRaw(context, rawLoot::add);
                for (var stack : rawLoot) {
                    rawStacks++;
                    String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
                    if (!ns.equals("minecraft"))
                        rawBy.merge(ns, 1, Integer::sum);
                    if (ns.equals("farmersdelight"))
                        rawMod++;
                }
            }
            // the counts in brackets are Farmer's Delight's (a loot modifier); the maps every mod's. A mod that edits
            // vanilla's table itself (not by modifier) shows on both sides
            return linkedStacks + " stacks (" + linkedMod + " Farmer's Delight) linked, " + rawStacks + " (" + rawMod
                    + ") raw, in 300 rolls; mods linked " + linkedBy + " raw " + rawBy;
        }).join();
        report.put("loot.linked", result);
        String[] n = result.substring(0, result.indexOf(';')).replaceAll("[^0-9 ]", " ").trim().split(" +");
        int linkedStacks = Integer.parseInt(n[0]), linkedMod = Integer.parseInt(n[1]), rawMod = Integer.parseInt(n[3]);
        if (linkedStacks == 0)
            fail("linked loot: the linked table gave nothing: " + result);
        if (net.minecraftforge.fml.ModList.get().isLoaded("farmersdelight") && (linkedMod == 0 || rawMod != 0))
            fail("linked loot: Farmer's Delight's additions should come through the link and not the raw roll: " + result);
        // the LootLinker add-on (packs/lootlinker), when it is in run/mods: its links are read on this loader and
        // fire on CityWorld's own tables — items a raw roll of the table never gives arrive in a full one
        if (net.minecraftforge.fml.ModList.get().isLoaded("cityworld_lootlinker")) {
            String linker = server.submit(() -> {
                ServerLevel level = server.overworld();
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                                new net.minecraft.world.phys.Vec3(0.5, 64, 0.5))
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                StringBuilder out = new StringBuilder();
                for (String id : List.of("cityworld:chests/mine", "cityworld:chests/vault_floor3", "cityworld:chests/shop_butcher")) {
                    var table = server.getLootData().getLootTable(new net.minecraft.resources.ResourceLocation(id));
                    java.util.Set<net.minecraft.world.item.Item> own = new java.util.HashSet<>();
                    for (int k = 0; k < 300; k++)
                        table.getRandomItemsRaw(new net.minecraft.world.level.storage.loot.LootContext.Builder(params)
                                .withOptionalRandomSeed(k + 1).create(null), st -> own.add(st.getItem()));
                    int linked = 0;
                    for (int k = 0; k < 300; k++)
                        for (var stack : table.getRandomItems(params, 100000L + k))
                            if (!own.contains(stack.getItem()))
                                linked++;
                    out.append(id.substring(id.indexOf('/') + 1)).append(' ').append(linked).append("; ");
                }
                return out.toString();
            }).join();
            report.put("loot.lootlinker", linker);
            if (linker.matches(".*\\b0;.*"))
                fail("LootLinker: a linked table added nothing a raw roll lacks: " + linker);
        }
    }

    private void checkVaultLootTiers(net.minecraft.server.MinecraftServer server) {
        List<String> missing = new ArrayList<>();
        for (var loc : me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.values()) {
            if (!loc.name().startsWith("VAULT"))
                continue;
            for (int tier = 0; tier <= 8; tier++) {
                var key = me.daddychurchill.CityWorld.Plugins.LootProvider_LootTable.keyFor(loc, tier);
                if (server.getLootData().getElement(new net.minecraft.world.level.storage.loot.LootDataId<>(
                        net.minecraft.world.level.storage.loot.LootDataType.TABLE, key)) == null)
                    missing.add(key.toString());
            }
        }
        if (!missing.isEmpty())
            fail("vault loot tables missing: " + new java.util.TreeSet<>(missing));
        // the levels spread over the tiers, entry tier included: the owner's eight-level example, and every depth
        // from the entry tables down to tier 3 without a step back
        java.util.function.IntFunction<List<Integer>> tiers = levels -> {
            List<Integer> t = new ArrayList<>();
            for (int k = 0; k < levels; k++)
                t.add(me.daddychurchill.CityWorld.Plats.Nature.VaultLot.lootTier(k, levels));
            return t;
        };
        if (!tiers.apply(8).equals(List.of(0, 0, 1, 1, 2, 2, 3, 3)) || !tiers.apply(4).equals(List.of(0, 1, 2, 3)))
            fail("vault loot tiers: 8 levels " + tiers.apply(8) + ", 4 levels " + tiers.apply(4));
        for (int levels = 4; levels <= 8; levels++) {
            List<Integer> t = tiers.apply(levels);
            for (int k = 1; k < levels; k++)
                if (t.get(k) < t.get(k - 1))
                    fail("vault loot tiers step back at " + levels + " levels: " + t);
            if (t.get(0) != 0 || t.get(levels - 1) != 3)
                fail("vault loot tiers at " + levels + " levels: " + t);
        }
        report.put("vault.lootTiers", tiers.apply(6) + " / " + tiers.apply(8));
    }

    private void checkZooCatalog() {
        var entries = me.daddychurchill.CityWorld.worldgen.ZooCatalog.entries();
        report.put("zoo.animals", String.valueOf(entries.size()));
        java.util.Set<String> ids = new java.util.TreeSet<>();
        for (var e : entries)
            ids.add(e.id());
        for (String want : List.of("panda", "camel", "frog", "polar_bear", "fox", "goat", "parrot", "bee", "axolotl",
                "turtle"))
            if (!ids.contains("cityworld:" + want))
                fail("zoo catalog: cityworld:" + want + " not loaded (" + ids + ")");
        List<String> unknown = new ArrayList<>();
        for (var e : entries) {
            var h = e.habitat();
            List<String> blocks = new ArrayList<>(List.of(h.ground(), h.fence(), h.gate()));
            h.scatter().forEach(x -> blocks.add(x.block()));
            h.plants().forEach(x -> blocks.add(x.block()));
            h.rocks().forEach(x -> blocks.add(x.block()));
            h.poolBlocks().forEach(x -> blocks.add(x.block()));
            h.trees().forEach(t -> {
                blocks.add(t.log());
                blocks.add(t.leaves());
                t.hive().ifPresent(blocks::add);
            });
            for (String b : blocks)
                if (me.daddychurchill.CityWorld.worldgen.ZooCatalog.Habitat.block(b, null) == null)
                    unknown.add(e.id() + ":" + b);
        }
        if (!unknown.isEmpty())
            fail("zoo habitats name unknown blocks: " + unknown);
    }

    private void checkVaultRegions() {
        CityWorldGenerator plan = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.APOCALYPSE, -64, 320,
                java.util.Optional.empty(), me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT);
        int vaults = 0, entrances = 0, outside = 0;
        // levels per vault (one entry per entrance, so per vault): 4 to 8, rolled per vault — every vault the same
        // depth would mean the roll is not reaching it, and a split vault (chunks disagreeing) would draw half-levels
        java.util.TreeMap<Integer, Integer> depths = new java.util.TreeMap<>();
        int split = 0;
        for (int px = -6; px <= 5; px++)
            for (int pz = -6; pz <= 5; pz++) {
                PlatMap pm = plan.getPlatMap(px * PlatMap.Width, pz * PlatMap.Width);
                boolean region = me.daddychurchill.CityWorld.Context.NatureContext.isVaultRegion(plan, pm.originX, pm.originZ);
                for (int x = 0; x < PlatMap.Width; x++)
                    for (int z = 0; z < PlatMap.Width; z++)
                        if (pm.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Nature.VaultLot vault) {
                            vaults++;
                            if (vault.isEntrance()) {
                                entrances++;
                                depths.merge(vault.getLevels(), 1, Integer::sum);
                            }
                            if (!region)
                                outside++;
                            if (levelsOfEntrance(pm) >= 0 && vault.getLevels() != levelsOfEntrance(pm))
                                split++;
                        }
            }
        report.put("vault.lots", Integer.toString(vaults));
        report.put("vault.entrances", Integer.toString(entrances));
        if (vaults == 0 || entrances == 0)
            fail("APOCALYPSE planned no vault (or no vault entrance) over 144 platmaps, so the region check proves nothing");
        if (outside > 0)
            fail(outside + " vault lots lie outside a vault region — CityWorldAPI.findVaultEntrances would never find them");
        report.put("vault.levels", depths.toString());
        if (!depths.isEmpty() && (depths.firstKey() < 4 || depths.lastKey() > 8 || depths.size() == 1 && entrances > 4))
            fail("vault depths " + depths + " — expected a spread of 4 to 8 levels in the overworld");
        if (split > 0)
            fail(split + " vault chunks disagree with their platmap's entrance on the number of levels");
    }

    /**
     * Zones ({@code zones}, 7.7) and the two switches beside them. Without zones nothing is asked
     * differently (the plan hashes say the rest); with them every platmap is one zone, the zones lie in patches in
     * about the shares asked for, the same on every run, and while a district is drawn the questions the world
     * used to answer (is this an Apocalypse, do buildings decay) are answered by its zone. All of it from the
     * generator alone: no chunk is made.
     */
    /**
     * A settlement map's cities over their cell's edge (7.7), on a made-up map at the closest spacing: a city 1,280
     * blocks across centred near its cell's east edge, a small town beside it in the next cell, and a town two cells
     * away that is near enough to meet it. A world made with 7.7 builds the city whole, into the next cell; the
     * town in its way is not built; the far one is built smaller; no two cities' ground meets; and the answer does
     * not depend on which cell was asked first. An older world's cities are cut to the cell, as they were.
     */
    private void checkSpill() {
        var cities = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.DEFAULT.withSpacing(1024);
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights flat = (x, z) -> 70;
        var town = me.daddychurchill.CityWorld.api.CitySettlements.Settlement.TOWN;
        var map = new me.daddychurchill.CityWorld.api.CitySettlements.SettlementMap() {
            @Override
            public me.daddychurchill.CityWorld.api.CitySettlements.Settlement at(int x, int z) {
                double city = Math.hypot(x - 1000, z - 500);
                if (city <= 560)
                    return me.daddychurchill.CityWorld.api.CitySettlements.Settlement.CITY;
                if (Math.hypot(x - 1750, z - 400) <= 80 || Math.hypot(x - 2130, z - 500) <= 250)
                    return town;
                return city <= 640 ? me.daddychurchill.CityWorld.api.CitySettlements.Settlement.SUBURB
                        : me.daddychurchill.CityWorld.api.CitySettlements.Settlement.NONE;
            }
        };
        var spilled = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, flat, (x, z) -> false, cities,
                true, map, true);
        var reversed = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, flat, (x, z) -> false, cities,
                true, map, true);
        var cut = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, flat, (x, z) -> false, cities,
                true, map, false);
        // the far town's cell first in one, the city's first in the other
        var farFirst = reversed.cellSite(2, 0);
        var big = spilled.cellSite(0, 0);
        var beside = spilled.cellSite(1, 0);
        var far = spilled.cellSite(2, 0);
        var bigCut = cut.cellSite(0, 0);
        var farCut = cut.cellSite(2, 0);
        int fits = me.daddychurchill.CityWorld.worldgen.CitySites.largestThatFits(1024);
        report.put("cities.spill", "a city 1,280 across at spacing 1024: " + (big == null ? "none" : big.districts() + " across")
                + " (cut to the cell: " + (bigCut == null ? "none" : bigCut.districts() + " across") + "); the town beside it "
                + (beside == null ? "not built" : beside.districts() + " across") + "; the town two cells off "
                + (far == null ? "none" : far.districts() + " across") + " (cut: " + (farCut == null ? "none" : farCut.districts() + " across") + ")");
        if (big == null || big.districts() != 8) {
            fail("spill: a town 1,280 blocks across at spacing 1024 should be built 8 districts across in a 7.7 world, got "
                    + (big == null ? "none" : big.districts()));
            return;
        }
        if (bigCut == null || bigCut.districts() != fits)
            fail("spill: an older world should still cut that city to the " + fits + " that fit its cell, got "
                    + (bigCut == null ? "none" : bigCut.districts()));
        if (farCut == null || farCut.districts() != 3)
            fail("spill: an older world should build the town two cells off 3 across, got "
                    + (farCut == null ? "none" : farCut.districts()));
        // the city's ground in the next cell is the city's
        for (int[] at : new int[][] { { 1100, 500 }, { 1600, 500 }, { 1000, -100 } })
            if (spilled.siteAt(at[0], at[1]) != big)
                fail("spill: the column " + at[0] + ", " + at[1] + ", in the next cell and inside the city, is not the city's");
        if (beside != null)
            fail("spill: a small town inside the big city's reach was built as a city of its own, at " + beside.centreX()
                    + ", " + beside.centreZ());
        if (far == null || far.districts() >= 3)
            fail("spill: the town two cells off, too near the city at its full size, should be built smaller, got "
                    + (far == null ? "none" : far.districts() + " across"));
        if (far == null ? farFirst != null : farFirst == null || farFirst.centreX() != far.centreX()
                || farFirst.centreZ() != far.centreZ() || farFirst.districts() != far.districts())
            fail("spill: the town two cells off came out differently when its cell was asked before the city's");
        java.util.List<me.daddychurchill.CityWorld.worldgen.CitySites.Site> all = new java.util.ArrayList<>();
        for (int cx = -2; cx <= 4; cx++)
            for (int cz = -2; cz <= 2; cz++) {
                var site = spilled.cellSite(cx, cz);
                if (site != null)
                    all.add(site);
            }
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++) {
                var a = all.get(i);
                var b = all.get(j);
                if (Math.hypot(a.centreX() - b.centreX(), a.centreZ() - b.centreZ()) < a.reach() + b.reach())
                    fail("spill: the cities at " + a.centreX() + ", " + a.centreZ() + " and " + b.centreX() + ", "
                            + b.centreZ() + " share ground");
            }
    }

    /**
     * Road kinds (8.0, worldgen/RoadKinds): CityWorld's own files are read, the main roads of the grid come 2 to 4
     * lines apart on both axes and answer the same asked again, and the self-test's world (made now, so stamped for
     * them) lays a kind on some of its roads and leaves the world's one road on the rest.
     */
    /**
     * 8.0: railways on vanilla land, on the highway check's land (flat, a ridge and a river between the cells). Every
     * line planned is one track from end to end: each cell beside the last and at most a block up or down, every rail
     * joined to both its neighbours, a station level along its platform, a powered rail on every slope and never more
     * than {@code poweredEvery} rails from the last (but across a level crossing, where there can be none), and no
     * crossing left with less room than the table asks. Asked twice, the plan is the same.
     */
    private void checkRailways() {
        final int ridgeX0 = 2000, ridgeX1 = 2096, riverZ0 = 2000, riverZ1 = 2040;
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights land = (x, z) -> x >= ridgeX0 && x <= ridgeX1 ? 110
                : z >= riverZ0 && z <= riverZ1 ? 55 : 70;
        var cities = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.DEFAULT;
        var settings = new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways(true, 24, true, 3, true);
        java.util.List<String> signatures = new java.util.ArrayList<>();
        int lines = 0, cells = 0, widest = 0, refused = 0, doubles = 0, sided = 0;
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>(), crossed = new java.util.TreeMap<>();
        for (int pass = 0; pass < 2; pass++) {
            var sites = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, land,
                    (x, z) -> z >= riverZ0 && z <= riverZ1 && !(x >= ridgeX0 && x <= ridgeX1), cities);
            var highways = new me.daddychurchill.CityWorld.worldgen.Highways(sites, null, cities.highways(), null, false, true);
            var rails = new me.daddychurchill.CityWorld.worldgen.Railways(sites, highways, null, cities.highways().reach(),
                    settings);
            java.util.List<String> refusals = new java.util.ArrayList<>();
            var links = rails.linksOfCells(0, 0, 1, 1, refusals);
            StringBuilder signature = new StringBuilder();
            for (var link : links) {
                int n = link.cells();
                signature.append(n).append(':').append(link.x()[0]).append(',').append(link.z()[0]).append(',')
                        .append(java.util.Arrays.hashCode(link.x()) ^ java.util.Arrays.hashCode(link.z()) * 31
                                ^ java.util.Arrays.hashCode(link.bed()) * 961)
                        .append(' ');
                if (pass > 0)
                    continue;
                lines++;
                cells += n;
                String name = "railway (" + link.a().centreX() + "," + link.a().centreZ() + ")->(" + link.b().centreX() + ","
                        + link.b().centreZ() + ")";
                int station = me.daddychurchill.CityWorld.worldgen.Railways.STATION_LEN;
                if (n < 2 * station + 2) {
                    fail(name + " is " + n + " cells: shorter than its two stations");
                    continue;
                }
                int apart = 0, jumps = 0, slopesUnpowered = 0, gap = 0, lastPowered = -1;
                boolean levelSince = false;
                for (int i = 0; i < n; i++) {
                    kinds.merge(link.kind()[i].name(), 1, Integer::sum);
                    if (i > 0 && Math.abs(link.x()[i] - link.x()[i - 1]) + Math.abs(link.z()[i] - link.z()[i - 1]) != 1)
                        apart++;
                    if (i > 0 && Math.abs(link.bed()[i] - link.bed()[i - 1]) > 1)
                        jumps++;
                    if (link.shape()[i].isAscending() && !link.powered()[i] && i > 0 && i < n - 1)
                        slopesUnpowered++;
                    if (link.kind()[i] == me.daddychurchill.CityWorld.worldgen.Railways.Kind.LEVEL)
                        levelSince = true;
                    if (link.powered()[i]) {
                        if (!levelSince && lastPowered >= 0)
                            gap = Math.max(gap, i - lastPowered);
                        lastPowered = i;
                        levelSince = false;
                    }
                }
                widest = Math.max(widest, gap);
                for (int i = 1; i < station; i++)
                    if (link.bed()[i] != link.bed()[0] || link.bed()[n - 1 - i] != link.bed()[n - 1]) {
                        fail(name + ": a station is not level along its platform (cell " + i + ")");
                        break;
                    }
                int breaks = me.daddychurchill.CityWorld.worldgen.Railways.breaks(link);
                if (apart > 0 || jumps > 0 || breaks > 0)
                    fail(name + " is not one track: " + apart + " cells not beside the last, " + jumps
                            + " steps of more than a block, " + breaks + " rails not joined to both neighbours");
                if (slopesUnpowered > 0)
                    fail(name + ": " + slopesUnpowered + " climbing rails are not powered");
                if (gap > settings.poweredEvery())
                    fail(name + ": " + gap + " rails between two powered rails, over the " + settings.poweredEvery() + " asked");
                if (link.stats().blocking() > 0)
                    fail(name + ": " + link.stats().blocking() + " crossings leave a road less room than the table asks");
                // a train mod's own track on the line (integration/TrackKit): its layout, which is arithmetic and
                // needs no mod
                for (var kit : me.daddychurchill.CityWorld.integration.TrackKits.kits()) {
                    String wrong = kit.check(link);
                    if (wrong != null)
                        fail(name + " as " + kit.id() + " track: " + wrong);
                }
                // its trains' siding in MTR's track (checked with the layout above)
                var sidingLayout = me.daddychurchill.CityWorld.integration.mtr.MtrLayout.of(link,
                        me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.Trains.DEFAULT.siding());
                if (sidingLayout != null && sidingLayout.siding() != null)
                    sided++;
                // nothing of a line on a city's ground: its stations stand past the city's last chunk
                int onCity = 0;
                for (int i = 0; i < n; i++)
                    if (sites.isCityChunk(link.x()[i] >> 4, link.z()[i] >> 4))
                        onCity++;
                if (onCity > 0)
                    fail(name + ": " + onCity + " cells of track on a city's ground");
                // a main line (one of its cities three districts across or more) has a second track, clear of the first
                boolean main = Math.max(link.a().districts(), link.b().districts()) >= settings.doubleTrack();
                if (link.twin() != main)
                    fail(name + (main ? " is a main line with one track" : " is a lesser line with two tracks"));
                if (link.twin()) {
                    doubles++;
                    java.util.Set<Long> first = new java.util.HashSet<>();
                    for (int i = 0; i < n; i++)
                        first.add(((long) link.x()[i] << 32) ^ (link.z()[i] & 0xffffffffL));
                    int touching = 0;
                    for (int i = 0; i < n; i++) {
                        int tx = link.x()[i] + link.twinX(), tz = link.z()[i] + link.twinZ();
                        if (first.contains(((long) tx << 32) ^ (tz & 0xffffffffL))
                                || first.contains(((long) (tx + 1) << 32) ^ (tz & 0xffffffffL))
                                || first.contains(((long) (tx - 1) << 32) ^ (tz & 0xffffffffL))
                                || first.contains(((long) tx << 32) ^ ((tz + 1) & 0xffffffffL))
                                || first.contains(((long) tx << 32) ^ ((tz - 1) & 0xffffffffL)))
                            touching++;
                    }
                    if (touching > 0)
                        fail(name + ": " + touching + " rails of its second track touch the first");
                }
            }
            if (pass == 0) {
                refused = refusals.size();
                // between lines: a real distance, or a crossing with a loading gauge of clear air
                for (String wrong : me.daddychurchill.CityWorld.worldgen.Railways.tooClose(links, rails.apart(),
                        rails.rules().clearance()))
                    fail("railways: " + wrong);
                // (and that check can see: a line laid on top of a copy of itself is the plainest breach there is)
                if (!links.isEmpty() && me.daddychurchill.CityWorld.worldgen.Railways
                        .tooClose(java.util.List.of(links.get(0), links.get(0)), rails.apart(), rails.rules().clearance()).isEmpty())
                    fail("railways: the check of lines too close to each other does not see a line laid on top of another");
                for (var link : links)
                    for (var c : link.stats().made().list()) {
                        crossed.merge(c.way() + " " + c.meets(), 1, Integer::sum);
                        if (c.way() == me.daddychurchill.CityWorld.worldgen.Crossings.Way.LEVEL
                                && c.meets() != me.daddychurchill.CityWorld.worldgen.Crossings.Meets.ROAD)
                            fail("railways: a level crossing of a " + c.meets());
                    }
            }
            signatures.add(signature.toString());
        }
        if (lines == 0)
            fail("railways: no line planned among four cells of flat land (" + refused + " refused)");
        if (!signatures.get(0).equals(signatures.get(1)))
            fail("railways: the same land planned twice gave different lines");
        // the crossings table: a railway never meets another on the level (vanilla rails cannot cross), a wide road is
        // only ever bridged, and each switch takes its way out of the table
        var meetsRail = me.daddychurchill.CityWorld.worldgen.Crossings.Meets.RAILWAY;
        var meetsRoad = me.daddychurchill.CityWorld.worldgen.Crossings.Meets.ROAD;
        var meetsWide = me.daddychurchill.CityWorld.worldgen.Crossings.Meets.WIDE_ROAD;
        var wayLevel = me.daddychurchill.CityWorld.worldgen.Crossings.Way.LEVEL;
        var wayOver = me.daddychurchill.CityWorld.worldgen.Crossings.Way.OVER;
        var wayUnder = me.daddychurchill.CityWorld.worldgen.Crossings.Way.UNDER;
        var byDefault = me.daddychurchill.CityWorld.worldgen.Crossings.Rules.DEFAULT;
        var railWays = me.daddychurchill.CityWorld.worldgen.Crossings.ways(meetsRail, byDefault);
        if (railWays.contains(wayLevel) || !railWays.contains(wayOver) || !railWays.contains(wayUnder))
            fail("railways: the crossings table gives a railway meeting a railway " + railWays + ", not over and under only");
        if (!me.daddychurchill.CityWorld.worldgen.Crossings.ways(meetsRail,
                new me.daddychurchill.CityWorld.worldgen.Crossings.Rules(true, true, false, 8)).isEmpty())
            fail("railways: lines told not to cross each other, and the table still lets them");
        if (me.daddychurchill.CityWorld.worldgen.Crossings.ways(meetsWide, true).contains(wayLevel))
            fail("railways: the crossings table lets a railway cross a dual carriageway on the level");
        if (me.daddychurchill.CityWorld.worldgen.Crossings.ways(meetsRoad, false).contains(wayLevel))
            fail("railways: level crossings turned off, and the table still offers one");
        if (me.daddychurchill.CityWorld.worldgen.Crossings.ways(meetsRoad,
                new me.daddychurchill.CityWorld.worldgen.Crossings.Rules(true, false, true, 8)).contains(wayUnder))
            fail("railways: road bridges turned off, and the table still passes a line under a road on the ground");
        // and the way is chosen by the ground: on the level where road and line are one height, over where the line is
        // already high, under where it is low
        for (int[] ask : new int[][] { { 70, 0 }, { 79, 1 }, { 60, 2 } }) {
            var first = me.daddychurchill.CityWorld.worldgen.Crossings.order(meetsRoad, byDefault, ask[0], 70, 70, 70).get(0);
            var want = ask[1] == 0 ? wayLevel : ask[1] == 1 ? wayOver : wayUnder;
            if (first != want)
                fail("railways: a line at y" + ask[0] + " meeting a road at y70 would first try " + first + ", not " + want);
        }
        // nobody asked: on in a world made with 8.2, off in one made before; what the settings say stands in both
        var unasked = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.DEFAULT;
        if (!unasked.enabled(true) || unasked.enabled(false) || unasked.withEnabled(false).enabled(true)
                || !unasked.withEnabled(true).enabled(false))
            fail("railways: not on by default in a world made with 8.2 and off in one made before, or a switch does not stand");
        // the setting survives its codec, in the cities group; and a world that never heard of it reads the default
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.CODEC;
        var asked = new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways(true, 16, false, 2, false)
                .withCrossings(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.RailCrossings(false, false, 10, 32, 50, false))
                .withTrack("vanilla");
        var written = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, cities.withRailways(asked)).result().orElse(null);
        var read = written == null ? null : codec.parse(com.mojang.serialization.JsonOps.INSTANCE, written).result().orElse(null);
        if (read == null || !asked.equals(read.railways()))
            fail("cities.railways did not survive its codec: " + (read == null ? null : read.railways()));
        if (!"auto".equals(me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.DEFAULT.track()))
            fail("cities.railways.track is not automatic by default");
        else if (written.isJsonObject() && written.getAsJsonObject().has("railways")) {
            written.getAsJsonObject().remove("railways");
            var old = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, written).result().orElse(null);
            if (old == null || old.railways().asked().isPresent())
                fail("cities without a railways group reads as if somebody had switched the railways");
            else if (!old.railways().crossings().equals(me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.RailCrossings.DEFAULT))
                fail("railways without a crossings group does not read as the default crossings: " + old.railways().crossings());
        } else
            fail("cities.railways is not written under that name in the cities group: " + written);
        // switched off is written down: left out it would read as on
        var shut = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, cities.withRailways(unasked.withEnabled(false)))
                .result().flatMap(j -> codec.parse(com.mojang.serialization.JsonOps.INSTANCE, j).result()).orElse(null);
        if (shut == null || shut.railways().enabled(true))
            fail("cities.railways switched off does not survive its codec: " + (shut == null ? null : shut.railways()));
        // cities.riverWalls the same way: the default where it was never written, and its own value back
        if (read != null && read.riverWalls() != me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.RIVER_WALLS)
            fail("cities.riverWalls does not read as its default where it is not asked for: " + read.riverWalls());
        if (written != null && written.isJsonObject()) {
            written.getAsJsonObject().addProperty("riverWalls", 0);
            var off = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, written).result().orElse(null);
            if (off == null || off.riverWalls() != 0)
                fail("cities.riverWalls 0 did not survive its codec");
            // ...and cities.riverQuays beside it
            if (off != null && off.riverQuays() != me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.RIVER_QUAYS)
                fail("cities.riverQuays does not read as its default where it is not asked for: " + off.riverQuays());
            written.getAsJsonObject().addProperty("riverQuays", 5);
            var five = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, written).result().orElse(null);
            if (five == null || five.riverQuays() != 5 || five.riverWalls() != 0)
                fail("cities.riverQuays 5 did not survive its codec");
        }
        report.put("railways.check", lines + " lines (" + doubles + " of two tracks), " + refused + " refused, " + cells + " cells " + kinds
                + "; crossings " + crossed + "; at most " + widest + " rails between powered rails; the same planned twice");
        checkTrainSettings();
        report.put("railways.trains", sided + " of " + lines + " lines with a siding for their trains in MTR's track");
    }

    /** {@code cities.railways.trains}, {@code .mtr} and {@code .create} (8.0) through their codec. */
    private void checkTrainSettings() {
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.CODEC;
        var def = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.DEFAULT;
        var asked = def.withTrains(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.Trains("drive", 52));
        var json = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, asked).getOrThrow(false, m -> { });
        var back = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow(false, m -> { });
        if (!back.trains().equals(asked.trains()) || !back.mtr().equals(def.mtr()) || !back.create().equals(def.create()))
            fail("railways' trains settings did not survive their codec: " + back.trains() + " " + back.mtr() + " " + back.create());
        var bare = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonObject()).getOrThrow(false, m -> { });
        if (!bare.trains().equals(def.trains()) || !bare.mtr().equals(def.mtr()) || !bare.create().equals(def.create()))
            fail("railways without trains settings do not read as the defaults: " + bare.trains() + " " + bare.mtr());
        var bad = new com.google.gson.JsonObject();
        var trains = new com.google.gson.JsonObject();
        trains.addProperty("service", "sometimes");
        bad.add("trains", trains);
        // (this line's codec library reads an optional field it cannot take as one left out: the default, not a failure)
        var read = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, bad).result();
        if (read.isPresent() && !read.get().trains().service().equals(def.trains().service()))
            fail("railways' trains.service took a value it does not know: " + read.get().trains().service());
    }

    /**
     * 8.0: a highway's deck is the tightest line in a band round the ground ({@code Highways.taut}). On bands made at
     * random: it stays in its band, keeps to the grade the band was made for, is straight where a straight line
     * fits, and is no longer than the middle of the band (which any smoothing may fall back on).
     */
    private void checkTautDeck() {
        java.util.Random random = new java.util.Random(PLAN_SEED);
        int outside = 0, steep = 0, longer = 0, bent = 0;
        double perStep = 0.2;
        for (int trial = 0; trial < 200; trial++) {
            int n = 20 + random.nextInt(200);
            double[] lo = new double[n], hi = new double[n];
            double y = 64;
            boolean flat = trial % 10 == 0;
            for (int i = 0; i < n; i++) {
                y += flat ? 0 : random.nextGaussian() * (1 + random.nextInt(3));
                lo[i] = y - 6;
                hi[i] = y + 6;
            }
            lo[0] = hi[0] = 64;
            lo[n - 1] = hi[n - 1] = flat ? 70 : Math.max(64 - (n - 1) * perStep, Math.min(64 + (n - 1) * perStep, y));
            me.daddychurchill.CityWorld.worldgen.Highways.slopes(lo, hi, perStep);
            double[] line = me.daddychurchill.CityWorld.worldgen.Highways.taut(lo, hi);
            double length = 0, middle = 0;
            boolean out = false, over = false;
            for (int i = 0; i < n; i++) {
                out |= line[i] < lo[i] - 1e-6 || line[i] > hi[i] + 1e-6;
                if (i > 0) {
                    over |= Math.abs(line[i] - line[i - 1]) > perStep + 1e-6;
                    length += Math.hypot(1, line[i] - line[i - 1]);
                    middle += Math.hypot(1, (lo[i] + hi[i]) / 2 - (lo[i - 1] + hi[i - 1]) / 2);
                }
            }
            if (out)
                outside++;
            if (over)
                steep++;
            if (length > middle + 1e-6)
                longer++;
            if (flat && n > 40)
                for (int i = 0; i < n; i++)
                    if (Math.abs(line[i] - (64 + 6.0 * i / (n - 1))) > 1e-6) {
                        bent++;
                        break;
                    }
        }
        if (outside + steep + longer + bent > 0)
            fail("highway smoothing: of 200 bands " + outside + " lines leave their band, " + steep + " are steeper than the grade, "
                    + longer + " are longer than the band's middle, " + bent + " are bent where a straight line fits");
        report.put("highways.taut", "200 bands: " + outside + " outside, " + steep + " steep, " + longer + " longer, " + bent + " bent");
        checkHighwayJunctionEnd();
    }

    /**
     * A road that ends at a junction with a bigger road (8.0, {@code cities.highways.merge}) is cut square there and
     * keeps its width to it; an end at a gate is rounded and narrows to the street. On a road laid out by hand: a
     * motorway of 200 blocks along x, asked about a column 3 blocks past each end and about its width 10 blocks in.
     */
    private void checkHighwayJunctionEnd() {
        int n = 101;
        double[] xs = new double[n], zs = new double[n], h = new double[n];
        int[] ys = new int[n];
        var kinds = new me.daddychurchill.CityWorld.worldgen.Highways.Kind[n];
        for (int i = 0; i < n; i++) {
            xs[i] = i * me.daddychurchill.CityWorld.worldgen.Highways.STEP;
            ys[i] = 70;
            h[i] = 70;
            kinds[i] = me.daddychurchill.CityWorld.worldgen.Highways.Kind.GROUND;
        }
        java.util.List<String> wrong = new java.util.ArrayList<>();
        for (int join = 0; join < 4; join++) {
            boolean joinA = (join & 1) != 0, joinB = (join & 2) != 0;
            var link = new me.daddychurchill.CityWorld.worldgen.Highways.Link(null, null, xs, zs, ys, h, kinds, -40, -40, 240, 40, 0,
                    4, 10, joinA, joinB, new double[] { 0, 0, 200, 0 }, new boolean[xs.length]);
            var links = java.util.List.of(link);
            boolean pastA = me.daddychurchill.CityWorld.worldgen.Highways.nearestDeck(links, -3, 0.5, 20) != null;
            boolean pastB = me.daddychurchill.CityWorld.worldgen.Highways.nearestDeck(links, 203, 0.5, 20) != null;
            boolean beside = me.daddychurchill.CityWorld.worldgen.Highways.nearestDeck(links, 100, 3.5, 20) != null;
            if (pastA == joinA || pastB == joinB || !beside)
                wrong.add("ends " + joinA + "/" + joinB + ": a column past a is " + (pastA ? "the road's" : "not the road's")
                        + ", past b " + (pastB ? "the road's" : "not the road's") + ", beside its middle "
                        + (beside ? "the road's" : "not the road's"));
            if (link.halfAt(10) != (joinA ? 10 : 4) || link.halfAt(190) != (joinB ? 10 : 4) || link.halfAt(100) != 10)
                wrong.add("ends " + joinA + "/" + joinB + ": half its width 10 blocks in is " + link.halfAt(10) + " and "
                        + link.halfAt(190) + ", in the middle " + link.halfAt(100));
        }
        if (!wrong.isEmpty())
            fail("a highway's end at a junction: " + wrong);
        var on = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Highways.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonObject()).result().orElse(null);
        com.google.gson.JsonObject asked = new com.google.gson.JsonObject();
        asked.addProperty("merge", false);
        var off = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Highways.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, asked).result().orElse(null);
        if (on == null || !on.merge() || off == null || off.merge())
            fail("cities.highways.merge: unset reads " + (on == null ? "nothing" : on.merge()) + ", false reads "
                    + (off == null ? "nothing" : off.merge()));
        report.put("highways.junction", "four ends cut or rounded as asked, " + wrong.size() + " wrong; merge on by default");
    }

    private void checkRoadKinds(MinecraftServer server) {
        int kinds = me.daddychurchill.CityWorld.worldgen.RoadKinds.count();
        if (kinds < 9)
            fail("road kinds: " + kinds + " known, and CityWorld ships 9");
        report.put("roads.kinds", String.valueOf(kinds));
        for (boolean northSouth : new boolean[] { true, false }) {
            int last = Integer.MIN_VALUE, least = Integer.MAX_VALUE, most = 0, mains = 0;
            for (int line = -3000; line <= 3000; line++) {
                boolean main = me.daddychurchill.CityWorld.worldgen.RoadKinds.mainLine(PLAN_SEED, northSouth, line, 3, 1);
                if (main != me.daddychurchill.CityWorld.worldgen.RoadKinds.mainLine(PLAN_SEED, northSouth, line, 3, 1))
                    fail("road kinds: line " + line + " is a main road on one asking and not on the next");
                if (!main)
                    continue;
                if (last != Integer.MIN_VALUE) {
                    least = Math.min(least, line - last);
                    most = Math.max(most, line - last);
                }
                last = line;
                mains++;
            }
            if (least < 2 || most > 4)
                fail("road kinds: main " + (northSouth ? "north-south" : "east-west") + " roads come " + least + " to "
                        + most + " lines apart (2 to 4)");
            report.put("roads.mains." + (northSouth ? "ns" : "we"), mains + " of 6001, " + least + " to " + most + " apart");
            // 8.0: one main road in every three is a highway, and only a main road is one
            int highways = 0;
            for (int line = -3000; line <= 3000; line++)
                if (me.daddychurchill.CityWorld.worldgen.RoadKinds.mainLine(PLAN_SEED, northSouth, line, 3, 1)
                        && me.daddychurchill.CityWorld.worldgen.RoadKinds.highwayLine(PLAN_SEED, northSouth, line, 3, 3))
                    highways++;
            if (highways < mains / 3 - 1 || highways > mains / 3 + 1
                    || me.daddychurchill.CityWorld.worldgen.RoadKinds.highwayLine(PLAN_SEED, northSouth, 0, 3, 0))
                fail("road kinds: " + highways + " highways among " + mains + " main "
                        + (northSouth ? "north-south" : "east-west") + " roads (one in three, none at every 0)");
            report.put("roads.highways." + (northSouth ? "ns" : "we"), highways + " of " + mains + " main roads");
        }
        if (!(server.overworld().getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator cw))
            return;
        CityWorldGenerator context = cw.getContext(server.overworld());
        if (!context.roadKinds) {
            fail("road kinds: the self-test's world, made now, does not lay them");
            return;
        }
        java.util.Map<String, Integer> laid = new java.util.TreeMap<>();
        java.util.Map<Integer, Integer> verges = new java.util.TreeMap<>();
        int width = me.daddychurchill.CityWorld.Support.PlatMap.Width;
        int oneLine = 0, crossed = 0;
        for (int cx = -6 * width; cx < 6 * width; cx++)
            for (int cz = -6 * width; cz < 6 * width; cz++)
                if (context.getPlatMap(cx, cz).getMapLot(cx, cz) instanceof me.daddychurchill.CityWorld.Plats.RoadLot road) {
                    laid.merge(road.roadKindName(context), 1, Integer::sum);
                    verges.merge(road.verge(context), 1, Integer::sum);
                    // where two lines of the grid cross and one is built, the road is a chunk of that one: its tier
                    if (Math.floorMod(cx - 2, 5) != 0 || Math.floorMod(cz - 2, 5) != 0 || road.isRoundaboutRoad()
                            || (context.highways != null && context.highways.exitRoadAt(cx, cz)))
                        continue;
                    boolean[] arms = new boolean[4];
                    String along = null;
                    for (int side = 0; side < 4; side++) {
                        int nx = cx + (side == 0 ? -1 : side == 1 ? 1 : 0), nz = cz + (side == 2 ? -1 : side == 3 ? 1 : 0);
                        if (context.getPlatMap(nx, nz).getMapLot(nx, nz) instanceof me.daddychurchill.CityWorld.Plats.RoadLot arm
                                && !arm.isRoundaboutRoad()
                                && !(context.highways != null && context.highways.exitRoadAt(nx, nz))) {
                            arms[side] = true;
                            along = arm.roadKindName(context);
                        }
                    }
                    if ((arms[0] || arms[1]) == (arms[2] || arms[3]) || along == null)
                        continue;
                    oneLine++;
                    String here = road.roadKindName(context);
                    if ((here.endsWith("(main)") || here.equals("main")) != (along.endsWith("(main)") || along.equals("main")) && crossed++ < 3)
                        fail("road kinds: the road at chunk " + cx + "," + cz + " is " + here
                                + " and the one road through it is " + along);
                }
        report.put("roads.crossings", oneLine + " with one line built, " + crossed + " of another tier");
        report.put("roads.laid", laid.toString());
        // widths (8.0): CityWorld's own lanes and tracks are narrower than the ten blocks, the town's roads are not
        report.put("roads.verges", verges.toString());
        if (verges.getOrDefault(0, 0) == 0 || verges.size() < 2)
            fail("road widths: of the roads within six platmaps of the origin, by verge: " + verges
                    + " (some of the full width and some narrower)");
        if (verges.keySet().stream().anyMatch(v -> v < 0 || v > 3))
            fail("road widths: a verge outside 0 to 3: " + verges);
        if (laid.keySet().stream().noneMatch(k -> k.indexOf(':') >= 0))
            fail("road kinds: no road within six platmaps of the origin is of a kind (" + laid + ")");
        if (laid.keySet().stream().noneMatch(k -> k.endsWith("highway") || k.endsWith("(highway)")))
            fail("road kinds: no road within six platmaps of the origin is a highway (" + laid + ")");
        if (!laid.containsKey("main") || !laid.containsKey("side"))
            fail("road kinds: no road within six platmaps of the origin keeps the world's own road (" + laid + ")");
        checkParking(context, width);
    }

    /**
     * 8.0: car parks and drives are paved as the road they open onto, by its kind ({@code RoadLot.parkingFor}). On
     * the roads within six platmaps of the origin: a kind's parking is its surface less the unpaved blocks
     * ({@code #cityworld:road/unpaved}), so a farm track (dirt path) gives none and a construction road's leaves its
     * coarse dirt out, and an industrial road's is its concrete. And every chunk of a car park takes the same road.
     */
    private void checkParking(CityWorldGenerator context, int width) {
        java.util.Map<String, String> byKind = new java.util.TreeMap<>();
        int unpaved = 0, paved = 0;
        for (int cx = -6 * width; cx < 6 * width; cx++)
            for (int cz = -6 * width; cz < 6 * width; cz++)
                if (context.getPlatMap(cx, cz).getMapLot(cx, cz) instanceof me.daddychurchill.CityWorld.Plats.RoadLot road) {
                    String kind = road.roadKindName(context);
                    var parking = road.parkingSurface();
                    String blocks = parking == null ? "none" : parking.blocks().stream().map(m -> m.name())
                            .sorted().collect(java.util.stream.Collectors.joining("+"));
                    String was = byKind.putIfAbsent(kind, blocks);
                    if (was != null && !was.equals(blocks))
                        fail("parking: two roads of " + kind + " give " + was + " and " + blocks);
                    if (parking == null)
                        continue;
                    for (var m : parking.blocks())
                        if (m.getBlockState().is(me.daddychurchill.CityWorld.worldgen.RoadKinds.UNPAVED) && unpaved++ < 3)
                            fail("parking: a car park off " + kind + " is laid in " + m.name() + ", which is unpaved");
                    paved++;
                }
        String farm = byKind.get("cityworld:farm_track (side)"), building = byKind.get("cityworld:construction_road (side)"),
                works = byKind.get("cityworld:industrial_road (main)");
        if (farm != null && !farm.equals("none"))
            fail("parking: a car park off a farm track is laid in " + farm + " (dirt path is not paving)");
        if (building != null && (building.contains("COARSE_DIRT") || !building.contains("LIGHT_GRAY_CONCRETE")))
            fail("parking: a car park off a construction road is laid in " + building + " (its concrete, not its dirt)");
        if (works != null && !works.contains("LIGHT_GRAY_CONCRETE"))
            fail("parking: a car park off an industrial road is laid in " + works);
        if (farm == null && building == null && works == null)
            fail("parking: no farm track, construction road or industrial road within six platmaps of the origin to check");
        // every chunk of a car park goes by one road
        int parks = 0, split = 0;
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int px = -6; px < 6; px++)
            for (int pz = -6; pz < 6; pz++) {
                var platmap = context.getPlatMap(px * width, pz * width);
                for (int x = 0; x < width; x++)
                    for (int z = 0; z < width; z++) {
                        var lot = platmap.getLot(x, z);
                        if (!(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ParkingLot
                                || lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot)
                                || !seen.add(((long) (platmap.originX + x) << 32) ^ ((platmap.originZ + z) & 0xFFFFFFFFL)))
                            continue;
                        parks++;
                        var road = me.daddychurchill.CityWorld.Plats.RoadLot.parkingRoad(context, platmap, x, z);
                        // its neighbours of the same kind of lot must go by the same road
                        int[][] sides = { { 0, -1 }, { 0, 1 }, { 1, 0 }, { -1, 0 } };
                        for (int[] s : sides) {
                            int nx = x + s[0], nz = z + s[1];
                            if (platmap.inBounds(nx, nz) && platmap.getLot(nx, nz) != null
                                    && platmap.getLot(nx, nz).getClass() == lot.getClass()
                                    && me.daddychurchill.CityWorld.Plats.RoadLot.parkingRoad(context, platmap, nx, nz) != road
                                    && split++ < 3)
                                fail("parking: the car park at chunk " + (platmap.originX + x) + "," + (platmap.originZ + z)
                                        + " goes by another road than the chunk of it beside it");
                        }
                        if (road == null && platmap.frontsRoad(x, z))
                            fail("parking: the car park at chunk " + (platmap.originX + x) + "," + (platmap.originZ + z)
                                    + " fronts a road and goes by none");
                    }
            }
        report.put("roads.parking", paved + " road chunks pave a car park their own way; " + parks + " car park chunks, "
                + split + " split; " + byKind);
    }

    /**
     * The railways of CityWorld's own land (8.0, {@code worldgen/CountryRail}; {@code roads.kinds.railways}): off
     * unless asked for and never in a world made before road kinds; on, the lines, stations and segments are the
     * same on a second planner asked in another order, every chunk of a built segment answers as a piece of it and
     * none beyond a buffer does, a platmap's plan holds a rail lot, a street or wild land on every one, the bridge
     * over another line climbs a block at a time with a powered rail on every climb, and a cart is never more than
     * {@code poweredEvery} rails (a street's width more at a level crossing) from a powered one.
     */
    private void checkCountryRail() {
        var data = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        var def = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CountryRailways.DEFAULT;
        if (!data.roads().kinds().railways().enabled(true) || data.roads().kinds().railways().enabled(false))
            fail("country railways: not on by default in a world made with 8.2 and off in one made before");
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CountryRailways.CODEC;
        var absent = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonObject()).result();
        var asked = codec.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{\"enabled\":true,\"every\":2,\"doubleTrack\":0}")).result();
        if (absent.isEmpty() || !absent.get().equals(def) || asked.isEmpty() || !asked.get().enabled(false) || asked.get().every() != 2
                || asked.get().doubleTrack() != 0 || asked.get().poweredEvery() != def.poweredEvery())
            fail("country railways: the setting through its codec reads " + absent + " when absent and " + asked + " when asked for");
        var withRail = data.withRoads(data.roads().withKinds(data.roads().kinds().withRailways(def.withEnabled(true))));
        var without = data.withRoads(data.roads().withKinds(data.roads().kinds().withRailways(def.withEnabled(false))));
        java.util.function.BiFunction<me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData, Boolean, CityWorldGenerator> world = (
                settings, kinds) -> {
            CityWorldGenerator g = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320, java.util.Optional.empty(),
                    settings);
            g.roadKinds = kinds;
            g.countryRail = me.daddychurchill.CityWorld.worldgen.CountryRail.of(g);
            return g;
        };
        if (world.apply(data, true).countryRail != null)
            fail("country railways: planned in a world made before 8.2 that never asked");
        for (boolean wanted : new boolean[] { true, false }) {
            CityWorldGenerator made82 = world.apply(wanted ? data : without, true);
            made82.flatWalls = true;
            if ((me.daddychurchill.CityWorld.worldgen.CountryRail.of(made82) != null) != wanted)
                fail("country railways: a world made with 8.2 " + (wanted ? "has none by default" : "has them switched off"));
        }
        if (world.apply(withRail, false).countryRail != null)
            fail("country railways: planned in a world made before road kinds");
        CityWorldGenerator one = world.apply(withRail, true), two = world.apply(withRail, true);
        var rail = one.countryRail;
        var again = two.countryRail;
        if (rail == null) {
            fail("country railways: none with the setting on");
            return;
        }
        final int w = PlatMap.Width, reach = 16;
        int lines = 0, stations = 0, built = 0, twin = 0, refused = 0, chunks = 0, differ = 0, bad = 0, beside = 0, bridges = 0;
        java.util.List<int[]> walked = new java.util.ArrayList<>(); // {axis, line, first chunk, last chunk} of built segments
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            for (int line = -reach; line <= reach; line++) {
                if (!rail.lineAt(ns, line))
                    continue;
                lines++;
                if (rail.lineAt(ns, line + 1))
                    beside++;
                int from = ns ? me.daddychurchill.CityWorld.worldgen.CountryRail.STATION_NS
                        : me.daddychurchill.CityWorld.worldgen.CountryRail.STATION_WE;
                for (int p = -reach; p <= reach; p++) {
                    if (!rail.stationOf(ns, line, p))
                        continue;
                    stations++;
                    var s = rail.segmentFrom(ns, line, p);
                    if (s == null)
                        continue;
                    if (s.built()) {
                        built++;
                        if (s.twin())
                            twin++;
                        walked.add(new int[] { axis, line, s.from() * w + from, s.to() * w + from + 1 });
                    } else
                        refused++;
                }
            }
        }
        // the second planner, asked from the far end back: the same answers
        for (int axis = 1; axis >= 0; axis--)
            for (int line = reach; line >= -reach; line--) {
                boolean ns = axis == 1;
                if (rail.lineAt(ns, line) != again.lineAt(ns, line))
                    differ++;
                for (int p = reach; p >= -reach; p--) {
                    if (rail.stationOf(ns, line, p) != again.stationOf(ns, line, p))
                        differ++;
                    else if (rail.stationOf(ns, line, p)
                            && !java.util.Objects.equals(rail.segmentFrom(ns, line, p), again.segmentFrom(ns, line, p)))
                        differ++;
                }
            }
        if (differ > 0)
            fail("country railways: " + differ + " answers differ between two planners of the same seed");
        if (beside > 0)
            fail("country railways: " + beside + " lines run in neighbouring rows");
        int planned = 0, lotsRail = 0, lotsStreet = 0, lotsWild = 0, lotsRiver = 0, widest = 0;
        for (int[] seg : walked) {
            boolean ns = seg[0] == 1;
            var s = rail.segmentFrom(ns, seg[1], Math.floorDiv(seg[2], w));
            int tracks = s.twin() ? 2 : 1;
            for (int along = seg[2]; along <= seg[3]; along++) {
                int[] c = me.daddychurchill.CityWorld.worldgen.CountryRail.chunkOf(ns, seg[1], along);
                var piece = rail.pieceOn(ns, c[0], c[1]);
                boolean station = along < seg[2] + 2 || along > seg[3] - 2;
                chunks++;
                if (piece == null || piece.station() != station || !station && piece.tracks() != tracks || station && piece.tracks() < tracks) {
                    if (bad++ == 0)
                        fail("country railways: chunk " + c[0] + "," + c[1] + " of a built segment answers " + piece);
                    continue;
                }
                // the plan's lot (a few segments: planning is the costly part)
                if (planned < 6) {
                    PlatLot lot = one.getPlatMap(c[0], c[1]).getMapLot(c[0], c[1]);
                    boolean street = lot != null && (lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.ROUNDABOUT);
                    if (lot instanceof me.daddychurchill.CityWorld.Plats.RailLot)
                        lotsRail++;
                    else if (street && Math.floorMod(along, 5) == 2)
                        lotsStreet++;
                    else if (lot != null && lot.style == PlatLot.LotStyle.NATURE)
                        lotsWild++;
                    else if (lot != null && lot.getClass().getPackageName().endsWith(".River"))
                        lotsRiver++; // a town's river and its quays keep their lots: the line goes over on its viaduct
                    else if (bad++ == 0)
                        fail("country railways: the plan has " + (lot == null ? "nothing" : lot.getClass().getSimpleName())
                                + " at chunk " + c[0] + "," + c[1] + " of a line");
                }
            }
            planned++;
            // the rails: a block at a time up and down, a powered rail on every climb, and never far from one
            int last = seg[2] * 16, gap = 0;
            for (int at = seg[2] * 16; at <= seg[3] * 16 + 15; at++) {
                int rise = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.rise(rail, ns, seg[1], at);
                int next = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.rise(rail, ns, seg[1], at + 1);
                boolean powered = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.powered(rail, ns, seg[1], at);
                var shape = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.shape(rail, ns, seg[1], at);
                if (Math.abs(next - rise) > 1 || shape.isAscending() != (next > rise
                        || me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.rise(rail, ns, seg[1], at - 1) > rise)
                        || shape.isAscending() && !powered) {
                    if (bad++ == 0)
                        fail("country railways: the rail at " + at + " along line " + seg[1] + " is " + shape + " at " + rise
                                + " with " + next + " next, powered " + powered);
                }
                if (rise == me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.BRIDGE_RISE && next < rise)
                    bridges++;
                if (powered) {
                    gap = Math.max(gap, at - last);
                    last = at;
                }
            }
            widest = Math.max(widest, gap);
            // and nothing of the line beyond a station where no segment goes on
            int[] before = me.daddychurchill.CityWorld.worldgen.CountryRail.chunkOf(ns, seg[1], seg[2] - 1);
            if (rail.segmentTo(ns, seg[1], Math.floorDiv(seg[2], w)) == null && rail.pieceOn(ns, before[0], before[1]) != null
                    && bad++ == 0)
                fail("country railways: a piece of line before the first station of line " + seg[1] + " at chunk " + before[0] + ","
                        + before[1]);
        }
        if (bad > 1)
            fail("country railways: " + bad + " faults in all (the first is above)");
        // a train mod's own track on the lines (integration/TrackKit, worldgen/CountryTrack): each track of each built
        // segment as each kit lays it (arithmetic: no mod needed), and every block of the lines' tracks laid by one
        // such track, once
        int kitTracks = 0, kitWrong = 0, uncovered = 0, twice = 0, kitStops = 0, kitSided = 0;
        java.util.Map<String, me.daddychurchill.CityWorld.integration.StraightTrack> kitByKey = new java.util.HashMap<>();
        java.util.Set<String> kitSidedKeys = new java.util.HashSet<>();
        java.util.Map<String, java.util.List<me.daddychurchill.CityWorld.integration.StraightTrack>> byLine = new java.util.HashMap<>();
        for (int[] seg : walked) {
            boolean ns = seg[0] == 1;
            var s = rail.segmentFrom(ns, seg[1], Math.floorDiv(seg[2], w));
            for (int t = 0; t < 2; t++) {
                var track = me.daddychurchill.CityWorld.worldgen.CountryTrack.of(rail, one, ns, seg[1], s, t);
                if (track == null)
                    continue;
                kitTracks++;
                byLine.computeIfAbsent(seg[0] + ":" + seg[1] + ":" + t, k -> new java.util.ArrayList<>()).add(track);
                for (var p : track.platforms())
                    kitStops += (p.stopLow() ? 1 : 0) + (p.stopHigh() ? 1 : 0);
                for (var kit : me.daddychurchill.CityWorld.integration.TrackKits.kits()) {
                    String wrong = kit.checkStraight(track);
                    if (wrong != null && kitWrong++ < 3)
                        fail("country railways: " + track.key() + " as " + kit.id() + " track: " + wrong);
                }
                var sidingLayout = me.daddychurchill.CityWorld.integration.mtr.MtrLayout.ofStraight(track,
                        me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.Trains.DEFAULT.siding());
                if (sidingLayout != null && sidingLayout.siding() != null)
                    kitSided++;
                kitByKey.put(track.key(), track);
                if (sidingLayout != null && sidingLayout.siding() != null)
                    kitSidedKeys.add(track.key());
            }
        }
        java.util.Map<String, int[]> ends = new java.util.HashMap<>(); // a line's first and last chunk walked
        for (int[] seg : walked)
            ends.merge(seg[0] + ":" + seg[1], new int[] { seg[2], seg[3] },
                    (x, y) -> new int[] { Math.min(x[0], y[0]), Math.max(x[1], y[1]) });
        for (int[] seg : walked) {
            boolean ns = seg[0] == 1;
            int[] end = ends.get(seg[0] + ":" + seg[1]);
            for (int along = seg[2]; along <= seg[3]; along++) {
                int[] c = me.daddychurchill.CityWorld.worldgen.CountryRail.chunkOf(ns, seg[1], along);
                var piece = rail.pieceOn(ns, c[0], c[1]);
                if (piece == null)
                    continue;
                for (int t = 0; t < piece.tracks(); t++) {
                    int[] laid = me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.laid(piece, t);
                    var mine = byLine.getOrDefault(seg[0] + ":" + seg[1] + ":" + t, java.util.List.of());
                    for (int a = laid[0]; a <= laid[1]; a++) {
                        int at = along * 16 + a, holding = 0;
                        for (var track : mine)
                            if (track.railAt(at) != Integer.MIN_VALUE)
                                holding++;
                        // (a station at either end of what is walked of a line may be laid by a segment not walked)
                        if (holding == 0 && along >= end[0] + 2 && along <= end[1] - 2)
                            uncovered++;
                        if (holding > 1)
                            twice++;
                        if (holding == 1)
                            for (var track : mine)
                                if (track.railAt(at) != Integer.MIN_VALUE && track.railAt(at) != one.streetLevel
                                        + me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.rise(rail, ns, seg[1], at) + 1)
                                    uncovered++;
                    }
                }
            }
        }
        if (kitTracks == 0 || uncovered > 0 || twice > 0)
            fail("country railways as a kit's tracks: " + kitTracks + " tracks; blocks of the lines no track lays (or at the wrong "
                    + "height) " + uncovered + ", laid by two " + twice);
        if (kitWrong > 3)
            fail("country railways: " + kitWrong + " kit layouts wrong in all (the first three are above)");
        int allowed = Math.max(def.poweredEvery(), 18);
        if (widest > allowed)
            fail("country railways: " + widest + " rails from one powered rail to the next (" + allowed + " at most)");
        if (lines == 0 || built == 0 || lotsRail == 0 || lotsStreet == 0)
            fail("country railways: within " + reach + " platmaps of the origin " + lines + " lines, " + built + " segments built, "
                    + lotsRail + " rail lots and " + lotsStreet + " streets crossed in the plan");
        report.put("countryrail.check", lines + " lines, " + stations + " stations, " + built + " segments built (" + twin
                + " of two tracks), " + refused + " not built, " + chunks + " chunks; planned " + Math.min(planned, 6) + " segments: "
                + lotsRail + " rail lots, " + lotsStreet + " streets crossed, " + lotsWild + " wild, " + lotsRiver
                + " riverside; bridges over a line " + bridges
                + "; at most " + widest + " rails between powered rails; as a train mod's tracks " + kitTracks + " ("
                + kitStops + " station stops), sound; the same planned twice");
        // a run (its stretches end to end through their stations, buffer to buffer: one Create train a track) and how
        // many of the runs walked have a train in MTR's track somewhere along them
        java.util.Map<String, Boolean> runs = new java.util.HashMap<>();
        for (var track : kitByKey.values()) {
            var t = track;
            for (int step = 0; step < 512 && !t.bufferLow() && t.low() != null && kitByKey.containsKey(t.low()); step++)
                t = kitByKey.get(t.low());
            runs.merge(t.key(), kitSidedKeys.contains(track.key()), Boolean::logicalOr);
        }
        long runsSided = runs.values().stream().filter(b -> b).count();
        report.put("countryrail.trains", kitSided + " of " + kitTracks + " tracks with a siding for their train in MTR's track; "
                + runs.size() + " runs (one Create train each), " + runsSided + " with an MTR train somewhere along them");
    }

    private void checkZones() {
        var base = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        var none = java.util.Optional.<Boolean>empty();
        java.util.function.Function<me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay, me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData> with =
                base::withDecay;
        java.util.function.BiFunction<WorldStyle, me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData, CityWorldGenerator> world =
                (style, data) -> new CityWorldGenerator(PLAN_SEED, 256, 63, style, -64, 320, java.util.Optional.empty(), data);
        var d = base.decay();
        // (bare names and a full id, to see both are read; a zone no pack declares is left out of the deal)
        var zones = new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Zones(java.util.Optional.of(
                java.util.Map.of("standing", 1.0, "abandoned", 1.0, "cityworld:ruined", 2.0, "nopack:nowhere", 5.0)), 3, "auto");
        var zoned = base.withZones(zones);
        if (me.daddychurchill.CityWorld.worldgen.ZoneKinds.get("ruined") == null
                || me.daddychurchill.CityWorld.worldgen.ZoneKinds.get("nopack:nowhere") != null)
            fail("the zone kinds: CityWorld's own ruined is " + me.daddychurchill.CityWorld.worldgen.ZoneKinds.get("ruined")
                    + ", a zone no pack declares is " + me.daddychurchill.CityWorld.worldgen.ZoneKinds.get("nopack:nowhere"));
        report.put("zones.kinds", String.valueOf(me.daddychurchill.CityWorld.worldgen.ZoneKinds.count()));

        // off: the world's answer everywhere, and the style's vaults and spawners
        CityWorldGenerator modern = world.apply(WorldStyle.MODERN, base), apocalypse = world.apply(WorldStyle.APOCALYPSE, base);
        for (int px = -10; px <= 10; px++)
            for (int pz = -10; pz <= 10; pz++)
                if (modern.zoneAt(px * PlatMap.Width, pz * PlatMap.Width) != CityWorldGenerator.Zone.WORLD) {
                    fail("a world without zones has a zone at platmap " + px + "," + pz);
                    return;
                }
        if (modern.hasVaults() || !apocalypse.hasVaults() || modern.hidesSpawners() || !apocalypse.hidesSpawners())
            fail("vaults and cellar spawners left unset: MODERN " + modern.hasVaults() + "/" + modern.hidesSpawners()
                    + ", APOCALYPSE " + apocalypse.hasVaults() + "/" + apocalypse.hidesSpawners()
                    + " (expected false/false and true/true)");

        // on: one zone a platmap, in patches, in the shares asked for, the same twice
        CityWorldGenerator a = world.apply(WorldStyle.MODERN, zoned), b = world.apply(WorldStyle.MODERN, zoned);
        java.util.EnumMap<CityWorldGenerator.Zone, Integer> tally = new java.util.EnumMap<>(CityWorldGenerator.Zone.class);
        int split = 0, differ = 0, inside = 0, total = 0;
        for (int px = -20; px <= 20; px++)
            for (int pz = -20; pz <= 20; pz++) {
                int cx = px * PlatMap.Width, cz = pz * PlatMap.Width;
                CityWorldGenerator.Zone zone = a.zoneAt(cx, cz);
                tally.merge(zone, 1, Integer::sum);
                total++;
                if (a.zoneAt(cx + PlatMap.Width - 1, cz + PlatMap.Width - 1) != zone || a.zoneAt(cx + 4, cz + 7) != zone)
                    split++;
                if (b.zoneAt(cx, cz) != zone)
                    differ++;
                if (a.zoneAt(cx + PlatMap.Width, cz) == zone && a.zoneAt(cx - PlatMap.Width, cz) == zone
                        && a.zoneAt(cx, cz + PlatMap.Width) == zone && a.zoneAt(cx, cz - PlatMap.Width) == zone)
                    inside++;
            }
        report.put("zones.tally", tally.toString());
        report.put("zones.inside", inside + " of " + total);
        int ruined = tally.getOrDefault(CityWorldGenerator.Zone.RUINED, 0);
        if (tally.containsKey(CityWorldGenerator.Zone.WORLD) || tally.size() != 3)
            fail("zones 1/1/2 over " + total + " platmaps gave " + tally + " (expected all three and nothing else)");
        else if (ruined < total * 35 / 100 || ruined > total * 65 / 100)
            fail("zones 1/1/2: " + ruined + " of " + total + " platmaps ruined (expected about half)");
        if (split > 0)
            fail(split + " platmaps lie in two zones: a district would be half ruined");
        if (differ > 0)
            fail(differ + " platmaps changed zone between two generators of the same seed");
        if (inside < total * 30 / 100)
            fail("zones of size 3 are not patches: only " + inside + " of " + total + " platmaps have their zone on all four sides");

        // while a district is drawn its zone answers; outside one, the world does
        if (a.isApocalypseStyle() || a.decaysBuildings())
            fail("a zoned MODERN world answers as a ruin while nothing is drawn");
        for (CityWorldGenerator.Zone zone : new CityWorldGenerator.Zone[] { CityWorldGenerator.Zone.RUINED,
                CityWorldGenerator.Zone.ABANDONED, CityWorldGenerator.Zone.STANDING }) {
            boolean ruin = zone == CityWorldGenerator.Zone.RUINED;
            for (CityWorldGenerator w : new CityWorldGenerator[] { a, world.apply(WorldStyle.APOCALYPSE, zoned) }) {
                CityWorldGenerator.Dealt before = CityWorldGenerator.enterZone(CityWorldGenerator.Dealt.of(zone));
                try {
                    if (w.isApocalypseStyle() != ruin || w.decaysBuildings() != ruin || w.decaysRoads() != ruin
                            || w.hidesSpawners() != ruin)
                        fail("drawing a " + zone + " district of a " + w.worldStyle + " world: apocalypse "
                                + w.isApocalypseStyle() + ", buildings decay " + w.decaysBuildings() + ", roads "
                                + w.decaysRoads() + ", cellar spawners " + w.hidesSpawners() + " (expected all " + ruin + ")");
                    if (ruin && (w.buildingDecayIntensity() != me.daddychurchill.CityWorld.CityWorldSettings.APOCALYPSE_BUILDING_DECAY
                            || w.roadDecayIntensity() != me.daddychurchill.CityWorld.CityWorldSettings.APOCALYPSE_ROAD_DECAY))
                        fail("a ruined district of a " + w.worldStyle + " world decays at " + w.buildingDecayIntensity()
                                + " / " + w.roadDecayIntensity() + ", not as an Apocalypse does");
                } finally {
                    CityWorldGenerator.exitZone(before);
                }
            }
        }
        if (CityWorldGenerator.drawingKind() != null)
            fail("the drawing zone was left set on this thread: " + CityWorldGenerator.drawingKind());

        // a zone's look is the look while its district is drawn, and the world's own outside it
        CityWorldGenerator.Dealt themed = new CityWorldGenerator.Dealt("selftest:themed", CityWorldGenerator.Zone.WORLD, "selftest_look");
        CityWorldGenerator.Dealt before = CityWorldGenerator.enterZone(themed);
        try {
            String look = me.daddychurchill.CityWorld.Support.Palettes.lookOf(a);
            if (!"selftest_look".equals(look) || a.isApocalypseStyle() || a.decaysBuildings())
                fail("a zone with a look and no state: look " + look + ", apocalypse " + a.isApocalypseStyle()
                        + ", buildings decay " + a.decaysBuildings() + " (expected its look and the world's own state)");
        } finally {
            CityWorldGenerator.exitZone(before);
        }
        if (me.daddychurchill.CityWorld.Support.Palettes.lookOf(a) != null)
            fail("a world with no look has the look " + me.daddychurchill.CityWorld.Support.Palettes.lookOf(a) + " outside a zone");

        // the switches: unset in a zoned MODERN world there are vaults (it has ruin in it); a set value wins
        if (!a.hasVaults())
            fail("a MODERN world with ruined zones has no vaults while decay.vaults is unset");
        var off = with.apply(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay(d.buildingIntensity(),
                d.roadIntensity(), d.oddsOfDecayFire(), d.oddsOfPristineRoad(), java.util.Optional.of(false),
                java.util.Optional.of(true))).withZones(zones);
        CityWorldGenerator set = world.apply(WorldStyle.APOCALYPSE, off), setModern = world.apply(WorldStyle.MODERN, off);
        if (set.hasVaults() || !setModern.hidesSpawners())
            fail("decay.vaults false / hiddenSpawners true: an APOCALYPSE still has vaults (" + set.hasVaults()
                    + ") or a MODERN world hides no spawners (" + setModern.hidesSpawners() + ")");

        // and the settings survive their own codec, both ways
        for (var data : java.util.List.of(base, zoned, off)) {
            var json = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CODEC
                    .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, data).result().orElse(null);
            var back = json == null ? null : me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CODEC
                    .parse(com.mojang.serialization.JsonOps.INSTANCE, json).result().orElse(null);
            if (back == null || !back.decay().equals(data.decay()) || !back.zones().equals(data.zones()))
                fail("decay and zones do not survive their codec: " + data.decay() + " " + data.zones() + " came back as "
                        + (back == null ? "nothing" : back.decay() + " " + back.zones()));
            else if (data == base && (json.toString().contains("\"vaults\"") || json.toString().contains("\"mix\"")))
                fail("an unset decay.vaults or zones.mix is written out: " + json);
        }
    }

    /** The level count of the vault entrance in {@code pm}, or -1 when it has none. */
    private static int levelsOfEntrance(PlatMap pm) {
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++)
                if (pm.getLot(x, z) instanceof me.daddychurchill.CityWorld.Plats.Nature.VaultLot vault && vault.isEntrance())
                    return vault.getLevels();
        return -1;
    }

    /**
     * {@code CityWorldAPI.reserveSite}: a site far from everything else checked plans as nature, reserves its blend
     * ring, is saved with the world, and generates as flat ground at the height asked — the top solid block at
     * {@code y}. Plus the find API's contract: nearest first, matching like {@code /cityfind lot}.
     */
    private void checkReservedSite(MinecraftServer server) {
        ServerLevel level = server.overworld();
        var found = me.daddychurchill.CityWorld.api.CityWorldAPI.findLots(level, BlockPos.ZERO, "road", 2000, 5);
        double last = -1;
        boolean ordered = true, matching = true;
        for (var info : found) {
            double d = Math.hypot(info.chunk().getMiddleBlockX(), info.chunk().getMiddleBlockZ());
            ordered &= d >= last;
            last = d;
            matching &= info.lotClass().toLowerCase(java.util.Locale.ROOT).contains("road");
        }
        report.put("api.findLots.road", Integer.toString(found.size()));
        if (found.size() != 5 || !ordered || !matching)
            fail("CityWorldAPI.findLots(road, 5) returned " + found.size() + " lots, ordered " + ordered + ", matching "
                    + matching);

        ChunkPos centre = new ChunkPos(3000, 3000);
        int y = 90;
        var result = me.daddychurchill.CityWorld.api.CityWorldAPI.reserveSite(level, centre, 1, y);
        report.put("api.reserveSite", result.toString());
        if (result != me.daddychurchill.CityWorld.api.SiteResult.RESERVED) {
            fail("CityWorldAPI.reserveSite at " + centre + " answered " + result);
            return;
        }
        CityWorldGenerator plan = ((CityWorldChunkGenerator) level.getChunkSource().getGenerator()).getContext(level);
        if (!plan.isStructureReserved(centre.x + 3, centre.z) || plan.isSiteCore(centre.x + 2, centre.z)
                || !plan.isSiteCore(centre.x + 1, centre.z + 1))
            fail("a reserved site's core/blend ring is not where it should be");
        if (!Files.isRegularFile(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("data").resolve("cityworld_sites.json")))
            fail("a reserved site was not saved with the world");
        // a PAVED site (6.10): its core a town square, its ring one chunk that keeps buildings out and lets roads in
        ChunkPos square = new ChunkPos(3000, 3030);
        var paved = me.daddychurchill.CityWorld.api.CityWorldAPI.reservePlaza(level, square, 1, y);
        report.put("api.reservePlaza", paved.toString());
        if (paved != me.daddychurchill.CityWorld.api.SiteResult.RESERVED)
            fail("CityWorldAPI.reservePlaza at " + square + " answered " + paved);
        else {
            if (!(plan.getPlatMap(square.x, square.z).getMapLot(square.x, square.z)
                    instanceof me.daddychurchill.CityWorld.Plats.PlazaLot))
                fail("a paved site's core is not a PlazaLot");
            if (!plan.isStructureReserved(square.x + 2, square.z) || plan.isStructureReserved(square.x + 3, square.z)
                    || plan.isReservedFromRoads(square.x + 2, square.z) || !plan.isReservedFromRoads(square.x + 1, square.z))
                fail("a paved site's one-chunk ring should keep buildings out and let roads through");
            LevelChunk sq = server.submit(() -> level.getChunk(square.x, square.z)).join();
            var top = sq.getBlockState(new BlockPos(square.getMinBlockX() + 8, y, square.getMinBlockZ() + 8));
            if (top.isAir() || top.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    || top.is(net.minecraft.world.level.block.Blocks.DIRT))
                fail("a paved site's core is not paved at its level: " + top);
            report.put("api.reservePlaza.paving", top.getBlock().toString());
        }
        int flat = 0, total = 0, cluttered = 0;
        Map<Integer, Integer> off = new TreeMap<>();
        for (int cx = centre.x - 1; cx <= centre.x + 1; cx++)
            for (int cz = centre.z - 1; cz <= centre.z + 1; cz++) {
                PlatLot lot = plan.getPlatMap(cx, cz).getMapLot(cx, cz);
                if (lot.style != PlatLot.LotStyle.NATURE)
                    fail("reserved site chunk " + cx + "," + cz + " planned as " + lot.getClass().getSimpleName());
                final int fx = cx, fz = cz;
                LevelChunk chunk = server.submit(() -> level.getChunk(fx, fz)).join();
                for (int x = 0; x < 16; x++)
                    for (int z = 0; z < 16; z++) {
                        // ChunkAccess.getHeight already answers the top block (getFirstAvailable - 1). Taking one
                        // more off here in 5.15.1 read a correct pad as one low, and the "fix" made every pad one high.
                        int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                        int surface = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                        total++;
                        off.merge(top - y, 1, Integer::sum);
                        if (top == y)
                            flat++;
                        if (surface > top + 1)
                            cluttered++;
                    }
            }
        report.put("api.site.flat", flat + "/" + total);
        report.put("api.site.offsets", off.toString());
        report.put("api.site.cluttered", Integer.toString(cluttered));
        if (flat < total * 95 / 100)
            fail("a reserved site generated only " + flat + " of " + total + " columns at its height (top - y: " + off + ")");
        if (cluttered > total / 50)
            fail("a reserved site has " + cluttered + " columns with something taller than a plant on them");
        checkLowSiteEdge(server, level, plan);
    }

    /**
     * A site one block above the natural ground must slope down across its ring, not stand on a sheer step. The ring's
     * block height is the floor of the blend, so 5.15.3 dropped a block one column out from the core all the way
     * round (ZARP, 2026-09-29): counted here as the core-edge columns whose first ring neighbour is lower.
     */
    private void checkLowSiteEdge(MinecraftServer server, ServerLevel level, CityWorldGenerator plan) {
        ChunkPos centre = null;
        int y = 0;
        for (int k = 0; k < 12 && centre == null; k++) {
            ChunkPos c = new ChunkPos(3000 + 100 * k, 3100);
            List<Integer> ground = new ArrayList<>();
            for (int cx = c.x - 3; cx <= c.x + 3; cx++)
                for (int cz = c.z - 3; cz <= c.z + 3; cz++)
                    ground.add(plan.getPlatMap(cx, cz).getMapLot(cx, cz).getCachedYs().getBlockY(8, 8));
            java.util.Collections.sort(ground);
            int median = ground.get(ground.size() / 2);
            if (median > plan.seaLevel + 2 && median + 1 < level.getMaxBuildHeight() - 1
                    && me.daddychurchill.CityWorld.api.CityWorldAPI.reserveSite(level, c, 1, median + 1)
                            == me.daddychurchill.CityWorld.api.SiteResult.RESERVED) {
                centre = c;
                y = median + 1;
            }
        }
        report.put("api.site.low", centre == null ? "no dry candidate" : centre + " at " + y);
        if (centre == null) {
            fail("no dry, reservable candidate for the low-rise site check");
            return;
        }
        int minX = (centre.x - 1) * 16, maxX = (centre.x + 1) * 16 + 15;
        int minZ = (centre.z - 1) * 16, maxZ = (centre.z + 1) * 16 + 15;
        int edges = 0, drops = 0;
        for (int i = 0; i < 48; i++) {
            int[][] pairs = { { minX + i, minZ, minX + i, minZ - 1 }, { minX + i, maxZ, minX + i, maxZ + 1 },
                    { minX, minZ + i, minX - 1, minZ + i }, { maxX, minZ + i, maxX + 1, minZ + i } };
            for (int[] p : pairs) {
                int in = topSolid(server, level, p[0], p[1]), out = topSolid(server, level, p[2], p[3]);
                if (in != y)
                    continue; // something stands on the edge column; not a reading of the ground
                edges++;
                if (out < in)
                    drops++;
            }
        }
        report.put("api.site.lowEdgeDrops", drops + "/" + edges);
        if (edges < 100 || drops > edges / 20)
            fail("a site one block above the ground drops at its core edge in " + drops + " of " + edges + " columns");
    }

    private int topSolid(MinecraftServer server, ServerLevel level, int x, int z) {
        LevelChunk chunk = server.submit(() -> level.getChunk(x >> 4, z >> 4)).join();
        return chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }

    private void checkAirshipHeadings() {
        net.minecraft.core.Direction[] sides = { net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH,
                net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.WEST };
        List<String> summary = new ArrayList<>();
        for (boolean alongX : new boolean[] { true, false })
            for (boolean bowPositive : new boolean[] { true, false }) {
                String heading = (alongX ? (bowPositive ? "bow east" : "bow west")
                        : (bowPositive ? "bow south" : "bow north"));
                Map<BlockPos, BlockState> car = me.daddychurchill.CityWorld.Plugins.StructureInAirProvider
                        .airshipCarLayout(alongX, bowPositive);
                int connections = 0, dangling = 0;
                List<String> samples = new ArrayList<>();
                for (Map.Entry<BlockPos, BlockState> cell : car.entrySet())
                    for (net.minecraft.core.Direction side : sides) {
                        var joined = switch (side) {
                            case NORTH -> net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH;
                            case SOUTH -> net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH;
                            case EAST -> net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST;
                            default -> net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;
                        };
                        BlockState state = cell.getValue();
                        if (!state.hasProperty(joined) || !state.getValue(joined))
                            continue;
                        connections++;
                        if (!car.containsKey(cell.getKey().relative(side))) {
                            dangling++;
                            if (samples.size() < 3)
                                samples.add(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath() + " at "
                                        + cell.getKey().toShortString() + " joins " + side + " to nothing");
                        }
                    }
                summary.add(heading + ": " + car.size() + " cells, " + connections + " connections, " + dangling
                        + " into air");
                if (car.size() < AIRSHIP_MIN_CAR)
                    fail("airship car, " + heading + ": only " + car.size() + " cells — the stencil did not load");
                if (dangling > 0)
                    fail("airship car, " + heading + ": " + dangling + " connections point into air, so the stencil "
                            + "is turned wrong for this heading: " + samples);
            }
        report.put("airship.headings", summary.toString());
    }

    private static boolean isConcrete(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_concrete");
    }

    /** Every non-blank line of a sign's front, joined with spaces — how a street name reads. */
    private static String signText(SignBlockEntity sign) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            var message = sign.getFrontText().getMessage(i, false);
            if (message != null && !message.getString().isBlank())
                text.append(text.length() == 0 ? "" : " ").append(message.getString().trim());
        }
        return text.toString();
    }

    /** The first non-blank line of a sign's front, for the report. */
    private static String readSign(SignBlockEntity sign) {
        for (int i = 0; i < 4; i++) {
            var message = sign.getFrontText().getMessage(i, false);
            if (message != null && !message.getString().isBlank())
                return message.getString();
        }
        return "";
    }

    /**
     * The subway, both halves. The PLAN: every station within the plan radius, and every tunnel piece
     * consistent with its neighbours — a side open on one chunk must be open on the chunk it faces, on
     * the same level (a loop chunk joins the levels, so any level answers it), or a cart would run into rock (the piece table is a pure function of two stations,
     * so a mismatch is an arithmetic slip in {@code Subway.at}). The WORLD: a station chunk and a plain
     * tunnel chunk are generated and read back — rails on the bed at the level the plan says, stairs
     * climbing the shafts, lights in the ceiling — because a hall that draws nothing looks, from the
     * plan, exactly like one that does.
     */
    /**
     * The subway set out for a train mod's track (integration/MetroLine), and each kit's layout of it: every line out of
     * every station near spawn set out, each track one unbroken run clear of the other, a hall at each end, and each
     * kit's layout sound (curves kept at both ends and inside their chunk, station blocks on track, rails between nodes,
     * a platform rail per hall and track). Arithmetic, asked whether or not the mods are installed.
     */
    private void checkMetroLayouts(CityWorldGenerator plan, int radius) {
        java.util.Map<String, me.daddychurchill.CityWorld.Support.Subway.Line> lines = new java.util.TreeMap<>();
        for (int cx = -radius; cx <= radius; cx++)
            for (int cz = -radius; cz <= radius; cz++)
                if (me.daddychurchill.CityWorld.Support.Subway.at(plan, cx, cz).station())
                    for (var l : me.daddychurchill.CityWorld.Support.Subway.linesAt(plan, cx, cz))
                        lines.putIfAbsent(l.key(), l);
        int loops = 0, cells = 0, curves = 0, halls = 0, swept = 0, jogs = 0;
        double leastApart = Double.MAX_VALUE;
        java.util.Map<Integer, Integer> radii = new java.util.TreeMap<>();
        List<String> wrong = new ArrayList<>();
        for (var l : lines.values()) {
            var line = me.daddychurchill.CityWorld.integration.MetroLine.of(plan, l);
            if (line == null) {
                wrong.add(l.key() + " not set out");
                continue;
            }
            loops += line.loop ? 1 : 0;
            if (line.swept) {
                swept++;
                radii.merge(line.radius, 1, Integer::sum);
            } else if (!line.loop && line.summary().contains("the plan's jog"))
                jogs++;
            halls += line.halls.size();
            for (var t : line.tracks)
                for (var c : t) {
                    cells++;
                    curves += c.curve() == 1 ? 1 : 0;
                }
            String c = line.check();
            if (c != null)
                wrong.add(l.key() + ": " + c);
            if (line.swept && !Double.isNaN(line.leastApart))
                leastApart = Math.min(leastApart, line.leastApart);
            for (var kit : me.daddychurchill.CityWorld.integration.TrackKits.kits())
                if (kit instanceof me.daddychurchill.CityWorld.integration.MetroKit metro) {
                    String k = metro.checkMetro(line);
                    if (k != null)
                        wrong.add(l.key() + " (" + metro.id() + "): " + k);
                }
        }
        // interchange loops set out wide (and the floor under their tracks), and where the subway's Create trains stand:
        // two lines' trains in one through hall never on the same blocks of a track, every one on its platform
        int wide = 0, tight = 0, overlaps = 0, offPlatform = 0, spans = 0;
        double floats = 0;
        java.util.Map<String, List<int[]>> standing = new java.util.HashMap<>();
        int carriages = plan.getSettings().subwayTrains == null ? 2 : plan.getSettings().subwayTrains.carriages();
        for (var l : lines.values()) {
            var line = me.daddychurchill.CityWorld.integration.MetroLine.of(plan, l);
            if (line == null)
                continue;
            if (line.loop) {
                if (line.wideLoop) {
                    wide++;
                    if (line.check() == null && !Double.isNaN(line.loopFloat))
                        floats = Math.max(floats, line.loopFloat);
                } else
                    tight++;
                continue;
            }
            for (int[] s : line.createTrainSpans(carriages)) {
                spans++;
                if (s[6] < 0 || s[6] < s[5] - s[4] + 1)
                    offPlatform++;
                String at = s[0] + "," + s[1] + "," + s[2] + "," + s[3];
                for (int[] o : standing.getOrDefault(at, List.of()))
                    if (s[4] <= o[5] && o[4] <= s[5])
                        overlaps++;
                standing.computeIfAbsent(at, k -> new ArrayList<>()).add(s);
            }
        }
        report.put("subway.metro.loops", wide + " wide loops (the floor at most " + String.format(java.util.Locale.ROOT, "%.2f",
                floats) + " under the track), " + tight + " tight");
        report.put("subway.metro.trains", spans + " Create train stops, " + overlaps + " where two lines' trains would stand "
                + "on the same blocks, " + offPlatform + " longer than their platform");
        if (overlaps > 0)
            fail(overlaps + " places where two subway lines' Create trains would stand on the same blocks of a hall");
        if (offPlatform > 0)
            fail(offPlatform + " subway Create trains longer than the platform behind their mark");
        if (spans == 0)
            fail("no subway line near spawn has a stop for a Create train");
        report.put("subway.metro", lines.size() + " lines (" + loops + " loops), " + cells + " cells on their tracks, " + curves
                + " curves, " + halls + " halls; " + (wrong.isEmpty() ? "sound" : wrong.size() + " wrong " + wrong.subList(0,
                        Math.min(4, wrong.size()))));
        report.put("subway.metro.bends", swept + " lines in long bends (radius: lines " + radii + "), " + jogs
                + " keep the plan's jog; the tracks round the bends at least "
                + (swept == 0 ? "-" : String.format(java.util.Locale.ROOT, "%.2f", leastApart)) + " apart");
        if (swept == 0)
            fail("no subway line near spawn set out in long bends for a train mod's track");
        if (lines.isEmpty())
            fail("no subway line to set out for a train mod's track near spawn");
        if (!wrong.isEmpty())
            fail("the subway set out for a train mod's track: " + wrong.subList(0, Math.min(6, wrong.size())));
    }

    private void checkSubways(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        if (plan == null || !me.daddychurchill.CityWorld.Support.Subway.planned(plan)) {
            report.put("subway.planned", "no (" + (plan == null ? "not our generator" : "off for this style") + ")");
            return;
        }
        int radius = PLAN_RADIUS;
        int stations = 0, interchanges = 0, tunnels = 0, bends = 0, platforms = 0, mismatches = 0, crossCountry = 0, ramps = 0;
        int[] firstRamp = null;
        int[] firstCross = null;
        List<String> mismatchSamples = new ArrayList<>();
        int[] firstStation = null, firstStraight = null, firstBend = null;
        for (int cx = -radius; cx <= radius; cx++)
            for (int cz = -radius; cz <= radius; cz++) {
                var piece = me.daddychurchill.CityWorld.Support.Subway.at(plan, cx, cz);
                if (!piece.any())
                    continue;
                if (piece.station()) {
                    stations++;
                    if (piece.nsMask() != 0)
                        interchanges++;
                    if (firstStation == null)
                        firstStation = new int[] { cx, cz };
                } else {
                    // a piece in a platmap with no station of its own is a long link crossing open country
                    if (me.daddychurchill.CityWorld.Support.Subway.stationNear(plan, cx, cz) == null) {
                        crossCountry++;
                        if (firstCross == null)
                            firstCross = new int[] { cx, cz };
                    }
                    if (piece.ewPlatform() || piece.nsPlatform())
                        platforms++;
                    for (int m : new int[] { piece.ewMask(), piece.nsMask() })
                        if (m != 0) {
                            tunnels++;
                            if (Integer.bitCount(m) == 2 && m != 3 && m != 12)
                                bends++;
                        }
                    if (piece.ramp() != null) {
                        ramps++;
                        if (firstRamp == null)
                            firstRamp = new int[] { cx, cz };
                    }
                    if (firstStraight == null && piece.ewMask() == 12 && !piece.ewPlatform() && piece.nsMask() == 0)
                        firstStraight = new int[] { cx, cz };
                    int em = piece.ewMask();
                    if (firstBend == null && piece.ramp() == null && piece.nsMask() == 0 && !piece.ewPlatform()
                            && Integer.bitCount(em) == 2 && em != 3 && em != 12)
                        firstBend = new int[] { cx, cz, em };
                }
                // every open side must be answered by the chunk it faces, on the same level (or by a ramp,
                // which joins the levels; level 2 is the ramp's own sides, answered by anything)
                for (int lvl = 0; lvl < 3; lvl++) {
                    int mask = lvl == 0 ? piece.ewMask() : lvl == 1 ? piece.nsMask() : piece.rampMask();
                    if (piece.station() && lvl == 0 && mask == 0)
                        continue;
                    for (int[] d : new int[][] { { 1, 0, -1, 0 }, { 2, 0, 1, 0 }, { 4, 1, 0, 0 }, { 8, -1, 0, 0 } }) {
                        if ((mask & d[0]) == 0)
                            continue;
                        var other = me.daddychurchill.CityWorld.Support.Subway.at(plan, cx + d[1], cz + d[2]);
                        int otherMask = (lvl == 0 ? other.ewMask() : lvl == 1 ? other.nsMask()
                                : other.ewMask() | other.nsMask()) | other.rampMask();
                        int opposite = d[0] == 1 ? 2 : d[0] == 2 ? 1 : d[0] == 4 ? 8 : 4;
                        if ((otherMask & opposite) == 0) {
                            mismatches++;
                            if (mismatchSamples.size() < 6)
                                mismatchSamples.add(cx + "," + cz + " level " + lvl + " mask " + mask + " -> "
                                        + (cx + d[1]) + "," + (cz + d[2]) + " mask " + otherMask);
                        }
                    }
                }
            }
        report.put("subway.stations", Integer.toString(stations));
        report.put("subway.interchanges", Integer.toString(interchanges));
        report.put("subway.tunnelPieces", tunnels + " (" + bends + " bends, " + platforms + " platform chunks)");
        report.put("subway.rampPieces", ramps + (firstRamp == null ? "" : " (first at " + firstRamp[0] + "," + firstRamp[1] + ")"));
        // the network as a picture: one character per chunk (S station, R loop, # east-west, | north-south, + both)
        try {
            StringBuilder map = new StringBuilder();
            for (int cz = -radius; cz <= radius; cz++) {
                for (int cx = -radius; cx <= radius; cx++) {
                    var pc = me.daddychurchill.CityWorld.Support.Subway.at(plan, cx, cz);
                    map.append(pc.station() ? 'S' : pc.ramp() != null ? 'R' : pc.ewMask() != 0 && pc.nsMask() != 0 ? '+'
                            : pc.ewMask() != 0 ? '#' : pc.nsMask() != 0 ? '|' : '.');
                }
                map.append('\n');
            }
            Files.writeString(server.getServerDirectory().toPath().resolve("cityworld-subway-map.txt"), map.toString(),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            report.put("subway.map", "not written: " + e);
        }
        report.put("subway.crossCountryPieces", crossCountry + (firstCross == null ? "" : " (first at " + firstCross[0] + "," + firstCross[1] + ")"));
        report.put("subway.mismatches", mismatches + (mismatchSamples.isEmpty() ? "" : " " + mismatchSamples));
        if (stations == 0)
            fail("no subway station planned within " + radius + " chunks of spawn");
        if (mismatches > 0)
            fail(mismatches + " subway tunnel sides open onto rock: " + mismatchSamples);
        checkMetroLayouts(plan, radius);

        int ewRail = me.daddychurchill.CityWorld.Support.Subway.ewFloor(plan) + 1;
        if (firstRamp != null) { // a loop chunk: its two tracks, sloped or level, somewhere between the levels
            int[] c = firstRamp;
            var counts = countBlocks(server, level, c[0], c[1], me.daddychurchill.CityWorld.Support.Subway.nsFloor(plan),
                    ewRail + 1);
            report.put("subway.ramp.chunk", c[0] + "," + c[1] + " " + counts);
            if (counts.getOrDefault("rails", 0) < 16)
                fail("subway loop chunk at " + c[0] + "," + c[1] + " has " + counts.getOrDefault("rails", 0)
                        + " rails (want two curved tracks)");
        }
        if (firstStation != null) {
            int[] c = firstStation;
            var counts = countBlocks(server, level, c[0], c[1], ewRail - 3, plan.streetLevel + 2);
            report.put("subway.station.chunk", c[0] + "," + c[1] + " " + counts);
            if (counts.getOrDefault("rails", 0) < 8)
                fail("subway station at " + c[0] + "," + c[1] + " has " + counts.getOrDefault("rails", 0)
                        + " rails on its bed (want a track pair)");
            if (counts.getOrDefault("stairs", 0) < 24)
                fail("subway station at " + c[0] + "," + c[1] + " has " + counts.getOrDefault("stairs", 0)
                        + " stair blocks (two switchbacks of three four-step pairs want 48)");
            if (counts.getOrDefault("lights", 0) == 0)
                fail("subway station at " + c[0] + "," + c[1] + " is unlit");
            checkElectricStation(server, level, plan, c[0], c[1], ewRail);
        }
        if (firstStraight != null) {
            int[] c = firstStraight;
            var counts = countBlocks(server, level, c[0], c[1], ewRail - 1, ewRail + 6);
            report.put("subway.tunnel.chunk", c[0] + "," + c[1] + " " + counts);
            int want = plan.isApocalypseStyle() ? 16 : 30;
            if (counts.getOrDefault("rails", 0) < want)
                fail("subway tunnel at " + c[0] + "," + c[1] + " has " + counts.getOrDefault("rails", 0)
                        + " rails (a straight wants 32" + (plan.isApocalypseStyle() ? ", less a ruin's gaps" : "") + ")");
        } else if (stations > 1)
            report.put("subway.tunnel.chunk", "no plain east-west straight found");
        if (firstBend != null)
            checkSubwayBend(server, level, firstBend, ewRail, plan.isApocalypseStyle());
        else
            report.put("subway.bend", "no plain east-west bend found");
    }

    /**
     * A bend's two tracks are curves of many short rails (so a rail-smoothing mod such as Slash Rails can round
     * them): every rail must lead, at both its ends, to another rail or out of the chunk, and stand in a tunnel
     * clear at cart height. The old bend was one corner rail per track, and a curve that breaks anywhere strands a
     * cart, which no block count would see.
     */
    private void checkSubwayBend(MinecraftServer server, ServerLevel level, int[] bend, int railY, boolean ruin) {
        int cx = bend[0], cz = bend[1];
        // smoothing must never load a chunk: the mod's clearance check reads one block round every rail, and a run
        // that stops at the edge of what is loaded read into the next chunk, which the server thread then loaded
        // (in a new world, generated) on the spot: ten-second pauses (the owner's 1.21.1 world, 2026-11-17). So any
        // chunk that comes in at full while the smoothing is on the stack is one it waited for (the forced tickets'
        // own loads come through the chunk map's queue, never from inside it). Watched from before the bend chunk is
        // made: the tick smooths a new bend a second after it arrives. Proved on the old smoothing.
        java.util.concurrent.atomic.AtomicInteger stray = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicBoolean watching = new java.util.concurrent.atomic.AtomicBoolean(true);
        java.util.function.Consumer<net.minecraftforge.event.level.ChunkEvent.Load> watch = e -> {
            if (watching.get() && e.getLevel() == level && e.getChunk() instanceof LevelChunk
                    && StackWalker.getInstance().walk(f -> f.anyMatch(x -> x.getClassName().endsWith(".RailSmoothing"))))
                stray.incrementAndGet();
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(watch);
        try {
            checkSubwayBend(server, level, cx, cz, bend[2], railY, ruin, stray);
        } finally {
            watching.set(false);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(watch);
        }
    }

    private void checkSubwayBend(MinecraftServer server, ServerLevel level, int cx, int cz, int mask, int railY,
            boolean ruin, java.util.concurrent.atomic.AtomicInteger stray) {
        LevelChunk chunk = server.submit(() -> level.getChunk(cx, cz)).join();
        int rails = 0, broken = 0, blocked = 0;
        List<String> samples = new ArrayList<>();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                BlockPos at = new BlockPos(cx * 16 + x, railY, cz * 16 + z);
                BlockState state = chunk.getBlockState(at);
                if (!(state.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock rail))
                    continue;
                rails++;
                var shape = state.getValue(rail.getShapeProperty());
                if (!chunk.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
                    blocked++;
                    if (samples.size() < 4)
                        samples.add("blocked " + x + "," + z);
                }
                for (Direction d : railEnds(shape)) {
                    int nx = x + d.getStepX(), nz = z + d.getStepZ();
                    if (nx < 0 || nx > 15 || nz < 0 || nz > 15)
                        continue; // leaves through a side
                    if (!chunk.getBlockState(at.relative(d)).is(net.minecraft.tags.BlockTags.RAILS)) {
                        broken++;
                        if (samples.size() < 4)
                            samples.add(shape + " at " + x + "," + z + " ends " + d);
                    }
                }
            }
        report.put("subway.bend", cx + "," + cz + " mask " + mask + ": " + rails + " rails, " + broken
                + " broken ends, " + blocked + " blocked" + (samples.isEmpty() ? "" : " " + samples));
        if (ruin)
            return; // a ruin's track has gaps by design
        if (rails < 20)
            fail("subway bend at " + cx + "," + cz + " has " + rails + " rails (want two curves of many)");
        if (broken > 0 || blocked > 0)
            fail("subway bend at " + cx + "," + cz + ": " + broken + " rail ends lead nowhere, " + blocked
                    + " rails have no headroom " + samples);
        checkBendSmoothed(server, level, chunk, cx, cz, railY, stray);
    }

    /**
     * With Slash Rails installed, the bend's rails must belong to one of its smoothed runs (Support/RailSmoothing asks
     * the mod when a bend chunk is first generated). Read from the mod's own registry, by reflection.
     */
    private void checkBendSmoothed(MinecraftServer server, ServerLevel level, LevelChunk chunk, int cx, int cz, int railY,
            java.util.concurrent.atomic.AtomicInteger stray) {
        if (!me.daddychurchill.CityWorld.Support.RailSmoothing.available()) {
            report.put("subway.bend.smoothed", "no Slash Rails");
            return;
        }
        if (me.daddychurchill.CityWorld.Support.RailSmoothing.heldBack()) {
            report.put("subway.bend.smoothed", "not smoothed: Choo Choo installed");
            return;
        }
        // the track either side of the bend, as a player walking the line brings it in (a bend smoothed alone is a run
        // too short for the mod, and is tried again as each neighbour arrives); then, since this server may have
        // stopped ticking (nobody on it), what is queued is smoothed here
        // held by forced tickets, as a player holds them (a chunk read with no ticket is gone again before the
        // smoothing runs, and the mod smooths only loaded track)
        int[][] around = { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        server.submit(() -> {
            for (int[] d : around)
                level.getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos(cx + d[0], cz + d[1]), true);
        }).join();
        try {
            // up to three minutes: a slow line (1.21.1 with Cobblemon) took longer than 30 s for these five
            boolean in = false;
            for (int i = 0; i < 1800 && !in; i++) {
                in = server.submit(() -> {
                    for (int[] d : around)
                        if (level.getChunkSource().getChunkNow(cx + d[0], cz + d[1]) == null)
                            return false;
                    return true;
                }).join();
                if (!in)
                    Thread.sleep(100);
            }
            if (!in) {
                fail("subway bend at " + cx + "," + cz + ": its four neighbours never loaded (3 min), smoothing not checked");
                return;
            }
            Thread.sleep(2000); // the tick's own smoothing (due a second after a chunk arrives)
            server.submit(() -> me.daddychurchill.CityWorld.Support.RailSmoothing.drainNow(server)).join();
            report.put("subway.bend.loads", stray.get() + " chunk(s) loaded from inside the smoothing");
            if (stray.get() > 0)
                fail("subway bend smoothing loaded " + stray.get() + " chunk(s) on the server thread (it may read only loaded ones)");
            readSmoothed(level, chunk, cx, cz, railY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            server.submit(() -> {
                for (int[] d : around)
                    level.getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos(cx + d[0], cz + d[1]), false);
            }).join();
        }
    }

    private void readSmoothed(ServerLevel level, LevelChunk chunk, int cx, int cz, int railY) {
        int rails = 0, smoothed = 0;
        try {
            Class<?> reg = Class.forName("com.slashrails.run.SmoothRunRegistry");
            Object registry = reg.getMethod("get", ServerLevel.class).invoke(null, level);
            var contains = reg.getMethod("contains", BlockPos.class);
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) {
                    BlockPos at = new BlockPos(cx * 16 + x, railY, cz * 16 + z);
                    if (!(chunk.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock))
                        continue;
                    rails++;
                    if ((Boolean) contains.invoke(registry, at))
                        smoothed++;
                }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail("subway bend smoothing: could not read Slash Rails' runs: " + e);
            return;
        }
        report.put("subway.bend.smoothed", smoothed + " of " + rails + " rails in smoothed runs");
        if (smoothed < rails)
            fail("subway bend at " + cx + "," + cz + ": " + (rails - smoothed) + " of " + rails
                    + " rails not smoothed with Slash Rails installed");
    }

    /**
     * With Railcraft Reborn (an electric line): the station hall's track is electric, a battery stands at the foot of
     * the middle pillars against each track, the city's supply finds and charges it (Support/Substations), and the
     * track beside it then has charge on its network — read from Railcraft's own charge API, by reflection. The
     * battery is fed here directly, since this server may not be ticking.
     */
    private void checkElectricStation(MinecraftServer server, ServerLevel level, CityWorldGenerator plan, int cx, int cz,
            int railY) {
        if (!me.daddychurchill.CityWorld.Support.Railway.electricLine(plan)) {
            report.put("subway.electric", plan.isApocalypseStyle() ? "a ruin: not electric" : "no electric track (no Railcraft)");
            return;
        }
        var pos = new net.minecraft.world.level.ChunkPos(cx, cz);
        server.submit(() -> level.getChunkSource().updateChunkForced(pos, true)).join();
        try {
            for (int i = 0; i < 300 && server.submit(() -> level.getChunkSource().getChunkNow(cx, cz) == null).join(); i++)
                Thread.sleep(100);
            String result = server.submit(() -> {
                BlockPos rail = new BlockPos(cx * 16 + 7, railY, cz * 16 + 6);
                BlockPos[] batteries = { rail.south(), rail.south(2) };
                if (!level.getBlockState(rail).is(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_RAIL_ELECTRIC))
                    return "FAIL the hall's track at " + rail.toShortString() + " is " + level.getBlockState(rail);
                StringBuilder out = new StringBuilder();
                for (BlockPos b : batteries) {
                    if (!level.getBlockState(b).is(me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_RAIL_BATTERY))
                        return "FAIL no battery at " + b.toShortString() + ": " + level.getBlockState(b);
                    if (!me.daddychurchill.CityWorld.Support.Substations.known(level).contains(b))
                        return "FAIL the battery at " + b.toShortString() + " is not known to the supply";
                    int before = me.daddychurchill.CityWorld.Support.Substations.stored(level, b);
                    int took = me.daddychurchill.CityWorld.Support.Substations.feed(level, b, 4000);
                    int after = me.daddychurchill.CityWorld.Support.Substations.stored(level, b);
                    out.append(b.toShortString()).append(" ").append(before).append("+").append(took).append("=").append(after).append("; ");
                    if (took <= 0 || after <= before)
                        return "FAIL the battery at " + b.toShortString() + " took no charge: " + out;
                }
                return out.toString();
            }).join();
            // the track's network counts a battery's charge as available from its next tick on, so ask again for up to
            // two seconds (the run's server.properties must not pause an empty server: pause-when-empty-seconds -1)
            if (!result.startsWith("FAIL")) {
                BlockPos rail = new BlockPos(cx * 16 + 7, railY, cz * 16 + 6);
                String live = "?";
                for (int i = 0; i < 40 && !live.equals("true"); i++) {
                    Thread.sleep(50);
                    live = server.submit(() -> {
                        try {
                            Class<?> charge = Class.forName("mods.railcraft.api.charge.Charge");
                            Object network = charge.getMethod("network", ServerLevel.class).invoke(charge.getField("distribution").get(null), level);
                            Object access = network.getClass().getMethod("access", BlockPos.class).invoke(network, rail);
                            return "" + access.getClass().getMethod("hasCapacity", int.class).invoke(access, 1);
                        } catch (ReflectiveOperationException | RuntimeException e) {
                            return "unreadable: " + e;
                        }
                    }).join();
                }
                result += "track live " + live;
                if (!live.equals("true"))
                    result = "FAIL the track beside the batteries has no charge: " + result;
            }
            report.put("subway.electric", cx + "," + cz + " " + result);
            if (result.startsWith("FAIL"))
                fail("subway electric station at " + cx + "," + cz + ": " + result.substring(5));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            server.submit(() -> level.getChunkSource().updateChunkForced(pos, false)).join();
        }
    }

    private static Direction[] railEnds(net.minecraft.world.level.block.state.properties.RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Direction[] { Direction.NORTH, Direction.SOUTH };
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Direction[] { Direction.EAST, Direction.WEST };
            case NORTH_EAST -> new Direction[] { Direction.NORTH, Direction.EAST };
            case NORTH_WEST -> new Direction[] { Direction.NORTH, Direction.WEST };
            case SOUTH_EAST -> new Direction[] { Direction.SOUTH, Direction.EAST };
            case SOUTH_WEST -> new Direction[] { Direction.SOUTH, Direction.WEST };
        };
    }

    /**
     * The malls, plan and world. PLAN: how many malls and car parks the sweep holds (rare by design: one
     * site per 4x4 platmaps, only at the edge of town). WORLD: every chunk of the first mall generated and
     * read back — signs (the shop names), glass (fronts, rails, the skylight), water (the fountain), and
     * every container: how many took a table at all, and how many took a mall shop's own table
     * ({@code cityworld:chests/mall_*}), which is the per-position loot path proving itself.
     */
    private void checkMalls(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        if (plan == null || !plan.isModernStyle() || !plan.getSettings().includeMalls) {
            report.put("mall.planned", "no (not a modern-family world, or malls off)");
            return;
        }
        java.util.Map<me.daddychurchill.CityWorld.Plats.Urban.Mall, List<int[]>> malls = new java.util.LinkedHashMap<>();
        int parking = 0;
        java.util.TreeMap<Integer, Integer> multiStorey = new java.util.TreeMap<>();
        java.util.Set<Long> multiStoreyKeys = new java.util.HashSet<>(); // one key per car park, however many chunks
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx++)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz++) {
                PlatLot lot = lotAt(plan, cx, cz);
                if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MallLot m)
                    malls.computeIfAbsent(m.getMall(), k -> new ArrayList<>()).add(new int[] { cx, cz });
                else if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ParkingLot)
                    parking++;
                else if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot m) {
                    multiStorey.merge(m.getLevels(), 1, Integer::sum);
                    multiStoreyKeys.add(m.getConnectedKey());
                }
            }
        // every car park fronts a road (the owner's two a chunk in from the street, 2026-11-11): a surface
        // one through any chunk of its flood-filled patch, a multi-storey one through any chunk of its key
        java.util.Set<Long> keyedAtRoad = new java.util.HashSet<>();
        java.util.Set<Long> surfaceAtRoad = new java.util.HashSet<>(); // packed chunk positions
        List<int[]> surface = new ArrayList<>();
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx++)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz++) {
                PlatLot lot = lotAt(plan, cx, cz);
                if (!(lot instanceof me.daddychurchill.CityWorld.Plats.Urban.ParkingLot
                        || lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot))
                    continue;
                boolean road = false;
                for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    PlatLot n = lotAt(plan, cx + d[0], cz + d[1]);
                    road |= n != null && (n.style == PlatLot.LotStyle.ROAD || n.style == PlatLot.LotStyle.ROUNDABOUT);
                }
                if (lot instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot m) {
                    if (road)
                        keyedAtRoad.add(m.getConnectedKey());
                } else {
                    surface.add(new int[] { cx, cz });
                    if (road)
                        surfaceAtRoad.add(((long) cx << 32) ^ (cz & 0xffffffffL));
                }
            }
        // a surface chunk with no road reaches one through adjacent surface chunks
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int[] c : surface) {
                long key = ((long) c[0] << 32) ^ (c[1] & 0xffffffffL);
                if (surfaceAtRoad.contains(key))
                    continue;
                for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                    if (surfaceAtRoad.contains(((long) (c[0] + d[0]) << 32) ^ ((c[1] + d[1]) & 0xffffffffL))) {
                        surfaceAtRoad.add(key);
                        grew = true;
                        break;
                    }
            }
        }
        List<String> offRoad = new ArrayList<>();
        for (int[] c : surface)
            if (!surfaceAtRoad.contains(((long) c[0] << 32) ^ (c[1] & 0xffffffffL)))
                offRoad.add("surface " + c[0] + "," + c[1]);
        for (int cx = -PLAN_RADIUS; cx <= PLAN_RADIUS; cx++)
            for (int cz = -PLAN_RADIUS; cz <= PLAN_RADIUS; cz++)
                if (lotAt(plan, cx, cz) instanceof me.daddychurchill.CityWorld.Plats.Urban.MultiStoreyCarParkLot m
                        && !keyedAtRoad.contains(m.getConnectedKey()))
                    offRoad.add("multi-storey " + cx + "," + cz);
        report.put("carpark.offRoad", Integer.toString(offRoad.size()));
        if (!offRoad.isEmpty())
            fail("car parks with no road on any side: " + offRoad.subList(0, Math.min(8, offRoad.size())));
        report.put("carpark.multistorey", multiStorey.toString());
        report.put("carpark.multistorey.count", multiStoreyKeys.size() + " car parks, " + parking + " surface chunks");
        if (multiStorey.isEmpty())
            fail("car parks: no multi-storey car park planned within " + PLAN_RADIUS + " chunks (roads.carParks)");
        report.put("mall.count", Integer.toString(malls.size()));
        report.put("mall.sites", me.daddychurchill.CityWorld.Plats.Urban.Mall.sites());
        report.put("mall.parkingLots", Integer.toString(parking));
        if (malls.isEmpty()) {
            fail("no mall planned within " + PLAN_RADIUS + " chunks of spawn on a modern-family world");
            return;
        }
        var first = malls.entrySet().iterator().next();
        var mall = first.getKey();
        int signs = 0, glass = 0, water = 0, containers = 0, tabled = 0, mallTabled = 0, lanterns = 0, frames = 0, paintings = 0, fish = 0, shelves = 0, unloaded = 0;
        java.util.Set<String> names = new java.util.TreeSet<>();
        for (int[] c : first.getValue()) {
            LevelChunk chunk = server.submit(() -> level.getChunk(c[0], c[1])).join();
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++)
                    for (int y = plan.streetLevel; y <= plan.streetLevel + mall.floors() * 6 + 2; y++) {
                        BlockState state = chunk.getBlockState(new BlockPos(c[0] * 16 + x, y, c[1] * 16 + z));
                        if (state.is(net.minecraft.tags.BlockTags.IMPERMEABLE) || state.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock)
                            glass++;
                        else if (state.is(net.minecraft.world.level.block.Blocks.WATER))
                            water++;
                        else if (String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock())).endsWith("_shelf"))
                            shelves++;
                        else if (state.is(net.minecraft.world.level.block.Blocks.LANTERN)
                                && state.getValue(net.minecraft.world.level.block.LanternBlock.HANGING))
                            lanterns++;
                    }
            for (BlockEntity entity : chunk.getBlockEntities().values()) {
                if (entity instanceof SignBlockEntity sign) {
                    signs++;
                    String line = sign.getFrontText().getMessage(1, false).getString();
                    if (!line.isBlank() && names.size() < 12)
                        names.add(line);
                } else if (entity instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) {
                    containers++;
                    // 1.20.1 has no getter for the table; the saved tag names it
                    var tag = entity.saveWithoutMetadata();
                    if (tag.contains("LootTable")) {
                        tabled++;
                        if (tag.getString("LootTable").contains("chests/mall_"))
                            mallTabled++;
                    }
                }
            }
            // Entities load separately from blocks, and on older versions only while the chunk is held: force it,
            // wait for its entities, count them, let it go. Without this the readback counted 0 frames for a mall
            // whose saved world held 643 (1.20.1, 2026-09-28), and a plain wait let the chunk unload instead.
            final int fx = c[0], fz = c[1];
            server.submit(() -> level.setChunkForced(fx, fz, true)).join();
            final long key = net.minecraft.world.level.ChunkPos.asLong(fx, fz);
            for (int w = 0; w < 50 && !server.submit(() -> level.areEntitiesLoaded(key)).join(); w++)
                try {
                    Thread.sleep(100);
                } catch (InterruptedException ignored) {
                }
            if (!server.submit(() -> level.areEntitiesLoaded(key)).join())
                unloaded++;
            var box = new net.minecraft.world.phys.AABB(c[0] * 16, plan.streetLevel, c[1] * 16, c[0] * 16 + 16,
                    plan.streetLevel + mall.floors() * 6 + 4, c[1] * 16 + 16);
            frames += server.submit(() -> level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, box).size()).join();
            paintings += server.submit(() -> level.getEntitiesOfClass(net.minecraft.world.entity.decoration.Painting.class, box).size()).join();
            fish += server.submit(() -> level.getEntities(net.minecraft.world.entity.EntityType.TROPICAL_FISH, box, e -> true).size()).join();
            server.submit(() -> level.setChunkForced(fx, fz, false)).join();
        }
        report.put("mall.first", mall.name() + " (" + mall.shape() + ", " + first.getValue().size() + " chunks, " + mall.floors() + " floors, "
                + mall.unitCount() + " units)");
        report.put("mall.first.readback", "signs=" + signs + " glass=" + glass + " water=" + water + " containers=" + containers
                + " tabled=" + tabled + " mallTabled=" + mallTabled + " hungLanterns=" + lanterns + " frames=" + frames
                + " paintings=" + paintings + " fish=" + fish + " shelves=" + shelves
                + (unloaded > 0 ? " (entities not loaded in " + unloaded + " chunks)" : ""));
        report.put("mall.first.signs", names.toString());
        if (signs < 10)
            fail("the mall " + mall.name() + " has " + signs + " signs (every shop front carries its name)");
        if (water == 0)
            fail("the mall " + mall.name() + " has no fountain water");
        if (lanterns == 0)
            fail("the mall " + mall.name() + " has no lanterns hung under its lower ceilings -- the lighting pass is not running");
        if (frames == 0 && unloaded == 0)
            fail("the mall " + mall.name() + " has no item frames on its shop walls -- the wall pass is not running");
        if (containers == 0 || mallTabled == 0)
            fail("the mall " + mall.name() + ": " + containers + " containers, " + mallTabled
                    + " with a mall shop's table -- the per-position loot path is not reaching them");
    }

    /** Rails, stairs, lights and air in one chunk between two heights — the subway's tell-tales. */
    private static Map<String, Integer> countBlocks(MinecraftServer server, ServerLevel level, int cx, int cz, int lo, int hi) {
        LevelChunk chunk = server.submit(() -> level.getChunk(cx, cz)).join();
        Map<String, Integer> counts = new TreeMap<>();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int y = lo; y <= hi; y++) {
                    BlockState state = chunk.getBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z));
                    if (state.is(net.minecraft.tags.BlockTags.RAILS))
                        counts.merge("rails", 1, Integer::sum);
                    else if (state.is(net.minecraft.tags.BlockTags.STAIRS))
                        counts.merge("stairs", 1, Integer::sum);
                    else if (state.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN))
                        counts.merge("lights", 1, Integer::sum);
                    else if (state.isAir())
                        counts.merge("air", 1, Integer::sum);
                }
        return counts;
    }

    /** The lot the generator itself would use for this chunk, or null if it cannot be resolved. */
    /**
     * Loads a whole district at once — every chunk holding a FULL ticket BEFORE it generates, which is what the
     * spawn area, a teleport and a login into new land do — and requires generation to finish.
     *
     * <p>Every other check here asks for chunks one after another, and a chunk asked for that way has almost always
     * decorated already, as the neighbour ring of the chunk before it. While it is only a neighbour,
     * {@code Level.hasChunkAt} answers false for it, so decoration code that reaches for the REAL level from a
     * worker (instead of the region it was handed) returns early and looks fine. Under a FULL ticket the same call
     * goes on to {@code getChunk}, joins the server thread, and the server thread is waiting for that chunk: the
     * world stops at "Preparing spawn area". 5.16.0 shipped exactly that in the museum podiums
     * ({@code ItemFrame.setRotation}); six self-tests, every probe and a week of flying about never saw it.
     *
     * <p>The district is the first one in a far window that holds a museum (the lot that proved the point), else
     * the window's first district.
     */
    private void checkDirectLoad(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CityWorldGenerator plan = level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator g
                ? g.getContext(level) : null;
        if (plan == null)
            return;
        final int window = 1200; // chunks from the origin: nothing else in this harness generates out here
        int originX = window, originZ = window;
        boolean museum = false;
        search: for (int px = 0; px < 12; px++)
            for (int pz = 0; pz < 12; pz++) {
                int ox = window + px * PlatMap.Width, oz = window + pz * PlatMap.Width;
                for (int dx = 0; dx < PlatMap.Width; dx++)
                    for (int dz = 0; dz < PlatMap.Width; dz++)
                        if (lotAt(plan, ox + dx, oz + dz) instanceof me.daddychurchill.CityWorld.Plats.Urban.MuseumBuildingLot) {
                            originX = ox;
                            originZ = oz;
                            museum = true;
                            break search;
                        }
            }
        final int ox = originX, oz = originZ, total = PlatMap.Width * PlatMap.Width;
        long started = System.currentTimeMillis();
        // Tickets only, through the chunk source: ServerLevel.setChunkForced also LOADS each chunk on the spot, on
        // the server thread — one at a time, and with the fault present its first call never returns, so this
        // harness hung with it instead of reporting (the first version of this check did exactly that).
        server.submit(() -> {
            for (int dx = 0; dx < PlatMap.Width; dx++)
                for (int dz = 0; dz < PlatMap.Width; dz++)
                    level.getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos(ox + dx, oz + dz), true);
        }).join();
        int done = 0;
        boolean answered = true;
        while (System.currentTimeMillis() - started < 240_000L) {
            try {
                // on the server thread (getChunkNow answers null elsewhere), and with a timeout: a deadlocked
                // server thread never answers
                done = server.submit(() -> {
                    int full = 0;
                    for (int dx = 0; dx < PlatMap.Width; dx++)
                        for (int dz = 0; dz < PlatMap.Width; dz++)
                            if (level.getChunkSource().getChunkNow(ox + dx, oz + dz) != null)
                                full++;
                    return full;
                }).get(10, java.util.concurrent.TimeUnit.SECONDS);
                answered = true;
            } catch (Exception e) {
                answered = false;
            }
            if (done == total)
                break;
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                break;
            }
        }
        long took = System.currentTimeMillis() - started;
        report.put("directload", (museum ? "museum district" : "district (no museum in the window)") + " at chunk " + ox
                + "," + oz + ": " + done + "/" + total + " chunks in " + took + " ms");
        if (done == total) {
            server.submit(() -> {
                for (int dx = 0; dx < PlatMap.Width; dx++)
                    for (int dz = 0; dz < PlatMap.Width; dz++)
                        level.getChunkSource().updateChunkForced(new net.minecraft.world.level.ChunkPos(ox + dx, oz + dz), false);
            }).join();
            return;
        }
        // Name what it is stuck in: the CityWorld frames of any thread that is inside CityWorld right now.
        StringBuilder stuck = new StringBuilder();
        for (Map.Entry<Thread, StackTraceElement[]> thread : Thread.getAllStackTraces().entrySet()) {
            if (thread.getKey() == Thread.currentThread())
                continue;
            int shown = 0;
            for (StackTraceElement frame : thread.getValue())
                if (frame.getClassName().startsWith("me.daddychurchill.CityWorld") && shown++ < 3)
                    stuck.append(shown == 1 ? " [" + thread.getKey().getName() + "] " : " <- ")
                            .append(frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1))
                            .append('.').append(frame.getMethodName()).append(':').append(frame.getLineNumber());
        }
        fail("a district loaded all at once never finished generating (" + done + "/" + total + " chunks after "
                + took + " ms" + (answered ? "" : ", and the server thread stopped answering")
                + ") — decoration code is reaching for the real level from a worker:" + stuck);
    }

    private static PlatLot lotAt(CityWorldGenerator gen, int chunkX, int chunkZ) {
        try {
            return gen.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
    }

    private static boolean hasText(SignBlockEntity sign, boolean front) {
        var text = front ? sign.getFrontText() : sign.getText(false);
        for (int i = 0; i < 4; i++) {
            var message = text.getMessage(i, false);
            if (message != null && !message.getString().isBlank())
                return true;
        }
        return false;
    }

    // ---- reporting ------------------------------------------------------------------------------

    /**
     * The build stamp, and — more importantly — the seven ways it can fail to parse.
     *
     * <p>This lives in CI rather than in a throwaway harness because the degrade is the part that
     * matters and the part nobody exercises: a fallback that has never been run is a hope. Two of
     * these cases are subtle enough that all five of Sable's mods got them right by luck.
     *
     * <p>{@code BuildInfo.parse} takes a stream precisely so this can be driven directly instead of
     * through classpath games (thanks to Chronicler for that shape).
     */
    private void checkBuildStamp() {
        BuildInfo.Stamp stamp = BuildInfo.stamp();
        report.put("build.commit", stamp.commit());
        report.put("build.branch", stamp.branch());
        report.put("build.version", stamp.version());
        // In a dev run the stamp is generated too, so "unknown" here means the generation broke.
        if ("unknown".equals(stamp.commit()))
            fail("build stamp missing: /cityworld/build.properties did not generate or did not load");

        String good = "commit=abcd1234\nbranch=master\ntime=2026-01-01T00:00:00Z\nversion=1.2.3+mc1.21.11\n";
        expectStamp("good", stream(good), "abcd1234");
        expectStamp("null stream", null, "unknown");
        expectStamp("empty", stream(""), "unknown");
        expectStamp("binary junk", new java.io.ByteArrayInputStream(
                new byte[] { 0, (byte) 0xFF, (byte) 0xFE, 13, 10, 0, 7 }), "unknown");
        expectStamp("stream throws mid-read", new java.io.InputStream() {
            private int n;

            @Override
            public int read() throws java.io.IOException {
                if (n++ < 8)
                    return 'c';
                throw new java.io.IOException("stream failed part-way");
            }
        }, "unknown");
        // BOTH orderings, and they are not equivalent: valid-lines-then-bad-escape is the one that
        // catches an implementation reading fields after swallowing the throw, because load() has
        // already populated the earlier keys by then. Bad-escape-first leaves nothing behind and so
        // passes even against that mistake — measured, not assumed.
        expectStamp("valid lines then bad escape",
                stream("commit=deadbeef\nbranch=master\nversion=9.9.9\ntime=\\uZZZZ\n"), "unknown");
        expectStamp("bad escape then valid lines",
                stream("time=\\uZZZZ\ncommit=deadbeef\nbranch=master\nversion=9.9.9\n"), "unknown");
    }

    private static java.io.InputStream stream(String text) {
        return new java.io.ByteArrayInputStream(text.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    private void expectStamp(String name, java.io.InputStream in, String wantCommit) {
        String got = BuildInfo.parse(in).commit();
        if (!wantCommit.equals(got))
            fail("build stamp parse (" + name + "): expected commit " + wantCommit + ", got " + got);
    }

    /**
     * 8.0: station kinds (worldgen/StationKinds, StationDrawing). The built-in kinds are read; every kind is laid out
     * on a line of one track and of two, on every heading and either side, with nothing in a train's way, a door to
     * a station building's forecourt, and the same blocks when it is laid out again; and every station of the
     * railway check's lines is dealt a kind, the same one twice.
     */
    private void checkStations() {
        int failedBefore = failures.size();
        var ids = me.daddychurchill.CityWorld.worldgen.StationKinds.ids();
        if (ids.size() < 5) {
            fail("stations: " + ids.size() + " station kinds were read, of the built-in seven (data/cityworld/cityworld/station)");
            return;
        }
        int laid = 0, buildings = 0, fronts = 0, platformBoards = 0;
        long blocks = 0;
        for (String id : ids) {
            var kind = me.daddychurchill.CityWorld.worldgen.StationKinds.named(id, PLAN_SEED);
            if (kind == null) {
                fail("stations: kind " + id + " is offered and cannot be found");
                continue;
            }
            for (int twin = 0; twin <= 4; twin += 4)
                for (int along = 0; along < 4; along++)
                    for (int turn = 1; turn <= 3; turn += 2) {
                        int side = (along + turn) & 3;
                        var place = new me.daddychurchill.CityWorld.worldgen.StationDrawing.Place(1000 + 37 * along, -500 + 11 * turn,
                                along, side, turn == 1 ? twin : -twin, 70, me.daddychurchill.CityWorld.worldgen.Railways.STATION_LEN,
                                null, true, 3, "Here", "There");
                        var plan = me.daddychurchill.CityWorld.worldgen.StationDrawing.plan(PLAN_SEED, kind, place, 20, 99, true);
                        var again = me.daddychurchill.CityWorld.worldgen.StationDrawing.plan(PLAN_SEED, kind, place, 20, 99, true);
                        String where = "stations: " + id + " (" + (twin == 0 ? "one track" : "two tracks") + ", heading " + along
                                + ", town side " + side + ")";
                        laid++;
                        blocks += plan.blocks();
                        if (plan.hasBuilding())
                            buildings++;
                        if (plan.blocks() < me.daddychurchill.CityWorld.worldgen.Railways.STATION_LEN * 3)
                            fail(where + " is " + plan.blocks() + " blocks: less than a platform");
                        if (plan.fault() != null)
                            fail(where + ": " + plan.fault());
                        if (plan.signature() != again.signature())
                            fail(where + " is not the same laid out twice");
                        if (kind.house() != plan.hasBuilding())
                            fail(where + ": a kind with a station building, on open level ground, was laid out without it");
                        if (!plan.boards().isEmpty())
                            fail(where + ": a station with the small signs has " + plan.boards().size() + " walls for big ones");
                        // 8.2: with its name in big letters: over the door or along the shelter's back, and at both ends of
                        // each platform, on whole wall with nothing before it, wherever the way out is
                        for (int door = 6; door < me.daddychurchill.CityWorld.worldgen.Railways.STATION_LEN - 6; door += 7) {
                            var named = me.daddychurchill.CityWorld.worldgen.StationDrawing.plan(PLAN_SEED, kind, place, door, 99,
                                    true, 0, false, true);
                            int front = 0, on = 0;
                            for (var board : named.boards())
                                if (board.front())
                                    front++;
                                else
                                    on++;
                            fronts += front;
                            platformBoards += on;
                            if (named.fault() != null)
                                fail(where + ", named, its door at " + door + ": " + named.fault());
                            if (kind.house() && front != 1)
                                fail(where + ", named, its door at " + door + ": " + front + " names over the door");
                            if (on < (twin == 0 ? 1 : 3))
                                fail(where + ", named, its door at " + door + ": " + on + " name boards on its platforms");
                        }
                    }
        }
        // every station of the railway check's lines is dealt a kind, and the same one when asked again
        final int ridgeX0 = 2000, ridgeX1 = 2096, riverZ0 = 2000, riverZ1 = 2040;
        me.daddychurchill.CityWorld.worldgen.CitySites.Heights land = (x, z) -> x >= ridgeX0 && x <= ridgeX1 ? 110
                : z >= riverZ0 && z <= riverZ1 ? 55 : 70;
        var cities = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Cities.DEFAULT;
        var sites = new me.daddychurchill.CityWorld.worldgen.CitySites(PLAN_SEED, 64, 63, land,
                (x, z) -> z >= riverZ0 && z <= riverZ1 && !(x >= ridgeX0 && x <= ridgeX1), cities);
        var highways = new me.daddychurchill.CityWorld.worldgen.Highways(sites, null, cities.highways(), null, false, true);
        var rails = new me.daddychurchill.CityWorld.worldgen.Railways(sites, highways, null, cities.highways().reach(),
                new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways(true, 24, true, 3, true));
        CityWorldGenerator generator = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320);
        java.util.Map<String, Integer> dealt = new java.util.TreeMap<>();
        int stations = 0;
        for (var link : rails.linksOfCells(0, 0, 1, 1, null))
            for (int end = 0; end < 2; end++) {
                int c = end == 0 ? 0 : link.cells() - 1;
                int districts = (end == 0 ? link.a() : link.b()).districts();
                var kind = me.daddychurchill.CityWorld.worldgen.StationKinds.at(generator, districts, link.twin() ? 2 : 1, true,
                        link.x()[c], link.z()[c]);
                var again = me.daddychurchill.CityWorld.worldgen.StationKinds.at(generator, districts, link.twin() ? 2 : 1, true,
                        link.x()[c], link.z()[c]);
                stations++;
                if (kind == null)
                    fail("stations: no kind for the station at " + link.x()[c] + "," + link.z()[c] + " (a city " + districts
                            + " districts across)");
                else if (again == null || !kind.id().equals(again.id()))
                    fail("stations: the station at " + link.x()[c] + "," + link.z()[c] + " is dealt " + kind.id() + ", then "
                            + (again == null ? null : again.id()));
                else {
                    dealt.merge(kind.id(), 1, Integer::sum);
                    var place = me.daddychurchill.CityWorld.worldgen.StationDrawing.placeOf(generator, rails, link, end);
                    var plan = me.daddychurchill.CityWorld.worldgen.StationDrawing.plan(PLAN_SEED, kind, place, 20, 99, true);
                    if (plan.fault() != null)
                        fail("stations: the station at " + link.x()[c] + "," + link.z()[c] + " (" + kind.id() + "): " + plan.fault());
                }
            }
        if (stations == 0)
            fail("stations: the railway check's land has no station to deal a kind to");
        if (!me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Railways.DEFAULT.stations())
            fail("stations: cities.railways.stations is off by default");
        report.put("stations.check", ids.size() + " kinds " + ids + "; " + laid + " layouts (" + buildings + " with a building, "
                + blocks + " blocks), " + (failures.size() == failedBefore ? "none in a train's way, the same twice" : (failures.size() - failedBefore) + " FAULTS")
                + "; " + stations + " stations dealt " + dealt);
        report.put("stations.named", fronts + " names over a door, " + platformBoards + " on platforms");
    }

    private void fail(String why) {
        failures.add(why);
    }

    /** Writes the report as JSON beside the world, for scripts/selftest.sh to diff across versions. */
    private void writeReport(MinecraftServer server) {
        StringBuilder json = new StringBuilder("{\n");
        List<String> keys = new ArrayList<>(report.keySet());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            json.append("  \"").append(key).append("\": \"").append(escape(report.get(key)))
                    .append(i + 1 < keys.size() || !failures.isEmpty() ? "\",\n" : "\"\n");
        }
        if (!failures.isEmpty()) {
            json.append("  \"failureMessages\": [\n");
            for (int i = 0; i < failures.size(); i++)
                json.append("    \"").append(escape(failures.get(i)))
                        .append(i + 1 < failures.size() ? "\",\n" : "\"\n");
            json.append("  ]\n");
        }
        json.append("}\n");

        // 1.20.1's getServerDirectory() hands back a File, not a Path.
        Path out = server.getServerDirectory().toPath().resolve("cityworld-selftest.json");
        try {
            Files.writeString(out, json.toString(), StandardCharsets.UTF_8);
            CityWorldMod.LOGGER.info("SELFTEST: report written to {}", out);
        } catch (Exception e) {
            CityWorldMod.LOGGER.error("SELFTEST: could not write {}", out, e);
        }
        // Also log the comparable bits, so a CI log alone is enough to diff two versions.
        for (Map.Entry<String, String> entry : report.entrySet())
            if (entry.getKey().endsWith(".hash") || entry.getKey().startsWith("overworld.")
                    || entry.getKey().startsWith("readback.signs"))
                CityWorldMod.LOGGER.info("SELFTEST: {} = {}", entry.getKey(), entry.getValue());
    }

    private static String escape(String raw) {
        return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    /** The registry id of a material's block, e.g. {@code fantasyfurniture_nordic:chair}. */
    private static String blockId(me.daddychurchill.CityWorld.compat.Material piece) {
        var block = piece.getBlock();
        return block == null ? String.valueOf(piece)
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    /**
     * 8.0: highways across the gaps between towns on CityWorld's own land (worldgen/CountryHighways). The setting
     * through its codec; none with it off or in a world made before road kinds; two planners of one seed agree; every
     * built gap is short enough and bridges no more water than it may; and in the plan, a few built gaps are road from
     * the junction beyond one end to the junction beyond the other. Proved on a planted fault: one chunk of a gap's
     * plan turned back to nature must be found.
     */
    private void checkCountryHighways() {
        var data = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT;
        var def = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CountryHighways.DEFAULT;
        if (!data.roads().kinds().highways().equals(def))
            fail("country highways: the settings' default " + data.roads().kinds().highways() + " is not the group's " + def);
        var codec = me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.CountryHighways.CODEC;
        var absent = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonObject()).result();
        var asked = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(
                "{\"enabled\":false,\"longestGap\":640,\"longestBridge\":160,\"giveWay\":true}")).result();
        if (absent.isEmpty() || !absent.get().equals(def) || asked.isEmpty() || asked.get().enabled()
                || asked.get().longestGap() != 640 || asked.get().longestBridge() != 160 || !asked.get().giveWay()
                || asked.get().townReach() != def.townReach())
            fail("country highways: the setting through its codec reads " + absent + " when absent and " + asked + " when asked for");
        var off = data.withRoads(data.roads().withKinds(data.roads().kinds().withHighways(def.withEnabled(false))));
        java.util.function.BiFunction<me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData, Boolean, CityWorldGenerator> world = (
                settings, kinds) -> {
            CityWorldGenerator g = new CityWorldGenerator(PLAN_SEED, 256, 63, WorldStyle.MODERN, -64, 320, java.util.Optional.empty(),
                    settings);
            g.roadKinds = kinds;
            g.countryHighways = me.daddychurchill.CityWorld.worldgen.CountryHighways.of(g);
            return g;
        };
        if (world.apply(off, true).countryHighways != null)
            fail("country highways: planned with the setting off");
        if (world.apply(data, false).countryHighways != null)
            fail("country highways: planned in a world made before road kinds");
        CityWorldGenerator one = world.apply(data, true), two = world.apply(data, true);
        var hw = one.countryHighways;
        var again = two.countryHighways;
        if (hw == null) {
            fail("country highways: none with the setting on");
            return;
        }
        final int reach = 120; // chunks either side of the origin
        java.util.Map<String, me.daddychurchill.CityWorld.worldgen.CountryHighways.Gap> seen = new java.util.LinkedHashMap<>();
        int lines = 0;
        for (int axis = 0; axis < 2; axis++) {
            boolean ns = axis == 1;
            for (int index = -reach / 5; index <= reach / 5; index++) {
                if (!hw.carries(ns, index))
                    continue;
                lines++;
                for (int along = -reach; along <= reach; along++) {
                    var g = hw.gapAt(ns, index, along);
                    if (g != null)
                        seen.putIfAbsent((ns ? "ns " : "we ") + index + " " + g.a(), g);
                }
            }
        }
        int differ = 0, built = 0, tooLong = 0, tooWide = 0;
        java.util.List<String> keys = new java.util.ArrayList<>(seen.keySet());
        java.util.Collections.reverse(keys);
        for (String k : keys) {
            var g = seen.get(k);
            var other = again.gapAt(g.northSouth(), g.index(), me.daddychurchill.CityWorld.worldgen.CountryHighways.alongOf(g.a()) + 1);
            if (!g.equals(other))
                differ++;
            if (!g.built())
                continue;
            built++;
            if (g.blocks() > hw.settings().longestGap())
                tooLong++;
            if (g.widestWater() * 16 > hw.settings().longestBridge())
                tooWide++;
        }
        if (differ > 0)
            fail("country highways: " + differ + " gaps judged differently by two planners of the same seed");
        if (tooLong > 0 || tooWide > 0)
            fail("country highways: built " + tooLong + " gaps longer than " + hw.settings().longestGap() + " blocks and "
                    + tooWide + " over water wider than " + hw.settings().longestBridge());
        if (lines == 0 || built == 0) {
            fail("country highways: " + lines + " highway lines and " + built + " gaps built within " + reach + " chunks of the origin");
            return;
        }
        // the plan: a few built gaps (planning is the costly part), road from beyond one end to beyond the other
        int checked = 0, broken = 0, roadChunks = 0;
        me.daddychurchill.CityWorld.worldgen.CountryHighways.Gap planted = null;
        for (String k : seen.keySet()) {
            var g = seen.get(k);
            if (!g.built() || !hw.clear(g) || checked >= 4)
                continue;
            checked++;
            int[] r = highwayRoad(one, g);
            roadChunks += r[0];
            broken += r[1];
            if (planted == null)
                planted = g;
        }
        if (broken > 0)
            fail("country highways: " + broken + " chunks of " + (roadChunks + broken) + " on " + checked
                    + " built gaps are not road in the plan");
        // the planted fault: the middle of the first gap's plan back to nature, in a third planner
        int caught = -1;
        if (planted != null) {
            CityWorldGenerator three = world.apply(data, true);
            int mid = (planted.first() + planted.last()) / 2;
            int[] c = me.daddychurchill.CityWorld.worldgen.CountryHighways.chunkOf(planted.northSouth(), planted.index(), mid);
            PlatMap map = three.getPlatMap(c[0], c[1]);
            map.recycleLot(c[0] - map.originX, c[1] - map.originZ);
            caught = highwayRoad(three, planted)[1];
            if (caught != 1)
                fail("country highways: a planted break in the plan at chunk " + c[0] + "," + c[1] + " was found " + caught + " times, not once");
        }
        report.put("countryhighways.check", lines + " lines, " + seen.size() + " gaps, " + built + " built; " + checked
                + " built gaps read in the plan, " + roadChunks + " chunks all road; a planted break found " + caught
                + " time(s); the same judged twice");
    }

    /** A gap's chunks from the junction beyond one end to the junction beyond the other in a planner's plan: {road, not road}. */
    private static int[] highwayRoad(CityWorldGenerator g, me.daddychurchill.CityWorld.worldgen.CountryHighways.Gap gap) {
        int road = 0, not = 0;
        for (int along = me.daddychurchill.CityWorld.worldgen.CountryHighways.alongOf(gap.a() - 1);
                along <= me.daddychurchill.CityWorld.worldgen.CountryHighways.alongOf(gap.b() + 1); along++) {
            int[] c = me.daddychurchill.CityWorld.worldgen.CountryHighways.chunkOf(gap.northSouth(), gap.index(), along);
            PlatLot lot = g.getPlatMap(c[0], c[1]).getMapLot(c[0], c[1]);
            if (lot != null && (lot.style == PlatLot.LotStyle.ROAD || lot.style == PlatLot.LotStyle.ROUNDABOUT))
                road++;
            else
                not++;
        }
        return new int[] { road, not };
    }
}
