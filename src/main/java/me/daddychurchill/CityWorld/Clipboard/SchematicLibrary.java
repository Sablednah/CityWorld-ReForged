package me.daddychurchill.CityWorld.Clipboard;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;

import net.minecraftforge.fml.loading.FMLPaths;

/**
 * The classic schematics, indexed and lazily loaded — both the set <b>bundled</b> in the mod and any
 * the player has <b>dropped</b> into their instance.
 *
 * <p><b>Bundled:</b> jar resources cannot be directory-listed, so the build ships an {@code index.txt}
 * manifest ({@code Family/name.<ext>} per line, generated from the asset tree) — any supported format
 * ({@code .schematic}/{@code .schem}/{@code .litematic}/{@code .nbt}; a build needing post-1.12 blocks
 * must use a modern format, e.g. the copper {@code liberty.nbt}). Files not in the manifest are
 * silently skipped, so regenerate it with every format in mind.
 *
 * <p><b>External:</b> a real folder <em>can</em> be listed, so on top of the manifest this scans
 * {@code config/cityworld/schematics/<Family>/} for the same formats (+ optional {@code .yml})
 * and adds them — the drop-in extras folder (created on first run, see
 * {@link #ensureExternalFolder}). This is the modern stand-in for upstream's per-world
 * "Schematics for &lt;world&gt;" WorldEdit folder.
 *
 * <p>Each {@link Clipboard} is converted to a {@code StructureTemplate} on first use and cached —
 * the one-time conversion happens at most once per building per run.
 * The class is intentionally free of any live-level or generator dependency.
 */
public final class SchematicLibrary {

    private SchematicLibrary() {}

    private static final String ROOT = "/cityworld/schematics/";
    private static final String INDEX = ROOT + "index.txt";

    /** Extensions the loader understands. */
    private static final String[] EXTS = { ".schematic", ".litematic", ".schem", ".nbt" };

    /** For a bundled entry {@code path} is a classpath resource; for an external one, a filesystem path. */
    private record Entry(String name, SchematicFamily family, String path, boolean external, byte[] data, byte[] yml) {

        Entry(String name, SchematicFamily family, String path, boolean external) {
            this(name, family, path, external, null, null);
        }
    }

    /**
     * Schematics shipped as datapack files (7.4): {@code data/<namespace>/cityworld/schematics/<Family>/<name>.schem}
     * (or {@code .nbt}, {@code .litematic}, {@code .schematic}) with an optional {@code <file>.yml} sidecar beside
     * it — in a mod's jar or a world's datapack. This is how a mod ships buildings: the bundled index is CityWorld's
     * own jar's, and the config folder is the player's. Read whole at level load, since a datapack's files are only
     * reachable through the server that loaded them.
     */
    private static volatile List<Entry> datapack = List.of();

    /** Reads the datapack schematics off a starting server; called at level load, before anything is planned. */
    public static void bindDatapack(net.minecraft.server.packs.resources.ResourceManager resources) {
        List<Entry> found = new ArrayList<>();
        try {
            var files = new java.util.TreeMap<String, net.minecraft.server.packs.resources.Resource>();
            resources.listResources("cityworld/schematics", id -> supportedExt(id.getPath()) != null)
                    .forEach((id, resource) -> files.put(id.toString(), resource)); // sorted: the index order is
            for (var e : files.entrySet()) {                                         // the order builds take turns
                String id = e.getKey(); // namespace:cityworld/schematics/<Family>/<name>.<ext>
                String rest = id.substring(id.indexOf("cityworld/schematics/") + "cityworld/schematics/".length());
                int slash = rest.indexOf('/');
                if (slash <= 0 || rest.indexOf('/', slash + 1) >= 0)
                    continue;
                SchematicFamily family = familyOf(rest.substring(0, slash));
                String file = rest.substring(slash + 1), ext = supportedExt(file);
                if (family == null || ext == null)
                    continue;
                byte[] data, yml = null;
                try (InputStream in = e.getValue().open()) {
                    data = in.readAllBytes();
                }
                var sidecar = resources.getResource(parse(id + ".yml"));
                if (sidecar.isPresent())
                    try (InputStream in = sidecar.get().open()) {
                        yml = in.readAllBytes();
                    }
                found.add(new Entry(file.substring(0, file.length() - ext.length()), family, "datapack:" + id, false,
                        data, yml));
            }
        } catch (IOException | RuntimeException e) {
            CityWorldMod.LOGGER.warn("SchematicLibrary: failed to read datapack schematics", e);
        }
        List<Entry> before = datapack;
        if (found.isEmpty() && before.isEmpty())
            return;
        synchronized (SchematicLibrary.class) {
            datapack = List.copyOf(found);
            for (Entry old : before) { // another world's copies: the same id may hold another building now
                cache.remove(cacheKey(old));
                failed.remove(cacheKey(old));
            }
            index = null; // built again, with these, at the next ask
        }
        CityWorldMod.LOGGER.info("SchematicLibrary: +{} schematics from datapacks", found.size());
    }

