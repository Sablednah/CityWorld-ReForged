package me.daddychurchill.CityWorld.client;

import java.util.ArrayList;
import me.daddychurchill.CityWorld.Support.Say;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import me.daddychurchill.CityWorld.CityWorldGenerator.WorldStyle;
import me.daddychurchill.CityWorld.CityWorldSettings.SubSurfaceStyle;
import me.daddychurchill.CityWorld.Plugins.TreeProvider.TreeStyle;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The "Customize" screen for the CityWorld world type on the single-player create-world screen — the
 * modded counterpart of vanilla's Superflat/Single-Biome editors, reached via
 * {@link net.minecraftforge.client.event.RegisterPresetEditorsEvent} (see {@link CityWorldClient}).
 *
 * <p>It edits the world <b>style</b> plus the value knobs of {@link CityWorldSettingsData}, laid out in
 * scrollable, headed sections (Features / Terrain / Spawns / Treasures / World). On <em>Done</em> it
 * hands back a {@link Result} — the style and an inline settings object — which the caller bakes into
 * the create-world screen's overworld generator (an inline holder, so the tuned world needs no
 * datapack). Which vanilla and mod structures the world places has a page of its own
 * ({@link CityWorldStructuresScreen}), and so do saved presets ({@link CityWorldPresetsScreen}). The word lists, mob bags and city-radius knobs are <em>not</em> exposed here — they are
 * datapack-authored (see {@code config/cityworld/settings-example/}); this screen carries whatever the
 * incoming settings held for them through untouched.
 *
 * <p>Extends {@link OptionsSubScreen} to reuse vanilla's scrollable options list (with section
 * headers) and standard title/footer layout. Odds-style knobs are cycled through a small ladder of
 * named chances ({@link Chance}) rather than a raw 0..1 slider; the datapack gives exact control.
 */
public class CityWorldCustomizeScreen extends OptionsSubScreen {

    private static final Component TITLE = Component.translatable("cityworld.customize.title");
    static final int WIDTH = 150;
    static final int HEIGHT = 20;

    /** The result of a Done: the chosen style and the edited settings. */
    public record Result(WorldStyle style, CityWorldSettingsData settings, boolean ruinedNether, boolean cityWorldEnd) {}

    private final Consumer<Result> onDone;

    // What the incoming world carried for the parts this screen does not edit — carried through as-is.
    private final CityWorldSettingsData.Radius radius;
    private CityWorldSettingsData.Naming naming;
    private final CityWorldSettingsData.Mobs mobs;
    /** The underground dials (carve halo, cave patch shaping) — datapack-only, no widget here. */
    private final CityWorldSettingsData.Caves caves;
    /** Which vanilla and mod structures the world places — edited on its own page ({@link CityWorldStructuresScreen}). */
    private CityWorldSettingsData.Structures structures;
    private CityWorldSettingsData.Roads roads;
    /** Every structure set the install has, for that page; empty when the registries could not be read. */
    private final List<me.daddychurchill.CityWorld.worldgen.StructureChoices.Entry> structureEntries;
    /**
     * Each style's settings as its world preset ships them (CityWorld's or a pack's replacement) — what a style
     * change loads, so it matches picking that world type. A style missing here falls back to the compiled defaults.
     */
    private final java.util.Map<WorldStyle, CityWorldSettingsData> styleBases;

    // Working state — mutated live by the widgets, read back in buildResult().
    private WorldStyle style;
    // Which settings the current style locks (forces) — those widgets are greyed out. Recomputed on change.
    private java.util.Set<String> lockedKeys;

    // features
    private boolean includeRoads, includeRoundabouts, includeSewers, includeCisterns, includeBasements,
            includeMines, includeBunkers, includeBuildings, includeHouses, includeFarms, includeMunicipalities,
            includeIndustrialSectors, includeAirborneStructures, includeBuildingInteriors, includeSchematics,
            includeNamedRoads;
    // terrain
    private boolean includeCaves, includeLavaFields, includeSeas, includeMountains, includeOres, includeBones,
            includeFires, includeAbovegroundFluids, includeUndergroundFluids, includeWorkingLights,
            includeDecayedRoads, includeDecayedBuildings, includeDecayedNature, includeOvergrowth, capVines,
            includeShops, windingCaves, largeCaverns, includeSubways, spawnersInSubways, includeMalls, subwayStops, smoothBends, electricSubways;
    private Chance oddsOfTrain; // a train mod's parked trains at the stations (Support/Railway)
    private int trainCarriages; // carried through untouched (no picker yet)
    private int stationCharge; // carried through untouched (no picker yet)
    private String subwayTrack = CityWorldSettingsData.Railways.TRACK_AUTO; // subways.track: the Metro row
    private int subwayBendRadius = CityWorldSettingsData.Subways.BEND_RADIUS; // carried through untouched (no picker)
    private String subwayLoops = CityWorldSettingsData.Subways.LOOPS_WIDE; // (the same)
    private CityWorldSettingsData.Subways.Trains subwayTrains = CityWorldSettingsData.Subways.Trains.DEFAULT; // (the same)
    private double oddsOfPristineBuilding, overgrowthIntensity; // carried through untouched (no picker yet)
    private double overgrowthMoss;
    // decay group: the two intensities have one row, Decay amount (8.2); the rest is carried through untouched
    private double buildingDecayIntensity, roadDecayIntensity, oddsOfDecayFire, oddsOfPristineRoad;
    /** {@code zones}: the mix, the size and what a zone follows. */
    private CityWorldSettingsData.Zones zones = CityWorldSettingsData.Zones.DEFAULT;
    /** {@code decay.railways} (8.2): no row, carried through as it came. */
    private CityWorldSettingsData.RailDecay railDecay = CityWorldSettingsData.RailDecay.DEFAULT;
    private CityWorldSettingsData.HighwayDecay highwayDecay = CityWorldSettingsData.HighwayDecay.DEFAULT;
    private double brokenCables = CityWorldSettingsData.Decay.DEFAULT_CABLES;
    private double freestandingDecay = CityWorldSettingsData.Decay.DEFAULT_FREESTANDING;
    /** {@code decay.vaults}, {@code decay.hiddenSpawners}: empty = as the style has it. */
    private java.util.Optional<Boolean> vaults = java.util.Optional.empty(),
            hiddenSpawners = java.util.Optional.empty();
    // spawns
    private Chance spawnBeings, spawnBaddies, spawnAnimals, spawnVagrants;
    private boolean nameVillagers, showVillagersNames, wildAnimals, cityAnimals;
    /** How many residents are tried for, on the streets and on the floors of buildings (spawns.residents, 7.4). */
    private Crowd streetCrowd = Crowd.FEW, floorCrowd = Crowd.FEW;
    private double residentPlaces = CityWorldSettingsData.Residents.DEFAULT.places();
    // treasures
    private boolean treasuresInMines, spawnersInMines, treasuresInBunkers, spawnersInBunkers, treasuresInSewers,
            spawnersInSewers, treasuresInBuildings;
    private Chance oddsOfTreasureInMines, oddsOfTreasureInBunkers, oddsOfTreasureInSewers,
            oddsOfTreasureInBuildings, oddsOfAlcoveInMines, oddsOfFinds, oddsOfAtmInCivic, oddsOfAtmInShops,
            oddsOfAtmInMalls, oddsOfPokecenter, oddsOfGym;
    // interiors (7.4): the second pass's share and pets are rungs (Always and Rare are their defaults)
    private Chance clutter = Chance.ALWAYS, pets = Chance.RARE;
    private boolean roomFiles = true;
    /** Carried through as loaded: the planned flats' settings have no rows here yet. */
    private CityWorldSettingsData.Flats flats = CityWorldSettingsData.Flats.DEFAULT;
    /** Carried through as loaded: the strip lights' settings have no rows here. */
    private CityWorldSettingsData.Lights lights = CityWorldSettingsData.Lights.DEFAULT;
    // (8.2) and how bathrooms and kitchens are fitted out: kept as they came, like the two above
    private CityWorldSettingsData.Bathrooms bathrooms = CityWorldSettingsData.Bathrooms.DEFAULT;
    private CityWorldSettingsData.Kitchens kitchens = CityWorldSettingsData.Kitchens.DEFAULT;
    private CityWorldSettingsData.Vacant vacant = CityWorldSettingsData.Vacant.DEFAULT;
    private me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Civic civic = me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Civic.DEFAULT;
    private me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Warehouses warehouses = me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Warehouses.DEFAULT;
    private me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Factories factories = me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Factories.DEFAULT;
    private boolean schematicInteriors = true;
    /** Carried through as loaded: planned offices' and shops' settings have no rows here. */
    private me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Offices plannedOffices = me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Offices.DEFAULT;
    private me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Shops plannedShops = me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Shops.DEFAULT;
    private int gymLeaderLevel;
    // world
    private TreeStyle treeStyle;
    private Chance spawnTrees;
    private SubSurfaceStyle subSurfaceStyle;
    private Chance ruralnessLevel;
    private int maxBuildingFloors;
    private int bankPlazaRadius;
    /** Chunks round the spawn; must hold the default (2), or the picker would save its nearest rung instead. */
    private static final Integer[] PLAZA_CHOICES = { 0, 1, 2, 3, 4 };
    private boolean broadcastSpecialPlaces;
    private java.util.List<String> announcedLandmarks; // server-owner config: carried through, no widget
    /** Shown only when TerraBlender is installed; otherwise carried through untouched. */
    private boolean useModdedBiomes;
    private String schematics = CityWorldSettingsData.World.DEFAULT_SCHEMATICS;
    private CityWorldSettingsData.WildDecoration wildDecoration;
    private double climateWarmth;
    private double biomeScale;
    private double moddedBiomeShare;
    private String packPreset; // the world preset the land follows: the "Terrain from" row, or a pack's own

    /**
     * A world preset the land can follow ({@code world.packPreset}): one with a noise overworld. {@code feedsCityLand}
     * is whether CityWorld's own land can take biomes from it (a multi-noise biome source); one that cannot only
     * means something on vanilla land. {@code earth} is Terrarium Expanded's.
     */
    public record Terrain(String id, Component name, boolean feedsCityLand, boolean earth) {
    }

    private List<Terrain> terrains = List.of();

    /** The world presets the "Terrain from" row offers (read from the game by {@code CityWorldClient}). */
    /** The languages a world can be written in ({@code worldgen.WorldLanguages}): each one's id and its own name. */
    private java.util.Map<String, String> languages = java.util.Map.of();

    /** The language file a new world takes for this player's game language by itself; null for none (English). */
    private String gameLanguage;

    public CityWorldCustomizeScreen withLanguages(java.util.Map<String, String> languages, String gameLanguage) {
        this.languages = languages;
        this.gameLanguage = gameLanguage;
        return this;
    }

    public CityWorldCustomizeScreen withTerrains(List<Terrain> terrains) {
        this.terrains = terrains;
        return this;
    }
    private final int moddedBiomeGrain; // likewise
    private final String look; // a pack's: carried through untouched

    /** Cities in a vanilla world and their spacing, size and level range (settings "cities"). */
    private CityWorldSettingsData.Cities cities;
    /** Other mods' settings ({@code "addons"}), their rows' values among them (api.CustomizeRows). */
    private final java.util.Map<String, java.util.Map<String, String>> addons = new java.util.LinkedHashMap<>();
    /** Each add-on group's buttons, greyed while the group says they mean nothing here. */
    private final java.util.Map<me.daddychurchill.CityWorld.api.CustomizeRows.Group, List<AbstractWidget>> addonWidgets =
            new java.util.LinkedHashMap<>();

    /** True when a modpack lock fixes the world type: the style picker is shown but greyed out. */
    private final boolean styleLocked;

    /** Whether this world gets the ruined-city Nether instead of vanilla's (see {@code CityWorldRealms}). */
    private boolean ruinedNether;

    /** Whether this world gets CityWorld's End instead of vanilla's (see {@code CityWorldRealms}). */
    private boolean cityWorldEnd;

    public CityWorldCustomizeScreen(Screen parent, WorldStyle initialStyle, CityWorldSettingsData initial,
            boolean ruinedNether, boolean cityWorldEnd, boolean styleLocked,
            List<me.daddychurchill.CityWorld.worldgen.StructureChoices.Entry> structureEntries,
            java.util.Map<WorldStyle, CityWorldSettingsData> styleBases, Consumer<Result> onDone) {
        super(parent, Minecraft.getInstance().options, TITLE);
        this.onDone = onDone;
        this.structureEntries = structureEntries;
        this.styleBases = styleBases;
        this.structures = initial.structures();
        this.cities = initial.cities();
        for (var entry : initial.addons().entrySet())
            this.addons.put(entry.getKey(), new java.util.LinkedHashMap<>(entry.getValue()));
        this.styleLocked = styleLocked;
        // A pack lock wins over whatever the world carried.
        this.ruinedNether = CityWorldPackConfig.lockedRuinedNether().orElse(ruinedNether);
        this.cityWorldEnd = CityWorldPackConfig.lockedCityWorldEnd().orElse(cityWorldEnd);
        this.style = initialStyle;
        this.lockedKeys = me.daddychurchill.CityWorld.CityWorldSettings.styleLocks(initialStyle);

        this.radius = initial.radius();
        this.naming = initial.naming();
        this.mobs = initial.mobs();
        this.caves = initial.caves();
        this.useModdedBiomes = initial.world().useModdedBiomes();
        this.wildDecoration = initial.world().wildDecoration();
        this.climateWarmth = initial.world().climateWarmth();
        this.biomeScale = initial.world().biomeScale();
        this.moddedBiomeShare = initial.world().moddedBiomeShare();
        this.packPreset = initial.world().packPreset();
        this.moddedBiomeGrain = initial.world().moddedBiomeGrain();
        this.look = initial.world().look();
        this.schematics = initial.world().schematics();

        loadFrom(initial);
    }

