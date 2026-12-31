package me.daddychurchill.CityWorld;

import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle;
import me.daddychurchill.CityWorld.Plugins.TreeProvider;
import me.daddychurchill.CityWorld.Support.AbstractBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.compat.EntityType;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

/**
 * The runtime world settings — upstream's {@code CityWorldSettings}, the ~100 knobs the generation
 * brain branches on (which structures, which terrain, spawn odds, treasure odds, city radii).
 *
 * <p><b>P7: these now come from a datapack.</b> CityWorld's settings were <em>per-world</em>, while
 * a NeoForge {@code ForgeConfigSpec} is per-instance (PORTING.md top risk #4). The port resolves the
 * tension with a datapack registry: {@link CityWorldSettingsData} entries live under
 * {@code data/<ns>/cityworld/world_settings/}, the generator references one by holder, and
 * {@link #applyData} copies it onto the fields below. A server op can therefore make each world
 * different. The field initializers here remain as the compiled fallback that
 * {@link CityWorldSettingsData#DEFAULT} mirrors, and cover the few runtime-only fields no datapack
 * entry carries (e.g. {@link #darkEnvironment}, set by the alien/nether styles).
 *
 * <p>The villager-name / street-name / mob lists (upstream's {@code VillagerGivenNames},
 * {@code Entities_For_*}, …) are folded in too, as the datapack's {@code naming} and {@code mobs}
 * groups: each list replaces the built-in bag, or adds to it with {@code "append": true}.
 */
public class CityWorldSettings {

    // Compiled defaults — the fallback CityWorldSettingsData.DEFAULT mirrors; applyData overwrites
    // every field a datapack entry carries.
    public boolean includeRoads = true;
    public boolean includeBuildings = true;
    public boolean includeFarms = true;
    public boolean includeMunicipalities = true;

    /** Back on at upstream's default now that the factory/warehouse/storage family is ported. */
    public boolean includeIndustrialSectors = true;
    public boolean includeCaves = true;
    /** MODERN/APOCALYPSE default: winding "noodle" cave tunnels (that wander + branch, vanilla-like) instead
     *  of the classic noise blobs. A free toggle — any style can opt in for better caves; never style-locked. */
    public boolean windingCaves = false;
    /** MODERN/APOCALYPSE default: rare, large caverns astride the deepslate line, shelved and rough inside —
     *  room for a cave biome (vanilla's lush and dripstone, Alex's Caves) to be something. Same free toggle. */
    public boolean largeCaverns = false;
    public boolean includeLavaFields = true;
    public boolean includeSeas = true;
    public boolean includeMountains = true;
    public boolean includeAbovegroundFluids = true;
    public boolean includeUndergroundFluids = true;
    public boolean includeDecayedNature = false;
    public boolean includeMines = true;
    public boolean includeBones = true;
    public boolean includeOres = true;
    public boolean includeWorkingLights = true;
    /** Lit campfires and fire pits. */
    public boolean includeFires = true;
    public boolean treasuresInMines = true;
    public boolean spawnersInMines = true;
    public double oddsOfTreasureInMines = Odds.oddsLikely;
    public boolean treasuresInBunkers = true;
    public boolean spawnersInBunkers = true;
    public double oddsOfTreasureInBunkers = Odds.oddsLikely;
    public double oddsOfAlcoveInMines = Odds.oddsLikely;
    public double oddsOfFinds = Odds.oddsVeryUnlikely;
    /** How rooms are dressed: the second pass's share, pets, room files (7.4). */
    public CityWorldSettingsData.Interiors interiors = CityWorldSettingsData.Interiors.DEFAULT;
    public boolean includeSewers = true;
    public boolean treasuresInSewers = true;
    public boolean spawnersInSewers = true;
    public double oddsOfTreasureInSewers = Odds.oddsLikely;
    public boolean includeNamedRoads = true;
    public boolean includeDecayedRoads = false;
    public boolean includeDecayedBuildings = false;
    /** Burning debris (netherrack + fire) sprinkled by the demolition pass. Separate from {@link #includeFires}
     *  (lit campfires/fire pits) so a style can keep campfires but skip the burning ruins — APOCALYPSE does. */
    public boolean includeDecayedFires = true;

    /**
     * When decay is on, the chance a given building/schematic is spared and stays pristine — so a
     * ruined world still hides the odd intact find. Tiny by default; a schematic's {@code .yml} can
     * override it per-building via {@code PristineChance}. Rolled once per building (from its origin),
     * so a multi-chunk building agrees with itself.
     */
    public double oddsOfPristineBuilding = CityWorldSettingsData.Terrain.DEFAULT_ODDS_OF_PRISTINE;

    /**
     * Fine demolition control (the {@code decay} settings group). {@link #buildingDecayIntensity} /
     * {@link #roadDecayIntensity} scale HOW ruined a decayed building / road is — the number and size of
     * the collapse holes (1.0 = baseline, &lt;1 lighter, &gt;1 heavier); each ruined style sets its own
     * (APOCALYPSE a slow gentle decay, DESTROYED heavy nuke/invasion damage). {@link #oddsOfDecayFire} is
     * the fraction of collapse rubble that catches fire (only bites when {@link #includeDecayedFires}).
     * {@link #oddsOfPristineRoad} spares a fraction of roads intact — the road counterpart of
     * {@link #oddsOfPristineBuilding}.
     */
    public double buildingDecayIntensity = CityWorldSettingsData.Decay.DEFAULT_INTENSITY;
    public double roadDecayIntensity = CityWorldSettingsData.Decay.DEFAULT_INTENSITY;
    public double oddsOfDecayFire = CityWorldSettingsData.Decay.DEFAULT_ODDS_OF_DECAY_FIRE;
    public double oddsOfPristineRoad = 0.0;

    /**
     * How an APOCALYPSE decays unless its own settings say otherwise ({@link #takeOwnDecay}; a world made before 8.2
     * always decays so): gently, with a fair few roads still whole. A ruined zone of another style's world ({@code zones}) decays the same way wherever that world has left the
     * setting alone ({@code CityWorldGenerator.buildingDecayIntensity()} and its neighbours).
     */
    public static final double APOCALYPSE_BUILDING_DECAY = 0.5, APOCALYPSE_ROAD_DECAY = 0.4,
            APOCALYPSE_PRISTINE_ROADS = 0.3;
    /** The {@code decay} group as the world's settings have it, before the style has bent it. */
    private final CityWorldSettingsData.Decay ownDecay;
    /** Whether the style is APOCALYPSE: the one style whose decay is a default, not a rule (8.2). */
    private final boolean apocalypse;
    /** The {@code decay} group before {@link #applyNetherRuin} raised it, or null: what an export writes. */
    private CityWorldSettingsData.Decay beforeNether = null;
    /** {@code decay.railways} (8.2): what becomes of a railway where roads and buildings decay ({@code worldgen/RailRuin}). */
    public CityWorldSettingsData.RailDecay railDecay = CityWorldSettingsData.RailDecay.DEFAULT;
    /** What is left of a highway on vanilla land where roads decay: {@code worldgen/HighwayRuin} (8.2). */
    public CityWorldSettingsData.HighwayDecay highwayDecay = CityWorldSettingsData.HighwayDecay.DEFAULT;
    /** The share of a pack's cables that hang broken where the world decays. */
    public double brokenCables = CityWorldSettingsData.Decay.DEFAULT_CABLES;
    /** How hard a silo, a tank or a monument is hit, as a share of a building's holes ({@code Support/Wreck}). */
    public double freestandingDecay = CityWorldSettingsData.Decay.DEFAULT_FREESTANDING;
    /** The world's zones ({@code zones}); {@code CityWorldGenerator.kindAt} reads it. */
    public CityWorldSettingsData.Zones zones = CityWorldSettingsData.Zones.DEFAULT;
    /** {@code decay.vaults} and {@code decay.hiddenSpawners}: empty = as the style has it (see the generator). */
    public java.util.Optional<Boolean> vaults = java.util.Optional.empty(),
            hiddenSpawners = java.util.Optional.empty();

    /**
     * Whether the bundled classic schematics (the old zarp catalog) may be dropped into generated
     * cities. Upstream only placed schematics when a WorldEdit-loaded folder existed, so it was
     * effectively off for most players; here the catalog always ships, so this defaults off and is
     * an opt-in. Independent of {@code /cityschem}, which pastes on demand regardless.
     */
    public boolean includeSchematics = false;

    /**
     * Let nature reclaim the built world: a post-decoration pass drapes buildings and roads in moss,
     * vines, leaf litter, azalea and small reclaim trees. Runs after any decay (so the greenery isn't
     * itself chewed up), and works with or without decay on — an "overgrown" look in its own right.
     */
    public boolean includeOvergrowth = false;

    /**
     * Runtime only: the style forced overgrowth on here before 7.4 (APOCALYPSE, not its pristine twin nor the ruined
     * Nether). A world made before 7.4 still overgrows where this is set ({@code CityWorldGenerator.overgrows}).
     */
    public boolean styleForcedOvergrowth = false;

    /** Overgrowth density multiplier: 1.0 = tuned default, higher = more and longer vines/plants. */
    public double overgrowthIntensity = CityWorldSettingsData.Overgrowth.DEFAULT_INTENSITY;

