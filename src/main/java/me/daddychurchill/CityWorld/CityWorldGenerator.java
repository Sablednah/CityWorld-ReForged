package me.daddychurchill.CityWorld;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import me.daddychurchill.CityWorld.Plugins.CoverProvider;
import me.daddychurchill.CityWorld.Plugins.LootProvider;
import me.daddychurchill.CityWorld.Plugins.MaterialProvider;
import me.daddychurchill.CityWorld.Plugins.OdonymProvider;
import me.daddychurchill.CityWorld.Plugins.OreProvider;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider;
import me.daddychurchill.CityWorld.Plugins.SpawnProvider;
import me.daddychurchill.CityWorld.Plugins.StructureInAirProvider;
import me.daddychurchill.CityWorld.Plugins.StructureOnGroundProvider;
import me.daddychurchill.CityWorld.Plugins.SurfaceProvider;
import me.daddychurchill.CityWorld.Plugins.ThingProvider;
import me.daddychurchill.CityWorld.Plugins.TreeProvider;
import me.daddychurchill.CityWorld.Support.AbstractBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.WorldBlocks;
import me.daddychurchill.CityWorld.api.MapMarkers;
import me.daddychurchill.CityWorld.compat.Environment;
import me.daddychurchill.CityWorld.compat.Material;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Per-world context for the generator: the seed, the world's vertical layout, the settings, and the
 * provider stack the ~300 algorithm files reach through ({@code generator.shapeProvider},
 * {@code generator.oreProvider}, {@code generator.getSettings()}, …).
 *
 * <p><b>This is not the {@code ChunkGenerator}.</b> In the original, this class was both — it
 * extended Bukkit's {@code ChunkGenerator} <em>and</em> held all per-world state, initialized lazily
 * from a {@code World} via {@code initializeWorldInfo(World)}. That does not survive the move: a
 * modern {@code ChunkGenerator} is codec-registered, shared, and immutable, so it cannot hold
 * per-world state (PORTING.md, top risk #1 — the same trap that reshaped {@code RealBlocks}). The
 * split is therefore:
 *
 * <ul>
 *   <li>{@code worldgen/CityWorldChunkGenerator} — the shared, codec-registered engine plug-in;
 *   <li>this class — the mutable per-world context, constructed <em>once per world</em> with the
 *       facts it used to read off {@code World} ({@link #getWorldSeed()},
 *       {@link #getWorldMaxHeight()}, {@link #getWorldSeaLevel()}) and passed down to everything.
 * </ul>
 *
 * <p>The old lazy {@code initializeWorldInfo} is gone with it: the context is built in the
 * constructor, so there is no half-initialized window for the chunk pipeline's threads to observe.
 * {@code CityWorldChunkGenerator} constructs one per world.
 */
public class CityWorldGenerator {

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * World styles. All of them ship; the providers dispatch on this in {@code ShapeProvider},
     * {@code SurfaceProvider} and {@code SpawnProvider}.
     */
    public enum WorldStyle {
        // Order matters: the single-player Customize style picker cycles in declaration order, and the
        // three headline styles lead. MODERN is the default for new worlds; APOCALYPSE is MODERN gone to
        // ruin; CLASSIC is the 1.8-era look.
        MODERN, // uses modern MC — tall builds, modern blocks/ores/trees/ice; the default for new worlds
        APOCALYPSE, // MODERN cities gone to ruin — heavy overgrowth, road/building decay, zombie-infested
        CLASSIC, // the faithful 1.8-era look — was NORMAL; the fieldless/legacy default
        FLOATING, // very low terrain with floating houses and cities
        FLOODED, // traditional terrain and cities but with raised sea level
        SNOWDUNES, // traditional terrain and cities but covered with snow dunes
        SANDDUNES, // traditional terrain and cities but covered with sand dunes
        ASTRAL, // alien landscape
        MAZE, // mazes with smaller cities
        NATURE, // just nature, no constructs anywhere
        METRO, // just buildings, no nature
        SPARSE, // a world of cities but away from each other
        DESTROYED // normal landscape with destroyed cities
    }

    /**
     * The MODERN-family styles: the ones that render with modern MC (tall builds, the decorative block
     * palette, modern furniture, climate biomes, vanilla wild decoration). {@code APOCALYPSE} is a
     * MODERN world gone to ruin, so it shares the modern look — this keeps the ~dozen style checks that
     * used to test {@code == MODERN} behaviour-preserving for MODERN while extending them to APOCALYPSE.
     */
    public boolean isModernStyle() {
        return worldStyle == WorldStyle.MODERN || worldStyle == WorldStyle.APOCALYPSE;
    }

    /**
     * The ruined world — the one style whose interiors draw on the grim decoration pools and whose cellars
     * hide zombie spawners. False for an APOCALYPSE world's <em>pristine twin</em> ({@code /cityworld}, the
     * city before the fall), which keeps {@link #worldStyle} APOCALYPSE so it plans the identical city but
     * draws none of the ruin. Planning code that must match the ruined world tests {@link #worldStyle}.
     */
    public boolean isApocalypseStyle() {
        // a world of zones: while a district is planned or drawn, the ruin is the district's, not the world's
        Zone zone = drawingZone();
        if (zone != null && zone != Zone.WORLD)
            return zone == Zone.RUINED && isModernStyle() && !settings.pristine;
        return worldStyle == WorldStyle.APOCALYPSE && !settings.pristine;
    }

    /**
     * The style to draw this district in: the world's, except that in a world of zones a MODERN-family world's
     * ruined district is APOCALYPSE and its standing or abandoned one MODERN. For what is chosen by style while a
     * chunk is drawn (spawn files, room files, shop kinds, wraps); planning reads {@link #worldStyle}.
     */
    public WorldStyle styleHere() {
        Zone zone = drawingZone();
        if (zone == null || zone == Zone.WORLD || !isModernStyle() || settings.pristine)
            return worldStyle;
        return zone == Zone.RUINED ? WorldStyle.APOCALYPSE : WorldStyle.MODERN;
    }

    /** The zone of the district this thread is planning or drawing (set by PlatMap), or null. */
    private static final ThreadLocal<Dealt> HERE = new ThreadLocal<>();

    /** What has become of the district being planned or drawn: its zone's state, or null outside one. */
    public static Zone drawingZone() {
        Dealt here = HERE.get();
        return here == null ? null : here.state();
    }

    /** The zone of the district being planned or drawn, or null. */
    public static Dealt drawingKind() {
        return HERE.get();
    }

    /** Sets the zone being planned or drawn and answers the one before, for {@link #exitZone}. */
    public static Dealt enterZone(Dealt zone) {
        Dealt before = HERE.get();
        if (zone == null)
            HERE.remove();
        else
            HERE.set(zone);
        return before;
    }

    public static void exitZone(Dealt before) {
        enterZone(before);
    }

    /** Whether buildings decay in the district being drawn (its zone), or by the world's switch outside drawing. */
    public boolean decaysBuildings() {
        Zone zone = drawingZone();
        return zone == null || zone == Zone.WORLD ? getSettings().includeDecayedBuildings : zone == Zone.RUINED;
    }

    /** Whether roads decay in the district being drawn (its zone), or by the world's switch outside drawing. */
    public boolean decaysRoads() {
        Zone zone = drawingZone();
        return zone == null || zone == Zone.WORLD ? getSettings().includeDecayedRoads : zone == Zone.RUINED;
    }

    /**
     * Resolves the generator's {@code "style"} JSON field (a case-insensitive style name, or empty)
     * to a {@link WorldStyle}. Absent or unrecognised falls back to {@link WorldStyle#CLASSIC} —
     * upstream's {@code validateStyle} did the same, so a typo yields a plain world rather than a
     * crash. This is the one place the raw string becomes an enum.
     *
     * <p>{@code "normal"} is accepted as a legacy alias for {@code CLASSIC} (the style was renamed when
     * the MODERN style landed), so worlds and presets written before the rename still resolve cleanly.
     */
    public static WorldStyle parseStyle(java.util.Optional<String> name) {
        if (name.isEmpty())
            return WorldStyle.CLASSIC;
        String raw = name.get().trim().toUpperCase(java.util.Locale.ROOT);
        if (raw.equals("NORMAL"))
            return WorldStyle.CLASSIC; // legacy alias
        try {
            return WorldStyle.valueOf(raw);
        } catch (IllegalArgumentException e) {
            LOGGER.warn("CityWorld: unknown world style \"{}\" — falling back to CLASSIC", name.get());
            return WorldStyle.CLASSIC;
        }
    }

    // --- what the original read off the Bukkit World -------------------------------------------

    private final long worldSeed;
    private final int terrainCeiling;
    private final int worldSeaLevel;

    public final WorldStyle worldStyle;

    /**
     * Which realm this dimension is: {@code NORMAL}, or {@code NETHER} for the ruined-city Nether (from the
     * generator's {@code "environment"} field). Ported code branches on it — the Nether's ore/cover
     * providers, netherwart farms. See {@code compat/Environment}.
     */
    public final Environment worldEnvironment;

    /**
     * A vanilla world with cities in it: every chunk is vanilla's terrain, and CityWorld builds only on the
     * patches {@link #citySites} picks, each at its own level. {@code ShapeProvider_Vanilla} is the shaper.
     */
    public final boolean vanillaTerrain;

    /**
     * Where the cities are in a {@link #vanillaTerrain} world — bound by the chunk generator the moment this
     * context exists, and null in every other world.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.CitySites citySites;

    /**
     * The highways between a vanilla-terrain world's cities, bound with {@link #citySites} (null in any other world,
     * or with them off): a street a highway leaves from runs on to its chunk's edge instead of ending.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.Highways highways;

    /**
     * Every linear work of a vanilla-terrain world (its highways and railways), bound with {@link #highways}: what a mall
     * or a village keeps clear of. Null in any other world.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.LinearWorks works;

    /** Whether this is vanilla land (cities in a vanilla world): set by the chunk generator with the binding below. */
    public volatile boolean vanillaLand;

    /**
     * Whether this world plans building kinds from data ({@code worldgen/BuildingCatalog}): a world made with 7.4 or
     * later. Off for an older world, whose half-built districts were planned without them, and for a planner made
     * without a world behind it.
     */
    public volatile boolean buildingKinds;

    /** Whether a floor of flats always has walls and rooms: a world made with 8.2 or later. */
    public volatile boolean flatWalls;

    /**
     * Whether this world lays road kinds ({@code worldgen/RoadKinds}): one made with 8.0 or later, unless its
     * settings say otherwise ({@code roads.kinds.enabled}). An older world's roads are half laid in the one road it
     * always had.
     */
    public volatile boolean roadKinds;

    /**
     * The railways of CityWorld's own land ({@code worldgen/CountryRail}, {@code roads.kinds.railways}), or null: off
     * (the default), vanilla land, or a world made before road kinds.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.CountryRail countryRail;

    /**
     * The highways across the gaps between towns of CityWorld's own land ({@code worldgen/CountryHighways},
     * {@code roads.kinds.highways}), or null: off, vanilla land, or a world made before road kinds.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.CountryHighways countryHighways;

    /**
     * What has become of a place, in a world of zones ({@code zones}): {@code WORLD} is "whatever the world's own
     * settings say", which is every place of a world without zones, and a zone that names no state.
     */
    public enum Zone { WORLD, STANDING, ABANDONED, RUINED }

    /**
     * A zone as it is dealt to a place: the id of its kind ({@code worldgen/ZoneKinds}), what has become of it,
     * and the look it is drawn in (null: the world's own).
     */
    public record Dealt(String id, Zone state, String look) {
        /** One of CityWorld's own three, by its state; null for none. */
        public static Dealt of(Zone state) {
            return state == null ? null
                    : new Dealt(CityWorldMod.MODID + ":" + state.name().toLowerCase(java.util.Locale.ROOT), state, null);
        }
    }

    private record Share(Dealt zone, double weight) {}

    private volatile java.util.List<Share> zoneShares;
    private final java.util.concurrent.ConcurrentHashMap<Long, Object> zoneOfPlatmap = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Object NO_ZONE = new Object();

    /**
     * The kinds of zone this world is dealt into and their weights, in id order: the settings' mix, or with none
     * named every installed zone that asks for a share. Empty for a world without zones, and for the city before
     * the fall ({@code /cityworld}), which has no ruin to zone.
     */
    private java.util.List<Share> zoneShares() {
        java.util.List<Share> shares = zoneShares;
        if (shares == null) {
            java.util.Map<String, Double> byId = new java.util.TreeMap<>();
            var z = getSettings().zones;
            if (z != null && !getSettings().pristine)
                z.mix().orElseGet(me.daddychurchill.CityWorld.worldgen.ZoneKinds::declared).forEach((id, weight) -> {
                    if (weight != null && weight > 0.0)
                        byId.merge(me.daddychurchill.CityWorld.worldgen.ZoneKinds.normal(id), weight, Double::sum);
                });
            java.util.List<Share> made = new java.util.ArrayList<>();
            byId.forEach((id, weight) -> {
                Dealt kind = me.daddychurchill.CityWorld.worldgen.ZoneKinds.get(id);
                if (kind != null) // (a zone whose pack is not installed is left out of the deal)
                    made.add(new Share(kind, weight));
            });
            zoneShares = shares = java.util.List.copyOf(made);
        }
        return shares;
    }

    /** Whether any place of this world is a ruined zone. */
    public boolean hasRuinedZones() {
        for (Share share : zoneShares())
            if (share.zone().state() == Zone.RUINED)
                return true;
        return false;
    }

    /** What has become of a chunk's place: its zone's state, {@code WORLD} where there is none. */
    public Zone zoneAt(int chunkX, int chunkZ) {
        Dealt kind = kindAt(chunkX, chunkZ);
        return kind == null ? Zone.WORLD : kind.state();
    }

    /**
     * The zone of a chunk, or null: a world without zones, and on vanilla land the wild between cities. A zone
     * is whole districts (platmaps), so every chunk of one answers alike. By area: one point for every
     * {@code size} x {@code size} districts, a district belonging to the nearest, and the point's kind dealt by
     * the mix's weights from the world's seed. By city (vanilla land): the city whose cell holds the district's
     * middle, its kind dealt from the city's own centre, so a city is one zone to its last house.
     */
    public Dealt kindAt(int chunkX, int chunkZ) {
        return kindAt(chunkX, chunkZ, true);
    }

    /**
     * {@link #kindAt} from what is already known, for the render thread (F3): finding a city may mean judging its
     * cell, which asks vanilla for heights. Null where that has not been done yet.
     */
    public Dealt knownKindAt(int chunkX, int chunkZ) {
        return kindAt(chunkX, chunkZ, false);
    }

    private Dealt kindAt(int chunkX, int chunkZ, boolean mayJudge) {
        java.util.List<Share> shares = zoneShares();
        if (shares.isEmpty())
            return null;
        int px = Math.floorDiv(chunkX, PlatMap.Width), pz = Math.floorDiv(chunkZ, PlatMap.Width);
        long key = ((long) px << 32) ^ (pz & 0xffffffffL);
        Object known = zoneOfPlatmap.get(key);
        if (known == null) {
            long seed = getWorldSeed() ^ 0x5A0E5D15C0FFEE11L, dealt;
            var sites = citySites;
            if (sites != null && vanillaLand && !"area".equalsIgnoreCase(getSettings().zones.by())) {
                int x = (px * PlatMap.Width + PlatMap.Width / 2) * 16, z = (pz * PlatMap.Width + PlatMap.Width / 2) * 16;
                if (!mayJudge && sites.knownVerdictAt(x, z) == null)
                    return null;
                var site = mayJudge ? sites.siteAt(x, z) : sites.knownSiteAt(x, z);
                if (site == null) {
                    zoneOfPlatmap.put(key, NO_ZONE);
                    return null;
                }
                dealt = mix(seed ^ (site.centreX() * 0x9E3779B97F4A7C15L) ^ (site.centreZ() * 0xC2B2AE3D27D4EB4FL));
            } else {
                int size = Math.max(1, getSettings().zones.size()), cx = Math.floorDiv(px, size), cz = Math.floorDiv(pz, size);
                double best = Double.MAX_VALUE;
                long won = 0L;
                for (int i = cx - 1; i <= cx + 1; i++)
                    for (int j = cz - 1; j <= cz + 1; j++) {
                        long h = mix(seed ^ (i * 0x9E3779B97F4A7C15L) ^ (j * 0xC2B2AE3D27D4EB4FL));
                        double sx = (i + ((h >>> 11) & 0xFFFF) / 65536.0) * size, sz = (j + ((h >>> 27) & 0xFFFF) / 65536.0) * size;
                        double dx = px + 0.5 - sx, dz = pz + 0.5 - sz, d = dx * dx + dz * dz;
                        if (d < best) {
                            best = d;
                            won = h;
                        }
                    }
                dealt = won;
            }
            double total = 0.0;
            for (Share share : shares)
                total += share.weight();
            double roll = ((mix(dealt) >>> 11) & 0xFFFFFF) / (double) 0x1000000 * total;
            Dealt kind = shares.get(shares.size() - 1).zone();
            for (Share share : shares) {
                if (roll < share.weight()) {
                    kind = share.zone();
                    break;
                }
                roll -= share.weight();
            }
            if (zoneOfPlatmap.size() > 100_000)
                zoneOfPlatmap.clear();
            zoneOfPlatmap.put(key, known = kind);
        }
        return known == NO_ZONE ? null : (Dealt) known;
    }

    /**
     * The look to draw in: the zone's while one of its districts is planned or drawn and it names one, else the
     * world's ({@code world.look}). What {@code Palettes.lookOf} goes by, and so every file and tag a look selects.
     */
    public String lookHere() {
        Dealt here = HERE.get();
        return here != null && here.look() != null ? here.look() : getSettings().look;
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ (h >>> 33);
    }

    /** Whether buildings decay at a chunk: its zone, or the world's switch where there are no zones. */
    public boolean buildingsDecayAt(int chunkX, int chunkZ) {
        Zone zone = zoneAt(chunkX, chunkZ);
        return zone == Zone.WORLD ? getSettings().includeDecayedBuildings : zone == Zone.RUINED;
    }

    /** Whether roads decay at a chunk: its zone, or the world's switch where there are no zones. */
    public boolean roadsDecayAt(int chunkX, int chunkZ) {
        Zone zone = zoneAt(chunkX, chunkZ);
        return zone == Zone.WORLD ? getSettings().includeDecayedRoads : zone == Zone.RUINED;
    }

    /** Whether the overgrowth pass runs at a chunk: a ruined or an abandoned zone overgrows, a standing one does not. */
    public boolean overgrowsAt(int chunkX, int chunkZ) {
        Zone zone = zoneAt(chunkX, chunkZ);
        return zone == Zone.WORLD ? overgrows() : zone != Zone.STANDING;
    }

    /**
     * Whether the overgrowth pass runs: the setting, except that an APOCALYPSE world made before 7.4 has it on
     * whatever the setting says, as that style forced it then (issue #12: a player turned it off and still had moss).
     * Not its pristine twin ({@code /cityworld}) nor the ruined Nether, which never overgrew
     * ({@code CityWorldSettings.styleForcedOvergrowth} is cleared where they turn it off).
     */
    public boolean overgrows() {
        return getSettings().includeOvergrowth || getSettings().styleForcedOvergrowth && !buildingKinds;
    }

    /** How heavy the overgrowth is: the setting, or 3 for an APOCALYPSE world made before 7.4 (forced then). */
    public double overgrowthIntensity() {
        return getSettings().styleForcedOvergrowth && !buildingKinds ? 3.0 : getSettings().overgrowthIntensity;
    }

    /**
     * The biome a building at a chunk stands in, bound by the chunk generator (null until then, and in a realm
     * that has none to give): what palette themes and a schematic's {@code Biome:} line go by.
     */
    public volatile java.util.function.BiFunction<Integer, Integer, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> buildingBiomes;

    private final java.util.concurrent.ConcurrentHashMap<Long, java.util.Optional<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>>> buildingBiomeMemo = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The biome of the land itself over a block column, bound by the chunk generator (null until then): on vanilla
     * land the surface biome there, whatever city is near. A railway station outside its city goes by it
     * ({@code worldgen/StationKinds}); a building in a city goes by {@link #buildingBiomeAt}.
     */
    public volatile java.util.function.BiFunction<Integer, Integer, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> landBiomes;

    /** The land's own biome over this column, or the building biome of its chunk where the land has none of its own to give. */
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> landBiomeAt(int x, int z) {
        var probe = landBiomes;
        var found = probe == null ? null : probe.apply(x, z);
        return found != null ? found : buildingBiomeAt(x >> 4, z >> 4);
    }

    /**
     * The biome a building at this chunk stands in, or {@code null}. On CityWorld's land it is the chunk's own
     * biome at its natural ground; on vanilla land the biome at the centre of the chunk's city, so one city is one
     * thing. Memoised; a pure function of the seed and the position, so the planner may ask before any chunk exists.
     */
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> buildingBiomeAt(int chunkX, int chunkZ) {
        var probe = buildingBiomes;
        if (probe == null)
            return null;
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        var known = buildingBiomeMemo.get(key);
        if (known == null) {
            // computed outside the map (the lookup reads terrain; never under a bin lock)
            known = java.util.Optional.ofNullable(probe.apply(chunkX, chunkZ));
            if (buildingBiomeMemo.size() > 8192)
                buildingBiomeMemo.clear();
            buildingBiomeMemo.put(key, known);
        }
        return known.orElse(null);
    }

    /**
     * The palette theme a building at this chunk takes from its biome ({@code worldgen/BiomeThemes}), or
     * {@code null}. With no theme installed nothing is looked up.
     */
    public String paletteThemeAt(int chunkX, int chunkZ) {
        if (!me.daddychurchill.CityWorld.worldgen.BiomeThemes.any())
            return null;
        return me.daddychurchill.CityWorld.worldgen.BiomeThemes.themeFor(buildingBiomeAt(chunkX, chunkZ));
    }

    /** The sides a highway leaves this street chunk from ({@code Highways.EXIT_*} bits); 0 without highways. */
    public int highwayExitsAt(int chunkX, int chunkZ) {
        me.daddychurchill.CityWorld.worldgen.Highways local = highways;
        return local == null ? 0 : local.exitsAt(chunkX, chunkZ);
    }

    /**
     * Vanilla's End terrain, as the noise answers it — bound by the chunk generator the moment this context
     * exists, and only in the End. {@code ShapeProvider_TheEnd} plans against it; null everywhere else.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.EndTerrain endTerrain;

    /**
     * Which chunks a vanilla or modded structure has already claimed — bound by the chunk generator
     * when this context is built, and null in any world that has no structures to plan around.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.StructureReservations structureReservations;

    /**
     * Whether a structure is planned in or near this chunk, so the planner should leave it as nature
     * and let the structure have the ground. False until the chunk generator binds the reservations,
     * and false forever in a world with none — which is exactly CityWorld's behaviour before this.
     */
    public boolean isStructureReserved(int chunkX, int chunkZ) {
        me.daddychurchill.CityWorld.worldgen.ReservedSites sites = reservedSites;
        if (sites != null && sites.isReserved(chunkX, chunkZ))
            return true;
        if (DRY_PLAN.get())
            return false; // see isWildernessAt
        me.daddychurchill.CityWorld.worldgen.StructureReservations local = structureReservations;
        return local != null && local.isReserved(chunkX, chunkZ);
    }

    /**
     * Sites another mod reserved as open, level ground ({@code CityWorldAPI.reserveSite}) — bound when the level
     * loads, before it plans anything. Planned like a structure reservation, which is why
     * {@link #isStructureReserved} answers for them too.
     */
    public volatile me.daddychurchill.CityWorld.worldgen.ReservedSites reservedSites;

    /**
     * As {@link #isStructureReserved}, for a road: a PAVED site's blend ring lets the city's roads reach the square
     * (its ground is the street's), where a bare site's ring, like a structure's, keeps them out.
     */
    public boolean isReservedFromRoads(int chunkX, int chunkZ) {
        me.daddychurchill.CityWorld.worldgen.ReservedSites sites = reservedSites;
        if (sites != null && sites.isReservedFromRoads(chunkX, chunkZ))
            return true;
        if (DRY_PLAN.get())
            return false; // see isWildernessAt
        me.daddychurchill.CityWorld.worldgen.StructureReservations local = structureReservations;
        return local != null && local.isReserved(chunkX, chunkZ);
    }

    /** The paved site whose core holds this chunk (a town square, {@code Plats/PlazaLot}), or null. */
    public me.daddychurchill.CityWorld.worldgen.ReservedSites.Site pavedSiteAt(int chunkX, int chunkZ) {
        me.daddychurchill.CityWorld.worldgen.ReservedSites sites = reservedSites;
        return sites == null ? null : sites.pavedCoreAt(chunkX, chunkZ);
    }

    /**
     * Set on a thread while it plans a DRY platmap for {@link #isWildernessAt}: the structure reservations are not
     * consulted (they ask the structure forecast, which asks this, which would plan again — the cycle this cuts).
     * Reserved sites (another mod's camp or square) are consulted as ever: they ask nothing.
     */
    private static final ThreadLocal<Boolean> DRY_PLAN = ThreadLocal.withInitial(() -> false);
    private final java.util.concurrent.ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<Boolean>> wildPlatmaps =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Whether the platmap holding this chunk is wild land — planned as {@code NatureContext} — judged by a DRY plan of
     * it with the structure reservations switched off. The structure forecast asks this before it computes a start
     * for a set kept to the wild, and the plan asks the forecast for its reservations, so the real plan cannot be
     * read here; the dry plan is the same planner with that one input removed. A reservation can only make a chunk
     * natural (a refused lot stays nature), so the real plan is at least as natural as the dry one: dry-wild means
     * real-wild. The reverse — dry-built, real-wild — drops a structure from land that turned out wild, which is
     * the cheap side of the error. The terrain alone was NOT a usable estimate: the nature pass turns unbuildable
     * chunks into bunkers, isolated shacks and special places and the ladder counts after it, so a mountain full of
     * bunkers plans as lowrise (17 of 472 platmaps on the self-test seed). One dry plan per platmap, memoised.
     */
    public boolean isWildernessAt(int chunkX, int chunkZ) {
        int originX = calcOrigin(chunkX);
        int originZ = calcOrigin(chunkZ);
        long key = ((long) originX << 32) ^ (originZ & 0xFFFFFFFFL);
        if (DRY_PLAN.get()) // re-entered from inside a dry plan: something still reached the forecast; be lenient
            return true;
        // build once: a second thread asking meanwhile joins the first's dry plan instead of making its own
        java.util.concurrent.CompletableFuture<Boolean> mine = new java.util.concurrent.CompletableFuture<>();
        java.util.concurrent.CompletableFuture<Boolean> claimed = wildPlatmaps.putIfAbsent(key, mine);
        if (claimed != null)
            return me.daddychurchill.CityWorld.worldgen.Waiting.join(claimed);
        boolean wild = true;
        DRY_PLAN.set(true);
        try {
            PlatMap dry = new PlatMap(this, shapeProvider, originX, originZ);
            wild = dry.context == null || dry.context instanceof me.daddychurchill.CityWorld.Context.NatureContext;
        } catch (RuntimeException e) {
            wildPlatmaps.remove(key, mine); // let the next asker try again rather than joining a failure forever
            mine.completeExceptionally(e);
            throw e;
        } finally {
            DRY_PLAN.set(false);
        }
        mine.complete(wild);
        return wild;
    }

    /** True inside a reserved site's levelled core: no vanilla wild decoration, no swamp pools. */
    public boolean isSiteCore(int chunkX, int chunkZ) {
        me.daddychurchill.CityWorld.worldgen.ReservedSites sites = reservedSites;
        return sites != null && sites.isCore(chunkX, chunkZ);
    }

    /**
     * The world's real block bounds — {@code -64} and {@code 319} for a modern overworld.
     *
     * <p><b>These are deliberately not the same as {@link #height}.</b> In 1.14 the world was
     * {@code 0..255} and one number meant both "how tall the world is" and "how tall terrain
     * scales"; upstream conflated them in {@code world.getMaxHeight()}. At P4 they separate:
     * terrain still scales against a 256 ceiling (so its shape stays exactly upstream's — the whole
     * point of vendoring Bukkit's noise), while the world itself runs {@code -64..319}. The extra
     * room is not stretched terrain: below is 64 blocks of new underground, above is sky/building
     * headroom.
     */
    public final int worldMinY;

    /** Inclusive — {@code 319} for a modern overworld. See {@link #worldMinY}. */
    public final int worldMaxY;

    // --- the provider stack -------------------------------------------------------------------

    public ShapeProvider shapeProvider;
    public OreProvider oreProvider;
    public MaterialProvider materialProvider;
    public SurfaceProvider surfaceProvider;
    public OdonymProvider odonymProvider;
    public SpawnProvider spawnProvider;
    public ThingProvider thingProvider;
    public CoverProvider coverProvider;
    public LootProvider lootProvider;
    public RoomProvider roomProvider;
    public StructureInAirProvider structureInAirProvider;
    public StructureOnGroundProvider structureOnGroundProvider;
    public TreeProvider treeProvider;

    /** The MODERN biome source's horizontal climate axes; see the ctor and {@link #getTemperature}. */
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator temperatureShape;
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator humidityShape;

    /**
     * The two extra climate axes vanilla's biome parameters use and CityWorld had no equivalent of —
     * see {@link #getErosion} and {@link #getWeirdness}. Only consulted when something asks for a full
     * vanilla-shaped climate point, i.e. the TerraBlender bridge.
     */
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator erosionShape;
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator weirdnessShape;
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator moddedShareShape;

    /** Seeded terracotta colour table for badlands, sampled by elevation; see {@link #badlandsBandAt}. */
    private final me.daddychurchill.CityWorld.compat.Material[] badlandsBands;
    private final me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator badlandsOffsetShape;

    private final CityWorldSettings settings;

    /** Shared identity for every paved road, so they all count as connected to each other. */
    public long connectedKeyForPavedRoads;
    /** As above, for parks. */
    public long connectedKeyForParks;

    // --- the vertical datums, all derived from the ShapeProvider --------------------------------

    public int height;
    public int seaLevel;
    public int landRange;
    public int seaRange;
    public int structureLevel;
    /** Y of the streets — the datum the whole city is laid out around ({@code seaLevel + 1}). */
    public int streetLevel;
    public int deepseaLevel;
    public int snowLevel;
    public int evergreenLevel;
    public int treeLevel;
    public int deciduousRange;
    public int evergreenRange;

    /**
     * Builds the per-world context.
     *
     * @param worldSeed      the world seed — every provider derives its noise from this, so it is
     *                       what makes generation reproducible
     * @param terrainCeiling what Bukkit's {@code World.getMaxHeight()} used to answer, and what
     *                       terrain still scales against; pass {@code 256} for upstream's shape.
     *                       <em>Not</em> the world's ceiling — see {@link #worldMinY}
     * @param worldSeaLevel  what Bukkit's {@code World.getSeaLevel()} used to answer
     * @param worldStyle     which {@code ShapeProvider} variant to load
     * @param worldMinY      the world's real floor, from the level's {@code LevelHeightAccessor}
     * @param worldMaxY      the world's real ceiling (inclusive), likewise
     */
    public CityWorldGenerator(long worldSeed, int terrainCeiling, int worldSeaLevel, WorldStyle worldStyle,
            int worldMinY, int worldMaxY) {
        this(worldSeed, terrainCeiling, worldSeaLevel, worldStyle, worldMinY, worldMaxY,
                java.util.Optional.empty());
    }

    /**
     * @param decayOverride a per-dimension decay override (from the generator's {@code "decayed"}
     *                      JSON field), or empty. See
     *                      {@link CityWorldSettings#CityWorldSettings(WorldStyle, java.util.Optional, me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData)}.
     */
    public CityWorldGenerator(long worldSeed, int terrainCeiling, int worldSeaLevel, WorldStyle worldStyle,
            int worldMinY, int worldMaxY, java.util.Optional<Boolean> decayOverride) {
        this(worldSeed, terrainCeiling, worldSeaLevel, worldStyle, worldMinY, worldMaxY, decayOverride,
                me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.DEFAULT);
    }

    /**
     * @param settingsData the per-world settings resolved from the {@code cityworld:world_settings}
     *                     datapack registry (or {@link me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData#DEFAULT}
     *                     when the generator carries no settings holder). Overlaid onto the runtime
     *                     {@link CityWorldSettings} <em>before</em> the world-style and decay
     *                     overrides, so those still win.
     */
    public CityWorldGenerator(long worldSeed, int terrainCeiling, int worldSeaLevel, WorldStyle worldStyle,
            int worldMinY, int worldMaxY, java.util.Optional<Boolean> decayOverride,
            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData settingsData) {
        this(worldSeed, terrainCeiling, worldSeaLevel, worldStyle, worldMinY, worldMaxY, decayOverride, settingsData,
                Environment.NORMAL);
    }

    /** @param environment the realm; {@code NETHER} burns the city harder (see {@code CityWorldSettings.applyNetherRuin}). */
    public CityWorldGenerator(long worldSeed, int terrainCeiling, int worldSeaLevel, WorldStyle worldStyle,
            int worldMinY, int worldMaxY, java.util.Optional<Boolean> decayOverride,
            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData settingsData, Environment environment) {
        this(worldSeed, terrainCeiling, worldSeaLevel, worldStyle, worldMinY, worldMaxY, decayOverride, settingsData,
                environment, false);
    }

    /**
     * @param vanillaTerrain the generator's {@code "terrain": "vanilla"}: the land is vanilla's and cities stand
     *                       only on the patches {@code worldgen.CitySites} picks. See {@link #vanillaTerrain}.
     */
    public CityWorldGenerator(long worldSeed, int terrainCeiling, int worldSeaLevel, WorldStyle worldStyle,
            int worldMinY, int worldMaxY, java.util.Optional<Boolean> decayOverride,
            me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData settingsData, Environment environment,
            boolean vanillaTerrain) {
        this.vanillaTerrain = vanillaTerrain;
        this.worldEnvironment = environment;
        this.worldSeed = worldSeed;
        this.terrainCeiling = terrainCeiling;
        this.worldSeaLevel = worldSeaLevel;
        this.worldStyle = worldStyle;
        this.worldMinY = worldMinY;
        this.worldMaxY = worldMaxY;
        this.settings = new CityWorldSettings(worldStyle, decayOverride, settingsData);
        if (environment == Environment.NETHER)
            settings.applyNetherRuin();
        if (environment == Environment.THE_END)
            settings.applyEndRealm();
        if (vanillaTerrain)
            settings.applyVanillaTerrain();

        // The original's initializeWorldInfo, minus the lazy-init dance. Order matters: the
        // providers read the world facts above, and the datums below read the providers.
        shapeProvider = ShapeProvider.loadProvider(this, new Odds(getRelatedSeed()));
        oreProvider = OreProvider.loadProvider(this);
        materialProvider = new MaterialProvider(this);
        treeProvider = TreeProvider.loadProvider(this, new Odds(getRelatedSeed()));
        surfaceProvider = SurfaceProvider.loadProvider(this, new Odds(getRelatedSeed()));
        odonymProvider = OdonymProvider.loadProvider(this, new Odds(getRelatedSeed()));
        spawnProvider = new SpawnProvider(this);
        thingProvider = ThingProvider.loadProvider(this);
        coverProvider = CoverProvider.loadProvider(this, new Odds(getRelatedSeed()));
        lootProvider = LootProvider.loadProvider(this);
        structureInAirProvider = StructureInAirProvider.loadProvider(this);
        structureOnGroundProvider = StructureOnGroundProvider.loadProvider(this);

        // Slow, large-region temperature/humidity fields — the horizontal climate axis the MODERN
        // biome source lays across CityWorld's elevation, so warm/dry vs cool/wet regions pick
        // different biomes. Seeded off the world (independent of terrain) so climate and terrain don't
        // correlate; scale set for biome-sized (~hundreds of blocks) patches.
        // biomeScale divides the frequency: 2.0 halves it, so regions come out twice as wide.
        double biomeScale = Math.max(0.1, settings.biomeScale);
        temperatureShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 71, 2);
        temperatureShape.setScale(0.0009 / biomeScale);
        humidityShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 137, 2);
        humidityShape.setScale(0.0012 / biomeScale);

        // Erosion and weirdness: two MORE independent fields, on their own seeds and their own scales.
        // Vanilla generates continentalness, erosion and ridges as three separate 2D noises and derives
        // terrain FROM them; CityWorld goes the other way, so the honest equivalent is to add the axes
        // it lacks rather than to compute them from the terrain it already has. Deriving them from
        // elevation would put several axes on one scale, and any modded biome asking for a combination
        // we cannot express — high erosion at low elevation, say — could then never be chosen.
        // Continentalness is the deliberate exception; see getContinentalness.
        erosionShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 211, 2);
        erosionShape.setScale(0.0011 / biomeScale);
        weirdnessShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 313, 2);
        weirdnessShape.setScale(0.0016 / biomeScale);

        // Which ground a biome mod may own outright — see getModdedShare. Coarser than the climate
        // fields on purpose: this decides regions, not biomes.
        moddedShareShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 419, 1);
        moddedShareShape.setScale(0.0006 / biomeScale);

        // Badlands terracotta bands: a seeded colour table sampled by elevation, with a gentle low-freq
        // offset so the stripes undulate instead of being dead flat (mirrors vanilla's mesa surface).
        badlandsBands = buildBadlandsBands(worldSeed);
        badlandsOffsetShape = new me.daddychurchill.CityWorld.compat.noise.SimplexOctaveGenerator(worldSeed + 211, 1);
        badlandsOffsetShape.setScale(0.012);

        // Fixed per world, so every road shares one identity. Derived straight from the seed rather
        // than from a running RNG — see getConnectionKey.
        connectedKeyForPavedRoads = new Odds(worldSeed + 101).getRandomLong();
        connectedKeyForParks = new Odds(worldSeed + 102).getRandomLong();

        // get ranges and contexts
        height = shapeProvider.getWorldHeight();
        seaLevel = shapeProvider.getSeaLevel();
        landRange = shapeProvider.getLandRange();
        seaRange = shapeProvider.getSeaRange();
        structureLevel = shapeProvider.getStructureLevel();
        streetLevel = shapeProvider.getStreetLevel();

        // now the other vertical points
        deepseaLevel = seaLevel - seaRange / 3;
        snowLevel = seaLevel + (landRange / 4 * 3);
        evergreenLevel = seaLevel + (landRange / 4 * 2);
        treeLevel = seaLevel + (landRange / 4);
        deciduousRange = evergreenLevel - treeLevel;
        evergreenRange = snowLevel - evergreenLevel;
    }

    public long getWorldSeed() {
        return worldSeed;
    }

    /**
     * The MODERN biome climate at a column: temperature (and {@link #getHumidity humidity}) as
     * {@code 0.0} (cold / dry) .. {@code 1.0} (hot / wet). A slow, large-region field seeded off the
     * world and independent of terrain, so the biome source can lay warm/cool and wet/dry regions
     * across the elevation bands.
     */
    public double getTemperature(int x, int z) {
        double t = climate01(temperatureShape.noise(x, z, 0.5, 0.8));
        // Lean the field warm without narrowing it: an exponent keeps 0 at 0 and 1 at 1 and lifts
        // everything between, where a flat offset would clip the hot end off and delete the coldest
        // ground. See World.DEFAULT_CLIMATE_WARMTH for why the default is not zero.
        double warmth = settings == null ? 0.0 : settings.climateWarmth;
        return warmth <= 0.0 ? t : Math.pow(t, Math.max(0.05, 1.0 - warmth));
    }

    public double getHumidity(int x, int z) {
        return climate01(humidityShape.noise(x, z, 0.5, 0.8));
    }

    /**
     * Vanilla's <em>erosion</em> axis, in {@code -1..1} — how worn-down the land reads as. Its own noise
     * field, independent of terrain and of the other axes.
     */
    public double getErosion(int x, int z) {
        return clampUnit(erosionShape.noise(x, z, 0.5, 0.8));
    }

    /**
     * Vanilla's <em>weirdness</em> axis (its "ridges"), in {@code -1..1} — what picks biome variants.
     * Its own noise field, likewise independent.
     */
    public double getWeirdness(int x, int z) {
        return clampUnit(weirdnessShape.noise(x, z, 0.5, 0.8));
    }

    /**
     * How strongly this ground is "a mod's to name", {@code 0..1} — the reserved share that lets modded
     * biomes appear where CityWorld's own palette would otherwise have won.
     *
     * <p>A separate field, and a coarse one, because the alternative reads as a bug. Deciding per column
     * by coin-flip would scatter single-chunk modded biomes through CityWorld ground like static; this
     * is smoother than the climate axes (0.0006 against 0.0009–0.0016), so a mod's biomes arrive as a
     * region you can walk across and leave. Its own seed offset, so it does not correlate with the
     * climate deciding <em>which</em> modded biome lands here.
     */
    public double getModdedShare(int x, int z) {
        return climate01(moddedShareShape.noise(x, z, 0.5, 0.8));
    }

    /**
     * Vanilla's <em>continentalness</em> axis, in {@code -1..1} — and the one axis deliberately taken
     * from the terrain rather than from a fresh noise field.
     *
     * <p>Continentalness means "how far inland is this", which in CityWorld is a fact we already know
     * exactly: the column's height against sea level. Rolling a separate noise for it would put ocean
     * biomes on dry hilltops, which is a worse failure than the correlation it would avoid.
     *
     * <p><b>This is not the same axis as depth</b>, even though both touch elevation. Depth varies
     * <em>within</em> a column (surface to bedrock) and continentalness does not vary with Y at all;
     * they are perpendicular, so tying both to the height map costs nothing.
     */
    public double getContinentalness(int x, int z) {
        int terrainY = regionalHeight(x, z);
        calibrateContinentalness();
        if (terrainY <= seaLevel) {
            // Below the waterline: -1 at the deepest regional low, ~0 at the shore.
            return clampUnit(-1.0 + (double) (terrainY - continentLow) / Math.max(1, seaLevel - continentLow));
        }
        // Above it: 0 at the shore rising towards +1 at the highest regional high.
        return clampUnit((double) (terrainY - seaLevel) / Math.max(1, continentHigh - seaLevel));
    }

    /**
     * Finds the regional heights this world actually reaches, so continentalness can use its whole
     * {@code -1..1} range instead of the middle of it.
     *
     * <p><b>The theoretical range is not the emitted one, and the difference cost us six biomes.</b>
     * Scaling against {@code deepseaLevel} and {@code landRange} assumes the terrain visits both
     * extremes, and it does not: {@link #regionalHeight} averages nine samples over ~200 blocks
     * precisely so the axis is smooth, and averaging pulls extremes toward the mean. Measured output was
     * {@code -0.78..0.54} where every other axis spans {@code -1..1} — and the self-test found six
     * TerraBlender biomes whose only unmet demand was continentalness. They ask for values our terrain
     * can shape but our <em>scaling</em> could not express.
     *
     * <p>So the ends are measured rather than assumed: sample the regional height over a wide
     * deterministic grid and take the 2nd/98th percentiles, which ignore a freak spike without
     * flattening the axis the way min/max would.
     *
     * <p><b>Sea level stays pinned at 0</b> and each side is scaled independently. Continentalness is
     * not merely an ordering — vanilla and modded biomes alike gate ocean against land on the sign, so
     * stretching across the whole span in one line would move the shoreline off zero and put ocean
     * biomes on dry ground. Two half-scales keep the meaning and still reach both ends.
     *
     * <p>Deterministic and seed-derived (the grid is fixed, the heights come from the seed), so two
     * worlds with the same seed calibrate identically — a world whose biomes depended on which chunk
     * was generated first would not be reproducible.
     */
    private void calibrateContinentalness() {
        if (continentCalibrated)
            return;
        synchronized (continentLock) {
            if (continentCalibrated)
                return;
            int[] heights = new int[CONTINENT_CALIBRATION_STEPS * CONTINENT_CALIBRATION_STEPS];
            int span = (int) Math.round(CONTINENT_CALIBRATION_SPAN * Math.max(0.1, settings.biomeScale));
            int step = Math.max(1, span * 2 / CONTINENT_CALIBRATION_STEPS);
            int i = 0;
            for (int gx = 0; gx < CONTINENT_CALIBRATION_STEPS; gx++)
                for (int gz = 0; gz < CONTINENT_CALIBRATION_STEPS; gz++)
                    heights[i++] = regionalHeight(-span + gx * step, -span + gz * step);
            Arrays.sort(heights);
            int low = heights[Math.max(0, heights.length * 2 / 100)];
            int high = heights[Math.min(heights.length - 1, heights.length * 98 / 100)];

            // A world with no ocean (or no hills) leaves that half with nothing to measure; fall back to
            // the theoretical end rather than dividing by a zero-width range.
            continentLow = low < seaLevel ? low : deepseaLevel;
            continentHigh = high > seaLevel ? high : seaLevel + landRange;
            continentCalibrated = true;
        }
    }

    /** Guards the one-time continentalness calibration; see {@link #calibrateContinentalness}. */
    private final Object continentLock = new Object();
    private volatile boolean continentCalibrated;
    /** Regional heights mapping to continentalness {@code -1} and {@code +1}. */
    private int continentLow;
    private int continentHigh;

    /** Calibration grid: {@value} points a side, over ±{@value #CONTINENT_CALIBRATION_SPAN} blocks. */
    private static final int CONTINENT_CALIBRATION_STEPS = 28;
    private static final int CONTINENT_CALIBRATION_SPAN = 6144;

    /**
     * Terrain height averaged over a wide window — the <em>regional</em> elevation, not this column's.
     *
     * <p><b>Continentalness must be smooth or it shreds the biome map.</b> Taken from the raw column
     * height it inherits every bump in CityWorld's terrain, so a climate lookup flips between parameter
     * cells every few blocks and modded biomes arrive as slivers a few blocks wide — measured at 22 of
     * 94 biomes under 0.1% of ground, with edge density up from 32% to 41%. Vanilla does not have this
     * problem because its continentalness *is* a smooth low-frequency noise and terrain is derived from
     * it; CityWorld runs the other way, so the smoothing has to be put back by hand.
     *
     * <p>Nine samples on a {@value #CONTINENT_SMOOTH}-block grid, so the window is about 200 blocks —
     * biome-region scale rather than hill scale. Called once per column and cached by
     * {@code CityWorldBiomeLookup}, so the extra noise calls do not land per quart.
     */
    private int regionalHeight(int x, int z) {
        int total = 0;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                total += getNaturalBlockY(x + dx * continentSmooth(), z + dz * continentSmooth());
        return total / 9;
    }

    /** Half-width of the continentalness smoothing window; see {@link #regionalHeight}. */
    private static final int CONTINENT_SMOOTH = 96;

    /** The smoothing window scales with biome size, or big biomes would keep small-scale coastlines. */
    private int continentSmooth() {
        return Math.max(16, (int) Math.round(CONTINENT_SMOOTH * Math.max(0.1, settings.biomeScale)));
    }

    /** Clamp to vanilla's {@code -1..1} climate range. */
    private static double clampUnit(double noise) {
        return Math.max(-1.0, Math.min(1.0, noise));
    }

    private static double climate01(double noise) {
        return Math.max(0.0, Math.min(1.0, (noise + 1.0) / 2.0));
    }

    /**
     * The badlands terracotta colour at a block — the seeded band table indexed by elevation, nudged by
     * a gentle low-frequency offset so the stripes wander a little (as vanilla's mesas do) rather than
     * ringing the world dead level. Continuous across columns: a given elevation is the same colour
     * everywhere bar the wander.
     */
    public me.daddychurchill.CityWorld.compat.Material badlandsBandAt(int x, int y, int z) {
        int offset = (int) Math.round(badlandsOffsetShape.noise(x, z, 0.5, 0.8) * 1.5); // very gentle wander
        return badlandsBands[Math.floorMod(y + offset, badlandsBands.length)];
    }

    /**
     * The badlands <em>surface</em> block: red sand skims the high spots of a surface noise (like the
     * plateau tops of a vanilla mesa) while the rest shows the bare terracotta band for its elevation, so
     * a smooth slope reads as stripes instead of a solid red-sand skin.
     */
    public me.daddychurchill.CityWorld.compat.Material badlandsSurfaceAt(int x, int y, int z) {
        if (badlandsOffsetShape.noise(x + 4096, z - 4096, 0.5, 0.8) > 0.35)
            return me.daddychurchill.CityWorld.compat.Material.RED_SAND;
        return badlandsBandAt(x, y, z);
    }

    // Mesa band table. Our terrain is far bumpier than a vanilla mesa, so thin bands read as colour
    // speckle (every little step lands in a different band). Instead: bold 3-6 block bands cycling an
    // orange-dominant palette with clear accents, so bumps within a few blocks share a colour and the
    // surface shows coherent stripe zones. Seeded off the world for determinism.
    private static me.daddychurchill.CityWorld.compat.Material[] buildBadlandsBands(long seed) {
        java.util.Random r = new java.util.Random(seed);
        me.daddychurchill.CityWorld.compat.Material[] palette = {
                me.daddychurchill.CityWorld.compat.Material.TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.ORANGE_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.BROWN_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.YELLOW_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.ORANGE_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.RED_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.WHITE_TERRACOTTA,
                me.daddychurchill.CityWorld.compat.Material.LIGHT_GRAY_TERRACOTTA };
        var bands = new me.daddychurchill.CityWorld.compat.Material[64];
        int idx = 0;
        int p = r.nextInt(palette.length);
        while (idx < bands.length) {
            me.daddychurchill.CityWorld.compat.Material colour = palette[p % palette.length];
            int thick = 3 + r.nextInt(4); // 3-6 blocks — bold
            for (int j = 0; j < thick && idx < bands.length; j++)
                bands[idx++] = colour;
            p++;
        }
        return bands;
    }

    /**
     * Replaces {@code getWorld().getMaxHeight()} <em>for terrain scaling only</em> — it feeds
     * {@code landRange}, which sets how tall mountains get. Kept at upstream's 256 so terrain keeps
     * its original shape; the world's actual ceiling is {@link #worldMaxY}.
     */
    public int getTerrainCeiling() {
        return terrainCeiling;
    }

    /** Replaces {@code getWorld().getSeaLevel()}. */
    public int getWorldSeaLevel() {
        return worldSeaLevel;
    }

    /**
     * What this world is written in ({@code naming.language}): the words on its signs and the lists its names come
     * from. Asked each time, not kept: the files are read when the server starts, which a generator may come before.
     */
    public me.daddychurchill.CityWorld.Support.WorldText text() {
        return me.daddychurchill.CityWorld.worldgen.WorldLanguages.text(settings.language);
    }

    public CityWorldSettings getSettings() {
        return settings;
    }

    private int deltaSeed = 0;

    /**
     * A seed derived from the world seed, distinct per caller. Each provider gets its own so their
     * noise fields don't correlate. Carried over verbatim — including the fact that it depends on
     * <em>call order</em>, which is why the constructor above builds the stack in the original's
     * order and why it must stay single-threaded.
     */
    private long getRelatedSeed() {
        deltaSeed++;
        return worldSeed + deltaSeed;
    }

    /** Whether the sky column should be actively cleared/filled during generation. */
    public boolean clearAtmosphere() {
        return shapeProvider.clearAtmosphere(this);
    }

    /** The block to fill the atmosphere with at a given Y (air for normal worlds). */
    public Material findAtmosphereMaterialAt(int blockY) {
        return shapeProvider.findAtmosphereMaterialAt(this, blockY);
    }

    /** The terrain height before rivers carve it: climate sampling, which reaches far and needs no river. */
    public int getNaturalBlockY(int blockX, int blockZ) {
        return shapeProvider.findNaturalBlockY(this, blockX, blockZ);
    }

    /** The terrain height at a position, without generating anything there. */
    public int getFarBlockY(int blockX, int blockZ) {
        return shapeProvider.findBlockY(this, blockX, blockZ);
    }

    // --- the platmap collection ----------------------------------------------------------------

    /**
     * The city plans, one per {@link PlatMap#Width}² block of chunks, built on demand.
     *
     * <p><b>Concurrent by necessity.</b> Upstream used a {@code Hashtable} with a get-then-put,
     * which is not atomic — two threads that miss together both build a PlatMap and one silently
     * wins. Bukkit generated chunks on one thread so it never happened; the modern pipeline does
     * not, so this is a {@code ConcurrentHashMap} and {@link #getPlatMap} uses
     * {@code computeIfAbsent}, which builds exactly once per key however many threads ask at once.
     */
    private final ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<PlatMap>> platmaps =
            new ConcurrentHashMap<>();

    /**
     * The platmap holding this chunk ONLY if it is already planned — never plans, never waits. Null while nobody has
     * asked for it, while another thread is still planning it, or if its plan failed. For a caller that cannot
     * afford to plan on its thread: a mod's spawn rule on the server thread, which asked {@link #getPlatMap} four
     * times per zombie and planned cold platmaps on every one (the ZARP audit, 2026-11-02). Plans are not saved, so
     * after a restart nothing is planned until something generates or asks — pair this with
     * {@link #planPlatMapAsync} to warm what the caller will want next.
     */
    public PlatMap peekPlatMap(int chunkX, int chunkZ) {
        Long platkey = ((long) calcOrigin(chunkX) * (long) Integer.MAX_VALUE + (long) calcOrigin(chunkZ));
        java.util.concurrent.CompletableFuture<PlatMap> f = platmaps.get(platkey);
        return f != null && f.isDone() && !f.isCompletedExceptionally() ? f.getNow(null) : null;
    }

    /**
     * Plans the platmap holding this chunk on a planner thread (or returns the plan in flight / already made):
     * the non-blocking way to warm a platmap for {@link #peekPlatMap}. The future completes on a daemon thread;
     * hop back to the server thread before touching the level.
     */
    public java.util.concurrent.CompletableFuture<PlatMap> planPlatMapAsync(int chunkX, int chunkZ) {
        Long platkey = ((long) calcOrigin(chunkX) * (long) Integer.MAX_VALUE + (long) calcOrigin(chunkZ));
        java.util.concurrent.CompletableFuture<PlatMap> f = platmaps.get(platkey);
        if (f != null)
            return f;
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> getPlatMap(chunkX, chunkZ),
                me.daddychurchill.CityWorld.Support.Planners.POOL);
    }

    public PlatMap getPlatMap(int chunkX, int chunkZ) {

        // find the origin for the plat
        int platX = calcOrigin(chunkX);
        int platZ = calcOrigin(chunkZ);

        // calculate the plat's key
        Long platkey = ((long) platX * (long) Integer.MAX_VALUE + (long) platZ);

        // Build-once, however many threads race here: the first thread to claim the key plans it,
        // everyone else joins that thread's future. The plan is built OUTSIDE the map's lock, and
        // that is deliberate. It used to run inside computeIfAbsent, i.e. under the per-bin lock,
        // and a slow plan there stalled threads that wanted OTHER platmaps -- on the owner's machine
        // a 71 s plan of platmap 0,160 held a worker planning 20,190 for 62 s, and the server thread
        // with it ("Running 77951ms behind"). A ConcurrentHashMap resize has to lock every bin, so
        // one long mapping function can stall every other writer, not just the ones sharing a bin.
        java.util.concurrent.CompletableFuture<PlatMap> mine = new java.util.concurrent.CompletableFuture<>();
        java.util.concurrent.CompletableFuture<PlatMap> claimed = platmaps.putIfAbsent(platkey, mine);
        if (claimed != null)
            return me.daddychurchill.CityWorld.worldgen.Waiting.join(claimed); // never join() here: see Waiting
        try {
            PlatMap built = new PlatMap(this, shapeProvider, platX, platZ);
            mine.complete(built);
            return built;
        } catch (RuntimeException | Error e) {
            // let the next asker try again rather than joining a failure forever
            platmaps.remove(platkey, mine);
            mine.completeExceptionally(e);
            throw e;
        }
    }

    // Supporting code used by getPlatMap
    private int calcOrigin(int i) {
        if (i >= 0) {
            return i / PlatMap.Width * PlatMap.Width;
        } else {
            return -((Math.abs(i + 1) / PlatMap.Width * PlatMap.Width) + PlatMap.Width);
        }
    }

    /**
     * Forget the plan of the platmap holding this chunk, so the next asker plans it afresh. Only for a change to
     * what the plan is GIVEN (a reserved site) made before any of its chunks generate — a platmap re-planned
     * after its chunks exist would disagree with them.
     */
    public void forgetPlatMap(int chunkX, int chunkZ) {
        int platX = calcOrigin(chunkX);
        int platZ = calcOrigin(chunkZ);
        platmaps.remove((long) platX * (long) Integer.MAX_VALUE + (long) platZ);
        // what was memoised FROM that plan goes with it
        wildPlatmaps.remove(((long) platX << 32) ^ (platZ & 0xFFFFFFFFL));
        me.daddychurchill.CityWorld.Support.Subway.forget(this);
    }

    /** How many platmaps have been planned — diagnostics only. */
    public int getPlatMapCount() {
        return platmaps.size();
    }

    /**
     * A fresh identity for a lot, used to decide which lots are connected to which.
     *
     * <p><b>Deliberately not upstream's implementation, and it has to be.</b> Upstream drew this
     * from one shared, mutable RNG ({@code connectionKeyGen.getRandomLong()}), so the value a lot
     * received depended on how many lots had been created before it. Under Bukkit's single-threaded
     * generation that was reproducible; under the modern pipeline platmaps are planned concurrently
     * and in arbitrary order, so the same seed would produce a different world every run — and the
     * RNG itself would be raced.
     *
     * <p>Only <em>equality</em> of these keys is ever tested ({@code ConnectedLot.isConnected}), so
     * deriving them from the lot's position preserves the meaning exactly — every lot still starts
     * with its own distinct key, and {@code makeConnected} still propagates a neighbour's — while
     * making it order-independent and reproducible.
     */
    public long getConnectionKey(int chunkX, int chunkZ) {
        return new Odds(worldSeed + ((long) chunkX << 32 ^ chunkZ)).getRandomLong();
    }

    /**
     * The demolition tool bound to the chunk currently being decorated.
     *
     * <p><b>Thread-local, and it has to be.</b> This generator is one shared per-world context, but
     * decoration runs concurrently on chunk-generation workers, each with its own live
     * {@code WorldGenLevel} and each in the middle of one chunk. Upstream kept a single shared
     * {@code decayBlocks} with a single mutable {@code Odds} — reproducible only because Bukkit
     * generated one chunk at a time. Under the modern pipeline that field would be raced and its RNG
     * order non-deterministic. A thread-local, re-seeded per chunk from the chunk position (the same
     * order-independent trick {@link #getConnectionKey} uses), keeps every worker's demolition on its
     * own level and reproducible regardless of scheduling.
     */
    private final ThreadLocal<WorldBlocks> decayBlocks = new ThreadLocal<>();

    /**
     * Binds {@link #decayBlocks} to the chunk about to be decorated. Call from the decoration pass
     * before running the lots, and pair with {@link #endDecoration()} in a {@code finally}.
     */
    public void beginDecoration(LevelAccessor level, ChunkPos pos) {
        Odds odds = new Odds(worldSeed + ((long) pos.x() << 32 ^ pos.z()));
        decayBlocks.set(new WorldBlocks(this, level, odds, pos));
    }

    /** Releases this thread's demolition tool once the chunk's decoration is done. */
    public void endDecoration() {
        decayBlocks.remove();
    }

    /**
     * Clears a region — used when a lot decides to demolish what is under it. Delegates to the
     * thread-local {@link WorldBlocks} bound by {@link #beginDecoration}; a no-op if called outside
     * the decoration pass (e.g. a plan-only sweep with no live level).
     */
    public void destroyWithin(int x1, int x2, int y1, int y2, int z1, int z2) {
        destroyWithin(x1, x2, y1, y2, z1, z2, buildingDecayIntensity());
    }

    /**
     * Overload with an explicit demolition-<em>intensity</em> scalar — building lots pass
     * {@code buildingDecayIntensity}, roads pass {@code roadDecayIntensity}. It scales the number and size
     * of the collapse holes. Burning debris is gated on both {@code includeFires} and {@code includeDecayedFires}
     * and sprinkled at the tunable {@code oddsOfDecayFire}.
     */
    public void destroyWithin(int x1, int x2, int y1, int y2, int z1, int z2, double intensity) {
        destroyWithin(x1, x2, y1, y2, z1, z2, intensity, true);
    }

    /** As above but a caller can force fire OFF regardless of the world's decay-fire setting — for a ruin
     *  that weathered rather than burned (the old ex-castle). */
    public void destroyWithin(int x1, int x2, int y1, int y2, int z1, int z2, double intensity, boolean allowFire) {
        WorldBlocks blocks = decayBlocks.get();
        if (blocks != null)
            blocks.destroyWithin(x1, x2, y1, y2, z1, z2, allowFire && decayFire(), getSettings().oddsOfDecayFire,
                    intensity);
    }

    /** The holes in a thing that stands by itself: {@code decay.freestanding}'s share of what a building has (8.2). */
    public void destroyFreestanding(int x1, int x2, int y1, int y2, int z1, int z2, double share) {
        WorldBlocks blocks = decayBlocks.get();
        if (blocks != null)
            blocks.destroyWithin(x1, x2, y1, y2, z1, z2, decayFire(), getSettings().oddsOfDecayFire,
                    buildingDecayIntensity(), share);
    }

    /**
     * Blows a rough sphere out of the world — how the unfinished/decayed styles chew holes in
     * things. Delegates like {@link #destroyWithin}; a no-op outside the decoration pass.
     */
    public void destroyArea(int x, int y, int z, int radius) {
        destroyArea(x, y, z, radius, buildingDecayIntensity());
    }

    /** Overload that scales the blast {@code radius} by an intensity scalar (set-pieces are buildings). */
    public void destroyArea(int x, int y, int z, int radius, double intensity) {
        WorldBlocks blocks = decayBlocks.get();
        if (blocks != null)
            blocks.destroyArea(x, y, z, Math.max(1, (int) Math.round(radius * intensity)), decayFire(),
                    getSettings().oddsOfDecayFire);
    }

    /** Burning demolition debris only when the world both keeps fires AND keeps decay-fires (campfires can
     *  stay while burning rubble is off — APOCALYPSE does exactly that, unless its settings name the odds). */
    private boolean decayFire() {
        if (ruinedInAnotherStyle(drawingZone())
                && getSettings().oddsOfDecayFire == me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay.DEFAULT_ODDS_OF_DECAY_FIRE)
            return false; // as an Apocalypse: its ruins weathered, they are not burning
        return getSettings().includeFires && getSettings().includeDecayedFires;
    }

    /**
     * {@link #isApocalypseStyle()} for a chunk, for what is decided while a platmap is planned and no district is
     * being drawn (a mall's dead lights).
     */
    public boolean isApocalypseAt(int chunkX, int chunkZ) {
        Zone zone = zoneAt(chunkX, chunkZ);
        if (zone != Zone.WORLD)
            return zone == Zone.RUINED && isModernStyle();
        return worldStyle == WorldStyle.APOCALYPSE && !getSettings().pristine;
    }

    /**
     * Whether the wild hills hold vaults ({@code decay.vaults}). Left unset: in an APOCALYPSE, as ever, and in a
     * modern world that has ruined zones (it has an apocalypse in it, and a vault lies under wild land, which is
     * nobody's zone). A plan-time answer for the whole world: a vault spreads through a region of platmaps.
     * Bunkers must be on either way ({@code NatureContext}).
     */
    public boolean hasVaults() {
        return getSettings().vaults.orElseGet(() -> worldStyle == WorldStyle.APOCALYPSE
                || isModernStyle() && hasRuinedZones());
    }

    /**
     * Whether buildings' cellars hide zombie spawners where this thread is drawing ({@code decay.hiddenSpawners}).
     * Left unset: as an Apocalypse does (by zone, {@link #isApocalypseStyle()}). Never in a pristine twin.
     */
    public boolean hidesSpawners() {
        return getSettings().hiddenSpawners.map(set -> set && !getSettings().pristine).orElseGet(this::isApocalypseStyle);
    }

    /**
     * A ruined zone ({@code zones}) of a world whose style is not APOCALYPSE. That style sets its own decay
     * (gentle, no burning rubble, some roads whole); such a world's settings are another style's, made for a
     * world where decay is off or total. So its ruined zones decay as an Apocalypse does, wherever the world has
     * left the setting at its default: a value the world set is kept.
     */
    private boolean ruinedInAnotherStyle(Zone zone) {
        return zone == Zone.RUINED && worldStyle != WorldStyle.APOCALYPSE;
    }

    /** {@link #buildingDecayIntensity()} of a chunk, for what is drawn with no district on the thread (a railway, 8.2). */
    public double buildingDecayIntensityAt(int chunkX, int chunkZ) {
        double set = getSettings().buildingDecayIntensity;
        return ruinedInAnotherStyle(zoneAt(chunkX, chunkZ))
                && set == me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                        ? CityWorldSettings.APOCALYPSE_BUILDING_DECAY : set;
    }

    /** {@link #roadDecayIntensity()} of a chunk (8.2). */
    public double roadDecayIntensityAt(int chunkX, int chunkZ) {
        double set = getSettings().roadDecayIntensity;
        return ruinedInAnotherStyle(zoneAt(chunkX, chunkZ))
                && set == me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                        ? CityWorldSettings.APOCALYPSE_ROAD_DECAY : set;
    }

    /** How hard buildings decay where this thread is drawing ({@code decay.buildingIntensity}; by zone, above). */
    public double buildingDecayIntensity() {
        double set = getSettings().buildingDecayIntensity;
        return ruinedInAnotherStyle(drawingZone())
                && set == me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                        ? CityWorldSettings.APOCALYPSE_BUILDING_DECAY : set;
    }

    /** How hard roads decay where this thread is drawing ({@code decay.roadIntensity}; by zone, above). */
    public double roadDecayIntensity() {
        double set = getSettings().roadDecayIntensity;
        return ruinedInAnotherStyle(drawingZone())
                && set == me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                        ? CityWorldSettings.APOCALYPSE_ROAD_DECAY : set;
    }

    /** The share of a chunk's roads that stay whole ({@code decay.oddsOfPristineRoad}; by zone, above). */
    public double oddsOfPristineRoadAt(int chunkX, int chunkZ) {
        double set = getSettings().oddsOfPristineRoad;
        return set == 0.0 && ruinedInAnotherStyle(zoneAt(chunkX, chunkZ)) ? CityWorldSettings.APOCALYPSE_PRISTINE_ROADS
                : set;
    }

    /**
     * Diagnostic logging, used throughout the generator (mostly from commented-out tracing that the
     * port preserves). The original routed this through the Bukkit plugin's logger; here it goes to
     * the mod's log at debug level, so leftover tracing stays silent unless it is asked for.
     */
    public void reportFormatted(String format, Object... objects) {
        LOGGER.debug(String.format(format, objects));
    }

    /**
     * Announces a landmark's location — always to the log at debug; in chat only when the world's
     * {@code broadcastSpecialPlaces} setting is on <em>and</em> {@code kind} is in its
     * {@code announcedLandmarks} list (the genuine rares by default — see
     * {@code CityWorldSettingsData.World#DEFAULT_ANNOUNCED}). Chat goes to the players in the world
     * the landmark generated in, not the whole server.
     */
    public void reportLocation(String kind, String title, AbstractBlocks chunk) {
        reportLocation(kind, title, chunk, 1, 1);
    }

    /**
     * Reports a landmark that occupies {@code spanX} × {@code spanZ} chunks starting at
     * {@code chunk}'s own — and reports it from the <em>middle</em> of that footprint.
     *
     * <p>Landmarks announce from one designated chunk (the north-west one), so taking that chunk's
     * origin put a map marker on the top-left corner of the building, which for a hospital campus or
     * a large schematic is a pin in the car park. Centring costs one line and puts it on the
     * building. A single-chunk landmark centres on its chunk rather than its corner, which is the
     * same improvement eight blocks smaller.
     */
    public void reportLocation(String kind, String title, AbstractBlocks chunk, int spanX, int spanZ) {
        ServerLevelAccessor level = chunk instanceof RealBlocks real ? real.getServerLevel() : null;
        reportLocation(kind, title, level, chunk.getOriginX() + Math.max(1, spanX) * 8,
                chunk.getOriginZ() + Math.max(1, spanZ) * 8);
    }

    public void reportLocation(String kind, String title, ServerLevelAccessor level, int x, int z) {
        LOGGER.debug("{} placed near {}, {}", title, x, z);
        if (getSettings().announcedLandmarks.contains(kind)) {
            // the landmark's name is the world's, like a sign's: the chat line and the map marker say the same
            String named = text().phrase("landmark", title);
            if (getSettings().broadcastSpecialPlaces)
                broadcastLocation(level, named, x, z);
            // Map mods get the same curated list, but independently of the chat switch: a marker on
            // the map is not the interruption a chat line is, so it is worth having with announces off.
            markLocation(kind, named, level, x, z);
        }
    }

    /**
     * Offers the landmark to any installed map mod (see {@link me.daddychurchill.CityWorld.api.MapMarkers}).
     * Nothing here touches a map mod's classes, so this costs one boolean when none is installed.
     * Y is street level — the datum the city is laid out around, and a sane place for a marker given
     * the real surface height isn't known without generating the chunk.
     */
    private void markLocation(String kind, String title, ServerLevelAccessor level, int x, int z) {
        if (level == null || !MapMarkers.hasListeners())
            return;
        MapMarkers.landmark(new MapMarkers.Landmark(level.getLevel().dimension(), kind, title, x, streetLevel, z));
    }

    /**
     * Chat-announce a landmark to the generating world's own players. Called from the worldgen
     * workers, so it hops to the server thread before touching the player list. A null {@code level}
     * (a plan-only sweep with no live world) simply skips the chat — the debug log above still fired.
     */
    private void broadcastLocation(ServerLevelAccessor level, String title, int x, int z) {
        if (level == null)
            return;
        ServerLevel world = level.getLevel();
        Component message = me.daddychurchill.CityWorld.Support.Say.tr("%s generated near %s, %s", title, x, z)
                .withStyle(ChatFormatting.GRAY);
        world.getServer().execute(() -> {
            for (ServerPlayer player : world.players())
                player.sendSystemMessage(message);
        });
    }

    public void reportMessage(String message) {
        LOGGER.debug(message);
    }

    /**
     * The generator's habit of swallowing exceptions and carrying on, preserved. Worth knowing when
     * a chunk comes out wrong: the original reports and continues rather than failing the chunk.
     */
    public void reportException(String message, Exception e) {
        LOGGER.error(message, e);
    }
}