    private static net.minecraft.resources.ResourceLocation parse(String id) {
        return net.minecraft.resources.ResourceLocation.parse(id);
    }

    /** All entries, index order. The same building name can appear in more than one family. */
    private static volatile List<Entry> index;
    private static final Map<String, Clipboard> cache = new ConcurrentHashMap<>();

    /** Entries whose load failed, so a bad file is parsed once, not on every ask (the findables list asks for all). */
    private static final java.util.Set<String> failed = ConcurrentHashMap.newKeySet();

    /** The cached clipboard, loaded on first ask OUTSIDE the map's lock (a parse inside computeIfAbsent held the
     *  bin while every other asker waited); a failed load is remembered as a miss. */
    private static Clipboard cached(Entry e) {
        String key = cacheKey(e);
        Clipboard clip = cache.get(key);
        if (clip != null)
            return clip;
        if (failed.contains(key))
            return null;
        clip = load(e);
        if (clip == null) {
            failed.add(key);
            return null;
        }
        Clipboard winner = cache.putIfAbsent(key, clip);
        return winner != null ? winner : clip;
    }

    private static List<Entry> index() {
        List<Entry> local = index;
        if (local == null) {
            synchronized (SchematicLibrary.class) {
                local = index;
                if (local == null) {
                    local = loadIndex();
                    index = local;
                }
            }
        }
        return local;
    }