    /**
     * The underground dials — structure carve halo, cave-patch surface margin, and per-biome patch
     * shaping. Carried through whole rather than flattened into fields: {@code patches} is a list, and
     * the two consumers ({@code CaveRegions} and the chunk generator's carve) want the group as a unit.
     */
    public CityWorldSettingsData.Caves caves = CityWorldSettingsData.Caves.DEFAULT;
    /** Which vanilla/mod structure sets are added to or taken from {@code #cityworld:allowed}; read by the
     *  chunk generator when it builds the world's structure state, carried here only to round-trip. */
    public CityWorldSettingsData.Structures structures = CityWorldSettingsData.Structures.DEFAULT;
    /** Cities in a vanilla world and their spacing, size and level range — see {@code CityWorldSettingsData.Cities}. */
    public CityWorldSettingsData.Cities cities = CityWorldSettingsData.Cities.DEFAULT;

    /**
     * Let installed TerraBlender biome mods (Biomes O' Plenty and most others) contribute biomes.
     *
     * <p><b>On by default, deliberately.</b> Installing a biome mod is itself the statement of intent —
     * a player who added Biomes O' Plenty expects to see its biomes, and having to find a switch to get
     * them would read as CityWorld being broken. Turning them <em>off</em> is the deliberate act. It is
     * also the consistent choice: BoP's blocks already appear on their own through the palette tags, so
     * gating its biomes behind a toggle was the odd one out.
     *
     * <p>Costs nothing when no such mod is installed — the bridge simply finds no regions.
     */
    public boolean useModdedBiomes = true;

    /**
     * On a MODERN/APOCALYPSE <em>nature</em> lot, run vanilla's own biome decoration after CityWorld's —
     * so wild land grows biome-appropriate vanilla trees, flowers, coral and sugar cane on top of
     * CityWorld's cover.
     *
     * <p><b>Both passes run, and that is the point.</b> The doubling was a deliberate trial (the owner
     * looked and kept it), but it means wild land is denser than either pass alone would make it. Turn
     * this off to let CityWorld's cover be the only decorator. City, road and structure lots are never
     * touched by it either way — vanilla decoration would carve lakes and trees through a build.
     */
    public CityWorldSettingsData.WildDecoration wildDecoration = CityWorldSettingsData.WildDecoration.BOTH;

    /** How far the temperature field leans warm; see {@code World.DEFAULT_CLIMATE_WARMTH}. */
    public double climateWarmth = CityWorldSettingsData.World.DEFAULT_CLIMATE_WARMTH;

    /** Biome region size multiplier; see {@code World.DEFAULT_BIOME_SCALE}. */
    public double biomeScale = CityWorldSettingsData.World.DEFAULT_BIOME_SCALE;

    /** Share of contested ground handed to modded biomes; see {@code World.DEFAULT_MODDED_SHARE}. */
    public double moddedBiomeShare = CityWorldSettingsData.World.DEFAULT_MODDED_SHARE;
    /** The world preset the pack's overworld is read from; see {@code World.DEFAULT_PACK_PRESET}. */
    public String packPreset = CityWorldSettingsData.World.DEFAULT_PACK_PRESET;
    /** Cell a mod's biome must also win at the centre of; see {@code World.DEFAULT_MODDED_GRAIN}. */
    public int moddedBiomeGrain = CityWorldSettingsData.World.DEFAULT_MODDED_GRAIN;

    /** The world's palette set ({@code world.look}, 7.4): tags under {@code cityworld:palette/look/<name>/}. */
    public String look = "";
    /** Which schematics this world builds with: {@code all}, {@code own} or {@code only} (settings world.schematics). */
    public String schematics = CityWorldSettingsData.World.DEFAULT_SCHEMATICS;

    /** Only the player's and datapacks' schematics: CityWorld's bundled ones are left out. */
    public boolean ownSchematics() {
        return "own".equalsIgnoreCase(schematics) || schematicsOnly();
    }

    /** Only those, and nothing else in the city: no buildings of CityWorld's own, the lots filled from the schematics. */
    public boolean schematicsOnly() {
        return "only".equalsIgnoreCase(schematics);
    }

    /** Whether vanilla's biome features run on wild land. */
    public boolean vanillaDecoratesWild() {
        return wildDecoration != CityWorldSettingsData.WildDecoration.CITYWORLD;
    }

    /** Whether CityWorld's own surface pass runs on wild land. */
    public boolean cityworldDecoratesWild() {
        return wildDecoration != CityWorldSettingsData.WildDecoration.VANILLA;
    }
    /** Cap each outer wall-vine string with a glow lichen so live vine growth can't extend it. */
    public boolean capVines = false;
    /** The share of overgrowth's moss carpets that are laid ({@code overgrowth.moss}, 7.6). */
    public double overgrowthMoss = CityWorldSettingsData.Overgrowth.DEFAULT_MOSS;

    /**
     * Theme classified shops with a villager job-site block (cartography table = map seller, fletching
     * table = fletcher, …) dropped on the ground floor, so a store reads as its trade. MODERN dressing;
     * off in CLASSIC. The shop <em>classification</em> (api / {@code /cityinfo}) is always computed —
     * this only governs block placement.
     */
    public boolean includeShops = false;

    /** Shopping malls: rare, big, at the edge of town with car parks round them (MODERN-family only; see Plats/Urban/Mall). */
    public boolean includeMalls = true;
    public double oddsOfAtmInCivic = Odds.oddsSomewhatLikely;
    public double oddsOfAtmInShops = Odds.oddsUnlikely;
    public double oddsOfAtmInMalls = Odds.oddsSomewhatUnlikely;
    public int bankPlazaRadius = 2;
    /** Cobblemon: a Pokémon Center per road-fronting building chunk (lowrise/midrise/highrise), a gym per municipal
     *  building chunk — nothing unless {@code #cityworld:fittings/healing_machine} resolves (Plats/Urban/PokecenterLot). */
    public double oddsOfPokecenter = CityWorldSettingsData.Shops.POKECENTER_ODDS;
    public double oddsOfGym = CityWorldSettingsData.Shops.GYM_ODDS;
    public int gymLeaderLevel = CityWorldSettingsData.Shops.GYM_LEADER_LEVEL;

    /**
     * The subway: a station lot in every urban platmap and twin-track tunnels to the first station each
     * way, up to six districts off, two levels deep (east-west above, north-south below; see {@code Support/Subway}). MODERN-family only —
     * forced off on every other style, so it locks there. {@code spawnersInSubways}: sewer-bag spawners in the
     * tunnels.
     */
    public boolean includeSubways = true;
    /** Road furniture and bridges — see {@code CityWorldSettingsData.Roads}; the pools are empty without the mods. */
    public boolean driveOnLeft = false;
    public int speedLimitUrban = 0, speedLimitRural = 0, wildBridgeRegion = 32;
    public double oddsOfSpeedRepeat = Odds.oddsUnlikely, oddsOfStreetRope = Odds.oddsSomewhatLikely;
    public boolean includeSkybridges = false, includeWildBridges = true; // skybridges: Apocalypse soft default (styleDefaults)
    public double oddsOfSkybridge = Odds.oddsSomewhatLikely;
    public int skybridgeMinFloors = 6, wildBridgeDepth = 8, wildBridgeSpan = 48;
    /** Immersive Vehicles' parked vehicles (roads.vehicles; see CityWorldSettingsData.Roads.Vehicles). */
    public boolean includeVehicles = true;
    public int carParkVehicles = 1, streetVehicles = 1, vehicleFuel = 1000, vehicleFuelMin = 0;

    /** A parked vehicle's fuel: anywhere from {@code vehicleFuelMin} to {@code vehicleFuel} millibuckets, by the dice. */
    public int vehicleFuelFor(Odds odds) {
        int low = Math.max(0, Math.min(vehicleFuelMin, vehicleFuel)), high = Math.max(vehicleFuelMin, vehicleFuel);
        return high <= low ? low : low + odds.getRandomInt(high - low + 1);
    }
    public double oddsOfParkedVehicle = Odds.oddsLikely, oddsOfStreetVehicle = Odds.oddsLikely;
    public boolean includeCarParks = true;
    public double oddsOfSurfaceCarPark = Odds.oddsExtremelyUnlikely / 2, oddsOfMultiStoreyCarPark = Odds.oddsExtremelyUnlikely / 2; // 1/68: "still too common" at 1/34
    public int carParkMinLevels = 2, carParkMaxLevels = 4;
    public double oddsOfWildBridge = Odds.oddsLikely;
    public boolean spawnersInSubways = true;
    /** Road kinds (roads.kinds; worldgen/RoadKinds): unset = by the world's age; a main road every so many grid lines. */
    /**
     * How often a quiet district leaves one of its inner streets out (roads.kinds.missingStreets), as a share of
     * the district's own odds: 0 never, 1 as CityWorld has always had it, more for a sparser grid.
     */
    public double missingStreets = 1.0;
    public java.util.Optional<Boolean> roadKindsEnabled = java.util.Optional.empty();
    public int mainRoadSpacing = 3, mainRoadJitter = 1;
    /** Whether a road kind's width is kept (roads.kinds.narrowRoads, 8.0); off, every road is the full ten blocks. */
    public boolean narrowRoads = true;
    /** One main road in every this many is a highway (roads.kinds.highwayEvery, 8.0); 0 for none. */
    public int highwayEvery = 3;
    /** Railways across CityWorld's own land (roads.kinds.railways; worldgen/CountryRail): on in a world made with 8.2 or later. */
    public CityWorldSettingsData.CountryRailways countryRailways = CityWorldSettingsData.CountryRailways.DEFAULT;
    /** Highways across the gaps between towns on CityWorld's own land (roads.kinds.highways, 8.0). */
    public CityWorldSettingsData.CountryHighways countryHighways = CityWorldSettingsData.CountryHighways.DEFAULT;
    /** Train mods at the stations (subways.stops/oddsOfTrain/trainCarriages; see Support/Railway). */
    public boolean subwayStops = true;
    public double oddsOfParkedTrain = CityWorldSettingsData.Subways.TRAIN_ODDS;
    public int trainCarriages = CityWorldSettingsData.Subways.TRAIN_CARRIAGES;
    /** With Slash Rails: each subway bend smoothed when it first loads (subways.smoothBends; Support/RailSmoothing). */
    public boolean smoothBends = true;
    /** With Railcraft: non-ruined lines electric, a battery per station hall charged from the city (Support/Substations). */
    public boolean electricSubways = true;
    public int stationCharge = CityWorldSettingsData.Subways.STATION_CHARGE;
    /** What the subway is laid in: "auto", "vanilla", or a train mod's track (subways.track; integration/MetroKits). */
    public String subwayTrack = CityWorldSettingsData.Railways.TRACK_AUTO;
    /** A train mod's track: the long bends' radius between rows (subways.bendRadius; integration/MetroLine). */
    public int subwayBendRadius = CityWorldSettingsData.Subways.BEND_RADIUS;
    /** A subway in a train mod's track: its interchanges' loops, and its trains ({@code subways.loops}, {@code subways.trains}). */
    public String subwayLoops = CityWorldSettingsData.Subways.LOOPS_WIDE;
    public CityWorldSettingsData.Subways.Trains subwayTrains = CityWorldSettingsData.Subways.Trains.DEFAULT;

