package me.daddychurchill.CityWorld.worldgen;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldSettings.SubSurfaceStyle;
import me.daddychurchill.CityWorld.Plugins.TreeProvider.TreeStyle;
import me.daddychurchill.CityWorld.Support.Odds;

/**
 * The per-world CityWorld settings, as a codec'd datapack-registry element.
 *
 * <p><b>This is the P7 answer to "per-world config in a per-instance mod" (PORTING.md top risk
 * #4).</b> Upstream {@code CityWorldSettings} parsed ~100 knobs out of each world's YAML; NeoForge's
 * {@code ForgeConfigSpec} is per-<em>instance</em>, so it cannot express "this world crazy, that world
 * plain". A datapack registry can: entries live at
 * {@code data/<namespace>/cityworld/world_settings/<name>.json}, they are pure data, and a server op
 * can ship a different set per save. The generator references one by holder (see
 * {@code CityWorldChunkGenerator}); different dimensions may point at different profiles.
 *
 * <p>Every field is {@code optionalFieldOf(default)}, so a JSON only lists what it overrides and a
 * bare <code>{}</code> is a full upstream-default world. The groups mirror upstream's YAML sections
 * — and keep each {@link RecordCodecBuilder} group under its 16-field ceiling. {@link #DEFAULT} is
 * the compiled upstream default, used when a generator carries no settings holder (existing worlds,
 * probes, tests).
 *
 * <p>The naming and mob lists (upstream's {@code VillagerGivenNames}, {@code Entities_For_*}, …) ride
 * in the {@link Naming} and {@link Mobs} groups. Each list defaults to <em>empty</em>, which means
 * "keep the compiled defaults" — the hundreds of hardcoded names in {@code OdonymProvider_Normal} and
 * the weighted bags in {@code SpawnProvider} — exactly upstream's "take the list if configured, else
 * keep the hardcoded one" fallback. So a server op writes only the lists they want to personalise
 * ("Christine Johnson on Elm Street" becomes <em>your</em> names), and they're kept out of the
 * bundled {@code default.json} to keep that readable.
 *
 * <p>{@link me.daddychurchill.CityWorld.CityWorldSettings#applyData} copies these onto its runtime
 * fields <em>before</em> the world-style validation and range-flag derivation, so a style's
 * "THIS MUST BE SET" invariants and the per-dimension {@code decayed} override still win — exactly
 * the ordering upstream used.
 */