    /** Load every editable field from a settings object — on open, and again on a style change (reset). */
    private void loadFrom(CityWorldSettingsData data) {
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
        includeShops = data.shops().enabled();
        includeMalls = data.shops().malls();
        oddsOfAtmInCivic = Chance.nearest(data.shops().oddsOfAtmInCivic());
        oddsOfAtmInShops = Chance.nearest(data.shops().oddsOfAtmInShops());
        oddsOfAtmInMalls = Chance.nearest(data.shops().oddsOfAtmInMalls());
        bankPlazaRadius = data.shops().bankPlazaRadius();
        oddsOfPokecenter = Chance.nearest(data.shops().oddsOfPokecenter());
        oddsOfGym = Chance.nearest(data.shops().oddsOfGym());
        gymLeaderLevel = data.shops().gymLeaderLevel();
        includeSubways = data.subways().enabled();
        spawnersInSubways = data.subways().spawners();
        subwayStops = data.subways().stops();
        oddsOfTrain = Chance.nearest(data.subways().oddsOfTrain());
        trainCarriages = data.subways().trainCarriages();
        smoothBends = data.subways().smoothBends();
        electricSubways = data.subways().electric();
        stationCharge = data.subways().stationCharge();
        subwayTrack = data.subways().track();
        subwayBendRadius = data.subways().bendRadius();
        subwayLoops = data.subways().loops();
        subwayTrains = data.subways().trains();
        this.roads = data.roads();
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
        spawnBeings = Chance.nearest(s.spawnBeings());
        spawnBaddies = Chance.nearest(s.spawnBaddies());
        spawnAnimals = Chance.nearest(s.spawnAnimals());
        spawnVagrants = Chance.nearest(s.spawnVagrants());
        nameVillagers = s.nameVillagers();
        showVillagersNames = s.showVillagersNames();
        wildAnimals = s.wildAnimals();
        cityAnimals = s.cityAnimals();
        streetCrowd = Crowd.nearest(s.residents().streets(), true);
        floorCrowd = Crowd.nearest(s.residents().floors(), false);
        residentPlaces = s.residents().places();

        CityWorldSettingsData.Treasures r = data.treasures();
        treasuresInMines = r.treasuresInMines();
        spawnersInMines = r.spawnersInMines();
        treasuresInBunkers = r.treasuresInBunkers();
        spawnersInBunkers = r.spawnersInBunkers();
        treasuresInSewers = r.treasuresInSewers();
        spawnersInSewers = r.spawnersInSewers();
        treasuresInBuildings = r.treasuresInBuildings();
        oddsOfTreasureInMines = Chance.nearest(r.oddsOfTreasureInMines());
        oddsOfTreasureInBunkers = Chance.nearest(r.oddsOfTreasureInBunkers());
        oddsOfTreasureInSewers = Chance.nearest(r.oddsOfTreasureInSewers());
        oddsOfTreasureInBuildings = Chance.nearest(r.oddsOfTreasureInBuildings());
        oddsOfAlcoveInMines = Chance.nearest(r.oddsOfAlcoveInMines());
        oddsOfFinds = Chance.nearest(r.oddsOfFinds());
        clutter = Chance.nearest(r.interiors().clutter());
        pets = Chance.nearest(r.interiors().pets());
        roomFiles = r.interiors().roomFiles();
        flats = r.interiors().flats();
        lights = r.interiors().lights();
        bathrooms = r.interiors().bathrooms();
        kitchens = r.interiors().kitchens();
        vacant = r.interiors().vacant();
        civic = r.interiors().civic();
        warehouses = r.interiors().warehouses();
        factories = r.interiors().factories();
        schematicInteriors = r.interiors().schematics();
        plannedOffices = r.interiors().offices();
        plannedShops = r.interiors().shops();

        CityWorldSettingsData.World w = data.world();
        treeStyle = w.treeStyle();
        spawnTrees = Chance.nearest(w.spawnTrees());
        subSurfaceStyle = w.subSurfaceStyle();
        ruralnessLevel = Chance.nearest(w.ruralnessLevel());
        // snap to a picker rung so the button always shows exactly what Done will save (the Chance
        // settings all behave this way); a hand-edited in-between value is preserved only if untouched
        // by never entering the screen — same contract as everything else here.
        maxBuildingFloors = nearestFloors(w.maxBuildingFloors());
        broadcastSpecialPlaces = w.broadcastSpecialPlaces();
        announcedLandmarks = w.announcedLandmarks();
    }