    /** Who turns up, and how often. {@code SpawnProvider} branches on all of these. */
    public double spawnBeings = Odds.oddsLikely;
    /** How many residents are tried for (settings {@code spawns.residents}, 7.4): see the record. */
    public CityWorldSettingsData.Residents residents = CityWorldSettingsData.Residents.DEFAULT;
    public double spawnBaddies = Odds.oddsPrettyUnlikely;
    public double spawnAnimals = Odds.oddsVeryLikely;
    public double spawnVagrants = Odds.oddsSomewhatUnlikely;
    public boolean nameVillagers = true;
    public boolean showVillagersNames = true;
    /** Vanilla's generation-time animals, by biome, in the wild (non-built chunks) of an overworld. */
    public boolean wildAnimals = true;
    /** The same in a city's open ground (streets, parks, plazas: never a roof), so animals can take a ruin back. */
    public boolean cityAnimals = false;
    public boolean includeBuildingInteriors = true;
    public boolean includeHouses = true;
    /** Buried bunkers under the midlands and highlands, planned by NatureContext. */
    public boolean includeBunkers = true;
    /** Balloons, blimps and saucers over the fields (see {@code StructureInAirProvider}). */
    public boolean includeAirborneStructures = true;

    /** Which family of trees a world grows. Only NORMAL is ported; SPOOKY/CRYSTAL grow as NORMAL. */
    public TreeProvider.TreeStyle treeStyle = TreeProvider.TreeStyle.NORMAL;
    public double spawnTrees = Odds.oddsLikely;
    /** Set by the alien/nether styles; makes ground cover sparser. */
    public boolean darkEnvironment = false;

    /**
     * Runtime-only: this dimension is the <em>pristine twin</em> of a ruined world ({@code "decayed": false} on
     * the generator) — the same city before the fall. Set by the decay override, never by a datapack. It is
     * what turns off the APOCALYPSE extras that are not settings (hidden spawners, grim interiors); see
     * {@code CityWorldGenerator.isApocalypseStyle}.
     */
    public boolean pristine = false;

    /**
     * Runtime-only: whether this world's <em>plan</em> is a ruined one — {@link #includeDecayedBuildings} as the
     * settings and style decided it, before any per-dimension {@code decayed} override. Planning code reads this,
     * drawing code reads {@code includeDecayedBuildings}, so a pristine or ruined twin plans the same city as
     * the world it mirrors (upstream's outland yards are only planned in unruined worlds).
     */
    public boolean planDecayedBuildings = false;

    /**
     * The ruined-city Nether: the same plan as the world it mirrors, burnt harder — heavier collapse, burning
     * rubble, no road or building left intact, and no reclaiming greenery. Drawing settings only; the plan
     * (and {@link #planDecayedBuildings}) is untouched, so it stays the overworld's city.
     */
    public void applyNetherRuin() {
        pristine = false;
        beforeNether = decayData();
        includeDecayedBuildings = true;
        includeDecayedRoads = true;
        includeOvergrowth = false;
        styleForcedOvergrowth = false;
        includeFires = true;
        includeDecayedFires = true;
        buildingDecayIntensity = burnt(buildingDecayIntensity);
        roadDecayIntensity = burnt(roadDecayIntensity);
        // Burning wreckage, not a carpet of flame: in-game the data default (0.20) set most rubble alight on
        // every roof (Vivo, 2026-09-15). DESTROYED's 0.07 reads as "the odd burning wreck"; the Nether sits just above.
        oddsOfDecayFire = 0.08;
        oddsOfPristineBuilding = 0.0;
        oddsOfPristineRoad = 0.0;
    }

    private CityWorldSettingsData.Decay decayData() {
        return new CityWorldSettingsData.Decay(buildingDecayIntensity, roadDecayIntensity, oddsOfDecayFire,
                oddsOfPristineRoad, vaults, hiddenSpawners, railDecay, highwayDecay, brokenCables, freestandingDecay);
    }

    /** How much harder the ruined Nether is hit than the world it mirrors. */
    private static double burnt(double intensity) {
        return Math.max(1.2, intensity * 2.0);
    }

    /**
     * An Apocalypse's damage as its own settings ask for it: a world made with 8.2 or later (the generator says when;
     * an older world's ruins are half drawn the style's way). Until then the style overruled the {@code decay} group,
     * and packs copied from the example folder spell out its defaults without meaning them, so a value left at its
     * default is not an answer and stays the style's: the rule a ruined zone goes by
     * ({@code CityWorldGenerator.buildingDecayIntensity}). DESTROYED still sets its own.
     */
    public void takeOwnDecay() {
        if (!apocalypse)
            return;
        double building = ownDecay.buildingIntensity() == CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                ? APOCALYPSE_BUILDING_DECAY : ownDecay.buildingIntensity();
        double road = ownDecay.roadIntensity() == CityWorldSettingsData.Decay.DEFAULT_INTENSITY
                ? APOCALYPSE_ROAD_DECAY : ownDecay.roadIntensity();
        double pristineRoad = ownDecay.oddsOfPristineRoad() == 0.0 ? APOCALYPSE_PRISTINE_ROADS
                : ownDecay.oddsOfPristineRoad();
        if (beforeNether != null) { // the ruined Nether: harder than whatever its overworld is; its roads and fires its own
            beforeNether = new CityWorldSettingsData.Decay(building, road, ownDecay.oddsOfDecayFire(), pristineRoad,
                    vaults, hiddenSpawners, railDecay, highwayDecay, brokenCables, freestandingDecay);
            buildingDecayIntensity = burnt(building);
            roadDecayIntensity = burnt(road);
            return;
        }
        buildingDecayIntensity = building;
        roadDecayIntensity = road;
        oddsOfPristineRoad = pristineRoad;
        includeDecayedFires = ownDecay.oddsOfDecayFire() > 0.0
                && ownDecay.oddsOfDecayFire() != CityWorldSettingsData.Decay.DEFAULT_ODDS_OF_DECAY_FIRE;
    }

    /**
     * The End: a city on vanilla's islands, which are a few dozen blocks thick with the void beneath. Everything
     * CityWorld digs down is therefore off — the first End was the overworld's plain twin, and its mines and
     * sewers hung out of the underside of the islands (owner, 2026-09-16: "I forgot that we'd need mines off
     * in the end"). Seas and mountains are the overworld's terrain, not the End's; the rest stays the twin's.
     */
    public void applyEndRealm() {
        includeMines = false;
        includeSewers = false;
        includeCisterns = false;
        includeSubways = false;
        // Basements stay the twin's choice: ShapeProvider_TheEnd.getMaxBasementFloors keeps each inside its island.
        includeBunkers = false;
        includeCaves = false;
        windingCaves = false;
        largeCaverns = false;
        includeLavaFields = false;
        includeOres = false;
        includeBones = false;
        includeUndergroundFluids = false;
        includeAbovegroundFluids = false;
        includeAirborneStructures = false;
    }

    /**
     * A vanilla-terrain world ({@code ShapeProvider_Vanilla}): the underground is vanilla's own caves, ores and
     * aquifers, so everything CityWorld would dig or scatter for itself is off, and so is whatever belongs to
     * the wild land between cities, which is vanilla's too. Sewers, cisterns and basements are the lots' own and stay.
     */
    public void applyVanillaTerrain() {
        includeMines = false;
        includeSubways = false;
        includeBunkers = false;
        includeCaves = false;
        windingCaves = false;
        largeCaverns = false;
        includeLavaFields = false;
        includeOres = false;
        // Not includeBones: it also gates the museums' fossils and exhibits (owner, 2026-10-03: "museums not
        // getting contents"). The underground bones it otherwise scatters are ShapeProvider_Vanilla's to skip,
        // and its preGenerateBlocks does.
        includeAirborneStructures = false;
    }
    public boolean includeBasements = true;
    public boolean includeCisterns = true;
    public boolean treasuresInBuildings = true;
    public double oddsOfTreasureInBuildings = Odds.oddsLikely;

    /** How rural a world skews; folded into {@code PlatMap.getNaturePercent}. */
    public double ruralnessLevel = 0.0;