public record CityWorldSettingsData(
        Features features,
        Terrain terrain,
        Spawns spawns,
        Treasures treasures,
        World world,
        Radius radius,
        Naming naming,
        Mobs mobs,
        Overgrowth overgrowth,
        Shops shops,
        Decay decay,
        Caves caves,
        Subways subways,
        Structures structures,
        Cities cities,
        Roads roads,
        java.util.Map<String, java.util.Map<String, String>> addons,
        Zones zones) {

    /**
     * Before {@code addons} (7.5): another mod's settings, {@code "addons": {"<mod id>": {"<key>": "<value>"}}}, written
     * by its rows on the Customize screen and read by it ({@code CitySettlements.Land#addon}). None here.
     */
    public CityWorldSettingsData(Features features, Terrain terrain, Spawns spawns, Treasures treasures, World world,
            Radius radius, Naming naming, Mobs mobs, Overgrowth overgrowth, Shops shops, Decay decay, Caves caves,
            Subways subways, Structures structures, Cities cities, Roads roads) {
        this(features, terrain, spawns, treasures, world, radius, naming, mobs, overgrowth, shops, decay, caves, subways,
                structures, cities, roads, java.util.Map.of(), Zones.DEFAULT);
    }

    /** These settings with another add-on's settings map (the Customize screen's add-on rows). */
    public CityWorldSettingsData withAddons(java.util.Map<String, java.util.Map<String, String>> chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, structures, cities, roads, chosen, zones);
    }

    /** These settings with another structure choice (the Customize screen's Structures page). */
    public CityWorldSettingsData withStructures(Structures chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, chosen, cities, roads, addons, zones);
    }

    /**
     * A twin's settings: its source's (so both plan the same city, street for street, names and all) with the parts
     * that describe the world's state, not its layout, taken from the twin's own entry: whether the lights work, the
     * overgrowth, and which mobs the spawners hold. ZARP's pre-apocalypse city read the ruin's lights-off (owner,
     * 2026-10-22). None of these feeds the plan: lights pick a block, the others decorate a drawn chunk.
     */
    public CityWorldSettingsData withStateOf(CityWorldSettingsData own) {
        Terrain t = terrain;
        Terrain lit = new Terrain(t.includeCaves(), t.includeLavaFields(), t.includeSeas(), t.includeMountains(),
                t.includeOres(), t.includeBones(), t.includeFires(), t.includeAbovegroundFluids(),
                t.includeUndergroundFluids(), own.terrain().includeWorkingLights(), t.includeDecayedRoads(),
                t.includeDecayedBuildings(), t.includeDecayedNature(), t.oddsOfPristineBuilding(), t.windingCaves(),
                t.largeCaverns());
        return new CityWorldSettingsData(features, lit, spawns, treasures, world, radius, naming, own.mobs(),
                own.overgrowth(), shops, decay, caves, subways, structures, cities, roads, addons, zones);
    }

    /** These settings with other zones (the self-test's zoned worlds). */
    public CityWorldSettingsData withZones(Zones chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, structures, cities, roads, addons, chosen);
    }

    /** These settings with another {@code naming} group (the Customize screen's language; the self-test's). */
    public CityWorldSettingsData withNaming(Naming chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, chosen, mobs,
                overgrowth, shops, decay, caves, subways, structures, cities, roads, addons, zones);
    }

    /** These settings with another {@code decay} group. */
    public CityWorldSettingsData withDecay(Decay chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, chosen, caves, subways, structures, cities, roads, addons, zones);
    }

    /** These settings with another {@code roads} group (the self-test's world with railways). */
    public CityWorldSettingsData withRoads(Roads chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, structures, cities, chosen, addons, zones);
    }

    /** These settings with another land choice (the Customize screen keeps it across a style change). */
    public CityWorldSettingsData withCities(Cities chosen) {
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, structures, chosen, roads, addons, zones);
    }

    /** 1875000 chunks — the modern world-format radius ceiling (30,000,000 blocks / 16). */
    public static final int MAX_RADIUS = 30000000 / 16;

    public static final CityWorldSettingsData DEFAULT = new CityWorldSettingsData(
            Features.DEFAULT, Terrain.DEFAULT, Spawns.DEFAULT, Treasures.DEFAULT, World.DEFAULT, Radius.DEFAULT,
            Naming.DEFAULT, Mobs.DEFAULT, Overgrowth.DEFAULT, Shops.DEFAULT, Decay.DEFAULT, Caves.DEFAULT,
            Subways.DEFAULT, Structures.DEFAULT, Cities.DEFAULT, Roads.DEFAULT);

    /** The last of the top-level fields, grouped to stay under RecordCodecBuilder's sixteen. */
    private record Tail(Roads roads, java.util.Map<String, java.util.Map<String, String>> addons, Zones zones) {
    }

    private static final com.mojang.serialization.MapCodec<Tail> TAIL = RecordCodecBuilder.mapCodec(i -> i.group(
            Roads.CODEC.optionalFieldOf("roads", Roads.DEFAULT).forGetter(Tail::roads),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING))
                    .optionalFieldOf("addons", java.util.Map.of()).forGetter(Tail::addons),
            Zones.CODEC.optionalFieldOf("zones", Zones.DEFAULT).forGetter(Tail::zones)
    ).apply(i, Tail::new));

    public static final Codec<CityWorldSettingsData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Features.CODEC.optionalFieldOf("features", Features.DEFAULT).forGetter(CityWorldSettingsData::features),
            Terrain.CODEC.optionalFieldOf("terrain", Terrain.DEFAULT).forGetter(CityWorldSettingsData::terrain),
            Spawns.CODEC.optionalFieldOf("spawns", Spawns.DEFAULT).forGetter(CityWorldSettingsData::spawns),
            Treasures.CODEC.optionalFieldOf("treasures", Treasures.DEFAULT).forGetter(CityWorldSettingsData::treasures),
            World.CODEC.optionalFieldOf("world", World.DEFAULT).forGetter(CityWorldSettingsData::world),
            Radius.CODEC.optionalFieldOf("radius", Radius.DEFAULT).forGetter(CityWorldSettingsData::radius),
            Naming.CODEC.optionalFieldOf("naming", Naming.DEFAULT).forGetter(CityWorldSettingsData::naming),
            Mobs.CODEC.optionalFieldOf("mobs", Mobs.DEFAULT).forGetter(CityWorldSettingsData::mobs),
            Overgrowth.CODEC.optionalFieldOf("overgrowth", Overgrowth.DEFAULT).forGetter(CityWorldSettingsData::overgrowth),
            Shops.CODEC.optionalFieldOf("shops", Shops.DEFAULT).forGetter(CityWorldSettingsData::shops),
            Decay.CODEC.optionalFieldOf("decay", Decay.DEFAULT).forGetter(CityWorldSettingsData::decay),
            Caves.CODEC.optionalFieldOf("caves", Caves.DEFAULT).forGetter(CityWorldSettingsData::caves),
            Subways.CODEC.optionalFieldOf("subways", Subways.DEFAULT).forGetter(CityWorldSettingsData::subways),
            Structures.CODEC.optionalFieldOf("structures", Structures.DEFAULT).forGetter(CityWorldSettingsData::structures),
            Cities.CODEC.optionalFieldOf("cities", Cities.DEFAULT).forGetter(CityWorldSettingsData::cities),
            // ⚠ sixteen fields: the top-level codec is at RecordCodecBuilder's cap, so the last one is a group of its
            // own (still flat in the JSON: "roads", "addons" and "zones" sit beside the rest)
            TAIL.forGetter(d -> new Tail(d.roads(), d.addons(), d.zones()))
    ).apply(i, (f, t, sp, tr, w, ra, na, mo, ov, sh, de, ca, su, st, ci, tail) -> new CityWorldSettingsData(f, t, sp, tr, w,
            ra, na, mo, ov, sh, de, ca, su, st, ci, tail.roads(), tail.addons(), tail.zones())));

    // --- what gets built ----------------------------------------------------------------------

    /** Which structures the planner is allowed to place. Mirrors upstream's first YAML block. */
    public record Features(
            boolean includeRoads,
            boolean includeRoundabouts,
            boolean includeSewers,
            boolean includeCisterns,
            boolean includeBasements,
            boolean includeMines,
            boolean includeBunkers,
            boolean includeBuildings,
            boolean includeHouses,
            boolean includeFarms,
            boolean includeMunicipalities,
            boolean includeIndustrialSectors,
            boolean includeAirborneStructures,
            boolean includeBuildingInteriors,
            boolean includeSchematics,
            boolean includeNamedRoads) {

        public static final Features DEFAULT = new Features(
                true, true, true, true, true, true, true, true, true, true, true, true, true, true, false, true);

        public static final Codec<Features> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("includeRoads", true).forGetter(Features::includeRoads),
                Codec.BOOL.optionalFieldOf("includeRoundabouts", true).forGetter(Features::includeRoundabouts),
                Codec.BOOL.optionalFieldOf("includeSewers", true).forGetter(Features::includeSewers),
                Codec.BOOL.optionalFieldOf("includeCisterns", true).forGetter(Features::includeCisterns),
                Codec.BOOL.optionalFieldOf("includeBasements", true).forGetter(Features::includeBasements),
                Codec.BOOL.optionalFieldOf("includeMines", true).forGetter(Features::includeMines),
                Codec.BOOL.optionalFieldOf("includeBunkers", true).forGetter(Features::includeBunkers),
                Codec.BOOL.optionalFieldOf("includeBuildings", true).forGetter(Features::includeBuildings),
                Codec.BOOL.optionalFieldOf("includeHouses", true).forGetter(Features::includeHouses),
                Codec.BOOL.optionalFieldOf("includeFarms", true).forGetter(Features::includeFarms),
                Codec.BOOL.optionalFieldOf("includeMunicipalities", true).forGetter(Features::includeMunicipalities),
                Codec.BOOL.optionalFieldOf("includeIndustrialSectors", true).forGetter(Features::includeIndustrialSectors),
                Codec.BOOL.optionalFieldOf("includeAirborneStructures", true).forGetter(Features::includeAirborneStructures),
                Codec.BOOL.optionalFieldOf("includeBuildingInteriors", true).forGetter(Features::includeBuildingInteriors),
                Codec.BOOL.optionalFieldOf("includeSchematics", false).forGetter(Features::includeSchematics),
                Codec.BOOL.optionalFieldOf("includeNamedRoads", true).forGetter(Features::includeNamedRoads)
        ).apply(i, Features::new));
    }

    // --- the land itself, its fluids and decay -------------------------------------------------

    public record Terrain(
            boolean includeCaves,
            boolean includeLavaFields,
            boolean includeSeas,
            boolean includeMountains,
            boolean includeOres,
            boolean includeBones,
            boolean includeFires,
            boolean includeAbovegroundFluids,
            boolean includeUndergroundFluids,
            boolean includeWorkingLights,
            boolean includeDecayedRoads,
            boolean includeDecayedBuildings,
            boolean includeDecayedNature,
            double oddsOfPristineBuilding,
            boolean windingCaves,
            boolean largeCaverns) {

        /** Default pristine chance — tiny, so a spared building is a rare find even in a ruined world. */
        public static final double DEFAULT_ODDS_OF_PRISTINE = 0.0001; // 0.01%

        public static final Terrain DEFAULT = new Terrain(
                true, true, true, true, true, true, true, true, true, true, false, false, false,
                DEFAULT_ODDS_OF_PRISTINE, false, false);

        public static final Codec<Terrain> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("includeCaves", true).forGetter(Terrain::includeCaves),
                Codec.BOOL.optionalFieldOf("includeLavaFields", true).forGetter(Terrain::includeLavaFields),
                Codec.BOOL.optionalFieldOf("includeSeas", true).forGetter(Terrain::includeSeas),
                Codec.BOOL.optionalFieldOf("includeMountains", true).forGetter(Terrain::includeMountains),
                Codec.BOOL.optionalFieldOf("includeOres", true).forGetter(Terrain::includeOres),
                Codec.BOOL.optionalFieldOf("includeBones", true).forGetter(Terrain::includeBones),
                Codec.BOOL.optionalFieldOf("includeFires", true).forGetter(Terrain::includeFires),
                Codec.BOOL.optionalFieldOf("includeAbovegroundFluids", true).forGetter(Terrain::includeAbovegroundFluids),
                Codec.BOOL.optionalFieldOf("includeUndergroundFluids", true).forGetter(Terrain::includeUndergroundFluids),
                Codec.BOOL.optionalFieldOf("includeWorkingLights", true).forGetter(Terrain::includeWorkingLights),
                Codec.BOOL.optionalFieldOf("includeDecayedRoads", false).forGetter(Terrain::includeDecayedRoads),
                Codec.BOOL.optionalFieldOf("includeDecayedBuildings", false).forGetter(Terrain::includeDecayedBuildings),
                Codec.BOOL.optionalFieldOf("includeDecayedNature", false).forGetter(Terrain::includeDecayedNature),
                Codec.DOUBLE.optionalFieldOf("oddsOfPristineBuilding", DEFAULT_ODDS_OF_PRISTINE).forGetter(Terrain::oddsOfPristineBuilding),
                Codec.BOOL.optionalFieldOf("windingCaves", false).forGetter(Terrain::windingCaves),
                // sixteenth and last field this group can take: RecordCodecBuilder stops at 16
                Codec.BOOL.optionalFieldOf("largeCaverns", false).forGetter(Terrain::largeCaverns)
        ).apply(i, Terrain::new));
    }

    // --- nature reclaiming the built world (its own group; the knobs multiplied past Terrain's codec cap) ---

    /**
     * The overgrowth pass — moss, vines, leaf litter, small trees and underground dripstone draped over
     * buildings and roads after decay. {@code enabled} turns it on; {@code intensity} multiplies how much
     * (1.0 = default, higher = lusher); {@code capVines} finishes each outer wall-vine string with a glow
     * lichen so live vine growth can't lengthen it over time.
     */
    /**
     * The underground dials: how big a cavern a vanilla structure gets, and how the cave-biome patches
     * are shaped.
     *
     * <p>Which cave biomes exist at all is the datapack tag {@code #cityworld:cave_pool}, and which
     * vanilla structures generate is {@code #cityworld:allowed} — this group is the numbers those two
     * cannot express.
     *
     * @param structureCarveHalo   how far, horizontally, terrain is cleared past a BURIED structure's
     *                             pieces. Vanilla's beard kernel is radius 12 and tapers; this is the
     *                             equivalent for a generator that writes blocks rather than density.
     *                             Bigger means a roomier ancient city; too small and it reads as a row
     *                             of boxes rather than one cavern. It applies to a buried structure
     *                             only — one standing in the open gets no halo, because around
     *                             Cataclysm's acropolis 10 blocks of it chewed into a hillside.
     * @param structureCarveHaloUp the same, upward. Deliberately smaller — headroom, not a chimney.
     *                             Nothing is ever carved <em>below</em> a piece, because vanilla's beard
     *                             adds material there to hold the structure up.
     * @param surfaceMargin        how far below the terrain surface a cave patch starts, so a patch
     *                             cannot bleed into surface grass and foliage colour on a hillside.
     * @param patches              per-biome patch shaping. <b>Empty means the built-in defaults</b>;
     *                             listing any entry replaces the lot, so a pack can retune the whole
     *                             underground — or give a modded cave biome real geometry instead of
     *                             the fallback it gets from the tag alone.
     */
    public record Caves(int structureCarveHalo, int structureCarveHaloUp, int surfaceMargin,
            List<CavePatch> patches) {

        public static final int DEFAULT_CARVE_HALO = 10;
        public static final int DEFAULT_CARVE_HALO_UP = 6;
        public static final int DEFAULT_SURFACE_MARGIN = 8;

        public static final Caves DEFAULT = new Caves(DEFAULT_CARVE_HALO, DEFAULT_CARVE_HALO_UP,
                DEFAULT_SURFACE_MARGIN, List.of());

        public static final Codec<Caves> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("structureCarveHalo", DEFAULT_CARVE_HALO)
                        .forGetter(Caves::structureCarveHalo),
                Codec.INT.optionalFieldOf("structureCarveHaloUp", DEFAULT_CARVE_HALO_UP)
                        .forGetter(Caves::structureCarveHaloUp),
                Codec.INT.optionalFieldOf("surfaceMargin", DEFAULT_SURFACE_MARGIN)
                        .forGetter(Caves::surfaceMargin),
                CavePatch.CODEC.listOf().optionalFieldOf("patches", List.of()).forGetter(Caves::patches)
        ).apply(i, Caves::new));
    }

    /**
     * How one cave biome's patches are shaped. Order matters: the first entry whose cell matches owns
     * the column, so list the rarest and deepest first.
     *
     * @param biome   the biome id. It still has to be in {@code #cityworld:cave_pool} to appear at all —
     *                this only shapes it.
     * @param cell    cell size in blocks; bigger means bigger, further-apart patches
     * @param percent roughly what share of cells are this type, out of 100
     * @param minY    lowest block Y the patch applies at, inclusive
     * @param maxY    highest block Y the patch applies at, inclusive
     */
    public record CavePatch(String biome, int cell, int percent, int minY, int maxY) {

        public static final Codec<CavePatch> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("biome").forGetter(CavePatch::biome),
                Codec.INT.optionalFieldOf("cell", 96).forGetter(CavePatch::cell),
                Codec.INT.optionalFieldOf("percent", 5).forGetter(CavePatch::percent),
                Codec.INT.optionalFieldOf("minY", -60).forGetter(CavePatch::minY),
                Codec.INT.optionalFieldOf("maxY", 20).forGetter(CavePatch::maxY)
        ).apply(i, CavePatch::new));
    }

    public record Overgrowth(boolean enabled, double intensity, boolean capVines, double moss) {

        /** Density multiplier: 1.0 = the tuned default, higher = more and longer vines/plants. */
        public static final double DEFAULT_INTENSITY = 1.0;

        /** The share of overgrowth's moss carpets that are laid (7.6): 1 all of them, 0 none. */
        public static final double DEFAULT_MOSS = 1.0;

        public static final Overgrowth DEFAULT = new Overgrowth(false, DEFAULT_INTENSITY, false, DEFAULT_MOSS);

        public static final Codec<Overgrowth> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", false).forGetter(Overgrowth::enabled),
                Codec.DOUBLE.optionalFieldOf("intensity", DEFAULT_INTENSITY).forGetter(Overgrowth::intensity),
                Codec.BOOL.optionalFieldOf("capVines", false).forGetter(Overgrowth::capVines),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("moss", DEFAULT_MOSS).forGetter(Overgrowth::moss)
        ).apply(i, Overgrowth::new));
    }

    // --- shops: themed retail with villager job blocks (its own group, room to grow) -----------

    /**
     * The subway: a station under every urban district, joined by twin-track tunnels to the first
     * station each way along its row and column, up to six districts off (see {@code Support/Subway}). Its own group because {@code Features} is at the codec's
     * sixteen-field cap. {@code spawners} puts the sewer mob bag's spawners in the tunnels. {@code stops} marks
     * each platform's stop for Improvement Minecarts when it is installed; {@code oddsOfTrain} and
     * {@code trainCarriages} park a train mod's train at a station ({@code Support/Railway}). {@code track}: what the
     * lines are laid in ({@code integration/MetroKits}): "auto" (Minecraft Transit Railway's track, else Create's, else
     * rails), "vanilla", or a train mod's by name ("mtr", "create"); only in a world made with road styles (8.0 on).
     * {@code bendRadius}: in a world whose subway is in a train mod's track, the radius (along the line's middle, in
     * blocks) of the long bends a line takes from one row (column) of the city to the next, where it has the room.
     */
    public record Subways(boolean enabled, boolean spawners, boolean stops, double oddsOfTrain, int trainCarriages,
            boolean smoothBends, boolean electric, int stationCharge, String track, int bendRadius, String loops,
            Trains trains) {

        /**
         * {@code loops}, where the subway is in a train mod's track: an interchange with one line each way joins its two
         * dead ends by a loop ({@code Support/Subway}). "wide": a loop out round the eight chunks beside the station's
         * corner, curves of 15.5 and 10.5 (room for a train three wide), where all eight are clear, else the two halls
         * end in buffers; "tight": the loop in the three chunks beside the corner, as before (curves of 9.5 and 4.5,
         * too tight for a train's corners); "none": the halls always end in buffers. Rails' worlds keep their loops.
         */
        public static final String LOOPS_WIDE = "wide", LOOPS_TIGHT = "tight", LOOPS_NONE = "none";

        /**
         * The trains of a subway laid in a train mod's track: {@code service} as {@code cities.railways.trains.service}
         * (both: the first track of each line keeps a train for a player to drive, the second runs one to a timetable;
         * timetable; drive; none); {@code mtrCars}: Minecraft Transit Railway's train, car by car by its own names (a
         * single 1995 tube car with a cab at each end by default: it fits every platform); {@code carriages}: Create's
         * carriages (fewer where a platform is short); {@code siding}: in Minecraft Transit Railway, the blocks of a
         * track's siding (where its train is kept: on the line's own track, between the first hall and the next bend; 0
         * = none, so no MTR train), long enough for {@code mtrCars}.
         */
        public record Trains(String service, List<String> mtrCars, int carriages, int siding) {

            public static final List<String> MTR_CARS = List.of("london_underground_1995_cab_3");
            /** An MTR siding's length, by default: a 1995 tube car (21 blocks) and room either end. */
            public static final int SIDING = 26;
            public static final Trains DEFAULT = new Trains(Railways.Trains.SERVICE_BOTH, MTR_CARS, 2, SIDING);

            public static final Codec<Trains> CODEC = RecordCodecBuilder.create(i -> i.group(
                    net.minecraft.util.ExtraCodecs.validate(Codec.STRING, v -> List.of(Railways.Trains.SERVICE_BOTH, Railways.Trains.SERVICE_TIMETABLE,
                            Railways.Trains.SERVICE_DRIVE, Railways.Trains.SERVICE_NONE).contains(v)
                                    ? com.mojang.serialization.DataResult.success(v)
                                    : com.mojang.serialization.DataResult.error(() -> "subways.trains.service: both, timetable, drive or none"))
                            .optionalFieldOf("service", Railways.Trains.SERVICE_BOTH).forGetter(Trains::service),
                    Codec.STRING.listOf().optionalFieldOf("mtrCars", MTR_CARS).forGetter(Trains::mtrCars),
                    Codec.intRange(1, 3).optionalFieldOf("carriages", 2).forGetter(Trains::carriages),
                    Codec.intRange(0, 96).optionalFieldOf("siding", SIDING).forGetter(Trains::siding)
            ).apply(i, Trains::new));
        }

        /** The shape before loops and trains were settings. */
        public Subways(boolean enabled, boolean spawners, boolean stops, double oddsOfTrain, int trainCarriages,
                boolean smoothBends, boolean electric, int stationCharge, String track, int bendRadius) {
            this(enabled, spawners, stops, oddsOfTrain, trainCarriages, smoothBends, electric, stationCharge, track,
                    bendRadius, LOOPS_WIDE, Trains.DEFAULT);
        }

        /** The long bends' radius, by default; and the least and most a world may ask (past 40 a bend's curve would
         *  reach past the chunks beside its first end, which Create reads through the level). */
        public static final int BEND_RADIUS = 32, BEND_RADIUS_MIN = 12, BEND_RADIUS_MAX = 40;

        /** A station's odds of a parked train on one platform (only while a train mod supplies a locomotive). */
        public static final double TRAIN_ODDS = 0.5;
        /** Carriages behind a parked locomotive, at most (fewer where the platform is short). */
        public static final int TRAIN_CARRIAGES = 2;

        /** Charge a station's battery takes from the city each tick, while its chunk is loaded (Support/Substations). */
        public static final int STATION_CHARGE = 20;

        public static final Subways DEFAULT = new Subways(true, true, true, TRAIN_ODDS, TRAIN_CARRIAGES, true, true,
                STATION_CHARGE, Railways.TRACK_AUTO, BEND_RADIUS, LOOPS_WIDE, Trains.DEFAULT);

        public Subways(boolean enabled, boolean spawners) {
            this(enabled, spawners, true, TRAIN_ODDS, TRAIN_CARRIAGES, true, true, STATION_CHARGE, Railways.TRACK_AUTO,
                    BEND_RADIUS);
        }

        /** The shape before the long bends' radius was a setting: 32. */
        public Subways(boolean enabled, boolean spawners, boolean stops, double oddsOfTrain, int trainCarriages,
                boolean smoothBends, boolean electric, int stationCharge, String track) {
            this(enabled, spawners, stops, oddsOfTrain, trainCarriages, smoothBends, electric, stationCharge, track,
                    BEND_RADIUS);
        }

        /** The shape before the subway had a track of its own to choose: "auto". */
        public Subways(boolean enabled, boolean spawners, boolean stops, double oddsOfTrain, int trainCarriages,
                boolean smoothBends, boolean electric, int stationCharge) {
            this(enabled, spawners, stops, oddsOfTrain, trainCarriages, smoothBends, electric, stationCharge,
                    Railways.TRACK_AUTO, BEND_RADIUS);
        }

        public Subways withTrack(String track) {
            return new Subways(enabled, spawners, stops, oddsOfTrain, trainCarriages, smoothBends, electric, stationCharge,
                    track, bendRadius, loops, trains);
        }

        public static final Codec<Subways> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Subways::enabled),
                Codec.BOOL.optionalFieldOf("spawners", true).forGetter(Subways::spawners),
                // train mods (issue #7, Support/Railway): Improvement Minecarts' stops; parked trains
                Codec.BOOL.optionalFieldOf("stops", true).forGetter(Subways::stops),
                Codec.doubleRange(0, 1).optionalFieldOf("oddsOfTrain", TRAIN_ODDS).forGetter(Subways::oddsOfTrain),
                Codec.intRange(0, 8).optionalFieldOf("trainCarriages", TRAIN_CARRIAGES).forGetter(Subways::trainCarriages),
                // Slash Rails: each bend smoothed the first time it loads (Support/RailSmoothing)
                Codec.BOOL.optionalFieldOf("smoothBends", true).forGetter(Subways::smoothBends),
                // Railcraft Reborn: an electric line, a battery in each station charged from the city
                Codec.BOOL.optionalFieldOf("electric", true).forGetter(Subways::electric),
                Codec.intRange(0, 100000).optionalFieldOf("stationCharge", STATION_CHARGE).forGetter(Subways::stationCharge),
                // a train mod's own track (integration/MetroKits)
                Codec.STRING.optionalFieldOf("track", Railways.TRACK_AUTO).forGetter(Subways::track),
                // the long bends of a line in a train mod's track (integration/MetroLine)
                Codec.intRange(BEND_RADIUS_MIN, BEND_RADIUS_MAX).optionalFieldOf("bendRadius", BEND_RADIUS)
                        .forGetter(Subways::bendRadius),
                // an interchange's loop, and the trains, of a subway in a train mod's track
                net.minecraft.util.ExtraCodecs.validate(Codec.STRING, v -> List.of(LOOPS_WIDE, LOOPS_TIGHT, LOOPS_NONE).contains(v)
                        ? com.mojang.serialization.DataResult.success(v)
                        : com.mojang.serialization.DataResult.error(() -> "subways.loops: wide, tight or none"))
                        .optionalFieldOf("loops", LOOPS_WIDE).forGetter(Subways::loops),
                Trains.CODEC.optionalFieldOf("trains", Trains.DEFAULT).forGetter(Subways::trains)
        ).apply(i, Subways::new));
    }

    /**
     * Road furniture and bridges (Macaw's Roads and Streets, Macaw's Bridges; every pool empty without them, and then
     * nothing is drawn). {@code driveOnLeft}: the side traffic keeps to, which puts every road sign on the driver's
     * side — false the right (most of the world, the US), true the left (the UK). {@code speedLimitUrban} /
     * {@code speedLimitRural}: a built platmap's limit and a country one's (in tens, 10–120: the signs the mod has;
     * 0: what the signs' country drives at, RoadLot.limit),
     * signed in a pair, back to back across the road, where the limit changes, and repeated as a pair on one
     * straight stretch in {@code oddsOfSpeedRepeat}. {@code skybridges} between the upper floors of two neighbouring
     * towers of at least {@code skybridgeMinFloors}, one pair in {@code oddsOfSkybridge} — survivors' ways about a
     * ruined city, so on by default for Apocalypse only (a soft style default), and rope ones there as often as
     * solid, and one platmap in {@code oddsOfStreetRope} has a rope bridge across a street between two of them;
     * {@code wildBridges}, a rope bridge from a ridge crest in the wild across a valley at least
     * {@code wildBridgeDepth} deep to where the far side's ground meets the deck, up to {@code wildBridgeSpan} long:
     * at most one per region of {@code wildBridgeRegion} chunks square, and a region has one in
     * {@code oddsOfWildBridge}. {@code vehicles}: Immersive Vehicles' parked vehicles ({@link Vehicles}).
     */
    public record Roads(boolean driveOnLeft, int speedLimitUrban, int speedLimitRural, double oddsOfSpeedRepeat,
            boolean skybridges, double oddsOfSkybridge, int skybridgeMinFloors, double oddsOfStreetRope, boolean wildBridges,
            int wildBridgeDepth, int wildBridgeSpan, double oddsOfWildBridge, int wildBridgeRegion, Vehicles vehicles,
            CarParks carParks, Kinds kinds) {

        /** The 7.7 shape, for callers from before road kinds: the default {@code kinds}. */
        public Roads(boolean driveOnLeft, int speedLimitUrban, int speedLimitRural, double oddsOfSpeedRepeat,
                boolean skybridges, double oddsOfSkybridge, int skybridgeMinFloors, double oddsOfStreetRope,
                boolean wildBridges, int wildBridgeDepth, int wildBridgeSpan, double oddsOfWildBridge, int wildBridgeRegion,
                Vehicles vehicles, CarParks carParks) {
            this(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge,
                    skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge,
                    wildBridgeRegion, vehicles, carParks, Kinds.DEFAULT);
        }

        public static final Roads DEFAULT = new Roads(false, 0, 0, Odds.oddsUnlikely,
                false, Odds.oddsSomewhatLikely, 6, Odds.oddsSomewhatLikely, true, 8, 48, Odds.oddsLikely, 32, Vehicles.DEFAULT,
                CarParks.DEFAULT);

        public static final Codec<Roads> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("driveOnLeft", false).forGetter(Roads::driveOnLeft),
                Codec.INT.optionalFieldOf("speedLimitUrban", 0).forGetter(Roads::speedLimitUrban),
                Codec.INT.optionalFieldOf("speedLimitRural", 0).forGetter(Roads::speedLimitRural),
                Codec.DOUBLE.optionalFieldOf("oddsOfSpeedRepeat", Odds.oddsUnlikely).forGetter(Roads::oddsOfSpeedRepeat),
                Codec.BOOL.optionalFieldOf("skybridges", false).forGetter(Roads::skybridges),
                Codec.DOUBLE.optionalFieldOf("oddsOfSkybridge", Odds.oddsSomewhatLikely).forGetter(Roads::oddsOfSkybridge),
                Codec.INT.optionalFieldOf("skybridgeMinFloors", 6).forGetter(Roads::skybridgeMinFloors),
                Codec.DOUBLE.optionalFieldOf("oddsOfStreetRope", Odds.oddsSomewhatLikely).forGetter(Roads::oddsOfStreetRope),
                Codec.BOOL.optionalFieldOf("wildBridges", true).forGetter(Roads::wildBridges),
                Codec.INT.optionalFieldOf("wildBridgeDepth", 8).forGetter(Roads::wildBridgeDepth),
                Codec.INT.optionalFieldOf("wildBridgeSpan", 48).forGetter(Roads::wildBridgeSpan),
                Codec.DOUBLE.optionalFieldOf("oddsOfWildBridge", Odds.oddsLikely).forGetter(Roads::oddsOfWildBridge),
                Codec.INT.optionalFieldOf("wildBridgeRegion", 32).forGetter(Roads::wildBridgeRegion),
                Vehicles.CODEC.optionalFieldOf("vehicles", Vehicles.DEFAULT).forGetter(Roads::vehicles),
                CarParks.CODEC.optionalFieldOf("carParks", CarParks.DEFAULT).forGetter(Roads::carParks),
                Kinds.CODEC.optionalFieldOf("kinds", Kinds.DEFAULT).forGetter(Roads::kinds)
        ).apply(i, Roads::new));

        public Roads withKinds(Kinds v) {
            return new Roads(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles, carParks, v);
        }

        public Roads withDriveOnLeft(boolean v) {
            return new Roads(v, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles, carParks, kinds);
        }

        public Roads withSkybridges(boolean v) {
            return new Roads(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, v, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles, carParks, kinds);
        }

        public Roads withVehicles(boolean v) {
            return new Roads(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles.withEnabled(v), carParks, kinds);
        }

        public Roads withCarParks(boolean v) {
            return new Roads(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, wildBridges, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles, carParks.withEnabled(v), kinds);
        }

        public Roads withWildBridges(boolean v) {
            return new Roads(driveOnLeft, speedLimitUrban, speedLimitRural, oddsOfSpeedRepeat, skybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, v, wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion, vehicles, carParks, kinds);
        }
    }

    /**
     * Road kinds (8.0, {@code worldgen/RoadKinds}): what a road is made of by district, tier, look and zone, from
     * {@code data/<namespace>/cityworld/road/*.json}. {@code enabled}: unset, a world made with 8.0 or later lays
     * them and an older one keeps its single road; {@code false} keeps the single road in a new world too, and
     * {@code true} lays them in the chunks an older world has yet to make. {@code mainSpacing}: a main road every
     * this many lines of the road grid on average (1: every road is one); {@code mainJitter}: how many lines the
     * seed may move each one, so they do not come as a ruled pattern (0: exactly every {@code mainSpacing}).
     * {@code highwayEvery} (8.0): one main road in every this many is a highway (0: none).
     */
    public record Kinds(java.util.Optional<Boolean> enabled, int mainSpacing, int mainJitter, double missingStreets,
            boolean narrowRoads, int highwayEvery, CountryRailways railways, CountryHighways highways) {

        public static final Kinds DEFAULT = new Kinds(java.util.Optional.empty(), 3, 1, 1.0, true, 3, CountryRailways.DEFAULT,
                CountryHighways.DEFAULT);

        public static final Codec<Kinds> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled").forGetter(Kinds::enabled),
                Codec.intRange(1, 16).optionalFieldOf("mainSpacing", 3).forGetter(Kinds::mainSpacing),
                Codec.intRange(0, 15).optionalFieldOf("mainJitter", 1).forGetter(Kinds::mainJitter),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("missingStreets", 1.0).forGetter(Kinds::missingStreets),
                // 8.0: a kind's `width` is kept (lanes and tracks narrower than the ten blocks, with verges)
                Codec.BOOL.optionalFieldOf("narrowRoads", true).forGetter(Kinds::narrowRoads),
                // 8.0: one main road in every this many is a highway (a dual carriageway in the wild); 0 for none
                Codec.intRange(0, 16).optionalFieldOf("highwayEvery", 3).forGetter(Kinds::highwayEvery),
                // 8.0: railways across CityWorld's own land (worldgen/CountryRail); on from 8.2, off in a world made before
                CountryRailways.CODEC.optionalFieldOf("railways", CountryRailways.DEFAULT).forGetter(Kinds::railways),
                // 8.0: highways across the gaps between towns on CityWorld's own land (worldgen/CountryHighways)
                CountryHighways.CODEC.optionalFieldOf("highways", CountryHighways.DEFAULT).forGetter(Kinds::highways)
        ).apply(i, Kinds::new));

        public Kinds withEnabled(java.util.Optional<Boolean> v) {
            return new Kinds(v, mainSpacing, mainJitter, missingStreets, narrowRoads, highwayEvery, railways, highways);
        }

        public Kinds withMissingStreets(double v) {
            return new Kinds(enabled, mainSpacing, mainJitter, v, narrowRoads, highwayEvery, railways, highways);
        }

        public Kinds withNarrowRoads(boolean v) {
            return new Kinds(enabled, mainSpacing, mainJitter, missingStreets, v, highwayEvery, railways, highways);
        }

        public Kinds withHighwayEvery(int v) {
            return new Kinds(enabled, mainSpacing, mainJitter, missingStreets, narrowRoads, v, railways, highways);
        }

        public Kinds withRailways(CountryRailways v) {
            return new Kinds(enabled, mainSpacing, mainJitter, missingStreets, narrowRoads, highwayEvery, v, highways);
        }

        public Kinds withHighways(CountryHighways v) {
            return new Kinds(enabled, mainSpacing, mainJitter, missingStreets, narrowRoads, highwayEvery, railways, v);
        }
    }

    /**
     * Highways across the gaps between towns on CityWorld's own land (8.0, {@code worldgen/CountryHighways};
     * {@code roads.kinds.highways}): where a highway line of the street grid meets hills or water between two towns that
     * the grid does not cross, the road is carried on through a tunnel, over a bridge or across the open land to the
     * first street on the far side. Off in any world made before 8.0 whatever this says.
     *
     * @param enabled       on by default (a world made with 8.0 or later)
     * @param mainRoads     every main road, not only the highways, is carried across a gap
     * @param longestGap    the longest gap crossed, flat junction to flat junction, in blocks
     * @param longestBridge the widest open water crossed, in blocks (a bridge over more than 768 would be a flat deck)
     * @param townReach     a town must lie within this many districts of each end, along the flat land beyond it
     * @param giveWay       a highway is not built where a structure (a ruined portal, a shipwreck, a village) would
     *                      stand on it; off: the highway is built and the structure is left out (one that lies wholly
     *                      underground stays)
     */
    public record CountryHighways(boolean enabled, boolean mainRoads, int longestGap, int longestBridge, int townReach,
            boolean giveWay) {

        public static final CountryHighways DEFAULT = new CountryHighways(true, false, 1280, 640, 3, false);

        public static final Codec<CountryHighways> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(CountryHighways::enabled),
                Codec.BOOL.optionalFieldOf("mainRoads", false).forGetter(CountryHighways::mainRoads),
                Codec.intRange(160, 4096).optionalFieldOf("longestGap", 1280).forGetter(CountryHighways::longestGap),
                Codec.intRange(0, 768).optionalFieldOf("longestBridge", 640).forGetter(CountryHighways::longestBridge),
                Codec.intRange(1, 8).optionalFieldOf("townReach", 3).forGetter(CountryHighways::townReach),
                Codec.BOOL.optionalFieldOf("giveWay", false).forGetter(CountryHighways::giveWay)
        ).apply(i, CountryHighways::new));

        public CountryHighways withEnabled(boolean v) {
            return new CountryHighways(v, mainRoads, longestGap, longestBridge, townReach, giveWay);
        }
    }

    /**
     * Railways across CityWorld's own land (8.0, {@code worldgen/CountryRail}; {@code roads.kinds.railways}): lines
     * along the grid, in a strip of their own, from a station in one town to a station in the next, over the streets
     * on level crossings, over water on a viaduct and through a hill in a bore. Vanilla land has its own
     * ({@code cities.railways}). Off in any world made before 8.0 whatever this says.
     *
     * @param asked          {@code enabled} in the file: what the settings say, or nothing, and then the world's age answers
     *                       ({@link #enabled}): on in a world made with 8.2 or later, off in one made before, whose
     *                       land already made would meet a line that stops at it (the owner, 2026-12-31: "can we have
     *                       mainline railways default to on for 8.2 worlds")
     * @param every          a line in every this many districts, each way, on average (1: one through every district)
     * @param stationEvery   a station in every this many districts along a line, where there is a town to put it in
     * @param longestRun     the most districts from one station to the next: towns further apart are not joined
     * @param longestViaduct the longest stretch of open water a line crosses, in blocks; a wider sea is not crossed
     * @param doubleTrack    a line with a town this many districts big (of the nine round its station) at either end
     *                       has two tracks; 0: every line is single
     * @param poweredEvery   the most rails from one powered rail to the next
     * @param northSouth     whether lines run north to south as well as west to east (they cross on a bridge)
     * @param gates          a level crossing has raised barriers and warning signs as well as its lamps
     * @param arches         the viaduct of brick arches a line runs on through a town
     * @param panelEvery     through an industrial district the line's metal fence has a panel (a pack's graffiti:
     *                       {@code #cityworld:rail/industrial_panel}) at about one block in this many; 0: none
     * @param joinSubway     the share of the stations in a district with a subway whose subway station is planned
     *                       beside them, a door from one to the other (0: never; the others are told the way by a board)
     * @param oneBuilding    the share of those joined stations whose building and subway hall are one building: the
     *                       station's, in its kind's materials, over both lots, the way down inside its concourse
     * @param throughTrains  the chance a train stands at a station the line runs on through, on each of its tracks
     *                       (8.2, in worlds made with it; 0: never. A train may stand where a track ends whatever
     *                       this says: {@code cities.railways.oddsOfTrain}). The owner, 2026-12-29: "have mainline
     *                       trains wait at stations along the line too"; until then only a pack that asked had them
     */
    public record CountryRailways(java.util.Optional<Boolean> asked, int every, int stationEvery, int longestRun, int longestViaduct,
            int doubleTrack, int poweredEvery, boolean northSouth, boolean gates, Arches arches, int panelEvery,
            double joinSubway, double oneBuilding, double throughTrains) {

        public static final CountryRailways DEFAULT = new CountryRailways(java.util.Optional.empty(), 4, 4, 24, 640, 5, 24, true, true,
                Arches.DEFAULT, 6, 0.5, 0.5, Subways.TRAIN_ODDS);

        public static final Codec<CountryRailways> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled").forGetter(CountryRailways::asked),
                Codec.intRange(1, 16).optionalFieldOf("every", 4).forGetter(CountryRailways::every),
                Codec.intRange(2, 16).optionalFieldOf("stationEvery", 4).forGetter(CountryRailways::stationEvery),
                Codec.intRange(2, 96).optionalFieldOf("longestRun", 24).forGetter(CountryRailways::longestRun),
                Codec.intRange(0, 4096).optionalFieldOf("longestViaduct", 640).forGetter(CountryRailways::longestViaduct),
                Codec.intRange(0, 9).optionalFieldOf("doubleTrack", 5).forGetter(CountryRailways::doubleTrack),
                Codec.intRange(8, 96).optionalFieldOf("poweredEvery", 24).forGetter(CountryRailways::poweredEvery),
                Codec.BOOL.optionalFieldOf("northSouth", true).forGetter(CountryRailways::northSouth),
                Codec.BOOL.optionalFieldOf("gates", true).forGetter(CountryRailways::gates),
                Arches.CODEC.optionalFieldOf("arches", Arches.DEFAULT).forGetter(CountryRailways::arches),
                Codec.intRange(0, 64).optionalFieldOf("panelEvery", 6).forGetter(CountryRailways::panelEvery),
                Codec.doubleRange(0, 1).optionalFieldOf("joinSubway", 0.5).forGetter(CountryRailways::joinSubway),
                Codec.doubleRange(0, 1).optionalFieldOf("oneBuilding", 0.5).forGetter(CountryRailways::oneBuilding),
                Codec.doubleRange(0, 1).optionalFieldOf("throughTrains", Subways.TRAIN_ODDS).forGetter(CountryRailways::throughTrains)
        ).apply(i, CountryRailways::new));

        /** Whether a world has them: as its settings say, else as it was made ({@code since82}: with 8.2 or later). */
        public boolean enabled(boolean since82) {
            return asked.orElse(since82);
        }

        public CountryRailways withEnabled(boolean v) {
            return new CountryRailways(java.util.Optional.of(v), every, stationEvery, longestRun, longestViaduct, doubleTrack, poweredEvery, northSouth,
                    gates, arches, panelEvery, joinSubway, oneBuilding, throughTrains);
        }

        public CountryRailways withThroughTrains(double v) {
            return new CountryRailways(asked, every, stationEvery, longestRun, longestViaduct, doubleTrack, poweredEvery,
                    northSouth, gates, arches, panelEvery, joinSubway, oneBuilding, v);
        }

        public CountryRailways withArches(Arches v) {
            return new CountryRailways(asked, every, stationEvery, longestRun, longestViaduct, doubleTrack, poweredEvery,
                    northSouth, gates, v, panelEvery, joinSubway, oneBuilding, throughTrains);
        }
    }

    /**
     * How a railway of CityWorld's own land goes through a town ({@code roads.kinds.railways.arches}): up on a
     * viaduct of brick arches, the streets passing under it, with a small unit in each arch.
     *
     * @param enabled   off: a line stays on the ground through a town and crosses its streets on the level
     * @param rise      how far the track's bed stands over the streets (7 or 8): a street's lamps are five high
     * @param gap       a district that is not built-up keeps the line up where built-up ones lie within this many
     *                  districts either side of it together (the line does not come down for one field)
     * @param units     what the arches hold, each kind with its weight: {@code shop}, {@code office},
     *                  {@code workshop}, {@code lockup}, and {@code open} (an arch left open as a way through)
     * @param shuttered the share of the shops, offices and workshops that are shut behind a roller shutter
     * @param lampEvery a lamp on the footway side of a pier, one pier in this many
     * @param industrialUnits what the arches of an industrial district hold, the same kinds: there a workshop is a
     *                  machine shop and a lock-up is storage
     * @param rampChunks how many chunks a ramp between the ground and the viaduct takes (1: a block up in two; 2: a
     *                  block in four), from the first chunk of a district
     * @param share     the share of the built-up districts along the lines that carry the line on the viaduct; the
     *                  others keep it on the ground, over level crossings (1: every one; 0: none). Dealt a town at a
     *                  time by the seed, the denser districts of a town the likelier to be raised
     */
    public record Arches(boolean enabled, int rise, int gap, Map<String, Integer> units, double shuttered, int lampEvery,
            Map<String, Integer> industrialUnits, int rampChunks, double share) {

        public static final Map<String, Integer> UNITS = Map.of("shop", 4, "office", 2, "workshop", 2, "lockup", 1, "open", 1);

        public static final Map<String, Integer> INDUSTRIAL_UNITS = Map.of("workshop", 5, "lockup", 4, "open", 1);

        public static final Arches DEFAULT = new Arches(true, 8, 1, UNITS, 0.2, 2, INDUSTRIAL_UNITS, 2, 0.5);

        public static final Codec<Arches> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Arches::enabled),
                Codec.intRange(7, 8).optionalFieldOf("rise", 8).forGetter(Arches::rise),
                Codec.intRange(0, 8).optionalFieldOf("gap", 1).forGetter(Arches::gap),
                Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 1000)).optionalFieldOf("units", UNITS).forGetter(Arches::units),
                Codec.doubleRange(0, 1).optionalFieldOf("shuttered", 0.2).forGetter(Arches::shuttered),
                Codec.intRange(1, 16).optionalFieldOf("lampEvery", 2).forGetter(Arches::lampEvery),
                Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 1000)).optionalFieldOf("industrialUnits", INDUSTRIAL_UNITS)
                        .forGetter(Arches::industrialUnits),
                Codec.intRange(1, 2).optionalFieldOf("rampChunks", 2).forGetter(Arches::rampChunks),
                Codec.doubleRange(0, 1).optionalFieldOf("share", 0.5).forGetter(Arches::share)
        ).apply(i, Arches::new));

        public Arches withEnabled(boolean v) {
            return new Arches(v, rise, gap, units, shuttered, lampEvery, industrialUnits, rampChunks, share);
        }
    }

    /**
     * Immersive Vehicles' parked vehicles, with the mod and a vehicle pack ({@code enabled}; nothing is placed
     * without them, and a ruin keeps its block wrecks). Every one costs the client frames (the owner's first mall:
     * four a chunk, 1 fps), so they are few: a mall car park chunk holds up to {@code carParkVehicles}, each in
     * {@code oddsOfParkedVehicle}; a district (platmap) parks up to {@code streetVehicles} at the kerb of a straight
     * street, nose along the traffic on its side, in {@code oddsOfStreetVehicle}. {@code fuel}: millibuckets of lava
     * (IV's stock fuel) in a tank; none by default, the gas stations' pumps are full.
     */
    public record Vehicles(boolean enabled, int carParkVehicles, double oddsOfParkedVehicle, int streetVehicles,
            double oddsOfStreetVehicle, int fuel, int fuelMin) {

        public static final Vehicles DEFAULT = new Vehicles(true, 1, Odds.oddsLikely, 1, Odds.oddsLikely, 1000, 0);

        public static final Codec<Vehicles> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Vehicles::enabled),
                Codec.INT.optionalFieldOf("carParkVehicles", 1).forGetter(Vehicles::carParkVehicles),
                Codec.DOUBLE.optionalFieldOf("oddsOfParkedVehicle", Odds.oddsLikely).forGetter(Vehicles::oddsOfParkedVehicle),
                Codec.INT.optionalFieldOf("streetVehicles", 1).forGetter(Vehicles::streetVehicles),
                Codec.DOUBLE.optionalFieldOf("oddsOfStreetVehicle", Odds.oddsLikely).forGetter(Vehicles::oddsOfStreetVehicle),
                Codec.INT.optionalFieldOf("fuel", 1000).forGetter(Vehicles::fuel),
                Codec.INT.optionalFieldOf("fuelMin", 0).forGetter(Vehicles::fuelMin)
        ).apply(i, Vehicles::new));

        public Vehicles withEnabled(boolean v) {
            return new Vehicles(v, carParkVehicles, oddsOfParkedVehicle, streetVehicles, oddsOfStreetVehicle, fuel, fuelMin);
        }
    }

    /**
     * Car parks as buildings of their own ({@code enabled}), in the modern family's highrise, midrise and lowrise
     * districts, each in place of a building: a surface car park (the mall's lot, the same bays and verges, open
     * to every road it fronts) in {@code oddsOfSurface} of building picks, a multi-storey car park in
     * {@code oddsOfMultiStorey} — {@code minLevels} to {@code maxLevels} decks of bays either side of an aisle,
     * slab ramps a vehicle can drive between them, open sides behind a parapet, a ladder up the stairwell. Both
     * flood-fill into their neighbours like any building, so they come in one to a few chunks, and both take the
     * {@code vehicles} rules for what stands in their bays. The mall keeps its own car parks whatever this says.
     */
    public record CarParks(boolean enabled, double oddsOfSurface, double oddsOfMultiStorey, int minLevels, int maxLevels) {

        public static final CarParks DEFAULT = new CarParks(true, Odds.oddsExtremelyUnlikely / 2, Odds.oddsExtremelyUnlikely / 2, 2, 4); // what a preset without a carParks group gets: keep it the fields' defaults

        public static final Codec<CarParks> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(CarParks::enabled),
                Codec.DOUBLE.optionalFieldOf("oddsOfSurface", Odds.oddsExtremelyUnlikely / 2).forGetter(CarParks::oddsOfSurface),
                Codec.DOUBLE.optionalFieldOf("oddsOfMultiStorey", Odds.oddsExtremelyUnlikely / 2).forGetter(CarParks::oddsOfMultiStorey),
                Codec.INT.optionalFieldOf("minLevels", 2).forGetter(CarParks::minLevels),
                Codec.INT.optionalFieldOf("maxLevels", 4).forGetter(CarParks::maxLevels)
        ).apply(i, CarParks::new));

        public CarParks withEnabled(boolean v) {
            return new CarParks(v, oddsOfSurface, oddsOfMultiStorey, minLevels, maxLevels);
        }
    }

    /**
     * Cities in a vanilla world ({@code vanillaTerrain}): the land is vanilla's throughout and CityWorld builds
     * only on the patches {@code worldgen.CitySites} picks, one per {@code spacing}-block cell, each
     * {@code districts} platmaps across give or take {@code districtsVariance}, each on its own level up to
     * {@code levelRange} blocks above CityWorld's street level (y 64). {@code maxWater} and {@code minNear} are
     * the dials a candidate patch is judged by: the share of its columns that may be under the sea, and the share
     * that must already lie within sixteen blocks of its level (datapack-only; no widget).
     *
     * <p><b>Baked into the world at creation, like every setting here, and that matters more than usual:</b>
     * every city is a pure function of the seed and these numbers, so changing them under an existing world moves
     * or re-levels its cities beneath chunks already generated. Applies to the modern-family and classic styles;
     * a style that IS a terrain (floating, flooded, dunes, astral, maze, nature, metro) ignores it.
     */
    /**
     * The gardens of a neighbourhood's houses ({@code cities.lots.gardens}, 8.2; worlds made with 8.2 or later).
     * A house beside a road has, by {@code fenced}, a garden round it: a picket fence
     * ({@code #cityworld:fittings/garden_fence}, empty as shipped), a plain wooden fence or a hedge
     * ({@code #cityworld:fittings/hedge}), in the shares {@code picket}, {@code fence} and {@code hedge}; a gate
     * on the road, a path to the front door, and by {@code mailboxes} a mailbox beside the gate when a pack has
     * one ({@code #cityworld:fittings/house_mailbox}). A lot in the middle of a block, behind the houses, is by
     * {@code backYards} the back yard of one of them, and by {@code shared} halved between two; a yard's part
     * has a tree by {@code trees}, and by {@code sandGardens} is a sand garden (the zen garden's palette parts).
     * {@code steppingStones}: the share of gardens whose way to the door is a pack's thin stepping stones.
     */
    public record Gardens(boolean enabled, double fenced, double picket, double fence, double hedge, double backYards,
            double shared, double mailboxes, double trees, double steppingStones, double sandGardens) {
        public static final Gardens DEFAULT = new Gardens(true, 0.85, 1.0, 1.0, 1.0, 0.6, 0.3, 0.7, 0.5, 0.3, 0.2);
        public static final Codec<Gardens> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Gardens::enabled),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("fenced", 0.85).forGetter(Gardens::fenced),
                Codec.doubleRange(0.0, 100.0).optionalFieldOf("picket", 1.0).forGetter(Gardens::picket),
                Codec.doubleRange(0.0, 100.0).optionalFieldOf("fence", 1.0).forGetter(Gardens::fence),
                Codec.doubleRange(0.0, 100.0).optionalFieldOf("hedge", 1.0).forGetter(Gardens::hedge),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("backYards", 0.6).forGetter(Gardens::backYards),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("shared", 0.3).forGetter(Gardens::shared),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("mailboxes", 0.7).forGetter(Gardens::mailboxes),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("trees", 0.5).forGetter(Gardens::trees),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("steppingStones", 0.3).forGetter(Gardens::steppingStones),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("sandGardens", 0.2).forGetter(Gardens::sandGardens))
                .apply(i, Gardens::new));
    }

    /**
     * How big the names on buildings are ({@code cities.lots.signs.sizes}, 8.2). A sign is one of three sizes, a capital
     * letter {@code small}, {@code normal} or {@code large} blocks tall; {@code kinds} gives the shares of the three for
     * a kind of building, or for its group ({@code homes}, {@code business}, {@code trade}, {@code works},
     * {@code civic}), or for {@code any} other. The whole sign, its board included, keeps to {@code widest} of the front
     * it stands on, to {@code covers} square blocks for each block of that front, to {@code longest} blocks and to
     * {@code tallest} blocks of height; where it does not fit it is made a size smaller, and at the smallest it may be
     * set on two lines or its letters be down to {@code least} blocks tall.
     * {@code boldest} is the largest size that may be bold ({@code none}, {@code small}, {@code normal},
     * {@code large}): heavy letters of any height read as shouting.
     *
     * <p>The numbers are from the owner's own look at four signs (2026-12-28): the one he loved had strokes 0.21 blocks
     * thick, was a third of its front long and covered 0.5 square blocks for each block of it; three he found too big were
     * two thirds of theirs and more, in strokes of 0.29 to 0.43, and covered 1.0, 2.0 and 2.2.
     */
    public record SignSizes(double small, double normal, double large, java.util.Map<String, SizeShares> kinds, double least,
            double widest, double covers, double longest, double tallest, String boldest) {
        /** The shares of the three sizes among some buildings, against each other. */
        public record SizeShares(double small, double normal, double large) {
            public static final Codec<SizeShares> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.doubleRange(0.0, 1000.0).optionalFieldOf("small", 0.0).forGetter(SizeShares::small),
                    Codec.doubleRange(0.0, 1000.0).optionalFieldOf("normal", 0.0).forGetter(SizeShares::normal),
                    Codec.doubleRange(0.0, 1000.0).optionalFieldOf("large", 0.0).forGetter(SizeShares::large))
                    .apply(i, SizeShares::new));
        }

        public static final java.util.Map<String, SizeShares> KINDS = java.util.Map.of(
                "any", new SizeShares(2, 6, 2),
                "subway", new SizeShares(1, 0, 0),
                "homes", new SizeShares(6, 3, 1),
                "civic", new SizeShares(1, 4, 5),
                "tower", new SizeShares(1, 4, 5),
                "offices", new SizeShares(1, 5, 4));
        public static final SignSizes DEFAULT = new SignSizes(0.75, 1.0, 1.5, KINDS, 0.45, 0.65, 0.65, 24.0, 1.8, "small");
        public static final Codec<SignSizes> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.1, 8.0).optionalFieldOf("small", 0.75).forGetter(SignSizes::small),
                Codec.doubleRange(0.1, 8.0).optionalFieldOf("normal", 1.0).forGetter(SignSizes::normal),
                Codec.doubleRange(0.1, 8.0).optionalFieldOf("large", 1.5).forGetter(SignSizes::large),
                Codec.unboundedMap(Codec.STRING, SizeShares.CODEC).optionalFieldOf("kinds", KINDS).forGetter(SignSizes::kinds),
                Codec.doubleRange(0.1, 8.0).optionalFieldOf("least", 0.45).forGetter(SignSizes::least),
                Codec.doubleRange(0.05, 1.0).optionalFieldOf("widest", 0.65).forGetter(SignSizes::widest),
                Codec.doubleRange(0.05, 8.0).optionalFieldOf("covers", 0.65).forGetter(SignSizes::covers),
                Codec.doubleRange(2.0, 32.0).optionalFieldOf("longest", 24.0).forGetter(SignSizes::longest),
                Codec.doubleRange(0.5, 8.0).optionalFieldOf("tallest", 1.8).forGetter(SignSizes::tallest),
                Codec.STRING.optionalFieldOf("boldest", "small").forGetter(SignSizes::boldest))
                .apply(i, SignSizes::new));
    }

    /**
     * What is left of the names on buildings in a ruin ({@code cities.lots.signs.ruin}, 8.2): {@code share} of the signs
     * are still there, none of them lit. {@code letters}: the chance of each letter to be gone, its gap left;
     * {@code hanging}: of the signs, those with a letter slipped down or hanging by a corner; {@code askew}: those that
     * hang by one end; {@code boards}: of the boards, those with a corner or an end broken off; {@code faded}: how far
     * the colours have gone towards the dirt, 0 not at all.
     */
    public record SignRuin(double share, double letters, double hanging, double askew, double boards, double faded) {
        public static final SignRuin DEFAULT = new SignRuin(0.6, 0.2, 0.5, 0.3, 0.7, 0.45);
        public static final Codec<SignRuin> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("share", 0.6).forGetter(SignRuin::share),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("letters", 0.2).forGetter(SignRuin::letters),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("hanging", 0.5).forGetter(SignRuin::hanging),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("askew", 0.3).forGetter(SignRuin::askew),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("boards", 0.7).forGetter(SignRuin::boards),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("faded", 0.45).forGetter(SignRuin::faded))
                .apply(i, SignRuin::new));
    }

    /**
     * The names on buildings ({@code cities.lots.signs}, 8.2; worlds made with 8.2 or later): big lettering flat on
     * the wall over a street door (Support/BuildingSigns), so a street says what its buildings are. {@code share} of
     * the buildings get one, or the share {@code shares} gives their kind ({@code apartments}, {@code offices},
     * {@code tower}, {@code vacant}, {@code shop}, {@code arcade}, {@code cityhall}, {@code courthouse},
     * {@code school}, {@code library}, {@code museum}, {@code factory}, {@code warehouse}, {@code data} for a
     * building kind from a datapack). {@code sizes} says how big they are; {@code taglines} of the signs have a small
     * second line; {@code lit} of those whose style leaves it open shine by night; {@code rounded} of the boards whose
     * style leaves it open have stepped corners; a building has signs on at most {@code perBuilding} of its faces.
     * {@code viewRange} is the text display's own (1 is 64 blocks on a client's default settings). {@code plaques} of
     * the buildings whose styles have one get a small plate by the street door; an office building of
     * {@code towerStoreys} floors or more is a tower. {@code ruin} is what is left of them in a ruined city, and
     * {@code byHand} lets players take signs down, put them up and change them (Support/SignTools). {@code desks}: the
     * little name plates on desks inside (Support/DeskPlates). Each is made of text
     * displays tagged {@code cityworld.sign}, so a command can find or remove them.
     */
    public record Signs(boolean enabled, double share, java.util.Map<String, Double> shares, SignSizes sizes, double taglines,
            double lit, double rounded, int perBuilding, double viewRange, double plaques, int towerStoreys, SignRuin ruin,
            boolean byHand, DeskSigns desks) {
        public static final java.util.Map<String, Double> SHARES = java.util.Map.of("vacant", 0.6, "arcade", 0.8, "subway", 1.0,
                "platform", 1.0, "railway", 1.0);
        public static final Signs DEFAULT = new Signs(true, 0.9, SHARES, SignSizes.DEFAULT, 0.4, 0.35, 0.65, 2, 2.0, 0.5, 9,
                SignRuin.DEFAULT, true, DeskSigns.DEFAULT);
        public static final Codec<Signs> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Signs::enabled),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("share", 0.9).forGetter(Signs::share),
                Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0.0, 1.0)).optionalFieldOf("shares", SHARES)
                        .forGetter(Signs::shares),
                SignSizes.CODEC.optionalFieldOf("sizes", SignSizes.DEFAULT).forGetter(Signs::sizes),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("taglines", 0.4).forGetter(Signs::taglines),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("lit", 0.35).forGetter(Signs::lit),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("rounded", 0.65).forGetter(Signs::rounded),
                Codec.intRange(1, 4).optionalFieldOf("perBuilding", 2).forGetter(Signs::perBuilding),
                Codec.doubleRange(0.25, 8.0).optionalFieldOf("viewRange", 2.0).forGetter(Signs::viewRange),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("plaques", 0.5).forGetter(Signs::plaques),
                Codec.intRange(2, 100).optionalFieldOf("towerStoreys", 9).forGetter(Signs::towerStoreys),
                SignRuin.CODEC.optionalFieldOf("ruin", SignRuin.DEFAULT).forGetter(Signs::ruin),
                Codec.BOOL.optionalFieldOf("byHand", true).forGetter(Signs::byHand),
                DeskSigns.CODEC.optionalFieldOf("desks", DeskSigns.DEFAULT).forGetter(Signs::desks))
                .apply(i, Signs::new));

        public Signs withEnabled(boolean v) {
            return new Signs(v, share, shares, sizes, taglines, lit, rounded, perBuilding, viewRange, plaques, towerStoreys, ruin,
                    byHand, desks);
        }
    }

    /**
     * Name plates on desks ({@code cities.lots.signs.desks}, 8.2; Support/DeskPlates): the share of reception desks, of
     * the desks in the offices of a bosses' floor ({@code executive}) and of those in other private offices
     * ({@code office}) that have one. Desks in the open floor have none. {@code boss}: the share of the plates in those
     * other offices that are a boss's too ("CEO", "The Boss"): few buildings are tall enough for a bosses' floor.
     */
    public record DeskSigns(double reception, double executive, double office, double boss) {
        public static final DeskSigns DEFAULT = new DeskSigns(1.0, 0.9, 0.5, 0.15);
        public static final Codec<DeskSigns> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("reception", 1.0).forGetter(DeskSigns::reception),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("executive", 0.9).forGetter(DeskSigns::executive),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("office", 0.5).forGetter(DeskSigns::office),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("boss", 0.15).forGetter(DeskSigns::boss))
                .apply(i, DeskSigns::new));

        public double of(String kind) {
            return kind.equals("reception") ? reception : kind.equals("executive") ? executive : office;
        }
    }

    /**
     * Kinds of lot within a district, each the share of its lots that are that kind (7.4, in worlds made with it):
     * {@code greenhouses}, the crop fields that stand under glass (Plats/Rural/FarmLot), and {@code zenGardens},
     * the park chunks laid out as a garden of raked sand and rocks (Plats/Urban/ParkLot); and {@code verticalFarms},
     * the share of those glasshouses that are racks of beds, one above another. A group of its own so
     * the next such share has somewhere to go: {@code cities} is at the codec's sixteen-field cap with it.
     */
    public record Lots(double greenhouses, double zenGardens, double verticalFarms, double marketRoundabouts,
            int verticalFarmTiers, double barns, double streetAirships, boolean fallowFields, double roofKits, double utilityPoles,
            double trafficLights, List<String> utilityPoleDistricts, List<String> trafficLightDistricts,
            List<String> towerShapes, Gardens gardens, Signs signs, double metalFences) {
        /** Of the fenced yards of an industrial district, the share with a metal fence; the rest are wooden (8.2). */
        public static final double METAL_FENCES = 0.75;

        /** The last of the lots fields, grouped to stay under RecordCodecBuilder's sixteen (flat in the JSON). */
        private record Tail(Gardens gardens, Signs signs, double metalFences) {
        }

        private static final com.mojang.serialization.MapCodec<Tail> TAIL = RecordCodecBuilder.mapCodec(i -> i.group(
                // 8.2: the houses' gardens
                Gardens.CODEC.optionalFieldOf("gardens", Gardens.DEFAULT).forGetter(Tail::gardens),
                // 8.2: the names on buildings
                Signs.CODEC.optionalFieldOf("signs", Signs.DEFAULT).forGetter(Tail::signs),
                // 8.2: of the fenced yards of an industrial district, the share with a metal fence
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("metalFences", METAL_FENCES).forGetter(Tail::metalFences)
        ).apply(i, Tail::new));

        /** The ways a tall building may step as it rises, as shipped: all four ({@code towerShapes}, 8.2). */
        public static final List<String> TOWER_SHAPES = List.of("big_to_small", "small_to_big", "undulate_in",
                "undulate_out");
        /** The districts with overhead lines as shipped: the lower-built ones (a downtown buries its cables). */
        public static final List<String> POLE_DISTRICTS = List.of("neighborhood", "farm", "lowrise", "industrial",
                "construction", "outland");
        /** The districts whose junctions may have traffic lights as shipped: the built-up ones. */
        public static final List<String> SIGNAL_DISTRICTS = List.of("highrise", "midrise", "lowrise", "industrial",
                "municipal", "construction", "shopping");
        public static final Lots DEFAULT = new Lots(0.1, 0.06, 0.25, 0.0, 5, 0.0, 0.0, true, 1.0 / 3, 0.7, 0.6,
                POLE_DISTRICTS, SIGNAL_DISTRICTS, TOWER_SHAPES, Gardens.DEFAULT, Signs.DEFAULT, METAL_FENCES);
        public static final Codec<Lots> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("greenhouses", 0.1).forGetter(Lots::greenhouses),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("zenGardens", 0.06).forGetter(Lots::zenGardens),
                // of the fields under glass whose crop stays low: the share that are racks, three to five beds high
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("verticalFarms", 0.25).forGetter(Lots::verticalFarms),
                // of the roundabouts: the share whose middle is a paved island for a market's stalls, no statue
                // (Plats/Urban/RoundaboutCenterLot; spawn files with at "market" dress it). Off unless a pack asks.
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("marketRoundabouts", 0.0).forGetter(Lots::marketRoundabouts),
                // the most beds a vertical farm has (it has three at least): five as shipped, twelve at most
                Codec.intRange(3, 12).optionalFieldOf("verticalFarmTiers", 5).forGetter(Lots::verticalFarmTiers),
                // of the fields of stacked hay: the share that are a barn, the hay stacked to its rafters among
                // barrels of what the farms grow (Plats/Rural/FarmLot.drawBarn). Off unless a pack asks.
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("barns", 0.0).forGetter(Lots::barns),
                // of the city's districts: the share with an airship flying along one of their streets, between
                // the buildings (Plats/RoadLot.streetAirship). Off unless a pack asks.
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("streetAirships", 0.0).forGetter(Lots::streetAirships),
                // whether a farm leaves some fields fallow: off, such a field grows a plain crop instead (a
                // district where every field is under glass has no use for an empty glasshouse)
                Codec.BOOL.optionalFieldOf("fallowFields", true).forGetter(Lots::fallowFields),
                // of the pitched house roofs: the share laid from a roof kit (#cityworld:fittings/roof_kit, a mod's
                // slope with its own corner and ridge pieces), when one is installed; the rest keep stair-shaped
                // roof blocks (owner, 2026-12-04: Yuushya "about a third" where others have a piece too)
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("roofKits", 1.0 / 3).forGetter(Lots::roofKits),
                    Codec.doubleRange(0.0, 1.0).optionalFieldOf("utilityPoles", 0.7).forGetter(Lots::utilityPoles),
                    Codec.doubleRange(0.0, 1.0).optionalFieldOf("trafficLights", 0.6).forGetter(Lots::trafficLights),
                // which districts have them: by name, as cities.districtMix names them
                Codec.STRING.listOf().optionalFieldOf("utilityPoleDistricts", POLE_DISTRICTS).forGetter(Lots::utilityPoleDistricts),
                Codec.STRING.listOf().optionalFieldOf("trafficLightDistricts", SIGNAL_DISTRICTS).forGetter(Lots::trafficLightDistricts),
                // 8.2: the ways an ordinary tall building may step as it rises (a building kind's own walls.taper
                // is its own affair). A tower that rolls a shape left out takes the first that is listed, in the
                // order big_to_small, undulate_in, small_to_big, undulate_out, and stands straight when none is:
                // ["big_to_small", "undulate_in"] is a city with no tower wider at its top than at its foot.
                Codec.STRING.listOf().optionalFieldOf("towerShapes", TOWER_SHAPES).forGetter(Lots::towerShapes),
                TAIL.forGetter(l -> new Tail(l.gardens, l.signs, l.metalFences)))
                .apply(i, (greenhouses, zenGardens, verticalFarms, marketRoundabouts, verticalFarmTiers, barns, streetAirships,
                        fallowFields, roofKits, utilityPoles, trafficLights, utilityPoleDistricts, trafficLightDistricts,
                        towerShapes, tail) -> new Lots(greenhouses, zenGardens, verticalFarms, marketRoundabouts,
                                verticalFarmTiers, barns, streetAirships, fallowFields, roofKits, utilityPoles, trafficLights,
                                utilityPoleDistricts, trafficLightDistricts, towerShapes, tail.gardens(), tail.signs(),
                                tail.metalFences())));

        public Lots withSigns(Signs v) {
            return new Lots(greenhouses, zenGardens, verticalFarms, marketRoundabouts, verticalFarmTiers, barns,
                    streetAirships, fallowFields, roofKits, utilityPoles, trafficLights, utilityPoleDistricts,
                    trafficLightDistricts, towerShapes, gardens, v, metalFences);
        }
    }

    public record Cities(boolean vanillaTerrain, int spacing, int districts, int districtsVariance, int levelRange,
            double maxWater, double minNear, boolean rivers, Oceans oceans, Highways highways,
            java.util.Map<String, java.util.Map<String, Integer>> districtMix, int districtGrain,
            java.util.Map<String, Double> districtRuin, double marketStreets, double boulevards, Lots lots,
            int settledLargest, Railways railways, int riverWalls, int riverQuays) {

        /**
         * The most districts across a city from a settlement map (real-world towns: the Terrarium add-on) is built, in
         * a world made with 7.7 or later: {@code settledLargest}. Before 7.7 such a city was cut to fit its spacing
         * cell, and 7.7's first build capped it at 8. 16 is London at Terrarium's zoom 12 near enough whole.
         */
        public static final int SETTLED_LARGEST = 16;

        /** The form from before {@code railways}: none. */
        public Cities(boolean vanillaTerrain, int spacing, int districts, int districtsVariance, int levelRange,
                double maxWater, double minNear, boolean rivers, Oceans oceans, Highways highways,
                java.util.Map<String, java.util.Map<String, Integer>> districtMix, int districtGrain,
                java.util.Map<String, Double> districtRuin, double marketStreets, double boulevards, Lots lots,
                int settledLargest) {
            this(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans,
                    highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest,
                    Railways.DEFAULT, RIVER_WALLS, RIVER_QUAYS);
        }

        /** The sixteen-field form, from before {@code settledLargest} (7.7): that one at its default. */
        public Cities(boolean vanillaTerrain, int spacing, int districts, int districtsVariance, int levelRange,
                double maxWater, double minNear, boolean rivers, Oceans oceans, Highways highways,
                java.util.Map<String, java.util.Map<String, Integer>> districtMix, int districtGrain,
                java.util.Map<String, Double> districtRuin, double marketStreets, double boulevards, Lots lots) {
            this(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans,
                    highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, SETTLED_LARGEST);
        }

        public Cities withSettledLargest(int v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear,
                    rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, v,
                    railways, riverWalls, riverQuays);
        }

        public Cities withRailways(Railways v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear,
                    rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots,
                    settledLargest, v, riverWalls, riverQuays);
        }

        public Cities withLots(Lots v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear,
                    rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, v,
                    settledLargest, railways, riverWalls, riverQuays);
        }

        /** The default of {@code riverWalls}: the least drop from a city's ground to its river that is walled. */
        public static final int RIVER_WALLS = 8;

        /**
         * The default of {@code riverQuays}: the least drop from a built lot to the water or the bank beside it that is
         * faced with a plain stone-brick quay edge, level with the city's ground (a drop of {@code riverWalls} or
         * more has the retaining wall with its coping instead).
         */
        public static final int RIVER_QUAYS = 2;

        /** The last of the cities fields, grouped to stay under RecordCodecBuilder's sixteen (flat in the JSON). */
        private record Tail(Lots lots, int settledLargest, Railways railways, int riverWalls, int riverQuays) {
        }

        private static final com.mojang.serialization.MapCodec<Tail> TAIL = RecordCodecBuilder.mapCodec(i -> i.group(
                // kinds of lot within a district, each a share (7.4): fields under glass, parks as zen gardens
                Lots.CODEC.optionalFieldOf("lots", Lots.DEFAULT).forGetter(Tail::lots),
                Codec.intRange(1, 64).optionalFieldOf("settledLargest", SETTLED_LARGEST).forGetter(Tail::settledLargest),
                // railways beside the highways (vanilla land, worlds made with 8.0 or later; on from 8.2)
                Railways.CODEC.optionalFieldOf("railways", Railways.DEFAULT).forGetter(Tail::railways),
                // a city standing this far or more above its river is given a retaining wall along the water
                // (vanilla land, worlds made with 8.0 or later; owner, 2026-12-17); 0: none
                Codec.intRange(0, 64).optionalFieldOf("riverWalls", RIVER_WALLS).forGetter(Tail::riverWalls),
                // ...and a lower drop from a built lot to the water beside it is faced with a plain quay edge
                // (owner, 2026-12-20: "when there IS something in the chunk can we pretty up the exposed edge?"); 0: none
                Codec.intRange(0, 64).optionalFieldOf("riverQuays", RIVER_QUAYS).forGetter(Tail::riverQuays)
        ).apply(i, Tail::new));

        /**
         * {@code rivers} (CityWorld's own terrain, {@code worldgen/RiverNetwork}) defaults OFF so a world saved before
         * rivers existed never grows one that stops dead at the chunks it already has; the presets turn it on.
         */
        public static final Cities DEFAULT = new Cities(false, 2048, 3, 1, 40, 0.35, 0.75, false, Oceans.DEFAULT,
                Highways.DEFAULT, java.util.Map.of(), 1, java.util.Map.of(), 0.0, 0.1, Lots.DEFAULT);

        public Cities(boolean vanillaTerrain, int spacing, int districts, int districtsVariance, int levelRange,
                double maxWater, double minNear, boolean rivers, Oceans oceans, Highways highways) {
            this(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans,
                    highways, java.util.Map.of(), 1, java.util.Map.of(), 0.0, 0.1, Lots.DEFAULT);
        }

        public Cities(boolean vanillaTerrain, int spacing, int districts, int districtsVariance, int levelRange,
                double maxWater, double minNear, boolean rivers) {
            this(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, Oceans.DEFAULT,
                    Highways.DEFAULT);
        }

        public static final Codec<Cities> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("vanillaTerrain", false).forGetter(Cities::vanillaTerrain),
                Codec.intRange(1024, 16384).optionalFieldOf("spacing", 2048).forGetter(Cities::spacing),
                Codec.intRange(1, 8).optionalFieldOf("districts", 3).forGetter(Cities::districts),
                Codec.intRange(0, 3).optionalFieldOf("districtsVariance", 1).forGetter(Cities::districtsVariance),
                Codec.intRange(0, 120).optionalFieldOf("levelRange", 40).forGetter(Cities::levelRange),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("maxWater", 0.35).forGetter(Cities::maxWater),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("minNear", 0.75).forGetter(Cities::minNear),
                Codec.BOOL.optionalFieldOf("rivers", false).forGetter(Cities::rivers),
                Oceans.CODEC.optionalFieldOf("oceans", Oceans.DEFAULT).forGetter(Cities::oceans),
                Highways.CODEC.optionalFieldOf("highways", Highways.DEFAULT).forGetter(Cities::highways),
                // which district a platmap becomes, re-dealt: "farm": {"industrial": 2, "lowrise": 1} turns every
                // farm district into industry two times in three and lowrise the third (Plugins/ShapeProvider.remix)
                Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 1000)))
                        .optionalFieldOf("districtMix", java.util.Map.of()).forGetter(Cities::districtMix),
                // the re-deal is shared by squares of this many platmaps a side, so re-dealt districts come in
                // clumps (a quarter of towers, a quarter of sprawl) and not platmap by platmap
                Codec.intRange(1, 8).optionalFieldOf("districtGrain", 1).forGetter(Cities::districtGrain),
                // in a world whose buildings do not decay, the chance a building of a district is a ruin anyway
                // (7.4): "lowrise": 0.05 is one slum building in twenty gone to ruin, the rest only neglected
                Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0.0, 1.0))
                        .optionalFieldOf("districtRuin", java.util.Map.of()).forGetter(Cities::districtRuin),
                // the share of streets (junction to junction) that are pedestrian markets: paved over at the
                // sidewalk's level, no traffic, stalls along the kerbs (7.4; Spawns.marketRoll picks which)
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("marketStreets", 0.0).forGetter(Cities::marketStreets),
                // the share of streets (junction to junction) that are boulevards: a row of small trees down each
                // pavement (7.4, in worlds made with it; Spawns.boulevard picks which; a market street is never one)
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("boulevards", 0.1).forGetter(Cities::boulevards),
                // ⚠ sixteen fields: the last is a group of its own (still flat in the JSON: "lots", "settledLargest",
                // "railways", "riverWalls", "riverQuays")
                TAIL.forGetter(c -> new Tail(c.lots(), c.settledLargest(), c.railways(), c.riverWalls(), c.riverQuays()))
        ).apply(i, (vt, sp, di, dv, lr, mw, mn, rv, oc, hw, dm, dg, dr, ms, bv, tail) -> new Cities(vt, sp, di, dv, lr,
                mw, mn, rv, oc, hw, dm, dg, dr, ms, bv, tail.lots(), tail.settledLargest(), tail.railways(),
                tail.riverWalls(), tail.riverQuays())));

        public Cities withVanillaTerrain(boolean v) {
            return new Cities(v, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withSpacing(int v) {
            return new Cities(vanillaTerrain, v, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withDistricts(int v) {
            return new Cities(vanillaTerrain, spacing, v, districtsVariance, levelRange, maxWater, minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withDistrictsVariance(int v) {
            return new Cities(vanillaTerrain, spacing, districts, v, levelRange, maxWater, minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withRivers(boolean v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, v, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withLevelRange(int v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, v, maxWater, minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withMaxWater(double v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange,
                    Math.max(0.0, Math.min(1.0, v)), minNear, rivers, oceans, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withDistrictMix(java.util.Map<String, java.util.Map<String, Integer>> v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers,
                    oceans, highways, v == null ? java.util.Map.of() : v, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withHighways(Highways v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, oceans, v, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }

        public Cities withOceans(Oceans v) {
            return new Cities(vanillaTerrain, spacing, districts, districtsVariance, levelRange, maxWater, minNear, rivers, v, highways, districtMix, districtGrain, districtRuin, marketStreets, boulevards, lots, settledLargest, railways, riverWalls, riverQuays);
        }
    }

    /**
     * Rare, large, deep oceans on CityWorld's own land (7.0): a slow mask over the plain terrain that eases the ground
     * down a shelf to a vanilla-depth floor, in the overworld and (as lava) in its ruined Nether twin. Vanilla's ocean
     * biomes and ocean structures come with them. Vanilla land has real oceans already and ignores this.
     *
     * <p>{@code enabled} defaults on, but a world only has oceans if its GENERATOR says {@code "oceans": true} too —
     * stamped into the world when it is created (the world presets and the Customize screen do it), so a world made
     * before 7.0, which re-reads these settings from the jar on every load, never grows an ocean through land it
     * already has. The generator folds that stamp in, so {@code enabled} is the effective switch at runtime.
     *
     * @param size   the mask's scale in blocks: bigger is broader basins further apart
     * @param rarity the mask threshold, 0..1: higher is rarer and smaller (0.5 is about 7% of the land)
     * @param depth  how far below sea level the deep floor lies
     * @param shelf  how much of the mask the slope down to the floor takes: bigger is a gentler, wider shelf
     */
    /**
     * Highways between the cities of a vanilla-land world (7.0, {@code worldgen/Highways}): each city to the nearest
     * city eastward and the nearest southward, up to {@code reach} cells away (1: only the next cell's), on a road {@code width} blocks wide that climbs no steeper than {@code grade}, cut through higher
     * ground and banked up on lower to {@code fillMax} deep, bridged over water ({@code clearance} above the sea) and
     * deeper drops, and through a tunnel where the ground stands more than {@code tunnel} above it. Like the oceans, off in any world made before 7.0 whatever this says (the generator's
     * {@code made_with} stamp). {@code speedLimit}: the sign where a city's street becomes the highway (in tens, 10–120:
     * the road mod's signs; 0 as the streets' limits). {@code surface}: the deck's block where no road mod gives the street one (a block with a
     * slab, so the climbs match it: cobbled deepslate; the street's own terracotta has no slab, and deepslate steps on
     * it stood out — the owner's look). With Macaw's Roads the deck is its asphalt and its slab whatever this says.
     * {@code underwater} (7.5): the chance a long crossing of deep water goes under it in a glass tube rather than over
     * it on a bridge — in a world made with 7.5 or later, which also bridges a terrain mod's lakes and rivers at their
     * own height (Terrarium's, GitHub issue #12).
     */
    public record Highways(boolean enabled, int width, double grade, int fillMax, int clearance, int tunnel, int speedLimit,
            int reach, String surface, double underwater, int smoothing, int dual, int motorway, boolean prune,
            boolean merge) {

        public static final String DEFAULT_SURFACE = "minecraft:cobbled_deepslate";
        public static final Highways DEFAULT = new Highways(true, 9, 0.1, 8, 5, 12, 0, 3, DEFAULT_SURFACE, 0.5, 6, 3, 4, true, true);
        public static final Highways OFF = DEFAULT.withEnabled(false);

        public static final Codec<Highways> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Highways::enabled),
                Codec.intRange(3, 15).optionalFieldOf("width", 9).forGetter(Highways::width),
                Codec.doubleRange(0.02, 0.5).optionalFieldOf("grade", 0.1).forGetter(Highways::grade),
                Codec.intRange(0, 32).optionalFieldOf("fillMax", 8).forGetter(Highways::fillMax),
                Codec.intRange(1, 32).optionalFieldOf("clearance", 5).forGetter(Highways::clearance),
                Codec.intRange(8, 128).optionalFieldOf("tunnel", 12).forGetter(Highways::tunnel),
                Codec.intRange(0, 120).optionalFieldOf("speedLimit", 0).forGetter(Highways::speedLimit),
                Codec.intRange(1, 6).optionalFieldOf("reach", 3).forGetter(Highways::reach),
                Codec.STRING.optionalFieldOf("surface", DEFAULT_SURFACE).forGetter(Highways::surface),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("underwater", 0.5).forGetter(Highways::underwater),
                // 8.0: how far (blocks) the deck may leave the ground to run straight: it is the tightest line that
                // stays that near (worldgen/Highways.taut). 0: a rolling average of the ground, as worlds made
                // before 8.0 keep whatever this says
                Codec.intRange(0, 16).optionalFieldOf("smoothing", 6).forGetter(Highways::smoothing),
                // 8.0: a highway between two cities both at least this many districts across is a dual carriageway
                // (two roads of two lanes and a median), or a motorway (three lanes each way). 0: never. It narrows
                // to `width` where it meets each city's street
                Codec.intRange(0, 64).optionalFieldOf("dual", 3).forGetter(Highways::dual),
                Codec.intRange(0, 64).optionalFieldOf("motorway", 4).forGetter(Highways::motorway),
                // 8.0: where three cities are each linked to the other two, the longest of the three roads is not
                // built (the other two already join its ends)
                Codec.BOOL.optionalFieldOf("prune", true).forGetter(Highways::prune),
                // 8.0: a road that meets a bigger road of the same city on its way in ends there, at a junction, and
                // the bigger road carries it on (worldgen/Highways.cuts). Off: every road runs to its own gate
                Codec.BOOL.optionalFieldOf("merge", true).forGetter(Highways::merge)
        ).apply(i, Highways::new));

        /** The 7.4 shape, for callers from before {@code underwater}: the default chance. */
        public Highways(boolean enabled, int width, double grade, int fillMax, int clearance, int tunnel, int speedLimit,
                int reach, String surface) {
            this(enabled, width, grade, fillMax, clearance, tunnel, speedLimit, reach, surface, 0.5);
        }

        /** The 7.5 shape, for callers from before {@code smoothing}: the default. */
        public Highways(boolean enabled, int width, double grade, int fillMax, int clearance, int tunnel, int speedLimit,
                int reach, String surface, double underwater) {
            this(enabled, width, grade, fillMax, clearance, tunnel, speedLimit, reach, surface, underwater, 6, 3, 4, true, true);
        }

        public Highways withEnabled(boolean v) {
            return new Highways(v, width, grade, fillMax, clearance, tunnel, speedLimit, reach, surface, underwater, smoothing, dual, motorway, prune, merge);
        }

        public Highways withReach(int v) {
            return new Highways(enabled, width, grade, fillMax, clearance, tunnel, speedLimit, Math.max(1, Math.min(6, v)), surface,
                    underwater, smoothing, dual, motorway, prune, merge);
        }
    }

    /**
     * Railways between the cities of a vanilla-land world (worldgen/Railways): a line beside each highway that is
     * built, from a station by one city to a station by the other, on vanilla rails (a rail mod that fills the subway's
     * rail pools upgrades them). Off in any world made before 8.0 whatever this says, as the highways' newer options.
     *
     * @param asked          {@code enabled} in the file: what the settings say, or nothing, and then the world's age answers
     *                       ({@link #enabled}): on in a world made with 8.2 or later, off in one made before, whose
     *                       land already made would meet a line that stops at it (the owner, 2026-12-31: "can we have
     *                       mainline railways default to on for 8.2 worlds")
     * @param poweredEvery   the most rails from one powered rail to the next (one is on every climb too)
     * @param levelCrossings whether a line may cross a single-carriageway highway on the level, where it cannot climb
     *                       over it at its grade; off, such a line is not built. A dual carriageway or a motorway is
     *                       only ever crossed over (worldgen/Crossings)
     * @param stations       whether a station is built by kind (worldgen/StationKinds: a building, a canopy, a
     *                       forecourt, a footbridge, from datapack files); off, every station is the plain platform
     * @param crossings      how a line crosses roads and other lines ({@link RailCrossings})
     * @param track          which track the lines are laid in: "auto" (the default: an installed train mod's own track
     *                       where CityWorld can lay it, else rails), "vanilla", or a kit by name (integration/TrackKits)
     * @param mtr            for lines laid as Minecraft Transit Railway's rails (integration/mtr): its speed limits
     * @param stops          with Improvement Minecarts, each platform track's stop block and a sign naming the
     *                       station (as {@code subways.stops}); on vanilla rails only
     * @param oddsOfTrain    with a train mod that has trains to stand on rails (Choo Choo), a station's odds of a
     *                       train waiting where a track ends (as {@code subways.oddsOfTrain}); on vanilla rails only
     */
    public record Railways(java.util.Optional<Boolean> asked, int poweredEvery, boolean levelCrossings, int doubleTrack, boolean stations,
            RailCrossings crossings, String track, Mtr mtr, Trains trains, Create create, boolean stops, double oddsOfTrain) {

        /** (the record before the mainline's stops and parked trains) */
        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, boolean stations,
                RailCrossings crossings, String track, Mtr mtr, Trains trains, Create create) {
            this(java.util.Optional.of(enabled), poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, trains, create, true,
                    Subways.TRAIN_ODDS);
        }

        /** (the record before trains) */
        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, boolean stations,
                RailCrossings crossings, String track, Mtr mtr) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, Trains.DEFAULT,
                    Create.DEFAULT);
        }

        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, true, RailCrossings.DEFAULT, TRACK_AUTO, Mtr.DEFAULT);
        }

        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, boolean stations) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, stations, RailCrossings.DEFAULT, TRACK_AUTO, Mtr.DEFAULT);
        }

        /** (the record as the lines without a track kit have it) */
        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, boolean stations,
                RailCrossings crossings) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, stations, crossings, TRACK_AUTO, Mtr.DEFAULT);
        }

        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, String track) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, true, RailCrossings.DEFAULT, track, Mtr.DEFAULT);
        }

        /** (the record as this line had it before stations and crossings) */
        public Railways(boolean enabled, int poweredEvery, boolean levelCrossings, int doubleTrack, String track, Mtr mtr) {
            this(enabled, poweredEvery, levelCrossings, doubleTrack, true, RailCrossings.DEFAULT, track, mtr);
        }

        /** {@code track}: the track of an installed train mod where there is one that CityWorld can lay. */
        public static final String TRACK_AUTO = "auto";
        /** {@code track}: vanilla rails (or a rail mod's own rails through the subway's rail pools), always. */
        public static final String TRACK_VANILLA = "vanilla";

        public static final Railways DEFAULT = new Railways(java.util.Optional.empty(), 24, true, 3, true, RailCrossings.DEFAULT, TRACK_AUTO,
                Mtr.DEFAULT, Trains.DEFAULT, Create.DEFAULT, true, Subways.TRAIN_ODDS);

        public static final Codec<Railways> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled").forGetter(Railways::asked),
                Codec.intRange(8, 96).optionalFieldOf("poweredEvery", 24).forGetter(Railways::poweredEvery),
                Codec.BOOL.optionalFieldOf("levelCrossings", true).forGetter(Railways::levelCrossings),
                // a main line has two tracks, one each way (owner, 2026-12-17: "most rail lines are dual"): a line
                // with a city this many districts across or more at either end; 0: every line is single
                Codec.intRange(0, 16).optionalFieldOf("doubleTrack", 3).forGetter(Railways::doubleTrack),
                // stations by kind (worldgen/StationKinds: a building, a canopy, a forecourt, by the city's size and
                // the biome, from data/<namespace>/cityworld/station); false: the plain platform, roof and sign
                Codec.BOOL.optionalFieldOf("stations", true).forGetter(Railways::stations),
                RailCrossings.CODEC.optionalFieldOf("crossings", RailCrossings.DEFAULT).forGetter(Railways::crossings),
                // which track a line is laid in: "auto" (a train mod's own track where one is installed that
                // CityWorld knows how to lay, else rails), "vanilla" (rails always), or one kit by name ("create")
                Codec.STRING.optionalFieldOf("track", TRACK_AUTO).forGetter(Railways::track),
                Mtr.CODEC.optionalFieldOf("mtr", Mtr.DEFAULT).forGetter(Railways::mtr),
                // the trains of a line laid in a train mod's track (MTR's, Create's): which tracks run to a timetable
                // and which keep a train for a driver (integration/mtr/MtrTrains, integration/CreateTrains)
                Trains.CODEC.optionalFieldOf("trains", Trains.DEFAULT).forGetter(Railways::trains),
                Create.CODEC.optionalFieldOf("create", Create.DEFAULT).forGetter(Railways::create),
                // with Improvement Minecarts, each platform track's stop and its sign (as subways.stops); vanilla rails only
                Codec.BOOL.optionalFieldOf("stops", true).forGetter(Railways::stops),
                // with a train mod that has trains to stand on rails (Choo Choo), a station's odds of a train waiting
                // where a track ends (as subways.oddsOfTrain); vanilla rails only
                Codec.doubleRange(0, 1).optionalFieldOf("oddsOfTrain", Subways.TRAIN_ODDS).forGetter(Railways::oddsOfTrain)
        ).apply(i, Railways::new));

        /** Whether a world has them: as its settings say, else as it was made ({@code since82}: with 8.2 or later). */
        public boolean enabled(boolean since82) {
            return asked.orElse(since82);
        }

        public Railways withEnabled(boolean v) {
            return new Railways(java.util.Optional.of(v), poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, trains, create, stops, oddsOfTrain);
        }

        public Railways withCrossings(RailCrossings v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, v, track, mtr, trains, create, stops, oddsOfTrain);
        }

        public Railways withTrack(String v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, crossings, v, mtr, trains, create, stops, oddsOfTrain);
        }

        public Railways withTrains(Trains v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, v, create, stops, oddsOfTrain);
        }

        public Railways withMtr(Mtr v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, v, trains, create, stops, oddsOfTrain);
        }

        public Railways withStops(boolean v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, trains,
                    create, v, oddsOfTrain);
        }

        public Railways withOddsOfTrain(double v) {
            return new Railways(asked, poweredEvery, levelCrossings, doubleTrack, stations, crossings, track, mtr, trains,
                    create, stops, Math.max(0, Math.min(1, v)));
        }

        /**
         * {@code cities.railways.trains} (8.0): the trains a line comes with where it is laid in a train mod's track
         * (Minecraft Transit Railway's or Create's; vanilla rails have none). Every track is a line of its own, used
         * both ways, so it has one train: one that runs to a timetable to and fro between the track's platforms, or
         * one that waits for a player to drive it.
         *
         * @param service "both": a track's first track keeps a train for a driver and a main line's second track runs
         *                one to a timetable; "timetable": every track runs one to a timetable; "drive": every track
         *                keeps one for a driver; "none": no trains (the track only, as before)
         * @param siding  with Minecraft Transit Railway, the length in blocks of the siding a train is kept in, on the
         *                line's own track a little past one station's platform (the train must fit it, and the
         *                platform: forty blocks)
         */
        /**
         * {@code cities.railways.create} (8.0): the train a line in Create's track is given at a station ({@code
         * trains}), built there and put together by Create's own station once that station's ground is loaded.
         *
         * @param carriages how many carriages (each seven blocks on two bogeys: a floor of train casing, five seats;
         *                  the first and the last carriage have a controls block at the train's end, so it can be
         *                  driven either way)
         * @param dwell     seconds a train on a timetable waits at each station
         */
        public record Create(int carriages, int dwell) {

            public static final Create DEFAULT = new Create(2, 20);

            public static final Codec<Create> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.intRange(1, 4).optionalFieldOf("carriages", 2).forGetter(Create::carriages),
                    Codec.intRange(1, 600).optionalFieldOf("dwell", 20).forGetter(Create::dwell)
            ).apply(i, Create::new));
        }

        public record Trains(String service, int siding) {

            public static final String SERVICE_BOTH = "both", SERVICE_TIMETABLE = "timetable", SERVICE_DRIVE = "drive",
                    SERVICE_NONE = "none";

            public static final Trains DEFAULT = new Trains(SERVICE_BOTH, 40);

            public static final Codec<Trains> CODEC = RecordCodecBuilder.create(i -> i.group(
                    net.minecraft.util.ExtraCodecs.validate(Codec.STRING, v -> List.of(SERVICE_BOTH, SERVICE_TIMETABLE, SERVICE_DRIVE, SERVICE_NONE).contains(v)
                            ? com.mojang.serialization.DataResult.success(v)
                            : com.mojang.serialization.DataResult.error(() -> "trains.service is both, timetable, drive or none: " + v))
                            .optionalFieldOf("service", SERVICE_BOTH).forGetter(Trains::service),
                    Codec.intRange(16, 120).optionalFieldOf("siding", 40).forGetter(Trains::siding)
            ).apply(i, Trains::new));
        }

        /**
         * A line laid as Minecraft Transit Railway's rails (track "mtr", or "auto" with that mod installed): the
         * speed limits its rails are given, in kilometres an hour as MTR's own rails have them. A station's platform
         * rail is MTR's own platform rail (80).
         *
         * @param lineSpeed    the limit of a straight
         * @param bendSpeed    the limit of a bend
         * @param cars         the train in each siding ({@code trains}), car by car, as MTR names its train cars
         *                     (the dashboard's list: a cab facing forwards first, one facing backwards last)
         * @param trainsPerHour how often a track run to a timetable has a departure, in MTR's own hours (a day of
         *                     its clock is a Minecraft day: an hour is fifty seconds); a train that is late leaves as
         *                     soon as it is back, so with one train to a track anything over one keeps it running
         * @param driveSpeed   the fastest a player may drive a train, km/h
         * @param takeOver     seconds after its driver leaves it before a driven train carries on by itself
         */
        public record Mtr(int lineSpeed, int bendSpeed, List<String> cars, int trainsPerHour, int driveSpeed, int takeOver) {

            /** A Class 802 (GWR) in two short cars: 38 blocks, a platform's length. */
            public static final List<String> CARS = List.of("class_802_gwr_mini_cab_1", "class_802_gwr_mini_cab_2");

            public static final Mtr DEFAULT = new Mtr(120, 80, CARS, 8, 120, 10);

            public Mtr(int lineSpeed, int bendSpeed) {
                this(lineSpeed, bendSpeed, CARS, 8, 120, 10);
            }

            public static final Codec<Mtr> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.intRange(20, 300).optionalFieldOf("lineSpeed", 120).forGetter(Mtr::lineSpeed),
                    Codec.intRange(20, 300).optionalFieldOf("bendSpeed", 80).forGetter(Mtr::bendSpeed),
                    Codec.STRING.listOf().optionalFieldOf("cars", CARS).forGetter(Mtr::cars),
                    Codec.intRange(1, 60).optionalFieldOf("trainsPerHour", 8).forGetter(Mtr::trainsPerHour),
                    Codec.intRange(20, 300).optionalFieldOf("driveSpeed", 120).forGetter(Mtr::driveSpeed),
                    Codec.intRange(1, 600).optionalFieldOf("takeOver", 10).forGetter(Mtr::takeOver)
            ).apply(i, Mtr::new));
        }
    }

    /**
     * {@code cities.railways.crossings} (8.0): how a railway crosses the highways and the other railways
     * (worldgen/Crossings). Whether it crosses a single road on the level at all is {@code railways.levelCrossings}.
     *
     * @param roadBridges   whether a line may pass under a highway that is on the ground, the road carried over its
     *                      cutting on a bridge; off, a line goes over such a road or crosses it on the level
     * @param overEachOther whether a line may cross another line, over it on a viaduct or under it; off, a line whose
     *                      every route would cross another is not built
     * @param clearance     blocks from a line's bed up to the deck (or the other line's bed) over it, and from a deck
     *                      up to the bed of a line over it
     * @param apart         the least distance between the tracks of two lines that do not cross
     * @param detour        how much harder ground a line will take to be spared one crossing, as blocks of ground out
     *                      of level along its way: low, lines cross roads freely; high, they keep to their side
     * @param gates         whether a level crossing has its lamps, raised barriers and warning signs
     */
    public record RailCrossings(boolean roadBridges, boolean overEachOther, int clearance, int apart, int detour,
            boolean gates) {

        public static final RailCrossings DEFAULT = new RailCrossings(true, true, 8, 24, 200, true);

        public static final Codec<RailCrossings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("roadBridges", true).forGetter(RailCrossings::roadBridges),
                Codec.BOOL.optionalFieldOf("overEachOther", true).forGetter(RailCrossings::overEachOther),
                Codec.intRange(8, 12).optionalFieldOf("clearance", 8).forGetter(RailCrossings::clearance),
                Codec.intRange(16, 96).optionalFieldOf("apart", 24).forGetter(RailCrossings::apart),
                Codec.intRange(0, 5000).optionalFieldOf("detour", 200).forGetter(RailCrossings::detour),
                Codec.BOOL.optionalFieldOf("gates", true).forGetter(RailCrossings::gates)
        ).apply(i, RailCrossings::new));
    }

    public record Oceans(boolean enabled, int size, double rarity, int depth, double shelf, double rigs, double seas) {

        public static final Oceans DEFAULT = new Oceans(true, 6000, 0.5, 30, 0.1, 0.0625, 1.0);
        public static final Oceans OFF = DEFAULT.withEnabled(false);

        public static final Codec<Oceans> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Oceans::enabled),
                Codec.intRange(1024, 32768).optionalFieldOf("size", 6000).forGetter(Oceans::size),
                Codec.doubleRange(0.0, 0.95).optionalFieldOf("rarity", 0.5).forGetter(Oceans::rarity),
                Codec.intRange(8, 56).optionalFieldOf("depth", 30).forGetter(Oceans::depth),
                Codec.doubleRange(0.01, 0.5).optionalFieldOf("shelf", 0.1).forGetter(Oceans::shelf),
                // the share of the sites in a deep ocean that get an oil rig (one site in about two platmaps): every
                // one did, and an ocean is hundreds of platmaps
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("rigs", 0.0625).forGetter(Oceans::rigs),
                // 7.4: how much of the ordinary seas and lakes of CityWorld's own land is kept (1: all of it, as
                // ever). Under 1 the sea bed is raised, so the shallows fill in to buildable land and only the
                // deeper water stays: narrower seas, more city, still somewhere for a bridge
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("seas", 1.0).forGetter(Oceans::seas)
        ).apply(i, Oceans::new));

        public Oceans withEnabled(boolean v) {
            return new Oceans(v, size, rarity, depth, shelf, rigs, seas);
        }
    }

    /**
     * Which vanilla and mod structures this world places, as two lists of structure-set ids laid over a base:
     * {@code allow} adds sets the base does not hold, {@code deny} removes sets it does. Both empty (the default)
     * is the base exactly. The base is the tag {@code #cityworld:allowed} — or, with {@code placeAll} (the default
     * for a world made with 7.3 or later in a {@link #wideStyle}), every installed set but those in
     * {@code #cityworld:off_by_default} (mineshafts).
     *
     * <p>Two lists over the tag, not a full copy of it, so a world keeps following the tag for everything it
     * never touched: a mod installed later whose sets CityWorld ships as allowed still appears. This is what the
     * Customize screen's Structures page writes, and what a server sets instead of a tag datapack. An id that
     * names no installed structure set is ignored (the mod is not installed), and allowing a set does not make it
     * appear where none of its biomes exist: vanilla drops those itself.
     */
    public record Structures(java.util.List<String> allow, java.util.List<String> deny,
            java.util.Optional<Boolean> wildernessOnly, java.util.Optional<Boolean> placeAll) {

        public static final Structures DEFAULT = new Structures(java.util.List.of(), java.util.List.of(),
                java.util.Optional.empty(), java.util.Optional.empty());

        public static final Codec<Structures> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("allow", java.util.List.of()).forGetter(Structures::allow),
                Codec.STRING.listOf().optionalFieldOf("deny", java.util.List.of()).forGetter(Structures::deny),
                // every placed set keeps to the wild: never started where the city would build (a set-by-set
                // version is the tag #cityworld:wilderness_only); see CityWorldChunkGenerator.createStructures
                Codec.BOOL.optionalFieldOf("wildernessOnly").forGetter(Structures::wildernessOnly),
                // every installed set is placed but those in #cityworld:off_by_default, where false keeps to
                // #cityworld:allowed; see CityWorldChunkGenerator.onlyAllowed
                Codec.BOOL.optionalFieldOf("placeAll").forGetter(Structures::placeAll)
        ).apply(i, Structures::new));

        /**
         * Whether a world of this style, made now, takes 7.3's structure defaults when its settings do not say: every
         * installed set placed (mineshafts apart) and all of them kept to the wild. The styles that build an
         * ordinary city on ordinary ground; the ones that ARE a terrain (floating, flooded, dunes, astral, maze,
         * nature, metro) keep the tag and the city, as before.
         */
        public static boolean wideStyle(me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle style) {
            return switch (style) {
                case MODERN, APOCALYPSE, CLASSIC, DESTROYED, SPARSE -> true;
                default -> false;
            };
        }

        /**
         * Whether every placed set keeps to the wild. Neither {@code true} nor {@code false} in the settings means
         * "as this world was made": {@code fresh} for a world stamped with 7.3 or later in a {@link #wideStyle},
         * so a world made before it — which reads the same settings entry from the jar — keeps its structures
         * where its half-built platmaps already plan around them.
         */
        public boolean wildOnly(boolean fresh) {
            return wildernessOnly.orElse(fresh);
        }

        /** Whether every installed set is placed unless turned off; see {@link #wildOnly} for {@code fresh}. */
        public boolean placesAll(boolean fresh) {
            return placeAll.orElse(fresh);
        }

        /** Both answers written out, as a world that is ({@code fresh}) or is not one of 7.3's would resolve them. */
        public Structures resolved(boolean fresh) {
            return new Structures(allow, deny, java.util.Optional.of(wildOnly(fresh)),
                    java.util.Optional.of(placesAll(fresh)));
        }

        public Structures withWildernessOnly(boolean v) {
            return new Structures(allow, deny, java.util.Optional.of(v), placeAll);
        }

        /**
         * The choice that gives exactly these sets, given which the tag holds. A set this install does not have
         * (its mod is absent today) keeps whatever the previous choice said about it.
         */
        public Structures with(java.util.Map<String, Boolean> placed, java.util.Map<String, Boolean> inTag) {
            java.util.List<String> allowed = new java.util.ArrayList<>();
            java.util.List<String> denied = new java.util.ArrayList<>();
            for (String id : allow)
                if (!placed.containsKey(id))
                    allowed.add(id);
            for (String id : deny)
                if (!placed.containsKey(id))
                    denied.add(id);
            placed.forEach((id, on) -> {
                boolean tagged = inTag.getOrDefault(id, false);
                if (on && !tagged)
                    allowed.add(id);
                else if (!on && tagged)
                    denied.add(id);
            });
            java.util.Collections.sort(allowed);
            java.util.Collections.sort(denied);
            return new Structures(java.util.List.copyOf(allowed), java.util.List.copyOf(denied), wildernessOnly, placeAll);
        }

        /** Whether a set is placed: {@code inTag} is the tag's answer, which these lists overrule. */
        public boolean allows(String id, boolean inTag) {
            if (deny.contains(id))
                return false;
            return inTag || allow.contains(id);
        }

        /** These sets allowed as well (a deny still wins): what a world with deep oceans adds to the tag. */
        public Structures alsoAllowing(java.util.List<String> ids) {
            java.util.List<String> more = new java.util.ArrayList<>(allow);
            for (String id : ids)
                if (!more.contains(id))
                    more.add(id);
            return new Structures(java.util.List.copyOf(more), deny, wildernessOnly, placeAll);
        }
    }

    /**
     * The shop-fitting pass — MODERN dressing that drops a villager job-site block (cartography table
     * for a map seller, fletching table for a fletcher, …) on the ground floor of a classified shop, so
     * a store reads as its trade and a villager can claim the profession. {@code enabled} turns it on.
     * Off by default; MODERN ships it on. The classification itself (see the {@code api} package /
     * {@code /cityinfo}) is always computed — this only governs the block placement. {@code malls}:
     * shopping malls at the edge of town (modern-family only; on by default, independent of the rest).
     */
    public record Shops(boolean enabled, boolean malls, double oddsOfAtmInCivic, double oddsOfAtmInShops,
            double oddsOfAtmInMalls, int bankPlazaRadius, double oddsOfPokecenter, double oddsOfGym, int gymLeaderLevel) {

        /** The level a gym leader's party is formed at (their NPC's own level; the party rolls at challenge time). */
        public static final int GYM_LEADER_LEVEL = 25;

        /**
         * A Pokémon Center's odds per road-fronting building chunk of a lowrise/midrise/highrise district, and a gym's per
         * building chunk of a municipal district: rungs of the Customize picker. A Center or gym never floods into its
         * neighbours like an office does, so these are per building. 1/21 and 1/8 with the flood gave the owner fourteen
         * Centers in a row (2026-11-13).
         */
        public static final double POKECENTER_ODDS = 1.0 / 55.0;
        public static final double GYM_ODDS = 1.0 / 21.0;

        public static final Shops DEFAULT = new Shops(false, true, Odds.oddsSomewhatLikely, Odds.oddsUnlikely,
                Odds.oddsSomewhatUnlikely, 2, POKECENTER_ODDS, GYM_ODDS, GYM_LEADER_LEVEL);

        public static final Codec<Shops> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", false).forGetter(Shops::enabled),
                Codec.BOOL.optionalFieldOf("malls", true).forGetter(Shops::malls),
                // an ATM from #cityworld:fittings/atm (a mod's), per ground-floor chunk: of a city hall or courthouse,
                // of a shop, of a mall (Support/Atms)
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfAtmInCivic", Odds.oddsSomewhatLikely).forGetter(Shops::oddsOfAtmInCivic),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfAtmInShops", Odds.oddsUnlikely).forGetter(Shops::oddsOfAtmInShops),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfAtmInMalls", Odds.oddsSomewhatUnlikely).forGetter(Shops::oddsOfAtmInMalls),
                // with Modernlife: a paved square this many chunks round the world spawn for the bank it builds next to
                // a new player (Support/ModernlifeBank). 2 (80 blocks) is the smallest at which Modernlife's own
                // flat-land check passes first time: it samples the heights at the four corners of a 29x25 footprint
                // from the player's position, and with the spawn scatter those reach 43 blocks out; at 1 they fell
                // on the street lamps of the road in the ring and the bank walked 24 blocks south (2026-10-29). 0 = none
                Codec.intRange(0, 8).optionalFieldOf("bankPlazaRadius", 2).forGetter(Shops::bankPlazaRadius),
                // Cobblemon (Plats/Urban/PokecenterLot, GymLot): only planned while #cityworld:fittings/healing_machine
                // resolves, so these roll nothing without the mod
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfPokecenter", POKECENTER_ODDS).forGetter(Shops::oddsOfPokecenter),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfGym", GYM_ODDS).forGetter(Shops::oddsOfGym),
                Codec.intRange(1, 100).optionalFieldOf("gymLeaderLevel", GYM_LEADER_LEVEL).forGetter(Shops::gymLeaderLevel)
        ).apply(i, Shops::new));
    }

    // --- how hard the ruined styles hit (its own group; would overflow Terrain's 16-field codec cap) --

    /**
     * Fine control over demolition, for the decayed styles. {@code buildingIntensity} / {@code roadIntensity}
     * scale HOW ruined a decayed building / road is — the number and size of the collapse holes (1.0 = the
     * tuned default, below 1 = lighter wear, above 1 = heavier rubble). {@code oddsOfDecayFire} is the fraction
     * of collapsed rubble that catches fire (a netherrack+fire ember), and only bites when the style also keeps
     * decay fires ({@code includeDecayedFires}). {@code oddsOfPristineRoad} spares a fraction of roads intact —
     * the road counterpart of {@code oddsOfPristineBuilding}.
     *
     * <p>The world styles set their own intensity: APOCALYPSE is a slow, gentle decay that nature reclaims
     * (low intensity, no fire); DESTROYED is heavy nuke/invasion damage (high intensity, fire on). In an APOCALYPSE
     * made with 8.2 or later that is only where these are left at their defaults ({@code CityWorldSettings.takeOwnDecay}).
     *
     * <p>{@code vaults} and {@code hiddenSpawners} (7.7) are what only an Apocalypse had, as switches: the vaults
     * under the wild hills, and the zombie spawners hidden in buildings' cellars. Each is left out to have it as the
     * style would ({@code CityWorldGenerator.hasVaults}, {@code hidesSpawners}), or true or false to say so.
     *
     * <p>{@code railways} (8.2) is what becomes of the railways on the ground and up on their arches where roads and
     * buildings decay ({@code worldgen/RailRuin}), and {@code highways} (8.2) of the highways between cities on vanilla
     * land where roads do ({@code worldgen/HighwayRuin}); those on CityWorld's own land are streets, and decay as one.
     * {@code cables} (8.2) is the share of the cables a pack strings over the streets that hang broken there, their ends
     * loose ({@code worldgen/Spawns}: {@code cityworld_broken} in the bracket's data, for the pack's renderer to draw).
     * {@code freestanding} (8.2) is how hard what stands by itself is hit (silos, tanks, gasometers, domes, monuments:
     * {@code Support/Wreck}), as a share of the holes a building as tall gets; the same number would leave nothing of them.
     */
    public record Decay(double buildingIntensity, double roadIntensity, double oddsOfDecayFire,
            double oddsOfPristineRoad, java.util.Optional<Boolean> vaults,
            java.util.Optional<Boolean> hiddenSpawners, RailDecay railways, HighwayDecay highways, double cables,
            double freestanding) {

        /** The share of the cables strung over a ruined street that have parted. */
        public static final double DEFAULT_CABLES = 0.4;
        /** The holes in a silo or a monument, as a share of what a building as tall gets. */
        public static final double DEFAULT_FREESTANDING = 0.5;

        public Decay(double buildingIntensity, double roadIntensity, double oddsOfDecayFire, double oddsOfPristineRoad,
                java.util.Optional<Boolean> vaults, java.util.Optional<Boolean> hiddenSpawners) {
            this(buildingIntensity, roadIntensity, oddsOfDecayFire, oddsOfPristineRoad, vaults, hiddenSpawners, RailDecay.DEFAULT,
                    HighwayDecay.DEFAULT, DEFAULT_CABLES, DEFAULT_FREESTANDING);
        }

        public Decay(double buildingIntensity, double roadIntensity, double oddsOfDecayFire, double oddsOfPristineRoad) {
            this(buildingIntensity, roadIntensity, oddsOfDecayFire, oddsOfPristineRoad, java.util.Optional.empty(),
                    java.util.Optional.empty());
        }

        /** 1.0 = the tuned baseline severity; scales the number + radius of the collapse holes. */
        public static final double DEFAULT_INTENSITY = 1.0;
        /** Matches the value the demolition pass used before this knob existed (behaviour-preserving default). */
        public static final double DEFAULT_ODDS_OF_DECAY_FIRE = Odds.oddsSomewhatUnlikely;

        public static final Decay DEFAULT = new Decay(DEFAULT_INTENSITY, DEFAULT_INTENSITY,
                DEFAULT_ODDS_OF_DECAY_FIRE, 0.0);

        public static final Codec<Decay> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("buildingIntensity", DEFAULT_INTENSITY).forGetter(Decay::buildingIntensity),
                Codec.DOUBLE.optionalFieldOf("roadIntensity", DEFAULT_INTENSITY).forGetter(Decay::roadIntensity),
                Codec.DOUBLE.optionalFieldOf("oddsOfDecayFire", DEFAULT_ODDS_OF_DECAY_FIRE).forGetter(Decay::oddsOfDecayFire),
                Codec.DOUBLE.optionalFieldOf("oddsOfPristineRoad", 0.0).forGetter(Decay::oddsOfPristineRoad),
                Codec.BOOL.optionalFieldOf("vaults").forGetter(Decay::vaults),
                Codec.BOOL.optionalFieldOf("hiddenSpawners").forGetter(Decay::hiddenSpawners),
                RailDecay.CODEC.optionalFieldOf("railways", RailDecay.DEFAULT).forGetter(Decay::railways),
                HighwayDecay.CODEC.optionalFieldOf("highways", HighwayDecay.DEFAULT).forGetter(Decay::highways),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("cables", DEFAULT_CABLES).forGetter(Decay::cables),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("freestanding", DEFAULT_FREESTANDING).forGetter(Decay::freestanding)
        ).apply(i, Decay::new));
    }

    /**
     * {@code decay.railways} (8.2): a railway where nobody has looked after it. Each is a share at an intensity of 1
     * and goes up and down with {@code roadIntensity} (the track) or {@code buildingIntensity} (what is built).
     *
     * @param gaps    the share of a track's lengths of eight rails that have a piece missing
     * @param holes   how much of what is built has gone: a piece out of a viaduct's edge, a station's roof and glass,
     *                parapets, fences, the posts of a level crossing (0: all of it stands)
     * @param growth  the share of the track's bed that has turned to earth, grass and moss, where the world overgrows; over 0
     *                the trees have closed over the line too (nothing goes by to keep them back)
     * @param trains  whether a train standing in a ruined place may run by itself, as one in a living city does; off,
     *                it stands where it was left until somebody drives it
     * @param trees   how thickly trees have come up on the bed and beside it, where the world overgrows (0: none)
     */
    public record RailDecay(double gaps, double holes, double growth, boolean trains, double trees) {
        public static final RailDecay DEFAULT = new RailDecay(0.6, 0.5, 0.4, false, 1.0);
        public static final Codec<RailDecay> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("gaps", 0.6).forGetter(RailDecay::gaps),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("holes", 0.5).forGetter(RailDecay::holes),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("growth", 0.4).forGetter(RailDecay::growth),
                Codec.BOOL.optionalFieldOf("trains", false).forGetter(RailDecay::trains),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("trees", 1.0).forGetter(RailDecay::trees)
        ).apply(i, RailDecay::new));
    }

    /**
     * {@code decay.highways} (8.2): a highway between cities apart where nobody has looked after it. Each is a share at a
     * {@code roadIntensity} of 1, and goes up and down with it (but {@code growth}, which goes by whether the world
     * overgrows). {@code decay.oddsOfPristineRoad} spares that share of it, a stretch at a time.
     *
     * @param wear   the share of the surface broken up: cobbles, gravel, a pothole; and how far its lines have faded
     * @param holes  how much of what is built has gone: a piece out of a bridge's side, railings, the barrier down the
     *               middle, a tunnel's lining and lamps, the signs (0: all of it stands)
     * @param growth the share of the surface that has come up in earth, grass and moss
     * @param trees  how thickly trees have come up at its edges, down its middle and now and then in a lane, where the world
     *               overgrows (0: none); 1 is about seven to each 16 blocks of a wide road through a wood
     */
    public record HighwayDecay(double wear, double holes, double growth, double trees) {
        public static final HighwayDecay DEFAULT = new HighwayDecay(0.5, 0.6, 0.25, 1.0);
        public static final Codec<HighwayDecay> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("wear", 0.5).forGetter(HighwayDecay::wear),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("holes", 0.6).forGetter(HighwayDecay::holes),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("growth", 0.25).forGetter(HighwayDecay::growth),
                Codec.doubleRange(0.0, 4.0).optionalFieldOf("trees", 1.0).forGetter(HighwayDecay::trees)
        ).apply(i, HighwayDecay::new));
    }

    /**
     * Zones (7.7): the world dealt into stretches that are each drawn their own way. {@code mix} is which kinds
     * of zone and in what shares, by id and weight: {@code {"standing": 1, "ruined": 2, "yourpack:elves": 1}} (a
     * bare name is one of CityWorld's own three; the rest are a datapack's, {@code worldgen/ZoneKinds}). Left out,
     * the mix is every installed zone that asks for a share (none, without such a pack); {@code {}} is no zones
     * whatever is installed. With no zones the whole world is what its settings make it, as before.
     * {@code size} is how far across a zone is, in districts (a district is 160 blocks); a zone is whole
     * districts, so no building is half in one. {@code by} is what a zone follows: {@code area} (patches of
     * districts), {@code city} (a city on vanilla land is one zone, whole; the wild between cities is none), or
     * {@code auto}: by city on vanilla land, by area on CityWorld's own.
     */
    public record Zones(java.util.Optional<java.util.Map<String, Double>> mix, int size, String by) {
        public static final Zones DEFAULT = new Zones(java.util.Optional.empty(), 4, "auto");
        public static final Codec<Zones> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0.0, 100.0)).optionalFieldOf("mix").forGetter(Zones::mix),
                Codec.intRange(1, 32).optionalFieldOf("size", 4).forGetter(Zones::size),
                Codec.STRING.optionalFieldOf("by", "auto").forGetter(Zones::by)
        ).apply(i, Zones::new));
    }

    // --- who turns up, and how often -----------------------------------------------------------

    /**
     * How many residents are tried for, each of whom then rolls {@code spawnBeings} (7.4). {@code streets}: tries on
     * each city road chunk (0.25 is one try on a chunk in four; 2 is two on every chunk). {@code floors}: tries on
     * each floor of each chunk of an occupied building (offices, flats, shops, civic buildings, works; 1/64 as
     * shipped). {@code places}: the chance that a workplace's one standing spot is tried at all (a factory floor, a
     * storage yard, a subway hall, a mall unit).
     *
     * <p>Why: until 7.4 a street's residents were all but never placed. The roll first asked for the chosen spot
     * to be a solid block and then for the same spot to be empty air (so in the original plugin too), so "Beings:
     * Always" gave 48 villagers in 961 chunks of city. With the first test put right the same settings gave 273;
     * these numbers bring the default back to a little more than it was and leave the rest to the player (owner,
     * 2026-11-28, from a player's "the city is like a ghost town even at maximum").
     */
    public record Residents(double streets, double floors, double places) {
        public static final Residents DEFAULT = new Residents(0.25, 1.0 / 64.0, 0.5);
        public static final Codec<Residents> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 16.0).optionalFieldOf("streets", 0.25).forGetter(Residents::streets),
                Codec.doubleRange(0.0, 16.0).optionalFieldOf("floors", 1.0 / 64.0).forGetter(Residents::floors),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("places", 0.5).forGetter(Residents::places))
                .apply(i, Residents::new));
    }

    public record Spawns(
            double spawnBeings,
            double spawnBaddies,
            double spawnAnimals,
            double spawnVagrants,
            boolean nameVillagers,
            boolean showVillagersNames,
            boolean wildAnimals,
            boolean cityAnimals,
            Residents residents) {

        public static final Spawns DEFAULT = new Spawns(
                Odds.oddsLikely, Odds.oddsPrettyUnlikely, Odds.oddsVeryLikely, Odds.oddsSomewhatUnlikely, true, true,
                true, false, Residents.DEFAULT);

        public static final Codec<Spawns> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("spawnBeings", Odds.oddsLikely).forGetter(Spawns::spawnBeings),
                Codec.DOUBLE.optionalFieldOf("spawnBaddies", Odds.oddsPrettyUnlikely).forGetter(Spawns::spawnBaddies),
                Codec.DOUBLE.optionalFieldOf("spawnAnimals", Odds.oddsVeryLikely).forGetter(Spawns::spawnAnimals),
                Codec.DOUBLE.optionalFieldOf("spawnVagrants", Odds.oddsSomewhatUnlikely).forGetter(Spawns::spawnVagrants),
                Codec.BOOL.optionalFieldOf("nameVillagers", true).forGetter(Spawns::nameVillagers),
                Codec.BOOL.optionalFieldOf("showVillagersNames", true).forGetter(Spawns::showVillagersNames),
                // vanilla's own animals at generation, by biome: in the wild (non-built chunks), and in the open
                // ground of a city (streets, parks, plazas; never on a roof)
                Codec.BOOL.optionalFieldOf("wildAnimals", true).forGetter(Spawns::wildAnimals),
                Codec.BOOL.optionalFieldOf("cityAnimals", false).forGetter(Spawns::cityAnimals),
                Residents.CODEC.optionalFieldOf("residents", Residents.DEFAULT).forGetter(Spawns::residents)
        ).apply(i, Spawns::new));
    }

    // --- chests and spawners -------------------------------------------------------------------

    public record Treasures(
            boolean treasuresInMines,
            boolean spawnersInMines,
            boolean treasuresInBunkers,
            boolean spawnersInBunkers,
            boolean treasuresInSewers,
            boolean spawnersInSewers,
            boolean treasuresInBuildings,
            double oddsOfTreasureInMines,
            double oddsOfTreasureInBunkers,
            double oddsOfTreasureInSewers,
            double oddsOfTreasureInBuildings,
            double oddsOfAlcoveInMines,
            // how often a MODERN or APOCALYPSE world's everyday container (building, nightstand, kitchen) also holds a
            // find: it rolls chests/<style>/<name>_find instead of chests/<style>/<name> (LootProvider_LootTable)
            double oddsOfFinds,
            // how a building's rooms are dressed (7.4): the second pass's share, pets, room files
            Interiors interiors) {

        public static final Treasures DEFAULT = new Treasures(
                true, true, true, true, true, true, true,
                Odds.oddsLikely, Odds.oddsLikely, Odds.oddsLikely, Odds.oddsLikely, Odds.oddsLikely,
                Odds.oddsVeryUnlikely, Interiors.DEFAULT);

        public static final Codec<Treasures> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("treasuresInMines", true).forGetter(Treasures::treasuresInMines),
                Codec.BOOL.optionalFieldOf("spawnersInMines", true).forGetter(Treasures::spawnersInMines),
                Codec.BOOL.optionalFieldOf("treasuresInBunkers", true).forGetter(Treasures::treasuresInBunkers),
                Codec.BOOL.optionalFieldOf("spawnersInBunkers", true).forGetter(Treasures::spawnersInBunkers),
                Codec.BOOL.optionalFieldOf("treasuresInSewers", true).forGetter(Treasures::treasuresInSewers),
                Codec.BOOL.optionalFieldOf("spawnersInSewers", true).forGetter(Treasures::spawnersInSewers),
                Codec.BOOL.optionalFieldOf("treasuresInBuildings", true).forGetter(Treasures::treasuresInBuildings),
                Codec.DOUBLE.optionalFieldOf("oddsOfTreasureInMines", Odds.oddsLikely).forGetter(Treasures::oddsOfTreasureInMines),
                Codec.DOUBLE.optionalFieldOf("oddsOfTreasureInBunkers", Odds.oddsLikely).forGetter(Treasures::oddsOfTreasureInBunkers),
                Codec.DOUBLE.optionalFieldOf("oddsOfTreasureInSewers", Odds.oddsLikely).forGetter(Treasures::oddsOfTreasureInSewers),
                Codec.DOUBLE.optionalFieldOf("oddsOfTreasureInBuildings", Odds.oddsLikely).forGetter(Treasures::oddsOfTreasureInBuildings),
                Codec.DOUBLE.optionalFieldOf("oddsOfAlcoveInMines", Odds.oddsLikely).forGetter(Treasures::oddsOfAlcoveInMines),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("oddsOfFinds", Odds.oddsVeryUnlikely).forGetter(Treasures::oddsOfFinds),
                Interiors.CODEC.optionalFieldOf("interiors", Interiors.DEFAULT).forGetter(Treasures::interiors)
        ).apply(i, Treasures::new));
    }

    /**
     * How a building's rooms are dressed (7.4; GitHub issue #11). {@code clutter}: the share of the places the second
     * furnishing pass would dress (a room on bare floor, a seat with its table, a lamp or a plant) that it does, 1 as
     * ever, 0 none. {@code pets}: the chance a home (a house, a floor of flats) has one, from
     * {@code #cityworld:decor/pet} (empty as shipped). {@code roomFiles}: whether {@code cityworld:room} files are
     * offered (RoomFiles).
     */
    public record Interiors(double clutter, double pets, boolean roomFiles, Flats flats, Lights lights,
            Bathrooms bathrooms, Kitchens kitchens, WorkplaceSettings.Offices offices, WorkplaceSettings.Shops shops,
            Vacant vacant, WorkplaceSettings.Civic civic, WorkplaceSettings.Warehouses warehouses,
            WorkplaceSettings.Factories factories, boolean schematics) {
        public static final double PETS = 1.0 / 8.0;
        public static final Interiors DEFAULT = new Interiors(1.0, PETS, true, Flats.DEFAULT, Lights.DEFAULT,
                Bathrooms.DEFAULT, Kitchens.DEFAULT, WorkplaceSettings.Offices.DEFAULT, WorkplaceSettings.Shops.DEFAULT,
                Vacant.DEFAULT, WorkplaceSettings.Civic.DEFAULT, WorkplaceSettings.Warehouses.DEFAULT,
                WorkplaceSettings.Factories.DEFAULT, true);
        public static final Codec<Interiors> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("clutter", 1.0).forGetter(Interiors::clutter),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("pets", PETS).forGetter(Interiors::pets),
                Codec.BOOL.optionalFieldOf("roomFiles", true).forGetter(Interiors::roomFiles),
                Flats.CODEC.optionalFieldOf("flats", Flats.DEFAULT).forGetter(Interiors::flats),
                Lights.CODEC.optionalFieldOf("lights", Lights.DEFAULT).forGetter(Interiors::lights),
                Bathrooms.CODEC.optionalFieldOf("bathrooms", Bathrooms.DEFAULT).forGetter(Interiors::bathrooms),
                Kitchens.CODEC.optionalFieldOf("kitchens", Kitchens.DEFAULT).forGetter(Interiors::kitchens),
                WorkplaceSettings.Offices.CODEC.optionalFieldOf("offices", WorkplaceSettings.Offices.DEFAULT).forGetter(Interiors::offices),
                WorkplaceSettings.Shops.CODEC.optionalFieldOf("shops", WorkplaceSettings.Shops.DEFAULT).forGetter(Interiors::shops),
                Vacant.CODEC.optionalFieldOf("vacant", Vacant.DEFAULT).forGetter(Interiors::vacant),
                WorkplaceSettings.Civic.CODEC.optionalFieldOf("civic", WorkplaceSettings.Civic.DEFAULT).forGetter(Interiors::civic),
                WorkplaceSettings.Warehouses.CODEC.optionalFieldOf("warehouses", WorkplaceSettings.Warehouses.DEFAULT).forGetter(Interiors::warehouses),
                WorkplaceSettings.Factories.CODEC.optionalFieldOf("factories", WorkplaceSettings.Factories.DEFAULT).forGetter(Interiors::factories),
                Codec.BOOL.optionalFieldOf("schematics", true).forGetter(Interiors::schematics)
        ).apply(i, Interiors::new));
    }

    /**
     * The floors of a building to let (8.2, in worlds made with it; Support/FitVacant): open and mostly bare, with
     * somebody's move going on. {@code bare}: off, they are furnished as before 8.2, with the odds and ends of any
     * floor. {@code busy}: the share of floors with anything on them at all, for each chunk of the building (half as
     * many again on the ground floor); {@code heaps}: the most heaps of boxes or furniture on one; {@code decorators}:
     * the chance that one of them is the decorators' corner; {@code loot}: the share of the boxes that hold the
     * storage shed's loot (the other containers hold what the building's do).
     */
    public record Vacant(boolean bare, double busy, int heaps, double decorators, double loot) {
        public static final Vacant DEFAULT = new Vacant(true, 0.5, 3, 0.2, 0.1);
        public static final Codec<Vacant> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("bare", true).forGetter(Vacant::bare),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("busy", 0.5).forGetter(Vacant::busy),
                Codec.intRange(0, 8).optionalFieldOf("heaps", 3).forGetter(Vacant::heaps),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("decorators", 0.2).forGetter(Vacant::decorators),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("loot", 0.1).forGetter(Vacant::loot)
        ).apply(i, Vacant::new));
    }

    /**
     * A bathroom by its size (8.2, in worlds made with it; Support/FitBathroom). {@code fitted}: off, bathrooms are
     * furnished as before 8.2. A bathroom always has a toilet and a basin where there is room; one whose floor is
     * under {@code bath} cells has a shower, from {@code bath} a bath in its place, from {@code both} a bath and a
     * shower. {@code cabinet}: the chance of a cabinet on the wall in the cell above the basin; {@code towelRack}:
     * of a towel rack on a free piece of wall; {@code laundry}: of a washing machine in a bathroom that has a bath,
     * where the home's kitchen has none ({@code #cityworld:furniture/washer}, empty as shipped: then none).
     * {@code frosted}: its windows, and those of an office's washroom, are of frosted glass (Support/FrostedGlass).
     */
    public record Bathrooms(boolean fitted, int bath, int both, double cabinet, double towelRack, double laundry,
            boolean frosted) {
        public static final Bathrooms DEFAULT = new Bathrooms(true, 12, 20, 0.85, 0.85, 0.5, true);
        public static final Codec<Bathrooms> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("fitted", true).forGetter(Bathrooms::fitted),
                Codec.intRange(1, 256).optionalFieldOf("bath", 12).forGetter(Bathrooms::bath),
                Codec.intRange(1, 256).optionalFieldOf("both", 20).forGetter(Bathrooms::both),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("cabinet", 0.85).forGetter(Bathrooms::cabinet),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("towelRack", 0.85).forGetter(Bathrooms::towelRack),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("laundry", 0.5).forGetter(Bathrooms::laundry),
                Codec.BOOL.optionalFieldOf("frosted", true).forGetter(Bathrooms::frosted)
        ).apply(i, Bathrooms::new));
    }

    /**
     * A kitchen as a run of units (8.2, in worlds made with it; Support/FitKitchen). {@code fitted}: off, kitchens
     * are furnished as before 8.2. {@code hood}: the chance of a hood on the wall over the cooker. {@code wallUnits}:
     * the share of the run's cells with a wall unit over them; {@code shelves}: the share of the rest with a shelf;
     * {@code racks}: the chance, for each cell of worktop, of a spice or knife rack on the wall behind it;
     * {@code clutter}: the chance, for each cell of worktop left bare, of a small appliance or a jar on it (never on
     * the sink or the cooker). {@code laundry}: the floor, in cells, from which a kitchen has a washing machine and
     * a dryer; {@code corner}: the floor from which its run turns the corner onto a second wall; {@code shared}: the
     * longest run, in cells, in a room that is lived in too (a studio, a living room with no kitchen beside it).
     */
    public record Kitchens(boolean fitted, double hood, double wallUnits, double shelves, double racks, double clutter,
            int laundry, int corner, int shared) {
        public static final Kitchens DEFAULT = new Kitchens(true, 0.6, 0.6, 0.5, 0.25, 0.35, 20, 24, 5);
        public static final Codec<Kitchens> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("fitted", true).forGetter(Kitchens::fitted),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("hood", 0.6).forGetter(Kitchens::hood),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("wallUnits", 0.6).forGetter(Kitchens::wallUnits),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("shelves", 0.5).forGetter(Kitchens::shelves),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("racks", 0.25).forGetter(Kitchens::racks),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("clutter", 0.35).forGetter(Kitchens::clutter),
                Codec.intRange(1, 256).optionalFieldOf("laundry", 20).forGetter(Kitchens::laundry),
                Codec.intRange(1, 256).optionalFieldOf("corner", 24).forGetter(Kitchens::corner),
                Codec.intRange(2, 14).optionalFieldOf("shared", 5).forGetter(Kitchens::shared)
        ).apply(i, Kitchens::new));
    }

    /**
     * Strip lights (8.2), for a pack that has them ({@code #cityworld:light/strip}, and a broken one in
     * {@code #cityworld:light/strip_broken}; both empty as shipped, and then none of this is read).
     * {@code strips}: the share of the floors of offices, shops and works lit by strips on the ceiling in place of
     * hanging lights, in worlds made with 8.2. {@code flickering}: the share of those strips that are the broken
     * one. {@code subwayFlickering}: the same for the strips along a subway's walls, which stand where the end
     * rods did (in a ruined subway two in five are gone and two in five broken, whatever this says).
     */
    public record Lights(double strips, double flickering, double subwayFlickering) {
        public static final Lights DEFAULT = new Lights(0.8, 0.06, 0.04);
        public static final Codec<Lights> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("strips", 0.8).forGetter(Lights::strips),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("flickering", 0.06).forGetter(Lights::flickering),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("subwayFlickering", 0.04).forGetter(Lights::subwayFlickering)
        ).apply(i, Lights::new));
    }

    /**
     * A floor of flats, planned (8.2, in worlds made with it; Support/FlatPlan): a hall from the stairs, flats with
     * one front door each, rooms that open only into their own flat. {@code planned}: off, such a floor is laid on
     * the grid every other floor has. {@code flatSize}: the floor, in blocks, above which a flat is cut in two.
     * {@code roomSize}: about the floor one room has (a flat has its floor over this many rooms, five at most).
     * {@code studios}: a block of one chunk, and a storey too narrow for a hall with flats off it, is a studio: one
     * open room round the stairwell, a lobby and a bathroom its only walls, and the block's stairs are the kind
     * entered and left at one end. Off, such floors keep the grid and the stairs are of any kind.
     * {@code lobbies}: the block's ground floor is one open lobby, the stairs standing in it, a clear way from
     * each street door to them, places to sit and to eat. Off, it keeps the grid of lounges.
     * {@code storage}: what a floor too small even for a studio is. {@code bathroomFrom}: the floor from which a
     * flat has a bathroom: one of three rooms or more has a room for it, a smaller one a small one set in it.
     */
    public record Flats(boolean planned, int flatSize, int roomSize, boolean studios, boolean lobbies, Storage storage,
            int bathroomFrom) {
        public static final Flats DEFAULT = new Flats(true, 90, 26, true, true, Storage.DEFAULT, 20);
        public static final Codec<Flats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("planned", true).forGetter(Flats::planned),
                Codec.intRange(30, 250).optionalFieldOf("flatSize", 90).forGetter(Flats::flatSize),
                Codec.intRange(9, 80).optionalFieldOf("roomSize", 26).forGetter(Flats::roomSize),
                Codec.BOOL.optionalFieldOf("studios", true).forGetter(Flats::studios),
                Codec.BOOL.optionalFieldOf("lobbies", true).forGetter(Flats::lobbies),
                Storage.CODEC.optionalFieldOf("storage", Storage.DEFAULT).forGetter(Flats::storage),
                Codec.intRange(0, 256).optionalFieldOf("bathroomFrom", 20).forGetter(Flats::bathroomFrom)
        ).apply(i, Flats::new));
    }

    /**
     * The storage floors of a block of flats (8.2; Support/FitStore): a storey that stands alone (no other chunk of
     * the building beside it) and is too small to live on, because no studio can be planned there or its one room
     * would have under {@code studioSize} cells of floor. {@code floors}: the share of such storeys that are storage;
     * the rest keep what they had, the grid. {@code fill}: how much of the wall is filled with boxes and racks, here
     * and in the store rooms off a floor's hall; {@code loot}: the share of those boxes and shelves that hold the
     * storage shed's loot. {@code caretaker}: the chance that the lowest storage floor of a building has a
     * caretaker's corner; {@code boiler}: that its top floor, when that is one, has the boiler.
     */
    public record Storage(double floors, int studioSize, double fill, double loot, double caretaker, double boiler) {
        public static final Storage DEFAULT = new Storage(1.0, 30, 0.8, 0.2, 1.0, 1.0);
        public static final Codec<Storage> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("floors", 1.0).forGetter(Storage::floors),
                Codec.intRange(0, 256).optionalFieldOf("studioSize", 30).forGetter(Storage::studioSize),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("fill", 0.8).forGetter(Storage::fill),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("loot", 0.2).forGetter(Storage::loot),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("caretaker", 1.0).forGetter(Storage::caretaker),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("boiler", 1.0).forGetter(Storage::boiler)
        ).apply(i, Storage::new));
    }

    // --- trees, ground cover, floating subsurface, ruralness, building height -------------------

    /**
     * @param maxBuildingFloors the tallest a building may rise, in floors above street level (4
     *        blocks each). 20 is CLASSIC's 1.14 default (~Y144); MODERN ships a taller default so
     *        highrises use the -64..319 headroom. The generator raises the building Y ceiling to fit
     *        this, clamped to the world's actual ceiling.
     */
    /**
     * Who decorates wild (nature) land in the MODERN family — CityWorld, vanilla, or both.
     *
     * <p>Only meaningful on MODERN/APOCALYPSE nature lots. City, road and structure land is always
     * CityWorld's alone: vanilla decoration would carve lakes and plant trees through a build.
     */
    public enum WildDecoration {
        /** Both passes run. The default, and the densest — CityWorld's cover under vanilla's. */
        BOTH,
        /** CityWorld's cover only; vanilla's biome features are skipped on wild land. */
        CITYWORLD,
        /**
         * Vanilla's biome features only — and whatever biome mods add, which is the point of having it.
         * CityWorld's surface pass is skipped entirely on wild land, so its cactus and its MODERN
         * blue-ice peaks go too; peaks get vanilla's snow instead. (No CityWorld ice also means the
         * illegal snow-on-ice state cannot arise, so nothing is lost but the look.)
         */
        VANILLA
    }

    public record World(
            TreeStyle treeStyle,
            double spawnTrees,
            SubSurfaceStyle subSurfaceStyle,
            double ruralnessLevel,
            int maxBuildingFloors,
            boolean broadcastSpecialPlaces,
            java.util.List<String> announcedLandmarks,
            boolean useModdedBiomes,
            WildDecoration wildDecoration,
            double climateWarmth,
            double biomeScale,
            double moddedBiomeShare,
            String packPreset,
            int moddedBiomeGrain,
            String look,
            String schematics) {

        /**
         * Which schematics a world builds with (7.4), while {@code features.includeSchematics} is on:
         * {@code all} (CityWorld's bundled ones and yours, among its own buildings: as ever), {@code own} (only
         * yours — the config folder's and any datapack's — among its own buildings), {@code only} (only yours and
         * nothing else in the city: CityWorld builds none of its own buildings there, and your schematics are laid
         * again and again until no lot is left that one fits).
         */
        public static final String DEFAULT_SCHEMATICS = "all";

        /**
         * How far the temperature field leans warm, {@code 0.0} (unchanged) to about {@code 0.5}.
         *
         * <p>Applied as an exponent, {@code t' = t^(1 - warmth)}, so the <em>range</em> is untouched —
         * 0 stays 0 and 1 stays 1 — while the average moves up. A flat offset would have clipped the
         * hot end and deleted the coldest ground instead. The default {@code 0.25} lifts the mean by
         * roughly 14%, which is the owner's "10–20%" after a dozen worlds read too cold.
         */
        public static final double DEFAULT_CLIMATE_WARMTH = 0.25;

        /**
         * How large biome regions are, as a multiplier. {@code 1.5} is the default — the owner played
         * several worlds at each step and this is where the map reads best; {@code 1.0} is the older,
         * tighter default and {@code 3.0} gives continent-sized regions.
         *
         * <p>Divides the frequency of the temperature, humidity, erosion and weirdness fields, and
         * widens the continentalness smoothing window to match — all four axes together, because
         * scaling some and not others would just change which biome you get rather than how big it is.
         */
        public static final double DEFAULT_BIOME_SCALE = 1.5;

        /**
         * How much land a biome mod may own outright, {@code 0.0}–{@code 1.0}, where CityWorld's own
         * palette would otherwise have won.
         *
         * <p><b>This exists because reach and range turned out to be different problems.</b> A modded
         * biome is normally picked only when it beats every vanilla point in the climate lookup, and 25
         * of BoP's biomes were measured overlapping CityWorld's emitted ranges on every axis yet never
         * winning, because a nearer neighbour always existed. No amount of widening reaches those. On
         * the reserved share the same lookup runs with vanilla's points removed, so they compete only
         * with each other.
         *
         * <p>{@code 0.35} by default — enough that a mod's long tail actually appears, while CityWorld
         * still names about two thirds of the ground it would have. {@code 0.0} restores the previous
         * behaviour exactly (modded biomes only where they outright win); {@code 1.0} gives every
         * contested column to the mod, which is a fair choice for a "play BoP with cities" world.
         */
        public static final double DEFAULT_MODDED_SHARE = 0.35;

        /** CLASSIC's default building-floor cap — the old hardcoded {@code absoluteAbsoluteMaximumFloorsAbove}. */
        public static final int DEFAULT_MAX_BUILDING_FLOORS = 20;

        /**
         * Which landmark kinds may chat-announce when {@code broadcastSpecialPlaces} is on — the genuine
         * rares by default; a server owner can widen or narrow the list per world. Known keys:
         * {@code airship, saucer, vault, zoo, biodome, hospital, schematic, mall} (default on) and
         * {@code castle, oilplatform, radiotower, bunker, museum, mineentrance, campground, shack,
         * balloon, fishpond, vaultroad, hospitaldept, subway} (default off). Everything always logs at debug.
         */
        public static final java.util.List<String> DEFAULT_ANNOUNCED = java.util.List.of(
                "airship", "saucer", "vault", "zoo", "biodome", "hospital", "schematic", "mall", "pokecenter", "gym");

        /**
         * The world preset CityWorld reads the pack's overworld from (see {@code worldgen/PresetBiomes}). Vanilla
         * land takes its noise settings and biome source from it; CityWorld's land offers the foreign biomes it
         * declares through {@code moddedBiomeShare}, exactly as TerraBlender's. Datapack biome mods (Terralith,
         * Grand Terrain) rewrite {@code minecraft:normal}; a pack that wants another preset's land names it here.
         * Blank reads no preset: vanilla's registry entries, as every world before 6.11.
         */
        public static final String DEFAULT_PACK_PRESET = "minecraft:normal";

        /**
         * The cell, in blocks, a mod's biome is decided for: the climate is read at the cell's (warped) centre and
         * the answer stands for the whole cell. Per column, a foreign biome's narrow climate box wins for a few
         * blocks at its edges, and the regional share tessellates a mod's close points into slivers — haunted
         * forests "a few blocks across, inside the city" (owner, 2026-10-30; 36% of patches two chunks or less).
         * 1 = every column for itself (the 6.10 behaviour).
         */
        public static final int DEFAULT_MODDED_GRAIN = 64;

        public static final World DEFAULT = new World(TreeStyle.NORMAL, Odds.oddsLikely, SubSurfaceStyle.LAND, 0.0,
                DEFAULT_MAX_BUILDING_FLOORS, false, DEFAULT_ANNOUNCED, true, WildDecoration.BOTH,
                DEFAULT_CLIMATE_WARMTH, DEFAULT_BIOME_SCALE, DEFAULT_MODDED_SHARE, DEFAULT_PACK_PRESET, DEFAULT_MODDED_GRAIN,
                "", DEFAULT_SCHEMATICS);

        private static final Codec<TreeStyle> TREE_STYLE_CODEC = Codec.STRING.xmap(
                s -> parseEnum(TreeStyle.class, s, TreeStyle.NORMAL), TreeStyle::name);
        private static final Codec<WildDecoration> WILD_DECORATION_CODEC = Codec.STRING.xmap(
                s -> parseEnum(WildDecoration.class, s, WildDecoration.BOTH), WildDecoration::name);
        private static final Codec<SubSurfaceStyle> SUBSURFACE_CODEC = Codec.STRING.xmap(
                s -> parseEnum(SubSurfaceStyle.class, s, SubSurfaceStyle.LAND), SubSurfaceStyle::name);

        public static final Codec<World> CODEC = RecordCodecBuilder.create(i -> i.group(
                TREE_STYLE_CODEC.optionalFieldOf("treeStyle", TreeStyle.NORMAL).forGetter(World::treeStyle),
                Codec.DOUBLE.optionalFieldOf("spawnTrees", Odds.oddsLikely).forGetter(World::spawnTrees),
                SUBSURFACE_CODEC.optionalFieldOf("subSurfaceStyle", SubSurfaceStyle.LAND).forGetter(World::subSurfaceStyle),
                Codec.DOUBLE.optionalFieldOf("ruralnessLevel", 0.0).forGetter(World::ruralnessLevel),
                Codec.INT.optionalFieldOf("maxBuildingFloors", DEFAULT_MAX_BUILDING_FLOORS).forGetter(World::maxBuildingFloors),
                Codec.BOOL.optionalFieldOf("broadcastSpecialPlaces", false).forGetter(World::broadcastSpecialPlaces),
                Codec.STRING.listOf().optionalFieldOf("announcedLandmarks", DEFAULT_ANNOUNCED)
                        .forGetter(World::announcedLandmarks),
                Codec.BOOL.optionalFieldOf("useModdedBiomes", true).forGetter(World::useModdedBiomes),
                WILD_DECORATION_CODEC.optionalFieldOf("wildDecoration", WildDecoration.BOTH)
                        .forGetter(World::wildDecoration),
                Codec.DOUBLE.optionalFieldOf("climateWarmth", DEFAULT_CLIMATE_WARMTH)
                        .forGetter(World::climateWarmth),
                Codec.DOUBLE.optionalFieldOf("biomeScale", DEFAULT_BIOME_SCALE).forGetter(World::biomeScale),
                Codec.DOUBLE.optionalFieldOf("moddedBiomeShare", DEFAULT_MODDED_SHARE)
                        .forGetter(World::moddedBiomeShare),
                Codec.STRING.optionalFieldOf("packPreset", DEFAULT_PACK_PRESET).forGetter(World::packPreset),
                Codec.INT.optionalFieldOf("moddedBiomeGrain", DEFAULT_MODDED_GRAIN).forGetter(World::moddedBiomeGrain),
                // the world's own palette set: its buildings read #cityworld:palette/look/<name>/... first
                // (Support/Palettes), so a mod's world type has a look of its own and leaves Modern's alone
                Codec.STRING.optionalFieldOf("look", "").forGetter(World::look),
                Codec.STRING.optionalFieldOf("schematics", DEFAULT_SCHEMATICS).forGetter(World::schematics)
        ).apply(i, World::new));
    }

    // --- where cities/roads/constructs may appear (upstream's [radius]) -------------------------

    public record Radius(
            int centerPointOfChunkRadiusX,
            int centerPointOfChunkRadiusZ,
            int constructChunkRadius,
            int roadChunkRadius,
            int cityChunkRadius,
            boolean buildOutsideRadius,
            int minInbetweenChunkDistanceOfCities) {

        public static final Radius DEFAULT = new Radius(0, 0, MAX_RADIUS, MAX_RADIUS, MAX_RADIUS, false, 0);

        public static final Codec<Radius> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("centerPointOfChunkRadiusX", 0).forGetter(Radius::centerPointOfChunkRadiusX),
                Codec.INT.optionalFieldOf("centerPointOfChunkRadiusZ", 0).forGetter(Radius::centerPointOfChunkRadiusZ),
                Codec.INT.optionalFieldOf("constructChunkRadius", MAX_RADIUS).forGetter(Radius::constructChunkRadius),
                Codec.INT.optionalFieldOf("roadChunkRadius", MAX_RADIUS).forGetter(Radius::roadChunkRadius),
                Codec.INT.optionalFieldOf("cityChunkRadius", MAX_RADIUS).forGetter(Radius::cityChunkRadius),
                Codec.BOOL.optionalFieldOf("buildOutsideRadius", false).forGetter(Radius::buildOutsideRadius),
                Codec.INT.optionalFieldOf("minInbetweenChunkDistanceOfCities", 0).forGetter(Radius::minInbetweenChunkDistanceOfCities)
        ).apply(i, Radius::new));
    }

    // --- word lists: villager and street names (upstream's OdonymProvider tags) ----------------

    /**
     * The nine word lists {@code OdonymProvider_Normal} draws street and villager names from. An
     * empty list (the default) means "keep the compiled hundreds". A non-empty one <em>replaces</em>
     * that list — unless {@link #append} is set, in which case it is <em>added</em> to the compiled
     * defaults instead. Names are joined by the same generator logic either way, so a short custom
     * list still produces varied street names.
     *
     * <p>Places ({@code Support.PlaceNames}): each city of a vanilla world, and each district of CityWorld's own land
     * ({@code districtSize} platmaps square), is named from {@code placeNames} (whole names) or {@code placeStarts} +
     * {@code placeEnds}, shaped by {@code placeFormat} ({@code {name}}; {@code {n}} is a number 1-99, so
     * {@code "District {n}"} numbers them). These replace CityWorld's own words whatever {@code append} says.
     */
    public record Naming(
            List<String> villagerGivenNames,
            List<String> villagerSurnames,
            List<String> streetTerms,
            List<String> streetPrefixes,
            List<String> streetStarts,
            List<String> streetEnds,
            List<String> streetSuffixes,
            List<String> fossilPrefixes,
            List<String> fossilSuffixes,
            List<String> professionNames,
            boolean append,
            List<String> placeNames,
            List<String> placeStarts,
            List<String> placeEnds,
            String placeFormat,
            int districtSize,
            String language) {

        /** Before {@code language} (8.1): the world writes in English. */
        public Naming(List<String> villagerGivenNames, List<String> villagerSurnames, List<String> streetTerms,
                List<String> streetPrefixes, List<String> streetStarts, List<String> streetEnds,
                List<String> streetSuffixes, List<String> fossilPrefixes, List<String> fossilSuffixes,
                List<String> professionNames, boolean append, List<String> placeNames, List<String> placeStarts,
                List<String> placeEnds, String placeFormat, int districtSize) {
            this(villagerGivenNames, villagerSurnames, streetTerms, streetPrefixes, streetStarts, streetEnds,
                    streetSuffixes, fossilPrefixes, fossilSuffixes, professionNames, append, placeNames, placeStarts,
                    placeEnds, placeFormat, districtSize, "");
        }

        /** These lists, written in another language ({@code ""}: English). */
        public Naming withLanguage(String chosen) {
            return new Naming(villagerGivenNames, villagerSurnames, streetTerms, streetPrefixes, streetStarts,
                    streetEnds, streetSuffixes, fossilPrefixes, fossilSuffixes, professionNames, append, placeNames,
                    placeStarts, placeEnds, placeFormat, districtSize, chosen == null ? "" : chosen);
        }

        public static final Naming DEFAULT = new Naming(List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of(), List.of(), List.of(), "{name}", 4);

        private static final Codec<List<String>> LIST = Codec.STRING.listOf();

        /**
         * {@code language} (8.1): what the world is written in: its street, place and people's names and the words on
         * its signs, from the {@code cityworld:language} files of that name ({@code worldgen.WorldLanguages};
         * {@code "zh_cn"}). Empty (the default) is English, as every world before it. The lists above still replace
         * (or with {@code append} add to) the language's own.
         */
        private record Tail(String placeFormat, int districtSize, String language) {
        }

        private static final com.mojang.serialization.MapCodec<Tail> TAIL = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("placeFormat", "{name}").forGetter(Tail::placeFormat),
                Codec.intRange(1, 64).optionalFieldOf("districtSize", 4).forGetter(Tail::districtSize),
                Codec.STRING.optionalFieldOf("language", "").forGetter(Tail::language)
        ).apply(i, Tail::new));

        public static final Codec<Naming> CODEC = RecordCodecBuilder.create(i -> i.group(
                LIST.optionalFieldOf("villagerGivenNames", List.of()).forGetter(Naming::villagerGivenNames),
                LIST.optionalFieldOf("villagerSurnames", List.of()).forGetter(Naming::villagerSurnames),
                LIST.optionalFieldOf("streetTerms", List.of()).forGetter(Naming::streetTerms),
                LIST.optionalFieldOf("streetPrefixes", List.of()).forGetter(Naming::streetPrefixes),
                LIST.optionalFieldOf("streetStarts", List.of()).forGetter(Naming::streetStarts),
                LIST.optionalFieldOf("streetEnds", List.of()).forGetter(Naming::streetEnds),
                LIST.optionalFieldOf("streetSuffixes", List.of()).forGetter(Naming::streetSuffixes),
                LIST.optionalFieldOf("fossilPrefixes", List.of()).forGetter(Naming::fossilPrefixes),
                LIST.optionalFieldOf("fossilSuffixes", List.of()).forGetter(Naming::fossilSuffixes),
                LIST.optionalFieldOf("professionNames", List.of()).forGetter(Naming::professionNames),
                Codec.BOOL.optionalFieldOf("append", false).forGetter(Naming::append),
                LIST.optionalFieldOf("placeNames", List.of()).forGetter(Naming::placeNames),
                LIST.optionalFieldOf("placeStarts", List.of()).forGetter(Naming::placeStarts),
                LIST.optionalFieldOf("placeEnds", List.of()).forGetter(Naming::placeEnds),
                // ⚠ sixteen fields is RecordCodecBuilder's cap, so the last three are a group of their own (still
                // flat in the JSON: "placeFormat", "districtSize" and "language" sit beside the lists)
                TAIL.forGetter(n -> new Tail(n.placeFormat(), n.districtSize(), n.language()))
        ).apply(i, (given, sur, terms, pre, starts, ends, suf, fosPre, fosSuf, prof, append, places, placeStarts,
                placeEnds, tail) -> new Naming(given, sur, terms, pre, starts, ends, suf, fosPre, fosSuf, prof, append,
                        places, placeStarts, placeEnds, tail.placeFormat(), tail.districtSize(), tail.language())));
    }

    // --- weighted mob bags (upstream's Entities_For_* tags) ------------------------------------

    /**
     * The ten weighted entity bags {@code SpawnProvider} draws from — each a list of entity ids
     * (e.g. {@code "minecraft:zombie"}), <b>weighted by repetition</b> exactly as upstream's lists
     * are (list {@code CHICKEN} six times for "mostly chickens"). Empty (the default) keeps the
     * compiled bag; a non-empty list <em>replaces</em> it, unless {@link #append} is set, in which
     * case it is <em>added</em> to the compiled bag (repetition still counts as weight). Unknown ids
     * are logged once and skipped when {@code CityWorldSettings} resolves them, never guessed.
     */
    public record Mobs(
            List<String> goodies,
            List<String> baddies,
            List<String> animals,
            List<String> seaAnimals,
            List<String> vagrants,
            List<String> sewers,
            List<String> mine,
            List<String> bunker,
            List<String> waterPit,
            List<String> lavaPit,
            boolean append) {

        public static final Mobs DEFAULT = new Mobs(List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), false);

        private static final Codec<List<String>> LIST = Codec.STRING.listOf();

        public static final Codec<Mobs> CODEC = RecordCodecBuilder.create(i -> i.group(
                LIST.optionalFieldOf("goodies", List.of()).forGetter(Mobs::goodies),
                LIST.optionalFieldOf("baddies", List.of()).forGetter(Mobs::baddies),
                LIST.optionalFieldOf("animals", List.of()).forGetter(Mobs::animals),
                LIST.optionalFieldOf("seaAnimals", List.of()).forGetter(Mobs::seaAnimals),
                LIST.optionalFieldOf("vagrants", List.of()).forGetter(Mobs::vagrants),
                LIST.optionalFieldOf("sewers", List.of()).forGetter(Mobs::sewers),
                LIST.optionalFieldOf("mine", List.of()).forGetter(Mobs::mine),
                LIST.optionalFieldOf("bunker", List.of()).forGetter(Mobs::bunker),
                LIST.optionalFieldOf("waterPit", List.of()).forGetter(Mobs::waterPit),
                LIST.optionalFieldOf("lavaPit", List.of()).forGetter(Mobs::lavaPit),
                Codec.BOOL.optionalFieldOf("append", false).forGetter(Mobs::append)
        ).apply(i, Mobs::new));
    }

    /**
     * Case-insensitive enum parse with a fallback — mirrors upstream's tolerant {@code validateStyle}
     * so a typo in a hand-edited datapack yields the default rather than a hard decode failure.
     */
    private static <E extends Enum<E>> E parseEnum(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