    /** 1.20.1's OptionsSubScreen has no addOptions() hook, so {@link #init()} calls this. */
    private void buildOptions() {
        List<AbstractWidget> row = new ArrayList<>();

        header(Say.tr("World style"));
        CycleButton<WorldStyle> stylePicker = cycle("Style", WorldStyle.values(), style,
                CityWorldCustomizeScreen::styleLabel, this::onStyleChanged);
        if (styleLocked) {
            stylePicker.active = false;
            stick(stylePicker, net.minecraft.client.gui.components.Tooltip
                    .create(Component.translatable("cityworld.lock.style")));
        }
        addRow(stylePicker, null);

        // 8.1: what the world is written in. English and every language a file is there for; one the world already
        // names with no file here stays in the list, so opening the screen and pressing Done changes nothing.
        // Left alone ("") the world is written in the player's own game language where there is a file for it
        // (client.WorldTypeLock stamps it as the world is made), so English is then a choice of its own, "en_us".
        java.util.List<String> written = new ArrayList<>(List.of(""));
        if (gameLanguage != null)
            written.add("en_us");
        written.addAll(languages.keySet());
        if (!written.contains(naming.language()))
            written.add(naming.language());
        if (written.size() > 1) {
            CycleButton<String> language = cycle("Signs and names", written.toArray(new String[0]), naming.language(),
                    v -> v.isEmpty() && gameLanguage != null
                            ? Say.tr("Auto (%s)", languages.getOrDefault(gameLanguage, gameLanguage))
                            : v.isEmpty() || v.equals("en_us") ? Component.literal("English")
                                    : Component.literal(languages.getOrDefault(v, v)),
                    v -> naming = naming.withLanguage(v));
            stick(language, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                    "The language the world itself is written in: its street, place and people's names, its shop"
                            + " fronts and the words on its signs. They are part of the world, the same for everyone"
                            + " who plays in it, and are not changed by the game's own language setting afterwards. A"
                            + " new world takes your game's language where CityWorld has it, and English otherwise."
                            + " Only for a new world: chunks made already keep what was written.")));
            addRow(language, null);
        }

        // Cities in a vanilla world: the land is vanilla's, cities are far apart, each on its own level.
        header(Say.tr("Land"));
        // The four dials below only mean something on vanilla land; greyed out on CityWorld's own.
        List<AbstractWidget> cityDials = new ArrayList<>();
        Consumer<Boolean> setLand = v -> {
            cities = cities.withVanillaTerrain(v);
            for (AbstractWidget dial : cityDials)
                dial.active = v;
            applyLand();
        };
        CycleButton<Boolean> land = cycle("Land", new Boolean[] { false, true }, cities.vanillaTerrain(),
                v -> Say.tr(v ? "Vanilla, cities apart" : "CityWorld"), setLand);
        stick(land, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla, cities apart: a normal vanilla world — its terrain, caves, villages and animals — with a "
                        + "city every so often, like a village, each on its own level. CityWorld: CityWorld's own "
                        + "terrain, a world of cities. Only for the Modern, Apocalypse, Classic, Destroyed and Sparse styles.")));
        // a size and variance too big for the spacing: the size button says what fits (a 7.0 world cuts a too-big roll
        // to that; before, the try was refused, and the owner's world at the smallest spacing had a city in one cell
        // in nine)
        Runnable[] refit = { () -> {
        } };
        CycleButton<Integer> spacing = cycle("City spacing", withValue(SPACING_CHOICES, cities.spacing()), cities.spacing(),
                v -> Say.tr("%s blocks", v), v -> {
                    cities = cities.withSpacing(v);
                    refit[0].run();
                });
        stick(spacing, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: one city at most per this many blocks each way. Fewer where the sea or the "
                        + "mountains refuse a site.")));
        addRow(land, spacing);
        // The terrain a world follows: any installed world preset with a noise overworld — vanilla's own, Amplified,
        // Large Biomes, a terrain mod's (Terrarium Expanded's Earth). The setting was a pack's alone until 7.3, and a
        // player had to write a file to reach it.
        CycleButton<Integer> reach = cycle("Highway reach", withValue(REACH_CHOICES, cities.highways().reach()),
                cities.highways().reach(), v -> (v == 1 ? Say.tr("next city only") : Say.tr("up to %s cells", v)),
                v -> cities = cities.withHighways(cities.highways().withReach(v)));
        stick(reach, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: how many city spacings a highway may run past empty ground to the next city. A "
                        + "lower reach reads less of the land when a place is first visited, which matters on terrain "
                        + "that loads its map from the internet (Terrarium Expanded).")));
        List<Terrain> choices = new ArrayList<>(terrains);
        if (choices.stream().noneMatch(t -> t.id().equals(packPreset)))
            choices.add(0, new Terrain(packPreset, (packPreset.isBlank() ? Say.tr("None") : Component.literal(packPreset)), true, false));
        if (choices.size() > 1) {
            Terrain current = choices.stream().filter(t -> t.id().equals(packPreset)).findFirst().orElse(choices.get(0));
            CycleButton<Terrain> terrain = cycle("Terrain from", choices.toArray(new Terrain[0]), current, Terrain::name, v -> {
                packPreset = v.id();
                applyAddons();
                // a preset CityWorld's own land cannot take biomes from only means something on vanilla land
                if (!v.feedsCityLand() && !cities.vanillaTerrain()) {
                    land.setValue(true);
                    keepTip(land);
                    setLand.accept(true);
                }
                // Terrarium's Earth fetches its map as the land is read: next-door highways only, unless chosen
                int usual = CityWorldSettingsData.Highways.DEFAULT.reach();
                if (v.earth() && cities.highways().reach() == usual) {
                    cities = cities.withHighways(cities.highways().withReach(1));
                    reach.setValue(1);
                    keepTip(reach);
                }
            });
            stick(terrain, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                    "The world type whose terrain and biomes the land follows. On vanilla land the terrain is this "
                            + "one's, with CityWorld's cities on it; on CityWorld's own land its biomes are offered in "
                            + "the wild. A terrain mod's world type appears here when the mod is installed. Choosing "
                            + "one that only works on vanilla land switches Land to it.")));
            addRow(terrain, null);
        }
        CycleButton<Integer> size = cycle("City size", withValue(DISTRICT_CHOICES, cities.districts()), cities.districts(),
                this::citySizeLabel, v -> {
                    cities = cities.withDistricts(v);
                    refit[0].run();
                });
        CycleButton<Integer> vary = cycle("Size varies by", withValue(VARIANCE_CHOICES, cities.districtsVariance()),
                cities.districtsVariance(), v -> (v == 0 ? Say.tr("nothing") : Say.tr("up to %s", v)),
                v -> {
                    cities = cities.withDistrictsVariance(v);
                    refit[0].run();
                });
        refit[0] = () -> {
            size.setValue(size.getValue()); // re-render the label for the new spacing or variance
            keepTip(size);
            stick(size, net.minecraft.client.gui.components.Tooltip.create(citySizeTip()));
        };
        refit[0].run();
        stick(vary, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: a city may be this many districts bigger or smaller than the size.")));
        addRow(size, vary);
        CycleButton<Integer> rise = cycle("Street level range", withValue(RISE_CHOICES, cities.levelRange()), cities.levelRange(),
                v -> (v == 0 ? Say.tr("sea level only") : Say.tr("up to %s above sea", v)),
                v -> cities = cities.withLevelRange(v));
        stick(rise, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: a city stands on the land's own level, up to this far above the sea; higher "
                        + "ground gets no city. Every city keeps to one level.")));
        CycleButton<Boolean> rivers = cycle("Rivers", new Boolean[] { false, true }, cities.rivers(),
                v -> Say.tr(v ? "On" : "Off"), v -> cities = cities.withRivers(v));
        stick(rivers, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "CityWorld land only: streams from the mountains, down falls and through lakes, across the "
                        + "plain and its cities to the sea, widening as they go. Roads bridge them. Vanilla land "
                        + "keeps vanilla's own rivers.")));
        addRow(rise, rivers);
        byLabel.put("Rivers", rivers); // greyed on vanilla land by applyLand, like the other options it ignores
        CycleButton<Boolean> oceans = cycle("Oceans", new Boolean[] { false, true }, cities.oceans().enabled(),
                v -> Say.tr(v ? "On" : "Off"),
                v -> cities = cities.withOceans(cities.oceans().withEnabled(v)));
        stick(oceans, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "CityWorld land only: now and then the land runs down to a wide, deep ocean, with vanilla's ocean "
                        + "biomes, monuments, ruins and shipwrecks, and any mod's sea biomes. Vanilla land has its "
                        + "own oceans.")));
        int share = (int) Math.round(cities.oceans().rarity() * 100);
        CycleButton<Integer> oceanShare = cycle("Ocean share", withValue(OCEAN_SHARE_CHOICES, share), share,
                v -> oceanShareLabel(v),
                v -> cities = cities.withOceans(new me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData.Oceans(
                        cities.oceans().enabled(), cities.oceans().size(), v / 100.0, cities.oceans().depth(),
                        cities.oceans().shelf(), cities.oceans().rigs(), cities.oceans().seas())));
        stick(oceanShare, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "CityWorld land only: how much of the land is deep ocean, roughly (it varies by seed).")));
        addRow(oceans, oceanShare);
        byLabel.put("Oceans", oceans);
        byLabel.put("Ocean share", oceanShare);
        CycleButton<Boolean> highwaysButton = cycle("Highways", new Boolean[] { false, true }, cities.highways().enabled(),
                v -> Say.tr(v ? "On" : "Off"),
                v -> cities = cities.withHighways(cities.highways().withEnabled(v)));
        stick(highwaysButton, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: a road from each city to the nearest city east and south (up to three cells past "
                        + "empty ones), leaving along the city's "
                        + "own streets, winding round the hills, cut through them, bridged over rivers and tunnelled "
                        + "under the ridges.")));
        addRow(highwaysButton, reach);
        // cities.railways and roads.kinds.railways (one switch for both lands: the owner, 2026-12-20, turned one on,
        // chose "Cities apart" and found no railway), with cities.railways.track, in one row (the owner, 2026-12-21:
        // "a metro/subway option - and a mainline option. that shows automatic, off, vanilla track - and then any
        // installed track mods")
        // (owner, 2026-12-23: "metro on/off and mainline on/off are features - but track type - stations/stops on/off
        // and parked train chances - are "mods" features": the switch here, its track, trains, stops and parked trains
        // under Mod support)
        CycleButton<Boolean> railwaysButton = onOff("Mainline railways",
                railwaysOn(), v -> setRailways(v));
        stick(railwaysButton, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Railways between the cities. On vanilla land (Cities apart, with highways): a line beside each highway, "
                        + "from a station outside one city to a station outside the other, on cuttings, banks, viaducts "
                        + "and through bores. On CityWorld's own land (with road styles): lines from a station in one "
                        + "town to a station in the next, on a viaduct through the busier towns. Either way they cross "
                        + "the roads on bridges or level crossings. The track they are laid in is under Mod support.")));
        // a preset with one of the two railway switches on: both, as the row shows
        setRailways(railwaysOn());
        addRow(railwaysButton, null);
        // cities.maxWater: how much of a city's disc may be sea, which the city then fills in (a player with a
        // terrain pack, and the owner's west-coast city on Terrarium's Earth: "a bite of ocean into flat ground")
        int sea = (int) Math.round(cities.maxWater() * 100);
        CycleButton<Integer> coast = cycle("Sea under a city", withValue(SEA_CHOICES, sea), sea,
                v -> (v == 0 ? Say.tr("none") : Say.tr("up to %s%%", v)),
                v -> cities = cities.withMaxWater(v / 100.0));
        stick(coast, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land only: how much of a city's ground may be sea. A city fills that part in to its "
                        + "own level, so a coastal city takes a bite out of the ocean; \"none\" keeps cities off "
                        + "the water (an inlet narrower than the points it is judged by can still be filled).")));
        // a city from a settlement map (real-world towns: the Terrarium add-on) is as big as the map has it, up to
        // this (7.7: cities.settledLargest)
        CycleButton<Integer> settled = cycle("Biggest real city", withValue(SETTLED_CHOICES, cities.settledLargest()),
                cities.settledLargest(), v -> Say.tr("%s x %s districts", v, v),
                v -> cities = cities.withSettledLargest(v));
        stick(settled, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "Vanilla land with real-world towns (CityWorld: Terrarium Compatibility), in a world made with 7.7 or "
                        + "later: the most districts (160 blocks each) across a city is built. A city is as big as "
                        + "the map has it up to this, and reaches past its spacing into the land beside it. London at "
                        + "Terrarium's zoom 12 is about 16 across.")));
        addRow(coast, settled);
        addAddonRows();
        // (not the Mainline railways row: it is both lands' railways)
        cityDials.addAll(List.of(spacing, size, vary, rise, highwaysButton, reach, coast, settled));
        for (AbstractWidget dial : cityDials)
            dial.active = cities.vanillaTerrain();

        header(Say.tr("Realms"));
        CycleButton<Boolean> nether = cycle("Nether", new Boolean[] { false, true }, ruinedNether,
                v -> Say.tr(v ? "Ruined city (1:1)" : "Vanilla"), v -> ruinedNether = v);
        if (CityWorldPackConfig.lockedRuinedNether().isPresent()) {
            nether.active = false;
            stick(nether, net.minecraft.client.gui.components.Tooltip
                    .create(Component.translatable("cityworld.lock.world_type")));
        } else {
            stick(nether, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                    "Ruined city: the overworld's city in ruins, Nether biomes, fortresses and bastions, portals at 1:1")));
        }
        addRow(nether, null);

        CycleButton<Boolean> end = cycle("End", new Boolean[] { false, true }, cityWorldEnd,
                v -> Say.tr(v ? "Cities on the islands" : "Vanilla"), v -> cityWorldEnd = v);
        if (CityWorldPackConfig.lockedCityWorldEnd().isPresent()) {
            end.active = false;
            stick(end, net.minecraft.client.gui.components.Tooltip
                    .create(Component.translatable("cityworld.lock.world_type")));
        } else {
            stick(end, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                    "Cities on the islands: vanilla's End throughout — dragon fight, outer islands, chorus, end cities — with CityWorld cities on the flat of the outer islands")));
        }
        addRow(end, null);

        // One button, not a section: an install with a few structure mods has a hundred sets.
        if (!structureEntries.isEmpty()) {
            header(Say.tr("Structures"));
            Button pick = Button.builder(
                    Say.tr("Vanilla & mod structures: %s of %s",
                            me.daddychurchill.CityWorld.worldgen.StructureChoices.count(structureEntriesNow(), structures),
                            structureEntries.size()),
                    b -> this.minecraft.setScreen(new CityWorldStructuresScreen(this, structureEntriesNow(), structures,
                            this::reopened)))
                    .size(WIDTH * 2 + 10, HEIGHT).build();
            stick(pick, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                    "Which vanilla and mod structures this world places: villages, mansions, a mod's dungeons. "
                            + "CityWorld keeps its cities clear of them.")));
            addRow(pick, null);
            // every placed set kept to the wild: a pond structure cut a city in two (a player, 2026-10-29)
            // (on for a world made now in a style on ordinary ground: shown as the generator will resolve it)
            addRow(onOff("Structures: only in the wild",
                    structures.wildOnly(CityWorldSettingsData.Structures.wideStyle(style)),
                    v -> structures = structures.withWildernessOnly(v)), null);
        }

        // The sections below, in the order a world is thought about (regrouped 2026-11-28, owner: "the customise
        // screen is getting a bit muddled. shops in terrain for example. train stuff in treasures"): the natural
        // world, its terrain, what is built on it, the state it is in, who lives there, what is hidden, and last
        // everything that only does something with another mod installed. Labels are unchanged: the style locks
        // and the vanilla-land greying go by label.
        header(Say.tr("World"));
        pair(row, cycle("Climate warmth", WARMTH_CHOICES, nearestWarmth(climateWarmth),
                CityWorldCustomizeScreen::warmthLabel, v -> climateWarmth = v));
        pair(row, cycle("Biome scale", BIOME_SCALE_CHOICES, nearestScale(biomeScale),
                CityWorldCustomizeScreen::scaleLabel, v -> biomeScale = v));
        pair(row, cycle("Tree style", TreeStyle.values(), treeStyle, e -> Say.tr(nice(e.name())),
                v -> treeStyle = v));
        pair(row, chance("Tree density", spawnTrees, v -> spawnTrees = v));
        pair(row, cycle("Wild plants", CityWorldSettingsData.WildDecoration.values(), wildDecoration,
                e -> Say.tr(nice(e.name())), v -> wildDecoration = v));
        pair(row, onOff("Announce landmarks", broadcastSpecialPlaces, v -> broadcastSpecialPlaces = v));
        flush(row);

        header(Say.tr("Terrain"));
        pair(row, onOff("Seas", includeSeas, v -> includeSeas = v));
        pair(row, onOff("Mountains", includeMountains, v -> includeMountains = v));
        pair(row, onOff("Lava fields", includeLavaFields, v -> includeLavaFields = v));
        pair(row, onOff("Ores", includeOres, v -> includeOres = v));
        pair(row, onOff("Caves", includeCaves, v -> includeCaves = v));
        pair(row, onOff("Winding caves", windingCaves, v -> windingCaves = v));
        pair(row, onOff("Large caverns", largeCaverns, v -> largeCaverns = v));
        pair(row, onOff("Bones / fossils", includeBones, v -> includeBones = v));
        pair(row, onOff("Aboveground fluids", includeAbovegroundFluids, v -> includeAbovegroundFluids = v));
        pair(row, onOff("Underground fluids", includeUndergroundFluids, v -> includeUndergroundFluids = v));
        pair(row, cycle("Under-floating fill", SubSurfaceStyle.values(), subSurfaceStyle,
                e -> Say.tr(nice(e.name())), v -> subSurfaceStyle = v));
        flush(row);

        header(Say.tr("Features"));
        // the streets
        pair(row, onOff("Roads", includeRoads, v -> includeRoads = v));
        pair(row, onOff("Roundabouts", includeRoundabouts, v -> includeRoundabouts = v));
        pair(row, onOff("Named roads", includeNamedRoads, v -> includeNamedRoads = v));
        pair(row, cycle("Drive on", new Boolean[] { false, true }, roads.driveOnLeft(),
                v -> Say.tr(v ? "the left (UK)" : "the right (US)"), v -> roads = roads.withDriveOnLeft(v)));
        // the buildings
        pair(row, onOff("Buildings", includeBuildings, v -> includeBuildings = v));
        pair(row, onOff("Building interiors", includeBuildingInteriors, v -> includeBuildingInteriors = v));
        // 8.2: the names in big letters (cities.lots.signs.enabled; owner, 2026-12-28: "a toggle - some people will
        // hate them"). Part of the cities settings, so a change of style keeps it as it was set
        pair(row, tip(onOff("Names on buildings", cities.lots().signs().enabled(),
                v -> cities = cities.withLots(cities.lots().withSigns(cities.lots().signs().withEnabled(v)))),
                "A building's name in big letters on its wall over the street, so a street says what its buildings are. "
                        + "Off: no names on the walls; shops keep their small hanging signs. For a new world."));
        pair(row, cycle("Max building floors", FLOOR_CHOICES, nearestFloors(maxBuildingFloors),
                v -> Component.literal(String.valueOf(v)), v -> maxBuildingFloors = v));
        // one choice for the switch and for which schematics (7.4): off; CityWorld's and yours; yours only; yours
        // and nothing else in the city
        String[] schematicChoices = { "off", "all", "own", "only" };
        String schematicChoice = !includeSchematics ? "off"
                : java.util.Arrays.asList(schematicChoices).contains(schematics) ? schematics : "all";
        CycleButton<String> schematicButton = cycle("Schematics", schematicChoices, schematicChoice,
                v -> Say.tr(switch (v) {
                    case "off" -> "Off";
                    case "own" -> "Mine only";
                    case "only" -> "Mine, nothing else";
                    default -> "All";
                }), v -> {
                    includeSchematics = !v.equals("off");
                    if (includeSchematics)
                        schematics = v;
                });
        stick(schematicButton, net.minecraft.client.gui.components.Tooltip.create(Say.tr(
                "All: CityWorld's bundled buildings and yours (config/cityworld/schematics). Mine only: yours, among "
                        + "CityWorld's own buildings. Mine, nothing else: a city of roads and your schematics alone.")));
        pair(row, schematicButton);
        pair(row, onOff("Shops", includeShops, v -> includeShops = v));
        pair(row, onOff("Malls", includeMalls, v -> includeMalls = v));
        pair(row, onOff("Municipalities", includeMunicipalities, v -> includeMunicipalities = v));
        pair(row, onOff("Industrial sectors", includeIndustrialSectors, v -> includeIndustrialSectors = v));
        pair(row, onOff("Car parks", roads.carParks().enabled(), v -> roads = roads.withCarParks(v)));
        pair(row, onOff("Airborne structures", includeAirborneStructures, v -> includeAirborneStructures = v));
        // out of town
        pair(row, onOff("Houses", includeHouses, v -> includeHouses = v));
        pair(row, onOff("Farms", includeFarms, v -> includeFarms = v));
        pair(row, chance("Ruralness", ruralnessLevel, v -> ruralnessLevel = v));
        // under the street
        pair(row, onOff("Basements", includeBasements, v -> includeBasements = v));
        pair(row, onOff("Sewers", includeSewers, v -> includeSewers = v));
        pair(row, onOff("Cisterns", includeCisterns, v -> includeCisterns = v));
        pair(row, tip(onOff("Metro", includeSubways, v -> includeSubways = v),
                "Subway lines under the cities: stations under the busier districts, tunnels between them, and an"
                        + " interchange where two lines cross. The track they are laid in is under Mod support."));
        pair(row, onOff("Mines", includeMines, v -> includeMines = v));
        pair(row, onOff("Bunkers", includeBunkers, v -> includeBunkers = v));
        flush(row);

        header(Say.tr("Decay and light"));
        pair(row, onOff("Working lights", includeWorkingLights, v -> includeWorkingLights = v));
        pair(row, onOff("Fires", includeFires, v -> includeFires = v));
        pair(row, onOff("Decayed roads", includeDecayedRoads, v -> {
            includeDecayedRoads = v;
            applyDecay();
        }));
        pair(row, onOff("Decayed buildings", includeDecayedBuildings, v -> {
            includeDecayedBuildings = v;
            applyDecay();
        }));
        pair(row, decayAmount());
        pair(row, onOff("Decayed nature", includeDecayedNature, v -> includeDecayedNature = v));
        pair(row, onOff("Overgrowth", includeOvergrowth, v -> includeOvergrowth = v));
        pair(row, onOff("Cap vines", capVines, v -> capVines = v));
        // 7.6: how much of overgrowth's moss carpet is laid (overgrowth.moss): the value a preset holds is kept as
        // a choice of its own when it is none of these
        pair(row, tip(cycle("Moss", withShare(MOSS_CHOICES, overgrowthMoss), overgrowthMoss,
                v -> (v >= 1.0 ? Say.tr("All") : v <= 0.0 ? Say.tr("None") : Component.literal(Math.round(v * 100) + "%")),
                v -> overgrowthMoss = v),
                "How much of the moss carpet that overgrowth lays on roads, roofs and ground is laid. The vines,"
                        + " plants and mossy stone are not changed."));
        // 7.7: zones. "Default" is the setting left alone: no zones, unless an installed pack's zones ask for a
        // share. A mix a preset holds that is none of these is kept as "Custom".
        pair(row, tip(cycle("Zones", zoneMixes(zones), zoneMixOf(zones), Say::tr, v -> {
            zones = v.equals("Custom") ? zones
                    : new CityWorldSettingsData.Zones(ZONE_MIXES.get(v), zones.size(), zones.by());
            applyDecay();
        }),
                "Deals the world into areas: standing (as built), abandoned (as built, overgrown, nobody home) and"
                        + " ruined (decayed, overgrown, with all that an Apocalypse brings). Default: none, unless a"
                        + " datapack's own zones (themed cities, say) ask to be dealt. Off: none at all. Areas are"
                        + " whole districts, so no building is half in one."));
        pair(row, tip(cycle("Zone size", withValue(ZONE_SIZES, zones.size()), zones.size(),
                v -> Say.tr("about %s blocks", v * 160),
                v -> zones = new CityWorldSettingsData.Zones(zones.mix(), v, zones.by())),
                "How far across an area of Zones is, where zones go by area."));
        pair(row, tip(cycle("Zones follow", withName(ZONES_BY, zones.by()), zones.by(),
                v -> Say.tr(v.equals("auto") ? "Auto" : v.equals("area") ? "Areas" : v.equals("city") ? "Cities" : v),
                v -> zones = new CityWorldSettingsData.Zones(zones.mix(), zones.size(), v)),
                "Cities: on vanilla land each city is one zone, whole, and the wild between them is none. Areas:"
                        + " patches of districts, whatever stands on them. Auto: cities on vanilla land, areas on"
                        + " CityWorld's own."));
        // 7.7: what only an Apocalypse had, as switches. "By style": an Apocalypse has it and no other style does,
        // but for a world with ruined Zones (the vaults) and inside its ruined areas (the spawners).
        pair(row, tip(cycle("Vaults", BY_STYLE, vaults, CityWorldCustomizeScreen::byStyle, v -> vaults = v),
                "The great vaults under the wild hills, with their labs, armouries and quarters. By style: in an"
                        + " Apocalypse, and in a world with ruined Zones. Needs Bunkers on."));
        pair(row, tip(cycle("Cellar spawners", BY_STYLE, hiddenSpawners, CityWorldCustomizeScreen::byStyle,
                v -> hiddenSpawners = v),
                "Zombie spawners hidden in buildings' cellars, some sealed under the floor. By style: in an"
                        + " Apocalypse, and in the ruined areas of Zones."));
        flush(row);

        header(Say.tr("Spawns"));
        pair(row, chance("Beings", spawnBeings, v -> spawnBeings = v));
        pair(row, chance("Baddies", spawnBaddies, v -> spawnBaddies = v));
        // Busy and Crowded (and indoors, Many) are shown in a warning colour with a warning under the tip: a world
        // made on Busy streets held 1,100 villagers, and the server could not keep up (the owner's, 2026-12-03)
        pair(row, crowd("People on streets", streetCrowd, v -> streetCrowd = v, Crowd.BUSY,
                "How many are tried for on each city street; Beings is then each one's chance of turning up. "
                        + "Few is one try on a chunk in four, Crowded four on every chunk"));
        pair(row, crowd("People indoors", floorCrowd, v -> floorCrowd = v, Crowd.MANY,
                "How many are tried for on each floor of offices, flats, shops and works; Beings is then each one's "
                        + "chance. Few is one try for every 64 floors of a building's chunks, Crowded one on every "
                        + "floor of every chunk"));
        pair(row, onOff("Name villagers", nameVillagers, v -> nameVillagers = v));
        pair(row, onOff("Show villager names", showVillagersNames, v -> showVillagersNames = v));
        pair(row, chance("Animals", spawnAnimals, v -> spawnAnimals = v));
        pair(row, chance("Wanderers", spawnVagrants, v -> spawnVagrants = v)); // key stays spawnVagrants
        pair(row, tip(onOff("Wild animals", wildAnimals, v -> wildAnimals = v),
                "Herds by biome in the wild, the way a vanilla world gets them when its land is made"));
        pair(row, tip(onOff("Animals in cities", cityAnimals, v -> cityAnimals = v),
                "The same herds in a city's open ground: streets, parks and squares, never a roof. Let the animals take the ruins back"));
        flush(row);

        // each place's switch beside its odds; the spawners after
        header(Say.tr("Treasures"));
        pair(row, onOff("Chests in buildings", treasuresInBuildings, v -> treasuresInBuildings = v));
        pair(row, chance("Chest odds: buildings", oddsOfTreasureInBuildings, v -> oddsOfTreasureInBuildings = v));
        pair(row, onOff("Chests in mines", treasuresInMines, v -> treasuresInMines = v));
        pair(row, chance("Chest odds: mines", oddsOfTreasureInMines, v -> oddsOfTreasureInMines = v));
        pair(row, onOff("Chests in bunkers", treasuresInBunkers, v -> treasuresInBunkers = v));
        pair(row, chance("Chest odds: bunkers", oddsOfTreasureInBunkers, v -> oddsOfTreasureInBunkers = v));
        pair(row, onOff("Chests in sewers", treasuresInSewers, v -> treasuresInSewers = v));
        pair(row, chance("Chest odds: sewers", oddsOfTreasureInSewers, v -> oddsOfTreasureInSewers = v));
        pair(row, chance("Mine alcove odds", oddsOfAlcoveInMines, v -> oddsOfAlcoveInMines = v));
        pair(row, chance("Finds in drawers", oddsOfFinds, v -> oddsOfFinds = v));
        pair(row, tip(chance("Clutter", clutter, v -> clutter = v),
                "How much of a floor the second furnishing pass dresses: the rooms, seats, lamps and plants on bare floor"));
        pair(row, tip(chance("Pets", pets, v -> pets = v),
                "The chance a home has a pet, where a mod adds them (a cat, a fish tank)"));
        pair(row, tip(onOff("Room files", roomFiles, v -> roomFiles = v),
                "Rooms laid out by datapack files (cityworld:room), beside CityWorld's own"));
        pair(row, onOff("Spawners in mines", spawnersInMines, v -> spawnersInMines = v));
        pair(row, onOff("Spawners in bunkers", spawnersInBunkers, v -> spawnersInBunkers = v));
        pair(row, onOff("Spawners in sewers", spawnersInSewers, v -> spawnersInSewers = v));
        pair(row, onOff("Spawners in subways", spawnersInSubways, v -> spawnersInSubways = v));
        flush(row);

        // Everything here does nothing unless its mod is installed (the pools it draws from are empty), so it costs
        // nothing left on. Each tooltip names the mod.
        header(Say.tr("Mod support"));
        // biome mods: only shown when a TerraBlender biome mod is actually installed — otherwise it is a
        // switch that visibly does nothing, which reads as a bug rather than as "you have no such mod".
        if (me.daddychurchill.CityWorld.worldgen.TerraBlenderBridge.present()) {
            pair(row, onOff("Modded biomes", useModdedBiomes, v -> useModdedBiomes = v));
            pair(row, cycle("Modded biome share", MODDED_SHARE_CHOICES, nearestShare(moddedBiomeShare),
                    CityWorldCustomizeScreen::shareLabel, v -> moddedBiomeShare = v));
        }
        // Cobblemon's buildings, when it supplies #cityworld:fittings/healing_machine
        pair(row, tip(chance("Pokémon Centers", oddsOfPokecenter, v -> oddsOfPokecenter = v),
                "With Cobblemon: how often a city building is a Pokémon Center"));
        pair(row, tip(chance("Pokémon gyms", oddsOfGym, v -> oddsOfGym = v),
                "With Cobblemon: how often a civic building is a gym with a leader to battle"));
        pair(row, tip(cycle("Gym leader level", withValue(GYM_LEVEL_CHOICES, gymLeaderLevel), gymLeaderLevel,
                v -> Say.tr("Lv %s", v), v -> gymLeaderLevel = v), "With Cobblemon: the level of a gym leader's team"));
        // cash machines, when a mod supplies #cityworld:fittings/atm (Modernlife)
        pair(row, tip(chance("ATMs: civic", oddsOfAtmInCivic, v -> oddsOfAtmInCivic = v),
                "With a mod that has a cash machine (Modernlife): one in a civic building"));
        pair(row, tip(chance("ATMs: shops", oddsOfAtmInShops, v -> oddsOfAtmInShops = v),
                "With a mod that has a cash machine (Modernlife): one in a street shop"));
        pair(row, tip(chance("ATMs: malls", oddsOfAtmInMalls, v -> oddsOfAtmInMalls = v),
                "With a mod that has a cash machine (Modernlife): one in a mall"));
        // 1.20.1 only: the square kept clear at spawn for Modernlife's bank (Support/ModernlifeBank)
        pair(row, tip(cycle("Bank plaza (Modernlife)", PLAZA_CHOICES, bankPlazaRadius,
                v -> v == 0 ? Say.tr("Off") : Say.tr("%s chunks", v), v -> bankPlazaRadius = v),
                "With Modernlife: the paved square kept open at a new world's spawn for its bank"));
        // train mods, each rail system its own: the track a train mod lays (Create, Minecraft Transit Railway) and the
        // trains it comes with; Improvement Minecarts' stops and Choo Choo's parked trains on vanilla rails
        if (!mainlineMods().isEmpty()) {
            String[] mainline = trackChoices(cities.railways().track(), mainlineMods());
            pair(row, tip(cycle("Mainline track", mainline, mainline[0], this::trackLabel,
                    v -> cities = cities.withRailways(cities.railways().withTrack(v))),
                    "What the mainline railways are laid in. Automatic: the track of a train mod that is installed"
                            + " (Create's first, then Minecraft Transit Railway's), so its trains can run from city to"
                            + " city; Vanilla track: rails with powered rails. A line keeps the track it was begun in."));
            String[] services = services(cities.railways().trains().service());
            pair(row, tip(cycle("Mainline trains", services, services[0], this::serviceLabel, v -> {
                var t = cities.railways().trains();
                cities = cities.withRailways(cities.railways().withTrains(new CityWorldSettingsData.Railways.Trains(v,
                        t.siding())));
            }), "Where the mainline is laid in a train mod's track, the trains each line comes with. Both: one to drive"
                    + " and, on a main line's second track, one that runs to a timetable (Create's built when a player"
                    + " first comes near a station); To drive; On a timetable; None: the track and stations only. A"
                    + " line keeps the trains it was given."));
        }
        if (!metroMods().isEmpty()) {
            String[] metro = trackChoices(subwayTrack, metroMods());
            pair(row, tip(cycle("Metro track", metro, metro[0], this::trackLabel, v -> subwayTrack = v),
                    "What the metro is laid in. Automatic: the track of a train mod that is installed (Minecraft"
                            + " Transit Railway's first, for its tube trains, then Create's), in a world made with road"
                            + " styles; Vanilla track: rails with powered rails. The whole network keeps the track it"
                            + " was begun in."));
            String[] services = services(subwayTrains.service());
            pair(row, tip(cycle("Metro trains", services, services[0], this::serviceLabel, v -> subwayTrains =
                    new CityWorldSettingsData.Subways.Trains(v, subwayTrains.mtrCars(), subwayTrains.carriages(),
                            subwayTrains.siding())),
                    "Where the metro is laid in a train mod's track, the trains each line comes with: Both (one to"
                            + " drive, one that runs to a timetable), To drive, On a timetable, or None. A line keeps"
                            + " the trains it was given."));
            String[] loops = { CityWorldSettingsData.Subways.LOOPS_WIDE, CityWorldSettingsData.Subways.LOOPS_TIGHT,
                    CityWorldSettingsData.Subways.LOOPS_NONE };
            pair(row, tip(cycle("Metro loops", loops, subwayLoops, v -> Say.tr(
                    v.equals(CityWorldSettingsData.Subways.LOOPS_WIDE) ? "Wide"
                            : v.equals(CityWorldSettingsData.Subways.LOOPS_TIGHT) ? "Tight" : "None"),
                    v -> subwayLoops = v),
                    "Where the metro is laid in a train mod's track: how an interchange's two levels are joined. Wide:"
                            + " a loop of two wide curves round the station, where there is room for it (else the halls"
                            + " end in buffers). Tight: the old loop of quarter turns, a chunk across (too tight for"
                            + " most trains). None: the halls always end in buffers. With vanilla track the metro keeps"
                            + " its tight loop, whatever this says."));
        }
        pair(row, tip(onOff("Mainline stops", cities.railways().stops(), v -> cities = cities.withRailways(
                cities.railways().withStops(v))),
                "With Improvement Minecarts, on vanilla track: every platform of the mainline railways gets its stop"
                        + " block and a sign naming the station"));
        pair(row, tip(onOff("Metro stops", subwayStops, v -> subwayStops = v),
                "With Improvement Minecarts, on vanilla track: every platform of the metro gets its stop block and a"
                        + " sign naming the station"));
        pair(row, tip(chance("Mainline parked trains", Chance.nearest(cities.railways().oddsOfTrain()),
                v -> { // where a line ends, and along it
                    cities = cities.withRailways(cities.railways().withOddsOfTrain(v.value));
                    roads = roads.withKinds(roads.kinds().withRailways(roads.kinds().railways().withThroughTrains(v.value)));
                }),
                "With a train mod that has trains to stand on rails (Choo Choo), on vanilla track: a mainline station's odds of a"
                        + " train waiting at its platforms"));
        pair(row, tip(chance("Metro parked trains", oddsOfTrain, v -> oddsOfTrain = v),
                "With a train mod that has trains to stand on rails (Choo Choo), on vanilla track: a metro station's"
                        + " odds of a train waiting at a platform"));
        pair(row, tip(onOff("Smooth bends", smoothBends, v -> smoothBends = v),
                "With Slash Rails: every subway bend is smoothed the first time it loads, as its Track Smoother would"));
        pair(row, tip(onOff("Electric line", electricSubways, v -> electricSubways = v),
                "With Railcraft Reborn: the subway laid in electric track, and a battery in each station charged from the city"));
        // vehicles and bridges
        pair(row, tip(onOff("Parked vehicles", roads.vehicles().enabled(), v -> roads = roads.withVehicles(v)),
                "With Immersive Vehicles or Ultimate Car Mod: real cars in car parks and at the kerb"));
        pair(row, tip(onOff("Skybridges", roads.skybridges(), v -> roads = roads.withSkybridges(v)),
                "With a bridge mod (Macaw's Bridges): walkways between neighbouring towers"));
        pair(row, tip(onOff("Wild rope bridges", roads.wildBridges(), v -> roads = roads.withWildBridges(v)),
                "With a bridge mod (Macaw's Bridges): a rope bridge across the odd valley in the wild"));
        // 8.0: road kinds (worldgen/RoadKinds). Unset is by the world's age, which for a world made here is on
        pair(row, tip(cycle("Road styles", BY_STYLE, roads.kinds().enabled(),
                v -> Say.tr(v.isEmpty() ? "By district" : v.get() ? "By district (always)" : "One road"),
                v -> roads = roads.withKinds(roads.kinds().withEnabled(v))),
                "By district: dirt tracks through farmland and the wild, concrete in industry, quiet lanes among the"
                        + " houses, with main roads every few streets. A datapack can add road kinds of its own."
                        + " One road: every street the same, as before 8.0."));
        pair(row, tip(cycle("Missing streets", MISSING_STREET_CHOICES, nearestMissing(roads.kinds().missingStreets()),
                v -> Say.tr(v <= 0.0 ? "None" : v < 1.0 ? "Fewer" : v > 1.0 ? "More" : "Default"),
                v -> roads = roads.withKinds(roads.kinds().withMissingStreets(v))),
                "How often a quiet district (houses, low and mid rise, shops) leaves one of its inner streets out,"
                        + " for bigger blocks. Main roads always run through."));
        pair(row, tip(onOff("Narrow roads", roads.kinds().narrowRoads(),
                v -> roads = roads.withKinds(roads.kinds().withNarrowRoads(v))),
                "With road styles by district: lanes, tracks and country roads narrower than the town's streets,"
                        + " with a grass verge each side. Off: every road is the full width."));
        // 8.0: one main road in every so many is a highway (a dual carriageway where a road kind makes it one)
        pair(row, tip(cycle("Dual carriageways", withValue(HIGHWAY_CHOICES, roads.kinds().highwayEvery()),
                roads.kinds().highwayEvery(),
                v -> v > 3 ? Say.tr("Every %sth main road", v) : Say.tr(v <= 0 ? "None" : v == 1 ? "Every main road"
                        : v == 2 ? "Every 2nd main road" : "Every 3rd main road"),
                v -> roads = roads.withKinds(roads.kinds().withHighwayEvery(v))),
                "With road styles by district: some main roads are highways, a dual carriageway with a median where"
                        + " they cross farmland and the wild, a main road in town. Needs Narrow roads on."));
        // 8.0: highways across the wild between towns on CityWorld's own land (worldgen/CountryHighways)
        pair(row, tip(onOff("Highways between towns", roads.kinds().highways().enabled(),
                v -> roads = roads.withKinds(roads.kinds().withHighways(roads.kinds().highways().withEnabled(v)))),
                "On CityWorld's own land, with road styles by district: where a highway's line leaves one town and"
                        + " meets another across hills, farmland or water that the streets do not cross, the highway"
                        + " goes on between them, through the hills in tunnels and over the water on a bridge."));
        // (8.0: the railways across CityWorld's own land are the Land page's Mainline railways row)
        flush(row);
        if (!showAll)
            layOutShort();
        applyLand();
    }

    /**
     * 1.20.1 has neither the layout helper nor the addOptions/addFooter hooks 1.21 added, so the
     * screen builds itself: a scrolling list of option rows, and the two buttons under it.
     */
    @Override
    protected void init() {
        this.rows = new Rows(this.minecraft, this.width, this.height, 32, this.height - 44, HEIGHT + 5);
        buildOptions();
        addWidget(this.rows);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> {
            this.onDone.accept(buildResult());
            this.onClose();
        }).bounds(this.width / 2 - 212, this.height - 32, 100, HEIGHT).build());
        addRenderableWidget(Button.builder(Say.tr(showAll ? "Fewer options" : "More options..."), b -> {
            showAll = !showAll;
            this.minecraft.setScreen(reopened(structures));
        }).bounds(this.width / 2 - 104, this.height - 32, 100, HEIGHT).build());
        addRenderableWidget(Button.builder(Say.tr("Presets"), b -> this.minecraft.setScreen(
                new CityWorldPresetsScreen(this.lastScreen, buildResult(), this::fromPreset)))
                .bounds(this.width / 2 + 4, this.height - 32, 100, HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose())
                .bounds(this.width / 2 + 112, this.height - 32, 100, HEIGHT).build());
    }

    /**
     * This screen around a saved preset (or, from the Presets page's Back, around what it held) — a fresh screen
     * for the reason {@link #onStyleChanged} gives. A modpack's style lock keeps its style; its realm locks win
     * in the constructor.
     */
    private Screen fromPreset(Result preset) {
        return new CityWorldCustomizeScreen(this.lastScreen, styleLocked ? style : preset.style(), preset.settings(),
                preset.ruinedNether(), preset.cityWorldEnd(), this.styleLocked, this.structureEntries, this.styleBases, this.onDone)
                .withTerrains(this.terrains).withLanguages(this.languages, this.gameLanguage);
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        this.rows.render(graphics, mouseX, mouseY, partial);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partial);
    }

    private Rows rows;

    /**
     * A scrolling list of rows, each holding one or two widgets.
     *
     * <p>1.21's {@code OptionsList.addSmall} takes raw widgets; 1.20.1's takes an {@code OptionInstance}
     * and cannot carry ours, so the list is built on the same base class vanilla uses. Laying the
     * widgets out by hand instead would have cost the scrolling, and this screen has thirty options.
     */
    static final class Rows
            extends net.minecraft.client.gui.components.ContainerObjectSelectionList<Rows.Row> {

        Rows(net.minecraft.client.Minecraft minecraft, int width, int height, int top, int bottom, int itemHeight) {
            super(minecraft, width, height, top, bottom, itemHeight);
        }

        void add(AbstractWidget first, AbstractWidget second) {
            addEntry(new Row(first, second));
        }

        @Override
        public int getRowWidth() {
            return WIDTH * 2 + 10;
        }

        /**
         * Vanilla's 1.20.1 default is {@code width / 2 + 124}, and that constant is not arbitrary: it is
         * the stock 220-wide row (110 to its edge) plus a 14px gap. Our rows are {@link #getRowWidth()}
         * = 310 wide, so the default lands <b>31px inside</b> them and the bar is drawn straight through
         * the right-hand column, leaving the row ends stranded beyond it (owner, 2026-09-21).
         *
         * <p>1.20.1 only. The 1.21+/26.x lines take the position from the list's own right edge, so the
         * same screen is correct there and none of those branches carries this override — nor the whole
         * {@link Rows} class, which exists because 1.20.1's {@code OptionsList} cannot hold our widgets.
         * Deriving it from the row width reproduces vanilla's spacing at any width (220/2 + 14 = 124).
         */
        @Override
        protected int getScrollbarPosition() {
            return this.width / 2 + this.getRowWidth() / 2 + 14;
        }

        private static final class Row extends
                net.minecraft.client.gui.components.ContainerObjectSelectionList.Entry<Row> {

            private final java.util.List<AbstractWidget> widgets;

            Row(AbstractWidget first, AbstractWidget second) {
                this.widgets = second == null ? java.util.List.of(first) : java.util.List.of(first, second);
            }

            @Override
            public void render(net.minecraft.client.gui.GuiGraphics graphics, int index, int top, int left,
                    int width, int height, int mouseX, int mouseY, boolean hovering, float partial) {
                int x = left + width / 2 - (WIDTH + 5);
                for (AbstractWidget widget : this.widgets) {
                    widget.setPosition(this.widgets.size() == 1 ? left + width / 2 - widget.getWidth() / 2 : x, top);
                    widget.render(graphics, mouseX, mouseY, partial);
                    x += WIDTH + 10;
                }
            }

            @Override
            public java.util.List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children() {
                return this.widgets;
            }

            @Override
            public java.util.List<? extends net.minecraft.client.gui.narration.NarratableEntry> narratables() {
                return this.widgets;
            }
        }
    }

    private Result buildResult() {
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
                spawnBeings.value, spawnBaddies.value, spawnAnimals.value, spawnVagrants.value, nameVillagers,
                showVillagersNames, wildAnimals, cityAnimals,
                new CityWorldSettingsData.Residents(streetCrowd.streets, floorCrowd.floors, residentPlaces));
        CityWorldSettingsData.Treasures treasures = new CityWorldSettingsData.Treasures(
                treasuresInMines, spawnersInMines, treasuresInBunkers, spawnersInBunkers, treasuresInSewers,
                spawnersInSewers, treasuresInBuildings, oddsOfTreasureInMines.value, oddsOfTreasureInBunkers.value,
                oddsOfTreasureInSewers.value, oddsOfTreasureInBuildings.value, oddsOfAlcoveInMines.value,
                oddsOfFinds.value, new CityWorldSettingsData.Interiors(clutter.value, pets.value, roomFiles, flats, lights,
                        bathrooms, kitchens, plannedOffices, plannedShops, vacant, civic, warehouses, factories, schematicInteriors));
        CityWorldSettingsData.World world = new CityWorldSettingsData.World(
                treeStyle, spawnTrees.value, subSurfaceStyle, ruralnessLevel.value, maxBuildingFloors,
                broadcastSpecialPlaces, announcedLandmarks, useModdedBiomes, wildDecoration, climateWarmth, biomeScale,
                moddedBiomeShare, packPreset, moddedBiomeGrain, look, schematics);
        CityWorldSettingsData.Overgrowth overgrowth = new CityWorldSettingsData.Overgrowth(
                includeOvergrowth, overgrowthIntensity, capVines, overgrowthMoss);
        CityWorldSettingsData.Shops shops = new CityWorldSettingsData.Shops(includeShops, includeMalls, oddsOfAtmInCivic.value,
                oddsOfAtmInShops.value, oddsOfAtmInMalls.value, bankPlazaRadius, oddsOfPokecenter.value, oddsOfGym.value,
                gymLeaderLevel);
        CityWorldSettingsData.Decay decay = new CityWorldSettingsData.Decay(
                buildingDecayIntensity, roadDecayIntensity, oddsOfDecayFire, oddsOfPristineRoad, vaults,
                hiddenSpawners, railDecay, highwayDecay, brokenCables, freestandingDecay);
        CityWorldSettingsData.Subways subways = new CityWorldSettingsData.Subways(includeSubways, spawnersInSubways,
                subwayStops, oddsOfTrain.value, trainCarriages, smoothBends, electricSubways, stationCharge, subwayTrack,
                subwayBendRadius, subwayLoops, subwayTrains);
        CityWorldSettingsData data = new CityWorldSettingsData(
                features, terrain, spawns, treasures, world, radius, naming, mobs, overgrowth, shops, decay,
                caves, subways, structures, cities, roads, copyAddons(), zones);
        return new Result(style, data, ruinedNether, cityWorldEnd);
    }

    private java.util.Map<String, java.util.Map<String, String>> copyAddons() {
        java.util.Map<String, java.util.Map<String, String>> copy = new java.util.LinkedHashMap<>();
        for (var entry : addons.entrySet())
            if (!entry.getValue().isEmpty())
                copy.put(entry.getKey(), java.util.Map.copyOf(entry.getValue()));
        return java.util.Map.copyOf(copy);
    }

    /**
     * The Style picker changed: reset every option to the new style's defaults, recompute which settings that
     * style locks, and rebuild the widgets so the values and the greyed-out (locked) ones both refresh.
     */
    private void onStyleChanged(WorldStyle newStyle) {
        if (newStyle == style || this.minecraft == null)
            return;
        // Reopen the screen fresh for the new style rather than rebuilding in place: OptionsSubScreen keeps
        // its scrolling list in a layout that rebuildWidgets() doesn't clear, so an in-place rebuild stacked
        // a ghost list behind the options and jammed the style cycle on a stale button. A fresh screen loads
        // the new style's settings and recomputes the locks cleanly.
        // Those settings are the style's own world preset entry, whole: a datapack's custom radius or mob lists
        // live there too. Only when no preset is known for the style (the registries could not be read) does it
        // fall back to the compiled defaults, and then the groups this screen has no widgets for (radius,
        // naming, mobs, the announce list, the cave dials) are carried from the current preset instead, because
        // resetting them silently discarded a datapack's custom city radius or mob lists.
        CityWorldSettingsData base = styleBases.get(newStyle);
        CityWorldSettingsData carried;
        if (base != null) {
            // What that world type gives — its preset's settings, as the style makes them — keeping only what is
            // not the style's to say: the structure choices and the land (vanilla or CityWorld's, and its dials).
            carried = me.daddychurchill.CityWorld.CityWorldSettings.styleSettings(newStyle, base)
                    .withStructures(structures).withCities(cities);
        } else {
            CityWorldSettingsData defaults = me.daddychurchill.CityWorld.CityWorldSettings.styleDefaults(newStyle);
            CityWorldSettingsData.World world = defaults.world();
            carried = new CityWorldSettingsData(defaults.features(), defaults.terrain(),
                    defaults.spawns(), defaults.treasures(),
                    new CityWorldSettingsData.World(world.treeStyle(), world.spawnTrees(), world.subSurfaceStyle(),
                            world.ruralnessLevel(), world.maxBuildingFloors(), world.broadcastSpecialPlaces(),
                            announcedLandmarks, useModdedBiomes, wildDecoration, climateWarmth, biomeScale,
                            moddedBiomeShare, packPreset, moddedBiomeGrain, look, schematics),
                    radius, naming, mobs, defaults.overgrowth(), defaults.shops(), defaults.decay(), caves,
                    defaults.subways(), structures, cities, roads);
        }
        carried = carried.withAddons(copyAddons());
        this.minecraft.setScreen(new CityWorldCustomizeScreen(this.lastScreen, newStyle, carried, this.ruinedNether, this.cityWorldEnd, this.styleLocked, this.structureEntries, this.styleBases, this.onDone)
                .withTerrains(this.terrains).withLanguages(this.languages, this.gameLanguage));
    }

    /**
     * This screen again, with everything as it stands and another structure choice — where the Structures page
     * comes back to. A fresh screen rather than this one for the reason {@link #onStyleChanged} gives.
     */
    private Screen reopened(CityWorldSettingsData.Structures chosen) {
        return new CityWorldCustomizeScreen(this.lastScreen, style, buildResult().settings().withStructures(chosen),
                this.ruinedNether, this.cityWorldEnd, this.styleLocked, this.structureEntries, this.styleBases, this.onDone)
                .withTerrains(this.terrains).withLanguages(this.languages, this.gameLanguage);
    }

    // ---- widget helpers ----------------------------------------------------------------------

    private CycleButton<Boolean> onOff(String label, boolean init, Consumer<Boolean> setter) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(init)
                .create(0, 0, WIDTH, HEIGHT, Say.tr(label), (b, v) -> {
                    setter.accept(v);
                    keepTip(b);
                });
        greyIfLocked(button, label);
        return button;
    }

    /** What a crowd setting says under its tip from the rung where villagers begin to cost the game its pace. */
    private static final String CROWD_WARNING = "\n\nWarning: this is a great many villagers, and every one of them "
            + "thinks all the time. With a few hundred in view the game may not keep up (\"Can't keep up!\" in the "
            + "log, the world running slow). Turn it down if it does.";

    /**
     * A crowd picker: its rungs from {@code heavy} up are written in a warning colour, and its tip then ends in
     * the warning.
     */
    private CycleButton<Crowd> crowd(String label, Crowd init, Consumer<Crowd> setter, Crowd heavy, String tip) {
        CycleButton<Crowd> button = CycleButton.<Crowd>builder(c -> c.ordinal() >= heavy.ordinal()
                        ? Say.tr(c.label).withStyle(c == Crowd.CROWDED ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GOLD)
                        : Say.tr(c.label))
                .withValues(Crowd.values()).withInitialValue(init)
                .withTooltip(c -> net.minecraft.client.gui.components.Tooltip.create(
                        c.ordinal() >= heavy.ordinal() ? Say.tr(tip).append(Say.tr(CROWD_WARNING)) : Say.tr(tip)))
                .create(0, 0, WIDTH, HEIGHT, Say.tr(label), (b, v) -> {
                    setter.accept(v);
                    keepTip(b);
                });
        greyIfLocked(button, label);
        return button;
    }

    /**
     * How many residents are tried for: on a street chunk, and on a floor of a building's chunk. The second rung is
     * the setting's default in both columns (a picker that leaves the default out rewrites it on save).
     */
    private enum Crowd {
        NONE("None", 0.0, 0.0),
        FEW("Few", 0.25, 1.0 / 64.0),
        SOME("Some", 0.5, 1.0 / 16.0),
        MANY("Many", 1.0, 1.0 / 4.0),
        BUSY("Busy", 2.0, 1.0 / 2.0),
        CROWDED("Crowded", 4.0, 1.0);

        final String label;
        final double streets, floors;

        Crowd(String label, double streets, double floors) {
            this.label = label;
            this.streets = streets;
            this.floors = floors;
        }

        static Crowd nearest(double v, boolean street) {
            Crowd best = FEW;
            double bestDelta = Double.MAX_VALUE;
            for (Crowd c : values()) {
                double delta = Math.abs((street ? c.streets : c.floors) - v);
                if (delta < bestDelta) {
                    bestDelta = delta;
                    best = c;
                }
            }
            return best;
        }
    }

    private CycleButton<Chance> chance(String label, Chance init, Consumer<Chance> setter) {
        CycleButton<Chance> button = CycleButton.<Chance>builder(c -> Say.tr(c.label)).withInitialValue(init)
                .withValues(Chance.values())
                .create(0, 0, WIDTH, HEIGHT, Say.tr(label), (b, v) -> {
                    setter.accept(v);
                    keepTip(b);
                });
        greyIfLocked(button, label);
        return button;
    }

    /**
     * The tooltip each widget was given. A cycle button sets its tooltip again from its builder at every change of
     * value, and a builder without one answers none: a tooltip given to the button afterwards was gone from the first
     * press until the screen was opened again (owner, 2026-12-16). So every tooltip is given through {@link #stick},
     * and a button gets its own back once its value has changed ({@link #keepTip}).
     */
    private static final java.util.Map<AbstractWidget, net.minecraft.client.gui.components.Tooltip> TIPS = java.util.Collections
            .synchronizedMap(new java.util.WeakHashMap<>());

    private static void stick(AbstractWidget w, net.minecraft.client.gui.components.Tooltip tooltip) {
        w.setTooltip(tooltip);
        if (tooltip == null)
            TIPS.remove(w);
        else
            TIPS.put(w, tooltip);
    }

    /** After a change of value: the tooltip the widget was given, back on it. */
    private static void keepTip(AbstractWidget w) {
        net.minecraft.client.gui.components.Tooltip tooltip = TIPS.get(w);
        if (tooltip != null)
            w.setTooltip(tooltip);
    }

    /** A tooltip on a widget the style does not lock (a locked one keeps its "Locked by" tooltip). */
    private static AbstractWidget tip(AbstractWidget w, String text) {
        if (w.active)
            stick(w, net.minecraft.client.gui.components.Tooltip.create(Say.tr(text)));
        return w;
    }

    /** Disable + tooltip a widget whose setting the current world style locks, so it reads as "you can't
     *  change this here — the style forces it". */
    private void greyIfLocked(AbstractWidget w, String label) {
        if (lockedKeys.contains(label))
            lockedByStyle(w);
    }

    private void lockedByStyle(AbstractWidget w) {
        w.active = false;
        stick(w, net.minecraft.client.gui.components.Tooltip
                .create(Say.tr("Locked by the %s style", styleLabel(style))));
    }

    /** The building heights the picker offers. The setting is a free int in the datapack, so a
     *  hand-edited value between two choices displays as the nearest one (the same rounding
     *  {@link Chance#nearest} does) and is only overwritten if the player actually turns the dial. */
    private static final Integer[] FLOOR_CHOICES = { 8, 12, 16, 20, 24, 30, 40, 50, 60 };
    private static final Integer[] GYM_LEVEL_CHOICES = { 10, 15, 20, 25, 30, 40, 50, 60, 80, 100 };

    private static final Integer[] SPACING_CHOICES = { 1024, 1536, 2048, 3072, 4096, 6144, 8192 };
    private static final Integer[] REACH_CHOICES = { 1, 2, 3, 4, 5, 6 };
    private static final Integer[] SETTLED_CHOICES = { 4, 6, 8, 12, 16, 20, 24, 32 };
    /** Share of a city's disc that may be sea, in hundredths; the default (35) is one of them. */
    private static final Integer[] SEA_CHOICES = { 0, 5, 10, 20, 35, 50 };
    private static final Integer[] DISTRICT_CHOICES = { 1, 2, 3, 4, 5, 6 };
    private static final Integer[] VARIANCE_CHOICES = { 0, 1, 2 };
    private static final Integer[] RISE_CHOICES = { 0, 16, 24, 32, 40, 56, 72, 96 };

    /** The choices, with the world's own value among them — a picker that lacks the value rewrites it on save. */
    /**
     * The structure sets with their defaults as this world will see them. The base first: every set on vanilla
     * land; every set but mineshafts for a world made now in a style on ordinary ground, unless its settings say
     * {@code placeAll} false; the tag otherwise. Then deep oceans add vanilla's ocean structures
     * (CityWorldChunkGenerator.OCEAN_STRUCTURE_SETS), so the page shows them on, and switching one off there writes
     * a deny, which wins. Oceans need CityWorld's own land in a style on the plain terrain.
     */
    private List<me.daddychurchill.CityWorld.worldgen.StructureChoices.Entry> structureEntriesNow() {
        var base = cities.vanillaTerrain() ? CityWorldChunkGenerator.StructureBase.EVERY
                : structures.placesAll(CityWorldSettingsData.Structures.wideStyle(style))
                        ? CityWorldChunkGenerator.StructureBase.WIDE : CityWorldChunkGenerator.StructureBase.TAG;
        boolean oceans = cities.oceans().enabled() && !cities.vanillaTerrain() && switch (style) {
            case MODERN, APOCALYPSE, CLASSIC, SPARSE -> true;
            default -> false;
        };
        var ids = me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator.OCEAN_STRUCTURE_SETS;
        return structureEntries.stream().map(e -> e.as(base))
                .map(e -> oceans && ids.contains(e.id()) ? e.withDefault(true) : e).toList();
    }

    /** Ocean share steps, as the mask threshold in hundredths: higher is rarer. The default (50) is one of them. */
    private static final Integer[] OCEAN_SHARE_CHOICES = { 62, 56, 50, 44, 38 };

    /** The share each step gives, measured over 80 km squares on three seeds (it varies by seed). */
    private static Component oceanShareLabel(int threshold) {
        return switch (threshold) {
            case 62 -> Say.tr("about 2%");
            case 56 -> Say.tr("about 4%");
            case 50 -> Say.tr("about 6%");
            case 44 -> Say.tr("about 9%");
            case 38 -> Say.tr("about 13%");
            default -> Say.tr("threshold 0.%s", threshold);
        };
    }

    // ---- how hard decay strikes (8.2; decay.buildingIntensity and decay.roadIntensity in one row) ----

    /**
     * What the row offers: buildings and roads at once. {@link #AS_IS} is the setting left alone, which is 100% where
     * Decayed roads or buildings are switched on, and the Apocalypse's own (50%, its roads 40%) in one and in a
     * ruined zone; so where that is what it means, 1.0 cannot be asked for by number and 110% stands for it.
     */
    private record Decay(double buildings, double roads) {
    }

    private static final Decay AS_IS = new Decay(CityWorldSettingsData.Decay.DEFAULT_INTENSITY,
            CityWorldSettingsData.Decay.DEFAULT_INTENSITY);
    private static final List<Decay> DECAY_AMOUNTS = List.of(new Decay(0.25, 0.25), new Decay(0.5, 0.5),
            new Decay(0.75, 0.75), AS_IS, new Decay(1.5, 1.5), new Decay(2.0, 2.0));
    private static final List<Decay> GENTLE_DECAY_AMOUNTS = List.of(new Decay(0.25, 0.25), AS_IS,
            new Decay(0.75, 0.75), new Decay(1.1, 1.1), new Decay(1.5, 1.5), new Decay(2.0, 2.0));

    private CycleButton<Decay> decayAmountRow;

    /** The two intensities as they stand, which may be a preset's own pair. */
    private Decay decayNow() {
        return new Decay(buildingDecayIntensity, roadDecayIntensity);
    }

    /** The choices, and after them the pair the settings hold where it is none of these. */
    private List<Decay> decayAmounts(List<Decay> choices) {
        if (choices.contains(decayNow()))
            return choices;
        List<Decay> widened = new ArrayList<>(choices);
        widened.add(decayNow());
        return widened;
    }

    /** Whether the world's decay left alone is an Apocalypse's: in one, and where only ruined zones decay. */
    private boolean gentleDecay() {
        return style == WorldStyle.APOCALYPSE || !includeDecayedRoads && !includeDecayedBuildings;
    }

    /** Whether anything in the world decays: a style that decays, one of the two switches, or zones dealt ruined. */
    private boolean decays() {
        return style == WorldStyle.APOCALYPSE || style == WorldStyle.DESTROYED || includeDecayedRoads
                || includeDecayedBuildings || zones.mix().isPresent() && shares(zones.mix().get()).keySet().stream()
                        .anyMatch(id -> !id.equals("cityworld:standing") && !id.equals("cityworld:abandoned"));
    }

    private Component decayLabel(Decay v) {
        if (!decays())
            return Say.tr("None");
        if (style == WorldStyle.DESTROYED) // the style's own, whatever the settings say
            return Component.literal("110%");
        if (v.equals(AS_IS) && gentleDecay())
            return Component.literal(percent(me.daddychurchill.CityWorld.CityWorldSettings.APOCALYPSE_BUILDING_DECAY));
        return Component.literal(v.buildings() == v.roads() ? percent(v.buildings())
                : percent(v.buildings()) + " / " + percent(v.roads()));
    }

    private static String percent(double share) {
        return Math.round(share * 100) + "%";
    }

    private AbstractWidget decayAmount() {
        decayAmountRow = CycleButton.<Decay>builder(this::decayLabel)
                .withValues(this::gentleDecay, decayAmounts(DECAY_AMOUNTS), decayAmounts(GENTLE_DECAY_AMOUNTS)).withInitialValue(decayNow())
                .create(0, 0, WIDTH, HEIGHT, Say.tr("Decay amount"), (b, v) -> {
                    buildingDecayIntensity = v.buildings();
                    roadDecayIntensity = v.roads();
                    keepTip(b);
                });
        decayAmountRow.setValue(decayNow());
        tip(decayAmountRow, "How much of a decayed building or road has gone: the number and size of the holes. An"
                + " Apocalypse is 50% unless you change it, any other decayed world 100%. Needs Decayed roads, Decayed"
                + " buildings or ruined Zones. A settings file can set buildings and roads apart"
                + " (decay.buildingIntensity, decay.roadIntensity).");
        if (style == WorldStyle.DESTROYED)
            lockedByStyle(decayAmountRow);
        applyDecay();
        return decayAmountRow;
    }

    /** The row says None and is greyed while nothing decays, and what it says follows the switches beside it. */
    private void applyDecay() {
        if (decayAmountRow == null)
            return;
        decayAmountRow.setValue(decayNow()); // (says its label again)
        decayAmountRow.active = decays() && style != WorldStyle.DESTROYED;
    }

    private static final Double[] MOSS_CHOICES = { 0.0, 0.25, 0.5, 0.75, 1.0 };

    private static final Integer[] ZONE_SIZES = { 1, 2, 3, 4, 6, 8, 12 };

    /** A switch that can also be left to the style: unset, on, off. */
    @SuppressWarnings("unchecked")
    private static final java.util.Optional<Boolean>[] BY_STYLE = new java.util.Optional[] {
            java.util.Optional.empty(), java.util.Optional.of(true), java.util.Optional.of(false) };

    private static Component byStyle(java.util.Optional<Boolean> v) {
        return Say.tr(v.isEmpty() ? "By style" : v.get() ? "On" : "Off");
    }

    private static final String[] ZONES_BY = { "auto", "area", "city" };

    private static String[] withName(String[] choices, String value) {
        for (String choice : choices)
            if (choice.equals(value))
                return choices;
        String[] widened = java.util.Arrays.copyOf(choices, choices.length + 1);
        widened[choices.length] = value;
        return widened;
    }

    /** The Zones row's mixes ({@code zones.mix}): unset, none, and weights of CityWorld's own three. */
    private static final java.util.Map<String, java.util.Optional<java.util.Map<String, Double>>> ZONE_MIXES = new java.util.LinkedHashMap<>();
    static {
        ZONE_MIXES.put("Default", java.util.Optional.empty());
        ZONE_MIXES.put("Off", java.util.Optional.of(java.util.Map.of()));
        ZONE_MIXES.put("Mixed", zoneMix(1, 1, 1));
        ZONE_MIXES.put("Mostly ruined", zoneMix(1, 1, 4));
        ZONE_MIXES.put("Mostly standing", zoneMix(4, 1, 1));
        ZONE_MIXES.put("Ruined and abandoned", zoneMix(0, 1, 1));
        ZONE_MIXES.put("Standing and abandoned", zoneMix(1, 1, 0));
    }

    private static java.util.Optional<java.util.Map<String, Double>> zoneMix(double standing, double abandoned, double ruined) {
        java.util.Map<String, Double> mix = new java.util.TreeMap<>();
        if (standing > 0)
            mix.put("standing", standing);
        if (abandoned > 0)
            mix.put("abandoned", abandoned);
        if (ruined > 0)
            mix.put("ruined", ruined);
        return java.util.Optional.of(mix);
    }

    /** A mix as its zones' full ids and their shares, without the zones that have none: what two mixes are compared by. */
    private static java.util.Map<String, Double> shares(java.util.Map<String, Double> mix) {
        java.util.Map<String, Double> shares = new java.util.TreeMap<>();
        mix.forEach((id, weight) -> {
            if (weight != null && weight > 0)
                shares.merge(me.daddychurchill.CityWorld.worldgen.ZoneKinds.normal(id), weight, Double::sum);
        });
        return shares;
    }

    private static String zoneMixOf(CityWorldSettingsData.Zones z) {
        for (var e : ZONE_MIXES.entrySet())
            if (e.getValue().isPresent() == z.mix().isPresent()
                    && (z.mix().isEmpty() || shares(e.getValue().get()).equals(shares(z.mix().get()))))
                return e.getKey();
        return "Custom";
    }

    private static String[] zoneMixes(CityWorldSettingsData.Zones z) {
        java.util.List<String> names = new java.util.ArrayList<>(ZONE_MIXES.keySet());
        if (zoneMixOf(z).equals("Custom"))
            names.add("Custom");
        return names.toArray(new String[0]);
    }

    /** The choices, and the value itself where it is none of them (a preset's 0.6 is not rounded away on save). */
    private static Double[] withShare(Double[] choices, double value) {
        for (Double choice : choices)
            if (choice == value)
                return choices;
        Double[] widened = java.util.Arrays.copyOf(choices, choices.length + 1);
        widened[choices.length] = value;
        java.util.Arrays.sort(widened);
        return widened;
    }

    private static Integer[] withValue(Integer[] choices, int value) {
        for (Integer choice : choices)
            if (choice == value)
                return choices;
        Integer[] widened = java.util.Arrays.copyOf(choices, choices.length + 1);
        widened[choices.length] = value;
        java.util.Arrays.sort(widened);
        return widened;
    }

    /**
     * Climate-warmth steps.
     *
     * <p><b>Deliberately not the {@link Chance} widget.</b> This was first wired to it and the screen
     * showed the 0.25 default as <em>"Unlikely"</em> — Chance's labels are probabilities, which this is
     * not. Worse, {@code Chance.nearest(0.25)} snapped to {@code UNLIKELY} = 0.2, so simply opening the
     * screen and saving would have quietly changed the setting. Its own scale, with its own words.
     */
    private static final Double[] WARMTH_CHOICES = { 0.0, 0.10, 0.20, 0.25, 0.35, 0.50 };

    /** Biome-size steps. 1.5 must be in the list — it is the default; see the Chance lesson above. */
    private static final Double[] BIOME_SCALE_CHOICES = { 0.75, 1.0, 1.5, 2.0, 3.0, 4.0 };

    /**
     * Share steps. <b>0.35 must be in the list</b> — it is the default, and a picker whose steps omit the
     * default silently rewrites the setting the first time the screen is opened and saved.
     */
    private static final Double[] MODDED_SHARE_CHOICES = { 0.0, 0.15, 0.35, 0.5, 0.75, 1.0 };

    private static Component shareLabel(double v) {
        String name = v <= 0.0 ? "Only where they win"
                : v < 0.25 ? "A little"
                : v < 0.45 ? "Some (default)"
                : v < 0.6 ? "Half"
                : v < 0.9 ? "Mostly" : "All contested ground";
        return Say.tr(name);
    }

    private static Double nearestShare(double value) {
        Double best = MODDED_SHARE_CHOICES[0];
        for (Double choice : MODDED_SHARE_CHOICES)
            if (Math.abs(choice - value) < Math.abs(best - value))
                best = choice;
        return best;
    }

    /** Labels are relative to the 1.5 default, so "Default" names the step the setting actually starts on. */
    private static Component scaleLabel(double v) {
        String name = v < 0.9 ? "Much tighter"
                : v < 1.2 ? "Tighter"
                : v < 1.8 ? "Default"
                : v < 2.5 ? "Larger"
                : v < 3.5 ? "Huge" : "Continental";
        return Say.tr(name);
    }

    private static Double nearestScale(double value) {
        Double best = BIOME_SCALE_CHOICES[0];
        for (Double choice : BIOME_SCALE_CHOICES)
            if (Math.abs(choice - value) < Math.abs(best - value))
                best = choice;
        return best;
    }

    private static Component warmthLabel(double v) {
        String name = v <= 0.0 ? "Off"
                : v < 0.15 ? "Slightly warmer"
                : v < 0.23 ? "Warmer"
                : v < 0.30 ? "Warmer (default)"
                : v < 0.45 ? "Much warmer" : "Tropical";
        return Say.tr(name);
    }

    private static Double nearestWarmth(double value) {
        Double best = WARMTH_CHOICES[0];
        for (Double choice : WARMTH_CHOICES)
            if (Math.abs(choice - value) < Math.abs(best - value))
                best = choice;
        return best;
    }

    private static final Double[] MISSING_STREET_CHOICES = { 0.0, 0.5, 1.0, 2.0 };
    private static final Integer[] HIGHWAY_CHOICES = { 0, 2, 3, 4, 6 };

    private static Double nearestMissing(double value) {
        Double best = MISSING_STREET_CHOICES[0];
        for (Double choice : MISSING_STREET_CHOICES)
            if (Math.abs(choice - value) < Math.abs(best - value))
                best = choice;
        return best;
    }

    private static Integer nearestFloors(int value) {
        Integer best = FLOOR_CHOICES[0];
        for (Integer choice : FLOOR_CHOICES)
            // long math: (choice - value) wraps for ints near Integer.MIN_VALUE
            if (Math.abs((long) choice - value) < Math.abs((long) best - value))
                best = choice;
        return best;
    }

    /** The city size, and in gold how many fit when the size and its variance are too big for the spacing. */
    private Component citySizeLabel(int districts) {
        int fits = me.daddychurchill.CityWorld.worldgen.CitySites.largestThatFits(cities.spacing());
        if (districts + cities.districtsVariance() <= fits)
            return Say.tr("%s x %s districts", districts, districts);
        return Component.literal(districts + " x " + districts + " ")
                .append(Say.tr("(%s fit)", fits).withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    private Component citySizeTip() {
        var tip = Say.tr("Vanilla land only: how many districts (160 blocks each) a city is across.");
        int fits = me.daddychurchill.CityWorld.worldgen.CitySites.largestThatFits(cities.spacing());
        int biggest = cities.districts() + cities.districtsVariance();
        if (biggest > fits)
            tip.append(Say.tr(" At %s blocks' spacing a city fits at most %s across, so bigger ones are built %s across."
                    + " A city %s across needs a spacing of %s or more.", cities.spacing(), fits, fits, biggest,
                    me.daddychurchill.CityWorld.worldgen.CitySites.spacingFor(biggest)));
        return tip;
    }

    private static <T> CycleButton<T> cycle(String label, T[] values, T init,
            java.util.function.Function<T, Component> render, Consumer<T> setter) {
        // ⚠ withValues BEFORE withInitialValue: this line's builder resolves the initial index against the value list
        // the moment it is given, so the old order left every reopened Customize screen's Style button on index 0
        // whatever it showed — one swallowed click, then Apocalypse/Classic ping-pong (owner, 2026-10-30, on 1.21.1)
        return CycleButton.<T>builder(render).withValues(values).withInitialValue(init)
                .create(0, 0, WIDTH, HEIGHT, Say.tr(label), (b, v) -> {
                    setter.accept(v);
                    keepTip(b);
                });
    }

    /**
     * What vanilla land decides for itself, so these do nothing there and are greyed out while Land is
     * "Vanilla, cities apart": CityWorld's own underground and terrain, the treasure in places that are not built
     * there, and the dials that shape CityWorld's biomes and wild land. By label, as the style locks are.
     */
    /** Whether the Mainline railways row is on: where either land's switch is, and where neither says (a new world, 8.2). */
    private boolean railwaysOn() {
        var apart = cities.railways().asked();
        var grid = roads.kinds().railways().asked();
        return apart.orElse(false) || grid.orElse(false) || apart.isEmpty() && grid.isEmpty();
    }

    /** Railways on or off on both lands (cities.railways and roads.kinds.railways). */
    private void setRailways(boolean on) {
        cities = cities.withRailways(cities.railways().withEnabled(on));
        roads = roads.withKinds(roads.kinds().withRailways(roads.kinds().railways().withEnabled(on)));
    }

    /** A railway row's values: off, and the tracks ({@code cities.railways.track}, {@code subways.track}). */
    private static final String OFF = "off", AUTO = CityWorldSettingsData.Railways.TRACK_AUTO,
            VANILLA = CityWorldSettingsData.Railways.TRACK_VANILLA;

    /**
     * A railway row's choices, the one it shows first: Off, Automatic (only where a train mod's track is installed),
     * Vanilla track, then each installed mod's track; and a mod's the setting holds whose mod is not installed (so the
     * row shows what the world has, and nothing is changed by opening the screen).
     */
    private static String[] trackChoices(String track, List<String> mods) {
        List<String> all = new ArrayList<>();
        if (!mods.isEmpty())
            all.add(AUTO);
        all.add(VANILLA);
        all.addAll(mods);
        String current = track == null || AUTO.equals(track) ? (mods.isEmpty() ? VANILLA : AUTO) : track;
        if (!all.contains(current))
            all.add(current);
        int at = all.indexOf(current);
        List<String> rotated = new ArrayList<>(all.subList(at, all.size()));
        rotated.addAll(all.subList(0, at));
        return rotated.toArray(new String[0]);
    }

    private static final String[] SERVICES = { CityWorldSettingsData.Railways.Trains.SERVICE_BOTH,
            CityWorldSettingsData.Railways.Trains.SERVICE_DRIVE, CityWorldSettingsData.Railways.Trains.SERVICE_TIMETABLE,
            CityWorldSettingsData.Railways.Trains.SERVICE_NONE };

    /** A trains row's choices, the one the setting holds first. */
    private static String[] services(String current) {
        int at = Math.max(0, java.util.Arrays.asList(SERVICES).indexOf(current));
        String[] rotated = new String[SERVICES.length];
        for (int k = 0; k < SERVICES.length; k++)
            rotated[k] = SERVICES[(at + k) % SERVICES.length];
        return rotated;
    }

    private Component serviceLabel(String v) {
        return Say.tr(switch (v) {
            case CityWorldSettingsData.Railways.Trains.SERVICE_DRIVE -> "To drive";
            case CityWorldSettingsData.Railways.Trains.SERVICE_TIMETABLE -> "On a timetable";
            case CityWorldSettingsData.Railways.Trains.SERVICE_NONE -> "None";
            default -> "Both";
        });
    }

    /** The installed train mods whose track the railways between cities can be laid in, in Automatic's order. */
    private static List<String> mainlineMods() {
        List<String> mods = new ArrayList<>();
        for (var kit : me.daddychurchill.CityWorld.integration.TrackKits.kits())
            if (kit.available())
                mods.add(kit.id());
        return mods;
    }

    /** The installed train mods whose track the subway can be laid in, in Automatic's order. */
    private static List<String> metroMods() {
        return me.daddychurchill.CityWorld.integration.MetroKits.installed();
    }

    private static final String NO_TRAINS = CityWorldSettingsData.Railways.Trains.SERVICE_NONE;

    private Component trackLabel(String v) {
        return Say.tr(switch (v) {
            case OFF -> "Off";
            case AUTO -> "Automatic";
            case VANILLA -> "Vanilla track";
            case "create" -> me.daddychurchill.CityWorld.integration.TrackKits.kits().stream()
                    .anyMatch(k -> k.id().equals(v) && k.available()) ? "Create" : "Create (not installed)";
            case "mtr" -> me.daddychurchill.CityWorld.integration.TrackKits.kits().stream()
                    .anyMatch(k -> k.id().equals(v) && k.available()) ? "Transit Railway" : "Transit Railway (not installed)";
            default -> v;
        });
    }

    private static final java.util.Set<String> VANILLA_LAND_IGNORES = java.util.Set.of("Mines", "Bunkers",
            "Airborne structures", "Metro", "Metro track", "Metro trains", "Metro loops", "Metro stops",
            "Metro parked trains", "Caves", "Winding caves", "Large caverns", "Lava fields", "Seas",
            "Mountains", "Ores", "Underground fluids", "Decayed nature", "Chests in mines", "Spawners in mines",
            "Chests in bunkers", "Spawners in bunkers", "Spawners in subways", "Chest odds: mines",
            "Chest odds: bunkers", "Mine alcove odds", "Tree style", "Tree density", "Under-floating fill",
            "Ruralness", "Wild plants", "Climate warmth", "Biome scale", "Modded biomes", "Modded biome share",
            "Rivers", "Oceans", "Ocean share", "Highways between towns");

    /** Every option widget by its label, for {@link #applyLand}. */
    private final java.util.Map<String, AbstractWidget> byLabel = new java.util.HashMap<>();

    /** Grey out what vanilla land ignores, or bring it back; a widget the style locks stays greyed either way. */
    private void applyLand() {
        for (var entry : byLabel.entrySet())
            if (VANILLA_LAND_IGNORES.contains(entry.getKey()))
                entry.getValue().active = !lockedKeys.contains(entry.getKey()) && !cities.vanillaTerrain();
        applyAddons();
    }

    /**
     * Other mods' rows (api.CustomizeRows), each group under its heading. Every row's value is written into the world,
     * its default when untouched: a world made here has its add-ons' settings, one made without the screen has none.
     */
    private void addAddonRows() {
        for (var group : me.daddychurchill.CityWorld.api.CustomizeRows.groups()) {
            if (group.rows().isEmpty())
                continue;
            header(group.heading());
            java.util.Map<String, String> mine = addons.computeIfAbsent(group.modId(), k -> new java.util.LinkedHashMap<>());
            List<AbstractWidget> widgets = new ArrayList<>();
            List<AbstractWidget> pending = new ArrayList<>();
            for (var r : group.rows()) {
                if (r.choices().isEmpty())
                    continue;
                var choices = r.choices().toArray(new me.daddychurchill.CityWorld.api.CustomizeRows.Choice[0]);
                String now = mine.getOrDefault(r.key(), r.defaultValue());
                var current = java.util.Arrays.stream(choices).filter(c -> c.value().equals(now)).findFirst()
                        .orElseGet(() -> java.util.Arrays.stream(choices).filter(c -> c.value().equals(r.defaultValue()))
                                .findFirst().orElse(choices[0]));
                mine.put(r.key(), current.value());
                CycleButton<me.daddychurchill.CityWorld.api.CustomizeRows.Choice> button = cycle(r.label().getString(),
                        choices, current, me.daddychurchill.CityWorld.api.CustomizeRows.Choice::label,
                        v -> mine.put(r.key(), v.value()));
                if (r.tooltip() != null)
                    stick(button, net.minecraft.client.gui.components.Tooltip.create(r.tooltip()));
                widgets.add(button);
                pending.add(button);
                if (pending.size() == 2) {
                    addRow(pending.get(0), pending.get(1));
                    pending.clear();
                }
            }
            if (!pending.isEmpty())
                addRow(pending.get(0), null);
            addonWidgets.put(group, widgets);
        }
        applyAddons();
    }

    private void applyAddons() {
        var shown = new me.daddychurchill.CityWorld.api.CustomizeRows.Shown(cities.vanillaTerrain(),
                packPreset == null ? "" : packPreset);
        for (var entry : addonWidgets.entrySet()) {
            boolean on;
            try {
                on = entry.getKey().active().test(shown);
            } catch (RuntimeException e) {
                on = true;
            }
            for (AbstractWidget w : entry.getValue())
                w.active = on;
        }
    }

    /** Buffers widgets two-to-a-row, flushing a full pair to the list. */
    private void pair(List<AbstractWidget> row, AbstractWidget w) {
        // the label is the button text before ": value"
        byLabel.put(labelOf(w), w);
        row.add(w);
        if (row.size() == 2)
            flush(row);
    }

    private void flush(List<AbstractWidget> row) {
        if (row.isEmpty())
            return;
        if (row.size() == 1)
            addRow(row.get(0), null);
        else
            addRow(row.get(0), row.get(1));
        row.clear();
    }

    private void rawRow(AbstractWidget a, AbstractWidget b) {
        this.rows.add(a, b);
    }

    /** A section header: 1.21.1's OptionsList has no addHeader, so a centred label takes a row. */
    private void rawHeader(Component title) {
        this.rows.add(new net.minecraft.client.gui.components.StringWidget(WIDTH * 2 + 10, HEIGHT, title,
                this.font).alignCenter(), null);
    }

    private void addRow(AbstractWidget a, AbstractWidget b) {
        if (showAll) {
            rawRow(a, b);
            return;
        }
        for (AbstractWidget w : new AbstractWidget[] { a, b })
            if (w != null)
                shortRows.putIfAbsent(labelOf(w), w);
    }

    /** A section heading: in the full list only (the short one has headings of its own, {@link #SHORT}). */
    private void header(Component title) {
        if (showAll)
            rawHeader(title);
    }

    private static String labelOf(AbstractWidget w) {
        return Say.english(w.getMessage()); // the English, whatever language the button reads in
    }

    /**
     * Whether the screen shows every option, or the short list of the ones most worlds change ({@link #SHORT}) with
     * the rest behind "More options..." (8.0, owner 2026-12-21: "consider moving some things behind an advanced
     * button"). Remembered while the game runs, so a screen opened again opens as it was left.
     */
    private static boolean showAll = false;

    /** The short list: its headings, each with its rows by label, in this order. A row that is not there (Terrain
     *  from, with no terrain mod) is left out. */
    private static final java.util.LinkedHashMap<String, List<String>> SHORT = new java.util.LinkedHashMap<>();
    static {
        SHORT.put("World", List.of("Style", "Signs and names", "Land", "Terrain from", "Nether", "End"));
        SHORT.put("Cities", List.of("City spacing", "City size", "Highways", "Buildings", "Building interiors",
                "Names on buildings", "Max building floors"));
        SHORT.put("Land", List.of("Rivers", "Oceans", "Seas", "Caves"));
        SHORT.put("Transport", List.of("Roads", "Road styles", "Mainline railways", "Metro"));
        SHORT.put("Feel", List.of("Decayed buildings", "Overgrowth", "Zones", "Wild animals"));
    }

    /** The rows made for the short list, by label: every row is made (each holds its setting), only these shown. */
    private final java.util.Map<String, AbstractWidget> shortRows = new java.util.HashMap<>();

    private void layOutShort() {
        for (var group : SHORT.entrySet()) {
            List<AbstractWidget> here = new ArrayList<>();
            for (String label : group.getValue())
                if (shortRows.containsKey(label))
                    here.add(shortRows.get(label));
            if (here.isEmpty())
                continue;
            rawHeader(Say.tr(group.getKey()));
            for (int i = 0; i < here.size(); i += 2)
                rawRow(here.get(i), i + 1 < here.size() ? here.get(i + 1) : null);
        }
    }

    private static Component styleLabel(WorldStyle s) {
        return Component.translatable("cityworld.style." + s.name().toLowerCase(Locale.ROOT));
    }

    private static String nice(String enumName) {
        String lower = enumName.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /**
     * A small ladder of named chances for the odds knobs — friendlier than a raw 0..1 slider and it
     * covers every default value exactly. The datapack gives precise control for anything between.
     */
    private enum Chance {
        NEVER("Never", 0.0),
        SCARCE("Scarce", 1.0 / 55.0), // Pokémon Centers' default: about one a district
        VERY_RARE("Very rare", 1.0 / 21.0),
        // CityWorld's "very unlikely" — the default for finds in drawers (oddsOfFinds), which must be a rung or
        // the picker would round it to Rare and save that (the picker writes its rung back)
        OCCASIONAL("Occasional", 1.0 / 13.0),
        RARE("Rare", 1.0 / 8.0),
        UNLIKELY("Unlikely", 1.0 / 5.0),
        SOMETIMES("Sometimes", 1.0 / 3.0),
        HALF("Half", 1.0 / 2.0),
        LIKELY("Likely", 2.0 / 3.0),
        MOSTLY("Mostly", 4.0 / 5.0),
        ALWAYS("Always", 1.0);

        final String label;
        final double value;

        Chance(String label, double value) {
            this.label = label;
            this.value = value;
        }

        /** The ladder rung closest to a raw odds value (for seeding from datapack/default values). */
        static Chance nearest(double v) {
            Chance best = HALF;
            double bestDelta = Double.MAX_VALUE;
            for (Chance c : values()) {
                double delta = Math.abs(c.value - v);
                if (delta < bestDelta) {
                    bestDelta = delta;
                    best = c;
                }
            }
            return best;
        }
    }
}