    /**
     * Tallest a building may rise, in floors above street level (was the hardcoded
     * {@code absoluteAbsoluteMaximumFloorsAbove}). 20 is CLASSIC's 1.14 look; MODERN ships taller.
     * {@code DataContext} raises the building Y ceiling to fit this, clamped to the world ceiling.
     */
    public int maxBuildingFloors = CityWorldSettingsData.World.DEFAULT_MAX_BUILDING_FLOORS;

    /**
     * Announce landmarks in chat as they generate ("Castle placed near x, z") — upstream's
     * {@code broadcastSpecialPlaces}. Off by default: chunks generate wherever players explore, so on a
     * busy server this is chatty. Announcements go to everyone in the world the landmark generated in.
     */
    public boolean broadcastSpecialPlaces = false;

    /** Which landmark kinds may chat-announce — see {@link CityWorldSettingsData.World#DEFAULT_ANNOUNCED}. */
    public java.util.Set<String> announcedLandmarks = java.util.Set.copyOf(CityWorldSettingsData.World.DEFAULT_ANNOUNCED);

    /** Back on at upstream's default now that {@code RoundaboutCenterLot} is ported (wave 2b). */
    public boolean includeRoundabouts = true;

    /**
     * What fills the space under a FLOATING world's floating land. Upstream defined this on
     * {@code SurfaceProvider_Floating}; kept here with the settings it belongs to. Only the FLOATING
     * shape/surface providers read it (P8 step 4); every other style just sets it to {@code NONE} in
     * {@link #validateSettingsAgainstWorldStyle}.
     */
    public enum SubSurfaceStyle {
        NONE, LAND, CLOUD, LAVA
    }

    public SubSurfaceStyle subSurfaceStyle = SubSurfaceStyle.LAND;

    // --- per-world word lists and mob bags (empty = keep the provider's compiled defaults) -------
    // Populated by applyData from the datapack's [naming]/[mobs] groups. OdonymProvider_Normal reads
    // the nine name lists; SpawnProvider reads the ten mob bags. Empty means "not overridden", which
    // every reader treats as "use the hardcoded list" — upstream's getNames(...) fallback.

    public java.util.List<String> villagerGivenNames = java.util.List.of();
    public java.util.List<String> villagerSurnames = java.util.List.of();
    public java.util.List<String> streetTerms = java.util.List.of();
    public java.util.List<String> streetPrefixes = java.util.List.of();
    public java.util.List<String> streetStarts = java.util.List.of();
    public java.util.List<String> streetEnds = java.util.List.of();
    public java.util.List<String> streetSuffixes = java.util.List.of();
    public java.util.List<String> fossilPrefixes = java.util.List.of();
    public java.util.List<String> fossilSuffixes = java.util.List.of();
    /** Role-themed worker surnames as {@code "profession:Surname"} entries (e.g. {@code "fletcher:Bowman"}). */
    public java.util.List<String> professionNames = java.util.List.of();
    /** Place names (naming group; see Support.PlaceNames). */
    public java.util.List<String> placeNames = java.util.List.of(), placeStarts = java.util.List.of(),
            placeEnds = java.util.List.of();
    public String placeFormat = "{name}";
    public int districtSize = 4;
    /** When true, the name lists above are appended to the compiled defaults instead of replacing them. */
    public boolean namesAppend = false;
    /** {@code naming.language}: what the world is written in ({@code ""}: English). */
    public String language = "";

    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobGoodies = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobBaddies = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobAnimals = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobSeaAnimals = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobVagrants = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobSewers = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobMine = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobBunker = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobWaterPit = java.util.List.of();
    public java.util.List<me.daddychurchill.CityWorld.compat.EntityType> mobLavaPit = java.util.List.of();
    /** When true, the mob bags above are appended to the compiled bags instead of replacing them. */
    public boolean mobsAppend = false;

    // --- city-placement radii (upstream's [radius] settings) -----------------------------------
    // The SPARSE style and the datapack [radius] group move these off their "everywhere" defaults.
    // inCityRange/inRoadRange/inConstructRange below gate where cities, roads and constructs appear.

    /** 1875000 — the chunk-radius ceiling for the modern world format (30,000,000 blocks / 16). */
    private static final int maxRadius = 30000000 / AbstractBlocks.sectionBlockWidth;

    private int centerPointOfChunkRadiusX = 0;
    private int centerPointOfChunkRadiusZ = 0;
    private int constructChunkRadius = maxRadius;
    private boolean checkConstructRange = false;
    private int roadChunkRadius = maxRadius;
    private boolean checkRoadRange = false;
    private int cityChunkRadius = maxRadius;
    private boolean checkCityRange = false;
    private boolean buildOutsideRadius = false;
    private int minInbetweenChunkDistanceOfCities = 0;
    private boolean checkMinInbetweenChunkDistanceOfCities = false;

    public CityWorldSettings() {
        this(WorldStyle.CLASSIC, java.util.Optional.empty(), CityWorldSettingsData.DEFAULT);
    }

    /**
     * @param worldStyle    the world style, which overrides a slice of the settings via
     *                      {@link #validateSettingsAgainstWorldStyle} (roads/mines/decay toggles and,
     *                      for {@code SPARSE}, the city-placement radii).
     * @param decayOverride a per-dimension decay override (from the generator's {@code "decayed"}
     *                      JSON field). When present it forces {@link #includeDecayedBuildings} and
     *                      {@link #includeDecayedRoads} on or off for this dimension, winning over
     *                      the datapack settings — so two same-seed dimensions can be the same city
     *                      intact and in ruins. Empty means "follow the settings". Deliberately does
     *                      <em>not</em> touch {@link #includeDecayedNature} (that drains the seas and
     *                      deserts the world — a whole-world mood, kept purely settings-controlled).
     * @param data          the per-world settings, resolved from the {@code cityworld:world_settings}
     *                      datapack registry (or {@link CityWorldSettingsData#DEFAULT}). Copied onto
     *                      the fields first, so the style and decay overrides below still win.
     */
    public CityWorldSettings(WorldStyle worldStyle, java.util.Optional<Boolean> decayOverride,
            CityWorldSettingsData data) {
        ownDecay = data.decay();
        apocalypse = worldStyle == WorldStyle.APOCALYPSE;
        // The datapack settings are the source of truth (P7): copy them onto the fields, replacing
        // the compiled defaults above. The field initializers remain as the compiled fallback that
        // CityWorldSettingsData.DEFAULT mirrors, and cover the handful of runtime-only fields (e.g.
        // darkEnvironment) that no datapack entry carries.
        applyData(data);
        // What the data asked for before a ruined style bends it — a pristine twin puts it back.
        var dataSpawnBaddies = spawnBaddies;

        // Bend the defaults to the chosen world style, then derive the range gates from whatever
        // radii the style left behind. Upstream ran validate before computing the range flags (its
        // early loadSettings call at line 363), so SPARSE's minInbetween/radii are in force when the
        // flags below are set — the flags must be computed *after* the style, not before.
        validateSettingsAgainstWorldStyle(worldStyle);
        deriveRangeFlags();
        planDecayedBuildings = includeDecayedBuildings;

        // A per-dimension override wins over the datapack AND the style for the building/road ruin. It
        // has to run after the style: it used to run before, and APOCALYPSE/DESTROYED switch decay back
        // on, so a "decayed": false twin of a ruined world came out ruined anyway. Only ruin that does
        // not feed the planner is touched here, so both eras plan the same city (self-test: twin.*).
        decayOverride.ifPresent(decayed -> {
            includeDecayedBuildings = decayed;
            includeDecayedRoads = decayed;
            if (!decayed) {
                // Before the fall: no reclaiming greenery, and no apocalypse-strength hostiles either.
                pristine = true;
                includeOvergrowth = false;
                styleForcedOvergrowth = false;
                spawnBaddies = dataSpawnBaddies;
            }
        });
    }

    /**
     * The default settings for a world style — the compiled defaults ({@link CityWorldSettingsData#DEFAULT})
     * bent by the style's own {@link #validateSettingsAgainstWorldStyle}. The Customize screen loads this when
     * you switch style, so picking a style resets the options to that style's defaults rather than carrying the
     * previous style's over.
     */
    public static CityWorldSettingsData styleDefaults(WorldStyle style) {
        CityWorldSettings s = new CityWorldSettings(style, java.util.Optional.empty(), CityWorldSettingsData.DEFAULT);
        // Soft, toggleable per-style defaults — set here rather than in validation so they DON'T lock (the
        // screen greys only what validation forces). MODERN/APOCALYPSE ship winding caves on; any style can
        // turn them on or off.
        if (style == WorldStyle.MODERN || style == WorldStyle.APOCALYPSE) {
            s.windingCaves = true;
            s.largeCaverns = true;
            // Wild land is vanilla's to decorate on the modern styles. Running both passes doubled the
            // planting and read as unnaturally lush, and vanilla's own decoration is the half that a
            // biome mod extends — so on the styles built around modern Minecraft, hand it over.
            s.wildDecoration = CityWorldSettingsData.WildDecoration.VANILLA;
        }
        // A ruin has no power and nobody flying: a player's suggestion, defaults only (unlike DESTROYED,
        // which forces the airships off). The vault keeps its own power either way.
        if (style == WorldStyle.APOCALYPSE) {
            s.includeAirborneStructures = false;
            s.includeWorkingLights = false;
            // the greenery reclaiming the ruins, fairly heavy (it was forced on until 7.4)
            s.includeOvergrowth = true;
            s.overgrowthIntensity = 3.0;
            // survivors string bridges between the towers to get about; a working city has no need
            s.includeSkybridges = true;
        }
        return s.toData();
    }