    private static List<Entry> loadIndex() {
        List<Entry> list = new ArrayList<>();
        // statues built from skins (7.4): each is a Roundabout and a Park schematic, and one with the name of a
        // bundled statue stands in that statue's place in the list (so the turns the others take do not move)
        Map<String, Entry[]> statues = new java.util.LinkedHashMap<>();
        for (SkinStatues.Skin skin : SkinStatues.skins())
            try {
                byte[] data = SkinStatues.template(skin), yml = SkinStatues.sidecar(skin);
                String path = (skin.bundled() ? "statue:" : "statue-own:") + skin.name() + ".nbt";
                statues.put(skin.name(), new Entry[] {
                        new Entry(SkinStatues.PREFIX + skin.name(), SchematicFamily.ROUNDABOUT, path, false, data, yml),
                        new Entry(SkinStatues.PREFIX + skin.name(), SchematicFamily.PARK, path, false, data, yml) });
            } catch (IOException | RuntimeException e) {
                CityWorldMod.LOGGER.warn("SchematicLibrary: no statue from the skin {}: {}", skin.name(), e.toString());
            }
        loadBundled(list);
        java.util.Set<String> stood = new java.util.HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            Entry[] statue = statues.get(e.name.toLowerCase(java.util.Locale.ROOT));
            if (statue == null || (e.family != SchematicFamily.ROUNDABOUT && e.family != SchematicFamily.PARK))
                continue;
            list.set(i, statue[e.family == SchematicFamily.ROUNDABOUT ? 0 : 1]);
            stood.add(e.name.toLowerCase(java.util.Locale.ROOT) + e.family);
        }
        for (Map.Entry<String, Entry[]> statue : statues.entrySet())
            for (Entry e : statue.getValue())
                if (!stood.contains(statue.getKey() + e.family))
                    list.add(e);
        list.addAll(datapack);
        scanExternal(list);
        CityWorldMod.LOGGER.info("SchematicLibrary: indexed {} schematics ({} distinct names)",
                list.size(), (int) list.stream().map(Entry::name).distinct().count());
        return list;
    }

    private static void loadBundled(List<Entry> list) {
        try (InputStream in = SchematicLibrary.class.getResourceAsStream(INDEX)) {
            if (in == null) {
                CityWorldMod.LOGGER.warn("SchematicLibrary: no bundled index at {}", INDEX);
                return;
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty())
                        continue;
                    // Any format the loader understands, not just legacy .schematic — a bundled build
                    // that needs modern blocks (copper, say) has to ship as .nbt/.schem, since the
                    // legacy format can only name blocks that existed in 1.12.
                    String ext = supportedExt(line);
                    if (ext == null)
                        continue;
                    int slash = line.indexOf('/');
                    if (slash <= 0)
                        continue;
                    SchematicFamily family = familyOf(line.substring(0, slash));
                    if (family == null)
                        continue;
                    String file = line.substring(slash + 1);
                    String name = file.substring(0, file.length() - ext.length());
                    list.add(new Entry(name, family, ROOT + line, false));
                }
            }
        } catch (IOException e) {
            CityWorldMod.LOGGER.warn("SchematicLibrary: failed to read bundled index", e);
        }
    }

    /** Scan {@code config/cityworld/schematics/<Family>/*.schematic} for player-dropped extras. */
    private static void scanExternal(List<Entry> list) {
        Path root = externalRoot();
        if (root == null || !Files.isDirectory(root))
            return;
        int found = 0;
        // sorted: a directory lists in whatever order its file system keeps, and the index order is the order
        // schematics get their turn in a platmap, so two machines could otherwise build different cities
        try (DirectoryStream<Path> families = Files.newDirectoryStream(root)) {
            for (Path famDir : sorted(families)) {
                if (!Files.isDirectory(famDir))
                    continue;
                SchematicFamily family = familyOf(famDir.getFileName().toString());
                if (family == null)
                    continue;
                try (DirectoryStream<Path> files = Files.newDirectoryStream(famDir)) {
                    for (Path f : sorted(files)) {
                        if (!Files.isRegularFile(f))
                            continue;
                        String file = f.getFileName().toString();
                        String ext = supportedExt(file);
                        if (ext == null)
                            continue;
                        String name = file.substring(0, file.length() - ext.length());
                        list.add(new Entry(name, family, f.toAbsolutePath().toString(), true));
                        found++;
                    }
                }
            }
        } catch (IOException e) {
            CityWorldMod.LOGGER.warn("SchematicLibrary: failed to scan {}", root, e);
        }
        if (found > 0)
            CityWorldMod.LOGGER.info("SchematicLibrary: +{} custom schematics from {}", found, root);
    }

    private static List<Path> sorted(DirectoryStream<Path> stream) {
        List<Path> paths = new ArrayList<>();
        stream.forEach(paths::add);
        paths.sort(java.util.Comparator.comparing(p -> p.getFileName().toString()));
        return paths;
    }

    private static Path externalRoot() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("cityworld").resolve("schematics");
        } catch (Throwable t) {
            // FML not initialised (plan-only probe / test context) — external loading is simply off.
            return null;
        }
    }

    /**
     * Create the drop-in folder and a short README on first run, so the player has an obvious place to
     * add schematics. Called from mod init; safe to call once.
     */
    public static void ensureExternalFolder() {
        Path root = externalRoot();
        if (root == null)
            return;
        try {
            Files.createDirectories(root);
            Path readme = root.resolve("README.txt");
            if (!Files.exists(readme))
                Files.writeString(readme, README);
            CityWorldMod.LOGGER.info("SchematicLibrary: custom schematics folder is {}", root);
        } catch (IOException e) {
            CityWorldMod.LOGGER.warn("SchematicLibrary: could not prepare {}", root, e);
        }
    }

    private static final String README =
            "Drop custom CityWorld schematics here to have the generator use them.\n\n"
            + "Layout:  config/cityworld/schematics/<Family>/<name>.schematic\n"
            + "         (an optional sidecar sets ground level, odds, etc. -- see below)\n\n"
            + "One subfolder per family; the folder name decides where the building appears:\n"
            + "  Highrise, Midrise, Lowrise, Municipal, Industrial, Construction,\n"
            + "  Park, Neighborhood, Farm, Roundabout, Nature, Outland\n"
            + "  (Outland = the frontier edge of the wild; Nature = the deep wild;\n"
            + "   Roundabout = a single-chunk statue at a roundabout centre.)\n\n"
            + "Formats: .schematic (legacy MCEdit), .schem (WorldEdit), .litematic (Litematica),\n"
            + "and .nbt (vanilla structure). Very old files may lose blocks that were renamed in\n"
            + "later versions (they place as air); modern exports come through cleanly.\n\n"
            + "-- Sidecar (.yml) ----------------------------------------------------------------\n"
            + "Name it <name>.<ext>.yml (e.g. house.schematic.yml) or <name>.yml. Keys:\n\n"
            + "  GroundLevelY: 0      How many of the build's bottom layers sit BELOW ground, i.e.\n"
            + "                       the buried foundation/basement depth. Raise it to sink a build.\n"
            + "  OddsOfAppearance: 0.1  Chance (0..1) it drops in each eligible platmap. Big or\n"
            + "                       landmark builds want this low (0.02); small filler higher.\n"
            + "  FlipableX: false     Allow a random mirror across X / Z. Leave off for anything with\n"
            + "  FlipableZ: false     signs or a deliberate front, or it may read backwards.\n"
            + "  Decayable: true      Whether the ruined-world decay pass may chew it up.\n"
            + "  PristineChance: -1   Per-build override of the world's odds of being spared decay\n"
            + "                       (-1 = use the world default).\n"
            + "  BroadcastLocation: false  Announce its coords in chat when it generates. Needs the\n"
            + "                       world's broadcastSpecialPlaces setting on too; it is always\n"
            + "                       written to the debug log regardless.\n"
            + "  Title: \"\"            Display name used in that announcement. Defaults to the file's\n"
            + "                       own name, so name it nicely or set this (winchester.schematic\n"
            + "                       -> Title: \"The Winchester Tavern\").\n"
            + "  Biome:               The biomes it belongs to; it then appears only there. Words\n"
            + "                       (Biome: desert, badlands -- any biome with either in its name,\n"
            + "                       from any mod), full ids (minecraft:snowy_taiga), tags in quotes\n"
            + "                       (\"#minecraft:is_jungle\"), and ! to leave some out (forest, !dark).\n"
            + "                       Leave the line out and it appears in every biome.\n"
            + "  Ocean: false         Offshore build (rig, ship, lighthouse): places only in deep\n"
            + "                       open water and rides the surface on its own legs/hull -- no\n"
            + "                       foundation. Put it in Nature/. GroundLevelY here is how many\n"
            + "                       blocks of legs/hull sit below the waterline. Below-water blocks\n"
            + "                       are waterlogged automatically so the sea flows through them.\n"
            + "  Anchor: false        (Ocean builds only) extend each solid column of the build's bottom\n"
            + "                       row straight down to the sea floor, so it stands on real legs\n"
            + "                       instead of a floating stub of rock.\n"
            + "  KeepAir: false       Place the schematic's air blocks instead of skipping them, so\n"
            + "                       enclosed voids (a cellar, a hollow tower) stay open instead of\n"
            + "                       being filled by the terrain the build overlays. Costs the overlay\n"
            + "                       behaviour -- the whole bounding box, air included, is stamped over\n"
            + "                       the ground -- so trim dead air off the build first.\n\n"
            + "Land builds automatically level a foundation pad and keep off water/mountains.\n"
            + "Ocean: true builds are the exception -- they leave the sea floor untouched and just\n"
            + "drop the build into deep open water.\n\n"
            + "Turn placement on by enabling schematics in the world's settings (the Customize\n"
            + "screen when creating a CityWorld world, or the world_settings datapack), then\n"
            + "generate fresh chunks. Files here are loaded at startup - relaunch after adding.\n";

    /** The supported extension a file ends with (e.g. {@code .schem}), or null if unrecognised. */
    private static String supportedExt(String file) {
        String lower = file.toLowerCase(Locale.ROOT);
        for (String e : EXTS)
            if (lower.endsWith(e))
                return e;
        return null;
    }

    private static SchematicFamily familyOf(String folder) {
        try {
            return SchematicFamily.valueOf(folder.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Distinct building names, in index order (a name shared across families is listed once). */
    public static List<String> names() {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (Entry e : index())
            out.add(e.name);
        return new ArrayList<>(out);
    }

    /** Building names in one family. */
    public static List<String> names(SchematicFamily family) {
        List<String> out = new ArrayList<>();
        for (Entry e : index())
            if (e.family == family)
                out.add(e.name);
        return out;
    }

    /** Load (or fetch the cached) clipboard by building name, case-insensitively; null if unknown. */
    public static Clipboard get(String name) {
        for (Entry e : index())
            if (e.name.equalsIgnoreCase(name))
                return cached(e);
        return null;
    }

    /** Load all clipboards in a family (for worldgen selection); failures are skipped. */
    public static List<Clipboard> family(SchematicFamily family) {
        return family(family, false);
    }

    /**
     * As {@link #family(SchematicFamily)}; with {@code ownOnly} CityWorld's bundled schematics are left out, and
     * what is left is the player's (the config folder) and any datapack's (settings world.schematics, 7.4).
     */
    public static List<Clipboard> family(SchematicFamily family, boolean ownOnly) {
        List<Clipboard> out = new ArrayList<>();
        for (Entry e : index())
            // (a statue from one of CityWorld's own skins is CityWorld's, though it is held as bytes)
            if (e.family == family && (!ownOnly || e.external || (e.data != null && !e.path.startsWith("statue:")))) {
                Clipboard clip = cached(e);
                if (clip != null)
                    out.add(clip);
            }
        return out;
    }

    // Cache by family+path so a bundled and an external copy of the same name don't collide.
    private static String cacheKey(Entry e) {
        return e.family.name() + "|" + e.path;
    }

    private static Clipboard load(Entry entry) {
        try {
            if (entry.data != null) {
                try (InputStream s = new java.io.ByteArrayInputStream(entry.data);
                     InputStream y = entry.yml != null ? new java.io.ByteArrayInputStream(entry.yml) : null) {
                    return Clipboard.load(entry.name, entry.family, entry.path, s, y);
                }
            }
            if (entry.external) {
                Path yml = externalYml(entry.path);
                try (InputStream s = Files.newInputStream(Path.of(entry.path));
                     InputStream y = yml != null ? Files.newInputStream(yml) : null) {
                    return Clipboard.load(entry.name, entry.family, entry.path, s, y);
                }
            }
            try (InputStream s = SchematicLibrary.class.getResourceAsStream(entry.path);
                 InputStream y = SchematicLibrary.class.getResourceAsStream(entry.path + ".yml")) {
                if (s == null) {
                    CityWorldMod.LOGGER.warn("SchematicLibrary: missing resource {}", entry.path);
                    return null;
                }
                return Clipboard.load(entry.name, entry.family, entry.path, s, y);
            }
        } catch (Exception e) {
            CityWorldMod.LOGGER.warn("SchematicLibrary: failed to load {} ({})", entry.name, entry.path, e);
            return null;
        }
    }

    /**
     * Find a schematic's {@code .yml} sidecar. Two conventions are in the wild: {@code name.schematic.yml}
     * (append) and {@code name.yml} (replace the extension) — try both.
     */
    private static Path externalYml(String path) {
        Path appended = Path.of(path + ".yml");
        if (Files.exists(appended))
            return appended;
        int dot = path.lastIndexOf('.');
        if (dot > 0) {
            Path replaced = Path.of(path.substring(0, dot) + ".yml");
            if (Files.exists(replaced))
                return replaced;
        }
        return null;
    }
}