    /**
     * A world preset's own settings as that style makes them — what a world of that type gets, with whatever the
     * style forces applied. The Customize screen loads this when the style changes, so switching to Apocalypse there
     * gives the same options as picking the Apocalypse world type.
     */
    public static CityWorldSettingsData styleSettings(WorldStyle style, CityWorldSettingsData data) {
        CityWorldSettings s = new CityWorldSettings(style, java.util.Optional.empty(), data);
        s.takeOwnDecay(); // for a world about to be made: a pack's own Apocalypse keeps its damage
        return s.toData();
    }

    /**
     * Which editable settings the given style <em>locks</em> (forces regardless of the datapack/toggles) — the
     * Customize screen greys these out. Computed generically by running the style validation over two opposite
     * baselines (all-on vs all-off) and keeping the keys whose result agrees: if the style pins a setting, both
     * baselines land on the same value. Keys are the field names {@link CityWorldSettingsData} exposes.
     */
    public static java.util.Set<String> styleLocks(WorldStyle style) {
        CityWorldSettingsData on = new CityWorldSettings(style, java.util.Optional.empty(),
                allToggles(true)).toData();
        CityWorldSettingsData off = new CityWorldSettings(style, java.util.Optional.empty(),
                allToggles(false)).toData();
        java.util.Set<String> locked = new java.util.HashSet<>();
        java.util.function.BiConsumer<String, Boolean> mark = (k, same) -> {
            if (same)
                locked.add(k);
        };
        CityWorldSettingsData.Features fa = on.features(), fb = off.features();
        mark.accept("Roads", fa.includeRoads() == fb.includeRoads());
        mark.accept("Roundabouts", fa.includeRoundabouts() == fb.includeRoundabouts());
        mark.accept("Sewers", fa.includeSewers() == fb.includeSewers());
        mark.accept("Cisterns", fa.includeCisterns() == fb.includeCisterns());
        mark.accept("Basements", fa.includeBasements() == fb.includeBasements());
        mark.accept("Mines", fa.includeMines() == fb.includeMines());
        mark.accept("Bunkers", fa.includeBunkers() == fb.includeBunkers());
        mark.accept("Buildings", fa.includeBuildings() == fb.includeBuildings());
        mark.accept("Houses", fa.includeHouses() == fb.includeHouses());
        mark.accept("Farms", fa.includeFarms() == fb.includeFarms());
        mark.accept("Municipalities", fa.includeMunicipalities() == fb.includeMunicipalities());
        mark.accept("Industrial sectors", fa.includeIndustrialSectors() == fb.includeIndustrialSectors());
        mark.accept("Airborne structures", fa.includeAirborneStructures() == fb.includeAirborneStructures());
        mark.accept("Building interiors", fa.includeBuildingInteriors() == fb.includeBuildingInteriors());
        mark.accept("Schematics", fa.includeSchematics() == fb.includeSchematics());
        mark.accept("Named roads", fa.includeNamedRoads() == fb.includeNamedRoads());
        CityWorldSettingsData.Terrain ta = on.terrain(), tb = off.terrain();
        mark.accept("Caves", ta.includeCaves() == tb.includeCaves());
        mark.accept("Lava fields", ta.includeLavaFields() == tb.includeLavaFields());
        mark.accept("Seas", ta.includeSeas() == tb.includeSeas());
        mark.accept("Mountains", ta.includeMountains() == tb.includeMountains());
        mark.accept("Ores", ta.includeOres() == tb.includeOres());
        mark.accept("Bones / fossils", ta.includeBones() == tb.includeBones());
        mark.accept("Fires", ta.includeFires() == tb.includeFires());
        mark.accept("Aboveground fluids", ta.includeAbovegroundFluids() == tb.includeAbovegroundFluids());
        mark.accept("Underground fluids", ta.includeUndergroundFluids() == tb.includeUndergroundFluids());
        mark.accept("Working lights", ta.includeWorkingLights() == tb.includeWorkingLights());
        mark.accept("Decayed roads", ta.includeDecayedRoads() == tb.includeDecayedRoads());
        mark.accept("Decayed buildings", ta.includeDecayedBuildings() == tb.includeDecayedBuildings());
        mark.accept("Decayed nature", ta.includeDecayedNature() == tb.includeDecayedNature());
        mark.accept("Overgrowth", on.overgrowth().enabled() == off.overgrowth().enabled());
        mark.accept("Shops", on.shops().enabled() == off.shops().enabled());
        mark.accept("Malls", on.shops().malls() == off.shops().malls());
        mark.accept("Metro", on.subways().enabled() == off.subways().enabled());
        return locked;
    }

    /** A {@link CityWorldSettingsData} with every boolean toggle set to {@code v} (doubles/enums/lists at the
     *  compiled default) — the two baselines {@link #styleLocks} diffs to find what a style pins. */
    private static CityWorldSettingsData allToggles(boolean v) {
        CityWorldSettingsData d = CityWorldSettingsData.DEFAULT;
        CityWorldSettingsData.Features f = new CityWorldSettingsData.Features(v, v, v, v, v, v, v, v, v, v, v, v, v,
                v, v, v);
        CityWorldSettingsData.Terrain t = d.terrain();
        CityWorldSettingsData.Terrain t2 = new CityWorldSettingsData.Terrain(v, v, v, v, v, v, v, v, v, v, v, v, v,
                t.oddsOfPristineBuilding(), v, v);
        CityWorldSettingsData.Overgrowth og = d.overgrowth();
        CityWorldSettingsData.Overgrowth og2 = new CityWorldSettingsData.Overgrowth(v, og.intensity(), v, og.moss());
        CityWorldSettingsData.Shops sh = new CityWorldSettingsData.Shops(v, v, d.shops().oddsOfAtmInCivic(),
                d.shops().oddsOfAtmInShops(), d.shops().oddsOfAtmInMalls(), d.shops().bankPlazaRadius(),
                d.shops().oddsOfPokecenter(), d.shops().oddsOfGym(),
                d.shops().gymLeaderLevel());
        CityWorldSettingsData.Subways sw = new CityWorldSettingsData.Subways(v, v);
        return new CityWorldSettingsData(f, t2, d.spawns(), d.treasures(), d.world(), d.radius(), d.naming(),
                d.mobs(), og2, sh, d.decay(), d.caves(), sw, d.structures(), d.cities(), d.roads(), d.addons(),
                d.zones());
    }

    /**
     * Copies a {@link CityWorldSettingsData} (the datapack registry element) onto the runtime fields.
     * Grouped exactly as the record is — features, terrain, spawns, treasures, world, radius — so the
     * two stay easy to diff. Runs before the style/decay overrides in the constructor, so those win.
     */
    private void applyData(CityWorldSettingsData data) {
        CityWorldSettingsData.Features f = data.features();
        includeRoads = f.includeRoads();
        includeRoundabouts = f.includeRoundabouts();
        includeSewers = f.includeSewers();
        includeCisterns = f.includeCisterns();
        includeBasements = f.includeBasements();
        includeMines = f.includeMines();
        includeBunkers = f.includeBunkers();
        includeBuildings = f.includeBuildings();
        includeHouses = f.includeHouses();
        includeFarms = f.includeFarms();
        includeMunicipalities = f.includeMunicipalities();
        includeIndustrialSectors = f.includeIndustrialSectors();
        includeAirborneStructures = f.includeAirborneStructures();
        includeBuildingInteriors = f.includeBuildingInteriors();
        includeSchematics = f.includeSchematics();
        includeNamedRoads = f.includeNamedRoads();

        CityWorldSettingsData.Terrain t = data.terrain();
        includeCaves = t.includeCaves();
        includeLavaFields = t.includeLavaFields();
        includeSeas = t.includeSeas();
        includeMountains = t.includeMountains();
        includeOres = t.includeOres();
        includeBones = t.includeBones();
        includeFires = t.includeFires();
        includeAbovegroundFluids = t.includeAbovegroundFluids();
        includeUndergroundFluids = t.includeUndergroundFluids();
        includeWorkingLights = t.includeWorkingLights();
        includeDecayedRoads = t.includeDecayedRoads();
        includeDecayedBuildings = t.includeDecayedBuildings();
        includeDecayedNature = t.includeDecayedNature();
        oddsOfPristineBuilding = t.oddsOfPristineBuilding();
        windingCaves = t.windingCaves();
        largeCaverns = t.largeCaverns();
        CityWorldSettingsData.Overgrowth og = data.overgrowth();
        includeOvergrowth = og.enabled();
        overgrowthIntensity = og.intensity();
        capVines = og.capVines();
        overgrowthMoss = og.moss();
        caves = data.caves();
        structures = data.structures();
        cities = data.cities();
        includeShops = data.shops().enabled();
        includeMalls = data.shops().malls();
        oddsOfAtmInCivic = data.shops().oddsOfAtmInCivic();
        oddsOfAtmInShops = data.shops().oddsOfAtmInShops();
        oddsOfAtmInMalls = data.shops().oddsOfAtmInMalls();
        bankPlazaRadius = data.shops().bankPlazaRadius();
        oddsOfPokecenter = data.shops().oddsOfPokecenter();
        oddsOfGym = data.shops().oddsOfGym();
        gymLeaderLevel = data.shops().gymLeaderLevel();
        includeSubways = data.subways().enabled();
        spawnersInSubways = data.subways().spawners();
        subwayStops = data.subways().stops();
        oddsOfParkedTrain = data.subways().oddsOfTrain();
        trainCarriages = data.subways().trainCarriages();
        smoothBends = data.subways().smoothBends();
        electricSubways = data.subways().electric();
        stationCharge = data.subways().stationCharge();
        subwayTrack = data.subways().track();
        subwayBendRadius = data.subways().bendRadius();
        subwayLoops = data.subways().loops();
        subwayTrains = data.subways().trains();
        addons = data.addons();
        driveOnLeft = data.roads().driveOnLeft();
        roadKindsEnabled = data.roads().kinds().enabled();
        missingStreets = data.roads().kinds().missingStreets();
        mainRoadSpacing = data.roads().kinds().mainSpacing();
        mainRoadJitter = data.roads().kinds().mainJitter();
        narrowRoads = data.roads().kinds().narrowRoads();
        highwayEvery = data.roads().kinds().highwayEvery();
        countryRailways = data.roads().kinds().railways();
        countryHighways = data.roads().kinds().highways();
        speedLimitUrban = data.roads().speedLimitUrban();
        speedLimitRural = data.roads().speedLimitRural();
        oddsOfSpeedRepeat = data.roads().oddsOfSpeedRepeat();
        wildBridgeRegion = data.roads().wildBridgeRegion();
        oddsOfStreetRope = data.roads().oddsOfStreetRope();
        includeSkybridges = data.roads().skybridges();
        oddsOfSkybridge = data.roads().oddsOfSkybridge();
        skybridgeMinFloors = data.roads().skybridgeMinFloors();
        includeVehicles = data.roads().vehicles().enabled();
        carParkVehicles = data.roads().vehicles().carParkVehicles();
        oddsOfParkedVehicle = data.roads().vehicles().oddsOfParkedVehicle();
        streetVehicles = data.roads().vehicles().streetVehicles();
        oddsOfStreetVehicle = data.roads().vehicles().oddsOfStreetVehicle();
        vehicleFuel = data.roads().vehicles().fuel();
        vehicleFuelMin = data.roads().vehicles().fuelMin();
        includeCarParks = data.roads().carParks().enabled();
        oddsOfSurfaceCarPark = data.roads().carParks().oddsOfSurface();
        oddsOfMultiStoreyCarPark = data.roads().carParks().oddsOfMultiStorey();
        carParkMinLevels = Math.max(2, data.roads().carParks().minLevels());
        carParkMaxLevels = Math.max(carParkMinLevels, data.roads().carParks().maxLevels());
        includeWildBridges = data.roads().wildBridges();
        wildBridgeDepth = data.roads().wildBridgeDepth();
        wildBridgeSpan = data.roads().wildBridgeSpan();
        oddsOfWildBridge = data.roads().oddsOfWildBridge();
        CityWorldSettingsData.Decay dk = data.decay();
        buildingDecayIntensity = dk.buildingIntensity();
        roadDecayIntensity = dk.roadIntensity();
        oddsOfDecayFire = dk.oddsOfDecayFire();
        oddsOfPristineRoad = dk.oddsOfPristineRoad();
        zones = data.zones();
        vaults = dk.vaults();
        hiddenSpawners = dk.hiddenSpawners();
        railDecay = dk.railways();
        highwayDecay = dk.highways();
        brokenCables = dk.cables();
        freestandingDecay = dk.freestanding();

        CityWorldSettingsData.Spawns s = data.spawns();
        spawnBeings = s.spawnBeings();
        spawnBaddies = s.spawnBaddies();
        spawnAnimals = s.spawnAnimals();
        spawnVagrants = s.spawnVagrants();
        nameVillagers = s.nameVillagers();
        showVillagersNames = s.showVillagersNames();
        wildAnimals = s.wildAnimals();
        cityAnimals = s.cityAnimals();
        residents = s.residents();

        CityWorldSettingsData.Treasures r = data.treasures();
        treasuresInMines = r.treasuresInMines();
        spawnersInMines = r.spawnersInMines();
        treasuresInBunkers = r.treasuresInBunkers();
        spawnersInBunkers = r.spawnersInBunkers();
        treasuresInSewers = r.treasuresInSewers();
        spawnersInSewers = r.spawnersInSewers();
        treasuresInBuildings = r.treasuresInBuildings();
        oddsOfTreasureInMines = r.oddsOfTreasureInMines();
        oddsOfTreasureInBunkers = r.oddsOfTreasureInBunkers();
        oddsOfTreasureInSewers = r.oddsOfTreasureInSewers();
        oddsOfTreasureInBuildings = r.oddsOfTreasureInBuildings();
        oddsOfAlcoveInMines = r.oddsOfAlcoveInMines();
        oddsOfFinds = r.oddsOfFinds();
        interiors = r.interiors();

        CityWorldSettingsData.World w = data.world();
        useModdedBiomes = w.useModdedBiomes();
        wildDecoration = w.wildDecoration();
        climateWarmth = w.climateWarmth();
        biomeScale = w.biomeScale();
        moddedBiomeShare = w.moddedBiomeShare();
        packPreset = w.packPreset();
        moddedBiomeGrain = w.moddedBiomeGrain();
        look = w.look();
        schematics = w.schematics();
        // "only": a city of the player's schematics alone, so none of CityWorld's own buildings anywhere (the
        // malls, stations, farmsteads and wild outposts that setting gates go with them)
        if (includeSchematics && schematicsOnly())
            includeBuildings = false;
        treeStyle = w.treeStyle();
        spawnTrees = w.spawnTrees();
        subSurfaceStyle = w.subSurfaceStyle();
        ruralnessLevel = w.ruralnessLevel();
        maxBuildingFloors = w.maxBuildingFloors();
        broadcastSpecialPlaces = w.broadcastSpecialPlaces();
        announcedLandmarks = java.util.Set.copyOf(w.announcedLandmarks());

        CityWorldSettingsData.Radius d = data.radius();
        centerPointOfChunkRadiusX = d.centerPointOfChunkRadiusX();
        centerPointOfChunkRadiusZ = d.centerPointOfChunkRadiusZ();
        constructChunkRadius = d.constructChunkRadius();
        roadChunkRadius = d.roadChunkRadius();
        cityChunkRadius = d.cityChunkRadius();
        buildOutsideRadius = d.buildOutsideRadius();
        minInbetweenChunkDistanceOfCities = d.minInbetweenChunkDistanceOfCities();

        CityWorldSettingsData.Naming n = data.naming();
        villagerGivenNames = n.villagerGivenNames();
        villagerSurnames = n.villagerSurnames();
        streetTerms = n.streetTerms();
        streetPrefixes = n.streetPrefixes();
        streetStarts = n.streetStarts();
        streetEnds = n.streetEnds();
        streetSuffixes = n.streetSuffixes();
        fossilPrefixes = n.fossilPrefixes();
        fossilSuffixes = n.fossilSuffixes();
        professionNames = n.professionNames();
        placeNames = n.placeNames();
        placeStarts = n.placeStarts();
        placeEnds = n.placeEnds();
        placeFormat = n.placeFormat();
        districtSize = n.districtSize();
        namesAppend = n.append();
        language = n.language() == null ? "" : n.language().trim();

        CityWorldSettingsData.Mobs m = data.mobs();
        mobsAppend = m.append();
        mobGoodies = resolveEntities(m.goodies(), "goodies");
        mobBaddies = resolveEntities(m.baddies(), "baddies");
        mobAnimals = resolveEntities(m.animals(), "animals");
        mobSeaAnimals = resolveEntities(m.seaAnimals(), "seaAnimals");
        mobVagrants = resolveEntities(m.vagrants(), "vagrants");
        mobSewers = resolveEntities(m.sewers(), "sewers");
        mobMine = resolveEntities(m.mine(), "mine");
        mobBunker = resolveEntities(m.bunker(), "bunker");
        mobWaterPit = resolveEntities(m.waterPit(), "waterPit");
        mobLavaPit = resolveEntities(m.lavaPit(), "lavaPit");
    }

    /**
     * Snapshots the <em>effective</em> settings back into a {@link CityWorldSettingsData} — the values
     * as they generate, i.e. after {@code applyData}, the {@code decayed} override and the world-style
     * validation have all run. This is what {@code /cityexport} bottles into a datapack, so a world
     * hand-tuned in the single-player Customize screen (or by a chosen style) can be shipped to a
     * server verbatim. The name/mob lists round-trip as whatever the source carried: empty when the
     * world kept the compiled defaults (so an export stays compact), the overriding list otherwise.
     */
    public CityWorldSettingsData toData() {
        CityWorldSettingsData.Features features = new CityWorldSettingsData.Features(
                includeRoads, includeRoundabouts, includeSewers, includeCisterns, includeBasements, includeMines,
                includeBunkers, includeBuildings, includeHouses, includeFarms, includeMunicipalities,
                includeIndustrialSectors, includeAirborneStructures, includeBuildingInteriors, includeSchematics,
                includeNamedRoads);
        CityWorldSettingsData.Terrain terrain = new CityWorldSettingsData.Terrain(
                includeCaves, includeLavaFields, includeSeas, includeMountains, includeOres, includeBones,
                includeFires, includeAbovegroundFluids, includeUndergroundFluids, includeWorkingLights,
                includeDecayedRoads, includeDecayedBuildings, includeDecayedNature, oddsOfPristineBuilding,
                windingCaves, largeCaverns);
        CityWorldSettingsData.Spawns spawns = new CityWorldSettingsData.Spawns(
                spawnBeings, spawnBaddies, spawnAnimals, spawnVagrants, nameVillagers, showVillagersNames,
                wildAnimals, cityAnimals, residents);
        CityWorldSettingsData.Treasures treasures = new CityWorldSettingsData.Treasures(
                treasuresInMines, spawnersInMines, treasuresInBunkers, spawnersInBunkers, treasuresInSewers,
                spawnersInSewers, treasuresInBuildings, oddsOfTreasureInMines, oddsOfTreasureInBunkers,
                oddsOfTreasureInSewers, oddsOfTreasureInBuildings, oddsOfAlcoveInMines, oddsOfFinds, interiors);
        CityWorldSettingsData.World world = new CityWorldSettingsData.World(
                treeStyle, spawnTrees, subSurfaceStyle, ruralnessLevel, maxBuildingFloors, broadcastSpecialPlaces,
                java.util.List.copyOf(announcedLandmarks), useModdedBiomes, wildDecoration, climateWarmth, biomeScale,
                moddedBiomeShare, packPreset, moddedBiomeGrain, look, schematics);
        CityWorldSettingsData.Radius radius = new CityWorldSettingsData.Radius(
                centerPointOfChunkRadiusX, centerPointOfChunkRadiusZ, constructChunkRadius, roadChunkRadius,
                cityChunkRadius, buildOutsideRadius, minInbetweenChunkDistanceOfCities);
        CityWorldSettingsData.Naming naming = new CityWorldSettingsData.Naming(
                villagerGivenNames, villagerSurnames, streetTerms, streetPrefixes, streetStarts, streetEnds,
                streetSuffixes, fossilPrefixes, fossilSuffixes, professionNames, namesAppend, placeNames, placeStarts,
                placeEnds, placeFormat, districtSize, language);
        CityWorldSettingsData.Mobs mobs = new CityWorldSettingsData.Mobs(
                ids(mobGoodies), ids(mobBaddies), ids(mobAnimals), ids(mobSeaAnimals), ids(mobVagrants),
                ids(mobSewers), ids(mobMine), ids(mobBunker), ids(mobWaterPit), ids(mobLavaPit), mobsAppend);
        CityWorldSettingsData.Overgrowth overgrowth = new CityWorldSettingsData.Overgrowth(
                includeOvergrowth, overgrowthIntensity, capVines, overgrowthMoss);
        CityWorldSettingsData.Shops shops = new CityWorldSettingsData.Shops(includeShops, includeMalls, oddsOfAtmInCivic,
                oddsOfAtmInShops, oddsOfAtmInMalls, bankPlazaRadius, oddsOfPokecenter, oddsOfGym, gymLeaderLevel);
        // from the ruined Nether, its overworld's: a pack exported there would else ruin the next world as hard
        CityWorldSettingsData.Decay decay = beforeNether != null ? beforeNether : decayData();
        CityWorldSettingsData.Subways subways = new CityWorldSettingsData.Subways(includeSubways, spawnersInSubways,
                subwayStops, oddsOfParkedTrain, trainCarriages, smoothBends, electricSubways, stationCharge, subwayTrack,
                subwayBendRadius, subwayLoops, subwayTrains);
        CityWorldSettingsData.Roads roads = new CityWorldSettingsData.Roads(driveOnLeft, speedLimitUrban, speedLimitRural,
                oddsOfSpeedRepeat, includeSkybridges, oddsOfSkybridge, skybridgeMinFloors, oddsOfStreetRope, includeWildBridges,
                wildBridgeDepth, wildBridgeSpan, oddsOfWildBridge, wildBridgeRegion,
                new CityWorldSettingsData.Vehicles(includeVehicles, carParkVehicles, oddsOfParkedVehicle,
                        streetVehicles, oddsOfStreetVehicle, vehicleFuel, vehicleFuelMin),
                new CityWorldSettingsData.CarParks(includeCarParks, oddsOfSurfaceCarPark, oddsOfMultiStoreyCarPark,
                        carParkMinLevels, carParkMaxLevels),
                new CityWorldSettingsData.Kinds(roadKindsEnabled, mainRoadSpacing, mainRoadJitter, missingStreets, narrowRoads,
                        highwayEvery, countryRailways, countryHighways));
        return new CityWorldSettingsData(features, terrain, spawns, treasures, world, radius, naming, mobs,
                overgrowth, shops, decay, caves, subways, structures, cities, roads, addons, zones);
    }

    /** Other mods' settings for this world ({@code "addons"}, 7.5): carried through untouched. */
    public java.util.Map<String, java.util.Map<String, String>> addons = java.util.Map.of();

    private static List<String> ids(List<EntityType> types) {
        return types.stream().map(EntityType::toString).toList();
    }

    /**
     * Resolves a datapack mob-bag (entity ids) to {@code EntityType}s, dropping and logging any the
     * registry doesn't know — a typo skips one entity rather than crashing the world, matching
     * upstream's reader which validated names and reported the unknowns. An empty input stays empty,
     * which the {@code SpawnProvider} reader reads as "keep the compiled bag".
     */
    private static java.util.List<me.daddychurchill.CityWorld.compat.EntityType> resolveEntities(
            java.util.List<String> ids, String listName) {
        if (ids.isEmpty())
            return java.util.List.of();
        java.util.List<me.daddychurchill.CityWorld.compat.EntityType> out = new java.util.ArrayList<>(ids.size());
        for (String id : ids) {
            me.daddychurchill.CityWorld.compat.EntityType type =
                    me.daddychurchill.CityWorld.compat.EntityType.of(id);
            if (type == null)
                CityWorldMod.LOGGER.warn("CityWorld: mob list \"{}\" names unknown entity \"{}\" — skipping it",
                        listName, id);
            else
                out.add(type);
        }
        return out;
    }

    /**
     * Turns the raw radius knobs into the {@code checkXxxRange} gates that {@link #inCityRange} and
     * friends consult. A verbatim port of upstream's "validate the range values" block; the radii
     * themselves come from the datapack's {@code radius} block. {@code buildOutsideRadius} inverts the sense:
     * build the ring <em>outside</em> the radius rather than the disc inside it.
     */
    private void deriveRangeFlags() {
        if (buildOutsideRadius) {
            constructChunkRadius = Math.max(0, constructChunkRadius);
            roadChunkRadius = Math.max(constructChunkRadius, roadChunkRadius);
            cityChunkRadius = Math.max(roadChunkRadius, cityChunkRadius);

            checkConstructRange = constructChunkRadius > 0;
            checkRoadRange = roadChunkRadius > 0;
            checkCityRange = cityChunkRadius > 0;

            if (roadChunkRadius == Integer.MAX_VALUE) {
                includeRoads = false;
                includeSewers = false;
            }
            if (cityChunkRadius == Integer.MAX_VALUE) {
                includeCisterns = false;
                includeBasements = false;
                includeMines = false;
                includeBunkers = false;
                includeBuildings = false;
                includeHouses = false;
                includeFarms = false;
            }
        } else {
            constructChunkRadius = Math.min(Integer.MAX_VALUE, constructChunkRadius);
            roadChunkRadius = Math.min(constructChunkRadius, roadChunkRadius);
            cityChunkRadius = Math.min(roadChunkRadius, cityChunkRadius);

            checkConstructRange = constructChunkRadius < Integer.MAX_VALUE;
            checkRoadRange = roadChunkRadius < Integer.MAX_VALUE;
            checkCityRange = cityChunkRadius < Integer.MAX_VALUE;

            if (roadChunkRadius == 0) {
                includeRoads = false;
                includeSewers = false;
            }
            if (cityChunkRadius == 0) {
                includeCisterns = false;
                includeBasements = false;
                includeMines = false;
                includeBunkers = false;
                includeBuildings = false;
                includeHouses = false;
                includeFarms = false;
            }
        }
        checkMinInbetweenChunkDistanceOfCities = minInbetweenChunkDistanceOfCities > 0;
    }

    /**
     * Applies a world style's fixed overrides on top of the loaded defaults. A verbatim port of
     * upstream's method: each style forces a handful of toggles (and {@code SPARSE} the placement
     * radii). {@code CLASSIC} only pins the subsurface style. Comments preserved.
     */
    private void validateSettingsAgainstWorldStyle(WorldStyle style) {
        // The subway is a modern-Minecraft thing (rails, white tile, copper bulbs): MODERN and APOCALYPSE only,
        // forced off everywhere else so the Customize screen greys it there.
        if (style != WorldStyle.MODERN && style != WorldStyle.APOCALYPSE)
            includeSubways = false; // DIFFERENT

        // now get the right defaults for the world style
        // anything commented out is up for user modification
        switch (style) {
        case CLASSIC:
        case MODERN: // shares CLASSIC's only forced override here; MODERN's facets are style-conditional
                    // elsewhere (isModernStyle) rather than settings this pass forces
        case METRO:
            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case SPARSE:
            centerPointOfChunkRadiusX = 0; // DIFFERENT
            centerPointOfChunkRadiusZ = 0; // DIFFERENT
            constructChunkRadius = 150; // DIFFERENT
            roadChunkRadius = 150; // DIFFERENT
            cityChunkRadius = 50; // DIFFERENT
            buildOutsideRadius = false; // DIFFERENT
            minInbetweenChunkDistanceOfCities = 100; // DIFFERENT

            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case NATURE:
            includeRoads = false; // DIFFERENT
            includeRoundabouts = false; // DIFFERENT
            break;
        case DESTROYED:
            includeDecayedRoads = true; // DIFFERENT
            includeDecayedBuildings = true; // DIFFERENT
            includeDecayedNature = true; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            // Heavy war-zone damage, but the buildings still READ as buildings — a touch above baseline
            // collapse, with scattered burning wreckage rather than a firestorm (fires stay ON here).
            buildingDecayIntensity = 1.1; // DIFFERENT — heavier than a normal ruin, not obliterated
            roadDecayIntensity = 1.1; // DIFFERENT
            oddsOfDecayFire = 0.07; // DIFFERENT — the odd burning wreck, not a carpet of flame

            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case APOCALYPSE:
            // A MODERN world gone to ruin. Streets and buildings decay, but the land itself stays lush and
            // wet — nature decay stays OFF (it drains the seas), then a heavy overgrowth pass reclaims the
            // ruins and the dark places crawl with the risen dead. These are the style's invariants, applied
            // last so they hold however the style was picked (preset or the Customize screen).
            includeDecayedRoads = true; // DIFFERENT
            includeDecayedBuildings = true; // DIFFERENT
            includeDecayedNature = false; // DIFFERENT — keep the wet green world
            includeDecayedFires = false; // DIFFERENT — no burning-debris fires in the ruins (campfires stay)

            // overgrowth on, fairly heavy, is the style's DEFAULT (styleDefaults, apocalypse.json), no longer forced
            // here: "Whenever I disable overgrowth in an apocalypse preset the moss carpets and vines still generate"
            // (issue #12). A world made before 7.4 keeps it forced (CityWorldGenerator.overgrows): its half-grown
            // ruins would otherwise stop at a chunk edge.
            styleForcedOvergrowth = true;

            // A slow, gentle decay the greenery is reclaiming (I Am Legend, not Mad Max): light collapse,
            // no burning ruins (fires already off above), and a fair few roads still usable. From 8.2 these are the
            // style's defaults: takeOwnDecay puts back what the world's own settings ask for.
            buildingDecayIntensity = APOCALYPSE_BUILDING_DECAY; // DIFFERENT — gentle, weathered, not obliterated
            roadDecayIntensity = APOCALYPSE_ROAD_DECAY; // DIFFERENT
            oddsOfPristineRoad = APOCALYPSE_PRISTINE_ROADS; // DIFFERENT — ~30% of roads still pass

            spawnBaddies = Odds.oddsSomewhatLikely; // DIFFERENT — up the hostiles
            spawnersInMines = true; // DIFFERENT
            spawnersInSewers = true; // DIFFERENT
            spawnersInBunkers = true; // DIFFERENT

            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT (modern-family)
            break;
        case MAZE:
            includeRoads = true; // This has to be true in order for things to generate correctly
            includeRoundabouts = false; // DIFFERENT
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT

            spawnersInMines = false; // DIFFERENT
            spawnersInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInBunkers = false; // DIFFERENT

            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case ASTRAL:
            includeRoundabouts = false; // DIFFERENT
            includeSewers = false; // DIFFERENT
            includeCisterns = false; // DIFFERENT
            includeBasements = false; // DIFFERENT
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT
            includeFarms = false; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            includeSeas = true; // THIS MUST BE SET TO TRUE
            includeMountains = true; // THIS MUST BE SET TO TRUE

            spawnersInBunkers = false; // DIFFERENT
            spawnersInMines = false; // DIFFERENT
            spawnersInSewers = false; // DIFFERENT

            treasuresInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInSewers = false; // DIFFERENT

            includeUndergroundFluids = false; // THIS MUST BE SET TO FALSE
            includeAbovegroundFluids = false; // THIS MUST BE SET TO FALSE
            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case FLOATING:
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            includeCaves = false; // DIFFERENT
            includeLavaFields = false; // DIFFERENT
            includeSeas = false; // DIFFERENT
            includeMountains = true; // THIS MUST BE SET TO TRUE
            includeOres = false; // DIFFERENT
            includeBones = false; // DIFFERENT
            includeFires = false; // DIFFERENT

            spawnersInBunkers = false; // DIFFERENT
            spawnersInMines = false; // DIFFERENT
            spawnersInSewers = false; // DIFFERENT

            treasuresInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInSewers = false; // DIFFERENT

            includeUndergroundFluids = false; // DIFFERENT
            includeAbovegroundFluids = true; // THIS MUST BE SET TO TRUE

            break;
        case FLOODED:
            includeRoundabouts = false; // DIFFERENT
            includeSewers = false; // DIFFERENT
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            includeCaves = false; // DIFFERENT
            includeLavaFields = false; // DIFFERENT
            includeSeas = true; // THIS MUST BE SET TO TRUE
            includeMountains = true; // THIS MUST BE SET TO TRUE
            includeFires = false; // DIFFERENT

            spawnersInBunkers = false; // DIFFERENT
            spawnersInMines = false; // DIFFERENT
            spawnersInSewers = false; // DIFFERENT

            treasuresInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInSewers = false; // DIFFERENT

            includeUndergroundFluids = false; // DIFFERENT
            includeAbovegroundFluids = true; // THIS MUST BE SET TO TRUE
            includeWorkingLights = false; // DIFFERENT
            includeNamedRoads = false; // DIFFERENT
            includeDecayedRoads = false; // DIFFERENT
            includeDecayedBuildings = false; // DIFFERENT
            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case SANDDUNES:
            includeRoundabouts = false; // DIFFERENT
            includeSewers = false; // DIFFERENT
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            includeCaves = false; // DIFFERENT
            includeLavaFields = false; // DIFFERENT
            includeSeas = true; // THIS MUST BE SET TO TRUE
            includeMountains = true; // THIS MUST BE SET TO TRUE

            spawnersInBunkers = false; // DIFFERENT
            spawnersInMines = false; // DIFFERENT
            spawnersInSewers = false; // DIFFERENT

            treasuresInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInSewers = false; // DIFFERENT

            includeAbovegroundFluids = false; // THIS MUST BE SET TO FALSE
            includeWorkingLights = false; // DIFFERENT
            includeNamedRoads = false; // DIFFERENT
            includeDecayedNature = true; // DIFFERENT
            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        case SNOWDUNES:
            includeRoundabouts = false; // DIFFERENT
            includeSewers = false; // DIFFERENT
            includeMines = false; // DIFFERENT
            includeBunkers = false; // DIFFERENT
            includeAirborneStructures = false; // DIFFERENT;

            includeCaves = false; // DIFFERENT
            includeLavaFields = false; // DIFFERENT
            includeSeas = true; // THIS MUST BE SET TO TRUE
            includeMountains = true; // THIS MUST BE SET TO TRUE

            spawnersInBunkers = false; // DIFFERENT
            spawnersInMines = false; // DIFFERENT
            spawnersInSewers = false; // DIFFERENT

            treasuresInBunkers = false; // DIFFERENT
            treasuresInMines = false; // DIFFERENT
            treasuresInSewers = false; // DIFFERENT

            includeAbovegroundFluids = true; // THIS MUST BE SET TO TRUE
            includeWorkingLights = false; // DIFFERENT
            includeNamedRoads = false; // DIFFERENT
            subSurfaceStyle = SubSurfaceStyle.NONE; // DIFFERENT
            break;
        }
    }

    /**
     * The centre a chunk measures its distance against. With min-inbetween spacing on (SPARSE), each
     * chunk snaps to the nearest tiled centre so cities repeat every {@code minInbetween} chunks;
     * otherwise it is the single configured centre point. Upstream used a Bukkit {@code Vector};
     * here it is two ints and a plain Euclidean distance in {@link #distanceToCentre}.
     */
    private int centreX(int x) {
        return checkMinInbetweenChunkDistanceOfCities ? calcOrigin(x, centerPointOfChunkRadiusX)
                : centerPointOfChunkRadiusX;
    }

    private int centreZ(int z) {
        return checkMinInbetweenChunkDistanceOfCities ? calcOrigin(z, centerPointOfChunkRadiusZ)
                : centerPointOfChunkRadiusZ;
    }

    // Snaps a coordinate down to the nearest multiple of the city spacing, offset from the centre —
    // ported verbatim from upstream's calcOrigin.
    private int calcOrigin(int i, int offset) {
        i = i - offset;
        if (i >= 0) {
            i = i / minInbetweenChunkDistanceOfCities * minInbetweenChunkDistanceOfCities;
        } else {
            i = -((Math.abs(i + 1) / minInbetweenChunkDistanceOfCities * minInbetweenChunkDistanceOfCities)
                    + minInbetweenChunkDistanceOfCities);
        }
        return i + offset;
    }

    private double distanceToCentre(int x, int z) {
        double dx = x - centreX(x);
        double dz = z - centreZ(z);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Whether a chunk is inside (or, with {@code buildOutsideRadius}, outside) the city radius. When
     * the range is not being checked — every style but {@code SPARSE} so far — this answers
     * {@code true} everywhere, so an unconfigured world builds city wherever the terrain allows.
     */
    public boolean inCityRange(int chunkX, int chunkZ) {
        if (checkCityRange) {
            double d = distanceToCentre(chunkX, chunkZ);
            return buildOutsideRadius ? d > cityChunkRadius : d <= cityChunkRadius;
        }
        return true;
    }

    /** As {@link #inCityRange}, for the road network's own radius. */
    public boolean inRoadRange(int chunkX, int chunkZ) {
        if (checkRoadRange) {
            double d = distanceToCentre(chunkX, chunkZ);
            return buildOutsideRadius ? d > roadChunkRadius : d <= roadChunkRadius;
        }
        return true;
    }

    /** As {@link #inCityRange}, for the constructs (quarries, gravel pits). */
    public boolean inConstructRange(int chunkX, int chunkZ) {
        if (checkConstructRange) {
            double d = distanceToCentre(chunkX, chunkZ);
            return buildOutsideRadius ? d > constructChunkRadius : d <= constructChunkRadius;
        }
        return true;
    }
}
